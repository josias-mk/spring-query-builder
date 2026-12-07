package io.github.josiasmk.querybuilder.condition;

import java.util.List;

public record Comparison<T>(String path, Operator operator, List<?> values) implements Condition<T> {

    public Comparison {
        values = List.copyOf(values);
    }

    @Override
    public <R> R accept(ConditionVisitor<R> visitor) {
        return visitor.comparison(path, operator, values);
    }
}
