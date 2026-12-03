package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.utils.OrderQueries.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.model.Order;
import org.junit.jupiter.api.Test;

class ValidationTests {

    @Test
    void anUndeclaredFilterIsRefusedWith400() {
        assertThatThrownBy(() -> read("filter[debtor]", "57"))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.parameter()).isEqualTo("filter[debtor]");
                });
    }

    @Test
    void anUndeclaredRelationIsRefusedWith400() {
        assertThatThrownBy(() -> read("include", "media"))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> assertThat(e.parameter()).isEqualTo("include=media"));
    }

    @Test
    void anUndeclaredSortIsRefusedWith400() {
        assertThatThrownBy(() -> read("sort", "created_at"))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> assertThat(e.parameter()).isEqualTo("sort=created_at"));
    }

    @Test
    void aValueThatDoesNotConvertIsRefusedWith422() {
        assertThatThrownBy(() -> read("filter[ordered_from]", "yesterday"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> {
                    assertThat(e.status()).isEqualTo(422);
                    assertThat(e.parameter()).isEqualTo("filter.ordered_from");
                });
        assertThatThrownBy(() -> read("filter[freight_over]", "many"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.parameter()).isEqualTo("filter.freight_over"));
    }

    @Test
    void aQueryOfACallbackIsRefusedWith422() {
        assertThatThrownBy(() -> read("filter[place]", "Lyon"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.parameter()).isEqualTo("filter.place"));
    }

    @Test
    void foreignParametersAreIgnored() {
        ParsedQuery<Order> query = read("paginate", "15", "page", "2");

        assertThat(query.condition()).isEmpty();
        assertThat(query.includes()).isEmpty();
    }
}
