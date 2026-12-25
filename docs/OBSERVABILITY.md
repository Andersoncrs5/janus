# Observability

How to know whether Janus is well, and what happens inside of it.

What is only for operators has a port of its own, 9000. Nobody else should reach it: keep it out of the load balancer.

## Health

| Address           | What it says                                    | What it is for                   |
|-------------------|-------------------------------------------------|----------------------------------|
| `/q/health/live`  | Whether the process works                       | Start it again when it does not  |
| `/q/health/ready` | Whether it can answer, which needs the database | Send no requests while it cannot |

Mail servers, Kafka and applications that are out do not count: what is for them waits in the database.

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
| `janus_outbound_requests_seconds`             | `system`, `outcome` | How long requests to other systems take, such as `application` for the logouts, and their status, or `failed` when there was no answer                                                                                                                                                                |
| `janus_request_records_lost_total`            |                     | How many [requests](AUDIT.md#every-request) are only in the log of the application, because the database was out for long                                                                                                                                                                             |
| `janus_audit_problems`                        |                     | How many places of the audit log somebody changed, by the last check, which one of the instances makes every night                                                                                                                                                                                    |
| `janus_job_runs_seconds`                      | `name`, `outcome`    | How often each [job](JOBS.md) ran, how long it took, and whether it `succeeded` or `failed`                                                                                                                                                                                                           |
