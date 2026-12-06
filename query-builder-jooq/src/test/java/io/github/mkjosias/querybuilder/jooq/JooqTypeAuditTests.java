package io.github.mkjosias.querybuilder.jooq;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.error.UrlQueryException;
import io.github.mkjosias.querybuilder.jpa.audit.AuditScalar;
import io.github.mkjosias.querybuilder.jpa.audit.ScalarAuditCases;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.scenarios.Backend;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SortField;
import org.jooq.Table;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class JooqTypeAuditTests extends JooqTestBase {

    private record Finding(String column, String check, String verdict, String detail) {}

    private final List<Finding> findings = new ArrayList<>();

    @BeforeAll
    static void insert() {
        EntityManager entityManager = Database.entityManager();
        entityManager.getTransaction().begin();
        ScalarAuditCases.rows().forEach(entityManager::persist);
        entityManager.getTransaction().commit();
        entityManager.close();
    }

    @AfterAll
    static void delete() {
        EntityManager entityManager = Database.entityManager();
        entityManager.getTransaction().begin();
        entityManager.createQuery("delete from " + AuditScalar.class.getName()).executeUpdate();
        entityManager.getTransaction().commit();
        entityManager.close();
    }

    @SuppressWarnings("unchecked")
    private static Table<Record> scalar() {
        return (Table<Record>) table("audit_scalar");
    }

    private static Object normalize(Object value) {
        if (value instanceof byte[] bytes) {
            return Arrays.toString(bytes);
        }
        if (value instanceof Object[] array) {
            return Arrays.toString(array);
        }
        return value == null ? null : Backend.normalize(value);
    }

    private static String url(Object value) {
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().toString();
        }
        return String.valueOf(value);
    }

    private List<Object> expected(Condition condition, SortField<?>... order) {
        Table<Record> table = scalar();
        return new ArrayList<>(DSL_CONTEXT.select(table.field("id")).from(table).where(condition)
                .orderBy(order.length == 0 ? new SortField<?>[] {table.field("id").asc()} : order).fetch(0));
    }

    private void check(String column, String check, Supplier<Object> found, Supplier<Object> wanted) {
        Object actual;
        try {
            actual = found.get();
        } catch (UrlQueryException e) {
            findings.add(new Finding(column, check, "REFUSED_IN_URL", e.status() + " " + e.getMessage()));
            return;
        } catch (RuntimeException e) {
            findings.add(new Finding(column, check, "CRASH", e.getClass().getSimpleName() + ": " + e.getMessage()));
            return;
        }
        Object expected = wanted.get();
        findings.add(new Finding(column, check, Objects.equals(actual, expected) ? "RIGHT" : "WRONG",
                "expected " + expected + ", got " + actual));
    }

    private UrlQueryDeclaration<Record> declare(String column, String check, Supplier<UrlQueryDeclaration<Record>> declaration) {
        try {
            return declaration.get();
        } catch (RuntimeException e) {
            findings.add(new Finding(column, check, "REFUSED_AT_STARTUP", e.getClass().getSimpleName() + ": " + e.getMessage()));
            return null;
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyColumnTypeGivesWhatTheSameJooqQueryGivesOrIsRefusedAtStartup() {
        Table<Record> table = scalar();
        Record two = DSL_CONTEXT.selectFrom(table).where(table.field("id", Integer.class).eq(2)).fetchOne();
        for (Field<?> column : table.fields()) {
            String name = column.getName();
            if (name.equals("id")) {
                continue;
            }
            Field<Object> field = (Field<Object>) column;
            UrlQueryDeclaration<Record> sort = declare(name, "sort declared", () -> UrlQuery.of(Jooq.model(table)).sortables(bind("x", name)).build());
            if (sort != null) {
                check(name, "sort=x", () -> ids(sort, "sort", "x"), () -> expected(org.jooq.impl.DSL.noCondition(),
                        field.asc().nullsLast(), table.field("id").asc()));
                check(name, "sort=-x", () -> ids(sort, "sort", "-x"), () -> expected(org.jooq.impl.DSL.noCondition(),
                        field.desc().nullsLast(), table.field("id").asc()));
            }
            UrlQueryDeclaration<Record> fields = declare(name, "fields declared", () -> UrlQuery.of(Jooq.model(table)).selectables(bind("x", name)).build());
            if (fields != null) {
                check(name, "fields=x", () -> {
                    ParsedQuery<Record> query = fields.read(parameters("fields", "x"));
                    Map<Object, Object> values = new HashMap<>();
                    DSL_CONTEXT.select(table.field("id")).select(Translator.of(query).selections()).from(table).fetch()
                            .forEach(row -> values.put(row.get(0), normalize(row.get("x"))));
                    return values;
                }, () -> {
                    Map<Object, Object> values = new HashMap<>();
                    DSL_CONTEXT.select(table.field("id"), field).from(table).fetch()
                            .forEach(row -> values.put(row.get(0), normalize(row.get(1))));
                    return values;
                });
            }
            UrlQueryDeclaration<Record> filter = declare(name, "filter declared", () -> UrlQuery.of(Jooq.model(table)).filterables(bind("x", name)).build());
            if (filter != null && two.get(name) != null) {
                Object value = two.get(name);
                check(name, "filter[x]=" + url(value), () -> ids(filter, "filter[x]", url(value)), () -> expected(field.eq(value)));
                check(name, "filter[x][gt]=" + url(value), () -> ids(filter, "filter[x][gt]", url(value)), () -> expected(field.gt(value)));
                check(name, "filter[x][null]=true", () -> ids(filter, "filter[x][null]", "true"), () -> expected(field.isNull()));
            }
        }
        findings.forEach(finding -> System.out.println("AUDIT|" + (Database.MYSQL ? "mysql" : "postgres") + "|JooqTypeAuditTests|"
                + finding.column() + "|" + finding.check() + "|" + finding.verdict() + "|" + finding.detail().replace('\n', ' ')));
        assertThat(findings.stream().filter(finding -> finding.verdict().equals("WRONG") || finding.verdict().equals("CRASH")).toList())
                .isEmpty();
    }
}
