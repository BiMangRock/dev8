#!/usr/bin/env python3
"""바우 도안(bbmodel)을 게임 파일로 바꾸고, 알과 토큰 그림을 그립니다.

    python3 tools/rock/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
작은 돌 조각과 먼지는 그림 파일 없이 코드(rock/client/RockEffects.java)에서 쌓습니다.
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

# 도안 이름 → 게임 이름
MODELS = {'bau': 'rock_kid', 'cairn': 'rock_cairn', 'cairn_fx': 'rock_cairn_fx', 'rock': 'rock_stone', 'boulder': 'rock_boulder',
          'upheaval': 'rock_upheaval', 'ridge': 'rock_ridge', 'stone_wave': 'rock_wave'}

source, assets = Path(sys.argv[1]), Path(sys.argv[2])
with tempfile.TemporaryDirectory() as folder:
    for old, new in MODELS.items():
        for suffix in ('.bbmodel', '.png', '_glow.png'):
            shutil.copyfile(source / (old + suffix), Path(folder) / (new + suffix))
        queen.convert(Path(folder), assets, new)


def hexa(c, a=255):
    return (*bytes.fromhex(c), a)


# ── 알과 토큰: 주황 머리, 옥빛 띠, 돌 뿔, 주황 목도리 ──
INK = {'o': '3a1a18', 'h': 'a8401e', 'H': 'd8683a', 'k': '7c2c1a', 't': '2aa39a', 'T': '1c7c78', 'c': 'f4ead8', 'r': '9c8070', 'R': 'd6ba9a', 'a': 'ffc850',
       's': 'ffdab6', 'S': 'f0b48c', 'L': '44201e', 'e': '14747a', 'E': '92ecd0', 'm': 'cc7a68', 'f': 'dc6034', 'F': 'b04424'}
EGG = """
.......R........
......oao.......
...ooRRaRRoo....
..oHRrraarrHo...
..oTttctttcTTo..
.ohHHhHHhHHhHo..
.oHhkhHhhkhhHho.
.ohkssssssskkho.
.oHhLLssssLLhHo.
.ohkeEssssEekho.
.oHhSssssssShHo.
.oHhssSmmSsshHo.
..ofFffffffFfo..
..orRfFFFFfRro..
...orrRffRrro...
.....oooooo.....""".split()
FACE = """
...RraR...
.HrRaaRrH.
TtctttcttT
hHhHHhHhHh
HhkssssshH
HLLssssLLh
hkeEssEekH
HhsssssshH
.HsSmmSsh.
..fFffFf..""".split()


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), hexa(INK[ink]))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'rock_kid_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), hexa('5e463c'))
    stamp(token, FACE, 3, 3)
    token.save(items / f'rock_kid_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    model = {'parent': 'item/generated', 'textures': {'layer0': f'changmin_villager_turret:item/rock_kid_{item}'}}
    (assets / f'models/item/rock_kid_{item}.json').write_text(json.dumps(model, indent=2) + '\n')
