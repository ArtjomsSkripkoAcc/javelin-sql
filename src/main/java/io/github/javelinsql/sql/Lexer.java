package io.github.javelinsql.sql;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Converts SQL text into a list of {@link Token}s terminated by {@link TokenType#EOF}.
 *
 * <p>Rules:
 * <ul>
 *     <li>Keywords are case-insensitive; identifiers keep their original spelling.</li>
 *     <li>Identifiers start with a letter or underscore, followed by letters, digits or underscores.</li>
 *     <li>Numbers are digits with an optional fraction ({@code 12}, {@code 1.5}, {@code .5}) and optional
 *     leading minus sign directly followed by a digit or dot.</li>
 *     <li>String literals are single-quoted; a quote inside is escaped by doubling it ({@code 'it''s'}).</li>
 * </ul>
 */
public final class Lexer {

    private final String sql;
    private final List<Token> tokens = new ArrayList<>();
    private int pos;

    private Lexer(String sql) {
        this.sql = sql;
    }

    /**
     * @param sql SQL text
     * @return tokens, always ending with {@link TokenType#EOF}
     * @throws SqlParseException on unexpected characters or unterminated string literals
     */
    public static List<Token> tokenize(String sql) {
        Objects.requireNonNull(sql, "sql");
        return new Lexer(sql).run();
    }

    private List<Token> run() {
        while (true) {
            skipWhitespace();
            if (pos >= sql.length()) {
                tokens.add(new Token(TokenType.EOF, "", pos));
                return List.copyOf(tokens);
            }
            readToken();
        }
    }

    private void skipWhitespace() {
        while (pos < sql.length() && Character.isWhitespace(sql.charAt(pos))) {
            pos++;
        }
    }

    private void readToken() {
        int start = pos;
        char c = sql.charAt(pos);
        if (isIdentifierStart(c)) {
            readWord(start);
        } else if (isDigit(c) || startsNumberWithSign(c) || (c == '.' && isDigit(peek(1)))) {
            readNumber(start);
        } else if (c == '\'') {
            readString(start);
        } else {
            readSymbol(start, c);
        }
    }

    private void readWord(int start) {
        while (pos < sql.length() && isIdentifierPart(sql.charAt(pos))) {
            pos++;
        }
        var word = sql.substring(start, pos);
        var type = TokenType.keyword(word).orElse(TokenType.IDENTIFIER);
        tokens.add(new Token(type, word, start));
    }

    private boolean startsNumberWithSign(char c) {
        return c == '-' && (isDigit(peek(1)) || (peek(1) == '.' && isDigit(peek(2))));
    }

    private void readNumber(int start) {
        if (sql.charAt(pos) == '-') {
            pos++;
        }
        while (isDigit(peek(0))) {
            pos++;
        }
        if (peek(0) == '.' && isDigit(peek(1))) {
            pos++;
            while (isDigit(peek(0))) {
                pos++;
            }
        }
        tokens.add(new Token(TokenType.NUMBER, sql.substring(start, pos), start));
    }

    private void readString(int start) {
        pos++;
        var value = new StringBuilder();
        while (pos < sql.length()) {
            char c = sql.charAt(pos++);
            if (c != '\'') {
                value.append(c);
            } else if (peek(0) == '\'') {
                value.append('\'');
                pos++;
            } else {
                tokens.add(new Token(TokenType.STRING, value.toString(), start));
                return;
            }
        }
        throw new SqlParseException("Unterminated string literal", start);
    }

    private void readSymbol(int start, char c) {
        TokenType type = switch (c) {
            case '*' -> TokenType.STAR;
            case ',' -> TokenType.COMMA;
            case '(' -> TokenType.LEFT_PAREN;
            case ')' -> TokenType.RIGHT_PAREN;
            case '=' -> TokenType.EQ;
            case '!' -> {
                if (peek(1) != '=') {
                    throw new SqlParseException("Unexpected character '!'", start);
                }
                pos++;
                yield TokenType.NOT_EQ;
            }
            case '<' -> {
                if (peek(1) == '=') {
                    pos++;
                    yield TokenType.LT_EQ;
                }
                if (peek(1) == '>') {
                    pos++;
                    yield TokenType.NOT_EQ;
                }
                yield TokenType.LT;
            }
            case '>' -> {
                if (peek(1) == '=') {
                    pos++;
                    yield TokenType.GT_EQ;
                }
                yield TokenType.GT;
            }
            default -> throw new SqlParseException("Unexpected character '" + c + "'", start);
        };
        pos++;
        tokens.add(new Token(type, sql.substring(start, pos), start));
    }

    private char peek(int offset) {
        int index = pos + offset;
        return index < sql.length() ? sql.charAt(index) : '\0';
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isIdentifierStart(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_';
    }

    private static boolean isIdentifierPart(char c) {
        return isIdentifierStart(c) || isDigit(c);
    }
}
