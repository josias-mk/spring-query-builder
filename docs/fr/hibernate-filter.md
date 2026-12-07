# Allumer un filtre Hibernate : `hibernateFilter`

::: info Propre à JPA
`@Filter` est une annotation d'Hibernate qui pose un filtre sur une entité. Avec le module JPA, `hibernateFilter` permet au client de l'allumer depuis l'URL. Le module jOOQ n'a pas d'équivalent, car jOOQ n'utilise pas Hibernate.
:::

Hibernate permet d'écrire un filtre directement sur l'entité, avec `@Filter`. Ce filtre est éteint par défaut. `hibernateFilter` permet au client de l'allumer depuis l'URL, avec sa valeur. Tu n'écris ni condition ni conversion : les deux sont déjà sur l'entité.

Un client veut les commandes dont les frais de port sont d'au moins 20. Il écrit :

```
GET /orders?filter[min_freight]=20&sort=order_date
```

L'API rend les commandes 1, 2, 5, 7, 8, 10 et 12. La commande 9, avec 19,99 de frais de port, n'est pas rendue.

## Le code de cette page

Le filtre est écrit sur l'entité `Order` de Northwind. Voici une version de cette entité réduite aux champs que ce filtre utilise ; l'entité complète est dans [Le modèle de l'exemple](/fr/model) :

```java
package com.example.northwind.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

@Entity
@Table(name = "orders")
// Hibernate: the filter minFreight has one parameter, min, and is off by default
@FilterDef(name = "minFreight", parameters = @ParamDef(name = "min", type = BigDecimal.class))
// the condition added to every query on Order while the filter is on
@Filter(name = "minFreight", condition = "freight >= :min")
public class Order {

    @Id
    private Integer id;

    @Column(precision = 10, scale = 2)
    private BigDecimal freight;

    protected Order() {}
}
```

Le dépôt relie le nom de l'URL, `min_freight`, au filtre Hibernate, `minFreight` :

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.hibernateFilter;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        // filter[min_freight]=20 turns the Hibernate filter minFreight on, with the value 20
                        hibernateFilter("min_freight", "minFreight"))
                // allows sort=order_date, because the example URL writes it
                .sortables(
                        bind("order_date"))
                .build();
    }
}
```

Le contrôleur est celui de [Démarrer](/fr/start-jpa) : il n'a rien à écrire de plus pour le filtre.

## Comment le filtre s'allume

Un `@Filter` ne filtre que si Hibernate l'a allumé, avec sa valeur, sur sa session : c'est un réglage d'Hibernate, ni Spring ni ton dépôt ne le font. Spring Query Builder s'en charge, en trois temps :

1. Spring Data évalue `query.specification()` pour construire la requête : le filtre est alors allumé, avec la valeur de l'URL, sur la session de la transaction en cours.
2. Hibernate exécute la requête : le filtre s'applique.
3. À la fin de la transaction, le filtre est éteint, même si la transaction échoue. L'appel HTTP suivant n'est donc pas filtré : `GET /orders?sort=order_date` rend les 12 commandes.

Le dépôt Spring Data ouvre lui-même la transaction dont le filtre a besoin. Tant qu'elle dure, tout ce qui est lu est filtré : la page, le total de la page, une seconde requête. Si ta méthode est `@Transactional`, cela comprend aussi les relations chargées par la suite. Une requête JPA à toi, qui appelle `query.specification().toPredicate(…)`, doit être écrite dans une transaction.

La transaction est obligatoire : sans elle, Hibernate ne garantit pas que le filtre allumé et la requête passent par la même session, et il ignore le filtre sans le dire. Dans ce cas, l'appel est refusé : utiliser `query.specification()` avec un filtre Hibernate hors transaction lève une `IllegalStateException`.

## Ce que le client peut écrire

- `filter[min_freight]=20` allume le filtre avec la valeur 20.
- La valeur est convertie dans le type du paramètre du filtre, ici `BigDecimal`. `filter[min_freight]=abc` répond par une erreur 422 : `unreadable value: abc`.
- Il n'y a pas de comparaison entre crochets : `filter[min_freight][gt]=20` est refusé par une erreur 400. La comparaison est celle écrite dans `@Filter`.
- Une valeur vide, `filter[min_freight]=`, n'allume rien : la réponse contient les 12 commandes.

## Les règles

- Le filtre Hibernate doit avoir exactement un paramètre.
- Si ton application a déjà allumé le même filtre elle-même, l'URL ne le change pas : c'est une `IllegalStateException`.
- Le module JPA n'apporte pas Hibernate. Une application qui utilise `hibernateFilter` l'a déjà.
- Un `@Filter` posé sur une relation multiple limite aussi les lignes chargées avec `include`, page comprise, si la construction de la réponse se fait dans la transaction.
- Un `@Filter` posé sur une relation limite aussi les [calculs](/fr/computations) faits sur cette relation.
