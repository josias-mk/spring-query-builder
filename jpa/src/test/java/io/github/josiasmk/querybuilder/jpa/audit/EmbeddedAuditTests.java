package io.github.josiasmk.querybuilder.jpa.audit;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class EmbeddedAuditTests extends AuditBase {

    @Override
    void persistData() {
        AuditHolder one = new AuditHolder(1, new AuditHolder.Size(10, new AuditHolder.Point(1, 1)));
        one.points.addAll(List.of(new AuditHolder.Point(1, 1), new AuditHolder.Point(2, 5)));
        one.attributes.putAll(Map.of("color", "red", "shape", "round"));
        one.orderedTags.addAll(List.of("b", "a"));
        one.sortedTags.addAll(List.of("b", "a"));
        AuditHolder two = new AuditHolder(2, new AuditHolder.Size(20, new AuditHolder.Point(2, 2)));
        two.points.add(new AuditHolder.Point(3, 3));
        two.attributes.put("color", "blue");
        two.orderedTags.add("c");
        two.sortedTags.add("c");
        AuditHolder three = new AuditHolder(3, new AuditHolder.Size(30, new AuditHolder.Point(3, 3)));
        AuditHolder four = new AuditHolder(4, null);
        persist(one, two, three, four);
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

    @Test
    void embeddedValuesAndElementCollectionsAreReadRightOrRefusedAtStartup() {
        QueryDeclaration<AuditHolder, ?> width = declare("size.width", "filter declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).filterables(bind("x", "size.width")).build());
        expectIds("size.width", width, AuditHolder.class, false, List.of(2), "filter[x]", "20");
        expectIds("size.width", width, AuditHolder.class, false, List.of(2, 3), "filter[x][gt]", "10");
        expectIds("size.width", width, AuditHolder.class, false, List.of(4), "filter[x][null]", "true");
        QueryDeclaration<AuditHolder, ?> corner = declare("size.corner.x", "filter declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).filterables(bind("x", "size.corner.x")).build());
        expectIds("size.corner.x", corner, AuditHolder.class, false, List.of(2), "filter[x]", "2");
        expectIds("size.corner.x", corner, AuditHolder.class, false, List.of(4), "filter[x][null]", "true");
        QueryDeclaration<AuditHolder, ?> sizeSort = declare("size.corner.x", "sort declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).sortables(bind("x", "size.corner.x")).build());
        expectIds("size.corner.x", sizeSort, AuditHolder.class, true, List.of(3, 2, 1, 4), "sort", "-x");
        QueryDeclaration<AuditHolder, ?> sizeInclude = declare("size", "include declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).includables(bind("x", "size")).build());
        expectIds("size", sizeInclude, AuditHolder.class, false, List.of(1, 2, 3, 4), "include", "x");
        QueryDeclaration<AuditHolder, ?> sizeField = declare("size.width", "fields declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).selectables(bind("x", "size.width")).build());
        expectTuples("size.width", sizeField, AuditHolder.class, false, perRow("x", 10, 20, 30, null), "fields", "x");

        QueryDeclaration<AuditHolder, ?> points = declare("points", "filter declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class))
                        .filterables(bind("px", "points.x"), bind("py", "points.y"))
                        .includables(bind("points"), includable.count("n", "points"), includable.sum("sx", "points.x"))
                        .build());
        expectIds("points", points, AuditHolder.class, false, List.of(1), "filter[px][some]", "2");
        expectIds("points", points, AuditHolder.class, false, List.of(2, 3, 4), "filter[px][none]", "2");
        expectIds("points", points, AuditHolder.class, false, List.of(1, 2, 3, 4), "filter[px][every][gt]", "0");
        expectIds("points", points, AuditHolder.class, false, List.of(1), "filter[px][some]", "2", "filter[py][some]", "5");
        expectIds("points", points, AuditHolder.class, false, List.of(), "filter[px][some]", "1", "filter[py][some]", "5");
        expectEntities("points", points, AuditHolder.class, found -> {
            Map<Integer, List<String>> loaded = new HashMap<>();
            found.forEach(holder -> loaded.put(holder.id,
                    holder.points.stream().map(point -> point.x + ":" + point.y).sorted().toList()));
            Map<Integer, List<String>> expected = Map.of(1, List.of("1:1", "2:5"), 2, List.of("3:3"), 3, List.of(), 4, List.of());
            return loaded.equals(expected) ? null : "expected " + expected + ", got " + loaded;
        }, "include", "points");
        expectTuples("points", points, AuditHolder.class, true, perRow("n", 2L, 1L, 0L, 0L), "include", "n");
        expectTuples("points", points, AuditHolder.class, true, perRow("sx", 3L, 3L, null, null), "include", "sx");
        expectPage("points", points, AuditHolder.class, 0, 2, List.of(1, 2), "include", "points");

        auditValues("attributes", holder -> holder.attributes.values().stream().sorted().toList(),
                "red", List.of(1), List.of(2, 3, 4), List.of(2L, 1L, 0L, 0L),
                Map.of(1, List.of("red", "round"), 2, List.of("blue"), 3, List.of(), 4, List.of()));
        auditValues("orderedTags", holder -> List.copyOf(holder.orderedTags),
                "a", List.of(1), List.of(2, 3, 4), List.of(2L, 1L, 0L, 0L),
                Map.of(1, List.of("b", "a"), 2, List.of("c"), 3, List.of(), 4, List.of()));
        auditValues("sortedTags", holder -> List.copyOf(holder.sortedTags),
                "c", List.of(2), List.of(1, 3, 4), List.of(2L, 1L, 0L, 0L),
                Map.of(1, List.of("a", "b"), 2, List.of("c"), 3, List.of(), 4, List.of()));
        assertNoDefect();
    }

    private void auditValues(String attribute, Function<AuditHolder, List<String>> read, String value, List<Integer> some,
            List<Integer> none, List<Long> counts, Map<Integer, List<String>> loadedExpected) {
        QueryDeclaration<AuditHolder, ?> filter = declare(attribute, "filter declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).filterables(bind("x", attribute)).build());
        expectIds(attribute, filter, AuditHolder.class, false, some, "filter[x][some]", value);
        expectIds(attribute, filter, AuditHolder.class, false, none, "filter[x][none]", value);
        expectIds(attribute, filter, AuditHolder.class, false, some, "filter[x]", value);
        QueryDeclaration<AuditHolder, ?> include = declare(attribute, "include declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).includables(bind("v", attribute)).build());
        expectPage(attribute, include, AuditHolder.class, 0, 2, List.of(1, 2), "include", "v");
        QueryDeclaration<AuditHolder, ?> declaration = declare(attribute, "count declared", () ->
                QueryDeclaration.of(Jpa.model(AuditHolder.class)).includables(includable.count("n", attribute)).build());
        expectEntities(attribute, include, AuditHolder.class, found -> {
            Map<Integer, List<String>> loaded = new HashMap<>();
            found.forEach(holder -> loaded.put(holder.id, read.apply(holder)));
            return loaded.equals(loadedExpected) ? null : "expected " + loadedExpected + ", got " + loaded;
        }, "include", "v");
        expectTuples(attribute, declaration, AuditHolder.class, true,
                perRow("n", counts.get(0), counts.get(1), counts.get(2), counts.get(3)), "include", "n");
    }
}
