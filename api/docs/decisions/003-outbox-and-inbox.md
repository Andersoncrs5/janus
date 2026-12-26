# ADR-003: Messages go through tables, and not straight to Kafka

- **Status:** Accepted
- **Date:** 2026-12-24
- **Deciders:** The maintainers of Janus

## Context

Other systems must hear about everything that changes, in its order, and Janus takes commands from them. Kafka and
PostgreSQL have no transaction in common: whoever writes to one and then to the other can stop in between.

## Decision

What happened goes into the table `outbox`, in the transaction that changed it, and a job sends it. A command goes into
the table `inbox` first, by its number, and only works once. What fails goes to topics for another attempt, and at last
to the dead letters.

## Options considered

| Dimension      | Outbox and inbox                      | Send in the use case                | Read the log of the database (Debezium)               |
|----------------|---------------------------------------|-------------------------------------|-------------------------------------------------------|
| Complexity     | Medium                                | Low                                 | High                                                  |
| Lost messages  | None                                  | When Janus stops in between         | None                                                  |
| More than once | The reader sees the same number again | When the transaction fails after it | The same                                              |
| Kafka is gone  | Everything goes on                    | The use case fails or lies          | Everything goes on, and the log of the database grows |

### Outbox and inbox

**For:** What is in the database and what others hear is always the same. Operators see in a list what waits and why.

**Against:** A message leaves some moments later. The table has to be cleaned.

### Send in the use case

**For:** Nothing to build.

**Against:** A user who is deleted here and goes on living everywhere else.

### Read the log of the database (Debezium)

**For:** Quick, and no job.

**Against:** Another system to run, with great rights in the database. Its events are rows, and not what happened.

## Trade-off analysis

An IAM that loses "this person left" is worse than one that says it a second later. Debezium could read the outbox
instead of the job, if the seconds ever count.

## Consequences

- Kafka is optional: without it, Janus does everything else.
- Who reads the events has to expect one twice, and looks at its number.
- The order is right for each user, role or session, because they are the key.

## Action items

- [x] Retry topics and dead letters, with a way to send them again
- [x] A test that stops instances in the middle, and counts what arrives
- [ ] Look at Debezium for the outbox when somebody needs less than a second
