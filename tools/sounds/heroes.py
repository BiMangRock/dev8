"""영웅 목소리와 스킬 소리의 재료. 한 줄이 소리 하나이고, 함수가 여럿이면 게임에서 번갈아 납니다."""
import numpy as np
import pyworld as pw
from synth import *

ITEMS = []
RPG, WET, BRK, MET = "80-cc0-rpg-sfx", "40-cc0-water-splash-slime-sfx", "75-cc0-breaking-falling-hit-sfx", "100-cc0-metal-and-wood-sfx"
FEM, VN, CHEER = "female-rpg-voice-starter-pack", "voice-clip-packs-for-visual-novels-and-rpgs", "female-warrior-cheer"
SWD, DEM, CHANT, WING = "20-sword-sound-effects-attacks-and-clashes", "demon-voice", "creepy-incoherent-chanting", "large-wings-flap"
SHORTS = os.environ.get("VOICES_DIR", "/tmp/voices-female")      # 쇼츠와 같이 쓰는 맞는 소리 폴더


def S(key, ko, en, *makes, loud=-17.0):
    ITEMS.append(dict(key=key, ko=ko, en=en, makes=makes, loud=loud))


# ---------- 재료 ----------
def chord(fs, step=0.07, d=1.0, ring=0.35, kind=BAR):
    return mix(*[(i * step, 1 - 0.05 * i, bell(f, d, ring, kind)) for i, f in enumerate(fs)])


def sparkle(d=0.8, lo=2500, hi=7000, n=14, up=True):
    t = np.sort(rng_().uniform(0, d * 0.75, n))
    f = np.geomspace(lo, hi, n) * rng_().uniform(0.9, 1.1, n)
    return mix(*[(a, rng_().uniform(0.3, 1), bell(b, 0.35, 0.08)) for a, b in zip(t, f if up else f[::-1])])


def rng_():
    import synth
    return synth.rng


def whoosh(d=0.35, f=(500, 2400, 700), bw=1.6, peak=0.45):
    return noise(d, [(0, f[0]), (peak, f[1]), (1, f[2])], bw, swell(d, peak))


def boom(d=1.0, f=(110, 32), g=1.0):
    return mix((0, 1.4 * g, thump(f[0], f[1], d, 5)), (0, 1.1, noise(d, (1800, 120), 2.6, ad(d, 0.002, 7), 0.4)),
               (0, 0.5, crackle(d * 0.7, 45, (2500, 700), ad(d * 0.7, 0.002, 5), 0.01)))


def clank(f=420, d=0.8, ring=0.25):
    return mix((0, 1, modal(d, [f * k for k in METAL], [ring / (1 + 0.35 * i) for i in range(9)])), (0, 0.6, noise(0.05, 3000, 2.5)),
               (0, 0.5, thump(190, 80, 0.12)))


def flap(d=0.28, f=900):
    return mix((0, 1, noise(d, (f, f * 0.35), 1.8, swell(d, 0.25, 1.2))), (0, 0.5, thump(130, 60, d * 0.8)))


def flutter(n=5, gap=0.05, f=1700):
    """작은 날개가 파닥이는 소리"""
    return mix(*[(i * gap, 1 - 0.1 * i, noise(0.07, f * (1 + 0.08 * i), 1.4, swell(0.07, 0.3))) for i in range(n)])


def glass(n=2, d=1.2):
    return rec(BRK, f"bfh1_glass_breaking_0{n}", None, d)


def rocks(n=1, d=1.4):
    return rec(BRK, f"bfh1_rock_breaking_0{n}", None, d)


def splash(n=1, d=1.4):
    return rec(WET, f"splash_{n:02d}", None, d)


def coins(n=1, d=1.0):
    return rec(RPG, f"item_coins_0{n}", None, d)


def sword(n):
    return rec(SWD, f"sword.{n}", None, 0.8)


def chainy(n=1, d=1.0):
    return rec(RPG, f"chain_0{n}", None, d)


def beam(d, f, bright=1.0):
    """유리처럼 맑은 빛줄기"""
    return mix((0, 0.8, tone(d, f, (1, .5, .33, .25, .2), ad(d, 0.006, 3.5), (28, 0.012))), (0, 0.5 * bright, tone(d, (f[0] * 3.01, f[1] * 3.01), (1, .4), ad(d, 0.004, 5))),
               (0, 0.45, noise(d, (6500, 3000), 1.0, ad(d, 0.003, 5))))


# ---------- 목소리 ----------
def warp(x, high=1.0, small=1.0, long=1.0):
    """높이를 high배, 몸집에 따른 울림을 small배(1보다 크면 작은 몸), 길이를 long배로"""
    if high == small == long == 1.0:
        return x
    x = np.ascontiguousarray(x)
    f, t = pw.harvest(x, SR, f0_floor=65, f0_ceil=1000)
    sp, ap = pw.cheaptrick(x, f, t, SR), pw.d4c(x, f, t, SR)
    k = np.arange(sp.shape[1])
    shift = lambda m: np.array([np.interp(k / small, k, row) for row in m])
    i = np.clip((np.arange(int(len(f) * long)) / long).astype(int), 0, len(f) - 1)
    return pw.synthesize(np.ascontiguousarray((f * high)[i]), np.ascontiguousarray(shift(sp)[i]), np.ascontiguousarray(shift(ap)[i]), SR)


def air(x):
    """입김과 방 울림을 다듬습니다"""
    return verb(hp(x, 120), 0.35, 0.10)


def far(x, m=0.32):
    """궁극기 외침: 메아리가 길게 남습니다"""
    return verb(mix((0, 1, hp(x, 120)), (0.16, 0.22, lp(x, 3000)), (0.32, 0.1, lp(x, 2000))), 1.1, m)


def shorts(name, n):
    def make():
        raw = subprocess.run(["ffmpeg", "-v", "error", "-i", f"{SHORTS}/{name}/hurt{n}.wav", "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"], capture_output=True, check=True).stdout
        used["rec"] += [("female-hurt-grunts-groans", "female_hurt_grunts_groans_1")] if n < 3 else [(FEM, f"damaged{n - 2}")]
        return np.frombuffer(raw, np.float32).astype(float)
    return make


def fem(kind, name, *w):
    return lambda: air(warp(rec(FEM, name, sub=f"/Type {kind}/"), *w))


def vn(name, *w):
    return lambda: air(warp(rec(VN, name), *w))


def cheer(part, *w):
    return lambda: far(warp(rec(CHEER, "weirdwarriornosieslol", part, 1.5), *w))


def shout(kind, name, *w):
    return lambda: far(warp(rec(FEM, name, sub=f"/Type {kind}/"), *w))


def voices(id, ko, en, folder, idle, attack, ultimate, hurt=True):
    S(f"hero.{id}.idle", f"{ko} 혼잣말", f"{en} murmurs", *idle, loud=-21)
    S(f"hero.{id}.attack", f"{ko} 기합", f"{en} shouts", *attack, loud=-19)
    S(f"hero.{id}.ultimate", f"{ko} 외침", f"{en} cries out", *ultimate, loud=-16)
    if hurt:
        S(f"hero.{id}.hurt", f"{ko} 피격", f"{en} hurts", *([shorts(folder, n) for n in (1, 2, 3, 4)] if folder else hurt), loud=-18)
        if folder:
            S(f"hero.{id}.death", f"{ko} 쓰러짐", f"{en} falls", shorts(folder, 0), loud=-17)


# =====================================================================
# 밤제비: 낮고 날렵한 목소리, 단검과 날갯짓
voices("swallow", "밤제비", "Night Swallow", "밤제비",
       [vn("small_single_laugh", 0.98, 1.0), vn("anime_eh", 0.95, 1.0)],
       [fem(3, "attack1"), fem(3, "attack2"), fem(3, "jump3")],
       [shout(3, "attack3", 1.0, 1.0, 1.7)])
S("hero.swallow.knives", "깃털 단검", "Feather knives fly",
  lambda: mix(*[(i * 0.045, 1 - 0.12 * i, mix((0, 1, whoosh(0.2, (1200, 5200, 2200), 1.1, 0.3)), (0, 0.35, bell(2600 + 420 * i, 0.3, 0.07)))) for i in range(3)]),
  lambda: mix((0, 0.8, sword(3)), *[(0.02 + i * 0.05, 0.8, whoosh(0.18, (1500, 6000, 2500), 1.0, 0.3)) for i in range(3)]))
S("hero.swallow.dash", "제비 걸음", "Night Swallow darts", lambda: mix((0, 0.9, flap(0.22, 1300)), (0.03, 1.2, whoosh(0.32, (700, 4200, 900), 1.3, 0.55)), (0.03, 0.25, tone(0.3, (420, 1500), (1, .3), swell(0.3, 0.7)))))
S("hero.swallow.cut", "단검 베기", "Daggers cut",
  lambda: mix((0, 1, sword(5)), (0, 0.6, whoosh(0.2, (1500, 6500, 2000), 1.0, 0.25)), (0.02, 0.6, thump(220, 90, 0.12))),
  lambda: mix((0, 1, sword(6)), (0, 0.6, whoosh(0.2, (1200, 5500, 1800), 1.0, 0.25)), (0.02, 0.6, thump(200, 80, 0.12))))
S("hero.swallow.kick", "공중제비", "Night Swallow kicks", lambda: mix((0, 1.2, thump(190, 60, 0.2)), (0, 0.8, noise(0.09, 1300, 2)), (0.05, 0.9, flap(0.3, 1200)), (0.1, 0.7, whoosh(0.35, (600, 2600, 900)))))
S("hero.swallow.spin", "꼬리 베기", "Night Swallow spins", lambda: mix((0, 1, sword(2)), (0, 1.1, whoosh(0.42, (500, 3800, 800), 1.4, 0.4)), (0.06, 0.4, bell(1900, 0.5, 0.12))))
S("hero.swallow.reset", "연속 사냥", "The hunt goes on", lambda: verb(mix((0, 1, chord([1175, 1760], 0.05, 0.5, 0.14)), (0, 0.5, flutter(3, 0.04, 2600))), 0.4, 0.2), loud=-20)
S("hero.swallow.mark", "밤사냥 표식", "Prey is marked", lambda: verb(mix((0, 1, tone(1.0, (95, 60), (1, .6, .4, .2), swell(1.0, 0.35), (4, 0.02))), (0.05, 0.8, flap(0.45, 700)), (0.3, 0.8, flap(0.4, 900)), (0.35, 0.7, bell(587, 1.2, 0.5, BELL))), 1.2, 0.35))
S("hero.swallow.hunt_end", "밤사냥 마무리", "Every wound bursts", lambda: verb(mix((0, 1.0, sword(2)), (0.02, 1.2, boom(1.0, (140, 36))), (0.04, 0.6, flutter(9, 0.06, 1900)), (0.06, 0.5, sparkle(0.9, 1500, 6000, 16, False))), 1.1, 0.3), loud=-15)

# 구름학: 맑고 곧은 목소리, 가는 검과 깃털
voices("crane", "구름학", "Cloud Crane", "구름학",
       [vn("anime_uh", 1.05, 1.03), vn("sigh2", 1.08, 1.03)],
       [fem(1, "attack1", 0.84), fem(1, "attack2", 0.84), fem(1, "jump3", 0.88)],
       [shout(1, "attack3", 0.82, 1.0, 1.7)])
S("hero.crane.thrust", "부리 찌르기", "Rapier thrusts",
  lambda: mix((0, 1, whoosh(0.2, (1800, 7000, 3000), 0.9, 0.25)), (0.03, 0.5, modal(0.5, [2350, 3720, 5600], [0.14, 0.09, 0.05])), (0.03, 0.4, thump(260, 120, 0.09))),
  lambda: mix((0, 1, whoosh(0.18, (2200, 7600, 3400), 0.9, 0.25)), (0.03, 0.5, modal(0.5, [2640, 4100, 6100], [0.13, 0.08, 0.05])), (0.03, 0.4, thump(280, 130, 0.09))))
S("hero.crane.feather", "깃털 폭발", "Feathers burst", lambda: verb(mix((0, 1, noise(0.25, (4500, 1400), 1.8)), (0, 0.8, thump(230, 80, 0.16)), (0.02, 0.8, flutter(6, 0.045, 2600)), (0.03, 0.5, chord([1568, 2349], 0.04, 0.5, 0.15))), 0.5, 0.2))
S("hero.crane.dash", "구름 딛기", "Cloud Crane glides", lambda: mix((0, 1.2, whoosh(0.42, (500, 3600, 900), 1.6, 0.4)), (0, 0.6, flap(0.25, 1500)), (0.08, 0.3, bell(1760, 0.5, 0.15))))
S("hero.crane.guard", "맞받아 막기", "Rapier parries", lambda: mix((0, 1, rec(SWD, "sword_clash.4", None, 0.8)), (0, 0.6, clank(880, 0.7, 0.2))))
S("hero.crane.riposte", "되찌르기", "Rapier strikes back", lambda: mix((0, 1, whoosh(0.22, (1500, 7000, 2000), 1.0, 0.3)), (0.04, 0.9, sword(5)), (0.04, 1, thump(200, 65, 0.22)), (0.05, 0.5, modal(0.8, [1975, 3130, 4700], [0.28, 0.18, 0.1]))))
S("hero.crane.evade", "구름 오르기", "Cloud Crane steps up", lambda: mix(*[(i * 0.16, 0.9, mix((0, 1, noise(0.16, 900 + 250 * i, 1.6, swell(0.16, 0.25))), (0, 0.35, bell(784 * 2 ** (i * 4 / 12), 0.4, 0.12)))) for i in range(3)]), loud=-19)
S("hero.crane.fall", "학 내림", "A great crane lands", lambda: verb(mix((0, 1.2, boom(0.9, (150, 42))), (0, 0.9, flap(0.55, 800)), (0.03, 0.7, sword(2)), (0.05, 0.5, flutter(8, 0.06, 2200))), 0.9, 0.25), loud=-15)
S("hero.crane.vital", "약점 드러내기", "Weak points show", lambda: verb(mix((0, 0.9, chord([587, 880, 1175, 1760], 0.11, 1.1, 0.4)), (0, 0.4, tone(1.1, (294, 440), (1, .4, .2), swell(1.1, 0.7)))), 1.1, 0.3))
S("hero.crane.pierce", "약점 찌르기", "A weak point breaks", lambda: mix((0, 0.9, whoosh(0.16, (2000, 7000, 3000), 0.9, 0.3)), (0.03, 0.8, glass(1, 0.6)), (0.03, 0.9, thump(210, 80, 0.16)), (0.03, 0.6, bell(1568, 0.7, 0.2))))
S("hero.crane.bloom", "꽃 피우기", "Healing petals bloom", lambda: verb(mix((0, 1, chord([523, 659, 784, 1047, 1319], 0.1, 1.4, 0.5)), (0.1, 0.5, tone(1.5, (262, 392), (1, .4, .2), swell(1.5, 0.4), (5, 0.005))), (0.3, 0.35, sparkle(1.1))), 1.4, 0.35))

# 나방 마녀: 나른하고 속삭이는 목소리, 달빛 종과 날개
voices("moth", "나방 마녀", "Moth Witch", "나방 마녀",
       [vn("small_single_laugh", 0.88, 0.97), vn("sigh1", 0.9, 0.97), vn("anime_haa", 0.9, 0.97)],
       [fem(2, "attack1", 0.92, 0.97), fem(2, "attack3", 0.9, 0.97), fem(2, "jump3", 0.92, 0.97)],
       [lambda: far(warp(rec(VN, "laugh"), 0.9, 0.97), 0.45)])
S("hero.moth.moths", "빛나방", "Light moths fly", lambda: mix((0, 1, flutter(6, 0.04, 2400)), (0, 0.35, chord([1319, 1760], 0.05, 0.4, 0.12))), lambda: mix((0, 1, flutter(6, 0.042, 2100)), (0, 0.35, chord([1175, 1568], 0.05, 0.4, 0.12))), loud=-20)
S("hero.moth.big_moth", "큰 빛나방", "A great moth flies", lambda: verb(mix((0, 1.1, flap(0.32, 900)), (0.2, 0.9, flap(0.3, 1000)), (0, 0.8, chord([880, 1319, 1760], 0.06, 0.8, 0.25)), (0, 0.5, whoosh(0.5, (500, 2200, 900)))), 0.6, 0.2))
S("hero.moth.lantern", "달빛 등불", "A moon lantern lights", lambda: verb(mix((0, 0.9, tone(0.9, (220, 440), (1, .4, .2), swell(0.9, 0.7), (6, 0.008))), (0.15, 1, bell(988, 1.2, 0.5, BELL)), (0.3, 0.3, sparkle(0.7))), 1.0, 0.3))
S("hero.moth.lantern_burst", "등불 터짐", "The moon lantern bursts", lambda: verb(mix((0, 1.2, boom(0.7, (150, 45))), (0, 0.7, glass(3, 0.9)), (0.02, 0.6, sparkle(0.8, 1800, 6500, 18, False))), 0.8, 0.25))
S("hero.moth.powder", "잠가루", "Sleep dust drifts", lambda: verb(mix((0, 1, noise(0.9, [(0, 900), (0.4, 3800), (1, 1800)], 1.4, swell(0.9, 0.35))), (0.05, 0.5, flap(0.3, 900)), (0.1, 0.5, sparkle(0.9, 2200, 5200, 16, False)), (0.1, 0.4, chord([784, 659, 523], 0.17, 0.8, 0.3))), 0.9, 0.35))
S("hero.moth.cocoon", "고치 보호막", "A cocoon wraps", lambda: verb(mix((0, 1, noise(0.5, (500, 1600), 1.2, swell(0.5, 0.7))), (0.1, 0.5, flutter(6, 0.06, 900)), (0.4, 0.9, thump(170, 90, 0.2)), (0.42, 0.7, chord([659, 988], 0.07, 0.9, 0.35))), 0.7, 0.25))
S("hero.moth.chain", "달실 사슬", "Moon threads bind", lambda: verb(mix((0, 1, chainy(1, 0.9)), (0, 0.7, whoosh(0.35, (900, 4000, 1500))), (0.1, 0.5, chord([1047, 1397], 0.06, 0.7, 0.25))), 0.5, 0.2))
S("hero.moth.chain_hit", "사슬 꽂힘", "Moon chain strikes", lambda: mix((0, 1, chainy(3, 0.5)), (0, 0.8, thump(220, 80, 0.14)), (0, 0.5, bell(1397, 0.5, 0.15))), loud=-19)
S("hero.moth.moon", "보름달 떠오름", "A full moon rises", lambda: verb(mix((0, 0.55, rec(CHANT, "chant23")), (0, 0.8, tone(2.6, (110, 220), (1, .5, .35, .2), swell(2.6, 0.7), (4, 0.006))), *[(0.15 * i, 0.5, bell(f, 1.2, 0.45, BELL)) for i, f in enumerate([392, 440, 523, 587, 659, 784, 880, 1047])]), 1.6, 0.4), loud=-16)
S("hero.moth.moonbeam", "달빛 기둥", "Moonlight strikes", lambda: verb(mix((0, 1.3, boom(1.4, (120, 30))), (0, 0.8, beam(1.0, (1100, 380))), (0.03, 0.6, glass(5, 1.0)), (0.05, 0.6, flutter(10, 0.06, 1500))), 1.4, 0.35), loud=-14)

# 여명: 밝고 고운 목소리, 햇살 종소리와 큰 해
voices("dawn", "여명", "Dawn", "여명",
       [vn("anime_ah", 1.12, 1.04), vn("02-laughter", 0.85, 1.0), vn("anime_uh", 1.15, 1.04)],
       [fem(1, "attack2", 0.92, 1.03), fem(1, "attack1", 0.95, 1.03), fem(1, "jump3", 1.0, 1.03)],
       [shout(1, "attack2", 0.9, 1.03, 1.9)])
S("hero.dawn.throw", "햇살 던지기", "Sunlight flies",
  lambda: mix((0, 1, whoosh(0.3, (700, 3200, 1500), 1.3, 0.3)), (0, 0.7, chord([1047, 1568], 0.03, 0.5, 0.18)), (0, 0.4, crackle(0.25, 60, (5000, 2500)))),
  lambda: mix((0, 1, whoosh(0.3, (800, 3600, 1600), 1.3, 0.3)), (0, 0.7, chord([1175, 1760], 0.03, 0.5, 0.18)), (0, 0.4, crackle(0.25, 60, (5000, 2500)))))
S("hero.dawn.hit", "햇살 명중", "Sunlight lands", lambda: mix((0, 0.8, thump(240, 100, 0.13)), (0, 0.7, noise(0.1, 3000, 2)), (0, 0.8, chord([1568, 2093], 0.03, 0.4, 0.12))), loud=-20)
S("hero.dawn.burst", "큰 해 터짐", "A small sun bursts", lambda: verb(mix((0, 1.2, boom(0.7, (150, 48))), (0, 0.6, rec(RPG, "spell_fire_02", None, 0.9)), (0.02, 0.7, chord([784, 1175, 1568], 0.03, 0.9, 0.3))), 0.7, 0.22))
S("hero.dawn.dial", "해시계", "A sundial rises", lambda: verb(mix((0, 1, rec(RPG, "stones_02", None, 0.8)), (0, 1, thump(130, 50, 0.35)), (0.08, 0.9, chord([523, 784, 1047], 0.09, 1.0, 0.4)), (0.35, 0.7, whoosh(0.6, (400, 2600, 700), 1.4, 0.5))), 0.8, 0.25))
S("hero.dawn.veil", "아침 장막", "A veil of morning rises", lambda: verb(mix((0, 1, tone(0.8, (330, 660), (1, .5, .3, .2), swell(0.8, 0.5), (6, 0.008))), (0.05, 0.6, noise(0.7, (1500, 5000), 1, swell(0.7, 0.5))), (0.25, 0.7, chord([880, 1319], 0.08, 0.9, 0.35))), 0.9, 0.3))
S("hero.dawn.block", "장막에 막힘", "The veil catches a shot", lambda: mix((0, 1, bell(1319, 0.8, 0.3, BELL)), (0, 0.6, noise(0.12, 3500, 1.6)), (0, 0.5, thump(300, 140, 0.1))), loud=-20)
S("hero.dawn.veil_return", "빛 되돌리기", "The veil strikes back", lambda: mix((0, 1, beam(0.5, (500, 1500))), (0, 0.8, whoosh(0.4, (900, 5000, 2000))), (0, 0.8, thump(180, 70, 0.2))))
S("hero.dawn.leap", "해돋이 도약", "Sunrays pour down", lambda: verb(mix((0, 1, whoosh(0.6, (500, 4500, 1500), 1.6, 0.3)), *[(0.05 * i, 0.6, bell(f, 0.7, 0.22)) for i, f in enumerate([1047, 1319, 1568, 2093, 1568, 2093])], (0, 0.8, thump(160, 60, 0.3))), 0.8, 0.28))
S("hero.dawn.noon", "한낮", "Noon shines", lambda: verb(mix((0, 1, tone(1.8, (196, 392), SAW[:6], swell(1.8, 0.5), (5, 0.005))), (0.1, 1, chord([392, 523, 659, 784, 1047, 1319], 0.12, 1.4, 0.5)), (0.5, 0.35, sparkle(1.2)), (0, 0.35, warp(rec(CHANT, "chant11"), 1.0, 1.0, 1.4))), 1.5, 0.35), loud=-16)
S("hero.dawn.sunset", "해 떨어짐", "The sun crashes down", lambda: verb(mix((0, 1.5, boom(1.6, (105, 28))), (0, 0.8, rec("fireball-1", "105016__julien-matthey__jm-fx-fireball-01", None, 1.8)), (0.03, 0.6, chord([392, 587, 784], 0.04, 1.6, 0.6)), (0.1, 0.4, sparkle(1.3, 1500, 6000, 22, False))), 1.5, 0.3), loud=-14)

# 바우: 씩씩한 아이 목소리, 돌과 땅
voices("rock", "바우", "Bau", "바우",
       [vn("01-laughter", 1.0, 1.08), vn("anime_wah", 1.3, 1.14), vn("02-laughter", 1.05, 1.08)],
       [fem(1, "attack1", 0.98, 1.1), fem(1, "attack2", 0.95, 1.1), fem(1, "jump1", 0.8, 1.1)],
       [cheer(0, 1.3, 1.16)])
S("hero.rock.throw", "돌팔매", "A stone flies",
  lambda: mix((0, 1, whoosh(0.22, (400, 1700, 600), 1.6, 0.35)), (0, 0.6, rec(RPG, "item_stone_01", None, 0.3))),
  lambda: mix((0, 1, whoosh(0.22, (350, 1500, 500), 1.6, 0.35)), (0, 0.6, rec(RPG, "item_stone_02", None, 0.3))), loud=-19)
S("hero.rock.hit", "돌 부딪힘", "A stone breaks",
  lambda: mix((0, 1, rec(BRK, "bfh1_rock_hit_01", None, 0.6)), (0, 0.9, thump(200, 70, 0.16))),
  lambda: mix((0, 1, rec(BRK, "bfh1_rock_falling_02", None, 0.6)), (0, 0.9, thump(180, 65, 0.16))))
S("hero.rock.slam", "땅 튕기기", "The ground heaves", lambda: mix((0, 1.4, boom(0.8, (130, 36))), (0, 1, rocks(2, 1.0)), (0.12, 0.5, rec(BRK, "bfh1_rock_falling_04", None, 0.9))), loud=-15)
S("hero.rock.cairn", "돌탑 쌓기", "Stones stack up", lambda: mix(*[(i * 0.13, 1, mix((0, 1, rec(RPG, f"item_stone_0{i + 1}", None, 0.3)), (0, 0.8, thump(170 + 25 * i, 70, 0.14)))) for i in range(4)]))
S("hero.rock.cairn_burst", "돌탑 터짐", "A cairn bursts", lambda: verb(mix((0, 1.4, boom(1.1, (120, 32))), (0, 1, rocks(1, 1.4)), (0.05, 0.6, rec(BRK, "bfh1_rock_falling_05", None, 1.2)), (0.02, 0.35, chord([784, 1175], 0.05, 0.8, 0.3))), 0.6, 0.18), loud=-14)
S("hero.rock.boulder", "바위 끌어올림", "A boulder rises", lambda: mix((0, 1, rec(RPG, "stones_01", None, 1.0)), (0, 1, noise(0.8, (90, 260), 1.6, swell(0.8, 0.7))), (0, 0.8, thump(90, 45, 0.6))))
S("hero.rock.punch", "바위 치기", "A boulder is punched", lambda: mix((0, 1.4, thump(150, 45, 0.35)), (0, 1, rocks(3, 0.8)), (0, 0.6, noise(0.1, 1200, 2))))
S("hero.rock.crumble", "바위 부서짐", "A boulder crumbles", lambda: mix((0, 1, rocks(3, 1.4)), (0.05, 0.7, rec(BRK, "bfh1_rock_falling_07", None, 1.2)), (0, 0.7, thump(110, 45, 0.3))))
S("hero.rock.ridge", "산줄기", "A mountain ridge rises", lambda: verb(mix((0, 1.4, boom(2.0, (85, 26))), (0, 1.0, noise(2.0, [(0, 70), (0.5, 190), (1, 80)], 1.8, swell(2.0, 0.35))), (0, 1, rocks(1, 1.8)), (0.35, 0.8, rocks(2, 1.4)), (0.7, 0.6, rec(BRK, "bfh1_rock_falling_08", None, 1.4))), 1.0, 0.2), loud=-14)
S("hero.rock.surf", "돌 물결", "Bau surfs on stones", lambda: mix((0, 1, rec(RPG, "stones_03", None, 0.9)), (0, 0.8, noise(0.7, (250, 700), 1.6, swell(0.7, 0.4)))), loud=-19)

# 너울: 낮고 힘찬 목소리, 닻과 파도
voices("tide", "너울", "Neoul", "너울",
       [vn("small_single_laugh", 0.84, 0.94), vn("anime_haa", 0.85, 0.94), vn("annoyed_grumble", 0.95, 0.94)],
       [fem(3, "attack3", 0.82, 0.94), fem(3, "attack2", 0.8, 0.94), fem(3, "damaged3", 0.82, 0.94)],
       [cheer(0, 0.85, 0.94)])
S("hero.tide.sweep", "닻 휩쓸기", "An anchor sweeps", lambda: mix((0, 1.3, whoosh(0.5, (220, 1300, 350), 1.7, 0.4)), (0.05, 0.8, splash(3, 0.9)), (0.05, 0.4, chainy(2, 0.6))), lambda: mix((0, 1.3, whoosh(0.5, (200, 1150, 320), 1.7, 0.4)), (0.05, 0.8, splash(7, 0.9)), (0.05, 0.4, chainy(1, 0.6))))
S("hero.tide.slam", "닻 내리찍기", "An anchor slams", lambda: mix((0, 1.3, boom(0.8, (120, 36))), (0, 0.8, clank(190, 0.9, 0.22)), (0.03, 0.9, splash(5, 1.2))), loud=-15)
S("hero.tide.stomp", "땅 찍기", "An anchor thumps", lambda: mix((0, 1.2, thump(120, 40, 0.4)), (0, 0.8, clank(230, 0.7, 0.16)), (0.12, 0.8, rec(WET, "bubble_02", None, 0.8))))
S("hero.tide.tentacle", "촉수 솟음", "A tentacle rises", lambda: mix((0, 1, splash(9, 1.0)), (0, 0.9, rec(WET, "slime_05", None, 0.8)), (0, 0.6, noise(0.5, (150, 600), 1.6, swell(0.5, 0.6)))), loud=-19)
S("hero.tide.lash", "촉수 내리치기", "A tentacle lashes", lambda: mix((0, 1, whoosh(0.22, (300, 1600, 500), 1.6, 0.6)), (0.12, 1, rec(WET, "slime_07", None, 0.6)), (0.12, 1.1, thump(150, 50, 0.25)), (0.13, 0.7, splash(11, 0.7))))
S("hero.tide.call", "큰 촉수", "A giant tentacle rises", lambda: mix((0, 1, splash(12, 1.5)), (0, 1.1, tone(1.0, (55, 110), SAW[:8], swell(1.0, 0.5), (5, 0.03))), (0.1, 0.8, rec(WET, "slime_11", None, 1.0)), (0, 0.9, thump(90, 38, 0.6))), loud=-16)
S("hero.tide.leap", "덮치는 닻", "Neoul leaps", lambda: mix((0, 1.2, whoosh(0.55, (250, 1800, 500), 1.7, 0.5)), (0, 0.7, splash(1, 0.8)), (0, 0.5, chainy(2, 0.7))))
S("hero.tide.hook", "촉수 던지기", "A tentacle is cast", lambda: mix((0, 1, whoosh(0.4, (300, 2000, 700), 1.4, 0.5)), (0, 0.6, rec(WET, "slime_02", None, 0.6)), (0.05, 0.6, chainy(3, 0.6))))
S("hero.tide.soul", "영혼 낚기", "A soul is torn out", lambda: verb(mix((0, 1, rec("ghost-breath", "ghostbreath", None, 1.6)), (0, 0.8, tone(1.2, [(0, 520), (0.3, 300), (1, 180)], (1, .3, .15), swell(1.2, 0.25), (6, 0.03))), (0, 0.8, splash(6, 0.8)), (0, 0.8, thump(130, 50, 0.3))), 1.2, 0.4))
S("hero.tide.heal", "물기운 회복", "The tide heals", lambda: verb(mix((0, 1, chord([523, 784, 1047], 0.08, 0.8, 0.3)), (0, 0.6, rec(WET, "bubble_01", None, 0.8))), 0.8, 0.3), loud=-20)
S("hero.tide.wave", "큰 해일", "A tidal wave crashes", lambda: verb(mix((0, 1.4, boom(1.6, (95, 28))), (0, 1.3, noise(2.6, [(0, 1800), (0.25, 900), (1, 260)], 2.6, swell(2.6, 0.18, 1.0))), (0, 0.9, splash(12, 1.6)), (0.25, 0.8, splash(14, 1.6)), (0, 0.6, clank(170, 1.2, 0.35))), 1.4, 0.25), loud=-13.5)

# 황금 여왕: 도도한 어른 목소리, 금화
voices("queen", "황금 여왕", "Golden Queen", "황금 여왕",
       [vn("small_single_laugh", 1.05, 1.0), vn("annoyed_grumble", 1.05, 1.0), vn("anime_haa", 1.02, 1.0)],
       [fem(2, "attack2", 0.95), fem(2, "attack1"), fem(2, "attack3")],
       [lambda: far(warp(rec(VN, "laugh"), 1.08, 1.0), 0.3)])
S("hero.queen.toss", "금던지기", "Gold flies", lambda: mix((0, 1, coins(1, 0.6)), (0, 0.8, whoosh(0.25, (900, 4000, 1800)))), lambda: mix((0, 1, coins(2, 0.6)), (0, 0.8, whoosh(0.25, (1000, 4400, 2000)))))
S("hero.queen.hit", "금화 맞음", "A coin hits", lambda: mix((0, 1, modal(0.4, [3100, 4870, 6900], [0.1, 0.07, 0.04])), (0, 0.8, thump(260, 110, 0.1))), loud=-21)
S("hero.queen.bribe", "매수", "A purse is thrown", lambda: mix((0, 1, coins(4, 1.2)), (0, 0.8, thump(180, 90, 0.18)), (0.1, 0.4, chord([1319, 1760], 0.08, 0.7, 0.2))))
S("hero.queen.collect", "금 줍기", "Gold is gathered", lambda: mix((0, 1, coins(3, 0.8)), (0.05, 0.4, chord([1568, 2093], 0.06, 0.4, 0.12))), loud=-20)
S("hero.queen.vault_call", "금고 부르기", "A vault is called", lambda: verb(mix((0, 1, tone(0.9, (110, 330), SAW[:7], swell(0.9, 0.8))), (0, 0.6, chainy(1, 0.9)), (0.4, 0.6, whoosh(0.6, (2500, 700, 200), 1.3, 0.7))), 0.7, 0.25))
S("hero.queen.vault", "금고 떨어짐", "A vault crashes down", lambda: verb(mix((0, 1.5, boom(1.2, (105, 30))), (0, 0.9, clank(150, 1.3, 0.4)), (0, 0.6, rec(MET, "metal_slam_01", None, 1.2)), (0.12, 0.9, coins(4, 1.4))), 0.8, 0.2), loud=-14)
S("hero.queen.vault_open", "금고 열림", "A vault spills gold", lambda: mix((0, 0.8, rec(MET, "metal_open_01", None, 0.9)), (0.12, 1, coins(4, 1.5)), (0.2, 0.7, coins(3, 1.0))))
S("hero.queen.rise", "더 부자가 됨", "The queen grows richer", lambda: verb(mix((0, 1, chord([523, 659, 784, 1047, 1319], 0.08, 1.1, 0.4)), (0, 0.6, coins(3, 1.0)), (0.2, 0.3, sparkle(0.9))), 1.0, 0.28))
S("hero.queen.twirl", "금빛 회전", "The queen twirls", lambda: mix((0, 1.1, whoosh(0.55, (500, 3000, 900), 1.5, 0.45)), (0.05, 0.9, coins(2, 0.8)), (0.1, 0.4, sparkle(0.6))))
S("hero.queen.awaken", "여왕의 각성", "The queen awakens", lambda: verb(mix((0, 0.9, tone(2.2, (131, 262), SAW[:8], swell(2.2, 0.55), (5, 0.005))), (0.2, 1, chord([523, 659, 784, 1047, 1319, 1568], 0.13, 1.6, 0.6)), (0.5, 0.35, warp(rec(CHANT, "chant22", None, 2.2), 1.0)), (1.0, 0.4, sparkle(1.2)), (0.95, 0.9, boom(0.9, (130, 40)))), 1.6, 0.35), loud=-14)

# 적월: 갑옷 속에서 울리는 낮은 악마 목소리, 마검과 피의 달
D = lambda name, part=None, maxd=None, semi=0, m=0.2: (lambda: verb(drive(pitch(rec(DEM, name, part, maxd), semi), 1.6), 0.6, m))
voices("blood", "적월", "Blood Moon", None,
       [D("DL DEMON SNIGGER 2", None, 1.5, -2), lambda: verb(voice(1.0, (78, 60), [(0, "h"), (0.4, "o"), (1, "m")], swell(1.0, 0.35, 0.8), 0.35, 0.8, 1.35), 0.6, 0.2)],
       [D("DL DEMON FIGHT GRUNT 3", 0, 0.7, -3), D("DL DEMON FIGHT GRUNT 3", 1, 0.8, -3), D("DL DEMON FIGHT GRUNT 3", 2, 0.8, -4)],
       [lambda: far(drive(mix((0, 1, pitch(rec("cc0-deep-monster-roar", "monster_roar", None, 2.4), 1)), (0, 0.6, pitch(rec(DEM, "DL DEMON FIGHT GRUNT 3", None, 2.0), -5))), 1.8), 0.3)],
       hurt=[D("DL DEMON FIGHT GRUNT 3", 1, 0.45, -1, 0.12), D("DL DEMON FIGHT GRUNT 3", 0, 0.45, -5, 0.12), lambda: verb(drive(mix((0, 1, voice(0.4, (130, 80), [(0, "a"), (1, "o")], ad(0.4, 0.01, 3), 0.35, 0.8, 1.3)), (0, 0.4, clank(300, 0.4, 0.1))), 2), 0.4, 0.15)])
S("hero.blood.death", "적월 쓰러짐", "Blood Moon falls", D("DL DEMON DIES", None, 2.6, -2, 0.3))
S("hero.blood.slash", "마검 베기", "A demon sword slashes",
  lambda: mix((0, 1.3, whoosh(0.4, (250, 1900, 450), 1.7, 0.4)), (0.03, 0.8, pitch(sword(2), -4)), (0.05, 0.5, thump(140, 55, 0.25))),
  lambda: mix((0, 1.3, whoosh(0.4, (220, 1600, 400), 1.7, 0.4)), (0.03, 0.8, pitch(sword(3), -5)), (0.05, 0.5, thump(130, 50, 0.25))))
S("hero.blood.chop", "마검 내려찍기", "A demon sword chops", lambda: mix((0, 1.4, boom(0.8, (120, 34))), (0, 0.9, pitch(sword(6), -5)), (0, 0.7, clank(210, 0.8, 0.2)), (0.04, 0.6, rocks(3, 0.8))), loud=-15)
S("hero.blood.wave", "초승달 검기", "A crescent wave cuts", lambda: mix((0, 1.1, whoosh(0.8, (400, 2600, 300), 1.8, 0.2)), (0, 0.9, rec(RPG, "spell_fire_07", None, 1.0)), (0, 0.8, tone(0.8, (320, 75), SAW[:10], ad(0.8, 0.005, 3.5), (18, 0.03))), (0, 0.6, pitch(sword(5), -3))))
S("hero.blood.chain", "봉인 사슬", "Sealing chains fly", lambda: mix((0, 1, chainy(2, 1.0)), (0, 1, whoosh(0.4, (300, 2000, 700))), (0, 0.5, rec(RPG, "spell_fire_02", None, 0.7))))
S("hero.blood.bind", "사슬에 묶임", "Chains bind", lambda: mix((0, 1, chainy(3, 0.9)), (0, 1, clank(260, 0.9, 0.24)), (0, 1, thump(130, 48, 0.3))))
S("hero.blood.glide", "붉은 활공", "Blood Moon glides", lambda: mix((0, 1, rec(WING, "wings_flap_large", None, 1.0)), (0, 1.2, whoosh(0.8, (250, 2000, 400), 1.7, 0.4)), (0, 0.7, rec(RPG, "spell_fire_07", None, 1.0))))
S("hero.blood.ripe", "달이 참", "The blood moon is full", lambda: verb(mix((0, 1, tone(0.8, (80, 240), SAW[:9], swell(0.8, 0.85), (9, 0.02))), (0, 0.6, bell(311, 1.0, 0.5, BELL))), 0.8, 0.3))
S("hero.blood.moon", "보름달 터짐", "The blood moon bursts", lambda: verb(mix((0, 1.4, boom(1.1, (115, 32))), (0, 0.9, rec("fireball-1", "105016__julien-matthey__jm-fx-fireball-01", None, 1.4)), (0, 0.5, bell(233, 1.4, 0.6, BELL))), 1.0, 0.25), loud=-15)
S("hero.blood.eclipse", "월식", "An eclipse begins", lambda: verb(mix((0, 1, tone(2.6, (48, 98), SAW[:10], swell(2.6, 0.7), (3, 0.02))), (0.1, 0.7, rec(WING, "wings_flap_large", None, 1.0)), (0, 0.8, noise(2.6, (150, 900), 1.6, swell(2.6, 0.8))), (0.4, 0.6, bell(147, 2.0, 0.9, BELL))), 1.4, 0.35), loud=-16)
S("hero.blood.drain", "힘 빨아들임", "Life is drained", lambda: verb(mix((0, 1, noise(0.55, (3000, 350), 1.3, swell(0.55, 0.75))), (0, 0.8, tone(0.55, (420, 110), (1, .5, .3), swell(0.55, 0.7), (12, 0.04)))), 0.6, 0.3), loud=-19)
S("hero.blood.slam", "월식 내리꽂기", "The eclipse crashes down", lambda: verb(mix((0, 1.6, boom(1.9, (90, 25))), (0, 0.9, thunder(1.8, 0.8)), (0, 0.7, clank(140, 1.4, 0.4)), (0.03, 0.8, rocks(1, 1.5)), (0.05, 0.6, rec("fireball-1", "105016__julien-matthey__jm-fx-fireball-01", None, 1.8))), 1.5, 0.25), loud=-13)

# 프리즘 마법사: 사람 목소리가 아닌 유리 울림, 빛줄기
def crystal(d, f, v, m=0.45):
    """유리잔을 문지르는 듯한 목소리"""
    return lambda: verb(mix((0, 0.8, voice(d, f, v, swell(d, 0.35, 0.8), 0.05, 0, 0.8)), (0, 0.5, voice(d, [(p, q * 1.5) for p, q in f], v, swell(d, 0.4, 0.8), 0.05, 0, 0.75)),
                            (0, 0.5, tone(d, [(p, q * 4) for p, q in f], (1, .2), swell(d, 0.4), (6, 0.012)))), 0.9, m)


voices("prism", "프리즘 마법사", "Prism Mage", None,
       [crystal(0.7, [(0, 330), (0.4, 415), (1, 370)], [(0, "m"), (0.5, "u"), (1, "m")]), crystal(0.8, [(0, 440), (0.5, 370), (1, 494)], [(0, "u"), (0.5, "o"), (1, "i")])],
       [crystal(0.35, [(0, 494), (0.3, 660), (1, 587)], [(0, "e"), (1, "a")], 0.3), crystal(0.35, [(0, 554), (0.3, 740), (1, 494)], [(0, "i"), (1, "a")], 0.3)],
       [crystal(1.7, [(0, 330), (0.25, 494), (0.6, 660), (1, 622)], [(0, "o"), (0.3, "a"), (1, "i")], 0.55)],
       hurt=[lambda: mix((0, 0.7, glass(1, 0.4)), (0, 0.9, crystal(0.35, [(0, 740), (1, 330)], [(0, "i"), (1, "u")], 0.2)())), lambda: mix((0, 0.7, rec(BRK, "bfh1_glass_hit_01", None, 0.4)), (0, 0.9, crystal(0.32, [(0, 660), (1, 277)], [(0, "e"), (1, "u")], 0.2)()))])
S("hero.prism.death", "프리즘 마법사 쓰러짐", "Prism Mage shatters", lambda: verb(mix((0, 1, crystal(1.3, [(0, 660), (0.3, 622), (1, 165)], [(0, "a"), (0.5, "o"), (1, "u")], 0.4)()), (0.75, 0.8, glass(4, 1.3))), 0.9, 0.25))
S("hero.prism.beam", "빛줄기", "A light beam fires", lambda: beam(0.5, (1760, 700)), lambda: beam(0.5, (1976, 780)), loud=-18)
S("hero.prism.bend", "빛 꺾임", "Light bends", lambda: mix((0, 1, bell(2093, 0.6, 0.2)), (0.03, 0.8, beam(0.4, (2400, 1200)))), loud=-19)
S("hero.prism.rays", "여섯 갈래 빛", "Six rays fire", lambda: verb(mix(*[(i * 0.025, 0.7, beam(0.8, (f, f * 0.45))) for i, f in enumerate([1047, 1175, 1319, 1568, 1760, 2093])], (0, 1.2, thump(150, 50, 0.35))), 0.8, 0.25), loud=-15)
S("hero.prism.split", "빛 나누기", "Light splits", lambda: verb(mix((0, 0.8, beam(0.7, (1400, 600))), *[(0.05 + 0.05 * i, 0.7, bell(f, 0.8, 0.28)) for i, f in enumerate([523, 659, 784, 988, 1175, 1568])], (0.03, 0.4, glass(2, 0.7))), 0.8, 0.28))
S("hero.prism.prisms", "프리즘 띄우기", "Prisms float up", lambda: verb(mix(*[(0.14 * i, 0.9, mix((0, 1, bell(f, 1.0, 0.4, BELL)), (0, 0.4, rec(BRK, f"bfh1_glass_hit_0{i % 2 + 1}", None, 0.3)))) for i, f in enumerate([880, 1175, 1480])]), 0.9, 0.3))
S("hero.prism.fade", "프리즘 사라짐", "Prisms fade", lambda: verb(rec(BRK, "bfh1_glass_falling_02", None, 0.8), 0.5, 0.2), loud=-21)
S("hero.prism.flash", "눈부신 섬광", "A blinding flash", lambda: verb(mix((0, 1.2, noise(0.7, (9000, 2500), 2.2, ad(0.7, 0.002, 5))), (0, 1, chord([1047, 1568, 2093, 3136], 0.0, 1.3, 0.5)), (0, 1.1, thump(180, 60, 0.3))), 1.2, 0.35), loud=-15)
S("hero.prism.call", "궁극기 빛 모으기", "Light gathers", lambda: verb(mix((0, 1, tone(1.2, (165, 660), SAW[:6], swell(1.2, 0.85), (7, 0.008))), (0, 0.6, sparkle(1.2, 1200, 6000, 22))), 1.0, 0.35))
S("hero.prism.cage", "거울 감옥 닫힘", "A mirror cage shuts", lambda: verb(mix((0, 1, clank(720, 0.9, 0.3)), (0, 0.8, rec(BRK, "bfh1_glass_hit_02", None, 0.5)), (0, 1.1, thump(140, 50, 0.3)), (0.02, 0.6, bell(440, 1.4, 0.6, BELL))), 0.9, 0.3))
S("hero.prism.cage_break", "거울 감옥 깨짐", "A mirror cage shatters", lambda: verb(mix((0, 1, glass(3, 1.6)), (0.04, 0.9, glass(6, 1.6)), (0, 1.3, boom(1.3, (125, 34))), (0.1, 0.5, sparkle(1.4, 1500, 7000, 24, False))), 1.2, 0.3), loud=-13.5)
S("hero.prism.clone", "분신", "The mage splits in six", lambda: verb(mix(*[(0.05 * i, 0.7, mix((0, 1, whoosh(0.35, (900, 4500, 1500), 1.0)), (0, 0.6, bell(660 * 2 ** (i * 2 / 12), 0.6, 0.2)))) for i in range(6)]), 0.9, 0.3))
S("hero.prism.join", "분신 합쳐짐", "Six become one", lambda: verb(mix((0, 1.4, boom(1.4, (115, 32))), (0, 1, chord([523, 659, 784, 988, 1175, 1568], 0.012, 1.7, 0.7)), (0, 0.8, noise(0.9, (8000, 1500), 2, ad(0.9, 0.002, 4)))), 1.4, 0.32), loud=-13.5)
S("hero.prism.eye", "하늘의 눈", "An eye opens in the sky", lambda: verb(mix((0, 1, tone(1.6, (70, 140), SAW[:9], swell(1.6, 0.5), (4, 0.02))), (0.2, 0.7, bell(277, 1.8, 0.9, BELL)), (0.2, 0.35, bell(392, 1.6, 0.8, BELL))), 1.4, 0.4))
S("hero.prism.gaze", "하늘 빛줄기", "The sky eye burns", lambda: verb(mix((0, 1, tone(1.6, (740, 520), SAW[:8], swell(1.6, 0.2, 0.8), (32, 0.02))), (0, 0.8, noise(1.6, (5000, 2500), 1.5, swell(1.6, 0.2, 0.8))), (0, 0.8, tone(1.6, (92, 78), (1, .6, .4), swell(1.6, 0.2, 0.8)))), 0.9, 0.25), loud=-16)
S("hero.prism.crystal", "수정 터짐", "A crystal bursts", lambda: mix((0, 1, rec(BRK, "bfh1_glass_breaking_05", None, 0.8)), (0, 1, thump(190, 60, 0.25)), (0, 0.6, bell(1568, 0.6, 0.2))))

# 힐러 영웅, 화염의 여신: 스킬 소리는 이미 있어 목소리만 더합니다
voices("healer", "힐러 영웅", "Healer hero", None,
       [vn("anime_ah", 1.2, 1.07), vn("02-laughter", 0.92, 1.03)], [fem(2, "attack2", 1.05, 1.07), fem(2, "jump3", 1.15, 1.07), fem(2, "attack1", 1.15, 1.07)],
       [shout(2, "attack2", 1.05, 1.07, 1.7)], hurt=False)
voices("goddess", "화염의 여신", "Flame goddess", None,
       [vn("anime_haa", 0.95, 0.98), vn("small_single_laugh", 0.92, 0.98)], [fem(3, "attack2", 0.9, 0.97), fem(3, "attack1", 0.95, 0.97), fem(3, "damaged3", 0.95, 0.97)],
       [cheer(0, 0.95, 0.98)], hurt=False)

# 설야: 차갑고 조용한 목소리, 얼음과 눈바람
def cold(n):
    """밤제비의 맞는 소리(원래 높이)를 조금 낮고 맑게"""
    make = shorts("밤제비", n)
    return lambda: air(warp(make(), 0.93, 1.03))


def icy(fs=(1865, 2489, 3322), d=0.6):
    """얇은 얼음이 맑게 울리는 소리"""
    return modal(d, list(fs), [0.2 / (1 + 0.4 * i) for i in range(len(fs))])


def wind(d, f=(300, 1400, 500), peak=0.4):
    """눈바람: 휘파람처럼 좁은 바람과 넓은 바람"""
    return mix((0, 1, noise(d, [(0, f[0]), (peak, f[1]), (1, f[2])], 1.8, swell(d, peak))), (0, 0.45, noise(d, [(0, f[0] * 2), (peak * 0.8, f[1] * 1.5), (1, f[2] * 2)], 0.25, swell(d, peak))))


def crack(d=0.6, rate=40):
    """얼음에 금이 가는 소리"""
    return mix((0, 1, crackle(d, rate, (5200, 1800), swell(d, 0.3), 0.006)), (0, 0.6, thump(240, 90, 0.1)))


voices("seolya", "설야", "Seolya", None,
       [vn("sigh1", 1.02, 1.03), vn("anime_haa", 0.98, 1.03), vn("sigh2", 1.0, 1.03)],
       [fem(2, "attack1", 1.0, 1.02), fem(2, "attack3", 0.97, 1.02), fem(1, "attack1", 0.78, 1.02)],
       [shout(2, "attack3", 0.92, 1.02, 1.8)], hurt=[cold(n) for n in (1, 2, 3, 4)])
S("hero.seolya.death", "설야 쓰러짐", "Seolya falls", cold(0), loud=-17)
S("hero.seolya.icicle", "고드름 던지기", "An icicle flies",
  lambda: mix((0, 1, whoosh(0.24, (1500, 6200, 2600), 1.0, 0.3)), (0, 0.5, icy())),
  lambda: mix((0, 1, whoosh(0.22, (1700, 6800, 2800), 1.0, 0.3)), (0, 0.5, icy((2093, 2794, 3729)))), loud=-19)
S("hero.seolya.icicle_break", "고드름 깨짐", "An icicle shatters",
  lambda: mix((0, 1, glass(1, 0.6)), (0, 0.8, thump(230, 90, 0.13)), (0.01, 0.5, icy((2349, 3136, 4186), 0.4))),
  lambda: mix((0, 1, glass(2, 0.6)), (0, 0.8, thump(215, 85, 0.13)), (0.01, 0.5, icy((2217, 2960, 3951), 0.4))), loud=-18)
S("hero.seolya.frost", "서리 물결", "Frost ripples out", lambda: verb(mix((0, 1, wind(0.8, (900, 4200, 1500), 0.25)), (0, 1, thump(150, 55, 0.25)), (0.03, 0.8, crack(0.7, 60)), (0.05, 0.5, sparkle(0.7, 1800, 6500, 14))), 0.7, 0.25))
S("hero.seolya.hand", "검은 얼음 손", "Black ice hands rise", lambda: verb(mix((0, 1.1, boom(0.8, (105, 34))), (0, 0.8, rocks(2, 0.9)), (0.08, 0.7, glass(4, 0.9)), (0, 0.6, tone(0.9, (62, 110), SAW[:8], swell(0.9, 0.5), (5, 0.02)))), 0.8, 0.25))
S("hero.seolya.clench", "얼음 손이 움켜쥠", "Ice hands clench", lambda: mix((0, 1.1, thump(130, 45, 0.3)), (0, 0.9, crack(0.45, 80)), (0.02, 0.6, rec(BRK, "bfh1_glass_hit_01", None, 0.5))))
S("hero.seolya.snow", "첫눈", "First snow falls", lambda: verb(mix((0, 1, wind(1.4, (500, 2600, 1200), 0.35)), *[(0.13 * i, 0.55, bell(f, 1.0, 0.4, BELL)) for i, f in enumerate([1760, 1397, 1175, 1319, 880])]), 1.3, 0.38), loud=-18)
S("hero.seolya.ice", "빙판이 됨", "Snow turns to ice", lambda: verb(mix((0, 1, crack(1.0, 70)), (0, 0.6, noise(1.0, (900, 4800), 1.2, swell(1.0, 0.75))), (0.6, 0.8, rec(BRK, "bfh1_glass_hit_02", None, 0.5)), (0.6, 0.6, icy((1480, 1976, 2637), 0.9))), 0.7, 0.25))
S("hero.seolya.bud", "동백 겨울잠", "An ice camellia closes", lambda: verb(mix(*[(0.11 * i, 0.8, mix((0, 1, crack(0.3, 50)), (0, 0.6, icy((880 * 2 ** (i * 2 / 12), 1319 * 2 ** (i * 2 / 12)), 0.7)))) for i in range(6)], (0, 0.6, wind(0.9, (400, 1500, 500), 0.6)), (0.72, 0.9, thump(140, 60, 0.3))), 0.9, 0.3))
S("hero.seolya.bloom", "동백이 피어남", "An ice camellia blooms", lambda: verb(mix((0, 0.8, glass(3, 0.9)), (0, 0.8, thump(170, 60, 0.3)), (0.02, 1, chord([587, 740, 880, 1175, 1480], 0.09, 1.4, 0.5)), (0.15, 0.4, sparkle(1.1, 1800, 6500, 18))), 1.3, 0.35))
S("hero.seolya.winter", "온 세상 겨울", "Winter covers the world", lambda: verb(mix((0, 1.2, boom(1.6, (92, 28))), (0, 1.2, wind(3.0, (350, 1900, 420), 0.35)), (0.05, 0.7, crack(1.6, 60)), (0.1, 0.6, rec(CHANT, "chant11", None, 2.6)), *[(0.2 * i, 0.4, bell(f, 1.6, 0.8, BELL)) for i, f in enumerate([440, 523, 659, 880, 1047])]), 1.7, 0.38), loud=-14)
S("hero.seolya.freeze", "얼어붙음", "A foe freezes solid", lambda: verb(mix((0, 1, crack(0.5, 90)), (0, 0.7, noise(0.45, (1200, 6000), 1.2, swell(0.45, 0.8))), (0.32, 1, rec(BRK, "bfh1_glass_hit_02", None, 0.5)), (0.32, 0.7, icy((1319, 1976, 2960), 0.7)), (0.32, 0.8, thump(160, 70, 0.15))), 0.5, 0.2))

# 여성 터렛 넷: 주민 아저씨 목소리 대신 여자 목소리
for id, ko, en, folder, idle in (
        ("totem", "치유 토템", "Healing totem", "치유 토템", [vn("anime_ah", 1.05, 1.01), vn("sigh1", 1.05, 1.01)]),
        ("bee", "벌 소환사", "Bee summoner", "벌 소환사", [vn("anime_uh", 0.92, 0.96), vn("small_single_laugh", 0.92, 0.96)]),
        ("snow_golem", "눈골렘 터렛", "Snow golem turret", "눈골렘 터렛", [vn("anime_ah", 1.32, 1.13), vn("01-laughter", 0.98, 1.08)]),
        ("resource_easy", "자원 수확 주민(쉬움)", "Easy resource villager", "자원 수확 주민(쉬움)", [vn("anime_eh", 1.06, 1.01), vn("anime_uh", 1.06, 1.01)])):
    S(f"turret.{id}.idle", f"{ko} 혼잣말", f"{en} murmurs", *idle, loud=-21)
    S(f"turret.{id}.hurt", f"{ko} 피격", f"{en} hurts", *[shorts(folder, n) for n in (1, 2, 3, 4)], loud=-18)
    S(f"turret.{id}.death", f"{ko} 쓰러짐", f"{en} falls", shorts(folder, 0), loud=-17)
