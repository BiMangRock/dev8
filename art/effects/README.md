# 충격파 도안

- `page/index.html`: 돌려보는 3D 도안. 모양, 색, 시간의 기준
- `shockwave.bbmodel`, `raged_shockwave.bbmodel`: Blockbench 파일. 바탕과 빛을 겹친 그림이 들어 있음
- `make_effects.py`, `make_bbmodel.py`, `make_page_data.py`: 만드는 코드

## 게임 코드로 옮길 때

모델 하나를 두 번 그린다. 두 번 모두 밝기는 최대(`15728880`)로 준다.

1. 바탕: `textures/entity/이름.png`, `RenderType.entityCutoutNoCull`
2. 빛: `textures/entity/이름_glow.png`, 비치는 전용 RenderType (eyes 셰이더, 양면, 깊이 쓰지 않음)
   - `shockwave`: 색을 더하는 섞기 (SRC_ALPHA, ONE), 투명도 0.7
   - `raged_shockwave`: 보통 섞기 (SRC_ALPHA, ONE_MINUS_SRC_ALPHA), 투명도 1
   - 3.4초부터 4초까지 투명도를 0으로 줄인다.

빛 겹이 없으면 고리, 깃털, 참격, 가시만 보이고 장막과 바닥 문양은 보이지 않는다.
퍼지는 크기와 4초 길이는 dev6와 같다. dev6의 피해 범위(반경 18블록)는 그림(약 5블록)보다 넓다.
