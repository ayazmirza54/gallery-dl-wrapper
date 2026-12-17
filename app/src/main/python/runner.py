"""Runs gallery-dl in-process and streams its console output to a Java object."""
import ctypes
import json
import logging
import sys
import threading
import time
import warnings
from http.cookiejar import Cookie

# urllib3's ssl DeprecationWarning is noise in the app's output panel
warnings.filterwarnings("ignore", category=DeprecationWarning)

import gallery_dl
from gallery_dl import config, util

_run_thread = None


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


# App defaults, loaded before the user's config.json so anything there overrides them.
INSTAGRAM = {
    # "merged" = the single-file MP4; the default DASH streams need yt-dlp + ffmpeg, which aren't bundled
    "videos": "merged",
    # carousel items stay in order: 2024-05-01_C7xYz_01.jpg, _02.mp4, ...
    "filename": "{date:%Y-%m-%d}_{post_shortcode}_{num:>02}.{extension}",
}


def write_defaults(path, instagram_cookies=None):
    ig = dict(INSTAGRAM)
    if instagram_cookies:
        ig["cookies"] = instagram_cookies
    with open(path, "w") as f:
        json.dump({"extractor": {"instagram": ig}}, f)


def write_cookies(header, path, domain=".instagram.com"):
    """Save a WebView cookie header ("a=1; b=2") as a Netscape cookies.txt gallery-dl can load. Returns the count."""
    expires = int(time.time()) + 365 * 86400
    cookies = []
    for part in header.split(";"):
        name, sep, value = part.strip().partition("=")
        if sep and name:
            cookies.append(Cookie(0, name, value, None, False, domain, True, True, "/", True,
                                  True, expires, False, None, None, {}))
    with open(path, "w") as f:
        util.cookiestxt_store(f, cookies)
    return len(cookies)


def write_session(text, path):
    """Save a pasted Instagram session: a bare sessionid value, "sessionid=...", or a whole cookie string."""
    from urllib.parse import unquote
    text = text.strip().strip('"').strip()
    header = text if "=" in text else "sessionid=" + text
    cookies = dict(p.strip().partition("=")[::2] for p in header.split(";") if "=" in p)
    session = cookies.get("sessionid", "")
    if len(session) < 10:
        raise ValueError("That doesn't look like an Instagram sessionid")
    # sessionid starts with the numeric user id ("1234%3Aabc..."); Instagram also expects it as ds_user_id
    uid = unquote(session).split(":")[0]
    if "ds_user_id" not in cookies and uid.isdigit():
        header += "; ds_user_id=" + uid
    return write_cookies(header, path)


def version():
    return gallery_dl.version.__version__


def run(args, out):
    """Same as `gallery-dl <args>`; `out.write(str)` receives all output. Returns the exit code."""
    global _run_thread
    sink = _Sink(out)
    saved = sys.argv, sys.stdout, sys.stderr
    sys.argv = ["gallery-dl", *[str(a) for a in args]]
    sys.stdout = sys.stderr = sink
    # gallery-dl adds a root log handler and loads config on every main() call; reset so reruns don't stack up
    root = logging.getLogger()
    for h in root.handlers[:]:
        root.removeHandler(h)
    config.clear()
    _run_thread = threading.get_ident()
    try:
        code = gallery_dl.main()
    except (SystemExit, KeyboardInterrupt) as e:
        code = getattr(e, "code", 130)
    finally:
        _run_thread = None
        sys.argv, sys.stdout, sys.stderr = saved
    if isinstance(code, str):  # sys.exit("message")
        out.write(code.strip() + "\n")
        return 130 if "KeyboardInterrupt" in code else 1
    return int(code or 0)


def cancel():
    """Interrupt the running download, as Ctrl+C would. Takes effect once a blocking network read returns."""
    tid = _run_thread
    if tid is not None:
        ctypes.pythonapi.PyThreadState_SetAsyncExc(ctypes.c_ulong(tid), ctypes.py_object(KeyboardInterrupt))
