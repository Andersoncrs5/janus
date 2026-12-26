#!/usr/bin/env bash
# Looks at everything that is not Java: workflows, Dockerfiles, scripts, guides, alerts, the collector, secrets, Compose
# files and the manifests for Kubernetes.
#
#   ops/cicd/lint.sh             all of them
#   ops/cicd/lint.sh markdown    only this one
set -uo pipefail
cd "$(dirname "$0")/../.." || exit 1

tool() {
    docker compose --progress quiet --file ops/cicd/compose.yaml run --rm --quiet-pull "$@"
}

workflows() { tool actionlint -color; }
dockerfiles() { tool hadolint hadolint ops/docker/*/Dockerfile api/src/main/docker/Dockerfile.*; }
scripts() { tool shellcheck ops/cicd/*.sh api/examples/*/*.sh; }
markdown() { tool markdownlint --config ops/cicd/.markdownlint-cli2.yaml; }
secrets() { ops/cicd/gitleaks.sh; }
alerts() {
    tool promtool check config --syntax-only ops/observability/prometheus/prometheus.yml &&
        tool promtool check rules ops/observability/prometheus/alerts.yml &&
        tool promtool test rules ops/observability/prometheus/alerts.test.yml &&
        tool amtool check-config ops/observability/alertmanager/alertmanager.yml
}
collector() { tool collector validate --config=ops/observability/collector/collector.yaml; }
compose() {
    docker compose --file ops/docker/compose.yaml --file ops/docker/compose.observability.yaml config --quiet &&
        docker compose --file ops/docker/compose.yaml --file ops/docker/compose.e2e.yaml config --quiet
}
kubernetes() {
    local folder
    for folder in ops/k8s/example ops/cicd/kubernetes; do
        tool --no-TTY kubectl kustomize "$folder" | tool --no-TTY kubeconform || return
    done
    tool kubeconform ops/k8s/monitoring/service-monitor.yaml
}

all=(workflows dockerfiles scripts markdown secrets alerts collector compose kubernetes)
problems=()
for check in "${@:-${all[@]}}"; do
    if [[ " ${all[*]} " != *" $check "* ]]; then
        echo "There is no check $check. These are: ${all[*]}" >&2
        exit 2
    fi
    echo "── $check"
    "$check" || problems+=("$check")
done

if ((${#problems[@]})); then
    echo "Not good yet: ${problems[*]}" >&2
    exit 1
fi
echo "All good"
