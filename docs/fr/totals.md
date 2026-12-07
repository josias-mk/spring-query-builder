# Sommes et regroupements

Un client veut le total des frais de port de chaque client, pour les commandes expédiées seulement. Il écrit :

```
GET /orders/freight-by-customer?filter[status]=SHIPPED
```

L'API répond :

```json
{"ALFKI":95.48,"BONAP":12.50,"ERNSH":140.00,"FRUIT":67.30,"HANAR":33.10}
```

Un regroupement (le `group by` de SQL) ne s'écrit pas dans l'URL. Pour une somme par client, un compte par pays ou tout autre regroupement, tu l'écris dans ta requête, et tu lui donnes la condition de l'URL : `query.specification()` avec JPA, `query.filters()` avec jOOQ. Les filtres de l'URL s'appliquent alors à ton regroupement. Le client ne peut pas choisir le regroupement dans l'URL : c'est ta requête qui le fixe. Le code dépend de ton outil : [Sommes et regroupements avec JPA](/fr/totals-jpa) et [Sommes et regroupements avec jOOQ](/fr/totals-jooq).

## Ce que répond l'API

- `GET /orders/freight-by-customer`, sans filtre, compte toutes les commandes : `{"ALFKI":95.48,"BONAP":91.25,"ERNSH":140.00,"FRUIT":87.29,"HANAR":33.10}`. Avec `filter[status]=SHIPPED`, les totaux de `BONAP` et de `FRUIT` baissent, car leurs commandes non expédiées sont écartées.
- `filter[country]=France` garde les deux clients français : `{"BONAP":91.25,"FRUIT":87.29}`.
- `filter[debtor]=1` est refusé par une erreur 400, et ta méthode n'est jamais appelée.

Ta méthode est appelée par ton code : elle reçoit seulement la condition. Ta méthode rend un dictionnaire, pas des entités : `include` n'y a pas d'effet. Le tri et la page ne s'appliquent pas non plus, sauf si ta méthode les reçoit et les écrit.

