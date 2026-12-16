package io.github.javelinsql.execution;

import io.github.javelinsql.storage.Schema;

/**
 * Resolves column names against a schema, translating lookup failures into {@link QueryExecutionException}.
 */
final class ColumnResolver {

    private ColumnResolver() {
    }

    /**
     * @param schema schema to search
     * @param name   column name, case-insensitive
     * @return zero-based column index
     * @throws QueryExecutionException if no such column exists
     */
    static int resolve(Schema schema, String name) {
        try {
            return schema.getColumnIndex(name);
        } catch (IllegalArgumentException e) {
            throw new QueryExecutionException("Unknown column: " + name, e);
        }
    }
}
