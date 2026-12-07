# Exceptions : quand l'URL est refusée

Quand le client écrit dans l'URL quelque chose que ta déclaration n'autorise pas, ton contrôleur n'est pas appelé : une exception `QueryException` est levée à la place. Ton gestionnaire d'erreurs la transforme en réponse HTTP. Il y a deux sortes de refus :

- **400** : le client a écrit un nom, une comparaison ou un mot que ta déclaration n'a pas, ou un crochet mal écrit. Exemple : `filter[debtor]=57`, alors que `debtor` n'est pas déclaré.
- **422** : le nom est déclaré, mais la valeur ne peut pas être lue. Exemple : `filter[order_date]=hier`, alors que `order_date` est une date.

Les exemples viennent de la déclaration de la page [Filtres](/fr/filters#la-declaration-de-cette-page). Dans cette déclaration, `status` est une énumération (`NEW`, `SHIPPED`, `CANCELLED`), `order_date` et `shipped_date` sont des dates, `freight` est un nombre décimal et `city` est un texte.

## La réponse que le client reçoit

Dans ton gestionnaire, `status()` donne le code HTTP (400 ou 422) et `parameter()` donne le paramètre refusé. Le gestionnaire de [Démarrer](/fr/start-jpa#_6-repondre-quand-l-url-est-refusee) renvoie une réponse au format `ProblemDetail` de Spring. Pour `filter[debtor]=57` :

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

Un 400 est une `UnknownParameterException`, un 422 une `InvalidFilterValueException`. Tu peux les traiter à part.

## 400 : ce que la déclaration ne contient pas

Le message d'un 400 donne ce qui est permis, trié, avec les noms que le client écrit dans l'URL (jamais les champs de l'entité). Il écrit `allowed: none` quand la déclaration n'a rien de cette sorte.

**Un nom que la déclaration n'a pas.** La déclaration est la liste de ce que le client a le droit de demander : tout autre nom est refusé.

| Le client écrit | Le message |
|---|---|
| `filter[debtor]=57` | `undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street` |
| `sort=nope` | `undeclared parameter: sort=nope; allowed: order_date` |
| `include=nope` | `undeclared parameter: include=nope; allowed: customer` |
| `fields=garbage` | `undeclared parameter: fields=garbage; allowed: freight, id, order_date, shipped_date, status` |

Avec `sort=order_date,nope`, l'URL entière est refusée : le message nomme `nope`. `fields` n'est refusé que si `declaration()` déclare `selectables` (page [Colonnes](/fr/columns)). Sans `selectables`, `fields` n'a aucun effet : il n'est pas refusé.

**Une comparaison que le champ n'accepte pas.** Le type du champ, `operators` ou `compare` limite les comparaisons permises.

| Le client écrit | Pourquoi | Le message |
|---|---|---|
| `filter[status][gt]=NEW` | une énumération n'a pas de « plus grand que » | `undeclared parameter: filter[status][gt]; allowed: eq, in, ne, null` |
| `filter[freight][lt]=30` | `operators(GREATER_THAN)` a retiré `[lt]` | `undeclared parameter: filter[freight][lt]; allowed: eq, gt` |
| `filter[freight_over][gt]=30` | `compare(GREATER_THAN)` fixe la comparaison : le client n'écrit pas de crochets | `undeclared parameter: filter[freight_over][gt]; allowed: none` |

**Un filtre à travers une relation multiple.** Un filtre qui traverse une relation multiple demande un mot après le nom : `[some]`, `[none]` ou `[every]` (page [Relations](/fr/relations#filtrer-a-travers-une-relation-multiple)). Avec `bind("product", "details.product.name")` :

| Le client écrit | Pourquoi | Le message |
|---|---|---|
| `filter[product]=Chai` | le mot manque | `undeclared parameter: filter[product]; allowed: every, none, some` |
| `filter[product][any]=Chai` | ce mot n'existe pas | `undeclared parameter: filter[product][any]; allowed: every, none, some` |
| `filter[status][some]=NEW` | `status` ne traverse aucune relation multiple | `undeclared parameter: filter[status][some]; allowed: none` |

**Un crochet mal écrit.** `filter[customer`, `filter[]`, `filter[customer][eq][extra]`, `sort[]`, `include[]` et `fields[customer][x]` ne désignent aucun nom permis. Ils sont refusés. Sinon la réponse ne serait pas filtrée, et le client croirait qu'elle l'est.

Les filtres, tris et relations inconnus peuvent être ignorés au lieu d'être refusés : voir [Paramètres inconnus](/fr/ignore-unknown). Une colonne inconnue de `fields` est toujours refusée.

## 422 : une valeur refusée

Le paramètre d'un 422 s'écrit `filter.nom`, par exemple `filter.order_date`. Le message dit pourquoi.

**La valeur n'a pas la forme du type du champ.** Le client écrit du texte dans l'URL. Ce texte doit avoir la forme du type du champ, sinon il est refusé :

| Le client écrit | Le type du champ | Le message |
|---|---|---|
| `filter[order_date]=2026-7-1` | date : seul `2026-07-01` est lu | `unreadable value: 2026-7-1` |
| `filter[order_date]=2026-02-30` | date : ce jour n'existe pas | `unreadable value: 2026-02-30` |
| `filter[order_date]=2026-07-01T10:00:00` | date : une heure en plus est refusée | `unreadable value: 2026-07-01T10:00:00` |
| `filter[freight][gt]=abc` | nombre | `unreadable value: abc` |
| `filter[status]=new` | énumération : le nom exact de la constante, majuscules comprises | `unreadable value: new` |
| `filter[status]=LOST` | énumération : `LOST` n'est pas une constante | `unreadable value: LOST` |
| `filter[shipped_date][null]=maybe` | `[null]` lit un booléen : `true`, `1`, `yes`, `on`, ou `false`, `0`, `no`, `off` | `unreadable value: maybe` |

Pour un `Double` ou un `Float`, `NaN` et l'infini sont aussi refusés. Les dates et les heures se lisent selon le type du champ, au format ISO 8601 : `LocalDate` `2026-07-01`, `LocalTime` `10:00:00`, `LocalDateTime` `2026-07-01T10:00:00` (sans fuseau), `Instant` `2026-07-01T10:00:00Z`, `OffsetDateTime` et `ZonedDateTime` avec leur décalage, par exemple `2026-07-01T10:00:00+01:00`.

**Le nombre de valeurs ne convient pas à la comparaison.**

| Le client écrit | Pourquoi | Le message |
|---|---|---|
| `filter[order_date][between]=2026-02-01` | `[between]` demande deux valeurs | `expected two values: from,to` |
| `filter[order_date][between]=2026-03-31,2026-02-01` | la plus petite borne vient en premier | `expected from before to: 2026-03-31,2026-02-01` |
| `filter[freight][gt]=30&filter[freight][gt]=40` | `[gt]` compare à une seule valeur | `expected one value` |
| `filter[city]=,` | il ne reste aucune valeur entre les séparateurs | `no value between the separators` |

**Un caractère nul dans la valeur.** `filter[city]=a%00b` est refusé avec `a value cannot contain the NUL character`.

**Une règle à toi.** Une règle comme « une période de 31 jours au plus » ne dépend pas du type du champ. Tu l'écris dans un filtre à toi, avec `.validate(…)` ou en levant une `IllegalArgumentException` : le client reçoit un 422 avec ton message. Voir [Écrire ton propre filtre](/fr/custom-filters#valider-toi-meme-validate). Une valeur refusée par un filtre Hibernate (`hibernateFilter`) donne aussi un 422.

## Ce qui n'est pas refusé

Seuls `filter[…]`, `sort`, `include`, `fields` et `fields[…]` sont vérifiés. Le reste n'est pas refusé :

- les autres paramètres : `page` et `size` sont lus par Spring Data avec JPA, ton code les lit avec jOOQ ; `foo=bar` reste à ton contrôleur ;
- `filter=France`, sans crochets : ce n'est pas un filtre, et la réponse n'est pas filtrée ;
- une valeur vide, `filter[status]=` : elle ne filtre rien ;
- `sort=` vide.

## Une faute dans ton code

Une faute dans `declaration()` elle-même, comme deux filtres avec le même nom, n'est ni un 400 ni un 422 : l'application refuse de démarrer. Voir [Ce qui est vérifié au démarrage](/fr/declare#ce-qui-est-verifie-au-demarrage).
