package io.github.mkjosias.querybuilder.declaration;

import io.github.mkjosias.querybuilder.sort.SortQuery;
import java.util.Objects;

public record CustomSort<E, M>(String name, SortQuery query) implements Sortable<E, M> {

    public CustomSort {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(query, "query");
    }
}
