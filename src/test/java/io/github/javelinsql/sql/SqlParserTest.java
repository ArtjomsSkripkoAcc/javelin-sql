package io.github.javelinsql.sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class SqlParserTest {

    @Test
    void parsesSelectAll() {
        var query = SqlParser.parse("SELECT * FROM orders");

        assertEquals(new SelectQuery(List.of(), true, "orders", null, null, null), query);
    }

    @Test
    void parsesFullQuery() {
        var query = SqlParser.parse("select id, amount from orders where amount >= 10.5 order by amount desc limit 5");

        assertEquals(List.of("id", "amount"), query.columns());
        assertEquals(false, query.selectAll());
        assertEquals(new BinaryExpr(new ColumnRef("amount"), ">=", new Literal(10.5)), query.whereClause());
        assertEquals(new OrderBy("amount", false), query.orderBy());
        assertEquals(5, query.limit());
    }

    @Test
    void orderByDefaultsToAscending() {
        assertTrue(SqlParser.parse("SELECT * FROM t ORDER BY a").orderBy().ascending());
        assertTrue(SqlParser.parse("SELECT * FROM t ORDER BY a ASC").orderBy().ascending());
    }

    @Test
    void andBindsTighterThanOr() {
        var where = SqlParser.parse("SELECT * FROM t WHERE a = 1 OR b = 2 AND c = 3").whereClause();

        assertEquals(new LogicalExpr(
                eq("a", 1L),
                "OR",
                new LogicalExpr(eq("b", 2L), "AND", eq("c", 3L))), where);
    }

    @Test
    void logicalOperatorsAreLeftAssociative() {
        var where = SqlParser.parse("SELECT * FROM t WHERE a = 1 AND b = 2 AND c = 3").whereClause();

        assertEquals(new LogicalExpr(
                new LogicalExpr(eq("a", 1L), "AND", eq("b", 2L)),
                "AND",
                eq("c", 3L)), where);
    }

    @Test
    void parenthesesOverridePrecedence() {
        var where = SqlParser.parse("SELECT * FROM t WHERE (a = 1 OR b = 2) AND c = 3").whereClause();

        assertEquals(new LogicalExpr(
                new LogicalExpr(eq("a", 1L), "OR", eq("b", 2L)),
                "AND",
                eq("c", 3L)), where);
    }

    @Test
    void notBindsTighterThanAndButLooserThanComparison() {
        var where = SqlParser.parse("SELECT * FROM t WHERE NOT a = 1 AND b").whereClause();

        assertEquals(new LogicalExpr(new NotExpr(eq("a", 1L)), "AND", new ColumnRef("b")), where);
    }

    @Test
    void parsesLiteralsAndNormalizesNotEquals() {
        var where = SqlParser.parse(
                "SELECT * FROM t WHERE region <> 'EU' OR flag = TRUE OR flag != false OR n < -3").whereClause();

        assertEquals(new LogicalExpr(
                new LogicalExpr(
                        new LogicalExpr(
                                new BinaryExpr(new ColumnRef("region"), "!=", new Literal("EU")),
                                "OR",
                                new BinaryExpr(new ColumnRef("flag"), "=", new Literal(true))),
                        "OR",
                        new BinaryExpr(new ColumnRef("flag"), "!=", new Literal(false))),
                "OR",
                new BinaryExpr(new ColumnRef("n"), "<", new Literal(-3L))), where);
    }

    @Test
    void absentClausesAreNull() {
        var query = SqlParser.parse("SELECT a FROM t");

        assertNull(query.whereClause());
        assertNull(query.orderBy());
        assertNull(query.limit());
    }

    @Test
    void reportsSyntaxErrorsWithPosition() {
        assertError("SELECT FROM t", "Expected column name or '*' but found 'FROM' at position 7");
        assertError("SELECT a t", "Expected FROM but found 't' at position 9");
        assertError("SELECT a FROM t WHERE", "Expected expression but found end of input at position 21");
        assertError("SELECT a FROM t WHERE (a = 1", "Expected ')' but found end of input at position 28");
        assertError("SELECT a FROM t ORDER a", "Expected BY but found 'a' at position 22");
        assertError("SELECT a FROM t LIMIT 1.5", "LIMIT must be an integer, got '1.5' at position 22");
        assertError("SELECT a FROM t LIMIT -1", "LIMIT must not be negative at position 22");
        assertError("SELECT a FROM t WHERE a < b < c", "Expected end of input but found '<' at position 28");
        assertError("SELECT a FROM t extra", "Expected end of input but found 'extra' at position 16");
        assertError("SELECT a, FROM t", "Expected column name or '*' but found 'FROM' at position 10");
        assertError("SELECT a FROM select", "Expected table name but found 'select' at position 14");
    }

    @Test
    void propagatesLexerErrors() {
        assertError("SELECT a FROM t WHERE a = 'x", "Unterminated string literal at position 26");
    }

    private static BinaryExpr eq(String column, Object value) {
        return new BinaryExpr(new ColumnRef(column), "=", new Literal(value));
    }

    private static void assertError(String sql, String message) {
        var ex = assertThrows(SqlParseException.class, () -> SqlParser.parse(sql));
        assertEquals(message, ex.getMessage(), sql);
    }
}
