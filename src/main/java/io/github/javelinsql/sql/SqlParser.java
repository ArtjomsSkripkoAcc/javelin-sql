package io.github.javelinsql.sql;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Recursive descent parser for a small analytical SQL subset.
 *
 * <p>Grammar, from lowest to highest precedence:
 * <pre>
 * query      := SELECT selectList FROM IDENT [WHERE expr] [ORDER BY IDENT [ASC | DESC]] [LIMIT NUMBER] EOF
 * selectList := '*' | IDENT (',' IDENT)*
 * expr       := and (OR and)*
 * and        := not (AND not)*
 * not        := NOT not | comparison
 * comparison := primary [('=' | '!=' | '&lt;&gt;' | '&lt;' | '&lt;=' | '&gt;' | '&gt;=') primary]
 * primary    := IDENT | NUMBER | STRING | TRUE | FALSE | '(' expr ')'
 * </pre>
 *
 * <p>AND and OR are left-associative. Comparisons do not chain ({@code a < b < c} is rejected).
 */
public final class SqlParser {

    private final List<Token> tokens;
    private int current;

    private SqlParser(List<Token> tokens) {
        this.tokens = tokens;
    }

    /**
     * Parses SQL text into a query AST.
     *
     * @param sql SQL text
     * @return parsed query
     * @throws SqlParseException on lexical or syntax errors
     */
    public static SelectQuery parse(String sql) {
        Objects.requireNonNull(sql, "sql");
        return new SqlParser(Lexer.tokenize(sql)).query();
    }

    private SelectQuery query() {
        expect(TokenType.SELECT, "SELECT");
        boolean selectAll = match(TokenType.STAR);
        var columns = selectAll ? List.<String>of() : columnList();
        expect(TokenType.FROM, "FROM");
        var tableName = identifier("table name");

        Expression where = match(TokenType.WHERE) ? expression() : null;
        OrderBy orderBy = match(TokenType.ORDER) ? orderBy() : null;
        Integer limit = match(TokenType.LIMIT) ? limit() : null;

        expect(TokenType.EOF, "end of input");
        return new SelectQuery(columns, selectAll, tableName, where, orderBy, limit);
    }

    private List<String> columnList() {
        var columns = new ArrayList<String>();
        do {
            columns.add(identifier("column name or '*'"));
        } while (match(TokenType.COMMA));
        return columns;
    }

    private OrderBy orderBy() {
        expect(TokenType.BY, "BY");
        var column = identifier("column name");
        if (match(TokenType.DESC)) {
            return new OrderBy(column, false);
        }
        match(TokenType.ASC);
        return new OrderBy(column, true);
    }

    private Integer limit() {
        var token = expect(TokenType.NUMBER, "row count");
        try {
            int value = Integer.parseInt(token.text());
            if (value < 0) {
                throw new SqlParseException("LIMIT must not be negative", token.position());
            }
            return value;
        } catch (NumberFormatException e) {
            throw new SqlParseException("LIMIT must be an integer, got '" + token.text() + "'", token.position());
        }
    }

    private Expression expression() {
        return or();
    }

    private Expression or() {
        var left = and();
        while (match(TokenType.OR)) {
            left = new LogicalExpr(left, LogicalExpr.OR, and());
        }
        return left;
    }

    private Expression and() {
        var left = not();
        while (match(TokenType.AND)) {
            left = new LogicalExpr(left, LogicalExpr.AND, not());
        }
        return left;
    }

    private Expression not() {
        if (match(TokenType.NOT)) {
            return new NotExpr(not());
        }
        return comparison();
    }

    private Expression comparison() {
        var left = primary();
        if (peek().type().isComparison()) {
            var operator = advance();
            return new BinaryExpr(left, normalizeOperator(operator), primary());
        }
        return left;
    }

    private static String normalizeOperator(Token operator) {
        return operator.type() == TokenType.NOT_EQ ? "!=" : operator.text();
    }

    private Expression primary() {
        var token = peek();
        return switch (token.type()) {
            case IDENTIFIER -> new ColumnRef(advance().text());
            case NUMBER -> numberLiteral(advance());
            case STRING -> new Literal(advance().text());
            case TRUE -> {
                advance();
                yield new Literal(Boolean.TRUE);
            }
            case FALSE -> {
                advance();
                yield new Literal(Boolean.FALSE);
            }
            case LEFT_PAREN -> {
                advance();
                var inner = expression();
                expect(TokenType.RIGHT_PAREN, "')'");
                yield inner;
            }
            default -> throw error("expression", token);
        };
    }

    private static Literal numberLiteral(Token token) {
        var text = token.text();
        if (text.contains(".")) {
            return new Literal(Double.parseDouble(text));
        }
        try {
            return new Literal(Long.parseLong(text));
        } catch (NumberFormatException e) {
            throw new SqlParseException("Integer literal out of range: " + text, token.position());
        }
    }

    private String identifier(String description) {
        return expect(TokenType.IDENTIFIER, description).text();
    }

    private Token expect(TokenType type, String description) {
        if (peek().type() != type) {
            throw error(description, peek());
        }
        return advance();
    }

    private boolean match(TokenType type) {
        if (peek().type() == type) {
            advance();
            return true;
        }
        return false;
    }

    private Token peek() {
        return tokens.get(current);
    }

    private Token advance() {
        var token = tokens.get(current);
        if (token.type() != TokenType.EOF) {
            current++;
        }
        return token;
    }

    private static SqlParseException error(String expected, Token found) {
        return new SqlParseException("Expected %s but found %s".formatted(expected, found.describe()), found.position());
    }
}
