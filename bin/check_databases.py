#!/usr/bin/env python3
"""Fail if a Crossplane file could run the app without a provisioned database. Needs only the standard library."""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
INSTANCES = {"aws": r"apiVersion: rds\.aws\.upbound\.io/\S+\n\s+kind: Instance\b",
             "gcp": r"apiVersion: sql\.gcp\.upbound\.io/\S+\n\s+kind: DatabaseInstance\b"}


def problems(files):
    """files: {name: text} of everything under crossplane/."""
    found = []
    for cloud, pattern in INSTANCES.items():
        if not re.search(pattern, files.get(f"compositions/composition-{cloud}.yaml", "")):
            found.append(f"composition-{cloud}.yaml: provisions no database instance")
    for name, text in files.items():
        for profiles in re.findall(r"(?:springProfiles|spring_profiles_active): *[\"']?([\w, -]+)", text):
            if "h2" in re.split(r"[, ]+", profiles):
                found.append(f"{name}: uses the in-memory database (h2)")
        for fmt in re.findall(r"fmt: *[\"']?([^\"'\n]+)", text):
            if "%" not in fmt:
                found.append(f"{name}: format '{fmt}' has no placeholder, so Crossplane adds debris to the end")
    release = files.get("release.yaml", "")
    if "database.host" not in release and not re.search(r"database:\n(?:\s+.*\n)*?\s+host: *\S", release):
        found.append("release.yaml: no database host")
    return found


if __name__ == "__main__":
    folder = ROOT / "crossplane"
    found = problems({str(p.relative_to(folder)): p.read_text() for p in sorted(folder.rglob("*.yaml"))})
    print("\n".join(found) or "Crossplane: every cloud uses a provisioned database")
    sys.exit(bool(found))
