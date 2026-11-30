# Valider ce que le client envoie

Tout est vérifié quand l'URL est lue (l'argument du contrôleur, ou `read(params)`), avant la première requête SQL.

| Cas | Réponse | Champ en faute |
|---|---|---|
| filtre, tri ou relation non déclaré | 400 | le paramètre (`UnknownParameterException`) |
| comparaison que le type ou `only(…)` n'autorise pas (`filter[x][contains]` sur une date) | 400 | `filter[x][comparaison]` |
| valeur qui ne se convertit pas dans le type déclaré (nombre, date) | 422 | `filter.{nom}` (`InvalidFilterValueException`) |
| `[between]` sans exactement deux valeurs, `[null]` autre que `true` ou `false` | 422 | `filter.{nom}` |
| `InvalidFilterValueException` ou erreur de conversion levée dans une règle | 422 | `filter.{nom}` |

- Une date se lit au format `AAAA-MM-JJ`, un instant au format ISO 8601.
- Une règle métier sur la valeur (une période de 31 jours au plus) s'écrit dans une règle, en levant `InvalidFilterValueException`.
- Les paramètres qui ne sont pas `filter[…]`, `include` ou `sort` ne regardent pas la bibliothèque : ils appartiennent à la requête de la route.
- Les deux exceptions étendent `UrlQueryException`, qui porte un `status()` (400 ou 422) et le `parameter()` en faute : l'application peut en faire sa propre réponse.
