package io.github.javelinsql.sql;

import java.util.Objects;
import java.util.Set;

/**
 * Comparison between two operands.
 *
 * @param left     left operand
 * @param operator one of {@code =, !=, <, <=, >, >=}; {@code <>} is normalized to {@code !=}
 * @param right    right operand
 */
public record BinaryExpr(Expression left, String operator, Expression right) implements Expression {

    /** Supported comparison operators. */
    public static final Set<String> OPERATORS = Set.of("=", "!=", "<", "<=", ">", ">=");

    public BinaryExpr {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
        if (!OPERATORS.contains(operator)) {
            throw new IllegalArgumentException("Unsupported comparison operator: " + operator);
        }
    }
}
