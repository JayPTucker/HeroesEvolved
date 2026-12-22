// Heavyweight's effect sketches (docs/heavyweight.md). Everything Heavyweight draws follows six rules, so it reads as one power:
//  1. Slate is weight, chalk is your hands and the plan, bruise is what gives way. No other colours but the world's own.
//  2. Weight lands in slabs: one square slab for each weight you carry, stacked up behind the blow, landing one after another.
//  3. The ground answers: it is pressed in, a step deeper for every slab. Tiles tip inward, a lip stands up, bruise shows in the gaps.
//  4. The plan is drawn in chalk: broad, rough strokes on the ground, and a palm print on whatever you have hold of.
//  5. Nothing moves unless a hand, a shoulder or a foot moves it. No floating rock, no rings of air, no glow at rest.
//  6. The body gets under it: hips down first, then the legs drive, then the arms finish.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, I3, PX, SKIN } = K;
  const PI = Math.PI;

  // ---------------------------------------------------------------- palette (one per power)
  const SLATE = [0.3, 0.345, 0.42], SLATE_D = [0.13, 0.155, 0.2], SLATE_L = [0.46, 0.51, 0.59];
  const CHALK = [0.96, 0.95, 0.91], CHALK_D = [0.72, 0.71, 0.68];
  const BRUISE = [0.33, 0.05, 0.3], BRUISE_L = [0.62, 0.13, 0.56];
  // the bruise in the soft and glowing passes: deep by day, and never brighter than the grass by night
  const bru = c => { const d = c.daylight > 0.7 ? 1 : 0.5; return c.glow() ? mul(BRUISE_L, d) : mul(BRUISE, 0.3 + 0.7 * d); };
  const STONE = rgb(0x7d7d80), DIRT = rgb(0x7a573a), DIRT_D = rgb(0x4d3624), WOOD = rgb(0x5b4127), LEAF = rgb(0x3f7a33), PLANK = rgb(0x9c7b4a), BRICK = rgb(0x8b8278), PATH = rgb(0x9a8152), IRON = K.IRON, DARKIRON = rgb(0x45474b);
  const SK = Object.assign({}, SKIN, {
    hero: { skin: rgb(0xb98863), hair: rgb(0x241a14), shirt: rgb(0x66727f), trim: rgb(0x8d99a6), legs: rgb(0x6b5a45), shoe: rgb(0x33291f) },
    ally: { skin: rgb(0xc79a74), hair: rgb(0x7a4a24), shirt: rgb(0x7c3f34), trim: rgb(0xd8b56a), legs: rgb(0x3a352f), shoe: rgb(0x1f1b19) },
    ally2: { skin: rgb(0x8a5d40), hair: rgb(0x17110d), shirt: rgb(0x2f6a5c), trim: rgb(0xbfd8c8), legs: rgb(0x2a2f38), shoe: rgb(0x17181c) },
    ally3: { skin: rgb(0xe0b48e), hair: rgb(0xb98a3e), shirt: rgb(0x55608f), trim: rgb(0xd5d9e8), legs: rgb(0x2b2b33), shoe: rgb(0x1a1a1f) },
    husk: { skin: rgb(0x9b8a63), hair: rgb(0x7d6e4c), shirt: rgb(0x7a6a48), trim: rgb(0x7a6a48), legs: rgb(0x5b5140), shoe: rgb(0x463e31) },
  });

  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const mixN = (a, b, k) => a + (b - a) * k;
  const chest = (p, y = 1.15) => [p[0], p[1] + y, p[2]];
  const wrap = a => Math.atan2(Math.sin(a), Math.cos(a));
  /** Smooth noise along x, 0 to 1. */
  const vn = (seed, x) => { const i = Math.floor(x), f = x - i, k = f * f * (3 - 2 * f); return hash(seed, i) * (1 - k) + hash(seed, i + 1) * k; };
  const col3 = (x, y, z) => [x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]];
  /** A turn whose up runs along y and whose front is as near xa as it can be. */
  const frameY = (y, xa) => { y = norm(y); let x = sub(xa, mul(y, dot(xa, y))); if (len(x) < 1e-3) x = Math.abs(y[1]) < 0.9 ? cross(y, UP) : sub([1, 0, 0], mul(y, y[0])); x = norm(x); return col3(x, y, cross(x, y)); };
  /** A quad with a colour and an alpha at each corner. */
  function vq(c, p, col, al) {
    c.v(p[0], col[0], al[0]); c.v(p[1], col[1], al[1]); c.v(p[2], col[2], al[2]);
    c.v(p[0], col[0], al[0]); c.v(p[2], col[2], al[2]); c.v(p[3], col[3], al[3]);
  }
  const flatq = (c, p, col, a) => c.quad(p[0], p[1], p[2], p[3], col, a[0], a[1], a[2], a[3]);
  /** A jolt for the camera: [tick, size] for each heavy thing that lands. */
  const jolt = (t, hits) => { let y = 0, x = 0; for (const [h, s] of hits) { const e = t - h; if (e < 0 || e > 14) continue; const k = s * Math.exp(-e * 0.32); y -= 0.16 * k * Math.cos(e * 1.9); x += 0.05 * k * Math.sin(e * 2.7); } return [x, y, 0]; };

  // ---------------------------------------------------------------- the body
  // Model space as in kit.js: forward +x, up +y, the right hand +z. These figures can do what lifting needs and the kit's
  // can't: drop the hips with the feet still planted (a knee: thigh and shin), turn and tip the trunk, and put a hand on a thing.
  /**
   * A figure hung from its hips, turned by W. p: fold (forward), turn (right shoulder forward), tilt (toward the right),
   * nod, look, cock (the head, on its own), aR/aL [raise, spread], onR/onL (a point the hand is on) with kR/kL (how surely),
   * footR/footL (where each sole is) or legR/legL and kneeR/kneeL; chalk (how far up the arms), strain (how far it has
   * cracked), hurt, bruise, armour. Returns where everything ended up.
   */
  function doll(c, kind, hip, W, p = {}) {
    const s = SK[kind] || SK.hero, thin = kind === 'skeleton', lw = thin ? 1 : 2, draw = c.solid();
    const tint = q => { if (p.bruise) q = mixc(q, BRUISE, 0.6 * p.bruise); return p.hurt ? mixc(q, [1, 0.25, 0.2], 0.5 * p.hurt) : q; };
    const B = mm(W, mm(rotY(p.turn || 0), mm(rotX(p.tilt || 0), rotZ(-(p.fold || 0)))));
    const H = mm(W, mm(rotY(-(p.look || 0)), mm(rotX(p.cock || 0), rotZ(-(p.nod || 0)))));
    const at = (M, o, l) => add(o, mv(M, [l[0] * PX, l[1] * PX, l[2] * PX]));
    const bx = (o, M, l, h, q) => { if (draw) c.boxM(at(M, o, l), [h[0] * PX, h[1] * PX, h[2] * PX], M, tint(q), 1); };
    const neck = at(B, hip, [0, 12, 0]), out = { hip, B, W, H, neck, top: at(H, neck, [0, 8.4, 0]), chest: at(B, hip, [0, 7, 0]), back: at(B, hip, [-3, 9, 0]), front: at(B, hip, [3, 8, 0]) };
    for (const side of [1, -1]) {
      const J = at(W, hip, [0, 0, side * 2]), R = side > 0 ? 'R' : 'L', want = p['foot' + R];
      let F = want, bend = mv(W, [1, 0, side * 0.3]);
      if (!F) {
        const q = mm(W, rotZ(p['leg' + R] || 0)), k = p['knee' + R] || 0, down = mv(q, [0, -1, 0]), ahead = mv(q, [1, 0, 0]);
        const knee = add(J, mul(add(mul(down, Math.cos(k * 0.5)), mul(ahead, Math.sin(k * 0.5))), 6 * PX));
        F = add(knee, mul(add(mul(down, Math.cos(k * 0.5)), mul(ahead, -Math.sin(k * 0.5))), 6 * PX)); bend = ahead;
      }
      let v = sub(F, J), d = len(v); const L = 6 * PX;
      if (d > 2 * L - 0.001) { v = mul(norm(v), 2 * L - 0.001); d = 2 * L - 0.001; F = add(J, v); }
      const y = norm(v), side2 = norm(sub(bend, mul(y, dot(bend, y)))), knee = add(add(J, mul(v, 0.5)), mul(side2, Math.sqrt(Math.max(0, L * L - d * d / 4))));
      const T = frameY(sub(J, knee), side2), S = frameY(sub(knee, F), side2), m1 = lerp(J, knee, 0.5), m2 = lerp(knee, F, 0.5);
      if (draw) {
        c.boxM(m1, [lw * PX, 3.25 * PX, lw * PX], T, tint(s.legs), 1); c.boxM(m2, [lw * 0.985 * PX, 3 * PX, lw * 0.985 * PX], S, tint(s.legs), 1);
        c.boxM(add(F, mv(S, [0.15 * PX, 1.1 * PX, 0])), [(lw + 0.3) * PX, 1.1 * PX, (lw + 0.2) * PX], S, tint(s.shoe), 1);
      }
      out['foot' + R] = F;
    }
    bx(hip, B, [0, 6, 0], [thin ? 1.5 : 2, 6, 4], s.shirt);
    if (!thin && !/zombie|husk/.test(kind)) { bx(hip, B, [0, 1, 0], [2.1, 0.8, 4.1], s.shoe); if (kind !== 'hero') bx(hip, B, [2.05, 9, 0], [0.15, 1, 3.5], s.trim); }
    if (p.armour && p.armour.chest) bx(hip, B, [0, 7, 0], [2.6, 5.4, 4.6], IRON);
    for (const side of [1, -1]) {
      const R = side > 0 ? 'R' : 'L', a = p['a' + R] || [0.05, 0.07], S = at(B, hip, [0, 10, side * (thin ? 5 : 6)]);
      let M = mm(B, mm(rotX(-side * a[1]), rotZ(a[0]))), dir = mv(M, [0, -1, 0]);
      const k = p['on' + R] ? (p['k' + R] == null ? 1 : p['k' + R]) : 0;
      if (k > 0) { const d2 = norm(sub(p['on' + R], S)); let q = lerp(dir, d2, k); if (len(q) < 0.05) q = d2; dir = norm(q); M = frameY(mul(dir, -1), mv(B, [1, 0, 0])); }
      bx(S, M, [0, -4, 0], [lw, 6, lw], s.skin);
      bx(S, M, [0, p.bare ? 0.4 : -0.5, 0], [lw + 0.15, p.bare ? 1.7 : 2.5, lw + 0.15], s.shirt);
      if (p.armour && p.armour.chest) bx(S, M, [0, -0.5, 0], [lw + 0.6, 2.8, lw + 0.6], IRON);
      if (p.chalk) plates(c, S, M, p.chalk, p.strain || 0, side, tint);
      out['sh' + R] = S; out['hand' + R] = at(M, S, [0, -10, 0]); out['arm' + R] = M;
    }
    const hd = (l, h, q) => bx(neck, H, l, h, q), eye = /zombie|husk/.test(kind) ? [0.05, 0.08, 0.05] : [0.12, 0.12, 0.16];
    hd([0, 4, 0], [4, 4, 4], s.skin); hd([-0.3, 7.3, 0], [4.15, 0.9, 4.15], s.hair); if (!thin && !/zombie|husk/.test(kind)) hd([-2.6, 5, 0], [1.6, 2.4, 4.12], s.hair);
    hd([4.05, 3.6, 1.8], [0.1, 0.6, 0.9], eye); hd([4.05, 3.6, -1.8], [0.1, 0.6, 0.9], eye);
    if (p.armour && p.armour.helmet) hd([0, 4.6, 0], [4.6, 4, 4.6], IRON);
    if (kind === 'skeleton' && !p.empty) { const M = out.armL, S = out.shL; bx(S, M, [0, -11, 0], [7, 0.5, 0.5], rgb(0x6b4a28)); }
    return out;
  }
  /** The chalk on an arm: a coat of it, broken into plates. The more you carry the wider the gaps open, and bruise shows in them. */
  function plates(c, S, M, cover, strain, side, tint) {
    const top = mixN(-7.6, 1.6, clamp(cover, 0, 1)), n = Math.max(2, Math.round((top + 10.2) / 1.9)), h = (top + 10.2) / n;
    if (c.solid()) {
      if (strain > 0.02) c.boxM(add(S, mv(M, [0, (top - 10.1) / 2 * PX, 0])), [2.06 * PX, (top + 10.1) / 2 * PX, 2.06 * PX], M, mixc(BRUISE, BRUISE_L, 0.25 * strain), 1);
      for (let i = 0; i < n; i++) for (const q of [1, -1]) {
        const j = i * 4 + q + (side > 0 ? 40 : 0), gap = (0.04 + 0.62 * strain) * (0.55 + 0.9 * hash(311, j)), y = -10.2 + h * (i + 0.5), cut = 0.5 * (hash(312, j) - 0.5) * (strain > 0.02 ? 1 : 0), k = 0.9 + 0.12 * hash(313, j);
        c.boxM(add(S, mv(M, [0, (y + cut * 0.5) * PX, q * (1.13 + 0.1 * strain) * PX])), [2.22 * PX, Math.max(0.2, h / 2 - gap * 0.5) * PX, (1.13 - 0.5 * gap * 0.5) * PX], M, tint([CHALK[0] * k, CHALK[1] * k, CHALK[2] * k]), 1);
      }
    } else if (c.glow() && strain > 0.45) {
      for (let i = 0; i < n; i++) { const y = -10.2 + h * i; c.glowAt(add(S, mv(M, [0, y * PX, 0])), 0.2, BRUISE_L, 0.2 * (strain - 0.45)); }
    }
  }
  const PK = ['fold', 'turn', 'tilt', 'nod', 'look', 'cock', 'sink', 'lift', 'hx', 'hz', 'legR', 'legL', 'kneeR', 'kneeL', 'air', 'spin'], PV = { aR: [0.05, 0.07], aL: [0.05, 0.07], fr: [0, 0, 0], fl: [0, 0, 0] };
  const mixPose = (a, b, k) => { const r = Object.assign({}, a, b); for (const x of PK) r[x] = mixN(a[x] || 0, b[x] || 0, k); for (const x in PV) { const p = a[x] || PV[x], q = b[x] || PV[x]; r[x] = PV[x].map((z, i) => mixN(p[i] == null ? z : p[i], q[i] == null ? z : q[i], k)); } return r; };
  const EASE = { s: k => k * k * (3 - 2 * k), o: k => 1 - (1 - k) ** 3, i: k => k * k * k, l: k => k, swing: k => k * k * (2 - k) * 0.55 + k * 0.45, snap: k => { const q = 1 - (1 - k) ** 4; return q + 0.1 * Math.sin(PI * k); } };
  /** Poses at ticks: [[tick, pose, how it gets there], ...]. */
  function keys(t, list) {
    if (t <= list[0][0]) return list[0][1];
    for (let i = 1; i < list.length; i++) if (t < list[i][0]) return mixPose(list[i - 1][1], list[i][1], EASE[list[i][2] || 's']((t - list[i - 1][0]) / (list[i][0] - list[i - 1][0])));
    return list[list.length - 1][1];
  }
  /** The same for a point. */
  const lerpKeys = (t, list) => [0, 1, 2].map(i => keysN(t, list.map(k => [k[0], k[1][i], k[2]])));
  /** The same for a plain number. */
  function keysN(t, list) { if (t <= list[0][0]) return list[0][1]; for (let i = 1; i < list.length; i++) if (t < list[i][0]) return mixN(list[i - 1][1], list[i][1], EASE[list[i][2] || 's']((t - list[i - 1][0]) / (list[i][0] - list[i - 1][0]))); return list[list.length - 1][1]; }
  /**
   * A figure standing at a point on the ground, facing yaw. fr/fl: each foot, in pixels [ahead, out, up] from where it stands;
   * the hips come down to reach them, and sink lowers them further (the knees bend). lift: off the ground, legs by angle.
   */
  function man(c, kind, at, yaw, p = {}) {
    const W0 = rotY(-yaw), W = p.spin ? mm(W0, rotZ(-p.spin)) : W0, q = Object.assign({}, p);
    const fr = p.fr || PV.fr, fl = p.fl || PV.fl, hx = p.hx || 0, hz = p.hz || 0;
    let y = 12;
    for (const [f, sd] of [[fr, 1], [fl, -1]]) if ((f[2] || 0) < 1.5) y = Math.min(y, Math.sqrt(Math.max(9, 144 - (f[0] - hx) ** 2 - (sd * (f[1] || 0) - hz) ** 2)));
    const air = p.air || 0, hip = add(at, add(mv(W0, [hx * PX, 0, hz * PX]), [0, (Math.max(3.4, y - (p.sink || 0)) + (p.lift || 0)) * PX, 0]));
    if (air < 0.5) { q.footR = add(at, mv(W0, [fr[0] * PX, (fr[2] || 0) * PX, (2 + (fr[1] || 0)) * PX])); q.footL = add(at, mv(W0, [fl[0] * PX, (fl[2] || 0) * PX, -(2 + (fl[1] || 0)) * PX])); }
    if (kind === 'hero' && q.chalk == null) q.chalk = 0.42;
    return doll(c, kind, hip, W, q);
  }
  /** A body off its feet: hung from its middle, turned any way at all. */
  const limp = (c, kind, mid, M, p = {}) => doll(c, kind, sub(mid, mv(M, [0, 5 * PX, 0])), M, p);

  // the shapes the body makes (rule 6): under it, driving, carrying, letting go
  const STAND = { aR: [0.08, 0.1], aL: [0.08, 0.1] };
  const READY = { sink: 1.6, fr: [-2.5, 2], fl: [3, 2], fold: 0.2, aR: [0.35, 0.34], aL: [0.45, 0.34], nod: 0.02 };
  const UNDER = { sink: 5.4, fr: [-2, 3.2], fl: [2.5, 3.2], fold: 0.95, aR: [0.95, 0.12], aL: [0.95, 0.12], nod: -0.15, hx: -2.2 };
  const STRAIN = { sink: 3.2, fr: [-2, 3.4], fl: [2.5, 3.4], fold: 0.55, aR: [0.6, 0.12], aL: [0.6, 0.12], nod: -0.3, hx: -1.4 };
  const DRIVE = { sink: 0.4, fr: [-3, 2.4], fl: [3, 2.4], fold: -0.16, aR: [1.7, 0.1], aL: [1.7, 0.1], nod: -0.22 };
  const OVER = { sink: 1.0, fr: [-3, 2.8], fl: [3, 2.8], fold: -0.05, aR: [2.95, 0.16], aL: [2.95, 0.16], nod: -0.12 };
  const YOKE = { sink: 1.2, fr: [-2.5, 2.4], fl: [2.5, 2.4], fold: 0.16, tilt: -0.15, aR: [2.3, 0.1], aL: [0.25, 0.4], nod: 0, cock: 0.05 };

  // ---------------------------------------------------------------- things to lift
  const cube = (c, at, h, M, q) => { if (c.solid()) c.boxM(at, h, M, q, 1); };
  const put = (at, M, l) => add(at, mv(M, l));
  /** Things: at is the middle, M the way it is turned. Each has the weights it counts for in WT. */
  const WT = { dirt: 1, stone: 1, zombie: 1, skeleton: 1, iron: 2, anvil: 2, cart: 2, log: 2, tree: 3, golem: 4, wall: 3, slab: 4, tnt: 1, boulder: 6 };
  function thing(c, kind, at, M = I3, o = {}) {
    if (!c.solid()) return;
    const b = (l, h, q, N) => c.boxM(put(at, M, l), h, N ? mm(M, N) : M, q, 1);
    if (kind === 'dirt') { b([0, 0.34, 0], [0.5, 0.16, 0.5], [0.36, 0.6, 0.24]); b([0, -0.02, 0], [0.49, 0.22, 0.49], DIRT); b([0.05, -0.36, -0.04], [0.32, 0.18, 0.34], DIRT_D); b([-0.14, -0.56, 0.1], [0.12, 0.12, 0.14], DIRT_D); return; }
    if (kind === 'stone') { b([0, 0, 0], [0.5, 0.5, 0.5], STONE); b([0.1, 0.51, -0.12], [0.24, 0.02, 0.2], mul(STONE, 1.14)); b([0.51, -0.1, 0.14], [0.02, 0.2, 0.16], mul(STONE, 0.86)); return; }
    if (kind === 'iron') { b([0, 0, 0], [0.5, 0.5, 0.5], IRON); for (const y of [-0.25, 0, 0.25]) b([0, y, 0], [0.506, 0.012, 0.506], mul(IRON, 0.72)); return; }
    if (kind === 'anvil') { b([0, -0.38, 0], [0.38, 0.12, 0.3], DARKIRON); b([0, -0.18, 0], [0.18, 0.1, 0.16], DARKIRON); b([0, 0.12, 0], [0.5, 0.2, 0.3], mul(DARKIRON, 1.1)); return; }
    if (kind === 'tnt') { b([0, 0, 0], [0.49, 0.49, 0.49], rgb(0xb8392f)); b([0, 0, 0], [0.5, 0.16, 0.5], rgb(0xe0dcd2)); if (o.lit) b([0, 0, 0], [0.505, 0.505, 0.505], [1, 1, 1]); return; }
    if (kind === 'log' || kind === 'tree') {
      const L = o.len || (kind === 'log' ? 1.5 : 2.3);
      b([0, 0, 0], [L, 0.34, 0.34], WOOD); b([-L - 0.004, 0, 0], [0.01, 0.29, 0.29], PLANK); for (const q of [-0.6, 0.1, 0.7]) b([L * q, 0, 0], [0.05, 0.35, 0.35], mul(WOOD, 0.8));
      if (kind === 'tree') { b([L + 0.35, 0, 0], [0.85, 1.12, 1.12], LEAF); b([L + 1.35, 0, 0], [0.5, 0.72, 0.72], mul(LEAF, 1.12)); b([-L - 0.2, 0, 0], [0.3, 0.52, 0.5], DIRT_D); b([-L - 0.42, 0.25, 0.2], [0.24, 0.1, 0.1], WOOD, rotZ(0.5)); b([-L - 0.45, -0.25, -0.15], [0.26, 0.09, 0.09], WOOD, rotZ(-0.5)); }
      return;
    }
    if (kind === 'cart') { b([0, -0.22, 0], [0.62, 0.06, 0.42], mul(DARKIRON, 1.3)); for (const z of [0.4, -0.4]) b([0, 0.04, z], [0.62, 0.24, 0.05], mul(DARKIRON, 1.45)); for (const x of [0.6, -0.6]) b([x, 0.04, 0], [0.05, 0.24, 0.42], mul(DARKIRON, 1.45)); for (const x of [0.36, -0.36]) for (const z of [0.36, -0.36]) b([x, -0.36, z], [0.13, 0.13, 0.05], DARKIRON); return; }
    if (kind === 'chest') { b([0, -0.1, 0], [0.43, 0.32, 0.43], rgb(0x8a5f2c)); b([0, 0.3, 0], [0.43, 0.12, 0.43], rgb(0x9c6d35)); b([0.45, 0.16, 0], [0.03, 0.1, 0.06], IRON); return; }
    if (kind === 'slab') { const n = o.n || 3, th = 0.5; for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) { const x = i - (n - 1) / 2, z = j - (n - 1) / 2, k = 0.88 + 0.16 * hash(i * 31 + 7, j * 17 + 3), low = (0.18 + 0.3 * hash(i * 5 + 1, j * 3 + 2)) * (o.low || 1); b([x, th - 0.14, z], [0.5, 0.14, 0.5], [0.36 * k, 0.6 * k, 0.24 * k]); b([x, th - 0.28 - low, z], [0.49, low, 0.49], mul(DIRT, k)); } return; }
    if (kind === 'wall') { const w = o.w || 3, h = o.h || 3; for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) { const k = 0.84 + 0.24 * hash(i * 13 + 5, j * 7 + 9); b([0, j - (h - 1) / 2, i - (w - 1) / 2], [0.32, 0.485, 0.485], mul(BRICK, k)); } b([0, 0, 0], [0.27, h / 2, w / 2], mul(BRICK, 0.6)); return; }
    if (kind === 'boulder') { const r = o.r || 1.6; for (let i = 0; i < 16; i++) { const a = hash(601, i) * TAU, y = hash(602, i) * 2 - 1, q = Math.sqrt(1 - y * y) * r * 0.55, s = r * (0.36 + 0.24 * hash(603, i)); b([Math.cos(a) * q, y * r * 0.52, Math.sin(a) * q], [s, s * 0.86, s], mul(i % 4 === 0 ? DIRT : STONE, 0.8 + 0.3 * hash(604, i)), rotY(a)); } b([0, r * 0.72, 0], [r * 0.6, r * 0.12, r * 0.55], [0.36, 0.6, 0.24]); return; }
    if (kind === 'golem') return golem(c, at, M, o);
    if (kind === 'zombie' || kind === 'skeleton' || kind === 'husk') limp(c, kind, at, M, Object.assign({ aR: [0.4, 0.3], aL: [0.6, 0.2], legR: 0.3, legL: -0.1 }, o));
  }
  /** An iron golem hung from its middle. o: aR/aL (raise), legR/legL, nod, hurt. */
  function golem(c, mid, M, o = {}) {
    if (!c.solid()) return;
    const G = o.hurt ? mixc(rgb(0xc4bdb2), [1, 0.3, 0.25], 0.5 * o.hurt) : rgb(0xc4bdb2), V = rgb(0x5f7a45), b = (N, piv, l, h, q) => c.boxM(add(put(mid, M, piv), mv(mm(M, N), l)), h, mm(M, N), q, 1);
    b(I3, [0, 0.45, 0], [0, 0, 0], [0.34, 0.38, 0.56], G); b(I3, [0, -0.08, 0], [0, 0, 0], [0.22, 0.2, 0.3], mul(G, 0.9)); b(I3, [0.35, 0.42, 0.2], [0, 0, 0], [0.012, 0.3, 0.05], V);
    const H = rotZ(-(o.nod || 0)); b(H, [0.12, 0.86, 0], [0.02, 0.28, 0], [0.25, 0.3, 0.25], G); b(H, [0.12, 0.86, 0], [0.31, 0.17, 0], [0.06, 0.12, 0.07], mul(G, 0.82)); for (const z of [0.11, -0.11]) b(H, [0.12, 0.86, 0], [0.275, 0.34, z], [0.01, 0.035, 0.05], [0.55, 0.12, 0.1]);
    for (const sd of [1, -1]) { b(mm(rotX(-sd * ((sd > 0 ? o.spR : o.spL) || 0.08)), rotZ((sd > 0 ? o.aR : o.aL) || 0)), [0, 0.68, sd * 0.68], [0, -0.75, 0], [0.18, 0.88, 0.12], mul(G, 0.94)); b(rotZ((sd > 0 ? o.legR : o.legL) || 0), [0, -0.24, sd * 0.26], [0, -0.46, 0], [0.17, 0.48, 0.17], mul(G, 0.88)); }
  }
  /** A ravager standing at a point, facing yaw. o: nod, walk, hurt, back (how far it is tipped up onto its hind legs). */
  const ravager = (c, at, yaw, o = {}) => ravagerAt(c, add(at, mv(rotY(-yaw), [-1.0, 0, 0])), mm(rotY(-yaw), rotZ(o.back || 0)), o);
  /** Where the horns' tips of that ravager are, for hands. */
  const horns = (at, yaw, o = {}) => { const W = mm(rotY(-yaw), rotZ(o.back || 0)), base = add(at, mv(rotY(-yaw), [-1.0, 0, 0])), N = mm(W, rotZ(-(o.nod || 0))); return [1, -1].map(s => add(put(base, W, [2.05, 1.42, 0]), mv(N, [0.78, 0.38, s * 0.46]))); };
  function tree(c, x, z, h = 4, s = 1) {
    if (!c.solid()) return;
    c.box([x, h / 2, z], 0.3 * s, h / 2, 0.3 * s, 0, 0, 0, WOOD, 1);
    c.box([x, h + 0.4, z], 1.3 * s, 0.75, 1.3 * s, 0, 0, 0, LEAF, 1); c.box([x, h + 1.4, z], 0.8 * s, 0.5, 0.8 * s, 0, 0, 0, mul(LEAF, 1.12), 1);
  }

  // ---------------------------------------------------------------- the ground (rule 3)
  // A scene that dents its ground leaves out the kit's and calls stageGround with the piece it will move, and terrain for that piece.
  const GRASS = (x, z) => { const k = 0.88 + 0.16 * hash(x * 31 + 7, z * 17 + 3); return [[0.36 * k, 0.6 * k, 0.24 * k], mul(DIRT, 0.86 + 0.2 * hash(x * 3 + 1, z * 5 + 2))]; };
  const TOWN = (x, z) => { const k = 0.86 + 0.24 * hash(x * 13 + 5, z * 29 + 1); return [mul(hash(x * 7 + 2, z * 11 + 4) < 0.3 ? rgb(0x8d8a84) : rgb(0x7c7a78), k), mul(DIRT, 0.9)]; };
  function stageGround(c, R, mat = GRASS, half = 24) {
    if (!c.solid()) return;
    for (let x = -half; x < half; x++) for (let z = -half; z < half; z++) if (!(x >= R[0] && x < R[1] && z >= R[2] && z < R[3])) c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], mat(x, z)[0], 1);
    // further out, in bigger pieces, so a wide window never shows where it stops
    if (half === 24) for (let x = -72; x < 72; x += 4) for (let z = -72; z < 72; z += 4) if (x < -half || x >= half || z < -half || z >= half) c.litFace([x, 0, z], [x, 0, z + 4], [x + 4, 0, z + 4], [x + 4, 0, z], mat(x, z)[0], 1);
    const [x0, x1, z0, z1] = R, Q = [[x0, z0], [x1, z0], [x1, z1], [x0, z1]], dark = mul(DIRT_D, 0.45), lo = -(R[4] || 2.6);
    c.litFace([x0, lo, z0], [x0, lo, z1], [x1, lo, z1], [x1, lo, z0], dark, 1);
    for (let i = 0; i < 4; i++) { const a = Q[i], b = Q[(i + 1) % 4]; c.litFace([a[0], 0, a[1]], [b[0], 0, b[1]], [b[0], lo, b[1]], [a[0], lo, a[1]], dark, 1); }
    for (let i = -half; i < half; i++) for (const [a, b, d, e] of [[[i, 0, -half], [i + 1, 0, -half], [i + 1, -1, -half], [i, -1, -half]], [[i + 1, 0, half], [i, 0, half], [i, -1, half], [i + 1, -1, half]], [[-half, 0, i + 1], [-half, 0, i], [-half, -1, i], [-half, -1, i + 1]], [[half, 0, i], [half, 0, i + 1], [half, -1, i + 1], [half, -1, i]]]) c.litFace(a, b, d, e, DIRT, 1);
  }
  /**
   * A dent: at [x, z], r blocks across to its lip, deep, pressed in n steps every ticks apart from t0 (one for each slab
   * that lands), and filled in again over the 14 ticks before gone.
   */
  const dent = (x, z, r, deep, t0, o = {}) => Object.assign({ x, z, r, deep, t0, n: 1, every: 1.6, lip: 0.34, gone: 1e9 }, o);
  function pressed(d, t, rr) {
    if (t <= d.t0) return 0;
    let k = 0;
    for (let i = 0; i < d.n; i++) { const e = t - d.t0 - i * d.every - rr * 1.6; if (e > 0) k += (1 - Math.exp(-e * 1.5)) * (1 + 0.35 * Math.exp(-e * 0.55) * Math.cos(e * 1.5)) / d.n; }
    return k * (1 - smooth(d.gone - 14, d.gone, t + rr * 4));
  }
  /** Where a point of the ground is and how it leans (dy/dx, dy/dz), how torn it is, and what wave runs through it. */
  function groundAt(x, z, t, dents, wave) {
    let y = 0, gx = 0, gz = 0, torn = 0, dx = 0;
    for (const d of dents) {
      const dx = x - d.x, dz = z - d.z, q = Math.hypot(dx, dz), rr = q / d.r;
      if (rr > 1.75) continue;
      const k = pressed(d, t, rr); if (k <= 0.001) continue;
      const D = d.deep * k, tk = k * Math.min(1, d.deep * 9), ux = q > 1e-3 ? dx / q : 0, uz = q > 1e-3 ? dz / q : 0;
      if (rr < 1) { const s = 1 - rr * rr; y -= D * s * (d.flat ? Math.min(1, 1.5 * s) : 1) - D * d.lip * smooth(0.6, 1, rr); const g = D * (2 * rr) / d.r * 0.95; gx += g * ux; gz += g * uz; torn = Math.max(torn, tk * (1 - 0.35 * rr)); }
      else { const s = Math.cos((rr - 1) / 0.75 * PI / 2); y += D * d.lip * s; const g = -D * d.lip * 1.1 / d.r - 0.12 * k * s; gx += g * ux; gz += g * uz; torn = Math.max(torn, 0.65 * tk * s); }
    }
    if (wave) { const w = wave(x, z, t); y += w[0]; gx += w[1]; gz += w[2]; torn = Math.max(torn, w[3] || 0); dx = w[4] || 0; }
    return { y, gx, gz, torn, dx };
  }
  /** Draws the piece R of the ground with its dents: each tile a block of its own that drops, tips and stands proud. holes: tiles taken out, [x, z, from, to, how deep]. */
  function terrain(c, t, R, dents, o = {}) {
    const mat = o.mat || GRASS, holes = o.holes || [];
    if (c.solid()) {
      for (let x = R[0]; x < R[1]; x++) for (let z = R[2]; z < R[3]; z++) {
        const [top, sideC] = mat(x, z), g = groundAt(x + 0.5, z + 0.5, t, dents, o.wave), h = holes.find(q => q[0] === x && q[1] === z && t >= q[2] && t < (q[3] || 1e9));
        if (h) { const y = -(h[4] || 0.9) * (1 - smooth((h[3] || 1e9) - 10, h[3] || 1e9, t)); c.litFace([x, y, z], [x, y, z + 1], [x + 1, y, z + 1], [x + 1, y, z], mul(DIRT_D, 0.9), 1); for (const [a, b] of [[[x, 0, z], [x + 1, 0, z]], [[x + 1, 0, z + 1], [x, 0, z + 1]], [[x, 0, z + 1], [x, 0, z]], [[x + 1, 0, z], [x + 1, 0, z + 1]]]) c.litFace(a, b, [b[0], y, b[2]], [a[0], y, a[2]], mul(DIRT, 0.8), 1); continue; }
        if (Math.abs(g.y) + g.torn < 0.004) { c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], top, 1); continue; }
        const j = g.torn, n = [-g.gx - (hash(x * 9 + 1, z * 5) - 0.5) * 0.34 * j, 1, -g.gz - (hash(x * 5 + 3, z * 9) - 0.5) * 0.34 * j], M = frameY(n, [1, 0, 0]), s = 0.5 - 0.045 * Math.min(1, j * 1.4), dy = (hash(x * 3 + 8, z * 7) - 0.5) * 0.16 * j, mid = [x + 0.5 + g.dx, g.y + dy, z + 0.5];
        c.boxM(add(mid, mv(M, [0, -0.09, 0])), [s, 0.09, s], M, top, 1); c.boxM(add(mid, mv(M, [0, -0.62, 0])), [s * 0.985, 0.45, s * 0.985], M, sideC, 1);
      }
      return;
    }
    // bruise in the gaps: a sheet of it just under the tiles, seen only where they have come apart
    for (const d of dents) { const k = pressed(d, t, 0.3) * Math.min(1, d.deep * 9), a = (c.glow() ? (c.daylight > 0.7 ? 0.1 : 0.2) : 0.95) * Math.min(1, k * 1.2) * (1 - 0.6 * smooth(10, 34, t - d.t0 - d.n * d.every)) * (d.hot == null ? 1 : d.hot); if (a > 0.01) c.disc([d.x, -d.deep * k * 0.62 - 0.06, d.z], UP, d.r * 1.25, bru(c), a, a * 0.5); }
  }
  const groundY = (p, t, dents, wave) => groundAt(p[0], p[2], t, dents, wave).y;

  // ---------------------------------------------------------------- chalk (rule 4)
  /** A chalk stroke along points on the ground (or on the plane whose normal is n): broad, rough, broken by the grain under it. */
  function stroke(c, pts, w, a, o = {}) {
    if (!c.soft() || a <= 0.003 || pts.length < 2) return;
    const n = o.n || UP, S = o.strands || 5, seed = o.seed || 3, dayA = c.daylight > 0.7 ? 1 : 0.82, col = o.col || CHALK;
    let run = 0; const at = pts.map((p, i) => { const q = pts[Math.min(pts.length - 1, i + 1)], r = pts[Math.max(0, i - 1)], d = norm(sub(q, r)), sd = norm(cross(d, n)); if (i) run += dist(p, pts[i - 1]); return { p: add(p, mul(n, 0.045)), sd, run }; });
    for (let s = 0; s < S; s++) {
      const u0 = (s / S * 2 - 1) * w, u1 = ((s + 1) / S * 2 - 1) * w, edge = 1 - 0.45 * Math.abs((s + 0.5) / S * 2 - 1);
      const f = q => { const g = vn(seed + s * 7, q.run * 7) * 0.7 + vn(seed + s * 13, q.run * 19) * 0.5; return a * dayA * edge * clamp(g * 1.35 - 0.12, 0, 1) * (o.ends === false ? 1 : smooth(0, 0.18, q.run) * smooth(0, 0.18, run - q.run + 0.02)); };
      for (let i = 0; i + 1 < at.length; i++) { const A = at[i], B = at[i + 1]; flatq(c, [add(A.p, mul(A.sd, u0)), add(B.p, mul(B.sd, u0)), add(B.p, mul(B.sd, u1)), add(A.p, mul(A.sd, u1))], col, [f(A), f(B), f(B), f(A)]); }
    }
  }
  const lineOf = (a, b) => { const n = Math.max(2, Math.ceil(dist(a, b) * 5)); return Array.from({ length: n + 1 }, (_, i) => lerp(a, b, i / n)); };
  /** A chalk ring drawn round a spot, k of the way round (drawn by hand: it overlaps itself a little). */
  function chalkRing(c, at, r, k, a, o = {}) {
    if (k <= 0.02) return;
    const n = Math.max(10, Math.ceil(r * 26 * k)), a0 = o.from || 0.6; const pts = [];
    for (let i = 0; i <= n; i++) { const q = i / n * k * 1.06, th = a0 + q * TAU; pts.push([at[0] + Math.cos(th) * r * (1 + 0.012 * Math.sin(q * 17)), at[1], at[2] + Math.sin(th) * r * (1 + 0.012 * Math.sin(q * 17))]); }
    stroke(c, pts, o.w || 0.13, a, o);
  }
  /** Two chalk strokes crossed on the spot where something is going to land. */
  function cross2(c, at, s, k, a, o = {}) {
    stroke(c, lineOf(add(at, [-s, 0, -s]), add(at, [-s + 2 * s * clamp(k * 2, 0, 1), 0, -s + 2 * s * clamp(k * 2, 0, 1)])), o.w || 0.14, k > 0 ? a : 0, o);
    if (k > 0.5) stroke(c, lineOf(add(at, [s, 0, -s]), add(at, [s - 2 * s * clamp(k * 2 - 1, 0, 1), 0, -s + 2 * s * clamp(k * 2 - 1, 0, 1)])), o.w || 0.14, a, Object.assign({ seed: 9 }, o));
  }
  /** A chalk palm print on a surface: at, its normal, which way the fingers point. What you have hold of is yours. */
  function palm(c, at, n, up, s, a, col = CHALK) {
    if (!c.soft() || a <= 0.003) return;
    n = norm(n); const u = norm(sub(up, mul(n, dot(up, n)))), r = norm(cross(u, n)), P = (x, y) => add(at, add(mul(n, 0.03), add(mul(r, x * s), mul(u, y * s)))), q = (x0, y0, x1, y1, w0, w1, al) => { const d = norm([y1 - y0, x0 - x1, 0]); flatq(c, [P(x0 - d[0] * w0, y0 - d[1] * w0), P(x1 - d[0] * w1, y1 - d[1] * w1), P(x1 + d[0] * w1, y1 + d[1] * w1), P(x0 + d[0] * w0, y0 + d[1] * w0)], col, [al, al * 0.85, al * 0.85, al]); };
    q(0, -0.5, 0, 0.12, 0.34, 0.4, a * 0.92);
    for (const [x, l, sp] of [[-0.31, 0.62, -0.1], [-0.11, 0.78, -0.03], [0.1, 0.76, 0.04], [0.31, 0.58, 0.12]]) q(x, 0.17, x + sp, 0.17 + l, 0.085, 0.075, a);
    q(0.36, -0.28, 0.72, 0.12, 0.1, 0.08, a);
  }
  /** Chalk knocked into the air: a low ragged crown that opens out from a spot, and hangs. */
  function crown(c, at, r, h, t0, t, o = {}) {
    const e = t - t0, life = o.life || 26;
    if (!c.soft() || e < 0 || e > life) return;
    const n = Math.max(20, Math.ceil(r * 14)), col = o.col || mixc(CHALK_D, DIRT, o.earth == null ? 0.25 : o.earth), seed = o.seed || 5, dir = o.dir, day = c.daylight > 0.7 ? 1 : 0.62;
    for (let sh = 0; sh < 3; sh++) {
      const d = e - sh * 1.4; if (d < 0) continue;
      const R = r * (0.35 + (1.0 - 0.2 * sh) * easeOut(d / (life * 0.55))), hh = h * (1 - 0.16 * sh) * Math.min(1, d / 3.2) * (1 - 0.55 * smooth(5, life, d)), al = (o.a || 0.6) * [1, 0.7, 0.5][sh] * smooth(0, 1.2, d) * (1 - smooth(life * 0.3, life, d));
      const G = i => { const th = i / n * TAU, w = 0.45 + 0.55 * vn(seed + sh, i * 0.9 % n) + 0.35 * vn(seed + 9 + sh, (i % n) * 2.3), k = dir ? clamp(0.25 + 0.75 * (Math.cos(th) * dir[0] + Math.sin(th) * dir[2]) + 0.35, 0, 1.2) : 1; return { d: [Math.cos(th), 0, Math.sin(th)], w, k }; };
      for (let i = 0; i < n; i++) {
        const A = G(i), B = G(i + 1), P = (q, y) => { const R2 = R * (dir ? 0.5 + 0.5 * q.k : 1); return add(at, [q.d[0] * R2 * (1 + 0.22 * y), 0.02 + hh * q.w * y * Math.min(1.1, q.k), q.d[2] * R2 * (1 + 0.22 * y)]); };
        const shade = [mul(col, 0.86 * day), mul(col, 1.02 * day), mul(col, 1.1 * day)];
        for (const [y0, y1, a0, a1, s] of [[0, 0.45, 0.75, 1, 0], [0.45, 1, 1, 0, 1]]) flatq(c, [P(A, y0), P(B, y0), P(B, y1), P(A, y1)], shade[s], [al * a0 * A.k, al * a0 * B.k, al * a1 * B.k, al * a1 * A.k]);
      }
    }
  }
  /** A soft puff of chalk (three or four overlapping, so it has a shape). */
  function puff(c, at, r, a, seed = 1, col = CHALK_D) {
    if (!c.soft() || a <= 0.003) return;
    const day = c.daylight > 0.7 ? 1 : 0.65; col = mul(col, day);
    for (let i = 0; i < 5; i++) { const g = hash(seed, i) * TAU, q = 0.5 * r * hash(seed, i + 9); c.glowAt(add(at, [Math.cos(g) * q, (hash(seed, i + 20) - 0.4) * r * 0.6, Math.sin(g) * q]), r * (0.6 + 0.4 * hash(seed, i + 30)), col, a * 0.55); }
  }
  /** Chips and clods thrown off a struck spot. */
  function clods(c, at, n, t0, t, o = {}) {
    if (!c.solid()) return;
    const e = t - t0; if (e < 0 || e > (o.life || 34)) return;
    for (let i = 0; i < n; i++) {
      const g = hash(o.seed || 71, i) * TAU, sp = (o.out || 0.16) * (0.35 + hash(o.seed || 71, i + 40)), vy = (o.up || 0.32) * (0.5 + 0.7 * hash(o.seed || 71, i + 80)), s = (o.size || 0.09) * (0.5 + hash(o.seed || 71, i + 120)), d = o.dir ? mul(o.dir, sp * 1.6) : [0, 0, 0];
      const T = (vy + Math.sqrt(vy * vy + 0.092 * Math.max(0, at[1]))) / 0.046, q = Math.min(e, T), y = Math.max(s, at[1] + vy * q - 0.023 * q * q);
      const p = [at[0] + (Math.cos(g) * sp + d[0]) * q, y, at[2] + (Math.sin(g) * sp + d[2]) * q];
      c.box(p, s, s, s, i + q * 0.3, q * 0.24 * (i % 2 ? 1 : -1), 0, (o.cols || [DIRT, DIRT_D, STONE])[i % (o.cols || [1, 1, 1]).length], 1);
    }
  }

  // ---------------------------------------------------------------- weight made visible (rule 2)
  /** One slab: a square of slate across axis, chalk at its edges. s: half its width, th: half its thickness. */
  function slab(c, at, axis, s, th, a, o = {}) {
    if (c.solid() || a <= 0.003) return;
    const n = norm(axis), M = frameY(n, o.x || (Math.abs(n[1]) > 0.8 ? [1, 0, 0] : cross(UP, n))), P = (x, y, z) => add(at, mv(M, [x, y, z]));
    if (c.soft()) {
      const day = c.daylight > 0.7, F = [[[-1, 1, -1], [1, 1, -1], [1, 1, 1], [-1, 1, 1]], [[-1, -1, -1], [-1, -1, 1], [1, -1, 1], [1, -1, -1]], [[1, -1, -1], [1, 1, -1], [1, 1, 1], [1, -1, 1]], [[-1, -1, -1], [-1, 1, -1], [-1, 1, 1], [-1, -1, 1]], [[-1, -1, 1], [-1, 1, 1], [1, 1, 1], [1, -1, 1]], [[-1, -1, -1], [1, -1, -1], [1, 1, -1], [-1, 1, -1]]];
      const q = 0.97 * a, away = f => dot(mv(M, f), sub(c.camera(), at)) <= 0, N = [[0, 1, 0], [0, -1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]], sd = Math.round(s * 100);
      F.forEach((f, i) => { if (away(N[i])) return; const col = mixc(day ? [0.17, 0.195, 0.24] : [0.21, 0.24, 0.3], SLATE_L, [0.3, 0.02, 0.16, 0.24, 0.3, 0.08][i] * (day ? 0.6 : 0.9)); flatq(c, f.map(v => P(v[0] * s, v[1] * th, v[2] * s)), col, [q, q, q, q]); });
      // scuffs and a rubbed chalk edge, on whichever face can be seen
      const y = away([0, 1, 0]) ? -1.04 : 1.04, w = Math.min(0.09, s * 0.16);
      for (let i = 0; i < 4; i++) { const r = [[1, 0], [0, 1], [-1, 0], [0, -1]][i], e = [-r[1], r[0]], V = (u, v) => P(r[0] * u + e[0] * v, y * th, r[1] * u + e[1] * v), n = 5; for (let j = 0; j < n; j++) { const v0 = mixN(-s, s, j / n), v1 = mixN(-s, s, (j + 1) / n), k0 = 0.35 + 0.65 * hash(sd + i * 9, j), k1 = 0.35 + 0.65 * hash(sd + i * 9, j + 1), W = w * (0.6 + 0.8 * hash(sd + i * 7, j)); flatq(c, [V(s, v0), V(s, v1), V(s - W, v1 * 0.97), V(s - W, v0 * 0.97)], CHALK, [0.9 * a * k0, 0.9 * a * k1, 0.1 * a, 0.1 * a]); } }
      for (let i = 0; i < 5; i++) { const x = (hash(sd + 31, i) - 0.5) * 1.3 * s, z = (hash(sd + 32, i) - 0.5) * 1.3 * s, l = s * (0.16 + 0.24 * hash(sd + 33, i)), W = s * 0.035; flatq(c, [P(x - l, y * 1.02 * th, z - l * 0.5 - W), P(x + l, y * 1.02 * th, z + l * 0.5 - W), P(x + l, y * 1.02 * th, z + l * 0.5 + W), P(x - l, y * 1.02 * th, z - l * 0.5 + W)], CHALK, [0, 0.22 * a, 0.22 * a, 0]); }
    }
  }
  /**
   * The stack: n slabs run up behind a blow at at, along dir, and land one after another from t0, each every ticks after the
   * last, pressing what is under them a step further each time. Then they break up into chalk.
   */
  function stack(c, at, dir, n, t0, t, o = {}) {
    if (c.solid() || n <= 0) return;
    const every = o.every || 1.6, th = o.th || 0.09, s0 = o.s || 0.5, gap = o.gap || th * (Math.abs(norm(dir)[1]) > 0.8 ? 2.05 : 2.35), from = o.from || 1.5, run = o.run || 4.5, end = t0 + (n - 1) * every, hold = o.hold || (norm(dir)[1] < -0.8 ? 2.5 : 6);
    dir = norm(dir);
    for (let i = 0; i < n; i++) {
      const L = t0 + i * every, e = t - L; if (e < -run) continue;
      const home = th + gap * i, off = e < 0 ? from * (1 + 0.16 * i) * (1 - (1 + e / run) ** 2.2) : 0, push = Math.max(0, ...Array.from({ length: n - i - 1 }, (_, j) => fade(t - L - (j + 1) * every, 3, 0.2, 2.6))) * 0.05;
      const br = smooth(end + hold, end + hold + 6, t), a = smooth(-run, -run * 0.35, e) * (1 - br) * (o.a || 1);
      slab(c, add(at, mul(dir, -(home + off) + push)), dir, s0 * (1 + 0.05 * i) * (1 + 0.35 * br) * (1 + 0.1 * fade(e, 3, 0.2, 2.6)), th * (1 - 0.55 * br), a, o);
    }
    // the chalk each one shakes off as it lands, thrown out flat across the blow
    if (c.soft()) for (let i = 0; i < n; i++) { const e = t - t0 - i * every; if (e < 0 || e > 9) continue; const b = basis(dir), m = 14, r0 = s0 * 1.0, r1 = s0 * (1.05 + 1.5 * easeOut(e / 9)), al = 0.5 * (1 - e / 9), col = mul(CHALK, c.daylight > 0.7 ? 1 : 0.8), ctr = add(at, mul(dir, -th - gap * i)); for (let j = 0; j < m; j++) { const g = (j + 0.5 * hash(81 + i, j)) / m * TAU, w = 0.12 + 0.16 * hash(82 + i, j), k = 0.6 + 0.6 * hash(83 + i, j); flatq(c, [on(ctr, b, g - w, r0), on(ctr, b, g + w, r0), on(ctr, b, g + w * 0.6, r0 + (r1 - r0) * k), on(ctr, b, g - w * 0.6, r0 + (r1 - r0) * k)], col, [al, al, 0, 0]); } }
  }
  /** What a struck body shows: a bruise spreading on the side it was hit, chalk knocked off it, and the print of what hit it. */
  function smack(c, at, dir, t0, t, size = 1) {
    const e = t - t0; if (e < 0 || e > 14 || c.solid()) return;
    dir = norm(dir); const near = add(at, mul(dir, -0.22));
    if (c.soft()) { c.disc(near, dir, 0.55 * size * (0.6 + 0.4 * easeOut(e / 4)), bru(c), 0.75 * (1 - e / 14), 0); }
    if (c.glow()) c.glowAt(at, 0.8 * size, BRUISE_L, (c.daylight > 0.7 ? 0.16 : 0.12) * Math.max(0, 1 - e / 7));
    puff(c, add(at, mul(dir, -0.1 + 0.05 * e)), 0.5 * size + 0.05 * e, 0.4 * (1 - e / 14), Math.round(t0 * 3) + 2);
  }
  /** The mark a heavy foot leaves: a square of slate pressed flat, chalk squeezed out from under it. */
  function footfall(c, p, w, t0, t) {
    const e = t - t0; if (e < 0 || e > 16 || w <= 0) return;
    if (!c.solid()) slab(c, add(p, [0, 0.05 - 0.02 * Math.min(1, e), 0]), UP, 0.2 + 0.05 * w, 0.02, 0.75 * (1 - e / 16));
    crown(c, p, 0.3 + 0.13 * w, 0.12 + 0.05 * w, t0, t, { life: 13, a: 0.34 + 0.05 * w, seed: Math.round(t0) });
  }

  // ---------------------------------------------------------------- walking under a weight
  /**
   * A walk from a, along dir, of n steps each L long and D ticks, from t0. The body surges over each planted foot and settles;
   * the heavier (w) the more it rolls and sinks. at(t): the ground point, feet and lean as a pose, and every footfall.
   */
  function trudge(a, dir, n, L, D, t0, w = 2) {
    dir = norm(dir); const sd = [-dir[2], 0, dir[0]], falls = [];
    for (let i = 0; i < n; i++) falls.push([t0 + (i + 1) * D, add(add(a, mul(dir, (i + (i === n - 1 ? 1 : 1.5)) * L)), mul(sd, (i % 2 ? -1 : 1) * 0.16)), i % 2 ? -1 : 1]);
    const at = t => {
      const q = clamp((t - t0) / D, 0, n), i = Math.min(n - 1, Math.floor(q)), k = q - i, go = smooth(0.1, 0.92, k), s = (i + go) * L, sw = i % 2 ? -1 : 1, moving = t > t0 && t < t0 + n * D;
      const plant = i === 0 ? 0 : (i + 0.5) * L, from = i <= 1 ? 0 : (i - 0.5) * L, to = i === n - 1 ? n * L : (i + 1.5) * L, sx = mixN(from, to, smooth(0.08, 0.8, k)), up = moving ? 2.6 * Math.sin(PI * clamp((k - 0.05) / 0.78, 0, 1)) : 0;
      const pf = [(plant - s) / PX, 0.6 + 0.25 * w, 0], sf = [(sx - s) / PX, 0.6 + 0.25 * w, up], beat = moving ? fade(k * D, D, 0.5, D * 0.6) : 0;
      return { p: add(a, mul(dir, s)), k, i, feet: sw > 0 ? { fr: sf, fl: pf } : { fr: pf, fl: sf }, tilt: moving ? -sw * (0.03 + 0.022 * w) * Math.sin(PI * k) : 0, sink: 0.3 * w * beat, hz: moving ? -sw * (0.4 + 0.3 * w) * Math.sin(PI * k) : 0 };
    };
    return { at, falls, end: add(a, mul(dir, n * L)), t1: t0 + n * D, yaw: Math.atan2(dir[2], dir[0]) };
  }
  const walkPose = (base, q) => Object.assign({}, base, q.feet, { tilt: (base.tilt || 0) + q.tilt, sink: (base.sink || 0) + q.sink, hz: (base.hz || 0) + q.hz });
  /** An ordinary run, for the light moments and for foes. */
  const jog = (s, k = 1) => { const f = Math.sin(s * 2.1); return { air: 1, legR: 0.85 * k * f, legL: -0.85 * k * f, kneeR: 0.5 * k * Math.max(0, -f), kneeL: 0.5 * k * Math.max(0, f), aR: [-0.7 * k * f, 0.12], aL: [0.7 * k * f, 0.12], fold: 0.16 * k, lift: 0.35 * Math.abs(f) * k }; };

  // ---------------------------------------------------------------- foes, flight and walls
  /** Something thrown from a to b between two ticks, h blocks above the straight line at its highest. */
  const arc = (a, b, h, t0, t1) => t => { const k = clamp((t - t0) / (t1 - t0), 0, 1), p = lerp(a, b, k); return [p[0], p[1] + 4 * h * k * (1 - k), p[2]]; };
  /** A zombie (or another) standing its ground until something in o.hits [tick, dir, push, lift, falls] knocks it. */
  function foe(c, at, yaw, t, o = {}) {
    let p = at, spin = 0, hurt = 0, down = 0, roll = 0;
    for (const [h, dir, push = 1, lift = 0, falls = true] of o.hits || []) {
      if (t < h) continue;
      const T = o.over || 11 + 5 * lift, k = clamp((t - h) / T, 0, 1), way = dot(norm(dir), fwd(yaw)) < 0 ? -1 : 1;
      p = add(p, add(mul(norm([dir[0], 0, dir[2]]), push * easeOut(k)), [0, 4 * lift * k * (1 - k), 0])); hurt = Math.max(hurt, fade(t - h, 8, 0.4, 6));
      if (falls) { spin = way * (o.turns || 1.5) * smooth(0, 0.8, k); down = smooth(0.4, 1, k); }
    }
    const sw = (o.swings || []).reduce((m, x) => Math.max(m, t < x ? smooth(x - 8, x - 1, t) : 1 - smooth(x, x + 5, t)), 0), dn = (o.swings || []).reduce((m, x) => Math.max(m, fade(t - x, 7, 1, 5)), 0), w = o.walk ? 0.5 * Math.sin(t * 0.55 + (o.seed || 0)) : 0;
    const q = Object.assign({ aR: [1.45 + 1.0 * sw - 0.7 * dn - 0.8 * down, 0.05 + 0.5 * down], aL: [1.38 + 0.9 * sw - 0.6 * dn - 0.5 * down, 0.05 + 0.6 * down], fold: 0.25 * dn - 0.1 * sw, hurt, armour: o.armour }, o.pose || {});
    const kind = o.kind || 'zombie'; if (kind === 'skeleton' && !o.pose) { q.aL = [1.5 * (1 - down), 0.1]; q.aR = [1.35 * (1 - down), 0.05]; }
    if (Math.abs(spin) < 0.02) { if (o.walk) return man(c, kind, p, yaw, Object.assign({ air: 1, legR: w, legL: -w }, q)); return man(c, kind, p, yaw, q); }
    const lay = Math.min(1, Math.abs(spin) / 1.5), mid = [p[0], p[1] + mixN(0.98, 0.16, lay), p[2]];
    return limp(c, kind, mid, mm(rotY(-yaw), rotZ(-spin)), Object.assign({ legR: 0.15 * (1 - down) + 0.1, legL: -0.12, kneeL: 0.3 }, q));
  }
  /** Something let go at p0 with velocity v: where it is e ticks on, and that it comes to rest h above the ground. */
  function fall(p0, v, e, h = 0.25, g = 0.046) {
    const T = (v[1] + Math.sqrt(v[1] * v[1] + 2 * g * Math.max(0, p0[1] - h))) / g;
    if (e < T) return [[p0[0] + v[0] * e, p0[1] + v[1] * e - g * e * e / 2, p0[2] + v[2] * e], e, 0];
    const vb = (g * T - v[1]) * 0.28, T2 = 2 * vb / g, q = Math.min(e - T, T2), s = 0.45, x = v[0] * (T + s * (e - T < T2 ? q : T2 + 4 * (1 - Math.exp(-(e - T - T2) * 0.2)))), z = v[2] * (T + s * (e - T < T2 ? q : T2 + 4 * (1 - Math.exp(-(e - T - T2) * 0.2))));
    return [[p0[0] + x, h + Math.max(0, vb * q - g * q * q / 2), p0[2] + z], T + 0.6 * Math.min(e - T, T2 + 6), smooth(0, T2 + 4, e - T)];
  }
  /**
   * A wall that can be gone through: w long (along z) and h high, th thick, its near face at x. gone(x, y, z) is the tick that
   * block breaks, or nothing; what breaks flies along dir and lies where it lands.
   */
  function wall(c, x, z0, w, h, th, t, gone, o = {}) {
    if (!c.solid()) return;
    const col = o.col || BRICK, dir = o.dir || [1, 0, 0], sp = o.speed || 0.26;
    for (let k = 0; k < th; k++) for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) {
      if (o.hole && o.hole(i, j)) continue;
      const id = k * 400 + i * 20 + j, at = [x + k + 0.5, j + 0.5, z0 + i + 0.5], q = mul(typeof col === 'function' ? col(i, j) : col, 0.84 + 0.24 * hash(i * 13 + 5 + k, j * 7 + 9)), T = gone ? gone(at[0], at[1], at[2]) : null;
      if (T == null || t < T) { const sh = o.shake ? o.shake(t, at) : 0; c.boxM(add(at, [sh, 0, 0]), [0.5, 0.5, 0.5], I3, q, 1); c.boxM(add(at, [sh, 0, 0]), [0.504, 0.02, 0.504], I3, mul(q, 0.7), 1); continue; }
      for (let m = 0; m < 3; m++) {
        const s = [0.33, 0.24, 0.17][m], R = (n) => hash(id + 17 * m, n) - 0.5, v = add(mul(dir, sp * (0.55 + 0.9 * hash(id, m + 3))), [0.1 * R(1), 0.12 + 0.2 * hash(id, m + 7) + 0.03 * j, (at[2] - (o.mid == null ? at[2] : o.mid)) * 0.03 + 0.14 * R(2)]);
        const [p, a, rest] = fall(add(at, [0.2 * R(4), 0.25 * R(5), 0.25 * R(6)]), v, t - T, s * 0.98);
        const tw = (1 - rest) * a * 0.22; c.box(p, s, s, s, i + m + a * 0.12, Math.round(tw * 0) + tw, tw * 0.6, q, 1);
      }
    }
  }
  /** A shadow on the ground under something heavy that is coming down: it darkens and closes as it nears. */
  function shade(c, p, r, a) { if (c.soft()) c.disc([p[0], 0.03, p[2]], UP, r, [0.02, 0.02, 0.035], 0.7 * a, 0); }

  const scenes = [];
  const scene = s => scenes.push(s);
  const NO = { ground: false };

  //# carrying
  // ---------------------------------------------------------------- having hold of something
  const DRY = { solid: () => false, soft: () => false, glow: () => false };
  /** Where a body in this pose would be, without drawing it: a load is placed on it first, then the hands go to the load. */
  const bones = (kind, at, yaw, p) => man(DRY, kind, at, yaw, p);
  /** Between two ways of being turned. */
  const mixM = (A, B, k) => { const v = (M, a) => mv(M, a); return frameY(lerp(v(A, UP), v(B, UP), k), lerp(v(A, [1, 0, 0]), v(B, [1, 0, 0]), k)); };
  const bez = (a, m, b, k) => { const u = 1 - k; return add(add(mul(a, u * u), mul(m, 2 * u * k)), mul(b, k * k)); };
  const BODY = /zombie|skeleton|husk/;
  /** Where a load sits on a body b: on a shoulder (side 1 right, -1 left), or overhead (side 0). Its middle, its turn, and where the hands go. */
  function seat(b, kind, side = -1) {
    const B = b.B, S = side > 0 ? b.shR : b.shL, up = (o, l) => add(o, mv(B, l));
    if (!side) {
      const top = lerp(b.shR, b.shL, 0.5), hz = { golem: 0.36, slab: 0.5, boulder: 1.0, wall: 0.32, tree: 0.34, log: 0.34, cart: 0.42 }[kind] || (BODY.test(kind) ? 0.14 : 0.5), at = add(top, [0, 0.62 + hz, 0]);
      const M = kind === 'golem' || BODY.test(kind) ? frameY(mv(b.W, [0, 0, -1]), [0, 1, 0]) : kind === 'log' || kind === 'tree' ? b.W : b.W, w = kind === 'golem' || BODY.test(kind) ? 0.4 : 0.42;
      return { at, M, R: add(at, mv(b.W, [0, -hz, w])), L: add(at, mv(b.W, [0, -hz, -w])) };
    }
    if (BODY.test(kind)) { const at = up(S, [-0.12, 0.27, side * 0.06]), M = frameY(mv(B, [-1, -0.42, 0]), mv(B, [-0.42, -1, 0])), g = up(S, [0.34, 0.3, side * 0.06]); return { at, M, R: g, L: g }; }
    if (kind === 'golem') { const at = up(S, [-0.05, 0.56, side * 0.28]), M = frameY(mv(B, [-1, 0.06, 0]), mv(B, [0, -1, 0])), g = up(S, [0.3, 0.3, side * 0.2]); return { at, M, R: g, L: g }; }
    if (kind === 'log' || kind === 'tree') { const at = up(S, [0.15, 0.46, side * 0.26]), g = up(S, [0.36, 0.34, side * 0.26]); return { at, M: B, R: g, L: g }; }
    const h = kind === 'cart' ? 0.42 : kind === 'dirt' ? 0.55 : 0.5, at = up(S, [0, 0.11 + h, side * 0.36]), g = add(at, mv(B, [0.28, -0.1, side * 0.5]));
    return { at, M: B, R: g, L: g };
  }
  /** A pose for each way of holding something, leaning away from it. */
  const YOKE_L = { sink: 1.2, fr: [-2.5, 2.4], fl: [2.5, 2.4], fold: 0.12, tilt: 0.14, aL: [2.3, 0.1], aR: [0.2, 0.42], cock: -0.04 };
  const HELD = { over: OVER, left: YOKE_L, right: YOKE };
  const POSE_L = kind => (BODY.test(kind) ? { fold: 0.2, tilt: 0.08 } : kind === 'golem' ? { fold: 0.24, tilt: 0.2, sink: 2.2 } : {});
  /** Someone with something on them: draws both, hands on it. side as in seat; keep: leave this arm to the pose. */
  function carry(c, who, at, yaw, p, kind, side = -1, o = {}) {
    const b = bones(who, at, yaw, p), S = seat(b, kind, side), q = Object.assign({}, p);
    if (side >= 0 && o.keep !== 'R') q.onR = S.R; if (side <= 0 && o.keep !== 'L') q.onL = S.L;
    const r = man(c, who, at, yaw, q);
    if (kind) { thing(c, kind, S.at, S.M, o.look || {}); if (o.palm !== 0 && !side) { palm(c, add(S.R, [0, -0.02, 0]), [0, -1, 0], mv(b.W, [1, 0, 0]), 0.2, 0.6); } }
    r.load = S; return r;
  }
  /**
   * Picking something up off the ground: hands on it at t0, a pull that hardly shifts it, then it comes up all at once and
   * is home at t0 + 15. G: where its middle lies; M0: how it is turned; side as in seat. Returns { r, load, up }.
   */
  function pickup(c, who, at, yaw, t, t0, kind, G, M0, side = -1, o = {}) {
    const hold = Object.assign({}, side ? (side < 0 ? YOKE_L : YOKE) : OVER, side ? POSE_L(kind) : {}, o.hold || {}), k = o.k || {}, st = o.strain || 5, T = t0 + st;
    const pose = keys(t, [[t0 - 16, o.start || STAND], [t0 - 9, READY], [t0 - 1, Object.assign({}, UNDER, o.under || {}), 'o'], [t0 + 1, UNDER], [T, Object.assign({}, STRAIN, o.under || {}, { fold: 0.62 }), 's'], [T + 5, DRIVE, 'o'], [T + 11, hold, 's'], [T + 20, hold]]);
    const b = bones(who, at, yaw, pose), S = seat(b, kind, side), q = Object.assign({}, pose), f = mv(b.W, [1, 0, 0]);
    const up = smooth(T - 1, T + 9, t), nudge = 0.07 * smooth(t0, T, t) + 0.012 * Math.sin(t * 2.6) * (t > t0 && t < T ? 1 : 0), via = add(add(at, mul(f, 0.78)), [0, 1.75, 0]);
    const L = { at: add(up <= 0 ? G : bez(G, via, S.at, up), [0, (1 - up) * nudge, 0]), M: mixM(M0, S.M, smooth(0.15, 0.95, up)) };
    if (t >= t0 - 5) {
      const w = o.w || 0.5, side3 = mv(b.W, [0, 0, 1]), low = mixN(o.low == null ? -0.2 : o.low, -0.1, up), kk = smooth(t0 - 5, t0, t);
      q.onR = lerp(add(L.at, add(mul(side3, w), [0, low, 0])), side >= 0 ? S.R : add(L.at, mul(side3, w)), side >= 0 ? up : 0); q.onL = lerp(add(L.at, add(mul(side3, -w), [0, low, 0])), S.L, side <= 0 ? up : 0);
      q.kR = side >= 0 ? kk : kk * (1 - smooth(T + 5, T + 10, t)); q.kL = side <= 0 ? kk : kk * (1 - smooth(T + 5, T + 10, t));
    }
    q.strain = (o.strainFrom || 0) + ((o.strainTo == null ? 0.3 : o.strainTo) - (o.strainFrom || 0)) * smooth(t0 + 1, T + 6, t); q.chalk = o.chalk;
    const r = man(c, who, at, yaw, Object.assign(q, o.more || {})); if (o.wait && t < t0) o.wait(); else thing(c, kind, L.at, L.M, o.look || {});
    r.load = L; r.up = up; return r;
  }
  /** Something thrown, tumbling: at p, turned about the axis across its flight. */
  const tumbling = (M, dir, a) => { const f = norm([dir[0], 0, dir[2]]), y = Math.atan2(f[2], f[0]); return mm(mm(rotY(-y), mm(rotZ(-a), rotY(y))), M); };
  //# end carrying

  //# weigh
  scene({
    id: 'weigh', name: 'What you lift, you weigh', kind: 'The rule the whole power is made of', length: 76, night: false, ground: false,
    cam: { target: [0.9, 1.25, -0.3], yaw: -PI / 2 + 0.62, pitch: 0.2, dist: 6.6 },
    options: [{ key: 'w', label: 'Holding', values: [[0, 'Nothing'], [1, 'A zombie'], [2, 'An anvil'], [4, 'An iron golem']], start: 2 }],
    about: 'The same punch, four ways. Whatever you have hold of counts as part of you, so its weight is in the blow. Each weight comes down the arm as a slab of slate, and they land one behind another: thud, thud, thud. The ground under your own feet gives a little too.',
    beats: [[0, 'Set, with the load on the shoulder'], [18, 'The hips turn away: the blow starts at the back foot'], [30, 'It lands. Every weight you hold runs down the arm and lands behind it'], [40, 'The zombie goes as far as you weigh'], [62, 'Still holding it']],
    build: ['One slab per weight in the stack, 1.6 ticks apart; the hit is one hit, and the slabs are its drawing.', 'Knockback and the dent under the hit foe grow with the weights held.'],
    stage(c) { this.staged = true; this.scenery(c); },
    scenery(c) { stageGround(c, [-5, 13, -4, 4]); tree(c, -6, -7, 4); tree(c, 11, -8, 5, 1.2); tree(c, 3, -11, 4.4); },
    follow(t) { return jolt(t, [[31, 0.25 + 0.35 * this.opt.w]]); },
    draw(c, t) {
      if (!this.staged) this.scenery(c); // the plan page plays this at its top without its stage
      const w = this.opt.w, T = 30, kind = [null, 'zombie', 'anvil', null, 'golem'][w], end = T + (w - 1) * 1.6, far = [1.6, 3.4, 5, 0, 8.4][w], land = T + 11 + 5 * (0.3 + 0.24 * w);
      const D = [dent(-1.5, 0, 0.9 + 0.22 * w, 0.05 + 0.06 * w, T, { n: Math.max(1, w), lip: 0.5 }), dent(0.5 + far * 0.92, 0, 0.8 + 0.34 * w, 0.1 + 0.13 * w, land - 3)];
      terrain(c, t, [-5, 13, -4, 4], w ? D : []);
      const y0 = groundY([-1.7, 0, 0], t, w ? D : []), hold = kind ? Object.assign({}, YOKE_L, POSE_L(kind)) : READY, breathe = 0.02 * Math.sin(t * 0.13);
      const wind = Object.assign({}, hold, { turn: -0.85, fold: hold.fold + 0.05, sink: 3.4, hx: -2.4, fr: [-4, 2.4], fl: [3.4, 2.4], aR: [-0.75, 0.32], look: 0.1 });
      const hit = Object.assign({}, hold, { turn: 0.72, fold: 0.34, sink: 2.4, hx: 2.6, fr: [-5.5, 2.4, 0.6], fl: [5, 2.2], aR: [1.42, -0.3], look: 0 });
      const p = keys(t, [[0, hold], [14, hold], [25, wind, 'o'], [27.5, wind], [T, hit, 'i'], [T + 5 + w, Object.assign({}, hit, { fold: 0.4, turn: 0.85 }), 'o'], [T + 20 + w, hold], [80, hold]]);
      const q = Object.assign({}, p, { fold: p.fold + breathe, strain: [0, 0.14, 0.3, 0, 0.75][w] }), at = [-1.7, y0, 0];
      const r = kind ? carry(c, 'hero', at, 0, q, kind, -1, { look: kind === 'golem' ? { aR: 1.35, aL: 1.6, legR: 0.7, legL: 0.5, nod: 0.3 } : { aR: [2.1, 0.1], aL: [1.8, 0.1], legR: 0.95, legL: 0.75 } }) : man(c, 'hero', at, 0, Object.assign(q, { aL: p.aL }));
      foe(c, [-0.02, 0, 0], PI, t, { hits: [[T, [1, 0, 0], far, w ? 0.3 + 0.24 * w : 0.1, w > 0]], turns: 1.5 });
      const fist = [-0.42, 1.12, 0.06];
      stack(c, fist, [1, 0, 0], w, T, t, { s: 0.46, th: 0.085, from: 1.0, x: [0, 1, 0] });
      smack(c, [-0.2, 1.12, 0], [1, 0, 0], T, t, 0.8 + 0.2 * w);
      if (w) { crown(c, [0.5 + far * 0.92, 0, 0], 0.7 + 0.35 * w, 0.4 + 0.22 * w, land - 3, t, { seed: 4 }); clods(c, [0.5 + far * 0.92, 0.1, 0], 4 + 4 * w, land - 3, t); crown(c, [-1.5, 0, 0], 0.7 + 0.2 * w, 0.18 + 0.05 * w, T, t, { life: 16, a: 0.35, seed: 8 }); }
    },
  });
  //# end weigh

  //# load
  scene({
    id: 'load', name: 'The load, and a body that grows', kind: 'The resource on the body', length: 128, night: false, ground: false,
    camFor: o => ({ target: [0.1, o.lv >= 30 ? 1.7 : 1.25, 0], yaw: -PI / 2 - 0.5, pitch: 0.16, dist: o.lv >= 30 ? 7.6 : 6 }),
    options: [{ key: 'lv', label: 'Level', values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']], start: 1 }],
    about: 'There is no bar. What you have hold of is the gauge. Chalk coats your hands, and every weight cracks it into plates with a bruise showing between them, so anyone can see how much you are holding. With Levels the chalk climbs your arms and you hold more: one thing on the shoulder, then one on each, then both hands overhead, and at 30 the ground itself dips wherever you stand.',
    beats: [[0, 'Empty hands: chalk, and nothing else'], [16, 'Hips under it first'], [22, 'It comes up all at once'], [36, 'The chalk cracks. Weight shows between the plates'], [60, 'A slow, rolling step. Every footfall presses in'], [108, 'Settled under it, breathing']],
    build: ['Weights held go to every client that can see the player; the cracks are worked out from them.', 'Hold 2 at Level 1, 4 at 10, 6 at 20, 8 at 30. A small ring in the top-left row counts them too.'],
    stage(c) { stageGround(c, [-4, 7, -4, 4]); tree(c, -5, -7, 4); tree(c, 7, -8, 5, 1.2); tree(c, 1, -10, 4.6); },
    draw(c, t) {
      const lv = this.opt.lv, big = lv >= 30 ? 3 : lv >= 20 ? 2 : lv >= 10 ? 1 : 0, kind = ['stone', 'anvil', 'golem', 'boulder'][big], w = [1, 2, 4, 8][big], side = big >= 2 ? 0 : -1, cover = [0.3, 0.52, 0.86, 1][big];
      const W = trudge([-1.3, 0, 0], [1, 0, 0], 3, 0.72 - 0.05 * big, 15 + big, 58, 0.6 + 0.35 * big), q = W.at(t), T0 = 17, D = [];
      for (const [f, p] of W.falls) D.push(dent(p[0], p[2], 0.5 + 0.2 * w ** 0.7, 0.035 + 0.035 * w, f, { lip: 0.5, hot: 0.7 }));
      D.push(dent(-1.3, 0, 0.7 + 0.24 * w ** 0.7, 0.04 + 0.035 * w, 27, { hot: 0.6 }));
      if (big === 3) D.push(dent(q.p[0], 0, 2.1, 0.16 * smooth(28, 40, t), -50, { hot: 0.35 }));
      terrain(c, t, [-4, 7, -4, 4], D);
      const gy = groundY(q.p, t, D), at = add(q.p, [0, gy, 0]), hz = { stone: 0.5, anvil: 0.5, golem: 0.36, boulder: 1.25 }[kind], reach = { stone: 0.95, anvil: 0.92, golem: 0.95, boulder: 1.75 }[kind];
      const early = big === 1 && t < 34 ? thing(c, 'stone', [-1.12, 0.5, 1.05], rotY(0.3)) : 0, G = [-1.3 + reach, hz + (kind === 'golem' ? 0.05 : 0), 0], M0 = kind === 'golem' ? frameY([0, 0, -1], [0, 1, 0]) : I3, look = kind === 'golem' ? { aR: -0.25, aL: 0.2, legR: 0.1, legL: -0.15 } : { r: 1.3 }, strain = [0.16, 0.34, 0.62, 1][big];
      let r;
      if (big === 1 && t >= 34) {
        // the other shoulder is free: one hand, down and up, for a second thing
        const dip = { sink: 6, fold: 0.5, tilt: 0.5, fr: [-3, 3], fl: [3, 3], aL: [2.3, 0.1], aR: [0.5, 0.5], nod: 0.3 }, both = Object.assign({}, YOKE_L, { tilt: 0.02, aR: [2.3, 0.1], fold: 0.16, sink: 1.8 });
        const p = t < 58 ? keys(t, [[34, YOKE_L], [40, dip], [42, dip], [47, Object.assign({}, both, { sink: 0.5, tilt: -0.12 }), 'o'], [53, both]]) : walkPose(both, q), b = bones('hero', at, 0, p), S = seat(b, 'stone', 1), k = smooth(41.5, 48, t), G2 = [-1.12, 0.5, 1.05], sp = bez(G2, [-0.6, 2.2, 1.5], S.at, k);
        p.onR = lerp(add(sp, [0.1, -0.1, -0.5]), S.R, k); p.kR = smooth(37, 41, t); r = carry(c, 'hero', at, 0, Object.assign(p, { chalk: cover, strain: mixN(strain * 0.6, strain + 0.12, k) }), kind, -1); thing(c, 'stone', sp, mixM(rotY(0.3), S.M, k)); r.load = S;
      } else if (t < 50) r = pickup(c, 'hero', at, 0, t, T0, kind, G, M0, side, { chalk: cover, strain: 5 + big, strainTo: strain, look, w: big === 3 ? 0.8 : 0.5, low: big === 3 ? -0.9 : -0.2, more: big === 1 ? {} : {} });
      else { const base = Object.assign({}, side ? YOKE_L : OVER, side ? {} : { sink: 1 + 0.6 * big }), p = walkPose(base, q); p.fold += 0.02 * Math.sin(t * 0.14); r = carry(c, 'hero', at, 0, Object.assign(p, { chalk: cover, strain }), kind, side, { look }); }
      for (const [f, p] of W.falls) footfall(c, add(p, [0, groundY(p, t, D), 0]), 0.8 + 0.5 * big, f, t);
      crown(c, [-1.3, 0, 0], 0.7 + 0.2 * w ** 0.7, 0.2 + 0.08 * big, 27, t, { life: 16, a: 0.4 });
      if (big === 3 && t > 40) for (let i = 0; i < 5; i++) { const g = (t * 0.03 + hash(41, i)) % 1, k = i / 5 * TAU; puff(c, add(r.load.at, [Math.cos(k) * 0.9, -0.9 - 1.6 * g, Math.sin(k) * 0.9]), 0.16 + 0.16 * g, 0.28 * Math.sin(PI * g), i + 3); }
    },
  });
  //# end load

  //# more
  // ---------------------------------------------------------------- held foes, friends, and things on their way
  const flail = (t, k = 1) => ({ aR: [2.0 + 0.5 * k * Math.sin(t * 0.9), 0.25], aL: [1.7 - 0.5 * k * Math.sin(t * 0.8 + 1), 0.3], legR: 0.95 + 0.4 * k * Math.sin(t * 1.05), legL: 0.7 - 0.4 * k * Math.sin(t * 1.05), kneeR: 0.3, kneeL: 0.4, nod: 0.3 * k * Math.sin(t * 0.5) });
  /** The slabs that ride behind something thrown, before they land. */
  function riders(c, p, dir, n, a, s = 0.42) { if (c.solid() || a <= 0.01) return; const d = norm(dir); for (let i = 0; i < n; i++) slab(c, add(p, mul(d, -0.55 - 0.3 * i)), d, s * (1 + 0.04 * i), 0.07, a * (1 - 0.08 * i), {}); }
  /** The moment of letting go: every plate of chalk shakes off the arms at once. */
  function lighten(c, r, t0, t) { const e = t - t0; if (e < 0 || e > 16 || !r) return; for (const [S, H, i] of [[r.shR, r.handR, 0], [r.shL, r.handL, 1]]) for (let j = 0; j < 3; j++) puff(c, add(lerp(S, H, 0.3 + 0.35 * j), [0, -0.05 * e * (0.4 + 0.3 * j), 0]), 0.14 + 0.03 * e, 0.5 * (1 - e / 16), i * 7 + j); }
  function bow(c, at, dir, draw) {
    if (!c.solid()) return; const d = norm(dir), M = frameY(sub(UP, mul(d, d[1])), d), w = rgb(0x7a5230);
    c.boxM(at, [0.03, 0.2, 0.03], M, w, 1); for (const s of [1, -1]) { c.boxM(add(at, mv(M, [-0.06, s * 0.3, 0])), [0.03, 0.14, 0.03], mm(M, rotZ(s * 0.45)), w, 1); c.boxM(add(at, mv(M, [-0.13 - 0.16 * draw, s * 0.2, 0])), [0.008, 0.22, 0.008], mm(M, rotZ(-s * (0.02 + 0.75 * draw))), [0.8, 0.8, 0.78], 1); }
  }
  /** An arrow whose head is at p, pointing along dir. */
  function shaft(c, p, dir, a = 1) { if (!c.solid() || a <= 0) return; const M = frameY(Math.abs(dir[1]) > 0.9 ? [1, 0, 0] : UP, norm(dir)); c.boxM(add(p, mv(M, [-0.34, 0, 0])), [0.32, 0.018, 0.018], M, rgb(0x8a6a42), 1); c.boxM(add(p, mv(M, [-0.02, 0, 0])), [0.05, 0.035, 0.035], M, rgb(0xb8b8b8), 1); c.boxM(add(p, mv(M, [-0.62, 0, 0])), [0.07, 0.05, 0.012], M, [0.92, 0.92, 0.9], 1); c.boxM(add(p, mv(M, [-0.62, 0, 0])), [0.07, 0.012, 0.05], M, [0.92, 0.92, 0.9], 1); }
  const feet0 = P => add(P, [0, 1.05, 0]);
  //# end more

  //# takehold
  scene({
    id: 'takehold', name: 'Take Hold', kind: 'Core move, Level 1', length: 92, night: false, ground: false,
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap: a foe'], ['hold', 'Hold: a tree'], ['air', 'In the air: a friend'], ['ride', 'Sneaking: a friend'], ['arm', 'After a dodge: the arm']] }],
    camFor: o => ({ tap: { target: [0.4, 1.25, 0], yaw: -PI / 2 - 0.42, pitch: 0.2, dist: 6.4 }, hold: { target: [0.6, 1.9, 0], yaw: -PI / 2 + 0.35, pitch: 0.12, dist: 8.2 }, air: { target: [0.6, 1.9, 0], yaw: -PI / 2 - 0.4, pitch: 0.12, dist: 7.6 }, ride: { target: [1.2, 1.5, 0], yaw: -PI / 2 + 0.4, pitch: 0.16, dist: 8 }, arm: { target: [0.3, 1.1, 0], yaw: -PI / 2 - 0.3, pitch: 0.24, dist: 6 } })[o.v],
    about: 'Both hands on it, hips under it, up onto the shoulder. The longer you pull, the bigger the thing that comes: a foe at a tap, a whole tree by the roots if you hold. It works on whatever is coming down, too. Friends climb on instead, and can fight from up there.',
    beats: [[0, '']],
    beatsFor: o => ({
      tap: [[0, 'A zombie walks into reach'], [16, 'Hands on it, hips under it'], [22, 'Onto the shoulder. It kicks, and it stays'], [44, 'The next one arrives'], [52, 'Turn, and it meets the first one\'s boots']],
      hold: [[0, 'Arms round the trunk'], [16, 'Keep pulling: the ground comes up before the tree does'], [31, 'The roots let go all at once'], [46, 'Three weights on one shoulder'], [66, 'And walk']],
      air: [[0, 'A friend, falling'], [14, 'Down, then up to meet them'], [27, 'Caught'], [38, 'You take the landing: it goes through you into the ground'], [58, 'Set down on their feet, not a scratch']],
      ride: [[0, 'Crouch by a friend'], [12, 'They step up onto your shoulders'], [30, 'You walk, they shoot'], [46, 'Your legs, their eyes'], [80, 'They hop off with Sneak whenever they like']],
      arm: [[0, 'It swings'], [15, 'Slip under the arm'], [24, 'And keep it: that arm is yours for two seconds'], [46, 'Its friend swings, and it goes where you put it'], [62, 'Give it back']],
    })[o.v],
    build: ['A foe held is on `Captives`; bosses are never held (see the rules for bosses).', 'A held player loses half a second of it with every Jump press, two seconds at the most.', 'Trees come up by the tree-felling walk; what a player built does not come up.'],
    stage(c, o) { const R = { tap: [-4, 6, -4, 4], hold: [-5, 7, -4, 4], air: [-4, 6, -4, 4], ride: [0, 0, 0, 0], arm: [0, 0, 0, 0] }[o.v]; stageGround(c, R); tree(c, -6, -7, 4); tree(c, 6, -9, 5, 1.2); tree(c, 0, -11, 4.6); tree(c, 11, -5, 4); if (o.v === 'ride') tree(c, 9, -12, 5); },
    follow(t, o) { return ({ tap: jolt(t, [[53, 0.5]]), hold: jolt(t, [[31, 0.7]]), air: jolt(t, [[38, 0.8]]), ride: [1.6 * smooth(28, 84, t), 0, 0], arm: jolt(t, [[63, 0.4]]) })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    tap(c, t) {
      const T0 = 17, D = [dent(-0.9, 0, 1.1, 0.07, 26, { lip: 0.5 })];
      terrain(c, t, [-4, 6, -4, 4], D);
      const w = Math.min(1, t / 14), zx = mixN(2.6, 0.02, w), at = [-0.9, groundY([-0.9, 0, 0], t, D), 0], yaw = t < 44 ? 0 : t < 50 ? 0.75 * smooth(44, 50, t) : 0.75 - 1.5 * EASE.snap(clamp((t - 50) / 5, 0, 1)) + 0.75 * smooth(60, 76, t);
      const r = pickup(c, 'hero', at, yaw, t, T0, 'zombie', [0.02, 1.0, 0], rotY(-PI), -1, { strain: 2, w: 0.27, low: -0.1, under: { sink: 4.4, fold: 0.6 }, strainTo: 0.18, look: Object.assign({ hurt: 0 }, up => 0, t < T0 + 2 ? { aR: [1.45, 0.05], aL: [1.38, 0.05], legR: 0, legL: 0 } : flail(t, 1)), wait: () => foe(c, [zx, 0, 0], PI, t, { walk: t < 14 }), more: { nod: t > 44 ? -0.1 : undefined } });
      const hit = 53, z2 = mixN(4.6, 0.75, smooth(22, 48, t));
      foe(c, [z2, 0, 0.05], PI, t, { walk: t < 48, seed: 2, hits: [[hit, [0.55, 0, -1], 3.4, 0.4]] });
      smack(c, [0.55, 1.2, 0.05], [0.5, 0, -1], hit, t, 1); stack(c, [0.62, 1.25, 0.3], [0.45, 0, -1], 1, hit, t, { s: 0.42, th: 0.085, from: 0.9 });
      crown(c, [2.6, 0, -3.1], 0.8, 0.3, hit + 10, t); crown(c, [-0.9, 0, 0], 0.8, 0.2, 26, t, { life: 16, a: 0.4 });
    },
    hold(c, t) {
      const T0 = 14, st = 16, T = T0 + st, W = trudge([-1.15, 0, 0], [0.45, 0, 0.9], 2, 0.7, 16, 58, 1.5), yaw = W.yaw * smooth(42, 58, t), q = W.at(t), D = [dent(0, 0, 1.3, 0.55, T, { lip: 0.6 }), dent(-1.15, 0, 1, 0.09, T + 6, { lip: 0.4 })];
      for (const [f, p] of W.falls) D.push(dent(p[0], p[2], 0.8, 0.07, f, { lip: 0.5, hot: 0.7 }));
      const swell = (x, z, s) => { const k = smooth(T0, T, s) * (1 - smooth(T, T + 2, s)), d = Math.hypot(x, z), h = 0.42 * k * Math.exp(-d * d / 1.7); return [h, -h * x * 1.1, -h * z * 1.1, k * Math.exp(-d * d / 2.6)]; };
      terrain(c, t, [-5, 7, -4, 4], D, { wave: swell });
      if (!c.solid()) { const k = smooth(T0, T, t) * (1 - smooth(T, T + 14, t)); if (k > 0) c.disc([0, 0.02 + 0.2 * k, 0], UP, 1.5, bru(c), (c.glow() ? 0.2 : 0.7) * k, 0); }
      const at = add(q.p, [0, groundY(q.p, t, D), 0]), sway = 0.035 * Math.sin(t * 0.9) * smooth(T0, T, t);
      let r;
      if (t < 58) r = pickup(c, 'hero', at, yaw, t, T0, 'tree', [0.02, 2.32, 0], mm(rotZ(PI / 2 + sway), I3), -1, { strain: st, w: 0.36, low: -1.62, strainTo: 0.5, under: { sink: 4.6, fold: 0.42, hx: -1 }, hold: { fold: 0.18, tilt: 0.2, sink: 2 } });
      else r = carry(c, 'hero', at, yaw, Object.assign(walkPose(Object.assign({}, YOKE_L, { fold: 0.18, tilt: 0.2, sink: 2 }), q), { strain: 0.5 }), 'tree', -1);
      clods(c, [0, 0.3, 0], 16, T, t, { out: 0.13, up: 0.36 }); crown(c, [0, 0, 0], 1.5, 0.8, T, t, { earth: 0.6 });
      if (t > T && t < T + 34) clods(c, [0.2, 1.6, -0.4], 6, T + 8, t, { out: 0.05, up: 0.02, size: 0.07, seed: 90 });
      for (const [f, p] of W.falls) footfall(c, add(p, [0, groundY(p, t, D), 0]), 1.6, f, t);
    },
    air(c, t) {
      const C = 27, L = 38, D = [dent(1.5, 0, 1.7, 0.3, L, { n: 2, lip: 0.45 })];
      terrain(c, t, [-4, 6, -4, 4], D);
      const up = arc([-1.7, 0, 0], [1.5, 0, 0], 2.5, 15, L), p = t < 15 ? [-1.7, 0, 0] : t < L ? up(t) : [1.5, groundY([1.5, 0, 0], t, D), 0];
      const pose = keys(t, [[0, STAND], [8, Object.assign({}, READY, { nod: -0.4 })], [13, { sink: 6, fold: 0.9, fr: [-3, 2], fl: [3, 2], aR: [-1.1, 0.2], aL: [-1.1, 0.2], nod: -0.9 }], [16, { air: 1, fold: -0.1, legR: -0.5, legL: 0.1, kneeR: 0.4, aR: [2.5, 0.2], aL: [2.5, 0.2], nod: -0.6 }, 'o'], [C, { air: 1, fold: 0.05, legR: 0.5, legL: -0.2, kneeR: 0.9, kneeL: 0.5, aR: [1.5, 0.1], aL: [1.5, 0.1], nod: -0.1 }], [L - 1, { air: 1, fold: 0, legR: 0.35, legL: 0.1, aR: [1.2, 0.1], aL: [1.2, 0.1] }], [L + 3, { sink: 6.4, fold: 0.3, fr: [-3, 3], fl: [4, 3], aR: [1.0, 0.1], aL: [1.0, 0.1], nod: 0.15 }, 'o'], [L + 16, { sink: 1, fold: -0.05, fr: [-2, 2], fl: [2, 2], aR: [1.1, 0.1], aL: [1.1, 0.1] }], [60, { sink: 2, fold: 0.35, fr: [-2, 2], fl: [3, 2], aR: [0.9, 0.1], aL: [0.9, 0.1] }], [72, STAND]]);
      const b = bones('hero', p, 0, pose), cradle = add(b.chest, mv(b.B, [0.5, -0.02, 0])), CM = frameY(mv(b.W, [0.1, 0.12, -1]), mv(b.W, [0, 1, 0.1])), down = smooth(58, 68, t);
      let fm, FM;
      if (t < C) { const k = C - t; fm = add(add(up(C), [0.55, 1.2, 0]), [0.02 * k, 0.34 * k, 0]); FM = mm(rotX(0.9 + 0.05 * k), mm(rotZ(1.2 - 0.08 * k), rotX(-1.2))); }
      else { const k = smooth(C, C + 3, t); fm = lerp(lerp(add(up(C), [0.55, 1.2, 0]), cradle, k), [2.75, 1.0 + groundY([2.75, 0, 0], t, D), 0], down); FM = down > 0 ? mixM(CM, rotY(PI), down) : mixM(mm(rotX(0.9), mm(rotZ(1.2), rotX(-1.2))), CM, k); }
      const held = t >= C - 3 && t < 66, kk = smooth(C - 3, C, t) * (1 - smooth(60, 66, t));
      man(c, 'hero', p, 0, Object.assign({}, pose, held ? { onR: add(fm, [-0.02, -0.12, 0.3]), onL: add(fm, [-0.02, -0.12, -0.3]), kR: kk, kL: kk } : {}, { strain: 0.2 * kk }));
      if (t < 70) limp(c, 'ally', fm, FM, t < C ? { aR: [2.4 + 0.5 * Math.sin(t), 0.6], aL: [2.0 - 0.5 * Math.sin(t * 1.1), 0.7], legR: 0.5 * Math.sin(t * 0.9), legL: -0.5 * Math.sin(t * 0.9), kneeR: 0.4, kneeL: 0.4 } : { aR: [0.6 * (1 - down), 0.1], aL: [mixN(2.2, 0.1, down), 0.3 * (1 - down) + 0.07], legR: 1.0 * (1 - down), legL: 0.8 * (1 - down), kneeR: 1.0 * (1 - down), kneeL: 0.9 * (1 - down), nod: 0.35 * (1 - down) });
      else man(c, 'ally', [2.75, groundY([2.75, 0, 0], t, D), 0], PI, { aR: [0.1 + 1.2 * smooth(72, 80, t), 0.1], aL: [0.08, 0.1], nod: 0.15 * fade(t - 74, 12, 4, 6) });
      stack(c, [1.5, 0.34, 0], [0, -1, 0], 2, L, t, { s: 0.62, th: 0.07, from: 1.4 });
      crown(c, [1.5, 0, 0], 1.6, 0.6, L, t); clods(c, [1.5, 0.1, 0], 12, L, t, { out: 0.17, up: 0.22 });
    },
    ride(c, t) {
      const x = 0, W = trudge([x, 0, 0], [1, 0, 0], 4, 0.72, 12, 32, 0.5), q = W.at(t), up = smooth(11, 24, t), crouch = keys(t, [[0, STAND], [8, { sink: 7.4, fold: 0.5, fr: [-4, 1.5], fl: [4, 1.5], aR: [0.6, 0.35], aL: [0.6, 0.35], nod: -0.1 }], [18, { sink: 7.4, fold: 0.4, fr: [-4, 1.5], fl: [4, 1.5], aR: [1.6, 0.3], aL: [1.6, 0.3] }], [30, { sink: 0.6, fold: 0.06, fr: [-2, 2], fl: [2, 2], aR: [1.9, 0.05], aL: [1.9, 0.05] }]]);
      const pose = t < 32 ? crouch : walkPose({ sink: 0.6, fold: 0.06, fr: [-2, 2], fl: [2, 2], aR: [1.9, 0.05], aL: [1.9, 0.05] }, q), b = bones('hero', q.p, 0, pose), shots = [44, 58, 72], S = shots.find(s => t < s + 4) || 99, dr = smooth(S - 10, S - 1, t) * (t < S ? 1 : 0);
      const seatH = add(b.neck, mv(b.B, [-0.12, 0.13, 0])), sideP = [x - 0.1, 0.7, 1.15], hip = bez(sideP, [x - 0.5, 1.9, 0.6], seatH, up);
      const legs = up < 0.98 ? { legR: 0.9 * up + 0.7 * Math.sin(PI * up), legL: 1.2 * up, kneeR: 0.9 * up, kneeL: 1.2 * up } : { legR: 1.3, legL: 1.3, kneeR: 1.35, kneeL: 1.35 };
      const F = Object.assign({ fold: 0.1 * up + 0.35 * Math.sin(PI * up), aL: [mixN(0.1, 1.5, smooth(30, 36, t)), 0.02], aR: [mixN(0.1, 1.35, smooth(30, 36, t)), 0.05], turn: -0.35 * smooth(30, 36, t), look: 0 }, legs);
      const f = t < 9 ? man(c, 'ally', [x - 0.1, 0, 1.15], -0.4 * smooth(0, 8, t), STAND) : doll(c, 'ally', hip, rotY(0.4 * (1 - up)), F);
      man(c, 'hero', q.p, 0, Object.assign({}, pose, t > 26 ? { onR: add(f.footR || seatH, [0, 0.12, 0.02]), onL: add(f.footL || seatH, [0, 0.12, -0.02]) } : {}, { strain: 0.14 * smooth(24, 30, t) }));
      if (t > 28) bow(c, add(f.handL, [0.1, 0, 0]), [1, -0.08, 0], dr);
      const foes = [[8.6, 0.3], [7.4, -1.1], [9.4, 1.4]];
      foes.forEach(([fx, fz], i) => { const T = shots[i] + 4, w = fx - 0.028 * Math.min(t, T); foe(c, [w, 0, fz], PI, t, { walk: t < T, seed: i * 2, hits: [[T, [1, 0, 0], 1.3, 0.12]] }); if (t >= shots[i] && t < T + 6) { const from = add(f.handL, [0.4, 0, 0]), to = [w - 0.1, 1.35, fz], k = clamp((t - shots[i]) / 4, 0, 1); if (k < 1) shaft(c, lerp(from, to, k), sub(to, from)); } if (t < shots[i] && t > shots[i] - 10 && t > 32) shaft(c, add(f.handL, [0.42 - 0.34 * dr, 0, 0.02]), [1, -0.08, 0]); smack(c, [w, 1.3, fz], [1, 0, 0], T, t, 0.6); });
      for (const [g, p] of W.falls) footfall(c, p, 0.8, g, t);
    },
    arm(c, t) {
      const HX = keysN(t, [[0, -1.0], [14, -1.0], [21, 0.62], [46, 0.62], [52, 0.5], [60, 0.55]]), HZ = keysN(t, [[0, 0], [14, 0], [18, 0.75], [21, 0.62], [46, 0.55], [60, 0.45]]), HY = keysN(t, [[0, 0], [15, 0], [22, -PI * 1.12], [46, -PI * 1.12], [53, -PI * 0.5 - 1.2], [90, -PI * 0.5 - 1.2]]);
      const sw = 15, zp = [0.15, 0, 0], held = smooth(21, 25, t) * (1 - smooth(62, 63, t)), zyaw = PI + (HY + PI * 1.12) * smooth(46, 53, t);
      const zpose = keys(t, [[0, { aR: [1.45, 0.05], aL: [1.38, 0.05] }], [9, { aR: [2.7, 0.1], aL: [1.2, 0.2], fold: -0.15, turn: -0.4 }], [sw, { aR: [1.0, -0.1], aL: [0.9, 0.2], fold: 0.45, turn: 0.5 }, 'i'], [22, { aR: [0.6, 0.2], aL: [0.9, 0.3], fold: 0.5, turn: 0.4 }], [29, { aR: [-1.5, 0.45], aL: [1.1, 0.4], fold: 1.0, turn: 0.35, sink: 3.4, fr: [-3, 1], fl: [3, 1], nod: -0.5 }, 'o'], [62, { aR: [-1.5, 0.45], aL: [1.1, 0.4], fold: 1.0, turn: 0.35, sink: 3.4, fr: [-3, 1], fl: [3, 1], nod: -0.5 }]]);
      const zb = bones('zombie', zp, zyaw, zpose), out = 63;
      const pose = keys(t, [[0, READY], [13, READY], [17, { sink: 6.6, fold: 0.95, tilt: 0.4, fr: [-4, 2], fl: [5, 2], aR: [0.8, 0.3], aL: [0.9, 0.2], nod: -0.5 }, 'o'], [22, { sink: 3.5, fold: 0.45, turn: 0.3, fr: [-3, 2], fl: [3, 2], aR: [1.2, 0.1], aL: [1.2, 0.1] }], [30, { sink: 1.4, fold: 0.14, turn: 0.2, fr: [-3, 2.4], fl: [3, 2.4], aR: [1.1, 0.1], aL: [1.2, 0.1] }], [55, { sink: 2, fold: 0.2, fr: [-3, 2.4], fl: [3, 2.4], aR: [1.1, 0.1], aL: [1.2, 0.1] }], [60, { sink: 4.4, fold: 0.1, hx: -3, fr: [-4, 2], fl: [4, 2], aR: [0.9, 0.1], aL: [0.9, 0.1] }], [out, { sink: 1.6, fold: 0.5, hx: 3, fr: [-6, 2], fl: [5, 2], aR: [1.55, 0.06], aL: [1.55, 0.06] }, 'i'], [80, READY]]);
      man(c, 'hero', [HX, 0, HZ], HY, Object.assign({}, pose, held > 0 ? { onR: zb.handR, onL: add(zb.shR, [0, 0.1, 0]), kR: held, kL: held } : {}, { strain: 0.14 * held }));
      const away = fwd(HY), z2 = [mixN(-3.4, -1.05, smooth(22, 46, t)), 0, mixN(-1.4, -0.5, smooth(22, 46, t))], y2 = yawTo(z2, zp);
      if (t < out) { man(c, 'zombie', zp, zyaw, Object.assign({}, zpose, { hurt: fade(t - 52, 9, 0.4, 7) })); } else foe(c, zp, zyaw, t, { hits: [[out, away, 2.6, 0.25]] });
      foe(c, z2, y2, t, { kind: 'husk', walk: t < 46, swings: [52], hits: [[out + 3, away, 2.8, 0.3]] });
      smack(c, [-0.25, 1.1, -0.1], [1, 0, 0.3], 52, t, 0.8); smack(c, add(zp, [0, 1.1, 0]), away, out, t, 1); stack(c, add(zp, [0, 1.05, 0]), away, 1, out, t, { s: 0.44, th: 0.085, from: 0.8 });
      if (!c.solid()) puff(c, [0, 0.1, 0.5], 0.4, 0.4 * fade(t - 16, 12, 1, 9), 4);
    },
  });
  //# end takehold

  //# beasts
  /** A ravager turned any way at all, hung from where it stands. */
  function ravagerAt(c, base, W, o = {}) {
    if (!c.solid()) return;
    const G = mixc(rgb(0x5a5450), [1, 0.3, 0.25], 0.5 * (o.hurt || 0)), b = (N, piv, l, h, q) => c.boxM(add(put(base, W, piv), mv(mm(W, N), l)), h, mm(W, N), q, 1), w = o.walk || 0;
    b(I3, [1.0, 1.35, 0], [0, 0, 0], [1.05, 0.52, 0.5], G); b(I3, [0.9, 1.5, 0], [0, 0, 0], [0.55, 0.5, 0.53], mul(G, 0.8)); b(I3, [0.9, 1.75, 0], [0, 0, 0], [0.5, 0.28, 0.4], rgb(0x4a2f2a));
    for (const [x, z, s] of [[1.75, 0.34, 1], [1.75, -0.34, -1], [0.2, 0.34, -1], [0.2, -0.34, 1]]) b(rotZ(w * s), [x, 1.0, z], [0, -0.5, 0], [0.2, 0.52, 0.2], mul(G, 0.85));
    const N = rotZ(-(o.nod || 0)); b(N, [2.05, 1.42, 0], [0.42, -0.02, 0], [0.46, 0.5, 0.42], mul(G, 1.12)); b(N, [2.05, 1.42, 0], [0.92, -0.05, 0], [0.08, 0.14, 0.14], mul(G, 0.7)); b(N, [2.05, 1.42, 0], [0.55, -0.5, 0], [0.36, 0.08, 0.36], mul(G, 0.7));
    for (const z of [0.46, -0.46]) { b(mm(N, rotZ(0.35)), [2.05, 1.42, 0], [0.55, 0.3, z], [0.34, 0.09, 0.09], rgb(0xb8b2a4)); b(N, [2.05, 1.42, 0], [0.885, 0.12, z * 0.55], [0.01, 0.05, 0.06], [0.7, 0.15, 0.1]); }
  }
  function ghast(c, at, yaw, o = {}) {
    if (!c.solid()) return; const W = mm(rotY(-yaw), rotX(o.roll || 0)), q = mixc([0.93, 0.93, 0.93], [1, 0.4, 0.35], 0.5 * (o.hurt || 0)), b = (l, h, k) => c.boxM(put(at, W, l), h, W, k, 1);
    b([0, 0, 0], [1, 1, 1], q); for (const z of [0.42, -0.42]) b([1.0, 0.2, z], [0.01, o.open ? 0.16 : 0.05, 0.2], o.open ? [0.7, 0.12, 0.1] : [0.35, 0.33, 0.35]); b([1.0, -0.4, 0], [0.01, 0.06 + 0.18 * (o.open || 0), 0.18], [0.3, 0.1, 0.12]);
    for (let i = 0; i < 9; i++) b([(i % 3 - 1) * 0.62, -1.3 - 0.3 * hash(61, i), (Math.floor(i / 3) - 1) * 0.62], [0.11, 0.3 + 0.3 * hash(61, i), 0.11], mul(q, 0.94));
  }
  function fireball(c, p, r, t) {
    if (c.solid()) { c.box(p, r, r, r, t * 0.4, t * 0.3, 0, rgb(0x4a2a1c), 1); c.box(p, r * 0.8, r * 1.08, r * 0.8, t * 0.4 + 0.5, t * 0.3, 0.6, rgb(0xd0782a), 1); return; }
    c.glowAt(p, r * 2.6, c.glow() ? [1, 0.55, 0.2] : [0.95, 0.6, 0.3], c.glow() ? 0.55 : 0.3);
  }
  /** Where the fireball leaves the hand. */
  const palmP0 = () => { const b = bones('hero', [-1.6, 0, 0], 0, { sink: 1, fold: 0.35, turn: 0.75, fr: [-7, 2.4, 1], fl: [5, 2.4], hx: 3, aR: [2.1, -0.2], aL: [0.2, 0.4], nod: 0.3 }); return add(b.handR, mul(norm(sub(b.handR, b.shR)), 0.36)); };
  //# end beasts

  //# hurl
  scene({
    id: 'hurl', name: 'Hurl', kind: 'Core move, Level 1', length: 92, night: false, ground: false,
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap: throw it'], ['spin', 'Hold: swing it round'], ['down', 'In the air: straight down'], ['roll', 'Sprinting: roll it'], ['hip', 'After a dodge: over the hip']] }],
    camFor: o => ({ tap: { target: [2.6, 1.3, 0], yaw: -PI / 2 + 0.5, pitch: 0.2, dist: 7.6 }, spin: { target: [0.9, 1.1, 0], yaw: -PI / 2 + 0.35, pitch: 0.42, dist: 8.6 }, down: { target: [0.4, 1.9, 0], yaw: -PI / 2 + 0.25, pitch: 0.16, dist: 8.4 }, roll: { target: [1.6, 1.1, 0], yaw: -PI / 2 + 0.62, pitch: 0.26, dist: 8.2 }, hip: { target: [-0.4, 1.1, 0], yaw: -PI / 2 - 0.25, pitch: 0.2, dist: 6 } })[o.v],
    about: 'Everything you were carrying goes with it: the thing hits with its own weight and with yours. You are left light, and for two seconds you are quick, springy and easy to knock over. That is when to jump, and when to be hit least.',
    beats: [[0, '']],
    beatsFor: o => ({
      tap: [[0, 'Two weights overhead'], [18, 'Back foot, hips, shoulders: the hands go last'], [28, 'Let go. The slabs go with it'], [36, 'It lands with its weight and yours, and the next one takes the rest'], [44, 'Light: up on the toes, chalk falling off the arms']],
      spin: [[0, 'Hold of it by the boots'], [14, 'Round, and a chalk circle under your heels'], [30, 'Round faster. Everyone in reach finds out'], [57, 'Let go when you like'], [62, 'It leaves with every turn you gave it']],
      down: [[0, 'In the air, with something heavy'], [16, 'Straight down'], [24, 'It goes down. You go up'], [44, 'Light, and in the air, and there is time to choose where to land']],
      roll: [[0, 'Running, with a trunk on the shoulder'], [18, 'Off the shoulder and along the ground'], [30, 'It keeps going until its weight runs out'], [60, 'You never stopped running']],
      hip: [[0, 'It swings; you are already under it'], [16, 'Your hip is the hinge'], [24, 'Over, and flat, behind you'], [44, 'Up again, light']],
    })[o.v],
    build: ['Damage is the thrown thing\'s weight plus every other weight held, and a foe that is hit is thrown on with what is left.', 'Thrown blocks land as blocks only where the player may build, and are never lost: otherwise they drop.', 'Light on Your Feet: 40 ticks of Speed and a higher jump, and no resistance to knockback.'],
    stage(c, o) { const R = { tap: [-3, 12, -4, 4], spin: [0, 0, 0, 0], down: [-4, 6, -4, 4], roll: [-4, 14, -4, 4], hip: [-6, 4, -4, 4] }[o.v]; stageGround(c, R); tree(c, -6, -7, 4); tree(c, 8, -9, 5, 1.2); tree(c, 2, -11, 4.6); tree(c, 14, -6, 4); },
    follow(t, o) { return ({ tap: jolt(t, [[36, 0.6]]), spin: jolt(t, [[25, 0.25], [37, 0.3], [47, 0.35], [57, 0.4]]), down: jolt(t, [[24, 1]]), roll: [2.2 * smooth(8, 46, t), 0, 0], hip: jolt(t, [[25, 0.8]]) })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    tap(c, t) {
      const T = 28, H = 36, D = [dent(-0.9, 0, 0.9, 0.08, T, { lip: 0.5 }), dent(8.6, 0.1, 1.5, 0.3, H + 14, { n: 2 })];
      terrain(c, t, [-3, 12, -4, 4], D);
      const LIGHT = { sink: 0, fold: -0.04, fr: [-1.5, 1], fl: [2, 1], aR: [0.5, 0.55], aL: [0.4, 0.55], nod: -0.05 };
      const pose = keys(t, [[0, OVER], [14, OVER], [23, Object.assign({}, OVER, { fold: -0.42, turn: -0.3, sink: 3.2, hx: -3, fr: [-5, 2], fl: [3, 2], aR: [3.5, 0.2], aL: [3.4, 0.2], nod: 0.2 }), 's'], [T, { sink: 1.4, fold: 0.42, turn: 0.35, hx: 3.4, fr: [-6, 2, 0.6], fl: [5, 2], aR: [1.9, 0.06], aL: [1.9, 0.06], nod: -0.2 }, 'i'], [T + 6, { sink: 2, fold: 0.85, turn: 0.45, hx: 4, fr: [-6, 2, 2.4], fl: [6, 2], aR: [0.6, 0.1], aL: [0.5, 0.1], nod: -0.6 }, 'o'], [T + 13, LIGHT, 'o'], [92, LIGHT]]);
      const hop = t > T + 13 ? 3 * Math.abs(Math.sin((t - T - 13) * 0.28)) * Math.exp(-(t - T - 13) * 0.03) : 0, x = -0.9 + 0.35 * smooth(T, T + 10, t), at = [x, groundY([x, 0, 0], t, D), 0], b = bones('hero', at, 0, pose), S = seat(b, 'zombie', 0);
      let r;
      const rel = mul(add(bones('hero', [-0.9 + 0.35 * smooth(T, T + 10, T), 0, 0], 0, pose).handR, bones('hero', [-0.9, 0, 0], 0, pose).handL), 0.5), hitP = [5.2, 1.15, 0], from = [0.5, 2.05, 0];
      if (t < T) { const mid = add(mul(add(b.handR, b.handL), 0.5), mul(norm(sub(mul(add(b.handR, b.handL), 0.5), b.neck)), 0.16)), M = frameY([0, 0, -1], norm(sub(mid, b.neck))); r = man(c, 'hero', at, 0, Object.assign({}, pose, { strain: 0.34 })); thing(c, 'zombie', mid, M, Object.assign(flail(t, 0.8), { legR: 0.2, legL: -0.1 })); }
      else r = man(c, 'hero', add(at, [0, hop * PX, 0]), 0, Object.assign({}, pose, { strain: 0.34 * (1 - smooth(T, T + 4, t)), air: hop > 0.4 ? 1 : 0, legR: -0.2, legL: 0.25, kneeL: 0.4 }));
      const p = arc(from, hitP, 0.35, T, H)(t);
      if (t >= T && t < H) { thing(c, 'zombie', p, tumbling(frameY([0, 0, -1], [0, 1, 0]), [1, 0, 0], 0.5 * (t - T)), Object.assign(flail(t, 1), { legR: 0.2, legL: -0.1 })); riders(c, p, [1, -0.03, 0], 2, smooth(T, T + 1.5, t)); }
      if (t >= H) { const e = t - H, [q, a, rest] = fall([5.0, 1.15, 0], [0.12, 0.1, 0.02], e, 0.17); thing(c, 'zombie', q, tumbling(frameY([0, 0, -1], [0, 1, 0]), [1, 0, 0], 0.5 * (H - T) + 0.3 * Math.min(a, 12)), { aR: [1.6, 0.6], aL: [1.0, 0.8], legR: 0.2, legL: -0.2, hurt: fade(e, 8, 0.2, 7) }); }
      foe(c, [5.6, 0, 0.1], PI, t, { kind: 'skeleton', hits: [[H, [1, 0, 0.02], 3, 0.6]], over: 14 }); foe(c, [7.2, 0, -0.55], PI, t, { kind: 'husk', walk: t < H, hits: [[H + 5, [1, 0, -0.35], 2.4, 0.35]] }); foe(c, [7.5, 0, 0.9], PI, t, { walk: t < H, seed: 3, hits: [[H + 6, [1, 0, 0.4], 2, 0.3]] });
      stack(c, [5.3, 1.15, 0], [1, 0, 0], 2, H, t, { s: 0.55, th: 0.09, from: 0.6 }); smack(c, [5.45, 1.15, 0], [1, 0, 0], H, t, 1.4);
      crown(c, [8.6, 0, 0.1], 1.4, 0.5, H + 14, t); crown(c, [-0.9, 0, 0], 0.8, 0.22, T, t, { life: 16 }); lighten(c, r, T + 1, t);
    },
    spin(c, t) {
      const T = 57, turns = t < 8 ? 0 : t < T ? (() => { const e = t - 8, w0 = 0.02, a = 0.0076; return w0 * e + a * e * e; })() : 0, end = (0.02 * 49 + 0.0076 * 49 * 49), A0 = -end + 0, ang = A0 + (t < T ? turns : end + 0.5 * easeOut((t - T) / 10)), P = [0, 0, 0], out = 1 + 0.12 * smooth(8, T, t);
      const yaw = ang, lean = -0.12 - 0.3 * smooth(10, T, t), LIGHT = { sink: 0, fold: 0, fr: [-1.5, 1], fl: [2, 1], aR: [0.5, 0.6], aL: [0.4, 0.6] };
      const pose = t < T ? { sink: 2.4 + 1.4 * smooth(8, 30, t), fold: lean, fr: [-1 + 2.5 * Math.sin(t * 0.8), 2.4], fl: [1 - 2.5 * Math.sin(t * 0.8), 2.4], aR: [1.45, -0.32], aL: [1.45, -0.32], nod: 0.05 } : keys(t, [[T, { sink: 3, fold: 0.1, fr: [-3, 2.4], fl: [4, 2.4], aR: [1.6, 0], aL: [1.6, 0] }], [T + 6, { sink: 3.4, fold: 0.6, tilt: 0.2, fr: [-4, 3], fl: [4, 3], aR: [0.8, 0.5], aL: [0.8, 0.5] }, 'o'], [T + 16, LIGHT]]);
      const b = bones('hero', P, yaw, pose), dir = fwd(yaw), feet = mul(add(b.handR, b.handL), 0.5), rise = mixN(-0.42, 0.06, smooth(8, 30, t));
      if (t > 10 && t < T + 24) { const k = smooth(10, 26, t); chalkRing(c, [0, 0, 0], 0.62, k, 0.85 * (1 - smooth(T + 10, T + 24, t))); }
      const r = man(c, 'hero', P, yaw, Object.assign(pose, { strain: 0.2 * (t < T ? 1 : 0) }));
      const away = norm([dir[0], rise, dir[2]]), reach = 1.05;
      if (t < T) { const mid = add(feet, mul(away, reach * out)), M = frameY(away, cross(away, norm(cross(UP, away)))); thing(c, 'zombie', mid, frameY(away, [0, 1, 0]), { aR: [2.9, 0.4 + 0.1 * Math.sin(t)], aL: [2.9, 0.4], legR: -0.05, legL: 0.05 }); if (!c.solid() && t > 26) { // the weight, flung outward behind the head as it goes round
        const n = 3; for (let i = 1; i <= n; i++) { const g = ang - 0.24 * i * smooth(24, 50, t), d = norm([Math.cos(g), rise, Math.sin(g)]); slab(c, add(feet0(P), mul(d, 2.5)), norm(cross(UP, d)), 0.34, 0.05, 0.6 * (1 - i / 4.4) * smooth(26, 40, t), { x: [0, 1, 0] }); } } }
      // three foes round the circle, each struck as it comes past
      const hitAt = th => { for (let s = 12; s < T; s += 0.25) { const e = s - 8, g = A0 + 0.02 * e + 0.0076 * e * e; const lastTurn = Math.floor((g - th) / TAU), pe = e - 0.25, pg = A0 + 0.02 * pe + 0.0076 * pe * pe; if (Math.floor((pg - th) / TAU) !== lastTurn && s > 18) return s; } return 40; };
      [[2.4, 0], [-2.1, 1], [0.95, 2]].forEach(([th, i]) => { const R = 2.5, z = [Math.cos(th) * R, 0, Math.sin(th) * R], T1 = hitAt(th), tang = [-Math.sin(th), 0, Math.cos(th)], d = norm(add(tang, mul(fwd(th), 0.7))), start = mul(fwd(th), R + 1.6 * (1 - smooth(0, 16, t))); foe(c, t < 16 ? start : z, th + PI, t, { walk: t < 16, kind: ['zombie', 'husk', 'skeleton'][i], seed: i, hits: [[T1, d, 3.2 + 0.4 * i, 0.4]] }); smack(c, add(z, [0, 1.1, 0]), d, T1, t, 1.1); crown(c, add(z, mul(d, 3)), 0.7, 0.28, T1 + 11, t); });
      if (t >= T) { const p = arc([1.6, 1.35, 0], [15, 1.2, 0], 1.4, T, T + 22)(t); if (t < T + 22) { thing(c, 'zombie', p, tumbling(frameY([1, 0.1, 0], [0, 1, 0]), [1, 0, 0], 0.35 * (t - T)), flail(t, 1)); riders(c, p, [1, 0.1, 0], 3, smooth(T, T + 2, t) * (1 - smooth(T + 14, T + 22, t))); } }
      lighten(c, r, T + 1, t); if (t > 20 && t < T) for (let i = 0; i < 3; i++) puff(c, [0.62 * Math.cos(ang + i * 2.1), 0.06, 0.62 * Math.sin(ang + i * 2.1)], 0.16, 0.25, i);
    },
    down(c, t) {
      const T = 17, H = 24, D = [dent(0.5, 0, 2.1, 0.55, H, { n: 3 })];
      terrain(c, t, [-4, 6, -4, 4], D);
      const up = t < T ? arc([-3.4, 0, 0], [3.6, 0, 0], 3.0, -4, 34)(t) : null, y0 = arc([-3.4, 0, 0], [3.6, 0, 0], 3.0, -4, 34)(T), e = t - T, L = T + 45, p = t < T ? up : t < L ? [y0[0] - 0.07 * e, Math.max(0, y0[1] + 0.32 * e - 0.0142 * e * e), 0] : [y0[0] - 3.15, 0, 0];
      const LIGHT = { sink: 0.6, fold: 0, fr: [-1.5, 1.4], fl: [2, 1.4], aR: [0.5, 0.6], aL: [0.4, 0.6] };
      const pose = keys(t, [[0, { air: 1, fold: -0.2, legR: -0.4, legL: 0.3, kneeR: 0.7, aR: [2.95, 0.1], aL: [2.95, 0.1], nod: 0.2 }], [11, { air: 1, fold: -0.5, legR: -0.7, legL: -0.3, kneeR: 0.9, kneeL: 0.6, aR: [3.4, 0.1], aL: [3.4, 0.1], nod: 0.6 }], [T, { air: 1, fold: 0.95, legR: 0.5, legL: 0.3, kneeR: 0.4, aR: [1.7, 0.05], aL: [1.7, 0.05], nod: 0.4 }, 'i'], [T + 6, { air: 1, fold: 0.7, legR: -0.3, legL: 0.1, aR: [0.1, 0.3], aL: [0.1, 0.3], nod: 0.5 }, 'o'], [T + 20, { air: 1, fold: 0.05, legR: 0.3, legL: -0.2, kneeR: 0.7, aR: [0.6, 1.0], aL: [0.6, 1.0], nod: 0.4 }], [L, { air: 1, fold: 0.1, legR: 0.2, legL: -0.1, aR: [0.6, 0.8], aL: [0.6, 0.8], nod: 0.2 }], [L + 0.01, { sink: 0.5, fold: 0.2, fr: [-2, 1.4], fl: [3, 1.4], aR: [0.5, 0.6], aL: [0.5, 0.6] }], [L + 5, Object.assign({}, LIGHT, { sink: 3 }), 'o'], [L + 14, LIGHT]]);
      const r = man(c, 'hero', p, 0, Object.assign({}, pose, { strain: t < T ? 0.4 : 0 })), hold = mul(add(r.handR, r.handL), 0.5), rel = [y0[0] + 0.75, y0[1] + 1.0, 0];
      if (t < T) thing(c, 'anvil', add(hold, mul(norm(sub(hold, r.neck)), 0.4)), rotZ(-pose.fold * 0.8));
      else { const k = clamp((t - T) / (H - T), 0, 1), q = lerp(rel, [0.5, 0.5, 0], k * k * 0.6 + k * 0.4); q[1] = t >= H ? 0.5 + groundY([0.5, 0, 0], t, D) : q[1]; thing(c, 'anvil', q, t < H ? rotZ(-0.7 * (1 - k)) : rotZ(0.12)); if (t < H) riders(c, q, [0, -1, 0], 3, smooth(T, T + 1.5, t), 0.5); }
      stack(c, [0.5, 1.0, 0], [0, -1, 0], 3, H, t, { s: 0.75, th: 0.09, from: 0.8 });
      [[1.7, 0.5, 0.35], [-0.5, -0.9, -2.0], [0.9, -1.5, -1.3]].forEach(([x, z, a], i) => foe(c, [x, 0, z], yawTo([x, 0, z], [0, 0, 0]), t, { kind: ['zombie', 'skeleton', 'husk'][i], seed: i, hits: [[H + 1, norm([x - 0.5, 0, z]), 2.4, 0.5]] }));
      crown(c, [0.5, 0, 0], 2.1, 0.9, H, t); clods(c, [0.5, 0.2, 0], 18, H, t, { out: 0.2, up: 0.34 }); lighten(c, r, T + 1, t); crown(c, [p[0], 0, 0], 0.5, 0.12, L, t, { life: 12, a: 0.3 });
    },
    roll(c, t) {
      const T = 22, D = [dent(1.6, 0, 1.0, 0.12, T, { lip: 0.5 })];
      const run = s => -3.2 + 0.17 * Math.min(s, 70) - 0.02 * 0, X = run(t);
      terrain(c, t, [-4, 14, -4, 4], D);
      const P = [X, 0, 0], j = jog(t * 0.42), hold = keys(t, [[0, { fold: 0.14, tilt: 0.12 }], [15, { fold: 0.14, tilt: 0.12 }], [T, { fold: 0.75, tilt: -0.05 }, 's'], [T + 10, { fold: 0.2, tilt: 0 }]]), k = smooth(14, T, t);
      const pose = Object.assign({}, j, hold, { aL: t < T ? [mixN(2.3, 0.9, k), 0.1] : [mixN(0.9, j.aL[0], smooth(T, T + 10, t)), 0.2], aR: t < T ? [mixN(-0.3 + 0.3 * Math.sin(t * 0.9), 1.0, k), 0.3] : j.aR, strain: 0.3 * (t < T ? 1 : 1 - smooth(T, T + 5, t)), sink: 0 });
      const b = bones('hero', P, 0, pose), S = seat(b, 'log', -1), LX = s => 1.35 + 0.36 * (s - T) - 0.0022 * (s - T) ** 2, MZ = frameY([0, 1, 0], [0, 0, 1]);
      const r = man(c, 'hero', P, 0, Object.assign({}, pose, t < T ? { onL: lerp(S.L, add(P, [0.8, 0.6, -0.3]), k), onR: add(P, [0.8, 0.6, 0.3]), kR: k } : {}));
      let lp, LM; if (t < T) { lp = bez(S.at, [X + 1.1, 1.7, 0], [LX(T), 0.36, 0], k); LM = mixM(S.M, MZ, k); } else { lp = [LX(Math.min(t, T + 60)), 0.36, 0]; LM = mm(rotZ(-(lp[0] - LX(T)) / 0.36), MZ); }
      thing(c, 'log', lp, LM);
      if (t >= T && t < T + 40 && !c.solid()) { for (let i = 0; i < 2; i++) slab(c, add(lp, [-0.62 - 0.26 * i, 0.32, 0]), [1, 0, 0], 0.36, 0.06, 0.8 * (1 - smooth(T + 26, T + 40, t)), { x: [0, 0, 1] }); for (let i = 0; i < 8; i++) { const s = t - i * 1.6; if (s > T) crown(c, [LX(s), 0, 0], 0.7, 0.22, s, t + 0.01, { life: 15, a: 0.18, seed: i }); } }
      [[4.2, 0.4], [5.4, -0.8], [6.6, 0.7], [7.9, -0.2]].forEach(([x, z], i) => { let h = T; while (LX(h) < x - 0.45 && h < T + 60) h += 0.25; foe(c, [x, 0, z], PI, t, { kind: ['zombie', 'husk', 'skeleton', 'zombie'][i], walk: false, hits: [[h, [1, 0, (z > 0 ? 0.5 : -0.5)], 1.8, 0.55]], turns: -1.5 }); smack(c, [x - 0.2, 0.5, z], [1, 0.4, 0], h, t, 0.8); });
      crown(c, [1.6, 0, 0], 0.9, 0.35, T, t); lighten(c, r, T + 1, t);
    },
    hip(c, t) {
      const H = 25, D = [dent(-2.0, 0, 1.6, 0.34, H, { n: 2 })], hy = -PI + 0;
      terrain(c, t, [-6, 4, -4, 4], D);
      // the hero turns his back into it, hips under, and it goes over
      const yaw = keysN(t, [[0, 0], [11, 0], [18, PI * 0.92], [92, PI * 0.92]]), x = keysN(t, [[0, -1.0], [10, -1.0], [17, -0.12], [40, -0.12]]), z = keysN(t, [[0, 0], [10, 0], [14, 0.35], [18, 0]]);
      const pose = keys(t, [[0, READY], [9, READY], [13, { sink: 5.6, fold: 0.7, tilt: 0.2, fr: [-3, 2.5], fl: [3, 2.5], aR: [1.2, 0.2], aL: [1.2, 0.2] }, 'o'], [18, { sink: 6, fold: 0.55, fr: [-2, 3], fl: [2, 3], aR: [2.4, 0.1], aL: [2.4, 0.1], turn: 0.1 }], [H, { sink: 1.8, fold: 1.25, turn: -0.35, fr: [-3, 3], fl: [2, 3], aR: [1.1, 0.1], aL: [0.9, 0.2], nod: -0.5 }, 'i'], [H + 8, { sink: 3, fold: 1.05, turn: -0.35, fr: [-3, 3], fl: [2, 3], aR: [0.7, 0.2], aL: [0.6, 0.2], nod: -0.5 }], [H + 22, { sink: 0, fold: 0, fr: [-1.5, 1.4], fl: [2, 1.4], aR: [0.4, 0.55], aL: [0.4, 0.55] }]]);
      const at = [x, groundY([x, 0, 0], t, D), z], b = bones('hero', at, yaw, pose), g0 = 17, k = clamp((t - g0) / (H - g0), 0, 1), back = add(b.chest, mul(fwd(yaw), -0.42)), held = t > 14 && t < H;
      const over = k * k * (3 - 2 * k) * 0.5 + k * k * 0.5, th = 1.5 * PI * over, zm = bez([0.42, 1.0, 0], [-0.9, 2.95, 0], [-2.0, 0.2, 0], over), ZM = mm(rotZ(th), rotY(PI));
      const r = man(c, 'hero', at, yaw, Object.assign({}, pose, held ? { onR: add(t < g0 ? [0.42, 1.2, 0] : zm, mv(t < g0 ? rotY(PI) : ZM, [0.1, 0.25, 0.32])), onL: add(t < g0 ? [0.42, 1.2, 0] : zm, mv(t < g0 ? rotY(PI) : ZM, [0.1, 0.25, -0.32])), kR: smooth(14, 17, t), kL: smooth(14, 17, t) } : {}, { strain: t < H ? 0.2 * smooth(14, 18, t) : 0 }));
      if (t < g0) { const pz = keys(t, [[0, { aR: [1.45, 0.05], aL: [1.38, 0.05] }], [6, { aR: [2.7, 0.1], aL: [1.2, 0.2], fold: -0.15, turn: -0.4 }], [12, { aR: [1.0, -0.1], aL: [0.9, 0.2], fold: 0.5, turn: 0.5 }, 'i'], [g0, { aR: [1.6, 0], aL: [1.4, 0], fold: 0.2 }]]); man(c, 'zombie', [0.42 + 0.2 * (1 - smooth(8, 14, t)), 0, 0], PI, pz); }
      else if (t < H) thing(c, 'zombie', zm, ZM, { aR: [2.3, 0.2], aL: [2.2, 0.2], legR: -0.5 * Math.sin(PI * k), legL: -0.3 * Math.sin(PI * k), kneeR: 0.5 });
      else thing(c, 'zombie', [-2.0, 0.17 + groundY([-2.0, 0, 0], t, D) + 0.22 * fade(t - H, 10, 3, 6), 0], mm(rotZ(1.5 * PI), rotY(PI)), { aR: [1.8, 0.9], aL: [1.2, 0.9], legR: 0.3, legL: -0.1, hurt: fade(t - H, 9, 0.3, 8) });
      stack(c, [-2.0, 0.42, 0], [0, -1, 0], 2, H, t, { s: 0.7, th: 0.08, from: 1.2 }); smack(c, [-2.0, 0.4, 0], [0, -1, 0], H, t, 1);
      crown(c, [-2.0, 0, 0], 1.6, 0.6, H, t); clods(c, [-2.0, 0.15, 0], 10, H, t, { out: 0.16, up: 0.24 }); lighten(c, r, H + 1, t);
    },
  });
  //# end hurl

  //# comedown
  scene({
    id: 'comedown', name: 'Come Down', kind: 'Core move, Level 3', length: 96, night: false, ground: false,
    options: [{ key: 'v', label: 'Leap with', values: [['light', 'Nothing'], ['golem', 'An iron golem']], start: 1 }],
    camFor: o => ({ target: [1.6, o.v === 'golem' ? 1.9 : 2.2, 0], yaw: -PI / 2 + 0.3, pitch: 0.24, dist: o.v === 'golem' ? 9.4 : 10 }),
    about: 'A leap, and then the ground finds out what you weigh. Chalk marks the spot before you leave it, so everyone has time to move. Empty-handed it is a long, high jump and a soft landing. With something on your shoulders it is short and it leaves a hole.',
    beats: [[0, '']],
    beatsFor: o => (o.v === 'golem' ? [[0, 'Four weights on the shoulders'], [10, 'Sink. Chalk marks where it will land'], [24, 'Up: it takes all of your legs'], [44, 'Down, and the golem comes with you'], [50, 'Four slabs, one after another, each a step deeper'], [70, 'Standing up in the hole you made']] : [[0, 'Nothing in your hands'], [10, 'Sink. A chalk mark, much further off'], [22, 'Up: twice as high, and a long way over'], [52, 'A light landing, and running already']]),
    build: ['The landing spot is fixed at take-off and the chalk mark fills in as you fall.', 'Reach 12 blocks empty, a block less for each weight; the dent is 2 blocks across and a third wider for each weight.', 'No fall damage from this landing, ever.'],
    stage(c) { stageGround(c, [-6, 9, -6, 6]); tree(c, -7, -8, 4); tree(c, 9, -10, 5, 1.2); tree(c, 2, -12, 4.6); tree(c, -2, -14, 5); },
    follow(t, o) { return o.v === 'golem' ? jolt(t, [[50, 1.3]]) : jolt(t, [[52, 0.25]]); },
    draw(c, t) {
      const G = this.opt.v === 'golem', T = G ? 22 : 20, H = G ? 50 : 52, from = [-2.6, 0, 0], to = G ? [2.6, 0, 0] : [5.2, 0, 0], kind = G ? 'golem' : null, D = G ? [dent(to[0], 0, 3.1, 0.95, H, { n: 4, every: 1.8, lip: 0.36 }), dent(from[0], 0, 1.4, 0.22, T)] : [dent(to[0], 0, 1.2, 0.1, H, { lip: 0.4 }), dent(from[0], 0, 0.9, 0.08, T)];
      terrain(c, t, [-6, 9, -6, 6], D);
      const fly = arc(from, to, G ? 3.4 : 4.6, T, H), p = t < T ? [from[0], groundY(from, t, D), 0] : t < H ? fly(t) : add(to, [G ? 0 : 1.6 * smooth(H + 6, 96, t), groundY(to, t, D) * 1, 0]);
      const top = G ? { aR: [2.95, 0.16], aL: [2.95, 0.16] } : {}, look = { aR: -0.25 + 0.5 * Math.sin(t * 0.5) * (t > H ? 0 : 1), aL: 0.2, legR: 0.1, legL: -0.15 };
      const pose = keys(t, G ? [[0, OVER], [8, OVER], [17, Object.assign({}, OVER, { sink: 6.4, fold: 0.25, nod: 0.1 })], [T - 1, Object.assign({}, OVER, { sink: 6.6, fold: 0.25, nod: 0.1 })], [T + 3, Object.assign({ air: 1, fold: 0, legR: -0.1, legL: 0.05 }, top), 'o'], [T + 13, Object.assign({ air: 1, fold: 0.1, legR: 0.9, legL: 0.5, kneeR: 1.5, kneeL: 1.4 }, top)], [H - 2, Object.assign({ air: 1, fold: 0.1, legR: 0.25, legL: -0.05, kneeR: 0.2 }, top)], [H + 4, Object.assign({}, OVER, { sink: 6.9, fold: 0.32, fr: [-3, 3.4], fl: [4, 3.4], nod: 0.2 }), 'o'], [H + 12, Object.assign({}, OVER, { sink: 6.6, fold: 0.3, fr: [-3, 3.4], fl: [4, 3.4], nod: 0.1 })], [H + 30, OVER]]
        : [[0, STAND], [7, READY], [16, { sink: 6.6, fold: 0.85, fr: [-3, 2], fl: [3, 2], aR: [-1.2, 0.25], aL: [-1.2, 0.25], nod: -0.9 }], [T - 1, { sink: 6.6, fold: 0.85, fr: [-3, 2], fl: [3, 2], aR: [-1.3, 0.25], aL: [-1.3, 0.25], nod: -0.9 }], [T + 3, { air: 1, fold: 0, legR: -0.35, legL: 0.1, aR: [2.7, 0.2], aL: [2.4, 0.2], nod: -0.4 }, 'o'], [T + 16, { air: 1, fold: 0.35, legR: 1.2, legL: 0.9, kneeR: 1.6, kneeL: 1.5, aR: [1.0, 0.7], aL: [1.0, 0.7] }], [H - 2, { air: 1, fold: 0.15, legR: 0.45, legL: 0.05, aR: [0.6, 0.9], aL: [0.6, 0.9] }], [H + 3, { sink: 4.4, fold: 0.6, fr: [-2, 2], fl: [4, 2], aR: [0.2, 0.5], aL: [0.6, 0.5] }, 'o'], [H + 9, { sink: 0.6, fold: 0.2, fr: [-3, 1.5], fl: [4, 1.5], aR: [0.4, 0.4], aL: [-0.4, 0.4] }]]);
      const run = !G && t > H + 9 ? Object.assign({}, jog(t * 0.5, 0.8), {}) : pose, st = G ? 0.62 : 0;
      const r = G ? carry(c, 'hero', p, 0, Object.assign({}, pose, { strain: st, chalk: 0.86 }), kind, 0, { look, palm: 0 }) : man(c, 'hero', p, 0, run);
      // the plan: a chalk ring and a cross where it will land, closing as you fall
      const k = smooth(9, T + 2, t), a = 0.9 * (1 - smooth(H - 1, H + 2, t)), R = G ? 3 : 1.15;
      chalkRing(c, to, R, k, a, { w: G ? 0.15 : 0.12 }); cross2(c, to, G ? 0.55 : 0.4, smooth(6, 16, t), a);
      if (t > T + 4 && t < H) { chalkRing(c, to, R * (1 - 0.9 * smooth(T + 4, H, t)) + 0.15, 1, 0.6, { w: 0.1, seed: 12 }); shade(c, to, (G ? 1.5 : 0.7) * (0.6 + 0.4 * smooth(T, H, t)), smooth(T + 6, H, t)); }
      if (G) {
        stack(c, add(to, [0, groundY(to, t, D) + 0.1, 0]), [0, -1, 0], 4, H, t, { s: 1.15, th: 0.08, from: 2.4, every: 1.8 });
        [[4.5, 0.6, 0], [3.4, -1.7, 1], [1.2, 1.3, 2], [0.7, -1.2, 3]].forEach(([x, z, i]) => foe(c, [x, 0, z], yawTo([x, 0, z], [-2, 0, 0]), t, { kind: ['zombie', 'husk', 'skeleton', 'zombie'][i], seed: i, hits: [[H + 1 + i * 0.5, norm([x - to[0], 0, z]), 2.6, 0.7]], pose: null }));
        crown(c, to, 3.1, 1.3, H, t, { life: 34 }); clods(c, add(to, [0, 0.2, 0]), 26, H, t, { out: 0.26, up: 0.42, size: 0.12, life: 40 }); crown(c, from, 1.3, 0.35, T, t);
      } else { crown(c, to, 1.0, 0.22, H, t, { life: 18, a: 0.4 }); crown(c, from, 0.9, 0.2, T, t, { life: 16, a: 0.4 }); foe(c, [3.2, 0, -0.8], PI, t, { pose: { nod: -0.5 * smooth(T, T + 12, t), aR: [1.45, 0.05], aL: [1.38, 0.05] } }); foe(c, [3.6, 0, 0.9], PI, t, { kind: 'husk' }); }
    },
  });
  //# end comedown

  //# barge
  scene({
    id: 'barge', name: 'Barge', kind: 'Core move, Level 6', length: 92, night: false, ground: false,
    options: [{ key: 'v', label: 'Press', values: [['wall', 'Tap: through a wall'], ['push', 'Sneaking: push it over'], ['under', 'After a dodge: carry them back']] }],
    camFor: o => ({ wall: { target: [1.0, 1.4, 0], yaw: -PI / 2 + 0.2, pitch: 0.24, dist: 8.6 }, push: { target: [1.6, 1.7, 0], yaw: -PI / 2 + 0.42, pitch: 0.22, dist: 9.6 }, under: { target: [1.4, 1.1, 0], yaw: -PI / 2 + 0.3, pitch: 0.2, dist: 7.6 } })[o.v],
    about: 'Shoulder first, and you don\'t stop for walls. The first foe in the way comes with you. How thick a wall you go through is how much you are carrying. Sneak and lean instead, and the whole wall goes over in one piece.',
    beats: [[0, '']],
    beatsFor: o => ({
      wall: [[0, 'An anvil on the far shoulder. A zombie, and a wall'], [14, 'Down behind the shoulder'], [24, 'The zombie comes with you'], [30, 'Two weights, two blocks of wall'], [44, 'Out the other side, still going'], [56, 'Heels in. The zombie isn\'t stopping']],
      push: [[0, 'Both hands flat on it'], [16, 'Lean. Chalk prints, heels digging in'], [34, 'It starts to go'], [46, 'All of it, in one piece'], [56, 'Mind your feet']],
      under: [[0, 'It swings, and you are under it'], [18, 'Shoulder in, arms round the legs'], [24, 'Up, and back the way it came'], [42, 'Into its friends']],
    })[o.v],
    build: ['A wall breaks one block thick per weight held, never a block a player placed: there you stop, the wall shudders and the foe takes it.', 'Swept (`SpeedService.swept`); the broken blocks fly as pieces and drop as items only if the server says so.', 'Pushing over takes a run of blocks no longer than 8 by 5 as one falling piece.'],
    stage(c, o) { stageGround(c, { wall: [-5, 10, -4, 4], push: [-4, 9, -5, 5], under: [-4, 9, -4, 4] }[o.v]); tree(c, -7, -8, 4); tree(c, 10, -9, 5, 1.2); tree(c, 1, -12, 4.6); },
    follow(t, o) { return ({ wall: add([2.4 * smooth(20, 52, t), 0, 0], jolt(t, [[25, 0.4], [30, 0.9]])), push: jolt(t, [[57, 1.2]]), under: add([1.6 * smooth(20, 46, t), 0, 0], jolt(t, [[42, 0.6]])) })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    wall(c, t) {
      const S = 18, XK = [[0, -3.4], [S, -3.6], [S + 4, -2.4, 'i'], [30, 1.0, 'l'], [44, 4.6, 'l'], [52, 5.7, 'o'], [96, 5.7]], x = keysN(t, XK), D = [dent(-3.5, 0, 1.0, 0.12, S + 1), dent(5.4, 0, 1.1, 0.14, 50, { lip: 0.6 })], wx = 1.6, WT0 = 29.4;
      terrain(c, t, [-5, 10, -4, 4], D);
      const gone = (bx, by, bz) => { const d = Math.hypot(bz * 0.9, (by - 1.0) * 0.8); return d < 1.55 + 0.35 * hash(Math.round(bz * 2 + 20), Math.round(by * 2)) ? WT0 + (bx - wx) * 3 + d * 0.8 : null; };
      wall(c, wx, -6, 7, 4, 2, t, gone, { speed: 0.3, mid: 0, shake: (s, at) => 0.05 * Math.sin(s * 2.4) * Math.exp(-Math.max(0, s - WT0) * 0.25) * (s > WT0 ? 1 : 0) });
      const at = [x, groundY([x, 0, 0], t, D), 0], going = t > S && t < 48, j = Math.sin(t * 1.5);
      const LOW = { sink: 3.2, fold: 0.72, turn: 0.75, tilt: 0, aR: [0.7, -0.15], aL: [2.3, 0.1], nod: -0.45, hx: 1 };
      const pose = keys(t, [[0, Object.assign({}, YOKE_L)], [8, YOKE_L], [15, Object.assign({}, YOKE_L, { sink: 5, fold: 0.5, turn: -0.4, hx: -3, fr: [-6, 2], fl: [3, 2], aR: [0.4, 0.3] })], [S, Object.assign({}, YOKE_L, { sink: 5, fold: 0.5, turn: -0.4, hx: -3, fr: [-6, 2], fl: [3, 2], aR: [0.4, 0.3] })], [S + 4, LOW, 'i'], [47, LOW], [53, { sink: 5.4, fold: -0.12, turn: 0.4, hx: -3.4, fr: [5, 2.6], fl: [-4, 2.6], aR: [0.7, 0.5], aL: [2.3, 0.1] }, 'o'], [70, YOKE_L]]);
      const run = going ? { fr: [5.4 * j, 1.4, 2.6 * Math.max(0, Math.cos(t * 1.5))], fl: [-5.4 * j, 1.4, 2.6 * Math.max(0, -Math.cos(t * 1.5))] } : {};
      const r = carry(c, 'hero', at, 0, Object.assign({}, pose, run, { strain: 0.34 }), 'anvil', -1);
      const Z = [-1.0, 0, 0.12], meet = 25.4; let zp;
      if (t < meet) foe(c, Z, PI, t); else { const carryX = t < 52 ? x + 0.92 : null, e = t - 52, zq = carryX != null ? [carryX, 1.1, 0.16] : fall([6.6, 1.1, 0.16], [0.24, 0.16, 0], e, 0.17)[0]; const M = t < 52 ? mm(rotZ(-0.42), rotY(PI)) : mm(rotZ(-0.42 - Math.min(1.15, e * 0.12)), rotY(PI)); thing(c, 'zombie', zq, M, { aR: [2.1 + 0.2 * Math.sin(t), 0.5], aL: [2.0 - 0.2 * Math.sin(t), 0.5], legR: 0.75 + 0.15 * Math.sin(t * 1.2), legL: 0.55, kneeR: 0.3, hurt: Math.max(fade(t - meet, 7, 0.3, 6), fade(t - 30, 8, 0.3, 7)) }); if (t > 70) {} }
      smack(c, [-0.9, 1.1, 0.1], [1, 0, 0], meet, t, 1); stack(c, [0.62 + 0.0, 1.15, 0.1], [1, 0, 0], 2, 29.6, t, { s: 0.62, th: 0.1, from: 1.4, hold: 3 });
      if (going && !c.solid()) for (let i = 0; i < 2; i++) slab(c, [x + 0.42 - 0.3 * i, at[1] + 1.02, 0.2], [1, 0, 0], 0.46, 0.05, 0.75 * smooth(S + 3, S + 6, t) * (1 - smooth(42, 48, t)), { x: [0, 1, 0] });
      crown(c, [wx + 1, 0, 0], 2.4, 1.5, 30, t, { life: 34, dir: [1, 0, 0], earth: 0.1, a: 0.7 }); crown(c, [-3.6, 0, 0], 1, 0.3, S, t, { dir: [-1, 0, 0] }); crown(c, [5.8, 0, 0], 1.1, 0.35, 50, t, { dir: [1, 0, 0] });
      for (let i = 0; i < 5; i++) { const s = S + 5 + i * 5; footfall(c, [keysN(s, XK), 0, i % 2 ? 0.2 : -0.2], 1.2, s, t); }
    },
    push(c, t) {
      const g = 34, H = 57, D = [dent(4.6, 0, 3.0, 0.24, H, { flat: true, lip: 0.6 })], wx = 0.9, wh = 5, ww = 7;
      terrain(c, t, [-4, 9, -5, 5], D);
      // the wall hinges about the foot of its far face
      const th = t < g ? 0.02 * smooth(16, g, t) + 0.008 * Math.sin(t * 1.7) * smooth(18, 28, t) : Math.min(PI / 2, 0.02 + 0.0009 * (t - g) ** 2 + 0.0000062 * (t - g) ** 4), piv = [wx + 1, 0, 0], M = rotZ(-th), bounce = t > H ? 0.05 * Math.exp(-(t - H) * 0.3) * Math.abs(Math.sin((t - H) * 0.8)) : 0;
      if (c.solid()) for (let i = 0; i < ww; i++) for (let j = 0; j < wh; j++) { const win = j === 2 && (i === 1 || i === 5), k = 0.84 + 0.24 * hash(i * 13 + 5, j * 7 + 9), l = [-0.5, j + 0.5, i - ww / 2 + 0.5], crack = t > H ? 0.06 * hash(i * 3, j * 5) : 0, q = put(piv, M, [l[0], l[1], l[2]]); if (win) { c.boxM(add(q, [0, bounce, 0]), [0.12, 0.5, 0.5], M, rgb(0x9fc0c8), 1); continue; } c.boxM(add(q, [0, bounce - crack, 0]), [0.5, 0.5, 0.5], M, mul(BRICK, k), 1); c.boxM(add(q, [0, bounce - crack, 0]), [0.504, 0.02, 0.504], M, mul(BRICK, k * 0.7), 1); }
      if (c.solid()) for (const [x, z] of [[2.4, 3.4], [2.4, -3.4]]) for (let j = 0; j < 3 - 0; j++) c.boxM([x + 0.0, j + 0.5, z * 1.0 + (z > 0 ? 0.6 : -0.6)], [0.5, 0.5, 0.5], I3, mul(BRICK, 0.8 + 0.2 * hash(j, z + 9)), 1);
      const lean = smooth(8, 18, t), gave = smooth(g, g + 10, t), x = 0.12 + 0.0 + 0.5 * gave, p = [x - 0.55, 0, 0];
      const pose = keys(t, [[0, STAND], [6, READY], [14, { sink: 1.4, fold: 0.5, hx: 1, fr: [-6, 2.4], fl: [1, 2.4], aR: [1.5, 0], aL: [1.5, 0], nod: 0.1 }], [22, { sink: 3.6, fold: 0.95, hx: -1, fr: [-10, 2.4], fl: [-3, 2.4], aR: [1.9, 0], aL: [1.9, 0], nod: 0.2 }], [g, { sink: 4.4, fold: 1.05, hx: -1, fr: [-10, 2.4], fl: [-3, 2.4], aR: [2.0, 0], aL: [2.0, 0], nod: 0.3 }], [g + 9, { sink: 0.6, fold: 0.7, hx: 1, fr: [-8, 2.2], fl: [2, 2.2], aR: [1.9, 0], aL: [1.9, 0], nod: -0.2 }, 'o'], [g + 20, { sink: 0.6, fold: 0.05, fr: [-2, 2], fl: [2, 2], aR: [0.5, 0.35], aL: [0.5, 0.35], nod: -0.1 }], [H + 3, { sink: 0.8, fold: -0.06, fr: [-2, 2], fl: [2, 2], aR: [0.4, 0.4], aL: [0.4, 0.4], nod: 0.1 }], [H + 18, STAND]]);
      const hp = s => put(piv, M, [-1.0, 1.35, s * 0.34]), kk = smooth(9, 14, t) * (1 - smooth(g + 9, g + 13, t));
      man(c, 'hero', p, 0, Object.assign({}, pose, { onR: hp(1), onL: hp(-1), kR: kk, kL: kk, strain: 0.9 * smooth(16, g - 4, t) * (1 - smooth(g + 6, g + 16, t)) }));
      if (th < 1.2) for (const s of [1, -1]) palm(c, add(hp(s), mv(M, [-0.01, 0.12, 0.42 * s])), mv(M, [-1, 0, 0]), mv(M, [0, 1, 0]), 0.36, 0.95 * smooth(14, 18, t));
      const press = smooth(16, g, t) * (1 - smooth(g, g + 8, t)); if (press > 0) { for (let i = 0; i < 4; i++) { const o = (t * 0.09 + i / 4) % 1; slab(c, [mixN(-0.75, -0.08, o), 1.1 + 0.2 * o, 0], [1, 0.12, 0], 0.5 + 0.1 * o, 0.05, 0.6 * press * Math.sin(PI * o), { x: [0, 1, 0] }); } } for (const s of [1, -1]) if (t > 16) crown(c, [p[0] - 0.55, 0, s * 0.24], 0.5, 0.14, t - ((t * 1 + s * 5) % 12), t, { life: 12, a: 0.35 * press });
      [[3.6, 0.8, 0], [4.8, -1.2, 1], [5.2, 1.3, 2]].forEach(([fx, z, i]) => { const flee = [4.2, 0, z * 0.6]; if (i === 1) foe(c, [fx + 3.6 * smooth(g + 2, H, t), 0, z], t < g + 2 ? PI : 0, t, { kind: 'husk', walk: t > g + 2 && t < H }); else foe(c, [fx, 0, z], PI, t, { kind: i ? 'skeleton' : 'zombie', seed: i, pose: t < H ? { aR: [1.4 + 1.1 * smooth(g + 4, H - 4, t), 0.1], aL: [1.4 + 1.1 * smooth(g + 4, H - 4, t), 0.1], nod: -0.6 * smooth(g + 2, H - 6, t) } : null, hits: t >= H - 1 ? [[H - 1, [1, 0, 0], 0.2, 0]] : [] }); });
      stack(c, [4.4, 1.15, 0], [0, -1, 0], 3, H, t, { s: 1.5, th: 0.09, from: 1.4 });
      crown(c, [4.4, 0, 0], 4.2, 1.1, H, t, { life: 36, earth: 0.1 }); clods(c, [4.4, 0.6, 0], 22, H, t, { out: 0.26, up: 0.28, cols: [BRICK, mul(BRICK, 0.8), DIRT] });
    },
    under(c, t) {
      const S = 24, B = 42, D = [dent(-0.6, 0, 1.0, 0.12, S)], XK = [[0, -1.0], [11, -1.0], [18, -0.62, 'o'], [S, -0.4], [B, 3.4, 'l'], [B + 8, 3.9, 'o'], [96, 3.9]], x = keysN(t, XK), j = Math.sin(t * 1.4);
      terrain(c, t, [-4, 9, -4, 4], D);
      const hug = { sink: 2.6, fold: 0.42, turn: 0.3, aR: [1.3, -0.2], aL: [1.3, -0.2], nod: 0.1, hx: -1 };
      const pose = keys(t, [[0, READY], [9, READY], [14, { sink: 7, fold: 1.1, turn: 0.4, fr: [-5, 2], fl: [4, 2], aR: [0.8, 0.2], aL: [0.8, 0.2], nod: -0.6 }, 'o'], [18, { sink: 7, fold: 0.95, turn: 0.4, fr: [-5, 2.4], fl: [4, 2.4], aR: [1.2, 0], aL: [1.2, 0], nod: -0.4 }], [S, hug, 'o'], [B - 1, hug], [B + 3, { sink: 3, fold: 0.9, turn: 0.5, fr: [-6, 2], fl: [5, 2], aR: [1.5, 0], aL: [1.5, 0], nod: -0.4 }, 'i'], [B + 16, { sink: 0.4, fold: 0.05, fr: [-2, 1.6], fl: [2, 1.6], aR: [0.45, 0.5], aL: [0.45, 0.5] }]]);
      const going = t > S && t < B, run = going ? { fr: [5 * j, 1.6, 2.4 * Math.max(0, Math.cos(t * 1.4))], fl: [-5 * j, 1.6, 2.4 * Math.max(0, -Math.cos(t * 1.4))] } : {}, at = [x, groundY([x, 0, 0], t, D), 0];
      const b = bones('hero', at, 0, Object.assign({}, pose, run)), S0 = b.shR, up = smooth(18, S, t), zst = [0.3 + 0.15 * (1 - smooth(6, 12, t)), 0.996, 0], zon = add(S0, [0.28, 0.42, -0.15]);
      const zM = mm(rotZ(mixN(0, 1.05, up)), rotY(PI));
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, run, t > 15 && t < B ? { onR: add(t < 18 ? zst : lerp(zst, zon, up), mv(zM, [-0.12, -0.45, -0.2])), onL: add(t < 18 ? zst : lerp(zst, zon, up), mv(zM, [-0.12, -0.45, 0.2])), kR: smooth(15, 18, t), kL: smooth(15, 18, t) } : {}, { strain: 0.2 * up * (1 - smooth(B, B + 5, t)) }));
      if (t < 18) { const pz = keys(t, [[0, { aR: [1.45, 0.05], aL: [1.38, 0.05] }], [6, { aR: [2.7, 0.1], aL: [1.2, 0.2], fold: -0.15, turn: -0.4 }], [12, { aR: [1.0, -0.1], aL: [0.9, 0.2], fold: 0.5, turn: 0.5 }, 'i'], [18, { aR: [1.6, 0], aL: [1.4, 0], fold: 0.4 }]]); man(c, 'zombie', [zst[0], 0, 0], PI, pz); }
      else if (t < B) thing(c, 'zombie', lerp(zst, zon, up), zM, { aR: [2.2 + 0.3 * Math.sin(t), 0.4], aL: [2.0 - 0.3 * Math.sin(t), 0.4], legR: 0.75 * up + 0.2 * Math.sin(t), legL: 0.6 * up - 0.2 * Math.sin(t), hurt: fade(t - 19, 7, 0.3, 6) });
      else { const e = t - B, [q, a] = fall([4.3, 1.5, 0], [0.2, 0.14, 0], e, 0.17); thing(c, 'zombie', q, mm(rotZ(1.05 + Math.min(0.55, a * 0.06)), rotY(PI)), { aR: [2.2, 0.8], aL: [1.6, 0.8], legR: 0.3, legL: 0, hurt: fade(e, 8, 0.2, 7) }); }
      [[5.0, 0.1, 0], [5.8, -0.9, 1], [6.0, 1.0, 2]].forEach(([fx, z, i]) => { const h = B + [0, 3, 4][i]; foe(c, [fx, 0, z], PI, t, { kind: ['husk', 'skeleton', 'zombie'][i], seed: i, hits: [[h, [1, 0, z * 0.4], 2.4 + 0.3 * i, 0.4]] }); });
      if (going && !c.solid()) slab(c, [x - 0.12, at[1] + 1.05, 0.05], [1, 0.15, 0], 0.44, 0.05, 0.75 * smooth(S, S + 3, t), { x: [0, 1, 0] });
      stack(c, [4.6, 1.2, 0], [1, 0, 0], 2, B, t, { s: 0.6, th: 0.09, from: 0.8 }); smack(c, [4.75, 1.2, 0], [1, 0, 0], B, t, 1.3); crown(c, [-0.5, 0, 0], 1, 0.3, S, t, { dir: [-1, 0, 0] }); crown(c, [7.0, 0, 0], 1.3, 0.4, B + 11, t); lighten(c, r, B + 1, t);
      for (let i = 0; i < 4; i++) { const s = S + 3 + i * 4.4; footfall(c, [keysN(s, XK), 0, i % 2 ? 0.2 : -0.2], 1, s, t); }
    },
  });
  //# end barge

  //# gotit
  scene({
    id: 'gotit', name: 'Got It', kind: 'Core move, Level 10', length: 100, night: false, ground: false,
    options: [{ key: 'v', label: 'Press', values: [['horns', 'Tap: a ravager'], ['ball', 'Tap: a fireball'], ['shield', 'Hold: behind your load'], ['roof', 'Sneaking: a roof']] }],
    camFor: o => ({ horns: { target: [0.6, 1.3, 0], yaw: -PI / 2 + 0.34, pitch: 0.18, dist: 8 }, ball: { target: [1.4, 1.7, 0], yaw: -PI / 2 + 0.55, pitch: 0.16, dist: 8 }, shield: { target: [0.4, 1.4, 0], yaw: -PI / 2 + 0.62, pitch: 0.2, dist: 7.6 }, roof: { target: [0, 1.5, 0], yaw: -PI / 2 + 0.3, pitch: 0.0, dist: 7.2 } })[o.v],
    about: 'Hands up. The next thing that comes at you, you catch, and now you are holding it: an arrow, a fireball, a lit block of TNT, a ravager by the horns. Get down on one knee with something overhead and it is a roof for whoever crouches next to you.',
    beats: [[0, '']],
    beatsFor: o => ({
      horns: [[0, 'It is not going to stop'], [18, 'Hands up, one foot back'], [28, 'By the horns. It drives you back, and the ground piles up behind your heels'], [48, 'And stops'], [60, 'Up onto its hind legs'], [74, 'And over']],
      ball: [[0, 'A ghast\'s fireball, coming down'], [20, 'Hands up'], [26, 'Caught. It scorches the chalk black'], [44, 'It is yours now, and it weighs what it weighed'], [54, 'Send it back']],
      shield: [[0, 'Somebody else\'s front door, more or less'], [14, 'Get it between you and them'], [28, 'Everything stops in it'], [60, 'And it is still a thing you can throw']],
      roof: [[0, 'The sky is falling on four of you'], [14, 'One knee, both hands up'], [30, 'It holds. It holds again'], [70, 'Each hit goes down through you into the ground, and not into them']],
    })[o.v],
    build: ['The catch is a 20-tick window; a boss\'s melee blow is stopped, not caught.', 'A caught projectile keeps its owner until it is thrown, then it is yours.', 'A roof stops things from above for anyone within 3 blocks; each hit drains stamina.'],
    stage(c, o) { stageGround(c, { horns: [-6, 6, -4, 4], ball: [-4, 4, -4, 4], shield: [-3, 3, -3, 3], roof: [-4, 4, -4, 4] }[o.v]); tree(c, -8, -8, 4); tree(c, 9, -9, 5, 1.2); tree(c, 1, -12, 4.6); },
    follow(t, o) { return ({ horns: add([-0.7 * smooth(28, 50, t) - 1.9 * smooth(72, 84, t), 0, 0], jolt(t, [[28, 0.7], [80, 1.2]])), ball: jolt(t, [[26, 0.5]]), shield: jolt(t, [[30, 0.15], [36, 0.15], [42, 0.15], [50, 0.5]]), roof: jolt(t, [[32, 0.5], [46, 0.6], [62, 0.8]]) })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    horns(c, t) {
      const M = 28, ST = 50, FL = 74, H = 82, slide = 1.9 * easeOut((t - M) / (ST - M)), hx = -0.6 - (t < M ? 0 : slide), D = [dent(-1.2, 1.9, 0, 0, 0)];
      const furrow = (x, z, s) => { const k = s > M ? smooth(M, M + 2, s) : 0; if (!k) return [0, 0, 0, 0]; const a = -0.75, b = -0.6 - 1.9 * easeOut((s - M) / (ST - M)) - 0.45, dz = Math.abs(Math.abs(z) - 0.0), inx = x < a + 0.4 && x > b, ridge = Math.exp(-((x - b + 0.35) ** 2) * 2.2) * Math.exp(-z * z * 0.6); return [(inx ? -0.2 * Math.exp(-z * z * 1.4) : 0) * k + 0.34 * ridge * k * smooth(M, ST, s), 0.55 * ridge * k * (x - b + 0.35 > 0 ? -1 : 1), 0.3 * z * ridge, (inx ? 0.7 * Math.exp(-z * z) : 0) + ridge * k * 0.8]; };
      const DD = [dent(-5.2, -0.2, 2.2, 0.4, H, { n: 3 })];
      terrain(c, t, [-6, 6, -4, 4], DD, { wave: furrow });
      if (!c.solid() && t > M) c.disc([hx + 0.7, -0.1, 0], UP, 1.0, bru(c), (c.glow() ? 0.15 : 0.7) * smooth(M, M + 6, t) * (1 - smooth(ST, ST + 30, t)), 0);
      const rx = t < M ? mixN(9.5, hx + 2.8, clamp(t / M, 0, 1)) : hx + 2.8, tip = keysN(t, [[ST + 4, 0], [FL, 0.55], [FL + 4, 1.9, 'i'], [H, PI, 'l'], [200, PI]]), REL = FL + 4, ro = { walk: t < M ? 0.75 * Math.sin(t * 0.9) : 0.55 * Math.sin(t * 1.1) * (1 - smooth(ST - 4, ST + 6, t)) + (t > H ? 0.5 * Math.sin(t * 0.8) * (1 - smooth(H, H + 20, t)) : 0), nod: t < M ? 0.35 : 0.45, hurt: fade(t - H, 10, 0.3, 8) };
      const at = [hx, 0, 0], h0 = horns([rx, 0, 0], PI, ro), g0 = mul(add(h0[0], h0[1]), 0.5), gp = lerpKeys(t, [[ST + 4, g0], [FL, [hx + 0.42, 2.0, 0]], [REL, [hx - 0.35, 2.15, 0], 'l'], [H, [-4.1, 0.35 + groundY([-5.2, 0, 0], H + 8, DD), 0], 'l'], [200, [-4.1, 0.35 + groundY([-5.2, 0, 0], H + 8, DD), 0]]]), base0 = [rx + 1.0, 0, 0];
      ravagerAt(c, add(gp, mv(rotZ(tip), sub(base0, g0))), mm(rotZ(tip), rotY(PI)), ro);
      const hp = t < REL ? h0.map(q => add(gp, mv(rotZ(tip), sub(q, g0)))) : null;
      const pose = keys(t, [[0, STAND], [10, READY], [20, { sink: 3, fold: 0.15, fr: [-7, 2.6], fl: [3, 2.6], aR: [1.75, 0.2], aL: [1.75, 0.2], nod: 0 }], [M, { sink: 3.4, fold: 0.3, fr: [-8, 2.6], fl: [3, 2.6], aR: [1.6, 0.15], aL: [1.6, 0.15] }], [M + 4, { sink: 5, fold: 0.62, fr: [-10, 3], fl: [2, 3], hx: -2, aR: [1.7, 0.1], aL: [1.7, 0.1], nod: 0.1 }, 'o'], [ST, { sink: 5.4, fold: 0.7, fr: [-10, 3], fl: [1, 3], hx: -2, aR: [1.7, 0.1], aL: [1.7, 0.1], nod: 0.1 }], [ST + 8, { sink: 6.6, fold: 0.5, fr: [-7, 3], fl: [2, 3], hx: -1, aR: [1.7, 0.1], aL: [1.7, 0.1], nod: 0.2 }], [FL, { sink: 0.4, fold: -0.25, fr: [-4, 3], fl: [4, 3], aR: [2.7, 0.1], aL: [2.7, 0.1], nod: 0.4 }], [FL + 5, { sink: 1.6, fold: -0.7, fr: [-4, 3], fl: [4, 3], aR: [3.6, 0.1], aL: [3.6, 0.1], nod: 0.6 }, 'o'], [H + 2, { sink: 3.6, fold: -0.5, fr: [-4, 3], fl: [4, 3], aR: [3.7, 0.3], aL: [3.7, 0.3], nod: 0.4 }], [H + 14, { sink: 0.4, fold: 0, fr: [-2, 2], fl: [2, 2], aR: [0.45, 0.5], aL: [0.45, 0.5] }]]);
      const hold = hp ? smooth(M - 3, M, t) : 0, hd = 0, r = man(c, 'hero', at, 0, Object.assign({}, pose, hp && t > M - 3 ? { onR: hp[1][2] > hp[0][2] ? hp[1] : hp[0], onL: hp[1][2] > hp[0][2] ? hp[0] : hp[1], kR: hold, kL: hold } : {}, { chalk: 0.55, strain: 0.8 * smooth(M, M + 10, t) * (1 - smooth(FL + 2, FL + 10, t)) }));
      stack(c, [hx + 0.85, 1.25, 0], [-1, 0, 0], 3, M, t, { s: 0.7, th: 0.09, from: 1.2 });
      crown(c, [-1.1, 0, 0], 1.4, 0.5, M, t, { dir: [-1, 0, 0] }); if (t > M && t < ST) crown(c, [hx - 0.5, 0, 0], 0.8, 0.3, t - (t % 7), t, { life: 14, a: 0.4, dir: [-1, 0, 0] });
      stack(c, [-5.2, 1.5, 0], [0, -1, 0], 3, H, t, { s: 1.0, th: 0.1, from: 1.4 }); crown(c, [-5.2, 0, -0.1], 2.6, 0.9, H, t); clods(c, [-5.2, 0.2, 0], 16, H, t, { out: 0.2, up: 0.3 }); lighten(c, r, FL + 3, t);
    },
    ball(c, t) {
      const C = 26, T = 58, HIT = 70, D = [dent(-1.6, 0, 1.3, 0.2, C, { n: 2 })], src = [8.5, 6.6, -2.5], g = groundY([-1.6, 0, 0], t, D);
      terrain(c, t, [-4, 4, -4, 4], D);
      const pose = keys(t, [[0, STAND], [10, Object.assign({}, READY, { nod: 0.35 })], [20, { sink: 2, fold: -0.1, fr: [-4, 2.4], fl: [3, 2.4], aR: [2.1, 0.12], aL: [2.1, 0.12], nod: 0.35 }], [C, { sink: 2.4, fold: -0.05, fr: [-4, 2.4], fl: [3, 2.4], aR: [2.05, 0.05], aL: [2.05, 0.05], nod: 0.3 }], [C + 4, { sink: 6, fold: 0.05, fr: [-6, 2.8], fl: [3, 2.8], hx: -2.6, aR: [1.7, 0.05], aL: [1.7, 0.05], nod: 0.1 }, 'o'], [C + 18, { sink: 1.4, fold: 0.1, fr: [-3, 2.4], fl: [3, 2.4], aR: [1.3, 0.05], aL: [1.3, 0.05], nod: -0.1 }], [T - 8, { sink: 3, fold: -0.1, turn: -0.95, fr: [-6, 2.4], fl: [3, 2.4], hx: -2.6, aR: [2.5, 0.3], aL: [1.6, 0.6], look: -0.1, nod: 0.3 }], [T, { sink: 1, fold: 0.35, turn: 0.75, fr: [-7, 2.4, 1], fl: [5, 2.4], hx: 3, aR: [2.1, -0.2], aL: [0.2, 0.4], nod: 0.3 }, 'i'], [T + 7, { sink: 1.8, fold: 0.75, turn: 1.0, fr: [-7, 2.4, 3], fl: [5, 2.4], hx: 3.4, aR: [0.9, -0.4], aL: [-0.4, 0.4], nod: 0.2 }, 'o'], [T + 18, { sink: 0, fold: 0, fr: [-2, 1.4], fl: [2, 1.4], aR: [0.4, 0.5], aL: [0.4, 0.5], nod: 0.3 }]]);
      const at = [-1.6, g, 0], b = bones('hero', at, 0, pose), two = t < T - 14, palmP = t < T - 14 ? add(mul(add(b.handR, b.handL), 0.5), mv(b.B, [0.3, 0.05, 0])) : lerp(add(mul(add(b.handR, b.handL), 0.5), mv(b.B, [0.3, 0.05, 0])), add(b.handR, mul(norm(sub(b.handR, b.shR)), 0.36)), smooth(T - 14, T - 9, t));
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, { strain: 0.34 * smooth(C, C + 5, t) * (1 - smooth(T, T + 5, t)) }));
      const catchP = (() => { const b2 = bones('hero', [-1.6, 0, 0], 0, { sink: 2.4, fold: -0.05, fr: [-4, 2.4], fl: [3, 2.4], aR: [2.05, 0.05], aL: [2.05, 0.05], nod: 0.3 }); return add(mul(add(b2.handR, b2.handL), 0.5), mv(b2.B, [0.3, 0.05, 0])); })();
      const p = t < C ? lerp(src, catchP, clamp(t / C, 0, 1)) : t < T ? palmP : lerp(palmP0(this), add(src, [0, 0, 0]), clamp((t - T) / (HIT - T), 0, 1));
      if (t < HIT) fireball(c, p, 0.36, t); if (t >= T && t < HIT) riders(c, p, sub(src, [-1, 2, 0]), 2, smooth(T, T + 2, t), 0.42);
      ghast(c, add(src, [0.6, 0.25 * Math.sin(t * 0.08) - 0.16 * Math.max(0, t - HIT - 4) , 0]), yawTo(src, [-1.6, 0, 0]), { hurt: fade(t - HIT, 14, 0.5, 10), open: fade(t, 8, 0.1, 7), roll: 0.02 * Math.max(0, t - HIT) });
      smack(c, src, sub(src, [-1.6, 2, 0]), HIT, t, 2.2); stack(c, sub(src, mul(norm(sub(src, [-1.6, 2, 0])), 1.1)), sub(src, [-1.6, 2, 0]), 2, HIT, t, { s: 0.8, th: 0.1, from: 1 });
      if (c.solid() === false && t >= C && t < C + 20) { puff(c, add(palmP, [0, 0.1, 0]), 0.5, 0.35 * (1 - (t - C) / 20), 3, [0.2, 0.18, 0.18]); }
      stack(c, [-1.6, 0.5, 0], [0, -1, 0], 2, C, t, { s: 0.5, th: 0.07, from: 1.2 }); crown(c, [-1.8, 0, 0], 1.3, 0.45, C, t); clods(c, [-1.6, 0.1, 0], 8, C, t, { out: 0.14, up: 0.2 }); lighten(c, r, T + 1, t);
    },
    shield(c, t) {
      const T = 72, D = [dent(-1.2, 0, 1.1, 0.1, 50, { lip: 0.5 })], g = groundY([-1.2, 0, 0], t, D), at = [-1.2, g, 0], k = smooth(6, 16, t);
      terrain(c, t, [-3, 3, -3, 3], D);
      const hits = [28, 32, 36, 41, 46, 50], rec = hits.reduce((m, h, i) => Math.max(m, fade(t - h, 7, 0.3, 6) * (i === 5 ? 1.6 : 0.6)), 0);
      const pose = keys(t, [[0, Object.assign({}, OVER)], [6, OVER], [16, { sink: 3.6, fold: 0.34, fr: [-7, 2.6], fl: [3, 2.6], aR: [1.35, 0.1], aL: [1.35, 0.1], nod: 0.05 }], [T - 10, { sink: 3.6, fold: 0.34, fr: [-7, 2.6], fl: [3, 2.6], aR: [1.35, 0.1], aL: [1.35, 0.1], nod: 0.05 }], [T - 3, { sink: 5, fold: 0.05, fr: [-7, 2.6], fl: [3, 2.6], hx: -3, aR: [1.2, 0.1], aL: [1.2, 0.1] }], [T, { sink: 1.4, fold: 0.5, fr: [-7, 2.6], fl: [5, 2.6], hx: 3.4, aR: [1.6, 0.04], aL: [1.6, 0.04], nod: -0.2 }, 'i'], [T + 16, { sink: 0.2, fold: 0, fr: [-2, 1.4], fl: [2, 1.4], aR: [0.4, 0.5], aL: [0.4, 0.5] }]]);
      pose.hx = (pose.hx || 0) - 1.6 * rec; pose.sink = (pose.sink || 0) + 0.8 * rec;
      const b = bones('hero', at, 0, pose), S0 = seat(b, 'wall', 0), front = add(at, [0.85 - 0.08 * rec, 1.45 + 0.05, 0]), FM = mm(rotZ(-0.1), I3), slabAt = t < T ? lerp(S0.at, front, k) : null, SM = t < T ? mixM(frameY([1, 0, 0], [0, -1, 0]), FM, k) : FM;
      const hands = t < T && k > 0 ? { onR: add(slabAt, mv(SM, [-0.32, -0.25, 0.45])), onL: add(slabAt, mv(SM, [-0.32, -0.25, -0.45])), kR: k, kL: k } : {};
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, hands, { strain: 0.5 * (1 - smooth(T, T + 5, t)) }));
      const fly = t >= T ? arc([-0.1, 1.5, 0], [6.4, 1.3, 0], 0.3, T, T + 11)(Math.min(t, T + 11)) : null, W0 = t < T ? slabAt : fly, WM = t < T ? SM : mm(rotZ(-0.1 - 0.02 * (t - T)), I3);
      if (t < T + 11) thing(c, 'wall', W0, WM, { w: 3, h: 3 });
      else if (c.solid()) for (let i = 0; i < 9; i++) for (let m = 0; m < 2; m++) { const [q, a] = fall([6.3, 0.5 + (i % 3), Math.floor(i / 3) - 1], [0.06 + 0.12 * hash(i, m), 0.1 + 0.12 * hash(i, m + 3), 0.12 * (hash(i, m + 5) - 0.5)], t - T - 11, 0.2); c.box(q, 0.24, 0.2, 0.24, i + a * 0.1, a * 0.15 * (a < 20 ? 1 : 0), 0, mul(BRICK, 0.85 + 0.2 * hash(i, 9)), 1); }
      if (t < T) for (const s of [1, -1]) palm(c, add(W0, mv(WM, [-0.33, -0.1, 0.45 * s])), mv(WM, [-1, 0, 0]), mv(WM, [0, 1, 0]), 0.3, 0.9 * k);
      // someone behind you
      man(c, 'ally', [-2.5, 0, 0.35], 0, keys(t, [[0, STAND], [16, STAND], [26, { sink: 5, fold: 0.5, fr: [-3, 1.4], fl: [3, 1.4], aR: [2.2, 0.1], aL: [2.1, 0.1], nod: -0.4 }], [58, { sink: 5, fold: 0.5, fr: [-3, 1.4], fl: [3, 1.4], aR: [2.2, 0.1], aL: [2.1, 0.1], nod: -0.4 }], [70, STAND]]));
      const arch = [[6.8, 0.4], [7.6, -1.4], [6.6, 1.8]];
      arch.forEach(([x, z], i) => { const h = t >= T + 11 - i * 0.2; foe(c, [x, 0, z], PI, t, { kind: 'skeleton', seed: i, hits: [[T + 11 + i, [1, 0, z * 0.3], 2.2, 0.4]] }); });
      hits.forEach((h, i) => { const [x, z] = arch[i % 3], from = [x - 0.6, 1.4, z], stuck = [0.28, 0.6 + 1.6 * hash(5, i), -0.9 + 1.8 * hash(6, i)], F = 7; if (i === 5) { if (t < h && t > h - 9) thing(c, 'tnt', arc([6, 1.6, 0.4], [0.1, 1.5, 0], 1.2, h - 9, h)(t), rotZ(-0.4 * t), { lit: Math.floor(t / 2) % 2 === 0 }); if (!c.solid() && t >= h && t < h + 12) { const e = (t - h) / 12; c.glowAt([0.4, 1.5, 0], 1.6 + 1.6 * e, c.glow() ? [1, 0.75, 0.45] : [0.85, 0.83, 0.8], (c.glow() ? 0.7 : 0.5) * (1 - e)); } return; }
        if (t >= h - F && t < h) shaft(c, lerp(from, add([-1.2 + 0.85, g + 1.5, 0], stuck), clamp((t - h + F) / F, 0, 1)), sub(add([-0.4, 1.5, 0], stuck), from)); else if (t >= h && t < T + 11) shaft(c, add(W0, mv(WM, [stuck[0] + 0.02, stuck[1] - 1.45, stuck[2]])), mv(WM, norm(sub([-0.4, 1.5, 0], from))));
        if (t >= h && t < h + 8) puff(c, add([-0.05, g + 0, 0], [0, stuck[1], stuck[2]]), 0.25, 0.4 * (1 - (t - h) / 8), i); });
      crown(c, [-1.4, 0, 0], 1, 0.3, 50, t, { dir: [-1, 0, 0] }); if (t >= T + 1 && t < T + 11) riders(c, add(W0, [-0.1, 0, 0]), [1, 0, 0], 3, 1, 0.8); stack(c, [6.1, 1.3, 0], [1, 0, 0], 3, T + 11, t, { s: 0.9, th: 0.1, from: 0.8 }); crown(c, [6.6, 0, 0], 1.8, 0.8, T + 11, t, { earth: 0.05 }); lighten(c, r, T + 1, t);
    },
    roof(c, t) {
      const hits = [32, 46, 62], big = hits.reduce((m, h, i) => Math.max(m, fade(t - h, 10, 0.4, 9) * (0.6 + 0.3 * i)), 0), D = hits.map((h, i) => dent(0, 0, 1.3 + 0.25 * i, 0.09 + 0.03 * i, h, { lip: 0.4 })), g = groundY([0, 0, 0], t, D);
      terrain(c, t, [-4, 4, -4, 4], D);
      const KN = { sink: 7.2, fold: 0.12, fr: [-6, 2], fl: [5, 2.4], aR: [2.95, 0.16], aL: [2.95, 0.16], nod: 0.1 }, pose = keys(t, [[0, OVER], [6, OVER], [16, KN], [100, KN]]);
      pose.sink += 0.9 * big; pose.fold += 0.12 * big; pose.nod -= 0.3 * big;
      const at = [0, g, 0], b = bones('hero', at, 0, pose), top = lerp(b.shR, b.shL, 0.5), S = { at: add(top, [0, 0.62 + 0.02 - 0.05 * big, 0]) }, M = mm(rotX(0.03 * Math.sin(t * 1.4) * big), I3);
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, { onR: add(S.at, [0, -0.02, 0.42]), onL: add(S.at, [0, -0.02, -0.42]), chalk: 0.86, strain: 0.55 + 0.45 * big }));
      thing(c, 'slab', S.at, M, { n: 5, low: 0.3 });
      [[-1.45, 0.75, 'ally'], [1.5, 0.5, 'ally2'], [0.3, -1.6, 'ally3']].forEach(([x, z, who], i) => { const go = smooth(4 + i * 3, 18 + i * 2, t), from = [x * 2.6, 0, z * 2.4], p = lerp(from, [x, 0, z], go), y = yawTo(from, [0, 0, 0]); p[1] = groundY(p, t, D); man(c, who, p, y, go < 0.98 ? jog(t * 0.5 + i, 0.9 * (1 - go * 0.5)) : { sink: 6 + 0.8 * big, fold: 0.6, fr: [-3, 1.4], fl: [3, 1.4], aR: [2.5, 0.15], aL: [2.4, 0.15], nod: -0.4 }); });
      hits.forEach((h, i) => { const to = [[0.8, 0, 0.5], [-0.9, 0, -0.3], [0.1, 0, 0.2]][i], sz = 0.36 + 0.16 * i, from = [to[0] + 4, 13, to[2] - 3]; if (t < h && t > h - 16) { const k = clamp((t - h + 16) / 16, 0, 1), q = lerp(from, add(S.at, add(to, [0, 0.5 + sz, 0])), k); thing(c, 'boulder', q, rotZ(t * 0.3), { r: sz * 1.6 }); shade(c, add(to, [0, 0, 0]), 1.2, k * 0.5); }
        if (t >= h) { const e = t - h; if (c.solid()) for (let m = 0; m < 8; m++) { const a = m / 8 * TAU + i, [q, an] = fall(add(S.at, add(to, [0, 0.6, 0])), [Math.cos(a) * 0.16, 0.2 + 0.1 * hash(i, m), Math.sin(a) * 0.16], e, 0.12); c.box(q, 0.16, 0.14, 0.16, a + an * 0.2, an < 40 ? an * 0.2 : 0, 0, mul(STONE, 0.8 + 0.3 * hash(m, i)), 1); } stack(c, add(S.at, add(to, [0, 0.6, 0])), [0, -1, 0], i + 1, h, t, { s: 0.7, th: 0.08, from: 1.2 }); crown(c, add(S.at, add(to, [0, 0.45, 0])), 1.5 + 0.3 * i, 0.5, h, t, { life: 20, earth: 0.05 }); crown(c, [0, 0, 0], 1.2 + 0.25 * i, 0.3, h + 2, t, { life: 18 }); } });
    },
  });
  //# end gotit

  //# style
  scene({
    id: 'style', name: 'Grappler', kind: 'The fighting style, its dodge and its counter', length: 92, night: false, ground: false,
    options: [{ key: 'v', label: 'Show', values: [['blows', 'Empty hands'], ['loaded', 'Hands full'], ['slip', 'Slip Under, and the counter']] }],
    camFor: o => ({ blows: { target: [0.9, 1.1, 0], yaw: -PI / 2 + 0.36, pitch: 0.2, dist: 5.9 }, loaded: { target: [0.9, 1.2, 0], yaw: -PI / 2 + 0.36, pitch: 0.2, dist: 6.1 }, slip: { target: [1.3, 1.1, 0], yaw: -PI / 2 - 0.16, pitch: 0.18, dist: 6 } })[o.v],
    about: 'Forearm, shoulder, and up and over: wrestling, sumo and the hammer throw. Every blow starts in the feet. With something in your hands the something is the weapon, and the third blow is a boot. The dodge doesn\'t go back, it goes under, and it leaves you standing behind them.',
    beats: [[0, '']],
    beatsFor: o => ({
      blows: [[0, 'Low, feet apart'], [15, 'Forearm'], [31, 'Shoulder'], [44, 'Hips under it'], [62, 'Up, over, down']],
      loaded: [[0, 'An anvil on the shoulder'], [17, 'The anvil goes first'], [38, 'Both hands: the anvil is the hammer'], [60, 'And the boot'], [76, 'Back on the shoulder']],
      slip: [[0, 'It winds up'], [14, 'Under the arm'], [24, 'You are behind it'], [34, 'Arms round the waist'], [46, 'Over backwards, and onto its friend'], [66, 'Up again']],
    })[o.v],
    build: ['One class on `FightingStyles`; the load changes the blows\' art and the third blow, not the input.', 'Slip Under needs a foe within 4 blocks; with none it is a shoulder roll. Each weight held shortens it.'],
    stage(c, o) { stageGround(c, { blows: [-3, 7, -4, 4], loaded: [-3, 7, -4, 4], slip: [-3, 8, -4, 4] }[o.v]); tree(c, -7, -8, 4); tree(c, 8, -9, 5, 1.2); tree(c, 1, -12, 4.6); },
    follow(t, o) { return ({ blows: jolt(t, [[15, 0.2], [31, 0.35], [63, 0.8]]), loaded: jolt(t, [[17, 0.4], [38, 0.8], [60, 0.4]]), slip: jolt(t, [[47, 0.9]]) })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    blows(c, t) {
      const D = [dent(2.5, 0.1, 1.4, 0.26, 63)]; terrain(c, t, [-3, 7, -4, 4], D);
      const x = keysN(t, [[0, -1.3], [8, -1.3], [15, -0.75, 'i'], [22, -0.6], [27, -0.4], [31, 0.35, 'i'], [38, 0.6], [46, 0.75], [92, 0.75]]);
      const pose = keys(t, [[0, READY], [10, { sink: 3, fold: 0.1, turn: -0.95, hx: -2, fr: [-4, 2.4], fl: [3, 2.4], aR: [1.3, 0.9], aL: [0.9, 0.4], look: 0.1 }, 'o'], [15, { sink: 2.6, fold: 0.3, turn: 0.7, hx: 2.4, fr: [-6, 2.4, 0.8], fl: [5, 2.4], aR: [1.45, -0.55], aL: [0.2, 0.5] }, 'i'], [20, { sink: 3, fold: 0.38, turn: 1.0, hx: 2.4, fr: [-6, 2.4, 1], fl: [5, 2.4], aR: [1.4, -0.75], aL: [0.1, 0.5] }, 'o'], [26, { sink: 5.4, fold: 0.6, turn: 0.2, fr: [-3, 2.4], fl: [4, 2.4], aR: [0.6, 0.2], aL: [0.6, 0.3] }], [31, { sink: 1.6, fold: 0.5, turn: 1.0, tilt: -0.1, hx: 3.4, fr: [-7, 2.4, 0.8], fl: [5, 2.4], aR: [0.2, -0.2], aL: [0.4, 0.5], nod: -0.2 }, 'i'], [38, { sink: 2, fold: 0.5, turn: 0.95, hx: 3.4, fr: [-7, 2.4, 0.8], fl: [5, 2.4], aR: [0.3, -0.1], aL: [0.4, 0.5], nod: -0.2 }], [46, UNDER], [50, STRAIN], [56, Object.assign({}, OVER, { fold: -0.3 }), 'o'], [59, Object.assign({}, OVER, { fold: -0.4, sink: 2 })], [63, { sink: 4.6, fold: 1.0, fr: [-6, 2.6], fl: [4, 2.6], hx: 1, aR: [1.3, 0.1], aL: [1.3, 0.1], nod: -0.4 }, 'i'], [72, { sink: 4, fold: 0.85, fr: [-6, 2.6], fl: [4, 2.6], hx: 1, aR: [1.0, 0.15], aL: [1.0, 0.15], nod: -0.4 }], [86, READY]]);
      const at = [x, groundY([x, 0, 0], t, D), 0], b = bones('hero', at, 0, pose), Z3 = [1.68, 1.0, 0.05], g = smooth(46, 50, t);
      let hands = {};
      if (t < 46) foe(c, [mixN(4.8, 1.68, smooth(20, 44, t)), 0, 0.05], PI, t, { kind: 'zombie', walk: t < 44, seed: 4 });
      else if (t < 63) { const S = seat(b, 'zombie', 0), up = smooth(47, 56, t), dn = smooth(59, 63, t), mid = dn > 0 ? bez(S.at, [2.5, 2.3, 0], [2.5, 0.35, 0.1], dn * dn) : bez(Z3, [1.65, 2.1, 0], S.at, up), M = dn > 0 ? mixM(S.M, frameY([0.1, 0, -1], [0, 1, 0]), dn) : mixM(rotY(PI), S.M, up); thing(c, 'zombie', mid, M, flail(t, 0.8)); hands = { onR: add(mid, mv(M, [0, 0.2, 0.0])), onL: add(mid, mv(M, [0, -0.35, 0.0])), kR: g, kL: g }; const o = sub(hands.onR, hands.onL); if (o[2] < 0) { const q = hands.onR; hands.onR = hands.onL; hands.onL = q; } }
      else thing(c, 'zombie', [2.5, 0.18 + groundY([2.5, 0, 0.1], t, D) + 0.25 * fade(t - 63, 10, 3, 6), 0.1], frameY([0.1, 0, -1], [0, 1, 0]), { aR: [1.6, 0.9], aL: [1.2, 0.9], legR: 0.3, legL: 0, hurt: fade(t - 63, 9, 0.3, 8) });
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, hands, { strain: 0.16 * g * (1 - smooth(63, 70, t)) }));
      foe(c, [0.15, 0, 0.05], PI, t, { swings: [], hits: [[15, [1, 0, -0.75], 2.4, 0.2]] }); foe(c, [mixN(3.4, 1.35, smooth(8, 28, t)), 0, 0], PI, t, { kind: 'husk', walk: t < 28, seed: 2, hits: [[31, [1, 0, 0.85], 3.0, 0.35]] });
      smack(c, [-0.05, 1.25, 0.05], [1, 0, -0.7], 15, t, 0.9); smack(c, [1.15, 1.1, 0], [1, 0, 0.2], 31, t, 1.1);
      crown(c, [2.5, 0, 0.1], 1.4, 0.5, 63, t); clods(c, [2.5, 0.1, 0], 10, 63, t); crown(c, [0.2, 0, 0], 0.7, 0.2, 31, t, { life: 14, a: 0.4 }); crown(c, [-1.0, 0, 0], 0.6, 0.16, 15, t, { life: 12, a: 0.35 });
      stack(c, [2.5, 0.42 - 0.2, 0.1], [0, -1, 0], 1, 63, t, { s: 0.6, th: 0.08, from: 1.6 });
    },
    loaded(c, t) {
      const D = [dent(1.9, 0.1, 1.7, 0.4, 38, { n: 2 })]; terrain(c, t, [-3, 7, -4, 4], D);
      const x = keysN(t, [[0, -1.2], [10, -1.3], [17, -0.35, 'i'], [26, -0.1], [32, 0.35], [38, 0.7, 'i'], [50, 0.95], [60, 1.25], [92, 1.25]]);
      const pose = keys(t, [[0, YOKE_L], [11, Object.assign({}, YOKE_L, { turn: 0.7, sink: 3.4, hx: -2.4, fr: [-4, 2.4], fl: [3, 2.4] })], [17, Object.assign({}, YOKE_L, { turn: -0.85, sink: 2.4, fold: 0.42, hx: 3, fr: [-6, 2.4, 0.8], fl: [5, 2.4], aR: [0.2, 0.7] }), 'i'], [22, Object.assign({}, YOKE_L, { turn: -0.95, sink: 2.8, fold: 0.42, hx: 3, fr: [-6, 2.4, 0.8], fl: [5, 2.4], aR: [0.2, 0.7] })], [31, Object.assign({}, OVER, { fold: -0.5, sink: 3, hx: -2.4, fr: [-4, 2.6], fl: [4, 2.6], nod: 0.2 })], [38, { sink: 4.6, fold: 0.95, hx: 2, fr: [-6, 2.6], fl: [5, 2.6], aR: [1.45, 0.06], aL: [1.45, 0.06], nod: -0.4 }, 'i'], [46, { sink: 4.4, fold: 0.9, hx: 1.6, fr: [-6, 2.6], fl: [5, 2.6], aR: [1.3, 0.06], aL: [1.3, 0.06], nod: -0.4 }], [54, Object.assign({}, YOKE_L, { sink: 2.6, fr: [2, 2, 5], fold: 0.1 })], [60, Object.assign({}, YOKE_L, { sink: 1.2, fold: -0.38, fr: [11, 0.5, 10.5], fl: [-1, 2.2], aR: [-0.5, 0.6], nod: 0.2 }), 'i'], [65, Object.assign({}, YOKE_L, { sink: 1.2, fold: -0.34, fr: [11, 0.5, 10.2], fl: [-1, 2.2], aR: [-0.5, 0.6], nod: 0.2 })], [76, YOKE_L]]);
      const at = [x, groundY([x, 0, 0], t, D), 0], b = bones('hero', at, 0, pose), SL = seat(b, 'anvil', -1), SO = seat(b, 'anvil', 0), up = smooth(24, 30, t) * (1 - smooth(46, 54, t)), sw = smooth(31, 38, t) * (1 - smooth(44, 50, t));
      const front = add(mul(add(b.handR, b.handL), 0.5), mv(b.B, [0.0, -0.42, 0])), mid = lerp(lerp(SL.at, SO.at, up), front, sw), M = mixM(mixM(SL.M, SO.M, up), mm(b.W, rotZ(-1.2)), sw);
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, { onL: up > 0.02 ? add(mid, mv(M, [-0.3 * sw, 0.1 * sw - 0.4 * up * (1 - sw), -0.3])) : SL.L, kL: 1, onR: add(mid, mv(M, [-0.3 * sw, 0.1 * sw - 0.4 * up * (1 - sw), 0.3])), kR: up, strain: 0.34 }));
      thing(c, 'anvil', mid, M);
      foe(c, [0.75, 0, -0.15], PI, t, { hits: [[17, [1, 0, -0.9], 2.8, 0.35]] }); foe(c, [mixN(4, 1.95, smooth(10, 32, t)), 0, 0.1], PI, t, { kind: 'husk', walk: t < 32, seed: 1, hits: [[38, [1, 0, 1.4], 0.9, 0.05]] }); foe(c, [mixN(6, 2.25, smooth(24, 56, t)), 0, 0], PI, t, { walk: t < 56, seed: 5, hits: [[60, [1, 0, -0.1], 4, 0.45]] });
      smack(c, [0.5, 1.4, -0.15], [1, 0, -0.5], 17, t, 1); stack(c, [0.45, 1.5, -0.2], [1, 0, -0.35], 2, 17, t, { s: 0.42, th: 0.08, from: 0.8 }); smack(c, [2.0, 1.1, 0], [1, 0.2, 0], 60, t, 1); stack(c, [1.95, 0.85, 0.12], [1, 0.1, 0], 2, 60, t, { s: 0.36, th: 0.08, from: 0.7 });
      stack(c, [1.9, 0.12, 0.1], [0, -1, 0], 2, 38, t, { s: 0.7, th: 0.09, from: 1.4 }); crown(c, [1.9, 0, 0.1], 1.7, 0.6, 38, t); clods(c, [1.9, 0.1, 0], 12, 38, t);
    },
    slip(c, t) {
      const H = 47, D = [dent(3.5, 0.1, 1.8, 0.42, H, { n: 2 })]; terrain(c, t, [-3, 8, -4, 4], D);
      const x = keysN(t, [[0, -1.0], [12, -1.0], [21, 1.35], [28, 1.35], [34, 1.05], [92, 1.05]]), z = keysN(t, [[0, 0], [12, 0], [16.5, 0.72], [21, 0.3], [28, 0], [92, 0]]), yaw = keysN(t, [[0, 0], [15, 0], [26, -PI], [92, -PI]]);
      const pose = keys(t, [[0, READY], [11, READY], [15, { sink: 7.4, fold: 1.1, tilt: 0.3, fr: [-5, 2], fl: [6, 2], aR: [0.5, 0.5], aL: [0.8, 0.2], nod: -0.6 }, 'o'], [20, { sink: 6.6, fold: 0.9, tilt: 0.2, fr: [5, 2], fl: [-5, 2], aR: [0.4, 0.6], aL: [0.6, 0.4], nod: -0.4 }], [27, { sink: 4, fold: 0.4, fr: [-3, 2.6], fl: [2, 2.6], aR: [1.0, 0.4], aL: [1.0, 0.4] }], [34, { sink: 5.6, fold: 0.35, fr: [-1, 3], fl: [2, 3], aR: [1.25, 0.1], aL: [1.25, 0.1], nod: 0.2 }], [38, { sink: 5.6, fold: 0.3, fr: [-1, 3], fl: [2, 3], aR: [1.25, 0.1], aL: [1.25, 0.1], nod: 0.2 }], [42, { sink: 1.2, fold: -0.6, fr: [-1, 3], fl: [2, 3], aR: [1.8, 0.1], aL: [1.8, 0.1], nod: 0.5 }, 's'], [H, { sink: 5.6, fold: -1.45, hx: 1, fr: [2, 3], fl: [3, 3], aR: [2.4, 0.1], aL: [2.4, 0.1], nod: 0.6 }, 'i'], [H + 9, { sink: 5.6, fold: -1.35, hx: 1, fr: [2, 3], fl: [3, 3], aR: [2.4, 0.2], aL: [2.4, 0.2], nod: 0.6 }], [H + 24, { sink: 0.2, fold: 0, fr: [-2, 1.6], fl: [2, 1.6], aR: [0.4, 0.5], aL: [0.4, 0.5] }]]);
      const at = [x, groundY([x, 0, 0], t, D), z], b = bones('hero', at, yaw, pose), G = 34, th = keysN(t, [[37, 0], [42, 1.15, 'i'], [H, 3.5, 'l'], [92, 3.5]]), zm0 = [0.42, 0.996, 0], off = add(b.chest, mv(b.B, [0.42, 0.02, 0]));
      let zm = zm0, ZM = rotY(PI), hands = {};
      if (t >= 37 && t < H) { zm = lerp(zm0, off, smooth(37, 40, t)); ZM = mm(rotZ(-th), rotY(PI)); }
      if (t < 34) { const pz = keys(t, [[0, { aR: [1.45, 0.05], aL: [1.38, 0.05] }], [8, { aR: [2.7, 0.1], aL: [1.2, 0.2], fold: -0.15, turn: -0.4 }], [14.5, { aR: [1.0, -0.1], aL: [0.9, 0.2], fold: 0.5, turn: 0.5 }, 'i'], [22, { aR: [0.9, 0.1], aL: [0.9, 0.2], fold: 0.4, turn: 0.3 }], [30, { aR: [1.4, 0.05], aL: [1.35, 0.05], look: 0.9 }], [34, { aR: [1.6, 0.2], aL: [1.6, 0.2], look: 0.9 }]]); man(c, 'zombie', [0.42, 0, 0], PI, pz); }
      else if (t < H) thing(c, 'zombie', zm, ZM, Object.assign(flail(t, 1), { legR: 0.3 + 0.3 * Math.sin(t), legL: 0.2 - 0.3 * Math.sin(t) }));
      else { const e = t - H; thing(c, 'zombie', [3.45 + 0.3 * smooth(0, 14, e), 0.24 + groundY([3.5, 0, 0], t, D) + 0.5 * Math.exp(-e * 0.2) * (1 - smooth(0, 14, e)), 0.05], mm(rotZ(-3.5 - 1.2 * smooth(1, 12, e)), rotY(PI)), { aR: [2.2, 0.7], aL: [1.8, 0.8], legR: 0.4 * (1 - smooth(4, 14, e)), legL: 0.1, hurt: fade(e, 9, 0.3, 8) }); }
      if (t > 29 && t < H) { const k = smooth(29, 34, t); hands = { onR: add(zm, mv(ZM, [0.2, 0.0, -0.24])), onL: add(zm, mv(ZM, [0.2, 0.0, 0.24])), kR: k, kL: k }; if (b.shR[2] * 1 > b.shL[2]) { const q = hands.onR; hands.onR = hands.onL; hands.onL = q; } }
      const r = man(c, 'hero', at, yaw, Object.assign({}, pose, hands, { strain: 0.18 * smooth(33, 38, t) * (1 - smooth(H, H + 5, t)) }));
      foe(c, [mixN(5.6, 3.4, smooth(14, 40, t)), 0, 0.15], PI, t, { kind: 'husk', walk: t < 40, hits: [[H - 0.5, [1, 0, 0.7], 1.7, 0.2]] });
      stack(c, [3.5, 0.2, 0.05], [0, -1, 0], 1, H, t, { s: 0.7, th: 0.09, from: 1.6 }); smack(c, [3.4, 0.9, 0.1], [0.4, -1, 0], H, t, 1.1); crown(c, [3.5, 0, 0.1], 1.7, 0.6, H, t); clods(c, [3.5, 0.1, 0.1], 12, H, t); lighten(c, r, H + 1, t);
      if (!c.solid()) for (let i = 0; i < 4; i++) puff(c, [mixN(-1.0, 1.2, i / 3), 0.08, 0.72 * Math.sin(PI * (0.15 + i / 4))], 0.22, 0.42 * fade(t - 14 - i * 1.8, 12, 1, 9), i + 2);
    },
  });
  //# end style

  //# around
  /** Rock under and around a drop: the two banks of a ravine whose floor is far down. */
  const RAV = [3, 13, -24, 24, 9];
  scene({
    id: 'around', name: 'Getting around', kind: 'Every Heavyweight: Levels 1, 6 and 20', length: 108, night: false, ground: false,
    options: [{ key: 'v', label: 'Way', values: [['go', 'Go With It'], ['aboard', 'All Aboard'], ['holds', 'Handholds']] }],
    camFor: o => ({ go: { target: [-0.6, 2.0, 0], yaw: -PI / 2 + 0.42, pitch: 0.24, dist: 9.4 }, aboard: { target: [-0.6, 1.8, 0], yaw: -PI / 2 + 0.36, pitch: 0.24, dist: 10.6 }, holds: { target: [0.1, 1.7, 0], yaw: -PI / 2 + 0.75, pitch: 0.1, dist: 7.6 } })[o.v],
    about: 'You don\'t fly. You throw something and don\'t let go of it. At Level 20 the something is the ground your friends are standing on. And a wall is a ladder if you can put your fingers in it.',
    beats: [[0, '']],
    beatsFor: o => ({
      go: [[0, 'Two weights, and a long way across'], [16, 'Wind up as if to throw it'], [28, 'Throw it. Don\'t let go'], [44, 'It drags you along behind'], [62, 'Feet out in front'], [70, 'Down the other side, still holding it']],
      aboard: [[0, 'Everyone on this bit'], [18, 'Fingers under the edge'], [30, 'Up it comes, with all of them on it'], [44, 'Throw it, and go too'], [60, 'Hold on'], [82, 'Down. Everybody off']],
      holds: [[0, 'A cliff'], [10, 'In go the fingers'], [22, 'Hand over hand; each one leaves a hold'], [44, 'The holds stay for half a minute, so anyone can follow'], [84, 'Over the top']],
    })[o.v],
    build: ['Go With It is a launch: anything over 3.9 blocks a tick needs its own motion payload.', 'All Aboard moves real players: carry them as passengers of the slab, never by teleport.', 'Handholds are `TemporaryBlocks`-style marks, not blocks: climbable for anyone, gone in 30 seconds.'],
    stage(c, o) {
      if (o.v === 'holds') { stageGround(c, [0, 0, 0, 0]); if (c.solid()) for (let y = 0; y < 9; y++) for (let z = -7; z < 6; z++) { const d = 0.16 * hash(y * 7, z * 5 + 50), k = 0.8 + 0.28 * hash(z * 13 + 40, y * 9); c.boxM([1.3 + d, y + 0.5, z + 0.5], [0.8, 0.5, 0.5], I3, mul(hash(z + 30, y * 3) < 0.2 ? rgb(0x8b7a66) : STONE, k), 1); } if (c.solid()) { for (let z = -7; z < 6; z++) for (let x = 0; x < 9; x++) c.boxM([x + 1.0, 9.1, z + 0.5], [0.5, 0.12, 0.5], I3, GRASS(x + 40, z)[0], 1); } tree(c, -7, -8, 4); tree(c, -4, -11, 5, 1.2); return; }
      stageGround(c, RAV); if (c.solid()) { for (let y = -9; y < 0; y++) for (let z = -24; z < 24; z++) for (const [x, s] of [[3, 1], [13, -1]]) c.boxM([x - s * 0.45, y + 0.5 - 0.02, z + 0.5], [0.5 + 0.1 * hash(y + 20, z + 60), 0.48, 0.5], I3, mul(y > -2 ? DIRT : STONE, 0.7 + 0.25 * hash(y * 5 + 60, z * 3 + 90)), 1); c.litFace([3, -8.8, -24], [3, -8.8, 24], [13, -8.8, 24], [13, -8.8, -24], rgb(0x274a63), 1); }
      tree(c, -7, -8, 4); tree(c, 1, -13, 4.6); tree(c, 17, -7, 5, 1.2); tree(c, 21, -2, 4.2);
    },
    follow(t, o) { return ({ go: add([14.6 * smooth(28, 70, t), 1.6 * Math.sin(PI * smooth(28, 70, t)), 0], jolt(t, [[70, 0.9]])), aboard: add([15 * smooth(44, 84, t), 1.4 * Math.sin(PI * smooth(44, 84, t)), 0], jolt(t, [[82, 1.1]])), holds: [0, 6.4 * smooth(12, 88, t), 0] })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    go(c, t) {
      const T = 28, L = 70, A = [-1.0, 0, 0], B = [14.6, 0, 0], fly = arc(A, B, 4.2, T, L), p = t < T ? A : t < L ? fly(t) : B, v = norm(sub(fly(t + 0.5), fly(t - 0.5)));
      const drag = smooth(T, T + 6, t) * (1 - smooth(L - 12, L - 3, t)), pose = keys(t, [[0, OVER], [12, OVER], [21, Object.assign({}, OVER, { fold: -0.42, turn: -0.3, sink: 3.6, hx: -3, fr: [-5, 2], fl: [3, 2], aR: [3.5, 0.12], aL: [3.4, 0.12], nod: 0.2 })], [T, { sink: 1.2, fold: 0.4, turn: 0, hx: 3.4, fr: [-6, 2, 0.6], fl: [5, 2], aR: [2.0, 0.04], aL: [2.0, 0.04] }, 'i'], [T + 4, { air: 1, fold: 0.2, aR: [2.6, 0.04], aL: [2.6, 0.04], legR: -0.3, legL: -0.1, kneeR: 0.4, nod: 0.3 }, 'o'], [T + 18, { air: 1, fold: 0, aR: [2.9, 0.04], aL: [2.9, 0.04], legR: -0.25 + 0.2, legL: -0.2, kneeR: 0.5, kneeL: 0.3, nod: 0.6 }], [L - 10, { air: 1, fold: 0.1, aR: [2.4, 0.04], aL: [2.4, 0.04], legR: 0.4, legL: 0.1, kneeR: 0.5, kneeL: 0.3, nod: 0.2 }], [L - 2, { air: 1, fold: 0.2, aR: [1.6, 0.04], aL: [1.6, 0.04], legR: 0.9, legL: 0.6, kneeR: 0.4, kneeL: 0.3 }], [L + 4, { sink: 6.6, fold: 0.6, fr: [-3, 3], fl: [4, 3], aR: [1.2, 0.05], aL: [1.2, 0.05] }, 'o'], [L + 20, Object.assign({}, OVER)]]);
      // drawn out behind it, along the way it is going
      const spin = drag * (Math.PI / 2 - Math.atan2(v[1], v[0]) - 0.32), at = t < T || t >= L ? p : add(p, [0, 0, 0]), q = Object.assign({}, pose, { spin });
      const b = bones('hero', at, 0, q), grip = mul(add(b.handR, b.handL), 0.5), dir = norm(sub(grip, lerp(b.shR, b.shL, 0.5))), mid = add(grip, mul(dir, 0.44)), M = mm(rotZ(-spin * 0.6 - (t > T && t < L ? 0 : 0)), I3);
      const r = man(c, 'hero', at, 0, Object.assign(q, { strain: 0.36, onR: add(mid, mv(M, [0, 0, 0.42])), onL: add(mid, mv(M, [0, 0, -0.42])), kR: 0.6, kL: 0.6 })); thing(c, 'iron', mid, M); for (const s of [1, -1]) palm(c, add(mid, mv(M, [-0.1, -0.05, 0.51 * s])), mv(M, [0, 0, s]), mv(M, [0, 1, 0]), 0.26, 0.85);
      if (t > T && t < L && !c.solid()) for (let i = 0; i < 2; i++) slab(c, add(mid, mul(v, 0.75 + 0.3 * i)), v, 0.5 - 0.06 * i, 0.05, 0.75 * smooth(T, T + 4, t) * (1 - smooth(L - 14, L - 6, t)), {});
      crown(c, A, 1.1, 0.35, T, t, { dir: [-1, 0, 0] }); crown(c, B, 1.8, 0.8, L, t); clods(c, add(B, [0, 0.1, 0]), 14, L, t, { out: 0.2, up: 0.28 }); stack(c, add(B, [0, 0.12, 0]), [0, -1, 0], 2, L, t, { s: 0.75, th: 0.08, from: 1.6 });
    },
    aboard(c, t) {
      const U = 22, T = 46, L = 82, A = [-0.4, 0, 0], B = [15.6, 0, 0], fly = arc([-0.4, 2.35, 0], [15.6, 0.0, 0], 3.2, T, L);
      const rise = smooth(U + 6, U + 16, t), lean = keysN(t, [[U, 0], [U + 8, 0.06], [U + 16, 0], [T - 6, -0.14], [T, 0.1], [T + 8, 0.04], [L - 6, 0.12], [L, 0], [108, 0]]), base = t < T ? [A[0], 2.35 * rise, 0] : t < L ? fly(t) : [B[0] + 1.2 * easeOut((t - L) / 14), 0.12, 0], M = rotZ(-lean), S = add(base, [0, -0.5, 0]), top = (x, z) => add(base, mv(M, [x, 0, z]));
      if (t < U + 2) { if (c.solid()) { for (let x = -1; x < 2; x++) for (let z = -1; z < 2; z++) c.litFace([A[0] + x - 0.5, 0.012, z - 0.5], [A[0] + x - 0.5, 0.012, z + 0.5], [A[0] + x + 0.5, 0.012, z + 0.5], [A[0] + x + 0.5, 0.012, z - 0.5], GRASS(x + 9, z + 9)[0], 1); } }
      if (c.solid() && t > U) { c.litFace([A[0] - 1.55, 0.014, -1.55], [A[0] - 1.55, 0.014, 1.55], [A[0] + 1.55, 0.014, 1.55], [A[0] + 1.55, 0.014, -1.55], DIRT_D, 1); for (let i = 0; i < 20; i++) { const s = i % 4, u = -1.4 + 2.8 * hash(3, i), e = 1.5; c.box([A[0] + (s < 2 ? u : (s === 2 ? e : -e)), 0.06, s < 2 ? (s ? e : -e) : u], 0.16, 0.08 + 0.08 * hash(4, i), 0.16, i, 0, 0, DIRT, 1); } }
      if (t > U + 1) thing(c, 'slab', S, M, { n: 3 });
      const k = smooth(4, 16, t); if (t < U + 4 && !c.solid()) { const e = 1.52, q = [[-e, -e], [e, -e], [e, e], [-e, e], [-e, -e]]; for (let i = 0; i < 4; i++) { const kk = clamp(k * 4 - i, 0, 1); if (kk > 0) stroke(c, lineOf([A[0] + q[i][0], 0.03, q[i][1]], [A[0] + mixN(q[i][0], q[i + 1][0], kk), 0.03, mixN(q[i][1], q[i + 1][1], kk)]), 0.1, 0.95 * (1 - smooth(U, U + 4, t)), { seed: i + 2 }); } }
      const riders2 = [['ally', 0.75, 0.75, 0.2], ['ally2', 0.85, -0.7, -0.1], ['ally3', -0.1, -0.85, 0.3]], shaken = fade(t - U - 6, 14, 2, 8) + fade(t - T, 14, 2, 8), off = smooth(L + 10, L + 24, t);
      riders2.forEach(([who, x, z, y], i) => { const q = top(x + off * (1.1 + 0.3 * i), z * (1 + 0.5 * off)); if (off > 0) q[1] = mixN(q[1], 0, smooth(0.4, 1, off)); man(c, who, t < U + 1 ? [A[0] + x, 0.01, z] : q, y, t < U ? STAND : off > 0 && off < 1 ? jog(t * 0.4 + i, 0.6) : { sink: 5.4 * smooth(U, U + 6, t) * (1 - off) + 0.8 * shaken, fold: 0.5 * (1 - off), tilt: 0.12 * Math.sin(t * 0.5 + i) * (1 - off), fr: [-3, 2.4], fl: [3, 2.4], aR: [0.8, 0.8 * (1 - off) + 0.1], aL: [0.8, 0.8 * (1 - off) + 0.1], nod: 0.1 }); });
      // the thrower: under it, then hung on the back edge of it
      const under = [A[0], 0, 0.0], pose = keys(t, [[0, STAND], [8, READY], [U - 2, Object.assign({}, UNDER, { nod: -0.1 })], [U + 6, Object.assign({}, STRAIN, { fold: 0.8, sink: 5.4 })], [U + 16, OVER], [T - 8, OVER], [T - 3, Object.assign({}, OVER, { sink: 4.4, fold: 0.1 })], [T, Object.assign({}, OVER, { sink: 0, fold: 0 }), 'i'], [T + 4, { air: 1, fold: 0.15, legR: -0.7, legL: -0.4, kneeR: 0.5, aR: [2.8, 0.1], aL: [2.8, 0.1], nod: 0.4 }], [T + 14, { air: 1, fold: 0.15, legR: -0.9, legL: -0.6, kneeR: 0.4, aR: [2.8, 0.1], aL: [2.8, 0.1], nod: 0.5 }], [L - 4, { air: 1, fold: 0.1, legR: 0.3, legL: -0.1, kneeR: 0.4, aR: [2.7, 0.1], aL: [2.7, 0.1] }], [L + 3, { sink: 6.4, fold: 0.7, fr: [-4, 3], fl: [4, 3], aR: [0.8, 0.4], aL: [0.8, 0.4] }, 'o'], [L + 20, STAND]]);
      const crawl = smooth(U + 4, U + 14, t), hp = t < T ? [mixN(A[0] - 2.35, A[0], crawl), 0, 0] : t < L ? add(S, [-2.0, -1.85, 0]) : [B[0] - 1.9, 0, 0], b = bones('hero', hp, 0, pose);
      const gy = t < T ? (crawl < 1 ? null : null) : null, gR = t < U + 10 ? add(S, mv(M, [-1.5, 0.05, 0.45])) : t < T ? add(b.shR, [0, 0.6, 0.06]) : add(S, mv(M, [-1.5, 0.05, 0.45])), gL = t < U + 10 ? add(S, mv(M, [-1.5, 0.05, -0.45])) : t < T ? add(b.shL, [0, 0.6, -0.06]) : add(S, mv(M, [-1.5, 0.05, -0.45])), kg = smooth(U - 6, U, t) * (1 - smooth(L, L + 5, t));
      const r = man(c, 'hero', hp, 0, Object.assign({}, pose, { onR: gR, onL: gL, kR: kg, kL: kg, chalk: 0.86, strain: 0.62 * kg }));
      crown(c, A, 2.2, 0.5, U + 5, t); clods(c, [A[0], 0.2, 0], 16, U + 5, t, { out: 0.16, up: 0.24 }); crown(c, [A[0], 0, 0], 1.4, 0.4, T, t, { dir: [-1, 0, 0] });
      crown(c, [B[0] + 0.4, 0, 0], 2.8, 1.0, L, t, { life: 32 }); clods(c, [B[0] + 1, 0.2, 0], 22, L, t, { out: 0.24, up: 0.32, dir: [1, 0, 0] }); if (!c.solid() && t > U + 3 && t < U + 40) c.disc([A[0], 0.03, 0], UP, 1.7, bru(c), (c.glow() ? 0.08 : 0.5) * (1 - smooth(U + 10, U + 40, t)), 0);
    },
    holds(c, t) {
      const n = 11, T0 = 10, step = 6.6, hx = 0.32, holds = Array.from({ length: n }, (_, i) => ({ t: T0 + i * step, p: [0.5, 1.5 + i * 0.66, (i % 2 ? -1 : 1) * 0.36 + 0.05 * (hash(9, i) - 0.5)] }));
      const top = T0 + (n - 1) * step, climb = s => { const q = clamp((s - T0 - 2) / step, 0, n - 1), i = Math.floor(q); return 0.1 + 0.66 * (i + smooth(0.1, 0.85, q - i)) - 0.0; };
      const body = (who, s, lag, from) => {
        const y = climb(s), i = clamp(Math.floor((s - T0) / step), -1, n - 1), k = clamp((s - T0 - i * step) / step, 0, 1), over = smooth(top + 8, top + 20, s), hand = j => holds[clamp(j, 0, n - 1)].p, reach = smooth(0.55, 1, k);
        const rNow = i % 2 === 0 ? i : i - 1, lNow = i % 2 ? i : i - 1, nextR = i % 2 ? i + 1 : null, nextL = i % 2 ? null : i + 1, R = nextR != null && nextR < n ? lerp(hand(Math.max(0, rNow)), hand(nextR), reach) : hand(Math.max(0, rNow)), L = nextL != null && nextL < n ? lerp(hand(Math.max(0, lNow)), hand(nextL), reach) : hand(Math.max(0, lNow));
        const sway = (i % 2 ? 1 : -1) * 0.12 * smooth(0, 0.5, k), wide = 2.6;
        if (s < T0 - 3) { const w = smooth(0, T0 - 3, s); return man(c, who, [mixN(from, 0.05, w), 0, who === 'hero' ? 0 : 0.1], 0, w < 1 ? jog(s * 0.4, 0.7) : READY); }
        const p = over > 0 ? bez([0.02, y, 0], [-0.1, y + 1.5, 0], [1.5, 9.22, 0], over) : [0.02, Math.max(0, y) * smooth(T0 - 3, T0 + 4, s), 0], lift = who === 'hero' ? 1 : 1;
        const legs = over > 0.98 ? {} : { air: 1, legR: 0.55 + 0.5 * Math.sin(y * 4.7), legL: 0.55 - 0.5 * Math.sin(y * 4.7), kneeR: 1.0 + 0.5 * Math.sin(y * 4.7), kneeL: 1.0 - 0.5 * Math.sin(y * 4.7) };
        return man(c, who, p, 0, Object.assign({ fold: 0.02 + 0.5 * Math.sin(PI * over), tilt: sway * (1 - over), nod: 0.5 * (1 - over), aR: [2.6, 0.1], aL: [2.6, 0.1], onR: R, onL: L, kR: (1 - over), kL: (1 - over), strain: 0.12 }, over > 0.98 ? STAND : legs));
      };
      body('hero', t, 0, -2.4); if (t > 20) { const s = (t - 34) * 1.0; body('ally', s, 1, -4.0); } else man(c, 'ally', [-4.0, 0, 0.1], 0, Object.assign({}, STAND, { nod: 0.4 * smooth(10, 18, t) }));
      for (let i = 0; i < n; i++) { const h = holds[i], e = t - h.t; if (e < 0) continue; if (c.solid()) { c.boxM(add(h.p, [0.0, 0, 0]), [0.03, 0.17, 0.2], I3, mul(DIRT_D, 0.5), 1); c.boxM(add(h.p, [-0.03, -0.2, 0]), [0.09, 0.04, 0.24], I3, mul(STONE, 1.1), 1); } palm(c, add(h.p, [-0.035, 0.02, 0]), [-1, 0, 0], UP, 0.3, 0.9 * smooth(0, 1.5, e)); if (e < 14) { puff(c, add(h.p, [-0.1, 0, 0]), 0.24 + 0.02 * e, 0.45 * (1 - e / 14), i + 1); clods(c, h.p, 5, h.t, t, { out: 0.05, up: 0.06, size: 0.06, dir: [-1, 0, 0], seed: i + 7, cols: [STONE, mul(STONE, 0.8), STONE] }); } if (!c.solid()) c.disc(add(h.p, [-0.032, 0, 0]), [-1, 0, 0], 0.34, bru(c), (c.glow() ? 0.1 : 0.55) * (1 - smooth(4, 30, e)), 0); }
    },
  });
  //# end around

  //# onemore
  scene({
    id: 'onemore', name: 'One More, then Buckled', kind: 'The overcharge and its price', length: 236, night: true, ground: false,
    cam: { target: [1.7, 1.35, 0], yaw: -PI / 2 - 0.34, pitch: 0.22, dist: 8.2 },
    about: 'Both shoulders full, and you take one more anyway. The chalk bursts off your arms, and for eight seconds every weight counts twice and nothing slows you down: throw what you\'re holding and you\'re still just as heavy. Then all of it comes down on you at once.',
    beats: [[0, 'Full: a golem on one shoulder, an anvil on the other'], [16, 'And one more. The chalk bursts'], [42, 'Every weight counts twice'], [72, 'Throw one: nothing got lighter'], [100, 'Up, as if you were carrying nothing'], [122, 'Down, as if you were carrying everything twice'], [150, 'Eight seconds are up'], [156, 'Buckled. All of it, one after another, on your back'], [180, 'Friends crouch beside you and take a share'], [212, 'Half the time, and you\'re up']],
    build: ['Take Hold and Hurl pressed together with every place full. Eight seconds are safe; after that half a heart a second.', 'Buckled: rooted, 3 seconds plus 1 for each second past eight; each friend crouched within 2 blocks halves what is left.'],
    stage(c) { stageGround(c, [-6, 13, -8, 8]); tree(c, -9, -10, 4); tree(c, 11, -12, 5, 1.2); tree(c, 2, -13, 4.6); },
    follow(t) { return add([1.6 * smooth(96, 124, t), 2.6 * smooth(100, 110, t) * (1 - smooth(113, 121, t)), 0], jolt(t, [[17, 0.6], [44, 0.8], [79, 0.5], [122, 1.5], [156, 0.6], [159, 0.6], [162, 0.7], [165, 0.8]])); },
    draw(c, t) {
      const O = 17, B1 = 44, TH = 72, JP = 100, LD = 122, BK = 154, UP2 = 212, X1 = 0.4, X2 = 4.2;
      const D = [dent(-1.2, 0, 1.4, 0.16, O, { gone: 120 }), dent(X1 + 0.6, 0, 1.9, 0.3, B1, { n: 4, every: 1.1, gone: 130 }), dent(X2, 0, 4.0, 1.25, LD, { n: 8, every: 1.0, lip: 0.34 })];
      const pressK = [0, 1, 2, 3, 4, 5].reduce((m, i) => m + smooth(BK + i * 2.4, BK + i * 2.4 + 1.5, t), 0) / 6; if (t > BK) D.push(dent(X2, 0, 1.6, 0.34 * pressK, -50, { hot: 1 - smooth(200, 230, t) }));
      terrain(c, t, [-6, 13, -8, 8], D);
      const x = keysN(t, [[0, -1.2], [28, -1.2], [38, -0.4], [B1, X1, 'i'], [64, X1], [JP, X1 + 0.3], [JP + 0.01, X1 + 0.3]]), fly = arc([X1 + 0.3, 0, 0], [X2, 0, 0], 5.2, JP, LD), p = t < JP ? [x, groundY([x, 0, 0], t, D), 0] : t < LD ? fly(t) : [X2, groundY([X2, 0, 0], t, D), 0];
      const over = smooth(O, O + 3, t) * (1 - smooth(BK, BK + 4, t)), golemOn = t < BK - 2, anvilOn = t < TH + 7;
      const FULL = { sink: 2.4, fold: 0.2, tilt: 0.04, fr: [-2.5, 2.8], fl: [2.5, 2.8], aL: [2.3, 0.1], aR: [2.3, 0.1] }, FREE = { sink: 0.6, fold: 0.1, fr: [-2.5, 2.4], fl: [2.5, 2.4], aL: [2.3, 0.1], aR: [2.3, 0.1] };
      const pose = keys(t, [[0, FULL], [10, Object.assign({}, FULL, { sink: 4.6, fold: 0.4 })], [O - 1, Object.assign({}, FULL, { sink: 5, fold: 0.42, nod: -0.2 })], [O + 3, Object.assign({}, FREE, { sink: 0, fold: -0.14, nod: 0.35 }), 'o'], [28, FREE], [37, Object.assign({}, FREE, { turn: 0.9, sink: 3, hx: -2 })], [B1, Object.assign({}, FREE, { turn: -1.0, sink: 1.8, fold: 0.4, hx: 3, fr: [-7, 2.4, 0.8], fl: [5, 2.4] }), 'i'], [B1 + 7, Object.assign({}, FREE, { turn: -1.1, sink: 2, fold: 0.42, hx: 3, fr: [-7, 2.4, 0.8], fl: [5, 2.4] })], [60, FREE], [TH, Object.assign({}, FREE, { turn: -0.9, sink: 3, hx: -3, fr: [-5, 2.4], aR: [2.9, 0.3] })], [TH + 7, Object.assign({}, FREE, { turn: 0.85, sink: 1.4, fold: 0.4, hx: 3, fr: [-7, 2.4, 1], fl: [5, 2.4], aR: [1.5, -0.2] }), 'i'], [TH + 16, Object.assign({}, FREE, { aR: [0.5, 0.4], turn: 0 })], [JP - 4, Object.assign({}, FREE, { sink: 6.6, fold: 0.7, aR: [-1.0, 0.3], nod: -0.5 })], [JP + 3, { air: 1, fold: -0.05, legR: -0.3, legL: 0.1, aL: [2.3, 0.1], aR: [2.8, 0.2], nod: 0.2 }, 'o'], [LD - 6, { air: 1, fold: 0.3, legR: 1.0, legL: 0.6, kneeR: 1.6, kneeL: 1.3, aL: [2.3, 0.1], aR: [2.6, 0.3] }], [LD, { air: 1, fold: 0.8, legR: 0.4, legL: 0, aL: [2.3, 0.1], aR: [1.2, 0.2] }], [LD + 0.01, { sink: 7, fold: 0.9, fr: [-4, 3], fl: [5, 3], aL: [2.3, 0.1], aR: [0.9, 0.1] }], [LD + 14, FREE], [BK - 4, Object.assign({}, FREE, { sink: 1.4, nod: -0.2 })], [BK + 3, { sink: 5, fold: 0.5, fr: [-6, 2.4], fl: [4, 2.4], aR: [0.8, 0.2], aL: [1.2, 0.2], nod: -0.4 }], [BK + 15, { sink: 7.6, fold: 1.15, fr: [-7, 2.4], fl: [4, 2.6], hx: -1, aR: [1.05, 0.12], aL: [1.05, 0.12], nod: -0.7 }], [UP2 - 6, { sink: 7.6, fold: 1.1, fr: [-7, 2.4], fl: [4, 2.6], hx: -1, aR: [1.05, 0.12], aL: [1.05, 0.12], nod: -0.6 }], [UP2 + 8, { sink: 1, fold: 0.2, fr: [-2, 2.4], fl: [2, 2.4], aR: [0.2, 0.2], aL: [0.2, 0.2], nod: -0.1 }], [236, STAND]]);
      const heave = t > BK + 14 && t < UP2 - 4 ? 0.05 * Math.sin(t * 0.32) : 0, q = Object.assign({}, pose, { fold: pose.fold + heave, chalk: 1, strain: over > 0 ? 0.62 + 0.3 * over : 0.62 * (1 - smooth(UP2 - 8, UP2 + 8, t)) + 0.25 * (t > BK ? 1 : 0) });
      const b = bones('hero', p, 0, q), SG = seat(b, 'golem', -1), SA = seat(b, 'anvil', 1);
      if (golemOn) { q.onL = SG.L; } if (anvilOn) { q.onR = lerp(SA.R, add(b.handR, [0, 0, 0]), smooth(TH - 8, TH, t)); q.kR = 1 - smooth(TH - 8, TH, t); }
      const r = man(c, 'hero', p, 0, q);
      const look = { aR: 1.35, aL: 1.6, legR: 0.7, legL: 0.5, nod: 0.3 };
      if (golemOn) thing(c, 'golem', SG.at, SG.M, look); else { const e = t - BK + 2, [gq, a] = fall(SG.at, [-0.12, 0.1, -0.1], e, 0.42 + groundY([X2 - 2.4, 0, -2], t, D)); thing(c, 'golem', gq, mixM(SG.M, frameY([-0.6, 0.05, -0.8], [0, 1, 0]), smooth(0, 14, e)), look); }
      if (anvilOn) { const w = smooth(TH - 10, TH - 2, t), hold = add(r.handR, mul(norm(sub(r.handR, r.shR)), 0.36)); thing(c, 'anvil', lerp(SA.at, hold, w), SA.M); }
      else { const f = arc(add(bones('hero', p, 0, pose).handR, [0.3, 0, 0]), [7.6, 1.1, -0.4], 0.4, TH + 7, TH + 14), k = Math.min(t, TH + 14); const [aq, a] = t < TH + 14 ? [f(k), 0] : fall([7.6, 1.1, -0.4], [0.12, 0.1, 0], t - TH - 14, 0.5); thing(c, 'anvil', aq, rotZ(-0.4 * Math.min(t - TH - 7, 14))); if (t < TH + 14) riders(c, aq, [1, 0, 0], 4, 1, 0.46); }
      // the plates of chalk, burst off both arms
      if (t >= O && t < O + 26 && c.solid()) { const b0 = bones('hero', [-1.2, 0, 0], 0, FREE); for (let i = 0; i < 26; i++) { const S = i % 2 ? b0.shR : b0.shL, H = i % 2 ? b0.handR : b0.handL, s0 = lerp(S, H, hash(71, i)), g = hash(72, i) * TAU, [fq, a, rest] = fall(s0, [Math.cos(g) * 0.13, 0.14 + 0.16 * hash(73, i), Math.sin(g) * 0.13], t - O, 0.03); c.box(fq, 0.07 + 0.05 * hash(74, i), 0.018, 0.06 + 0.04 * hash(75, i), i + a * 0.2, (1 - rest) * a * 0.5, 0, CHALK, 1); } }
      crown(c, [-1.2, 0.8, 0], 1.3, 0.9, O, t, { col: CHALK_D, a: 0.6, life: 20 });
      if (over > 0.1 && !c.solid()) { for (const [S, H] of [[r.shR, r.handR], [r.shL, r.handL]]) for (let i = 0; i < 3; i++) c.glowAt(lerp(S, H, 0.25 + 0.3 * i), 0.28, bru(c), (c.glow() ? 0.3 : 0.25) * over * (0.8 + 0.2 * Math.sin(t * 0.7 + i))); if (c.soft()) c.disc([p[0], (t < JP || t > LD ? p[1] : 0) + 0.04, 0], UP, 0.9, BRUISE, 0.5 * over, 0); }
      // blow one: the golem's boots, eight slabs
      [[1.7, 0.2, 0], [2.1, -1.1, 1], [2.2, 1.2, 2]].forEach(([fx, z, i]) => foe(c, [fx, 0, z], PI, t, { kind: ['zombie', 'husk', 'skeleton'][i], seed: i, hits: [[B1 + i * 0.6, [1, 0, z * 0.5 - 0.2], 5.5 + i, 0.9]] }));
      stack(c, [1.35, 1.25, 0], [1, 0, 0], 8, B1, t, { s: 0.62, th: 0.07, from: 1.2, every: 0.9, hold: 3 }); smack(c, [1.6, 1.2, 0.1], [1, 0, 0], B1, t, 1.6); crown(c, [X1 + 0.6, 0, 0], 1.9, 0.6, B1, t);
      foe(c, [7.7, 0, -0.4], PI, t, { kind: 'zombie', walk: t < TH, seed: 7, hits: [[TH + 14, [1, 0, -0.1], 2.4, 0.6]] }); smack(c, [7.5, 1.1, -0.4], [1, 0, 0], TH + 14, t, 1.5); stack(c, [7.3, 1.1, -0.4], [1, 0, 0], 4, TH + 14, t, { s: 0.5, th: 0.08, from: 0.6 });
      // the leap
      if (t > JP - 14 && t < LD + 2) { chalkRing(c, [X2, 0, 0], 3.8, smooth(JP - 14, JP, t), 0.9 * (1 - smooth(LD - 1, LD + 2, t)), { w: 0.16 }); cross2(c, [X2, 0, 0], 0.6, smooth(JP - 14, JP - 4, t), 0.9 * (1 - smooth(LD - 1, LD + 2, t))); shade(c, [X2, 0, 0], 1.2, smooth(JP + 4, LD, t)); }
      stack(c, [X2, groundY([X2, 0, 0], t, D) + 0.1, 0], [0, -1, 0], 8, LD, t, { s: 1.3, th: 0.06, from: 2.4, every: 1.0 });
      [[6.0, 0.9, 0], [5.2, -1.9, 1], [3.0, 2.0, 2]].forEach(([fx, z, i]) => foe(c, [fx + 1.6 * (1 - smooth(76, 98, t)), 0, z], yawTo([fx, 0, z], [0.6, 0, 0]), t, { kind: ['skeleton', 'zombie', 'husk'][i], walk: t > 76 && t < 98, seed: i + 3, hits: [[LD + 1, norm([fx - X2, 0, z]), 2.6, 0.9]] }));
      crown(c, [X2, 0, 0], 4.0, 1.7, LD, t, { life: 36 }); clods(c, [X2, 0.2, 0], 30, LD, t, { out: 0.3, up: 0.46, size: 0.13, life: 44 });
      // and the bill: six slabs, one after another, onto the back, and they stay there
      if (t > BK - 6 && !c.solid()) { const share = smooth(186, 192, t) * 3 + smooth(UP2 - 10, UP2 - 2, t) * 3, back = add(r.back, mv(r.B, [-0.12, 0.05, 0])), ax = norm(add(mv(r.B, [1, 0, 0]), [0, -0.9, 0])); for (let i = 0; i < 6; i++) { const L = BK + i * 2.4, e = t - L; if (e < -6) continue; const off = e < 0 ? 3.2 * (1 - (1 + e / 6) ** 2) : 0, gone = clamp(share - (5 - i), 0, 1), side = i % 2 ? 1 : -1, at = add(add(back, mul(ax, -(0.16 + 0.24 * i + off))), [0, 0.1 * Math.sin(PI * gone), side * 1.3 * gone]); slab(c, at, ax, 0.44 + 0.03 * i, 0.08, smooth(-6, -2, e) * (1 - smooth(0.55, 1, gone)), { x: [0.5 * (hash(17, i) - 0.5), 0, 1] }); } }
      for (let i = 0; i < 6; i++) crown(c, [X2, groundY([X2, 0, 0], t, D), 0], 1.4 + 0.2 * i, 0.22 + 0.05 * i, BK + i * 2.4, t, { life: 14, a: 0.35, seed: i });
      if (!c.solid() && t > BK && t < UP2 + 10) c.disc([X2, groundY([X2, 0, 0], t, D) + 0.06, 0], UP, 1.5, bru(c), (c.glow() ? 0.05 : 0.3) * pressK * (1 - smooth(UP2 - 10, UP2 + 10, t)), 0);
      for (const [who, z, d, s] of [['ally', 0.95, 0, 1], ['ally2', -0.95, 5, -1]]) { const T = 164 + d; if (t < T - 4) continue; const k = smooth(T - 4, T + 16, t), from = [X2 - 5.4, 0, z * 3], to = [X2 - 0.12, 0, z], pp = lerp(from, to, k); pp[1] = groundY(pp, t, D); const there = t > T + 16, up = smooth(UP2 - 6, UP2 + 8, t); man(c, who, pp, yawTo(from, to) * (1 - smooth(T + 10, T + 16, t)), there ? { sink: 6.2 * (1 - up), fold: 0.6 * (1 - up) + 0.02, tilt: s * 0.12 * (1 - up), fr: [-3, 2], fl: [3, 2], onL: s > 0 ? add(r.back, [0, 0.1, 0.25]) : null, onR: s < 0 ? add(r.back, [0, 0.1, -0.25]) : null, kL: smooth(T + 15, T + 20, t), kR: smooth(T + 15, T + 20, t), aR: [0.6 * (1 - up), 0.2], aL: [0.6 * (1 - up), 0.2], chalk: 0.3 * smooth(T + 18, T + 26, t), strain: 0.25 } : jog(t * 0.55 + d)); }
    },
  });
  //# end onemore

  //# evolutions
  scene({
    id: 'evolutions', name: 'Bring the House Down or Make Way', kind: 'Barge\'s evolution, Level 14', length: 108, night: false, ground: false,
    options: [{ key: 'v', label: 'Pick', values: [['house', 'Bring the House Down'], ['way', 'Make Way']] }],
    camFor: o => (o.v === 'house' ? { target: [2.0, 1.8, 0], yaw: -PI / 2 + 0.24, pitch: 0.26, dist: 11 } : { target: [0.4, 1.0, 0], yaw: -PI / 2 + 0.5, pitch: 0.4, dist: 9.4 }),
    about: 'Every move ends in a choice between two, and you can only have one. Barge can take the building with it, once you are out the other side. Or it can leave a road behind you, with banks of earth on both sides, for everyone you brought.',
    beats: [[0, '']],
    beatsFor: o => (o.v === 'house' ? [[0, 'Four of them, indoors'], [16, 'In through one wall'], [30, 'Straight through the room'], [38, 'And out through the other'], [48, 'The house notices'], [58, 'Down it comes, on whoever is still inside']] : [[0, 'Three friends, and a lot of arrows'], [16, 'Shoulder down'], [30, 'The ground turns up on both sides of you'], [46, 'Everyone runs in the road you made'], [84, 'The banks stay for ten seconds']]),
    build: ['Bring the House Down needs two walls broken in one Barge; only blocks nobody placed fall, and never in a town.', 'Make Way\'s banks are `TemporaryBlocks`: a block and a half high, solid, gone in ten seconds.'],
    stage(c, o) { stageGround(c, o.v === 'house' ? [-5, 12, -5, 4] : [-6, 14, -4, 4]); tree(c, -8, -8, 4); tree(c, 13, -9, 5, 1.2); tree(c, 3, -13, 4.6); tree(c, 9, -14, 5); },
    follow(t, o) { return o.v === 'house' ? add([1.4 * smooth(16, 46, t), 0, 0], jolt(t, [[22, 0.6], [38, 0.7], [62, 1.6]])) : add([5.2 * smooth(18, 60, t), 0, 0], jolt(t, [[18, 0.4]])); },
    draw(c, t) { this[this.opt.v](c, t); },
    house(c, t) {
      const S = 14, XK = [[0, -3.6], [S, -3.8], [21, -0.9, 'i'], [38, 5.0, 'l'], [48, 7.6, 'l'], [56, 8.5, 'o'], [108, 8.5]], x = keysN(t, XK), H = 62, D = [dent(2.2, -0.5, 4.2, 0.3, H, { n: 3, flat: true }), dent(8.6, 0, 1.1, 0.16, 54, { lip: 0.6 })];
      terrain(c, t, [-5, 12, -5, 4], D);
      // a house 6 long, 6 wide, 4 high: blocks at whole numbers, x 0..5, z -3..2
      const FALL = (i, j, k) => H - 8 + (3 - j) * 1.2 + 4 * hash(i * 7 + j, k * 3 + 11) - (i > 2 ? 2 : 0);
      if (c.solid()) for (let i = 0; i < 6; i++) for (let j = 0; j < 5; j++) for (let k = -3; k < 3; k++) {
        const edge = i === 0 || i === 5 || k === -3 || k === 2, roof = j === 4; if (!roof && !edge) continue; if (k === 2 && j > 0 && !((i === 0 || i === 5) && j < 4)) continue; if (roof && k > 0) continue;
        const win = !roof && j === 1 && ((k === 2 && (i === 1 || i === 4)) || (k === -3 && i === 2)), post = (i === 0 || i === 5) && (k === -3 || k === 2);
        const at = [i + 0.5, j + 0.5, k + 0.5], col = mul(win ? rgb(0x9fc0c8) : roof ? rgb(0x7a5230) : post ? WOOD : j === 0 ? STONE : PLANK, 0.86 + 0.2 * hash(i * 13 + j, k * 7 + 20)), d = Math.hypot(k + 0.5, (j + 0.5 - 1) * 0.8), T1 = i === 0 && d < 1.5 ? 21.6 + d : i === 5 && d < 1.5 ? 36.8 + d : null, T = T1 != null ? T1 : FALL(i, j, k);
        const sway = t > 46 && t < T ? 0.05 * Math.sin(t * 1.3 + j) * j * smooth(46, H - 8, t) : 0, lean = t > 46 ? 0.16 * smooth(46, H, t) * j * 0.4 : 0;
        if (t < T) { c.boxM(add(at, [sway + lean, 0, 0]), [0.5, roof ? 0.28 : 0.5, 0.5], I3, col, 1); continue; }
        const [q, a, rest] = fall(add(at, [lean, 0, 0]), T1 != null ? [0.24 + 0.2 * hash(i + j, k + 5), 0.14 + 0.12 * hash(j, k + 9), 0.18 * (hash(i * 3 + j, k + 30) - 0.5)] : [0.09 * (2.5 - i) * 0.4 + 0.03, 0.02, -0.05 * k * 0.5], t - T, 0.42 + 0.55 * (T1 == null ? hash(i * 5 + j, k + 50) * (edge ? 0.5 : 1.4) : 0));
        const s = T1 != null ? 0.32 : 0.46; c.box(q, s, s * (roof ? 0.6 : 1), s, a * 0.05 * (i % 2 ? 1 : -1), (0.3 + a * 0.05) * (hash(i, j + k + 60) - 0.5) * 2, 0.3 * (hash(j, i + k + 70) - 0.5), col, 1);
      }
      const going = t > S && t < 50, j = Math.sin(t * 1.5), LOW = { sink: 3.2, fold: 0.72, turn: 0.75, aR: [0.7, -0.15], aL: [2.3, 0.1], nod: -0.45, hx: 1 };
      const pose = keys(t, [[0, YOKE_L], [S - 1, Object.assign({}, YOKE_L, { sink: 5, fold: 0.5, turn: -0.4, hx: -3, fr: [-6, 2], fl: [3, 2] })], [S + 4, LOW, 'i'], [50, LOW], [56, { sink: 5, fold: -0.1, turn: 0.3, hx: -3, fr: [5, 2.6], fl: [-4, 2.6], aR: [0.7, 0.5], aL: [2.3, 0.1] }, 'o'], [70, Object.assign({}, YOKE_L, { nod: 0.05 })]]), run = going ? { fr: [5.4 * j, 1.4, 2.6 * Math.max(0, Math.cos(t * 1.5))], fl: [-5.4 * j, 1.4, 2.6 * Math.max(0, -Math.cos(t * 1.5))] } : {};
      const at = [x, groundY([x, 0, 0], t, D), 0]; carry(c, 'hero', at, 0, Object.assign({}, pose, run, { strain: 0.34 }), 'anvil', -1);
      if (going && !c.solid()) for (let i = 0; i < 2; i++) slab(c, [x + 0.42 - 0.3 * i, at[1] + 1.02, 0.2], [1, 0, 0], 0.46, 0.05, 0.75 * smooth(S + 3, S + 6, t) * (1 - smooth(44, 50, t)), { x: [0, 1, 0] });
      [[1.8, -1.7, 0], [3.2, 1.0, 1], [3.6, -1.9, 2], [2.3, 0.1, 3]].forEach(([fx, z, i]) => { if (t < H + 2) foe(c, [fx, 0, z], PI, t, { kind: ['zombie', 'husk', 'skeleton', 'zombie'][i], seed: i, hits: i === 3 ? [[27, [0.6, 0, -1], 1.5, 0.3]] : [], pose: i !== 3 && t > 46 ? { nod: 0.5 * smooth(48, 56, t), aR: [2.2, 0.2], aL: [2.2, 0.2] } : null }); }); foe(c, [4.6, 0, -0.4], 0, t, { kind: 'husk', walk: false, hits: [[35, [0.3, 0, -1], 1.2, 0.3]] });
      crown(c, [1, 0, 0], 1.8, 1.2, 22, t, { dir: [1, 0, 0], earth: 0.1 }); crown(c, [6, 0, 0], 2.2, 1.4, 38, t, { dir: [1, 0, 0], earth: 0.1 }); crown(c, [3, 0, -0.5], 5.4, 2.4, H, t, { life: 40, earth: 0.12, a: 0.75 }); crown(c, [3, 0.2, -0.5], 3.6, 2.8, H + 5, t, { life: 40, earth: 0.05, a: 0.6, seed: 9 }); clods(c, [3, 0.6, 0], 26, H, t, { out: 0.3, up: 0.3, cols: [PLANK, STONE, WOOD] });
      stack(c, [3, 1.6, -0.5], [0, -1, 0], 3, H, t, { s: 2.2, th: 0.1, from: 3.4, every: 2 });
      for (let i = 0; i < 6; i++) { const s = S + 5 + i * 5; footfall(c, [keysN(s, XK), 0, i % 2 ? 0.2 : -0.2], 1.2, s, t); }
    },
    way(c, t) {
      const S = 16, XK = [[0, -3.2], [S, -3.4], [S + 5, -2.0, 'i'], [66, 9.2, 'l'], [72, 9.8, 'o'], [108, 9.8]], X = s => keysN(s, XK), x = X(t), furrow = (gx, gz, s) => { if (s < S + 2) return [0, 0, 0, 0]; const hx = X(s) - 0.1, a = smooth(-3.0, -2.2, gx) * (1 - smooth(hx - 0.7, hx + 0.1, gx)), az = Math.abs(gz), sg = gz > 0 ? 1 : -1; const trench = -0.32 * a * (1 - smooth(0.9, 1.3, az)), bank = 1.15 * a * Math.exp(-((az - 2.0) ** 2) * 2.6), nose = 0.5 * Math.exp(-((gx - hx - 0.7) ** 2) * 1.6 - gz * gz * 0.7) * smooth(S + 2, S + 6, s) * (1 - smooth(66, 74, s)); return [trench + bank + nose, -1.1 * nose * (gx - hx - 0.7), sg * a * (az < 2.0 ? 0.75 : -0.75) * smooth(1.0, 1.7, az) * (1 - smooth(2.5, 3.2, az)), Math.max(a * smooth(0.8, 1.6, az) * (1 - smooth(2.6, 3.2, az)), nose)]; };
      terrain(c, t, [-6, 14, -4, 4], [], { wave: furrow }); const gy = xx => groundY([xx, 0, 0], t, [], furrow);
      if (!c.solid() && t > S + 2) for (let i = 0; i < 12; i++) { const s = S + 3 + i * 4, px = X(s); if (t < s) break; c.disc([px, -0.24, 0], UP, 1.2, bru(c), (c.glow() ? 0.07 : 0.4) * (1 - smooth(s + 6, s + 40, t)), 0); }
      const going = t > S && t < 68, j = Math.sin(t * 1.4), LOW = { sink: 3.6, fold: 0.8, turn: 0, aR: [1.5, 0.05], aL: [1.5, 0.05], nod: -0.4, hx: 1 };
      const pose = keys(t, [[0, READY], [S - 1, Object.assign({}, READY, { sink: 5, fold: 0.6, hx: -3, fr: [-6, 2], fl: [3, 2] })], [S + 4, LOW, 'i'], [67, LOW], [74, READY]]), run = going ? { fr: [5.4 * j, 1.8, 2.6 * Math.max(0, Math.cos(t * 1.4))], fl: [-5.4 * j, 1.8, 2.6 * Math.max(0, -Math.cos(t * 1.4))] } : {}, at = [x, gy(x), 0], w = [x + 0.95, at[1] + 1.0, 0], WM = mm(rotZ(-0.2), I3);
      man(c, 'hero', at, 0, Object.assign({}, pose, run, { strain: 0.5, onR: add(w, [-0.34, 0.15, 0.45]), onL: add(w, [-0.34, 0.15, -0.45]), kR: 1, kL: 1 })); thing(c, 'wall', w, WM, { w: 2, h: 2 });
      ['ally', 'ally2', 'ally3'].forEach((who, i) => { const s = Math.max(0, t - 12 - i * 5), fx = Math.min(X(s) - 1.7 - 0.2 * i, 7.2 - 1.4 * i), sp = Math.abs(X(s + 0.5) - X(s - 0.5)); man(c, who, [t < S + 12 + i * 5 ? -4.6 - 0.3 * i : fx, gy(fx), 0.32 * (i - 1)], 0, sp > 0.05 && t > S + 12 + i * 5 ? Object.assign(jog(t * 0.55 + i, 0.9), { fold: 0.4, nod: -0.1 }) : { sink: 3, fold: 0.4, fr: [-2, 2], fl: [2, 2], aR: [0.6, 0.2], aL: [0.6, 0.2] }); });
      // arrows from both sides, stopped in the banks
      for (let i = 0; i < 14; i++) { const h = 32 + i * 4.2, sd = i % 2 ? 1 : -1, tx = X(h - 14) + 1.2 * hash(21, i), to = [tx, 0.75 + 0.5 * hash(22, i), sd * 2.25], from = [tx + 1.6, 1.5, sd * 9], k = clamp((t - h + 7) / 7, 0, 1); if (t > h - 7 && t < h + 46 && tx > -2.6) shaft(c, lerp(from, to, k), sub(to, from)); if (t >= h) puff(c, to, 0.2, 0.4 * (1 - smooth(h, h + 9, t)), i); }
      [[6, -7.5], [3, -8], [9, -7]].forEach(([fx, z], i) => foe(c, [fx, 0, z], PI / 2, t, { kind: 'skeleton', seed: i }));
      [[4.6, 0.2], [7.6, -0.3]].forEach(([fx, z], i) => { let h = S; while (X(h) < fx - 1.4 && h < 70) h += 0.25; foe(c, [fx, 0, z], PI, t, { kind: i ? 'husk' : 'zombie', hits: [[h, [0.7, 0, i ? -1 : 1], 3.4, 0.5]] }); smack(c, [fx, 1, z], [1, 0, 0], h, t, 1); });
      for (let i = 0; i < 9; i++) { const s = S + 4 + i * 5.4; if (s < 70) crown(c, [X(s) + 0.6, 0, 0], 1.5, 0.55, s, t, { life: 18, a: 0.35, seed: i, earth: 0.5 }); }
    },
  });
  //# end evolutions

  //# rug
  scene({
    id: 'rug', name: 'Pull the Rug', kind: 'Signature, Level 10', length: 104, night: false, ground: false,
    cam: { target: [2.4, 1.0, 0], yaw: -PI / 2 + 0.42, pitch: 0.34, dist: 10.6 },
    about: 'Fingers under the edge of the ground itself. First you pull, and everyone standing on it loses their feet. Then you whip it, like shaking out a carpet, and the wave runs all the way down.',
    beats: [[0, 'Chalk marks the strip: five wide, twenty long'], [18, 'Fingers under the edge'], [28, 'Pull. Their feet go first'], [44, 'Gather it in'], [50, 'And whip'], [58, 'The wave runs to the far end'], [90, 'It settles back where it was']],
    build: ['The wave is a moving row of raised display blocks over untouched terrain: nothing is really dug.', 'A boss keeps its feet and is staggered once; players can jump the wave.'],
    stage(c) { stageGround(c, [-4, 14, -4, 4]); tree(c, -8, -8, 4); tree(c, 14, -9, 5, 1.2); tree(c, 3, -13, 4.6); tree(c, 8, -10, 4); },
    follow(t) { return add([2.6 * smooth(50, 74, t), 0, 0], jolt(t, [[30, 0.5], [54, 0.9]])); },
    draw(c, t) {
      const P = 28, W = 52, xc = s => -1.6 + 0.6 * (s - W), rug = (x, z, s) => {
        if (Math.abs(z) > 2.55 || x < -1.9 || x > 13.6) return [0, 0, 0, 0, 0];
        const lift = smooth(18, 26, s) * (1 - smooth(W + 2, W + 14, s)), pull = (EASE.o(clamp((s - P) / 6, 0, 1)) * 0.75) * (1 - smooth(W + 4, W + 26, s)) * (1 - 0.35 * smooth(0, 12, x)), e = x + 1.6;
        let y = 0.55 * lift * Math.exp(-e * e * 0.9) + 0.3 * pull * Math.exp(-((x - 0.6) ** 2) * 1.6) + 0.18 * pull * Math.exp(-((x - 2.2) ** 2) * 1.8), g = -0.55 * lift * 1.8 * e * Math.exp(-e * e * 0.9) - 0.3 * pull * 3.2 * (x - 0.6) * Math.exp(-((x - 0.6) ** 2) * 1.6) - 0.18 * pull * 3.6 * (x - 2.2) * Math.exp(-((x - 2.2) ** 2) * 1.8), torn = 0.35 * Math.min(1, pull + lift) * (1 - smooth(W + 20, W + 40, s));
        if (s > W - 2) { const q = (x - xc(s)) / 1.25, A = 1.85 * smooth(W - 2, W + 3, s) * (1 - smooth(xc(W + 24), 14, x) * 0.5), k = A * Math.exp(-q * q); y += k; g += -2 * q / 1.25 * k; torn = Math.max(torn, 0.8 * k / 1.85, 0.4 * smooth(0, 2, xc(s) - x) * (1 - smooth(W + 22, W + 46, s))); }
        return [y, g * 0.8, 0, torn, -pull];
      };
      terrain(c, t, [-4, 14, -4, 4], [], { wave: rug });
      // the plan: three rough chalk lines round the strip
      const pl = smooth(3, 18, t), pa = 0.95 * (1 - smooth(P + 2, P + 10, t)); if (pa > 0) { for (const z of [2.5, -2.5]) stroke(c, lineOf([-1.9, 0, z], [mixN(-1.9, 13.4, pl), 0, z]), 0.13, pa, { seed: z > 0 ? 3 : 8 }); stroke(c, lineOf([-1.9, 0, -2.5], [-1.9, 0, mixN(-2.5, 2.5, smooth(0, 6, t))]), 0.13, pa, { seed: 5 }); }
      if (!c.solid() && t > P - 6) { const a = (c.glow() ? 0.1 : 0.85) * smooth(P - 6, P, t) * (1 - smooth(W + 20, W + 46, t)); flatq(c, [[-2, -0.5, -2.6], [-2, -0.5, 2.6], [13.8, -0.5, 2.6], [13.8, -0.5, -2.6]], bru(c), [a, a, a * 0.7, a * 0.7]); }
      const pose = keys(t, [[0, STAND], [6, READY], [16, { sink: 7, fold: 1.1, fr: [-4, 3], fl: [3, 3], hx: -1, aR: [0.7, 0.15], aL: [0.7, 0.15], nod: -0.5 }], [P - 2, { sink: 6.6, fold: 0.95, fr: [-4, 3], fl: [3, 3], hx: -2, aR: [0.9, 0.12], aL: [0.9, 0.12], nod: -0.3 }], [P + 5, { sink: 4.6, fold: -0.1, fr: [-6, 3], fl: [5, 3], hx: -5, aR: [0.9, 0.1], aL: [0.9, 0.1], nod: 0.1 }, 'o'], [W - 6, { sink: 5.4, fold: 0.15, fr: [-6, 3], fl: [5, 3], hx: -4, aR: [0.8, 0.1], aL: [0.8, 0.1] }], [W - 1, { sink: 0, fold: -0.35, fr: [-4, 3], fl: [4, 3], hx: 0, aR: [2.9, 0.15], aL: [2.9, 0.15], nod: 0.2 }, 'o'], [W + 4, { sink: 5, fold: 0.95, fr: [-5, 3], fl: [5, 3], hx: 2, aR: [0.9, 0.12], aL: [0.9, 0.12], nod: -0.4 }, 'i'], [W + 16, { sink: 4.4, fold: 0.7, fr: [-5, 3], fl: [5, 3], hx: 1, aR: [0.7, 0.2], aL: [0.7, 0.2], nod: -0.3 }], [W + 32, READY]]);
      const hx = -2.65, at = [hx, 0, 0], ex = s => -1.72 - 0.75 * EASE.o(clamp((s - P) / 6, 0, 1)) * (1 - smooth(W + 2, W + 12, s)), ey = 0.25 + 0.55 * smooth(18, 26, t) + 1.35 * smooth(W - 7, W - 1, t) * (1 - smooth(W - 1, W + 4, t)) - 0.3 * smooth(W + 2, W + 6, t), kk = smooth(12, 18, t) * (1 - smooth(W + 5, W + 10, t));
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, { onR: [ex(t), ey, 0.42], onL: [ex(t), ey, -0.42], kR: kk, kL: kk, strain: 0.5 * smooth(18, P, t) * (1 - smooth(W + 4, W + 14, t)) }));
      [[1.2, 0.6, 0], [2.8, -1.3, 1], [4.3, 0.9, 2], [6.2, -0.6, 3], [8.0, 1.3, 4], [9.6, -1.2, 5]].forEach(([x, z, i]) => {
        const wave = W + (x + 1.6) / 0.6 - 1.2, sx = x + (rug(x, z, t)[4] || 0), kind = ['zombie', 'husk', 'skeleton', 'zombie', 'husk', 'zombie'][i];
        if (t < P + 1) { foe(c, [sx, groundY([x, 0, z], t, [], rug), z], PI, t, { kind, seed: i }); return; }
        const down = smooth(P + 1, P + 9, t), y = groundY([x, 0, z], t, [], rug);
        if (t < wave) { thing(c, kind, [sx + 0.4 * down, y + mixN(0.98, 0.2, down) + 0.5 * Math.sin(PI * down), z], mm(rotZ(-1.5 * down), rotY(PI)), { aR: [mixN(1.4, 2.2, down), 0.7 * down], aL: [mixN(1.4, 1.8, down), 0.8 * down], legR: 0.6 * Math.sin(PI * down) + 0.1, legL: 0.3 * Math.sin(PI * down), hurt: fade(t - P - 8, 7, 0.4, 6) }); return; }
        const e = t - wave, [q, a] = fall([sx + 0.4, y * 0 + 1.2, z], [0.13 + 0.03 * hash(i, 4), 0.42 + 0.1 * hash(i, 5), 0.06 * z], e, 0.2); thing(c, kind, q, mm(rotZ(-1.5 - 0.17 * Math.min(a, 28) * (i % 2 ? 1 : 0.7)), rotY(PI)), Object.assign(flail(t, a < 26 ? 1 : 0), { hurt: fade(e, 8, 0.3, 7) }));
      });
      for (let i = 0; i < 9; i++) { const s = W + 2 + i * 2.7, x = xc(s); if (x < 13) for (const z of [2.3, -2.3]) crown(c, [x, 0, z], 0.8, 0.5, s, t, { life: 18, a: 0.36, seed: i, earth: 0.5 }); }
      if (t > W && t < W + 25 && !c.solid()) for (let i = 0; i < 3; i++) slab(c, [xc(t) - 0.7 - 0.45 * i, 0.7 - 0.12 * i, 0], [1, 0.45, 0], 0.95, 0.07, 0.8 * smooth(W, W + 4, t) * (1 - smooth(W + 18, W + 25, t)), { x: [0, 0, 1] });
      stack(c, [-1.2, 0.6, 0], [1, -0.4, 0], 3, W + 2, t, { s: 0.8, th: 0.08, from: 1.2, hold: 2 }); lighten(c, r, W + 6, t);
    },
  });
  //# end rug

  //# thatall
  scene({
    id: 'thatall', name: 'Is That All?', kind: 'Signature, Level 25', length: 150, night: true, ground: false,
    cam: { target: [0.8, 2.0, 0], yaw: -PI / 2 + 0.3, pitch: 0.28, dist: 11.4 },
    about: 'You weigh so much that the ground gives up, and everything on it slides down onto you. All of it. For a moment there is only a heap. Then the heap stands up.',
    beats: [[0, 'Feet apart. Chalk marks how far it will reach'], [16, 'The ground starts to go'], [32, 'Everything slides in: foes, carts, trees, stones'], [62, 'A heap, and nothing moves'], [80, 'One slab after another, from underneath'], [92, 'The heap stands up'], [106, 'And you throw it, all of it, at once'], [126, 'It lands as one thing']],
    build: ['Foes are held for the slide only (`Captives`); a boss slides a step and is hit by the throw.', 'Loose things only: nothing a player placed slides, and the bowl fills back in after 20 seconds.', 'Damage grows with everything in the heap, capped at twelve weights.'],
    stage(c) { stageGround(c, [-12, 16, -11, 11]); tree(c, -14, -9, 4); tree(c, 12, -13, 5, 1.2); tree(c, 3, -15, 4.6); tree(c, -4, -14, 5); },
    follow(t) { return add([3.0 * smooth(100, 124, t), 0, 0], jolt(t, [[64, 0.5], [92, 0.9], [107, 0.8], [127, 1.8]])); },
    draw(c, t) {
      const S = 14, H = 62, U = 88, T = 106, L = 127, sag = smooth(S, 50, t) * (1 - 0.75 * smooth(U, U + 10, t)), D = [dent(0, 0, 7, 2.0 * sag, -100, { lip: 0.12, hot: 0.5 }), dent(10.8, 0, 3.8, 0.9, L, { n: 5 })];
      if (t >= U) D.push(dent(0, 0, 2.4, 0.4 * smooth(U, U + 6, t), -50, { hot: 0.8 }));
      terrain(c, t, [-12, 16, -11, 11], D); const gy = (x, z) => groundY([x, 0, z], t, D), base = gy(0, 0);
      chalkRing(c, [0, 0.0, 0], 6.6, smooth(1, 14, t), 0.95 * (1 - smooth(20, 34, t)), { w: 0.17 });
      const pose = keys(t, [[0, READY], [12, { sink: 4.4, fold: 0.15, fr: [-3, 4], fl: [3, 4], aR: [0.7, 0.9], aL: [0.7, 0.9], nod: 0.05 }], [30, { sink: 5.4, fold: 0.2, fr: [-3, 4], fl: [3, 4], aR: [1.2, 0.8], aL: [1.2, 0.8] }], [H, { sink: 7.6, fold: 0.9, fr: [-4, 3.6], fl: [3, 3.6], aR: [1.6, 0.3], aL: [1.6, 0.3], nod: -0.4 }], [U, { sink: 7.6, fold: 0.9, fr: [-4, 3.6], fl: [3, 3.6], aR: [2.0, 0.3], aL: [2.0, 0.3], nod: -0.4 }], [U + 9, Object.assign({}, OVER, { fr: [-3, 4], fl: [3, 4] }), 'o'], [T - 6, Object.assign({}, OVER, { fr: [-5, 3], fl: [4, 3], fold: -0.45, sink: 3.4, hx: -3, aR: [3.4, 0.2], aL: [3.4, 0.2], nod: 0.3 })], [T, { sink: 1, fold: 0.6, fr: [-7, 3, 0.8], fl: [6, 3], hx: 3, aR: [1.7, 0.1], aL: [1.7, 0.1], nod: -0.2 }, 'i'], [T + 8, { sink: 2.4, fold: 0.9, fr: [-7, 3, 1.4], fl: [6, 3], hx: 3, aR: [0.6, 0.15], aL: [0.6, 0.15], nod: -0.5 }, 'o'], [T + 24, { sink: 0.2, fold: 0, fr: [-2, 2], fl: [2, 2], aR: [0.4, 0.5], aL: [0.4, 0.5] }]]);
      const quake = t > 80 && t < U ? 0.05 * Math.sin(t * 3) : 0, at = [0, base, 0], r = man(c, 'hero', at, 0, Object.assign({}, pose, { chalk: 0.95, strain: t < T ? 0.3 + 0.42 * smooth(40, U, t) : 0.72 * (1 - smooth(T, T + 8, t)) }));
      // everything: [kind, angle, how far out, when it starts to slide, its place in the heap, how it is turned there]
      const IT = [['zombie', 0.4, 4.4, 24, [0.75, 0.75, 0.55]], ['husk', 1.5, 5.0, 27, [0.1, 0.8, 1.0]], ['skeleton', 2.5, 4.2, 25, [-0.75, 0.75, 0.6]], ['zombie', 3.6, 4.9, 28, [-0.85, 0.8, -0.5]], ['husk', 4.6, 4.3, 26, [-0.1, 0.85, -0.95]], ['zombie', 5.6, 5.1, 29, [0.8, 0.85, -0.6]], ['cart', 0.95, 5.6, 30, [0.35, 1.6, 0.45]], ['stone', 2.0, 5.5, 29, [-0.45, 1.6, 0.4]], ['stone', 3.05, 5.7, 31, [-0.4, 1.65, -0.5]], ['log', 4.1, 5.6, 32, [0.0, 2.2, -0.1]], ['iron', 5.2, 5.6, 31, [0.5, 1.7, -0.5]], ['golem', 6.1, 5.7, 33, [0.1, 2.75, 0.1]]];
      const lift = t < U ? quake : mixN(0, 1.62, EASE.o(clamp((t - U) / 9, 0, 1))) - 0.1 * smooth(T - 12, T - 6, t), wind = smooth(T - 12, T - 5, t) * (1 - smooth(T - 5, T, t));
      IT.forEach(([kind, a, R, s0, h], i) => {
        const body = BODY.test(kind), dir = fwd(a), hz = body ? 0.98 : { cart: 0.5, stone: 0.5, log: 0.36, iron: 0.5, golem: 1.45 }[kind], M0 = body ? rotY(-(a + PI)) : kind === 'golem' ? rotY(-(a + PI)) : rotY(a * 2), M1 = frameY(norm([hash(i, 1) - 0.5, body || kind === 'golem' ? 0.12 : 1, hash(i, 2) - 0.5 + (body ? 0.4 : 0)]), [hash(i, 3) - 0.5, body ? 1 : 0, hash(i, 4) - 0.2]);
        const k = smooth(0, 1, clamp((t - s0) / (H - 4 - s0 - (12 - i) * 0.6), 0, 1)) ** 1.3, rr = R * (1 - k), out = [dir[0] * rr, 0, dir[2] * rr], heap = add(at, h), onG = add([out[0], gy(out[0], out[2]) + mixN(hz, 0.45, smooth(0, 0.25, k)), out[2]], [0, 0, 0]), up = smooth(0.62, 1, k);
        let q = lerp(onG, heap, up), M = mixM(M0, mm(M1, rotY(0)), smooth(0.04, 0.7, k)); q[1] += 0.5 * Math.sin(PI * up) * (i > 5 ? 1 : 0.4);
        if (t > H) q = add(heap, [-0.35 * wind * (0.5 + 0.3 * h[1]), lift, 0]);
        if (t >= T) { const to = [10.8 + 1.5 * (hash(i, 6) - 0.5) * 2, 0, 2.6 * (hash(i, 7) - 0.5) * 2], from = add(heap, [0, 1.52, 0]), Q = arc(from, add(to, [0, 0.4, 0]), 3.0 + 0.3 * h[1], T, L + hash(i, 8) * 2)(t); q = Q; const e = t - L - hash(i, 8) * 2; if (e > 0) { const b = fall(add(to, [0, 0.6, 0]), [0.14 * (hash(i, 9) - 0.3), 0.26 * hash(i, 10) + 0.08, 0.16 * (hash(i, 11) - 0.5)], e, (body ? 0.2 : hz * 0.9) + 0); q = b[0]; q[1] += gy(q[0], q[2]); M = mm(rotZ(-0.2 * Math.min(b[1], 18) - 0.2 * (L - T)), M); } else M = mm(rotZ(-0.2 * (t - T)), M); }
        thing(c, kind, q, M, body ? Object.assign(flail(t + i * 7, t > H && t < U ? 0.12 : 1), { hurt: Math.max(fade(t - H + (12 - i) * 0.6, 8, 0.5, 7), fade(t - L, 10, 0.4, 9)) }) : kind === 'golem' ? { aR: 0.5 + 0.4 * Math.sin(t * 0.4), aL: 0.2 } : {});
        if (t > s0 && k < 0.6 && !c.solid()) puff(c, add(onG, [dir[0] * 0.5, -0.2, dir[2] * 0.5]), 0.45, 0.4 * Math.sin(PI * k), i, mixc(CHALK_D, DIRT, 0.4)); if (Math.abs(t - H + (12 - i) * 0.6) < 16) crown(c, [h[0], base + 0.1, h[2]], 1.0, 0.3, H - (12 - i) * 0.6, t, { life: 14, a: 0.25, seed: i });
      });
      // the weight, counted in from underneath, then all of it behind the throw
      stack(c, [0, base + 0.16, 0], [0, 1, 0], 8, U - 8, t, { s: 1.5, th: 0.07, from: 1.6, every: 1.1, gap: 0.13, hold: 3 });
      if (t > T && t < L) riders(c, arc([0, 3.4, 0], [10.8, 0.6, 0], 3.2, T, L)(t), sub(arc([0, 3.4, 0], [10.8, 0.6, 0], 3.2, T, L)(t + 1), arc([0, 3.4, 0], [10.8, 0.6, 0], 3.2, T, L)(t)), 5, smooth(T, T + 4, t), 1.5);
      stack(c, [10.8, gy(10.8, 0) + 0.12, 0], [0, -1, 0], 8, L, t, { s: 1.9, th: 0.07, from: 3, every: 1.1 });
      crown(c, [0, base, 0], 2.8, 1.0, U, t); crown(c, [0, base, 0], 2.2, 0.6, T, t, { dir: [-1, 0, 0] }); crown(c, [10.8, 0, 0], 5.4, 2.4, L, t, { life: 36 }); clods(c, [10.8, 0.3, 0], 34, L, t, { out: 0.34, up: 0.5, size: 0.14 }); lighten(c, r, T + 1, t);
      [[9.6, 1.4, 0], [11.4, -1.6, 1], [12.4, 0.5, 2]].forEach(([x, z, i]) => foe(c, [x, 0, z], PI, t, { kind: ['skeleton', 'husk', 'skeleton'][i], seed: i, hits: [[L, norm([x - 10.8, 0, z]), 2.8, 0.8]], pose: t > T && t < L ? { nod: 0.5, aR: [2.2, 0.2], aL: [2.2, 0.2] } : null }));
    },
  });
  //# end thatall

  //# supers
  scene({
    id: 'supers', name: 'The three Supers', kind: 'One for each class, Level 15', length: 140, night: false, ground: false,
    options: [{ key: 'v', label: 'Class', values: [['swing', 'Offense: The Big Swing'], ['sky', 'Defense: Hold Up the Sky'], ['hands', 'Support: Many Hands']] }],
    camFor: o => ({ swing: { target: [2.0, 1.8, 0], yaw: -PI / 2 + 0.3, pitch: 0.42, dist: 14.5 }, sky: { target: [1.0, 1.75, 0], yaw: -PI / 2 + 0.3, pitch: -0.03, dist: 12.4 }, hands: { target: [2.4, 1.6, 0], yaw: -PI / 2 + 0.26, pitch: 0.28, dist: 10.6 } })[o.v],
    about: 'Offense pulls up the tallest thing in reach and swings it all the way round, once, then brings it down in a line. Defense lifts a roof of earth nine blocks wide off the ground and everyone gets under it. Support lends the strength out: for twelve seconds all your friends can lift what you can.',
    beats: [[0, '']],
    beatsFor: o => ({
      swing: [[0, 'The tallest thing in reach'], [22, 'Out by the roots'], [40, 'Once round, everything it meets goes with it'], [84, 'Up'], [96, 'And down, in a line']],
      sky: [[0, 'Everyone in close'], [18, 'Fingers in the ground'], [36, 'The ground stands up on your hands'], [58, 'Nothing gets through. Nothing'], [104, 'And then they can have it back']],
      hands: [[0, 'Three friends, one ravager each'], [14, 'Clap: the chalk goes round'], [28, 'Their hands are yours for twelve seconds'], [46, 'Each picks something up'], [66, 'Everyone lets go together'], [96, 'And someone you had lost is on their feet']],
    })[o.v],
    build: ['The Big Swing: one full turn in 2 seconds, 9 blocks out, then a line of 14; bosses are hit twice, never moved.', 'Hold Up the Sky: 8 seconds at the most, every hit drains it; the slab is a copy, the ground under it is untouched.', 'Many Hands: friends get Take Hold and Hurl with your weights, not your other moves; the downed are picked up on the spot.'],
    stage(c, o) { stageGround(c, { swing: [-7, 15, -8, 8], sky: [-6, 12, -6, 6], hands: [-4, 12, -5, 5] }[o.v]); tree(c, -13, -9, 4); tree(c, 13, -13, 5, 1.2); tree(c, 3, -16, 4.6); tree(c, -4, -15, 5); },
    follow(t, o) { return ({ swing: add([1.8 * smooth(80, 100, t), 0, 0], jolt(t, [[23, 0.6], [54, 0.4], [64, 0.4], [74, 0.4], [97, 1.8]])), sky: add([2.2 * smooth(100, 122, t), 0, 0], jolt(t, [[62, 0.6], [74, 0.8], [88, 1.2], [122, 1.7]])), hands: jolt(t, [[16, 0.4], [81, 1.0]]) })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    swing(c, t) {
      const U = 23, S0 = 40, S1 = 78, DN = 97, LEN = 4.0, D = [dent(-1.15 + 0.9, 0, 1.6, 0.6, U, { lip: 0.6 })];
      for (let i = 0; i < 6; i++) D.push(dent(2.2 + i * 1.9, 0, 1.7, 0.5, DN + i * 0.4, { n: 2, lip: 0.5 }));
      terrain(c, t, [-7, 15, -8, 8], D);
      // round once: from behind the right shoulder, all the way, back to the front
      const ang = keysN(t, [[0, 0], [30, 0], [S0, -0.7], [S1, TAU, 'swing'], [140, TAU]]), yaw = ang, at = [-1.15, groundY([-1.15, 0, 0], t, D) * 0, 0];
      const GR = { sink: 3.4, fold: -0.24, fr: [-2, 3.4], fl: [2, 3.4], hx: -2.4, aR: [1.5, -0.1], aL: [1.5, -0.1], nod: 0.1 };
      const pose = keys(t, [[0, READY], [8, Object.assign({}, UNDER, { fold: 0.42, sink: 4.4 })], [U, Object.assign({}, STRAIN, { fold: 0.3, sink: 4 })], [U + 5, Object.assign({}, DRIVE, { fold: -0.3 }), 'o'], [S0, Object.assign({}, GR, { turn: 0.5 })], [S0 + 8, GR], [S1, GR], [S1 + 9, Object.assign({}, OVER, { fold: -0.35, sink: 2, hx: -2 })], [DN - 5, Object.assign({}, OVER, { fold: -0.45, sink: 3, hx: -3, fr: [-5, 3], fl: [4, 3] })], [DN, { sink: 5.4, fold: 0.95, fr: [-6, 3], fl: [5, 3], hx: 2, aR: [1.2, 0], aL: [1.2, 0], nod: -0.4 }, 'i'], [DN + 14, { sink: 5, fold: 0.8, fr: [-6, 3], fl: [5, 3], hx: 2, aR: [1.1, 0], aL: [1.1, 0], nod: -0.3 }], [DN + 34, STAND]]);
      const b = bones('hero', at, yaw, pose), el = keysN(t, [[0, PI / 2], [U, PI / 2], [S0, 0.12], [S1, 0.05], [S1 + 11, 1.75], [DN - 4, 1.85], [DN, -0.03, 'i'], [140, -0.03]]), low = keysN(t, [[0, 0.62], [U, 0.62], [U + 8, 1.0], [140, 1.0]]);
      const grip = mul(add(b.handR, b.handL), 0.5), d = mv(b.W, [Math.cos(el), Math.sin(el), 0]), TM = frameY(mv(b.W, [-Math.sin(el), Math.cos(el), 0]), d), up = smooth(U - 1, U + 7, t), mid0 = [-0.25, LEN, 0], hold = add(grip, mul(d, LEN - 0.9)), mid = lerp(mid0, hold, up), wob = 0.02 * Math.sin(t * 1.1) * smooth(8, U, t) * (1 - up), M = up <= 0 ? mm(rotZ(PI / 2 + wob), I3) : TM;
      const g1 = t < U ? [-0.62, 0.9, 0.3] : add(grip, mv(b.W, [0, 0, 0.12])), g2 = t < U ? [-0.62, 0.9, -0.3] : add(grip, mv(b.W, [0, 0, -0.12])), rel = 1 - smooth(DN + 12, DN + 20, t);
      const r = man(c, 'hero', at, yaw, Object.assign({}, pose, { onR: g1, onL: g2, kR: smooth(5, 10, t) * rel, kL: smooth(5, 10, t) * rel, chalk: 0.7, strain: 0.75 * smooth(8, U, t) * rel }));
      const kk = smooth(U, U + 1, t); if (t > DN) { mid[1] = Math.max(mid[1], 0.36); } thing(c, 'tree', mid, M, { len: LEN });
      // the slabs trail the trunk round
      if (t > S0 + 6 && t < S1 + 2 && !c.solid()) for (let i = 1; i <= 4; i++) { const g = ang - 0.16 * i, q = fwd(g); slab(c, add([at[0], 1.15, 0], mul(q, 5.2)), norm(cross(UP, q)), 1.0, 0.07, 0.75 * (1 - i / 6) * smooth(S0 + 6, S0 + 14, t) * (1 - smooth(S1 - 4, S1 + 2, t)), { x: [0, 1, 0] }); }
      if (t > S0 - 14 && t < S1 + 10) chalkRing(c, [at[0], 0, 0], 8.2, smooth(S0 - 14, S0, t), 0.75 * (1 - smooth(S1, S1 + 10, t)), { w: 0.16, from: -0.7 });
      const tick = th => { let q = th; while (q < -0.7 + 0.05) q += TAU; for (let s = S0; s < S1; s += 0.25) if (keysN(s, [[S0, -0.7], [S1, TAU, 'swing']]) >= q) return s; return S1; };
      [[0.5, 4.6], [1.35, 5.6], [2.2, 4.4], [3.0, 5.4], [3.9, 4.8], [4.7, 5.8], [5.4, 4.5]].forEach(([th, R], i) => { const z = add([at[0], 0, 0], mul(fwd(th), R)), h = tick(th), dir = norm(add([-Math.sin(th), 0, Math.cos(th)], mul(fwd(th), 0.5))); foe(c, z, th + PI, t, { kind: ['zombie', 'husk', 'skeleton'][i % 3], walk: t < h, seed: i, hits: [[h, dir, 5.5, 0.9]], turns: 2.5 }); smack(c, add(z, [0, 1.1, 0]), dir, h, t, 1.4); crown(c, add(z, mul(dir, 5)), 0.9, 0.4, h + 14, t); });
      [[7.2, 0.4], [9.8, -0.5], [12.0, 0.3]].forEach(([x, z], i) => foe(c, [x + 1.5 * (1 - smooth(60, 90, t)), 0, z], PI, t, { kind: ['zombie', 'skeleton', 'husk'][i], walk: t > 60 && t < 90, seed: i, hits: [[DN + 0.5, [0.2, 0, z > 0 ? 1 : -1], 2.0, 0.5]], pose: t > 88 && t < DN ? { nod: 0.6, aR: [2.4, 0.2], aL: [2.4, 0.2] } : null }));
      if (t > S1 && t < DN + 3) { const k = smooth(S1, S1 + 10, t), a = 0.9 * (1 - smooth(DN - 1, DN + 3, t)); for (const z of [1.3, -1.3]) stroke(c, lineOf([0.8, 0, z], [mixN(0.8, 13.5, k), 0, z]), 0.14, a, { seed: z > 0 ? 4 : 7 }); }
      for (let i = 0; i < 6; i++) { stack(c, [2.2 + i * 1.9, 0.75, 0], [0, -1, 0], 3, DN + i * 0.4, t, { s: 0.85, th: 0.08, from: 2.2 }); crown(c, [2.2 + i * 1.9, 0, 0], 2.0, 1.3, DN + i * 0.4, t, { life: 30, seed: i, a: 0.45 }); }
      clods(c, [6, 0.2, 0], 34, DN, t, { out: 0.42, up: 0.42, size: 0.13 }); crown(c, [-0.25, 0, 0], 1.7, 0.8, U, t, { earth: 0.6 }); clods(c, [-0.25, 0.3, 0], 16, U, t);
    },
    sky(c, t) {
      const G = 34, T = 108, L = 122, N = 9, D = [dent(0, 0, 2.2, 0.05, 62, { hot: 0.6 }), dent(0, 0, 2.6, 0.07, 74, { hot: 0.6 }), dent(0, 0, 3.0, 0.14, 88, { n: 2, hot: 0.6 }), dent(9.2, 0, 4.6, 0.6, L, { n: 4, flat: true })], hits = [62, 74, 88], big = hits.reduce((m, h, i) => Math.max(m, fade(t - h, 12, 0.4, 11) * (0.5 + 0.35 * i)), 0);
      const g = groundY([0, 0, 0], t, D); terrain(c, t, [-6, 12, -6, 6], D);
      const up = smooth(G - 8, G + 14, t), pose = keys(t, [[0, READY], [12, { sink: 7.4, fold: 1.0, fr: [-4, 3], fl: [4, 3], aR: [0.8, 0.3], aL: [0.8, 0.3], nod: -0.4 }], [G - 8, { sink: 7.4, fold: 1.0, fr: [-4, 3], fl: [4, 3], aR: [0.8, 0.3], aL: [0.8, 0.3], nod: -0.4 }], [G + 4, { sink: 7, fold: 0.4, fr: [-4, 3], fl: [4, 3], aR: [2.4, 0.3], aL: [2.4, 0.3] }], [G + 16, Object.assign({}, OVER, { fr: [-3, 4], fl: [3, 4], sink: 2 })], [T - 10, Object.assign({}, OVER, { fr: [-3, 4], fl: [3, 4], sink: 2 })], [T - 4, Object.assign({}, OVER, { fr: [-6, 4], fl: [3, 4], sink: 4.6, fold: -0.4, hx: -3, aR: [3.4, 0.16], aL: [3.4, 0.16] })], [T, { sink: 0.4, fold: 0.5, fr: [-7, 3, 1], fl: [6, 3], hx: 3, aR: [2.0, 0.1], aL: [2.0, 0.1] }, 'i'], [T + 8, { sink: 2, fold: 0.8, fr: [-7, 3, 1.6], fl: [6, 3], hx: 3, aR: [0.8, 0.1], aL: [0.8, 0.1], nod: -0.3 }, 'o'], [T + 24, STAND]]);
      pose.sink += 2.2 * big; pose.fold += 0.14 * big;
      const at = [0, g, 0], b = bones('hero', at, 0, pose), top = lerp(b.shR, b.shL, 0.5), high = add(top, [0, 0.7, 0]);
      let S = [0, mixN(-0.42, high[1], up), 0], M = mm(rotX(0.025 * Math.sin(t * 1.5) * big), rotZ(0.02 * Math.sin(t * 1.2) * big));
      if (t > T - 10) { const w = smooth(T - 10, T - 4, t) * (1 - smooth(T - 4, T, t)); S = add(S, [-0.4 * w, 0, 0]); M = rotZ(0.16 * w); }
      if (t >= T) { const e = clamp((t - T) / (L - T), 0, 1); S = arc([0.3, 2.3, 0], [9.2, 0.45, 0], 2.6, T, L)(t); M = rotZ(-0.12 - PI * 0 + 0.5 * Math.sin(PI * e) - 0.0); if (t > L) M = rotZ(-0.02); }
      if (t > G - 8) thing(c, 'slab', S, M, { n: N, low: 0.45 }); if (t > G - 9 && !c.solid() && t < G + 30) c.disc([0, 0.02 + g, 0], UP, 4.6, bru(c), (c.glow() ? 0.05 : 0.5) * smooth(G - 9, G - 2, t) * (1 - smooth(G + 6, G + 30, t)), 0);
      const held = up > 0.4 && t < T; const r = man(c, 'hero', at, 0, Object.assign({}, pose, held ? { onR: add(S, [0, -0.02, 0.46]), onL: add(S, [0, -0.02, -0.46]) } : {}, { chalk: 0.95, strain: t < T ? 0.5 * up + 0.5 * big : 0.5 * (1 - smooth(T, T + 6, t)) })); lighten(c, r, T + 1, t);
      if (t < G - 4) { const e = 4.5, q = [[-e, -e], [e, -e], [e, e], [-e, e], [-e, -e]], k = smooth(2, 18, t); for (let i = 0; i < 4; i++) { const kk = clamp(k * 4 - i, 0, 1); if (kk > 0) stroke(c, lineOf([q[i][0], 0, q[i][1]], [mixN(q[i][0], q[i + 1][0], kk), 0, mixN(q[i][1], q[i + 1][1], kk)]), 0.15, 0.95 * (1 - smooth(G - 10, G - 4, t)), { seed: i + 2 }); } }
      [['ally', 1.9, 1.3, -6.6, 2.6, 0], ['ally2', -1.7, 1.5, -6.2, 1.6, 6], ['ally3', 1.3, -1.6, 6.2, -3.6, 10], ['ally', -1.5, -1.3, -6.8, -2.4, 14]].forEach(([who, x, z, fx, fz, d], i) => { const a = [fx, 0, fz], T0 = 26 + d, k = smooth(T0, T0 + 24, t), p = lerp(a, [x, 0, z], k); p[1] = groundY(p, t, D); man(c, who, p, yawTo(a, [x, 0, z]), t > T0 && k < 0.985 ? jog(t * 0.55 + i) : k >= 0.985 ? { sink: 4.6 * (1 - smooth(T + 2, T + 14, t)) + big, fold: 0.45 * (1 - smooth(T + 2, T + 14, t)), fr: [-3, 1.6], fl: [3, 1.6], aR: [2.4 - 2.2 * smooth(T + 2, T + 14, t), 0.15], aL: [2.4 - 2.2 * smooth(T + 2, T + 14, t), 0.15], nod: 0.2 } : STAND); });
      hits.forEach((h, i) => { const to = [[2.0, 0, 0.8], [-1.8, 0, -0.6], [0.4, 0, 0.2]][i], sz = [0.7, 1.0, 1.9][i], from = [to[0] + 6, 20, to[2] - 5]; if (t < h && t > h - 18) { const k = clamp((t - h + 18) / 18, 0, 1), y = 2.4; thing(c, 'boulder', lerp(from, add(to, [0, y + sz * 0.8, 0]), k), rotZ(t * 0.2), { r: sz }); }
        if (t >= h) { const e = t - h, n = 8 + 3 * i; if (c.solid()) for (let m = 0; m < n; m++) { const a = m / n * TAU + i, s = 0.16 + 0.1 * i, [q, an] = fall(add(to, [0, 2.7, 0]), [Math.cos(a) * (0.3 + 0.06 * i), 0.26 + 0.14 * hash(i, m), Math.sin(a) * (0.3 + 0.06 * i)], e, s); c.box(q, s, s * 0.85, s, a + an * 0.15, an < 50 ? an * 0.16 : 0, 0, mul(STONE, 0.8 + 0.3 * hash(m, i)), 1); } stack(c, add(to, [0, 2.45, 0]), [0, -1, 0], 2 + 2 * i, h, t, { s: 0.8 + 0.35 * i, th: 0.08, from: 2 }); crown(c, add(to, [0, 2.4, 0]), 2 + 0.9 * i, 0.8 + 0.3 * i, h, t, { life: 26, earth: 0.05 }); crown(c, [0, 0, 0], 1.8 + 0.5 * i, 0.4, h + 2, t, { life: 18 }); } });
      [[8.2, 1.2, 0], [9.4, -1.4, 1], [10.6, 0.6, 2], [9.8, 2.4, 3]].forEach(([x, z, i]) => { if (t < L) foe(c, [x + 2 * (1 - smooth(50, 100, t)), 0, z], PI, t, { kind: ['zombie', 'husk', 'skeleton', 'zombie'][i], walk: t > 50 && t < 100, seed: i, pose: t > T ? { nod: 0.6, aR: [2.3, 0.2], aL: [2.3, 0.2] } : null }); });
      stack(c, [9.2, 1.15, 0], [0, -1, 0], 5, L, t, { s: 2.6, th: 0.09, from: 3 }); crown(c, [9.2, 0, 0], 6.4, 2.0, L, t, { life: 36 }); clods(c, [9.2, 0.6, 0], 34, L, t, { out: 0.4, up: 0.4, size: 0.14 });
    },
    hands(c, t) {
      const C = 16, GR = 48, T = 70, H = 81, P0 = [0, 0, 0], D = [dent(8.4, 0, 3.2, 0.8, H, { n: 5 })];
      terrain(c, t, [-4, 12, -5, 5], D);
      // the clap, and the chalk that goes round
      const pose = keys(t, [[0, STAND], [8, { sink: 1, fold: 0, aR: [1.5, 1.2], aL: [1.5, 1.2], fr: [-2, 2], fl: [2, 2], nod: 0.1 }], [C, { sink: 2, fold: 0.2, aR: [1.6, -0.42], aL: [1.6, -0.42], fr: [-2, 2], fl: [2, 2] }, 'i'], [C + 9, { sink: 2, fold: 0.2, aR: [1.6, -0.4], aL: [1.6, -0.4], fr: [-2, 2], fl: [2, 2] }], [C + 18, STAND]]);
      const team = [['hero', [-2.4, 0, 0.6], 'golem', 0, 0], ['ally', [0.4, 0, 2.3], 'stone', 0, 2], ['ally2', [0.9, 0, -1.6], 'anvil', 0, 1], ['ally3', [-1.4, 0, -3.4], 'zombie', 0, 3]];
      team.forEach(([who, p, kind, side, d], i) => {
        const lent = i ? smooth(C + 6 + d, C + 14 + d, t) * (1 - smooth(126, 138, t)) : 1, g0 = GR + d - 2, reach = kind === 'zombie' ? 0.9 : 0.95, G = add(p, [reach, { golem: 0.4, stone: 0.5, anvil: 0.5, zombie: 1.0 }[kind], 0]), M0 = kind === 'golem' ? frameY([0, 0, -1], [0, 1, 0]) : kind === 'zombie' ? rotY(PI) : I3, look = kind === 'zombie' ? (t < g0 ? { aR: [1.4, 0.05], aL: [1.4, 0.05], legR: 0, legL: 0 } : flail(t, 0.8)) : kind === 'golem' ? { aR: -0.2, aL: 0.2 } : {}, ch = i ? 0.45 * lent : 0.8;
        const thr = T + d * 0.6, aim = [8.4 + 0.5 * (i - 1.5), 1.2, 0.5 * (1.5 - i)];
        if (t < g0 - 16) { if (i === 0) man(c, who, p, 0, Object.assign({}, pose, { chalk: ch })); else man(c, who, p, 0, t > C + 4 ? keys(t, [[C + 4, STAND], [C + 13, { aR: [1.25, 0.2], aL: [1.25, 0.2], nod: -0.35, fold: 0.05 }], [g0 - 16, { aR: [1.0, 0.25], aL: [1.0, 0.25], nod: -0.3, fold: 0.05 }]].map(k => [k[0], Object.assign({ chalk: ch }, k[1])])).chalk != null ? Object.assign({}, keys(t, [[C + 4, STAND], [C + 13, { aR: [1.25, 0.2], aL: [1.25, 0.2], nod: -0.35, fold: 0.05 }], [g0 - 17, { aR: [1.0, 0.25], aL: [1.0, 0.25], nod: -0.3, fold: 0.05 }]]), { chalk: ch }) : STAND : STAND); thing(c, kind, G, M0, look); return; }
        if (t < thr - 7) { pickup(c, who, p, 0, t, g0, kind, G, M0, side, { chalk: ch, strain: 3, strainTo: i ? 0.3 : 0.6, look, start: STAND }); }
        else { const q = keys(t, [[thr - 7, OVER], [thr - 3, Object.assign({}, OVER, { fold: -0.42, sink: 3.4, hx: -3, fr: [-5, 2], fl: [3, 2], aR: [3.4, 0.2], aL: [3.4, 0.2], nod: 0.2 })], [thr, { sink: 1.2, fold: 0.45, fr: [-6, 2, 0.6], fl: [5, 2], hx: 3, aR: [1.9, 0.06], aL: [1.9, 0.06] }, 'i'], [thr + 7, { sink: 2, fold: 0.85, fr: [-6, 2, 2], fl: [6, 2], hx: 4, aR: [0.6, 0.1], aL: [0.6, 0.1], nod: -0.5 }, 'o'], [thr + 18, i === 0 ? STAND : { aR: [2.6 * (i === 1 ? 1 : 0.1), 0.2], aL: [0.2, 0.2], nod: 0.05 }]]), st = Object.assign({}, q, { chalk: ch, strain: 0.4 * (1 - smooth(thr, thr + 6, t)) }); if (t < thr) { const b = bones(who, p, 0, st), S = seat(b, kind, 0), hold = mul(add(b.handR, b.handL), 0.5), hz = { golem: 0.36, stone: 0.5, anvil: 0.5, zombie: 0.14 }[kind], at = add(hold, mul(norm(sub(hold, b.neck)), hz)); man(c, who, p, 0, st); thing(c, kind, at, S.M, look); } else { const r = man(c, who, p, 0, st); lighten(c, r, thr + 1, t); } }
        if (t >= thr) { const from = add(p, [1.0, 2.3, 0]), h = H + d * 0.7, f = arc(from, aim, 1.1, thr, h); if (t < h) { thing(c, kind, f(t), tumbling(I3, [1, 0, 0], 0.35 * (t - thr)), look); riders(c, f(t), sub(aim, from), i ? 1 : 3, smooth(thr, thr + 2, t), 0.44); } else { const [q, a] = fall(aim, [0.1 + 0.08 * hash(i, 1), 0.24, 0.16 * (hash(i, 2) - 0.5)], t - h, { golem: 0.4, stone: 0.5, anvil: 0.5, zombie: 0.2 }[kind]); thing(c, kind, q, tumbling(I3, [1, 0, 0], 0.35 * (h - thr) + 0.25 * Math.min(a, 16)), look); } stack(c, sub(aim, [0.5, 0, 0]), sub(aim, from), i ? 1 : 3, h, t, { s: 0.6, th: 0.09, from: 0.8 }); smack(c, aim, [1, 0, 0], h, t, 1.5); }
      });
      crown(c, [-1.9, 1.0, 0.6], 1.0, 0.7, C, t, { col: CHALK, a: 0.8, life: 22 }); if (t > C && t < C + 30 && !c.solid()) team.slice(1).forEach(([, p], i) => { const k = clamp((t - C - 2 - i) / 9, 0, 1), q = bez([-1.9, 1.3, 0.6], [0.5 * p[0], 2.2, 0.6 * p[2]], add(p, [0.35, 1.0, 0]), k); if (k > 0 && k < 1) for (let j = 0; j < 4; j++) puff(c, bez([-1.9, 1.3, 0.6], [0.5 * p[0], 2.2, 0.6 * p[2]], add(p, [0.35, 1.0, 0]), Math.max(0, k - 0.07 * j)), 0.26 - 0.03 * j, 0.6 * (1 - j / 5), i * 5 + j, CHALK); if (k >= 1) puff(c, add(p, [0.35, 1.0, 0]), 0.4, 0.6 * (1 - smooth(C + 11 + i, C + 24 + i, t)), i, CHALK); });
      const back = smooth(H, H + 10, t); if (t < H) ravager(c, [mixN(13, 8.4 - 1.0, smooth(10, 78, t)), 0, 0], PI, { walk: 0.7 * Math.sin(t * 0.7), nod: 0.2 }); else ravagerAt(c, [8.4 + 1.6 * back + 0.8, 1.5 * Math.sin(PI * Math.min(1, back)) * (1 - back) + groundY([9.6, 0, 0], t, D) + 1.05 * back, 0.6 * back], mm(rotZ(-0.3 * back), mm(rotX(1.5 * back), rotY(PI))), { hurt: fade(t - H, 14, 0.3, 12), nod: 0.4 * back, walk: 0.5 * Math.sin(t * 0.7) * (1 - smooth(H + 6, H + 24, t)) });
      crown(c, [8.8, 0, 0.2], 3.0, 1.2, H + 3, t, { life: 30 }); clods(c, [8.6, 0.2, 0], 18, H + 3, t);
      // someone who was down, hauled up by one arm
      const up = smooth(106, 118, t); if (t < 100) limp(c, 'ally3', [3.4, 0.16, 2.2], mm(rotY(0.4), rotZ(PI / 2)), { aR: [0.8, 0.8], aL: [0.4, 0.9], legR: 0.2, legL: -0.1 }); else { const m = lerp([3.4, 0.16, 2.2], [3.4, 0.996, 2.2], up); const M = mixM(mm(rotY(0.4), rotZ(PI / 2)), rotY(PI), up); limp(c, 'ally3', m, M, { aR: [mixN(0.8, 1.6, Math.sin(PI * up)) * (1 - 0.9 * smooth(118, 128, t)), 0.2], aL: [0.4 * (1 - up), 0.9 * (1 - up) + 0.07], legR: 0.6 * Math.sin(PI * up), legL: 0, kneeR: 0.8 * Math.sin(PI * up) }); }
    },
  });
  //# end supers

  //# hidden
  scene({
    id: 'hidden', name: 'Toss the Caber', kind: 'A hidden technique, found by doing it', length: 104, night: false, ground: false,
    options: [{ key: 'v', label: 'Show', values: [['caber', 'Toss the Caber'], ['tower', 'Human Tower']] }],
    camFor: o => (o.v === 'caber' ? { target: [1.6, 2.4, 0], yaw: -PI / 2 + 0.3, pitch: 0.16, dist: 12 } : { target: [0.4, 2.5, 0], yaw: -PI / 2 + 0.32, pitch: 0.08, dist: 8 }),
    about: 'Nobody tells you about these. Carry a tree standing up, run, stop, and heave: it turns over once, lands on its other end, and comes down flat along a line. Or pick up a friend who has already picked up a friend.',
    beats: [[0, '']],
    beatsFor: o => (o.v === 'caber' ? [[0, 'A tree, standing in two cupped hands'], [10, 'Run with it'], [34, 'Stop dead, and heave'], [54, 'It lands on its other end'], [62, 'And keeps going, all the way down']] : [[0, 'One, two, three, four'], [44, 'Everyone\'s hands are free but yours'], [70, 'It reaches nine blocks up, and it walks']]),
    build: ['Seven of these, each worked out from what is held and what is pressed; the first time gives a line in the Journal.', 'Human Tower stacks players as passengers; Sneak hops off, and the ones above land softly.'],
    stage(c, o) { stageGround(c, o.v === 'caber' ? [-5, 15, -4, 4] : [-4, 4, -4, 4]); tree(c, -8, -9, 4); tree(c, 13, -11, 5, 1.2); tree(c, 3, -14, 4.6); if (o.v === 'tower') { for (let y = 0; y < 7; y++) for (let x = 0; x < 4; x++) for (let z = 0; z < 4; z++) if (c.solid() && (x === 0 || z === 3 || y === 6)) c.boxM([5.2 + x, y + 0.5, z - 3.0], [0.5, 0.5, 0.5], I3, mul(BRICK, 0.84 + 0.24 * hash(x * 13 + y, z * 7 + 9)), 1); } },
    follow(t, o) { return o.v === 'caber' ? add([2.6 * smooth(10, 60, t), 0, 0], jolt(t, [[54, 0.7], [70, 1.5]])) : [1.6 * smooth(50, 100, t), 0, 0]; },
    draw(c, t) { this[this.opt.v](c, t); },
    caber(c, t) {
      const ST = 32, T = 38, L1 = 54, L2 = 70, LEN = 2.9, x = keysN(t, [[0, -3.4], [8, -3.4], [ST, 0.2, 'l'], [ST + 5, 0.5, 'o'], [104, 0.5]]), D = [dent(0.7, 0, 1.2, 0.18, ST + 3), dent(6.4, 0, 1.3, 0.4, L1), dent(8.4, 0, 1.6, 0.4, L2, { n: 2 }), dent(10.6, 0, 1.9, 0.5, L2, { n: 2 }), dent(12.6, 0, 1.6, 0.4, L2, { n: 2 })];
      terrain(c, t, [-5, 15, -4, 4], D); const at = [x, groundY([x, 0, 0], t, D), 0], run = t > 9 && t < ST, j = Math.sin(t * 1.1);
      const HOLD = { sink: 1.6, fold: -0.06, fr: [-2, 2.4], fl: [2, 2.4], aR: [0.95, 0.02], aL: [0.95, 0.02], nod: 0.25 };
      const pose = keys(t, [[0, HOLD], [ST, HOLD], [ST + 3, Object.assign({}, HOLD, { sink: 6, fold: 0.25, fr: [-3, 3], fl: [6, 3], hx: 0 }), 'o'], [T, { sink: 0, fold: -0.3, fr: [-3, 3], fl: [4, 3], aR: [2.9, 0.05], aL: [2.9, 0.05], nod: 0.5 }, 'i'], [T + 10, { sink: 0.2, fold: -0.15, fr: [-3, 3], fl: [4, 3], aR: [2.7, 0.3], aL: [2.7, 0.3], nod: 0.3 }], [T + 26, STAND]]), rp = run ? { fr: [5 * j, 1.6, 2.2 * Math.max(0, Math.cos(t * 1.1))], fl: [-5 * j, 1.6, 2.2 * Math.max(0, -Math.cos(t * 1.1))] } : {};
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, rp, { chalk: 0.7, strain: 0.5 * (1 - smooth(T, T + 5, t)) })), cup = mul(add(r.handR, r.handL), 0.5), sway = 0.06 * Math.sin(t * 0.5) + (run ? -0.06 : 0) + 0.12 * smooth(ST, T, t);
      let mid, a; if (t < T) { a = PI / 2 - sway; mid = add(add(cup, [0.36, 0, 0]), mul([Math.cos(a), Math.sin(a), 0], LEN)); } else if (t < L1) { const k = (t - T) / (L1 - T), b0 = [1.4, 1.5 + LEN, 0]; mid = arc([1.35, 1.6 + LEN, 0], [6.4, LEN + 0.2, 0], 2.0, T, L1)(t); a = PI / 2 - 0.18 - (PI - 0.18 + 0.12) * k; } else { const k = clamp((t - L1) / (L2 - L1), 0, 1), th = 1.45 * (0.12 + 0.88 * k ** 2.4) + 0.12 * 0; a = -PI / 2 - 0.12 - 0 + 0; const up = Math.min(PI / 2 - 0.0, th); const dir = [Math.sin(up), Math.cos(up), 0]; mid = add([6.4, 0.2, 0], mul(dir, LEN)); mid[1] = Math.max(0.36, mid[1]); a = Math.atan2(dir[1], dir[0]) - PI; }
      thing(c, 'tree', mid, rotZ(a), { len: LEN });
      if (t > ST && t < L2) for (const z of [1.1, -1.1]) stroke(c, lineOf([6.0, 0, z], [mixN(6.0, 14, smooth(ST, T + 4, t)), 0, z]), 0.13, 0.9 * (1 - smooth(L2 - 3, L2, t)), { seed: z > 0 ? 3 : 6 });
      [[8.6, 0.3], [10.4, -0.5], [11.9, 0.4], [13.4, -0.2]].forEach(([fx, z], i) => foe(c, [fx, 0, z], PI, t, { kind: ['zombie', 'husk', 'skeleton', 'zombie'][i], seed: i, hits: [[L2 - 0.5, [0.1, 0, z > 0 ? 1 : -1], 1.7, 0.35]], pose: t > T && t < L2 ? { nod: 0.6, aR: [2.2, 0.2], aL: [2.2, 0.2] } : null }));
      crown(c, [0.7, 0, 0], 1.2, 0.35, ST + 2, t); crown(c, [6.4, 0, 0], 1.3, 0.6, L1, t); clods(c, [6.4, 0.1, 0], 10, L1, t); for (const X of [8.4, 10.6, 12.6]) { stack(c, [X, 0.75, 0], [0, -1, 0], 3, L2, t, { s: 0.8, th: 0.08, from: 2 }); crown(c, [X, 0, 0], 1.9, 1.0, L2, t, { a: 0.5, seed: X * 2 }); } clods(c, [10.6, 0.2, 0], 26, L2, t, { out: 0.34, up: 0.34 }); lighten(c, r, T + 1, t); if (run) for (let i = 0; i < 4; i++) footfall(c, [-3.0 + i * 0.95, 0, i % 2 ? 0.2 : -0.2], 1.6, 13 + i * 5, t);
    },
    tower(c, t) {
      const W = trudge([-1.4, 0, 0], [1, 0, 0], 3, 0.72, 15, 54, 1), q = W.at(t), base = Object.assign({}, { sink: 1.2, fold: 0.05, fr: [-2.2, 2.6], fl: [2.2, 2.6], aR: [1.9, 0.05], aL: [1.9, 0.05] }), pose = walkPose(base, q), b = bones('hero', q.p, 0, pose), D = W.falls.map(([f, p]) => dent(p[0], p[2], 0.8, 0.06, f, { lip: 0.5, hot: 0.7 }));
      terrain(c, t, [-4, 4, -4, 4], D);
      let neck = b.neck, Wm = I3; const feet = [];
      ['ally', 'ally2', 'ally3'].forEach((who, i) => {
        const T0 = 6 + i * 12, up = smooth(T0, T0 + 13, t), sway = (0.03 + 0.035 * i) * Math.sin(t * 0.11 + i * 0.7) + (t > 54 ? 0.03 * (i + 1) * Math.sin(t * 0.21) : 0), M = mm(rotZ(sway * 0.5), rotX(sway)), seatP = add(neck, mv(M, [-0.12, 0.13, 0])), from = [-1.4 - 0.7 * i + 0.3, 0.7, 1.5 + 0.5 * i], hip = bez(from, [from[0] - 0.2, seatP[1] * 0.7 + 1.4, 1.2], seatP, up);
        const top = i === 2, arms = up < 1 ? { aR: [2.2, 0.3], aL: [2.2, 0.3] } : top ? { aR: [mixN(1.2, 2.9, smooth(70, 84, t)), 0.35], aL: [0.9, 0.9] } : { aR: [1.9, 0.05], aL: [1.9, 0.05] };
        const f = up <= 0 ? man(c, who, [from[0], 0, from[2]], -0.8, Object.assign({}, STAND, { nod: 0.3 })) : doll(c, who, hip, up < 1 ? mm(rotY(0.8 * (1 - up)), I3) : M, Object.assign({ legR: 1.3 * up + 0.6 * Math.sin(PI * up), legL: 1.3 * up, kneeR: 1.35 * up, kneeL: 1.35 * up, fold: 0.04, nod: top ? 0.2 : 0.05 }, arms));
        if (up > 0.9) feet.push(f); neck = up > 0 ? f.neck : neck;
      });
      const f0 = feet[0]; man(c, 'hero', q.p, 0, Object.assign({}, pose, f0 ? { onR: add(f0.footR, [0, 0.12, 0]), onL: add(f0.footL, [0, 0.12, 0]) } : {}, { chalk: 0.8, strain: 0.12 + 0.12 * feet.length }));
      for (const [g, p] of W.falls) footfall(c, p, 1.6, g, t);
    },
  });
  //# end hidden

  //# inside
  scene({
    id: 'inside', name: 'From inside', kind: 'What you see while you do it', length: 118, night: false, ground: false,
    cam: { target: [3, 1.4, 0], yaw: 0, pitch: 0.05, dist: 5 },
    about: 'The camera is part of it. It drops when you get under something, sways with every heavy step and shakes when it lands, and when you let go it floats. Your own hands are always in front of you, and the cracks in the chalk are how you read what you\'re holding.',
    beats: [[0, 'A zombie, close'], [14, 'The view drops: hips under it'], [24, 'Up over your head. Two pairs of cracks open in the chalk'], [42, 'Heavy steps: the view rolls with each one'], [72, 'Lean back'], [78, 'Let go, and the view comes up light'], [90, 'It lands']],
    build: ['First-person hands come from the same pose as the body (the animation skill\'s "matching hands").', 'View roll is at most 2 degrees and follows the accessibility setting for screen effects; the drop is the real eye height.'],
    stage(c) { stageGround(c, [-3, 16, -4, 4]); tree(c, 14, -7, 5, 1.2); tree(c, 18, 5, 4.6); tree(c, 11, 8, 4); tree(c, 20, -2, 5); },
    walk() { return trudge([0, 0, 0], [1, 0, 0], 2, 0.7, 15, 40, 1.6); },
    body(t) {
      const W = this.walk(), q = W.at(t), P = keys(t, [[0, STAND], [7, READY], [14, UNDER], [19, STRAIN], [25, DRIVE, 'o'], [31, OVER], [70, OVER], [76, Object.assign({}, OVER, { fold: -0.42, sink: 3.4, hx: -3 })], [80, { sink: 1.2, fold: 0.42, hx: 3, aR: [1.9, 0.06], aL: [1.9, 0.06] }, 'i'], [86, { sink: 1.6, fold: 0.6, hx: 3, aR: [0.9, 0.12], aL: [0.9, 0.12] }, 'o'], [98, { sink: 0, fold: 0, aR: [0.5, 0.5], aL: [0.5, 0.5] }], [118, STAND]]);
      return { q, P, W };
    },
    view(t) {
      const { q, P } = this.body(t), air = t > 86 ? 0.1 * Math.abs(Math.sin((t - 86) * 0.24)) * Math.exp(-(t - 86) * 0.03) : 0, j = jolt(t, [[25, 0.25], [55, 0.3], [70, 0.3], [92, 0.5]]), eye = [q.p[0] + (P.hx || 0) * PX + 0.12 * (P.fold || 0), 1.62 - 0.85 * (P.sink || 0) * PX + air + j[1] * 0.6, (q.hz || 0) * PX * 0.7];
      const look = -0.42 * smooth(4, 14, t) * (1 - smooth(18, 27, t)) + 0.16 * smooth(20, 27, t) * (1 - smooth(30, 40, t)) + 0.1 * smooth(71, 76, t) * (1 - smooth(76, 80, t)) - 0.1 * smooth(78, 84, t) * (1 - smooth(86, 96, t)); return { eye, target: add(eye, [1, look, 0.0]), fov: 1.22 };
    },
    draw(c, t) {
      const { q, P, W } = this.body(t), H = 92, D = [dent(9.0, 0, 2.0, 0.4, H, { n: 2 })].concat(W.falls.map(([f, p]) => dent(p[0] + 0.0, p[2], 0.8, 0.06, f, { lip: 0.5 }))); terrain(c, t, [-3, 16, -4, 4], D);
      const T0 = 14, T = 80, v = this.view(t), e = v.eye, f = norm(sub(v.target, e)), rt = norm(cross(f, UP)), u = cross(rt, f), cam = (x, y, z) => add(e, add(mul(f, x), add(mul(u, y), mul(rt, z)))), up = smooth(18, 27, t);
      const strain = 0.2 * smooth(15, 26, t) + 0.14 * smooth(22, 30, t), st = strain * (1 - smooth(T, T + 5, t));
      // the held body, over the top of the view
      const G = [1.05, 1.0, 0], over = add(e, [0.72, 0.74, 0]), wind = smooth(71, 76, t) * (1 - smooth(76, 80, t));
      const mid = t < T ? add(bez(G, [1.05, 1.9, 0], over, up), [-0.5 * wind, 0.1 * wind, 0]) : arc([1.9, 2.4, 0], [8.6, 1.2, 0], 0.9, T, H)(t), M = t < T ? mixM(rotY(PI), frameY([0, 0, -1], [0, 1, 0]), up) : tumbling(frameY([0, 0, -1], [0, 1, 0]), [1, 0, 0], 0.4 * (Math.min(t, H) - T));
      if (t < T0) foe(c, [mixN(2.6, 1.05, smooth(0, 10, t)), 0, 0], PI, t, { walk: t < 10 }); else if (t < H) thing(c, 'zombie', mid, M, flail(t, 0.8)); else { const [p2, a] = fall([8.6, 1.2, 0], [0.12, 0.14, 0.04], t - H, 0.17); thing(c, 'zombie', p2, tumbling(frameY([0, 0, -1], [0, 1, 0]), [1, 0, 0], 0.4 * (H - T) + 0.3 * Math.min(a, 10)), { aR: [1.8, 0.7], aL: [1.3, 0.8], hurt: fade(t - H, 9, 0.3, 8) }); }
      if (t > T && t < H) riders(c, mid, [1, -0.1, 0], 2, smooth(T, T + 2, t), 0.5);
      // the hands, always in front: low at rest, on the thing while there is one
      const hold = smooth(8, 14, t) * (1 - smooth(T, T + 4, t)), rest = t > T ? smooth(T + 8, T + 20, t) : 1 - smooth(4, 12, t);
      for (const s of [1, -1]) {
        const sh = cam(-0.1, -0.42, s * 0.42), low = cam(0.62, -0.42 + 0.02 * Math.sin(t * 0.13), s * 0.4), grab = lerp(add(G, [-0.2, 0.12, s * 0.3]), add(mid, [0.02, -0.2, s * 0.34]), up), fling = cam(0.72, 0.12 - 0.5 * smooth(T + 2, T + 10, t), s * 0.2), h0 = t < T ? lerp(low, grab, hold) : lerp(fling, low, rest), dir = norm(sub(h0, sh)), hand = add(sh, mul(dir, Math.min(0.72, len(sub(h0, sh))))), S = sub(hand, mul(dir, 10 * PX)), AM = frameY(mul(dir, -1), u);
        if (c.solid()) { c.boxM(add(S, mv(AM, [0, -4 * PX, 0])), [2 * PX, 6 * PX, 2 * PX], AM, SK.hero.skin, 1); c.boxM(add(S, mv(AM, [0, 1.2 * PX, 0])), [2.2 * PX, 2.4 * PX, 2.2 * PX], AM, SK.hero.shirt, 1); }
        plates(c, S, AM, 0.5, st, s, x => x); if (t > T && t < T + 16) for (let i = 0; i < 3; i++) puff(c, add(lerp(S, hand, 0.3 + 0.3 * i), [0, -0.03 * (t - T), 0]), 0.09 + 0.015 * (t - T), 0.4 * (1 - (t - T) / 16), i * 5 + s);
      }
      foe(c, [9.0, 0, 0.1], PI, t, { kind: 'husk', walk: t < H - 2, hits: [[H, [1, 0, 0.1], 2.4, 0.5]] }); foe(c, [10.4, 0, -0.9], PI, t, { kind: 'skeleton', hits: [[H + 4, [1, 0, -0.4], 2, 0.3]] }); foe(c, [10.6, 0, 1.2], PI, t, { walk: t < H, seed: 3, hits: [[H + 5, [1, 0, 0.5], 1.8, 0.3]] });
      stack(c, [8.7, 1.2, 0], [1, 0, 0], 2, H, t, { s: 0.6, th: 0.09, from: 0.7 }); smack(c, [8.8, 1.2, 0], [1, 0, 0], H, t, 1.4); crown(c, [9.4, 0, 0], 1.8, 0.7, H + 10, t);
      for (const [g, p] of W.falls) crown(c, add(p, [0.5, 0, 0]), 0.9, 0.2, g, t, { life: 14, a: 0.4 });
    },
  });
  //# end inside

  //# together
  const TEAL = [0.25, 0.95, 0.75], GOLD = [1, 0.82, 0.38], SILVER = [0.82, 0.88, 0.98], RTEAL = [0.15, 0.85, 0.85], EMBER = [0.95, 0.28, 0.16];
  scene({
    id: 'together', name: 'With the other powers', kind: 'What a friend adds to a throw', length: 92, night: true, ground: false,
    options: [{ key: 'v', label: 'With', values: [['aurora', 'Aurora'], ['sunborn', 'Sunborn'], ['seam', 'Worldwalking'], ['road', 'Redshift']] }],
    camFor: o => ({ aurora: { target: [2.4, 1.6, 0], yaw: -PI / 2 + 0.3, pitch: 0.32, dist: 10.4 }, sunborn: { target: [2.4, 1.6, 0], yaw: -PI / 2 + 0.34, pitch: 0.22, dist: 10 }, seam: { target: [2.2, 1.6, 0], yaw: -PI / 2 + 0.3, pitch: 0.24, dist: 10 }, road: { target: [0.2, 1.5, 0], yaw: -PI / 2 + 0.34, pitch: 0.24, dist: 11.6 } })[o.v],
    about: 'A throw is the easiest thing in the mod for a friend to help with. These four are already promised on the other powers\' pages, so here they are from this side.',
    beats: [[0, '']],
    beatsFor: o => ({
      aurora: [[0, 'An iron block, thrown wide'], [26, 'Aurora magnetizes it on the way past'], [38, 'It turns round for them'], [48, 'And it hits like it was thrown twice']],
      sunborn: [[0, 'A stone, and a Sunspot in the way'], [32, 'Through the middle of it'], [44, 'It lands white-hot'], [60, 'And the ground stays molten where it stopped']],
      seam: [[0, 'A zombie, and an open seam'], [30, 'In at one'], [38, 'Out of the other, twice as hard']],
      road: [[0, 'Redshift opens a road'], [24, 'You step on it with everything you\'re carrying'], [44, 'You arrive with all of that weight, and all of that speed'], [60, 'The biggest hole on this page']],
    })[o.v],
    build: ['Aurora: magnetized thrown iron homes in, 6 blocks. Sunborn: a Sunspot adds its burn to whatever passes through.', 'Worldwalking: a foe thrown into a seam keeps its speed and takes twice the hit coming out.', 'Redshift: the road\'s speed is added to Barge\'s swept hit; the crater counts as Come Down\'s.'],
    stage(c, o) { stageGround(c, { aurora: [-3, 12, -5, 5], sunborn: [-3, 12, -4, 4], seam: [-3, 12, -4, 4], road: [-7, 11, -6, 6] }[o.v]); tree(c, -8, -9, 4); tree(c, 13, -9, 5, 1.2); tree(c, 3, -13, 4.6); },
    follow(t, o) { return ({ aurora: jolt(t, [[48, 0.9]]), sunborn: jolt(t, [[44, 1.0]]), seam: jolt(t, [[46, 0.8]]), road: jolt(t, [[46, 2.0]]) })[o.v]; },
    draw(c, t) { this[this.opt.v](c, t); },
    thrower(c, t, T, kind, at, look, D) {
      const pose = keys(t, [[0, OVER], [T - 12, OVER], [T - 5, Object.assign({}, OVER, { fold: -0.42, turn: -0.3, sink: 3.2, hx: -3, fr: [-5, 2], fl: [3, 2], aR: [3.5, 0.2], aL: [3.4, 0.2], nod: 0.2 })], [T, { sink: 1.4, fold: 0.42, turn: 0.35, hx: 3.4, fr: [-6, 2, 0.6], fl: [5, 2], aR: [1.9, 0.06], aL: [1.9, 0.06], nod: -0.2 }, 'i'], [T + 6, { sink: 2, fold: 0.85, turn: 0.45, hx: 4, fr: [-6, 2, 2.4], fl: [6, 2], aR: [0.6, 0.1], aL: [0.5, 0.1], nod: -0.6 }, 'o'], [T + 14, { fr: [-1.5, 1], fl: [2, 1], aR: [0.5, 0.55], aL: [0.4, 0.55] }]]), b = bones('hero', at, 0, pose), hold = mul(add(b.handR, b.handL), 0.5), hz = BODY.test(kind) ? 0.14 : 0.46;
      const r = man(c, 'hero', at, 0, Object.assign({}, pose, { strain: 0.34 * (1 - smooth(T, T + 5, t)) })); if (t < T) thing(c, kind, add(hold, mul(norm(sub(hold, b.neck)), hz)), BODY.test(kind) ? frameY([0, 0, -1], norm(sub(hold, b.neck))) : rotZ(-pose.fold * 0.6), look); lighten(c, r, T + 1, t); crown(c, at, 0.8, 0.22, T, t, { life: 16 }); return r;
    },
    aurora(c, t) {
      const T = 22, H = 48, D = [dent(6.2, 0.2, 1.7, 0.4, H, { n: 3 })]; terrain(c, t, [-3, 12, -5, 5], D); this.thrower(c, t, T, 'iron', [-1.6, 0, 0], {}, D);
      const F = [6.0, 1.1, 0.2], pth = k => { const u = 1 - k, P = [[-0.4, 2.2, 0], [3.4, 2.9, 3.2], [9.6, 2.6, 4.6], [9.4, 1.6, -2.4], F], B = [u ** 4, 4 * k * u ** 3, 6 * k * k * u * u, 4 * k ** 3 * u, k ** 4]; return P.reduce((m, p, i) => add(m, mul(p, B[i])), [0, 0, 0]); }, k = clamp((t - T) / (H - T), 0, 1), kk = k * 0.7 + 0.3 * k * k, p = pth(kk), v = norm(sub(pth(Math.min(1, kk + 0.01)), pth(Math.max(0, kk - 0.01))));
      const mag = smooth(T + 3, T + 8, t); if (t >= T && t < H) { thing(c, 'iron', p, tumbling(I3, v, 0.35 * (t - T))); riders(c, p, v, 2, smooth(T, T + 2, t), 0.5); }
      const A = [1.6, 0, -3.0], reach = fade(t - T - 1, H - T + 6, 5, 10), ay = yawTo(A, t < T ? [0, 0, 0] : p), a = man(c, 'ally2', A, ay, { sink: 1.2, fr: [-2, 2], fl: [3, 2], aR: [1.55 * smooth(T - 8, T + 2, t), 0.05], aL: [0.4, 0.5], turn: 0.3 * reach });
      if (!c.solid() && reach > 0.01) for (let i = 0; i < 5; i++) { const s = (i - 2) * 0.5, tgt = t < H ? p : F, m = add(lerp(a.handR, tgt, 0.5), [0.6 * s, 1.2 + 0.6 * Math.abs(s), 0.7 * s]), pts = Array.from({ length: 15 }, (_, j) => bez(a.handR, m, tgt, j / 14)); c.ribbonW(pts, pts.map((_, j) => 0.03 + 0.13 * Math.sin(PI * j / 14)), c.glow() ? (i % 2 ? [0.5, 0.45, 1] : TEAL) : mixc(TEAL, [0, 0.2, 0.2], 0.4), pts.map((_, j) => (c.glow() ? 0.32 : 0.28) * reach * Math.sin(PI * j / 14))); }
      if (c.glow() && t >= T && t < H) c.glowAt(p, 1.0, TEAL, 0.3 * mag);
      foe(c, [6.2, 0, 0.2], PI, t, { kind: 'husk', hits: [[H, [0.3, 0, 1], 2.6, 0.6]] }); foe(c, [7.4, 0, 1.4], PI, t, { kind: 'zombie', seed: 2, hits: [[H + 4, [0.3, 0, 1], 2, 0.4]] }); foe(c, [4.6, 0, 1.8], PI, t, { kind: 'skeleton' });
      if (t >= H) { const [q, an] = fall(F, [0.02, 0.12, 0.12], t - H, 0.5); thing(c, 'iron', [q[0], q[1] + groundY(q, t, D), q[2]], tumbling(I3, v, 0.35 * (H - T) + 0.1 * Math.min(an, 12))); }
      stack(c, [6.1, 1.1, -0.1], [0.1, -0.2, 1], 3, H, t, { s: 0.55, th: 0.09, from: 0.8 }); smack(c, F, [0, 0, 1], H, t, 1.5); crown(c, [6.2, 0, 0.6], 1.9, 0.8, H, t); clods(c, [6.2, 0.1, 0.4], 12, H, t);
    },
    sunborn(c, t) {
      const T = 22, C = 32, H = 44, D = [dent(8.0, 0, 1.8, 0.45, H, { n: 2, hot: 0 })]; terrain(c, t, [-3, 12, -4, 4], D); this.thrower(c, t, T, 'stone', [-1.6, 0, 0], {}, D);
      const f = arc([-0.4, 2.2, 0], [8.0, 0.6, 0], 1.5, T, H), S = f(C), k = clamp((t - T) / (H - T), 0, 1), p = f(Math.min(t, H)), heat = smooth(C, C + 3, t) * (1 - 0.5 * smooth(H + 20, H + 48, t)), on2 = smooth(2, 12, t) * (1 - smooth(C + 6, C + 20, t));
      const A = [2.6, 0, -2.6], a = man(c, 'ally', A, yawTo(A, S), { sink: 1, fr: [-2, 2], fl: [3, 2], aR: [2.2 * on2, 0.05], aL: [0.3, 0.4] }); if (c.solid()) for (const s of [a.handR]) { }
      const ax = norm(sub(f(C + 0.5), f(C - 0.5)));
      if (!c.solid() && on2 > 0.01) { c.disc(S, ax, 1.0, c.glow() ? GOLD : [0.95, 0.7, 0.25], (c.glow() ? 0.3 : 0.42) * on2, 0.05 * on2); c.ring(S, ax, 1.05, 0.16, 0, TAU, c.glow() ? GOLD : [1, 0.8, 0.35], (c.glow() ? 0.55 : 0.75) * on2); for (let i = 0; i < 10; i++) { const b = basis(ax), g = i / 10 * TAU + t * 0.02, w = 0.09; flatq(c, [on(S, b, g - w, 1.14), on(S, b, g + w, 1.14), on(S, b, g + w * 0.2, 1.5 + 0.1 * Math.sin(t * 0.3 + i)), on(S, b, g - w * 0.2, 1.5 + 0.1 * Math.sin(t * 0.3 + i))], c.glow() ? GOLD : [1, 0.78, 0.3], [0.5 * on2, 0.5 * on2, 0, 0]); } c.glowAt(a.handR, 0.35, GOLD, 0.35 * on2); }
      const q = t < H ? p : [8.0, 0.42 + groundY([8, 0, 0], t, D), 0], M = tumbling(I3, [1, 0, 0], 0.32 * (Math.min(t, H) - T));
      if (t >= T) { if (c.solid()) { const col = mixc(STONE, [1, 0.93, 0.74], heat); c.boxM(q, [0.5, 0.5, 0.5], M, c.daylight > 0.7 ? col : mul(col, 1 + 0.9 * heat), 1); } else if (heat > 0) c.glowAt(q, 1.3, c.glow() ? [1, 0.75, 0.35] : [1, 0.85, 0.55], (c.glow() ? 0.5 : 0.25) * heat); if (t < H) { riders(c, p, sub(f(t + 1), f(t)), 2, smooth(T, T + 2, t), 0.5); if (!c.solid() && t > C) { const pts = Array.from({ length: 8 }, (_, i) => f(Math.max(C, t - i * 1.1))); c.ribbonW(pts, pts.map((_, i) => 0.4 * (1 - i / 8)), c.glow() ? [1, 0.65, 0.25] : [1, 0.7, 0.3], pts.map((_, i) => 0.45 * (1 - i / 8))); } } }
      [[7.6, 0.9, 0], [8.8, -0.7, 1], [9.0, 0.8, 2]].forEach(([x, z, i]) => foe(c, [x, 0, z], PI, t, { kind: ['zombie', 'husk', 'skeleton'][i], seed: i, hits: [[H + 0.5, norm([x - 7.6, 0, z]), 2.7, 0.7]] }));
      if (!c.solid() && t > H) { const g = 1 - smooth(H + 24, 92, t), y = groundY([8, 0, 0], t, D); c.disc([8, y + 0.1, 0], UP, 1.7, c.glow() ? [1, 0.6, 0.2] : [1, 0.6, 0.25], (c.glow() ? 0.35 : 0.6) * g, 0); }
      stack(c, [8, 0.75, 0], [0.3, -1, 0], 2, H, t, { s: 0.7, th: 0.09, from: 1.2 }); crown(c, [8, 0, 0], 2.2, 1.0, H, t); clods(c, [8, 0.2, 0], 16, H, t, { cols: [[1, 0.8, 0.4], DIRT, STONE] });
    },
    seam(c, t) {
      const T = 22, I = 30, O = 36, H = 46, D = [dent(7.6, 0.0, 1.8, 0.4, H + 8, { n: 4 })]; terrain(c, t, [-3, 12, -4, 4], D); this.thrower(c, t, T, 'zombie', [-1.8, 0, 0], Object.assign(flail(t, 0.8), { legR: 0.2 }), D);
      const P1 = [2.2, 1.6, 0], P2 = [3.6, 2.9, -2.9], open = smooth(4, 14, t) * (1 - smooth(O + 4, O + 12, t)), tgt = [7.0, 1.1, 0], d2 = norm(sub(tgt, P2));
      const slit = (P, ax, k) => { if (c.solid() || k < 0.01) return; const M = frameY(UP, ax), n = 14, W = 0.62 * k, HH = 1.35 * smooth(0, 0.4, k), pt = (i, s, e) => { const u = i / n * 2 - 1; return add(P, mv(M, [0, u * (HH + e), s * (W + e) * Math.sqrt(Math.max(0, 1 - u * u)) * (1 - 0.25 * Math.abs(u)) + s * e])); }; for (let i = 0; i < n; i++) { if (c.soft()) flatq(c, [pt(i, -1, 0), pt(i + 1, -1, 0), pt(i + 1, 1, 0), pt(i, 1, 0)], [0.2, 0.16, 0.34], [0.94, 0.94, 0.94, 0.94]); for (const s of [1, -1]) flatq(c, [pt(i, s, 0), pt(i + 1, s, 0), pt(i + 1, s, 0.1), pt(i, s, 0.1)], c.glow() ? SILVER : [0.9, 0.94, 1], c.glow() ? [0.5, 0.5, 0.1, 0.1] : [0.95, 0.95, 0.5, 0.5]); } };
      slit(P1, [1, 0, 0], open); slit(P2, d2, open);
      const A = [0.6, 0, -2.5]; man(c, 'ally3', A, yawTo(A, [3.2, 0, -1]), { sink: 0.8, fr: [-2, 2], fl: [3, 2], aR: [1.5 * open, 0.25], aL: [1.5 * open, 0.25] });
      if (t >= T && t < I) { const f = arc([-0.6, 2.2, 0], P1, 0.25, T, I); thing(c, 'zombie', f(t), tumbling(frameY([0, 0, -1], [0, 1, 0]), [1, 0, 0], 0.4 * (t - T)), flail(t, 1)); riders(c, f(t), [1, -0.05, 0], 2, smooth(T, T + 2, t)); }
      if (t >= O && t < H) { const f = arc(P2, tgt, 0.0, O, H - 2)(t); thing(c, 'zombie', f, tumbling(frameY([0, 0, -1], [0, 1, 0]), d2, 0.6 * (t - O)), flail(t, 1)); riders(c, f, d2, 4, smooth(O, O + 2, t), 0.5); }
      if (t >= H) { const [q, a] = fall([7.0, 1.1, 0.1], [0.08, 0.16, 0.14], t - H, 0.2); thing(c, 'zombie', q, tumbling(frameY([0, 0, -1], [0, 1, 0]), d2, 0.6 * (H - O) + 0.25 * Math.min(a, 14)), { aR: [1.8, 0.7], aL: [1.3, 0.8], hurt: fade(t - H, 9, 0.3, 8) }); }
      if (!c.solid()) for (const [P, h] of [[P1, I], [P2, O]]) { const e = t - h; if (e > 0 && e < 8) c.glowAt(P, 1.1, SILVER, 0.5 * (1 - e / 8)); }
      foe(c, [7.2, 0, 0.1], PI, t, { kind: 'husk', hits: [[H, [0.6, 0, 1], 3.6, 0.7]] }); foe(c, [8.3, 0, 1.2], PI, t, { kind: 'zombie', seed: 2, hits: [[H + 4, [0.6, 0, 1], 3, 0.5]] }); foe(c, [8.2, 0, -0.9], PI, t, { kind: 'skeleton', seed: 1, hits: [[H + 2, [1, 0, -0.5], 2.4, 0.4]] });
      stack(c, [6.9, 1.15, -0.1], d2, 4, H, t, { s: 0.6, th: 0.085, from: 1 }); smack(c, tgt, d2, H, t, 1.8); crown(c, [7.6, 0, 0.2], 1.9, 0.8, H + 4, t);
    },
    road(c, t) {
      const S = 26, H = 46, D = [dent(5.0, 0, 5.0, 1.5, H, { n: 6, every: 1.1, lip: 0.3 }), dent(-5.2, 0, 1.0, 0.2, S)]; terrain(c, t, [-7, 11, -6, 6], D);
      const x = keysN(t, [[0, -5.4], [S, -5.6], [S + 6, -4.4, 'i'], [H, 4.6, 'i'], [H + 8, 5.0, 'o'], [92, 5.0]]), at = [x, groundY([x, 0, 0], t, D) * (t > H ? 1 : 0), 0], going = t > S && t < H, j = Math.sin(t * 2.1);
      const rx = keysN(t, [[0, -4.6], [6, -4.6], [18, 9.6, 'i'], [92, 9.6]]), lay = clamp((rx + 4.6) / 14.2, 0, 1), fadeR = smooth(4, 10, t) * (1 - smooth(H, H + 16, t));
      if (!c.solid() && fadeR > 0.01) for (let i = 0; i < 3; i++) { const z = (i - 1) * 0.42, x1 = mixN(-5.4, 4.4, Math.min(1, lay * 1.3)), n = 16, pts = Array.from({ length: n + 1 }, (_, q) => [mixN(-5.4, x1, q / n), 0.06 + 0.02 * i, z + 0.08 * Math.sin(q * 0.9 + t * 0.12 + i)]); for (let q = 0; q < n; q++) flatq(c, [add(pts[q], [0, 0, -0.2]), add(pts[q + 1], [0, 0, -0.2]), add(pts[q + 1], [0, 0, 0.2]), add(pts[q], [0, 0, 0.2])], mixc(EMBER, RTEAL, q / n), [0.34, 0.34, 0.34, 0.34].map(a => a * fadeR * (c.glow() ? 0.9 : 1.3))); }
      man(c, 'ally3', [rx, 0, t < 18 ? 0 : 0.0 - 2.4 * smooth(18, 24, t)], t > 24 ? PI : 0, t > 6 && t < 18 ? Object.assign(jog(t * 0.9, 1.1), { fold: 0.5 }) : STAND);
      if (!c.solid() && t > 6 && t < 26) for (let i = 1; i < 6; i++) { const b = rx - i * 0.5; if (b > -4.8) c.glowAt([b, 1.0, 0], 0.5, c.glow() ? mixc(RTEAL, EMBER, i / 6) : mixc(EMBER, RTEAL, 0.3), 0.2 * (1 - i / 7) * (1 - smooth(18, 26, t))); }
      const LOW = { sink: 3.4, fold: 0.7, turn: 0.55, aR: [0.6, -0.1], aL: [2.3, 0.1], nod: -0.45, hx: 1 }, pose = keys(t, [[0, Object.assign({}, YOKE_L, POSE_L('golem'))], [S - 8, Object.assign({}, YOKE_L, POSE_L('golem'))], [S - 1, Object.assign({}, YOKE_L, { sink: 5, fold: 0.5, turn: -0.3, hx: -3, fr: [-6, 2], fl: [3, 2] })], [S + 5, LOW, 'i'], [H, LOW], [H + 4, { sink: 7.2, fold: 0.6, fr: [-6, 3], fl: [6, 3], aR: [0.8, 0.5], aL: [2.3, 0.1] }, 'o'], [H + 26, Object.assign({}, YOKE_L, POSE_L('golem'))]]), run = going ? { fr: [6 * j, 1.4, 2.8 * Math.max(0, Math.cos(t * 2.1))], fl: [-6 * j, 1.4, 2.8 * Math.max(0, -Math.cos(t * 2.1))] } : {};
      carry(c, 'hero', at, 0, Object.assign({}, pose, run, { strain: 0.62 }), 'golem', -1, { look: { aR: 1.35, aL: 1.6, legR: 0.7, legL: 0.5, nod: 0.3 } });
      if (going && !c.solid()) for (let i = 0; i < 4; i++) slab(c, [x + 0.55 - 0.4 * i - 0.12 * i * smooth(S, H, t) * 3, 1.05, 0], [1, 0, 0], 0.62, 0.06, 0.8 * smooth(S + 4, S + 8, t) * (1 - i / 6), { x: [0, 1, 0] });
      [[4.9, 0.5, 0], [5.6, -1.1, 1], [6.3, 0.9, 2], [5.2, 2.0, 3], [6.8, -0.4, 4]].forEach(([fx, z, i]) => foe(c, [fx, 0, z], PI, t, { kind: ['zombie', 'husk', 'skeleton', 'zombie', 'husk'][i], seed: i, hits: [[H + i * 0.3, norm([fx - 3.2, 0, z]), 5.4, 1.3]], turns: 2.5 }));
      stack(c, [5.0, 1.1, 0], [1, -0.25, 0], 8, H, t, { s: 1.0, th: 0.08, from: 1.6, every: 1 }); crown(c, [5.0, 0, 0], 5.0, 2.4, H, t, { life: 40 }); clods(c, [5.0, 0.3, 0], 40, H, t, { out: 0.4, up: 0.55, size: 0.15, life: 46, dir: [0.4, 0, 0] }); crown(c, [-5.3, 0, 0], 1.1, 0.4, S + 1, t, { dir: [-1, 0, 0] });
      if (c.soft() && t > H && t < H + 30) c.disc([5.0, groundY([5, 0, 0], t, D) + 0.1, 0], UP, 3.2, bru(c), 0.4 * (1 - (t - H) / 30), 0);
    },
  });
  //# end together

  /*SCENES*/

  // the helpers reactions.js draws this power with
  (K.parts = K.parts || {}).heavyweight = { SLATE, CHALK, BRUISE, man, keys, keysN, lerpKeys, mixPose, bones, seat, carry, pickup, thing, golem, limp, tumbling, frameY, STAND, READY, UNDER, STRAIN, DRIVE, OVER, YOKE, YOKE_L, POSE_L, stageGround, terrain, dent, groundY, stroke, chalkRing, cross2, crown, puff, clods, slab, stack, smack, footfall, trudge, walkPose, jog, arc, fall, foe, shade, jolt, tree };
  window.SKETCHES = { power: 'heavyweight', scenes, fit: 1.7 };
}
