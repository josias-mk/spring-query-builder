package io.github.mkjosias.querybuilder.entry;

import io.github.mkjosias.querybuilder.filter.FilterRule;

public final class Entries {

    private Entries() {}

    public static Property property(String name) {
        return new Property(name, null);
    }

    public static Property property(String name, String path) {
        return new Property(name, path);
    }

    public static <E> FilterEntry<E> rule(String name, FilterRule<E> rule) {
        return new RuleEntry<>(name, rule);
    }
}
