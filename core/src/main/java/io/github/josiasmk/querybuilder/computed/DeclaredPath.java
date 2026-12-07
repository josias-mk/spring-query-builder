package io.github.josiasmk.querybuilder.computed;

import java.util.Objects;

public record DeclaredPath(Class<?> root, String path, String origin) {

    public DeclaredPath {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(origin, "origin");
    }
}
