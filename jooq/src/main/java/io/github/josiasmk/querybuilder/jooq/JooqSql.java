package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.path.Kind;
import io.github.josiasmk.querybuilder.path.ResolvedPath;
import io.github.josiasmk.querybuilder.path.Segment;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.ForeignKey;
import org.jooq.Table;
import org.jooq.impl.DSL;

final class JooqSql {

    record Hop(Table<?> table, Condition link) {}

    private final JooqPathModel<?> model;
    private final AtomicInteger aliases = new AtomicInteger();
    private final Map<Table<?>, Table<?>> originals = new IdentityHashMap<>();

    JooqSql(JooqPathModel<?> model) {
        this.model = model;
    }

    JooqPathModel<?> model() {
        return model;
    }

    Hop hop(Table<?> from, Segment segment) {
        JooqPathModel.Step step = model.step(unaliased(from), segment.name());
        Table<?> alias = step.target().as("q" + aliases.incrementAndGet());
        originals.put(alias, step.target());
        ForeignKey<?, ?> key = step.toOne() != null ? step.toOne() : step.toMany();
        List<Condition> pairs = new ArrayList<>();
        for (int i = 0; i < key.getFields().size(); i++) {
            String foreign = key.getFields().get(i).getName();
            String referenced = key.getKey().getFields().get(i).getName();
            pairs.add(step.toOne() != null
                    ? equal(alias.field(referenced), from.field(foreign))
                    : equal(alias.field(foreign), from.field(referenced)));
        }
        return new Hop(alias, DSL.and(pairs));
    }

    @SuppressWarnings("unchecked")
    private static Condition equal(Field<?> left, Field<?> right) {
        return ((Field<Object>) left).eq((Field<Object>) right);
    }

    Table<?> unaliased(Table<?> table) {
        return originals.getOrDefault(table, table);
    }

    Field<?> value(Table<?> from, ResolvedPath path, int index) {
        Segment segment = path.segments().get(index);
        if (segment.kind() == Kind.VALUE) {
            Field<?> field = from.field(segment.name());
            if (field == null) {
                throw new IllegalStateException("no column '" + segment.name() + "' in table '" + from.getName() + "'");
            }
            return field;
        }
        if (segment.kind() != Kind.ONE) {
            throw new IllegalStateException("'" + path.dotPath() + "' goes through a relation to several rows");
        }
        Hop hop = hop(from, segment);
        Field<?> inner = value(hop.table(), path, index + 1);
        return DSL.field(DSL.select(inner).from(hop.table()).where(hop.link()));
    }

    Condition onRow(Table<?> from, ResolvedPath path, int index, Function<Field<?>, Condition> test, boolean emptiness) {
        Segment segment = path.segments().get(index);
        boolean last = index == path.segments().size() - 1;
        if (segment.kind() == Kind.VALUE || segment.kind() == Kind.EMBEDDED) {
            return test.apply(from.field(segment.name()));
        }
        if (last && emptiness) {
            Hop hop = hop(from, segment);
            return DSL.exists(DSL.selectOne().from(hop.table()).where(hop.link()));
        }
        if (segment.kind() == Kind.ONE && !crossesAListFrom(path, index)) {
            return test.apply(value(from, path, index));
        }
        Hop hop = hop(from, segment);
        return DSL.exists(DSL.selectOne().from(hop.table()).where(hop.link()).and(onRow(hop.table(), path, index + 1, test, emptiness)));
    }

    static boolean crossesAListFrom(ResolvedPath path, int index) {
        return path.segments().subList(index, path.segments().size()).stream().anyMatch(segment -> segment.kind().isList());
    }

    static int firstList(ResolvedPath path) {
        for (int i = 0; i < path.segments().size(); i++) {
            if (path.segments().get(i).kind().isList()) {
                return i;
            }
        }
        return -1;
    }
}
