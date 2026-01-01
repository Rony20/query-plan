package com.neome.dto;

import com.neome.dto.base.Sig;

public class SigCacheClear extends Sig {
    private final boolean success;

    public SigCacheClear(boolean success) {
        this.success = success;
    }
}