# Déclarer ce que l'URL peut demander

La déclaration se construit une fois, avec `JpaUrlQuery.of(Entité.class)…build()`. Elle est immuable et partagée par toutes les requêtes. Dans Spring MVC, elle vit sur le dépôt (`urlQuery()`), dans une méthode du contrôleur ou dans un bean, et la bibliothèque la trouve ([Spring MVC](/fr/spring-mvc)) ; ailleurs, on la garde dans un champ. À chaque requête, l'URL est vérifiée contre la déclaration (`urlQuery.read(params)`) et donne un `JpaParsedQuery` : la lecture de cette requête, avec `where()` et `sort()`. La déclaration ne lit pas la base.

Une déclaration est trois listes : `filterable(…)`, `sortable(…)` et `includable(…)`, chacune avec autant d'entrées que tu veux. Une entrée se fabrique avec l'un de deux mots, importés de `JpaEntries` :

- `property(nom)` ou `property(nom, chemin)` : un champ de l'entité. Le premier argument est ce que le client écrit dans l'URL. Le second est la propriété en texte, avec des points à travers les relations (`"customer.address.city"`) ; sans lui, le nom est lu comme la propriété en minuscules et majuscules (`order_date` lit `orderDate`).
- `rule(nom, règle)` : ton propre code, pour ce qu'un champ ne dit pas. Le premier argument est encore le nom dans l'URL.

Un chemin est vérifié contre l'entité quand la déclaration se construit : `"customer.adress.city"` est refusé avec « No property 'adress' found for type 'Customer'; Did you mean 'address' ».

Cette vérification lit la classe Java. Un champ qui existe dans la classe mais n'est pas enregistré en base (`@Transient`, ou un getter sans champ) la passe, et échoue à la première requête. `validate(metamodel)` comble ce trou : pour chaque chemin, il demande à JPA si chaque champ est enregistré.

```java
JpaUrlQuery<Order> declaration = JpaUrlQuery.of(Order.class)…build();
declaration.validate(entityManagerFactory.getMetamodel());
```

Le module Spring MVC l'appelle pour toi à la première utilisation d'une déclaration, si l'application a une seule `EntityManagerFactory`. Un champ non enregistré est alors refusé avec un message de la bibliothèque : `filter note: 'note' is not a mapped attribute of Order`.

- **Vérifié :** les chemins que tu écris en texte : `property("city", "customer.address.city")`, `contains("companyName")` et les autres règles de la bibliothèque, `count("details")` et les autres valeurs.
- **Non vérifié :** une condition que tu écris en code (`spec(…)`, une lambda) : la bibliothèque ne peut pas lire dedans. Un champ inconnu y reste refusé à la première requête, avec le message de JPA.

## Les filtres

| Déclaration | URL |
|---|---|
| `property("status")` | `filter[status]=SHIPPED` |
| `property("freight").operators(GREATER_THAN)` | `filter[freight]=30`, `filter[freight][gt]=30` |
| `property("country", "customer.address.country")` | `filter[country]=France` |
| `property("customer", "customer.id").separator(";")` | `filter[customer]=ALFKI;BONAP` |
| `property("freight_over", "freight").compare(GREATER_THAN)` | `filter[freight_over]=30` |
| `rule("search", anyMatch(contains("customer.companyName"), contains("employee.lastName")))` | `filter[search]=ha` |
| `rule("place", new PlaceRule())` | `filter[place]=France:Lyon` |
| `rule("shipped", spec(SHIPPED))` | `filter[shipped]=1` |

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

Les options s'enchaînent sur l'entrée qu'elles suivent : `property("customer", "customer.id").operators(CONTAINS).separator(";")`. Elles s'appliquent à un filtre seulement : un tri ou une relation ne les accepte pas.

### Une comparaison par nom

`compare(…)` fixe la comparaison d'un filtre : `property("freight_over", "freight").compare(GREATER_THAN)`, `property("company", "customer.companyName").compare(CONTAINS)`. L'URL est alors `filter[freight_over]=30` et `filter[company]=fruit`, sans crochets. La comparaison est l'une de `IS`, `IS_NOT`, `GREATER_THAN`, `AT_LEAST`, `LESS_THAN`, `AT_MOST`, `CONTAINS`, `STARTS_WITH`, `ENDS_WITH` ; `BETWEEN` et les autres qui demandent plusieurs valeurs sont refusées. `compare(…)` ne se combine pas avec `operators(…)` ni `separator(…)`.

### Recherche sur plusieurs champs

`anyMatch(…)` relie ses membres par `or`, `allMatch(…)` par `and`. Les membres sont `eq`, `ne`, `gt`, `gte`, `lt`, `lte`, `contains`, `starts` et `ends`, chacun avec le chemin d'un champ en texte. La valeur de l'URL va à chaque membre : `filter[search]=ha` cherche `ha` dans le nom de la société ou dans le nom de famille de l'employé.

### Ta propre règle

Une règle à toi est une `JpaFilterRule<T>` : la porte du module JPA. Chaque module de base a la sienne (un module jOOQ aurait une `JooqFilterRule`).

- Elle reçoit le texte de l'URL et rend une `Specification` de Spring Data, écrite en JPA : rien n'est interdit, et c'est le moyen d'utiliser une `Specification` que tu as déjà. `spec(SHIPPED)` fait une règle d'une `Specification` constante ; `by(raw -> specification)` en fait une d'une lambda (la lambda a besoin de `by`, qui dit à Java que c'est une `JpaFilterRule`). Une règle est une classe quand elle mérite un nom : `new PlaceRule()` dans l'exemple.
- `JpaRules.anyMatch(…)` et `JpaRules.allMatch(…)` relient des règles par `or` et `and` : `rule("done", anyMatch(spec(SHIPPED), spec(CANCELLED)))`.
- Pour une condition simple, `byCondition(…)` écrit la règle avec les mots de la bibliothèque (section suivante), avec la conversion de la déclaration : `rule("not_shipped", byCondition((raw, conversion) -> field(Order::getShippedDate).isEmpty()))`. Une erreur de conversion dedans est un 422 sur `filter.not_shipped`. Une lambda à deux arguments passe toujours par `byCondition(…)` : écrite seule dans `rule(…)`, Java ne la distingue pas de la règle d'une relation.
- Une règle n'accepte que la forme égalité : `filter[place][gt]=…` est un 400.

`FilterRule<T>`, l'interface derrière `anyMatch(contains(…), contains(…))` et `byCondition(…)`, est ce que la bibliothèque fournit. Tu n'as pas besoin d'en écrire une.

## Les valeurs

- Plusieurs valeurs : `filter[status]=SHIPPED,NEW`, ou le paramètre répété (`filter[status]=SHIPPED&filter[status]=NEW`), ou `filter[status][]=SHIPPED&filter[status][]=NEW`.
- Le séparateur est la virgule. `separator(";")` donne à un champ son propre séparateur : une valeur peut alors contenir une virgule.
- Une valeur vide (`filter[status]=`) est ignorée. Une comparaison qui ne découpe pas (`gt`, une règle…) garde la dernière valeur d'un paramètre répété. `contains`, `starts` et `ends` acceptent plusieurs valeurs : une ligne correspond si l'une d'elles correspond (`filter[city][contains]=ar,on`).
- Une valeur est convertie vers le type de la propriété : `String`, `Integer`, `Long`, `Short`, `Byte`, `Double`, `Float`, `BigDecimal`, `BigInteger`, `Boolean` (`true` ou `false`), `Character`, `UUID`, une énumération (par son nom), et les dates et heures ISO 8601 (`LocalDate`, `LocalTime`, `LocalDateTime`, `OffsetDateTime`, `ZonedDateTime`, `Instant`). Une valeur qui ne se convertit pas donne un 422. Un autre type demande une `Conversion` donnée à la déclaration par `.conversion(…)`.

## Écrire une condition

Dans `byCondition(…)`, `field(getter)` désigne un champ de l'entité ; on le compare avec les mots du tableau. Une condition ne dépend d'aucune base : le module de la base la traduit.

| Mot | Exemple |
|---|---|
| `is`, `isNot`, `in` | `field(Order::getStatus).is(OrderStatus.SHIPPED)` |
| `greaterThan`, `lessThan`, `atLeast`, `atMost`, `between` | `field(Order::getOrderDate).atLeast(day)` |
| `contains`, `startsWith`, `endsWith` | `field(Customer::getCompanyName).startsWith("Ha")` |
| `isEmpty`, `isNotEmpty` | `field(Order::getShippedDate).isEmpty()` |
| `and`, `or` | `field(Order::getShippedDate).isEmpty().or(field(Order::getFreight).greaterThan(new BigDecimal("60")))` |

Ces mots sont ceux des comparaisons de l'URL, et pas plus. Ce qu'ils ne disent pas s'écrit avec une `JpaFilterRule`.

## Les tris

- `sortable(property("order_date"), property("freight"))` : dans l'URL, `sort=-order_date,freight` (le signe moins donne l'ordre décroissant). `property("company", "customer.companyName")` donne un nom différent du chemin.
- `defaultSort("-order_date")` s'applique quand `sort` est absent. `query.sort()` est un `Sort` de Spring.
- Un tri peut traverser des relations vers une seule entité, pas une liste : la déclaration est refusée.
- Un tri à toi est une `JpaSortRule<T>` : `sortable(rule("name_length", (root, cb, ascending) -> …))` reçoit la racine de la requête, le `CriteriaBuilder` de JPA et le sens, et rend un ordre JPA. Quand un tel tri est demandé, l'ordre est appliqué par `where()` et `query.sort()` est vide. Les tris à toi passent avant les tris ordinaires, quel que soit leur ordre dans l'URL.

## Les relations

- `includable(property("customer"))` : dans l'URL, `include=customer`. La relation est chargée avec les lignes par `query.where()`, et pas par la requête de comptage.
- `includable(property("details"))` : une relation vers une liste est chargée de la même façon, dans la même requête, et la page garde le nombre de lignes demandé. Plusieurs listes sont chargées ensemble quand ce sont des `Set` : Hibernate ne charge pas deux `List` dans une même requête.
- Un chemin de plusieurs niveaux est aussi une relation : `includable(property("details_product", "details.product"))`. Les chemins qui commencent pareil partagent leurs jointures.
- Un filtre sur une relation et le chargement de cette même relation ne se restreignent pas : `filter[product]=Chai&include=details` garde les commandes qui ont une ligne pour Chai, et charge toutes leurs lignes.
- Une relation à toi est une `JpaIncludeRule<T>` : `includable(rule("shipped_orders", SHIPPED_ORDERS))`, où `SHIPPED_ORDERS` est une variable de type `JpaIncludeRule<Customer>` dont la lambda `(root, cb) -> …` reçoit la racine et le `CriteriaBuilder`, et ajoute le chargement (la lambda a besoin d'une variable : écrite seule dans `rule(…)`, Java ne la distingue pas d'une règle de filtre). La requête devient `distinct`. Une condition sur la jointure de chargement (`join.on(…)`) restreint la collection chargée dans l'entité : ne modifie pas et n'enregistre pas cette entité. Pour garder la collection complète intacte, mappe la liste restreinte comme une relation à part, par exemple avec `@SQLRestriction("status = 'SHIPPED'")`, et déclare-la comme n'importe quelle relation.

## Choisir les colonnes

`selectable(…)` liste les champs que le client peut demander avec `fields`. Ses entrées se fabriquent comme les autres : `property(nom)` ou `property(nom, chemin)`.

```java
JpaUrlQuery.of(Order.class)
        .selectable(
                property("id"),
                property("order_date"),
                property("freight"),
                property("status"))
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

Une relation demandée par `include` peut avoir sa propre liste de colonnes. Le premier argument de `selectable` est le nom de la relation, tel qu'il est déclaré dans `includable(…)` ; les entrées sont des champs de l'entité liée.

```java
JpaUrlQuery.of(Order.class)
        .includable(property("customer"))
        .selectable(
                property("id"),
                property("freight"))
        .selectable("customer",
                property("id"),
                property("company_name", "companyName"))
```

| Dans l'URL | Sens |
|---|---|
| `include=customer&fields=id,freight&fields[customer]=id,company_name` | `id` et `freight` de la commande, `id` et `company_name` de son client, en une requête |
| `include=customer&fields[customer]=id` | pas de `fields` : la commande lit tous les champs déclarés dans `selectable(…)`, plus l'`id` du client |
| `fields[customer]=id` | pas d'`include=customer` : vérifié, puis écarté |
| `include=customer&fields[customer]=garbage` | 400 : `undeclared parameter: fields[customer]=garbage; allowed: company_name, id` |
| `fields[details]=quantity` | 400 : `undeclared parameter: fields[details]; allowed: customer` |

- La relation a un seul nom dans l'URL, celui d'`include` : `include=customer` et `fields[customer]`.
- Seule une relation vers une seule entité peut avoir des colonnes, sur un niveau ou plusieurs (`property("manager", "employee.manager")`). Une relation vers une liste, une relation à toi, ou un nom absent d'`includable(…)` est refusé à la construction de la déclaration : une liste répéterait les lignes de la commande.
- Les champs d'une relation suivent les mêmes règles que les autres : attributs simples de l'entité liée, sans chemin, sans doublon. L'ordre de `selectable` et d'`includable` n'a pas d'importance.
- `include=customer` seul n'ajoute aucune colonne : les colonnes d'une relation ne sont lues que si `fields[customer]` les demande.
- Dans le résultat, les colonnes d'une relation s'appellent `relation.champ`, par exemple `customer.company_name`.

## Calculer des valeurs

Une valeur est un nombre calculé en SQL et ajouté à chaque ligne : combien de lignes a une commande, la somme de leurs quantités, le prix le plus haut. Elle se déclare dans `includable(…)` comme une règle, `rule(nom, fonction(chemin))`, avec les fonctions de `JpaValueRules` : `count`, `sum`, `min`, `max`, `avg` et `exists`. Le client la demande avec `include`, comme une relation.

```java
JpaUrlQuery.of(Order.class)
        .includable(
                property("details"),
                rule("details_count", JpaValueRules.count("details")),
                rule("quantity_total", JpaValueRules.sum("details.quantity")),
                rule("max_price", JpaValueRules.max("details.unitPrice")),
                rule("has_big_line", JpaValueRules.exists("details").where(BIG_LINE)))
```

| Dans l'URL | Sens |
|---|---|
| `include=details_count` | le nombre de lignes de chaque commande |
| `include=details,details_count` | les lignes sont chargées (requête d'entités) et la valeur est demandée |
| `include=nope` | 400 : `undeclared parameter: include=nope; allowed: details, details_count, has_big_line, max_price, quantity_total` |

- Le chemin traverse des relations, vers une liste ou vers une seule entité, à n'importe quelle profondeur : `sum("subordinates.orders.details.quantity")`. `count` finit sur une relation ou sur une collection de valeurs (`count("tags")`) ; `sum` et `avg` finissent sur un nombre ; `min` et `max` finissent sur un nombre, une date ou un texte (`min("customer.companyName")`).
- Le chemin doit traverser une relation : `max("orderDate")` sur une commande est refusé à la construction de la déclaration (`max needs a path through a relation: orderDate`), comme `sum("details")` (`sum needs an attribute, not a relation: details`), `sum("customer.companyName")` (`sum needs a number: customer.companyName`) et un chemin qui n'existe pas (le `No property … found for type …` habituel).
- `.where(condition)` ne compte que les lignes qui correspondent. La condition est une `PredicateSpecification<OrderDetail>` de Spring Data, écrite avec la racine des lignes comptées : `(line, cb) -> cb.greaterThanOrEqualTo(line.<Integer>get("quantity"), 10)`. Elle peut tester le genre d'une entité d'un arbre d'héritage : `product.type()`. `where` rend une nouvelle règle : celle sur laquelle on l'appelle ne change pas.
- Sur un ensemble vide, `count` vaut 0 et `exists` faux ; `sum`, `min`, `max` et `avg` valent `null`.
- Une valeur et une relation ne peuvent pas partager un nom (`include declared twice: details`). Un `includable` qui finit sur un attribut (`property("name", "customer.companyName")`) est refusé : `an include must be a relation: name`.
- Une valeur n'est pas une colonne et ne charge rien. La bibliothèque ne calcule rien elle-même : `query.valueSelections(root, cq, cb)` donne les sélections JPA et [Exécuter](/fr/execute#ajouter-des-valeurs-calculees) montre la requête.
- Une valeur compte toutes les lignes de la base : un filtre de la session Hibernate (`@Filter`) ne la restreint pas.
- Dans un dépôt Spring Data, `count` et `exists` sont des méthodes de l'interface et masquent celles d'un import statique : écris `JpaValueRules.count(…)`, comme ci-dessus.

### Ta propre valeur

Une valeur à toi est une `JpaValueRule<T>` : une lambda `(root, context) -> expression` qui rend n'importe quelle expression JPA. `context.builder()` est le `CriteriaBuilder` et `context.query()` la requête, pour une sous-requête à toi. La lambda a besoin d'une variable : écrite seule dans `rule(…)`, Java ne peut pas la distinguer d'une règle de filtre ou d'une relation à toi.

```java
JpaValueRule<Order> state = (order, context) -> context.builder().<String>selectCase()
        .when(context.builder().isNull(order.get("shippedDate")), "open")
        .otherwise("shipped");

JpaUrlQuery.of(Order.class).includable(rule("state", state))
```

### Les valeurs d'une relation

La seconde forme de `includable` prend le nom d'une relation, tel que déclaré dans `includable(property(…))`, et les valeurs de chacun de ses éléments :

```java
JpaUrlQuery.of(Customer.class)
        .includable(property("orders"))
        .includable("orders",
                rule("details_count", JpaValueRules.count("details")),
                rule("max_price", JpaValueRules.max("details.unitPrice")))
```

Dans l'URL, le nom est la relation puis la valeur : `include=orders,orders.details_count,orders.max_price`. Une valeur de la racine et une valeur d'une relation peuvent porter le même nom.

- La relation est une relation vers une liste ou vers une seule entité. Une relation non déclarée (`values of an undeclared relation: orders`) ou à toi (`values of a relation of your own: shipped_orders`) est refusée à la construction de la déclaration. Une entrée qui n'est pas une valeur est refusée aussitôt (`only values can be declared under a relation: orders`).
- Une valeur d'une relation qui n'est pas dans le même `include` est validée puis ignorée, comme `fields[customer]` sans `include=customer`.
- Une valeur inconnue est un 400 qui liste tous les noms : `undeclared parameter: include=orders.nope; allowed: orders, orders.details_count, orders.max_price, shipped_orders`.
- Les valeurs des éléments sont lues par l'application dans une seconde requête ([Exécuter](/fr/execute#les-valeurs-des-elements-d-une-relation)) : `query.relationValues()` et `query.valueSelections(relation, root, cq, cb)`.

## Ignorer ce qui n'est pas déclaré

Par défaut, un filtre, un tri ou une relation que la déclaration ne liste pas est un 400. Une déclaration peut les écarter à la place, un type à la fois :

```java
JpaUrlQuery.of(Order.class)
        .filterable(property("status"))
        .sortable(property("order_date"))
        .includable(property("customer"))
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
