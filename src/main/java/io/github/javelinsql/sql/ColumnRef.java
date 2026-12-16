package io.github.javelinsql.sql;

import java.util.Objects;

/**
 * Reference to a table column by name. Resolution against a schema is case-insensitive.
 *
 * @param name column name as written in the query
 */
public record ColumnRef(String name) implements Expression {

    public ColumnRef {
        Objects.requireNonNull(name, "name");
    }
}
