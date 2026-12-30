"""Prints the failed tests of JUnit reports as a Markdown list. The names only: a message could hold anything."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

for path in sorted(Path(".").glob("**/build/**/TEST-*.xml")):
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError:
        continue
    for case in root.iter("testcase"):
        problem = case.find("failure")
        if problem is None:
            problem = case.find("error")
        if problem is not None:
            kind = (problem.text or problem.get("message") or "").strip().splitlines()
            kind = kind[0].split(":")[0] if kind else ""
            print(f"- `{case.get('classname')}.{case.get('name')}`: {kind[:120]}")
sys.exit(0)
