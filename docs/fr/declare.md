# Déclarer ce que l'URL peut demander

La déclaration se construit une fois, avec `JpaUrlQuery.of(Entité.class)…build()`. Elle est immuable et partagée par toutes les requêtes. Dans Spring MVC, elle vit sur le dépôt (`urlQuery()`), dans une méthode du contrôleur ou dans un bean, et la bibliothèque la trouve ([Spring MVC](/fr/spring-mvc)) ; ailleurs, on la garde dans un champ. À chaque requête, l'URL est vérifiée contre la déclaration (`urlQuery.read(params)`) et donne un `JpaParsedQuery` : la lecture de cette requête, avec `where()` et `sort()`. La déclaration ne lit pas la base.

Une déclaration est faite de listes : `filterable(…)`, `sortable(…)`, `includable(…)` et `selectable(…)`, chacune avec autant d'éléments que tu veux. Les mots qui fabriquent un élément s'importent de `JpaUrlQuery` :

- `bind(nom)` ou `bind(nom, chemin)` : relie un nom de l'URL à un champ de l'entité ; la liste dit ce que le client peut en faire. Le premier argument est ce que le client écrit dans l'URL. Le second est le champ en texte, avec des points à travers les relations (`"customer.address.city"`) ; sans lui, le nom est lu comme le champ en minuscules et majuscules (`order_date` lit `orderDate`).
- `anyMatch(…)`, `allMatch(…)` : une recherche sur plusieurs champs (filtres).
- `includable.count(…)`, `includable.sum(…)` et les autres calculs (relations).
- `custom(nom, …)` : ton propre code. Le premier argument est encore le nom dans l'URL.

Chaque liste n'accepte que les éléments qui y ont un sens : Java refuse `includable.count(…)` dans `selectable(…)`, ou `.operators(…)` dans `sortable(…)`.

Un chemin est vérifié contre l'entité quand la déclaration se construit : `"customer.adress.city"` est refusé avec « No property 'adress' found for type 'Customer'; Did you mean 'address' ».

Cette vérification lit la classe Java. Un champ qui existe dans la classe mais n'est pas enregistré en base (`@Transient`, ou un getter sans champ) la passe, et échoue à la première requête. `validate(metamodel)` comble ce trou : pour chaque chemin, il demande à JPA si chaque champ est enregistré.

```java
JpaUrlQuery<Order> declaration = JpaUrlQuery.of(Order.class)…build();
declaration.validate(entityManagerFactory.getMetamodel());
```

Le module Spring MVC l'appelle pour toi à la première utilisation d'une déclaration, si l'application a une seule `EntityManagerFactory`. Un champ non enregistré est alors refusé avec un message de la bibliothèque : `filter note: 'note' is not a mapped attribute of Order`.

- **Vérifié :** les chemins que tu écris en texte : `bind("city", "customer.address.city")`, `contains("companyName")` et les autres membres d'une recherche, `includable.count("details_count", "details")` et les autres calculs.
- **Non vérifié :** une condition que tu écris en code (`custom(…)`) : la bibliothèque ne peut pas lire dedans. Un champ inconnu y reste refusé à la première requête, avec le message de JPA.

## Les filtres

| Déclaration | URL |
|---|---|
| `bind("status")` | `filter[status]=SHIPPED` |
| `bind("freight").operators(GREATER_THAN)` | `filter[freight]=30`, `filter[freight][gt]=30` |
| `bind("country", "customer.address.country")` | `filter[country]=France` |
| `bind("customer", "customer.id").separator(";")` | `filter[customer]=ALFKI;BONAP` |
| `bind("freight_over", "freight").compare(GREATER_THAN)` | `filter[freight_over]=30` |
| `anyMatch("search", contains("customer.companyName"), contains("employee.lastName"))` | `filter[search]=ha` |
| `custom("place", new PlaceFilter())` | `filter[place]=France:Lyon` |
| `custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped))` | `filter[shipped]=true` |

Le nom du filtre est le nom dans l'URL, le premier argument. Deux filtres de même nom sont refusés. Un filtre, un tri et une relation peuvent porter le même nom : `filter[customer]`, `sort=customer` et `include=customer` sont trois choses différentes.

### Le client choisit la comparaison

`filter[x]=v` est une égalité. Le client écrit les autres comparaisons entre crochets, parmi celles que le type du champ autorise :

| Dans l'URL | Sens | Texte | Nombre, date, heure | Énumération, booléen, UUID |
|---|---|---|---|---|
| `filter[x]=v` ou `[eq]` | égal | oui | oui | oui |
| `[ne]` | différent | oui | oui | oui |
| `[in]` | l'un de (`a,b,c`) | oui | oui | oui |
| `[gt]`, `[gte]`, `[lt]`, `[lte]` | plus grand que, au moins, plus petit que, au plus | non | oui | non |
| `[between]` | entre deux valeurs (`10,50`) | non | oui | non |
| `[null]` | `true` : vide ; `false` : non vide | oui | oui | oui |
| `[contains]`, `[starts]`, `[ends]` | contient, commence par, finit par (sans la casse) | oui | non | non |

Une comparaison que le type n'autorise pas, ou que `operators(…)` ne liste pas, est un 400 sur `filter[x][comparaison]`. `operators(…)` nomme les comparaisons que le client peut écrire sur ce filtre, et garde toujours l'égalité. Il doit nommer des comparaisons que le type autorise : `operators(CONTAINS)` sur un nombre est refusé à la construction de la déclaration. Sans `operators(…)`, un filtre accepte toutes les comparaisons que son type autorise (le tableau ci-dessus).

Les options s'enchaînent sur l'élément qu'elles suivent : `bind("customer", "customer.id").operators(CONTAINS).separator(";")`. Elles s'appliquent à un filtre seulement : un tri ou une relation ne les accepte pas.

### Une comparaison par nom

`compare(…)` fixe la comparaison d'un filtre : `bind("freight_over", "freight").compare(GREATER_THAN)`, `bind("company", "customer.companyName").compare(CONTAINS)`. L'URL est alors `filter[freight_over]=30` et `filter[company]=fruit`, sans crochets. La comparaison est l'une de `IS`, `IS_NOT`, `GREATER_THAN`, `AT_LEAST`, `LESS_THAN`, `AT_MOST`, `CONTAINS`, `STARTS_WITH`, `ENDS_WITH` ; `BETWEEN` et les autres qui demandent plusieurs valeurs sont refusées. `compare(…)` ne se combine pas avec `operators(…)` ni `separator(…)`.

### Recherche sur plusieurs champs

`anyMatch(nom, …)` relie ses membres par `or`, `allMatch(nom, …)` par `and`. Les membres, importés de `FilterRules`, sont `eq`, `ne`, `gt`, `gte`, `lt`, `lte`, `contains`, `starts` et `ends`, chacun avec le chemin d'un champ en texte. La valeur de l'URL va à chaque membre : `filter[search]=ha` cherche `ha` dans le nom de la société ou dans le nom de famille de l'employé.

### Ton propre filtre

`custom(nom, …)` exécute ton code. Il passe par trois étapes, que tu peux chacune écrire :

```
filter[ordered_from]=2026-07-01
   │ 1. convert    texte → valeur          par le type de la valeur, ou ton convert(…)
   │ 2. validate   la valeur est-elle acceptée ? ton validate(…), sinon un 422
   ▼ 3. condition  une Specification de Spring Data, écrite en JPA
```

**En lambda**, écris le type de la valeur : la bibliothèque le lit et convertit le texte dans ce type.

```java
custom("ordered_from", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped))
custom("status_is", (OrderStatus status) -> (order, query, cb) -> cb.equal(order.get("status"), status))
```

- La conversion est celle de la déclaration (le tableau des [valeurs](#les-valeurs)). Une valeur qui ne se convertit pas donne un 422 : `unreadable value: yesterday`.
- `.convert(…)` la remplace, pour un texte que le type ne sait pas lire. Une date envoyée par `toISOString()` dans un navigateur est un instant en UTC, `2026-05-31T23:30:00Z` ; son jour dépend du fuseau de l'utilisateur, que toi seul connais :

  ```java
  custom("ordered_from", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
          .convert(raw -> Instant.parse(raw).atZone(ZoneId.of("Europe/Paris")).toLocalDate())
  ```
- `.validate(règle, message)` refuse une valeur avec un 422 et ton message. Plusieurs `validate` s'exécutent dans l'ordre ; le premier qui échoue donne son message.

  ```java
  custom("ordered_from", (LocalDate date) -> …)
          .validate(date -> !date.isAfter(LocalDate.now()), "the date is in the future")
  ```
- Une lambda sans le type de sa valeur (`value -> …`) est refusée à la construction de la déclaration : `filter shipped: the type of the value is unknown: write it in the lambda, (LocalDate date) -> …, or give convert(…)`. Avec un `convert(…)`, elle est acceptée.

**En classe**, implémente `JpaFilterQuery<Entité, Valeur>`. Seule `condition` est obligatoire ; `convert` et `validate` sont à toi si tu en as besoin. Sans `convert`, le texte est converti dans le type que tu as nommé.

```java
final class PlaceFilter implements JpaFilterQuery<Order, PlaceFilter.Place> {

    record Place(String country, String city) {}

    @Override
    public Place convert(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
        return new Place(parts[0], parts[1]);
    }

    @Override
    public void validate(Place place) {
        if (place.country().isBlank() || place.city().isBlank()) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
    }

    @Override
    public Specification<Order> condition(Place place) {
        return (order, query, cb) -> cb.and(
                cb.equal(order.get("customer").get("address").get("country"), place.country()),
                cb.equal(order.get("customer").get("address").get("city"), place.city()));
    }
}
```

`custom("place", new PlaceFilter())` répond alors à `filter[place]=France:Lyon`, et `filter[place]=Lyon` est un 422 avec le message de la classe.

- Une `IllegalArgumentException` levée par `convert` ou `validate` est un 422 avec son message ; une autre exception de la conversion est un 422 `unreadable value: …`.
- Un filtre à toi n'accepte que la forme égalité : `filter[place][gt]=…` est un 400.

### Un filtre Hibernate de l'entité

Quand l'entité porte déjà un `@Filter` Hibernate, `hibernateFilter(nom, nomDuFiltre)` permet à l'URL de l'allumer, avec la valeur de l'URL. Aucune condition ni conversion à écrire : les deux sont sur l'entité.

```java
@FilterDef(name = "minFreight", parameters = @ParamDef(name = "min", type = BigDecimal.class))
@Filter(name = "minFreight", condition = "freight >= :min")
public class Order {
```

```java
.filterable(hibernateFilter("min_freight", "minFreight"))
```

Un filtre Hibernate appartient à la session, pas à une requête. L'application exécute sa lecture dans `query.withHibernateFilters(…)`, dans une transaction : la bibliothèque allume le filtre, exécute la lecture, puis l'éteint, même si la lecture échoue.

```java
@Transactional(readOnly = true)
@GetMapping("/orders")
Page<OrderResponse> index(JpaParsedQuery<Order> query, Pageable pageable) {
    PageRequest page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
    return query.withHibernateFilters(
            entityManager, () -> orders.findAll(query.where(), page).map(OrderResponse::from));
}
```

`filter[min_freight]=20` garde les commandes avec un fret d'au moins 20 ; la requête suivante n'est pas filtrée.

- **Tout ce qui est lu à l'intérieur est filtré**, pas seulement la liste principale : le total de la page, les relations chargées, une seconde requête. Construis la réponse à l'intérieur, comme ci-dessus.
- **Une requête écrite avec l'API Criteria** appelle `query.where().toPredicate(…)` : cet appel va lui aussi à l'intérieur.
- **Rien ne reste non filtré en silence.** Utiliser `where()` hors de `withHibernateFilters`, ou sans transaction, est une `IllegalStateException`. Hibernate ignore un filtre allumé hors transaction, d'où cette exigence.
- La valeur est convertie vers le type du paramètre du filtre. Une valeur qui ne se convertit pas est un 422 sur `filter.min_freight`, levé au début de la lecture.
- Le filtre Hibernate doit avoir exactement un paramètre. Un filtre que l'application a déjà allumé n'est jamais modifié par l'URL : c'est une `IllegalStateException`.
- Seule la forme égalité existe : `filter[min_freight][gt]=20` est un 400. Sans le paramètre, ou avec une valeur vide, rien n'est allumé et aucune transaction n'est nécessaire.
- Une liste chargée avec une page, quand sa collection porte un `@Filter`, est refusée par Hibernate (`UnsupportedOperationException`).
- Le module JPA n'apporte pas Hibernate : une application qui déclare `hibernateFilter` l'a déjà.

## Les valeurs

- Plusieurs valeurs : `filter[status]=SHIPPED,NEW`, ou le paramètre répété (`filter[status]=SHIPPED&filter[status]=NEW`), ou `filter[status][]=SHIPPED&filter[status][]=NEW`.
- Le séparateur est la virgule. `separator(";")` donne à un champ son propre séparateur : une valeur peut alors contenir une virgule. `noSeparator()` garde la valeur entière : avec lui, `filter[customer]=ALFKI,BONAP` cherche un seul client nommé `ALFKI,BONAP`. Un séparateur vide, `separator("")`, est refusé à la construction de la déclaration.
- Une valeur vide (`filter[status]=`) est ignorée. Une comparaison qui ne découpe pas (`gt`, un filtre à toi…) garde la dernière valeur d'un paramètre répété. `contains`, `starts` et `ends` acceptent plusieurs valeurs : une ligne correspond si l'une d'elles correspond (`filter[city][contains]=ar,on`).
- Une valeur est convertie vers le type du champ : `String`, `Integer`, `Long`, `Short`, `Byte`, `Double`, `Float`, `BigDecimal`, `BigInteger`, `Boolean` (`true`, `1`, `yes`, `on` et `false`, `0`, `no`, `off`, sans tenir compte de la casse), `Character`, `UUID`, une énumération (par son nom), et les dates et heures ISO 8601 (`LocalDate`, `LocalTime`, `LocalDateTime`, `OffsetDateTime`, `ZonedDateTime`, `Instant`). Une valeur qui ne se convertit pas donne un 422. Un autre type demande une `Conversion` donnée à la déclaration par `.conversion(…)`.

## Écrire une condition

Une condition peut aussi s'écrire avec les mots de la bibliothèque, qui ne dépendent d'aucune base : le module de la base la traduit. Un tel filtre se déclare avec `UrlQuery.custom(nom, (raw, conversion) -> condition)`, où `raw` est le texte de l'URL et `conversion` la conversion de la déclaration ; `field(getter)` désigne un champ de l'entité.

```java
UrlQuery.custom("not_shipped", (raw, conversion) -> field(Order::getShippedDate).isEmpty())
```

| Mot | Exemple |
|---|---|
| `is`, `isNot`, `in` | `field(Order::getStatus).is(OrderStatus.SHIPPED)` |
| `greaterThan`, `lessThan`, `atLeast`, `atMost`, `between` | `field(Order::getOrderDate).atLeast(day)` |
| `contains`, `startsWith`, `endsWith` | `field(Customer::getCompanyName).startsWith("Ha")` |
| `isEmpty`, `isNotEmpty` | `field(Order::getShippedDate).isEmpty()` |
| `and`, `or` | `field(Order::getShippedDate).isEmpty().or(field(Order::getFreight).greaterThan(new BigDecimal("60")))` |

Ces mots sont ceux des comparaisons de l'URL, et pas plus. Ce qu'ils ne disent pas s'écrit avec `custom(…)` et une `Specification`.

## Les tris

- `sortable(bind("order_date"), bind("freight"))` : dans l'URL, `sort=-order_date,freight` (le signe moins donne l'ordre décroissant). `bind("company", "customer.companyName")` donne un nom différent du chemin.
- `defaultSort("-order_date")` s'applique quand `sort` est absent. `query.sort()` est un `Sort` de Spring.
- Un tri peut traverser des relations vers une seule entité, pas une liste : la déclaration est refusée.
- Un tri à toi est une `JpaSortQuery<T>` : `sortable(custom("name_length", (root, cb, ascending) -> …))` reçoit la racine de la requête, le `CriteriaBuilder` de JPA et le sens, et rend un ordre JPA. Quand un tel tri est demandé, l'ordre est appliqué par `where()` et `query.sort()` est vide. Les tris à toi passent avant les tris ordinaires, quel que soit leur ordre dans l'URL. Deux tris de même nom sont refusés à la construction de la déclaration : `sort declared twice: name_length`.

## Les relations

- `includable(bind("customer"))` : dans l'URL, `include=customer`. La relation est chargée avec les lignes par `query.where()`, et pas par la requête de comptage.
- `includable(bind("details"))` : une relation vers une liste est chargée de la même façon, dans la même requête, et la page garde le nombre de lignes demandé. Plusieurs listes sont chargées ensemble quand ce sont des `Set` : Hibernate ne charge pas deux `List` dans une même requête.
- Un chemin de plusieurs niveaux est aussi une relation : `includable(bind("details_product", "details.product"))`. Les chemins qui commencent pareil partagent leurs jointures.
- Un filtre sur une relation et le chargement de cette même relation ne se restreignent pas : `filter[product]=Chai&include=details` garde les commandes qui ont une ligne pour Chai, et charge toutes leurs lignes.
- Une relation à toi est une `JpaIncludeQuery<T>` : `includable(custom("shipped_orders", shippedOrders))`, où `shippedOrders` est une variable de type `JpaIncludeQuery<Customer>` dont la lambda `(root, cb) -> …` reçoit la racine et le `CriteriaBuilder`, et ajoute le chargement. La requête devient `distinct`. Une condition sur la jointure de chargement (`join.on(…)`) restreint la collection chargée dans l'entité : ne modifie pas et n'enregistre pas cette entité. Pour garder la collection complète intacte, mappe la liste restreinte comme une relation à part, par exemple avec `@SQLRestriction("status = 'SHIPPED'")`, et déclare-la comme n'importe quelle relation.

## Choisir les colonnes

`selectable(…)` liste les champs que le client peut demander avec `fields`. Ses éléments se fabriquent comme les autres : `bind(nom)` ou `bind(nom, chemin)`.

```java
JpaUrlQuery.of(Order.class)
        .selectable(
                bind("id"),
                bind("order_date"),
                bind("freight"),
                bind("status"))
```

| Dans l'URL | Sens |
|---|---|
| `fields=id,freight` | seulement ces deux colonnes, dans cet ordre |
| `fields=customer` | 400 : `undeclared parameter: fields=customer; allowed: freight, id, order_date, status` |
| pas de `fields` | `query.fields()` est vide : l'application lit l'entité entière comme d'habitude |

- Un champ est un attribut simple de l'entité elle-même : texte, nombre, booléen, date ou heure, énumération, `UUID`, octets. Une relation, une liste, un objet, ou un chemin qui traverse une relation (`customer.companyName`) est refusé à la construction de la déclaration. Une relation se charge avec `include`.
- Un nom de champ déclaré deux fois, ou une propriété qui n'existe pas, est refusé à la construction de la déclaration.
- Une déclaration sans `selectable(…)` laisse le paramètre `fields` tranquille.
- `ignoreUnknownFilters()`, `ignoreUnknownSorts()` et `ignoreUnknownIncludes()` ne s'appliquent pas aux champs : un champ inconnu est toujours un 400.
- La bibliothèque ne lit aucune colonne elle-même. `query.fields()` donne les champs validés et `query.selections(root)` les sélections JPA ; [Exécuter](/fr/execute#lire-seulement-certaines-colonnes) montre la requête.

### Les colonnes d'une relation

Une relation demandée par `include` peut avoir sa propre liste de colonnes. Le premier argument de `selectable` est le nom de la relation, tel qu'il est déclaré dans `includable(…)`  ; les éléments sont des champs de l'entité liée.

```java
JpaUrlQuery.of(Order.class)
        .includable(bind("customer"))
        .selectable(
                bind("id"),
                bind("freight"))
        .selectable("customer",
                bind("id"),
                bind("company_name", "companyName"))
```

| Dans l'URL | Sens |
|---|---|
| `include=customer&fields=id,freight&fields[customer]=id,company_name` | `id` et `freight` de la commande, `id` et `company_name` de son client, en une requête |
| `include=customer&fields[customer]=id` | pas de `fields` : la commande lit tous les champs déclarés dans `selectable(…)`, plus l'`id` du client |
| `fields[customer]=id` | pas d'`include=customer` : vérifié, puis écarté |
| `include=customer&fields[customer]=garbage` | 400 : `undeclared parameter: fields[customer]=garbage; allowed: company_name, id` |
| `fields[details]=quantity` | 400 : `undeclared parameter: fields[details]; allowed: customer` |

- La relation a un seul nom dans l'URL, celui d'`include` : `include=customer` et `fields[customer]`.
- Seule une relation vers une seule entité peut avoir des colonnes, sur un niveau ou plusieurs (`bind("manager", "employee.manager")`). Une relation vers une liste, une relation à toi, ou un nom absent d'`includable(…)` est refusé à la construction de la déclaration : une liste répéterait les lignes de la commande.
- Les champs d'une relation suivent les mêmes règles que les autres : attributs simples de l'entité liée, sans chemin, sans doublon. L'ordre de `selectable` et d'`includable` n'a pas d'importance.
- `include=customer` seul n'ajoute aucune colonne : les colonnes d'une relation ne sont lues que si `fields[customer]` les demande.
- Dans le résultat, les colonnes d'une relation s'appellent `relation.champ`, par exemple `customer.company_name`.

## Les calculs

Un calcul est un nombre calculé en SQL et ajouté à chaque ligne : combien de lignes a une commande, la somme de leurs quantités, le prix le plus haut. Il se déclare dans `includable(…)` avec `includable.count`, `includable.sum`, `includable.min`, `includable.max`, `includable.avg` ou `includable.exists`, chacun avec le nom dans l'URL et le chemin. Le client le demande avec `include`, comme une relation.

```java
JpaUrlQuery.of(Order.class)
        .includable(
                bind("details"),
                includable.count("details_count", "details"),
                includable.sum("quantity_total", "details.quantity"),
                includable.max("max_price", "details.unitPrice"),
                includable.exists("has_big_line", "details").where(BIG_LINE))
```

| Dans l'URL | Sens |
|---|---|
| `include=details_count` | le nombre de lignes de chaque commande |
| `include=details,details_count` | les lignes sont chargées (requête d'entités) et le calcul est demandé |
| `include=nope` | 400 : `undeclared parameter: include=nope; allowed: details, details_count, has_big_line, max_price, quantity_total` |

- Le chemin traverse des relations, vers une liste ou vers une seule entité, à n'importe quelle profondeur : `includable.sum("quantity_total", "subordinates.orders.details.quantity")`. `count` finit sur une relation ou sur une collection de valeurs (`includable.count("tag_count", "tags")`) ; `sum` et `avg` finissent sur un nombre ; `min` et `max` finissent sur un nombre, une date ou un texte (`includable.min("first_company", "customer.companyName")`).
- Le chemin doit traverser une relation : `includable.max("last", "orderDate")` sur une commande est refusé à la construction de la déclaration (`max needs a path through a relation: orderDate`), comme la somme d'une relation (`sum needs an attribute, not a relation: details`), la somme d'un texte (`sum needs a number: customer.companyName`) et un chemin qui n'existe pas (le `No property … found for type …` habituel).
- `.where(condition)` ne compte que les lignes qui correspondent. La condition est une `PredicateSpecification<OrderDetail>` de Spring Data, écrite avec la racine des lignes comptées : `(line, cb) -> cb.greaterThanOrEqualTo(line.<Integer>get("quantity"), 10)`. Elle peut tester le genre d'une entité d'un arbre d'héritage : `product.type()`. `where` rend un nouveau calcul : celui sur lequel on l'appelle ne change pas.
- Sur un ensemble vide, `count` vaut 0 et `exists` faux ; `sum`, `min`, `max` et `avg` valent `null`.
- Un calcul et une relation ne peuvent pas partager un nom (`include declared twice: details`). Un `includable` qui finit sur un attribut (`bind("name", "customer.companyName")`) est refusé : `an include must be a relation: name`.
- Un calcul n'est pas une colonne et ne charge rien. La bibliothèque ne calcule rien elle-même : `query.computedSelections(root, cq, cb)` donne les sélections JPA et [Exécuter](/fr/execute#ajouter-des-calculs) montre la requête.
- Un filtre de la session Hibernate (`@Filter`) posé sur la relation restreint aussi le calcul.

### Ton propre calcul

Un calcul à toi est une `JpaComputedQuery<T>` : une lambda `(root, context) -> expression` qui rend n'importe quelle expression JPA. `context.builder()` est le `CriteriaBuilder` et `context.query()` la requête, pour une sous-requête à toi.

```java
JpaComputedQuery<Order> state = (order, context) -> context.builder().<String>selectCase()
        .when(context.builder().isNull(order.get("shippedDate")), "open")
        .otherwise("shipped");

JpaUrlQuery.of(Order.class).includable(includable.custom("state", state))
```

### Les calculs d'une relation

La seconde forme de `includable` prend le nom d'une relation, tel que déclaré dans `includable(bind(…))`, et les calculs de chacun de ses éléments :

```java
JpaUrlQuery.of(Customer.class)
        .includable(bind("orders"))
        .includable("orders",
                includable.count("details_count", "details"),
                includable.max("max_price", "details.unitPrice"))
```

Dans l'URL, le nom est la relation puis le calcul : `include=orders,orders.details_count,orders.max_price`. Un calcul de la racine et un calcul d'une relation peuvent porter le même nom.

- La relation est une relation vers une liste ou vers une seule entité. Une relation non déclarée (`computations of an undeclared relation: orders`) ou à toi (`computations of a relation of your own: shipped_orders`) est refusée à la construction de la déclaration. Un élément qui n'est pas un calcul est refusé aussitôt (`only computations can be declared under a relation: orders`).
- Un calcul d'une relation qui n'est pas dans le même `include` est validé puis ignoré, comme `fields[customer]` sans `include=customer`.
- Un calcul inconnu est un 400 qui liste tous les noms : `undeclared parameter: include=orders.nope; allowed: orders, orders.details_count, orders.max_price, shipped_orders`.
- Les calculs des éléments sont lus par l'application dans une seconde requête ([Exécuter](/fr/execute#les-calculs-des-elements-d-une-relation)) : `query.computedRelations()` et `query.computedSelections(relation, root, cq, cb)`.

## Ignorer ce qui n'est pas déclaré

Par défaut, un filtre, un tri ou une relation que la déclaration ne liste pas est un 400. Une déclaration peut les écarter à la place, un type à la fois :

```java
JpaUrlQuery.of(Order.class)
        .filterable(bind("status"))
        .sortable(bind("order_date"))
        .includable(bind("customer"))
        .defaultSort("-order_date")
        .ignoreUnknownFilters()
        .ignoreUnknownSorts()
        .ignoreUnknownIncludes()
        .build();
```

| Dans l'URL | Par défaut | Avec l'option |
|---|---|---|
| `filter[old_field]=1` | 400 | écarté : aucune condition n'est ajoutée |
| `sort=garbage` | 400 | écarté : `defaultSort` s'applique |
| `include=garbage` | 400 | écartée : rien n'est chargé pour elle |

- Chaque option n'écarte que son type : avec `ignoreUnknownFilters()` seul, `sort=garbage` reste un 400.
- Un filtre déclaré reste vérifié : `filter[order_date]=pas-une-date` est un 422, et une comparaison qu'il n'autorise pas est un 400.
- Dans `sort=freight,garbage`, le tri connu s'applique et l'inconnu est écarté. `defaultSort` ne s'applique que s'il ne reste aucun tri valide.
