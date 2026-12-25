# ADR-002: SQL by hand, and no object-relational mapper

- **Status:** Accepted
- **Date:** 2026-12-24
- **Deciders:** The maintainers of Janus

## Context

Janus reads the permissions of who asks for each request, locks rows before it changes them, and takes work from tables
that several instances share (`FOR UPDATE SKIP LOCKED`). What the database does has to be clear when somebody reads the
code.

## Decision

The repositories have SQL, with small builders for the parts that repeat: conditions, pages, versions. Nobody writes a
value into a statement, only its place.

## Options considered

| Dimension              | JDBC with builders    | Hibernate ORM                      | jOOQ                  |
|------------------------|-----------------------|------------------------------------|-----------------------|
| Complexity             | Medium                | High, but hidden                   | Medium                |
| What the database does | What is written there | What it decides                    | What is written there |
| Start                  | Fast                  | Slower                             | Fast                  |
| To learn               | SQL                   | Hibernate, and SQL when it is slow | jOOQ and SQL          |

### JDBC with builders

**For:** No statement that nobody expected, no lazy loading, no cache that is older than the table. Locks and queues are
normal statements.

**Against:** Every column is written by hand, in the entity and in the statement.

### Hibernate ORM

**For:** Little code for simple tables. Many people know it.

**Against:** The statements appear at the end of the transaction. A lock, an `ON CONFLICT` or a queue needs SQL anyway.

### jOOQ

**For:** The compiler checks the names of the columns.

**Against:** The build needs a database to generate the code from.

## Trade-off analysis

Hibernate saves the most where a table is only created, read, updated and deleted. Here most of the interesting tables
are queues, locks and joins. Integration tests with a real PostgreSQL find a wrong name of a column as surely as jOOQ
would.

## Consequences

- A new column means a line in the entity, in the statement and in the migration.
- Janus needs PostgreSQL, and not just any database.

## Action items

- [x] `Select`, `Insert`, `Update` and `Delete` that do not leave a condition out
- [x] A test that only persistence adapters use JDBC
