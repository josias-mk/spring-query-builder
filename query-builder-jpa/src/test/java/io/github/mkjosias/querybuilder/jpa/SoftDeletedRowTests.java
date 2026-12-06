package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.includable;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Shelf;
import io.github.mkjosias.querybuilder.jpa.utils.ShelfItem;
import io.github.mkjosias.querybuilder.jpa.utils.ShelfLabel;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SoftDeletedRowTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Shelf> SHELVES = UrlQuery.of(Jpa.model(Shelf.class))
            .filterables(
                    bind("item", "items.name"),
                    bind("label", "labels.name"))
            .includables(
                    bind("items"),
                    bind("labels"),
                    includable.count("items_count", "items"),
                    includable.count("labels_count", "labels"))
            .build();

    @BeforeEach
    void oneKeptAndOneRemovedRowOfEachKind() {
        entityManager.getTransaction().begin();
        Shelf shelf = new Shelf(1);
        shelf.getItems().add(new ShelfItem(1, "kept item", false));
        shelf.getItems().add(new ShelfItem(2, "removed item", true));
        ShelfLabel removed = new ShelfLabel(2, "removed label");
        shelf.getLabels().add(new ShelfLabel(1, "kept label"));
        shelf.getLabels().add(removed);
        entityManager.persist(shelf);
        entityManager.flush();
        entityManager.createQuery("delete from ShelfLabel l where l.id = 2").executeUpdate();
        entityManager.clear();
    }

    @AfterEach
    void rollback() {
        entityManager.getTransaction().rollback();
    }

    private List<Integer> shelves(String... keysAndValues) {
        return repository(Shelf.class).findAll(Translator.of(read(SHELVES, keysAndValues)).filters()).stream().map(Shelf::getId).toList();
    }

    @Test
    void aFilterThroughAListDoesNotSeeARemovedRow() {
        assertThat(shelves("filter[item][some]", "kept item")).containsExactly(1);
        assertThat(shelves("filter[item][some]", "removed item")).isEmpty();
        assertThat(shelves("filter[label][some]", "kept label")).containsExactly(1);
        assertThat(shelves("filter[label][some]", "removed label")).isEmpty();
    }

    @Test
    void aLoadedListDoesNotHoldARemovedRow() {
        Shelf shelf = repository(Shelf.class).findAll(Translator.of(read(SHELVES, "include", "items,labels")).filters()).get(0);

        assertThat(shelf.getItems()).extracting(ShelfItem::getName).containsExactly("kept item");
        assertThat(shelf.getLabels()).extracting(ShelfLabel::getName).containsExactly("kept label");
    }

    private Object computed(String name) {
        ParsedQuery<Shelf> query = read(SHELVES, "include", name);
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Shelf> root = cq.from(Shelf.class);
        List<Selection<?>> selections = new ArrayList<>(Translator.of(query).computedSelections(root, cq, cb));
        cq.select(cb.tuple(selections));

        return entityManager.createQuery(cq).getSingleResult().get(name);
    }

    @Test
    void aCountDoesNotSeeARowHiddenByARestriction() {
        assertThat(computed("items_count")).isEqualTo(1L);
    }

    @Test
    void aCountDoesNotSeeARowOfASoftDeletedCollection() {
        assertThat(computed("labels_count")).isEqualTo(1L);
    }
}
