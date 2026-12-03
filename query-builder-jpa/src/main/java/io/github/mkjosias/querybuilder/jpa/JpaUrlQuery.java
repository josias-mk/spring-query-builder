package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.condition.Native;
import io.github.mkjosias.querybuilder.declaration.CustomFilter;
import io.github.mkjosias.querybuilder.computed.DeclaredPath;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.declaration.Binding;
import io.github.mkjosias.querybuilder.declaration.CustomInclude;
import io.github.mkjosias.querybuilder.declaration.CustomSort;
import io.github.mkjosias.querybuilder.declaration.Filterable;
import io.github.mkjosias.querybuilder.declaration.Includable;
import io.github.mkjosias.querybuilder.declaration.Selectable;
import io.github.mkjosias.querybuilder.declaration.Sortable;
import io.github.mkjosias.querybuilder.filter.FilterQuery;
import io.github.mkjosias.querybuilder.filter.PropertyPaths;
import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.mkjosias.querybuilder.request.Parameters;
import jakarta.persistence.metamodel.Metamodel;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.core.PropertyPath;

public final class JpaUrlQuery<T> {

    public static final JpaComputations includable = new JpaComputations();

    private final UrlQuery<T> query;
    private final CriteriaTranslator<T> translator;

    private JpaUrlQuery(UrlQuery<T> query, CriteriaTranslator<T> translator) {
        this.query = query;
        this.translator = translator;
    }

    public static Binding bind(String name) {
        return UrlQuery.bind(name);
    }

    public static Binding bind(String name, String path) {
        return UrlQuery.bind(name, path);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <E> Filterable<E> anyMatch(String name, FilterQuery<E>... members) {
        return UrlQuery.anyMatch(name, members);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <E> Filterable<E> allMatch(String name, FilterQuery<E>... members) {
        return UrlQuery.allMatch(name, members);
    }

    @SuppressWarnings("overloads")
    public static <E, V> JpaCustomFilter<E, V> custom(String name, JpaFilterQuery<E, V> query) {
        return new JpaCustomFilter<>(name, query, null, List.of());
    }

    @SuppressWarnings("overloads")
    public static <E, V> JpaCustomFilter<E, V> custom(String name, JpaFilterCondition<E, V> condition) {
        return new JpaCustomFilter<>(name, condition, null, List.of());
    }

    @SuppressWarnings("overloads")
    public static <E> Sortable<E> custom(String name, JpaSortQuery<E> query) {
        return new CustomSort<>(name, query);
    }

    @SuppressWarnings("overloads")
    public static <E> Includable<E> custom(String name, JpaIncludeQuery<E> query) {
        return new CustomInclude<>(name, query);
    }

    public static <E> Filterable<E> hibernateFilter(String name, String hibernateFilter) {
        Objects.requireNonNull(hibernateFilter, "hibernateFilter");
        return CustomFilter.of(
                name, (raw, conversion) -> new Native<E>(new HibernateFilterRequest<E>(name, hibernateFilter, raw, conversion)));
    }

    public static <T> Builder<T> of(Class<T> type) {
        return new Builder<>(type);
    }

    public JpaParsedQuery<T> read(Map<String, ? extends Collection<String>> parameters) {
        return read(Parameters.of(parameters));
    }

    public JpaParsedQuery<T> read(Parameters parameters) {
        return new JpaParsedQuery<>(query.read(parameters), translator);
    }

    public JpaUrlQuery<T> validate(Metamodel metamodel) {
        for (DeclaredPath declared : query.declaredPaths()) {
            PropertyPath node = PropertyPaths.resolve(declared.root(), declared.path());
            while (node != null) {
                Class<?> owner = node.getOwningType().getType();
                try {
                    metamodel.managedType(owner).getAttribute(node.getSegment());
                } catch (IllegalArgumentException e) {
                    throw new IllegalStateException(
                            declared.origin() + ": '" + node.getSegment() + "' is not a mapped attribute of "
                                    + owner.getSimpleName());
                }
                node = node.hasNext() ? node.next() : null;
            }
        }
        return this;
    }

    public static final class Builder<T> {

        private final UrlQuery.Builder<T> core;
        private CriteriaTranslator<T> translator = CriteriaTranslator.standard();

        private Builder(Class<T> type) {
            this.core = UrlQuery.of(type);
        }

        @SafeVarargs
        @SuppressWarnings("varargs")
        public final Builder<T> filterable(Filterable<? super T>... entries) {
            core.filterable(entries);
            return this;
        }

        @SafeVarargs
        @SuppressWarnings("varargs")
        public final Builder<T> sortable(Sortable<? super T>... entries) {
            core.sortable(entries);
            return this;
        }

        @SafeVarargs
        @SuppressWarnings("varargs")
        public final Builder<T> includable(Includable<? super T>... entries) {
            core.includable(entries);
            return this;
        }

        public final Builder<T> includable(String relation, Includable<?>... entries) {
            core.includable(relation, entries);
            return this;
        }

        @SafeVarargs
        @SuppressWarnings("varargs")
        public final Builder<T> selectable(Selectable<? super T>... entries) {
            core.selectable(entries);
            return this;
        }

        public final Builder<T> selectable(String relation, Selectable<?>... entries) {
            core.selectable(relation, entries);
            return this;
        }

        public Builder<T> defaultSort(String... urlNames) {
            core.defaultSort(urlNames);
            return this;
        }

        public Builder<T> conversion(Conversion conversion) {
            core.conversion(conversion);
            return this;
        }

        public Builder<T> ignoreUnknownFilters() {
            core.ignoreUnknownFilters();
            return this;
        }

        public Builder<T> ignoreUnknownSorts() {
            core.ignoreUnknownSorts();
            return this;
        }

        public Builder<T> ignoreUnknownIncludes() {
            core.ignoreUnknownIncludes();
            return this;
        }

        public Builder<T> translator(CriteriaTranslator<T> translator) {
            this.translator = translator;
            return this;
        }

        public JpaUrlQuery<T> build() {
            return new JpaUrlQuery<>(core.build(), translator);
        }
    }
}
