#!/usr/bin/env python3
"""Writes what the tests and the coverage say as Markdown, for the page of a run on GitHub.

    cd api && ./mvnw verify -Pcoverage && ../ops/cicd/test-summary.py
"""
import csv
import sys
import xml.etree.ElementTree as xml
from collections import defaultdict
from pathlib import Path

TARGET = Path(__file__).resolve().parents[2] / "api/target"
MODULES = "org.janus.modules."


def results():
    for file in sorted(TARGET.glob("surefire-reports/TEST-*.xml")):
        yield from xml.parse(file).getroot().iter("testcase")


def problem_of(test):
    for kind in ("failure", "error"):
        found = test.find(kind)
        if found is not None:
            return (found.get("message") or found.get("type") or kind).strip().splitlines()[0]
    return None


def cell(text):
    return text.replace("|", "\\|").replace("<", "&lt;").replace("`", "'")[:200]


def tests():
    everything = list(results())
    if not everything:
        return ["## Tests", "", "There are no results."]
    problems = [(test, problem) for test in everything if (problem := problem_of(test))]
    skipped = sum(test.find("skipped") is not None for test in everything)
    lines = [
        "## Tests",
        "",
        "| Good | With a problem | Skipped |",
        "|-----:|---------------:|--------:|",
        f"| {len(everything) - len(problems) - skipped} | {len(problems)} | {skipped} |",
    ]
    if problems:
        lines += ["", "| Test | Problem |", "|------|---------|"]
        lines += [f"| {cell(test.get('classname').split('.')[-1])}: {cell(test.get('name'))} | {cell(problem)} |"
                  for test, problem in problems[:50]]
    slowest = sorted(everything, key=lambda test: float(test.get("time", "0").replace(",", "")), reverse=True)[:5]
    lines += ["", "<details><summary>The slowest</summary>", "", "| Test | Seconds |", "|------|--------:|"]
    lines += [f"| {cell(test.get('classname').split('.')[-1])}: {cell(test.get('name'))} | {test.get('time')} |"
              for test in slowest]
    return lines + ["", "</details>"]


def part_of(package):
    return package.removeprefix(MODULES).split(".")[0] if package.startswith(MODULES) else "shared"


def coverage():
    report = TARGET / "site/jacoco/jacoco.csv"
    if not report.exists():
        return []
    counted = defaultdict(lambda: [0, 0, 0, 0])
    with report.open(encoding="utf-8") as file:
        for row in csv.DictReader(file):
            for part in (part_of(row["PACKAGE"]), ""):
                for place, column in enumerate(("LINE_COVERED", "LINE_MISSED", "BRANCH_COVERED", "BRANCH_MISSED")):
                    counted[part][place] += int(row[column])
    lines = ["", "## Coverage", "", "| Module | Lines | Branches |", "|--------|------:|---------:|"]
    for part, (line, no_line, branch, no_branch) in sorted(counted.items()):
        lines.append(f"| {part or '**All**'} | {share(line, no_line)} | {share(branch, no_branch)} |")
    return lines


def share(covered, missed):
    return f"{100 * covered / (covered + missed):.1f} %" if covered + missed else "–"


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sys.exit(__doc__)
    print("\n".join(tests() + coverage()))
