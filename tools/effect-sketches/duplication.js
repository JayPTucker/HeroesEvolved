// Duplication's effect sketches (docs/duplication.md). Everything it draws follows five rules, so it reads as one power:
//  1. Every one of them is you: real skin, armour and held item, never tinted. The colour is only in the joins.
//  2. Citron goes out to them, coral comes home to you, cream is the join. No other colours.
//  3. Splitting unfolds: a row of flat you's, hand in hand, opens like cut paper and the last fills out into a body.
//     Folding shuts it. Nothing fades away: paper folds shut.
//  4. Footprints first. Wherever one of you is about to stand or land, its feet are on the ground before it is.
//  5. A blow is a paper fan. Each of you opens a share of it on whoever is struck; a full circle is everyone at once.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX } = K;

  // ---------------------------------------------------------------- palette (one per power)
  const CIT = rgb(0xe4f23a), CIT_D = rgb(0x8a9410), CORAL = rgb(0xff7a5c), CORAL_D = rgb(0xa8301c), CREAM = rgb(0xfff1d6), CREAM_D = rgb(0xc9b48e);
  const OUT = { c: CIT, d: CIT_D }, HOME = { c: CORAL, d: CORAL_D }, JOIN = { c: CREAM, d: CREAM_D };
  const STONE = rgb(0x7d7d80), DIRT = rgb(0x7a573a), WOOD = rgb(0x6b4a2c), PLANK = rgb(0xa07a4a), LEAF = rgb(0x3f7a33), IRON = K.IRON, STEEL = rgb(0xb9c2cc);

  const PI = Math.PI, mixN = (a, b, k) => a + (b - a) * k, wrap = a => Math.atan2(Math.sin(a), Math.cos(a)), mixA = (a, b, k) => a + wrap(b - a) * k;
  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)], right = yaw => [-Math.sin(yaw), 0, Math.cos(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const chest = (p, y = 1.05) => [p[0], p[1] + y, p[2]];
  /** Up quickly with a little too much, then settled: how paper snaps open. */
  const snap = k => { k = clamp(k, 0, 1); return 1 - (1 - k) ** 3 * Math.cos(k * 4.2); };

  // ---------------------------------------------------------------- the body: poses
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble', 'turn', 'hurt'];
  const mixPose = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = mixN(a[x] || 0, b[x] || 0, k); return r; };
  const S = {
    stand: { raiseR: 0.08, raiseL: 0.08, spreadR: 0.08, spreadL: 0.08 },
    guard: { raiseR: 0.95, raiseL: 1.2, spreadR: -0.1, spreadL: -0.1, lean: 0.12, legR: -0.35, legL: 0.35, turn: 0.35 },
    jab0: { raiseR: -0.7, raiseL: 1.2, lean: 0.06, legR: -0.45, legL: 0.3, turn: 0.75 },
    jab1: { raiseR: 1.58, raiseL: -0.5, lean: 0.24, legR: -0.6, legL: 0.55, turn: -0.5 },
    hook0: { raiseL: -0.6, raiseR: 1.1, lean: 0.06, legR: 0.35, legL: -0.4, turn: -0.75 },
    hook1: { raiseL: 1.6, spreadL: -0.25, raiseR: -0.5, lean: 0.22, legR: 0.55, legL: -0.55, turn: 0.55 },
    cut0: { raiseR: 2.75, spreadR: 0.35, raiseL: 0.7, lean: -0.1, legR: -0.4, legL: 0.3, turn: 0.55 },
    cut1: { raiseR: 0.75, spreadR: -0.35, raiseL: -0.5, lean: 0.32, legR: -0.6, legL: 0.6, turn: -0.5 },
    kick0: { raiseR: 0.7, raiseL: 0.9, lean: 0.12, legR: -0.75, legL: 0.15, turn: 0.3 },
    kick1: { raiseR: -0.7, raiseL: 1.0, spreadR: 0.5, spreadL: 0.4, lean: -0.42, legR: 1.55, legL: -0.12, turn: -0.35 },
    shove0: { raiseR: 0.5, raiseL: 0.5, lean: -0.12, legR: -0.4, legL: 0.35 },
    shove1: { raiseR: 1.6, raiseL: 1.6, lean: 0.35, legR: -0.65, legL: 0.55 },
    grab: { raiseR: 1.5, raiseL: 1.5, spreadR: -0.2, spreadL: -0.2, lean: 0.28, legR: -0.45, legL: 0.4 },
    cup: { raiseR: 0.75, raiseL: 0.75, spreadR: -0.2, spreadL: -0.2, lean: 0.55, legR: -0.3, legL: 0.5, headPitch: -0.2 },
    heave: { raiseR: 2.8, raiseL: 2.8, spreadR: 0.1, spreadL: 0.1, lean: -0.14, legR: -0.1, legL: 0.1, headPitch: -0.5 },
    point: { raiseR: 1.6, raiseL: 0.1, spreadL: 0.1, turn: -0.1 },
    call: { raiseR: 1.2, raiseL: 1.2, spreadR: 0.85, spreadL: 0.85, headPitch: -0.1 },
    hug: { raiseR: 1.1, raiseL: 1.1, spreadR: -0.5, spreadL: -0.5, lean: 0.14, headPitch: 0.25 },
    link: { spreadR: 0.62, spreadL: 0.62 },
    wide: { spreadR: 1.5, spreadL: 1.5, legR: 0.12, legL: -0.12 },
    air: { raiseR: 2.3, raiseL: 2.0, spreadR: 0.4, spreadL: 0.4, legR: 0.7, legL: -0.4 },
    sit: { raiseR: 0.45, raiseL: 0.45, legR: 1.5, legL: 1.5, headPitch: 0.35 },
    lever: { raiseR: 1.25, raiseL: 0.1, lean: 0.12, turn: -0.15 },
    pick0: { raiseR: 2.6, raiseL: 1.9, lean: -0.05, legR: -0.35, legL: 0.35 }, pick1: { raiseR: 0.95, raiseL: 0.8, lean: 0.3, legR: -0.4, legL: 0.4 },
    reel: { raiseR: 1.0, raiseL: 1.3, spreadR: 0.7, spreadL: 0.6, lean: -0.35, legR: 0.4, legL: -0.2, headPitch: -0.3 },
    brace: { raiseR: 1.35, raiseL: 1.35, spreadR: -0.35, spreadL: -0.35, lean: 0.22, legR: -0.5, legL: 0.45 },
    vault: { raiseR: 1.3, raiseL: 1.3, spreadR: 0.1, spreadL: 0.1, lean: 0.75, legR: 0.3, legL: -0.2 },
  };
  /** The pose at t from [[tick, pose], ...]: each reached on its tick, eased between. */
  const posed = (keys, t) => {
    if (t <= keys[0][0]) return keys[0][1];
    for (let i = 0; i + 1 < keys.length; i++) if (t < keys[i + 1][0]) return mixPose(keys[i][1], keys[i + 1][1], smooth(keys[i][0], keys[i + 1][0], t));
    return keys[keys.length - 1][1];
  };
  /** Pose keys for blows that land at given ticks: wind up, land, hold a beat, come back to base. */
  const blows = (base, list, from = 0) => { const k = [[from, base]]; list.forEach(([t, w, h, hold = 4, back = 10], i) => { k.push([Math.max(k[k.length - 1][0] + 0.5, t - 9), base], [t - 3, w], [t, h], [t + hold, h]); const next = list[i + 1]; if (!next || next[0] - 9 > t + hold + 2) k.push([Math.min(next ? next[0] - 9 : 1e9, t + back), base]); }); return k; };

  // ---------------------------------------------------------------- the body: drawing it whole, flat, or as an edge
  const BOX_FACES = [[0, 2, 3, 1], [4, 5, 7, 6], [0, 1, 5, 4], [2, 6, 7, 3], [0, 4, 6, 2], [1, 3, 7, 5]];
  /** The frame of a posed arm: where its hand is and how it is turned (the kit's hand leaves out roll and tumble). */
  function armAt(p, yaw, pose, side = 1) {
    const W = mm(mm(rotY(-(yaw + (pose.turn || 0))), rotX(pose.roll || 0)), rotZ(-(pose.tumble || 0))), hip = [0, 12 * PX, 0], L = mm(W, rotZ(-(pose.lean || 0)));
    const M = mm(rotX(-side * (side > 0 ? pose.spreadR || 0 : pose.spreadL || 0)), rotZ(side > 0 ? pose.raiseR || 0 : pose.raiseL || 0));
    const at = add(p, add(mv(W, hip), mv(L, sub(add([0, 22 * PX, side * 6 * PX], mv(M, [0, -9.5 * PX, 0])), hip))));
    return { at, M: mm(L, M), L, W, body: l => add(p, add(mv(W, hip), mv(L, sub(l, hip)))) };
  }
  /** A person with what they hold. d is anything with solid() and boxM(): the canvas, or one of the proxies below. */
  function person(d, kind, p, yaw, pose, item) {
    K.figure(d, kind, p, yaw + (pose.turn || 0), pose);
    if (!item) return;
    const R = armAt(p, yaw, pose, 1), G = armAt(p, yaw, pose, -1), part = (F, o, h, col) => d.boxM(add(F.at, mv(F.M, o)), h, F.M, col, 1);
    if (item === 'sword') { part(R, [0.06, 0, 0], [0.12, 0.03, 0.03], WOOD); part(R, [0.19, 0, 0], [0.03, 0.11, 0.04], rgb(0x55606b)); part(R, [0.56, 0, 0], [0.35, 0.05, 0.02], STEEL); }
    if (item === 'pick') { part(R, [0.28, 0, 0], [0.38, 0.03, 0.03], WOOD); part(R, [0.62, 0, 0], [0.045, 0.3, 0.045], STEEL); }
    if (item === 'bow') { part(G, [0, -0.02, 0], [0.42, 0.03, 0.03], WOOD); part(G, [0.42, 0.06, 0], [0.04, 0.09, 0.03], WOOD); part(G, [-0.42, 0.06, 0], [0.04, 0.09, 0.03], WOOD); }
    if (item === 'shield') part(G, [0.02, -0.1, -0.02], [0.42, 0.05, 0.3], WOOD);
    if (item === 'torch') { part(R, [0.2, 0, 0], [0.2, 0.035, 0.035], WOOD); part(R, [0.42, 0, 0], [0.05, 0.05, 0.05], rgb(0xffd27a)); }
  }
  /** Draws through f: every corner of every box is moved by it first. grow swells each box; hull keeps only the faces turned away. */
  function warped(c, f, draw, o = {}) {
    draw({
      solid: () => true,
      boxM: (at, h, M, col) => {
        const k = [], g = o.grow || 0;
        for (let i = 0; i < 8; i++) k.push(f(add(at, mv(M, [(i & 1 ? 1 : -1) * (h[0] + g), (i & 2 ? 1 : -1) * (h[1] + g), (i & 4 ? 1 : -1) * (h[2] + g)]))));
        for (const q of BOX_FACES) {
          const A = k[q[0]], B = k[q[1]], D = k[q[2]], E = k[q[3]], n = norm(cross(sub(B, A), sub(E, A)));
          if (o.hull != null && (dot(n, sub(c.camera(), A)) <= 0) !== o.hull) continue;
          const cc = o.col ? (o.unlit ? o.col : c.lit(n[0], n[1], n[2], o.col)) : c.lit(n[0], n[1], n[2], col), a = o.a == null ? 1 : o.a;
          c.quad(A, B, D, E, cc, a, a, a, a);
        }
      },
    });
  }
  const paperCol = (c, col) => mul(col, 0.62 + 0.38 * c.daylight);
  /** You, pressed as flat as paper across axis n (through p), k thick (1: whole), with a cream cut edge. edge: the colour in it. */
  function flat(c, kind, p, yaw, pose, n, k, o = {}) {
    n = norm(n);
    const mid = o.mid || p, f = q => { const d = dot(sub(q, mid), n); return sub(q, mul(n, d * (1 - k))); }, draw = d => person(d, kind, p, yaw, pose, o.item);
    if (c.solid()) {
      warped(c, f, draw);
      if (o.edge !== false) warped(c, f, draw, { grow: o.w || 0.035, hull: true, col: paperCol(c, CREAM), unlit: true });
    } else if (o.edge && o.edge.c && (o.a == null || o.a > 0.01)) {
      const a = o.a == null ? 1 : o.a;
      if (c.glow()) warped(c, f, draw, { grow: (o.w || 0.035) + 0.05, hull: true, col: o.edge.c, unlit: true, a: 0.3 * a });
      else warped(c, f, draw, { grow: (o.w || 0.035) + 0.035, hull: true, col: mixc(o.edge.c, o.edge.d, 0.35 * c.daylight), unlit: true, a: 0.7 * a });
    }
  }
  /** A coloured edge round a whole body, for the moment something goes out from it or comes home to it. */
  function rim(c, kind, p, yaw, pose, C, a, o = {}) {
    if (c.solid() || a <= 0.01) return;
    const draw = d => person(d, kind, p, yaw, pose, o.item), id = q => q;
    warped(c, id, draw, { grow: o.w || 0.055, hull: true, col: c.glow() ? C.c : mixc(C.c, C.d, 0.3 * c.daylight), unlit: true, a: (c.glow() ? (C === JOIN ? 0.12 : 0.45) : 0.85) * a });
  }

  // ---------------------------------------------------------------- Duplication's own shapes
  const vq = (c, p, col, al) => { c.v(p[0], col, al[0]); c.v(p[1], col, al[1]); c.v(p[2], col, al[2]); c.v(p[0], col, al[0]); c.v(p[2], col, al[2]); c.v(p[3], col, al[3]); };
  /** A facet of paper: lit and solid, with its own faint light so it still reads at night. */
  function facet(c, a, b, d, e, C, dark, a2 = 1) {
    if (c.solid()) { const n = norm(cross(sub(b, a), sub(e, a))), nn = n[1] < 0 ? mul(n, -1) : n, col = c.lit(nn[0], nn[1], nn[2], mixc(C.c, C.d, dark)); c.quad(a, b, d, e, mixc(col, mixc(C.c, C.d, dark), 0.45), 1, 1, 1, 1); }
    else if (c.glow()) c.quad(a, b, d, e, C.c, 0.16 * a2 * (1 - dark * 0.7), 0.16 * a2 * (1 - dark * 0.7), 0.16 * a2 * (1 - dark * 0.7), 0.16 * a2 * (1 - dark * 0.7));
  }
  /**
   * The paper chain (rule 3): flat you's hand in hand, hinged at the hands, from a to b. open 0: folded shut at a; 1: all the
   * way to b. from 0 to 1 then shuts it onto b. o: n (how many), C (its colour), kind, item, face (which side they face).
   */
  const LINK = 1.36;
  function chain(c, a, b, open, shut, o = {}) {
    const L = dist(a, b), n = o.n || Math.max(2, Math.ceil(L / 0.95)), d = norm(sub(b, a)), sd = norm(cross(d, UP)), side = o.face == null ? (dot(sub(c.camera(), lerp(a, b, 0.5)), sd) > 0 ? 1 : -1) : o.face;
    const p0 = lerp(a, b, clamp(shut, 0, 1)), p1 = lerp(a, b, clamp(open, 0, 1)), span = dist(p0, p1);
    if (span < 0.04 || open <= 0.01) return;
    const step = span / n, w = Math.max(step / 2, LINK / 2), dep = Math.sqrt(Math.max(0, w * w - step * step / 4)) * 0.75;
    for (let i = 0; i < n; i++) {
      const h0 = add(lerp(p0, p1, i / n), mul(sd, (i % 2 ? 1 : -1) * dep * 0.5 * (o.zig == null ? 1 : o.zig))), h1 = add(lerp(p0, p1, (i + 1) / n), mul(sd, (i % 2 ? -1 : 1) * dep * 0.5 * (o.zig == null ? 1 : o.zig)));
      const along = norm(sub(h1, h0)), nn = norm(cross(along, UP)), face = dot(nn, sd) * side > 0 ? nn : mul(nn, -1), mid = lerp(h0, h1, 0.5);
      const fit = clamp(dist(h0, h1) / LINK, 0.6, 1.25), lift = (o.arc || 0) * Math.sin(PI * (i + 0.5) / n);
      const pose = Object.assign({}, S.link, { spreadR: 0.62 * fit, spreadL: 0.62 * fit, legR: 0, legL: 0 }, o.pose || {});
      flat(c, o.kind || 'hero', add(mid, [0, lift, 0]), Math.atan2(face[2], face[0]), pose, face, 0.05, { edge: o.C || OUT, item: o.item, a: o.a });
    }
  }
  /** Someone filling out from flat (k 0) to whole (1), or going flat as they fold away. */
  function fill(c, kind, p, yaw, pose, k, C, o = {}) {
    if (k <= 0) return;
    if (k >= 1) { if (c.solid()) person(c, kind, p, yaw, pose, o.item); return; }
    flat(c, kind, p, yaw, pose, fwd(yaw + (pose.turn || 0)), Math.max(0.05, snap(k)), { edge: C, item: o.item, w: 0.035 * (1 - k) + 0.004, a: 1 - k });
  }
  /** One foot's print: a soft-edged block of colour on the ground. */
  function pad(c, at, yaw, hu, hv, col, a) {
    if (a <= 0.003) return;
    const u = fwd(yaw), v = right(yaw), f = 0.05, q = (x, z) => add(at, add(mul(u, x), mul(v, z)));
    vq(c, [q(-hu, -hv), q(hu, -hv), q(hu, hv), q(-hu, hv)], col, [a, a, a, a]);
    for (const [x0, z0, x1, z1, x2, z2, x3, z3] of [[-hu, -hv, hu, -hv, hu + f, -hv - f, -hu - f, -hv - f], [hu, -hv, hu, hv, hu + f, hv + f, hu + f, -hv - f], [hu, hv, -hu, hv, -hu - f, hv + f, hu + f, hv + f], [-hu, hv, -hu, -hv, -hu - f, -hv - f, -hu - f, hv + f]])
      vq(c, [q(x0, z0), q(x1, z1), q(x2, z2), q(x3, z3)], col, [a, a, 0, 0]);
  }
  /** Footprints (rule 4), a pair where a body will stand; k steps them down one foot after the other. */
  function feet(c, p, yaw, k, C = OUT, a = 1, o = {}) {
    if (c.solid() || k <= 0 || a <= 0) return;
    const y = p[1] + 0.03;
    for (const s of [1, -1]) {
      const kk = clamp(k * 2 - (s > 0 ? 0 : 1), 0, 1); if (kk <= 0) continue;
      const m = add([p[0], y, p[2]], add(mul(right(yaw), s * (o.w || 0.15)), mul(fwd(yaw), (o.stride || 0.09) * s))), g = 1.35 - 0.35 * easeOut(kk), day = c.daylight;
      if (c.soft()) { pad(c, m, yaw, 0.19 * g, 0.115 * g, mixc(C.c, C.d, 0.3 * day), 0.85 * a * kk); }
      else pad(c, m, yaw, 0.16 * g, 0.085 * g, C.c, 0.4 * a * kk);
    }
  }
  /** A line of prints walking from a to b (n pairs), stepped down as k goes 0 to 1 and lifted again as gone does. */
  function trail(c, a, b, k, gone = 0, C = OUT, al = 1) {
    if (c.solid()) return;
    const L = dist(a, b), n = Math.max(1, Math.round(L / 0.62)), yaw = yawTo(a, b);
    for (let i = 0; i < n; i++) {
      const u = (i + 0.5) / n, kk = clamp((k - u * 0.85) / 0.15, 0, 1) * (1 - clamp((gone - u * 0.85) / 0.15, 0, 1)); if (kk <= 0) continue;
      const s = i % 2 ? 1 : -1, m = add(lerp(a, b, u), add([0, 0.03, 0], mul(right(yaw), s * 0.13)));
      pad(c, m, yaw, 0.17, 0.1, c.soft() ? mixc(C.c, C.d, 0.3 * c.daylight) : C.c, (c.soft() ? 0.8 : 0.38) * kk * al);
    }
  }
  /**
   * The fan (rule 5): pleated paper snapping open round a struck spot, across axis. parts [[from, to], ...] in turns are the
   * shares opened (one for each of you that landed); k opens it, shut folds it away.
   */
  function fan(c, at, axis, r, k, shut, C, o = {}) {
    if (k <= 0 || shut >= 1) return;
    const b = basis(axis), ax = norm(axis), kk = clamp(snap(k), 0, 1.12), rr = r * (0.35 + 0.65 * kk) * (1 - 0.25 * shut), parts = o.parts || [[0, 1]], hub = rr * (o.hub || 0.12);
    for (const [f0, f1] of parts) {
      const span = (f1 - f0) * TAU, m = Math.max(3, Math.round((f1 - f0) * (o.pleats || 18))) * 2, live = span * kk * (1 - shut), a0 = f0 * TAU + (span - live) / 2 + (o.spin || 0);
      const chord0 = rr * span / m * 1.12, chord = rr * live / m, dep = 0.55 * Math.sqrt(Math.max(0, chord0 * chord0 - chord * chord));
      for (let i = 0; i < m; i++) {
        const p = j => { const s = j % 2 ? 1 : -1; return [add(on(at, b, a0 + live * j / m, hub), mul(ax, s * dep * 0.2)), add(on(at, b, a0 + live * j / m, rr), mul(ax, s * dep + (o.cup || 0) * rr))]; }, [h0, r0] = p(i), [h1, r1] = p(i + 1), dark = i % 2;
        // one colour, its folds lit and shaded; cream only on the cut edge (stripes of coral and white read as a flag)
        const D = dark ? 0.62 : 0.06, col = mixc(C.c, C.d, D + 0.12 * (1 - c.daylight)), r2 = (a, b2) => lerp(a, b2, 0.91), hi = r2(h0, r0), ho = r2(h1, r1);
        if (c.solid()) { c.quad(h0, hi, ho, h1, col, 1, 1, 1, 1); c.quad(hi, r0, r1, ho, mixc(CREAM, CREAM_D, dark ? 0.75 : 0.1), 1, 1, 1, 1); }
        else if (c.glow()) { const g = 0.16 * (o.a == null ? 1 : o.a) * (1 - 0.6 * dark); c.quad(h0, r0, r1, h1, C.c, g * 1.6, g * 0.4, g * 0.4, g * 1.6); }
      }
      if (c.soft()) { // a soft edge outside the paper, so the shape reads against bright sky
        const rim2 = j => { const s = j % 2 ? 1 : -1; return [add(on(at, b, a0 + live * j / m, rr), mul(ax, s * dep + (o.cup || 0) * rr)), add(on(at, b, a0 + live * j / m, rr * 1.12), mul(ax, s * dep + (o.cup || 0) * rr))]; };
        for (let i = 0; i < m; i++) { const [i0, o0] = rim2(i), [i1, o1] = rim2(i + 1); c.quad(i0, o0, o1, i1, C.d, 0.5, 0, 0, 0.5); }
      }
    }
  }
  /** A struck foe's answer: a fan open on the far side of the blow, one share for each of you, then folded shut. */
  function struck(c, at, dir, t0, t, C, o = {}) {
    const e = t - t0; if (e < 0 || e > 15) return;
    const n = o.of || 1, got = o.got || n, base = o.from || 0, parts = o.parts || Array.from({ length: got }, (_, i) => [(i + base) / n + 0.012, (i + base + 1) / n - 0.012]);
    fan(c, at, dir, (o.r || 0.85), clamp((e + 0.6) / 3, 0, 1), smooth(7, 14, e), C, { parts: got === 1 && n === 1 ? [[0, 1]] : parts, spin: o.spin || -PI / 2, cup: o.cup == null ? 0.18 : o.cup, pleats: o.pleats });
    if (c.glow() && e < 5) c.glowAt(at, (o.r || 0.85) * 1.1, C.c, (o.shine || 0.5) * (1 - e / 5));
    K.chips(c, at, dir, t0, t, C.c, o.chips == null ? 8 : o.chips, o.seed || 3, 14, 0.16);
  }
  /** A pleated strip laid on the ground from a to b: how a doing goes out, or a hurt comes home. k: how far along its head is, tail its end. */
  function strip(c, a, b, k, tail, C, o = {}) {
    if (k <= tail) return;
    const L = dist(a, b), d = norm(sub(b, a)), sd = norm(cross(d, UP)), w = o.w || 0.17, st = 0.24, n = Math.floor(L / st), y = 0.05;
    for (let i = 0; i < n; i++) {
      const u0 = i / n, u1 = (i + 1) / n; if (u0 > k || u1 < tail) continue;
      const near = Math.max(0, 1 - Math.abs(k - u0) * L / 1.4), h = (0.05 + 0.2 * near) * (o.h || 1), up = j => y + (j % 2 ? h : 0), A = lerp(a, b, u0), B = lerp(a, b, u1);
      const q = (p, s, j) => [p[0] + sd[0] * w * s, p[1] + up(j), p[2] + sd[2] * w * s];
      facet(c, q(A, -1, i), q(A, 1, i), q(B, 1, i + 1), q(B, -1, i + 1), C, i % 2 ? 0.62 : 0.05, 1 + near);
      if (c.solid()) for (const sg of [-1, 1]) c.quad(q(A, sg, i), q(A, sg * 1.18, i), q(B, sg * 1.18, i + 1), q(B, sg, i + 1), mixc(CREAM, CREAM_D, i % 2 ? 0.7 : 0.05), 1, 1, 1, 1);
    }
  }
  /** Hearts over a body, as only its owner sees them: n in all, full of them red, the rest hollow. */
  const HEART = ['.XX.XX.', 'XXXXXXX', 'XXXXXXX', '.XXXXX.', '..XXX..', '...X...'];
  function hearts(c, at, n, full, o = {}) {
    if (!c.solid()) return;
    const f = norm(sub(c.camera(), at)), r = norm(cross(UP, f)), u = cross(f, r), s = (o.s || 0.027), per = o.per || 5, gap = 8.2 * s;
    for (let i = 0; i < n; i++) {
      const row = Math.floor(i / per), inRow = Math.min(per, n - row * per), x0 = (i % per - (inRow - 1) / 2) * gap, y0 = row * 7.4 * s, lit = i < full, part = clamp(full - i, 0, 1);
      for (let y = 0; y < 6; y++) for (let x = 0; x < 7; x++) {
        if (HEART[y][x] !== 'X') continue;
        const on1 = lit && x < 7 * part, col = on1 ? (x === 1 && y === 1 ? CREAM : CORAL) : rgb(0x3a2622), X = x0 + (x - 3) * s, Y = y0 + (2.5 - y) * s, q = (dx, dy) => add(at, add(mul(r, X + dx * s / 2), mul(u, Y + dy * s / 2)));
        c.quad(q(-1.02, -1.02), q(1.02, -1.02), q(1.02, 1.02), q(-1.02, 1.02), col, 1, 1, 1, 1);
      }
    }
  }
  /** The ones still folded in: flat you's peeking out behind, like the leaves of a closed book. fan opens them a little. */
  function leaves(c, p, yaw, pose, n, o = {}) {
    if (n <= 0) return;
    const r = right(yaw), f = fwd(yaw), side = o.side || 1, old = o.old || (() => [p, yaw, pose]);
    for (let i = Math.ceil(n); i >= 1; i--) {
      const show = clamp(n - i + 1, 0, 1), [pp, yy, po] = old(i), off = (0.075 + (o.open || 0) * 0.09) * i * show;
      flat(c, 'hero', add(pp, add(mul(r, side * off), mul(f, -0.05 * i))), yy, po, fwd(yy + (po.turn || 0)), 0.05, { edge: o.C || JOIN, item: o.item, w: 0.022, a: o.a == null ? 0 : o.a });
    }
  }

  // ---------------------------------------------------------------- actors: someone who walks, looks and does things by the clock
  /**
   * o.at: [[tick, x, z, y], ...] (eased, or straight on if the key says so with a fifth value 1); o.look: [[from, to, point or
   * yaw], ...]; o.pose: keys for posed(); o.item, o.kind. Its walk comes from the ground it really covers.
   */
  function actor(o) {
    const at = o.at, raw = t => {
      if (t <= at[0][0]) return [at[0][1], at[0][3] || 0, at[0][2]];
      for (let i = 0; i + 1 < at.length; i++) if (t < at[i + 1][0]) { const A = at[i], B = at[i + 1], k = (t - A[0]) / (B[0] - A[0]), e = B[4] ? k : k * k * (3 - 2 * k); return [mixN(A[1], B[1], e), mixN(A[3] || 0, B[3] || 0, e) + (B[5] || 0) * 4 * k * (1 - k), mixN(A[2], B[2], e)]; }
      const Z = at[at.length - 1]; return [Z[1], Z[3] || 0, Z[2]];
    };
    const end = (o.len || Math.max(at[at.length - 1][0], ...(o.look || []).map(l => Math.min(l[1], 400)))) + 4, N = Math.ceil(end * 2), cum = [0], dirs = [];
    let yaw = o.yaw == null ? 0 : o.yaw;
    if (o.yaw == null) for (let i = 1; i < N; i++) { const d = sub(raw(i / 2), raw(0)); if (Math.hypot(d[0], d[2]) > 0.05) { yaw = Math.atan2(d[2], d[0]); break; } }
    for (let i = 0; i <= N; i++) { const a = raw(i / 2), b = raw(i / 2 + 0.5), d = Math.hypot(b[0] - a[0], b[2] - a[2]); cum.push(cum[i] + d); if (d > 0.02 && !o.stay) yaw = mixA(yaw, Math.atan2(b[2] - a[2], b[0] - a[0]), 0.45); dirs.push(yaw); }
    const table = (T, t) => { const x = clamp(t * 2, 0, T.length - 1.001), i = Math.floor(x); return [T[i], T[i + 1] == null ? T[i] : T[i + 1], x - i]; };
    const A = {
      pos: raw,
      speed: t => { const [a, b] = table(cum, t); return (b - a) * 2; },
      yaw: t => { let [a, b, k] = table(dirs, t), y = mixA(a, b, k); for (const [t0, t1, to] of o.look || []) { const w = smooth(t0, t0 + 5, t) * (1 - smooth(t1, t1 + 5, t)); if (w > 0) y = mixA(y, typeof to === 'number' ? to : yawTo(raw(t), typeof to === 'function' ? to(t) : to), w); } return y; },
      pose: t => {
        const base = o.pose ? posed(o.pose, t) : S.stand, v = A.speed(t), g = smooth(0.02, 0.12, v) * (o.gait == null ? 1 : o.gait); if (g <= 0.01) return base;
        const [a, b, k] = table(cum, t), ph = mixN(a, b, k) * (v > 0.24 ? 2.0 : 2.7) + (o.phase || 0), sw = Math.sin(ph), run = smooth(0.18, 0.4, v), amp = 0.55 + 0.5 * run, free = o.hands ? 0 : g * (1 - (o.pose ? clamp(Math.abs((base.raiseR || 0)) + Math.abs(base.raiseL || 0) - 0.2, 0, 1) : 0));
        return Object.assign({}, base, { legR: mixN(base.legR || 0, sw * amp, g), legL: mixN(base.legL || 0, -sw * amp, g), lean: (base.lean || 0) + 0.2 * run * g, raiseR: mixN(base.raiseR || 0, -sw * amp * 0.9, free), raiseL: mixN(base.raiseL || 0, sw * amp * 0.9, free) });
      },
      draw(c, t, extra, k = 1, C = OUT) { const p = raw(t), y = A.yaw(t), po = extra ? Object.assign({}, A.pose(t), extra) : A.pose(t); fill(c, o.kind || 'hero', p, y, po, k, C, { item: o.item }); return { p, yaw: y, pose: po }; },
    };
    return A;
  }
  /** One of you steps out of a: the chain opens from a to b, shuts onto b, and that body fills out. Whole at t0 + SPLIT. */
  const SPLIT = 9;
  function splitOff(c, a, b, t0, t, o = {}) {
    const e = t - t0; if (e < 0) return 0;
    if (e < SPLIT + 0.01) chain(c, a, b, easeOut(e / 4.5), smooth(4, SPLIT, e), Object.assign({ C: OUT }, o));
    feet(c, b, o.yaw || 0, clamp((e + 2) / 4, 0, 1), OUT, 1 - smooth(SPLIT + 2, SPLIT + 8, e));
    return clamp((e - 5) / 5, 0, 1);
  }
  /** One of you folds home from b to a: flat at once, then the chain shuts. Home at t0 + FOLD. */
  const FOLD = 8;
  function foldHome(c, b, a, t0, t, o = {}) {
    const e = t - t0; if (e < 0 || e > FOLD) return;
    chain(c, b, a, easeOut(e / 4), smooth(2.5, FOLD, e), Object.assign({ C: HOME }, o));
  }

  // ---------------------------------------------------------------- foes and scenery
  /** A foe: struck at each [tick, push, falls] in o.hits along o.dir, swinging at each tick in o.swings. Returns where it is. */
  function foe(c, at, yaw, t, o = {}) {
    const back = o.dir || fwd(yaw + PI), way = dot(back, fwd(yaw)) >= 0 ? 1 : -1;
    let off = 0, tumble = 0, hurt = 0, lift = 0, hit = false;
    for (const [t1, push, falls] of o.hits || []) {
      if (t < t1) continue;
      hit = true;
      const k = easeOut(clamp((t - t1) / (o.over || 13), 0, 1));
      off += push * k; hurt = Math.max(hurt, fade(t - t1, 8, 0.5, 6));
      if (falls) { tumble = way * (o.turns || 1.45) * k; lift = (o.lift || 0.5) * Math.sin(PI * k); } else tumble += way * 0.2 * fade(t - t1, 6, 1, 5);
    }
    const p = add(add(at, mul(back, off)), [0, lift, 0]), sw = (o.swings || []).reduce((m, x) => Math.max(m, t < x ? smooth(x - 8, x - 1, t) : 1 - smooth(x, x + 5, t)), 0), dn = (o.swings || []).reduce((m, x) => Math.max(m, fade(t - x, 7, 1, 5)), 0);
    const walk = o.walk && !hit ? 0.5 * Math.sin(t * 0.55 + (o.seed || 0)) : 0;
    const pose = Object.assign({ raiseR: 1.45 + 1.1 * sw - 0.7 * dn, raiseL: 1.4 + 1.0 * sw - 0.7 * dn, lean: 0.25 * dn - 0.1 * sw, legR: walk, legL: -walk, hurt, tumble, armour: o.armour }, o.pose || {});
    if (o.pose && o.pose.tumble != null) pose.tumble = o.pose.tumble + tumble;
    K.figure(c, o.kind || 'zombie', p, yaw, pose);
    return p;
  }
  function tree(c, x, z, h = 4, s = 1) {
    if (!c.solid()) return;
    c.box([x, h / 2, z], 0.3 * s, h / 2, 0.3 * s, 0, 0, 0, WOOD, 1);
    c.box([x, h + 0.4, z], 1.3 * s, 0.75, 1.3 * s, 0, 0, 0, LEAF, 1); c.box([x, h + 1.4, z], 0.8 * s, 0.5, 0.8 * s, 0, 0, 0, mul(LEAF, 1.12), 1);
  }
  const block = (c, x, y, z, col, h = 0.5) => { if (c.solid()) c.box([x, y, z], h, h, h, 0, 0, 0, mul(col, 0.92 + 0.14 * hash(x * 7 + 3, z * 13 + y * 5)), 1); };
  const scenes = [];
  const scene = s => scenes.push(s);
  const SIDE = -PI / 2;

  /** The mark over the one you're in, as friends see your name there: a slip of paper folded to a point. */
  function you(c, p, t, a = 1, y = 2.2) {
    if (!c.solid() || a <= 0.02) return;
    const at = add(p, [0, y + 0.03 * Math.sin(t * 0.2), 0]), f = norm(sub(c.camera(), at)), r = norm(cross(UP, f)), s = 0.15 * a;
    const T = at, A = add(at, add(mul(r, -s), [0, s * 1.35, 0])), B = add(at, add(mul(r, s), [0, s * 1.35, 0])), M = add(at, add(mul(f, s * 0.8), [0, s * 1.05, 0]));
    c.quad(A, M, T, T, paperCol(c, CREAM), 1, 1, 1, 1); c.quad(M, B, T, T, paperCol(c, CREAM_D), 1, 1, 1, 1);
  }
  /** Rule 5 when they strike from all round: the fan lies round the foe's middle, each share toward the one of you who landed it. */
  function ruff(c, p, froms, t0, t, C = OUT, o = {}) {
    const e = t - t0; if (e < 0 || e > 17) return;
    const n = o.of || froms.length, at = chest(p, o.y || 0.95), w = 1 / n / 2 - 0.012;
    const parts = froms.map(q => { const m = Math.atan2(q[0] - p[0], q[2] - p[2]) / TAU; return [m - w, m + w]; });
    fan(c, at, o.axis || UP, o.r || 1.3, clamp((e + 0.6) / 3, 0, 1), smooth(9, 16, e), C, { parts, cup: o.cup == null ? 0.42 : o.cup, hub: 0.24, pleats: o.pleats || 20 });
    if (c.glow() && e < 5) c.glowAt(at, 1.2, C.c, 0.4 * (1 - e / 5));
    K.chips(c, at, UP, t0, t, C.c, o.chips == null ? 10 : o.chips, o.seed || 5, 15, 0.15);
  }
  /**
   * One of you from out (when it steps out of from) to home (when it folds into to): a is its actor. Returns where it is, or null
   * when it is folded in. from and to are points, or functions of the time.
   */
  function self(c, a, t, o = {}) {
    const at = (x, tt) => typeof x === 'function' ? x(tt) : x;
    let k = 1;
    if (o.out != null) { if (t < o.out) return null; const q = a.pos(Math.max(t, o.out)); k = splitOff(c, at(o.from, t), q, o.out, t, Object.assign({ yaw: a.yaw(t), item: a.item }, o.chain || {})); if (k <= 0) return null; }
    if (o.home != null && t >= o.home) { foldHome(c, a.pos(o.home), at(o.to, t), o.home, t, Object.assign({ item: a.item }, o.chain || {})); return null; }
    return a.draw(c, t, o.extra, k);
  }
  const me = o => { const a = actor(o); a.item = o.item; return a; };
  /** When something came home at t0: a coral edge on the body, gone in a few ticks. */
  const homeRim = (c, r, t, t0, item, a = 1) => { if (r && t >= t0 && t < t0 + 9) rim(c, 'hero', r.p, r.yaw, r.pose, HOME, a * (1 - (t - t0) / 9), { item }); };
  const only = (c, idx, draw) => { let i = -1; draw({ solid: () => true, boxM: (...a) => { i++; if (idx.includes(i)) c.boxM(...a); } }); };

  // ---------------------------------------------------------------- There's more of you: the resource and the body
  const NUM = { 1: 1, 10: 2, 20: 3, 30: 4 }, SHARE = [10, 5, 10 / 3, 2.5, 2];
  scene({
    id: 'more', name: 'There\'s more of you', kind: 'The resource, and a body that grows', length: 128, night: false,
    cam: { target: [0, 1.2, 0], yaw: SIDE + 0.14, pitch: 0.1, dist: 5.2 },
    camFor(o) { return { target: [0, 1.2, 0], yaw: SIDE + 0.14, pitch: 0.12, dist: { 1: 5.2, 10: 5.4, 20: 6.8, 30: 7 }[o.lv] }; },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'At rest, the ones still folded in peek out from behind you, edged in cream like the pages of a closed book, and turn a moment after you do. Call them, and each steps out as cut paper opens: a row of flat you\'s, hand in hand, and the last one fills out into a body. It is you: your skin, your armour, what you hold. And your hearts are shared out between you, five and five, never more than you started with. One at Level 1, two at 10, three at 20, four at 30. From Level 20 one keeps watch behind you while you stand; at 30, reach for something and four more arms reach with you.',
    beats: [[0, 'The ones still folded in peek out behind you, like pages'], [6, 'They turn a moment after you'], [26, 'Footprints first, then the paper opens'], [35, 'It fills out: another of you, and half your hearts'], [66, 'All out, and every one of them is you'], [88, 'Folded home, one by one'], [100, 'Your hearts come back with them'], [108, 'And you reach']],
    build: ['A flat you is the player drawn with the pose stack scaled to a twentieth the way it faces, then again a little larger, inside out, in cream: the cut edge', 'The pages are the Reserve: their number is synced, and each is drawn at the pose you had a couple of ticks ago', 'Hearts over the others show to their owner only. The sum of them all is the player\'s health, always'],
    draw(c, t) {
      const lv = this.opt.lv, n = NUM[lv], P = [0, 0, 0], front = PI / 2 - 0.1, spots = [[1.3, 0.15], [-1.3, 0.15], [2.55, 0.5], [-2.55, 0.5]].slice(0, n);
      const outs = spots.map((_, i) => 26 + i * 7), back = spots.map((_, i) => 88 + (n - 1 - i) * 3), last = back[0] + FOLD, folded = outs.filter((x, i) => t < x || t > back[i] + FOLD - 1).length;
      const yawAt = tt => front + 0.75 * Math.sin(PI * clamp((tt - 4) / 16, 0, 1)) * Math.sin(clamp((tt - 4) / 16, 0, 1) * TAU);
      const reach = [last + 6, last + 14, last + 24], keys = [[0, S.stand], [20, S.stand], [25, S.call], [32 + n * 7, S.call], [42 + n * 7, S.stand], [80, S.stand], [86, S.call], [last - 3, S.call], [last + 1, S.hug], [reach[0], S.stand], [reach[1], S.point], [reach[2], S.stand]];
      const pose = posed(keys, t), yaw = yawAt(t);
      person(c, 'hero', P, yaw, pose);
      leaves(c, P, yaw, pose, folded, { old: i => [P, yawAt(t - 1.6 * i), posed(keys, t - 1.6 * i)] });
      if (lv >= 20 && folded === n) { // one of them keeps watch behind
        const k = smooth(0, 4, t) * (1 - smooth(19, 24, t)); if (k > 0.05) fill(c, 'hero', add(P, add(mul(right(yaw), 0.46), mul(fwd(yaw), -0.34))), yaw + PI - 0.5, S.stand, k, JOIN);
      }
      if (lv >= 30 && t > reach[0]) for (let i = 1; i <= 4; i++) { const po = Object.assign({}, posed(keys, t - i * 0.8)); po.raiseR += (i % 2 ? 0.42 : -0.42) * Math.ceil(i / 2) * smooth(reach[0], reach[1], t) * (1 - smooth(reach[1], reach[2], t)); warped(c, q => q, d => only(d, [6, 7], e => person(e, 'hero', P, yaw, po)), {}); if (!c.solid()) warped(c, q => q, d => only(d, [6, 7], e => person(e, 'hero', P, yaw, po)), { grow: 0.03, hull: true, col: CREAM, unlit: true, a: 0.5 }); }
      const share = SHARE[n];
      spots.forEach(([x, z], i) => {
        const q = [x, 0, -z], a = splitOff(c, P, q, outs[i], t, { yaw: front });
        if (t < back[i]) fill(c, 'hero', q, front, posed(keys, t - 1.5), a, OUT); else foldHome(c, q, P, back[i], t);
        if (t > outs[i] + 9 && t < back[i]) hearts(c, [x, 2.2, -z], Math.ceil(share), share);
      });
      if (t > back[n - 1] + 6 && t < last + 9) rim(c, 'hero', P, yaw, pose, HOME, 1 - smooth(last - 2, last + 9, t));
      const have = t < outs[0] + 8 ? 10 : t < back[n - 1] + 7 ? share : Math.min(10, share * (1 + back.filter(b => t > b + 7).length)); hearts(c, [0, 2.2, 0], Math.ceil(have), have);
    },
  });

  // ---------------------------------------------------------------- One of you: the rule
  const dummy = (c, x, z, t, hits) => {
    const w = hits.reduce((m, h) => m + (t >= h ? 0.35 * Math.exp(-(t - h) / 7) * Math.cos((t - h) * 0.9) : 0), 0);
    if (!c.solid()) return; const M = rotZ(-w), at = (y, o = 0) => add([x, 0, z], mv(M, [0, y, o]));
    c.boxM(at(0.7), [0.07, 0.7, 0.07], M, WOOD, 1); c.boxM(at(1.15), [0.2, 0.32, 0.26], M, rgb(0xc9a544), 1); c.boxM(at(1.15), [0.06, 0.05, 0.6], M, WOOD, 1); c.boxM(at(1.65), [0.17, 0.17, 0.17], M, rgb(0xb8923a), 1);
  };
  const RU = (() => {
    const cut = (list, d) => blows(S.guard, list.map(([x, k]) => [x + d * 0, S[k + 0], S[k + 1]]));
    const L = [[22, 'cut'], [36, 'kick'], [100, 'cut']], rest = [[0, S.stand], [10, S.stand]], keys = f => rest.concat(cut(L).filter(k => k[0] > 10)).concat(f || []);
    const Z = [4.35, 0, 0.35];
    return {
      Z, H: me({ item: 'sword', yaw: 0, at: [[0, -2.9, 0.9], [74, -2.9, 0.9], [92, 3.35, 0.95]], look: [[0, 72, 0], [86, 160, Z]], pose: keys([[116, S.guard], [122, S.call], [132, S.hug], [142, S.stand]]), len: 160 }),
      A: me({ item: 'sword', yaw: 0, at: [[0, -0.1, -0.9], [74, -0.1, -0.9], [92, 4.75, -0.85]], look: [[0, 72, 0], [86, 160, Z]], pose: keys().map(([x, p]) => [x + 0.8, p]), len: 160 }),
      B: me({ item: 'sword', yaw: 0, at: [[0, 2.6, 0.9], [64, 2.6, 0.9], [78, 2.9, 1.7], [92, 5.05, 1.25]], look: [[0, 52, 0], [54, 160, Z]], pose: keys().map(([x, p]) => [x + 0.8, p]), len: 160 }),
    };
  })();
  scene({
    id: 'rule', name: 'One of you', kind: 'The rule the whole power is made of', length: 150, night: false,
    cam: { target: [1.1, 0.9, 0], yaw: SIDE + 0.1, pitch: 0.34, dist: 7.9 },
    about: 'What you do, they all do: a strip of folded paper runs from your feet to theirs, and three swords fall in the same instant. What happens to any of them happens to you: a zombie gets to the far one, and the hurt runs home along the ground and you feel it. Their feet are their own, so they are round it before you\'ve finished turning. One blow, from three sides, and a full circle of paper opens: nobody missed. Then they fold in, and bring home what hearts they have left.',
    beats: [[0, 'Three of you, and ten hearts between you'], [16, 'What you do runs out to them'], [22, 'Three swords, one blow'], [36, 'Whatever you do'], [62, 'Something gets to the far one'], [66, 'And it runs home to you'], [78, 'They spread out round it, each to a side. Footprints first'], [100, 'All at once: a full circle, so everyone landed'], [120, 'Folded in, with the hearts they have left']],
    build: ['Your own blow is the event. Each body in reach lands on that same tick, and the server deals one sum', 'The one you are in winds up first; the others follow two ticks behind, and all land together', 'The strips are drawn only for the one whose power it is'],
    draw(c, t) {
      const { H, A, B, Z } = RU, hits = [22, 36, 100], bit = 65;
      const zp = lerp([9.2, 0, 0.4], Z, smooth(40, 60, t));
      const hF = 118;
      const h = H.draw(c, t, null), a = self(c, A, t, { home: hF, to: tt => H.pos(tt) }), b = self(c, B, t, { home: hF + 4, to: tt => H.pos(tt) });
      you(c, h.p, t, 1, 2.45);
      [[-1.75, 0.9], [1.05, -0.9], [3.75, 0.9]].forEach(([x, z], i) => { const gone = i === 2 ? smooth(44, 50, t) : 0; if (gone < 1) { if (i === 2 && t > 44) return; dummy(c, x, z, t, hits.slice(0, 2)); } });
      for (const x of hits.slice(0, 2)) {
        const e = t - x;
        for (const q of [A, B]) if (e > -6 && e < 8) strip(c, add(H.pos(t), [0.3, 0, 0]), q.pos(t), clamp((e + 6) / 6, 0, 1), clamp((e - 1) / 6, 0, 1), OUT);
        [[-1.75, 0.9], [1.05, -0.9], [3.75, 0.9]].forEach(([dx, dz], i) => struck(c, [dx + 0.12, 1.2, dz], [1, 0.05, 0.25], x, t, OUT, { of: 3, got: 1, from: i, r: 0.75, seed: i + 3 }));
      }
      foe(c, zp, t < 80 ? PI : PI - 0.2, t, { walk: t > 40 && t < 60, swings: [65, 90], hits: [[100, 0.5, true]], dir: [0.4, 0, -0.9], lift: 0.7 });
      if (b) rim(c, 'hero', b.p, b.yaw, b.pose, HOME, fade(t - bit, 10, 0.5, 9), { item: 'sword' });
      for (const q of [H, A]) if (t > bit && t < bit + 16) strip(c, B.pos(bit), q.pos(t), clamp((t - bit) / 7, 0, 1), clamp((t - bit - 6) / 8, 0, 1), HOME);
      homeRim(c, h, t, bit + 7, 'sword'); homeRim(c, a, t, bit + 7, 'sword'); homeRim(c, h, t, hF + 7, 'sword'); homeRim(c, h, t, hF + 11, 'sword');
      for (const q of [H, A, B]) feet(c, q.pos(92), yawTo(q.pos(92), Z), clamp((t - 74) / 5, 0, 1), OUT, 1 - smooth(92, 97, t));
      if (t >= 100) ruff(c, Z, [H, A, B].map(q => q.pos(100)), 100, t);
      const third = 10 / 3, hb = t < bit ? third : third - 2;
      if (t < 150) { const mine = t < hF + 7 ? third : t < hF + 11 ? 2 * third : 2 * third + hb; hearts(c, add(h.p, [0, 2.18, 0]), Math.ceil(t < hF + 7 ? third : mine + 0.01), mine); if (a) hearts(c, add(a.p, [0, 2.18, 0]), 4, third); if (b) hearts(c, add(b.p, [0, 2.18, 0]), 4, hb); }
    },
  });

  // ---------------------------------------------------------------- Told nothing, told one thing
  const FE = (() => {
    const F1 = [1.0, 0, -0.6], F2 = [5.0, 0, 0.9], ring = (F, a, r = 1.2) => [F[0] + Math.cos(a) * r, F[2] + Math.sin(a) * r], g = blows(S.guard, [[34, S.jab0, S.jab1], [48, S.kick0, S.kick1], [92, S.hook0, S.hook1], [106, S.jab0, S.jab1]]);
    const go = (z0, a1, a2, d) => me({ yaw: 0, at: [[0, -4.6 + d * 0.3, z0], [6 + d, -4.6 + d * 0.3, z0], [26 + d, ...ring(F1, a1)], [60 + d, ...ring(F1, a1)], [82 + d, ...ring(F2, a2)]], look: [[14, 60, F1], [64, 200, F2]], pose: [[0, S.stand], [14, S.stand]].concat(g.filter(k => k[0] > 14).map(([x, p]) => [x + (d ? 0.8 : 0), p])), len: 140 });
    return { F1, F2, W: [go(0.5, PI, PI, 0), go(-1.3, PI + 2.1, PI + 2.1, 3), go(2.0, PI - 2.1, PI - 2.1, 3)],
      H: me({ yaw: -0.2, item: 'sword', at: [[0, -3.4, 1.3], [58, -3.4, 1.3], [78, 1.2, 1.1], [92, 3.2, 0.9]], look: [[8, 40, [-0.4, 0, -2.6]], [44, 60, [1.8, 0, 0.9]], [84, 200, [6, 0, 0.9]]], pose: [[0, S.stand], [6, S.stand], [10, S.point], [28, S.point], [34, S.stand]].concat(blows(S.guard, [[102, S.cut0, S.cut1], [116, S.kick0, S.kick1]]).filter(k => k[0] > 40)), len: 140 }),
      L: me({ yaw: 0, item: 'sword', at: [[0, -3.9, -0.2], [14, -3.9, -0.2], [38, -0.35, -2.05]], look: [[36, 300, [0.6, 0, -2.6]]], pose: [[0, S.stand], [38, S.stand], [44, S.lever], [200, S.lever]], len: 140 }) };
  })();
  scene({
    id: 'told', name: 'Told nothing, told one thing', kind: 'How you command several bodies with no spare keys', length: 128, night: false,
    cam: { target: [1.4, 0.9, 0], yaw: SIDE + 0.12, pitch: 0.44, dist: 8.2 },
    options: [{ key: 'v', label: 'You', start: 0, values: [['look', 'Just fight'], ['send', 'Hold Step Out: go there']] }],
    about: 'There\'s only one order, and most of the time you don\'t need it. Just fight, and their feet do the thinking: they spread out round whoever you\'re looking at, one to each side, and when you look at somebody else they go round that one instead. Their hands wait for yours. Hold Step Out and look, and a strip of paper runs to the place: one of them follows it and keeps to it. That one has stopped copying you, so it won\'t let go of a lever because you swung a sword.',
    beats: [[0, 'You look at one of them'], [12, 'They go round it, one to each side'], [34, 'You strike, so they strike'], [60, 'You look at the other'], [66, 'And round that one they go'], [92, 'All at once again']],
    beatsBy: { send: [[0, 'A shut door, and a lever a long way from it'], [8, 'You look at the lever and hold Step Out'], [14, 'One of you follows the strip'], [44, 'It pulls, and holds on'], [50, 'The door opens'], [60, 'You go through'], [102, 'You fight. It keeps its hands where they are'], [120, 'The door is still open']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The feet are Peter\'s ally AI and nothing else of it: circle to a free side, step off a landing spot, follow through doors', 'A posted body is marked on the server; the owner\'s hands skip it', 'Paths are looked for every 10 ticks, never every tick'],
    stage(c, o) { if (o.v !== 'send' || !c.solid()) return; for (let z = -5; z <= 2; z++) for (let y = 0; y < 3; y++) if (!(z === 1 && y < 2)) block(c, 1.9, y + 0.5, z - 0.1, STONE); block(c, 0.75, 0.5, -2.6, STONE); },
    draw(c, t) {
      if (this.opt.v === 'send') {
        const { H, L } = FE, open = smooth(48, 54, t), pull = smooth(41, 45, t);
        const h = H.draw(c, t); you(c, h.p, t);
        strip(c, add(H.pos(0), [0.3, 0, -0.3]), [-0.3, 0, -2.0], clamp((t - 8) / 9, 0, 1), clamp((t - 24) / 14, 0, 1), OUT); feet(c, L.pos(60), yawTo(L.pos(60), [0.6, 0, -2.6]), clamp((t - 14) / 6, 0, 1), OUT, 1 - smooth(38, 44, t));
        L.draw(c, t);
        if (c.solid()) { const M = rotZ(mixN(0.6, -0.6, pull)); c.boxM(add([0.22, 0.95, -2.35], mv(M, [0, 0.16, 0])), [0.035, 0.2, 0.035], M, WOOD, 1); c.box([0.22, 0.92, -2.35], 0.05, 0.1, 0.12, 0, 0, 0, STONE, 1); }
        if (c.solid()) { const a = -open * PI / 2; c.boxM(add([1.65, 1.0, 0.4], mv(rotY(-(PI / 2 + a)), [0.5, 0, 0])), [0.5, 1.0, 0.06], rotY(-(PI / 2 + a)), rgb(0xb9bdc2), 1); }
        const z = [4.6, 0, 0.9]; foe(c, lerp([6.4, 0, 0.6], z, smooth(70, 94, t)), PI, t, { walk: t > 70 && t < 94, swings: [98], hits: [[102, 0.4], [116, 1.6, true]], dir: [1, 0, -0.1] });
        struck(c, [4.75, 1.25, 0.9], [1, 0.1, 0.4], 102, t, OUT, { of: 2, got: 1 }); struck(c, [5.1, 1.25, 0.9], [1, 0.1, 0.4], 116, t, OUT, { of: 2, got: 1, from: 1 });
        return;
      }
      const { F1, F2, W } = FE, P = W.map(w => w.draw(c, t)); you(c, P[0].p, t);
      W.forEach((w, i) => { feet(c, w.pos(40), yawTo(w.pos(40), F1), clamp((t - 8 - i * 2) / 6, 0, 1), OUT, 1 - smooth(26, 32, t)); feet(c, w.pos(95), yawTo(w.pos(95), F2), clamp((t - 62 - i * 2) / 6, 0, 1), OUT, 1 - smooth(82, 88, t)); });
      foe(c, F1, t < 60 ? PI + 0.4 * Math.sin(t * 0.16) : PI, t, { swings: [30], hits: [[34, 0.1], [48, 0.5, true]], dir: [0.2, 0, -1], lift: 0.7 });
      foe(c, F2, PI + 0.3 * Math.sin(t * 0.12), t, { swings: [88], hits: [[92, 0.1], [106, 0.5, true]], dir: [0.5, 0, 0.8], lift: 0.7, seed: 4 });
      for (const [F, a, b] of [[F1, 34, 48], [F2, 92, 106]]) { const fr = W.map(w => w.pos(a)); ruff(c, F, fr, a, t); ruff(c, F, fr, b, t, OUT, { r: 1.4 }); }
    },
  });

  // ---------------------------------------------------------------- Step Out
  const SO = {
    tap: { H: me({ item: 'sword', yaw: 0, at: [[0, -1.0, -0.35], [24, -1.0, -0.35], [32, -0.1, -0.4]], look: [[30, 200, [1.1, 0, 0]]], pose: [[0, S.guard], [6, S.guard], [10, { raiseL: 1.4, spreadL: 0.9, lean: 0.05, legR: -0.2, legL: 0.3, turn: 0.4 }], [18, S.guard]].concat(blows(S.guard, [[42, S.cut0, S.cut1]]).slice(1)), len: 90 }),
      A: me({ item: 'sword', yaw: 0, at: [[0, -2.25, 0.75], [22, -2.25, 0.75], [30, 0.7, 1.55], [37, 2.3, 0.45]], look: [[26, 200, [1.1, 0, 0]]], pose: [[0, { raiseR: 1.3, spreadR: 0.8, legR: 0.4, legL: -0.4, lean: 0.12 }], [20, S.guard]].concat(blows(S.guard, [[42, S.cut0, S.cut1]]).slice(1)), len: 90 }) },
    run: { H: me({ yaw: 0, at: [[0, -7, 0.1], [22, -1.4, 0.1, 0, 1], [25, -1.05, 0.1]], look: [[0, 200, 0]], pose: [[0, S.stand], [21, S.stand], [24, { raiseR: 1.3, raiseL: 0.4, lean: -0.2, legR: 0.7, legL: -0.25 }], [36, S.stand]], len: 90 }),
      A: me({ yaw: 0, at: [[0, -7, 0.1], [22, -1.4, 0.1, 0, 1], [34, 2.6, 0.1, 0, 1], [42, 3.9, 0.1]], look: [[0, 200, 0]], pose: [[0, S.stand], [24, S.stand], [30, { raiseR: 0.6, raiseL: -0.6, turn: -0.8, lean: 0.35 }], [38, { raiseR: 0.6, raiseL: -0.6, turn: -0.8, lean: 0.35 }], [48, S.guard]], gait: 1, len: 90 }) },
  };
  scene({
    id: 'stepout', name: 'Step Out', kind: 'Core move, Level 1', length: 84, night: false,
    cam: { target: [0.2, 1.0, 0], yaw: SIDE + 0.2, pitch: 0.24, dist: 6 },
    camFor(o) { return o.v === 'up' ? { target: [0.6, 2.3, 0], yaw: SIDE + 0.3, pitch: 0.06, dist: 8.6 } : o.v === 'run' ? { target: [0.6, 1.0, 0], yaw: SIDE + 0.16, pitch: 0.2, dist: 8 } : o.v === 'sit' ? { target: [0.6, 0.9, 0], yaw: SIDE + 0.2, pitch: 0.28, dist: 8 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: another of you'], ['up', 'In the air: off your own shoulders'], ['run', 'Sprinting: it keeps running'], ['sit', 'Sneaking: leave one here']] }],
    about: 'Another of you steps out: shoulder first, then hip, pushing off your hand. It brings half your hearts with it, and goes round the back by itself. Jump first and it opens out under you: you plant a foot on your own shoulder and go up again. Sprint, and when you stop, it doesn\'t. Sneak, and it sits down where you were and keeps quite still, and nothing hunts it.',
    beats: [[0, 'One of you, one zombie'], [10, 'Footprints, and the paper opens'], [19, 'Two of you'], [24, 'It goes round the back on its own feet'], [42, 'You strike, so it does'], [46, 'Half a fan each: a full circle']],
    beatsBy: {
      up: [[0, 'A ledge too high to jump to'], [8, 'Jump'], [15, 'Another of you opens out underneath'], [21, 'A foot on your own shoulder'], [23, 'And up again'], [36, 'On the ledge'], [44, 'The other lands on its feet and looks up']],
      run: [[0, 'Flat out'], [20, 'You stop'], [22, 'It doesn\'t'], [33, 'Shoulder first'], [40, 'Off its feet, and you never touched it']],
      sit: [[0, 'Crouched'], [10, 'It opens out behind you and sits down'], [26, 'You walk away'], [44, 'A zombie goes right by it'], [60, 'Quite still'], [70, 'It looks up when it\'s safe to']],
    },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The chain is one piece with two ends bound to the two bodies, so it follows them if they move', 'The body is put in the world on the tick it fills out, never before', 'A sitting body is left out of every monster\'s target search until it moves'],
    stage(c, o) { if (o.v === 'up') for (let x = 0; x < 3; x++) for (let z = -2; z < 2; z++) for (let y = 0; y < 5; y++) { block(c, 2.5 + x, y + 0.5 - 0.02, z + 0.5, y === 4 ? rgb(0x5a8f3a) : STONE); } },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const Z = [1.1, 0, 0], { H, A } = SO.tap, h = H.draw(c, t); you(c, h.p, t);
        const a = self(c, A, t, { out: 9, from: tt => H.pos(tt) });
        feet(c, A.pos(50), yawTo(A.pos(50), Z), clamp((t - 22) / 5, 0, 1), OUT, 1 - smooth(34, 40, t));
        foe(c, Z, PI + 0.25 * Math.sin(t * 0.1), t, { swings: [30], hits: [[42, 0.5, true]], dir: [0.3, 0, 1], lift: 0.6 });
        ruff(c, Z, [H.pos(42), A.pos(42)], 42, t); void a; return;
      }
      if (v === 'run') {
        const { H, A } = SO.run, h = H.draw(c, t); you(c, h.p, t);
        if (t > 21) { const p = A.pos(t), k = smooth(21, 24, t); if (t < 27) chain(c, H.pos(t), p, 1, smooth(23, 27, t), { n: 3 }); if (k > 0) A.draw(c, t, null, k); }
        trail(c, [-0.6, 0, 0.1], [2.4, 0, 0.1], smooth(20, 27, t), smooth(26, 35, t));
        foe(c, [3.35, 0, 0.1], PI, t, { swings: [30], hits: [[34, 2.8, true]], dir: [1, 0, 0], lift: 0.9 }); struck(c, [3.3, 1.2, 0.1], [1, 0.1, 0.3], 34, t, OUT, { r: 1 });
        return;
      }
      if (v === 'sit') {
        const B = [-0.7, 0, 0.3], w = [[0, B], [20, B], [60, [-6, 0, 2.2]]], p = t < 24 ? B : lerp(B, [-6.5, 0, 1.8], clamp((t - 24) / 44, 0, 1)), st = Math.sin((t - 24) * 0.5) * (t > 24 && t < 68 ? 0.55 : 0);
        void w; person(c, 'hero', p, t < 20 ? 0 : mixA(0, PI - 0.2, smooth(18, 25, t)), t < 24 ? mixPose(S.stand, { lean: 0.35, legR: 0.35, legL: -0.45, raiseR: 0.3, raiseL: 0.3 }, 1 - smooth(18, 24, t)) : { legR: st, legL: -st, raiseR: -st, raiseL: st, lean: 0.08 }); you(c, p, t);
        const q = [0.4, 0, -0.5], k = splitOff(c, B, q, 9, t, { yaw: 0.2 }), sit = smooth(18, 24, t), up = smooth(70, 76, t);
        if (k > 0) fill(c, 'hero', [q[0], -0.62 * sit, q[2]], 0.2, mixPose(S.stand, Object.assign({}, S.sit, { headPitch: 0.35 - 0.5 * up }), sit), k, OUT);
        const zx = mixN(6.4, -4.4, clamp((t - 26) / 56, 0, 1)); foe(c, [zx, 0, -1.7], PI, t, { walk: true }); return;
      }
      // in the air: off your own shoulders
      const X = 1.1, y = t < 8 ? 0 : t < 22 ? 1.45 * Math.sin(PI * clamp((t - 8) / 22, 0, 0.62) / 0.98) : 0, y1 = 1.42, up = clamp((t - 22) / 15, 0, 1), hy = t < 22 ? y : mixN(y1, 5, up) + 1.5 * Math.sin(PI * up), hx = t < 22 ? 0.4 * smooth(8, 22, t) + 0.3 : mixN(0.7, 3.1, smooth(0.35, 1, up));
      const pose = posed([[0, S.stand], [5, { lean: 0.35, legR: 0.4, legL: -0.4, raiseR: -0.5, raiseL: -0.5 }], [11, S.air], [18, { raiseR: 1.2, raiseL: 1.2, legR: 0.9, legL: -0.1, spreadR: 0.5, spreadL: 0.5 }], [22, { raiseR: -0.3, raiseL: -0.3, legR: 0.15, legL: -0.5, lean: 0.2 }], [27, S.air], [35, S.air], [38, { lean: 0.4, legR: 0.5, legL: -0.5, raiseR: 0.4, raiseL: 0.4 }], [48, S.stand]], t);
      person(c, 'hero', [hx, hy, 0], 0, pose); you(c, [hx, hy, 0], t);
      // the lower one: it opens out in the air, is stepped on, drops and lands
      const e = t - 14, drop = t < 22 ? 0 : easeIn(clamp((t - 22) / 7, 0, 1)), ly = Math.max(0, 0.35 * (1 - drop) - 0.1 * smooth(21, 23, t) * (1 - drop));
      if (e > 0) { const p = [0.75, ly, 0]; if (e < 6) chain(c, [hx, hy, 0], p, easeOut(e / 3), smooth(2, 6, e), { n: 2 }); fill(c, 'hero', p, 0, posed([[14, S.cup], [21, { raiseR: 0.7, raiseL: 0.7, lean: 0.1, legR: 0.4, legL: -0.4 }], [23, { raiseR: 1.0, raiseL: 1.0, lean: 0.3, legR: 0.7, legL: -0.5 }], [30, { lean: 0.35, legR: 0.4, legL: -0.4 }], [40, { headPitch: -0.6, raiseR: 0.1, raiseL: 0.1 }]], t), clamp((e - 2) / 4, 0, 1), OUT); }
      if (t > 21 && t < 34) struck(c, [0.72, 1.5, 0], [0.1, 1, 0.1], 22, t, OUT, { r: 0.75, chips: 4, cup: 0.05 });
      feet(c, [X - 0.35, 0, 0], 0, clamp((t - 22) / 4, 0, 1), OUT, 1 - smooth(29, 36, t)); feet(c, [3.1, 4.98, 0], 0, clamp((t - 24) / 5, 0, 1), OUT, 1 - smooth(37, 43, t));
    },
  });

  // ---------------------------------------------------------------- All Together
  const round = (F, a, r) => [F[0] + Math.cos(a) * r, F[2] + Math.sin(a) * r];
  const TG = (() => {
    const F = [0.7, 0, 0], late = k => k.map(([x, p]) => [x + 0.8, p]);
    const go = (x0, z0, a, i) => me({ item: 'sword', yaw: 0, at: [[0, x0, z0], [5 + i, x0, z0], [22 + i, ...round(F, a, 1.25)]], look: [[12, 300, F]], pose: (i ? late : k => k)(blows(S.guard, [[30, S.cut0, S.cut1], [54, i === 1 ? S.hook0 : S.kick0, i === 1 ? S.hook1 : S.kick1]])), len: 90 });
    const W = z => me({ yaw: 0, at: [[0, -6.6, 0.1], [36, 4.0, 0.1, 0, 1], [44, 4.7, 0.1]].map(k => { k[2] += z; return k; }), look: [[0, 300, 0]], pose: [[0, { spreadR: 0.3, spreadL: 0.3 }], [10, S.link], [22, S.link], [25, Object.assign({}, S.link, { lean: 0.35 })], [40, Object.assign({}, S.link, { lean: 0.3 })], [50, S.stand]], hands: true, phase: z, len: 90 });
    return { F, tap: [go(-2.9, 0.2, PI + 0.1, 0), go(-2.5, -1.8, PI + 2.25, 1), go(-2.0, 1.9, PI - 2.35, 2)], line: [W(0), W(-1.32), W(1.32)] };
  })();
  scene({
    id: 'together', name: 'All Together', kind: 'Core move, Level 1', length: 88, night: false,
    cam: { target: [0.3, 0.95, 0], yaw: SIDE + 0.12, pitch: 0.34, dist: 6.6 },
    camFor(o) { return o.v === 'pin' ? { target: [2.5, 1.2, 0], yaw: SIDE + 0.16, pitch: 0.2, dist: 8.2 } : o.v === 'air' ? { target: [0.4, 1.6, 0], yaw: SIDE + 0.12, pitch: 0.16, dist: 7.6 } : o.v === 'line' ? { target: [0.3, 0.9, 0], yaw: SIDE + 0.42, pitch: 0.32, dist: 8.4 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: everyone, at once'], ['pin', 'Hold: an arm and a leg each'], ['air', 'In the air: thrown down'], ['line', 'Sprinting: shoulder to shoulder']] }],
    about: 'One blow, from every side, in one instant. Each of you that lands opens a share of the fan, and a full circle means nobody missed. Hold it, and you pile in instead: one of you to each arm and leg, and when you let go you all throw it where you\'re looking. In the air, one of you throws the other down, heels first. Sprinting, you link arms, and the line sweeps up whatever\'s in front.',
    beats: [[0, 'Three of you, one brute in iron'], [8, 'Round it, each to a side'], [30, 'One blow. A full circle: nobody missed'], [46, 'A longer wind-up'], [54, 'And off its feet']],
    beatsBy: {
      pin: [[0, 'You go for it, and so do they'], [18, 'One to each arm and leg'], [30, 'It kicks. It isn\'t going anywhere'], [46, 'Back...'], [55, '...and away'], [73, 'Into its friends']],
      air: [[0, 'Up'], [9, 'Another of you opens out from your hands'], [14, 'Round once by the wrists'], [22, 'Thrown'], [27, 'Heels first'], [38, 'You land after it']],
      line: [[0, 'Running'], [5, 'One opens out on your left, one on your right'], [14, 'Arms linked'], [25, 'Whatever\'s in front goes with you'], [40, 'And you stop, and they don\'t']],
    },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['One sum per foe on one tick: a blow, and half a blow more for each of you past the first', 'Held foes go in the shared Captives; a boss is only slowed', 'The ring of places is the same one the ally AI walks to, so the drawing and the hits agree'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'line') {
        const L = TG.line, h = L[0].draw(c, t); you(c, h.p, t);
        for (const i of [1, 2]) self(c, L[i], t, { out: 4 + i, from: tt => L[0].pos(tt), chain: { n: 2 } });
        [[1.5, -1.25], [1.9, 0.15], [1.45, 1.4]].forEach(([x, z], i) => {
          const hit = 25.5 + (x - 1.5) * 3.2, cx = t < hit ? x : L[0].pos(Math.min(t, 43))[0] + 0.75, e = clamp((t - 43) / 10, 0, 1), k = smooth(hit, hit + 7, t);
          if (t < hit) foe(c, [x, 0, z], PI, t, { swings: [24], seed: i }); else K.figure(c, 'zombie', [cx + 1.5 * easeOut(e), 0.25 * k * (1 - e) + 0.5 * Math.sin(PI * e), z], PI, { tumble: -0.75 * k - 0.85 * easeOut(e), raiseR: 1.9, raiseL: 2.1, legR: 0.5 * Math.sin(t * 0.6 + i), legL: -0.5 * Math.sin(t * 0.6 + i), hurt: fade(t - hit, 9, 0.5, 7) });
          struck(c, [cx - 0.15, 1.15, z], [1, 0.12, 0], hit, t, OUT, { of: 3, got: 1, from: i, r: 1.05, seed: i });
        });
        return;
      }
      if (v === 'air') {
        const F = [2.3, 0, 0], y = t < 5 ? 0 : t < 15 ? 3.1 * easeOut((t - 5) / 10) : t < 25 ? 3.1 + 0.1 * Math.sin((t - 15) / 10 * PI) : Math.max(0, 3.1 * (1 - easeIn(clamp((t - 25) / 13, 0, 1)))), x = mixN(-1.3, 0.1, smooth(5, 16, t)), p = [x, y, 0], sp = TAU * smooth(12, 22, t);
        const pose = posed([[0, S.stand], [4, { lean: 0.35, legR: 0.4, legL: -0.4, raiseR: -0.5, raiseL: -0.5 }], [9, { raiseR: 1.6, raiseL: 1.6, legR: 0.5, legL: -0.3 }], [20, { raiseR: 1.5, raiseL: 1.5, legR: 0.3, legL: -0.5, lean: -0.15 }], [23, { raiseR: 1.0, raiseL: 1.0, legR: 0.2, legL: -0.8, lean: 0.5 }], [32, S.air], [38, { lean: 0.45, legR: 0.6, legL: -0.6, raiseR: 0.3, raiseL: 0.3 }], [50, S.stand]], t), yaw = t < 23 ? sp : 0;
        person(c, 'hero', p, yaw, pose); you(c, p, t);
        const HAND = add(p, add([0, 1.35, 0], mul(fwd(yaw), 0.75)));
        if (t >= 9 && t < 22) { // swung by the wrists: hands to hands, feet out
          const k = smooth(9, 13, t), out = smooth(11, 18, t); fill(c, 'hero', add(HAND, add(mul(fwd(yaw), 0.55 + 0.7 * out), [0, -1.9 + 1.2 * out, 0])), yaw + PI, { raiseR: 2.4, raiseL: 2.4, tumble: 1.35 * out, legR: 0.12, legL: -0.12 }, k, OUT);
        } else if (t >= 22) {
          const e = clamp((t - 22) / 5, 0, 1), q = lerp(add(HAND, [1.1, -0.6, 0]), [F[0], 0.55, 0], easeIn(e) * 0.5 + e * 0.5), dn = smooth(28, 32, t);
          person(c, 'hero', [q[0], mixN(q[1], 0, dn), q[2]], 0, posed([[22, { tumble: -0.9, legR: 1.0, legL: 0.9, raiseR: 0.7, raiseL: 0.7 }], [27, { tumble: -0.35, legR: 0.7, legL: 0.6, spreadR: 0.9, spreadL: 0.9 }], [32, { lean: 0.5, legR: 0.7, legL: -0.5, spreadR: 0.8, spreadL: 0.8 }], [44, S.stand]], t));
          if (t < 30) feet(c, F, 0, clamp((t - 20) / 4, 0, 1), OUT, 1 - smooth(26, 30, t), { w: 0.2 });
        }
        foe(c, F, PI, t, { hits: [[27, 0.35, true]], dir: [1, 0, 0], lift: 0.05, over: 5 });
        foe(c, [4.1, 0, -0.7], PI, t, { hits: [[28, 0.9, true]], dir: [1, 0, -0.3], lift: 0.5, seed: 3 });
        if (t >= 27) { ruff(c, F, [[F[0] - 1, 0, 0.6], [F[0] + 1, 0, -0.6]], 27, t, OUT, { y: 0.12, r: 1.9, cup: 0.28, chips: 16 }); }
        return;
      }
      if (v === 'pin') {
        const F = [0, 0, 0], sx = t < 46 ? 0 : t < 52 ? -0.55 * smooth(46, 52, t) : mixN(-0.55, 0.75, smooth(52, 56, t)), held = smooth(18, 26, t), kick = held * (1 - smooth(46, 52, t));
        const spots = [[-0.62, 0.74], [-0.7, -0.74], [0.62, -0.72], [0.66, 0.72]], from = [[-3.0, 0.7], [-3.2, -0.8], [-2.4, -2.1], [-2.2, 2.0]];
        spots.forEach(([sxx, sz], i) => {
          const d = i ? 1.2 : 0, k = smooth(3 + d, 16 + d, t), run = Math.sin(t * 1.05 + i) * 0.9 * fade(t - 3 - d, 14, 3, 4), wide = i >= 2 ? Math.sign(sz) * 0.9 * Math.sin(PI * k) : 0, q = [mixN(from[i][0], sxx + (t < 46 ? 0 : sx * 0.8), k), 0, mixN(from[i][1], sz, k) + wide];
          const inward = yawTo(q, [q[0] * 0.4, 0, 0]), yaw = t < 14 ? yawTo(q, [sxx * 0.5, 0, sz * 0.4]) : mixA(inward, 0, smooth(42, 49, t));
          const pose = posed([[0, S.stand], [14, S.grab], [20, S.grab], [27, { raiseR: 2.75, raiseL: 2.75, lean: -0.04, legR: -0.3, legL: 0.3, headPitch: -0.4 }], [44, { raiseR: 2.75, raiseL: 2.75, lean: -0.04, legR: -0.3, legL: 0.3, headPitch: -0.4 }], [51, { raiseR: 3.05, raiseL: 3.05, lean: -0.3, legR: -0.45, legL: 0.5, headPitch: -0.3 }], [56, { raiseR: 2.0, raiseL: 2.0, lean: 0.42, legR: -0.75, legL: 0.65 }], [62, { raiseR: 2.0, raiseL: 2.0, lean: 0.36, legR: -0.7, legL: 0.6 }], [74, S.stand]], t - (i ? 0.6 : 0));
          if (t < 16) { pose.legR = run; pose.legL = -run; } else pose.raiseR += 0.14 * kick * Math.sin(t * 0.9 + i * 2);
          person(c, 'hero', q, yaw, pose); if (!i) you(c, q, t);
          feet(c, [sxx, 0, sz], inward, clamp((t - 6 - d) / 6, 0, 1), OUT, 1 - smooth(14, 19, t));
        });
        const e = clamp((t - 55.5) / 18, 0, 1), fly = t > 55.5, x = fly ? mixN(0.7, 7.3, e) : sx, y = fly ? mixN(1.4, 0, e) + 1.5 * Math.sin(PI * Math.min(1, e * 1.02)) * (1 - 0.2 * e) : 1.4 * held + 0.05 * kick * Math.sin(t * 0.8);
        const leg = 0.6 * Math.sin(t * 0.95) * (kick + (fly ? 0.8 : 0));
        if (e < 1) K.figure(c, 'zombie', [x, Math.max(0, y), 0], PI, { tumble: -PI / 2 * held, raiseR: mixN(1.45, 1.5, held), raiseL: 1.4, spreadR: 0.9 * held, spreadL: 0.9 * held, legR: leg, legL: -leg, roll: 0.16 * kick * Math.sin(t * 0.7) });
        else foe(c, [7.3, 0, 0], PI, t, { hits: [[73, 0.8, true]], dir: [1, 0, 0], lift: 0.15, pose: { tumble: -PI / 2 + 1.45 * 0 } });
        foe(c, [7.2, 0, -0.7], PI, t, { walk: true, hits: [[73, 1.5, true]], dir: [1, 0, -0.5], seed: 1 }); foe(c, [7.4, 0, 0.8], PI, t, { walk: true, hits: [[73.5, 1.3, true]], dir: [1, 0, 0.5], seed: 2 });
        ruff(c, F, spots.map(([a, b]) => [a, 0, b]), 20, t, OUT, { r: 1.1, y: 0.8 }); struck(c, [7.2, 0.9, 0], [1, 0.3, 0.2], 73, t, OUT, { of: 4, got: 4, r: 1.25 });
        return;
      }
      const { F, tap } = TG, P = tap.map(a => a.draw(c, t)); you(c, P[0].p, t);
      tap.forEach((a, i) => feet(c, a.pos(40), yawTo(a.pos(40), F), clamp((t - 6 - i) / 6, 0, 1), OUT, 1 - smooth(18, 24, t)));
      foe(c, F, PI + 0.3 * Math.sin(t * 0.1), t, { swings: [27], hits: [[30, 0.05], [54, 0.3, true]], dir: [0.3, 0, -1], lift: 1.5, over: 20, armour: t < 54 ? { chest: true, helmet: true } : { chest: true } });
      const fr = tap.map(a => a.pos(40)); ruff(c, F, fr, 30, t, OUT, { r: 1.5 }); ruff(c, F, fr, 54, t, OUT, { r: 1.9, chips: 18 });
    },
  });

  // ---------------------------------------------------------------- Change Places
  /** The view folds shut like a paper screen and opens on what the other one sees. k 0: open, 1: shut. */
  function blink(c, eye, target, k) {
    if (k <= 0.01 || !c.solid()) return;
    const f = norm(sub(target, eye)), r = norm(cross(f, UP)), u = cross(r, f), at = add(eye, mul(f, 0.5)), H = 0.42, W = 0.72, n = 9;
    for (const s of [-1, 1]) for (let i = 0; i < n; i++) {
      const X = j => s * (W - (W * k) * (j / n)), D = j => (j % 2 ? 0.045 : 0) * (1 - 0.5 * k), q = (j, y) => add(at, add(mul(r, X(j)), add(mul(u, y), mul(f, -D(j))))), col = mul(mixc(CREAM, CREAM_D, i % 2 ? 0.7 : 0.05), 0.35 + 0.55 * c.daylight);
      c.quad(q(i, -H), q(i + 1, -H), q(i + 1, H), q(i, H), col, 1, 1, 1, 1);
      if (i === n - 1) { const e = j => add(q(n, j), mul(r, -s * 0.008)); c.quad(q(n, -H), e(-H), e(H), q(n, H), mul(CIT, 0.4 + 0.6 * c.daylight), 1, 1, 1, 1); }
    }
  }
  const shutter = (t, t0) => t < t0 ? smooth(t0 - 2.5, t0, t) : 1 - smooth(t0 + 0.5, t0 + 4, t);
  const PL = {
    run: { H: me({ yaw: 0, at: [[0, -7.5, 0, 0, 1], [16, -3.6, 0, 0, 1], [52, 4.6, 2.3, 0, 1], [62, 6.2, 2.5]], pose: [[0, S.stand]], gait: 1, len: 90 }), A: me({ yaw: 0, at: [[0, -7.5, 0, 0, 1], [16, -3.6, 0, 0, 1], [52, 4.2, -2.4, 0, 1]], pose: [[0, S.stand]], gait: 1, len: 90 }) },
  };
  scene({
    id: 'places', name: 'Change Places', kind: 'Core move, Level 3', length: 86, night: false,
    cam: { target: [0, 1.2, 0], yaw: SIDE + 0.2, pitch: 0.2, dist: 8 },
    camFor(o) { return o.v === 'air' ? { target: [0.6, 4.1, 0], yaw: SIDE + 0.12, pitch: 0.02, dist: 12.5 } : o.v === 'run' ? { target: [1.4, 0.6, 0], yaw: SIDE + 0.62, pitch: 0.55, dist: 9.4 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: be the other one'], ['eyes', 'Hold: look through its eyes'], ['air', 'In the air: be the one on the ground'], ['run', 'Sprinting: run both ways']] }],
    about: 'Nothing moves. You\'ve only changed which one you\'re in. So a cell can\'t hold you while there\'s another of you outside it: be that one, and fold the one inside home between the bars. Hold it, and you look out through its eyes for as long as you like. Fall, and be the one who\'s standing on the ground. Run, and you run both ways; three seconds later, press again on the one you wish you\'d been.',
    beats: [[0, 'Locked in. There\'s another of you outside'], [28, 'The view folds shut...'], [31, '...and opens on the other side of the bars'], [46, 'And the one inside is only paper'], [54, 'Home, between the bars']],
    beatsBy: {
      eyes: [[0, 'A wall, and no way to see round it'], [22, 'Hold'], [25, 'This is what the other one sees'], [38, 'Three of them, waiting for you'], [52, 'And that\'s you, over there'], [68, 'Let go']],
      air: [[0, 'Falling, and it\'s a long way'], [22, 'There\'s one of you on the ground'], [26, 'You\'re that one'], [28, 'The one who was falling folds in, and never lands']],
      run: [[0, 'Which way?'], [15, 'Both'], [40, 'This way was the wrong one'], [48, 'So you never went that way']],
    },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['No body moves. Place, health, effects and motion are swapped on one tick', 'The view folds shut for two ticks and opens in three, so it never flies through a hill between the two', 'Never setCameraEntity: the held look moves the camera at the end of Camera.setup'],
    stage(c, o) {
      if (!c.solid()) return;
      if (o.v === 'tap') { for (let x = 0; x < 4; x++) for (let z = -2; z < 2; z++) { block(c, -3.5 + x, 3.1, z + 0.5, STONE); } for (let x = 0; x < 4; x++) for (let y = 0; y < 3; y++) block(c, -3.5 + x, y + 0.6, -2.5, STONE); }
      if (o.v === 'eyes') { for (let z = -6; z <= 1; z++) for (let y = 0; y < 4; y++) block(c, 2.5, y + 0.5, z, STONE); tree(c, 11, -7); tree(c, 13, 3, 5, 1.1); tree(c, -6, 7, 4); }
      if (o.v === 'air') { for (let y = 0; y < 10; y++) for (let x = 0; x < 3; x++) for (let z = -2; z < 2; z++) block(c, -5 + x, y + 0.5, z + 0.5, y === 9 ? rgb(0x5a8f3a) : y > 7 ? DIRT : STONE); }
      if (o.v === 'run') { for (let i = 0; i < 9; i++) { block(c, -1.6 + i, 0.5, 0.0, STONE); if (i > 2) block(c, -1.6 + i, 0.5, 1, STONE), block(c, -1.6 + i, 0.5, -1, STONE), block(c, -1.6 + i, 1.5, 0, LEAF); } }
    },
    view(t, o) {
      const turn = (e, yaw, p, d = 5) => ({ eye: e, target: add(e, [Math.cos(yaw) * d, -Math.sin(p) * d, Math.sin(yaw) * d]) });
      if (o.v === 'tap') return t < 30 ? turn([-4.5, 2.05, 0.95], -0.17, 0.12) : turn([4.4, 2.15, -0.95], PI - 0.16, 0.13);
      if (o.v === 'eyes') { const b = Math.sin(t * 0.1) * 0.01; return t < 24 || t > 69 ? Object.assign(turn([-2.6, 1.62 + b, 0], 0.1 + 0.55 * Math.sin(smooth(2, 20, t) * PI), 0.02), { fov: 1.15 }) : Object.assign(turn([5.6, 1.62 + b, 7.4], mixA(-1.12, -2.18, smooth(43, 55, t)), 0.06), { fov: 1.05 }); }
      return null;
    },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const A = [-1.95, 0, 0], B = [1.75, 0, 0], mine = t < 30, view = this.view(t, this.opt);
        const pa = posed([[0, { raiseR: 1.5, raiseL: 1.5, spreadR: 0.1, spreadL: 0.1, lean: 0.12 }], [18, { raiseR: 1.5, raiseL: 1.5, spreadR: 0.1, spreadL: 0.1, lean: 0.12 }], [24, S.stand], [38, S.stand], [44, S.hug]], t), pb = posed([[0, S.stand], [12, S.stand], [18, { raiseL: 1.5, spreadL: 0.3 }], [26, S.stand], [40, S.stand], [45, S.call], [56, S.hug], [68, S.stand]], t);
        if (c.solid()) for (let i = 0; i <= 13; i++) for (const [x, on2] of [[-0.55, true], [-3.6, !mine]]) if (on2) c.box([x, 1.3, -2 + i * 0.31], 0.045, 1.3, 0.045, 0, 0, 0, rgb(0x5b6066), 1);
        if (c.solid()) c.box([-0.55, 1.35, 0], 0.05, 0.05, 2, 0, 0, 0, rgb(0x5b6066), 1);
        if (t < 46) person(c, 'hero', A, 0, pa); else foldHome(c, A, B, 46, t, { zig: 0.4, n: 4 });
        person(c, 'hero', B, PI, pb); homeRim(c, { p: B, yaw: PI, pose: pb }, t, 53);
        const s = shutter(t, 30); blink(c, view.eye, view.target, s);
        if (t < 24) you(c, A, t); if (t > 36) you(c, B, t);
        return;
      }
      if (v === 'eyes') {
        const inB = t >= 24 && t <= 69, view = this.view(t, this.opt), A = [-1.2, 0, 0.2], pose = posed([[0, S.stand], [46, S.stand], [52, { raiseR: 2.5, spreadR: 0.4 }], [66, { raiseR: 2.5, spreadR: 0.4 }], [70, S.stand]], t);
        if (inB) { if (t > 52 && t < 66) pose.spreadR = 0.4 + 0.4 * Math.sin(t * 0.9); person(c, 'hero', A, 0.9, pose); you(c, A, t); }
        for (const [x, z, s] of [[4.3, -1.2, 0], [5.4, -2.3, 2], [4.2, -3.3, 4]]) foe(c, [x, 0, z], PI - 0.9 + 0.1 * Math.sin(t * 0.08 + s), t, { seed: s, walk: false });
        blink(c, view.eye, view.target, Math.max(shutter(t, 24), shutter(t, 69)));
        return;
      }
      if (v === 'air') {
        const B = [2.3, 0, 0.2], e = clamp((t - 4) / 24, 0, 1), y = 10 - (t < 4 ? 0 : 0.0128 * (Math.min(t, 28) - 4) ** 2), x = mixN(-2.6, -1.0, smooth(0, 14, t)), A = [x, y, 0], k = Math.sin(t * 0.7);
        const fall = { raiseR: 2.4 + 0.4 * k, raiseL: 2.4 - 0.4 * k, spreadR: 0.8, spreadL: 0.8, legR: 0.6 * k, legL: -0.6 * k, tumble: 0.5 * e, lean: 0.1 }, pb = posed([[0, S.stand], [10, { headPitch: -0.9 }], [24, { headPitch: -0.7, raiseR: 0.1, raiseL: 0.1 }], [28, { headPitch: -0.6, raiseR: 1.9, raiseL: 1.9, spreadR: 0.3, spreadL: 0.3 }], [35, S.hug], [46, S.stand]], t);
        if (t < 28) person(c, 'hero', A, 0, t < 5 ? mixPose(S.stand, fall, smooth(0, 5, t)) : fall); else foldHome(c, A, B, 28, t, { zig: 0.6 });
        person(c, 'hero', B, PI, pb); homeRim(c, { p: B, yaw: PI, pose: pb }, t, 35);
        if (c.glow() || c.soft()) { const w = fade(t - 25, 7, 1, 5); rim(c, 'hero', B, PI, pb, JOIN, w); if (t < 28) rim(c, 'hero', A, 0, fall, JOIN, fade(t - 22, 7, 2, 4)); }
        you(c, t < 25.5 ? A : B, t, t < 25.5 ? 1 - smooth(23, 25.5, t) : smooth(25.5, 29, t), 2.35);
        if (t < 27) feet(c, [-1.0, 0, 0], 0, clamp((t - 8) / 5, 0, 1), HOME, 1 - smooth(23, 27, t)); return;
      }
      const { H, A } = PL.run, on2 = t >= 16; const h = H.draw(c, t); you(c, h.p, t, t < 45 ? (on2 ? 0 : 1) : smooth(47, 51, t));
      if (on2 && t < 48) { A.draw(c, t); you(c, A.pos(t), t); rim(c, 'hero', A.pos(t), A.yaw(t), A.pose(t), OUT, fade(t - 15, 7, 1, 6)); }
      if (t >= 48) foldHome(c, A.pos(48), H.pos(t), 48, t, { zig: 0.7 }); homeRim(c, h, t, 55);
      for (const q of [H, A]) trail(c, q.pos(17), q.pos(34), smooth(10, 20, t), smooth(18, 32, t));
      foe(c, [6.2, 0, -2.5], PI, t, { swings: [50], armour: { chest: true } }); foe(c, [5.4, 0, -3.8], PI - 0.5, t, { swings: [51], seed: 2 });
    },
  });

  // ---------------------------------------------------------------- Fold In
  scene({
    id: 'foldin', name: 'Fold In', kind: 'Core move, Level 6', length: 84, night: false,
    cam: { target: [0.1, 0.9, 0], yaw: SIDE + 0.14, pitch: 0.24, dist: 7.6 },
    camFor(o) { return o.v === 'to' ? { target: [0.4, 3.0, 0], yaw: SIDE + 0.24, pitch: 0.24, dist: 10.6 } : o.v === 'air' ? { target: [0.7, 2.6, 0], yaw: SIDE + 0.16, pitch: 0.08, dist: 9.4 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: everyone home'], ['to', 'Hold: fold the other way'], ['air', 'In the air: a stair of yourself']] }],
    about: 'Everyone comes home, straight through whatever\'s between. They bring the hearts they have left, and the blows they took come with them: your next one gives it all back. Hold it, and it\'s you who folds, into the one you\'re looking at, across a gap if need be. In the air they fold in under your feet, one step each, and you walk up the backs of yourself.',
    beats: [[0, 'Two of you a long way off, and one\'s been hit'], [22, 'Home'], [25, 'Straight through whatever\'s between'], [31, 'Their hearts, and their hurts'], [54, 'And you give it back']],
    beatsBy: { to: [[0, 'Nowhere to run. But one of you is over there'], [22, 'You fold the other way'], [26, 'Across the gap'], [31, 'And there you are'], [40, 'They strike where you were']], air: [[0, 'A wall, and three of you'], [9, 'Jump'], [18, 'A foot on your own back'], [26, 'And another'], [34, 'And another'], [42, 'Over the top, and all of you']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The sheet moves on the server\'s clock: whatever it reaches is struck as it is reached', 'Blows brought home are kept as one number for 6 seconds, and spent on the next blow that lands', 'Hearts are moved, never made'],
    stage(c, o) {
      if (!c.solid()) return;
      if (o.v === 'to') for (const [x0, n] of [[-6, 5], [2, 5]]) for (let x = 0; x < n; x++) for (let z = -2; z < 2; z++) for (let y = 0; y < 3; y++) block(c, x0 + x + 0.5, y + 0.5, z + 0.5, y === 2 ? rgb(0x5a8f3a) : STONE);
      if (o.v === 'air') for (let x = 0; x < 3; x++) for (let z = -2; z < 2; z++) for (let y = 0; y < 4; y++) block(c, 3 + x, y + 0.5, z + 0.5, STONE);
    },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'to') {
        const A = [-2.6, 3, 0], B = [3.4, 3, 0.1], pa = posed([[0, S.guard], [16, S.guard], [22, S.hug]], t), pb = posed([[0, S.stand], [16, { raiseR: 1.4, raiseL: 1.4 }], [28, { raiseR: 1.4, raiseL: 1.4 }], [32, S.hug], [42, S.stand], [52, { raiseR: 2.4, spreadR: 0.3 }], [66, { raiseR: 2.4, spreadR: 0.3 }], [74, S.stand]], t), yb = PI;
        if (t < 22) person(c, 'hero', A, PI, pa); else foldHome(c, A, B, 22, t, { arc: 0.5, n: 7 });
        if (t > 52 && t < 66) pb.spreadR = 0.3 + 0.4 * Math.sin(t * 0.9);
        person(c, 'hero', B, yb, pb); homeRim(c, { p: B, yaw: yb, pose: pb }, t, 29);
        you(c, t < 24 ? A : B, t, t < 24 ? 1 - smooth(21, 24, t) : smooth(28, 32, t));
        [[-5.6, -0.7, -4.0, 0], [-5.4, 0.8, -3.9, 3], [-6, 0, -4.7, 5]].forEach(([x0, z, x1, s], i) => foe(c, [mixN(x0, x1, smooth(0, 24, t)) + 0.9 * smooth(30, 38, t) * (i < 2), 3, z * (1 - 0.3 * smooth(20, 36, t))], 0, t, { walk: t < 24, swings: i < 2 ? [28 + i, 40 + i] : [], seed: s }));
        hearts(c, add(B, [0, 2.2, 0]), t < 30 ? 5 : 10, t < 30 ? 5 : 8.5); if (t < 22) hearts(c, add(A, [0, 2.5, 0]), 5, 3.5);
        return;
      }
      if (v === 'air') {
        const top = 4, step = [[0.0, 1.15], [0.95, 2.3], [1.9, 3.45]], T = [18, 26, 34, 43], pts = [[-1.4, 0], ...step, [3.2, top]], at = tt => { if (tt < 9) return [mixN(-3.4, -1.4, smooth(0, 9, tt)), 0, 0]; let i = 0, a = 9; while (i < 3 && tt >= T[i]) { a = T[i]; i++; } const k = clamp((tt - a) / (T[i] - a), 0, 1), A = pts[i], B = pts[i + 1]; return [mixN(A[0], B[0], k), mixN(A[1], B[1], k) + 1.0 * 4 * k * (1 - k) * 0.75, 0]; };
        const p = at(t), ph = [9, ...T].reduce((m, x) => Math.min(m, Math.abs(t - x)), 99), run = t < 9 ? Math.sin(t * 1.1) * 0.8 : 0, pose = t < 9 ? { legR: run, legL: -run, raiseR: -run, raiseL: run, lean: 0.2 } : t < 44 ? mixPose({ lean: 0.3, legR: 0.9, legL: -0.4, raiseR: -0.4, raiseL: 0.9 }, { raiseR: 1.8, raiseL: 0.9, legR: 0.5, legL: -0.8, spreadL: 0.4 }, smooth(0, 4, ph)) : posed([[44, { lean: 0.4, legR: 0.5, legL: -0.5 }], [54, S.stand]], t);
        person(c, 'hero', p, 0, pose); you(c, p, t);
        const stand = [[-2.4, 1.1], [-3.2, -1.0], [-4.1, 0.6]];
        step.forEach(([x, y], i) => {
          const s0 = [stand[i][0], 0, stand[i][1]], on1 = T[i] - 8, q = [x, y - 1.12, 0], dip = 0.12 * fade(t - T[i], 5, 1, 4);
          if (t < on1) { person(c, 'hero', s0, 0, S.stand); return; }
          if (t < T[i] + 3) { if (t < on1 + 7) chain(c, s0, q, easeOut((t - on1) / 4), smooth(on1 + 3, on1 + 7, t), { C: HOME, n: 3 }); fill(c, 'hero', add(q, [0, -dip, 0]), 0, S.vault, clamp((t - on1 - 3) / 4, 0, 1), HOME); return; }
          foldHome(c, q, at(t), T[i] + 3, t, { n: 2 });
        });
        T.slice(0, 3).forEach((x, i) => struck(c, [step[i][0], step[i][1] + 0.02, 0], [0.05, 1, 0.1], x, t, HOME, { r: 0.7, cup: 0.05, chips: 4 }));
        homeRim(c, { p, yaw: 0, pose }, t, 45); return;
      }
      const H = [-3.1, 0, 0.1], P = [[3.0, 0, -1.0], [3.5, 0, 0.95]], pose = posed([[0, S.stand], [16, S.stand], [21, S.call], [27, S.call], [32, S.hug]].concat(blows(S.guard, [[54, S.jab0, S.jab1]]).slice(1)), t), yaw = 0;
      person(c, 'hero', H, yaw, pose); you(c, H, t, 1, 2.5);
      P.forEach((q, i) => {
        const po = posed([[0, S.guard], [18, S.guard], [22, S.hug]], t), tm = 22 + i * 2; if (t < tm) { person(c, 'hero', q, i ? PI + 0.2 : 0.1, po); if (!i) rim(c, 'hero', q, 0.1, po, HOME, fade(t - 8, 9, 0.5, 8)); hearts(c, add(q, [0, 2.2, 0]), 4, i ? 3.33 : t < 8 ? 3.33 : 1.33); } else foldHome(c, q, H, tm, t);
      });
      foe(c, [4.1, 0, -1.05], PI, t, { swings: [8], hits: t > 22 ? [] : [] });
      foe(c, [0.9, 0, -0.6], 0, t, { hits: [[25.5, 1.1, true]], dir: [-1, 0, -0.5], lift: 0.8 }); foe(c, [-0.3, 0, 0.7], 0.1, t, { hits: [[28.5, 0.9, true]], dir: [-0.8, 0, 0.8], lift: 0.8, seed: 3 });
      struck(c, [0.9, 1.1, -0.6], [-1, 0.1, 0.2], 25.5, t, HOME, { of: 1 }); struck(c, [-0.3, 1.1, 0.6], [-1, 0.1, 0.2], 28.5, t, HOME, { of: 1 });
      homeRim(c, { p: H, yaw, pose }, t, 29); homeRim(c, { p: H, yaw, pose }, t, 32);
      if (t > 33 && t < 54) rim(c, 'hero', H, yaw, pose, HOME, 0.35 + 0.15 * Math.sin(t * 0.6));
      hearts(c, add(H, [0, 2.25, 0]), t < 30 ? 4 : 10, t < 30 ? 3.33 : 8);
      const z = lerp([4.1, 0, -1.05], [-1.95, 0, 0.05], smooth(30, 50, t)); if (t > 30) foe(c, z, PI, t, { walk: t < 50, swings: [58], hits: [[54, 4.6, true]], dir: [1, 0, -0.1], lift: 1.2, over: 18 });
      struck(c, [-1.85, 1.25, 0.08], [1, 0.12, 0.3], 54, t, HOME, { r: 1.5, chips: 14, of: 1 }); struck(c, [-1.7, 1.25, 0.08], [1, 0.12, 0.3], 55, t, OUT, { r: 0.9, chips: 8, of: 1, cup: 0.35 });
    },
  });

  // ---------------------------------------------------------------- Scatter
  /** A ring of you, hand in hand, facing out, r across; k 1: whole bodies, else paper. shut folds it round onto one spot. */
  function ring(c, at, r, n, spin, o = {}) {
    const half = r * Math.sin(PI / n), spread = Math.asin(clamp((half - 0.33) / 0.56, -0.25, 1)), span = TAU * (1 - (o.shut || 0));
    for (let i = 0; i < n; i++) {
      const a = spin + span * i / n, p = add(at, [Math.cos(a) * r, o.y ? o.y(i, a) : 0, Math.sin(a) * r]), pose = Object.assign({}, S.link, { spreadR: spread, spreadL: spread }, o.pose || {}), yaw = o.face != null ? a + o.face : a;
      if (o.whole) { if (c.solid()) person(c, o.kind || 'hero', p, yaw, pose, o.item); } else if (r < 1.2 && i % 2) continue; else flat(c, o.kind || 'hero', p, yaw, pose, fwd(yaw), 0.05, { edge: o.C || OUT, a: o.a });
    }
  }
  /** The last sheet closes edge-on, to a line, to nothing. */
  const sliver = (c, p, yaw, k, C = OUT) => { if (k > 0.02) flat(c, 'hero', p, yaw, S.stand, right(yaw), k, { edge: C, mid: add(p, mul(right(yaw), 0)) }); };
  const TR = me({ yaw: 0, item: 'sword', at: [[0, -5.4, 0.2], [14, -2.6, 0.2, 0, 1], [20, -2.0, 0.2]], look: [[0, 300, 0]], pose: [[0, S.stand], [12, S.stand], [17, S.shove1], [28, S.shove1], [40, S.guard]], len: 90 });
  scene({
    id: 'scatter', name: 'Scatter', kind: 'Core move, Level 10', length: 78, night: false,
    cam: { target: [1.0, 0.8, 0], yaw: SIDE + 0.16, pitch: 0.42, dist: 11 },
    camFor(o) { return o.v === 'row' ? { target: [2.0, 0.8, 0], yaw: SIDE + 0.55, pitch: 0.36, dist: 10.5 } : o.v === 'trap' ? { target: [0.4, 0.9, 0], yaw: SIDE + 0.14, pitch: 0.28, dist: 8.4 } : o.v === 'air' ? { target: [0.2, 1.9, 0], yaw: SIDE + 0.16, pitch: 0.38, dist: 7.6 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: a ring'], ['row', 'Sprinting: a row'], ['air', 'In the air: a net'], ['trap', 'Sneaking: arms folded']] }],
    about: 'The one you look at opens out in a ring, sixteen of you, hand in hand, and everything round it goes down. That one is spent, and so are its hearts, but each foe it knocks down gives one back. Sprint, and a row runs on ahead of you. Fall, and it opens flat underneath: a net, and it\'ll catch a friend as well. Or leave one standing with its arms folded, and wait.',
    beats: [[0, 'It walks into the middle of them'], [18, 'It holds out its hands'], [22, 'And opens'], [30, 'Everything round it goes down'], [40, 'Folded shut round the circle, and gone'], [46, 'Four of them down: four hearts home']],
    beatsBy: { row: [[0, 'Running'], [16, 'One of you goes on, and opens as it goes'], [24, 'Five across, hand in hand'], [40, 'Twelve blocks, and shut']], air: [[0, 'You and a friend, and a long way down'], [14, 'It opens flat underneath'], [24, 'And gives, like a net'], [30, 'And puts you back on your feet']], trap: [[0, 'One of you, arms folded'], [22, 'You leave'], [44, 'Something comes for it'], [54, 'It was only waiting']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['None of these is an entity. The server keeps one ring that grows by a block every tick and a half; the sheets are drawn from the same numbers', 'Friends walk through it', 'One heart back for each foe it knocks down, never more than it cost'],
    stage(c, o) { if (o.v === 'trap' && c.solid()) for (let z = -4; z <= 0; z++) for (let y = 0; y < 3; y++) block(c, -2.4, y + 0.5, z - 0.8, STONE); },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'row') {
        const h = TR.draw(c, t); you(c, h.p, t);
        const f = t < 15 ? 0 : 0.36 * (t - 15), end = 42, x = TR.pos(15)[0] + 0.5 + Math.min(f, 0.36 * (end - 15)), op = easeOut((t - 16) / 7), sh = smooth(end - 2, end + 5, t);
        if (t > 15 && t < end + 5) { const L = 3.35 * op * (1 - sh), run = Math.sin(t * 1.3), a = [x, 0, 0.2 - L], b = [x, 0, 0.2 + L]; if (L > 0.35) chain(c, a, b, 1, 0, { n: 5, face: 1, zig: 0.55, pose: { legR: 0.75 * run, legL: -0.75 * run, lean: 0.24 } }); else sliver(c, [x, 0, 0.2], 0, sh > 0.5 ? 1 - smooth(end + 3, end + 5, t) : 1); }
        if (t > 15) for (const z of [-2.3, -1, 0.4, 1.7, 2.9]) trail(c, [-1.4, 0, z], [7.6, 0, z], smooth(13, 34, t), smooth(17, 42, t));
        [[1.4, -1.9], [2.9, 0.7], [4.4, -0.6], [5.3, 2.2]].forEach(([fx, fz], i) => { const hit = 15 + (fx - TR.pos(15)[0] - 0.7) / 0.36; foe(c, [fx, 0, fz], PI, t, { hits: [[hit, 2.0, true]], dir: [1, 0, 0.3 * (i % 2 ? 1 : -1)], lift: 0.9, seed: i, walk: true }); struck(c, [fx, 1.1, fz], [1, 0.1, 0.1], hit, t, OUT, { of: 5, got: 3, from: i % 3, r: 0.9, seed: i }); });
        return;
      }
      if (v === 'air') {
        const y0 = 6.4, fall = x => Math.max(1.9, y0 - 0.0113 * x * x), dip = t < 20 ? 0 : 1.0 * Math.sin(PI * clamp((t - 20) / 9, 0, 1)), up = t > 29 ? Math.sin(PI * clamp((t - 29) / 14, 0, 1)) * 1.1 : 0, y = t < 20 ? fall(t) : t < 29 ? 1.9 - dip : Math.max(0, mixN(1.9, 0, clamp((t - 29) / 14, 0, 1)) + up);
        const k = Math.sin(t * 0.7), limp = { raiseR: 2.3 + 0.4 * k, raiseL: 2.3 - 0.4 * k, spreadR: 0.8, spreadL: 0.8, legR: 0.5 * k, legL: -0.5 * k }, po = t < 20 ? limp : posed([[20, { spreadR: 1.2, spreadL: 1.2, legR: 0.6, legL: 0.4, tumble: -0.4 }], [29, { spreadR: 1.3, spreadL: 1.3, legR: 0.3, legL: -0.2 }], [40, S.air], [44, { lean: 0.35, legR: 0.4, legL: -0.4 }], [54, S.stand]], t);
        person(c, 'hero', [-0.75, y, 0.2], 0.4, po); you(c, [-0.75, y, 0.2], t); person(c, 'ally', [0.95, y + (t < 20 ? 0.5 * (1 - t / 20) : 0), -0.3], PI - 0.4, Object.assign({}, po, { legR: -po.legR || 0, legL: -po.legL || 0 }));
        const e = t - 10, op = easeOut(e / 7), sh = smooth(34, 41, t); // six of you lie hand in hand, feet to the middle
        if (e > 0 && sh < 1) for (let i = 0; i < 8; i++) { const a = i / 8 * TAU + 0.2, r = 1.45 * op * (1 - sh), q = add([0.1, 0, -0.05], [Math.cos(a) * r, 1.83 - dip * 0.8, Math.sin(a) * r]); warpFlat(c, q, a, op * (1 - 0.6 * sh)); }
        for (let i = 0; i < 8; i++) feet(c, [0.1 + Math.cos(i / 8 * TAU + 0.2) * 2.3, 0, -0.05 + Math.sin(i / 8 * TAU + 0.2) * 2.3], i / 8 * TAU, clamp((t - 7) / 5, 0, 1), OUT, 1 - smooth(16, 22, t));
        if (t >= 20) ruff(c, [0.1, 0, 0], [[-1, 0, 0], [1, 0, 0]], 21, t, OUT, { y: 1.8 - dip, r: 2.5, cup: 0.22, chips: 6 });
        return;
      }
      if (v === 'trap') {
        const Q = [0.2, 0, 0.3], x = t < 20 ? -0.9 : mixN(-0.9, -4.4, clamp((t - 20) / 22, 0, 1)), st = t > 20 && t < 42 ? Math.sin(t * 0.55) * 0.6 : 0, hp = [x, 0, mixN(0.5, -1.4, smooth(24, 42, t))], fold = { raiseR: 1.15, raiseL: 1.15, spreadR: -0.62, spreadL: -0.62, headPitch: 0.2 };
        const yaw = t < 18 ? 0 : t < 46 ? PI : mixA(PI, 0, smooth(46, 52, t)); person(c, 'hero', hp, yaw, { legR: st, legL: -st, raiseR: -st, raiseL: st, lean: 0.1 }); you(c, hp, t);
        const k = splitOff(c, [-0.9, 0, 0.5], Q, 6, t, { yaw: 0.1 }), T0 = 54; if (t < T0) fill(c, 'hero', Q, 0.1, mixPose(S.stand, fold, smooth(15, 20, t)), k, OUT);
        burst(c, Q, t, T0, 3.1, 12);
        [[6.2, 0.4, 1.15, 0.3], [6.8, -1.6, 1.9, -0.75], [7.2, 1.8, 1.8, 1.4]].forEach(([x0, z0, x1, z1], i) => { const at = lerp([x0, 0, z0], [x1, 0, z1], smooth(22, 53, t)), d = norm(sub(at, Q)); foe(c, at, yawTo(at, Q), t, { walk: t < 53, swings: i ? [] : [56], hits: [[T0 + 1 + dist(at, Q) * 1.3, 2.6, true]], dir: d, lift: 1.1, seed: i }); struck(c, chest(at), d, T0 + 1 + dist(at, Q) * 1.3, t, OUT, { of: 3, got: 1, from: i, r: 0.9 }); });
        return;
      }
      const Q = [2.0, 0, 0], H = [-4.2, 0, 0.8], T0 = 22, wx = mixN(-2.4, 2.0, smooth(0, 15, t)), st = t < 15 ? Math.sin(t * 0.85) * 0.7 : 0, bp = t < 14 ? { legR: st, legL: -st, raiseR: -st, raiseL: st, lean: 0.12 } : posed([[14, S.stand], [20, S.wide]], t);
      const pose = posed([[0, S.stand], [14, S.stand], [19, { raiseR: 1.7, spreadR: 0.1 }], [22, S.wide], [34, S.wide], [44, S.stand]], t); person(c, 'hero', H, 0, pose); you(c, H, t);
      if (t < T0) person(c, 'hero', [wx, 0, 0.8 * (1 - smooth(0, 15, t))], 0, bp);
      burst(c, Q, t, T0, 4.4, 16);
      const F = [[3.4, 0.6], [2.6, -1.9], [0.4, 1.9], [4.8, -1.3], [0.1, -2.2]].map(([x, z]) => [x, 0, z]);
      F.forEach((f, i) => { const d = norm(sub(f, Q)), hit = T0 + 1 + dist(f, Q) * 1.35; foe(c, f, yawTo(f, t < 12 ? H : Q), t, { swings: i === 0 ? [19] : [], hits: [[hit, 2.4, true]], dir: d, lift: 1.3, seed: i, over: 16 }); struck(c, chest(f), d, hit, t, OUT, { of: 4, got: 2, from: i % 4, r: 0.95, seed: i }); });
      for (let i = 0; i < 4; i++) { const f = add(F[i], mul(norm(sub(F[i], Q)), 2.4)), a = t - 44 - i * 2; if (a > 0 && a < 16) strip(c, f, H, clamp(a / 9, 0, 1), clamp((a - 5) / 10, 0, 1), HOME, { w: 0.12 }); }
      homeRim(c, { p: H, yaw: 0, pose }, t, 53); homeRim(c, { p: H, yaw: 0, pose }, t, 59);
      hearts(c, add(H, [0, 2.2, 0]), 10, t < T0 ? 5 : Math.min(9, 5 + clamp(Math.floor((t - 52) / 2.2) + 1, 0, 4) * (t > 51))); if (t < T0) hearts(c, [wx, 2.2, 0.8 * (1 - smooth(0, 15, t))], 5, 4);
    },
  });
  /** Scatter's ring, start to finish: out by a block every tick and a half, held, then shut round the circle to a sliver. */
  function burst(c, Q, t, T0, R, n) {
    const e = t - T0; if (e < 0 || e > 26) return;
    const r = Math.min(R, 0.25 + e * 0.67), full = R / 0.67, shut = smooth(full + 5, full + 14, e), run = Math.sin(t * 1.3) * (e < full ? 0.6 : 0.6 * Math.max(0, 1 - (e - full) / 4));
    for (let i = 0; i < n; i++) feet(c, add(Q, [Math.cos(i / n * TAU) * R, 0, Math.sin(i / n * TAU) * R]), i / n * TAU, clamp((e + 1) / 4, 0, 1), OUT, 1 - smooth(full - 1, full + 3, e));
    if (shut < 0.97) ring(c, Q, r, shut > 0 ? Math.max(2, Math.round(n * (1 - shut * 0.85))) : n, 0.6, { shut, pose: { legR: run, legL: -run, lean: 0.12 } });
    else sliver(c, add(Q, [Math.cos(0.6) * r, 0, Math.sin(0.6) * r]), 0.6, 1 - smooth(full + 13.5, full + 17, e));
    if (c.glow() && e < 5) c.glowAt(chest(Q), 1.6, CIT, 0.5 * (1 - e / 5));
  }
  /** One of you lying flat in the air, feet to the middle, arms out: a piece of the net. */
  function warpFlat(c, q, a, k) {
    const mid = add(q, [0, 0.7, 0]); // lying on the back: tumbled back a quarter turn, then pressed flat
    if (k > 0.05) flat(c, 'hero', add(q, [0, -0.7, 0]), a + PI, { tumble: PI / 2, spreadR: 1.35 * k, spreadL: 1.35 * k, legR: 0.1, legL: -0.1 }, UP, 0.06, { edge: OUT, mid: add(mid, [0, -0.7, 0]) });
  }

  // ---------------------------------------------------------------- Tag style: the dodge, the counter, the three blows
  scene({
    id: 'dodge', name: 'Tag style', kind: 'How it fights, and how it isn\'t there', length: 74, night: false,
    cam: { target: [0.9, 1.0, 0], yaw: SIDE + 0.14, pitch: 0.34, dist: 6 },
    camFor(o) { return o.v === 'between' ? { target: [0.8, 0.95, 0], yaw: SIDE + 1.05, pitch: 0.3, dist: 6 } : this.cam; },
    options: [{ key: 'v', label: 'Movement', start: 0, values: [['side', 'Dodge: Either Side'], ['between', 'Counter: Caught Between'], ['tag', 'Attack: three blows, handed on']] }],
    about: 'The blow comes straight down the middle, so you go round both sides of it, and you\'re one again behind it. Come back together a little early, with the attacker still there, and it\'s caught between you. And you never throw two punches in a row, because another of you is already throwing the next: a jab, a hook out through your own shoulder, and then you\'re over its bent back with a heel.',
    beats: [[0, 'It winds up'], [15, 'Left, or right?'], [17, 'Both'], [22, 'It hits the ground between you'], [29, 'One again, behind it'], [40, 'And its back\'s to you']],
    beatsBy: { between: [[0, 'It winds up'], [17, 'Both sides'], [25, 'And back together, a little early'], [28, 'With somebody in the middle'], [36, 'It takes a moment to fill out again']], tag: [[0, 'One of you'], [14, 'You jab'], [18, 'Out through your own shoulder'], [26, 'The hook'], [30, 'It bends its back for you'], [41, 'Over, and heel first'], [47, 'One of you']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Tag is one class on FightingStyles, like firebending', 'Both halves can\'t be hit while they\'re paper. The evasion window is the shared one', 'Flattening a foe is only drawn: three ticks, never a boss'],
    draw(c, t) {
      const v = this.opt.v, Z = [1.05, 0, 0];
      if (v === 'tag') {
        const zx = 0.75 + 0.35 * smooth(14, 20, t) + 0.45 * smooth(26, 32, t), H = [-0.35, 0, -0.1];
        const back = [0.55, 0, 0.35], jx = t < 28 ? mixN(-0.35, -0.15, smooth(10, 14, t)) : t < 34 ? mixN(-0.15, -0.35, smooth(28, 34, t)) : mixN(-0.35, 1.05, clamp((t - 34) / 7, 0, 1)), jy = t > 34 ? 1.55 * Math.sin(PI * clamp((t - 34) / 10, 0, 1)) : 0, jz = mixN(-0.1, 0.35, smooth(28, 34, t)) * (1 - smooth(37, 44, t));
        const p = [t > 41 ? mixN(1.05, 1.3, smooth(41, 45, t)) : jx, jy, jz], pose = posed([[0, S.guard], [6, S.guard], [11, S.jab0], [14, S.jab1], [18, S.jab1], [27, S.guard], [33, { lean: 0.4, legR: 0.5, legL: -0.5, raiseR: 0.9, raiseL: 0.9 }], [37, { raiseR: 0.2, raiseL: 1.2, spreadL: 0.6, legR: 1.3, legL: -0.2, lean: 0.1 }], [40, { raiseR: -0.6, raiseL: 1.3, legR: 1.75, legL: -0.4, lean: -0.3 }], [43, { raiseR: -0.4, raiseL: 1.0, legR: 1.0, legL: -0.4, lean: 0.1 }], [48, { lean: 0.35, legR: 0.4, legL: -0.4 }], [58, S.stand]], t);
        void H; person(c, 'hero', p, 0, pose); you(c, p, t);
        const B = [0.35, 0, 0.75], bp = posed([[16, S.stand], [21, S.hook0], [26, S.hook1], [29, S.hook1], [34, S.vault], [42, S.vault], [47, S.hug]], t), by = yawTo(B, [zx, 0, 0]);
        if (t >= 17 && t < 48) { const bend = smooth(29, 34, t), q = lerp(B, [0.1, 0, 0.35], bend); if (t < 22) chain(c, p, B, easeOut((t - 17) / 2.5), smooth(18, 22, t), { n: 2 }); fill(c, 'hero', q, mixA(by, 0, bend), bp, clamp((t - 18) / 4, 0, 1), OUT); feet(c, B, by, clamp((t - 14) / 3, 0, 1), OUT, 1 - smooth(20, 25, t)); }
        if (t >= 48) foldHome(c, [0.1, 0, 0.35], p, 48, t, { n: 2 }); homeRim(c, { p, yaw: 0, pose }, t, 54); void back;
        foe(c, [zx, 0, 0], PI, t, { swings: [12], hits: [[14, 0], [26, 0], [41, 2.0, true]], dir: [1, 0, 0.1], lift: 0.9 });
        struck(c, [0.6, 1.3, 0], [1, 0.1, 0.35], 14, t, OUT, { of: 3, got: 1, r: 0.95 }); struck(c, [1.0, 1.35, 0.1], [0.8, 0.1, -0.5], 26, t, OUT, { of: 3, got: 1, from: 1, r: 1.05 }); struck(c, [1.5, 1.4, 0.05], [1, -0.1, 0.35], 41, t, OUT, { of: 3, got: 3, r: 1.35, chips: 14 });
        return;
      }
      const bt = v === 'between', end = bt ? 28 : 29, H = [-0.75, 0, 0], way = s => { const k = smooth(15, end, t), x = bt ? mixN(H[0], Z[0] + 0.05, smooth(15, 23, t)) : mixN(H[0], 2.9, k), out = bt ? 1.45 * smooth(15, 21, t) * (1 - 0.66 * easeIn(clamp((t - 24) / 4, 0, 1))) : 1.3 * Math.sin(PI * k); return [x, 0, s * out]; };
      const split = t >= 15 && t < end + (bt ? 9 : 0), run = Math.sin(t * 1.2) * 0.85, wary = posed([[0, S.guard], [12, S.guard], [15, { lean: 0.3, legR: 0.3, legL: -0.3, raiseR: 0.6, raiseL: 0.6, spreadR: 0.4, spreadL: 0.4 }]], t);
      if (!split && t < 15) { person(c, 'hero', H, 0, wary); you(c, H, t); }
      if (split) for (const s of [1, -1]) {
        const q = way(s), yaw = bt ? mixA(s * 0.7, -s * PI / 2, smooth(20, 24, t)) : s * 0.95 * Math.cos(PI * smooth(15, end, t)), k = clamp((t - 15) / 4, 0.12, 1), po = bt && t > 23 ? posed([[23, { raiseR: 0.6, raiseL: 0.6, lean: -0.1, legR: -0.4, legL: 0.4 }], [28, { raiseR: s > 0 ? 1.0 : 1.5, raiseL: s > 0 ? 1.5 : 1.0, lean: 0.35, legR: -0.6, legL: 0.5 }], [36, { raiseR: 1.2, raiseL: 1.2, lean: 0.25, legR: -0.6, legL: 0.5 }]], t) : { legR: run, legL: -run, raiseR: -run * 0.7, raiseL: run * 0.7, lean: 0.35, roll: s * 0.2 };
        fill(c, 'hero', q, yaw, po, k, OUT); if (s > 0) you(c, q, t, bt ? 1 : 0.0);
        for (let i = 1; i < 4; i++) { const kk = i / 4, fp = bt ? [mixN(H[0], Z[0], Math.min(1, kk * 1.3)), 0, s * 1.4 * Math.min(1, kk * 1.6)] : [mixN(H[0], 2.9, kk), 0, s * 1.3 * Math.sin(PI * kk)]; feet(c, fp, s * 0.9 * Math.cos(PI * kk), clamp((t - 12 - i) / 3, 0, 1), OUT, 1 - smooth(18 + i * 2.5, 22 + i * 2.5, t)); }
      }
      if (!bt) {
        const J = [2.9, 0, 0], after = posed([[29, { lean: 0.3, legR: 0.4, legL: -0.4 }], [32, S.guard]].concat(blows(S.guard, [[42, S.kick0, S.kick1]]).slice(1)), t), yaw = mixA(0, PI, smooth(29, 35, t));
        if (t >= end) { person(c, 'hero', J, yaw, after); you(c, J, t); rim(c, 'hero', J, yaw, after, JOIN, fade(t - end, 8, 0.5, 7)); }
        foe(c, Z, PI, t, { swings: [22], hits: [[42, 2.3, true]], dir: [-1, 0, 0.1], lift: 0.8, armour: { chest: true } }); K.chips(c, [0.1, 0.05, 0], UP, 22, t, DIRT, 12, 4, 14, 0.15); struck(c, [1.2, 1.15, 0], [-1, 0.1, 0.3], 42, t, OUT, { r: 1.1 });
        return;
      }
      const sq = t < 28 ? 0 : t < 36 ? 1 : 1 - snap((t - 36) / 7);
      if (sq > 0.02) { const pz = { raiseR: 1.8, raiseL: 1.8, spreadR: 0.5, spreadL: 0.5, legR: 0.3, legL: -0.3 }; flat(c, 'zombie', add(Z, [0, 0, 0]), PI, pz, [0, 0, 1], Math.max(0.07, 1 - sq), { edge: false }); } else foe(c, Z, PI, t, { swings: [22], hits: t > 40 ? [[43, 0.6, true]] : [], dir: [1, 0, 0.1], lift: 0.05 });
      K.chips(c, [0.1, 0.05, 0], UP, 22, t, DIRT, 12, 4, 14, 0.15);
      struck(c, [Z[0], 1.1, 0], [0, 0.05, 1], 28, t, JOIN, { r: 1.7, cup: 0.02, chips: 16, of: 2 });
      if (t >= 37) { const e = t - 37, A = way(1), B = way(-1); if (e < 8) { fill(c, 'hero', B, PI / 2, S.stand, 0, OUT); foldHome(c, B, A, 37, t, { n: 2 }); } person(c, 'hero', A, mixA(-PI / 2, PI * 0.9, 0), posed([[37, { raiseR: 1.2, raiseL: 1.2, lean: 0.25, legR: -0.6, legL: 0.5 }], [48, S.stand]], t)); you(c, A, t); }
    },
  });

  // ---------------------------------------------------------------- Getting around: you climb on yourself
  const GRASS = rgb(0x5a8f3a), LAND = { lean: 0.42, legR: 0.55, legL: -0.55, raiseR: 0.35, raiseL: 0.35 };
  const gait = (t, w = 1, amp = 0.9) => { const s = Math.sin(t * 1.05 * w) * amp; return { legR: s, legL: -s, raiseR: -s * 0.9, raiseL: s * 0.9, lean: 0.22 }; };
  const LAD = { P: 6.2, T0: 14, H: 14 };
  const climb = (who, t) => { // who 0: you, 1: the other; returns [height, how far through a climb 0 to 1 or -1]
    let y = 0, k = -1;
    for (let i = who ? 0 : 1; i < 9; i += 2) { const s = LAD.T0 + i * LAD.P, from = i < 2 ? 0 : (i - 1) * 1.8, to = Math.min(LAD.H, (i + 1) * 1.8); if (t >= s + LAD.P) { y = to; k = -1; } else if (t >= s) { k = (t - s) / LAD.P; y = mixN(from, to, k); } }
    return [y, k];
  };
  scene({
    id: 'around', name: 'You climb on yourself', kind: 'Getting around, for every Duplicator', length: 84, night: false,
    cam: { target: [0.4, 3.2, 0], yaw: SIDE + 0.18, pitch: 0.1, dist: 10.6 },
    camFor(o) { return o.v === 'ladder' ? { target: [-0.1, 1.7, 0], yaw: SIDE + 0.62, pitch: 0.16, dist: 6.4 } : o.v === 'bridge' ? { target: [0.7, 3.5, 0], yaw: SIDE + 0.24, pitch: 0.24, dist: 9.6 } : o.v === 'leap' ? { target: [0.6, 1.2, 0], yaw: SIDE + 0.22, pitch: 0.18, dist: 8.2 } : this.cam; },
    options: [{ key: 'v', label: 'Movement', start: 0, values: [['leg', 'Leg-Up'], ['ladder', 'Ladder'], ['bridge', 'Bridge'], ['leap', 'Leapfrog']] }],
    about: 'Cupped hands, and up you go. Two of you against a wall, the bottom one always climbing over the top, as fast as you can run on the flat. Run off an edge and there you are already, holding on to your own ankles, all the way across. And sprinting, you vault your own back, and it gets up and vaults yours, and every leap is longer.',
    beats: [[0, 'A ledge six blocks up'], [7, 'Another of you runs on ahead and turns round'], [20, 'A foot in its hands'], [24, 'And up'], [42, 'Over the edge'], [50, 'It folds up after you']],
    beatsBy: { ladder: [[0, 'A wall'], [6, 'Two of you'], [14, 'One on the other\'s shoulders'], [20, 'The bottom one climbs over the top'], [26, 'And again, and again'], [64, 'Over'], [72, 'And one of you']], bridge: [[0, 'Running, and there\'s a gap'], [10, 'One of you holds on behind'], [15, 'The next holds its ankles'], [19, 'You run across your own backs'], [30, 'So can a friend'], [54, 'All home']], leap: [[0, 'Sprinting'], [8, 'Over your own back'], [22, 'It gets up, and goes over yours'], [38, 'And each one\'s longer than the last'], [54, 'Home']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['None of the ones underfoot are entities: the server moves only you, on one path worked out when you leave the ground', 'Bridge puts down real footing (a hidden, short-lived floor), so friends and other mods\' mobs can use it', 'Speeds stay under 3.9 blocks a tick; anything faster needs its own packet'],
    stage(c, o) {
      if (!c.solid()) return; const top = (y, h) => y === h - 1 ? GRASS : y > h - 3 ? DIRT : STONE;
      if (o.v === 'leg') for (let x = 0; x < 3; x++) for (let z = -2; z < 2; z++) for (let y = 0; y < 6; y++) block(c, 2.5 + x, y + 0.5, z + 0.5, top(y, 6));
      if (o.v === 'ladder') for (let x = 0; x < 3; x++) for (let z = -2; z < 3; z++) for (let y = 0; y < 14; y++) if (x < 1 || y === 13 || z === -2 || z === 2) block(c, 1 + x, y + 0.5, z, top(y, 14));
      if (o.v === 'bridge') for (const [x0, n] of [[-6, 4], [3.5, 5]]) for (let x = 0; x < n; x++) for (let z = -2; z < 2; z++) for (let y = 0; y < 4; y++) block(c, x0 + x + 0.5, y + 0.5, z + 0.5, top(y, 4));
      if (o.v === 'leap') { for (let z = -2; z < 2; z++) for (let y = 0; y < 2; y++) block(c, 5.8, y + 0.5, z + 0.5, STONE); tree(c, -3, -5); tree(c, 4, -6, 5); tree(c, 11, -5.5, 4); }
    },
    follow(t, o) { if (o.v === 'ladder') { const a = (climb(0, t)[0] + climb(1, t)[0]) / 2; let m = 0; for (let i = -6; i <= 6; i++) m += (climb(0, t + i)[0] + climb(1, t + i)[0]) / 2; return [0.9 * smooth(60, 72, t), Math.min(12.6, m / 13), 0 * a]; } if (o.v === 'leap') return [mixN(-6.5, 8.2, clamp(t / 54, 0, 1) ** 1.15), 0, 0]; return [0, 0, 0]; },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'ladder') {
        const wallPose = (y, k) => k < 0 ? { raiseR: 2.0, raiseL: 2.0, spreadR: 0.15, spreadL: 0.15, lean: 0.12, legR: -0.12, legL: 0.12, headPitch: 0.1 } : { raiseR: 2.5 + 0.5 * Math.sin(k * TAU), raiseL: 2.5 - 0.5 * Math.sin(k * TAU), legR: 0.6 + 0.6 * Math.sin(k * TAU), legL: 0.6 - 0.6 * Math.sin(k * TAU), lean: 0.18 };
        const place = who => { const [y, k] = climb(who, t), over = smooth(LAD.H - 1.2, LAD.H, y), out = k < 0 ? 0 : Math.sin(PI * k), x0 = who ? mixN(-1.5, 0.12, smooth(12, 16, t)) : mixN(-2.6, 0.12, smooth(0, 11, t)); return { p: [x0 - 0.42 * out + over * (who ? 1.4 : 2.1), y, (who ? 0.1 : 0) + 0.34 * out * (who ? 1 : -1)], k, over }; };
        const A = place(0), B = place(1), run = gait(t), standing = q => q.over > 0.95 ? posed([[62, LAND], [76, S.stand]], t) : wallPose(q.p[1], q.k);
        person(c, 'hero', A.p, 0, t < 10 ? run : standing(A)); you(c, A.p, t);
        if (t >= 5 && t < 74) { const k = splitOff(c, A.p, B.p, 5, t, { yaw: 0 }); fill(c, 'hero', B.p, 0, t < 13 ? S.stand : standing(B), k, OUT); }
        if (t >= 74) { foldHome(c, B.p, A.p, 74, t, { n: 2 }); }
        for (let i = 0; i < 9; i++) { const s = LAD.T0 + i * LAD.P; struck(c, [0.05, i * 1.8 + (i ? 1.42 : 0.05), 0], [0, 1, 0], s + 1, t, OUT, { r: 0.5, chips: 3, cup: 0.05, seed: i }); }
        return;
      }
      if (v === 'bridge') {
        const X = tt => mixN(-6.4, 5.4, clamp(tt / 42, 0, 1)), hop = 0.0, x = X(t), fx = X(t - 11), stop = t > 42, stop2 = t > 53;
        const hips = [-1.4, 0.45, 2.3], press = q => [x, fx].reduce((m, r) => Math.max(m, Math.exp(-((r - q) ** 2) * 1.6)), 0), home = i => 54 + i * 3, floor = q => q < -2 || q > 3.5 ? 4 : 4 - 0.2 * Math.max(...hips.map((h, i) => press(h) * Math.exp(-((q - h) ** 2) * 1.2)));
        hips.forEach((h, i) => {
          const on1 = 9 + i * 5, dip = 0.24 * press(h) + 0.05, p = [h, 3.18 - dip, 0], lie = { tumble: PI / 2, raiseR: 2.95, raiseL: 2.95, legR: 0.05, legL: -0.05, headPitch: -0.5 };
          if (t < on1 || t > home(i) + 9) return;
          if (t >= home(i)) { foldHome(c, [h, 3.4, 0], [5.4, 4, 0], home(i), t, { n: 3 }); return; }
          const from = i ? [hips[i - 1], 3.3, 0] : [-2.6, 4, 0]; if (t < on1 + 7) chain(c, from, [h, 3.4, 0], easeOut((t - on1) / 4), smooth(on1 + 3, on1 + 7, t), { n: 2 }); fill(c, 'hero', p, 0, lie, clamp((t - on1 - 3) / 4, 0, 1), OUT);
        });
        const g = gait(t), me2 = [x, floor(x) + hop, 0], fr = [fx, floor(fx), 0]; person(c, 'hero', me2, stop ? mixA(0, PI, smooth(44, 50, t)) : 0, stop ? posed([[42, LAND], [50, S.stand]], t) : g); you(c, me2, t);
        person(c, 'ally', fr, 0, stop2 ? S.stand : gait(t, 1, 0.85)); homeRim(c, { p: me2, yaw: PI, pose: S.stand }, t, 62); homeRim(c, { p: me2, yaw: PI, pose: S.stand }, t, 68);
        return;
      }
      if (v === 'leap') {
        const leap = (t0, t1, x0, x1, h) => tt => { const k = clamp((tt - t0) / (t1 - t0), 0, 1); return [mixN(x0, x1, k), h * 4 * k * (1 - k)]; }, L1 = leap(8, 18, -5.3, -1.4, 1.5), L2 = leap(23, 34, -2.4, 3.3, 1.9), L3 = leap(39, 52, 2.2, 9.6, 2.9);
        const U = t < 8 ? [mixN(-9, -5.3, t / 8), 0] : t < 18 ? L1(t) : t < 33 ? [-1.4, 0] : t < 39 ? [mixN(-1.4, 2.2, (t - 33) / 6), 0] : L3(t), V = t < 19 ? [-4.2, 0] : t < 23 ? [mixN(-4.2, -2.4, (t - 19) / 4), 0] : t < 34 ? L2(t) : [3.3, 0];
        const fly = (t0, t1) => posed([[t0, { raiseR: 1.2, raiseL: 1.2, lean: 0.6, legR: 0.3, legL: -0.4 }], [t0 + 2.5, { raiseR: 0.3, raiseL: 0.3, lean: 0.55, spreadR: 0.3, spreadL: 0.3, legR: 0.9, legL: 0.8 }], [(t0 + t1) / 2, { raiseR: 1.8, raiseL: 1.8, spreadR: 0.9, spreadL: 0.9, lean: 0.1, legR: 0.6, legL: -0.5 }], [t1, LAND]], t);
        const pu = t < 8 ? gait(t, 1.2) : t < 18 ? fly(8, 18) : t < 33 ? posed([[18, LAND], [22, S.vault], [31, S.vault], [33, S.stand]], t) : t < 39 ? gait(t, 1.2) : posed([[52, LAND], [64, S.stand]], t < 52 ? 52 : t), pv = t < 16 ? S.vault : t < 19 ? mixPose(S.vault, S.stand, (t - 16) / 3) : t < 23 ? gait(t, 1.2) : t < 34 ? fly(23, 34) : posed([[34, LAND], [38, S.vault], [46, S.vault], [52, S.stand]], t);
        const up = [U[0], U[1], 0]; person(c, 'hero', up, 0, t >= 39 && t < 52 ? fly(39, 52) : pu); you(c, up, t);
        const vp = [V[0], V[1], 0]; if (t < 54) { const k = t < 9 ? splitOff(c, [Math.min(U[0], -5.6), 0, 0], vp, 0.5, t, { yaw: 0 }) : 1; if (t >= 1) fill(c, 'hero', vp, 0, pv, k, OUT); } else foldHome(c, vp, up, 54, t, { n: 4 });
        homeRim(c, { p: up, yaw: 0, pose: S.stand }, t, 61);
        [[10, -4.2], [25, -1.4], [41, 3.3]].forEach(([tt, x], i) => struck(c, [x + 0.05, 1.16, 0], [0.1, 1, 0.1], tt, t, OUT, { r: 0.55 + i * 0.2, chips: 4 + i * 3, cup: 0.05, seed: i }));
        for (const [x, a, b] of [[-1.4, 9, 18], [3.3, 25, 34], [9.6, 42, 52]]) feet(c, [x, 0, 0], 0, clamp((t - a) / 4, 0, 1), OUT, 1 - smooth(b - 3, b + 1, t));
        return;
      }
      // leg-up
      const Q = [0, 0, 0], e = clamp((t - 23) / 19, 0, 1), x = t < 20 ? mixN(-5.0, -0.62, clamp(t / 20, 0, 1)) : t < 23 ? -0.62 : mixN(-0.62, 2.8, smooth(0.2, 1, e)), y = t < 16 ? 0 : t < 20 ? 0.75 * easeOut((t - 16) / 4) : t < 23 ? 0.75 - 0.14 * Math.sin(PI * (t - 20) / 3) : mixN(0.75, 6, e) + 1.5 * 4 * e * (1 - e), p = [x, y, 0];
      const pose = t < 16 ? gait(t) : posed([[16, { legR: 1.0, legL: -0.4, raiseR: 0.6, raiseL: 0.8, lean: 0.2 }], [20, { legR: 0.75, legL: -0.2, raiseR: 1.4, raiseL: 1.4, lean: 0.25 }], [23, { legR: 0.6, legL: -0.1, raiseR: 0.4, raiseL: 0.4, lean: 0.35 }], [27, { raiseR: 2.8, raiseL: 2.7, legR: 0.05, legL: -0.25, lean: -0.05 }], [36, S.air], [42, LAND], [54, S.stand]], t);
      const yaw = mixA(0, PI, smooth(48, 54, t)); person(c, 'hero', p, yaw, pose); you(c, p, t);
      const bp = posed([[0, S.stand], [14, S.cup], [20, S.cup], [22, Object.assign({}, S.cup, { lean: 0.68, legR: -0.4, legL: 0.6 })], [26, S.heave], [34, S.heave], [44, { headPitch: -0.9, raiseR: 0.1, raiseL: 0.1 }]], t);
      if (t < 52) { const k = splitOff(c, [Math.min(x, -1.9), 0, 0], Q, 4, t, { yaw: PI }); fill(c, 'hero', Q, PI, bp, k, OUT); } else foldHome(c, Q, p, 52, t, { zig: 0.6, n: 6 });
      struck(c, [-0.6, 0.72, 0], [0.1, 1, 0.1], 23, t, OUT, { r: 0.9, chips: 10, cup: 0.05 }); feet(c, [2.8, 5.98, 0], 0, clamp((t - 26) / 5, 0, 1), OUT, 1 - smooth(39, 44, t)); homeRim(c, { p, yaw, pose }, t, 59);
    },
  });

  // ---------------------------------------------------------------- Light Work, and one pack
  const ORE = [rgb(0x2b2b2e), rgb(0xd8a78a), rgb(0xf2c84b)];
  const DIG = (() => { const cells = []; for (let d = 0; d < 3; d++) for (const y of [1, 0]) for (const z of [0, -1, 1]) cells.push({ d, y, z, t: 14 + (d * 2 + (1 - y)) * 9 + d * 4, ore: [0, 0, 3, 1, 0, 2, 0, 3, 0, 0, 1, 0, 3, 0, 1, 2, 0, 0][cells.length] }); return cells; })();
  scene({
    id: 'work', name: 'Light Work', kind: 'What you do, they do; and it\'s one pack', length: 92, night: true,
    cam: { target: [0.8, 1.15, 0], yaw: SIDE + 0.34, pitch: 0.3, dist: 6.6 },
    about: 'Not everything\'s a fight. You swing a pick, so they swing it too, each on the next block along. There\'s one pack between you and it\'s on your back, so whatever any of them breaks comes home to you, and there\'s one pickaxe, and it wears out three times as fast. Nothing you carry can ever be copied, because there was only ever one of it.',
    beats: [[0, 'Three of you, one pickaxe, in three pairs of hands'], [14, 'One swing. Three blocks'], [20, 'All of it comes home to one pack'], [34, 'Step forward'], [36, 'And again']],
    build: ['Each block is broken by the owner, through the owner\'s own use, so permissions, claims and other mods all see a player', 'Loot is Inventory.add on the owner; a full pack leaves it on the ground where it fell', 'One pickaxe: its wear is counted once for each block'],
    stage(c) { if (!c.solid()) return; for (let x = 0; x < 4; x++) for (let z = -4; z <= 1; z++) for (let y = 0; y < 4; y++) if (!(x < 3 && y < 2 && Math.abs(z) <= 1)) block(c, 0.95 + x, y + 0.5, z, y === 3 ? GRASS : STONE); c.box([0.36, 2.2, -2.2], 0.05, 0.28, 0.05, 0, 0, -0.35, WOOD, 1); c.box([0.28, 2.5, -2.2], 0.06, 0.06, 0.06, 0, 0, 0, rgb(0xffd27a), 1); },
    draw(c, t) {
      if (c.glow()) c.glowAt([0.26, 2.53, -2.2], 0.9 + 0.05 * Math.sin(t * 0.9), rgb(0xffa040), 0.7 - 0.45 * c.daylight);
      const hits = [14, 23, 36, 45, 58, 67], sx = tt => -0.25 + smooth(26, 33, tt) + smooth(48, 55, tt), keys = blows(S.stand, hits.map(h => [h, S.pick0, S.pick1, 2, 6]));
      for (const b of DIG) {
        if (t < b.t) { const h = [0.95 + b.d, b.y + 0.5, b.z]; block(c, ...h, STONE); if (b.ore && c.solid()) for (let i = 0; i < 4; i++) c.box([h[0] - 0.49, h[1] - 0.25 + 0.5 * hash(i, b.t), h[2] - 0.28 + 0.56 * hash(b.t + b.z, i)], 0.03, 0.07, 0.08, 0, 0, 0, ORE[b.ore - 1], 1); continue; }
        K.chips(c, [0.6 + b.d, b.y + 0.5, b.z], [-1, 0.4, 0], b.t, t, STONE, 7, b.t + b.z, 12, 0.14);
        const e = (t - b.t - 2) / 10; if (e > 0 && e < 1) { const pack = [sx(t) - 0.3, 1.05, 0], q = add(lerp([0.9 + b.d, b.y + 0.5, b.z], pack, easeIn(e)), [0, 0.8 * Math.sin(PI * e), 0]); if (c.solid()) c.box(q, 0.11 * (1 - 0.4 * e), 0.11 * (1 - 0.4 * e), 0.11 * (1 - 0.4 * e), 0, t * 0.2, 0, b.ore ? mixc(ORE[b.ore - 1], STONE, 0.15) : STONE, 1); else if (c.glow()) c.glowAt(q, 0.26, CORAL, 0.5); }
      }
      for (const z of [0, -1, 1]) {
        const d = z ? 0.8 : 0, p = [sx(t - d * 1.6), 0, z], v = (sx(t + 0.5 - d) - sx(t - 0.5 - d)), po = Object.assign({}, posed(keys, t - d)); if (v > 0.03) { const g = Math.sin(t * 0.9 + z); po.legR = 0.5 * g; po.legL = -0.5 * g; }
        const a = [-1.6, 0, 0], k = z ? splitOff(c, [sx(0), 0, 0], p, -4 + (z > 0 ? 1.5 : 0), t, { yaw: 0, item: 'pick' }) : 1; void a; fill(c, 'hero', p, 0, po, k, OUT, { item: 'pick' }); if (!z) { you(c, p, t); for (const b of DIG) if (!b.z) homeRim(c, { p, yaw: 0, pose: po }, t, b.t + 11, 'pick', 0.7); }
      }
      hits.forEach((h, i) => { const y = i % 2 ? 0.5 : 1.5, x = 0.42 + (i >> 1); for (const z of [0, -1, 1]) struck(c, [x, y, z], [-1, 0.05, 0.2], h, t, OUT, { of: 3, got: 1, from: z + 1, r: 0.5, chips: 0 }); });
    },
  });

  // ---------------------------------------------------------------- Two evolutions of All Together
  scene({
    id: 'evolutions', name: 'One by One, or Heave', kind: 'Evolution of All Together, Level 10: pick one', length: 88, night: false,
    cam: { target: [0, 0.95, 0], yaw: SIDE + 0.1, pitch: 0.46, dist: 6.2 },
    camFor(o) { return o.v === 'heave' ? { target: [0, 3.5, 0], yaw: SIDE + 0.12, pitch: 0.08, dist: 10.4 } : this.cam; },
    options: [{ key: 'v', label: 'Evolution', start: 0, values: [['one', 'One by One'], ['heave', 'Heave']] }],
    about: 'One by One gives up the single great blow for a wave of small ones, round and round, each from the next one along, and the fan fills up share by share like a clock. It never gets to lift a hand. Heave gets everyone underneath and throws it as high as a tower. Then you all look up, and wait.',
    beats: [[0, 'Four of you round it'], [14, 'One'], [18, 'The next one along'], [26, 'A full circle'], [30, 'Round again. It never gets a blow in'], [54, 'And everyone']],
    beatsBy: { heave: [[0, 'Four of you, and hands under it'], [22, 'Heave'], [34, 'You all look up'], [50, 'You all take half a step back'], [64, 'And here it comes']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Each blow of the wave is its own hit a fifth of a second apart, under a timer of its own so none is eaten', 'Heave is one lift; where it lands is fixed when it leaves, and everyone walks there'],
    draw(c, t) {
      const F = [0, 0, 0], A = [PI + 0.35, PI - 1.2, 0.35, -1.2 + 0.0], n = 4, spot = (i, r) => [Math.cos(A[i]) * r, 0, Math.sin(A[i]) * r], poses = [[S.jab0, S.jab1], [S.hook0, S.hook1], [S.kick0, S.kick1], [S.jab0, S.jab1]];
      if (this.opt.v === 'heave') {
        const up = 23, dn = 66, k = clamp((t - up) / (dn - up), 0, 1), y = 6.4 * 4 * k * (1 - k), fly = t > up && t < dn, low = smooth(8, 16, t) * (t < up ? 1 : 0);
        for (let i = 0; i < n; i++) {
          const r = mixN(1.6, 0.95, smooth(6, 13, t)) + 0.35 * smooth(46, 54, t), p = spot(i, r), po = posed([[0, S.guard], [8, S.guard], [15, { raiseR: 0.7, raiseL: 0.7, lean: 0.62, legR: -0.4, legL: 0.55 }], [20, { raiseR: 0.6, raiseL: 0.6, lean: 0.7, legR: -0.5, legL: 0.65 }], [24, S.heave], [30, S.heave], [38, { headPitch: -0.95, raiseR: 0.15, raiseL: 0.15, lean: -0.08 }], [54, { headPitch: -0.95, raiseR: 0.6, raiseL: 0.9, lean: -0.08, legR: -0.3, legL: 0.3 }], [61, { headPitch: -0.7, raiseR: -0.6, raiseL: 1.6, lean: 0.12, legR: -0.4, legL: 0.4, turn: 0.4 }], [66, { headPitch: -0.7, raiseR: 2.75, raiseL: -0.3, lean: -0.1, legR: -0.3, legL: 0.35, turn: -0.4 }], [72, { raiseR: 2.7, raiseL: -0.2, legR: -0.3, legL: 0.35 }], [84, S.stand]], t - (i ? 0.8 : 0));
          person(c, 'hero', p, yawTo(p, F), po); if (!i) you(c, p, t); feet(c, spot(i, 1.3), yawTo(p, F), clamp((t - 40 - i) / 6, 0, 1), OUT, 1 - smooth(50, 56, t));
        }
        const z = t < up ? { p: [0, 0.35 * low, 0], tumble: -0.5 * low } : fly ? { p: [0, 0.35 + y, 0], tumble: -0.5 - 9.0 * k } : null;
        if (z) K.figure(c, 'zombie', z.p, PI, { raiseR: 1.6 + (fly ? 0.8 * Math.sin(t * 0.9) : 0), raiseL: 1.6 - (fly ? 0.8 * Math.sin(t * 0.9) : 0), legR: fly ? 0.7 * Math.sin(t * 0.8) : 0, legL: fly ? -0.7 * Math.sin(t * 0.8) : 0, tumble: z.tumble, armour: { chest: true } });
        else foe(c, [0.2, 1.2 * (1 - smooth(66, 78, t)), 0], PI, t, { hits: [[66, 2.6, true]], dir: [1, 0, 0.35], lift: 1.6, over: 14, turns: 1.45 });
        ruff(c, F, [0, 1, 2, 3].map(i => spot(i, 1)), 23, t, OUT, { r: 1.4, y: 1.2 }); ruff(c, F, [0, 1, 2, 3].map(i => spot(i, 1)), 66, t, OUT, { r: 2.6, y: 2.1, cup: 0.5, chips: 24 });
        if (fly) for (let i = 0; i < 4; i++) feet(c, [0.15 * Math.cos(i), 0, 0.15 * Math.sin(i * 2)], i, 0, OUT); return;
      }
      const T = i => 14 + i * 4, last = 54, sides = [0, 1, 2, 3];
      let dx = 0, dz = 0; for (let i = 0; i < 8; i++) { const w = fade(t - T(i), 9, 1.5, 7) * 0.3; dx -= Math.cos(A[i % 4]) * w; dz -= Math.sin(A[i % 4]) * w; }
      for (const i of sides) { const p = spot(i, mixN(2.0, 1.2, smooth(0, 10, t))), po = posed(blows(S.guard, [[T(i), ...poses[i], 2, 6], [T(i + 4), ...poses[i], 2, 6], [last, S.kick0, S.kick1]]), t); person(c, 'hero', p, yawTo(p, F), po); if (!i) you(c, p, t); feet(c, spot(i, 1.2), yawTo(p, F), clamp(t / 5, 0, 1), OUT, 1 - smooth(8, 12, t)); }
      const hurt = Math.max(...Array.from({ length: 8 }, (_, i) => fade(t - T(i), 5, 0.5, 4)), 0);
      if (t < last) K.figure(c, 'zombie', [dx, 0, dz], PI - 0.5 * Math.sin(t * 0.4) * (t > 14 ? 1 : 0), { hurt, raiseR: 1.3 + 0.5 * hurt, raiseL: 1.3 + 0.8 * hurt, spreadR: 0.5 * hurt, spreadL: 0.5 * hurt, tumble: -dx * 0.8, roll: dz * 0.8, armour: { chest: true } }); else foe(c, F, PI, t, { hits: [[last, 0.4, true]], dir: [0.5, 0, -1], lift: 1.7, over: 20, armour: {} });
      for (let r = 0; r < 2; r++) for (const i of sides) { const h = T(i + r * 4), end = T(3 + r * 4) + 4; if (t < h || t > end + 5) continue; const m = Math.atan2(Math.cos(A[i]), Math.sin(A[i])) / TAU; fan(c, [0, 0.95, 0], UP, 1.45, clamp((t - h + 0.6) / 3, 0, 1), smooth(end, end + 5, t), OUT, { parts: [[m - 0.12, m + 0.12]], cup: 0.42, hub: 0.24, pleats: 20 }); K.chips(c, [0, 1.2, 0], [-Math.cos(A[i]), 0.3, -Math.sin(A[i])], h, t, CIT, 5, i + r * 4, 12, 0.15); }
      ruff(c, F, sides.map(i => spot(i, 1)), last, t, OUT, { r: 2.0, chips: 20 });
    },
  });

  // ---------------------------------------------------------------- Chain Reaction
  const CR = (() => {
    const A0 = PI * 0.86, go = 26, end = 62, turn = TAU * 1.32, A = t => t < go ? A0 - 0.22 * smooth(18, go, t) : A0 - 0.22 + turn * (0.25 * clamp((t - go) / (end - go), 0, 1.0) ** 1.0 + 0.75 * clamp((t - go) / (end - go), 0, 1) ** 2.2);
    const F = [[4.6, -0.9], [7.0, 0.35], [3.2, 1.6], [6.2, 2.0], [7.8, -1.6], [5.2, -2.2]].map(([r, a]) => { let h = 999; for (let t = go; t < end; t += 0.25) { const d = wrap(A(t) - a); if (Math.abs(d) < 0.14) { h = t; break; } } return { r, a, h }; });
    return { A0, go, end, A, F };
  })();
  scene({
    id: 'chainreaction', name: 'Chain Reaction', kind: 'Signature, Level 10', length: 92, night: false,
    cam: { target: [0, 0.8, 0], yaw: SIDE + 0.12, pitch: 0.52, dist: 17 },
    about: 'You hold out a hand, and one of you takes it, and holds out a hand. When there are seven of you in a row you start to turn. The one on the end has furthest to go, so it runs, then it flies, and the whole line comes round like a gate off its hinges.',
    beats: [[0, 'They\'re all round you'], [6, 'You hold out a hand. Somebody takes it'], [20, 'Seven of you. You lean back'], [26, 'And turn'], [40, 'The one on the end is off the ground'], [58, 'All the way round, and more'], [64, 'And let go']],
    build: ['The server turns one line about you and strikes each foe on the tick it passes', 'Its end moves fastest, so it hits hardest: the hurt goes up with how far out they stand', 'The footprints of the whole circle are down before the line opens'],
    draw(c, t) {
      const { A, go, end, F } = CR, a = A(t), sp = clamp((A(t + 0.5) - A(t - 0.5)) / 0.42, 0, 1), GAP = 1.32, n = 7;
      if (!c.solid()) for (let i = 0; i < 40; i++) { const q = i / 40 * TAU; feet(c, [Math.cos(q) * 8.4, 0, Math.sin(q) * 8.4], q + PI / 2, clamp((t - 4 - i * 0.35) / 4, 0, 1), OUT, 1 - smooth(go + 6, go + 16, t)); }
      const at = i => { const lag = 0.035 * i * sp, q = a - lag, r = GAP * i, y = 1.25 * sp ** 2 * (i / 6) ** 1.8; return [[Math.cos(q) * r, y, Math.sin(q) * r], q + PI / 2, q]; };
      if (t < end + 2) for (let i = 0; i < n; i++) {
        const born = 6 + i * 2.1, [p, yaw] = at(i), out = i / 6, run = Math.sin(t * (0.6 + 0.7 * sp) + i * 1.3) * (0.15 + 0.85 * sp) * (1 - smooth(0.5, 0.95, sp * out)), fly = smooth(0.35, 0.9, sp * (0.35 + 0.65 * out));
        const k = i ? clamp((t - born) / 5, 0, 1) : 1, pull = t < go ? smooth(18, go, t) : 0, pose = { spreadR: i ? 0.95 - 0.1 * sp : 0.3, spreadL: i < n - 1 ? 0.95 + 0.1 * sp : 0.5 + 0.7 * sp, lean: 0.25 * sp + 0.35 * fly - 0.12 * pull, legR: run - 0.75 * fly + 0.15 * Math.sin(t * 0.8 + i) * fly, legL: -run - 0.9 * fly - 0.15 * Math.sin(t * 0.8 + i) * fly, roll: -0.14 * sp * out, headPitch: -0.3 * fly };
        if (i && t < born) continue; const y0 = i && t < born + 5 ? at(i - 1)[0] : null; if (y0) chain(c, y0, p, easeOut((t - born) / 3), smooth(born + 2, born + 5, t), { n: 1 });
        fill(c, 'hero', p, yaw, pose, k, OUT); if (!i) you(c, p, t);
      } else {
        const E = at(6)[0], pose = posed([[end + 2, S.hug], [end + 14, S.stand]], t); E[1] = 0; person(c, 'hero', [0, 0, 0], a + PI / 2, pose); you(c, [0, 0, 0], t); const Ez = [Math.cos(A(end)) * 7.9, 0.4, Math.sin(A(end)) * 7.9]; foldHome(c, Ez, [0, 0, 0], end + 2, t, { n: 6 }); homeRim(c, { p: [0, 0, 0], yaw: a + PI / 2, pose }, t, end + 9);
      }
      F.forEach(({ r, a: q, h }, i) => { const p = [Math.cos(q) * r, 0, Math.sin(q) * r], tan = [-Math.sin(q) + 0.45 * Math.cos(q), 0, Math.cos(q) + 0.45 * Math.sin(q)]; foe(c, p, yawTo(p, [0, 0, 0]), t, { walk: t > 200, hits: [[h, 1.8 + r * 0.35, true]], dir: norm(tan), lift: 0.8 + r * 0.16, over: 17, seed: i }); struck(c, chest(p), norm(tan), h, t, OUT, { of: 7, got: 7, r: 0.7 + r * 0.09, seed: i }); });
    },
  });

  // ---------------------------------------------------------------- Full House, and Beside Yourself
  /** The join between two of you that won't close: a little cream bellows from one to the other, working. */
  function bellows(c, a, b, k) {
    if (!c.solid() || k < 0.05) return;
    const d = norm(sub([b[0], 0, b[2]], [a[0], 0, a[2]])), sd = norm(cross(d, UP)), n = 6, q = (i, y) => add(add(lerp(a, b, i / n), [0, y, 0]), mul(sd, (i % 2 ? 0.2 : 0.06)));
    for (let i = 0; i < n; i++) for (const m of [1, -1]) { const w = p => m > 0 ? p : add(p, mul(sd, -2 * dot(sub(p, a), sd))); c.quad(w(q(i, 0.12)), w(q(i + 1, 0.12)), w(q(i + 1, 1.5)), w(q(i, 1.5)), paperCol(c, i % 2 ? CREAM_D : CREAM), 1, 1, 1, 1); }
  }
  const GRID = (() => { const g = []; [[0, 6], [1, 5], [2, 5]].forEach(([r, n]) => { for (let i = 0; i < n; i++) g.push([-r * 1.15, (i - (n - 1) / 2) * 1.12]); }); g.sort((a, b) => (a[0] === b[0] ? 0 : b[0] - a[0]) || Math.abs(a[1]) - Math.abs(b[1])); return g; })();
  scene({
    id: 'fullhouse', name: 'Full House', kind: 'The overcharge, and what it costs', length: 96, night: false,
    cam: { target: [0.2, 0.9, 0], yaw: SIDE + 0.42, pitch: 0.42, dist: 10.4 },
    camFor(o) { return o.v === 'after' ? { target: [0.1, 1.05, 0.1], yaw: SIDE + 1.0, pitch: 0.26, dist: 5.2 } : this.cam; },
    options: [{ key: 'v', label: 'Which', start: 0, values: [['full', 'Full House'], ['after', 'Beside Yourself']] }],
    about: 'For eight seconds there\'s no limit. Every one of you splits again, and again, up to sixteen, all in step, and your hearts don\'t get any thinner. The price is that they all come home at once, and there isn\'t room. Two of you won\'t line up. Everything you do happens twice, the second time late, and every blow lands twice. Stand still and it passes sooner, if you dare.',
    beats: [[0, 'The pages behind you stand open'], [9, 'Every one of you splits'], [17, 'And again. Sixteen'], [36, 'One blow, and the front of them\'s gone'], [48, 'Forward'], [60, 'All of you'], [70, 'And all home at once']],
    beatsBy: { after: [[0, 'Two of you that won\'t line up'], [16, 'You strike...'], [21, '...and strike, late, and a little to the wrong side'], [36, 'And it finds you both'], [46, 'Stand still'], [70, 'There. One of you']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Past your own five, the crowd isn\'t entities: one shape on the server, drawn sixteen times', 'The second you is drawn from the same pose buffer, five ticks old', 'It lasts 3 seconds and one more for each second past 8, counted on the server'],
    draw(c, t) {
      if (this.opt.v === 'after') {
        const calm = smooth(46, 70, t), off = 1 - calm, j = (s, a) => a * (Math.sin(t * 1.7 * s) * 0.6 + Math.sin(t * 2.9 * s + 1) * 0.4), one = t > 70;
        const keys = blows(S.guard, [[16, S.cut0, S.cut1]]).concat([[34, S.guard], [37, S.reel], [44, S.reel], [50, S.stand]]), H = [-0.8, 0, 0], gap = one ? 0 : off, P = [H[0] + 0.07 * j(1, gap), 0, H[2] - 0.2 * gap + 0.06 * j(1.2, gap)], Q = [H[0] - 0.22 * gap + 0.09 * j(0.9, gap), 0.03 * Math.abs(j(1.3, gap)), H[2] + 0.5 * gap + 0.09 * j(1.1, gap)];
        const p1 = posed(keys, t), p2 = posed(keys, t - 5 * (one ? 0 : 1)), y2 = 0.22 * gap;
        person(c, 'hero', P, 0, p1, 'sword'); you(c, P, t); if (!one) { person(c, 'hero', Q, y2, p2, 'sword'); bellows(c, P, Q, gap); }
        const Z = [0.85, 0, 0.05]; foe(c, Z, PI, t, { swings: [36, 60], hits: [[16, 0.15], [21, 0.15]], dir: [1, 0, 0.1], armour: { chest: true, helmet: true } });
        struck(c, [0.75, 1.25, -0.1], [1, 0.1, 0.35], 16, t, OUT, { r: 0.95, of: 1 }); struck(c, [0.8, 1.05, 0.5], [1, 0.1, 0.5], 21, t, OUT, { r: 0.7, of: 1, chips: 4 });
        struck(c, [-0.55, 1.25, -0.15], [-1, 0.1, 0.4], 36, t, HOME, { r: 0.75, of: 1 }); struck(c, [-0.7, 1.15, 0.4], [-1, 0.1, 0.4], 38, t, HOME, { r: 0.75, of: 1 });
        hearts(c, [-0.8, 2.25, 0.05], 10, t < 36 ? 8 : t < 38 ? 6 : 4); if (one) rim(c, 'hero', P, 0, p1, JOIN, 1 - smooth(70, 80, t), { item: 'sword' });
        return;
      }
      const front = tt => -3.2 + 1.55 * smooth(26, 33, tt) + 1.7 * smooth(39, 45, tt) + 1.7 * smooth(51, 57, tt), hits = [36, 48, 60], keys = blows(S.guard, hits.map(h => [h, S.cut0, S.cut1, 3, 7])), slot = (i, tt) => [front(tt) + GRID[i][0], 0, GRID[i][1]], walking = Math.abs(front(t + 0.5) - front(t - 0.5)) > 0.04, H0 = slot(0, t);
      if (t < 72) for (let i = 0; i < 16; i++) {
        const born = i < 5 ? -20 : i < 10 ? 9 + (i - 5) * 0.7 : 17 + (i - 10) * 0.7, parent = i < 5 ? 0 : i < 10 ? i - 5 : i - 10; if (t < born) continue;
        const p = slot(i, t), d = i ? 0.8 + 0.12 * (i % 3) : 0, po = Object.assign({}, t < 26 ? posed([[0, S.stand], [6, S.stand], [9, S.call], [20, S.call], [26, S.guard]], t - d) : posed(keys, t - d)); if (walking) { const g = Math.sin(t * 0.95) * 0.6; po.legR = g; po.legL = -g; }
        const k = i < 5 ? 1 : clamp((t - born - 4) / 4, 0, 1); if (i >= 5 && t < born + 8) chain(c, slot(parent, t), p, easeOut((t - born) / 4), smooth(born + 3, born + 8, t), { n: 2, item: 'sword' });
        fill(c, 'hero', p, 0, po, k, OUT, { item: 'sword' }); if (!i) { you(c, p, t); if (t < 12) leaves(c, p, 0, po, 4, { open: 1.6 + 0.2 * Math.sin(t * 0.5), a: 1, C: OUT, item: 'sword' }); } feet(c, slot(i, 26), 0, clamp((t - born + 3) / 4, 0, 1), OUT, i < 5 ? 0 : 1 - smooth(born + 8, born + 14, t));
        if (i % 2 === 0 && t < hits[2]) void 0;
      } else {
        const pose = posed([[72, S.hug], [82, S.reel], [92, S.guard]], t), end = 72; person(c, 'hero', H0, 0, pose, 'sword'); you(c, H0, t); for (let i = 1; i < 16; i++) foldHome(c, slot(i, 72), H0, end + (i % 4) * 0.7, t, { n: 2, item: 'sword' });
        const off = smooth(79, 82, t), jx = 0.09 * Math.sin(t * 1.7), q = add(H0, [-0.15 * off + jx * off, 0, 0.38 * off]); if (t > 79) { const p2 = posed([[72, S.hug], [82, S.reel], [92, S.guard]], t - 5); person(c, 'hero', q, 0.2, p2, 'sword'); bellows(c, H0, q, off); } homeRim(c, { p: H0, yaw: 0, pose }, t, 78, 'sword');
      }
      const W = [[-0.55, 36, 6], [1.15, 48, 6], [2.95, 60, 5]]; W.forEach(([x, h, n], w) => { for (let i = 0; i < n; i++) { const z = (i - (n - 1) / 2) * 1.15 + 0.1 * Math.sin(i * 5 + w), X = x + 0.35 * hash(i, w); foe(c, [X, 0, z], PI, t, { swings: i % 3 === w ? [h - 3] : [], walk: false, hits: [[h, 1.5 + hash(w, i), true]], dir: norm([1, 0, 0.25 * (hash(i, w + 3) - 0.5)]), lift: 0.7 + 0.7 * hash(i, 9), seed: i + w * 7 }); if (i % 2 === w % 2 || n < 6) struck(c, [X, 1.15, z], [1, 0.12, 0.25], h, t, OUT, { r: 0.95, of: 16, got: 16, chips: 5, seed: i }); } });
    },
  });

  // ---------------------------------------------------------------- Doubling
  const DB = (() => {
    const order = []; for (let i = 0; i < 8; i++) order.push(i === 0 ? 0 : (i % 2 ? 1 : -1) * Math.ceil(i / 2)); const X = []; let x = -20; for (let i = 0; i <= 260; i++) { X.push(x); const t = i / 2; x += 0.5 * (t < 8 ? 0.1 : mixN(0.1, 0.42, smooth(8, 58, t)) * (1 - 0.72 * smooth(92, 108, t))); }
    const pos = t => { const i = clamp(t * 2, 0, 259); const f = Math.floor(i); return mixN(X[f], X[f + 1], i - f); }, slot = j => [-(j >> 3) * 1.08 - 0.16 * Math.abs(order[j & 7]), order[j & 7] * 0.98 + ((j >> 3) % 2) * 0.45 - 0.5], born = j => j === 0 ? -99 : [10, 18, 26, 34, 42, 50][Math.floor(Math.log2(j))], home = j => j === 0 ? 999 : 92 + (5 - Math.floor(Math.log2(j))) * 4, parent = j => j - (1 << Math.floor(Math.log2(j)));
    return { pos, slot, born, home, parent };
  })();
  scene({
    id: 'doubling', name: 'Doubling', kind: 'Signature, Level 25', length: 126, night: false,
    cam: { target: [1.6, 0.7, 0], yaw: SIDE - 0.62, pitch: 0.34, dist: 10.6 },
    follow(t) { return [DB.pos(t) - 1.4 - 1.4 * smooth(38, 56, t) + 0.6 * smooth(60, 80, t) - 1.0 * smooth(100, 118, t), 0, 0]; },
    about: 'You start walking toward them. With each step there are twice as many of you: two, four, eight, sixteen, thirty-two, sixty-four, shoulder to shoulder, and by now they\'re running. They go over your foes like a tide. On the far side every pair folds into one, and again, and again, and you walk on, and don\'t look back.',
    beats: [[0, 'You start walking'], [10, 'Two'], [18, 'Four'], [26, 'Eight'], [34, 'Sixteen'], [42, 'Thirty-two, and running'], [50, 'Sixty-four'], [66, 'Like a tide'], [92, 'Thirty-two. Sixteen. Eight'], [112, 'One. You don\'t look back']],
    build: ['One wide shape on the server, moving along a line fixed when you take the first step; each foe is struck once', 'Sixty-four drawn on high particle settings, thirty-two on normal, sixteen on low', 'They run on the ground they cross: each one\'s height is read from the blocks under it'],
    draw(c, t) {
      const { pos, slot, born, home, parent } = DB, x = pos(t), v = pos(t + 0.5) - pos(t - 0.5), at = (j, tt) => { const s = slot(j); return [pos(tt) + s[0], 0, s[1]]; };
      let dist2 = 0; for (let i = 0; i < t; i += 2) dist2 += pos(i + 2) - pos(i); const ph = dist2 * 2.3, run = smooth(0.16, 0.36, v);
      for (let j = 0; j < 64; j++) {
        const b = born(j), h = home(j); if (t < b || t > h + 7) continue; const p = at(j, t), q = j ? at(parent(j), t) : p, s = Math.sin(ph + (j % 5) * 0.5) * mixN(0.5, 1.05, run), po = { legR: s, legL: -s, raiseR: -s * 0.9, raiseL: s * 0.9, lean: 0.06 + 0.26 * run };
        if (j && t < b + 7) { chain(c, q, p, easeOut((t - b) / 4), smooth(b + 2, b + 7, t), { n: 1 }); }
        if (t < h) fill(c, 'hero', p, 0, po, j ? clamp((t - b - 3) / 4, 0, 1) : 1, OUT); else if (t < h + 6) chain(c, p, q, 1, smooth(h, h + 6, t), { C: HOME, n: 1 });
        if (j === 0) you(c, p, t, 1, 2.45); if (j < 16 && t < 60) feet(c, [p[0] + 1.6, 0, p[2]], 0, smooth(b + 4, b + 8, t) * 0.99, OUT, 0.7 * (1 - smooth(52, 60, t)));
      }
      if (!this.hits) this.hits = [[-2.8, -2.2], [-2.0, 1.1], [-1.6, -0.6], [-0.6, 2.7], [0.2, -3.6], [0.8, 0.4], [1.6, 2.0], [2.0, -1.8], [3.2, 0.9], [3.6, -3.0]].map(([fx, z]) => { let h = 0; while (pos(h) < fx - 0.7) h += 0.25; return [fx, z, h]; });
      this.hits.forEach(([fx, z, h], i) => { foe(c, [fx, 0, z], PI, t, { swings: i % 3 ? [] : [h - 1], hits: [[h, 1.2, true]], dir: norm([1, 0, 0.3 * (hash(i, 2) - 0.5)]), lift: 0.55 + 0.5 * hash(i, 5), seed: i, over: 9 }); struck(c, [fx, 1.1, z], [1, 0.15, 0.2], h, t, OUT, { r: 1.0, of: 8, got: 8, seed: i, chips: 8 }); });
      foe(c, [0.6, 0, -7.4], mixA(PI - 1.2, PI / 2, smooth(50, 70, t)), t, { pose: { raiseR: 0.1, raiseL: 0.1 } });
    },
  });

  // ---------------------------------------------------------------- Supers
  const HEAP = [[-0.75, -0.34, 0.25, 0.2], [0.7, -0.34, 0.3, PI - 0.3], [0.05, -0.34, -0.85, PI / 2], [0.1, -0.34, 0.95, -PI / 2], [-0.45, 0.02, -0.4, 0.9], [0.5, 0.04, -0.3, PI + 0.8], [0.1, 0.06, 0.45, -1.2], [-0.15, 0.48, 0.05, 0.4], [0.15, 0.9, 0.0, 2.6]];
  scene({
    id: 'supers', name: 'The three Supers', kind: 'Offense, Defense, Support', length: 92, night: false,
    cam: { target: [-0.3, 0.8, 0], yaw: SIDE + 0.16, pitch: 0.34, dist: 6.6 },
    camFor(o) { return o.v === 'arm' ? { target: [0, 0.8, 0], yaw: SIDE + 0.16, pitch: 0.5, dist: 10.2 } : o.v === 'plus' ? { target: [0.5, 0.9, 0], yaw: SIDE + 0.2, pitch: 0.4, dist: 9.6 } : this.cam; },
    options: [{ key: 'v', label: 'Class', start: 0, values: [['pile', 'Offense: Pile On'], ['arm', 'Defense: Arm in Arm'], ['plus', 'Support: Plus One']] }],
    about: 'Pile On: you jump on it, and so do you, and so do you, until there\'s only a heap of you with something struggling underneath, and then the heap folds flat. Arm in Arm: a ring of you closes round your friends, facing out, and a blow on any of the ring is shared between all twelve until it\'s hardly a blow. Plus One: for twelve seconds every friend has another of themselves.',
    beats: [[0, 'It\'s bigger than you'], [8, 'You jump on it'], [12, 'And so do you. And so do you'], [36, 'Is it still in there?'], [48, 'It is'], [58, 'The heap folds flat'], [66, 'Dusting off your hands']],
    beatsBy: { arm: [[0, 'Your friends are hurt'], [8, 'A ring of you, arm in arm'], [34, 'A blow on one...'], [36, '...runs round all twelve, and it\'s hardly a blow'], [56, 'Nothing gets in']], plus: [[0, 'Two friends, four foes'], [10, 'You hold out your hands'], [16, 'And there\'s another of each of them'], [30, 'In step'], [46, 'What hits the other one doesn\'t hurt'], [66, 'It folds back in, and mends them']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The heap, the ring and the friends\' others are drawings on one server clock; only the ring stops anything, as one round wall', 'A friend\'s other is drawn from that friend\'s own look, armour and hands', 'A boss in the heap is held for as long as a boss may be held, and hurt, never folded'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'arm') {
        const n = 12, R = 2.7, e = t - 8, op = easeOut(e / 12), sh = smooth(78, 86, t), hits = [[34, 0], [44, 7], [52, 3]];
        person(c, 'hero', [0, 0, 0], 0.4, posed([[0, S.stand], [6, S.stand], [11, S.wide], [20, S.wide], [30, S.stand]], t)); you(c, [0, 0, 0], t);
        person(c, 'ally', [-0.85, 0, 0.7], 0.3, { lean: 0.5, legR: 0.5, legL: -0.7, raiseR: 0.4, raiseL: 0.2, headPitch: 0.2 }); person(c, 'ally', [0.75, -0.6, -0.75], 2.4, S.sit);
        for (let i = 0; i < n; i++) feet(c, [Math.cos(i / n * TAU + 0.26) * R, 0, Math.sin(i / n * TAU + 0.26) * R], i / n * TAU + 0.26, clamp((t - 4 - i * 0.3) / 4, 0, 1), OUT, 1 - smooth(18, 26, t));
        if (e > 0 && sh < 1) {
          const whole = t > 22 && t < 78, r = R * (whole ? 1 : op * (1 - sh)), half = r * Math.sin(PI / n);
          if (!whole) ring(c, [0, 0, 0], Math.max(0.4, r), n, 0.26, { C: sh > 0 ? HOME : OUT });
          else for (let i = 0; i < n; i++) {
            const a = i / n * TAU + 0.26, p = [Math.cos(a) * R, 0, Math.sin(a) * R]; let push = 0, glow = 0; for (const [h, k] of hits) { const d = Math.min((i - k + n) % n, (k - i + n) % n), w = fade(t - h - d * 1.1, 8, 0.6, 7) * (1 - d * 0.12); push += w * (d ? 0.05 : 0.16); glow = Math.max(glow, w); }
            const po = { spreadR: Math.asin(clamp((half - 0.33) / 0.56, 0, 1)), spreadL: Math.asin(clamp((half - 0.33) / 0.56, 0, 1)), legR: -0.3, legL: 0.3, lean: 0.12 - push }, q = mul(p, 1 - push / R); person(c, 'hero', q, a, po); rim(c, 'hero', q, a, po, HOME, glow);
          }
        }
        [[0.26, 34, 0], [0.26 + 7 / 12 * TAU, 44, 2], [0.26 + 3 / 12 * TAU, 52, 4], [5.9, 60, 1], [4.7, 63, 3]].forEach(([a, h, s]) => { const p0 = [Math.cos(a) * 6.5, 0, Math.sin(a) * 6.5], p1 = [Math.cos(a) * 3.65, 0, Math.sin(a) * 3.65], p = lerp(p0, p1, smooth(4, 26, t)), back = 0.9 * fade(t - h - 1, 16, 3, 10); foe(c, add(p, [Math.cos(a) * back, 0, Math.sin(a) * back]), a + PI, t, { walk: t < 26, swings: [h], seed: s }); struck(c, [Math.cos(a) * 3.0, 1.2, Math.sin(a) * 3.0], [Math.cos(a), 0.1, Math.sin(a)], h, t, HOME, { r: 0.8, of: 12, got: 1, from: 9, chips: 6 }); });
        return;
      }
      if (v === 'plus') {
        const H = [-3.4, 0, 0], hp = posed([[0, S.stand], [6, S.stand], [11, S.call], [24, S.call], [34, S.stand]], t); person(c, 'hero', H, 0, hp); you(c, H, t); rim(c, 'hero', H, 0, hp, OUT, fade(t - 9, 12, 2, 8));
        const pairs = [{ p: [-0.4, 0, -1.5], q: [-0.5, 0, -0.2], z: [[1.0, 0, -1.6], [0.95, 0, -0.2]] }, { p: [0.0, 0, 2.7], q: [0.1, 0, 1.4], z: [[1.5, 0, 2.8], [1.55, 0, 1.4]] }], keys = blows(S.guard, [[30, S.cut0, S.cut1], [40, S.cut0, S.cut1], [56, S.cut0, S.cut1]]);
        pairs.forEach(({ p, q, z }, i) => {
          const po = posed(keys, t - i), T1 = 14 + i * 2, T2 = 66 + i * 2, hitT = 46 + i * 0; strip(c, add(H, [0.3, 0, 0]), p, clamp((t - 10) / 6, 0, 1), clamp((t - 14) / 6, 0, 1), OUT);
          person(c, 'ally', p, 0, po, 'sword'); if (t >= T1 && t < T2) { const k = splitOff(c, p, q, T1, t, { kind: 'ally', n: 2, yaw: 0, item: 'sword' }); fill(c, 'ally', q, 0, posed(keys, t - i - 1.5), k, OUT, { item: 'sword' }); rim(c, 'ally', q, 0, posed(keys, t - i - 1.5), JOIN, i ? 0 : fade(t - hitT, 10, 0.5, 9), { item: 'sword' }); } if (t >= T2) foldHome(c, q, p, T2, t, { kind: 'ally', n: 2, item: 'sword' });
          if (t >= T2 + 6) rim(c, 'ally', p, 0, po, HOME, 1 - smooth(T2 + 6, T2 + 16, t), { item: 'sword' }); hearts(c, add(p, [0, 2.2, 0]), 10, t < T2 + 7 ? (i ? 5 : 3) : (i ? 9 : 7));
          z.forEach((f, k) => { foe(c, f, PI, t, { swings: k && !i ? [46] : k ? [50] : [24], hits: [[30 + i, 0.15], [40 + i, 0.15], [56 + i, 1.8, true]], dir: [1, 0, 0.1 * (k ? 1 : -1)], lift: 0.8, seed: i * 2 + k }); for (const h of [30, 40, 56]) struck(c, add(f, [0, 1.2, 0]), [1, 0.1, 0.35], h + i, t, OUT, { of: 2, got: 1, from: k, r: h > 50 ? 1.1 : 0.8, chips: 5 }); });
        });
        return;
      }
      // pile on
      const flat2 = smooth(58, 63, t), bump = t < 58 ? 0.34 * fade(t - 46, 9, 3, 4) + 0.05 * Math.sin(t * 0.7) * smooth(34, 40, t) : 0, N = HEAP.length, squash = q => [q[0], q[1] * (1 - 0.965 * flat2), q[2]];
      const foot = [0, 0, 0], brute = { raiseR: 1.6, raiseL: 1.6, armour: { chest: true, helmet: true } };
      if (t < 34) foe(c, foot, PI, t, { swings: [7], armour: { chest: true, helmet: true }, pose: { tumble: -0.9 * smooth(17, 26, t), raiseR: 1.7 + 0.5 * Math.sin(t * 0.7) * smooth(12, 16, t), raiseL: 1.7 - 0.5 * Math.sin(t * 0.7) * smooth(12, 16, t) } }); else if (c.solid() && t < 60) { const w = Math.sin(t * 0.9) * 0.4; warped(c, squash, d => K.figure(d, 'zombie', [0, -0.3 + bump * 0.6, 0], PI, Object.assign({}, brute, { tumble: -1.4, raiseR: 2.9 + w, spreadR: 0.9 }))); } void N;
      HEAP.forEach(([x, y, z, a], i) => {
        const last = i === HEAP.length - 1, t0 = last ? 32 : 8 + i * 2.9, dir = i === 0 ? PI : a + PI, r0 = 3.1, s = i ? [Math.cos(dir) * r0, 0, Math.sin(dir) * r0] : [-3.1, 0, 0.5], k = clamp((t - t0) / 9, 0, 1), lie = { tumble: i < 4 ? 1.5 : 1.4, spreadR: 0.9, spreadL: 0.8, raiseR: 1.2, raiseL: 1.4, legR: 0.25, legL: -0.3 };
        const wig = k >= 1 ? { legR: 0.25 + 0.2 * Math.sin(t * 0.5 + i), legL: -0.3 + 0.2 * Math.sin(t * 0.6 + i * 2) } : {}, tgt = [x, y + bump * (1 + i * 0.14), z], q = add(lerp(s, tgt, k), [0, 1.9 * 4 * k * (1 - k) * 0.75, 0]), yaw = yawTo(s, [0, 0, 0]);
        if (last && t > 52) return; if (t < t0 - 8) return; const born = i ? clamp((t - t0 + 7) / 4, 0, 1) : 1; if (i && t < t0 - 2) chain(c, [-3.1 * 0.9, 0, 0.5], s, easeOut((t - t0 + 8) / 3), smooth(t0 - 5, t0 - 2, t), { n: 3 });
        const po = k <= 0 ? posed([[t0 - 6, S.stand], [t0 - 1, { lean: 0.5, legR: 0.5, legL: -0.4, raiseR: -0.6, raiseL: -0.6 }]], t) : Object.assign({}, mixPose({ raiseR: 1.7, raiseL: 1.7, spreadR: 0.3, spreadL: 0.3, lean: 0.4, legR: -0.3, legL: -0.6 }, lie, smooth(0.3, 1, k)), wig);
        if (flat2 > 0) { if (flat2 < 1 || t < 68) { if (c.solid()) { warped(c, squash, d => person(d, 'hero', q, yaw, po)); warped(c, squash, d => person(d, 'hero', q, yaw, po), { grow: 0.03, hull: true, col: paperCol(c, CREAM), unlit: true }); } } } else fill(c, 'hero', q, yaw, po, born, OUT);
        if (i === 0) you(c, q, t, 1 - smooth(20, 26, t)); struck(c, [x * 0.8, 0.9 + y, z * 0.8], [0.2, 1, 0.1], t0 + 9, t, OUT, { r: 0.7, of: 9, got: 1, from: i, chips: 5, seed: i });
      });
      if (t > 52) { const jx = clamp((t - 52) / 9, 0, 1), p = [mixN(0.15, -2.3, jx), mixN(0.9, 0, jx) + 2.2 * jx * (1 - jx), 0.5 * jx], po = posed([[52, S.air], [60, LAND], [66, S.stand], [69, { raiseR: 1.2, raiseL: 1.2, spreadR: -0.45, spreadL: -0.45 }], [71, { raiseR: 1.5, raiseL: 0.9, spreadR: -0.45, spreadL: -0.45 }], [73, { raiseR: 0.9, raiseL: 1.5, spreadR: -0.45, spreadL: -0.45 }], [75, { raiseR: 1.5, raiseL: 0.9, spreadR: -0.45, spreadL: -0.45 }], [82, S.stand]], t); person(c, 'hero', p, mixA(PI, 0, smooth(56, 62, t)), po); you(c, p, t); }
      ruff(c, foot, [[-1, 0, 0], [0.5, 0, 0.8], [0.5, 0, -0.8]], 62, t, OUT, { y: 0.1, r: 3.0, cup: 0.12, chips: 26 }); if (t >= 68) { const k = 1 - smooth(68, 74, t); if (k > 0.02 && c.solid()) warped(c, q => [q[0] * k, q[1] * 0.035, q[2]], d => HEAP.slice(0, 8).forEach(([x, y, z, a]) => person(d, 'hero', [x, y, z], a, { tumble: 1.42, spreadR: 0.9, spreadL: 0.8 }))); }
    },
  });

  // ---------------------------------------------------------------- Three hidden techniques
  /** A cord from a to b that sags. */
  const cord = (c, a, b, sag = 0.1, col = rgb(0xa98a62)) => { if (!c.solid()) return; const n = 10, q = i => add(lerp(a, b, i / n), [0, -sag * 4 * (i / n) * (1 - i / n), 0]); for (let i = 0; i < n; i++) { const A = q(i), B = q(i + 1), d = sub(B, A), yaw = Math.atan2(d[2], d[0]), L = len(d); c.boxM(lerp(A, B, 0.5), [L / 2 + 0.01, 0.022, 0.022], mm(rotY(-yaw), rotZ(Math.asin(clamp(d[1] / Math.max(L, 1e-6), -1, 1)))), col, 1); } };
  scene({
    id: 'hidden', name: 'Three you\'d have to find', kind: 'Hidden techniques', length: 88, night: false,
    cam: { target: [0.6, 1.5, 0], yaw: SIDE + 0.16, pitch: 0.2, dist: 7.6 },
    camFor(o) { return o.v === 'five' ? { target: [0, 1.0, 0], yaw: SIDE + 0.1, pitch: 0.14, dist: 4.6 } : o.v === 'ends' ? { target: [0.9, 0.8, 0], yaw: SIDE + 0.36, pitch: 0.42, dist: 9 } : this.cam; },
    options: [{ key: 'v', label: 'Technique', start: 0, values: [['tall', 'Stand Tall'], ['five', 'High Five'], ['ends', 'Both Ends']] }],
    about: 'Nobody tells you about these. Step up on your own shoulders and stay there. Hold up an empty hand to yourself. Tie a lead to one of you, take the other end, and run.',
    beats: [[0, 'Up on your own shoulders'], [14, 'The lower one walks. The upper one fights'], [30, 'They can\'t reach you'], [34, 'You can reach them'], [62, 'Nothing short ever does']],
    beatsBy: { five: [[0, 'One of you puts up a hand'], [16, 'So does the other'], [24, 'And half a heart each'], [28, 'Something small didn\'t like the noise']], ends: [[0, 'A lead, and one of you at each end'], [10, 'Run'], [22, 'Whoever\'s between goes over it'], [40, 'And round, the pair of you, two different ways'], [66, 'Tied']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Stand Tall is the shared carry, with you as the rider and your own body as the carrier', 'The cord is a line the server checks each tick at ankle height; a boss walks through it', 'A technique is found once, through the shared Techniques'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'five') {
        const near = smooth(4, 14, t), A = [mixN(-1.4, -0.58, near), 0, 0], B = [mixN(1.4, 0.58, near), 0, 0], pa = posed([[0, S.stand], [8, S.stand], [16, { raiseR: 2.5, spreadR: 0.1, lean: -0.05, turn: 0.3 }], [20, { raiseR: 2.9, spreadR: 0.1, lean: -0.12, turn: 0.5 }], [24, { raiseR: 2.1, lean: 0.12, turn: -0.35 }], [29, { raiseR: 2.1, lean: 0.12, turn: -0.35 }], [38, S.stand]], t), pb = posed([[0, S.stand], [4, S.stand], [12, { raiseR: 2.5, spreadR: 0.1, lean: -0.05, turn: 0.3 }], [20.8, { raiseR: 2.9, spreadR: 0.1, lean: -0.12, turn: 0.5 }], [24, { raiseR: 2.1, lean: 0.12, turn: -0.35 }], [29, { raiseR: 2.1, lean: 0.12, turn: -0.35 }], [40, S.stand]], t);
        person(c, 'hero', A, 0, pa); person(c, 'hero', B, PI, pb); you(c, A, t, 1 - smooth(14, 18, t) + smooth(34, 40, t)); const M = [0, 1.62, 0]; struck(c, M, [0.15, 0.1, 1], 24, t, JOIN, { r: 1.0, of: 2, cup: 0.05, chips: 14, shine: 0.25 }); if (c.glow() && t >= 24 && t < 30) c.glowAt(M, 0.8, CREAM, 0.3 * (1 - (t - 24) / 6));
        for (const p of [A, B]) hearts(c, add(p, [0, 2.45, 0]), 5, t < 30 ? 4 : 4.5); homeRim(c, { p: A, yaw: 0, pose: pa }, t, 29); homeRim(c, { p: B, yaw: PI, pose: pb }, t, 29);
        const e = Math.max(0, t - 26), rx = 1.9 + e * 0.16, hop = Math.abs(Math.sin(e * 0.75)) * 0.3 * (e > 0 ? 1 : 0), startled = 0.22 * fade(t - 24, 5, 1, 3); if (c.solid() && e < 40) { const b = [rx, 0.17 + hop + startled, -1.1], col = rgb(0xb08a62); c.box(b, 0.2, 0.13, 0.12, 0, 0, 0, col, 1); c.box(add(b, [0.2, 0.14, 0]), 0.1, 0.1, 0.09, 0, 0, 0, col, 1); for (const z of [-0.04, 0.04]) c.box(add(b, [0.16, 0.32, z]), 0.03, 0.11, 0.025, 0, 0, 0, mul(col, 0.9), 1); c.box(add(b, [-0.21, 0.05, 0]), 0.05, 0.05, 0.05, 0, 0, 0, CREAM, 1); }
        return;
      }
      if (v === 'ends') {
        const Z = [3.6, 0, 0], T1 = 38, spin = 1.15 * PI * smooth(T1, 66, t) * 1.0, sideP = s => { if (t < T1) return [mixN(-4.6, Z[0], clamp((t - 8) / 30, 0, 1)), 0, s * 1.7]; const a = s * (PI / 2 - spin), r = 1.7 - 0.55 * smooth(T1, 66, t); return [Z[0] + Math.cos(a) * r, 0, Math.sin(a) * r]; };
        const P = [1, -1].map(sideP), moving = t > 8 && t < 66, tie = smooth(T1 + 2, 62, t); P.forEach((p, i) => { const s = i ? -1 : 1, nxt = sideP(s), then = (() => { const o = t; t += 0.5; const r = sideP(s); t = o; return r; })(), yaw = moving ? yawTo(nxt, then) : t < 9 ? 0 : yawTo(p, Z), po = moving ? Object.assign(gait(t + i * 1.5, 1.05), i ? { raiseR: 0.4, spreadR: 0.3 } : { raiseL: 0.4, spreadL: 0.3 }) : t < 9 ? S.guard : posed([[66, { raiseR: 1.0, raiseL: 1.0, lean: -0.35, legR: 0.4, legL: -0.2 }], [80, { raiseR: 1.0, raiseL: 1.0, lean: -0.3, legR: 0.4, legL: -0.2 }]], t); person(c, 'hero', p, yaw, po); if (!i) you(c, p, t); feet(c, [Z[0], 0, s * 1.7], 0, clamp((t - 22) / 5, 0, 1), OUT, 1 - smooth(34, 39, t)); });
        const hand = p => add(p, [0, 0.62, 0]), h0 = hand(P[0]), h1 = hand(P[1]); if (t < T1) cord(c, add(h0, [0, -0.2, 0]), add(h1, [0, -0.2, 0]), 0.16); else for (const h of [h0, h1]) cord(c, h, add(Z, [(h[0] - Z[0]) * 0.18, 0.85, (h[2] - Z[2]) * 0.18]), 0.05);
        if (c.solid() && tie > 0) for (let i = 0; i < Math.floor(tie * 6); i++) { const y = 0.55 + i * 0.13; c.box([Z[0], y, 0], 0.3, 0.03, 0.4, 0, 0.1 * (i % 3), 0, rgb(0xa98a62), 1); }
        [[-1.5, 0.6], [-0.2, -0.7], [1.0, 0.3]].forEach(([x, z], i) => { const h = 8 + (x + 4.6) / (8.2 / 30); foe(c, [x, 0, z], PI, t, { hits: [[h, 0.9, true]], dir: [-1, 0, 0.1 * (i - 1)], lift: 0.35, seed: i, over: 9 }); struck(c, [x, 0.4, z], [1, 0.1, 0.1], h, t, OUT, { of: 2, r: 0.6, chips: 6, seed: i }); });
        K.figure(c, 'zombie', Z, PI + 0.25 * Math.sin(t * 0.9) * tie, { armour: { chest: true, helmet: true }, raiseR: mixN(1.4, 0.05, tie), raiseL: mixN(1.4, 0.05, tie), roll: 0.08 * Math.sin(t * 0.7) * tie }); struck(c, [Z[0], 1.1, 0], [0.1, 1, 0.1], 66, t, OUT, { of: 2, r: 1.2, cup: 0.3, chips: 10 });
        return;
      }
      // stand tall
      const x = mixN(-3.2, 1.3, smooth(12, 62, t)), base = [x, 0, 0], y = 1.42 * smooth(4, 11, t) + (t > 4 && t < 11 ? 0.5 * Math.sin(PI * (t - 4) / 7) : 0) + 0.03 * Math.abs(Math.sin(t * 0.5)) * (t > 12), rider = [x + (t < 4 ? -0.9 : mixN(-0.9, 0.02, smooth(4, 11, t))), y, 0], w = t > 12 && t < 62 ? Math.sin(t * 0.5) * 0.42 : 0, hits = [36, 50, 66];
      person(c, 'hero', base, 0, { legR: w, legL: -w, raiseR: t > 9 ? 2.2 : 0.1, raiseL: t > 9 ? 2.2 : 0.1, spreadR: 0.35, spreadL: 0.35, lean: 0.05 }); const rp = posed([[0, S.stand], [4, { legR: 0.9, legL: -0.2, raiseR: 0.6, raiseL: 0.6 }], [12, { spreadR: 0.9, spreadL: 0.9 }], [22, { spreadR: 0.4, spreadL: 0.6, raiseR: 0.6 }]].concat(blows({ raiseR: 0.9, spreadL: 0.6, legR: -0.15, legL: 0.15 }, hits.map(h => [h, { raiseR: 2.9, spreadL: 0.7, legR: -0.15, legL: 0.2, lean: -0.1, turn: 0.4 }, { raiseR: 0.55, spreadL: 0.8, legR: -0.25, legL: 0.25, lean: 0.55, turn: -0.35 }, 3, 8]), 26)), t); person(c, 'hero', rider, 0, rp, 'sword'); you(c, rider, t);
      [[0.1, 0.35, 36], [1.7, -0.4, 50], [2.75, 0.2, 66]].forEach(([fx, z, h], i) => { foe(c, [mixN(fx + 2.6, fx, smooth(0, h - 14, t)), 0, z], PI, t, { walk: t < h - 14, hits: [[h, 0.5, true]], dir: [1, 0, z], seed: i, pose: { raiseR: 2.5 + 0.35 * Math.sin(t * 0.5 + i), raiseL: 2.5 - 0.35 * Math.sin(t * 0.5 + i), headPitch: -0.5 } }); struck(c, [fx, 1.75, z], [0.3, -1, 0.3], h, t, OUT, { of: 2, r: 0.95, chips: 10, seed: i }); });
      if (t < 6) feet(c, [base[0], 1.42, 0], 0, t / 4, OUT, 1 - smooth(4, 6, t));
    },
  });

  window.SKETCHES = { power: 'Duplication', scenes, fit: 1.6 };
}
