#!/usr/bin/env bash
# Looks at everything that is not Java: workflows, Dockerfiles, scripts, guides, alerts, the collector, secrets and Compose files.
#
#   tools/lint.sh             all of them
#   tools/lint.sh markdown    only this one
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1

tool() {
    docker compose --progress quiet --file tools/compose.yaml run --rm --quiet-pull "$@"
}

workflows() { tool actionlint -color; }
dockerfiles() { tool hadolint hadolint Dockerfile src/main/docker/Dockerfile.*; }
scripts() { tool shellcheck tools/*.sh; }
markdown() { tool markdownlint; }
secrets() { tool gitleaks git --no-banner --redact --verbose .; }
alerts() {
    tool promtool check config --syntax-only deploy/prometheus/prometheus.yml &&
        tool promtool check rules deploy/prometheus/alerts.yml &&
        tool promtool test rules deploy/prometheus/alerts.test.yml &&
        tool amtool check-config deploy/alertmanager/alertmanager.yml
}
collector() { tool collector validate --config=deploy/collector/collector.yaml; }
compose() {
    docker compose --file compose.yaml --file compose.observability.yaml config --quiet &&
        docker compose --file compose.yaml --file e2e/compose.yaml config --quiet
}

all=(workflows dockerfiles scripts markdown secrets alerts collector compose)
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
