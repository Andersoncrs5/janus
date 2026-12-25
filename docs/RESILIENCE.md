# Resilience

What Janus does so that one client, one busy minute or one broken neighbour does not take it down.

## Limits of requests

Janus counts the requests of each client and lets no more through than there may be in a minute:

| Name      | Whom it counts                                                    | Requests | Variable                 |
|-----------|-------------------------------------------------------------------|----------|--------------------------|
| `address` | Everything that comes from an address, or from an IPv6 `/64`      | 1200     | `RATE_LIMIT_PER_ADDRESS` |
| `sign-in` | What an address sends to get in                                   | 120      | `RATE_LIMIT_SIGN_IN`     |
| `caller`  | What a user, an API key or an application sends, from any address | 1200     | `RATE_LIMIT_PER_CALLER`  |

`sign-in` is for passwords, codes, passkeys, links by e-mail and new accounts, in the API and in the pages. They cost Janus
the most, and only they are worth guessing. All sessions of a user count together, and each API key counts alone.

All requests of the minute may come at once. After that they come back little by little, one share of the minute at a
time (GCRA, a token bucket), so there is no moment at which everybody starts again.

Every answer says how it stands, as the draft
[draft-ietf-httpapi-ratelimit-headers](https://datatracker.ietf.org/doc/draft-ietf-httpapi-ratelimit-headers/) asks for:

```http
RateLimit-Policy: "address";q=1200;w=60, "caller";q=1200;w=60
RateLimit: "address";r=1187;t=1, "caller";r=1102;t=5
```

`q` requests may come in `w` seconds, `r` are left, and in `t` seconds all of them are there again. Who sends too much
gets a 429 with the code `too_many_requests`, and `Retry-After` says how many seconds to wait. A person gets a page.

- **Each instance counts for itself, in memory.** That costs next to nothing and needs no other server. With three
  instances behind a load balancer a client gets up to three times as much.
- **Say who is in front.** Behind a proxy that is not in `TRUSTED_PROXIES` all people have the address of the proxy, and
  share one limit.
- **Let your own servers through.** A gateway that asks `/v1/access/verify`, an API that asks `/oauth2/introspect` or an
  application that logs its users in with `/v1/auth/login` sends the requests of many people. Put their addresses in
  `RATE_LIMIT_EXEMPT`. What they send for a user still counts for that user.

These limits are about load. Others are about guessing. They count in the database, for all instances together, and stay
when Janus starts again: wrong passwords of an account, wrong passwords from an address, wrong codes and links by e-mail.
[Limits for who guesses](CONFIGURATION.md#limits-for-who-guesses) has their numbers.
