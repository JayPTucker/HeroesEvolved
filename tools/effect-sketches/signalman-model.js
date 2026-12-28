// The Signalman, as moving sketches: he holds the lamp that keeps a train from arriving, and his arm is the signal. Designed from
// docs/the-nine-fourteen.md; the helpers are Guynorman's sketchbook's (window.GUY) and the lighthouse keeper's (window.KEEP).
'use strict';
{
  const { add, sub, mul, norm, cross, dot, lerp, clamp, mixc, rgb, smooth, hash, TAU, UP, len } = K;
  const { keys, shade, ease } = GUY, { under } = KEEP;
  // Redshift's three colours, meaning what they mean there: red is held back, teal is on its way, magenta is the moment it lands.
  const RED = rgb(0xff3418), TEAL = rgb(0x1fe0cc), HOT = rgb(0xff3fa6), WARM = rgb(0xffd49a);
  const BRICK = [0.5, 0.29, 0.23], STONE = [0.46, 0.44, 0.42], IRON = rgb(0x3d444c), STEEL = rgb(0x9aa2ab), BRASS = rgb(0xb58a45), COAT = rgb(0x252a33), HIDE = rgb(0x1c1826), ENAMEL = rgb(0xc43a22), CREAM = rgb(0xe9dcc0), GREEN = rgb(0x2b4a38), WOOD = rgb(0x5a4330);
  Object.assign(K.SKIN, {
    hugh: { skin: rgb(0xc9a184), hair: rgb(0xb9b6ae), shirt: rgb(0x4d4a3a), trim: BRASS, legs: rgb(0x3a3530), shoe: rgb(0x1d1916) },
    nell: { skin: rgb(0xe0b592), hair: rgb(0x7a3f22), shirt: rgb(0xd8a23a), trim: CREAM, legs: rgb(0xe9dcc0), shoe: rgb(0x5a2f22) },
    p1: { skin: rgb(0xb98a66), hair: rgb(0x2a211c), shirt: rgb(0x5a3a4a), trim: CREAM, legs: rgb(0x2b2b33), shoe: rgb(0x17171b) },
    p2: { skin: rgb(0x8a5f45), hair: rgb(0x17110e), shirt: rgb(0x47606a), trim: CREAM, legs: rgb(0x33302c), shoe: rgb(0x17171b) },
  });
  const A = 0.5;                 // (an alpha under 1 is only a way of telling the kit that red light doesn't turn this red)
  const LINES = [-3.3, 3.3];     // the two lines through the hall: far, near
  const flat = (yaw, q) => K.mv(K.rotY(-yaw), q), face = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);

  // ---------------------------------------------------------------- where it happens
  const WIDE = 7.6, SPRING = 3, RISE = 5.2;
  /** The tunnel from x0 to x1, its near side left open. holes: where a refuge is let into the back wall. */
  const tunnel = (c, x0, x1, holes = [], k = 0.55) => {
    if (c.solid()) under(c, k, () => {
      const arch = q => [-Math.cos(q) * WIDE, SPRING + Math.sin(q) * RISE], rows = 13, top = Math.PI * 0.66;
      for (let x = x0; x < x1; x += 2) {
        const hole = holes.some(h => Math.abs(h - x - 1) < 1);
        for (let y = 0; y < 3; y++) if (!hole || y > 2) for (let i = 0; i < 2; i++) { const s = 0.72 + 0.4 * hash(x * 7 + i, y * 13 + 5); c.litFace([x + i, y, -WIDE], [x + i + 0.97, y, -WIDE], [x + i + 0.97, y + 0.94, -WIDE], [x + i, y + 0.94, -WIDE], mul(BRICK, s), 1); }
        for (let r = 0; r < rows; r++) { const [z0, y0] = arch(top * r / rows), [z1, y1] = arch(top * (r + 0.95) / rows), s = 0.7 + 0.4 * hash(x * 5 + 3, r * 11), rib = x % 6 === 0; c.litFace([x, y0, z0], [x + 1.96, y0, z0], [x + 1.96, y1, z1], [x, y1, z1], mul(rib ? STONE : BRICK, s * (rib ? 1.15 : 1)), 1); }
        for (let z = -8; z < 8; z += 2) { const s = 0.7 + 0.35 * hash(x + 91, z + 17); c.litFace([x, 0, z], [x, 0, z + 1.97], [x + 1.97, 0, z + 1.97], [x + 1.97, 0, z], mul([0.36, 0.33, 0.31], s), 1); }
      }
      for (const h of holes) { c.box([h, 1.5, -WIDE - 0.9], 1, 1.5, 0.1, 0, 0, 0, mul(BRICK, 0.7), 1); for (const s of [-1, 1]) { c.box([h + s * 1.0, 1.5, -WIDE - 0.4], 0.08, 1.5, 0.5, 0, 0, 0, mul(BRICK, 0.8), 1); c.box([h + s * 1.12, 1.45, -WIDE + 0.06], 0.14, 1.5, 0.12, 0, 0, 0, CREAM, 1); } c.box([h, 3.05, -WIDE + 0.06], 1.26, 0.14, 0.12, 0, 0, 0, CREAM, 1); }
      for (const z of LINES) { for (let x = x0; x < x1; x += 1) c.box([x + 0.5, 0.05, z], 0.17, 0.06, 1.25, 0, 0, 0, mul(WOOD, 0.75 + 0.4 * hash(x, 3)), 1); for (const s of [-0.75, 0.75]) c.box([(x0 + x1) / 2, 0.17, z + s], (x1 - x0) / 2, 0.08, 0.06, 0, 0, 0, STEEL, 1); }
      c.box([(x0 + x1) / 2, -0.4, 0], (x1 - x0) / 2, 0.36, 8, 0, 0, 0, [0.16, 0.14, 0.13], 1);
    });
    if (c.glow()) for (let x = Math.ceil(x0 / 6) * 6 + 3; x < x1; x += 6) { c.glowAt([x, 3.5, -WIDE + 0.3], 1.1, WARM, 0.5); c.glowAt([x, 3.2, -WIDE + 0.15], 3.2, WARM, 0.12); }
  };
  /** The end of the line: his hall, with the signal gantry he took his arms from and the lever by the wall. */
  const hall = c => {
    tunnel(c, -20, 16, [-6, 6]);
    if (c.solid()) under(c, 0.6, () => { for (const z of [-6.4, 6.4]) if (z < 0) c.box([10, 3.4, z], 0.16, 3.4, 0.16, 0, 0, 0, IRON, 1); c.box([10, 6.7, -1.4], 0.14, 0.16, 5.2, 0, 0, 0, IRON, 1); for (const z of LINES) c.box([10, 7.1, z * 0.72], 0.1, 0.5, 0.1, 0, 0, 0, IRON, 1); });
    stopped(c, [17.5, 0, 0]);
  };
  /** Where the roof came down, and the engine that is part of the way into it. */
  const stopped = (c, at) => { if (c.solid()) under(c, 0.55, () => { for (let i = 0; i < 90; i++) { const q = hash(41, i), y = 6.4 * hash(42, i) * (0.3 + 0.7 * q), z = (hash(43, i) - 0.5) * 14; c.box(add(at, [2.4 * (hash(44, i) - 0.2) - 1.2 * (1 - y / 7), y, z]), 0.5 + 0.7 * hash(45, i), 0.35 + 0.4 * hash(46, i), 0.5 + 0.6 * hash(47, i), hash(48, i) * 3, hash(49, i), hash(50, i), mul(i % 3 ? BRICK : STONE, 0.7 + 0.5 * hash(51, i)), 1); } }); };

  // ---------------------------------------------------------------- the 9:14
  /** Puts boxes at a place, turned: train(o, M) gives (middle, half, colour, about its length, about its axle). */
  const parts = (o, M, box) => (p, h, col, roll = 0, spin = 0) => box(add(o, K.mv(M, p)), h, K.mm(M, K.mm(K.rotX(roll), K.rotZ(spin))), col);
  const wheels = (on, xs, r) => { for (const x of xs) for (const z of [-0.78, 0.78]) for (const q of [0, Math.PI / 4]) on([x, r, z], [r * 0.92, r * 0.92, 0.07], mul(IRON, 0.8), 0, q); };
  const engine = on => {
    wheels(on, [-1.5, 0, 1.5], 0.55); on([0, 0.98, 0], [3.0, 0.14, 0.82], IRON);
    for (const q of [0, Math.PI / 4]) { on([0.5, 1.78, 0], [2.0, 0.66, 0.66], GREEN, q); on([2.5, 1.78, 0], [0.34, 0.69, 0.69], mul(IRON, 0.7), q); on([2.88, 1.78, 0], [0.05, 0.52, 0.52], mul(IRON, 1.1), q); }
    for (const x of [-0.6, 0.6, 1.7]) for (const q of [0, Math.PI / 4]) on([x, 1.78, 0], [0.06, 0.685, 0.685], BRASS, q);
    on([2.45, 2.75, 0], [0.2, 0.42, 0.2], mul(IRON, 0.6)); on([2.45, 3.17, 0], [0.28, 0.07, 0.28], BRASS); on([0.7, 2.6, 0], [0.28, 0.24, 0.28], BRASS);
    on([-2.1, 1.75, 0], [0.9, 0.62, 0.98], GREEN); for (const z of [-0.94, 0.94]) for (const x of [-2.94, -1.26]) on([x, 2.7, z], [0.08, 0.42, 0.06], GREEN); on([-2.1, 3.16, 0], [1.1, 0.07, 1.1], mul(IRON, 0.7));
    on([3.05, 0.95, 0], [0.09, 0.2, 1.0], ENAMEL); for (const z of [-0.65, 0.65]) on([3.3, 0.95, z], [0.2, 0.13, 0.13], STEEL);
  };
  const carriage = on => {
    wheels(on, [-2.5, -1.5, 1.5, 2.5], 0.42); on([0, 0.92, 0], [3.4, 0.12, 0.98], IRON);
    for (const z of [-1, 1]) { on([0, 1.42, z], [3.4, 0.42, 0.05], GREEN); on([0, 1.86, z], [3.4, 0.05, 0.07], BRASS); on([0, 2.82, z], [3.4, 0.12, 0.05], CREAM); for (let i = 0; i <= 5; i++) on([-3.32 + i * 1.33, 2.3, z], [0.1, 0.44, 0.05], CREAM); }
    for (const x of [-3.38, 3.38]) on([x, 1.95, 0], [0.06, 0.98, 1.0], GREEN); on([0, 3.0, 0], [3.55, 0.08, 1.1], mul(IRON, 0.9)); for (let i = 0; i < 5; i++) on([-2.7 + i * 1.33, 1.35, -0.55], [0.12, 0.35, 0.38], rgb(0x7a2f2a));
  };
  const LONG = [0, 6.6, 13.7, 20.8];
  /** The train itself: iron and wood, one vehicle at a time. */
  const real = (c, kind, o, M = K.I3, light = 0.7, alpha = 1) => { if (c.solid()) under(c, light, () => (kind ? carriage : engine)(parts(o, M, (at, h, R, col) => c.boxM(at, h, R, col, alpha)))); };
  /** The light of it, still running: pressed teal in front, drawn out red behind. x: its nose. bunch: how hard it is being held back. */
  const ghost = (c, x, z, k, bunch = 0, cars = 4, dir = 1) => {
    if (k <= 0.01 || c.solid()) return;
    for (let j = 0; j < cars; j++) {
      const q = j / 3, col = mixc(TEAL, RED, smooth(0, 1, q)), o = [x - dir * (3.4 + LONG[j] * (1 - 0.3 * bunch)), 0, z], M = dir > 0 ? K.I3 : K.rotY(Math.PI), a = (c.soft() ? 0.42 : 0.16) * k * (1 - 0.35 * q);
      (j ? carriage : engine)(parts(o, M, (at, h, R, own) => c.boxM(at, h, R, mixc(mul(own, 1.5), col, 0.72), a)));
    }
    if (c.glow()) { c.glowAt([x + dir * 0.4, 1.8, z], 2.6, TEAL, 0.55 * k); for (let i = 0; i < 4; i++) c.ring([x + dir * (0.7 + i * (0.9 - 0.62 * bunch)), 1.9, z], [1, 0, 0], 1.5 + 0.12 * i, 0.12 + 0.05 * bunch, 0, TAU, TEAL, (0.55 - 0.11 * i) * k * (1 + 0.5 * bunch)); }
  };
  /** The rails sing before it: light runs along them, thicker and thicker, on the line it will take. */
  const sings = (c, z, k, x0 = -20, x1 = 16, col = TEAL) => { if (k <= 0) return; for (const s of [-0.75, 0.75]) { if (c.glow()) c.quad([x0, 0.27, z + s - 0.16], [x1, 0.27, z + s - 0.16], [x1, 0.27, z + s + 0.16], [x0, 0.27, z + s + 0.16], col, 0.9 * k, 0.55 * k, 0.55 * k, 0.9 * k); } if (c.soft()) c.quad([x0, 0.2, z - 1.45], [x1, 0.2, z - 1.45], [x1, 0.2, z + 1.45], [x0, 0.2, z + 1.45], col, 0.3 * k, 0.16 * k, 0.16 * k, 0.3 * k); };

  // ---------------------------------------------------------------- light that is late
  /** Somebody, or a train, or a blow, seen a moment ago. */
  const seen = (c, col, a, much = 0.62) => ({ solid: () => !c.solid(), camera: () => c.camera(), boxM: (at, h, M, own) => c.boxM(at, h, M, mixc(own, col, much), c.soft() ? a : a * 0.35) });
  const late = (c, who, pos, yaw, pose, col, a) => { if (!c.solid() && a > 0.01) K.figure(seen(c, col, a), who, pos, yaw, pose); };
  /** The way somebody went between two moments, by how far along it: at(s), yaw(s), long. */
  const road = (path, t0, t1) => {
    const pts = [], cum = [0]; for (let t = t0; t <= t1; t += 1) pts.push(keys(t, path)); for (let i = 1; i < pts.length; i++) cum.push(cum[i - 1] + K.dist(pts[i - 1], pts[i]));
    const long = cum[cum.length - 1], find = s => { let i = 1; while (i < pts.length - 1 && cum[i] < s) i++; return i; };
    const at = s => { s = clamp(s, 0, long); const i = find(s), d = cum[i] - cum[i - 1]; return d < 1e-4 ? pts[i] : lerp(pts[i - 1], pts[i], (s - cum[i - 1]) / d); };
    return { at, long, yaw: s => face(at(s - 0.15), at(s + 0.15)), when: s => t0 + find(s) };
  };
  /** Where something is about to land: it fills exactly as it does. */
  const mark = (c, at, r, k, col = RED) => { if (k <= 0) return; const p = [at[0], (at[1] || 0) + 0.24, at[2]]; if (c.soft()) { c.disc(p, UP, r, mul(col, 0.4), 0.34, 0.5); c.disc(add(p, [0, 0.01, 0]), UP, r * Math.min(1, k), col, 0.42, 0.62); } if (c.glow()) c.ring(p, UP, r, 0.1, 0, TAU, col, 0.85); };
  /** It arrives: magenta, and gone. */
  const lands = (c, at, t0, t, size = 1) => { const age = t - t0; if (!c.glow() || age < 0 || age > 14) return; c.glowAt(at, size * (1.3 + 0.2 * age), HOT, 0.95 * (1 - age / 10)); c.ring(at, sub(c.camera(), at), size * (0.3 + 0.24 * age), 0.16 * size, 0, TAU, HOT, 0.9 * (1 - age / 14)); };

  // ---------------------------------------------------------------- him
  /** How he stands when nothing is asked of him. sem: his arm, 0 straight out (stop), -0.95 dropped (clear), -1.45 hanging. semF: swung toward the front. */
  const REST = { hip: [0, 1.6, 0], chest: [0.1, 2.62, 0], head: [0.34, 3.14, 0], look: [0, 0.12], sem: -1.45, semF: 0, two: 0, semL: -1.45, hl: [0.42, 1.35, -0.8], ham: [0.25, -1, -0.15], grip: 0.5, fr: [0.1, 0, 0.27], fl: [-0.1, 0, -0.27], sway: 0, lamp: 1, bare: 0, crack: 0 };
  const act = (t, list) => { let on = { ...REST }; return keys(t, list.map(([at, p, how]) => [at, on = { ...on, ...p }, how])); };
  const breath = (p, t) => { const b = Math.sin(t * 0.08); return { ...p, chest: [p.chest[0], p.chest[1] + 0.02 * b, p.chest[2]], head: [p.head[0], p.head[1] + 0.025 * b, p.head[2]], look: [p.look[0] + 0.04 * Math.sin(t * 0.05), p.look[1]] }; };
  const paces = (p, t, go) => { const s = Math.sin(t * 0.17), q = Math.cos(t * 0.17); return go <= 0 ? p : { ...p, fr: [p.fr[0] + 0.52 * s * go, Math.max(0, 0.2 * q) * go, p.fr[2]], fl: [p.fl[0] - 0.52 * s * go, Math.max(0, -0.2 * q) * go, p.fl[2]], hip: [p.hip[0], p.hip[1] - 0.05 * Math.abs(s) * go, p.hip[2]], sway: p.sway + 0.35 * go }; };
  /** What his light is, from where his arm is: [red, teal], each 0 to 1. */
  const shows = p => [1 - smooth(0.1, 0.42, Math.abs(p.sem)), 1 - smooth(0.1, 0.42, Math.abs(p.sem + 0.95))];
  const bend = (a, b, l0, l1, way) => { const d = sub(b, a), r = Math.min(len(d), (l0 + l1) * 0.995), n = norm(d), x = (l0 * l0 - l1 * l1 + r * r) / (2 * r), h = Math.sqrt(Math.max(0, l0 * l0 - x * x)), s = norm(sub(way, mul(n, dot(way, n)))); return [add(a, add(mul(n, x), mul(s, h))), add(a, mul(n, r))]; };
  const bar = (put, a, b, w, d, col) => { const v = sub(b, a); put(lerp(a, b, 0.5), [len(v) / 2 + 0.02, w, d], K.along(v), col); };
  /** The hammer he sounds the wheels with: an arm's length of ash and a small head. Returns where the head is. */
  const hammer = (put, at, dir, grip = 0.5, long = 2.3) => { const n = norm(dir), a = add(at, mul(n, -grip)), b = add(at, mul(n, long - grip)); bar(put, a, b, 0.05, 0.05, WOOD); const M = K.along(n); put(b, [0.13, 0.13, 0.34], M, STEEL); put(add(b, K.mv(M, [0, 0, 0.36])), [0.09, 0.09, 0.07], M, mul(STEEL, 1.2)); return b; };
  /** One signal arm off the gantry: a long board, and the two glasses that swing in front of the lamp with it. side: 1 his right, -1 his left. */
  const board = (c, put, W, dir, sh, a, f, side, lamp, t) => {
    const cs = Math.cos(a), sn = Math.sin(a), d = dir([Math.sin(f) * cs, sn, side * Math.cos(f) * cs]), n = dir([Math.cos(f), 0, -side * Math.sin(f)]), u = norm(cross(n, d)), M = [d[0], u[0], n[0], d[1], u[1], n[1], d[2], u[2], n[2]], at = (x, y = 0, z = 0) => add(sh, add(mul(d, x), add(mul(u, y), mul(n, z))));
    if (c.solid()) { put(at(1.45), [1.2, 0.2, 0.035], M, ENAMEL); put(at(2.15, 0, 0.01), [0.12, 0.205, 0.04], M, CREAM); put(at(2.72, 0.12), [0.1, 0.09, 0.034], M, ENAMEL); put(at(2.72, -0.12), [0.1, 0.09, 0.034], M, ENAMEL); put(at(0.2), [0.3, 0.13, 0.07], M, IRON); put(at(0.02), [0.16, 0.16, 0.12], M, BRASS); for (const x of [0.5, 0.75]) put(at(x, 0, 0.05), [0.05, 0.23, 0.05], M, mul(HIDE, 1.6)); }
    for (const [turn, col] of [[0, RED], [0.95, TEAL]]) {
      const q = Math.PI + a + turn, o = add(sh, dir([0.36, Math.sin(q) * 0.52, side * Math.cos(q) * 0.52])), near = 1 - smooth(0.05, 0.34, Math.hypot(o[0] - lamp[0], o[1] - lamp[1], o[2] - lamp[2]));
      if (c.solid()) for (let i = 0; i < 8; i++) { const w = i * TAU / 8, r = 0.2; put(add(o, dir([0, Math.sin(w) * r, Math.cos(w) * r])), [0.03, 0.028, 0.085], K.mm(K.rotY(-W), K.rotX(-w - Math.PI / 2)), BRASS); }
      const way = dir([1, 0, 0]); if (c.soft()) c.disc(add(o, mul(way, 0.02)), way, 0.19, mul(col, 0.35 + 0.65 * near), 0.85, 0.85); if (c.glow() && near > 0) c.disc(add(o, mul(way, 0.05)), way, 0.19, col, near, 0.6 * near);
    }
    return [at(0.4), at(2.75)];
  };
  /** An Endborn in a railwayman's greatcoat, with a signal's arm where his own was. Returns his places. */
  const signalman = (c, pos, yaw, p, t, light = 0.75, hurt = 0) => {
    const dir = q => flat(yaw, q), W = q => add(pos, dir(q)), tint = col => hurt ? mixc(col, [1, 0.3, 0.25], 0.55 * hurt) : col, put = (at, h, M, col) => c.boxM(at, h, M, tint(col), A);
    const hip = W(p.hip), chest = W(p.chest), head = W(p.head), up = norm(sub(chest, hip)), right = dir([0, 0, 1]), sR = add(chest, add(mul(right, 0.52), mul(up, 0.12))), sL = add(chest, add(mul(right, -0.52), mul(up, 0.12)));
    const lamp = add(add(chest, mul(up, 0.12)), dir([0.36, 0, 0])), [red, teal] = shows(p); let at = null, tips = null, tipL = null;
    if (p.two < 0.5) { const [, hL] = bend(sL, W(p.hl), 0.98, 1.04, dir([-0.6, -0.6, -0.7])); at = add(hL, mul(norm(dir(p.ham)), 2.3 - p.grip)); }
    under(c, light, () => {
      if (c.solid()) {
        const jR = add(hip, mul(right, 0.2)), jL = add(hip, mul(right, -0.2)), [kR, aR] = bend(jR, W(p.fr), 0.84, 0.88, dir([1, 0, 0.1])), [kL, aL] = bend(jL, W(p.fl), 0.84, 0.88, dir([1, 0, -0.1])), M = K.along(up), on = k => lerp(hip, chest, k);
        for (const [j, k, a] of [[jR, kR, aR], [jL, kL, aL]]) { bar(put, j, k, 0.13, 0.13, HIDE); bar(put, k, a, 0.11, 0.11, HIDE); put(add(a, dir([0.12, 0.08, 0])), [0.25, 0.09, 0.14], K.rotY(-yaw), mul(HIDE, 0.6)); }
        for (const [k, w, d] of [[0.02, 0.36, 0.26], [0.36, 0.37, 0.26], [0.7, 0.42, 0.28], [1.02, 0.5, 0.3]]) put(on(k), [0.21, d, w], M, COAT);
        put(add(on(1.2), dir([-0.04, 0, 0])), [0.12, 0.32, 0.34], M, mul(COAT, 1.4)); put(on(0.16), [0.055, 0.29, 0.39], M, mul(WOOD, 0.7));
        for (let i = 0; i < 4; i++) for (const z of [-0.17, 0.17]) put(add(on(0.08 + i * 0.2), dir([0.275, 0, z])), [0.04, 0.025, 0.04], M, BRASS);
        // the skirts of the coat, to his shins
        for (let i = 0; i < 9; i++) { const q = i * TAU / 9, o = dir([Math.cos(q) * 0.24, 0, Math.sin(q) * 0.34]), a = add(hip, o), sw = 0.1 * Math.sin(t * 0.09 + i * 1.3) + p.sway * 0.4, b = add(a, add(mul(o, 0.55 + 0.2 * hash(6, i)), dir([-sw - 0.1 * p.sway, -0.95 - 0.22 * hash(7, i), 0.04 * Math.sin(t * 0.07 + i)]))); bar(put, a, b, 0.045, 0.17, mul(COAT, 0.85 + 0.25 * hash(8, i))); }
        // the lamp on his chest: a black box with a brass chimney, chained there
        put(add(lamp, dir([-0.1, 0, 0])), [0.13, 0.24, 0.2], K.rotY(-yaw), mul(IRON, 0.7)); put(add(lamp, dir([-0.1, 0.3, 0])), [0.1, 0.08, 0.13], K.rotY(-yaw), BRASS); for (const z of [-1, 1]) bar(put, add(lamp, dir([-0.08, 0.2, 0.15 * z])), add(chest, dir([0.18, 0.42, 0.34 * z])), 0.025, 0.025, BRASS);
        // his head: a peaked cap, one eye that was somebody's and one that never was
        bar(put, add(chest, mul(up, 0.3)), head, 0.12, 0.12, HIDE); const H = K.mm(K.rotY(-(yaw + p.look[0])), K.rotZ(-p.look[1])), he = (q, h, col) => put(add(head, K.mv(H, q)), h, H, col);
        he([0.06, 0.2, 0], [0.26, 0.3, 0.24], HIDE); he([0.18, 0, 0], [0.17, 0.14, 0.19], mul(HIDE, 1.2)); he([0.325, 0.2, 0.12], [0.012, 0.045, 0.075], [0.92, 0.9, 0.84]); he([0.335, 0.2, 0.12], [0.012, 0.04, 0.03], [0.3, 0.24, 0.16]); he([0.325, 0.2, -0.12], [0.014, 0.03, 0.1], [0.78, 0.4, 1]); he([0.33, -0.02, 0], [0.02, 0.012, 0.11], [0.06, 0.04, 0.08]);
        he([0.02, 0.47, 0], [0.29, 0.06, 0.27], mul(COAT, 0.8)); he([0.0, 0.58, 0], [0.33, 0.07, 0.31], COAT); he([0.38, 0.42, 0], [0.13, 0.02, 0.22], mul(COAT, 0.5)); he([0.33, 0.55, 0], [0.02, 0.06, 0.07], BRASS); he([0.02, 0.41, 0], [0.285, 0.02, 0.265], ENAMEL);
        if (p.two < 0.5) { const [eL, hL] = bend(sL, W(p.hl), 0.98, 1.04, dir([-0.6, -0.6, -0.7])); bar(put, sL, eL, 0.16, 0.16, COAT); bar(put, eL, lerp(eL, hL, 0.5), 0.17, 0.17, COAT); bar(put, lerp(eL, hL, 0.45), hL, 0.085, 0.085, HIDE); put(lerp(eL, hL, 0.52), [0.05, 0.19, 0.19], K.along(sub(hL, eL)), BRASS); for (let i = -1; i <= 1; i++) bar(put, hL, add(hL, add(mul(norm(sub(hL, eL)), 0.24), mul(up, 0.07 * i))), 0.03, 0.03, HIDE); hammer(put, hL, dir(p.ham), p.grip); }
      }
      tips = board(c, put, yaw, dir, sR, p.sem, p.semF, 1, lamp, t); if (p.two >= 0.5) tipL = board(c, put, yaw, dir, sL, p.semL, 0, -1, lamp, t);
    });
    // the light
    const col = red > teal ? mixc(WARM, RED, red) : mixc(WARM, TEAL, teal), flick = (1 - 0.5 * p.crack * (0.5 + 0.5 * Math.sin(t * 1.7) * Math.sin(t * 0.63))) * p.lamp, fwd = dir([1, 0, 0]), l = add(lamp, mul(fwd, 0.08));
    if (c.glow() && flick > 0) { c.disc(l, fwd, 0.16, mixc(col, [1, 1, 1], 0.4), flick, 0.8 * flick); c.glowAt(add(l, mul(fwd, 0.25)), 0.55 + 0.25 * Math.max(red, teal) + 0.3 * p.bare, col, 0.75 * flick); c.glowAt(add(l, mul(norm(sub(l, c.camera())), 0.9)), 1.1 + 1.7 * Math.max(red, teal) + 0.9 * p.bare, col, (0.35 + 0.55 * Math.max(red, teal)) * flick); if (p.bare > 0) c.ring(l, fwd, 0.5 + 0.06 * Math.sin(t * 0.5), 0.09, 0, TAU, WARM, 0.9 * p.bare); }
    shade(c, pos, 1.0, 0.4);
    return { hammer: at, tip: tips[1], arm: tips, tipL, lamp: l, head, chest, dir, W, col, red, teal };
  };
  /** His light going out over the floor in front of him. */
  const shine = (c, h, col, k, far = 13, w = 0.6, yaw = 0) => { if (k <= 0 || !c.glow()) return; const o = h.lamp, n = 16; for (let i = 0; i < n; i++) { const q0 = yaw - w + 2 * w * i / n, q1 = q0 + 2 * w / n, e = q => Math.sqrt(Math.max(0, 1 - Math.abs((q - yaw) / w))), p = (q, r, y) => [o[0] + Math.cos(q) * r, y, o[2] + Math.sin(q) * r]; c.quad(p(q0, 0.7, 0.26), p(q1, 0.7, 0.26), p(q1, far, 0.26), p(q0, far, 0.26), col, 0.34 * k * e(q0), 0.34 * k * e(q1), 0, 0); c.quad(o, o, p(q1, far, 1.2), p(q0, far, 1.2), col, 0.12 * k * e(q0), 0.12 * k * e(q1), 0, 0); } };

  /** Somebody who is in it, in their own colours even where everything else has gone red. */
  const guest = (c, who, r, light = 0.8, more = {}) => { under(c, light, () => K.figure(K.own(c), who, r[0], r[1], { ...r[2], ...more })); shade(c, r[0], 0.55, r[0][1] > 0.3 ? 0.25 : 0.4, 0.2); };
  /** Everything red but them. */
  const held = (k, extra = {}) => ({ at: [[0, 0, 0, 90]], by: k, sky: 0.9 * k, rim: [0, 0, 0], rimBy: 0, ...extra });
  const scenes = [], scene = s => ({ ground: false, night: true, ...s, stage: (c, o) => { c.daylight = 0.45; (s.stage || hall)(c, o); }, draw(c, t) { c.daylight = 0.45; s.draw.call(this, c, t); } });
  window.SIG = { scenes, scene, tunnel, hall, stopped, engine, carriage, parts, real, ghost, sings, seen, late, road, mark, lands, act, breath, paces, shows, signalman, shine, guest, held, hammer, bar, face, flat, bend, LINES, LONG, REST, WIDE, A, RED, TEAL, HOT, WARM, BRICK, STONE, IRON, STEEL, BRASS, COAT, HIDE, ENAMEL, CREAM, GREEN, WOOD };
}
