"""소리를 계산으로 만드는 도구 모음. 모든 소리는 44.1kHz 모노 numpy 배열이다."""
import glob, os, re, subprocess
import numpy as np
from scipy import signal

SR = 44100
OGA = os.environ.get("OGA_DIR", "/tmp/oga")      # CC0 녹음 원본 폴더 (github.com/zuujis-cc0 의 opengameart-sound-effect-* 저장소)
rng = np.random.default_rng(1)
used = {"rec": [], "syn": 0}                      # 후보 하나를 만드는 동안 무엇을 썼는지


def reset(seed):
    global rng
    rng = np.random.default_rng(seed)
    used["rec"], used["syn"] = [], 0


def T(d):
    return np.arange(int(d * SR)) / SR


def curve(v, n, power=1.0):
    """숫자, (시작, 끝), [(위치0~1, 값), ...] 을 길이 n 배열로. 주파수는 비율로 잇는다."""
    if np.isscalar(v):
        return np.full(n, float(v))
    if isinstance(v, np.ndarray):
        return v
    x = np.linspace(0, 1, n) ** power
    if isinstance(v, tuple):
        return v[0] * (v[1] / v[0]) ** x
    p, q = zip(*v)
    return np.exp(np.interp(x, p, np.log(np.maximum(q, 1e-6))))


def ad(d, a=0.003, k=5.0, hold=0.0):
    """빠르게 커졌다가 지수로 줄어드는 음량. k가 클수록 짧게 끊긴다."""
    t = T(d)
    e = np.exp(-k * np.maximum(t - a - hold, 0) / max(d - a - hold, 1e-3))
    e *= np.minimum(t / a, 1)
    return e * np.minimum((d - t) / 0.01, 1).clip(0, 1)


def swell(d, peak=0.6, p=2.0):
    x = np.linspace(0, 1, int(d * SR))
    return np.where(x < peak, (x / peak) ** p, ((1 - x) / (1 - peak)).clip(0) ** 1.3)


def noise(d, fc=1000, bw=1.0, env=None, power=1.0):
    """중심 주파수 fc(움직일 수 있음), 폭 bw 옥타브의 바람 소리 계열 잡음."""
    used["syn"] += 1
    n = int(d * SR)
    w = rng.standard_normal(n + 2048)
    f, t, Z = signal.stft(w, SR, nperseg=1024, noverlap=768)
    c = curve(fc, Z.shape[1], power)
    b = curve(bw, Z.shape[1])
    lf = np.log2(np.maximum(f, 20))[:, None]
    Z *= np.exp(-0.5 * ((lf - np.log2(c)[None]) / (b[None] / 2)) ** 2)
    y = signal.istft(Z, SR, nperseg=1024, noverlap=768)[1][:n]
    y = np.pad(y, (0, n - len(y)))
    y /= np.sqrt(np.mean(y ** 2)) * 3 + 1e-9
    return y * (ad(d) if env is None else env)


def tone(d, f, harm=(1.0,), env=None, vib=(0, 0), power=1.0, fm=(0, 0), detune=0.0):
    """배음을 쌓은 음. vib=(속도Hz, 깊이비율), fm=(배수, 세기)."""
    used["syn"] += 1
    n = int(d * SR)
    t = T(d)
    ff = curve(f, n, power) * (1 + vib[1] * np.sin(2 * np.pi * vib[0] * t))
    ph = 2 * np.pi * np.cumsum(ff) / SR + rng.uniform(0, 6)
    if fm[0]:
        idx = fm[1] if np.isscalar(fm[1]) else curve(fm[1], n)
        ph = ph + idx * np.sin(ph * fm[0])
    y = np.zeros(n)
    for i, a in enumerate(harm, 1):
        if a:
            ok = ff * i < 18000
            y += a * np.sin(i * ph * (1 + detune * i)) * ok
    y /= max(np.sum(np.abs(harm)) ** 0.7, 1e-9)
    return y * (ad(d) if env is None else env)


SAW = tuple(1 / i for i in range(1, 25))
SQR = tuple((1 / i if i % 2 else 0) for i in range(1, 25))


def modal(d, freqs, decays, amps=None, hit=0.0008):
    """두드린 물체의 울림: 종, 쇠, 나무, 유리, 얼음."""
    used["syn"] += 1
    t = T(d)
    amps = amps or [1 / (i + 1) ** 0.5 for i in range(len(freqs))]
    y = sum(a * np.sin(2 * np.pi * f * t + rng.uniform(0, 0.6)) * np.exp(-t / dc)
            for f, dc, a in zip(freqs, decays, amps) if f < 19000)
    return y * np.minimum(t / hit, 1) * np.minimum((d - t) / 0.02, 1) / len(freqs) ** 0.5


BELL = (0.5, 1, 1.183, 1.506, 2, 2.514, 2.662, 3.011, 4.166)
BAR = (1, 2.756, 5.404, 8.933)
METAL = (1, 1.47, 2.09, 2.56, 3.39, 4.08, 5.21, 6.3, 7.7)


def bell(f, d=1.2, ring=0.35, kind=BAR):
    return modal(d, [f * k for k in kind], [ring / (1 + 0.6 * i) for i in range(len(kind))])


def pluck(f, d=0.5, damp=0.99, bright=0.5):
    """줄을 튕기는 소리 (활시위)."""
    used["syn"] += 1
    n = int(d * SR)
    p = int(SR / f)
    ex = np.zeros(n)
    ex[:p] = rng.uniform(-1, 1, p)
    a = np.zeros(p + 2)
    a[0] = 1
    a[p], a[p + 1] = -damp * bright, -damp * (1 - bright)
    y = signal.lfilter([1], a, ex)
    return y / (np.abs(y).max() + 1e-9) * np.minimum((d - T(d)) / 0.02, 1)


def click(fc=2500, d=0.02):
    return noise(max(d, 0.03), fc, 1.5, ad(max(d, 0.03), 0.0005, 9))


def thump(f0=160, f1=45, d=0.35, k=6):
    return tone(d, (f0, f1), (1, 0.25), ad(d, 0.002, k), power=0.35)


def crackle(d, rate=60, fc=(6000, 2500), env=None, width=0.004):
    """불꽃, 전기가 타닥거리는 소리."""
    n = int(d * SR)
    e = np.ones(n) if env is None else env
    g = np.zeros(n)
    for t0 in np.cumsum(rng.exponential(1 / rate, int(d * rate * 2) + 1)):
        i = int(t0 * SR)
        if i >= n:
            break
        m = min(n - i, int(width * 8 * SR))
        g[i:i + m] += rng.uniform(0.2, 1) * np.exp(-np.arange(m) / (width * SR * rng.uniform(0.3, 1.4)))
    return noise(d, fc, 2.2, g * e)


def zap(d, f=110, env=None, bright=3500):
    """전기 아크: 지지직거리며 불규칙하게 끊긴다."""
    n = int(d * SR)
    jump = np.repeat(rng.uniform(0.7, 1.5, n // 500 + 1), 500)[:n]
    y = tone(d, f * jump, SAW, np.ones(n), fm=(1.41, 3.0))
    gate = np.repeat(rng.choice([0.25, 0.6, 1.0], n // 350 + 1), 350)[:n]
    gate = signal.filtfilt([0.03], [1, -0.97], gate)
    y = hp(y * gate, 500) + 0.7 * noise(d, bright, 2.0, gate)
    return y * (ad(d) if env is None else env)


def thunder(d=2.0, near=1.0):
    n = int(d * SR)
    y = near * crackle(d, 90, (5000, 1200), ad(d, 0.001, 14), 0.006) * 1.6
    y += near * noise(d, (3500, 500), 3, ad(d, 0.001, 18), 0.4) * 2
    lump = np.interp(np.arange(n), np.arange(0, n + 3000, 3000), rng.uniform(0.25, 1, n // 3000 + 2)[:len(np.arange(0, n + 3000, 3000))])
    return y + noise(d, (150, 60), 2.0, lump * ad(d, 0.03, 4)) * 2.5


def voice(d, f, vowels, env=None, breath=0.12, rough=0.0, size=1.0):
    """목청 소리에 입 모양(공명)을 씌운 짧은 목소리. vowels=[(위치, 'a'), ...]"""
    V = {"a": (750, 1200, 2600), "o": (450, 800, 2500), "u": (330, 750, 2300), "e": (500, 1800, 2550),
         "i": (300, 2250, 2950), "m": (250, 1050, 2200), "h": (600, 1100, 2400)}
    n = int(d * SR)
    ff = curve(f, n) * (1 + 0.012 * np.sin(2 * np.pi * 5.5 * T(d)))
    if rough:
        r = signal.lfilter([0.02], [1, -0.98], rng.standard_normal(n)) * 6
        ff = ff * (1 + rough * r * 0.3) * (1 + rough * 0.25 * np.sign(np.sin(np.pi * np.cumsum(ff) / SR)))
    src = tone(d, ff, tuple(1 / i ** 1.1 for i in range(1, 40)), np.ones(n)) + breath * noise(d, 2500, 3, np.ones(n)) * 3
    out = np.zeros(n)
    pos = [p for p, _ in vowels]
    for k in range(3):
        c = np.interp(np.linspace(0, 1, n), pos, [V[v][k] for _, v in vowels]) / size
        out += resonate(src, c, (6, 8, 9)[k]) * (1, 0.6, 0.3)[k]
    return out * (swell(d, 0.3, 0.6) if env is None else env)


def resonate(x, fc, q):
    out, z, B = np.zeros(len(x)), np.zeros((1, 2)), 256
    for i in range(0, len(x), B):
        b, a = signal.iirpeak(min(fc[i], 15000), q / 2, SR)
        s, zz = signal.lfilter(b, a, x[i:i + B], zi=z[0])
        out[i:i + B], z[0] = s, zz
    return out


# ---------- 가공 ----------
def hp(x, f):
    return signal.sosfilt(signal.butter(2, f, "hp", fs=SR, output="sos"), x)


def lp(x, f):
    return signal.sosfilt(signal.butter(2, f, "lp", fs=SR, output="sos"), x)


def pitch(x, semis):
    """높낮이와 길이를 같이 바꾼다 (테이프처럼)."""
    r = 2 ** (semis / 12)
    return np.interp(np.arange(0, len(x) - 1, r), np.arange(len(x)), x)


def verb(x, d=0.8, mix=0.25, tone_=4000):
    n = int(d * SR)
    ir = np.random.default_rng(7).standard_normal(n) * np.exp(-6 * np.arange(n) / n)
    ir = lp(ir, tone_)
    ir /= np.sqrt(np.sum(ir ** 2))
    w = signal.fftconvolve(x, ir)
    return np.pad(x, (0, n - 1)) * (1 - mix * 0.3) + w * mix


def drive(x, g=2.0):
    p = np.abs(x).max() + 1e-9
    return np.tanh(x / p * g) * p


def norm(x, a=1.0):
    return x / (np.abs(x).max() + 1e-9) * a


def mix(*layers):
    """(시작초, 크기, 소리) 여러 겹을 합친다."""
    n = max(int(t * SR) + len(x) for t, _, x in layers)
    y = np.zeros(n)
    for t, g, x in layers:
        i = int(t * SR)
        y[i:i + len(x)] += g * x
    return y


def cut(x, a, b=None, fade=0.03):
    y = x[int(a * SR):None if b is None else int(b * SR)].copy()
    m = min(int(fade * SR), len(y))
    y[-m:] *= np.linspace(1, 0, m)
    return y


# ---------- CC0 녹음 ----------
def _find(pack, name, sub=""):
    hits = sorted(p for p in glob.glob(f"{OGA}/opengameart-sound-effect*/{glob.escape(pack)}/**/*", recursive=True)
                  if sub in p and os.path.isfile(p) and os.path.splitext(os.path.basename(p))[0] == name)
    if not hits:
        raise FileNotFoundError(f"{pack}/{name}")
    return hits[0]


def rec(pack, name, part=None, maxd=None, at=None, sub=""):
    """CC0 녹음을 읽는다. part=n 이면 조용한 곳을 기준으로 나눈 n번째 토막만, at=(시작초, 끝초) 이면 그 구간만 쓴다."""
    p = _find(pack, name, sub)
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", p, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).astype(float)
    if at:
        x = cut(x, *at)
    x = norm(x - x.mean())
    used["rec"].append((pack, name))
    e = np.sqrt(signal.fftconvolve(x ** 2, np.ones(882) / 882, "same").clip(0))
    on = e > 0.04 * e.max()
    if part is not None:
        i = np.flatnonzero(np.diff(np.r_[0, on.astype(int), 0]))
        segs = []
        for a, b in zip(i[::2], i[1::2]):
            if segs and a - segs[-1][1] < 0.12 * SR:
                segs[-1][1] = b
            else:
                segs.append([a, b])
        segs = [s for s in segs if s[1] - s[0] > 0.12 * SR] or segs
        a, b = segs[part % len(segs)]
    else:
        a, b = np.flatnonzero(on)[0], np.flatnonzero(e > 0.008 * e.max())[-1]   # 울림 꼬리는 남긴다
    x = x[max(a - 200, 0):b + 900]
    if maxd:
        x = cut(x, 0, maxd, 0.15) if len(x) > maxd * SR else x
    return norm(x)


def master(x, loud=-17.0):
    """앞뒤 무음 제거, 음량 맞춤, 찌그러짐 방지."""
    x = hp(x - np.mean(x), 32)
    e = np.abs(x)
    ix = np.flatnonzero(e > 0.004 * e.max())
    x = x[max(ix[0] - 60, 0):ix[-1] + 1]
    f = min(len(x) // 4, int(0.02 * SR))
    x[:40] *= np.linspace(0, 1, 40)
    x[-f:] *= np.linspace(1, 0, f)
    w = signal.sosfilt(signal.butter(1, [300, 6000], "bp", fs=SR, output="sos"), x) + 0.35 * x   # 귀에 들리는 크기에 가깝게
    m = int(0.15 * SR)
    r = np.sqrt(signal.fftconvolve(w ** 2, np.ones(m) / m).clip(0).max())
    x = x * 10 ** (loud / 20) / (r + 1e-9)
    top = 0.89
    over = np.abs(x) > 0.6
    x = np.where(over, np.sign(x) * (0.6 + (top - 0.6) * np.tanh((np.abs(x) - 0.6) / (top - 0.6))), x)
    return x
