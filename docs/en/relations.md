# Relations: `includables`

An order has a customer and several lines. By default, the API does not load them: that would be one more SQL query for each order, even when the client of the API does not need them. The client of the API asks for what it wants to see with the `include` parameter.

A client wants two orders, with the name of their customer. It writes:

```
GET /orders?include=customer&size=2
```

The API answers, for the `content` part:

```json
[
  {"id": 1, "customer": "Alfreds Futterkiste", "details": null},
  {"id": 2, "customer": "Alfreds Futterkiste", "details": null}
]
```

Without `include=customer`, the `customer` field is `null`.

This page explains what the client writes and what it receives: it is the same with JPA and with jOOQ. The complete code of the declaration and what is specific to your tool are in [Relations with JPA](/en/relations-jpa) and [Relations with jOOQ](/en/relations-jooq).

## Load a relation: `bind`

`bind("customer")` allows `include=customer`. The name stands for the `customer` relation of the order. As for a filter, a second argument gives a path different from the name.

The client may ask for several relations, separated by a comma: `include=customer,details_product`.

A name that is not in `includables` gives a 400 error. `include=media` answers:

```json
{"detail":"undeclared parameter: include=media; allowed: customer, details, details_product","instance":"/orders","status":400,"title":"Bad Request","parameter":"include=media"}
```

## A to-many relation

`bind("details")` allows `include=details`: each order comes with all its lines. `GET /orders?include=details&size=2` returns:

```json
[
  {"id": 1, "customer": null, "details": [{"quantity": 12, "product": null}, {"quantity": 2, "product": null}]},
  {"id": 2, "customer": null, "details": [{"quantity": 1, "product": null}, {"quantity": 10, "product": null}, {"quantity": 20, "product": null}]}
]
```

The page still counts orders, not lines: `size=2` returns two orders, even if they have five lines between them. The next page (`&page=1`) returns orders 3 and 4.

The lines of an order come in no guaranteed order.

## A relation of a relation

The product is a relation of the line, which is a relation of the order. `bind("details_product", "details.product")` loads the lines and the product of each line:

```json
[
  {"id": 1, "customer": null, "details": [{"quantity": 2, "product": "Ikura"}, {"quantity": 12, "product": "Chai"}]},
  {"id": 2, "customer": null, "details": [{"quantity": 20, "product": "Konbu"}, {"quantity": 10, "product": "Chang"}, {"quantity": 1, "product": "Carnarvon Tigers"}]}
]
```

The client writes the declared name, never the path: `include=details.product` is rejected with a 400 error.

## Filter through a to-many relation

A filter may compare a field of a to-many relation: `bind("product", "details.product.name")` compares the product of the lines of each order. An order has several lines, so the client says how many lines must match the comparison, in brackets right after the name:

- `[some]`: at least one line. `filter[product][some]=Chai` returns orders 1, 4, 7 and 11.
- `[none]`: no line. `filter[product][none]=Chai` returns the orders without Chai: 2, 3, 5, 6, 8, 9, 10 and 12.
- `[every]`: every line. `filter[quantity][every][gt]=5` returns the orders whose every line has more than 5 items: 7 and 10.

The word is required: `filter[product]=Chai` answers with a 400 error and the message `undeclared parameter: filter[product]; allowed: every, none, some`. On a field that does not go through a to-many relation, these words are refused with a 400 error.

The client chooses this word only on a `bind` filter where it also chooses the comparison. A filter whose meaning your code fixes always keeps "at least one line" through a to-many relation, and the client writes no word:

- a fixed comparison: with `bind("tag_like", "tags").compare(CONTAINS)`, `filter[tag_like]=SAL` returns the products that have at least one tag containing "sal": 4 and 6;
- `anyMatch` and `allMatch`;
- a filter of your own (`custom(…)`) that compares a field of a to-many relation. If it returns its own `Specification`, that one decides.

They combine with every comparison: `filter[product][none][contains]=Cha` returns the orders without Chai or Chang: 3, 5, 8, 10 and 12. `filter[product][some][ne]=Chai` means "at least one line that is not Chai": it also returns order 1, which has an Ikura line. For "without Chai", write `[none]`.

An order without any line passes `[none]` and `[every]`: it has no line that contradicts the comparison. It never passes `[some]`.

When several `[some]` filters go through the same to-many relation, they must be true on the same line:

- `filter[product][some]=Chai&filter[category][some]=Seafood` returns nothing. Chai is a beverage, not seafood. Order 1 does have a Chai line and an Ikura line, which is seafood, but they are two different lines.
- `filter[quantity][some][gt]=5&filter[quantity][some][lt]=10` returns orders 4, 5 and 7: each has a line whose quantity is between 6 and 9. Order 2 is not returned: it has a line of 20 and a line of 1, but none in between.

On an element collection, like the tags of a product (`bind("tag", "tags")`), the rule is the same: `filter[tag][some]=fish` returns products 4, 5 and 7. But `[null]` is refused there with a 400 error: a tag is never empty, Hibernate ignores an empty value in an element collection.

A `Map` is a to-many relation like the others: its values are the lines. With `Map<String, Item> items` and `@MapKey`, `bind("item", "items.name")` is filtered with `[some]`, `[none]` or `[every]`, and `bind("items")` is loaded with `include`.

A filter does not shrink the loaded lines. `filter[product][some]=Chai&include=details_product` returns the four orders that have a Chai line, each with all its lines:

```json
[
  {"id": 1, "customer": null, "details": [{"quantity": 2, "product": "Ikura"}, {"quantity": 12, "product": "Chai"}]},
  {"id": 4, "customer": null, "details": [{"quantity": 6, "product": "Soy Sauce"}, {"quantity": 3, "product": "Chai"}]},
  {"id": 7, "customer": null, "details": [{"quantity": 24, "product": "Chai"}, {"quantity": 8, "product": "Aniseed Syrup"}]},
  {"id": 11, "customer": null, "details": [{"quantity": 5, "product": "Chai"}, {"quantity": 2, "product": "Aniseed Syrup"}]}
]
```

