package io.github.josiasmk.querybuilder.web;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.web.WithoutJpaTests.Row;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.function.ServerRequest;

class FunctionalRouteTests {

    private static final QueryDeclaration<Row, ?> ROWS = QueryDeclaration.of(Row.class)
            .filterables(bind("name"))
            .sortables(bind("name"))
            .build();

    private static ServerRequest request(String... keysAndValues) {
        MockHttpServletRequest http = new MockHttpServletRequest("GET", "/rows");
        for (int i = 0; i < keysAndValues.length; i += 2) {
            http.addParameter(keysAndValues[i], keysAndValues[i + 1]);
        }
        return ServerRequest.create(http, List.of());
    }

    @Test
    void aFunctionalRouteReadsTheUrlWithRead() {
        BaseQuery<Row> query = ROWS.read(request("filter[name]", "ana", "sort", "-name").params());

        assertThat(query.condition()).isPresent();
        assertThat(query.sort().getOrderFor("name").isDescending()).isTrue();
    }

    @Test
    void aFunctionalRouteGetsTheSameRefusalAsAController() {
        assertThatThrownBy(() -> ROWS.read(request("filter[nope]", "x").params()))
                .isInstanceOf(UnknownParameterException.class);
    }
}
