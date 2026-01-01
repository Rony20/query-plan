package com.queryPlan.cache;

import com.queryPlan.model.QueryPlan;

public class CacheEntry {
    private final QueryPlan queryPlan;

    private final long schemaVersion;

    public CacheEntry(QueryPlan queryPlan, long schemaVersion) {
        this.queryPlan = queryPlan;
        this.schemaVersion = schemaVersion;
    }

    public QueryPlan getQueryPlan() {
        return queryPlan;
    }

    public long getSchemaVersion() {
        return schemaVersion;
    }
}