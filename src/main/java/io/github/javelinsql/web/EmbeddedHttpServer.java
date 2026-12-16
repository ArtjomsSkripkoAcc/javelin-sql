package io.github.javelinsql.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.javelinsql.execution.DatabaseCatalog;
import io.github.javelinsql.execution.NaiveRowExecutor;
import io.github.javelinsql.execution.QueryExecutionException;
import io.github.javelinsql.execution.QueryResult;
import io.github.javelinsql.sql.SqlParseException;
import io.github.javelinsql.sql.SqlParser;
import io.github.javelinsql.storage.RowTable;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Embedded HTTP server exposing the SQL workbench UI and a small JSON API.
 *
 * <p>Endpoints:
 * <ul>
 *     <li>{@code GET /} - workbench UI from classpath {@code /web/index.html}</li>
 *     <li>{@code GET /api/tables} - registered tables with row counts and column schemas</li>
 *     <li>{@code POST /api/query} - executes the SQL in the request body (UTF-8 text). Success returns
 *     {@code columns}, {@code rows} (at most {@value #MAX_DISPLAY_ROWS}), {@code rowCount}, {@code totalMatchedRows},
 *     {@code truncated} and {@code executionTimeMicros}. Parse or execution errors return HTTP 400 with an
 *     {@code error} message (plus {@code position} for parse errors).</li>
 * </ul>
 *
 * <p>The server binds to the loopback interface only, since it executes arbitrary queries. Requests are handled on
 * virtual threads; the catalog must not be modified while the server is running.
 */
public class EmbeddedHttpServer {

    public static final int DEFAULT_PORT = 8080;
    public static final int MAX_DISPLAY_ROWS = 500;
    static final int MAX_QUERY_BYTES = 64 * 1024;

    private static final System.Logger LOGGER = System.getLogger(EmbeddedHttpServer.class.getName());
    private static final String INDEX_RESOURCE = "/web/index.html";
    private static final String JSON_TYPE = "application/json; charset=utf-8";
    private static final String HTML_TYPE = "text/html; charset=utf-8";

    private final DatabaseCatalog catalog;
    private final NaiveRowExecutor executor;
    private final byte[] indexHtml;
    private final HttpServer server;
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * Creates a server on {@link #DEFAULT_PORT}.
     */
    public EmbeddedHttpServer(DatabaseCatalog catalog) {
        this(catalog, DEFAULT_PORT);
    }

    /**
     * @param catalog tables available to queries
     * @param port    TCP port on loopback interface; 0 picks a free port
     * @throws UncheckedIOException if the port cannot be bound
     */
    public EmbeddedHttpServer(DatabaseCatalog catalog, int port) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.executor = new NaiveRowExecutor(catalog);
        this.indexHtml = loadIndexHtml();
        try {
            this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to bind HTTP server to port " + port, e);
        }
        server.setExecutor(threads);
        server.createContext("/", this::handleIndex);
        server.createContext("/api/tables", this::handleTables);
        server.createContext("/api/query", this::handleQuery);
    }

    private static byte[] loadIndexHtml() {
        try (InputStream in = EmbeddedHttpServer.class.getResourceAsStream(INDEX_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource " + INDEX_RESOURCE);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + INDEX_RESOURCE, e);
        }
    }

    public void start() {
        server.start();
    }

    /**
     * Stops accepting requests and closes open exchanges.
     */
    public void stop() {
        server.stop(0);
        threads.shutdown();
    }

    /**
     * @return actual bound port (useful when constructed with port 0)
     */
    public int getPort() {
        return server.getAddress().getPort();
    }

    /**
     * @return base URL of the server, e.g. {@code http://localhost:8080}
     */
    public String getUrl() {
        return "http://localhost:" + getPort();
    }

    private void handleIndex(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!"/".equals(exchange.getRequestURI().getPath())) {
                sendError(exchange, 404, "Not found");
            } else if (requireMethod(exchange, "GET")) {
                send(exchange, 200, HTML_TYPE, indexHtml);
            }
        }
    }

    private void handleTables(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!requireExactPath(exchange, "/api/tables") || !requireMethod(exchange, "GET")) {
                return;
            }
            var tables = new ArrayList<Map<String, Object>>();
            for (var table : catalog.getAllTables()) {
                tables.add(describe(table));
            }
            sendJson(exchange, 200, Map.of("tables", tables));
        }
    }

    private static Map<String, Object> describe(RowTable table) {
        var columns = table.getSchema().columns().stream()
                .map(c -> orderedMap("name", c.name(), "type", c.type()))
                .toList();
        var result = orderedMap("name", table.getTableName(), "rowCount", table.rowCount());
        result.put("columns", columns);
        return result;
    }

    private void handleQuery(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!requireExactPath(exchange, "/api/query") || !requireMethod(exchange, "POST")) {
                return;
            }
            byte[] body = exchange.getRequestBody().readNBytes(MAX_QUERY_BYTES + 1);
            if (body.length > MAX_QUERY_BYTES) {
                sendError(exchange, 413, "Query exceeds %d bytes".formatted(MAX_QUERY_BYTES));
                return;
            }
            var sql = new String(body, StandardCharsets.UTF_8).strip();
            if (sql.isEmpty()) {
                sendError(exchange, 400, "Query must not be empty");
                return;
            }
            try {
                var result = executor.execute(SqlParser.parse(sql));
                sendJson(exchange, 200, toJson(result));
            } catch (SqlParseException e) {
                var error = orderedMap("error", e.getMessage(), "position", e.getPosition());
                sendJson(exchange, 400, error);
            } catch (QueryExecutionException e) {
                sendError(exchange, 400, e.getMessage());
            } catch (RuntimeException e) {
                LOGGER.log(System.Logger.Level.ERROR, "Query execution failed unexpectedly", e);
                sendError(exchange, 500, "Internal server error");
            }
        }
    }

    private static Map<String, Object> toJson(QueryResult result) {
        var columns = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < result.columnNames().size(); i++) {
            columns.add(orderedMap("name", result.columnNames().get(i), "type", result.columnTypes().get(i)));
        }
        List<Object[]> rows = result.rows();
        boolean truncated = rows.size() > MAX_DISPLAY_ROWS;
        if (truncated) {
            rows = rows.subList(0, MAX_DISPLAY_ROWS);
        }
        var json = new LinkedHashMap<String, Object>();
        json.put("columns", columns);
        json.put("rows", rows);
        json.put("rowCount", result.rowCount());
        json.put("totalMatchedRows", result.totalMatchedRows());
        json.put("truncated", truncated);
        json.put("executionTimeMicros", result.executionTimeMicros());
        return json;
    }

    private static boolean requireExactPath(HttpExchange exchange, String path) throws IOException {
        if (!path.equals(exchange.getRequestURI().getPath())) {
            sendError(exchange, 404, "Not found");
            return false;
        }
        return true;
    }

    private static boolean requireMethod(HttpExchange exchange, String method) throws IOException {
        if (!method.equals(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", method);
            sendError(exchange, 405, "Method not allowed");
            return false;
        }
        return true;
    }

    private static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, Map.of("error", message));
    }

    private static void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        send(exchange, status, JSON_TYPE, JsonWriter.toJson(body).getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        var headers = exchange.getResponseHeaders();
        headers.set("Content-Type", contentType);
        headers.set("Cache-Control", "no-store");
        headers.set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private static Map<String, Object> orderedMap(String k1, Object v1, String k2, Object v2) {
        var map = new LinkedHashMap<String, Object>();
        map.put(k1, v1);
        map.put(k2, v2);
        return map;
    }
}
