package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryParts;
import io.github.josiasmk.querybuilder.path.Kind;
import io.github.josiasmk.querybuilder.path.PathModel;
import io.github.josiasmk.querybuilder.path.ResolvedPath;
import io.github.josiasmk.querybuilder.path.Segment;
import io.github.josiasmk.querybuilder.path.TypedPathModel;
import org.jooq.Record;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jooq.Field;
import org.jooq.ForeignKey;
import org.jooq.Table;

public final class JooqPathModel<R extends Record> implements TypedPathModel<R, Query<R>> {

    private final Table<R> table;
    private final List<Table<?>> tables;

    public JooqPathModel(Table<R> table, List<? extends Table<?>> tables) {
        this.table = Objects.requireNonNull(table, "table");
        this.tables = List.copyOf(tables);
    }

    public Table<R> table() {
        return table;
    }

    @Override
    public Class<? extends BaseQuery> queryType() {
        return Query.class;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <X> BaseQuery<X> query(QueryParts<X> parts) {
        return (BaseQuery<X>) new Query<>((QueryParts<R>) parts);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<R> type() {
        return (Class<R>) table.getRecordType();
    }

    @Override
    public String declarationName() {
        return table.getName();
    }

    @Override
    public ResolvedPath resolve(String dotPath) {
        List<Segment> segments = new ArrayList<>();
        List<String> names = new ArrayList<>();
        Table<?> current = table;
        String[] parts = dotPath.split("\\.");
        for (int i = 0; i < parts.length; i++) {
            Step step = step(current, parts[i]);
            if (step == null) {
                throw new IllegalArgumentException("No property '" + parts[i] + "' found for table '" + current.getName() + "'");
            }
            if (step.kind() == Kind.VALUE && i < parts.length - 1) {
                throw new IllegalArgumentException("No property '" + parts[i + 1] + "' found for column '" + step.name() + "'");
            }
            segments.add(new Segment(step.name(), step.kind(), step.valueType()));
            names.add(step.name());
            current = step.target();
        }
        return new ResolvedPath(String.join(".", names), segments);
    }

    @Override
    public PathModel at(ResolvedPath relation) {
        Table<?> current = table;
        for (Segment segment : relation.segments()) {
            current = step(current, segment.name()).target();
        }
        return new JooqPathModel<>(current, tables);
    }

    Step step(Table<?> from, String name) {
        String wanted = normalize(name);
        for (Field<?> field : from.fields()) {
            if (normalize(field.getName()).equals(wanted)) {
                return new Step(field.getName(), Kind.VALUE, field.getType(), from, null, null);
            }
        }
        for (ForeignKey<?, ?> key : from.getReferences()) {
            if (key.getFields().size() == 1 && normalize(relationName(key.getFields().get(0).getName())).equals(wanted)) {
                Table<?> target = key.getKey().getTable();
                return new Step(relationName(key.getFields().get(0).getName()), Kind.ONE, target.getRecordType(), target, key, null);
            }
        }
        for (Table<?> child : tables) {
            if (!normalize(child.getName()).equals(wanted)) {
                continue;
            }
            for (ForeignKey<?, ?> key : child.getReferences()) {
                if (key.getKey().getTable().getName().equals(from.getName())) {
                    return new Step(child.getName(), Kind.MANY, child.getRecordType(), child, null, key);
                }
            }
        }
        return null;
    }

    static String relationName(String column) {
        return column.toLowerCase(Locale.ROOT).endsWith("_id") ? column.substring(0, column.length() - 3) : column;
    }

    static String normalize(String name) {
        return name.replace("_", "").toLowerCase(Locale.ROOT);
    }

    record Step(String name, Kind kind, Class<?> valueType, Table<?> target, ForeignKey<?, ?> toOne, ForeignKey<?, ?> toMany) {}
}
