"""앱 아이콘 시안 (1024px). 말랑이 윤곽은 app/lib/core/widgets/mallang.dart, 색은 docs/design/tokens.json 그대로.
실행: python docs/design/icon-drafts/generate.py  (Pillow 필요)"""

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).parent
SIZE, SS = 1024, 4  # SS배로 그린 뒤 줄여 가장자리를 매끈하게

WHITE, LINE, INK, BLUSH, LEAF = "#FFFFFF", "#DCE6F5", "#1B2A4A", "#FFB3C7", "#3E9C7F"
PRIMARY, BG, WALL, FLOOR = "#2F6BED", "#E6F0FF", "#CFE2FF", "#A9C6F5"
STAR, STAR_LINE = "#FFC14D", "#B07A00"  # star · star-line 토큰


def cubic(p0, p1, p2, p3, n=60):
    for i in range(n + 1):
        t = i / n
        u = 1 - t
        yield tuple(u**3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t**3 * d for a, b, c, d in zip(p0, p1, p2, p3))


def quad(p0, p1, p2, n=40):
    for i in range(n + 1):
        t = i / n
        yield tuple((1 - t) ** 2 * a + 2 * (1 - t) * t * b + t * t * c for a, b, c in zip(p0, p1, p2))


BODY = [
    *cubic((112, 236), (108, 186), (136, 150), (175, 150)),
    *cubic((175, 150), (214, 150), (242, 186), (238, 236)),
    *cubic((238, 236), (238, 248), (220, 252), (175, 252)),
    *cubic((175, 252), (130, 252), (112, 248), (112, 236)),
]
LEAF_PATH = [*quad((175, 150), (179, 136), (191, 132)), *quad((191, 132), (189, 146), (175, 150))]


class Canvas:
    def __init__(self, background):
        self.image = Image.new("RGB", (SIZE * SS, SIZE * SS), background)
        self.draw = ImageDraw.Draw(self.image)

    def place(self, width, center):
        """말랑이 좌표계(몸 너비 ≈126, 가운데 (175, 192))를 아이콘 좌표로"""
        self.scale = width / 126
        self.center = center

    def at(self, p):
        return tuple((c + (v - o) * self.scale) * SS for v, o, c in zip(p, (175, 192), self.center))

    def stroke(self, points, color, width):
        pts = [self.at(p) for p in points]
        w = width * self.scale * SS
        self.draw.line(pts, fill=color, width=round(w), joint="curve")
        for x, y in (pts[0], pts[-1]):
            self.draw.ellipse((x - w / 2, y - w / 2, x + w / 2, y + w / 2), fill=color)

    def oval(self, center, w, h, color):
        (x0, y0), (x1, y1) = self.at((center[0] - w / 2, center[1] - h / 2)), self.at((center[0] + w / 2, center[1] + h / 2))
        self.draw.ellipse((x0, y0, x1, y1), fill=color)

    def mallang(self, happy=False, outline=True, open_eyes=False):
        """happy: 활짝 웃는 입. open_eyes면 눈은 평소 눈 그대로"""
        self.draw.polygon([self.at(p) for p in BODY], fill=WHITE)
        if outline:
            self.stroke(BODY, LINE, 2.4)
        self.draw.polygon([self.at(p) for p in LEAF_PATH], fill=LEAF)
        for x in (140, 210):
            self.oval((x, 220), 18, 10, BLUSH)
        if happy and not open_eyes:
            self.stroke(list(quad((149, 207), (156, 198), (163, 207))), INK, 4)
            self.stroke(list(quad((187, 207), (194, 198), (201, 207))), INK, 4)
        else:
            for x in (156, 194):
                self.oval((x, 206), 12, 14, INK)
                self.oval((x + 2, 204), 4, 4, WHITE)
        if happy:
            self.draw.polygon([self.at(p) for p in quad((166, 216), (175, 229), (184, 216))], fill=INK)
        else:
            self.stroke(list(quad((168, 218), (175, 225), (182, 218))), INK, 3.6)

    def star(self, center, radius, tilt=0):
        pts = []
        for i in range(10):
            r = radius if i % 2 == 0 else radius * 0.52
            a = math.radians(-90 + tilt + i * 36)
            pts.append(((center[0] + r * math.cos(a)) * SS, (center[1] + r * math.sin(a)) * SS))
        self.draw.polygon(pts, fill=STAR)
        self.draw.line(pts + pts[:2], fill=STAR_LINE, width=round(radius * 0.11 * SS), joint="curve")

    def done(self):
        return self.image.resize((SIZE, SIZE), Image.LANCZOS)


def a_blue():
    c = Canvas(PRIMARY)
    c.place(660, (512, 540))
    c.mallang(outline=False)
    return c.done()


def b_room():
    c = Canvas(WALL)
    c.draw.rectangle((0, 690 * SS, SIZE * SS, SIZE * SS), fill=FLOOR)
    c.place(640, (512, 535))
    c.mallang(happy=True, open_eyes=True)
    return c.done()


def c_star():
    c = Canvas(BG)
    c.place(610, (490, 570))
    c.mallang()
    c.star((752, 292), 112, tilt=14)
    return c.done()


def d_face():
    c = Canvas(PRIMARY)
    c.place(900, (512, 560))
    c.mallang(outline=False)
    return c.done()


def rounded(icon, size):
    mask = Image.new("L", (size * SS, size * SS), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size * SS - 1, size * SS - 1), radius=size * SS * 0.23, fill=255)
    return icon.resize((size, size), Image.LANCZOS), mask.resize((size, size), Image.LANCZOS)


def main():
    icons = {"a-blue": a_blue(), "b-room": b_room(), "c-star": c_star(), "d-face": d_face()}
    sheet = Image.new("RGB", (1560, 640), "#8A93A6")
    label = ImageDraw.Draw(sheet)
    font = ImageFont.load_default(size=40)
    for i, (name, icon) in enumerate(icons.items()):
        icon.save(OUT / f"{name}.png")
        x = 40 + i * 380
        label.text((x, 30), name[0].upper(), fill=WHITE, font=font)
        for size, pos in ((340, (x, 90)), (144, (x, 460)), (72, (x + 190, 500))):
            image, mask = rounded(icon, size)
            sheet.paste(image, pos, mask)
    sheet.save(OUT / "preview.png")


if __name__ == "__main__":
    main()
