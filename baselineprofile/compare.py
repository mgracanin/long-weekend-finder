"""Compare AndroidX Macrobenchmark JSON results from the same device."""

import argparse
import json
from pathlib import Path


def read_report(path, suite):
    report = json.loads(path.read_text(encoding="utf-8-sig"))
    build = report["context"]["build"]
    device = (build["device"], build["model"], build["version"]["sdk"])
    tests = {test["name"]: test for test in report["benchmarks"]}
    metrics = {}
    for mode in ("WithoutProfile", "WithBaselineProfile"):
        if suite in ("all", "startup"):
            startup = tests["startup" + mode]["metrics"]["timeToInitialDisplayMs"]
            metrics[mode + " startup median"] = startup["median"]
        for journey in ("navigation", "discover"):
            if suite in ("all", journey):
                timing = tests[journey + mode]["sampledMetrics"]["frameDurationCpuMs"]
                metrics[f"{mode} {journey} frame CPU P95"] = timing["P95"]
    return device, metrics


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("before", type=Path)
    parser.add_argument("after", type=Path)
    parser.add_argument("--suite", choices=("all", "startup", "navigation", "discover"), default="all")
    parser.add_argument("--max-regression-pct", type=float, help="Fail if any metric rises by more than this percentage")
    args = parser.parse_args()
    try:
        device, before = read_report(args.before, args.suite)
        other, after = read_report(args.after, args.suite)
    except (OSError, KeyError, ValueError) as error:
        parser.error(f"Cannot read complete benchmark results ({error})")
    if device != other:
        parser.error(f"Device or API mismatch {device} vs {other}")
    failed = False
    for name, old in before.items():
        new = after[name]
        if old <= 0 or new <= 0:
            parser.error(f"Invalid timing for {name}")
        change = 100 * (new - old) / old
        print(f"{name:42} {old:8.2f} -> {new:8.2f} ms  {change:+.1f}%")
        if args.max_regression_pct is not None and change > args.max_regression_pct:
            failed = True
    return int(failed)


if __name__ == "__main__":
    raise SystemExit(main())
