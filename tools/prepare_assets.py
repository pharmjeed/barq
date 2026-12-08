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

    barq = cut["barq"]
    # iOS app icon: a single 1024 image, no transparency (App Store rule)
    ios_dir = os.path.join(ROOT, "ios", "Resources", "Assets.xcassets", "AppIcon.appiconset")
    os.makedirs(ios_dir, exist_ok=True)
    icon(barq, 1024).convert("RGB").save(os.path.join(ios_dir, "icon-1024.png"), optimize=True)

    # Android launcher icons (legacy square + round) for every density
    dens = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    res = os.path.join(ROOT, "android", "app", "src", "main", "res")
    for name, px in dens.items():
        d = os.path.join(res, f"mipmap-{name}")
        os.makedirs(d, exist_ok=True)
        icon(barq, px * 4).resize((px, px), Image.LANCZOS).save(os.path.join(d, "ic_launcher.png"))
        icon(barq, px * 4, round_bg=True).resize((px, px), Image.LANCZOS).save(os.path.join(d, "ic_launcher_round.png"))
    # adaptive icon foreground (108dp canvas, art inside the 72dp safe zone)
    for name, px in dens.items():
        d = os.path.join(res, f"mipmap-{name}")
        size = int(px * 108 / 48)
        fg = Image.new("RGBA", (size * 4, size * 4), (0, 0, 0, 0))
        b = fit(barq, int(size * 4 * 0.58))
        fg.alpha_composite(b, ((fg.width - b.width) // 2, (fg.height - b.height) // 2))
        fg.resize((size, size), Image.LANCZOS).save(os.path.join(d, "ic_launcher_foreground.png"))
    print("icons written")


if __name__ == "__main__":
    sys.exit(main())
