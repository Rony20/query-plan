package com.queryPlan.service;

import com.queryPlan.cache.CacheMetrics;
import com.queryPlan.cache.QueryPlanCache;
import com.queryPlan.dto.SigQueryResult;
import com.queryPlan.model.NormalizationResult;
import com.queryPlan.model.QueryPlan;
import com.queryPlan.parser.QueryNormalizer;

import java.util.Optional;
import java.util.Random;
import java.util.UUID;

public class QueryService {

    private final QueryPlanCache queryPlanCache;
    private final Random random;

    public QueryService(int cacheCapacity) {
        this.queryPlanCache = new QueryPlanCache(cacheCapacity);
        this.random = new Random();
    }

    public SigQueryResult execute(String sql) {
        if (sql == null) {
            return new SigQueryResult(null, null, false, false, "Sql query required");
        }

        NormalizationResult normalize = null;
        try {
            long startTime = System.nanoTime();
            normalize = QueryNormalizer.normalize(sql);
            long endTime = System.nanoTime();

            queryPlanCache.getMetrics().recordNormalizationTime(endTime - startTime);
        } catch (RuntimeException e) {
            // QueryNormalizer::normalize method throws exception while normalizing the query if there is an invalid query.
            // That exception will be handled here
            return new SigQueryResult(null, null, false, false, e.getMessage());
        }

        long cacheKey = normalize.getCacheKey();
        Optional<QueryPlan> queryPlanOptional = queryPlanCache.get(cacheKey);

        if (queryPlanOptional.isPresent()) {
            return new SigQueryResult(queryPlanOptional.get(), normalize, true, true, null);
        }

        // Simulate random processing delay between 50,000 and 5,000,000 nanoseconds
        long delayNanos = 50_000 + random.nextInt(49_50_001);
        long planStartTime = System.nanoTime();
        while (System.nanoTime() - planStartTime < delayNanos) {
            // Busy wait
        }
        QueryPlan newQueryPlan = new QueryPlan(UUID.randomUUID().toString(), normalize.getNormalizedQuery());
        long planEndTime = System.nanoTime();

        queryPlanCache.getMetrics().recordPlanGenerationTime(planEndTime - planStartTime);

        queryPlanCache.put(cacheKey, newQueryPlan);
        return new SigQueryResult(newQueryPlan, normalize, false, true, null);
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