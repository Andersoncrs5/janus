#!/usr/bin/env bash
# Says, as Markdown, what changes for those who use the API since another branch: ops/cicd/api-changes.sh master
set -euo pipefail
base=${1:?Since which branch?}
cd "$(dirname "$0")/../.."
[[ -f api/target/openapi/openapi.yaml ]] || ops/cicd/openapi.sh api/target/openapi >&2

git fetch --quiet --depth 1 origin "$base"
rm -rf api/target/api-base
git worktree prune
git worktree add --quiet --force --detach api/target/api-base FETCH_HEAD
trap 'git worktree remove --force api/target/api-base' EXIT

echo "## What changes for those who use the API"
echo
# The tool of this branch, because the other one may not have it yet. Before there was a folder api, all was at the top
old=api/target/api-base
[[ -d $old/api ]] && old=$old/api
if ! (cd "$old" && sh ./mvnw --quiet package -DskipTests \
        -Dquarkus.smallrye-openapi.store-schema-directory="$PWD/target/openapi" >&2) ||
        [[ ! -f $old/target/openapi/openapi.yaml ]]; then
    echo "The description of the API in \`$base\` cannot be written."
    exit 0
fi

oasdiff() {
    docker compose --progress quiet --file ops/cicd/compose.yaml run --rm --quiet-pull oasdiff "$@" \
        "$old/target/openapi/openapi.yaml" api/target/openapi/openapi.yaml
}
changes=$(oasdiff changelog --format markdown)
echo "${changes:-Nothing.}"
