#!/usr/bin/env python3
"""설야 도안(bbmodel)을 게임 파일로 바꾸고, 알과 토큰 그림을 그립니다.

    python3 tools/seolya/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
구름, 눈, 빙판은 그림 파일 없이 코드(seolya/client/SeolyaShapes.java)에서 쌓습니다.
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

# 도안 이름: 게임에서 쓰는 이름
MODELS = {'seolya': 'seolya', 'ice_hand': 'seolya_hand', 'ice_bud': 'seolya_bud', 'ice_parts': 'seolya_parts'}

source, assets = Path(sys.argv[1]), Path(sys.argv[2])
with tempfile.TemporaryDirectory() as folder:
    for drawn, name in MODELS.items():
        for suffix in ('.bbmodel', '.png', '_glow.png'):
            shutil.copyfile(source / (drawn + suffix), Path(folder) / (name + suffix))
        queen.convert(Path(folder), assets, name)

# 쓰러지는 동작은 끝 자세로 멈춰 있다가 부서집니다. 짧으면 게임에서 다시 일어섭니다.
path = assets / 'animations/seolya.animation.json'
data = json.loads(path.read_text())
data['animations']['death']['animation_length'] = 6.0
path.write_text(json.dumps(data, separators=(',', ':')))

# ── 알과 토큰: 양쪽으로 뻗은 남빛 뿔 투구, 이마의 얼음 보석, 흰 머리, 창백한 얼굴 ──
INK = {'o': '0c1434', 'n': '1c2c64', 'N': '30508e', 'b': '5484c4', 'c': '78c2ea', 'C': 'b6e6fa', 'w': 'ffffff', 'W': 'd4e2f8',
       's': 'e6ecfa', 'S': 'b8c4e4', 'm': '5c70a8'}
EGG = """
................
......oooo......
....oonNNnoo....
...onNNccNNno...
..onNNnCCnNNno..
.obNNnnCCnnNNbo.
.ocbNnnccnnNbco.
.oCcnnnnnnnncCo.
.oWonnSnnSnnoWo.
.oWwonssssnowWo.
.owWwosssSowWwo.
.oWwWoSmmSoWwWo.
..oWwnbCCbnwWo..
..oNbnNbbNnbNo..
...ooNnbbnNoo...
.....oooooo.....""".split()
FACE = """
b........b
Cb......bC
cNb.cc.bNc
.NNnCCnNN.
..nNccNn..
.wnnnnnnw.
.wonssnow.
.WwssssWw.
.wWsmmsWw.
.WnbCCbnW.""".split()


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), (*bytes.fromhex(INK[ink]), 255))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'seolya_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), (0x8c, 0xb0, 0xe0, 255))
    stamp(token, FACE, 3, 3)
    token.save(items / f'seolya_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    (assets / f'models/item/seolya_{item}.json').write_text('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "changmin_villager_turret:item/seolya_%s"\n  }\n}\n' % item)
