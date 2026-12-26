// Guynorman's fight, as moving sketches: what he breaks, he breaks twice, and each of the five big blades in his arm holds something
// Sylar stole. Designed from docs/volume-two-chapter-two.md, "Guynorman"; his body is guynorman-model.js.
'use strict';
{
  const { add, sub, mul, norm, cross, dot, lerp, clamp, mixc, rgb, smooth, hash, TAU, UP, len } = K;
  const V = rgb(0xb072ff), PALE = rgb(0xe9d6ff), DEEP = rgb(0x3a1a66), GREEN = rgb(0x54e0a0), GOLD = rgb(0xffcf6a), WHITE = [1, 1, 1];
  const STONE = [0.66, 0.64, 0.62], EARTH = [0.46, 0.35, 0.26], ICE = [0.62, 0.84, 0.95];
  Object.assign(K.SKIN, {
    shift: { skin: rgb(0xb98a66), hair: rgb(0x6b2a22), shirt: rgb(0x2e5b60), trim: rgb(0xff6a4a), legs: rgb(0x23282e), shoe: rgb(0x14171c) },
    walker: { skin: rgb(0xd8ab88), hair: rgb(0x20202a), shirt: rgb(0x4a4458), trim: rgb(0xc9cdd2), legs: rgb(0x2a2733), shoe: rgb(0x15131a) },
    heavy: { skin: rgb(0x8a5f45), hair: rgb(0x17110e), shirt: rgb(0x4d5561), trim: rgb(0xe8e2d2), legs: rgb(0x34303c), shoe: rgb(0x18151c) },
  });

  // ---------------------------------------------------------------- moving
  const ease = { in: k => k * k * k, out: k => 1 - (1 - k) ** 3, hit: k => k * k * k * k, line: k => k, soft: k => k * k * (3 - 2 * k) };
  const blend = (a, b, k) => {
    if (b === undefined) return a; if (a === undefined || a === null || b === null) return k < 0.5 ? a : b;
    if (typeof a === 'number') return a + (b - a) * k;
    if (Array.isArray(a)) return a.map((v, i) => v + (b[i] - v) * k);
    const o = {}; for (const n of new Set([...Object.keys(a), ...Object.keys(b)])) o[n] = blend(a[n] === undefined ? 0 : a[n], b[n] === undefined ? 0 : b[n], k); return o;
  };
  /** A value at t from its keys, [[tick, value, how it gets there], ...]. */
  const keys = (t, list) => {
    if (t <= list[0][0]) return list[0][1];
    for (let i = 1; i < list.length; i++) if (t < list[i][0]) return blend(list[i - 1][1], list[i][1], ease[list[i][2] || 'soft']((t - list[i - 1][0]) / (list[i][0] - list[i - 1][0])));
    return list[list.length - 1][1];
  };
  /** A pose at t: every key changes only what it names, and keeps the rest. */
  const act = (t, list, still = {}) => {
    let on = { ...G.REST, hand: [-34, 23, 34], ...still }; const full = list.map(([at, p, how]) => [at, on = { ...on, ...p }, how]);
    return keys(t, full);
  };
  /** He breathes, his arm shudders, and now and then the time in him skips: his head is back where it was half a second ago. */
  const alive = (p, t, much = 1) => {
    const b = Math.sin(t * 0.11), sh = Math.sin(t * 1.9) * Math.sin(t * 0.31);
    const skip = Math.floor(t / 47), s = t - skip * 47, back = s > 30 && s < 33 ? 1 : 0;
    const turn = 0.16 * Math.sin((t - back * 10) * 0.07 + skip), nod = 0.05 * Math.sin((t - back * 10) * 0.19);
    return { ...p, chest: [p.chest[0] + 0.025 * b * much, p.chest[1], p.chest[2] + 0.01 * sh], head: [p.head[0] + nod - 0.02 * b, p.head[1] + turn + back * 0.5, p.head[2] - back * 0.35],
      scarf: [p.scarf[0] + 0.08 * Math.sin(t * 0.09), p.scarf[1] + 0.05 * Math.sin(t * 0.13)], glow: p.glow * (0.82 + 0.18 * Math.sin(t * 0.35) + 0.1 * sh) };
  };
  const REACH = { 0.8: 23 * 0.8, 1: 23, 1.36: 23 * 1.36 };

  // ---------------------------------------------------------------- what things are drawn with
  /** The dark under something that is off the ground. */
  const shade = (c, at, r, a = 0.42, floor = 0) => { if (c.soft()) c.disc([at[0], floor + 0.03, at[2]], UP, r, [0, 0, 0], a, 0); };
  /** Where a blow is about to land: it fills to the edge exactly as it does. */
  const warn = (c, at, r, k, col = V, out = 0) => {
    if (k <= 0 || out >= 1) return; const a = (1 - out) * Math.min(1, k * 4), p = [at[0], (at[1] || 0) + 0.05, at[2]];
    if (c.soft()) { c.disc(p, UP, r, mixc(col, [0, 0, 0], 0.45), 0.3 * a, 0.42 * a); c.disc(add(p, [0, 0.01, 0]), UP, r * k, col, 0.5 * a, 0.62 * a); }
    if (c.glow()) c.ring(p, UP, r, 0.09, 0, TAU, col, 0.75 * a);
  };
  /** A pane of stopped time: an uneven sheet, cracked into wedges that don't quite meet. open: how far apart they have come. */
  const pane = (c, at, n, r, seed, alpha, open = 0.05, col = V) => {
    if (alpha <= 0.01) return; const b = K.basis(n), sides = 7, rim = i => { const j = (i + sides) % sides; return [(j + 0.7 * (hash(seed, j) - 0.5)) * TAU / sides, r * (0.62 + 0.55 * hash(seed, j + 20))]; };
    const mid = K.on(at, b, hash(seed, 40) * TAU, r * 0.22);
    for (let i = 0; i < sides; i++) {
      const [a0, r0] = rim(i), [a1, r1] = rim(i + 1), am = (a0 + a1 + (a1 < a0 ? TAU : 0)) / 2, off = mul(sub(K.on(at, b, am, 1), at), open * r * (0.6 + hash(seed, i + 60))), lift = mul(norm(n), (hash(seed, i + 80) - 0.5) * open * r * 1.2);
      const p = q => add(q, add(off, lift)), A = p(K.on(at, b, a0, r0)), B = p(K.on(at, b, a1, r1)), M = p(mid), k = 0.55 + 0.45 * hash(seed, i + 100);
      if (c.soft()) { c.tri(M, A, B, mixc(DEEP, col, 0.35 + 0.4 * k), alpha * 0.62, alpha * 0.8, alpha * 0.8); }
      if (c.glow()) { c.tri(M, A, B, col, alpha * 0.1 * k, alpha * 0.34 * k, alpha * 0.34 * k); }
    }
  };
  /** Ground that has been struck: slabs of it tipped up round the place. k: how much, twice: whether it has been struck again. */
  const crater = (c, at, r, k, seed = 3, col = STONE) => {
    if (!c.solid() || k <= 0) return;
    const n = Math.round(9 + r * 3);
    for (let i = 0; i < n; i++) {
      const a = (i + 0.4 * hash(seed, i)) * TAU / n, d = r * (0.62 + 0.4 * hash(seed, i + 30)), s = 0.26 + 0.34 * hash(seed, i + 60), up = k * (0.3 + 0.5 * hash(seed, i + 90));
      c.box([at[0] + Math.cos(a) * d, (at[1] || 0) - 0.1 + up * s, at[2] + Math.sin(a) * d], s * 1.25, 0.16, s, -a, 0, -0.75 * up, mul(col, 0.75 + 0.4 * hash(seed, i + 120)), 1);
    }
    for (let i = 0; i < n; i++) { const a = hash(seed, i + 200) * TAU, d = r * 0.6 * Math.sqrt(hash(seed, i + 230)), s = 0.2 + 0.3 * hash(seed, i + 260); c.box([at[0] + Math.cos(a) * d, (at[1] || 0) - 0.02 - 0.02 * i / n, at[2] + Math.sin(a) * d], s, 0.05, s * 0.8, a, 0, 0, mul(EARTH, 0.7 + 0.5 * hash(seed, i + 290)), 1); }
  };
  /** Stone thrown up by a blow at t0. */
  const burst = (c, at, t0, t, n, seed, col = STONE, speed = 0.3, size = 0.2) => {
    const age = t - t0; if (!c.solid() || age < 0 || age > 34) return;
    for (let i = 0; i < n; i++) {
      const a = hash(seed, i) * TAU, v = speed * (0.45 + 0.8 * hash(seed, i + 40)), up = speed * (0.7 + 1.1 * hash(seed, i + 80)), s = size * (0.35 + 0.9 * hash(seed, i + 120)) * (age > 26 ? (34 - age) / 8 : 1);
      const y = (at[1] || 0) + up * age - 0.024 * age * age; if (y < -0.4) continue;
      c.box([at[0] + Math.cos(a) * (0.6 + v * age), Math.max(s, y), at[2] + Math.sin(a) * (0.6 + v * age)], s, s * 0.8, s, age * 0.3 + i, age * 0.21 * (i % 2 ? 1 : -1), 0, mul(col, 0.7 + 0.5 * hash(seed, i + 160)), 1);
    }
  };
  /** The dust off it, low and wide. */
  const dust = (c, at, t0, t, r, a = 0.4) => {
    const age = t - t0; if (!c.soft() || age < 0 || age > 26) return; const k = 1 - age / 26, far = r * (0.7 + 0.8 * ease.out(age / 26));
    for (let i = 0; i < 12; i++) { const q = i * TAU / 12 + hash(5, i); c.disc([at[0] + Math.cos(q) * far, (at[1] || 0) + 0.25 + 0.03 * age, at[2] + Math.sin(q) * far], sub(c.camera(), at), 0.7 + 0.05 * age, [0.62, 0.58, 0.54], a * k * 0.6, 0); }
  };
  const flash = (c, at, t0, t, col, size = 1) => {
    const age = t - t0; if (!c.glow() || age < 0 || age > 12) return;
    c.glowAt(at, size * (1.6 + age * 0.16), col, 0.75 * (1 - age / 9)); c.ring([at[0], at[1] + 0.02, at[2]], UP, size * (0.5 + age * 0.42), 0.16 * size, 0, TAU, col, 0.8 * (1 - age / 12));
  };
  /** Somebody running along a path of keys: where they are, which way they face, and their legs. */
  const runner = (t, path, extra = {}) => {
    const p = keys(t, path), q = keys(t + 0.6, path), d = sub(q, p), go = Math.hypot(d[0], d[2]) / 0.6, yaw = go > 0.01 ? Math.atan2(d[2], d[0]) : extra.yaw || 0;
    const swing = Math.min(1, go * 5) * Math.sin(t * 0.95) * 0.95;
    return [p, extra.face !== undefined ? extra.face : yaw, { legR: swing, legL: -swing, raiseR: -swing * 0.8, raiseL: swing * 0.8, lean: Math.min(0.25, go * 1.2), ...(extra.pose || {}) }];
  };
  const person = (c, kind, r, more = {}) => { K.figure(c, kind, r[0], r[1], { ...r[2], ...more }); shade(c, r[0], 0.55, r[0][1] > (more.floor || 0) + 0.1 ? 0.3 : 0.4, more.floor || 0); };
  /** The other half of the blow, waiting: his own fist in stopped time, on the way down it came, with the air it broke behind it. */
  const waits = (c, h, at, alpha, seed, from, drop = 0) => {
    if (alpha <= 0) return; const up = h.pose.size, y = 1.7 * up * (1 - drop), dir = norm(sub(from, at));
    for (let i = 0; i < 6; i++) { const k = i / 5, p = add(at, add([0, y + 0.3, 0], mul(dir, (0.4 + k * 3.4) * (1 - 0.75 * drop)))); pane(c, p, add(dir, [0.15 * Math.sin(i * 2.1), 0.1, 0.2 * Math.cos(i * 1.7)]), up * (1.15 - 0.1 * i), seed + i, alpha * (0.9 - 0.11 * i), 0.07 + 0.05 * Math.sin(c.time() * 0.2 + i) * 0.5); }
    fist(c, h, add(at, [0, y + 0.55 * up, 0]), alpha > 0.35 ? 0.9 : 0);
    if (c.glow()) c.glowAt(add(at, [0, y + 0.3, 0]), 2.4 * up, V, 0.28 * alpha);
  };
  /** His fist by itself, in violet. */
  const fist = (c, h, at, k) => {
    if (!c.solid() || k <= 0) return; const ph = G.put([0, 0, 0], h.yaw, { ...h.pose, grip: [0, 0, 0], twist: 0, curl: 1 }), base = ph.at('hand'), wash = [V[0], V[1], V[2], k];
    const one = (mesh, bone) => c.his.push({ mesh, M: K.mm(ph.W.M, ph.B[bone].M), o: add(at, sub(ph.at(bone), base)), lit: [0, 0, 0, 0], glow: 1.3, wash });
    one('hand', 'hand'); one('thumb', 'thumb'); for (let i = 0; i < 3; i++) { one('finger', 'finger' + i); one('tip', 'tip' + i); }
  };
  /** A lit blade: its light, and the light it throws. */
  const blaze = (c, h, kind, k, t) => {
    if (k <= 0 || !c.glow()) return; const [a, b] = G.edge(h, kind), col = G.LIT[kind], m = lerp(a, b, 0.55), f = 0.85 + 0.15 * Math.sin(t * 1.1);
    c.glowAt(m, 1.5, col, 0.5 * k * f); c.glowAt(b, 0.8, col, 0.7 * k * f); c.ribbonW([a, m, b], [0.24, 0.34, 0.12], col, [0.2 * k, 0.6 * k * f, 0.5 * k]);
  };

  // ---------------------------------------------------------------- where it happens
  /** The yard at Noonday: worn concrete, a kerb, the foot of the tower. */
  const yard = (c, tower = true) => {
    if (c.solid()) {
      for (let x = -13; x < 13; x++) for (let z = -13; z < 13; z++) { const k = 0.82 + 0.2 * hash(x * 13 + 5, z * 29 + 1), j = 0.03; c.litFace([x * 2 + j, 0, z * 2 + j], [x * 2 + j, 0, z * 2 + 2 - j], [x * 2 + 2 - j, 0, z * 2 + 2 - j], [x * 2 + 2 - j, 0, z * 2 + j], mul(STONE, k), 1); }
      c.litFace([-26, -0.05, -26], [-26, -0.05, 26], [26, -0.05, 26], [26, -0.05, -26], [0.2, 0.2, 0.2], 1);
      if (tower) {
        c.box([-19, 6, -13], 4.5, 6, 4.5, 0, 0, 0, [0.5, 0.49, 0.5], 1); c.box([-19, 12.5, -13], 5, 0.5, 5, 0, 0, 0, [0.38, 0.38, 0.4], 1);
        for (let i = 0; i < 6; i++) c.box([-14.42, 2 + i * 1.7, -13 + (i % 2 ? 1.6 : -1.6)], 0.06, 0.6, 0.5, 0, 0, 0, [0.12, 0.13, 0.17], 1);
        for (let i = 0; i < 9; i++) c.box([-25 + i * 6, 0.55, 20], 2.6, 0.55, 0.4, 0, 0, 0, mul([0.5, 0.48, 0.46], 0.9 + 0.2 * hash(8, i)), 1);
      }
    }
    if (c.glow() && tower) for (let i = 0; i < 6; i++) c.glowAt([-14.3, 2 + i * 1.7, -13 + (i % 2 ? 1.6 : -1.6)], 0.9, GOLD, 0.35);
  };
  /** The last night's sky: the flare, edge to edge, coming down behind the tower. (Near enough that the haze leaves it alone.) */
  const flare = c => {
    if (!c.glow()) return; const r = 40, n = 48;
    const wave = (j, band) => 0.045 * Math.sin(j * 0.31 + band * 1.7) + 0.02 * Math.sin(j * 0.83 + band * 2.3) + 0.012 * Math.sin(j * 1.7 + band);
    const at = (j, e) => { const a = Math.PI + 0.55 + (j - n / 2) * 0.075; return [Math.cos(a) * Math.cos(e) * r, Math.sin(e) * r, Math.sin(a) * Math.cos(e) * r]; };
    const edge = j => Math.min(1, Math.min(j, n - j) / 8);
    // what is behind it, the length of the sky, and then the tongues of it, one behind another
    for (let i = 0; i < n; i++) c.quad(at(i, -0.04), at(i + 1, -0.04), at(i + 1, 0.95), at(i, 0.95), rgb(0xb43a2a), 0.5 * edge(i), 0.5 * edge(i + 1), 0, 0);
    for (let band = 0; band < 5; band++) for (let i = 0; i < n; i++) {
      const e = j => 0.03 + 0.15 * band + wave(j, band), tall = 0.15 + 0.03 * band, col = [rgb(0xffc46a), rgb(0xff8a3c), rgb(0xf2552e), rgb(0xc2343c), rgb(0x7c2656)][band], a = [0.8, 0.62, 0.5, 0.4, 0.32][band];
      c.quad(at(i, e(i)), at(i + 1, e(i + 1)), at(i + 1, e(i + 1) + tall), at(i, e(i) + tall), col, a * edge(i), a * edge(i + 1), 0, 0);
      c.quad(at(i, e(i)), at(i + 1, e(i + 1)), at(i + 1, e(i + 1) - 0.03), at(i, e(i) - 0.03), col, a * edge(i), a * edge(i + 1), 0, 0);
    }
  };
  // (A night with that over it is no dark one.)
  const NIGHT = 0.84, lit = c => { if (c.daylight < 0.6) c.daylight = NIGHT; };
  const scene = s => ({ ground: false, night: true, ...s, stage: c => { lit(c); if (s.stage) s.stage(c); else { yard(c); if (c.daylight < 1) flare(c); } }, draw(c, t) { lit(c); s.draw.call(this, c, t); }, cam: { ...s.cam, dist: s.cam.dist * (s.near || 0.84) } });

  // ---------------------------------------------------------------- his blows, for the scenes that share them
  /** An overhand slam from t0: up for 26 ticks, down in 4, held for 8, then the arm drags back. at: where, in his own pixels. */
  const slam = (t0, at, f = 1) => [
    [t0, {}], [t0 + 6, { hand: [-40, 30 * f, 14], chest: [0.5, 0, 0.05], waist: [0.42, 0, 0], curl: 0.4 }],
    [t0 + 21, { hand: [-34, 104 * Math.min(1.12, f), -6], chest: [0.02, 0, -0.1], waist: [-0.06, 0, 0], head: [-0.35, -0.2, 0.1], curl: 1, lift: 1, pole: [-0.95, -0.1, -0.5], scarf: [-0.3, 0.2], footR: [-11, 0, 0], glow: 1.4 }],
    [t0 + 26, { hand: [-32, 108 * Math.min(1.12, f), -12], chest: [-0.04, 0, -0.12] }],
    [t0 + 30, { hand: [at[0], 15 * f, at[2]], chest: [0.86, 0.1, 0.06], waist: [0.62, 0, 0], head: [-1.05, -0.1, 0.2], lift: -3, pole: [-0.75, 0.75, -0.4], scarf: [0.7, 0], footR: [-11, 0, 3], footL: [9, 0, 6] }, 'hit'],
    [t0 + 38, { hand: [at[0], 14 * f, at[2]], glow: 1 }],
    [t0 + 56, { hand: [-34, 23 * f, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 0, curl: 0, scarf: [0, 0], pole: [-0.75, 0.55, -0.5], footR: [-10, 0, 7], footL: [9, 0, -5] }],
  ];
  /** He holds his arm out and closes the hand: what is hanging lands. Closed at t0 + 14. */
  const closes = (t0, f = 1) => [
    [t0, {}], [t0 + 9, { hand: [-30, 62 * f, 44], grip: [-0.9, 0, 0], curl: -0.1, chest: [0.24, 0.1, 0], waist: [0.16, 0, 0], head: [-0.3, -0.35, 0.1], pole: [-0.9, -0.3, -0.3] }],
    [t0 + 14, { hand: [-30, 58 * f, 40], curl: 1.05, chest: [0.36, 0.1, 0], glow: 1.7 }, 'in'], [t0 + 24, { hand: [-30, 56 * f, 40] }],
    [t0 + 42, { hand: [-34, 23 * f, 34], grip: [0, 0, 0], curl: 0, chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], pole: [-0.75, 0.55, -0.5], glow: 1 }],
  ];
  const spot = (pos, yaw, px) => { const o = G.put(pos, yaw, {}); const p = add(pos, K.mv(K.rotY(-yaw), [px[2] / 16, 0, -px[0] / 16])); return [p[0], 0, p[2]]; };

  const scenes = [];
  scenes.push(scene({
    id: 'him', name: 'Guynorman', kind: 'His size, his breathing, the skip', length: 188,
    cam: { target: [0.8, 2.6, 0.6], yaw: Math.PI + 0.42, pitch: 0.1, dist: 10.5 }, sway: 0.18,
    options: [{ key: 'part', label: 'Part', values: [[1, 'One'], [2, 'Two'], [3, 'Three']], start: 1 }],
    about: "The body you approved, moving. He's 5 blocks to the top of his back. The arm is never quite still, and now and then the time in him skips: his head is suddenly back where it was half a second ago. Lily's scarf is on the hand he never hits with.",
    beats: [[0, 'He stands there. The arm breathes on its own.'], [30, 'His head skips back half a second.'], [90, 'He looks at the scarf.'], [140, 'The arm pulls, and he goes with it.']],
    build: ['One rig: the hand and the feet go where the server says, and the joints between are worked out from that. So a fist is drawn exactly where it hits.', 'The arm is one size in each part of the fight: 0.8, 1 and 1.36.'],
    draw(c, t) {
      const f = [0.8, 1, 1.36][this.opt.part - 1], up = this.opt.part === 3 ? 13 : 0, feet = up ? { footL: [9, 6 + Math.sin(t * 0.1), -13], footR: [-8, 4 + Math.sin(t * 0.1 + 1), -4], heelL: 0.5, heelR: 0.6 } : {};
      const h = G.put([0, 0, 0], 0, alive(act(t, [[0, {}], [84, {}], [98, { head: [-0.2, 0.75, 0.2], handL: [-1.7, 0, -0.8], armL: [-1.25, -0.05, 0.1] }], [124, {}], [138, { head: [-0.62, -0.12, 0.16], handL: [-1, 0, -0.62], armL: [-1.05, -0.05, 0.1] }],
        [150, { hand: [-40, 27 * f, 44], chest: [0.5, 0.12, 0.08], head: [-0.7, 0.2, 0.3] }, 'in'], [172, { hand: [-34, 23 * f, 34], chest: [0.42, 0, 0], head: [-0.62, -0.12, 0.16] }]], { size: f, hand: [-34, 23 * f, 34], lift: up, ...feet }), t));
      G.draw(c, h); shade(c, [0.3, 0, 0], 2); shade(c, h.at('hand'), 1.5 * f);
      person(c, 'hero', [[2.2, 0, -3.1], 2.5, { headPitch: -0.45 }]);
    },
  }));

  // ---- the walk
  scenes.push(scene({
    id: 'drag', name: 'The arm drags', kind: 'How he gets about', length: 160,
    cam: { target: [0.4, 2.3, 0.6], yaw: Math.PI + 1.0, pitch: 0.17, dist: 12.5 },
    options: [{ key: 'part', label: 'Part', values: [[1, 'One and two'], [3, 'Three']], start: 0 }],
    about: "In parts one and two he walks, and the arm comes after him like something heavy on a rope. In part three it's the other way round: the arm reaches out, takes hold of the ground and pulls him along behind it, with his feet off the floor.",
    beats: [[0, 'A step, a step, and then the arm.'], [40, 'It scrapes a line in the concrete.'], [80, 'And again.']],
    beatsFor(o) { return o.part === 3 ? [[0, 'The arm reaches out.'], [26, 'It takes hold.'], [34, 'It pulls him after it. His feet only touch when it lets them.'], [80, 'And again. "No, no, not that way. Please."']] : this.beats; },
    build: ['Slow on purpose: 0.11 blocks a tick in part one, so anyone can walk away from him. The arm is what reaches you.', 'In part three he covers 5 blocks a pull, and turns only while the hand is off the ground.'],
    follow(t, o) { return [this.gone(t, o) - 3, 0, 0]; },
    gone(t, o) { if (o.part === 3) { const n = Math.floor(t / 80), s = t - n * 80; return (n + smooth(32, 58, s)) * 5 - 4; } return -4 + 0.055 * t + 0.35 * Math.sin(t * TAU / 40 - 1); },
    draw(c, t) {
      const three = this.opt.part === 3, f = three ? 1.36 : 0.9, x = this.gone(t, this.opt), pos = [x, 0, 0], own = (wx, y, z) => G.own(pos, 0, [wx, y / 16, -z / 16]);
      let p;
      if (three) {
        const n = Math.floor(t / 80), s = t - n * 80, from = n * 5 - 4 + 3.2, to = from + 5, go = ease.soft(clamp((s - 4) / 20, 0, 1)), hx = s < 4 ? from : from + (to - from) * go, up = Math.sin(go * Math.PI) * 44;
        const pull = smooth(30, 44, s) * (1 - smooth(50, 72, s));
        p = { size: f, lift: 11 + 5 * pull + 3 * Math.sin(t * 0.1), hand: own(hx, 23 * f + up, -34), curl: s > 24 && s < 60 ? 0.35 : 0, chest: [0.42 + 0.3 * pull, 0, 0.1 * pull], waist: [0.32 - 0.5 * pull, 0, 0], head: [-0.62 - 0.3 * pull, 0.35 * Math.sin(t * 0.5) * pull, 0.16 + 0.2 * Math.sin(t * 0.7) * pull],
          footL: [9, 5 + 6 * pull, -14 - 12 * pull], footR: [-8, 3 + 7 * pull, -8 - 14 * pull], heelL: 0.6 + 0.5 * pull, heelR: 0.7 + 0.5 * pull, scarf: [-0.7 * pull, 0.2 * pull], handL: [-1.6, 0, -0.62 - pull], armL: [-1.05 - 0.7 * pull, -0.05, 0.1] };
      } else {
        // each foot stands where it was put down until it is lifted
        const step = (t0, i) => { const n = Math.floor((t - t0) / 40), s = t - t0 - n * 40, a = -4 + 0.055 * (t0 + n * 40) + i, k = smooth(0, 15, s); return [a + 2.2 * k - 1.1, 5 * Math.sin(k * Math.PI)]; };
        const L = step(0, 0.1), R2 = step(20, -0.15), n = Math.floor((t - 8) / 40), s = t - 8 - n * 40, hx = -4 + 0.055 * (8 + n * 40) + 1.2 + 2.2 * ease.in(clamp((s - 8) / 18, 0, 1));
        const w = Math.sin(t * TAU / 40);
        p = { size: f, side: 2 * w, lift: -1 + 1.2 * Math.abs(w), fwd: 0, roll: 0.05 * w, hand: own(hx, 20.7, -36), chest: [0.46, 0.14 * Math.sin(t * TAU / 40 - 1), 0.08 * w], footL: own(L[0], L[1], 9), footR: own(R2[0], R2[1], -10), heelL: 0.4 * (L[1] / 5), heelR: 0.4 * (R2[1] / 5), scarf: [0.16 * w, 0.1 * w] };
        p.footL[0] = 9; p.footR[0] = -10; p.hand[0] = -36;
      }
      const h = G.put(pos, 0, alive({ ...G.REST, ...p }, t)); G.draw(c, h); shade(c, [x, 0, 0], 1.9); const hand = h.at('hand'); shade(c, hand, 1.6 * f);
      // the groove it leaves
      if (c.solid() && !three) for (let i = 0; i < 26; i++) { const gx = hand[0] - 0.5 - i * 0.4; if (gx > -14) c.box([gx, 0.01, hand[2] + 0.12 * Math.sin(i)], 0.24, 0.03, 0.5, 0.1 * Math.sin(i * 3), 0, 0, mul(STONE, 0.55 + 0.1 * hash(3, Math.round(gx * 2.5))), 1); }
      if (three) { const n = Math.floor(t / 80), s = t - n * 80, at = [n * 5 - 4 + 8.2, 0, 34 / 16]; crater(c, at, 1.7, smooth(24, 27, s), 9); burst(c, at, n * 80 + 24, t, 12, 8, STONE, 0.18, 0.16); dust(c, at, n * 80 + 24, t, 1.6); if (n > 0 || s < 24) crater(c, [at[0] - 5, 0, at[2]], 1.7, 1, 9); }
    },
  }));

  // ---- the blow that lands twice
  const SLAM = { at: [-14, 0, 68], r: 2.7, first: 40, second: 104 };
  scenes.push(scene({
    id: 'slam', name: 'It lands twice', kind: 'His rule, and the Space-Time blade', length: 160,
    cam: { target: [2.2, 2, 0], yaw: Math.PI + 0.95, pitch: 0.24, dist: 13.5 },
    options: [{ key: 'who', label: 'You', values: [['go', 'Move away'], ['stay', 'Go back too soon']], start: 0 }],
    about: 'What he breaks, he breaks twice. The first slam leaves itself behind: his own fist, in violet, hanging over the place. When he closes his hand it lands again, exactly there, and harder. Remember where the first one landed.',
    beats: [[0, 'The arm goes up. The ground under it fills.'], [40, 'The first one lands.'], [48, 'It stays: his fist, stopped, and the air it broke on the way down.'], [90, 'He holds his hand out. The mark fills again.'], [104, 'He closes it. The same blow, in the same place.']],
    build: ['First slam: 26 ticks of tell, radius 2.7, 14 damage. The second: always in the same place, 14 ticks of tell, 18 damage and a knockdown.', 'He can leave three of these hanging before he closes his hand, and one close lands them all.', 'Break the Space-Time blade and he still slams, but nothing stays behind.'],
    draw(c, t) {
      const pos = [-1.6, 0, 0], lit = { time: smooth(2, 12, t) * (1 - smooth(110, 124, t)) }, p = act(t, [...slam(10, SLAM.at), ...closes(90)].slice(0), {});
      const h = G.put(pos, 0, { ...alive(p, t), lit }), at = spot(pos, 0, SLAM.at); G.draw(c, h); blaze(c, h, 'time', lit.time, t); shade(c, [pos[0] + 0.3, 0, 0], 2);
      warn(c, at, SLAM.r, clamp((t - 12) / 28, 0, 1), V, smooth(40, 44, t)); warn(c, at, SLAM.r, clamp((t - 90) / 14, 0, 1), V, smooth(104, 108, t));
      crater(c, at, SLAM.r * 0.8, 0.55 * smooth(39.5, 41, t) + 0.65 * smooth(103.5, 105, t), 4); if (t >= SLAM.second) crater(c, at, SLAM.r * 1.25, 0.8 * smooth(103.5, 106, t), 14);
      burst(c, at, SLAM.first, t, 18, 21); dust(c, at, SLAM.first, t, 2.2); flash(c, at, SLAM.first, t, V, 1);
      const from = h.at('upper'), fall = ease.in(clamp((t - 101) / 3, 0, 1));
      if (t > 41 && t < 104) waits(c, h, at, smooth(41, 47, t), 31, [at[0] - 2.2, 4.6, at[2] + 1.6], fall);
      burst(c, at, SLAM.second, t, 30, 51, STONE, 0.42, 0.26); dust(c, at, SLAM.second, t, 3.2, 0.5); flash(c, at, SLAM.second, t, V, 1.7);
      if (t >= 104 && t < 116) for (let i = 0; i < 7; i++) { const a = i * TAU / 7, d = 0.8 + (t - 104) * 0.34; pane(c, [at[0] + Math.cos(a) * d, 0.5 + 0.1 * (t - 104), at[2] + Math.sin(a) * d], [Math.cos(a), 0.4, Math.sin(a)], 0.8, 70 + i, 0.8 * (1 - (t - 104) / 12), 0.2); }
      const stay = this.opt.who === 'stay', path = stay ? [[0, [3.6, 0, 0.6]], [22, [3.6, 0, 0.6]], [36, [6.9, 0, -2.4], 'out'], [58, [6.9, 0, -2.4]], [84, [4.2, 0, 0.4]], [104, [4.2, 0, 0.4]], [122, [9.4, 0, 2.2], 'out']] : [[0, [3.6, 0, 0.6]], [22, [3.6, 0, 0.6]], [36, [6.9, 0, -2.4], 'out'], [66, [6.6, 0, -2.6]], [100, [5.6, 0, -4.6]]];
      const r = runner(t, path, { yaw: Math.PI }), hit = stay && t >= 104; if (hit) { r[0] = add(r[0], [0, Math.max(0, 1.6 * Math.sin(clamp((t - 104) / 18, 0, 1) * Math.PI)), 0]); r[1] = Math.PI; r[2] = { tumble: 1.45 * smooth(104, 120, t), raiseR: 1.6, raiseL: 1.2, legR: 0.4, hurt: 1 - smooth(110, 120, t) }; if (t > 120) r[0][1] = 0.2; } else if (t > 40 && t < 66) r[1] = Math.PI;
      person(c, 'shift', r, hit ? {} : t > 66 && !stay ? { raiseR: 1.2 } : {});
    },
  }));

  // ---- the sweep
  scenes.push(scene({
    id: 'sweep', name: 'The long sweep', kind: 'The same rule, sideways', length: 150,
    cam: { target: [1.6, 1.4, 0], yaw: Math.PI + 0.35, pitch: 0.42, dist: 14 },
    about: 'He drags the whole arm round in front of him at the height of your chest. The cut stays in the air, a wall of broken violet you can walk round but not through. When he closes his hand it sweeps again, from the other end.',
    beats: [[0, 'He turns away and the arm goes wide.'], [28, 'It comes round, low.'], [38, 'The sweep stays where it was, standing in the air.'], [84, 'It goes again, back the way it came.']],
    build: ['A half ring, 3 to 6 blocks out, 22 ticks of tell. Jump it, go under it with a slide, or be inside 3 blocks of him.', 'The wall it leaves blocks nobody, but walking through it hurts (3 a hit). The way back takes 6 ticks, so stand at the far end and it reaches you last.'],
    draw(c, t) {
      const pos = [-2, 0, 0], R0 = 4.7, a0 = 1.5, a1 = -1.35, k = ease.soft(clamp((t - 27) / 8, 0, 1)), ang = t < 27 ? a0 + 0.35 * smooth(4, 22, t) : a0 + 0.35 + (a1 - a0 - 0.35) * k, back = clamp((t - 84) / 7, 0, 1);
      const hw = a => [pos[0] + Math.cos(a) * 3.9, 0, pos[2] + Math.sin(a) * 3.9], on = smooth(2, 18, t) * (1 - smooth(42, 62, t)), hp = hw(ang);
      const own = G.own(pos, 0, [hp[0], 1.25, hp[2]]), p = act(t, [[0, {}], [22, { twist: -0.75, chest: [0.34, -0.25, 0.05], curl: 0.5, head: [-0.5, 0.75, 0.1], footR: [-14, 0, -4], glow: 1.4 }], [27, {}], [35, { twist: 0.7, chest: [0.5, 0.3, 0], waist: [0.4, 0, 0], head: [-0.6, -0.5, 0.1], scarf: [0, 0.9], footR: [-12, 0, 8] }, 'soft'], [42, {}], [62, { twist: 0, chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], curl: 0, scarf: [0, 0], footR: [-10, 0, 7], glow: 1 }], ...closes(70)]);
      p.hand = lerp(p.hand, own, on); p.pole = lerp(p.pole, [-0.6, 0.8, -0.4], on);
      const h = G.put(pos, 0, { ...alive(p, t), lit: { time: smooth(2, 12, t) * (1 - smooth(92, 104, t)) } }); G.draw(c, h); blaze(c, h, 'time', h.pose.lit.time, t); shade(c, pos, 2); shade(c, h.at('hand'), 1.5);
      // where it will go
      const sector = (fill, col, al) => { if (al <= 0) return; const n = 26; for (let i = 0; i < n; i++) { const q0 = a0 + 0.1 + (a1 - a0 - 0.2) * i / n, q1 = a0 + 0.1 + (a1 - a0 - 0.2) * (i + 1) / n, lit = i / n <= fill, P = (a, r) => [pos[0] + Math.cos(a) * r, 0.06, pos[2] + Math.sin(a) * r]; if (c.soft()) c.quad(P(q0, 3), P(q0, 6), P(q1, 6), P(q1, 3), lit ? col : mixc(col, [0, 0, 0], 0.5), al * (lit ? 0.6 : 0.34), al * (lit ? 0.6 : 0.34), al * (lit ? 0.6 : 0.34), al * (lit ? 0.6 : 0.34)); } if (c.glow()) for (const r of [3, 6]) c.ring([pos[0], 0.07, pos[2]], UP, r, 0.07, 0, TAU, col, 0); };
      sector(clamp((t - 4) / 24, 0, 1), V, smooth(2, 6, t) * (1 - smooth(34, 38, t)));
      // the wall it leaves
      const N = 13; for (let i = 0; i < N; i++) {
        const q = i / (N - 1), born = 27 + 8 * q, a = a0 + 0.2 + (a1 - a0 - 0.3) * q, gone = back > 1 - q ? 1 : 0, al = smooth(born, born + 4, t) * (1 - gone);
        const at = [pos[0] + Math.cos(a) * R0, 1.15 + 0.12 * Math.sin(i * 2.4), pos[2] + Math.sin(a) * R0]; pane(c, at, [Math.cos(a), 0.12 * Math.sin(i), Math.sin(a)], 1.25, 200 + i, al, 0.06 + 0.03 * Math.sin(t * 0.2 + i));
      }
      if (t > 84 && t < 93) { const a = a1 + (a0 - a1) * back, at = [pos[0] + Math.cos(a) * R0, 0.9, pos[2] + Math.sin(a) * R0]; fist(c, h, add(at, [0, 0.6, 0]), 0.9); if (c.glow()) c.glowAt(at, 3, V, 0.6); }
      for (let i = 0; i < 6; i++) { const a = a0 + (a1 - a0) * (i + 0.5) / 6, at = [pos[0] + Math.cos(a) * R0, 0, pos[2] + Math.sin(a) * R0]; burst(c, at, 28 + i * 1.3, t, 4, 90 + i, STONE, 0.16, 0.13); burst(c, at, 90 - i * 1.1, t, 6, 110 + i, STONE, 0.24, 0.17); }
      const jump = clamp((t - 27) / 12, 0, 1), j2 = clamp((t - 83) / 12, 0, 1), y = 1.9 * Math.sin(jump * Math.PI) + 1.9 * Math.sin(j2 * Math.PI);
      person(c, 'shift', [[2.7, y, 0.6], Math.PI, y > 0.05 ? { legR: 1.1, legL: 0.5, raiseR: 1.9, raiseL: 1.7, lean: 0.2 } : { headPitch: -0.3 }]);
      const s = runner(t, [[0, [3.6, 0, 3.6]], [8, [3.6, 0, 3.6]], [26, [-0.3, 0, 1.5], 'out'], [62, [-0.3, 0, 1.5]]], { face: undefined }); if (t > 26) s[1] = Math.PI; person(c, 'walker', s, t > 40 && t < 84 ? { raiseR: 1.5 + 0.6 * Math.sin(t * 0.6), lean: 0.15 } : {});
    },
  }));


  // ---- Telekinesis: the yard over your head
  const AMBER = G.LIT.lift, SLABS = [[3.2, 1.4], [5.6, -1.2], [2.6, -3.2], [6.4, 2.6], [4.4, 4.6], [7.8, -3.4], [1.4, 4.2], [8.6, 0.6]];
  /** A piece of the yard: concrete on top, earth hanging off it. k: how hard he has hold of it. */
  const slab = (c, at, size, turn, tip, k, seed) => {
    const M = K.mm(K.rotY(turn), K.mm(K.rotX(tip), K.rotZ(tip * 0.7)));
    if (c.solid()) {
      c.boxM(at, [size, 0.26, size * 0.94], M, mul(STONE, 1.02), 1);
      for (let i = 0; i < 5; i++) c.boxM(add(at, K.mv(M, [(hash(seed, i) - 0.5) * size * 1.3, -0.36 - 0.12 * hash(seed, i + 9), (hash(seed, i + 20) - 0.5) * size * 1.3])), [size * 0.34, 0.24, size * 0.3], M, mul(EARTH, 0.8 + 0.4 * hash(seed, i + 30)), 1);
    }
    if (k > 0) { const under = add(at, K.mv(M, [0, -0.62, 0])); if (c.glow()) c.disc(under, K.mv(M, [0, 1, 0]), size * 1.35, AMBER, 0.75 * k, 0); if (c.soft()) c.disc(add(under, [0, -0.02, 0]), K.mv(M, [0, 1, 0]), size * 1.1, AMBER, 0.55 * k, 0.1 * k); }
  };
  const hole = (c, at, size, seed) => { if (!c.solid()) return; c.box([at[0], 0.012, at[2]], size, 0.012, size * 0.94, 0, 0, 0, mul(EARTH, 0.55), 1); for (let i = 0; i < 9; i++) { const a = i * TAU / 9; c.box([at[0] + Math.cos(a) * size, 0.03, at[2] + Math.sin(a) * size], 0.2, 0.07, 0.16, a, 0, 0.2, mul(EARTH, 0.8 + 0.4 * hash(seed, i)), 1); } };
  scenes.push(scene({
    id: 'lift', name: 'The yard over your head', kind: 'Telekinesis · amber blade', length: 196,
    cam: { target: [2.6, 2.6, 0.2], yaw: Math.PI + 0.72, pitch: 0.17, dist: 14.5 },
    options: [{ key: 'you', label: 'You', values: [['dodge', 'Stay out of the shadows'], ['hit', 'Hit him while he lifts']], start: 0 }],
    about: 'He pushes his fingers into the ground and lifts, and the yard comes up with them. It hangs over you in pieces, and each piece has a shadow. The shadows follow you until one goes amber. That one is coming down.',
    beats: [[0, 'His fingers go in.'], [18, 'The yard comes up.'], [48, 'It hangs there, and the shadows follow you.'], [66, 'One goes amber and stops. It drops.'], [80, 'And the next, and the next.']],
    beatsFor(o) { return o.you === 'hit' ? [[0, 'His fingers go in.'], [18, 'The yard comes up.'], [48, 'Somebody heavy gets to him first.'], [62, 'One hard hit on the arm and he loses his grip on all of it.'], [68, 'It comes down where it was, and one piece on him.'], [84, 'He is open.']] : this.beats; },
    build: ['8 pieces. A shadow stops 12 ticks before its piece lands (radius 1.6, 12 damage), one every 13 ticks.', 'While he holds them up he can’t do anything else. 40 damage in that time, or one Heavyweight blow, drops the lot and staggers him for 3 seconds.', 'Real pieces of floor, turned and dropped, not blocks that become entities: the holes close again after the fight.'],
    draw(c, t) {
      const hit = this.opt.you === 'hit', stop = 62, pos = [-3, 0, 0], loose = hit && t >= stop;
      const p = act(t, [[0, {}], [12, { hand: [-30, 15, 52], chest: [0.72, 0, 0], waist: [0.52, 0, 0], head: [-0.95, 0, 0.1], lift: -3, curl: -0.25 }], [18, { hand: [-30, 11, 52], curl: 0.35 }, 'in'], [40, { hand: [-36, 76, 40], grip: [-0.5, 0, 0], chest: [0.2, 0.05, 0], waist: [0.12, 0, 0], head: [-0.15, 0, 0.1], lift: 0, curl: 0.5, pole: [-0.95, -0.2, -0.4], glow: 1.4 }, 'soft'],
        ...(hit ? [[62, {}], [67, { hand: [-54, 40, 10], chest: [0.3, -0.35, 0.3], waist: [0.2, 0, 0.14], head: [-0.4, 0.5, 0.5], curl: -0.2, side: 5, scarf: [0.2, 0.9] }, 'out'], [84, { hand: [-40, 20, 40], chest: [0.8, 0, 0.1], waist: [0.6, 0, 0], head: [-0.8, 0, 0.3], lift: -5, side: 3, curl: 0.2, glow: 0.35 }], [150, {}], [176, { hand: [-34, 23, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 0, side: 0, grip: [0, 0, 0], curl: 0, glow: 1 }]]
          : [[60, {}], ...[0, 1, 2, 3, 4, 5, 6, 7].flatMap(i => [[72 + i * 13, { hand: [-36, 80, 38] }], [77 + i * 13, { hand: [-36, 62, 44] }, 'in']]), [186, { hand: [-34, 23, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], grip: [0, 0, 0], curl: 0, glow: 1 }]])]);
      const lit = loose ? 0.7 * (1 - smooth(62, 76, t)) * (0.5 + 0.5 * Math.sin(t * 2.7)) : smooth(0, 12, t) * (1 - smooth(168, 180, t)), h = G.put(pos, 0, { ...alive(p, t), lit: { lift: lit }, hurt: loose ? 1 - smooth(62, 74, t) : 0 });
      G.draw(c, h); blaze(c, h, 'lift', lit, t); shade(c, pos, 2);
      const you = hit ? runner(t, [[0, [5.4, 0, 0.6]], [40, [5.4, 0, 0.6]], [60, [-0.8, 0, 1.9], 'in'], [70, [-0.4, 0, 2.2]], [96, [0.4, 0, 2.6]]], { yaw: Math.PI }) : runner(t, [[0, [4.8, 0, 0.6]], [50, [4.8, 0, 0.6]], [72, [3, 0, -1.6]], [84, [5, 0, -0.4]], [98, [3.4, 0, 1.6]], [112, [6, 0, 1.2]], [126, [4.2, 0, -1.2]], [140, [6.6, 0, -1.8]], [156, [4.6, 0, 1]], [172, [7, 0, 1.6]]], { yaw: Math.PI });
      SLABS.forEach(([x, z], i) => {
        const from = [pos[0] + 3 + x, 0, z], up = ease.out(clamp((t - 18 - i * 1.6) / 22, 0, 1)), when = hit ? 1e9 : 77 + i * 13, chase = hit ? 0 : smooth(44, 60, t) * 0.75;
        const you2 = keysAt(Math.min(t, when - 12)), over = lerp(from, [you2[0] + (hash(4, i) - 0.5) * 2.4, 0, you2[2] + (hash(6, i) - 0.5) * 2.4], when - t < 60 ? chase * smooth(when - 60, when - 14, Math.min(t, when - 12)) : 0);
        const high = 5 + 1.5 * hash(9, i) + 0.12 * Math.sin(t * 0.13 + i), size = 0.95 + 0.35 * hash(2, i);
        const drop = hit ? clamp((t - stop - 2 - i * 0.6) / 6, 0, 1) : clamp((t - when + 5) / 5, 0, 1), land = i === 2 && hit ? [pos[0] + 0.1, 0, pos[2] - 0.5] : over, y = up * high * (1 - ease.in(drop) * 1) + (hit && i === 2 ? 3.7 * drop * (1 - smooth(72, 80, t)) : 0), place = hit ? lerp(over, land, drop) : over, gone = drop >= 1;
        if (up > 0) hole(c, from, size, i);
        if (up > 0 && (!gone || t < (hit ? stop + 60 : when + 30))) {
          const rest = gone ? 1 : 0; slab(c, [place[0], Math.max(0.2, y), place[2]], size, 0.3 * i + (t - 18) * 0.012 * (1 - rest), (0.16 * Math.sin(t * 0.06 + i * 2)) * (1 - rest) + 0.12 * rest, lit * (1 - drop) * up, i);
        }
        if (up > 0.2 && drop < 1) { const amber = !hit && t > when - 12; shade(c, place, size * 1.35, 0.5 * up); if (amber) warn(c, place, 1.6, clamp((t - when + 12) / 12, 0, 1), AMBER); }
        const at = hit ? stop + 8 + i * 0.6 : when; if (!(hit && i === 2)) { burst(c, place, at, t, 9, 40 + i, STONE, 0.24, 0.17); dust(c, place, at, t, 1.3, 0.4); }
      });
      function keysAt(q) { return hit ? [5.4, 0, 0.6] : keys(q, [[0, [4.8, 0, 0.6]], [50, [4.8, 0, 0.6]], [72, [3, 0, -1.6]], [84, [5, 0, -0.4]], [98, [3.4, 0, 1.6]], [112, [6, 0, 1.2]], [126, [4.2, 0, -1.2]], [140, [6.6, 0, -1.8]], [156, [4.6, 0, 1]], [172, [7, 0, 1.6]]]); }
      if (hit && t > 56 && t < 74) { you[2] = { ...you[2], raiseR: 1.6, raiseL: -0.4, lean: 0.35, legR: 0.6, legL: -0.5 }; } person(c, hit ? 'heavy' : 'shift', you, t < 48 && t > 20 ? { headPitch: -0.6 } : {});
      if (hit) { flash(c, h.at('fore', [0, -14, 6]), stop, t, AMBER, 1.2); const w = runner(t, [[0, [4.6, 0, -2.6]], [84, [4.6, 0, -2.6]], [104, [-0.2, 0, -1.2]]], { yaw: Math.PI }); person(c, 'walker', w, t > 104 ? { raiseR: 1.4 + 0.8 * Math.sin(t * 0.7), lean: 0.2 } : {}); }
    },
  }));

  // ---- Telekinesis: pulling a mast's light down
  scenes.push(scene({
    id: 'ribbon', name: 'He pulls down the light', kind: 'Telekinesis · the masts', length: 170,
    cam: { target: [0.5, 4.2, 0], yaw: Math.PI + 1.05, pitch: 0.06, dist: 19 },
    about: "Three masts send three ribbons of green light over the yard to the big mirror. He thinks they're what is holding Lily up there. So he reaches up, takes hold of one without touching it, and drags it down into his fist. While he has it, that mast isn't pushing.",
    beats: [[0, 'The ribbon runs over the yard to the tower.'], [24, 'He reaches for it.'], [44, 'It bends down to his hand, and past him it goes out.'], [104, 'A hit on the wrist, and it springs back up.']],
    build: ['He goes for a ribbon every 40 seconds or so in parts one and two. It takes him 3 seconds to get it down, and he holds on until 60 damage makes him let go.', 'While he holds it he turns his back on you. It is a window, and it costs the shield something: the two halves of the night meet here.'],
    draw(c, t) {
      const pos = [0, 0, 0], held = smooth(28, 48, t) * (1 - ease.out(clamp((t - 104) / 9, 0, 1))), p = act(t, [[0, { twist: 0.2 }], [26, { hand: [-20, 118, 18], grip: [-2.2, 0, 0], curl: -0.3, chest: [0, 0, -0.1], waist: [-0.02, 0, 0], head: [0.35, 0, 0], pole: [-0.95, -0.2, -0.5], glow: 1.3 }], [48, { hand: [-26, 70, 40], curl: 0.9, grip: [-1.2, 0, 0], chest: [0.4, 0, 0], waist: [0.36, 0, 0], head: [0.1, 0, 0], lift: -3 }], [104, {}], [109, { hand: [-52, 60, 6], curl: -0.2, chest: [0.24, -0.3, 0.24], head: [-0.3, 0.6, 0.4] }, 'out'], [136, { hand: [-34, 23, 34], grip: [0, 0, 0], curl: 0, chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 0, pole: [-0.75, 0.55, -0.5], glow: 1 }]]);
      if (t > 48 && t < 104) p.hand = add(p.hand, [Math.sin(t * 1.7) * 0.8, 2 * Math.sin(t * 0.4), Math.sin(t * 1.3) * 0.8]);
      const lit = smooth(10, 26, t) * (1 - smooth(104, 116, t)), h = G.put(pos, 0, { ...alive(p, t), lit: { lift: lit }, hurt: t > 104 ? 1 - smooth(104, 116, t) : 0 }); G.draw(c, h); blaze(c, h, 'lift', lit, t); shade(c, pos, 2);
      const from = [18, 9, 12], to = [-19, 12.6, -13], mid = h.at('hand', [0, -6, 4]), n = 40, pts = [], w = [], a = [], spring = t > 104 ? 1.6 * Math.sin((t - 104) * 0.5) * Math.exp(-(t - 104) * 0.05) : 0;
      for (let i = 0; i <= n; i++) {
        const q = i / n, base = add(lerp(from, to, q), [0, -1.6 * Math.sin(q * Math.PI) + 0.25 * Math.sin(q * 14 - t * 0.12), 0.5 * Math.sin(q * 9 + t * 0.07)]), near = Math.exp(-(((q - 0.49) / 0.16) ** 2));
        pts.push(add(lerp(base, mid, near * held), [0, spring * near, 0])); w.push(0.75 - 0.5 * near * held); a.push((q > 0.5 ? 1 - 0.86 * held : 1) * smooth(0, 0.06, q) * (1 - smooth(0.96, 1, q)));
      }
      if (c.soft()) c.ribbonW(pts, w.map(x => x * 1.25), mixc(GREEN, [0, 0.12, 0.14], 0.4), a.map(x => x * 0.55));
      if (c.glow()) { c.ribbonW(pts, w, GREEN, a.map((x, i) => x * (0.42 + 0.1 * Math.sin(i * 0.9 - t * 0.5)))); c.ribbonW(pts.map(q => add(q, [0, 0.25, 0])), w.map(x => x * 0.35), rgb(0xc8ffe6), a.map(x => x * 0.4)); c.glowAt(mid, 2.2, AMBER, 0.55 * held); c.glowAt(to, 2.4, GREEN, 0.5 * (1 - 0.86 * held)); }
      if (c.solid()) { c.box([18, 4.4, 12], 0.22, 4.4, 0.22, 0, 0, 0, [0.4, 0.42, 0.45], 1); c.box([18, 9, 12], 1.1, 0.1, 1.1, 0.7, 0.5, 0, [0.55, 0.57, 0.6], 1); }
      const s = runner(t, [[0, [4, 0, -4]], [78, [4, 0, -4]], [100, [0.9, 0, 0.9], 'in'], [106, [0.9, 1.7, 1.1]], [122, [4, 0, 3.4], 'out']], { yaw: Math.PI }); person(c, 'walker', s, t > 94 && t < 112 ? { raiseR: 2.4 - 1.8 * smooth(100, 105, t), lean: 0.2 } : {}); flash(c, h.at('hand'), 104, t, GREEN, 1);
      person(c, 'shift', [[5.6, 0, 1.4], Math.PI - 0.3, { headPitch: -0.5 }]);
    },
  }));

  // ---- Electrokinesis: blades in the ground
  const BLUE = G.LIT.volt, STAND = [[3.9, 4.2], [8.3, 2.4], [7.8, -3.4], [3.2, -4.2]];
  /** Current between two blades, as a standing sheet of it. */
  const sheet = (c, a, b, tall, k, t, seed) => {
    if (k <= 0) return; const n = 14, up = i => tall * (0.55 + 0.45 * hash(seed + Math.floor(t * 0.7), i)) * k;
    for (let i = 0; i < n; i++) {
      const wob = j => mul(norm(cross(sub(b, a), UP)), 0.34 * (hash(seed + Math.floor(t * 0.7) + 7, j) - 0.5) * Math.sin(j / n * Math.PI)), p = add(lerp(a, b, i / n), wob(i)), q = add(lerp(a, b, (i + 1) / n), wob(i + 1)), P = add(p, [0, up(i), 0]), Q = add(q, [0, up(i + 1), 0]);
      if (c.soft()) c.quad(p, q, Q, P, rgb(0x2a56d8), 0.72 * k, 0.72 * k, 0.25 * k, 0.25 * k);
      if (c.glow()) { c.quad(p, q, Q, P, BLUE, 0.85 * k, 0.85 * k, 0.05, 0.05); c.quad(add(p, [0, up(i) * 0.86, 0]), add(q, [0, up(i + 1) * 0.86, 0]), Q, P, WHITE, 0.7 * k, 0.7 * k, 0.1, 0.1); }
    }
  };
  scenes.push(scene({
    id: 'volt', name: 'Blades in the ground', kind: 'Electrokinesis · blue blade', length: 170,
    cam: { target: [3.2, 1.6, 0], yaw: Math.PI + 0.62, pitch: 0.33, dist: 15 },
    options: [{ key: 'you', label: 'You', values: [['out', 'Get out from between them'], ['kick', 'Knock one down']], start: 0 }],
    about: 'He shakes his arm and four blades fly out of it and stick in the ground round you. They hum. Nothing happens until he puts his palm down, and then everything between them goes at once.',
    beats: [[0, 'The arm goes back.'], [20, 'Four blades, one after another.'], [44, 'They stand there and hum. The floor between them fills.'], [92, 'His palm goes down. The circuit closes.'], [112, 'The blades burn out and fall over.']],
    beatsFor(o) { return o.you === 'kick' ? [[0, 'The arm goes back.'], [20, 'Four blades, one after another.'], [44, 'They stand there and hum.'], [74, 'You knock one down. The circuit has a gap in it.'], [92, 'His palm goes down, and it has nowhere to go but back.'], [98, 'It goes off in his own arm.']] : this.beats; },
    build: ['Four blades on a ring of 4 to 5 blocks, 48 ticks from the first to the circuit. 16 damage to anyone on the ground between them, and a short stun.', 'One hit of any kind knocks a blade over. With one down there is no circuit: it goes back up his arm and holds him for 3 seconds.', 'Drawn as standing sheets of current, white at the top edge. No thin bolts.'],
    draw(c, t) {
      const kick = this.opt.you === 'kick', pos = [-2.4, 0, 0], close = 92, p = act(t, [[0, {}], [16, { twist: -0.6, hand: [-66, 52, -18], chest: [0.2, -0.2, 0], curl: 0.7, head: [-0.5, 0.6, 0.1], pole: [-0.8, 0.7, -0.6], footR: [-14, 0, -4], glow: 1.3 }], [22, { twist: 0.45, hand: [-10, 70, 62], chest: [0.5, 0.2, 0], waist: [0.42, 0, 0], curl: -0.2, head: [-0.6, -0.4, 0.1], scarf: [0.1, 0.8] }, 'in'], [34, { twist: 0.55 }], [56, { twist: 0, hand: [-34, 34, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], scarf: [0, 0], footR: [-10, 0, 7], head: [-0.62, -0.12, 0.16] }], [82, { hand: [-30, 78, 34], grip: [-0.3, 0, 0], curl: -0.35, chest: [0.12, 0, 0], waist: [0.05, 0, 0], head: [-0.3, 0, 0.1], pole: [-0.95, -0.2, -0.4], glow: 1.5 }], [92, { hand: [-28, 11, 52], grip: [0, 0, 0], chest: [0.78, 0, 0], waist: [0.56, 0, 0], head: [-1, 0, 0.1], lift: -4, pole: [-0.75, 0.75, -0.4] }, 'hit'],
        ...(kick ? [[96, {}], [100, { hand: [-60, 60, 4], chest: [0.1, -0.3, 0.3], waist: [0, 0, 0.1], head: [0.1, 0.5, 0.5], curl: -0.4, lift: 0 }, 'out'], [120, { hand: [-44, 24, 34], chest: [0.8, 0, 0.12], waist: [0.6, 0, 0], head: [-0.8, 0, 0.3], lift: -5, curl: 0.2, glow: 0.3 }]] : [[112, {}], [138, { hand: [-34, 23, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 0, curl: 0, pole: [-0.75, 0.55, -0.5], glow: 1 }]])]);
      if (kick && t > 96 && t < 124) p.hand = add(p.hand, [Math.sin(t * 3.1) * 2.2, Math.cos(t * 3.7) * 2, Math.sin(t * 2.3) * 2.2]);
      const lit = smooth(2, 14, t) * (1 - smooth(kick ? 124 : 104, kick ? 134 : 116, t)), h = G.put(pos, 0, { ...alive(p, t), lit: { volt: lit }, hurt: kick && t > 96 ? 0.7 * (1 - smooth(96, 126, t)) : 0 }); G.draw(c, h); blaze(c, h, 'volt', lit, t); shade(c, pos, 2);
      const src = h.at('fore', [0, -20, 8]), foot = STAND.map(([x, z]) => [pos[0] + 2.4 + x, 0, z]), live = t >= close && t < close + 20 && !kick, on = live ? 1 - smooth(close + 10, close + 20, t) : 0, hum = smooth(44, 50, t) * (1 - smooth(close, close + 2, t));
      const fill = clamp((t - 46) / 46, 0, 1);
      // the floor between them
      const mid = mul(foot.reduce(add), 0.25), open = kick ? 1 - smooth(74, 80, t) : 1;
      for (let i = 0; i < 4; i++) { const a = foot[i], b = foot[(i + 1) % 4], y = [0, 0.05, 0], A = add(a, y), B = add(b, y), M = add(mid, y), al = hum * open; if (c.soft()) { c.tri(M, A, B, rgb(0x1a2f8a), 0.4 * al, 0.4 * al, 0.4 * al); const f = q => lerp(M, q, fill); c.tri(M, f(A), f(B), BLUE, 0.5 * al, 0.6 * al, 0.6 * al); } if (c.glow()) { c.line(A, B, 0.1, BLUE, 0.7 * al, 0.7 * al); if (on > 0) c.tri(M, A, B, BLUE, 0.2 * on, 0.5 * on, 0.5 * on); } sheet(c, a, b, 2.7, on, t, i * 11); }
      foot.forEach((f, i) => {
        const t0 = 20 + i * 5, k = clamp((t - t0) / 7, 0, 1), down = kick && i === 2 ? ease.out(clamp((t - 74) / 9, 0, 1)) : t > 112 && !kick ? ease.in(clamp((t - 112 - i * 2) / 12, 0, 1)) : kick ? ease.in(clamp((t - 116 - i * 2) / 12, 0, 1)) : 0; if (t < t0) return;
        const arc = add(lerp(src, f, k), [0, 2.4 * Math.sin(k * Math.PI), 0]), lean = [0.18 * Math.cos(i * 2), 1, 0.18 * Math.sin(i * 2)], dir = k < 1 ? norm(sub(add(f, [0, -1, 0]), arc)) : norm(lerp(lean, [Math.cos(i + 0.6), 0.05, Math.sin(i + 0.6)], down)), glow = k < 1 ? 0.7 : down > 0.5 ? 0 : 0.35 + 0.25 * Math.sin(t * 0.8 + i) * hum + on;
        G.blade(c, 'volt', k < 1 ? arc : add(f, [0, -0.35 + 0.42 * down, 0]), k < 1 ? mul(dir, -1) : dir, glow, i + (k < 1 ? t : 0), 1.5); if (c.glow() && down < 0.5) c.glowAt(add(k < 1 ? arc : f, [0, k < 1 ? 0 : 1.2, 0]), 1.3, BLUE, 0.35 * glow + 0.6 * on); burst(c, f, t0 + 7, t, 7, 60 + i, STONE, 0.14, 0.12); if (k >= 1) crater(c, f, 0.55, 0.5, 60 + i);
      });
      if (kick && t >= 94 && t < 126) for (let i = 0; i < 6; i++) { const q = i / 6, a = h.at('hand', [8 * Math.sin(i * 2), 0, 8]), b = h.at('fore', [10 * Math.cos(i * 1.7), -30 * q, 10 * Math.sin(i * 1.3)]); sheet(c, b, h.at(i % 2 ? 'upper' : 'hand', [6 * Math.sin(t + i), -8, 9]), 0.9, 0.85 * (1 - smooth(112, 126, t)), t, 300 + i * 13); if (c.glow() && i === 0) c.glowAt(a, 2.2, BLUE, 0.6 * (1 - smooth(112, 126, t))); }
      const out = runner(t, kick ? [[0, [4.4, 0, 0.2]], [48, [4.4, 0, 0.2]], [70, [6.9, 0, -2.6], 'in'], [92, [7.4, 0, -2.2]], [104, [6.6, 0, -1]], [122, [0.6, 0, 1.2]]] : [[0, [4.4, 0, 0.2]], [50, [4.4, 0, 0.2]], [84, [10.6, 0, -0.6], 'soft']], { yaw: Math.PI });
      person(c, 'shift', out, kick && t > 70 && t < 82 ? { legR: 1.5 * Math.sin(clamp((t - 70) / 8, 0, 1) * Math.PI), lean: -0.2, raiseR: -0.6, raiseL: 1.1 } : kick && t > 122 ? { raiseR: 1.4 + 0.8 * Math.sin(t * 0.7) } : {}); if (t > 84 && !kick) { /* safe */ }
    },
  }));

  // ---- Cryokinesis: the stairs
  const COLD = G.LIT.cold, stairY = x => Math.max(0, Math.floor((x + 1) / 0.9)) * 0.45;
  scenes.push(scene({
    id: 'cold', name: 'The stairs freeze', kind: 'Cryokinesis · white blade', length: 170,
    near: 0.96,
    stage: c => {
      for (let i = 0; i < 5; i++) { const x = -5.6 + i * 4.4, y = Math.max(0, x / 2) + 2.3; if (c.glow()) { c.glowAt([x, y, 4.8], 0.5, [1, 0.9, 0.7], 0.95); c.glowAt([x, y, 4.7], 2.6, GOLD, 0.5); c.disc([x, y, 5.04], [0, 0, -1], 3.6, GOLD, 0.34, 0); } }
      if (!c.solid()) return; for (let i = -9; i < 17; i++) for (let j = 0; j < 4; j++) { const y = Math.max(0, i) * 0.45, x = -1 + (i - 0.5) * 0.9; c.box([x, y - 0.6, -3 + j * 2], 0.445, 0.6, 0.98, 0, 0, 0, mul([0.7, 0.64, 0.58], 0.82 + 0.2 * hash(i * 7 + 3, j)), 1); }
      for (let i = 0; i < 13; i++) for (let j = 0; j < 11; j++) c.box([-12 + i * 2.7, 0.9 + j * 1.2, 5.6], 1.33, 0.58, 0.5, 0, 0, 0, mul([0.62, 0.55, 0.5], 0.8 + 0.3 * hash(i * 5 + 9, j)), 1);
      for (let i = 0; i < 5; i++) { const x = -5.6 + i * 4.4; c.box([x, Math.max(0, x / 2) + 1.95, 4.85], 0.09, 0.3, 0.09, 0, 0, 0, rgb(0x6a4a22), 1); }
    },
    cam: { target: [4.2, 3.5, 0.6], yaw: 1.9, pitch: 0.36, dist: 15 },
    options: [{ key: 'you', label: 'You', values: [['climb', 'Keep climbing'], ['break', 'Break it']], start: 0 }],
    about: "Inside the tower. He lays his hand flat on the bottom step and the cold goes up the stairs after you, one step at a time, a little faster than a walk. Where it has been, the steps are ice and it stands up in spikes.",
    beats: [[0, 'His palm goes down on the first step.'], [22, 'The cold starts up the stairs.'], [70, 'Spikes come up behind it.'], [120, 'Stop on a landing and it stops below you.']],
    beatsFor(o) { return o.you === 'break' ? [[0, 'His palm goes down on the first step.'], [22, 'The cold starts up the stairs.'], [76, 'Somebody heavy turns round and stamps.'], [80, 'It breaks, all the way back down to his hand.'], [100, 'He is stuck to the step. The way down is open.']] : this.beats; },
    build: ['It climbs a step every 6 ticks: a walk is too slow, a jog is enough. Caught: 3 seconds held by the feet, 6 damage, and the spikes after that.', 'Anything heavy or hot breaks it: Heavyweight, Sunborn, and Overgrowth’s roots hold a landing against it. It breaks back down to him and freezes his own hand to the stairs.', 'Real frost creeping over the real steps (the way Cryokinesis at 2.0 would), not a white cloud.'],
    draw(c, t) {
      const brk = this.opt.you === 'break', pos = [-3.4, 0, -0.6], snap = 78, back = brk ? clamp((t - snap) / 14, 0, 1) : 0, top = 13, front = Math.min(top, (t - 20) / 6), at = i => -1 + (i - 0.5) * 0.9;
      const p = act(t, [[0, {}], [12, { hand: [-26, 62, 34], grip: [-0.3, 0, 0], chest: [0.2, 0, 0], waist: [0.16, 0, 0], curl: -0.35, pole: [-0.95, -0.2, -0.4], glow: 1.3 }], [20, { hand: [-20, 11, 48], grip: [0, 0, 0], chest: [0.8, 0, 0], waist: [0.6, 0, 0], head: [-1.1, 0, 0.1], lift: -4, pole: [-0.75, 0.75, -0.4] }, 'in'], ...(brk ? [[92, {}], [97, { chest: [0.5, -0.2, 0.1], waist: [0.3, 0, 0], head: [-0.5, 0.3, 0.3] }, 'out'], [110, { chest: [0.7, 0.1, 0] }], [122, { chest: [0.46, -0.2, 0.14] }], [134, { chest: [0.74, 0.1, 0] }], [148, { chest: [0.5, -0.1, 0.1] }]] : [[118, {}], [146, { hand: [-34, 23, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 0, curl: 0, pole: [-0.75, 0.55, -0.5], glow: 1 }]])]);
      const lit = smooth(0, 12, t) * (1 - smooth(brk ? 92 : 116, brk ? 100 : 130, t)), h = G.put(pos, 0, { ...alive(p, t), lit: { cold: lit }, hurt: brk && t > 92 ? 1 - smooth(92, 106, t) : 0 }); G.draw(c, h); blaze(c, h, 'cold', lit, t); shade(c, pos, 2);
      for (let i = -1; i <= top; i++) for (let j = 0; j < 4; j++) {
        const born = 20 + i * 6 + 3 * hash(i, j), age = t - born; if (age < 0) continue; const lost = brk && back > (top - i) / (top + 2) && i >= 0, y = Math.max(0, i) * 0.45, k = clamp(age / 7, 0, 1), x = at(i), z = -3 + j * 2;
        const gone = brk ? snap + 14 * (top - i) / (top + 2) : 1e9;
        if (lost) { burst(c, [x, y, z], gone, t, 2, i * 9 + j, ICE, 0.16, 0.16); continue; }
        if (c.solid()) { c.box([x, y + 0.03, z], 0.45 * k, 0.045, 0.99 * k, 0, 0, 0, mul(ICE, 0.86 + 0.24 * hash(i, j + 5)), 1); c.box([x - 0.46, y - 0.2, z], 0.03, 0.24 * k, 0.95 * k, 0, 0, 0, mul(ICE, 0.7), 1); const s = ease.out(clamp((age - 14) / 6, 0, 1)); if (s > 0) for (let q = 0; q < 3; q++) { const bx = x + (hash(i * 3 + j, q) - 0.5) * 0.7, bz = z + (hash(i * 3 + j, q + 9) - 0.5) * 1.6, tall = (0.55 + 0.9 * hash(i * 3 + j, q + 18)) * s; c.shard([bx, y, bz], [bx + 0.25 * (hash(i, q + j) - 0.5) + 0.14, y + tall, bz + 0.3 * (hash(j, q + i) - 0.5)], 0.16 * s + 0.02, 5, q, mul(ICE, 1.05), 1); } }
        if (c.glow() && age < 9) { const a = 0.7 * (1 - age / 9); c.glowAt([x, y + 0.1, z], 0.9, COLD, a * 0.7); }
      }
      if (brk && t >= snap && t < snap + 22) { const s = [at(top - 2.2), stairY(at(top - 2.2)), 0.4]; flash(c, s, snap, t, GOLD, 1.2); }
      if (brk && t > 92 && c.solid()) for (let i = 0; i < 9; i++) { const a = i * TAU / 9, q = h.at('hand'); const k = 1 - smooth(150, 160, t); c.shard([q[0] + Math.cos(a) * 1.1, 0, q[2] + Math.sin(a) * 1.1], [q[0] + Math.cos(a) * 0.7, (0.9 + 0.8 * hash(3, i)) * k, q[2] + Math.sin(a) * 0.7], 0.3 * k + 0.01, 5, i, ICE, 1); }
      const climb = (from, t0, speed, z, stop) => { const x = Math.min(stop, from + Math.max(0, t - t0) * speed), go = x < stop && t > t0; return [[x, stairY(x), z], 0, go ? { legR: 1 * Math.sin(t * 0.9), legL: -1 * Math.sin(t * 0.9), raiseR: -0.8 * Math.sin(t * 0.9), raiseL: 0.8 * Math.sin(t * 0.9), lean: 0.22 } : {}]; };
      for (const [who, at0] of [['shift', climb(1, 14, 0.17, 1.6, 13.4)], ['walker', climb(0.2, 16, 0.158, -2, 13)]]) person(c, who, at0, { floor: at0[0][1] + 0.02 });
      const hv = climb(0.8, 12, 0.165, 0.4, brk ? 9.4 : 12.6); if (brk && t > 62) { hv[1] = Math.PI; const up = clamp((t - 66) / 12, 0, 1); hv[0][1] += 1.1 * Math.sin(up * Math.PI); hv[2] = up < 1 ? { legR: 1.3 * Math.sin(up * Math.PI), raiseR: 2 * up, raiseL: 2 * up } : t > 100 ? {} : { lean: 0.35, legR: 0.5, legL: -0.3, raiseR: 0.3, raiseL: 0.3 }; } person(c, 'heavy', hv, { floor: stairY(hv[0][0]) + 0.02 });
    },
  }));

  // ---- Regeneration: it heals bigger
  const RED = G.LIT.heal;
  scenes.push(scene({
    id: 'heal', name: 'It heals bigger', kind: 'Regeneration · red blade', length: 190,
    cam: { target: [-0.1, 2.5, 2.2], yaw: Math.PI + 0.02, pitch: 0.12, dist: 11.5 },
    options: [{ key: 'you', label: 'You', values: [['leave', 'Leave it'], ['wedge', 'Wedge it open']], start: 0 }],
    about: "Hit the arm enough and it splits. For a moment you can see right into it. Then it closes, and it's bigger than it was: more reach, more fingers, more blades. It doesn't know when to stop. The answer is to not let it close.",
    beats: [[0, 'A last cut, and the arm splits.'], [18, 'It hangs open. This is where it can be hurt.'], [58, 'The red blade lights, and the split starts to close.'], [92, 'Closed, and bigger.'], [130, 'He reaches further now.']],
    beatsFor(o) { return o.you === 'wedge' ? [[0, 'A last cut, and the arm splits.'], [18, 'It hangs open.'], [44, 'You put something in it.'], [58, 'The red blade lights, and the split tries to close.'], [84, "It can't. It pulls and pulls."], [120, 'He is on his knees until he gets it out, and everything lands on the soft part.']] : this.beats; },
    build: ['Every quarter of his health the arm splits: open for 58 ticks, and it takes double. If it closes he gets a fifth of what he lost back, and the arm grows (0.8, 0.9, 1, then 1.18 and 1.36).', 'What keeps it open: a blade or a bar in it (Worldwalking), weight (Heavyweight), slowed light (Redshift), roots (Overgrowth), age (Entropy). Kept open, it stays open for 6 seconds and nothing grows.', 'The size he reaches carries into the next part. So this is what you are really fighting over.'],
    draw(c, t) {
      const w = this.opt.you === 'wedge', pos = [-1, 0, 0], cut = 6, s0 = 0.86, grow = w ? 0 : smooth(66, 94, t) + 0.12 * Math.sin(clamp((t - 88) / 12, 0, 1) * Math.PI), f = s0 + 0.28 * grow, pull = w && t > 58 && t < 150 ? 0.18 * (0.5 + 0.5 * Math.sin(t * 0.55)) : 0;
      const split = ease.out(clamp((t - cut) / 8, 0, 1)) * (w ? 1 - 0.35 * smooth(58, 80, t) - pull : 1 - smooth(58, 88, t));
      const p = act(t, [[0, { size: f }], [cut, {}], [12, { hand: [-44, 40, 40], chest: [0.2, -0.2, 0.16], head: [-0.2, 0.4, 0.3], curl: -0.3 }, 'out'], [24, { hand: [-34, 17 * f, 36], chest: [0.62, 0, 0.12], waist: [0.5, 0, 0], head: [-0.8, 0.5, 0.2], lift: -5, curl: 0.1 }], ...(w ? [[58, {}], [84, { chest: [0.7, 0, 0.16], waist: [0.6, 0, 0], head: [-0.6, 0.7, 0.3], lift: -8, footR: [-11, 0, -9], heelR: 0.6 }], [150, {}]] : [[58, {}], [84, { hand: [-36, 30, 38], chest: [0.4, 0, 0.05], head: [-0.7, 0.4, 0.2] }], [96, { hand: [-42, 46, 34], chest: [0.12, -0.1, 0], waist: [0.1, 0, 0], head: [-0.2, 0.2, 0.1], lift: 0, curl: -0.4, glow: 1.6 }], [112, { hand: [-34, 23 * 1.14, 36], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], curl: 0, glow: 1.1 }], [132, {}], [146, { hand: [-20, 52, 78], chest: [0.6, 0.2, 0], waist: [0.5, 0, 0], curl: -0.3 }], [160, {}], [184, { hand: [-34, 23 * 1.14, 36], chest: [0.42, 0, 0], waist: [0.32, 0, 0], curl: 0 }]])]);
      p.size = f; const lit = smooth(56, 66, t) * (1 - smooth(w ? 140 : 100, w ? 156 : 114, t)), h = G.put(pos, 0, { ...alive(p, t, 0.6), split: split * 3.6, lit: { heal: lit }, hurt: 0.8 * (1 - smooth(cut, cut + 12, t)) * (t >= cut ? 1 : 0) + (w && t > 84 ? 0.35 * Math.max(0, Math.sin(t * 0.7)) : 0), glow: 1 + split * 0.9 }); G.draw(c, h); blaze(c, h, 'heal', lit, t); shade(c, pos, 2); shade(c, h.at('hand'), 1.6);
      const core = h.at('core', [-0.5, -16, 8]), face = h.dir('fore', [0, 0, 1]); if (c.glow() && split > 0.05) { c.glowAt(core, 1.9, V, 0.6 * split); c.glowAt(core, 0.9, PALE, 0.55 * split); }
      // flesh drawing itself shut across the split, and what it leaves
      if (c.solid() && t > 56) { const n = 8, k = clamp((t - 58) / 28, 0, 1); for (let i = 0; i < n; i++) { const y = -4 - i * 3.7, side = i % 2 ? 1 : -1, a = h.at(side > 0 ? 'jawL' : 'jawR', [side > 0 ? -3 : 3, y, 11]), b = h.at(side > 0 ? 'jawR' : 'jawL', [side > 0 ? 3 : -3, y - 1.5, 11]), reach = w ? 0.45 * k * (0.8 + 0.2 * Math.sin(t * 0.5 + i)) : k * (1 - smooth(96, 106, t)); if (reach > 0.02) { const e = lerp(a, b, reach), d = sub(e, a); c.boxM(lerp(a, e, 0.5), [len(d) / 2 + 0.03, 0.07, 0.08], K.along(d), mul([0.66, 0.4, 0.42], 1 + 0.2 * hash(6, i)), 1); } } }
      const spill = h.at('fore', [0, -14, 12]); burst(c, [spill[0], spill[1], spill[2]], cut, t, 10, 33, V, 0.14, 0.09); flash(c, core, cut, t, V, 1);
      if (!w && t > 88) { const q = h.at('hand'); flash(c, [q[0], 0.1, q[2]], 92, t, RED, 1.7); }
      const who = runner(t, w ? [[0, [1.5, 0, 4.1]], [8, [2.5, 0, 5.4], 'out'], [34, [2.5, 0, 5.4]], [44, [1.3, 0, 3.7], 'in'], [54, [2.4, 0, 5], 'out'], [96, [2.4, 0, 5]], [108, [1.5, 0, 4.1]]] : [[0, [1.5, 0, 4.1]], [8, [2.6, 0, 5.4], 'out'], [80, [2.6, 0, 5.4]], [140, [2.6, 0, 5.4]], [150, [3.4, 0, 7.8], 'out']]); who[1] = -2.3;
      person(c, 'walker', who, t < 8 ? { raiseR: 2 - 0.22 * t, lean: 0.2 } : w && t > 40 && t < 48 ? { raiseR: 1.6, raiseL: 1.5, lean: 0.3 } : w && t > 110 ? { raiseR: 1.4 + 0.9 * Math.sin(t * 0.6), lean: 0.2 } : {});
      if (w && t > 44) { const a = h.at('jawR', [1, -17, 9]), b = h.at('jawL', [-1, -14, 9]), d = sub(b, a), m = lerp(a, b, 0.5); if (c.solid()) { c.boxM(m, [Math.max(0.3, len(d) / 2 + 0.16), 0.11, 0.11], K.along(d), rgb(0x9aa2ae), 1); c.boxM(add(m, mul(face, 0.02)), [0.1, 0.2, 0.16], K.along(d), rgb(0x5a3a22), 1); } if (c.glow()) { c.glowAt(m, 0.8, GOLD, 0.35 + 0.2 * Math.sin(t * 0.55)); } }
      if (w && t > 100) { const s = runner(t, [[100, [5.4, 0, -2.6]], [116, [2.1, 0, -0.3]]], { yaw: Math.PI }); person(c, 'shift', s, t > 116 ? { raiseR: 1.3 + 0.9 * Math.sin(t * 0.7 + 1), lean: 0.2 } : {}); for (let i = 0; i < 5; i++) flash(c, add(core, [0.2, 0.3 * Math.sin(i * 2), 0.2 * Math.cos(i)]), 118 + i * 11, t, PALE, 0.5); }
    },
  }));

  // ---- the answer: break the blade while it is lit
  const BACK = { time: 'The arm stops dead in the air, and he has to wait for it.', lift: 'It throws his own arm up over his head and holds it there.', volt: 'It goes off all the way up his arm.', cold: 'His hand freezes shut.', heal: 'It grows where it shouldn’t, all at once, and it hurts.' };
  scenes.push(scene({
    id: 'break', name: 'Break it while it’s lit', kind: 'How you take an ability off him', length: 150,
    cam: { target: [0.4, 2.8, 1.5], yaw: Math.PI + 0.55, pitch: 0.1, dist: 11.5 },
    options: [{ key: 'which', label: 'Blade', values: [['cold', 'White'], ['time', 'Violet'], ['lift', 'Amber'], ['volt', 'Blue'], ['heal', 'Red']], start: 0 }],
    about: 'Every ability lights its own blade first, for about a second. Hit that blade while it’s lit and it snaps, the ability goes off in his own arm, and he has lost it for the rest of the fight. When all five are gone there’s only the shard left.',
    beats: [[0, 'A blade lights. Something is coming.'], [24, 'You go for the blade, not for him.'], [36, 'It snaps.'], [40, 'What it was for goes off in his own arm.']],
    beatsFor(o) { return [[0, 'A blade lights. Something is coming.'], [24, 'You go for the blade, not for him.'], [36, 'It snaps.'], [40, BACK[o.which]], [110, 'It doesn’t grow back.']]; },
    build: ['Lit for 22 to 30 ticks before every use. 25 damage to the blade in that time breaks it; an unlit blade only rings.', 'Each blade has its own colour, its own place on the arm and its own sound, so nobody has to tell colours apart.', 'He is open for 4 seconds after each one. Five blades, five windows: they are the fight’s pace.'],
    draw(c, t) {
      const k = this.opt.which, col = G.LIT[k], pos = [-1.4, 0, 0], snap = 36, after = t >= snap, fx = clamp((t - snap - 2) / 6, 0, 1) * (1 - smooth(104, 118, t));
      const reel = { time: [-52, 92, 34], lift: [-26, 122, 0], volt: [-56, 56, 18], cold: [-40, 34, 44], heal: [-46, 48, 30] }[k];
      const p = act(t, [[0, {}], [22, { hand: [-42, 66, 34], chest: [0.16, -0.1, 0], waist: [0.1, 0, 0], head: [-0.35, 0, 0.1], curl: -0.2, pole: [-0.95, 0.1, -0.4], glow: 1.4 }], [snap, {}], [snap + 6, { hand: reel, chest: [0.1, -0.35, 0.24], waist: [0, 0, 0.1], head: [0, 0.6, 0.45], curl: k === 'cold' ? 1 : -0.5, footL: [13, 0, -10], scarf: [0.1, 0.9] }, 'out'], [snap + 14, { scarf: [0, 0.2] }], [106, k === 'time' || k === 'lift' ? { chest: [0.34, -0.2, 0.2], waist: [0.2, 0, 0], head: [-0.1, -0.7, -0.1] } : { hand: [reel[0], reel[1] * 0.6, reel[2]], chest: [0.66, -0.1, 0.16], waist: [0.5, 0, 0], head: [-0.6, 0.4, 0.4], lift: -5 }], [130, { hand: [-34, 23, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 0, curl: 0, footL: [9, 0, -5], glow: 0.8, pole: [-0.75, 0.55, -0.5] }]]);
      if (after && fx > 0 && k !== 'time') { const j = k === 'volt' ? 2.6 : 1; p.hand = add(p.hand, [Math.sin(t * 3) * j, Math.cos(t * 3.4) * j, Math.sin(t * 2.6) * j]); }
      if (k === 'time' && t > snap + 6 && t < 104) p.hand = reel;
      const lit = after ? 0 : smooth(0, 10, t) * (0.85 + 0.15 * Math.sin(t)), h = G.put(pos, 0, { ...alive(p, t), lit: { [k]: lit }, gone: { [k]: after }, hurt: after ? 1 - smooth(snap, snap + 12, t) : 0 });
      G.draw(c, h); blaze(c, h, k, lit, t); shade(c, pos, 2); const root = h.at(k), tip = h.at(k, [0, G.BLADES[k][0], 0]), m = lerp(root, tip, 0.5);
      if (after) { const age = t - snap; if (age < 40) for (let i = 0; i < 3; i++) { const s = lerp(root, tip, 0.25 + i * 0.3), v = [0.05 + 0.06 * hash(4, i), 0.2 + 0.08 * hash(5, i), (hash(6, i) - 0.3) * 0.2], q = add(s, add(mul(v, age), [0, -0.018 * age * age, 0])); if (q[1] > 0.05) G.blade(c, k, q, [Math.sin(age * 0.4 + i), Math.cos(age * 0.4 + i), 0.4], 0.6 * (1 - age / 16), i, 0.42); else if (c.solid()) G.blade(c, k, [q[0], 0.06, q[2]], [Math.cos(i * 2), 0.03, Math.sin(i * 2)], 0, 0, 0.42); } flash(c, root, snap, t, col, 1.7); flash(c, m, snap + 1, t, WHITE, 0.7); }
      const F = (x, y, z) => h.at('fore', [x, y, z]);
      if (fx > 0) {
        if (k === 'cold' && c.solid()) for (let i = 0; i < 26; i++) { const a = i * 2.4, y = -4 - 34 * hash(7, i), b = F(Math.cos(a) * 9, y, Math.sin(a) * 9), e = F(Math.cos(a) * (15 + 9 * hash(8, i)), y - 3, Math.sin(a) * (15 + 9 * hash(8, i))); c.shard(b, lerp(b, e, fx), 0.24 * fx + 0.01, 5, i, mul(ICE, 0.9 + 0.2 * hash(9, i)), 1); }
        if (k === 'volt') for (let i = 0; i < 7; i++) sheet(c, F(10 * Math.cos(i * 1.7 + Math.floor(t / 3)), -3 - i * 5, 10 * Math.sin(i * 1.7)), F(10 * Math.cos(i * 1.7 + 2), -8 - i * 4, 11 * Math.sin(i * 1.7 + 2)), 0.9, fx, t, 400 + i * 9);
        if (k === 'time') { for (let i = 0; i < 9; i++) { const a = i * 2.1; pane(c, F(Math.cos(a) * 17, -2 - 4 * i, Math.sin(a) * 17), h.dir('fore', [Math.cos(a), 0.2, Math.sin(a)]), 0.62, 500 + i, 0.85 * fx, 0.05); } fist(c, h, h.at('hand'), 0); if (c.glow()) c.glowAt(F(0, -18, 0), 2.6, V, 0.4 * fx); }
        if (k === 'lift') { if (c.glow()) { c.glowAt(h.at('hand'), 2.4, AMBER, 0.6 * fx); c.disc(h.at('hand', [0, 12, 0]), UP, 1.7, AMBER, 0.6 * fx, 0); } for (let i = 0; i < 6; i++) { const a = i * TAU / 6 + t * 0.04, q = add(h.at('hand'), [Math.cos(a) * 2, 0.6 + 0.3 * Math.sin(t * 0.2 + i), Math.sin(a) * 2]); if (c.solid()) c.box(q, 0.2, 0.15, 0.18, a, t * 0.05, 0, STONE, 1); } }
        if (k === 'heal' && c.solid()) for (let i = 0; i < 22; i++) { const a = i * 2.2, y = -2 - 34 * hash(17, i), b = F(Math.cos(a) * 9, y, Math.sin(a) * 9), e = F(Math.cos(a) * (13 + 7 * hash(18, i)), y - 2, Math.sin(a) * (13 + 7 * hash(18, i))), d = sub(lerp(b, e, fx), b), s = 0.1 + 0.12 * hash(19, i); c.boxM(lerp(b, add(b, d), 0.5), [len(d) / 2 + 0.05, s, s], K.along(d), mul([0.8, 0.56, 0.5], 0.8 + 0.3 * hash(20, i)), 1); }
        if (c.glow() && k !== 'lift' && k !== 'time') c.glowAt(F(0, -18, 0), 2.6, col, 0.4 * fx);
      }
      const leap = clamp((t - 24) / 12, 0, 1), start = [2.4, 0, 6.3], lands = [1.9, 0, 6.5], land = clamp((t - 38) / 14, 0, 1);
      if (!this.held || this.key !== k) { this.key = k; const h2 = G.put(pos, 0, { ...act(snap, [[0, {}], [22, { hand: [-42, 66, 34], chest: [0.16, -0.1, 0], waist: [0.1, 0, 0], pole: [-0.95, 0.1, -0.4] }]]) }); this.held = lerp(h2.at(k), h2.at(k, [0, G.BLADES[k][0], 0]), 0.6); }
      const H = this.held, hang = [H[0] + 0.85, Math.max(0, H[1] - 1.45), H[2] + 0.25], q = t < 38 ? add(lerp(start, hang, ease.soft(leap)), [0, 1.1 * Math.sin(leap * Math.PI) * (1 - leap), 0]) : add(lerp(hang, lands, ease.soft(land)), [0, 1.3 * Math.sin(land * Math.PI) * (1 - land), 0]);
      person(c, 'shift', [q, Math.atan2(H[2] - q[2], H[0] - q[0]), t > 24 && t < 52 ? { raiseR: t < 34 ? 2.7 : 2.7 - 2 * smooth(34, 37, t), raiseL: 0.6, legR: 0.8, legL: -0.5, lean: t < 34 ? -0.1 : 0.35 } : t >= 52 ? { raiseR: 0.4 } : { lean: 0.15, legR: 0.4, legL: -0.4 }]);
      person(c, 'heavy', [[4.6, 0, -1.6], Math.PI - 0.2, t > snap ? { raiseR: 1.2 } : {}]);
    },
  }));

  // ---- part three: the floor stops
  scenes.push(scene({
    id: 'still', name: 'The floor stops', kind: 'Space-Time · part three', length: 150,
    cam: { target: [2.8, 1.9, 1.0], yaw: Math.PI + 0.7, pitch: 0.32, dist: 17 },
    options: [{ key: 'you', label: 'A friend', values: [['help', 'Breaks you out'], ['late', 'Is too late']], start: 0 }],
    about: 'In part three whole patches of the floor stop, with you in them. The dust hangs, the stones hang, and so do you, half way through a step. You can still see. Then the arm goes up. Anyone who isn’t in it can break you out with one hit.',
    beats: [[0, 'Three patches fill.'], [26, 'They stop. You were in one.'], [48, 'The arm goes up over the one with somebody in it.'], [66, 'A friend hits it, and it breaks.'], [78, 'The arm comes down on nothing.']],
    beatsFor(o) { return o.you === 'late' ? [[0, 'Three patches fill.'], [26, 'They stop. You were in one.'], [48, 'The arm goes up over the one with somebody in it.'], [78, 'Nobody came.'], [82, 'You go a long way.']] : this.beats; },
    build: ['Three patches of radius 2.2, 26 ticks to fill, stopped for 60. Aimed at where people are when it starts.', 'Any hit from a friend breaks one (it isn’t a hit on you). Alone, moving hard for 40 ticks does it too: he waits that long before he goes for you.', 'Space-Time’s own violet, as in its 2.0 set: things in it are held where they were, not painted.'],
    draw(c, t) {
      const help = this.opt.you === 'help', pos = [-2.8, 0, 0], f = 1.36, spots = [[3.2, 0, 1.2], [6.6, 0, -2.4], [5.8, 0, 4.2]], stop = 26, freed = help ? 66 : 80, land = 78;
      const mark = G.own(pos, 0, [spots[0][0] - 0.3, 0, spots[0][2]]), p = act(t, [[0, {}], [14, { hand: [-20, 70, 60], grip: [-0.8, 0, 0], curl: -0.4, chest: [0.3, 0, 0], glow: 1.4 }], [26, { curl: 1, hand: [-22, 60, 54] }, 'in'], [46, {}], [66, { hand: [-30, 136, -6], grip: [0, 0, 0], chest: [0, 0, -0.1], waist: [-0.1, 0, 0], head: [-0.3, 0, 0.1], lift: 18, pole: [-0.95, -0.1, -0.5], scarf: [-0.4, 0.2] }], [73, {}], [78, { hand: [mark[0], 20, mark[2]], chest: [0.8, 0, 0], waist: [0.5, 0, 0], head: [-1, 0, 0.2], lift: 10, pole: [-0.75, 0.75, -0.4], scarf: [0.7, 0] }, 'hit'], [92, {}], [122, { hand: [-34, 31, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 13, curl: 0, scarf: [0, 0], glow: 1, pole: [-0.75, 0.55, -0.5] }]], { size: f, lift: 13, hand: [-34, 31, 34], footL: [9, 6, -13], footR: [-8, 4, -4], heelL: 0.5, heelR: 0.6 });
      const lit = smooth(0, 10, t) * (1 - smooth(82, 96, t)), h = G.put(pos, 0, { ...alive(p, t), lit: { time: lit } }); G.draw(c, h); blaze(c, h, 'time', lit, t); shade(c, pos, 2.2);
      spots.forEach((s, i) => {
        const end = i === 0 ? freed : 92, on = smooth(stop, stop + 3, t) * (1 - smooth(end, end + 3, t)), r = 2.2; warn(c, s, r, clamp(t / stop, 0, 1), V, smooth(stop, stop + 2, t));
        if (on > 0) {
          if (c.soft()) { c.disc([s[0], 0.06, s[2]], UP, r, mixc(DEEP, V, 0.55), 0.62 * on, 0.8 * on); c.shell([s[0], 0, s[2]], r, 2.6, r, Math.PI / 2, mixc(DEEP, V, 0.6), 0.34 * on, 0.25, null, 0); }
          if (c.glow()) { c.ring([s[0], 0.07, s[2]], UP, r, 0.12, 0, TAU, V, 0.9 * on); c.shell([s[0], 0, s[2]], r, 2.6, r, Math.PI / 2, V, 0.4 * on, 0.06, null, 0); }
          for (let q = 0; q < 14; q++) { const a = hash(i + 3, q) * TAU, d = r * 0.85 * Math.sqrt(hash(i + 4, q)); if (c.solid()) c.box([s[0] + Math.cos(a) * d, 0.3 + 1.9 * hash(i + 5, q), s[2] + Math.sin(a) * d], 0.05 + 0.08 * hash(i + 6, q), 0.05, 0.06, a, a, 0, mul(STONE, 1.1), 1); }
        }
        if (t >= end && t < end + 14) for (let q = 0; q < 8; q++) { const a = q * TAU / 8, d = 1.6 + (t - end) * 0.16; pane(c, [s[0] + Math.cos(a) * d, 0.9 + 0.5 * Math.sin(q * 2) + 0.03 * (t - end), s[2] + Math.sin(a) * d], [Math.cos(a), 0.2, Math.sin(a)], 0.75, 600 + q + i * 10, 0.9 * (1 - (t - end) / 14), 0.12 + 0.02 * (t - end)); }
      });
      const s = spots[0]; warn(c, s, 2.9, clamp((t - 54) / 24, 0, 1), rgb(0xff7a5a), smooth(78, 82, t)); crater(c, s, 2.5, smooth(77.5, 79.5, t), 17); burst(c, s, land, t, 30, 71, STONE, 0.4, 0.26); dust(c, s, land, t, 3.4, 0.5); flash(c, s, land, t, V, 1.5);
      const run = { legR: 0.95, legL: -0.9, raiseR: -0.8, raiseL: 0.85, lean: 0.24 }, held = t >= stop && t < freed; let you;
      if (t < stop) { const x = s[0] - 2 + 2 * t / stop; you = [[x, 0, s[2] - 0.4 + 0.4 * t / stop], 0.25, { legR: Math.sin(t * 0.9 - 0.25 + 1.57 - stop * 0.9 + 0.25) * 0.95, legL: -Math.sin(t * 0.9 + 1.57 - stop * 0.9) * 0.9, raiseR: -Math.sin(t * 0.9 + 1.57 - stop * 0.9) * 0.8, raiseL: Math.sin(t * 0.9 + 1.57 - stop * 0.9) * 0.85, lean: 0.24 }]; }
      else if (held) you = [[s[0], 0.06, s[2]], 0.25, run];
      else if (help) { const k = ease.out(clamp((t - freed) / 14, 0, 1)); you = [[s[0] + 4.2 * k, 0.5 * Math.sin(k * Math.PI), s[2] + 0.8 * k], 0.2, k < 1 ? { tumble: k * TAU, legR: 1.2, legL: 1, raiseR: 1.2, raiseL: 1.2 } : {}]; }
      else { const k = clamp((t - 80) / 22, 0, 1); you = [[s[0] + 6.5 * k, 2.6 * Math.sin(k * Math.PI) + 0.18, s[2] + 1.2 * k], 0.2, { tumble: 1.5 * k + (k < 1 ? 0 : 0.05), raiseR: 1.7, raiseL: 1.3, legR: 0.5, hurt: 1 - k }]; }
      person(c, 'shift', you);
      const fr = runner(t, help ? [[0, [8, 0, -4.4]], [44, [8, 0, -4.4]], [62, [s[0] + 1.9, 0, s[2] - 1.5], 'in'], [70, [s[0] + 2.1, 0, s[2] - 1.7]], [82, [8.4, 0, -2.4], 'out']] : [[0, [9.4, 0, -5]], [70, [9.4, 0, -5]], [100, [7, 0, -2]]], { yaw: Math.PI - 0.5 }); person(c, 'walker', fr, help && t > 58 && t < 70 ? { raiseR: 2.4 - 1.9 * smooth(62, 66, t), lean: 0.3 } : {});
    },
  }));

  // ---- the two halves of the night
  scenes.push(scene({
    id: 'dark', name: 'His arm goes dark', kind: 'When the shield grows', length: 170,
    cam: { target: [0.4, 3.4, 0], yaw: Math.PI + 0.85, pitch: 0.12, dist: 15.5 },
    about: 'Up at the mirror, Aurora and Sunborn get the shield to grow. Its light comes down through the tower and over the yard. For a few seconds the arm is only an arm: nothing he breaks breaks twice, and what was hanging in the air falls out of it.',
    beats: [[0, 'Two blows are hanging, waiting for his hand to close.'], [30, 'Green and gold, down the tower and over the ground.'], [46, 'The arm goes out.'], [58, 'What was hanging comes to nothing.'], [70, 'Everybody at once.'], [150, 'It comes back.']],
    build: ['Three times in the night, once for each size the shield reaches. 5 seconds of an arm with no light in it: no abilities, no second blows, and it takes double.', 'It’s how the two at the mirror help the ones in the yard. The other way round: while all three ribbons are up, the shield has less to carry.'],
    draw(c, t) {
      const pos = [-1.4, 0, 0], out = smooth(42, 50, t) * (1 - smooth(148, 160, t)), p = act(t, [[0, { hand: [-30, 62, 44], grip: [-0.9, 0, 0], curl: -0.1, chest: [0.24, 0.1, 0], waist: [0.16, 0, 0], head: [-0.3, -0.35, 0.1], pole: [-0.9, -0.3, -0.3] }], [40, {}], [46, { curl: 0.7 }], [62, { hand: [-34, 34, 34], grip: [-0.4, 0, 0], curl: 0.1, chest: [0.6, 0, 0.12], waist: [0.44, 0, 0], head: [-0.7, 0.95, 0.1], lift: -3 }], [76, { hand: [-36, 13, 34], grip: [0, 0, 0], head: [-0.5, 0.9, 0.2], pole: [-0.75, 0.55, -0.5] }], [146, {}], [164, { hand: [-34, 23, 34], chest: [0.42, 0, 0], waist: [0.32, 0, 0], head: [-0.62, -0.12, 0.16], lift: 0, curl: 0 }]]);
      const h = G.put(pos, 0, { ...alive(p, t), hurt: t > 84 && t < 146 ? 0.45 * Math.max(0, Math.sin(t * 0.8)) : 0 }); h.pose.glow *= 1 - out; G.draw(c, h); shade(c, pos, 2);
      const two = [[3.6, 0, 1.8], [2.8, 0, -3]]; two.forEach((s, i) => { const k = smooth(50 + i * 5, 64 + i * 5, t); crater(c, s, 1.9, 0.6, 24 + i); if (k < 1) waits(c, h, add(s, [0, -0.3 * k, 0]), (1 - k) * 0.95, 700 + i * 20, [s[0] - 2, 4.6, s[2] + 1]); });
      // the light: down the tower's side, and a front of it over the ground
      const foot = [-14, 0, -10], r = 34 * ease.out(clamp((t - 32) / 34, 0, 1)), a = smooth(24, 34, t) * (1 - smooth(120, 158, t)), mix = q => mixc(GREEN, GOLD, 0.5 + 0.5 * Math.sin(q));
      if (c.glow()) { for (let i = 0; i < 7; i++) { const z = -17 + i * 1.3, hgt = 13; const w = 0.5 + 0.3 * Math.sin(t * 0.1 + i), y0 = 13 - hgt * smooth(22, 34, t); c.quad([-14.35, y0, z - w], [-14.35, y0, z + w], [-14.35, 13, z + w], [-14.35, 13, z - w], mix(i * 1.7), 0.75 * a, 0.75 * a, 0.35 * a, 0.35 * a); }
        c.ring([foot[0], 0.1, foot[2]], UP, r, 1.5, 0, TAU, GREEN, 0.6 * a * (1 - smooth(60, 80, t))); c.ring([foot[0], 0.12, foot[2]], UP, Math.max(0, r - 1.8), 1.1, 0, TAU, GOLD, 0.55 * a * (1 - smooth(60, 80, t))); c.disc([foot[0], 0.08, foot[2]], UP, r, mixc(GREEN, GOLD, 0.45), 0.2 * a, 0.12 * a); }
      if (c.glow()) { const sky = smooth(30, 60, t) * (1 - smooth(130, 165, t)); for (let i = 0; i < 9; i++) { const q = i / 8, x = -16 + 34 * q, tall = 5 + 2 * Math.sin(i * 1.3 + t * 0.05); c.quad([x, 9, 17], [x + 4.4, 9.4, 17], [x + 4.4, 9 + tall, 18.5], [x, 9 + tall, 18.5], mix(i), 0.02, 0.02, 0.28 * sky, 0.28 * sky); } }
      const hits = [['shift', [[0, [6.2, 0, 3.4]], [56, [6.2, 0, 3.4]], [72, [1.3, 0, 2.7], 'in']]], ['heavy', [[0, [6.4, 0, -1]], [58, [6.4, 0, -1]], [80, [1.7, 0, 0.2], 'in']]], ['walker', [[0, [4.6, 0, -5]], [58, [4.6, 0, -5]], [76, [0.2, 0, -1.9], 'in']]]];
      hits.forEach(([who, path], i) => { const s = runner(t, path, { yaw: Math.PI }), near = t > 80; if (near) s[1] = Math.PI + (i - 1) * 0.35; person(c, who, s, near && t < 150 ? { raiseR: 1.3 + 1 * Math.sin(t * 0.55 + i * 2), raiseL: 0.4, lean: 0.2 } : {}); });
      for (let i = 0; i < 7; i++) flash(c, h.at('fore', [6 * Math.sin(i * 2), -8 - 3 * i, 10]), 84 + i * 9, t, PALE, 0.45);
    },
  }));

  window.SKETCHES = { power: 'guynorman', fit: 1.15, scenes };
  window.GUY = { keys, act, alive, shade, warn, pane, crater, burst, dust, flash, runner, person, waits, fist, blaze, yard, scene, slam, closes, spot, ease, STONE, EARTH, ICE, V, PALE, DEEP, GREEN, GOLD };
}
