package io.github.mkjosias.querybuilder.condition;

public non-sealed interface Native<T> extends Condition<T> {

    @Override
    default <R> R accept(ConditionVisitor<R> visitor) {
        return visitor.nativeCondition(this);
    }
}
