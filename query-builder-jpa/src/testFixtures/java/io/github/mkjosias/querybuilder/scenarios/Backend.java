package io.github.mkjosias.querybuilder.scenarios;

import io.github.mkjosias.querybuilder.condition.Operator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface Backend {

    Query query(String root);

    interface Query {

        Query filter(String name, String path);

        Query filterCompare(String name, String path, Operator operator);

        Query sort(String name, String path);

        Query include(String name, String path);

        Query count(String name, String path);

        Query sum(String name, String path);

        Query min(String name, String path);

        Query max(String name, String path);

        Query avg(String name, String path);

        Query exists(String name, String path);

        Query field(String name, String path);

        Query relationFields(String relation, String name, String path);

        Query anyMatchContains(String name, String... paths);

        Query allMatchContains(String name, String... paths);

        Query countUnder(String relation, String relationRoot, String name, String path);

        Query defaultSort(String... urlNames);

        Query ignoreUnknownFilters();

        Query ignoreUnknownSorts();

        Query ignoreUnknownIncludes();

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
