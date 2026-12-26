# ADR-006: The limits of requests are in Redis, and without it in each instance

- **Status:** Accepted
- **Date:** 2026-12-25
- **Deciders:** The maintainers of Janus

## Context

Each instance counted requests on its own, so three of them let three times as many through. The limits of wrong
passwords are already in PostgreSQL, but a statement for every request only to count it is too much.

## Decision

Janus counts in Redis when there is one (GCRA, in a script that runs as a whole). When Redis does not answer, there is a
retry, then a circuit breaker, and each instance counts on its own until it is back.

## Options considered

| Dimension                 | Redis, and on its own without it | PostgreSQL    | Only the proxy in front |
|---------------------------|----------------------------------|---------------|-------------------------|
| Complexity                | Medium                           | Low           | Low                     |
| Right with many instances | Yes                              | Yes           | Yes                     |
| Redis is gone             | Limits are wider, requests go on | There is none | There is none           |

### Redis, and on its own without it

**For:** Exact, and quick. Nobody has to run a Redis for one instance.

**Against:** Two ways to count, and both need tests.

### PostgreSQL

**For:** Nothing more to run.

**Against:** A row that every request of a client changes, one after the other.

### Only the proxy in front

**For:** No request that is too much ever arrives.

**Against:** It does not know who is asking, only from where.

## Trade-off analysis

A limit is there to protect the service, so it must never be what stops it. That decides what happens without Redis: let
people in, count less exactly, and say so in the metrics.

## Consequences

- Redis has nothing that is lost when it starts again.
- Passwords and codes keep their limits in PostgreSQL, which nobody gets around by stopping Redis.

## Action items

- [x] Alert when the limits are not shared
- [x] Tests that stop Redis in the middle
