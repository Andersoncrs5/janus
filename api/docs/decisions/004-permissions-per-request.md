# ADR-004: Janus reads the permissions for each request, and not from the token

- **Status:** Accepted
- **Date:** 2026-12-24
- **Deciders:** The maintainers of Janus

## Context

A token has the roles and permissions of the moment it was made. When somebody loses a role or is locked out, the token
still says otherwise until it expires.

## Decision

Janus checks the session and reads the permissions in force for each request, in one statement. The permissions are in
the token too, for services that check it on their own and can live with minutes of delay.

## Options considered

| Dimension             | Read them for each request         | Believe the token | A cache with messages that empty it |
|-----------------------|------------------------------------|-------------------|-------------------------------------|
| Complexity            | Low                                | Low               | High                                |
| Somebody loses a role | At once                            | After 15 minutes  | Mostly at once                      |
| Cost                  | One statement, about a millisecond | None              | Almost none                         |

### Read them for each request

**For:** The answer is always true. A session that ends is over.

**Against:** The database is part of every request.

### Believe the token

**For:** No database for a check.

**Against:** In the system that hands out the rights, 15 minutes are long enough to give them to somebody else.

### A cache with messages that empty it

**For:** Quick and nearly always true.

**Against:** "Mostly" is hard to test, and the rest of the time nobody knows.

## Trade-off analysis

The load test asks a hundred times each second and gets 95% of the answers in less than 6 milliseconds. There is nothing
to save that would be worth an answer that is wrong.

## Consequences

- Other services choose: `/v1/access` for the truth, or the token for the speed.
- The database needs indexes for this statement, and it is the first one to look at when Janus is slow.

## Action items

- [x] `/v1/access` for gateways and applications
- [x] A load test that watches how long it takes
