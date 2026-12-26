#!/usr/bin/env bash
# Looks for passwords, keys and tokens in every commit there ever was, with Gitleaks:
#
#   ops/cicd/gitleaks.sh
#
# Says where they are and never what they are, and leaves the answer in api/target/gitleaks as SARIF for GitHub. What only
# looks like a secret is in .gitleaks.toml. A real one stays known even after a commit takes it away: change it first,
# and then think about the history.
set -euo pipefail
cd "$(dirname "$0")/../.."
report=api/target/gitleaks/gitleaks.sarif
mkdir -p "$(dirname "$report")"

found=0
docker compose --progress quiet --file ops/cicd/compose.yaml run --rm --quiet-pull --no-TTY gitleaks \
    git --config ops/cicd/gitleaks.toml --no-banner --redact --report-format sarif --report-path - . >"$report" || found=$?

python3 - "$report" <<'PYTHON'
import json
import sys

for run in json.load(open(sys.argv[1], encoding="utf-8"))["runs"]:
    for one in run["results"]:
        place = one["locations"][0]["physicalLocation"]
        print(f"{one['ruleId']} in {place['artifactLocation']['uri']}:{place['region']['startLine']}, "
              f"since the commit {one['partialFingerprints']['commitSha'][:9]}")
PYTHON
exit "$found"
