package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.filter.FilterRule;
import java.util.Arrays;
import org.springframework.data.jpa.domain.Specification;

public final class JpaRules {

    private JpaRules() {}

    public static <T> JpaFilterRule<T> spec(Specification<T> specification) {
        return raw -> specification;
    }

    public static <T> JpaFilterRule<T> by(JpaFilterRule<T> rule) {
        return rule;
    }

    public static <T> JpaFilterRule<T> byCondition(FilterRule<T> rule) {
        return new ConditionRule<>(rule);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> JpaFilterRule<T> anyOf(JpaFilterRule<T>... rules) {
        if (rules.length == 0) {
            throw new IllegalArgumentException("a group needs at least one rule");
        }
        return raw -> Arrays.stream(rules).map(rule -> rule.specification(raw)).reduce(Specification::or).orElseThrow();
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> JpaFilterRule<T> allOf(JpaFilterRule<T>... rules) {
        if (rules.length == 0) {
            throw new IllegalArgumentException("a group needs at least one rule");
        }
        return raw -> Arrays.stream(rules).map(rule -> rule.specification(raw)).reduce(Specification::and).orElseThrow();
    }
}
