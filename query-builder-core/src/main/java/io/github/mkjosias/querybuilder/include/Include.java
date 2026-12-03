package io.github.mkjosias.querybuilder.include;

public record Include<T>(String name, String path, boolean list, IncludeQuery custom) {

    public Include(String name, String path, boolean list) {
        this(name, path, list, null);
    }
}
