#!/usr/bin/env bash
# Attacks a Janus on this machine with OWASP ZAP, every endpoint with the rights of an operator and the pages as a
# visitor:
#
#   docker compose -f ops/docker/compose.yaml -f ops/docker/compose.unlimited.yaml up --build --wait
#   ops/cicd/zap.sh
#
# Fails when ZAP finds something of medium risk or more, or when Janus answered with an error of its own (500), which
# means that nobody thought of what ZAP sent. The whole answer stays in api/target/zap. Never use it on the real one: it
# creates, changes and deletes whatever it can.
set -euo pipefail
cd "$(dirname "$0")/../.."
export JANUS=http://localhost:8080
report=api/target/zap
rm -rf "$report"
mkdir -p "$report"

# The token of a login only lives for some minutes, and a key for as long as it takes
JANUS_KEY=$(python3 - <<'PYTHON'
import json
import os
import urllib.request
import uuid

JANUS = os.environ["JANUS"]


def ask(path, body=None, token=None):
    headers = {"Content-Type": "application/json", "Idempotency-Key": str(uuid.uuid4())}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = json.dumps(body).encode() if body else None
    with urllib.request.urlopen(urllib.request.Request(JANUS + path, data, headers), timeout=30) as answer:
        return json.load(answer)["data"]


token = ask("/v1/auth/login", {"email": "admin@janus.local", "password": "MasterPassword123!"})["token"]
permissions = ask("/v1/access/me", token=token)["permissions"]
print(ask("/v1/api-key", {"name": "OWASP ZAP", "permissions": permissions}, token)["key"])
PYTHON
)
export JANUS_KEY

errors() {
    # A 503 says that Janus is busy, and a 500 that it did not know what to do
    curl --silent --fail http://localhost:9000/q/metrics |
        awk '/^http_server_requests_seconds_count/ && /status="500"/ { print $1 }' | sort
}
errors >"$report/before.txt"

compose=(docker compose --progress quiet --file ops/cicd/compose.yaml)
# ZAP says 1 when it found something, and 2 when that may be something. The answer comes out as an archive
# shellcheck disable=SC2016 # The shell in the container is the one that knows what $? is
"${compose[@]}" run --rm --quiet-pull --no-TTY --env JANUS --env JANUS_KEY --entrypoint sh zap -c '
    mkdir /tmp/report
    /zap/zap.sh -cmd -silent -port 8095 -autorun /janus/ops/cicd/zap/plan.yaml >/tmp/report/zap.log 2>&1
    echo $? >/tmp/report/result
    tar --create --directory /tmp/report .' | tar --extract --directory "$report"

errors >"$report/after.txt"
python3 - "$report" <<'PYTHON'
import html
import json
import pathlib
import re
import sys

report = pathlib.Path(sys.argv[1])
if not (report / "zap.json").exists():
    sys.exit((report / "zap.log").read_text(encoding="utf-8")[-4000:])
serious = 0
for site in json.loads((report / "zap.json").read_text(encoding="utf-8"))["site"]:
    # What ops/cicd/zap/plan.yaml knows better has no confidence at all
    alerts = [one for one in site["alerts"] if one["confidence"] != "0"]
    for alert in sorted(alerts, key=lambda one: -int(one["riskcode"])):
        serious += int(alert["riskcode"]) >= 2
        print(f"{alert['riskdesc']:24} {alert['name']} ({alert['count']} times)")
        for instance in alert["instances"][:3]:
            print(f"{'':24} {instance['method']} {instance['uri'][:120]} {instance.get('param', '')}")
before, after = ((report / name).read_text().split("\n") for name in ("before.txt", "after.txt"))
crashes = sorted(set(after) - set(before))
for crash in crashes:
    print(html.unescape(f"Answered with 500: {crash}"))
log = (report / "zap.log").read_text(encoding="utf-8")
print("\n".join(re.findall(r"^Job (?:openapi|activeScan) (?:added|finished).*", log, re.M)))
print(f"{serious} findings of medium risk or more, {len(crashes)} endpoints with an error of their own")
sys.exit(bool(serious or crashes))
PYTHON
