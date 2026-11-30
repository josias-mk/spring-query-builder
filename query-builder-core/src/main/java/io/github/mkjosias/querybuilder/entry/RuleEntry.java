package io.github.mkjosias.querybuilder.entry;

import io.github.mkjosias.querybuilder.filter.FilterRule;
import java.util.Objects;

public record RuleEntry<E>(String name, FilterRule<E> rule) implements FilterEntry<E> {

    public RuleEntry {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(rule, "rule");
    }
}
