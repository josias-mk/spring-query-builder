package io.github.mkjosias.querybuilder.jpa.audit;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.error.UrlQueryException;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.data.domain.PageRequest;

abstract class AuditBase extends IntegrationTestBase {

    enum Verdict { RIGHT, REFUSED_AT_STARTUP, REFUSED_IN_URL, WRONG, CRASH }

    record Finding(String subject, String check, Verdict verdict, String detail) {

        boolean defect() {
            return verdict == Verdict.WRONG || verdict == Verdict.CRASH;
        }
    }

    private final List<Finding> findings = new ArrayList<>();

    @BeforeEach
    void beginData() {
        entityManager.getTransaction().begin();
        persistData();
        entityManager.flush();
        entityManager.clear();
    }

    @AfterEach
    void rollbackData() {
        if (entityManager.getTransaction().isActive()) {
            entityManager.getTransaction().rollback();
        }
        findings.forEach(finding -> System.out.println("AUDIT|" + (Database.MYSQL ? "mysql" : "postgres") + "|"
                + getClass().getSimpleName() + "|" + finding.subject() + "|" + finding.check() + "|" + finding.verdict()
                + "|" + finding.detail().replace('\n', ' ')));
    }

    abstract void persistData();

    void persist(Object... entities) {
        for (Object entity : entities) {
            entityManager.persist(entity);
        }
    }

    void record(String subject, String check, Verdict verdict, String detail) {
        findings.add(new Finding(subject, check, verdict, detail));
    }

    void assertNoDefect() {
        assertThat(findings.stream().filter(Finding::defect).toList()).isEmpty();
    }

    <T> UrlQueryDeclaration<T> declare(String subject, String check, Supplier<UrlQueryDeclaration<T>> declaration) {
        try {
            UrlQueryDeclaration<T> built = declaration.get();
            Jpa.validate(built, entityManager.getMetamodel());
            return built;
        } catch (RuntimeException e) {
            record(subject, check, Verdict.REFUSED_AT_STARTUP, describe(e));
            return null;
        }
    }

    private static String describe(Throwable e) {
        return e.getClass().getSimpleName() + ": " + Objects.toString(e.getMessage(), "");
    }

    private Object idOf(Object entity) {
        return entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
    }

    private static Map<String, List<String>> parameters(String... keysAndValues) {
        Map<String, List<String>> parameters = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            parameters.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return parameters;
    }

    private static String url(String... keysAndValues) {
        List<String> pairs = new ArrayList<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            pairs.add(keysAndValues[i] + "=" + keysAndValues[i + 1]);
        }
        return String.join("&", pairs);
    }

    <T> List<Object> ids(UrlQueryDeclaration<T> declaration, Class<T> type, String... keysAndValues) {
        ParsedQuery<T> query = declaration.read(parameters(keysAndValues));
        List<T> found = repository(type).findAll(Translator.of(query).filters(), Translator.of(query).sort());
        entityManager.clear();
        return found.stream().map(this::idOf).toList();
    }

    <T> void expectIds(String subject, UrlQueryDeclaration<T> declaration, Class<T> type, boolean ordered, List<?> expected,
            String... keysAndValues) {
        String check = url(keysAndValues);
        if (declaration == null) {
            return;
        }
        try {
            List<Object> found = ids(declaration, type, keysAndValues);
            List<Object> compared = ordered ? found : found.stream().sorted(AuditBase::compareIds).toList();
            List<Object> wanted = ordered ? List.copyOf(expected) : expected.stream().map(Object.class::cast).sorted(AuditBase::compareIds).toList();
            record(subject, check, compared.equals(wanted) ? Verdict.RIGHT : Verdict.WRONG,
                    "expected " + wanted + ", got " + compared);
        } catch (UrlQueryException e) {
            record(subject, check, Verdict.REFUSED_IN_URL, e.status() + " " + e.getMessage());
        } catch (RuntimeException | AssertionError e) {
            rollbackAfterFailure();
            record(subject, check, Verdict.CRASH, describe(rootCause(e)));
        }
    }

    <T> void expectRefusedInUrl(String subject, UrlQueryDeclaration<T> declaration, Class<T> type, String... keysAndValues) {
        String check = url(keysAndValues);
        if (declaration == null) {
            return;
        }
        try {
            List<Object> found = ids(declaration, type, keysAndValues);
            record(subject, check, Verdict.WRONG, "expected a 400 or 422, got " + found);
        } catch (UrlQueryException e) {
            record(subject, check, Verdict.REFUSED_IN_URL, e.status() + " " + e.getMessage());
        } catch (RuntimeException | AssertionError e) {
            rollbackAfterFailure();
            record(subject, check, Verdict.CRASH, describe(rootCause(e)));
        }
    }

    <T> void expectPage(String subject, UrlQueryDeclaration<T> declaration, Class<T> type, int page, int size, List<?> expected,
            String... keysAndValues) {
        String check = url(keysAndValues) + " page " + page + " size " + size;
        if (declaration == null) {
            return;
        }
        try {
            ParsedQuery<T> query = declaration.read(parameters(keysAndValues));
            List<Object> found = repository(type).findAll(Translator.of(query).filters(), PageRequest.of(page, size, Translator.of(query).sort()))
                    .getContent().stream().map(this::idOf).toList();
            entityManager.clear();
            record(subject, check, found.equals(expected) ? Verdict.RIGHT : Verdict.WRONG,
                    "expected " + expected + ", got " + found);
        } catch (UrlQueryException e) {
            record(subject, check, Verdict.REFUSED_IN_URL, e.status() + " " + e.getMessage());
        } catch (RuntimeException | AssertionError e) {
            rollbackAfterFailure();
            record(subject, check, Verdict.CRASH, describe(rootCause(e)));
        }
    }

    interface Inspection<T> {
        String check(List<T> found);
    }

    <T> void expectEntities(String subject, UrlQueryDeclaration<T> declaration, Class<T> type, Inspection<T> inspection,
            String... keysAndValues) {
        String check = url(keysAndValues);
        if (declaration == null) {
            return;
        }
        try {
            ParsedQuery<T> query = declaration.read(parameters(keysAndValues));
            List<T> found = repository(type).findAll(Translator.of(query).filters(), Translator.of(query).sort());
            String problem = inspection.check(found);
            entityManager.clear();
            record(subject, check, problem == null ? Verdict.RIGHT : Verdict.WRONG, problem == null ? "" : problem);
        } catch (UrlQueryException e) {
            record(subject, check, Verdict.REFUSED_IN_URL, e.status() + " " + e.getMessage());
        } catch (RuntimeException | AssertionError e) {
            rollbackAfterFailure();
            record(subject, check, Verdict.CRASH, describe(rootCause(e)));
        }
    }

    <T> void expectTuples(String subject, UrlQueryDeclaration<T> declaration, Class<T> type, boolean computed,
            Map<Object, Map<String, Object>> expected, String... keysAndValues) {
        String check = url(keysAndValues);
        if (declaration == null) {
            return;
        }
        try {
            ParsedQuery<T> query = declaration.read(parameters(keysAndValues));
            CriteriaBuilder cb = entityManager.getCriteriaBuilder();
            CriteriaQuery<Tuple> cq = cb.createTupleQuery();
            Root<T> root = cq.from(type);
            List<Selection<?>> selections = new ArrayList<>();
            selections.add(root.get(idName(type)).alias("__id"));
            selections.addAll(computed ? Translator.of(query).computedSelections(root, cq, cb) : Translator.of(query).selections(root));
            cq.select(cb.tuple(selections)).where(Translator.of(query).filters().toPredicate(root, cq, cb));
            List<Tuple> rows = entityManager.createQuery(cq).getResultList();
            Map<Object, Map<String, Object>> found = new HashMap<>();
            for (Tuple row : rows) {
                Map<String, Object> values = new HashMap<>();
                row.getElements().stream()
                        .filter(element -> !"__id".equals(element.getAlias()))
                        .forEach(element -> values.put(element.getAlias(), normalize(row.get(element.getAlias()))));
                found.put(row.get("__id"), values);
            }
            Map<Object, Map<String, Object>> wanted = new HashMap<>();
            expected.forEach((id, values) -> {
                Map<String, Object> normalized = new HashMap<>();
                values.forEach((name, value) -> normalized.put(name, normalize(value)));
                wanted.put(id, normalized);
            });
            record(subject, check, found.equals(wanted) ? Verdict.RIGHT : Verdict.WRONG, "expected " + wanted + ", got " + found);
        } catch (UrlQueryException e) {
            record(subject, check, Verdict.REFUSED_IN_URL, e.status() + " " + e.getMessage());
        } catch (RuntimeException | AssertionError e) {
            rollbackAfterFailure();
            record(subject, check, Verdict.CRASH, describe(rootCause(e)));
        }
    }

    private String idName(Class<?> type) {
        return entityManager.getMetamodel().entity(type).getId(
                entityManager.getMetamodel().entity(type).getIdType().getJavaType()).getName();
    }

    static Object normalize(Object value) {
        if (value instanceof java.math.BigDecimal decimal) {
            return decimal.stripTrailingZeros().toPlainString();
        }
        if (value instanceof Number number && !(value instanceof java.math.BigInteger)) {
            return Double.valueOf(number.doubleValue());
        }
        if (value instanceof byte[] bytes) {
            return java.util.Arrays.toString(bytes);
        }
        if (value instanceof char[] chars) {
            return String.valueOf(chars);
        }
        if (value instanceof Object[] array) {
            return List.of(array);
        }
        return value;
    }

    private void rollbackAfterFailure() {
        if (entityManager.getTransaction().isActive()) {
            entityManager.getTransaction().rollback();
        }
        entityManager.clear();
        entityManager.getTransaction().begin();
        persistData();
        entityManager.flush();
        entityManager.clear();
    }

    private static Throwable rootCause(Throwable e) {
        Throwable current = e;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current == e ? e : new RuntimeException(e.getClass().getSimpleName() + " caused by "
                + current.getClass().getSimpleName() + ": " + current.getMessage());
    }

    @SuppressWarnings("unchecked")
    static <T> List<T> listOf(Object... values) {
        return (List<T>) List.of(values);
    }

    @SuppressWarnings("unchecked")
    static int compareIds(Object left, Object right) {
        if (left instanceof Comparable<?> comparable && left.getClass().equals(right.getClass())) {
            return ((Comparable<Object>) comparable).compareTo(right);
        }
        return String.valueOf(left).compareTo(String.valueOf(right));
    }
}
