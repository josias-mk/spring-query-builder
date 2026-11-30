package io.github.mkjosias.querybuilder.condition;

import java.util.List;

public interface ConditionVisitor<R> {

    R comparison(String path, Operator operator, List<?> values);

    R and(R left, R right);

    R or(R left, R right);

    default R nativeCondition(Object payload) {
        throw new UnsupportedOperationException("this module cannot read a native condition: " + payload.getClass().getName());
    }
}
