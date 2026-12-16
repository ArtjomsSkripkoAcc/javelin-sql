package io.github.javelinsql.sql;

/**
 * Thrown when SQL text cannot be tokenized or parsed.
 */
public class SqlParseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int position;

    /**
     * @param message  description of the problem
     * @param position zero-based character offset in the SQL text where the problem was detected
     */
    public SqlParseException(String message, int position) {
        super("%s at position %d".formatted(message, position));
        this.position = position;
    }

    /**
     * @return zero-based character offset in the SQL text where the problem was detected
     */
    public int getPosition() {
        return position;
    }
}
