package io.github.mkjosias.querybuilder.declaration;

import io.github.mkjosias.querybuilder.include.IncludeQuery;
import java.util.Objects;

public record CustomInclude<E>(String name, IncludeQuery query) implements Includable<E> {

    public CustomInclude {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(query, "query");
    }
}
