# 주민 터렛 모드 (Villager Turret)

터렛을 세워 좀비 무리를 막는 마인크래프트 디펜스 모드입니다. 터렛 11종, 투사체 강화, 조합 공격, 웨이브 보상, 영웅과 황금 여왕, 나방 마녀, 밤제비, 황금 박쥐, 지니 램프, 악마의 룰렛이 들어 있습니다.

Minecraft **1.18.2** / Forge **40.3.12** / GeckoLib **3.0.57**

![터렛 11종](docs/images/v3/turrets.png)

## v6에서 새로 들어간 것

- 밤제비 영웅: 단검 두 자루로 적 사이를 날아다니는 암살자입니다. 직접 적을 처치하면 스킬 셋이 바로 돌아오고, 5레벨에는 궁극기 밤사냥을 씁니다. 자수정 상자에서 나옵니다
- 나방 마녀의 새 스킬: 4레벨에 적을 묶는 달실 사슬을 배우고, 보름달의 달 제단과 잠가루를 새로 그렸습니다

## v5에서 새로 들어간 것

- 악마의 룰렛: 웨이브가 시작될 때 악마와 이지나 하드 도장을 찍고, 룰렛에서 나온 나쁜 것과 좋은 것을 걸고 싸웁니다. 하드 84번을 깨면 악마와 대등한 자의 증표를 받습니다
- 나방 마녀 영웅: 빛나방, 달빛 등불, 잠가루, 고치 보호막을 쓰고 5레벨에 궁극기 보름달을 배웁니다
- 상점 묶음 구매: 터렛, 특가, 토큰, 물물교환을 1번, 10번, 살 수 있는 만큼 한꺼번에 삽니다

## v4에서 새로 들어간 것

- 황금 여왕 영웅: 5레벨에 호박 마차와 사자 가마 가운데 하나를 무작위로 얻고, 15레벨에 각성해 날아다닙니다
- 레벨에 따라 네 단계로 바뀌는 터렛 모습 11종
- 영웅의 탈것과 호위무사
- 터렛 강화 물약 6종과 물건을 파는 상점 주민
- 천사, 힐러 좀비, 종말의 사도, 암살자 좀비 II, 좀비 보스의 새 모습
- 발전과제 그림, 가이드북 화면, 전용 입자 효과 21종

## 설치하기

1. [Forge 1.18.2-40.3.12 설치 파일](https://maven.minecraftforge.net/net/minecraftforge/forge/1.18.2-40.3.12/forge-1.18.2-40.3.12-installer.jar)을 받아 설치합니다.
2. [GeckoLib 3.0.57](https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/software/bernie/geckolib/geckolib-forge-1.18/3.0.57/geckolib-forge-1.18-3.0.57.jar)을 받습니다. 이 모드가 돌아가려면 꼭 필요합니다.
3. [모드 v6 jar](https://github.com/BiMangRock/dev8/raw/main/download/changmin_villager_turret-1.18.2-v6.jar)를 받습니다.
4. jar 두 개를 `.minecraft/mods` 폴더에 넣고 Forge 1.18.2로 게임을 켭니다. 서버라면 서버의 `mods` 폴더에도 똑같이 넣습니다.

예전 버전의 모드 jar가 있으면 지우고 새것만 남깁니다.

## 직접 빌드하기

JDK 17과 인터넷 연결이 필요합니다. GeckoLib과 Forge는 자동으로 받습니다.

```
./gradlew build        (윈도우는 gradlew build)
```

완성된 파일은 `build/libs/changmin_villager_turret-1.0-SNAPSHOT.jar`입니다. 개발용 게임은 `./gradlew runClient`로 켭니다.

## 폴더

| 위치 | 내용 |
|---|---|
| `download` | 바로 쓰는 모드 jar. 가장 큰 번호가 새것입니다 |
| `src/main/java` | 모드 코드 |
| `src/main/resources` | 게임에 들어가는 모델, 그림, 소리 |
| `src/main/parts` | 기능별 문구와 소리 목록. 빌드할 때 하나로 합칩니다 |
| `art/v3` | 게임에 쓴 도안 원본 (Blockbench `bbmodel`과 텍스처) |
| `art/turrets`, `art/projectiles`, `art/effects`, `art/gui`, `design` | v3 이전에 그린 도안 |
| `art/unused` | 그렸지만 게임에는 쓰지 않는 그림 |
| `tools` | 그림을 게임 파일로 바꾸는 도구와 자동 시험 도구 |

## 문서

- [모드 설명서](docs/모드_설명서.txt): 새로 만들기 전에 정리한 원래 모드의 내용
- [작업 계획서](docs/작업_계획서.txt): 새로 넣은 기능의 규칙
- [정한 값](docs/정한_값.md): 피해, 가격, 확률과 바꾸는 설정 이름
- [예전 게임 설명](docs/게임_설명.md): v3 이전의 설명이라 새 기능은 빠져 있습니다
- [소리 출처](SOUND_CREDITS.md): 가져온 녹음은 모두 CC0입니다
