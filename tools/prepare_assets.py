"""
Prepares the app images from the immutable source pack (docs/foundation/source/characters):
- content/characters/<id>.png : the 2D study with its white background made transparent and trimmed.
- ios/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png and the Android launcher icons.

Run: python -I tools/prepare_assets.py   (needs Pillow)
"""
import os
import sys
from collections import deque

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "docs", "foundation", "source", "characters")
OUT = os.path.join(ROOT, "content", "characters")

# folder name in the pack -> id used by the apps
CHARACTERS = {
    "Barq": "barq", "Layla": "layla", "Saif": "saif", "Judhur": "judhur", "Lamah": "lamah",
    "Reesha": "reesha", "Uqdah": "uqdah", "Nabd": "nabd", "Wamdah": "wamdah", "Tayf": "tayf",
}

NIGHT = (31, 51, 80)
GOLD = (242, 179, 61)
SPARK = (255, 201, 77)


def make_transparent(im: Image.Image, tol: int = 28) -> Image.Image:
    """Flood-fills the near-white background from the borders and makes it transparent (keeps white inside the art)."""
    im = im.convert("RGBA")
    w, h = im.size
    px = im.load()
    seen = bytearray(w * h)
    q = deque()
    for x in range(w):
        q.append((x, 0)); q.append((x, h - 1))
    for y in range(h):
        q.append((0, y)); q.append((w - 1, y))

    def near_white(p):
        return p[0] > 255 - tol and p[1] > 255 - tol and p[2] > 255 - tol

    while q:
        x, y = q.popleft()
        i = y * w + x
        if seen[i]:
            continue
        seen[i] = 1
        if not near_white(px[x, y]):
            continue
        px[x, y] = (255, 255, 255, 0)
        if x > 0: q.append((x - 1, y))
        if x < w - 1: q.append((x + 1, y))
        if y > 0: q.append((x, y - 1))
        if y < h - 1: q.append((x, y + 1))
    # soften the cut edge a little
    alpha = im.split()[3].filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.6))
    im.putalpha(alpha)
    bbox = im.getbbox()
    return im.crop(bbox) if bbox else im


def fit(im: Image.Image, size: int) -> Image.Image:
    im = im.copy()
    im.thumbnail((size, size), Image.LANCZOS)
    return im


def icon(barq: Image.Image, size: int, pad: float = 0.14, round_bg: bool = False) -> Image.Image:
    bg = Image.new("RGBA", (size, size), NIGHT + (255,))
    d = ImageDraw.Draw(bg)
    # warm glow behind Barq
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    r = int(size * 0.40)
    gd.ellipse((size // 2 - r, size // 2 - r, size // 2 + r, size // 2 + r), fill=SPARK + (150,))
    glow = glow.filter(ImageFilter.GaussianBlur(size * 0.08))
    bg = Image.alpha_composite(bg, glow)
    inner = int(size * (1 - 2 * pad))
    b = fit(barq, inner)
    bg.alpha_composite(b, ((size - b.width) // 2, (size - b.height) // 2))
    if round_bg:
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
        bg.putalpha(mask)
    return bg


def main():
    os.makedirs(OUT, exist_ok=True)
    cut = {}
    for folder, cid in CHARACTERS.items():
        src = os.path.join(SRC, folder, "model_2d.png")
        im = make_transparent(Image.open(src))
        cut[cid] = im
        fit(im, 512).save(os.path.join(OUT, f"{cid}.png"), optimize=True)
        print("character", cid, im.size)

    # App icons come from the brand symbol: run tools/brand_icons.py


if __name__ == "__main__":
    sys.exit(main())
