package io.github.javelinsql.execution;

import io.github.javelinsql.sql.SelectQuery;
import io.github.javelinsql.storage.ColumnType;
import io.github.javelinsql.storage.Schema;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Executes {@link SelectQuery} against row-oriented tables using a full sequential scan.
 *
 * <p>Pipeline:
 * <ol>
 *     <li>Validate: resolve table, SELECT, WHERE and ORDER BY columns and type-check the WHERE clause.</li>
 *     <li>Filter: evaluate WHERE row by row (see {@link ExpressionCompiler} for comparison and null semantics).</li>
 *     <li>Sort: stable sort by ORDER BY column; nulls last for ASC, first for DESC.</li>
 *     <li>Count matched rows, then apply LIMIT.</li>
 *     <li>Project requested columns into fresh arrays.</li>
 * </ol>
 *
 * <p>Execution time covers all steps above.
 */
public class NaiveRowExecutor {

    private static final long NANOS_PER_MICRO = 1_000L;

    private final DatabaseCatalog catalog;

    public NaiveRowExecutor(DatabaseCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /**
     * @param query parsed query
     * @return query result
     * @throws QueryExecutionException on unknown table or column, or type errors in WHERE
     */
    public QueryResult execute(SelectQuery query) {
        Objects.requireNonNull(query, "query");
        long start = System.nanoTime();

        var table = catalog.getTable(query.tableName());
        var schema = table.getSchema();
        int[] projection = resolveProjection(query, schema);
        Predicate<Object[]> filter = query.whereClause() == null
                ? row -> true
                : ExpressionCompiler.compilePredicate(query.whereClause(), schema);
        Comparator<Object[]> order = resolveOrder(query, schema);

        var matched = new ArrayList<Object[]>();
        for (var row : table.getRows()) {
            if (filter.test(row)) {
                matched.add(row);
            }
        }
        if (order != null) {
            matched.sort(order);
        }
        int totalMatched = matched.size();
        var limited = query.limit() == null || query.limit() >= totalMatched ? matched : matched.subList(0, query.limit());

        var rows = new ArrayList<Object[]>(limited.size());
        for (var row : limited) {
            rows.add(project(row, projection));
        }

        var names = new ArrayList<String>(projection.length);
        var types = new ArrayList<ColumnType>(projection.length);
        for (int index : projection) {
            names.add(schema.columns().get(index).name());
            types.add(schema.columns().get(index).type());
        }
        long micros = (System.nanoTime() - start) / NANOS_PER_MICRO;
        return new QueryResult(names, types, rows, micros, totalMatched);
    }

    private static int[] resolveProjection(SelectQuery query, Schema schema) {
        if (query.selectAll()) {
            return IntStream.range(0, schema.size()).toArray();
        }
        return query.columns().stream().mapToInt(name -> ColumnResolver.resolve(schema, name)).toArray();
    }

    private static Comparator<Object[]> resolveOrder(SelectQuery query, Schema schema) {
        var orderBy = query.orderBy();
        if (orderBy == null) {
            return null;
        }
        int index = ColumnResolver.resolve(schema, orderBy.column());
        return ValueComparators.rowComparator(index, schema.columns().get(index).type(), orderBy.ascending());
    }

    private static Object[] project(Object[] row, int[] projection) {
        var out = new Object[projection.length];
        for (int i = 0; i < projection.length; i++) {
            out[i] = row[projection[i]];
        }
        return out;
    }
}
