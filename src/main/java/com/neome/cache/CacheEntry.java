package com.neome.cache;

import com.neome.model.QueryPlan;

public class CacheEntry {
    private final QueryPlan queryPlan;

    public CacheEntry(QueryPlan queryPlan) {
        this.queryPlan = queryPlan;
    }

    public QueryPlan getQueryPlan() {
        return queryPlan;
    }
}