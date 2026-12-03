# Valider ce que le client envoie

Tout est vérifié quand l'URL est lue (l'argument du contrôleur, ou `read(params)`), avant la première requête SQL.

| Cas | Réponse | Champ en faute |
|---|---|---|
| filtre, tri, relation, calcul (`include=details_count`, `include=orders.details_count`) ou champ (`fields`, `fields[relation]`) non déclaré | 400 | le paramètre (`UnknownParameterException`) |
| comparaison que le type ou `operators(…)` n'autorise pas (`filter[x][contains]` sur une date) | 400 | `filter[x][comparaison]` |
| valeur qui ne se convertit pas dans le type déclaré (nombre, date) | 422 | `filter.{nom}` (`InvalidFilterValueException`) |
| `[between]` sans exactement deux valeurs, `[null]` autre que `true` ou `false` | 422 | `filter.{nom}` |
| une `IllegalArgumentException` ou un `.validate(…)` qui échoue dans un filtre à toi | 422 | `filter.{nom}` |

- Un filtre, un tri ou une relation non déclaré est un 400, sauf si la déclaration dit autre chose : [`ignoreUnknownFilters()`, `ignoreUnknownSorts()` et `ignoreUnknownIncludes()`](/fr/declare#ignorer-ce-qui-n-est-pas-declare) l'écartent et le reste de l'URL s'applique.
- Le message d'un paramètre non déclaré liste ce que la déclaration autorise, trié : `undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, order_date, place, search, shipped, shipped_date, status`. Ce sont les noms de l'URL, pas les chemins de l'entité. Si ton gestionnaire met le message dans la réponse, comme l'exemple le fait dans `detail`, le client voit ces noms.
- Une date se lit au format `AAAA-MM-JJ`, un instant au format ISO 8601.
- Une règle métier sur la valeur (une période de 31 jours au plus) s'écrit avec `.validate(…)` sur un filtre à toi, ou dans sa classe en levant `IllegalArgumentException` : un 422 avec ton message.
- Les paramètres qui ne sont pas `filter[…]`, `include` ou `sort` ne regardent pas la bibliothèque : ils appartiennent à la requête de la route.
- Les deux exceptions étendent `UrlQueryException`, qui porte un `status()` (400 ou 422) et le `parameter()` en faute : l'application peut en faire sa propre réponse.
