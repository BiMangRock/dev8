// 강화 버전: 투사체가 맞은 자리에 남는 효과와, 그 안에 있는 몹들의 반응.
// 효과 모델은 다른 도안과 똑같이 geo, animation, 텍스처 파일로 되어 있다.
const UPGRADES = {
  guardian_snowball: { fx: 'frost_field', name: '서리 결계', text: '맞은 자리에 얼음 결계가 펼쳐지고, 안에 있는 적이 3초 동안 얼어붙어요.', dist: 159, eye: 16 },
  lightning_projectile: { fx: 'lightning_pillar', name: '번개 기둥', text: '맞은 자리에 번개가 연달아 내리꽂히고, 둘레의 적에게 옮겨붙어요.', dist: 232, eye: 46 },
  plasma_orb: { fx: 'plasma_blackhole', name: '작은 블랙홀', text: '둘레의 적을 가운데로 빨아들였다가 한꺼번에 터뜨려요.', dist: 172, eye: 20 },
  goddess_fireball: { fx: 'lava_pool', name: '용암 웅덩이', text: '땅이 녹아 불타요. 지나가는 적에게도 불이 붙어요.', dist: 168, eye: 14 },
  turret_arrow: { fx: 'arrow_rain', name: '화살비', text: '맞은 적의 머리 위로 화살 서른 발이 쏟아져요.', dist: 198, eye: 34 },
  turret_trident: { fx: 'whirlpool', name: '소용돌이', text: '물기둥이 솟아 적을 띄워 올리고, 삼지창은 주인에게 돌아가요.', dist: 215, eye: 40 },
  love: { fx: 'heal_garden', name: '치유 꽃밭', text: '맞은 자리에 꽃밭이 피어나고, 안에 있는 아군이 계속 회복해요.', dist: 159, eye: 16, crowd: 'villager' },
  commander_projectile: { fx: 'maggot_nest', name: '구더기 알집', text: '알집이 부풀다 터지고, 작은 구더기들이 기어 나와 달라붙어요.', dist: 155, eye: 14 },
  angel_zombie_arrow: { fx: 'light_brand', name: '빛의 낙인', text: '머리 위에 낙인이 새겨지고, 잠시 뒤 하늘에서 빛기둥이 떨어져요.', dist: 232, eye: 46 },
  sword_ghoul: { fx: 'space_rift', name: '공간 균열', text: '검귀가 지나간 길이 찢어진 채로 남아 있다가 한 번 더 터져요.', dist: 284, eye: 18, at: 48 }
};
async function makeUpgrades({ scene, spark, any, wide, GOAL, START, ROW, line, models }) {
  const { sin, cos, min, max, PI, hypot, atan2, random } = Math, clamp = (x, a, b) => min(b, max(a, x)), mix = (a, b, k) => a + (b - a) * k, ease = k => sin(clamp(k, 0, 1) * PI / 2);
  const load = async (n, count = 1) => { const a = []; for (let i = 0; i < count; i++) { const m = await buildModel(MODELS[n]); m.visible = false; scene.add(m); a.push(m); } return a; };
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
      F.forEach((f, i) => { const [x, z] = SPOT[i], t0 = .35 + hypot(x, z) * .012, on = h > t0 && h < t0 + 3.0; put(f, x + (h < t0 ? wide(.8) : 0), 0, z); f.hurt(on ? .55 : h < .3 && !i ? .45 : 0, on ? ICE : RED); if (h > t0 && h < t0 + 3.4) { place(shells[i], GOAL + x, 0, z, h - t0); shells[i].rotation.y = f.face; } if (Math.abs(h - t0 - 3.2) < dt) for (let k = 0; k < 16; k++) spark(GOAL + x + wide(12), 4 + random() * 28, z + wide(12), [wide(60), 20 + random() * 30, wide(60)], any(['#eaf9ff', '#86c8f7', '#ffffff']), .6, 2.4, 110); });
      if (h < 3.7 && random() < .7) { const a = random() * 6.3, r = random() * 44; spark(GOAL + cos(a) * r, 30 + random() * 14, sin(a) * r, [-sin(a) * 22, -9, cos(a) * 22], any(['#ffffff', '#bfe8ff']), 1.6, 1 + random(), 0); }
    },
    lightning_projectile(h, F) {
      let from = [0, 26, 0]; F.forEach((f, i) => { const [x, z] = SPOT[i], t0 = .15 + i * .16, on = h > t0 && h < 2.9, beat = Math.floor(h * 9 + i * 3) % 3; put(f, x + (on ? wide(1.6) : 0), on && beat === 1 ? 1.5 : 0, z + (on ? wide(1.6) : 0), h > 2.9 ? -PI / 2 * ease((h - 2.9) / .35) : 0); if (h > 3.2) f.position.y = 2; f.hurt(on && beat ? .5 : 0, VOLT);
        if (on && beat < 2) { const to = [x, 18, z], d = to.map((v, q) => v - from[q]), L = hypot(...d), a = arcs[i]; place(a, GOAL + from[0], from[1], from[2], (h * 1.3 + i * .1) % .4); a.rotation.set(0, -atan2(d[2], d[0]), Math.asin(d[1] / L), 'YZX'); a.scale.set(L / 32, 1, 1); }
        from = [x, 18, z]; if (on && random() < .35) spark(GOAL + x + wide(8), 6 + random() * 24, z + wide(8), [wide(70), 20 + random() * 50, wide(70)], any(['#ffffff', '#8fd0ff', '#4b93ff']), .35, 1.4, 120); });
    },
    plasma_orb(h, F) {
      F.forEach((f, i) => { const [x, z] = SPOT[i], k = clamp((h - .25 - i * .05) / 1.95, 0, 1), p = k * k, a = atan2(z, x) + p * 5, r = hypot(x, z) * (1 - p); if (h < 2.5) { put(f, cos(a) * r, p * 21, sin(a) * r, p * 5, 1 - p * .75, p * 6); f.hurt(p * .5, DARK); f.visible = k < 1; } else { f.visible = true; thrown(f, x, z, h - 2.5, 26); f.hurt(h < 2.9 ? .5 : 0, RED); } });
      if (h < 2.3) for (let k = 0; k < 2; k++) { const a = random() * 6.3, r = 46 + random() * 14, y = random() * 46; spark(GOAL + cos(a) * r, y, sin(a) * r, [-cos(a) * r * 1.5 - sin(a) * 34, (24 - y) * 1.5, -sin(a) * r * 1.5 + cos(a) * 34], any(['#b05cff', '#7a34d8', '#f8ecff']), .62, 1.5, 0); }
    },
    goddess_fireball(h, F) {
      F.forEach((f, i) => { let [x, z] = SPOT[i], t0 = .1 + i * .12; if (i === 3) { z = mix(74, -50, clamp(h / 4.2, 0, 1)); t0 = 1.2; } const on = h > t0, step = i === 3; put(f, x, on && !step ? Math.abs(sin(h * 9 + i)) * 2.5 : 0, z); if (step) { f.rotation.y = PI / 2; for (const s of [-1, 1]) f.parts['leg' + s].rotation.z = sin(h * 9) * .6 * s; } f.hurt(on && Math.floor(h * 2.4 + i * .4) % 2 ? .45 : on ? .16 : 0, FIRE);
        if (on && random() < .8) spark(GOAL + x + wide(9), 4 + random() * 26, z + wide(9), [wide(8), 26 + random() * 22, wide(8)], any(['#ff7f16', '#ffb52e', '#ffe36a', '#e2480c']), .5 + random() * .3, 2.2 + random() * 1.6, -20); });
      if (h < 4) { const a = random() * 6.3, r = random() * 42; spark(GOAL + cos(a) * r, 2, sin(a) * r, [wide(10), 30 + random() * 40, wide(10)], any(['#ffb52e', '#ffe36a', '#5a5048']), 1, 1 + random(), 10); }
    },
    turret_arrow(h, F) {
      F.forEach((f, i) => { const [x, z] = SPOT[i], on = h > .45 && h < 2.3, beat = Math.floor(h * 6 + i * 1.7) % 3 === 0; put(f, x + (on && beat ? wide(2) : 0), 0, z, h > 2.3 + i * .1 ? -PI / 2 * ease((h - 2.3 - i * .1) / .4) : on ? sin(h * 11 + i) * .1 : 0); if (h > 2.7 + i * .1) f.position.y = 2; f.hurt(on && beat ? .5 : 0, RED); });
      if (h > .4 && h < 2.2 && random() < .6) { const a = random() * 6.3, r = random() * 40; for (let k = 0; k < 4; k++) spark(GOAL + cos(a) * r, 1, sin(a) * r, [wide(34), 14 + random() * 26, wide(34)], any(['#2fd073', '#8bf5b2', '#7a5a3a']), .4, 1.4, 90); }
    },
    turret_trident(h, F) {
      F.forEach((f, i) => { const [x, z] = SPOT[i], up = ease((h - .15 - i * .06) / .9) * (1 - clamp((h - 3.4) / .45, 0, 1) ** 2), a = atan2(z, x || .1) - max(0, min(h, 3.5) - .2) * 5.2 * clamp((h - .1) / .6, 0, 1), r = mix(hypot(x, z), 31 + i * 1.5, clamp(h / .8, 0, 1)); put(f, cos(a) * r, up * (26 + i * 9 + sin(h * 4 + i) * 4), sin(a) * r, up * .9, 1, -a); f.hurt(h > .3 && h < 3.5 && Math.floor(h * 2.5 + i) % 2 ? .4 : 0, WET); if (h > 3.85) { put(f, cos(a) * r, 2, sin(a) * r, -PI / 2); if (h < 4.1) f.hurt(.5, RED); } });
      if (h > .35 && h < 1.5) { const m = models.turret_trident, k = (h - .35) / 1.15; m.visible = true; m.position.set(mix(GOAL, START, k), 24 + sin(k * PI) * 26, 0); m.rotation.set(0, 0, PI - (.5 - k) * 1.1); m.pose(h * 2); spark(m.position.x + wide(6), m.position.y + wide(6), wide(6), [0, -5, 0], any(['#5fc0ff', '#a9ecff']), .5, 1.4, 0); }
      if (h < 3.6) { const a = random() * 6.3, y = random() * 80, r = 16 + y * .28; spark(GOAL + cos(a) * r, y, sin(a) * r, [-sin(a) * -90, 24, cos(a) * -90], any(['#e8fdff', '#a9ecff', '#5fc0ff']), .5, 1.6, 30); }
    },
    love(h, F) {
      F.forEach((f, i) => { const [x, z] = SPOT[i], X = i ? x * 1.05 : -20, Z = i ? z : 6, on = h > .7 + i * .1 && h < 4.7, b = (h * 1.6 + i * .37) % 1; put(f, X, on && b < .45 ? sin(b / .45 * PI) * 5 : 0, Z); f.hurt(on ? max(0, .5 - b * .8) : 0, PINK); if (on && random() < .2) { const X0 = GOAL + X + wide(12), Y0 = 14 + random() * 20, c = any(['#7cf07a', '#b9ee7a', '#ff9cc2']), Z0 = Z + wide(12); for (const [p, q] of [[0, 0], [1.4, 0], [-1.4, 0], [0, 1.4], [0, -1.4]]) spark(X0 + p, Y0 + q, Z0, [0, 16, 0], c, 1, 1.4, 0); } });
      if (h < 4.6 && random() < .6) { const a = random() * 6.3, r = random() * 42; spark(GOAL + cos(a) * r, 8 + random() * 10, sin(a) * r, [wide(14), 10 + random() * 14, wide(14)], any(['#ffd0e2', '#ff9cc2', '#ffdf6a', '#ffffff']), 1.6, 1.2 + random(), 0); }
    },
    commander_projectile(h, F) {
      const B = 1.7; F.forEach((f, i) => { const [x0, z0] = i ? SPOT[i] : [-26, 6], x = x0 * 1.18, z = z0 * 1.18, a = atan2(z, x), R = hypot(x, z), near = R - 11, m = grubs[i], t = h - B; put(f, x, 0, z, 0); let bite = false;
        if (t > 0) { const go = .5 + (near - 15) / 22, r = t < .5 ? 15 * t / .5 : min(near, 15 + (t - .5) * 22), y = t < .5 ? sin(t / .5 * PI) * 22 + 8 * (1 - t / .5) : 0; bite = t > go; place(m, GOAL + cos(a) * r, y, sin(a) * r, bite ? t - go : t, bite ? 'suck' : 'walk'); m.scale.setScalar(.62); m.rotation.set(0, -PI / 2 - a, 0); }
        const g = bite && Math.floor(h * 1.7 + i * .3) % 2; f.hurt(g ? .45 : 0, RED); if (bite) f.rotation.z = sin(h * 14 + i) * .05; if (g && random() < .25) spark(GOAL + cos(a) * near, 5, sin(a) * near, [wide(26), 12 + random() * 18, wide(26)], any(['#9e1420', '#cf2a30', '#6d0a14']), .5, 1.2, 110); });
      if (h < B && random() < .3) spark(GOAL + wide(20), 14 + random() * 8, wide(20), [wide(8), 12, wide(8)], any(['#93b02c', '#c8e052', '#7d1b26']), .8, 1.3, 20);
      if (h > B && h < B + .06) for (let k = 0; k < 40; k++) spark(GOAL + wide(16), 8 + random() * 14, wide(16), [wide(110), 20 + random() * 70, wide(110)], any(['#9e1420', '#cf2a30', '#e2d3a0', '#5c0f20', '#93b02c']), .9, 1.6 + random() * 1.6, 120);
    },
    angel_zombie_arrow(h, F) {
      const B = 1.24; F.forEach((f, i) => { const [x, z] = i ? SPOT[i] : [0, 0]; if (h < B) { put(f, x, 0, z); f.hurt(!i ? .2 + .2 * sin(h * 12) : 0, GOLD); } else if (!i) { put(f, 0, 0, 0, h > B + 1.5 ? -PI / 2 * ease((h - B - 1.5) / .4) : wide(.06)); f.hurt(h < B + 1.5 ? .85 : 0, GOLD); if (h > B + 1.9) f.position.y = 2; } else { thrown(f, x, z, h - B, 17); f.hurt(h < B + .5 ? .5 : 0, GOLD); } });
      if (h > B && h < 3 && random() < .9) { const a = random() * 6.3, r = 8 + random() * 34; spark(GOAL + cos(a) * r, 2, sin(a) * r, [0, 50 + random() * 50, 0], any(['#ffefa6', '#ffffff', '#ffd95a']), .9, 1.4, 0); }
    },
    sword_ghoul(h) {
      const B = 1.9; line.forEach((f, i) => { const pull = h < B ? ease(h / 1.4) : 0, k = h - B; f.position.x = ROW[i] + (h < B ? wide(.8) * pull : 0); f.position.z = k < 0 ? -5 * pull : ease(k / .6) * 26; f.position.y = k < 0 ? 0 : max(k > .45 ? 2 : 0, k * 90 - k * k * 150); f.rotation.x = k < 0 ? -.12 * pull : PI / 2 * ease(k / .45); f.hurt(k > 0 && k < .4 ? .5 : k < 0 && h > .2 ? .25 : 0, k > 0 ? RED : DARK); });
      if (h < B) spark(48 + wide(150), random() * 44, wide(70), [0, wide(6), 0], any(['#c56bff', '#6a16ad', '#ecc4ff']), .5, 1.3, 0); else if (h < B + .06) for (let k = 0; k < 60; k++) spark(48 + wide(150), 14 + random() * 14, -8, [wide(50), wide(90), wide(130)], any(['#c56bff', '#ffffff', '#6a16ad', '#ecc4ff']), .8, 1.6 + random() * 1.8, 40);
    }
  };
  const WET = [.35, .7, 1];
  const hide = () => { for (const n in field) field[n].visible = false; for (const m of extra) m.visible = false; for (const k in crowd) for (const f of crowd[k]) f.visible = false; for (const f of line) { f.position.y = f.position.z = 0; f.rotation.x = 0; } };
  return {
    hide,
    // 날아오는 동안 기다리는 몹들. h < 0이면 아직 맞지 않은 것
    step(n, kind, h, dt) {
      hide(); const U = UPGRADES[n], rift = n === 'sword_ghoul', F = rift ? line : crowd[U.crowd || kind];
      if (!rift) F.forEach((f, i) => { f.visible = true; const s = n === 'angel_zombie_arrow' && !i ? [0, 0] : n === 'commander_projectile' ? (i ? SPOT[i].map(v => v * 1.18) : [-30.7, 7]) : n === 'love' ? (i ? [SPOT[i][0] * 1.05, SPOT[i][1]] : [-20, 6]) : SPOT[i]; put(f, s[0], 0, s[1]); f.hurt(0); f.parts.head.rotation.y = sin(performance.now() / 900 + i * 2) * .14; for (const q of [-1, 1]) f.parts['leg' + q].rotation.z = 0; });
      if (h < 0) return; if (h < U.length) place(field[n], U.at ?? GOAL, 0, rift ? -9 : 0, h); act[n](h, F, dt);
    },
    look(n, t) { hide(); place(field[n], 0, 0, 0, t % (UPGRADES[n].length + .3)); }
  };
}
