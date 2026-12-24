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

    def test_a_removed_line_does_not_pay_for_a_new_one(self):
        self.check({SCREEN: "Text(name, maxLines = 2)\n"}, {SCREEN: "Text(message, maxLines = 1)\n"},
                   [f"{SCREEN}:1: cut-text: "])

    def test_only_the_shared_code_may_do_it(self):
        name = "internal fun NameText(name: String) = Text(name, maxLines = 2)\n"
        helper = "    return Shizuku.UserServiceArgs(ComponentName(context, helper))\n"
        self.check({}, {CODE + "ui/Components.kt": name, CODE + "ShizukuLogService.kt": helper})
        self.check({}, {SCREEN: name + helper}, [f"{SCREEN}:1: cut-text: ", f"{SCREEN}:2: shizuku-helper: "])

    def test_typing_needs_the_input_dialog(self):
        # The Open a link dialog before 4bbc0bd.
        dialog = """SnapDialog(
        title = "Open a link (or an app",
        dismiss = DialogAction("Cancel", onDismiss),
    ) {
        OutlinedTextField(value = text)
    }
"""
        self.check({}, {SCREEN: dialog}, [f"{SCREEN}:5: typing-in-snap-dialog: "])
        self.check({}, {SCREEN: dialog.replace("SnapDialog", "SnapInputDialog")})
        self.check({}, {SCREEN: dialog.replace("value = text)", "value = text) // allow(typing-in-snap-dialog): "
                                               "no keyboard; until 2999-01-01; approved by a maintainer")})
        allowed = "    A(TextField(a)) // allow(typing-in-snap-dialog): no keyboard; until 2999-01-01; approved by a maintainer\n"
        self.check({}, {SCREEN: "SnapDialog(a) {\n" + allowed + "    TextField(b)\n}\n"},
                   [f"{SCREEN}:3: typing-in-snap-dialog: "])
        self.check({}, {SCREEN: "SnapDialog(title = a) { Text(b) }\nOutlinedTextField(value = c)\n"})

    def test_new_raw_dialog_fails(self):
        for raw in ("TimePickerDialog(", "AlertDialog(", "Dialog("):
            with self.subTest(raw=raw):
                self.check({}, {SCREEN: f"    {raw}\n"}, [f"{SCREEN}:1: raw-dialog: "])
        self.check({}, {SCREEN: "SnapDialog(\nTimerDialog(\nfun Dialog(\n"})

    def test_new_shizuku_helper_goes_through_the_one_place(self):
        # From LogGrantService.kt, which set no version.
        self.check({}, {SCREEN: "val args = Shizuku.UserServiceArgs(name)\n"}, [f"{SCREEN}:1: shizuku-helper: "])

    def test_live_text_waits_for_the_release(self):
        # From 2c52664, which put a 1.4 help text on the website while users had 1.3.0.
        self.check({}, {"docs/help.html": "new\n", SCREEN: "a\n"}, ["docs/help.html:1: live-text: "])
        self.check({}, {"docs/script.js": "new\n", SCREEN: "a\n"}, ["docs/script.js:1: live-text: "])
        self.check({}, {"docs/help.html": "a correction\n", "docs/privacy.md": "b\n"})
        self.check({}, {"docs/adr/0002-order.md": "a\n", "CONTRIBUTING.md": "b\n", SCREEN: "c\n"})

    def test_exceptions_need_a_reason_an_end_and_an_approval(self):
        line = "Text(name, maxLines = 2) // allow(cut-text): "
        self.check({}, {SCREEN: line + "one line fits the widget; until 2999-01-01; approved by a maintainer\n"})
        self.check({}, {SCREEN: line + "it looks better\n"}, ["Write `// allow"])
        self.check({}, {SCREEN: line + "for now; until 2020-01-01; approved by a maintainer\n"}, ["ended on 2020-01-01"])


if __name__ == "__main__":
    unittest.main()
