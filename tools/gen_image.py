"""توليد صور «ألعاب برق» بواجهة OpenAI للصور (محرك صور ChatGPT نفسه).

المفتاح يُقرأ من متغير البيئة OPENAI_API_KEY، أو من متغيرات المستخدم في ويندوز إن لم يكن في
البيئة الحالية. لا يُطبع المفتاح ولا يُكتب في أي ملف.

أمثلة:
  python -I tools/gen_image.py --out art/test.png --prompt "..."
  python -I tools/gen_image.py --out art/scale.png --ref docs/brand/refs/scene-balance.webp --prompt "..."
  python -I tools/gen_image.py --out art/pebble.png --transparent --size 1024x1024 --prompt "..."

--ref يُكرَّر حتى 16 صورة مرجعية (يُستعمل عندها مسار التعديل للحفاظ على الأسلوب والشخصيات).
"""

import argparse
import base64
import json
import mimetypes
import os
import pathlib
import sys
import urllib.error
import urllib.request

API = "https://api.openai.com/v1/images"
DEFAULT_MODEL = "gpt-image-2.5-sunburst"

# أسلوب ثابت يُلحق بكل وصف ليبقى الشكل موحّدًا مع الغلاف ودليل الهوية.
STYLE = (
    "Style: bright, warm 3D storybook illustration for children aged 5, soft rounded shapes, glossy "
    "clay-like characters with big friendly eyes, rich saturated colours (violet night sky, glowing "
    "spark yellow #FFC94D, lush greens, gold accents), soft cinematic light, clean readable shapes, "
    "no text, no letters, no logos, no watermark."
)


def api_key() -> str:
    key = os.environ.get("OPENAI_API_KEY", "").strip()
    if not key and sys.platform == "win32":
        try:
            import winreg

            with winreg.OpenKey(winreg.HKEY_CURRENT_USER, "Environment") as k:
                key = str(winreg.QueryValueEx(k, "OPENAI_API_KEY")[0]).strip()
        except OSError:
            key = ""
    if not key:
        sys.exit("لا يوجد مفتاح: اضبط OPENAI_API_KEY أولًا.")
    return key


def data_url(path: str) -> str:
    mime = mimetypes.guess_type(path)[0] or "image/png"
    return f"data:{mime};base64," + base64.b64encode(pathlib.Path(path).read_bytes()).decode()


def call(endpoint: str, body: dict) -> dict:
    req = urllib.request.Request(
        f"{API}/{endpoint}",
        data=json.dumps(body).encode(),
        headers={"Authorization": f"Bearer {api_key()}", "Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=600) as r:
            return json.load(r)
    except urllib.error.HTTPError as e:
        detail = e.read().decode(errors="replace")[:800]
        sys.exit(f"رفضت الواجهة الطلب ({e.code}): {detail}")


def main() -> None:
    ap = argparse.ArgumentParser(description="توليد صورة لألعاب برق")
    ap.add_argument("--prompt", required=True)
    ap.add_argument("--out", required=True, help="مسار الملف الناتج (.png أو .webp)")
    ap.add_argument("--ref", action="append", default=[], help="صورة مرجعية (حتى 16)")
    ap.add_argument("--model", default=os.environ.get("BARQ_IMAGE_MODEL", DEFAULT_MODEL))
    ap.add_argument("--size", default="1536x1024")
    ap.add_argument("--quality", default="high")
    ap.add_argument("--transparent", action="store_true", help="خلفية شفافة (عنصر منفصل)")
    ap.add_argument("--n", type=int, default=1)
    ap.add_argument("--no-style", action="store_true", help="لا تُلحق وصف الأسلوب الثابت")
    a = ap.parse_args()

    out = pathlib.Path(a.out)
    fmt = "webp" if out.suffix.lower() == ".webp" else "png"
    body = {
        "model": a.model,
        "prompt": a.prompt if a.no_style else f"{a.prompt}\n\n{STYLE}",
        "size": a.size,
        "quality": a.quality,
        "n": a.n,
        "output_format": fmt,
        "background": "transparent" if a.transparent else "auto",
    }
    if a.ref:
        if len(a.ref) > 16:
            sys.exit("الحد 16 صورة مرجعية.")
        body["images"] = [{"image_url": data_url(p)} for p in a.ref]
        res = call("edits", body)
    else:
        res = call("generations", body)

    out.parent.mkdir(parents=True, exist_ok=True)
    items = res.get("data") or []
    if not items:
        sys.exit("لم تُرجع الواجهة صورة.")
    for i, item in enumerate(items):
        target = out if i == 0 else out.with_name(f"{out.stem}-{i + 1}{out.suffix}")
        target.write_bytes(base64.b64decode(item["b64_json"]))
        print(f"حُفظت {target}")
    usage = res.get("usage")
    if usage:
        print("الاستهلاك:", json.dumps(usage))


if __name__ == "__main__":
    main()
