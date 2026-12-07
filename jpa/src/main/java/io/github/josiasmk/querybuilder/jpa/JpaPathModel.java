package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryParts;
import io.github.josiasmk.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.josiasmk.querybuilder.path.JavaPathModel;
import io.github.josiasmk.querybuilder.path.PathModel;
import io.github.josiasmk.querybuilder.path.ResolvedPath;
import io.github.josiasmk.querybuilder.path.TypedPathModel;
import java.util.List;
import java.util.Objects;

public final class JpaPathModel<T> implements TypedPathModel<T, Query<T>> {

    private final Class<T> type;
    private final JavaPathModel paths;
    private final CriteriaTranslator<T> translator;
    private final List<String> primaryKey;

    JpaPathModel(Class<T> type, CriteriaTranslator<T> translator) {
        this.type = Objects.requireNonNull(type, "type");
        this.paths = new JavaPathModel(type, JpaSegmentKinds.INSTANCE);
        this.translator = Objects.requireNonNull(translator, "translator");
        this.primaryKey = PrimaryKey.attributes(type);
    }

    public JpaPathModel<T> translator(CriteriaTranslator<T> translator) {
        return new JpaPathModel<>(type, translator);
    }

    CriteriaTranslator<T> translator() {
        return translator;
    }

    List<String> primaryKey() {
        return primaryKey;
    }

    @Override
    public Class<? extends BaseQuery> queryType() {
        return Query.class;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> BaseQuery<X> query(QueryParts<X> parts) {
        return (BaseQuery<X>) new Query<>((QueryParts<T>) parts);
    }

    @Override
    public Class<T> type() {
        return type;
    }

    @Override
    public ResolvedPath resolve(String dotPath) {
        return paths.resolve(dotPath);
    }

    @Override
    public PathModel at(ResolvedPath relation) {
        return paths.at(relation);
    }
}
