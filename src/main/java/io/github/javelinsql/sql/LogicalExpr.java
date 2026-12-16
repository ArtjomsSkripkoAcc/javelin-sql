package io.github.javelinsql.sql;

import java.util.Objects;

/**
 * Logical conjunction or disjunction.
 *
 * @param left     left operand
 * @param operator {@value #AND} or {@value #OR}
 * @param right    right operand
 */
public record LogicalExpr(Expression left, String operator, Expression right) implements Expression {

    public static final String AND = "AND";
    public static final String OR = "OR";

    public LogicalExpr {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
        if (!AND.equals(operator) && !OR.equals(operator)) {
            throw new IllegalArgumentException("Unsupported logical operator: " + operator);
        }
    }
}
