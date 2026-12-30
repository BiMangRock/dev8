#!/usr/bin/env python3
"""구름학 도안(bbmodel)을 게임 파일로 바꾸고, 잔상과 깃털 입자, 알과 토큰 그림을 그립니다.

    python3 tools/crane/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
스킬의 입체 효과는 그림 파일 없이 코드(crane/client/CraneShapes.java)에서 쌓습니다.
"""
import importlib.util
import math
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
    for name in ('cloud_crane', 'great_crane'):
        for suffix in ('.bbmodel', '.png', '_glow.png'):
            shutil.copyfile(source / (name + suffix), Path(folder) / (name + suffix))
        queen.convert(Path(folder), assets, name)


def hexa(c, a=255):
    return (*bytes.fromhex(c.lstrip('#')), a) if c else (0, 0, 0, 0)


def paint(path, w, h, colour):
    image = Image.new('RGBA', (w, h))
    for y in range(h):
        for x in range(w):
            image.putpixel((x, y), hexa(colour(x, y)))
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


# ── 잔상: 몸 그림을 옥빛 하나로 ──
body = Image.open(source / 'cloud_crane.png').convert('RGBA')
ghost = Image.new('RGBA', body.size)
for y in range(body.height):
    for x in range(body.width):
        r, g, b, a = body.getpixel((x, y))
        k = 0.45 + 0.55 * (0.3 * r + 0.59 * g + 0.11 * b) / 255
        ghost.putpixel((x, y), (int(168 * k), int(240 * k), int(228 * k), a))
(assets / 'textures/entity/crane').mkdir(parents=True, exist_ok=True)
ghost.save(assets / 'textures/entity/crane/ghost.png')


# ── 깃털 입자 ──
def plume(a, b, tip, shaft):
    def colour(x, y):
        if y < 1 or y > 14:
            return None
        d, w = abs(x - 7.5), 3.4 * math.sin(math.pi * ((y - .5) / 14) ** .7)
        return shaft if d < .6 else None if d >= w or y % 5 == 3 and x > 8 else tip if y < 5 else a if x < 8 else b
    return colour


for name, colours in (('white', ('#ffffff', '#d0d9e8', '#384870', '#c8f4ea')), ('lilac', ('#f8f4ff', '#beb0ec', '#6c5aac', '#ffe8a4')), ('navy', ('#48608c', '#384870', '#243050', '#8ca4c8'))):
    paint(assets / f'textures/particle/crane_feather_{name}.png', 16, 16, plume(*colours))
    (assets / f'particles/crane_feather_{name}.json').write_text('{\n  "textures": [\n    "changmin_villager_turret:crane_feather_%s"\n  ]\n}\n' % name)

# ── 알과 토큰: 짙은 청록 머리, 금관, 옥 귀걸이 ──
INK = {'o': '171430', 'h': '1f3f50', 'H': '35606c', 'k': '142c3a', 'r': 'e8485a', 's': 'f8dcc8', 'S': 'e6bca4', 'e': '2c8c88', 'E': '80dcd0', 'n': '384870',
       'N': '243050', 'w': 'ffffff', 'W': 'd0d9e8', 'g': 'ffd76e', 'G': 'dca444', 'l': 'beb0ec', 'm': 'c07468'}
EGG = """
................
......oooo......
....ooHrrHoo....
...oHHhHHhHHo...
..owHhHHHHhHwo..
..ownHhhhhHnwo..
.oHnhssssssnhHo.
.oHhhsksskshhHo.
.oHhseEssEeshHo.
.oHhsssssssshHo.
.oEhSssmmssShEo.
.oghlSssssSlhgo.
..owwlgEEglwwo..
..oWnwwggwwnWo..
...ooWnwwnWoo...
.....oooooo.....""".split()
FACE = """
...HrrH...
.wHHhHHHw.
.nHhHHhHn.
.HhhsshhH.
HhssssssHh
HhksssskhH
HheEssEehH
EhssssssHE
g.SsmmsS.g
...lggl...""".split()


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), hexa(INK[ink]))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'cloud_crane_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), hexa('4c4a86'))
    stamp(token, FACE, 3, 3)
    token.save(items / f'cloud_crane_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    (assets / f'models/item/cloud_crane_{item}.json').write_text('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "changmin_villager_turret:item/cloud_crane_%s"\n  }\n}\n' % item)
