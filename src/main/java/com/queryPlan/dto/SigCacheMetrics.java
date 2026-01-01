package com.queryPlan.dto;

import com.queryPlan.dto.base.Sig;

public class SigCacheMetrics extends Sig {

    private final int cacheHits;

    private final int cacheMisses;

    private final int totalQueries;

    private final int currentCacheSize;

    private final int cacheEvictions;

    private final double cacheHitPercentage;

    private final double cacheMissPercentage;

    private final double averageNormalizationTimeMs;

    private final double averagePlanGenerationTimeMs;

    public SigCacheMetrics(int cacheHits, int cacheMisses, int totalQueries, int currentCacheSize, int cacheEvictions, double cacheHitPercentage, double cacheMissPercentage, double averageNormalizationTimeMs, double averagePlanGenerationTimeMs) {
        this.cacheHits = cacheHits;
        this.cacheMisses = cacheMisses;
        this.totalQueries = totalQueries;
        this.currentCacheSize = currentCacheSize;
        this.cacheEvictions = cacheEvictions;
        this.cacheHitPercentage = cacheHitPercentage;
        this.cacheMissPercentage = cacheMissPercentage;
        this.averageNormalizationTimeMs = averageNormalizationTimeMs;
        this.averagePlanGenerationTimeMs = averagePlanGenerationTimeMs;
    }

    public int getHits() {
        return cacheHits;
    }

    public int getMisses() {
        return cacheMisses;
    }

    public int getTotalQueries() {
        return totalQueries;
    }

    public int getCacheSize() {
        return currentCacheSize;
    }

    public int getEvictions() {
        return cacheEvictions;
    }

    public double getCacheHitPercentage() {
        return cacheHitPercentage;
    }

    public double getCacheMissPercentage() {
        return cacheMissPercentage;
    }
}