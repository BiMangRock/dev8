"""황금 땅, 굳은 몹, 황금 지팡이, 황금 박쥐의 그림을 도안 폴더에서 모드로 옮긴다. 도안이 바뀌면 다시 돌리기만 하면 된다.

사용법: python3 -I tools/allies/import_gold_art.py <도안이 있는 폴더> 1.18.2/src/main/resources/assets/changmin_villager_turret
  <도안이 있는 폴더> 안에 golden-staff, golden-bat, reward-items 폴더가 있어야 한다.
"""
import json
import pathlib
import shutil
import sys

MOD = "changmin_villager_turret"
TURN = {"south": 0, "west": 90, "north": 180, "east": 270}
MODELS = [
    ("golden-staff/모델", "golden_staff"),
    ("golden-staff/모델", "gild_bolt"),
    ("golden-bat/모델", "gold_crust"),
    ("golden-bat/모델", "bat_perch"),
    ("golden-bat/모델", "golden_breath"),
    *[("golden-bat/모델", f"golden_bat_{stage}") for stage in range(1, 5)],
    *[("golden-bat/모델", f"gold_shot_{stage}") for stage in range(1, 5)],
]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")), encoding="utf-8")


def copy(source, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)


def blocks(source, out):
    for name in ("models/block/gilded", "textures/block/gilded"):
        shutil.rmtree(out / name, ignore_errors=True)
        for file in sorted((source / name).iterdir()):
            if file.name.startswith("oak_chest"):   # 도안 화면에서 비교하려고 만든 보통 상자
                continue
            if file.name.startswith("gold_") and file.suffix == ".json":    # 한 칸을 넘는 장식은 부드러운 그늘을 켜면 까맣게 탄다
                write(out / name / file.name, {"ambientocclusion": False, **json.loads(file.read_text(encoding="utf-8"))})
            else:
                copy(file, out / name / file.name)
    for file in sorted((source / "blockstates").iterdir()):
        if file.stem != "oak_chest":
            copy(file, out / "blockstates" / file.name)
    # 도안에는 방향이 없는 두 블록: 통나무는 누운 방향, 상자는 보는 방향을 더한다
    log = {"model": f"{MOD}:block/gilded/gilded_log"}
    write(out / "blockstates/gilded_log.json", {"variants": {"axis=y": log, "axis=z": {**log, "x": 90}, "axis=x": {**log, "x": 90, "y": 90}}})
    chest = f"{MOD}:block/gilded/gilded_chest"
    write(out / "blockstates/gilded_chest.json", {"variants": {f"facing={side}": {"model": chest, "y": y} for side, y in TURN.items()}})


def models(root, out):
    for folder, name in MODELS:
        source = root / folder
        geo = json.loads((source / f"{name}.geo.json").read_text(encoding="utf-8"))
        if name == "gild_bolt" or name.startswith("gold_shot_"):     # 도안은 -Z를 보고, 모드의 투사체는 -X를 봐야 앞으로 난다
            base = next(b for b in geo["minecraft:geometry"][0]["bones"] if not b.get("parent"))
            base["rotation"] = [0, 90, 0]
        write(out / "geo" / f"{name}.geo.json", geo)
        moves = json.loads((source / f"{name}.animation.json").read_text(encoding="utf-8"))
        if "death" in moves["animations"]:      # 사라질 때(96틱)까지 누운 자세로 남아 있게 늘인다
            moves["animations"]["death"]["animation_length"] = 5.0
        write(out / "animations" / f"{name}.animation.json", moves)
        for suffix in ("", "_glowmask", "_shine"):
            if (source / f"{name}{suffix}.png").exists():
                copy(source / f"{name}{suffix}.png", out / "textures/entity" / f"{name}{suffix}.png")
    copy(root / "golden-staff/모델/golden_staff_icon.png", out / "textures/item/golden_staff.png")
    copy(root / "reward-items/아이콘/golden_bat_egg.png", out / "textures/item/golden_bat_egg.png")


if __name__ == "__main__":
    design, assets = map(pathlib.Path, sys.argv[1:3])
    blocks(design / "golden-staff/블록/assets" / MOD, assets)
    models(design, assets)
