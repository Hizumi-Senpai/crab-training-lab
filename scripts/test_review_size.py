"""Keep the plugin under the Plugin Hub's 200k-token automatic review limit.

The Hub's counter is not published. This counts words, numbers and symbols in
the Java sources without comments, scaled so that the v1.6.0 submission equals
the 256k tokens the Hub reported for it.
"""
import pathlib
import re
import unittest

SCALE = 256_000 / 248_392
LIMIT = 196_000


def estimate(root):
    total = 0
    for path in pathlib.Path(root).rglob("*.java"):
        code = re.sub(r'"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'|//[^\n]*|/\*.*?\*/',
                      lambda m: m.group(0) if m.group(0)[0] in "\"'" else " ", path.read_text(encoding="utf-8"), flags=re.S)
        total += len(re.findall(r"[A-Za-z]+|\d{1,3}|[^\sA-Za-z\d]", code))
    return round(total * SCALE)


class ReviewSizeTest(unittest.TestCase):
    def test_source_stays_reviewable(self):
        size = estimate(pathlib.Path(__file__).resolve().parent.parent / "src/main/java")
        print(f"Estimated review size: {size:,} tokens")
        self.assertLess(size, LIMIT)


if __name__ == "__main__":
    unittest.main()
