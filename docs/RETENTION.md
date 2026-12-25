# How long Janus remembers

Janus writes down who logged in, who did what, which jobs ran and which messages came and went. All of that grows, and
some of it is about people. So every history has two answers: whether what is old may go away, and how long it stays
before that.

| History          | What it has                                                                                  | Stays for | May it go away?                  | For how long              |
|------------------|----------------------------------------------------------------------------------------------|-----------|----------------------------------|---------------------------|
| `access-records` | Sessions that ended, devices that nobody used, API keys that expired, and attempts to log in | 185 days  | `DELETE_OLD_ACCESS_RECORDS=true` | `KEEP_ACCESS_RECORDS_FOR` |
| `audit-log`      | [What happened, and who did it](AUDIT.md)                                                    | 2 years   | `DELETE_OLD_AUDIT_LOG=true`      | `KEEP_AUDIT_LOG_FOR`      |
| `request-log`    | [Every request to the API](AUDIT.md#every-request)                                           | 185 days  | `DELETE_OLD_REQUEST_LOG=true`    | `KEEP_REQUEST_LOG_FOR`    |
| `job-runs`       | [When each job ran, and what it did](JOBS.md)                                                | 90 days   | `DELETE_OLD_JOB_RUNS=true`       | `KEEP_JOB_RUNS_FOR`       |
| `inbox`          | [The commands that came through Kafka](COMMANDS.md), and how they ended                      | 30 days   | `DELETE_OLD_INBOX=true`          | `KEEP_INBOX_FOR`          |
| `outbox`         | [The events that went to Kafka](EVENTS.md#see-what-went)                                     | 30 days   | `DELETE_OLD_OUTBOX=true`         | `KEEP_OUTBOX_FOR`         |
| `dead-letters`   | [What could not be delivered](DEAD_LETTERS.md), and waits for an operator                    | 90 days   | `DELETE_OLD_DEAD_LETTERS=true`   | `KEEP_DEAD_LETTERS_FOR`   |

The variables are in `janus.retention` of `application.yaml`. A time is a number of days, such as `P400D`. With
`DELETE_OLD_…=false` nothing of that history ever goes away, whatever the time says.

## A log stays for six months at least

The first three are logs: they answer who did what, when and from where. Brazilian law wants who offers an application
to keep that for six months (Marco Civil da Internet, article 15). So Janus does not take less than 184 days for them,
which is the longest that six months can be:

- With less in the settings Janus does not start, and says which setting is wrong.
- With less in the API the answer is 400, and says how much it has to be.

`KEEP_LOGS_AT_LEAST` changes the limit. Lower it only when you know that no law and no contract of yours wants more:
`KEEP_LOGS_AT_LEAST=P7D` with `KEEP_REQUEST_LOG_FOR=P7D` keeps the requests for a week.

## Change it without a restart

The settings are where it starts. An operator can choose something else, which counts for all instances from the next
night on:

| Request                          | Permission         | What it does                                                          |
|----------------------------------|--------------------|-----------------------------------------------------------------------|
| `GET /v1/retention`              | `retention:read`   | How long each history stays, and the least that you may choose        |
| `GET /v1/retention/{history}`    | `retention:read`   | One of them                                                           |
| `PUT /v1/retention/{history}`    | `retention:update` | `{"deletesOld": true, "keepForDays": 365}` changes one, or part of it |
| `DELETE /v1/retention/{history}` | `retention:update` | The settings count again                                              |

```shell
curl -X PUT https://id.example.com/v1/retention/audit-log \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"keepForDays": 1825}'
```

The [audit log](AUDIT.md) knows who changed it, from what and to what (`retention.updated`).

## When it goes away

Every night two [jobs](JOBS.md) delete what is too old, and it is gone for good: `delete-old-rows` at 03:40, and
`forget-audit-records` at 04:00 for the audit log, which only loses its oldest end so that the rest still proves itself.
Start them at `/v1/job/{name}/run` when you do not want to wait. Export what you need for longer before:
`GET /v1/audit-log/export`.

Nothing here keeps a person who [asks to be forgotten](PERSONAL_DATA.md). Their data goes away at once, and what stays
has only an id.

Some rows have no history: codes, links, challenges and tokens go away as soon as they do not work anymore.
