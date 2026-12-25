"""Regression tests for explicit P8 sign-off, independent of actual source data."""
import unittest
from audit_p8_acceptance import MECHANICS, evaluate

class AcceptanceTest(unittest.TestCase):
    def setUp(self):
        self.scope = [{"id": str(i)} for i in range(5100)]
        self.profiles = [
            {"id": str(i), "style": style, "profiles": "melee" if style == "melee" else ""}
            for i in range(5100) for style in ("melee", "ranged", "magic")
        ]
        self.decisions = {
            (p["id"], p["style"]): {"decision": "supported" if p["profiles"] else "not-applicable",
                                  "evidence": "synthetic test evidence"}
            for p in self.profiles
        }
        self.gates = {gate: {"evidence": "synthetic test evidence"} for gate in MECHANICS}

    def test_no_automatic_signoff(self):
        pending, gates = evaluate(self.scope, self.profiles, {}, {})
        self.assertEqual(len(pending), 15300)
        self.assertEqual(set(gates), MECHANICS)

    def test_complete_explicit_evidence_and_wrong_decision(self):
        self.assertEqual(evaluate(self.scope, self.profiles, self.decisions, self.gates), ([], []))
        self.decisions[("0", "melee")]["decision"] = "excluded"
        pending, gates = evaluate(self.scope, self.profiles, self.decisions, self.gates)
        self.assertEqual(len(pending), 1)
        self.assertFalse(gates)

    def test_missing_source_profile_rejected(self):
        with self.assertRaises(ValueError):
            evaluate(self.scope, self.profiles[:-1], self.decisions, self.gates)

if __name__ == "__main__":
    unittest.main()
