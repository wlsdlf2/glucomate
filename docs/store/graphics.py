"""Play 등록용 그림: 512 아이콘, 1024x500 그래픽 이미지. 실행: python docs/store/graphics.py"""

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "design/icon-drafts"))
import generate as g  # noqa: E402

OUT = Path(__file__).parent / "graphics"


def feature():
    """글자는 넣지 않는다: 언어 · 기기마다 잘리는 위치가 다르다"""
    canvas = g.Canvas(g.WALL)
    canvas.image = Image.new("RGB", (1024 * g.SS, 500 * g.SS), g.WALL)
    canvas.draw = g.ImageDraw.Draw(canvas.image)
    canvas.draw.rectangle((0, 370 * g.SS, 1024 * g.SS, 500 * g.SS), fill=g.FLOOR)
    canvas.place(340, (512, 280))
    canvas.mallang(happy=True, open_eyes=True)
    canvas.star((760, 140), 46, tilt=14)
    canvas.star((262, 196), 30, tilt=-10)
    return canvas.image.resize((1024, 500), Image.LANCZOS)


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    g.b_room().resize((512, 512), Image.LANCZOS).save(OUT / "play-icon-512.png")
    feature().save(OUT / "play-feature-1024x500.png")
