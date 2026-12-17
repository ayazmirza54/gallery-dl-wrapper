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

    def test_write_cookies_roundtrip(self):
        import tempfile
        from gallery_dl import util
        path = os.path.join(tempfile.mkdtemp(), "c.txt")
        n = runner.write_cookies("sessionid=abc%3A123; ds_user_id=42; csrftoken=x=y; junk", path)
        self.assertEqual(n, 3)
        with open(path) as f:
            got = {c.name: c for c in util.cookiestxt_load(f)}
        self.assertEqual(got["sessionid"].value, "abc%3A123")
        self.assertEqual(got["csrftoken"].value, "x=y")
        self.assertEqual(got["ds_user_id"].domain, ".instagram.com")
        self.assertTrue(got["sessionid"].secure)

    def test_instagram_defaults_carousel_filename(self):
        import datetime
        import tempfile
        from gallery_dl import config, formatter
        d = tempfile.mkdtemp()
        path = os.path.join(d, "defaults.json")
        runner.write_defaults(path, os.path.join(d, "ig.txt"))
        config.clear()
        config.load([path])
        self.assertEqual(config.get(("extractor", "instagram"), "videos"), "merged")
        self.assertTrue(config.get(("extractor", "instagram"), "cookies").endswith("ig.txt"))
        fmt = formatter.parse(config.get(("extractor", "instagram"), "filename"))
        kw = {"date": datetime.datetime(2024, 5, 1), "post_shortcode": "C7xYz", "num": 2, "extension": "mp4"}
        self.assertEqual(fmt.format_map(kw), "2024-05-01_C7xYz_02.mp4")
        config.clear()

    def test_write_session_accepts_bare_value_and_full_string(self):
        import tempfile
        from gallery_dl import util
        d = tempfile.mkdtemp()
        for text in ['  "5512345678%3AAbCdEfGhIj%3A12"  ', "sessionid=5512345678%3AAbCdEfGhIj%3A12",
                     "csrftoken=t; sessionid=5512345678%3AAbCdEfGhIj%3A12; mid=m"]:
            path = os.path.join(d, "s.txt")
            runner.write_session(text, path)
            with open(path) as f:
                got = {c.name: c.value for c in util.cookiestxt_load(f)}
            self.assertEqual(got["sessionid"], "5512345678%3AAbCdEfGhIj%3A12")
            self.assertEqual(got["ds_user_id"], "5512345678")
        with self.assertRaises(ValueError):
            runner.write_session("hello", os.path.join(d, "x.txt"))


if __name__ == "__main__":
    unittest.main()
