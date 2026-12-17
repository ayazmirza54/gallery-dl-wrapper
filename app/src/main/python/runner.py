"""Runs gallery-dl in-process and streams its console output to a Java object."""
import logging
import sys

import gallery_dl
from gallery_dl import config


class _Sink:
    encoding = "utf-8"

    def __init__(self, out):
        self.out = out

    def write(self, s):
        if s:
            self.out.write(s)
        return len(s)

    def flush(self):
        pass

    def isatty(self):
        return False


def run(args, out):
    """Same as `gallery-dl <args>`; `out.write(str)` receives all output. Returns the exit code."""
    sink = _Sink(out)
    saved = sys.argv, sys.stdout, sys.stderr
    sys.argv = ["gallery-dl", *[str(a) for a in args]]
    sys.stdout = sys.stderr = sink
    # gallery-dl adds a root log handler and loads config on every main() call; reset so reruns don't stack up
    root = logging.getLogger()
    for h in root.handlers[:]:
        root.removeHandler(h)
    config.clear()
    try:
        code = gallery_dl.main()
    except SystemExit as e:
        code = e.code
    finally:
        sys.argv, sys.stdout, sys.stderr = saved
    if isinstance(code, str):  # sys.exit("message")
        out.write(code + "\n")
        return 1
    return int(code or 0)
