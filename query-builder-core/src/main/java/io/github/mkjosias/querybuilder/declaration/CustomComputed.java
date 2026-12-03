package io.github.mkjosias.querybuilder.declaration;

import io.github.mkjosias.querybuilder.computed.ComputedQuery;
import java.util.Objects;

public non-sealed interface CustomComputed<E> extends Includable<E> {

    String name();

    ComputedQuery query();

    static <E> CustomComputed<E> of(String name, ComputedQuery query) {
        return new Declared<>(name, query);
    }

    record Declared<E>(String name, ComputedQuery query) implements CustomComputed<E> {

        public Declared {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(query, "query");
        }
    }
}
