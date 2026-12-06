package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.condition.And;
import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.ConditionVisitor;
import io.github.mkjosias.querybuilder.condition.Native;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.condition.Or;
import io.github.mkjosias.querybuilder.condition.Quantifier;
import io.github.mkjosias.querybuilder.path.ResolvedPath;
import io.github.mkjosias.querybuilder.path.Segment;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;

final class JooqTranslator implements ConditionVisitor<Condition> {

    private final JooqSql sql;
    private final Table<?> root;

    JooqTranslator(JooqSql sql, Table<?> root) {
        this.sql = sql;
        this.root = root;
    }

    Condition conjunction(io.github.mkjosias.querybuilder.condition.Condition<?> condition) {
        List<io.github.mkjosias.querybuilder.condition.Condition<?>> terms = new ArrayList<>();
        flatten(condition, terms);
        List<Condition> parts = new ArrayList<>();
        Map<String, List<Comparison<?>>> byList = new LinkedHashMap<>();
        for (io.github.mkjosias.querybuilder.condition.Condition<?> term : terms) {
            if (term instanceof Comparison<?> comparison) {
                ResolvedPath path = sql.model().resolve(comparison.path());
                int list = JooqSql.firstList(path);
                if (list < 0 || emptiness(comparison.operator()) && list == path.segments().size() - 1) {
                    parts.add(comparison(comparison.path(), comparison.operator(), comparison.values()));
                } else {
                    String prefix = String.join(".", path.segments().subList(0, list + 1).stream().map(Segment::name).toList());
                    byList.computeIfAbsent(prefix, key -> new ArrayList<>()).add(comparison);
                }
            } else {
                parts.add(term.accept(this));
            }
        }
        for (List<Comparison<?>> group : byList.values()) {
            if (group.size() == 1) {
                Comparison<?> alone = group.get(0);
                parts.add(comparison(alone.path(), alone.operator(), alone.values()));
            } else {
                parts.add(sameRow(group));
            }
        }
        return parts.isEmpty() ? DSL.noCondition() : DSL.and(parts);
    }

    private Condition sameRow(List<Comparison<?>> group) {
        ResolvedPath first = sql.model().resolve(group.get(0).path());
        int list = JooqSql.firstList(first);
        Chain chain = chain(first, list);
        List<Condition> tests = new ArrayList<>();
        for (Comparison<?> comparison : group) {
            ResolvedPath path = sql.model().resolve(comparison.path());
            tests.add(rest(chain.row(), path, list + 1, comparison.operator(), comparison.values()));
        }
        return DSL.exists(DSL.selectOne().from(chain.tables()).where(chain.links()).and(DSL.and(tests)));
    }

    private record Chain(List<Table<?>> tables, List<Condition> links, Table<?> row) {}

    private Chain chain(ResolvedPath path, int list) {
        Table<?> from = root;
        List<Table<?>> tables = new ArrayList<>();
        List<Condition> links = new ArrayList<>();
        for (int i = 0; i <= list; i++) {
            JooqSql.Hop hop = sql.hop(from, path.segments().get(i));
            tables.add(hop.table());
            links.add(hop.link());
            from = hop.table();
        }
        return new Chain(tables, links, from);
    }

    private static void flatten(io.github.mkjosias.querybuilder.condition.Condition<?> condition,
            List<io.github.mkjosias.querybuilder.condition.Condition<?>> terms) {
        if (condition instanceof And<?> and) {
            flatten(and.left(), terms);
            flatten(and.right(), terms);
        } else {
            terms.add(condition);
        }
    }

    private static boolean emptiness(Operator operator) {
        return Operator.IS_EMPTY.equals(operator) || Operator.IS_NOT_EMPTY.equals(operator);
    }

    @Override
    public Condition comparison(String path, Operator operator, List<?> values) {
        ResolvedPath resolved = sql.model().resolve(path);
        return rest(root, resolved, 0, operator, values);
    }

    private Condition rest(Table<?> from, ResolvedPath path, int index, Operator operator, List<?> values) {
        boolean emptiness = emptiness(operator);
        Condition onRow = sql.onRow(from, path, index, field -> apply(field, operator, values), emptiness);
        return Operator.IS_EMPTY.equals(operator) && path.leaf().kind().isRelation() ? DSL.not(onRow) : onRow;
    }

    @Override
    public Condition and(Condition left, Condition right) {
        return left.and(right);
    }

    @Override
    public Condition or(Condition left, Condition right) {
        return left.or(right);
    }

    @Override
    public Condition quantified(Quantifier quantifier, String path, io.github.mkjosias.querybuilder.condition.Condition<?> condition) {
        ResolvedPath resolved = sql.model().resolve(path);
        int list = JooqSql.firstList(resolved);
        if (list < 0) {
            throw new IllegalStateException("'" + path + "' goes through no relation to several rows");
        }
        Chain matching = chain(resolved, list);
        Field<Integer> matched = DSL.field(DSL.selectCount().from(matching.tables()).where(matching.links())
                .and(rowCondition(condition, matching.row(), list + 1)));
        if (quantifier == Quantifier.NONE) {
            return matched.eq(0);
        }
        Chain every = chain(resolved, list);
        Field<Integer> total = DSL.field(DSL.selectCount().from(every.tables()).where(every.links()));
        return matched.eq(total);
    }

    private Condition rowCondition(io.github.mkjosias.querybuilder.condition.Condition<?> condition, Table<?> row, int index) {
        if (condition instanceof Comparison<?> comparison) {
            return rest(row, sql.model().resolve(comparison.path()), index, comparison.operator(), comparison.values());
        }
        if (condition instanceof And<?> and) {
            return rowCondition(and.left(), row, index).and(rowCondition(and.right(), row, index));
        }
        if (condition instanceof Or<?> or) {
            return rowCondition(or.left(), row, index).or(rowCondition(or.right(), row, index));
        }
        throw new UnsupportedOperationException("a condition on every or no row of a list must compare fields: " + condition);
    }

    @Override
    public Condition nativeCondition(Native<?> condition) {
        if (condition instanceof JooqNative<?> own) {
            return own.condition();
        }
        throw new UnsupportedOperationException("jOOQ cannot read a native condition of " + condition.getClass().getName());
    }

    @SuppressWarnings("unchecked")
    static Condition apply(Field<?> target, Operator operator, List<?> values) {
        Field<Object> field = (Field<Object>) target;
        boolean text = String.class.equals(field.getType());
        if (Operator.IS.equals(operator)) {
            return text ? lower(field).eq(lowered(values).get(0)) : field.eq(values.get(0));
        }
        if (Operator.IS_NOT.equals(operator)) {
            Condition different = text
                    ? (values.size() == 1 ? lower(field).ne(lowered(values).get(0)) : lower(field).notIn(lowered(values)))
                    : (values.size() == 1 ? field.ne(values.get(0)) : field.notIn(values));
            return different.or(field.isNull());
        }
        if (Operator.IN.equals(operator)) {
            return text ? lower(field).in(lowered(values)) : field.in(values);
        }
        if (Operator.EXACT.equals(operator)) {
            return values.size() == 1 ? field.eq(values.get(0)) : field.in(values);
        }
        if (Operator.GREATER_THAN.equals(operator)) {
            return field.gt(values.get(0));
        }
        if (Operator.LESS_THAN.equals(operator)) {
            return field.lt(values.get(0));
        }
        if (Operator.AT_LEAST.equals(operator)) {
            return field.ge(values.get(0));
        }
        if (Operator.AT_MOST.equals(operator)) {
            return field.le(values.get(0));
        }
        if (Operator.BETWEEN.equals(operator)) {
            return field.between(values.get(0), values.get(1));
        }
        if (Operator.IS_EMPTY.equals(operator)) {
            return field.isNull();
        }
        if (Operator.IS_NOT_EMPTY.equals(operator)) {
            return field.isNotNull();
        }
        if (Operator.CONTAINS.equals(operator)) {
            return like(field, values.get(0), "%", "%");
        }
        if (Operator.STARTS_WITH.equals(operator)) {
            return like(field, values.get(0), "", "%");
        }
        if (Operator.ENDS_WITH.equals(operator)) {
            return like(field, values.get(0), "%", "");
        }
        throw new UnsupportedOperationException("operator not supported by jOOQ: " + operator.name());
    }

    private static Condition like(Field<?> field, Object value, String before, String after) {
        String escaped = value.toString().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return DSL.lower(field.cast(String.class)).like(before + escaped + after, '\\');
    }

    private static Field<String> lower(Field<?> field) {
        return DSL.lower(field.cast(String.class));
    }

    private static List<String> lowered(List<?> values) {
        return values.stream().map(value -> value.toString().toLowerCase(Locale.ROOT)).toList();
    }

    static Function<Field<?>, Condition> test(Operator operator, List<?> values) {
        return field -> apply(field, operator, values);
    }
}
