package io.github.javelinsql.sql;

import java.util.Objects;

/**
 * Lexical token.
 *
 * @param type     token kind
 * @param text     token text: original source text for keywords, identifiers, numbers and operators; unescaped content
 *                 for string literals; empty for {@link TokenType#EOF}
 * @param position zero-based offset of the token's first character in the SQL text
 */
public record Token(TokenType type, String text, int position) {

    public Token {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(text, "text");
    }

    /**
     * @return human-readable token description for error messages
     */
    public String describe() {
        return switch (type) {
            case EOF -> "end of input";
            case STRING -> "string '" + text + "'";
            default -> "'" + text + "'";
        };
    }
}
