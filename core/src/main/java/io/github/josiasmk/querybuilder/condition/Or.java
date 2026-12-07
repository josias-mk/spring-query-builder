package io.github.josiasmk.querybuilder.condition;

public record Or<T>(Condition<T> left, Condition<T> right) implements Condition<T> {

    @Override
    public <R> R accept(ConditionVisitor<R> visitor) {
        return visitor.or(left.accept(visitor), right.accept(visitor));
    }
}
