# Another database

The declaration (filters, conditions, sorts, relations) does not depend on any database. Only the class you start from changes.

| Database | Module | Starting class | `where()` returns | Run by |
|---|---|---|---|---|
| JPA (PostgreSQL…) | `query-builder-jpa` | `JpaUrlQuery.of(…)` | `Specification` | `findAll(spec, pageable)` |
| MongoDB | `query-builder-mongodb` (not built) | `MongoUrlQuery.of(…)` | `Query` | `mongoTemplate.find(query.with(pageable), …)` |

A new database is a new `ConditionVisitor<R>`: it receives each node of the condition tree, with the results of its children already computed.

A condition the common language cannot express (jsonb, a particular subquery) is written for its database, and joined to `where()` with `and`: it is valid for that database only.
