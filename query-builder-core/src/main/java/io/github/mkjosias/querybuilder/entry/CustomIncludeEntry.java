package io.github.mkjosias.querybuilder.entry;

import java.util.Objects;

public record CustomIncludeEntry<E>(String name, Object rule) implements IncludeEntry<E> {

    public CustomIncludeEntry {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(rule, "rule");
    }
}
