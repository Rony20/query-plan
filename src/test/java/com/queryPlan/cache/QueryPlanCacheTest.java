package com.queryPlan.cache;

import com.queryPlan.model.QueryPlan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("QueryPlanCache Tests")
class QueryPlanCacheTest {

    private QueryPlanCache cache;

    @BeforeEach
    void setUp() {
        cache = new QueryPlanCache(3); // Small capacity for testing eviction
    }

    @Test
    @DisplayName("Should store and retrieve query plan successfully")
    void testPutAndGet() {
        long cacheKey = 12345L;
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        cache.put(cacheKey, plan);
        Optional<QueryPlan> entry = cache.get(cacheKey);

        assertNotNull(entry);
        assertNotNull(entry.get());
        assertEquals(plan.getNormalizedQuery(), entry.get().getNormalizedQuery());
    }

    @Test
    @DisplayName("Should return null for non-existent cache key")
    void testGetNonExistentKey() {
        long cacheKey = 99999L;
        Optional<QueryPlan> entry = cache.get(cacheKey);

        assertTrue(entry.isEmpty());
    }

    @Test
    @DisplayName("Should record cache hit when entry exists")
    void testCacheHitRecording() {
        long cacheKey = 12345L;
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        cache.put(cacheKey, plan);
        cache.get(cacheKey);

        assertEquals(1, cache.getMetrics().getCacheHits());
    }

    @Test
    @DisplayName("Should record cache miss when entry does not exist")
    void testCacheMissRecording() {
        long cacheKey = 99999L;
        cache.get(cacheKey);

        assertEquals(1, cache.getMetrics().getCacheMisses());
    }

    @Test
    @DisplayName("Should evict oldest entry when capacity is exceeded (LRU)")
    void testLruEviction() {
        QueryPlan plan1 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");
        QueryPlan plan2 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM products WHERE id = ?");
        QueryPlan plan3 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM orders WHERE id = ?");
        QueryPlan plan4 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM customers WHERE id = ?");

        cache.put(1L, plan1);
        cache.put(2L, plan2);
        cache.put(3L, plan3);

        // Cache is now at capacity (3)
        assertEquals(3, cache.getMetrics().getCurrentCacheSize());

        // Adding 4th entry should evict the oldest (key 1)
        cache.put(4L, plan4);

        assertTrue(cache.get(1L).isEmpty(), "Oldest entry should be evicted");
        assertTrue(cache.get(2L).isPresent(), "Second entry should still exist");
        assertTrue(cache.get(3L).isPresent(), "Third entry should still exist");
        assertTrue(cache.get(4L).isPresent(), "New entry should exist");
        assertEquals(3, cache.getMetrics().getCurrentCacheSize());
    }

    @Test
    @DisplayName("Should record eviction when capacity is exceeded")
    void testEvictionRecording() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        cache.put(1L, plan);
        cache.put(2L, plan);
        cache.put(3L, plan);
        cache.put(4L, plan); // This should trigger eviction

        assertEquals(1, cache.getMetrics().getCacheEvictions());
    }

    @Test
    @DisplayName("Should update access order on get (LRU behavior)")
    void testAccessOrderUpdate() {
        QueryPlan plan1 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");
        QueryPlan plan2 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM products WHERE id = ?");
        QueryPlan plan3 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM orders WHERE id = ?");
        QueryPlan plan4 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM customers WHERE id = ?");

        cache.put(1L, plan1);
        cache.put(2L, plan2);
        cache.put(3L, plan3);

        // Access key 1 to update its order
        cache.get(1L);

        // Add 4th entry - should evict key 2 (oldest unused), not key 1
        cache.put(4L, plan4);

        assertTrue(cache.get(1L).isPresent(), "Recently accessed entry should not be evicted");
        assertTrue(cache.get(2L).isEmpty(), "Least recently used entry should be evicted");
    }

    @Test
    @DisplayName("Should update existing entry without eviction")
    void testUpdateExistingEntry() {
        long cacheKey = 12345L;
        QueryPlan plan1 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");
        QueryPlan plan2 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE name = ?");

        cache.put(cacheKey, plan1);
        int initialSize = cache.getMetrics().getCurrentCacheSize();

        cache.put(cacheKey, plan2); // Update same key

        assertEquals(initialSize, cache.getMetrics().getCurrentCacheSize(), "Cache size should not change on update");
        assertEquals(0, cache.getMetrics().getCacheEvictions(), "No eviction should occur on update");

        Optional<QueryPlan> entry = cache.get(cacheKey);
        assertEquals(plan2.getNormalizedQuery(), entry.get().getNormalizedQuery());
    }

    @Test
    @DisplayName("Should be thread-safe for concurrent reads and writes")
    void testThreadSafety() throws InterruptedException {
        int threadCount = 10;
        int operationsPerThread = 100;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            executor.submit(() -> {
                try {
                    for (int j = 0; j < operationsPerThread; j++) {
                        long key = (threadId * operationsPerThread + j) % 100;
                        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM table WHERE id = ?");
                        cache.put(key, plan);
                        cache.get(key);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Operations should complete within timeout");
        executor.shutdown();

        // Verify cache is in consistent state
        assertTrue(cache.getMetrics().getCurrentCacheSize() <= 3, "Cache should respect capacity");
        assertTrue(cache.getMetrics().getTotalQueries() > 0, "Metrics should be recorded");
    }

    @Test
    @DisplayName("Should handle high volume of sequential operations")
    void testHighVolumeOperations() {
        for (int i = 0; i < 1000; i++) {
            QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM table WHERE id = ?");
            cache.put((long) i, plan);
        }

        assertEquals(3, cache.getMetrics().getCurrentCacheSize(), "Cache should maintain max capacity");
        assertEquals(997, cache.getMetrics().getCacheEvictions(), "Should record all evictions");
    }

    @Test
    @DisplayName("Should handle null QueryPlan gracefully")
    void testNullQueryPlan() {
        long cacheKey = 12345L;

        assertDoesNotThrow(() -> cache.put(cacheKey, null));
    }

    @Test
    @DisplayName("Should maintain cache size accuracy")
    void testCacheSizeAccuracy() {
        assertEquals(0, cache.getMetrics().getCurrentCacheSize());

        cache.put(1L, new QueryPlan(UUID.randomUUID().toString(), "query1"));
        assertEquals(1, cache.getMetrics().getCurrentCacheSize());

        cache.put(2L, new QueryPlan(UUID.randomUUID().toString(), "query2"));
        assertEquals(2, cache.getMetrics().getCurrentCacheSize());

        cache.put(3L, new QueryPlan(UUID.randomUUID().toString(), "query3"));
        assertEquals(3, cache.getMetrics().getCurrentCacheSize());

        // Exceed capacity
        cache.put(4L, new QueryPlan(UUID.randomUUID().toString(), "query4"));
        assertEquals(3, cache.getMetrics().getCurrentCacheSize(), "Size should remain at capacity");
    }

    @Test
    @DisplayName("Should create cache with custom capacity")
    void testCustomCapacity() {
        QueryPlanCache customCache = new QueryPlanCache(10);

        for (int i = 0; i < 10; i++) {
            customCache.put((long) i, new QueryPlan(UUID.randomUUID().toString(), "query" + i));
        }

        assertEquals(10, customCache.getMetrics().getCurrentCacheSize());
        assertEquals(0, customCache.getMetrics().getCacheEvictions());

        // Add one more to trigger eviction
        customCache.put(11L, new QueryPlan(UUID.randomUUID().toString(), "query11"));
        assertEquals(10, customCache.getMetrics().getCurrentCacheSize());
        assertEquals(1, customCache.getMetrics().getCacheEvictions());
    }

    @Test
    @DisplayName("Should handle concurrent get operations without deadlock")
    void testConcurrentReads() throws InterruptedException {
        // Pre-populate cache
        for (int i = 0; i < 3; i++) {
            cache.put((long) i, new QueryPlan(UUID.randomUUID().toString(), "query" + i));
        }

        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    for (int j = 0; j < 100; j++) {
                        cache.get((long) (j % 3));
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Concurrent reads should complete");
        executor.shutdown();
    }
}
