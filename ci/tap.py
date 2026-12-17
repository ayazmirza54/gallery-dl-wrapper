"""Print the centre "x y" of the UI element whose text or content-desc equals argv[2] (uiautomator dump in argv[1])."""
import re
import sys
import xml.etree.ElementTree as ET

want = sys.argv[2]
hits = [n for n in ET.parse(sys.argv[1]).iter("node") if want in (n.get("text"), n.get("content-desc"))]
if not hits:
    sys.exit(f"no element {want!r}")
x1, y1, x2, y2 = map(int, re.findall(r"\d+", hits[-1].get("bounds")))
print((x1 + x2) // 2, (y1 + y2) // 2)
