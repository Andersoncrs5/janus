# ADR-001: One application with modules, and not many services

- **Status:** Accepted
- **Date:** 2026-12-24
- **Deciders:** The maintainers of Janus

## Context

Janus has more than twenty subjects, from passwords to SCIM. Some of them change together all the time: when an operator
deactivates a user, the sessions end, the audit log writes it down and other systems hear about it. All of that must
happen, or none of it. Few people look after it.

## Decision

One application with one database. Inside of it, each subject is a module with its own ports (hexagonal), and a test
fails when one uses another that it may not use.

## Options considered

| Dimension          | Modular monolith          | Services                                                      | Layers without modules       |
|--------------------|---------------------------|---------------------------------------------------------------|------------------------------|
| Complexity         | Low                       | High                                                          | Low at first                 |
| Cost to run        | One process, one database | Many processes, many databases, a broker that is always there | One process, one database    |
| Scalability        | Start more of the same    | Each one by itself                                            | Start more of the same       |
| To change one part | Release everything        | Release that part                                             | Nobody knows what it touches |

### Modular monolith

**For:** One transaction for everything that belongs together. One thing to start, to watch and to restore. A module can
become a service later, because the others only know its ports.

**Against:** A slow or broken part shares the process with the login. Without a rule, everything soon knows everything.

### Services

**For:** Each one grows and fails on its own.

**Against:** What is a transaction today becomes a conversation that can stop in the middle, in the one system where
"half of it" means that somebody who left still has access.

### Layers without modules

**For:** Nothing to decide.

**Against:** A package with two hundred use cases, in which nobody finds what belongs together.

## Trade-off analysis

The login takes most of the load, and it needs users, permissions, sessions and second factors for each request.
Services would turn that into five calls over the network. What they give back, parts that grow on their own, is worth
little here: more of the same application does it, too.

## Consequences

- A change of several modules is one commit and one release.
- The rules between the modules must be tests, because the compiler does not see them.
- Look at it again when one module needs other machines than the rest.

## Action items

- [x] `ArchitectureTest` has the table of who may use whom
- [x] `ModuleLayoutTest` gives every module the same layout
