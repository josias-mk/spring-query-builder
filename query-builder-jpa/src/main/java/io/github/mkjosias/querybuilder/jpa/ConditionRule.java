package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.conversion.DefaultConversion;
import io.github.mkjosias.querybuilder.filter.FilterRule;
import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import org.springframework.data.jpa.domain.Specification;

final class ConditionRule<T> implements JpaFilterRule<T> {

    private final FilterRule<T> rule;

    ConditionRule(FilterRule<T> rule) {
        this.rule = rule;
    }

    FilterRule<T> rule() {
        return rule;
    }

    @Override
    public Specification<T> specification(String raw) {
        return rule.read(raw, new DefaultConversion()).accept(CriteriaTranslator.<T>standard());
    }
}
