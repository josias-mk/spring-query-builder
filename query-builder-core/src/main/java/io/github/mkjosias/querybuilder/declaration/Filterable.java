package io.github.mkjosias.querybuilder.declaration;

public sealed interface Filterable<E> permits Binding, FilterBinding, CustomFilter {}
