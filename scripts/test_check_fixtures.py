import copy
import json
import unittest
from check_fixtures import (
    ROOT,
    check_fixture,
    check_v12_fixture,
    reference_expected,
    reference_v12_expected,
    validate_snapshot,
)

class FixtureGateTests(unittest.TestCase):
    def setUp(self):
        self.fresh = json.loads((ROOT / "test-fixtures/fresh.json").read_text())
        self.snapshot = self.fresh["snapshot"]
        self.now = self.fresh["nowUtc"]

    def test_all_required_scenarios(self):
        for file in (ROOT / "test-fixtures").glob("*.json"):
            with self.subTest(file=file.name):
                check_fixture(json.loads(file.read_text()), file.stem)

    def test_reject_duplicate_id(self):
        self.snapshot["launches"].append(copy.deepcopy(self.snapshot["launches"][0]))
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            validate_snapshot(self.snapshot)

    def test_reject_bad_enum(self):
        self.snapshot["launches"][0]["status"] = "GO_MAYBE"
        with self.assertRaises(ValueError):
            validate_snapshot(self.snapshot)

    def test_reject_inverted_window(self):
        self.snapshot["launches"][0].update(windowStartUtc=self.now+100, windowEndUtc=self.now)
        with self.assertRaisesRegex(ValueError, "Inverted"):
            validate_snapshot(self.snapshot)

    def test_reject_wrong_expectation(self):
        self.fresh["expected"]["countdownSeconds"] = 17
        with self.assertRaisesRegex(ValueError, "Expectation mismatch"):
            check_fixture(self.fresh, "fresh")

    def test_reject_non_synthetic(self):
        self.fresh["synthetic"] = False
        with self.assertRaises(ValueError):
            check_fixture(self.fresh, "fresh")

    def test_reject_missing_and_extra_fields(self):
        del self.snapshot["source"]
        self.snapshot["apiKey"] = "not-a-secret-example"
        with self.assertRaises(ValueError):
            validate_snapshot(self.snapshot)

    def test_clock_rollback_and_stale_boundary(self):
        self.assertEqual(reference_expected(self.snapshot, self.snapshot["fetchedAtUtc"]-60_001)["display"], "Check device clock")
        self.snapshot["fetchedAtUtc"] = self.now-30*60_000
        self.assertIsNotNone(reference_expected(self.snapshot, self.now)["countdownSeconds"])
        self.snapshot["fetchedAtUtc"] -= 1
        self.assertIsNone(reference_expected(self.snapshot, self.now)["countdownSeconds"])

    def test_zero_and_terminal(self):
        self.snapshot["launches"] = [self.snapshot["launches"][0]]
        self.snapshot["launches"][0]["netUtc"] = self.now
        result = reference_expected(self.snapshot, self.now)
        self.assertEqual(result["display"], "Awaiting status update")
        self.assertIsNone(result["countdownSeconds"])
        self.snapshot["launches"][0]["status"] = "CANCELLED"
        self.assertIsNone(reference_expected(self.snapshot, self.now)["featuredId"])

    def test_tie_break(self):
        second = copy.deepcopy(self.snapshot["launches"][0])
        second["id"] = "fixture-0"
        self.snapshot["launches"].append(second)
        self.assertEqual(reference_expected(self.snapshot, self.now)["featuredId"], "fixture-0")

    def test_all_v12_scenarios(self):
        v12_files = sorted((ROOT / "test-fixtures/v1.2").glob("*.json"))
        self.assertEqual(len(v12_files), 6)
        for file in v12_files:
            with self.subTest(file=file.name):
                check_v12_fixture(json.loads(file.read_text(encoding="utf-8")), file.stem)

    def test_v12_reject_http_webcast_and_non_synthetic(self):
        data = json.loads((ROOT / "test-fixtures/v1.2/webcast-qr-unverified.json").read_text(encoding="utf-8"))
        data["payload"]["webcast"]["official"] = True
        for bad_url in (
            "http://example.org/live",
            "https://",
            "https:// ",
            "https://example.org:99999/live",
            "https://example.org:0/live",
            "https://[invalid/live",
            None,
        ):
            data["payload"]["webcast"]["url"] = bad_url
            res = reference_v12_expected(data)
            self.assertFalse(res["linkAllowed"], f"Expected link rejected for {bad_url!r}")
            self.assertFalse(res["qrAllowed"], f"Expected QR rejected for {bad_url!r}")
        data["payload"]["webcast"]["url"] = "https://example.org/official-live"
        self.assertTrue(reference_v12_expected(data)["qrAllowed"])
        data["synthetic"] = False
        with self.assertRaises(ValueError):
            check_v12_fixture(data, "webcast-qr-unverified")

    def test_v12_pinned_mismatch_and_reminder_freshness(self):
        pinned = json.loads((ROOT / "test-fixtures/v1.2/pinned-disappeared.json").read_text(encoding="utf-8"))
        pinned["payload"]["launch"]["inUpcomingFeed"] = True
        self.assertTrue(reference_v12_expected(pinned)["reminderActive"])

        # Mismatched ID must suppress reminder AND never confirm outcome even if launch is SUCCESS
        mismatched = copy.deepcopy(pinned)
        mismatched["payload"]["pinnedLaunchId"] = "other-launch-id"
        mismatched["payload"]["launch"]["status"] = "SUCCESS"
        res_mis = reference_v12_expected(mismatched)
        self.assertFalse(res_mis["reminderActive"])
        self.assertFalse(res_mis["outcomeConfirmed"])
        self.assertEqual(res_mis["display"], "Pinned mission mismatch")

        # Stale cache (>30m and <=24h): new reminder blocked, already-scheduled reminder retained
        stale_2h = copy.deepcopy(pinned)
        stale_2h["payload"]["launch"]["fetchedAtUtc"] = stale_2h["nowUtc"] - 2 * 3_600_000
        self.assertFalse(reference_v12_expected(stale_2h)["reminderActive"])
        stale_2h["payload"]["reminderAlreadyScheduled"] = True
        self.assertTrue(reference_v12_expected(stale_2h)["reminderActive"])

        # Very stale (>24h): even already-scheduled reminder is suppressed
        stale_25h = copy.deepcopy(stale_2h)
        stale_25h["payload"]["launch"]["fetchedAtUtc"] = stale_25h["nowUtc"] - 25 * 3_600_000
        self.assertFalse(reference_v12_expected(stale_25h)["reminderActive"])

    def test_v12_iss_future_fetched_at_rollback_and_apod_null_url(self):
        iss = json.loads((ROOT / "test-fixtures/v1.2/iss-stale-ephemeris.json").read_text(encoding="utf-8"))
        iss["payload"]["ephemeris"]["epochUtc"] = iss["nowUtc"] - 3_600_000
        iss["payload"]["ephemeris"]["fetchedAtUtc"] = iss["nowUtc"] - 1_000
        self.assertFalse(reference_v12_expected(iss)["flyoverSuppressed"])
        iss["payload"]["ephemeris"]["fetchedAtUtc"] = iss["nowUtc"] + 60_001
        self.assertTrue(reference_v12_expected(iss)["flyoverSuppressed"])

        apod = json.loads((ROOT / "test-fixtures/v1.2/apod-video-copyright.json").read_text(encoding="utf-8"))
        apod["payload"]["apod"]["mediaType"] = "IMAGE"
        apod["payload"]["apod"]["url"] = None
        res_null = reference_v12_expected(apod)
        self.assertFalse(res_null["imageDownloadAllowed"])
        self.assertEqual(res_null["display"], "Image unavailable — metadata only")
        apod["payload"]["apod"]["url"] = "https://"
        self.assertFalse(reference_v12_expected(apod)["imageDownloadAllowed"])
        apod["payload"]["apod"]["url"] = "https://apod.nasa.gov/apod/image/example.jpg"
        self.assertTrue(reference_v12_expected(apod)["imageDownloadAllowed"])

    def test_v12_booster_never_infers_recovery_and_iss_staleness(self):
        booster = json.loads((ROOT / "test-fixtures/v1.2/booster-recovery-unknown.json").read_text(encoding="utf-8"))
        res = reference_v12_expected(booster)
        self.assertFalse(res["recoveryConfirmed"])
        self.assertFalse(res["inferredFromLaunch"])
        iss = json.loads((ROOT / "test-fixtures/v1.2/iss-stale-ephemeris.json").read_text(encoding="utf-8"))
        iss_res = reference_v12_expected(iss)
        self.assertTrue(iss_res["ephemerisStale"])
        self.assertTrue(iss_res["flyoverSuppressed"])
        self.assertFalse(iss_res["liveTelemetry"])

if __name__ == "__main__":
    unittest.main()
