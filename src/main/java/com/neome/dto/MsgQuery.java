package com.neome.dto;

import com.neome.dto.base.Msg;

public class MsgQuery extends Msg {
    private final String query;

    public MsgQuery(String query) {
        this.query = query;
    }

    public String getQuery() {
        return query;
    }
}