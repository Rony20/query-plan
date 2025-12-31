package com.neome.service;

import com.neome.cache.CacheMetrics;
import com.neome.cache.QueryPlanCache;
import com.neome.dto.SigQueryResult;
import com.neome.model.NormalizationResult;
import com.neome.model.QueryPlan;
import com.neome.parser.QueryNormalizer;

import java.util.Optional;
import java.util.UUID;

public class QueryService {

    private final int cacheCapacity;
    private final QueryPlanCache queryPlanCache;

    public QueryService(int cacheCapacity) {
        this.cacheCapacity = cacheCapacity;
        this.queryPlanCache = new QueryPlanCache(cacheCapacity);
    }

    public SigQueryResult execute(String sql) {
        NormalizationResult normalize = QueryNormalizer.normalize(sql);
        long cacheKey = normalize.getCacheKey();
        Optional<QueryPlan> queryPlanOptional = queryPlanCache.get(cacheKey);

        if (queryPlanOptional.isPresent()) {
            return new SigQueryResult(queryPlanOptional.get(), normalize, true, true, null);
        }

        QueryPlan newQueryPlan = new QueryPlan(UUID.randomUUID().toString(), normalize.getNormalizedQuery());
        queryPlanCache.put(cacheKey, newQueryPlan);
        return new SigQueryResult(newQueryPlan, normalize, false, true, null);
    }

    public CacheMetrics getMetrics() {
        return queryPlanCache.getMetrics();
    }

}