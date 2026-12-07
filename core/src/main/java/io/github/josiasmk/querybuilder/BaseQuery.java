package io.github.josiasmk.querybuilder;

import io.github.josiasmk.querybuilder.computed.Computed;
import io.github.josiasmk.querybuilder.computed.ComputedRelation;
import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.include.Include;
import io.github.josiasmk.querybuilder.path.PathModel;
import io.github.josiasmk.querybuilder.select.Selected;
import io.github.josiasmk.querybuilder.select.SelectedRelation;
import io.github.josiasmk.querybuilder.sort.RequestedCustomSort;
import io.github.josiasmk.querybuilder.sort.SortQuery;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.Sort;

public abstract class BaseQuery<T> {

    private final QueryParts<T> parts;

    protected BaseQuery(QueryParts<T> parts) {
        this.parts = Objects.requireNonNull(parts, "parts");
    }

    public Optional<Condition<T>> condition() {
        return parts.condition();
    }

    public Sort sort() {
        return parts.sort();
    }

    public List<Include<T>> includes() {
        return parts.includes();
    }

    public List<RequestedCustomSort> customSorts() {
        return parts.customSorts();
    }

    public Map<String, SortQuery> sortQueries() {
        return parts.sortQueries();
    }

    public List<Selected> fields() {
        return parts.fields();
    }

    public List<SelectedRelation> relationFields() {
        return parts.relationFields();
    }

    public List<Computed> computed() {
        return parts.computed();
    }

    public List<ComputedRelation> computedRelations() {
        return parts.computedRelations();
    }

    public PathModel paths() {
        return parts.paths();
    }

    public boolean includes(String path) {
        return includes().stream()
                .map(Include::path)
                .anyMatch(included -> included.equals(path) || included.startsWith(path + "."));
    }
}
