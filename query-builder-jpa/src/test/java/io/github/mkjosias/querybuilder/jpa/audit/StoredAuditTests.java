package io.github.mkjosias.querybuilder.jpa.audit;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StoredAuditTests extends AuditBase {

    @Override
    void persistData() {
        persist(
                new AuditStored(1, List.of("tea", "hot"), Map.of("color", "red"), new AuditStored.Dims(10, 1)),
                new AuditStored(2, List.of("cold"), Map.of("color", "blue"), new AuditStored.Dims(20, 2)),
                new AuditStored(3, List.of(), Map.of(), new AuditStored.Dims(30, 3)),
                new AuditStored(4, null, null, null));
    }

    @Test
    void aValueStoredInOneColumnIsFilteredRightOrRefusedAtStartup() {
        for (String attribute : List.of("jsonList", "valueArray", "basicList", "csvList")) {
            auditList(attribute);
        }

        UrlQueryDeclaration<AuditStored> map = declare("jsonMap", "filter declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).filterables(bind("x", "jsonMap")).build());
        expectIds("jsonMap", map, AuditStored.class, false, List.of(), "filter[x]", "red");
        UrlQueryDeclaration<AuditStored> mapKey = declare("jsonMap.color", "filter declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).filterables(bind("x", "jsonMap.color")).build());
        expectIds("jsonMap.color", mapKey, AuditStored.class, false, List.of(1), "filter[x]", "red");
        UrlQueryDeclaration<AuditStored> mapInclude = declare("jsonMap", "include declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).includables(bind("x", "jsonMap")).build());
        expectIds("jsonMap", mapInclude, AuditStored.class, false, List.of(1, 2, 3, 4), "include", "x");

        UrlQueryDeclaration<AuditStored> dims = declare("jsonDims.width", "filter declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).filterables(bind("x", "jsonDims.width")).build());
        expectIds("jsonDims.width", dims, AuditStored.class, false, List.of(2), "filter[x]", "20");
        expectIds("jsonDims.width", dims, AuditStored.class, false, List.of(3), "filter[x][gt]", "20");
        expectIds("jsonDims.width", dims, AuditStored.class, false, List.of(4), "filter[x][null]", "true");
        UrlQueryDeclaration<AuditStored> dimsSort = declare("jsonDims.width", "sort declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).sortables(bind("x", "jsonDims.width")).build());
        expectIds("jsonDims.width", dimsSort, AuditStored.class, true, List.of(3, 2, 1, 4), "sort", "-x");
        UrlQueryDeclaration<AuditStored> dimsInclude = declare("jsonDims", "include declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).includables(bind("x", "jsonDims")).build());
        expectIds("jsonDims", dimsInclude, AuditStored.class, false, List.of(1, 2, 3, 4), "include", "x");
        assertNoDefect();
    }

    private void auditList(String attribute) {
        UrlQueryDeclaration<AuditStored> filter = declare(attribute, "filter declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).filterables(bind("x", attribute)).build());
        expectIds(attribute, filter, AuditStored.class, false, List.of(1), "filter[x][some]", "tea");
        expectIds(attribute, filter, AuditStored.class, false, List.of(2, 3, 4), "filter[x][none]", "tea");
        expectIds(attribute, filter, AuditStored.class, false, List.of(2, 3, 4), "filter[x][every]", "cold");
        expectIds(attribute, filter, AuditStored.class, false, List.of(1), "filter[x][some][contains]", "ea");
        UrlQueryDeclaration<AuditStored> sort = declare(attribute, "sort declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).sortables(bind("x", attribute)).build());
        expectIds(attribute, sort, AuditStored.class, false, List.of(1, 2, 3, 4), "sort", "x");
        UrlQueryDeclaration<AuditStored> fields = declare(attribute, "fields declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).selectables(bind("x", attribute)).build());
        Map<Object, Map<String, Object>> stored = new HashMap<>();
        for (int id = 1; id <= 4; id++) {
            AuditStored loaded = entityManager.find(AuditStored.class, id);
            Map<String, Object> values = new HashMap<>();
            values.put("x", switch (attribute) {
                case "jsonList" -> loaded.jsonList;
                case "valueArray" -> loaded.valueArray == null ? null : List.of(loaded.valueArray);
                case "basicList" -> loaded.basicList;
                default -> loaded.csvList;
            });
            stored.put(id, values);
        }
        entityManager.clear();
        expectTuples(attribute, fields, AuditStored.class, false, stored, "fields", "x");
        UrlQueryDeclaration<AuditStored> include = declare(attribute, "include declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).includables(bind("x", attribute)).build());
        expectIds(attribute, include, AuditStored.class, false, List.of(1, 2, 3, 4), "include", "x");
        UrlQueryDeclaration<AuditStored> count = declare(attribute, "count declared", () ->
                UrlQuery.of(Jpa.model(AuditStored.class)).includables(includable.count("n", attribute)).build());
        Map<Object, Map<String, Object>> expected = new HashMap<>();
        expected.put(1, Map.of("n", 2L));
        expected.put(2, Map.of("n", 1L));
        expected.put(3, Map.of("n", 0L));
        expected.put(4, Map.of("n", 0L));
        expectTuples(attribute, count, AuditStored.class, true, expected, "include", "n");
    }
}
