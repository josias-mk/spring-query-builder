package io.github.josiasmk.querybuilder.path;

import io.github.josiasmk.querybuilder.PlainQuery;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryParts;

public interface PathModel {

    default Class<? extends BaseQuery> queryType() {
        return PlainQuery.class;
    }

    default <T> BaseQuery<T> query(QueryParts<T> parts) {
        return new PlainQuery<>(parts);
    }

    Class<?> type();

    default String declarationName() {
        return "";
    }

    ResolvedPath resolve(String dotPath);

    PathModel at(ResolvedPath relation);
}
