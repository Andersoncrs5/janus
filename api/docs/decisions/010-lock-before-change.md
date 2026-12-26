# ADR-010: Whoever changes a row locks it first

- **Status:** Accepted
- **Date:** 2026-12-25
- **Deciders:** The maintainers of Janus

## Context

Two operators change the same role at the same moment. Or an instance ends a session while another one renews it.
Without a rule, the last one wins and nobody notices.

## Decision

A use case reads a row that it is about to change with `SELECT … FOR UPDATE`, checks the `version` that the client saw,
and counts it up. `@ResultTransaction` runs it, rolls back when the result is a refusal, and starts it again when the
database gave up a transaction.

## Options considered

| Dimension              | Lock and version                      | Only the version | Transactions that are serializable |
|------------------------|---------------------------------------|------------------|------------------------------------|
| Complexity             | Low                                   | Low              | Medium                             |
| Two at once            | One after the other                   | One fails        | One runs again                     |
| A client with old data | 409                                   | 409              | Not noticed                        |
| Danger                 | Locks in a different order (deadlock) | Work for nothing | Many run again under load          |

### Lock and version

**For:** The rules of the use case are still true when it writes. The client learns that somebody else was faster.

**Against:** The second one waits. A deadlock is possible, and then one of them runs again.

### Only the version

**For:** Nobody waits.

**Against:** What the use case checked in other rows may no longer be true when it writes.

### Transactions that are serializable

**For:** The database finds every conflict.

**Against:** It says so at the end, when all the work is done, also for conflicts that do not matter.

## Trade-off analysis

Changes of the same row are rare and short, so waiting costs almost nothing, and it is simple to understand.

## Consequences

- Every `save` in a module comes after a method with the name `…ForUpdate`.
- Clients should send the `version` that they saw.

## Action items

- [x] A test that finds a change without a lock
- [x] Tests with many threads for logins, sessions and roles
