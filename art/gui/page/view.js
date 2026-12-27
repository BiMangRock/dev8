// 상자 모델을 three.js 물체로 만든다. 각도 순서는 Blockbench와 같은 ZYX.
function buildModel(M, tex, glowTex, glows, keep = []) {
  const rad = Math.PI / 180, bones = {}, W = M.tw, H = M.th;
  const mat = new THREE.MeshLambertMaterial({ map: tex, alphaTest: .5, side: THREE.DoubleSide });
  const lit = new THREE.MeshBasicMaterial({ map: glowTex, alphaTest: .5, side: THREE.DoubleSide, polygonOffset: true, polygonOffsetFactor: -1, polygonOffsetUnits: -1 });
  for (const g of M.groups) {
    const b = new THREE.Group(); b.name = g.name;
    const p = M.groups.find(q => q.name === g.parent);
    const o = p ? p.pivot : [0, 0, 0];
    b.position.set(g.pivot[0] - o[0], g.pivot[1] - o[1], g.pivot[2] - o[2]);
    b.rotation.set(g.rot[0] * rad, g.rot[1] * rad, g.rot[2] * rad, 'ZYX');
    b.userData = { p: b.position.clone(), r: g.rot, pivot: g.pivot };
    bones[g.name] = b; if (p) bones[p.name].add(b);
  }
  // 빛나는 픽셀이 하나도 없는 상자는 빛 겹을 만들지 않는다
  let shines = () => true;
  if (glows) { const A = new Uint8Array(W * H); for (const im of glows) { const k = document.createElement('canvas'); k.width = W; k.height = H; const g = k.getContext('2d'); g.drawImage(im, 0, 0); const d = g.getImageData(0, 0, W, H).data; for (let i = 0; i < A.length; i++) if (d[i * 4 + 3] > 127) A[i] = 1; }
    shines = c => { const [w, h, d] = c.size, [u, v] = c.uv; for (let y = v; y < v + h + d; y++) for (let x = u; x < u + 2 * (w + d); x++) if (A[y * W + x]) return true; return false; }; }
  // 같은 뼈의 상자는 한 덩어리로 합친다 (그리는 횟수를 줄인다)
  const moves = new Set(keep); for (const n in M.anim) for (const b in M.anim[n].tracks) moves.add(b);
  for (const g of M.groups) if (moves.has(g.name) || !g.parent) { let q = g; while (q) { moves.add(q.name); q = M.groups.find(p => p.name === q.parent); } }
  const home = {}; for (const g of M.groups) { const m = new THREE.Matrix4(); let n = g.name; while (!moves.has(n) && bones[n].parent && bones[n].parent.name) { bones[n].updateMatrix(); m.premultiply(bones[n].matrix); n = bones[n].parent.name; } home[g.name] = [n, m]; }
  const parts = new Map(), put = (g0, k, geo0) => { const [g, m] = home[g0], geo = geo0.clone().applyMatrix4(m); const q = g + k; parts.has(q) ? parts.get(q).geo.push(geo) : parts.set(q, { g, k, geo: [geo] }); };
  for (const c of M.cubes) {
    const [w, h, d] = c.size, [u, v] = c.uv, i = c.infl, pv = bones[c.group].userData.pivot;
    const geo = new THREE.BoxGeometry(w + 2 * i, h + 2 * i, d + 2 * i), a = geo.attributes.uv;
    // three.js 면 순서: +X, -X, +Y, -Y, +Z, -Z  /  [왼쪽, 위, 오른쪽, 아래]
    const f = [[u, v + d, u + d, v + d + h], [u + d + w, v + d, u + 2 * d + w, v + d + h], [u + d + w, v + d, u + d, v],
      [u + d + 2 * w, v, u + d + w, v + d], [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h], [u + d, v + d, u + d + w, v + d + h]];
    const E = .02; f.forEach(([l0, t0, r0, b0], k) => { const l = l0 + E * Math.sign(r0 - l0), r = r0 - E * Math.sign(r0 - l0), t = t0 + E * Math.sign(b0 - t0), b = b0 - E * Math.sign(b0 - t0); [[l, t], [r, t], [l, b], [r, b]].forEach(([x, y], j) => a.setXY(k * 4 + j, x / W, 1 - y / H)); });
    // 두께가 0인 꽃잎은 옆면을 그리지 않는다
    if (!d) geo.setIndex([...geo.index.array].filter((_, k) => k >= 24)); if (!h) geo.setIndex([...geo.index.array].filter((_, k) => k >= 12 && k < 24));
    geo.translate(c.org[0] + w / 2 - pv[0], c.org[1] + h / 2 - pv[1], c.org[2] + d / 2 - pv[2]);
    put(c.group, 0, geo); if (shines(c)) put(c.group, 1, geo);
  }
  for (const { g, k, geo } of parts.values()) {
    const G = new THREE.BufferGeometry(), index = []; let base = 0;
    for (const q of geo) { for (const n of q.index.array) index.push(n + base); base += q.attributes.position.count; }
    for (const [n, z] of [['position', 3], ['normal', 3], ['uv', 2]]) { const A = new Float32Array(base * z); let o = 0; for (const q of geo) { A.set(q.attributes[n].array, o); o += q.attributes[n].array.length; } G.setAttribute(n, new THREE.BufferAttribute(A, z)); }
    G.setIndex(index); const mesh = new THREE.Mesh(G, k ? lit : mat); mesh.castShadow = !k; bones[g].add(mesh);
  }
  for (const n in bones) if (home[n][0] != n) { bones[n].removeFromParent ? bones[n].removeFromParent() : bones[n].parent.remove(bones[n]); delete bones[n]; }
  return bones;
}
// 키프레임 사이를 멈추지 않고 지나간다. 키마다 속도를 미리 구해 두고 3차 곡선으로 잇는다.
// (구간마다 느려졌다 빨라지게 하면 키를 지날 때마다 멈칫거린다)
function speeds(keys) {
  const n = keys.length, L = n - 1, loop = [1, 2, 3].every(c => Math.abs((keys[L][c] - keys[0][c]) % 360) < .01), step = keys[1][0] - keys[0][0], even = loop && n > 6 && keys.every((k, i) => Math.abs(k[0] - keys[0][0] - i * step) < .006);
  const d = (i, c) => { if (i < 0 || i >= L) { if (!loop) return 0; i = (i + L) % L; } const h = keys[i + 1][0] - keys[i][0]; return h > 0 ? (keys[i + 1][c] - keys[i][c]) / h : 0; };
  return keys.map((_, i) => [1, 2, 3].map(c => { const p = d(i - 1, c), q = d(i, c); return even ? (p + q) / 2 : p * q <= 0 ? 0 : 2 * p * q / (p + q); }));
}
function sample(keys, t) {
  const n = keys.length; if (n == 1) return keys[0].slice(1);
  let i = 0; while (i < n - 2 && t > keys[i + 1][0]) i++;
  const a = keys[i], b = keys[i + 1], h = b[0] - a[0], k = h > 0 ? Math.min(1, Math.max(0, (t - a[0]) / h)) : 1;
  if (n == 2) return [1, 2, 3].map(c => a[c] + (b[c] - a[c]) * k); // 태엽처럼 계속 도는 것은 일정한 속도로
  const V = keys.speed || (keys.speed = speeds(keys)), p = V[i], q = V[i + 1], k2 = k * k, k3 = k2 * k;
  return [1, 2, 3].map(c => (2 * k3 - 3 * k2 + 1) * a[c] + (k3 - 2 * k2 + k) * h * p[c - 1] + (3 * k2 - 2 * k3) * b[c] + (k3 - k2) * h * q[c - 1]);
}
const still = (tr, t) => Object.fromEntries(Object.entries(tr).map(([c, k]) => [c, [[0, ...sample(k, t)], [1e9, ...sample(k, t)]]]));
function pose(M, bones, name, t) {
  const A = M.anim[name], rad = Math.PI / 180;
  for (const n in bones) {
    const b = bones[n], u = b.userData, T = (A && A.tracks[n]) || {};
    const r = T.rotation ? sample(T.rotation, t) : [0, 0, 0], p = T.position ? sample(T.position, t) : [0, 0, 0], s = T.scale ? sample(T.scale, t) : [1, 1, 1];
    b.rotation.set((u.r[0] + r[0]) * rad, (u.r[1] + r[1]) * rad, (u.r[2] + r[2]) * rad);
    b.position.set(u.p.x + p[0], u.p.y + p[1], u.p.z + p[2]); b.scale.set(...s);
  }
}

