package io.github.mkjosias.querybuilder.declaration;

public sealed interface Filterable<E, M> permits Binding, FilterBinding, CustomFilter {}
