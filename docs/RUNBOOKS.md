# Runbooks

What to do when an alert of [`alerts.yml`](../deploy/prometheus/alerts.yml) is on. Each alert has a chapter with its
name, and links to it.

**critical** means that somebody has to look now, at any hour. **warning** means today.

## Where to begin

1. **See since when.** The dashboard *Janus: Service* shows errors, times, connections and memory side by side, and
   marks each start of an instance. A line that changes right after a start points to a new version or a new setting.
2. **Read what Janus says.** At the end of the same dashboard are the warnings and the errors. Each line leads to its
   trace, which shows what took long or broke: the database, Redis, Kafka or another system.
3. **Ask Janus how it is**, on the port of the operators:

   ```bash
   curl -s "$INSTANCE:9000/q/health"
   ```

Someone who tells you about an error can give you its `traceId`: every error has one. The log and the traces find it,
and so does `GET /v1/request-log?traceId=…`.

The examples below use `$JANUS`, the address of the API, and `$TOKEN`, the access token of an operator.

## JanusDown

No instance answers Prometheus, for more than a minute. Nobody can log in. Access tokens that the applications check
with the [public keys](OAUTH.md) go on working until they expire, 15 minutes at most.

1. Do the instances run? Look at them where they run: `docker compose ps`, `kubectl get pods`.
2. If they do, is it only Prometheus that does not reach port 9000? Then `curl $JANUS/login` works, and the network or
   the settings of Prometheus changed.
3. If they do not start, the last lines of the log say why:

   | What the log says                                   | What to do                                                                                                               |
   |-----------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------|
   | A setting that is not there, such as `JANUS_ISSUER` | Set it. [Configuration](CONFIGURATION.md) says which ones Janus needs                                                    |
   | `Unable to obtain connection from database`         | Janus tries ten times, for some minutes. Look at the database, its address and its password                              |
   | `Validate failed: Migrations have failed validation` | The database has migrations of another version. Go back to the version that ran before, and do not touch the database |
   | `failed to map segment from shared object`          | `/tmp` does not let programs run, and Argon2 needs it. Mount it with `exec`                                              |
   | Nothing, and the process ends with 137              | It got more memory than it may have. See [JanusMemoryFull](#janusmemoryfull)                                             |

4. Did it begin with a new version? Go back to the last one. Migrations only add to the database, so that the version
   before still works with it. If the notes of the release say otherwise, follow them.

## JanusManyErrors

More than 1.4 % of the requests failed in the last hour, and still do. At this pace, what may fail in a month is gone in
two days.

1. In *Janus: Service*, the table *Endpoints* says which ones fail.
2. **All of them, with 503:** something that Janus needs is out. Mostly it is the database: go to
   [JanusWaitsForDatabase](#januswaitsfordatabase). While it is out Janus answers 503 at once and goes on by itself
   when it is back. Starting Janus again does not help.
3. **One of them, with 500:** that is a bug. The error is in the log with its trace. If the version is new, go back to
   the last one, and open an issue with the trace and without personal data.
4. **`/v1/auth/login`, with 503:** too many passwords at once. See [Passwords](RESILIENCE.md#passwords). More instances
   help, and so does a smaller `RATE_LIMIT_SIGN_IN` if somebody does it on purpose.

## JanusSomeErrors

The same, slower: more than 0.6 % for six hours. Nobody has to get up for it. Look for the endpoint and the error like
above. Often it is one application that asks for something in a way that Janus did not expect.

## JanusSlow

One of 20 requests takes longer than a second, for ten minutes.

1. The table *Endpoints* says which ones are slow. `/v1/auth/login` and `/v1/auth/register` are never fast, because of
   the password. If there are more of them than of anything else, there may be nothing wrong.
2. In the graph *How long requests take* each point is one request. Open a slow one: its trace shows where the time is.
   - **Many short statements, or one long:** the database. See [below](#januswaitsfordatabase).
   - **A gap with nothing in it:** Janus itself. Look at *Memory* and *Pauses to clean up*, and at the processor.
   - **Another system:** see [JanusOtherSystemOut](#janusothersystemout).

## JanusInstanceDown

One instance does not answer for five minutes, and others do. Look at it like in [JanusDown](#janusdown). Nothing is
lost with an instance: sessions, queues and jobs are in the database, and the others go on with them.

An instance that does not exist anymore goes away from Prometheus, too. If it does not, the list in `prometheus.yml` is
old.

## JanusRestarts

An instance began more than twice in half an hour.

1. How did it end before? `docker inspect` and `kubectl describe pod` say so. With 137 it got too much memory. With 3
   Java had none left, and Janus stops then on purpose, because nothing that goes on without memory does it well: see
   [JanusMemoryFull](#janusmemoryfull).
2. Did somebody kill it because of its health? Only `/q/health/live` may decide that. `/q/health/ready` is false while
   the database is out, and a new start does not bring it back.

## JanusWaitsForDatabase

Requests wait for a connection to the database, for five minutes. After five seconds each one gives up with a 503.

1. **Is the database well?** Its processor, its disk, and who waits for whom:

   ```sql
   SELECT pid, now() - query_start AS runs_for, state, wait_event_type, pg_blocking_pids(pid) AS waits_for, left(query, 80)
   FROM pg_stat_activity WHERE datname = current_database() AND state <> 'idle' ORDER BY query_start;
   ```

2. **Something else holds a lock,** such as a backup, or somebody who forgot a transaction in a console. End it:
   `SELECT pg_terminate_backend(<pid>)`.
3. **It is well, and there is just a lot to do:** give each instance more connections with
   `QUARKUS_DATASOURCE_JDBC_MAX_SIZE`. All instances together must stay below `max_connections` of the database.

## JanusMemoryFull

After it cleaned up, an instance still uses more than 85 % of its heap. Soon it does nothing but clean up, and stops
then.

1. Did it go up all at once, or a bit each day? The first is a request that wants too much, such as an export of the
   whole log. The second is a leak.
2. For a leak, keep what is in the memory before it starts again, and then start it again. The file has tokens and
   personal data, so treat it like the database:

   ```bash
   jcmd 1 GC.heap_dump /tmp/janus.hprof
   ```

3. Janus needs memory beyond the heap, too: 64 MB for each password that it checks at the same time. See
   [Passwords](RESILIENCE.md#passwords).

## JanusQueueStuck

The oldest e-mail, event, logout or record of the audit log waits for more than 15 minutes. Nothing is lost: what is in
a queue goes out as soon as it can, in the same order. *Janus: Background* shows which queue it is.

| Queue            | What to look at                                                                                                                                                                    |
|------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `emails`         | The mail server. The log says what it answered. A password that changed is the usual reason: `QUARKUS_MAILER_PASSWORD`                                                             |
| `events`         | Kafka: whether it works, whether Janus may write to the topics, and whether they exist                                                                                             |
| `logout-notices` | An application that does not answer. The others do not wait for it. See [JanusOtherSystemOut](#janusothersystemout)                                                                |
| `audit-records`  | If the log says that *the records of the audit log do not get their places in the chain*, somebody changed the end of the log: go to [JanusAuditLogChanged](#janusauditlogchanged) |

## JanusDeadLetters

Something could not be delivered, and Janus does not try again by itself.

1. See what it is, and why:

   ```bash
   curl -H "Authorization: Bearer $TOKEN" "$JANUS/v1/dead-letter?queue=events"
   ```

2. Take away the reason. Then [send them again, or throw them away](DEAD_LETTERS.md#decide). The alert ends when no
   letter is left.

## JanusJobsLate

A job should have run more than ten minutes ago. Every instance looks for jobs every few seconds, so mostly no instance
can: see whether they work at all, and whether the log has *Error occurred while executing task*.

A job that runs for long does not make this alert, and a paused one does not either.

## JanusJobFailed

1. Find out why. `$JOB` is the name in the alert:

   ```bash
   curl -H "Authorization: Bearer $TOKEN" "$JANUS/v1/job/$JOB/run?status=FAILED"
   ```

2. Most jobs do the rest the next time, so one failure while the database was out is nothing to repair. To be sure, run
   it now: `POST /v1/job/$JOB/run`.
3. `check-audit-log` fails when somebody changed the audit log. That is [another matter](#janusauditlogchanged).

## JanusRequestRecordsLost

The database was out for so long that the memory for the requests was full. The requests themselves are fine. Only the
[request log](AUDIT.md#every-request) in the database misses some of them, and the log of the application has them all.
If you have to keep them, take them from there. There is nothing to repair.

## JanusOtherSystemOut

More than half of the requests of Janus to a system fail. The label `system` says which one: `application` is one that
wants to know about logouts, and the others are where people log in with an account that they have there.

1. The log says which host it is, and what is wrong: a name that does not exist, a certificate that is not valid, or a
   status.
2. Does it work from where Janus runs? A firewall that lets nothing out is a usual reason.
3. If it is a login with Google or another provider, look at the page with their status. Everybody can still log in with
   their password in the meantime, and who has none gets one with *Forgot your password?*.
4. If it is `application`, tell who takes care of it. After some attempts the logouts are
   [dead letters](#janusdeadletters).

## JanusCountsAlone

The instances do not reach the Redis where they [count the requests together](RESILIENCE.md#many-instances). Nobody
notices, but with three instances a client gets up to three times as much.

Bring Redis back. Janus finds out by itself, in ten seconds. If Redis works, it may be slow: Janus waits only for 100 ms
(`RATE_LIMIT_REDIS_TIMEOUT`), and with a Redis on another continent that is not enough.

## JanusAuditLogChanged

The check of the night found places in the audit log that Janus did not write. Treat it like a break-in until you know
better.

1. **Change nothing**, and make a copy before you do anything else.
2. See which records it is about:

   ```bash
   curl -H "Authorization: Bearer $TOKEN" "$JANUS/v1/audit-log/integrity"
   ```

3. Follow [When there is a problem](AUDIT.md#when-there-is-a-problem). There are harmless reasons, too: a backup that
   somebody restored, or another `JANUS_ENCRYPTION_KEY`.

## JanusStolenToken

Somebody used a refresh token that was used before. Either somebody stole it, or an application has a bug and uses the
same one twice. Janus cannot know which, so it ended the session, and the user has to log in again.

1. The records say who the user is, and from where the token came:

   ```bash
   curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" -d "event=session.refresh-token-reused"
   ```

2. **Many users of one application, since its last version:** a bug. Two requests refresh at the same time, or the
   answer gets lost and the application tries with the old token. Tell who takes care of it.
3. **One user, and the address is not where they are:** a stolen token. Tell the user, end their other sessions, and ask
   them to change their password.

## JanusManyRefusedLogins

More than 100 logins in ten minutes were refused, and at least three times as many as got through. *Janus: Who gets in*
says why.

| Reason                | What it is                                                                                                         |
|-----------------------|--------------------------------------------------------------------------------------------------------------------|
| `invalid_credentials` | Somebody tries passwords. Or an application that logs in by itself has an old one: then it is always the same user |
| `too_many_attempts`   | The [limits](SECURITY.md#existing-security-controls) hold them back already                                        |

1. Where do they come from?

   ```bash
   curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" -d "event=login.refused" -d "size=100"
   ```

2. **Few addresses:** block them in front of Janus.
3. **Many addresses, and a few attempts each:** passwords from a leak. Lower `RATE_LIMIT_SIGN_IN` for now, and put
   something in front of Janus that tells people from programs.
4. Did any of them get in? The same addresses with `event=session.started`. End the sessions of these users, and ask
   them to change their password.

## JanusManyUnusualLogins

More than 20 logins in an hour came from a device and a place that the user did not have before. Each user got a
[message](NOTIFICATIONS.md) already.

If there are many refused logins at the same time, somebody tries passwords from a leak and some of them work: do what
the chapter above says. If not, it may be a new version of an application that calls itself something else, a company
with a new network, or a day when everybody travels.

## JanusManyImpersonations

Operators [acted as a user](IMPERSONATION.md) more than ten times in an hour.

1. See who it was, and which reasons they gave:

   ```bash
   curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" -d "event=session.impersonated"
   ```

2. If nobody in the support knows about it, the account of the operator may be in other hands. End all of their
   sessions: that ends the ones as other users, too. Take the permission `users:impersonate` away until you know more.

## JanusTooManyRequests

A limit refuses more than one request in a second, for ten minutes.

1. `address`, `sign-in` and `caller` are limits of [requests](RESILIENCE.md#limits-of-requests). The others stop who
   guesses.
2. Who is it? The log has the address of each request with the status 429, and `GET /v1/request-log?status=429`, too.
3. **One of your own servers,** which sends the requests of many people: put it in `RATE_LIMIT_EXEMPT`.
4. **An application that asks again and again:** it should wait for as long as `Retry-After` says. Tell who takes care
   of it.
5. **Somebody else:** nothing has to be done, because the limit works. If there is so much of it that Janus gets slow,
   block the address in front of Janus.
