package io.github.mkjosias.querybuilder.filter;

import java.util.List;

public record FilterDescription(String name, List<String> comparisons, boolean quantified) {

    public FilterDescription {
        comparisons = List.copyOf(comparisons);
    }
}
