import unittest
from family_review import group, disposition
class FamilyTest(unittest.TestCase):
    def item(self,name,slot="head",bonus=0):
        return dict(name=name,slot=slot,category="",offensive={"stab":0},defensive={"stab":0},bonuses={"str":bonus})
    def test_exact_family_and_scope(self):
        x=self.item("Graceful hood")
        self.assertEqual(group(x),"graceful")
        self.assertTrue(disposition(x)[0].startswith("stationary-xp-neutral"))
        self.assertEqual(disposition(self.item("Graceful hood",bonus=1))[0],"review")
        self.assertEqual(disposition(self.item("Graceful hood (unknown)"))[0],"review")
        self.assertEqual(disposition(self.item("Ring of recoil","ring"))[0],"review")
    def test_zero_stat_weapon_not_cosmetic(self):
        x=self.item("Banner (Varrock)","weapon")
        self.assertEqual(group(x),"construction-banner")
        self.assertEqual(disposition(x)[0],"review")
if __name__=="__main__":unittest.main()
