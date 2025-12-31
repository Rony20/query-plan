package com.neome.cache;

import java.util.concurrent.atomic.AtomicInteger;

public class CacheMetrics {

    private final AtomicInteger cacheHits = new AtomicInteger(0);

    private final AtomicInteger cacheMisses = new AtomicInteger(0);

    private final AtomicInteger totalQueries = new AtomicInteger(0);

    private final AtomicInteger cacheEvictions = new AtomicInteger(0);

    private volatile int currentCacheSize = 0;

    public void recordCacheHit() {
        cacheHits.incrementAndGet();
        totalQueries.incrementAndGet();
    }

    public void recordCacheMiss() {
        cacheMisses.incrementAndGet();
        totalQueries.incrementAndGet();
    }

    public void recordCacheEviction() {
        cacheEvictions.incrementAndGet();
    }

    public Integer getCacheHits() {
        return cacheHits.get();
    }

    public Integer getCacheMisses() {
        return cacheMisses.get();
    }

    public Integer getTotalQueries() {
        return totalQueries.get();
    }

    public Integer getCacheEvictions() {
        return cacheEvictions.get();
    }

    public int getCurrentCacheSize() {
        return currentCacheSize;
    }

    public Double getCacheHitPercentage() {
        int queries = totalQueries.get();

        if (queries == 0) {
            return 0.0;
        }

        int hits = cacheHits.get();
        return (hits * 100) / (double) queries;
    }

    public Double getCacheMissPercentage() {
        int queries = totalQueries.get();

        if (queries == 0) {
            return 0.0;
        }

        int misses = cacheMisses.get();
        return (misses * 100) / (double) queries;
    }

    public void recordEviction() {
        cacheEvictions.incrementAndGet();
    }

    public void updateCacheSize(int size) {
        currentCacheSize = size;
    }
}