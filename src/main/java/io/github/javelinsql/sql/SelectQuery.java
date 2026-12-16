package io.github.javelinsql.sql;

import java.util.List;
import java.util.Objects;

/**
 * Parsed {@code SELECT} statement.
 *
 * @param columns     selected column names in query order; empty when {@code selectAll} is set
 * @param selectAll   {@code true} for {@code SELECT *}
 * @param tableName   table in FROM clause
 * @param whereClause filter condition, or {@code null} if absent
 * @param orderBy     sort specification, or {@code null} if absent
 * @param limit       max number of rows (non-negative), or {@code null} if absent
 */
public record SelectQuery(
        List<String> columns,
        boolean selectAll,
        String tableName,
        Expression whereClause,
        OrderBy orderBy,
        Integer limit) {

    public SelectQuery {
        columns = List.copyOf(Objects.requireNonNull(columns, "columns"));
        Objects.requireNonNull(tableName, "tableName");
        if (selectAll != columns.isEmpty()) {
            throw new IllegalArgumentException("Either selectAll or a non-empty column list must be given");
        }
        if (limit != null && limit < 0) {
            throw new IllegalArgumentException("limit must not be negative");
        }
    }
}
