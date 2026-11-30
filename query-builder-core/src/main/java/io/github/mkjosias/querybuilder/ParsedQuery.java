package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.sort.CustomSort;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;

public record ParsedQuery<T>(
        Optional<Condition<T>> condition, Sort sort, List<Include<T>> includes, List<CustomSort> customSorts) {

    public ParsedQuery(Optional<Condition<T>> condition, Sort sort, List<Include<T>> includes) {
        this(condition, sort, includes, List.of());
    }
}
