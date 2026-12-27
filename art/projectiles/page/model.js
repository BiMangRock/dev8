// GeckoLib이 읽는 geo, animation 파일을 게임과 같은 규칙으로 three.js 물체로 만든다.
// 파일 속 X는 게임과 좌우가 반대라서 읽을 때 뒤집는다. 날아가는 방향은 +X.
const RAD = Math.PI / 180, DAY = { value: 1 };
// 효과가 둘레에 비추는 빛. dim은 효과가 도드라지도록 주변을 조금 가라앉히는 정도
const LAMP = { at: { value: new THREE.Vector3() }, color: { value: new THREE.Vector3() }, reach: { value: 90 }, dim: { value: 0 } };
const VERT = 'varying vec2 u;varying vec3 n,w;void main(){u=uv;n=mat3(modelMatrix)*normal;w=(modelMatrix*vec4(position,1.)).xyz;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}';
// 마크의 몹 조명: 위쪽 두 방향에서 빛이 오고, 빛나는 픽셀은 밤에도 제 색을 낸다
const FRAG = `uniform sampler2D map,glow;uniform float hasGlow,day,hurt,alpha;uniform float glass,full,lampReach,lampDim;uniform vec3 hue,lampAt,lampColor;varying vec2 u;varying vec3 n,w;void main(){vec4 c=texture2D(map,u);if(c.a<.1||(glass>.5)!=(c.a<.99))discard;vec3 m=normalize(n);
float l=min(1.,.4+.6*(max(0.,dot(m,vec3(.162,.809,-.566)))+max(0.,dot(m,vec3(-.162,.809,.566)))));vec3 k=mix(vec3(.17,.2,.36),vec3(1.),day)*l*(1.-lampDim);
vec3 t=lampAt-w;float d=length(t)/lampReach;if(full>.5)k=vec3(1.);else k+=lampColor*max(0.,1.-d)*max(0.,1.-d)*(.45+.55*max(0.,dot(m,normalize(t))));
if(hasGlow>.5&&texture2D(glow,u).a>.1)k=vec3(1.);gl_FragColor=vec4(mix(c.rgb*k,hue,hurt),alpha*(glass>.5?c.a:1.));}`;
function pixelTexture(image) {
  const t = new THREE.Texture(image); t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false; t.flipY = false; t.needsUpdate = true; return t;
}
function blockMaterial(tex, glow) {
  return new THREE.ShaderMaterial({ vertexShader: VERT, fragmentShader: FRAG, side: THREE.DoubleSide, uniforms: { map: { value: tex }, glow: { value: glow || tex }, hasGlow: { value: glow ? 1 : 0 }, day: DAY, hurt: { value: 0 }, hue: { value: new THREE.Vector3(1, .15, .1) }, alpha: { value: 1 }, glass: { value: 0 }, full: { value: 0 }, lampAt: LAMP.at, lampColor: LAMP.color, lampReach: LAMP.reach, lampDim: LAMP.dim } });
}
// 반투명한 빛 겹(이름_glow.png): 밝기를 더해 그리고, 뒤의 것을 가리지 않는다
const LIGHT = 'uniform sampler2D map;uniform float alpha;varying vec2 u;void main(){vec4 c=texture2D(map,u);if(c.a<.01)discard;gl_FragColor=vec4(c.rgb,c.a*alpha);}';
const lightMaterial = tex => new THREE.ShaderMaterial({ vertexShader: VERT, fragmentShader: LIGHT, side: THREE.DoubleSide, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending, uniforms: { map: { value: tex }, alpha: { value: 1 } } });
// 상자의 면 가운데 그 텍스처에 칠해진 픽셀이 있는지 본다
function inkOf(image, from = 1, to = 255) {
  const c = document.createElement('canvas'); c.width = image.width; c.height = image.height; const g = c.getContext('2d'); g.drawImage(image, 0, 0); const d = g.getImageData(0, 0, c.width, c.height).data;
  return faces => Object.values(faces).some(([u, v, w, h]) => { for (let y = Math.min(v, v + h); y < Math.max(v, v + h); y++) for (let x = Math.min(u, u + w); x < Math.max(u, u + w); x++) { const a = d[(y * c.width + x) * 4 + 3]; if (a >= from && a <= to) return true; } return false; });
}
const loadImage = src => new Promise((ok, no) => { const i = new Image(); i.onload = () => ok(i); i.onerror = no; i.src = src; });
const turnTo = (o, r) => { o.rotation.order = 'ZYX'; o.rotation.set(-r[0] * RAD, -r[1] * RAD, r[2] * RAD); };

function boxGeometry(x, y, z, s, inflate, faces, W, H) {
  const i = inflate, x0 = x - i, y0 = y - i, z0 = z - i, x1 = x + s[0] + i, y1 = y + s[1] + i, z1 = z + s[2] + i;
  const corners = {
    east: [[x1, y1, z1], [x1, y1, z0], [x1, y0, z0], [x1, y0, z1], [1, 0, 0]], north: [[x1, y1, z0], [x0, y1, z0], [x0, y0, z0], [x1, y0, z0], [0, 0, -1]],
    west: [[x0, y1, z0], [x0, y1, z1], [x0, y0, z1], [x0, y0, z0], [-1, 0, 0]], south: [[x0, y1, z1], [x1, y1, z1], [x1, y0, z1], [x0, y0, z1], [0, 0, 1]],
    up: [[x1, y1, z1], [x0, y1, z1], [x0, y1, z0], [x1, y1, z0], [0, 1, 0]], down: [[x1, y0, z0], [x0, y0, z0], [x0, y0, z1], [x1, y0, z1], [0, -1, 0]] };
  const pos = [], nor = [], uv = [], idx = [];
  for (const f in faces) {
    const [u, v, w, h] = faces[f], c = corners[f], k = pos.length / 3;
    for (let j = 0; j < 4; j++) { pos.push(...c[j]); nor.push(...c[4]); }
    uv.push(u / W, v / H, (u + w) / W, v / H, (u + w) / W, (v + h) / H, u / W, (v + h) / H); idx.push(k, k + 1, k + 2, k, k + 2, k + 3);
  }
  const g = new THREE.BufferGeometry();
  for (const [n, a, z] of [['position', pos, 3], ['normal', nor, 3], ['uv', uv, 2]]) g.setAttribute(n, new THREE.Float32BufferAttribute(a, z));
  g.setIndex(idx); return g;
}
function pile(list) {
  const g = new THREE.BufferGeometry(), idx = []; let base = 0;
  for (const b of list) { for (const i of b.index.array) idx.push(i + base); base += b.attributes.position.count; }
  for (const [n, z] of [['position', 3], ['normal', 3], ['uv', 2]]) { const a = new Float32Array(base * z); let k = 0; for (const b of list) { a.set(b.attributes[n].array, k); k += b.attributes[n].array.length; } g.setAttribute(n, new THREE.BufferAttribute(a, z)); }
  g.setIndex(idx); return g;
}
const boxUV = ([u, v], [X, Y, Z]) => ({ east: [u, v + Z, Z, Y], north: [u + Z, v + Z, X, Y], west: [u + Z + X, v + Z, Z, Y], south: [u + 2 * Z + X, v + Z, X, Y], up: [u + Z, v, X, Z], down: [u + Z + X, v + Z, X, -Z] });

// full: 효과처럼 스스로 빛나서 주변 밝기와 상관없이 제 색으로 보이는 모델
async function buildModel(M, full) {
  const map = pixelTexture(await loadImage(M.tex)), glow = M.glow && pixelTexture(await loadImage(M.glow)), mat = blockMaterial(map, glow); mat.uniforms.full.value = full ? 1 : 0;
  const light = M.light && await loadImage(M.light), lit = light && inkOf(light), solid = inkOf(map.image, 253), clear = inkOf(map.image, 1, 252), pane = mat.clone(), beam = light && lightMaterial(pixelTexture(light));
  pane.uniforms = { ...mat.uniforms, glass: { value: 1 } }; pane.transparent = true; pane.depthWrite = false;
  // 흐려질 때 속의 상자가 비쳐 보이지 않도록 깊이만 먼저 그린다
  const veil = mat.clone(), veils = []; veil.uniforms = mat.uniforms; veil.colorWrite = false; veil.transparent = true;
  const W = M.geo.description.texture_width, H = M.geo.description.texture_height, root = new THREE.Group(), bones = {};
  for (const b of M.geo.bones) {
    const o = new THREE.Group(), p = b.pivot, up = b.parent ? bones[b.parent] : null;
    o.pivot = [-p[0], p[1], p[2]]; o.home = o.pivot.map((v, i) => v - (up ? up.pivot[i] : 0)); o.rest = b.rotation || [0, 0, 0];
    o.position.set(...o.home); turnTo(o, o.rest); (up || root).add(o); bones[b.name] = o;
    // 한 뼈에 달린 상자는 한 덩어리로 합쳐 그린다
    const heaps = {};
    for (const c of b.cubes || []) {
      const faces = Array.isArray(c.uv) ? boxUV(c.uv, c.size) : Object.fromEntries(Object.entries(c.uv).map(([f, q]) => [f, [...q.uv, ...q.uv_size]]));
      const box = boxGeometry(-(c.origin[0] + c.size[0]), c.origin[1], c.origin[2], c.size, c.inflate || 0, faces, W, H);
      const hinge = new THREE.Object3D(), q = c.pivot ? [-c.pivot[0], c.pivot[1], c.pivot[2]] : [0, 0, 0];
      hinge.position.set(...q.map((v, i) => v - o.pivot[i])); if (c.rotation) turnTo(hinge, c.rotation); hinge.updateMatrix();
      box.translate(...q.map(v => -v)); box.applyMatrix4(hinge.matrix);
      for (const [kind, has] of [['solid', solid(faces)], ['clear', clear(faces)], ['lit', light && lit(faces)]]) if (has) (heaps[kind] = heaps[kind] || []).push(box);
    }
    const mesh = (kind, material, order) => { if (!heaps[kind]) return null; const m = new THREE.Mesh(pile(heaps[kind]), material); m.renderOrder = order; m.frustumCulled = false; o.add(m); return m; };
    mesh('solid', mat, 2); mesh('clear', pane, 3); mesh('lit', beam, 4);
    if (heaps.solid) { const v = mesh('solid', veil, 1); v.visible = false; veils.push(v); }
  }
  const takes = {};
  for (const name in M.anims) {
    const tracks = [], A = M.anims[name].bones;
    for (const n in A) for (const ch in A[n]) tracks.push([bones[n], ch, Object.entries(A[n][ch]).map(([t, k]) => [+t, k.vector]).sort((a, b) => a[0] - b[0])]);
    takes[name] = { tracks, length: M.anims[name].animation_length, loop: M.anims[name].loop };
  }
  const at = (keys, t) => {
    if (t <= keys[0][0]) return keys[0][1];
    for (let i = 1; i < keys.length; i++) if (t <= keys[i][0]) { const [a, p] = keys[i - 1], [b, q] = keys[i], f = (t - a) / (b - a); return p.map((v, j) => v + (q[j] - v) * f); }
    return keys[keys.length - 1][1];
  };
  // name을 주지 않으면 첫 동작을 튼다. 반복하지 않는 동작은 마지막 자세에서 멈춘다.
  root.pose = (t, name = Object.keys(takes)[0]) => {
    const { tracks, length, loop } = takes[name]; t = loop ? t % length : Math.min(t, length);
    for (const n in bones) { const o = bones[n]; turnTo(o, o.rest); o.position.set(...o.home); o.scale.set(1, 1, 1); }
    for (const [o, ch, keys] of tracks) {
      const v = at(keys, t);
      if (ch === 'rotation') turnTo(o, v.map((x, i) => x + o.rest[i]));
      else if (ch === 'position') o.position.set(o.home[0] - v[0], o.home[1] + v[1], o.home[2] + v[2]);
      else o.scale.set(...v);
    }
  };
  root.fade = a => { mat.uniforms.alpha.value = a; mat.transparent = a < 1; if (beam) beam.uniforms.alpha.value = a; for (const v of veils) v.visible = a < 1; };
  return root;
}
