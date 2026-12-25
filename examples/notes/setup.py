#!/usr/bin/env python3
"""Tells Janus about this application. Run it once, and again whenever you like: it only adds what is missing.

    ./setup.py                      registers the application, and writes its secret into the file .env
    ./setup.py ana@example.com      also lets these users write notes

JANUS is its address, and JANUS_EMAIL and JANUS_PASSWORD are an operator. They are the ones of compose.yaml otherwise.
"""

import json
import os
import pathlib
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid

JANUS = os.environ.get("JANUS", "http://localhost:8080")
NOTES = os.environ.get("NOTES", "http://localhost:8085")
OPERATOR = {
    "email": os.environ.get("JANUS_EMAIL", "admin@janus.local"),
    "password": os.environ.get("JANUS_PASSWORD", "MasterPassword123!"),
}
SECRETS = pathlib.Path(__file__).with_name(".env")


def call(method, path, body=None, token=None):
    request = urllib.request.Request(JANUS + path, method=method, data=None if body is None else json.dumps(body).encode())
    request.add_header("Content-Type", "application/json")
    request.add_header("Idempotency-Key", str(uuid.uuid4()))
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(request, timeout=30) as answer:
            document = json.load(answer)
            # A list is not in "data"
            return document.get("data", document)
    except urllib.error.HTTPError as problem:
        sys.exit(f"{method} {path} answered {problem.code}: {problem.read().decode()}")


class Operator:
    def __init__(self):
        login = call("POST", "/v1/auth/login", OPERATOR)
        if login["status"] != "AUTHENTICATED":
            sys.exit(f"The operator cannot log in with only a password: {login['status']}")
        self.token = login["token"]

    def find(self, path, **names):
        """The one that has exactly these values, if there is one."""
        question = urllib.parse.urlencode(names)
        found = call("GET", f"{path}?{question}", token=self.token)["content"]
        return next((one for one in found if all(one[name] == value for name, value in names.items())), None)

    def have(self, path, name, body):
        """What is there already stays as it is."""
        there = self.find(path, **{name: body[name]})
        print(f"{path}  {body[name]}  {'was there' if there else 'is new'}")
        return there or call("POST", path, body, self.token)

    def give(self, path, body):
        if not self.find(path, **body):
            call("POST", path, body, self.token)


def register(operator, name, body):
    """The secret of the application. Janus shows it once, so somebody who lost the file gets another one."""
    there = operator.find("/v1/oauth-client", clientId=body["clientId"])
    known = dict(line.split("=", 1) for line in SECRETS.read_text().splitlines()) if SECRETS.exists() else {}
    if there and name in known:
        print(f"/v1/oauth-client  {body['clientId']}  was there")
        return known[name]
    if there:
        print(f"/v1/oauth-client  {body['clientId']}  was there, and gets another secret")
        return call("POST", f"/v1/oauth-client/{there['id']}/secret", {}, operator.token)["clientSecret"]
    print(f"/v1/oauth-client  {body['clientId']}  is new")
    return call("POST", "/v1/oauth-client", body, operator.token)["clientSecret"]


def main(emails):
    operator = Operator()

    permissions = [
        operator.have("/v1/permission", "slug", {
            "name": "Write notes", "slug": "notes:write", "module": "notes", "resource": "notes", "action": "write",
        }),
        operator.have("/v1/permission", "slug", {
            "name": "Read all notes", "slug": "notes:export", "module": "notes", "resource": "notes",
            "action": "export",
        }),
    ]
    role = operator.have("/v1/role", "slug", {"name": "Note writer", "slug": "note-writer"})
    operator.give("/v1/role-permission", {"roleId": role["id"], "permissionId": permissions[0]["id"]})

    secrets = {
        # The pages, where people log in
        "NOTES_SECRET": register(operator, "NOTES_SECRET", {
            "clientId": "notes",
            "name": "Notes",
            "type": "CONFIDENTIAL",
            "grantTypes": ["AUTHORIZATION_CODE", "REFRESH_TOKEN"],
            "scopes": ["openid", "profile", "notes:write"],
            "audiences": ["notes"],
            "redirectUris": [f"{NOTES}/"],
            "postLogoutRedirectUris": [f"{NOTES}/bye"],
            "backchannelLogoutUri": f"{NOTES}/logged-out",
        }),
        # Another system, which takes all notes away each night
        "BACKUP_SECRET": register(operator, "BACKUP_SECRET", {
            "clientId": "notes-backup",
            "name": "Backup of the notes",
            "type": "CONFIDENTIAL",
            "grantTypes": ["CLIENT_CREDENTIALS"],
            "scopes": ["notes:export"],
            "audiences": ["notes"],
        }),
    }
    SECRETS.touch(mode=0o600)
    SECRETS.write_text("".join(f"{name}={value}\n" for name, value in secrets.items()))
    print(f"The secrets are in {SECRETS}")

    for email in emails:
        user = operator.find("/v1/user", email=email)
        if not user:
            sys.exit(f"Nobody has the address {email}. Register at {JANUS}/register first")
        operator.give("/v1/user-role", {"userId": user["id"], "roleId": role["id"]})
        print(f"{email} may write notes")


if __name__ == "__main__":
    main(sys.argv[1:])
