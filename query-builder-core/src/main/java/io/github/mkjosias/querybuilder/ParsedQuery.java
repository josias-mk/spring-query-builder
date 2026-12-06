package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.computed.Computed;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.path.PathModel;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import io.github.mkjosias.querybuilder.sort.RequestedCustomSort;
import io.github.mkjosias.querybuilder.sort.SortQuery;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Sort;

public record ParsedQuery<T>(
        Optional<Condition<T>> condition,
        Sort sort,
        List<Include<T>> includes,
        List<RequestedCustomSort> customSorts,
        Map<String, SortQuery> sortQueries,
        List<Selected> fields,
        List<SelectedRelation> relationFields,
        List<Computed> computed,
        List<ComputedRelation> computedRelations,
        PathModel paths) {

    public ParsedQuery(Optional<Condition<T>> condition, Sort sort, List<Include<T>> includes) {
        this(condition, sort, includes, List.of(), Map.of(), List.of(), List.of(), List.of(), List.of(), null);
    }

    public boolean includes(String path) {
        return includes.stream()
                .map(Include::path)
                .anyMatch(included -> included.equals(path) || included.startsWith(path + "."));
    }
}
