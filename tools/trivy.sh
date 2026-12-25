#!/usr/bin/env bash
# Looks for vulnerabilities, secrets and careless settings with Trivy:
#
#   tools/trivy.sh files              Dockerfiles, Compose files, packages of Node.js, secrets
#   tools/trivy.sh libraries          the libraries of Java, after ./mvnw package -DskipTests
#   tools/trivy.sh image janus:local  what the image brings along, the libraries of Java with it
#
# Fails when something serious has a fix. The whole answer stays in target/trivy, also as SARIF for GitHub.
set -euo pipefail
what=${1:?files, libraries or image?}
cd "$(dirname "$0")/.."
mkdir -p target/trivy

trivy() {
    docker compose --progress quiet --file tools/compose.yaml run --rm --quiet-pull --no-TTY trivy "$@"
}

case $what in
    files)
        # Maven Central does not answer when Trivy asks for all parents of pom.xml. The other two have the real libraries
        scan=(filesystem --scanners "vuln,secret,misconfig"
            --skip-files pom.xml --skip-dirs target --skip-dirs "**/node_modules" .)
        ;;
    libraries)
        scan=(rootfs --scanners vuln target/quarkus-app)
        ;;
    image)
        scan=(image --scanners "vuln,secret,misconfig" "${2:?Which image?}")
        ;;
    *)
        echo "files, libraries or image?" >&2
        exit 2
        ;;
esac

report=target/trivy/$what
trivy "${scan[@]:0:1}" --format json "${scan[@]:1}" >"$report.json"
trivy convert --format sarif --severity HIGH,CRITICAL "$report.json" >"$report.sarif"
trivy convert --format table --severity HIGH,CRITICAL "$report.json"

# What has no fix yet is in the report, and nobody can do anything about it here
python3 - "$report.json" <<'PYTHON'
import json
import sys

SERIOUS = {"HIGH", "CRITICAL"}
found = []
for result in json.load(open(sys.argv[1], encoding="utf-8")).get("Results", []):
    for kind in ("Vulnerabilities", "Misconfigurations", "Secrets"):
        for one in result.get(kind) or []:
            if one["Severity"] in SERIOUS and (kind != "Vulnerabilities" or one.get("FixedVersion")):
                name = one.get("VulnerabilityID") or one.get("ID") or one.get("RuleID")
                fix = f", fixed in {one['PkgName']} {one['FixedVersion']}" if kind == "Vulnerabilities" else ""
                found.append(f"{one['Severity']} {name} in {result['Target']}{fix}")
print("\n".join(found) or "Nothing serious that can be fixed")
sys.exit(bool(found))
PYTHON
