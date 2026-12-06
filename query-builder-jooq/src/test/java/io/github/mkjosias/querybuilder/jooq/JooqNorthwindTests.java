package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.scenarios.Backend;
import io.github.mkjosias.querybuilder.scenarios.NorthwindScenarios;

class JooqNorthwindTests extends NorthwindScenarios {

    @Override
    protected Backend backend() {
        return new JooqBackend();
    }
}
