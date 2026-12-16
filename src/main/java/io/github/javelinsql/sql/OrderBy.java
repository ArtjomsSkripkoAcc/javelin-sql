package io.github.javelinsql.sql;

import java.util.Objects;

/**
 * ORDER BY clause.
 *
 * @param column    column to sort by
 * @param ascending {@code true} for ASC (default), {@code false} for DESC
 */
public record OrderBy(String column, boolean ascending) {

    public OrderBy {
        Objects.requireNonNull(column, "column");
    }
}
