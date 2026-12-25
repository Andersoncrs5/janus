#!/usr/bin/env bash
# Writes the description of the API, as /q/openapi answers, without starting Janus: tools/openapi.sh target/openapi
set -euo pipefail
target=$(realpath --canonicalize-missing "${1:?Where to?}")
cd "$(dirname "$0")/.."
./mvnw --quiet package -DskipTests -Dquarkus.smallrye-openapi.store-schema-directory="$target"
ls "$target/openapi.yaml"
