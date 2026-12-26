# Janus in Kubernetes

Manifests for [Kustomize](https://kustomize.io), which is part of `kubectl`. PostgreSQL, Redis, Kafka and the mail
server are not in here: take the ones that your provider looks after, or an operator that knows how to make a backup.

| Folder                     | What is in it                                                                                    |
|----------------------------|--------------------------------------------------------------------------------------------------|
| [`base`](base)             | What is the same everywhere: Janus, who may talk to it, and how many of it there are             |
| [`example`](example)       | One installation: its address, its version and its settings. **Copy this one**                   |
| [`monitoring`](monitoring) | For who has the [operator of Prometheus](https://prometheus-operator.dev): where the metrics are |

## Start it

1. Copy `example`, and change the address in `settings.env` and `ingress.yaml`, the database, and the network of your
   pods in `TRUSTED_PROXIES`. [Configuration](../../api/docs/CONFIGURATION.md) has all other settings.
2. Create the namespace, and what is secret. Fill in a copy of [`secrets.env.example`](example/secrets.env.example):

   ```bash
   kubectl apply --filename namespace.yaml
   kubectl create secret generic janus --namespace janus --from-env-file secrets.env
   kubectl create configmap database-ca --namespace janus --from-file database.crt
   ```

   Keep the `JANUS_ENCRYPTION_KEY` somewhere else, too. Without it, nobody reads the secrets of the database again. A
   secret manager, for example with the [External Secrets Operator](https://external-secrets.io), can create the Secret
   `janus` for you.
3. Start it, and wait until it works:

   ```bash
   kubectl apply --kustomize .
   kubectl rollout status deployment/janus --namespace janus
   ```

The first start creates the tables. When many start at the same time, one of them does it, and the others wait.

## What it takes care of

- **A new version loses no request.** A new Pod has to be ready before an old one goes. The old one says that it goes
  away, waits for five seconds, and ends what it began ([why](../../api/docs/RESILIENCE.md#when-janus-stops)).
- **Few rights.** Janus is nobody in particular (10001), writes only to `/tmp`, has no capabilities, and gets no token
  for Kubernetes. The namespace refuses everything else (`restricted`).
- **The port of the operators stays inside.** Health and metrics have a Service of their own, and only the namespace
  `monitoring` gets there. That needs a network that knows NetworkPolicies, such as Calico or Cilium.
- **There are always two**, on two machines when there are, and one of them stays when the machines get updates. When
  they have much to do, there are up to six. That needs the
  [Metrics Server](https://kubernetes-sigs.github.io/metrics-server/).

## Think about

- **Connections of the database.** Each instance takes up to 30, and there is one more of them during an update. A
  PostgreSQL that does not know better allows 100. So give it more, lower `maxReplicas`, or lower
  `QUARKUS_DATASOURCE_JDBC_MAX_SIZE`.
- **Redis.** Without it each instance counts the requests by itself, so that everybody may do twice as much with two of
  them ([limits](../../api/docs/RESILIENCE.md#limits-of-requests)).
- **What is secret does not start Janus again** when it changes. `kubectl rollout restart deployment/janus` does. A
  setting in `settings.env` does it by itself.
- **The dashboards and alerts** of [`observability`](../observability) work here, too. This makes the alerts into what
  the operator of Prometheus reads, with [yq](https://mikefarah.gitbook.io/yq):

  ```bash
  yq '{"apiVersion": "monitoring.coreos.com/v1", "kind": "PrometheusRule", "metadata": {"name": "janus"}, "spec": .}' \
    ../observability/prometheus/alerts.yml | kubectl apply --namespace janus --filename -
  ```

## Try a change

[`ops/cicd/kubernetes.sh`](../cicd/kubernetes.sh) starts a small Kubernetes with [kind](https://kind.sigs.k8s.io),
logs in, looks whether the metrics are closed, and changes the version while somebody asks for something all the time.
GitHub does it every Saturday.

```bash
docker build --file ops/docker/api/Dockerfile --tag janus:local api
ops/cicd/kubernetes.sh
```
