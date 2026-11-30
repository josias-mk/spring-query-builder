package io.github.mkjosias.querybuilder.entry;

import java.util.Objects;

public record CustomSortEntry<E>(String name, Object rule) implements SortEntry<E> {

    public CustomSortEntry {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(rule, "rule");
    }
}
