"""황금 여왕의 알 그림과 토큰 그림 3장. 토큰은 다른 터렛 토큰의 테두리에 여왕 얼굴을 넣는다.

사용법: python3 -I tools/queen/queen_items.py 1.18.2/src/main/resources/assets/changmin_villager_turret/textures/item
"""
import pathlib
import sys

from PIL import Image

INK = {"o": "2a1c10", "g": "f7cf58", "G": "fff0b0", "d": "b9791c", "n": "1e2a5c", "N": "33438c", "s": "f6cfae", "S": "dda37f",
       "h": "3a2418", "H": "5d3a24", "e": "2f6fd0", "r": "c8303c", "w": "fffaf0", "p": "ef9f94"}
EGG = """
....o..oo..o....
...ogo.oo.ogo...
...oggoggoggo...
...ogGgrrgGgo...
..ohdggggggdho..
..hHHhhhhhhHHh..
.ohHssssssssHho.
.ohHsoossoosHho.
.ohHsewsswesHho.
.ohgsssSSsssgho.
.oghspsrrspshgo.
..ohHssssssHho..
..oHoGSssSGoHo..
.onNGGgrrgGGNno.
.onNNgGggGgNNno.
..oooooooooooo..
""".split()
FACE = """
.g..gg..g.
.gGgrrgGg.
.dggggggd.
hHhhhhhhHh
hHssssssHh
hssoSSossh
hsseSSessh
hHssssssHh
.hpsrrsph.
..gGggGg..
""".split()


def paint(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != ".":
                image.putpixel((x + x0, y + y0), (*bytes.fromhex(INK[ink]), 255))


folder = pathlib.Path(sys.argv[1])
egg = Image.new("RGBA", (16, 16))
paint(egg, EGG, 0, 0)
egg.save(folder / "golden_queen_egg.png")
for grade in ("low", "mid", "high"):
    token = Image.open(folder / f"bee_point_token_{grade}.png").convert("RGBA")
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), (0x1E, 0x2A, 0x5C, 255))
    paint(token, FACE, 3, 3)
    token.save(folder / f"golden_queen_point_token_{grade}.png")
