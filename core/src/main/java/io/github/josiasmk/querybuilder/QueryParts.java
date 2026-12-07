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
import java.util.Optional;
import org.springframework.data.domain.Sort;

public record QueryParts<T>(
        Optional<Condition<T>> condition,
        Sort sort,
        List<Include<T>> includes,
        List<RequestedCustomSort> customSorts,
        Map<String, SortQuery> sortQueries,
        List<Selected> fields,
        List<SelectedRelation> relationFields,
        List<Computed> computed,
        List<ComputedRelation> computedRelations,
        PathModel paths) {}
