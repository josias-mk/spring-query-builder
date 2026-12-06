package io.github.mkjosias.querybuilder.condition;

public record Quantified<T>(Quantifier quantifier, String path, Condition<T> condition) implements Condition<T> {

    @Override
    public <R> R accept(ConditionVisitor<R> visitor) {
        return visitor.quantified(quantifier, path, condition);
    }
}
