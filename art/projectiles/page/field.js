// 배경: 네모난 잔디 들판, 나무, 과녁이 되는 좀비와 주민. 16칸이 게임의 1블록.
const noise = (...k) => { let s = 0; k.forEach((v, i) => s += v * [127.1, 311.7, 74.7, 53.3][i]); s = Math.sin(s + 11.7) * 43758.5453; return s - Math.floor(s); };
const pickColor = (list, r) => list[Math.min(list.length - 1, Math.floor(r * list.length))];
function painted(w, h, paint) {
  const c = document.createElement('canvas'); c.width = w; c.height = h; const g = c.getContext('2d');
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const q = paint(x, y); if (q) { g.fillStyle = q; g.fillRect(x, y, 1, 1); } }
  return blockMaterial(pixelTexture(c));
}
const GRASS = ['#5d9a3c', '#67a844', '#6fb04a', '#79ba52', '#639f40'], DIRT = ['#7a5434', '#86603d', '#8f6a45', '#6d4a2e'];
const LEAF = ['#2f6b27', '#3a7c2f', '#458c38', '#2a5f23'], BARK = ['#5a4022', '#6b4d2b', '#4c351c'];
function makeField(scene) {
  const top = painted(64, 64, (x, y) => pickColor(GRASS, noise(x, y) * .8 + noise(x >> 2, y >> 2, 3) * .2));
  top.uniforms.map.value.wrapS = top.uniforms.map.value.wrapT = THREE.RepeatWrapping;
  const g = new THREE.PlaneGeometry(1600, 1600); g.rotateX(-Math.PI / 2); g.attributes.uv.array.forEach((v, i, a) => a[i] = v * 25); scene.add(new THREE.Mesh(g, top));
  const side = painted(16, 16, (x, y) => y < 3 + noise(x, 9) * 2 ? pickColor(GRASS, noise(x, y)) : pickColor(DIRT, noise(x, y, 5)));
  const topTile = painted(16, 16, (x, y) => pickColor(GRASS, noise(x, y, 7))), leaf = painted(16, 16, (x, y) => noise(x, y, 2) > .13 ? pickColor(LEAF, noise(x, y)) : null);
  const bark = painted(16, 16, (x, y) => pickColor(BARK, noise(x, y >> 2)));
  const cube = new THREE.BoxGeometry(16, 16, 16), put = (m, x, y, z) => { const b = new THREE.Mesh(cube, m); b.position.set(x * 16 + 8, y * 16 + 8, z * 16 + 8); scene.add(b); };
  const block = [side, side, topTile, side, side, side];
  for (let x = -18; x < 18; x++) for (let z = -20; z < -9; z++) { const h = Math.floor((-z - 9) * .33 + noise(x >> 1, z >> 1) * 1.7); for (let y = Math.max(0, h - 1); y < h; y++) put(block, x, y, z); }
  for (const [x, z, b, h] of [[-12, -8, 0, 5], [10, -9, 0, 6], [2, -13, 1, 5], [-20, -3, 0, 5], [18, -2, 0, 5]]) {
    for (let y = b; y < b + h; y++) put(bark, x, y, z);
    for (let y = -2; y < 2; y++) { const r = y < 0 ? 2 : 1; for (let i = -r; i <= r; i++) for (let k = -r; k <= r; k++) if ((i || k || y > 0) && !(Math.abs(i) === r && Math.abs(k) === r && noise(x + i, z + k, y) > .4)) put(leaf, x + i, b + h + y, z + k); }
  }
  const flower = ['#e8463c', '#f7d23e', '#f4f4f0', '#6f9cf0'].map(c => painted(8, 8, (x, y) => y > 3 && x === 4 ? '#3f7a2a' : (y > 0 && y < 4 && Math.abs(x - 4) + Math.abs(y - 2) < 2) ? (x === 4 && y === 2 ? '#ffe98a' : c) : null));
  const blade = painted(12, 10, (x, y) => (y > 9 - noise(x, 4) * 10) && x % 2 ? pickColor(GRASS, noise(x, y, 8)) : null);
  for (let i = 0; i < 130; i++) {
    const x = (noise(i, 1) - .5) * 520, z = -120 + noise(i, 2) * 300, isFlower = i % 4 === 0; if (Math.abs(z) < 16 || Math.hypot(x - 82, z) < 62) continue;
    const s = isFlower ? 8 : 12, q = new THREE.PlaneGeometry(s, isFlower ? 8 : 10); q.attributes.uv.array.forEach((v, k, a) => { if (k % 2) a[k] = 1 - v; });
    for (let k = 0; k < 4; k++) q.attributes.normal.setXYZ(k, 0, 1, 0);
    for (const r of [45, -45]) { const m = new THREE.Mesh(q, isFlower ? flower[i / 4 % 4] : blade); m.position.set(x, (isFlower ? 8 : 10) / 2, z); m.rotation.y = r * RAD; scene.add(m); }
  }
  // 네모난 해와 구름
  const cloud = new THREE.MeshBasicMaterial({ color: '#ffffff', transparent: true, opacity: .85 });
  for (let i = 0; i < 16; i++) { const m = new THREE.Mesh(new THREE.BoxGeometry(60 + noise(i, 1) * 90, 10, 40 + noise(i, 2) * 50), cloud); m.position.set((noise(i, 3) - .5) * 1100, 210 + noise(i, 5) * 40, -330 - noise(i, 4) * 330); scene.add(m); }
  return { cloud };
}
// 과녁. 몸은 마크 몹과 같은 크기의 상자로 만들고, 얼굴은 +X의 반대쪽(투사체가 오는 쪽)을 본다.
function makeFigure(kind) {
  const Z = kind === 'zombie', root = new THREE.Group(), parts = {};
  const skin = Z ? ['#4a7a3a', '#558843', '#5f944b', '#527f40'] : ['#b98468', '#c28d70', '#ba8163', '#c99478'], cloth = Z ? ['#1f8c8c', '#25999a', '#1b7f80'] : ['#5b3a26', '#66432d', '#50321f'], leg = Z ? ['#33307c', '#3b388a', '#2c2a6c'] : ['#4a2f1e', '#543725', '#412818'];
  const part = (name, parent, x, y, z, s, org, paint) => {
    const [X, Y, D] = s, W = 2 * (X + D), H = Y + D, faces = boxUV([0, 0], s), o = new THREE.Group(); o.position.set(x, y, z);
    const m = painted(W, H, (a, b) => { const front = a >= D + X && a < 2 * D + X && b >= D, q = front && paint.face && paint.face(a - D - X, b - D); return q || pickColor(paint.base, noise(a, b, X, Y)); });
    o.add(new THREE.Mesh(boxGeometry(...org, s, 0, faces, W, H), m)); o.mat = m; (parent || root).add(o); parts[name] = o; return o;
  };
  if (Z) {
    part('head', 0, 0, 24, 0, [8, 8, 8], [-4, 0, -4], { base: skin, face: (x, y) => y === 4 && (x === 1 || x === 2 || x === 5 || x === 6) ? '#101510' : y === 5 && (x === 3 || x === 4) ? '#3b6430' : y === 1 ? '#416d34' : null });
    part('body', 0, 0, 12, 0, [4, 12, 8], [-2, 0, -4], { base: cloth });
    for (const s of [-1, 1]) { part('arm' + s, 0, 0, 22, 6 * s, [4, 12, 4], [-2, -10, -2], { base: skin }).rotation.z = -80 * RAD; part('leg' + s, 0, 0, 12, 2 * s, [4, 12, 4], [-2, -12, -2], { base: leg }); }
  } else {
    const h = part('head', 0, 0, 24, 0, [8, 10, 8], [-4, 0, -4], { base: skin, face: (x, y) => y === 3 && x > 0 && x < 7 ? '#3a2216' : y === 4 && (x === 1 || x === 6) ? '#ffffff' : y === 4 && (x === 2 || x === 5) ? '#2f8a3a' : y === 7 && x > 1 && x < 6 ? '#8a5644' : null });
    part('nose', h, 0, 0, 0, [2, 4, 2], [-6, 1, -1], { base: ['#a9745a', '#b37d62'] });
    part('body', 0, 0, 6, 0, [6, 18, 8], [-3, 0, -4], { base: cloth, face: (x, y) => x === 3 || x === 4 ? '#7a5436' : null });
    const a = part('arms', 0, 0, 19, 0, [4, 4, 16], [-7, -4, -8], { base: cloth }); a.rotation.z = 12 * RAD;
    for (const s of [-1, 1]) part('leg' + s, 0, 0, 12, 2 * s, [4, 12, 4], [-2, -12, -2], { base: leg });
  }
  root.parts = parts; root.hurt = (v, hue = [1, .15, .1]) => { for (const n in parts) { const u = parts[n].mat.uniforms; u.hurt.value = v; u.hue.value.set(...hue); } };
  return root;
}
