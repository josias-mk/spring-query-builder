package io.github.mkjosias.querybuilder.condition;

import java.util.List;

public interface ConditionVisitor<R> {

    R comparison(String path, Operator operator, List<?> values);

    R and(R left, R right);

    R or(R left, R right);

    default R quantified(Quantifier quantifier, String path, Condition<?> condition) {
        throw new UnsupportedOperationException("this module cannot read a condition on every or no row of a list: " + path);
    }

    default R nativeCondition(Native<?> condition) {
        throw new UnsupportedOperationException("this module cannot read a native condition: " + condition.getClass().getName());
    }
}
