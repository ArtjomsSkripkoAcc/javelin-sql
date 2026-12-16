package io.github.javelinsql.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.javelinsql.storage.ColumnDef;
import io.github.javelinsql.storage.ColumnType;
import io.github.javelinsql.storage.RowTable;
import io.github.javelinsql.storage.Schema;

import java.util.List;

import org.junit.jupiter.api.Test;

class DatabaseCatalogTest {

    private final DatabaseCatalog catalog = new DatabaseCatalog();

    @Test
    void looksUpTablesCaseInsensitively() {
        var orders = table("Orders");
        catalog.registerTable(orders);

        assertSame(orders, catalog.getTable("ORDERS"));
        assertEquals(List.of(orders), List.copyOf(catalog.getAllTables()));
    }

    @Test
    void unknownTableThrows() {
        var ex = assertThrows(QueryExecutionException.class, () -> catalog.getTable("missing"));
        assertEquals("Unknown table: missing", ex.getMessage());
    }

    @Test
    void duplicateRegistrationRejected() {
        catalog.registerTable(table("t"));
        assertThrows(IllegalArgumentException.class, () -> catalog.registerTable(table("T")));
    }

    private static RowTable table(String name) {
        return new RowTable(name, Schema.of(new ColumnDef("id", ColumnType.LONG)));
    }
}
