package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.mkjosias.querybuilder.path.JavaPathModel;
import io.github.mkjosias.querybuilder.path.PathModel;
import io.github.mkjosias.querybuilder.path.ResolvedPath;
import io.github.mkjosias.querybuilder.path.TypedPathModel;
import java.util.List;
import java.util.Objects;

public final class JpaPathModel<T> implements TypedPathModel<T> {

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
