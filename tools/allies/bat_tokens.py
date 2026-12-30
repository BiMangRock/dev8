"""황금 박쥐 토큰 그림 3장. 다른 터렛 토큰의 테두리에 박쥐 얼굴을 넣는다.

사용법: python3 -I tools/allies/bat_tokens.py 1.18.2/src/main/resources/assets/changmin_villager_turret/textures/item
"""
import pathlib
import sys

from PIL import Image

FACE = """
..oooooo..
.obbbbbbo.
obgbbbbgbo
obGgbbgGbo
obgGGGGgbo
obgrGGrgbo
obgGGGGgbo
obbgkkgbbo
.obbwwbbo.
..oooooo..
""".split()
INK = {"o": "2b1744", "b": "4a2a73", "g": "c98a1e", "G": "ffd75e", "r": "e0322b", "k": "5a3410", "w": "fff6d8"}

folder = pathlib.Path(sys.argv[1])
for tier in ("low", "mid", "high"):
    image = Image.open(folder / f"bee_point_token_{tier}.png").convert("RGBA")
    for y, row in enumerate(FACE):
        for x, ink in enumerate(row):
            if ink != ".":
                image.putpixel((x + 3, y + 3), (*bytes.fromhex(INK[ink]), 255))
    image.save(folder / f"golden_bat_point_token_{tier}.png")
