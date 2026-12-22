// Sunborn's effect sketches (docs/sunborn.md). Everything Sunborn draws follows four rules, so it reads as one power:
//  1. No thin lines: a ray is a tapered wedge; a beam is a wide shaft (a white core in a gold sheath) with halos
//     sliding along it. Sun and lens shapes only: discs, halos, sunbursts, lenses, columns.
//  2. Gather, then give: a lens of light forms first and gathers to a growing white focus (the plan), then gives the
//     light (the build).
//  3. Areas are telegraphed by focal rings: a ring of light on the ground that tightens to a point, like sunlight
//     through a magnifying glass.
//  4. What light strikes answers: a white flash, a halo on the struck face, motes thrown off and a gold glow that
//     cools. Never flames: nothing is set alight.
'use strict';
{
  const { add, sub, mul, norm, cross, lerp, dist, len, clamp, mixc, TAU, hash, smooth, fade, easeOut, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX } = K;

  // ---------------------------------------------------------------- palette (one per power)
  const WHITE = [1, 0.98, 0.93], CORE = [1, 0.93, 0.72], GOLD = [1, 0.78, 0.34], AMBER = [1, 0.58, 0.2], ROSE = [1, 0.55, 0.48];
  const ASH = [0.16, 0.16, 0.18];
  const flat = (r, a, y = 0, at = [0, 0, 0]) => [at[0] + Math.cos(a) * r, at[1] + y, at[2] + Math.sin(a) * r];
  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const chest = (p, y = 1.25) => [p[0], p[1] + y, p[2]];
  const camAxis = (c, at) => norm(sub(c.camera(), at));
  const bez = (p0, p1, p2, k) => add(add(mul(p0, (1 - k) * (1 - k)), mul(p1, 2 * k * (1 - k))), mul(p2, k * k));

  // ---------------------------------------------------------------- Sunborn's own shapes
  /** Light at a point: amber haze, gold, a white heart. */
  function bloom(c, at, r, a = 1, col = GOLD) {
    if (!c.glow() || a <= 0.003) return;
    c.glowAt(at, r, AMBER, 0.3 * a); c.glowAt(at, r * 0.55, col, 0.6 * a); c.glowAt(at, r * 0.22, WHITE, a);
  }
  /**
   * A sunburst: n tapered wedges of light round at, in the plane across axis (null: facing the camera), from r0 out
   * to r1, every other one shorter. r1 below r0 points them inward (light gathering).
   */
  function burst(c, at, axis, r0, r1, n, t, o = {}) {
    if (!c.glow()) return;
    const a = o.alpha == null ? 1 : o.alpha;
    if (a <= 0.003) return;
    const b = basis(axis || camAxis(c, at)), spin = (o.spin || 0) * t + (o.phase || 0), w = o.width || 0.45;
    for (let i = 0; i < n; i++) {
      const ang = spin + i / n * TAU, long = i % 2 ? (o.short == null ? 0.6 : o.short) : 1;
      const flick = 0.82 + 0.18 * Math.sin(t * 0.31 + i * 2.13 + (o.seed || 0));
      const L = r0 + (r1 - r0) * long * flick, dw = TAU / n * w;
      c.tri(on(at, b, ang - dw, r0), on(at, b, ang + dw, r0), on(at, b, ang, L), o.col || GOLD, 0.55 * a, 0.55 * a, 0);
      c.tri(on(at, b, ang - dw * 0.4, r0), on(at, b, ang + dw * 0.4, r0), on(at, b, ang, r0 + (L - r0) * 0.7), WHITE, a, a, 0);
    }
  }
  /**
   * A lens of light across axis (rule 2's plan): a disc brighter at its rim, rings drawing inward as it gathers, a
   * sheen turning round it, and (charge above 0) a cone of gathered light to a white focus focal blocks along axis.
   */
  function lens(c, at, axis, r, t, o = {}) {
    if (!c.glow() || r <= 0.01) return;
    const a = o.alpha == null ? 1 : o.alpha, b = basis(axis), charge = o.charge || 0;
    if (a <= 0.003) return;
    c.disc(at, axis, r, GOLD, 0.1 * a, 0.3 * a);
    c.ring(at, axis, r, Math.max(0.03, r * 0.11), 0, TAU, GOLD, 0.75 * a);
    c.ring(at, axis, r * 0.97, Math.max(0.015, r * 0.045), 0, TAU, WHITE, 0.85 * a);
    for (let k = 0; k < 3; k++) {
      const f = (((k / 3 - t * (o.pull || 0.035)) % 1) + 1) % 1;
      c.ring(at, axis, r * (0.12 + 0.82 * f), Math.max(0.02, r * 0.06), 0, TAU, CORE, 0.5 * a * Math.sin(Math.PI * f));
    }
    c.glowAt(on(at, b, t * 0.05, r * 0.45), r * 0.6, WHITE, 0.18 * a);
    if (charge > 0.003 && o.focal) {
      const F = add(at, mul(norm(axis), o.focal)), n = 28;
      for (let i = 0; i < n; i++) c.tri(on(at, b, i / n * TAU, r), on(at, b, (i + 1) / n * TAU, r), F, GOLD, 0.13 * a * charge, 0.13 * a * charge, 0.55 * a * charge);
      bloom(c, F, 0.2 + 0.45 * charge, a * charge);
    }
  }
  /**
   * A beam (Burning Glass): a white core in a gold sheath and an amber haze, narrow where it leaves the focus, with
   * halos sliding along it toward to. reveal is how far it has reached (0 to 1).
   */
  function shaft(c, from, to, w, t, o = {}) {
    if (!c.glow()) return;
    const a = o.alpha == null ? 1 : o.alpha, reveal = o.reveal == null ? 1 : o.reveal;
    if (a <= 0.003 || reveal <= 0) return;
    const d = sub(to, from), L = len(d);
    if (L < 0.05) return;
    const n = 12, pts = [], wc = [], ws = [], wh = [], ac = [], as = [], ah = [];
    for (let i = 0; i <= n; i++) {
      const k = i / n * reveal, pulse = 1 + 0.08 * Math.sin(t * 1.3 - k * L * 2), flare = 0.45 + 0.55 * smooth(0, Math.min(0.3, 1.2 / L), k);
      pts.push(add(from, mul(d, k)));
      wc.push(w * 0.32 * pulse * flare); ws.push(w * pulse * flare); wh.push(w * 2.4 * flare);
      ac.push(a); as.push(0.65 * a); ah.push(0.22 * a);
    }
    c.ribbonW(pts, wh, AMBER, ah); c.ribbonW(pts, ws, o.col || GOLD, as); c.ribbonW(pts, wc, WHITE, ac);
    const ax = norm(d), N = Math.max(2, Math.round(L / 1.4));
    for (let k = 0; k < N; k++) {
      const f = (((k / N + t * (o.slide || 0.7) / L) % 1) + 1) % 1;
      if (f > reveal) continue;
      c.ring(add(from, mul(d, f)), ax, w * 1.3, w * 0.34, 0, TAU, CORE, 0.6 * a * Math.sin(Math.PI * f));
    }
    bloom(c, from, w * 3, 0.8 * a);
    if (reveal >= 0.999) bloom(c, to, w * 4, 0.9 * a);
  }
  /** A Sunshot slug flying along dir: a bright head, a tapered tail (never longer than it has flown) and a little sunburst turning round it. */
  function slug(c, at, dir, t, s = 1, a = 1, flown = 9) {
    if (!c.glow() || a <= 0.003) return;
    const f = norm(dir), T = Math.min(1.5 * s, flown), tail = [], w = [], wc = [], al = [];
    for (let i = 0; i <= 6; i++) { const k = i / 6; tail.push(sub(at, mul(f, (1 - k) * T))); w.push(0.17 * s * k); wc.push(0.06 * s * k); al.push(a * k); }
    c.ribbonW(tail, w, GOLD, al); c.ribbonW(tail, wc, WHITE, al);
    bloom(c, at, 0.6 * s, a);
    burst(c, at, f, 0.12 * s, 0.42 * s, 6, t, { spin: 0.5, alpha: 0.85 * a, width: 0.35 });
    c.ring(at, f, 0.22 * s, 0.05 * s, 0, TAU, CORE, 0.6 * a);
  }
  /** Motes of light thrown off a struck face (light's chips): specks that fly out, sink slowly and cool. */
  function motes(c, at, n, t0, t, seed = 1, o = {}) {
    if (!c.glow()) return;
    const age = t - t0, life = o.life || 20;
    if (age < 0 || age > life) return;
    const nn = o.normal ? norm(o.normal) : null, sp = o.speed || 0.16;
    for (let i = 0; i < n; i++) {
      let dir = [hash(seed, i) - 0.5, hash(seed, i + 30) * 0.8, hash(seed, i + 60) - 0.5];
      if (nn) dir = add(mul(nn, 0.9), mul(dir, 1.2));
      dir = norm(dir);
      const v = sp * (0.5 + hash(seed, i + 90)), k = age / life;
      c.glowAt(add(at, add(mul(dir, v * age), [0, -0.004 * age * age, 0])), 0.13 * (1 - 0.5 * k), mixc(CORE, AMBER, k), 0.9 * (1 - k));
    }
  }
  /** Rule 4: what light strikes answers with a white flash, a halo on the face, a short sunburst, motes, and a glow that cools. */
  function strike(c, at, n, t0, t, size = 1, seed = 5) {
    const age = t - t0;
    if (!c.glow() || age < 0 || age > 34) return;
    c.glowAt(at, 1.1 * size * (1 + age * 0.05), WHITE, 0.95 * (1 - age / 8));
    c.ring(at, n, 0.15 * size + age * 0.1 * size, 0.08 * size, 0, TAU, GOLD, 0.8 * (1 - age / 14));
    if (age < 7) burst(c, at, n, 0.1 * size, 0.85 * size, 8, t, { alpha: 1 - age / 7, phase: seed });
    c.glowAt(at, 0.5 * size, mixc(GOLD, ROSE, age / 34), 0.75 * (1 - age / 34));
    motes(c, at, 7, t0, t, seed, { normal: n, speed: 0.14 * size });
  }
  /**
   * Rule 3's telegraph: a ring of light on the ground at at, r0 wide, tightening to a point as k goes 0 to 1, wedges
   * of light pointing in at it and its middle brightening as the light concentrates.
   */
  function focalRing(c, at, r0, k, t, a = 1) {
    if (!c.glow() || a <= 0.003) return;
    const p = [at[0], at[1] + 0.04, at[2]], r = 0.08 + r0 * (1 - k);
    c.ring(p, UP, r, 0.07 + 0.1 * k, 0, TAU, GOLD, a * (0.5 + 0.5 * k));
    c.ring(p, UP, r * 0.97, 0.03 + 0.03 * k, 0, TAU, WHITE, a * (0.35 + 0.65 * k));
    c.disc(p, UP, r, CORE, a * Math.min(0.85, 0.06 / Math.max(0.07, (1 - k) ** 2)), a * 0.05);
    burst(c, p, UP, r + 0.25 + 0.35 * (1 - k), r + 0.04, 12, t, { spin: -0.02, alpha: a * 0.65 * (0.35 + 0.65 * k), short: 0.75, width: 0.3 });
    if (k > 0.8) bloom(c, add(p, [0, 0.08, 0]), 0.3 + 1.2 * (k - 0.8), a * (k - 0.8) * 5);
  }
  /**
   * A column of sunlight: down from a lens h above at (reach: how far down it has come), or with up, a pillar rising
   * from at. A lit cylinder with rays down its sides, a white core, and halos sliding the way the light goes.
   */
  function column(c, at, r, h, t, o = {}) {
    if (!c.glow()) return;
    const a = o.alpha == null ? 1 : o.alpha, reach = o.reach == null ? 1 : o.reach;
    if (a <= 0.003 || reach <= 0.003) return;
    const up = !!o.up, top = up ? at[1] + h * reach : at[1] + h, bot = up ? at[1] : top - h * reach, H = top - bot, n = 28, rows = 5;
    const prof = hh => up ? 0.04 + 0.62 * (1 - hh) ** 1.3 : 0.18 + 0.5 * (1 - hh) ** 1.5;
    const rad = hh => r * (up ? 1 + 0.35 * hh : 1);
    for (let j = 0; j < n; j++) {
      const a0 = j / n * TAU, a1 = (j + 1) / n * TAU;
      const ray = 0.45 + 0.55 * (0.5 + 0.5 * Math.sin(j * 1.9 + t * 0.21)) * (0.5 + 0.5 * Math.sin(j * 0.7 - t * 0.13 + 1));
      for (let i = 0; i < rows; i++) {
        const h0 = i / rows, h1 = (i + 1) / rows, y0 = bot + H * h0, y1 = bot + H * h1, r0 = rad(h0), r1 = rad(h1);
        const p00 = [at[0] + Math.cos(a0) * r0, y0, at[2] + Math.sin(a0) * r0], p10 = [at[0] + Math.cos(a1) * r0, y0, at[2] + Math.sin(a1) * r0];
        const p01 = [at[0] + Math.cos(a0) * r1, y1, at[2] + Math.sin(a0) * r1], p11 = [at[0] + Math.cos(a1) * r1, y1, at[2] + Math.sin(a1) * r1];
        const al0 = a * ray * prof(h0), al1 = a * ray * prof(h1);
        c.quad(p00, p10, p11, p01, mixc(CORE, AMBER, h0 * 0.8), al0, al0, al1, al1);
      }
    }
    c.ribbon([[at[0], bot, at[2]], [at[0], top, at[2]]], r * 1.1, CORE, 0.45 * a, up ? 0 : 0.15 * a);
    c.ribbon([[at[0], bot, at[2]], [at[0], top, at[2]]], r * 0.4, WHITE, 0.95 * a, up ? 0 : 0.3 * a);
    for (let k = 0; k < 5; k++) {
      const f = (((k / 5 + t * 0.04) % 1) + 1) % 1, y = up ? bot + H * f : top - H * f;
      c.ring([at[0], y, at[2]], UP, rad((y - bot) / Math.max(H, 0.01)) * 1.14, r * 0.2, 0, TAU, CORE, 0.6 * a * Math.sin(Math.PI * f) * (up ? 1 - f : 1));
    }
    if (up || reach > 0.97) {
      const g = [at[0], at[1] + 0.04, at[2]];
      c.disc(g, UP, r * 2.2, CORE, 0.6 * a, 0);
      bloom(c, add(g, [0, 0.3, 0]), r * 2.4, 0.7 * a);
    }
  }
  /** A prism of light: a turning three-sided glass with bright edges and a band of light round its waist. */
  function prism(c, at, size, t, a = 1) {
    if (!c.glow() || a <= 0.003 || size <= 0.01) return;
    const R = 0.42 * size, h = 0.5 * size, spin = t * 0.04, v = [];
    for (let i = 0; i < 3; i++) v.push([Math.cos(spin + i * TAU / 3) * R, Math.sin(spin + i * TAU / 3) * R]);
    const P = (i, y) => [at[0] + v[i][0], at[1] + y, at[2] + v[i][1]];
    for (let i = 0; i < 3; i++) {
      const j = (i + 1) % 3, mb = lerp(P(i, -h), P(j, -h), 0.5), mt = lerp(P(i, h), P(j, h), 0.5);
      c.quad(P(i, -h), mb, mt, P(i, h), CORE, 0.5 * a, 0.1 * a, 0.1 * a, 0.5 * a);
      c.quad(mb, P(j, -h), P(j, h), mt, CORE, 0.1 * a, 0.5 * a, 0.5 * a, 0.1 * a);
      c.ribbon([P(i, -h), P(i, h)], 0.06 * size, WHITE, 0.8 * a, 0.8 * a);
    }
    c.tri(P(0, h), P(1, h), P(2, h), GOLD, 0.25 * a, 0.25 * a, 0.25 * a);
    c.tri(P(0, -h), P(1, -h), P(2, -h), GOLD, 0.25 * a, 0.25 * a, 0.25 * a);
    c.ring(at, UP, R * 1.35, 0.06 * size, 0, TAU, GOLD, 0.5 * a);
    bloom(c, at, 0.55 * size, 0.6 * a);
  }

  // ---------------------------------------------------------------- the body: Daylight in the veins
  /** A point in an arm's own space (it hangs down -y from the shoulder; +x is its front, +z its outer side on the right). */
  function armPt(pos, yaw, pose, side, local) {
    const W = rotY(-yaw), hip = [0, 12 * PX, 0], L = mm(W, rotZ(-(pose.lean || 0)));
    const raise = side > 0 ? (pose.raiseR || 0) : (pose.raiseL || 0), spread = side > 0 ? (pose.spreadR || 0) : (pose.spreadL || 0);
    const M = mm(rotX(-side * spread), rotZ(raise)), pivot = [0, 22 * PX, side * 6 * PX];
    return add(pos, add(mv(W, hip), mv(L, sub(add(pivot, mv(M, local)), hip))));
  }
  // The veins, in pixels. Arms: [x, y, z] in arm space, z on the outer side (u, how far up the body, follows y).
  // Body and head: [x, y, z, u] in body space. u: 0 at the wrist, 0.25 the elbow, 0.5 the shoulder, 0.75 the neck, 1 the temple.
  const ARM_VEINS = [
    [[0.4, -10.6, 2.15], [-0.5, -8, 2.15], [0.6, -5, 2.15], [-0.4, -2, 2.15], [0.5, 0.6, 2.15], [0, 2, 2.15]],
    [[2.15, -10.2, 0.5], [2.15, -7.5, -0.6], [2.15, -4.5, 0.4], [2.15, -1.5, -0.5], [2.15, 1.4, 0.2]],
    [[0.6, -5, 2.15], [1.7, -3.6, 2.15], [2.15, -2.4, 1.1]],
    [[-2.15, -10, 0.2], [-2.15, -6, -0.5], [-2.15, -2, 0.4], [-2.15, 1.5, 0]],
  ];
  const BODY_VEINS = [
    [[2.15, 23.4, 4.0, 0.5], [2.15, 23.1, 2.8, 0.58], [2.15, 23.5, 1.5, 0.66], [2.15, 23.9, 0.6, 0.73]],
    [[2.3, 23.0, 3.5, 0.55], [2.3, 21.4, 2.6, 0.63], [2.3, 19.4, 3.0, 0.72]],
    [[4.15, 24.3, 1.0, 0.75], [4.15, 25.4, 2.4, 0.83], [4.15, 26.6, 3.3, 0.9], [4.15, 28.6, 3.7, 0.96], [4.15, 30.0, 3.2, 1]],
    [[1.5, 24.3, 4.15, 0.76], [0.5, 26.5, 4.15, 0.87], [1.4, 28.6, 4.15, 0.97]],
  ];
  const REACH = { 1: 0.25, 10: 0.5, 20: 0.75, 30: 1 };
  const armU = y => 0.5 * (y + 10.6) / 12.6;
  /**
   * One vein, resampled, lit up to fill (the light's front softens over a short span). The soft pass lays it on the
   * skin in gold (so it reads by day), the glow pass adds its haze and beads running up (flow 1) or down (-1).
   * grey: Sunspent, dark ash in the soft pass.
   */
  function vein(c, pts, us, fill, t, a, flow, grey) {
    const P = [], U = [];
    for (let i = 0; i + 1 < pts.length; i++) for (let s = 0; s < 4; s++) { P.push(lerp(pts[i], pts[i + 1], s / 4)); U.push(us[i] + (us[i + 1] - us[i]) * s / 4); }
    P.push(pts[pts.length - 1]); U.push(us[us.length - 1]);
    const al = U.map(u => a * clamp((fill - u) / 0.035, 0, 1));
    if (al.every(x => x <= 0.003)) return;
    if (c.soft()) { c.ribbonW(P, P.map(() => 0.026), grey ? ASH : GOLD, al.map(x => (grey ? 0.85 : 0.75) * x)); return; }
    if (grey) return;
    const beads = U.map((u, i) => al[i] * (0.7 + 0.3 * Math.sin(u * 60 - t * 0.45 * flow)));
    c.ribbonW(P, P.map(() => 0.05), GOLD, al.map(x => 0.42 * x));
    c.ribbonW(P, P.map(() => 0.017), CORE, beads);
    for (let i = 1; i < U.length; i++) if (U[i - 1] < fill && U[i] >= fill) bloom(c, P[i], 0.13, 0.8 * a);
  }
  /**
   * Sunborn's body: Daylight climbing the veins of both arms (fillR, fillL in u), and what the Level adds: gold eyes
   * at 10, a halo behind the head at 20 (Zenith's gauge fills round it), an aureole of rays behind the back at 30.
   * grey: Sunspent, the veins dark.
   */
  function sunBody(c, pos, yaw, pose, t, o = {}) {
    const grey = !!o.grey;
    if (!c.soft() && !c.glow()) return;
    const lv = o.lv || 10, a = o.alpha == null ? 1 : o.alpha;
    for (const side of [1, -1]) {
      const fill = side > 0 ? o.fillR : o.fillL, flow = (side > 0 ? o.flowR : o.flowL) || 1;
      if (!(fill > 0)) continue;
      for (const v of ARM_VEINS) vein(c, v.map(p => armPt(pos, yaw, pose, side, [p[0] * PX, p[1] * PX, side * p[2] * PX])), v.map(p => armU(p[1])), fill, t, a, flow, grey);
      for (const v of BODY_VEINS) vein(c, v.map(p => K.bodyPoint(pos, yaw, [p[0] * PX, p[1] * PX, side * p[2] * PX], pose.lean || 0)), v.map(p => p[3]), fill, t, a, flow, grey);
      if (!grey && c.glow()) bloom(c, K.hand(pos, yaw, pose, side), 0.32, 0.45 * a * clamp(fill / 0.1, 0, 1));
    }
    if (grey || !c.glow()) return;
    if (lv >= 10) for (const s of [1, -1]) { const e = K.bodyPoint(pos, yaw, [4.2 * PX, 27.6 * PX, s * 1.8 * PX], pose.lean || 0); c.glowAt(e, 0.16, AMBER, 0.3 * a); c.glowAt(e, 0.07, CORE, 0.9 * a); }
    const ax = fwd(yaw);
    if (lv >= 20) {
      const H = K.bodyPoint(pos, yaw, [-5 * PX, 29 * PX, 0], pose.lean || 0), g = o.zenith || 0;
      c.ring(H, ax, 0.42, 0.07, 0, TAU, GOLD, 0.55 * a);
      c.ring(H, ax, 0.42, 0.025, 0, TAU, CORE, 0.5 * a);
      if (g > 0) c.ring(H, ax, 0.42, 0.055, Math.PI / 2, Math.PI / 2 + g * TAU, WHITE, a);
      if (g >= 1) bloom(c, H, 0.9, 0.6 * a);
    }
    if (lv >= 30) burst(c, K.bodyPoint(pos, yaw, [-4 * PX, 20 * PX, 0], pose.lean || 0), ax, 0.4, 1.25, 16, t, { spin: 0.012, alpha: 0.7 * a, short: 0.55, width: 0.4 });
  }
  const BOX_FACES = [[0, 2, 3, 1], [4, 5, 7, 6], [0, 1, 5, 4], [2, 6, 7, 3], [0, 4, 6, 2], [1, 3, 7, 5]];
  /** A figure made of light (an afterimage, or a body burning in Zenith): the figure's boxes, grown a little, in the glow pass. */
  function lightFigure(c, kind, pos, yaw, pose, col, a, grow = 1.08) {
    if (!c.glow() || a <= 0.003) return;
    K.figure({
      solid: () => true,
      boxM: (at, h, M) => {
        const k = [];
        for (let i = 0; i < 8; i++) k.push(add(at, mv(M, [(i & 1 ? 1 : -1) * h[0] * grow, (i & 2 ? 1 : -1) * h[1] * grow, (i & 4 ? 1 : -1) * h[2] * grow])));
        for (const f of BOX_FACES) c.quad(k[f[0]], k[f[1]], k[f[2]], k[f[3]], col, a, a, a, a);
      },
    }, kind, pos, yaw, pose);
  }

  // ---------------------------------------------------------------- shared moves
  /** The palm a shot leaves from: just past the hand along the arm. */
  const palm = (pos, yaw, pose, side) => { const h = K.hand(pos, yaw, pose, side); return add(h, mul(norm(sub(h, armPt(pos, yaw, pose, side, [0, -6 * PX, 0]))), 0.12)); };
  /** A quick-draw muzzle: a small lens flicks open just before (the plan), a sunburst as the slug leaves. */
  function muzzle(c, at, dir, t0, t, s = 1) {
    if (!c.glow()) return;
    const pre = fade(t - (t0 - 3), 4, 2.5, 1.5);
    if (pre > 0) lens(c, add(at, mul(norm(dir), 0.1)), dir, 0.22 * s * pre, t, { alpha: pre });
    const post = fade(t - t0, 6, 0.3, 5);
    if (post > 0) { burst(c, at, dir, 0.08 * s, 0.65 * s, 8, t, { alpha: post, phase: t0 }); bloom(c, at, 0.55 * s, post); }
  }
  /** A Sunshot from from to to, fired at t0: the slug in flight and the strike where it lands. Returns the tick it lands. */
  function shotAt(c, from, to, t0, t, o = {}) {
    const d = sub(to, from), L = len(d), t1 = t0 + L / (o.speed || 1.5), s = o.size || 1;
    if (t >= t0 && t < t1) { const k = (t - t0) / (t1 - t0); slug(c, add(from, mul(d, k)), d, t, s, 1, L * k); }
    if (o.strike !== false) strike(c, to, mul(norm(d), -1), t1, t, 0.8 * s, o.seed || 3);
    return t1;
  }
  /** Where a shot from from meets a foe standing at foe: its chest, on the side facing the shooter. */
  const faceOf = (from, foe, y = 1.25) => { const d = norm(sub(chest(foe, y), from)); return sub(chest(foe, y), mul(d, 0.28)); };
  /** A zombie that walks, is struck at t1 (flash and a push of push blocks) and, with fall, goes down. */
  function zombie(c, at, yaw, t, t1 = 1e9, o = {}) {
    const k = t > t1 ? easeOut(clamp((t - t1) / (o.over || 10), 0, 1)) : 0, back = fwd(yaw + Math.PI);
    const p = add(at, add(mul(back, (o.push || 0.5) * k), [0, (o.lift || 0) * Math.sin(Math.PI * Math.min(1, k)), 0]));
    const walk = t > t1 ? 0 : 0.4 * Math.sin(t * 0.35 + (o.seed || 0));
    const pose = { raiseR: 1.5, raiseL: 1.45, legR: walk, legL: -walk, hurt: t > t1 ? fade(t - t1, 8, 0.5, 6) : 0, tumble: o.fall ? -1.4 * k : -0.25 * fade(t - t1, 10, 1, 8), armour: o.armour };
    if (o.pose) Object.assign(pose, o.pose);
    K.figure(c, o.kind || 'zombie', p, yaw, pose);
    if (o.heat) lightFigure(c, o.kind || 'zombie', p, yaw, pose, GOLD, o.heat);
    return p;
  }
  /** A torch: a stick and a flame of light that dims as Second Dawn drinks it (lit 0 to 1, more is brighter). */
  function torch(c, at, lit, t, i) {
    if (c.solid()) c.box(add(at, [0, 0.3, 0]), 0.06, 0.3, 0.06, 0, 0, 0, rgb(0x6b4a28), 1);
    if (c.glow() && lit > 0.01) {
      const f = 0.85 + 0.15 * Math.sin(t * 0.7 + i * 1.7), p = add(at, [0, 0.68, 0]);
      c.glowAt(p, 0.9 * lit, AMBER, 0.45 * f * Math.min(1, lit)); c.glowAt(p, 0.3 * lit, CORE, 0.95 * f * Math.min(1, lit));
      c.disc(add(at, [0, 0.03, 0]), UP, 2.6 * Math.min(1.3, lit), AMBER, 0.14 * Math.min(1, lit), 0);
    }
  }
  /** The sun, low in the sky, and its light pouring down onto someone: wide soft shafts from the sky. */
  const SUN = [-20, 7, 12];
  function sun(c, a = 1) {
    if (!c.glow()) return;
    c.glowAt(SUN, 9, GOLD, 0.35 * a); c.glowAt(SUN, 3.6, CORE, 0.95 * a); c.glowAt(SUN, 1.8, WHITE, a);
  }
  /** Sunlight being drunk: motes drifting down from the sun into a point, and a soft shaft of light onto it. */
  function drink(c, into, t, a, seed = 1, n = 18) {
    if (!c.glow() || a <= 0.003) return;
    const d = norm(sub(SUN, into));
    c.ribbon([add(into, mul(d, 9)), into], 0.55, CORE, 0, 0.16 * a);
    for (let i = 0; i < n; i++) {
      const k = (((t / 30 + hash(seed, i)) % 1) + 1) % 1, side = [hash(seed, i + 40) - 0.5, hash(seed, i + 80) - 0.5, hash(seed, i + 120) - 0.5];
      const p = add(into, add(mul(d, 6 * (1 - k)), mul(side, 1.6 * (1 - k))));
      c.glowAt(p, 0.1, GOLD, a * Math.sin(Math.PI * k)); c.glowAt(p, 0.04, WHITE, a * Math.sin(Math.PI * k));
    }
  }

  const scenes = [];

  // ---------------------------------------------------------------- Daylight: the resource and a body that grows
  scenes.push({
    id: 'body', name: 'Daylight', kind: 'The resource and a body that grows', length: 130, night: false,
    cam: { target: [0.25, 1.35, 0.3], yaw: 2.25, pitch: 0.12, dist: 3.7 },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'She stands in the open with her palms turned up and the sun pours in: motes of light drift down into her hands and climb the veins of her arms, white-gold. How far they climb is her Daylight, and how far they can climb grows with her Level: to the elbows at 1, the shoulders at 10 (with gold in her eyes), across the collarbone at 20 (with a halo behind her head, Zenith\'s gauge) and up the face at 30, where an aureole of rays turns behind her back. When she fires, a pulse runs down the vein to her hand and that arm\'s light drops a step; in the sun it climbs back.',
    beats: [[0, 'Palms up in the open sun'], [6, 'Motes of sunlight drift down into her hands'], [12, 'The veins fill from the wrists, white-gold'], [64, 'Full: as far up as her Level lets it climb'], [80, 'She fires: a pulse runs down the vein to her hand'], [86, 'The Sunshot leaves, and that arm\'s light drops a step'], [100, 'In the sun it climbs back']],
    build: ['The veins are drawn on the arm\'s own boxes, so they follow every pose the rig gives the arm', 'How far the light climbs is the Daylight bar itself: the HUD bar and the arms always agree', 'At night the motes and shaft are gone: the veins only drain, and refill as a slow trickle'],
    draw(c, t) {
      const lv = this.opt.lv, reach = REACH[lv], P = [0, 0, 0];
      const aim = smooth(78, 84, t) * (1 - smooth(98, 112, t));
      const pose = { raiseR: 0.55 + 1.0 * aim, raiseL: 0.55, spreadR: 0.45 * (1 - aim), spreadL: 0.45, headPitch: -0.1 * (1 - aim) };
      K.figure(c, 'hero', P, 0, pose);
      const full = reach * smooth(8, 64, t), spent = 0.22 * reach * smooth(80, 86, t) * (1 - smooth(100, 128, t));
      sunBody(c, P, 0, pose, t, { lv, fillL: full, fillR: full - spent, flowR: t > 78 && t < 88 ? -1 : 1, zenith: lv >= 20 ? 0.7 * smooth(64, 120, t) : 0 });
      sun(c);
      const sip = smooth(2, 10, t) * (1 - smooth(70, 80, t)) + smooth(96, 104, t) * 0.6;
      drink(c, K.hand(P, 0, pose, 1), t, sip, 1); drink(c, K.hand(P, 0, pose, -1), t, sip, 2);
      if (c.glow()) {
        const from = palm(P, 0, { raiseR: 1.55, raiseL: 0.55, spreadL: 0.45 }, 1);
        muzzle(c, from, [1, 0, 0], 86, t, 0.8);
        shotAt(c, from, [14, 1.35, 0], 86, t, { strike: false, size: 0.8 });
      }
    },
  });

  // ---------------------------------------------------------------- Sunshot: the quick draw and the heavy shot
  const SHOT_FOES = [[9, 0, -1.6], [10, 0, 0.6], [8.6, 0, 2.4]];
  scenes.push({
    id: 'sunshot', name: 'Sunshot', kind: 'Core move, Level 1', length: 84,
    cam: { target: [4.8, 1.2, 0.2], yaw: -Math.PI / 2 + 0.35, pitch: 0.22, dist: 12.5 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: quick draw'], ['hold', 'Hold: heavy shot']] }],
    about: 'Tap: a quick draw from the hip. A small lens flicks open in front of her palm for an instant, and a slug of light leaves with a sunburst, a white head in a gold tail, a little sunburst turning round it. Right, left, right, then both hands together for a heavier finisher that throws its foe. Every hit answers: a white flash, a halo on the struck face, motes and a gold glow that cools. Hold: her left hand grips her right wrist, a lens grows in front of the palm and gathers to a white focus while the light drains down her veins into it; released, one heavy slug that pierces two foes in a line.',
    beats: [[0, 'Quick draw: a lens flicks open at the palm'], [6, 'Right'], [11, 'Left'], [16, 'Right: three foes struck, each answering'], [24, 'Both hands together: the lens grows'], [30, 'The finisher: heavier, and it throws']],
    beatsHold: [[0, 'Left hand on the right wrist: a lens grows at the palm'], [6, 'It gathers: rings draw inward, the focus whitens'], [10, 'The veins drain down into it'], [32, 'Released: one heavy slug, and she rocks back'], [36, 'It pierces the first foe'], [39, 'and the second']],
    beatsFor(opt) { return opt.v === 'hold' ? this.beatsHold : this.beats; },
    build: ['Each shot\'s lens flick is 3 ticks: long enough to read as the plan, short enough to stay a quick draw', 'The slug is a projectile entity; its art is the head, tail and turning sunburst', 'The hold\'s cost leaves the veins as you watch: the bar drains into the lens, not all at once on release'],
    draw(c, t) {
      const P = [0, 0, 0];
      if (this.opt.v === 'hold') {
        const fireT = 32, Z = [[6, 0, 0.3], [11, 0, 0.3]];
        const g = smooth(0, 6, t) * (1 - smooth(fireT + 10, fireT + 22, t)), kick = fade(t - fireT, 12, 0.5, 9);
        const pose = { raiseR: 1.5 * g, raiseL: 1.38 * g, spreadL: -0.5 * g, lean: 0.1 * g - 0.22 * kick };
        K.figure(c, 'hero', P, 0, pose);
        const charge = smooth(4, fireT, t) * (1 - smooth(fireT, fireT + 2, t));
        sunBody(c, P, 0, pose, t, { lv: 10, fillR: 0.5 - 0.2 * smooth(6, fireT, t), fillL: 0.5 - 0.12 * smooth(6, fireT, t), flowR: -1, flowL: -1 });
        const from = palm(P, 0, pose, 1), dir = [1, 0, 0];
        if (t < fireT + 2) lens(c, add(from, [0.35, 0, 0]), dir, 0.1 + 0.45 * smooth(2, 22, t), t, { charge, focal: 0.55, pull: 0.06, alpha: 1 - smooth(fireT, fireT + 2, t) });
        if (c.glow()) { burst(c, add(from, [0.9, 0, 0]), dir, 0.2, 1.6, 12, t, { alpha: fade(t - fireT, 8, 0.3, 7) }); bloom(c, add(from, [0.9, 0, 0]), 1.6, fade(t - fireT, 8, 0.3, 7)); }
        const end = [22, 1.35, 0.3], d = sub(end, add(from, [0.9, 0, 0])), sp = 1.6;
        if (t >= fireT) { const k = (t - fireT) * sp / len(d); if (k < 1) slug(c, add(add(from, [0.9, 0, 0]), mul(d, k)), d, t, 2.1, 1 - smooth(0.8, 1, k), len(d) * k); }
        Z.forEach((z, i) => {
          const t1 = fireT + (z[0] - 0.3 - from[0] - 0.9) / sp;
          zombie(c, z, Math.PI, t, t1, { push: 2.2, lift: 0.5, fall: true, over: 14, seed: i, armour: { helmet: i === 1 } });
          strike(c, [z[0] - 0.3, 1.3, z[2]], [-1, 0, 0], t1, t, 1.5, 11 + i);
          if (c.glow()) c.ring([z[0] + 0.3, 1.3, z[2]], [1, 0, 0], 0.4 + (t - t1) * 0.08, 0.1, 0, TAU, GOLD, t > t1 ? 0.7 * (1 - (t - t1) / 12) : 0);
        });
        return;
      }
      const shots = [[6, 1, 0], [11, -1, 1], [16, 1, 2]], fin = 30;
      let pose = { raiseR: 0.25, raiseL: 0.25 }, yaw = 0;
      for (const [t0, side, f] of shots) {
        const k = smooth(t0 - 3, t0, t) * (1 - smooth(t0 + 3, t0 + 8, t));
        if (side > 0) pose.raiseR = Math.max(pose.raiseR, 0.25 + 1.3 * k); else pose.raiseL = Math.max(pose.raiseL, 0.25 + 1.3 * k);
        if (k > 0.01) yaw = yawTo(P, SHOT_FOES[f]) * k;
      }
      const both = smooth(fin - 6, fin - 2, t) * (1 - smooth(fin + 6, fin + 14, t));
      if (both > 0.01) { pose.raiseR = Math.max(pose.raiseR, 1.5 * both); pose.raiseL = Math.max(pose.raiseL, 1.5 * both); pose.spreadR = -0.28 * both; pose.spreadL = -0.28 * both; yaw = yawTo(P, SHOT_FOES[1]) * both; }
      pose.lean = -0.15 * fade(t - fin, 10, 0.5, 8);
      K.figure(c, 'hero', P, yaw, pose);
      const drop = shots.reduce((s, [t0, side]) => s + (t > t0 ? 0.035 : 0) * (side > 0 ? 1 : 0), 0);
      sunBody(c, P, yaw, pose, t, { lv: 10, fillR: 0.5 - drop - (t > fin ? 0.05 : 0), fillL: 0.5 - (t > 11 ? 0.035 : 0) - (t > fin ? 0.05 : 0) });
      const hits = [1e9, 1e9, 1e9];
      for (const [t0, side, f] of shots) {
        const from = t >= t0 - 3 ? palm(P, yawTo(P, SHOT_FOES[f]), { raiseR: 1.55, raiseL: 1.55 }, side) : null;
        if (!from) continue;
        muzzle(c, from, sub(chest(SHOT_FOES[f]), from), t0, t);
        hits[f] = Math.min(hits[f], shotAt(c, from, faceOf(from, SHOT_FOES[f]), t0, t, { seed: t0 }));
      }
      const fy = yawTo(P, SHOT_FOES[1]), fp = { raiseR: 1.5, raiseL: 1.5, spreadR: -0.28, spreadL: -0.28 };
      const fromF = lerp(palm(P, fy, fp, 1), palm(P, fy, fp, -1), 0.5);
      if (t > fin - 6 && t < fin + 1) lens(c, add(fromF, mul(fwd(fy), 0.2)), fwd(fy), 0.4 * smooth(fin - 6, fin - 2, t), t, { charge: smooth(fin - 5, fin, t), focal: 0.35 });
      muzzle(c, fromF, fwd(fy), fin, t, 1.6);
      const finHit = shotAt(c, fromF, faceOf(fromF, SHOT_FOES[1]), fin, t, { size: 1.7, seed: 21 });
      SHOT_FOES.forEach((z, i) => zombie(c, z, yawTo(z, P), t, i === 1 ? finHit : hits[i], i === 1 ? { push: 2.6, lift: 0.6, fall: true, over: 14, seed: i } : { push: 0.5, seed: i, armour: { helmet: i === 0 } }));
      if (t < finHit) { const h = hits[1]; if (t > h && c.glow()) c.glowAt(chest(SHOT_FOES[1]), 0.5, GOLD, 0.6 * (1 - (t - h) / 20)); }
    },
  });

  // ---------------------------------------------------------------- Burning Glass: the beam
  const SWEEP_FOES = [-0.55, 0, 0.55];
  scenes.push({
    id: 'burningglass', name: 'Burning Glass', kind: 'Core move, Level 1', length: 90,
    cam: { target: [3.6, 1.2, 0.3], yaw: -Math.PI / 2 + 0.42, pitch: 0.26, dist: 11.5 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['hold', 'Hold: the beam'], ['sweep', 'Sprinting: a sweep']] }],
    about: 'Hold: both hands frame a lens in front of her and it gathers to a white focus, then gives it as a beam: a white core in a gold sheath and amber haze, narrow where it leaves the focus, with halos of light sliding down it to the foe. The longer she holds it the wider it grows, and what it holds heats: the zombie glows gold through and is pushed back step by step until it falls. Nothing is set alight. Sprinting: one sweep of the beam across her front; it strikes each foe as it crosses and leaves a fan of light hanging where it passed, cooling from white to amber.',
    beats: [[0, 'Both hands frame a lens: it gathers'], [6, 'The beam reaches out'], [9, 'It strikes: flash, halo, motes'], [20, 'Held: halos slide down it, and it widens'], [40, 'The foe glows gold through as it heats, pushed back'], [62, 'Released: the foe falls; its glow cools']],
    beatsSweep: [[0, 'Sprinting: a lens at the right hand'], [8, 'The beam sweeps across her front'], [13, 'It strikes each foe as it crosses'], [30, 'A fan of light hangs where it passed, cooling']],
    beatsFor(opt) { return opt.v === 'sweep' ? this.beatsSweep : this.beats; },
    build: ['The beam\'s width is one function of how long it has been held, read by the server for its hit box', 'Heat is shown on the foe itself (a gold overlay) rather than with fire particles', 'The beam is a held drain: the veins drain while it holds'],
    draw(c, t) {
      const P = [0, 0, 0];
      if (this.opt.v === 'sweep') {
        const a0 = -0.8, a1 = 0.8, s0 = 8, s1 = 26, R = 8.6;
        const ang = a0 + (a1 - a0) * smooth(s0, s1, t), on1 = smooth(4, 8, t) * (1 - smooth(s1 + 1, s1 + 5, t));
        const pose = { raiseR: 1.5 * smooth(0, 4, t) * (1 - smooth(s1 + 2, s1 + 10, t)), lean: 0.2, legR: 0.5 * Math.sin(t * 0.5), legL: -0.5 * Math.sin(t * 0.5) };
        const yaw = ang * smooth(0, 4, t);
        const P2 = P;
        K.figure(c, 'hero', P2, yaw, pose);
        sunBody(c, P2, yaw, pose, t, { lv: 10, fillR: 0.5 - 0.15 * smooth(s0, s1, t), fillL: 0.5, flowR: -1 });
        const from = add(palm(P2, yaw, pose, 1), mul(fwd(yaw), 0.4));
        if (t < s0) lens(c, from, fwd(yaw), 0.3 * smooth(0, 4, t), t, { charge: smooth(2, 8, t), focal: 0.3 });
        if (t >= s0 - 2) shaft(c, add(from, mul(fwd(yaw), 0.3)), add(P2, flat(R, ang, 1.3)), 0.27, t, { alpha: on1, reveal: smooth(s0 - 2, s0, t) });
        if (c.glow()) for (let i = 0; i < 30; i++) {
          const f0 = i / 30, f1 = (i + 1) / 30, A0 = a0 + (a1 - a0) * f0, A1 = a0 + (a1 - a0) * f1;
          const passed = s0 + (s1 - s0) * f0, age = t - passed;
          if (age < 0 || age > 26) continue;
          const al = 0.55 * (1 - age / 26), col = mixc(CORE, AMBER, age / 26);
          c.quad(add(P2, flat(1, A0, 1.3)), add(P2, flat(R, A0, 1.3)), add(P2, flat(R, A1, 1.3)), add(P2, flat(1, A1, 1.3)), col, 0.03 * al, al, al, 0.03 * al);
        }
        SWEEP_FOES.forEach((a, i) => {
          const z = flat(7, a), tc = s0 + (s1 - s0) * clamp((a - a0) / (a1 - a0), 0, 1);
          zombie(c, z, a + Math.PI, t, tc, { push: 1.2, lift: 0.3, fall: true, over: 12, seed: i, heat: t > tc ? 0.35 * (1 - smooth(tc + 10, tc + 40, t)) : 0 });
          strike(c, flat(6.72, a, 1.3), [-Math.cos(a), 0, -Math.sin(a)], tc, t, 1.1, 30 + i);
        });
        return;
      }
      const end = 62, Z = [7, 0, 0];
      const pose = { raiseR: 1.5 * smooth(0, 4, t) * (1 - smooth(end + 4, end + 14, t)), raiseL: 1.4 * smooth(0, 4, t) * (1 - smooth(end + 4, end + 14, t)), spreadL: -0.45, spreadR: -0.1, lean: 0.12 };
      K.figure(c, 'hero', P, 0, pose);
      sunBody(c, P, 0, pose, t, { lv: 10, fillR: 0.5 - 0.22 * smooth(9, end, t), fillL: 0.5 - 0.16 * smooth(9, end, t), flowR: -1, flowL: -1 });
      const from = add(lerp(palm(P, 0, pose, 1), palm(P, 0, pose, -1), 0.5), [0.3, 0, 0]);
      if (t < 9) lens(c, from, [1, 0, 0], 0.32 * smooth(0, 4, t), t, { charge: smooth(2, 8, t), focal: 0.35, pull: 0.07 });
      const push = 1.4 * smooth(12, end, t), Zp = add(Z, [push, 0, 0]);
      const w = 0.17 + 0.27 * smooth(9, end, t), on1 = 1 - smooth(end, end + 3, t);
      shaft(c, add(from, [0.35, 0, 0]), [Zp[0] - 0.3, 1.3, 0], w, t, { alpha: on1, reveal: smooth(6, 9, t) });
      const zp = zombie(c, Zp, Math.PI, t, end, { push: 1.6, fall: true, over: 14, pose: { hurt: t > 9 && t < end ? 0.15 + 0.15 * Math.sin(t * 0.8) : 0 }, heat: 0.1 + 0.5 * smooth(9, end, t) * (1 - smooth(end + 6, end + 40, t)) });
      for (let k = 0; k < 9; k++) strike(c, [Zp[0] - 0.3, 1.3, 0], [-1, 0, 0], 9 + k * 6, t, 0.7 + 0.08 * k, 40 + k);
      strike(c, add(zp, [-0.3, 1.0, 0]), [-1, 0, 0], end, t, 1.5, 60);
    },
  });

  // ---------------------------------------------------------------- Flash: the blinding cone, and the flare
  const FLASH_FOES = [[3.4, 0, -1.3], [4.6, 0, 1.1], [6.1, 0, -0.1]];
  /** A foe blinded at tb: light bursts at its eyes, it throws its arms over its face and staggers away, a glow left at its eyes. */
  function blinded(c, kind, at, yaw, t, tb, seed) {
    const k = t > tb ? 1 : 0, cover = smooth(tb, tb + 4, t) * (1 - smooth(tb + 26, tb + 40, t)), turn = 1.6 * smooth(tb + 10, tb + 40, t);
    const p = add(at, mul(fwd(yaw + Math.PI), 0.8 * smooth(tb, tb + 14, t)));
    const walk = 0.35 * Math.sin(t * 0.35 + seed);
    K.figure(c, kind, p, yaw + turn * (seed % 2 ? 1 : -1), { raiseR: 1.5 + 1.1 * cover * k, raiseL: 1.45 + 1.1 * cover * k, spreadR: -0.3 * cover, spreadL: -0.3 * cover, headPitch: -0.35 * cover, lean: -0.15 * cover, legR: walk, legL: -walk, hurt: fade(t - tb, 6, 0.5, 5) });
    if (!c.glow() || t < tb) return;
    const eyes = K.bodyPoint(p, yaw + turn * (seed % 2 ? 1 : -1), [4.3 * PX, 27.6 * PX, 0]);
    burst(c, eyes, null, 0.05, 0.75, 8, t, { alpha: fade(t - tb, 8, 0.3, 7), phase: seed });
    c.glowAt(eyes, 0.28, GOLD, 0.55 * (0.75 + 0.25 * Math.sin(t * 0.9 + seed)));
    c.glowAt(eyes, 0.1, WHITE, 0.8);
  }
  scenes.push({
    id: 'flash', name: 'Flash', kind: 'Core move, Level 3', length: 90,
    cam: { target: [2.6, 1.2, 0.4], yaw: -Math.PI / 2 + 0.6, pitch: 0.3, dist: 12 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: the flash'], ['flare', 'Sneaking: a flare']] }],
    about: 'Tap: she brings her palms together and a point of white gathers between them; then she throws them apart and the light goes out in a cone in front of her, a sunburst at her hands. Every foe in the cone is struck in the eyes: light bursts at its face, it throws its arms over its eyes and staggers away, a gold glare left at its eyes while it is blind. The skeleton behind her, outside the cone, is untouched. Sneaking: she throws a flare up instead, which bursts into a small hanging sun that lights the ground round it for a minute.',
    beats: [[0, 'Palms together: a point of white gathers'], [5, 'Thrown apart: a cone of light, a sunburst at her hands'], [7, 'Each foe in the cone is struck in the eyes'], [12, 'They cover their faces and stagger away, blind'], [30, 'The skeleton behind her was outside the cone']],
    beatsFlare: [[0, 'Sneaking: she winds up'], [4, 'The flare leaves her hand'], [16, 'It bursts into a small hanging sun'], [24, 'It lights the ground round it, and sinks slowly']],
    beatsFor(opt) { return opt.v === 'flare' ? this.beatsFlare : this.beats; },
    build: ['Blindness is the vanilla effect plus mobs losing their target; the gold glare at the eyes marks who is blind', 'The cone\'s reach and angle live in one geometry class read by the server and the drawing', 'The flare is a light-emitting entity (a placed light block that moves with it, removed when it ends)'],
    draw(c, t) {
      const P = [0, 0, 0];
      if (this.opt.v === 'flare') {
        const rel = 4, burstT = 16, S = [5.5, 6.2, 0.2];
        const pose = { raiseR: 2.6 * smooth(0, 4, t) * (1 - smooth(rel + 2, rel + 10, t)), lean: 0.35, legR: 0.3, legL: -0.2 };
        K.figure(c, 'hero', P, 0, pose);
        sunBody(c, P, 0, pose, t, { lv: 10, fillR: 0.5 - (t > rel ? 0.06 : 0), fillL: 0.5 });
        const from = K.hand(P, 0, { raiseR: 2.6, lean: 0.35 }, 1);
        if (t >= rel && t < burstT) { const k = (t - rel) / (burstT - rel), p = add(lerp(from, S, k), [0, 2.2 * Math.sin(Math.PI * k), 0]); slug(c, p, sub(S, from), t, 0.8, 1, 2); }
        const lit = smooth(burstT, burstT + 3, t), sink = Math.max(0, t - burstT) * 0.012, Sp = sub(S, [0, sink, 0]);
        if (c.glow() && t >= burstT) {
          bloom(c, Sp, 2.4, lit * (0.85 + 0.15 * Math.sin(t * 0.6)));
          burst(c, Sp, null, 0.25, 1.4, 12, t, { spin: 0.03, alpha: 0.8 * lit });
          c.glowAt(Sp, 7, CORE, 0.2 * lit);
          c.disc([Sp[0], 0.04, Sp[2]], UP, 8, CORE, 0.32 * lit, 0);
          c.ring([Sp[0], 0.04, Sp[2]], UP, 8, 0.6, 0, TAU, GOLD, 0.12 * lit);
          strike(c, Sp, [0, -1, 0], burstT, t, 2, 70);
        }
        [[7, 0, 3.2], [8.2, 0, -2.6], [4.2, 0, -3.8]].forEach((z, i) => zombie(c, add(z, mul(fwd(yawTo(z, P)), 0.02 * t)), yawTo(z, P), t, 1e9, { seed: i }));
        return;
      }
      const go = 5;
      const tog = smooth(0, 4, t) * (1 - smooth(go, go + 1.5, t)), apart = smooth(go, go + 1.5, t) * (1 - smooth(go + 14, go + 26, t));
      const pose = { raiseR: 1.25 * tog + 1.35 * apart, raiseL: 1.25 * tog + 1.35 * apart, spreadR: -0.38 * tog + 1.0 * apart, spreadL: -0.38 * tog + 1.0 * apart, lean: 0.12 * apart };
      K.figure(c, 'hero', P, 0, pose);
      sunBody(c, P, 0, pose, t, { lv: 10, fillR: 0.5 - (t > go ? 0.07 : 0), fillL: 0.5 - (t > go ? 0.07 : 0) });
      const mid = add(lerp(K.hand(P, 0, pose, 1), K.hand(P, 0, pose, -1), 0.5), [0.15, 0, 0]);
      if (c.glow()) {
        bloom(c, mid, 0.2 + 0.4 * smooth(0, go, t), smooth(0, 3, t) * (1 - smooth(go, go + 1, t)));
        const f = fade(t - go, 12, 0.4, 10);
        if (f > 0) {
          const apex = [0.45, 1.35, 0], reach = 2 + 4.5 * easeOut((t - go) / 4), n = 32;
          for (const [rr, al] of [[0.62, 0.32], [0.3, 0.5]]) for (let i = 0; i < n; i++) {
            const a0 = i / n * TAU, a1 = (i + 1) / n * TAU, ray = 0.5 + 0.5 * Math.sin(i * 2.7 + t * 0.3);
            const rim = a => [apex[0] + reach, apex[1] + Math.sin(a) * reach * rr * 0.6, apex[2] + Math.cos(a) * reach * rr];
            c.tri(apex, rim(a0), rim(a1), rr > 0.5 ? GOLD : CORE, al * f, al * f * ray * 0.4, al * f * ray * 0.4);
          }
          burst(c, apex, [1, 0, 0], 0.2, 2.4, 16, t, { alpha: f, spin: 0.05 });
          c.glowAt(apex, 6, WHITE, 0.9 * f * (1 - (t - go) / 12));
        }
      }
      FLASH_FOES.forEach((z, i) => blinded(c, 'zombie', z, yawTo(z, P), t, go + 0.6 + z[0] * 0.15, i));
      const S = [-3.6, 0, -2.4];
      K.figure(c, 'skeleton', S, yawTo(S, P), { raiseR: 1.5, raiseL: 1.5 });
    },
  });

  // ---------------------------------------------------------------- Sunspot: the sky's light focused down
  scenes.push({
    id: 'sunspot', name: 'Sunspot', kind: 'Core move, Level 6', length: 100,
    cam: { target: [4, 3.2, 0.4], yaw: -Math.PI / 2 + 0.5, pitch: 0.2, dist: 18 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: one strike'], ['hold', 'Hold: steer it']] }],
    about: 'She lifts her hand to the sky and brings it down at a spot. High above it a lens of light opens, turning, and gathers; on the ground a ring of light closes on the spot like sunlight through a magnifying glass, its middle brightening as it tightens. That ring is the warning: step out of it. When it closes, a column of sunlight comes down through the lens: halos slide down it, the ground flashes white, foes inside are seared and thrown, and the ground glows gold where it struck, cooling to amber. Hold: once it lands she steers the burning spot along the ground, a trail of cooling light behind it.',
    beats: [[0, 'Hand to the sky, then down at the spot'], [3, 'High above, a lens of light opens'], [6, 'On the ground a ring of light closes on the spot (the warning)'], [26, 'Closed: a column of sunlight comes down'], [28, 'The ground flashes; foes in it are seared and thrown'], [50, 'The column fades; the ground glows gold and cools'], [60, 'The zombie that stepped back is untouched']],
    beatsHold: [[0, 'Hand to the sky, then down'], [6, 'The ring closes (the warning)'], [26, 'The column comes down'], [32, 'Held: she steers the spot along the ground'], [40, 'Each foe it crosses is struck'], [80, 'A trail of cooling light where it went']],
    beatsFor(opt) { return opt.v === 'hold' ? this.beatsHold : this.beats; },
    build: ['The focal ring\'s radius is one function of time shared with the server: the strike lands as it closes', 'Under a roof the lens forms below the roof, smaller (the server traces up from the spot)', 'At night it spends saved Daylight and the column is just as strong'],
    draw(c, t) {
      const P = [0, 0, 0], hold = this.opt.v === 'hold', land = 26;
      const path = k => hold ? lerp([6, 0, -2.6], [8.4, 0, 3.4], smooth(0, 1, k)) : [7, 0, 0.5];
      const steer = hold ? clamp((t - 32) / 48, 0, 1) : 0, S = path(steer);
      const up = smooth(0, 4, t) * (1 - smooth(6, 10, t)), point = smooth(6, 10, t) * (1 - smooth(hold ? 84 : 44, hold ? 94 : 56, t));
      const yaw = yawTo(P, S);
      const pose = { raiseR: 2.9 * up + 1.15 * point, raiseL: 0.3, lean: 0.05 };
      K.figure(c, 'hero', P, yaw, pose);
      sunBody(c, P, yaw, pose, t, { lv: 10, fillR: 0.5 - 0.12 * smooth(land - 2, land, t) - (hold ? 0.14 * steer : 0), fillL: 0.5, flowR: -1 });
      const L = add(S, [0, 9, 0]), lr = 2.4 * smooth(2, 12, t) * (1 - smooth(hold ? 86 : 48, hold ? 96 : 58, t));
      lens(c, L, [0, -1, 0], lr, t, { charge: smooth(6, land, t) * (1 - smooth(land, land + 2, t)), focal: 9, pull: 0.05 });
      focalRing(c, path(0), 2.8, smooth(6, land, t), t, 1 - smooth(land, land + 3, t));
      const on1 = 1 - smooth(hold ? 84 : 44, hold ? 92 : 56, t);
      column(c, S, 1.05, 9, t, { reach: smooth(land - 1, land + 2, t), alpha: on1 });
      strike(c, add(S, [0, 0.1, 0]), UP, land + 1, t, 2.2, 80);
      if (c.glow()) {
        for (let k = 0; k < 3; k++) { const age = t - land - 1 - k * 5; if (age > 0 && age < 24) c.ring(add(S, [0, 0.05, 0]), UP, 0.6 + age * 0.22, 0.22, 0, TAU, GOLD, 0.6 * (1 - age / 24)); }
        const marks = hold ? 24 : 1;
        for (let m = 0; m < marks; m++) {
          const at = hold ? m / (marks - 1) : 0, when = hold ? 32 + at * 48 : land + 1, age = t - when;
          if (age < 0 || age > 60 || (hold && at > steer + 0.001)) continue;
          const cool = age / 60;
          c.disc(add(path(at), [0, 0.035, 0]), UP, hold ? 1.1 : 1.7, mixc(CORE, AMBER, cool), 0.55 * (1 - cool), 0);
        }
      }
      const foes = hold ? [[6.6, 0, -1.1], [7.4, 0, 1.2], [8.1, 0, 2.9]] : [[7.6, 0, 0.0], [6.6, 0, 1.2]];
      foes.forEach((z, i) => {
        let tc = land + 1;
        if (hold) { for (let k = 0; k <= 48; k++) if (dist(path(k / 48), z) < 0.9) { tc = 32 + k; break; } }
        const a = yawTo(S, z);
        zombie(c, z, yawTo(z, P), t, tc, { push: 1.4, lift: 0.5, fall: true, over: 12, seed: i, heat: t > tc ? 0.4 * (1 - smooth(tc + 8, tc + 40, t)) : 0 });
        strike(c, chest(z, 1.1), [Math.cos(a), 0, Math.sin(a)], tc, t, 0.9, 90 + i);
      });
      if (!hold) { const z = [4.6, 0, -2.6]; zombie(c, add(z, [-0.06 * Math.min(t, 18) + 0.08 * Math.max(0, Math.min(t, 26) - 18), 0, 0]), yawTo(z, P), t, 1e9, { seed: 7 }); }
    },
  });

  // ---------------------------------------------------------------- Prism: one shot or beam, split across many
  const PRISM_FOES = [[10.5, 0, -4], [11, 0, -2], [11.5, 0, 0], [11, 0, 2], [10.5, 0, 4]];
  scenes.push({
    id: 'prism', name: 'Prism', kind: 'Core move, Level 10', length: 90,
    cam: { target: [5.4, 1.3, 0], yaw: -Math.PI / 2 + 0.55, pitch: 0.36, dist: 13 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: split shots'], ['hold', 'Hold: split the beam']] }],
    about: 'She sweeps her hand and a lens opens in front of her, then folds into a prism of light: a turning three-sided glass with bright edges and a band of light round its waist. Tap: each of her next three Sunshots goes into the prism, which flashes and splits it into three slugs that fan out to three foes. Hold: Burning Glass into the prism comes out as five beams that bend out and find a foe each, every one holding and heating its target.',
    beats: [[0, 'A sweep of the hand: a lens opens'], [5, 'It folds into a prism of light'], [12, 'A Sunshot into the prism: it splits in three'], [22, 'The second'], [32, 'The third'], [44, 'Three shots spent: the prism fades']],
    beatsHold: [[0, 'A lens folds into a prism'], [10, 'Burning Glass into it'], [12, 'Five beams come out and bend to find a foe each'], [30, 'Held: each foe heats'], [70, 'Released: the beams and prism fade']],
    beatsFor(opt) { return opt.v === 'hold' ? this.beatsHold : this.beats; },
    build: ['A prism is an entity at a fixed spot; shots that enter it are replaced by three (or five beams) aimed by the server', 'The split beams pick the nearest foes in a cone, the same list the drawing reads', 'Bank Shot and Mirror Hall both build on the prism entity'],
    draw(c, t) {
      const P = [0, 0, 0], PR = [2.9, 1.35, 0], hold = this.opt.v === 'hold';
      const make = smooth(0, 5, t), gone = smooth(hold ? 70 : 42, hold ? 80 : 50, t), size = make * (1 - gone);
      if (t < 8) lens(c, PR, [1, 0, 0], 0.55 * smooth(0, 3, t), t, { alpha: 1 - smooth(4, 7, t) });
      prism(c, PR, size, t, smooth(3, 6, t) * (1 - gone));
      if (hold) {
        const b0 = 10, b1 = 70, on1 = smooth(b0, b0 + 2, t) * (1 - smooth(b1, b1 + 3, t));
        const g = smooth(6, 10, t) * (1 - smooth(b1 + 2, b1 + 10, t));
        const pose = { raiseR: 1.5 * g, raiseL: 1.38 * g, spreadL: -0.45 * g, spreadR: -0.08, lean: 0.1 };
        K.figure(c, 'hero', P, 0, pose);
        sunBody(c, P, 0, pose, t, { lv: 10, fillR: 0.5 - 0.2 * smooth(b0, b1, t), fillL: 0.5 - 0.15 * smooth(b0, b1, t), flowR: -1, flowL: -1 });
        const from = add(lerp(palm(P, 0, pose, 1), palm(P, 0, pose, -1), 0.5), [0.3, 0, 0]);
        shaft(c, from, sub(PR, [0.3, 0, 0]), 0.25, t, { alpha: on1, reveal: smooth(b0, b0 + 2, t) });
        PRISM_FOES.forEach((z, i) => {
          const tf = b0 + 2 + i * 0.6, k = easeOut(clamp((t - tf) / 5, 0, 1)), Zp = add(z, [0.9 * smooth(tf + 4, b1, t), 0, 0]);
          const straight = add(PR, mul(norm(sub(chest(z), PR)), 3)), endP = lerp(straight, faceOf(PR, Zp), k);
          shaft(c, add(PR, mul(norm(sub(endP, PR)), 0.35)), endP, 0.17, t, { alpha: on1 * smooth(tf, tf + 1, t), reveal: smooth(tf, tf + 2, t), col: i % 2 ? GOLD : mixc(GOLD, ROSE, 0.45) });
          zombie(c, Zp, yawTo(Zp, P), t, b1, { push: 1.2, fall: true, over: 14, seed: i, heat: 0.4 * smooth(tf + 4, b1, t) * (1 - smooth(b1 + 6, b1 + 40, t)), pose: { hurt: t > tf + 4 && t < b1 ? 0.4 + 0.4 * Math.sin(t * 0.8 + i) : 0 } });
          for (let s = 0; s < 8; s++) strike(c, faceOf(PR, Zp), norm(sub(PR, Zp)), tf + 5 + s * 7, t, 0.6, 100 + i * 10 + s);
        });
        return;
      }
      const shots = [[12, 1, [0, 2, 4]], [22, -1, [1, 2, 3]], [32, 1, [0, 3, 4]]];
      const pose = { raiseR: 0.3, raiseL: 0.3, spreadL: 0.9 * smooth(0, 3, t) * (1 - smooth(4, 9, t)) };
      for (const [t0, side] of shots) { const k = smooth(t0 - 3, t0, t) * (1 - smooth(t0 + 3, t0 + 8, t)); if (side > 0) pose.raiseR = Math.max(pose.raiseR, 0.3 + 1.25 * k); else pose.raiseL = Math.max(pose.raiseL, 0.3 + 1.25 * k); }
      pose.raiseL = Math.max(pose.raiseL, 1.2 * smooth(0, 3, t) * (1 - smooth(4, 9, t)));
      K.figure(c, 'hero', P, 0, pose);
      sunBody(c, P, 0, pose, t, { lv: 10, fillR: 0.5 - (t > 12 ? 0.04 : 0) - (t > 32 ? 0.04 : 0), fillL: 0.5 - (t > 22 ? 0.04 : 0) });
      const hit = PRISM_FOES.map(() => []);
      for (const [t0, side, picks] of shots) {
        const from = palm(P, 0, { raiseR: 1.55, raiseL: 1.55 }, side);
        muzzle(c, from, sub(PR, from), t0, t);
        const tin = shotAt(c, from, sub(PR, [0.25, 0, 0]), t0, t, { strike: false });
        if (c.glow()) { const f = fade(t - tin, 8, 0.3, 7); bloom(c, PR, 1.2, f); burst(c, PR, null, 0.3, 1.4, 12, t, { alpha: f, phase: t0 }); }
        picks.forEach((f, j) => hit[f].push(shotAt(c, add(PR, mul(norm(sub(chest(PRISM_FOES[f]), PR)), 0.4)), faceOf(PR, PRISM_FOES[f]), tin, t, { seed: t0 + j, size: 0.85 })));
      }
      PRISM_FOES.forEach((z, i) => {
        const first = Math.min(...hit[i]);
        const p = zombie(c, z, yawTo(z, P), t, first, { push: 0.6 * hit[i].length, seed: i, armour: { helmet: i % 2 === 0 } });
        if (hit[i].length > 1 && c.glow()) for (const h of hit[i].slice(1)) c.glowAt(chest(p), 0.6, WHITE, 0.6 * fade(t - h, 6, 0.3, 5));
      });
    },
  });

  // ---------------------------------------------------------------- Flash step: the dodge, the afterimage and its counter
  scenes.push({
    id: 'flashstep', name: 'Flash step', kind: 'Movement: the dodge and its counter', length: 72,
    cam: { target: [0.6, 1, 2.8], yaw: 0.35, pitch: 0.42, dist: 12 },
    options: [{ key: 'v', label: 'Shows', start: 1, values: [['dodge', 'The dodge'], ['counter', 'With the counter']] }],
    about: 'A zombie lunges. She becomes light for an instant: a streak of white-gold runs from where she stood to up to 6 blocks along her way, and she steps out of it with a halo flashing at her feet. Where she stood, an afterimage of her hangs in gold light, and the blow passes through it. With the counter, the afterimage answers: its arm comes up and it fires one shot back into whoever struck it, then breaks into motes. Her first Sunshot after a flash step is a Quick Draw crit, with a second halo on the hit.',
    beats: [[0, 'A zombie lunges at her'], [6, 'She becomes light: a streak along her way'], [9, 'She steps out of it, a halo at her feet'], [10, 'The blow passes through her afterimage'], [12, 'The afterimage fires back (the counter)'], [15, 'and breaks into motes'], [20, 'Her Quick Draw: the first shot after a flash step crits']],
    build: ['The evasion window is the shared fighting-style engine\'s; the afterimage is a short-lived entity the counter hooks on', 'The streak is drawn along the swept path the server moved her through (SpeedService.swept)', 'The afterimage is the figure\'s own boxes drawn in light, so it holds her pose at the moment she left'],
    draw(c, t) {
      const P0 = [0, 0, 0], P1 = [-0.4, 0, 5.6], go = 6, out = 9, counter = this.opt.v === 'counter';
      const Z = [2.6, 0, 0], lunge = smooth(4, 9, t) * (1 - smooth(14, 22, t));
      const ready = { raiseR: 0.6, raiseL: 0.5, spreadR: 0.2, spreadL: 0.25, legR: 0.25, legL: -0.2, lean: 0.12 };
      if (t < go) K.figure(c, 'hero', P0, 0, ready);
      if (t < go) sunBody(c, P0, 0, ready, t, { lv: 10, fillR: 0.5, fillL: 0.5 });
      const qd = 20, yaw1 = yawTo(P1, Z), aim = smooth(out + 4, qd, t) * (1 - smooth(qd + 6, qd + 16, t));
      const pose1 = { raiseR: 0.3 + 1.25 * aim, raiseL: 0.3, lean: 0.1, legR: 0.3 * (1 - smooth(out, out + 6, t)) };
      if (t >= out) { K.figure(c, 'hero', P1, yaw1 * smooth(out, out + 6, t), pose1); sunBody(c, P1, yaw1 * smooth(out, out + 6, t), pose1, t, { lv: 10, fillR: 0.42 - (t > qd ? 0.04 : 0), fillL: 0.44 }); }
      if (c.glow()) {
        const s = fade(t - go, out - go + 4, 0.5, 4);
        if (s > 0) {
          const k = clamp((t - go) / (out - go), 0, 1);
          for (const y of [0.55, 1.15, 1.6]) {
            const pts = [], w = [], al = [];
            for (let i = 0; i <= 10; i++) { const f = i / 10 * k; pts.push(add(lerp(P0, P1, f), [0, y, 0])); w.push(0.32 * Math.sin(Math.PI * Math.min(1, i / 10)) + 0.05); al.push(s * (0.4 + 0.6 * i / 10)); }
            c.ribbonW(pts, w, GOLD, al.map(x => 0.6 * x)); c.ribbonW(pts, w.map(x => x * 0.35), WHITE, al);
          }
          for (let i = 1; i <= 3; i++) lightFigure(c, 'hero', lerp(P0, P1, k * i / 3), 0, ready, CORE, 0.12 * s * i);
        }
        const arr = t - out;
        if (arr >= 0 && arr < 20) { bloom(c, add(P1, [0, 1, 0]), 1.4, 1 - arr / 8); c.ring(add(P1, [0, 0.05, 0]), UP, 0.4 + arr * 0.16, 0.14, 0, TAU, GOLD, 0.8 * (1 - arr / 20)); burst(c, add(P1, [0, 0.05, 0]), UP, 0.3, 1.6, 12, t, { alpha: 1 - arr / 8 }); }
        const life = counter ? 15 : 30, ag = t - go;
        if (ag >= 0 && ag < life) {
          const fl = (counter ? 1 : 1 - ag / life) * (0.8 + 0.2 * Math.sin(t * 2.1)), cp = counter && t > 10.5 ? { ...ready, raiseR: 1.55 * smooth(10.5, 12, t) } : ready;
          lightFigure(c, 'hero', P0, 0, cp, GOLD, 0.42 * fl);
          bloom(c, add(P0, [0, 1.1, 0]), 0.9, 0.4 * fl);
        }
        if (t > 10 && t < 14) strike(c, add(P0, [0.25, 1.2, 0]), [1, 0, 0], 10, t, 0.8, 120);
        if (counter) motes(c, add(P0, [0, 1, 0]), 22, 15, t, 7, { speed: 0.12, life: 24 });
      }
      let zt = 1e9;
      if (counter) { const from = palm(P0, 0, { ...ready, raiseR: 1.55 }, 1); muzzle(c, from, [1, 0, 0], 12, t); zt = shotAt(c, from, faceOf(from, Z), 12, t, { seed: 33 }); }
      const qfrom = palm(P1, yaw1, { raiseR: 1.55, raiseL: 0.3, lean: 0.1 }, 1);
      muzzle(c, qfrom, sub(chest(Z), qfrom), qd, t);
      const qt = shotAt(c, qfrom, faceOf(qfrom, add(Z, [counter ? 1.6 : 0, 0, 0])), qd, t, { seed: 44, size: 1.2 });
      if (c.glow()) { const age = t - qt; if (age > 0 && age < 16) c.ring(faceOf(qfrom, add(Z, [counter ? 1.6 : 0, 0, 0])), norm(sub(qfrom, Z)), 0.5 + age * 0.14, 0.1, 0, TAU, WHITE, 0.9 * (1 - age / 16)); }
      zombie(c, Z, Math.PI, t, Math.min(zt, qt), { push: counter ? 1.6 : 1.2, lift: 0.3, seed: 2, pose: { raiseR: 1.5 + 0.7 * lunge, raiseL: 1.45 + 0.5 * lunge, lean: 0.4 * lunge, legR: 0.5 * lunge } });
    },
  });

  // ---------------------------------------------------------------- Sunflight: getting around (every Sunborn, Level 10)
  /**
   * The sun glow: the whole body lit. Gold laid thinly over the skin (the face and clothes still show) inside a smooth
   * gold aura that feathers to nothing. The gold is in the soft pass, or a blue sky turns it white; the glow pass only
   * adds its heart. k (0 to 1) is how lit the body is; stand (blocks) how far the aura stands off it, growing with Level.
   */
  function sunGlow(c, pos, yaw, pose, t, o = {}) {
    const k = o.k == null ? 1 : o.k, stand = o.stand || 0.12, breath = 0.92 + 0.08 * Math.sin(t * 0.17);
    if (k <= 0.003 || (!c.soft() && !c.glow())) return;
    const shell = (grow, col, a) => {
      K.figure({
        solid: () => true,
        boxM: (at, h, M) => {
          const p = [];
          for (let i = 0; i < 8; i++) p.push(add(at, mv(M, [(i & 1 ? 1 : -1) * (h[0] + grow), (i & 2 ? 1 : -1) * (h[1] + grow), (i & 4 ? 1 : -1) * (h[2] + grow)])));
          for (const f of BOX_FACES) c.quad(p[f[0]], p[f[1]], p[f[2]], p[f[3]], col, a, a, a, a);
        },
      }, 'hero', pos, yaw, pose);
    };
    // the aura: soft gold sheets along the body from past the feet to past the head, feathered to nothing at the edge
    const lean = pose.lean || 0, at = y => K.bodyPoint(pos, yaw, [0, y * PX, 0], lean), spine = [], fat = [], fade1 = [];
    for (let i = 0; i <= 12; i++) {
      const u = i / 12, y = -7 + 47 * u, dome = Math.sqrt(Math.max(0, 1 - (2 * u - 1) ** 2));
      const flow = 0.94 + 0.06 * Math.sin(t * 0.23 - u * 7);
      spine.push(at(y)); fat.push((0.5 + 1.5 * stand) * (0.35 + 0.65 * dome) * flow); fade1.push(dome * dome);
    }
    if (c.soft()) {
      c.ribbonW(spine, fat.map(x => x * 1.35), AMBER, fade1.map(x => 0.42 * k * breath * x));
      c.ribbonW(spine, fat, GOLD, fade1.map(x => 0.6 * k * breath * x));
      shell(0.012, GOLD, 0.3 * k);
      return;
    }
    shell(0.015, GOLD, 0.16 * k * breath);
    c.ribbonW(spine, fat.map(x => x * 1.1), AMBER, fade1.map(x => 0.3 * k * breath * x));
    c.ribbonW(spine, fat.map(x => x * 0.45), CORE, fade1.map(x => 0.25 * k * x));
  }
  /**
   * The beam behind a flyer: a wide shaft along the path really flown (path[0] is at the body, newest first), a white
   * core in a gold sheath in an amber haze, swells of light running back along it. power (0 to 1) is how fast they fly.
   */
  function sunBeam(c, path, t, o = {}) {
    const power = o.power == null ? 1 : o.power, a = (o.alpha == null ? 1 : o.alpha), n = path.length;
    if (n < 2 || a <= 0.003 || (!c.soft() && !c.glow())) return;
    const W = (o.width || 0.5) * (0.55 + 0.45 * power), k = path.map((_, i) => i / (n - 1));
    // full at the body, swelling just behind it, then thinning and cooling to nothing
    // (swells of light run back along it: halos across it turn to hairlines seen from the side)
    const w = k.map(x => W * (0.55 + 0.75 * smooth(0, 0.18, x)) * (1 - 0.62 * x) * (1 + 0.24 * power * Math.sin(x * 19 - t * 0.85))), al = k.map(x => a * (1 - x) ** 1.25);
    if (c.soft()) {
      c.ribbonW(path, w.map(x => x * 1.55), AMBER, al.map(x => 0.75 * x));
      c.ribbonW(path, w, GOLD, al.map(x => 0.95 * x));
    } else {
      c.ribbonW(path, w.map(x => x * 1.5), AMBER, al.map(x => 0.22 * x));
      c.ribbonW(path, w.map(x => x * 0.42), CORE, al.map((x, i) => 0.95 * x * (1 - smooth(0.4, 0.9, k[i]))));
    }
  }
  scenes.push({
    id: 'sunflight', name: 'Sunflight', kind: 'Getting around, every Sunborn: Level 10', length: 150, night: false,
    cam: { target: [1.4, 2.0, -0.6], yaw: -Math.PI / 2 - 0.35, pitch: 0.1, dist: 9.5 },
    options: [{ key: 'lv', label: 'Level', start: 0, values: [[10, '10'], [20, '20'], [30, '30']] }],
    about: 'Every Sunborn flies from Level 10. Double-tap Jump and the light in her veins spreads over her skin until her whole body is lit like the sun, and a beam of sunlight streams out behind her as she flies. Hovering, the glow breathes and the beam is a short soft tail under her feet; every core move works in the air, and here Sunshot fires down on the foes below. Forward and she lies along her path and the beam lengthens with her speed, following the way she really flew. It handles like the Flight power: the wheel sets the speed, she banks into turns and brakes to a hover. By day the sun pays for it. The glow grows with her: close over the skin at 10, a corona and a longer beam at 20, and at 30 the aureole turns behind her back with the beam streaming from its middle.',
    beats: [[0, 'She stands, the veins full'], [6, 'Double-tap Jump'], [8, 'The light spreads out of the veins over her whole body'], [24, 'She hovers, lit; every move works in the air'], [32, 'Sunshot fired down from the air'], [62, 'Forward: she lies along her path'], [66, 'The beam opens out behind her, longer with speed'], [104, 'She brakes; the beam shortens and cools'], [118, 'Landing puts the light back into the veins']],
    build: ['Sunflight is a flight state of its own on the Flight power\'s movement (wheel speeds, banking, braking to a hover), unlocked at Level 10 for every Sunborn', 'Each tick in flight drains Daylight and, under open sky by day, refills it at the same rate; run dry and it turns to a slow glide', 'The glow is a shell on the posed player model, so it fits every skin, armour and pose; the beam is drawn along the positions the flyer really passed through', 'It is light, not flame: the beam hurts nothing'],
    draw(c, t) {
      const lv = this.opt.lv || 10, stand = { 10: 0.1, 20: 0.24, 30: 0.34 }[lv], reach = { 10: 15, 20: 21, 30: 27 }[lv];
      const x0 = -3.8, hoverX = -3.2, flyEnd = 7.2, mixN = (a, b, k) => a + (b - a) * k;
      // where she is at tick u: up to a hover, then a banked, rising and falling run, then down
      const at = u => {
        const takeoff = smooth(7, 24, u), land = smooth(104, 118, u), k = clamp((u - 62) / 44, 0, 1), fk = k * k * (3 - 2 * k);
        const x = u < 62 ? mixN(x0, hoverX, takeoff) : mixN(hoverX, flyEnd, fk);
        const hoverY = 2.5 + 0.12 * Math.sin(u * 0.18) * (1 - fk);
        const y = u < 62 ? (u < 7 ? 0 : hoverY * easeOut(takeoff)) : mixN(hoverY + 0.7 * Math.sin(Math.PI * fk), 0, land);
        return [x, y, -2.2 * Math.sin(Math.PI * fk)];
      };
      const P = at(t), before = at(t - 0.6), after = at(t + 0.6), v = sub(after, before), sprint = smooth(62, 70, t) * (1 - smooth(98, 107, t));
      const yaw = sprint > 0.02 ? Math.atan2(v[2], v[0]) * sprint : 0, takeoff = smooth(7, 24, t), lit = smooth(7, 18, t) * (1 - smooth(116, 130, t));
      const aim = fade(t - 28, 30, 4, 6);
      const pose = {
        lean: 0.1 * takeoff + 1.2 * sprint, legR: 0.18 * takeoff * (1 - sprint) - 1.2 * sprint, legL: -0.22 * takeoff * (1 - sprint) - 1.28 * sprint,
        raiseR: 0.2 * takeoff + 1.0 * aim - 0.3 * sprint, raiseL: 0.15 * takeoff - 0.3 * sprint, spreadR: 0.16 * takeoff, spreadL: 0.28 * takeoff,
        roll: -0.35 * sprint * Math.cos(Math.PI * clamp((t - 62) / 44, 0, 1)),
      };
      K.figure(c, 'hero', P, yaw, pose);
      sun(c);
      sunBody(c, P, yaw, pose, t, { lv, fillR: 0.9, fillL: 0.9, zenith: lv >= 20 ? 0.6 : 0 });
      sunGlow(c, P, yaw, pose, t, { k: lit, stand, speed: sprint });
      if (lit > 0.01) {
        // the beam: from the small of the back (30: the aureole's middle) back along the way she came; at a hover, down
        const hipY = lv >= 30 ? 19 : 13, root = K.bodyPoint(P, yaw, [-1.5 * PX, hipY * PX, 0], pose.lean), fast = [], still = [];
        const off = sub(root, P), hang = 2.1 + 0.2 * Math.sin(t * 0.2);
        for (let i = 0; i <= 30; i++) {
          const k = i / 30, q = at(t - k * reach);
          fast.push(add(q, off));
          still.push(add(root, [-0.12 * k, -hang * k, 0]));
        }
        const path = fast.map((p, i) => lerp(still[i], p, smooth(0.05, 0.6, sprint)));
        sunBeam(c, path, t, { power: 0.3 + 0.7 * sprint, alpha: lit * (0.55 + 0.45 * sprint), width: { 10: 0.4, 20: 0.52, 30: 0.62 }[lv] });
        drink(c, add(P, [0, 1.2, 0]), t, 0.7 * lit, 3, 14);
      }
      // the take-off: a sunburst off the ground under her
      if (c.glow()) { const f = fade(t - 7, 14, 0.5, 12); if (f > 0) { burst(c, [x0, 0.06, 0], UP, 0.3, 1.9, 12, t, { alpha: f }); bloom(c, [x0, 0.3, 0], 1.2, f); } }
      // Sunshot from the air, down on the foes below
      const zs = [[0.6, 0, -1.2], [1.3, 0, 0.9]];
      zs.forEach((z, i) => {
        const tf = 32 + i * 9, from = palm(P, yaw, pose, 1);
        if (t >= tf - 3 && t < tf + 2) muzzle(c, from, sub(chest(z), from), tf, t);
        const hit = faceOf(from, z), t1 = t < tf ? 1e9 : shotAt(c, from, hit, tf, t, { speed: 1.6, seed: 20 + i });
        zombie(c, z, Math.PI * 0.95, t, t1, { push: 1.2, fall: true, over: 14, seed: i, heat: t > t1 ? 0.5 * (1 - smooth(t1 + 8, t1 + 40, t)) : 0 });
      });
      // the landing: a soft ring on the ground as the light goes back into the veins
      if (c.glow()) { const f = fade(t - 117, 16, 0.5, 14), g = at(118); if (f > 0) c.ring([g[0], 0.05, g[2]], UP, 0.5 + 1.2 * (t - 117) / 16, 0.22, 0, TAU, GOLD, 0.7 * f); }
    },
  });

  // ---------------------------------------------------------------- Zenith: the overcharge, and Sunspent
  scenes.push({
    id: 'zenith', name: 'Zenith', kind: 'Overcharge', length: 170, night: false,
    cam: { target: [2.4, 1.4, 0.4], yaw: -Math.PI / 2 + 0.5, pitch: 0.16, dist: 8.5 },
    about: 'In full sun with her veins full, the halo behind her head fills like a gauge. Full, she presses Sunshot and Flash together and starts Zenith: her whole body burns white-gold, an aureole of rays opens behind her and her beams are twice as wide, costing nothing. The risk: held too long, the stored light burns her from inside, the gold going rose and flickering as it hurts her. When it ends she is Sunspent: the veins go dark and ashen, the halo dims, and she sags while her eyes adjust. (Sketch time is shortened: Zenith holds 8 seconds before it starts to burn.)',
    beats: [[0, 'Full sun, full veins: the halo behind her head fills'], [40, 'Full: Sunshot and Flash together'], [42, 'Zenith: her whole body burns white-gold'], [52, 'A beam twice as wide, costing nothing'], [96, 'Held too long: the light burns her from inside'], [132, 'Sunspent: the veins go dark, the halo dims'], [150, 'She sags while her eyes adjust']],
    build: ['Zenith is the shared Overcharge state; the halo is its gauge, drawn from the synced value', 'Burning inside is damage from the power itself (a hazard type), never fire', 'Sunspent darkens Sunshot\'s and Burning Glass\'s ability cards for its length'],
    draw(c, t) {
      const P = [0, 0, 0], z0 = 40, end = 130, beam0 = 52, beam1 = 90;
      const zen = smooth(z0, z0 + 3, t) * (1 - smooth(end, end + 2, t)), spent = smooth(end, end + 4, t);
      const burn = smooth(96, 110, t) * (1 - smooth(end, end + 2, t));
      const flare = fade(t - z0, 12, 0.5, 10), beam = smooth(beam0 - 4, beam0, t) * (1 - smooth(beam1, beam1 + 8, t));
      const pose = { raiseR: 0.55 * (1 - zen) + 1.3 * flare + 1.5 * beam, raiseL: 0.55 * (1 - zen) + 1.3 * flare + 1.4 * beam, spreadR: 0.45 * (1 - zen) + 1.1 * flare - 0.45 * beam, spreadL: 0.45 * (1 - zen) + 1.1 * flare - 0.45 * beam, lean: 0.28 * spent * (1 - smooth(160, 170, t)) - 0.15 * flare, headPitch: 0.35 * spent - 0.2 * flare, hurt: burn * (0.5 + 0.5 * Math.sin(t * 1.1)) * 0.6 };
      K.figure(c, 'hero', P, 0, pose);
      sun(c, 1 - 0.3 * spent);
      drink(c, K.hand(P, 0, pose, 1), t, 1 - smooth(z0 - 6, z0, t), 1); drink(c, K.hand(P, 0, pose, -1), t, 1 - smooth(z0 - 6, z0, t), 2);
      if (spent > 0.5) sunBody(c, P, 0, pose, t, { lv: 20, fillR: 0.75, fillL: 0.75, grey: true });
      else sunBody(c, P, 0, pose, t, { lv: 20, fillR: 0.75, fillL: 0.75, zenith: zen > 0 ? 1 : smooth(0, z0, t), alpha: 1 - spent });
      if (c.glow() && spent > 0.3) { const H = K.bodyPoint(P, 0, [-5 * PX, 29 * PX, 0], pose.lean); c.ring(H, [1, 0, 0], 0.42, 0.05, 0, TAU, [0.35, 0.33, 0.3], 0.5 * spent); }
      if (zen > 0.01) {
        const col = burn > 0 ? mixc(CORE, ROSE, burn * (0.6 + 0.4 * Math.sin(t * 1.3))) : CORE;
        lightFigure(c, 'hero', P, 0, pose, col, 0.38 * zen * (0.85 + 0.15 * Math.sin(t * 0.9)));
        burst(c, K.bodyPoint(P, 0, [-4 * PX, 20 * PX, 0], pose.lean), [1, 0, 0], 0.45, 1.7, 20, t, { spin: 0.02, alpha: 0.8 * zen, short: 0.55, width: 0.4, col: burn > 0.3 ? mixc(GOLD, ROSE, burn) : GOLD });
        bloom(c, add(P, [0, 1.2, 0]), 2.2, 0.35 * zen);
      }
      if (c.glow() && flare > 0) { burst(c, add(P, [0, 1.3, 0]), null, 0.4, 3.4, 20, t, { alpha: flare }); c.glowAt(add(P, [0, 1.3, 0]), 5, WHITE, 0.7 * flare); }
      const from = add(lerp(palm(P, 0, pose, 1), palm(P, 0, pose, -1), 0.5), [0.3, 0, 0]);
      shaft(c, from, [12, 1.3, 0.2], 0.4, t, { alpha: smooth(beam0, beam0 + 2, t) * (1 - smooth(beam1, beam1 + 3, t)), reveal: smooth(beam0, beam0 + 2, t) });
      [[7.5, 0, -0.1], [10, 0, 0.5]].forEach((z, i) => {
        const tc = beam0 + 1 + i;
        zombie(c, z, Math.PI, t, tc, { push: 3, lift: 0.8, fall: true, over: 16, seed: i, heat: t > tc ? 0.45 * (1 - smooth(tc + 10, tc + 50, t)) : 0, armour: { helmet: true, chest: i === 1 } });
        strike(c, [z[0] - 0.3, 1.3, z[2]], [-1, 0, 0], tc, t, 1.8, 130 + i);
      });
      if (c.glow() && spent > 0) motes(c, add(P, [0, 1.6, 0]), 14, end, t, 9, { speed: 0.05, life: 30 });
    },
  });

  // ---------------------------------------------------------------- Second Dawn: drink every light, give it back
  const DAWN_FOES = [[4.6, 0.25], [5.2, -0.5], [4.2, 0.9], [5.8, 2.6], [4.8, -2.2], [7.4, 0.06], [9.2, -0.1]];
  scenes.push({
    id: 'seconddawn', name: 'Second Dawn', kind: 'Signature, Level 10', length: 150,
    cam: { target: [0.6, 2.4, 0], yaw: -Math.PI / 2 + 0.45, pitch: 0.28, dist: 19 },
    options: [{ key: 'v', label: 'Release', start: 0, values: [['pillar', 'A pillar to the sky'], ['beam', 'One huge beam']] }],
    about: 'Hold: she opens her arms low and drinks every light around her. The torches dim to embers and their light streams into her in bands of white-gold, rings of light draw in across the ground toward her, and the ground darkens round her as she grows brighter, her veins brimming. (What is aimed at her, beams, fire and lightning, is drunk too.) Release: she sends it all back at once, either straight up as a pillar of light into the sky that blinds everything near and throws it back, or forward as one huge beam that tears through every foe in its line. Afterwards the torches flare back up. At the turning, this is how Sunborn drinks the flare that breaks through Aurora\'s dome.',
    beats: [[0, 'She opens her arms low'], [8, 'Every light streams into her; the torches dim'], [20, 'Rings of light draw in; the ground darkens round her'], [60, 'Brimming: her veins overflow'], [72, 'Released: a pillar of light into the sky'], [74, 'Everything near is blinded and thrown back'], [96, 'The torches flare back up']],
    beatsBeam: [[0, 'She opens her arms low'], [8, 'Every light streams into her; the torches dim'], [60, 'Brimming'], [72, 'Released forward: one huge beam'], [74, 'It tears through every foe in its line'], [96, 'The torches flare back up']],
    beatsFor(opt) { return opt.v === 'beam' ? this.beatsBeam : this.beats; },
    build: ['Drinking reads the light level of blocks round her and dims real light sources for its length (put back exactly afterwards)', 'Incoming beams, fire and lightning are cancelled and counted as stored light', 'The pillar is the turning\'s set piece: under Magnetosphere it rises into the dome'],
    draw(c, t) {
      const P = [0, 0, 0], rel = 72, beam = this.opt.v === 'beam';
      const take = smooth(8, 60, t) * (1 - smooth(rel, rel + 4, t)), after = smooth(rel + 16, rel + 30, t);
      const lit = 1 - 0.92 * smooth(8, 50, t) + 1.3 * smooth(rel, rel + 3, t) * (1 - smooth(rel + 6, rel + 30, t)) + 0.92 * after;
      const open = smooth(0, 6, t) * (1 - smooth(rel - 2, rel, t)), thrust = smooth(rel - 2, rel, t) * (1 - smooth(rel + 30, rel + 44, t));
      const pose = beam
        ? { raiseR: 0.6 * open + 1.52 * thrust, raiseL: 0.6 * open + 1.52 * thrust, spreadR: 0.8 * open - 0.25 * thrust, spreadL: 0.8 * open - 0.25 * thrust, lean: 0.12 * open + 0.15 * thrust }
        : { raiseR: 0.6 * open + 3.0 * thrust, raiseL: 0.6 * open + 3.0 * thrust, spreadR: 0.8 * open + 0.2 * thrust, spreadL: 0.8 * open + 0.2 * thrust, lean: 0.12 * open - 0.1 * thrust, headPitch: -0.4 * thrust };
      K.figure(c, 'hero', P, 0, pose);
      sunBody(c, P, 0, pose, t, { lv: 10, fillR: 0.3 + 0.2 * smooth(8, 50, t) + 0.12 * take - 0.25 * smooth(rel, rel + 3, t), fillL: 0.3 + 0.2 * smooth(8, 50, t) + 0.12 * take - 0.25 * smooth(rel, rel + 3, t) });
      const torches = [];
      for (let i = 0; i < 9; i++) torches.push(flat(6.5 + 2 * hash(5, i), i / 9 * TAU + 0.3));
      torches.forEach((p, i) => torch(c, p, Math.max(0.08, lit), t, i));
      if (c.soft()) c.disc([0, 0.03, 0], UP, 9.5, [0.01, 0.01, 0.02], 0.6 * smooth(10, 50, t) * (1 - after), 0);
      if (c.glow()) {
        const heart = [0.15, 1.2, 0];
        bloom(c, heart, 0.5 + 1.4 * take, 0.4 + 0.6 * take);
        lightFigure(c, 'hero', P, 0, pose, CORE, 0.28 * take);
        torches.forEach((p, i) => {
          const a = take * (0.6 + 0.4 * Math.sin(t * 0.2 + i));
          if (a <= 0.01) return;
          const src = add(p, [0, 0.7, 0]), ctl = add(lerp(src, heart, 0.5), [0, 2.2, 0]), pts = [], w = [], al = [];
          for (let s = 0; s <= 14; s++) { const k = s / 14; pts.push(bez(src, ctl, heart, k)); w.push(0.14 + 0.46 * Math.sin(Math.PI * k)); al.push(a * (0.25 + 0.5 * (0.5 + 0.5 * Math.sin(k * 14 - t * 0.6)))); }
          c.ribbonW(pts, w, GOLD, al.map(x => 0.55 * x)); c.ribbonW(pts, w.map(x => 0.3 * x), WHITE, al);
        });
        for (let k = 0; k < 4; k++) { const f = (((k / 4 + t * 0.022) % 1) + 1) % 1, R = 9.5 * (1 - f) + 0.4; c.ring([0, 0.06, 0], UP, R, 0.35, 0, TAU, GOLD, take * 0.55 * Math.sin(Math.PI * f)); }
      }
      if (beam) {
        const on1 = smooth(rel, rel + 2, t) * (1 - smooth(rel + 22, rel + 30, t));
        const from = add(lerp(palm(P, 0, pose, 1), palm(P, 0, pose, -1), 0.5), [0.3, 0, 0]);
        shaft(c, from, [34, 1.3, 0], 0.85, t, { alpha: on1, reveal: smooth(rel, rel + 3, t), slide: 1.2 });
      } else {
        column(c, [0, 0, 0], 1.3, 46, t, { up: true, reach: smooth(rel, rel + 6, t), alpha: 1 - smooth(rel + 22, rel + 40, t) });
        if (c.glow()) { const f = fade(t - rel, 26, 0.5, 20); burst(c, [0, 0.06, 0], UP, 1.4, 4 + 6 * easeOut((t - rel) / 10), 24, t, { alpha: f, spin: 0.01 }); c.glowAt([0, 2, 0], 9, WHITE, 0.6 * fade(t - rel, 12, 0.5, 10)); }
      }
      DAWN_FOES.forEach(([r, a], i) => {
        const z = flat(r - 0.025 * Math.min(t, rel), a), inLine = beam && Math.abs(z[2]) < 1.3;
        if (beam && !inLine) { blinded(c, 'zombie', z, a + Math.PI, t, rel + 2, i); return; }
        const tc = rel + 1 + (beam ? z[0] * 0.05 : 0.3);
        zombie(c, z, a + Math.PI, t, tc, { push: beam ? 3.2 : 2, lift: beam ? 0.9 : 0.6, fall: true, over: 14, seed: i, heat: t > tc ? 0.4 * (1 - smooth(tc + 10, tc + 50, t)) : 0 });
        strike(c, faceOf([0, 1.3, 0], z), norm(sub([0, 1.3, 0], chest(z))), tc, t, beam ? 1.8 : 1.1, 140 + i);
      });
    },
  });

  // ---------------------------------------------------------------- Sunburst: the sun opens behind her and every lens fires
  const BURST_FOES = [[8, -0.7], [9.5, 0.15], [7.5, 0.95], [10, 1.7], [8, 2.5], [9, 3.4], [7.5, 4.3], [10, 5.2]];
  scenes.push({
    id: 'sunburst', name: 'Sunburst', kind: 'Signature, Level 25', length: 130,
    cam: { target: [1.5, 1.6, 1], yaw: -Math.PI / 2 + 0.7, pitch: 0.55, dist: 20 },
    about: 'The sun\'s disc opens behind her, an aureole of rays turning round it, and a ring of lenses unfolds from it, flying out on arcs to hang round her, one turned toward every foe she can see. Under each foe a ring of light tightens over two seconds: that is the warning, and a foe that walks out of its ring is spared. Each lens gathers to a white focus as its ring closes, then every lens fires at once: eight beams, eight strikes. Then the lenses fold back into the disc and it closes.',
    beats: [[0, 'The sun\'s disc opens behind her'], [12, 'A ring of lenses unfolds from it, one for every foe'], [28, 'A ring of light tightens under each foe (the warning)'], [50, 'Each lens gathers to a white focus'], [72, 'Every lens fires at once'], [74, 'Eight strikes'], [92, 'The lenses fold back; the disc closes']],
    build: ['Targets are fixed when the rings appear (every foe in sight, up to eight); each ring follows its foe and the strike lands where the ring is', 'Each lens is an anchor point the server and the drawing share (SunbornGeometry.sunburst)', 'A foe that leaves its ring before it closes is spared: the ring stays where it was'],
    draw(c, t) {
      const P = [0, 0, 0], fire = 72, back = 92;
      const open = smooth(0, 12, t) * (1 - smooth(back + 12, back + 26, t));
      const pose = { raiseR: 0.5 + 0.4 * open, raiseL: 0.5 + 0.4 * open, spreadR: 1.2 * open, spreadL: 1.2 * open, headPitch: -0.15 * open };
      K.figure(c, 'hero', P, 0, pose);
      sunBody(c, P, 0, pose, t, { lv: 20, fillR: 0.75 - 0.2 * smooth(fire, fire + 2, t), fillL: 0.75 - 0.2 * smooth(fire, fire + 2, t), zenith: 0.6 });
      const D = K.bodyPoint(P, 0, [-10 * PX, 22 * PX, 0]), ax = [1, 0, 0];
      if (c.glow() && open > 0.01) {
        c.disc(D, ax, 1.35 * open, GOLD, 0.35 * open, 0.12 * open);
        c.ring(D, ax, 1.35 * open, 0.12, 0, TAU, CORE, 0.8 * open);
        burst(c, D, ax, 1.4 * open, 2.9 * open, 24, t, { spin: 0.01, alpha: 0.8 * open, short: 0.55, width: 0.4 });
        bloom(c, D, 1.6, 0.4 * open);
      }
      BURST_FOES.forEach(([r, a], i) => {
        const z = flat(r - 0.03 * Math.min(t, fire), a), slot = flat(2.7, a, 2.6);
        const fly = easeOut(clamp((t - 12 - i * 1.2) / 12, 0, 1)), home = smooth(back + i * 0.8, back + 10 + i * 0.8, t);
        const k = fly * (1 - home), Lp = bez(D, add(lerp(D, slot, 0.5), [0, 2.2, 0]), slot, k);
        const toFoe = norm(sub(chest(z), Lp)), lax = norm(lerp(ax, toFoe, k));
        const charge = smooth(30, fire, t) * (1 - smooth(fire, fire + 2, t));
        if (k > 0.01) lens(c, Lp, lax, 0.7 * Math.max(0.3, k) * (1 - home * 0.7), t, { charge, focal: 0.9, alpha: Math.min(1, k * 2) });
        focalRing(c, z, 1.6, smooth(28, fire, t), t, smooth(26, 30, t) * (1 - smooth(fire, fire + 3, t)));
        shaft(c, add(Lp, mul(toFoe, 0.7)), faceOf(Lp, z), 0.3, t, { alpha: 1 - smooth(fire + 6, fire + 16, t), reveal: smooth(fire, fire + 2, t) });
        zombie(c, z, yawTo(z, P), t, fire + 2, { push: 1.8, lift: 0.5, fall: true, over: 12, seed: i, heat: t > fire ? 0.4 * (1 - smooth(fire + 10, fire + 50, t)) : 0, armour: { helmet: i % 3 === 0 } });
        strike(c, faceOf(Lp, z), mul(toFoe, -1), fire + 2, t, 1.2, 160 + i);
      });
    },
  });

  window.SKETCHES = { power: 'Sunborn', scenes };
}
