package io.github.josiasmk.querybuilder.jpa.scenarios;
import io.github.josiasmk.querybuilder.jpa.JpaPathModel;
import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import com.example.northwind.product.Product;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.declaration.Filterable;
import io.github.josiasmk.querybuilder.declaration.Includable;
import io.github.josiasmk.querybuilder.declaration.Selectable;
import io.github.josiasmk.querybuilder.declaration.Sortable;
import io.github.josiasmk.querybuilder.filter.FilterQuery;
import io.github.josiasmk.querybuilder.filter.FilterRules;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.jpa.Translator;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import io.github.josiasmk.querybuilder.scenarios.Backend;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import io.github.josiasmk.querybuilder.computed.ComputedRelation;
import jakarta.persistence.OneToMany;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.Hibernate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

final class JpaBackend implements Backend {

    private static final Map<String, Class<?>> ROOTS = Map.of(
            "orders", Order.class, "customers", Customer.class, "products", Product.class, "employees", Employee.class,
            "order_details", OrderDetail.class);

    private final EntityManager entityManager;

    JpaBackend(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public DeclaredQuery query(String root) {
        return new Query<>(ROOTS.get(root));
    }

    private final class Query<T> implements DeclaredQuery {

        private final Class<T> type;
        private final List<Filterable<? super T, ? super JpaPathModel<?>>> filters = new ArrayList<>();
        private final List<Sortable<? super T, ? super JpaPathModel<?>>> sorts = new ArrayList<>();
        private final List<Includable<? super T, ? super JpaPathModel<?>>> includes = new ArrayList<>();
        private final List<Selectable<? super T>> fields = new ArrayList<>();
        private final Map<String, List<Selectable<?>>> relationFields = new LinkedHashMap<>();
        private final List<String> defaultSort = new ArrayList<>();
        private final Map<String, List<Includable<?, ? super JpaPathModel<?>>>> computedUnder = new LinkedHashMap<>();
        private boolean ignoreUnknownFilters;
        private boolean ignoreUnknownSorts;
        private boolean ignoreUnknownIncludes;

        @SuppressWarnings("unchecked")
        Query(Class<?> type) {
            this.type = (Class<T>) type;
        }

        @Override
        public DeclaredQuery filter(String name, String path) {
            filters.add(QueryDeclaration.bind(name, path));
            return this;
        }

        @Override
        public DeclaredQuery filterCompare(String name, String path, Operator operator) {
            filters.add(QueryDeclaration.bind(name, path).compare(operator));
            return this;
        }

        @Override
        public DeclaredQuery sort(String name, String path) {
            sorts.add(QueryDeclaration.bind(name, path));
            return this;
        }

        @Override
        public DeclaredQuery include(String name, String path) {
            includes.add(QueryDeclaration.bind(name, path));
            return this;
        }

        @Override
        public DeclaredQuery count(String name, String path) {
            includes.add(Jpa.includable.count(name, path));
            return this;
        }

        @Override
        public DeclaredQuery sum(String name, String path) {
            includes.add(Jpa.includable.sum(name, path));
            return this;
        }

        @Override
        public DeclaredQuery min(String name, String path) {
            includes.add(Jpa.includable.min(name, path));
            return this;
        }

        @Override
        public DeclaredQuery max(String name, String path) {
            includes.add(Jpa.includable.max(name, path));
            return this;
        }

        @Override
        public DeclaredQuery avg(String name, String path) {
            includes.add(Jpa.includable.avg(name, path));
            return this;
        }

        @Override
        public DeclaredQuery exists(String name, String path) {
            includes.add(Jpa.includable.exists(name, path));
            return this;
        }

        @Override
        public DeclaredQuery field(String name, String path) {
            fields.add(QueryDeclaration.bind(name, path));
            return this;
        }

        @Override
        public DeclaredQuery relationFields(String relation, String name, String path) {
            relationFields.computeIfAbsent(relation, key -> new ArrayList<>()).add(QueryDeclaration.bind(name, path));
            return this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public DeclaredQuery anyMatchContains(String name, String... paths) {
            FilterQuery<T>[] members = new FilterQuery[paths.length];
            for (int i = 0; i < paths.length; i++) {
                members[i] = FilterRules.contains(paths[i]);
            }
            filters.add(QueryDeclaration.anyMatch(name, members));
            return this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public DeclaredQuery allMatchContains(String name, String... paths) {
            FilterQuery<T>[] members = new FilterQuery[paths.length];
            for (int i = 0; i < paths.length; i++) {
                members[i] = FilterRules.contains(paths[i]);
            }
            filters.add(QueryDeclaration.allMatch(name, members));
            return this;
        }

        @Override
        public DeclaredQuery countUnder(String relation, String relationRoot, String name, String path) {
            computedUnder.computeIfAbsent(relation, key -> new ArrayList<>()).add(Jpa.includable.count(name, path));
            return this;
        }

        @Override
        public DeclaredQuery defaultSort(String... urlNames) {
            defaultSort.addAll(List.of(urlNames));
            return this;
        }

        @Override
        public DeclaredQuery ignoreUnknownFilters() {
            ignoreUnknownFilters = true;
            return this;
        }

        @Override
        public DeclaredQuery ignoreUnknownSorts() {
            ignoreUnknownSorts = true;
            return this;
        }

        @Override
        public DeclaredQuery ignoreUnknownIncludes() {
            ignoreUnknownIncludes = true;
            return this;
        }

        @SuppressWarnings("unchecked")
        private QueryDeclaration<T, ?> declaration() {
            QueryDeclaration.Builder<T, ?, JpaPathModel<T>> builder = QueryDeclaration.of(Jpa.model(type))
                    .filterables(filters.toArray(Filterable[]::new))
                    .sortables(sorts.toArray(Sortable[]::new))
                    .includables(includes.toArray(Includable[]::new))
                    .selectables(fields.toArray(Selectable[]::new))
                    .defaultSort(defaultSort.toArray(String[]::new));
            relationFields.forEach((relation, selected) -> builder.selectables(relation, selected.toArray(Selectable[]::new)));
            computedUnder.forEach((relation, computed) -> builder.includables(relation, computed.toArray(Includable[]::new)));
            if (ignoreUnknownFilters) {
                builder.ignoreUnknownFilters();
            }
            if (ignoreUnknownSorts) {
                builder.ignoreUnknownSorts();
            }
            if (ignoreUnknownIncludes) {
                builder.ignoreUnknownIncludes();
            }
            return builder.build();
        }

        @Override
        public Rows run(String... keysAndValues) {
            BaseQuery<T> query = declaration().read(parameters(keysAndValues));
            List<T> found = new SimpleJpaRepository<>(type, entityManager).findAll(Translator.of(query).filters(), Translator.of(query).sort());
            return new JpaRows<>(type, query, found);
        }

        @Override
        public Rows page(int number, int size, String... keysAndValues) {
            BaseQuery<T> query = declaration().read(parameters(keysAndValues));
            List<T> found = new SimpleJpaRepository<>(type, entityManager)
                    .findAll(Translator.of(query).filters(), PageRequest.of(number, size, Translator.of(query).sort())).getContent();
            return new JpaRows<>(type, query, found);
        }
    }

    private final class JpaRows<T> implements Rows {

        private final Class<T> type;
        private final BaseQuery<T> query;
        private final List<T> found;

        JpaRows(Class<T> type, BaseQuery<T> query, List<T> found) {
            this.type = type;
            this.query = query;
            this.found = found;
        }

        private Object idOf(Object entity) {
            Object id = entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
            if (id instanceof Number || id instanceof String) {
                return id;
            }
            List<String> parts = new ArrayList<>();
            for (Field part : id.getClass().getDeclaredFields()) {
                if (!java.lang.reflect.Modifier.isStatic(part.getModifiers())) {
                    parts.add(String.valueOf(read(id, part.getName())));
                }
            }
            return String.join("-", parts);
        }

        @Override
        public List<Object> ids() {
            return found.stream().map(this::idOf).toList();
        }

        @Override
        public Map<Object, List<Object>> included(String relation, String childColumn) {
            Map<Object, List<Object>> included = new LinkedHashMap<>();
            for (T entity : found) {
                List<Object> values = new ArrayList<>();
                for (Object child : children(entity, relation)) {
                    values.add(Backend.normalize(read(child, childColumn)));
                }
                included.put(idOf(entity), values);
            }
            return included;
        }

        private List<Object> children(Object entity, String relation) {
            List<Object> current = List.of(entity);
            for (String segment : relation.split("\\.")) {
                List<Object> next = new ArrayList<>();
                for (Object item : current) {
                    Object value = read(item, segment);
                    if (value instanceof Collection<?> collection) {
                        next.addAll(collection);
                    } else if (value != null) {
                        next.add(value);
                    }
                }
                current = next;
            }
            return current;
        }

        @Override
        public Map<Object, List<Object>> includedValues(String relation, String name) {
            ComputedRelation computed = query.computedRelations().stream()
                    .filter(candidate -> candidate.relation().equals(relation))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("no computation asked under " + relation));
            Field list = field(type, computed.path());
            Class<?> child = (Class<?>) ((ParameterizedType) list.getGenericType()).getActualTypeArguments()[0];
            String parent = list.getAnnotation(OneToMany.class).mappedBy();
            return childValues(child, parent, computed, name);
        }

        private <E> Map<Object, List<Object>> childValues(Class<E> child, String parent, ComputedRelation computed, String name) {
            CriteriaBuilder cb = entityManager.getCriteriaBuilder();
            CriteriaQuery<Tuple> cq = cb.createTupleQuery();
            Root<E> root = cq.from(child);
            String childKey = idName(child);
            List<Selection<?>> selections = new ArrayList<>();
            selections.add(root.get(parent).get(idName(type)).alias("parentKey"));
            selections.addAll(Translator.of(query).computedSelections(computed, root, cq, cb));
            cq.select(cb.tuple(selections)).where(root.get(parent).get(idName(type)).in(ids())).orderBy(cb.asc(root.get(childKey)));
            Map<Object, List<Object>> values = new LinkedHashMap<>();
            for (Tuple row : entityManager.createQuery(cq).getResultList()) {
                values.computeIfAbsent(row.get("parentKey"), key -> new ArrayList<>()).add(Backend.normalize(row.get(name)));
            }
            return values;
        }

        private String idName(Class<?> entityType) {
            var entity = entityManager.getMetamodel().entity(entityType);
            return entity.getId(entity.getIdType().getJavaType()).getName();
        }

        @Override
        public Map<Object, Object> values(String name) {
            CriteriaBuilder cb = entityManager.getCriteriaBuilder();
            CriteriaQuery<Tuple> cq = cb.createTupleQuery();
            Root<T> root = cq.from(type);
            List<Selection<?>> selections = new ArrayList<>();
            selections.addAll(Translator.of(query).computedSelections(root, cq, cb));
            selections.addAll(Translator.of(query).selections(root));
            if (selections.stream().noneMatch(selection -> "id".equals(selection.getAlias()))) {
                var entity = entityManager.getMetamodel().entity(type);
                selections.add(root.get(entity.getId(entity.getIdType().getJavaType()).getName()).alias("id"));
            }
            cq.select(cb.tuple(selections)).where(Translator.of(query).filters().toPredicate(root, cq, cb));
            Map<Object, Object> values = new HashMap<>();
            for (Tuple row : entityManager.createQuery(cq).getResultList()) {
                boolean present = row.getElements().stream().map(TupleElement::getAlias).anyMatch(name::equals);
                values.put(row.get("id"), present && row.get(name) != null ? Backend.normalize(row.get(name)) : null);
            }
            return values;
        }
    }

    private static Field field(Class<?> owner, String name) {
        for (Class<?> current = owner; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new IllegalStateException("no field " + name + " in " + owner.getName());
    }

    private static Object read(Object proxy, String name) {
        Object target = Hibernate.unproxy(proxy);
        for (Class<?> current = target.getClass(); current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("no field " + name + " in " + target.getClass().getName());
    }

    private static Map<String, List<String>> parameters(String... keysAndValues) {
        Map<String, List<String>> parameters = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            parameters.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return parameters;
    }
}
