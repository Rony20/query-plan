package com.neome.service;

import com.neome.cache.CacheMetrics;
import com.neome.cache.QueryPlanCache;
import com.neome.dto.SigQueryResult;
import com.neome.model.NormalizationResult;
import com.neome.model.QueryPlan;
import com.neome.parser.QueryNormalizer;

import java.util.Optional;
import java.util.Random;
import java.util.UUID;

public class QueryService {

    private final int cacheCapacity;
    private final QueryPlanCache queryPlanCache;
    private final Random random;

    public QueryService(int cacheCapacity) {
        this.cacheCapacity = cacheCapacity;
        this.queryPlanCache = new QueryPlanCache(cacheCapacity);
        this.random = new Random();
    }

    public SigQueryResult execute(String sql) {
        if (sql == null) {
            return new SigQueryResult(null, null, false, false, "Sql query required");
        }

        try {
            long startTime = System.nanoTime();
            NormalizationResult normalize = QueryNormalizer.normalize(sql);
            long endTime = System.nanoTime();

            queryPlanCache.getMetrics().recordNormalizationTime(endTime - startTime);

            long cacheKey = normalize.getCacheKey();
            Optional<QueryPlan> queryPlanOptional = queryPlanCache.get(cacheKey);

            if (queryPlanOptional.isPresent()) {
                return new SigQueryResult(queryPlanOptional.get(), normalize, true, true, null);
            }

            // Simulate random processing delay between 50,000 and 5,000,000 nanoseconds
            long delayNanos = 50_000 + random.nextInt(49_50_001);
            startTime = System.nanoTime();
            while (System.nanoTime() - startTime < delayNanos) {
                // Busy wait
            }
            QueryPlan newQueryPlan = new QueryPlan(UUID.randomUUID().toString(), normalize.getNormalizedQuery());
            endTime = System.nanoTime();

            queryPlanCache.getMetrics().recordPlanGenerationTime(endTime - startTime);

            queryPlanCache.put(cacheKey, newQueryPlan);
            return new SigQueryResult(newQueryPlan, normalize, false, true, null);
        } catch (RuntimeException e) {
            return new SigQueryResult(null, null, false, false, e.getMessage());
        }
    }

    public CacheMetrics getMetrics() {
        return queryPlanCache.getMetrics();
    }

    public void clearCache() {
        queryPlanCache.clear();
    }

    public void invalidateAll() {
        queryPlanCache.invalidateAll();
    }
}