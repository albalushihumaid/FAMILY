#!/usr/bin/env python3
"""Normalize game cover images before packaging.

For every PNG/JPG under app/src/main/assets/covers/:
- convert to RGB
- center-crop to 4:3
- resize to 640x480
- save back as PNG (optimized)
This avoids oversized or oddly-shaped covers bloating the APK.
"""
import sys
from pathlib import Path

def main() -> int:
    try:
        from PIL import Image
    except ImportError:
        print("Pillow not available, skipping cover normalization")
        return 0
    covers_dir = Path("app/src/main/assets/covers")
    if not covers_dir.is_dir():
        print(f"No covers dir at {covers_dir}, skipping")
        return 0
    target_w, target_h = 640, 480
    changed = 0
    for path in sorted(covers_dir.iterdir()):
        if path.suffix.lower() not in {".png", ".jpg", ".jpeg", ".webp"}:
            continue
        try:
            with Image.open(path) as im:
                im = im.convert("RGB")
                w, h = im.size
                target_ratio = 4 / 3
                ratio = w / h
                if ratio > target_ratio:
                    new_w = int(h * target_ratio)
                    left = (w - new_w) // 2
                    im = im.crop((left, 0, left + new_w, h))
                elif ratio < target_ratio:
                    new_h = int(w / target_ratio)
                    top = (h - new_h) // 2
                    im = im.crop((0, top, w, top + new_h))
                im = im.resize((target_w, target_h), Image.LANCZOS)
                out = path.with_suffix(".png")
                im.save(out, "PNG", optimize=True)
                if out != path and path.exists():
                    path.unlink()
                changed += 1
                print(f"normalized {path.name} -> {out.name} (640x480)")
        except Exception as exc:
            print(f"WARNING: failed to normalize {path}: {exc}", file=sys.stderr)
    print(f"Done. Normalized {changed} cover(s).")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
