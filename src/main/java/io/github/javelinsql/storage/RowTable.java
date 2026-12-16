package io.github.javelinsql.storage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Naive in-memory, row-oriented table.
 *
 * <p>Each row is an {@code Object[]} whose positions correspond to {@link Schema#columns()}. Values are boxed
 * Java objects matching {@link ColumnType#javaType()}, or {@code null}.
 *
 * <p>Access goes through {@link #addRow(Object[])}, {@link #getRows()} and {@link #rowCount()} so that the
 * underlying layout can later be swapped for a columnar one without changing callers.
 *
 * <p>Not thread-safe.
 */
public class RowTable {

    private final String tableName;
    private final Schema schema;
    private final List<Object[]> rows = new ArrayList<>();

    /**
     * @param tableName table name, non-null
     * @param schema    table schema, non-null
     */
    public RowTable(String tableName, Schema schema) {
        this.tableName = Objects.requireNonNull(tableName, "tableName");
        this.schema = Objects.requireNonNull(schema, "schema");
    }

    public String getTableName() {
        return tableName;
    }

    public Schema getSchema() {
        return schema;
    }

    /**
     * Appends a row.
     *
     * @param row values in schema column order
     * @throws IllegalArgumentException if row length differs from schema size or a value has the wrong type
     */
    public void addRow(Object[] row) {
        Objects.requireNonNull(row, "row");
        if (row.length != schema.size()) {
            throw new IllegalArgumentException(
                    "Row has %d values but schema of '%s' has %d columns".formatted(row.length, tableName, schema.size()));
        }
        for (int i = 0; i < row.length; i++) {
            var column = schema.columns().get(i);
            if (!column.type().accepts(row[i])) {
                throw new IllegalArgumentException("Column '%s' expects %s but got %s"
                        .formatted(column.name(), column.type(), row[i].getClass().getSimpleName()));
            }
        }
        rows.add(row);
    }

    /**
     * @return unmodifiable view of the rows; row arrays themselves must not be mutated by callers
     */
    public List<Object[]> getRows() {
        return Collections.unmodifiableList(rows);
    }

    public int rowCount() {
        return rows.size();
    }

    @Override
    public String toString() {
        return "RowTable[name=%s, columns=%d, rows=%d]".formatted(tableName, schema.size(), rows.size());
    }
}
