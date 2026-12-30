#!/usr/bin/env python3
"""좀비 보스, 종말의 사도, 암살자 좀비 II의 도안(bbmodel)을 GeckoLib 파일로 바꿉니다.

    python3 tools/bosses/import_bosses.py

조준 연사는 레벨이 오르면 화살이 수십 발로 늘어나므로, 다섯 발짜리 동작에서 되풀이할 조각과
떨어지는 조각, 착지 조각을 잘라 따로 넣습니다.
"""
import os
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
# 그림을 넣을 버전 폴더. CVT_VERSION=1.20.1 처럼 바꿀 수 있습니다.
VERSION = os.environ.get('CVT_VERSION', '1.18.2')
sys.path.insert(0, str(ROOT / 'tools/allies'))
from hero_bbmodel import convert, num, sample  # noqa: E402

ART = ROOT / 'art/v3/bosses'
ASSETS = ROOT / VERSION / 'src/main/resources/assets/changmin_villager_turret'
# 이름: (시작, 끝, 되풀이)
VOLLEY = {'attack2_loop': (0.5, 1.0, True), 'attack2_fall': (1.45, 2.05, False), 'attack2_land': (2.35, 3.4, False)}


def cut(animation, a, b, loop):
    bones = {}
    for name, channels in animation['bones'].items():
        out = {}
        for channel, track in channels.items():
            if loop and name.startswith('quill_') and channel == 'scale':
                continue  # 되풀이하는 동안에는 등의 화살이 줄어들지 않는다
            keys = [(float(t), v) for t, v in track.items()]
            part = [(a, sample(keys, a))] + [k for k in keys if a < k[0] < b] + [(b, sample(keys, b))]
            if loop:  # 끝이 처음과 만나도록 남은 차이를 고르게 나눈다
                gap = [x - y for x, y in zip(part[0][1], part[-1][1])]
                part = [(t, [x + g * (t - a) / (b - a) for x, g in zip(v, gap)]) for t, v in part]
            out[channel] = {f'{t - a:.3f}'.rstrip('0').rstrip('.') if t > a else '0.0': [num(x) for x in v] for t, v in part}
        bones[name] = out
    result = {'animation_length': round(b - a, 3), 'bones': bones}
    if loop:
        result['loop'] = True
    return result


if __name__ == '__main__':
    for boss in ('zombie_boss', 'apostle_of_the_end', 'assassin2'):
        convert(ART, ASSETS, boss)
        # 동작 시간이 끝나면 처음 자세로 풀리므로, 쓰러진 자세는 사라질 때까지 넉넉히 늘려 둔다
        path = ASSETS / f'animations/{boss}.animation.json'
        data = json.loads(path.read_text())
        data['animations']['death']['animation_length'] += 2
        path.write_text(json.dumps(data, separators=(',', ':')))
    path = ASSETS / 'animations/zombie_boss.animation.json'
    data = json.loads(path.read_text())
    for name, (a, b, loop) in VOLLEY.items():
        data['animations'][name] = cut(data['animations']['attack2'], a, b, loop)
    data['animations']['attack2_fall']['animation_length'] = 5  # 땅에 닿을 때까지 떨어지는 자세를 유지한다
    path.write_text(json.dumps(data, separators=(',', ':')))
