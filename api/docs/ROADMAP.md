# Roadmap

What Janus may do next. Nobody promised any of it, and the order is what seems to help the most people first. An idea
that you need is worth more than one that is written here: [say
so](https://github.com/Andersoncrs5/janus/issues/new/choose).

## Next

| What                                                | Why                                                                                    |
|-----------------------------------------------------|----------------------------------------------------------------------------------------|
| Try SCIM with a real Entra ID and a real Okta       | Both read the standard in their own way, and nobody tried Janus with one of them yet   |
| Try each social provider with an account of its own | The tests use providers that do not exist                                              |
| The conformance tests of the OpenID Foundation      | They find what the tests of a library do not                                           |
| A native image                                      | Starts in less than a second and needs less memory                                     |
| Refuse passwords that were in a leak                | They are the first ones that somebody tries. Only a part of a hash leaves Janus for it |
| Signed webhooks                                     | For applications that want to hear about changes and have no Kafka                     |

## For users

- Log in with a link in an e-mail, without a password.
- Bring back an account that its owner deleted, in the 30 days before it is erased.
- A page with the own devices, passkeys and sessions, next to the ones for applications and logins.
- Pages and e-mails in more than one language.
- A registration that never says whether an address already has an account.

## For operators

- A console in the browser, and an application for the phone. They have their places in [`web`](../../web/README.md) and
  [`mobile`](../../mobile/README.md).
- A role for some hours, which another operator has to approve.
- Roles that must not meet in one person, such as the one who orders and the one who pays.
- Roles that have other roles in them.
- Organizations: users, roles and applications of one customer, apart from those of the others.
- Rules that look at more than a role, such as the time, the network or the owner of a document (ABAC).

## For applications

- `private_key_jwt`, so that an application proves who it is without a secret that both sides know.
- Pushed authorization requests (PAR), and tokens that only work for who asked for them (DPoP).
- Login on devices without a keyboard (device flow), and token exchange between services.
- Applications in the configuration, for installations that nobody touches by hand.
- Libraries for the usual languages, made from the description of the API.
- `AuthZEN`, the standard for the question "may they do this?", next to `/v1/access`.

## For other systems

- SCIM: `.search`, `/Me`, many changes in one request, and the extension for companies (department, manager).
- Commands through Kafka for groups, and to erase somebody.

## For whoever works on Janus

- Fuzz tests for everything that reads what others wrote: filters, SCIM, tokens, passkeys.
- Indexes for `CONTAINS` in lists with millions of rows (`pg_trgm`).
- Another way to slow down who guesses passwords, which does not lock out the owner of the account (device cookies).

## Not planned

- **Implicit flow and password grant.** OAuth 2.1 left them out for good reasons.
- **Another database.** Janus uses what PostgreSQL is good at ([why](decisions/002-plain-sql.md)).
- **SMS as a second factor by itself.** Janus hands messages to [a system that sends them](NOTIFICATIONS.md), but a
  number is too easy to steal to prove who somebody is.
