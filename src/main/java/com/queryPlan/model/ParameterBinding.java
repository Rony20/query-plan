package com.queryPlan.model;

import java.util.Objects;


public class ParameterBinding {

    private final int position;
    private final Object value;
    private final ParameterType type;

    public ParameterBinding(int position, Object value, ParameterType type) {
        this.position = position;
        this.value = value;
        this.type = type;
    }

    public int getPosition() {
        return position;
    }

    public Object getValue() {
        return value;
    }

    public ParameterType getType() {
        return type;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ParameterBinding that = (ParameterBinding) o;
        return position == that.position &&
               Objects.equals(value, that.value) &&
               type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(position, value, type);
    }

    @Override
    public String toString() {
        return "ParameterBinding{" +
               "position=" + position +
               ", value=" + value +
               ", type=" + type +
               '}';
    }

    public enum ParameterType {
        STRING,
        NUMBER,
        NULL
    }
}
