package io.github.josiasmk.querybuilder.request;

import io.github.josiasmk.querybuilder.condition.Quantifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Parameters {

    private static final Pattern FILTER = Pattern.compile("^filter\\[([^\\]]+)](?:\\[([^\\]]*)])?(?:\\[([^\\]]*)])?$");
    private static final Pattern RELATION_FIELDS = Pattern.compile("^fields\\[([^\\]]+)]$");
    private static final Pattern BRACKETED = Pattern.compile("(filter|sort|include|fields)\\[");

    private final Map<FilterKey, List<String>> filters = new LinkedHashMap<>();
    private final List<String> sorts = new ArrayList<>();
    private final List<String> includes = new ArrayList<>();
    private final List<String> fields = new ArrayList<>();
    private final Map<String, List<String>> relationFields = new LinkedHashMap<>();
    private final List<String> misspelt = new ArrayList<>();

    private Parameters() {}

    public static Parameters of(Map<String, ? extends Collection<String>> raw) {
        Parameters parameters = new Parameters();
        raw.forEach((key, values) -> {
            if (values == null || values.isEmpty()) {
                return;
            }
            Matcher filter = FILTER.matcher(key);
            Matcher relation = RELATION_FIELDS.matcher(key);
            if (filter.matches() && filter.group(3) != null && Quantifier.of(filter.group(2)) == null) {
                parameters.misspelt.add(key);
            } else if (filter.matches()) {
                List<String> given = values.stream().filter(value -> value != null && !value.isEmpty()).toList();
                if (!given.isEmpty()) {
                    String second = filter.group(2) == null ? "" : filter.group(2);
                    String third = filter.group(3);
                    boolean quantified = third != null || Quantifier.of(second) != null;
                    String quantifier = quantified ? second : "";
                    String operator = third != null ? third : quantified ? "" : second;
                    parameters.filters
                            .computeIfAbsent(new FilterKey(filter.group(1), quantifier, operator), name -> new ArrayList<>())
                            .addAll(given);
                }
            } else if (key.equals("sort")) {
                parameters.sorts.addAll(split(values));
            } else if (key.equals("include")) {
                parameters.includes.addAll(split(values));
            } else if (key.equals("fields")) {
                parameters.fields.addAll(split(values));
            } else if (relation.matches()) {
                parameters.relationFields
                        .computeIfAbsent(relation.group(1), name -> new ArrayList<>())
                        .addAll(split(values));
            } else if (BRACKETED.matcher(key).lookingAt()) {
                parameters.misspelt.add(key);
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

    public List<String> fields() {
        return Collections.unmodifiableList(fields);
    }

    public Map<String, List<String>> relationFields() {
        return Collections.unmodifiableMap(relationFields);
    }

    public List<String> misspelt() {
        return Collections.unmodifiableList(misspelt);
    }

    private static List<String> split(Collection<String> values) {
        return values.stream()
                .filter(Objects::nonNull)
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .toList();
    }
}
