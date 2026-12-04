"""Build-time helper: list tune scripts and print a short manifest.
Not part of the APK. Run with: python3 tools/list_scripts.py
"""
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "assets" / "scripts"
for path in sorted(root.glob("*.sh")):
    print(f"{path.name}\t{path.stat().st_size}")
