#!/usr/bin/env bash
# Tries the manifests of ops/k8s in a small Kubernetes, which it starts in Docker and throws away afterwards:
#
#   docker build --file ops/docker/api/Dockerfile --tag janus:local api
#   ops/cicd/kubernetes.sh
#
# Janus has to start with the few rights that it gets, somebody has to log in, only who watches may see the metrics, and
# another version has to come without a request that gets no answer. It needs kind and kubectl. KIND_CONFIG is a file for
# kind, and KEEP=1 leaves everything there to look at.
set -euo pipefail
cd "$(dirname "$0")/../.."

cluster=janus-manifests
KUBECONFIG=$(mktemp)
export KUBECONFIG
password=$(openssl rand -hex 24)

in_janus() { kubectl --namespace janus "$@"; }

finish() {
    local result=$?
    if ((result)); then
        in_janus get pods || true
        in_janus events --types Warning || true
        in_janus logs --selector app.kubernetes.io/name=janus --tail 40 --prefix || true
    fi
    if [[ -z ${KEEP:-} ]]; then
        kind delete cluster --name "$cluster" --quiet
        rm -f "$KUBECONFIG"
    else
        echo "Still there: KUBECONFIG=$KUBECONFIG kubectl --namespace janus get all"
    fi
    exit "$result"
}
trap finish EXIT

echo "── a small Kubernetes"
kind create cluster --name "$cluster" --quiet --wait 120s ${KIND_CONFIG:+--config "$KIND_CONFIG"}
docker pull --quiet postgres:17-alpine
for image in janus:local postgres:17-alpine; do
    docker save "$image" | docker exec --interactive "$cluster-control-plane" ctr --namespace k8s.io images import - >/dev/null
done

echo "── Janus starts"
kubectl apply --filename ops/k8s/example/namespace.yaml
in_janus create secret generic postgres --from-literal POSTGRES_USER=janus --from-literal "POSTGRES_PASSWORD=$password"
in_janus create secret generic janus \
    --from-literal "JANUS_ENCRYPTION_KEY=$(openssl rand -base64 32)" \
    --from-literal "JANUS_BOOTSTRAP_MASTER_PASSWORD=$password" \
    --from-literal QUARKUS_DATASOURCE_USERNAME=janus \
    --from-literal "QUARKUS_DATASOURCE_PASSWORD=$password"
kubectl apply --kustomize ops/cicd/kubernetes
in_janus rollout status deployment/janus --timeout 180s
until [[ $(in_janus get deployment janus --output jsonpath='{.status.readyReplicas}') == 2 ]]; do sleep 1; done
in_janus wait pod/visitor --for condition=Ready --timeout 60s

echo "── somebody logs in"
answer=$(in_janus exec visitor -- wget -q -O - --header "Content-Type: application/json" \
    --post-data "{\"email\": \"admin@janus.local\", \"password\": \"$password\"}" http://janus/v1/auth/login)
[[ $answer == *'"token"'* ]]

echo "── only who watches sees the metrics"
metrics=(wget -q -T 5 -O - http://janus-management.janus:9000/q/metrics)
if in_janus exec visitor -- "${metrics[@]}" >/dev/null 2>&1; then
    echo "Anybody in the cluster can read the metrics" >&2
    exit 1
fi
kubectl create namespace monitoring
kubectl run prometheus --namespace monitoring --image postgres:17-alpine --image-pull-policy IfNotPresent \
    --restart Never --attach --rm --quiet --command -- "${metrics[@]}" | grep --count '^http_server' >/dev/null

echo "── another version comes"
in_janus rollout restart deployment/janus
in_janus rollout status deployment/janus --timeout 180s
sleep 8 # the last one of the old ones goes
answers=$(in_janus logs visitor --tail -1)
echo "$(grep --count '^answer' <<<"$answers") answers"
if grep '^no answer' <<<"$(sed -n '/^answer/,$p' <<<"$answers")"; then
    echo "Somebody got no answer" >&2
    exit 1
fi
echo "All good"
