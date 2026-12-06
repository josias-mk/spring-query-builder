package com.example.northwind.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.jpa.open-in-view=true")
class OpenInViewIntegrationTests extends AbstractApiIntegrationTests {

    @Test
    void aHibernateFilterWorksWhenTheEntityManagerStaysOpenForTheView() throws Exception {
        List<Integer> ids = answer(200, "/orders", "filter[min_freight]", "20").read("$.content[*].id");

        assertThat(ids).containsExactlyInAnyOrder(1, 2, 5, 7, 8, 10, 12);
        assertThat(answer(200, "/orders", "filter[min_freight]", "20").<Integer>read("$.totalElements")).isEqualTo(7);
        assertThat(answer(200, "/orders").<List<Integer>>read("$.content[*].id")).hasSize(12);
        assertThat(answer(200, "/orders").<Integer>read("$.totalElements")).isEqualTo(12);
        assertThat(answer(200, "/orders/columns", "fields", "id", "filter[min_freight]", "60", "sort", "freight")
                        .<List<Integer>>read("$[*].id"))
                .containsExactly(2, 12, 5);
    }
}
