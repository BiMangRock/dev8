// 충격파 도안 페이지. 1블록 = 16, 앞은 -Z.
{
const $ = i => document.getElementById(i), { sin, cos, min, max, PI, exp, hypot, floor } = Math;
const clamp = (x, a, b) => min(b, max(a, x)), mix = (a, b, k) => a + (b - a) * k;
const LIFE = 4, REST = 1;
const KIND = {
  shockwave: { title: '충격파', caster: 'angel_zombie', speed: .3, shots: 1, add: true, power: .7, fight: '엔젤 좀비가 쏜 새벽빛 고리가 깃털을 흩날리며 퍼져요', still: '빛의 장막, 바깥으로 쓸려 나가는 깃털, 바닥의 문양', sky: ['#6fb1ea', '#d9efff'], dusk: ['#131a3c', '#4b5a92'] },
  raged_shockwave: { title: '분노한 충격파', caster: 'raged_angel_zombie', speed: .4, shots: 3, add: false, power: 1, fight: '분노한 천사 좀비가 0.5초마다 세 번 연달아 쏴요', still: '찢어진 붉은 장막, 휘도는 참격, 차례로 솟는 가시와 번개', sky: ['#6fb1ea', '#d9efff'], dusk: ['#1a0f2e', '#6b2c50'] }
};
const VIEW = { front: [-.32, .42], side: [-PI / 2 + .12, .34], top: [-.32, 1.35] };
const S = { who: 'shockwave', act: 'fight', view: 'front', t: 0, stop: matchMedia('(prefers-reduced-motion: reduce)').matches, slow: false, night: true, near: false, spin: false };
if (S.stop) S.t = 2;
const cam = { a: VIEW.front[0], e: VIEW.front[1], zoom: 1, ga: VIEW.front[0], ge: VIEW.front[1], d: 0, at: new THREE.Vector3() };

let gl;
try { gl = new THREE.WebGLRenderer({ canvas: $('c'), antialias: true }); }
catch (e) { $('load').textContent = '이 브라우저에서는 3D를 켤 수 없어요. 다른 브라우저로 열어 주세요.'; throw e; }
const scene = new THREE.Scene(), eye = new THREE.PerspectiveCamera(42, 1, 4, 6000);

// ---------- 배경: 마크 풀밭
const rnd = (s => () => (s = (s * 16807) % 2147483647) / 2147483647)(20261);
function paint(w, h, f) { const c = document.createElement('canvas'); c.width = w; c.height = h; const g = c.getContext('2d'); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const q = f(x, y); if (q) { g.fillStyle = q; g.fillRect(x, y, 1, 1); } } return pixelTexture(c); }
const pick = a => a[floor(rnd() * a.length)];
const G = ['#6fa247', '#7bb04f', '#649640', '#83b957', '#73a84a'], D = ['#866043', '#79553a', '#966c4a', '#6b4a32'], ST = ['#8a8a8a', '#7a7a7a', '#969696', '#6e6e6e'];
const edge = [...Array(16)].map(() => 2 + floor(rnd() * 3));
const TEX = {
  grass: paint(64, 64, () => pick(G)), path: paint(64, 64, (x, y) => ((x + (y >> 3 & 1) * 8) % 16 && y % 8) ? pick(['#8d8b88', '#82807d', '#97958f', '#8a8783']) : '#65635f'),
  side: paint(16, 16, (x, y) => y < edge[x] ? pick(G) : pick(D)), log: paint(16, 16, x => x % 4 == 1 ? '#3b2a17' : pick(['#5d4526', '#6b5130', '#54401f'])),
  leaf: paint(32, 32, () => rnd() < .16 ? null : pick(['#3f7a2c', '#4a8a34', '#356a25', '#579a3e'])), stone: paint(16, 16, (x, y) => (y % 8 == 7 || (x + (y > 7 ? 8 : 0)) % 16 == 15) ? '#5a5a5a' : pick(ST)),
  hay: paint(16, 16, (x, y) => y == 3 || y == 12 ? '#a8432f' : pick(['#c9a227', '#d9b53a', '#b8901d', '#e4c654'])), cloud: paint(2, 2, () => '#ffffff'),
  bloom: paint(16, 16, (x, y) => (x == 7 && y > 7) ? '#4a8a34' : hypot(x - 7, y - 5) < 2.4 ? '#f4d23c' : null), blade: paint(16, 16, (x, y) => ((x * 7 + 3) % 5 < 2 && y > 5 + (x * 5) % 8) ? pick(['#5f9a3c', '#7bb04f']) : null)
};
for (const k of ['grass', 'path']) TEX[k].wrapS = TEX[k].wrapT = THREE.RepeatWrapping;
const MAT = Object.fromEntries(Object.entries(TEX).map(([k, t]) => [k, mcMaterial(t, k == 'cloud' || k == 'bloom' || k == 'blade')]));
function geoOf(list) { // [x,y,z,w,h,d,반복]
  const P = [], N = [], U = [], F = [], I = [];
  for (const [x, y, z, w, h, d, ux = 1, uy = 1] of list) for (const [n, c] of [[[0,1,0],[[0,1,0],[1,1,0],[1,1,1],[0,1,1]]],[[0,-1,0],[[0,0,0],[1,0,0],[1,0,1],[0,0,1]]],[[0,0,-1],[[1,1,0],[0,1,0],[0,0,0],[1,0,0]]],[[0,0,1],[[0,1,1],[1,1,1],[1,0,1],[0,0,1]]],[[-1,0,0],[[0,1,0],[0,1,1],[0,0,1],[0,0,0]]],[[1,0,0],[[1,1,1],[1,1,0],[1,0,0],[1,0,1]]]]) {
    const b = P.length / 3; c.forEach((q, k) => { P.push(x + q[0] * w, y + q[1] * h, z + q[2] * d); N.push(...n); U.push(k == 1 || k == 2 ? ux : 0, k > 1 ? uy : 0); F.push(0, 0, 0); }); I.push(b, b + 1, b + 2, b, b + 2, b + 3); }
  const g = new THREE.BufferGeometry(); for (const [n, a, k] of [['position', P, 3], ['normal', N, 3], ['uv', U, 2], ['flat3', F, 3]]) g.setAttribute(n, new THREE.Float32BufferAttribute(a, k)); g.setIndex(I); return g;
}
const block = (mat, list) => { const m = new THREE.Mesh(geoOf(list), MAT[mat]); scene.add(m); return m; };
{
  const B = 16, HALF = 44 * B;
  const floorAt = (w, d, y, mat, x = 0, z = 0) => { const g = geoOf([[x - w / 2, y - 1, z - d / 2, w, 1, d, w / 64, d / 64]]); scene.add(new THREE.Mesh(g, MAT[mat])); };
  floorAt(HALF * 2, HALF * 2, 0, 'grass'); floorAt(5 * B, HALF * 2, .4, 'path');
  const sides = []; for (let i = -44; i < 44; i++) for (const s of [-1, 1]) { sides.push([i * B, -B, s > 0 ? HALF - .5 : -HALF - .5, B, B, 1], [s > 0 ? HALF - .5 : -HALF - .5, -B, i * B, 1, B, B]); } block('side', sides);
  const logs = [], leaves = [], tree = (x, z, h) => { logs.push([x * B, 0, z * B, B, h * B, B, 1, h]); for (const [r, a, b] of [[2, h - 2, 2], [1, h, 2]]) leaves.push([(x - r) * B, a * B, (z - r) * B, (2 * r + 1) * B, b * B, (2 * r + 1) * B, 2 * r + 1, b]); };
  TEX.leaf.wrapS = TEX.leaf.wrapT = TEX.log.wrapT = THREE.RepeatWrapping;
  for (let i = 0; i < 34; i++) { const a = i / 34 * 2 * PI, r = 27 + rnd() * 13; tree(floor(cos(a) * r), floor(sin(a) * r), 5 + floor(rnd() * 3)); }
  block('log', logs); block('leaf', leaves);
  const walls = []; for (let z = -15; z < 16; z += 6) for (const s of [-1, 1]) walls.push([(s > 0 ? 11 : -12) * B, 0, z * B, B, B, B], [(s > 0 ? 11.25 : -11.75) * B, B, (z + .25) * B, 8, 7, 8]); block('stone', walls);
  for (const [k, n] of [['blade', 150], ['bloom', 46]]) { const g = []; for (let i = 0; i < n; i++) { const x = floor(rnd() * 70 - 35) * B, z = floor(rnd() * 70 - 35) * B; if (Math.abs(x + 8) < 3.5 * B) continue; g.push([x, 0, z + 8, 16, 16, .01], [x + 8, 0, z, .01, 16, 16]); } block(k, g); }
  const cl = []; for (let i = 0; i < 26; i++) cl.push([rnd() * 3600 - 1800, 520 + rnd() * 60, rnd() * 3600 - 1800, 160 + rnd() * 240, 40, 120 + rnd() * 160]); block('cloud', cl);
}
// 과녁: 볏짚 허수아비
const dummy = new THREE.Group(); { const add = (m, l) => dummy.add(new THREE.Mesh(geoOf(l), MAT[m])); add('log', [[-2, 0, -2, 4, 14, 4], [-13, 18, -1.5, 26, 3, 3]]); add('hay', [[-5, 11, -4, 10, 13, 8], [-4, 24, -4, 8, 8, 8]]); scene.add(dummy); }
// 발밑 그림자
const blob = new THREE.Mesh(new THREE.CircleGeometry(9, 24).rotateX(-PI / 2), new THREE.MeshBasicMaterial({ color: 0, transparent: true, opacity: .32, depthWrite: false })); scene.add(blob);

// ---------- 모델
const model = {}, load = src => new Promise((ok, no) => { const i = new Image(); i.onload = () => ok(i); i.onerror = no; i.src = src; });
async function start() {
  for (const n in MODELS) { const tex = pixelTexture(await load(MODELS[n].tex)), glow = MODELS[n].glow && pixelTexture(await load(MODELS[n].glow)), many = KIND[n] ? KIND[n].shots : 1; model[n] = [...Array(many)].map(() => { const m = new BoxModel(MODELS[n], tex, glow, KIND[n] && KIND[n].add); scene.add(m.root); return m; }); }
  $('load').hidden = true; sync(true); requestAnimationFrame(frame);
}

const total = () => (S.act == 'fight' ? (KIND[S.who].shots - 1) * .5 + .35 : 0) + LIFE;
const FROM = 13 * 16; // 쏘는 자리 (z)
function place(clock) {
  const K = KIND[S.who], fight = S.act == 'fight', t = S.t;
  for (const n in model) for (const m of model[n]) m.root.visible = false;
  dummy.visible = blob.visible = fight; dummy.rotation.set(0, 0, 0); dummy.position.set(0, 0, 0);
  let focus = 0;
  if (fight) {
    const c = model[K.caster][0], y = 22 + sin(clock * 2.4) * 2; c.root.visible = true; c.root.position.set(0, y, FROM);
    const since = t - .35, shot = floor(since / .5), hit = since >= 0 && shot < K.shots && since - shot * .5 < .4;
    c.pose('fly', clock % 2, ...(hit ? [['attack1', min(.25, since - shot * .5)]] : []));
    blob.position.set(0, .8, FROM);
    for (let i = 0; i < K.shots; i++) {
      const u = t - .35 - i * .5, m = model[S.who][i]; if (u < 0 || u >= LIFE) continue;
      // 게임과 같은 속도: 1틱(0.05초)마다 speed 블록
      const d = u * 20 * K.speed * 16, len = hypot(FROM, y); m.root.visible = true;
      m.root.position.set(0, max(1, y + 8 - d * y / len), FROM - d * FROM / len); play(m, u);
      const r = hypot(m.root.position.z - 0, 0), R = sampleKeys(MODELS[S.who].anims.play.bones.bone2.scale, u)[0] * 4.5, near = 1 - Math.abs(r - R) / 40;
      if (near > 0) dummy.rotation.x = -near * .35 * (m.root.position.z > 0 ? 1 : -1) + sin(clock * 38) * near * .05;
      if (!i) focus = m.root.position.z;
    }
    if (t < .35) focus = FROM; else if (t - .35 >= LIFE) focus = -FROM * .7;
  } else { const m = model[S.who][0]; m.root.visible = true; m.root.position.set(0, 3, 0); play(m, min(t, LIFE - .001)); }
  return focus;
}

// 사라질 때 빛을 줄인다: 3.4초부터 4초까지
function play(m, u) { m.pose('play', u); m.glow.uniforms.power.value = KIND[S.who].power * (u < 3.4 ? 1 : max(0, 1 - (u - 3.4) / .6)); }

let last = 0, W = 0, H = 0;
function frame(now) {
  requestAnimationFrame(frame); const dt = min(.05, (now - last) / 1000 || 0); last = now;
  if (!S.stop) { S.t += dt * (S.slow ? .3 : 1); if (S.t > total() + REST) S.t = 0; }
  if (S.spin) cam.ga += dt * .35;
  draw(now / 1000, dt);
}
function draw(clock, dt) {
  const el = $('c'), w = el.clientWidth, h = el.clientHeight; if (w != W || h != H) { W = w; H = h; gl.setPixelRatio(min(2, devicePixelRatio)); gl.setSize(w, h, false); eye.aspect = w / max(1, h); eye.updateProjectionMatrix(); }
  const shown = min(S.t, total()), focus = place(S.stop ? S.t : clock), fight = S.act == 'fight', k = dt ? 1 - exp(-dt * 7) : 1, slow = dt ? 1 - exp(-dt * 3.2) : 1;
  const size = sampleKeys(MODELS[S.who].anims.play.bones.bone2.scale, min(shown, LIFE))[0];
  let want = fight ? (S.near ? 190 : 310) : (S.near ? 60 + size * 11 : 330); if (eye.aspect < 1.2) want *= mix(1.75, 1, clamp((eye.aspect - .5) / .7, 0, 1));
  const at = [0, fight ? 14 : S.near ? 4 + size : 10, fight ? (S.near ? focus : focus * .45) : 0];
  cam.a = mix(cam.a, cam.ga, k); cam.e = mix(cam.e, cam.ge, k); cam.d = cam.d ? mix(cam.d, want, slow) : want;
  if (cam.fresh) { cam.fresh = 0; cam.at.set(...at); cam.d = want; } else cam.at.lerp(new THREE.Vector3(...at), slow);
  const D = cam.d * cam.zoom, y = sin(cam.e), r = cos(cam.e);
  eye.position.set(cam.at.x + sin(cam.a) * r * D, max(6, cam.at.y + y * D), cam.at.z - cos(cam.a) * r * D); eye.lookAt(cam.at);
  gl.render(scene, eye);
  if (document.activeElement != $('time') || !S.stop) $('time').value = shown; $('sec').textContent = shown.toFixed(1) + '초';
}

// ---------- 조작
function sync(fresh) {
  const K = KIND[S.who]; document.documentElement.classList.toggle('raged', S.who == 'raged_shockwave');
  $('title').textContent = K.title; $('msg').textContent = K[S.act]; $('time').max = total();
  for (const [row, key, now] of [['who', 'w', S.who], ['acts', 'a', S.act], ['views', 'v', S.view]]) for (const b of $(row).querySelectorAll(`[data-${key}]`)) b.setAttribute('aria-pressed', b.dataset[key] == now);
  for (const i of ['stop', 'slow', 'night', 'near', 'spin']) $(i).setAttribute('aria-pressed', S[i]); $('stop').textContent = S.stop ? '재생' : '멈추기';
  const c = document.createElement('canvas'); c.width = 2; c.height = 256; const g = c.getContext('2d'), q = g.createLinearGradient(0, 0, 0, 256); const sky = S.night ? K.dusk : K.sky; q.addColorStop(0, sky[0]); q.addColorStop(.7, sky[1]); DAY.value.set(...(S.night ? [.4, .44, .62] : [1, 1, 1])); g.fillStyle = q; g.fillRect(0, 0, 2, 256);
  if (scene.background) scene.background.dispose(); scene.background = new THREE.CanvasTexture(c); if (fresh) cam.fresh = 1;
}
$('who').onclick = e => { const v = e.target.dataset.w; if (v) { S.who = v; if (!S.stop) S.t = 0; sync(1); } };
$('acts').onclick = e => { const v = e.target.dataset.a; if (v) { S.act = v; if (!S.stop) S.t = 0; sync(1); } };
$('views').onclick = e => { const v = e.target.dataset.v; if (v) { S.view = v; [cam.ga, cam.ge] = VIEW[v]; cam.a = cam.ga + ((cam.a - cam.ga + PI) % (2 * PI) + 2 * PI) % (2 * PI) - PI; cam.zoom = 1; sync(); } };
for (const i of ['stop', 'slow', 'night', 'near', 'spin']) $(i).onclick = () => { S[i] = !S[i]; sync(); };
$('time').oninput = e => { S.t = +e.target.value; S.stop = true; sync(); };
const touch = new Map(); let pinch = 0; const cv = $('c');
cv.onpointerdown = e => { cv.setPointerCapture(e.pointerId); touch.set(e.pointerId, [e.clientX, e.clientY]); pinch = 0; };
cv.onpointermove = e => { const o = touch.get(e.pointerId); if (!o) return; const n = [e.clientX, e.clientY];
  if (touch.size == 1) { cam.ga += (n[0] - o[0]) * .008; cam.ge = clamp(cam.ge + (n[1] - o[1]) * .006, .03, 1.5); S.view = ''; sync(); }
  touch.set(e.pointerId, n); if (touch.size == 2) { const [a, b] = [...touch.values()], d = hypot(a[0] - b[0], a[1] - b[1]); if (pinch) cam.zoom = clamp(cam.zoom * pinch / d, .3, 2); pinch = d; } };
cv.onpointerup = cv.onpointercancel = e => { touch.delete(e.pointerId); pinch = 0; };
cv.addEventListener('wheel', e => { e.preventDefault(); cam.zoom = clamp(cam.zoom * exp(e.deltaY * .001), .3, 2); }, { passive: false });
start().catch(() => { $('load').hidden = false; $('load').textContent = '도안을 불러오지 못했어요. 새로고침해 주세요.'; });
// 화면을 그림으로 확인할 때 쓰는 손잡이
window.preview = (o, t) => { Object.assign(S, o, { t, stop: true }); [cam.ga, cam.ge] = VIEW[S.view] || [cam.ga, cam.ge]; cam.a = cam.ga; cam.e = cam.ge; sync(1); draw(t, 0); };
}
