package io.github.mkjosias.querybuilder.declaration;

public sealed interface Includable<E> permits Binding, CustomInclude, CustomComputed {}
