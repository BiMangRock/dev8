#!/usr/bin/env python3
"""악마의 룰렛 도안(bbmodel)을 GeckoLib 파일로 바꾸고, 효과 그림 201개를 넣습니다.

    python3 tools/roulette/import_art.py

도안과 게임 모두 16칸 = 1블록, 앞은 -Z라서 크기는 그대로입니다.
효과 그림의 번호는 roulette/Fx.java의 순서와 같습니다. 창에서는 한 장으로 모은 그림을, 바퀴와 카드에서는 아이템처럼 두께 있는 모델을 씁니다.
"""
import os
import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
# 그림을 넣을 버전 폴더. CVT_VERSION=1.20.1 처럼 바꿀 수 있습니다.
VERSION = os.environ.get('CVT_VERSION', '1.18.2')
sys.path.insert(0, str(ROOT / 'tools/genie'))
from import_art import animations, bones, save  # noqa: E402

SOURCE = ROOT / 'art/v3/roulette'
ASSETS = ROOT / VERSION / 'src/main/resources/assets/changmin_villager_turret'
COLUMNS = 16


def models():
    for folder in ('geo', 'animations', 'textures/entity'):
        (ASSETS / folder / 'roulette').mkdir(parents=True, exist_ok=True)
    for path in sorted(SOURCE.glob('*.bbmodel')):
        model = json.loads(path.read_text(encoding='utf-8'))
        texture = Image.open(path.with_suffix('.png')).convert('RGBA')
        save(ASSETS, f'roulette/{path.stem}', bones(model), texture.size, animations(model), texture)


def icons():
    paths = sorted((SOURCE / 'icons').glob('*.png'))
    sheet = Image.new('RGBA', (COLUMNS * 16, COLUMNS * 16))
    for folder in ('textures/item/roulette', 'models/item/roulette', 'textures/gui'):
        (ASSETS / folder).mkdir(parents=True, exist_ok=True)
    for i, path in enumerate(paths):
        name = path.stem.split('_', 1)[1]
        icon = Image.open(path).convert('RGBA')
        sheet.paste(icon, (i % COLUMNS * 16, i // COLUMNS * 16))
        icon.save(ASSETS / 'textures/item/roulette' / f'{name}.png')
        (ASSETS / 'models/item/roulette' / f'{name}.json').write_text(json.dumps(
            {'parent': 'item/generated', 'textures': {'layer0': f'changmin_villager_turret:item/roulette/{name}'}}))
    sheet.save(ASSETS / 'textures/gui/roulette_icons.png')
    for name in ('contract_gui', 'contract_widgets'):
        Image.open(SOURCE / f'{name}.png').convert('RGBA').save(ASSETS / 'textures/gui' / f'roulette_{name}.png')


if __name__ == '__main__':
    models()
    icons()
