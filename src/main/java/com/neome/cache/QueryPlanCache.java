package com.neome.cache;

import com.neome.model.QueryPlan;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class QueryPlanCache {
    private final int maxCapacity;
    private final CacheMetrics metrics;
    private final Map<Long, CacheEntry> cache;
    private final ReadWriteLock readWriteLock = new ReentrantReadWriteLock();

    public QueryPlanCache(int capacity) {
        this.maxCapacity = capacity;
        this.metrics = new CacheMetrics();
        this.cache = new LinkedHashMap<>(capacity + 1, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, CacheEntry> eldest) {
                boolean shouldRemove = size() > maxCapacity;
                if (shouldRemove) {
                    metrics.recordEviction();
                }
                return shouldRemove;
            }
        };
    }

    public Optional<QueryPlan> get(long cacheKey) {
        readWriteLock.readLock().lock();
        try {
            CacheEntry cacheEntry = cache.get(cacheKey);
            if (cacheEntry != null) {
                metrics.recordCacheHit();
                return Optional.of(cacheEntry.getQueryPlan());
            }

            metrics.recordCacheMiss();
            return Optional.empty();

        } finally {
            readWriteLock.readLock().unlock();
        }
    }

    public void put(long cacheKey, QueryPlan newQueryPlan) {
        readWriteLock.writeLock().lock();
        try {
            cache.put(cacheKey, new CacheEntry(newQueryPlan));
            metrics.updateCacheSize(cache.size());
        } finally {
            readWriteLock.writeLock().unlock();
        }
    }

    public CacheMetrics getMetrics() {
        metrics.updateCacheSize(cache.size());
        return metrics;
    }
}