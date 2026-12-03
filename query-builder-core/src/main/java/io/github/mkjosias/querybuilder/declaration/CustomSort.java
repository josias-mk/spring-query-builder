package io.github.mkjosias.querybuilder.declaration;

import io.github.mkjosias.querybuilder.sort.SortQuery;
import java.util.Objects;

public record CustomSort<E>(String name, SortQuery query) implements Sortable<E> {

    public CustomSort {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(query, "query");
    }
}
