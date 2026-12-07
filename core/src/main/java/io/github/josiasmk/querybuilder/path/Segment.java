package io.github.josiasmk.querybuilder.path;

import java.util.Objects;

public record Segment(String name, Kind kind, Class<?> valueType) {

    public Segment {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(valueType, "valueType");
    }
}
