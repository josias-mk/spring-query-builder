package io.github.josiasmk.querybuilder.path;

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
