# Erreurs 400 et 422

Quand l'URL demande quelque chose que `urlQuery()` ne permet pas, la bibliothèque refuse l'appel avant toute requête SQL. Ta méthode de contrôleur n'est pas appelée. Le client reçoit l'une de deux erreurs :

- **400** : il demande un nom ou une comparaison qui n'est pas permis.
- **422** : le nom est permis, mais la valeur ne se lit pas.

Toutes les réponses de cette page viennent du code de la page [Filtres](/fr/filters#la-declaration-de-cette-page), avec le gestionnaire d'erreurs de [Démarrer](/fr/start-jpa#_6-repondre-quand-l-url-est-refusee).

## Le format de la réponse

La bibliothèque lève une `UrlQueryException`. Elle porte deux informations : `status()`, le code HTTP à renvoyer (400 ou 422), et `parameter()`, le paramètre en faute. Le gestionnaire de [Démarrer](/fr/start-jpa#_6-repondre-quand-l-url-est-refusee) en fait une réponse au format `ProblemDetail` de Spring. Par exemple, pour `filter[debtor]=57` :

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

L'exception a deux formes, que tu peux traiter à part si tu veux : `UnknownParameterException` pour un 400, `InvalidFilterValueException` pour un 422.

## 400 : ce qui n'est pas permis

Le message d'un 400 donne la liste de ce qui est permis, triée. Ce sont les noms de l'URL, jamais les champs de l'entité. Si ton gestionnaire met le message dans la réponse, comme celui de l'exemple, le client voit cette liste.

| L'URL | Le message |
|---|---|
| un filtre inconnu : `filter[debtor]=57` | `undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street` |
| une comparaison que le type refuse : `filter[status][gt]=NEW` | `undeclared parameter: filter[status][gt]; allowed: eq, in, ne, null` |
| une comparaison retirée par `operators` : `filter[freight][lt]=30` | `undeclared parameter: filter[freight][lt]; allowed: eq, gt` |
| un tri inconnu : `sort=nope` | `undeclared parameter: sort=nope; allowed: order_date` |
| une relation ou un calcul inconnu : `include=nope` | `undeclared parameter: include=nope; allowed: customer` |

Une colonne inconnue est aussi un 400, quand `urlQuery()` déclare `selectables`. Avec le code de la page [Colonnes](/fr/columns), `fields=garbage` répond `undeclared parameter: fields=garbage; allowed: freight, id, order_date, shipped_date, status`. Sans `selectables`, comme dans le code de la page Filtres, la bibliothèque laisse `fields` de côté.

Un nom mal écrit avec des crochets est aussi un 400, au lieu d'être ignoré : `filter[customer`, `filter[]`, `filter[customer][eq][extra]`, `sort[]`, `include[]`, `fields[customer][x]`. Les tests de la bibliothèque vérifient chacun de ces cas.

Les filtres, tris et relations inconnus peuvent être ignorés au lieu d'être refusés : voir [Paramètres inconnus](/fr/ignore-unknown). Une colonne inconnue est toujours refusée.

## 422 : une valeur qui ne se lit pas

Le paramètre en faute d'un 422 s'écrit `filter.nom`, par exemple `filter.order_date`.

| L'URL | Le message |
|---|---|
| une date mal écrite : `filter[order_date]=2026-7-1` | `unreadable value: 2026-7-1` |
| une date qui n'existe pas : `filter[order_date]=2026-02-30` | `unreadable value: 2026-02-30` |
| un nombre illisible : `filter[freight][gt]=abc` | `unreadable value: abc` |
| un nombre qui n'est pas fini : `filter[freight]=NaN` | `unreadable value: NaN` |
| `[between]` sans exactement deux valeurs : `filter[order_date][between]=2026-02-01` | `expected two values: from,to` |
| `[null]` avec autre chose qu'un booléen : `filter[shipped_date][null]=maybe` | `unreadable value: maybe` |
| une comparaison à une valeur, répétée : `filter[freight][gt]=30&filter[freight][gt]=40` | `expected one value` |
| seulement des séparateurs : `filter[city]=,` | `no value between the separators` |
| une valeur inconnue d'une énumération : `filter[status]=LOST` | `unreadable value: LOST` |

Une valeur qui contient le caractère nul est aussi un 422 : la base de données la refuserait. Les tests de la bibliothèque le vérifient.

Une [règle métier](#une-regle-metier-sur-une-valeur) dans un filtre à toi donne aussi un 422.

## Les dates et les heures

Les dates et les heures s'écrivent au format ISO 8601 :

- une date : `2026-07-01` ;
- une date et une heure sans fuseau : `2026-07-01T10:00:00` ;
- un instant, avec son `Z` ou son décalage : `2026-07-01T10:00:00Z` ou `2026-07-01T10:00:00+01:00`.

`2026-7-1`, `01/07/2026` et `2026-02-30` donnent un 422.

## Une règle métier sur une valeur

Une règle comme « une période de 31 jours au plus » ne dépend pas du type du champ. Tu l'écris dans un filtre à toi, avec `.validate(…)` ou en levant une `IllegalArgumentException`. Le client reçoit un 422 avec ton message. Voir [Écrire ton propre filtre](/fr/custom-filters#valider-toi-meme-validate).

## Les paramètres que la bibliothèque ne lit pas

La bibliothèque lit seulement `filter[…]`, `sort`, `include`, `fields` et `fields[…]`. Les autres paramètres ne la regardent pas, et elle ne les refuse pas :

- `page` et `size` sont lus par Spring Data avec JPA ; avec jOOQ, ton code les lit ;
- un paramètre de ton application, comme `foo=bar`, est laissé à ton contrôleur ;
- `filter=France`, sans crochets, n'est pas un filtre de la bibliothèque : il est laissé de côté, et la réponse n'est pas filtrée.

## Une faute dans ton code

Une faute dans `urlQuery()` elle-même, comme deux filtres avec le même nom, n'est ni un 400 ni un 422 : l'application refuse de démarrer. Voir [Ce qui est vérifié au démarrage](/fr/declare#ce-qui-est-verifie-au-demarrage).
