"""보상 도안을 게임 파일로 옮긴다. 도안이 바뀌면 다시 돌린다.

사용법: python3 tools/rewards/make_assets.py <reward-items 도안 폴더>
만드는 것: geo, animations, textures, blockstates, models, loot_tables, tags, recipes
"""
import json, os, shutil, sys
import numpy as np
from PIL import Image

SRC = sys.argv[1]
MOD = 'changmin_villager_turret'
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources')
ASSETS, DATA = os.path.join(ROOT, 'assets', MOD), os.path.join(ROOT, 'data', MOD)

STATUES = ['statue_' + s for s in 'golden_apple diamond_heart sleeping_golem boss_helmet legend_sword creeper golden_totem merchant_bust'.split()]
MINIS = ['mini_statue_' + s for s in 'villager trident tanker totem lightning plasma bee iron_golem snow_golem resource resource_easy'.split()]
# 뼈가 움직이는 블록 (전용 렌더러)
PROPS = STATUES + MINIS + ['gold_coin_pile', 'gold_lantern', 'gold_guardian_statue', 'diamond_cluster', 'diamond_throne',
                           'brilliant_diamond', 'golden_throne', 'revival_bell', 'victory_flag_1', 'victory_flag_2', 'victory_flag_3']
# 많이 쌓는 블록은 움직이지 않는 모델로 구워 가볍게 한다
CARVED = {'carved_gold_block': 'minecraft:gold_ingot', 'carved_diamond_block': 'minecraft:diamond'}
CHESTS = ['reward_chest_' + s for s in 'wood iron gold amethyst'.split()]
# 창에서는 16x16 아이콘, 손과 땅에서는 입체 모델
FLAT = ['universal_token_low', 'universal_token_mid', 'universal_token_high', 'golden_key', 'courage_medal', 'treasure_sack',
        'boss_horn', 'apostle_crown', 'hero_ticket_healer', 'hero_ticket_goddess'] + CHESTS
SCENE = ['drop_coin', 'drop_ingot', 'drop_diamond', 'golden_cloud', 'emerald', 'condensed_emerald']


def write(base, path, value):
    path = os.path.join(base, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(value, f, ensure_ascii=False, indent=1)
        f.write('\n')


def copy_model(name):
    for suffix, folder in (('.geo.json', 'geo'), ('.animation.json', 'animations'), ('.png', 'textures/entity'),
                           ('_glowmask.png', 'textures/entity'), ('_shine.png', 'textures/entity')):
        src = os.path.join(SRC, '모델', name + suffix)
        if not os.path.exists(src):
            continue
        dst = os.path.join(ASSETS, folder, name + suffix)
        if suffix.endswith('.json'):
            with open(src, encoding='utf-8') as f, open(dst, 'w', encoding='utf-8') as out:
                json.dump(json.load(f), out, ensure_ascii=False, separators=(',', ':'))
        else:
            Image.open(src).convert('RGBA').save(dst)


def rotation(deg):
    x, y, z = np.radians(deg)
    cx, sx, cy, sy, cz, sz = np.cos(x), np.sin(x), np.cos(y), np.sin(y), np.cos(z), np.sin(z)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def bake_obj(name):
    """쉬는 자세의 상자를 OBJ 하나로 굽는다. 다른 상자에 완전히 묻힌 면은 뺀다."""
    with open(os.path.join(SRC, '모델', name + '.geo.json'), encoding='utf-8') as f:
        geo = json.load(f)['minecraft:geometry'][0]
    tw, th = geo['description']['texture_width'], geo['description']['texture_height']
    boxes = []
    for bone in geo['bones']:
        if bone['name'].startswith('spark'):
            continue
        # 도안 형식은 X가 뒤집혀 있고 X, Y 회전의 부호가 반대다
        pivot = np.array(bone['pivot']) * [-1, 1, 1]
        r = bone.get('rotation', [0, 0, 0])
        rot = rotation([-r[0], -r[1], r[2]])
        for c in bone.get('cubes', []):
            i = c.get('inflate', 0)
            w, h, d = c['size']
            lo = np.array([-c['origin'][0] - w, c['origin'][1], c['origin'][2]], float)
            boxes.append((lo - i, lo + [w, h, d] + np.array([i, i, i]), c['uv'], (w, h, d), pivot, rot))
    world = []
    for lo, hi, *_, pivot, rot in boxes:
        pts = np.array([rot @ (np.array([a, b, c]) - pivot) + pivot for a in (lo[0], hi[0]) for b in (lo[1], hi[1]) for c in (lo[2], hi[2])])
        world.append((pts.min(0), pts.max(0)))
    lows, highs = np.array([w[0] for w in world]), np.array([w[1] for w in world])
    out, v, vt, vn = [f'# {name}', f'mtllib {name}.mtl', 'usemtl all'], 1, 1, 1
    count = 0
    for index, (lo, hi, (u, t), (w, h, d), pivot, rot) in enumerate(boxes):
        x0, y0, z0 = lo
        x1, y1, z1 = hi
        # 면마다: 법선, 네 꼭짓점(왼쪽 위, 오른쪽 위, 오른쪽 아래, 왼쪽 아래), 그림 자리
        faces = [
            ((0, 0, -1), [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (u + d, t + d, u + d + w, t + d + h)),
            ((0, 0, 1), [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (u + 2 * d + w, t + d, u + 2 * d + 2 * w, t + d + h)),
            ((1, 0, 0), [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (u, t + d, u + d, t + d + h)),
            ((-1, 0, 0), [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (u + d + w, t + d, u + 2 * d + w, t + d + h)),
            ((0, 1, 0), [(x1, y1, z1), (x0, y1, z1), (x0, y1, z0), (x1, y1, z0)], (u + d, t, u + d + w, t + d)),
            ((0, -1, 0), [(x1, y0, z0), (x0, y0, z0), (x0, y0, z1), (x1, y0, z1)], (u + d + w, t, u + d + 2 * w, t + d)),
        ]
        for normal, corners, (u0, v0, u1, v1) in faces:
            n = rot @ np.array(normal, float)
            p = np.array([rot @ (np.array(c) - pivot) + pivot for c in corners])
            # 면을 9x9로 나눠 살짝 바깥 점이 모두 다른 상자 안이면 보이지 않는 면
            s = (np.arange(9) + .5) / 9
            grid = np.array([p[0] + (p[1] - p[0]) * a + (p[3] - p[0]) * b for a in s for b in s]) + n * .02
            inside = np.all((grid[:, None] > lows - 1e-4) & (grid[:, None] < highs + 1e-4), axis=2)
            inside[:, index] = False
            if inside.any(1).all():
                continue
            e = .08
            uv = [(u0 + e, v0 + e), (u1 - e, v0 + e), (u1 - e, v1 - e), (u0 + e, v1 - e)]
            # 32칸 = 1블록, 가운데가 원점이라 반 블록 옮긴다
            out += ['v %.5f %.5f %.5f' % (q[0] / 32 + .5, q[1] / 32, q[2] / 32 + .5) for q in p]
            out += ['vt %.6f %.6f' % (a / tw, 1 - b / th) for a, b in uv]
            out.append('vn %.4f %.4f %.4f' % tuple(n))
            # 보는 쪽에서 반시계 방향이 앞면
            order = [0, 1, 2, 3]
            if np.dot(np.cross(p[1] - p[0], p[2] - p[0]), n) < 0:
                order = [3, 2, 1, 0]
            out.append('f ' + ' '.join(f'{v + k}/{vt + k}/{vn}' for k in order))
            v += 4
            vt += 4
            vn += 1
            count += 1
    path = os.path.join(ASSETS, 'models', 'block', name)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path + '.obj', 'w') as f:
        f.write('\n'.join(out) + '\n')
    with open(path + '.mtl', 'w') as f:
        f.write('newmtl all\nmap_Kd #all\n')
    tex = os.path.join(ASSETS, 'textures', 'block')
    os.makedirs(tex, exist_ok=True)
    Image.open(os.path.join(SRC, '모델', name + '.png')).convert('RGBA').save(os.path.join(tex, name + '.png'))
    print(name, len(boxes), '상자 ->', count, '면')


def loot(name, entry=None):
    pool = {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{MOD}:{name}'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}
    write(DATA, f'loot_tables/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [entry or pool]})


for name in PROPS + FLAT + SCENE:
    copy_model(name)
for name in PROPS:
    dust = 'minecraft:block/diamond_block' if 'diamond' in name else 'minecraft:block/gold_block'
    write(ASSETS, f'blockstates/{name}.json', {'variants': {'': {'model': f'{MOD}:block/{name}'}}})
    write(ASSETS, f'models/block/{name}.json', {'textures': {'particle': dust}})
    write(ASSETS, f'models/item/{name}.json', {'parent': 'builtin/entity', 'gui_light': 'front'})
    if name != 'revival_bell':
        loot(name)
loot('revival_bell')
for name in FLAT:
    icon = os.path.join(ASSETS, 'textures', 'item', name + '.png')
    Image.open(os.path.join(SRC, '아이콘', name + '.png')).convert('RGBA').save(icon)
    if name in CHESTS:
        os.remove(icon)      # 상자는 아이템이 아니라 땅에 떨어지는 물체다
        continue
    write(ASSETS, f'models/item/{name}.json', {
        'loader': 'forge:separate-perspective', 'gui_light': 'front',
        'base': {'parent': 'builtin/entity'},
        'perspectives': {'gui': {'loader': 'forge:item-layers', 'gui_light': 'front', 'textures': {'layer0': f'{MOD}:item/{name}'}}}})
for name, ore in CARVED.items():
    bake_obj(name)
    write(ASSETS, f'blockstates/{name}.json', {'variants': {'': {'model': f'{MOD}:block/{name}'}}})
    write(ASSETS, f'models/block/{name}.json', {
        'parent': 'minecraft:block/block', 'loader': 'forge:obj', 'model': f'{MOD}:models/block/{name}.obj', 'flip-v': True,
        'textures': {'all': f'{MOD}:block/{name}', 'particle': 'minecraft:block/' + ('gold_block' if 'gold' in name else 'diamond_block')}})
    write(ASSETS, f'models/item/{name}.json', {'parent': f'{MOD}:block/{name}'})
loot('carved_gold_block')
write(DATA, 'recipes/gold_ingot_from_carved_gold_block.json', {
    'type': 'minecraft:smelting', 'ingredient': {'item': f'{MOD}:carved_gold_block'}, 'result': 'minecraft:gold_ingot', 'experience': 0.1, 'cookingtime': 200})
silk = {'condition': 'minecraft:match_tool', 'predicate': {'enchantments': [{'enchantment': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}
loot('carved_diamond_block', {'rolls': 1, 'entries': [{'type': 'minecraft:alternatives', 'children': [
    {'type': 'minecraft:item', 'name': f'{MOD}:carved_diamond_block', 'conditions': [silk]},
    {'type': 'minecraft:item', 'name': 'minecraft:diamond'}]}]})
write(os.path.join(ROOT, 'data', 'minecraft'), 'tags/blocks/mineable/pickaxe.json', {'replace': False, 'values': [f'{MOD}:{n}' for n in PROPS + list(CARVED)]})
