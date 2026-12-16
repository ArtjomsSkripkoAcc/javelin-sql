package io.github.javelinsql.sql;

import java.util.Objects;

/**
 * Constant value.
 *
 * @param value {@link Long} for integer literals, {@link Double} for decimal literals, {@link String} for string
 *              literals or {@link Boolean} for {@code TRUE}/{@code FALSE}
 */
public record Literal(Object value) implements Expression {

    public Literal {
        Objects.requireNonNull(value, "value");
    }
}
