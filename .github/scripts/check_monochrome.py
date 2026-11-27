"""Reject non-neutral production palettes and gradients, even unused ones."""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[2] / "app/src/main"
errors = []
for path in sorted(root.rglob("*")):
    if path.suffix not in {".kt", ".xml"}:
        continue
    source = path.read_text()
    for match in re.finditer(r"0x([0-9a-fA-F]{8})|#([0-9a-fA-F]{6,8})\b", source):
        value = match[1] or match[2]
        value = value[-6:]
        if len({value[i:i + 2].lower() for i in (0, 2, 4)}) != 1:
            errors.append(f"{path.relative_to(root)}: non-neutral colour {match[0]}")
    if re.search(r"Brush\.(?:linear|radial|sweep)Gradient|<gradient\b", source):
        errors.append(f"{path.relative_to(root)}: gradient source")
print("\n".join(errors) if errors else "Monochrome production sources: PASS")
raise SystemExit(bool(errors))
