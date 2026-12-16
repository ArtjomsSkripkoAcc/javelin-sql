package io.github.javelinsql.sql;

import java.util.Objects;

/**
 * Logical negation ({@code NOT operand}).
 *
 * @param operand negated expression
 */
public record NotExpr(Expression operand) implements Expression {

    public NotExpr {
        Objects.requireNonNull(operand, "operand");
    }
}
