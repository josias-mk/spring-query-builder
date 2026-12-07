package io.github.josiasmk.querybuilder.jpa.scenarios;

import io.github.josiasmk.querybuilder.jpa.utils.Database;
import io.github.josiasmk.querybuilder.scenarios.Backend;
import io.github.josiasmk.querybuilder.scenarios.NorthwindScenarios;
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
