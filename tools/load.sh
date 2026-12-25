#!/usr/bin/env bash
# Uses Janus as on a busy day, with k6, and fails when an answer is wrong or takes too long:
#
#   docker compose -f compose.yaml -f tools/unlimited.compose.yaml up --build --wait
#   tools/load.sh             a minute
#   TIME=10m tools/load.sh    longer
#
# JANUS, OPERATOR and OPERATOR_PASSWORD take it to another one. Never to the real one: it creates users.
set -euo pipefail
cd "$(dirname "$0")/.."

settings=()
for name in JANUS TIME OPERATOR OPERATOR_PASSWORD; do
    [[ -v $name ]] && settings+=(--env "$name")
done
docker compose --progress quiet --file tools/compose.yaml run --rm --quiet-pull --no-TTY "${settings[@]}" k6 \
    run --quiet --no-color tools/load/janus.js
