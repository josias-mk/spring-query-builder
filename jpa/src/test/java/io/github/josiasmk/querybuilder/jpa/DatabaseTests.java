package io.github.josiasmk.querybuilder.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.josiasmk.querybuilder.jpa.utils.Database;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;

class DatabaseTests extends IntegrationTestBase {

    @Test
    void theSuiteRunsOnTheExpectedDatabase() {
        String product = entityManager.unwrap(Session.class).doReturningWork(connection -> connection.getMetaData().getDatabaseProductName());

        assertThat(product).isEqualTo(Database.MYSQL ? "MySQL" : "PostgreSQL");
    }
}
