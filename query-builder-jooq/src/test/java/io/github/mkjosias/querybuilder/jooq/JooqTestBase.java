package io.github.mkjosias.querybuilder.jooq;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;

public abstract class JooqTestBase {

    protected static final DSLContext DSL_CONTEXT;
    private static final Map<String, Table<?>> TABLES = new HashMap<>();

    static {
        Connection connection = Database.connection();
        DSL_CONTEXT = DSL.using(connection, Database.MYSQL ? SQLDialect.MYSQL : SQLDialect.POSTGRES);
        Table<?> orders = DSL_CONTEXT.meta().getTables().stream()
                .filter(table -> table.getName().equals("orders") && table.getSchema() != null
                        && !table.getSchema().getName().equalsIgnoreCase("information_schema"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no table orders in the test database"));
        for (Table<?> table : orders.getSchema().getTables()) {
            TABLES.put(table.getName(), table);
        }
    }

    protected static Table<?> table(String name) {
        Table<?> table = TABLES.get(name);
        if (table == null) {
            throw new IllegalStateException("no table " + name + " in the test database");
        }
        return table;
    }

    @SuppressWarnings("unchecked")
    protected static <R extends Record> UrlQuery.Builder<R, JooqPathModel<R>> declare(String name) {
        return UrlQuery.of(Jooq.model((Table<R>) table(name)));
    }

    protected static Map<String, List<String>> parameters(String... keysAndValues) {
        Map<String, List<String>> parameters = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            parameters.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return parameters;
    }

    protected static <R extends Record> List<Object> ids(UrlQueryDeclaration<R> declaration, String... keysAndValues) {
        ParsedQuery<R> query = declaration.read(parameters(keysAndValues));
        Table<R> table = Jooq.table(declaration);
        Field<?> id = table.getPrimaryKey().getFields().get(0);
        return DSL_CONTEXT.select(table.field(id.getName())).from(table)
                .where(Translator.of(query).filters())
                .orderBy(Translator.of(query).orderBy())
                .fetch(0, Object.class);
    }
}
