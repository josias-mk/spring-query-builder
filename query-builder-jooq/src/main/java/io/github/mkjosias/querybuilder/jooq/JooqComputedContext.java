package io.github.mkjosias.querybuilder.jooq;

public final class JooqComputedContext {

    private final JooqSql sql;

    JooqComputedContext(JooqSql sql) {
        this.sql = sql;
    }

    JooqSql sql() {
        return sql;
    }
}
