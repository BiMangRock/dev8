#!/usr/bin/env python3
"""너울 도안(bbmodel)을 게임 파일로 바꾸고, 알과 토큰 그림을 그립니다.

    python3 tools/tide/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
스킬의 입체 효과는 그림 파일 없이 코드(tide/client/TideShapes.java)에서 쌓습니다.
"""
import importlib.util
import shutil
import sys
import tempfile
from pathlib import Path

from PIL import Image

spec = importlib.util.spec_from_file_location('queen_bbmodel', Path(__file__).resolve().parent.parent / 'queen/queen_bbmodel.py')
queen = importlib.util.module_from_spec(spec)
spec.loader.exec_module(queen)

source, assets = Path(sys.argv[1]), Path(sys.argv[2])
with tempfile.TemporaryDirectory() as folder:
    for name, art in (('tide_anchor', 'tide'), ('tide_tentacle', 'tentacle')):
        for suffix in ('.bbmodel', '.png', '_glow.png'):
            shutil.copyfile(source / (art + suffix), Path(folder) / (name + suffix))
        queen.convert(Path(folder), assets, name)

# ── 알과 토큰: 붉은 갈색 머리, 산호 금관, 청록 눈 ──
INK = {'o': '1e0e10', 'h': '562a22', 'H': '77402e', 'k': '38191a', 'l': '98593c', 'c': 'f07a62', 'C': 'd04a4c', 'g': 'ffdc84', 'G': 'cc8c30',
       's': 'c8835c', 'S': 'a86446', 'e': '1fa893', 'E': 'a8f8dc', 'd': '1c0e18', 'm': '7c3030', 't': '24a896', 'T': '5fdcc0', 'n': '245262', 'N': '183a48'}
EGG = """
................
....c.oooo.c....
...ocgGggGgco...
...oCHgEEgHCo...
..ohHHlHHlHHho..
..ohHlHHHHlHho..
.ohHksssssskHho.
.ohksddssddskho.
.ohkseEssEeskho.
.ohksssssssskto.
.otkSssmmssSkto.
.oTtgSssssSgtTo.
..oTnggEEggnTo..
..oNnNnggnNnNo..
...ooNnnnnNoo...
.....oooooo.....""".split()
FACE = """
.cgGggGgc.
.CHgEEgHC.
hHHlHHlHHh
hHksssskHh
hksdssdskh
hksEssEskh
hksssssskh
tkSsmmsSkt
Tt.ssss.tT
..ngEEgn..""".split()


def hexa(c):
    return (*bytes.fromhex(c), 255)


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), hexa(INK[ink]))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'tide_anchor_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), hexa('12706f'))
    stamp(token, FACE, 3, 3)
    token.save(items / f'tide_anchor_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    (assets / f'models/item/tide_anchor_{item}.json').write_text('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "changmin_villager_turret:item/tide_anchor_%s"\n  }\n}\n' % item)
