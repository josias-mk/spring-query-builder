package io.github.mkjosias.querybuilder.declaration;

import io.github.mkjosias.querybuilder.filter.FilterQuery;
import java.util.Objects;

public non-sealed interface CustomFilter<E> extends Filterable<E> {

    String name();

    FilterQuery<E> query();

    static <E> CustomFilter<E> of(String name, FilterQuery<E> query) {
        return new Declared<>(name, query);
    }

    record Declared<E>(String name, FilterQuery<E> query) implements CustomFilter<E> {

        public Declared {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(query, "query");
        }
    }
}
