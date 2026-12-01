package io.github.mkjosias.querybuilder.value;

import java.util.List;
import java.util.Objects;

public record ComputedRelation(String relation, String path, List<Computed> values) {

    public ComputedRelation {
        Objects.requireNonNull(relation, "relation");
        Objects.requireNonNull(path, "path");
        values = List.copyOf(values);
    }
}
