package io.github.josiasmk.querybuilder.condition;

public record And<T>(Condition<T> left, Condition<T> right) implements Condition<T> {

    @Override
    public <R> R accept(ConditionVisitor<R> visitor) {
        return visitor.and(left.accept(visitor), right.accept(visitor));
    }
}
