package io.github.javelinsql.sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class LexerTest {

    @Test
    void tokenizesKeywordsCaseInsensitivelyAndKeepsIdentifierSpelling() {
        assertEquals(List.of(TokenType.SELECT, TokenType.IDENTIFIER, TokenType.FROM, TokenType.IDENTIFIER, TokenType.EOF),
                types("sElEcT Amount from orders"));
        assertEquals("Amount", Lexer.tokenize("select Amount").get(1).text());
    }

    @Test
    void tokenizesAllOperatorsAndPunctuation() {
        assertEquals(List.of(TokenType.STAR, TokenType.COMMA, TokenType.LEFT_PAREN, TokenType.RIGHT_PAREN,
                        TokenType.EQ, TokenType.NOT_EQ, TokenType.NOT_EQ, TokenType.LT, TokenType.LT_EQ,
                        TokenType.GT, TokenType.GT_EQ, TokenType.EOF),
                types("*,()= != <> < <= > >="));
    }

    @Test
    void tokenizesNumbers() {
        var tokens = Lexer.tokenize("42 3.14 .5 -7 -0.25");

        assertEquals(List.of("42", "3.14", ".5", "-7", "-0.25", ""), tokens.stream().map(Token::text).toList());
        assertEquals(TokenType.NUMBER, tokens.get(4).type());
    }

    @Test
    void tokenizesStringLiteralsWithEscapedQuotes() {
        var token = Lexer.tokenize("'it''s ok'").getFirst();

        assertEquals(TokenType.STRING, token.type());
        assertEquals("it's ok", token.text());
    }

    @Test
    void recordsTokenPositions() {
        var tokens = Lexer.tokenize("SELECT  a");

        assertEquals(0, tokens.get(0).position());
        assertEquals(8, tokens.get(1).position());
        assertEquals(9, tokens.get(2).position());
    }

    @Test
    void rejectsUnexpectedCharacter() {
        var ex = assertThrows(SqlParseException.class, () -> Lexer.tokenize("SELECT a # b"));

        assertEquals(9, ex.getPosition());
        assertEquals("Unexpected character '#' at position 9", ex.getMessage());
        assertThrows(SqlParseException.class, () -> Lexer.tokenize("a ! b"));
    }

    @Test
    void rejectsUnterminatedString() {
        var ex = assertThrows(SqlParseException.class, () -> Lexer.tokenize("WHERE x = 'abc"));

        assertEquals(10, ex.getPosition());
    }

    private static List<TokenType> types(String sql) {
        return Lexer.tokenize(sql).stream().map(Token::type).toList();
    }
}
