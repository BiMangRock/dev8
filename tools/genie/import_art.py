#!/usr/bin/env python3
"""지니 램프 도안(bbmodel)을 GeckoLib 파일로 바꿉니다.

    python3 -I tools/genie/import_art.py <genie-lamp 폴더> <assets/changmin_villager_turret 폴더>

도안과 게임 모두 16칸 = 1블록, 앞은 -Z라서 크기는 그대로입니다.
소원 구슬은 지니의 뼈를 따라다녀야 하므로 지니 모델 안에 함께 넣고, 게임에서 필요한 것만 보여 줍니다.
"""
import json
import sys
from pathlib import Path

from PIL import Image

MODELS = ['genie_lamp', 'genie_smoke', 'genie_wisp', 'genie_poof', 'power_blade', 'heart_bit', 'wind_feather', 'ward_shield',
          'ice_block', 'rain_cloud', 'gold_coin', 'gold_bar', 'emerald_drop', 'token_drop', 'fox_mask', 'wish_chicken']
ORBS = ['good', 'big', 'prank']
ORB_CENTER = 3.5
FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def num(v):
    return round(float(v), 4) + 0.0


def cube(e, shift=(0, 0, 0), uv_shift=(0, 0)):
    a = [e['from'][i] + shift[i] for i in range(3)]
    b = [e['to'][i] + shift[i] for i in range(3)]
    out = {'origin': [num(-b[0]), num(a[1]), num(a[2])], 'size': [num(b[i] - a[i]) for i in range(3)]}
    if any(e.get('rotation', ())):
        r = e['rotation']
        o = [e['origin'][i] + shift[i] for i in range(3)]
        out['pivot'] = [num(-o[0]), num(o[1]), num(o[2])]
        out['rotation'] = [num(-r[0]), num(-r[1]), num(r[2])]
    out['uv'] = {}
    for face in FACES:
        q = e['faces'].get(face)
        if not q or q.get('texture') is None:
            continue
        x0, y0, x1, y1 = q['uv']
        if face in ('up', 'down'):
            x0, y0, x1, y1 = x1, y1, x0, y0
        out['uv'][face] = {'uv': [x0 + uv_shift[0], y0 + uv_shift[1]], 'uv_size': [x1 - x0, y1 - y0]}
    return out


def bones(model, prefix='', root=None, shift=(0, 0, 0), uv_shift=(0, 0)):
    cubes = {e['uuid']: e for e in model['elements']}
    out = []

    def walk(node, parent):
        o = [node['origin'][i] + shift[i] for i in range(3)]
        bone = {'name': prefix + node['name'], 'pivot': [num(-o[0]), num(o[1]), num(o[2])]}
        if parent:
            bone['parent'] = parent
        r = node['rotation']
        if any(r):
            bone['rotation'] = [num(-r[0]), num(-r[1]), num(r[2])]
        own = [cube(cubes[c], shift, uv_shift) for c in node['children'] if isinstance(c, str)]
        if own:
            bone['cubes'] = own
        out.append(bone)
        for c in node['children']:
            if not isinstance(c, str):
                walk(c, bone['name'])

    for node in model['outliner']:
        walk(node, root)
    return out


def animations(model):
    out = {}
    for a in model['animations']:
        tracks = {}
        for animator in a['animators'].values():
            channels = {}
            for k in animator['keyframes']:
                p = k['data_points'][0]
                channels.setdefault(k['channel'], []).append((float(k['time']), [num(p[c]) for c in 'xyz']))
            tracks[animator['name']] = {c: {(f'{t:.3f}'.rstrip('0').rstrip('.') if t else '0.0'): v for t, v in sorted(keys)}
                                        for c, keys in channels.items()}
        out[a['name']] = {'animation_length': a['length'], 'bones': tracks}
        if a['loop'] == 'loop':
            out[a['name']]['loop'] = True
    return out


def save(assets, name, model_bones, size, anims, texture):
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': f'geometry.{name}', 'texture_width': size[0], 'texture_height': size[1],
                        'visible_bounds_width': 8, 'visible_bounds_height': 6, 'visible_bounds_offset': [0, 2, 0]},
        'bones': model_bones}]}
    for folder in ('geo', 'animations', 'textures/entity'):
        (assets / folder).mkdir(parents=True, exist_ok=True)
    (assets / 'geo' / f'{name}.geo.json').write_text(json.dumps(geo, separators=(',', ':')))
    (assets / 'animations' / f'{name}.animation.json').write_text(
        json.dumps({'format_version': '1.8.0', 'animations': anims}, separators=(',', ':')))
    texture.save(assets / 'textures/entity' / f'{name}.png')
    # 도안에 빛나는 픽셀이 없으므로 빈 그림
    Image.new('RGBA', (16, 16)).save(assets / 'textures/entity' / f'{name}_glowmask.png')
    print(name, len(model_bones), 'bones')


def load(source, name):
    return (json.loads((source / '모델' / f'{name}.bbmodel').read_text(encoding='utf-8')),
            Image.open(source / '모델' / f'{name}.png').convert('RGBA'))


def genie(source, assets):
    model, texture = load(source, 'genie')
    width, height = texture.size
    sheet = Image.new('RGBA', (width, height + 32))
    sheet.paste(texture, (0, 0))
    all_bones = bones(model)
    pivots = {b['name']: b['pivot'] for b in all_bones}
    holders = [(f'orb{i}', (0, 0, 0)) for i in range(3)] + [('right_hand', (0, -3, 0))]
    for k, kind in enumerate(ORBS):
        orb, orb_texture = load(source, f'wish_{kind}')
        sheet.paste(orb_texture, (64 * k, height))
        for holder, offset in holders:
            p = pivots[holder]
            shift = (-p[0] + offset[0], p[1] + offset[1] - ORB_CENTER, p[2] + offset[2])
            all_bones += bones(orb, f'{holder}_{kind}_', holder, shift, (64 * k, height))
    save(assets, 'genie', all_bones, sheet.size, animations(model), sheet)


def main(source, assets):
    genie(source, assets)
    for name in MODELS:
        model, texture = load(source, name)
        save(assets, name, bones(model), texture.size, animations(model), texture)
    for folder, items in (('item', ['genie_lamp']), ('gui/wish', [p.stem for p in (source / '아이콘').glob('wish_*.png')])):
        (assets / 'textures' / folder).mkdir(parents=True, exist_ok=True)
        for name in items:
            Image.open(source / '아이콘' / f'{name}.png').convert('RGBA').save(
                assets / 'textures' / folder / f'{name.removeprefix("wish_")}.png')
    for name in ('genie_wish', 'genie_wish_widgets'):
        Image.open(source / '창_텍스처' / f'{name}.png').convert('RGBA').save(assets / 'textures/gui' / f'{name}.png')


if __name__ == '__main__':
    main(Path(sys.argv[1]), Path(sys.argv[2]))
