package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.declaration.CustomComputed;
import java.util.Objects;
import org.springframework.data.jpa.domain.PredicateSpecification;

public record JpaAggregate<E>(String name, JpaAggregateQuery<E> query) implements CustomComputed<E, JpaPathModel<?>> {

    public JpaAggregate {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(query, "query");
    }

    public JpaAggregate<E> where(PredicateSpecification<?> condition) {
        return new JpaAggregate<>(name, query.where(condition));
    }
}
