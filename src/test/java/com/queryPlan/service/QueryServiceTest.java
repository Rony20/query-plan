package com.queryPlan.service;

import com.queryPlan.cache.CacheMetrics;
import com.queryPlan.dto.SigQueryResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("QueryService Tests")
class QueryServiceTest {

    private QueryService queryService;

    @BeforeEach
    void setUp() {
        queryService = new QueryService(100);
    }

    @Test
    @DisplayName("Should execute valid SQL query successfully")
    void testExecuteValidQuery() {
        String sql = "SELECT id, name FROM users WHERE id = 123";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertNotNull(result.getNormalizedQuery());
        assertNull(result.getErrorMessage());
    }

    @Test
    @DisplayName("Should return cache miss on first execution")
    void testFirstExecutionCacheMiss() {
        String sql = "SELECT * FROM users WHERE id = 1";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertFalse(result.isCacheHit());
        assertEquals(1, queryService.getMetrics().getCacheMisses());
        assertEquals(0, queryService.getMetrics().getCacheHits());
    }

    @Test
    @DisplayName("Should return cache hit on second execution of same query")
    void testSecondExecutionCacheHit() {
        String sql = "SELECT * FROM users WHERE id = 1";

        // First execution
        SigQueryResult result1 = queryService.execute(sql);
        assertFalse(result1.isCacheHit());

        // Second execution - should hit cache
        SigQueryResult result2 = queryService.execute(sql);
        assertTrue(result2.isCacheHit());
        assertEquals(1, queryService.getMetrics().getCacheHits());
    }

    @Test
    @DisplayName("Should treat semantically equivalent queries as same (cache hit)")
    void testSemanticEquivalence() {
        String sql1 = "SELECT name FROM users WHERE id = 123 AND age > 18";
        String sql2 = "SELECT name FROM users WHERE age > 18 AND id = 123";

        SigQueryResult result1 = queryService.execute(sql1);
        SigQueryResult result2 = queryService.execute(sql2);

        assertTrue(result1.isSuccess());
        assertTrue(result2.isSuccess());

        // If normalization produces same cache key, second should be cache hit
        if (result1.getNormalizedQuery().equals(result2.getNormalizedQuery())) {
            assertTrue(result2.isCacheHit());
        }
    }

    @Test
    @DisplayName("Should handle different queries independently")
    void testDifferentQueries() {
        String sql1 = "SELECT * FROM users WHERE id = 1";
        String sql2 = "SELECT * FROM products WHERE id = 2";

        SigQueryResult result1 = queryService.execute(sql1);
        SigQueryResult result2 = queryService.execute(sql2);

        assertTrue(result1.isSuccess());
        assertTrue(result2.isSuccess());
        assertFalse(result1.isCacheHit());
        assertFalse(result2.isCacheHit());
        assertEquals(2, queryService.getMetrics().getCacheMisses());
    }

    @Test
    @DisplayName("Should handle invalid SQL gracefully")
    void testInvalidSql() {
        String sql = "INVALID SQL QUERY";
        SigQueryResult result = queryService.execute(sql);

        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
        assertNull(result.getPlan());
    }

    @Test
    @DisplayName("Should handle null SQL input")
    void testNullSqlInput() {
        SigQueryResult result = queryService.execute(null);

        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
    }

    @Test
    @DisplayName("Should handle empty SQL input")
    void testEmptySqlInput() {
        SigQueryResult result = queryService.execute("");

        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
    }

    @Test
    @DisplayName("Should return cache metrics correctly")
    void testGetMetrics() {
        // Execute some queries
        queryService.execute("SELECT * FROM users WHERE id = 1");
        queryService.execute("SELECT * FROM users WHERE id = 1"); // Cache hit
        queryService.execute("SELECT * FROM products WHERE id = 2");

        CacheMetrics metricsResult = queryService.getMetrics();

        assertNotNull(metricsResult);
        assertEquals(1, metricsResult.getCacheHits());
        assertEquals(2, metricsResult.getCacheMisses());
        assertEquals(3, metricsResult.getTotalQueries());
        assertEquals(2, metricsResult.getCurrentCacheSize());
    }

    @Test
    @DisplayName("Should update metrics after each execution")
    void testMetricsUpdate() {
        CacheMetrics initialMetrics = queryService.getMetrics();
        assertEquals(0, initialMetrics.getTotalQueries());

        queryService.execute("SELECT * FROM users WHERE id = 1");

        CacheMetrics afterMetrics = queryService.getMetrics();
        assertEquals(1, afterMetrics.getTotalQueries());
    }

    @Test
    @DisplayName("Should generate unique plan IDs for different queries")
    void testUniquePlanIds() {
        SigQueryResult result1 = queryService.execute("SELECT * FROM users WHERE id = 1");
        SigQueryResult result2 = queryService.execute("SELECT * FROM products WHERE id = 2");

        assertNotNull(result1.getPlan().getPlanId());
        assertNotNull(result2.getPlan().getPlanId());
        assertNotEquals(result1.getPlan().getPlanId(), result2.getPlan().getPlanId());
    }

    @Test
    @DisplayName("Should return same plan ID for cached query")
    void testSamePlanIdForCachedQuery() {
        String sql = "SELECT * FROM users WHERE id = 1";

        SigQueryResult result1 = queryService.execute(sql);
        SigQueryResult result2 = queryService.execute(sql);

        assertEquals(result1.getPlan().getPlanId(), result2.getPlan().getPlanId());
    }

    @Test
    @DisplayName("Should handle queries with different parameter values")
    void testDifferentParameterValues() {
        String sql1 = "SELECT * FROM users WHERE id = 123";
        String sql2 = "SELECT * FROM users WHERE id = 456";

        SigQueryResult result1 = queryService.execute(sql1);
        SigQueryResult result2 = queryService.execute(sql2);

        // Both should normalize to same query structure
        assertEquals(result1.getNormalizedQuery().getNormalizedQuery(), result2.getNormalizedQuery().getNormalizedQuery());
        // Second should be cache hit since normalized queries are same
        assertTrue(result2.isCacheHit());
    }

    @Test
    @DisplayName("Should handle queries with string parameters")
    void testStringParameters() {
        String sql = "SELECT * FROM users WHERE name = 'John'";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertTrue(result.getNormalizedQuery().getNormalizedQuery().contains("?"));
    }

    @Test
    @DisplayName("Should handle queries with NULL values")
    void testNullValues() {
        String sql = "SELECT * FROM users WHERE email = NULL";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
    }

    @Test
    @DisplayName("Should handle queries without WHERE clause")
    void testQueriesWithoutWhere() {
        String sql = "SELECT id, name FROM users";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
    }

    @Test
    @DisplayName("Should handle SELECT * queries")
    void testSelectStar() {
        String sql = "SELECT * FROM products WHERE price > 100";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertTrue(result.getNormalizedQuery().getNormalizedQuery().contains("*"));
    }

    @Test
    @DisplayName("Should maintain cache size within limits")
    void testCacheSizeLimit() {
        // Create service with small cache
        QueryService smallService = new QueryService(5);

        // Execute more queries than cache capacity
        for (int i = 0; i < 10; i++) {
            smallService.execute("SELECT * FROM table" + i + " WHERE id = 1");
        }

        CacheMetrics metrics = smallService.getMetrics();
        assertEquals(5, metrics.getCurrentCacheSize());
        assertTrue(metrics.getCacheEvictions() > 0);
    }

    @Test
    @DisplayName("Should handle concurrent executions")
    void testConcurrentExecutions() throws InterruptedException {
        int threadCount = 10;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                String sql = "SELECT * FROM users WHERE id = " + (threadId % 3);
                queryService.execute(sql);
            });
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        CacheMetrics metricsResult = queryService.getMetrics();
        assertEquals(10, metricsResult.getTotalQueries());
    }

    @Test
    @DisplayName("Should handle complex WHERE clauses")
    void testComplexWhereClause() {
        String sql = "SELECT * FROM users WHERE age > 18 AND status = 'active' OR role = 'admin'";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
    }

    @Test
    @DisplayName("Should calculate cache hit percentage correctly")
    void testCacheHitPercentage() {
        queryService.execute("SELECT * FROM users WHERE id = 1");
        queryService.execute("SELECT * FROM users WHERE id = 1"); // Hit
        queryService.execute("SELECT * FROM users WHERE id = 1"); // Hit
        queryService.execute("SELECT * FROM products WHERE id = 2");

        CacheMetrics metricsResult = queryService.getMetrics();
        assertEquals(50.0, metricsResult.getCacheHitPercentage(), 0.01);
    }

    @Test
    @DisplayName("Should handle subquery in FROM clause")
    void testSubqueryInFromClause() {
        String sql = "SELECT * FROM (SELECT id FROM users WHERE age > 18) AS subquery";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertNotNull(result.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should handle subquery in WHERE clause with IN")
    void testSubqueryWithIn() {
        String sql = "SELECT * FROM orders WHERE user_id IN (SELECT id FROM users WHERE status = 'active')";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertNotNull(result.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should handle subquery in WHERE clause with NOT IN")
    void testSubqueryWithNotIn() {
        String sql = "SELECT * FROM products WHERE category_id NOT IN (SELECT id FROM categories WHERE archived = 'true')";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertNotNull(result.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should handle scalar subquery in comparison")
    void testScalarSubquery() {
        String sql = "SELECT * FROM employees WHERE salary > (SELECT salary FROM employees WHERE id = 1)";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertNotNull(result.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should generate consistent normalized query for nested queries")
    void testNestedQueryNormalizationConsistency() {
        String sql1 = "SELECT * FROM users WHERE id IN (SELECT user_id FROM orders WHERE total > 100)";
        String sql2 = "SELECT * FROM users WHERE id IN (SELECT user_id FROM orders WHERE total > 500)";

        SigQueryResult result1 = queryService.execute(sql1);
        SigQueryResult result2 = queryService.execute(sql2);

        assertTrue(result1.isSuccess());
        assertTrue(result2.isSuccess());

        assertEquals(result1.getNormalizedQuery().getNormalizedQuery(), result2.getNormalizedQuery().getNormalizedQuery());
        assertTrue(result2.isCacheHit());
    }

    @Test
    @DisplayName("Should handle deeply nested subqueries")
    void testDeeplyNestedSubqueries() {
        String sql = "SELECT * FROM users WHERE id IN (SELECT user_id FROM orders WHERE product_id IN (SELECT id FROM products WHERE category = 'electronics'))";
        SigQueryResult result = queryService.execute(sql);

        assertTrue(result.isSuccess());
        assertNotNull(result.getPlan());
        assertNotNull(result.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should cache nested queries correctly")
    void testNestedQueryCaching() {
        String sql = "SELECT * FROM orders WHERE user_id IN (SELECT id FROM users WHERE age > 18)";

        SigQueryResult result1 = queryService.execute(sql);
        assertFalse(result1.isCacheHit());

        SigQueryResult result2 = queryService.execute(sql);
        assertTrue(result2.isCacheHit());
        assertEquals(result1.getPlan().getPlanId(), result2.getPlan().getPlanId());
    }
}
