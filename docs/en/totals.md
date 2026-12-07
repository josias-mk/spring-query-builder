# Sums and groupings

A client wants the total freight of each customer, for the shipped orders only. It writes:

```
GET /orders/freight-by-customer?filter[status]=SHIPPED
```

The API answers:

```json
{"ALFKI":95.48,"BONAP":12.50,"ERNSH":140.00,"FRUIT":67.30,"HANAR":33.10}
```

A grouping (the SQL `group by`) is not written in the URL. For a sum per customer, a count per country or any other grouping, you write it in your query, and give it the condition of the URL: `query.specification()` with JPA, `query.filters()` with jOOQ. The filters of the URL then apply to your grouping. The client cannot choose the grouping in the URL: your query fixes it. The code depends on your tool: [Sums and groupings with JPA](/en/totals-jpa) and [Sums and groupings with jOOQ](/en/totals-jooq).

## What the API answers

- `GET /orders/freight-by-customer`, without a filter, counts every order: `{"ALFKI":95.48,"BONAP":91.25,"ERNSH":140.00,"FRUIT":87.29,"HANAR":33.10}`. With `filter[status]=SHIPPED`, the totals of `BONAP` and `FRUIT` go down, because their orders not shipped are left out.
- `filter[country]=France` keeps the two French customers: `{"BONAP":91.25,"FRUIT":87.29}`.
- `filter[debtor]=1` is rejected with a 400 error, and your method is never called.

Your method is called by your code: it receives only the condition. Your method returns a map, not entities: `include` has no effect on it. Sort and page do not apply either, unless your method receives them and writes them.

