// Electrokinesis's rework, sketched (docs/electrokinesis-rework.md). Everything follows six rules, so it reads as one power:
//  1. Indigo is waiting, electric blue is live, white is now. No other colours. They are the blues of Sylar's lightning.
//  2. Real lightning: a leader feels its way, the stroke burns the whole path at once, it re-strikes, and dies to indigo.
//  3. An open line sags, crackles and does no harm. It hangs from body to body and follows them.
//  4. When the circuit closes, everything on it is struck on the same tick, and the rungs fly home along it.
//  5. Every hit answers: a flash on the near face, a jagged star on its plane, chips.
//  6. No clean circles. Where current meets the ground it crawls out in branches and leaves them burnt.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX, hand, bodyPoint } = K;
  const SHADOW = rgb(0x10172d), INDIGO = rgb(0x3d52b8), BLUE = rgb(0x5588ff), ION = rgb(0x84d5ff), CORE = rgb(0xeaf5ff);
  const STONE = rgb(0x7d7d80), DARK = rgb(0x3a3d44), STEEL = rgb(0x8d949e), COPPER = rgb(0xb8674a), WOOD = rgb(0x6b4d2e), SAND = rgb(0xd8c792), LAMP = rgb(0xffd890), DIRT = rgb(0x7a573a);
  const N = (a, b, k) => a + (b - a) * k, k01 = x => clamp(x, 0, 1), step = (t, a, n) => k01((t - a) / n);
  const chest = (p, y = 1.15) => [p[0], p[1] + y, p[2]], yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);

  // ---------------------------------------------------------------- lightning
  const cache = new Map();
  /** The one path a bolt takes from a to b: the same seed is the same path. Made by halving, as real channels wander. */
  function channel(a, b, seed, wander = 0.16) {
    const L = dist(a, b), lv = clamp(Math.round(Math.log2(L * 3.2)), 2, 6), n = 1 << lv, id = seed * 64 + lv;
    let off = cache.get(id);
    if (!off) {
      const x = new Float32Array(n + 1), y = new Float32Array(n + 1);
      for (let s = n, k = 1, q = 0; s > 1; s >>= 1, k *= 0.56) for (let i = s >> 1; i < n; i += s) { x[i] = (x[i - (s >> 1)] + x[i + (s >> 1)]) / 2 + (hash(seed, q++) - 0.5) * k; y[i] = (y[i - (s >> 1)] + y[i + (s >> 1)]) / 2 + (hash(seed, q++) - 0.5) * k; }
      if (cache.size > 4000) cache.clear();
      cache.set(id, off = [x, y]);
    }
    const [u, v] = basis(L < 1e-4 ? UP : sub(b, a)), w = wander * Math.min(L, 9), out = [];
    for (let i = 0; i <= n; i++) out.push(add(lerp(a, b, i / n), add(mul(u, off[0][i] * w), mul(v, off[1][i] * w))));
    return out;
  }
  /** A path drawn as current. heat 0: an open line's indigo; 0.5: live blue; 1: the white stroke. */
  function stroke(c, pts, w, a, heat = 1) {
    if (c.solid() || a <= 0.004) return;
    const day = c.daylight > 0.7;
    if (c.soft()) {
      c.ribbon(pts, w * 2.6, heat > 0.7 ? INDIGO : SHADOW, a * (day ? 0.5 : 0.3), a * (day ? 0.5 : 0.3));
      c.ribbon(pts, w * (1 + 0.3 * heat), heat > 0.7 ? CORE : mixc(INDIGO, BLUE, heat * 1.4), a * (day ? 0.95 : 0.55), a * (day ? 0.95 : 0.55));
      return;
    }
    c.ribbon(pts, w * (3 + 4.5 * heat), BLUE, a * (0.12 + 0.16 * heat), a * (0.12 + 0.16 * heat));
    c.ribbon(pts, w * (1.5 + heat), mixc(INDIGO, ION, k01(heat * 1.5)), a * (0.5 + 0.2 * heat), a * (0.5 + 0.2 * heat));
    if (heat > 0.25) c.ribbon(pts, w * 0.8, CORE, a * heat, a * heat);
  }
  /** A blue light, with a dark one under it so grass doesn't turn it green. */
  function gleam(c, p, r, a, col = BLUE) { if (a <= 0.01) return; if (c.soft()) c.glowAt(p, r * 0.9, INDIGO, 0.55 * a); else if (c.glow()) c.glowAt(p, r, col, a); }
  /** The light a stroke throws: a pool on the ground and a smaller one in the air above it, so neither is cut by the floor. */
  function flash(c, p, R, a) { if (c.solid() || a <= 0.01) return; c.disc([p[0], 0.045, p[2]], UP, R, c.soft() ? INDIGO : BLUE, (c.soft() ? 0.5 : 0.75) * a, 0); gleam(c, [p[0], R * 0.55, p[2]], R * 0.6, 0.6 * a); }
  /** Branches off a path's nodes, thinner, dying as they go. */
  function twigs(c, pts, w, a, seed, n, heat = 0.6, size = 1) {
    for (let i = 0; i < n; i++) {
      const j = 1 + Math.floor(hash(seed, i * 5 + 71) * (pts.length - 2)), p = pts[j], d = norm(sub(pts[Math.min(pts.length - 1, j + 1)], pts[j - 1])), b = basis(d), L = (0.5 + 1.1 * hash(seed, i + 91)) * size;
      const e = add(p, add(mul(d, L), on([0, 0, 0], b, hash(seed, i + 31) * TAU, L * 0.75)));
      if (e[1] < 0.03) e[1] = 0.03;
      const q = channel(p, e, seed * 3 + i, 0.3);
      if (!c.solid()) c.ribbonW(q, q.map((_, m) => w * 1.7 * (1 - 0.7 * m / q.length)), c.soft() ? INDIGO : mixc(BLUE, ION, heat), q.map((_, m) => a * (1 - m / q.length)));
    }
  }
  /** Rule 2: e ticks after it leaves a, over lead ticks to reach b; then the stroke, two re-strikes and the glow. */
  function bolt(c, a, b, e, o = {}) {
    const lead = o.lead == null ? 2.5 : o.lead, w = o.w || 0.045, seed = o.seed || 1, life = o.life || 10;
    if (c.solid() || e < 0 || e > lead + life) return;
    const pts = channel(a, b, seed, o.wander);
    if (e < lead) {
      const n = Math.max(2, Math.ceil(pts.length * e / lead)), p = pts.slice(0, n);
      stroke(c, p, w * 0.8, 0.8, 0.35);
      gleam(c, p[n - 1], 0.32, 0.9);
      return;
    }
    const s = e - lead, k = s < 1.6 ? 1 : 0, r1 = s >= 2.6 && s < 3.6 ? 0.75 : 0, r2 = s >= 4.6 && s < 5.4 ? 0.45 : 0;
    if (k) { stroke(c, pts, w * 1.5, 1, 1); twigs(c, pts, w, 0.9, seed, o.branches == null ? 4 : o.branches, 1); }
    if (r1 || r2) stroke(c, channel(a, b, seed + (r1 ? 7919 : 15838), (o.wander || 0.16) * 0.8), w * 1.1, r1 || r2, 0.8);
    stroke(c, pts, w * 0.8, 0.8 * (1 - s / life) ** 1.5, 0.1);
    if (k) { gleam(c, b, 1.0, 0.6); gleam(c, a, 0.5, 0.5); }
  }
  /** Rule 3: an open line from a to b, hanging. live 0 (waiting) to 1; its path changes now and then, as an arc does. */
  function wire(c, a, b, t, o = {}) {
    if (c.solid()) return;
    const L = dist(a, b), n = Math.max(8, Math.ceil(L * 3)), sag = (o.sag == null ? 0.05 * L : o.sag), al = o.a == null ? 1 : o.a, live = o.live || 0, seed = (o.seed || 1) * 31 + Math.floor(t / 3), pts = [];
    const [u, v] = basis(L < 1e-4 ? UP : sub(b, a));
    for (let i = 0; i <= n; i++) { const k = i / n, m = Math.sin(k * Math.PI), j = 0.1 + 0.09 * live; pts.push(add(add(lerp(a, b, k), [0, -sag * m, 0]), add(mul(u, (hash(seed, i) - 0.5) * j * Math.min(1, m * 3)), mul(v, (hash(seed, i + 99) - 0.5) * j * Math.min(1, m * 3))))); }
    stroke(c, pts, 0.034 + 0.02 * live, 0.95 * al, 0.16 + 0.5 * live);
    if (c.glow()) for (let j = 0; j < 2; j++) { const x = (t * 0.03 * (1 + 2 * live) + j * 0.5 + (o.seed || 0) * 0.17) % 1; c.glowAt(pts[Math.min(n, Math.round(x * n))], 0.15 + 0.1 * live, ION, 0.75 * al * Math.sin(x * Math.PI)); }
  }
  /** A broken, crackling band round an upright axis at p: never a clean ring. */
  function band(c, p, r, t, a, heat, seed, gap = 0.18) {
    if (c.solid() || a < 0.01) return;
    const n = 22, s = seed * 17 + Math.floor(t / 2), from = hash(seed, 3) * TAU + t * 0.12, pts = [];
    for (let i = 0; i <= n; i++) { const g = from + i / n * TAU * (1 - gap), q = r * (1 + (hash(s, i) - 0.5) * 0.24); pts.push([p[0] + Math.cos(g) * q, p[1] + (hash(s, i + 40) - 0.5) * 0.1, p[2] + Math.sin(g) * q]); }
    stroke(c, pts, 0.026, a, heat);
  }
  /** Turns of the line wound round a body. */
  const coil = (c, p, turns, t, a = 1, heat = 0.35, seed = 1) => { for (let i = 0; i < turns; i++) band(c, [p[0], p[1] + 0.62 + 0.24 * (i % 5), p[2]], 0.43 + 0.02 * i, t, a, heat, seed * 7 + i); };
  /** Rule 5, on a body's near side. toward: which way the current came from. */
  function contact(c, at, toward, e, size = 1, seed = 1) {
    if (e < 0 || e > 14) return;
    const n = norm(toward), p = add(at, mul(n, 0.28)), b = basis(n);
    K.chips(c, p, n, 0, e, mixc(BLUE, CORE, 0.6), 6, seed, 13, 0.16);
    if (c.solid()) return;
    const a = Math.max(0, 1 - e / 5);
    if (c.glow()) c.glowAt(p, 0.55 * size, CORE, 0.9 * Math.max(0, 1 - e / 3)); gleam(c, p, 1.15 * size, 0.5 * a);
    for (let i = 0; i < 9; i++) { const g = (i + hash(seed, i)) / 9 * TAU, L = (0.35 + 0.55 * hash(seed, i + 20)) * size * easeOut((e + 1) / 3); stroke(c, channel(on(p, b, g, 0.08), on(p, b, g, L), seed * 11 + i, 0.3), 0.022, a, 0.8); }
  }
  /** Rule 6: channels racing out over the floor from p to R, with the same paths burnt dark behind them. */
  function crawl(c, p, R, e, o = {}) {
    const run = o.run || 7, life = o.life || 26, n = o.n || Math.max(7, Math.round(R * 2.6)), seed = o.seed || 5;
    if (c.solid() || e < 0 || e > life) return;
    const k = easeOut(e / run), light = Math.max(0, 1 - e / (run * 1.6)), y = 0.04;
    for (let i = 0; i < n; i++) {
      const g = (i + 0.7 * hash(seed, i)) / n * TAU, L = R * (0.7 + 0.3 * hash(seed, i + 30)), pts = [], m = Math.max(6, Math.ceil(L * 3)), top = Math.max(2, Math.ceil(m * k));
      let h = g;
      let q = [p[0], y, p[2]];
      for (let j = 0; j <= top; j++) { pts.push(q); h = N(h, g, 0.35) + (hash(seed * 7 + i, j) - 0.5) * 1.1; q = [q[0] + Math.cos(h) * L / m, y, q[2] + Math.sin(h) * L / m]; }
      if (c.soft()) { c.ribbonW(pts, pts.map((_, j) => 0.09 * (1 - 0.6 * j / m)), SHADOW, pts.map((_, j) => 0.75 * (1 - 0.7 * j / m) * smooth(life, life * 0.5, e))); }
      if (light > 0) { stroke(c, pts, 0.032, light * (hash(seed + i, Math.floor(e)) > 0.25 ? 1 : 0.4), 0.75); gleam(c, add(pts[pts.length - 1], [0, 0.12, 0]), 0.22, 0.6 * light); }
    }
  }
  /** Ball lightning: short channels skinning a ball nobody can see, struck again every tick, round a white heart. */
  function knot(c, p, r, t, a = 1, seed = 1) {
    if (c.solid() || a < 0.01) return;
    const s = seed * 13 + Math.floor(t);
    if (c.soft()) c.glowAt(p, r * 1.4, INDIGO, 0.5 * a);
    if (c.glow()) { c.glowAt(p, r * 0.6, CORE, 0.8 * a); c.glowAt(p, r * 2.1, BLUE, 0.42 * a); }
    for (let i = 0; i < 9; i++) { const d = q => { const z = hash(s + i, q) * 2 - 1, g = hash(s + i, q + 9) * TAU, h = Math.sqrt(1 - z * z); return add(p, mul([h * Math.cos(g), z, h * Math.sin(g)], r)); }; const A = d(1), B = d(2), M = add(p, mul(norm(sub(lerp(A, B, 0.5), p)), r * 1.12)); stroke(c, channel(A, M, s + i, 0.35).concat(channel(M, B, s + i + 50, 0.35).slice(1)), 0.02 + 0.012 * r, a, 0.8); }
  }

  // ---------------------------------------------------------------- bodies
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble'];
  const mix = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = N(a[x] || 0, b[x] || 0, k); r.y = N(a.y || 0, b.y || 0, k); return r; };
  /** Poses in order: [[tick it is reached, pose], ...], each eased into over its own ticks (third value, 5). */
  const act = (t, keys) => { let p = keys[0][1]; for (let i = 1; i < keys.length; i++) { const [at, q, n = 5] = keys[i]; if (t > at - n) p = mix(p, q, smooth(at - n, at, t)); } return p; };
  const EASY = { raiseR: 0.1, raiseL: 0.18, spreadR: 0.16, spreadL: 0.12, lean: -0.05, legR: 0.1, legL: -0.12, roll: 0.03 };
  const LOAD = { raiseR: -0.95, raiseL: 0.75, spreadR: 0.35, spreadL: 0.2, lean: -0.24, legR: -0.3, legL: 0.35, headPitch: 0.12, y: -0.02 };
  const SNAP = { raiseR: 1.62, raiseL: -0.55, spreadR: -0.05, spreadL: 0.4, lean: 0.22, legR: -0.5, legL: 0.48, headPitch: -0.12, y: -0.06 };
  const FLOOR = { raiseR: 1.12, raiseL: -0.7, spreadR: 0.1, spreadL: 0.9, lean: 0.98, legR: -0.75, legL: 1.12, headPitch: -0.75, y: -0.36 };
  const WIDE = { raiseR: 1.35, raiseL: 1.35, spreadR: 0.75, spreadL: 0.75, lean: -0.28, legR: 0.5, legL: -0.42, headPitch: 0.1, y: -0.05 };
  const CALL = { raiseR: 2.95, raiseL: 0.15, spreadR: 0.1, spreadL: 0.45, lean: -0.1, legR: -0.15, legL: 0.2, headPitch: -0.35 };
  const WHIP = { raiseR: 0.95, raiseL: -0.4, spreadR: 0.05, spreadL: 0.5, lean: 0.42, legR: -0.5, legL: 0.55, headPitch: -0.2, y: -0.08 };
  const FLY = { raiseR: -0.7, raiseL: -0.7, spreadR: 0.25, spreadL: 0.25, lean: 0.35, tumble: 0.75, legR: -0.15, legL: -0.4, headPitch: -0.7 };
  const stride = (s, k = 1) => ({ raiseR: 0.9 * Math.sin(s) * k, raiseL: -0.9 * Math.sin(s) * k, spreadR: 0.1, spreadL: 0.1, lean: 0.24 * k, legR: -0.95 * Math.sin(s) * k, legL: 0.95 * Math.sin(s) * k, headPitch: -0.2 * k });
  const at = (p, pose) => [p[0], p[1] + (pose.y || 0), p[2]];
  const hero = (c, p, yaw, pose, kind = 'hero') => { K.figure(c, kind, at(p, pose), yaw, pose); return hand(at(p, pose), yaw, pose); };
  /**
   * A foe. o.on: the tick it joined the line (it prickles from then on); o.hits: ticks it is struck; o.down: the tick it is
   * knocked down, thrown along o.dir by o.push; o.lock: [from, to] held rigid; o.walk: [from, to, place] it walks. Returns its chest.
   */
  function foe(c, kind, p, yaw, t, o = {}) {
    const z = kind === 'zombie', s = hash(Math.round(p[0] * 9), Math.round(p[2] * 9)) * 9;
    let q = p, pose = z ? { raiseR: 1.35 + 0.05 * Math.sin(t * 0.13 + s), raiseL: 1.4 + 0.05 * Math.cos(t * 0.11 + s), lean: 0.05, legR: 0.08, legL: -0.08 } : { raiseR: 0.5, raiseL: 1.35, spreadL: 0.1, lean: 0.02, legR: -0.1, legL: 0.1 };
    if (o.walk && t > o.walk[0]) { const k = step(t, o.walk[0], o.walk[1] - o.walk[0]), g = k < 1 ? Math.sin(t * 0.5) * 0.45 : 0; q = lerp(p, o.walk[2], k); pose.legR = g; pose.legL = -g; }
    if (o.on != null && t > o.on) { const w = hash(Math.floor(t / 5) + s * 40, 7) > 0.62 ? (hash(Math.floor(t), 3 + s) - 0.5) : 0; pose.roll = 0.16 * w; pose.raiseR += 0.7 * w; pose.headPitch = 0.4 * w; }
    if (o.lock && t > o.lock[0] && t < o.lock[1]) { const j = i => (hash(Math.floor(t * 1.5), i + s) - 0.5); pose = { raiseR: 0.35 + 0.3 * j(1), raiseL: 0.35 + 0.3 * j(2), spreadR: 0.75, spreadL: 0.75, lean: -0.2 + 0.1 * j(3), roll: 0.12 * j(4), headPitch: -0.5, legR: 0.12, legL: -0.12 }; q = add(q, [0.05 * j(5), 0.04, 0.05 * j(6)]); pose.hurt = 0.35; }
    for (const h of o.hits || []) { const e = t - h; if (e >= 0 && e < 10) { const k = (1 - e / 10) ** 2; pose = mix(pose, { raiseR: 0.7, raiseL: 0.7, spreadR: 1.1, spreadL: 1.1, lean: -0.45, headPitch: -0.4, legR: 0.3, legL: -0.2 }, k); pose.hurt = Math.max(0, 1 - e / 6); } }
    if (o.down != null && t >= o.down) {
      const e = t - o.down, k = easeOut(e / 13), d = norm(o.dir || [1, 0, 0]), push = o.push == null ? 1.8 : o.push, back = [-Math.cos(yaw), 0, -Math.sin(yaw)], sg = dot(d, back) >= 0 ? -1 : 1;
      q = add(add(q, mul(d, push * k)), [0, 0.14 * k + 4 * 0.75 * (o.high || 0.5) * k * (1 - k), 0]);
      const fl = { raiseR: 1.1 + 1.2 * k, raiseL: 0.7 + 1.5 * k, spreadR: 0.8, spreadL: 0.6, lean: 0.12 * sg, tumble: 1.45 * k * sg, legR: 0.4 * (1 - k) + 0.12, legL: -0.15, headPitch: 0.2 };
      fl.hurt = Math.max(0, 1 - e / 9); pose = fl;
    }
    if (o.armour) pose.armour = o.armour;
    K.figure(c, kind, q, yaw, pose);
    const h = bodyPoint(q, yaw, [0, 1.08, 0], pose.lean || 0);
    return o.down != null && t >= o.down + 6 ? add(q, [0, 0.35, 0]) : h;
  }
  /** The rungs up a back: n in all, lit of them home. */
  function rungs(c, p, yaw, pose, n, lit, t, a = 1) {
    if (c.solid()) return;
    const q = at(p, pose), gap = Math.min(0.21, 0.7 / Math.max(1, n - 1)), lean = pose.lean || 0;
    for (let i = 0; i < Math.min(n, Math.ceil(lit)); i++) {
      const k = Math.min(1, lit - i), y = 0.76 + gap * i, w = 0.2 + 0.11 * i / Math.max(1, n - 1), l = bodyPoint(q, yaw, [-0.16, y, -w], lean), r = bodyPoint(q, yaw, [-0.16, y + 0.02, w], lean), m = bodyPoint(q, yaw, [-0.34, y + 0.09 + 0.03 * Math.sin(t * 0.4 + i), 0], lean), s = i * 9 + Math.floor(t / 2);
      stroke(c, channel(l, m, s, 0.35).concat(channel(m, r, s + 3, 0.35).slice(1)), n > 5 ? 0.017 : 0.025, a * k, 0.75);
      gleam(c, m, 0.34, 1.3 / Math.max(3, n) * a * k);
    }
  }
  /** Rungs flying home along the line: from each post in turn back to the shoulders, starting at t0. */
  function home(c, posts, back, t0, t) {
    if (c.solid()) return;
    posts.forEach((p, i) => { const e = t - t0 - i * 1.2, k = e / 9; if (k <= 0 || k >= 1) return; const m = add(lerp(p, back, 0.5), [0, 1.2, 0]), f = x => lerp(lerp(p, m, x), lerp(m, back, x), x), x = easeIn(k) * 0.4 + k * 0.6, a = f(x), b = f(Math.max(0, x - 0.13)); stroke(c, channel(b, a, i * 5 + Math.floor(t), 0.3), 0.034, 1, 0.8); gleam(c, a, 0.4, 0.9); });
  }
  /**
   * One circuit: H (the hand), posts (places, in order), laid (the tick each joined), close (the tick it closes, or null),
   * turns (how many are wound round each), hold (how long it is kept closed), back (where the rungs go home to).
   */
  function circuit(c, H, posts, t, o) {
    const laid = o.laid, close = o.close == null ? 1e9 : o.close, held = close + (o.hold || 0), w = o.w || 0.05;
    let last = -1;
    posts.forEach((p, i) => { if (t >= laid[i]) last = i; });
    for (let i = 0; i <= last; i++) {
      const a = i ? posts[i - 1] : H, b = posts[i], e = t - laid[i];
      if (t < close) {
        bolt(c, a, b, e, { seed: 11 + i * 7, w: w * 0.95 });
        // a new bolt runs down what is already laid, then leaps on
        for (let j = i + 1; j <= last; j++) { const g = t - laid[j]; if (g >= 0 && g < 2.5) stroke(c, channel(a, b, 40 + j * 9 + i, 0.1), w * 0.7, 0.8, 0.6); }
        if (e > 2.5) contact(c, b, sub(a, b), e - 2.5, 0.75, i + 3);
        if (e > 3) wire(c, a, b, t, { seed: i + 1, a: smooth(3, 8, e) * (o.a == null ? 1 : o.a), live: o.live || 0 });
        const n = o.turns ? o.turns(i, t) : 0; if (n) coil(c, [b[0], b[1] - 1.08, b[2]], n, t, 1, 0.4, i + 2);
      } else if (t < held + 9) {
        const f = t - close, on2 = f < 1.8 || t < held;
        if (on2) { stroke(c, channel(a, b, 70 + i * 3 + Math.floor(t) % 5 * 17, 0.13), w * 1.6, 1, 1); twigs(c, channel(a, b, 70 + i * 3, 0.13), w, 0.8, i + Math.floor(t), 3, 1); gleam(c, b, 1.1, 0.5); }
        else { const g = t - Math.max(held, close + 1.8); if (g >= 1.2 && g < 2.2) stroke(c, channel(a, b, 90 + i, 0.13), w * 1.1, 0.7, 0.8); stroke(c, channel(a, b, 70 + i * 3, 0.13), w * 0.8, 0.8 * Math.max(0, 1 - g / 8) ** 1.4, 0.1); }
        contact(c, b, sub(a, b), f, 1.25, i + 9);
      }
    }
    if (last >= 0 && t >= close && t < held + 3) {
      // the way back: off the last of them, down into the floor and home to the palm
      const L = posts[last], G = [L[0], 0.04, L[2]], P = [H[0], 0.05, H[2]], m = [(G[0] + P[0]) / 2, 0.05, (G[2] + P[2]) / 2 + 0.8], s = 200 + Math.floor(t);
      stroke(c, channel(L, G, s, 0.2), w, 0.9, 0.9);
      const q = channel(G, m, s + 1, 0.16).concat(channel(m, P, s + 2, 0.16).slice(1)).map(x => [x[0], 0.05, x[2]]);
      stroke(c, q, w, 0.9, 0.8);
    }
    if (o.back && t >= held) home(c, posts.slice(0, last + 1), o.back, held + 2, t);
  }
  const shut = (c, p, e, R = 2.2, seed = 3) => { crawl(c, p, R, e, { seed }); if (e >= 0 && e < 6) flash(c, p, R, 0.8 * (1 - e / 6)); };

  // ---------------------------------------------------------------- things
  function block(c, p, col, h = [0.5, 0.5, 0.5]) { if (c.solid()) c.box(p, h[0], h[1], h[2], 0, 0, 0, col, 1); }
  /** A battery: a steel cube with a gauge of five bars up its face, k full. */
  function battery(c, p, k, t, sz = 0.62) {
    if (c.solid()) { block(c, [p[0], p[1] + sz, p[2]], DARK, [sz, sz, sz]); for (const x of [-1, 1]) for (const z of [-1, 1]) block(c, [p[0] + x * sz * 0.94, p[1] + sz, p[2] + z * sz * 0.94], STEEL, [0.1, sz + 0.03, 0.1]); block(c, [p[0], p[1] + sz * 2 + 0.06, p[2]], COPPER, [0.16, 0.08, 0.16]); }
    for (const [nx, nz] of [[0, 1], [-1, 0], [0, -1], [1, 0]]) for (let i = 0; i < 5; i++) {
      const lit = k01(k * 5 - i), y = p[1] + sz * (0.38 + 0.31 * i), q = [p[0] + nx * (sz + 0.02), y, p[2] + nz * (sz + 0.02)], s = nx ? [0, 0, 1] : [1, 0, 0], a = add(q, mul(s, sz * 0.55)), b = add(q, mul(s, -sz * 0.55));
      if (c.solid()) block(c, q, mixc(SHADOW, ION, lit), nx ? [0.015, 0.07, sz * 0.55] : [sz * 0.55, 0.07, 0.015]); else if (c.glow() && lit > 0) c.line(a, b, 0.16, BLUE, 0.6 * lit, 0.6 * lit);
    }
    return [p[0], p[1] + sz * 2 + 0.16, p[2]];
  }
  function lamp(c, p, k, h = 2.4) {
    block(c, [p[0], h / 2, p[2]], DARK, [0.07, h / 2, 0.07]); block(c, [p[0], h + 0.2, p[2]], mixc(rgb(0x40372a), LAMP, k), [0.2, 0.22, 0.2]); block(c, [p[0], h + 0.46, p[2]], DARK, [0.26, 0.05, 0.26]);
    if (c.glow() && k > 0) { c.glowAt([p[0], h + 0.2, p[2]], 1.5, LAMP, 0.5 * k); }
    if (c.soft() && k > 0) c.disc([p[0], 0.03, p[2]], UP, 3, LAMP, 0.18 * k, 0);
  }
  const rod = (c, p, h) => { block(c, [p[0], p[1] + h / 2, p[2]], COPPER, [0.05, h / 2, 0.05]); block(c, [p[0], p[1] + h, p[2]], COPPER, [0.12, 0.1, 0.12]); };
  /** The lit lines on a powered suit, k charged. */
  function suit(c, p, yaw, k, t) {
    if (!c.glow() || k <= 0) return;
    for (const [y, w] of [[0.85, 0.24], [1.1, 0.27], [1.34, 0.27]]) for (const x of [0.17, -0.17]) c.line(bodyPoint(p, yaw, [x, y, -w]), bodyPoint(p, yaw, [x, y, w]), 0.05, ION, 0.8 * k, 0.8 * k);
    c.glowAt(chest(p, 1.15), 0.8, BLUE, 0.3 * k);
  }
  function cloud(c, p, R, a, t, lit = 0) {
    if (c.solid() || a <= 0) return;
    const day = c.daylight > 0.7;
    for (let i = 0; i < 90; i++) {
      const g = hash(5, i) * TAU + t * 0.002, r = R * Math.sqrt(hash(6, i)), q = [p[0] + Math.cos(g) * r, p[1] + (hash(7, i) - 0.25) * 2.2 * (1 - 0.6 * r / R), p[2] + Math.sin(g) * r], z = 1.7 + 1.5 * hash(8, i), f = lit * (hash(Math.floor(t / 2), Math.floor(g * 1.6)) < 0.35 ? 1 : 0.25);
      if (c.soft()) c.glowAt(q, z, mixc(day ? [0.3, 0.33, 0.4] : [0.13, 0.16, 0.25], BLUE, 0.35 * f), 0.6 * a);
      else c.glowAt(q, z * 1.1, INDIGO, (0.03 + 0.1 * f) * a);
    }
  }
  /** The figure's shadow thrown flat on the ground, along d (x and z for each block of height). */
  function shade(c, kind, p, yaw, pose, d, a) {
    if (!c.soft() || a <= 0) return;
    const F = [[0, 2, 3, 1], [4, 5, 7, 6], [0, 1, 5, 4], [2, 6, 7, 3], [0, 4, 6, 2], [1, 3, 7, 5]];
    K.figure({ solid: () => true, boxM: (o, h, M) => { const k = []; for (let i = 0; i < 8; i++) { const q = add(o, mv(M, [(i & 1 ? 1 : -1) * h[0], (i & 2 ? 1 : -1) * h[1], (i & 4 ? 1 : -1) * h[2]])); k.push([q[0] + d[0] * q[1], 0.03, q[2] + d[1] * q[1]]); } for (const f of F) c.quad(k[f[0]], k[f[1]], k[f[2]], k[f[3]], [0.005, 0.007, 0.015], a, a, a, a); } }, kind, p, yaw, pose);
  }
  const CAM = (x, y, dist, yaw = -1.32, pitch = 0.24, z = 0) => ({ target: [x, y, z], yaw, pitch, dist });
  const Z = 'zombie', S = 'skeleton';
  const scenes = [];
  const scene = s => scenes.push(s);

  // ================================================================ the scenes
  scene({
    id: 'circuit', name: 'One circuit', kind: 'The rule', length: 112, night: true, cam: CAM(0.5, 1.1, 9.4, -1.32, 0.2),
    about: 'The whole power in five seconds. Three bolts link three foes. Nothing much happens to them. Then a palm goes to the floor, the circuit closes, and all three are struck in the same instant.',
    beats: [[0, 'Three rungs of current climb your back'], [10, 'The first bolt leaves a line behind it'], [24, 'The next runs down that line and leaps on'], [38, 'Three on the line. It hangs there, humming, and hurts nobody'], [60, 'Down on one knee'], [66, 'Closed. Everything on it is struck at once'], [72, 'The rungs fly home along it']],
    build: ['One Circuit object on the server: an ordered list of posts, each with its turns', 'The white front takes 2 ticks from hand to last post, whatever its length; all the damage lands on the second', 'Posts are sent once and drawn where the bodies are now, so the line follows them'],
    draw(c, t) {
      const p = [-4.4, 0, 0.4], pose = act(t, [[0, EASY], [6, LOAD], [11, SNAP, 3], [19, LOAD], [25, SNAP, 3], [33, LOAD], [39, SNAP, 3], [50, EASY, 8], [65, FLOOR, 6], [84, FLOOR], [96, EASY, 10]]), H = hero(c, p, 0, pose);
      const o = (i, d) => ({ on: [12, 27, 41][i], hits: [[12.5], [26.5], [40.5]][i].concat(66), down: 67, dir: d, push: 1.5 });
      const A = foe(c, Z, [0, 0, -1.2], Math.PI, t, o(0, [1, 0, -0.6])), B = foe(c, S, [2.6, 0, 1.4], Math.PI, t, o(1, [1, 0, 0.7])), D = foe(c, Z, [4.9, 0, -0.9], Math.PI, t, o(2, [1, 0, -0.3]));
      circuit(c, H, [A, B, D], t, { laid: [10, 24, 38], close: 66, back: bodyPoint(at(p, pose), 0, [-0.2, 1.2, 0], pose.lean) });
      rungs(c, p, 0, pose, 3, t < 10 ? 3 : t < 24 ? 2 : t < 38 ? 1 : t < 76 ? 0 : Math.min(3, (t - 76) / 2.4), t);
      shut(c, H, t - 66, 2.4);
    },
  });

  scene({
    id: 'chain', name: 'Chain Lightning', kind: 'Core move, Level 1', length: 84, night: true, cam: CAM(-0.1, 1.2, 8.4, -1.32, 0.18),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap'], ['hold', 'Hold'], ['air', 'In the air'], ['thing', 'Sneak, at a thing']] }],
    about: 'The one that lays the line. Tapped, the line runs on from the last foe to this one. Held, the stream stays and winds another turn round it. In the air it forks. Aimed at a thing while you sneak, that thing joins the circuit.',
    beatsFor: o => ({ tap: [[0, 'Lean back, hand behind the hip'], [9, 'The leader feels its way'], [12, 'The stroke, as the arm arrives'], [30, 'The next bolt runs on from the first foe']], hold: [[8, 'Live Current'], [18, 'One turn round it'], [28, 'Two'], [38, 'Three, four: all the weight of the line goes to this one'], [62, 'Closed']], air: [[8, 'Up'], [18, 'It forks on the way down: two foes, two lines']], thing: [[8, 'Aimed at the lamp and the iron door'], [30, 'Both are on the circuit'], [54, 'Closed: the lamp lights, and the door opens']] })[o.v],
    build: ['The drawing is today\'s ELECTRO_BOLT and ELECTRO_CURRENT; only what is left behind is new', 'A turn is a broken band re-struck every two ticks, never a ring'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const p = [-4, 0, 0], pose = act(t, [[0, EASY], [6, LOAD], [11, SNAP, 3], [26, LOAD], [31, SNAP, 3], [50, EASY, 10]]), H = hero(c, p, 0, pose);
        const A = foe(c, Z, [0.6, 0, -0.9], Math.PI, t, { on: 12, hits: [12.5] }), B = foe(c, S, [3.6, 0, 1.1], Math.PI, t, { on: 33, hits: [32.5] });
        circuit(c, H, [A, B], t, { laid: [10, 30] }); rungs(c, p, 0, pose, 3, t < 10 ? 3 : t < 30 ? 2 : 1, t);
      } else if (v === 'hold') {
        const p = [-3.4, 0, 0], pose = act(t, [[0, EASY], [5, LOAD], [9, { ...WIDE, raiseL: -0.3, spreadR: 0, lean: -0.3 }, 3], [50, { ...WIDE, raiseL: -0.3, spreadR: 0, lean: -0.34 }], [61, FLOOR, 6], [84, FLOOR]]), H = hero(c, p, 0, pose), n = t < 9 ? 0 : Math.min(5, Math.floor((t - 9) / 9));
        const A = foe(c, Z, [1.6, 0, 0], Math.PI, t, { on: 9, hits: [9, 18, 27, 36, 45], down: 63, dir: [1, 0, 0], push: 3.4, high: 1.2, armour: { helmet: 1, chest: 1 } });
        if (t > 9 && t < 52) { const s = Math.floor(t / 2); stroke(c, channel(H, A, s, 0.13), 0.055, 0.95, 0.85); twigs(c, channel(H, A, s, 0.13), 0.04, 0.6, s, 3); gleam(c, A, 0.7, 0.4); }
        if (t >= 52 && t < 62) wire(c, H, A, t, { live: 0.3 });
        if (t < 62) coil(c, [A[0], A[1] - 1.08, A[2]], n, t, 1, 0.5); else { bolt(c, H, A, t - 62, { lead: 0, w: 0.1, seed: 5 }); contact(c, A, [-1, 0, 0], t - 62, 2, 4); for (let i = 0; i < 5; i++) band(c, [A[0], A[1] - 0.5 + 0.24 * i, A[2]], 0.45 + 0.16 * (t - 62), t, Math.max(0, 1 - (t - 62) / 7), 1, i); }
        shut(c, H, t - 62, 2);
      } else if (v === 'air') {
        const h = 2.6 * Math.sin(Math.PI * step(t, 6, 34)), p = [-3 + 1.6 * step(t, 6, 34), Math.max(0, h), 0], pose = act(t, [[0, EASY], [5, { ...EASY, legR: 0.5, legL: 0.5, y: -0.1 }], [14, { ...LOAD, legR: 0.9, legL: 0.3 }], [19, { ...SNAP, raiseR: 1.0, raiseL: 1.0, spreadL: 0.5, spreadR: 0.5, legR: 0.7 }, 3], [40, EASY, 8]]), H = hero(c, p, 0, pose), H2 = hand(at(p, pose), 0, pose, -1);
        const A = foe(c, Z, [2, 0, -1.8], Math.PI, t, { on: 20, hits: [20.5] }), B = foe(c, Z, [2.4, 0, 1.8], Math.PI, t, { on: 20, hits: [20.5] });
        for (const [a, b, s] of [[H, B, 5], [H2, A, 9]]) { bolt(c, a, b, t - 18, { seed: s }); contact(c, b, sub(a, b), t - 20.5, 0.9, s); if (t > 22) wire(c, a, b, t, { seed: s, a: smooth(22, 27, t) }); }
        rungs(c, p, 0, pose, 3, t < 18 ? 3 : 1, t);
      } else {
        const p = [-3.4, 0, 0.6], pose = act(t, [[0, EASY], [7, { ...SNAP, lean: 0.35, y: -0.12 }], [24, EASY], [29, { ...SNAP, lean: 0.35, y: -0.12 }], [53, FLOOR, 6], [84, FLOOR]]), H = hero(c, p, 0, pose), k = smooth(54, 57, t), L = [1, 2.6, -1.6], D = [3.6, 1, 0.9];
        lamp(c, [1, 0, -1.6], k); for (const [x, y] of [[3.6, 0], [3.6, 1]]) c.solid() && c.box([x, y + 0.5, 0.9 + 0.44 * k], N(0.44, 0.06, k), 0.5, N(0.06, 0.44, k), 0, 0, 0, STEEL, 1);
        for (const x of [2.6, 4.6]) for (let y = 0; y < 3; y++) block(c, [x, y + 0.5, 0.9], STONE); for (const x of [3.6]) block(c, [x, 2.5, 0.9], STONE);
        circuit(c, H, [L, D], t, { laid: [8, 30], close: 54 }); shut(c, H, t - 54, 2);
      }
    },
  });

  scene({
    id: 'ball', name: 'Ball Lightning', kind: 'Core move, Level 1', length: 96, night: true, cam: CAM(0.4, 1.1, 9.4, -1.32, 0.2), camFor(o) { return o.v === 'post' ? CAM(0.6, 0.9, 10, -0.86, 0.62) : CAM(0.4, 1.1, 9.4, -1.32, 0.2); },
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap'], ['hold', 'Hold: feed it'], ['post', 'Sneak: a post']] }],
    about: 'Slung sidearm, it drifts through a crowd and links each foe it passes. Fed in the palm it bursts into several lines at once. Left hanging, it is a post the line can bend round.',
    beatsFor: o => ({ tap: [[0, 'Cocked low behind the hip'], [8, 'Slung sidearm'], [18, 'Everyone it passes joins on in turn'], [70, 'Closed']], hold: [[6, 'A rung goes in. Then another. Then another'], [40, 'Let go'], [46, 'It bursts into three lines at once'], [72, 'Closed']], post: [[8, 'Left hanging at the corner'], [26, 'The line goes in...'], [30, '...and round the wall to whoever is hiding there'], [66, 'Closed']] })[o.v],
    build: ['The knot is today\'s ELECTRO_ORB', 'A post is a body with no health: Circuit treats it like any other'],
    stage(c, o) { if (o.v === 'post' && c.solid()) for (let x = 0; x < 5; x++) for (let y = 0; y < 3; y++) c.box([1.6 + x, y + 0.5, 0.2], 0.5, 0.5, 0.5, 0, 0, 0, mul(STONE, 0.9 + 0.2 * hash(x, y)), 1); },
    draw(c, t) {
      const v = this.opt.v, p = v === 'post' ? [-3.2, 0, 2.4] : [-4.4, 0, 0];
      if (v === 'tap') {
        const pose = act(t, [[0, EASY], [5, { ...LOAD, raiseR: -0.8, spreadR: 0.8, lean: -0.1, roll: 0.12 }], [10, { ...SNAP, raiseR: 1.3, spreadR: 0.35 }, 4], [24, EASY, 8], [69, FLOOR, 6], [96, FLOOR]]), H = hero(c, p, 0, pose), x = t < 8 ? 0 : (t - 8) * 0.19, orb = t < 8 ? H : [H[0] + x, 1.2 + 0.12 * Math.sin(t * 0.3), 0.5 * Math.sin(x * 0.7)];
        const P = [[-1.2, 0, -1.6], [1.2, 0, 1.7], [3.4, 0, -1.4], [5, 0, 1.1]], J = [24, 36, 48, 57], hit = P.map((q, i) => foe(c, i === 1 ? S : Z, q, Math.PI, t, { on: J[i], hits: [J[i] + 1, 70], down: 71, dir: [1, 0, q[2]], push: 1.3 }));
        circuit(c, H, hit, t, { laid: J, close: 70 });
        J.forEach((j, i) => { const e = t - j; if (e >= -1 && e < 5) bolt(c, orb, hit[i], e + 1, { seed: i + 60, lead: 1.5 }); });
        if (t < 66) knot(c, orb, 0.33 * smooth(0, 8, t) + 0.02, t, 1 - smooth(60, 66, t)); shut(c, H, t - 70, 2.2);
      } else if (v === 'hold') {
        const pose = act(t, [[0, EASY], [6, { raiseR: 1.2, raiseL: 1.2, spreadR: -0.25, spreadL: -0.25, lean: 0.1, legR: -0.2, legL: 0.25, headPitch: 0.25 }], [36, { raiseR: 1.1, raiseL: 1.1, spreadR: -0.25, spreadL: -0.25, lean: 0.2, headPitch: 0.3, legR: -0.2, legL: 0.25 }], [41, SNAP, 4], [54, EASY, 8], [71, FLOOR, 6], [96, FLOOR]]), H = hero(c, p, 0, pose), g = 0.14 + 0.13 * Math.min(3, Math.floor(Math.max(0, t - 6) / 10)), orb = t < 40 ? add(lerp(H, hand(at(p, pose), 0, pose, -1), 0.5), [0.2, 0.1, 0]) : [H[0] + (t - 40) * 0.6, 1.3, 0];
        const P = [[1.4, 0, -2], [2.6, 0, 0], [1.4, 0, 2]], hit = P.map((q, i) => foe(c, Z, q, Math.PI, t, { on: 47, hits: [47, 72], down: 73, dir: [1, 0, q[2] * 0.4], push: 1.7 }));
        if (t < 46.5) knot(c, orb, g, t); else { const O = [-0.6, 1.3, 0]; hit.forEach((b, i) => { bolt(c, O, b, t - 46, { seed: i + 20, lead: 0.5, w: 0.055 }); }); if (t < 52) gleam(c, O, 1.8, 0.8 * (1 - (t - 46.5) / 6)); }
        if (t > 47) circuit(c, H, hit, t, { laid: [44, 44, 44], close: 72 });
        rungs(c, p, 0, pose, 3, t < 40 ? 3 - Math.min(3, Math.floor(Math.max(0, t - 6) / 10)) : 0, t); shut(c, H, t - 72, 2.2);
      } else {
        const pose = act(t, [[0, EASY], [8, { ...SNAP, raiseR: 1.4 }], [18, LOAD, 6], [25, SNAP, 3], [40, EASY, 8], [65, FLOOR, 6], [96, FLOOR]]), yaw = 0.05, H = hero(c, p, yaw, pose), O = t < 8 ? H : lerp(H, [0.4, 1.4, 1.5], easeOut((t - 8) / 12));
        const A = foe(c, S, [3.4, 0, -1.6], Math.PI, t, { on: 32, hits: [32, 66], down: 67, dir: [1, 0, -0.5], push: 1.6 }), B = foe(c, Z, [1.4, 0, -2.4], Math.PI, t, { on: 46, hits: [46, 66], down: 67, dir: [0.4, 0, -1], push: 1.6 });
        const K1 = [0.4, 1.4, -0.9 + 0.5], posts = [t < 20 ? O : [0.4, 1.4, 1.5], [0.2, 1.4, -0.7], A, B];
        knot(c, posts[0], 0.36, t, 1 - smooth(68, 74, t)); if (t > 24) circuit(c, H, posts, t, { laid: [25, 27, 29, 43], close: 66 }); shut(c, H, t - 66, 2);
      }
    },
  });

  scene({
    id: 'short', name: 'Dead Short', kind: 'Core move, Level 3', length: 100, night: true, cam: CAM(0.3, 1.1, 9, -1.32, 0.2), camFor(o) { return o.v === 'air' ? CAM(0.3, 1.9, 10.5, -1.32, 0.16) : CAM(o.v === 'drink' ? -0.3 : 0.3, 1.1, o.v === 'drink' ? 7.6 : 9, -1.32, 0.18); },
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap'], ['hold', 'Hold'], ['drink', 'Sneak: drink it'], ['air', 'In the air']] }],
    about: 'The move that closes the circuit. Held, everyone on it is locked where they stand. While you sneak, it runs into you instead: that is what Sylar does to powered suits in the End, and it is drawn the same way.',
    beatsFor: o => ({ tap: [[0, 'Three on the line'], [22, 'Palm to the floor'], [28, 'Closed']], hold: [[28, 'Closed, and kept closed'], [30, 'Nobody on it can move'], [74, 'Let go']], drink: [[0, 'Two powered suits, fully charged'], [24, 'A hand out'], [30, 'The current runs the other way: out of them and into you'], [70, 'The suits are flat, and every rung is home'], [78, 'You stand up lit']], air: [[8, 'Up'], [22, 'You come down as the stroke yourself']] })[o.v],
    build: ['Drink it calls the same Burning.discharge that Sylar\'s drain uses, so there is one answer to what a powered suit is', 'Held: a drain, 8 stamina a second. Bosses are never locked'],
    draw(c, t) {
      const v = this.opt.v, p = [-3.8, 0, 0], drink = v === 'drink', end = v === 'hold' ? 74 : 28;
      const P = drink ? [[1.2, 0, -1.3], [3, 0, 1.4]] : [[0.4, 0, -1.4], [2.2, 0, 1.4], [4.2, 0, -0.8]];
      let q = p, pose;
      if (drink) pose = act(t, [[0, EASY], [26, { ...WIDE, raiseL: 0.2, spreadL: 0.6, spreadR: 0, lean: 0.1 }], [60, { ...WIDE, raiseR: 1.5, raiseL: 0.3, spreadL: 0.8, spreadR: 0, lean: -0.2 }], [72, { raiseR: 0.7, raiseL: 0.7, spreadR: -0.2, spreadL: -0.2, lean: 0.5, headPitch: 0.3 }, 6], [80, { raiseR: 0.35, raiseL: 0.35, spreadR: 0.8, spreadL: 0.8, lean: -0.22, headPitch: -0.35 }, 4], [100, EASY, 10]]);
      else if (v === 'air') { const h = t < 8 ? 0 : t < 22 ? 3.2 * easeOut((t - 8) / 12) : Math.max(0, 3.2 * (1 - easeIn((t - 22) / 5.5))); q = [-3.8 + 1.4 * step(t, 8, 18), h, 0]; pose = act(t, [[0, EASY], [7, { ...EASY, legR: 0.6, legL: 0.6, y: -0.15 }], [16, { ...CALL, legR: 0.8, legL: 0.3, lean: -0.2 }], [27, FLOOR, 5], [62, FLOOR], [76, EASY, 10]]); }
      else pose = act(t, [[0, EASY], [27, FLOOR, 6], [end + 14, FLOOR], [end + 24, EASY, 8]]);
      const H = hero(c, q, 0, pose), hits = P.map((x, i) => foe(c, i === 1 && !drink ? S : Z, x, Math.PI, t, drink ? { on: 0, armour: { helmet: 1, chest: 1 }, lock: [30, 68] } : { on: 0, hits: v === 'hold' ? [] : [28], lock: v === 'hold' ? [28, 74] : null, down: end + 1, dir: [1, 0, x[2] * 0.4], push: v === 'hold' ? 0.6 : 1.8 }));
      if (!drink) { circuit(c, H, hits, t, { laid: [-20, -20, -20], close: 28, hold: v === 'hold' ? 46 : 0, back: bodyPoint(at(q, pose), 0, [-0.2, 1.2, 0], pose.lean) }); shut(c, H, t - 28, v === 'air' ? 4 : 2.4); if (v === 'hold' && t > 28 && t < 74) crawl(c, H, 1.6, (t - 28) % 7, { seed: Math.floor((t - 28) / 7) + 2, life: 12 }); rungs(c, q, 0, pose, 3, t < end + 10 ? 0 : Math.min(3, (t - end - 10) / 2.4), t); if (v === 'air' && t > 20 && t < 32) bolt(c, [q[0] - 0.3, 9, 0], [q[0], 0.1, 0], t - 25, { lead: 2.5, w: 0.09, seed: 8 }); return; }
      const k = 1 - smooth(34, 68, t);
      P.forEach((x, i) => suit(c, x, Math.PI, k, t));
      if (t < 30) circuit(c, H, hits, t, { laid: [-20, -20] });
      else if (t < 70) hits.forEach((b, i) => { const s = Math.floor(t * 0.8) + i * 31; for (let j = 0; j < 2; j++) stroke(c, channel(b, H, s + j * 5, 0.12), 0.05 - 0.02 * j, 0.95, 0.9 - 0.3 * j); twigs(c, channel(b, H, s, 0.12), 0.04, 0.6, s, 3); if (c.glow()) for (let j = 0; j < 3; j++) c.glowAt(lerp(b, H, ((t * 0.09 + j / 3 + i * 0.2) % 1)), 0.3, CORE, 0.8); });
      if (c.glow() && t > 30) { c.glowAt(H, 0.7, ION, 0.6 * fade(t - 30, 40, 4, 4)); c.glowAt(chest(p), 1.6, BLUE, 0.5 * smooth(34, 70, t) * (1 - smooth(84, 100, t))); }
      if (t > 70) { crawl(c, p, 2.8, t - 77, { seed: 12 }); for (let i = 0; i < 4; i++) band(c, [p[0], 0.5 + i * 0.35, 0], 0.5 + 0.02 * i, t, 0.7 * smooth(70, 76, t) * (1 - smooth(88, 100, t)), 0.8, i); }
      rungs(c, p, 0, pose, 3, 1 + 2 * smooth(36, 66, t), t);
    },
  });

  scene({
    id: 'ride', name: 'Ride the Lightning', kind: 'Core move, Level 6', length: 88, night: true, cam: CAM(0.3, 1.2, 10), camFor(o) { return o.v === 'up' ? CAM(0, 3, 12, -1.32, 0.12) : o.v === 'metal' ? CAM(1.1, 1.1, 10.5) : CAM(0.3, 1.2, 10); },
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap: your own line'], ['up', 'In the air: straight up'], ['metal', 'Sneak: into metal']] }],
    about: 'You become the bolt and run the line you laid, foe to foe, and step out behind the last of them. Straight up, you are a jet of blue. Into a rail, you come out of its other end.',
    beatsFor: o => ({ tap: [[0, 'Three on the line'], [18, 'Into it'], [21, 'Foe to foe'], [32, 'Out behind the last, still sliding'], [54, 'And close it from there']], up: [[14, 'Up as the return stroke does, out of the ground'], [22, 'Hang there, with the whole fight underneath']], metal: [[14, 'A hand on the rail'], [18, 'In'], [34, 'Out of its far end']] })[o.v],
    build: ['The body is carried along the posts as today\'s ride is, swept, 2 ticks a post', 'First person: the view flies the line and lands facing back along it'],
    stage(c, o) { if (o.v === 'metal' && c.solid()) for (let i = 0; i < 26; i++) { const x = -4 + i * 0.42; for (const z of [-0.35, 0.35]) c.box([x, 0.12, z], 0.215, 0.05, 0.05, 0, 0, 0, STEEL, 1); if (i % 2) c.box([x, 0.04, 0], 0.09, 0.04, 0.5, 0, 0, 0, WOOD, 1); } },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const P = [[-1.6, 0, -1.5], [1, 0, 1.5], [3.4, 0, -1.1]], a = [-4.6, 0, 0.4], end = [5.2, 0, -0.4], way = [chest(a), ...P.map(x => chest(x)), chest(end)], k = step(t, 18, 13), g = k * 4, i = Math.min(3, Math.floor(g)), q = lerp(way[i], way[i + 1], g - i), riding = t >= 18 && t < 31;
        const back = t >= 31, p = back ? [end[0] + 0.7 * easeOut((t - 31) / 8), 0, end[2]] : a, yaw = back ? Math.PI + 0.1 : 0, pose = back ? act(t, [[31, { ...FLY, tumble: 0, lean: -0.3, legR: 0.8, legL: 0.3 }], [40, EASY, 8], [53, FLOOR, 6], [88, FLOOR]]) : act(t, [[0, EASY], [17, { ...FLOOR, lean: 0.6, raiseR: -0.8, headPitch: -0.5 }, 6]]);
        const H = riding ? q : hero(c, p, yaw, pose), hit = P.map((x, j) => foe(c, j === 1 ? S : Z, x, back ? yawTo(x, p) : Math.PI, t, { on: 0, hits: [21 + j * 3.2, 54], down: 55, dir: [-1, 0, x[2] * 0.5], push: 1.6 }));
        if (t < 54) { wire(c, t < 18 ? H : chest(a), hit[0], t, { seed: 1, a: 1 - smooth(18, 24, t) }); wire(c, hit[0], hit[1], t, { seed: 2 }); wire(c, hit[1], hit[2], t, { seed: 3 }); if (back) wire(c, hit[2], H, t, { seed: 4 }); }
        else circuit(c, H, [hit[2], hit[1], hit[0]], t, { laid: [0, 0, 0], close: 54 });
        if (t >= 17.5 && t < 36) { const s = Math.floor(t), pts = []; for (let j = 0; j <= i; j++) pts.push(...channel(way[j], j === i ? q : way[j + 1], 80 + j, 0.12)); stroke(c, pts, 0.1, 1 - smooth(30, 36, t), riding ? 1 : 0.3); if (riding) { knot(c, q, 0.42, t); gleam(c, q, 1.6, 0.7); twigs(c, pts, 0.05, 0.8, s, 5, 1); } }
        if (back && t < 40) gleam(c, chest(p), 1.5, 0.7 * (1 - (t - 31) / 9)); shut(c, H, t - 54, 2.2);
      } else if (v === 'up') {
        const h = t < 14 ? 0 : 4.6 * easeOut((t - 14) / 7) - 0.5 * smooth(40, 88, t), p = [0, h, 0], pose = act(t, [[0, EASY], [13, { ...FLOOR, raiseR: -0.9, raiseL: -0.9, lean: 0.5, spreadL: 0.3 }], [17, { raiseR: -0.3, raiseL: -0.3, spreadR: 0.3, spreadL: 0.3, lean: -0.05, headPitch: -0.5, legR: -0.1, legL: 0.05 }, 3], [30, { raiseR: 0.5, raiseL: 0.4, spreadR: 0.95, spreadL: 0.95, lean: 0.15, legR: 0.5, legL: -0.15, headPitch: 0.45 }, 9]]);
        hero(c, p, 0, pose); [[-2.6, 0, -1.6], [2.8, 0, -0.6], [1, 0, 2.2]].forEach((x, i) => foe(c, i === 1 ? S : Z, x, yawTo(x, p), t, {}));
        const e = t - 14; if (e >= 0 && e < 16) { for (let i = 0; i < 3; i++) stroke(c, channel([(i - 1) * 0.35, 0.05, 0.1 * i], [0, h + 0.1, 0], 30 + i + (e < 5 ? Math.floor(e) * 7 : 35), 0.09), 0.09 - 0.02 * i, Math.max(0, 1 - e / 12), Math.max(0.1, 1 - e / 6)); if (e < 8) gleam(c, [0, h * 0.6, 0], 2.2, 0.5 * (1 - e / 8)); }
        if (e > 3 && e < 20) for (let i = 0; i < 9; i++) { const g = i / 9 * TAU, r = 1.5 * easeOut((e - 3) / 9); stroke(c, channel([0, h + 1.6, 0], [Math.cos(g) * r, h + 1.9 + r * 1.4, Math.sin(g) * r], 60 + i, 0.2), 0.026, 1 - (e - 3) / 17, 0.5); }
        crawl(c, [0, 0, 0], 3, e, { seed: 4 }); if (t > 30) for (const s of [0, 1]) twigs(c, channel([0, h + 0.1, 0], [0, h - 0.7, 0], Math.floor(t) + s, 0.3), 0.03, 0.7, Math.floor(t) + s * 5, 2, 0.6, 0.7);
      } else {
        const a = [-4.6, 0, 0], b = [6.6, 0, 0], back = t >= 34, p = back ? [b[0] + 0.8 * easeOut((t - 34) / 8), 0, 0] : a, pose = back ? act(t, [[34, { ...FLY, tumble: 0, lean: -0.35, legR: 0.8, legL: 0.3 }], [46, EASY, 10]]) : act(t, [[0, EASY], [14, FLOOR, 7]]);
        const inn = t >= 18 && !back, H = inn ? null : hero(c, p, 0, pose), x = N(-4.3, 6.4, step(t, 18, 16));
        if (t > 12 && t < 44) for (const z of [-0.35, 0.35]) { const w = x - 3.2; stroke(c, channel([Math.max(-4.2, w), 0.2, z], [Math.max(-4.1, x), 0.2, z], Math.floor(t) + z * 10, 0.05), 0.05, inn ? 1 : 0.4, inn ? 0.9 : 0.2); }
        if (inn) { knot(c, [x, 0.35, 0], 0.34, t); gleam(c, [x, 0.5, 0], 1.5, 0.6); crawl(c, [x, 0, 0], 0.9, 2, { seed: Math.floor(t), life: 8 }); }
        if (!c.solid() && t > 14 && t < 24) bolt(c, chest(a, 0.6), [-4, 0.2, 0], t - 16, { lead: 1 }); if (back && t < 44) gleam(c, chest(p), 1.5, 0.8 * (1 - (t - 34) / 10)); crawl(c, [6.6, 0, 0], 2.2, t - 34, { seed: 9 });
      }
    },
  });

  scene({
    id: 'strike', name: 'Thunderstrike', kind: 'Core move, Level 10', length: 108, night: true, cam: CAM(0.4, 3.3, 13.5, -1.3, 0.1),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap'], ['hold', 'Hold: Storm Surge'], ['walk', 'Sprinting']] }],
    about: 'The sky closes your circuit for you, harder than you could. The leader comes down first and the ground reaches up to meet it: that is the warning. Held, it strikes once for every second you drew it in. Sprinting, the strikes walk along behind you.',
    beatsFor: o => ({ tap: [[0, 'Three on the line'], [14, 'Two fingers to the sky'], [20, 'The leader steps down: time to move'], [36, 'It meets the ground, and the whole line goes']], hold: [[10, 'Draw it in'], [50, 'One'], [62, 'Two'], [74, 'Three']], walk: [[10, 'Run'], [24, 'They land where you were, one every four blocks']] })[o.v],
    build: ['STRIKE_DELAY (16 ticks) fills the warning as it does today', 'The spot is fixed when the windup starts'],
    draw(c, t) {
      const v = this.opt.v, strike = (g, t0, seed, w = 0.13) => { const e = t - t0; if (e < -16 || e > 26) return; const top = [g[0] + 1.5 * (hash(seed, 1) - 0.5), v === 'walk' ? 15 : 8.8, g[2] + 1.5 * (hash(seed, 2) - 0.5)], pts = channel(top, g, seed, 0.13); if (e < 0) { const n = Math.max(2, Math.ceil(pts.length * (e + 16) / 16)); stroke(c, pts.slice(0, n), 0.06, 0.85, 0.3); twigs(c, pts.slice(0, n), 0.04, 0.6, seed, 5, 0.3, 1.6); gleam(c, pts[n - 1], 0.6, 0.8); for (let i = 0; i < 5; i++) { const a = i / 5 * TAU, r = 0.5 + 0.4 * hash(seed, i); stroke(c, channel([g[0] + Math.cos(a) * r, 0.05, g[2] + Math.sin(a) * r], [g[0] + Math.cos(a) * r * 0.7, 0.3 + 1.7 * (e + 16) / 16, g[2] + Math.sin(a) * r * 0.7], seed + i + Math.floor(t / 2), 0.25), 0.03, 0.8, 0.35); } if (c.soft()) c.disc([g[0], 0.03, g[2]], UP, 1.7, SHADOW, 0.7 * (e + 16) / 16, 0); return; } bolt(c, g, top, e, { lead: 0, seed, w, wander: 0.13, branches: 9, life: 14 }); crawl(c, g, 3.4, e, { seed }); flash(c, g, 4.2, Math.max(0, 1 - e / 6)); K.chips(c, [g[0], 0.1, g[2]], UP, 0, e, DIRT, 16, seed, 20, 0.26); };
      if (v === 'walk') {
        const x = t < 10 ? -6 : Math.min(7, -6 + (t - 10) * 0.21), run = t > 10 && x < 7, pose = run ? stride(x * 2.6, 1) : EASY; hero(c, [x, 0, 0], 0, pose); rungs(c, [x, 0, 0], 0, pose, 5, 5, t);
        const P = [[-4.6, 0, 0.4], [-1.2, 0, -0.5], [2.4, 0, 0.5]], T = [34, 50, 66]; P.forEach((q, i) => { foe(c, i === 1 ? S : Z, add(q, [-0.6, 0, i % 2 ? -0.7 : 0.7]), 0, t, { hits: [T[i]], down: T[i] + 0.5, dir: [0.2, 0, i % 2 ? -1 : 1], push: 1.7 }); strike(q, T[i], 5 + i * 3); }); return;
      }
      const p = [-4.8, 0, 0.5], hold = v === 'hold', T = hold ? [50, 62, 74] : [36], pose = hold ? act(t, [[0, EASY], [14, { ...WIDE, raiseR: 2.2, raiseL: 2.2, spreadR: 0.6, spreadL: 0.6, headPitch: -0.4 }, 8], [46, { ...WIDE, raiseR: 2.6, raiseL: 2.6, spreadR: 0.3, spreadL: 0.3, headPitch: -0.5 }], [50, WHIP, 3], [58, CALL, 5], [62, WHIP, 3], [70, CALL, 5], [74, WHIP, 3], [96, EASY, 10]]) : act(t, [[0, EASY], [15, CALL, 7], [32, CALL], [36, WHIP, 3], [60, EASY, 12]]), H = hero(c, p, 0, pose);
      const P = [[0, 0, -1.5], [2.4, 0, 1.3], [4.8, 0, -0.9]], hit = P.map((q, i) => foe(c, i === 1 ? S : Z, q, Math.PI, t, { on: 0, hits: T, down: (hold ? T[i] : 36) + 0.6, dir: [1, 0, q[2]], push: 2 }));
      cloud(c, [1.5, 8.6, 0], 9, smooth(8, 26, t) * (1 - smooth(90, 108, t)), t, smooth(18, 34, t) * (1 - smooth(80, 96, t)));
      circuit(c, H, hit, t, { laid: [-20, -20, -20], close: T[0], w: 0.06, hold: hold ? 24 : 0 });
      if (hold) { T.forEach((x, i) => strike([P[i][0], 0.05, P[i][2]], x, 21 + i * 5)); if (t > 12 && t < 48) for (let i = 0; i < 3; i++) stroke(c, channel([p[0] + 2 * Math.cos(i * 2 + 1), 0.05, p[2] + 2 * Math.sin(i * 2 + 1)], H, i * 9 + Math.floor(t / 2), 0.16), 0.03, 0.8, 0.5); } else strike([P[1][0], 0.05, P[1][2]], 36, 9, 0.17);
    },
  });

  scene({
    id: 'mains', name: 'Off the mains', kind: 'RF (Forge Energy)', length: 92, night: true, cam: CAM(-0.2, 1.1, 9.4, -1.32, 0.2), camFor(o) { return o.v === 'give' ? CAM(-0.4, 1.1, 5.4, -1.25, 0.14) : CAM(-0.2, 1.1, 9.4, -1.32, 0.2); },
    options: [{ key: 'v', label: 'What', values: [['hit', 'A battery on the line'], ['give', 'Charge a friend\'s suit']] }],
    about: 'Anything that stores RF can go on the circuit. A battery empties itself into the stroke: every 10,000 RF hits like one more foe on the line. The other way round, you fill a friend\'s suit by hand.',
    beatsFor: o => (o.v === 'hit' ? [[0, 'A full battery, two foes'], [10, 'The battery joins like anyone else'], [58, 'Closed: 40,000 RF goes with it'], [64, 'The battery is flat']] : [[0, 'A friend\'s suit has run dry'], [10, 'Live Current, gently'], [56, 'Full']]),
    build: ['Forge Energy through the same energize and discharge calls as today', 'No quest in 2.0 needs this: masts and machines take RF from any source'],
    draw(c, t) {
      const p = [-4.4, 0, 0];
      if (this.opt.v === 'hit') {
        const pose = act(t, [[0, EASY], [6, LOAD], [11, SNAP, 3], [20, LOAD], [25, SNAP, 3], [34, LOAD], [39, SNAP, 3], [57, FLOOR, 6], [92, FLOOR]]), H = hero(c, p, 0, pose), k = t < 58 ? 1 : 1 - smooth(58, 63, t), B = battery(c, [-1.2, 0, 1.5], k, t);
        const A = foe(c, Z, [1.6, 0, -1.2], Math.PI, t, { on: 27, hits: [27, 58], down: 59, dir: [1, 0, -0.5], push: 3.4, high: 1.3, armour: { helmet: 1, chest: 1 } }), D = foe(c, Z, [3.8, 0, 1], Math.PI, t, { on: 41, hits: [41, 58], down: 59, dir: [1, 0, 0.4], push: 3.4, high: 1.3, armour: { helmet: 1, chest: 1 } });
        circuit(c, H, [B, A, D], t, { laid: [10, 24, 38], close: 58, w: t >= 58 ? 0.1 : 0.05 }); shut(c, H, t - 58, 3); if (t >= 58 && t < 68) gleam(c, B, 2.6, 0.8 * (1 - (t - 58) / 10));
      } else {
        const pose = act(t, [[0, EASY], [9, { ...SNAP, lean: 0.05 }], [56, { ...SNAP, lean: -0.05 }], [68, EASY, 8]]), H = hero(c, [-2.2, 0, 0], 0, pose), q = [1.4, 0, 0], k = smooth(12, 54, t); K.figure(c, 'ally', q, Math.PI, { raiseR: 0.15 + 0.5 * k, raiseL: 0.15 + 0.5 * k, spreadR: 0.3 * k + 0.1, spreadL: 0.3 * k + 0.1, lean: 0.12 - 0.2 * k, headPitch: 0.5 - 0.7 * k, armour: { helmet: 1, chest: 1 } }); suit(c, q, Math.PI, k, t);
        if (t > 10 && t < 56) { const s = Math.floor(t / 2); stroke(c, channel(H, chest(q), s, 0.1), 0.045, 0.85, 0.6); if (c.glow()) for (let j = 0; j < 3; j++) c.glowAt(lerp(H, chest(q), (t * 0.07 + j / 3) % 1), 0.26, CORE, 0.8); } for (let i = 0; i < 4; i++) band(c, [q[0], 0.4 + 0.36 * i, 0], 0.5, t, 0.8 * fade(t - 54, 16, 2, 10), 0.8, i);
      }
    },
  });

  scene({
    id: 'metal', name: 'Metal and water', kind: 'They join by themselves', length: 84, night: false, cam: CAM(1.2, 0.8, 9, -1.25, 0.42),
    options: [{ key: 'v', label: 'Floor', values: [['iron', 'An iron floor'], ['water', 'A pond']] }],
    about: 'It works like this today, and it stays: current runs through metal and through water. Now it means that touching one foe on an iron floor puts everybody on that floor on the circuit.',
    beats: [[0, 'Four foes. One bolt'], [12, 'It lands on the nearest'], [18, 'And crawls to the rest through what they are standing in'], [48, 'Closed']],
    build: ['Conduction becomes a question the circuit asks when it closes, not a second hit', 'Its caps stay: 64 blocks of metal, 24 blocks of water, ten bodies'],
    stage(c, o) { for (let x = 0; x < 6; x++) for (let z = -3; z < 3; z++) { if (o.v === 'iron') { if (c.solid()) c.box([x + 0.5, -0.02, z + 0.5], 0.49, 0.06, 0.49, 0, 0, 0, mul(K.IRON, 0.92 + 0.12 * hash(x, z)), 1); } else if (c.solid()) c.litFace([x, 0.012, z], [x, 0.012, z + 1], [x + 1, 0.012, z + 1], [x + 1, 0.012, z], mul([0.12, 0.3, 0.6], 0.9 + 0.2 * hash(x, z)), 1); } },
    draw(c, t) {
      const p = [-3.6, 0, 0], pose = act(t, [[0, EASY], [6, LOAD], [11, SNAP, 3], [26, EASY, 8], [47, FLOOR, 6], [84, FLOOR]]), H = hero(c, p, 0, pose), wet = this.opt.v === 'water', P = [[1, 0, 0.2], [2.6, 0, -1.9], [3.4, 0, 1.6], [5, 0, -0.5]], J = [10, 18, 20, 24], y = wet ? -0.35 : 0.04;
      const hit = P.map((q, i) => foe(c, i === 2 ? S : Z, [q[0], y, q[2]], Math.PI, t, { on: J[i] + 2, hits: [J[i] + 2, 48], down: 49, dir: [1, 0, q[2] * 0.5], push: 1.2 }));
      if (!c.solid()) { const E = [P[0][0], 0.08, P[0][2]], live = t < 48 ? 0.3 : 1; bolt(c, H, hit[0], t - 10); if (t > 13 && t < 48) wire(c, H, hit[0], t, {}); if (t >= 48 && t < 51) stroke(c, channel(H, hit[0], 9, 0.13), 0.08, 1, 1); if (t < 60) P.slice(1).forEach((q, i) => { const e = t - 13, k = k01(e / (J[i + 1] - 13)); if (e < 0) return; const G = [q[0], 0.08, q[2]], m = wet ? null : [G[0], 0.08, E[2]], pts = (wet ? channel(E, G, i * 5 + Math.floor(t / 3), 0.2) : [E, lerp(E, m, 0.5), m, lerp(m, G, 0.5), G].flatMap((x, j, a) => j ? channel(a[j - 1], x, i * 9 + j + Math.floor(t / 3), 0.09).slice(1) : [x])).map(x => [x[0], 0.09, x[2]]), n = Math.max(2, Math.ceil(pts.length * k)), a = t < 48 ? 0.85 : t < 51 ? 1 : Math.max(0, 1 - (t - 51) / 8); stroke(c, pts.slice(0, n), 0.04, a, t < 48 ? 0.4 : t < 51 ? 1 : 0.2); if (k >= 1 && t < 51) stroke(c, channel(G, hit[i + 1], i + Math.floor(t / 2), 0.2), 0.028, 0.8, live); }); }
      hit.forEach((b, i) => { if (t >= 48) contact(c, b, [-1, 0.2, 0], t - 48, 1.2, i); }); shut(c, H, t - 48, 2);
    },
  });

  scene({
    id: 'rungs', name: 'The rungs, and a body that grows', kind: 'The resource', length: 80, night: true, sway: 0.3, cam: CAM(0, 1.1, 3.7, 0.5, 0.1),
    options: [{ key: 'lv', label: 'Level', values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']], start: 3 }],
    about: 'Each line you lay takes a rung off your back, and closing the circuit brings them all home. That is the only gauge there is, and everyone can read it. Three at Level 1, nine at Level 30.',
    beats: [[0, 'All home'], [20, 'One goes out for every line you lay'], [52, 'Closed: home again']],
    build: ['A Reserve like Lodes and Shards, drawn on the back; in first person the arcs run between the hands', 'Lamps near a Level 10 brighten; a Level 30 standing still floats a hand\'s width'],
    draw(c, t) {
      const lv = this.opt.lv, n = { 1: 3, 10: 5, 20: 7, 30: 9 }[lv], p = [0, lv === 30 ? 0.14 + 0.03 * Math.sin(t * 0.12) : 0, 0], pose = { ...EASY, raiseR: 0.12 + 0.03 * Math.sin(t * 0.1), spreadR: 0.2 + 0.04 * Math.sin(t * 0.08), spreadL: 0.2 }, H = hero(c, p, 0, pose), H2 = hand(p, 0, pose, -1), out = n * smooth(20, 44, t) * (1 - smooth(52, 60, t));
      rungs(c, p, 0, pose, n, n - out, t); lamp(c, [2.4, 0, -1.8], lv >= 10 ? 0.8 + 0.2 * Math.sin(t * 0.9) : 0.3, 2.1); lamp(c, [2.4, 0, 1.9], lv >= 10 ? 0.8 + 0.2 * Math.cos(t * 0.8) : 0.3, 2.1);
      if (lv >= 20) { for (const s of [H, H2]) { const k = Math.floor(t / 3); if (hash(k, 4) > 0.35) stroke(c, channel(s, add(s, [0.15 * (hash(k, 1) - 0.5), -0.3, 0.3 * (hash(k, 2) - 0.5)]), k, 0.4), 0.018, 0.9, 0.7); } if (c.glow()) for (const z of [-0.105, 0.105]) c.glowAt(bodyPoint(p, 0, [0.27, 1.62, z]), 0.09, ION, 0.9); }
      if (lv === 30 && Math.floor(t / 4) % 3 === 0) { stroke(c, channel([0.1, p[1], 0.1], [0.3 * Math.sin(t), 0.03, 0.4 * Math.cos(t * 2)], Math.floor(t), 0.3), 0.02, 0.8, 0.6); } if (lv >= 10 && c.glow()) c.glowAt(chest(p), 1.1, BLUE, 0.13 + 0.02 * Math.sin(t));
    },
  });

  scene({
    id: 'flash', name: 'Arc Flash', kind: 'The overcharge, and its price', length: 150, night: true, cam: CAM(0, 1.1, 10, -1.35, 0.3),
    about: 'For eight seconds (shortened here) you are the circuit. Everyone near is on it without being struck, and it closes itself every second. Then the fuse goes. A friend with a hand on your shoulder starts you up again.',
    beats: [[0, 'The arc between your hands has filled'], [16, 'Let out: your feet leave the ground'], [30, 'Closed'], [50, 'Closed'], [70, 'Closed'], [92, 'Blown. Dark, and no moves'], [124, 'A friend gives you a start']],
    build: ['The Reserve\'s Overcharge: 8 safe seconds, then the dark grows by a second for each more', 'Any FE storage touched, or any friendly hit, ends the dark at once'],
    draw(c, t) {
      const up = smooth(16, 24, t) * (1 - smooth(90, 95, t)), p = [0, 0.9 * up + 0.06 * up * Math.sin(t * 0.2), 0], blown = t > 92 && t < 124;
      const pose = act(t, [[0, { raiseR: 1.15, raiseL: 1.15, spreadR: 0.1, spreadL: 0.1, lean: 0.12, headPitch: 0.35 }], [14, { raiseR: 1.2, raiseL: 1.2, spreadR: 0.3, spreadL: 0.3, lean: 0.05, headPitch: 0.2 }], [20, { raiseR: 1.1, raiseL: 1.1, spreadR: 1.35, spreadL: 1.35, lean: -0.22, headPitch: -0.4, legR: 0.1, legL: -0.25 }, 5], [88, { raiseR: 1.1, raiseL: 1.1, spreadR: 1.35, spreadL: 1.35, lean: -0.22, headPitch: -0.4, legR: 0.1, legL: -0.25 }], [97, { raiseR: 0.35, raiseL: 0.35, spreadR: 0.05, spreadL: 0.05, lean: 0.62, headPitch: 0.5, legR: -0.35, legL: 0.3, y: -0.05 }, 5], [122, { raiseR: 0.35, raiseL: 0.35, lean: 0.62, headPitch: 0.5, legR: -0.35, legL: 0.3, y: -0.05 }], [128, { raiseR: 0.3, raiseL: 0.3, spreadR: 0.6, spreadL: 0.6, lean: -0.2, headPitch: -0.3 }, 3], [146, EASY, 10]]);
      const H = hero(c, p, 0, pose), H2 = hand(at(p, pose), 0, pose, -1), P = [[3.4, 0, -1], [2, 0, 2.8], [-1.8, 0, 3.2], [-3.8, 0, 0.2], [-1.6, 0, -3.1], [1.6, 0, -3]], T = [30, 50, 70];
      const hit = P.map((q, i) => foe(c, i % 3 === 1 ? S : Z, q, yawTo(q, [0, 0, 0]), t, { on: 20, hits: T, down: 70 + (i % 2) * 0.6, dir: q, push: 1.9 }));
      if (t < 22) { const m = lerp(H, H2, 0.5); for (let i = 0; i < 2; i++) stroke(c, channel(H, H2, Math.floor(t) * 2 + i, 0.4), 0.035, 0.9, 1); gleam(c, m, 0.8 + 0.4 * smooth(0, 16, t), 0.7); }
      if (t > 18 && t < 92) hit.forEach((b, i) => { const n = (i + 1) % 6, a = smooth(18, 26, t) * (t > 74 ? 1 - smooth(74, 84, t) : 1), e = Math.min(...T.map(x => t - x).filter(x => x >= 0), 99); wire(c, i % 2 ? H : H2, b, t, { live: 0.6, seed: i, a: 0.7 * a, sag: 0 }); wire(c, b, hit[n], t, { live: 0.4, seed: i + 9, a }); if (e < 2) { stroke(c, channel(b, hit[n], i + Math.floor(t), 0.12), 0.08, 1, 1); stroke(c, channel(i % 2 ? H : H2, b, i + 40, 0.12), 0.06, 1, 1); } T.forEach(x => contact(c, b, sub(chest(p), b), t - x, 1.1, i)); });
      T.forEach((x, i) => crawl(c, [0, 0, 0], 4.6, t - x, { seed: 3 + i, life: 20 })); if (up > 0) gleam(c, chest(p), 1.9, 0.45 * up);
      rungs(c, p, 0, pose, 7, blown || t < 124 && t > 92 ? 0 : t < 124 ? 7 : 7 * smooth(126, 134, t), t);
      if (c.soft() && t > 93) for (let i = 0; i < 8; i++) { const e = (t - 93 + i * 5) % 30, a = 0.4 * Math.sin(e / 30 * Math.PI) * (1 - smooth(122, 128, t)); c.glowAt([0.3 * (hash(i, 1) - 0.5), 1.3 + e * 0.06, 0.4 * (hash(i, 2) - 0.5)], 0.2 + e * 0.014, [0.4, 0.42, 0.46], a); }
      if (t > 98) { const k = step(t, 98, 24), q = [-4.6 + 3.7 * k, 0, 0.3], r = k < 1 ? stride(t * 0.55, 0.7) : act(t, [[122, { raiseR: 1.5, lean: 0.15, legR: -0.3, legL: 0.3 }], [140, { raiseR: 0.2, raiseL: 0.2 }, 12]]); K.figure(c, 'ally', q, 0, r); if (t >= 122 && t < 132) { contact(c, [-0.1, 1.3, 0.2], [-1, 0, 0], t - 123, 1.2, 4); gleam(c, [-0.1, 1.3, 0.1], 1.5, 0.7 * Math.max(0, 1 - (t - 122) / 9)); } }
    },
  });

  scene({
    id: 'style', name: 'The lightning style', kind: 'Fists, a dodge and a counter', length: 90, night: true, cam: CAM(0.2, 1.1, 6.6, -1.4, 0.14),
    options: [{ key: 'v', label: 'Show', values: [['three', 'Three strikes'], ['step', 'Arc Step']] }],
    about: 'The style stays. Now its hits belong to the rule: the jab links, the cross winds, and the Thunderclap closes it, with the foe standing in the gap between your hands. The dodge leaves a line at chest height for somebody to run through.',
    beatsFor: o => (o.v === 'three' ? [[8, 'Jab: a line on it'], [22, 'Cross: pulled tight round it'], [38, 'Palms wide, one either side'], [44, 'Thunderclap: the arc goes through']] : [[12, 'It swings'], [15, 'You are five blocks to the side, and there is a line where you went'], [34, 'It comes after you, straight through that']]),
    build: ['FightingStyles and its poses stay; only join, wind and close are new calls', 'Arc Step\'s charged likeness stays as it is'],
    draw(c, t) {
      if (this.opt.v === 'three') {
        const G = { raiseR: 1.0, raiseL: 1.25, spreadR: -0.05, spreadL: -0.1, lean: 0.1, legR: -0.3, legL: 0.3, headPitch: -0.05 }, p = [-1.15 + 0.35 * smooth(34, 42, t), 0, 0], pose = act(t, [[0, G], [5, { ...G, raiseL: 0.6 }, 3], [8, { ...G, raiseL: 1.65, lean: 0.22 }, 2], [14, G], [19, { ...G, raiseR: 0.2, lean: 0 }], [22, { ...G, raiseR: 1.65, raiseL: 0.8, lean: 0.3 }, 2], [30, G], [38, { raiseR: 1.35, raiseL: 1.35, spreadR: 1.15, spreadL: 1.15, lean: -0.25, legR: -0.4, legL: 0.4 }], [44, { raiseR: 1.5, raiseL: 1.5, spreadR: 0.12, spreadL: 0.12, lean: 0.25, legR: -0.5, legL: 0.5, headPitch: -0.1 }, 2], [58, { raiseR: 1.4, raiseL: 1.4, spreadR: 0.5, spreadL: 0.5, lean: -0.05 }], [76, EASY, 12]]), H = hero(c, p, 0, pose), L = hand(at(p, pose), 0, pose, -1), A = foe(c, Z, [0.35, 0, 0], Math.PI, t, { on: 9, hits: [8, 22, 44], down: 45, dir: [1, 0, 0], push: 3.6, high: 1.1 });
        contact(c, A, [-1, 0, -0.2], t - 8, 0.8, 1); contact(c, A, [-1, 0, 0.2], t - 22, 1, 2); if (t > 9 && t < 44) { wire(c, t < 20 ? L : H, A, t, { sag: 0.02, live: 0.3 }); coil(c, [A[0], A[1] - 1.08, A[2]], t < 22 ? 0 : 2, t, 1, 0.5); }
        if (t >= 34 && t < 48) { const n = t < 44 ? 1 : 3; for (let i = 0; i < n; i++) stroke(c, channel(H, L, Math.floor(t) * 3 + i, t < 44 ? 0.2 : 0.35), t < 44 ? 0.025 : 0.09, t < 44 ? 0.5 : 1, t < 44 ? 0.4 : 1); if (c.glow()) for (const h of [H, L]) c.glowAt(h, 0.35, ION, 0.7); }
        contact(c, [0.3, 1.2, 0], [-1, 0, 0], t - 44, 2.2, 5); crawl(c, [0.2, 0, 0], 2.6, t - 44, { seed: 6 }); if (c.glow() && t >= 44 && t < 52) c.glowAt([0.3, 1.2, 0], 2, CORE, 0.6 * (1 - (t - 44) / 8)); return;
      }
      const a = [0, 0, 1.6], b = [0, 0, -2.4], gone = t >= 15, p = gone ? b : a, pose = act(t, [[0, { ...EASY, raiseR: 0.8, raiseL: 0.9 }], [13, { ...EASY, lean: -0.15, raiseR: 0.6 }], [15, { ...LOAD, roll: 0.5 }, 1], [24, EASY, 7]]); hero(c, p, gone ? N(0, 0.75, 1) : 0, pose);
      const A = foe(c, Z, [1.5, 0, 1.6], Math.PI, t, { walk: [26, 46, [0.3, 0, -0.9]], on: 38, hits: [38], down: null });
      if (t >= 14 && t < 26) { bolt(c, chest(a), chest(b), t - 14, { lead: 0.6, w: 0.07, seed: 4 }); K.figure({ solid: () => c.soft(), boxM: (o, h, M) => c.boxM(o, mul(h, 1.04), M, BLUE, 0.4 * (1 - (t - 14) / 12)) }, 'hero', a, 0, { ...EASY, raiseR: 0.6, lean: -0.15 }); }
      if (t > 16) { if (t < 38) wire(c, chest(a), chest(b), t, { live: 0.3 }); else { wire(c, chest(b), A, t, { live: 0.3 }); contact(c, A, [0, 0, -1], t - 38, 1.2, 3); } } crawl(c, a, 1.2, t - 14, { seed: 2 }); crawl(c, b, 1.2, t - 16, { seed: 3 });
    },
  });

  scene({
    id: 'wire', name: 'High Wire', kind: 'Getting around', length: 110, night: false, cam: CAM(1, 2.4, 12.4, -1.4, 0.14), camFor(o) { return o.v === 'rods' ? CAM(0.8, 2.6, 10, -1.4, 0.1) : CAM(1, 2.4, 12.4, -1.4, 0.14); },
    options: [{ key: 'v', label: 'By', values: [['wire', 'Your own line'], ['rods', 'Rod to Rod, Level 20']] }],
    about: 'A line snaps from your hand to the block you look at, and you slide along it on your feet, faster than a sprint. From Level 20, lightning rods you have touched are stations.',
    beatsFor: o => (o.v === 'wire' ? [[8, 'Double-tap Jump: a line to that roof'], [14, 'On it with both feet'], [44, 'Throw the next before this one ends'], [80, 'Down']] : [[10, 'A hand on the rod'], [18, 'Gone, up into it'], [40, 'Out of another one, half a mile away']]),
    build: ['A Kind of Soaring, like Field Surf: the server sees a body on a line and leans it', 'Real rails, bars, chains and cables pull harder and cost nothing'],
    stage(c, o) {
      if (!c.solid()) return;
      if (o.v === 'wire') for (const [x, z, h] of [[1, 0, 4], [7.5, -1, 2]]) for (let y = 0; y < h; y++) for (let a = 0; a < 2; a++) for (let b = -1; b < 1; b++) c.box([x + a, y + 0.5, z + b + 0.5], 0.5, 0.5, 0.5, 0, 0, 0, mul(y === h - 1 ? WOOD : STONE, 0.9 + 0.2 * hash(x + a, y * 3 + b)), 1);
      else for (const x of [-4, 5.5]) { for (let y = 0; y < 2; y++) c.box([x, y + 0.5, 0], 0.5, 0.5, 0.5, 0, 0, 0, mul(STONE, 0.9 + 0.1 * y), 1); rod(c, [x, 2, 0], 1.7); }
    },
    draw(c, t) {
      if (this.opt.v === 'wire') {
        const A = [-6, 0, 0], B = [1.4, 4, 0], C = [7.8, 2, -0.6], w1 = [A[0] + 0.4, 1.4, 0], k1 = step(t, 15, 26), k2 = step(t, 50, 24), on1 = t >= 14 && t < 42, on2 = t >= 48 && t < 75;
        const L = (a, b, k) => add(lerp(a, b, k), [0, -0.5 * Math.sin(k * Math.PI), 0]), p = t < 12 ? A : t < 15 ? lerp(A, [A[0] + 0.4, 0.9, 0], (t - 12) / 3) : t < 42 ? L([A[0] + 0.4, 0.9, 0], B, k1) : t < 48 ? add(lerp(B, [2.4, 4, -0.2], (t - 42) / 6), [0, 0.8 * Math.sin((t - 42) / 6 * Math.PI), 0]) : t < 75 ? L([2.4, 4.05, -0.2], C, k2) : [8.2, 2, -0.6];
        const SURF = { raiseR: 0.5, raiseL: 0.5, spreadR: 1.2, spreadL: 1.2, lean: 0.05, legR: 0.4, legL: -0.4, y: -0.05, roll: 0.12 * Math.sin(t * 0.3) }, pose = act(t, [[0, EASY], [8, { ...CALL, raiseR: 2.2 }], [15, SURF], [40, SURF], [45, { ...CALL, raiseR: 1.2, legR: 0.7 }, 3], [50, SURF], [74, SURF], [80, { ...FLOOR, lean: 0.5, headPitch: -0.3, raiseR: 0.3 }], [96, EASY, 12]]), H = hero(c, p, 0, pose);
        if (t >= 6 && t < 48) { bolt(c, t < 14 ? H : w1, B, t - 6, { lead: 3, w: 0.05, seed: 3, wander: 0.05 }); if (t > 9) { const m = 0.5 * smooth(9, 16, t); wire(c, add(A, [0.4, 0.9, 0]), B, t, { live: 0.45, sag: m, a: 1 - smooth(42, 48, t) }); } } if (t >= 44 && t < 82) { bolt(c, t < 50 ? H : [2.4, 4.05, -0.2], C, t - 44, { lead: 3, w: 0.05, seed: 7, wander: 0.05 }); if (t > 47) wire(c, [2.4, 4.05, -0.2], C, t, { live: 0.45, sag: 0.5, a: 1 - smooth(75, 82, t), seed: 5 }); }
        if (on1 || on2) { gleam(c, add(p, [0, 0.05, 0]), 0.5, 0.8); for (let i = 0; i < 3; i++) stroke(c, channel(add(p, [-0.1, 0.02, 0]), add(p, [-0.7 - 0.6 * hash(Math.floor(t), i), 0.25 * (hash(Math.floor(t), i + 5) - 0.7), 0.6 * (hash(Math.floor(t), i + 9) - 0.5)]), Math.floor(t) * 3 + i, 0.3), 0.022, 0.8, 0.7); }
        return;
      }
      const a = [-4, 3.8, 0], b = [5.5, 3.8, 0], out = t >= 42, p = out ? lerp([5.5, 2.4, 0.9], [6.4, 0, 1.4], easeIn((t - 42) / 12)) : [-5, 0, 0.5], pose = out ? act(t, [[42, { ...FLY, tumble: 0, legR: 0.7 }], [54, { ...FLOOR, lean: 0.4, headPitch: -0.2, raiseR: 0.2 }], [72, EASY, 12]]) : act(t, [[0, EASY], [12, { raiseR: 1.7, lean: 0.12, legR: -0.2, legL: 0.2, headPitch: -0.3 }]]);
      if (t < 20 || out) hero(c, p, out ? -0.2 : -0.45, pose); if (t > 12 && t < 26) { bolt(c, [-4.7, 1.3, 0.2], a, t - 14, { lead: 3, w: 0.07 }); bolt(c, a, [-3.4, 14, 1], t - 18, { lead: 1, w: 0.11, seed: 6, wander: 0.09 }); gleam(c, a, 1.4, 0.8 * fade(t - 14, 12, 2, 6)); }
      if (t > 36) { bolt(c, [5, 14, -1], b, t - 38, { lead: 2, w: 0.11, seed: 9, wander: 0.09 }); gleam(c, b, 1.6, 0.8 * fade(t - 40, 14, 1, 10)); crawl(c, [6.4, 0, 1.4], 1.6, t - 54, { seed: 8 }); }
    },
  });

  scene({
    id: 'evolve', name: 'Evolutions', kind: 'Pick one of two, five times', length: 104, night: true, cam: CAM(0, 1.1, 9.6, -1.32, 0.2), camFor(o) { return o.v === 'fork' ? CAM(-0.6, 0.9, 9, -1.25, 0.5) : o.v === 'beach' ? CAM(0.4, 1.1, 8.6, -1.32, 0.16) : CAM(o.v === 'slow' ? -0.9 : 0, 1.1, 9.6, -1.32, 0.24); },
    options: [{ key: 'v', label: 'Show', values: [['fork', 'Fork'], ['beach', 'Beach Ball'], ['slow', 'Slow Blow'], ['leave', 'Leave It On']] }],
    about: 'Four of the ten. Fork branches the line like a tree. Beach Ball is as tall as you are and cannot be stopped. Slow Blow closes by itself after you have gone. Leave It On keeps the way you rode live.',
    beatsFor: o => ({ fork: [[10, 'One bolt, two foes'], [30, 'Another two, off each of those'], [62, 'Closed']], beach: [[14, 'Pushed off with both hands'], [30, 'Arrows go in and do not come out'], [40, 'It rolls through all of them']], slow: [[12, 'A palm on the floor, and nothing happens'], [18, 'Up, and away'], [52, 'Two seconds later, twice as hard']], leave: [[14, 'Ridden'], [26, 'And still live behind you, for 4 seconds']] })[o.v],
    build: ['Pairs of nodes with rival naming each other, as in every 2.0 tree'],
    draw(c, t) {
      const v = this.opt.v, p = [-4.8, 0, 0];
      if (v === 'fork') {
        const pose = act(t, [[0, EASY], [6, LOAD], [11, SNAP, 3], [26, LOAD], [31, SNAP, 3], [61, FLOOR, 6], [104, FLOOR]]), H = hero(c, p, 0, pose), P = [[-0.8, 0, -1.3], [-0.8, 0, 1.5], [2.2, 0, -2.6], [2.8, 0, -0.7], [2.8, 0, 1], [2.2, 0, 2.9]], from = [-1, -1, 0, 0, 1, 1], T = [10, 10, 30, 30, 30, 30], hit = P.map((q, i) => foe(c, i % 4 === 1 ? S : Z, q, Math.PI, t, { on: T[i] + 2, hits: [T[i] + 2.5, 62], down: 63, dir: [1, 0, q[2] * 0.3], push: 1.7 }));
        hit.forEach((b, i) => { const a = from[i] < 0 ? H : hit[from[i]], e = t - T[i]; if (t < 62) { bolt(c, a, b, e, { seed: i * 5 + 3 }); if (e > 3) wire(c, a, b, t, { seed: i, a: smooth(3, 8, e) }); contact(c, b, sub(a, b), e - 2.5, 0.7, i); } else { bolt(c, a, b, t - 62, { lead: 0, w: 0.08, seed: i * 5 + 40 }); contact(c, b, sub(a, b), t - 62, 1.2, i); } }); shut(c, H, t - 62, 2.4);
      } else if (v === 'beach') {
        const pose = act(t, [[0, { raiseR: 1.3, raiseL: 1.3, spreadR: 0.3, spreadL: 0.3, lean: -0.1 }], [10, { ...LOAD, raiseR: 0.7, raiseL: 0.7 }], [15, { ...SNAP, raiseL: 1.6, spreadL: 0.1, lean: 0.4 }, 4], [34, EASY, 10]]), r = 0.95 * smooth(0, 12, t), x = t < 14 ? -3.5 : -3.5 + (t - 14) * 0.14; hero(c, p, 0, pose);
        const P = [[-0.4, 0, 0.6], [2.2, 0, -0.6], [4.4, 0, 0.3]]; P.forEach((q, i) => { const T = 14 + (q[0] + 3.5 - 0.8) / 0.14, b = foe(c, i === 2 ? S : Z, q, Math.PI, t, { hits: [T], down: T + 0.5, dir: [0.9, 0, q[2] > 0 ? 1 : -1], push: 1.8 }); contact(c, b, [-1, 0, 0], t - T, 1.4, i); });
        knot(c, [x, r + 0.05, 0], r, t, 1); knot(c, [x, r + 0.05, 0], r * 0.6, t, 0.7, 5); if (t > 14) crawl(c, [x, 0, 0], 1.3, 3, { seed: Math.floor(t), life: 9 });
        for (let i = 0; i < 3; i++) { const e = t - 26 - i * 7, q = [6 - e * 0.45, 1.3, 0.2 * i - 0.2]; if (e > 0 && q[0] > x + 0.7) K.arrow(c, q, [-1, 0, 0]); }
      } else if (v === 'slow') {
        const x = -4 - 0.065 * Math.max(0, Math.min(34, t - 22)), pose = t < 20 ? act(t, [[0, EASY], [10, FLOOR, 6], [20, FLOOR]]) : t < 56 ? stride(t * 0.6, 0.8 * smooth(20, 25, t)) : EASY, yaw = t < 20 ? 0 : Math.PI, H = hero(c, [x, 0, 0], t < 20 ? 0 : N(0, Math.PI, smooth(20, 25, t)), pose), G = [-3.4, 0.05, 0.3], P = [[0.4, 0, -1.4], [2.2, 0, 1.4], [4.2, 0, -0.8]], hit = P.map((q, i) => foe(c, i === 1 ? S : Z, q, Math.PI, t, { on: 0, hits: [52], down: 53, dir: [1, 0, q[2] * 0.5], push: 3, high: 1.2 }));
        circuit(c, t < 12 ? H : G, hit, t, { laid: [-9, -9, -9], close: 52, w: 0.085, live: 0.7 * smooth(12, 52, t) }); if (t > 12 && t < 52) { knot(c, [G[0], 0.2, G[2]], 0.1 + 0.16 * smooth(12, 52, t), t); } crawl(c, G, 3.6, t - 52, { seed: 7 });
      } else {
        const a = [-5, 0, 0.8], b = [5, 0, -0.6], m = [-0.4, 0, -1.4], back = t >= 24, q = back ? add(b, [0.6 * easeOut((t - 24) / 8), 0, 0]) : a, pose = back ? act(t, [[24, { ...FLY, tumble: 0, lean: -0.3, legR: 0.8, legL: 0.3 }], [36, EASY, 9]]) : act(t, [[0, EASY], [13, { ...FLOOR, lean: 0.6, raiseR: -0.8, headPitch: -0.5 }, 6]]), k = step(t, 14, 10), way = channel([a[0], 0.09, a[2]], [m[0], 0.09, m[2]], 5, 0.1).concat(channel([m[0], 0.09, m[2]], [b[0], 0.09, b[2]], 6, 0.1).slice(1)).map(x => [x[0], 0.09, x[2]]), n = Math.max(2, Math.ceil(way.length * k));
        if (t < 14 || back) hero(c, q, back ? Math.PI : 0, pose); else knot(c, add(way[n - 1], [0, 0.9, 0]), 0.42, t);
        if (t > 14) { const w = 1 - smooth(92, 104, t), s = Math.floor(t / 2); stroke(c, way.slice(0, n).map((x, i) => add(x, [0, 0, 0.1 * (hash(s, i) - 0.5)])), 0.075, w, t < 28 ? 1 : 0.6); if (k === 1) for (let i = 0; i < 7; i++) { const j = Math.floor(hash(s, i) * (way.length - 1)); stroke(c, channel(way[j], add(way[j], [0.3 * (hash(s, i + 9) - 0.5), 0.5 + 0.5 * hash(s, i + 20), 0.2]), s + i, 0.3), 0.024, 0.8 * w, 0.6); } }
        foe(c, Z, [-1.4, 0, 1.8], -1.2, t, { walk: [30, 50, [-0.6, 0, -1.2]], hits: [50], down: 51, dir: [0.3, 0, -1], push: 1.4 }); foe(c, Z, [2.4, 0, 2.2], -1.4, t, { walk: [38, 62, [2.7, 0, -0.9]], hits: [62], down: 63, dir: [0.3, 0, -1], push: 1.4 }); contact(c, [-0.6, 1, -1.2], [0, 0, 1], t - 50, 1.2, 3); contact(c, [2.7, 1, -0.9], [0, 0, 1], t - 62, 1.2, 4);
      }
    },
  });

  scene({
    id: 'blackout', name: 'Blackout', kind: 'Signature, Level 10', length: 130, night: true, cam: CAM(0.2, 1.3, 10.4, -1.35, 0.22),
    about: 'You have this one today and it stays: you drink every lamp, wire and machine near you, and the lights go out. What is new is the only thing left to see by, which is your own line.',
    beats: [[0, 'A lit street. Three foes on the line'], [14, 'Arms up: every powered thing throws an arc into your chest'], [46, 'Out'], [54, 'In the dark there is only the line, and who is on it'], [98, 'Closed']],
    build: ['BlackoutService stays as it is, siphon and pulse', 'Foes inside get Darkness; the line is drawn at full brightness for everyone'],
    draw(c, t) {
      const p = [-1, 0, 0], k = 1 - smooth(40, 46, t), lv = k * (t > 14 ? 0.7 + 0.3 * Math.sin(t * 2.2) : 1), L = [[-4.6, 0, -2.8], [-0.6, 0, -3.8], [3.8, 0, -3], [4.6, 0, 2.6], [-4.4, 0, 2.6]]; L.forEach(q => lamp(c, q, lv)); battery(c, [1.8, 0, -3.6], k, t);
      const pose = act(t, [[0, EASY], [18, { raiseR: 1.3, raiseL: 1.3, spreadR: 1.3, spreadL: 1.3, lean: -0.3, headPitch: -0.45 }, 8], [44, { raiseR: 1.5, raiseL: 1.5, spreadR: 1.2, spreadL: 1.2, lean: -0.35, headPitch: -0.5 }], [48, { raiseR: 0.6, raiseL: 0.6, spreadR: 0.2, spreadL: 0.2, lean: 0.4, headPitch: 0.2 }, 3], [66, EASY, 10], [97, FLOOR, 6], [130, FLOOR]]), H = hero(c, p, 0, pose), C = chest(p, 1.25);
      if (t > 14 && t < 46) { const s = Math.floor(t / 2); [...L.map(q => [q[0], 2.6, q[2]]), [1.8, 1.4, -3.6]].forEach((q, i) => { if (t < 16 + i * 3) return; const pts = channel(q, C, s + i * 7, 0.12); stroke(c, pts, 0.045, 0.9, 0.7); if (c.glow()) for (let j = 0; j < 2; j++) c.glowAt(pts[Math.floor(((t * 0.08 + j / 2 + i * 0.3) % 1) * (pts.length - 1))], 0.3, CORE, 0.8); }); gleam(c, C, 0.8 + 0.8 * smooth(14, 46, t), 0.7); }
      crawl(c, p, 7.5, t - 46, { seed: 9, n: 18, run: 9, life: 40 }); if (c.soft() && t > 44) c.disc([0, 0.035, 0], UP, 60, [0.005, 0.008, 0.02], 0.72 * smooth(44, 50, t), 0.72 * smooth(44, 50, t));
      const P = [[1.6, 0, 1.4], [3.6, 0, -0.4], [1.4, 0, -1.8]], hit = P.map((q, i) => foe(c, i === 1 ? S : Z, q, yawTo(q, p) + (t > 54 ? 0.7 * Math.sin(t * 0.06 + i * 2) : 0), t, { on: 0, hits: [46, 98], down: 99, dir: [1, 0, q[2] * 0.4], push: 2 }));
      circuit(c, H, hit, t, { laid: [-9, -9, -9], close: 98, w: 0.07, live: 0.55 * smooth(50, 60, t) }); if (c.glow() && t > 50 && t < 98) hit.forEach(b => c.glowAt(b, 1, BLUE, 0.35)); shut(c, H, t - 98, 3); rungs(c, p, 0, pose, 5, t < 46 ? 2 : t < 98 ? 2 : 5 * smooth(106, 116, t), t);
    },
  });

  scene({
    id: 'count', name: 'Count the Seconds', kind: 'Signature, Level 25', length: 170, night: true, cam: CAM(0.9, 1.7, 12.6, -1.38, 0.15),
    about: 'The flash comes first: the whole sky goes white, without a sound, and throws every foe\'s shadow flat on the ground. You turn round and walk away, counting. The light was only the light. Then the thunder gets here.',
    beats: [[0, 'One finger up'], [20, 'The flash. No sound at all'], [34, 'Turn round'], [50, 'One'], [70, 'Two'], [90, 'Three'], [96, 'The thunder comes in over the grass'], [116, 'And everyone the flash caught goes down in front of it']],
    build: ['Three seconds of warning, the longest in the kit; anything solid between you and the front stops it', 'The shadows are the foes\' own outlines, laid down on the tick of the flash and left there', 'White sky: an overlay under the hand, held to a third for players with flashing turned down'],
    draw(c, t) {
      const fl = t < 20 ? 0 : t < 24 ? 1 : Math.max(0, 1 - (t - 24) / 14), x = -2.6 - 0.05 * clamp(t - 44, 0, 70), walk = t > 44 && t < 114, yaw = Math.PI * smooth(34, 44, t);
      const pose = walk ? { ...stride((t - 44) * 0.157, 0.5), lean: 0.02, headPitch: 0.05 } : act(t, [[0, EASY], [14, { ...CALL, raiseR: 2.9, headPitch: -0.2 }, 8], [28, { ...CALL, raiseR: 2.9, headPitch: -0.2 }], [40, EASY, 8]]); hero(c, [x, 0, 0], yaw, pose); const P = [[1.6, 0, -1.7], [3, 0, 1.4], [5, 0, -0.6], [6.4, 0, 2]], D = [0.9, 0.5], fr = 34 - 1.25 * (t - 92);
      if (c.soft() && fl > 0) { const W = 21, w = mixc(CORE, ION, 0.12), a = 0.96 * fl; for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const f = (s, y) => [x * W + z * s * W, y, z * W + x * s * W]; c.quad(f(-1, 0), f(1, 0), f(1, 20), f(-1, 20), w, a, a, a, a); } c.quad([-W, 20, -W], [W, 20, -W], [W, 20, W], [-W, 20, W], w, a, a, a, a); c.disc([0, 0.025, 0], UP, 46, CORE, 0.6 * fl, 0.6 * fl); }
      P.forEach((q, i) => { const T = 92 + (34 - q[0]) / 1.25, kind = i === 1 ? S : Z, st = kind === S ? { raiseR: 0.5, raiseL: 1.35, spreadL: 0.1, legR: -0.1, legL: 0.1 } : { raiseR: 1.35, raiseL: 1.4, lean: 0.05, legR: 0.08, legL: -0.08 }; if (t >= 20) shade(c, kind, q, Math.PI, st, D, 0.92 * (1 - smooth(130, 165, t))); foe(c, kind, q, Math.PI, t, { hits: [T], down: T + 0.3, dir: [-1, 0, 0.1 * (i - 1.5)], push: 2.6, high: 1 }); });
      if (t > 92 && fr > -16) { const a = smooth(92, 97, t) * smooth(-16, -8, fr); for (let i = 0; i < 42; i++) { const z = (i - 21) * 0.62 + 0.4 * hash(i, 3), xx = fr + 0.05 * z * z * 0.35 + 0.5 * hash(i, 4), h = 1.5 + 1.8 * hash(i, 5 + Math.floor(t / 4)); if (c.soft()) { c.glowAt([xx + 0.6, h * 0.5, z], 1.6 + hash(i, 6), [0.55, 0.6, 0.72], 0.34 * a); c.glowAt([xx + 1.8, h * 0.8, z], 2.0, [0.3, 0.34, 0.45], 0.3 * a); } if (c.glow()) { c.glowAt([xx, 0.5, z], 1.1, BLUE, 0.3 * a); if (i % 2) stroke(c, channel([xx, 0.1, z], [xx + 0.3, h + 0.6, z + 0.5], i * 7 + Math.floor(t), 0.3), 0.035, 0.7 * a, 0.7); } if (c.solid()) { const y = 0.12 + 0.5 * hash(i, 8) * Math.abs(Math.sin(t * 0.7 + i)); c.box([xx + 0.3, y, z], 0.22, 0.22, 0.22, i, t * 0.2, 0, i % 3 ? DIRT : [0.36, 0.6, 0.24], 1); } } }
    },
  });

  scene({
    id: 'supers', name: 'The three Supers', kind: 'One for each class', length: 130, night: true, cam: CAM(0.4, 2.8, 16, -1.35, 0.2),
    camFor(o) { return o.v === 'head' ? CAM(0, 3.4, 18, -1.35, 0.14) : CAM(o.v === 'shell' ? 0.2 : 0.2, 1.1, 8.2, -1.35, 0.22); },
    options: [{ key: 'v', label: 'Class', values: [['head', 'Offense: Thunderhead'], ['shell', 'Defense: Storm Shell'], ['heart', 'Support: Restart']] }],
    about: 'The three it has today, played on the line. A cloud that puts everyone under it on one circuit. A shell that sends every blow back out through whoever struck it. One heartbeat, passed from friend to friend.',
    beatsFor: o => ({ head: [[10, 'The cloud closes over'], [30, 'Up into the middle of it. Everyone underneath is on one line'], [54, 'Closed'], [70, 'Closed'], [92, 'And once more, as wide as a house']], shell: [[8, 'It stands up round you and your friend'], [30, 'A blow lands'], [33, 'Runs round the inside, and out through whoever struck it'], [64, 'And again']], heart: [[8, 'A friend is down'], [20, 'One beat'], [28, 'Along the line, from friend to friend'], [46, 'Everyone up']] })[o.v],
    build: ['Same three classes and ids as today'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'head') {
        const h = 5.2 * smooth(18, 34, t) * (1 - smooth(112, 128, t)), p = [0, h, 0], pose = act(t, [[0, EASY], [16, { ...CALL, raiseL: 2.8 }], [32, { raiseR: 1.4, raiseL: 1.4, spreadR: 1.3, spreadL: 1.3, lean: -0.2, legR: 0.1, legL: -0.2, headPitch: 0.3 }, 10], [88, { ...CALL, raiseL: 2.9 }, 8], [92, { ...WHIP, raiseL: 0.95, legR: 0.3, legL: -0.3 }, 3], [118, EASY, 14]]), H = hero(c, p, 0, pose), T = [54, 70, 92]; cloud(c, [0, 8.2, 0], 10, smooth(4, 26, t) * (1 - smooth(112, 130, t)), t, 0.4 + 0.6 * smooth(26, 50, t));
        const P = [0, 1, 2, 3, 4, 5, 6].map(i => [4.4 * Math.cos(i * 0.9 + 0.3) * (0.7 + 0.3 * (i % 2)), 0, 4.2 * Math.sin(i * 0.9 + 0.3) * (0.7 + 0.3 * (i % 2))]), hit = P.map((q, i) => foe(c, i % 3 === 1 ? S : Z, q, yawTo(q, [0, 0, 0]), t, { on: 34, hits: T, down: 92.5, dir: q, push: 3, high: 1.4 }));
        if (t > 34 && t < 96) hit.forEach((b, i) => { const n = (i + 1) % 7; if (t < 92) wire(c, b, hit[n], t, { live: 0.4, seed: i, a: smooth(34, 42, t) }); T.forEach((x, j) => { const e = t - x; if (e >= 0 && e < 8) { if (e < 2) stroke(c, channel(b, hit[n], i + j * 9, 0.13), 0.08, 1, 1); if (j < 2) bolt(c, H, b, e, { lead: 0, seed: i * 3 + j, w: 0.05, branches: 2 }); contact(c, b, UP, e, 1.2, i); } }); });
        const e = t - 92; if (e >= -14 && e < 0) { const pts = channel([0, 8, 0], [0, 0.1, 0], 77, 0.1); stroke(c, pts.slice(0, Math.max(2, Math.ceil(pts.length * (e + 14) / 14))), 0.1, 0.9, 0.35); if (c.soft()) c.disc([0, 0.03, 0], UP, 4.6, SHADOW, 0.7 * (e + 14) / 14, 0.1); } if (e >= 0 && e < 20) { for (let i = 0; i < 7; i++) { const a = i / 7 * TAU, r = 1.1; bolt(c, [Math.cos(a) * r * 1.4, 9, Math.sin(a) * r * 1.4], [Math.cos(a) * r, 0.05, Math.sin(a) * r], e, { lead: 0, seed: 60 + i, w: 0.2, wander: 0.08, life: 18 }); } if (c.glow()) { for (let y = 0; y < 6; y++) c.glowAt([0, y * 1.5 + 0.8, 0], 3.2, ION, 0.42 * Math.max(0, 1 - e / 9)); } } crawl(c, [0, 0, 0], 8, e, { seed: 14, n: 22, run: 9, life: 40 });
      } else if (v === 'shell') {
        const p = [-0.8, 0, 0], R = 2.5, a = smooth(8, 16, t) * (1 - smooth(112, 126, t)), pose = act(t, [[0, EASY], [12, WIDE]]); hero(c, p, 0, pose); K.figure(c, 'ally', [-1.9, 0, 0.9], 0.2, { raiseR: 0.9, raiseL: 0.7, lean: 0.1, legR: -0.2, legL: 0.2 });
        const T = [30, 64], P = [[2.6, 0, 0.4], [1.2, 0, -2.7]], C = [-0.9, 0.9, 0]; P.forEach((q, i) => { const e = t - T[i], w = e < 0 ? smooth(-10, -2, e) : 0, kn = foe(c, Z, q, yawTo(q, C), t, { hits: [T[i] + 6], down: T[i] + 6.5, dir: sub(q, C), push: 3, high: 1 }), d = norm(sub([q[0], 1.1, q[2]], C)), at0 = add(C, mul(d, R)); if (e >= 0 && e < 16) { contact(c, at0, d, e, 1.1, i); const n = 26, pts = []; for (let j = 0; j <= n; j++) { const g = Math.atan2(d[2], d[0]) + j / n * TAU; pts.push([C[0] + Math.cos(g) * R * 0.97, 1.1 + 0.2 * (hash(Math.floor(t) + i, j) - 0.5), C[2] + Math.sin(g) * R * 0.97]); } const m = clamp(Math.ceil(n * e / 6), 2, n); stroke(c, pts.slice(0, m + 1), 0.07, Math.max(0, 1 - Math.max(0, e - 6) / 6), 1); bolt(c, at0, kn, e - 6, { lead: 0, w: 0.09, seed: i + 5 }); contact(c, kn, mul(d, -1), e - 6, 1.6, i + 7); } });
        for (let i = 0; i < 26 && a > 0; i++) { const s = Math.floor(t / 3) + i * 11, el = Math.asin(hash(i, 1) * 0.97), az = hash(i, 2) * TAU, f = (e, z) => [C[0] + Math.cos(z) * Math.cos(e) * R, 0.05 + Math.sin(e) * R, C[2] + Math.sin(z) * Math.cos(e) * R], q0 = f(el, az), m = f(Math.min(1.5, el + 0.25 * (hash(s, 3) - 0.3)), az + 0.35), q1 = f(Math.max(0, el + 0.4 * (hash(s, 4) - 0.5)), az + 0.8); stroke(c, channel(q0, m, s, 0.2).concat(channel(m, q1, s + 1, 0.2).slice(1)), 0.026, 0.75 * a * (hash(s, 9) > 0.3 ? 1 : 0.3), 0.5); }
        if (!c.solid()) c.shell([C[0], 0, C[2]], R, R, R, Math.PI / 2, c.soft() ? INDIGO : BLUE, (c.soft() ? 0.3 : 0.2) * a, 0.05, null, 0);
      } else {
        const p = [-3.4, 0, 0], pose = act(t, [[0, EASY], [16, { raiseR: 1.4, raiseL: 1.4, spreadR: -0.3, spreadL: -0.3, lean: 0.15, headPitch: 0.3 }], [20, { raiseR: 1.5, raiseL: 1.5, spreadR: 0.5, spreadL: 0.5, lean: -0.2, headPitch: -0.2 }, 3], [60, EASY, 16]]), H = hero(c, p, 0, pose), P = [[-0.6, 0, -1.5], [1.6, 0, 1.2], [4, 0, -0.8]], up = smooth(34, 48, t); P.forEach((q, i) => { const d = i === 1; K.figure(c, 'ally', d ? add(q, [0, 0.14 * (1 - up), 0]) : q, Math.PI, d ? { tumble: -1.45 * (1 - up), raiseR: 0.9 * (1 - up) + 0.4 * up, raiseL: 0.3, spreadR: 0.4, spreadL: 0.4, lean: 0.35 * Math.sin(up * Math.PI) } : { raiseR: 0.3 + 0.4 * fade(t - 28 - i * 3, 20, 3, 12), raiseL: 0.3, spreadR: 0.2, spreadL: 0.2, lean: 0.2 - 0.25 * smooth(28 + i * 3, 36 + i * 3, t), headPitch: 0.3 - 0.4 * smooth(28, 40, t), armour: { chest: 1 } }); if (!d) suit(c, q, Math.PI, smooth(28 + i * 3, 38 + i * 3, t), t); });
        const C = P.map((q, i) => i === 1 ? [q[0], 0.3 + 0.85 * up, q[2]] : chest(q)), way = [H, ...C]; for (let i = 0; i < 3; i++) { wire(c, way[i], way[i + 1], t, { seed: i, a: smooth(6, 14, t), live: 0.2 }); [20, 38, 56, 74].forEach(b => { const e = t - b - i * 4; if (e >= 0 && e < 5) { const n = 24, k = e / 5, pts = []; for (let j = 0; j <= n; j++) { const x = j / n, g = Math.exp(-((x - k) ** 2) / 0.006), y = Math.sin((x - k) * 26) * g * 0.8; pts.push(add(lerp(way[i], way[i + 1], x), [0, y - 0.05 * dist(way[i], way[i + 1]) * Math.sin(x * Math.PI), 0])); } stroke(c, pts, 0.055, 1, 1); gleam(c, pts[Math.round(k * n)], 0.7, 0.8); } if (e >= 5) contact(c, C[i], [-1, 0.2, 0], e - 5, 0.8, i); }); }
      }
    },
  });

  window.SKETCHES = { power: 'Electrokinesis', scenes, fit: 1.6 };
  (K.parts = K.parts || {}).electrokinesis = { channel, stroke, bolt, wire, coil, contact, crawl, knot, foe, INDIGO, BLUE, ION, CORE };
}
