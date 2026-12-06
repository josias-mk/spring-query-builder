# Paramètres inconnus : `ignoreUnknown…`

Par défaut, un filtre, un tri ou une relation qui n'est pas dans `urlQuery()` donne une erreur 400. C'est voulu : le client apprend tout de suite qu'il demande quelque chose qui n'existe pas, au lieu de recevoir une réponse non filtrée sans le savoir.

Parfois, tu préfères ignorer ce qui est inconnu. Par exemple, une ancienne version de ton application mobile envoie encore `filter[old_field]=1`, et tu ne veux pas la casser. Trois réglages le permettent, un pour chaque sorte de paramètre.


## La déclaration de cette page

Les réglages s'ajoutent à la déclaration, avant `build()`. `model` est `Jpa.model(Order.class)` avec JPA et `Jooq.model(orders)` avec jOOQ. Le contrôleur et `OrderResponse` sont ceux de [Démarrer avec JPA](/fr/start-jpa) ou de [Démarrer avec jOOQ](/fr/start-jooq).

```java
UrlQuery.of(model)
        .filterables(
                bind("status"),
                bind("order_date"))
        .sortables(
                bind("order_date"),
                bind("freight"))
        .includables(
                bind("customer"))
        .defaultSort("-order_date")
        // an unknown name in filter[...] is dropped instead of answering 400
        .ignoreUnknownFilters()
        // same for sort
        .ignoreUnknownSorts()
        // same for include
        .ignoreUnknownIncludes()
        .build();
```

## Ce que fait chaque réglage

- `ignoreUnknownFilters()` ignore un filtre inconnu. `filter[old_field]=1&filter[status]=NEW` rend les trois commandes nouvelles (12, 9 et 4), comme `filter[status]=NEW` seul.
- `ignoreUnknownSorts()` ignore un tri inconnu. `sort=garbage` utilise le tri par défaut : les commandes 12, 11, 10, de la plus récente à la plus ancienne. Dans `sort=freight,garbage`, le tri connu s'applique : les commandes 11, 4, 3, des frais de port les plus bas aux plus hauts. Le tri par défaut ne s'applique que s'il ne reste aucun tri connu.
- `ignoreUnknownIncludes()` ignore une relation inconnue. `include=garbage,customer` charge quand même le client.

Chaque réglage ne vaut que pour sa sorte de paramètre. Avec `ignoreUnknownFilters()` seul, `sort=garbage` reste une erreur 400.

Un nom mal écrit avec des crochets, comme `filter[status][eq][x]`, suit le même réglage : il est ignoré ici, et refusé sans le réglage.

## Ce qui reste refusé

Ces réglages ignorent seulement les noms inconnus. Un nom connu reste vérifié :

- une valeur illisible d'un filtre connu : `filter[order_date]=pas-une-date` répond par une erreur 422, `unreadable value: pas-une-date` ;
- une comparaison interdite sur un filtre connu : `filter[status][gt]=NEW` répond par une erreur 400.

Une colonne inconnue dans `fields` reste toujours refusée quand `urlQuery()` déclare `selectables`. Aucun réglage ne l'ignore : voir [Colonnes](/fr/columns).
