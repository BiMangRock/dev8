#!/usr/bin/env python3
"""밤제비 도안(bbmodel)을 게임 파일로 바꾸고, 스킬에 쓰는 빛 그림과 깃털 입자, 알과 토큰 그림을 그립니다.

    python3 tools/swallow/import_art.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
"""
import importlib.util
import math
import shutil
import sys
import tempfile
from pathlib import Path

from PIL import Image

MODELS = {'night_swallow': 'night_swallow', 'feather_knife': 'swallow_knife'}

spec = importlib.util.spec_from_file_location('queen_bbmodel', Path(__file__).resolve().parent.parent / 'queen/queen_bbmodel.py')
queen = importlib.util.module_from_spec(spec)
spec.loader.exec_module(queen)

source, assets = Path(sys.argv[1]), Path(sys.argv[2])
with tempfile.TemporaryDirectory() as folder:
    for name, game in MODELS.items():
        for suffix in ('.bbmodel', '.png', '_glow.png'):
            shutil.copyfile(source / (name + suffix), Path(folder) / (game + suffix))
        queen.convert(Path(folder), assets, game)


def hexa(c, a=255):
    return (*bytes.fromhex(c.lstrip('#')), a) if c else (0, 0, 0, 0)


def paint(path, w, h, colour):
    image = Image.new('RGBA', (w, h))
    for y in range(h):
        for x in range(w):
            image.putpixel((x, y), hexa(colour(x, y)))
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


fx = assets / 'textures/entity/swallow'

# ── 잔상: 몸 그림을 푸른 빛 하나로 ──
body = Image.open(source / 'night_swallow.png').convert('RGBA')
ghost = Image.new('RGBA', body.size)
for y in range(body.height):
    for x in range(body.width):
        r, g, b, a = body.getpixel((x, y))
        k = 0.45 + 0.55 * (0.3 * r + 0.59 * g + 0.11 * b) / 255
        ghost.putpixel((x, y), (int(140 * k), int(208 * k), int(255 * k), a))
fx.mkdir(parents=True, exist_ok=True)
ghost.save(fx / 'ghost.png')


# ── 가늘고 긴 베인 자리 ──
def slit(a, b):
    def colour(x, y):
        w = (x - 48) / 48.5
        u, v = 1 - w * w, y - 48 - 9 * w * w + 4
        if -.5 <= v < 2.6 * u * u:
            return '#ffffff'
        if -1.6 * u - .3 < v < 5.6 * u * u:
            return a
        return b if 0 < v < 8 * u ** 3 - .6 else None
    return colour


paint(fx / 'slit_sky.png', 97, 97, slit('#c4ecf6', '#5c9cc0'))
paint(fx / 'slit_rust.png', 97, 97, slit('#f6965a', '#aa3a1e'))

# ── 위에서 본 제비. 날개를 편 모습과 접은 모습 ──
OPEN = """
#...................#
.##...............##.
.####...........####.
..#####...o...#####..
...######.o.######...
....#####ooo#####....
......###ooo###......
........#ooo#........
.........ooo.........
.........#o#.........
........##.##........
........#...#........
.......#.....#.......""".split()
FOLD = """
.....................
.....................
.....................
.....##...o...##.....
....#####.o.#####....
...######ooo######...
..####.##ooo##.####..
.##.....#ooo#.....##.
.........ooo.........
.........#o#.........
........##.##........
........#...#........
........#...#........""".split()
for name, wing, chest in (('sky', '#94cce4', '#f0fdff'), ('rust', '#dc6430', '#ffd2a4')):
    for pose, rows in (('open', OPEN), ('fold', FOLD)):
        paint(fx / f'bird_{name}_{pose}.png', 21, 21, lambda x, y: {'#': wing, 'o': chest}.get(rows[y - 4][x]) if 4 <= y < 17 else None)


# ── 밤사냥의 바닥 문양 ──
def crest(x, y):
    row, column = (y - 42) // 5, (x - 22) // 5
    return 0 <= row < 13 and 0 <= column < 21 and OPEN[row][column] != '.' and not (row < 5 and OPEN[row][column] == 'o' and row < 4)


def zone(x, y):
    r, a = math.hypot(x - 74.5, y - 74.5), math.atan2(y - 74.5, x - 74.5)
    if r > 74.5:
        return None
    for edge, colour in ((72.5, '#f6965a'), (70, '#11182e'), (69, '#dc6430')):
        if r > edge:
            return colour
    if r > 62:
        return '#ffd2a4' if (a / math.tau * 60 + 60) % 5 < 1 and 64 < r < 68 else '#11182e'
    if r > 61:
        return '#aa3a1e'
    if crest(x, y):
        return '#26365f' if all(crest(x + i, y + j) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))) else '#dc6430'
    return '#141d3a' if (x + y) % 2 and r > 34 else '#11182e'


paint(fx / 'zone.png', 150, 150, zone)
paint(fx / 'wave.png', 96, 96, lambda x, y: (lambda r: '#f0fdff' if 45 < r < 48 else '#94cce4' if 42 < r <= 45 and (x * 7 + y * 3) % 5 < 3 else None)(math.hypot(x - 47.5, y - 47.5)))


# ── 꼬리 베기의 고리: 뒤로 갈수록 가늘어진다 ──
def ring(a, b):
    def colour(x, y):
        r, k = math.hypot(x - 47.5, y - 47.5), (math.atan2(y - 47.5, x - 47.5) + math.pi) / math.tau
        return None if not 46 - 9 * k < r < 47 else '#ffffff' if r > 44.5 else a if k > .5 else b
    return colour


paint(fx / 'ring_sky.png', 96, 96, ring('#c4ecf6', '#5c9cc0'))
paint(fx / 'ring_rust.png', 96, 96, ring('#ffd2a4', '#dc6430'))
paint(fx / 'dot.png', 4, 4, lambda x, y: '#ffffff')
RESET = """
...yyyy..y.
..y....yyy.
.y.....yyy.
.y....yyyy.
.y.........
.y.......y.
.y.......y.
..y.....y..
...yyyyy...""".split()
paint(fx / 'reset.png', 11, 11, lambda x, y: '#fdec94' if 1 <= y < 10 and RESET[y - 1][x] == 'y' else None)


# ── 깃털 입자 ──
def plume(a, b, c):
    def colour(x, y):
        if y < 1 or y > 14:
            return None
        d, w = abs(x - 7.5), 3.4 * math.sin(math.pi * ((y - .5) / 14) ** .7)
        return c if d < .6 else None if d >= w or y % 5 == 3 and x > 8 else a if x < 8 else b
    return colour


for name, colours in (('night', ('#283c68', '#1a2644', '#86aad6')), ('rust', ('#dc6430', '#aa3a1e', '#ffd2a4')), ('sky', ('#c4ecf6', '#94cce4', '#ffffff'))):
    paint(assets / f'textures/particle/swallow_feather_{name}.png', 16, 16, plume(*colours))
    (assets / f'particles/swallow_feather_{name}.json').write_text('{\n  "textures": [\n    "changmin_villager_turret:swallow_feather_%s"\n  ]\n}\n' % name)

# ── 알과 토큰 ──
INK = {'o': '0a0d1a', 'n': '1a2644', 'N': '283c68', 'b': '446496', 'B': '86aad6', 'r': 'aa3a1e', 'R': 'dc6430', 'O': 'f6965a', 'w': 'e2e8f0', 'W': 'ffffff', 'g': '7c8498',
       's': 'f4d0b4', 'S': 'e2b498', 'y': 'e88a1c', 'Y': 'ffd860', 'm': 'b8806c'}
EGG = """
................
......oooo......
....ooNbbNoo....
...oNbBbbBbNo...
..oNbbNbbNbbNo..
..obNNsNNsNNbo..
.oNbNssssssNbNo.
.oNNnnsssnnsNNo.
.oNNsyYssyYsNNo.
.oNNsssssssSNNo.
.oRNSssmmssSNRo.
.oNRRSssssSRRNo.
..onORRYYRROno..
..ownnORROnnwo..
...oowwnnwwoo...
.....oooooo.....""".split()
FACE = """
...NbbN...
..NbBbbN..
.NbbNbbbN.
.NNsNNsNN.
NNssssssNN
NNnnssnnNN
NNyYssyYNN
NRSssssSRN
R.RSmmSR.R
...ROOR...""".split()


def stamp(image, rows, x0, y0):
    for y, row in enumerate(rows):
        for x, ink in enumerate(row):
            if ink != '.':
                image.putpixel((x + x0, y + y0), hexa(INK[ink]))


items = assets / 'textures/item'
egg = Image.new('RGBA', (16, 16))
stamp(egg, EGG, 0, 0)
egg.save(items / 'night_swallow_egg.png')
for grade in ('low', 'mid', 'high'):
    token = Image.open(items / f'bee_point_token_{grade}.png').convert('RGBA')
    for y in range(3, 13):
        for x in range(3, 13):
            if not (x in (3, 12) and y in (3, 12)):
                token.putpixel((x, y), hexa('5c9cc0'))
    stamp(token, FACE, 3, 3)
    token.save(items / f'night_swallow_point_token_{grade}.png')
for item in ('egg', 'point_token_low', 'point_token_mid', 'point_token_high'):
    (assets / f'models/item/night_swallow_{item}.json').write_text('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "changmin_villager_turret:item/night_swallow_%s"\n  }\n}\n' % item)
