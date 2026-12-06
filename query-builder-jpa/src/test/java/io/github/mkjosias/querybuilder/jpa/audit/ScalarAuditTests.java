package io.github.mkjosias.querybuilder.jpa.audit;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.audit.ScalarAuditCases.CASES;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.audit.ScalarAuditCases.Case;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class ScalarAuditTests extends AuditBase {

    @Override
    void persistData() {
        ScalarAuditCases.rows().forEach(this::persist);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compare(Comparable left, Comparable right) {
        return left.compareTo(right);
    }

    private static List<Object> where(Case current, Predicate<Comparable<?>> test) {
        List<Object> ids = new ArrayList<>();
        for (int id = 1; id <= 4; id++) {
            if (test.test(current.keyOf(id))) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static List<Object> sorted(Case current, boolean descending) {
        Comparator<Integer> byKey = (left, right) -> compare(current.keyOf(left), current.keyOf(right));
        Comparator<Integer> withDirection = descending ? byKey.reversed() : byKey;
        List<Integer> ids = new ArrayList<>(List.of(1, 2, 3, 4));
        ids.sort((left, right) -> {
            Comparable<?> a = current.keyOf(left);
            Comparable<?> b = current.keyOf(right);
            if (a == null || b == null) {
                return a == null && b == null ? Integer.compare(left, right) : a == null ? 1 : -1;
            }
            int result = withDirection.compare(left, right);
            return result != 0 ? result : Integer.compare(left, right);
        });
        return new ArrayList<>(ids);
    }

    @Test
    void everyBasicTypeIsFilteredSortedAndSelectedRightOrRefusedAtStartup() {
        for (Case current : CASES) {
            audit(current);
        }
        assertNoDefect();
    }

    private void sameAsHibernate(String subject) {
        UrlQueryDeclaration<AuditScalar> declaration = declare(subject, "declared", () -> UrlQuery.of(Jpa.model(AuditScalar.class))
                .filterables(bind("x", subject))
                .sortables(bind("x", subject))
                .build());
        List<Object> equal = new ArrayList<>(entityManager.createQuery(
                "select s.id from AuditScalar s where s." + subject + " = :value", Integer.class)
                .setParameter("value", "beta").getResultList());
        List<Object> ordered = new ArrayList<>(entityManager.createQuery(
                "select s.id from AuditScalar s order by s." + subject + " asc nulls last, s.id", Integer.class)
                .getResultList());
        expectIds(subject, declaration, AuditScalar.class, false, equal, "filter[x]", "beta");
        expectIds(subject, declaration, AuditScalar.class, true, ordered, "sort", "x");
    }

    private void audit(Case current) {
        String subject = current.attribute();
        if (subject.equals("longText")) {
            sameAsHibernate(subject);
        } else {
            auditComparisons(current);
        }
        UrlQueryDeclaration<AuditScalar> fields = declare(subject, "fields declared", () ->
                UrlQuery.of(Jpa.model(AuditScalar.class)).selectables(bind("x", current.attribute())).build());
        Map<Object, Map<String, Object>> expected = new HashMap<>();
        for (int id = 1; id <= 4; id++) {
            AuditScalar loaded = entityManager.find(AuditScalar.class, id);
            Map<String, Object> values = new HashMap<>();
            values.put("x", ScalarAuditCases.get(loaded, current.attribute()));
            expected.put(id, values);
        }
        entityManager.clear();
        expectTuples(subject, fields, AuditScalar.class, false, expected, "fields", "x");
    }

    private void auditComparisons(Case current) {
        String subject = current.attribute();
        UrlQueryDeclaration<AuditScalar> filter = declare(subject, "filter declared", () ->
                UrlQuery.of(Jpa.model(AuditScalar.class)).filterables(bind("x", current.attribute())).build());
        Comparable<?> two = current.keyOf(2);
        String twoUrl = current.urlOf(2);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && compare(key, two) == 0), "filter[x]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key == null || compare(key, two) != 0), "filter[x][ne]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && (compare(key, current.keyOf(1)) == 0 || compare(key, current.keyOf(3)) == 0)),
                "filter[x][in]", current.urlOf(1) + "," + current.urlOf(3));
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && compare(key, two) > 0), "filter[x][gt]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && compare(key, two) >= 0), "filter[x][gte]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && compare(key, two) < 0), "filter[x][lt]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && compare(key, two) <= 0), "filter[x][lte]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && compare(key, current.keyOf(1)) >= 0 && compare(key, two) <= 0),
                "filter[x][between]", current.urlOf(1) + "," + twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                where(current, key -> key != null && compare(key, two) == 0), "filter[x][some]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false, where(current, key -> key == null), "filter[x][null]", "true");
        expectIds(subject, filter, AuditScalar.class, false, where(current, key -> key != null), "filter[x][null]", "false");
        String part = twoUrl.length() > 2 ? twoUrl.substring(1, twoUrl.length() - 1) : twoUrl;
        expectIds(subject, filter, AuditScalar.class, false,
                textMatches(current, value -> value.contains(part.toLowerCase())), "filter[x][contains]", part);
        expectIds(subject, filter, AuditScalar.class, false,
                textMatches(current, value -> value.startsWith(twoUrl.toLowerCase())), "filter[x][starts]", twoUrl);
        expectIds(subject, filter, AuditScalar.class, false,
                textMatches(current, value -> value.endsWith(twoUrl.toLowerCase())), "filter[x][ends]", twoUrl);

        UrlQueryDeclaration<AuditScalar> sort = declare(subject, "sort declared", () ->
                UrlQuery.of(Jpa.model(AuditScalar.class)).sortables(bind("x", current.attribute())).build());
        expectIds(subject, sort, AuditScalar.class, true, sorted(current, false), "sort", "x");
        expectIds(subject, sort, AuditScalar.class, true, sorted(current, true), "sort", "-x");
    }

    private static List<Object> textMatches(Case current, Predicate<String> test) {
        List<Object> ids = new ArrayList<>();
        for (int id = 1; id <= 3; id++) {
            if (test.test(current.urlOf(id).toLowerCase())) {
                ids.add(id);
            }
        }
        return ids;
    }
}
