package io.github.josiasmk.querybuilder.computed;

import io.github.josiasmk.querybuilder.path.PathModel;
import java.util.List;

public interface ComputedQuery {

    default void bind(PathModel paths) {}

    default List<String> paths() {
        return List.of();
    }
}
