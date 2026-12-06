package io.github.mkjosias.querybuilder.jpa.scenarios;

import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.scenarios.Backend;
import io.github.mkjosias.querybuilder.scenarios.NorthwindScenarios;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

class JpaNorthwindTests extends NorthwindScenarios {

    private EntityManager entityManager;

    @BeforeEach
    void open() {
        entityManager = Database.entityManager();
    }

    @AfterEach
    void close() {
        entityManager.close();
    }

    @Override
    protected Backend backend() {
        return new JpaBackend(entityManager);
    }
}
