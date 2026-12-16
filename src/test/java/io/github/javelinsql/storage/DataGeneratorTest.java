package io.github.javelinsql.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DataGeneratorTest {

    @Test
    void defaultOrdersTableHasExpectedShape() {
        var table = DataGenerator.generateOrders();

        assertEquals("orders", table.getTableName());
        assertEquals(100_000, table.rowCount());
        assertEquals(DataGenerator.ORDERS_SCHEMA, table.getSchema());
        assertEquals(1L, table.getRows().getFirst()[0]);
        assertEquals(100_000L, table.getRows().getLast()[0]);
    }

    @Test
    void sameSeedProducesIdenticalRows() {
        var first = DataGenerator.generateOrders(1_000, 42);
        var second = DataGenerator.generateOrders(1_000, 42);

        for (int i = 0; i < first.rowCount(); i++) {
            assertArrayEquals(first.getRows().get(i), second.getRows().get(i));
        }
    }

    @Test
    void valuesAreWithinExpectedRanges() {
        var table = DataGenerator.generateOrders(10_000, 42);
        var schema = table.getSchema();
        int amount = schema.getColumnIndex("amount");
        int quantity = schema.getColumnIndex("quantity");
        int priority = schema.getColumnIndex("is_priority");

        long priorityCount = 0;
        for (var row : table.getRows()) {
            assertTrue((double) row[amount] > 0);
            int q = (int) row[quantity];
            assertTrue(q >= 1 && q <= 10);
            if ((boolean) row[priority]) {
                priorityCount++;
            }
        }
        assertTrue(priorityCount > 0 && priorityCount < table.rowCount() / 2);
    }
}
