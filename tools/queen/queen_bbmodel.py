#!/usr/bin/env python3
"""황금 여왕 도안(bbmodel)을 GeckoLib 파일로 바꿉니다.

    python3 -I tools/queen/queen_bbmodel.py <도안 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret

도안은 16칸 = 1블록이고 그리는 쪽은 32칸 = 1블록을 0.5배로 그리므로 좌표만 두 배로 키웁니다.
동작 키가 아주 많아서, 직선으로 이어도 눈에 띄지 않는 키는 덜어 냅니다.
"""
import json
import shutil
import sys
from pathlib import Path

from PIL import Image

MODELS = ('golden_queen', 'queen_carriage', 'queen_palanquin', 'golden_guard',
          'queen_coin', 'queen_ingot', 'queen_purse', 'queen_spill', 'queen_vault', 'royal_guard')
SCALE = 2
FACES = ('north', 'south', 'east', 'west', 'up', 'down')
# 채널마다: 덜어 내도 되는 차이, 남길 소수 자리 (위치는 32칸 = 1블록)
KEEP = {'rotation': (0.7, 1), 'position': (0.05, 2), 'scale': (0.008, 3)}


def num(v, digits=4):
    v = round(float(v), digits) + 0.0
    return int(v) if v == int(v) else v


def cube(e):
    a, b = e['from'], e['to']
    out = {'origin': [num(-b[0] * SCALE), num(a[1] * SCALE), num(a[2] * SCALE)],
           'size': [num((b[i] - a[i]) * SCALE) for i in range(3)]}
    if any(e.get('rotation', ())):
        r, o = e['rotation'], e['origin']
        out['pivot'] = [num(-o[0] * SCALE), num(o[1] * SCALE), num(o[2] * SCALE)]
        out['rotation'] = [num(-r[0]), num(-r[1]), num(r[2])]
    uv = {}
    for f in FACES:
        q = e['faces'].get(f)
        if not q or q.get('texture') is None:
            continue
        x0, y0, x1, y1 = q['uv']
        if f in ('up', 'down'):
            x0, y0, x1, y1 = x1, y1, x0, y0
        uv[f] = {'uv': [num(x0), num(y0)], 'uv_size': [num(x1 - x0), num(y1 - y0)]}
    out['uv'] = uv
    return out


def bones(model):
    cubes = {e['uuid']: e for e in model['elements']}
    out = []

    def walk(node, parent):
        o, r = node['origin'], node.get('rotation', (0, 0, 0))
        b = {'name': node['name'], 'pivot': [num(-o[0] * SCALE), num(o[1] * SCALE), num(o[2] * SCALE)]}
        if parent:
            b['parent'] = parent
        if any(r):
            b['rotation'] = [num(-r[0]), num(-r[1]), num(r[2])]
        own = [cube(cubes[c]) for c in node['children'] if isinstance(c, str)]
        if own:
            b['cubes'] = own
        out.append(b)
        for c in node['children']:
            if not isinstance(c, str):
                walk(c, node['name'])

    for n in model['outliner']:
        walk(n, None)
    return out


def thin(keys, limit):
    """앞뒤 키를 직선으로 이었을 때 limit보다 어긋나지 않는 키를 뺍니다."""
    keep, spans = {0, len(keys) - 1}, [(0, len(keys) - 1)]
    while spans:
        a, b = spans.pop()
        (ta, va), (tb, vb) = keys[a], keys[b]
        worst, at = limit, None
        for i in range(a + 1, b):
            k = (keys[i][0] - ta) / (tb - ta) if tb > ta else 0
            off = max(abs(x - (p + (q - p) * k)) for x, p, q in zip(keys[i][1], va, vb))
            if off > worst:
                worst, at = off, i
        if at is not None:
            keep.add(at)
            spans += [(a, at), (at, b)]
    out = [keys[i] for i in sorted(keep)]
    return out[:1] if len(out) == 2 and max(abs(x - y) for x, y in zip(out[0][1], out[1][1])) < limit * 0.1 else out


def animations(model):
    out = {}
    for a in model['animations']:
        tracks = {}
        for an in a['animators'].values():
            channels = {}
            for k in an['keyframes']:
                assert k['interpolation'] == 'linear'
                p = k['data_points'][0]
                channels.setdefault(k['channel'], []).append(
                    (float(k['time']), [float(p[c]) * (SCALE if k['channel'] == 'position' else 1) for c in 'xyz']))
            done = {}
            for c, keys in channels.items():
                limit, digits = KEEP[c]
                keys = thin(sorted(keys, key=lambda k: k[0]), limit)
                still = 1 if c == 'scale' else 0
                if all(abs(x - still) < limit * 0.1 for _, v in keys for x in v):
                    continue
                done[c] = {f'{t:.3f}'.rstrip('0').rstrip('.') if t else '0.0': [num(x, digits) for x in v] for t, v in keys}
            if done:
                tracks[an['name']] = done
        out[a['name']] = {'animation_length': a['length'], 'bones': tracks}
        if a['loop'] == 'loop':
            out[a['name']]['loop'] = True
    return out


def convert(source, assets, name):
    model = json.loads((source / f'{name}.bbmodel').read_text())
    size = model['resolution']
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': f'geometry.{name}', 'texture_width': size['width'], 'texture_height': size['height'],
                        'visible_bounds_width': 8, 'visible_bounds_height': 6, 'visible_bounds_offset': [0, 2, 0]},
        'bones': bones(model)}]}
    dump = lambda p, d: p.write_text(json.dumps(d, separators=(',', ':')))
    dump(assets / 'geo' / f'{name}.geo.json', geo)
    moves = animations(model)
    dump(assets / 'animations' / f'{name}.animation.json', {'format_version': '1.8.0', 'animations': moves})
    textures = assets / 'textures/entity'
    for png in [source / f'{name}.png', *sorted(source.glob(f'{name}_[0-9].png'))]:
        shutil.copyfile(png, textures / png.name)
    glow = source / f'{name}_glow.png'
    if glow.exists():
        shutil.copyfile(glow, textures / f'{name}_glowmask.png')
    else:
        Image.new('RGBA', (size['width'], size['height'])).save(textures / f'{name}_glowmask.png')
    keys = sum(len(c) for m in moves.values() for b in m['bones'].values() for c in b.values())
    print(name, len(geo['minecraft:geometry'][0]['bones']), 'bones', keys, 'keys',
          (assets / 'animations' / f'{name}.animation.json').stat().st_size // 1024, 'KB')


if __name__ == '__main__':
    for each in MODELS:
        convert(Path(sys.argv[1]), Path(sys.argv[2]), each)
