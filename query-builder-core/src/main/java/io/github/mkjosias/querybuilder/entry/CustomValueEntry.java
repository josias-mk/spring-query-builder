package io.github.mkjosias.querybuilder.entry;

import io.github.mkjosias.querybuilder.value.ValueRule;
import java.util.Objects;

public record CustomValueEntry<E>(String name, ValueRule rule) implements IncludeEntry<E> {

    public CustomValueEntry {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(rule, "rule");
    }
}
