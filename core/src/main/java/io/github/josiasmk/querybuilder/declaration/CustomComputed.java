package io.github.josiasmk.querybuilder.declaration;

import io.github.josiasmk.querybuilder.computed.ComputedQuery;
import java.util.Objects;

public non-sealed interface CustomComputed<E, M> extends Includable<E, M> {

    String name();

    ComputedQuery query();

    static <E, M> CustomComputed<E, M> of(String name, ComputedQuery query) {
        return new Declared<>(name, query);
    }

    record Declared<E, M>(String name, ComputedQuery query) implements CustomComputed<E, M> {

        public Declared {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(query, "query");
        }
    }
}
