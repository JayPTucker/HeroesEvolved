// Worldwalking's effect sketches (docs/worldwalking.md). Everything Worldwalking draws follows five rules, so it reads
// as one power:
//  1. No thin lines: shards are wedges of steel; a seam is an eye-shaped opening with a bright rim, never a line in the
//     air; a crack is a pane of broken glass, not a scratch.
//  2. The plan, then the cut: a seam first shows as a soft silver glow where it will open, then a shard flies from the
//     body and cuts it open, and stays in it, pinning it, until it closes and the shard flies home.
//  3. Areas are telegraphed by seams on the ground, lying flat and opening where the move will land.
//  4. What a cut strikes answers: a silver flash, a pane of broken glass on the struck face that falls away, and a
//     violet glint.
//  5. Through every seam, the other world's light: the old world at this same place, its warm sky over its own land,
//     whatever time it is here.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX } = K;

  // ---------------------------------------------------------------- palette (one per power)
  // Blade silver, the violet of cracked time at every edge, and the old world's own light through every seam.
  const STEEL = [0.84, 0.88, 0.95], STEEL_D = [0.5, 0.55, 0.65], WHITE = [0.96, 0.98, 1], PALE = [0.8, 0.85, 1];
  const VIOLET = [0.66, 0.42, 1], VIOLET_D = [0.4, 0.2, 0.75];
  const OLD_TOP = [0.98, 0.66, 0.46], OLD_HAZE = [1, 0.9, 0.72], OLD_FAR = [0.62, 0.66, 0.52], OLD_LAND = [0.33, 0.48, 0.26], OLD_SUN = [1, 0.86, 0.55];
  const GRASS = rgb(0x5f9a40), DIRT = rgb(0x7a573a), STONE = rgb(0x7d7d80);
  /** What a seam shows: its sky, the haze at its horizon, its far land, its ground, its sun. The old world, and two places a Worldcut opens on. */
  const OLD_V = { top: OLD_TOP, haze: OLD_HAZE, far: OLD_FAR, land: OLD_LAND, sun: OLD_SUN };
  const PEAKS_V = { top: [0.5, 0.66, 0.95], haze: [0.88, 0.92, 1], far: [0.6, 0.66, 0.8], land: [0.9, 0.93, 0.98], sun: [1, 0.96, 0.86] };
  const NETHER_V = { top: [0.3, 0.05, 0.05], haze: [0.95, 0.42, 0.16], far: [0.5, 0.14, 0.1], land: [0.36, 0.09, 0.09], sun: [1, 0.55, 0.2] };
  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const chest = (p, y = 1.25) => [p[0], p[1] + y, p[2]];
  const bez = (p0, p1, p2, k) => add(add(mul(p0, (1 - k) * (1 - k)), mul(p1, 2 * k * (1 - k))), mul(p2, k * k));
  const arc = (a, b, lift) => k => bez(a, add(lerp(a, b, 0.5), [0, lift, 0]), b, k);
  const mixN = (a, b, k) => a + (b - a) * k;
  const camAxis = (c, at) => norm(sub(c.camera(), at));
  /** p turned by ang about the line through o along axis. */
  function rotAbout(p, o, axis, ang) {
    const k = norm(axis), v = sub(p, o), cs = Math.cos(ang), sn = Math.sin(ang);
    return add(o, add(add(mul(v, cs), mul(cross(k, v), sn)), mul(k, dot(k, v) * (1 - cs))));
  }
  /** A quad with a colour and an alpha at each corner. */
  function vq(c, p, col, al) {
    c.v(p[0], col[0], al[0]); c.v(p[1], col[1], al[1]); c.v(p[2], col[2], al[2]);
    c.v(p[0], col[0], al[0]); c.v(p[2], col[2], al[2]); c.v(p[3], col[3], al[3]);
  }
  /** Stutters: how long the world near the bearer has stood still by t, whether it stands still now, and how much it shows. */
  const frozenBy = (t, wins) => wins.reduce((s, [a, b]) => s + clamp(t - a, 0, b - a), 0);
  const winK = (t, wins) => wins.reduce((m, [a, b]) => Math.max(m, smooth(a, a + 1.5, t) * (1 - smooth(b, b + 4, t))), 0);
  /** A clock that stops at stop and starts again at go (a hit that hangs in stopped time). */
  const held = (t, stop, go) => t < stop ? t : t < go ? stop : stop + (t - go);

  // ---------------------------------------------------------------- Worldwalking's own shapes
  /**
   * A seam (rule 1 and 5): an eye-shaped cut in the air along u, L long, open from 0 to 1. Inside it the old world at
   * this place, drawn in the soft pass so it reads by day: its warm sky above a horizon and its own land below. A
   * bright rim (white core, violet haze) and bright points at its tips in the glow pass. It turns its face to the
   * camera round its own long axis, unless o.n gives the face (a seam lying on the ground).
   */
  function seam(c, at, u, L, open, t, o = {}) {
    if (c.solid() || open <= 0.003 || L <= 0.02) return;
    const a = o.alpha == null ? 1 : o.alpha, V = o.vista || OLD_V;
    if (a <= 0.003) return;
    u = norm(u);
    let n = o.n ? norm(o.n) : null;
    if (!n) { const w = sub(c.camera(), at); n = sub(w, mul(u, dot(w, u))); n = len(n) < 1e-4 ? basis(u)[0] : norm(n); }
    const v = norm(cross(n, u)), seed = o.seed || 1, S = 22, R = 6, W = open * (o.width || Math.min(L * 0.2, o.maxW || 0.9));
    const P = [];
    for (let i = 0; i <= S; i++) {
      const s = -1 + 2 * i / S, h = i === 0 || i === S ? 0 : W * Math.pow(1 - s * s, 0.7) * (1 + 0.2 * (hash(seed, i) - 0.5)), row = [];
      for (let j = 0; j <= R; j++) row.push(add(at, add(mul(u, s * L / 2), mul(v, (-1 + 2 * j / R) * h))));
      P.push(row);
    }
    const ext = Math.max(0.3, Math.abs(u[1]) * L / 2 + Math.abs(v[1]) * W), flatView = Math.abs(n[1]) > 0.7;
    if (c.soft()) {
      const H = at[1] - 0.25 * ext;
      const col = (p, s, r) => flatView ? mixc(V.haze, V.top, clamp(Math.abs(r) * 0.7 + Math.abs(s) * 0.4, 0, 1))
        : p[1] >= H ? mixc(V.haze, V.top, smooth(0, 0.8 * ext, p[1] - H)) : mixc(V.far, V.land, smooth(0, 0.25 * ext, H - p[1]));
      const al = r => a * (0.5 + 0.45 * Math.min(1, open * 1.5)) * (1 - 0.3 * r ** 4);
      for (let i = 0; i < S; i++) for (let j = 0; j < R; j++) {
        const s0 = -1 + 2 * i / S, s1 = -1 + 2 * (i + 1) / S, r0 = -1 + 2 * j / R, r1 = -1 + 2 * (j + 1) / R;
        const q = [P[i][j], P[i + 1][j], P[i + 1][j + 1], P[i][j + 1]];
        vq(c, q, [col(q[0], s0, r0), col(q[1], s1, r0), col(q[2], s1, r1), col(q[3], s0, r1)], [al(r0), al(r0), al(r1), al(r1)]);
      }
      // the rim in colour, so its violet reads by day (the glow pass adds its light on top)
      const pr = P.map((_, i) => Math.sin(Math.PI * i / S) ** 0.5);
      for (const edge of [P.map(r => r[R]), P.map(r => r[0])]) c.ribbonW(edge, pr.map(p => 0.02 + 0.025 * p), VIOLET_D, pr.map(p => a * (0.45 + 0.45 * p)));
      return;
    }
    const flick = (0.85 + 0.15 * Math.sin(t * 0.37 + seed * 1.7)) * (1 + (o.pulse || 0));
    const prof = P.map((_, i) => Math.sin(Math.PI * i / S) ** 0.5);
    const hz = prof.map(p => (0.05 + 0.07 * open) * (0.5 + 0.5 * p)), cr = prof.map(p => 0.012 + 0.012 * p);
    const ah = prof.map(p => Math.min(1, a * 0.75 * flick * (0.4 + 0.6 * p))), ac = prof.map(p => Math.min(1, a * flick * (0.5 + 0.5 * p)));
    for (const edge of [P.map(r => r[R]), P.map(r => r[0])]) { c.ribbonW(edge, hz, VIOLET, ah); c.ribbonW(edge, cr, WHITE, ac); }
    for (const e of [P[0][0], P[S][0]]) { c.glowAt(e, 0.2, VIOLET, 0.8 * a); c.glowAt(e, 0.08, WHITE, a); }
    c.glowAt(at, 0.6 * Math.max(ext, L / 2), V.haze, 0.08 * a * open);
    if (!flatView && open > 0.3) {
      const sp = add(at, add(mul(u, dot(UP, u) * 0.3 * L / 2), mul(v, dot(UP, v) * 0.5 * W)));
      c.glowAt(sp, 0.05 + 0.18 * Math.min(W, L / 2), V.sun, 0.6 * a * open);
    }
  }
  /** Rule 2's plan: a soft silver glow where a seam will open, growing along it. */
  function seamPlan(c, at, u, L, k, t) {
    if (!c.glow() || k <= 0.003) return;
    u = norm(u);
    const pts = [], w = [], al = [];
    for (let i = 0; i <= 10; i++) {
      const s = -1 + 2 * i / 10, p = Math.sin(Math.PI * i / 10);
      pts.push(add(at, mul(u, s * L / 2 * (0.4 + 0.6 * k)))); w.push(0.13 * p + 0.02); al.push(0.4 * k * p);
    }
    c.ribbonW(pts, w, PALE, al);
    c.glowAt(at, 0.35 + 0.3 * k, PALE, 0.22 * k * (0.8 + 0.2 * Math.sin(t * 0.6)));
  }
  /**
   * Rule 4: a pane of broken glass on a struck face (across n, size wide) that holds for two ticks, then falls away
   * in pieces that turn as they fall, with a silver flash and a violet glint.
   */
  function shatter(c, at, n, size, t0, t, seed = 1, o = {}) {
    const age = t - t0, life = o.life || 22;
    if (c.solid() || age < 0 || age > life) return;
    const b = basis(n), nn = norm(n), k = o.pieces || 7, a = o.alpha == null ? 1 : o.alpha;
    const ctr = on(at, b, hash(seed, 99) * TAU, size * 0.12), brk = Math.max(0, age - 2), fa = a * (1 - smooth(life * 0.45, life, age));
    const ang = i => (i + 0.6 * (hash(seed, i) - 0.5)) / k * TAU, rad = i => size * (0.7 + 0.5 * hash(seed, i + 20));
    for (let i = 0; i < k; i++) {
      const j = (i + 1) % k, p1 = on(at, b, ang(i), rad(i)), p2 = on(at, b, ang(j), rad(j));
      const cen = mul(add(add(ctr, p1), p2), 1 / 3);
      const out = norm(add(sub(cen, at), mul(nn, size * (0.6 + hash(seed, i + 40)))));
      const off = add(mul(out, (0.05 + 0.07 * hash(seed, i + 60)) * brk), [0, -0.005 * brk * brk, 0]);
      const ax = norm([hash(seed, i + 70) - 0.5, hash(seed, i + 80) - 0.5, hash(seed, i + 90) - 0.5]), spin = brk * 0.22 * (0.5 + hash(seed, i + 95));
      const q = p => add(rotAbout(p, cen, ax, spin), off);
      if (c.soft()) c.tri(q(ctr), q(p1), q(p2), PALE, 0.5 * fa, 0.32 * fa, 0.32 * fa);
      else {
        c.tri(q(ctr), q(p1), q(p2), PALE, 0.14 * fa, 0.05 * fa, 0.05 * fa);
        c.glowAt(q(cen), 0.06 + 0.1 * size, WHITE, 0.6 * fa * (0.6 + 0.4 * Math.sin(t * 0.9 + i * 2.1)));
      }
    }
    if (c.glow() && o.flash !== false) {
      c.glowAt(at, size * 2.2 * (1 + age * 0.04), WHITE, 0.9 * a * (1 - age / 7));
      c.glowAt(at, size * 1.1, VIOLET, 0.75 * a * (1 - age / 14));
    }
  }
  /** A seam closing: a flash where it was and the small panes of its edges falling. */
  function snap(c, at, L, t0, t, seed = 1) {
    const age = t - t0;
    if (c.solid() || age < 0 || age > 24) return;
    if (c.glow()) { c.glowAt(at, (0.5 + 0.35 * L) * (1 + age * 0.05), WHITE, 0.9 * (1 - age / 6)); c.glowAt(at, 0.3 + 0.3 * L, VIOLET, 0.7 * (1 - age / 12)); }
    shatter(c, at, camAxis(c, at), 0.16 + 0.08 * L, t0, t, seed, { pieces: 6, life: 20, flash: false });
  }
  /** A sliver of Hiro's blade: a flat kite of steel from base to tip, w wide, lit by the sun, violet at its edges. */
  function sliver(c, base, tip, w, across, a = 1) {
    const d = sub(tip, base), L = len(d);
    if (L < 1e-3 || a <= 0.003) return;
    const f = norm(d);
    let x = across ? sub(across, mul(f, dot(across, f))) : basis(f)[0];
    x = len(x) < 1e-4 ? basis(f)[0] : norm(x);
    const nr = cross(f, x), th = 0.014, m = add(base, mul(d, 0.34)), s1 = add(m, mul(x, w)), s2 = sub(m, mul(x, w));
    if (c.solid()) {
      const F = p => add(p, mul(nr, th)), B = p => sub(p, mul(nr, th));
      c.litFace(F(base), F(s1), F(tip), F(s2), STEEL, 1); c.litFace(B(base), B(s2), B(tip), B(s1), STEEL, 1);
      c.litFace(F(s1), B(s1), B(tip), F(tip), STEEL_D, 1); c.litFace(B(s2), F(s2), F(tip), B(tip), STEEL_D, 1);
      return;
    }
    if (c.glow()) {
      c.glowAt(lerp(base, tip, 0.45), 0.09 + 0.25 * L, VIOLET, 0.32 * a);
      c.glowAt(tip, 0.07, WHITE, 0.6 * a);
      c.tri(s1, tip, s2, PALE, 0.12 * a, 0.3 * a, 0.12 * a);
    }
  }
  /** A shard in flight along path (a function of k from 0 to 1), now at k: the sliver and a violet tail behind it. */
  function flyShard(c, path, k, t, s = 1) {
    if (k <= 0 || k >= 1) return;
    const p = path(k), f = norm(sub(p, path(Math.max(0, k - 0.03))));
    sliver(c, sub(p, mul(f, 0.15 * s)), add(p, mul(f, 0.15 * s)), 0.038 * s);
    if (!c.glow()) return;
    const pts = [], w = [], wc = [], al = [];
    for (let i = 0; i <= 8; i++) { pts.push(path(Math.max(0, k - 0.3 * (1 - i / 8)))); w.push(0.11 * s * i / 8); wc.push(0.035 * s * i / 8); al.push(i / 8); }
    c.ribbonW(pts, w, VIOLET, al.map(x => 0.6 * x)); c.ribbonW(pts, wc, WHITE, al);
    c.glowAt(p, 0.28 * s, VIOLET, 0.5);
  }
  /**
   * A stutter: broken-glass panes hanging in a ring round at, catching the light, while the world there stands still
   * (k: 0 to 1, how much it shows). Panes turn their faces out, with a sheen sliding over each.
   */
  function stutterRing(c, at, r, k, t, seed = 3, n = 14, h = 2.6) {
    if (c.solid() || k <= 0.003) return;
    for (let i = 0; i < n; i++) {
      const ang = (i + 0.7 * hash(seed, i)) / n * TAU, rr = r * (0.8 + 0.4 * hash(seed, i + 9)), y = 0.25 + h * hash(seed, i + 19);
      const ctr = [at[0] + Math.cos(ang) * rr, at[1] + y, at[2] + Math.sin(ang) * rr];
      const nrm = norm([Math.cos(ang) + 0.5 * (hash(seed, i + 29) - 0.5), 0.4 * (hash(seed, i + 39) - 0.5), Math.sin(ang)]);
      const b = basis(nrm), s = (0.28 + 0.32 * hash(seed, i + 49)) * (0.4 + 0.6 * k), tilt = hash(seed, i + 59) * TAU;
      const pts = [0, 1, 2, 3, 4].map(j => on(ctr, b, tilt + (j + 0.5 * (hash(seed, i * 7 + j) - 0.5)) / 5 * TAU, s * (0.6 + 0.6 * hash(seed, i * 11 + j))));
      for (let j = 0; j < 5; j++) {
        if (c.soft()) c.tri(ctr, pts[j], pts[(j + 1) % 5], PALE, 0.34 * k, 0.22 * k, 0.22 * k);
        else c.tri(ctr, pts[j], pts[(j + 1) % 5], PALE, 0.1 * k, 0.04 * k, 0.04 * k);
      }
      if (c.glow()) {
        const sw = (((t * 0.06 + hash(seed, i + 69)) % 1) + 1) % 1;
        c.glowAt(lerp(pts[0], pts[2], sw), 0.22 * s + 0.05, WHITE, 0.6 * k * Math.sin(Math.PI * sw));
        c.glowAt(pts[3], 0.08, VIOLET, 0.5 * k);
      }
    }
  }

  // ---------------------------------------------------------------- figures: the old world through a body, and glass
  const BOX_FACES = [[0, 2, 3, 1], [4, 5, 7, 6], [0, 1, 5, 4], [2, 6, 7, 3], [0, 4, 6, 2], [1, 3, 7, 5]];
  /** A figure's boxes, grown a little, drawn in this pass with a colour at each corner (col: a colour, or one of the point). */
  function overlay(c, kind, pos, yaw, pose, a, col, grow = 1.06) {
    if (c.solid() || a <= 0.003) return;
    const cf = typeof col === 'function' ? col : () => col;
    K.figure({
      solid: () => true,
      boxM: (at, h, M) => {
        const k = [];
        for (let i = 0; i < 8; i++) k.push(add(at, mv(M, [(i & 1 ? 1 : -1) * h[0] * grow, (i & 2 ? 1 : -1) * h[1] * grow, (i & 4 ? 1 : -1) * h[2] * grow])));
        for (const f of BOX_FACES) { const q = f.map(i => k[i]); vq(c, q, q.map(cf), [a, a, a, a]); }
      },
    }, kind, pos, yaw, pose);
  }
  /** The old world's light up a body, feet to head: its land, its haze, its warm sky. */
  const oldLight = base => p => { const y = (p[1] - base) / 1.9; return y < 0.45 ? mixc(OLD_LAND, OLD_HAZE, clamp(y / 0.45, 0, 1)) : mixc(OLD_HAZE, OLD_TOP, clamp((y - 0.45) / 0.55, 0, 1)); };
  /** Stepped aside: half out of the world, the body shows the old world through it, with a violet rim. */
  function ghost(c, kind, pos, yaw, pose, a) {
    if (c.soft()) overlay(c, kind, pos, yaw, pose, 0.55 * a, oldLight(pos[1]), 1.0);
    if (c.glow()) { overlay(c, kind, pos, yaw, pose, 0.12 * a, VIOLET, 1.12); c.glowAt(chest(pos, 1.1), 1.1, VIOLET, 0.18 * a); }
  }
  /** Held in a stutter: a sheen of glass over the body. */
  function glassed(c, kind, pos, yaw, pose, a) {
    if (c.soft()) overlay(c, kind, pos, yaw, pose, 0.16 * a, PALE, 1.1);
    if (c.glow()) { overlay(c, kind, pos, yaw, pose, 0.16 * a, PALE, 1.12); c.glowAt(chest(pos, 1.5), 0.25, WHITE, 0.6 * a * (0.6 + 0.4 * Math.sin(c.time() * 0.5))); }
  }
  /** The other self: the same body with the old world's light on it. */
  function otherLight(c, kind, pos, yaw, pose, a = 1) {
    if (c.soft()) overlay(c, kind, pos, yaw, pose, 0.28 * a, oldLight(pos[1]), 1.04);
    if (c.glow()) overlay(c, kind, pos, yaw, pose, 0.08 * a, OLD_HAZE, 1.1);
  }

  // ---------------------------------------------------------------- the body: shards under the skin
  /** A point in an arm's own space (it hangs down -y from the shoulder; +x is its front, +z its outer side on the right). */
  function armPt(pos, yaw, pose, side, local) {
    const W = rotY(-yaw), hip = [0, 12 * PX, 0], L = mm(W, rotZ(-(pose.lean || 0)));
    const raise = side > 0 ? (pose.raiseR || 0) : (pose.raiseL || 0), spread = side > 0 ? (pose.spreadR || 0) : (pose.spreadL || 0);
    const M = mm(rotX(-side * spread), rotZ(raise)), pivot = [0, 22 * PX, side * 6 * PX];
    return add(pos, add(mv(W, hip), mv(L, sub(add(pivot, mv(M, local)), hip))));
  }
  // Where the shards sit, in pixels: [part, from, to, face normal]. R and L in an arm's space (z outward on both
  // arms), B in the body's (x forward, z to the right). Three at Level 1 on the forearms, five at 10 (the upper arms),
  // seven at 20 (the collarbones), nine at 30 (the shoulder blades).
  const SLOTS = [
    ['R', [0.3, -9.4, 2.06], [-0.3, -5.8, 2.06], [0, 0, 1]],
    ['L', [0.3, -9.1, 2.06], [-0.2, -5.6, 2.06], [0, 0, 1]],
    ['R', [2.06, -9.6, -0.3], [2.06, -6.4, 0.4], [1, 0, 0]],
    ['R', [0.2, -2.8, 2.3], [-0.2, 0.9, 2.3], [0, 0, 1]],
    ['L', [0.2, -2.8, 2.3], [-0.2, 0.9, 2.3], [0, 0, 1]],
    ['B', [2.08, 23.0, 0.9], [2.08, 22.2, 3.4], [1, 0, 0]],
    ['B', [2.08, 23.0, -0.9], [2.08, 22.2, -3.4], [1, 0, 0]],
    ['B', [-2.08, 21.6, 1.0], [-2.08, 18.8, 2.6], [-1, 0, 0]],
    ['B', [-2.08, 21.6, -1.0], [-2.08, 18.8, -2.6], [-1, 0, 0]],
  ];
  const COUNT = { 1: 3, 10: 5, 20: 7, 30: 9 };
  function slot(pos, yaw, pose, i) {
    const [part, A, B, N] = SLOTS[i], sd = part === 'L' ? -1 : 1;
    const Z = p => part === 'B' ? [p[0] * PX, p[1] * PX, p[2] * PX] : [p[0] * PX, p[1] * PX, sd * p[2] * PX];
    const tr = part === 'B' ? l => K.bodyPoint(pos, yaw, l, pose.lean || 0) : l => armPt(pos, yaw, pose, sd, l);
    const a = tr(Z(A)), b = tr(Z(B));
    return { a, b, n: norm(sub(tr(add(Z(A), Z(N))), a)), mid: lerp(a, b, 0.5) };
  }
  /** One shard in the skin: a kite of silver in two tones (soft pass, so it reads by day), violet light at its ends. */
  function skinShard(c, s, glint) {
    const d = sub(s.b, s.a), f = norm(d), x = norm(cross(s.n, f)), lift = mul(s.n, 0.004), m = add(s.a, mul(d, 0.4));
    const P = [s.a, add(m, mul(x, 0.042)), s.b, sub(m, mul(x, 0.042))].map(p => add(p, lift));
    if (c.soft()) {
      const O = [sub(s.a, mul(f, 0.03)), add(m, mul(x, 0.062)), add(s.b, mul(f, 0.03)), sub(m, mul(x, 0.062))].map(p => add(p, mul(lift, 0.5)));
      c.quad(O[0], O[1], O[2], O[3], VIOLET_D, 0.85, 0.85, 0.85, 0.85);
      c.tri(P[0], P[1], P[2], STEEL, 1, 1, 1); c.tri(P[0], P[2], P[3], mixc(STEEL, STEEL_D, 0.55), 1, 1, 1);
      return;
    }
    if (!c.glow()) return;
    c.glowAt(s.a, 0.06, VIOLET, 0.7); c.glowAt(s.b, 0.06, VIOLET, 0.7); c.glowAt(m, 0.1, VIOLET, 0.35);
    if (glint > 0.01) { c.glowAt(m, 0.28, WHITE, Math.min(1, glint)); c.glowAt(m, 0.5, VIOLET, 0.5 * Math.min(1, glint)); }
  }
  /** Fracture: violet cracks running from a shard's ends along the skin, longer as it builds. */
  function cracks(c, s, f, seed) {
    if (f <= 0.02 || c.solid()) return;
    const d = norm(sub(s.b, s.a)), lift = mul(s.n, 0.005);
    for (const [end, dir, k] of [[s.b, d, 0], [s.a, mul(d, -1), 1], [s.b, d, 2], [s.a, mul(d, -1), 3]]) {
      const perp = cross(s.n, dir), pts = [add(end, lift)], seg = 0.045 * f * (k > 1 ? 0.7 : 1);
      let p = end, th = k > 1 ? 0.55 : -0.3;
      for (let i = 0; i < 5; i++) {
        th += 0.8 * (hash(seed * 7 + k, i) - 0.5);
        p = add(p, mul(add(mul(dir, Math.cos(th)), mul(perp, Math.sin(th))), seg));
        pts.push(add(p, lift));
      }
      const al = pts.map((_, i) => 1 - i / pts.length);
      if (c.soft()) c.ribbonW(pts, pts.map((_, i) => 0.013 * (1 - i / 7)), VIOLET_D, al.map(x => 0.8 * f * x));
      else c.ribbonW(pts, pts.map((_, i) => 0.032 * (1 - i / 7)), VIOLET, al.map(x => 0.5 * f * x));
    }
  }
  /**
   * The hilt of Hiro's sword from its pommel along dir: a black grip, a dark guard, a brass collar and a short
   * jagged stub. o.hum, 0 to 1: the violet light at its guard while the shards are on it (the whole sword).
   */
  function hilt(c, at, dir, o = {}) {
    const f = norm(dir), M = K.along(f);
    if (c.solid()) {
      c.boxM(add(at, mul(f, 0.13)), [0.13, 0.028, 0.028], M, rgb(0x1a1a1f), 1);
      c.boxM(add(at, mul(f, 0.275)), [0.012, 0.07, 0.07], M, rgb(0x2a2a30), 1);
      c.boxM(add(at, mul(f, 0.305)), [0.02, 0.034, 0.03], M, rgb(0xb08a3a), 1);
      c.boxM(add(at, mul(f, 0.37)), [0.05, 0.036, 0.008], M, STEEL, 1);
    }
    // it hums when the shards are on it: a violet light at the guard
    if (c.glow() && o.hum) { c.glowAt(add(at, mul(f, 0.28)), 0.22, VIOLET, 0.45 * o.hum); c.glowAt(add(at, mul(f, 0.3)), 0.06, WHITE, 0.6 * o.hum); }
  }
  /**
   * Worldwalking's body: the shards in the skin (as many as the Level holds), Fracture's cracks spreading from them,
   * a violet scar where a shard is out (o.out[i]), a glint as one comes home (o.glint[i]), all of them ringing
   * (o.ring, full Fracture), and at Level 30 the hilt at the hip.
   */
  function shardBody(c, pos, yaw, pose, t, o = {}) {
    const lv = o.lv || 10, n = COUNT[lv] || 5, f = o.frac || 0, out = o.out || [];
    if (lv >= 30 && o.hilt !== false) {
      const at = K.bodyPoint(pos, yaw, [3.6 * PX, 13.2 * PX, -4.7 * PX], pose.lean || 0);
      hilt(c, at, mv(rotY(-yaw), norm([-1, -0.42, -0.05])));
    }
    if (c.solid()) return;
    for (let i = 0; i < n; i++) {
      const s = slot(pos, yaw, pose, i), ring = o.ring ? o.ring * (0.5 + 0.5 * Math.sin(t * 1.9 + i * 1.3)) : 0;
      cracks(c, s, f, i + 1);
      if (out[i]) { if (c.glow()) { c.glowAt(s.mid, 0.1, VIOLET, 0.5); c.glowAt(s.mid, 0.04, WHITE, 0.4); } continue; }
      skinShard(c, s, ((o.glint && o.glint[i]) || 0) + 0.6 * ring + 0.15 * Math.max(0, Math.sin(t * 0.09 + i * 2.4)) ** 4);
    }
  }
  /**
   * The shard blade: the pieces of Hiro's blade held a finger's width apart from the hand along dir, its back curving
   * away from the cutting edge (edge: the way it cuts), violet light in every gap. k: how many pieces are home, from
   * 0 to 1; a piece not yet home flies in from o.from (o.away[i] instead says which are not home). o.whole: the gaps
   * closed (the reformed sword). o.light[i], 0 to 1: that place is filled with violet light, not steel (a shard missing at
   * Level 20, or left as a waymark). o.cracks, 0 to 1: the blade's Fracture, as glowing cracks across the steel.
   */
  function blade(c, grip, dir, edge, t, o = {}) {
    const f = norm(dir);
    let e = sub(edge, mul(f, dot(edge, f)));
    e = len(e) < 1e-4 ? basis(f)[0] : norm(e);
    const N = o.n || 5, L = o.len || 1.25, gap = o.gap == null ? 0.05 : o.gap, k = o.k == null ? 1 : o.k, nr = cross(f, e), th = 0.013;
    const spine = s => add(add(grip, mul(f, (o.start || 0.06) + s * L)), mul(e, -0.08 * s * s));
    const W = s => 0.095 * (1 - 0.4 * s);
    for (let i = 0; i < N; i++) {
      const home = clamp(k * N - i, 0, 1), s0 = i / N + (i ? gap / L / 2 : 0), s1 = (i + 1) / N - gap / L / 2;
      const b0 = spine(s0), b1 = spine(s1), e0 = add(b0, mul(e, W(s0))), e1 = i === N - 1 ? add(b1, mul(e, W(s1) * 0.15)) : add(b1, mul(e, W(s1)));
      if (o.light && o.light[i] != null) {
        // a place of violet light where a shard is not: it keeps the blade's shape
        const lk = o.light[i];
        if (lk > 0.003 && !c.solid()) {
          const m0 = lerp(b0, e0, 0.5), m1 = lerp(b1, e1, 0.5), w0 = W(s0) * 0.62, w1 = i === N - 1 ? 0.012 : W(s1) * 0.62;
          if (c.soft()) c.ribbonW([m0, m1], [w0, w1], VIOLET_D, [0.55 * lk, 0.55 * lk]);
          else { c.ribbonW([m0, m1], [w0 * 1.5, w1 * 1.5], VIOLET, [0.55 * lk, 0.55 * lk]); c.ribbonW([m0, m1], [w0 * 0.45, w1 * 0.45], WHITE, [0.75 * lk, 0.75 * lk]); c.glowAt(lerp(m0, m1, 0.5), 0.18, PALE, 0.35 * lk); }
        }
        continue;
      }
      if (o.away ? o.away[i] : home < 1) {
        if (!o.away && o.from && home > 0) flyShard(c, kk => bez(o.from, add(lerp(o.from, b0, 0.5), [0, 0.45, 0]), lerp(b0, b1, 0.5), easeOut(kk)), home, t, 0.8);
        continue;
      }
      if (c.solid()) {
        const F = p => add(p, mul(nr, th)), B = p => sub(p, mul(nr, th));
        c.litFace(F(b0), F(e0), F(e1), F(b1), STEEL, 1); c.litFace(B(b0), B(b1), B(e1), B(e0), STEEL, 1);
        c.litFace(F(b0), F(b1), B(b1), B(b0), STEEL_D, 1);
      } else if (c.soft()) {
        // its silhouette from any side: a band of silver, so the blade reads edge-on and by night
        const m0 = lerp(b0, e0, 0.5), m1 = lerp(b1, e1, 0.5);
        c.ribbonW([m0, m1], [W(s0) * 0.62, i === N - 1 ? 0.012 : W(s1) * 0.62], STEEL, [0.95, 0.95]);
        c.ribbonW([m0, m1], [W(s0) * 0.25, i === N - 1 ? 0.005 : W(s1) * 0.25], STEEL_D, [0.6, 0.6]);
      } else if (c.glow()) {
        if (i > 0) { const g = add(spine(i / N), mul(e, W(i / N) * 0.45)); c.glowAt(g, o.whole ? 0.12 : 0.1, VIOLET, 0.9); c.glowAt(g, 0.04, WHITE, 0.85); }
        c.tri(e0, e1, lerp(b0, b1, 0.5), WHITE, 0.45, 0.45, 0.05);
        c.glowAt(lerp(lerp(b0, b1, 0.5), lerp(e0, e1, 0.5), 0.5), 0.14, PALE, 0.22);
        // Fracture on the steel: cracks from the edge toward the back, white at their heart and violet round them
        const nc = Math.floor((o.cracks || 0) * (2.2 + 1.4 * hash(i, 7)) + 0.35 * hash(i, 3));
        for (let j = 0; j < nc; j++) {
          const q = 0.15 + 0.7 * hash(i * 7 + j, 11), pe = lerp(e0, e1, q), pb = lerp(b0, b1, q + 0.25 * (hash(i, j + 5) - 0.5));
          const mid = add(lerp(pe, pb, 0.5), mul(f, 0.035 * (hash(i, j + 9) - 0.5))), w = 0.011;
          c.tri(add(pe, mul(f, -w)), add(pe, mul(f, w)), mid, WHITE, 0.95, 0.95, 0.8);
          c.tri(add(mid, mul(f, -w * 0.7)), add(mid, mul(f, w * 0.7)), pb, WHITE, 0.8, 0.8, 0.1);
          c.glowAt(mid, 0.07, VIOLET, 0.75);
        }
      }
    }
  }

  // ---------------------------------------------------------------- moving the body: keyframes and a sword arm
  const REST = { raise: 0.2, spread: 0.05, raiseL: 0.25, spreadL: 0.12, yaw: 0, lean: 0, legR: 0, legL: 0, headPitch: 0 };
  const mixKf = (a, b, k) => { const r = {}; for (const key of Object.keys(REST)) r[key] = mixN(a[key], b[key], k); return r; };
  /** The pose at t from [tick, pose] keys, eased between them. */
  function track(keys, t) {
    const K0 = keys.map(([tt, kf]) => [tt, Object.assign({}, REST, kf)]);
    if (t <= K0[0][0]) return K0[0][1];
    for (let i = 0; i + 1 < K0.length; i++) if (t < K0[i + 1][0]) return mixKf(K0[i][1], K0[i + 1][1], smooth(K0[i][0], K0[i + 1][0], t));
    return K0[K0.length - 1][1];
  }
  const poseOf = kf => ({ raiseR: kf.raise, spreadR: kf.spread, raiseL: kf.raiseL, spreadL: kf.spreadL, lean: kf.lean, legR: kf.legR, legL: kf.legL, headPitch: kf.headPitch });
  /** The sword arm for a pose: the hand, the arm's line (the blade follows it) and the blade's tip. */
  function armGeo(P, kf, bladeLen = 1.25) {
    const pose = poseOf(kf), yaw = kf.yaw, sh = armPt(P, yaw, pose, 1, [0, 0, 0]), hand = K.hand(P, yaw, pose, 1), dir = norm(sub(hand, sh));
    return { pose, yaw, hand, dir, tip: add(hand, mul(dir, bladeLen + 0.06)) };
  }
  /**
   * A fighter: the hero in the pose keys give at t, the shards in the body, and (o.blade above 0) the shard blade in
   * the right hand, its cutting edge the way the tip is moving. Returns the arm's geometry.
   */
  function fighter(c, P, keys, t, o = {}) {
    const kf = track(keys, t), g = armGeo(P, kf);
    if (!o.hide) K.figure(c, 'hero', P, g.yaw, o.hurt ? Object.assign({}, g.pose, { hurt: o.hurt }) : g.pose);
    if (o.ghost) ghost(c, 'hero', P, g.yaw, g.pose, o.ghost);
    if (o.glassed) glassed(c, 'hero', P, g.yaw, g.pose, o.glassed);
    if (o.other) otherLight(c, 'hero', P, g.yaw, g.pose);
    if (o.body) shardBody(c, P, g.yaw, g.pose, t, o.body);
    if (o.blade > 0) {
      const vel = sub(armGeo(P, track(keys, t + 0.6)).tip, armGeo(P, track(keys, t - 0.6)).tip);
      blade(c, g.hand, g.dir, len(vel) > 0.03 ? vel : add(fwd(g.yaw), UP), t, { k: o.blade, n: o.n || 5, from: slot(P, g.yaw, g.pose, 0).mid });
    }
    return g;
  }
  /** The seam a cut leaves: along the tip's path from tick a to tick b. */
  function cutSeam(P, keys, a, b) {
    const p0 = armGeo(P, track(keys, a)).tip, p1 = armGeo(P, track(keys, b)).tip, d = sub(p1, p0);
    return { at: lerp(p0, p1, 0.5), u: norm(d), L: Math.max(0.6, len(d) * 1.05) };
  }
  /** A zombie that walks (on its own clock), is struck at each [tick, push, fall] in o.hits, and can be held in glass. */
  function zombie(c, at, yaw, t, o = {}) {
    const back = o.dir || fwd(yaw + Math.PI);
    let off = 0, tumble = 0, hurt = 0, lift = 0, struck = false;
    for (const [t1, push, fall] of o.hits || []) {
      if (t < t1) continue;
      struck = true;
      const k = easeOut(clamp((t - t1) / (o.over || 10), 0, 1));
      off += push * k; hurt = Math.max(hurt, fade(t - t1, 8, 0.5, 6));
      if (fall) { tumble = (o.fwd ? 1.4 : -1.4) * k; lift = (o.lift || 0) * Math.sin(Math.PI * k); } else tumble += -0.25 * fade(t - t1, 10, 1, 8);
    }
    const wt = o.clock == null ? t : o.clock, p = add(add(at, mul(back, off)), [0, lift, 0]);
    const walk = struck || o.still ? 0 : 0.4 * Math.sin(wt * 0.35 + (o.seed || 0));
    const pose = { raiseR: 1.5, raiseL: 1.45, legR: walk, legL: -walk, hurt, tumble, armour: o.armour };
    if (o.pose) Object.assign(pose, o.pose);
    if (!o.hide) K.figure(c, o.kind || 'zombie', p, yaw, pose);
    if (o.glassed) glassed(c, o.kind || 'zombie', p, yaw, pose, o.glassed);
    if (o.ghost) ghost(c, o.kind || 'zombie', p, yaw, pose, o.ghost);
    return p;
  }
  const faceOf = (from, foe, y = 1.25) => { const d = norm(sub(chest(foe, y), from)); return sub(chest(foe, y), mul(d, 0.28)); };
  /** Old-world ground and borrowed ground: a block of grass, dirt or stone (in the soft pass with alpha, a ghost of one). */
  function block(c, at, kind, a = 1, half = 0.5) {
    if (c.glow() || (c.solid() && a < 1) || (c.soft() && a >= 1) || a <= 0.003) return;
    const tint = col => a < 1 ? mixc(col, OLD_HAZE, 0.4) : col;
    if (kind === 'grass') { c.box(add(at, [0, -0.06 * half * 2, 0]), half, half * 0.88, half, 0, 0, 0, tint(DIRT), a); c.box(add(at, [0, half * 0.88, 0]), half * 1.01, half * 0.12, half * 1.01, 0, 0, 0, tint(GRASS), a); }
    else c.box(at, half, half, half, 0, 0, 0, tint(kind === 'dirt' ? DIRT : STONE), a);
  }
  /** A ravine across the stage, from x0 to x1: its rims, its dark walls going down, its black floor. */
  function ravine(c, x0 = 3, x1 = 8) {
    if (!c.solid()) return;
    const S = [[x0, x0 + 0.45, [0.42, 0.42, 0.44]], [x0 + 0.45, x0 + 1.1, [0.2, 0.19, 0.2]], [x0 + 1.1, x1 - 1.1, [0.04, 0.035, 0.04]], [x1 - 1.1, x1 - 0.45, [0.2, 0.19, 0.2]], [x1 - 0.45, x1, [0.42, 0.42, 0.44]]];
    for (const [a, b, col] of S) c.quad([a, 0.006, -24], [a, 0.006, 24], [b, 0.006, 24], [b, 0.006, -24], col, 1, 1, 1, 1);
  }
  /** An arrow stuck where it hit, or falling once what held it is gone. */
  const arrowAt = (c, tip, dir) => K.arrow(c, sub(tip, mul(norm(dir), 0.9)), dir);

  const scenes = [];

  // ---------------------------------------------------------------- Shards: the resource and a body that grows
  scenes.push({
    id: 'shards', name: 'Shards', kind: 'The resource and a body that grows', length: 140, night: false,
    cam: { target: [0.55, 1.35, 0.05], yaw: Math.PI + 0.62, pitch: 0.1, dist: 3.4 },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'Pieces of Hiro\'s blade under the skin: silver slivers along the forearms, violet light at their ends. How many grows with Level: three on the forearms at 1, five up to the shoulders at 10, seven across the collarbones at 20, nine at 30 (two in the shoulder blades), and at 30 the hilt at the hip holds a ghost of its blade. Every seam is held open by a shard: one glints and slides out of the skin, flies to where the seam will open (its plan already glowing there), cuts it open from foot to tip and stays in it, pinning it. While it is held, Fracture builds: violet cracks spread from every shard. The seam closes, the shard flies home and slides back under the skin with a violet glint, and the cracks ease.',
    beats: [[0, 'Shards under the skin, violet at their ends'], [16, 'The arm rises; where the seam will open, a soft silver glow'], [24, 'A shard glints and slides out of the skin'], [34, 'It cuts the seam open, foot to tip'], [44, 'The old world at this place, through the seam'], [50, 'Held: Fracture builds, cracks spreading from every shard'], [87, 'The seam closes'], [88, 'The shard flies home'], [96, 'It slides back under the skin with a violet glint'], [104, 'The cracks ease']],
    build: ['The shards on the body are the bar itself: one leaves the skin for every seam held open, and its place shows a violet scar until it comes home', 'The shards are drawn on the arm\'s own boxes (as Sunborn\'s veins are), so they follow every pose', 'Fracture is shown on the skin as cracks growing from the shards, never as a number'],
    draw(c, t) {
      const lv = this.opt.lv, P = [0, 0, 0], lift = smooth(14, 22, t) * (1 - smooth(100, 112, t));
      const pose = { raiseR: 0.2 + 1.25 * lift, spreadR: 0.05, raiseL: 0.12, spreadL: 0.08, headPitch: -0.1 * lift };
      const S = [1.9, 1.55, -0.75], u = norm([0.12, 1, -0.1]), L = 1.7, bot = sub(S, mul(u, L / 2)), top = add(S, mul(u, L / 2)), yaw = yawTo(P, S) * lift;
      K.figure(c, 'hero', P, yaw, pose);
      const from = slot(P, yaw, pose, 0).mid, frac = 0.08 + 0.6 * smooth(44, 82, t) * (1 - smooth(98, 136, t));
      shardBody(c, P, yaw, pose, t, { lv, frac, out: [t >= 26 && t < 96], glint: [1.3 * fade(t - 96, 12, 0.5, 10) + fade(t - 22, 6, 1, 4)] });
      seamPlan(c, S, u, L, smooth(16, 30, t) * (1 - smooth(36, 40, t)), t);
      seam(c, S, u, L, smooth(36, 44, t) * (1 - smooth(82, 87, t)), t, { seed: 3, maxW: 0.5 });
      snap(c, S, L, 87, t, 4);
      if (t >= 26 && t < 34) flyShard(c, k => arc(from, bot, 0.6)(easeOut(k)), (t - 26) / 8, t);
      else if (t >= 34 && t < 87) { const p = lerp(bot, top, smooth(34, 39, t)); sliver(c, sub(p, mul(u, 0.18)), add(p, mul(u, 0.12)), 0.04); if (c.glow() && t < 40) c.glowAt(p, 0.4, WHITE, 0.7); }
      else if (t >= 87 && t < 96) flyShard(c, k => arc(top, from, 0.5)(easeIn(k) * 0.6 + k * 0.4), (t - 87) / 9, t);
    },
  });

  // ---------------------------------------------------------------- The burden: stutters
  const STUT = { low: { wins: [[44, 50], [112, 118]], self: [] }, high: { wins: [[36, 41], [72, 77], [112, 117]], self: [[36, 47], [72, 83], [112, 123]] } };
  const ARROW_FROM = [11.5, 1.5, -3.8], ARROW_TO = [-3.5, 0.12, 1.3];
  scenes.push({
    id: 'stutter', name: 'Stutters', kind: 'The burden: time catches round the bearer', length: 150,
    cam: { target: [2.2, 1.3, -0.4], yaw: -Math.PI / 2 + 0.5, pitch: 0.26, dist: 12 },
    options: [{ key: 'f', label: 'Fracture', start: 0, values: [['low', 'Low: the world stops'], ['high', 'High: it catches you too']] }],
    about: 'The shards are cracked time, and time stutters round whoever carries them, whether they use the power or not. Every 20 to 40 seconds, within 6 blocks of the bearer, the world catches for a few ticks: a walking zombie stops mid-step, an arrow hangs in the air, falling sand stops, a friend walking by hitches. A ring of broken-glass panes hangs round the bearer for that moment, catching the light, and a sheen of glass lies over everything held. From halfway up Fracture a stutter catches the bearer too, and holds them longer than their foes: here the zombie is let go first and lands its blow while the bearer stands frozen mid-cut.',
    beats: [[0, 'Low Fracture: the bearer, a friend walking by, sand falling, an arrow coming'], [44, 'A stutter: the world within 6 blocks catches'], [45, 'The arrow hangs, the sand stops, the zombie stops mid-step, the friend hitches'], [50, 'Let go: everything moves again'], [112, 'Another, a while later'], [118, 'And on']],
    beatsHigh: [[0, 'High Fracture: cracks across the skin; a zombie comes in'], [30, 'The bearer draws the shard blade and cuts'], [36, 'A stutter, mid-cut: everything stops, the bearer too'], [41, 'The zombie is let go first'], [44, 'It lands its blow while the bearer stands frozen'], [47, 'Let go at last, the cut finishes'], [72, 'Another stutter catches them both'], [112, 'And another']],
    beatsFor(opt) { return opt.f === 'high' ? this.beatsHigh : this.beats; },
    build: ['One clock for the world near the bearer: everything within 6 blocks reads it, so a stutter is a pause of that clock, not a slow effect on each mob', 'Stutters reuse part one\'s cracked time (TimeCrack), its sound and its hitch', 'The panes are drawn round the bearer, not on the held things: what is held wears a faint sheen of glass'],
    draw(c, t) {
      const high = this.opt.f === 'high', S = high ? STUT.high : STUT.low, P = [0, 0, 0];
      const wt = t - frozenBy(t, S.wins), mt = high ? t - frozenBy(t, S.self) : t, ring = winK(t, S.wins), me = high ? winK(t, S.self) : 0;
      // the bearer
      const keys = high
        ? [[0, { raise: 0.3, yaw: 0 }], [26, { raise: 0.6, spread: -0.4, yaw: -0.5, lean: 0.12 }], [31, { raise: 0.35, spread: -0.55, yaw: -0.6, lean: 0.12 }], [38, { raise: 2.4, spread: 0.2, yaw: 0.45 }], [52, { raise: 1.2, yaw: 0.1 }], [150, { raise: 1.2, yaw: 0.1 }]]
        : [[0, { raise: 0.18, raiseL: 0.2 }], [150, { raise: 0.18, raiseL: 0.2, headPitch: 0.1 }]];
      const hurt = high ? fade(t - 44, 8, 0.5, 6) : 0;
      fighter(c, P, keys, mt, { body: { lv: 20, frac: high ? 0.75 : 0.15, out: high && mt > 26 ? [1, 1, 1, 1, 1, 1, 1] : [] }, blade: high ? smooth(24, 29, mt) : 0, n: 7, glassed: me, hurt });
      stutterRing(c, P, 0.9, me, t, 41, 8, 1.8);
      stutterRing(c, P, 3.2, ring, t, 7, 14);
      for (const [a] of S.wins) if (c.glow()) c.glowAt(chest(P, 1.2), 3.5, WHITE, 0.45 * (1 - clamp((t - a) / 3, 0, 1)) * (t >= a ? 1 : 0));
      // a zombie coming in (the second one, high, reaches the bearer and swings)
      if (high) {
        const zx = 3.0 - 0.045 * Math.min(wt, 33), lunge = fade(wt - 37, 5, 2, 3);
        zombie(c, [zx - 0.35 * lunge, 0, 0.15], Math.PI, t, { clock: wt, still: wt > 33, hits: [[48, 1.2, true]], over: 12, glassed: ring * (t < 48 ? 1 : 0), pose: { raiseR: 1.5 + 0.9 * fade(wt - 34, 6, 3, 3), raiseL: 1.45 + 0.9 * fade(wt - 34, 6, 3, 3) } });
        shatter(c, [zx - 0.3, 1.3, 0.15], [-1, 0, 0], 0.4, 48, t, 12);
      } else zombie(c, [6.4 - 0.035 * wt, 0, 0.4], Math.PI, t, { clock: wt, seed: 1, glassed: ring });
      // a friend walking by, sand falling, an arrow from a skeleton out of reach
      const ay = -2.6 + 0.045 * wt;
      const ally = { legR: 0.45 * Math.sin(wt * 0.4), legL: -0.45 * Math.sin(wt * 0.4), raiseR: -0.3 * Math.sin(wt * 0.4), raiseL: 0.3 * Math.sin(wt * 0.4) };
      K.figure(c, 'ally', [-1.6, 0, ay], Math.PI / 2, ally); glassed(c, 'ally', [-1.6, 0, ay], Math.PI / 2, ally, ring);
      const sy = Math.max(0.5, 5.6 - 0.022 * Math.max(0, wt - 30) ** 2);
      if (c.solid()) c.box([1.4, sy, -2.2], 0.5, 0.5, 0.5, 0, 0, 0, rgb(0xd8cf96), 1);
      if (sy > 0.5 && ring > 0.05 && c.glow()) c.glowAt([1.4, sy, -2.2], 0.9, PALE, 0.25 * ring);
      if (c.solid()) K.figure(c, 'skeleton', [12, 0, -4], yawTo([12, 0, -4], P), { raiseL: 1.5 });
      const fire = high ? 20 : 28, ak = clamp((wt - fire) * 0.6 / len(sub(ARROW_TO, ARROW_FROM)), 0, 1), dirA = sub(ARROW_TO, ARROW_FROM);
      if (wt >= fire) { const tip = lerp(ARROW_FROM, ARROW_TO, ak); arrowAt(c, ak >= 1 ? add(ARROW_TO, mul(norm(dirA), 0.25)) : tip, dirA); if (c.glow() && ring > 0.05 && ak < 1) c.ring(tip, norm(dirA), 0.3, 0.05, 0, TAU, PALE, 0.6 * ring); }
    },
  });

  // ---------------------------------------------------------------- Drawing Cut
  const C1 = [{ raise: 0.35, spread: -0.55, yaw: -0.6, lean: 0.12, legR: 0.3, legL: -0.2 }, { raise: 2.5, spread: 0.2, yaw: 0.5, lean: -0.05, legR: 0.3, legL: -0.2 }];
  const C2 = [{ raise: 2.6, spread: 0.1, yaw: 0.55, lean: -0.05, legR: -0.2, legL: 0.3 }, { raise: 0.5, spread: -0.5, yaw: -0.55, lean: 0.15, legR: -0.2, legL: 0.3 }];
  const C3 = [{ raise: 1.45, spread: 0.3, yaw: 1.0, lean: 0.05, legR: 0.3 }, { raise: 1.5, spread: -0.2, yaw: -0.9, lean: 0.12, legR: 0.3 }];
  const TAP = [[0, {}], [5, { raise: 0.6, spread: -0.3, yaw: -0.3, lean: 0.1 }], [8, C1[0]], [12, C1[1]], [16, C2[0]], [20, C2[1]], [24, C3[0]], [28, C3[1]], [40, { raise: 1.2, yaw: -0.3 }], [46, { raise: 0.25, spread: -0.3, yaw: 0.1 }], [90, {}]];
  const TAP_CUTS = [[8.5, 11.5, 10], [16.5, 19.5, 18], [24.5, 27.5, 26]];
  const DC_FOES = [[2.15, 0, -0.85], [2.3, 0, 0.75]];
  const HOLD = [[0, {}], [6, { raise: 0.45, spread: -0.4, yaw: -0.4, lean: 0.15, legR: 0.35, legL: -0.25 }], [14, { raise: 0.5, spread: -0.35, yaw: -0.35, lean: 0.15, legR: 0.35, legL: -0.25 }], [30, { raise: 1.55, spread: 0, yaw: 0, lean: 0.08, legR: 0.35, legL: -0.25 }], [70, { raise: 1.55, yaw: 0, lean: 0.08, legR: 0.35, legL: -0.25 }], [82, {}]];
  scenes.push({
    id: 'drawingcut', name: 'Drawing Cut', kind: 'Core move, Level 1', length: 90,
    cam: { target: [1.5, 1.25, 0], yaw: -0.8, pitch: 0.22, dist: 6.8 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: draw-cuts'], ['hold', 'Hold: a long seam']] }],
    about: 'Tap: the shards fly out of the forearm into the hand and close up as the blade they were, Hiro\'s blade broken and held together a finger\'s width apart, violet light in every gap. Three draw-cuts from a low stance, rising, falling and across, each leaving a seam hanging in the air for a moment that cuts whatever walks into it; every struck face answers with a silver flash and a pane of broken glass falling away. The finisher sheathes the blade: the shards fly back into the arm and every seam closes at once, cutting again as it shuts. Hold: a slow draw from the hip, and one long seam opens along the aim, the old world showing all down it; foes it crosses are cut and slowed, held in a sheen of glass.',
    beats: [[0, 'The shards fly from the forearm into the hand'], [6, 'Closed up as the blade: violet light in every gap'], [8, 'A rising draw-cut: it leaves a seam'], [16, 'Falling'], [24, 'Across'], [30, 'The seams hang, the old world in them'], [44, 'A zombie walks into one and is cut'], [46, 'The finisher: the blade is sheathed, the shards fly home'], [52, 'Every seam closes at once, cutting again']],
    beatsHold: [[0, 'The shards fly into the hand'], [6, 'A slow draw from the hip; the seam\'s plan glows along the aim'], [14, 'The cut: one long seam opens along the aim'], [19, 'It crosses the first zombie: cut, and slowed'], [24, 'And the second'], [30, 'Held: the old world all down it'], [64, 'It closes'], [70, 'The shards come home']],
    beatsFor(opt) { return opt.v === 'hold' ? this.beatsHold : this.beats; },
    build: ['The blade is the shards: a piece for every shard the Level holds, so the blade grows with the body', 'A draw-cut\'s seam is laid along the tip\'s own path, from the same keyframes the pose uses', 'The seams a string leaves are one list the finisher closes at once; each cuts what is inside it as it shuts'],
    draw(c, t) {
      const P = [0, 0, 0];
      if (this.opt.v === 'hold') {
        const k = smooth(0, 6, t) * (1 - smooth(66, 72, t));
        fighter(c, P, HOLD, t, { body: { lv: 10, frac: 0.3 * smooth(14, 60, t), out: t > 1 && t < 72 ? [1, 1, 1, 1, 1] : [] }, blade: k });
        const hand = armGeo(P, track(HOLD, 30)).tip, front = x => [x, 1.4, 0.32], reveal = smooth(14, 30, t);
        const x0 = hand[0] - 0.2, x1 = x0 + 9.5 * reveal, L = Math.max(0.05, x1 - x0);
        seamPlan(c, front(x0 + 4.75), [1, 0, 0], 9.5, smooth(6, 14, t) * (1 - smooth(14, 20, t)), t);
        const open = Math.min(1, reveal * 3) * (1 - smooth(62, 66, t));
        seam(c, front(x0 + L / 2), [1, 0, 0], L, open, t, { seed: 5, maxW: 0.55 });
        snap(c, front(x0 + 4.75), 9.5, 66, t, 8);
        [[4.4, 0.4], [7.6, 0.2]].forEach(([zx, zz], i) => {
          let th = 30; for (let s = 14; s <= 30; s += 0.25) if (x0 + 9.5 * smooth(14, 30, s) >= zx - 0.3) { th = s; break; }
          const slow = t > th ? 0.35 : 1, clock = t > th ? th + (t - th) * slow : t;
          zombie(c, [zx - 0.015 * clock, 0, zz], Math.PI, t, { clock, seed: i, hits: [[th, 0.25, false]], glassed: t > th ? 0.6 * (1 - smooth(70, 80, t)) : 0 });
          shatter(c, [zx - 0.3, 1.4, zz], [-1, 0, 0], 0.45, th, t, 20 + i);
        });
        return;
      }
      const k = smooth(0, 6, t) * (1 - smooth(46, 52, t));
      fighter(c, P, TAP, t, { body: { lv: 10, frac: 0.15 + 0.3 * smooth(8, 40, t), out: t > 1 && t < 52 ? [1, 1, 1, 1, 1] : [], glint: [0, 0, 0, 0, 0].map(() => fade(t - 52, 10, 0.5, 8)) }, blade: k });
      TAP_CUTS.forEach(([a, b, tc], i) => {
        const s = cutSeam(P, TAP, a, b);
        seam(c, s.at, s.u, s.L, smooth(tc - 1.5, tc + 2, t) * (1 - smooth(52, 55, t)), t, { seed: 11 + i, maxW: 0.24 });
        snap(c, s.at, s.L, 55, t, 30 + i);
      });
      const z2x = 4.9 - 0.12 * clamp(t - 24, 0, 22);
      zombie(c, DC_FOES[0], Math.PI, t, { hits: [[11, 0.25, false], [55, 0.9, true]], seed: 0, armour: { helmet: true } });
      zombie(c, DC_FOES[1], Math.PI, t, { hits: [[19, 0.25, false], [27, 0.2, false], [55, 0.9, true]], seed: 1 });
      zombie(c, [z2x, 0, 0.1], Math.PI, t, { hits: [[46, 0.3, false], [55, 0.9, true]], seed: 2 });
      shatter(c, faceOf(P, DC_FOES[0], 1.35), [-1, 0, 0.3], 0.42, 11, t, 41);
      shatter(c, faceOf(P, DC_FOES[1], 1.2), [-1, 0, -0.3], 0.42, 19, t, 42);
      shatter(c, faceOf(P, DC_FOES[1], 1.3), [-1, 0, -0.3], 0.38, 27, t, 43);
      shatter(c, [2.15, 1.35, 0.1], [-1, 0, 0], 0.45, 46, t, 44);
      for (const [i, z] of [[0, DC_FOES[0]], [1, DC_FOES[1]], [2, [2.5, 0, 0.1]]]) shatter(c, chest(z, 1.2), [-1, 0, 0], 0.5, 55, t, 50 + i);
    },
  });

  // ---------------------------------------------------------------- Step Aside: the dodge, the counter, Other Ground
  const ZS = [2.1, 0, 0.1];
  const OG = { 3: 1, 4: 2, 5: 2, 6: 1, 7: 0 };
  const ogTop = x => { const pts = [[2.9, 0], [3.5, 1], [4.5, 2], [5.5, 2], [6.5, 1], [7.4, 0]]; if (x <= pts[0][0] || x >= pts[pts.length - 1][0]) return 0; for (let i = 0; i + 1 < pts.length; i++) if (x < pts[i + 1][0]) return mixN(pts[i][1], pts[i + 1][1], smooth(pts[i][0], pts[i + 1][0], x)); return 0; };
  scenes.push({
    id: 'stepaside', name: 'Step Aside', kind: 'Core move, Level 1: the dodge', length: 72, night: false,
    cam: { target: [1.0, 1.1, 0.25], yaw: -Math.PI / 2 + 0.5, pitch: 0.14, dist: 6.2 },
    about: 'A sidestep half out of the world. A seam opens round the body and the body shows the old world through it, with a violet rim: the zombie\'s blow passes straight through, rippling the air like glass. The counter: the bearer sinks into the seam and steps out of another one behind the attacker, the blade already closing up in the hand, and cuts.',
    beats: [[0, 'A zombie winds up'], [7, 'Step Aside: a seam round the body, the old world through it'], [12, 'The blow lands'], [14, 'And passes through, rippling like glass'], [19, 'A seam\'s plan glows behind the zombie'], [22, 'The bearer sinks into the seam'], [26, 'and steps out of the other, behind it'], [28, 'The blade closes up in the hand'], [32, 'The counter: a cut from behind'], [40, 'The seams close; the shards come home']],
    build: ['Stepped aside, the body is drawn twice: the old world\'s light up it (land, haze, warm sky) and a violet rim; the real model fades out under it', 'The evasion window is the seam\'s open time: the server and the drawing read one timing', 'The counter\'s exit seam is placed behind the attacker when the blow passes through, so it can\'t be dodged by turning'],
    draw(c, t) {
      const P0 = [0, 0, 0], side = smooth(7, 11, t) * 0.45, g1 = smooth(7, 10, t) * (1 - smooth(22, 26, t));
      const pose1 = { raiseR: 0.3, raiseL: 0.3, spreadR: 0.3 * g1, lean: -0.05 * g1, legR: 0.2 * g1 };
      const P1 = [0, 0, side];
      if (t < 9) K.figure(c, 'hero', P1, 0, pose1);
      ghost(c, 'hero', P1, 0, pose1, g1);
      if (t < 26) shardBody(c, P1, 0, pose1, t, { lv: 10, frac: 0.2 });
      seam(c, [0, 1.05, side], UP, 2.3, smooth(7, 10, t) * (1 - smooth(25, 29, t)), t, { seed: 2, maxW: 0.55 });
      snap(c, [0, 1.05, 0.45], 2.3, 29, t, 9);
      if (c.glow() && t > 14 && t < 26) { const a = 1 - (t - 14) / 12; c.ring([0.15, 1.35, side], [1, 0, 0], 0.15 + (t - 14) * 0.09, 0.07, 0, TAU, PALE, 0.8 * a); c.glowAt([0.15, 1.35, side], 0.6, VIOLET, 0.5 * a); }
      // the attacker: winds up, lunges through, is cut from behind and falls forward
      const lunge = easeOut(clamp((t - 11) / 5, 0, 1)), wind = fade(t - 4, 12, 6, 3);
      zombie(c, sub(ZS, [1.4 * lunge, 0, 0]), Math.PI, t, { still: t > 11, hits: [[34, 1.1, true]], fwd: true, dir: [-1, 0, 0], over: 14, pose: { raiseR: 1.5 + 0.9 * wind, raiseL: 1.45 + 0.9 * wind } });
      shatter(c, [1.0, 1.3, 0.12], [1, 0, 0], 0.45, 34, t, 6);
      // the counter
      const Q = [2.05, 0, 0.2], q0 = [1.95, 1.05, 0.2];
      seamPlan(c, q0, UP, 2.3, smooth(18, 23, t) * (1 - smooth(23, 25, t)), t);
      seam(c, q0, UP, 2.3, smooth(22, 26, t) * (1 - smooth(42, 46, t)), t, { seed: 4, maxW: 0.55 });
      snap(c, q0, 2.3, 46, t, 10);
      const g2 = smooth(25, 28, t) * (1 - smooth(29, 32, t));
      const KEYS = [[0, { yaw: Math.PI, raise: 0.4 }], [28, { yaw: Math.PI, raise: 0.6, spread: -0.3, lean: 0.1 }], [30, Object.assign({}, C2[0], { yaw: Math.PI + 0.55 })], [35, Object.assign({}, C2[1], { yaw: Math.PI - 0.55 })], [48, { yaw: Math.PI, raise: 0.3 }]];
      if (t >= 25) fighter(c, Q, KEYS, t, { hide: t < 29, ghost: g2, body: { lv: 10, frac: 0.25, out: t < 50 ? [1, 1, 1, 1, 1] : [], glint: [1, 1, 1, 1, 1].map(() => fade(t - 50, 10, 0.5, 8)) }, blade: smooth(27, 31, t) * (1 - smooth(44, 50, t)) });
    },
  });

  // ---------------------------------------------------------------- Other Ground: walking on the old world
  scenes.push({
    id: 'otherground', name: 'Other Ground', kind: 'Getting around: Step Aside, held', length: 150, night: false,
    cam: { target: [4.6, 1.2, 0.2], yaw: -Math.PI / 2 + 0.1, pitch: 0.42, dist: 12 },
    stage(c) { ravine(c, 3, 8); },
    about: 'Held, Step Aside keeps the bearer half out of the world, and they walk on the old world\'s ground wherever it is higher than this one\'s: across a ravine the old world never had, up a hill it had and this one hasn\'t. Its blocks surface under each step, grass and dirt with the old world\'s light in them, and fade behind. Mobs lose the bearer while they are out; they can\'t hurt or be hurt.',
    beats: [[0, 'A ravine ahead'], [6, 'Held: stepped aside, half out of the world'], [12, 'Walking toward the edge'], [40, 'Over the ravine, on the old world\'s ground: its blocks show under each step'], [62, 'Up the old world\'s hill, climbing the air'], [100, 'Down the far side'], [128, 'On this world\'s ground again'], [136, 'Let go: back in the world']],
    build: ['Other Ground reads the old world\'s height with the Overworld generator\'s getBaseHeight, which never loads a chunk', 'Only columns that differ show their old blocks, near the feet, so the trail reads as the old world surfacing under each step', 'It is a held drain; running dry steps the bearer back in, onto whatever is under them, so over a drop it warns first'],
    draw(c, t) {
      const g = smooth(4, 10, t) * (1 - smooth(132, 140, t)), x = -0.5 + 0.075 * clamp(t - 12, 0, 128), y = ogTop(x), walk = t > 12 && t < 140 ? 0.5 * Math.sin(t * 0.42) : 0;
      const pose = { raiseR: 0.2 - 0.6 * walk, raiseL: 0.2 + 0.6 * walk, legR: walk, legL: -walk, lean: 0.05 };
      const P = [x, y, 0.2];
      if (g < 0.5) K.figure(c, 'hero', P, 0, pose);
      ghost(c, 'hero', P, 0, pose, g);
      shardBody(c, P, 0, pose, t, { lv: 10, frac: 0.1 + 0.25 * g });
      for (const [col, top] of Object.entries(OG)) {
        const cx = +col + 0.5, prox = g * (1 - smooth(1.2, 2.8, Math.abs(cx - x)));
        if (prox <= 0.01) continue;
        for (let z = -1; z <= 1; z++) {
          if (top === 0) { block(c, [cx, -0.45, z + 0.2], 'grass', 0.55 * prox); continue; }
          for (let h = 0; h < top; h++) block(c, [cx, h + 0.5, z + 0.2], h === top - 1 ? 'grass' : 'dirt', 0.5 * prox);
        }
        if (c.glow()) { c.glowAt([cx, Math.max(0.05, top), 0.2], 1.4, PALE, 0.12 * prox); c.glowAt([cx, Math.max(0.05, top) + 0.02, 0.2], 0.45, VIOLET, 0.35 * prox); }
      }
    },
  });

  // ---------------------------------------------------------------- Borrowed Ground: a wall, a bridge
  const WALL_Z = [-1.5, -0.5, 0.5, 1.5], WALL_KIND = ['stone', 'dirt', 'grass'];
  scenes.push({
    id: 'borrowed', name: 'Borrowed Ground', kind: 'Core move, Level 3', length: 116,
    cam: { target: [3.8, 1.3, 0.3], yaw: -Math.PI / 2 - 0.42, pitch: 0.25, dist: 11.5 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['wall', 'Tap: a wall'], ['bridge', 'Hold: a bridge']] }],
    stage(c, opt) { if (opt.v === 'bridge') ravine(c, 3, 8.6); },
    about: 'Tap: a shard flies to the ground ahead and cuts a seam lying flat on it (rule 3: the seam on the ground is the telegraph), the old world\'s light inside. Out of it rises a wall of the old world\'s own ground at that spot, stone, dirt and turf as its land is made there, each column pushing up through the seam with a violet glow where it crosses. Arrows strike it and answer with chips. After a while it sinks back through its seam, the seam closes and the shard flies home. Hold: a seam opens upright at the ravine\'s edge and the old world\'s ground is drawn out of it along the aim, a causeway pushing out row by row with a bright leading edge, and the bearer walks across.',
    beats: [[0, 'The hand sweeps down at the ground ahead'], [6, 'A shard flies to it'], [12, 'It cuts a seam lying flat on the ground'], [16, 'The old world\'s ground rises out of it'], [34, 'A wall: stone, dirt and turf'], [48, 'Arrows strike it'], [84, 'It sinks back through its seam'], [100, 'The seam closes; the shard flies home']],
    beatsBridge: [[0, 'The ravine ahead'], [6, 'A shard flies to the edge'], [12, 'A seam opens upright at the edge'], [18, 'The old world\'s ground is drawn out of it, row by row'], [44, 'A causeway across'], [58, 'The bearer walks across'], [104, 'Over']],
    beatsFor(opt) { return opt.v === 'bridge' ? this.beatsBridge : this.beats; },
    build: ['Borrowed Ground takes its blocks from the Overworld generator\'s own column at that spot, never ore, chests or anything that holds items', 'The blocks are real while they stand (they block arrows and feet) and are removed by the same paced job that raised them', 'The wall rises at the seam\'s own pace: the server places each row as the drawing shows it crossing the seam'],
    draw(c, t) {
      const bridge = this.opt.v === 'bridge', P = bridge ? [-0.6 + 0.12 * clamp(t - 58, 0, 66), 0, 0.2] : [0, 0, 0];
      const lift = smooth(2, 7, t) * (1 - smooth(52, 60, t)), walk = bridge && t > 58 && t < 112 ? 0.5 * Math.sin(t * 0.42) : 0;
      const pose = { raiseR: 0.2 + 0.8 * lift, raiseL: 0.2 - 0.5 * walk, spreadR: 0.05, lean: 0.12 * lift, legR: walk, legL: -walk };
      if (bridge && P[0] > 2.8) P[1] = 0.3;
      K.figure(c, 'hero', P, 0, pose);
      const from = slot(P, 0, pose, 0).mid, out = t >= 6 && t < 112;
      shardBody(c, P, 0, pose, t, { lv: 10, frac: 0.2, out: [out], glint: [fade(t - 112, 10, 0.5, 8)] });
      if (bridge) {
        const S = [2.85, 0.05, 0.2], L = 3.8, top = add(S, [0, 0, L / 2]);
        if (t >= 6 && t < 12) flyShard(c, k => arc(from, sub(S, [0, 0, L / 2]), 0.8)(easeOut(k)), (t - 6) / 6, t);
        else if (t >= 12 && t < 104) { const p = lerp(sub(S, [0, 0, L / 2]), top, smooth(12, 15, t)); sliver(c, sub(p, [0, 0, 0.18]), add(p, [0, 0, 0.12]), 0.04); }
        else if (t >= 104 && t < 112) flyShard(c, k => arc(top, from, 0.6)(k), (t - 104) / 8, t);
        seamPlan(c, S, [0, 0, 1], L, smooth(4, 10, t) * (1 - smooth(12, 14, t)), t);
        seam(c, S, [0, 0, 1], L, smooth(12, 17, t) * (1 - smooth(100, 104, t)), t, { seed: 6, maxW: 0.7, n: [-1, 0, 0.35] });
        snap(c, S, L, 104, t, 12);
        const ext = 6.2 * smooth(18, 44, t);
        for (let r = 0; r < 7; r++) {
          const a = r, b = Math.min(r + 1, ext);
          if (b <= a + 0.02) continue;
          const cx = 2.85 + (a + b) / 2, hx = (b - a) / 2;
          for (const z of [-0.8, 0.2, 1.2]) if (c.solid()) { c.box([cx, -0.2, z], hx, 0.38, 0.5, 0, 0, 0, DIRT, 1); c.box([cx, 0.24, z], hx * 1.005, 0.06, 0.505, 0, 0, 0, GRASS, 1); }
          if (c.glow() && b < r + 1 && ext < 6.19) { c.glowAt([2.85 + b, 0.2, 0.2], 1.3, VIOLET, 0.45); c.glowAt([2.85 + b, 0.2, 0.2], 0.5, WHITE, 0.6); }
        }
        return;
      }
      const S = [2.2, 0.03, 0], L = 4.4, e1 = [2.2, 0.05, -2.15], e2 = [2.2, 0.05, 2.15];
      if (t >= 6 && t < 12) flyShard(c, k => arc(from, e1, 0.8)(easeOut(k)), (t - 6) / 6, t);
      else if (t >= 12 && t < 104) { const p = lerp(e1, e2, smooth(12, 16, t)); sliver(c, sub(p, [0, 0, 0.18]), add(add(p, [0, 0.06, 0.12]), [0, 0, 0]), 0.04); }
      else if (t >= 104 && t < 112) flyShard(c, k => arc(e2, from, 0.6)(k), (t - 104) / 8, t);
      seamPlan(c, S, [0, 0, 1], L, smooth(4, 10, t) * (1 - smooth(12, 14, t)), t);
      seam(c, S, [0, 0, 1], L, smooth(12, 18, t) * (1 - smooth(100, 104, t)), t, { seed: 7, maxW: 0.75, n: UP });
      snap(c, S, L, 104, t, 13);
      WALL_Z.forEach((z, i) => {
        const k = easeOut(clamp((t - 16 - i * 1.2) / 14, 0, 1)) * (1 - smooth(84 + i, 98 + i, t)), off = -3 * (1 - k);
        WALL_KIND.forEach((kind, h) => { const y = h + 0.5 + off; if (y > -0.6) block(c, [2.2, y, z], kind); });
        if (c.glow() && k > 0.01 && k < 0.99) { c.glowAt([2.2, 0.08, z], 0.8, VIOLET, 0.55); c.glowAt([2.2, 0.08, z], 0.3, WHITE, 0.5); }
      });
      if (c.solid()) K.figure(c, 'skeleton', [11, 0, 0.3], Math.PI, { raiseL: 1.5 });
      for (const [t0, z, sd] of [[38, 0.35, 1], [56, -0.6, 2]]) {
        const A = [10.4, 1.5, 0.3], hit = [2.75, 1.4 + 0.15 * sd, z], d = sub(hit, A), t1 = t0 + len(d) / 0.8, sink = smooth(84, 90, t);
        if (t >= t0 && t < t1) arrowAt(c, lerp(A, hit, (t - t0) / (t1 - t0)), d);
        else if (t >= t1) arrowAt(c, add(add(hit, mul(norm(d), 0.2)), [0, -1.4 * sink, 0]), sink > 0.5 ? [-0.3, -1, 0] : d);
        if (t >= t1) K.chips(c, hit, [1, 0, 0], t1, t, STONE, 8, sd);
        if (c.glow()) { const a = fade(t - t1, 8, 0.5, 7); c.glowAt(hit, 0.6, WHITE, 0.8 * a); c.ring(hit, [1, 0, 0], 0.15 + (t - t1) * 0.06, 0.05, 0, TAU, PALE, 0.7 * a); }
      }
    },
  });

  // ---------------------------------------------------------------- Exile
  const EX_Z = [3.0, 0, 0], EX_S = [3.95, 1.15, 0];
  scenes.push({
    id: 'exile', name: 'Exile', kind: 'Core move, Level 6', length: 130,
    cam: { target: [2.3, 1.2, 0], yaw: -Math.PI / 2 + 0.38, pitch: 0.2, dist: 9.5 },
    options: [{ key: 'v', label: 'Target', start: 0, values: [['foe', 'Tap: a foe'], ['shot', 'Sneaking: a shot']] }],
    about: 'Tap: a seam\'s plan glows behind the zombie, a shard flies round it and cuts the seam open, and the bearer shoves: a burst of broken glass from the palms throws the zombie back through the seam, the old world showing in its body as it goes, and the seam snaps shut on it. Where it was, a scar of violet light hangs with a ring that fills as its 3 seconds run out. Then the seam opens again and the zombie tumbles back out where it left, dazed, slivers of glass circling its head: for 3 seconds it can\'t jump or sprint. Sneaking: a small seam opens in front of the bearer, a skeleton\'s arrow flies into it and is gone; later the seam opens again and the arrow comes back out flying the other way, into the skeleton.',
    beats: [[0, 'A zombie comes in'], [4, 'A seam\'s plan glows behind it'], [6, 'A shard flies round it and cuts the seam open'], [16, 'The bearer shoves'], [22, 'Glass bursts on it, and it is thrown back through'], [28, 'Gone: the seam snaps shut'], [32, 'A scar of light hangs, its ring filling as the time runs'], [88, 'The seam opens again'], [94, 'The zombie tumbles out where it left'], [100, 'Dazed: it can\'t jump or sprint'], [108, 'The shard flies home']],
    beatsShot: [[0, 'A skeleton draws'], [8, 'Sneaking: a small seam opens in front'], [10, 'The arrow flies'], [21, 'Into the seam, and gone'], [24, 'It closes on it; a scar of light hangs'], [60, 'The seam opens again'], [64, 'The arrow comes back out, the other way'], [76, 'Into the skeleton']],
    beatsFor(opt) { return opt.v === 'shot' ? this.beatsShot : this.beats; },
    build: ['An exiled mob is kept where it was, hidden (no AI, no collision, not drawn), never removed, so nothing is lost if its chunk unloads', 'Bosses refuse it: the seam closes on them as a heavy cut instead', 'The scar\'s ring is the countdown: the same number the server waits on'],
    draw(c, t) {
      if (this.opt.v === 'shot') {
        const P = [0, 0, 0], crouch = smooth(4, 8, t) * (1 - smooth(80, 90, t));
        const pose = { raiseR: 0.4 + 1.0 * smooth(6, 10, t) * (1 - smooth(28, 34, t)), raiseL: 0.3, lean: 0.35 * crouch, legR: 0.4 * crouch, legL: -0.2 * crouch };
        K.figure(c, 'hero', P, 0, pose);
        shardBody(c, P, 0, pose, t, { lv: 10, frac: 0.2, out: [t >= 8 && t < 78], glint: [fade(t - 78, 10, 0.5, 8)] });
        const S = [1.25, 1.2, 0.05], L = 1.1, from = slot(P, 0, pose, 0).mid;
        if (t >= 8 && t < 12) flyShard(c, k => arc(from, sub(S, [0, L / 2, 0]), 0.3)(easeOut(k)), (t - 8) / 4, t);
        else if (t >= 12 && t < 70) sliver(c, add(S, [0, L / 2 - 0.15, 0]), add(S, [0, L / 2 + 0.15, 0]), 0.035);
        else if (t >= 70 && t < 78) flyShard(c, k => arc(add(S, [0, L / 2, 0]), from, 0.4)(k), (t - 70) / 8, t);
        seam(c, S, UP, L, smooth(12, 15, t) * (1 - smooth(23, 27, t)) + smooth(58, 62, t) * (1 - smooth(68, 72, t)), t, { seed: 8, maxW: 0.32 });
        snap(c, S, L, 27, t, 14); snap(c, S, L, 72, t, 15);
        if (c.glow() && t > 27 && t < 60) { c.glowAt(S, 0.3, VIOLET, 0.7); c.ring(S, camAxis(c, S), 0.28, 0.05, Math.PI / 2, Math.PI / 2 + TAU * smooth(27, 60, t), PALE, 0.9); }
        const SK = [12, 0, 0];
        if (c.solid()) K.figure(c, 'skeleton', SK, Math.PI, { raiseL: 1.5, hurt: fade(t - 76, 8, 0.5, 6), tumble: -0.3 * fade(t - 76, 12, 1, 9) });
        const A = [11.4, 1.45, 0], B = [1.25, 1.25, 0.05], t1 = 10 + len(sub(B, A)) / 0.9;
        if (t >= 10 && t < t1) arrowAt(c, lerp(A, B, (t - 10) / (t1 - 10)), sub(B, A));
        const back = [11.75, 1.3, 0], t2 = 64 + len(sub(back, B)) / 0.9;
        if (t >= 64 && t < t2) arrowAt(c, lerp(B, back, (t - 64) / (t2 - 64)), sub(back, B));
        else if (t >= t2) arrowAt(c, add(back, [0.25, 0, 0]), sub(back, B));
        shatter(c, back, [-1, 0, 0], 0.4, t2, t, 16);
        return;
      }
      const P = [0, 0, 0], shove = smooth(16, 20, t) * (1 - smooth(30, 40, t));
      const pose = { raiseR: 0.3 + 1.25 * shove + 0.9 * smooth(2, 6, t) * (1 - smooth(14, 18, t)), raiseL: 0.3 + 1.25 * shove, lean: 0.2 * shove, legR: 0.4 * shove, legL: -0.3 * shove };
      K.figure(c, 'hero', P, 0, pose);
      const from = slot(P, 0, pose, 0).mid, L = 2.4, bot = sub(EX_S, [0, L / 2, 0]), top = add(EX_S, [0, L / 2, 0]);
      shardBody(c, P, 0, pose, t, { lv: 10, frac: 0.25, out: [t >= 6 && t < 118], glint: [fade(t - 118, 10, 0.5, 8)] });
      if (t >= 6 && t < 12) flyShard(c, k => bez(from, [3.2, 2.6, 1.8], bot, easeOut(k)), (t - 6) / 6, t);
      else if (t >= 12 && t < 108) { const p = lerp(bot, top, smooth(12, 16, t)); sliver(c, sub(p, [0, 0.18, 0]), add(p, [0, 0.12, 0]), 0.04); }
      else if (t >= 108 && t < 118) flyShard(c, k => arc(top, from, 0.6)(k), (t - 108) / 10, t);
      seamPlan(c, EX_S, UP, L, smooth(4, 12, t) * (1 - smooth(12, 14, t)), t);
      seam(c, EX_S, UP, L, smooth(12, 17, t) * (1 - smooth(27, 30, t)) + smooth(88, 94, t) * (1 - smooth(104, 108, t)), t, { seed: 9, maxW: 0.65 });
      snap(c, EX_S, L, 30, t, 17); snap(c, EX_S, L, 108, t, 18);
      // the shove: a burst of glass from the palms
      if (t > 17 && t < 23) { const k = (t - 17) / 5; for (let i = 0; i < 6; i++) { const p = add(lerp([0.8, 1.35, 0], [2.7, 1.3, 0], easeOut(k)), [0, 0.3 * (hash(4, i) - 0.5), 0.4 * (hash(5, i) - 0.5)]); sliver(c, sub(p, [0.12, 0, 0]), add(p, [0.12, 0, 0]), 0.05, [0, 1, 0]); } }
      shatter(c, [2.72, 1.3, 0], [-1, 0, 0], 0.5, 22, t, 19);
      // the zombie: back through the seam, gone, back out dazed
      const goneK = smooth(22, 29, t), backK = smooth(94, 102, t), x = mixN(mixN(EX_Z[0] - 0.02 * Math.min(t, 16), 3.95, goneK), 3.1, backK);
      const zp = [x, 0, 0], daze = t > 98 ? 0.25 * Math.sin(t * 0.5) * (1 - smooth(118, 130, t)) : 0;
      const zpose = { raiseR: 1.5 - 0.8 * smooth(94, 100, t), raiseL: 1.45 - 0.8 * smooth(94, 100, t), legR: t < 16 ? 0.4 * Math.sin(t * 0.35) : 0, legL: t < 16 ? -0.4 * Math.sin(t * 0.35) : 0, roll: daze, headPitch: 0.3 * Math.abs(daze), hurt: fade(t - 22, 8, 0.5, 6) + fade(t - 95, 8, 0.5, 6), tumble: -0.35 * fade(t - 22, 8, 1, 6) + 0.3 * fade(t - 94, 10, 2, 8) };
      const gone = t > 24 && t < 96;
      if (!gone && (t < 24 || t > 99)) K.figure(c, 'zombie', zp, Math.PI, zpose);
      ghost(c, 'zombie', zp, Math.PI, zpose, (t > 22 && t < 30 ? 1 - smooth(24, 29, t) : 0) + (t > 93 && t < 102 ? smooth(93, 96, t) * (1 - smooth(99, 102, t)) : 0));
      if (c.glow() && t > 30 && t < 88) { c.glowAt(EX_S, 0.45, VIOLET, 0.6); c.glowAt(EX_S, 0.18, WHITE, 0.6); c.ring(EX_S, camAxis(c, EX_S), 0.5, 0.06, Math.PI / 2, Math.PI / 2 + TAU * smooth(30, 88, t), PALE, 0.9); }
      if (t > 98 && t < 128) for (let i = 0; i < 3; i++) { const a = t * 0.18 + i * TAU / 3, p = [x + 0.38 * Math.cos(a), 2.15, 0.38 * Math.sin(a)]; sliver(c, sub(p, [0, 0.08, 0]), add(p, [0, 0.08, 0]), 0.03, [Math.cos(a), 0, Math.sin(a)], 1 - smooth(118, 128, t)); }
    },
  });

  // ---------------------------------------------------------------- Other Self
  const OS_S = [0.35, 1.15, -1.6];
  scenes.push({
    id: 'otherself', name: 'Other Self', kind: 'Core move, Level 10', length: 130,
    cam: { target: [2.2, 1.2, -0.5], yaw: -Math.PI / 2 + 0.3, pitch: 0.22, dist: 9.8 },
    options: [{ key: 'v', label: 'Evolution', start: 0, values: [['self', 'Other Self'], ['old', 'Old Self (Level 23)']] }],
    about: 'A seam opens beside the bearer and their other-world self steps out of it: the same body with the old world\'s light on it. It draws its own shard blade and fights beside them for 10 seconds, copying their cuts: here both cut at the same tick, one zombie each. Then it walks back and folds into a seam. Old Self (an evolution at 23): the other self is who you were before the crossing, and each time it comes out it uses one move of the power the hole tore out of you. For a Space-Time user that is a stop: a clock spreads on the ground, its hand sweeps once and stops, and the zombies inside stand still. The bearer cuts them, and the hits hang in the stopped time until it runs again; then the glass falls and so do they.',
    beats: [[0, 'A seam\'s plan beside the bearer'], [8, 'It opens'], [12, 'The other self steps out, the old world\'s light on it'], [22, 'It draws its own shard blade and runs'], [36, 'Both cut at the same tick, copying each other'], [38, 'One zombie each'], [70, 'It walks back'], [100, 'And folds into a seam']],
    beatsOld: [[0, 'A seam\'s plan beside the bearer'], [12, 'The old self steps out'], [26, 'It raises a hand: the old power, once'], [28, 'A clock spreads on the ground round three zombies'], [34, 'Its hand stops: time stops inside it'], [36, 'The bearer runs in'], [48, 'And cuts all three: the glass hangs in the stopped time'], [80, 'Time runs again: the glass falls, and so do they'], [100, 'The old self folds back into a seam']],
    beatsFor(opt) { return opt.v === 'old' ? this.beatsOld : this.beats; },
    build: ['The other self is a fighting companion on the same ally AI as Peter, with the bearer\'s own skin and an old-world overlay', 'Copying a cut is one event sent to both: the same swing, the same tick', 'Old Self asks MimicryService for the bearer\'s old power, and plays one of its moves through that power\'s own art'],
    draw(c, t) {
      const old = this.opt.v === 'old', L = 2.4;
      seamPlan(c, OS_S, UP, L, smooth(2, 8, t) * (1 - smooth(8, 10, t)), t);
      seam(c, OS_S, UP, L, smooth(8, 13, t) * (1 - smooth(26, 30, t)), t, { seed: 21, maxW: 0.65 });
      snap(c, OS_S, L, 30, t, 22);
      const R = [OS_S[0] + 2.2, 1.15, -1.3];
      seam(c, R, UP, L, smooth(100, 104, t) * (1 - smooth(114, 118, t)), t, { seed: 23, maxW: 0.65 });
      snap(c, R, L, 118, t, 24);
      // the other self: out of the seam, then (Other Self) running to its zombie, (Old Self) raising a hand
      const ox = old ? mixN(0.35, 1.0, smooth(12, 20, t)) + mixN(0, 1.2, smooth(84, 100, t)) : mixN(0.35, 1.0, smooth(12, 20, t)) + 2.6 * smooth(22, 34, t) - 2.6 * smooth(70, 90, t) + 1.5 * smooth(90, 100, t);
      const run = !old && ((t > 22 && t < 34) || (t > 70 && t < 100)) ? 0.6 * Math.sin(t * 0.6) : 0;
      const OK = old
        ? [[0, { raiseL: 0.2 }], [26, { raise: 0.3 }], [30, { raise: 2.1, spread: 0.2, headPitch: -0.2 }], [44, { raise: 2.1, spread: 0.2 }], [56, { raise: 0.3 }], [130, {}]]
        : [[0, {}], [30, { raise: 0.6, spread: -0.3, lean: 0.1 }], [34, C2[0]], [39, C2[1]], [52, { raise: 0.3 }], [130, {}]];
      const O = [ox, 0, -1.55], oFade = smooth(12, 16, t) * (1 - smooth(104, 110, t)), solidO = t > 15 && t < 105;
      const kfO = track(OK, t), gO = armGeo(O, kfO), poseO = Object.assign({}, gO.pose, run ? { legR: run, legL: -run, raiseL: -run } : {});
      if (solidO) { K.figure(c, 'hero', O, gO.yaw, poseO); otherLight(c, 'hero', O, gO.yaw, poseO); }
      ghost(c, 'hero', O, gO.yaw, poseO, (t > 11 && t < 17 ? smooth(11, 13, t) * (1 - smooth(15, 17, t)) : 0) + (t > 103 && t < 112 ? smooth(103, 105, t) * (1 - smooth(108, 112, t)) : 0));
      if (!old && oFade > 0.5) { const vel = sub(armGeo(O, track(OK, t + 0.6)).tip, armGeo(O, track(OK, t - 0.6)).tip); blade(c, gO.hand, gO.dir, len(vel) > 0.03 ? vel : add(fwd(0), UP), t, { k: smooth(22, 27, t) * (1 - smooth(64, 70, t)), n: 5, from: slot(O, gO.yaw, poseO, 0).mid }); }
      if (old) {
        const C = [4.0, 0, -0.5], r = 2.7 * easeOut(clamp((t - 28) / 6, 0, 1)), on1 = smooth(28, 30, t) * (1 - smooth(82, 92, t)), handA = -Math.PI / 2 + TAU * smooth(28, 34, t);
        if (c.glow() && on1 > 0.01) {
          const g0 = add(C, [0, 0.05, 0]);
          c.ring(g0, UP, r, 0.12, 0, TAU, PALE, 0.7 * on1); c.ring(g0, UP, r * 0.96, 0.04, 0, TAU, WHITE, 0.8 * on1);
          c.disc(g0, UP, r, VIOLET, 0.12 * on1, 0.05 * on1);
          for (let i = 0; i < 12; i++) { const a = i / 12 * TAU, w = 0.05; c.tri(flat(r * 0.98, a - w, 0.06, C), flat(r * 0.98, a + w, 0.06, C), flat(r * 0.78, a, 0.06, C), WHITE, 0.8 * on1, 0.8 * on1, 0.1 * on1); }
          c.tri(flat(0.12, handA - 1.4, 0.07, C), flat(0.12, handA + 1.4, 0.07, C), flat(r * 0.85, handA, 0.07, C), WHITE, 0.9 * on1, 0.9 * on1, 0.3 * on1);
        }
        const stopped = t >= 34 && t < 80;
        const BK = [[0, {}], [36, { raise: 0.6, spread: -0.3, lean: 0.15 }], [46, C3[0]], [51, C3[1]], [66, { raise: 0.3 }], [130, {}]];
        const bx = 2.4 * smooth(36, 46, t) - 2.4 * smooth(66, 84, t);
        const brun = (t > 36 && t < 46) || (t > 66 && t < 84) ? 0.6 * Math.sin(t * 0.6) : 0;
        fighter(c, [bx, 0, 0.3], BK.map(([tt, kf]) => [tt, Object.assign({ legR: brun, legL: -brun }, kf)]), t, { body: { lv: 20, frac: 0.25, out: t > 36 && t < 72 ? [1, 1, 1, 1, 1, 1, 1] : [] }, blade: smooth(36, 41, t) * (1 - smooth(66, 72, t)), n: 7 });
        [[3.6, -1.3], [4.4, -0.3], [3.7, 0.6]].forEach(([zx, zz], i) => {
          const clk = held(t, 34, 80);
          zombie(c, [zx - 0.02 * clk, 0, zz], Math.PI + 0.3 * (i - 1), t, { clock: clk, still: stopped, hits: [[80, 1.1, true]], over: 14, glassed: stopped ? 0.8 : 0, seed: i });
          shatter(c, [zx - 0.45, 1.3, zz], [-1, 0, 0], 0.45, 49, held(t, 51, 80), 60 + i);
        });
        return;
      }
      const PK = [[0, {}], [26, { raise: 0.6, spread: -0.3, lean: 0.1 }], [34, C2[0]], [39, C2[1]], [52, { raise: 0.3 }], [130, {}]];
      fighter(c, [0, 0, 0.3], PK, t, { body: { lv: 10, frac: 0.2, out: t > 24 && t < 66 ? [1, 1, 1, 1, 1] : [], glint: [1, 1, 1, 1, 1].map(() => fade(t - 66, 10, 0.5, 8)) }, blade: smooth(24, 29, t) * (1 - smooth(60, 66, t)) });
      zombie(c, [4.75, 0, -1.6], Math.PI, t, { hits: [[38, 1.0, true]], over: 14, seed: 1 });
      zombie(c, [2.2, 0, 0.6], Math.PI, t, { hits: [[38, 1.0, true]], over: 14, seed: 2, armour: { helmet: true } });
      shatter(c, [4.47, 1.3, -1.6], [-1, 0, 0], 0.45, 38, t, 25); shatter(c, [1.92, 1.3, 0.6], [-1, 0, 0], 0.45, 38, t, 26);
    },
  });
  const flat = (r, a, y = 0, at = [0, 0, 0]) => [at[0] + Math.cos(a) * r, at[1] + y, at[2] + Math.sin(a) * r];

  // ---------------------------------------------------------------- Doorway (Signature, Level 10)
  const DOOR_A = [2.6, 1.35, 0.4], DOOR_B = [13.6, 5.4, -6];
  scenes.push({
    id: 'doorway', name: 'Doorway', kind: 'Signature, Level 10', length: 140,
    cam: { target: [7, 2.6, -2.6], yaw: -Math.PI / 2 + 0.3, pitch: 0.26, dist: 16.5 },
    stage(c) { if (c.solid()) { c.box([14.5, 1.94, -6], 2, 1.94, 2, 0, 0, 0, STONE, 1); c.box([14.5, 3.94, -6], 2.01, 0.06, 2.01, 0, 0, 0, GRASS, 1); } },
    about: 'Two seams anywhere the bearer can see, up to 48 blocks apart, joined as one door for 30 seconds. Two shards fly, one to the ground ahead and one far up onto a ledge, and cut a seam at each; their rims pulse together, one heartbeat for both. A friend sprints into the near one and comes out of the far one still running, at the same speed; then the bearer walks through. Anyone and anything goes through and keeps its speed. When it ends both close and their shards fly home.',
    beats: [[0, 'Two seams\' plans: one ahead, one far up on the ledge'], [4, 'Two shards fly'], [10, 'The near seam opens'], [16, 'And the far one: their rims pulse as one'], [24, 'A friend sprints at the near one'], [46, 'In, and straight out of the far one, still running'], [64, 'The bearer walks through'], [86, 'And out, up on the ledge'], [112, 'Both close'], [118, 'The shards fly home']],
    build: ['The two seams are one door: one entity with two ends, so its rims share one pulse and a crossing flashes both', 'A crossing keeps velocity and turns it to the far seam\'s facing, for players, mobs, items and projectiles', 'A Doorway\'s far end needs sight of the spot when it is cut, like a ranged cast'],
    draw(c, t) {
      const pulse = 0.25 * Math.max(fade(t - 45.5, 8, 0.5, 7), fade(t - 85.5, 8, 0.5, 7)), L = 2.8;
      // the bearer cuts both doors, later walks through
      const walkIn = t > 64 && t < 86, x = walkIn || t >= 86 ? 0.12 * clamp(t - 64, 0, 22) : 0, through = t >= 86;
      const P = through ? [13.6 + 0.07 * clamp(t - 86, 0, 14), 4, -5.85] : [x, 0, 0.4];
      const step = walkIn || (through && t < 100) ? 0.5 * Math.sin(t * 0.42) : 0, cut = fade(t - 3, 12, 3, 4);
      const pose = { raiseR: 0.2 + 1.4 * cut, raiseL: 0.2 - 0.5 * step, legR: step, legL: -step, headPitch: -0.25 * cut };
      if (!(t > 85 && t < 87)) K.figure(c, 'hero', P, 0, pose);
      const from = slot(P, 0, pose, 0).mid;
      shardBody(c, P, 0, pose, t, { lv: 10, frac: 0.25, out: [t >= 4 && t < 130, t >= 5 && t < 132], glint: [fade(t - 130, 10, 0.5, 8), fade(t - 132, 10, 0.5, 8)] });
      const ends = [[DOOR_A, 4, 10, 10, 116, 0], [DOOR_B, 5, 15, 16, 118, 1]];
      for (const [D, f0, f1, o0, cl, i] of ends) {
        const bot = sub(D, [0, L / 2, 0]), top = add(D, [0, L / 2, 0]), home = slot([0, 0, 0.4], 0, pose, 0).mid;
        seamPlan(c, D, UP, L, smooth(0, f1, t) * (1 - smooth(o0, o0 + 2, t)), t);
        seam(c, D, UP, L, smooth(o0, o0 + 5, t) * (1 - smooth(cl - 4, cl, t)), t, { seed: 31 + i, maxW: 0.8, pulse: pulse + 0.15 * Math.sin(t * 0.3) });
        snap(c, D, L, cl, t, 32 + i);
        if (t >= f0 && t < f1) flyShard(c, k => arc(home, bot, i ? 3.5 : 0.8)(easeOut(k)), (t - f0) / (f1 - f0), t);
        else if (t >= f1 && t < cl) { const p = lerp(bot, top, smooth(f1, f1 + 3, t)); sliver(c, sub(p, [0, 0.18, 0]), add(p, [0, 0.12, 0]), 0.04); }
        else if (t >= cl && t < cl + 14) flyShard(c, k => arc(top, from, 1.5)(k), (t - cl) / 14, t);
        if (c.glow() && pulse > 0.01) c.glowAt(D, 2.2, OLD_HAZE, pulse * 1.6);
      }
      // the friend: into A, out of B at the same speed
      const ft = t - 22, fx = -5 + 0.32 * ft, run = 0.65 * Math.sin(t * 0.7), pose2 = { legR: run, legL: -run, raiseR: -0.5 * run, raiseL: 0.5 * run, lean: 0.15 };
      if (ft > 0) {
        if (fx < DOOR_A[0] - 0.1) K.figure(c, 'ally', [fx, 0, 0.4], 0, pose2);
        else { const run2 = 0.32 * (ft - (DOOR_A[0] + 5) / 0.32), bx = DOOR_B[0] + Math.min(2.1, run2); K.figure(c, 'ally', [bx, 4, -6.2], 0, run2 > 2.1 ? { lean: -0.1 * fade(run2 - 2.1, 3, 0.3, 2.5) } : pose2); }
      }
    },
  });

  // ---------------------------------------------------------------- Shatterpoint and Splintered (Overcharge)
  const SP_WINS = [[44, 58], [88, 102]], SP_Z = [[3.4, 0.2], [-0.3, 3.3], [-3.2, -0.6], [0.6, -3.4]];
  const SP_KEYS = [[0, { raise: 0.25, raiseL: 0.25 }], [20, { raise: 0.6, raiseL: 0.6, spreadL: 1.1, spread: 1.1, headPitch: -0.25 }], [28, { raise: 0.6, spread: -0.3, lean: 0.12 }],
    [46, Object.assign({}, C1[0])], [51, Object.assign({}, C1[1])], [66, { raise: 1.1, yaw: 0.3 }],
    [88, Object.assign({}, C2[0], { yaw: Math.PI / 2 + 0.55 })], [95, Object.assign({}, C2[1], { yaw: Math.PI / 2 - 0.55 })], [120, { raise: 1.1, yaw: Math.PI / 2 }],
    [150, { raise: 1.0, raiseL: 1.0, spread: 1.0, spreadL: 1.0, lean: -0.25, yaw: Math.PI / 2, headPitch: -0.3 }], [172, { raise: 1.0, raiseL: 1.0, spread: 1.0, spreadL: 1.0, lean: -0.25, yaw: Math.PI / 2, headPitch: -0.3 }],
    [182, { raise: 0.5, raiseL: 0.5, lean: 0.25, yaw: Math.PI / 2, headPitch: 0.35 }], [205, { raise: 0.25, yaw: Math.PI / 2 }]];
  scenes.push({
    id: 'shatterpoint', name: 'Shatterpoint', kind: 'Overcharge, and Splintered', length: 205,
    cam: { target: [0, 1.2, 0], yaw: -Math.PI / 2 + 0.6, pitch: 0.32, dist: 11.5 },
    about: 'At full Fracture the shards ring, every one of them flickering under the skin and the cracks running between them. Pressing Drawing Cut and Step Aside together lets the cracked time go on purpose: Shatterpoint. A ring of glass panes stands round the bearer and they stand in both worlds at once, a second, old-world body moving a beat behind the first. Stutters come, and freeze every foe but never the bearer, who cuts them where they stand; every seam they cut stays open, and the glass of every hit hangs in the stopped time until it runs again. When it ends (8 seconds; the sketch shortens it) they\'re Splintered: every shard tears out of the blade and the skin, scatters and sticks in the ground round them, and time stops for everyone within 8 blocks for a second, the bearer too. Then the shards crawl home along the ground.',
    beats: [[0, 'Full Fracture: the shards ring, cracks between them'], [20, 'Shatterpoint: the panes stand round the bearer'], [24, 'In both worlds at once: an old-world body a beat behind'], [44, 'A stutter freezes every foe, never the bearer'], [48, 'A cut: the glass hangs in the stopped time; the seam stays open'], [58, 'Time runs: the glass falls, and so does the zombie'], [88, 'Another stutter, another cut'], [150, 'It ends: Splintered. Every shard tears out'], [154, 'They stick in the ground round the bearer; time stops for everyone within 8 blocks'], [172, 'Time runs again'], [176, 'The shards crawl home along the ground']],
    build: ['Shatterpoint drives the same world clock the stutters use: within its 8 blocks foes read the clock, and the bearer doesn\'t', 'The seams cut during it are kept in one list that Splintered closes at once', 'Splintered\'s shards are item-like markers in the ground: walking over one takes it back sooner than its crawl'],
    draw(c, t) {
      const P = [0, 0, 0], on1 = smooth(20, 26, t) * (1 - smooth(148, 152, t)), ring = Math.max(0, ...SP_WINS.map(([a, b]) => smooth(a, a + 1.5, t) * (1 - smooth(b, b + 4, t))));
      const stop = t >= 150 && t < 172, stopK = smooth(150, 152, t) * (1 - smooth(170, 174, t));
      const mt = held(t, 152, 172), wt = t - frozenBy(t, SP_WINS) - frozenBy(t, [[150, 172]]);
      const splinterHome = i => 176 + i * 2.2 + 10;
      const out = [0, 1, 2, 3, 4, 5, 6].map(i => t > 24 && t < splinterHome(i));
      const g = fighter(c, P, SP_KEYS, mt, { body: { lv: 20, frac: t < 150 ? 1 : 1 - smooth(176, 200, t), out, ring: t < 22 ? 1 : 0.3 * on1, glint: out.map((_, i) => fade(t - splinterHome(i), 10, 0.5, 8)) }, blade: t < 150 ? smooth(24, 30, t) : 0, n: 7, glassed: stopK });
      if (on1 > 0.01) { const echo = track(SP_KEYS, mt - 3), gp = armGeo(P, echo); ghost(c, 'hero', add(P, mv(rotY(-gp.yaw), [0, 0, 0.28])), gp.yaw, gp.pose, 0.5 * on1); }
      stutterRing(c, P, 2.3, Math.max(on1 * 0.55, ring), t, 51, 12);
      stutterRing(c, P, 6, stopK, t, 52, 22, 3.4);
      if (c.glow()) { for (const [a] of SP_WINS) c.glowAt(chest(P), 4, WHITE, 0.35 * fade(t - a, 4, 0.3, 3)); c.glowAt(chest(P), 6, WHITE, 0.6 * fade(t - 150, 6, 0.3, 5)); }
      // seams that stay open, all closed at once by Splintered
      [[44.5, 50.5, 1], [88.5, 94.5, 2]].forEach(([a, b, i]) => {
        const s = cutSeam(P, SP_KEYS, a, b);
        seam(c, s.at, s.u, s.L, smooth((a + b) / 2 - 1, (a + b) / 2 + 2, t) * (1 - smooth(150, 153, t)), t, { seed: 60 + i, maxW: 0.4 });
        snap(c, s.at, s.L, 153, t, 62 + i);
      });
      // the foes
      SP_Z.forEach(([zx, zz], i) => {
        const dir = norm([-zx, 0, -zz]), r0 = Math.hypot(zx, zz), r = Math.max(1.7, r0 - 0.03 * wt), Z = [-dir[0] * r, 0, -dir[2] * r];
        const hitAt = i === 0 ? 49 : i === 1 ? 92 : null, fallAt = i === 0 ? 58 : i === 1 ? 102 : null, frozen = SP_WINS.some(([a, b]) => t >= a && t < b) || stop;
        zombie(c, Z, yawTo(Z, P), t, { clock: wt, still: frozen || r <= 1.71, hits: fallAt ? [[fallAt, 1.0, true]] : [], over: 14, glassed: (frozen ? 0.8 : 0), seed: i });
        if (hitAt) shatter(c, add(chest(Z, 1.3), mul(dir, 0.3)), dir, 0.45, hitAt, held(t, hitAt + 2, fallAt), 70 + i);
      });
      // Splintered: the shards tear out, stick in the ground, and crawl home
      if (t >= 150) for (let i = 0; i < 7; i++) {
        const a = i / 7 * TAU + 0.4, G = [Math.cos(a) * (1.5 + 0.9 * hash(80, i)), 0.02, Math.sin(a) * (1.5 + 0.9 * hash(80, i))];
        const piece = add(g.hand, mul(g.dir, 0.06 + (i + 0.5) / 7 * 1.25)), home = slot(P, g.yaw, g.pose, i).mid, hk = splinterHome(i);
        if (t < 156) flyShard(c, k => arc(piece, G, 1.2)(easeOut(k)), (t - 150) / 6, t);
        else if (t < hk - 10) { const tilt = norm([Math.cos(a) * 0.5, 1, Math.sin(a) * 0.5]); sliver(c, sub(G, mul(tilt, 0.08)), add(G, mul(tilt, 0.26)), 0.04); if (c.glow()) c.glowAt(G, 0.35, VIOLET, 0.45); }
        else if (t < hk) flyShard(c, k => bez(G, lerp(G, [0, 0.05, 0], 0.7), home, k), (t - (hk - 10)) / 10, t);
      }
    },
  });

  // ---------------------------------------------------------------- Closing Seams (Signature, Level 25)
  const CS_C = [6, 0, 0], CS_Z = [[5.6, -0.4], [6.4, 0.3], [5.8, 0.7], [6.6, -0.6], [6.0, 0.0]];
  scenes.push({
    id: 'closingseams', name: 'Closing Seams', kind: 'Signature, Level 25', length: 120,
    cam: { target: [3.8, 1.3, 0], yaw: -Math.PI / 2 + 0.55, pitch: 0.32, dist: 13 },
    about: 'Every shard leaves the body at once, arcing out over a crowd, and each cuts a seam round it: a cage of seams with the old world showing through them all, its warm light filling the middle. The foes inside turn, looking for a way out. The bearer closes a fist, and every seam closes at once: one flash, and a pane of glass breaks on every foe inside as they fall. The shards fly home.',
    beats: [[0, 'Both hands rise'], [8, 'Every shard leaves the body'], [18, 'Each cuts a seam round the crowd'], [26, 'A cage of seams, the old world through them all'], [50, 'A fist'], [52, 'Every seam closes at once'], [54, 'Glass breaks on every foe inside'], [62, 'The shards fly home']],
    build: ['A cage is a ring of ordinary seams placed by one paced job, so each opens as its shard arrives', 'The middle glows with the old world\'s light so the area reads before it closes (rule 3)', 'Closing hits everything inside the ring at once: one hit per foe, not one per seam'],
    draw(c, t) {
      const P = [0, 0, 0], up = smooth(0, 6, t) * (1 - smooth(48, 52, t)), fist = smooth(48, 52, t) * (1 - smooth(70, 80, t));
      const pose = { raiseR: 0.3 + 1.6 * up + 1.2 * fist, raiseL: 0.3 + 1.6 * up, spreadR: 0.3 * up, spreadL: 0.3 * up, lean: 0.1 * fist, headPitch: -0.15 * up };
      K.figure(c, 'hero', P, 0, pose);
      const N = 7, out = [], glint = [];
      for (let i = 0; i < N; i++) {
        const a = i / N * TAU + 0.2, D = add(CS_C, [Math.cos(a) * 2.6, 1.3, Math.sin(a) * 2.6]), L = 2.6, bot = sub(D, [0, L / 2, 0]), top = add(D, [0, L / 2, 0]);
        const f0 = 8 + i, f1 = f0 + 9, home = slot(P, 0, pose, i).mid, back = 60 + i * 1.5;
        out.push(t >= f0 && t < back + 10); glint.push(fade(t - back - 10, 10, 0.5, 8));
        seamPlan(c, D, UP, L, smooth(f0, f1, t) * (1 - smooth(f1, f1 + 2, t)), t);
        seam(c, D, UP, L, smooth(f1, f1 + 5, t) * (1 - smooth(52, 54.5, t)), t, { seed: 90 + i, maxW: 0.55 });
        snap(c, D, L, 54.5, t, 91 + i);
        if (t >= f0 && t < f1) flyShard(c, k => arc(home, bot, 2.5)(easeOut(k)), (t - f0) / (f1 - f0), t);
        else if (t >= f1 && t < 54) { const p = lerp(bot, top, smooth(f1, f1 + 3, t)); sliver(c, sub(p, [0, 0.18, 0]), add(p, [0, 0.12, 0]), 0.04); }
        else if (t >= back && t < back + 10) flyShard(c, k => arc(top, home, 1.6)(k), (t - back) / 10, t);
      }
      shardBody(c, P, 0, pose, t, { lv: 20, frac: 0.3 + 0.4 * smooth(10, 50, t) * (1 - smooth(60, 100, t)), out, glint });
      const cage = smooth(20, 28, t) * (1 - smooth(52, 55, t));
      if (c.glow()) { c.glowAt(add(CS_C, [0, 1.2, 0]), 3.4, OLD_HAZE, 0.22 * cage); c.disc(add(CS_C, [0, 0.04, 0]), UP, 2.6, OLD_HAZE, 0.25 * cage, 0.1 * cage); c.glowAt(add(CS_C, [0, 1.2, 0]), 5, WHITE, 0.9 * fade(t - 54, 8, 0.3, 7)); }
      CS_Z.forEach(([zx, zz], i) => {
        const look = Math.sin(t * 0.08 + i * 1.7) * 1.2 * smooth(20, 30, t);
        const Z = [zx, 0, zz], dir = norm(sub([zx, 0, zz], CS_C));
        zombie(c, Z, yawTo(Z, P) + look, t, { still: t > 20, hits: [[55, 0.8, true]], over: 14, seed: i, dir: len(sub(Z, CS_C)) > 0.1 ? dir : [1, 0, 0], armour: { helmet: i % 2 === 0 } });
        shatter(c, chest(Z, 1.3), len(dir) ? add(dir, [0, 0.3, 0]) : UP, 0.45, 55, t, 100 + i);
      });
    },
  });

  // ---------------------------------------------------------------- Reforging: the whole sword (from Level 20)
  const GB_KEYS = [[0, { raise: 0.25 }], [8, { raise: 0.5, spread: -0.6, yaw: -0.3, lean: 0.05 }], [14, { raise: 2.2, spread: 0.1, yaw: 0, headPitch: -0.3 }], [44, { raise: 2.2, spread: 0.1, yaw: 0, headPitch: -0.3 }],
    [52, Object.assign({}, C3[0], { raise: 1.5 })], [58, Object.assign({}, C3[1], { raise: 1.5 })], [76, { raise: 1.7, yaw: -0.4 }], [110, { raise: 1.7, yaw: -0.4 }]];
  /** The blade's places filled with violet light at each Level the sword can be reformed (the rest are steel). */
  const LIGHT_AT = { 20: [3, 6], 30: [] };
  /** Which of the blade's nine places are light: those a Level lacks, plus any given as waymarks. */
  const lightsOf = (lv, extra = {}) => { const r = Array(9).fill(null); for (const i of LIGHT_AT[lv]) r[i] = 1; for (const [i, k] of Object.entries(extra)) r[i] = k; return r; };
  scenes.push({
    id: 'reforge', name: 'Reforging', kind: 'The whole sword, from Level 20', length: 110,
    cam: { target: [1.05, 2.0, 0.25], yaw: -Math.PI / 2 + 0.12, pitch: 0.02, dist: 3.7 },
    options: [{ key: 'lv', label: 'Level', start: 0, values: [[20, '20: seven shards'], [30, '30: all nine']] }],
    about: 'From Level 20, with the hilt in hand. The bearer draws the hilt from the hip and holds it up, and the shards leave the body one after another, flying to their places on it; each snaps on with a bright seam, and a sheen runs up the blade. At Level 20 seven of the nine come home and the two missing places fill with violet light; at 30 all nine are home, and the blade is whole but for its glowing cracks. While the sword is whole the stutters stop and the hilt hums, but the scars where the shards were glow empty: no dodge, no Exile, no Other Self. Its cuts are heavy and long, and the seams they leave last.',
    beats: [[0, 'The hilt is drawn from the hip'], [14, 'Held up: the shards leave the body'], [16, 'One after another they fly to their places'], [36, 'Each snaps on with a bright seam'], [42, 'The two missing places fill with violet light'], [46, 'A sheen runs up it; the hilt hums, and the stutters stop'], [52, 'One heavy stroke'], [56, 'A seam the length of the swing, through both: it lasts']],
    beatsFor(opt) {
      if (opt.lv !== 30) return this.beats;
      return this.beats.filter(b => b[0] !== 42).map(b => b[0] === 46 ? [46, 'Whole but for its glowing cracks: a sheen runs up it, the hilt hums, and the stutters stop'] : b);
    },
    build: ['The whole sword is the hilt item itself; its renderer draws each of the nine places as steel, violet light or cracked, from the item\'s state', 'Each shard snaps on at its own tick (one timing function for the art and the server), as Matter Assembly\'s pieces snap in', 'Whole is a stance on FightingStyles: the five keys change to the sword\'s moves, and the stutter clock pauses while it lasts'],
    draw(c, t) {
      const lv = this.opt.lv, P = [0, 0, 0], kf = track(GB_KEYS, t), g = armGeo(P, kf), N = 9, light = LIGHT_AT[lv];
      const steel = [...Array(N).keys()].filter(i => !light.includes(i)), nHome = steel.length, gap = 23.4 / nHome;
      const t0s = steel.map((_, j) => 14 + j * gap), done = t0s[nHome - 1] + 8;
      K.figure(c, 'hero', P, g.yaw, g.pose);
      shardBody(c, P, g.yaw, g.pose, t, { lv, frac: 0.2, out: t0s.map(x => t >= x), hilt: false });
      if (t < 8) { const at = K.bodyPoint(P, g.yaw, [3.6 * PX, 13.2 * PX, -4.7 * PX]); hilt(c, at, mv(rotY(-g.yaw), norm([-1, -0.42, -0.05]))); }
      else hilt(c, sub(g.hand, mul(g.dir, 0.2)), g.dir, { hum: smooth(done, done + 6, t) });
      const vel = sub(armGeo(P, track(GB_KEYS, t + 0.6)).tip, armGeo(P, track(GB_KEYS, t - 0.6)).tip), edge = len(vel) > 0.03 ? vel : UP;
      const grip = add(g.hand, mul(g.dir, 0.15)), away = Array(N).fill(false), lights = Array(N).fill(null);
      steel.forEach((i, j) => { away[i] = t < t0s[j] + 8; });
      for (const i of light) lights[i] = smooth(done - 2, done + 4, t);
      blade(c, grip, g.dir, edge, t, { n: N, len: 1.45, gap: 0.012, whole: true, away, light: lights, cracks: lv >= 30 ? 0.3 : 0.45 });
      const f = g.dir;
      let e = sub(edge, mul(f, dot(edge, f))); e = len(e) < 1e-4 ? basis(f)[0] : norm(e);
      const place = i => { const s = (i + 0.5) / N; return add(add(grip, mul(f, 0.06 + s * 1.45)), mul(e, -0.08 * s * s + 0.03)); };
      steel.forEach((i, j) => {
        const t0 = t0s[j], target = place(i), home = slot(P, g.yaw, g.pose, j).mid;
        if (t >= t0 && t < t0 + 8) flyShard(c, k => bez(home, add(lerp(home, target, 0.5), [0.6 * Math.cos(j * 1.3), 1.1, 0.6 * Math.sin(j * 1.3)]), target, easeOut(k)), (t - t0) / 8, t, 0.9);
        if (c.glow()) { const a = fade(t - t0 - 8, 8, 0.3, 7); if (a > 0) { c.glowAt(target, 0.45, WHITE, 0.9 * a); c.ring(target, f, 0.12 + (t - t0 - 8) * 0.05, 0.04, 0, TAU, VIOLET, 0.8 * a); } }
      });
      if (c.glow()) for (const i of light) { const a = fade(t - done + 1, 8, 0.4, 7); if (a > 0) c.glowAt(place(i), 0.42, VIOLET, 0.85 * a); }
      if (c.glow() && t > done + 2 && t < done + 10) { const k = (t - done - 2) / 8; c.glowAt(add(grip, mul(f, 0.1 + 1.4 * k)), 0.35, WHITE, 0.9 * Math.sin(Math.PI * k)); }
      // whole, its cut leaves a seam that lasts
      const sc = cutSeam(P, GB_KEYS, 52.5, 57.5);
      seam(c, sc.at, sc.u, sc.L, smooth(54, 57, t), t, { seed: 120, maxW: 0.5 });
      [[2.4, 0, -0.9], [2.6, 0, 0.9]].forEach((Z, i) => {
        zombie(c, Z, yawTo(Z, P), t, { hits: [[56 + i, 1.0, true]], over: 14, still: t > 56, seed: i, armour: { helmet: true, chest: i === 1 } });
        shatter(c, faceOf(P, Z, 1.4), [-1, 0, 0], 0.5, 56 + i, t, 130 + i);
      });
    },
  });

  // ---------------------------------------------------------------- Waymark: a shard left to mark a place
  const WM_KEYS = [[0, { raise: 1.3 }], [8, { raise: 2.0, headPitch: -0.2 }], [13, { raise: 0.95, lean: 0.25, headPitch: 0.45 }], [32, { raise: 0.95, lean: 0.25, headPitch: 0.45 }],
    [40, { raise: 1.35, lean: 0.05 }], [54, { raise: 1.35 }], [62, { raise: 0.5, yaw: -Math.PI / 2 }], [100, { raise: 0.5, yaw: -Math.PI / 2 }]];
  const WM_HAND = armGeo([0, 0, 0], track(WM_KEYS, 20)).hand, WM_AT = [WM_HAND[0], 0, WM_HAND[2]];
  scenes.push({
    id: 'waymark', name: 'Waymark', kind: 'The whole sword, from Level 20', length: 100,
    cam: { target: [0.6, 0.95, 0.1], yaw: -Math.PI / 2 + 0.55, pitch: 0.18, dist: 5.4 },
    about: 'A place is marked by leaving a shard of the blade there. The bearer drives the whole sword point first into the ground and holds it there; drawing it out, its point stays standing in the ground, humming, with a little of the old world\'s light round its foot and a soft violet light above it that can be seen from far off. On the blade, the point\'s place fills with violet light. Only a few shards can be spared (proposed: one waymark at Level 20, two at 25, three at 30); a place of light cracks faster than steel, and while loose the bearer has one shard fewer until it is called home.',
    beats: [[0, 'The whole sword in hand'], [8, 'Raised, point down'], [13, 'Driven into the ground'], [20, 'Held there: the point parts from the blade'], [32, 'Drawn out: the point stays standing in the ground'], [36, 'Its place on the blade fills with violet light'], [46, 'The waymark hums where it stands'], [58, 'The bearer walks on; it stays, for a Worldcut to come back to']],
    build: ['A waymark is a record in saved data (owner, dimension, position); the standing shard is drawn from it, so a chunk unloading never loses one', 'Sneaking with the Waymark key calls one home from anywhere: the shard comes back within a minute, and its place turns to steel again', 'The light above it shows only to its owner and their friends, so it never leads strangers to a base'],
    draw(c, t) {
      const walk = t > 56 ? 0.06 * (t - 56) : 0, P = [0, 0, -walk], kf = track(WM_KEYS, t), step = t > 58 ? 0.5 * Math.sin(t * 0.42) : 0;
      kf.legR = step; kf.legL = -step;
      const g = armGeo(P, kf), planted = smooth(8, 13, t) * (1 - smooth(32, 38, t)), left = t >= 32;
      K.figure(c, 'hero', P, g.yaw, g.pose);
      shardBody(c, P, g.yaw, g.pose, t, { lv: 30, frac: 0.25, out: Array(9).fill(true), hilt: false });
      // the blade turns from the arm's line to straight down, its point in the ground
      const dir = norm(lerp(g.dir, [0, -1, 0], planted)), Lb = mixN(1.45, Math.max(0.5, g.hand[1] - 0.12), planted);
      hilt(c, sub(g.hand, mul(dir, 0.2)), dir, { hum: 1 });
      blade(c, g.hand, dir, fwd(g.yaw), t, { n: 9, len: Lb, gap: 0.012, whole: true, light: lightsOf(30, left ? { 8: smooth(34, 40, t) } : {}), cracks: 0.25 });
      // the point driven in: a pane breaks on the ground and the old world shows round its foot
      shatter(c, add(WM_AT, [0, 0.02, 0]), UP, 0.45, 13, t, 200, { pieces: 7 });
      seam(c, add(WM_AT, [0, 0.015, 0]), [1, 0, 0.35], 0.9, smooth(14, 22, t) * (0.6 + 0.4 * smooth(30, 40, t)), t, { n: UP, maxW: 0.24, seed: 210 });
      if (left) {
        sliver(c, add(WM_AT, [0, -0.04, 0]), add(WM_AT, [0, 0.6, 0]), 0.1, [1, 0, 0]);
        if (c.glow()) {
          const hum = smooth(32, 44, t), a = 0.85 + 0.15 * Math.sin(t * 0.3);
          for (let k = 0; k < 9; k++) c.glowAt(add(WM_AT, [0, 0.7 + 0.32 * k, 0]), 0.4 - 0.025 * k, VIOLET, 0.3 * (1 - k / 9) * hum * a);
          c.glowAt(add(WM_AT, [0, 0.6, 0]), 0.16, WHITE, 0.85 * hum);
          if (t > 40) { const ph = ((t - 40) / 24) % 1; c.ring(add(WM_AT, [0, 0.03, 0]), UP, 0.25 + 0.7 * ph, 0.06, 0, TAU, VIOLET, 0.55 * hum * (1 - ph)); }
        }
      }
    },
  });

  // ---------------------------------------------------------------- Worldcut: a door to a far place (from Level 20)
  const WC_KEYS = [[0, { raise: 0.7 }], [6, { raise: 2.75, headPitch: -0.1 }], [22, { raise: 2.75, headPitch: -0.1 }], [26.5, { raise: 0.45, lean: 0.22, headPitch: 0.15 }], [34, { raise: 0.7, lean: 0.05 }]];
  const WC_DOOR = [2.1, 1.55, 0], WC_L = 3.0;
  scenes.push({
    id: 'worldcut', name: 'Worldcut', kind: 'The whole sword, from Level 20', length: 116,
    cam: { target: [1.3, 1.5, 0.1], yaw: -0.55, pitch: 0.12, dist: 7.6 },
    options: [{ key: 'to', label: 'To', start: 0, values: [['mark', 'A waymark'], ['nether', 'The Nether']] }],
    about: 'With the whole sword, Step Aside\'s key becomes Worldcut. Held, the places the blade can reach ring the hand: the bearer\'s waymarks, in any dimension, and the new world\'s Nether and End once they have been there themselves. A silver plan line stands where the door will open. Released, one long downward cut tears a door onto that place, its own sky and light showing through, and it stays open for 10 seconds: anyone and anything walks through and keeps its speed. It costs the blade cracks, more the farther it reaches and most into another dimension; if the blade cracks through, it bursts back into the bearer.',
    beats: [[0, 'The whole sword in hand'], [6, 'Held: the places it can reach ring the hand, and a silver plan stands where the door will open'], [22, 'One long downward cut'], [26, 'A door onto the waymark, far away: its sky showing through'], [28, 'The blade takes new cracks'], [40, 'It stays open; a friend walks through'], [64, 'Then the bearer'], [100, 'Behind them it closes']],
    beatsFor(opt) {
      if (opt.to !== 'nether') return this.beats;
      return this.beats.map(b => b[0] === 26 ? [26, 'A door onto the Nether at the matching spot: its glow through it'] : b[0] === 28 ? [28, 'Into another dimension: many more cracks'] : b);
    },
    build: ['The door is one entity with an end at each place, as Doorway is; across dimensions it uses the vanilla dimension change', 'Its view is a palette for the far place (sky, haze and ground from the biome there), never a rendered view of it', 'Cracks are Fracture on the steel: one gauge for both stances, drawn where the shards are'],
    draw(c, t) {
      const nether = this.opt.to === 'nether', V = nether ? NETHER_V : PEAKS_V;
      const bx = t > 64 ? 0.08 * (t - 64) : 0, bGone = bx > WC_DOOR[0] - 0.05, fx = -1.5 + 0.1 * (t - 30), fGone = fx > WC_DOOR[0] - 0.05;
      const crossB = 64 + (WC_DOOR[0] - 0.05) / 0.08, crossF = 30 + (WC_DOOR[0] + 1.45) / 0.1;
      const open = smooth(25, 31, t) * (1 - smooth(100, 105, t)), pulse = 0.3 * Math.max(fade(t - crossF, 8, 0.5, 7), fade(t - crossB, 8, 0.5, 7));
      // the bearer: holds, cuts, then walks through
      const Pb = [bx, 0, 0.4], kf = track(WC_KEYS, t), step = t > 64 && !bGone ? 0.5 * Math.sin(t * 0.42) : 0;
      kf.legR = step; kf.legL = -step;
      const g = armGeo(Pb, kf);
      if (!bGone) {
        K.figure(c, 'hero', Pb, g.yaw, g.pose);
        shardBody(c, Pb, g.yaw, g.pose, t, { lv: 30, frac: 0.2, out: Array(9).fill(true), hilt: false });
        const vel = sub(armGeo(Pb, track(WC_KEYS, t + 0.6)).tip, armGeo(Pb, track(WC_KEYS, t - 0.6)).tip), edge = len(vel) > 0.03 ? vel : add(fwd(g.yaw), UP);
        hilt(c, sub(g.hand, mul(g.dir, 0.2)), g.dir, { hum: 1 });
        const grip = add(g.hand, mul(g.dir, 0.15));
        blade(c, grip, g.dir, edge, t, { n: 9, len: 1.45, gap: 0.012, whole: true, light: lightsOf(30, { 8: 1 }), cracks: 0.12 + (nether ? 0.6 : 0.3) * smooth(25, 29, t) });
        if (c.glow()) {
          // the cost: a flash of white down the steel as the new cracks open
          const k = (t - 25.5) / 5;
          if (k > 0 && k < 1) c.glowAt(add(grip, mul(g.dir, 0.1 + 1.4 * k)), 0.4, WHITE, 0.9 * Math.sin(Math.PI * k));
          // the choice: the places it can reach ring the hand while the key is held, the chosen one bright in its own light
          const ch = smooth(6, 10, t) * (1 - smooth(21, 24, t));
          if (ch > 0) for (let i = 0; i < 5; i++) {
            const a = i / 5 * TAU + 0.4, p = add(g.hand, [0.42 * Math.cos(a) * 0.4, 0.42 * Math.sin(a), 0.42 * Math.cos(a)]);
            c.glowAt(p, i === 0 ? 0.2 : 0.11, i === 0 ? V.haze : PALE, (i === 0 ? 0.95 : 0.45) * ch); c.glowAt(p, 0.04, WHITE, 0.9 * ch);
          }
        }
      }
      // the plan, then the door, facing the way they walk
      seamPlan(c, WC_DOOR, UP, WC_L, smooth(8, 20, t) * (1 - smooth(24, 27, t)), t);
      seam(c, WC_DOOR, UP, WC_L, open, t, { seed: 300, width: 0.95, vista: V, n: [-1, 0, 0], pulse });
      if (c.glow()) { c.glowAt([WC_DOOR[0], 0.1, 0], 1.6, V.sun, (nether ? 0.3 : 0.15) * open); c.glowAt(WC_DOOR, 2.0, V.haze, pulse * 1.4); }
      snap(c, WC_DOOR, WC_L, 105, t, 301);
      // a friend walks through first
      if (t > 30 && !fGone) { const s2 = 0.5 * Math.sin(t * 0.42 + 1); K.figure(c, 'ally', [fx, 0, -0.4], 0, { legR: s2, legL: -s2, raiseR: -0.4 * s2, raiseL: 0.4 * s2 }); }
    },
  });

  window.SKETCHES = { power: 'Worldwalking', scenes };
}
