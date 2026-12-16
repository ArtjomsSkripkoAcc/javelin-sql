package io.github.javelinsql.storage;

import java.util.Objects;

/**
 * Definition of a single table column.
 *
 * @param name column name, non-blank
 * @param type column data type, non-null
 */
public record ColumnDef(String name, ColumnType type) {

    public ColumnDef {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Column name must not be blank");
        }
    }
}
