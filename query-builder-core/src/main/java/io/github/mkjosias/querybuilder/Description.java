package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.filter.FilterDescription;
import java.util.List;
import java.util.Map;

public record Description(
        List<FilterDescription> filters,
        List<String> sorts,
        List<String> defaultSort,
        List<String> includes,
        List<String> fields,
        Map<String, List<String>> relationFields) {

    public Description {
        filters = List.copyOf(filters);
        sorts = List.copyOf(sorts);
        defaultSort = List.copyOf(defaultSort);
        includes = List.copyOf(includes);
        fields = List.copyOf(fields);
        relationFields = Map.copyOf(relationFields);
    }
}
