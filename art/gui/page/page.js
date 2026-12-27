// 마크 화면처럼 한 캔버스에 창을 그린다. 창 좌표는 layout.json과 같은 마크 GUI 칸이다.
{
const cv = document.getElementById('gui'), g = cv.getContext('2d'), main = document.querySelector('main'), $ = id => document.getElementById(id);
const calm = matchMedia('(prefers-reduced-motion: reduce)');
const INK = '#3a2617', SOFT = '#73532f', RED = '#a3302b', GREEN = '#2f6b2d', CREAM = '#fdf3d4', DIM = '#a9c4ba';
const atlas = new Image(); let S = 3, ox = 0, oy = 0, hot = [], mouse = null, ready = false, tip = null;

// ── 가진 것과 터렛 상태 ──
let bag, turrets, view = { win: 'shop', tab: 'turrets', egg: 9, pay: 0, qty: 1, bulk: false, turret: 'iron_golem_turret', utab: 0, sel: null, sure: null }, flash = null;
const have = k => bag[k] || 0, tok = (t, q) => q.includes('/') ? q : `i/${TREES[t].token}_point_token_${q}`;
function fill() {
  bag = { 'v/cobblestone': 32, 'v/gold_block': 2, 'v/iron_block': 3, 'v/diamond': 6, 'v/amethyst_block': 0, 'v/snow_block': 8, 'v/carved_pumpkin': 1, 'v/emerald': 48, 'v/emerald_block': 12, 'i/condensed_emerald': 1, 'v/xp_bottle': 20, 'v/rotten_flesh': 64, 'v/iron': 9, 'v/gold': 4, 'v/planks': 0 };
  TOKEN_ROWS.forEach(([k], i) => { bag[`i/${k}_point_token_low`] = [14, 9, 3, 21, 5, 0, 11, 12, 8][i]; bag[`i/${k}_point_token_mid`] = [4, 3, 1, 2, 5, 1, 0, 3, 2][i]; bag[`i/${k}_point_token_high`] = [1, 1, 0, 1, 1, 0, 1, 1, 0][i]; });
}
function setup(fresh) {
  turrets = {};
  for (const t in TREES) { const T = TREES[t], s = { up: {}, lv: fresh ? 1 : T.lv, hp: fresh ? T.base[0] : T.hp, need: fresh ? T.base[1] : T.xp[1], xp: fresh ? 0 : T.xp[0] };
    for (const n of T.lines || T.groups.flatMap(q => q[1])) s.up[n.id] = fresh && !(n.radio && n.at) ? 0 : n.at || 0;
    turrets[t] = s; }
  if (fresh) { turrets.villager_turret.up.fan = 0; turrets.villager_turret.up.single = 1; }
}
fill(); setup(false);
const enough = (c, n = 1) => c.every(([k, q]) => have(k) >= q * n);
const take = (c, n = 1) => c.forEach(([k, q]) => bag[k] = have(k) - q * n);
const say = (key, ok = true) => { flash = { key, t: performance.now(), ok }; };
const flashing = key => flash && flash.key == key && performance.now() - flash.t < 1300;

// ── 글자. 한글은 마크와 같은 Unifont, 숫자와 기호는 5x7 도트 ──
const DOT = { 0: '01110100011001110101110011000101110', 1: '00100011000010000100001000010001110', 2: '01110100010000100110010001000011111', 3: '01110100010000100110000011000101110', 4: '00010001100101010010111110001000010', 5: '11111100001111000001000011000101110', 6: '00110010001000011110100011000101110', 7: '11111000010001000100001000010000100', 8: '01110100011000101110100011000101110', 9: '01110100011000101111000010001001100',
  '/': '00001000100001000100010000100010000', '%': '10001100100001000100010000100110001', '+': '00000001000010011111001000010000000', '-': '00000000000000011111000000000000000', '.': '00000000000000000000000000000000010', ',': '00000000000000000000000000001000100', ':': '00000000100000000000000000010000000', '(': '00010001000100001000010000010000010', ')': '01000001000001000010000100010001000', '!': '00100001000010000100001000000000100', x: '00000000001000101010001000101010001', I: '11100010000100001000010000100011100', V: '10001100011000110001010100101000100' };
const DW = { I: 4, '.': 3, ',': 3, ':': 3, '!': 3, '(': 4, ')': 4, ' ': 4 }, DO = { '.': 3, ',': 2, ':': 2, '!': 2, '(': 1, ')': 1 };
const cw = c => DOT[c] ? DW[c] || 6 : c == ' ' ? 4 : c.charCodeAt(0) < 256 ? 5 : 9;
const wide = s => { let w = 0; for (const c of String(s)) w += cw(c); return w - 1; };
function put(s, x, y, color, shadow) {
  if (shadow) put(s, x + 1, y + 1, shadow);
  g.fillStyle = color; g.font = `${8 * S}px "Unifont part",monospace`; g.textBaseline = 'alphabetic';
  for (const c of String(s)) { const d = DOT[c];
    if (d) { const o = DO[c] || 0; for (let i = 0; i < 35; i++) if (d[i] == '1') g.fillRect(ox + (x + i % 5 - o) * S, oy + (y + (i / 5 | 0)) * S, S, S); }
    else if (c != ' ') g.fillText(c, ox + x * S, oy + (y + 7) * S);
    x += cw(c); }
  return x;
}
const mid = (s, x, w, y, c, sh) => put(s, Math.round(x + (w - wide(s)) / 2), y, c, sh);
function wrap(s, w) { const out = ['']; for (const word of s.split(' ')) { const a = out[out.length - 1], b = a ? a + ' ' + word : word; if (wide(b) <= w || !a) out[out.length - 1] = b; else out.push(word); } return out; }
const para = (s, x, y, w, c, max = 9) => wrap(s, w).slice(0, max).forEach((q, i) => put(q, x, y + i * 10, c));

// ── 그림 ──
const spr = (n, x, y, w, h) => { const a = ATLAS[n]; g.drawImage(atlas, a[0], a[1], a[2], a[3], ox + x * S, oy + y * S, (w || a[2]) * S, (h || a[3]) * S); };
const wid = (n, x, y) => { const a = LAYOUT.widgets[n], b = ATLAS.widgets; g.drawImage(atlas, b[0] + a[0], b[1] + a[1], a[2], a[3], ox + x * S, oy + y * S, a[2] * S, a[3] * S); };
function nine(n, x, y, w, h, e = 3) { // 모서리는 그대로, 가운데만 늘린다
  const a = LAYOUT.widgets[n], b = ATLAS.widgets, X = [0, e, a[2] - e, a[2]], Y = [0, e, a[3] - e, a[3]], U = [0, e, w - e, w], V = [0, e, h - e, h];
  for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) g.drawImage(atlas, b[0] + a[0] + X[i], b[1] + a[1] + Y[j], X[i + 1] - X[i], Y[j + 1] - Y[j], ox + (x + U[i]) * S, oy + (y + V[j]) * S, (U[i + 1] - U[i]) * S, (V[j + 1] - V[j]) * S);
}
const icon = (k, x, y, sz = 16) => spr(k, x, y, sz, sz);
// 마크 1.18의 테두리 글자(drawInBatch8xOutline)와 같은 모양. 밝은 바탕에서도 숫자가 읽힌다
function count(s, x, y, c) { for (let i = -1; i < 2; i++) for (let j = -1; j < 2; j++) if (i || j) put(s, x + i, y + j, '#2b1a12'); put(s, x, y, c); }
function stack(k, n, x, y, bad, quiet) { // 아이템과 개수. 마크처럼 오른쪽 아래에 겹쳐 쓴다
  icon(k, x, y); if (n && n !== 1 || bad) count(n, x + 16 - wide(n), y + 9, bad ? '#ff9d8c' : '#fff');
  if (!quiet) area(x, y, 16, 16, null, NAMES[k]);
}
const over = (x, y, w, h) => mouse && mouse.x >= x && mouse.x < x + w && mouse.y >= y && mouse.y < y + h;
function area(x, y, w, h, act, label, name) { if (act || label) hot.push({ x, y, w, h, act, label, name }); return over(x, y, w, h); }
function button(kind, x, y, w, h, act, name) { const o = act && over(x, y, w, h); if (act) area(x, y, w, h, act, null, name); nine('btn_' + (act ? kind + (o ? '_hover' : '') : 'off'), x, y, w, h, 4); return act ? '#fff' : '#d5d9d5'; }
function rect(x, y, w, h, c) { g.fillStyle = c; g.fillRect(ox + x * S, oy + y * S, w * S, h * S); }

// ── 터렛 모델 ──
let R = null, scene, cam, now3 = null, spin = 0, cheer = -9, lastModel = ''; const cache = {};
function start3() {
  try { R = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true }); } catch (e) { return; }
  R.setPixelRatio(1); scene = new THREE.Scene(); cam = new THREE.PerspectiveCamera(22, 1, 1, 900);
  scene.add(new THREE.HemisphereLight(0xffffff, 0xb9a48c, .78)); const s = new THREE.DirectionalLight(0xfff1d8, .62); s.position.set(-50, 90, -110); scene.add(s);
}
function getModel(id) {
  if (cache[id]) return cache[id]; const D = MODELS[id], o = cache[id] = { D, ok: false };
  const load = src => new Promise(r => { const i = new Image(); i.onload = () => r(i); i.src = src; });
  Promise.all([load(D.tex), load(D.glow)]).then(([a, b]) => { const T = [a, b].map(i => { const t = new THREE.Texture(i); t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false; t.needsUpdate = true; return t; });
    o.bones = buildModel(D, T[0], T[1], [b]); o.root = new THREE.Group(); for (const G of D.groups) if (!G.parent) o.root.add(o.bones[G.name]);
    pose(D, o.bones, 'idle', 0); o.root.updateMatrixWorld(true);
    // 접어 둔 부품(크기 0)은 빼고 크기를 잰다
    const B = new THREE.Box3(), q = new THREE.Box3(); o.root.traverse(m => { if (!m.isMesh) return; q.setFromObject(m); const z = q.getSize(new THREE.Vector3()); if (Math.max(z.x, z.y, z.z) > .5) B.union(q); });
    o.top = B.max.y; o.half = Math.max(-B.min.x, B.max.x, -B.min.z * .8, B.max.z * .8); o.ok = true; });
  return o;
}
function model(id, [x, y, w, h], t) {
  area(x, y, w, h, 'spin'); if (!R) return; const o = getModel(id); if (!o.ok) return;
  if (id != lastModel) { lastModel = id; spin = 0; cheer = -9; }
  if (now3 != o) { if (now3) scene.remove(now3.root); scene.add(o.root); now3 = o; }
  const W = w * S, H = h * S; if (R.domElement.width != W || R.domElement.height != H) R.setSize(W, H, false);
  const A = o.D.anim, c = t - cheer, up = A.cheer && c < A.cheer.length; pose(o.D, o.bones, up ? 'cheer' : 'idle', calm.matches ? (up ? A.cheer.length * .45 : 0) : up ? c : t % A.idle.length);
  o.root.rotation.y = spin + .42; const tall = Math.max(o.top + 14, o.half * 2 * h / w * .92), dist = tall / 2 / Math.tan(11 * Math.PI / 180);
  cam.aspect = w / h; cam.position.set(0, tall * .5 + dist * .16, -dist); cam.lookAt(0, tall / 2 - 7, 0); cam.updateProjectionMatrix();
  // 발밑 그림자
  g.fillStyle = 'rgba(30,15,8,.35)'; g.beginPath(); g.ellipse(ox + (x + w / 2) * S, oy + (y + h - 7) * S, w * .27 * S, 4 * S, 0, 0, 7); g.fill();
  R.render(scene, cam); g.drawImage(R.domElement, ox + x * S, oy + y * S);
}

// ── 상점 ──
function tabs(list, x, y, cur, set) { list.forEach(([k, n], i) => { const X = x + i * 70, on = k == cur, o = area(X, y, 68, 17, on ? null : () => set(k), null, n); wid(on ? 'tab_on' : o ? 'tab_hover' : 'tab', X, y); mid(n, X, 68, y + 5, on ? INK : CREAM, on ? null : '#4a2a15'); }); }
function shop(t) {
  spr('shop_' + view.tab, 0, 0); mid('터렛 상점', 106, 100, 9, '#fff', '#3d2110');
  tabs([['turrets', '터렛'], ['tokens', '토큰 교환'], ['barter', '물물교환']], 8, 28, view.tab, k => view.tab = k);
  icon('v/emerald', 268, 28); put(have('v/emerald'), 286, 33, '#fff', '#3d2110'); area(268, 28, 36, 16, null, '가진 에메랄드');
  if (view.tab != 'turrets') { const o = area(216, 30, 50, 13, () => view.bulk = !view.bulk, '가진 만큼 모두 바꿔요', '모두 바꾸기'); wid(view.bulk ? 'box_on' : 'box', 218, 31); put('모두', 232, 33, o ? '#ffe08a' : CREAM, '#3d2110'); }
  ({ turrets: shopTurrets, tokens: shopTokens, barter: shopBarter })[view.tab](t);
}
function shopTurrets(t) {
  const Q = LAYOUT.turrets;
  Q.cards.forEach(([x, y], i) => { const e = EGGS[i], on = i == view.egg, o = area(x, y, 61, 42, () => { view.egg = i; view.qty = 1; view.pay = 0; }, null, e.name);
    wid(on ? 'card_on' : o ? 'card_hover' : 'card', x, y); mid(e.short, x, 61, y + 3, INK); icon(`i/${e.egg}_spawn_egg`, x + 5, y + 13, 26);
    e.cost[0].forEach(([k, n], j) => stack(k, n, x + 40, y + (e.cost[0].length > 1 ? 10 + j * 15 : 19), have(k) < n, true)); });
  const e = EGGS[view.egg], c = e.cost[view.pay], n = view.qty, [ix, iy, iw] = Q.info; model(e.id, Q.stage, t);
  put(e.name, ix, iy, INK); para(e.text, ix, iy + 12, iw, SOFT, 3);
  let x = Q.cost[0]; const y = Q.cost[1];
  e.cost.forEach((o, j) => { const w = o.length * 19, X = x;
    if (j) { put('또는', x, y + 5, SOFT); x += 21; }
    o.forEach(([k, q]) => { wid('slot', x, y); stack(k, q * n, x + 1, y + 1, have(k) < q * n); x += 19; });
    if (e.cost.length > 1) { if (view.pay == j) rect(x - w, y + 19, w - 1, 2, '#b98322'); hot.push({ x: x - w, y, w, h: 20, act: () => view.pay = j, label: o.map(q => NAMES[q[0]]).join(', '), name: '값 고르기 ' + (j + 1) }); } });
  if (e.cost.length == 1) { put(NAMES[c[0][0]], x + 2, y + 1, INK); const ok = enough(c, n); put('가진 수 ' + have(c[0][0]), x + 2, y + 11, ok ? GREEN : RED); }
  const [qx, qy] = Q.qty, top = Math.min(64, ...c.map(([k, q]) => Math.floor(have(k) / q)));
  let co = button('plain', qx, qy, 13, 18, n > 1 ? () => view.qty-- : null, '하나 빼기'); mid('-', qx, 13, qy + 5, co); mid(n, qx + 13, 13, qy + 5, INK);
  co = button('plain', qx + 26, qy, 13, 18, n < top ? () => view.qty++ : null, '하나 더'); mid('+', qx + 26, 13, qy + 5, co);
  const [bx, by] = Q.buy, ok = enough(c, n), key = 'egg' + view.egg; co = button('buy', bx, by, 55, 18, ok ? () => { take(c, n); bag['e/' + e.id] = have('e/' + e.id) + n; view.qty = 1; say(key); cheer = clock; } : null, '사기');
  mid(flashing(key) ? '샀어요!' : ok ? '사기' : '재료 부족', bx, 55, by + 5, co, '#1c2a1a');
}
function trade(from, a, to, b, key) { const n = view.bulk ? Math.min(64, Math.floor(have(from) / a)) : 1; if (have(from) < a) return; bag[from] -= a * n; bag[to] = have(to) + b * n; say(key); }
function shopTokens() {
  const Q = LAYOUT.tokens;
  TOKEN_ROWS.forEach(([k, name], i) => { const y = Q.rows[i]; put(name, 13, y + 5, INK);
    const T = GRADES.map(q => `i/${k}_point_token_${q}`); [Q.low, Q.mid, Q.high].forEach((x, j) => { g.globalAlpha = have(T[j]) ? 1 : .35; stack(T[j], have(T[j]), x + 1, y + 2); g.globalAlpha = 1; });
    [[Q.to_mid, 9, 0], [Q.to_high, 3, 1]].forEach(([x, n, j]) => { const ok = have(T[j]) >= n, key = k + j, c = button('plain', x, y + 1, 70, 17, ok ? () => trade(T[j], n, T[j + 1], 1, key) : null, `${name} ${GRADE_KO[GRADES[j]]} 토큰 바꾸기`);
      const m = view.bulk && ok ? Math.floor(have(T[j]) / n) : 1, s = n * m + '개'; if (flashing(key)) return mid('바꿨어요!', x, 70, y + 6, c, '#4a2a15');
      const w = wide(s) + 18 + wide(m + '개'), X = Math.round(x + (70 - w) / 2); put(s, X, y + 6, c, '#4a2a15'); arrow(X + wide(s) + 4, y + 6, c); put(m + '개', X + wide(s) + 18, y + 6, c, '#4a2a15'); }); });
}
const arrow = (x, y, c) => { rect(x, y + 3, 7, 1, c); for (let i = 0; i < 4; i++) rect(x + 5 + i, y + i, 1, 7 - i * 2, c); };
function shopBarter() {
  const Q = LAYOUT.barter; ['에메랄드로 사기', '에메랄드로 바꾸기', '에메랄드 압축'].forEach((s, i) => put(s, ...Q.heads[i], SOFT));
  BARTER.forEach(([a, n, b, m], i) => { const [x, y] = Q.rows[i], w = 145, ok = have(a) >= n, key = 'b' + i, k = view.bulk && ok ? Math.min(64, Math.floor(have(a) / n)) : 1, o = area(x, y, w, 24, ok ? () => trade(a, n, b, m, key) : null, null, NAMES[b]);
    if (ok && o) rect(x, y, w, 24, '#fff6d8'); wid('slot', x + 3, y + 3); stack(a, n * k, x + 4, y + 4, !ok); wid(ok ? 'arrow_on' : 'arrow', x + 25, y + 8); wid('slot', x + 41, y + 3); stack(b, m * k, x + 42, y + 4);
    put(flashing(key) ? '바꿨어요!' : NAMES[b], x + 63, y + 3, flashing(key) ? GREEN : INK); put(ok ? '가진 수 ' + have(b) : '재료 부족', x + 63, y + 14, ok ? SOFT : RED); });
}

// ── 업그레이드 ──
const T = () => TREES[view.turret], U = () => turrets[view.turret];
const routeOf = s => T().lines.find(l => l.kind == 'route' && s.up[l.id]);
function lockOf(l, n) { // n단계를 배울 수 없는 까닭. dev6의 lockReason과 같은 규칙
  const s = U(), r = routeOf(s), sm = s.up.summon;
  if (l.kind == 'summon' && n >= 3 && (r ? s.up[r.id] : 0) < n - 2) return `루트 ${ROMAN[n - 3]} 먼저`;
  if (l.kind == 'route') { if (r && r != l) return '다른 루트를 골랐어요'; if (sm < 2) return '소환 II 먼저'; }
  if (l.kind == 'enchant' && sm < n) return `소환 ${ROMAN[n - 1]} 먼저`;
  if (l.kind == 'common' && n >= 3 && sm < 3) return '소환 III 먼저';
  return null;
}
function stepOf(l, n) { const s = U(), r = l.kind == 'route' && routeOf(s); if (s.up[l.id] >= n) return 'own'; if (r && r != l) return 'shut'; if (s.up[l.id] == n - 1 && !lockOf(l, n)) return 'open'; return 'lock'; }
const pays = list => list.map(o => o.map(([k, q]) => [tok(view.turret, k), q]));
function node(st, ic, x, y, o) { // 칸 하나
  const on = view.sel == o.key, hov = area(x, y, 22, 22, () => { view.sel = o.key; view.sure = null; }, o.tip, o.tip);
  wid('node_' + (st == 'open' && hov ? 'open_hover' : st), x, y);
  g.globalAlpha = st == 'lock' ? .5 : st == 'shut' ? .28 : 1; icon('u/' + ic, x + 3, y + 3); g.globalAlpha = 1;
  if (flashing('n' + o.key)) rect(x + 1, y + 1, 20, 20, `rgba(255,246,210,${1 - (performance.now() - flash.t) / 1300})`);
  if (o.badge !== undefined && o.badge !== '') { count(o.badge, x + 22 - wide(o.badge), y + 15, '#fff'); }
  if (on) wid('select', x - 2, y - 2);
  if (st == 'lock') wid('lock', x + 14, y - 2); else if (o.can) wid('up', x + 16, y - 3);
}
function upgrade(t) {
  const Q = LAYOUT.upgrade, D = T(), s = U(), e = EGGS.find(q => q.id == view.turret); spr('upgrade', 0, 0); mid(e.name, 86, 140, 11, '#fff', '#3d2110');
  model(view.turret, Q.stage, t);
  put('레벨 ' + s.lv, 13, 133, INK); const xp = Math.min(s.xp, s.need), q = `${xp}/${s.need}`; put(q, 88 - wide(q), 133, SOFT); bar('bar_xp', Q.xp, xp / s.need);
  put('체력', 13, 152, INK); const hp = `${s.hp}/${s.hp}`; put(hp, 88 - wide(hp), 152, SOFT); bar('bar_hp', Q.hp, 1);
  [...GRADES.map(k => tok(view.turret, k)), 'v/iron', 'v/gold', 'v/emerald'].forEach((k, i) => { const [x, y] = i < 3 ? Q.tokens : Q.items; g.globalAlpha = have(k) ? 1 : .35; stack(k, have(k), x + i % 3 * 26, y); g.globalAlpha = 1; });
  const list = D.lines ? [[0, '테크트리'], ...(D.lines.some(l => l.kind == 'common') ? [[1, '공통 강화']] : []), [9, '전투 기록']] : [[0, '업그레이드'], [9, '전투 기록']];
  tabs(list, 95, 28, view.utab, k => { view.utab = k; view.sel = null; first(); });
  if (view.utab == 9) return record(e); D.lines ? view.utab ? commons() : tree() : groups(); detail();
}
const bar = (n, [x, y, w, h], k) => { const a = LAYOUT.widgets[n], b = ATLAS.widgets, W = Math.round(w * k); if (W) g.drawImage(atlas, b[0] + a[0], b[1] + a[1], W, h, ox + x * S, oy + y * S, W * S, h * S); };
function link(n, x, y, w, h) { const a = LAYOUT.widgets['link_' + n], b = ATLAS.widgets; g.fillStyle = n == 'on' ? '#a9762a' : '#11302e'; g.fillRect(ox + x * S, oy + y * S, w * S, h * S); g.drawImage(atlas, b[0] + a[0] + 2, b[1] + a[1] + 2, 1, 1, ox + (x + 1) * S, oy + (y + 1) * S, (w - 2) * S, (h - 2) * S); }
function tree() {
  const D = T(), s = U(), P = 32, X0 = 101, Y = { A: 49, S: 79, B: 109, E: 141 }, [A, SM, B, E] = D.lines, c = i => X0 + i * P + 9, my = y => y + 9;
  const on = (l, n) => s.up[l.id] >= n;
  // 잇는 줄: 배운 곳까지 금색
  const J = [];
  for (let i = 0; i < 4; i++) J.push([on(SM, i + 2), c(i), my(Y.S), P, 4]);
  for (const [l, y] of [[A, Y.A], [B, Y.B]]) { const off = stepOf(l, 1) == 'shut' ? 'shut' : 'off'; const v = (k, x) => J.push([k, x, Math.min(my(y), my(Y.S)), 4, Math.abs(y - Y.S) + 4, off]);
    v(on(l, 1), c(1)); J.push([on(l, 1), c(1), my(y), P / 2, 4, off]);
    for (let i = 0; i < 4; i++) { J.push([on(l, i + 2), c(i + 1.5), my(y), P, 4, off]); if (i < 3) J.push([on(l, i + 1), c(i + 1.5), my(y), P / 2 + 4, 4, off]), v(on(l, i + 1) && on(SM, i + 3), c(i + 2)); } }
  for (let i = 0; i < 5; i++) J.push([on(E, i + 1), c(i), my(Y.S), 4, Y.E - Y.S]);
  J.sort((a, b) => a[0] - b[0]).forEach(([k, x, y, w, h, off]) => link(k ? 'on' : off || 'off', x, y, w, h));
  const row = (l, x0, y) => l.icons.forEach((ic, i) => stage1(l, i, X0 + (x0 + i) * P, y)); row(SM, 0, Y.S); row(A, 1.5, Y.A); row(B, 1.5, Y.B); row(E, 0, Y.E);
  const col = l => stepOf(l, 1) == 'shut' ? '#5f8d84' : CREAM; for (const [l, y] of [[A, Y.A], [B, Y.B]]) l.name.split(' ').forEach((q, i) => put(q, X0 + 16, y + 2 + i * 10, col(l)));
  put('소환', X0 + 4.9 * P + 4, Y.S + 7, CREAM); put('인챈트', X0 + 4.9 * P + 4, Y.E + 7, CREAM);
}
function stage1(l, i, x, y) { const st = stepOf(l, i + 1); node(st == 'own' && i == 4 ? 'max' : st, l.icons[i], x, y, { key: l.id + i, tip: `${l.name} ${ROMAN[i]}`, badge: ROMAN[i], can: st == 'open' && pays(golemPay(i)).some(o => enough(o)) }); }
function commons() {
  T().lines.filter(l => l.kind == 'common').forEach((l, r) => { const y = 51 + r * 29; put(l.name, 101, y + 7, CREAM); for (let i = 0; i < 4; i++) link(U().up[l.id] > i + 1 ? 'on' : 'off', 157 + i * 31, y + 9, 31, 4); l.icons.forEach((_, i) => stage1(l, i, 148 + i * 31, y)); });
}
function groups() {
  const D = T(), s = U(), G = D.groups, dense = G.length > 3;
  const draw = (n, x, yy) => { const l = s.up[n.id], st = n.max && l >= n.max ? 'max' : l ? 'own' : n.needLv > s.lv ? 'lock' : 'open', key = n.id, ok = st != 'lock' && (st != 'max' || n.toggle) && pays(n.pay(l)).some(o => enough(o)); node(st, n.icon, x, yy, { key, tip: n.name, badge: n.radio || n.toggle || n.max == 1 ? '' : l || '', can: ok && !n.radio && !(n.toggle && l) }); };
  const spine = (x, yy, n, p) => { if (n > 1) link('off', x + 11, yy + 9, (n - 1) * p, 4); };
  if (dense) { const rows = [[G[0], 101, 47], [G[1], 101, 87], [G[2], 203, 87], [G[3], 101, 127]]; rows.forEach(([q, x, yy]) => { put(q[0], x, yy, DIM); spine(x, yy + 12, q[1].length, 25.5); q[1].forEach((n, i) => draw(n, Math.round(x + i * 25.5), yy + 12)); }); return; }
  G.forEach(([name, ns], i) => { const Y = G.length == 3 ? 50 + i * 39 : 60 + i * 52, p = ns.length > 3 ? 38 : 50, q = wrap(name, 44); q.forEach((k, j) => put(k, 101, Y + 12 - q.length * 5 + j * 10, DIM));
    spine(150, Y, ns.length, p); ns.forEach((n, j) => { draw(n, 150 + j * p, Y); mid(n.name, 150 + j * p - 14, 50, Y + 25, CREAM); }); });
}
function buyUp(o, act, key) { take(o); act(); say('n' + key); cheer = clock; view.sure = null; }
function detail() {
  const s = U(), D = T(), x = 101, w = 198; let title, text, right, list, act, key = view.sel, warn = false, msg = null, done = null;
  if (!key) return; let l = D.lines && D.lines.find(q => key.startsWith(q.id) && /^\d$/.test(key.slice(q.id.length)));
  if (l) { const i = +key.slice(l.id.length), st = stepOf(l, i + 1); title = `${l.name} ${ROMAN[i]}`; text = l.texts[i]; list = pays(golemPay(i)); right = '';
    if (st == 'own') done = '배웠어요'; else if (st != 'open') msg = lockOf(l, i + 1) || `${l.name} ${ROMAN[i - 1]} 먼저`;
    warn = l.kind == 'route' && !routeOf(s); act = () => { s.up[l.id]++; if (i < 4) view.sel = l.id + (i + 1); }; }
  else { const n = D.groups.flatMap(q => q[1]).find(q => q.id == key), v = s.up[n.id], full = n.max && v >= n.max; title = n.name; text = n.text; list = pays(n.pay(v));
    right = full && !n.toggle ? n.val(v, s) : n.toggle && v ? '켜짐 > 꺼짐' : `${n.val(v, s)} > ${n.val(v + 1, s)}`;
    if (n.radio && v) done = '사용 중'; else if (full && !n.toggle) done = n.max == 1 ? '배웠어요' : '최대 단계'; else if (n.needLv > s.lv) msg = `터렛 레벨 ${n.needLv} 필요`;
    act = () => { if (n.radio) for (const q of D.groups.flatMap(q => q[1])) if (q.radio) s.up[q.id] = 0; if (n.again) s.need = Math.ceil(s.need / 2); else if (n.toggle && v) s.up[n.id] = 0; else s.up[n.id]++; if (/^(health|hp1|hp64)$/.test(n.id)) s.hp += { health: 5, hp1: 4, hp64: 150 }[n.id]; };
    if (n.again) right = `필요 경험치 ${s.need} > ${Math.ceil(s.need / 2)}`; }
  put(title, x, 174, INK); if (right) { const [a, b] = right.split(' > '), ww = b === undefined ? wide(a) : wide(a) + wide(b) + 17; let X = x + w - ww; put(a, X, 174, SOFT); if (b !== undefined) { X += wide(a) + 4; arrow(X, 174, SOFT); put(b, X + 13, 174, GREEN); } }
  para(text, x, 185, w, SOFT, 2); const by = 201;
  if (done) { wid('check', x, by + 5); put(done, x + 14, by + 5, GREEN); return; } if (msg) { wid('lock', x, by + 4); put(msg, x + 13, by + 5, RED); return; }
  if (warn) para('고르면 반대쪽은 영영 잠겨요', x, by - 5 + 2, 74, RED, 2);
  else if (flashing('n' + key) || flash && flash.key.startsWith('n') && flashing(flash.key)) put('올렸어요!', x, by + 5, GREEN); else put(list.length > 1 ? '하나로 내기' : '값', x, by + 5, SOFT);
  list.forEach((o, i) => { const W = 62, X = 303 - (list.length - i) * 64, ok = enough(o), sure = view.sure == key + i, go = () => { if (warn && !sure) view.sure = key + i; else buyUp(o, act, key); };
    const c = button(sure ? 'warn' : 'buy', X, by - 1, W, 18, ok ? go : null, `${title} 사기 ${i + 1}`); if (sure) return mid('정말요?', X, W, by + 4, c, '#4a1512');
    const ww = o.length * 34 - 4; o.forEach(([k, q], j) => { const xx = Math.round(X + (W - ww) / 2) + j * 32; g.globalAlpha = ok ? 1 : .6; icon(k, xx, by); g.globalAlpha = 1; put(q, xx + 18, by + 4, ok ? '#fff' : '#ffd0c4', '#1c2a1a'); }); area(X, by - 1, W, 18, ok ? go : null, o.map(([k, q]) => `${NAMES[k]} ${q}개`).join(', ')); });
}
function record(e) { // 전투 기록 (보기용 숫자)
  const heads = ['전체', '이번 웨이브', '최고 웨이브'], heal = view.turret == 'healer_turret', rows = [['준 피해', ...(heal ? ['86.0', '12.0', '21.0'] : ['1284.5', '212.0', '340.5'])], ['처치', ...(heal ? [9, 1, 3] : [97, 18, 26])], ['회복', ...(heal ? ['742.0', '96.0', '158.0'] : ['64.0', '10.0', '18.0'])], ['받은 피해', '153.0', '22.5', '']];
  heads.forEach((h, i) => { const x = 148 + i * 51; h.split(' ').forEach((q, j, a) => mid(q, x, 51, (a.length > 1 ? 50 : 55) + j * 10, DIM)); }); rect(101, 72, 198, 1, '#1a4541');
  rows.forEach((r, j) => { const y = 79 + j * 21; put(r[0], 101, y, CREAM); r.slice(1).forEach((v, i) => mid(v, 148 + i * 51, 51, y, i ? CREAM : '#ffe08a')); if (j < 3) rect(101, y + 13, 198, 1, '#1a4541'); });
  put(e.name, 101, 175, INK); para('터렛을 회수했다가 다시 놓아도 기록이 남아요. 여기 숫자는 보기예요.', 101, 187, 198, SOFT, 3);
}
function first() { // 처음 고를 칸: 지금 살 수 있는 곳
  const D = T(), s = U(); if (view.utab == 9) return; if (D.lines) { const L2 = D.lines.filter(l => (l.kind == 'common') == (view.utab == 1)), l = L2.find(q => q.kind == 'route' && s.up[q.id] && s.up[q.id] < 5) || L2.find(q => s.up[q.id] < 5 && !lockOf(q, s.up[q.id] + 1)) || L2[0]; view.sel = l.id + Math.min(4, s.up[l.id]); }
  else view.sel = D.groups[0][1][0].id; view.sure = null;
}

// ── 한 장면 ──
let clock = 0;
function draw() {
  if (!ready) return; hot = []; g.setTransform(1, 0, 0, 1, 0, 0); g.clearRect(0, 0, cv.width, cv.height); g.imageSmoothingEnabled = false;
  view.win == 'shop' ? shop(clock) : upgrade(clock);
  const h = mouse && hot.filter(q => q.label && over(q.x, q.y, q.w, q.h)).pop(); if (h && !drag) { const w = wide(h.label) + 11; const x = Math.max(2, Math.min(h.x + (h.w - w) / 2, 310 - w) | 0), y = h.y > 24 ? h.y - 19 : h.y + h.h + 2; nine('tip', x, y, w, 17, 3); put(h.label, x + 6, y + 5, CREAM); }
  cv.style.cursor = drag ? 'grabbing' : !mouse ? '' : (q => q ? q.act == 'spin' ? 'grab' : 'pointer' : 'default')(hot.filter(q => q.act && over(q.x, q.y, q.w, q.h)).pop());
}
function size() {
  const b = main.getBoundingClientRect(); let d = Math.min(3, devicePixelRatio || 1); if (b.width < 640) d = Math.ceil(b.width * d / 316) * 316 / b.width; // 휴대폰에서는 창이 너비를 꽉 채우게
  cv.width = Math.round(b.width * d); cv.height = Math.round(b.height * d);
  S = Math.max(1, Math.floor(Math.min((cv.width + 1) / 316, cv.height / 232))); ox = Math.round((cv.width - 312 * S) / 2); oy = Math.round((cv.height - 228 * S) / 2); cv.dataset.d = d; draw();
}
const at = e => { const b = cv.getBoundingClientRect(), d = +cv.dataset.d; return { x: ((e.clientX - b.left) * d - ox) / S, y: ((e.clientY - b.top) * d - oy) / S }; };
let drag = null;
cv.addEventListener('pointerdown', e => { mouse = at(e); const h = hot.filter(q => q.act && over(q.x, q.y, q.w, q.h)).pop(); if (!h) { draw(); return; } if (h.act == 'spin') { drag = { x: e.clientX, s: spin }; cv.setPointerCapture(e.pointerId); } else { h.act(); if (e.pointerType != 'mouse') mouse = null; sync(); } draw(); });
cv.addEventListener('pointermove', e => { if (drag) spin = drag.s + (e.clientX - drag.x) * .012; if (e.pointerType == 'mouse') mouse = at(e); });
for (const n of ['pointerup', 'pointercancel']) cv.addEventListener(n, e => { drag = null; if (e.pointerType != 'mouse') mouse = null; });
cv.addEventListener('pointerleave', () => { if (!drag) mouse = null; });

// ── 창 밖의 단추 ──
$('turrets').insertAdjacentHTML('beforeend', EGGS.filter(e => TREES[e.id]).map(e => `<button id="t-${e.id}" data-t="${e.id}">${e.name}</button>`).join(''));
function sync() {
  for (const b of document.querySelectorAll('[data-w]')) b.setAttribute('aria-pressed', b.dataset.w == view.win); for (const b of document.querySelectorAll('[data-t]')) b.setAttribute('aria-pressed', view.win == 'upgrade' && b.dataset.t == view.turret);
  main.dataset.w = view.win;
}
document.querySelector('nav').addEventListener('click', e => { const b = e.target.closest('button'); if (!b) return; const d = b.dataset;
  if (d.w) { view.win = d.w; if (!view.sel) first(); } if (d.t) { view.win = 'upgrade'; view.turret = d.t; view.utab = 0; first(); }
  if (b.id == 'fill') fill(); if (b.id == 'fresh') { setup(true); view.win = 'upgrade'; view.utab = 0; first(); } if (b.id == 'grown') { setup(false); view.win = 'upgrade'; view.utab = 0; first(); } sync(); draw(); });
first(); sync(); start3();
let prev = 0, drawn = 0; const loop = ms => { requestAnimationFrame(loop); if (document.hidden || ms - drawn < 30) return; drawn = ms; clock += Math.min(.1, (ms - prev) / 1000); prev = ms; draw(); };
addEventListener('resize', size); new ResizeObserver(size).observe(main);
atlas.onload = () => document.fonts.load('16px "Unifont part"', '가').catch(() => 0).then(() => { ready = true; $('load').hidden = true; size(); requestAnimationFrame(loop); }); atlas.src = 'atlas.png';
window.guiState = view;
}
