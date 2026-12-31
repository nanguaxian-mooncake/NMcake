"""Report APK component sizes and fail when the build regresses past the baseline."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import sys
import zipfile


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_BASELINE = ROOT / "scripts" / "apk-size-baseline.json"
DEFAULT_APK = ROOT / "app" / "build" / "outputs" / "apk" / "release" / "app-release.apk"
COMPONENTS = ("resources.arsc", "dex", "res", "assets", "lib", "META-INF")


def classify(name: str) -> str:
    if name == "resources.arsc":
        return "resources.arsc"
    if name.startswith("classes") and name.endswith(".dex"):
        return "dex"
    for prefix in ("res/", "assets/", "lib/", "META-INF/"):
        if name.startswith(prefix):
            return prefix.rstrip("/")
    return "other"


def measure(apk: Path) -> dict:
    if not apk.is_file():
        raise FileNotFoundError(f"APK not found: {apk}")
    sizes = {key: 0 for key in (*COMPONENTS, "other")}
    entries = 0
    with zipfile.ZipFile(apk) as archive:
        for info in archive.infolist():
            if info.is_dir():
                continue
            entries += 1
            sizes[classify(info.filename)] += info.compress_size
    return {
        "apk": apk.name,
        "apk_bytes": apk.stat().st_size,
        "entries": entries,
        "components": sizes,
    }


def regressions(report: dict, baseline: dict) -> list[str]:
    errors: list[str] = []
    tolerance_bytes = int(baseline.get("tolerance_bytes", 262_144))
    tolerance_percent = float(baseline.get("tolerance_percent", 2.0))
    limit = int(baseline["apk_bytes"] * (1 + tolerance_percent / 100)) + tolerance_bytes
    if report["apk_bytes"] > limit:
        errors.append(
            f"APK size {report['apk_bytes']} exceeds baseline {baseline['apk_bytes']} + tolerance (limit {limit})"
        )
    baseline_components = baseline.get("components", {})
    for key, value in report["components"].items():
        previous = baseline_components.get(key)
        if previous is None:
            continue
        component_limit = int(previous * (1 + tolerance_percent / 100)) + tolerance_bytes
        if value > component_limit:
            errors.append(
                f"{key} size {value} exceeds baseline {previous} + tolerance (limit {component_limit})"
            )
    return errors


def markdown(report: dict, baseline: dict | None, errors: list[str]) -> str:
    lines = [
        "### APK size report",
        "",
        "| Item | Bytes | Baseline | Delta |",
        "| --- | ---: | ---: | ---: |",
    ]
    rows = [("APK", report["apk_bytes"], baseline.get("apk_bytes") if baseline else None)]
    components = baseline.get("components", {}) if baseline else {}
    for key in COMPONENTS:
        rows.append((key, report["components"].get(key, 0), components.get(key)))
    for label, value, previous in rows:
        delta = "n/a" if previous is None else f"{value - previous:+d}"
        lines.append(f"| {label} | {value} | {previous if previous is not None else 'n/a'} | {delta} |")
    lines.append("")
    lines.append(f"Entries: {report['entries']}")
    if errors:
        lines.extend(["", "**Size regression:**", *[f"- {error}" for error in errors]])
    elif baseline is not None:
        lines.extend(["", "Size check passed."])
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, default=DEFAULT_APK, help="APK file to inspect")
    parser.add_argument("--baseline", type=Path, default=DEFAULT_BASELINE, help="Baseline JSON file")
    parser.add_argument("--update-baseline", action="store_true", help="Write the measured sizes to the baseline")
    parser.add_argument("--no-fail", action="store_true", help="Report regressions without a non-zero exit code")
    args = parser.parse_args()

    report = measure(args.apk)
    if args.update_baseline:
        baseline = {
            "apk_bytes": report["apk_bytes"],
            "tolerance_bytes": 262_144,
            "tolerance_percent": 2.0,
            "components": report["components"],
        }
        args.baseline.write_text(json.dumps(baseline, indent=2, sort_keys=True) + "\n", encoding="utf-8")
        print(f"Updated baseline: {args.baseline}")
        baseline = None
        errors: list[str] = []
    else:
        baseline = json.loads(args.baseline.read_text(encoding="utf-8")) if args.baseline.is_file() else None
        errors = regressions(report, baseline) if baseline else []

    output = markdown(report, baseline, errors)
    print(output)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as handle:
            handle.write(output + "\n")
    return 1 if errors and not args.no_fail else 0


if __name__ == "__main__":
    raise SystemExit(main())
