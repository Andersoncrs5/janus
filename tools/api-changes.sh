#!/usr/bin/env bash
# Says, as Markdown, what changes for those who use the API since another branch: tools/api-changes.sh master
set -euo pipefail
base=${1:?Since which branch?}
cd "$(dirname "$0")/.."
[[ -f target/openapi/openapi.yaml ]] || tools/openapi.sh target/openapi >&2

git fetch --quiet --depth 1 origin "$base"
rm -rf target/api-base
git worktree prune
git worktree add --quiet --force --detach target/api-base FETCH_HEAD
trap 'git worktree remove --force target/api-base' EXIT

echo "## What changes for those who use the API"
echo
# The tool of this branch, because the other one may not have it yet
if ! (cd target/api-base && sh ./mvnw --quiet package -DskipTests \
        -Dquarkus.smallrye-openapi.store-schema-directory="$PWD/target/openapi" >&2) ||
        [[ ! -f target/api-base/target/openapi/openapi.yaml ]]; then
    echo "The description of the API in \`$base\` cannot be written."
    exit 0
fi

oasdiff() {
    docker compose --progress quiet --file tools/compose.yaml run --rm --quiet-pull oasdiff "$@" \
        target/api-base/target/openapi/openapi.yaml target/openapi/openapi.yaml
}
changes=$(oasdiff changelog --format markdown)
echo "${changes:-Nothing.}"
