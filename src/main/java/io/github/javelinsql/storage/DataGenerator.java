package io.github.javelinsql.storage;

import java.util.Random;

/**
 * Generates deterministic synthetic data sets for testing and benchmarking.
 *
 * <p>The {@code orders} table has schema
 * {@code (id LONG, region STRING, category STRING, amount DOUBLE, quantity INT, is_priority BOOLEAN)} and
 * mimics a simple sales fact table:
 * <ul>
 *     <li>{@code id} - sequential, starting at 1</li>
 *     <li>{@code region}, {@code category} - drawn from fixed sets with non-uniform weights</li>
 *     <li>{@code quantity} - 1..10, skewed towards small values</li>
 *     <li>{@code amount} - category-specific unit price with random variation, times quantity, rounded to cents</li>
 *     <li>{@code is_priority} - roughly 10% of orders, more likely for large amounts</li>
 * </ul>
 *
 * <p>Output depends only on row count and seed, so identical arguments always yield identical tables.
 */
public final class DataGenerator {

    public static final String ORDERS_TABLE_NAME = "orders";
    public static final int DEFAULT_ROW_COUNT = 100_000;
    public static final long DEFAULT_SEED = 42L;

    public static final Schema ORDERS_SCHEMA = Schema.of(
            new ColumnDef("id", ColumnType.LONG),
            new ColumnDef("region", ColumnType.STRING),
            new ColumnDef("category", ColumnType.STRING),
            new ColumnDef("amount", ColumnType.DOUBLE),
            new ColumnDef("quantity", ColumnType.INT),
            new ColumnDef("is_priority", ColumnType.BOOLEAN));

    private static final String[] REGIONS = {"NORTH", "SOUTH", "EAST", "WEST", "CENTRAL"};
    private static final int[] REGION_WEIGHTS = {30, 20, 20, 15, 15};

    private static final String[] CATEGORIES = {"Electronics", "Books", "Clothing", "Home", "Toys", "Groceries"};
    private static final int[] CATEGORY_WEIGHTS = {15, 20, 20, 15, 10, 20};
    private static final double[] CATEGORY_BASE_PRICES = {250.0, 18.0, 40.0, 75.0, 25.0, 8.0};

    private static final int MAX_QUANTITY = 10;
    private static final double PRICE_VARIATION = 0.5;
    private static final double BASE_PRIORITY_PROBABILITY = 0.08;
    private static final double LARGE_ORDER_AMOUNT = 1_000.0;
    private static final double LARGE_ORDER_PRIORITY_PROBABILITY = 0.25;

    private DataGenerator() {
    }

    /**
     * @return {@value #ORDERS_TABLE_NAME} table with {@value #DEFAULT_ROW_COUNT} rows using seed {@value #DEFAULT_SEED}
     */
    public static RowTable generateOrders() {
        return generateOrders(DEFAULT_ROW_COUNT, DEFAULT_SEED);
    }

    /**
     * @param rowCount number of rows, non-negative
     * @param seed     random seed
     * @return {@value #ORDERS_TABLE_NAME} table with given number of rows
     */
    public static RowTable generateOrders(int rowCount, long seed) {
        if (rowCount < 0) {
            throw new IllegalArgumentException("rowCount must not be negative");
        }
        var random = new Random(seed);
        var table = new RowTable(ORDERS_TABLE_NAME, ORDERS_SCHEMA);
        for (long id = 1; id <= rowCount; id++) {
            table.addRow(nextOrder(id, random));
        }
        return table;
    }

    private static Object[] nextOrder(long id, Random random) {
        var region = REGIONS[weightedIndex(REGION_WEIGHTS, random)];
        int category = weightedIndex(CATEGORY_WEIGHTS, random);
        int quantity = nextQuantity(random);
        double unitPrice = CATEGORY_BASE_PRICES[category] * (1 + PRICE_VARIATION * (2 * random.nextDouble() - 1));
        double amount = Math.round(unitPrice * quantity * 100) / 100.0;
        double priorityProbability = amount >= LARGE_ORDER_AMOUNT ? LARGE_ORDER_PRIORITY_PROBABILITY : BASE_PRIORITY_PROBABILITY;
        boolean priority = random.nextDouble() < priorityProbability;
        return new Object[]{id, region, CATEGORIES[category], amount, quantity, priority};
    }

    /**
     * Picks 1..{@link #MAX_QUANTITY} where smaller quantities are more likely (product of two uniform draws).
     */
    private static int nextQuantity(Random random) {
        return 1 + (int) (random.nextDouble() * random.nextDouble() * MAX_QUANTITY);
    }

    private static int weightedIndex(int[] weights, Random random) {
        int total = 0;
        for (int weight : weights) {
            total += weight;
        }
        int pick = random.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            pick -= weights[i];
            if (pick < 0) {
                return i;
            }
        }
        throw new IllegalStateException("Unreachable");
    }
}
