package io.github.mkjosias.querybuilder.computed;

import java.util.List;
import java.util.Objects;

public record ComputedRelation(String relation, String path, List<Computed> computed) {

    public ComputedRelation {
        Objects.requireNonNull(relation, "relation");
        Objects.requireNonNull(path, "path");
        computed = List.copyOf(computed);
    }
}
