#!/usr/bin/env bash
# Uses Janus as on a busy day, with k6, and fails when an answer is wrong or takes too long:
#
#   docker compose -f ops/docker/compose.yaml -f ops/docker/compose.unlimited.yaml up --build --wait
#   ops/cicd/load.sh             a minute
#   TIME=10m ops/cicd/load.sh    longer
#
# JANUS, OPERATOR and OPERATOR_PASSWORD take it to another one. Never to the real one: it creates users.
set -euo pipefail
cd "$(dirname "$0")/../.."

settings=()
for name in JANUS TIME OPERATOR OPERATOR_PASSWORD; do
    [[ -v $name ]] && settings+=(--env "$name")
done
docker compose --progress quiet --file ops/cicd/compose.yaml run --rm --quiet-pull --no-TTY "${settings[@]}" k6 \
    run --quiet --no-color ops/cicd/load/janus.js
