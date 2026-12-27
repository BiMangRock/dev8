"""업그레이드 아이콘(16x16)을 그린다. 바깥선은 자동으로 붙는다."""
from PIL import Image
import math

PAL = dict(w='f6f1e4', W='cfc9bd', g='9c9891', G='625f60', k='2d2829', r='e2543f', R='a3302b', o='f29a3c', O='b7601f',
           y='ffd964', Y='cb9226', n='93cf55', N='4d8a35', c='8fdcea', C='3f93b8', b='5f86db', B='36489c', p='bd90ea',
           P='6f4ab2', m='f795b2', M='b94c76', t='b87e45', T='704627', s='52b89d', S='24705f', e='3ddb79', E='15914a')
PAL = {k: tuple(int(v[i:i + 2], 16) for i in (0, 2, 4)) for k, v in PAL.items()}


class I:
    def __init__(s): s.d = {}
    def px(s, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16: s.d[x, y] = c
        return s
    def a(s, x, y, art, sw=None):
        """글자 그림. sw는 색 바꾸기 (예: 'ry' 는 r을 y로)"""
        m = dict(zip(sw[::2], sw[1::2])) if sw else {}
        for j, row in enumerate(art.strip('\n').split('\n')):
            for i, c in enumerate(row):
                if c not in '. ': s.px(x + i, y + j, m.get(c, c))
        return s
    def disc(s, cx, cy, r, c, hi=None, lo=None):
        for y in range(16):
            for x in range(16):
                dx, dy = x - cx, y - cy
                if dx * dx + dy * dy <= r * r:
                    k = dx + dy
                    s.px(x, y, hi if hi and k < -r * .75 else lo if lo and k > r * .75 else c)
        return s
    def ring(s, cx, cy, r, c, w=1):
        for y in range(16):
            for x in range(16):
                if r - w < math.hypot(x - cx, y - cy) <= r: s.px(x, y, c)
        return s
    def ln(s, x0, y0, x1, y1, c):
        n = max(abs(x1 - x0), abs(y1 - y0)) or 1
        for i in range(n + 1): s.px(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), c)
        return s
    def cut(s, pts):
        for p in pts: s.d.pop(p, None)
        return s
    def img(s):
        im = Image.new('RGBA', (16, 16)); P = im.load()
        for (x, y), c in s.d.items(): P[x, y] = PAL[c] + (255,)
        for y in range(16):
            for x in range(16):
                if (x, y) in s.d: continue
                q = [PAL[s.d[p]] for p in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)) if p in s.d]
                if q:
                    a = min(q, key=sum); P[x, y] = tuple(int(v * .32) for v in a) + (255,)
        return im


HEART = '''
.rr...rr.
rwrr.rrrr
rwrrrrrrR
rrrrrrrrR
rrrrrrrRR
.rrrrrRR.
..rrrRR..
...rRR...
....R....'''
BIGHEART = '''
..rrr...rrr..
.rrrrr.rrrrr.
rrwwrrrrrrrrR
rrwrrrrrrrrrR
rrrrrrrrrrrrR
rrrrrrrrrrrRR
.rrrrrrrrrRR.
..rrrrrrrRR..
...rrrrrRR...
....rrrRR....
.....rRR.....
......R......'''
SHIELD = '''
ggggwwwwww.
gWWWwbbbbg.
gWWWwbbbbg.
gWWWwbbbbg.
gwwwwwwwwg.
gbbbwWWWWg.
gbbbwWWWGg.
.gbbwWWGg..
..gbwWGg...
...gwGg....
....gg.....'''
SWORD = '''
...........ww
..........wWg
.........wWg.
........wWg..
.......wWg...
......wWg....
.t...wWg.....
.tt.wWg......
..ttWg.......
...tt........
..tTtt.......
.tT..tt......
TT...........'''
FIST = '''
..tt.tt.tt.
.tttttttttt
.twttwttwtT
ttttttttttT
ttTtTTtTttT
tttttttttTT
.tttttttTT.
..rrrrrrR..
..rrrrrrR..'''
FLAME = '''
.....r.....
....rr.....
....rrr..r.
.r.rror.rr.
.rrroorrrr.
rrroooorrrr
rrooyyooorr
rrooyyyoorr
rroyywyyorr
.rrywwwyrr.
..rryyyrr..'''
BOLT = '''
.....yyyy
....yyyy.
...yyyy..
..yyyy...
.yyyyyyy.
...yyyy..
..yyyy...
..yyy....
.yyy.....
.yy......
.y.......'''
SKULL = '''
..wwwwwww..
.wwwwwwwww.
wwwwwwwwwwW
wwkkwwwkkwW
wwkkwwwkkwW
wwwwwkwwwwW
.wwwwkwwwW.
..wwwwwwW..
..wkwkwkW..
..wkwkwkW..'''
DROP = '''
....n....
....n....
...nnn...
...nnn...
..nnnnn..
.nwnnnnN.
.nwnnnnN.
nwnnnnnNN
nnnnnnnNN
.nnnnnNN.
..nNNNN..'''
BOOT = '''
.tttttt....
.tWWWWt....
.tttttt....
..ttttT....
..ttttT....
..ttttTt...
..tttttttt.
.tttttttttT
.tttttttttT
.TTTTTTTTTT'''
EYE = '''
....wwwww....
..wwwcccwww..
.wwwcccccwww.
wwwccckkccwww
wwwcckkkccwww
.wwwcccccwww.
..wwwcccwww..
....wwwww....'''
BEE = '''
.cc..cc....
.ccc.ccc...
..cccccc...
.yykyykyk..
yyykyykyyky
ykyykyykyyk
yyykyykyyky
.yykyykyk.k
..y.y.y....'''
HOUR = '''
ttttttttt
.wyyyyyw.
.wwyyyww.
..wwyww..
...wyw...
..wwyww..
.wwwywww.
.wwyyyww.
.wyyyyyw.
ttttttttt'''
GOLEM = '''
.WWWWWWWWW.
WWWWWWWWWWg
WWwwwwwwwWg
WWGGGWGGGWg
WWrrGWGrrWg
WWWWWwWWWWg
WWWWWwWWWWg
WWWWWgWWWWg
WWGGGGGGWWg
.WWWWWWWWg.'''
SNOWG = '''
....wwww...
..wwwwwwww.
.wwwwwwwww.
oowwowwowoO
ooooooooooO
okkoooookkO
ookkoookkoO
oooooooooOO
okoyokoyokO
.okkkkkkkO.
..OOOOOOO..'''
FLASK = '''
....tt....
...wwww...
....cc....
....cc....
...cppc...
..cppppc..
.cpwppppc.
.cpwpppPc.
.cpppppPc.
..cpPPPc..
...cccc...'''
CLOUD = '''
.....WWWW....
..WWwwwwwWW..
.WwwwwwwwwwW.
WwwwwwwwwwwwW
WwwwwwwwwwwwW
.gggggggggggg'''
ANVIL = '''
gggggggggggg.
gWWWWWWWWWWgg
.GgggggggGG..
....gggG.....
....gggG.....
...gggggG....
..gWWWWggG...
.ggggggggGG..'''
BRICK = '''
rrRrrrRrrrRrr
RRRRRRRRRRRRR
rRrrrRrrrRrrr
RRRRRRRRRRRRR
rrRrrrRrrrRrr
RRRRRRRRRRRRR
rRrrrRrrrRrrr
RRRRRRRRRRRRR
rrRrrrRrrrRrr'''
TRI = '''
........c..c
.......cc.cc
......cc.cc.
......ccccccc
.......cccc
......Cccc.
.....C..c..
....C......
...C.......
..C........
.C.........
C..........'''
BOOK = '''
.PPPPPPPPPP
PppppppppPw
PpppyypppPw
PppyyyyppPw
PppyyyyppPw
PpppyypppPw
PppppppppPw
PppppppppPw
PPPPPPPPPPw
.wwwwwwwwww'''
HIVE = '''
....tt....
..yyyyyy..
.yyyyyyyY.
.YYYYYYYY.
yyyyyyyyyY
yyykkkyyyY
YYYkkkYYYY
yyykkkyyyY
.yyyyyyyY.
.YYYYYYYY.
..yyyyyY..'''
BELL = '''
.....tt....
....yyyy...
...yywyyY..
...yywyyY..
..yywyyyyY.
..yywyyyyY.
..yywyyyyY.
.yyyyyyyyyY
.YYYYYYYYYY
....kkk....'''
FEATHER = '''
.........www
.......wwwWw
.....wwwwWw.
....wwwwWww.
...wwwwWwww.
..wwwwWwww..
..wwwWwww...
.wwwWwww....
.wwWww......
..W.........
.W..........
W...........'''


def plus(i, x, y, c='n'):
    return i.a(x - 1, y - 1, '..n..\n..n..\nnnnnn\n..n..\n..n..'.replace('n', c))


def up_arrow(i, x, y, c='w', d='t'):
    """위로 나는 화살 하나"""
    return i.a(x, y, f'.{c}.\n{c}{c}{c}\n.{d}.\n.{d}.\n.{d}.\n.{d}.\nr{d}r\nr.r')


def spikes(i, cx, cy, r, c):
    for k in range(8):
        a = k * math.pi / 4
        i.px(round(cx + math.cos(a) * r), round(cy + math.sin(a) * r), c)
    return i


def flake(i, cx, cy, r, c='c', h='w'):
    for k in range(4):
        a = k * math.pi / 4; q = r if k % 2 == 0 else r * .72
        dx, dy = round(math.cos(a) * q), round(math.sin(a) * q)
        i.ln(cx - dx, cy - dy, cx + dx, cy + dy, h if k % 2 == 0 else c)
    if r > 4:
        for sx, sy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for z in (-1, 1): i.px(cx + sx * (r - 1) + (z if sx == 0 else 0), cy + sy * (r - 1) + (z if sy == 0 else 0), c)
    return i.px(cx, cy, c)


def clock(rim='y', lo='Y', hand='r'):
    return I().disc(7.5, 7.5, 6.6, rim, 'w', lo).disc(7.5, 7.5, 4.8, 'w').ln(7, 7, 7, 4, 'k').ln(8, 8, 10, 8, hand).px(7, 8, 'k').px(8, 7, 'k')


def target(a='r'):
    return I().disc(7.5, 7.5, 6.6, a).disc(7.5, 7.5, 4.9, 'w').disc(7.5, 7.5, 3.2, a).disc(7.5, 7.5, 1.2, 'y')


def golem(crown=None):
    i = I().a(2, 3, GOLEM)
    return i.a(3, 1, 'r.rr.rr.r\nrrrrrrrrr'.replace('r', crown)) if crown else i


ICONS = {
    # 공통
    'reload': clock(), 'damage': I().a(1, 1, SWORD), 'health': I().a(1, 2, BIGHEART),
    'regen': plus(I().a(1, 1, HEART), 11, 11, 'n'), 'invuln': I().a(3, 2, SHIELD),
    'speed': I().a(5, 4, 'rr...w..\nrrr..ww.\ntttttwww\nTTTTTwwW\nRRR..wW.\nRR...W..').ln(1, 5, 3, 5, 'c').ln(0, 7, 3, 7, 'c').ln(1, 9, 3, 9, 'c'),
    'range': target(), 'xp': I().disc(7.5, 7.5, 6.3, 'n', 'y', 'N').disc(7, 7, 2.6, 'y').px(6, 6, 'w').px(7, 6, 'w').px(6, 7, 'w'),
    'poison': I().a(3, 2, DROP), 'wither': I().a(2, 3, SKULL, 'wGWkkr'), 'slowness': flake(I().a(1, 2, BOOT), 11, 5, 3),
    'weakness': I().a(1, 1, SWORD).cut([(6, 8), (7, 7), (7, 8), (8, 7), (6, 7), (8, 6), (7, 6), (8, 8), (9, 6)]),
    # 사격
    'arrow_count': plus(up_arrow(up_arrow(I(), 2, 4), 7, 2), 12, 12),
    'pattern_single': I().a(6, 2, '..w..\n.www.\nwwwww\n..t..\n..t..\n..t..\n..t..\n..t..\nr.t.r\nrrtrr\nr...r'),
    'pattern_fan': I().ln(7, 13, 7, 3, 't').ln(6, 13, 2, 6, 't').ln(8, 13, 12, 6, 't').a(6, 1, '.w.\nwww').a(1, 4, 'ww\nw.').a(12, 4, 'ww\n.w').a(5, 12, 'rrrrr\n.rrr.'),
    'pattern_burst': I().a(1, 5, 'w....w....w..\nww...ww...ww.\n.ww...ww...ww\n.wW...wW...wW\nwW...wW...wW.\nW....W....W..').ln(2, 2, 11, 2, 't').ln(2, 13, 11, 13, 't'),
    'knockback': I().a(3, 4, FIST).ln(1, 2, 2, 3, 'y').ln(7, 1, 7, 2, 'y').ln(13, 2, 12, 3, 'y'),
    'heavy': I().a(4, 1, '...ww...\n..wwww..\n.wwwwWW.\nwwwwwWWW\n..ttTT..\n..ttTT..\n..ttTT..\n..ttTT..\n..ttTT..\n.rttTTR.\nrrttTTRR\nrr.tT.RR\nr......R'),
    'vacuum': I().a(2, 2, FEATHER), 'pass_blocks': I().a(1, 3, BRICK).ln(1, 7, 10, 7, 'w').a(9, 5, 'w..\nww.\nwww\nww.\nw..').ln(1, 6, 8, 6, 'k').ln(1, 8, 8, 8, 'k'),
    'see_walls': I().a(1, 4, EYE), 'automation': None,
    # 삼지창
    'trident_count': I().a(3, 3, TRI).ln(1, 9, 7, 3, 'C').a(6, 1, 'cc\ncc'), 'pierce': I().ring(9.5, 7.5, 5, 'r', 1.4).ln(1, 7, 14, 7, 'c').ln(1, 8, 10, 8, 'C').px(13, 6, 'c').px(13, 8, 'c').px(12, 6, 'c').px(12, 8, 'c').px(12, 5, 'c').px(12, 9, 'c'),
    'lightning': I().a(3, 2, BOLT), 'pattern_focus': I().a(3, 1, 'c.c.c\nc.c.c\nccccc\n.ccc.\n..C..\n..C..\n..C..\n..C..\n..C..\n..C..\n..C..\n..C..\n..C..'),
    'pattern_tri_fan': I().ln(7, 13, 7, 3, 'C').ln(6, 13, 2, 6, 'C').ln(8, 13, 12, 6, 'C').a(6, 1, 'c.c\nccc').a(1, 4, 'cc\nc.\ncc').a(12, 4, 'cc\n.c\ncc'),
    # 탱커
    'taunt': I().a(2, 3, BELL), 'taunt_reload': None, 'thorns': spikes(I().disc(7.5, 7.5, 4.6, 'N', 'n', 'N'), 7.5, 7.5, 6.6, 'w').a(5, 5, 'n..n\n.nn.\n.nn.\nn..n'),
    'reduction': I().a(3, 2, SHIELD, 'bgWgwW').px(5, 4, 'k').px(10, 4, 'k').px(5, 9, 'k').px(9, 9, 'k'), 'golden_heart': I().a(1, 2, BIGHEART, 'ryRY'),
    # 치유
    'heal': I().a(4, 1, HEART).a(2, 10, '..tttt....\nttttttttt.\n.TTTTTTTTT'), 'overheal': I().a(3, 2, SHIELD, 'gYbyWywy').a(4, 4, '.r.r.\nrrrrr\n.rrr.\n..r..'),
    'aoe_heal': I().ring(7.5, 7.5, 6.8, 'n', 1.3).a(3, 4, HEART), 'cleanse': I().a(3, 3, DROP, 'ncNC').a(11, 1, '.w.\nwww\n.w.'),
    # 번개
    'stun': I().a(1, 2, '......y......\n.....yyy.....\n.....ywy.....\nyyyyyywyyyyyy\n.yyyywwyyyyY.\n..yyyyyyyyY..\n...yyyyyyY...\n...yyyyyyY...\n..yyyyYyyyY..\n..yyY...YyY..\n.yY.......YY.'),
    'charge': I().a(3, 1, '...WWWW...\ngggggggggg\ngkkkkkkkkg\ngkkkkkykkg\ngkkkkyykkg\ngkkkyykkkg\ngkkyyyyykg\ngkkkkyykkg\ngkkkyykkkg\ngkkkykkkkg\ngkkkkkkkkg\ngbbbbbbbbg\ngggggggggg'),
    'storm': I().a(1, 2, CLOUD, 'wgWggG').a(5, 7, '..yyy\n.yyy.\nyyyyy\n..yy.\n.yy..\n.y...'), 'storm_time': I().a(1, 1, CLOUD, 'wgWggG').ln(4, 8, 2, 12, 'y').ln(8, 8, 6, 13, 'y').ln(12, 8, 10, 12, 'y'),
    'storm_range': I().ring(7.5, 7.5, 6.8, 'b', 1.3).a(5, 3, '..yyy\n.yyy.\nyyyyy\n..yy.\n.yy..\n.y...'),
    # 플라즈마
    'orb_size': I().disc(7.5, 7.5, 6.4, 'P', 'p', 'P').disc(7.5, 7.5, 4, 'p').disc(7, 7, 2, 'w'), 'orb_power': spikes(I().disc(7.5, 7.5, 4, 'p', 'w', 'P').disc(7.5, 7.5, 1.6, 'w'), 7.5, 7.5, 6.6, 'm'),
    'orb_split': I().disc(3.5, 8, 2.6, 'p', 'w', 'P').disc(11.5, 8, 2.6, 'p', 'w', 'P').disc(7.5, 3.8, 2.6, 'p', 'w', 'P').ln(7, 14, 7, 9, 'P').ln(6, 14, 4, 12, 'P').ln(9, 14, 11, 12, 'P'),
    # 벌
    'sting': I().a(2, 2, 'yyy........\nyykk.......\nykkyy......\n.kyyyk.....\n..yykkW....\n...kkWWw...\n....WWww...\n.....wwww..\n.......www.\n.........ww\n..........w'), 'bee_health': I().a(2, 3, BEE).a(9, 8, '.r.r.\nrrrrr\nrrrrR\n.rRR.\n..R..'),
    'lifetime': I().a(3, 3, HOUR), 'bee_count': I().a(3, 2, HIVE), 'summon_time': clock('n', 'N'),
    # 골렘
    'summon_iron': golem(), 'summon_snow': I().a(2, 3, SNOWG), 'flame': I().a(2, 3, FLAME), 'weight': I().a(1, 4, ANVIL),
    'giant_guard': golem('y'), 'giant_break': golem('r'), 'slam': I().a(3, 1, '..gggggg.\n..gWWWWg.\n..gWWWWg.\n..gggggG.\n....tt...\n....tt...').ln(1, 10, 14, 10, 't').ln(1, 11, 14, 11, 'T').ln(7, 10, 5, 13, 'k').ln(8, 10, 11, 13, 'k').ln(1, 12, 3, 12, 'T').ln(7, 12, 8, 13, 'T').ln(12, 12, 14, 12, 'T').px(1, 8, 'y').px(14, 8, 'y'),
    'enchant_all': I().a(2, 3, BOOK),
    'potion': I().a(3, 2, FLASK, 'pnPN'), 'potion_weak': I().a(3, 2, FLASK, 'pgPG'), 'potion_wither': I().a(3, 2, FLASK, 'pPPkwr'), 'potion_rage': I().a(3, 2, FLASK, 'prPRwy'),
    'throw_speed': None, 'frost': flake(I(), 7, 7, 6), 'freeze': I().a(2, 2, 'cccccccccccc\ncwwccccccccC\ncwccccwccccC\ncccccwccccwC\nccccwccccwcC\ncccccccccwcC\nccwccccccccC\ncwcccccwcccC\nccccccwccccC\ncccccwcccccC\nccccccccccCC\nCCCCCCCCCCCC'),
    'blizzard': flake(flake(I().a(1, 1, CLOUD, 'wcWwgC'), 4, 10, 2), 11, 11, 2), 'move_speed': I().a(3, 3, BOOT).ln(1, 5, 2, 5, 'c').ln(1, 8, 3, 8, 'c').ln(1, 11, 2, 11, 'c'),
}
g = I().disc(7.5, 7.5, 5, 'g', 'W', 'G')
for k in range(8):
    a = k * math.pi / 4
    for r in (5.6, 6.6):
        x, y = 7.5 + math.cos(a) * r, 7.5 + math.sin(a) * r
        for q in ((0, 0), (-.6, -.6)): g.px(round(x + q[0]), round(y + q[1]), 'g')
ICONS['automation'] = g.cut([(7, 7), (8, 7), (7, 8), (8, 8)]).ring(7.5, 7.5, 2.4, 'G', 1.2)
ICONS['taunt_reload'] = clock('o', 'O')
ICONS['throw_speed'] = clock('c', 'C', 'b')


def draw(): return {k: v.img() for k, v in ICONS.items()}


if __name__ == '__main__':
    d = draw(); n = len(d); print(n)
    s = Image.new('RGB', (12 * 100, (n + 11) // 12 * 100), (52, 84, 78))
    from PIL import ImageDraw
    q = ImageDraw.Draw(s)
    for i, (k, im) in enumerate(d.items()):
        t = im.resize((80, 80), 0); s.paste(t, (i % 12 * 100 + 10, i // 12 * 100 + 2), t); q.text((i % 12 * 100 + 6, i // 12 * 100 + 84), k, fill='white')
    s.save('/tmp/icons.png')
