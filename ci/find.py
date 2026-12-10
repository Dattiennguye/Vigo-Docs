"""In toạ độ tâm của phần tử giao diện có text / content-desc khớp (ưu tiên khớp chính xác)."""
import re, sys, xml.etree.ElementTree as ET
path = sys.argv[1]
wants = [w.strip().lower() for w in sys.argv[2].split('|') if w.strip()]
nth = int(sys.argv[3]) if len(sys.argv) > 3 else 0
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(1)
exact, part = [], []
for n in root.iter('node'):
    for attr in ('text', 'content-desc'):
        v = (n.get(attr) or '').strip().lower()
        if not v:
            continue
        m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', n.get('bounds', ''))
        if not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        c = ((x1 + x2) // 2, (y1 + y2) // 2)
        if v in wants:
            exact.append(c)
        elif any(w in v for w in wants):
            part.append(c)
res = exact or part
if len(res) <= nth:
    sys.exit(1)
print(*res[nth])
