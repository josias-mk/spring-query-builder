package io.github.josiasmk.querybuilder.select;

import java.util.List;
import java.util.Objects;

public record SelectedRelation(String relation, String path, List<Selected> fields) {

    public SelectedRelation {
        Objects.requireNonNull(relation, "relation");
        Objects.requireNonNull(path, "path");
        fields = List.copyOf(fields);
    }
}
