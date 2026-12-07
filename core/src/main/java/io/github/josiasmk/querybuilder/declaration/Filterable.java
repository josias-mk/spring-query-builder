package io.github.josiasmk.querybuilder.declaration;

public sealed interface Filterable<E, M> permits Binding, FilterBinding, CustomFilter {}
