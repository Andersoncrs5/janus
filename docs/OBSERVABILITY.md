# Observability

How to know whether Janus is well, and what happens inside of it.

What is only for operators has a port of its own, 9000. Nobody else should reach it: keep it out of the load balancer.

## Health

| Address           | What it says                                    | What it is for                                     |
|-------------------|-------------------------------------------------|----------------------------------------------------|
| `/q/health/live`  | Whether the process works                       | Start it again when it does not                    |
| `/q/health/ready` | Whether it can answer, which needs the database | Send no requests while it cannot                   |
| `/q/health/well`  | How Redis, Kafka and the mail server are        | Find out what is wrong. Nothing has to stop for it |
| `/q/health`       | All of it, and is bad when one part is          | Look at it yourself                                |

Redis, Kafka, mail servers and applications that are out do not make Janus unready: what is for them waits in the
database. So never let a load balancer or an orchestrator look at anything but `live` and `ready`. `well` also says what
Janus does meanwhile:

```json
{
  "status": "DOWN",
  "checks": [
    { "name": "Kafka", "status": "DOWN", "data": { "state": "Does not answer. The messages wait in the database" } },
    { "name": "Mail server", "status": "UP", "data": { "state": "Gets the e-mails" } },
    { "name": "Redis", "status": "UP", "data": { "state": "Counts requests for all instances together" } }
  ]
}
```

## Metrics

Prometheus reads them at `/q/metrics`, on port 9000. Besides the usual ones of the JVM, of HTTP and of the database,
there are:

| Metric                                        | Labels              | What it counts                                                                                                                                                                                                                                                                                        |
|-----------------------------------------------|---------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `janus_events_total`                          | `type`              | What changed, by the types of [Events for Other Systems](EVENTS.md) without `org.janus.`, such as `session.started` for the logins                                                                                                                                                                    |
| `janus_refusals_total`                        | `type`, `reason`    | What was refused: `login.refused`, `request.refused` and `api-key.refused`, and the code of the answer                                                                                                                                                                                                |
| `janus_deliveries_total`                      | `queue`, `outcome`  | What became of the `emails`, the `events` for Kafka, the `logout-notices` for applications and the `commands` of applications: `delivered`, `refused` by the other side, `postponed` until another attempt, or `given-up`                                                                             |
| `janus_queue_size`, `janus_queue_age_seconds` | `queue`             | How many wait in the same queues, in the one of the `dead-letters` ([what could not be delivered](DEAD_LETTERS.md)) in the one of the `audit-records` without a place in the chain and in the one of the `jobs` that should run by now, and for how long the oldest one. Every instance says the same |
| `janus_oauth_tokens_total`                    | `grant`, `outcome`  | What the applications that asked for tokens heard: `given`, or the code of the error                                                                                                                                                                                                                  |
| `janus_throttled_total`                       | `action`            | What did not get through because there was too much of it: `address`, `sign-in` and `caller` are the [limits of requests](RESILIENCE.md), and the others are attempts to guess                                                                                                                        |
| `janus_rate_limit_fallbacks_total`            |                     | How many requests an instance counted for itself, because the [Redis](RESILIENCE.md#many-instances) that they share did not answer                                                                                                                                                                    |
| `janus_database_retries_total`                | `reason`            | What went again because two transactions got in the way of each other (`conflict`), or because a [connection broke](RESILIENCE.md#the-database) (`connection`)                                                                                                                                        |
| `janus_outbound_requests_seconds`             | `system`, `outcome` | How long requests to other systems take, such as `application` for the logouts, and their status, or `failed` when there was no answer                                                                                                                                                                |
| `janus_request_records_lost_total`            |                     | How many [requests](AUDIT.md#every-request) are only in the log of the application, because the database was out for long                                                                                                                                                                             |
| `janus_audit_problems`                        |                     | How many places of the audit log somebody changed, by the last check, which one of the instances makes every night                                                                                                                                                                                    |
| `janus_job_runs_seconds`                      | `name`, `outcome`   | How often each [job](JOBS.md) ran, how long it took, and whether it `succeeded` or `failed`                                                                                                                                                                                                           |

The steps of `http_server_requests_seconds_bucket` add up over many instances, so that *95 % of the requests take less
than this* is true for all of them together. Prometheus also gets the trace of one request for each step: a point on the
graph leads to what happened in it. It has to ask for that, with `--enable-feature=exemplar-storage`.

## Traces

Janus tells its traces to an OpenTelemetry collector, when `OTEL_EXPORTER_OTLP_ENDPOINT` says where it is. A trace
begins with the request, or goes on with the one of who asks (`traceparent`), and has:

- Each statement for the database and each command for Redis. A statement never shows its values.
- Each request to another system, and the attempts after the first.
- What happens later because of the request: the events in Kafka, the e-mails and the logouts. The ones who read the
  events get the trace in their headers, and go on with it.
- Who asked, in `janus.actor`, and the operator behind them in `janus.actor.acting_as`.

Each run of a job is a trace, too. `OTEL_TRACES_SAMPLER_ARG=0.1` keeps one of ten when there are too many.

The answer to a request that failed has a `traceId`, and so do the [audit log](AUDIT.md) and the
[request log](AUDIT.md#every-request). Each leads to the others.

## Logs

Each line says which trace it belongs to and who asked:

```text
2030-01-01 10:00:00,135 INFO  [or.ja.mo.id…] [0af7…319c] [USER:9b2e…] The user 4f1c… changed their name
```

`LOG_JSON=true` writes one JSON object for each line instead. When there is a collector it gets the same lines, with the
trace and the user as fields of their own. No password, token or code is in the log, but ids and addresses are:
[Protect the logs](SECURITY.md#3-protect-the-logs).

## See it

This starts Janus with a collector, Prometheus, Tempo, Loki, Alertmanager and Grafana, already connected:

```bash
docker compose -f compose.yaml -f compose.observability.yaml up --build
```

At <http://localhost:3001> there are three dashboards:

| Dashboard          | What it answers                                                                     |
|--------------------|-------------------------------------------------------------------------------------|
| Janus: Service     | Does it work, how fast is it, which endpoint is slow, and what does the log say?    |
| Janus: Who gets in | Who logs in, who is refused and why, and does it look like an attack?               |
| Janus: Background  | What waits in the queues, did the jobs run, and do the systems around Janus answer? |

They take any Prometheus and any Loki, so you can import the files of
[`deploy/grafana/dashboards`](../deploy/grafana/dashboards) into your own Grafana.

## Hear about it

[`deploy/prometheus/alerts.yml`](../deploy/prometheus/alerts.yml) has the alerts. They look for the scrape job `janus`.
Each one links to its chapter in the [Runbooks](RUNBOOKS.md), which says what to look at and what to do.

Who gets them is up to Alertmanager. In the example each alert is an e-mail in Mailpit, at <http://localhost:8025>.

What they do is tested, too:

```bash
docker run --rm --entrypoint promtool -v "$PWD/deploy/prometheus:/rules:ro" -w /rules \
  prom/prometheus:v3.17.0 test rules alerts.test.yml
```
