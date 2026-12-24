import pathlib
import subprocess
import sys
import tempfile
import unittest


SCRIPT = pathlib.Path(__file__).resolve().with_name("check-changes")
CODE = "app/src/main/java/"
SCREEN = CODE + "Screen.kt"


class CheckChangesTest(unittest.TestCase):
    def check(self, before, after, expected=()):
        """Commits [before], then checks a working tree holding [after]. Both map paths to text."""
        with tempfile.TemporaryDirectory() as directory:
            def git(*args):
                subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@example.com", *args],
                               cwd=directory, check=True, capture_output=True)

            def write(files):
                for name, text in files.items():
                    path = pathlib.Path(directory, name)
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text(text, encoding="utf-8")

            git("init", "-q", "-b", "main")
            write({CODE + "Other.kt": "\n", **before})
            git("add", "-A")
            git("commit", "-qm", "before")
            for name in before.keys() - after.keys():
                pathlib.Path(directory, name).unlink()
            write(after)
            result = subprocess.run([sys.executable, str(SCRIPT), "--base", "main"], cwd=directory,
                                    capture_output=True, text=True, env={"PATH": "/usr/bin:/bin"})
        self.assertEqual("", result.stderr)
        self.assertEqual(1 if expected else 0, result.returncode, result.stdout)
        if expected:
            self.assertEqual(len(expected), len(result.stdout.splitlines()), result.stdout)
        for text in expected:
            self.assertIn(text, result.stdout)

    def test_more_cut_text_fails(self):
        # From 49d1068, which had to undo it.
        cut = 'Text(action.label, maxLines = 1, overflow = TextOverflow.Ellipsis)\n'
        self.check({SCREEN: "a\n"}, {SCREEN: "a\n" + cut}, [f"{SCREEN}:2: cut-text: "])

    def test_existing_cut_text_may_stay_and_move(self):
        cut = "Text(name, maxLines = 2)\n"
        self.check({SCREEN: cut}, {SCREEN: cut + "b\n"})
        self.check({SCREEN: cut}, {CODE + "Moved.kt": cut})

    def test_exceptions_need_a_reason_an_end_and_an_approval(self):
        line = "Text(name, maxLines = 2) // allow(cut-text): "
        self.check({}, {SCREEN: line + "one line fits the widget; until 2999-01-01; approved by a maintainer\n"})
        self.check({}, {SCREEN: line + "it looks better\n"}, ["Write `// allow"])
        self.check({}, {SCREEN: line + "for now; until 2020-01-01; approved by a maintainer\n"}, ["ended on 2020-01-01"])


if __name__ == "__main__":
    unittest.main()
