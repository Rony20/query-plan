package com.queryPlan.dto;

import com.queryPlan.dto.base.Sig;

public class SigCacheClear extends Sig {
    private final boolean success;

    public SigCacheClear(boolean success) {
        this.success = success;
    }
}