# ADR-005: Janus is an OpenID provider itself

- **Status:** Accepted
- **Date:** 2026-12-24
- **Deciders:** The maintainers of Janus

## Context

Every new application should use Janus without building a login again. They need a standard that their libraries know, a
page to log in, and one login for all of them.

## Decision

Janus implements OAuth 2.0 and OpenID Connect itself, with the authorization code flow and PKCE, and nothing of what the
newer OAuth 2.1 leaves out: no implicit flow, no password grant.

## Options considered

| Dimension              | Write it in Janus | Put Keycloak next to it         | Only the tokens of the login |
|------------------------|-------------------|---------------------------------|------------------------------|
| Complexity             | High              | Medium                          | Low                          |
| To run                 | Nothing more      | Another server and its database | Nothing more                 |
| Users, roles and audit | The ones of Janus | In two places                   | The ones of Janus            |
| Risk                   | Ours              | Shared with many                | Each application             |

### Write it in Janus

**For:** One system, one audit log, one place for the rules. Applications see permissions that they know.

**Against:** Security code that others wrote and tested before. It has to follow each RFC to the letter.

### Put Keycloak next to it

**For:** Mature, and known to everybody.

**Against:** It is an IAM as well. Either Janus only becomes its administration, or both have users.

### Only the tokens of the login

**For:** Nothing to build.

**Against:** Every application sees the password, and each one logs its users in on its own.

## Trade-off analysis

The purpose of Janus is to be the one place for this. With Keycloak, most of it would not be needed. The risk is real,
so it is kept small: few flows, exact comparisons, codes and tokens only as hashes, and an application with a library
that knows nothing about Janus as a test.

## Consequences

- New RFCs are work of ours.
- The tests with a foreign library are as important as our own.
- Look at the official conformance tests of the OpenID Foundation before many others rely on it.

## Action items

- [x] Tests in the browser with a library for OpenID Connect
- [ ] Run the conformance tests of the OpenID Foundation
- [ ] PAR, DPoP and `private_key_jwt`
