package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.computed.Computed;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.computed.DeclaredPath;
import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.conversion.DefaultConversion;
import io.github.mkjosias.querybuilder.declaration.Binding;
import io.github.mkjosias.querybuilder.declaration.CustomComputed;
import io.github.mkjosias.querybuilder.declaration.CustomFilter;
import io.github.mkjosias.querybuilder.declaration.CustomInclude;
import io.github.mkjosias.querybuilder.declaration.CustomSort;
import io.github.mkjosias.querybuilder.declaration.FilterBinding;
import io.github.mkjosias.querybuilder.declaration.Filterable;
import io.github.mkjosias.querybuilder.declaration.Includable;
import io.github.mkjosias.querybuilder.declaration.Selectable;
import io.github.mkjosias.querybuilder.declaration.Sortable;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.filter.FieldFilter;
import io.github.mkjosias.querybuilder.filter.Filter;
import io.github.mkjosias.querybuilder.filter.FilterOption;
import io.github.mkjosias.querybuilder.filter.FilterQuery;
import io.github.mkjosias.querybuilder.filter.FilterRules;
import io.github.mkjosias.querybuilder.filter.PropertyPaths;
import io.github.mkjosias.querybuilder.filter.QueryFilter;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.request.FilterKey;
import io.github.mkjosias.querybuilder.request.Parameters;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import io.github.mkjosias.querybuilder.sort.SortQuery;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.core.PropertyPath;
import org.springframework.data.domain.Sort;

public final class UrlQuery<T> {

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

    private UrlQuery(
            Builder<T> builder,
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
    }

    public static Binding bind(String name) {
        return new Binding(name, null);
    }

    public static Binding bind(String name, String path) {
        return new Binding(name, path);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <E> Filterable<E> anyMatch(String name, FilterQuery<E>... members) {
        return CustomFilter.of(name, FilterRules.anyMatch(members));
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <E> Filterable<E> allMatch(String name, FilterQuery<E>... members) {
        return CustomFilter.of(name, FilterRules.allMatch(members));
    }

    public static <E> Filterable<E> custom(String name, FilterQuery<E> query) {
        return CustomFilter.of(name, query);
    }

    public static <T> Builder<T> of(Class<T> type) {
        return new Builder<>(type);
    }

    public Class<T> type() {
        return type;
    }

    public List<DeclaredPath> declaredPaths() {
        List<DeclaredPath> paths = new ArrayList<>();
        filters.forEach((name, filter) ->
                filter.paths().forEach(path -> paths.add(new DeclaredPath(type, path, "filter " + name))));
        sorts.forEach((name, path) -> paths.add(new DeclaredPath(type, path, "sort " + name)));
        includes.forEach((name, include) -> {
            if (include.custom() == null) {
                paths.add(new DeclaredPath(type, include.path(), "include " + name));
            }
        });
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

    private Class<?> relatedType(String relation) {
        return PropertyPaths.resolve(type, includes.get(relation).path()).getLeafType();
    }

    public ParsedQuery<T> read(Parameters parameters) {
        Condition<T> condition = null;
        for (Map.Entry<FilterKey, List<String>> item : parameters.filters().entrySet()) {
            Filter<T> filter = filters.get(item.getKey().name());
            if (filter == null) {
                if (ignoreUnknownFilters) {
                    continue;
                }
                throw new UnknownParameterException("filter[" + item.getKey().name() + "]", filters.keySet());
            }
            Condition<T> read = filter.read(item.getKey().operator(), item.getValue(), conversion);
            condition = condition == null ? read : condition.and(read);
        }

        List<Include<T>> included = new ArrayList<>();
        Map<String, Computed> computed = new LinkedHashMap<>();
        Map<String, Map<String, Computed>> computedByRelation = new LinkedHashMap<>();
        for (String name : parameters.includes()) {
            Include<T> include = includes.get(name);
            if (include != null) {
                included.add(include);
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
        List<Sort.Order> customSorts = new ArrayList<>();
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
                    computedRelationsRead);
        }
        List<SelectedRelation> relations = relationsOf(parameters, included);
        return new ParsedQuery<>(
                Optional.ofNullable(condition),
                sort,
                included,
                customSorts,
                Map.copyOf(sortQueries),
                fieldsOf(parameters, relations),
                relations,
                valuesRead,
                computedRelationsRead);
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

    private List<Selected> fieldsOf(Parameters parameters, List<SelectedRelation> relations) {
        if (parameters.fields().isEmpty() && !relations.isEmpty()) {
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

    private Sort sortOf(List<String> urlNames, List<Sort.Order> customSorts) {
        List<Sort.Order> orders = new ArrayList<>();
        for (String urlName : urlNames) {
            boolean descending = urlName.startsWith("-");
            String name = descending ? urlName.substring(1) : urlName;
            Sort.Direction direction = descending ? Sort.Direction.DESC : Sort.Direction.ASC;
            if (sortQueries.containsKey(name)) {
                customSorts.add(new Sort.Order(direction, name));
                continue;
            }
            String property = sorts.get(name);
            if (property == null) {
                if (ignoreUnknownSorts) {
                    continue;
                }
                throw new UnknownParameterException("sort=" + name, declaredSorts());
            }
            orders.add(descending ? Sort.Order.desc(property) : Sort.Order.asc(property));
        }
        return orders.isEmpty() ? Sort.unsorted() : Sort.by(orders);
    }

    public static final class Builder<T> {

        private final Class<T> type;
        private final Map<String, Filter<T>> filters = new LinkedHashMap<>();
        private final Map<String, String> sorts = new LinkedHashMap<>();
        private final Map<String, SortQuery> sortQueries = new LinkedHashMap<>();
        private final Map<String, Include<T>> includes = new LinkedHashMap<>();
        private final Map<String, String> selects = new LinkedHashMap<>();
        private final Map<String, List<Binding>> relationSelectsDeclared = new LinkedHashMap<>();
        private final Map<String, Computed> values = new LinkedHashMap<>();
        private final Map<String, List<CustomComputed<?>>> relationComputedDeclared = new LinkedHashMap<>();
        private final List<String> defaultSort = new ArrayList<>();
        private Conversion conversion = new DefaultConversion();
        private boolean ignoreUnknownFilters;
        private boolean ignoreUnknownSorts;
        private boolean ignoreUnknownIncludes;

        private Builder(Class<T> type) {
            this.type = Objects.requireNonNull(type, "type");
        }

        @SafeVarargs
        public final Builder<T> filterable(Filterable<? super T>... items) {
            for (Filterable<? super T> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T> sortable(Sortable<? super T>... items) {
            for (Sortable<? super T> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T> includable(Includable<? super T>... items) {
            for (Includable<? super T> item : items) {
                add(item);
            }
            return this;
        }

        public final Builder<T> includable(String relation, Includable<?>... items) {
            Objects.requireNonNull(relation, "relation");
            List<CustomComputed<?>> declared = relationComputedDeclared.computeIfAbsent(relation, name -> new ArrayList<>());
            for (Includable<?> item : items) {
                if (item instanceof CustomComputed<?> value) {
                    declared.add(value);
                } else {
                    throw new IllegalArgumentException("only computations can be declared under a relation: " + relation);
                }
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T> selectable(Selectable<? super T>... items) {
            for (Selectable<? super T> item : items) {
                add(item);
            }
            return this;
        }

        public final Builder<T> selectable(String relation, Selectable<?>... items) {
            Objects.requireNonNull(relation, "relation");
            List<Binding> declared = relationSelectsDeclared.computeIfAbsent(relation, name -> new ArrayList<>());
            for (Selectable<?> item : items) {
                if (item instanceof Binding property) {
                    declared.add(property);
                } else {
                    throw new IllegalArgumentException("unknown selectable: " + item);
                }
            }
            return this;
        }

        public Builder<T> defaultSort(String... urlNames) {
            defaultSort.addAll(List.of(urlNames));
            return this;
        }

        public Builder<T> conversion(Conversion conversion) {
            this.conversion = Objects.requireNonNull(conversion, "conversion");
            return this;
        }

        public Builder<T> ignoreUnknownFilters() {
            this.ignoreUnknownFilters = true;
            return this;
        }

        public Builder<T> ignoreUnknownSorts() {
            this.ignoreUnknownSorts = true;
            return this;
        }

        public Builder<T> ignoreUnknownIncludes() {
            this.ignoreUnknownIncludes = true;
            return this;
        }

        public UrlQuery<T> build() {
            for (String urlName : defaultSort) {
                String name = urlName.startsWith("-") ? urlName.substring(1) : urlName;
                if (!sorts.containsKey(name) && !sortQueries.containsKey(name)) {
                    throw new IllegalStateException("default sort is not declared: " + name);
                }
            }
            for (Computed value : values.values()) {
                value.query().bind(type);
            }
            return new UrlQuery<>(this, relationSelects(), computedRelations());
        }

        private Map<String, Map<String, Computed>> computedRelations() {
            Map<String, Map<String, Computed>> resolved = new LinkedHashMap<>();
            relationComputedDeclared.forEach((relation, items) -> {
                Include<T> include = includes.get(relation);
                if (include == null) {
                    throw new IllegalStateException("computations of an undeclared relation: " + relation);
                }
                if (include.custom() != null) {
                    throw new IllegalStateException("computations of a relation of your own: " + relation);
                }
                Class<?> related = PropertyPaths.resolve(type, include.path()).getLeafType();
                Map<String, Computed> declared = new LinkedHashMap<>();
                for (CustomComputed<?> item : items) {
                    if (declared.containsKey(item.name())) {
                        throw new IllegalStateException("computation declared twice: " + relation + "." + item.name());
                    }
                    item.query().bind(related);
                    declared.put(item.name(), new Computed(item.name(), item.query()));
                }
                resolved.put(relation, declared);
            });
            return resolved;
        }

        private Map<String, Map<String, String>> relationSelects() {
            Map<String, Map<String, String>> resolved = new LinkedHashMap<>();
            relationSelectsDeclared.forEach((relation, properties) -> {
                Include<T> include = includes.get(relation);
                if (include == null) {
                    throw new IllegalStateException("fields of an undeclared relation: " + relation);
                }
                if (include.list() || include.custom() != null) {
                    throw new IllegalStateException("fields of a relation to a list or of your own: " + relation);
                }
                Class<?> related = PropertyPaths.resolve(type, include.path()).getLeafType();
                Map<String, String> columns = new LinkedHashMap<>();
                for (Binding property : properties) {
                    declare(columns, property.name(), column(related, property));
                }
                resolved.put(relation, columns);
            });
            return resolved;
        }

        @SuppressWarnings("unchecked")
        private void add(Filterable<? super T> item) {
            if (item instanceof Binding property) {
                addFilter(FieldFilter.of(property.name(), PropertyPaths.resolve(type, property.resolved())));
            } else if (item instanceof FilterBinding filter) {
                String name = filter.property().name();
                String path = filter.property().resolved();
                if (filter.compare() != null) {
                    FilterQuery<T> query = FilterRules.<T>compare(filter.compare(), path);
                    query.bind(type);
                    addFilter(new QueryFilter<>(name, query));
                } else {
                    addFilter(FieldFilter.of(
                            name, PropertyPaths.resolve(type, path), filter.options().toArray(FilterOption[]::new)));
                }
            } else if (item instanceof CustomFilter<?> custom) {
                FilterQuery<T> query = (FilterQuery<T>) custom.query();
                query.bind(type);
                addFilter(new QueryFilter<>(custom.name(), query));
            } else {
                throw new IllegalArgumentException("unknown filterable: " + item);
            }
        }

        private void add(Sortable<? super T> item) {
            if (item instanceof Binding property) {
                addSort(property.name(), PropertyPaths.resolve(type, property.resolved()));
            } else if (item instanceof CustomSort<?> custom) {
                if (sorts.containsKey(custom.name()) || sortQueries.containsKey(custom.name())) {
                    throw new IllegalStateException("sort declared twice: " + custom.name());
                }
                sortQueries.put(custom.name(), custom.query());
            } else {
                throw new IllegalArgumentException("unknown sortable: " + item);
            }
        }

        private void add(Includable<? super T> item) {
            if (item instanceof Binding property) {
                addInclude(property.name(), PropertyPaths.resolve(type, property.resolved()));
            } else if (item instanceof CustomInclude<?> custom) {
                ensureFreeName(custom.name());
                includes.put(custom.name(), new Include<>(custom.name(), "", true, custom.query()));
            } else if (item instanceof CustomComputed<?> value) {
                ensureFreeName(value.name());
                values.put(value.name(), new Computed(value.name(), value.query()));
            } else {
                throw new IllegalArgumentException("unknown includable: " + item);
            }
        }

        private void ensureFreeName(String name) {
            if (includes.containsKey(name) || values.containsKey(name)) {
                throw new IllegalStateException("include declared twice: " + name);
            }
        }

        private void add(Selectable<? super T> item) {
            if (item instanceof Binding property) {
                addSelect(property.name(), column(type, property));
            } else {
                throw new IllegalArgumentException("unknown selectable: " + item);
            }
        }

        private Builder<T> addSelect(String name, String path) {
            declare(selects, name, path);
            return this;
        }

        private static String column(Class<?> owner, Binding property) {
            PropertyPath path = PropertyPaths.resolve(owner, property.resolved());
            if (path.hasNext()) {
                throw new IllegalArgumentException(
                        "a selectable field must be an attribute of the entity itself: " + property.name());
            }
            if (!PropertyPaths.isBasic(path)) {
                throw new IllegalArgumentException("a selectable field must be a basic attribute: " + property.name());
            }
            return path.toDotPath();
        }

        private static void declare(Map<String, String> columns, String name, String path) {
            if (columns.containsKey(name)) {
                throw new IllegalStateException("field declared twice: " + name);
            }
            columns.put(name, path);
        }

        private Builder<T> addFilter(Filter<T> filter) {
            if (filters.containsKey(filter.name())) {
                throw new IllegalStateException("filter declared twice: " + filter.name());
            }
            filters.put(filter.name(), filter);
            return this;
        }

        private Builder<T> addSort(String name, PropertyPath path) {
            if (PropertyPaths.crossesAList(path)) {
                throw new IllegalArgumentException("a sort cannot go through a list: " + name);
            }
            if (sorts.containsKey(name) || sortQueries.containsKey(name)) {
                throw new IllegalStateException("sort declared twice: " + name);
            }
            sorts.put(name, path.toDotPath());
            return this;
        }

        private Builder<T> addInclude(String name, PropertyPath path) {
            if (PropertyPaths.isBasic(path.stream().reduce((first, second) -> second).orElse(path))) {
                throw new IllegalArgumentException("an include must be a relation: " + name);
            }
            if (values.containsKey(name)) {
                throw new IllegalStateException("include declared twice: " + name);
            }
            includes.put(name, new Include<>(name, path.toDotPath(), PropertyPaths.crossesAList(path)));
            return this;
        }
    }
}
