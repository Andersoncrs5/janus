# The Audit Log

Janus writes down what changed, who did it, when and from where, and also what it refused to do. Nobody can change what
it wrote without leaving a trace, not even who administers the database.

There are two logs, which both say who, what, when, from where, and which trace has the rest:

|                    | The audit log                      | The log of the requests                                       |
|--------------------|------------------------------------|---------------------------------------------------------------|
| What it has        | What changed, and what was refused | [Every request](#every-request), also the ones that only read |
| Where              | `/v1/audit-log`                    | `/v1/request-log`                                             |
| Can it be changed? | Not without a trace                | As any other table                                            |
| How long           | Two years                          | A month                                                       |

## What is in a record

| Field                     | What it is                                                                                                                                                                                                           |
|---------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `event`                   | What happened: one of the [events for other systems](EVENTS.md), without `org.janus.`, or one of the three below                                                                                                     |
| `outcome`                 | `SUCCESS`, or `REFUSED` when Janus did not do it                                                                                                                                                                     |
| `summary`                 | The rest in a sentence: `The user 9b2e… gave the role 5d0a… to the user 4f1c….`                                                                                                                                      |
| `actorType`               | `USER`, `API_KEY` (a program with a key of the user), `APPLICATION` (one that acts for itself), `DELEGATED` (one that acts for a user), `ANONYMOUS` (nobody had logged in, as in a login) or `SYSTEM` (Janus itself) |
| `actorId`, `credentialId` | The user or the application that did it, and the session, the key or the secret                                                                                                                                      |
| `actingAs`                | The user in whose place an [operator](IMPERSONATION.md) did it. `actorId` is the operator then, and `actorType` is `OPERATOR`                                                                                        |
| `subject`                 | The id of who or what it is about                                                                                                                                                                                    |
| `ipAddress`, `userAgent`  | Where the request came from                                                                                                                                                                                          |
| `traceId`                 | The request in the traces and in the log of the application                                                                                                                                                          |
| `data`                    | What else there is to say: the other ids of the event, and what an update changed                                                                                                                                    |

Three things are only here, because no other system needs them:

| Event             | `data`                                   | What happened                                                           |
|-------------------|------------------------------------------|-------------------------------------------------------------------------|
| `login.refused`   | `userId`, `reason`                       | Somebody did not get in. There is no `userId` when no account was found |
| `request.refused` | `method`, `path`, `permission`, `reason` | A user who had logged in may not do it, or tried too often              |
| `api-key.refused` | `userId`, `keyId`, `reason`              | A program came with a key from an address where the key does not work   |

An update of a role, a permission, an application or a job has `changes`, with what each field was and what it is:
`{"field": "name", "from": "Support", "to": "Help desk"}`. The one of a user only has the names of the `fields`, because
a record never has a name, an e-mail, a password, a code or a token. The one text that a person writes is the `reason`
in `session.impersonated`. A `PATCH` that changes nothing leaves no record. Who reads data is only in the log of the
[requests](#every-request), except who exports this log.

The log of the application has the same sentences, as `INFO` for what happened and as `WARN` for what was refused:

```text
2030-01-01 10:00:00,130 INFO  [or.ja.mo.au.ad.in.ev.AuditedEvents] [0af7…319c] [USER:9b2e…] The user 9b2e… changed the role 5d0a…: name from "Support" to "Help desk".
```

A record is written in the same transaction as the change, so there is no change without a record, and no record of
something that did not happen.

## Read it

| Endpoint                      | Who            | What it gives                                                                           |
|-------------------------------|----------------|-----------------------------------------------------------------------------------------|
| `GET /v1/audit-log`           | `audit:read`   | The records, the newest first                                                           |
| `GET /v1/audit-log/me`        | Every user     | What they did, and what happened to their account, without saying which operator did it |
| `GET /v1/audit-log/export`    | `audit:export` | All the records in a file: `format=ndjson` (the default) or `format=csv`                |
| `GET /v1/audit-log/integrity` | `audit:read`   | Whether somebody changed the log                                                        |

The first one and the export have the filters `event`, `outcome`, `actorId`, `actingAs`, `subject`, `ipAddress`,
`traceId`, `occurredAt_min` and `occurredAt_max`. `event=user.` with `event_match=STARTS_WITH` finds all that happened
to users: [filters](LISTS.md) work as in every list. A page has the field `next` while there is more: send it back in
`before`.

```bash
# Who tried to get in since yesterday, and did not
curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" \
  -d event=login.refused --data-urlencode "occurredAt_min=$(date -u -d yesterday +%FT%TZ)"

# What an operator did
curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" -d "actorId=$OPERATOR"
```

## Every request

Who looked at what is not a change, but sometimes it matters as much. `GET /v1/request-log` needs `request-log:read` and
has all requests that Janus answered, the newest first: the endpoints, the pages, and the ones of OAuth 2.0.

```json
{
  "id": 184467, "occurredAt": "2030-01-01T10:00:00.123456Z",
  "method": "GET", "route": "/v1/user/{userId}", "path": "/v1/user/4f1c…", "status": 200, "durationMillis": 12,
  "actorType": "USER", "actorId": "9b2e…", "credentialId": "71aa…",
  "ipAddress": "203.0.113.9", "userAgent": "Firefox", "traceId": "0af7651916cd43dd8448eb211c80319c"
}
```

| Filter                                               | What it finds                                                                         |
|------------------------------------------------------|---------------------------------------------------------------------------------------|
| `actorId`, `credentialId`                            | What a user or an application did, or what somebody did with one session or key       |
| `actingAs`                                           | What operators asked for in the place of a user                                       |
| `path`, `path_match`                                 | One path, or all that begin like that: `path=/v1/user/` with `path_match=STARTS_WITH` |
| `method`, `status`                                   | `POST`, `404`. 499 means that nobody waited for the answer                            |
| `status_min`, `status_max`                           | `status_min=500` finds what failed because of the server                              |
| `duration_min`, `duration_max`                       | How many milliseconds it took: `duration_min=1000` finds what is slow                 |
| `ipAddress`, `traceId`                               | Where it came from, or the one request that an error names in `traceId`               |
| `occurredAt_min`, `occurredAt_max`, `before`, `size` | As in the audit log                                                                   |

It never has what is after the `?` of an address, a body or a header, because those have the secrets. A request is in
the database about a second after its answer. While the database is out, up to 20,000 requests wait in the memory; the
ones after that are lost there, and counted in `janus_request_records_lost_total`, but the log of the application has
them.

The log of the application has a line for each request too, and says in every other line who made the request that
caused it:

```text
2030-01-01 10:00:00,135 INFO  [or.ja.mo.ac.RecordRequestUseCase] [0af7…319c] [USER:9b2e…] GET /v1/user/4f1c… 200 in 12 ms, from 203.0.113.9
```

Many requests need many rows: at 100 requests per second a month has 260 million of them, and the requests stay for half
a year. `REQUEST_LOG_SKIP` leaves out paths such as `/v1/access/`, `REQUEST_LOG_SAVE=false` keeps only the lines in the
log, and [RETENTION.md](RETENTION.md) says how to keep them for less.

## What makes a change visible

- **A signature.** Janus signs each record with a key that comes from `JANUS_ENCRYPTION_KEY`. Who can only write to the
  database cannot make a record, nor change one.
- **A chain.** A moment after it is written, each record gets a number and the hash of the record before it. Who removes
  one leaves a hole, and nobody can put a record between two others.
- **Two ends.** Janus also signs where the log starts, which moves when the old records are deleted, and where it ends.
  So the first and the last records cannot disappear either.
- **The database** refuses to update a record that has its number. That stops mistakes, not somebody who wants to do it.

A [job](JOBS.md) reads the whole log every night, at 04:10, and `GET /v1/audit-log/integrity` does it at any time:

| Problem       | What it means                                                                       |
|---------------|-------------------------------------------------------------------------------------|
| `MISSING`     | The records from one number to another are not there                                |
| `CHANGED`     | The records do not say what Janus wrote, or Janus did not write them                |
| `END_CHANGED` | The log does not end where Janus left it, so any of the last records may be missing |

### What it cannot see

Who has the database **and** `JANUS_ENCRYPTION_KEY` can write another log, and who deletes all of it leaves a log that
looks new. Against both there is something to keep in another place, where who administers the database cannot reach it:

- The log of the application. When all is well, the job of the night writes how many records there are and the hash
  of the last one: `The audit log is intact: it has 1284 records, and the hash of the last one, 1284, is n4bQ…`. If
  the record 1284 has another hash next month, or is not there, somebody wrote another log.
- An export, now and then.

And keep `JANUS_ENCRYPTION_KEY` out of the backups of the database.

## Check an exported file

Who gets a file in the format `ndjson` can check it without Janus and without any key:

```console
$ python3 ops/scripts/check-audit-log.py audit-log.ndjson
The 1284 records are right. The last one, 1284, has the hash n4bQgYhMfWWaL-qgxVrQFaO_TxsrC4Is0V1sFbDwCgg
```

That says that nobody changed one line. To know that nobody wrote the whole file again, compare the last hash with
`GET /v1/audit-log/integrity`, or with the log of the application. Add `--filtered` when the export had a filter.

The hash is the SHA-256, in base64url without padding, of the line without the field `hash`:

```json
{"position":2,"previousHash":"…","occurredAt":"2026-12-24T14:32:05.123456Z","event":"user.created", … ,"data":{…},"hash":"…"}
```

## When there is a problem

1. **Repair nothing.** Make a copy first: `pg_dump --table=audit_logs --table=audit_chain_ends`.
2. Compare it with the last export, or with a backup, to know what the records said.
3. Find out who could write to the database at that time. The records that stay are still worth something: they have
   their signatures.
4. Restoring a backup also cuts the log. The check does not complain, because the end goes back with the rest, but the
   log of the application still has the hashes of the days that are gone. Write down when and why it was done.

If the application says once a minute that *the records of the audit log do not get their places in the chain*, somebody
changed or removed the end of the log. Everything else goes on, and the new records wait, signed. After the copy, start
another chain:

```sql
TRUNCATE audit_logs, audit_chain_ends;
```

## How long the records stay

Two years, or what `KEEP_AUDIT_LOG_FOR` or [an operator](RETENTION.md) says. The older ones are deleted every night, at
04:00, and the check does not miss them. Export them before if you need them for longer.

The log has ids, IP addresses and the names of browsers, which are personal data while they lead to somebody. The
Brazilian law asks who offers an application to keep who used it, when and from where for six months (Marco Civil da
Internet, article 15), and its data protection law (LGPD) asks for a reason to keep more than that. Security and the
exercise of rights are such reasons. Choose the time with who answers for that in your organization.

A deleted user stays in the log only as an id.

## When `JANUS_ENCRYPTION_KEY` changes

Put the former key in `JANUS_SECURITY_ENCRYPTION_PREVIOUS_KEYS`, and leave it there for as long as the records of its
time stay. Without it Janus cannot tell whether their signatures are right, and the check says that all of them changed.
