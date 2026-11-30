package io.github.mkjosias.querybuilder.select;

import java.util.Objects;

public record Selected(String name, String path) {

    public Selected {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(path, "path");
    }
}
