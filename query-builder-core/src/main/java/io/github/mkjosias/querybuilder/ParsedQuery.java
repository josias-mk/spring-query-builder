package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import io.github.mkjosias.querybuilder.sort.CustomSort;
import io.github.mkjosias.querybuilder.value.Computed;
import io.github.mkjosias.querybuilder.value.ComputedRelation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;

public record ParsedQuery<T>(
        Optional<Condition<T>> condition,
        Sort sort,
        List<Include<T>> includes,
        List<CustomSort> customSorts,
        List<Selected> fields,
        List<SelectedRelation> relationFields,
        List<Computed> values,
        List<ComputedRelation> relationValues) {

    public ParsedQuery(Optional<Condition<T>> condition, Sort sort, List<Include<T>> includes) {
        this(condition, sort, includes, List.of(), List.of(), List.of(), List.of(), List.of());
    }
}
