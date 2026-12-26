# ADR-009: The audit log is a chain of signatures

- **Status:** Accepted
- **Date:** 2026-12-24
- **Deciders:** The maintainers of Janus

## Context

Whoever may change the database may also change what the audit log says about them. An operator has to be able to show
that nobody did.

## Decision

Each record has a signature over its words and over the signature of the one before, with a key that is not in the
database. Every night a job checks the chain and writes its end to the log of the application.

## Options considered

| Dimension                 | A chain with signatures | A table that nobody may change | A store that only takes more (WORM) |
|---------------------------|-------------------------|--------------------------------|-------------------------------------|
| Complexity                | Medium                  | Low                            | High                                |
| Somebody changes a record | It shows                | Not for the owner of the table | Cannot be                           |
| Somebody cuts the end     | It shows, in the log    | The same                       | Cannot be                           |
| To run                    | Nothing more            | Nothing more                   | Another system                      |

### A chain with signatures

**For:** Works everywhere, and anybody with the key can check an export.

**Against:** It shows a change. It does not prevent one.

### A table that nobody may change

**For:** A trigger is enough.

**Against:** Whoever administers the database turns the trigger off.

### A store that only takes more (WORM)

**For:** The strongest of the three.

**Against:** Not everybody has one, and Janus should work without it.

## Trade-off analysis

The chain needs nothing around it, and becomes as strong as the third one when the log goes to a place that others look
after.

## Consequences

- The key is worth as much as the log. Who loses it can no longer check the old records.
- Records are added one after the other, by a job, so that logins do not wait for each other.

## Action items

- [x] `GET /v1/audit-log/integrity` and a job every night
- [x] An alert when the chain is broken
