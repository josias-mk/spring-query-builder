# Ce que l'URL peut demander : `urlQuery()`

Pour chaque entité que ton API expose, tu écris une fois la déclaration de ce que le client de l'API a le droit de demander dans l'URL : quels filtres, quels tris, quelles relations, quelles colonnes. Cette déclaration est un `UrlQueryDeclaration`. Tout ce qu'elle ne contient pas est refusé.

## Les parties d'une déclaration

`UrlQuery.of(model)` commence la déclaration. `model` dit à partir de quoi la déclaration est lue : `Jpa.model(Order.class)` pour une entité JPA, `Jooq.model(orders)` pour une table jOOQ. Le code complet est dans [Ce que l'URL peut demander avec JPA](/fr/declare-jpa) et [avec jOOQ](/fr/declare-jooq). Chaque méthode ajoute une sorte de demande :

- `filterables(…)` : les filtres, `filter[nom]=valeur`. Voir [Filtres](/fr/filters).
- `sortables(…)` : les tris, `sort=nom`. Voir [Tris](/fr/sorts).
- `includables(…)` : les relations à charger et les calculs, `include=nom`. Voir [Relations](/fr/relations) et [Calculs](/fr/computations).
- `selectables(…)` : les colonnes à lire, `fields=nom`. Voir [Colonnes](/fr/columns).

Dans les arguments de ces méthodes, `bind("nom")` ou `bind("nom", "chemin")` relie le nom que le client écrit au champ de l'entité. `custom("nom", …)` y ajoute ton propre code. `build()` termine la déclaration. Le résultat ne change plus et sert à tous les appels.

Dans un nom, un point veut toujours dire « à travers une relation ». Un nom avec un point est donc le chemin lui-même : `bind("customer.address.city")` donne `filter[customer.address.city]=Lyon`. Un nom différent de son chemin ne peut pas contenir de point, et un nom à toi (`custom("nom", …)`, un calcul) non plus. `bind("customer.name", "customer.companyName")` empêche l'application de démarrer avec le message `a name with a dot must be the path itself: customer.name` ; écris `bind("customer_name", "customer.companyName")`.

## Plusieurs déclarations pour une même entité : `@Declaration`

Deux routes peuvent exposer les mêmes commandes avec des droits différents. Dans Northwind, un partenaire peut seulement trier les commandes par date. Le personnel peut filtrer par statut et trier par frais de port.

Chaque déclaration de plus porte un nom, donné par `@Declaration("nom")` sur une méthode qui rend un `UrlQueryDeclaration`. Le paramètre du contrôleur choisit la déclaration par ce nom, avec la même annotation. La méthode peut être dans n'importe quel bean de l'application : le dépôt, le contrôleur, ou une classe `@Component` à toi. Elle ne prend aucun argument. Un nom est unique pour une même entité ou une même table, dans toute l'application. Le code est dans [avec JPA](/fr/declare-jpa#une-declaration-nommee) et [avec jOOQ](/fr/declare-jooq#une-declaration-nommee).

## Ce qui est vérifié au démarrage

Quand l'application démarre, la bibliothèque appelle toutes les méthodes `urlQuery()` et `@Declaration`, et vérifie chaque déclaration. Une faute empêche l'application de démarrer, avec un message qui nomme la méthode fautive :

- deux déclarations avec le même nom pour la même entité :
  ```
  IllegalStateException: two declarations named 'partner' for com.example.northwind.order.Order: com.example.northwind.order.StaffOrderController.staffQuery() and com.example.northwind.order.OrderRepository.partnerQuery()
  ```
- une déclaration mal construite, par exemple deux filtres avec le même nom :
  ```
  IllegalStateException: com.example.northwind.order.StaffOrderController.staffQuery(): filter declared twice: status
  ```
- une méthode `@Declaration` qui prend un argument ou ne rend pas un `UrlQueryDeclaration` ;
- deux dépôts de la même entité qui ont chacun une `urlQuery()`, sans que l'un soit `@Primary` ;
- un chemin qui n'existe pas dans l'entité : `"customer.adress.city"` donne `No property 'adress' found for type 'Customer'; Did you mean 'address'`.

Chaque paramètre `ParsedQuery` d'un contrôleur doit trouver sa déclaration. Un nom demandé par `@Declaration("nom")` mais écrit nulle part empêche l'application de démarrer, avec un message qui nomme la méthode du contrôleur et dit où ajouter la déclaration.

## Sans Spring MVC

Le contrôleur reçoit `query` grâce au module web. Ailleurs, par exemple dans un traitement planifié ou dans une route fonctionnelle de Spring (`RouterFunction`, où tu écris `declaration.read(request.params())`, avec `declaration` ta déclaration et `request` la `ServerRequest`), tu lis les paramètres toi-même avec `read(…)`, qui prend un dictionnaire : chaque nom avec sa liste de valeurs, comme dans l'URL. `read` vérifie et refuse exactement comme pour un appel HTTP. Le code est dans [Ce que l'URL peut demander avec JPA](/fr/declare-jpa#sans-spring-mvc).
