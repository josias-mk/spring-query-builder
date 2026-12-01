package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.condition.Native;
import io.github.mkjosias.querybuilder.entry.CustomIncludeEntry;
import io.github.mkjosias.querybuilder.entry.CustomSortEntry;
import io.github.mkjosias.querybuilder.entry.CustomValueEntry;
import io.github.mkjosias.querybuilder.entry.Entries;
import io.github.mkjosias.querybuilder.entry.FilterEntry;
import io.github.mkjosias.querybuilder.entry.IncludeEntry;
import io.github.mkjosias.querybuilder.entry.Property;
import io.github.mkjosias.querybuilder.entry.RuleEntry;
import io.github.mkjosias.querybuilder.entry.SortEntry;
import io.github.mkjosias.querybuilder.filter.FilterRule;

public final class JpaEntries {

    private JpaEntries() {}

    public static Property property(String name) {
        return Entries.property(name);
    }

    public static Property property(String name, String path) {
        return Entries.property(name, path);
    }

    @SuppressWarnings("overloads")
    public static <E> FilterEntry<E> rule(String name, FilterRule<E> rule) {
        return Entries.rule(name, rule);
    }

    public static <E> FilterEntry<E> rule(String name, JpaFilterRule<E> rule) {
        if (rule instanceof ConditionRule<E> condition) {
            return new RuleEntry<>(name, condition.rule());
        }
        FilterRule<E> adapter = (raw, conversion) -> new Native<E>(rule.specification(raw));
        return new RuleEntry<>(name, adapter);
    }

    public static <E> SortEntry<E> rule(String name, JpaSortRule<E> rule) {
        return new CustomSortEntry<>(name, rule);
    }

    @SuppressWarnings("overloads")
    public static <E> IncludeEntry<E> rule(String name, JpaIncludeRule<E> rule) {
        return new CustomIncludeEntry<>(name, rule);
    }

    @SuppressWarnings("overloads")
    public static <E> IncludeEntry<E> rule(String name, JpaValueRule<E> rule) {
        return new CustomValueEntry<>(name, rule);
    }
}
