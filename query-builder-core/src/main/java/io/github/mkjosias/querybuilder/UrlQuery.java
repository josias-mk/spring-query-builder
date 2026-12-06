package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.computed.Computed;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.conversion.DefaultConversion;
import io.github.mkjosias.querybuilder.declaration.Binding;
import io.github.mkjosias.querybuilder.declaration.CustomComputed;
import io.github.mkjosias.querybuilder.declaration.CustomFilter;
import io.github.mkjosias.querybuilder.declaration.CustomSort;
import io.github.mkjosias.querybuilder.declaration.FilterBinding;
import io.github.mkjosias.querybuilder.declaration.Filterable;
import io.github.mkjosias.querybuilder.declaration.Includable;
import io.github.mkjosias.querybuilder.declaration.Selectable;
import io.github.mkjosias.querybuilder.declaration.Sortable;
import io.github.mkjosias.querybuilder.filter.FieldFilter;
import io.github.mkjosias.querybuilder.filter.Filter;
import io.github.mkjosias.querybuilder.filter.FilterOption;
import io.github.mkjosias.querybuilder.filter.FilterQuery;
import io.github.mkjosias.querybuilder.filter.FilterRules;
import io.github.mkjosias.querybuilder.filter.Names;
import io.github.mkjosias.querybuilder.path.JavaPathModel;
import io.github.mkjosias.querybuilder.path.Kind;
import io.github.mkjosias.querybuilder.path.PathModel;
import io.github.mkjosias.querybuilder.path.ResolvedPath;
import io.github.mkjosias.querybuilder.path.TypedPathModel;
import io.github.mkjosias.querybuilder.filter.QueryFilter;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.sort.SortQuery;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class UrlQuery {

    private UrlQuery() {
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

    public static <T> Builder<T, Object> of(Class<T> type) {
        return new Builder<>(type);
    }

    public static <T, M extends TypedPathModel<T>> Builder<T, M> of(M model) {
        return new Builder<T, M>(model.type()).paths(model);
    }

    public static final class Builder<T, M> {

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
        public final Builder<T, M> filterables(Filterable<? super T, ? super M>... items) {
            for (Filterable<? super T, ?> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T, M> sortables(Sortable<? super T, ? super M>... items) {
            for (Sortable<? super T, ?> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T, M> includables(Includable<? super T, ? super M>... items) {
            for (Includable<? super T, ?> item : items) {
                add(item);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T, M> includables(String relation, Includable<?, ? super M>... items) {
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
        public final Builder<T, M> selectables(Selectable<? super T>... items) {
            for (Selectable<? super T> item : items) {
                add(item);
            }
            return this;
        }

        public final Builder<T, M> selectables(String relation, Selectable<?>... items) {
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

        public Builder<T, M> defaultSort(String... urlNames) {
            defaultSort.addAll(List.of(urlNames));
            return this;
        }

        public Builder<T, M> conversion(Conversion conversion) {
            this.conversion = Objects.requireNonNull(conversion, "conversion");
            return this;
        }

        public Builder<T, M> ignoreUnknownFilters() {
            this.ignoreUnknownFilters = true;
            return this;
        }

        public Builder<T, M> ignoreUnknownSorts() {
            this.ignoreUnknownSorts = true;
            return this;
        }

        public Builder<T, M> paths(PathModel paths) {
            this.paths = Objects.requireNonNull(paths, "paths");
            return this;
        }

        public Builder<T, M> ignoreUnknownIncludes() {
            this.ignoreUnknownIncludes = true;
            return this;
        }

        public UrlQueryDeclaration<T> build() {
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
            return new UrlQueryDeclaration<>(this, relationSelects(), computedRelations());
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

        private Builder<T, M> addSelect(String name, String path) {
            declare(selects, name, path);
            return this;
        }

        private String column(PathModel owner, Binding property) {
            ResolvedPath path = owner.resolve(property.resolved());
            if (path.relationBeforeLeaf()) {
                throw new IllegalArgumentException(
                        "a selectable field must be an attribute of the entity itself: " + property.name());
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

        private Builder<T, M> addFilter(Filter<T> filter) {
            if (filters.containsKey(filter.name())) {
                throw new IllegalStateException("filter declared twice: " + filter.name());
            }
            filters.put(filter.name(), filter);
            return this;
        }

        private Builder<T, M> addSort(String name, ResolvedPath path) {
            if (path.crossesAList()) {
                throw new IllegalArgumentException("a sort cannot go through a list: " + name);
            }
            if (sorts.containsKey(name) || sortQueries.containsKey(name)) {
                throw new IllegalStateException("sort declared twice: " + name);
            }
            sorts.put(name, path.dotPath());
            return this;
        }

        private Builder<T, M> addInclude(String name, ResolvedPath path) {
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
