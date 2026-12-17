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
    def test_cli_version(self):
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

    def test_version(self):
        self.assertRegex(runner.version(), r"^\d+\.\d+")

    def test_cancel_interrupts_running_job(self):
        import threading
        import time
        real = runner.gallery_dl.main

        def busy():
            while True:
                time.sleep(0.01)

        runner.gallery_dl.main = busy
        try:
            out, result = Capture(), []
            t = threading.Thread(target=lambda: result.append(runner.run(["x"], out)))
            t.start()
            time.sleep(0.2)
            runner.cancel()
            t.join(5)
            self.assertFalse(t.is_alive())
            self.assertEqual(result, [130])
        finally:
            runner.gallery_dl.main = real
        runner.cancel()  # no job running: must be a no-op


if __name__ == "__main__":
    unittest.main()
