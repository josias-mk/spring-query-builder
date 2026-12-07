package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.scenarios.Backend;
import io.github.josiasmk.querybuilder.scenarios.NorthwindScenarios;

class JooqNorthwindTests extends NorthwindScenarios {

    @Override
    protected Backend backend() {
        return new JooqBackend();
    }
}
