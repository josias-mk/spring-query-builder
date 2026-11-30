package io.github.mkjosias.querybuilder.condition;

public record Native<T>(Object payload) implements Condition<T> {

    @Override
    public <R> R accept(ConditionVisitor<R> visitor) {
        return visitor.nativeCondition(payload);
    }
}
