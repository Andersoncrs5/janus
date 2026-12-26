# Resilience

What Janus does so that one client, one busy minute or one broken neighbour does not take it down.

| When                                              | Janus                                                               |
|---------------------------------------------------|---------------------------------------------------------------------|
| A client sends too much                           | [Answers 429](#limits-of-requests), and serves the others           |
| Too many people log in at once                    | [Hashes a few passwords at a time](#passwords), and the others wait |
| The database is out, or too slow                  | [Answers 503](#the-database), and says when to come back            |
| Two changes get in the way of each other          | [Runs one of them again](#the-database)                             |
| An application or another service does not answer | [Stops asking it for a while](#other-systems)                       |
| An instance stops                                 | [Ends what it began](#when-janus-stops), and takes nothing new      |
| Kafka or the mail server is out                   | [Keeps the messages](#what-waits), and goes on                      |

## Every guard

Janus works with other systems only through one class for each of them, which has all of the guards. A test keeps it
that way. The circuit breakers, the bulkheads, the timeouts and most of the retries are those of
[SmallRye Fault Tolerance](https://quarkus.io/guides/smallrye-fault-tolerance), which is part of Quarkus.

| Of                                     | Timeout                                         | Retry                                                             | Circuit breaker                | Bulkhead                                          | When all of it fails                                          |
|----------------------------------------|-------------------------------------------------|-------------------------------------------------------------------|--------------------------------|---------------------------------------------------|---------------------------------------------------------------|
| [The database](#the-database)          | 5 s for a connection, 30 s for a statement      | Up to 3 times: a lost connection, or two that wait for each other | None: nothing works without it | The pool, with 30 connections                     | 503 with `Retry-After`                                        |
| [Redis](#many-instances)               | 100 ms                                          | Once more                                                         | Half of 20 requests, for 10 s  | None: no thread waits                             | Each instance counts for itself                               |
| [Other systems](#other-systems) (HTTP) | 10 s                                            | Up to 3 times, when it only reads                                 | Half of 10 requests, for 30 s  | 20 at a time and 100 that wait, for each host     | The queue, or an error that says which system does not answer |
| [The mail server](#what-waits)         | 30 s                                            | 30 s, doubling up to an hour, until the link in it ends           | 4 in a row, for 30 s           | One at a time in each instance                    | [Dead letter](DEAD_LETTERS.md)                                |
| [Kafka](#what-waits), what goes out    | 20 s, with the retries of its client            | Every 30 s, for ever                                              | Each topic alone, for 30 s     | 100 at a time, from one instance only             | The events wait in the database                               |
| [Kafka](#what-waits), what comes in    | 30 s for a statement                            | 5 times, after a second, doubling                                 | None: the message waits        | One after the other in each partition             | [Dead letter](DEAD_LETTERS.md)                                |
| [Jobs](JOBS.md)                        | None: 2 minutes without a sign of life end them | 5 times, after a minute, doubling                                 | None                           | One of each at the same time, among all instances | An alert, and the next time of its schedule                   |
| [Passwords](#passwords)                | 5 s until it is their turn                      | None                                                              | None                           | As many at a time as there are processors         | 503                                                           |
| [Clients](#limits-of-requests)         | None                                            | Up to them, with an `Idempotency-Key`                             | None                           | [Limits per minute](#limits-of-requests)          | 429 with `Retry-After`                                        |

The guards count what they do in the metrics `ft_*`, such as `ft_circuitbreaker_state_current`, `ft_retry_retries_total`
and `ft_bulkhead_calls_total`. Their `method` says whose guard it is: `limits in Redis`, `mail server` or `outbound` and
the host.

## Limits of requests

Janus counts the requests of each client and lets no more through than there may be in a minute:

| Name      | Whom it counts                                                    | Requests | Variable                 |
|-----------|-------------------------------------------------------------------|----------|--------------------------|
| `address` | Everything that comes from an address, or from an IPv6 `/64`      | 1200     | `RATE_LIMIT_PER_ADDRESS` |
| `sign-in` | What an address sends to get in                                   | 120      | `RATE_LIMIT_SIGN_IN`     |
| `caller`  | What a user, an API key or an application sends, from any address | 1200     | `RATE_LIMIT_PER_CALLER`  |

`sign-in` is for passwords, codes, passkeys, links by e-mail and new accounts, in the API and in the pages. They cost
Janus the most, and only they are worth guessing. All sessions of a user count together, and each API key counts alone.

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

- **One instance counts in memory.** That costs next to nothing and needs no other server. With three instances behind a
  load balancer a client gets up to three times as much, unless they [count together](#many-instances).
- **Say who is in front.** Behind a proxy that is not in `TRUSTED_PROXIES` all people have the address of the proxy, and
  share one limit.
- **Let your own servers through.** A gateway that asks `/v1/access/verify`, an API that asks `/oauth2/introspect` or an
  application that logs its users in with `/v1/auth/login` sends the requests of many people. Put their addresses in
  `RATE_LIMIT_EXEMPT`. What they send for a user still counts for that user.

### Many instances

With `QUARKUS_REDIS_HOSTS=redis://redis:6379` all instances count together in a [Redis](https://redis.io), or in
anything that speaks like one, such as [Valkey](https://valkey.io). Whichever instance a request comes to, the client
has one limit.

A script does each count in one step inside Redis, by the clock of Redis. So requests that come to different instances
in the same moment do not get through together, and clocks that differ do not matter. A key has the address or the id of
who it counts, and goes away as soon as all the requests are there again, after a minute at most.

A limit must never be the reason why Janus is out. So Redis has these guards:

| When Redis                | Janus                                                                                                         |
|---------------------------|---------------------------------------------------------------------------------------------------------------|
| Is slow                   | Waits 100 ms (`RATE_LIMIT_REDIS_TIMEOUT`), and no thread waits with the request                               |
| Loses a connection        | Asks once more (`RATE_LIMIT_REDIS_RETRIES`), a few milliseconds later                                         |
| Does not answer after all | Counts this request in memory, as if there were no Redis                                                      |
| Fails half of 20 requests | Does not ask for 10 seconds (`RATE_LIMIT_REDIS_PAUSE`), and then finds out with one request if it works again |
| Starts again              | Gives it the script again. What it had counted is forgotten, which is a minute of requests                    |

So a client may get a bit more while Redis is out, and nobody gets an error because of it.
`janus_rate_limit_fallbacks_total` says how many requests an instance counted for itself, and the log says when the
pause begins and when Redis is back. The [health](../../ops/docs/OBSERVABILITY.md#health) of Janus does not depend on
Redis.

Redis needs no disk for this, and little memory: 100 MB are enough for half a million clients in the same minute. Let it
forget the oldest keys when it is full (`maxmemory-policy volatile-ttl`), and let nobody but Janus reach it. A cluster
or a Sentinel works too, with the settings of
[Quarkus](https://quarkus.io/guides/redis-reference#configure-the-redis-client-for-sentinel-or-cluster).

### Who guesses

These limits are about load. Others are about guessing. They count in the database, for all instances together, and stay
when Janus starts again: wrong passwords of an account, wrong passwords from an address, wrong codes and links by
e-mail. [Limits for who guesses](CONFIGURATION.md#limits-for-who-guesses) has their numbers.

## The database

Nothing waits for the database for ever:

| What                                                  | How long | Setting                                       |
|-------------------------------------------------------|----------|-----------------------------------------------|
| A free connection of the pool                         | 5 s      | `quarkus.datasource.jdbc.acquisition-timeout` |
| One statement                                         | 30 s     | `DATABASE_STATEMENT_TIMEOUT`                  |
| A row that somebody else changes                      | 10 s     |                                               |
| A transaction in which nothing happens                | 2 min    |                                               |
| An answer that never comes, because the network broke | 60 s     |                                               |

After that, and while the database is out, the answer is a 503 with the code `service_unavailable` and `Retry-After: 5`.
What the request had changed until then is undone, so send it again with the same `Idempotency-Key`. The pool looks at
each connection that was not used for 10 seconds before it gives it to a request, so the first ones after a restart of
the database do not fail.

Two problems are over in a moment, so Janus does the work up to three times before anybody hears about them:

| What happens                                                                                         | What goes again                                                                                                 | After                   |
|------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------|-------------------------|
| Two transactions wait for each other, and the database gives one up                                  | All of that transaction                                                                                         | 10 to 110 ms, by chance |
| A connection breaks, because the database restarts, another server takes over or an operator ends it | All of the transaction, or the read. The pool throws all of its broken connections away before the next attempt | 200 ms, then 400 ms     |

Nothing goes again when the first attempt may already count: a connection that breaks during a commit, or a write
outside a transaction. When the database is only slow, or the pool is empty, more work would make it worse, so that is a
503 at once. `janus_database_retries_total` counts what went again, by its `reason`: `conflict` or `connection`.

When Janus starts before the database it tries ten times, for some minutes, before it stops. The migrations have a
connection of their own without the limits above, because a new index may take longer than any request.

## Passwords

A password takes 64 MB of memory and a tenth of a second of a processor, on purpose. A thousand logins in the same
moment would take 64 GB. So only as many passwords as there are processors are hashed at the same time, or
`PASSWORDS_AT_ONCE` of them. The others wait up to 5 seconds, and after that hear a 503. That does not count as a wrong
password.

Give Janus at least `PASSWORDS_AT_ONCE` x 64 MB of memory beyond the heap.

## Other systems

Janus asks other systems for something too: it tells the [applications](OAUTH.md) about logouts, for example. Each
request has these guards, one set for each host:

| Guard           | What it does                                                                                                                                         |
|-----------------|------------------------------------------------------------------------------------------------------------------------------------------------------|
| Timeout         | No request takes longer than 10 seconds, with all of its answer (`janus.outbound.timeout`)                                                           |
| Bulkhead        | 20 requests at the same time and 100 that wait. The others fail at once                                                                              |
| Circuit breaker | When 5 of the last 10 requests fail, nobody asks the host for 30 seconds (`janus.outbound.pause`). Then one request finds out whether it works again |
| Retry           | What only reads goes again up to twice, after about 200 ms. What may change something never does                                                     |

No answer counts as a failure, and so does a status of 500 or more. Redirects are not followed, and nobody reads more
than 1 MB.

## What waits

Nothing of this is lost while the other side is out. It waits in the database and goes again later:

| What waits                         | How long until the next attempt                         | When Janus gives up                                   |
|------------------------------------|---------------------------------------------------------|-------------------------------------------------------|
| [Events for Kafka](EVENTS.md)      | 30 seconds, for each topic alone                        | Never                                                 |
| E-mails                            | 30 seconds, doubling up to an hour                      | When the link in it does not work anymore             |
| Logouts for the applications       | 30 seconds, doubling up to an hour                      | After a day                                           |
| [Commands from Kafka](COMMANDS.md) | 10 seconds, a minute, 10 minutes, each in its own topic | After the last wait. While the database is out: never |

E-mails and logouts wait up to a fifth longer, by chance, so that what failed together does not come back together.

When the mail server fails four times in a row nobody asks it for 30 seconds (`janus.outbound.pause`), and then one
e-mail finds out whether it works again. The others do not lose an attempt meanwhile, so they do not wait an hour when
it is back after two. An address that does not exist says nothing about the server.

What Janus gives up is a [dead letter](DEAD_LETTERS.md), which an operator can send again.

## When Janus stops

A new version, or fewer instances, should cost nobody a request. After a `SIGTERM`:

1. `/q/health/ready` on port 9000 answers 503, so the load balancer sends no more requests. For 5 seconds
   (`SHUTDOWN_DELAY`) Janus still answers the ones that come, because it takes a moment until everybody knows.
2. It takes no new requests, and what it already has may end, for up to 30 seconds (`SHUTDOWN_TIMEOUT`).
3. What works in the background ends. Another instance goes on with the queues. What nobody finished goes again after a
   minute or two.

Give it the time: 40 seconds are `terminationGracePeriodSeconds: 40` in Kubernetes, and `stop_grace_period: 40s` in
Compose. Without it Docker kills Janus after 10 seconds.

## What your application should do

- **Send a request again after a 429, a 503 or no answer at all**, with the same `Idempotency-Key`: Janus does the work
  once. Wait as long as `Retry-After` says. Without the header, wait twice as long each time, plus a bit by chance.
- **Do not send again what got any other 4xx.** The answer will be the same.
- **Verify the tokens yourself** with the [public keys](OAUTH.md), and keep the keys. Then your application goes on
  while Janus is out, as long as the access tokens of its users last.
