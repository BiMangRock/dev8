#!/usr/bin/env python3
"""나방 마녀 도안(bbmodel)과 보름달 빛 그림을 게임 파일로 바꿉니다.

    python3 tools/moth/import_art.py <도안 폴더> src/main/resources/assets/changmin_villager_turret

bbmodel을 바꾸는 방법은 황금 여왕과 같아서 tools/queen/queen_bbmodel.py를 그대로 씁니다.
빛 그림(<도안 폴더>/page/fx/*.png)은 textures/entity/moth 로 복사합니다.
"""
import importlib.util
import json
import shutil
import sys
import tempfile
from pathlib import Path

MODELS = {'moth_witch': 'moth_witch', 'light_moth': 'moth_light', 'moon_lantern': 'moth_lantern',
          'full_moon': 'moth_moon', 'cocoon': 'moth_cocoon', 'moon_altar': 'moth_altar', 'moth_chain': 'moth_chain'}
# 도안 페이지에서만 쓰는 긴 동작. 게임은 throw와 tug로 나눠 씁니다
PAGE_ONLY = {'chain'}

spec = importlib.util.spec_from_file_location('queen_bbmodel', Path(__file__).resolve().parent.parent / 'queen/queen_bbmodel.py')
queen = importlib.util.module_from_spec(spec)
spec.loader.exec_module(queen)

source, assets = Path(sys.argv[1]), Path(sys.argv[2])
with tempfile.TemporaryDirectory() as folder:
    for name, game in MODELS.items():
        for suffix in ('.bbmodel', '.png', '_glow.png'):
            if (source / (name + suffix)).exists():
                shutil.copyfile(source / (name + suffix), Path(folder) / (game + suffix))
        model = Path(folder) / (game + '.bbmodel')
        data = json.loads(model.read_text(encoding='utf-8'))
        data['animations'] = [a for a in data['animations'] if a['name'] not in PAGE_ONLY]
        model.write_text(json.dumps(data), encoding='utf-8')
        queen.convert(Path(folder), assets, game)
target = assets / 'textures/entity/moth'
target.mkdir(parents=True, exist_ok=True)
for png in sorted((source / 'page/fx').glob('*.png')):
    if png.stem == 'moon_phase':
        continue  # 입체 달 제단으로 바뀌어 게임에서는 쓰지 않습니다
    shutil.copyfile(png, target / png.name)
