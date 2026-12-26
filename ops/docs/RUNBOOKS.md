# Runbooks

What to do when an alert of [`alerts.yml`](../observability/prometheus/alerts.yml) is on. Each alert has a chapter with
its name, and links to it.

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

   It also says how Redis, Kafka and the mail server are, and what Janus does without them.
4. **Look at the system that it needs.** PostgreSQL, Redis, Kafka and the machines have dashboards of their own.

Someone who tells you about an error can give you its `traceId`: every error has one. The log and the traces find it,
and so does `GET /v1/request-log?traceId=…`.

The examples below use `$JANUS`, the address of the API, and `$TOKEN`, the access token of an operator.

## JanusDown

No instance answers Prometheus, for more than a minute. Nobody can log in. Access tokens that the applications check
with the [public keys](../../api/docs/OAUTH.md) go on working until they expire, 15 minutes at most.

1. Do the instances run? Look at them where they run: `docker compose ps`, `kubectl get pods`.
2. If they do, is it only Prometheus that does not reach port 9000? Then `curl $JANUS/login` works, and the network or
   the settings of Prometheus changed.
3. If they do not start, the last lines of the log say why:

   | What the log says                                    | What to do                                                                                                            |
   |------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------|
   | A setting that is not there, such as `JANUS_ISSUER`  | Set it. [Configuration](../../api/docs/CONFIGURATION.md) says which ones Janus needs                                  |
   | `Unable to obtain connection from database`          | Janus tries ten times, for some minutes. Look at the database, its address and its password                           |
   | `Validate failed: Migrations have failed validation` | The database has migrations of another version. Go back to the version that ran before, and do not touch the database |
   | `failed to map segment from shared object`           | `/tmp` does not let programs run, and Argon2 needs it. Mount it with `exec`                                           |
   | Nothing, and the process ends with 137               | It got more memory than it may have. See [JanusMemoryFull](#janusmemoryfull)                                          |

4. Did it begin with a new version? Go back to the last one. The tables of a release also fit [the one
   before](RELEASES.md#go-back), unless its notes say something else.

## JanusManyErrors

More than 1.4 % of the requests failed in the last hour, and still do. At this pace, what may fail in a month is gone in
two days.

1. In *Janus: Service*, the table *Endpoints* says which ones fail.
2. **All of them, with 503:** something that Janus needs is out. Mostly it is the database: go to
   [JanusWaitsForDatabase](#januswaitsfordatabase). While it is out Janus answers 503 at once and goes on by itself
   when it is back. Starting Janus again does not help.
3. **One of them, with 500:** that is a bug. The error is in the log with its trace. If the version is new, go back to
   the last one, and open an issue with the trace and without personal data.
4. **`/v1/auth/login`, with 503:** too many passwords at once. See [Passwords](../../api/docs/RESILIENCE.md#passwords).
   More instances help, and so does a smaller `RATE_LIMIT_SIGN_IN` if somebody does it on purpose.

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
   [Passwords](../../api/docs/RESILIENCE.md#passwords).

## JanusQueueStuck

The oldest e-mail, event, command, logout or record of the audit log waits for more than 15 minutes. Nothing is lost:
what is in a queue goes out as soon as it can, in the same order. *Janus: Background* shows which queue it is.

| Queue            | What to look at                                                                                                                                                                                                                                                                                                                      |
|------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `emails`         | The mail server. The log says what it answered. A password that changed is the usual reason: `QUARKUS_MAILER_PASSWORD`                                                                                                                                                                                                               |
| `events`         | Kafka: whether it works, whether Janus may write to the topics, and whether they exist                                                                                                                                                                                                                                               |
| `commands`       | `GET /v1/inbox?status=WAITING&nextAttemptAt_max=` with the time of now has the late ones. Look at the lag of the group `janus-retries` in *Janus: Kafka*, and whether the topics of [COMMANDS.md](../../api/docs/COMMANDS.md#turn-them-on) exist. If a message is not there anymore, the application may send the same command again |
| `logout-notices` | An application that does not answer. The others do not wait for it. See [JanusOtherSystemOut](#janusothersystemout)                                                                                                                                                                                                                  |
| `audit-records`  | If the log says that *the records of the audit log do not get their places in the chain*, somebody changed the end of the log: go to [JanusAuditLogChanged](#janusauditlogchanged)                                                                                                                                                   |

## JanusDeadLetters

Something could not be delivered, and Janus does not try again by itself.

1. See what it is, and why:

   ```bash
   curl -H "Authorization: Bearer $TOKEN" "$JANUS/v1/dead-letter?queue=events"
   ```

2. Take away the reason. Then [send them again, or throw them away](../../api/docs/DEAD_LETTERS.md#decide). The alert
   ends when no letter is left.

## JanusJobsLate

A job should have run more than ten minutes ago. Every instance looks for jobs every few seconds, so mostly no instance
can: see whether they work at all, and whether the log has *Error occurred while executing task*.

A job that runs for long does not make this alert, and a paused one does not either.

## JanusJobFailed

1. Find out why. `$JOB` is the name in the alert:

   ```bash
   curl -H "Authorization: Bearer $TOKEN" "$JANUS/v1/job/$JOB/run?status=FAILED"
   ```

2. Janus tries again by itself, [five times in half an hour](../../api/docs/JOBS.md), and most jobs do the rest the next
   time. So one failure while the database was out is nothing to repair. To be sure, run it now: `POST
   /v1/job/$JOB/run`.
3. `check-audit-log` fails when somebody changed the audit log. That is [another matter](#janusauditlogchanged).

## JanusRequestRecordsLost

The database was out for so long that the memory for the requests was full. The requests themselves are fine. Only the
[request log](../../api/docs/AUDIT.md#every-request) in the database misses some of them, and the log of the application
has them all. If you have to keep them, take them from there. There is nothing to repair.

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

The instances do not reach the Redis where they [count the requests
together](../../api/docs/RESILIENCE.md#many-instances). Nobody notices, but with three instances a client gets up to
three times as much.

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

3. Follow [When there is a problem](../../api/docs/AUDIT.md#when-there-is-a-problem). There are harmless reasons, too: a
   backup that somebody restored, or another `JANUS_ENCRYPTION_KEY`.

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
| `too_many_attempts`   | The [limits](../../api/docs/SECURITY.md#how-it-protects-the-accounts) hold them back already                       |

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
[message](../../api/docs/NOTIFICATIONS.md) already.

If there are many refused logins at the same time, somebody tries passwords from a leak and some of them work: do what
the chapter above says. If not, it may be a new version of an application that calls itself something else, a company
with a new network, or a day when everybody travels.

## JanusManyImpersonations

Operators [acted as a user](../../api/docs/IMPERSONATION.md) more than ten times in an hour.

1. See who it was, and which reasons they gave:

   ```bash
   curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" -d "event=session.impersonated"
   ```

2. If nobody in the support knows about it, the account of the operator may be in other hands. End all of their
   sessions: that ends the ones as other users, too. Take the permission `users:impersonate` away until you know more.

## JanusTooManyRequests

A limit refuses more than one request in a second, for ten minutes.

1. `address`, `sign-in` and `caller` are limits of [requests](../../api/docs/RESILIENCE.md#limits-of-requests). The
   others stop who guesses.
2. Who is it? The log has the address of each request with the status 429, and `GET /v1/request-log?status=429`, too.
3. **One of your own servers,** which sends the requests of many people: put it in `RATE_LIMIT_EXEMPT`.
4. **An application that asks again and again:** it should wait for as long as `Retry-After` says. Tell who takes care
   of it.
5. **Somebody else:** nothing has to be done, because the limit works. If there is so much of it that Janus gets slow,
   block the address in front of Janus.

## JanusDatabaseOut

PostgreSQL lets nobody in. Janus answers 503 to everything, keeps nothing half done, and goes on by itself when the
database is back.

1. **Does it run?** `docker compose ps postgres`, or the page of whoever runs it for you.
2. **Read its log.** The usual reasons are:

   | What it says                           | What to do                                                                           |
   |----------------------------------------|--------------------------------------------------------------------------------------|
   | `No space left on device`              | See [JanusDiskFull](#janusdiskfull)                                                  |
   | `the database system is starting up`   | Wait. After a crash it reads what it wrote last, which takes some minutes            |
   | `password authentication failed`       | Only the exporter cannot get in. `ops/docker/postgres/monitor.sql` gives it its user |
   | `sorry, too many clients already`      | See [JanusFewConnectionsLeft](#janusfewconnectionsleft)                              |
   | `invalid page`, `could not read block` | A disk is broken. Do not start it again and again: go to the backup                  |

3. **It does not come back?** Use the replica, or the last backup. Set `QUARKUS_DATASOURCE_JDBC_URL` to the new address
   and start the instances one after the other.

## JanusFewConnectionsLeft

More than 85 % of the connections that PostgreSQL allows are taken. At 100 % the next one is refused, and that may be
yours.

1. In *Janus: PostgreSQL*, the graph *Connections by what they do* says whether they work. Many that are `idle` are only
   too many: all instances together must stay below `max_connections`, so make `QUARKUS_DATASOURCE_JDBC_MAX_SIZE`
   smaller, or `max_connections` larger.
2. Who has them?

   ```sql
   SELECT usename, application_name, client_addr, state, count(*)
   FROM pg_stat_activity WHERE backend_type = 'client backend' GROUP BY 1, 2, 3, 4 ORDER BY 5 DESC;
   ```

3. With many instances, put PgBouncer between them and the database.

## JanusLongTransaction

A transaction is open for more than 15 minutes. What it locked stays locked, and PostgreSQL keeps every old row that it
might still want to read. No request of Janus takes that long, because a statement has 30 seconds.

1. Who is it?

   ```sql
   SELECT pid, usename, application_name, state, now() - xact_start AS open_for, left(query, 80)
   FROM pg_stat_activity WHERE xact_start IS NOT NULL ORDER BY xact_start LIMIT 5;
   ```

2. A backup or a migration needs its time. Somebody who forgot a transaction in a console does not:
   `SELECT pg_terminate_backend(<pid>)`.

## JanusRedisOut

Redis does not answer for five minutes. Janus works on, but [each instance counts for itself](#januscountsalone).

Start it again. There is nothing in it that has to be saved: it only knows how many requests came in the last minutes.

## JanusRedisForgets

Redis is full, and throws counts away before their time. A client whose count is gone begins from zero, so the limits
let more through than they should.

1. Does somebody else use the same Redis? The keys of Janus begin with `RATE_LIMIT_REDIS_PREFIX`. The others belong
   somewhere else.
2. Are there very many keys? Each address that asks for something has one. An attack from many addresses looks like
   this: see [JanusTooManyRequests](#janustoomanyrequests).
3. Otherwise give it more: `maxmemory`. A count needs about 100 bytes.

## JanusKafkaOut

No broker of Kafka answers for five minutes. Nobody notices in Janus: the events for other systems wait in the database,
and go out in their order when Kafka is back. The other systems do not hear about new users meanwhile, and nobody reads
their commands.

1. Do the brokers run? `docker compose ps kafka`, `docker compose logs kafka`.
2. Is it only the network? `curl -s "$INSTANCE:9000/q/health/well"` says whether Janus reaches them.
3. When it is back, *Wait in Janus* in *Janus: Kafka* goes down to 0. If it does not, see
   [JanusQueueStuck](#janusqueuestuck).

## JanusKafkaWithoutCopies

Some partitions have fewer copies than they should, for ten minutes. All goes on, until one more broker is lost.

1. *Brokers* in *Janus: Kafka* says how many there are. Is one of them out? Bring it back, and it catches up by itself.
2. Are all of them there? Then one is too slow, mostly because of its disk:
   `kafka-topics.sh --bootstrap-server "$KAFKA" --describe --under-replicated-partitions`.

## JanusReaderBehind

A group of readers has more than 1000 messages of a topic in front of it, for 15 minutes.

1. In *Janus: Kafka*, *How far behind each reader is* says whether it catches up. Then there was just a lot at once.
2. **It is `janus`:** Janus does not read the commands of the applications. One command that fails holds up the ones
   behind it for some seconds. Look for it in the log, and in the [dead letters](#janusdeadletters).
3. **It is another system:** tell who takes care of it. A group without members has nobody who reads. Kafka throws
   messages away after a week, unless you set something else, so it must not take longer than that.

## JanusContainerFull

A container uses more than 90 % of the memory that it may have, for ten minutes. At 100 % the machine ends it.

1. **It is Janus:** 64 MB for each password that it checks at the same time come on top of the heap. See
   [Passwords](../../api/docs/RESILIENCE.md#passwords), and [JanusMemoryFull](#janusmemoryfull) if it goes up a bit each
   day.
2. **It is another one:** give it more, unless it goes up for ever.

## JanusProcessKilled

The machine had no memory left, or a container had none of its own, and a process had to go.

1. `dmesg | grep -i "killed process"` says which one.
2. Did it come back? See [JanusRestarts](#janusrestarts) for Janus, and *Runs since* in *Janus: Machines* for the
   others.
3. Give a limit to what may grow, and more memory to what needs it.

## JanusMachineFull

A machine has less than 5 % of its memory left, for ten minutes. Soon it begins to [end processes](#janusprocesskilled).

*Janus: Machines* shows which container uses the most. Move one to another machine, or get a larger one.

## JanusMachineBusy

The processors of a machine have no pause for 15 minutes. Everything on it is slow.

1. *What the processors do* says for whom. `iowait` is the disk, and `steal` is another virtual machine that takes them.
2. If it is Janus, look at the logins: each password takes a tenth of a second of a processor, on purpose. See
   [JanusManyRefusedLogins](#janusmanyrefusedlogins).
3. If all is as it should be, add an instance on another machine.

## JanusDiskFills

At the pace of the last six hours a disk is full in less than a day.

1. What grows? `du -xh --max-depth=2 /var/lib/docker | sort -h | tail`.
2. **PostgreSQL:** *Tables* in *Janus: PostgreSQL* says which one. Mostly it is `request_records`, the log of the
   requests. [Keep it for a shorter time](../../api/docs/RETENTION.md).
3. **Kafka:** set how much each topic may keep, with `retention.bytes` or `retention.ms`.
4. **Logs of containers:** Docker keeps them for ever, unless you set `max-size`.

## JanusDiskFull

A disk has less than 5 % left. PostgreSQL stops when there is nothing left, and Kafka does too.

1. Make room at once with something that nobody needs: old images (`docker image prune`), old logs, old backups.
   **Never delete a file of PostgreSQL by hand,** and least of all in `pg_wal`.
2. Then find out what it was: [JanusDiskFills](#janusdiskfills).

## JanusNobodyWatches

An exporter or one of the tools does not answer Prometheus, for ten minutes. The system behind it may be well, but its
alerts are quiet now.

1. <http://localhost:9090/targets> says which one and why.
2. `docker compose ps` in `ops/docker` shows whether it runs.
3. Is it `collector`, `tempo` or `loki`? Then there are no traces or no logs from this time. Janus works on without
   them.
