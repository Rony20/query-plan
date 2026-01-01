package com.queryPlan.model;

import java.util.Objects;

public class QueryPlan {

    private final String planId;

    private final String normalizedQuery;

    public QueryPlan(String planId, String normalizedQuery) {
        this.planId = planId;
        this.normalizedQuery = normalizedQuery;
    }

    public String getPlanId() {
        return planId;
    }

    public String getNormalizedQuery() {
        return normalizedQuery;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        QueryPlan queryPlan = (QueryPlan) o;
        return Objects.equals(planId, queryPlan.planId) && Objects.equals(normalizedQuery, queryPlan.normalizedQuery);
    }

    @Override
    public int hashCode() {
        return Objects.hash(planId, normalizedQuery);
    }
}