package io.github.javelinsql.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.javelinsql.execution.DatabaseCatalog;
import io.github.javelinsql.storage.ColumnDef;
import io.github.javelinsql.storage.ColumnType;
import io.github.javelinsql.storage.DataGenerator;
import io.github.javelinsql.storage.RowTable;
import io.github.javelinsql.storage.Schema;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EmbeddedHttpServerTest {

    private final HttpClient client = HttpClient.newHttpClient();
    private EmbeddedHttpServer server;

    @BeforeEach
    void setUp() {
        var catalog = new DatabaseCatalog();
        catalog.registerTable(DataGenerator.generateOrders(1_000, 42));
        var notes = new RowTable("notes", Schema.of(new ColumnDef("text", ColumnType.STRING)));
        notes.addRow(new Object[]{"say \"hi\"\n"});
        notes.addRow(new Object[]{null});
        catalog.registerTable(notes);
        server = new EmbeddedHttpServer(catalog, 0);
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    @Test
    void servesIndexHtml() throws Exception {
        var response = get("/");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("text/html"));
        assertTrue(response.body().contains("JavelinSQL"));
    }

    @Test
    void listsTablesWithSchemas() throws Exception {
        var response = get("/api/tables");

        assertEquals(200, response.statusCode());
        assertEquals("{\"tables\":["
                + "{\"name\":\"orders\",\"rowCount\":1000,\"columns\":["
                + "{\"name\":\"id\",\"type\":\"LONG\"},{\"name\":\"region\",\"type\":\"STRING\"},"
                + "{\"name\":\"category\",\"type\":\"STRING\"},{\"name\":\"amount\",\"type\":\"DOUBLE\"},"
                + "{\"name\":\"quantity\",\"type\":\"INT\"},{\"name\":\"is_priority\",\"type\":\"BOOLEAN\"}]},"
                + "{\"name\":\"notes\",\"rowCount\":2,\"columns\":[{\"name\":\"text\",\"type\":\"STRING\"}]}]}",
                response.body());
    }

    @Test
    void executesQueryAndEscapesValues() throws Exception {
        var response = post("/api/query", "SELECT text FROM notes");

        assertEquals(200, response.statusCode());
        var body = response.body();
        assertTrue(body.startsWith("{\"columns\":[{\"name\":\"text\",\"type\":\"STRING\"}],"
                + "\"rows\":[[\"say \\\"hi\\\"\\n\"],[null]],\"rowCount\":2,\"totalMatchedRows\":2,\"truncated\":false,"
                + "\"executionTimeMicros\":"), body);
    }

    @Test
    void capsDisplayedRowsButReportsTotals() throws Exception {
        var body = post("/api/query", "SELECT id FROM orders").body();

        assertEquals(EmbeddedHttpServer.MAX_DISPLAY_ROWS, countOccurrences(body, "],[") + 1);
        assertTrue(body.contains("\"rowCount\":1000,\"totalMatchedRows\":1000,\"truncated\":true"), body);
    }

    @Test
    void reportsParseErrorsWithPosition() throws Exception {
        var response = post("/api/query", "SELECT FROM orders");

        assertEquals(400, response.statusCode());
        assertEquals("{\"error\":\"Expected column name or '*' but found 'FROM' at position 7\",\"position\":7}", response.body());
    }

    @Test
    void reportsExecutionErrors() throws Exception {
        var response = post("/api/query", "SELECT nope FROM orders");

        assertEquals(400, response.statusCode());
        assertEquals("{\"error\":\"Unknown column: nope\"}", response.body());
    }

    @Test
    void rejectsEmptyAndOversizedQueries() throws Exception {
        assertEquals(400, post("/api/query", "   ").statusCode());
        assertEquals(413, post("/api/query", "x".repeat(EmbeddedHttpServer.MAX_QUERY_BYTES + 1)).statusCode());
    }

    @Test
    void rejectsWrongMethodsAndUnknownPaths() throws Exception {
        var wrongMethod = get("/api/query");
        assertEquals(405, wrongMethod.statusCode());
        assertEquals("POST", wrongMethod.headers().firstValue("Allow").orElseThrow());
        assertEquals(405, post("/api/tables", "").statusCode());
        assertEquals(404, get("/missing").statusCode());
        assertEquals(404, get("/api/tables/extra").statusCode());
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return client.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(uri(path)).POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create(server.getUrl() + path);
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        for (int i = text.indexOf(token); i >= 0; i = text.indexOf(token, i + 1)) {
            count++;
        }
        return count;
    }
}
