# Calculs d'une relation avec JPA

Cette page donne le code JPA de [Calculs d'une relation](/fr/computations-relations).

## Ce que fait le code

Le client de l'API demande 2 clients, chacun avec ses commandes, et pour chaque commande le nombre de ses lignes. Le code lit en deux temps :

```
requête 1   demande : les 2 premiers clients, triés par nom
            reçoit  : FRUIT, ALFKI

requête 2   demande : les commandes de FRUIT et de ALFKI, avec le nombre de lignes de chacune
            reçoit  : FRUIT commande 7 (2 lignes), FRUIT commande 8 (2), FRUIT commande 9 (3),
                      ALFKI commande 1 (2), ALFKI commande 2 (3), ALFKI commande 11 (2)

en Java     range chaque commande sous son client
            rend    : [{"id":"FRUIT", …, "orders":[{"id":7,"details_count":2}, …]},
                       {"id":"ALFKI", …, "orders":[{"id":1,"details_count":2}, …]}]
```

Pourquoi deux requêtes : un client a plusieurs commandes. Lues d'un seul coup, les lignes de la page seraient des commandes, et `size=2` pourrait rendre deux commandes du même client au lieu de deux clients.

## Étape 1 : déclarer ce que l'URL peut demander

Le dépôt déclare les calculs d'une relation avec la seconde forme de `includables` : d'abord le nom de la relation, tel qu'il est déclaré dans `includables(bind(…))`, puis les calculs de chacun de ses éléments.

Seules les deux déclarations `includables` sont le sujet de cette page. `sortables` et `selectables` sont là parce que l'URL de l'exemple écrit `sort=company_name` et `fields=id,company_name` : sans elles, ces deux paramètres sont refusés (400).

```java
package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default UrlQueryDeclaration<Customer> urlQuery() {
        return UrlQuery.of(Jpa.model(Customer.class))
                // allows sort=company_name
                .sortables(
                        bind("company_name"))
                // allows fields=id,company_name
                .selectables(
                        bind("id"),
                        bind("company_name", "companyName"))
                // allows include=orders
                .includables(
                        bind("orders"))
                // allows include=orders.details_count and orders.max_price,
                // computed for each order: its number of lines, its highest unit price
                .includables("orders",
                        includable.count("details_count", "details"),
                        includable.max("max_price", "details.unitPrice"))
                .build();
    }
}
```

Les chemins des calculs partent de l'élément, ici de la commande : `details` désigne les lignes de la commande, `details.unitPrice` le prix de chaque ligne.

## Étape 2 : lire les clients, puis leurs commandes

Le contrôleur reçoit `query`, le résultat de la lecture de l'URL. Il refuse l'appel si `id` manque, puis il passe `query` à un dépôt :

```java
package com.example.northwind.customer;

import io.github.mkjosias.querybuilder.ParsedQuery;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CustomerOrdersController {

    private final CustomerOrdersRepository customers;

    CustomerOrdersController(CustomerOrdersRepository customers) {
        this.customers = customers;
    }

    @GetMapping("/customers/with-orders")
    List<Map<String, Object>> withOrders(ParsedQuery<Customer> query, Pageable pageable) {
        // 1. the id is needed to put each order under its customer
        if (query.fields().stream().noneMatch(field -> field.name().equals("id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields must contain id");
        }
        return customers.read(query, pageable);
    }
}
```

Le dépôt fait les deux requêtes, dans une transaction en lecture seule. Les numéros dans les commentaires sont ceux de la liste sous le code.

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
class CustomerOrdersRepository {

    private final EntityManager entityManager;

    CustomerOrdersRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    List<Map<String, Object>> read(ParsedQuery<Customer> query, Pageable pageable) {
        // 2. query 1: the customers of the page
        //    selections = columns to read, filters = filters of the URL, orders = sort of the URL
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Customer> root = cq.from(Customer.class);
        cq.select(cb.tuple(Translator.of(query).selections(root)))
                .where(Translator.of(query).filters().toPredicate(root, cq, cb))
                .orderBy(Translator.of(query).orders(root, cb));
        List<Tuple> customers = entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();
        // 3. query 2: only if the URL has include=orders
        boolean withOrders = query.includes().stream().anyMatch(include -> include.name().equals("orders"));
        Map<String, List<Map<String, Object>>> orders =
                withOrders ? ordersOf(query, customers.stream().map(row -> row.get("id", String.class)).toList()) : Map.of();
        // 4. put each order under its customer
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Tuple customer : customers) {
            Map<String, Object> row = row(customer, null);
            if (withOrders) {
                row.put("orders", orders.getOrDefault(customer.get("id", String.class), List.of()));
            }
            rows.add(row);
        }
        return rows;
    }

    // the orders of the given customers, grouped by customer id
    private Map<String, List<Map<String, Object>>> ordersOf(ParsedQuery<Customer> query, List<String> customerIds) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> order = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        // the customer id says under which customer each order goes
        selections.add(order.get("customer").get("id").alias("customer_id"));
        selections.add(order.get("id").alias("id"));
        // the computed values asked in the URL, for example details_count
        for (ComputedRelation relation : query.computedRelations()) {
            if (relation.relation().equals("orders")) {
                selections.addAll(Translator.of(query).computedSelections(relation, order, cq, cb));
            }
        }
        // only the orders of the customers of the page
        cq.select(cb.tuple(selections))
                .where(order.get("customer").get("id").in(customerIds))
                .orderBy(cb.asc(order.get("id")));
        Map<String, List<Map<String, Object>>> byCustomer = new LinkedHashMap<>();
        for (Tuple tuple : entityManager.createQuery(cq).getResultList()) {
            byCustomer
                    .computeIfAbsent(tuple.get("customer_id", String.class), id -> new ArrayList<>())
                    .add(row(tuple, "customer_id"));
        }
        return byCustomer;
    }

    // turns an SQL row into a dictionary for the JSON, without the skipped column
    private static Map<String, Object> row(Tuple tuple, String skipped) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            if (!element.getAlias().equals(skipped)) {
                row.put(element.getAlias(), tuple.get(element.getAlias()));
            }
        }
        return row;
    }
}
```

1. Le contrôleur exige la colonne `id` parmi les colonnes lues, car elle sert à ranger les commandes sous leur client. Sans `fields`, toutes les colonnes de `selectables` sont lues, `id` compris. Si `fields` est écrit sans `id`, il répond par une erreur 400 : `fields=company_name&include=orders` est refusé.
2. Le dépôt lit la page de clients, comme sur la page [Colonnes](/fr/columns-jpa). `Translator.of(query)` donne les trois pièces : les colonnes à lire, le filtre de l'URL et le tri de l'URL.
3. Si le client de l'API a demandé `include=orders`, le dépôt lit dans une seconde requête les commandes de ces clients seulement (`in (…)`). `query.computedRelations()` liste les relations dont des calculs sont demandés ; `Translator.of(query).computedSelections(relation, order, cq, cb)` donne les calculs à lire, à partir de la commande.
4. Le dépôt range chaque commande sous son client. Un client sans commande reçoit un tableau vide.

La page compte en clients, pas en commandes : `size=2` rend deux clients, quel que soit le nombre de leurs commandes, parce que les commandes sont lues à part.
