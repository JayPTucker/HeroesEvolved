// Worldwalking's effect sketches (docs/worldwalking.md). Everything Worldwalking draws follows five rules, so it reads
// as one power:
//  1. No thin lines: shards are wedges of steel; a seam is an eye-shaped opening with a bright rim, never a line in the
//     air; a crack is a pane of broken glass, not a scratch.
//  2. The plan, then the cut: a seam first shows as a soft silver glow where it will open, then a shard flies there and
//     cuts it open, and stays in it, pinning it, until it is called home.
//  3. Areas are telegraphed by seams on the ground, lying flat and opening where the move will land.
//  4. What a cut strikes answers: a silver flash, a pane of broken glass on the struck face that falls away, and a
//     violet glint.
//  5. One place behind every seam: the same old land, in depth, from wherever you stand (kit.js draws it through each
//     opening, as the mod's breach view does). Anything in there is seen through every seam that looks its way.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX } = K;

  // ---------------------------------------------------------------- palette (one per power)
  // Blade silver, the violet of cracked time at every edge, and the old world's own light through every seam.
  const STEEL = [0.84, 0.88, 0.95], STEEL_D = [0.5, 0.55, 0.65], WHITE = [0.96, 0.98, 1], PALE = [0.8, 0.85, 1];
  const VIOLET = [0.66, 0.42, 1], VIOLET_D = [0.4, 0.2, 0.75];
  const OLD_TOP = [0.98, 0.66, 0.46], OLD_HAZE = [1, 0.9, 0.72], OLD_FAR = [0.62, 0.66, 0.52], OLD_LAND = [0.33, 0.48, 0.26], OLD_SUN = [1, 0.86, 0.55];
  const GRASS = rgb(0x5f9a40), DIRT = rgb(0x7a573a), STONE = rgb(0x7d7d80);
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
   * A seam (rules 1 and 5): an eye-shaped opening in the air along u, L long, open from 0 to 1, with the old land in depth
   * through it. In the solid pass it asks the renderer for a window; in the soft pass a violet shade runs round its inside
   * edge, so it reads by day; in the glow pass it gets a bright rim (white core, violet haze) and bright points at its tips.
   * It turns its face to the camera round its own long axis, unless o.n gives the way it faces. One lying on the ground
   * looks down on the land from its sky (o.off: how far down it lies).
   */
  function seam(c, at, u, L, open, t, o = {}) {
    if (open <= 0.003 || L <= 0.02) return;
    const a = o.alpha == null ? 1 : o.alpha;
    if (a <= 0.003) return;
    u = norm(u);
    let n = o.n ? norm(o.n) : null;
    if (!n) { const w = sub(c.camera(), at); n = sub(w, mul(u, dot(w, u))); n = len(n) < 1e-4 ? basis(u)[0] : norm(n); }
    const v = norm(cross(n, u)), seed = o.seed || 1, S = 22, W = open * (o.width || Math.min(L * 0.3, o.maxW || 0.9));
    const up = [], dn = [], prof = [];
    for (let i = 0; i <= S; i++) {
      const s = -1 + 2 * i / S, h = i === 0 || i === S ? 0 : W * Math.pow(1 - s * s, 0.7) * (1 + 0.2 * (hash(seed, i) - 0.5)), m = add(at, mul(u, s * L / 2));
      up.push(add(m, mul(v, h))); dn.push(sub(m, mul(v, h))); prof.push(Math.sin(Math.PI * i / S) ** 0.5);
    }
    const flat = Math.abs(n[1]) > 0.7, ext = Math.max(0.3, Math.abs(u[1]) * L / 2 + Math.abs(v[1]) * W);
    if (c.solid()) {
      if (c.hasLand && open > 0.04) c.windows.push({ at, n, fan: [at, ...up, ...dn.slice(1, S).reverse()], up, dn, off: flat ? o.off || [0, -15, 0] : o.off });
      return;
    }
    // a hair in front of the opening, so its light never flickers against it
    const front = mul(mul(n, dot(n, sub(c.camera(), at)) < 0 ? -1 : 1), 0.02);
    for (const E of [up, dn]) for (let i = 0; i <= S; i++) E[i] = add(E[i], front);
    if (c.soft()) {
      for (const E of [up, dn]) {
        for (let i = 0; i < S; i++) { const q = p => lerp(p, add(add(at, front), mul(u, dot(sub(p, at), u))), 0.3); c.quad(E[i], q(E[i]), q(E[i + 1]), E[i + 1], VIOLET_D, 0.6 * a, 0, 0, 0.6 * a); }
        c.ribbonW(E, prof.map(p => 0.022 + 0.03 * p), VIOLET_D, prof.map(p => a * (0.5 + 0.45 * p)));
      }
      return;
    }
    const flick = (0.85 + 0.15 * Math.sin(t * 0.37 + seed * 1.7)) * (1 + (o.pulse || 0));
    const hz = prof.map(p => (0.05 + 0.07 * open) * (0.5 + 0.5 * p)), cr = prof.map(p => 0.014 + 0.014 * p);
    const ah = prof.map(p => Math.min(1, a * 0.75 * flick * (0.4 + 0.6 * p))), ac = prof.map(p => Math.min(1, a * flick * (0.5 + 0.5 * p)));
    for (const E of [up, dn]) { c.ribbonW(E, hz, VIOLET, ah); c.ribbonW(E, cr, WHITE, ac); }
    for (const e of [up[0], up[S]]) { c.glowAt(e, 0.2, VIOLET, 0.8 * a); c.glowAt(e, 0.08, WHITE, a); }
    c.glowAt(at, 0.7 * Math.max(ext, L / 2), OLD_HAZE, 0.07 * a * open);
  }
  /** The other seams, seen from inside the old land: this world's cool light through each, and its rim. */
  function backs(c, w) {
    for (const o of c.others) {
      if (o === w || o.cover || o.off || w.off) continue;
      const S = o.up.length - 1;
      if (c.soft()) for (let i = 0; i < S; i++) c.quad(o.up[i], o.dn[i], o.dn[i + 1], o.up[i + 1], [0.6, 0.72, 0.95], 0.4, 0.4, 0.4, 0.4);
      if (c.glow()) for (const E of [o.up, o.dn]) { c.ribbon(E, 0.12, VIOLET, 0.7, 0.7); c.ribbon(E, 0.028, WHITE, 0.9, 0.9); }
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
    const ctr = on(at, b, hash(seed, 99) * TAU, size * 0.12), brk = Math.max(0, age - (o.still == null ? 2 : o.still)), fa = a * (1 - smooth(life * 0.45, life, age));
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
      c.glowAt(at, size * 1.5 * (1 + age * 0.04), WHITE, 0.7 * a * (1 - age / 6));
      c.glowAt(at, size * 1.9, VIOLET, 0.6 * a * (1 - age / 13));
    }
  }
  /** A seam closing: a flash where it was and the small panes of its edges falling. */
  function snap(c, at, L, t0, t, seed = 1, a = 1) {
    const age = t - t0;
    if (c.solid() || age < 0 || age > 24) return;
    if (c.glow()) { c.glowAt(at, Math.min(0.95, 0.25 + 0.2 * L) * (1 + age * 0.05), WHITE, 0.2 * a * (1 - age / 5)); c.glowAt(at, Math.min(1.5, 0.4 + 0.3 * L), VIOLET, 0.45 * a * (1 - age / 12)); }
    shatter(c, at, camAxis(c, at), 0.16 + 0.08 * L, t0, t, seed, { pieces: 6, life: 20, flash: false, still: -3, alpha: 0.72 });
  }
  /** A sliver of Hiro's blade: a flat kite of steel from base to tip, w wide, lit by the sun, violet at its edges. */
  function sliver(c, base, tip, w, across, a = 1, col = STEEL) {
    const d = sub(tip, base), L = len(d);
    if (L < 1e-3 || a <= 0.003) return;
    const f = norm(d);
    let x = across ? sub(across, mul(f, dot(across, f))) : basis(f)[0];
    x = len(x) < 1e-4 ? basis(f)[0] : norm(x);
    const nr = cross(f, x), th = 0.014, m = add(base, mul(d, 0.34)), s1 = add(m, mul(x, w)), s2 = sub(m, mul(x, w));
    if (c.solid()) {
      const F = p => add(p, mul(nr, th)), B = p => sub(p, mul(nr, th));
      c.litFace(F(base), F(s1), F(tip), F(s2), col, 1); c.litFace(B(base), B(s2), B(tip), B(s1), col, 1);
      c.litFace(F(s1), B(s1), B(tip), F(tip), STEEL_D, 1); c.litFace(B(s2), F(s2), F(tip), B(tip), STEEL_D, 1);
      return;
    }
    // its silhouette from any side, so it reads edge-on
    if (c.soft()) { c.ribbonW([base, m, tip], [0.003, w * 0.7, 0.003], mixc(col, WHITE, 0.25), [0.95, 0.95, 0.95]); return; }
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
    sliver(c, sub(p, mul(f, 0.17 * s)), add(p, mul(f, 0.17 * s)), 0.055 * s);
    if (!c.glow()) return;
    const pts = [], w = [], wc = [], al = [];
    for (let i = 0; i <= 8; i++) { pts.push(path(Math.max(0, k - 0.3 * (1 - i / 8)))); w.push(0.11 * s * i / 8); wc.push(0.035 * s * i / 8); al.push(i / 8); }
    c.ribbonW(pts, w.map(x => x * 1.4), VIOLET, al.map(x => 0.6 * x)); c.ribbonW(pts, wc.map(x => x * 1.3), WHITE, al.map(x => 0.8 * x));
    c.glowAt(p, 0.28 * s, VIOLET, 0.5);
  }
  /** The shard that pins a seam open, at its end p, in line with it. */
  function pin(c, p, u, t) {
    const b = 0.02 * Math.sin(t * 0.25);
    sliver(c, add(p, mul(u, -0.24 + b)), add(p, mul(u, 0.16 + b)), 0.055);
    if (c.glow()) c.glowAt(p, 0.3, VIOLET, 0.5);
  }
  /** A seam left hanging: s ({ at, u, L }) opens at t0 with a shard pinning it, slams at t1, and the shard is at `to` by t2. */
  function hung(c, s, t0, t1, t2, to, t, o = {}) {
    const u = norm(s.u), e = add(s.at, mul(u, s.L / 2));
    seam(c, s.at, u, s.L, smooth(t0, t0 + 4, t) * (1 - smooth(t1 - 2.5, t1, t)), t, Object.assign({ maxW: 0.36 }, o));
    snap(c, s.at, s.L, t1, t, (o.seed || 1) + 50);
    if (t >= t0 && t < t1) pin(c, e, u, t);
    else if (t >= t1 && t < t2) flyShard(c, k => (o.path || arc(e, to, o.lift == null ? 0.4 : o.lift))(k), (t - t1) / (t2 - t1), t, 1.2);
  }
  /** The same, cut by a shard sent from `from` at f0 to arrive at t0: its plan glows first (rule 2). */
  function sent(c, s, from, f0, t0, t1, t2, to, t, o = {}) {
    const u = norm(s.u), a = sub(s.at, mul(u, s.L / 2)), e = add(s.at, mul(u, s.L / 2));
    seamPlan(c, s.at, u, s.L, smooth(f0 - 2, t0, t) * (1 - smooth(t0, t0 + 3, t)), t);
    if (t >= f0 && t < t0) flyShard(c, k => arc(from, a, o.rise == null ? 0.6 : o.rise)(easeOut(k)), (t - f0) / (t0 - f0), t, 1.2);
    if (c.glow() && t >= t0 && t < t0 + 4) c.glowAt(lerp(a, e, (t - t0) / 4), 0.5, WHITE, 0.8);
    hung(c, s, t0, t1, t2, to, t, o);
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
  // Where the shards sit, in pixels: [part, from, to, face normal]. R and L in an arm's space (z outward on both arms), B in
  // the body's (x forward, z to the right). Where the blade's pieces went in: two in the sword arm and one over the heart
  // at Level 1; the upper arm and the collarbone at 10; across the chest and the other arm at 20; between the shoulders
  // at 30.
  const SLOTS = [
    ['R', [0.3, -9.4, 2.06], [-0.3, -5.8, 2.06], [0, 0, 1]],
    ['R', [2.06, -9.6, -0.3], [2.06, -6.4, 0.4], [1, 0, 0]],
    ['B', [2.34, 21.6, -0.5], [2.34, 17.8, -2.1], [1, 0, 0]],
    ['R', [0.2, -2.8, 2.3], [-0.2, 0.9, 2.3], [0, 0, 1]],
    ['B', [2.34, 23.2, 0.9], [2.34, 22.0, 3.6], [1, 0, 0]],
    ['B', [2.34, 23.2, -1.2], [2.34, 22.0, -3.7], [1, 0, 0]],
    ['L', [0.3, -9.1, 2.06], [-0.2, -5.6, 2.06], [0, 0, 1]],
    ['B', [-2.08, 21.6, 1.0], [-2.08, 18.8, 2.6], [-1, 0, 0]],
    ['B', [-2.08, 21.6, -1.0], [-2.08, 18.8, -2.6], [-1, 0, 0]],
  ];
  const COUNT = { 1: 3, 10: 5, 20: 7, 30: 9 };
  /** The blade's length in the hand with every shard home, by Level. */
  const LEN = { 1: 0.85, 10: 1.15, 20: 1.35, 30: 1.5 };
  // Where the skin mended in silver, like a broken cup mended with metal: [Level, part, points in pixels].
  const MENDS = [
    [1, 'R', [[-0.3, -5.8, 2.08], [0.5, -4.6, 2.08], [-0.2, -3.2, 2.3]]], [1, 'R', [[2.08, -6.4, 0.4], [2.08, -5.2, 1.2], [2.08, -4.1, 0.3], [2.2, -3.0, 0.9]]],
    [1, 'B', [[2.34, 21.6, -0.5], [2.34, 22.4, 0.5], [2.34, 22.9, 0.2]]], [1, 'B', [[2.34, 17.8, -2.1], [2.2, 16.6, -1.2], [2.2, 15.4, -2.2]]], [1, 'B', [[2.34, 19.4, -1.5], [2.3, 18.9, 0.4], [2.2, 17.7, 1.1]]],
    [10, 'R', [[-0.2, 0.9, 2.3], [0.6, 1.6, 2.3], [0.1, 2.1, 2.3]]], [10, 'R', [[-0.2, -3.2, 2.3], [0.5, -2.9, 2.3], [0.2, -2.6, 2.3]]], [10, 'B', [[2.34, 23.2, 0.9], [2.34, 22.5, 0.2], [2.34, 21.6, -0.5]]],
    [20, 'B', [[2.34, 23.2, -1.2], [2.34, 22.3, -1.0], [2.34, 21.6, -0.5]]], [20, 'L', [[-0.2, -5.6, 2.08], [0.5, -4.2, 2.08], [0.1, -2.8, 2.3], [-0.5, -1.2, 2.3]]],
    [30, 'B', [[-2.1, 21.6, 1.0], [-2.1, 22.6, 0.2], [-2.1, 21.6, -1.0]]], [30, 'B', [[-2.1, 18.8, 2.6], [-2.1, 17.0, 1.4], [-2.1, 15.2, 2.0]]], [30, 'B', [[-2.1, 18.8, -2.6], [-2.1, 17.2, -1.6], [-2.1, 15.6, -2.4]]],
  ];
  /** The mended skin: bands of silver with violet light in them, brighter on each heartbeat (beat, 0 to 1). */
  function mends(c, pos, yaw, pose, lv, beat) {
    if (c.solid()) return;
    for (const [at, part, pts] of MENDS) {
      if (at > lv) continue;
      const sd = part === 'L' ? -1 : 1, P = pts.map(p => part === 'B' ? K.bodyPoint(pos, yaw, [p[0] * PX, p[1] * PX, p[2] * PX], pose.lean || 0) : armPt(pos, yaw, pose, sd, [p[0] * PX, p[1] * PX, sd * p[2] * PX]));
      if (c.soft()) { c.ribbon(P, 0.05, STEEL_D, 0.9, 0.7); c.ribbon(P, 0.034, STEEL, 1, 1); }
      else if (beat > 0.01) c.ribbon(P, 0.09, VIOLET, 0.7 * beat, 0.5 * beat);
    }
  }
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
   * jagged stub. o.hum, 0 to 1: the violet light at its guard while the shards hang on it (the broken blade).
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
   * (o.ring, every shard cracked), the silver the skin mended in (brighter as the heart beats: o.beat), and with o.hilt the
   * hilt at the hip.
   */
  function shardBody(c, pos, yaw, pose, t, o = {}) {
    const lv = o.lv || 10, n = COUNT[lv] || 5, f = o.frac || 0, out = o.out || [];
    if (o.hilt) {
      const at = K.bodyPoint(pos, yaw, [3.6 * PX, 13.2 * PX, -4.7 * PX], pose.lean || 0);
      hilt(c, at, mv(rotY(-yaw), norm([-1, -0.42, -0.05])));
    }
    if (c.solid()) return;
    mends(c, pos, yaw, pose, lv, o.beat || 0);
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
   * 0 to 1; a piece not yet home flies in from o.from (o.away[i] instead says which are not home). o.askew:
   * no two pieces line up (the broken blade: on the hilt they never join). o.lost: how many places at the tip are empty because their shards are out in the world, so the
   * blade in the hand is the gauge. o.light[i], 0 to 1: nothing in that place but a point of violet light (a shard missing at
   * Level 20, or left as a waymark). o.cracks, 0 to 1: the blade's Fracture, as glowing cracks across the steel.
   */
  function blade(c, grip, dir, edge, t, o = {}) {
    const f = norm(dir);
    let e = sub(edge, mul(f, dot(edge, f)));
    e = len(e) < 1e-4 ? basis(f)[0] : norm(e);
    const N = o.n || 5, L = o.len || 1.25, gap = o.gap == null ? 0.05 : o.gap, k = o.k == null ? 1 : o.k, nr = cross(f, e), th = 0.013;
    const spine = s => add(add(grip, mul(f, (o.start || 0.06) + s * L)), mul(e, -0.08 * s * s));
    const W = s => 0.135 * (1 - 0.4 * s);
    for (let i = 0; i < N; i++) {
      const home = clamp(k * N - i, 0, 1), s0 = i / N + (i ? gap / L / 2 : 0), s1 = (i + 1) / N - gap / L / 2;
      if (i >= N - (o.lost || 0)) {
        if (c.glow() && i === N - o.lost) { c.glowAt(spine(s0), 0.16, VIOLET, 0.8); c.glowAt(spine(s0), 0.05, WHITE, 0.8); }
        continue;
      }
      let b0 = spine(s0), b1 = spine(s1), e0 = add(b0, mul(e, W(s0))), e1 = i === N - 1 ? add(b1, mul(e, W(s1) * 0.15)) : add(b1, mul(e, W(s1)));
      if (o.askew) {
        // out of true with the ones beside it, broken on a slant, and never quite still
        const h = j => (hash(i, j) - 0.5) * o.askew, by = add(add(mul(e, 0.05 * h(21) + 0.006 * Math.sin(t * 0.07 + i * 2.1)), mul(nr, 0.045 * h(22))), mul(f, 0.008 * Math.sin(t * 0.09 + i * 2.1))), turn = add(mul(e, 0.05 * h(23)), mul(nr, 0.05 * h(24)));
        b0 = add(add(b0, by), turn); b1 = sub(add(b1, by), turn); e0 = add(add(add(e0, by), turn), mul(f, i ? 0.07 * h(25) : 0)); e1 = sub(add(add(e1, by), mul(f, i < N - 1 ? 0.07 * h(26) : 0)), turn);
      }
      if (o.light && o.light[i] != null) {
        // a place with no shard is a gap, with a point of light in it: never a bridge of light that keeps the blade's shape
        const lk = o.light[i];
        if (lk > 0.003 && c.glow()) { const q = lerp(lerp(b0, e0, 0.5), lerp(b1, e1, 0.5), 0.5); c.glowAt(q, 0.13, VIOLET, 0.6 * lk); c.glowAt(q, 0.04, WHITE, 0.7 * lk); }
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
        if (i > 0) { const g = add(spine(i / N), mul(e, W(i / N) * 0.45)); c.glowAt(g, 0.1, VIOLET, 0.9); c.glowAt(g, 0.04, WHITE, 0.85); }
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
      blade(c, g.hand, g.dir, len(vel) > 0.03 ? vel : add(fwd(g.yaw), UP), t, { k: o.blade, n: o.n || 5, len: o.len, lost: o.lost, cracks: o.cracks, from: slot(P, g.yaw, g.pose, 0).mid });
    }
    return g;
  }
  /** The seam a cut leaves: along the tip's path from tick a to tick b. */
  function cutSeam(P, keys, a, b, bladeLen) {
    const p0 = armGeo(P, track(keys, a), bladeLen).tip, p1 = armGeo(P, track(keys, b), bladeLen).tip, d = sub(p1, p0);
    return { at: lerp(p0, p1, 0.5), u: norm(d), L: clamp(len(d) * 1.05, 0.8, 2.1) };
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
  /** Where the feet go for a figure turning over about its own middle (at: its middle). */
  const spun = (at, yaw, pose) => sub(at, mv(mm(mm(rotY(-yaw), rotX(pose.roll || 0)), rotZ(-(pose.tumble || 0))), [0, 0.95, 0]));
  /** An arrow stuck where it hit, or falling once what held it is gone. */
  const arrowAt = (c, tip, dir) => K.arrow(c, sub(tip, mul(norm(dir), 0.9)), dir);

  // ---------------------------------------------------------------- breaking into shards
  const SKIN_C = rgb(0xc89a78), SHIRT_C = rgb(0x23313f), LEGS_C = rgb(0x1b222b);
  /** Where piece i of a broken body belongs: a spot on the body at { pos, yaw }, or in a small cloud at { at, r }. */
  function bitAt(i, A) {
    if (A.at) return add(A.at, mul([hash(511, i) - 0.5, (hash(512, i) - 0.5) * 2, hash(513, i) - 0.5], A.r || 0.5));
    const y = 0.08 + 1.75 * hash(502, i), side = hash(503, i) < 0.5 ? -1 : 1, arm = y > 0.75 && y < 1.4 && hash(501, i) < 0.45;
    return K.bodyPoint(A.pos, A.yaw || 0, [(hash(505, i) - 0.5) * 0.24, y, arm ? side * (0.3 + 0.12 * hash(504, i)) : (hash(504, i) - 0.5) * 0.44]);
  }
  /** A body broken into shards on its way from A to B, k from 0 to 1: pieces of steel and of the bearer, turning as they fly. */
  function scatter(c, A, B, k, t, o = {}) {
    if (k <= 0 || k >= 1) return;
    for (let i = 0; i < (o.n || 64); i++) {
      const kk = clamp((k - 0.2 * hash(506, i)) / 0.8, 0, 1), a = bitAt(i, A), b = bitAt(i, B), y = hash(502, i);
      const out = norm([hash(507, i) - 0.5, hash(508, i) - 0.35, hash(509, i) - 0.5]), wide = (o.wide == null ? 0.75 : o.wide) * (0.4 + 0.8 * hash(510, i));
      const path = q => { const e = smooth(0, 1, q); return add(add(lerp(a, b, e), mul(out, wide * Math.sin(Math.PI * e))), [0, (o.lift || 0) * Math.sin(Math.PI * e), 0]); };
      const p = path(kk), d = sub(path(Math.min(1, kk + 0.05)), path(Math.max(0, kk - 0.05)));
      const f = len(d) < 1e-3 ? out : norm(add(norm(d), mul(out, 0.5 * Math.sin(t * 0.7 + i)))), s = 0.12 + 0.15 * hash(514, i);
      const col = i % 2 ? STEEL : y > 0.78 ? SKIN_C : y > 0.38 ? SHIRT_C : LEGS_C;
      sliver(c, sub(p, mul(f, s)), add(p, mul(f, s)), s * 0.6, null, 0.35, col);
      if (c.glow() && i % 3 === 1) { const pts = [0.16, 0.12, 0.08, 0.04, 0].map(q => path(Math.max(0, kk - q))); c.ribbonW(pts, [0, 0.02, 0.04, 0.05, 0.06], VIOLET, [0, 0.15, 0.3, 0.45, 0.6]); }
    }
  }
  /** Rule 4 for a body: the glass it leaves as it breaks apart, and the flash as it comes back together. */
  function breakAt(c, P, t0, t, seed) { shatter(c, chest(P, 1.0), camAxis(c, chest(P, 1.0)), 0.75, t0, t, seed, { pieces: 9, life: 18, flash: false }); formAt(c, P, t0, t); }
  function formAt(c, P, t0, t) { const a = fade(t - t0, 9, 0.5, 8); if (c.glow() && a > 0) { c.glowAt(chest(P, 1.05), 0.9, WHITE, 0.4 * a); c.glowAt(chest(P, 1.05), 1.6, VIOLET, 0.5 * a); } }
  /** The heart: two beats at t0 (light at the chest and a ring running out along the ground), 0 to 1 for the mended skin. */
  const beatK = (t, t0) => Math.max(fade(t - t0, 7, 0.5, 6), fade(t - t0 - 8, 7, 0.5, 6));
  function heart(c, P, t0, t, r = 6) {
    if (!c.glow()) return;
    for (const b of [0, 8]) {
      const e = t - t0 - b;
      if (e < 0 || e > 12) continue;
      const a = 1 - e / 12;
      c.glowAt(add(P, [0.14, 1.12, -0.08]), 0.5 + 0.05 * e, WHITE, 0.8 * a); c.glowAt(add(P, [0.14, 1.12, -0.08]), 1.2 + 0.1 * e, VIOLET, 0.6 * a);
      c.ring(add(P, [0, 0.05, 0]), UP, 0.4 + (r - 0.4) * easeOut(e / 12), 0.28, 0, TAU, VIOLET, 0.6 * a); c.ring(add(P, [0, 0.06, 0]), UP, 0.4 + (r - 0.4) * easeOut(e / 12), 0.06, 0, TAU, WHITE, 0.7 * a);
    }
  }
  const flat = (r, a, y = 0, at = [0, 0, 0]) => [at[0] + Math.cos(a) * r, at[1] + y, at[2] + Math.sin(a) * r];
  /** Something of this world seen from the old land: pale glass, its edges brighter. */
  function glassBox(c, at, h, a, edge = 0.06) {
    if (a <= 0.003) return;
    if (c.soft()) c.box(at, h[0], h[1], h[2], 0, 0, 0, PALE, 0.14 * a);
    if (!c.glow() || !edge) return;
    const P = (x, y, z) => add(at, [x * h[0], y * h[1], z * h[2]]);
    for (const [p, q] of [[[-1, -1, -1], [1, -1, -1]], [[-1, 1, -1], [1, 1, -1]], [[-1, -1, 1], [1, -1, 1]], [[-1, 1, 1], [1, 1, 1]], [[-1, -1, -1], [-1, 1, -1]], [[1, -1, -1], [1, 1, -1]], [[-1, -1, 1], [-1, 1, 1]], [[1, -1, 1], [1, 1, 1]], [[-1, -1, -1], [-1, -1, 1]], [[1, -1, -1], [1, -1, 1]], [[-1, 1, -1], [-1, 1, 1]], [[1, 1, -1], [1, 1, 1]]]) c.line(P(...p), P(...q), edge, PALE, 0.45 * a, 0.45 * a);
  }

  // ---------------------------------------------------------------- the lands behind the seams
  /** Blocky ground from a height at each column: tops, the sides that show, one block near and two far off. */
  function terrain(c, H, top, side, near = 28, far = 56) {
    if (!c.solid()) return;
    const cell = (x, z, s) => {
      const h = H(x + s / 2, z + s / 2), k = 0.88 + 0.2 * hash(x * 31 + 7, z * 17 + 3);
      c.litFace([x, h, z], [x, h, z + s], [x + s, h, z + s], [x + s, h, z], mul(top(x + s / 2, z + s / 2, h), k), 1);
      for (const [dx, dz, a, b] of [[-1, 0, [x, z], [x, z + s]], [1, 0, [x + s, z + s], [x + s, z]], [0, -1, [x + s, z], [x, z]], [0, 1, [x, z + s], [x + s, z + s]]]) {
        const g = H(x + s / 2 + dx * s, z + s / 2 + dz * s);
        if (g < h - 0.01) c.litFace([a[0], h, a[1]], [a[0], g, a[1]], [b[0], g, b[1]], [b[0], h, b[1]], mul(side(h), k), 1);
      }
    };
    for (let x = -near; x < near; x++) for (let z = -near; z < near; z++) cell(x, z, 1);
    for (let x = -far; x < far; x += 2) for (let z = -far; z < far; z += 2) if (x < -near || x >= near || z < -near || z >= near) cell(x, z, 2);
  }
  /** A square sun low over the land, far off along d, with its glow. */
  function lowSun(c, d, size, col) {
    const f = norm(d), at = mul(f, 88), b = basis(f), q = (x, y) => add(at, add(mul(b[0], x * size), mul(b[1], y * size)));
    if (c.solid()) c.quad(q(-1, -1), q(1, -1), q(1, 1), q(-1, 1), col, 1, 1, 1, 1);
    if (c.glow()) { c.glowAt(mul(f, 80), size * 5, col, 0.7); c.glowAt(mul(f, 80), size * 2.2, WHITE, 0.6); }
  }
  const OLD_SKY = [[0.4, 0.42, 0.78], [1, 0.74, 0.48], 2.1], OLD_TINT = [1.2, 0.93, 0.68];
  const TOWN = [13, -39];
  const brookX = z => -9 + 3.4 * Math.sin(z * 0.15);
  function oldH(x, z) {
    const r = Math.hypot(x - 2, z), town = 1 - smooth(11, 18, Math.hypot(x - TOWN[0], z - TOWN[1]));
    const peak = (px, pz, s, h0) => h0 * Math.max(0, 1 - Math.hypot(x - px, z - pz) / s) ** 1.3;
    const h = smooth(16, 54, r) * (3.6 + 2.8 * Math.sin(x * 0.1 + 0.8) + 2.4 * Math.sin(z * 0.12 + x * 0.05 + 2.1)) + peak(41, -52, 20, 17) + peak(50, -40, 15, 9) + peak(-22, -56, 18, 14);
    const w = Math.abs(x - brookX(z)) < 1.6;
    return w ? Math.min(-0.35, Math.round(h * 0.25) - 0.35) : Math.round(Math.max(0, mixN(h, 1, town) * smooth(1.6, 8, Math.abs(x - brookX(z)))));
  }
  /**
   * The old land: this same place in the world they left, on the evening they left it. A meadow with a brook, low hills all
   * round, trees, a low sun, and to the north a small town with its lamps lit. Things stand far enough off that a seam a
   * few blocks long shows sky, town and ground at once. hill: a rise on the meadow for the walk to climb.
   */
  function oldLand(c, hill) {
    const H = hill ? (x, z) => Math.max(oldH(x, z), hill(x, z)) : oldH, clear = (x, z) => Math.abs(x - brookX(z)) > 3 && Math.hypot(x - TOWN[0], z - TOWN[1]) > 14 && !(z < -4 && x > 0.42 * (9 - z) && x < 0.95 * (9 - z));
    terrain(c, H, (x, z, h) => h % 1 ? [0.5, 0.56, 0.86] : h > 15 ? [0.95, 0.93, 0.96] : h > 10 ? [0.6, 0.56, 0.56] : Math.hypot(x - TOWN[0], z - TOWN[1]) < 9 && hash(x, z) < 0.45 ? [0.62, 0.5, 0.36] : hash(x * 3, z * 5) < 0.03 ? [0.9, 0.78, 0.4] : [0.38, 0.55, 0.24], h => h > 5 ? [0.5, 0.52, 0.6] : [0.42, 0.36, 0.26], 28, 64);
    lowSun(c, [0.3, 0.1, -1], 4.6, [1, 0.95, 0.76]);
    if (c.solid()) for (let i = 0; i < 20; i++) {
      const a = hash(601, i) * TAU, r = 34 + 40 * hash(602, i), w = 2.5 + 4 * hash(603, i);
      c.box([Math.cos(a) * r, 21 + 8 * hash(604, i), Math.sin(a) * r], w, 0.5, w * 0.5, 0, 0, 0, [1, 0.86, 0.8], 1);
    }
    const tree = (x, z, s) => {
      if (!c.solid()) return;
      const y = H(x, z);
      c.box([x, y + s, z], 0.35, s, 0.35, 0, 0, 0, [0.36, 0.26, 0.17], 1);
      c.box([x, y + 2.1 * s, z], 1.6, 0.7, 1.6, 0, 0, 0, [0.25, 0.44, 0.19], 1); c.box([x, y + 2.1 * s + 1.2, z], 1.0, 0.6, 1.0, 0, 0, 0, [0.31, 0.51, 0.22], 1);
    };
    for (const [x, z, s] of [[-2.5, -20, 1.5], [4.5, -24, 1.6], [27, -13, 1.7], [24, -3, 1.6], [16, 17, 1.7], [-6, 19, 1.6], [-20, -9, 1.7], [-19, 7, 1.6]]) tree(x, z, s);
    for (let i = 0; i < 60; i++) { const a = hash(611, i) * TAU, r = 26 + 34 * hash(612, i), x = Math.floor(2 + Math.cos(a) * r) + 0.5, z = Math.floor(Math.sin(a) * r) + 0.5; if (clear(x, z)) tree(x, z, 1.3 + 0.7 * hash(613, i)); }
    // the town: houses round a green, a bell tower, lamps lit
    const lamp = (at, n, s = 0.4) => { const b = basis(n), q = (x, y) => add(at, add(mul(b[0], x * s), mul(b[1], y * s))); if (c.solid()) c.quad(q(-1, -1), q(1, -1), q(1, 1), q(-1, 1), [1, 0.9, 0.55], 1, 1, 1, 1); if (c.glow()) c.glowAt(add(at, mul(n, 0.2)), 1.7, [1, 0.7, 0.35], 0.7); };
    for (const [x, z, hx, hz, h, k] of [[5, -33, 1.9, 1.8, 1.25, 0], [10, -30, 2, 1.7, 1.2, 1], [16.5, -32, 1.8, 2, 1.4, 0], [22, -37, 2, 1.9, 1.25, 1], [3, -40, 2, 1.8, 1.3, 1], [8, -45, 2.1, 1.8, 1.5, 0], [17, -45, 1.9, 1.9, 1.25, 0]]) {
      const y = H(x, z);
      if (c.solid()) {
        c.box([x, y + h, z], hx, h, hz, 0, 0, 0, k ? [0.66, 0.5, 0.31] : [0.8, 0.76, 0.68], 1); c.box([x, y + 0.25, z], hx * 1.03, 0.35, hz * 1.03, 0, 0, 0, [0.48, 0.47, 0.47], 1);
        for (let r = 0; r < 4; r++) c.box([x, y + 2 * h + 0.2 + r * 0.4, z], hx * 1.12, 0.21, (hz * 1.12) * (1 - r * 0.25), 0, 0, 0, k ? [0.5, 0.2, 0.15] : [0.38, 0.26, 0.18], 1);
        c.box([x + hx * 0.6, y + 2 * h + 1.3, z], 0.28, 0.8, 0.28, 0, 0, 0, [0.5, 0.48, 0.47], 1);
      }
      for (const s of [-1, 1]) { lamp([x + s * hx * 0.5, y + h, z + hz + 0.04], [0, 0, 1]); lamp([x + s * (hx + 0.04), y + h, z], [s, 0, 0]); }
    }
    if (c.solid()) { const y = H(12, -38); c.box([12.5, y + 3, -38], 1.05, 3, 1.05, 0, 0, 0, [0.58, 0.57, 0.56], 1); c.box([12.5, y + 6.5, -38], 1.35, 0.25, 1.35, 0, 0, 0, [0.42, 0.28, 0.18], 1); c.box([12.5, y + 7.1, -38], 0.8, 0.5, 0.8, 0, 0, 0, [0.42, 0.28, 0.18], 1); }
    lamp([12.5, 6, -36.9], [0, 0, 1], 0.5);
    // sheep on the meadow
    if (c.solid()) for (const [x, z, a] of [[6.5, -13, 0.4], [9.6, -15.5, 2], [0.5, -14, 3.3], [13, 8, 1]]) { const f = fwd(a); c.box([x, 0.85, z], 0.6, 0.38, 0.42, -a, 0, 0, [0.95, 0.93, 0.9], 1); c.box([x + f[0] * 0.75, 1.15, z + f[2] * 0.75], 0.22, 0.24, 0.2, -a, 0, 0, [0.72, 0.6, 0.5], 1); for (const s of [-1, 1]) c.box([x + f[0] * 0.35 * s, 0.25, z + f[2] * 0.35 * s], 0.12, 0.25, 0.3, -a, 0, 0, [0.72, 0.6, 0.5], 1); }
  }
  /** A waymark's place: high snow, far away, under a clear sky. */
  function peaksLand(c) {
    terrain(c, (x, z) => Math.round(smooth(4, 40, Math.hypot(x - 3, z)) * (9 + 9 * Math.sin(x * 0.12 + 0.4) + 8 * Math.sin(z * 0.15 + x * 0.05))), (x, z, h) => h > -3 ? [0.93, 0.95, 1] : [0.6, 0.66, 0.74], h => h > 10 ? [0.72, 0.76, 0.84] : [0.52, 0.55, 0.62]);
    lowSun(c, [1, 0.55, -0.5], 6, [1, 0.98, 0.9]);
    if (c.solid()) for (let i = 0; i < 26; i++) { const a = hash(621, i) * TAU, r = 10 + 26 * hash(622, i), x = 3 + Math.cos(a) * r, z0 = Math.sin(a) * r, z = x > 4 && Math.abs(z0) < 7 ? z0 + 9 * (z0 < 0 ? -1 : 1) : z0, y = Math.round(smooth(4, 40, Math.hypot(x - 3, z)) * (9 + 9 * Math.sin(x * 0.12 + 0.4) + 8 * Math.sin(z * 0.15 + x * 0.05))); c.box([x, y + 1, z], 0.3, 1.4, 0.3, 0, 0, 0, [0.3, 0.22, 0.16], 1); for (let k = 0; k < 4; k++) c.box([x, y + 1.6 + k * 0.9, z], 1.7 - 0.4 * k, 0.32, 1.7 - 0.4 * k, 0, 0, 0, k % 2 ? [0.95, 0.97, 1] : [0.2, 0.36, 0.27], 1); }
  }
  /** The new world's Nether: dark red ground over a lava sea, pillars up into the haze. */
  function netherLand(c) {
    const H = (x, z) => { const h = 2.2 * Math.sin(x * 0.23 + 1) + 2.4 * Math.sin(z * 0.2 + x * 0.1 + 0.6), r = Math.hypot(x - 2, z); return r < 6 ? 0 : h < -1.2 ? -2 : Math.round(Math.max(0, h) * 1.6); };
    terrain(c, H, (x, z, h) => h < -1 ? [1.6, 0.72, 0.16] : hash(x, z) < 0.12 ? [0.5, 0.2, 0.18] : [0.42, 0.13, 0.13], () => [0.36, 0.1, 0.1]);
    if (c.solid()) for (let i = 0; i < 20; i++) { const a = hash(631, i) * TAU, r = 13 + 30 * hash(632, i), w = 1.2 + 2.2 * hash(633, i), x = 2 + Math.cos(a) * r, z0 = Math.sin(a) * r, z = x > 2 && Math.abs(z0) < 7 ? z0 + 8 * (z0 < 0 ? -1 : 1) : z0; c.box([x, 11, z], w, 14, w, 0, 0, 0, [0.3, 0.1, 0.11], 1); }
    if (c.glow()) for (let i = 0; i < 60; i++) { const a = hash(641, i) * TAU, r = 7 + 26 * hash(642, i), x = 2 + Math.cos(a) * r, z = Math.sin(a) * r; if (H(x, z) < -1) c.glowAt([x, -1.4, z], 2.6, [1, 0.45, 0.12], 0.4); }
  }

  // The cuts' key poses: a rising cut, a falling one, one across.
  const C1 = [{ raise: 0.35, spread: -0.55, yaw: -0.6, lean: 0.12, legR: 0.3, legL: -0.2 }, { raise: 2.5, spread: 0.2, yaw: 0.5, lean: -0.05, legR: 0.3, legL: -0.2 }];
  const C2 = [{ raise: 2.6, spread: 0.1, yaw: 0.55, lean: -0.05, legR: -0.2, legL: 0.3 }, { raise: 0.5, spread: -0.5, yaw: -0.55, lean: 0.15, legR: -0.2, legL: 0.3 }];
  const C3 = [{ raise: 1.45, spread: 0.3, yaw: 1.0, lean: 0.05, legR: 0.3 }, { raise: 1.5, spread: -0.2, yaw: -0.9, lean: 0.12, legR: 0.3 }];

  const scenes = [];
  /** A scene whose seams open on the old land (or its own), with the other seams seen from behind in there. */
  const scene = s => scenes.push(Object.assign({ land: c => oldLand(c), landSky: OLD_SKY, landTint: OLD_TINT }, s, { inLand(c, t, w) { backs(c, w); if (s.inLand) s.inLand.call(this, c, t, w); } }));

  // ---------------------------------------------------------------- You are the blade: the resource, the gauge, a growing body
  const SH_KEYS = [[0, {}], [14, { raise: 0.3 }], [24, { raise: 1.1, spread: 0.2, yaw: 0.1 }], [31, { raise: 0.35, spread: -0.45, yaw: -0.6, lean: 0.12, legR: 0.3, legL: -0.2 }], [37, { raise: 2.4, spread: 0.2, yaw: 0.45, legR: 0.3, legL: -0.2 }],
    [47, { raise: 1.7, spread: 0.45, yaw: 0.9, legR: 0.2 }], [52, { raise: 1.35, spread: -0.2, yaw: -0.7, lean: 0.1, legR: 0.2 }], [66, { raise: 1.25, yaw: -0.1 }], [98, { raise: 1.25, yaw: -0.1 }], [104, { raise: 1.9, yaw: 0.1, headPitch: -0.1 }], [122, { raise: 1.2 }], [136, {}], [160, {}]];
  scene({
    id: 'shards', name: 'You are the blade', kind: 'The resource, and a body that grows', length: 160, night: false,
    cam: { target: [0.75, 1.2, 0.05], yaw: -Math.PI / 2 - 0.55, pitch: 0.03, dist: 4.4 },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'The black hole forged the pieces of Hiro\'s blade into the bearer. The steel shows where it went in, two pieces in the sword arm and one over the heart, and the skin round it mended in silver, like a broken cup mended with metal. It spreads with Level: five pieces at 10, seven at 20, nine at 30. To cut, the pieces come out of the skin into the hand and close up as a blade, a finger\'s width apart, violet light in every gap. Each cut leaves one hanging in the air, holding a seam open, so the blade in the hand is the gauge: two seams out, and it is two pieces shorter. Called home, the shards fly back onto it and it is whole again.',
    beats: [[0, 'Steel in the arm and over the heart; the skin mended in silver'], [6, 'A heartbeat: light runs through the silver'], [14, 'The shards come out of the skin into the hand'], [24, 'They close up as a blade'], [34, 'A cut. One shard stays in the air, holding the seam open'], [48, 'A second cut'], [54, 'The blade is two pieces shorter: the sword is the gauge'], [64, 'Both seams open on the same land'], [100, 'Called home: the seams slam, the shards fly back onto the blade'], [112, 'Every piece home: a full edge'], [124, 'Back into the skin']],
    build: ['The skin\'s silver and the shards are drawn on the arm\'s and chest\'s own boxes (as Sunborn\'s veins are), so they follow every pose', 'The blade in the hand has a place for every shard; a place is empty while its shard is out, on every screen', 'The HUD\'s ring shows the same places, in the top-left row with the other powers\' rings'],
    draw(c, t) {
      const lv = this.opt.lv, n = COUNT[lv], P = [0, 0, 0], L = LEN[lv], k = smooth(14, 25, t) * (1 - smooth(124, 134, t));
      const cuts = [[32.5, 36, 35, 100, 109], [48.5, 51.5, 50, 102, 112]], lost = cuts.filter(x => t >= x[2] && t < x[4]).length, beat = Math.max(beatK(t, 6), beatK(t, 76));
      const g = fighter(c, P, SH_KEYS, t, { body: { lv, frac: 0.25 * smooth(36, 80, t) * (1 - smooth(110, 130, t)), beat, out: t > 15 && t < 132 ? Array(n).fill(1) : [], glint: Array(n).fill(fade(t - 132, 12, 0.5, 10)) }, blade: k, n, lost, len: L });
      cuts.forEach(([a, b, t0, t1, t2], i) => { const s = cutSeam(P, SH_KEYS, a, b, L); if (i === 0) s.at = add(s.at, [0.25, 0, -0.35]); else s.at = add(s.at, [0.45, -0.15, 0.1]); hung(c, s, t0, t1, t2, lerp(g.hand, g.tip, 0.9), t, { seed: 5 + i * 4, maxW: 0.42 }); });
      if (c.glow()) { const a = fade(t - 112, 10, 0.5, 8); c.glowAt(lerp(g.hand, g.tip, clamp((t - 112) / 6, 0, 1)), 0.5, WHITE, 0.9 * a); }
    },
  });

  // ---------------------------------------------------------------- One place behind every seam
  const OP_A = [1.0, 1.35, 0.55], OP_B = [6.6, 3.0, -0.9], OP_N = norm([-0.6, 0, 0.8]);
  const opShot = (t, t0) => {
    const from = [-4.6, 1.42, 0.7], z = [4.9, 1.5, 0.25], d1 = len(sub(OP_A, from)) / 1.0, mid = arc(OP_A, OP_B, -0.2), d2 = 26, d3 = 2.6, e = t - t0;
    if (e < 0) return null;
    if (e < d1) return { p: lerp(from, OP_A, e / d1), d: sub(OP_A, from), land: false };
    if (e < d1 + d2) { const k = (e - d1) / d2, path = j => bez(OP_A, [3.6, 1.3, -4.5], OP_B, j), q = path(k); return { p: q, d: sub(path(Math.min(1, k + 0.02)), path(Math.max(0, k - 0.02))), land: true, trail: [0.16, 0.12, 0.08, 0.04, 0].map(j => path(Math.max(0, k - j))) }; }
    if (e < d1 + d2 + d3) return { p: lerp(OP_B, z, (e - d1 - d2) / d3), d: sub(z, OP_B), land: false };
    return { p: z, d: sub(z, OP_B), land: false, hit: t0 + d1 + d2 + d3 };
  };
  scene({
    id: 'oneplace', name: 'One place behind every seam', kind: 'The rule the whole power is made of', length: 150, sway: 0.22,
    cam: { target: [1.0, 1.75, -0.2], yaw: -Math.PI / 2 + 0.3, pitch: 0.0, dist: 9.2 }, night: false,
    about: 'Every seam opens onto the same land: the world they left, the real one, at this same place, in the evening light of the day they left it. Move and it moves behind the opening as a real place would (the camera sways here so you can see it). So whatever goes in one seam can come out of another. Here a friend shoots into the near seam; the arrow flies on through the old land, seen through both, and comes out of the far one, behind the zombie. The bearer chooses which by looking at it: its rim brightens.',
    beats: [[0, 'Two seams, one land behind both'], [24, 'The bearer looks at the far one: its rim brightens'], [34, 'A friend shoots into the near seam'], [40, 'The arrow flies on through the old land'], [66, 'And out of the far seam, into the zombie\'s back'], [84, 'Another'], [120, 'Drag to look round behind them: it is one place']],
    build: ['One picture of the old land is taken round the bearer and drawn through every seam\'s own opening, as the mod\'s breach view does', 'What goes in keeps its speed and turns to the way the far seam faces', 'The seam looked at is chosen by the server from the bearer\'s aim, the same way Exile and Step Aside choose'],
    inLand(c, t) { for (const t0 of [34, 84]) { const s = opShot(t, t0); if (s && s.land) { arrowAt(c, s.p, s.d); if (c.glow()) { c.glowAt(s.p, 0.6, WHITE, 0.5); c.ribbonW(s.trail, [0, 0.05, 0.08, 0.1, 0.12], WHITE, [0, 0.15, 0.3, 0.5, 0.7]); } } } },
    draw(c, t) {
      const look = Math.max(fade(t - 24, 50, 3, 6), fade(t - 78, 44, 3, 6));
      seam(c, OP_A, UP, 2.2, 1, t, { seed: 3, maxW: 0.7, n: OP_N, pulse: 0.4 * Math.max(fade(t - 39.6, 8, 0.5, 7), fade(t - 89.6, 8, 0.5, 7)) });
      seam(c, OP_B, norm([0.15, 1, 0]), 2.3, 1, t, { seed: 8, maxW: 0.75, n: OP_N, pulse: 0.5 * look });
      pin(c, add(OP_A, [0, 1.1, 0]), UP, t); pin(c, add(OP_B, [0.17, 1.13, 0]), norm([0.15, 1, 0]), t);
      if (c.glow()) c.glowAt(OP_B, 1.8, PALE, 0.25 * look);
      const H = [-1.4, 0, -1.1], yaw = yawTo(H, OP_B) * 0.9, pose = { raiseR: 0.9, raiseL: 0.2, headPitch: -0.18 * look, spreadR: 0.05 };
      K.figure(c, 'hero', H, yaw, pose); shardBody(c, H, yaw, pose, t, { lv: 10, out: [1, 1, 1, 1, 1] });
      const g = armGeo(H, Object.assign({}, REST, { raise: 0.9, yaw, headPitch: 0 }));
      blade(c, g.hand, g.dir, UP, t, { n: 5, lost: 2, len: LEN[10] });
      const draw = Math.max(fade(t - 22, 14, 6, 2), fade(t - 72, 14, 6, 2));
      K.figure(c, 'ally', [-5.2, 0, 0.75], 0, { raiseR: 1.5, raiseL: 1.5 - 0.5 * draw, spreadL: -0.4 * draw, legR: 0.25, legL: -0.25 });
      if (c.solid()) c.box([-4.65, 1.38, 0.95], 0.03, 0.42, 0.03, 0, 0, 0, rgb(0x6b4a28), 1);
      const hits = [];
      for (const t0 of [34, 84]) { const s = opShot(t, t0); if (s && !s.land && !(s.hit && t0 === 34 && t > 100)) arrowAt(c, s.hit ? add(s.p, [-0.1 - 0.25 * easeOut((t - s.hit) / 8), t0 === 34 ? 0 : -0.2, 0]) : s.p, s.d); if (s && s.hit) hits.push(s.hit); }
      const h = hits.map((x, i) => [x, 0.3, i === 1]);
      zombie(c, [4.55, 0, 0.3], Math.PI, t, { hits: h, dir: [-1, 0, 0], fwd: true, still: true, armour: { helmet: true } });
      hits.forEach((x, i) => shatter(c, [4.85, 1.45, 0.25], [1, 0.3, 0], 0.4, x, t, 60 + i));
    },
  });

  // ---------------------------------------------------------------- The burden: your heart skips
  const HB = { low: { beats: [18, 98], wins: [[38, 48], [118, 128]], self: [] }, high: { beats: [18, 98], wins: [[38, 48], [118, 128]], self: [[38, 60], [118, 140]] } };
  const ARROW_FROM = [11.5, 1.5, -3.8], ARROW_TO = [-3.5, 0.12, 1.3];
  scene({
    id: 'heartbeat', name: 'Your heart skips', kind: 'The burden: time skips with it', length: 160,
    cam: { target: [1.9, 1.3, -0.2], yaw: -Math.PI / 2 + 0.45, pitch: 0.24, dist: 10.5 },
    options: [{ key: 'f', label: 'Shards', start: 0, values: [['low', 'Few cracked: foes freeze'], ['high', 'Most cracked: you freeze too']] }],
    about: 'Part of the bearer\'s heart is steel now, and the steel is cracked time. Every 20 to 40 seconds it skips, used or not. They hear it coming: two slow beats, light running out along the ground, and panes of glass gathering in the air for one second. Then foes within 6 blocks freeze for half a second, mid-step and mid-swing; arrows hang. Friends never do: here one walks straight through it. A cut that lands in that moment hits harder, so a good bearer waits for the beat. With more than half their shards cracked it catches the bearer too, and lets go of the foes first.',
    beats: [[0, 'Zombies come in; a friend walks by'], [18, 'Two slow beats: it is coming'], [22, 'Glass gathers in the air for one second'], [38, 'The beat is skipped: foes freeze, the arrow hangs, the friend walks on'], [42, 'A cut in that moment'], [48, 'Time runs: it lands far harder'], [98, 'Two beats again'], [118, 'And another']],
    beatsHigh: [[0, 'Most of the shards are cracked'], [18, 'Two slow beats'], [22, 'Glass gathers'], [38, 'Skipped: the foes freeze, and so does the bearer, mid-cut'], [48, 'The zombie is let go first'], [54, 'It lands its blow'], [60, 'Let go at last'], [98, 'And again'], [118, 'Caught again']],
    beatsFor(opt) { return opt.f === 'high' ? this.beatsHigh : this.beats; },
    build: ['One clock for the foes near the bearer: everything held reads it, so a skipped beat is a pause of that clock, never a slowness effect', 'It reuses part one\'s cracked time (TimeCrack): its hold and its glass sound', 'The warning is a sound first (two beats, only the bearer hears them full), so it works with the screen busy'],
    draw(c, t) {
      const high = this.opt.f === 'high', S = high ? HB.high : HB.low, P = [0, 0, 0], wt = t - frozenBy(t, S.wins), mt = t - frozenBy(t, S.self);
      const ring = winK(t, S.wins), me = high ? winK(t, S.self) : 0, gather = Math.max(...S.beats.map(b => smooth(b + 2, b + 19, t) * (t < b + 20 ? 1 : 0)));
      for (const b of S.beats) heart(c, P, b, t);
      const keys = high
        ? [[0, { raise: 0.3 }], [26, { raise: 0.6, spread: -0.4, yaw: -0.5, lean: 0.12 }], [34, C1[0]], [42, C1[1]], [56, { raise: 1.2, yaw: 0.1 }], [160, { raise: 1.2 }]]
        : [[0, { raise: 0.3 }], [24, { raise: 0.5, spread: -0.4, yaw: -0.5, lean: 0.12 }], [38, C1[0]], [43, C1[1]], [58, { raise: 1.2, yaw: 0.1 }], [160, { raise: 0.9 }]];
      const beat = Math.max(...S.beats.map(b => beatK(t, b)));
      fighter(c, P, keys, mt, { body: { lv: 10, frac: high ? 0.85 : 0.1, beat, out: [1, 1, 1, 1, 1] }, blade: 1, n: 5, len: LEN[10], cracks: high ? 0.9 : 0, glassed: me, hurt: high ? fade(t - 54, 8, 0.5, 6) : 0 });
      stutterRing(c, P, 3.4 + 2.4 * (1 - gather), gather * 0.8, t, 7, 16); stutterRing(c, P, 3.4, ring, t, 7, 16); stutterRing(c, P, 0.9, me, t, 41, 8, 1.8);
      if (c.glow()) for (const [a] of S.wins) c.glowAt(chest(P, 1.2), 4.5, WHITE, 0.5 * fade(t - a, 4, 0.3, 3.5));
      // the near zombie: struck in the held moment, thrown when time runs; or, with most shards cracked, first to be let go
      const zx = 2.15 + 0.045 * (32 - Math.min(wt, 32)), hitAt = high ? 64 : 48, swing = high ? fade(t - 50, 8, 4, 3) : 0;
      zombie(c, [zx - 0.4 * swing, 0, 0.1], Math.PI, t, { clock: wt, still: wt > 32, hits: [[hitAt, high ? 0.8 : 3.2, true]], over: high ? 12 : 16, lift: high ? 0 : 1.1, glassed: ring * (t < hitAt ? 1 : 0), pose: { raiseR: 1.5 + 0.9 * fade(wt - 34, 12, 5, 4), raiseL: 1.45 + 0.9 * fade(wt - 34, 12, 5, 4) } });
      shatter(c, [zx - 0.28, 1.35, 0.1], [-1, 0, 0], high ? 0.45 : 0.75, high ? 64 : 41, high ? t : held(t, 43, 48), 12);
      zombie(c, [6.9 - 0.035 * wt, 0, -1.6], Math.PI - 0.1, t, { clock: wt, seed: 2, glassed: ring });
      // a friend walks through it; an arrow hangs in it
      const ay = -3.2 + 0.045 * t, s = 0.45 * Math.sin(t * 0.4);
      K.figure(c, 'ally', [-1.7, 0, ay], Math.PI / 2, { legR: s, legL: -s, raiseR: -0.7 * s, raiseL: 0.7 * s });
      K.figure(c, 'skeleton', [12, 0, -4], yawTo([12, 0, -4], P), { raiseL: 1.5 });
      const d = sub(ARROW_TO, ARROW_FROM);
      for (const fire of [27, 95]) {
        const k = clamp((wt - fire) * 0.62 / len(d), 0, 1);
        if (wt >= fire && !(k >= 1 && wt > fire + 45)) { const tip = lerp(ARROW_FROM, ARROW_TO, k); arrowAt(c, k >= 1 ? add(ARROW_TO, mul(norm(d), 0.25)) : tip, d); if (c.glow() && ring > 0.05 && k < 1) { c.ring(tip, norm(d), 0.3, 0.05, 0, TAU, PALE, 0.7 * ring); c.glowAt(tip, 0.5, PALE, 0.4 * ring); } }
      }
    },
  });

  // ---------------------------------------------------------------- Drawing Cut
  const TAP = [[0, {}], [5, { raise: 0.6, spread: -0.3, yaw: -0.3, lean: 0.1 }], [9, C1[0]], [13, C1[1]], [22, C2[0]], [26, C2[1]], [40, { raise: 1.1, yaw: -0.2 }], [72, { raise: 1.1, yaw: -0.1 }], [78, { raise: 1.7, headPitch: -0.1 }], [94, { raise: 0.9 }], [110, {}]];
  const THROW = [[0, { raise: 0.5 }], [8, { raise: 2.5, spread: 0.3, yaw: 0.55, lean: -0.1, legR: -0.3, legL: 0.3 }], [12, { raise: 1.5, spread: -0.1, yaw: -0.35, lean: 0.2, legR: 0.45, legL: -0.35 }], [22, { raise: 1.4, yaw: -0.15, lean: 0.1, legR: 0.3, legL: -0.2 }], [44, { raise: 0.8 }], [110, { raise: 0.6 }]];
  const TH_S = [8.7, 4.35, -3.5], TH_N = norm([-0.75, 0, 0.66]);
  const DROP_B = [4.4, 2.7, -1.3], DROP_N = norm([0.12, 0, 1]);
  scene({
    id: 'drawingcut', name: 'Drawing Cut', kind: 'Core move, Level 1', length: 120,
    cam: { target: [2.3, 1.45, -0.2], yaw: -Math.PI / 2 + 0.42, pitch: 0.05, dist: 7.8 }, night: false,
    camFor(o) { return o.v === 'pit' ? { target: [3.6, 0.3, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.62, dist: 9 } : o.v === 'throw' ? { target: [4.3, 2.3, -1.4], yaw: -Math.PI / 2 + 0.36, pitch: 0.02, dist: 9.8 } : o.v === 'drop' ? { target: [3.2, 1.5, -0.2], yaw: -Math.PI / 2 + 0.2, pitch: 0.14, dist: 8.6 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: cut'], ['throw', 'Hold: throw a shard'], ['pit', 'Sneaking: a pit'], ['drop', 'In the air: drop through']] }],
    stage(c, opt) { if (opt.v === 'throw' && c.solid()) { c.box([9.5, 1.44, -4.2], 2.2, 1.44, 2.2, 0, 0, 0, STONE, 1); c.box([9.5, 2.94, -4.2], 2.21, 0.06, 2.21, 0, 0, 0, GRASS, 1); } },
    about: 'Tap: a draw-cut from a low stance that leaves a seam where the blade passed, held open by a shard; each one shortens the blade. A zombie that walks into a seam is cut on its edge. Hold: throw the shard instead. It flies up to 24 blocks and cuts a seam open where it lands, here up on a ledge, ready to step to or shoot out of. Sneaking: the cut goes along the ground and opens a pit, straight down into the old land\'s sky; whoever is standing there falls in. In the air: cut under your own feet, drop through the old land and come out of the seam you look at, keeping your speed.',
    beats: [[0, 'The shards close up in the hand'], [10, 'A rising cut: a seam, and one shard fewer'], [23, 'A falling cut: another'], [30, 'They hang there, the old land behind them'], [50, 'A zombie walks into one and is cut'], [80, 'Called home'], [92, 'The blade is full again']],
    beatsBy: {
      throw: [[0, 'The blade in hand; a ledge up ahead'], [8, 'Wound up'], [11, 'Thrown: one shard leaves the blade'], [21, 'It cuts a seam open where it lands'], [30, 'Up to 24 blocks away, and ready to step to']],
      pit: [[0, 'Three zombies come in'], [10, 'Sneaking: the shard skims the ground, its plan glowing under them'], [18, 'A pit opens: the old land, from high in its sky'], [22, 'They fall in'], [60, 'It slams shut']],
      drop: [[0, 'A leap'], [9, 'A cut under the feet'], [14, 'Down through it, falling through the old land\'s sky'], [24, 'Out of the seam they look at, at full speed'], [30, 'Feet first into a zombie']],
    },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['A cut\'s seam is laid along the tip\'s own path, from the same keyframes the pose uses', 'A pit looks down on the old land from its sky, so it reads as a hole from any side; foes in it fall slowly and are put back when it shuts', 'Dropping through keeps the speed of the fall and turns it to the way the far seam faces (a motion payload past 3.9 blocks a tick)'],
    inLand(c, t, w) {
      const v = this.opt.v, o = w.off || [0, 0, 0];
      if (v === 'pit') for (let i = 0; i < 3; i++) { const Z = pitZ(i, t); if (Z) K.figure(c, 'zombie', sub(Z.p, o), Z.yaw, Z.pose); }
      if (v === 'drop' && w.off) { const D = dropAt(t); if (D && D.land) { K.figure(c, 'hero', sub(D.p, o), 0, D.pose); shardBody(c, sub(D.p, o), 0, D.pose, t, { lv: 10 }); } }
      if (v === 'drop' && !w.off) { const D = dropAt(t); if (D && D.out) { K.figure(c, 'hero', D.p, D.yaw, D.pose); shardBody(c, D.p, D.yaw, D.pose, t, { lv: 10 }); } }
    },
    draw(c, t) {
      const P = [0, 0, 0], v = this.opt.v;
      if (v === 'tap') {
        const cuts = [[9.5, 12.5, 11, 80, 88], [22.5, 25.5, 24, 82, 91]], lost = cuts.filter(x => t >= x[2] && t < x[4]).length;
        const g = fighter(c, P, TAP, t, { body: { lv: 10, frac: 0.2, out: t > 1 && t < 108 ? [1, 1, 1, 1, 1] : [], glint: Array(5).fill(fade(t - 108, 10, 0.5, 8)) }, blade: smooth(0, 6, t) * (1 - smooth(100, 108, t)), n: 5, lost, len: LEN[10] });
        const zs = [[2.35, 0, -0.75], [2.45, 0, 0.95]], wx = 6.2 - 0.09 * clamp(t - 12, 0, 40);
        cuts.forEach(([a, b, t0, t1, t2], i) => { const s = cutSeam(P, TAP, a, b, LEN[10]); s.at = add(s.at, i ? [0.55, 0, 0.75] : [0.35, 0.05, -0.6]); s.L *= 1.05; hung(c, s, t0, t1, t2, lerp(g.hand, g.tip, 0.9), t, { seed: 11 + i, maxW: 0.46 }); });
        zombie(c, zs[0], Math.PI, t, { hits: [[12, 1.5, true]], over: 12, armour: { helmet: true } });
        zombie(c, zs[1], Math.PI, t, { hits: [[25, 1.5, true]], over: 12, seed: 1 });
        zombie(c, [wx, 0, 0.1], Math.PI, t, { hits: [[51, 1.4, true]], over: 14, seed: 2 });
        shatter(c, faceOf(P, zs[0], 1.35), [-1, 0, 0.3], 0.5, 12, t, 41); shatter(c, faceOf(P, zs[1], 1.3), [-1, 0, -0.3], 0.5, 25, t, 42); shatter(c, [2.4, 1.35, 0.15], [-1, 0, 0], 0.5, 51, t, 44);
        return;
      }
      if (v === 'throw') {
        const g = fighter(c, P, THROW, t, { body: { lv: 10, out: [1, 1, 1, 1, 1] }, blade: 1, n: 5, lost: t >= 11 ? 1 : 0, len: LEN[10] }), s = { at: TH_S, u: UP, L: 2.5 }, from = armGeo(P, track(THROW, 11), LEN[10]).tip;
        sent(c, s, from, 11, 21, 200, 210, from, t, { seed: 4, maxW: 0.75, n: TH_N, rise: 1.2 });
        if (c.glow()) { c.glowAt(g.tip, 0.5, WHITE, 0.7 * fade(t - 10, 6, 0.5, 5)); c.glowAt([TH_S[0], 3.05, TH_S[2]], 1.6, OLD_HAZE, 0.4 * smooth(21, 26, t)); }
        return;
      }
      if (v === 'pit') {
        const KY = [[0, { raise: 0.4 }], [7, { raise: 1.0, spread: -0.4, yaw: -0.7, lean: 0.55, legR: 0.7, legL: -0.5 }], [12, { raise: 0.75, spread: 0.35, yaw: 0.6, lean: 0.6, legR: 0.7, legL: -0.5 }], [30, { raise: 0.8, lean: 0.3, legR: 0.4, legL: -0.3 }], [60, { raise: 0.9 }], [120, { raise: 0.6 }]];
        const Pk = [0, -0.16 * smooth(2, 7, t) * (1 - smooth(28, 50, t)), 0];
        const g = fighter(c, Pk, KY, t, { body: { lv: 10, out: [1, 1, 1, 1, 1] }, blade: 1, n: 5, lost: t >= 11 && t < 72 ? 1 : 0, len: LEN[10] }), S = { at: [4.1, 0.03, 0], u: [1, 0, 0], L: 4.6 };
        sent(c, S, [1.2, 0.15, 0.3], 11, 18, 60, 72, g.tip, t, { seed: 6, maxW: 1.25, n: UP, rise: 0 });
        if (c.glow()) c.glowAt([4.1, 0.3, 0], 2.6, OLD_HAZE, 0.28 * smooth(18, 23, t) * (1 - smooth(56, 60, t)));
        for (let i = 0; i < 3; i++) { const Z = pitZ(i, t); if (Z && !Z.land) K.figure(c, 'zombie', Z.p, Z.yaw, Z.pose); }
        return;
      }
      // dropping through the floor
      const D = dropAt(t), S = { at: [0.35, 0.03, 0], u: [1, 0, 0], L: 2.7 };
      hung(c, S, 9, 34, 46, [6.5, 1.3, 0], t, { seed: 7, maxW: 0.8, n: UP });
      const B = { at: DROP_B, u: UP, L: 2.6 };
      seam(c, B.at, UP, B.L, 1 - smooth(44, 47, t), t, { seed: 9, maxW: 0.8, n: DROP_N, pulse: 0.4 * fade(t - 23, 8, 1, 6) }); snap(c, B.at, B.L, 47, t, 19); if (t < 47) pin(c, add(DROP_B, [0, 1.3, 0]), UP, t);
      if (D && !D.land) { K.figure(c, 'hero', D.p, D.yaw || 0, D.pose); shardBody(c, D.p, D.yaw || 0, D.pose, t, { lv: 10, out: [0, 1, 1] }); }
      if (c.glow() && t > 23 && t < 32) for (let i = 0; i < 5; i++) { const q = add(dropAt(t).p, [0, 0.4 + 0.25 * i, 0.15 * (i % 2)]); c.line(sub(q, [1.6, -0.1, 0]), q, 0.12, PALE, 0, 0.4 * fade(t - 23, 9, 1, 3)); }
      zombie(c, [7.1, 0, 0.35], Math.PI, t, { hits: [[30, 2.6, true]], over: 14, lift: 0.7, armour: { helmet: true }, clock: t }); shatter(c, [6.8, 1.4, 0.3], [-1, 0.2, 0], 0.7, 30, t, 45);
    },
  });
  function pitZ(i, t) {
    const x0 = 6.6 + 0.9 * i - 0.075 * Math.min(t, 21 + i), z = [0.45, -0.4, 0.15][i], f = Math.max(0, t - 21 - i), y = -0.035 * f * f, p = [x0 - 0.02 * f, Math.max(y, -13), z];
    if (t > 60) return null;
    const w = f ? 0 : 0.4 * Math.sin(t * 0.35 + i);
    return { p, yaw: Math.PI, land: y < -2.2, pose: { raiseR: 1.5 + 1.3 * smooth(0, 8, f), raiseL: 1.4 + 1.2 * smooth(0, 8, f), legR: w + 0.4 * Math.sin(f * 0.4), legL: -w - 0.4 * Math.sin(f * 0.4), tumble: 0.03 * f * (i % 2 ? 1 : -1) } };
  }
  /** Where the bearer is as they drop through the floor and out of the far seam: { p, yaw, pose, land (in the old land's sky), out }. */
  function dropAt(t) {
    if (t < 14) { const k = clamp(t / 11, 0, 1), cut = smooth(7, 11, t); return { p: [0.35 * k, 1.5 * Math.sin(Math.PI * 0.5 * easeOut(k)), 0], pose: { raiseR: 2.2 - 1.9 * cut, raiseL: 0.9, spreadL: 0.6, legR: 0.7, legL: -0.4 + 0.6 * cut, lean: 0.3 * cut } }; }
    if (t < 24) { const f = t - 14; return { p: [0.35, 1.5 - 0.3 * f - 0.05 * f * f, 0], land: t > 18.5, pose: { raiseR: 2.4, raiseL: 2.4, spreadR: 0.4, spreadL: 0.4, legR: 0.2, legL: -0.1 } }; }
    const k = clamp((t - 24) / 6, 0, 1), dn = smooth(30, 38, t), a = add(DROP_B, [-0.4, -1.0, -0.4]), b = [6.3, 0.35, 0.3];
    return { p: t < 30 ? lerp(a, b, k) : [6.3 - 0.6 * dn, 0.35 * (1 - dn) + 0.5 * Math.sin(Math.PI * dn), 0.3], yaw: 0.12 * (1 - dn), out: t < 30, pose: { raiseR: 0.6 * (1 - dn) + 0.2, raiseL: 1.0 * (1 - dn) + 0.2, spreadL: 0.8 * (1 - dn), legR: 1.45 * (1 - dn), legL: 0.4 * (1 - dn), lean: -0.55 * (1 - dn) } };
  }

  // ---------------------------------------------------------------- Step Aside
  const ZS = [2.0, 0, 0.1], SA_B = [3.75, 0, 0.55];
  scene({
    id: 'stepaside', name: 'Step Aside', kind: 'Core move, Level 1: the dodge', length: 84, night: false,
    cam: { target: [1.8, 1.15, 0.2], yaw: -Math.PI / 2 + 0.25, pitch: 0.06, dist: 6.4 },
    camFor(o) { return o.v === 'seam' ? { target: [4.3, 2.3, -1.4], yaw: -Math.PI / 2 + 0.36, pitch: 0.02, dist: 9.8 } : this.cam; },
    options: [{ key: 'v', label: 'Tap', start: 0, values: [['dodge', 'Beside a blow'], ['seam', 'Out of the seam you look at']] }],
    stage(c, opt) { if (opt.v === 'seam' && c.solid()) { c.box([9.5, 1.44, -4.2], 2.2, 1.44, 2.2, 0, 0, 0, STONE, 1); c.box([9.5, 2.94, -4.2], 2.21, 0.06, 2.21, 0, 0, 0, GRASS, 1); } },
    about: 'The bearer breaks into shards and comes back together somewhere else. Beside a blow: the zombie\'s fist goes between the pieces, which stream past and round it, cutting as they go, and close up again behind it, blade already in the hand. Looking at a seam, up to 48 blocks off: the pieces slip out of this world, race across the old land (you can see them cross, behind the glass) and come together out of the far seam. Throw a shard, look at it, step: that is how a Worldwalker climbs, crosses and chases.',
    beats: [[0, 'A zombie winds up'], [11, 'The bearer breaks into shards'], [14, 'The blow goes between the pieces'], [18, 'They stream round it, cutting as they pass'], [26, 'And close up again behind it'], [34, 'The answer: a cut from behind']],
    beatsBy: { seam: [[0, 'A shard thrown to the ledge earlier holds a seam open'], [8, 'The bearer looks at it: its rim brightens'], [18, 'Broken into shards, gone from here'], [25, 'They race across the old land, behind the glass'], [33, 'And out of the far seam'], [42, 'Whole again, up on the ledge']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['The pieces are cut from the bearer\'s own skin and armour (a spot on the body each), so they are the player, never a cloud of sparks', 'The time in pieces is the evasion window: the server and the drawing read one timing', 'Other players see the same pieces; first person rushes along with them for the same few ticks'],
    inLand(c, t) { if (this.opt.v === 'seam') scatter(c, { at: [1.1, 1.2, -2.6], r: 0.8 }, { at: add(TH_S, [0.3, 0, -0.8]), r: 0.9 }, clamp((t - 22) / 14, 0, 1), t, { wide: 1.2, lift: 0.6 }); },
    draw(c, t) {
      if (this.opt.v === 'seam') {
        const P = [0, 0, 0], B = [8.1, 3, -2.6], k1 = clamp((t - 18) / 9, 0, 1), k2 = clamp((t - 32) / 11, 0, 1), look = smooth(8, 12, t) * (1 - smooth(40, 46, t));
        seam(c, TH_S, UP, 2.5, 1 - smooth(60, 63, t), t, { seed: 4, maxW: 0.8, n: TH_N, pulse: 0.5 * look }); snap(c, TH_S, 2.5, 63, t, 14); if (t < 63) pin(c, add(TH_S, [0, 1.25, 0]), UP, t);
        if (c.glow()) c.glowAt(TH_S, 2.2, PALE, 0.3 * look);
        const pose = { raiseR: 0.7, raiseL: 0.3, headPitch: -0.3 * smooth(4, 10, t), lean: 0.12 * smooth(12, 18, t), legR: 0.3 * smooth(12, 18, t), legL: -0.3 * smooth(12, 18, t) }, yaw = yawTo(P, TH_S);
        if (k1 < 0.08) { K.figure(c, 'hero', P, yaw, pose); shardBody(c, P, yaw, pose, t, { lv: 10, out: [0, 1] }); }
        breakAt(c, P, 18, t, 31);
        scatter(c, { pos: P, yaw }, { at: [0.55, 1.2, -0.35], r: 0.12 }, k1, t, { wide: 0.8 });
        if (c.glow()) { const a = fade(t - 25, 7, 1, 6); c.glowAt([0.55, 1.2, -0.35], 0.8, WHITE, 0.8 * a); c.glowAt([0.55, 1.2, -0.35], 1.4, VIOLET, 0.6 * a); }
        scatter(c, { at: TH_S, r: 0.8 }, { pos: B, yaw: 2.2 }, k2, t, { wide: 0.7 });
        formAt(c, B, 42, t);
        if (t >= 42) { const kn = 1 - smooth(42, 54, t), p2 = { raiseR: 0.4 + 0.5 * kn, raiseL: 0.3, lean: 0.3 * kn, legR: 0.5 * kn, legL: -0.4 * kn }; K.figure(c, 'hero', B, 2.2, p2); shardBody(c, B, 2.2, p2, t, { lv: 10, out: [t < 72], glint: [fade(t - 72, 10, 0.5, 8)] }); if (t >= 63 && t < 72) flyShard(c, kk => arc(add(TH_S, [0, 1.25, 0]), slot(B, 2.2, p2, 0).mid, 0.4)(kk), (t - 63) / 9, t); }
        return;
      }
      const P = [0, 0, 0], k = clamp((t - 11) / 16, 0, 1), wind = fade(t - 2, 12, 8, 2), lunge = easeOut(clamp((t - 12) / 5, 0, 1));
      const pose = { raiseR: 0.5, raiseL: 0.3, lean: -0.08 * smooth(6, 11, t), legR: 0.2, legL: -0.2 };
      if (k < 0.06) { K.figure(c, 'hero', P, 0, pose); shardBody(c, P, 0, pose, t, { lv: 10 }); }
      breakAt(c, P, 11, t, 31); scatter(c, { pos: P, yaw: 0 }, { pos: SA_B, yaw: Math.PI }, k, t, { wide: 1.15 }); formAt(c, SA_B, 27, t);
      zombie(c, sub(ZS, [1.35 * lunge, 0, 0]), Math.PI, t, { still: true, hits: [[19, 0.12, false], [23, 0.1, false], [37, 1.3, true]], fwd: true, dir: [-1, 0, 0], over: 13, pose: { raiseR: 1.5 + 1.0 * wind - 0.5 * lunge, raiseL: 1.45 + 1.0 * wind - 0.5 * lunge } });
      const Z = sub(ZS, [1.35, 0, 0]);
      shatter(c, add(chest(Z, 1.35), [0.05, 0, 0.35]), [0, 0, 1], 0.32, 19, t, 5); shatter(c, add(chest(Z, 1.0), [0.3, 0, 0]), [1, 0, 0], 0.32, 23, t, 6);
      if (t >= 27) {
        const KEYS = [[27, { yaw: Math.PI, raise: 0.5, lean: 0.25, legR: 0.4, legL: -0.4 }], [32, Object.assign({}, C2[0], { yaw: Math.PI + 0.5 })], [38, Object.assign({}, C2[1], { yaw: Math.PI - 0.55, legR: 0.5, legL: -0.5 })], [54, { yaw: Math.PI, raise: 0.5 }]];
        const step = [-1.15 * smooth(30, 36, t), 0, -0.3 * smooth(30, 36, t)];
        fighter(c, add(SA_B, step), KEYS, t, { body: { lv: 10, out: t < 66 ? [1, 1, 1, 1, 1] : [], glint: Array(5).fill(fade(t - 66, 10, 0.5, 8)) }, blade: smooth(25, 30, t) * (1 - smooth(60, 66, t)), n: 5, len: LEN[10] });
      }
      shatter(c, add(chest(Z, 1.35), [0.3, 0, 0.05]), [1, 0, 0], 0.5, 37, t, 7);
    },
  });

  // ---------------------------------------------------------------- Walking in the old land
  const HILL = [[7.6, 0], [8.4, 1], [10.4, 1], [11.2, 0]];
  const hillAt = (x, z) => Math.abs(z) < 2.4 && x > 8 && x < 11 ? 1 : 0;
  const walkTop = x => { for (let i = 0; i + 1 < HILL.length; i++) if (x >= HILL[i][0] && x < HILL[i + 1][0]) return mixN(HILL[i][1], HILL[i + 1][1], smooth(HILL[i][0], HILL[i + 1][0], x)); return 0; };
  const owAt = t => { const x = -0.8 + 0.135 * clamp(t - 24, 0, 97), on1 = t > 24 && t < 121; return { p: [x, t > 14 && t < 126 ? walkTop(x) : 0, 0.2], w: on1 ? 0.55 * Math.sin(t * 0.42) : 0 }; };
  scene({
    id: 'oldland', name: 'Walking in the old land', kind: 'Core move, Level 1: Step Aside, held', length: 150, night: false,
    cam: { target: [5.3, 1.6, 0], yaw: -Math.PI / 2 + 0.16, pitch: 0.12, dist: 11 },
    land: c => oldLand(c, hillAt),
    stage(c) { if (c.solid()) for (let x = 0; x < 3; x++) for (let y = 0; y < 4; y++) for (let z = -6; z < 5; z++) { const k = 0.82 + 0.3 * hash(x * 7 + y * 13, z + 40); c.box([4.5 + x, y + 0.5, z + 0.5], 0.495, 0.495, 0.495, 0, 0, 0, mul(STONE, k), 1); } },
    about: 'Held, Step Aside lets the bearer walk in the old land itself, for up to 5 seconds. It opens out all round them, the evening they left, and this world thins to pale glass: here, a wall three blocks thick that never stood there. They walk straight through where it is, up and over a rise the old land still has, and let go on the far side. The zombie here has lost them. They can only look and walk: nothing there can be touched, taken or hurt, nothing here can reach them, and each second strains the shards until they are pulled back.',
    beats: [[0, 'A wall three blocks thick'], [10, 'Held: the old land opens out from the bearer'], [24, 'This world thins to pale glass'], [40, 'They walk on the old land\'s ground'], [62, 'Straight through where the wall stands'], [88, 'Up a rise the old land still has'], [112, 'And down'], [124, 'Let go: this world closes over it again'], [138, 'On the far side of the wall']],
    build: ['The bearer walks on the old land\'s ground by answering the game\'s collision question for them alone, on both sides. Tried in a real client: through a wall, over a trench and up a hill, with no corrections', 'This world stays as glass outlines, so they can judge where they will come out', 'Coming back inside a block puts them at the nearest open space; story places and other players\' claims refuse it, as Phasing does'],
    inLand(c, t, w) {
      if (!w.cover) return;
      const { p, w: s } = owAt(t), pose = { raiseR: 0.2 - 0.7 * s, raiseL: 0.2 + 0.7 * s, legR: s, legL: -s, lean: 0.05 };
      K.figure(c, 'hero', p, 0, pose); shardBody(c, p, 0, pose, t, { lv: 10, frac: smooth(40, 120, t) });
    },
    draw(c, t) {
      const { p, w: s } = owAt(t), pose = { raiseR: 0.2 - 0.7 * s + 0.9 * fade(t - 4, 16, 6, 8), raiseL: 0.2 + 0.7 * s + 0.9 * fade(t - 4, 16, 6, 8), spreadR: 0.5 * fade(t - 4, 16, 6, 8), spreadL: 0.5 * fade(t - 4, 16, 6, 8), legR: s, legL: -s, lean: 0.05 };
      const r = t < 60 ? 40 * easeIn(clamp((t - 10) / 15, 0, 1)) + 1.6 * smooth(9, 14, t) : 40 * easeIn(1 - clamp((t - 120) / 12, 0, 1)) + 1.6 * (1 - smooth(130, 134, t));
      const inIt = smooth(16, 26, t) * (1 - smooth(119, 126, t)), cen = add(p, [0, 1.05, 0]), n = camAxis(c, cen), b = basis(n);
      K.figure(c, 'hero', p, 0, pose); shardBody(c, p, 0, pose, t, { lv: 10, frac: 0.4 * smooth(120, 126, t) });
      const za = 0.6 * Math.sin(t * 0.06), zp = [2.4, 0, -1.7], zw = { raiseR: 1.5, raiseL: 1.45, legR: 0.3 * Math.sin(t * 0.3), legL: -0.3 * Math.sin(t * 0.3) };
      K.figure(c, 'zombie', zp, Math.PI + za + 1.6 * smooth(20, 40, t), zw);
      if (r > 0.05) {
        const rim = [...Array(44).keys()].map(i => on(cen, b, i / 44 * TAU, r * (1 + 0.1 * (hash(77, i) - 0.5))));
        if (c.solid()) c.windows.push({ at: cen, n, fan: [cen, ...rim], up: [], dn: [], cover: true });
        else if (r < 36) {
          const loop = [...rim, rim[0]], wd = 0.05 + 0.02 * r;
          if (c.soft()) c.ribbon(loop, wd * 0.6, VIOLET_D, 0.9, 0.9);
          if (c.glow()) { c.ribbon(loop, wd * 2, VIOLET, 0.8, 0.8); c.ribbon(loop, wd * 0.5, WHITE, 1, 1); }
        }
      }
      // this world, thinned to glass
      if (inIt > 0.01) {
        glassBox(c, [5.5, 2, -0.5], [1.5, 2, 5.5], inIt, 0.08);
        // the cells they are passing through brighten round them
        for (let x = 0; x < 3; x++) for (let y = 0; y < 3; y++) for (let z = -1; z < 2; z++) { const a = 1 - smooth(0.4, 1.7, Math.hypot(4.5 + x - p[0], 0.6 * (y + 0.5 - 1.1), 0.8 * (z + 0.5 - p[2]))); glassBox(c, [4.5 + x, y + 0.5, z + 0.5], [0.48, 0.48, 0.48], 1.3 * a * inIt, 0); if (c.glow() && a > 0.05) c.glowAt([4.5 + x, y + 0.5, z + 0.5], 0.5, PALE, 0.12 * a * inIt); }
        overlay(c, 'zombie', zp, Math.PI + za + 1.6, zw, (c.soft() ? 0.22 : 0.08) * inIt, PALE, 1.02);
      }
      if (c.glow() && t > 6 && t < 20) c.glowAt(cen, 1.8, WHITE, 0.5 * fade(t - 6, 14, 5, 8));
      formAt(c, p, 132, t);
    },
  });

  // ---------------------------------------------------------------- Sheathe
  const SHT = [{ at: [6.4, 1.5, -2.1], u: norm([0.2, 1, 0.1]), L: 2.3 }, { at: [7.4, 1.55, 1.0], u: norm([-0.3, 1, 0]), L: 2.4 }, { at: [4.6, 1.5, -3.3], u: norm([0.35, 1, 0]), L: 2.2 }, { at: [8.8, 1.6, -2.2], u: UP, L: 2.5 }];
  const SHZ = [[3.9, -1.2], [4.9, 0.72], [2.75, -1.85], [6.1, -1.5]];
  const SH_KEY = [[0, { raise: 1.1, spread: 0.1 }], [12, { raise: 1.1 }], [18, { raise: 1.65, spread: 0.35, yaw: 0.25, headPitch: -0.05, legR: -0.2, legL: 0.25 }], [40, { raise: 1.65, spread: 0.3, yaw: 0.2 }], [48, { raise: 2.6, spread: 0.2, yaw: 0.4 }], [53, { raise: 0.4, spread: 0.45, yaw: -0.25, lean: 0.12, legR: 0.35, legL: -0.25 }], [70, { raise: 0.4, spread: 0.3, yaw: -0.1 }], [90, {}]];
  scene({
    id: 'sheathe', name: 'Sheathe', kind: 'Core move, Level 3', length: 100, night: false,
    cam: { target: [4.2, 1.4, -0.5], yaw: -Math.PI / 2 + 0.34, pitch: 0.14, dist: 9.6 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: they all come home'], ['hold', 'Hold: they turn on one foe']] }],
    about: 'The end of every fight. With four seams out the blade is one piece long. The bearer opens a hand, and every shard tears loose and flies home at once, straight through whatever stands in its way, each foe answering with glass; behind them the seams slam shut. Piece by piece the blade fills up again, and a flick of the wrist runs light down a full edge. Held, the shards don\'t come straight home: they hang, turn to point at the foe you look at, and strike it from every side first.',
    beats: [[0, 'Four seams out: the blade is one piece long'], [14, 'An open hand: every shard trembles'], [22, 'They tear loose; the seams slam shut behind them'], [26, 'Straight through everything in the way'], [34, 'Home: the blade fills up, piece by piece'], [52, 'A flick, and light runs down a full edge']],
    beatsBy: { hold: [[0, 'Four seams out, one armoured foe'], [12, 'The shards come loose and hang in the air'], [20, 'They turn to point at it'], [34, 'And strike from every side'], [46, 'Then home'], [56, 'A full edge']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['Each shard\'s flight is one swept line, on the server and in the drawing, so whoever is crossed is hit as it is seen to cross them', 'The seams slam in the same tick their shard leaves: Undertow and Crossing Cuts hang on that tick', 'Sheathing through a foe mends one crack in that shard'],
    draw(c, t) {
      const P = [0, 0, 0], hold = this.opt.v === 'hold', T = [4.8, 0, -0.4];
      const go = i => hold ? 34 + 2 * i : 22 + 1.6 * i, dur = hold ? 5 : 9, home = i => hold ? go(i) + dur + 8 : go(i) + dur;
      const g = fighter(c, P, SH_KEY, hold ? Math.max(0, t < 34 ? t : t - 8) : t, { body: { lv: 10, frac: 0.35 * (1 - smooth(30, 50, t)), out: t < 90 ? [1, 1, 1, 1, 1] : [] }, blade: 1 - smooth(84, 90, t), n: 5, len: LEN[10], lost: [0, 1, 2, 3].filter(i => t < home(i)).length });
      const tip = lerp(g.hand, g.tip, 0.85), trem = smooth(13, 21, t);
      SHT.forEach((s, i) => {
        const end = add(s.at, mul(s.u, s.L / 2)), slam = hold ? 13 + i : go(i), hang = add(T, [2.0 * Math.cos(i * TAU / 4 + 0.6), 1.5 + 0.5 * (i % 2), 2.0 * Math.sin(i * TAU / 4 + 0.6)]);
        seam(c, s.at, s.u, s.L, 1 - smooth(slam - 2.5, slam, t), t, { seed: 21 + i * 3, maxW: 0.62, pulse: 0.3 * trem }); snap(c, s.at, s.L, slam, t, 31 + i);
        if (t < slam) { pin(c, add(end, mul([Math.sin(t * 2.3 + i), Math.cos(t * 2.9), Math.sin(t * 1.7)], 0.03 * trem)), s.u, t); return; }
        if (!hold) {
          const Z = chest([SHZ[i][0], 0, SHZ[i][1]], 1.3);
          flyShard(c, k => k < 0.5 ? lerp(end, Z, smooth(0, 1, k) * 2) : lerp(Z, tip, (smooth(0, 1, k) - 0.5) * 2), (t - slam) / dur, t, 2);
          return;
        }
        const aim = chest(T, 1.25), f = norm(sub(aim, hang)), far = add(aim, mul(f, 1.6));
        if (t < 20 + i) flyShard(c, k => arc(end, hang, 0.5)(smooth(0, 1, k)), (t - slam) / (20 + i - slam), t, 1.6);
        else if (t < go(i)) { const d = norm(lerp(s.u, f, smooth(18 + i, 28 + i, t))), q = add(sub(hang, mul(f, 0.35 * smooth(go(i) - 5, go(i), t))), [0, 0.04 * Math.sin(t * 0.4 + i), 0]); sliver(c, sub(q, mul(d, 0.3)), add(q, mul(d, 0.3)), 0.09); if (c.glow()) c.glowAt(q, 0.5, VIOLET, 0.5); }
        else if (t < go(i) + dur) flyShard(c, k => lerp(sub(hang, mul(f, 0.35)), far, k), (t - go(i)) / dur, t, 2.2);
        else flyShard(c, k => arc(far, tip, 1.4)(k), (t - go(i) - dur) / 8, t, 1.6);
      });
      if (hold) {
        zombie(c, T, Math.PI, t, { still: true, over: 14, hits: [[36, 0.06, false], [38, 0.06, false], [40, 0.06, false], [42.5, 1.2, true]], armour: { helmet: true, chest: true } });
        for (let i = 0; i < 4; i++) { const a = i * TAU / 4 + 0.6; shatter(c, add(chest(T, 1.25), [0.35 * Math.cos(a), 0, 0.35 * Math.sin(a)]), [Math.cos(a), 0.2, Math.sin(a)], 0.45, go(i) + 2.4, t, 40 + i); }
      } else SHZ.forEach(([x, z], i) => { const Z = [x, 0, z], h = go(i) + 4.5; zombie(c, Z, Math.PI, t, { hits: [[h, 0.9, true]], fwd: true, dir: norm(sub(P, Z)), over: 13, seed: i, still: true, armour: { helmet: i === 1 } }); shatter(c, chest(Z, 1.3), norm(sub([SHT[i].at[0], 1.4, SHT[i].at[2]], chest(Z, 1.3))), 0.5, h, t, 40 + i); });
      if (c.glow()) { const a = fade(t - (hold ? 60 : 52), 9, 0.5, 7); c.glowAt(lerp(g.hand, g.tip, clamp((t - (hold ? 60 : 52)) / 6, 0, 1)), 0.5, WHITE, 0.9 * a); }
    },
  });

  // ---------------------------------------------------------------- Exile
  const EX_A = { at: [3.5, 1.3, -0.1], u: UP, L: 2.6 }, EX_B = { at: [7.6, 4.4, -1.2], u: norm([0.2, 1, 0]), L: 2.7 }, EX_N = norm([-0.6, 0, 0.8]);
  const EX_WAY = [[25, [4.0, 1.25, -0.6]], [33, [4.15, 1.15, -3.0]], [57, [4.5, 1.0, -4.2]], [71, [9.6, 4.9, -4.6]], [78, [9.1, 4.8, -3.6]], [82, [7.9, 4.4, -1.7]]];
  const exTumble = t => { let i = 0; while (i + 2 < EX_WAY.length && t >= EX_WAY[i + 1][0]) i++; const [ta, a] = EX_WAY[i], [tb, b] = EX_WAY[i + 1], k = clamp((t - ta) / (tb - ta), 0, 1); return { mid: add(lerp(a, b, i === 0 || i === 4 ? k : smooth(0, 1, k)), [0, 0.12 * Math.sin(t * 0.13), 0]), yaw: Math.PI + 0.02 * (t - 25), pose: { raiseR: 2.1 + 0.5 * Math.sin(t * 0.16), raiseL: 1.7 + 0.6 * Math.sin(t * 0.13 + 2), spreadR: 0.6, spreadL: 0.6, legR: 0.5 * Math.sin(t * 0.2), legL: -0.5 * Math.sin(t * 0.2), tumble: -0.075 * (t - 25), roll: 0.03 * (t - 25) } }; };
  const SHOT_S = { at: [1.7, 1.4, 0.0], u: UP, L: 1.95 };
  scene({
    id: 'exile', name: 'Exile', kind: 'Core move, Level 6', length: 124, night: false,
    cam: { target: [4.0, 2.0, -0.4], yaw: -Math.PI / 2 + 0.28, pitch: 0.05, dist: 9.6 },
    camFor(o) { return o.v === 'shot' ? { target: [4.8, 1.4, 0], yaw: -Math.PI / 2 + 0.36, pitch: 0.03, dist: 9.4 } : this.cam; },
    options: [{ key: 'v', label: 'Target', start: 0, values: [['foe', 'Tap: a foe'], ['shot', 'Sneaking: a shot']] }],
    about: 'A shard cuts a seam behind the zombie and the bearer shoves it through. It has no footing there: it tumbles slowly behind the glass, weightless, over the old land, where everyone can watch it. The bearer picks where it comes out by looking at another seam, here one held open high above its friends, and closes a fist: out it falls, on top of them. Sneaking: a small seam swallows a shot, the arrow swings round behind the glass, and it flies back at whoever fired it. A boss can\'t be held: the seam closes on it as a heavy cut.',
    beats: [[0, 'A zombie comes in; one seam is already open, high up'], [4, 'A shard cuts another behind it'], [16, 'A shove'], [24, 'Through, and into the old land'], [40, 'It tumbles behind the glass, seen through both seams'], [66, 'The bearer looks at the high one: its rim brightens'], [78, 'A fist'], [82, 'Out it falls'], [91, 'On top of its friends'], [102, 'The seams slam; the shards fly home']],
    beatsBy: { shot: [[0, 'A skeleton draws'], [6, 'Sneaking: a small seam opens in front'], [21, 'The arrow goes in'], [24, 'And swings round behind the glass'], [44, 'Back out, the way it came'], [55, 'Into the skeleton']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['The mob itself stays where it went in (hidden, no AI, no collision); only its drawing tumbles in the old land, so nothing is lost if its chunk unloads', 'It comes out with the speed of its fall, turned to the way the seam faces; high seams are the point', 'Left alone, it comes back out where it went in after 4 seconds (8 held)'],
    inLand(c, t) {
      if (this.opt.v === 'shot') { const k = (t - 21) / 23; if (k > 0 && k < 1) { const at = j => add(SHOT_S.at, [-0.75 * Math.sin(Math.PI * j) + 0.4 * Math.sin(TAU * j) * Math.sin(Math.PI * j), 0.05 + 0.25 * Math.sin(Math.PI * j), -2.2 * (1 - Math.cos(TAU * j))]), q = at(k), d = sub(at(k + 0.02), at(k - 0.02)); arrowAt(c, add(q, mul(norm(d), 0.45)), d); if (c.glow()) { c.ribbonW([0.16, 0.12, 0.08, 0.04, 0].map(j => at(Math.max(0, k - j))), [0, 0.05, 0.08, 0.1, 0.12], WHITE, [0, 0.15, 0.3, 0.5, 0.7]); c.glowAt(q, 0.4, WHITE, 0.4); } } return; }
      if (t > 20 && t < 82) { const T = t < 25 ? { p: [mixN(2.7, 4.2, smooth(20, 25, t)), 0.2 * smooth(20, 25, t), -0.1 - 0.5 * smooth(20, 25, t)], yaw: Math.PI, pose: { raiseR: 1.9, raiseL: 1.8, tumble: -0.1 * (t - 20) } } : exTumble(t); K.figure(c, 'zombie', T.p || spun(T.mid, T.yaw, T.pose), T.yaw, T.pose); }
    },
    draw(c, t) {
      const P = [0, 0, 0];
      if (this.opt.v === 'shot') {
        const cr = smooth(2, 7, t) * (1 - smooth(60, 72, t)), pose = { raiseR: 0.4 + 1.1 * smooth(4, 9, t) * (1 - smooth(58, 66, t)), raiseL: 0.4, spreadR: -0.2, lean: 0.3 * cr, legR: 0.5 * cr, legL: -0.35 * cr }, Q = [0, -0.1 * cr, 0];
        K.figure(c, 'hero', Q, 0, pose); shardBody(c, Q, 0, pose, t, { lv: 10, out: [t >= 6 && t < 76], glint: [fade(t - 76, 10, 0.5, 8)] });
        sent(c, SHOT_S, slot(Q, 0, pose, 0).mid, 6, 11, 66, 76, slot(Q, 0, pose, 0).mid, t, { seed: 8, maxW: 0.68, n: norm([-0.45, 0, 0.9]), pulse: 0.5 * Math.max(fade(t - 21, 8, 0.5, 7), fade(t - 43, 8, 0.5, 7)), rise: 0.2 });
        const SK = [11, 0, 0.1], A = [10.4, 1.45, 0.1], B = SHOT_S.at, t0 = 10, t1 = 21, back = [10.75, 1.35, 0.1], t2 = 55;
        K.figure(c, 'skeleton', SK, Math.PI, { raiseL: 1.5, hurt: fade(t - t2, 8, 0.5, 6), tumble: -1.4 * easeOut(clamp((t - t2) / 12, 0, 1)) });
        if (t >= t0 && t < t1) arrowAt(c, lerp(A, B, (t - t0) / (t1 - t0)), sub(B, A));
        if (t >= 44 && t < t2) { const q = lerp(B, back, (t - 44) / (t2 - 44)); arrowAt(c, q, sub(back, B)); if (c.glow()) c.line(sub(q, [1.6, 0, 0]), q, 0.09, PALE, 0, 0.7); }
        shatter(c, back, [-1, 0.2, 0], 0.45, t2, t, 16);
        return;
      }
      const shove = smooth(15, 19, t) * (1 - smooth(28, 38, t)), wind = fade(t - 9, 8, 4, 3), pick = smooth(62, 68, t) * (1 - smooth(76, 78, t)), fist = smooth(76, 79, t) * (1 - smooth(92, 100, t));
      const pose = { raiseR: 0.35 + 1.2 * shove + 1.7 * pick + 1.1 * fist, raiseL: 0.3 + 1.2 * shove, spreadR: 0.25 * pick - 0.5 * wind, spreadL: -0.4 * wind, lean: 0.28 * shove - 0.12 * wind + 0.1 * fist, legR: 0.55 * shove, legL: -0.4 * shove, headPitch: -0.3 * pick }, yaw = 0.35 * wind;
      K.figure(c, 'hero', P, yaw, pose); shardBody(c, P, yaw, pose, t, { lv: 10, frac: 0.25, out: [t >= 4 && t < 112, t < 110], glint: [fade(t - 112, 10, 0.5, 8), fade(t - 110, 10, 0.5, 8)] });
      const from = slot(P, yaw, pose, 0).mid, look = smooth(64, 70, t) * (1 - smooth(92, 98, t));
      sent(c, EX_A, from, 4, 11, 102, 112, from, t, { seed: 9, maxW: 0.85, n: EX_N, path: null, rise: 1.4, pulse: 0.5 * fade(t - 23, 9, 1, 7) });
      hung(c, EX_B, -10, 100, 110, from, t, { seed: 12, maxW: 0.85, n: EX_N, lift: 1.5, pulse: 0.5 * look });
      if (c.glow()) c.glowAt(EX_B.at, 2, PALE, 0.25 * look);
      if (t > 17 && t < 23) { const k = (t - 17) / 5; for (let i = 0; i < 7; i++) { const p = add(lerp([0.8, 1.35, 0], [2.6, 1.3, 0], easeOut(k)), [0, 0.4 * (hash(4, i) - 0.5), 0.5 * (hash(5, i) - 0.5)]); sliver(c, sub(p, [0.18, 0, 0]), add(p, [0.18, 0, 0]), 0.08, [0, 1, 0]); } }
      shatter(c, [2.45, 1.3, 0], [-1, 0, 0], 0.55, 20, t, 19);
      // the zombie: walks in, is shoved through, tumbles in the land (inLand), falls out of the high seam
      if (t < 25) { const k = smooth(20, 25, t), w = t < 16 ? 0.4 * Math.sin(t * 0.35) : 0; K.figure(c, 'zombie', [mixN(3.0 - 0.02 * Math.min(t, 15), 4.2, k), 0.2 * k, -0.1 - 0.5 * k], Math.PI, { raiseR: 1.5 + 0.4 * k, raiseL: 1.45 + 0.4 * k, legR: w, legL: -w, hurt: fade(t - 20, 8, 0.5, 6), tumble: -0.5 * k }); }
      const F = [[7.5, -0.35], [8.5, 0.15]], land = 91;
      if (t >= 82) { const k = clamp((t - 82) / (land - 82), 0, 1), rest = smooth(land, land + 8, t), mid = [mixN(7.7, 7.9, k) - 0.5 * rest, mixN(4.3, 1.5, k * k) * (1 - rest) + 0.2 * rest + 0.3 * Math.sin(Math.PI * rest), mixN(-1.0, 0.0, k) + 0.8 * rest], ps = { raiseR: 2.4 - rest, raiseL: 2.0 - rest, spreadR: 0.4, legR: 0.4 * (1 - rest), legL: -0.4 * (1 - rest), tumble: mixN(-4.3, -4.71, k), hurt: fade(t - land, 8, 0.5, 6) }; K.figure(c, 'zombie', spun(mid, Math.PI + 0.5, ps), Math.PI + 0.5, ps); }
      F.forEach(([x, z], i) => { zombie(c, [x, 0, z], Math.PI + 0.3 * i, t, { hits: [[land, 1.3, true]], dir: i ? [0.9, 0, 0.45] : [-0.6, 0, 0.8], over: 13, seed: i + 3, still: t > 60 }); shatter(c, chest([x, 0, z], 1.6), UP, 0.45, land, t, 70 + i); });
      if (c.glow() && t > land && t < land + 14) c.ring([7.9, 0.06, 0], UP, 0.4 + 0.22 * (t - land), 0.2, 0, TAU, PALE, 0.6 * (1 - (t - land) / 14));
    },
  });

  // ---------------------------------------------------------------- Borrowed Ground
  const WALL_Z = [-1.5, -0.5, 0.5, 1.5], WALL_KIND = ['stone', 'dirt', 'grass'];
  const ROCK = []; for (let x = -1; x <= 1; x++) for (let y = -1; y <= 1; y++) for (let z = -1; z <= 1; z++) if (Math.abs(x) + Math.abs(y) + Math.abs(z) < 3 && !(y < 0 && Math.abs(x) + Math.abs(z) > 1)) ROCK.push([x, y, z]);
  /** A torn-out lump of the old land: turf on top, dirt, stone below, turned as one. */
  function boulder(c, at, a, b, s = 0.42) { if (c.solid()) { const M = mm(rotY(a), rotZ(b)); for (const o of ROCK) c.boxM(add(at, mv(M, mul(o, 2 * s))), [s, s, s], M, mul(o[1] > 0 ? GRASS : o[1] === 0 ? DIRT : STONE, 0.9 + 0.2 * hash(o[0] + 5, o[2] * 3 + o[1] + 9)), 1); } }
  scene({
    id: 'borrowed', name: 'Borrowed Ground', kind: 'Core move, Level 10', length: 116, night: false,
    cam: { target: [3.8, 1.3, 0.3], yaw: -Math.PI / 2 - 0.36, pitch: 0.2, dist: 10.5 },
    camFor(o) { return o.v === 'boulder' ? { target: [4.0, 1.7, 0], yaw: -Math.PI / 2 + 0.34, pitch: 0.12, dist: 10 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['wall', 'Tap: a wall'], ['bridge', 'Hold: a bridge'], ['boulder', 'Sneaking: a boulder']] }],
    stage(c, opt) { if (opt.v === 'bridge') ravine(c, 3, 8.6); },
    about: 'Tap: a shard cuts a seam lying flat on the ground (the warning), and out of it rises a wall of the old land\'s own ground, stone, dirt and turf, pushing up column by column. Arrows strike it and answer with chips. It sinks back when its time is up. Hold: the ground is drawn out along the aim as a bridge, row by row with a bright leading edge. Sneaking: a lump of it is torn right out, turf and all, hangs over the bearer\'s hand, and is hurled into a crowd.',
    beats: [[0, 'The hand sweeps down at the ground ahead'], [6, 'A shard flies to it'], [12, 'A seam lying flat: the warning'], [16, 'The old land\'s ground rises out of it'], [34, 'A wall: stone, dirt and turf'], [48, 'Arrows strike it'], [84, 'It sinks back through its seam'], [104, 'The seam shuts; the shard flies home']],
    beatsBy: {
      bridge: [[0, 'The ravine ahead'], [6, 'A shard flies to the edge'], [12, 'A seam opens at the edge'], [18, 'The old land\'s ground is drawn out of it, row by row'], [44, 'A bridge across'], [58, 'The bearer walks over'], [104, 'Over']],
      boulder: [[0, 'Sneaking: a hand held low'], [6, 'A shard cuts a seam in the ground'], [14, 'A lump of the old land is torn out'], [28, 'It hangs over the hand'], [38, 'Hurled'], [48, 'It breaks on the crowd']],
    },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['It is the old land\'s real ground at that spot, never ore, chests or anything that holds items', 'The blocks are real while they stand and are removed by the same paced job that raised them, row by row as the drawing shows', 'They are never placed where a player has built, and never in a claimed home'],
    draw(c, t) {
      const v = this.opt.v, bridge = v === 'bridge';
      if (v === 'boulder') {
        const P = [0, 0, 0], KEYS = [[0, { raise: 0.6 }], [8, { raise: 0.7, raiseL: 0.7, lean: 0.4, legR: 0.4, legL: -0.4 }], [14, { raise: 0.8, raiseL: 0.8, lean: 0.35, legR: 0.4, legL: -0.4 }], [27, { raise: 2.7, raiseL: 2.5, spread: 0.2, spreadL: 0.2, headPitch: -0.3 }], [34, { raise: 3.0, raiseL: 2.8, yaw: 0.35, lean: -0.22, legR: -0.35, legL: 0.3, headPitch: -0.2 }], [40, { raise: 1.3, raiseL: 1.0, yaw: -0.3, lean: 0.4, legR: 0.6, legL: -0.45 }], [60, { raise: 0.8, lean: 0.1 }], [80, {}]];
        const g = fighter(c, P, KEYS, t, { body: { lv: 10, frac: 0.3, out: [t >= 5 && t < 58], glint: [fade(t - 58, 10, 0.5, 8)] } }), S = { at: [2.0, 0.03, 0], u: [0, 0, 1], L: 3.6 }, from = slot(P, g.yaw, g.pose, 0).mid;
        sent(c, S, from, 5, 11, 46, 58, from, t, { seed: 7, maxW: 1.15, n: UP, rise: 0.4 });
        const up = easeOut(clamp((t - 14) / 14, 0, 1)), hangAt = [mixN(2.0, 1.1, smooth(16, 30, t)), mixN(-1.5, 3.4, up) + 0.06 * Math.sin(t * 0.3), 0], hit = [7.4, 1.1, 0], k = clamp((t - 38) / 10, 0, 1);
        if (t >= 14 && t < 48) boulder(c, k > 0 ? add(lerp(hangAt, hit, k), [0, 1.0 * Math.sin(Math.PI * k), 0]) : hangAt, 0.02 * t, -0.4 * up - 2.2 * k);
        if (c.glow() && t > 14 && t < 30) { c.glowAt([2, 0.1, 0], 1.6, VIOLET, 0.6 * fade(t - 14, 16, 2, 8)); c.glowAt([2, 0.1, 0], 0.8, WHITE, 0.5 * fade(t - 14, 12, 2, 6)); }
        for (let i = 0; i < 10 && t > 18; i++) { const t0 = 18 + i * 1.6, e = t - t0; if (e > 0 && e < 16 && c.solid()) c.box(add([1.9 - 0.05 * e + 0.8 * (hash(81, i) - 0.5), 0, 1.4 * (hash(82, i) - 0.5)], [0, Math.max(0.06, 1.4 + 1.2 * hash(83, i) - 0.03 * e * e), 0]), 0.08, 0.08, 0.08, e, i, 0, i % 2 ? DIRT : STONE, 1); }
        if (t >= 48) {
          const e = t - 48;
          if (c.solid() && e < 40) ROCK.forEach((o, i) => { const d = norm([o[0] + 0.7, 0.5 + 0.5 * hash(84, i), o[2] + 0.2 * (hash(85, i) - 0.5)]), sp = 0.16 + 0.16 * hash(86, i), y = 1.1 + 0.6 * o[1] + d[1] * sp * 1.6 * e - 0.02 * e * e, s = 0.4 * (1 - smooth(24, 40, e)); c.box([7.4 + 0.7 * o[0] + d[0] * sp * e, Math.max(s * 0.8, y), 0.7 * o[2] + d[2] * sp * e], s, s, s, 0.2 * Math.min(e, 14) * (hash(87, i) - 0.3), 0.15 * Math.min(e, 14), 0, o[1] > 0 ? GRASS : o[1] === 0 ? DIRT : STONE, 1); });
          if (c.glow()) { c.glowAt(hit, 2.2, WHITE, 0.6 * (1 - clamp(e / 6, 0, 1))); c.ring([7.4, 0.06, 0], UP, 0.6 + 0.25 * e, 0.25, 0, TAU, PALE, 0.6 * (1 - clamp(e / 14, 0, 1))); }
        }
        [[7.2, -0.8], [7.9, 0.2], [7.3, 1.0]].forEach(([x, z], i) => zombie(c, [x + 0.02 * (40 - Math.min(t, 40)), 0, z], Math.PI, t, { hits: [[48, 2.4, true]], dir: norm([1, 0, z]), lift: 0.8, over: 15, seed: i, armour: { helmet: i === 1 } }));
        return;
      }
      const P = bridge ? [-0.6 + 0.12 * clamp(t - 58, 0, 66), 0, 0.2] : [0, 0, 0], lift = smooth(2, 7, t) * (1 - smooth(52, 60, t)), walk = bridge && t > 58 && t < 112 ? 0.5 * Math.sin(t * 0.42) : 0;
      const pose = { raiseR: 0.2 + 0.8 * lift, raiseL: 0.2 - 0.5 * walk, spreadR: 0.05, lean: 0.12 * lift, legR: walk, legL: -walk };
      if (bridge && P[0] > 2.8) P[1] = 0.3;
      K.figure(c, 'hero', P, 0, pose);
      const from = slot(P, 0, pose, 0).mid;
      shardBody(c, P, 0, pose, t, { lv: 10, frac: 0.2, out: [t >= 6 && t < 112], glint: [fade(t - 112, 10, 0.5, 8)] });
      if (bridge) {
        sent(c, { at: [2.85, 0.5, 0.2], u: [0, 0, 1], L: 4.6 }, from, 6, 12, 104, 112, from, t, { seed: 6, maxW: 0.95, n: [-1, 0, 0.35] });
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
      sent(c, { at: [2.2, 0.03, 0], u: [0, 0, 1], L: 4.6 }, from, 6, 12, 104, 112, from, t, { seed: 7, maxW: 0.95, n: UP });
      WALL_Z.forEach((z, i) => {
        const k = easeOut(clamp((t - 16 - i * 1.2) / 14, 0, 1)) * (1 - smooth(84 + i, 98 + i, t)), off = -3 * (1 - k);
        WALL_KIND.forEach((kind, h) => { const y = h + 0.5 + off; if (y > -0.5) block(c, [2.2, y, z], kind); });
        if (c.glow() && k > 0.01 && k < 0.99) { c.glowAt([2.2, 0.08, z], 0.8, VIOLET, 0.55); c.glowAt([2.2, 0.08, z], 0.3, WHITE, 0.5); }
      });
      K.figure(c, 'skeleton', [11, 0, 0.3], Math.PI, { raiseL: 1.5 });
      for (const [t0, z, sd] of [[38, 0.35, 1], [56, -0.6, 2]]) {
        const A = [10.4, 1.5, 0.3], hit = [2.75, 1.4 + 0.15 * sd, z], d = sub(hit, A), t1 = t0 + len(d) / 0.8, sink = smooth(84, 90, t);
        if (t >= t0 && t < t1) arrowAt(c, lerp(A, hit, (t - t0) / (t1 - t0)), d);
        else if (t >= t1) arrowAt(c, add(add(hit, mul(norm(d), 0.2)), [0, -1.4 * sink, 0]), sink > 0.5 ? [-0.3, -1, 0] : d);
        if (t >= t1) K.chips(c, hit, [1, 0, 0], t1, t, STONE, 8, sd);
        if (c.glow()) { const a = fade(t - t1, 8, 0.5, 7); c.glowAt(hit, 0.6, WHITE, 0.8 * a); c.ring(hit, [1, 0, 0], 0.15 + (t - t1) * 0.06, 0.05, 0, TAU, PALE, 0.7 * a); }
      }
    },
  });

  // ---------------------------------------------------------------- Closing Seams (Signature, Level 10)
  const CS_C = [5.2, 0, -0.2], CS_Z = [[-0.5, -0.3], [0.45, 0.35], [-0.1, 0.8], [0.7, -0.6], [0.05, -0.05]].map(([x, z]) => [CS_C[0] + x, 0, CS_C[2] + z]);
  scene({
    id: 'closingseams', name: 'Closing Seams', kind: 'Signature, Level 10', length: 112, night: false,
    cam: { target: [3.3, 1.2, -0.2], yaw: -Math.PI / 2 + 0.34, pitch: 0.07, dist: 9.6 },
    about: 'Every shard leaves the bearer at once, arcs out over a crowd, and cuts a cage of seams round it, the old land behind every one. The foes inside turn, looking for a way out; whoever tries to walk out is cut. The bearer closes a fist, and all of them slam at once: one flash, and glass breaks on everyone inside. Then the shards fly home.',
    beats: [[0, 'Both hands rise'], [6, 'Every shard leaves the body'], [16, 'Each cuts a seam round the crowd'], [28, 'A cage, the old land behind every side of it'], [50, 'A fist'], [53, 'They all slam at once'], [55, 'Glass breaks on every foe inside'], [62, 'The shards fly home']],
    build: ['A cage is a ring of ordinary seams placed by one paced job, so each opens as its shard arrives', 'The ring on the ground shows the area before it closes (rule 3)', 'Slamming hits everything inside the ring once, not once per seam'],
    draw(c, t) {
      const P = [0, 0, 0], up = smooth(0, 6, t) * (1 - smooth(46, 50, t)), fist = smooth(48, 52, t) * (1 - smooth(68, 78, t)), N = 5, out = [], glint = [];
      const pose = { raiseR: 0.3 + 1.7 * up + 1.2 * fist, raiseL: 0.3 + 1.6 * up + 0.2 * fist, spreadR: 0.35 * up, spreadL: 0.45 * up, lean: -0.08 * up + 0.16 * fist, headPitch: -0.12 * up, legR: 0.3 * fist, legL: -0.25 * fist };
      K.figure(c, 'hero', P, 0, pose);
      for (let i = 0; i < N; i++) {
        const a = i / N * TAU - Math.PI / 2, n = [Math.cos(a), 0, Math.sin(a)], D = add(CS_C, add(mul(n, 2.25), [0, 1.35, 0])), L = 2.7, f0 = 6 + i * 1.5, f1 = f0 + 10, home = slot(P, 0, pose, i).mid, back = 60 + i * 1.6;
        out.push(t >= f0 && t < back + 10); glint.push(fade(t - back - 10, 10, 0.5, 8));
        sent(c, { at: D, u: norm([0.1 * Math.sin(i * 2.1), 1, 0]), L }, home, f0, f1, 53, back + 10, home, t, { seed: 90 + i * 3, maxW: 0.8, n: Math.abs(n[2]) < 0.6 ? norm([n[0], 0, n[2] + 0.9]) : n, rise: 2.4, lift: 1.8 });
      }
      shardBody(c, P, 0, pose, t, { lv: 10, frac: 0.2 + 0.3 * smooth(10, 50, t) * (1 - smooth(60, 90, t)), out, glint });
      const cage = smooth(8, 22, t) * (1 - smooth(51, 54, t));
      if (c.soft()) c.ring(add(CS_C, [0, 0.04, 0]), UP, 2.25, 0.3, 0, TAU, VIOLET_D, 0.35 * cage);
      if (c.glow()) {
        c.ring(add(CS_C, [0, 0.05, 0]), UP, 2.25, 0.22, 0, TAU, VIOLET, 0.55 * cage); c.disc(add(CS_C, [0, 0.04, 0]), UP, 2.25, OLD_HAZE, 0.16 * cage, 0.16 * cage);
        c.glowAt(add(CS_C, [0, 1.2, 0]), 3.4, WHITE, 0.4 * fade(t - 53, 8, 0.3, 7));
        if (t > 53 && t < 68) c.ring(add(CS_C, [0, 0.06, 0]), UP, 2.25 + 0.16 * (t - 53), 0.2, 0, TAU, PALE, 0.7 * (1 - (t - 53) / 15));
      }
      CS_Z.forEach((Z, i) => {
        const dir = norm(add(sub(Z, CS_C), [0.02, 0, 0.01])), look = Math.sin(t * 0.09 + i * 1.7) * 1.5 * smooth(18, 28, t);
        zombie(c, Z, Math.PI + look, t, { still: t > 18, hits: [[54, 1.1, true]], over: 13, seed: i, dir, lift: 0.5, armour: { helmet: i % 2 === 0 } });
        shatter(c, chest(Z, 1.3), add(dir, [0, 0.3, 0.4]), 0.45, 54, t, 100 + i, { flash: i < 2 });
      });
    },
  });

  // ---------------------------------------------------------------- Drawing Cut's two evolutions
  const TC = [[0, {}], [6, C1[0]], [9, C1[1]], [14, C2[0]], [17, C2[1]], [22, C1[0]], [25, C1[1]], [40, { raise: 1.2, yaw: -0.1 }], [52, { raise: 1.2 }], [56, { raise: 1.9, headPitch: -0.1 }], [74, { raise: 0.9 }], [100, {}]];
  const TC_CUTS = [[6.5, 8.6, 8], [14.5, 16.6, 16], [22.5, 24.6, 24]];
  const TC_AT = [[1.15, 1.0, -0.9], [1.75, 1.95, -1.1], [2.3, 0.95, -1.2], [1.05, 1.95, 0.1], [2.75, 1.85, -0.6], [1.7, 0.75, 0.5], [2.35, 1.5, 0.35], [0.85, 0.8, 0.8], [3.2, 1.0, 0.2]];
  const OC = [[0, {}], [6, { raise: 0.45, spread: -0.55, yaw: 0.85, lean: 0.22, legR: 0.55, legL: -0.45, raiseL: 0.7, spreadL: -0.5 }], [26, { raise: 0.45, spread: -0.6, yaw: 0.95, lean: 0.28, legR: 0.6, legL: -0.5, raiseL: 0.7, spreadL: -0.5 }], [30, { raise: 1.5, spread: 0.1, yaw: -0.55, lean: 0.2, legR: 0.65, legL: -0.5, raiseL: 0.6, spreadL: 0.7 }], [66, { raise: 1.45, spread: 0.1, yaw: -0.5, lean: 0.15, legR: 0.6, legL: -0.45, raiseL: 0.6, spreadL: 0.6 }], [84, { raise: 0.6 }], [100, {}]];
  scene({
    id: 'evolutions', name: 'Thousand Cuts or One Cut', kind: 'Drawing Cut\'s evolution, Level 10', length: 100, night: false,
    cam: { target: [2.2, 1.35, -0.1], yaw: -Math.PI / 2 + 0.36, pitch: 0.05, dist: 7.0 },
    camFor(o) { return o.v === 'one' ? { target: [5.4, 1.6, -0.4], yaw: -Math.PI / 2 + 0.3, pitch: 0.05, dist: 11.4 } : this.cam; },
    options: [{ key: 'v', label: 'Pick', start: 0, values: [['many', 'Thousand Cuts'], ['one', 'One Cut']] }],
    about: 'Five times on the way up, the bearer picks one of two versions of a core move, for good. Drawing Cut\'s pair, at Level 10. Thousand Cuts: every cut leaves three small seams for one shard, until the air in front of them is slashed to ribbons; sheathed, they all go at once. One Cut: a long, still wind-up with every shard home, then one draw that cuts everything along 20 blocks in the same instant, through armour, and leaves one seam that long.',
    beats: [[0, 'Three fast cuts'], [8, 'Each leaves three small seams for one shard'], [26, 'Nine of them: the air is slashed to ribbons'], [56, 'Sheathed'], [58, 'All nine slam at once']],
    beatsBy: { one: [[0, 'Low and still, every shard home'], [6, 'A silver plan runs out along the whole cut'], [27, 'One draw'], [30, 'Everything along it is cut in the same instant'], [36, 'One seam, end to end, the old land all along it'], [44, 'And they fall'], [70, 'It slams']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['Thousand Cuts: three windows are one shard\'s one entity, so nine seams cost three', 'One Cut\'s line is fixed when the wind-up starts and shown for its whole 20 ticks, so moving beats it', 'An evolution is one node with two choices, as Aurora\'s and Sunborn\'s are'],
    draw(c, t) {
      const P = [0, 0, 0];
      if (this.opt.v === 'many') {
        const lost = TC_CUTS.filter((x, i) => t >= x[2] && t < 65 + 3.3 * i).length;
        const g = fighter(c, P, TC, t, { body: { lv: 10, out: t < 90 ? [1, 1, 1, 1, 1] : [] }, blade: smooth(0, 4, t) * (1 - smooth(82, 90, t)), n: 5, lost, len: LEN[10] });
        TC_CUTS.forEach(([a, b, t0], i) => {
          const s = cutSeam(P, TC, a, b, LEN[10]), v = norm(cross(s.u, [0, 0, 1]));
          for (let j = 0; j < 3; j++) {
            const q = i * 3 + j, e = { at: TC_AT[q], u: norm(add(s.u, mul(v, 0.35 * (j - 1)))), L: 1.05 + 0.3 * hash(151, q) }, to = lerp(g.hand, g.tip, 0.9), tt = t0 + j * 0.8, slam = 57 + 1.1 * q;
            if (j === 0) hung(c, e, tt, slam, slam + 8, to, t, { seed: 160 + i * 5, maxW: 0.34 });
            else { seam(c, e.at, e.u, e.L, smooth(tt, tt + 3, t) * (1 - smooth(slam - 2.5, slam, t)), t, { seed: 160 + i * 5 + j, maxW: 0.32 }); snap(c, e.at, e.L * 0.6, slam, t, 170 + i * 3 + j, 0.35); }
          }
        });
        [[2.2, -0.8], [2.35, 0.75], [3.3, -0.1]].forEach(([x, z], i) => { const h = [8, 16, 24][i]; zombie(c, [x + (i === 2 ? 0.03 * (24 - Math.min(t, 24)) : 0), 0, z], Math.PI, t, { hits: [[h, 0.25, false], [58 + i, 1.4, true]], over: 13, seed: i, still: t > h, armour: { helmet: i === 1 } }); shatter(c, faceOf(P, [x, 0, z], 1.35), [-1, 0, 0], 0.42, h, t, 180 + i); shatter(c, chest([x, 0, z], 1.2), [-1, 0, 0.5], 0.5, 58 + i, t, 185 + i, { flash: false }); });
        return;
      }
      const LINE = { at: [6.6, 1.32, -0.45], u: norm([1, 0.02, 0]), L: 11.5 }, coil = smooth(2, 10, t) * (1 - smooth(27, 28, t)), run = easeOut(clamp((t - 27) / 4, 0, 1));
      const g = fighter(c, P, OC, t, { body: { lv: 10, out: t < 90 ? [1, 1, 1, 1, 1] : [], frac: 0.15 }, blade: smooth(0, 6, t) * (1 - smooth(82, 90, t)), n: 5, lost: t >= 29 && t < 80 ? 1 : 0, len: LEN[10] });
      seamPlan(c, LINE.at, LINE.u, LINE.L, coil, t);
      if (c.glow()) { c.glowAt(lerp(g.hand, g.tip, 0.5), 0.5 + 0.2 * Math.sin(t * 0.6), PALE, 0.5 * coil); const x = 0.9 + 11.5 * run; if (t >= 27 && t < 33) { c.glowAt([x, 1.35, -0.4], 1.1, WHITE, 0.8 * (1 - smooth(30, 33, t))); c.line([0.9, 1.33, -0.4], [x, 1.34, -0.4], 0.26, WHITE, 0.2, 0.9 * (1 - smooth(29, 33, t))); } }
      hung(c, LINE, 29, 70, 80, g.tip, t, { seed: 190, maxW: 0.62, width: 0.62, n: [0, 0.05, 1] });
      [[2.7, 0.2], [4.6, -0.2], [6.3, 0.3], [8.1, -0.1], [9.9, 0.25]].forEach(([x, z], i) => { const Z = [x, 0, z], h = 28 + 0.6 * i; zombie(c, [x + 0.02 * (28 - Math.min(t, 28)), 0, z], Math.PI, t, { hits: [[h, 0.05, false], [44 + 1.5 * i, 0.7, true]], over: 13, seed: i, still: t > 27, armour: { helmet: i % 2 === 0, chest: i % 2 === 0 } }); shatter(c, chest(Z, 1.33), [0, 0, 1], 0.5, h, t, 195 + i, { flash: false }); });
    },
  });

  // ---------------------------------------------------------------- Shatterpoint and breaking (the overcharge)
  const SP_WINS = [[42, 52], [92, 102]], SP_DIR = [0.1, -1.0, -2.1, -3.2];
  const turned = (kf, y) => Object.assign({}, kf, { yaw: kf.yaw + y });
  const SP_KEYS = [[0, { raise: 0.25, raiseL: 0.25 }], [18, { raise: 0.7, raiseL: 0.7, spreadL: 1.2, spread: 1.2, headPitch: -0.3, lean: -0.1 }], [26, { raise: 0.6, spread: -0.3, lean: 0.12 }],
    [43, turned(C1[0], SP_DIR[0])], [47, turned(C1[1], SP_DIR[0])], [63, turned(C2[0], SP_DIR[1])], [67, turned(C2[1], SP_DIR[1])], [93, turned(C3[0], SP_DIR[2])], [98, turned(C3[1], SP_DIR[2])], [113, turned(C1[0], SP_DIR[3])], [117, turned(C1[1], SP_DIR[3])],
    [132, { raise: 1.0, yaw: -3.9 }], [146, { raise: 1.1, raiseL: 1.1, spread: 1.0, spreadL: 1.0, lean: -0.28, yaw: -4.5, headPitch: -0.4 }], [168, { raise: 1.1, raiseL: 1.1, spread: 1.0, spreadL: 1.0, lean: -0.28, yaw: -4.5, headPitch: -0.4 }],
    [178, { raise: 0.5, raiseL: 0.6, lean: 0.35, yaw: -4.5, headPitch: 0.4, legR: 0.3, legL: -0.2 }], [205, { raise: 0.25, yaw: -4.5 }]];
  const SP_CUTS = [[43.5, 46.6, 45], [63.5, 66.6, 65], [93.6, 97.6, 96], [113.5, 116.6, 115]], SP_FOE = [[0.1, 46, 52], [-1.0, 66, 66], [-2.1, 96, 102], [-3.2, 116, 116]].map(([a, h, f]) => [2.35 * Math.cos(a), 2.35 * Math.sin(a), h, f]);
  scene({
    id: 'shatterpoint', name: 'Shatterpoint', kind: 'The overcharge, and breaking', length: 205,
    cam: { target: [0, 1.15, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.24, dist: 8.6 },
    about: 'Every use cracks the shards, and when every one is cracked they ring. Pressing Drawing Cut and Step Aside together breaks them on purpose. For 8 seconds (shorter here) every seam the bearer cuts stays open and costs nothing, and their heart skips every 2 seconds, freezing the foes and never them. The old land opens wider and wider round them. Then they break: every seam slams, every shard tears out and sticks in the ground, and time stops for everyone near for a moment, the bearer too. The shards crawl home, or are picked up by walking over them.',
    beats: [[0, 'Every shard is cracked: they ring'], [18, 'Broken on purpose: Shatterpoint'], [42, 'The heart skips; the foes freeze, never the bearer'], [45, 'A cut. Its seam stays open, for free'], [65, 'Another'], [92, 'Another skip, another cut'], [115, 'The old land opens all round them'], [146, 'Then they break: every seam slams, every shard tears out'], [150, 'They stick in the ground; time stops for everyone near'], [168, 'Time runs again'], [174, 'The shards crawl home']],
    build: ['It drives the same clock the skipped beats use: foes read it, the bearer doesn\'t', 'The seams cut during it are one list, closed at once when it ends', 'The shards in the ground are markers, never items anyone else can take'],
    draw(c, t) {
      const P = [0, 0, 0], on1 = smooth(18, 24, t) * (1 - smooth(144, 148, t)), ring = Math.max(0, ...SP_WINS.map(([a, b]) => smooth(a, a + 1.5, t) * (1 - smooth(b, b + 4, t))));
      const stop = t >= 146 && t < 168, stopK = smooth(146, 148, t) * (1 - smooth(166, 170, t)), mt = held(t, 148, 168), wt = t - frozenBy(t, SP_WINS) - frozenBy(t, [[146, 168]]);
      const homeAt = i => 174 + i * 2.2 + 10, out = [0, 1, 2, 3, 4, 5, 6].map(i => t > 22 && t < homeAt(i));
      for (const [a] of SP_WINS) heart(c, P, a - 14, t, 5);
      const g = fighter(c, P, SP_KEYS, mt, { body: { lv: 20, frac: t < 146 ? 1 : 1 - smooth(174, 200, t), out, ring: t < 20 ? 1 : 0.3 * on1, beat: Math.max(...SP_WINS.map(([a]) => beatK(t, a - 14)), on1 * 0.4), glint: out.map((_, i) => fade(t - homeAt(i), 10, 0.5, 8)) }, blade: t < 146 ? smooth(22, 28, t) : 0, n: 7, len: LEN[20], cracks: 1, glassed: stopK });
      stutterRing(c, P, 4.2, Math.max(on1 * 0.35, ring), t, 51, 16); stutterRing(c, P, 3.7, stopK, t, 52, 20, 2.8);
      if (c.glow()) { for (const [a] of SP_WINS) c.glowAt(chest(P), 4, WHITE, 0.3 * fade(t - a, 4, 0.3, 3)); c.glowAt(chest(P), 3.4, WHITE, 0.6 * fade(t - 146, 7, 0.3, 6)); c.glowAt(chest(P), 2.2, VIOLET, 0.6 * fade(t - 18, 12, 1, 10)); if (t > 146 && t < 160) c.ring([0, 0.06, 0], UP, 0.5 + 0.55 * (t - 146), 0.3, 0, TAU, PALE, 0.7 * (1 - (t - 146) / 14)); }
      SP_CUTS.forEach(([a, b, t0], i) => {
        const s = cutSeam(P, SP_KEYS, a, b, LEN[20]), r = norm([s.at[0], 0, s.at[2]]), at = add(s.at, add(mul(r, 0.75), [0, 0.15, 0])), L = 2.3 + 0.7 * smooth(t0, 144, t), slam = 146 + i * 0.7;
        seam(c, at, norm(lerp(s.u, UP, 0.45)), L, smooth(t0, t0 + 4, t) * (1 - smooth(slam - 2, slam, t)), t, { seed: 60 + i * 3, maxW: 0.85, n: Math.abs(r[2]) < 0.5 ? [r[0] * 0.5, 0, 0.9] : r }); snap(c, at, L, slam, t, 62 + i);
      });
      SP_FOE.forEach(([zx, zz, hitAt, fallAt], i) => {
        const dir = norm([zx, 0, zz]), Z = add([zx, 0, zz], mul(dir, 0.022 * Math.max(0, hitAt - 8 - wt - (i > 1 ? 10 : 0)))), frozen = SP_WINS.some(([a, b]) => t >= a && t < b) || stop;
        zombie(c, Z, yawTo(Z, P), t, { clock: wt, still: frozen || t > hitAt, hits: [[fallAt, 1.3, true]], over: 14, glassed: frozen && t < fallAt ? 0.8 : 0, seed: i, dir });
        shatter(c, sub(chest(Z, 1.3), mul(dir, 0.28)), mul(dir, -1), 0.45, hitAt, held(t, hitAt + 2, fallAt), 70 + i);
      });
      if (t >= 146) for (let i = 0; i < 7; i++) {
        const a = i / 7 * TAU + 0.4, G = [Math.cos(a) * (1.4 + 0.9 * hash(80, i)), 0.02, Math.sin(a) * (1.4 + 0.9 * hash(80, i))], piece = add(g.hand, mul(g.dir, 0.06 + (i + 0.5) / 7 * 1.25)), home = slot(P, g.yaw, g.pose, i).mid, hk = homeAt(i);
        if (t < 152) flyShard(c, k => arc(piece, G, 1.2)(easeOut(k)), (t - 146) / 6, t, 1.4);
        else if (t < hk - 10) { const tilt = norm([Math.cos(a) * 0.5, 1, Math.sin(a) * 0.5]); sliver(c, sub(G, mul(tilt, 0.08)), add(G, mul(tilt, 0.36)), 0.07); if (c.glow()) c.glowAt(G, 0.35, VIOLET, 0.45); }
        else if (t < hk) flyShard(c, k => bez(G, lerp(G, [0, 0.05, 0], 0.7), home, k), (t - (hk - 10)) / 10, t);
      }
    },
  });

  // ---------------------------------------------------------------- The broken blade (from Level 20)
  // Hiro's sword is never whole again (the user, December 25, 2026): on the hilt its pieces hang apart, and never join.
  /** The blade's places with no shard in them at each Level the pieces can be drawn (the rest are steel). */
  const LIGHT_AT = { 20: [2, 5], 30: [] };
  const lightsOf = (lv, extra = {}) => { const r = Array(9).fill(null); for (const i of LIGHT_AT[lv]) r[i] = 1; for (const [i, k] of Object.entries(extra)) r[i] = k; return r; };
  const LONG = 1.6, APART = 0.085;
  /** The hilt in the hand g has, the pieces over it (o.dir turns it from the arm's line). Returns where its blade starts, its line and its tip. */
  function sword(c, P, keys, t, g, o = {}) {
    const tipAt = x => armGeo(P, track(keys, x)).tip, vel = sub(tipAt(t + 0.6), tipAt(t - 0.6)), dir = norm(o.dir || g.dir), edge = o.edge || (len(vel) > 0.03 ? vel : add(fwd(g.yaw), UP)), grip = add(g.hand, mul(dir, 0.15));
    hilt(c, sub(g.hand, mul(dir, 0.2)), dir, { hum: 1 });
    blade(c, grip, dir, edge, t, { n: 9, len: LONG, gap: APART, askew: 1, light: lightsOf(o.lv || 30, o.extra), cracks: o.cracks == null ? 0.2 : o.cracks });
    return { grip, dir, tip: add(grip, mul(dir, LONG)) };
  }
  const RF = [[0, { raise: 0.25, yaw: 1.25 }], [6, { raise: 0.35, spread: 0.1, yaw: 1.25, lean: 0.08 }], [13, { raise: 1.15, spread: -0.62, yaw: 1.3, headPitch: 0.35, raiseL: 1.0, spreadL: -0.55, lean: 0.12 }], [18, { raise: 1.15, spread: -0.62, yaw: 1.3, headPitch: 0.35, raiseL: 1.0, spreadL: -0.55, lean: 0.16 }],
    [38, { raise: 0.75, spread: 1.35, yaw: 1.05, headPitch: -0.3, raiseL: 0.35, spreadL: 0.6, lean: -0.14, legR: -0.15, legL: 0.15 }], [47, { raise: 2.75, spread: 0.12, yaw: 0.6, headPitch: -0.25, lean: -0.05 }], [62, { raise: 2.75, spread: 0.12, yaw: 0.5, headPitch: -0.2, lean: -0.05 }], [68, { raise: 2.9, yaw: 0.45, lean: -0.14, legR: -0.3, legL: 0.35, raiseL: 0.8 }], [73, { raise: 1.05, spread: -0.12, yaw: -0.25, lean: 0.3, legR: 0.6, legL: -0.5, raiseL: 0.5, spreadL: 0.6 }], [90, { raise: 1.0, spread: -0.1, yaw: -0.2, lean: 0.22, legR: 0.55, legL: -0.45, raiseL: 0.4, spreadL: 0.4 }], [116, { raise: 1.0 }]];
  scene({
    id: 'reforge', name: 'Drawing it out of yourself', kind: 'The broken blade, from Level 20', length: 120, night: false,
    cam: { target: [0.75, 1.5, 0.1], yaw: -Math.PI / 2 + 0.2, pitch: 0.02, dist: 4.5 },
    options: [{ key: 'lv', label: 'Level', start: 0, values: [[20, '20: seven shards'], [30, '30: all nine']] }],
    about: 'From Level 20 the pieces answer Hiro\'s hilt. The bearer draws them onto it, out of their own body. They press the hilt to their heart, where the blade went in. A seam opens there, warm with the old land\'s evening, and they pull: the pieces come out of their own chest one by one, each stopped just short of the last. The rest fly up from the arm and shoulders. They never join: Hiro\'s sword is broken for good, and the light in the gaps is what cuts. At Level 20 two of its nine places are empty but for a point of light; at 30 there is a piece in each. Then one long stroke, and a seam as tall as a door that needs no shard to hold it.',
    beats: [[0, 'The hilt, taken from the hip'], [13, 'Pressed to the heart, where the blade went in'], [18, 'A seam opens there; they pull'], [22, 'One by one the pieces come out of the chest'], [38, 'The last of those leaves the heart'], [41, 'The last pieces fly up from the arm and shoulders'], [50, 'All there, and none of them joined: a sheen runs from piece to piece, and the hilt hums'], [70, 'One long stroke'], [73, 'A seam as tall as a door; it lasts a minute, with no shard in it']],
    build: ['It is the hilt item; its renderer draws each of the nine places as steel, empty or cracked, from the bearer\'s own shards', 'Each piece appears at its own tick (one timing function for the server and the drawing), and is thrown back from the one before', 'On the hilt is a second stance on the same fighting style: the five keys change, the dodge is gone, and the heart doesn\'t skip'],
    draw(c, t) {
      const lv = this.opt.lv, P = [0, 0, 0], kf = track(RF, t), g = armGeo(P, kf), n = COUNT[lv], HEART = K.bodyPoint(P, g.yaw, [2.4 * PX, 19.5 * PX, -1.4 * PX], g.pose.lean);
      const pull = t >= 13 && t < 42, free = smooth(38, 44, t), dist = len(sub(HEART, g.hand)), toHeart = norm(sub(HEART, g.hand)), dir = t < 8 ? norm([-0.2, -0.6, 0.4]) : norm(lerp(toHeart, g.dir, free));
      K.figure(c, 'hero', P, g.yaw, g.pose);
      // which places are out: the first five or six come out of the chest as the hand draws away, the rest fly to the tip
      const place = i => { const s = (i + 0.5) / 9; return add(add(g.hand, mul(dir, 0.15 + 0.06 + s * LONG)), mul(fwd(g.yaw), -0.0)); };
      const pulledAt = i => { for (let x = 16; x <= 40; x += 0.5) { const k2 = track(RF, x), gg = armGeo(P, k2), H = K.bodyPoint(P, gg.yaw, [2.4 * PX, 19.5 * PX, -1.4 * PX], gg.pose.lean); if (len(sub(H, gg.hand)) > 0.2 + (i + 0.75) / 9 * LONG) return x; } return 41 + 1.6 * (i - 4) + 4; };
      const at = [...Array(9).keys()].map(pulledAt), light = LIGHT_AT[lv];
      shardBody(c, P, g.yaw, g.pose, t, { lv, frac: 0.2, beat: Math.max(beatK(t, 12), fade(t - 18, 24, 4, 6)), out: Array(n).fill(0).map((_, i) => t > 18 + i * 3) });
      if (t < 6) hilt(c, K.bodyPoint(P, g.yaw, [3.6 * PX, 13.2 * PX, -4.7 * PX]), mv(rotY(-g.yaw), norm([-1, -0.42, -0.05])));
      else hilt(c, sub(g.hand, mul(dir, 0.2)), dir, { hum: smooth(14, 22, t) });
      const vel = sub(armGeo(P, track(RF, t + 0.6)).tip, armGeo(P, track(RF, t - 0.6)).tip), edge = t > 44 && len(vel) > 0.03 ? vel : add(UP, mul(fwd(g.yaw), 0.4));
      const lights = Array(9).fill(null); for (const i of light) lights[i] = smooth(at[i], at[i] + 3, t);
      if (t > 14) blade(c, add(g.hand, mul(dir, 0.15)), dir, edge, t, { n: 9, len: LONG, gap: APART, askew: 1, away: at.map(x => t < x), light: lights, cracks: lv >= 30 ? 0.25 : 0.4 });
      at.forEach((x, i) => {
        if (light.includes(i)) return;
        if (x > 41 && t >= x - 5 && t < x) flyShard(c, k => arc(slot(P, g.yaw, g.pose, i % n).mid, place(i), 0.7)(k), (t - x + 5) / 5, t, 1.2);
        if (c.glow()) { const a = fade(t - x, 7, 0.3, 6), q = x > 41 ? place(i) : HEART; if (a > 0) { c.glowAt(q, 0.32, WHITE, 0.7 * a); c.ring(q, x > 41 ? dir : fwd(g.yaw), 0.1 + (t - x) * 0.05, 0.045, 0, TAU, VIOLET, 0.8 * a); } }
      });
      // the seam at the heart
      const op = smooth(15, 21, t) * (1 - smooth(39, 43, t));
      seam(c, add(HEART, mul(fwd(g.yaw), 0.05)), UP, 0.62, op, t, { seed: 5, maxW: 0.15, n: fwd(g.yaw), pulse: 0.3 }); if (t > 40) snap(c, add(HEART, mul(fwd(g.yaw), 0.05)), 0.3, 42, t, 9);
      if (c.glow()) { c.glowAt(HEART, 0.9, OLD_SUN, 0.45 * op); const k = (t - 50) / 9; if (k > 0 && k < 1) c.glowAt(add(g.hand, mul(dir, 0.2 + 1.45 * k)), 0.4, WHITE, 0.9 * Math.sin(Math.PI * k)); }
      // one long stroke
      seam(c, [2.15, 1.5, -0.15], norm([-0.34, 1, 0]), 3.3, smooth(71, 75, t), t, { seed: 120, maxW: 0.85, n: norm([0.1, 0, 1]) });
      if (c.glow()) c.glowAt([2.0, 1.5, 0], 1.3, VIOLET, 0.5 * fade(t - 71.5, 6, 0.5, 5));
      zombie(c, [2.4 + 0.02 * (70 - Math.min(t, 70)), 0, 0.35], Math.PI, t, { hits: [[72, 1.9, true]], over: 13, lift: 0.4, armour: { helmet: true, chest: true } }); shatter(c, [2.1, 1.5, 0.35], [-1, 0, 0.4], 0.55, 72, t, 130, { flash: false });
    },
  });

  const HC = [[0, { raise: 0.5, spread: 0.2, yaw: 0.2 }], [14, { raise: 2.95, spread: 0.1, yaw: 0.5, lean: -0.16, legR: -0.35, legL: 0.4, raiseL: 0.9 }], [20, { raise: 3.0, spread: 0.1, yaw: 0.55, lean: -0.2, legR: -0.4, legL: 0.45, raiseL: 1.0 }], [24, { raise: 1.05, spread: -0.1, yaw: -0.3, lean: 0.36, legR: 0.7, legL: -0.55, raiseL: 0.5, spreadL: 0.8 }], [44, { raise: 1.0, spread: -0.1, yaw: -0.25, lean: 0.28, legR: 0.6, legL: -0.5, spreadL: 0.6 }], [64, { raise: 0.95 }], [110, { raise: 0.95 }]];
  const RD = [[0, { raise: 0.6 }], [14, { raise: 1.35, spread: 0.6, yaw: 1.35, lean: 0.12, legR: 0.45, legL: -0.4, raiseL: 0.9, spreadL: -0.4 }], [20, { raise: 1.35, spread: 0.65, yaw: 1.5, lean: 0.16, legR: 0.5, legL: -0.45, raiseL: 0.9, spreadL: -0.4 }], [30, { raise: 1.5, spread: 0.3, yaw: 1.5 - TAU - 0.9, lean: 0.2, legR: 0.5, legL: -0.45, raiseL: 0.6, spreadL: 0.9 }], [48, { raise: 1.4, spread: 0.3, yaw: 1.4 - TAU - 0.9, lean: 0.14, legR: 0.4, legL: -0.35, spreadL: 0.7 }], [66, { raise: 0.6, yaw: -TAU }], [110, { raise: 0.5, yaw: -TAU }]];
  const TA = [[0, { raise: 0.5 }], [6, { raise: 1.35, spread: -0.35, raiseL: 1.25, spreadL: -0.3, lean: 0.1, legR: 0.35, legL: -0.3 }], [84, { raise: 1.35, spread: -0.35, raiseL: 1.25, spreadL: -0.3, lean: 0.1, legR: 0.35, legL: -0.3 }], [100, { raise: 0.5 }]];
  const TA_S = { at: [0.82, 1.45, 0.0], u: norm([0.16, 1, -0.45]), L: 2.1 }, TA_B = { at: [8.3, 2.55, -2.4], u: norm([0.1, 1, 0]), L: 2.4 }, TA_K = [11.4, 0, -0.2];
  scene({
    id: 'onhilt', name: 'Long Cut, Rend, Turn Aside', kind: 'The broken blade, from Level 20', length: 110,
    cam: { target: [2.6, 1.45, 0], yaw: -Math.PI / 2 + 0.34, pitch: 0.08, dist: 8.2 }, night: false,
    camFor(o) { return o.v === 'rend' ? { target: [0, 1.0, 0], yaw: -Math.PI / 2 + 0.34, pitch: 0.36, dist: 9.4 } : o.v === 'turn' ? { target: [4.9, 1.8, 0], yaw: -Math.PI / 2 + 0.36, pitch: 0.04, dist: 9.6 } : this.cam; },
    options: [{ key: 'v', label: 'Key', start: 0, values: [['long', 'Drawing Cut: Long Cut'], ['rend', 'Sheathe: Rend'], ['turn', 'Exile: Turn Aside']] }],
    about: 'With the pieces on the hilt the five keys keep their ideas but grow longer and lasting. Long Cut: a slow overhead stroke with twice the reach, whose seam stands for a minute with no shard in it. Rend: one great turning cut all round, and every seam left standing shuts with it. Turn Aside: the pieces held across the body. Blows stop dead on the steel, and shots go into the seam along its edge and come out of the one the bearer looks at. There is no dodge while the shards are on the hilt, so they have to do that work.',
    beats: [[0, 'The broken blade, raised slowly overhead'], [20, 'Held a moment at the top'], [22, 'Down'], [24, 'Through everything in reach, armour and all'], [30, 'Its seam stands, taller than a player, for a minute']],
    beatsBy: { rend: [[0, 'Three seams stand from earlier cuts; foes on every side'], [6, 'Low, the sword drawn right back'], [20, 'One great turn'], [24, 'Every seam it passes shuts with it'], [30, 'Every foe, all round, is thrown']], turn: [[0, 'The blade held across the body'], [14, 'An arrow stops dead on the steel'], [30, 'A zombie\'s blow stops on it too, and throws it back'], [44, 'The seam along the edge opens'], [52, 'A shot goes in'], [60, 'Behind the glass'], [70, 'And out of the seam beside the archer']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['A second stance on the same fighting style: the keys ask which stance they are in, never a second kit', 'Long Cut and Rend are telegraphed by their wind-up and by a plan of light where they will land', 'Turn Aside is the shared guard, with the seam as its answer to shots'],
    inLand(c, t) {
      if (this.opt.v !== 'turn') return;
      const k = (t - 57) / 13; if (k <= 0 || k >= 1) return;
      const path = j => bez(TA_S.at, [3.2, 1.0, -7], add(TA_B.at, [0, 0, 0]), j), q = path(k), d = sub(path(Math.min(1, k + 0.02)), path(Math.max(0, k - 0.02)));
      arrowAt(c, q, d); if (c.glow()) { c.glowAt(q, 0.6, WHITE, 0.5); c.ribbonW([0.16, 0.12, 0.08, 0.04, 0].map(j => path(Math.max(0, k - j))), [0, 0.05, 0.08, 0.1, 0.12], WHITE, [0, 0.15, 0.3, 0.5, 0.7]); }
    },
    draw(c, t) {
      const P = [0, 0, 0], v = this.opt.v, keys = v === 'long' ? HC : v === 'rend' ? RD : TA, g = armGeo(P, track(keys, t));
      K.figure(c, 'hero', P, g.yaw, g.pose); shardBody(c, P, g.yaw, g.pose, t, { lv: 30, frac: 0.1, out: Array(9).fill(true) });
      const s = sword(c, P, keys, t, g, v === 'turn' ? { dir: lerp(g.dir, TA_S.u, smooth(2, 7, t) * (1 - smooth(86, 98, t))), edge: [1, 0, 0] } : {});
      if (v === 'long') {
        const S = { at: [2.75, 1.75, -0.15], u: norm([-0.42, 1, 0]), L: 4.0 };
        seamPlan(c, S.at, S.u, S.L, smooth(6, 18, t) * (1 - smooth(22, 24, t)), t);
        seam(c, S.at, S.u, S.L, smooth(23, 27, t), t, { seed: 122, maxW: 1.05, n: norm([0.05, 0, 1]) });
        if (c.glow()) { c.glowAt(S.at, 1.9, WHITE, 0.5 * fade(t - 23, 6, 0.5, 5)); if (t > 23 && t < 36) c.ring([2.6, 0.06, 0], UP, 0.4 + 0.2 * (t - 23), 0.25, 0, TAU, PALE, 0.6 * (1 - (t - 23) / 13)); }
        [[2.5, 0.35], [3.7, 0.1], [4.7, 0.5]].forEach(([x, z], i) => { zombie(c, [x + 0.02 * (22 - Math.min(t, 22)), 0, z], Math.PI, t, { hits: [[23.5 + 0.5 * i, 2.0 - 0.3 * i, true]], over: 14, lift: 0.7, seed: i, armour: { helmet: true, chest: i !== 1 } }); shatter(c, [x - 0.25, 1.4, z], [-1, 0, 0.5], 0.55, 23.5 + 0.5 * i, t, 210 + i, { flash: i === 0 }); });
      } else if (v === 'rend') {
        const angOf = x => track(RD, x).yaw, passed = a => { for (let x = 20; x <= 30; x += 0.25) if (angOf(x) - 0.3 <= a - (a > 1.2 ? TAU : 0)) return x; return 30; };
        if (c.soft()) c.ring([0, 0.04, 0], UP, 3.2, 0.3, 0, TAU, VIOLET_D, 0.3 * smooth(4, 14, t) * (1 - smooth(28, 32, t)));
        if (c.glow()) {
          const tele = smooth(4, 16, t) * (1 - smooth(28, 32, t)); c.ring([0, 0.05, 0], UP, 3.2, 0.2, 0, TAU, VIOLET, 0.55 * tele); c.disc([0, 0.04, 0], UP, 3.2, PALE, 0.1 * tele, 0.1 * tele);
        }
        if (t > 20 && t < 38 && !c.solid()) {
          const pts = [], w = [], al = [], end = Math.min(t, 30), fa = 1 - smooth(30, 38, t);
          for (let j = 0; j <= 26; j++) { const x = Math.max(20, end - 6 * (1 - j / 26)), a = angOf(x) - 0.25; pts.push([Math.cos(a) * 2.5, 1.35, Math.sin(a) * 2.5]); w.push(0.5 * (j / 26) ** 0.7); al.push(fa * (j / 26)); }
          if (c.soft()) c.ribbonW(pts, w.map(x => x * 0.7), PALE, al.map(x => 0.7 * x)); else { c.ribbonW(pts, w.map(x => x * 1.3), VIOLET, al.map(x => 0.6 * x)); c.ribbonW(pts, w.map(x => x * 0.35), WHITE, al.map(x => 0.6 * x)); }
        }
        for (let i = 0; i < 3; i++) { const a = [-1.15, 2.5, -2.4][i], at = flat(2.7, a, 1.4), sl = passed(a); seam(c, at, norm([0.15 * (i - 1), 1, 0]), 2.4, 1 - smooth(sl - 1, sl + 1, t), t, { seed: 130 + i, maxW: 0.7, n: [Math.cos(a), 0, Math.sin(a) + (i ? 0.2 : 0)] }); snap(c, at, 2.4, sl + 1, t, 131 + i); }
        for (let i = 0; i < 6; i++) { const a = i / 6 * TAU + 0.35 - Math.PI, Z = flat(2.35 + 0.012 * (20 - Math.min(t, 20)), a), h = passed(a), d = norm(Z); zombie(c, Z, yawTo(Z, P), t, { hits: [[h, 1.9, true]], dir: d, over: 14, lift: 0.6, seed: i, armour: { helmet: i % 2 === 0 } }); shatter(c, sub(chest(Z, 1.35), mul(d, 0.28)), mul(d, -1), 0.45, h, t, 220 + i, { flash: false }); }
      } else {
        const A = [10.9, 1.45, -0.1], shot = (t0, t1, to) => { if (t >= t0 && t < t1) arrowAt(c, lerp(A, to, (t - t0) / (t1 - t0)), sub(to, A)); }, face = [0.9, 1.35, 0.05];
        K.figure(c, 'skeleton', TA_K, Math.PI, { raiseL: 1.5, hurt: fade(t - 73, 8, 0.5, 6), tumble: -1.4 * easeOut(clamp((t - 73) / 12, 0, 1)) });
        shot(4, 14, face); if (t >= 14 && t < 60) { const e = t - 14, y = Math.max(0.05, 1.35 + 0.05 * e - 0.02 * e * e); arrowAt(c, [1.35 + 0.05 * Math.min(e, 12), y, 0.25 + 0.03 * Math.min(e, 12)], [-0.4, -0.4 * (1 - smooth(6, 12, e)), 0.6 + 0.4 * Math.sin(Math.min(e, 11) * 0.8)]); }
        for (const h of [14, 31]) if (c.glow()) { const a = fade(t - h, 10, 0.5, 9); c.glowAt(face, 0.7, WHITE, 0.7 * a); c.ring(face, [1, 0, 0], 0.15 + 0.09 * (t - h), 0.07, 0, TAU, PALE, 0.8 * a); }
        K.chips(c, face, [1, 0, 0], 14, t, STEEL, 8, 3); shatter(c, face, [1, 0, 0], 0.35, 31, t, 225);
        const zk = smooth(12, 26, t), wind = fade(t - 24, 8, 5, 2), Zx = 4.2 - 2.4 * zk - 0.2 * fade(t - 30, 4, 1, 2);
        zombie(c, [Zx, 0, 0.35], Math.PI, t, { still: t > 26, hits: [[31, 1.9, true]], over: 14, lift: 0.4, pose: { raiseR: 1.5 + wind - 0.5 * smooth(29, 31, t), raiseL: 1.45 + wind - 0.5 * smooth(29, 31, t) } });
        seam(c, TA_S.at, TA_S.u, TA_S.L, smooth(42, 48, t) * (1 - smooth(78, 82, t)), t, { seed: 141, maxW: 0.55, n: norm([0.5, 0, 0.85]), pulse: 0.5 * fade(t - 56, 8, 0.5, 7) });
        seam(c, TA_B.at, TA_B.u, TA_B.L, 1 - smooth(84, 88, t), t, { seed: 143, maxW: 0.65, n: norm([-0.45, 0, 0.9]), pulse: 0.5 * fade(t - 46, 30, 4, 6) }); snap(c, TA_B.at, TA_B.L, 88, t, 144);
        shot(47, 57, TA_S.at);
        const to = [11.3, 1.6, -0.15]; if (t >= 70 && t < 73) { const q = lerp(TA_B.at, to, (t - 70) / 3); arrowAt(c, q, sub(to, TA_B.at)); if (c.glow()) c.line(TA_B.at, q, 0.1, PALE, 0, 0.7); } shatter(c, to, [-0.5, 0.6, 0], 0.45, 73, t, 226);
      }
    },
  });

  // ---------------------------------------------------------------- Waymark: the blade's point, left to mark a place
  const WM_KEYS = [[0, { raise: 1.3 }], [8, { raise: 2.0, headPitch: -0.2 }], [13, { raise: 0.95, lean: 0.25, headPitch: 0.45, legR: 0.3, legL: -0.25 }], [32, { raise: 0.95, lean: 0.25, headPitch: 0.45, legR: 0.3, legL: -0.25 }],
    [40, { raise: 1.35, lean: 0.05 }], [54, { raise: 1.35 }], [62, { raise: 0.5, yaw: -Math.PI / 2 }], [100, { raise: 0.5, yaw: -Math.PI / 2 }]];
  const WM_HAND = armGeo([0, 0, 0], track(WM_KEYS, 20)).hand, WM_AT = [WM_HAND[0], 0, WM_HAND[2]];
  scene({
    id: 'waymark', name: 'Waymark', kind: 'The broken blade, from Level 20', length: 100,
    cam: { target: [0.6, 0.95, 0.1], yaw: -Math.PI / 2 + 0.55, pitch: 0.18, dist: 5.4 },
    about: 'With the pieces on the hilt, Borrowed Ground\'s key marks a place. The bearer drives the blade point first into the ground and draws it out again, and its point stays standing there, humming, with a soft violet light above it that can be seen from far off. Its place on the blade is left empty. A Worldcut can come back to it from anywhere, in any dimension. One waymark at Level 20, two at 25, three at 30: each is a piece of the bearer they do without until they call it home.',
    beats: [[0, 'The broken blade in hand'], [8, 'Raised, point down'], [13, 'Driven into the ground'], [20, 'Held there'], [32, 'Drawn out: the point stays standing'], [36, 'Its place on the blade is empty but for a point of light'], [46, 'The waymark hums where it stands'], [58, 'The bearer walks on; it stays, for a Worldcut to come back to']],
    build: ['A waymark is a record in saved data (owner, dimension, position); the standing shard is drawn from it, so an unloading chunk never loses one', 'Sneaking with the key calls one home from anywhere', 'Its light shows only to its owner and their friends, so it never leads strangers to a base'],
    draw(c, t) {
      const walk = t > 56 ? 0.06 * (t - 56) : 0, P = [0, 0, -walk], kf = track(WM_KEYS, t), step = t > 58 ? 0.5 * Math.sin(t * 0.42) : 0;
      if (t > 56) { kf.legR = step; kf.legL = -step; }
      const g = armGeo(P, kf), planted = smooth(8, 13, t) * (1 - smooth(32, 38, t)), left = t >= 32;
      K.figure(c, 'hero', P, g.yaw, g.pose); shardBody(c, P, g.yaw, g.pose, t, { lv: 30, frac: 0.15, out: Array(9).fill(true) });
      const dir = norm(lerp(g.dir, [0, -1, 0], planted)), Lb = mixN(1.45, Math.max(0.5, g.hand[1] - 0.12), planted);
      hilt(c, sub(g.hand, mul(dir, 0.2)), dir, { hum: 1 });
      blade(c, g.hand, dir, fwd(g.yaw), t, { n: 9, len: Lb, gap: APART * Lb / LONG, askew: 1, light: lightsOf(30, left ? { 8: smooth(34, 40, t) } : {}), cracks: 0.2 });
      shatter(c, add(WM_AT, [0, 0.02, 0]), UP, 0.45, 13, t, 200, { pieces: 7 });
      seam(c, add(WM_AT, [0, 0.015, 0]), [1, 0, 0.35], 1.1, smooth(14, 22, t), t, { n: UP, maxW: 0.3, seed: 210 });
      if (!left) return;
      sliver(c, add(WM_AT, [0, -0.04, 0]), add(WM_AT, [0, 0.6, 0]), 0.1, [1, 0, 0]);
      if (c.glow()) {
        const hum = smooth(32, 44, t), a = 0.85 + 0.15 * Math.sin(t * 0.3);
        for (let k = 0; k < 9; k++) c.glowAt(add(WM_AT, [0, 0.7 + 0.32 * k, 0]), 0.4 - 0.025 * k, VIOLET, 0.3 * (1 - k / 9) * hum * a);
        c.glowAt(add(WM_AT, [0, 0.6, 0]), 0.16, WHITE, 0.85 * hum);
        if (t > 40) { const ph = ((t - 40) / 24) % 1; c.ring(add(WM_AT, [0, 0.03, 0]), UP, 0.25 + 0.7 * ph, 0.06, 0, TAU, VIOLET, 0.55 * hum * (1 - ph)); }
      }
    },
  });

  // ---------------------------------------------------------------- Worldcut: a door to a far place
  const WC_KEYS = [[0, { raise: 0.7 }], [6, { raise: 2.75, headPitch: -0.1 }], [22, { raise: 2.85, headPitch: -0.1, lean: -0.1, legR: -0.25, legL: 0.3 }], [26.5, { raise: 1.0, lean: 0.28, headPitch: 0.15, legR: 0.55, legL: -0.45 }], [38, { raise: 1.05, lean: 0.05 }], [60, { raise: 1.05 }]];
  const WC_DOOR = [2.3, 1.6, -0.1], WC_N = norm([-1, 0, 0.18]), WC_L = 3.3;
  const wcBody = t => ({ p: [0.09 * Math.max(0, t - 62), 0, 0.15 - 0.004 * Math.max(0, t - 62)], s: t > 62 ? 0.5 * Math.sin(t * 0.42) : 0 }), wcPal = t => ({ p: [-2.2 + 0.12 * Math.max(0, t - 28), 0, -0.75 + 0.55 * smooth(28, 60, t)], s: t > 28 ? 0.55 * Math.sin(t * 0.45) : 0 });
  scene({
    id: 'worldcut', name: 'Worldcut', kind: 'The broken blade, from Level 20', length: 118, night: false,
    cam: { target: [1.35, 1.45, 0], yaw: -0.5, pitch: 0.05, dist: 7.0 },
    options: [{ key: 'to', label: 'To', start: 0, values: [['mark', 'A waymark in the mountains'], ['nether', 'The Nether']] }],
    land: (c, o) => o.to === 'nether' ? netherLand(c) : peaksLand(c),
    landSky: o => o.to === 'nether' ? [[0.16, 0.03, 0.04], [0.42, 0.12, 0.08], 1] : [[0.3, 0.55, 0.92], [0.86, 0.94, 1], 1],
    landTint: o => o.to === 'nether' ? [1.25, 0.85, 0.75] : [1.02, 1.04, 1.1],
    about: 'Step Aside\'s key, with the pieces on the hilt. Held, the places the blade can reach ring the hand: the bearer\'s waymarks, in any dimension, and the new world\'s Nether and End once they have been there themselves. A silver plan stands where the door will open. Released, one long stroke cuts a door onto that place, really there behind it: its mountains, its sky, its light on the grass. It stays open for 10 seconds, for anyone. The farther it reaches the more it cracks the steel; cracked through, the pieces burst back into their bearer.',
    beats: [[0, 'The broken blade in hand'], [6, 'Held: the places it can reach ring the hand, and a plan stands where the door will open'], [22, 'One long stroke'], [26, 'A door onto the waymark, far away'], [28, 'The blade takes new cracks'], [40, 'A friend walks through; you see them there'], [64, 'Then the bearer'], [100, 'Behind them it closes']],
    beatsFor(opt) { return opt.to !== 'nether' ? this.beats : this.beats.map(b => b[0] === 26 ? [26, 'A door onto the Nether, at the matching spot'] : b[0] === 28 ? [28, 'Another dimension: many more cracks'] : b); },
    build: ['The view through it is a capture of the far place, sent once as it opens, drawn through the door as every seam is', 'The door is one entity with an end at each place; across dimensions it uses the vanilla dimension change', 'Cracks are the same gauge for both stances, drawn on the steel'],
    inLand(c, t) {
      const B = wcBody(t), F = wcPal(t);
      K.figure(c, 'ally', F.p, 0, { legR: F.s, legL: -F.s, raiseR: -0.7 * F.s, raiseL: 0.7 * F.s });
      const pose = { legR: B.s, legL: -B.s, raiseR: 1.05, raiseL: 0.6 * B.s }; if (t > 60) sword(c, B.p, WC_KEYS, 60, { hand: K.hand(B.p, 0, pose, 1), dir: norm(sub(K.hand(B.p, 0, pose, 1), armPt(B.p, 0, pose, 1, [0, 0, 0]))), yaw: 0 }, { extra: { 8: 1 }, cracks: this.opt.to === 'nether' ? 0.75 : 0.4, edge: UP }); K.figure(c, 'hero', B.p, 0, pose); shardBody(c, B.p, 0, pose, t, { lv: 30, out: Array(9).fill(true) });
    },
    draw(c, t) {
      const nether = this.opt.to === 'nether', HZ = nether ? [1, 0.45, 0.2] : [0.85, 0.94, 1], B = wcBody(t), F = wcPal(t), here = p => dot(sub(chest(p, 1.2), WC_DOOR), WC_N) > 0 || t > 104;
      const open = smooth(25, 30, t) * (1 - smooth(100, 104, t)), kf = track(WC_KEYS, t); if (t > 62) { kf.legR = B.s; kf.legL = -B.s; }
      if (here(B.p) && t < 104) {
        const g = armGeo(B.p, kf); K.figure(c, 'hero', B.p, g.yaw, g.pose); shardBody(c, B.p, g.yaw, g.pose, t, { lv: 30, frac: 0.2, out: Array(9).fill(true) });
        const s = sword(c, B.p, WC_KEYS, t, g, { extra: { 8: 1 }, cracks: 0.12 + (nether ? 0.65 : 0.3) * smooth(25, 29, t) });
        if (c.glow()) {
          const k = (t - 25.5) / 5; if (k > 0 && k < 1) c.glowAt(lerp(s.grip, s.tip, k), 0.4, WHITE, 0.9 * Math.sin(Math.PI * k));
          const ch = smooth(6, 10, t) * (1 - smooth(21, 24, t));
          if (ch > 0) for (let i = 0; i < 5; i++) { const a = i / 5 * TAU + 0.4, p = add(g.hand, [0.17 * Math.cos(a), 0.45 * Math.sin(a), 0.45 * Math.cos(a)]); c.glowAt(p, i === 0 ? 0.24 : 0.13, i === 0 ? HZ : PALE, (i === 0 ? 0.95 : 0.5) * ch); c.glowAt(p, 0.05, WHITE, 0.9 * ch); }
        }
      }
      if (here(F.p) && t < 104) K.figure(c, 'ally', F.p, 0, { legR: F.s, legL: -F.s, raiseR: -0.7 * F.s, raiseL: 0.7 * F.s });
      seamPlan(c, WC_DOOR, UP, WC_L, smooth(6, 18, t) * (1 - smooth(25, 28, t)), t);
      seam(c, WC_DOOR, UP, WC_L, open, t, { seed: 150, maxW: 1.15, width: 1.15, n: WC_N, pulse: 0.3 * Math.max(fade(t - 65, 8, 0.5, 7), fade(t - 86, 8, 0.5, 7)) }); snap(c, WC_DOOR, WC_L, 104, t, 151);
      if (c.glow()) { c.glowAt(WC_DOOR, 1.8, WHITE, 0.5 * fade(t - 25.5, 7, 0.5, 6)); c.disc([1.5, 0.04, 0.1], UP, 2.2, HZ, 0.3 * open, 0); }
    },
  });

  // ---------------------------------------------------------------- Old Self (Signature, Level 25)
  const FIRE = [1, 0.5, 0.13], FIRE_D = [0.85, 0.22, 0.05], FIRE_W = [1, 0.88, 0.55], ICE = [0.66, 0.87, 1], ICE_D = [0.32, 0.58, 0.88];
  /** A gout of flame from a to b: its front at k (0 to 1), dying from the back as k goes on to 2. */
  function jet(c, a, b, k, t, seed) {
    if (k <= 0 || k >= 2 || c.solid()) return;
    const d = sub(b, a), f = norm(d), B = basis(f), tail = Math.max(0, k - 1), head = Math.min(1, k), al = 1 - smooth(1.4, 2, k);
    for (let i = 0; i < 44; i++) {
      const s = tail + (head - tail) * ((hash(seed, i) + t * 0.09) % 1), r = (0.08 + 0.6 * s) * hash(seed, i + 40), p = on(add(a, mul(d, s)), B, hash(seed, i + 80) * TAU + 2 * s, r), w = 0.1 + 0.3 * s, l = 0.34 + 0.4 * s;
      if (c.soft()) c.ribbonW([sub(p, mul(f, l)), p, add(p, mul(f, l * 1.3))], [0.01, w, 0.01], i % 3 ? FIRE : FIRE_D, [0.2 * al, 0.8 * al, 0]);
      else c.glowAt(p, w * 2.2, i % 3 ? FIRE : FIRE_W, 0.28 * al);
    }
    if (c.glow()) c.ribbonW([add(a, mul(d, tail)), add(a, mul(d, (tail + head) / 2)), add(a, mul(d, head))], [0.05 + 0.2 * tail, 0.2, 0.32], FIRE_W, [0.7 * al, 0.6 * al, 0.15 * al]);
  }
  /** Lances of ice from a to b: they shoot out to k (0 to 1), hold, and go to pieces as k goes on to 2. */
  function lances(c, a, b, k, t, seed) {
    if (k <= 0 || k >= 2) return;
    const d = sub(b, a), B = basis(norm(d)), al = 1 - smooth(1.5, 1.9, k);
    for (let i = 0; i < 6; i++) { const q = on(a, B, i / 6 * TAU, i ? 0.16 : 0), e = add(on(b, B, i / 6 * TAU, i ? 0.42 : 0), mul(d, 0.12 * (hash(seed, i) - 0.5))), g = easeOut(clamp(k * 1.3 - 0.25 * hash(seed, i + 9), 0, 1)); if (al > 0.4 || c.glow()) sliver(c, q, lerp(q, e, Math.max(0.02, g)), 0.12 + 0.06 * hash(seed, i + 5), null, al, i % 2 ? ICE : ICE_D); }
    if (c.glow()) c.glowAt(lerp(a, b, 0.6), 1.0, ICE, 0.35 * al);
  }
  const OS_S = [{ at: [1.5, 1.4, -1.5], u: norm([0.05, 1, 0]), L: 2.7 }, { at: [4.5, 1.45, -2.1], u: norm([-0.06, 1, 0]), L: 2.8 }, { at: [7.4, 1.4, -1.4], u: norm([0.1, 1, 0]), L: 2.7 }];
  const OS_Z = [[2.75, 0.8], [5.8, 0.7], [8.5, 0.9]], OS_P = [[1.55, 0, -3.9], [5.1, 0, -4.5], [8.6, 0, -4.0]], OS_T = [34, 60, 86];
  /** The old self: where they are in the old land, which way they face, and how far into a strike. */
  const oldSelfAt = t => {
    const K1 = [[8, [-2.5, 0, -9]], [26, OS_P[0]], [42, OS_P[0]], [54, OS_P[1]], [68, OS_P[1]], [80, OS_P[2]], [96, OS_P[2]], [114, OS_P[0]], [200, OS_P[0]]];
    let i = 0; while (i + 2 < K1.length && t >= K1[i + 1][0]) i++;
    const [ta, a] = K1[i], [tb, b] = K1[i + 1], k = clamp((t - ta) / (tb - ta), 0, 1), moving = len(sub(b, a)) > 0.1 && k > 0 && k < 1, face = Math.max(...OS_T.map(x => smooth(x - 8, x - 4, t) * (1 - smooth(x + 8, x + 12, t))), smooth(112, 116, t)), dir = yawTo(a, b);
    return { p: lerp(a, b, k), yaw: moving ? dir : Math.PI / 2, run: moving ? 0.8 * Math.sin(t * 0.6) : 0, strike: Math.max(...OS_T.map(x => smooth(x - 6, x - 3, t) * (1 - smooth(x + 8, x + 12, t)))), wind: Math.max(...OS_T.map(x => fade(t - x + 7, 6, 4, 1.5))), wave: smooth(114, 122, t) * (1 - smooth(142, 148, t)), face };
  };
  scene({
    id: 'oldself', name: 'Old Self', kind: 'Signature, Level 25', length: 156,
    cam: { target: [3.75, 1.45, -0.4], yaw: -Math.PI / 2 + 0.18, pitch: 0.05, dist: 9.3 },
    options: [{ key: 'p', label: 'The power you lost', start: 0, values: [['fire', 'Pyrokinesis'], ['ice', 'Cryokinesis']] }],
    about: 'In the old world there is a you who never crossed, and still has the power you lost. For 10 seconds they come when called. They stand in the old land, no steel in them, seen through every seam that looks their way, and run from one to the next, striking out through each with a move of that power. So the more seams the bearer leaves about a fight, the more places the old self can reach. They never step out: that is the one thing they can\'t do. When it ends, they raise a hand, and so does the bearer.',
    beats: [[0, 'Three seams left about the fight'], [6, 'A hand on the heart: the bearer calls'], [14, 'Someone comes running, over there'], [26, 'It is you, the one who never crossed'], [34, 'Out of the first seam, with the power you lost'], [44, 'They run; you see them pass'], [60, 'Out of the second'], [86, 'And the third'], [116, 'They raise a hand'], [122, 'So does the bearer'], [146, 'And the seams close']],
    build: ['One body in the old land, seen through every seam at once: nothing is copied per seam', 'The strike is a real move of the power the player had before the crossing (recorded when the hole takes it), run by that power\'s own code from the seam\'s mouth', 'A player who had no power before gets the blade\'s cut instead'],
    inLand(c, t) {
      const S = oldSelfAt(t), pose = { raiseR: 0.2 - S.run + 1.4 * S.strike + 0.9 * S.wind + 2.3 * S.wave, raiseL: 0.2 + S.run + 1.3 * S.strike, spreadR: 0.35 * S.wave + 0.2 * Math.sin(t * 0.5) * S.wave, legR: S.run + 0.35 * S.strike, legL: -S.run - 0.3 * S.strike, lean: 0.15 * Math.abs(S.run) + 0.18 * S.strike - 0.25 * S.wind };
      if (t > 10) K.figure(c, 'hero', S.p, S.yaw, pose);
      const col = this.opt.p === 'ice' ? ICE : FIRE, h = K.hand(S.p, S.yaw, pose, 1); if (c.glow() && t > 10) { c.glowAt(h, 0.35, col, 0.6 + 0.4 * S.wind); }
      OS_T.forEach((x, i) => { const to = chest([OS_Z[i][0], 0, OS_Z[i][1]], 1.2), k = (t - x + 3) / 5; (this.opt.p === 'ice' ? lances : jet)(c, add(OS_P[i], [0, 1.35, 0.6]), to, k < 1 ? k : 1 + Math.max(0, t - x - 9) / 9, t, 300 + i); });
    },
    draw(c, t) {
      const P = [-1.3, 0, 0.7], ice = this.opt.p === 'ice', call = smooth(3, 9, t) * (1 - smooth(18, 24, t)), wave = smooth(120, 127, t) * (1 - smooth(142, 148, t));
      const pose = { raiseR: 0.35 + 0.8 * call + 2.1 * wave, spreadR: -0.75 * call + 0.3 * wave, raiseL: 0.25, lean: 0.06 * call }, yaw = -0.35 - 0.5 * wave;
      K.figure(c, 'hero', P, yaw, pose); shardBody(c, P, yaw, pose, t, { lv: 20, frac: 0.3, out: [1, 1, 1], beat: beatK(t, 6) }); heart(c, P, 6, t, 4);
      OS_S.forEach((s, i) => hung(c, s, -10, 146 + i, 156, slot(P, yaw, pose, i).mid, t, { seed: 310 + i * 4, maxW: 0.95, n: norm([[0.05, 0.12, -0.3][i], 0, 1]), pulse: 0.6 * fade(t - OS_T[i] + 3, 14, 3, 8) }));
      OS_T.forEach((x, i) => {
        const Z = [OS_Z[i][0], 0, OS_Z[i][1]], to = chest(Z, 1.2), from = add(OS_P[i], [0, 1.35, 0.6]), q = (OS_S[i].at[2] - from[2]) / (to[2] - from[2]), mouth = lerp(from, to, q), k = (t - x + 0.6) / 4, far = lerp(mouth, to, ice ? 1.12 : 1.5);
        (ice ? lances : jet)(c, mouth, far, k < 1 ? k : 1 + Math.max(0, t - x - 9) / 9, t, 300 + i);
        if (c.glow()) { const a = fade(t - x, 16, 2, 9); c.disc([mouth[0] + 0.6, 0.04, mouth[2] + 1.6], UP, 2.4, ice ? ICE : FIRE, 0.4 * a, 0); c.glowAt(mouth, 0.9, ice ? ICE : FIRE_W, 0.6 * a); }
        zombie(c, Z, Math.PI - 0.3, t, { hits: [[x + 2, 2.0, true]], dir: norm([0.35, 0, 1]), over: 15, lift: 0.6, seed: i, armour: { helmet: i === 1 } });
        shatter(c, chest(Z, 1.25), [0, 0.2, -1], 0.45, x + 2, t, 320 + i, { flash: false }); if (c.glow()) c.glowAt(chest(Z, 1.2), 1.4, ice ? ICE : FIRE, 0.8 * fade(t - x - 2, 12, 1, 10));
      });
    },
  });

  // ---------------------------------------------------------------- The three Supers
  const TD_C = [4.4, 0, -0.2], TD_N = 7, tdAng = i => (138 + 43 * ((i * 3) % TD_N)) / 360 * TAU;
  const OR_C = [0.4, 0, 0], OR_N = 5, orAng = (i, t) => i / OR_N * TAU + 0.012 * t + 0.25;
  const CR = { at: [3.2, 2.05, -0.5], u: UP, L: 4.4 }, CR_N = norm([-0.5, 0, 0.87]);
  const crWalk = [[-2.6, 1.6, 26, 0.16], [-3.6, 0.1, 34, 0.17], [0.4, 3.2, 40, 0.14], [-0.6, 0.6, 84, 0.13]];
  const crAt = (i, t) => { const [x, z, t0, v] = crWalk[i], to = sub([CR.at[0], 0, CR.at[2]], [x, 0, z]), d = norm(to), s = v * Math.max(0, t - t0); return { p: add([x, 0, z], mul(d, s)), yaw: Math.atan2(d[2], d[0]), run: t > t0 ? 0.7 * Math.sin(t * 0.55 + i) : 0 }; };
  /** A far shore by day: sand, a sea, a hut and its fire (somewhere the bearer stood today). */
  function shoreLand(c) {
    const sea = x => -11 + 2.4 * Math.sin(x * 0.16), H = (x, z) => z < sea(x) ? -0.4 : Math.round(smooth(6, 40, z) * 5 + smooth(18, 46, Math.abs(x - 2)) * 6 * smooth(-30, -6, z));
    terrain(c, H, (x, z, h) => h % 1 ? [0.2, 0.52, 0.82] : z < sea(x) + 9 ? [0.9, 0.82, 0.58] : [0.4, 0.62, 0.28], () => [0.8, 0.7, 0.48], 28, 64);
    lowSun(c, [0.5, 0.75, -1], 5, [1, 0.98, 0.88]);
    if (!c.solid()) { if (c.glow()) c.glowAt([4.6, 0.6, -5.2], 1.3, [1, 0.6, 0.2], 0.8); return; }
    c.box([13.4, 1.5, -13], 2, 1.5, 1.8, 0, 0, 0, [0.66, 0.5, 0.32], 1); for (let r = 0; r < 4; r++) c.box([13.4, 3.2 + 0.4 * r, -13], 2.3, 0.21, 2.1 * (1 - 0.25 * r), 0, 0, 0, [0.5, 0.36, 0.2], 1); c.box([12.6, 0.95, -11.15], 0.45, 0.95, 0.06, 0, 0, 0, [0.35, 0.24, 0.15], 1);
    c.box([4.6, 0.15, -5.2], 0.5, 0.15, 0.12, 0.5, 0, 0, [0.35, 0.24, 0.15], 1); c.box([4.6, 0.15, -5.2], 0.5, 0.15, 0.12, -0.7, 0, 0, [0.35, 0.24, 0.15], 1); c.box([4.6, 0.4, -5.2], 0.16, 0.25, 0.16, 0.4, 0, 0, [1.4, 0.8, 0.25], 1);
    for (const [x, z] of [[-3, -7], [14, -5], [-9, -4], [18, -10]]) { for (let k = 0; k < 5; k++) c.box([x + 0.12 * k * k * 0.5, 0.6 + 1.1 * k, z], 0.24, 0.58, 0.24, 0, 0, 0, [0.52, 0.38, 0.24], 1); for (let k = 0; k < 6; k++) { const a = k / 6 * TAU; c.box([x + 1.1 + Math.cos(a), 5.75, z + Math.sin(a)], 1.0, 0.09, 0.3, -a, 0, -0.3, [0.28, 0.55, 0.22], 1); } }
    for (let i = 0; i < 16; i++) c.box([-50 + 100 * hash(651, i), 17 + 7 * hash(652, i), -58 + 40 * hash(653, i)], 3 + 5 * hash(654, i), 0.5, 2 + 3 * hash(655, i), 0, 0, 0, [1, 1, 1], 1);
  }
  scene({
    id: 'supers', name: 'The three Supers', kind: 'One for each class, Level 15', length: 130, night: false,
    cam: { target: [3.0, 1.3, -0.3], yaw: -Math.PI / 2 + 0.22, pitch: 0.12, dist: 9.6 },
    camFor(o) { return o.v === 'side' ? { target: [1.6, 1.2, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.2, dist: 10.6 } : o.v === 'roads' ? { target: [1.6, 1.9, 0.2], yaw: -Math.PI / 2 + 0.24, pitch: 0.04, dist: 10.2 } : this.cam; },
    options: [{ key: 'v', label: 'Super', start: 0, values: [['doors', 'Offense: Thousand Doors'], ['side', 'Defense: Other Side'], ['roads', 'Support: Crossroads']] }],
    land: (c, o) => o.v === 'roads' ? shoreLand(c) : oldLand(c),
    landSky: o => o.v === 'roads' ? [[0.28, 0.56, 0.95], [0.82, 0.93, 1], 1] : OLD_SKY, landTint: o => o.v === 'roads' ? [1.05, 1.03, 1] : OLD_TINT,
    about: 'Thousand Doors: seams open all round one target, and out of each steps another you, who runs it through and is gone into the next. Other Side: for 8 seconds a ring of seams circles the whole team. Every arrow and blow goes into it and comes back out at whoever made it. Crossroads: a door as tall as a house to anywhere the bearer has stood today, open 15 seconds, for everyone.',
    beats: [[0, 'One big target'], [6, 'Seams open all round it'], [26, 'Out of each steps another you'], [30, 'Each runs it through and is gone into the next seam'], [66, 'The bearer last'], [74, 'Every seam slams at once']],
    beatsBy: { side: [[0, 'A team, with archers on every side'], [8, 'A ring of seams opens round them'], [24, 'And turns, slowly'], [32, 'Arrows go in'], [44, 'And come back out at whoever fired'], [70, 'A zombie\'s blow comes out behind it'], [112, 'The ring closes']], roads: [[0, 'A long way from anywhere'], [6, 'A stroke with both hands'], [14, 'A door as tall as a house, onto a shore they left this morning'], [34, 'Everyone runs for it'], [60, 'You can see them there, on the sand'], [84, 'The bearer goes last'], [112, 'It shuts on the zombies\' noses']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['Each is one object on Ultimates, on the Y key, with its own ring of ordinary seams', 'The other yous are the player\'s real skin, armour and held items (Likeness), as every copy in the mod is', 'Crossroads remembers the places a bearer stood today as a short list in their saved data, never a free teleport'],
    inLand(c, t) {
      const v = this.opt.v;
      if (v === 'roads') for (let i = 0; i < 4; i++) { const W = crAt(i, t); if (dot(sub(chest(W.p, 1.2), CR.at), CR_N) > 0.4) continue; const past = -dot(sub(chest(W.p, 1.2), CR.at), CR_N), stopAt = 3.4 + 0.8 * i, p = past > stopAt ? add(W.p, mul(fwd(W.yaw), -(past - stopAt) / Math.max(0.3, -dot(fwd(W.yaw), CR_N)))) : W.p, go = past > stopAt ? 0 : W.run, yaw = past > stopAt ? W.yaw + Math.PI * 0.8 : W.yaw, pose = { legR: go, legL: -go, raiseR: -0.7 * go + (past > stopAt ? 0.3 : 0), raiseL: 0.7 * go }; K.figure(c, i === 3 ? 'hero' : 'ally', p, yaw, pose); if (i === 3) shardBody(c, p, yaw, pose, t, { lv: 20 }); }
      if (v === 'side') OR_SHOTS.forEach(s => { const k = (t - s.in) / (s.out - s.in); if (k <= 0 || k >= 1) return; const path = j => bez(s.a, add(lerp(s.a, s.b, 0.5), [0, 0.6, -3.2]), s.b, j), q = path(k), d = sub(path(Math.min(1, k + 0.03)), path(Math.max(0, k - 0.03))); arrowAt(c, q, d); if (c.glow()) c.glowAt(q, 0.5, WHITE, 0.5); });
    },
    draw(c, t) {
      const v = this.opt.v, P = [0, 0, 0];
      if (v === 'doors') {
        const ch = smooth(2, 7, t) * (1 - smooth(58, 62, t)), last = clamp((t - 66) / 6, 0, 1), hits = [];
        for (let i = 0; i < TD_N; i++) {
          const a = tdAng(i), n = [Math.cos(a), 0, Math.sin(a)], D = add(TD_C, add(mul(n, 2.7), [0, 1.4, 0])), t0 = 6 + i * 2, u = norm([0.12 * Math.sin(i * 3), 1, 0]), sl = 74 + 0.3 * i;
          seamPlan(c, D, u, 2.7, smooth(t0 - 5, t0, t) * (1 - smooth(t0, t0 + 3, t)), t); seam(c, D, u, 2.7, smooth(t0, t0 + 4, t) * (1 - smooth(sl - 2, sl, t)), t, { seed: 330 + i * 3, maxW: 0.8, n }); snap(c, D, 2.7, sl, t, 340 + i);
          // another you: out of this seam, through the target, into the one across
          const g0 = 26 + i * 4.6, k = (t - g0) / 9, a2 = (138 + 43 * (((i * 3) % TD_N + 3) % TD_N)) / 360 * TAU, A = add(TD_C, mul(n, 2.7)), B = add(TD_C, [2.7 * Math.cos(a2), 0, 2.7 * Math.sin(a2)]), mid = add(TD_C, add(mul(n, -0.75), [0, 0, 0.9])), way = q => bez(A, mid, B, q); hits.push(g0 + 4.2);
          if (k > 0 && k < 1) {
            const p = way(k), yaw = yawTo(way(Math.max(0, k - 0.05)), way(Math.min(1, k + 0.05))), K2 = [[0, Object.assign({}, (i % 2 ? C2 : C1)[0], { legR: 0.8, legL: -0.7, lean: 0.35 })], [0.42, Object.assign({}, (i % 2 ? C2 : C1)[0], { legR: 0.8, legL: -0.7, lean: 0.35 })], [0.62, Object.assign({}, (i % 2 ? C2 : C1)[1], { legR: -0.6, legL: 0.7, lean: 0.3 })], [1, { legR: 0.7, legL: -0.7, lean: 0.3 }]].map(([q, kf]) => [g0 + 9 * q, turned(Object.assign({ yaw: 0 }, kf, { yaw: 0.4 * (kf.yaw || 0) }), yaw)]);
            fighter(c, p, K2, t, { body: { lv: 20, out: Array(7).fill(1) }, blade: 1, n: 7, len: LEN[20] });
            if (c.glow()) c.ribbonW([0.3, 0.2, 0.1, 0].map(q => chest(way(Math.max(0, k - q)), 1.2)), [0.05, 0.25, 0.4, 0.5], VIOLET, [0, 0.12, 0.25, 0.35]);
          }
        }
        const Hk = [[0, { raise: 0.5 }], [7, { raise: 1.9, raiseL: 1.9, spread: 0.6, spreadL: 0.6, lean: -0.1, headPitch: -0.1 }], [58, { raise: 1.7, raiseL: 1.7, spread: 0.5, spreadL: 0.5 }], [64, Object.assign({}, C2[0], { lean: 0.1, legR: -0.4, legL: 0.5 })], [70, Object.assign({}, C2[1], { lean: 0.35, legR: 0.8, legL: -0.6 })], [92, { raise: 0.8, lean: 0.1 }], [130, {}]], Hp = [3.0 * smooth(63, 69, t), 0, 0.2];
        fighter(c, Hp, Hk, t, { body: { lv: 20, frac: 0.2, out: Array(7).fill(1) }, blade: 1, n: 7, len: LEN[20] });
        zombie(c, TD_C, Math.PI, t, { still: true, hits: [...hits.map(h => [h, 0, false]), [70, 2.4, true]], over: 15, lift: 0.8, armour: { helmet: true, chest: true } });
        hits.forEach((h, i) => { const a = tdAng(i); shatter(c, add(chest(TD_C, 1.0 + 0.15 * (i % 4)), [0.3 * Math.cos(a), 0, 0.3 * Math.sin(a)]), [Math.cos(a), 0.2, Math.sin(a)], 0.42, h, t, 350 + i, { flash: false }); if (c.glow()) c.glowAt(chest(TD_C, 1.2), 0.6, WHITE, 0.6 * fade(t - h, 5, 0.5, 4)); }); shatter(c, chest(TD_C, 1.3), [-1, 0, 0.3], 0.8, 70, t, 360);
        if (c.glow()) c.ring(add(TD_C, [0, 0.05, 0]), UP, 2.7, 0.2, 0, TAU, VIOLET, 0.5 * smooth(4, 14, t) * (1 - smooth(72, 76, t)));
        return;
      }
      if (v === 'side') {
        const arms = smooth(3, 8, t) * (1 - smooth(108, 116, t)), pose = { raiseR: 0.3 + 2.2 * arms, raiseL: 0.3 + 2.2 * arms, spreadR: 0.5 * arms, spreadL: 0.5 * arms };
        K.figure(c, 'hero', OR_C, 0, pose); shardBody(c, OR_C, 0, pose, t, { lv: 20, out: t > 8 && t < 118 ? Array(7).fill(1) : [] });
        K.figure(c, 'ally', add(OR_C, [-0.95, 0, 0.75]), Math.PI * 0.8, { raiseR: 1.4, raiseL: 1.2 }); K.figure(c, 'ally', add(OR_C, [-0.5, 0, -1.0]), -1.2, { raiseR: 0.4, raiseL: 0.3 });
        const op = i => smooth(8 + 2 * i, 13 + 2 * i, t) * (1 - smooth(110, 113, t));
        for (let i = 0; i < OR_N; i++) { const a = orAng(i, t), D = add(OR_C, [2.5 * Math.cos(a), 1.35, 2.5 * Math.sin(a)]), pu = Math.max(0, ...OR_SHOTS.filter(s => s.i === i || s.j === i).map(s => Math.max(s.i === i ? fade(t - s.in, 8, 0.5, 7) : 0, s.j === i ? fade(t - s.out, 8, 0.5, 7) : 0))); seam(c, D, UP, 2.6, op(i), t, { seed: 370 + i * 3, maxW: 0.68, n: [Math.cos(a), 0, Math.sin(a)], pulse: 0.6 * pu }); snap(c, D, 2.6, 113, t, 380 + i); }
        const Rk = smooth(8, 22, t) * (1 - smooth(110, 113, t)); if (c.soft()) c.ring(add(OR_C, [0, 0.04, 0]), UP, 2.5, 0.26, 0, TAU, VIOLET_D, 0.35 * Rk); if (c.glow()) { c.ring(add(OR_C, [0, 0.05, 0]), UP, 2.5, 0.2, 0, TAU, VIOLET, 0.5 * Rk); c.disc(add(OR_C, [0, 0.04, 0]), UP, 2.5, OLD_HAZE, 0.14 * Rk, 0.14 * Rk); }
        OR_ARCH.forEach((A, i) => { const s = OR_SHOTS.find(x => x.arch === i), h = s.out + 5, d = norm(sub(A, OR_C)); K.figure(c, 'skeleton', A, yawTo(A, OR_C), { raiseL: 1.5, hurt: fade(t - h, 8, 0.5, 6), tumble: -1.4 * easeOut(clamp((t - h) / 12, 0, 1)) }); const bow = chest(A, 1.4), mark = sub(chest(A, 1.3), mul(d, 0.2)); if (t >= s.in - 10 && t < s.in) arrowAt(c, lerp(bow, s.a, (t - s.in + 10) / 10), sub(s.a, bow)); if (t >= s.out && t < h) { const q = lerp(s.b, mark, (t - s.out) / 5); arrowAt(c, q, sub(mark, s.b)); if (c.glow()) c.line(sub(q, mul(norm(sub(mark, s.b)), 1.4)), q, 0.09, PALE, 0, 0.7); } shatter(c, mark, mul(d, -1), 0.42, h, t, 390 + i); });
        const Z = [3.7 + 0.03 * (62 - Math.min(t, 62)), 0, 0.9]; zombie(c, Z, Math.PI, t, { still: t > 62, hits: [[72, 0.8, true]], fwd: true, dir: [-0.8, 0, 0.5], over: 13, pose: { raiseR: 1.5 + 1.0 * fade(t - 62, 9, 5, 3), raiseL: 1.45 + 1.0 * fade(t - 62, 9, 5, 3) } }); shatter(c, [4.0, 1.4, 0.8], [1, 0.2, 0], 0.5, 72, t, 399);
        return;
      }
      const cut = [[0, { raise: 0.6 }], [6, { raise: 2.9, raiseL: 2.8, lean: -0.14, legR: -0.3, legL: 0.3 }], [10, { raise: 2.9, raiseL: 2.8, lean: -0.16, legR: -0.3, legL: 0.3 }], [14, { raise: 1.0, raiseL: 0.8, lean: 0.34, legR: 0.6, legL: -0.5 }], [30, { raise: 1.1, lean: 0.05 }], [80, { raise: 1.1, spread: 0.3 }], [86, { raise: 0.4 }]];
      const front = p => dot(sub(chest(p, 1.2), CR.at), CR_N) > 0.02, open = smooth(12, 20, t) * (1 - smooth(110, 114, t));
      for (let i = 0; i < 4; i++) {
        const W = crAt(i, t); if (!front(W.p) || t > 112) continue;
        if (i < 3) { K.figure(c, 'ally', W.p, W.yaw, { legR: W.run, legL: -W.run, raiseR: -0.8 * W.run, raiseL: 0.8 * W.run, lean: 0.1 * Math.abs(W.run) }); continue; }
        const kf = turned(track(cut, t), W.yaw); if (t > 84) { kf.legR = W.run; kf.legL = -W.run; }
        const g = armGeo(W.p, kf); K.figure(c, 'hero', W.p, g.yaw, g.pose); shardBody(c, W.p, g.yaw, g.pose, t, { lv: 20, out: t < 80 ? Array(7).fill(1) : [] }); if (t < 80) blade(c, g.hand, g.dir, UP, t, { n: 7, len: LEN[20], k: 1 - smooth(72, 80, t) });
      }
      seamPlan(c, CR.at, UP, CR.L, smooth(2, 9, t) * (1 - smooth(12, 15, t)), t); seam(c, CR.at, UP, CR.L, open, t, { seed: 400, maxW: 1.7, width: 1.7, n: CR_N, pulse: 0.2 * fade(t - 84, 20, 10, 6) }); snap(c, CR.at, CR.L, 114, t, 401);
      if (c.glow()) { c.glowAt(CR.at, 2.2, WHITE, 0.5 * fade(t - 12, 8, 0.5, 7)); c.disc([2.2, 0.04, 0.9], UP, 2.8, [0.85, 0.94, 1], 0.3 * open, 0); }
      for (let i = 0; i < 3; i++) { const Z = [-6.2 - 0.8 * i + 0.062 * Math.min(t, 112), 0, [1.4, 0.3, 2.2][i] - 0.012 * t]; zombie(c, Z, 0, t, { seed: i, still: t > 112 }); }
    },
  });
  const OR_ARCH = [[7.4, 0, -2.6], [7.0, 0, 2.6], [-4.4, 0, -2.2]];
  /** Each shot: fired by an archer into seam i at `in`, out of seam j at `out` (a and b: where, as the ring turns). */
  const OR_SHOTS = [[0, 34, 46], [1, 52, 62], [2, 84, 94]].map(([arch, tin, tout]) => {
    const near = (t, p) => { let b = 0, m = 1e9; for (let i = 0; i < OR_N; i++) { const a = orAng(i, t), D = add(OR_C, [2.5 * Math.cos(a), 1.35, 2.5 * Math.sin(a)]), d = len(sub(D, chest(p, 1.35))); if (d < m) { m = d; b = i; } } return b; };
    const pos = (i, t) => { const a = orAng(i, t); return add(OR_C, [2.5 * Math.cos(a), 1.4, 2.5 * Math.sin(a)]); }, i = near(tin, OR_ARCH[arch]), j = near(tout, OR_ARCH[arch]) === i ? (i + 1) % OR_N : near(tout, OR_ARCH[arch]);
    return { arch, in: tin, out: tout, i, j, a: pos(i, tin), b: pos(j, tout) };
  });

  window.SKETCHES = { power: 'Worldwalking', scenes };
}
