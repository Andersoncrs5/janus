# The Audit Log

Janus writes down what changed, who did it, when and from where, and also what it refused to do. Nobody can change what it
wrote without leaving a trace, not even who administers the database.

## What is in a record

| Field                     | What it is                                                                                                                                                                   |
|---------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `event`                   | What happened: one of the [events for other systems](EVENTS.md), without `org.janus.`, or one of the three below                                                             |
| `outcome`                 | `SUCCESS`, or `REFUSED` when Janus did not do it                                                                                                                             |
| `actorType`               | `USER`, `API_KEY` (a program with a key of the user), `APPLICATION` (one that acts for itself), `DELEGATED` (one that acts for a user), `ANONYMOUS` (nobody had logged in, as in a login) or `SYSTEM` (Janus itself) |
| `actorId`, `credentialId` | The user or the application that did it, and the session, the key or the secret                                                                                              |
| `subject`                 | The id of who or what it is about                                                                                                                                            |
| `ipAddress`, `userAgent`  | Where the request came from                                                                                                                                                  |
| `traceId`                 | The request in the traces and in the log of the application                                                                                                                  |
| `data`                    | The other ids of the event                                                                                                                                                   |

Three things are only here, because no other system needs them:

| Event             | `data`                                   | What happened                                                           |
|-------------------|------------------------------------------|-------------------------------------------------------------------------|
| `login.refused`   | `userId`, `reason`                       | Somebody did not get in. There is no `userId` when no account was found |
| `request.refused` | `method`, `path`, `permission`, `reason` | A user who had logged in may not do it, or tried too often              |
| `api-key.refused` | `userId`, `keyId`, `reason`              | A program came with a key from an address where the key does not work   |

A record never has a password, a code, a token, a name or an e-mail, and it does not say what a value was before. Who reads
data is not recorded, except who exports this log.

A record is written in the same transaction as the change, so there is no change without a record, and no record of
something that did not happen.

## Read it

| Endpoint                      | Who            | What it gives                                                                           |
|-------------------------------|----------------|-----------------------------------------------------------------------------------------|
| `GET /v1/audit-log`           | `audit:read`   | The records, the newest first                                                           |
| `GET /v1/audit-log/me`        | Every user     | What they did, and what happened to their account, without saying which operator did it |
| `GET /v1/audit-log/export`    | `audit:export` | All the records in a file: `format=ndjson` (the default) or `format=csv`                |
| `GET /v1/audit-log/integrity` | `audit:read`   | Whether somebody changed the log                                                        |

The first one and the export have the filters `event` (`user.created`, or `user.*` for all that start like that), `outcome`,
`actorId`, `subject`, `ipAddress`, `from` and `to`. A page has the field `next` while there is more: send it back in
`before`.

```bash
# Who tried to get in since yesterday, and did not
curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" \
  -d event=login.refused --data-urlencode "from=$(date -u -d yesterday +%FT%TZ)"

# What an operator did
curl -G "$JANUS/v1/audit-log" -H "Authorization: Bearer $TOKEN" -d "actorId=$OPERATOR"
```

## What makes a change visible

- **A signature.** Janus signs each record with a key that comes from `JANUS_ENCRYPTION_KEY`. Who can only write to the
  database cannot make a record, nor change one.
- **A chain.** A moment after it is written, each record gets a number and the hash of the record before it. Who removes one
  leaves a hole, and nobody can put a record between two others.
- **Two ends.** Janus also signs where the log starts, which moves when the old records are deleted, and where it ends. So
  the first and the last records cannot disappear either.
- **The database** refuses to update a record that has its number. That stops mistakes, not somebody who wants to do it.

A [job](JOBS.md) reads the whole log every night, at 04:10, and `GET /v1/audit-log/integrity` does it at any time:

| Problem       | What it means                                                                       |
|---------------|-------------------------------------------------------------------------------------|
| `MISSING`     | The records from one number to another are not there                                |
| `CHANGED`     | The records do not say what Janus wrote, or Janus did not write them                |
| `END_CHANGED` | The log does not end where Janus left it, so any of the last records may be missing |

### What it cannot see

Who has the database **and** `JANUS_ENCRYPTION_KEY` can write another log, and who deletes all of it leaves a log that looks
new. Against both there is something to keep in another place, where who administers the database cannot reach it:

- The log of the application. When all is well, the job of the night writes how many records there are and the hash
  of the last one: `The audit log is intact: it has 1284 records, and the hash of the last one, 1284, is n4bQ…`. If
  the record 1284 has another hash next month, or is not there, somebody wrote another log.
- An export, now and then.

And keep `JANUS_ENCRYPTION_KEY` out of the backups of the database.

## Check an exported file

Who gets a file in the format `ndjson` can check it without Janus and without any key:

```console
$ python3 tools/check-audit-log.py audit-log.ndjson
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
3. Find out who could write to the database at that time. The records that stay are still worth something: they have their
   signatures.
4. Restoring a backup also cuts the log. The check does not complain, because the end goes back with the rest, but the log
   of the application still has the hashes of the days that are gone. Write down when and why it was done.

If the application says once a minute that *the records of the audit log do not get their places in the chain*, somebody
changed or removed the end of the log. Everything else goes on, and the new records wait, signed. After the copy, start
another chain:

```sql
TRUNCATE audit_logs, audit_chain_ends;
```

## How long the records stay

Two years, or what `KEEP_AUDIT_LOG_FOR` says. The older ones are deleted every night, at 04:00, and the check does not miss
them. Export them before if you need them for longer.

The log has ids, IP addresses and the names of browsers, which are personal data while they lead to somebody. The Brazilian
law asks who offers an application to keep who used it, when and from where for six months (Marco Civil da Internet, article
15), and its data protection law (LGPD) asks for a reason to keep more than that. Security and the exercise of rights are
such reasons. Choose the time with who answers for that in your organization.

A deleted user stays in the log only as an id.

## When `JANUS_ENCRYPTION_KEY` changes

Put the former key in `JANUS_SECURITY_ENCRYPTION_PREVIOUS_KEYS`, and leave it there for as long as the records of its time
stay. Without it Janus cannot tell whether their signatures are right, and the check says that all of them changed.
