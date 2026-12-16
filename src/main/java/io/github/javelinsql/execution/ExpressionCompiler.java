package io.github.javelinsql.execution;

import io.github.javelinsql.sql.BinaryExpr;
import io.github.javelinsql.sql.ColumnRef;
import io.github.javelinsql.sql.Expression;
import io.github.javelinsql.sql.Literal;
import io.github.javelinsql.sql.LogicalExpr;
import io.github.javelinsql.sql.NotExpr;
import io.github.javelinsql.storage.ColumnType;
import io.github.javelinsql.storage.Schema;

import java.util.Comparator;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Validates a WHERE expression against a schema and compiles it into a row predicate.
 *
 * <p>All name resolution and type checking happens once at compile time; evaluation only reads row values.
 *
 * <p>Semantics:
 * <ul>
 *     <li>Numbers ({@code INT}, {@code LONG}, {@code DOUBLE}) compare with each other. Two integral values compare
 *     exactly as {@code long}; otherwise via {@link Number#doubleValue()}.</li>
 *     <li>Strings compare lexicographically ({@link String#compareTo}), booleans with {@code false < true}.</li>
 *     <li>SQL three-valued logic: a comparison with {@code null} is unknown ({@code null}); {@code NOT}, {@code AND}
 *     and {@code OR} follow SQL truth tables; the predicate accepts a row only if the result is {@code TRUE}.</li>
 * </ul>
 */
final class ExpressionCompiler {

    private enum Kind {NUMBER, STRING, BOOLEAN}

    private record Compiled(Kind kind, Function<Object[], Object> eval) {
    }

    private final Schema schema;

    private ExpressionCompiler(Schema schema) {
        this.schema = schema;
    }

    /**
     * @param expression WHERE expression
     * @param schema     schema of rows the predicate will be evaluated on
     * @return predicate accepting rows for which expression evaluates to {@code TRUE}
     * @throws QueryExecutionException on unknown columns or type errors
     */
    static Predicate<Object[]> compilePredicate(Expression expression, Schema schema) {
        var compiled = new ExpressionCompiler(schema).compile(expression);
        requireBoolean(compiled, "WHERE clause");
        var eval = compiled.eval();
        return row -> Boolean.TRUE.equals(eval.apply(row));
    }

    private Compiled compile(Expression expression) {
        return switch (expression) {
            case ColumnRef ref -> column(ref);
            case Literal literal -> literal(literal);
            case BinaryExpr binary -> comparison(binary);
            case LogicalExpr logical -> logical(logical);
            case NotExpr not -> not(not);
        };
    }

    private Compiled column(ColumnRef ref) {
        int index = ColumnResolver.resolve(schema, ref.name());
        var kind = kindOf(schema.columns().get(index).type());
        return new Compiled(kind, row -> row[index]);
    }

    private static Compiled literal(Literal literal) {
        var value = literal.value();
        var kind = switch (value) {
            case Number ignored -> Kind.NUMBER;
            case String ignored -> Kind.STRING;
            case Boolean ignored -> Kind.BOOLEAN;
            default -> throw new QueryExecutionException("Unsupported literal type: " + value.getClass().getSimpleName());
        };
        return new Compiled(kind, row -> value);
    }

    private Compiled comparison(BinaryExpr binary) {
        var left = compile(binary.left());
        var right = compile(binary.right());
        if (left.kind() != right.kind()) {
            throw new QueryExecutionException("Cannot compare %s with %s using '%s'"
                    .formatted(left.kind(), right.kind(), binary.operator()));
        }
        var comparator = comparatorFor(left.kind());
        var test = operatorTest(binary.operator());
        var leftEval = left.eval();
        var rightEval = right.eval();
        return new Compiled(Kind.BOOLEAN, row -> {
            var l = leftEval.apply(row);
            var r = rightEval.apply(row);
            if (l == null || r == null) {
                return null;
            }
            return test.test(comparator.compare(l, r));
        });
    }

    private Compiled logical(LogicalExpr logical) {
        var left = compile(logical.left());
        var right = compile(logical.right());
        requireBoolean(left, logical.operator() + " operand");
        requireBoolean(right, logical.operator() + " operand");
        var leftEval = left.eval();
        var rightEval = right.eval();
        Function<Object[], Object> eval = LogicalExpr.AND.equals(logical.operator())
                ? row -> and((Boolean) leftEval.apply(row), () -> (Boolean) rightEval.apply(row))
                : row -> or((Boolean) leftEval.apply(row), () -> (Boolean) rightEval.apply(row));
        return new Compiled(Kind.BOOLEAN, eval);
    }

    private static Boolean and(Boolean left, Supplier<Boolean> right) {
        if (Boolean.FALSE.equals(left)) {
            return false;
        }
        var r = right.get();
        if (Boolean.FALSE.equals(r)) {
            return false;
        }
        return left == null || r == null ? null : true;
    }

    private static Boolean or(Boolean left, Supplier<Boolean> right) {
        if (Boolean.TRUE.equals(left)) {
            return true;
        }
        var r = right.get();
        if (Boolean.TRUE.equals(r)) {
            return true;
        }
        return left == null || r == null ? null : false;
    }

    private Compiled not(NotExpr not) {
        var operand = compile(not.operand());
        requireBoolean(operand, "NOT operand");
        var eval = operand.eval();
        return new Compiled(Kind.BOOLEAN, row -> {
            var value = (Boolean) eval.apply(row);
            return value == null ? null : !value;
        });
    }

    private static void requireBoolean(Compiled compiled, String context) {
        if (compiled.kind() != Kind.BOOLEAN) {
            throw new QueryExecutionException("%s must be BOOLEAN but is %s".formatted(context, compiled.kind()));
        }
    }

    private static Kind kindOf(ColumnType type) {
        return switch (type) {
            case INT, LONG, DOUBLE -> Kind.NUMBER;
            case STRING -> Kind.STRING;
            case BOOLEAN -> Kind.BOOLEAN;
        };
    }

    private static Comparator<Object> comparatorFor(Kind kind) {
        return switch (kind) {
            case NUMBER -> (a, b) -> ValueComparators.compareNumbers((Number) a, (Number) b);
            case STRING -> (a, b) -> ((String) a).compareTo((String) b);
            case BOOLEAN -> (a, b) -> Boolean.compare((Boolean) a, (Boolean) b);
        };
    }

    private static IntPredicate operatorTest(String operator) {
        return switch (operator) {
            case "=" -> c -> c == 0;
            case "!=" -> c -> c != 0;
            case "<" -> c -> c < 0;
            case "<=" -> c -> c <= 0;
            case ">" -> c -> c > 0;
            case ">=" -> c -> c >= 0;
            default -> throw new QueryExecutionException("Unsupported comparison operator: " + operator);
        };
    }
}
