"""App icons from the brand symbol (docs/brand/assets/Barq-App-Icon.svg): the bolt with the play triangle,
spark yellow on navy. Writes the iOS 1024 icon and the Android launcher icons. Run: python -I tools/brand_icons.py
"""
import os
import re

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NAVY, SPARK = (0x1F, 0x33, 0x50), (0xFF, 0xC9, 0x4D)
# the symbol path of the brand guide, drawn in a 64 x 64 box (outer bolt, then the play triangle as a hole)
SYMBOL = ("M 40.5 3.4 C 42.3 1.5 44.8 3.2 44.0 5.7 L 38.7 21.3 L 53.8 21.3 C 57.8 21.3 59.2 24.5 56.4 27.6 "
          "L 23.1 60.9 C 21.1 62.9 18.5 61.3 19.3 58.8 L 25.1 41.9 L 10.3 41.9 C 6.7 41.9 5.0 38.5 7.9 35.5 Z "
          "M 27.1 26.4 Q 27.1 25.3 28.2 25.9 L 37.1 30.9 Q 38.4 31.7 37.1 32.5 L 28.2 37.5 Q 27.1 38.2 27.1 36.8 Z")


def subpaths(d: str):
    """Flattens M/L/C/Q/Z path data into polygons (lists of points)."""
    tok = re.findall(r"[MLCQZ]|-?\d+\.?\d*", d)
    out, cur, i, pos = [], [], 0, (0.0, 0.0)

    def num():
        nonlocal i
        v = float(tok[i]); i += 1
        return v

    while i < len(tok):
        c = tok[i]; i += 1
        if c == "M":
            pos = (num(), num()); cur = [pos]
        elif c == "L":
            pos = (num(), num()); cur.append(pos)
        elif c == "C":
            p1, p2, p3 = (num(), num()), (num(), num()), (num(), num())
            for k in range(1, 25):
                t = k / 24; u = 1 - t
                cur.append(tuple(u**3 * pos[a] + 3 * u * u * t * p1[a] + 3 * u * t * t * p2[a] + t**3 * p3[a] for a in (0, 1)))
            pos = p3
        elif c == "Q":
            p1, p2 = (num(), num()), (num(), num())
            for k in range(1, 17):
                t = k / 16; u = 1 - t
                cur.append(tuple(u * u * pos[a] + 2 * u * t * p1[a] + t * t * p2[a] for a in (0, 1)))
            pos = p2
        elif c == "Z":
            out.append(cur); cur = []
    return out


def render(size: int, symbol: float, bg, round_bg: bool = False, transparent: bool = False) -> Image.Image:
    """Square image of `size` px with the symbol `symbol` (fraction of the side) centred."""
    s = size * 4                                   # supersampling
    im = Image.new("RGBA", (s, s), (0, 0, 0, 0) if (transparent or round_bg) else bg + (255,))
    dr = ImageDraw.Draw(im)
    if round_bg:
        dr.ellipse([0, 0, s - 1, s - 1], fill=bg + (255,))
    k = s * symbol / 64.0
    off = (s - 64 * k) / 2
    outer, hole = subpaths(SYMBOL)
    mask = Image.new("L", (s, s), 0)
    md = ImageDraw.Draw(mask)
    md.polygon([(off + x * k, off + y * k) for x, y in outer], fill=255)
    md.polygon([(off + x * k, off + y * k) for x, y in hole], fill=0)
    im.paste(Image.new("RGBA", (s, s), SPARK + (255,)), (0, 0), mask)
    return im.resize((size, size), Image.LANCZOS)


def main() -> None:
    ios = os.path.join(ROOT, "ios", "Resources", "Assets.xcassets", "AppIcon.appiconset", "icon-1024.png")
    render(1024, 64 / 88, NAVY).convert("RGB").save(ios, optimize=True)      # no alpha (App Store rule)
    res = os.path.join(ROOT, "android", "app", "src", "main", "res")
    for name, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        d = os.path.join(res, f"mipmap-{name}")
        os.makedirs(d, exist_ok=True)
        render(px, 64 / 88, NAVY).save(os.path.join(d, "ic_launcher.png"))
        render(px, 0.62, NAVY, round_bg=True).save(os.path.join(d, "ic_launcher_round.png"))
        # adaptive foreground: 108dp canvas, the symbol inside the 66dp safe zone
        render(px * 108 // 48, 0.5, NAVY, transparent=True).save(os.path.join(d, "ic_launcher_foreground.png"))
    print("brand icons written")


if __name__ == "__main__":
    main()
