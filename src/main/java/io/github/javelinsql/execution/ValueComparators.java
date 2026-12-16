package io.github.javelinsql.execution;

import io.github.javelinsql.storage.ColumnType;

import java.util.Comparator;

/**
 * Value comparison rules shared by filtering and sorting.
 */
final class ValueComparators {

    private ValueComparators() {
    }

    /**
     * Compares two numbers. Integral values ({@link Integer}, {@link Long}) compare exactly as {@code long};
     * any other combination compares via {@link Number#doubleValue()}.
     */
    static int compareNumbers(Number a, Number b) {
        if (isIntegral(a) && isIntegral(b)) {
            return Long.compare(a.longValue(), b.longValue());
        }
        return Double.compare(a.doubleValue(), b.doubleValue());
    }

    private static boolean isIntegral(Number n) {
        return n instanceof Long || n instanceof Integer;
    }

    /**
     * Builds a row comparator for ORDER BY. Ascending order places nulls last; descending order is its exact
     * reverse and therefore places nulls first.
     *
     * @param columnIndex index of sort column in row arrays
     * @param type        type of sort column
     * @param ascending   sort direction
     * @return row comparator
     */
    static Comparator<Object[]> rowComparator(int columnIndex, ColumnType type, boolean ascending) {
        Comparator<Object> values = Comparator.nullsLast(valueComparator(type));
        Comparator<Object[]> rows = (a, b) -> values.compare(a[columnIndex], b[columnIndex]);
        return ascending ? rows : rows.reversed();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Comparator<Object> valueComparator(ColumnType type) {
        return switch (type) {
            case INT, LONG, DOUBLE -> (a, b) -> compareNumbers((Number) a, (Number) b);
            case STRING, BOOLEAN -> (a, b) -> ((Comparable) a).compareTo(b);
        };
    }
}
