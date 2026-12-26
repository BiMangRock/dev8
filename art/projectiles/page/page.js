{
const $ = i => document.getElementById(i), cv = $('c'), { sin, cos, min, max, PI, hypot, atan2, random } = Math;
const mix = (a, b, k) => a + (b - a) * k, clamp = (x, a, b) => min(b, max(a, x));
// 이름, 누가 쏘나, 설명, 과녁, 날아가는 빠르기, 떨어지는 정도, 꼬리 색, 맞았을 때 색
const LIST = {
  love: ['하트', '힐러 영웅', '심장처럼 뛰면서 돌고, 작은 하트 셋이 둘레를 돌아요.', 'zombie', 70, 0, ['#ff94b4', '#ffd3e0'], ['#ff5b8d', '#ff94b4', '#ffd3e0']],
  plasma_orb: ['플라즈마 구', '플라즈마 마법사', '고리 두 개가 엇갈려 돌고, 겉에서 전기가 튀어요.', 'zombie', 60, 0, ['#3fd8ff', '#5b3df0'], ['#b5fbff', '#3fd8ff', '#5b3df0', '#ffffff']],
  sword_ghoul: ['검귀', '암살자 좀비 II', '칼에서 나간 초승달 모양 검기예요. 날아가면서 네 배까지 커지고, 적을 뚫고 지나가요.', 'villager', 95, 0, ['#9a2bf0', '#3d0d66'], ['#c56bff', '#6a16ad', '#ecc4ff']],
  lightning_projectile: ['번개 탄환', '번개 마법사', '지그재그로 꺾인 번개가 빠르게 날아가요.', 'zombie', 150, 0, ['#8fe6ff', '#fff27a'], ['#ffffff', '#fff27a', '#35a8ff']],
  goddess_fireball: ['불덩이', '화염의 여신', '금빛 고리를 두른 불덩이예요. 뒤로 불꽃이 길게 끌려요.', 'zombie', 100, 0, ['#ff7f16', '#ffb52e', '#e2440c'], ['#ff7f16', '#ffe36a', '#e2440c', '#5a5048']],
  commander_projectile: ['구더기 투사체', '좀비 커맨더', '구더기가 머리를 내밀고 꿈틀거리는 끈적한 덩어리예요.', 'villager', 90, 45, ['#6b8a22', '#435a18'], ['#9bbd35', '#cfe66a', '#435a18', '#e8dcae']],
  angel_zombie_arrow: ['천사의 화살', '엔젤 좀비, 종말의 사도, 크리킹', '깃털 대신 날개가 달려서 퍼덕이며 날아가요.', 'villager', 140, 14, ['#ffffff', '#fff3b0'], ['#ffffff', '#ffd95a', '#a6e4ff']],
  turret_arrow: ['터렛 화살', '주민 터렛', '에메랄드 촉과 초록 깃을 단 화살이에요.', 'zombie', 140, 22, ['#d9f7e4'], ['#2fd073', '#8bf5b2', '#ffffff']],
  zombie_boss_arrow: ['보스 화살', '좀비 보스', '뼈로 만든 대에 갈고리 촉을 달았고, 초록 독이 감돌아요.', 'villager', 140, 22, ['#6fb81c', '#b6ff3c'], ['#b6ff3c', '#6d1f27', '#3c6b12']],
  turret_trident: ['삼지창', '삼지창 터렛', '바다빛 창에 물살이 감겨 돌아요.', 'zombie', 130, 22, ['#49b4ff', '#b8f1ff'], ['#49b4ff', '#b8f1ff', '#1f6fd6']],
  guardian_snowball: ['수호 눈덩이', '수호 눈골렘', '얼음 가시가 돋은 눈덩이 뒤로 눈송이가 따라와요.', 'zombie', 100, 40, ['#ffffff', '#b4f0ff'], ['#ffffff', '#d3ebfa', '#5fc0ff']],
  guardian_potion: ['수호 물약', '수호 눈골렘 (물약)', '초록 물약병이 구르며 날아가고 거품이 새어 나와요.', 'zombie', 95, 45, ['#62cf2f', '#b2ff5c'], ['#62cf2f', '#b2ff5c', '#e9fbff', '#36921f']],
  demon1_bat: ['악마의 박쥐', '악마 좀비 1', '날개를 퍼덕이며 과녁을 향해 휘어서 날아가요.', 'villager', 75, 0, ['#7a0f1e', '#2a1220'], ['#c41f2a', '#ff4d3a', '#2a1220']]
};
const SIZE = { sword_ghoul: 44, turret_trident: 38, plasma_orb: 30, demon1_bat: 36, love: 30 }, MID = { plasma_orb: 4, love: 6, sword_ghoul: 4, turret_arrow: 0, angel_zombie_arrow: 1, zombie_boss_arrow: 0, turret_trident: 0 };
const START = -82, GOAL = 82, HIGH = 21;

const R = new THREE.WebGLRenderer({ canvas: cv, antialias: true, preserveDrawingBuffer: true }), scene = new THREE.Scene(), cam = new THREE.PerspectiveCamera(38, 1, 1, 2500);
const sky = [new THREE.Color('#7fb6ec'), new THREE.Color('#0c1230')], field = makeField(scene);
const target = { zombie: makeFigure('zombie'), villager: makeFigure('villager') };
for (const k in target) { target[k].position.x = GOAL + 6; scene.add(target[k]); }
// 발밑 그림자
const shadowOf = () => { const c = document.createElement('canvas'); c.width = c.height = 16; const g = c.getContext('2d'); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = hypot(x - 7.5, y - 7.5) / 8; if (d < 1) { g.fillStyle = `rgba(0,0,0,${.45 * (1 - d * d)})`; g.fillRect(x, y, 1, 1); } }
  const m = new THREE.Mesh(new THREE.PlaneGeometry(1, 1), new THREE.MeshBasicMaterial({ map: pixelTexture(c), transparent: true, depthWrite: false })); m.rotation.x = -PI / 2; m.position.y = .15; scene.add(m); return m; };
const shade = shadowOf(), targetShade = shadowOf(); targetShade.scale.set(18, 18, 1);
// 네모난 가루
const MANY = 420, dust = new THREE.InstancedMesh(new THREE.BoxGeometry(1, 1, 1), new THREE.MeshBasicMaterial(), MANY), bits = Array.from({ length: MANY }, () => ({ life: 0 })), M4 = new THREE.Matrix4(), tint = new THREE.Color(); let next = 0;
dust.frustumCulled = false; for (let i = 0; i < MANY; i++) dust.setColorAt(i, tint); scene.add(dust);
const spark = (x, y, z, v, color, life, size, fall) => { const b = bits[next]; Object.assign(b, { x, y, z, vx: v[0], vy: v[1], vz: v[2], life, all: life, size, fall }); dust.setColorAt(next, tint.set(color)); dust.instanceColor.needsUpdate = true; next = (next + 1) % MANY; };
const any = a => a[Math.floor(random() * a.length)], wide = n => (random() - .5) * n;

const models = {}; let now = 'plasma_orb', mode = 'fly', clock = 0, shot, slow = 1, stop = false, spin = false, night = 0, wantNight = 0;
const view = { yaw: 24, pitch: 12, zoom: 1 }, aim = { yaw: 24, pitch: 12 }, focus = new THREE.Vector3(0, 20, 0); let dist = 250;
const mid = n => MID[n] ?? 2;
const fire = () => { shot = { t: 0, x: START, y: HIGH, z: 0, hit: -1, trail: 0 }; clock = 0; const g = LIST[now], T = (GOAL - START) / g[4]; shot.vy = g[5] * T / 2; if (now === 'demon1_bat') shot.z = -46; };
function burst() {
  const g = LIST[now], big = now === 'plasma_orb' || now === 'goddess_fireball' || now === 'guardian_potion' ? 60 : 34;
  for (let i = 0; i < big; i++) { const a = random() * PI * 2, s = 14 + random() * 46; spark(GOAL, shot.y + wide(8), shot.z + wide(8), [cos(a) * s * .7, 10 + wide(70), sin(a) * s], any(g[7]), .5 + random() * .7, 1 + random() * 2.2, now === 'love' ? -30 : 70); }
}
function step(dt) {
  clock += dt; const g = LIST[now], m = models[now], who = target[g[3]];
  if (mode === 'fly') {
    const through = now === 'sword_ghoul', flying = shot.hit < 0 || through; shot.t += dt;
    if (flying) {
      const px = shot.x, py = shot.y, pz = shot.z; shot.x += g[4] * dt; shot.vy -= g[5] * dt; shot.y += shot.vy * dt;
      if (now === 'demon1_bat') { const k = clamp((shot.x - START) / (GOAL - START), 0, 1); shot.z = -46 * cos(k * PI / 2) + 0; shot.y = HIGH + 12 * sin(k * PI); }
      const dx = shot.x - px, dy = shot.y - py, dz = shot.z - pz; m.rotation.set(0, -atan2(dz, dx), atan2(dy, hypot(dx, dz)), 'YZX');
      for (shot.trail += dt * 34; shot.trail > 1; shot.trail--) { const w = through ? 26 * min(4, 1 + shot.t * 3) : 5; spark(shot.x - (through ? 14 : 9), shot.y + mid(now) + wide(5), shot.z + wide(w), [-6, wide(6), wide(6)], any(g[6]), .35 + random() * .4, .8 + random() * 1.1, 0); }
      if (shot.hit < 0 && shot.x >= GOAL) { shot.hit = shot.t; burst(); }
    }
    m.visible = flying && shot.x < GOAL + 130; m.position.set(shot.x, shot.y - mid(now), shot.z);
    const h = shot.hit < 0 ? 9 : shot.t - shot.hit; who.hurt(h < .4 ? .45 : 0);
    const push = h < 1.6 ? sin(min(1, h / .3) * PI / 2) * (1 - clamp((h - .8) / .8, 0, 1)) : 0; who.position.x = GOAL + 6 + push * 9; who.position.y = h < .3 ? sin(h / .3 * PI) * 4 : 0; who.rotation.z = -push * .12;
    if (shot.hit >= 0 && h > 2.1) fire();
  } else { m.visible = true; m.rotation.set(0, 0, 0); m.position.set(0, HIGH - mid(now), 0); }
  m.pose(now === 'sword_ghoul' && mode === 'look' ? clock % 2.5 : clock);
  shade.visible = m.visible; const s = now === 'sword_ghoul' ? 0 : 12; shade.scale.set(s, s, 1); shade.position.set(m.position.x, .15, m.position.z); if (!s) shade.visible = false;
  for (const k in target) { const f = target[k], on = mode === 'fly' && k === g[3]; f.visible = on; if (on) { const w = sin(performance.now() / 700) * .05; f.parts.head.rotation.y = w * 2; for (const q of [-1, 1]) if (f.parts['arm' + q]) f.parts['arm' + q].rotation.z = -80 * RAD + w * q; } }
  targetShade.visible = mode === 'fly'; targetShade.position.x = who.position.x;
  bits.forEach((b, i) => { if (b.life > 0) { b.life -= dt; b.vy -= b.fall * dt; b.x += b.vx * dt; b.y += b.vy * dt; b.z += b.vz * dt; if (b.y < .6) { b.y = .6; b.vx *= .8; b.vz *= .8; } } const s = b.life > 0 ? b.size * min(1, b.life / b.all * 2) : 0; M4.makeScale(s, s, s).setPosition(b.x || 0, b.y || -50, b.z || 0); dust.setMatrixAt(i, M4); }); dust.instanceMatrix.needsUpdate = true;
}
function place(dt) {
  const k = 1 - Math.exp(-dt * 7), wideView = cam.aspect > 1.1; if (spin) aim.yaw += dt * 28;
  view.yaw += (aim.yaw - view.yaw) * k; view.pitch += (aim.pitch - view.pitch) * k; night += (wantNight - night) * k;
  // 검귀는 커지므로 멀찍이서 본다
  const big = now === 'sword_ghoul', look = (SIZE[now] || 27) * (big ? 3.1 : 1), want = mode === 'look' ? look * 1.75 / min(1, cam.aspect) : (big ? 250 : wideView ? 150 : 165);
  const to = mode === 'look' ? [big ? -12 : 0, HIGH + (big ? 4 : 0), 0] : [clamp(shot.x, START, GOAL) * .82 + 8, big ? 24 : 18, 0];
  focus.lerp(new THREE.Vector3(...to), k); dist += (want - dist) * k;
  const y = view.yaw * RAD, p = view.pitch * RAD, d = dist * view.zoom; cam.position.set(focus.x + sin(y) * cos(p) * d, max(3, focus.y + sin(p) * d), focus.z + cos(y) * cos(p) * d); cam.lookAt(focus);
  DAY.value = 1 - night; scene.background = sky[0].clone().lerp(sky[1], night); field.cloud.opacity = .85 - night * .7;
}
const fit = () => { const w = cv.clientWidth, h = cv.clientHeight; if (!w || !h) return; R.setPixelRatio(min(2, devicePixelRatio)); R.setSize(w, h, false); cam.aspect = w / h; cam.updateProjectionMatrix(); };
function choose(n) { now = n; for (const k in models) models[k].visible = false; const g = LIST[n]; $('title').textContent = g[0]; $('msg').textContent = `${g[1]}. ${g[2]}`; for (const b of $('who').children) { const on = b.dataset.n === n; b.setAttribute('aria-pressed', on); if (on) b.scrollIntoView({ block: 'nearest', inline: 'nearest' }); } fire(); }
function act(m) { mode = m; for (const b of document.querySelectorAll('[data-m]')) b.setAttribute('aria-pressed', b.dataset.m === m); aim.yaw = view.yaw % 360; if (m === 'look') { aim.yaw = 35; aim.pitch = 20; } else { aim.yaw = 24; aim.pitch = 12; } fire(); }

// 단추에 넣을 작은 그림
function icon(n, canvas) {
  const s = new THREE.Scene(), m = models[n], h = (SIZE[n] || 23) * .4, c = new THREE.OrthographicCamera(-h * 4 / 3, h * 4 / 3, h, -h, 1, 600); m.pose(n === 'sword_ghoul' ? 0 : .1); m.visible = true; m.position.set(0, -mid(n), 0); s.add(m);
  c.position.set(57, 42, 82).multiplyScalar(2); c.lookAt(n === 'sword_ghoul' ? -5 : 0, 0, 0); iconR.render(s, c); canvas.getContext('2d').drawImage(iconR.domElement, 0, 0); scene.add(m); m.visible = false;
}
let iconR;
(async () => {
  for (const n in LIST) models[n] = await buildModel(MODELS[n]);
  iconR = new THREE.WebGLRenderer({ alpha: true, antialias: true, preserveDrawingBuffer: true }); iconR.setSize(128, 96, false);
  for (const n in LIST) { const b = document.createElement('button'), c = document.createElement('canvas'); b.id = 'p-' + n; b.dataset.n = n; c.width = 128; c.height = 96; icon(n, c); b.append(c, LIST[n][0]); b.onclick = () => { choose(n); history.replaceState(null, '', '#' + n.replace(/_/g, '-')); }; $('who').append(b); }
  iconR.dispose(); for (const n in models) models[n].traverse(o => { if (o.material) for (const u of ['map', 'glow']) o.material.uniforms[u].value.needsUpdate = true; });
  $('load').hidden = true; fit(); new ResizeObserver(fit).observe(cv);
  const fromHash = () => { const n = location.hash.slice(1).replace(/-/g, '_'); return LIST[n] ? n : 'plasma_orb'; }; addEventListener('hashchange', () => choose(fromHash()));
  now = fromHash(); act('fly'); choose(now); view.yaw = aim.yaw; window.ready = true;
  let last = performance.now(); const loop = t => { const dt = min(.05, (t - last) / 1000); last = t; if (!window.held) { if (!stop) step(dt * slow); place(dt); R.render(scene, cam); } requestAnimationFrame(loop); }; requestAnimationFrame(loop);
})();
// 콘솔에서 seek({n:'love', mode:'fly', t:1, yaw:30, pitch:10})로 원하는 순간을 멈춰 본다
window.seek = o => { window.held = true; if (o.n) choose(o.n); if (o.mode) act(o.mode); fire(); bits.forEach(b => b.life = 0); for (let t = 0; t < (o.t || 0); t += 1 / 60) step(1 / 60); wantNight = o.night ? 1 : 0; if (o.yaw != null) aim.yaw = o.yaw; if (o.pitch != null) aim.pitch = o.pitch; place(99); R.render(scene, cam); };

const toggle = (id, f) => $(id).onclick = e => { const on = e.currentTarget.getAttribute('aria-pressed') !== 'true'; e.currentTarget.setAttribute('aria-pressed', on); f(on); };
toggle('slow', on => slow = on ? .25 : 1); toggle('stop', on => stop = on); toggle('night', on => wantNight = on ? 1 : 0); toggle('spin', on => spin = on);
for (const b of document.querySelectorAll('[data-m]')) b.onclick = () => act(b.dataset.m);
for (const b of document.querySelectorAll('[data-v]')) b.onclick = () => { const v = b.dataset.v; if (v === 'top') { aim.yaw = 0; aim.pitch = 80; } else { aim.yaw = +v; aim.pitch = v === '35' ? 24 : 6; } view.yaw = ((view.yaw - aim.yaw) % 360 + 540) % 360 - 180 + aim.yaw; };
const held = new Map(); let pinch = 0;
cv.onpointerdown = e => { cv.setPointerCapture(e.pointerId); held.set(e.pointerId, [e.clientX, e.clientY]); pinch = 0; };
cv.onpointermove = e => { const p = held.get(e.pointerId); if (!p) return; const dx = e.clientX - p[0], dy = e.clientY - p[1]; held.set(e.pointerId, [e.clientX, e.clientY]);
  if (held.size > 1) { const [a, b] = [...held.values()], d = hypot(a[0] - b[0], a[1] - b[1]); if (pinch) view.zoom = clamp(view.zoom * pinch / d, .35, 1.8); pinch = d; return; }
  aim.yaw -= dx * .45; aim.pitch = clamp(aim.pitch + dy * .35, -20, 88); view.yaw = aim.yaw; view.pitch = aim.pitch; };
cv.onpointerup = cv.onpointercancel = e => { held.delete(e.pointerId); pinch = 0; };
cv.addEventListener('wheel', e => { e.preventDefault(); view.zoom = clamp(view.zoom * Math.exp(e.deltaY * .001), .35, 1.8); }, { passive: false });
cv.onkeydown = e => { const k = { ArrowLeft: [-12, 0], ArrowRight: [12, 0], ArrowUp: [0, 8], ArrowDown: [0, -8] }[e.key]; if (k) { e.preventDefault(); aim.yaw += k[0]; aim.pitch = clamp(aim.pitch + k[1], -20, 88); } };
}
