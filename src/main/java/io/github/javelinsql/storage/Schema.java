package io.github.javelinsql.storage;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Ordered, immutable list of column definitions describing a table.
 *
 * <p>Column names are unique case-insensitively, and lookups by name are case-insensitive.
 *
 * @param columns column definitions in table order
 */
public record Schema(List<ColumnDef> columns) {

    public Schema {
        Objects.requireNonNull(columns, "columns");
        columns = List.copyOf(columns);
        var seen = new HashSet<String>();
        for (var column : columns) {
            if (!seen.add(normalize(column.name()))) {
                throw new IllegalArgumentException("Duplicate column name: " + column.name());
            }
        }
    }

    /**
     * Convenience factory.
     *
     * @param columns column definitions in table order
     * @return new schema
     */
    public static Schema of(ColumnDef... columns) {
        return new Schema(List.of(columns));
    }

    /**
     * @return number of columns
     */
    public int size() {
        return columns.size();
    }

    /**
     * Finds the position of a column by name, ignoring case.
     *
     * @param name column name
     * @return zero-based column index
     * @throws IllegalArgumentException if no such column exists
     */
    public int getColumnIndex(String name) {
        Objects.requireNonNull(name, "name");
        var target = normalize(name);
        for (int i = 0; i < columns.size(); i++) {
            if (normalize(columns.get(i).name()).equals(target)) {
                return i;
            }
        }
        throw new IllegalArgumentException("Unknown column: " + name);
    }

    /**
     * Finds a column definition by name, ignoring case.
     *
     * @param name column name
     * @return column definition
     * @throws IllegalArgumentException if no such column exists
     */
    public ColumnDef getColumn(String name) {
        return columns.get(getColumnIndex(name));
    }

    private static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
