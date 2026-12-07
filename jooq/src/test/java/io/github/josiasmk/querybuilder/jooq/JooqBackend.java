package io.github.josiasmk.querybuilder.jooq;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.declaration.Filterable;
import io.github.josiasmk.querybuilder.declaration.Includable;
import io.github.josiasmk.querybuilder.declaration.Selectable;
import io.github.josiasmk.querybuilder.declaration.Sortable;
import io.github.josiasmk.querybuilder.filter.FilterQuery;
import io.github.josiasmk.querybuilder.filter.FilterRules;
import io.github.josiasmk.querybuilder.scenarios.Backend;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.SelectQuery;
import org.jooq.Table;

final class JooqBackend implements Backend {

    private static final Map<String, Map<String, String>> PATHS = Map.of(
            "orders", Map.of("details", "order_details", "customer.address", "customer"),
            "customers", Map.of("address", "", "demographics", "customer_customer_demo.customer_type",
                    "orders.details", "orders.order_details"),
            "products", Map.of("tags", "product_tags.tag"),
            "employees", Map.of("territories", "employee_territories.territory", "subordinates", "employees"),
            "order_details", Map.of("id.orderId", "order_id", "id.productId", "product_id"));

    static String path(String root, String logical) {
        List<Map.Entry<String, String>> rules = new ArrayList<>(PATHS.getOrDefault(root, Map.of()).entrySet());
        rules.sort(Comparator.comparingInt((Map.Entry<String, String> rule) -> rule.getKey().length()).reversed());
        for (Map.Entry<String, String> rule : rules) {
            String prefix = rule.getKey();
            if (logical.equals(prefix) || logical.startsWith(prefix + ".")) {
                String rest = logical.substring(prefix.length());
                String replaced = rule.getValue() + rest;
                return replaced.startsWith(".") ? replaced.substring(1) : replaced;
            }
        }
        return logical;
    }

    @Override
    public DeclaredQuery query(String root) {
        return new Query(root);
    }

    private static final class Query implements DeclaredQuery {

        private final String root;
        private final List<Filterable<? super Record, ? super JooqPathModel<?>>> filters = new ArrayList<>();
        private final List<Sortable<? super Record, ? super JooqPathModel<?>>> sorts = new ArrayList<>();
        private final List<Includable<? super Record, ? super JooqPathModel<?>>> includes = new ArrayList<>();
        private final List<Selectable<? super Record>> fields = new ArrayList<>();
        private final Map<String, List<Selectable<?>>> relationFields = new LinkedHashMap<>();
        private final List<String> defaultSort = new ArrayList<>();
        private final Map<String, List<Includable<?, ? super JooqPathModel<?>>>> computedUnder = new LinkedHashMap<>();
        private boolean ignoreUnknownFilters;
        private boolean ignoreUnknownSorts;
        private boolean ignoreUnknownIncludes;

        Query(String root) {
            this.root = root;
        }

        private String physical(String logical) {
            return path(root, logical);
        }

        @Override
        public DeclaredQuery filter(String name, String path) {
            filters.add(QueryDeclaration.bind(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery filterCompare(String name, String path, Operator operator) {
            filters.add(QueryDeclaration.bind(name, physical(path)).compare(operator));
            return this;
        }

        @Override
        public DeclaredQuery sort(String name, String path) {
            sorts.add(QueryDeclaration.bind(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery include(String name, String path) {
            includes.add(QueryDeclaration.bind(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery count(String name, String path) {
            includes.add(Jooq.includable.count(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery sum(String name, String path) {
            includes.add(Jooq.includable.sum(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery min(String name, String path) {
            includes.add(Jooq.includable.min(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery max(String name, String path) {
            includes.add(Jooq.includable.max(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery avg(String name, String path) {
            includes.add(Jooq.includable.avg(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery exists(String name, String path) {
            includes.add(Jooq.includable.exists(name, physical(path)));
            return this;
        }

        @Override
        public DeclaredQuery field(String name, String path) {
            fields.add(QueryDeclaration.bind(name, physical(path)));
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
            FilterQuery<Record>[] members = new FilterQuery[paths.length];
            for (int i = 0; i < paths.length; i++) {
                members[i] = FilterRules.contains(physical(paths[i]));
            }
            filters.add(QueryDeclaration.anyMatch(name, members));
            return this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public DeclaredQuery allMatchContains(String name, String... paths) {
            FilterQuery<Record>[] members = new FilterQuery[paths.length];
            for (int i = 0; i < paths.length; i++) {
                members[i] = FilterRules.contains(physical(paths[i]));
            }
            filters.add(QueryDeclaration.allMatch(name, members));
            return this;
        }

        @Override
        public DeclaredQuery countUnder(String relation, String relationRoot, String name, String path) {
            computedUnder.computeIfAbsent(relation, key -> new ArrayList<>())
                    .add(Jooq.includable.count(name, path(relationRoot, path)));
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
        private QueryDeclaration<Record, ?> declaration() {
            QueryDeclaration.Builder<Record, ?, JooqPathModel<Record>> builder = JooqTestBase.<Record>declare(root)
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
            return select(-1, -1, keysAndValues);
        }

        @Override
        public Rows page(int number, int size, String... keysAndValues) {
            return select(number, size, keysAndValues);
        }

        private Rows select(int number, int size, String... keysAndValues) {
            QueryDeclaration<Record, ?> declaration = declaration();
            BaseQuery<Record> query = declaration.read(JooqTestBase.parameters(keysAndValues));
            Table<Record> table = Jooq.table(declaration);
            SelectQuery<Record> select = JooqTestBase.DSL_CONTEXT.selectQuery();
            List<? extends Field<?>> keys = table.getPrimaryKey().getFields();
            for (int i = 0; i < keys.size(); i++) {
                select.addSelect(table.field(keys.get(i).getName()).as("__id" + i));
            }
            select.addSelect(Translator.of(query).includeSelections());
            select.addSelect(Translator.of(query).computedSelections());
            select.addSelect(Translator.of(query).selections());
            select.addFrom(table);
            select.addConditions(Translator.of(query).filters());
            select.addOrderBy(Translator.of(query).orderBy());
            if (size > 0) {
                select.addLimit(number * size, size);
            }
            return new JooqRows(root, select.fetch());
        }
    }

    private record JooqRows(String root, Result<Record> rows) implements Rows {

        static Object key(Record row) {
            if (row.field("__id1") == null) {
                return row.get("__id0");
            }
            List<String> parts = new ArrayList<>();
            for (int i = 0; row.field("__id" + i) != null; i++) {
                parts.add(String.valueOf(row.get("__id" + i)));
            }
            return String.join("-", parts);
        }

        @Override
        public List<Object> ids() {
            return rows.stream().map(JooqRows::key).toList();
        }

        @Override
        public Map<Object, List<Object>> included(String relation, String childColumn) {
            String[] segments = path(root, relation).split("\\.");
            Map<Object, List<Object>> included = new LinkedHashMap<>();
            for (Record row : rows) {
                List<Record> current = List.of(row);
                for (String segment : segments) {
                    List<Record> next = new ArrayList<>();
                    for (Record record : current) {
                        Object nested = record.get(segment);
                        if (nested instanceof Result<?> result) {
                            result.forEach(next::add);
                        }
                    }
                    current = next;
                }
                List<Object> values = new ArrayList<>();
                for (Record child : current) {
                    values.add(Backend.normalize(column(child, childColumn)));
                }
                included.put(key(row), values);
            }
            return included;
        }

        private static Object column(Record record, String logical) {
            String wanted = JooqPathModel.normalize(logical);
            for (Field<?> field : record.fields()) {
                if (JooqPathModel.normalize(field.getName()).equals(wanted)) {
                    return record.get(field);
                }
            }
            throw new IllegalStateException("no column " + logical + " in " + record.fields().length + " columns");
        }

        @Override
        public Map<Object, List<Object>> includedValues(String relation, String name) {
            return included(relation, name);
        }

        @Override
        public Map<Object, Object> values(String name) {
            Map<Object, Object> values = new HashMap<>();
            for (Record row : rows) {
                Object value = row.field(name) == null ? null : row.get(name);
                values.put(key(row), value == null ? null : Backend.normalize(value));
            }
            return values;
        }
    }
}
