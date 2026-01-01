package com.queryPlan.dto;

import com.queryPlan.dto.base.Sig;

public class SigNormalizedQuery extends Sig {
    private final String normalizedQuery;
    private final Integer parameterCount;

    public SigNormalizedQuery(String normalizedQuery, Integer parameterCount) {
        this.normalizedQuery = normalizedQuery;
        this.parameterCount = parameterCount;
    }
}