package io.github.mkjosias.querybuilder.computed;

import io.github.mkjosias.querybuilder.path.PathModel;
import java.util.List;

public interface ComputedQuery {

    default void bind(PathModel paths) {}

    default List<String> paths() {
        return List.of();
    }
}
