#!/usr/bin/env python3
"""Host fixture consistency gate. Reference policy only; NOT production Android code."""
import json
import sys
from pathlib import Path
from urllib.parse import urlparse
from jsonschema import Draft202012Validator

ROOT = Path(__file__).resolve().parents[1]
SCHEMA = json.loads((ROOT / "contracts/snapshot.schema.json").read_text(encoding="utf-8"))
Draft202012Validator.check_schema(SCHEMA)
VALIDATOR = Draft202012Validator(SCHEMA)
V12_SCHEMA = json.loads((ROOT / "contracts/expanded-features.schema.json").read_text(encoding="utf-8"))
Draft202012Validator.check_schema(V12_SCHEMA)
V12_VALIDATOR = Draft202012Validator(V12_SCHEMA)
MS_MIN = 60_000
MS_DAY = 86_400_000
TERMINAL = {"SCRUBBED", "CANCELLED", "SUCCESS", "FAILURE", "PARTIAL_FAILURE"}
ACTIVE = {"SCHEDULED", "TENTATIVE"}
EXPECTED_KEYS = {"featuredId", "countdownSeconds", "focus", "stale", "status", "display"}
REQUIRED_SCENARIOS = {"empty", "fresh", "hold", "passed-net", "stale", "uncertain"}
REQUIRED_V12_SCENARIOS = {
    "pinned-disappeared",
    "postponement-history",
    "webcast-qr-unverified",
    "booster-recovery-unknown",
    "iss-stale-ephemeris",
    "apod-video-copyright",
}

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

def is_valid_https_url(url):
    if not isinstance(url, str) or not url or any(ch.isspace() for ch in url):
        return False
    try:
        parsed = urlparse(url)
        port = parsed.port
    except ValueError:
        return False
    if port is not None and not (1 <= port <= 65535):
        return False
    return parsed.scheme == "https" and bool(parsed.hostname)

def reference_v12_expected(data):
    """Minimal spec oracle for v1.2 expansion fixtures."""
    now = data["nowUtc"]
    payload = data["payload"]
    kind = payload["kind"]
    if kind == "pinned_and_reminders":
        launch = payload["launch"]
        pinned_id = payload.get("pinnedLaunchId")
        id_matches = isinstance(pinned_id, str) and bool(pinned_id.strip()) and pinned_id == launch["id"]
        in_feed = launch["inUpcomingFeed"]
        age = now - launch["fetchedAtUtc"]
        clock_bad = age < -60_000
        fresh = not clock_bad and age <= 30 * MS_MIN
        stale_retained = bool(payload.get("reminderAlreadyScheduled")) and not clock_bad and 30 * MS_MIN < age <= MS_DAY
        freshness_ok = fresh or stale_retained
        active_ok = (
            id_matches
            and in_feed
            and launch["status"] in ACTIVE
            and launch["precision"] == "EXACT"
            and launch.get("netUtc") is not None
            and launch["netUtc"] > now
            and freshness_ok
        )
        if not id_matches:
            display = "Pinned mission mismatch"
        elif not in_feed:
            display = "No longer in upcoming feed; outcome not confirmed"
        else:
            display = "Pinned mission active"
        return {
            "retainLastKnown": True,
            "outcomeConfirmed": id_matches and in_feed and launch["status"] in {"SUCCESS", "FAILURE", "PARTIAL_FAILURE"},
            "reminderActive": bool(payload.get("reminderEnabled")) and active_ok,
            "display": display,
        }
    if kind == "postponement_history":
        launch = payload["launch"]
        start, end = launch.get("windowStartUtc"), launch.get("windowEndUtc")
        window_valid = start is not None and end is not None and start <= end
        duration = (end - start) // 1000 if window_valid else None
        age = now - launch["fetchedAtUtc"]
        fresh_clock_ok = -60_000 <= age <= 30 * MS_MIN
        countdown_ok = (
            window_valid
            and launch["status"] in ACTIVE
            and launch["precision"] == "EXACT"
            and start > now
            and fresh_clock_ok
        )
        return {
            "observedChangeCount": len(payload.get("changes", [])),
            "windowValid": window_valid,
            "windowDurationSeconds": duration,
            "windowCountdownAllowed": countdown_ok,
        }
    if kind == "webcast_and_qr":
        webcast = payload["webcast"]
        allowed = bool(webcast.get("official")) and is_valid_https_url(webcast.get("url"))
        return {
            "linkAllowed": allowed,
            "qrAllowed": allowed,
            "display": "Official webcast available" if allowed else "Official webcast unavailable",
        }
    if kind == "booster_and_recovery":
        booster = payload["booster"]
        identified = bool((booster.get("id") or "").strip())
        confirmed = booster["confirmedOutcome"] in {"SUCCESS", "FAILURE", "NO_ATTEMPT"}
        planned = booster.get("plannedRecovery") or "Unknown"
        display = f"Planned: {planned} · Outcome {booster['confirmedOutcome'].lower()}" if confirmed else f"Planned: {planned} · Outcome unconfirmed"
        return {
            "boosterIdentified": identified,
            "recoveryConfirmed": confirmed,
            "inferredFromLaunch": False,
            "display": display,
        }
    if kind == "iss_ephemeris":
        eph = payload["ephemeris"]
        epoch_age_ms = now - eph["epochUtc"]
        fetch_age_ms = now - eph["fetchedAtUtc"]
        clock_bad = epoch_age_ms < -60_000 or fetch_age_ms < -60_000
        stale = epoch_age_ms > 7 * MS_DAY or clock_bad
        return {
            "ephemerisStale": stale,
            "flyoverSuppressed": stale,
            "liveTelemetry": False,
            "display": "Orbital elements stale — flyover predictions suppressed" if stale else "Calculated from orbital elements — not live telemetry",
        }
    if kind == "apod_entry":
        apod = payload["apod"]
        is_image = apod["mediaType"] == "IMAGE"
        has_valid_url = is_valid_https_url(apod.get("url"))
        image_download = is_image and has_valid_url
        has_copy = bool((apod.get("copyright") or "").strip())
        if is_image and has_valid_url:
            display = "Image entry"
        elif is_image:
            display = "Image unavailable — metadata only"
        else:
            display = "Video entry — playback not embedded"
        return {
            "imageDownloadAllowed": image_download,
            "autoplayAllowed": False,
            "copyrightRestricted": has_copy,
            "display": display,
        }
    raise ValueError(f"Unsupported v1.2 payload kind: {kind}")

def check_v12_fixture(data, scenario):
    errors = sorted(V12_VALIDATOR.iter_errors(data), key=lambda e: str(e.json_path))
    if errors:
        raise ValueError("; ".join(f"{e.json_path}: {e.message}" for e in errors))
    if data["scenario"] != scenario:
        raise ValueError("v1.2 fixture scenario name mismatch")
    actual = reference_v12_expected(data)
    expected = data["expected"]
    if json.dumps(expected, sort_keys=True) != json.dumps(actual, sort_keys=True):
        raise ValueError(f"v1.2 expectation mismatch: expected={expected}; reference={actual}")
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

    v12_dir = ROOT / "test-fixtures/v1.2"
    v12_paths = sorted(v12_dir.glob("*.json")) if v12_dir.exists() else []
    missing_v12 = REQUIRED_V12_SCENARIOS - {p.stem for p in v12_paths}
    if missing_v12:
        failed += 1
        print(f"FAIL missing v1.2 fixtures: {sorted(missing_v12)}", file=sys.stderr)
    for path in v12_paths:
        try:
            result = check_v12_fixture(json.loads(path.read_text(encoding="utf-8")), path.stem)
            print(f"PASS v1.2/{path.stem}: {result}")
        except (ValueError, TypeError, KeyError) as error:
            failed += 1
            print(f"FAIL v1.2/{path.name}: {error}", file=sys.stderr)

    print(f"Host fixture gate: {len(paths)} V1.0 + {len(v12_paths)} V1.2 scenario files; {failed} failure(s).")
    return 1 if failed else 0

if __name__ == "__main__":
    sys.exit(main())
