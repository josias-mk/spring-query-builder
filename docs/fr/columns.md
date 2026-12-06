# Colonnes : `selectables`

Le client d'une API n'a pas toujours besoin de tous les champs. Une liste déroulante, par exemple, n'a besoin que du numéro et du statut des commandes. Avec le paramètre `fields`, le client choisit les colonnes à lire. La base de données ne lit alors que ces colonnes.

Un client veut le numéro, les frais de port et le statut des deux commandes les plus récentes. Il écrit :

```
GET /orders/columns?fields=id,freight,status&sort=-order_date&size=2
```

L'API répond :

```json
[{"id":12,"freight":70.00,"status":"NEW"},{"id":11,"freight":5.00,"status":"SHIPPED"}]
```

La requête SQL lancée ne lit que ces trois colonnes :

```sql
select o1_0.id,o1_0.freight,o1_0.status from orders o1_0 order by o1_0.order_date desc nulls last offset ? rows fetch first ? rows only
```

Cette page explique ce que le client écrit et ce qu'il reçoit : c'est pareil avec JPA et avec jOOQ. La façon de lire les colonnes dans ton code, et le code complet, sont dans [Colonnes avec JPA](/fr/columns-jpa) et [Colonnes avec jOOQ](/fr/columns-jooq).

## Choisir les colonnes : `fields`

Le client sépare les noms par une virgule. Les colonnes arrivent dans l'ordre de l'URL : `fields=status,id` rend `{"status":"NEW","id":12}`. Un nom écrit deux fois ne compte qu'une fois.

Sans `fields`, la requête lit toutes les colonnes de `selectables`, dans l'ordre où le dépôt les déclare. `GET /orders/columns?sort=-order_date&size=2` répond :

```json
[{"id":12,"order_date":"2026-07-15","shipped_date":null,"freight":70.00,"status":"NEW"},{"id":11,"order_date":"2026-07-01","shipped_date":"2026-07-04","freight":5.00,"status":"SHIPPED"}]
```

Une colonne sans valeur vaut `null`. `fields=id,shipped_date&filter[status]=NEW` rend les trois commandes nouvelles, qui n'ont pas encore de date d'expédition :

```json
[{"id":4,"shipped_date":null},{"id":9,"shipped_date":null},{"id":12,"shipped_date":null}]
```

Les filtres et les tris s'appliquent aussi aux colonnes qui ne sont pas lues. Dans `fields=id,shipped_date&filter[status]=NEW`, `status` filtre les commandes sans être dans le résultat.

Un nom qui n'est pas dans `selectables` donne une erreur 400. `fields=customer` répond :

```json
{"detail":"undeclared parameter: fields=customer; allowed: freight, id, order_date, shipped_date, status","instance":"/orders/columns","status":400,"title":"Bad Request","parameter":"fields=customer"}
```

Ce refus vaut toujours, même avec `ignoreUnknownFilters()` et les autres réglages de [Paramètres inconnus](/fr/ignore-unknown).

Une colonne est un champ rangé dans une colonne de la table, quel que soit son type : un texte, un nombre, une date, une énumération. Une relation (`customer`), une relation multiple (`details`) ou un chemin à travers une relation (`customer.companyName`) ne peuvent pas être dans `selectables`. Pour lire une colonne du client, utilise [les colonnes d'une relation](#les-colonnes-d-une-relation-fields-relation). Ces fautes, comme une colonne écrite deux fois, sont des [erreurs dans `urlQuery()`](/fr/filters#une-erreur-dans-urlquery). Ce qui compte comme colonne dépend de ton outil : voir [avec JPA](/fr/columns-jpa#ce-qui-compte-comme-colonne).

## Les colonnes d'une relation : `fields[relation]`

Le client de l'API peut aussi lire des colonnes du client Northwind de chaque commande. Il demande la relation avec `include`, puis ses colonnes avec `fields[customer]` :

```
GET /orders/columns?include=customer&fields=id,freight&fields[customer]=id,company_name&sort=-order_date&size=2
```

```json
[{"id":12,"freight":70.00,"customer.id":"BONAP","customer.company_name":"Bon app'"},{"id":11,"freight":5.00,"customer.id":"ALFKI","customer.company_name":"Alfreds Futterkiste"}]
```

La requête SQL joint le client une seule fois et ne lit que ces quatre colonnes :

```sql
select o1_0.id,o1_0.freight,c1_0.id,c1_0.company_name from orders o1_0 left join customers c1_0 on c1_0.id=o1_0.customer_id order by o1_0.order_date desc nulls last offset ? rows fetch first ? rows only
```

Les colonnes permises pour la relation se déclarent avec `selectables("customer", …)`. Le premier argument est le nom de la relation dans `includables`. Dans le résultat, une colonne de la relation s'appelle `relation.colonne`, par exemple `customer.company_name`.

Les règles, toutes vérifiées sur Northwind :

- `include=customer` seul n'ajoute aucune colonne du client. `include=customer&fields=id` rend seulement `{"id":12}`.
- `fields[customer]` sans `include=customer` est vérifié, puis ignoré : `fields=id&fields[customer]=id` rend seulement `{"id":12}`.
- `fields[customer]` sans `fields` suit la même règle : toutes les colonnes de la commande, plus celles demandées pour le client. `include=customer&fields[customer]=company_name` rend `id`, `order_date`, `shipped_date`, `freight`, `status` et `customer.company_name`.
- Une colonne inconnue de la relation donne une erreur 400 : `fields[customer]=garbage` répond `undeclared parameter: fields[customer]=garbage; allowed: company_name, id`.
- Seule une relation vers une seule entité peut avoir des colonnes. Une relation multiple répéterait chaque commande autant de fois qu'elle a de lignes. `fields[details]=quantity` donne une erreur 400 (`undeclared parameter: fields[details]; allowed: customer`), et `selectables("details", …)` est une [erreur dans `urlQuery()`](/fr/filters#une-erreur-dans-urlquery).

Ici, `include` ne charge pas d'entité : la requête rend des colonnes. Il dit seulement quelles relations peuvent ajouter des colonnes.

