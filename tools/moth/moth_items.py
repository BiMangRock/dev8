"""나방 마녀의 알 그림과 토큰 그림 3장. 토큰은 다른 터렛 토큰의 테두리에 마녀 얼굴을 넣는다.

사용법: python3 -I tools/moth/moth_items.py 1.18.2/src/main/resources/assets/changmin_villager_turret/textures/item
"""
import pathlib
import sys

from PIL import Image

INK = {"o": "1c0f3a", "p": "382264", "P": "523488", "l": "9c5ee0", "L": "c79cff", "g": "e8bc50", "G": "ffe9a0", "w": "eef1f8", "W": "ffffff",
       "h": "a9b0c8", "H": "d2d8e6", "s": "f8e2d6", "S": "e0b8ac", "e": "e8a020", "r": "b0508c", "d": "b8986a", "D": "dcc296", "b": "2c1660"}
EGG = """
..G..........G..
.GDo........oDG.
..oGo.oooo.oGo..
...oGoHwwHoGo...
....oHwGGwHo....
.oo.oHwwwwHo.oo.
oDdoHbbssbbHodDo
oDbohwessewhobDo
odDohsssssshoDdo
.odohHsrrsHhodo.
.odDohpGGphoDdo.
..obDopPPpoDbo..
...odopPPpodo...
....ooPLLPoo....
.....opGGpo.....
......oooo......
""".split()
FACE = """
G........G
.G.wGGw.G.
..HwwwwH..
.HwwGGwwH.
.HbbssbbH.
.HwessewH.
.HssrrssH.
d.HssssH.d
DdPLGGLPdD
.dPPLLPPd.
""".split()


def paint(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != ".":
                image.putpixel((x + x0, y + y0), (*bytes.fromhex(INK[ink]), 255))


folder = pathlib.Path(sys.argv[1])
egg = Image.new("RGBA", (16, 16))
paint(egg, EGG, 0, 0)
egg.save(folder / "moth_witch_egg.png")
for grade in ("low", "mid", "high"):
    token = Image.open(folder / f"bee_point_token_{grade}.png").convert("RGBA")
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), (0x38, 0x22, 0x64, 255))
    paint(token, FACE, 3, 3)
    token.save(folder / f"moth_witch_point_token_{grade}.png")
