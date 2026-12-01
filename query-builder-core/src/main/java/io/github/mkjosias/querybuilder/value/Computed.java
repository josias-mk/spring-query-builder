package io.github.mkjosias.querybuilder.value;

import java.util.Objects;

public record Computed(String name, ValueRule rule) {

    public Computed {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(rule, "rule");
    }
}
