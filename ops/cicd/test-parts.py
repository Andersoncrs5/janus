#!/usr/bin/env python3
"""Divides the test classes, so that several machines can run them at the same time.

    cd api && ./mvnw test -Dtest="$(../ops/cicd/test-parts.py 1/4)"

The first part has the tests that need nothing but Java. The others share the ones that start Janus, by how many
tests each class has. The classes that start it again with other settings stay together: each of them costs a start.
"""
import re
import sys
from pathlib import Path

A_TEST = re.compile(r"@(?:Test|ParameterizedTest|RepeatedTest|TestFactory)\b")
TESTS = Path(__file__).resolve().parents[2] / "api/src/test/java"


def classes():
    for file in sorted(TESTS.rglob("*Test.java")):
        source = file.read_text(encoding="utf-8")
        if A_TEST.search(source):
            yield file.stem, source


def divide(count):
    alone, together, others = [], [], []
    for name, source in classes():
        if not re.search(r"^@QuarkusTest", source, re.M):
            alone.append(name)
        elif "@TestProfile" in source:
            together.append(name)
        else:
            others.append((len(A_TEST.findall(source)), name))
    parts = [[0, []] for _ in range(count - 1)]
    parts[0] = [len(together) * STARTING, together]
    for weight, name in sorted(others, reverse=True):
        part = min(parts, key=lambda part: part[0])
        part[0] += weight
        part[1].append(name)
    return [alone] + [names for _, names in parts]


# How many tests run in the time that Janus needs to start
STARTING = 30

if __name__ == "__main__":
    match = re.fullmatch(r"(\d+)/(\d+)", sys.argv[1] if len(sys.argv) == 2 else "")
    if not match or not 1 <= int(match[1]) <= int(match[2]) or int(match[2]) < 2:
        sys.exit(__doc__)
    print(",".join(sorted(set(divide(int(match[2]))[int(match[1]) - 1]))))
