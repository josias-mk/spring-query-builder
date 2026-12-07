package io.github.josiasmk.querybuilder.path;

import io.github.josiasmk.querybuilder.BaseQuery;

public interface TypedPathModel<T, Q extends BaseQuery<T>> extends PathModel {

    @Override
    Class<T> type();
}
