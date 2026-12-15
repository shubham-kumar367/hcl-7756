from pathlib import Path

base = Path(__file__).resolve().parent
parts = [
    (base / "sections" / "part1.html").read_text(encoding="utf-8"),
    (base / "sections" / "part2.html").read_text(encoding="utf-8"),
    (base / "sections" / "part3.html").read_text(encoding="utf-8"),
    (base / "sections" / "part4.html").read_text(encoding="utf-8"),
    (base / "sections" / "part5.html").read_text(encoding="utf-8"),
]

html = f"""<!doctype html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <title>MediDesk: Project Explained for Interviews</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
{"".join(parts)}
</body>
</html>
"""

out = base / "index.html"
out.write_text(html, encoding="utf-8")
print(f"Wrote {out} ({len(html)} bytes)")
