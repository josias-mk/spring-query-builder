# Une autre base

La déclaration (filtres, conditions, tris, relations) ne dépend d'aucune base. Seule la classe de départ change.

| Base | Module | Classe de départ | `where()` rend | Exécuté par |
|---|---|---|---|---|
| JPA (PostgreSQL…) | `query-builder-jpa` | `JpaUrlQuery.of(…)` | `Specification` | `findAll(spec, pageable)` |
| MongoDB | `query-builder-mongodb` (pas écrit) | `MongoUrlQuery.of(…)` | `Query` | `mongoTemplate.find(query.with(pageable), …)` |

Une nouvelle base est un nouveau `ConditionVisitor<R>` : il reçoit chaque nœud de l'arbre de conditions, avec les résultats de ses enfants déjà calculés.

Une condition que le langage commun ne sait pas dire (jsonb, une sous-requête particulière) s'écrit pour sa base, et se relie par `and` à `where()` : elle ne vaut alors que pour cette base.
