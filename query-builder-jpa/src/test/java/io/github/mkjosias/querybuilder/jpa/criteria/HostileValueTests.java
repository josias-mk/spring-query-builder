package io.github.mkjosias.querybuilder.jpa.criteria;
import io.github.mkjosias.querybuilder.jpa.Translator;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.product.Product;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HostileValueTests extends IntegrationTestBase {

    private final Locale locale = Locale.getDefault();

    @AfterEach
    void restoreTheLocale() {
        Locale.setDefault(locale);
    }

    @ParameterizedTest
    @ValueSource(strings = {"' or '1'='1", "x'; drop table customers; --", "\\", "\\' --", "%' --", "${1}", ":id", "?1"})
    void aValueIsOnlyEverAValue(String hostile) {
        assertThat(customerIds("filter[company]", hostile)).isEmpty();
        assertThat(customerIds("filter[city]", hostile)).isEmpty();
        assertThat(customerIds()).hasSize(5);
    }

    @Test
    void twoTextFiltersTogetherKeepTheirOwnValues() {
        assertThat(customerIds("filter[company]", "ha", "filter[contact]", "mar")).containsExactly("HANAR");
    }

    @Test
    void thePartialMatchDoesNotDependOnTheLanguageOfTheMachine() {
        Locale.setDefault(Locale.forLanguageTag("tr"));

        assertThat(customerIds("filter[company]", "FRUIT")).containsExactly("FRUIT");
        assertThat(customerIds("filter[company]", "HANDEL")).containsExactly("ERNSH");
        assertThat(customerIds("filter[company]", "INI")).isEmpty();
        assertThat(customerIds("filter[company]", "ALFREDS FUTTERKISTE")).containsExactly("ALFKI");
    }

    @Test
    void accentsAndOtherAlphabetsMatchWhateverTheCase() {
        entityManager.getTransaction().begin();
        try {
            entityManager
                    .createNativeQuery("insert into customers (id, company_name) values ('ACCEN', 'São Ångström Комфорт')")
                    .executeUpdate();

            assertThat(customerIds("filter[company]", "SÃO")).containsExactly("ACCEN");
            assertThat(customerIds("filter[company]", "ångström")).containsExactly("ACCEN");
            assertThat(customerIds("filter[company]", "комфорт")).containsExactly("ACCEN");
        } finally {
            entityManager.getTransaction().rollback();
        }
    }

    @Test
    void aNulCharacterIsRefusedBeforeTheDatabaseSeesIt() {
        for (String key : new String[] {"filter[company]", "filter[city]"}) {
            assertThatThrownBy(() -> customerIds(key, "a\u0000b"))
                    .isInstanceOf(InvalidFilterValueException.class);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "-Infinity"})
    void aNumberThatIsNotANumberIsRefused(String value) {
        assertThatThrownBy(() -> repository(Product.class)
                        .findAll(Translator.of(read(Queries.PRODUCTS, "filter[rating_min]", value)).filters()))
                .isInstanceOf(InvalidFilterValueException.class);
    }
}
