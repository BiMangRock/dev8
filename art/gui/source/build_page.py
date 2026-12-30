"""art/gui/page 의 자료(그림 모음, 터렛 모델, 글꼴)를 만든다. gui.py를 먼저 실행한다."""
from PIL import Image
import base64, io, json, os, re, subprocess, sys
import vanilla
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, '../../..'); PAGE = os.path.join(HERE, '../page')
TEX = os.path.join(ROOT, os.environ.get('CVT_VERSION', '1.18.2'), 'src/main/resources/assets/changmin_villager_turret/textures')
TURRETS = ['villager_turret', 'resource_villager', 'resource_villager_easy', 'healer_turret', 'bee_summoner_turret', 'trident_turret', 'plasma_wizard', 'tanker_turret', 'lightning_wizard', 'iron_golem_turret', 'snow_golem_turret']

def atlas():
    ims = {n: Image.open(f'{TEX}/gui/{n}.png') for n in ('shop_turrets', 'shop_tokens', 'shop_barter', 'upgrade')}
    ims = {n: i.crop((0, 0, 312, 228)) for n, i in ims.items()}
    ims['widgets'] = Image.open(f'{TEX}/gui/widgets.png')
    for f in sorted(os.listdir(f'{TEX}/gui/upgrade')): ims['u/' + f[:-4]] = Image.open(f'{TEX}/gui/upgrade/{f}')
    for f in sorted(os.listdir(f'{TEX}/item')):
        if re.search(r'point_token|turret_spawn_egg|wizard_spawn_egg|resource_villager.*egg|condensed', f): ims['i/' + f[:-4]] = Image.open(f'{TEX}/item/{f}')
    for n, i in vanilla.items().items(): ims['v/' + n] = i
    A = Image.new('RGBA', (1024, 1024)); m = {}; x = y = h = 0
    for n, i in sorted(ims.items(), key=lambda t: -t[1].height):
        i = i.convert('RGBA')
        if x + i.width > 1024: x, y, h = 0, y + h + 2, 0
        A.paste(i, (x, y)); m[n] = [x, y, i.width, i.height]; x += i.width + 2; h = max(h, i.height)
    A.crop((0, 0, 1024, y + h)).save(f'{PAGE}/atlas.png'); return m

def model(n):
    j = json.load(open(f'{ROOT}/art/turrets/{n}.bbmodel')); el = {e['uuid']: e for e in j['elements']}; G, Q, ids = [], [], {}
    def walk(o, parent):
        ids[o['uuid']] = o['name']; G.append(dict(name=o['name'], parent=parent, pivot=o['origin'], rot=o.get('rotation', [0, 0, 0])))
        for c in o['children']:
            if isinstance(c, dict): walk(c, o['name']); continue
            e = el[c]; assert not any(e.get('rotation', [0, 0, 0])) and not e.get('mirror_uv'), (n, e['name'])
            Q.append(dict(group=o['name'], org=e['from'], size=[b - a for a, b in zip(e['from'], e['to'])], uv=e['uv_offset'], infl=e.get('inflate', 0)))
    for o in j['outliner']: walk(o, None)
    S = dict(rotation=(-1, -1, 1), position=(-1, 1, 1), scale=(1, 1, 1)); A = {}
    for a in j['animations']:
        if a['name'] not in ('idle', 'cheer'): continue
        T = {}
        for k, v in a['animators'].items():
            for f in v['keyframes']:
                d = f['data_points'][0]; T.setdefault(v['name'], {}).setdefault(f['channel'], []).append([round(f['time'], 3)] + [round(float(d[c]) * s, 3) + 0 for c, s in zip('xyz', S[f['channel']])])
        for t in T.values():
            for c in t.values(): c.sort()
        A[a['name']] = dict(length=a['length'], tracks=T)
    img = lambda p: 'data:image/png;base64,' + base64.b64encode(open(p, 'rb').read()).decode()
    r = j['resolution']; return dict(tw=r['width'], th=r['height'], groups=G, cubes=Q, anim=A, tex=img(f'{TEX}/entity/{n}.png'), glow=img(f'{TEX}/entity/{n}_glowmask.png'))

if __name__ == '__main__':
    os.makedirs(PAGE, exist_ok=True)
    L = json.load(open(f'{HERE}/../layout.json')); m = atlas()
    open(f'{PAGE}/data.js', 'w').write('const LAYOUT=' + json.dumps(L, separators=(',', ':')) + ';\nconst ATLAS=' + json.dumps(m, separators=(',', ':')) + ';\n')
    open(f'{PAGE}/models.js', 'w').write('const MODELS={\n' + ',\n'.join(f'"{n}":' + json.dumps(model(n), separators=(',', ':')) for n in TURRETS) + '};\n')
    for a, b in (('시장', 'market'), ('전투', 'battle')):
        i = Image.open(f'{ROOT}/design/shop-mobs/장면_{a}.png').convert('RGB'); i.resize((1600, 900), Image.LANCZOS).save(f'{PAGE}/{b}.jpg', quality=82)
    t = ''.join(sorted(set(open(f'{PAGE}/page.js').read() + open(f'{PAGE}/upgrades.js').read()))) if os.path.exists(f'{PAGE}/page.js') else 'a'
    open('/tmp/chars.txt', 'w').write(t)
    subprocess.run([sys.executable, '-m', 'fontTools.subset', '/usr/share/fonts/opentype/unifont/unifont.otf', '--text-file=/tmp/chars.txt', '--flavor=woff2', f'--output-file={PAGE}/unifont-part.woff2'], check=True)
