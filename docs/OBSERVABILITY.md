# Observability

How to know whether Janus is well, and what happens inside of it.

## Metrics

Prometheus reads them at `/q/metrics`. Besides the usual ones of the JVM, of HTTP and of the database, there are:

| Metric                   | Labels             | What it counts                                                                                                                                                                            |
|--------------------------|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `janus_events_total`     | `type`             | What changed, by the types of [Events for Other Systems](EVENTS.md) without `org.janus.`, such as `session.started` for the logins                                                        |
| `janus_refusals_total`   | `type`, `reason`   | What was refused: `login.refused`, `request.refused` and `api-key.refused`, and the code of the answer                                                                                    |
| `janus_deliveries_total` | `queue`, `outcome` | What became of the `emails`, the `events` for Kafka and the `logout-notices` for applications: `delivered`, `refused` by the other side, `postponed` until another attempt, or `given-up` |
