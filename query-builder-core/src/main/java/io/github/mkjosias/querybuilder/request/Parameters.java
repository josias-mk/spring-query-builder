package io.github.mkjosias.querybuilder.request;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Parameters {

    private static final Pattern FILTER = Pattern.compile("^filter\\[([^\\]]+)](?:\\[([^\\]]*)])?$");

    private final Map<FilterKey, List<String>> filters = new LinkedHashMap<>();
    private final List<String> sorts = new ArrayList<>();
    private final List<String> includes = new ArrayList<>();

    private Parameters() {}

    public static Parameters of(Map<String, ? extends Collection<String>> raw) {
        Parameters parameters = new Parameters();
        raw.forEach((key, values) -> {
            if (values == null || values.isEmpty()) {
                return;
            }
            Matcher filter = FILTER.matcher(key);
            if (filter.matches()) {
                List<String> given = values.stream().filter(value -> value != null && !value.isEmpty()).toList();
                if (!given.isEmpty()) {
                    String operator = filter.group(2) == null ? "" : filter.group(2);
                    parameters.filters
                            .computeIfAbsent(new FilterKey(filter.group(1), operator), name -> new ArrayList<>())
                            .addAll(given);
                }
            } else if (key.equals("sort")) {
                parameters.sorts.addAll(split(values.iterator().next()));
            } else if (key.equals("include")) {
                parameters.includes.addAll(split(values.iterator().next()));
            }
        });
        return parameters;
    }

    public Map<FilterKey, List<String>> filters() {
        return Collections.unmodifiableMap(filters);
    }

    public List<String> sorts() {
        return Collections.unmodifiableList(sorts);
    }

    public List<String> includes() {
        return Collections.unmodifiableList(includes);
    }

    private static List<String> split(String csv) {
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
