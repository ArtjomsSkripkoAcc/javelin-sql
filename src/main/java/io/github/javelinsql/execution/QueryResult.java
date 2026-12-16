package io.github.javelinsql.execution;

import io.github.javelinsql.storage.ColumnType;

import java.util.List;
import java.util.Objects;

/**
 * Result of executing a query.
 *
 * @param columnNames         output column names, in projection order
 * @param columnTypes         output column types, parallel to {@code columnNames}
 * @param rows                output rows; each array is parallel to {@code columnNames}
 * @param executionTimeMicros wall-clock execution time in microseconds
 * @param totalMatchedRows    number of rows matching WHERE before LIMIT was applied
 */
public record QueryResult(
        List<String> columnNames,
        List<ColumnType> columnTypes,
        List<Object[]> rows,
        long executionTimeMicros,
        int totalMatchedRows) {

    public QueryResult {
        columnNames = List.copyOf(Objects.requireNonNull(columnNames, "columnNames"));
        columnTypes = List.copyOf(Objects.requireNonNull(columnTypes, "columnTypes"));
        rows = List.copyOf(Objects.requireNonNull(rows, "rows"));
        if (columnNames.size() != columnTypes.size()) {
            throw new IllegalArgumentException("columnNames and columnTypes must have the same size");
        }
    }

    /**
     * @return number of returned rows (after LIMIT)
     */
    public int rowCount() {
        return rows.size();
    }
}
