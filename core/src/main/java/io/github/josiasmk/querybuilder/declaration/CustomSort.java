package io.github.josiasmk.querybuilder.declaration;

import io.github.josiasmk.querybuilder.sort.SortQuery;
import java.util.Objects;

public record CustomSort<E, M>(String name, SortQuery query) implements Sortable<E, M> {

    public CustomSort {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(query, "query");
    }
}
