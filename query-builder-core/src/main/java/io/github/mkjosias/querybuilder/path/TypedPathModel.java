package io.github.mkjosias.querybuilder.path;

public interface TypedPathModel<T> extends PathModel {

    @Override
    Class<T> type();
}
