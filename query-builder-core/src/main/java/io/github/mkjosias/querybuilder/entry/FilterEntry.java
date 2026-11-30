package io.github.mkjosias.querybuilder.entry;

public sealed interface FilterEntry<E> permits Property, FilterProperty, RuleEntry {}
