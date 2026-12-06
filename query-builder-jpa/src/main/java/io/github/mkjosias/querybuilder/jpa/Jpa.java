package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.computed.DeclaredPath;
import io.github.mkjosias.querybuilder.declaration.CustomFilter;
import io.github.mkjosias.querybuilder.declaration.CustomSort;
import io.github.mkjosias.querybuilder.declaration.Filterable;
import io.github.mkjosias.querybuilder.declaration.Sortable;
import io.github.mkjosias.querybuilder.filter.PropertyPaths;
import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.Metamodel;
import java.util.List;
import java.util.Objects;
import org.springframework.data.core.PropertyPath;

public final class Jpa {

    public static final JpaComputations includable = new JpaComputations();

    private Jpa() {}

    public static <T> JpaPathModel<T> model(Class<T> type) {
        return new JpaPathModel<>(type, CriteriaTranslator.standard());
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
    public static <E> Sortable<E, JpaPathModel<?>> custom(String name, JpaSortQuery<E> query) {
        return new CustomSort<>(name, query);
    }

    public static <E> Filterable<E, JpaPathModel<?>> hibernateFilter(String name, String hibernateFilter) {
        Objects.requireNonNull(hibernateFilter, "hibernateFilter");
        return CustomFilter.of(
                name, (raw, conversion) -> new JpaNative<E>(new HibernateFilterRequest<E>(name, hibernateFilter, raw, conversion)));
    }

    public static <T> UrlQueryDeclaration<T> validate(UrlQueryDeclaration<T> urlQuery, Metamodel metamodel) {
        for (DeclaredPath declared : urlQuery.declaredPaths()) {
            PropertyPath node = PropertyPaths.resolve(declared.root(), declared.path());
            while (node != null) {
                Class<?> owner = node.getOwningType().getType();
                Attribute<?, ?> attribute;
                try {
                    attribute = metamodel.managedType(owner).getAttribute(node.getSegment());
                } catch (IllegalArgumentException e) {
                    throw new IllegalStateException(
                            declared.origin() + ": '" + node.getSegment() + "' is not a mapped attribute of "
                                    + owner.getSimpleName());
                }
                if (attribute.isCollection() != JpaSegmentKinds.INSTANCE.kindOf(node).isList()) {
                    throw new IllegalStateException(declared.origin() + ": '" + node.getSegment()
                            + "' is mapped without @OneToMany, @ManyToMany or @ElementCollection on the class: not supported");
                }
                if (declared.origin().startsWith("field ") && !node.hasNext() && isEntityOrEmbeddable(attribute.getJavaType())) {
                    throw new IllegalStateException(declared.origin() + ": '" + node.getSegment() + "' is not a column");
                }
                node = node.hasNext() ? node.next() : null;
            }
        }
        return urlQuery;
    }

    private static boolean isEntityOrEmbeddable(Class<?> type) {
        return type.isAnnotationPresent(Entity.class) || type.isAnnotationPresent(Embeddable.class);
    }
}
