#!/usr/bin/env python3
"""프리즘 마법사 도안(bbmodel)을 게임 파일로 바꾸고, 빛의 결과 알, 토큰 그림을 그립니다.

    python3 tools/prism/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
스킬의 입체 효과는 그림 파일 없이 코드(prism/client/PrismInk.java)에서 그립니다.
"""
import copy
import importlib.util
import json
import random
import shutil
import sys
import tempfile
from pathlib import Path

from PIL import Image

spec = importlib.util.spec_from_file_location('queen_bbmodel', Path(__file__).resolve().parent.parent / 'queen/queen_bbmodel.py')
queen = importlib.util.module_from_spec(spec)
spec.loader.exec_module(queen)

source, assets = Path(sys.argv[1]), Path(sys.argv[2])


# ── 동작 다듬기: 게임에서는 도안의 동작을 잘라 쓰거나 늦춰 씁니다 ──
def shifted(animation, name, start, length):
    """start초부터 쓰고 길이는 length초. start가 음수면 첫 자세로 그만큼 기다립니다."""
    out = copy.deepcopy(animation)
    out['name'], out['length'] = name, length
    for bone in out['animators'].values():
        channels = {}
        for key in bone['keyframes']:
            channels.setdefault(key['channel'], []).append(key)
        bone['keyframes'] = []
        for keys in channels.values():
            keys.sort(key=lambda key: key['time'])
            first = copy.deepcopy(keys[0])
            for a, b in zip(keys, keys[1:]):
                if a['time'] <= start < b['time']:
                    k = (start - a['time']) / (b['time'] - a['time'])
                    p, q = a['data_points'][0], b['data_points'][0]
                    first['data_points'][0].update({c: float(p[c]) + (float(q[c]) - float(p[c])) * k for c in 'xyz'})
            first['time'] = start
            kept = [first] + [key for key in keys if key['time'] > start + 0.001]
            for key in kept:
                key['time'] = max(0.0, key['time'] - start)
            if start < 0:
                hold = copy.deepcopy(first)
                hold['time'] = -start
                kept.insert(1, hold)
            bone['keyframes'] += kept
    return out


with tempfile.TemporaryDirectory() as folder:
    folder = Path(folder)
    for name in ('prism_mage', 'prism'):
        for suffix in ('.bbmodel', '.png', '_glow.png'):
            shutil.copyfile(source / (name + suffix), folder / (name + suffix))
    path = folder / 'prism_mage.bbmodel'
    model = json.loads(path.read_text())
    moves = {move['name']: move for move in model['animations']}
    moves['rays'] = shifted(moves.pop('combo'), 'rays', 2.95, 2.45)
    moves['gaze'] = shifted(moves.pop('fall'), 'gaze', -0.35, 4.95)
    moves['burst'] = shifted(moves['flash'], 'burst', 0.5, 1.3)
    model['animations'] = list(moves.values())
    path.write_text(json.dumps(model))
    for name in ('prism_mage', 'prism'):
        queen.convert(folder, assets, name)


def hexa(c, a=255):
    return (*bytes.fromhex(c.lstrip('#')), a)


# ── 빛의 결: 색마다 16줄, 줄마다 앞으로 흐르는 도트 128칸 ──
RAINBOW = ('ff6a7a', 'ffa24c', 'ffe45c', '7cf08c', '5cc8ff', 'b48cff', 'bff0ff', 'ffffff')
dice = random.Random(7)
flow = Image.new('RGBA', (128, 128))
for column in range(128):
    colour = hexa(RAINBOW[column // 16])[:3]
    y = 0
    while y < 128:
        run, n = min(128 - y, dice.randint(4, 11)), dice.random()
        for i in range(run):
            spark = dice.random() > 0.95
            shade = [255 if spark else round((v * 0.86 if n < 0.62 else v + (255 - v) * 0.62) * (0.72 if n < 0.16 else 1)) for v in colour]
            flow.putpixel((column, y + i), (*shade, 240 if n > 0.42 or spark else 96))
        y += run
(assets / 'textures/entity/prism').mkdir(parents=True, exist_ok=True)
flow.save(assets / 'textures/entity/prism/flow.png')
Image.new('RGBA', (4, 4), (255, 255, 255, 255)).save(assets / 'textures/entity/prism/dot.png')

# ── 분신: 몸 그림을 밝은 회색 하나로. 색은 게임에서 입힙니다 ──
body = Image.open(source / 'prism_mage.png').convert('RGBA')
clone = Image.new('RGBA', body.size)
for y in range(body.height):
    for x in range(body.width):
        r, g, b, a = body.getpixel((x, y))
        k = round(255 * (0.42 + 0.58 * ((0.3 * r + 0.59 * g + 0.11 * b) / 255) ** 0.8))
        clone.putpixel((x, y), (k, k, k, a))
clone.save(assets / 'textures/entity/prism/clone.png')

# ── 알과 토큰: 남색 옷깃 위의 외눈 프리즘과 여섯 빛깔 조각 ──
INK = {'o': '1c1a40', 'g': '86dcf8', 'G': 'ccf4ff', 'w': 'ffffff', 'b': '3cb0e0', 'B': '2478b0', 'p': '1c2c5c', 'n': '283878', 'N': '40549c', 'y': 'f6cc6c',
       'Y': 'd89c40', '1': 'ff6a7a', '2': 'ffa24c', '3': 'ffe45c', '4': '7cf08c', '5': '5cc8ff', '6': 'b48cff'}
EGG = """
.......oo.......
......oGgo......
.....oGGggo.....
.....oGwggo.....
....oGGgggbo....
...1oGwwwwbo4...
...ooGwppwbbo...
..o2GwwppwwgBo..
..oGGgwwwwgbBo..
.oGGggggggbbBBo.
.onNyyyyyyyyNno.
.onNNnyYYynNNno.
..onNNnyynNNno..
..o3nNNnnNNn5o..
...oo6nnnn1oo...
.....oooooo.....""".split()
FACE = """
....GG....
...GGgg...
...Gwgg...
..GGgggb..
..GwwwwbB.
.GGwppwbB.
.GgwppwgBB
GGggwwggbB
1yyyyyyyy4
.2.3..5.6.""".split()


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), hexa(INK[ink]))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'prism_mage_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), hexa('30306c'))
    stamp(token, FACE, 3, 3)
    token.save(items / f'prism_mage_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    (assets / f'models/item/prism_mage_{item}.json').write_text('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "changmin_villager_turret:item/prism_mage_%s"\n  }\n}\n' % item)
