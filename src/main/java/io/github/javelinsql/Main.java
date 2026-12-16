package io.github.javelinsql;

import io.github.javelinsql.execution.DatabaseCatalog;
import io.github.javelinsql.storage.CsvLoader;
import io.github.javelinsql.storage.DataGenerator;
import io.github.javelinsql.web.EmbeddedHttpServer;

import java.nio.file.Path;

/**
 * Application entry point.
 *
 * <p>Usage: {@code java -jar javelin-sql.jar [file.csv ...]}
 *
 * <p>Registers the generated {@code orders} table plus one table per CSV argument (named after the file), then
 * serves the SQL workbench on {@code http://localhost:8080}.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        var catalog = new DatabaseCatalog();
        catalog.registerTable(DataGenerator.generateOrders());
        System.out.printf("Generated table 'orders' with %,d rows%n", DataGenerator.DEFAULT_ROW_COUNT);

        var loader = new CsvLoader();
        for (var arg : args) {
            try {
                var table = loader.load(Path.of(arg));
                catalog.registerTable(table);
                System.out.printf("Loaded table '%s' with %,d rows from %s%n", table.getTableName(), table.rowCount(), arg);
            } catch (RuntimeException e) {
                System.err.printf("Failed to load %s: %s%n", arg, e.getMessage());
                System.exit(1);
            }
        }

        var server = new EmbeddedHttpServer(catalog, EmbeddedHttpServer.DEFAULT_PORT);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        System.out.println("JavelinSQL workbench running at " + server.getUrl());
    }
}
