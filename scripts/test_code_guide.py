"""Keep docs/ARCHITECTURE.md true: it names every file, and the plugin only reads."""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
GUIDE = (ROOT / "docs/ARCHITECTURE.md").read_text(encoding="utf-8")


def code(path):
    """A Java file without its comments. Links in strings stay whole."""
    return re.sub(r'"(?:\\.|[^"\\\n])*"|//[^\n]*|/\*.*?\*/', lambda m: m[0] if m[0][0] == '"' else " ",
                  path.read_text(encoding="utf-8"), flags=re.S)


SOURCES = {p: code(p) for p in (ROOT / "src/main/java").rglob("*.java")}

# What the guide says the plugin never does, and where the few exceptions are.
FORBIDDEN = {
    "network": (r"java\.net|okhttp|HttpClient|WebSocket|Socket\b", set()),
    "files": (r"java\.nio\.file|\bFile(?:s|Reader|Writer|InputStream|OutputStream)?\b\s*[.(]|RandomAccessFile", set()),
    "streams": (r"java\.io", {"Tables"}),
    "reflection or native code": (r"java\.lang\.reflect|getDeclared|setAccessible\(|Class\.forName|\bnative\b|System\.load|sun\.misc", set()),
    "other programs": (r"ProcessBuilder|Runtime\.getRuntime", set()),
    "browser": (r"LinkBrowser", {"TrainingPanel"}),
    "game input": (r"java\.awt\.Robot|menuAction|dispatchEvent|KeyEvent|createMenuEntry|setVarbit|setVarp|runScript|"
                   r"addChatMessage|sendMessage|OverlayManager|getCanvas", set()),
    "asking the game": (r"\bclient\s*\.\s*\w+\(|client::", {"CombatTrainingLabPlugin", "Containers", "Unlocks"}),
}


class CodeGuideTest(unittest.TestCase):
    def test_only_does_what_the_guide_says(self):
        for what, (pattern, allowed) in FORBIDDEN.items():
            found = {p.stem for p, code in SOURCES.items() if re.search(pattern, code)}
            self.assertEqual(allowed, found, what)

    def test_every_file_is_in_the_guide(self):
        table = GUIDE[GUIDE.index("## Every file"):GUIDE.index("## Two ideas")]
        named = {n for line in table.splitlines() if line.startswith("| `") for n in re.findall(r"`(\w+)`", line.split("|")[1])}
        self.assertEqual({p.stem for p in SOURCES if p.parent.name == "ctl"}, named)

    def test_names_and_links_exist(self):
        for test in re.findall(r"`(\w+Test)`", GUIDE):
            self.assertTrue((ROOT / f"src/test/java/com/keida/ctl/{test}.java").exists(), test)
        for method in ("CombatTrainingLabPlugin.onGameTick", "CrabOptimizer.score", "BudgetOptimizer.detailed"):
            self.assertIn(f"`{method}`", GUIDE)
            name, call = method.split(".")
            self.assertIn(f" {call}(", (ROOT / f"src/main/java/com/keida/ctl/{name}.java").read_text(encoding="utf-8"))
        for link in re.findall(r"\]\((?!http)([^)#]+)", GUIDE):
            self.assertTrue((ROOT / "docs" / link).exists(), link)


if __name__ == "__main__":
    unittest.main()
