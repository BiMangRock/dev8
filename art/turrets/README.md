# 터렛 3D 모델

- `villager_turret.bbmodel`: 주민 터렛 (마을 사냥꾼). Blockbench에서 열어 고치는 원본이다.
- 게임 파일은 `src/main/resources/assets/changmin_villager_turret/`의 `geo`, `animations`, `textures/entity`에 같은 이름으로 있다.
- 2D 도안은 `design/turrets/`에 있다.

두 배로 촘촘하게 그렸으니 게임에서는 0.5배 크기로 그린다. 게임 안에서는 아직 확인하지 않았다.

| 동작 | 길이 | 내용 |
|---|---|---|
| `idle` | 4초 | 숨쉬기, 눈 깜빡임 |
| `look` | 6초 | 이마에 손을 얹고 두리번거리기 |
| `tend` | 6초 | 활시위 손질 |
| `shoot` | 3.2초 | 활쏘기. 화살은 2.15초에 나간다. 그때부터는 투사체 엔티티가 날아간다 |
| `hurt` | 1.3초 | 충격, 휘청, 아픈 곳 움켜쥐기, 다시 자세 잡기 |
| `cheer` | 2.2초 | 레벨 업 |
| `death` | 4.8초 | 비틀거림, 활 놓침, 무릎 꿇기, 쓰러짐. 바닐라의 1초보다 길어서 사라지는 시간을 늘려야 한다 |
