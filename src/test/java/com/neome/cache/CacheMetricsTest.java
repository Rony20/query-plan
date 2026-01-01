package com.neome.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CacheMetrics Tests")
class CacheMetricsTest {

    private CacheMetrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new CacheMetrics();
    }

    @Test
    @DisplayName("Should initialize with zero values")
    void testInitialState() {
        assertEquals(0, metrics.getCacheHits());
        assertEquals(0, metrics.getCacheMisses());
        assertEquals(0, metrics.getTotalQueries());
        assertEquals(0, metrics.getCurrentCacheSize());
        assertEquals(0, metrics.getCacheEvictions());
        assertEquals(0.0, metrics.getCacheHitPercentage());
        assertEquals(0.0, metrics.getCacheMissPercentage());
    }

    @Test
    @DisplayName("Should record cache hits correctly")
    void testRecordCacheHit() {
        metrics.recordCacheHit();
        assertEquals(1, metrics.getCacheHits());
        assertEquals(1, metrics.getTotalQueries());

        metrics.recordCacheHit();
        assertEquals(2, metrics.getCacheHits());
        assertEquals(2, metrics.getTotalQueries());
    }

    @Test
    @DisplayName("Should record cache misses correctly")
    void testRecordCacheMiss() {
        metrics.recordCacheMiss();
        assertEquals(1, metrics.getCacheMisses());
        assertEquals(1, metrics.getTotalQueries());

        metrics.recordCacheMiss();
        assertEquals(2, metrics.getCacheMisses());
        assertEquals(2, metrics.getTotalQueries());
    }

    @Test
    @DisplayName("Should record evictions correctly")
    void testRecordEviction() {
        metrics.recordEviction();
        assertEquals(1, metrics.getCacheEvictions());

        metrics.recordEviction();
        assertEquals(2, metrics.getCacheEvictions());
    }

    @Test
    @DisplayName("Should calculate cache hit percentage correctly")
    void testCacheHitPercentage() {
        metrics.recordCacheHit();
        metrics.recordCacheHit();
        metrics.recordCacheHit();
        metrics.recordCacheMiss();

        double expected = (3.0 / 4.0) * 100;
        assertEquals(expected, metrics.getCacheHitPercentage(), 0.01);
    }

    @Test
    @DisplayName("Should calculate cache miss percentage correctly")
    void testCacheMissPercentage() {
        metrics.recordCacheHit();
        metrics.recordCacheMiss();
        metrics.recordCacheMiss();
        metrics.recordCacheMiss();

        double expected = (3.0 / 4.0) * 100;
        assertEquals(expected, metrics.getCacheMissPercentage(), 0.01);
    }

    @Test
    @DisplayName("Should return 0% for hit/miss percentage when no queries")
    void testPercentageWithNoQueries() {
        assertEquals(0.0, metrics.getCacheHitPercentage());
        assertEquals(0.0, metrics.getCacheMissPercentage());
    }

    @Test
    @DisplayName("Should return 100% hit percentage when all hits")
    void testAllHits() {
        for (int i = 0; i < 10; i++) {
            metrics.recordCacheHit();
        }

        assertEquals(100.0, metrics.getCacheHitPercentage(), 0.01);
        assertEquals(0.0, metrics.getCacheMissPercentage(), 0.01);
    }

    @Test
    @DisplayName("Should return 100% miss percentage when all misses")
    void testAllMisses() {
        for (int i = 0; i < 10; i++) {
            metrics.recordCacheMiss();
        }

        assertEquals(0.0, metrics.getCacheHitPercentage(), 0.01);
        assertEquals(100.0, metrics.getCacheMissPercentage(), 0.01);
    }

    @Test
    @DisplayName("Should track total queries correctly")
    void testTotalQueries() {
        metrics.recordCacheHit();
        metrics.recordCacheHit();
        metrics.recordCacheMiss();
        metrics.recordCacheMiss();
        metrics.recordCacheMiss();

        assertEquals(5, metrics.getTotalQueries());
        assertEquals(2, metrics.getCacheHits());
        assertEquals(3, metrics.getCacheMisses());
    }

    @Test
    @DisplayName("Should be thread-safe for concurrent operations")
    void testThreadSafety() throws InterruptedException {
        int threadCount = 10;
        int operationsPerThread = 1000;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            executor.submit(() -> {
                try {
                    for (int j = 0; j < operationsPerThread; j++) {
                        if (threadId % 2 == 0) {
                            metrics.recordCacheHit();
                        } else {
                            metrics.recordCacheMiss();
                        }
                        metrics.recordEviction();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS));
        executor.shutdown();

        int expectedTotalQueries = threadCount * operationsPerThread;
        int expectedEvictions = threadCount * operationsPerThread;
        int expectedCacheSize = threadCount * operationsPerThread;

        assertEquals(expectedTotalQueries, metrics.getTotalQueries());
        assertEquals(expectedEvictions, metrics.getCacheEvictions());
        assertEquals(expectedCacheSize, metrics.getCurrentCacheSize());
    }

    @Test
    @DisplayName("Should handle large numbers correctly")
    void testLargeNumbers() {
        for (int i = 0; i < 10000; i++) {
            metrics.recordCacheHit();
        }
        for (int i = 0; i < 5000; i++) {
            metrics.recordCacheMiss();
        }

        assertEquals(10000, metrics.getCacheHits());
        assertEquals(5000, metrics.getCacheMisses());
        assertEquals(15000, metrics.getTotalQueries());
        assertEquals(66.66, metrics.getCacheHitPercentage(), 0.1);
        assertEquals(33.33, metrics.getCacheMissPercentage(), 0.1);
    }

    @Test
    @DisplayName("Should maintain consistency between hits, misses, and total")
    void testConsistency() {
        for (int i = 0; i < 100; i++) {
            if (i % 3 == 0) {
                metrics.recordCacheHit();
            } else {
                metrics.recordCacheMiss();
            }
        }

        int total = metrics.getCacheHits() + metrics.getCacheMisses();
        assertEquals(total, metrics.getTotalQueries());
    }

    @Test
    @DisplayName("Should handle percentage calculation with rounding")
    void testPercentageRounding() {
        metrics.recordCacheHit();
        metrics.recordCacheMiss();
        metrics.recordCacheMiss();

        // 1 hit out of 3 = 33.333...%
        double hitPercentage = metrics.getCacheHitPercentage();
        assertTrue(hitPercentage >= 33.0 && hitPercentage <= 34.0);
    }
}
