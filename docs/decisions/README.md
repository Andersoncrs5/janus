# Decisions

Why Janus is as it is, and what the other ways would have cost. Read them before you change one of these things, and
write a new one when you do.

| Number                                 | Decision                                                             |
|----------------------------------------|----------------------------------------------------------------------|
| [001](001-modular-monolith.md)         | One application with modules, and not many services                  |
| [002](002-plain-sql.md)                | SQL by hand, and no object-relational mapper                         |
| [003](003-outbox-and-inbox.md)         | Messages go through tables, and not straight to Kafka                |
| [004](004-permissions-per-request.md)  | Janus reads the permissions for each request, and not from the token |
| [005](005-own-openid-provider.md)      | Janus is an OpenID provider itself                                   |
| [006](006-shared-limits-in-redis.md)   | The limits of requests are in Redis, and without it in each instance |
| [007](007-smallrye-fault-tolerance.md) | SmallRye Fault Tolerance for retries and circuit breakers            |
| [008](008-one-migration-file.md)       | One migration file until the first release                           |
| [009](009-audit-chain.md)              | The audit log is a chain of signatures                               |
| [010](010-lock-before-change.md)       | Whoever changes a row locks it first                                 |

## Write one

Copy the last one, take the next number, and add a line above. It has the context, the decision, at least two real
options with what speaks against each, and what follows from it. Nobody changes a decision that was made: when it is no
longer right, a new one says so, and the old one gets the status `Superseded by ADR-…`.
