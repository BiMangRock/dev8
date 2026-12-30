#!/usr/bin/env python3
"""여명 도안(bbmodel)을 게임 파일로 바꾸고, 알과 토큰 그림을 그립니다.

    python3 tools/dawn/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
스킬의 입체 효과는 그림 파일 없이 코드(dawn/client/DawnShapes.java)에서 쌓습니다.
"""
import importlib.util
import json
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
        shutil.copyfile(source / ('dawn_mage' + suffix), Path(folder) / ('dawn_mage' + suffix))
    queen.convert(Path(folder), assets, 'dawn_mage')

# 쓰러지는 동작은 끝 자세로 멈춰 있다가 흩어집니다. 짧으면 게임에서 다시 일어섭니다.
path = assets / 'animations/dawn_mage.animation.json'
data = json.loads(path.read_text())
data['animations']['death']['animation_length'] = 4.0
path.write_text(json.dumps(data, separators=(',', ':')))

# ── 알과 토큰: 가르마 탄 금발, 짙은 머리띠, 분홍 눈, 은빛 갑옷 ──
INK = {'o': '2a2038', 'h': 'e8b848', 'H': 'ffe48c', 'k': 'b8842c', 'n': '262c50', 's': 'fbe0cc', 'S': 'eabfa4', 'e': '7c2460', 'E': 'f07cb8',
       'w': 'ffffff', 'W': 'd4daea', 'g': 'ffd76e', 'G': 'dca444', 'y': 'fff6c8', 'm': 'c8706c', 'b': '2c3a78', 'B': '1e2858', 'c': 'ffa278'}
EGG = """
................
......oooo......
....oonnnnoo....
...onHHhHHhno...
..onHHhHhHHhno..
..oHHhssshHHho..
.oHHhsssssshHho.
.oHhsssssssshho.
.oHhseesseeshho.
.oHhsEesseEshho.
.oHhSssmmssShho.
.oHkoSsssSSokho.
..oWwWgyygWwWo..
..oWwWgyygWwWo..
...oobbggbboo...
.....oooooo.....""".split()
FACE = """
...nnnn...
.nHHhHHhn.
nHHhHHHHhn
HHhsssHHHh
HhsssssshH
HhseesseeH
HhsEesseEH
HhSsmmsShH
HkwSssSwkh
.kWgyygWk.""".split()


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), (*bytes.fromhex(INK[ink]), 255))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'dawn_mage_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), (0xc8, 0x5c, 0x58, 255))
    stamp(token, FACE, 3, 3)
    token.save(items / f'dawn_mage_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    (assets / f'models/item/dawn_mage_{item}.json').write_text('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "changmin_villager_turret:item/dawn_mage_%s"\n  }\n}\n' % item)
