package io.github.javelinsql.execution;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.javelinsql.sql.SqlParser;
import io.github.javelinsql.storage.ColumnDef;
import io.github.javelinsql.storage.ColumnType;
import io.github.javelinsql.storage.DataGenerator;
import io.github.javelinsql.storage.RowTable;
import io.github.javelinsql.storage.Schema;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NaiveRowExecutorTest {

    private NaiveRowExecutor executor;
    private RowTable items;

    @BeforeEach
    void setUp() {
        items = new RowTable("items", Schema.of(
                new ColumnDef("id", ColumnType.LONG),
                new ColumnDef("name", ColumnType.STRING),
                new ColumnDef("price", ColumnType.DOUBLE),
                new ColumnDef("qty", ColumnType.INT),
                new ColumnDef("active", ColumnType.BOOLEAN)));
        items.addRow(new Object[]{1L, "apple", 1.5, 10, true});
        items.addRow(new Object[]{2L, "banana", 0.5, 3, false});
        items.addRow(new Object[]{3L, null, 2.0, null, true});
        items.addRow(new Object[]{4L, "cherry", null, 7, null});
        items.addRow(new Object[]{5L, "date", 3.0, 3, true});

        var catalog = new DatabaseCatalog();
        catalog.registerTable(items);
        catalog.registerTable(DataGenerator.generateOrders(1_000, 42));
        executor = new NaiveRowExecutor(catalog);
    }

    @Test
    void selectAllReturnsAllColumnsAndRowsAsCopies() {
        var result = run("SELECT * FROM ITEMS");

        assertEquals(List.of("id", "name", "price", "qty", "active"), result.columnNames());
        assertEquals(List.of(ColumnType.LONG, ColumnType.STRING, ColumnType.DOUBLE, ColumnType.INT, ColumnType.BOOLEAN),
                result.columnTypes());
        assertEquals(5, result.rowCount());
        assertEquals(5, result.totalMatchedRows());
        assertArrayEquals(items.getRows().getFirst(), result.rows().getFirst());
        assertNotSame(items.getRows().getFirst(), result.rows().getFirst());
        assertTrue(result.executionTimeMicros() >= 0);
    }

    @Test
    void projectsColumnsInRequestedOrderUsingSchemaNames() {
        var result = run("SELECT QTY, id FROM items WHERE id = 1");

        assertEquals(List.of("qty", "id"), result.columnNames());
        assertArrayEquals(new Object[]{10, 1L}, result.rows().getFirst());
    }

    @Test
    void comparesMixedNumericTypes() {
        assertEquals(List.of(1L, 5L), ids("SELECT id FROM items WHERE qty > 2.5 AND price >= 1"));
        assertEquals(List.of(3L), ids("SELECT id FROM items WHERE price = 2"));
        assertEquals(List.of(2L, 5L), ids("SELECT id FROM items WHERE qty = 3"));
    }

    @Test
    void integralComparisonsAreExactForLargeLongs() {
        var table = new RowTable("big", Schema.of(new ColumnDef("n", ColumnType.LONG)));
        table.addRow(new Object[]{Long.MAX_VALUE});
        var catalog = new DatabaseCatalog();
        catalog.registerTable(table);

        var result = new NaiveRowExecutor(catalog).execute(SqlParser.parse("SELECT n FROM big WHERE n = 9223372036854775806"));

        assertEquals(0, result.rowCount());
    }

    @Test
    void comparesStringsAndBooleans() {
        assertEquals(List.of(4L, 5L), ids("SELECT id FROM items WHERE name > 'banana'"));
        assertEquals(List.of(2L), ids("SELECT id FROM items WHERE active = FALSE"));
        assertEquals(List.of(1L, 3L, 5L), ids("SELECT id FROM items WHERE active"));
    }

    @Test
    void nullComparisonsAreUnknownAndNeverMatch() {
        assertEquals(List.of(1L, 2L, 4L, 5L), ids("SELECT id FROM items WHERE name != 'x'"));
        assertEquals(List.of(1L, 2L, 4L, 5L), ids("SELECT id FROM items WHERE NOT name = 'x'"));
        assertEquals(List.of(), ids("SELECT id FROM items WHERE NOT price > -1 AND id = 4"));
    }

    @Test
    void logicalOperatorsFollowThreeValuedLogic() {
        // unknown OR true = true
        assertEquals(List.of(4L), ids("SELECT id FROM items WHERE id = 4 AND (price > 0 OR name = 'cherry')"));
        // unknown OR false = unknown
        assertEquals(List.of(), ids("SELECT id FROM items WHERE id = 4 AND (price > 0 OR id = 0)"));
        // unknown AND false = false, so NOT(...) = true
        assertEquals(List.of(4L), ids("SELECT id FROM items WHERE id = 4 AND NOT (price > 0 AND id = 0)"));
        // unknown AND true = unknown, so NOT(...) is unknown
        assertEquals(List.of(), ids("SELECT id FROM items WHERE id = 4 AND NOT (price > 0 AND id = 4)"));
    }

    @Test
    void ordersWithNullsLastAscendingAndFirstDescending() {
        assertEquals(Arrays.asList(2L, 1L, 3L, 5L, 4L), ids("SELECT id FROM items ORDER BY price"));
        assertEquals(Arrays.asList(4L, 5L, 3L, 1L, 2L), ids("SELECT id FROM items ORDER BY price DESC"));
        assertEquals(Arrays.asList(1L, 2L, 4L, 5L, 3L), ids("SELECT id FROM items ORDER BY name ASC"));
    }

    @Test
    void orderingIsStableAndMayUseUnselectedColumn() {
        assertEquals(List.of(2L, 5L, 4L, 1L, 3L), ids("SELECT id FROM items ORDER BY qty"));
    }

    @Test
    void limitAppliesAfterSortAndTotalMatchedCountsAllMatches() {
        var result = run("SELECT id FROM items WHERE active ORDER BY id DESC LIMIT 2");

        assertEquals(3, result.totalMatchedRows());
        assertEquals(List.of(5L, 3L), result.rows().stream().map(row -> row[0]).toList());
        assertEquals(0, run("SELECT id FROM items LIMIT 0").rowCount());
        assertEquals(5, run("SELECT id FROM items LIMIT 100").rowCount());
    }

    @Test
    void worksOnGeneratedOrders() {
        var result = run("SELECT id, amount FROM orders WHERE region = 'NORTH' AND is_priority ORDER BY amount DESC LIMIT 3");

        assertEquals(3, result.rowCount());
        assertTrue(result.totalMatchedRows() > 3);
        var amounts = result.rows().stream().map(row -> (Double) row[1]).toList();
        assertTrue(amounts.get(0) >= amounts.get(1) && amounts.get(1) >= amounts.get(2));
    }

    @Test
    void rejectsUnknownTableAndColumns() {
        assertError("SELECT * FROM nope", "Unknown table: nope");
        assertError("SELECT nope FROM items", "Unknown column: nope");
        assertError("SELECT id FROM items WHERE nope = 1", "Unknown column: nope");
        assertError("SELECT id FROM items ORDER BY nope", "Unknown column: nope");
    }

    @Test
    void rejectsTypeErrorsEvenWithoutRows() {
        assertError("SELECT id FROM items WHERE name = 1", "Cannot compare STRING with NUMBER using '='");
        assertError("SELECT id FROM items WHERE active < 'x'", "Cannot compare BOOLEAN with STRING using '<'");
        assertError("SELECT id FROM items WHERE price", "WHERE clause must be BOOLEAN but is NUMBER");
        assertError("SELECT id FROM items WHERE active AND name", "AND operand must be BOOLEAN but is STRING");
        assertError("SELECT id FROM items WHERE NOT qty", "NOT operand must be BOOLEAN but is NUMBER");
    }

    private QueryResult run(String sql) {
        return executor.execute(SqlParser.parse(sql));
    }

    private List<Object> ids(String sql) {
        return run(sql).rows().stream().map(row -> row[0]).toList();
    }

    private void assertError(String sql, String message) {
        var ex = assertThrows(QueryExecutionException.class, () -> run(sql));
        assertEquals(message, ex.getMessage(), sql);
    }
}
