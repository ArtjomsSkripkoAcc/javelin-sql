package io.github.javelinsql.sql;

/**
 * Node of a WHERE clause expression tree.
 */
public sealed interface Expression permits ColumnRef, Literal, BinaryExpr, LogicalExpr, NotExpr {
}
