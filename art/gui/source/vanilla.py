"""도안 페이지에서만 쓰는 재료 그림. 게임에서는 마인크래프트의 원래 아이콘이 나오므로 게임 폴더에 넣지 않는다."""
from PIL import Image
import random
from icons import I, PAL

def tex(f):
    im = Image.new('RGB', (16, 16)); P = im.load()
    for y in range(16):
        for x in range(16): P[x, y] = f(x, y)
    return im
hx = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
def metal(a, b, c, d):
    a, b, c, d = map(hx, (a, b, c, d))
    return tex(lambda x, y: d if x in (15,) or y in (15,) else a if x == 0 or y == 0 else c if y % 5 == 4 else b)
def cobble():
    R = random.Random(4); pts = [(R.randrange(16), R.randrange(16), R.choice(['8b8b8b', '7a7a7a', '9b9b9b', '858585'])) for _ in range(13)]
    def f(x, y):
        q = sorted((min((x - a - i) ** 2 + (y - b - j) ** 2 for i in (-16, 0, 16) for j in (-16, 0, 16)), c) for a, b, c in pts)
        return hx('5c5c5c') if q[1][0] - q[0][0] < 5 else hx(q[0][1])
    return tex(f)
def amethyst():
    return tex(lambda x, y: hx(['a07ae0', '8257c4', '6a43a8', 'c5a5f5'][((x + y) // 4 + (x - y) // 5) % 4]))
def emerald_block():
    return tex(lambda x, y: hx('1c8f45') if x in (0, 15) or y in (0, 15) else hx('7af0a4') if x in (3, 12) and 3 <= y <= 12 or y in (3, 12) and 3 <= x <= 12 else hx('41d273') if 3 < x < 12 and 3 < y < 12 else hx('2fb35e'))
def planks():
    return tex(lambda x, y: hx('7a5c34') if y % 4 == 3 or (x == (4 if y // 4 % 2 else 11)) else hx('b8945f') if y % 4 == 0 else hx('a78450'))
def pumpkin(face):
    A = ['', '', '', '', '...kk....kk...', '..kkkk..kkkk..', '..kkkk..kkkk..', '', '......kk......', '', '.kk.kkkkkk.kk.', '.kkkkkkkkkkkk.', '..kkk.kk.kkk..', '', '', '']
    return tex(lambda x, y: hx('3a1c05') if face and 1 <= x <= 14 and x - 1 < len(A[y]) and A[y][x - 1] == 'k' else hx('b8640f') if x % 4 == 3 else hx('e8902a') if x % 4 == 1 else hx('d77c1c'))
def pumpkin_top():
    return tex(lambda x, y: hx('6d7a2c') if 6 <= x <= 9 and 6 <= y <= 9 else hx('b8640f') if x % 4 == 3 else hx('dc8622'))
def iso(top, left, right, n=64):
    im = Image.new('RGBA', (n, n)); P = im.load(); u = n / 16; T, L, R = top.load(), left.load(), right.load()
    sh = lambda c, k: tuple(int(v * k) for v in c) + (255,)
    cx, hw, qh, h = n / 2, 7 * u, 3.5 * u, 8 * u; y0 = 1 * u
    for y in range(n):
        for x in range(n):
            a, b = (x + .5 - cx) / hw, (y + .5 - y0) / qh
            p, q = (b + a) / 2, (b - a) / 2
            if 0 <= p < 1 and 0 <= q < 1: P[x, y] = sh(T[int(p * 16), int(q * 16)], 1); continue
            if -1 <= a < 1:
                v = (y + .5 - y0 - qh - (1 - abs(a)) * qh) / h
                if 0 <= v < 1: P[x, y] = sh(L[int((a + 1) * 16), int(v * 16)], .8) if a < 0 else sh(R[int(a * 16), int(v * 16)], .6)
    return im
def big(im): return im.resize((64, 64), 0)
INGOT = '''
.......wwww..
....wwwWWWWg.
.wwwWWWWWWgg.
wWWWWWWWggGG.
gggggWggGGGG.
gWWWgGGGGGG..
gWWWWgGGG....
.gggggG......'''
def items():
    g = lambda i: big(i.img())
    cube = lambda t: iso(t, t, t)
    return dict(
        cobblestone=cube(cobble()), gold_block=cube(metal('fff3a0', 'fbd93f', 'f3c52c', 'c98a1b')), iron_block=cube(metal('ffffff', 'e4e4e4', 'd2d2d2', 'a5a5a5')),
        amethyst_block=cube(amethyst()), snow_block=cube(tex(lambda x, y: hx('ffffff') if (x * 5 + y * 3) % 11 else hx('e6f1f4'))), emerald_block=cube(emerald_block()), planks=cube(planks()),
        carved_pumpkin=iso(pumpkin_top(), pumpkin(1), pumpkin(0)),
        iron=g(I().a(1, 4, INGOT)), gold=g(I().a(1, 4, INGOT, 'wyWogOGO'.replace('Wo', 'Wy').replace('gO', 'gY'))),
        diamond=g(I().a(2, 3, '...cccccc...\n..cwwcccCc..\n.cwwcccccCc.\ncwwcccccccCc\ncCCCCCCCCCCC\n.cccwccccCC.\n..cccwccCC..\n...ccccCC...\n....ccCC....\n.....CC.....')),
        emerald=g(I().a(4, 2, '...nn...\n..nwwn..\n.nwnnnN.\n.nnnnnN.\nnwnnnnNN\nnnnnnnNN\nnnnnnnNN\n.nnnnNN.\n.nnnnNN.\n..nNNN..\n...NN...', 'neNE')),
        xp_bottle=g(I().a(3, 1, '....tt....\n...wwww...\n....cc....\n...cnnc...\n..cnynnc..\n.cnyynnnc.\n.cnnnnyNc.\n.cnnynnNc.\n.cnnnnNNc.\n..cnNNNc..\n...cccc...')),
        rotten_flesh=g(I().a(2, 3, '...ttTT.....\n..tttTTTT...\n.tOttTTnnT..\nttOOtttNnTT.\ntttOttttTTTT\nTttttOOtttTT\n.TTtttOOttT.\n..NnTtttTT..\n..nnTTTTT...\n....TTT.....')))
