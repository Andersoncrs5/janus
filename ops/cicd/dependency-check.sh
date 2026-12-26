#!/usr/bin/env bash
# Compares the libraries of Janus with the database of vulnerabilities of the NVD, with OWASP Dependency-Check:
#
#   ./mvnw package -DskipTests
#   ops/cicd/dependency-check.sh
#
# Fails when one of them has a vulnerability of 7 or more out of 10. What it takes for something else is in
# config/dependency-check.xml. The whole answer stays in api/target/dependency-check, as a page and as SARIF for GitHub.
set -euo pipefail
cd "$(dirname "$0")/../.."
libraries=api/target/quarkus-app/lib
report=api/target/dependency-check

if [[ ! -d $libraries ]]; then
    echo "There is nothing in $libraries. Run ./mvnw package -DskipTests in api first" >&2
    exit 2
fi
rm -rf "$report"
mkdir -p "$report"

compose=(docker compose --progress quiet --file ops/cicd/compose.yaml)
# The database is in the image, which its authors build again every day. The one of last week is of no use
"${compose[@]}" pull --quiet dependency-check
# The report comes out as an archive, because the tool sees the project only to read it
# shellcheck disable=SC2016 # The shell in the container is the one that knows $1
"${compose[@]}" run --rm --no-TTY --entrypoint sh dependency-check -euc '
    /usr/share/dependency-check/bin/dependency-check.sh --project Janus --scan "$1" --out /tmp/report \
        --suppression api/config/dependency-check.xml --format JSON --format HTML --format SARIF --noupdate \
        --disableCentral --disableOssIndex --disableAssembly \
        --disableNodeAudit --disableYarnAudit --disablePnpmAudit >/tmp/log 2>&1 || { cat /tmp/log >&2; exit 1; }
    tar --create --directory /tmp/report .' sh "$libraries" | tar --extract --directory "$report"

python3 - "$report" <<'PYTHON'
import json
import pathlib
import sys

SERIOUS = 7
report = pathlib.Path(sys.argv[1])
found = []
for library in json.loads((report / "dependency-check-report.json").read_text(encoding="utf-8"))["dependencies"]:
    for one in library.get("vulnerabilities", []):
        scores = [one.get(kind, {}) for kind in ("cvssv4", "cvssv3", "cvssv2")]
        score = next((s.get("baseScore", s.get("score")) for s in scores if s), 0)
        found.append((score, one["name"], library["fileName"]))
for score, name, library in sorted(found, reverse=True):
    print(f"{score:4} {name} in {library}")

# GitHub shows a finding next to a file of the project, and the libraries are not one
sarif = report / "dependency-check-report.sarif"
answer = json.loads(sarif.read_text(encoding="utf-8"))
for run in answer["runs"]:
    for result in run["results"]:
        for location in result["locations"]:
            file = location["physicalLocation"]["artifactLocation"]
            result["message"]["text"] = f"{file['uri'].rsplit('/', 1)[-1]}: {result['message']['text']}"
            file["uri"] = "api/pom.xml"
sarif.write_text(json.dumps(answer), encoding="utf-8")

serious = [one for one in found if one[0] >= SERIOUS]
print(f"{len(serious)} of {len(found)} are serious" if found else "Nothing found")
sys.exit(bool(serious))
PYTHON
