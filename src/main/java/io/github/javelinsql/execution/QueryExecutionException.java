package io.github.javelinsql.execution;

/**
 * Thrown when a query cannot be executed, e.g. it references an unknown table or column or compares
 * incompatible types.
 */
public class QueryExecutionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public QueryExecutionException(String message) {
        super(message);
    }

    public QueryExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
