package io.github.josiasmk.querybuilder.jpa.audit;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MiscAuditTests extends AuditBase {

    @Override
    void persistData() {
        AuditBadge b1 = new AuditBadge(11, "b1");
        AuditBadge b2 = new AuditBadge(12, "b2");
        AuditMisc.AuditFrozen f1 = new AuditMisc.AuditFrozen(1, "old");
        AuditMisc.AuditFrozen f2 = new AuditMisc.AuditFrozen(2, "older");
        persist(b1, b2, f1, f2,
                new AuditMisc(1, "AB", OffsetDateTime.parse("2026-01-01T10:00+01:00"), 11,
                        new AuditMisc.Range(1, 5), f1),
                new AuditMisc(2, "CD", OffsetDateTime.parse("2026-01-01T12:00+02:00"), 12,
                        new AuditMisc.ClosedRange(2, 6, 2), f2),
                new AuditMisc(3, "EF", OffsetDateTime.parse("2026-01-01T14:00+03:00"), null, null, null));
    }

    private <T> QueryDeclaration<AuditMisc, ?> declared(String subject, String attribute) {
        return declare(subject, "declared", () -> QueryDeclaration.of(Jpa.model(AuditMisc.class))
                .filterables(bind("x", attribute))
                .sortables(bind("x", attribute))
                .build());
    }

    @Test
    void theRemainingMappingsAreReadRightOrRefusedAtStartup() {
        QueryDeclaration<AuditMisc, ?> version = declared("@Version", "version");
        expectIds("@Version", version, AuditMisc.class, false, List.of(1, 2, 3), "filter[x]", "0");
        expectIds("@Version", version, AuditMisc.class, true, List.of(1, 2, 3), "sort", "x");

        QueryDeclaration<AuditMisc, ?> code = declared("@ColumnTransformer", "code");
        expectIds("@ColumnTransformer", code, AuditMisc.class, false, List.of(1), "filter[x]", "AB");
        expectIds("@ColumnTransformer", code, AuditMisc.class, false, List.of(2), "filter[x][contains]", "c");
        expectIds("@ColumnTransformer", code, AuditMisc.class, true, List.of(3, 2, 1), "sort", "-x");

        QueryDeclaration<AuditMisc, ?> stamp = declared("@TimeZoneStorage", "stamp");
        expectIds("@TimeZoneStorage", stamp, AuditMisc.class, false, List.of(2), "filter[x]", "2026-01-01T12:00+02:00");
        List<Object> afterTen = new java.util.ArrayList<>(entityManager.createQuery(
                "select m.id from AuditMisc m where m.stamp > :value", Integer.class)
                .setParameter("value", OffsetDateTime.parse("2026-01-01T10:00:00Z")).getResultList());
        expectIds("@TimeZoneStorage", stamp, AuditMisc.class, false, afterTen, "filter[x][gt]", "2026-01-01T10:00:00Z");
        expectIds("@TimeZoneStorage", stamp, AuditMisc.class, true, List.of(3, 2, 1), "sort", "-x");
        QueryDeclaration<AuditMisc, ?> stampField = declare("@TimeZoneStorage", "fields declared", () ->
                QueryDeclaration.of(Jpa.model(AuditMisc.class)).selectables(bind("x", "stamp")).build());
        Map<Object, Map<String, Object>> stamps = new HashMap<>();
        for (int id = 1; id <= 3; id++) {
            Map<String, Object> row = new HashMap<>();
            row.put("x", entityManager.find(AuditMisc.class, id).stamp);
            stamps.put(id, row);
        }
        entityManager.clear();
        expectTuples("@TimeZoneStorage", stampField, AuditMisc.class, false, stamps, "fields", "x");

        for (String lob : List.of("clobValue", "blobValue")) {
            QueryDeclaration<AuditMisc, ?> filter = declare(lob, "filter declared", () ->
                    QueryDeclaration.of(Jpa.model(AuditMisc.class)).filterables(bind("x", lob)).build());
            expectIds(lob, filter, AuditMisc.class, false, List.of(1, 2, 3), "filter[x][null]", "true");
            QueryDeclaration<AuditMisc, ?> sort = declare(lob, "sort declared", () ->
                    QueryDeclaration.of(Jpa.model(AuditMisc.class)).sortables(bind("x", lob)).build());
            expectIds(lob, sort, AuditMisc.class, true, List.of(1, 2, 3), "sort", "x");
        }

        QueryDeclaration<AuditMisc, ?> badge = declare("@JoinFormula", "declared", () -> QueryDeclaration.of(Jpa.model(AuditMisc.class))
                .filterables(bind("x", "badge.code"))
                .sortables(bind("x", "badge.code"))
                .includables(bind("badge"))
                .build());
        expectIds("@JoinFormula", badge, AuditMisc.class, false, List.of(2), "filter[x]", "b2");
        expectIds("@JoinFormula", badge, AuditMisc.class, false, List.of(3), "filter[x][null]", "true");
        expectIds("@JoinFormula", badge, AuditMisc.class, true, List.of(2, 1, 3), "sort", "-x");
        expectEntities("@JoinFormula", badge, AuditMisc.class, found -> {
            Map<Integer, String> loaded = new HashMap<>();
            found.forEach(misc -> loaded.put(misc.id, misc.badge == null ? null : misc.badge.code));
            Map<Integer, String> expected = new HashMap<>();
            expected.put(1, "b1");
            expected.put(2, "b2");
            expected.put(3, null);
            return loaded.equals(expected) ? null : "expected " + expected + ", got " + loaded;
        }, "include", "badge");

        QueryDeclaration<AuditMisc, ?> range = declared("embeddable inheritance", "range.low");
        expectIds("embeddable inheritance", range, AuditMisc.class, false, List.of(2), "filter[x]", "2");
        expectIds("embeddable inheritance", range, AuditMisc.class, true, List.of(2, 1, 3), "sort", "-x");
        QueryDeclaration<AuditMisc, ?> step = declared("embeddable inheritance", "range.step");
        expectIds("embeddable inheritance", step, AuditMisc.class, false, List.of(2), "filter[x]", "2");

        QueryDeclaration<AuditMisc, ?> frozen = declare("@Immutable", "declared", () -> QueryDeclaration.of(Jpa.model(AuditMisc.class))
                .filterables(bind("x", "frozen.label"))
                .includables(bind("frozen"))
                .build());
        expectIds("@Immutable", frozen, AuditMisc.class, false, List.of(2), "filter[x]", "older");
        expectIds("@Immutable", frozen, AuditMisc.class, false, List.of(1, 2, 3), "include", "frozen");
        assertNoDefect();
    }
}
