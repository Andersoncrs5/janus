# Ops

What it takes to build, check, run and watch Janus.

| Folder                           | What is in it                                                                                                      |
|----------------------------------|--------------------------------------------------------------------------------------------------------------------|
| [`cicd`](cicd)                   | The checks of the [workflows](../.github/workflows), which all run on your machine too                             |
| [`docker`](docker)               | The [image](docker/api/Dockerfile), and Compose files with everything that Janus uses                              |
| [`k8s`](k8s/README.md)           | Manifests for Kubernetes                                                                                           |
| [`observability`](observability) | Settings of Prometheus, Alertmanager, Grafana, Loki, Tempo and the OpenTelemetry Collector, with dashboards        |
| [`scripts`](scripts)             | Tools for operators. `check-audit-log.py` proves without Janus that nobody changed the [log](../api/docs/AUDIT.md) |
| [`docs`](docs)                   | The guides for who runs it                                                                                         |

## Run it

On your machine, in `ops/docker`:

| What you want                                                             | Command                                                                          |
|---------------------------------------------------------------------------|----------------------------------------------------------------------------------|
| Janus, PostgreSQL, Kafka, Redis and a mail server that keeps every e-mail | `docker compose up --build --wait`                                               |
| The same with dashboards, traces, logs and alerts                         | `docker compose -f compose.yaml -f compose.observability.yaml up --build --wait` |
| Only a database, for the development mode                                 | `docker compose up --detach postgres`                                            |
| Stop it, and forget everything                                            | `docker compose down --volumes`                                                  |

For other people, take the [manifests](k8s/README.md), or the image `ghcr.io/andersoncrs5/janus` with what you know.
[Security](../api/docs/SECURITY.md#before-other-people-use-it) says what comes first.

## Guides

- [Observability](docs/OBSERVABILITY.md): how to know whether Janus is well
- [Runbooks](docs/RUNBOOKS.md): what to do when an alert is on
- [Releases](docs/RELEASES.md): how a version gets out, and how to check that it is the real one
- [Configuration](../api/docs/CONFIGURATION.md) and [Resilience](../api/docs/RESILIENCE.md)

## Checks

They need Docker, and run at the top of the repository:

```bash
ops/cicd/lint.sh                      # everything that is not Java. With a name, such as markdown, only that
ops/cicd/trivy.sh files               # careless settings, secrets and libraries with a known hole
ops/cicd/trivy.sh image janus:local   # the same for the image
ops/cicd/dependency-check.sh          # the libraries of Java, with OWASP Dependency-Check
ops/cicd/api-changes.sh master        # what changes for who uses the API
ops/cicd/load.sh                      # a busy day, with k6. Janus has to run
ops/cicd/zap.sh                       # attacks, with OWASP ZAP. Janus has to run, and forgets everything afterwards
ops/cicd/kubernetes.sh                # a new version in a small Kubernetes. It needs kind
```
