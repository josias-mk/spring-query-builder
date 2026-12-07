# Un exemple complet

L'application Northwind du dépôt (`examples/northwind`) vend des marchandises à des clients ([son modèle](/fr/model) : schéma des entités et leur code). Elle montre, de bout en bout, ce qu'une requête HTTP traverse : l'URL du client, la configuration, le contrôleur, la déclaration de ce que l'URL peut demander, la requête, et la réponse.

Un client ouvre la première page, de deux commandes, des commandes des clients français dont les frais de port dépassent 20, les plus récentes d'abord, avec le client de chaque commande :

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date&paginate=2
```

`paginate` est le nom que Northwind donne à la taille de page (réglage de Spring Data, expliqué dans [Un exemple complet avec JPA](/fr/example-jpa)). Les autres pages écrivent `size`, le nom par défaut.

Le chemin est le même avec Spring Data JPA et avec jOOQ :

```
l'URL du client
  │
  ▼ le contrôleur reçoit l'URL lue (un Query avec JPA, un Query avec jOOQ)
  │    un nom absent de la déclaration → erreur 400 ; une valeur illisible → erreur 422
  ▼ le dépôt écrit la requête avec les pièces de la bibliothèque
  │    la condition (`specification()` avec JPA, `filters()` avec jOOQ), l'ordre, et avec jOOQ les colonnes
  ▼ la réponse : les commandes 12 et 8, avec leur client
```

Les deux exemples complets, avec tous leurs fichiers :

- [Un exemple complet avec JPA](/fr/example-jpa) : l'application Northwind, ses fichiers et vingt-deux requêtes avec leurs réponses.
- [Un exemple complet avec jOOQ](/fr/example-jooq) : le même parcours écrit avec jOOQ.
- [Le modèle de l'exemple](/fr/model) : le schéma des 13 entités de Northwind et le code des entités que les pages citent.
