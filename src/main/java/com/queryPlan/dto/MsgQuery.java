package com.queryPlan.dto;

import com.queryPlan.dto.base.Msg;

public class MsgQuery extends Msg {
    private final String query;

    public MsgQuery(String query) {
        this.query = query;
    }

    public String getQuery() {
        return query;
    }
}