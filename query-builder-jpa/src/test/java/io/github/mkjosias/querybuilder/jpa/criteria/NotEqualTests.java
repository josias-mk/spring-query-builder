package io.github.mkjosias.querybuilder.jpa.criteria;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.customer.Customer;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NotEqualTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Customer> BY_CONTACT = UrlQuery.of(Jpa.model(Customer.class))
            .filterables(bind("contact", "contactName"))
            .build();

    private List<String> contacts(Map<String, List<String>> parameters) {
        return customers.findAll(Translator.of(BY_CONTACT.read(parameters)).filters()).stream().map(Customer::getId).sorted().toList();
    }

    @Test
    void oneValueExcludesThatValue() {
        assertThat(customerIds("filter[country][ne]", "France")).containsExactlyInAnyOrder("ALFKI", "ERNSH", "HANAR");
    }

    @Test
    void severalValuesExcludeEachOfThem() {
        assertThat(customerIds("filter[country][ne]", "France,Brazil")).containsExactlyInAnyOrder("ALFKI", "ERNSH");
    }

    @Test
    void theRepeatedParameterExcludesEachValueToo() {
        ParsedQuery<Customer> query =
                Queries.CUSTOMERS.read(Map.of("filter[country][ne]", List.of("France", "Brazil")));

        assertThat(customers.findAll(Translator.of(query).filters())).extracting(Customer::getId).containsExactlyInAnyOrder("ALFKI", "ERNSH");
    }

    @Test
    void anEmptyPartExcludesNothing() {
        assertThat(customerIds("filter[country][ne]", "France,,Brazil")).containsExactlyInAnyOrder("ALFKI", "ERNSH");
    }

    @Test
    void aRowWithoutValueIsNotEqualToAnyValue() {
        assertThat(contacts(Map.of("filter[contact][ne]", List.of("Maria Anders"))))
                .containsExactly("BONAP", "ERNSH", "FRUIT", "HANAR");
        assertThat(contacts(Map.of("filter[contact][ne]", List.of("Maria Anders,Mario Pontes"))))
                .containsExactly("BONAP", "ERNSH", "FRUIT");
    }

    @Test
    void nullFalseLeavesTheRowsWithoutValueOut() {
        assertThat(contacts(Map.of(
                        "filter[contact][ne]", List.of("Maria Anders"),
                        "filter[contact][null]", List.of("false"))))
                .containsExactly("BONAP", "FRUIT", "HANAR");
    }
}
