#!/usr/bin/env python3
"""레벨별 터렛 도안을 GeckoLib 파일로 바꿉니다.

    python3 -I tools/levels/import_art.py <turret-levels 폴더> <assets/changmin_villager_turret 폴더>

- 1단계는 게임에 이미 있는 geo 그대로 두고, 텍스처 높이만 새 그림에 맞춥니다.
- 2~4단계는 geo/이름_2.geo.json ~ 이름_4.geo.json이 됩니다. 네 단계가 텍스처와 동작 파일을 함께 씁니다.
- 동작 파일에는 새 장식(망토, 깃털 등)이 흔들리는 뼈만 더하고, 있던 동작은 고치지 않습니다.
- 뼈마다 정한 배율은 client/geo/StageScales.java에 있습니다.
"""
import json
import shutil
import sys
from pathlib import Path

# 회전과 이동의 X, Y 부호가 도안과 GeckoLib에서 반대입니다.
SIGNS = {'rotation': (-1, -1, 1), 'position': (-1, 1, 1), 'scale': (1, 1, 1)}


def nums(values):
    return [round(float(v), 4) + 0.0 for v in values]


def mirrored(v):
    return nums((-v[0], v[1], v[2]))


def dump(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(',', ':')), encoding='utf-8')


def cube(c):
    x, y, z = c['org']
    out = {'origin': nums((-x - c['size'][0], y, z)), 'size': c['size'], 'uv': c['uv']}
    if c['infl']:
        out['inflate'] = c['infl']
    return out


def stage_bones(art, stage, moving):
    """이 단계에 쓰는 상자와 뼈. 상자도 자식도 동작도 없는 뼈는 뺍니다."""
    boxes = {}
    for index in art['stages'][stage]:
        c = art['cubes'][index]
        boxes.setdefault(c['group'], []).append(cube(c))
    parents = {g['name']: g['parent'] for g in art['groups']}
    needed = set()
    for name in set(boxes) | moving:
        while name and name not in needed:
            needed.add(name)
            name = parents[name]
    bones = []
    for g in art['groups']:
        if g['name'] not in needed:
            continue
        bone = {'name': g['name'], 'pivot': mirrored(g['pivot'])}
        if g['parent']:
            bone['parent'] = g['parent']
        if any(g['rot']):
            bone['rotation'] = nums((-g['rot'][0], -g['rot'][1], g['rot'][2]))
        if g['name'] in boxes:
            bone['cubes'] = boxes[g['name']]
        bones.append(bone)
    return bones


def add_sways(animations, sways):
    for name, tracks in sways.items():
        bones = animations[name]['bones']
        for bone, channels in tracks.items():
            if bone in bones:
                sys.exit(f'{name}에 {bone} 동작이 이미 있습니다.')
            bones[bone] = {
                channel: {str(k[0]): {'vector': [round(v * s, 3) + 0.0 for v, s in zip(k[1:], SIGNS[channel])]} for k in keys}
                for channel, keys in channels.items()}


def convert(source, assets):
    art = json.loads(source.read_text(encoding='utf-8'))
    name = source.stem
    first = assets / 'geo' / f'{name}.geo.json'
    base = json.loads(first.read_text(encoding='utf-8'))
    geometry = base['minecraft:geometry'][0]
    geometry['description']['texture_height'] = art['height']
    dump(first, base)

    motion_file = assets / 'animations' / f'{name}.animation.json'
    motion = json.loads(motion_file.read_text(encoding='utf-8'))
    known = {b for tracks in art['sways'].values() for b in tracks}
    for a in motion['animations'].values():   # 다시 돌려도 결과가 같게, 지난번에 더한 뼈를 먼저 뺍니다.
        a['bones'] = {b: t for b, t in a['bones'].items() if b not in known}
    add_sways(motion['animations'], art['sways'])
    dump(motion_file, motion)

    moving = {b for a in motion['animations'].values() for b in a['bones']} | {b['name'] for b in geometry['bones']}
    for stage in (1, 2, 3):
        bones = stage_bones(art, stage, moving)
        description = dict(geometry['description'], identifier=f'geometry.{name}_{stage + 1}')
        dump(assets / 'geo' / f'{name}_{stage + 1}.geo.json',
             {'format_version': '1.12.0', 'minecraft:geometry': [{'description': description, 'bones': bones}]})
    for suffix in ('', '_glowmask'):
        shutil.copyfile(source.with_name(f'{name}{suffix}.png'), assets / 'textures' / 'entity' / f'{name}{suffix}.png')
    print(name, [len(s) for s in art['stages']])


def main():
    art_dir, assets = Path(sys.argv[1]), Path(sys.argv[2])
    for source in sorted(art_dir.glob('*.json')):
        convert(source, assets)


if __name__ == '__main__':
    main()
