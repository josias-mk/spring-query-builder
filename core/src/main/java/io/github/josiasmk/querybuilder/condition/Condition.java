package io.github.josiasmk.querybuilder.condition;

public sealed interface Condition<T> permits Comparison, And, Or, Native, Quantified {

    <R> R accept(ConditionVisitor<R> visitor);

    default Condition<T> and(Condition<T> other) {
        return new And<>(this, other);
    }

    default Condition<T> or(Condition<T> other) {
        return new Or<>(this, other);
    }
}
