import copy
import json
import unittest
from check_fixtures import ROOT, check_fixture, reference_expected, validate_snapshot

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

if __name__ == "__main__":
    unittest.main()
