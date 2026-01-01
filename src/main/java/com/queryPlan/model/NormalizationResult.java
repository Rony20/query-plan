package com.queryPlan.model;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

public class NormalizationResult {
    private final String normalizedQuery;
    private final List<ParameterBinding> parameters;
    private final long cacheKey;

    public NormalizationResult(String normalizedQuery, List<ParameterBinding> parameters) {
        this.normalizedQuery = normalizedQuery;
        this.parameters = parameters;
        this.cacheKey = generateCacheKey(normalizedQuery);
    }

    private long generateCacheKey(String sql) {
        UUID uuid = UUID.nameUUIDFromBytes(sql.getBytes(StandardCharsets.UTF_8));
        return uuid.getMostSignificantBits();
    }

    public String getNormalizedQuery() {
        return normalizedQuery;
    }

    public List<ParameterBinding> getParameters() {
        return parameters;
    }

    public long getCacheKey() {
        return cacheKey;
    }

    @Override
    public String toString() {
        return "Query: " + normalizedQuery + "\nParameters: " + parameters;
    }


}