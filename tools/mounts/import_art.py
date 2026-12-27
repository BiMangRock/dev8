#!/usr/bin/env python3
"""탈것과 호위무사 도안(bbmodel)을 GeckoLib 파일로 바꿉니다.

    python3 -I tools/mounts/import_art.py <도안 폴더> <assets/changmin_villager_turret 폴더>

탈것은 상자가 많아서, 빛나는 겹을 그릴 때 빛나는 상자만 그리도록 그런 상자를 이름이 _lit로 끝나는 뼈에 따로 모읍니다.
"""
import importlib.util
import json
import sys
from pathlib import Path

from PIL import Image

spec = importlib.util.spec_from_file_location('hero_bbmodel', Path(__file__).resolve().parent.parent / 'allies' / 'hero_bbmodel.py')
hero = importlib.util.module_from_spec(spec)
spec.loader.exec_module(hero)

MOUNTS = ('white_stag', 'flame_horse')
GUARDS = ('petal_fairy', 'leaf_fairy', 'ember_blade', 'ember_shield')


def lit(cube, mask):
    for face in cube['uv'].values():
        (x, y), (w, h) = face['uv'], face['uv_size']
        box = (int(min(x, x + w)), int(min(y, y + h)), max(int(min(x, x + w)) + 1, int(-(-max(x, x + w) // 1))),
               max(int(min(y, y + h)) + 1, int(-(-max(y, y + h) // 1))))
        if mask.crop(box).getbbox():
            return True
    return False


def split_glow(path, mask):
    geo = json.loads(path.read_text())
    out, count = [], 0
    for bone in geo['minecraft:geometry'][0]['bones']:
        glowing = [c for c in bone.get('cubes', ()) if lit(c, mask)]
        out.append(bone)
        if glowing:
            count += len(glowing)
            bone['cubes'] = [c for c in bone['cubes'] if c not in glowing]
            if not bone['cubes']:
                del bone['cubes']
            out.append({'name': bone['name'] + '_lit', 'parent': bone['name'], 'pivot': bone['pivot'], 'cubes': glowing})
    geo['minecraft:geometry'][0]['bones'] = out
    path.write_text(json.dumps(geo, separators=(',', ':')))
    print('  glowing cubes', count)


if __name__ == '__main__':
    source, assets = Path(sys.argv[1]), Path(sys.argv[2])
    for name in MOUNTS + GUARDS:
        hero.convert(source, assets, name)
    for name in MOUNTS:
        split_glow(assets / 'geo' / f'{name}.geo.json', Image.open(source / f'{name}_glow.png').convert('RGBA').getchannel('A'))
