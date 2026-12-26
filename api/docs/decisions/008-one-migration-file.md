# ADR-008: One migration file until the first release

- **Status:** Accepted
- **Date:** 2026-12-25
- **Deciders:** The maintainers of Janus

## Context

The tables came in eight files, some of which changed what others had just created. Nobody runs Janus in production yet,
so nobody has a database that must be carried along.

## Decision

`V1__janus.sql` has all tables as they are. Until the first release it is changed in place. From the first release on,
nobody touches it, and each change is a new file.

## Options considered

| Dimension            | One file until the release | A new file from the beginning |
|----------------------|----------------------------|-------------------------------|
| Complexity           | Low                        | Low                           |
| To read              | Each table once            | Eight files, in your head     |
| Databases that exist | Start again                | Go on                         |

### One file until the release

**For:** Whoever wants to know what a table has reads one place.

**Against:** Everybody who develops has to throw the database away after a change.

### A new file from the beginning

**For:** What everybody does.

**Against:** A history of things that never ran anywhere.

## Trade-off analysis

Files for changes protect the data of others. There is none yet, so they would only cost.

## Consequences

- `docker compose down --volumes` in `ops/docker` after somebody changed the file.
- A release has to work with the tables of the one before, because both run for a while.

## Action items

- [x] One file
- [ ] Protect the file with a test when the first release is out
