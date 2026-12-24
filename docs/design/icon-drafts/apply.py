"""고른 아이콘(B)을 Android · iOS 파일로 만든다. 실행: python docs/design/icon-drafts/apply.py"""

import json
from pathlib import Path

from PIL import Image

import generate as g

ROOT = Path(__file__).resolve().parents[3]
RES = ROOT / "app/android/app/src/main/res"
IOS = ROOT / "app/ios/Runner/Assets.xcassets/AppIcon.appiconset"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
FLOOR_Y = 690  # b_room의 바닥선


def adaptive_layers():
    """적응형 아이콘은 108dp 중 가운데 72dp만 보인다: 시안(1024)을 72dp에 맞추고 바깥은 배경을 늘린다"""
    full, pad = g.SIZE * 3 // 2, g.SIZE // 4
    background = Image.new("RGB", (full, full), g.WALL)
    background.paste(g.FLOOR, (0, pad + FLOOR_Y, full, full))

    canvas = g.Canvas(g.WALL)
    canvas.image = Image.new("RGBA", (full * g.SS, full * g.SS), (0, 0, 0, 0))
    canvas.draw = g.ImageDraw.Draw(canvas.image)
    canvas.place(640, (512 + pad, 535 + pad))
    canvas.mallang(happy=True, open_eyes=True)
    return background, canvas.image.resize((full, full), Image.LANCZOS)


def android(icon):
    background, foreground = adaptive_layers()
    for density, scale in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(exist_ok=True)
        side = round(48 * scale)
        icon.resize((side, side), Image.LANCZOS).save(folder / "ic_launcher.png")
        layer = round(108 * scale)
        background.resize((layer, layer), Image.LANCZOS).save(folder / "ic_launcher_background.png")
        foreground.resize((layer, layer), Image.LANCZOS).save(folder / "ic_launcher_foreground.png")
    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(exist_ok=True)
    (anydpi / "ic_launcher.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- docs/design/icon-drafts/apply.py가 만든다 -->\n"
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@mipmap/ic_launcher_background" />\n'
        '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
        "</adaptive-icon>\n",
        encoding="utf-8",
        newline="\n",
    )


def ios(icon):
    for entry in json.loads((IOS / "Contents.json").read_text(encoding="utf-8"))["images"]:
        side = round(float(entry["size"].split("x")[0]) * int(entry["scale"].rstrip("x")))
        icon.resize((side, side), Image.LANCZOS).save(IOS / entry["filename"])


if __name__ == "__main__":
    chosen = g.b_room()
    android(chosen)
    ios(chosen)
