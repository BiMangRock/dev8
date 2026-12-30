"""heroes.py의 소리를 모두 만들어 게임 폴더에 넣고, 소리 목록과 자막, 확인 표를 씁니다.
필요한 것: pip install numpy scipy pyworld, ffmpeg, OGA_DIR(CC0 녹음 폴더). 사용법: python3 build_heroes.py <확인표.json> [소리 이름 앞부분]
앞부분을 적으면(예: hero.seolya) 그 소리 파일만 새로 만듭니다. 소리 목록과 자막은 언제나 전부 씁니다."""
import json, os, subprocess, sys, zlib
from concurrent.futures import ProcessPoolExecutor
import numpy as np
import synth
from heroes import ITEMS

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
# 소리를 넣을 버전 폴더. CVT_VERSION=1.20.1 처럼 바꿀 수 있습니다.
VERSION = os.environ.get('CVT_VERSION', '1.18.2')
MOD = "changmin_villager_turret"
OGG = f"{ROOT}/{VERSION}/src/main/resources/assets/{MOD}/sounds"
PART = f"{ROOT}/{VERSION}/src/main/parts/voices"


def one(job):
    i, k = job
    it = ITEMS[i]
    synth.reset(zlib.crc32(f"{it['key']}{k}".encode()))
    x = synth.master(it["makes"][k](), it["loud"])
    assert np.isfinite(x).all() and len(x) > 0.05 * synth.SR, it["key"]
    path = f"{OGG}/{it['key'].replace('.', '/')}_{k + 1}.ogg"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ar", "44100", "-ac", "1", "-i", "-", "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "4", path],
                   input=x.astype(np.float32).tobytes(), check=True)
    spec = np.abs(np.fft.rfft(x))
    rec = list(dict.fromkeys(synth.used["rec"]))
    return dict(key=it["key"], k=k + 1, d=round(len(x) / synth.SR, 2), peak=round(float(np.abs(x).max()), 2), rms=round(float(20 * np.log10(np.sqrt(np.mean(x ** 2)))), 1),
                mid=int(np.sum(spec * np.fft.rfftfreq(len(x), 1 / synth.SR)) / np.sum(spec)), rec=rec, syn=bool(synth.used["syn"]))


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


if __name__ == "__main__":
    only = sys.argv[2] if len(sys.argv) > 2 else ""
    with ProcessPoolExecutor(4) as pool:
        rows = list(pool.map(one, [(i, k) for i, it in enumerate(ITEMS) if it["key"].startswith(only) for k in range(len(it["makes"]))]))
    write(f"{PART}/sounds.json", {it["key"]: {"subtitle": f"subtitles.{MOD}.{it['key']}",
          "sounds": [f"{MOD}:{it['key'].replace('.', '/')}_{k + 1}" for k in range(len(it["makes"]))]} for it in ITEMS})
    for lang, field in (("ko_kr", "ko"), ("en_us", "en")):
        write(f"{PART}/lang/{lang}.json", {f"subtitles.{MOD}.{it['key']}": it[field] for it in ITEMS})
    write(sys.argv[1], rows)
