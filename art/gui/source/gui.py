"""상점 창과 업그레이드 창 텍스처를 그린다.
   배경 4장(512x256, 창은 왼쪽 위 312x228)과 부품 1장(widgets.png 256x256), 업그레이드 아이콘(16x16)."""
from PIL import Image, ImageDraw
import json, os
import icons

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '../../..')
OUT = os.path.join(ROOT, os.environ.get('CVT_VERSION', '1.18.2'), 'src/main/resources/assets/changmin_villager_turret/textures/gui')
W, H = 312, 228

C = dict(line='2b1a12', w0='d79a5b', w1='b3763d', w2='92592c', w3='6b3f20', pap='ecdcb4', pap1='f8edcd', pap2='d3bd8b', pap3='a88f5f', pap4='dfca9b', slot='c4aa75',
         red='c9483d', red1='de6a55', red2='93302b', cre='f3e7c9', cre2='cdb78a', teal='245a54', teal1='2f6d65', teal2='1a4541', teal3='11302e',
         gold='e9b949', gold1='ffe08a', gold2='a9762a', ink='3a2617', stone='7d8481', stone1='a9b0ab', stone2='565d5b', stone3='363c3b',
         green='4f9b4a', green1='7cc56b', green2='33702f', sky='9fc3c9', sky2='7ea9b0')
C = {k: tuple(int(v[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for k, v in C.items()}


class P:
    def __init__(s, w, h): s.im = Image.new('RGBA', (w, h)); s.d = ImageDraw.Draw(s.im)
    def r(s, x, y, w, h, c): s.d.rectangle((x, y, x + w - 1, y + h - 1), fill=C[c] if isinstance(c, str) else c); return s
    def bevel(s, x, y, w, h, fill, hi, lo, line='line'):
        """바깥선 1칸, 위왼쪽 밝게, 아래오른쪽 어둡게. 모서리 한 칸은 비운다"""
        if line: s.r(x + 1, y, w - 2, h, line).r(x, y + 1, w, h - 2, line)
        s.r(x + 1, y + 1, w - 2, h - 2, lo).r(x + 1, y + 1, w - 3, h - 3, hi).r(x + 2, y + 2, w - 4, h - 4, fill); return s
    def inset(s, x, y, w, h, fill, hi, lo):
        s.r(x, y, w, h, hi).r(x, y, w - 1, h - 1, lo).r(x + 1, y + 1, w - 2, h - 2, fill); return s
    def slot(s, x, y):
        return s.inset(x, y, 18, 18, 'slot', 'pap1', 'pap3')
    def paper(s, x, y, w, h):
        s.r(x, y, w, h, 'line').r(x + 1, y + 1, w - 2, h - 2, 'pap2').r(x + 1, y + 1, w - 3, h - 3, 'pap1').r(x + 2, y + 2, w - 4, h - 4, 'pap'); return s
    def cloth(s, x, y, w, h, trim=True):
        s.r(x, y, w, h, 'line').r(x + 1, y + 1, w - 2, h - 2, 'teal2').r(x + 2, y + 2, w - 4, h - 4, 'teal')
        if trim:
            for a, b, sx, sy in ((x + 3, y + 3, 1, 1), (x + w - 4, y + 3, -1, 1), (x + 3, y + h - 4, 1, -1), (x + w - 4, y + h - 4, -1, -1)):
                for k in range(5): s.r(a + k * sx, b, 1, 1, 'gold2').r(a, b + k * sy, 1, 1, 'gold2')
        return s


def frame(p, top):
    """나무 틀. 판자 이음새는 드물게만 넣는다"""
    p.r(1, top, W - 2, H - top, 'line').r(0, top + 1, W, H - top - 2, 'line')
    p.r(1, top + 1, W - 2, H - top - 2, 'w3').r(1, top + 1, W - 3, H - top - 3, 'w0').r(2, top + 2, W - 4, H - top - 4, 'w1')
    p.r(5, top + 5, W - 10, H - top - 10, 'w3').r(6, top + 6, W - 12, H - top - 12, 'w2')
    for x in range(58, W - 20, 64): p.r(x, H - 5, 1, 3, 'w3')
    for y in range(top + 48, H - 20, 52): p.r(2, y, 3, 1, 'w3').r(W - 5, y + 14, 3, 1, 'w3')
    for x, y in ((0, H - 12), (W - 12, H - 12)):  # 놋쇠 모서리
        f = x > 0
        p.r(x, y, 12, 12, 'line').r(x + 1, y + 1, 10, 10, 'gold2').r(x + 1, y + 1, 9, 9, 'gold1').r(x + 2, y + 2, 8, 8, 'gold')
        p.r(x + 5, y + 5, 2, 2, 'gold2')
        p.r(x + (11 if f else 0), y + 11, 1, 1, (0, 0, 0, 0))


def awning(p):
    """상점 좌판과 같은 빨강, 크림색 차양"""
    n, w = 26, 12
    for i in range(n):
        x, red = i * w, i % 2 == 0
        a, b, c = ('red', 'red1', 'red2') if red else ('cre', 'pap1', 'cre2')
        p.r(x, 3, w, 21, 'line').r(x + 2, 24, w - 4, 2, 'line')
        p.r(x + 1, 24, w - 2, 1, 'line')
        p.r(x, 4, w, 18, a).r(x, 4, 1, 18, b).r(x + 1, 22, w - 2, 1, a).r(x + 2, 23, w - 4, 1, a)
        p.r(x, 17, w, 1, c).r(x + 1, 22, w - 2, 1, c).r(x + 2, 23, w - 4, 1, c)
        p.r(x + 11, 18, 1, 5, 'line')
    p.r(0, 0, W, 4, 'line').r(1, 1, W - 2, 2, 'w1').r(1, 1, W - 2, 1, 'w0')
    p.r(0, 4, 1, 18, 'line').r(W - 1, 4, 1, 18, 'line')


def sign(p, x, y, w, hung=True):
    if hung: p.r(x + 8, y - 3, 2, 5, 'line').r(x + w - 10, y - 3, 2, 5, 'line')
    p.bevel(x, y, w, 18, 'w2', 'w0', 'w3')
    for a in (x + 3, x + w - 5): p.r(a, y + 8, 2, 2, 'gold').r(a + 1, y + 9, 1, 1, 'gold2')


def shop():
    p = P(512, 256); frame(p, 16); awning(p); sign(p, 106, 4, 100); return p


L = {'window': [W, H]}  # 자리표: 도안 페이지와 나중의 코드가 함께 쓴다


def shop_turrets():
    p = shop(); L['turrets'] = {'cards': [], 'card': [61, 42]}
    p.r(7, 45, 191, 176, 'line').r(8, 46, 189, 174, 'w3')
    for i in range(12):
        x, y = 9 + i % 3 * 63, 46 + i // 3 * 44
        if i < 11: L['turrets']['cards'].append([x, y])
        else: p.inset(x, y, 61, 42, 'w3', 'w2', 'line')
    # 오른쪽: 무대와 설명
    p.r(200, 45, 105, 176, 'line'); stage(p, 201, 46, 103, 82)
    p.r(201, 128, 103, 92, 'pap1').r(202, 129, 102, 91, 'pap2').r(202, 129, 101, 90, 'pap')
    L['turrets'].update(stage=[201, 46, 103, 82], info=[205, 132, 95], cost=[205, 175], qty=[205, 199], buy=[246, 199])
    return p


def stage(p, x, y, w, h):
    """터렛 모델이 서는 자리. 벽과 마룻바닥"""
    f = h - 22
    p.r(x, y, w, f, 'teal').r(x, y, w, 2, 'teal3').r(x, y, 2, f, 'teal2').r(x + w - 2, y, 2, f, 'teal2')
    p.r(x + 6, y + 6, w - 12, f - 10, 'teal1').r(x + 7, y + 7, w - 14, f - 12, 'teal')
    p.r(x, y + f - 4, w, 4, 'w3').r(x, y + f - 4, w, 1, 'w1')
    p.r(x, y + f, w, 22, 'w2').r(x, y + f, w, 2, 'w3')
    for k in range(3): p.r(x, y + f + 7 + k * 7, w, 1, 'w3')
    for k, z in ((14, 0), (58, 0), (88, 0), (34, 1), (74, 1), (10, 2), (50, 2), (92, 2)):
        if k < w: p.r(x + k, y + f + 1 + z * 7, 1, 6, 'w3')


TOKENS = 9


def shop_tokens():
    p = shop(); p.r(7, 45, 298, 176, 'line'); L['tokens'] = {'rows': [], 'low': 76, 'to_mid': 98, 'mid': 172, 'to_high': 194, 'high': 268}
    for i in range(TOKENS):
        y = 46 + i * 19
        p.r(8, y, 296, 19, 'pap' if i % 2 == 0 else 'pap4')
        if i % 2 == 0: p.r(8, y, 296, 1, 'pap1')
        L['tokens']['rows'].append(y)
        for x in (76, 172, 268): p.slot(x, y + 1)
    p.r(8, 217, 296, 3, 'w3')
    return p


def shop_barter():
    p = shop(); L['barter'] = {'cell': [146, 25], 'rows': []}
    p.paper(7, 45, 149, 176); p.paper(156, 45, 149, 176)
    def head(x, y): p.r(x + 4, y + 13, 141, 1, 'pap3')
    head(7, 46); head(156, 46); head(156, 129)
    for x, y in [(9, 61 + i * 26) for i in range(6)] + [(158, 61), (158, 87), (158, 144), (158, 170)]:
        L['barter']['rows'].append([x, y])
    L['barter']['heads'] = [[12, 49], [161, 49], [161, 132]]
    return p


def upgrade():
    p = P(512, 256); frame(p, 4)
    # 윗대: 대장간 놋쇠 띠
    p.r(5, 9, W - 10, 18, 'w2').r(5, 26, W - 10, 1, 'w3')
    sign(p, 86, 6, 140, False)
    p.r(7, 28, 86, 193, 'line'); stage(p, 8, 29, 84, 92)
    p.r(8, 121, 84, 99, 'pap1').r(9, 122, 83, 98, 'pap2').r(9, 122, 82, 97, 'pap')
    p.inset(12, 143, 76, 7, 'ink', 'pap1', 'pap3'); p.inset(12, 161, 76, 7, 'ink', 'pap1', 'pap3')
    for i in range(3):
        p.slot(14 + i * 26, 173); p.slot(14 + i * 26, 197)
    p.cloth(95, 44, 210, 125); p.paper(95, 169, 210, 52)
    L['upgrade'] = {'stage': [8, 29, 84, 92], 'name': [12, 125], 'xp': [13, 144, 74, 5], 'hp': [13, 162, 74, 5], 'tokens': [15, 174], 'items': [15, 198],
                    'tabs': [95, 28], 'board': [96, 46, 208, 121], 'detail': [96, 170, 208, 50], 'buy': [[172, 200], [238, 200]]}
    return p


def widgets():
    p = P(256, 256); S = {}
    def put(n, x, y, w, h): S[n] = [x, y, w, h]
    # 탭 (보통, 올림, 선택)
    for i, (f, a, b) in enumerate((('w2', 'w1', 'w3'), ('w1', 'w0', 'w3'), ('pap', 'pap1', 'pap2'))):
        p.bevel(i * 70, 0, 68, 17, f, a, b); put(('tab', 'tab_hover', 'tab_on')[i], i * 70, 0, 68, 17)
    # 카드
    for i, (f, a, b, l) in enumerate((('pap', 'pap1', 'pap2', 'line'), ('pap1', 'cre', 'pap2', 'line'), ('pap1', 'cre', 'gold', 'line'))):
        x = i * 63; p.bevel(x, 20, 61, 42, f, a, b, l); p.r(x + 2, 32, 57, 1, 'pap2')
        if i == 2: p.r(x + 1, 21, 59, 40, 'gold2').r(x + 2, 22, 57, 38, 'gold1').r(x + 3, 23, 55, 36, 'pap1').r(x + 3, 32, 55, 1, 'pap2')
        put(('card', 'card_hover', 'card_on')[i], x, 20, 61, 42)
    # 단추: 초록(사기), 나무(보통), 빨강(확인), 잠김. 3칸 나눠 늘려 그린다
    for i, (n, f, a, b) in enumerate((('buy', 'green', 'green1', 'green2'), ('buy_hover', 'green1', 'cre', 'green2'), ('plain', 'w1', 'w0', 'w3'), ('plain_hover', 'w0', 'gold1', 'w3'),
                                      ('warn', 'red', 'red1', 'red2'), ('warn_hover', 'red1', 'cre', 'red2'), ('off', 'stone', 'stone1', 'stone2'))):
        x, y = i % 4 * 62, 66 + i // 4 * 22
        p.bevel(x, y, 60, 20, f, a, b); p.r(x + 2, y + 17, 56, 1, b); put('btn_' + n, x, y, 60, 20)
    # 테크트리 칸 22x22: 잠김, 살 수 있음, 올림, 배움, 끝까지, 막힌 길
    for i, (n, f, a, b, l) in enumerate((('lock', 'stone2', 'stone', 'stone3', 'line'), ('open', 'w1', 'w0', 'w3', 'line'), ('open_hover', 'w0', 'gold1', 'w3', 'line'),
                                         ('own', 'pap', 'pap1', 'gold2', 'line'), ('max', 'gold', 'gold1', 'gold2', 'line'), ('shut', 'teal2', 'teal1', 'teal3', 'line'))):
        x = i * 24; p.bevel(x, 112, 22, 22, f, a, b, l)
        if n in ('own', 'max'): p.r(x + 1, 113, 20, 20, 'gold2').r(x + 1, 113, 19, 19, 'gold1').r(x + 2, 114, 18, 18, 'gold').r(x + 3, 115, 16, 16, f if n == 'own' else 'cre')
        put('node_' + n, x, 112, 22, 22)
    x = 6 * 24  # 고른 칸 테두리
    for k, l in ((0, 7), (19, 7)):
        p.r(x + k, 110, l, 3, 'line').r(x + k, 133, l, 3, 'line')
    for k in (0, 19): p.r(x, 110 + k, 3, 7, 'line').r(x + 23, 110 + k, 3, 7, 'line')
    for k, l in ((1, 5), (20, 5)): p.r(x + k, 111, l, 1, 'cre').r(x + k, 134, l, 1, 'cre')
    for k in (1, 20): p.r(x + 1, 110 + k, 1, 5, 'cre').r(x + 24, 110 + k, 1, 5, 'cre')
    put('select', x, 110, 26, 26)
    # 작은 자물쇠, 체크, 올릴 수 있음 화살표, 잇는 줄, 거래 화살표, 해골 등
    def art(n, x, y, rows, m):
        for j, r in enumerate(rows.split('/')):
            for i, c in enumerate(r):
                if c != '.': p.r(x + i, y + j, 1, 1, m[c])
        put(n, x, y, max(map(len, rows.split('/'))), rows.count('/') + 1)
    m = dict(k='line', y='gold', Y='gold2', w='gold1', g='green1', G='green2', s='stone1', r='red1', R='red2', c='cre')
    art('lock', 176, 112, '..kkkk../.ksssk../.kskskk./.kkkkkkk/kwyyyyYk/kyykkyYk/kyykkyYk/kyyyyYYk/.kkkkkk.', m)
    art('check', 188, 112, '.......kk/......kgk/.k...kgGk/kgk.kgGk./kggkgGk../.kgggk.../..kgk..../...k.....', m)
    art('up', 200, 112, '...k.../..kgk../.kgggk./kgggggk/kkkgkkk/..kgk../..kkk..', m)
    art('cross', 210, 112, 'kk...kk/krk.krk/.krkrk./..krk../.krkrk./krk.krk/kk...kk', m)
    art('arrow', 220, 112, '.......kk.../.......kkk../kkkkkkkkkkk./kkkkkkkkkkkk/kkkkkkkkkkk./.......kkk../.......kk...', dict(k='pap3'))
    art('arrow_on', 234, 112, '.......kk.../.......kkk../kkkkkkkkkkk./kkkkkkkkkkkk/kkkkkkkkkkk./.......kkk../.......kk...', dict(k='ink'))
    # 잇는 줄: 3칸 두께, 켜짐과 꺼짐. 필요한 길이만큼 늘려 쓴다
    for i, (n, a, b) in enumerate((('link_off', 'teal3', 'teal1'), ('link_on', 'gold2', 'gold'), ('link_shut', 'teal3', 'teal2'))):
        p.r(i * 8, 140, 5, 5, a).r(i * 8 + 1, 141, 3, 3, b); put(n, i * 8, 140, 5, 5)
    # 막대
    for i, (n, a, b, c) in enumerate((('bar_xp', 'green1', 'green', 'green2'), ('bar_hp', 'red1', 'red', 'red2'))):
        y = 150 + i * 7; p.r(0, y, 74, 5, b).r(0, y, 74, 1, a).r(0, y + 4, 74, 1, c); put(n, 0, y, 74, 5)
    # 켜고 끄는 칸
    p.inset(80, 150, 11, 11, 'ink', 'pap1', 'line'); put('box', 80, 150, 11, 11)
    p.inset(94, 150, 11, 11, 'ink', 'pap1', 'line').r(96, 152, 7, 7, 'green1').r(97, 153, 6, 6, 'green'); put('box_on', 94, 150, 11, 11)
    p.slot(110, 150); put('slot', 110, 150, 18, 18)
    # 풍선말 바탕 (9칸 나눠 늘리기)
    p.r(0, 170, 24, 24, 'line').r(1, 171, 22, 22, 'gold2').r(2, 172, 20, 20, 'teal3'); put('tip', 0, 170, 24, 24)
    L['widgets'] = S
    return p


if __name__ == '__main__':
    os.makedirs(OUT + '/upgrade', exist_ok=True)
    B = {f.__name__: f() for f in (shop_turrets, shop_tokens, shop_barter, upgrade, widgets)}
    for n, p in B.items(): p.im.save(f'{OUT}/{n}.png')
    for n, im in icons.draw().items(): im.save(f'{OUT}/upgrade/{n}.png')
    json.dump(L, open(os.path.join(HERE, '../layout.json'), 'w'), ensure_ascii=False, indent=1)
    s = Image.new('RGB', (1272, 1450), (90, 110, 90))
    for i, (n, p) in enumerate(B.items()):
        t = p.im.crop((0, 0, 312, 236) if n != 'widgets' else (0, 0, 256, 200)); t = t.resize((t.width * 2, t.height * 2), 0); s.paste(t, (i % 2 * 636, i // 2 * 480), t)
    s.save('/tmp/gui.png')
