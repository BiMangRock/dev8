#!/usr/bin/env python3
"""적월 도안(bbmodel)을 게임 파일로 바꾸고, 잔상과 알과 토큰 그림을 그립니다.

    python3 tools/bloodmoon/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
스킬의 입체 효과는 그림 파일 없이 코드(bloodmoon/client/BloodEffects.java)에서 쌓습니다.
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
    for suffix in ('.bbmodel', '.png', '_glow.png'):
        shutil.copyfile(source / ('jeokwol' + suffix), Path(folder) / ('blood_moon' + suffix))
    queen.convert(Path(folder), assets, 'blood_moon')

# ── 잔상: 몸 그림을 붉은빛 하나로 ──
body = Image.open(source / 'jeokwol.png').convert('RGBA')
ghost = Image.new('RGBA', body.size)
for y in range(body.height):
    for x in range(body.width):
        r, g, b, a = body.getpixel((x, y))
        k = 0.45 + 0.55 * (0.3 * r + 0.59 * g + 0.11 * b) / 255
        ghost.putpixel((x, y), (int(255 * k), int(84 * k), int(56 * k), a))
(assets / 'textures/entity/bloodmoon').mkdir(parents=True, exist_ok=True)
ghost.save(assets / 'textures/entity/bloodmoon/ghost.png')

# ── 알과 토큰: 뿔 달린 검은 투구, 타오르는 눈, 뒤에 뜬 붉은 달 ──
INK = {'o': '1a0c1c', 'k': '2a1a34', 'K': '3c2c4c', 'l': '5a4668', 'm': 'd8202c', 'M': 'ff4a38', 'd': '8a1226', 'h': 'd8ccb8', 'H': 'f4ecd8',
       'e': 'ffb43c', 'E': 'fff0b8', 'r': 'ff6a1e'}
EGG = """
................
......oooo......
....ooMMMMoo....
...oMMmmmmmMo...
..oMmmmmmmmmdo..
..oHmmmmmmmmHo..
.oMhhmkkkkmhhdo.
.omdhkKllKkhddo.
.omdkKKllKKkddo.
.odkKeEKKEeKkdo.
.odkKKrKKrKKkdo.
.oodkKKkkKKkdoo.
..oddkrEErkddo..
..ooddkrrkddoo..
....ooddddoo....
......oooo......""".split()
FACE = """
...MMMM...
.HMmmmmMH.
.hhmkkmhh.
dhhkllkhhd
ddkKllKkdd
dkeEKKEekd
dkKrKKrKkd
.dkKkkKkd.
.ddrEErdd.
...drrd...""".split()


def hexa(c):
    return (*bytes.fromhex(c), 255)


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        assert len(row) == len(rows[0]), row
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), hexa(INK[ink]))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'blood_moon_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), hexa('4a2038'))
    stamp(token, FACE, 3, 3)
    token.save(items / f'blood_moon_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    (assets / f'models/item/blood_moon_{item}.json').write_text('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "changmin_villager_turret:item/blood_moon_%s"\n  }\n}\n' % item)
