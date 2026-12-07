package io.github.josiasmk.querybuilder.scenarios;

import io.github.josiasmk.querybuilder.condition.Operator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface Backend {

    DeclaredQuery query(String root);

    interface DeclaredQuery {

        DeclaredQuery filter(String name, String path);

        DeclaredQuery filterCompare(String name, String path, Operator operator);

        DeclaredQuery sort(String name, String path);

        DeclaredQuery include(String name, String path);

        DeclaredQuery count(String name, String path);

        DeclaredQuery sum(String name, String path);

        DeclaredQuery min(String name, String path);

        DeclaredQuery max(String name, String path);

        DeclaredQuery avg(String name, String path);

        DeclaredQuery exists(String name, String path);

        DeclaredQuery field(String name, String path);

        DeclaredQuery relationFields(String relation, String name, String path);

        DeclaredQuery anyMatchContains(String name, String... paths);

        DeclaredQuery allMatchContains(String name, String... paths);

        DeclaredQuery countUnder(String relation, String relationRoot, String name, String path);

        DeclaredQuery defaultSort(String... urlNames);

        DeclaredQuery ignoreUnknownFilters();

        DeclaredQuery ignoreUnknownSorts();

        DeclaredQuery ignoreUnknownIncludes();

        Rows run(String... keysAndValues);

        Rows page(int number, int size, String... keysAndValues);
    }

    interface Rows {

        List<Object> ids();

        Map<Object, List<Object>> included(String relation, String childColumn);

        Map<Object, Object> values(String name);

        Map<Object, List<Object>> includedValues(String relation, String name);
    }

    static Object normalize(Object value) {
        if (value instanceof Number number) {
            return new BigDecimal(number.toString()).stripTrailingZeros().toPlainString();
        }
        if (value instanceof Enum<?> constant) {
            return constant.name();
        }
        return value;
    }
}
