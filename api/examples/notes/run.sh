#!/usr/bin/env bash
# Builds the application, tells Janus about it and starts it at http://localhost:8085. Janus has to run already:
#
#   docker compose --file ../../../ops/docker/compose.yaml up --build --wait
set -euo pipefail
cd "$(dirname "$0")"

../../mvnw --batch-mode --no-transfer-progress --quiet package -DskipTests
./setup.py "$@"
set -a
# shellcheck source=/dev/null
. ./.env
set +a
exec java -jar target/quarkus-app/quarkus-run.jar
