// geo.json과 animation.json을 GeckoLib이 게임에서 그리는 순서 그대로 three.js 물체로 만든다.
const RAD = Math.PI / 180;

// 낮과 밤: 바탕 그림에만 곱한다. 빛 겹은 어두워지지 않는다
const DAY = { value: new THREE.Vector3(1, 1, 1) };

// 마인크래프트 생명체 조명: 고정된 빛 두 개와 기본 밝기 0.4
function mcMaterial(tex, lit = false, bright = false) {
  return new THREE.ShaderMaterial({
    uniforms: { map: { value: tex }, lit: { value: lit ? 1 : 0 }, day: bright ? { value: new THREE.Vector3(1, 1, 1) } : DAY }, side: THREE.DoubleSide,
    vertexShader: `attribute vec3 flat3; uniform float lit; varying vec2 vUv; varying float vL;
      void main(){ vUv=uv; mat3 m=mat3(modelMatrix);
        vec3 n=normalize(mat3(cross(m[1],m[2]),cross(m[2],m[0]),cross(m[0],m[1]))*normal+vec3(0.,1e-9,0.));
        n=mix(n,abs(n),flat3);
        float a=max(0.,dot(n,normalize(vec3(.2,1.,-.7)))), b=max(0.,dot(n,normalize(vec3(-.2,1.,.7))));
        vL=max(lit,min(1.,.4+.6*(a+b)));
        gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.); }`,
    fragmentShader: `uniform sampler2D map; uniform vec3 day; varying vec2 vUv; varying float vL;
      void main(){ vec4 c=texture2D(map,vUv); if(c.a<.1) discard; gl_FragColor=vec4(c.rgb*vL*day,1.); }`
  });
}

// 빛 겹: 같은 모양을 한 번 더, 어둠에 물들지 않는 비치는 빛으로 그린다
function glowMaterial(tex, add) {
  return new THREE.ShaderMaterial({
    uniforms: { map: { value: tex }, power: { value: 1 } }, side: THREE.DoubleSide, transparent: true, depthWrite: false, blending: add ? THREE.AdditiveBlending : THREE.NormalBlending,
    vertexShader: `varying vec2 vUv; void main(){ vUv=uv; gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.); }`,
    fragmentShader: `uniform sampler2D map; uniform float power; varying vec2 vUv; void main(){ vec4 c=texture2D(map,vUv); c.a*=power; if(c.a<.01) discard; gl_FragColor=c; }`
  });
}

function pixelTexture(source) {
  const t = new THREE.Texture(source);
  t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false; t.flipY = false; t.needsUpdate = true;
  return t;
}

function cubeFaces(c, boneMirror) {
  const s = c.size, i = c.inflate || 0, o = [-(c.origin[0] + s[0]), c.origin[1], c.origin[2]];
  const lo = o.map(v => v - i), hi = o.map((v, k) => v + s[k] + i), P = (x, y, z) => [x ? hi[0] : lo[0], y ? hi[1] : lo[1], z ? hi[2] : lo[2]];
  const corner = {
    west: [P(0,1,1), P(0,1,0), P(0,0,0), P(0,0,1)], east: [P(1,1,0), P(1,1,1), P(1,0,1), P(1,0,0)],
    north: [P(0,1,0), P(1,1,0), P(1,0,0), P(0,0,0)], south: [P(1,1,1), P(0,1,1), P(0,0,1), P(1,0,1)],
    up: [P(0,1,1), P(1,1,1), P(1,1,0), P(0,1,0)], down: [P(0,0,0), P(1,0,0), P(1,0,1), P(0,0,1)] };
  const normal = { west: [-1,0,0], east: [1,0,0], north: [0,0,-1], south: [0,0,1], up: [0,1,0], down: [0,-1,0] };
  let uv = {};
  if (Array.isArray(c.uv)) {
    const [u, v] = c.uv, [x, y, z] = s.map(Math.floor);
    uv = { west: [u+z+x, v+z, z, y], east: [u, v+z, z, y], north: [u+z, v+z, x, y], south: [u+2*z+x, v+z, x, y], up: [u+z, v, x, z], down: [u+z+x, v+z, x, -z] };
  } else for (const f in c.uv) uv[f] = [...c.uv[f].uv, ...c.uv[f].uv_size];
  const swap = { west: 'east', east: 'west' };
  return Object.entries(uv).filter(([, q]) => q[2] && q[3]).map(([f, [u, v, w, h]]) => {
    const [a, b] = c.mirror ? [u, u + w] : [u + w, u];
    return { p: corner[(c.mirror || boneMirror) && swap[f] || f], n: normal[f], uv: [[a, v], [b, v], [b, v + h], [a, v + h]] };
  });
}

class BoxModel {
  constructor(data, tex, glow, add) {
    this.data = data; this.root = new THREE.Group(); this.bones = {};
    const mat = mcMaterial(tex, false, !!glow); this.glow = glow && glowMaterial(glow, add);
    for (const b of data.bones) {
      const g = new THREE.Group(), p = b.pivot || [0, 0, 0], q = b.rotation || [0, 0, 0];
      const parent = b.parent && this.bones[b.parent];
      g.userData = { pivot: new THREE.Vector3(-p[0], p[1], p[2]), rot: q };
      g.rotation.order = 'ZYX';
      (parent || this.root).add(g); this.bones[b.name] = g;
      if (parent) g.userData.home = g.userData.pivot.clone().sub(parent.userData.pivot); else g.userData.home = g.userData.pivot.clone();
      if (b.cubes) { const m = this.mesh(b, g.userData.pivot, mat); g.add(m); if (glow) { const l = new THREE.Mesh(m.geometry, this.glow); l.frustumCulled = false; g.add(l); } }
    }
    this.pose(null, 0);
  }
  mesh(bone, pivot, mat) {
    const pos = [], nor = [], uv = [], flat = [], idx = [], m = new THREE.Matrix4(), v = new THREE.Vector3(), { tw, th } = this.data;
    for (const c of bone.cubes) {
      const r = c.rotation || [0, 0, 0], p = c.pivot || [0, 0, 0], o = new THREE.Vector3(-p[0], p[1], p[2]);
      m.makeRotationFromEuler(new THREE.Euler(-r[0] * RAD, -r[1] * RAD, r[2] * RAD, 'ZYX'));
      const [x, y, z] = c.size, f = [y == 0 || z == 0, x == 0 || z == 0, x == 0 || y == 0].map(Number);
      for (const q of cubeFaces(c, bone.mirror)) {
        const base = pos.length / 3; idx.push(base, base + 1, base + 2, base, base + 2, base + 3);
        q.p.forEach((a, k) => { v.set(...a).sub(o).applyMatrix4(m).add(o).sub(pivot); pos.push(v.x, v.y, v.z);
          v.set(...q.n).applyMatrix4(m); nor.push(v.x, v.y, v.z); uv.push(q.uv[k][0] / tw, q.uv[k][1] / th); flat.push(...f); });
      }
    }
    const g = new THREE.BufferGeometry();
    for (const [n, a, k] of [['position', pos, 3], ['normal', nor, 3], ['uv', uv, 2], ['flat3', flat, 3]]) g.setAttribute(n, new THREE.Float32BufferAttribute(a, k));
    g.setIndex(idx); const mesh = new THREE.Mesh(g, mat); mesh.frustumCulled = false; return mesh;
  }
  // 여러 동작을 겹칠 때는 뒤의 동작이 앞의 동작을 덮는다
  pose(name, t, ...more) {
    const tracks = {}; const list = [[name, t], ...more];
    for (const [n, at] of list) { const a = n && this.data.anims[n]; if (a) for (const b in a.bones) tracks[b] = { ...tracks[b], ...Object.fromEntries(Object.entries(a.bones[b]).map(([c, k]) => [c, sampleKeys(k, at)])) }; }
    for (const n in this.bones) {
      const g = this.bones[n], u = g.userData, T = tracks[n] || {}, r = T.rotation || [0, 0, 0], p = T.position || [0, 0, 0], s = T.scale || [1, 1, 1];
      g.rotation.set(-(u.rot[0] + r[0]) * RAD, -(u.rot[1] + r[1]) * RAD, (u.rot[2] + r[2]) * RAD, 'ZYX');
      g.position.set(u.home.x - p[0], u.home.y + p[1], u.home.z + p[2]);
      g.scale.set(...s.map(q => Math.max(q, 1e-4)));
    }
  }
}

function sampleKeys(track, t) {
  if (track.vector) return track.vector;
  const k = track.sorted || Object.defineProperty(track, 'sorted', { value: Object.entries(track).map(([a, b]) => [+a, b.vector]).sort((a, b) => a[0] - b[0]) }).sorted;
  if (t <= k[0][0]) return k[0][1];
  for (let i = 1; i < k.length; i++) if (t <= k[i][0]) { const [a, p] = k[i - 1], [b, q] = k[i], f = (t - a) / (b - a); return p.map((x, j) => x + (q[j] - x) * f); }
  return k[k.length - 1][1];
}
