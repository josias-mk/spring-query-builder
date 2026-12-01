package io.github.mkjosias.querybuilder.entry;

public sealed interface IncludeEntry<E> permits Property, CustomIncludeEntry, CustomValueEntry {}
