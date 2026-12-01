package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.entry.FilterEntry;
import io.github.mkjosias.querybuilder.entry.IncludeEntry;
import io.github.mkjosias.querybuilder.entry.SelectEntry;
import io.github.mkjosias.querybuilder.entry.SortEntry;
import io.github.mkjosias.querybuilder.filter.PropertyPaths;
import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.mkjosias.querybuilder.request.Parameters;
import io.github.mkjosias.querybuilder.value.DeclaredPath;
import jakarta.persistence.metamodel.Metamodel;
import java.util.Collection;
import java.util.Map;
import org.springframework.data.core.PropertyPath;

public final class JpaUrlQuery<T> {

    private final UrlQuery<T> query;
    private final CriteriaTranslator<T> translator;

    private JpaUrlQuery(UrlQuery<T> query, CriteriaTranslator<T> translator) {
        this.query = query;
        this.translator = translator;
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
        public final Builder<T> filterable(FilterEntry<? super T>... entries) {
            core.filterable(entries);
            return this;
        }

        @SafeVarargs
        @SuppressWarnings("varargs")
        public final Builder<T> sortable(SortEntry<? super T>... entries) {
            core.sortable(entries);
            return this;
        }

        @SafeVarargs
        @SuppressWarnings("varargs")
        public final Builder<T> includable(IncludeEntry<? super T>... entries) {
            core.includable(entries);
            return this;
        }

        public final Builder<T> includable(String relation, IncludeEntry<?>... entries) {
            core.includable(relation, entries);
            return this;
        }

        @SafeVarargs
        @SuppressWarnings("varargs")
        public final Builder<T> selectable(SelectEntry<? super T>... entries) {
            core.selectable(entries);
            return this;
        }

        public final Builder<T> selectable(String relation, SelectEntry<?>... entries) {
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
