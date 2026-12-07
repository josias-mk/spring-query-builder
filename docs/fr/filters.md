# Filtres : `filterables`

Un filtre garde seulement certaines lignes. Le client l'écrit dans l'URL sous la forme `filter[nom]=valeur`.

Un client veut les commandes expédiées des clients français. Il écrit :

```
GET /orders?filter[status]=SHIPPED&filter[country]=France
```

L'API rend les commandes 3, 7 et 8. Ce sont les seules commandes qui sont à la fois expédiées et passées par un client français.


## La déclaration de cette page

Toute la page utilise cette déclaration. `model` est `Jpa.model(Order.class)` avec JPA et `Jooq.model(orders)` avec jOOQ ; le reste est identique. Le contrôleur et `OrderResponse` sont ceux de [Démarrer avec JPA](/fr/start-jpa) ou de [Démarrer avec jOOQ](/fr/start-jooq).

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.path.TypedPathModel;

class OrderDeclaration {

    // model is Jpa.model(Order.class) with JPA and Jooq.model(orders) with jOOQ
    static <T, Q extends BaseQuery<T>> QueryDeclaration<T, Q> declaration(TypedPathModel<T, Q> model) {
        return QueryDeclaration.of(model)
                // what the client may write in filter[...]
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("shipped_date"),
                        // only equality and gt are allowed on the freight
                        bind("freight").operators(GREATER_THAN),
                        // filter[freight_over]=20 always means "greater than 20", with no brackets
                        bind("freight_over", "freight").compare(GREATER_THAN),
                        // through the customer of the order, and its address
                        bind("country", "customer.address.country"),
                        bind("city", "customer.address.city"),
                        // a comma stays in the value: the text is not cut into several values
                        bind("street", "customer.address.street").noSeparator(),
                        // several customers are separated by ; so that a comma stays in a value
                        bind("customer", "customer.id").separator(";"),
                        // keeps an order if the text is in the company name of the customer or the last name of the employee
                        anyMatch("search", contains("customer.companyName"), contains("employee.lastName")))
                .sortables(bind("order_date"))
                .includables(bind("customer"))
                .build();
    }
}
```

Les chemins suivent ton outil. Avec JPA, l'adresse est un objet rangé dans le client : `customer.address.country`. Avec jOOQ, l'adresse est des colonnes de la table `customers` : `customer.country`, `customer.city` et `customer.street`. Le code complet de chaque outil est dans [Déclaration avec JPA](/fr/declare-jpa) et [avec jOOQ](/fr/declare-jooq).

Les données sont celles de l'exemple Northwind : 12 commandes, passées par 5 clients. Les clients français sont `BONAP` (Marseille) et `FRUIT` (Lyon).

## Relier un nom de l'URL à un champ : `bind`

`bind` relie le nom que le client écrit dans l'URL au champ de l'entité qu'il compare.

- Avec un seul argument, le nom de l'URL désigne le champ du même nom. `bind("status")` compare `filter[status]` au champ `status` de la commande. `bind("order_date")` compare `filter[order_date]` au champ `orderDate` : le nom avec un tiret bas désigne le champ écrit en `camelCase`.
- Avec deux arguments, le second est le chemin du champ. `bind("country", "customer.address.country")` compare `filter[country]` au pays de l'adresse du client de la commande. Chaque point passe d'une entité à la suivante.

Un nom ne peut servir qu'à un seul filtre. Deux filtres avec le même nom sont une [erreur dans `declaration()`](#une-erreur-dans-declaration).

Un filtre, un tri et une relation peuvent porter le même nom, car ils ne se mélangent pas. Ici, `filter[customer]` filtre par client, et `include=customer` charge le client.

Quand le client écrit plusieurs filtres, une ligne doit les respecter tous. `filter[status]=SHIPPED` seul rend 8 commandes. `filter[country]=France` seul en rend 6. Les deux ensemble en rendent 3.

Un nom qui n'est pas dans `filterables` donne une erreur 400. `filter[debtor]=57` répond :

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

## Les cas ambigus

| Demande | Résultat |
|---|---|
| Plusieurs filtres | une ligne doit les respecter tous |
| Plusieurs valeurs | `[eq]`, `[in]`, `[exact]`, `[contains]`, `[starts]`, `[ends]` : l'une des valeurs ; `[ne]` : aucune d'elles |
| Valeur vide, `filter[status]=` | ne filtre rien |
| Virgule en trop, `ar,,on` | ignorée ; seulement des virgules : erreur 422 |
| Espaces autour d'une valeur | retirés |
| `[ne]` et une ligne sans valeur | la ligne est gardée |
| `[between]` à l'envers | erreur 422 |
| Comparaison à une valeur, paramètre répété | erreur 422 |
| Texte : `[eq]`, `[ne]`, `[in]`, `[contains]`, `[starts]`, `[ends]` | ne tiennent pas compte des majuscules |
| `[exact]` sur un texte | suit la base : PostgreSQL distingue `France` de `france`, MySQL non |
| Relation multiple | `[some]`, `[none]` ou `[every]` obligatoire : [À travers une relation multiple](#a-travers-une-relation-multiple-some-none-every) |

## Choisir la comparaison

Sans crochets, `filter[nom]=valeur` garde les lignes égales à la valeur. `filter[freight]=22` rend la commande 7, la seule dont les frais de port valent 22.

Le client peut écrire une autre comparaison entre crochets, après le nom. `filter[order_date][gte]=2026-06-01` rend les commandes passées le 1ᵉʳ juin 2026 ou après : les commandes 10, 11 et 12.

Les comparaisons possibles dépendent du type du champ. La colonne « Dans le code » donne le nom que `operators(…)` et `compare(…)` attendent : ce sont les constantes de la classe `Operator`, importées par exemple avec `import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;`.

| Dans l'URL | Dans le code | Sens | Texte | Nombre, date, heure | Énumération, booléen, UUID |
|---|---|---|---|---|---|
| `[eq]`, ou rien | `IS` | égal à | oui | oui | oui |
| `[ne]` | `IS_NOT` | différent de | oui | oui | oui |
| `[in]` | `IN` | égal à l'une des valeurs | oui | oui | oui |
| `[gt]` | `GREATER_THAN` | plus grand que | non | oui | non |
| `[gte]` | `AT_LEAST` | plus grand ou égal à | non | oui | non |
| `[lt]` | `LESS_THAN` | plus petit que | non | oui | non |
| `[lte]` | `AT_MOST` | plus petit ou égal à | non | oui | non |
| `[between]` | `BETWEEN` | entre deux valeurs, comprises | non | oui | non |
| `[null]` | `IS_EMPTY` | vide ou non vide | oui | oui | oui |
| `[contains]` | `CONTAINS` | contient | oui | non | non |
| `[starts]` | `STARTS_WITH` | commence par | oui | non | non |
| `[ends]` | `ENDS_WITH` | finit par | oui | non | non |
| `[exact]` | `EXACT` | égal, comme la base le compare | oui | non | non |

Des exemples, tous exécutés sur Northwind :

- `filter[order_date][between]=2026-02-01,2026-03-31` rend les commandes passées en février et en mars : 2, 3, 4 et 5. La plus petite borne vient en premier : `filter[order_date][between]=2026-03-31,2026-02-01` répond par une erreur 422 avec le message `expected from before to: 2026-03-31,2026-02-01`.
- `filter[order_date][lt]=2026-02-01` rend la commande 1, la seule passée en janvier.
- `filter[status][in]=NEW,CANCELLED` rend les commandes nouvelles ou annulées : 4, 6, 9 et 12.
- `filter[shipped_date][null]=true` rend les commandes qui n'ont pas de date d'expédition : 4, 6, 9 et 12. Avec `false`, il rend les 8 autres. `[null]` accepte aussi `1`, `yes` et `on` pour dire vrai, et `0`, `no` et `off` pour dire faux.
- `filter[city][starts]=ly` rend les commandes des clients de Lyon : 7, 8 et 9. Sur un texte, `eq`, `ne`, `in`, `contains`, `starts` et `ends` ne tiennent pas compte des majuscules : `filter[city][ends]=EILLE` rend les commandes des clients de Marseille.
- `filter[country]=france` rend les mêmes 6 commandes que `filter[country]=France` : 3, 4, 7, 8, 9 et 12. `filter[country][exact]=France` les rend aussi.

Une comparaison que le type n'accepte pas donne une erreur 400. `status` est une énumération, donc `filter[status][gt]=NEW` répond :

```json
{"detail":"undeclared parameter: filter[status][gt]; allowed: eq, in, ne, null","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[status][gt]"}
```

### À travers une relation multiple : `[some]`, `[none]`, `[every]`

Quand le filtre traverse une relation multiple, par exemple les lignes d'une commande, le client écrit un mot de plus entre le nom et la comparaison : `filter[nom][every][gt]=5`.

- `[some]` : au moins une ligne vérifie la comparaison.
- `[none]` : aucune ligne ne la vérifie.
- `[every]` : toutes les lignes la vérifient.

Le mot est obligatoire à travers une relation multiple ou une collection d'éléments, et refusé sur un champ simple (erreur 400). Les exemples avec leur déclaration, et la règle « plusieurs filtres sur la même ligne », sont dans [Relations](/fr/relations#filtrer-a-travers-une-relation-multiple).

## Limiter les comparaisons : `operators`

Parfois, tu ne veux pas que le client utilise toutes les comparaisons du type. `operators(…)` donne la liste de celles qu'il peut écrire. L'égalité reste toujours permise.

Dans la déclaration de cette page, `bind("freight").operators(GREATER_THAN)` permet seulement l'égalité et `[gt]` sur les frais de port (`GREATER_THAN` est le nom de `[gt]` dans le tableau de [Choisir la comparaison](#choisir-la-comparaison)) :

- `filter[freight][gt]=30` rend les commandes dont les frais de port dépassent 30 : 2, 5, 8, 10 et 12.
- `filter[freight][lt]=30` est refusé, avec la liste de ce qui est permis :

```json
{"detail":"undeclared parameter: filter[freight][lt]; allowed: eq, gt","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[freight][lt]"}
```

Tu ne peux pas donner à `operators(…)` une comparaison que le type refuse. `bind("freight").operators(CONTAINS)` est une [erreur dans `declaration()`](#une-erreur-dans-declaration), parce que `contains` n'a pas de sens pour un nombre.

## Fixer la comparaison : `compare`

Avec `compare(…)`, c'est toi qui choisis la comparaison, et le client n'écrit pas de crochets. Le nom du filtre dit alors ce qu'il fait.

`bind("freight_over", "freight").compare(GREATER_THAN)` crée le filtre `freight_over`, qui garde les commandes dont les frais de port dépassent la valeur. `filter[freight_over]=30` rend les mêmes commandes que `filter[freight][gt]=30` : 2, 5, 8, 10 et 12. `filter[freight_over][gt]=30`, avec des crochets, est refusé par une erreur 400.

`compare` reçoit un nom de la colonne « Dans le code » du tableau de [Choisir la comparaison](#choisir-la-comparaison) : `IS` (`[eq]`), `IS_NOT` (`[ne]`), `GREATER_THAN` (`[gt]`), `AT_LEAST` (`[gte]`), `LESS_THAN` (`[lt]`), `AT_MOST` (`[lte]`), `CONTAINS`, `STARTS_WITH`, `ENDS_WITH` ou `EXACT`. Les autres sont refusés : `BETWEEN` demande deux valeurs, `IN` en demande plusieurs, `IS_EMPTY` n'en compare aucune. `compare` ne se combine ni avec `operators` ni avec `separator`. Ces deux cas sont des [erreurs dans `declaration()`](#une-erreur-dans-declaration).

## Chercher dans plusieurs champs : `anyMatch` et `allMatch`

Un champ de recherche cherche souvent le même texte à plusieurs endroits. `anyMatch(nom, …)` garde une ligne si au moins un des champs correspond. `allMatch(nom, …)` garde une ligne si tous les champs correspondent.

Dans la déclaration de cette page, `filter[search]` cherche le texte dans le nom de la société du client ou dans le nom de famille de l'employé qui a pris la commande. `filter[search]=ha` rend les commandes 5, 6, 8, 10 et 11 :

- 5 et 6 sont passées par « Ernst Handel », et 10 par « Hanari Carnes » ;
- 8 et 11 sont prises par l'employé « Buchanan ».

Chaque champ de la recherche s'écrit avec une fonction de la classe `FilterRules`, comme `contains("customer.companyName")` dans la déclaration de cette page. Les fonctions possibles sont `eq`, `ne`, `exact`, `gt`, `gte`, `lt`, `lte`, `contains`, `starts` et `ends`. Le client n'écrit pas de crochets sur une recherche.

## Donner plusieurs valeurs

Le client peut donner plusieurs valeurs de trois façons, qui rendent toutes les commandes expédiées ou nouvelles (11 commandes) :

- avec une virgule : `filter[status]=SHIPPED,NEW` ;
- en répétant le paramètre : `filter[status]=SHIPPED&filter[status]=NEW` ;
- avec des crochets vides : `filter[status][]=SHIPPED&filter[status][]=NEW`.

Une ligne est gardée si elle correspond à l'une des valeurs. C'est vrai aussi pour `contains`, `starts` et `ends` : `filter[city][contains]=ar,on` rend les commandes des clients de Marseille (`ar`) et de Lyon (`on`).

Certaines comparaisons n'ont de sens qu'avec une seule valeur : `gt`, `gte`, `lt`, `lte` et `null`. Pour elles, un paramètre répété est refusé. `filter[freight][gt]=30&filter[freight][gt]=40` répond par une erreur 422 avec le message `expected one value`.

### Une valeur qui contient une virgule : `separator` et `noSeparator`

La virgule sépare les valeurs. Quand une valeur peut contenir une virgule, tu changes le séparateur de ce filtre ou tu le supprimes.

- `separator(";")` donne au filtre un autre séparateur. Dans la déclaration de cette page, `filter[customer]=ALFKI;BONAP` rend les commandes des clients `ALFKI` et `BONAP` (6 commandes). `filter[customer]=ALFKI,BONAP` ne rend rien, car il cherche un seul client dont l'identifiant serait `ALFKI,BONAP`.
- `noSeparator()` garde toujours la valeur entière. Une adresse peut contenir une virgule : avec `noSeparator()` sur `street`, `filter[street]=12 rue des Bouchers,Obere Str. 57` cherche une seule adresse, qui n'existe pas, et ne rend rien. `filter[street]=12 rue des Bouchers` rend les commandes de `BONAP`, qui habite à cette adresse.

Un séparateur vide, `separator("")`, est une [erreur dans `declaration()`](#une-erreur-dans-declaration) : le message dit d'utiliser `noSeparator()`.

### Les espaces autour d'une valeur

Les espaces au début et à la fin de chaque valeur sont retirés. `filter[status][in]=NEW, CANCELLED` rend les mêmes commandes que `NEW,CANCELLED` : 4, 6, 9 et 12. Les espaces à l'intérieur d'une valeur restent : `filter[street]=12 rue des Bouchers` cherche cette adresse exacte.

## Une valeur vide

Une valeur vide ne filtre rien. `filter[status]=` rend les 12 commandes, comme si le filtre n'était pas écrit.

Une virgule de trop ne crée pas de valeur vide : `filter[city][contains]=ar,,on` rend la même chose que `ar,on`. Mais une valeur faite seulement de séparateurs est refusée : `filter[city]=,` répond par une erreur 422 avec le message `no value between the separators`.

## Les lignes sans valeur et `[ne]`

Une ligne qui n'a pas de valeur dans le champ n'est égale à aucune valeur. Elle est donc gardée par `[ne]`, « différent de ».

La commande 3 a été expédiée le 22 février 2026. `filter[shipped_date][ne]=2026-02-22` rend les 11 autres commandes, y compris les 4 commandes qui n'ont pas de date d'expédition (4, 6, 9 et 12). Pour les écarter, le client ajoute `[null]=false` : `filter[shipped_date][ne]=2026-02-22&filter[shipped_date][null]=false` rend 7 commandes.

`[ne]` accepte plusieurs valeurs. Une ligne est gardée si elle ne correspond à aucune d'elles : `filter[country][ne]=France,Brazil` rend les commandes des clients d'Allemagne et d'Autriche (1, 2, 5, 6 et 11).

## Les types de valeur

Le texte de l'URL est converti dans le type du champ de l'entité :

- le texte, les nombres (`Integer`, `Long`, `Short`, `Byte`, `Double`, `Float`, `BigDecimal`, `BigInteger`), `Character` et `UUID` ;
- `Boolean`, qui accepte `true`, `1`, `yes`, `on` et `false`, `0`, `no`, `off`, sans tenir compte des majuscules ;
- une énumération, par le nom exact de sa valeur : `SHIPPED` est lu, `shipped` est refusé ;
- les dates et les heures au format ISO 8601 : `LocalDate` (`2026-07-01`), `LocalTime`, `LocalDateTime` (`2026-07-01T10:00:00`), `OffsetDateTime`, `ZonedDateTime` et `Instant` (`2026-07-01T10:00:00Z`).

Une valeur qui ne se convertit pas donne une erreur 422. `filter[order_date]=2026-7-1`, sans les zéros, répond :

```json
{"detail":"unreadable value: 2026-7-1","instance":"/orders","status":422,"title":"Unprocessable Content","parameter":"filter.order_date"}
```

Pour un autre type de champ, tu donnes ta propre conversion avec `.conversion(…)` sur `QueryDeclaration.of(…)`. Sa méthode `supports(type)` dit quels types elle sait lire. Sans conversion pour le type d'un filtre, l'application ne démarre pas : `filter since: no conversion for type java.util.Date: give the declaration a Conversion that supports it`. La règle vaut aussi pour la valeur d'un [filtre à toi](/fr/custom-filters).

Pour un filtre qui ne compare pas simplement un champ, par exemple `filter[place]=France:Lyon`, voir [Écrire ton propre filtre](/fr/custom-filters).

## Une erreur dans `declaration()`

Certaines fautes sont dans ton code, pas dans l'URL du client : deux filtres avec le même nom, une comparaison que le type refuse dans `operators(…)`, `compare` avec `operators`, un séparateur vide, un type sans conversion. Elles sont refusées quand la déclaration est construite.

L'application ne démarre pas, et le message nomme la méthode fautive. Par exemple, avec `bind("status")` écrit deux fois dans `declaration()` :

```
IllegalStateException: orderRepository.declaration(): filter declared twice: status
```

Voir [Ce qui est vérifié au démarrage](/fr/declare#ce-qui-est-verifie-au-demarrage).

