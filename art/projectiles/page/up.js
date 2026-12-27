// 강화 버전: 투사체가 맞은 자리에 남는 효과와, 그 안에 있는 몹들의 반응.
// 효과 모델은 다른 도안과 똑같이 geo, animation, 텍스처 파일로 되어 있다.
const UPGRADES = {
  guardian_snowball: { fx: 'frost_field', name: '서리 결계', text: '맞은 자리에 얼음 결계가 펼쳐지고, 안에 있는 적이 3초 동안 얼어붙어요.', dist: 192, eye: 25, lamp: [[0, .9, 1.1, 1.3, 0], [.15, .3, .5, .8, .15], [.7, .25, .55, .95, .3], [3.9, .25, .5, .9, .3], [4.15, .8, 1, 1.2, .2], [4.5, .1, .2, .3, .08], [5.3, 0, 0, 0, 0]] },
  lightning_projectile: { fx: 'lightning_pillar', name: '번개 기둥', text: '맞은 자리에 번개가 연달아 내리꽂히고, 둘레의 적에게 옮겨붙어요.', dist: 255, eye: 50, lampY: 30, lamp: [[0, 0, 0, 0, 0], [.3, .1, .15, .3, .45], [0.45, .3, .4, .7, .5], [0.46, 1.6, 2, 2.8, .05], [0.5700000000000001, 0.4, 0.5, 0.7, .3], [1.04, .1, .2, .4, .5], [1.05, .3, .4, .7, .5], [1.06, 1.6, 2, 2.8, .05], [1.17, 0.4, 0.5, 0.7, .3], [1.5, .3, .4, .7, .5], [1.51, 1.6, 2, 2.8, .05], [1.62, 0.4, 0.5, 0.7, .3], [2.3, .05, .1, .25, .6], [2.35, .1, .1, .3, .6], [2.36, 2.4, 2.8, 3.6, 0], [2.47, .6, .8, 1.4, .3], [2.51, 2, 2.4, 3.2, 0], [2.62, .5, .7, 1.2, .3], [2.8, .4, .6, 1.1, .3], [3.6, .05, .1, .2, .15], [4.4, 0, 0, 0, 0]] },
  plasma_orb: { fx: 'plasma_blackhole', name: '작은 블랙홀', text: '둘레의 적을 가운데로 빨아들였다가 한꺼번에 터뜨려요.', dist: 185, eye: 22, lampY: 25, lamp: [[0, .9, .5, 1.3, 0], [.4, .5, .2, .9, .25], [.6, .5, .15, 1, .45], [2.7, .7, .2, 1.3, .5], [2.86, .1, 0, .2, .62], [2.9, .1, 0, .2, .62], [2.94, 2.2, 1.7, 2.6, 0], [3.3, .6, .3, .9, .1], [4, 0, 0, 0, 0]] },
  goddess_fireball: { fx: 'lava_pool', name: '용암 웅덩이', text: '땅이 녹아 불타요. 지나가는 적에게도 불이 붙어요.', dist: 178, eye: 17, lampY: 14, lamp: [[0, .8, .4, .1, 0], [.4, .7, .25, .04, .15], [.5, 1.8, .8, .2, .05], [.9, 1, .42, .1, .25], [2.4, 1.1, .46, .1, .25], [4.3, .9, .36, .08, .22], [5.2, .2, .06, .02, .05], [5.8, 0, 0, 0, 0]] },
  turret_arrow: { fx: 'arrow_rain', name: '화살비', text: '맞은 적의 머리 위로 화살 서른 발이 쏟아져요.', dist: 205, eye: 26, lampY: 14, lamp: [[0, .2, .8, .4, 0], [.4, .1, .5, .25, .15], [2.1, .1, .5, .25, .25], [2.34, .1, .4, .2, .35], [2.36, .8, 2, 1.2, 0], [2.7, .2, .7, .4, .12], [4.3, .1, .4, .2, .05], [5.2, 0, 0, 0, 0]] },
  turret_trident: { fx: 'whirlpool', name: '소용돌이', text: '물기둥이 솟아 적을 띄워 올리고, 삼지창은 주인에게 돌아가요.', dist: 228, eye: 40, lampY: 40, lamp: [[0, .1, .4, .8, 0], [.6, .1, .45, .9, .22], [4, .1, .45, .9, .22], [4.5, .2, .5, .8, .05], [5.4, 0, 0, 0, 0]] },
  love: { fx: 'heal_garden', name: '치유 꽃밭', text: '맞은 자리에 꽃밭이 피어나고, 안에 있는 아군이 계속 회복해요.', dist: 172, eye: 18, crowd: 'villager', lampY: 30, lamp: [[0, 1, .5, .6, 0], [.3, .3, .35, .2, 0], [1.1, .4, .3, .3, .06], [4.8, .4, .3, .3, .06], [5, .9, .6, .7, 0], [5.8, 0, 0, 0, 0]] },
  commander_projectile: { fx: 'maggot_nest', name: '구더기 알집', text: '알집이 부풀다 터지고, 작은 구더기들이 기어 나와 달라붙어요.', dist: 172, eye: 17, lampY: 14, lamp: [[0, 0, 0, 0, 0], [.6, .5, .1, .1, .12], [2.1, .8, .15, .12, .28], [2.2, 1.2, .3, .25, .05], [2.6, .3, .06, .06, .1], [5.6, 0, 0, 0, 0]] },
  angel_zombie_arrow: { fx: 'light_brand', name: '빛의 낙인', text: '머리 위에 낙인이 새겨지고, 잠시 뒤 하늘에서 빛기둥이 떨어져요.', dist: 250, eye: 46, lampY: 24, lamp: [[0, .5, .4, .15, 0], [.6, .5, .4, .15, .18], [1.4, .4, .3, .1, .38], [1.67, .3, .2, .08, .5], [1.72, 2.6, 2.2, 1.4, 0], [1.95, 1.5, 1.2, .6, .12], [3.5, 1.5, 1.2, .6, .12], [3.75, .3, .25, .1, .08], [5.2, 0, 0, 0, 0]] },
  sword_ghoul: { fx: 'space_rift', name: '공간 균열', text: '검귀가 지나간 길이 찢어진 채로 남아 있다가 한 번 더 터져요.', dist: 268, eye: 20, at: 48, lampY: 21, lampReach: 130, lamp: [[0, .2, .1, .4, 0], [.36, .2, .1, .4, .2], [.45, .8, .35, 1.5, .3], [2.4, .5, .2, 1, .38], [2.68, 0, 0, .05, .55], [2.78, 0, 0, .05, .55], [2.82, 1.8, 1.2, 2.6, 0], [3.2, .3, .15, .6, .08], [4.8, 0, 0, 0, 0]] }
};
async function makeUpgrades({ scene, spark, any, wide, GOAL, START, ROW, line, models }) {
  const { sin, cos, min, max, PI, hypot, atan2, random } = Math, clamp = (x, a, b) => min(b, max(a, x)), mix = (a, b, k) => a + (b - a) * k, ease = k => sin(clamp(k, 0, 1) * PI / 2);
  const load = async (n, count = 1) => { const a = []; for (let i = 0; i < count; i++) { const m = await buildModel(MODELS[n], n !== 'commander_maggot'); m.visible = false; scene.add(m); a.push(m); } return a; };
  const field = {}; for (const n in UPGRADES) { const f = UPGRADES[n].fx; field[n] = (await load(f))[0]; UPGRADES[n].length = MODELS[f].anims.play.animation_length; }
  const shells = await load('frost_shell', 5), arcs = await load('lightning_arc', 5), grubs = await load('commander_maggot', 5), extra = [...shells, ...arcs, ...grubs];
  // 맞은 자리 둘레에 서 있는 다섯. 첫째가 과녁이다
  const SPOT = [[6, 0], [-20, -19], [22, -23], [-9, 26], [26, 20]], crowd = {};
  for (const k of ['zombie', 'villager']) crowd[k] = SPOT.map(([x, z], i) => { const f = makeFigure(k); f.visible = false; f.face = [0, .5, -.5, -.4, .35][i]; scene.add(f); return f; });
  const ICE = [.45, .8, 1], RED = [1, .15, .1], PINK = [1, .72, .84], VOLT = [.75, .88, 1], GOLD = [1, .93, .6], FIRE = [1, .42, .08], DARK = [.5, .15, .9];
  const put = (f, x, y, z, roll = 0, size = 1, spin = 0) => { f.position.set(GOAL + x, y, z); f.rotation.set(0, f.face + spin, roll); f.scale.setScalar(size); };
  // 튕겨 나가 눕기: k초 지난 뒤의 자세
  const thrown = (f, x, z, k, far) => { const a = atan2(z || .01, x), d = ease(k / .7) * far, h = max(0, k * 95 - k * k * 135); put(f, x + cos(a) * d, h, z + sin(a) * d, -PI / 2 * ease(k / .5)); if (k > .5) f.position.y = max(2, h); };
  const place = (m, x, y, z, t, name) => { m.visible = true; m.position.set(x, y, z); m.pose(t, name); };
  const act = {
    guardian_snowball(h, F, dt) {
      F.forEach((f, i) => {
        const [x, z] = SPOT[i], r = hypot(x, z), touch = .2 + r * .013, t0 = touch + .35, end = t0 + 3, on = h > t0 && h < end;
        // 서리가 발에 닿으면 떨다가, 그 자세 그대로 언다
        const shiver = h > touch && h < t0; put(f, x + (shiver ? wide(1.1) : 0), 0, z + (shiver ? wide(1.1) : 0)); f.hurt(on ? .5 : shiver ? (h - touch) / .35 * .5 : h < .25 && !i ? .45 : h > end && h < end + .5 ? (end + .5 - h) * .6 : 0, on || shiver || h > end ? ICE : RED);
        if (h > t0) { place(shells[i], GOAL + x, 0, z, h - t0); shells[i].rotation.y = f.face; }
        if (on) f.parts.head.rotation.y = .25 * sin(i * 3);
        else if (h > end) { const k = clamp((h - end) / .5, 0, 1); f.rotation.z = sin(k * PI) * .22; f.position.y = sin(k * PI) * 2; }
        if (h - dt < end && h >= end) for (let k = 0; k < 16; k++) spark(GOAL + x + wide(12), 4 + random() * 30, z + wide(12), [wide(70), 10 + random() * 40, wide(70)], any(['#e4f6ff', '#79c1ef', '#ffffff']), .6, 1 + random() * 1.4, 150);
      });
      if (h < .3) for (let k = 0; k < 5; k++) { const a = random() * 6.3; spark(GOAL + cos(a) * 3, 4 + random() * 10, sin(a) * 3, [cos(a) * (50 + random() * 60), 20 + random() * 50, sin(a) * (50 + random() * 60)], any(['#ffffff', '#e9f5fc', '#c9e2f4']), .7, 1.2 + random() * 1.8, 130); }
      // 결계 안을 도는 눈보라: 바닥 가까이 낮게 깔린다
      if (h > .5 && h < 4.2) for (let k = 0; k < 2; k++) { const a = random() * 6.3, r = 14 + random() * 32; spark(GOAL + cos(a) * r, random() * random() * 30, sin(a) * r, [sin(a) * 46 - cos(a) * 12, 2, -cos(a) * 46 - sin(a) * 12], '#ffffff', .8, .6 + random() * .7, 0); }
    },
    lightning_projectile(h, F) {
      const HIT = [.45, 1.05, 1.5, 2.35], last = h > 2.35; let from = [0, 22, 0];
      F.forEach((f, i) => {
        const [x, z] = SPOT[i], n = HIT.findIndex((t, q) => h >= t && h < (HIT[q + 1] ?? 9)), a = n < 0 ? 9 : h - HIT[n], shock = a < (n === 3 ? .75 : .3), beat = Math.floor(h * 22 + i) % 2;
        // 번개가 칠 때마다 뻣뻣하게 굳어 떨고, 그 사이에는 비틀거린다
        if (h > 3.05) { put(f, x, 0, z, -PI / 2 * ease((h - 3.05 - i * .05) / .4)); if (h > 3.35) f.position.y = 2; }
        else put(f, x + (shock ? wide(2) : 0), shock ? max(0, sin(min(1, a / .22) * PI)) * (last ? 7 : 4) : 0, z + (shock ? wide(2) : 0), shock ? (beat ? .12 : -.1) : h > .5 ? sin(h * 7 + i) * .07 : 0);
        f.hurt(shock ? (beat ? .75 : .2) : 0, VOLT);
        const to = [x, 18, z]; if (n >= 0 && a > i * .035 && a < (n === 3 ? .7 : .28) + i * .03) { const d = to.map((v, q) => v - from[q]), L = hypot(...d), m = arcs[i]; place(m, GOAL + from[0], from[1], from[2], (h * 1.6 + i * .1) % .4); m.rotation.set(0, -atan2(d[2], d[0]), Math.asin(d[1] / L), 'YZX'); m.scale.set(L / 32, 1, 1); }
        from = to; if (shock && random() < .3) spark(GOAL + x + wide(8), 6 + random() * 24, z + wide(8), [wide(80), 20 + random() * 50, wide(80)], any(['#ffffff', '#a6d8ff', '#62aaff']), .35, .7 + random(), 150);
        if (h > 3 && random() < .08) spark(GOAL + x + wide(20), 4, z + wide(8), [0, 14, 0], '#5a5a66', 1, 1.6, 0);
      });
    },
    plasma_orb(h, F) {
      const E = 2.9; F.forEach((f, i) => {
        const [x, z] = SPOT[i], k = clamp((h - .55 - i * .07) / 1.9, 0, 1), p = k ** 2.4, a = atan2(z, x) + p * 7, r = hypot(x, z);
        // 버티며 끌려가다 발이 들리고, 빙글 돌아 삼켜진다
        if (h < E) { const drag = clamp((h - .45) / .8, 0, 1) * .22, q = r * (1 - drag) * (1 - p); put(f, cos(a) * q, p * 22, sin(a) * q, 0, 1 - p * .8, p * 8); f.rotation.x = p * 5; f.rotation.z = (h > .45 ? .22 * (1 - p) : 0) * (x > 0 ? 1 : -1); f.hurt(p * .5, DARK); f.visible = k < 1; }
        else { const t = h - E, q = ease(t / .75) * (r + 30), b = atan2(z || 4, x); f.visible = true; put(f, cos(b) * q, max(t > .5 ? 2 : 0, 20 + t * 70 - t * t * 170), sin(b) * q, -PI / 2 * ease(t / .5), min(1, .25 + t * 6)); f.hurt(t < .4 ? .5 : 0, RED); }
      });
      if (h > .4 && h < 2.7) for (let k = 0; k < 2; k++) { const a = random() * 6.3, r = 40 + random() * 16, y = random() * 8; spark(GOAL + cos(a) * r, y, sin(a) * r, [-cos(a) * r * 1.3 - sin(a) * 44, (24 - y) * 1.3, -sin(a) * r * 1.3 + cos(a) * 44], any(['#86603d', '#6fb548', '#8b8992', '#9a55e4']), .7, .8 + random() * 1.2, 0); }
    },
    goddess_fireball(h, F) {
      F.forEach((f, i) => {
        let [x, z] = SPOT[i], t0 = .5 + i * .07; const walk = i === 3, hot = h < 5;
        if (walk) { z = mix(66, -50, clamp((h - .4) / 4.4, 0, 1)); t0 = 1.9; }
        const on = h > t0, dead = !walk && h > 4.2 + i * .12, panic = on && !walk && !dead ? Math.abs(sin(h * 10 + i * 2)) * 3.5 : 0;
        put(f, x + (on && !walk && !dead ? sin(h * 5 + i * 2) * 3 : 0), walk ? 0 : h > .45 && h < .85 ? sin((h - .45) / .4 * PI) * 9 : panic, z, dead ? -PI / 2 * ease((h - 4.2 - i * .12) / .4) : 0); if (dead && h > 4.5 + i * .12) f.position.y = 2;
        if (walk) { f.rotation.y = PI / 2; for (const s of [-1, 1]) f.parts['leg' + s].rotation.z = h > .4 && h < 4.8 ? sin(h * (on ? 13 : 7)) * .6 * s : 0; } else if (on && !dead) { f.rotation.y += sin(h * 6 + i) * .5; for (const s of [-1, 1]) f.parts['leg' + s].rotation.z = sin(h * 14 + i) * .5 * s; }
        f.hurt(on && Math.floor(h * 2.4 + i * .4) % 2 ? .42 : on && hot ? .14 : 0, FIRE);
        if (on && h < 5.2) for (let k = 0; k < 1; k++) { const s = random(); spark(GOAL + x + wide(9), 3 + s * 28, z + wide(9), [wide(6), 18 + random() * 20, wide(6)], any(['#ffe071', '#ffae33', '#f9781a', '#e24a0c']), .35 + random() * .3, (1 - s * .5) * (1.6 + random() * 1.8), -30); }
      });
      if (h > .5 && h < 4.5 && random() < .5) { const a = random() * 6.3, r = random() * 38; spark(GOAL + cos(a) * r, 2, sin(a) * r, [wide(14), 34 + random() * 40, wide(14)], any(['#ffae33', '#ffe071', '#f9781a']), 1.1, .6 + random() * .7, 14); }
    },
    turret_arrow(h, F) {
      const W = [[.5, .9], [1.15, 1.55], [1.75, 2.15]], BIG = 2.35;
      F.forEach((f, i) => {
        const [x, z] = SPOT[i], n = W.findIndex(([a, b]) => h > a && h < b), beat = n >= 0 && Math.floor(h * 11 + i * 1.7) % 3 === 0, k = h - BIG;
        // 무리가 올 때마다 움찔하며 밀리고, 큰 화살에 나가떨어진다
        if (k > 0) { thrown(f, x, z, k, 20); f.hurt(k < .35 ? .5 : 0, RED); }
        else { const slide = W.reduce((q, [a]) => q + ease((h - a - .05) / .35), 0) * 1.6; put(f, x + slide + (beat ? wide(1.5) : 0), 0, z, n >= 0 ? (beat ? -.16 : -.06) : h > .3 ? .03 * sin(h * 6 + i) : 0); f.parts.head.rotation.z = h > .15 && h < .5 ? .35 : 0; f.hurt(beat ? .5 : 0, RED); }
      });
      if (h > 4) F.forEach(f => f.parts.head.rotation.z = 0);
    },
    turret_trident(h, F) {
      const OUT = 4;
      F.forEach((f, i) => {
        const [x, z] = SPOT[i], t0 = .45 + i * .09, up = ease((h - t0) / 1.1), r0 = hypot(x, z), spin = max(0, h - .2) ** 1.25 * 2.6, a = atan2(z, x || .1) - spin, r = mix(r0, 27 + i * 2, clamp((h - .2) / .9, 0, 1));
        const Y = up * (20 + i * 11 + sin(h * 3 + i * 2) * 4), wobble = sin(h * 5 + i);
        if (h < OUT + .1) { put(f, cos(a) * r, Y, sin(a) * r, up * (.8 + wobble * .25), 1, -a); f.rotation.x = up * wobble * .5; for (const q of [-1, 1]) f.parts['leg' + q].rotation.z = up * sin(h * 11 + i) * .6 * q; }
        else { const k = h - OUT - .1, T = .5 + i * .05, q = clamp(k / T, 0, 1), y0 = 20 + i * 11; put(f, cos(a) * (r + q * 10), max(2, y0 * (1 - q * q) + 2), sin(a) * (r + q * 10), mix(.9, -PI / 2, q), 1, 0); if (k > T && k < T + .3) f.position.y = 2 + sin((k - T) / .3 * PI) * 4; f.hurt(k > T && k < T + .35 ? .5 : 0, RED); return; }
        f.hurt(h > .6 && Math.floor(h * 2.5 + i) % 2 ? .32 : 0, WET);
      });
      // 삼지창은 물기둥 꼭대기까지 떠올랐다가 주인에게 돌아간다
      if (h > .35 && h < 2.5) { const m = models.turret_trident, k = clamp((h - 1.35) / 1.15, 0, 1); m.visible = true; if (h < 1.35) { const q = (h - .35) / 1; m.position.set(GOAL, 14 + ease(q) * 78, 0); m.rotation.set(0, q * 14, PI / 2); } else { const e = k * k * (3 - 2 * k); m.position.set(mix(GOAL, START - 20, e), 92 - e * 62 + sin(e * PI) * 14, 0); m.rotation.set(0, 0, PI + mix(-.9, .35, e)); } m.pose(h * 2); for (let q = 0; q < 2; q++) spark(m.position.x + wide(7), m.position.y + wide(7), wide(7), [wide(8), -12, wide(8)], any(['#46b1e6', '#d3f6fd', '#ffffff']), .55, 1 + random(), 60); }
      if (h > .5 && h < 4.2) { const a = random() * 6.3, y = random() * 80, r = 13 + y * .1 + (y / 80) ** 3 * 17; spark(GOAL + cos(a) * r, y, sin(a) * r, [sin(a) * 80 + cos(a) * 20, 14, -cos(a) * 80 + sin(a) * 20], any(['#ffffff', '#8ddaf5', '#46b1e6']), .5, .8 + random() * 1.2, 80); }
    },
    love(h, F) {
      F.forEach((f, i) => { const [x, z] = SPOT[i], X = i ? x * 1.05 : -20, Z = i ? z : 6, on = h > .7 + i * .1 && h < 4.7, b = (h * 1.6 + i * .37) % 1; put(f, X, on && b < .45 ? sin(b / .45 * PI) * 5 : 0, Z); f.hurt(on ? max(0, .5 - b * .8) : 0, PINK); if (on && random() < .2) { const X0 = GOAL + X + wide(12), Y0 = 14 + random() * 20, c = any(['#7cf07a', '#b9ee7a', '#ff9cc2']), Z0 = Z + wide(12); for (const [p, q] of [[0, 0], [1.4, 0], [-1.4, 0], [0, 1.4], [0, -1.4]]) spark(X0 + p, Y0 + q, Z0, [0, 16, 0], c, 1, 1.4, 0); } });
      if (h < 4.6 && random() < .6) { const a = random() * 6.3, r = random() * 42; spark(GOAL + cos(a) * r, 8 + random() * 10, sin(a) * r, [wide(14), 10 + random() * 14, wide(14)], any(['#ffd0e2', '#ff9cc2', '#ffdf6a', '#ffffff']), 1.6, 1.2 + random(), 0); }
    },
    commander_projectile(h, F) {
      const B = 2.2, SPREAD = 1.3; F.forEach((f, i) => {
        const [x0, z0] = i ? SPOT[i] : [-24, 5], x = x0 * SPREAD, z = z0 * SPREAD, a = atan2(z, x), R = hypot(x, z), near = R - 11, m = grubs[i], t = h - B; let bite = false, lean = 0;
        // 알집이 뛸 때마다 흠칫 물러선다
        for (const q of [.95, 1.4, 1.75]) if (h > q && h < q + .3) lean = sin((h - q) / .3 * PI) * .12;
        put(f, x + cos(a) * lean * 14, 0, z + sin(a) * lean * 14, 0);
        if (t > 0) { const land = .55, crawl = (near - 17) / 20, r = t < land ? 17 * t / land : min(near, 17 + (t - land) * 20), y = t < land ? 10 * (1 - t / land) + sin(t / land * PI) * 26 : 0; bite = t > land + crawl; const s = min(1, .4 + t * 2) * .66; place(m, GOAL + cos(a) * r, y, sin(a) * r, t < land ? 0 : bite ? t - land - crawl : t * 1.2, t < land ? 'walk' : bite ? 'suck' : 'walk'); m.scale.setScalar(s); m.rotation.set(0, -PI / 2 - a, t < land ? t * 14 : 0); }
        const g = bite && (h * 1.7 + i * .3) % 1 < .4; f.hurt(g ? .45 : t > 0 && t < .2 ? .3 : 0, RED); if (bite) { f.rotation.z = sin(h * 9 + i) * .1; f.rotation.y += sin(h * 7 + i * 2) * .12; } if (g && random() < .3) spark(GOAL + cos(a) * near, 6, sin(a) * near, [wide(26), 12 + random() * 18, wide(26)], any(['#7d0d18', '#b01a22', '#4a0610']), .5, .8 + random(), 120);
      });
      if (h > .4 && h < B && random() < .25) spark(GOAL + wide(20), 10 + random() * 14, wide(20), [wide(10), -4, wide(10)], any(['#a93040', '#eb9184']), .5, 1, 90);
      if (h > B && h < B + .05) for (let k = 0; k < 26; k++) { const a = random() * 6.3; spark(GOAL + wide(10), 10 + random() * 14, wide(10), [cos(a) * (30 + random() * 60), 30 + random() * 80, sin(a) * (30 + random() * 60)], any(['#7d0d18', '#b01a22', '#de4438', '#4a0610']), .9, .8 + random() * 1.4, 170); }
    },
    angel_zombie_arrow(h, F) {
      const B = 1.7, END = 3.6; F.forEach((f, i) => {
        const [x, z] = i ? SPOT[i] : [0, 0];
        if (h < B) { const up = clamp((h - .4) / .3, 0, 1); put(f, x, 0, z, 0); f.parts.head.rotation.z = up * -.42 * (i ? .6 : 1); if (h > 1.45) f.position.x += wide(.8); f.hurt(!i && h > .4 ? .14 + .12 * sin(h * 11) : 0, GOLD); }
        else if (!i) { f.parts.head.rotation.z = 0; put(f, wide(.8) * (h < END ? 1 : 0), h < END ? 3 + sin(h * 6) * 1.2 : max(2, 3 - (h - END) * 8), 0, h > END ? -PI / 2 * ease((h - END) / .45) : -.1); f.hurt(h < END ? .82 : max(0, .6 - (h - END)), GOLD); }
        else { f.parts.head.rotation.z = 0; thrown(f, x, z, h - B, 21); f.hurt(h < B + .4 ? .5 : 0, GOLD); }
      });
      if (h > .4 && h < 1.5 && random() < .5) { const a = random() * 6.3, r = 20 + random() * 24; spark(GOAL + cos(a) * r, 2, sin(a) * r, [-cos(a) * 16, 34 + random() * 16, -sin(a) * 16], any(['#ffe98c', '#ffd34f']), .9, .7 + random() * .6, 0); }
      if (h > B && h < END) { const a = random() * 6.3, r = 9 + random() * 30; spark(GOAL + cos(a) * r, 2, sin(a) * r, [0, 40 + random() * 60, 0], any(['#fff8d2', '#ffe98c', '#ffd34f']), .9, .7 + random() * .9, 0); }
    },
    sword_ghoul(h) {
      const B = 2.8; line.forEach((f, i) => {
        const pull = clamp((h - .5) / 1.6, 0, 1), k = h - B; f.position.x = ROW[i] + (pull && k < 0 ? wide(.7) * pull : 0);
        if (k < 0) { const d = pull * pull * (h > 2.5 ? 1 : .8); f.position.z = -5 * d; f.position.y = 0; f.rotation.x = -.26 * d; f.hurt(h > .36 && h < .62 ? .5 : h > .6 ? .16 + .08 * sin(h * 9 + i) : 0, DARK); }
        else { f.position.z = -5 + ease(k / .75) * 40; f.position.y = max(k > .5 ? 2 : 0, k * 105 - k * k * 170); f.rotation.x = PI / 2 * ease(k / .5); f.hurt(k < .35 ? .5 : 0, RED); }
      });
      if (h > .5 && h < 2.6) { const x = 48 + wide(150), y = 21 + wide(56), z = wide(60) - 9; spark(x, max(2, y), z, [0, (21 - y) * 1.3, (-9 - z) * 1.3], any(['#b978ff', '#4f1a9c', '#e6ccff']), .7, .7 + random() * .9, 0); }
      if (h > B && h < B + .05) for (let k = 0; k < 30; k++) spark(48 + wide(150), 14 + random() * 14, -8, [wide(60), wide(110), wide(150)], any(['#b978ff', '#ffffff', '#4f1a9c', '#e6ccff']), .7, .8 + random() * 1.4, 60);
    }
  };
  const WET = [.35, .7, 1];
  const hide = () => { for (const n in field) field[n].visible = false; for (const m of extra) m.visible = false; for (const k in crowd) for (const f of crowd[k]) f.visible = false; for (const f of line) { f.position.y = f.position.z = 0; f.rotation.x = 0; } };
  // 효과가 둘레에 비추는 빛의 세기: [초, 빨강, 초록, 파랑, 주변 어둡기]
  const glowAt = (keys, h) => { let i = 0; while (i < keys.length - 1 && keys[i + 1][0] < h) i++; const a = keys[i], b = keys[min(i + 1, keys.length - 1)], k = b[0] > a[0] ? clamp((h - a[0]) / (b[0] - a[0]), 0, 1) : 0; return [1, 2, 3, 4].map(j => mix(a[j], b[j], k)); };
  return {
    hide, lamp: (n, h) => UPGRADES[n].lamp ? glowAt(UPGRADES[n].lamp, h) : [0, 0, 0, 0],
    // 날아오는 동안 기다리는 몹들. h < 0이면 아직 맞지 않은 것
    step(n, kind, h, dt) {
      hide(); const U = UPGRADES[n], rift = n === 'sword_ghoul', F = rift ? line : crowd[U.crowd || kind];
      if (!rift) F.forEach((f, i) => { f.visible = true; const s = n === 'angel_zombie_arrow' && !i ? [0, 0] : n === 'commander_projectile' ? (i ? SPOT[i].map(v => v * 1.18) : [-30.7, 7]) : n === 'love' ? (i ? [SPOT[i][0] * 1.05, SPOT[i][1]] : [-20, 6]) : SPOT[i]; put(f, s[0], 0, s[1]); f.hurt(0); f.parts.head.rotation.y = sin(performance.now() / 900 + i * 2) * .14; for (const q of [-1, 1]) f.parts['leg' + q].rotation.z = 0; });
      if (h < 0) return; if (h < U.length) place(field[n], U.at ?? GOAL, 0, rift ? -9 : 0, h); act[n](h, F, dt);
    },
    look(n, t) { hide(); place(field[n], 0, 0, 0, t % (UPGRADES[n].length + .3)); }
  };
}
