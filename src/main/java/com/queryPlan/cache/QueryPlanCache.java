package com.queryPlan.cache;

import com.queryPlan.model.QueryPlan;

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

    private volatile long schemaVersion;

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
        this.schemaVersion = 0L;
    }

    public Optional<QueryPlan> get(long cacheKey) {
        readWriteLock.readLock().lock();
        try {
            CacheEntry cacheEntry = cache.get(cacheKey);
            if (cacheEntry != null) {

                if (cacheEntry.getSchemaVersion() < schemaVersion) {
                    metrics.recordCacheMiss();
                    return Optional.empty();
                }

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
            cache.put(cacheKey, new CacheEntry(newQueryPlan, schemaVersion));
            metrics.updateCacheSize(cache.size());
        } finally {
            readWriteLock.writeLock().unlock();
        }
    }

    public CacheMetrics getMetrics() {
        metrics.updateCacheSize(cache.size());
        return metrics;
    }

    public void clear() {
        readWriteLock.writeLock().lock();
        try {
            cache.clear();
            metrics.reset();
        } finally {
            readWriteLock.writeLock().unlock();
        }
    }

    public void invalidateAll() {
       schemaVersion++;
    }
}