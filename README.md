JavelinSQL

JavelinSQL — zero-dependency native Java 21 in-memory SQL-engine and local sandbox for enhanced analysis.
Purpose of the project is to perform fast analysis of the local CSV files or synthetic data set through SQL with handy web console UI.

What is already supported:

• Storage layer:
    • Typed table schema (INT, LONG, DOUBLE, STRING, BOOLEAN).
    • CSV files upload with automatic resolve of type of columns.
    • Synthetic orders table generator (100 000 rows) for the easy start and testing.
• SQL parser:
    • recursive descent parser.
    • support for SELECT, FROM, WHERE (with support for AND, OR, =, !=, <, <=, >, >=), ORDER BY (ASC/DESC) and LIMIT.
• Request executor:
    • NaiveRowExecutor with automatic conversion of numeric types during comparison and measurement of execution time in microseconds.
• Web console:
    • In built HTTP service based on com.sun.net.httpserver.HttpServer (port 8080)
    • Single page interface, JavelinSQL Workbench, for checking table schemas, writing SQL queries, results and performance output.

Future development (Transition to a Columnar OLAP Engine):

The current architecture stores rows in a `List<Object[]>` and scans them sequentially, which limits performance when handling large datasets (millions of rows) and prevents the execution of complex analytics.
Improvement/development steps
1. Columnar Storage Engine:
   • Transitioning from row-based storage to columnar blocks within both on-heap memory and off-heap segments.
   • Implementing compression algorithms: Dictionary Encoding for string columns, Run-Length Encoding for repetitive values, and a custom binary format for persisting tables to disk.
2. SQL Grammar Expansion and JOIN Engine:
   • Adding support for `INNER JOIN` and `LEFT JOIN` (implementing the Hash Join algorithm).
   • Supporting `GROUP BY` clauses, `HAVING` filters, and aggregate functions (`COUNT`, `SUM`, `AVG`, `MIN`, `MAX`).
3. Query Optimizer and Vectorized Execution:
   • Introducing logical and physical optimization rules, such as Predicate Pushdown (pushing filters below joins), Projection Pruning (reading only the necessary columns), and Late Materialization (assembling result rows only when required).
   • Adopting batch-based (vectorized) data processing, handling 1024 elements per pass.
4. Visual Profiler (`EXPLAIN ANALYZE`) and Benchmarking against SQLite:
   • Displaying the query execution plan tree—including timing for each node—directly within the web interface.
   • Implementing an automated test suite to execute hundreds of complex analytical queries on datasets containing millions of rows, verifying result accuracy against a reference SQLite implementation and measuring performance gains compared to the legacy row-based mode.


Quick start:

The project does not require internet access for the build process and depends solely on the standard JDK 21 library (JUnit 5 for running tests).

• Running Tests:

`mvn test`

• Launching the Web Console:

Run:
`mvn compile exec:java -Dexec.mainClass="io.github.javelinsql.Main"`

Alternatively, run the `io.github.javelinsql.Main` class directly from your IDE.

Once launched, open the following URL in your browser:
http://localhost:8080

Upon startup, an `orders` table containing 100,000 records is automatically created. You can also provide paths to your own .csv files via command-line arguments:

`java -cp target/classes io.github.javelinsql.Main path/to/data.csv`
