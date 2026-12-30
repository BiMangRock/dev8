# 좀비 커맨더 3D 도안

새로 그린 좀비 커맨더입니다. **도안만 있고 게임에는 들어 있지 않습니다.** 커맨더는 v10에서 게임에서 뺐고, `src/`에 남아 있는 커맨더 모델은 옛 모습입니다.

- 모델과 텍스처: `art/v3/zombies/zombie_commander.bbmodel`, `.png`, `_glow.png`(빛나는 부분). Blockbench에서 열립니다. 16칸 = 1블록이고 앞은 -Z입니다.
- 구더기와 투사체: `art/v3/projectiles/commander_maggot.bbmodel`, `commander_projectile.bbmodel`
- `source/`: 모델과 동작을 만드는 코드입니다. 모양은 `mobs.py`, 동작은 `motion.py`에 있습니다.

## 다시 만들기

numpy와 Pillow가 필요합니다. `source/`에서 실행하면 `source/out/`에 나옵니다.

```
python3 export.py
python3 check.py    # 동작의 처음과 끝이 이어지는지 검사
```

## 동작

| 이름 | 길이(초) |
|---|---|
| `idle` | 6 |
| `walk` | 1.2 |
| `buff` | 2 |
| `attack` | 2 |
| `altimate` | 3 |
| `hurt` | 0.6 |
| `death` | 4 |

뼈 75개, 상자 135개이고 1초에 30장으로 구웠습니다. 표정 뼈는 `right_iris/left_iris`, `*_blink`, `*_half`, `*_brow`, `grit`, `pain`입니다.

## 게임에 넣을 때 맞출 것

- 구더기는 공격 0.52초, 궁극기 1.15초(땅을 찍는 순간)에 나가야 동작과 맞습니다. 지금 코드는 동작 시작과 함께 내보냅니다.
- 지금 코드는 강화와 공격에 같은 동작(`buff`)을 씁니다.
- 맞는 동작과 죽는 동작은 지금 코드에 없습니다. 마인크래프트는 죽은 몹을 1초 뒤에 지우므로 `death` 길이만큼 늦춰야 합니다.

## 고친 것

처음 내보낸 파일의 `attack`에는 악마 좀비의 공격 동작이 잘못 들어 있었습니다. 두 몹의 동작이 같은 이름으로 저장돼 섞인 탓입니다. 여기 있는 파일은 커맨더의 공격 동작으로 다시 내보낸 것이고, 모양과 나머지 동작은 그대로입니다.
