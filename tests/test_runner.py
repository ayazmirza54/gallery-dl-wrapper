import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "python"))
import runner  # noqa: E402


class Capture:
    def __init__(self):
        self.text = ""

    def write(self, s):
        self.text += s


class RunnerTest(unittest.TestCase):
    def test_version(self):
        out = Capture()
        self.assertEqual(runner.run(["--version"], out), 0)
        self.assertRegex(out.text, r"\d+\.\d+")

    def test_unsupported_url_twice_no_duplicate_logs(self):
        for _ in range(2):  # second run proves handlers/config don't stack up
            out = Capture()
            code = runner.run(["https://unsupported.invalid/x"], out)
            self.assertNotEqual(code, 0)
            self.assertEqual(out.text.lower().count("unsupported url"), 1, out.text)

    def test_streams_restored(self):
        before = sys.stdout, sys.stderr, sys.argv
        runner.run(["--version"], Capture())
        self.assertEqual((sys.stdout, sys.stderr, sys.argv), before)


if __name__ == "__main__":
    unittest.main()
