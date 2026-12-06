package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.computed.Computed;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.path.ResolvedPath;
import io.github.mkjosias.querybuilder.path.Segment;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import io.github.mkjosias.querybuilder.sort.RequestedCustomSort;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SelectField;
import org.jooq.SortField;
import org.jooq.Table;
import org.jooq.UniqueKey;
import org.jooq.impl.DSL;
import org.springframework.data.domain.Sort;

public final class Translator<R extends Record> {

    private final ParsedQuery<R> parsed;
    private final JooqPathModel<?> model;
    private final JooqSql sql;
    private final Table<?> root;

    private Translator(ParsedQuery<R> parsed, JooqPathModel<?> model) {
        this.parsed = parsed;
        this.model = model;
        this.sql = new JooqSql(model);
        this.root = model.table();
    }

    public static <R extends Record> Translator<R> of(ParsedQuery<R> query) {
        if (!(query.paths() instanceof JooqPathModel<?> model)) {
            throw new IllegalArgumentException("this query was not declared with Jooq.model(…)");
        }
        return new Translator<>(query, model);
    }

    public Condition filters() {
        return parsed.condition().map(condition -> new JooqTranslator(sql, root).conjunction(condition)).orElse(DSL.noCondition());
    }

    public List<SortField<?>> orderBy() {
        List<SortField<?>> orders = new ArrayList<>();
        List<Sort.Order> ordinary = parsed.sort().toList();
        List<RequestedCustomSort> customs = parsed.customSorts();
        int next = 0;
        for (int position = 0; position <= ordinary.size(); position++) {
            while (next < customs.size() && customs.get(next).after() == position) {
                Sort.Order custom = customs.get(next++).order();
                orders.add(((JooqSortQuery) parsed.sortQueries().get(custom.getProperty())).order(root, custom.isAscending()));
            }
            if (position < ordinary.size()) {
                orders.add(sortField(ordinary.get(position)));
            }
        }
        if (customs.isEmpty()) {
            for (Field<?> key : primaryKey()) {
                if (parsed.sort().getOrderFor(key.getName()) == null) {
                    orders.add(key.asc());
                }
            }
        } else {
            primaryKey().forEach(key -> orders.add(key.asc()));
        }
        return orders;
    }

    private SortField<?> sortField(Sort.Order order) {
        Field<?> field = sql.value(root, model.resolve(order.getProperty()), 0);
        SortField<?> sorted = order.isAscending() ? field.asc() : field.desc();
        return sorted.nullsLast();
    }

    private List<Field<?>> primaryKey() {
        UniqueKey<?> key = root.getPrimaryKey();
        if (key == null) {
            return List.of();
        }
        List<Field<?>> fields = new ArrayList<>();
        for (Field<?> field : key.getFields()) {
            fields.add(root.field(field.getName()));
        }
        return fields;
    }

    public List<SelectField<?>> columns() {
        List<SelectField<?>> columns = new ArrayList<>();
        if (parsed.fields().isEmpty()) {
            columns.addAll(List.of(root.fields()));
        }
        columns.addAll(selections());
        columns.addAll(includeSelections());
        columns.addAll(computedSelections());
        return columns;
    }

    public List<SelectField<?>> selections() {
        List<SelectField<?>> selections = new ArrayList<>();
        for (Selected field : parsed.fields()) {
            selections.add(sql.value(root, model.resolve(field.path()), 0).as(field.name()));
        }
        for (SelectedRelation relation : parsed.relationFields()) {
            for (Selected field : relation.fields()) {
                ResolvedPath path = model.resolve(relation.path() + "." + field.path());
                selections.add(sql.value(root, path, 0).as(relation.relation() + "." + field.name()));
            }
        }
        return selections;
    }

    public List<Field<?>> computedSelections() {
        return computed(parsed.computed(), root);
    }

    private List<Field<?>> computed(List<Computed> values, Table<?> table) {
        List<Field<?>> fields = new ArrayList<>();
        for (Computed computed : values) {
            if (!(computed.query() instanceof JooqComputedQuery query)) {
                throw new IllegalStateException("not a jOOQ computed query: " + computed.name());
            }
            fields.add(query.compute(table, new JooqComputedContext(sql)).as(computed.name()));
        }
        return fields;
    }

    public List<Field<?>> includeSelections() {
        Node tree = new Node("", null);
        for (Include<R> include : parsed.includes()) {
            ResolvedPath path = model.resolve(include.path());
            Node node = tree;
            for (Segment segment : path.segments()) {
                node = node.child(segment);
            }
        }
        return nested(tree, root);
    }

    private List<Field<?>> nested(Node node, Table<?> from) {
        List<Field<?>> fields = new ArrayList<>();
        for (Node child : node.children.values()) {
            JooqSql.Hop hop = sql.hop(from, child.segment);
            List<SelectField<?>> columns = new ArrayList<>(List.of(hop.table().fields()));
            columns.addAll(nested(child, hop.table()));
            for (ComputedRelation relation : parsed.computedRelations()) {
                if (relation.path().equals(child.path)) {
                    columns.addAll(computed(relation.computed(), hop.table()));
                }
            }
            List<SortField<?>> order = new ArrayList<>();
            UniqueKey<?> key = sql.unaliased(hop.table()).getPrimaryKey();
            if (key != null) {
                key.getFields().forEach(field -> order.add(hop.table().field(field.getName()).asc()));
            }
            fields.add(DSL.multiset(DSL.select(columns).from(hop.table()).where(hop.link()).orderBy(order)).as(child.segment.name()));
        }
        return fields;
    }

    private static final class Node {

        private final String path;
        private final Segment segment;
        private final Map<String, Node> children = new LinkedHashMap<>();

        Node(String path, Segment segment) {
            this.path = path;
            this.segment = segment;
        }

        Node child(Segment segment) {
            String childPath = path.isEmpty() ? segment.name() : path + "." + segment.name();
            return children.computeIfAbsent(segment.name(), name -> new Node(childPath, segment));
        }
    }
}
