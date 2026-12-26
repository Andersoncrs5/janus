#!/usr/bin/env bash
# Writes the description of the API, as /q/openapi answers, without starting Janus: ops/cicd/openapi.sh api/target/openapi
set -euo pipefail
target=$(realpath --canonicalize-missing "${1:?Where to?}")
cd "$(dirname "$0")/../../api"
./mvnw --quiet package -DskipTests -Dquarkus.smallrye-openapi.store-schema-directory="$target"
ls "$target/openapi.yaml"
