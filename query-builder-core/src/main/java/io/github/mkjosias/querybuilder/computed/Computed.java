package io.github.mkjosias.querybuilder.computed;

import java.util.Objects;

public record Computed(String name, ComputedQuery query) {

    public Computed {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(query, "query");
    }
}
