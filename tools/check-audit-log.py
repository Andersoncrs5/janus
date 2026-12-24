#!/usr/bin/env python3
"""Checks a file that GET /v1/audit-log/export gave. It needs neither Janus nor any key.

Each line has the hash of the line itself and the hash of the one before it, so who changes a record has to change
all the ones after it too. That is why the hash of the last one matters: compare it with what Janus says at
GET /v1/audit-log/integrity, or with what it wrote to its own log on the night of that day.
"""
import argparse
import base64
import hashlib
import json
import sys


def hash_of(text):
    digest = hashlib.sha256(text.encode()).digest()
    return base64.urlsafe_b64encode(digest).rstrip(b"=").decode()


def records_of(lines):
    for number, line in enumerate(lines, 1):
        try:
            yield line, json.loads(line)
        except ValueError:
            sys.exit(f"The line {number} is not a record in the format ndjson")


def problems_of(line, record, last, filtered):
    position = record["position"]
    # The hash comes from the line as it is, without the field of the hash
    if hash_of(line[:line.rindex(',"hash":')] + "}") != record["hash"]:
        yield f"The record {position} was changed"
    if last is None or (filtered and position > last["position"] + 1):
        return
    if position <= last["position"]:
        yield f"The record {position} is not in its place"
    elif position > last["position"] + 1:
        yield f"Records are missing between {last['position']} and {position}"
    elif record["previousHash"] != last["hash"]:
        yield f"The record {position} does not follow the one before it"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("file", help="the exported file, in the format ndjson")
    parser.add_argument("--filtered", action="store_true", help="the export had a filter, so records may be missing")
    options = parser.parse_args()

    count, last, is_right = 0, None, True
    with open(options.file, encoding="utf-8", newline="\n") as lines:
        for line, record in records_of(lines):
            for problem in problems_of(line, record, last, options.filtered):
                print(problem)
                is_right = False
            count, last = count + 1, record
    if last is None:
        sys.exit("The file has no records")
    if not is_right:
        sys.exit(1)
    print(f"The {count} records are right. The last one, {last['position']}, has the hash {last['hash']}")


if __name__ == "__main__":
    main()
