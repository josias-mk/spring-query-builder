package io.github.mkjosias.querybuilder.path;

public enum Kind {
    VALUE,
    EMBEDDED,
    ONE,
    MANY,
    ELEMENTS;

    public boolean isList() {
        return this == MANY || this == ELEMENTS;
    }

    public boolean isRelation() {
        return this == ONE || isList();
    }
}
