package io.github.mkjosias.querybuilder;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.conversion.DefaultConversion;
import io.github.mkjosias.querybuilder.entry.CustomIncludeEntry;
import io.github.mkjosias.querybuilder.entry.CustomSortEntry;
import io.github.mkjosias.querybuilder.entry.FilterEntry;
import io.github.mkjosias.querybuilder.entry.FilterProperty;
import io.github.mkjosias.querybuilder.entry.IncludeEntry;
import io.github.mkjosias.querybuilder.entry.Property;
import io.github.mkjosias.querybuilder.entry.RuleEntry;
import io.github.mkjosias.querybuilder.entry.SortEntry;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.filter.FieldFilter;
import io.github.mkjosias.querybuilder.filter.Filter;
import io.github.mkjosias.querybuilder.filter.FilterOption;
import io.github.mkjosias.querybuilder.filter.FilterRule;
import io.github.mkjosias.querybuilder.filter.FilterRules;
import io.github.mkjosias.querybuilder.filter.PropertyPaths;
import io.github.mkjosias.querybuilder.filter.RuleFilter;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.request.FilterKey;
import io.github.mkjosias.querybuilder.request.Parameters;
import io.github.mkjosias.querybuilder.sort.CustomSort;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.core.PropertyPath;
import org.springframework.data.domain.Sort;

public final class UrlQuery<T> {

    private final Class<T> type;
    private final Map<String, Filter<T>> filters;
    private final Map<String, String> sorts;
    private final Map<String, Object> customSortRules;
    private final Map<String, Include<T>> includes;
    private final List<String> defaultSort;
    private final Conversion conversion;

    private UrlQuery(Builder<T> builder) {
        this.type = builder.type;
        this.filters = new LinkedHashMap<>(builder.filters);
        this.sorts = new LinkedHashMap<>(builder.sorts);
        this.customSortRules = new LinkedHashMap<>(builder.customSortRules);
        this.includes = new LinkedHashMap<>(builder.includes);
        this.defaultSort = List.copyOf(builder.defaultSort);
        this.conversion = builder.conversion;
    }

    public static <T> Builder<T> of(Class<T> type) {
        return new Builder<>(type);
    }

    public Class<T> type() {
        return type;
    }

    public ParsedQuery<T> read(Parameters parameters) {
        Condition<T> condition = null;
        for (Map.Entry<FilterKey, List<String>> entry : parameters.filters().entrySet()) {
            Filter<T> filter = filters.get(entry.getKey().name());
            if (filter == null) {
                throw new UnknownParameterException("filter[" + entry.getKey().name() + "]");
            }
            Condition<T> read = filter.read(entry.getKey().operator(), entry.getValue(), conversion);
            condition = condition == null ? read : condition.and(read);
        }

        List<String> requested = parameters.sorts().isEmpty() ? defaultSort : parameters.sorts();
        List<Include<T>> included = new ArrayList<>();
        for (String name : parameters.includes()) {
            Include<T> include = includes.get(name);
            if (include == null) {
                throw new UnknownParameterException("include=" + name);
            }
            included.add(include);
        }
        List<CustomSort> customSorts = new ArrayList<>();
        Sort sort = sortOf(requested, customSorts);
        return new ParsedQuery<>(Optional.ofNullable(condition), sort, included, customSorts);
    }

    private Sort sortOf(List<String> urlNames, List<CustomSort> customSorts) {
        List<Sort.Order> orders = new ArrayList<>();
        for (String urlName : urlNames) {
            boolean descending = urlName.startsWith("-");
            String name = descending ? urlName.substring(1) : urlName;
            Sort.Direction direction = descending ? Sort.Direction.DESC : Sort.Direction.ASC;
            if (customSortRules.containsKey(name)) {
                customSorts.add(new CustomSort(name, customSortRules.get(name), direction));
                continue;
            }
            String property = sorts.get(name);
            if (property == null) {
                throw new UnknownParameterException("sort=" + name);
            }
            orders.add(descending ? Sort.Order.desc(property) : Sort.Order.asc(property));
        }
        return orders.isEmpty() ? Sort.unsorted() : Sort.by(orders);
    }

    public static final class Builder<T> {

        private final Class<T> type;
        private final Map<String, Filter<T>> filters = new LinkedHashMap<>();
        private final Map<String, String> sorts = new LinkedHashMap<>();
        private final Map<String, Object> customSortRules = new LinkedHashMap<>();
        private final Map<String, Include<T>> includes = new LinkedHashMap<>();
        private final List<String> defaultSort = new ArrayList<>();
        private Conversion conversion = new DefaultConversion();

        private Builder(Class<T> type) {
            this.type = Objects.requireNonNull(type, "type");
        }

        @SafeVarargs
        public final Builder<T> filterable(FilterEntry<? super T>... entries) {
            for (FilterEntry<? super T> entry : entries) {
                add(entry);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T> sortable(SortEntry<? super T>... entries) {
            for (SortEntry<? super T> entry : entries) {
                add(entry);
            }
            return this;
        }

        @SafeVarargs
        public final Builder<T> includable(IncludeEntry<? super T>... entries) {
            for (IncludeEntry<? super T> entry : entries) {
                add(entry);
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

        public UrlQuery<T> build() {
            for (String urlName : defaultSort) {
                String name = urlName.startsWith("-") ? urlName.substring(1) : urlName;
                if (!sorts.containsKey(name) && !customSortRules.containsKey(name)) {
                    throw new IllegalStateException("default sort is not declared: " + name);
                }
            }
            return new UrlQuery<>(this);
        }

        @SuppressWarnings("unchecked")
        private void add(FilterEntry<? super T> entry) {
            if (entry instanceof Property property) {
                addFilter(FieldFilter.of(property.name(), PropertyPaths.resolve(type, property.resolved())));
            } else if (entry instanceof FilterProperty filter) {
                String name = filter.property().name();
                String path = filter.property().resolved();
                if (filter.compare() != null) {
                    FilterRule<T> rule = FilterRules.<T>compare(filter.compare(), path);
                    rule.bind(type);
                    addFilter(new RuleFilter<>(name, rule));
                } else {
                    addFilter(FieldFilter.of(
                            name, PropertyPaths.resolve(type, path), filter.options().toArray(FilterOption[]::new)));
                }
            } else if (entry instanceof RuleEntry<?> ruleEntry) {
                FilterRule<T> rule = (FilterRule<T>) ruleEntry.rule();
                rule.bind(type);
                addFilter(new RuleFilter<>(ruleEntry.name(), rule));
            } else {
                throw new IllegalArgumentException("unknown filter entry: " + entry);
            }
        }

        private void add(SortEntry<? super T> entry) {
            if (entry instanceof Property property) {
                addSort(property.name(), PropertyPaths.resolve(type, property.resolved()));
            } else if (entry instanceof CustomSortEntry<?> custom) {
                customSortRules.put(custom.name(), custom.rule());
            } else {
                throw new IllegalArgumentException("unknown sort entry: " + entry);
            }
        }

        private void add(IncludeEntry<? super T> entry) {
            if (entry instanceof Property property) {
                addInclude(property.name(), PropertyPaths.resolve(type, property.resolved()));
            } else if (entry instanceof CustomIncludeEntry<?> custom) {
                includes.put(custom.name(), new Include<>(custom.name(), "", true, custom.rule()));
            } else {
                throw new IllegalArgumentException("unknown include entry: " + entry);
            }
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
            sorts.put(name, path.toDotPath());
            return this;
        }

        private Builder<T> addInclude(String name, PropertyPath path) {
            includes.put(name, new Include<>(name, path.toDotPath(), PropertyPaths.crossesAList(path)));
            return this;
        }
    }
}
