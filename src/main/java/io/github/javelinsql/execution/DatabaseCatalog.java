package io.github.javelinsql.execution;

import io.github.javelinsql.storage.RowTable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Registry of tables available to queries. Table names are matched case-insensitively.
 *
 * <p>Not thread-safe.
 */
public class DatabaseCatalog {

    private final Map<String, RowTable> tables = new LinkedHashMap<>();

    /**
     * @param table table to register
     * @throws IllegalArgumentException if a table with the same name (ignoring case) is already registered
     */
    public void registerTable(RowTable table) {
        Objects.requireNonNull(table, "table");
        var key = normalize(table.getTableName());
        if (tables.containsKey(key)) {
            throw new IllegalArgumentException("Table already registered: " + table.getTableName());
        }
        tables.put(key, table);
    }

    /**
     * @param name table name, case-insensitive
     * @return registered table
     * @throws QueryExecutionException if no such table is registered
     */
    public RowTable getTable(String name) {
        Objects.requireNonNull(name, "name");
        var table = tables.get(normalize(name));
        if (table == null) {
            throw new QueryExecutionException("Unknown table: " + name);
        }
        return table;
    }

    /**
     * @return unmodifiable view of registered tables in registration order
     */
    public Collection<RowTable> getAllTables() {
        return Collections.unmodifiableCollection(tables.values());
    }

    private static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
