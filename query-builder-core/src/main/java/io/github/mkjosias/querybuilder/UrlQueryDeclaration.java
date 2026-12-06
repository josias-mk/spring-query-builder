package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.computed.Computed;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.computed.DeclaredPath;
import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.filter.Filter;
import io.github.mkjosias.querybuilder.path.PathModel;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.request.FilterKey;
import io.github.mkjosias.querybuilder.request.Parameters;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import io.github.mkjosias.querybuilder.sort.RequestedCustomSort;
import io.github.mkjosias.querybuilder.sort.SortQuery;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Sort;

public final class UrlQueryDeclaration<T> {

    private final Class<T> type;
    private final Map<String, Filter<T>> filters;
    private final Map<String, String> sorts;
    private final Map<String, SortQuery> sortQueries;
    private final Map<String, Include<T>> includes;
    private final Map<String, String> selects;
    private final Map<String, Map<String, String>> relationSelects;
    private final Map<String, Computed> values;
    private final Map<String, Map<String, Computed>> computedRelations;
    private final List<String> defaultSort;
    private final Conversion conversion;
    private final boolean ignoreUnknownFilters;
    private final boolean ignoreUnknownSorts;
    private final boolean ignoreUnknownIncludes;
    private final PathModel paths;

    UrlQueryDeclaration(
            UrlQuery.Builder<T, ?> builder,
            Map<String, Map<String, String>> relationSelects,
            Map<String, Map<String, Computed>> computedRelations) {
        this.type = builder.type;
        this.filters = new LinkedHashMap<>(builder.filters);
        this.sorts = new LinkedHashMap<>(builder.sorts);
        this.sortQueries = new LinkedHashMap<>(builder.sortQueries);
        this.includes = new LinkedHashMap<>(builder.includes);
        this.selects = new LinkedHashMap<>(builder.selects);
        this.relationSelects = relationSelects;
        this.values = new LinkedHashMap<>(builder.values);
        this.computedRelations = computedRelations;
        this.defaultSort = List.copyOf(builder.defaultSort);
        this.conversion = builder.conversion;
        this.ignoreUnknownFilters = builder.ignoreUnknownFilters;
        this.ignoreUnknownSorts = builder.ignoreUnknownSorts;
        this.ignoreUnknownIncludes = builder.ignoreUnknownIncludes;
        this.paths = builder.paths;
    }

    public Class<T> type() {
        return type;
    }

    public PathModel paths() {
        return paths;
    }

    public ParsedQuery<T> read(Map<String, ? extends Collection<String>> parameters) {
        return read(Parameters.of(parameters));
    }

    public List<DeclaredPath> declaredPaths() {
        List<DeclaredPath> paths = new ArrayList<>();
        filters.forEach((name, filter) ->
                filter.paths().forEach(path -> paths.add(new DeclaredPath(type, path, "filter " + name))));
        sorts.forEach((name, path) -> paths.add(new DeclaredPath(type, path, "sort " + name)));
        includes.forEach((name, include) -> paths.add(new DeclaredPath(type, include.path(), "include " + name)));
        selects.forEach((name, path) -> paths.add(new DeclaredPath(type, path, "field " + name)));
        relationSelects.forEach((relation, columns) -> {
            Class<?> related = relatedType(relation);
            columns.forEach((name, path) ->
                    paths.add(new DeclaredPath(related, path, "field " + relation + "." + name)));
        });
        values.forEach((name, value) ->
                value.query().paths().forEach(path -> paths.add(new DeclaredPath(type, path, "include " + name))));
        computedRelations.forEach((relation, declared) -> {
            Class<?> related = relatedType(relation);
            declared.forEach((name, value) -> value.query()
                    .paths()
                    .forEach(path -> paths.add(new DeclaredPath(related, path, "include " + relation + "." + name))));
        });
        return List.copyOf(paths);
    }

    public Description describe() {
        Map<String, List<String>> relationFields = new LinkedHashMap<>();
        relationSelects.forEach((relation, columns) -> relationFields.put(relation, List.copyOf(columns.keySet())));
        return new Description(
                filters.values().stream().map(Filter::describe).toList(),
                List.copyOf(declaredSorts()),
                defaultSort,
                List.copyOf(includeNames()),
                List.copyOf(selects.keySet()),
                relationFields);
    }

    private Class<?> relatedType(String relation) {
        return paths.resolve(includes.get(relation).path()).valueType();
    }

    public ParsedQuery<T> read(Parameters parameters) {
        parameters.misspelt().forEach(this::refuseUnlessIgnored);
        Condition<T> condition = null;
        for (Map.Entry<FilterKey, List<String>> item : parameters.filters().entrySet()) {
            Filter<T> filter = filters.get(item.getKey().name());
            if (filter == null) {
                if (ignoreUnknownFilters) {
                    continue;
                }
                throw new UnknownParameterException("filter[" + item.getKey().name() + "]", filters.keySet());
            }
            List<String> values = item.getValue().stream().map(String::strip).toList();
            if (values.stream().anyMatch(value -> value.indexOf('\0') >= 0)) {
                throw new InvalidFilterValueException(item.getKey().name(), "a value cannot contain the NUL character");
            }
            Condition<T> read = filter.read(item.getKey().quantifier(), item.getKey().operator(), values, conversion);
            condition = condition == null ? read : condition.and(read);
        }

        List<Include<T>> included = new ArrayList<>();
        Map<String, Computed> computed = new LinkedHashMap<>();
        Map<String, Map<String, Computed>> computedByRelation = new LinkedHashMap<>();
        for (String name : parameters.includes()) {
            Include<T> include = includes.get(name);
            if (include != null) {
                if (!included.contains(include)) {
                    included.add(include);
                }
            } else if (values.containsKey(name)) {
                computed.putIfAbsent(name, values.get(name));
            } else if (!isComputationOfARelation(name, computedByRelation)) {
                if (ignoreUnknownIncludes) {
                    continue;
                }
                throw new UnknownParameterException("include=" + name, includeNames());
            }
        }
        List<ComputedRelation> computedRelationsRead = computedRelationsOf(computedByRelation, included);
        List<RequestedCustomSort> customSorts = new ArrayList<>();
        Sort sort = sortOf(parameters.sorts(), customSorts);
        if (sort.isUnsorted() && customSorts.isEmpty()) {
            sort = sortOf(defaultSort, customSorts);
        }
        List<Computed> valuesRead = List.copyOf(computed.values());
        if (selects.isEmpty() && relationSelects.isEmpty()) {
            return new ParsedQuery<>(
                    Optional.ofNullable(condition),
                    sort,
                    included,
                    customSorts,
                    Map.copyOf(sortQueries),
                    List.of(),
                    List.of(),
                    valuesRead,
                    computedRelationsRead,
                    paths);
        }
        List<SelectedRelation> relations = relationsOf(parameters, included);
        return new ParsedQuery<>(
                Optional.ofNullable(condition),
                sort,
                included,
                customSorts,
                Map.copyOf(sortQueries),
                fieldsOf(parameters),
                relations,
                valuesRead,
                computedRelationsRead,
                paths);
    }

    private void refuseUnlessIgnored(String parameter) {
        String kind = parameter.substring(0, parameter.indexOf('['));
        boolean ignored = switch (kind) {
            case "filter" -> ignoreUnknownFilters;
            case "sort" -> ignoreUnknownSorts;
            case "include" -> ignoreUnknownIncludes;
            default -> false;
        };
        if (!ignored) {
            Collection<String> allowed = switch (kind) {
                case "filter" -> filters.keySet();
                case "sort" -> declaredSorts();
                case "include" -> includeNames();
                default -> selects.keySet();
            };
            throw new UnknownParameterException(parameter, allowed);
        }
    }

    private boolean isComputationOfARelation(String name, Map<String, Map<String, Computed>> computedByRelation) {
        for (Map.Entry<String, Map<String, Computed>> declared : computedRelations.entrySet()) {
            String prefix = declared.getKey() + ".";
            if (name.startsWith(prefix)) {
                Computed value = declared.getValue().get(name.substring(prefix.length()));
                if (value != null) {
                    computedByRelation
                            .computeIfAbsent(declared.getKey(), relation -> new LinkedHashMap<>())
                            .putIfAbsent(value.name(), value);
                    return true;
                }
            }
        }
        return false;
    }

    private List<ComputedRelation> computedRelationsOf(
            Map<String, Map<String, Computed>> computedByRelation, List<Include<T>> included) {
        List<ComputedRelation> relations = new ArrayList<>();
        computedByRelation.forEach((relation, requested) -> {
            Include<T> include = included.stream()
                    .filter(candidate -> candidate.name().equals(relation))
                    .findFirst()
                    .orElse(null);
            if (include != null) {
                relations.add(new ComputedRelation(relation, include.path(), List.copyOf(requested.values())));
            }
        });
        return List.copyOf(relations);
    }

    private Set<String> includeNames() {
        Set<String> names = new LinkedHashSet<>(includes.keySet());
        names.addAll(values.keySet());
        computedRelations.forEach((relation, declared) -> declared.keySet().forEach(name -> names.add(relation + "." + name)));
        return names;
    }

    private List<Selected> fieldsOf(Parameters parameters) {
        if (parameters.fields().isEmpty()) {
            return selected(selects.keySet(), selects, "fields=");
        }
        return selected(parameters.fields(), selects, "fields=");
    }

    private List<SelectedRelation> relationsOf(Parameters parameters, List<Include<T>> included) {
        List<SelectedRelation> relations = new ArrayList<>();
        for (Map.Entry<String, List<String>> requested : parameters.relationFields().entrySet()) {
            String relation = requested.getKey();
            Map<String, String> columns = relationSelects.get(relation);
            if (columns == null) {
                throw new UnknownParameterException("fields[" + relation + "]", relationSelects.keySet());
            }
            List<Selected> fields = selected(requested.getValue(), columns, "fields[" + relation + "]=");
            Include<T> include = included.stream().filter(candidate -> candidate.name().equals(relation)).findFirst().orElse(null);
            if (include != null && !fields.isEmpty()) {
                relations.add(new SelectedRelation(relation, include.path(), fields));
            }
        }
        return List.copyOf(relations);
    }

    private static List<Selected> selected(Collection<String> names, Map<String, String> declared, String parameter) {
        Map<String, Selected> selected = new LinkedHashMap<>();
        for (String name : names) {
            String path = declared.get(name);
            if (path == null) {
                throw new UnknownParameterException(parameter + name, declared.keySet());
            }
            selected.putIfAbsent(name, new Selected(name, path));
        }
        return List.copyOf(selected.values());
    }

    private Set<String> declaredSorts() {
        Set<String> names = new LinkedHashSet<>(sorts.keySet());
        names.addAll(sortQueries.keySet());
        return names;
    }

    private Sort sortOf(List<String> urlNames, List<RequestedCustomSort> customSorts) {
        List<Sort.Order> orders = new ArrayList<>();
        Set<String> asked = new HashSet<>();
        for (String urlName : urlNames) {
            boolean descending = urlName.startsWith("-");
            String name = descending ? urlName.substring(1) : urlName;
            Sort.Direction direction = descending ? Sort.Direction.DESC : Sort.Direction.ASC;
            if (!asked.add(name)) {
                continue;
            }
            if (sortQueries.containsKey(name)) {
                customSorts.add(new RequestedCustomSort(new Sort.Order(direction, name), orders.size()));
                continue;
            }
            String property = sorts.get(name);
            if (property == null) {
                if (ignoreUnknownSorts) {
                    continue;
                }
                throw new UnknownParameterException("sort=" + name, declaredSorts());
            }
            orders.add((descending ? Sort.Order.desc(property) : Sort.Order.asc(property)).nullsLast());
        }
        return orders.isEmpty() ? Sort.unsorted() : Sort.by(orders);
    }
}
