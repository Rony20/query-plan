package com.queryPlan.dto;

import com.queryPlan.dto.base.Sig;
import com.queryPlan.model.NormalizationResult;
import com.queryPlan.model.QueryPlan;

public class SigQueryResult extends Sig {
    private final QueryPlan plan;
    private final NormalizationResult normalizedQuery;
    private final boolean cacheHit;
    private final boolean success;
    private final String errorMessage;

    public SigQueryResult(QueryPlan plan, NormalizationResult normalizedQuery, boolean cacheHit, boolean success, String errorMessage) {
        this.plan = plan;
        this.normalizedQuery = normalizedQuery;
        this.cacheHit = cacheHit;
        this.success = success;
        this.errorMessage = errorMessage;
    }

    public QueryPlan getPlan() {
        return plan;
    }

    public NormalizationResult getNormalizedQuery() {
        return normalizedQuery;
    }

    public boolean isCacheHit() {
        return cacheHit;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}