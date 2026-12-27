#!/usr/bin/env python3
"""영웅 도안(bbmodel)을 GeckoLib 파일로 바꿉니다.

    python3 -I tools/allies/hero_bbmodel.py <도안 폴더> <assets/changmin_villager_turret 폴더>

도안은 16칸 = 1블록이고 UnitGeoRenderer는 32칸 = 1블록 모델을 0.5배로 그리므로, 좌표만 두 배로 키웁니다.
손에서 떠나는 하트와 불덩이는 게임에서 진짜 투사체가 이어받으므로, 떠나는 순간부터 숨깁니다.
타고 있을 때 쏘는 동작(ride_attack 등)은 도안에 없어, 앉은 다리와 치마에 서서 하는 동작의 윗몸을 이어 만듭니다.
"""
import json
import shutil
import sys
from pathlib import Path

SCALE = 2
HIDDEN = [0.01, 0.01, 0.01]
FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def num(v):
    return round(float(v), 4) + 0.0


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
        uv[f] = {'uv': [x0, y0], 'uv_size': [x1 - x0, y1 - y0]}
    out['uv'] = uv
    return out


def bones(model):
    cubes = {e['uuid']: e for e in model['elements']}
    out = []

    def walk(node, parent):
        o, r = node['origin'], node['rotation']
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


def sample(keys, t):
    if t <= keys[0][0]:
        return keys[0][1]
    for (a, va), (b, vb) in zip(keys, keys[1:]):
        if t <= b:
            k = (t - a) / (b - a)
            return [x + (y - x) * k for x, y in zip(va, vb)]
    return keys[-1][1]


def hide(keys, spans, length):
    """spans 동안 크기를 0에 가깝게. 나머지 시간의 크기는 그대로 둡니다."""
    keys = keys or [(0.0, [1.0, 1.0, 1.0]), (length, [1.0, 1.0, 1.0])]
    out = [k for k in keys if not any(a <= k[0] <= b for a, b in spans)]
    for a, b in spans:
        out += [(a - 0.01, sample(keys, a - 0.01)), (a, HIDDEN), (b, HIDDEN)]
        if b + 0.01 < length:
            out.append((b + 0.01, sample(keys, b + 0.01)))
    return sorted(out, key=lambda k: k[0])


def released(name, animation, bone):
    """진짜 투사체가 대신 날아가는 시간"""
    if name == 'healer_hero' and animation == 'attackorheal' and (bone == 'heart' or bone.startswith('spark')):
        return [(0.70, 1.48)]
    if name == 'goddess_of_flame' and animation == 'attack' and bone in ('right_fire', 'left_fire'):
        first = 0.0 if bone == 'right_fire' else 0.22
        return [(first + 0.445 * (n + 0.27), first + 0.445 * (n + 0.71)) for n in range(4)]
    return []


def animations(name, model):
    out = {}
    names = {b['name'] for b in bones(model)}
    for a in model['animations']:
        tracks = {}
        for an in a['animators'].values():
            channels = {}
            for k in an['keyframes']:
                p = k['data_points'][0]
                v = [float(p[c]) * (SCALE if k['channel'] == 'position' else 1) for c in 'xyz']
                channels.setdefault(k['channel'], []).append((float(k['time']), v))
            for keys in channels.values():
                keys.sort(key=lambda k: k[0])
            assert an['name'] in names, an['name']
            spans = released(name, a['name'], an['name'])
            if spans:
                channels['scale'] = hide(channels.get('scale'), spans, a['length'])
            tracks[an['name']] = {c: {f'{t:.3f}'.rstrip('0').rstrip('.') if t else '0.0': [num(x) for x in v] for t, v in keys}
                                  for c, keys in channels.items()}
        out[a['name']] = {'animation_length': a['length'], 'bones': tracks}
        if a['loop'] == 'loop':
            out[a['name']]['loop'] = True
    return out


def seated(standing, riding):
    """다리, 치마, 앉은 자리는 ride_idle 그대로 두고, 몸통은 앉은 방향에 서서 할 때 움직인 만큼만 더합니다."""
    legs = ('fig', 'right_leg', 'right_shin', 'right_foot', 'left_leg', 'left_shin', 'left_foot')
    length = standing['animation_length']
    low = lambda bone: bone in legs or bone.startswith('skirt_')
    out = {b: c for b, c in standing['bones'].items() if not low(b)}
    for bone, channels in riding['bones'].items():
        if low(bone):
            out[bone] = {c: {t: v for t, v in keys.items() if float(t) <= length} for c, keys in channels.items()}
    base = next(iter(riding['bones']['body']['rotation'].values()))
    turn = standing['bones']['body']['rotation']
    first = next(iter(turn.values()))
    out['body'] = {'rotation': {t: [num(b + v - f) for b, v, f in zip(base, value, first)] for t, value in turn.items()}}
    return {'animation_length': length, 'bones': out}


def convert(source, assets, name):
    model = json.loads((source / f'{name}.bbmodel').read_text())
    size = model['resolution']
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': f'geometry.{name}', 'texture_width': size['width'], 'texture_height': size['height'],
                        'visible_bounds_width': 8, 'visible_bounds_height': 6, 'visible_bounds_offset': [0, 2, 0]},
        'bones': bones(model)}]}
    motions = animations(name, model)
    for standing, riding in (('attackorheal', 'ride_attack'), ('attack', 'ride_attack'), ('build', 'ride_build'), ('hurt', 'ride_hurt')):
        if standing in motions and 'ride_idle' in motions:
            motions[riding] = seated(motions[standing], motions['ride_idle'])
    dump = lambda p, d: p.write_text(json.dumps(d, separators=(',', ':')))
    dump(assets / 'geo' / f'{name}.geo.json', geo)
    dump(assets / 'animations' / f'{name}.animation.json', {'format_version': '1.8.0', 'animations': motions})
    shutil.copyfile(source / f'{name}.png', assets / 'textures/entity' / f'{name}.png')
    shutil.copyfile(source / f'{name}_glow.png', assets / 'textures/entity' / f'{name}_glowmask.png')
    print(name, len(geo['minecraft:geometry'][0]['bones']), 'bones')


if __name__ == '__main__':
    for hero in ('healer_hero', 'goddess_of_flame'):
        convert(Path(sys.argv[1]), Path(sys.argv[2]), hero)
