#!/usr/bin/env python3
"""Host fixture consistency gate. Reference policy only; NOT production Android code."""
import json
import sys
from pathlib import Path
from jsonschema import Draft202012Validator

ROOT = Path(__file__).resolve().parents[1]
SCHEMA = json.loads((ROOT / "contracts/snapshot.schema.json").read_text(encoding="utf-8"))
Draft202012Validator.check_schema(SCHEMA)
VALIDATOR = Draft202012Validator(SCHEMA)
MS_MIN = 60_000
TERMINAL = {"SCRUBBED", "CANCELLED", "SUCCESS", "FAILURE", "PARTIAL_FAILURE"}
ACTIVE = {"SCHEDULED", "TENTATIVE"}
EXPECTED_KEYS = {"featuredId", "countdownSeconds", "focus", "stale", "status", "display"}
REQUIRED_SCENARIOS = {"empty", "fresh", "hold", "passed-net", "stale", "uncertain"}

def validate_snapshot(snapshot):
    errors = sorted(VALIDATOR.iter_errors(snapshot), key=lambda e: str(e.json_path))
    if errors:
        raise ValueError("; ".join(f"{e.json_path}: {e.message}" for e in errors))
    ids = set()
    for item in snapshot["launches"]:
        if item["id"] in ids:
            raise ValueError("Duplicate normalized launch ID")
        ids.add(item["id"])
        for key in ("id", "name"):
            if not item[key].strip():
                raise ValueError(f"Blank {key}")
        start, end = item.get("windowStartUtc"), item.get("windowEndUtc")
        if start is not None and end is not None and start > end:
            raise ValueError("Inverted normalized window")
    if len(json.dumps(snapshot, ensure_ascii=False, separators=(",", ":")).encode("utf-8")) > 1024 * 1024:
        raise ValueError("Normalized snapshot exceeds cache cap")

def reference_expected(snapshot, now):
    """Minimal spec oracle, deliberately independent of future JVM implementation."""
    age = now - snapshot["fetchedAtUtc"]
    clock_bad = age < -60_000
    stale = age > 30 * MS_MIN
    candidates = [x for x in snapshot["launches"] if x["status"] not in TERMINAL]
    def order(x):
        net = x.get("netUtc")
        return (net is None, net if net is not None else 0, x["id"])
    candidates.sort(key=order)
    def is_precise_future(x):
        return (x["status"] in ACTIVE and x["precision"] == "EXACT"
                and x.get("netUtc") is not None and x["netUtc"] > now)
    future = [x for x in candidates if is_precise_future(x)]
    approximate = [x for x in candidates if x["precision"] != "EXACT"]
    item = next(iter(future or approximate or candidates), None)
    countdown, focus = None, False
    if item is None:
        display = "No upcoming launches"
    elif clock_bad:
        display = "Check device clock"
    elif item["status"] == "HOLD":
        display = "On hold"
    elif stale:
        display = "Last known schedule"
    elif is_precise_future(item):
        delta = item["netUtc"] - now
        countdown = (delta + 999) // 1000
        focus = delta <= 60 * MS_MIN
        display = "Countdown"
    elif item["status"] in ACTIVE and item["precision"] == "EXACT" and item.get("netUtc") is not None and item["netUtc"] <= now:
        display = "Awaiting status update"
    elif item["status"] == "IN_FLIGHT":
        display = "In flight"
    elif item["precision"] == "UNKNOWN" or item.get("netUtc") is None:
        display = "Time TBC"
    elif item["precision"] != "EXACT":
        display = "Date approximate"
    else:
        display = "Status unconfirmed"
    return dict(featuredId=item["id"] if item else None, countdownSeconds=countdown,
                focus=focus, stale=stale, status=item["status"] if item else None, display=display)

def check_fixture(data, scenario):
    if not isinstance(data, dict) or set(data) != {"scenario","synthetic","nowUtc","snapshot","expected"}:
        raise ValueError("Unexpected fixture envelope")
    if data["synthetic"] is not True or data["scenario"] != scenario:
        raise ValueError("Fixture must be explicitly synthetic and named")
    now = data["nowUtc"]
    if type(now) is not int or not -62135596800000 <= now <= 253402300799999:
        raise ValueError("Invalid fixed clock")
    validate_snapshot(data["snapshot"])
    expected = data["expected"]
    if not isinstance(expected, dict) or set(expected) != EXPECTED_KEYS:
        raise ValueError("Expected result must specify all six keys")
    actual = reference_expected(data["snapshot"], now)
    # JSON comparison preserves bool vs integer distinctions.
    if json.dumps(expected, sort_keys=True) != json.dumps(actual, sort_keys=True):
        raise ValueError(f"Expectation mismatch: expected={expected}; reference={actual}")
    return actual

def main():
    paths = sorted((ROOT / "test-fixtures").glob("*.json"))
    missing = REQUIRED_SCENARIOS - {p.stem for p in paths}
    failed = int(bool(missing))
    if missing:
        print(f"FAIL missing fixtures: {sorted(missing)}", file=sys.stderr)
    for path in paths:
        try:
            result = check_fixture(json.loads(path.read_text(encoding="utf-8")), path.stem)
            print(f"PASS {path.stem}: {result['display']}, countdown={result['countdownSeconds']}, focus={result['focus']}")
        except (ValueError, TypeError, KeyError) as error:
            failed += 1
            print(f"FAIL {path.name}: {error}", file=sys.stderr)
    print(f"Host fixture gate: {len(paths)} scenario files; {failed} failure(s).")
    return 1 if failed else 0

if __name__ == "__main__":
    sys.exit(main())
