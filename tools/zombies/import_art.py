#!/usr/bin/env python3
"""천사 좀비와 힐러 좀비 도안을 GeckoLib 파일로 바꿉니다.

    python3 tools/zombies/import_art.py

좀비는 영웅과 같은 형식(16칸 = 1블록 bbmodel)이라 tools/allies/hero_bbmodel.py를 그대로 씁니다.
충격파는 바닥에 눕던 고리를 날아가는 쪽을 보게 세우고, 뒤따르는 작은 고리 둘까지 한 모델에 담습니다.
고리가 커지는 식은 AngelRingEntity.radius와 같아야 합니다.
"""
import os
import base64
import copy
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
# 그림을 넣을 버전 폴더. CVT_VERSION=1.20.1 처럼 바꿀 수 있습니다.
VERSION = os.environ.get('CVT_VERSION', '1.18.2')
sys.path.insert(0, str(ROOT / 'tools/allies'))
import hero_bbmodel as hero  # noqa: E402

ART = ROOT / 'art/v3/zombies'
ASSETS = ROOT / VERSION / 'src/main/resources/assets/changmin_villager_turret'
ZOMBIES = ('angel_zombie', 'raged_angel_zombie', 'healer_zombie', 'healer_zombie_f')

LIFE = 4.0              # AngelRingEntity.LIFE 80틱
RIM = 4.6               # 도안 고리의 반지름(칸)
START, PACE = 0.3, 0.8  # 도안 동작의 0.3초부터 0.8배로 재생
ECHOES = ((0.0, 1.0), (0.08, 0.7), (0.16, 0.45))  # 늦게 나오는 시간, 크기


def released(name, animation, bone):
    """도안의 하트는 정해진 자리로 날아가므로, 떠나는 순간부터 숨기고 게임이 다친 좀비에게 보냅니다."""
    if name.startswith('healer_zombie') and animation == 'heal' and bone.startswith('heart'):
        return [(1.40, 1.99)]
    return []


def radius(blocks):
    """날아간 거리(블록) → 고리 반지름(블록)"""
    return 0.19 + 1.45 * (1 - math.exp(-blocks / 5.0))


def ring(name, speed):
    art = json.loads((ART / f'{name}.json').read_text())
    art = art[0] if isinstance(art, list) else art
    play = art['anims']['play']['bones']
    keys = lambda track: sorted((float(t), k['vector']) for t, k in track.items())
    grow = keys(play['bone2']['scale'])
    bones = [{'name': 'aim', 'pivot': [0, 0, 0], 'rotation': [0, 0, 90]}]
    tracks = {}
    for e, (late, size) in enumerate(ECHOES):
        bones.append({'name': f'ring{e}', 'parent': 'aim', 'pivot': [0, 0, 0]})
        scale = {'0.0': [0.01] * 3} if late else {}
        for i in range(int((LIFE - late) * 20) + 1):
            if i > 20 and i % 4:
                continue
            u = i / 20
            k = size * radius(u * speed) * 16 / (RIM * hero.sample(grow, START + PACE * u)[0])
            scale[f'{late + u:.3f}'] = [round(k, 4), round(k * 1.05, 4), round(k, 4)]
        tracks[f'ring{e}'] = {'scale': scale, 'position': [0, round(late * speed * 16, 3), 0]}
        for b in copy.deepcopy(art['bones']):
            source = b['name']
            b['name'] = f'{source}_{e}'
            b['parent'] = f"{b['parent']}_{e}" if b.get('parent') else f'ring{e}'
            bones.append(b)
            if source not in play:
                continue
            out = {}
            for channel, track in play[source].items():
                k = keys(track)
                first = hero.sample(k, START)
                out[channel] = {f'{late:.3f}': first}
                out[channel].update({f'{late + (t - START) / PACE:.3f}': v for t, v in k if t > START})
            tracks[b['name']] = out
    dump = lambda p, d: p.write_text(json.dumps(d, separators=(',', ':')))
    dump(ASSETS / 'geo' / f'{name}.geo.json', {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': f'geometry.{name}', 'texture_width': art['tw'], 'texture_height': art['th'],
                        'visible_bounds_width': 6, 'visible_bounds_height': 6, 'visible_bounds_offset': [0, 0, 0]},
        'bones': bones}]})
    dump(ASSETS / 'animations' / f'{name}.animation.json', {'format_version': '1.8.0', 'animations': {
        'play': {'animation_length': LIFE + 1.5, 'bones': tracks}}})
    for key, suffix in (('tex', ''), ('glow', '_glowmask')):
        (ASSETS / 'textures/entity' / f'{name}{suffix}.png').write_bytes(base64.b64decode(art[key].split(',', 1)[1]))
    print(name, len(bones), 'bones')


if __name__ == '__main__':
    hero.released = released
    for zombie in ZOMBIES:
        hero.convert(ART, ASSETS, zombie)
    ring('shockwave', 6.0)
    ring('raged_shockwave', 8.0)
