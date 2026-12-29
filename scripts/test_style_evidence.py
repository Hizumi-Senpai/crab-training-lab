"""Offline regression checks for the per-skill audit. No player inputs."""
import unittest
from style_evidence import participation, signals


class StyleEvidenceTest(unittest.TestCase):
    def test_negative_worn_bonus_is_not_a_positive_magic_signal(self):
        item = dict(slot="body", version="Uncharged", defensive={"slash": 4},
                    offensive=dict(stab=0, slash=0, crush=0, ranged=0, magic=-5),
                    bonuses=dict(str=2, ranged_str=0, magic_str=0, prayer=1))
        self.assertEqual(set(signals(item, "magic")),
                         {"worn-penalty", "check-state", "defensive-sustain", "prayer-sustain"})
        self.assertIn("atlatl-strength-review", signals(item, "ranged"))
        self.assertIn("positive-offense", signals(item, "melee"))
        item["slot"] = "shield"
        self.assertNotIn("atlatl-strength-review", signals(item, "ranged"))

    def test_fixture_counts_are_style_specific(self):
        cases, disputed, isolated = participation()
        self.assertEqual(len(isolated), 2004)
        self.assertIn((6215, "magic"), isolated)
        self.assertEqual(cases[22002, "ranged"], 5)
        self.assertEqual(cases[22002, "magic"], 0)
        self.assertEqual(cases[6215, "magic"], 15)
        self.assertGreater(cases[1205, "melee"], 0)
        self.assertEqual(disputed, {(1381, "magic"): 4, (25574, "magic"): 4})


if __name__ == "__main__":
    unittest.main()
