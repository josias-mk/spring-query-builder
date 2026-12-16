package io.github.josiasmk.querybuilder;

import io.github.josiasmk.querybuilder.computed.Computed;
import io.github.josiasmk.querybuilder.computed.ComputedRelation;
import io.github.josiasmk.querybuilder.computed.DeclaredPath;
import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.conversion.Conversion;
import io.github.josiasmk.querybuilder.conversion.DefaultConversion;
import io.github.josiasmk.querybuilder.declaration.Binding;
import io.github.josiasmk.querybuilder.declaration.CustomComputed;
import io.github.josiasmk.querybuilder.declaration.CustomFilter;
import io.github.josiasmk.querybuilder.declaration.CustomSort;
import io.github.josiasmk.querybuilder.declaration.FilterBinding;
import io.github.josiasmk.querybuilder.declaration.Filterable;
import io.github.josiasmk.querybuilder.declaration.Includable;
import io.github.josiasmk.querybuilder.declaration.Selectable;
import io.github.josiasmk.querybuilder.declaration.Sortable;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.filter.FieldFilter;
import io.github.josiasmk.querybuilder.filter.Filter;
import io.github.josiasmk.querybuilder.filter.FilterOption;
import io.github.josiasmk.querybuilder.filter.FilterQuery;
import io.github.josiasmk.querybuilder.filter.FilterRules;
import io.github.josiasmk.querybuilder.filter.Names;
import io.github.josiasmk.querybuilder.filter.QueryFilter;
import io.github.josiasmk.querybuilder.include.Include;
import io.github.josiasmk.querybuilder.path.JavaPathModel;
import io.github.josiasmk.querybuilder.path.Kind;
import io.github.josiasmk.querybuilder.path.PathModel;
import io.github.josiasmk.querybuilder.path.ResolvedPath;
import io.github.josiasmk.querybuilder.path.TypedPathModel;
import io.github.josiasmk.querybuilder.request.FilterKey;
import io.github.josiasmk.querybuilder.request.Parameters;
import io.github.josiasmk.querybuilder.select.Selected;
import io.github.josiasmk.querybuilder.select.SelectedRelation;
import io.github.josiasmk.querybuilder.sort.RequestedCustomSort;
import io.github.josiasmk.querybuilder.sort.SortQuery;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Sort;

public final class QueryDeclaration<T, Q extends BaseQuery<T>> {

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

    QueryDeclaration(
            Builder<T, Q, ?> builder,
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

    public Q read(Map<String, ? extends Collection<String>> parameters) {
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

    @SuppressWarnings("unchecked")
    public Q read(Parameters parameters) {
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
            return (Q) paths.query(new QueryParts<>(
                    Optional.ofNullable(condition),
                    sort,
                    included,
                    customSorts,
                    Map.copyOf(sortQueries),
                    List.of(),
                    List.of(),
                    valuesRead,
                    computedRelationsRead,
                    paths));
        }
        List<SelectedRelation> relations = relationsOf(parameters, included);
        return (Q) paths.query(new QueryParts<>(
                Optional.ofNullable(condition),
                sort,
                included,
                customSorts,
                Map.copyOf(sortQueries),
                fieldsOf(parameters),
                relations,
                valuesRead,
                computedRelationsRead,
                paths));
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

    public static Binding bind(String name) {
        return new Binding(name, null);
    }

    public static Binding bind(String name, String path) {
        return new Binding(name, path);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <E> Filterable<E, Object> anyMatch(String name, FilterQuery<E>... members) {
        return CustomFilter.of(name, FilterRules.anyMatch(members));
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <E> Filterable<E, Object> allMatch(String name, FilterQuery<E>... members) {
        return CustomFilter.of(name, FilterRules.allMatch(members));
    }

    public static <E> Filterable<E, Object> custom(String name, FilterQuery<E> query) {
        return CustomFilter.of(name, query);
    }

    public static <T> Builder<T, BaseQuery<T>, Object> of(Class<T> type) {
        return new Builder<>(type);
    }

    public static <T, Q extends BaseQuery<T>, M extends TypedPathModel<T, Q>> Builder<T, Q, M> of(M model) {
        return new Builder<T, Q, M>(model.type()).paths(model);
    }

    public static final class Builder<T, Q extends BaseQuery<T>, M> {

        final Class<T> type;
        final Map<String, Filter<T>> filters = new LinkedHashMap<>();
        final Map<String, String> sorts = new LinkedHashMap<>();
        final Map<String, SortQuery> sortQueries = new LinkedHashMap<>();
        final Map<String, Include<T>> includes = new LinkedHashMap<>();
        final Map<String, String> selects = new LinkedHashMap<>();
        private final Map<String, List<Binding>> relationSelectsDeclared = new LinkedHashMap<>();
        final Map<String, Computed> values = new LinkedHashMap<>();
        private final Map<String, List<CustomComputed<?, ?>>> relationComputedDeclared = new LinkedHashMap<>();
        final List<String> defaultSort = new ArrayList<>();
        Conversion conversion = new DefaultConversion();
        boolean ignoreUnknownFilters;
        boolean ignoreUnknownSorts;
        boolean ignoreUnknownIncludes;
        PathModel paths;

        private Builder(Class<T> type) {
            this.type = Objects.requireNonNull(type, "type");
            this.paths = new JavaPathModel(type);
        }

        @SafeVarargs
        public final Builder<T, Q, M> filterables(Filterable<? super T, ? super M>... items) {
            for (Filterable<? super T, ?> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T, Q, M> sortables(Sortable<? super T, ? super M>... items) {
            for (Sortable<? super T, ?> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T, Q, M> includables(Includable<? super T, ? super M>... items) {
            for (Includable<? super T, ?> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T, Q, M> includables(String relation, Includable<?, ? super M>... items) {
            Objects.requireNonNull(relation, "relation");
            List<CustomComputed<?, ?>> declared = relationComputedDeclared.computeIfAbsent(relation, name -> new ArrayList<>());
            for (Includable<?, ?> item : items) {
                if (item instanceof CustomComputed<?, ?> value) {
                    ownName(value.name());
                    declared.add(value);
                } else {
                    throw new IllegalArgumentException("only computations can be declared under a relation: " + relation);
                }
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T, Q, M> selectables(Selectable<? super T>... items) {
            for (Selectable<? super T> item : items) {
                add(item);
            }
            return this;
        }

        public final Builder<T, Q, M> selectables(String relation, Selectable<?>... items) {
            Objects.requireNonNull(relation, "relation");
            List<Binding> declared = relationSelectsDeclared.computeIfAbsent(relation, name -> new ArrayList<>());
            for (Selectable<?> item : items) {
                if (item instanceof Binding property) {
                    declared.add(named(property));
                } else {
                    throw new IllegalArgumentException("unknown selectable: " + item);
                }
            }
            return this;
        }

        public Builder<T, Q, M> defaultSort(String... urlNames) {
            defaultSort.addAll(List.of(urlNames));
            return this;
        }

        public Builder<T, Q, M> conversion(Conversion conversion) {
            this.conversion = Objects.requireNonNull(conversion, "conversion");
            return this;
        }

        public Builder<T, Q, M> ignoreUnknownFilters() {
            this.ignoreUnknownFilters = true;
            return this;
        }

        public Builder<T, Q, M> ignoreUnknownSorts() {
            this.ignoreUnknownSorts = true;
            return this;
        }

        public Builder<T, Q, M> paths(PathModel paths) {
            this.paths = Objects.requireNonNull(paths, "paths");
            return this;
        }

        public Builder<T, Q, M> ignoreUnknownIncludes() {
            this.ignoreUnknownIncludes = true;
            return this;
        }

        public QueryDeclaration<T, Q> build() {
            for (String urlName : defaultSort) {
                String name = urlName.startsWith("-") ? urlName.substring(1) : urlName;
                if (!sorts.containsKey(name) && !sortQueries.containsKey(name)) {
                    throw new IllegalStateException("default sort is not declared: " + name);
                }
            }
            for (Computed value : values.values()) {
                value.query().bind(paths);
            }
            for (Filter<T> filter : filters.values()) {
                for (Class<?> valueType : filter.valueTypes()) {
                    if (!conversion.supports(valueType)) {
                        throw new IllegalStateException("filter " + filter.name() + ": no conversion for type " + valueType.getName()
                                + ": give the declaration a Conversion that supports it");
                    }
                }
            }
            return new QueryDeclaration<>(this, relationSelects(), computedRelations());
        }

        private Map<String, Map<String, Computed>> computedRelations() {
            Map<String, Map<String, Computed>> resolved = new LinkedHashMap<>();
            relationComputedDeclared.forEach((relation, items) -> {
                Include<T> include = includes.get(relation);
                if (include == null) {
                    throw new IllegalStateException("computations of an undeclared relation: " + relation);
                }
                PathModel related = paths.at(paths.resolve(include.path()));
                Map<String, Computed> declared = new LinkedHashMap<>();
                for (CustomComputed<?, ?> item : items) {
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
                if (include.list()) {
                    throw new IllegalStateException("fields of a relation to a list: " + relation);
                }
                PathModel related = paths.at(paths.resolve(include.path()));
                Map<String, String> columns = new LinkedHashMap<>();
                for (Binding property : properties) {
                    declare(columns, property.name(), column(related, property));
                }
                resolved.put(relation, columns);
            });
            return resolved;
        }

        @SuppressWarnings("unchecked")
        private void add(Filterable<? super T, ?> item) {
            if (item instanceof Binding property) {
                named(property);
                addFilter(FieldFilter.of(property.name(), paths.resolve(property.resolved())));
            } else if (item instanceof FilterBinding filter) {
                String name = named(filter.property()).name();
                String path = filter.property().resolved();
                if (filter.compare() != null) {
                    FilterQuery<T> query = FilterRules.<T>compare(filter.compare(), path);
                    query.bind(paths);
                    addFilter(new QueryFilter<>(name, query));
                } else {
                    addFilter(FieldFilter.of(
                            name, paths.resolve(path), filter.options().toArray(FilterOption[]::new)));
                }
            } else if (item instanceof CustomFilter<?, ?> custom) {
                FilterQuery<T> query = (FilterQuery<T>) custom.query();
                query.bind(paths);
                addFilter(new QueryFilter<>(ownName(custom.name()), query));
            } else {
                throw new IllegalArgumentException("unknown filterable: " + item);
            }
        }

        private void add(Sortable<? super T, ?> item) {
            if (item instanceof Binding property) {
                addSort(named(property).name(), paths.resolve(property.resolved()));
            } else if (item instanceof CustomSort<?, ?> custom) {
                ownName(custom.name());
                if (sorts.containsKey(custom.name()) || sortQueries.containsKey(custom.name())) {
                    throw new IllegalStateException("sort declared twice: " + custom.name());
                }
                sortQueries.put(custom.name(), custom.query());
            } else {
                throw new IllegalArgumentException("unknown sortable: " + item);
            }
        }

        private void add(Includable<? super T, ?> item) {
            if (item instanceof Binding property) {
                addInclude(named(property).name(), paths.resolve(property.resolved()));
            } else if (item instanceof CustomComputed<?, ?> value) {
                ensureFreeName(ownName(value.name()));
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
                addSelect(named(property).name(), column(paths, property));
            } else {
                throw new IllegalArgumentException("unknown selectable: " + item);
            }
        }

        private static Binding named(Binding property) {
            if (property.name().contains(".") && !Names.property(property.name()).equals(property.resolved())) {
                throw new IllegalArgumentException("a name with a dot must be the path itself: " + property.name());
            }
            return property;
        }

        private static String ownName(String name) {
            if (name.contains(".")) {
                throw new IllegalArgumentException("a dot in a name is a path through a relation, a name of your own cannot have one: " + name);
            }
            return name;
        }

        private Builder<T, Q, M> addSelect(String name, String path) {
            declare(selects, name, path);
            return this;
        }

        private String column(PathModel owner, Binding property) {
            ResolvedPath path = owner.resolve(property.resolved());
            if (path.relationBeforeLeaf()) {
                throw new IllegalArgumentException(
                        "a selectable field must be a column, not a path through a relation or an object: " + property.name());
            }
            if (path.crossesAList()) {
                throw new IllegalArgumentException("a selectable field cannot be a relation or a collection: " + property.name());
            }
            return path.dotPath();
        }

        private static void declare(Map<String, String> columns, String name, String path) {
            if (columns.containsKey(name)) {
                throw new IllegalStateException("field declared twice: " + name);
            }
            columns.put(name, path);
        }

        private Builder<T, Q, M> addFilter(Filter<T> filter) {
            if (filters.containsKey(filter.name())) {
                throw new IllegalStateException("filter declared twice: " + filter.name());
            }
            filters.put(filter.name(), filter);
            return this;
        }

        private Builder<T, Q, M> addSort(String name, ResolvedPath path) {
            if (path.crossesAList()) {
                throw new IllegalArgumentException("a sort cannot go through a list: " + name);
            }
            if (sorts.containsKey(name) || sortQueries.containsKey(name)) {
                throw new IllegalStateException("sort declared twice: " + name);
            }
            sorts.put(name, path.dotPath());
            return this;
        }

        private Builder<T, Q, M> addInclude(String name, ResolvedPath path) {
            if (path.leaf().kind() == Kind.VALUE) {
                throw new IllegalArgumentException("an include must be a relation: " + name);
            }
            if (values.containsKey(name)) {
                throw new IllegalStateException("include declared twice: " + name);
            }
            includes.put(name, new Include<>(name, path.dotPath(), path.crossesAList()));
            return this;
        }
    }
}
