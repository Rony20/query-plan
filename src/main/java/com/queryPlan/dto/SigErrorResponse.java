package com.queryPlan.dto;

import com.queryPlan.dto.base.Sig;

public class SigErrorResponse extends Sig {
    private String error;
    private int statusCode;

    public SigErrorResponse() {
    }

    public SigErrorResponse(String error, int statusCode) {
        this.error = error;
        this.statusCode = statusCode;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(int statusCode) {
        this.statusCode = statusCode;
    }

    @Override
    public String toString() {
        return "SigErrorResponse{" +
                "error='" + error + '\'' +
                ", statusCode=" + statusCode +
                '}';
    }
}