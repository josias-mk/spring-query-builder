package io.github.josiasmk.querybuilder.condition;

import java.util.Objects;

public final class Operator {

    public static final Operator IS = new Operator("is");
    public static final Operator IS_NOT = new Operator("isNot");
    public static final Operator IN = new Operator("in");
    public static final Operator GREATER_THAN = new Operator("greaterThan");
    public static final Operator LESS_THAN = new Operator("lessThan");
    public static final Operator STARTS_WITH = new Operator("startsWith");
    public static final Operator ENDS_WITH = new Operator("endsWith");
    public static final Operator AT_LEAST = new Operator("atLeast");
    public static final Operator AT_MOST = new Operator("atMost");
    public static final Operator BETWEEN = new Operator("between");
    public static final Operator IS_EMPTY = new Operator("isEmpty");
    public static final Operator IS_NOT_EMPTY = new Operator("isNotEmpty");
    public static final Operator CONTAINS = new Operator("contains");
    public static final Operator EXACT = new Operator("exact");

    private final String name;

    public Operator(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public String name() {
        return name;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Operator that && name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
