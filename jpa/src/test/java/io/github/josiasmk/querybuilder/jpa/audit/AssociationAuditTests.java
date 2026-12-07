package io.github.josiasmk.querybuilder.jpa.audit;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;

class AssociationAuditTests extends AuditBase {

    @Override
    void persistData() {
        AuditBadge b1 = new AuditBadge(1, "b1");
        AuditBadge b2 = new AuditBadge(2, "b2");
        AuditBadge b3 = new AuditBadge(3, "b3");
        AuditNote n1 = new AuditNote(1, "hello");
        AuditNote n2 = new AuditNote(2, "world");
        AuditNote n3 = new AuditNote(3, "hello");
        AuditOwner ann = new AuditOwner(1, "ann");
        ann.badge = b1;
        ann.notes.addAll(List.of(n1, n2));
        ann.ghost = b1;
        ann.target = b2;
        AuditOwner bob = new AuditOwner(2, "bob");
        bob.badge = b2;
        bob.notes.add(n3);
        bob.target = n1;
        AuditOwner cid = new AuditOwner(3, "cid");
        AuditOwner dan = new AuditOwner(4, "dan");
        persist(b1, b2, b3, n1, n2, n3, ann, bob, cid, dan,
                new AuditProfile(ann, "alpha bio"), new AuditProfile(bob, "beta bio"),
                new AuditItem(1, "k1", "pen", ann), new AuditItem(2, "k2", "cup", ann), new AuditItem(3, "k3", "pen", bob),
                new AuditPair(1, 1, "c"), new AuditPair(1, 2, "a"), new AuditPair(2, 1, "b"), new AuditPair(2, 2, "a"));
        entityManager.flush();
        entityManager.createNativeQuery("update audit_owner set ghost_id = 999 where id = 3").executeUpdate();
    }

    private static Map<Object, Map<String, Object>> perRow(String name, Object... values) {
        Map<Object, Map<String, Object>> rows = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            Map<String, Object> row = new HashMap<>();
            row.put(name, values[i]);
            rows.put(i + 1, row);
        }
        return rows;
    }

    private <V> AuditBase.Inspection<AuditOwner> loaded(Function<AuditOwner, V> read, Map<Integer, V> expected) {
        return found -> {
            Map<Integer, V> values = new HashMap<>();
            found.forEach(owner -> values.put(owner.id, read.apply(owner)));
            return values.equals(expected) ? null : "expected " + expected + ", got " + values;
        };
    }

    private static Map<Integer, Object> byId(Object... values) {
        Map<Integer, Object> map = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            map.put(i + 1, values[i]);
        }
        return map;
    }

    @Test
    void everyKindOfRelationIsReadRightOrRefusedAtStartup() {
        auditToOne("profile", "bio", owner -> owner.profile == null ? null : owner.profile.bio,
                "beta bio", List.of(2, 1, 3, 4), byId("alpha bio", "beta bio", null, null));
        auditToOne("badge", "code", owner -> owner.badge == null ? null : owner.badge.code,
                "b2", List.of(2, 1, 3, 4), byId("b1", "b2", null, null));

        QueryDeclaration<AuditOwner, ?> notes = declare("notes", "declared", () -> QueryDeclaration.of(Jpa.model(AuditOwner.class))
                .filterables(bind("x", "notes.body"))
                .includables(bind("notes"), includable.count("n", "notes"))
                .build());
        expectIds("notes", notes, AuditOwner.class, false, List.of(1, 2), "filter[x][some]", "hello");
        expectIds("notes", notes, AuditOwner.class, false, List.of(3, 4), "filter[x][none]", "hello");
        expectIds("notes", notes, AuditOwner.class, false, List.of(2, 3, 4), "filter[x][every]", "hello");
        expectEntities("notes", notes, AuditOwner.class, loaded(owner -> (Object) owner.notes.stream().map(note -> note.body).sorted().toList(),
                byId(List.of("hello", "world"), List.of("hello"), List.of(), List.of())), "include", "notes");
        expectTuples("notes", notes, AuditOwner.class, true, perRow("n", 2L, 1L, 0L, 0L), "include", "n");
        expectPage("notes", notes, AuditOwner.class, 0, 2, List.of(1, 2), "include", "notes");

        QueryDeclaration<AuditOwner, ?> items = declare("items", "declared", () -> QueryDeclaration.of(Jpa.model(AuditOwner.class))
                .filterables(bind("x", "items.name"))
                .includables(bind("items"), includable.count("n", "items"))
                .build());
        expectIds("items", items, AuditOwner.class, false, List.of(1, 2), "filter[x][some]", "pen");
        expectIds("items", items, AuditOwner.class, false, List.of(3, 4), "filter[x][none]", "pen");
        expectIds("items", items, AuditOwner.class, false, List.of(1, 2), "filter[x]", "pen");
        expectEntities("items", items, AuditOwner.class, loaded(owner -> (Object) new TreeMap<>(owner.items.entrySet().stream()
                        .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().name))),
                byId(new TreeMap<>(Map.of("k1", "pen", "k2", "cup")), new TreeMap<>(Map.of("k3", "pen")), new TreeMap<>(), new TreeMap<>())),
                "include", "items");
        expectTuples("items", items, AuditOwner.class, true, perRow("n", 2L, 1L, 0L, 0L), "include", "n");
        expectPage("items", items, AuditOwner.class, 0, 2, List.of(1, 2), "include", "items");
        expectIds("items", items, AuditOwner.class, false, List.of(2, 3, 4), "filter[x][every]", "pen");

        QueryDeclaration<AuditOwner, ?> ghost = declare("ghost", "declared", () -> QueryDeclaration.of(Jpa.model(AuditOwner.class))
                .filterables(bind("x", "ghost.code"))
                .includables(bind("ghost"))
                .build());
        expectIds("ghost", ghost, AuditOwner.class, false, List.of(2, 3, 4), "filter[x][null]", "true");
        expectEntities("ghost", ghost, AuditOwner.class, loaded(owner -> (Object) (owner.ghost == null ? null : owner.ghost.code),
                byId("b1", null, null, null)), "include", "ghost");

        QueryDeclaration<AuditOwner, ?> target = declare("target", "include declared", () -> QueryDeclaration.of(Jpa.model(AuditOwner.class))
                .includables(bind("target"))
                .build());
        expectEntities("target", target, AuditOwner.class, loaded(owner -> (Object) (owner.target == null ? null
                        : Hibernate.getClass(owner.target).getSimpleName()),
                byId("AuditBadge", "AuditNote", null, null)), "include", "target");
        QueryDeclaration<AuditOwner, ?> targetFilter = declare("target.code", "filter declared", () -> QueryDeclaration.of(Jpa.model(AuditOwner.class))
                .filterables(bind("x", "target.code"))
                .build());
        expectIds("target.code", targetFilter, AuditOwner.class, false, List.of(1), "filter[x]", "b2");

        QueryDeclaration<AuditProfile, ?> profiles = declare("profile -> owner", "declared", () -> QueryDeclaration.of(Jpa.model(AuditProfile.class))
                .filterables(bind("x", "owner.name"))
                .sortables(bind("x", "owner.name"))
                .includables(bind("owner"))
                .build());
        expectIds("profile -> owner", profiles, AuditProfile.class, false, List.of(2), "filter[x]", "bob");
        expectIds("profile -> owner", profiles, AuditProfile.class, true, List.of(2, 1), "sort", "-x");
        expectIds("profile -> owner", profiles, AuditProfile.class, false, List.of(1, 2), "include", "owner");

        QueryDeclaration<AuditPair, ?> pairs = declare("pair", "declared", () -> QueryDeclaration.of(Jpa.model(AuditPair.class))
                .filterables(bind("label"), bind("left", "leftPart"))
                .sortables(bind("label"))
                .build());
        AuditPair.Key k11 = new AuditPair.Key(1, 1);
        AuditPair.Key k12 = new AuditPair.Key(1, 2);
        AuditPair.Key k21 = new AuditPair.Key(2, 1);
        AuditPair.Key k22 = new AuditPair.Key(2, 2);
        expectIds("pair", pairs, AuditPair.class, false, List.of(k12, k22), "filter[label]", "a");
        expectIds("pair", pairs, AuditPair.class, false, List.of(k11, k12), "filter[left]", "1");
        expectIds("pair", pairs, AuditPair.class, true, List.of(k12, k22, k21, k11), "sort", "label");
        expectIds("pair", pairs, AuditPair.class, true, List.of(k11, k21, k12, k22), "sort", "-label");
        expectPage("pair", pairs, AuditPair.class, 0, 2, List.of(k12, k22), "sort", "label");
        expectPage("pair", pairs, AuditPair.class, 1, 2, List.of(k21, k11), "sort", "label");
        assertNoDefect();
    }

    private void auditToOne(String relation, String field, Function<AuditOwner, Object> read, String value,
            List<Integer> descending, Map<Integer, Object> loadedValues) {
        String path = relation + "." + field;
        QueryDeclaration<AuditOwner, ?> declaration = declare(relation, "declared", () -> QueryDeclaration.of(Jpa.model(AuditOwner.class))
                .filterables(bind("x", path))
                .sortables(bind("x", path))
                .includables(bind(relation), includable.exists("has", relation))
                .selectables(relation, bind(field))
                .build());
        expectIds(relation, declaration, AuditOwner.class, false, List.of(2), "filter[x]", value);
        expectIds(relation, declaration, AuditOwner.class, false, List.of(3, 4), "filter[x][null]", "true");
        expectIds(relation, declaration, AuditOwner.class, false, List.of(1, 3, 4), "filter[x][ne]", value);
        expectIds(relation, declaration, AuditOwner.class, true, descending, "sort", "-x");
        expectEntities(relation, declaration, AuditOwner.class, loaded(read, loadedValues), "include", relation);
        Map<Object, Map<String, Object>> columns = new HashMap<>();
        loadedValues.forEach((id, loadedValue) -> {
            Map<String, Object> row = new HashMap<>();
            row.put(relation + "." + field, loadedValue);
            columns.put(id, row);
        });
        expectTuples(relation, declaration, AuditOwner.class, false, columns, "include", relation, "fields[" + relation + "]", field);
        expectTuples(relation, declaration, AuditOwner.class, true, perRow("has", true, true, false, false), "include", "has");
    }
}
