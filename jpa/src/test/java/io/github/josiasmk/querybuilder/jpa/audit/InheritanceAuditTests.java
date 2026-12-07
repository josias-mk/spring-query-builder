package io.github.josiasmk.querybuilder.jpa.audit;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class InheritanceAuditTests extends AuditBase {

    @Override
    void persistData() {
        AuditGarage g1 = new AuditGarage(1);
        AuditGarage g2 = new AuditGarage(2);
        AuditGarage g3 = new AuditGarage(3);
        persist(g1, g2, g3,
                new AuditCar(1, "audi", g1, 4), new AuditCar(2, "bmw", g1, 2),
                new AuditTruck(3, "volvo", g2, 10), new AuditTruck(4, "man", null, 20),
                new AuditCircle(1, "red", 5), new AuditSquare(2, "blue", 3), new AuditCircle(3, "green", 1),
                new AuditDocument(1, "a", LocalDate.of(2026, 1, 1)), new AuditDocument(2, "b", LocalDate.of(2026, 1, 2)),
                new AuditDocument(3, "c", null));
    }

    private static Map<String, Object> row(Object... namesAndValues) {
        Map<String, Object> row = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            row.put((String) namesAndValues[i], namesAndValues[i + 1]);
        }
        return row;
    }

    @Test
    void everyInheritanceStrategyIsReadRightOrRefusedAtStartup() {
        QueryDeclaration<AuditVehicle, ?> vehicles = declare("joined parent", "declared", () -> QueryDeclaration.of(Jpa.model(AuditVehicle.class))
                .filterables(bind("brand"))
                .sortables(bind("brand"))
                .build());
        expectIds("joined parent", vehicles, AuditVehicle.class, false, List.of(2), "filter[brand]", "bmw");
        expectIds("joined parent", vehicles, AuditVehicle.class, true, List.of(1, 2, 4, 3), "sort", "brand");
        expectPage("joined parent", vehicles, AuditVehicle.class, 0, 2, List.of(3, 4), "sort", "-brand");

        QueryDeclaration<AuditCar, ?> cars = declare("joined child", "declared", () -> QueryDeclaration.of(Jpa.model(AuditCar.class))
                .filterables(bind("doors"), bind("brand"))
                .sortables(bind("doors"))
                .selectables(bind("brand"), bind("doors"))
                .build());
        expectIds("joined child", cars, AuditCar.class, false, List.of(1), "filter[doors][gt]", "2");
        expectIds("joined child", cars, AuditCar.class, false, List.of(2), "filter[brand]", "bmw");
        expectIds("joined child", cars, AuditCar.class, true, List.of(2, 1), "sort", "doors");
        Map<Object, Map<String, Object>> carColumns = new HashMap<>();
        carColumns.put(1, row("brand", "audi", "doors", 4));
        carColumns.put(2, row("brand", "bmw", "doors", 2));
        expectTuples("joined child", cars, AuditCar.class, false, carColumns, "fields", "brand,doors");

        QueryDeclaration<AuditShape, ?> shapes = declare("table per class parent", "declared", () -> QueryDeclaration.of(Jpa.model(AuditShape.class))
                .filterables(bind("color"))
                .sortables(bind("color"))
                .build());
        expectIds("table per class parent", shapes, AuditShape.class, false, List.of(2), "filter[color]", "blue");
        expectIds("table per class parent", shapes, AuditShape.class, true, List.of(2, 3, 1), "sort", "color");
        expectPage("table per class parent", shapes, AuditShape.class, 1, 2, List.of(1), "sort", "color");
        QueryDeclaration<AuditCircle, ?> circles = declare("table per class child", "declared", () -> QueryDeclaration.of(Jpa.model(AuditCircle.class))
                .filterables(bind("radius"))
                .sortables(bind("color"))
                .build());
        expectIds("table per class child", circles, AuditCircle.class, false, List.of(1), "filter[radius][gt]", "1");
        expectIds("table per class child", circles, AuditCircle.class, true, List.of(3, 1), "sort", "color");

        QueryDeclaration<AuditDocument, ?> documents = declare("mapped superclass", "declared", () -> QueryDeclaration.of(Jpa.model(AuditDocument.class))
                .filterables(bind("created_on"))
                .sortables(bind("created_on"))
                .selectables(bind("created_on"))
                .build());
        expectIds("mapped superclass", documents, AuditDocument.class, false, List.of(2), "filter[created_on]", "2026-01-02");
        expectIds("mapped superclass", documents, AuditDocument.class, false, List.of(3), "filter[created_on][null]", "true");
        expectIds("mapped superclass", documents, AuditDocument.class, true, List.of(2, 1, 3), "sort", "-created_on");
        Map<Object, Map<String, Object>> documentColumns = new HashMap<>();
        documentColumns.put(1, row("created_on", LocalDate.of(2026, 1, 1)));
        documentColumns.put(2, row("created_on", LocalDate.of(2026, 1, 2)));
        documentColumns.put(3, row("created_on", null));
        expectTuples("mapped superclass", documents, AuditDocument.class, false, documentColumns, "fields", "created_on");

        QueryDeclaration<AuditGarage, ?> garages = declare("list of a joined parent", "declared", () -> QueryDeclaration.of(Jpa.model(AuditGarage.class))
                .filterables(bind("x", "vehicles.brand"))
                .includables(bind("vehicles"), includable.count("n", "vehicles"))
                .build());
        expectIds("list of a joined parent", garages, AuditGarage.class, false, List.of(1), "filter[x][some]", "audi");
        expectIds("list of a joined parent", garages, AuditGarage.class, false, List.of(2, 3), "filter[x][none]", "audi");
        expectEntities("list of a joined parent", garages, AuditGarage.class, found -> {
            Map<Integer, List<String>> loaded = new HashMap<>();
            found.forEach(garage -> loaded.put(garage.id, garage.vehicles.stream().map(vehicle -> vehicle.brand).sorted().toList()));
            Map<Integer, List<String>> expected = Map.of(1, List.of("audi", "bmw"), 2, List.of("volvo"), 3, List.of());
            return loaded.equals(expected) ? null : "expected " + expected + ", got " + loaded;
        }, "include", "vehicles");
        Map<Object, Map<String, Object>> counts = new HashMap<>();
        counts.put(1, row("n", 2L));
        counts.put(2, row("n", 1L));
        counts.put(3, row("n", 0L));
        expectTuples("list of a joined parent", garages, AuditGarage.class, true, counts, "include", "n");
        assertNoDefect();
    }
}
