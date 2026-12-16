package io.github.javelinsql.sql;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Kinds of tokens produced by {@link Lexer}.
 */
public enum TokenType {
    SELECT(true),
    FROM(true),
    WHERE(true),
    AND(true),
    OR(true),
    NOT(true),
    ORDER(true),
    BY(true),
    ASC(true),
    DESC(true),
    LIMIT(true),
    TRUE(true),
    FALSE(true),

    IDENTIFIER(false),
    NUMBER(false),
    STRING(false),

    STAR(false),
    COMMA(false),
    LEFT_PAREN(false),
    RIGHT_PAREN(false),

    EQ(false),
    NOT_EQ(false),
    LT(false),
    LT_EQ(false),
    GT(false),
    GT_EQ(false),

    EOF(false);

    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();

    static {
        for (var type : values()) {
            if (type.keyword) {
                KEYWORDS.put(type.name(), type);
            }
        }
    }

    private final boolean keyword;

    TokenType(boolean keyword) {
        this.keyword = keyword;
    }

    /**
     * Looks up a keyword token type, ignoring case.
     *
     * @param word candidate keyword
     * @return keyword type, or empty if word is not a keyword
     */
    public static Optional<TokenType> keyword(String word) {
        return Optional.ofNullable(KEYWORDS.get(word.toUpperCase(Locale.ROOT)));
    }

    public boolean isKeyword() {
        return keyword;
    }

    /**
     * @return {@code true} for comparison operators ({@code =, !=, <>, <, <=, >, >=})
     */
    public boolean isComparison() {
        return switch (this) {
            case EQ, NOT_EQ, LT, LT_EQ, GT, GT_EQ -> true;
            default -> false;
        };
    }
}
