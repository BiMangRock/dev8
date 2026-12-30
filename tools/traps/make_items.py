#!/usr/bin/env python3
"""상점 도구의 아이템 그림을 넣고, 함정 터렛 토큰 그림과 아이템 모델 파일을 만듭니다.

    python3 tools/traps/make_items.py <16x16 그림 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret
"""
import json
import sys
from pathlib import Path

from PIL import Image

source, assets = Path(sys.argv[1]), Path(sys.argv[2])
# 게임의 아이템 이름: 도안 그림 이름
ITEMS = {**{n: n for n in ('spike_trap', 'sticky_trap', 'bomb_barrel', 'spring_pad', 'snap_plant', 'decoy_dummy', 'repair_kit', 'mystery_egg', 'signal_arrow',
                           'signal_golem_1', 'signal_golem_2', 'signal_golem_3', 'signal_golem_4')}, 'boulder_ramp': 'boulder', 'trap_turret_egg': 'trap_turret'}
textures, models = assets / 'textures/item', assets / 'models/item'

for name, file in ITEMS.items():
    Image.open(source / f'{file}.png').convert('RGBA').save(textures / f'{name}.png')

# ── 토큰: 벌 소환사 토큰의 테두리에 함정 터렛의 얼굴을 넣습니다 ──
face = Image.open(source / 'trap_turret.png').convert('RGBA').crop((3, 3, 13, 13))
TOKENS = [f'trap_turret_point_token_{grade}' for grade in ('low', 'mid', 'high')]
for name in TOKENS:
    token = Image.open(textures / f"bee_point_token_{name.rsplit('_', 1)[1]}.png").convert('RGBA')
    for y in range(10):
        for x in range(10):
            if not (x in (0, 9) and y in (0, 9)):
                pixel = face.getpixel((x, y))
                token.putpixel((x + 3, y + 3), pixel if pixel[3] > 127 else (92, 58, 34, 255))
    token.save(textures / f'{name}.png')

for name in [*ITEMS, *TOKENS]:
    parent = 'item/handheld' if name.startswith('signal') else 'item/generated'
    (models / f'{name}.json').write_text(json.dumps({'parent': parent, 'textures': {'layer0': f'changmin_villager_turret:item/{name}'}}, indent=2) + '\n')
