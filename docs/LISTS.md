# Lists: filters, order and pages

Every list of the API works the same way. [`/docs`](../README.md#api-overview) has all the filters and all the columns
of each one.

```bash
# The active roles whose name begins with "Support", by name, and the newest first when two have the same name
curl -G "$JANUS/v1/role" -H "Authorization: Bearer $TOKEN" \
  -d "name=support" -d "name_match=STARTS_WITH" -d "isActive=true" \
  -d "orders=name,createdAt" -d "page=0" -d "size=50"
```

Filters work together: what is in the list fits all of them. Janus answers `400`, and names the parameter, when one of
them does not exist, has a value that it cannot have, or does not fit another one. A filter that is wrong never counts
as one that is not there, because then the list would have more than somebody believes.

## Dates and numbers

Add `_min` or `_max` to the name of the field. Both ends belong to the range, and each one works alone.

| What you want                              | Parameters                                                              |
|--------------------------------------------|-------------------------------------------------------------------------|
| Created in January                         | `createdAt_min=2030-01-01T00:00:00Z&createdAt_max=2030-01-31T23:59:59Z` |
| Changed at least three times               | `version_min=3`                                                         |
| Expires before the end of the year         | `expiresAt_max=2030-12-31T23:59:59Z`                                    |
| Requests that failed because of the server | `status_min=500&status_max=599`                                         |

Moments are in the format of ISO 8601 with an offset. Write the `+` of an offset as `%2B` in an address.

## Texts

Add `_match` to the name of the field to say where the text has to be:

| `_match`      | Finds                      | Shortest text |
|---------------|----------------------------|---------------|
| `EXACT`       | The whole text             | 1             |
| `STARTS_WITH` | What begins with the text  | 1             |
| `ENDS_WITH`   | What ends with the text    | 3             |
| `CONTAINS`    | What has the text anywhere | 3             |

Without it, names and descriptions use `CONTAINS` and what programs write, such as events, paths and types, uses
`EXACT`. Capital letters do not matter in what people write. They do in what programs write. The signs `%`, `_` and
`*` are signs like any other.

## Order

`orders` has the names of the columns, with commas between them. The first one counts the most:

| `orders`                         | The list                                                |
|----------------------------------|---------------------------------------------------------|
| Not there                        | The newest first, by `createdAt`                        |
| `name`                           | By name, from A to Z                                    |
| `id,name,version,createdAt`      | By four columns                                         |
| `createdAt:asc`                  | The oldest first                                        |
| `isActive:desc,lastLoginAt,name` | The active ones first, then by last login, then by name |

Moments begin with the newest and everything else goes from the smallest to the largest, unless `:asc` or `:desc` says
something else. What has no value comes last. Lists of things that are not created but happen use the column of that
moment instead of `createdAt`, such as `receivedAt` of the [inbox](COMMANDS.md) and `startedAt` of the runs of a
[job](JOBS.md).

## Pages

`page` begins with zero and `size` goes up to 100. The answer has `totalElements` and `totalPages`.

The [audit log and the request log](AUDIT.md) grow while somebody reads them, so they have no numbers of pages and only
one order, the newest first. A page has the field `next` while there is more: send it back in `before`.

## Add a filter

1. Put a field with `@QueryParam` in the class `*FilterDTO` of the list, and a limit for every text. `versionMin` is
   `version_min` in the address.
2. Use it in `findAll` of the repository: `filterEqual`, `filterBetween`, `filterText` or `filterCode`.
3. Explain it in `META-INF/openapi-fields.properties`.
4. A column to sort by is one more constant in the enum `*Column` of the list.

`FiltersTest` checks the rules of this page for all lists.
