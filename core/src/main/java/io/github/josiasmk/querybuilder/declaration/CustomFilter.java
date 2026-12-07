package io.github.josiasmk.querybuilder.declaration;

import io.github.josiasmk.querybuilder.filter.FilterQuery;
import java.util.Objects;

public non-sealed interface CustomFilter<E, M> extends Filterable<E, M> {

    String name();

    FilterQuery<E> query();

    static <E, M> CustomFilter<E, M> of(String name, FilterQuery<E> query) {
        return new Declared<>(name, query);
    }

    record Declared<E, M>(String name, FilterQuery<E> query) implements CustomFilter<E, M> {

        public Declared {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(query, "query");
        }
    }
}
