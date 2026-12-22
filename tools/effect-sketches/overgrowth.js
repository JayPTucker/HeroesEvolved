// Overgrowth's effect sketches (docs/overgrowth.md). Everything Overgrowth draws follows five rules, so it reads as one power:
//  1. Green is growing, bark is holding, blossom is ready. No other colours.
//  2. Grown, never scaled: the tip travels along a path with its end curled up; behind it the stem thickens, bark climbs, and
//     leaves unfold one after another.
//  3. Seed leaves show the plan: a pair of them comes up at every place something is about to be.
//  4. Solid, by day and by night: leaves and bark are lit shapes. Only blossom may glow, and faintly.
//  5. Picking takes it all the way down: what strikes leaves from the plant, and what's left goes brown and falls.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, UP, rgb, rotX, rotY, rotZ, mm, mv, PX } = K;

  // ---------------------------------------------------------------- palette (one per power)
  const LEAF_L = rgb(0x86b04c), LEAF = rgb(0x2f7d3c), LEAF_D = rgb(0x1a5230);
  const BARK_L = rgb(0xb48c5e), BARK = rgb(0x6d4830), BARK_D = rgb(0x432c1f);
  const PINK_L = rgb(0xffcad0), PINK = rgb(0xf97f98), PINK_D = rgb(0xb03350);
  const DEAD = rgb(0x8a6a48), STONE = rgb(0x7f7f83), GRASS = [0.36, 0.6, 0.24], DIRT = rgb(0x7a573a), WATER = [0.09, 0.2, 0.33];

  const mixN = (a, b, k) => a + (b - a) * k;
  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const chest = (p, y = 1.1) => [p[0], p[1] + y, p[2]];
  const walkTo = (a, b, t0, t1, t) => lerp(a, b, smooth(t0, t1, t));
  const line = (a, b, t0, t1, t) => lerp(a, b, clamp((t - t0) / (t1 - t0), 0, 1));
  /** Rule 4: a plant's own colour, lifted a little at night so it reads against dark ground. */
  const own = (c, col) => c.daylight > 0.7 ? col : mul(col, 1.5);
  /** A lit triangle whose light comes from whichever of its sides looks up (or toward n). */
  function tri(c, a, b, d, col, n) {
    let m = norm(cross(sub(b, a), sub(d, a)));
    if ((n ? dot(m, n) : m[1]) < 0) m = mul(m, -1);
    const k = c.lit(m[0], m[1], m[2], col);
    c.v(a, k, 1); c.v(b, k, 1); c.v(d, k, 1);
  }
  const shade = (c, p, r, a = 0.3) => { if (c.soft() && a > 0) c.disc([p[0], p[1] + 0.014, p[2]], UP, r, [0, 0, 0], a * (c.daylight > 0.7 ? 1 : 0.8), 0); };

  // ---------------------------------------------------------------- paths
  /** A smooth path through points: its length, and where it is and which way it goes s blocks along. */
  function mkPath(pts, raw) {
    const out = [];
    if (raw) out.push(...pts);
    else {
      const n = pts.length;
      for (let i = 0; i + 1 < n; i++) {
        const a = pts[Math.max(0, i - 1)], b = pts[i], d = pts[i + 1], e = pts[Math.min(n - 1, i + 2)], m = Math.max(3, Math.ceil(dist(b, d) * 3));
        for (let j = 0; j < m; j++) {
          const k = j / m, k2 = k * k, k3 = k2 * k;
          out.push([0, 1, 2].map(x => 0.5 * (2 * b[x] + (d[x] - a[x]) * k + (2 * a[x] - 5 * b[x] + 4 * d[x] - e[x]) * k2 + (3 * b[x] - a[x] - 3 * d[x] + e[x]) * k3)));
        }
      }
      out.push(pts[n - 1]);
    }
    const cum = [0];
    for (let i = 1; i < out.length; i++) cum.push(cum[i - 1] + dist(out[i - 1], out[i]));
    const L = cum[cum.length - 1];
    const at = s => {
      if (s <= 0) return out[0];
      if (s >= L) return out[out.length - 1];
      let lo = 0, hi = cum.length - 1;
      while (hi - lo > 1) { const m = (lo + hi) >> 1; if (cum[m] <= s) lo = m; else hi = m; }
      return lerp(out[lo], out[hi], (s - cum[lo]) / Math.max(1e-6, cum[hi] - cum[lo]));
    };
    const dir = s => { const x = clamp(s, 0.08, Math.max(0.08, L - 0.08)); return norm(sub(at(x + 0.08), at(x - 0.08))); };
    return { len: L, at, dir };
  }
  /** The same path, every point moved by X. */
  const moved = (P, X) => !X ? P : { len: P.len, at: s => X(P.at(s)), dir: s => { const x = clamp(s, 0.08, Math.max(0.08, P.len - 0.08)); return norm(sub(X(P.at(x + 0.08)), X(P.at(x - 0.08)))); } };
  /** A turn by angle about an axis through o. */
  const turnAbout = (o, axis, angle) => { const a = norm(axis), cs = Math.cos(angle), sn = Math.sin(angle); return p => { const v = sub(p, o); return add(o, add(add(mul(v, cs), mul(cross(a, v), sn)), mul(a, dot(a, v) * (1 - cs)))); }; };

  // ---------------------------------------------------------------- a plant's shapes
  /** A round stem through points, each with its own radius and colour. */
  function tube(c, pts, rad, col, sides = 5) {
    if (!c.solid() || pts.length < 2) return;
    const n = pts.length;
    let u = basis(norm(sub(pts[1], pts[0])))[0], prev = null;
    for (let i = 0; i < n; i++) {
      const d = norm(sub(pts[Math.min(n - 1, i + 1)], pts[Math.max(0, i - 1)]));
      u = norm(sub(u, mul(d, dot(u, d))));
      const v = cross(d, u), ring = [];
      for (let j = 0; j < sides; j++) { const a = j / sides * TAU; ring.push(add(mul(u, Math.cos(a)), mul(v, Math.sin(a)))); }
      if (prev) for (let j = 0; j < sides; j++) {
        const k = (j + 1) % sides, m = norm(add(ring[j], ring[k])), ca = c.lit(m[0], m[1], m[2], col[i - 1]), cb = c.lit(m[0], m[1], m[2], col[i]);
        const A = add(pts[i - 1], mul(prev[j], rad[i - 1])), B = add(pts[i - 1], mul(prev[k], rad[i - 1])), D = add(pts[i], mul(ring[k], rad[i])), E = add(pts[i], mul(ring[j], rad[i]));
        c.v(A, ca, 1); c.v(B, ca, 1); c.v(D, cb, 1); c.v(A, ca, 1); c.v(D, cb, 1); c.v(E, cb, 1);
      }
      prev = ring;
    }
  }
  /** A leaf from b along d, L long and w to each side; open 0 (folded shut) to 1 (spread and hanging a little). */
  function leaf(c, b, d, L, w, open, col) {
    if (!c.solid() || L < 0.02) return;
    let side = cross(d, UP); side = len(side) < 0.05 ? [1, 0, 0] : norm(side);
    const n = norm(cross(side, d)), f = 0.2 + 1.15 * open, sx = Math.sin(f) * w, up = Math.cos(f) * w, tip = add(add(b, mul(d, L)), [0, -0.2 * L * open, 0]);
    const m0 = add(b, mul(d, 0.3 * L)), m1 = add(add(b, mul(d, 0.68 * L)), [0, -0.05 * L * open, 0]);
    for (const s of [1, -1]) {
      const q0 = add(m0, add(mul(side, s * sx), mul(n, up))), q1 = add(m1, add(mul(side, s * sx * 0.74), mul(n, up * 0.74))), k = mul(col, s > 0 ? 1.1 : 0.84);
      tri(c, b, q0, m1, k); tri(c, q0, q1, m1, k); tri(c, m1, q1, tip, k);
    }
  }
  /** A five-petalled blossom facing n; open 0 (a bud) to 1. */
  function flower(c, at, n, r, open, seed = 0) {
    if (open <= 0.02 || r <= 0.01) return;
    n = norm(n);
    if (c.solid()) {
      const b = basis(n), th = 0.16 + 1.12 * open, R = r * (0.45 + 0.55 * open);
      for (let i = 0; i < 5; i++) {
        const a = i / 5 * TAU + seed, rad = add(mul(b[0], Math.cos(a)), mul(b[1], Math.sin(a))), sd = add(mul(b[0], -Math.sin(a)), mul(b[1], Math.cos(a)));
        const d = add(mul(n, Math.cos(th)), mul(rad, Math.sin(th))), o = add(at, mul(rad, r * 0.06)), m = add(o, mul(d, R * 0.62)), w = R * 0.4;
        const e = add(o, mul(d, R)), l = add(m, mul(sd, w)), q = add(m, mul(sd, -w)), l1 = add(e, mul(sd, w * 0.52)), q1 = add(e, mul(sd, -w * 0.52)), in1 = own(c, PINK), out = own(c, PINK_L);
        tri(c, o, l, q, in1, n); tri(c, l, l1, q1, out, n); tri(c, l, q1, q, out, n);
      }
      c.shard(add(at, mul(n, -0.04 * r)), add(at, mul(n, 0.34 * r)), 0.17 * r, 5, 0, own(c, PINK_D), 1);
    }
    if (c.glow() && c.daylight < 0.7) c.glowAt(add(at, mul(n, 0.1)), r * 1.5, PINK, 0.12 * open);
  }
  /** One loose petal (or, given a colour, a loose leaf). */
  function petal(c, p, r, spin, col = PINK_L) {
    if (!c.solid() || r <= 0.004) return;
    const M = mm(rotY(spin), mm(rotX(spin * 1.7), rotZ(spin * 0.8))), q = [[-1, 0, 0], [0.1, 0, 0.62], [1, 0, 0.1], [0.1, 0, -0.62]].map(v => add(p, mv(M, mul(v, r)))), k = own(c, col);
    tri(c, q[0], q[1], q[2], k); tri(c, q[0], q[2], q[3], k);
  }
  /** Petals let go at t0: out, then down like petals. */
  function puff(c, at, t0, t, o = {}) {
    const e = t - t0, life = o.life || 34, n = o.n || 14, out = o.out == null ? 1.3 : o.out;
    if (!c.solid() || e < 0 || e > life) return;
    for (let i = 0; i < n; i++) {
      const sd = (o.seed || 1) * 31 + i, a = hash(sd, 1) * TAU, k = 1 - Math.exp(-e * 0.16), up = (o.up == null ? 0.7 : o.up) * hash(sd, 2), r = out * (0.35 + 0.65 * hash(sd, 3)) * k;
      const p = add(at, [Math.cos(a) * r + 0.12 * Math.sin(e * 0.3 + i), up * k * 1.6 - 0.0022 * e * e * (0.6 + 0.8 * hash(sd, 4)) - 0.012 * e, Math.sin(a) * r + 0.12 * Math.cos(e * 0.26 + i)]);
      p[1] = Math.max(p[1], (o.floor || 0) + 0.03);
      petal(c, p, (o.r || 0.085) * (1 - smooth(life * 0.75, life, e)), e * 0.22 * (p[1] > 0.05 ? 1 : 0) + i, o.col || (i % 3 ? PINK_L : PINK));
    }
  }
  /** Rule 3: a pair of seed leaves, k from 0 (under the soil) to 1 (open). */
  function seedling(c, at, k, yaw = 0, s = 1) {
    if (!c.solid() || k <= 0.02) return;
    const h = 0.17 * s * easeOut(k), top = add(at, [0, h, 0]), open = smooth(0.35, 1, k);
    c.box(add(at, [0, h / 2, 0]), 0.014 * s, h / 2, 0.014 * s, 0, 0, 0, own(c, LEAF_L), 1);
    for (const sg of [0, Math.PI]) { const d = norm(add(mul(fwd(yaw + sg), 0.25 + 0.75 * open), [0, 1 - 0.72 * open, 0])); leaf(c, top, d, 0.17 * s * (0.4 + 0.6 * k), 0.075 * s, 0.9, own(c, LEAF_L)); }
  }
  const thorn = (c, at, d, L, w = 0.028) => { if (c.solid() && L > 0.01) c.shard(at, add(at, mul(d, L)), w, 3, 0, own(c, BARK_L), 1); };

  /**
   * Rule 2: a stem grown g blocks along path P. o: r (radius at the root), tip (its share of that at the far end), fat (how far
   * behind the tip it is full), bark (0 to 1), curl (0 to 1: how tightly the end is rolled), roll (the way it rolls),
   * leaves (blocks apart; 0 none), leaf (their length), thorns (blocks apart), blooms ([share of the length, open, size]),
   * dead (0 to 1), from (leave out the first part), seed, sway.
   */
  function stem(c, P, g, o = {}) {
    g = clamp(g, 0, P.len);
    if (g < 0.04) return;
    const r = o.r || 0.08, tip = o.tip == null ? 0.35 : o.tip, fat = o.fat || 1.2, bark = o.bark == null ? 1 : o.bark, dead = o.dead || 0, seed = o.seed || 0, from = Math.min(o.from || 0, g * 0.9), t = c.time();
    const sw = s => { const k = (o.sway || 0) * (s / P.len) ** 2; return [k * Math.sin(t * 0.09 + seed * 1.7), 0, k * Math.cos(t * 0.075 + seed)]; };
    const A = s => add(P.at(s), sw(s)), back = s => smooth(0, fat, g - s), R = s => r * mixN(1, tip, s / P.len) * (0.16 + 0.84 * back(s));
    if (c.solid()) {
      const n = Math.max(3, Math.ceil((g - from) / (o.step || 0.24))), pts = [], rad = [], col = [];
      for (let i = 0; i <= n; i++) {
        const s = mixN(from, g, i / n), k = bark * smooth(fat * 0.25, fat * 1.3, g - s);
        pts.push(A(s)); rad.push(R(s)); col.push(own(c, mixc(mixc(mixc(LEAF_L, LEAF, smooth(0, 0.6, g - s)), mixc(BARK, BARK_D, 0.25 * (i % 2)), k), DEAD, dead * 0.85)));
      }
      const cu = (o.curl || 0) * (1 - dead);
      if (cu > 0.03) {
        let h = P.dir(g), p = pts[n].slice(); const ax0 = cross(h, o.roll || [0, -1, 0]), ax = len(ax0) < 0.05 ? [0, 0, 1] : norm(ax0), m = 11, L = (o.curlLen || Math.max(0.055, r * 0.95));
        for (let i = 1; i <= m; i++) { h = sub(turnAbout([0, 0, 0], ax, cu * (0.3 + 0.055 * i))(h), [0, 0, 0]); p = add(p, mul(h, L * (1 - i / (m + 3)))); pts.push(p); rad.push(rad[n] * (1 - 0.6 * i / m) + 0.004); col.push(own(c, LEAF_L)); }
      }
      tube(c, pts, rad, col, o.sides || 5);
      if (o.thorns) for (let i = 1, s = o.thorns * 0.6; s < g - 0.1; i++, s += o.thorns) { if (s < from) continue; const b = basis(P.dir(s)), a = i * 2.4 + seed, d = norm(add(add(mul(b[0], Math.cos(a)), mul(b[1], Math.sin(a))), mul(P.dir(s), -0.25))); thorn(c, add(A(s), mul(d, R(s) * 0.7)), d, (o.thorn || 0.17) * smooth(0.2, 1.1, g - s)); }
    }
    if (o.leaves && c.solid()) for (let i = 1, s = o.leaves * (0.7 + 0.5 * hash(seed, 9)); s < g; i++, s += o.leaves) {
      if (s < from) continue;
      const k = smooth(0, o.unfold || 0.9, g - s) * (1 - (o.shed || 0) * (hash(seed + 5, i) < (o.shed || 0) ? 1 : 0)), h = P.dir(s), b = basis(h), a = i * 2.4 + seed * 1.3, out = add(mul(b[0], Math.cos(a)), mul(b[1], Math.sin(a)));
      const d = norm(add(add(mul(h, 1 - 0.75 * k), mul(out, 0.2 + 0.8 * k)), [0, 0.35 - 0.8 * dead, 0]));
      leaf(c, add(A(s), mul(out, R(s) * 0.8)), d, (o.leaf || 0.34) * k * (0.75 + 0.5 * hash(seed, i)), (o.leaf || 0.34) * 0.3, k, own(c, mixc(mixc(LEAF_L, hash(seed + 2, i) < 0.4 ? LEAF_D : LEAF, smooth(0.1, 1.4, g - s)), DEAD, dead)));
    }
    if (o.blooms) o.blooms.forEach(([f, open, size], i) => { const s = f * P.len; if (s > g || open <= 0) return; const b = basis(P.dir(s)), a = i * 2.2 + seed, out = norm(add(add(mul(b[0], Math.cos(a)), mul(b[1], Math.sin(a))), [0, 0.7, 0])); flower(c, add(A(s), mul(out, R(s) + 0.03)), out, size || 0.2, open, i + seed); });
  }

  // ---------------------------------------------------------------- ages: 0 to 1 sprout, 1 to 2 grown, 2 to 3 in blossom
  /** The age of a plant sec seconds old. */
  const ageOf = sec => sec <= 0 ? 0 : sec < 3 ? sec / 3 : sec < 8 ? 1 + (sec - 3) / 5 : 2 + clamp((sec - 8) / 1.2, 0, 1);
  /** The age at tick t of something planted at t0, time running x times as fast (for foes held, good earth, or a short sketch). */
  const aged = (t, t0, x = 1) => ageOf((t - t0) / 20 * x);
  /** A plant fed from one age to another between two ticks: it surges, one ring at a time. */
  const fed = (t, t0, per = 9) => { const e = (t - t0) / per; return e <= 0 ? 0 : e >= 3 ? 3 : Math.floor(e) + easeOut((e % 1) * 1.15); };
  const pop = a => 0.55 * easeOut(clamp(a * 6, 0, 1)) + 0.45 * clamp(a, 0, 1);
  const RIPE = a => clamp(a - 2, 0, 1), BARKED = a => smooth(0.7, 1.4, a);

  // ---------------------------------------------------------------- the burr
  /** A burr at a point on something facing n, at an age: a hooked seed, then a creeper with leaves, then a swollen pod in blossom. */
  function burr(c, at, n, a, o = {}) {
    if (a <= 0) return;
    n = norm(n); const b = basis(n), s = o.s || 1, seed = o.seed || 1, k = pop(a), gr = smooth(1, 1.9, a), rp = RIPE(a), R = s * (0.12 * k + 0.05 * gr + 0.1 * rp), beat = 1 + 0.07 * rp * Math.sin(c.time() * 0.55);
    const O = add(at, mul(n, R * 0.75));
    if (c.solid()) {
      // the seed itself: a rounded, ribbed body of plates, split by seams of blossom when it is ripe
      const col = own(c, mixc(mixc(LEAF_L, LEAF, k), BARK, smooth(0.8, 1.5, a)));
      c.shard(sub(O, mul(n, R * 0.95 * beat)), add(O, mul(n, R * 1.35 * beat)), R * 0.92 * beat, 7, seed, col, 1);
      if (rp > 0) for (let i = 0; i < 5; i++) { const g = i / 5 * TAU + seed, d = add(mul(b[0], Math.cos(g)), mul(b[1], Math.sin(g))); c.shard(add(O, mul(d, R * 0.35)), add(add(O, mul(d, R * 0.5)), mul(n, R * 1.4)), R * 0.3 * rp * beat, 4, 0, own(c, PINK_D), 1); }
      const m = 16;
      for (let i = 0; i < m; i++) { const y = 1 - 2 * (i + 0.5) / m, q = Math.sqrt(1 - y * y), g = i * 2.4 + seed, d = norm(add(add(mul(b[0], Math.cos(g) * q), mul(b[1], Math.sin(g) * q)), mul(n, y + 0.25))); thorn(c, add(O, mul(d, R * 0.7)), d, s * (0.1 * k + 0.1 * gr), 0.02 * s); }
    }
    // creepers feel their way out along whatever it is stuck to
    if (gr > 0 && o.creep !== false) for (let i = 0; i < 4; i++) {
      const g = i / 4 * TAU + seed * 0.7, d = add(mul(b[0], Math.cos(g)), mul(b[1], Math.sin(g))), e = add(mul(b[0], Math.cos(g + 0.9)), mul(b[1], Math.sin(g + 0.9))), L = s * (0.42 + 0.2 * hash(seed, i));
      const P = mkPath([at, add(add(at, mul(d, L * 0.5)), mul(n, 0.05)), add(add(at, mul(add(d, mul(e, 0.6)), L * 0.8)), mul(n, -0.03)), add(add(at, mul(add(d, mul(e, 1.3)), L)), mul(n, -0.12))]);
      stem(c, P, P.len * gr, { r: 0.032 * s, fat: 0.5, curl: 1 - 0.6 * gr, roll: mul(n, -1), leaves: 0.17, leaf: 0.18 * s, seed: seed + i, step: 0.12, sides: 4, bark: 0.6 });
    }
    if (rp > 0) flower(c, add(O, mul(n, R * 1.3)), n, 0.26 * s, rp, seed);
  }
  /** A pod bursting at t0: the halves curl back, thorns go out all round, and petals come down. */
  function burst(c, at, n, t0, t, o = {}) {
    const e = t - t0, s = o.s || 1, seed = o.seed || 3;
    if (e < 0 || e > 40) return;
    n = norm(n);
    if (c.solid()) {
      const m = o.n || 22, R = (o.reach || 2.4) * s;
      for (let i = 0; i < m; i++) { const y = 1 - 1.5 * (i + 0.5) / m, q = Math.sqrt(Math.max(0, 1 - y * y)), g = i * 2.4 + seed, d = norm([Math.cos(g) * q, y * 0.8 + 0.12, Math.sin(g) * q]), k = R * (1 - Math.exp(-e * 0.42)); if (e < 9) thorn(c, add(at, mul(d, k)), d, 0.34 * s * (1 - smooth(5, 9, e)), 0.045 * s); }
      const b = basis(n), cu = smooth(0, 4, e), off = 1 - smooth(9, 18, e);
      if (off > 0) for (let i = 0; i < 5; i++) { const g = i / 5 * TAU + seed, d = add(mul(b[0], Math.cos(g)), mul(b[1], Math.sin(g))), p1 = add(at, add(mul(d, 0.22 * s * cu), mul(n, 0.2 * s * (1 - cu * 0.4)))), p2 = add(at, add(mul(d, 0.36 * s * cu), mul(n, 0.3 * s * (1 - 1.5 * cu)))); tube(c, [at, p1, p2], [0.05 * s * off, 0.06 * s * off, 0.01], [own(c, BARK), own(c, BARK), own(c, PINK_D)], 4); }
    }
    puff(c, at, t0, t, { n: o.petals || 16, out: 1.5 * s, seed, r: 0.1 * s });
    if (c.glow()) c.glowAt(at, 1.0 * s * (1 + 0.08 * e), PINK, 0.34 * Math.max(0, 1 - e / 6));
  }

  // ---------------------------------------------------------------- the hedge
  /** A hedge along line path HP: canes that arch over from their root and come down to root again, every other one the other way. */
  function mkHedge(HP, o = {}) {
    const per = o.per || 2.1, n = Math.max(3, Math.round(HP.len * per)), H = o.h || 2.25, seed = o.seed || 1, out = o.out || 1, canes = [];
    for (let i = 0; i < n; i++) {
      const s = HP.len * (i + 0.5) / n, p = HP.at(s), d0 = HP.dir(s), sg = i % 2 ? 1 : -1, d = mul(d0, sg), sd = mul(cross(d0, UP), (hash(seed, i) - 0.5 > 0 ? 1 : -1) * (0.5 + 0.5 * hash(seed + 1, i))), h = H * (0.82 + 0.3 * hash(seed + 2, i)), w = 0.8 + 0.25 * hash(seed + 3, i);
      const q = (x, y, z) => add(p, add(add(mul(d, x * w), [0, y * h, 0]), mul(sd, z * 0.55 * out)));
      canes.push({ s, root: p, seed: seed * 7 + i, sg, P: mkPath([q(0, 0, 0.1), q(0.02, 0.45, 0.0), q(0.3, 0.86, 0.15), q(0.85, 1.0, 0.35), q(1.4, 0.72, 0.6), q(1.75, 0.02, 0.85)]) });
    }
    return { HP, canes, seed };
  }
  /** Draws a hedge. o: age(cane) its age; part: bodies it leans away from; X: a further move of every point; dead. */
  function hedge(c, H, o) {
    for (const q of H.canes) {
      const a = o.age(q); if (a <= 0) continue;
      const g = q.P.len * (a < 1 ? 0.2 * easeOut(clamp(a * 5, 0, 1)) + 0.16 * a : a < 2 ? 0.36 + 0.64 * (a - 1) : 1), lean = [];
      for (const b of o.part || []) {
        const v = sub(q.root, b), d = H.HP.dir(q.s), al = dot(v, d), away = Math.hypot(v[0], v[2]), k = 1 - smooth(0.7, 1.9, away);
        if (k > 0) lean.push(mul(d, (al >= 0 ? 1 : -1) * k * 1.25));
      }
      const X = p => { let r = p; for (const l of lean) r = add(r, mul(l, clamp(p[1] / 0.8, 0, 1))); const dn = o.dead || 0; if (dn) r = [r[0], r[1] * (1 - 0.93 * easeIn(dn)), r[2]]; return o.X ? o.X(r, q) : r; };
      stem(c, moved(q.P, X), g, { r: 0.062, tip: 0.5, fat: 1.3, bark: BARKED(a), curl: clamp(1.9 - a, 0, 1), leaves: o.leaves || 0.3, leaf: 0.34, thorns: 0.42, thorn: 0.13, seed: q.seed, sway: 0.1, dead: o.dead || 0, shed: o.dead || 0,
        blooms: a > 2 ? [0.2, 0.36, 0.5, 0.63, 0.78].map((f, i) => [f, (1 - (o.dead || 0)) * smooth(0, 0.6, a - 2 - 0.35 * hash(q.seed, i)), 0.2]) : null });
      shade(c, q.root, 0.8, 0.13 * Math.min(1, a) * (1 - (o.dead || 0)));
    }
  }
  /** The hedge picked at t0: every thorn on it leaves along d. */
  function volley(c, H, d, t0, t, o = {}) {
    const e = t - t0, n = o.n || 46; if (!c.solid() || e < 0 || e > 16) return;
    const sd = norm(cross(d, UP));
    for (let i = 0; i < n; i++) {
      const q = H.canes[i % H.canes.length], p = q.P.at(q.P.len * (0.15 + 0.7 * hash(41, i))), w = (hash(42, i) - 0.5) * (o.fan || 0.28), D = norm(add(add(d, mul(sd, w)), [0, (hash(43, i) - 0.5) * 0.14, 0])), k = 1.15 * Math.max(0, e - 1.5 * hash(44, i));
      if (k > (o.reach || 12)) continue;
      thorn(c, add(p, mul(D, k)), D, 0.42 * (1 - smooth(12, 16, e)), 0.045);
    }
  }

  // ---------------------------------------------------------------- the tendril
  /** The line of a tendril from root A to B with slack turned into coils (0 straight, 1 a tight spring), sag blocks of droop. */
  function coilPath(A, B, coil, sag = 0) {
    const L = dist(A, B), d = norm(sub(B, A)), b = basis(d), turns = 1.2 * L * coil, r = 0.26 * coil, n = Math.max(8, Math.ceil(L * 3 + turns * 9)), pts = [];
    for (let i = 0; i <= n; i++) { const k = i / n, a = k * turns * TAU, e = Math.sin(Math.PI * k) ** 0.6; pts.push(add(add(lerp(A, B, k), add(mul(b[0], Math.cos(a) * r * e), mul(b[1], Math.sin(a) * r * e))), [0, -sag * 4 * k * (1 - k), 0])); }
    return mkPath(pts, true);
  }
  /** A vine wound round a body standing at p, from height y0 to y1. g: how much of it has wound on, 0 to 1. */
  function wound(c, p, y0, y1, r, turns, g, o = {}) {
    if (g <= 0) return;
    const pts = [], n = Math.ceil(turns * 12), X = o.X || (q => q);
    for (let i = 0; i <= n; i++) { const k = i / n, a = (o.phase || 0) + k * turns * TAU; pts.push(X([p[0] + Math.cos(a) * r, p[1] + mixN(y0, y1, k), p[2] + Math.sin(a) * r])); }
    const P = mkPath(pts, true);
    stem(c, P, P.len * g, { r: o.r || 0.05, tip: 0.6, fat: 0.8, bark: o.bark == null ? 0.7 : o.bark, curl: 1 - 0.75 * g, roll: UP, leaves: 0.42, leaf: 0.24, seed: o.seed || 4, step: 0.16, blooms: o.bloom ? [[0.25, o.bloom, 0.17], [0.55, o.bloom, 0.19], [0.85, o.bloom, 0.17]] : null, dead: o.dead || 0 });
  }

  // ---------------------------------------------------------------- the tree
  /** A clump of leaves round a bough's end, r wide, k from 0 (shut) to 1. */
  function clump(c, at, r, k, seed, o = {}) {
    if (k <= 0.02) return;
    const dead = o.dead || 0, keep = o.keep == null ? 1 : o.keep, col = o.col || LEAF;
    if (c.solid()) {
      const q = r * 0.5 * k * smooth(0, 0.6, keep);
      if (q > 0.03) c.box(at, q, q * 0.8, q, seed, 0.2, 0.1, own(c, mixc(o.dark || LEAF_D, DEAD, dead)), 1);
      const n = o.n || 20;
      for (let i = 0; i < n; i++) {
        if (hash(seed + 11, i) > keep) continue;
        const y = 1 - 1.7 * (i + 0.5) / n, w = Math.sqrt(1 - y * y), g = i * 2.4 + seed, d = [Math.cos(g) * w, y * 0.9, Math.sin(g) * w], kk = smooth(0, 1, k * 1.5 - 0.5 * hash(seed, i));
        leaf(c, add(at, mul(d, r * 0.3 * kk)), norm(add(d, [0, 0.12, 0])), r * 0.92 * kk, r * 0.3, kk, own(c, mixc(mixc(col, i % 3 ? o.dark || LEAF_D : o.light || LEAF_L, i % 3 ? 0.3 * hash(seed + 3, i) : 0.42), DEAD, dead)));
      }
    }
    if (o.bloom) for (let i = 0; i < 4; i++) { const g = i * 1.9 + seed, d = norm([Math.cos(g), 0.35 + 0.5 * hash(seed, i + 30), Math.sin(g)]); flower(c, add(at, mul(d, r * 0.86)), d, 0.25, o.bloom * smooth(0, 1, 1.6 - 0.5 * hash(seed, i)), i + seed); }
  }
  /**
   * A tree rooted at o0, at an age. o: h (its full height), r (its trunk's radius), crown (how wide), X (moves every point),
   * keep (how many leaves are left), col, dead, bloom (0 to 1), nuts, boughs. Returns where its boughs end.
   */
  function tree(c, o0, a, o = {}) {
    if (a <= 0) return [];
    const h = o.h || 4.6, seed = o.seed || 2, X = o.X, W = o.crown || 1.9, nb = o.boughs || 6, gr = clamp(a - 1, 0, 1), thick = 0.48 * pop(a) + 0.52 * smooth(0.9, 2, a), dead = o.dead || 0;
    const bend = (hash(seed, 1) - 0.5) * 0.5, T = mkPath([o0, add(o0, [bend * 0.5, h * 0.33, 0.1]), add(o0, [bend, h * 0.68, -0.12]), add(o0, [bend * 0.7, h, 0])]), g = T.len * (0.34 * pop(a) + 0.66 * gr);
    const r = (o.r || 0.42) * thick, bark = BARKED(a), P = moved(T, X), ends = [];
    stem(c, P, g, { r, tip: 0.45, fat: 1.6, bark, curl: clamp(1.7 - a, 0, 1), curlLen: 0.1, sides: 7, step: 0.35, dead, leaves: a < 1.6 ? 0.45 : 0, leaf: 0.4, seed });
    // roots grip the ground, never crack it
    if (!o.noRoots) for (let i = 0; i < 5; i++) { const q = i / 5 * TAU + seed, L = (0.75 + 0.5 * hash(seed, i + 7)) * (o.r || 0.42) * 2.6, d = [Math.cos(q), 0, Math.sin(q)], e = [Math.cos(q + 0.5), 0, Math.sin(q + 0.5)], R = moved(mkPath([add(o0, [0, r * 1.5, 0]), add(o0, add(mul(d, r * 1.25), [0, r * 0.55, 0])), add(o0, add(mul(d, L * 0.7), [0, 0.05, 0])), add(o0, add(mul(add(d, mul(e, 0.35)), L), [0, -0.03, 0]))]), X); stem(c, R, R.len * smooth(0.1, 1.6, a), { r: r * 0.5, tip: 0.2, fat: 0.6, bark, seed: seed + i, dead, step: 0.2 }); }
    for (let i = 0; i < nb; i++) {
      const s = T.len * (0.52 + 0.46 * i / (nb - 1)), q = i * 2.4 + seed, up = 0.45 + 0.6 * i / nb, L = W * (1.05 - 0.55 * i / nb), p0 = T.at(s), d = [Math.cos(q), 0, Math.sin(q)];
      const B = mkPath([p0, add(p0, add(mul(d, L * 0.45), [0, up * 0.35 * L, 0])), add(p0, add(mul(d, L), [0, up * 0.8 * L, 0]))]), k = smooth(0, 1, (g - s) / 1.1 + gr - 0.5);
      if (k <= 0) continue;
      const Q = moved(B, X); stem(c, Q, Q.len * k, { r: r * 0.42, tip: 0.3, fat: 0.7, bark, curl: 1 - k, seed: seed + i + 20, dead, step: 0.3 });
      const e = Q.at(Q.len * k); ends.push(e);
      if (!o.bare) clump(c, e, (0.85 + 0.25 * hash(seed, i + 40)) * W / 1.9, smooth(0.35, 1, k) * smooth(1.1, 1.9, a), seed + i * 3, { keep: o.keep, col: o.col, dark: o.dark, light: o.light, dead, bloom: o.bloom == null ? RIPE(a) : o.bloom, n: o.leafy });
    }
    if (!o.bare && a > 1.2) { const e = P.at(g); ends.push(e); clump(c, add(e, [0, 0.25, 0]), 1.0 * W / 1.9, smooth(1.2, 1.95, a), seed + 77, { keep: o.keep, col: o.col, dark: o.dark, light: o.light, dead, bloom: o.bloom == null ? RIPE(a) : o.bloom, n: o.leafy }); }
    if (!X) shade(c, o0, W * 1.1 * Math.max(0.3, gr), 0.34 * clamp(a, 0, 1) * (1 - dead));
    return ends;
  }
  /** A ripe fruit or nut. */
  const fruit = (c, p, r, spin = 0) => { if (c.solid()) { c.shard(add(p, [0, -r, 0]), add(p, [0, r * 1.1, 0]), r * 0.95, 7, spin, own(c, PINK), 1); c.shard(add(p, [0, r * 0.7, 0]), add(p, [0, r * 1.5, 0]), r * 0.25, 4, spin, own(c, BARK_D), 1); } };

  // ---------------------------------------------------------------- the ground answering
  /** Young grass and small flowers between radius r0 and r1 round o: k(d, i) how far up each is. */
  function meadow(c, o, r0, r1, k, seed = 5, dens = 5) {
    if (!c.solid()) return;
    const n = Math.ceil((r1 * r1 - r0 * r0) * dens);
    for (let i = 0; i < n; i++) {
      const d = Math.sqrt(mixN(r0 * r0, r1 * r1, hash(seed, i))), a = hash(seed + 1, i) * TAU, q = k(d, i); if (q <= 0.03) continue;
      const p = [o[0] + Math.cos(a) * d, o[1], o[2] + Math.sin(a) * d], h = (0.16 + 0.2 * hash(seed + 2, i)) * q;
      if (i % 9 === 4) { c.box(add(p, [0, h * 0.5, 0]), 0.012, h * 0.5, 0.012, 0, 0, 0, own(c, LEAF), 1); flower(c, add(p, [0, h, 0]), [0.2, 1, 0.1], 0.1, q, i); }
      else for (let j = 0; j < 3; j++) { const g = a * 3 + j * 2.1, dd = norm([Math.cos(g) * 0.4, 1, Math.sin(g) * 0.4]), sd = [-Math.sin(g) * 0.03, 0, Math.cos(g) * 0.03]; tri(c, add(p, sd), sub(p, sd), add(p, mul(dd, h * (1 + 0.25 * j))), own(c, j ? LEAF : LEAF_L), UP); }
    }
  }
  /** Mending: petals drift from blossom into a friend, who warms a little. */
  function mend(c, from, to, t0, t1, t, seed = 1) {
    if (t < t0) return;
    const every = 5, life = 22;
    if (c.solid()) for (let i = Math.floor((Math.min(t, t1) - t0) / every); i >= 0; i--) {
      const e = t - t0 - i * every; if (e > life) break; if (e < 0) continue;
      const k = e / life, src = from[i % from.length], p = add(lerp(src, to, k * k * (3 - 2 * k)), [0.25 * Math.sin(k * 5 + i + seed), 0.5 * Math.sin(Math.PI * k) * (0.5 + hash(seed, i)), 0.25 * Math.cos(k * 4 + i * 2)]);
      petal(c, p, 0.08 * smooth(0, 0.15, k) * (1 - smooth(0.88, 1, k)), e * 0.18 + i);
    }
    if (c.glow()) c.glowAt(to, 0.75, PINK, 0.14 * smooth(t0 + 12, t0 + 24, t) * (1 - smooth(t1 + 10, t1 + 26, t)) * (0.8 + 0.2 * Math.sin(t * 0.3)));
  }
  /** Soil thrown up where something came through at t0. */
  function soil(c, at, t0, t, n = 8, seed = 3) { K.chips(c, at, UP, t0, t, DIRT, n, seed, 14, 0.12); }

  // ---------------------------------------------------------------- bodies
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble', 'low'];
  const mixPose = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = mixN(a[x] || 0, b[x] || 0, k); return r; };
  /** A body moving through poses: [[tick it is reached, pose], ...], each eased into the next. */
  function acts(t, list) {
    if (t <= list[0][0]) return list[0][1];
    for (let i = 1; i < list.length; i++) if (t < list[i][0]) return mixPose(list[i - 1][1], list[i][1], smooth(list[i - 1][0], list[i][0], t));
    return list[list.length - 1][1];
  }
  const STAND = { raiseR: 0.08, raiseL: 0.02, spreadR: 0.12, spreadL: 0.12, legR: 0.08, legL: -0.08 };
  // the sow: back and low, then through underarm with the hand opening
  const SOW0 = { raiseR: -0.75, raiseL: 0.35, spreadR: 0.15, spreadL: 0.2, lean: 0.3, legR: -0.35, legL: 0.4, headPitch: -0.1, low: 0.04 };
  const SOW1 = { raiseR: 1.05, raiseL: -0.45, spreadR: 0.05, spreadL: 0.3, lean: 0.38, legR: 0.45, legL: -0.5, headPitch: -0.2, low: 0.08 };
  // the reach: a long lean out from the heel; and the pull, from the back
  const REACH = { raiseR: 1.62, raiseL: -0.35, spreadR: 0, spreadL: 0.25, lean: 0.42, legR: 0.5, legL: -0.6, headPitch: -0.3, low: 0.1 };
  const HAUL = { raiseR: 0.75, raiseL: 0.75, spreadR: 0.05, spreadL: 0.05, lean: -0.32, legR: 0.55, legL: -0.3, headPitch: 0.15, low: 0.05 };
  // the pick: hands low, close, and up to the chest, head back
  const PICK0 = { raiseR: 0.55, raiseL: 0.55, spreadR: 0.35, spreadL: 0.35, lean: 0.5, legR: 0.3, legL: -0.3, headPitch: 0.1, low: 0.1 };
  const PICK1 = { raiseR: 2.0, raiseL: 2.0, spreadR: 0.42, spreadL: 0.42, lean: -0.2, legR: 0.12, legL: -0.2, headPitch: -0.35 };
  // palms down to the ground
  const KNEEL = { raiseR: 1.42, raiseL: 1.42, spreadR: 0.12, spreadL: 0.12, lean: 1.22, legR: 0.55, legL: -0.5, headPitch: -0.55, low: 0.12 };
  const SPREAD = { raiseR: 0.4, raiseL: 0.4, spreadR: 1.5, spreadL: 1.5, lean: -0.1, legR: 0.15, legL: -0.15, headPitch: -0.2 };

  const frame = (yaw, pose) => { const W = mm(mm(rotY(-yaw), rotX(pose.roll || 0)), rotZ(-(pose.tumble || 0))); return [W, mm(W, rotZ(-(pose.lean || 0)))]; };
  const HIP = [0, 12 * PX, 0];
  /** A point on a body in its own space (x forward, y up from its feet, z right), wherever its pose has put it. */
  function onBody(p, yaw, pose, local) { const [W, L] = frame(yaw, pose); return add([p[0], p[1] - (pose.low || 0), p[2]], add(mv(W, HIP), mv(L, sub(local, HIP)))); }
  const bodyWay = (yaw, pose, v) => mv(frame(yaw, pose)[1], v);
  const armOf = (pose, side) => mm(rotX(-side * (side > 0 ? pose.spreadR || 0 : pose.spreadL || 0)), rotZ(side > 0 ? pose.raiseR || 0 : pose.raiseL || 0));
  /** A point on an arm: y pixels down from the shoulder (12 is past the fingers). */
  function onArm(p, yaw, pose, side, y, x = 0, z = 0) { return onBody(p, yaw, pose, add([0, 22 * PX, side * 6 * PX], mv(armOf(pose, side), [x * PX, -y * PX, z * PX]))); }
  const handOf = (p, yaw, pose, side = 1) => onArm(p, yaw, pose, side, 10.5);

  /** A head's crown of short boughs (Level 30), in blossom by bloom. */
  function crown(c, p, yaw, pose, bloom, k = 1) {
    for (const sd of [1, -1]) for (let i = 0; i < 2; i++) {
      const b = (x, y, z) => onBody(p, yaw, { ...pose, headPitch: 0 }, [x * PX, y * PX, z * PX * sd]);
      const P = i ? mkPath([b(-1, 31, 3), b(-2, 35, 6), b(-1, 39, 6.5), b(-2.5, 43, 9)]) : mkPath([b(0.5, 31, 2.4), b(1.5, 36, 4.4), b(3.4, 39, 4.8), b(4, 43, 7)]);
      stem(c, P, P.len * k, { r: 0.045, tip: 0.3, fat: 0.25, leaves: 0.075, unfold: 0.12, leaf: 0.21, seed: i + sd, step: 0.09, sides: 4, blooms: [[0.62, bloom, 0.14], [0.97, bloom, 0.17]] });
    }
  }
  /**
   * An Overgrowth: a body with rings of bark up its arms. pose.low lowers it. o: rings (how many are on), lv (1, 10, 20, 30),
   * bloom (0 to 1, the crown's), buds (0 to 3, opening on the shoulders), kind.
   */
  function hero(c, p, yaw, pose, o = {}) {
    const lv = o.lv == null ? 10 : o.lv, rings = o.rings == null ? { 1: 4, 10: 6, 20: 8, 30: 10 }[lv] : o.rings;
    K.figure(c, o.kind || 'hero', [p[0], p[1] - (pose.low || 0), p[2]], yaw, pose);
    shade(c, p, 0.55, 0.3);
    if (c.solid()) for (const sd of [1, -1]) {
      const M = mm(frame(yaw, pose)[1], armOf(pose, sd));
      for (let i = 0; i < 5; i++) {
        const k = clamp(rings / 2 - i, 0, 1); if (k <= 0) continue;
        const h = onArm(p, yaw, pose, sd, 8.6 - i * 1.95), g = 2.35 + 0.35 * k + 0.12 * (i % 2);
        c.boxM(h, [g * PX, 0.78 * PX * k, g * PX], M, own(c, i % 2 ? BARK : mixc(BARK, BARK_D, 0.45)), 1);
      }
    }
    if (lv >= 10) for (const sd of [1, -1]) for (let i = 0; i < 3; i++) { const b = onBody(p, yaw, pose, [(-1.5 + 1.5 * i) * PX, 24.2 * PX, sd * (6.2 + 0.7 * (i % 2)) * PX]); leaf(c, b, norm(add(bodyWay(yaw, pose, [-0.35 + 0.4 * i, 0.55, sd * 0.8]), [0, 0.1, 0])), (0.2 + 0.05 * i) * (lv >= 20 ? 1.3 : 1), 0.075, 0.9, own(c, i === 1 ? LEAF_L : LEAF)); }
    if (lv >= 20 && c.solid()) for (const sd of [1, -1]) c.boxM(onArm(p, yaw, pose, sd, -1.6), [2.75 * PX, 0.9 * PX, 2.75 * PX], mm(frame(yaw, pose)[1], armOf(pose, sd)), own(c, LEAF_D), 1);
    if (o.buds) for (let i = 0; i < 3; i++) { const k = clamp(o.buds - i, 0, 1); if (k > 0) { const z = [6.5, -6.5, 0][i], b = onBody(p, yaw, pose, [-1.6 * PX, (i === 2 ? 23.5 : 24.6) * PX, z * PX]); flower(c, b, bodyWay(yaw, pose, [-0.35, 1, z * 0.05]), 0.2, k, i); } }
    if (lv >= 30) crown(c, p, yaw, pose, o.bloom || 0);
  }
  const friendAt = (c, p, yaw, pose) => { K.figure(c, 'ally', [p[0], p[1] - (pose.low || 0), p[2]], yaw, pose); shade(c, p, 0.5, 0.28); };
  /** A foe: struck at each [tick, push, falls] in o.hits along o.dir, swinging at each tick in o.swings. Returns { p, yaw, pose }. */
  function foe(c, at, yaw, t, o = {}) {
    const back = o.dir || fwd(yaw + Math.PI), way = dot(back, fwd(yaw)) >= 0 ? 1 : -1;
    let off = 0, tumble = 0, hurt = 0, lift = 0, struck = false;
    for (const [t1, push, falls] of o.hits || []) {
      if (t < t1) continue;
      struck = true;
      const k = easeOut(clamp((t - t1) / (o.over || 13), 0, 1));
      off += push * k; hurt = Math.max(hurt, fade(t - t1, 8, 0.5, 6));
      if (falls) { tumble = way * (o.turns || 1.5) * k; lift = (o.lift || 0.5) * Math.sin(Math.PI * k) + 0.12 * k; } else tumble += way * 0.2 * fade(t - t1, 6, 1, 5);
    }
    const sw = (o.swings || []).reduce((m, x) => Math.max(m, t < x ? smooth(x - 8, x - 1, t) : 1 - smooth(x, x + 5, t)), 0), dn = (o.swings || []).reduce((m, x) => Math.max(m, fade(t - x, 7, 1, 5)), 0);
    const walk = o.walk && !struck ? (o.walk === true ? 0.5 : o.walk) * Math.sin(t * 0.5 + (o.seed || 0)) : 0;
    const pose = Object.assign({ raiseR: 1.45 + 1.1 * sw - 0.7 * dn, raiseL: 1.4 + 1.0 * sw - 0.7 * dn, lean: 0.25 * dn - 0.1 * sw, legR: walk, legL: -walk }, o.pose || {});
    pose.hurt = Math.max(hurt, (o.pose && o.pose.hurt) || 0); pose.tumble = ((o.pose && o.pose.tumble) || 0) + tumble; pose.armour = o.armour;
    const p = add(add(at, mul(back, off)), [0, lift, 0]);
    K.figure(c, o.kind || 'zombie', [p[0], p[1] - (pose.low || 0), p[2]], yaw, pose);
    shade(c, [p[0], Math.max(0, o.floor || 0), p[2]], 0.5, 0.26 * (1 - smooth(0.3, 2.5, p[1])));
    return { p, yaw, pose };
  }
  const archer = (c, p, yaw, t, shots, o = {}) => { const dr = shots.reduce((m, x) => Math.max(m, t < x ? smooth(x - 14, x - 4, t) : 0), 0); return foe(c, p, yaw, t, { kind: 'skeleton', pose: { raiseL: 1.5, raiseR: 1.1 + 0.4 * dr, spreadR: 0.3 * dr }, ...o }); };
  /** An arrow loosed at t0 that stops at t1 where it ends up, and stays there until gone. */
  function shot(c, a, b, t0, t1, t, gone = 1e9, X) { if (t < t0 || t > gone) return; const d = norm(sub(b, a)), p = t < t1 ? line(a, b, t0, t1, t) : X ? X(b) : b; K.arrow(c, sub(p, mul(d, 0.95)), d); }
  /** A block of rock with a turf top, for ledges and cliffs. */
  function cliff(c, x0, x1, z0, z1, h) {
    if (!c.solid()) return;
    for (let x = x0; x < x1; x++) for (let z = z0; z < z1; z++) for (let y = 0; y < h; y++) {
      if (x > x0 && x < x1 - 1 && z > z0 && z < z1 - 1 && y < h - 1) continue;
      const k = 0.84 + 0.26 * hash(x * 7 + y * 13 + 91, z + 40);
      c.box([x + 0.5, y + 0.5, z + 0.5], 0.5, 0.5, 0.5, 0, 0, 0, mul(y === h - 1 ? DIRT : STONE, k), 1);
      if (y === h - 1) c.box([x + 0.5, h + 0.005, z + 0.5], 0.5, 0.03, 0.5, 0, 0, 0, mul(GRASS, k), 1);
    }
  }
  const scenes = [];
  /** A scene whose words change with its option gives aboutFor(opt); the page asks beatsFor whenever an option changes, so the words go along with it. */
  const scene = s => {
    if (s.aboutFor) {
      const start = {}, beats = s.beatsFor, plain = s.about;
      for (const o of s.options) start[o.key] = o.values[o.start || 0][0];
      const words = o => s.aboutFor(o) || plain;
      s.about = words(start);
      s.beatsFor = o => { const el = document.getElementById('about'), w = words(o); if (el && el.textContent !== w) el.textContent = w; return beats ? beats.call(s, o) : s.beats; };
    }
    scenes.push(s);
  };
  const LOOK = -Math.PI / 2;

  // ---------------------------------------------------------------- the rule: leave it or pick it
  const RULE = mkHedge(mkPath([[0.2, 0, -3.3], [0.1, 0, -1], [0.1, 0, 1], [0.3, 0, 3.3]]), { seed: 3 });
  const RULE2 = mkHedge(mkPath([[1.75, 0, -3.1], [1.65, 0, -1], [1.65, 0, 1], [1.8, 0, 3.0]]), { seed: 8, h: 2.1 });
  scene({
    id: 'rule', name: 'Leave it or pick it', kind: 'The rule the whole power is made of', length: 164, night: false,
    cam: { target: [1.1, 1.0, 0.2], yaw: LOOK + 0.62, pitch: 0.36, dist: 10.4 },
    options: [{ key: 'v', label: 'When it\'s ripe', start: 0, values: [['leave', 'Leave it'], ['pick', 'Pick it']] }],
    about: 'What you plant goes on growing until you pick it. Here is one hedge, going through its three ages while a fight goes on round it. Green, it\'s knee high and already stops an arrow. In bark, it\'s over your head and holds foes on its thorns. In blossom, it\'s ready, and now you choose. Leave it, and it mends whoever is behind it, and starts to walk at the foes. Pick it, and every thorn it has goes the other way at once. (The waiting is shown at about twice its real speed.)',
    beats: [[0, 'A hurt friend, and foes coming'], [6, 'You sow a line, underarm'], [12, 'Seed leaves, then the first canes: green, still growing'], [36, 'Bark: over your head now, and it holds'], [76, 'In blossom: ready'], [88, 'Left alone, it mends whoever is behind it'], [108, 'And it leans over, roots again, and walks']],
    beatsBy: { pick: [[0, 'A hurt friend, and foes coming'], [6, 'You sow a line, underarm'], [12, 'Seed leaves, then the first canes: green, still growing'], [36, 'Bark: over your head now, and it holds'], [76, 'In blossom: ready'], [90, 'You take hold of it, and pull'], [98, 'Every thorn on it flies'], [104, 'What\'s left goes brown and falls']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['One number does everything: the plant\'s age. Height, reach, what it holds, what it does when picked and how much blossom is out are all worked out from it, on both sides', 'A cane is one path that never changes; growing is only the tip travelling along it', 'Seed leaves come up along the whole line first, so foes and friends both see where it will be'],
    draw(c, t) {
      const pick = this.opt.v === 'pick', x = 2.55, tp = 97, dead = pick ? smooth(tp + 1, tp + 13, t) : 0, HP = RULE.HP, W = [-2.3, 0, -0.5], F = [-1.55, 0, 1.15];
      for (let i = 0; i < 11; i++) { const s = (i + 0.5) / 11 * HP.len; if (t < 40) seedling(c, HP.at(s), smooth(9 + i * 0.35, 14 + i * 0.35, t) * (1 - smooth(24, 36, t)), i, 1.4); }
      if (dead < 1) hedge(c, RULE, { age: q => aged(t, 12 + Math.abs(q.s - HP.len / 2) * 0.9, x), dead });
      if (!pick && t > 100) hedge(c, RULE2, { age: q => aged(t, 108 + Math.abs(q.s - 3) * 1.2, 4.6) });
      const go = pick ? tp : 1e9, hold = !pick ? 1.55 * smooth(106, 128, t) : 0;
      // the walkers come up against it and are held there
      [[-1.5, 0], [0.2, 1.2], [1.8, 2.3]].forEach(([z, w], i) => {
        const at = add(walkTo([7.2, 0, z * 1.25], [1.15 + 0.15 * i, 0, z], 4 + w * 3, 46 + w * 5, t), [hold, 0, 0]), here = t > 46 + w * 5;
        foe(c, at, Math.PI, t, { walk: here ? (hold > 0 && t < 128 ? 0.3 : 0) : true, seed: i * 2, swings: here ? [58 + i * 5, 76 + i * 4].filter(q => q < go - 6) : [], pose: here && t < go ? { roll: 0.06 * Math.sin(t * 0.9 + i) } : {}, hits: pick ? [[tp + 2 + i * 0.7, 2.6 + 0.4 * i, true]] : [], dir: [1, 0, 0.12 * (i - 1)], lift: 0.8, over: 16 });
      });
      archer(c, [6.6, 0, -2.7], Math.PI, t, [30, 60], { hits: pick ? [[tp + 7, 1.4, true]] : [], dir: [1, 0, 0] });
      [[30, 0.55, 0.62], [60, 1.45, -0.9]].forEach(([t0, y, z]) => shot(c, [6.2, 1.35, -2.6], [0.32, y, z], t0, t0 + 6, t, pick ? tp + 3 : 200));
      // the friend, hurt, and mending if it is left
      const well = pick ? 0 : smooth(96, 146, t), fp = { raiseR: 0.5 - 0.4 * well, raiseL: 1.15 - 1.05 * well, spreadL: -0.5 * (1 - well), lean: 0.62 * (1 - well), headPitch: 0.42 * (1 - well), legR: 0.35 - 0.25 * well, legL: -0.4 + 0.3 * well, low: 0.07 * (1 - well) };
      friendAt(c, F, 0.15, fp);
      if (!pick) mend(c, [[0.0, 1.7, 0.2], [0.05, 1.3, 1.6], [0.1, 1.9, 2.3]], chest(F, 1.0), 88, 150, t);
      const pose = acts(t, [[0, STAND], [4, SOW0], [9, SOW1], [18, STAND], ...(pick ? [[84, STAND], [91, PICK0], [94, PICK0], [98, PICK1], [112, PICK1], [124, STAND]] : [])]);
      hero(c, W, 0.05, pose, { rings: 6 });
      if (pick) {
        volley(c, RULE, [1, 0, 0], tp, t);
        for (let i = 0; i < 6; i++) puff(c, RULE.canes[i * 2 + 1].P.at(2.6), tp, t, { seed: i + 2, n: 9, out: 1.1 });
      }
    },
  });

  // ---------------------------------------------------------------- more shapes the scenes share
  /** A tendril from root A to what it has hold of at B: g how much of it is out, coil how tightly its slack has wound up. */
  function leash(c, A, B, g, coil, a, o = {}) {
    const P = coilPath(A, B, coil, o.sag || 0), rp = RIPE(a) * (1 - (o.dead || 0));
    stem(c, P, P.len * g, { r: o.r || 0.075, tip: 0.6, fat: 1, bark: BARKED(a) * 0.9, curl: 1 - smooth(0.85, 1, g), leaves: 0.55 + 0.9 * coil, leaf: 0.28, seed: o.seed || 2, step: coil > 0.05 ? 0.13 : 0.24, dead: o.dead || 0, blooms: rp > 0 ? [0.12, 0.3, 0.5, 0.7, 0.88].map((f, i) => [f, smooth(0, 0.7, rp - 0.06 * i), 0.2]) : null });
    if (g > 0.02 && !o.noFoot) for (let i = 0; i < 4; i++) { const q = i * 1.6 + 0.4, R = mkPath([add(A, [0, 0.1, 0]), add(A, [Math.cos(q) * 0.25, 0.08, Math.sin(q) * 0.25]), add(A, [Math.cos(q) * 0.5, -0.05, Math.sin(q) * 0.5])]); stem(c, R, R.len, { r: 0.05, tip: 0.4, fat: 0.2, bark: BARKED(a), step: 0.15, sides: 4, dead: o.dead || 0 }); }
  }
  /** Staves of living wood that come up in a ring round p and close over it: g how tall, k 0 (lying open like petals) to 1 (shut). */
  function staves(c, p, g, k, o = {}) {
    const n = o.n || 9, r0 = o.r || 0.62, h = o.h || 2.5, open = 1 - k;
    for (let i = 0; i < n; i++) {
      const a = i / n * TAU + 0.2, d = [Math.cos(a), 0, Math.sin(a)], q = (r, y) => add(p, [d[0] * r, y, d[2] * r]), f = open * 1.15;
      const P = mkPath([q(r0 * 0.95, -0.05), q(r0 * 1.12 + f * 0.25, h * 0.3 * (1 - 0.1 * f)), q(r0 * 0.98 + f * 0.85, h * 0.62 * (1 - 0.25 * f)), q(r0 * 0.6 + f * 1.55, h * 0.9 * (1 - 0.45 * f)), q(r0 * 0.12 + f * 2.0, h * (1 - 0.68 * f))]);
      stem(c, P, P.len * clamp(g, 0, 1), { r: o.fat || 0.2, tip: 0.55, fat: 0.8, bark: o.bark == null ? 1 : o.bark, curl: o.dead ? 0 : (1 - g) * 0.8, leaves: 0.8, leaf: 0.3, seed: i + (o.seed || 0), step: 0.2, sides: 5, dead: o.dead || 0, blooms: o.bloom ? [[0.35 + 0.12 * (i % 3), o.bloom, 0.19], [0.7, o.bloom, 0.17]] : null });
    }
  }
  /** Bark climbing a body: k 0 (none) to 1 (over the chin). */
  function plates(c, p, yaw, pose, k, X = 0) {
    if (!c.solid() || k <= 0) return;
    const [W, M] = frame(yaw, pose), lo = [p[0], p[1] - (pose.low || 0), p[2]];
    for (const sd of [1, -1]) for (let i = 0; i < 4; i++) {
      const q = clamp(k * 9 - i, 0, 1); if (q <= 0) continue;
      const L = mm(W, rotZ(sd > 0 ? pose.legR || 0 : pose.legL || 0)), at = add(add(lo, mv(W, HIP)), mv(L, [0, (-10.8 + i * 3) * PX, sd * 2 * PX]));
      c.boxM(at, [(2.5 + 0.25 * (i % 2)) * PX, 1.45 * PX * q, (2.5 + 0.25 * (i % 2)) * PX], L, own(c, i % 2 ? BARK : BARK_D), 1);
    }
    for (let i = 0; i < 4; i++) { const q = clamp(k * 9 - 4 - i, 0, 1); if (q > 0) c.boxM(onBody(p, yaw, pose, [0, (13.4 + i * 3) * PX, 0]), [(2.6 + 0.25 * (i % 2)) * PX, 1.5 * PX * q, (4.5 + 0.2 * (i % 2)) * PX], M, own(c, i % 2 ? BARK_D : BARK), 1); }
  }
  /** Boughs standing out of the shoulders (Gone Wild), k 0 to 1. */
  function boughs(c, p, yaw, pose, k, bloom, age = 1) {
    if (k <= 0) return;
    for (const sd of [1, -1]) for (let i = 0; i < 3; i++) {
      const b = (x, y, z) => onBody(p, yaw, pose, [x * PX, y * PX, z * sd * PX]), s = 1 + 0.35 * age;
      const P = mkPath([b(-2, 22, 4 + i), b(-4 - i * 1.5, 27 + i * 2, 9 + i * 2.5 * s), b(-4 - i, 33 + i * 2.5 * s, 14 + i * 2.5 * s), b(-1 - i * 2, 40 + i * 2 * s, 15 + (2 - i) * 5 * s)]);
      stem(c, P, P.len * k, { r: 0.07, tip: 0.3, fat: 0.5, curl: 1 - k, leaves: 0.14, unfold: 0.3, leaf: 0.34, seed: i + sd * 3, step: 0.12, sides: 5, blooms: [[0.55, bloom * k, 0.19], [0.8, bloom * k, 0.17], [0.98, bloom * k, 0.21]] });
    }
  }
  /** Something thrown from a to b between two ticks, h blocks high in the middle. */
  const arc = (a, b, t0, t1, t, h = 1) => { const k = clamp((t - t0) / (t1 - t0), 0, 1); return add(lerp(a, b, k), [0, 4 * h * k * (1 - k), 0]); };
  /** A ripe crop let go at t0 from round a tree's crown, down onto places on the ground. */
  function crop(c, top, places, t0, t, n = 26, R = 1.9, floor = 0) {
    for (let i = 0; i < n; i++) {
      const q = i * 2.4, r = R * Math.sqrt((i + 0.5) / n), s = add(top, [Math.cos(q) * r, -0.5 - 0.5 * hash(i, 4), Math.sin(q) * r]), t1 = t0 + 4 * hash(i, 5);
      const aim = places.length && i % 2 === 0 ? add(places[(i / 2) % places.length], [(hash(i, 6) - 0.5) * 0.6, 0, (hash(i, 7) - 0.5) * 0.6]) : [s[0], floor, s[2]], fall = 6 + 2 * hash(i, 8), k = clamp((t - t1) / fall, 0, 1);
      if (t < t0 - 26 || t > t1 + 60) continue;
      const g = smooth(t0 - 26, t0 - 8, t), p = lerp(s, [aim[0], floor + 0.12, aim[2]], k); p[1] = mixN(s[1], floor + 0.13, k * k);
      if (t > t1 + fall) { const e = t - t1 - fall, a = hash(i, 9) * TAU, o = 0.9 * (1 - Math.exp(-e * 0.2)); p[0] += Math.cos(a) * o; p[2] += Math.sin(a) * o; p[1] += 0.5 * Math.max(0, Math.sin(clamp(e / 8, 0, 1) * Math.PI)); }
      fruit(c, p, 0.14 * g * (1 - smooth(48, 58, t - t1)), i);
    }
  }
  /** Where seed leaves stand waiting: they open at t0 and are gone when what they promised is up. */
  const promise = (c, at, t0, t1, t, yaw = 0, s = 1.4) => { if (t > t0 && t < t1 + 10) seedling(c, at, smooth(t0, t0 + 5, t) * (1 - smooth(t1, t1 + 9, t)), yaw, s); };

  // ---------------------------------------------------------------- a whole garden
  const GARDEN = mkHedge(mkPath([[0.5, 0, -3.1], [0.1, 0, -1.2], [0.1, 0, 1.2], [0.5, 0, 3.1]]), { seed: 5 });
  scene({
    id: 'garden', name: 'Plant, wait, pick', kind: 'One fight, start to finish', length: 214, night: true,
    cam: { target: [1.4, 1.35, 0.3], yaw: LOOK + 0.44, pitch: 0.36, dist: 10.2 },
    about: 'Four foes, four plants, one pull. The hedge goes in first. Then a Tendril on the big one, rooted on your side of it. Then a burr on another, and a tree beside the last. None of them is finished, and you stop working. The leash gets shorter by itself and drags its foe onto the thorns. The burr swells on the back it\'s riding. The tree fills out. When they\'re all in blossom, you pull, once.',
    beats: [[4, 'Sow a hedge'], [24, 'Throw a Tendril over it. It takes a wrist'], [44, 'A burr, on the next one'], [60, 'A tree, beside the archer'], [76, 'Now you wait. The leash is getting shorter by itself'], [116, 'Everything\'s in blossom'], [138, 'Pick it all'], [156, 'It\'s only petals now']],
    build: ['Every plant keeps its own clock. Spring asks each one how old it is, and that one number is how hard it goes off', 'Everything goes at once, but not on the same tick: the nearest first, then outward, a tick a block, so it reads as one pull travelling', 'A foe is dragged along the ground a little each tick, so whatever is in the way stops it there'],
    draw(c, t) {
      const W = [-3.5, 0, 0.35], tp = 142, dead = smooth(tp + 1, tp + 14, t), HP = GARDEN.HP;
      for (let i = 0; i < 10; i++) promise(c, HP.at((i + 0.5) / 10 * HP.len), 8 + i * 0.3, 22, t, i);
      if (dead < 1) hedge(c, GARDEN, { age: q => aged(t, 11 + Math.abs(q.s - HP.len / 2) * 0.8, 1.75), dead });
      // A: the leash
      const R = [-1.7, 0, 1.0], ax = t < 34 ? mixN(8, 5.0, clamp((t + 10) / 44, 0, 1)) : mixN(5.0, 1.15, smooth(38, 104, t)), held = smooth(33, 36, t);
      const A = foe(c, [ax, 0, 0.75], Math.PI, t, { walk: t < 34, pose: held ? { raiseR: 1.55, raiseL: 1.5 - 0.7 * held, lean: 0.3 * held + 0.04 * Math.sin(t * 0.7), legR: 0.35 * held, legL: -0.4 * held } : {}, hits: [[tp, 6.2, true]], lift: 2.6, turns: 2.4, over: 24, dir: norm([1, 0, 0.12]) });
      const hand = handOf(A.p, A.yaw, A.pose, 1), aA = aged(t, 30, 1.75);
      if (t > 26 && t < tp + 16) { const g = t < 34 ? smooth(26, 34, t) : 1, snap = smooth(tp, tp + 2, t); leash(c, R, t < tp + 2 ? hand : lerp(hand, add(R, [1.2, 0.2, 0]), smooth(tp + 2, tp + 9, t)), g, 0.95 * smooth(40, 110, t) * (1 - snap), aA, { sag: 0.25 * (1 - smooth(36, 50, t)) * g, dead: smooth(tp + 2, tp + 14, t) }); }
      if (t > 34 && t < tp + 2) wound(c, A.p, 0.95, 1.5, 0.34, 1.6, smooth(35, 58, t), { r: 0.045, phase: 1, bloom: RIPE(aA) });
      soil(c, R, 26, t, 10);
      // B: the burr
      const bx = t < 90 ? mixN(8.6, 1.2, smooth(6, 96, t) * 0.86 + 0.14 * clamp(t / 90, 0, 1)) : 1.2, B = foe(c, [bx, 0, -1.7], Math.PI, t, { walk: t < 90 ? 0.42 : 0.1, seed: 2, pose: { roll: 0.2 * smooth(80, 120, t) }, hits: [[tp + 3, 2.8, true]], dir: norm([1, 0, -0.5]), lift: 0.9 });
      const bn = bodyWay(B.yaw, B.pose, [0.25, 0.2, 1]), bs = onBody(B.p, B.yaw, B.pose, [1.2 * PX, 19 * PX, 4.6 * PX]);
      if (t > 47 && t < tp + 3) { if (t < 55) burr(c, arc(handOf(W, 0.05, SOW1), bs, 47, 55, t, 0.7), [1, 0.3, 0], 0.3, { s: 1.1, creep: false }); else burr(c, bs, bn, 0.3 + aged(t, 55, 2.0) * 0.9, { s: 1.35 }); }
      burst(c, bs, bn, tp + 3, t, { s: 1.2 });
      // C: the archer, and the tree
      const T = [5.0, 0, 2.5], aT = aged(t, 66, 2.6), C = archer(c, [5.4, 0, 1.35], Math.PI, t, [58, 92, 122], { hits: [[tp + 11, 0.4, true]], dir: [0.5, 0, -0.9], over: 9, turns: 1.5, lift: 0.1 });
      promise(c, T, 60, 72, t, 1, 1.8);
      if (t > 66 && dead < 1 + 1e9) { const wt = smooth(tp + 14, tp + 44, t); tree(c, T, aT, { h: 4.3, crown: 2.0, r: 0.36, seed: 4, keep: 1 - 0.8 * wt, dead: wt, bloom: RIPE(aT) * (1 - smooth(tp, tp + 4, t)) }); }
      if (t > tp - 30) crop(c, [5.0, 4.0, 2.4], [[5.4, 0, 1.35], [5.2, 0, 1.6]], tp + 4, t, 26, 2.0);
      [[58, 1.3, -0.4], [92, 1.1, 0.5], [122, 1.5, -0.1]].forEach(([t0, y, z]) => shot(c, [5.1, 1.35, 1.35], [0.35, y, z], t0, t0 + 5, t, tp + 3));
      // D: straight into the thorns, and held there
      const dh = t > 74; foe(c, walkTo([9, 0, -0.6], [1.15, 0, -0.45], 14, 74, t), Math.PI, t, { walk: !dh, seed: 4, swings: [90, 112], pose: dh ? { roll: 0.05 * Math.sin(t) } : {}, hits: [[tp + 1, 3.6, true]], dir: norm([1, 0, -0.15]), lift: 1.0, over: 16 });
      // the pull
      const pose = acts(t, [[0, STAND], [4, SOW0], [9, SOW1], [17, STAND], [22, STAND], [27, REACH], [36, REACH], [42, SOW0], [47, SOW1], [54, STAND], [59, SOW0], [64, SOW1], [74, STAND], [130, STAND], [137, PICK0], [139, PICK0], [143, PICK1], [160, PICK1], [174, STAND]]);
      hero(c, W, 0.02, pose, { rings: 6, bloom: 1 });
      if (t >= tp) { volley(c, GARDEN, norm([1, 0.02, 0]), tp, t, { n: 60 }); for (let i = 0; i < 6; i++) puff(c, GARDEN.canes[i * 2].P.at(2.7), tp + i * 0.4, t, { seed: i + 2, n: 10, out: 1.5, life: 60 }); puff(c, [5, 4, 2.5], tp + 4, t, { n: 26, out: 2.2, life: 62, seed: 9 }); }
    },
  });

  // ---------------------------------------------------------------- the five core moves
  scene({
    id: 'burr', name: 'Burr', kind: 'Level 1 core move', length: 150, night: false,
    camFor(o) { return o.v === 'friend' ? { target: [0.05, 1.15, 0.1], yaw: LOOK + 0.06, pitch: 0.2, dist: 5.2 } : { target: [0.75, 1.05, 0], yaw: LOOK + 0.3, pitch: 0.24, dist: 6.7 }; },
    options: [{ key: 'v', label: 'How', start: 0, values: [['tap', 'Flick it'], ['fed', 'Feed it first'], ['friend', 'Set it on a friend']] }],
    about: 'A hooked seed that sticks to whatever it hits and goes on growing there. On a foe it drinks, so it grows twice as fast. First it pricks. Then creepers feel their way round the body and drag at the legs. Then it\'s a swollen pod with a flower on it, and whoever wears it should worry. Pick it, and it bursts and throws a new burr onto everyone near.',
    aboutFor(o) { return { fed: 'In a hurry? Hold it, and you feed it from your own bark. A ring goes from your arms into the seed and it\'s grown. Another, and it\'s ripe, sitting in your palm in flower. Throw it like that and it bursts on whoever it hits.', friend: 'Sneak, and you set one by hand instead: on the ground, on a wall, or on a friend\'s shoulder. It folds its leaves and sleeps. It wakes for whoever strikes them.' }[o.v] || this.about; },
    beats: [[4, 'Back, and low'], [9, 'Flicked underarm'], [16, 'It sticks, and pricks'], [44, 'Creepers find their way round. The legs get heavy'], [86, 'In flower'], [100, 'You close your hand'], [104, 'It bursts, and there\'s a new one on each of them']],
    beatsBy: { fed: [[6, 'You hold it'], [16, 'A ring of bark goes into it: grown'], [30, 'Another: ripe'], [46, 'Overarm this time. It\'s heavy'], [56, 'It bursts on whoever it hits'], [62, 'And each of them has one now']], friend: [[8, 'Pressed onto a friend\'s shoulder'], [26, 'It folds up, and sleeps'], [70, 'Somebody strikes them'], [73, 'It wakes'], [78, 'And it has moved house']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The burr is parented to the body part it hit, so it swings with the walk', 'Same drawing at every size: seed, creepers, pod, flower, each reading the age', 'A burr thrown on by a burst leaves the pod as it opens and flies an arc, so you can see who gets one'],
    draw(c, t) {
      const v = this.opt.v, W = [-2.7, 0, 0.1];
      const wear = (f, a, s, i = 0) => { const at = onBody(f.p, f.yaw, f.pose, [2.2 * PX, (18 - 2 * (i % 2)) * PX, (2.6 - 1.2 * i) * PX]), n = bodyWay(f.yaw, f.pose, [1, 0.25, 0.35]); if (a > 0) burr(c, at, n, a, { s, seed: 3 + i }); return [at, n]; };
      if (v === 'friend') {
        const F = [0.4, 0, 0.1], t1 = 70, fk = fade(t - t1, 9, 1, 6), fp = acts(t, [[0, { ...STAND, headPitch: 0.05 }], [t1 - 4, STAND], [t1 + 3, { ...STAND, lean: -0.22, raiseL: 0.7, spreadL: 0.4, legR: 0.3, legL: -0.2 }], [t1 + 14, STAND]]); fp.hurt = 0.5 * fk;
        friendAt(c, [F[0] - 0.25 * smooth(t1, t1 + 4, t), 0, F[2]], 0, fp);
        const x = t < 66 ? mixN(6.4, 1.55, clamp(t / 64, 0, 1)) : 1.55, E = foe(c, [x, 0, 0.1], Math.PI, t, { walk: t < 64, swings: [t1, 118], hits: [[t1 + 6, 1.5, false]], dir: [1, 0, 0], pose: { roll: 0.16 * smooth(100, 130, t) } });
        const at = onBody([F[0], 0, F[2]], 0, fp, [1.3 * PX, 23.2 * PX, 5.4 * PX]), hop = smooth(t1 + 2, t1 + 7, t);
        if (t > 8 && t < t1 + 3) { const s = 0.3 + 0.95 * smooth(10, 24, t), wake = smooth(t1 - 1, t1 + 2, t); burr(c, at, [0.25, 1, 0.4], s, { s: 1.3 + 0.35 * wake, creep: false }); for (let i = 0; i < 3; i++) leaf(c, at, norm([0.6 * Math.cos(i * 2.1), 0.9 - 0.75 * smooth(14, 24, t) + 0.5 * wake, 0.6 * Math.sin(i * 2.1)]), 0.34, 0.14, 0.3 + 0.5 * wake, own(c, LEAF)); }
        const [on, nn] = wear(E, t > t1 + 7 ? 0.5 + aged(t, t1 + 7, 3) * 0.95 : 0, 1.25);
        if (t >= t1 + 3 && t <= t1 + 7) burr(c, arc(at, on, t1 + 3, t1 + 7, t, 0.4), nn, 1.1, { s: 1.15, creep: false });
        if (t >= t1 + 2 && t < t1 + 9 && c.solid()) for (let i = 0; i < 9; i++) { const d = norm([1, 0.35 * (hash(i, 3) - 0.5) * 2, 1.0 * (hash(i, 4) - 0.5)]); thorn(c, add(at, mul(d, (t - t1 - 2) * 0.34)), d, 0.3 * (1 - smooth(t1 + 7, t1 + 9, t)), 0.035); }
        const X = [mixN(-2.4, -0.18, smooth(0, 6, t)) - 2.6 * smooth(26, 48, t), 0, 0.75], walk = (t > 0 && t < 6) || (t > 26 && t < 48) ? 0.5 * Math.sin(t * 0.7) : 0;
        hero(c, X, -0.35 * (1 - smooth(40, 56, t)), { ...acts(t, [[3, STAND], [8, { raiseR: 1.95, spreadR: -0.25, lean: 0.12, legR: 0.1, legL: -0.1 }], [14, { raiseR: 1.95, spreadR: -0.25, lean: 0.18, legR: 0.1, legL: -0.1 }], [24, STAND]]), legR: walk || 0.08, legL: -walk || -0.08 }, { rings: 6 });
        return;
      }
      const fedIt = v === 'fed', t1 = fedIt ? 55 : 16, tb = fedIt ? 55 : 104, slow = fedIt ? 1 : 1 - 0.72 * smooth(t1 + 14, t1 + 70, t);
      const dist0 = q => fedIt ? 0.034 * Math.min(q, tb) : 0.03 * Math.min(q, 30) + 0.017 * clamp(q - 30, 0, 40) + 0.007 * clamp(q - 70, 0, 36);
      const mk = (x, z, i, hits) => foe(c, [x - dist0(t), 0, z], Math.PI, t, { walk: t < tb ? 0.5 * (i ? 1 : slow) : 0, seed: i * 2, pose: i ? {} : { lean: 0.28 * (1 - slow), roll: 0.12 * (1 - slow) }, hits, dir: norm([1, 0, 0.25 * i]), lift: 0.7 });
      const A = mk(4.0, 0, 0, [[t1, 0.12, false], [tb, 1.7, true]]), B = mk(5.1, 1.25, 1, [[tb + 1, 0.8, false]]), C = mk(5.2, -1.2, -1, [[tb + 1, 0.8, false]]);
      const pose = fedIt ? acts(t, [[0, STAND], [6, { raiseR: 1.35, raiseL: 1.2, spreadR: -0.3, spreadL: -0.35, lean: 0.12, legR: 0.15, legL: -0.15, headPitch: 0.35 }], [40, { raiseR: 1.4, raiseL: 1.2, spreadR: -0.3, spreadL: -0.35, lean: 0.16, legR: 0.2, legL: -0.2, headPitch: 0.35 }], [46, { raiseR: 2.9, raiseL: 1.3, spreadR: 0.2, spreadL: 0, lean: -0.28, legR: -0.45, legL: 0.5 }], [50, { raiseR: 0.7, raiseL: -0.6, spreadR: -0.1, spreadL: 0.2, lean: 0.5, legR: 0.6, legL: -0.6, headPitch: -0.3, low: 0.06 }], [64, STAND]])
        : acts(t, [[0, STAND], [5, SOW0], [9, SOW1], [18, STAND], [94, STAND], [99, { ...REACH, raiseR: 1.45, lean: 0.2 }], [104, { raiseR: 1.0, raiseL: 0.1, spreadR: -0.3, lean: -0.12, legR: 0.2, legL: -0.2 }], [122, STAND]]);
      const hand = onArm(W, 0, pose, 1, 13.2, 1.5, 0);
      const age0 = fedIt ? Math.min(3, 0.5 * smooth(4, 10, t) + 0.8 * easeOut(clamp((t - 14) / 8, 0, 1)) + 1.7 * easeOut(clamp((t - 28) / 9, 0, 1))) : 0.35;
      hero(c, W, 0, pose, { rings: fedIt ? 6 - smooth(12, 20, t) - smooth(26, 34, t) + smooth(tb + 6, tb + 22, t) : 6 });
      if (fedIt && c.solid()) for (const a of [12, 26]) if (t > a && t < a + 9) for (let i = 0; i < 6; i++) { const k = clamp((t - a - i * 0.5) / 6, 0, 1), p = lerp(onArm(W, 0, pose, 1, 1 + i, 2.6, 0), hand, k); c.box(p, 0.035, 0.035, 0.035, i, i, 0, own(c, BARK_L), 1 - smooth(0.9, 1, k)); }
      const n0 = bodyWay(A.yaw, A.pose, [1, 0.25, 0.35]);
      if (t < (fedIt ? 49 : 9)) { if (fedIt || t > 1) burr(c, hand, [0.2, 1, 0.2], age0, { s: fedIt ? 1.15 : 0.9, creep: false }); }
      else if (t < t1) burr(c, arc(hand, onBody(A.p, A.yaw, A.pose, [2.2 * PX, 18 * PX, 2.6 * PX]), fedIt ? 49 : 9, t1, t, fedIt ? 0.25 : 0.55), n0, age0, { s: 1.15, creep: false, seed: t });
      const [at, n] = wear(A, t >= t1 && t < tb && !fedIt ? 0.4 + aged(t, t1, 2.4) * 0.95 : 0, 1.45);
      if (!fedIt && t >= t1) K.chips(c, at, n, t1, t, LEAF_L, 5, 3, 10, 0.1);
      burst(c, at, n, tb, t, { s: 1.35, n: 30, petals: 26 });
      [B, C].forEach((f, i) => { const [p] = wear(f, t > tb + 8 ? 0.35 + aged(t, tb + 8, 2.6) * 0.95 : 0, 1.35, i); if (t >= tb && t <= tb + 8) burr(c, arc(at, p, tb, tb + 8, t, 0.6), [-1, 0.4, 0], 0.4, { s: 1.1, creep: false, seed: i }); });
    },
  });

  const LEDGE = 5.2;
  scene({
    id: 'tendril', name: 'Tendril', kind: 'Level 1 core move', length: 156, night: false,
    camFor(o) { return { catch: { target: [0.6, 2.7, 0], yaw: LOOK + 0.28, pitch: 0.12, dist: 9.6 }, snare: { target: [0.6, 1.7, 0], yaw: LOOK + 0.3, pitch: 0.16, dist: 8.2 } }[o.v] || { target: [0.7, 1.05, 0], yaw: LOOK + 0.34, pitch: 0.26, dist: 8.2 }; },
    options: [{ key: 'v', label: 'How', start: 0, values: [['leash', 'Leash a foe'], ['catch', 'Catch a friend'], ['snare', 'Set a snare']] }],
    about: 'A vine comes up at your feet, not out of your hand, and goes for what you look at. From then on the ground has hold of them. It winds itself up like the spring on a pea shoot, so the leash keeps getting shorter whether you\'re watching or not, until they\'re at the root and can\'t lift their arms. Pick it, and the spring lets go.',
    aboutFor(o) { return { catch: 'The same vine, thrown at a friend who\'s falling. It goes up to meet them, gives like a bough as it takes their weight, and sets them down. Then it lets go. It never holds a friend who doesn\'t want holding.', snare: 'Sneak, and you bend a sapling over and pin its tip to the grass. Then you walk away. The first foe to put a foot there goes up by one ankle, and hangs there, thinking about it, until you pick them.' }[o.v] || this.about; },
    beats: [[4, 'The long lean, open hand'], [10, 'It comes up by your feet'], [20, 'It has an arm'], [30, 'And starts to wind up'], [104, 'At the root, arms pinned, in blossom'], [122, 'You pull'], [126, 'And the spring lets go']],
    beatsBy: { catch: [[2, 'A friend goes over the edge'], [10, 'You reach'], [22, 'It has them, and gives'], [44, 'Down'], [62, 'And it lets go']], snare: [[8, 'You bend a sapling to the ground'], [26, 'Its tip is a noose now'], [40, 'You leave it there'], [82, 'A foot in the wrong place'], [88, 'Up'], [134, 'Pick it, and it\'s done with them']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Slack becomes coils: the same length of vine at every tick, so the coil tightens exactly as fast as the foe is pulled', 'The vine follows the wrist it took, not the middle of the body', 'It is rooted where you stood, so where you stand when you throw it is the whole aim'],
    stage(c, o) { if (o.v === 'catch') cliff(c, 2, 8, -3, 3, LEDGE | 0); },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'catch') {
        const W = [-3.2, 0, 0.3], R = [-2.3, 0, 0.5], top = 5.0, x = t < 8 ? 2.6 - 0.7 * smooth(0, 8, t) - 0.35 : 1.55 - 1.0 * smooth(8, 22, t);
        const y = t < 8 ? top : t < 21 ? top - 0.0125 * (t - 8) ** 2 : t < 60 ? (t < 30 ? 2.89 - 0.75 * Math.sin((t - 21) / 9 * Math.PI / 2) : mixN(2.14, 0, smooth(32, 52, t))) : 0;
        const down = smooth(46, 54, t), F = [x, y, 0.1], fp = t < 21 ? { raiseR: 2.6 + 0.3 * Math.sin(t), raiseL: 2.4 - 0.3 * Math.sin(t * 1.1), spreadR: 0.5, spreadL: 0.6, legR: 0.5 * Math.sin(t * 0.8), legL: -0.4 * Math.sin(t * 0.8), lean: -0.3 * smooth(6, 14, t) } : mixPose({ raiseR: 1.1, raiseL: 1.2, spreadR: 0.4, spreadL: 0.5, legR: 0.5, legL: 0.2, lean: 0.35 }, STAND, down);
        K.figure(c, 'ally', F, Math.PI, { ...fp, tumble: 0.35 * smooth(8, 20, t) * (1 - smooth(22, 32, t)) }); shade(c, [x, 0, 0.1], 0.5, 0.25 * smooth(5, 0, y));
        const rel = smooth(62, 80, t), mid = add(F, [0, 0.95, 0]), g = smooth(11, 21, t) * (1 - 0.0 * rel), a = aged(t, 11, 1.6);
        if (t > 11) { const lift = mixN(1.6, 0.5, smooth(30, 54, t)), P0 = mkPath([R, add(R, [0.05, 1.0 * lift, 0]), add(lerp(R, mid, 0.42), [-0.3, 0.9 * lift, 0]), add(mid, [-0.45, 0.35 * lift, 0.05]), add(mid, [-0.3, 0, 0.1])]), END = mkPath([R, add(R, [0.05, 0.9, 0]), add(R, [0.7, 1.45, 0]), add(R, [1.35, 1.1, 0]), add(R, [1.45, 0.7, 0.05])]);
          const P = { len: P0.len, at: s => lerp(P0.at(s), END.at(s / P0.len * END.len), rel), dir: s => norm(sub(P0.at(Math.min(P0.len, s + 0.05)), P0.at(Math.max(0, s - 0.05)))) };
          stem(c, P, P.len * g, { r: 0.09, tip: 0.6, bark: BARKED(a), curl: Math.max(1 - smooth(0.85, 1, g), rel), curlLen: 0.09, leaves: 0.45, leaf: 0.32, seed: 3, blooms: [0.3, 0.55, 0.8].map(f => [f, RIPE(a), 0.2]) });
          wound(c, F, 0.72, 1.12, 0.36, 1.5, smooth(20, 27, t) * (1 - rel), { r: 0.055, bark: 0.4, phase: Math.PI }); soil(c, R, 11, t, 8); }
        hero(c, W, 0, acts(t, [[4, STAND], [10, REACH], [22, { ...REACH, raiseR: 2.0, lean: 0.15 }], [30, { ...HAUL, raiseR: 1.3, raiseL: 1.1 }], [52, { ...STAND, raiseR: 0.6 }], [66, STAND]]), { rings: 6 });
        return;
      }
      if (v === 'snare') {
        const R = [-0.5, 0, 0], N = [1.7, 0.06, 0], tu = 86, up = t < tu ? 0 : 1 - Math.exp(-(t - tu) * 0.42) * Math.cos((t - tu) * 0.62), bent = smooth(9, 24, t), tp = 134, a = aged(t, 1, 2.0), H = 4.3;
        const S = k => mkPath([R, add(R, [0.1 + 0.05 * k, 1.35, 0]), add(R, [mixN(0.15, 0.9, k), mixN(2.5, 2.2, k), 0]), add(R, [mixN(0.55, 1.95, k), mixN(3.4, 1.3, k), 0]), add(R, [mixN(1.0, 2.2, k), mixN(H, 0.12, k), 0])]);
        const k = t < tu ? bent : 1 - up * mixN(0.8, 1, smooth(tp + 2, tp + 5, t)), P = S(k), tip = P.at(P.len), dead = smooth(tp + 3, tp + 18, t);
        stem(c, moved(P, dead ? p => [p[0], p[1] * (1 - 0.93 * easeIn(dead)), p[2]] : null), P.len * smooth(0, 9, t), { r: 0.13, tip: 0.3, bark: 0.25 + 0.75 * BARKED(a), leaves: 0.34, leaf: 0.34, seed: 6, step: 0.2, curl: 1 - smooth(4, 12, t), dead, shed: dead, blooms: [0.4, 0.55, 0.7, 0.82, 0.93].map((f, i) => [f, smooth(100 + i * 2, 112 + i * 2, t) * (1 - dead), 0.22]) });
        // the noose, and after that the ankle
        const caught = t >= tu, sway = caught ? 0.32 * Math.exp(-(t - tu) * 0.02) * Math.sin((t - tu) * 0.16) : 0, drop = smooth(tp + 2, tp + 9, t);
        if (!caught) { const pts = []; for (let i = 0; i <= 14; i++) { const q = i / 14 * TAU * bent; pts.push([N[0] + 0.34 - 0.34 * Math.cos(q), 0.06, 0.34 * Math.sin(q)]); } if (bent > 0.3) stem(c, mkPath(pts, true), 9, { r: 0.045, bark: 0.3, step: 0.15, leaves: 0.4, leaf: 0.18, sides: 4 }); }
        if (t < tu) foe(c, walkTo([7.5, 0, 0], [2.02, 0, 0], 38, tu, t), Math.PI, t, { walk: t > 38 });
        else {
          const q = smooth(tu, tu + 4, t), yw = Math.PI + 0.5 * Math.sin((t - tu) * 0.07), turn = mixN(0, Math.PI, q) + sway * (1 - drop) - 1.5 * drop;
          const pose = { raiseR: 2.7 + 0.3 * Math.sin(t * 0.55), raiseL: 2.5 + 0.35 * Math.sin(t * 0.47 + 1), legR: 0.05, legL: 0.95 + 0.25 * Math.sin(t * 0.4), tumble: turn, hurt: fade(t - tu, 8, 0.6, 6) + fade(t - tp - 8, 9, 0.7, 6) };
          // it hangs by its feet, and a figure turns about its feet
          const body = [mixN(2.02, tip[0] + 0.6 * sway, q) + 1.1 * drop, mixN(0, Math.max(0.1, tip[1] - 0.42), easeOut(q)) * (1 - easeIn(drop)) + 0.12 * drop, 0];
          K.figure(c, 'zombie', body, yw, pose); shade(c, [body[0], 0, 0], 0.5, 0.2);
          if (drop < 0.05) { const an = [body[0], body[1] - 0.12, 0.12], L = mkPath([tip, add(lerp(tip, an, 0.5), [0.04, 0, 0]), an]); stem(c, L, L.len, { r: 0.05, bark: 0.6, step: 0.12, sides: 4 }); wound(c, [an[0], an[1] - 0.24, an[2]], 0, 0.26, 0.19, 1.8, smooth(tu, tu + 3, t), { r: 0.04, bark: 0.6 }); }
          if (t > tp) puff(c, add(tip, [0, -0.2, 0]), tp + 2, t, { n: 22, out: 1.5 });
        }
        soil(c, R, 1, t, 6);
        const lx = -1.55 - 2.2 * smooth(34, 62, t), wk = t > 34 && t < 62 ? 0.45 * Math.sin(t * 0.6) : 0;
        hero(c, [lx, 0, 0.55], t > 34 && t < 58 ? Math.PI : -0.1, { ...acts(t, [[0, STAND], [6, { raiseR: 2.3, raiseL: 2.2, spreadR: -0.1, spreadL: -0.1, lean: 0.1, legR: 0.3, legL: -0.2 }], [22, { raiseR: 1.2, raiseL: 1.1, spreadR: -0.1, spreadL: -0.1, lean: 0.75, legR: 0.6, legL: -0.5, low: 0.1 }], [28, { ...KNEEL }], [34, STAND], [126, STAND], [131, PICK0], [136, PICK1], [150, STAND]]), ...(wk ? { legR: wk, legL: -wk } : {}) }, { rings: 6 });
        return;
      }
      const W = [-3.1, 0, 0.1], R = [-2.2, 0, 0.45], tp = 126, x = mixN(4.6, -1.05, smooth(24, 108, t)), pin = smooth(92, 106, t), a = 0.2 + aged(t, 10, 1.9) * 0.95;
      const strug = t > 22 && t < tp ? 0.07 * Math.sin(t * 0.8) * (1 - 0.7 * pin) : 0;
      const A = foe(c, [t < 20 ? 5.0 - 0.02 * t : x, 0, 0.1], Math.PI, t, { walk: t < 20, pose: t < 20 ? {} : { raiseR: mixN(1.7, 0.15, pin), raiseL: mixN(0.9, 0.15, pin) + strug, spreadR: 0, lean: mixN(0.34, 0.12, pin) + strug, legR: mixN(0.5, 0.1, pin), legL: mixN(-0.45, -0.1, pin), roll: strug }, hits: [[tp, 6.8, true]], dir: [1, 0, 0], lift: 3.2, turns: 2.5, over: 26 });
      const grip = lerp(handOf(A.p, A.yaw, A.pose, 1), add(A.p, [-0.32, 1.0, 0.05]), pin), g = smooth(10, 20, t), snap = smooth(tp, tp + 2, t), die = smooth(tp + 5, tp + 20, t);
      if (t > 10) leash(c, R, t < 20 ? lerp(add(R, [0.3, 0.6, 0]), grip, g) : t < tp + 2 ? grip : lerp(grip, add(R, [1.8, 0.7 * (1 - die), 0]), smooth(tp + 2, tp + 8, t)), t < 20 ? Math.max(0.2, g) : 1, 0.92 * smooth(24, 100, t) * (1 - snap), a, { sag: 0.3 * (1 - smooth(20, 32, t)), dead: die, r: 0.085 });
      if (t > 20 && t < tp + 3) wound(c, A.p, 0.55, 1.42, 0.38, 3, smooth(40, 104, t), { r: 0.06, bloom: RIPE(a), phase: Math.PI, bark: BARKED(a) });
      soil(c, R, 10, t, 10); if (t > tp) puff(c, add(R, [1.2, 1.0, 0]), tp, t, { n: 24, out: 1.9 });
      hero(c, W, 0, acts(t, [[0, STAND], [5, { ...REACH, lean: -0.1, raiseR: 0.5 }], [11, REACH], [22, REACH], [36, STAND], [112, STAND], [120, { ...REACH, raiseL: 1.4 }], [124, { ...REACH, raiseL: 1.4 }], [128, HAUL], [140, HAUL], [152, STAND]]), { rings: 6 });
    },
  });

  /** The share of a smooth() ease at which it reaches k. */
  const invSmooth = k => { let a = 0, b = 1; for (let i = 0; i < 14; i++) { const m = (a + b) / 2; if (m * m * (3 - 2 * m) < k) a = m; else b = m; } return (a + b) / 2; };
  const SPRH = mkHedge(mkPath([[1.7, 0, -1.5], [1.6, 0, 0.2], [1.8, 0, 1.6]]), { seed: 6, per: 2.4 });
  scene({
    id: 'spring', name: 'Spring', kind: 'Level 3 core move', length: 132, night: true,
    camFor(o) { return o.v === 'run' ? { target: [0.4, 1.0, 0.2], yaw: LOOK + 0.3, pitch: 0.24, dist: 8.4 } : { target: [1.9, 0.95, 0], yaw: LOOK + 0.42, pitch: 0.42, dist: 9.6 }; },
    options: [{ key: 'v', label: 'How', start: 0, values: [['wave', 'Hold it'], ['run', 'On the run']] }],
    about: 'A tap picks everything you have out. Hold it instead, and you bring spring on early: it runs out from your palms along the ground, and grass and small flowers come up where it\'s been. Every plant it reaches gets older on the spot, a ring of your bark at a time. Let go, and you pick the lot.',
    aboutFor(o) { return o.v === 'run' ? 'Sprinting, you don\'t stop to pick. They go off one by one as you pass, each at whoever is nearest to it. A row of burrs you planted ten seconds ago is a very good road to be chased down.' : this.about; },
    beats: [[4, 'Right down, palms to the grass'], [12, 'Spring runs out along the ground'], [22, 'What it reaches gets older: bark'], [44, 'And again: blossom'], [72, 'Hands close'], [78, 'Let go: all of it']],
    beatsBy: { run: [[0, 'Three behind you'], [18, 'The first goes as you pass'], [32, 'The next'], [46, 'And the next'], [62, 'You never looked round']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The front moves at one speed on both sides, so a plant ages on the tick the flowers reach it', 'The meadow is only a drawing: grass blades and flowers that fold away after ten seconds', 'Each ring that leaves your arm goes into the ground as a pulse you can follow outward'],
    draw(c, t) {
      if (this.opt.v === 'run') {
        const x = mixN(-7.5, 7.5, clamp((t - 2) / 74, 0, 1)), W = [x, 0, 0.9], run = 0.95 * Math.sin(t * 0.85);
        [-4.0, -1.1, 1.8, 4.6].forEach((bx, i) => {
          const at = [bx, 0, -0.35 - 0.25 * (i % 2)], t0 = 2 + (bx + 0.5 + 7.5) / 15 * 74;
          const f0 = [bx + 1.5, 0, -1.2 - 0.3 * (i % 2)]; foe(c, walkTo(add(f0, [0.9, 0, -2.4]), f0, 0, t0 - 6, t), yawTo(f0, [bx, 0, 0.9]), t, { walk: t < t0 - 4 ? 0.4 : 0, seed: i, hits: [[t0 + 3, 2.6, true]], dir: norm([0.6, 0, -1]), lift: 1.0 });
          if (t < t0 + 1) burr(c, [at[0], 0, at[2]], UP, 3, { s: 1.6, seed: i + 2 }); burst(c, [at[0], 0.35, at[2]], UP, t0 + 1, t, { s: 1.35, n: 30, petals: 24, seed: i + 4 });
        });
        const near = [-4.0, -1.1, 1.8, 4.6].reduce((m, bx) => Math.max(m, fade(Math.abs(t - (2 + (bx + 8) / 15 * 74)) + 0.01, 0.01, 1, 6)), 0);
        hero(c, W, 0, { raiseR: mixN(-run * 0.9, 1.0, near), raiseL: run * 0.9, spreadR: 0.1, spreadL: mixN(0.1, 1.2, near), lean: 0.42, legR: run, legL: -run, low: 0.03 + 0.05 * Math.abs(Math.sin(t * 0.85)), headPitch: -0.2 }, { rings: 6 });
        for (let i = 0; i < 2; i++) foe(c, [mixN(-12.5, 2.5, clamp((t - 2) / 90, 0, 1)) - i * 1.1, 0, 0.7 + i * 0.7], 0, t, { walk: 0.8, seed: i * 2 });
        return;
      }
      const W = [-2.4, 0, 0], tp = 78, sp = 0.155, front = Math.max(0, (t - 12) * sp * (t < tp ? 1 : 1)), fr = Math.min(front, 9.5), o = add(W, [0.75, 0, 0]), die = smooth(tp + 2, tp + 14, t);
      const two = d => { const e = t - 12 - d / sp; return e <= 0 ? 0 : 0.8 * easeOut(clamp(e / 8, 0, 1)) + (t < 40 ? 0 : 1.2 * easeOut(clamp((t - 40 - d * 2) / 9, 0, 1))); };
      meadow(c, o, 0.3, 9.2, d => smooth(d + 0.05, d + 1.3, fr) * (1 - 0.75 * smooth(tp + 20, 130, t)), 5, 5.5);
      if (c.glow() && t > 12 && t < 66) for (const t0 of [12, 40]) { const d = (t - t0) * (t0 === 12 ? sp : 0.5); if (d > 0 && d < 9) c.ring([o[0], 0.04, o[2]], UP, d, 0.18, 0, TAU, PINK, 0.3 * (1 - d / 9)); }
      const dd = p => dist(p, o), pose = acts(t, [[0, STAND], [5, { ...KNEEL }], [70, { ...KNEEL, lean: 0.95 }], [74, PICK0], [79, PICK1], [96, PICK1], [110, STAND]]);
      const H = SPRH; if (die < 1) hedge(c, H, { age: q => Math.min(3, 0.75 + two(dd(q.root))), dead: die });
      // burrs on the ground, a vine that has a foe, and the foes themselves
      const spots = [[1.0, 0, 2.3], [2.1, 0, -2.2], [5.9, 0, -1.2]];
      spots.forEach((p, i) => { if (t < tp + 2 + i) burr(c, p, UP, Math.min(3, 0.6 + two(dd(p))), { s: 1.5, seed: i + 3 }); burst(c, add(p, [0, 0.35, 0]), UP, tp + 2 + i, t, { s: 1.35, n: 28, petals: 24, seed: i }); });
      const R = [3.4, 0, 1.6], aR = Math.min(3, 0.7 + two(dd(R))), cl = smooth(1.2, 2.6, aR), A = foe(c, [mixN(5.6, 4.3, cl), 0, 2.2], yawTo([5, 0, 2.2], R), t, { pose: { raiseR: 1.6, raiseL: 0.9, lean: 0.3, legR: 0.35, legL: -0.35, roll: 0.06 * Math.sin(t * 0.7) }, hits: [[tp + 3, 4.2, true]], dir: norm([1, 0, 0.4]), lift: 2.2, turns: 2.5, over: 20 });
      leash(c, R, t < tp + 5 ? handOf(A.p, A.yaw, A.pose, 1) : lerp(handOf(A.p, A.yaw, A.pose, 1), add(R, [1, 0.1, 0]), smooth(tp + 5, tp + 8, t)), 1, 0.85 * cl * (1 - smooth(tp + 3, tp + 5, t)), aR, { dead: smooth(tp + 6, tp + 18, t) });
      foe(c, walkTo([8, 0, 0.2], [2.75, 0, 0.2], 0, 58, t), Math.PI, t, { walk: t < 58, hits: [[tp + 1, 3.4, true]], dir: [1, 0, -0.1], lift: 0.9 });
      foe(c, walkTo([7, 0, -2.6], [2.9, 0, -1.7], 4, 60, t), Math.PI, t, { walk: t < 60, seed: 3, hits: [[tp + 3, 2.8, true]], dir: norm([1, 0, -0.5]), lift: 0.9 });
      hero(c, W, 0, pose, { rings: 6 - smooth(12, 22, t) - smooth(40, 50, t) + 2 * smooth(tp + 4, tp + 26, t) });
      if (t >= tp) { volley(c, H, [1, 0, 0], tp + 1, t, { n: 34 }); for (let i = 0; i < 4; i++) puff(c, H.canes[i * 2].P.at(2.5), tp + 1, t, { seed: i + 2, n: 10, out: 1.4, life: 46 }); }
    },
  });

  const CORNER = mkHedge(mkPath([[-1.6, 0, 2.3], [0.4, 0, 2.35], [1.75, 0, 1.5], [2.1, 0, 0], [1.75, 0, -1.5], [0.4, 0, -2.35], [-1.6, 0, -2.3]]), { seed: 9, h: 2.2, per: 2.2 });
  const GATE = mkHedge(mkPath([[0.1, 0, -3.2], [0, 0, 0], [0.1, 0, 3.2]]), { seed: 12, per: 2.3 });
  scene({
    id: 'hedge', name: 'Hedge', kind: 'Level 6 core move', length: 144, night: false,
    camFor(o) { return { corner: { target: [0.5, 0.9, 0], yaw: LOOK + 0.5, pitch: 0.5, dist: 9.4 }, bower: { target: [0.1, 1.05, 0], yaw: LOOK + 0.35, pitch: 0.24, dist: 7.6 } }[o.v] || { target: [0.3, 1.1, 0.2], yaw: LOOK + 0.72, pitch: 0.3, dist: 8.8 }; },
    options: [{ key: 'v', label: 'How', start: 0, values: [['gate', 'A friend runs through'], ['corner', 'Draw it round a corner'], ['bower', 'A bower']] }],
    about: 'Thorny canes in a line seven blocks long, that arch over and root again until there\'s no way through. Unless you\'re a friend. Then the canes lean out of your way as you come, and close again on your heels. What\'s chasing you finds out about the thorns.',
    aboutFor(o) { return { corner: 'Hold it, and it comes up at its full height, and follows your aim for as long as you hold. So draw what you need: a wall, a corner, a ring all the way round. It costs a ring for each age, the same as everything.', bower: 'Sneak, and the canes go right over your heads and root on the other side: a bower, for you and whoever is with you. When it blossoms, it blossoms on the inside too.' }[o.v] || this.about; },
    beats: [[0, 'A friend with company'], [30, 'The canes lean aside'], [44, 'And close behind them'], [54, 'Not for you'], [84, 'In blossom'], [104, 'It leans over, and roots a step further on']],
    beatsBy: { corner: [[6, 'You hold it, and draw'], [16, 'It comes up where you look, full height at once'], [48, 'All the way round'], [62, 'Arrows stop in it'], [90, 'And it\'s in blossom on your side']], bower: [[4, 'Low, both arms round'], [10, 'Canes up in a ring'], [26, 'They meet over your heads'], [50, 'Nothing gets in'], [84, 'It blossoms on the inside too']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Not blocks. Canes near a friend lean away, and the server asks the same question to let them through', 'Shots stop at the line and stay in it, sticking out', 'It never closes with a friend inside its thorns: whoever stands where a cane would come up moves the cane'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'corner') {
        const W = [-0.9, 0, 0.1], HP = CORNER.HP, front = HP.len * smooth(8, 50, t), aimAt = HP.at(Math.min(HP.len, front + 0.2)), F = [-1.7, 0, -0.6];
        hedge(c, CORNER, { age: q => { const t0 = 10 + 40 * invSmooth(q.s / HP.len); return t < t0 ? 0 : Math.min(3, 1.95 * easeOut(clamp((t - t0) / 8, 0, 1)) + aged(t, 58, 2.8) * 0.36); } });
        for (let i = 0; i < 16; i++) { const s = (i + 0.5) / 16 * HP.len, t0 = 10 + 40 * invSmooth(s / HP.len); promise(c, HP.at(s), t0 - 7, t0, t, i); }
        const yw = t < 58 ? yawTo(W, aimAt) : -0.2, draw = smooth(4, 9, t) * (1 - smooth(50, 60, t));
        hero(c, W, yw, mixPose(STAND, { raiseR: 1.35, raiseL: 0.2, spreadR: 0, spreadL: 0.3, lean: 0.24, legR: 0.4, legL: -0.4, headPitch: 0 }, draw), { rings: 6 - 2 * smooth(8, 50, t) });
        const well = smooth(90, 130, t); friendAt(c, F, 0.2, { raiseR: 0.6 - 0.5 * well, raiseL: 1.0 - 0.9 * well, spreadL: -0.4 * (1 - well), lean: 0.5 * (1 - well), legR: 0.25, legL: -0.25, headPitch: 0.35 * (1 - well) });
        mend(c, [[0.8, 1.9, 1.9], [1.7, 1.6, -0.6], [0.3, 1.8, -2.0]], chest(F), 86, 134, t);
        [[6.5, 0.6, 2.95, 0.3, 0], [5.5, 3.6, 2.2, 2.2, 1], [6, -3, 2.1, -2.0, 2], [1.4, 6, 0.2, 3.2, 3]].forEach(([x0, z0, x1, z1, i]) => { const t1 = 58 + i * 4; foe(c, walkTo([x0, 0, z0], [x1, 0, z1], 4, t1, t), yawTo([x1, 0, z1], W), t, { walk: t < t1, seed: i, swings: [t1 + 14, t1 + 44], pose: t > t1 ? { roll: 0.06 * Math.sin(t * 0.8 + i) } : {} }); });
        archer(c, [6.2, 0, -1.4], Math.PI, t, [62, 94], {}); [[62, 1.3, 0.55], [94, 1.7, -0.35]].forEach(([t0, y, z]) => shot(c, [5.9, 1.35, -1.4], [2.35, y, z], t0, t0 + 5, t));
        return;
      }
      if (v === 'bower') {
        const W = [-0.35, 0, -0.1], F = [0.45, 0, 0.35], n = 11, a = aged(t, 9, 2.3), dn = 0;
        for (let i = 0; i < n; i++) {
          const q = i / n * TAU, w = 1.15 + 0.25 * hash(i, 2), at = (r, y, k) => [Math.cos(q + k) * r, y, Math.sin(q + k) * r], g = a <= 0 ? 0 : Math.min(1, 0.25 * easeOut(clamp((t - 9 - (i % 3)) / 6, 0, 1)) + 0.75 * smooth(12 + i % 3, 34 + 2 * (i % 3), t));
          const P = mkPath([at(1.75, 0, 0), at(1.95, 0.8, 0.05 * w), at(1.65, 1.7, 0.2 * w), at(0.7, 2.4, 0.5 * w), at(0.75, 2.42, 2.4 * w), at(1.6, 1.75, 2.85 * w), at(1.9, 0.9, 3.0 * w), at(1.75, 0.02, 3.08 * w)]);
          promise(c, P.at(0), 5, 12, t, i); stem(c, P, P.len * g, { r: 0.066, tip: 0.55, fat: 1.4, bark: BARKED(a), curl: 1 - smooth(0.8, 1, g), leaves: 0.3, leaf: 0.34, thorns: 0.45, thorn: 0.13, seed: i, sway: 0.03, blooms: [0.14, 0.28, 0.42, 0.56, 0.7, 0.84].map((f, j) => [f, smooth(0, 0.7, RIPE(a) - 0.06 * j), 0.2]) });
        }
        const well = smooth(84, 124, t); friendAt(c, F, 0.6, { raiseR: 0.5 - 0.4 * well, raiseL: 1.0 - 0.9 * well, spreadL: -0.4 * (1 - well), lean: 0.55 * (1 - well), legR: 0.3, legL: -0.3, headPitch: 0.35 * (1 - well), low: 0.05 * (1 - well) });
        mend(c, [[0.4, 2.3, 0.5], [-0.6, 2.2, 0.8], [1.3, 1.5, 0.8]], chest(F), 78, 134, t);
        hero(c, W, 0.1, acts(t, [[0, STAND], [4, { ...KNEEL, spreadR: 0.8, spreadL: 0.8, lean: 0.9 }], [12, { ...KNEEL, spreadR: 1.0, spreadL: 1.0, lean: 0.95 }], [28, { ...STAND, raiseR: 2.6, raiseL: 2.6, spreadR: 0.4, spreadL: 0.4, headPitch: -0.3 }], [44, STAND]]), { rings: 6 });
        [[0.2, 6, 34], [2.6, 5, 44], [-1.3, 6, 40]].forEach(([q, r0, t1], i) => { const d = [Math.cos(q), 0, Math.sin(q)], at = lerp(mul(d, r0), mul(d, 2.45), clamp(t / t1, 0, 1)); foe(c, at, yawTo(at, [0, 0, 0]), t, { walk: t < t1, seed: i * 2, swings: [t1 + 10, t1 + 34, t1 + 62], pose: t > t1 ? { roll: 0.05 * Math.sin(t * 0.7 + i) } : {} }); });
        [[56, 1.6, 0.9], [92, 2.1, 0.3]].forEach(([t0, y, z]) => shot(c, [8, 2.2, 2.4], [1.55, y, z], t0, t0 + 6, t));
        return;
      }
      // a friend runs through, and what follows them doesn't
      const fx = mixN(5.2, -3.6, clamp(t / 74, 0, 1)), fz = 0.35, W = [-3.2, 0, -1.6], a = 1.35 + 0.0 * t, HP = GATE.HP, dn = 0, F = [fx, 0, fz], run = t < 74 ? 0.9 * Math.sin(t * 0.8) : 0;
      const step = 1.6 * smooth(100, 132, t);
      hedge(c, GATE, { age: q => Math.max(1.7 + 0.2 * smooth(0, 40, t), aged(t + 56, 0, 1.14)), part: [F] });
      if (t > 100) hedge(c, GATE2, { age: q => aged(t, 104 + Math.abs(q.s - 3.2) * 1.4, 4.6) });
      friendAt(c, F, Math.PI + (t > 74 ? 0 : 0) + Math.PI * smooth(76, 88, t), { raiseR: -run * 0.8, raiseL: run * 0.8, spreadR: 0.1, spreadL: 0.1, lean: 0.34 * (1 - smooth(70, 78, t)), legR: run, legL: -run });
      [[7.0, 0.5, 1.2, 0.45, 60, 1], [8.0, -0.6, 1.35, -0.75, 72, 2], [8.6, 1.4, 1.25, 1.75, 78, 3]].forEach(([x0, z0, x1, z1, t1, i]) => foe(c, add(walkTo([x0, 0, z0], [x1, 0, z1], 0, t1, t), [step, 0, 0]), Math.PI, t, { walk: t < t1 ? 0.75 : step > 0 && t < 132 ? 0.3 : 0, seed: i, swings: [t1 + 4, t1 + 26].filter(q => q < 100), hits: [[t1 + 1, 0.05, false], [t1 + 27, 0.05, false]], dir: [1, 0, 0], pose: t > t1 ? { roll: 0.08 * Math.sin(t * 0.9 + i) } : {} }));
      hero(c, W, 0.35, acts(t, [[0, { ...STAND, raiseR: 0.5, lean: 0.1 }], [20, { ...STAND, raiseR: 1.3, spreadR: 0.5 }], [46, { ...STAND, raiseR: 1.4, spreadR: -0.3 }], [60, STAND]]), { rings: 6 });
    },
  });
  const GATE2 = mkHedge(mkPath([[1.7, 0, -3.1], [1.6, 0, 0], [1.7, 0, 3.1]]), { seed: 21, h: 2.1 });

  /** Thorns let go all round something at t0. */
  function ringOfThorns(c, o, t0, t, R = 2.6, n = 26, y0 = 0.9) {
    const e = t - t0; if (!c.solid() || e < 0 || e > 10) return;
    for (let i = 0; i < n; i++) { const a = i * 2.4, d = norm([Math.cos(a), 0.05 + 0.3 * (hash(i, 7) - 0.4), Math.sin(a)]), k = R * (1 - Math.exp(-e * 0.4)); thorn(c, add(add(o, [0, y0 + 0.9 * hash(i, 8), 0]), mul(d, 0.4 + k)), d, 0.36 * (1 - smooth(6, 10, e)), 0.04); }
  }
  const PLAT = 7.4;
  scene({
    id: 'tree', name: 'Tree', kind: 'Level 10 core move', length: 164, night: false,
    camFor(o) { return { lift: { target: [0.5, 1.5, 0], yaw: LOOK + 0.35, pitch: 0.2, dist: 10.5 }, hollow: { target: [0.2, 1.15, 0], yaw: LOOK + 0.32, pitch: 0.2, dist: 7.0 } }[o.v] || { target: [1.0, 2.1, 0], yaw: LOOK + 0.32, pitch: 0.2, dist: 11 }; },
    options: [{ key: 'v', label: 'How', start: 0, values: [['pick', 'Grow it, pick it'], ['lift', 'Up with you'], ['hollow', 'A hollow trunk']] }],
    about: 'A post first, then a trunk to stand behind, then a crown nine blocks wide. Archers on the roof can\'t see your friends any more. When it\'s in blossom, everyone underneath mends, and a crop is swelling up there. Your friends are welcome to stand under it. Your foes should look up.',
    aboutFor(o) { return { lift: 'Hold it, and it comes up under your own feet and takes you with it, twelve blocks up, with anyone who was standing beside you. They get off where they like.', hollow: 'Sneak, and look at a friend in trouble. A hollow trunk comes up round them and shuts. Whatever was about to happen to them happens to the bark. It opens the moment they step out, or after five seconds.' }[o.v] || this.about; },
    beats: [[4, 'A seed, underarm'], [14, 'A post'], [40, 'A trunk to stand behind'], [62, 'Boughs, and a crown'], [96, 'Blossom, and a crop swelling'], [126, 'You pull'], [131, 'The whole crop comes down']],
    beatsBy: { lift: [[6, 'You hold it, and it comes up under you'], [16, 'Up'], [56, 'The crown opens round your feet'], [84, 'They can stay down there']], hollow: [[4, 'A friend, down, and three of them'], [16, 'Staves of wood come up all round'], [30, 'And shut'], [40, 'It\'s only bark'], [104, 'Your friend steps out, and it opens for them']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The roots grip the ground and never break it: nothing under a tree has changed when it\'s gone', 'Riding up is a lift the server moves, the same height at the same tick as the drawing', 'The crop hangs where the crown is, so where fruit will land can be read from below'],
    follow(t, o) { return o.v === 'lift' ? [0, 5.2 * smooth(14, 62, t), 0] : [0, 0, 0]; },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'lift') {
        const up = PLAT * smooth(12, 58, t), a = t < 12 ? 0.3 * smooth(6, 12, t) : 0.3 + 1.7 * smooth(12, 60, t) + smooth(96, 116, t), h = Math.max(0.3, up);
        const T = mkPath([[0, 0, 0], [0.12, h * 0.4, 0.06], [-0.05, h * 0.75, -0.05], [0, h - 0.05, 0]]), r = 0.26 + 0.24 * smooth(12, 60, t);
        if (t > 8) stem(c, T, T.len, { r, tip: 0.62, fat: 1.2, bark: BARKED(a), sides: 8, step: 0.35, seed: 3, leaves: 0.9, leaf: 0.32 });
        for (let i = 0; i < 6; i++) { const q = i / 6 * TAU + 0.3, L = 0.5 + 1.0 * smooth(12, 60, t), R = mkPath([[0, r * 1.6, 0], [Math.cos(q) * r * 1.2, r * 0.7, Math.sin(q) * r * 1.2], [Math.cos(q + 0.4) * L, 0.05, Math.sin(q + 0.4) * L], [Math.cos(q + 0.6) * L * 1.3, -0.08, Math.sin(q + 0.6) * L * 1.3]]); if (t > 10) stem(c, R, R.len, { r: r * 0.42, tip: 0.3, bark: BARKED(a), step: 0.2, fat: 0.3, seed: i }); }
        // the crown opens like a hand under their feet
        for (let i = 0; i < 9; i++) { const q = i / 9 * TAU, W = 0.5 + 1.75 * smooth(20 + i, 66 + i, t), p0 = [0, h - 0.5, 0], e = [Math.cos(q) * W, h - 0.28 + 0.2 * (i % 2), Math.sin(q) * W], B = mkPath([p0, [Math.cos(q) * W * 0.5, h - 0.3, Math.sin(q) * W * 0.5], e]); if (t > 14) { stem(c, B, B.len, { r: r * 0.4, tip: 0.4, bark: BARKED(a), seed: i, step: 0.2 }); clump(c, e, 0.85, smooth(26 + i, 60 + i, t), i * 3 + 1, { bloom: RIPE(a), n: 16 }); } }
        const P = [-0.45, up, 0.1], F = [0.5, up, -0.15], wob = smooth(12, 16, t) * (1 - smooth(58, 72, t));
        hero(c, P, 0.1, mixPose(acts(t, [[0, STAND], [8, KNEEL], [13, KNEEL], [22, STAND]]), { raiseR: 0.5, raiseL: 0.5, spreadR: 0.7, spreadL: 0.7, legR: 0.25, legL: -0.25, lean: 0.12, headPitch: -0.2 + 0.0 * t }, wob), { rings: 6 - 2 * smooth(12, 58, t) });
        friendAt(c, F, 0.3, mixPose({ ...STAND, raiseR: 1.2, raiseL: 1.2 }, { raiseR: 0.7 + 0.1 * Math.sin(t * 0.5), raiseL: 0.6, spreadR: 1.0, spreadL: 1.0, legR: 0.3, legL: -0.3, lean: 0.2, headPitch: 0.3 }, wob));
        [[0.1, 7], [2.2, 6.5], [3.9, 7.5], [5.2, 6]].forEach(([q, r0], i) => { const d = [Math.cos(q), 0, Math.sin(q)], t1 = 34 + i * 6, at = lerp(mul(d, r0), mul(d, 1.35), clamp(t / t1, 0, 1)); foe(c, at, yawTo(at, [0, 0, 0]), t, { walk: t < t1 ? 0.6 : 0, seed: i, pose: t > t1 ? { headPitch: -0.6, raiseR: 2.7 + 0.2 * Math.sin(t * 0.5 + i), raiseL: 2.6 + 0.2 * Math.cos(t * 0.45 + i) } : {} }); });
        soil(c, [0, 0, 0], 8, t, 14); puff(c, [0, up, 0], 104, t, { n: 16, out: 2.4, life: 60 });
        return;
      }
      if (v === 'hollow') {
        const F = [0.9, 0, 0], W = [-2.6, 0, 0.7], g = smooth(14, 26, t), k = smooth(22, 32, t) * (1 - smooth(106, 118, t)), out = smooth(108, 128, t), die = smooth(120, 146, t);
        friendAt(c, [mixN(F[0], -0.7, out), 0, 0.35 * out], Math.PI, mixPose({ raiseR: 1.5, raiseL: 2.1, spreadR: -0.3, spreadL: -0.2, lean: 0.3, legR: 0.4, legL: -0.4, headPitch: 0.4, low: 0.07 }, { ...STAND, legR: 0.35 * Math.sin(t * 0.5) * (t < 128 ? 1 : 0) }, smooth(40, 70, t)));
        for (let i = 0; i < 9; i++) promise(c, [F[0] + Math.cos(i / 9 * TAU + 0.2) * 0.72, 0, Math.sin(i / 9 * TAU + 0.2) * 0.72], 8, 17, t, i, 1.1);
        if (die < 1) staves(c, F, g * (1 - 0.8 * die), k, { r: 0.74, fat: 0.25, h: 2.55, bark: smooth(18, 34, t), bloom: smooth(88, 100, t) * (1 - die), dead: die });
        [[2.55, 0, Math.PI], [1.2, 1.65, 0], [1.6, -1.6, 0]].forEach(([x, z], i) => { const at0 = [x + (i ? 1.6 : 4), 0, z * 2.6], at = walkTo(at0, [x, 0, z], 0, 22 + i * 3, t), fl = t > 128; foe(c, at, yawTo([x, 0, z], F), t, { walk: t < 22 + i * 3, seed: i, swings: [36 + i * 5, 58 + i * 6, 84 + i * 5], hits: [[126 + i * 2, 1.6, false]], dir: norm(sub([x, 0, z], F)) }); });
        [36, 41, 46, 58, 64, 70, 84, 89, 94].forEach((q, i) => { const p = [[1.65, 1.25, 0], [1.0, 1.3, 0.75], [1.2, 1.2, -0.75]][i % 3]; K.chips(c, p, norm(sub(p, [F[0], 1.2, 0])), q, t, BARK_L, 6, i, 12, 0.13); });
        ringOfThorns(c, F, 124, t, 2.4); puff(c, add(F, [0, 1.4, 0]), 124, t, { n: 20, out: 1.6 });
        hero(c, W, -0.15, acts(t, [[0, STAND], [5, { ...REACH, raiseR: 1.1, lean: 0.3 }], [16, { ...REACH, raiseR: 1.45, lean: 0.3 }], [26, { ...STAND, raiseR: 1.5, spreadR: -0.1, lean: 0.1 }], [44, STAND], [112, STAND], [118, PICK0], [124, PICK1], [142, STAND]]), { rings: 6 });
        return;
      }
      const T = [1.7, 0, 0], W = [-3.6, 0, 0.5], tp = 130, a = t < 12 ? 0 : t < 44 ? 0.05 + smooth(12, 40, t) : t < 86 ? 1.05 + 0.95 * smooth(44, 86, t) : 2 + smooth(92, 104, t), wt = smooth(tp + 8, tp + 34, t), H = 4.7;
      promise(c, T, 9, 16, t, 1, 2);
      tree(c, T, a, { h: H, r: 0.46, crown: 2.5, boughs: 7, seed: 2, bloom: RIPE(a) * (1 - smooth(tp, tp + 4, t)), keep: 1 - 0.75 * wt, dead: wt });
      if (t > 96) crop(c, [T[0] + 0.2, H + 0.2, 0], [[3.1, 0, 0.6], [2.6, 0, -1.3], [0.7, 0, 1.5]], tp + 1, t, 40, 2.6);
      soil(c, T, 12, t, 8);
      [[7.5, 1.2, 3.1, 0.6, 64], [8, -2.5, 2.6, -1.3, 78], [7, 3.4, 0.7, 1.5, 96]].forEach(([x0, z0, x1, z1, t1], i) => foe(c, walkTo([x0, 0, z0], [x1, 0, z1], 10, t1, t), i === 2 ? yawTo([x1, 0, z1], W) : yawTo([x1, 0, z1], T), t, { walk: t < t1, seed: i * 2, swings: i < 2 ? [t1 + 10, t1 + 32] : [], pose: t > 112 && t < tp ? { headPitch: -0.7 * smooth(112, 118, t) } : {}, hits: [[tp + 9 + i, 0.7, true]], dir: norm([x1 - T[0], 0, z1]), over: 9, lift: 0.15, turns: 1.55 }));
      [[74, 1.4], [96, 1.6]].forEach(([q, y], i) => K.chips(c, [T[0] + 0.45, y, 0.2], [1, 0.3, 0.2], q, t, BARK_L, 6, i, 12, 0.12));
      puff(c, [T[0], H, 0], tp + 1, t, { n: 40, out: 3.0, life: 34, seed: 5 });
      const f = [-1.5, 0, -0.9], well = smooth(104, 130, t); friendAt(c, walkTo([-3.2, 0, -2.2], f, 58, 76, t), 0.5, { ...mixPose({ raiseR: 0.5, raiseL: 0.9, spreadL: -0.4, lean: 0.4, headPitch: 0.3 }, STAND, well), ...(t > 58 && t < 76 ? { legR: 0.5 * Math.sin(t * 0.7), legL: -0.5 * Math.sin(t * 0.7) } : {}) }); mend(c, [[0.6, 3.9, -0.6], [0.3, 4.3, 0.4]], chest(f), 100, 128, t);
      hero(c, W, -0.05, acts(t, [[0, STAND], [4, SOW0], [9, SOW1], [22, STAND], [118, STAND], [125, PICK0], [128, PICK0], [132, PICK1], [146, PICK1], [158, STAND]]), { rings: 6 });
    },
  });

  // ---------------------------------------------------------------- the body, and what it does
  scene({
    id: 'bark', name: 'Rings of bark', kind: 'The gauge, and the body as you level', length: 150, night: false,
    cam: { target: [0.25, 1.12, 0], yaw: LOOK + 0.62, pitch: 0.12, dist: 4.1 },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'Bark grows up your arms in rings, from the wrists. Waiting for a plant costs nothing. Hurrying one costs a ring, and you watch it go: off your arm, down your fingers, into the seed. Pick something ripe and a ring comes home. There are four at Level 1 and ten at Level 30. By then you have leaves that turn to the sun, flowers in your footprints, and a crown of boughs that blossoms when something of yours is ready.',
    beats: [[4, 'It grows up your arms, a ring at a time'], [48, 'You feed a seed: one ring for bark'], [62, 'One more for blossom'], [84, 'It goes'], [98, 'You pick the sapling beside you'], [106, 'And a ring comes home']],
    build: ['One ring is one plate round the sleeve, on the arm\'s own transform, so it never slides when the arm bends', 'A spent ring breaks into four chips that run down the arm into the hand', 'The same rings, drawn as a cut trunk, are the gauge at the top left'],
    draw(c, t) {
      const lv = +this.opt.lv, max = { 1: 4, 10: 6, 20: 8, 30: 10 }[lv], P = [0, 0, 0];
      const n = t < 46 ? max * clamp((t - 4) / 34, 0, 1) : max - smooth(48, 54, t) - smooth(62, 68, t) + smooth(110, 116, t);
      const pose = acts(t, [[0, STAND], [8, { ...STAND, raiseR: 0.9, raiseL: 0.9, spreadR: 0.35, spreadL: 0.35, headPitch: 0.3 }], [38, { ...STAND, raiseR: 0.95, raiseL: 0.95, spreadR: 0.35, spreadL: 0.35, headPitch: 0.3 }], [48, { ...STAND, raiseR: 1.4, raiseL: 0.7, spreadR: 0.0, spreadL: 0.1, headPitch: 0.3, lean: 0.06 }], [78, { ...STAND, raiseR: 1.45, raiseL: 0.7, spreadR: 0.0, spreadL: 0.1, headPitch: 0.2, lean: 0.06 }], [82, { ...STAND, raiseR: -0.3, lean: 0.1, legR: 0.3, legL: -0.3 }], [86, { ...STAND, raiseR: 1.6, lean: 0.25, legR: 0.4, legL: -0.4 }], [94, STAND], [100, { ...PICK0, raiseR: 0.9, lean: 0.3, spreadR: 0.7 }], [104, { ...PICK1, raiseL: 0.4 }], [118, { ...PICK1, raiseL: 0.4, raiseR: 1.4 }], [134, STAND]]);
      const yaw = -0.15 + 0.22 * Math.sin(t * 0.03), S = [0.15, 0, 1.15], tp = 103, picked = smooth(tp, tp + 10, t), aS = 2.9;
      if (lv >= 1) meadow(c, P, 0.3, lv >= 20 ? 1.3 : 0.8, d => smooth(4 + d * 18, 26 + d * 18, t) * 0.8, 3 + lv, lv >= 20 ? 12 : 9);
      hero(c, P, yaw, pose, { rings: n, lv, bloom: smooth(66, 74, t) * (1 - smooth(tp, tp + 8, t)) });
      // the seed in the palm, fed twice
      const hand = onArm(P, yaw, pose, 1, 13.0, 1.2, 0), a = Math.min(3, 0.4 * smooth(40, 46, t) + 0.9 * easeOut(clamp((t - 52) / 6, 0, 1)) + 1.7 * easeOut(clamp((t - 66) / 7, 0, 1)));
      if (t > 40 && t < 84) burr(c, hand, [0.1, 1, 0.1], a, { s: 0.95, creep: false }); else if (t < 100 && t >= 84) burr(c, arc(hand, [9, 0.6, -0.4], 84, 98, t, 0.8), [0.5, 0.8, 0], 3, { s: 0.95, creep: false });
      const flow = (t0, from, to, sd) => { if (c.solid() && t > t0 && t < t0 + 9) for (let i = 0; i < 7; i++) { const k = clamp((t - t0 - i * 0.55) / 5, 0, 1), p = lerp(onArm(P, yaw, pose, sd, mixN(from, to, k), Math.cos(i * 1.7) * 2.7, Math.sin(i * 1.7) * 2.7), to > 12 ? hand : onArm(P, yaw, pose, sd, to), k * k); c.box(p, 0.03, 0.03, 0.03, i, i, 0, own(c, BARK_L), 1 - smooth(0.92, 1, k)); } };
      flow(48, 8.6 - (max / 2 - 1) * 1.95, 13, 1); flow(62, 8.6 - (max / 2 - 1) * 1.95, 13, 1);
      // the sapling beside it, picked
      const Q = mkPath([S, add(S, [0.05, 0.45, 0]), add(S, [-0.06, 0.9, 0.04]), add(S, [0.02, 1.25, 0])]), dn = p => [p[0] + 0.5 * picked, p[1] * (1 - 0.92 * easeIn(picked)), p[2]];
      if (picked < 1) stem(c, moved(Q, dn), Q.len, { r: 0.05, tip: 0.4, leaves: 0.14, leaf: 0.3, seed: 4, step: 0.12, dead: picked, blooms: [[0.45, 1 - picked, 0.17], [0.65, 1 - picked, 0.19], [0.82, 1 - picked, 0.17], [1, 1 - picked, 0.21]] });
      puff(c, add(S, [0, 1.0, 0]), tp, t, { n: 20, out: 0.9, r: 0.06 });
      if (c.solid() && t > tp && t < 114) for (let i = 0; i < 8; i++) { const k = clamp((t - tp - i * 0.5) / 8, 0, 1), p = add(lerp(add(S, [0, 0.9, 0]), onArm(P, yaw, pose, 1, 8.6 - (max / 2 - 1) * 1.95), smooth(0, 1, k)), [0.2 * Math.sin(k * 6 + i), 0.35 * Math.sin(Math.PI * k), 0.15 * Math.cos(k * 6 + i)]); if (k < 1) petal(c, p, 0.055, t * 0.3 + i); }
    },
  });

  scene({
    id: 'wild', name: 'Gone Wild', kind: 'The overcharge', length: 196, night: true,
    cam: { target: [0.4, 1.6, 0], yaw: LOOK + 0.46, pitch: 0.2, dist: 8.8 },
    options: [{ key: 'v', label: 'The end', start: 0, values: [['pick', 'Pick yourself'], ['late', 'Too long']] }],
    about: 'Three buds open on your shoulders, one for each ripe plant you picked. Then you\'re in full leaf. For eight seconds everything you plant comes up ripe. But you\'re planted too, and the rule goes for you: the bark is climbing. Press Spring and you pick yourself. The longer you left it, the harder it goes.',
    aboutFor(o) { return o.v === 'late' ? 'You could always wait one second more. At eight seconds the wood shuts over your face and you\'re a tree. For six seconds you can\'t move, and they can hack at you. You\'re a tree in blossom, though, and everyone on your side who stands near you mends the whole time.' : this.about; },
    beats: [[0, 'Three buds'], [16, 'And you\'re in full leaf'], [30, 'Everything comes up ripe'], [58, 'Your feet have rooted. The bark is at your knees'], [104, 'At your chest'], [122, 'You pick yourself'], [128, 'All of it, at once']],
    beatsBy: { late: [[0, 'Three buds'], [16, 'And you\'re in full leaf'], [30, 'Everything comes up ripe'], [58, 'Your feet have rooted. The bark is at your knees'], [104, 'At your chest. One more second'], [116, 'Too long'], [132, 'You\'re a tree'], [150, 'In blossom, and your friends know what to do with that'], [178, 'It splits, and lets you out']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The bark on the body is the timer: no bar anywhere', 'The body slows by the same number the bark is drawn from', 'When it goes, every plate is thrown out along the way it was facing'],
    draw(c, t) {
      const late = this.opt.v === 'late', P = [-1.4, 0, 0], tb = 126, tc = 118, buds = 3 * smooth(-4, 10, t), out = late ? smooth(174, 186, t) : 0;
      const wildK = smooth(15, 28, t) * (1 - smooth(late ? tc : tb, (late ? tc : tb) + 8, t)), bk = late ? smooth(40, tc + 6, t) : 0.86 * smooth(40, tb, t) * (t < tb ? 1 : 0), shut = late ? smooth(tc, tc + 12, t) : 0;
      const slow = 1 - 0.8 * smooth(30, 116, t);
      const pose = late ? acts(t, [[0, STAND], [10, { ...STAND, headPitch: 0.3, raiseR: 0.5, raiseL: 0.5 }], [18, SPREAD], [28, SPREAD], [34, SOW0], [39, SOW1], [50, STAND], [62, { ...STAND, raiseR: 1.5, lean: 0.12 }], [76, STAND], [88, { ...STAND, raiseR: 1.4, raiseL: 0.4 }], [104, { ...STAND, headPitch: 0.5, raiseR: 0.4, raiseL: 0.4 }], [116, { raiseR: 2.4, raiseL: 2.4, spreadR: 0.6, spreadL: 0.6, headPitch: -0.5, lean: -0.08 }], [176, { raiseR: 2.4, raiseL: 2.4, spreadR: 0.6, spreadL: 0.6, headPitch: -0.5 }], [190, { ...STAND, lean: 0.25, headPitch: 0.3, raiseR: 0.3, raiseL: 0.3 }]])
        : acts(t, [[0, STAND], [10, { ...STAND, headPitch: 0.3, raiseR: 0.5, raiseL: 0.5 }], [18, SPREAD], [28, SPREAD], [34, SOW0], [39, SOW1], [50, STAND], [62, { ...STAND, raiseR: 1.5, lean: 0.12 }], [76, STAND], [88, { ...STAND, raiseR: 1.4, raiseL: 0.4 }], [108, { ...STAND, headPitch: 0.4, raiseR: 0.4, raiseL: 0.4 }], [121, { ...PICK0, lean: 0.35 }], [124, { ...PICK0, lean: 0.4 }], [128, { ...PICK1, raiseR: 2.4, raiseL: 2.4, spreadR: 0.9, spreadL: 0.9 }], [146, PICK1], [164, STAND]]);
      const body = [P[0] + 1.1 * out, 0, 0.7 * out], after = late ? 0 : smooth(tb + 14, tb + 50, t);
      if (!late || shut < 0.9 || out > 0.05) { hero(c, body, 0, pose, { rings: late && t > tc ? 0 : t > tb && !late ? 0 + 3 * after : 6, buds: buds * (wildK > 0.5 || t < 28 ? 1 : 0) }); if (t < (late ? tc + 12 : tb)) plates(c, body, 0, pose, bk); boughs(c, body, 0, pose, wildK, 1, smooth(28, 110, t)); }
      // roots at the feet
      const rt = smooth(44, 110, t) * (late ? 1 - out : 1 - smooth(tb, tb + 10, t));
      if (rt > 0) for (let i = 0; i < 7; i++) { const q = i / 7 * TAU, L = (0.55 + 0.8 * rt), R = mkPath([[P[0], 0.3 * rt, 0], [P[0] + Math.cos(q) * 0.25, 0.16, Math.sin(q) * 0.25], [P[0] + Math.cos(q + 0.3) * L * 0.7, 0.06, Math.sin(q + 0.3) * L * 0.7], [P[0] + Math.cos(q + 0.6) * L, -0.08, Math.sin(q + 0.6) * L]]); stem(c, R, R.len * rt, { r: 0.085, tip: 0.3, step: 0.13, fat: 0.4, seed: i }); }
      // what comes up ripe: a hedge, a vine, a burr
      const endAt = late ? 150 : tb + 1, dead = smooth(endAt, endAt + 14, t), H = WILDH;
      const quick = t0 => t < t0 ? 0 : Math.min(3, 3 * easeOut(clamp((t - t0) / 9, 0, 1)));
      if (dead < 1) hedge(c, H, { age: q => quick(40 + Math.abs(q.s - 2.5)), dead });
      [[3.6, 0.1, 60], [3.4, 1.7, 72], [3.5, -1.6, 66]].forEach(([x, z, t1], i) => foe(c, walkTo([8, 0, z * 1.6], [x - 0.7, 0, z], 0, t1, t), Math.PI, t, { walk: t < t1, seed: i, swings: late ? [t1 + 20, t1 + 44, 150 + i * 5, 166 + i * 4] : [t1 + 20, t1 + 44], hits: late ? [[177 + i, 1.8, false]] : [[tb + 2 + i, 4.6, true]], dir: norm([1, 0, z * 0.25]), lift: 1.8, turns: 2.5, over: 20 }));
      const A = foe(c, [t < 70 ? mixN(8, 4.6, clamp(t / 70, 0, 1)) : 4.6, late ? 0 : 0, -3.0], Math.PI, t, { walk: t < 68, seed: 5, hits: [[76, 5, true]], dir: norm([0.6, 0, -1]), lift: 2.6, over: 24, turns: 2.5 });
      const R = [-0.6, 0, -1.0]; if (t > 62 && t < 92) { leash(c, R, t < 78 ? lerp(add(R, [0.3, 0.4, 0]), handOf(A.p, A.yaw, A.pose, 1), smooth(62, 68, t)) : lerp([5, 1, -3.2], add(R, [1.4, 0.1, -0.5]), smooth(78, 84, t)), 1, 0.4 * smooth(68, 74, t) * (1 - smooth(76, 78, t)), quick(62), { dead: smooth(80, 92, t), seed: 5 }); puff(c, [2, 1.2, -2], 76, t, { n: 16, out: 1.6 }); }
      if (!late) {
        if (t >= tb && c.solid()) for (let i = 0; i < 26; i++) { const e = t - tb, a = i * 2.4, d = norm([Math.cos(a), 0.25 + 0.5 * hash(i, 2), Math.sin(a)]), k = 5.5 * (1 - Math.exp(-e * 0.16)), p = add([P[0], 0.4 + 1.2 * hash(i, 3), 0], mul(d, k)); p[1] = Math.max(0.05, p[1] - 0.012 * e * e); if (e < 40) c.box(p, 0.15 * (1 - smooth(30, 40, e)), 0.035, 0.1, a + e * 0.3 * (p[1] > 0.06 ? 1 : 0), e * 0.25, a, own(c, i % 2 ? BARK : BARK_D), 1); }
        ringOfThorns(c, P, tb, t, 4.5, 44, 0.3); volley(c, H, [1, 0, 0], tb + 1, t, { n: 40 }); puff(c, [P[0], 1.4, 0], tb, t, { n: 60, out: 4.4, life: 60, r: 0.1, up: 1.4 }); for (let i = 0; i < 4; i++) puff(c, H.canes[i * 2].P.at(2.5), tb + 1, t, { seed: i, n: 9, out: 1.4 });
        if (c.glow()) c.glowAt([P[0], 1.2, 0], 2.4, PINK, 0.4 * Math.max(0, 1 - Math.abs(t - tb - 1) / 7) * (t > tb - 3 ? 1 : 0));
      } else if (shut > 0) {
        const wood = smooth(tc, tc + 14, t), split = smooth(172, 182, t), die = smooth(178, 194, t);
        staves(c, P, wood * (1 - 0.75 * die), 1 - 0.95 * split, { n: 10, r: 0.6, fat: 0.24, h: 2.5, dead: die, seed: 3 });
        if (split < 1) { const N = [P[0], 2.15, 0]; for (let i = 0; i < 7; i++) { const q = i * 2.4, L = 1.3 + 0.35 * (i % 3), e = add(N, [Math.cos(q) * L, 0.7 + 0.32 * i * 0.5, Math.sin(q) * L]), B = mkPath([add(N, [0, -0.25, 0]), add(N, [Math.cos(q) * L * 0.4, 0.5, Math.sin(q) * L * 0.4]), e]), k = smooth(tc + 6 + i, tc + 22 + i, t); stem(c, B, B.len * k * (1 - split), { r: 0.13, tip: 0.35, fat: 0.6, seed: i, step: 0.2 }); clump(c, B.at(B.len * k), 0.95, smooth(tc + 12 + i, tc + 28 + i, t), i * 3 + 2, { bloom: smooth(tc + 20, tc + 32, t), keep: 1 - split, n: 18 }); } }
        if (t > 172) { puff(c, [P[0], 2.6, 0], 174, t, { n: 46, out: 2.8, life: 40 }); ringOfThorns(c, P, 176, t, 2.6, 24, 0.3); }
        [[-2.8, 0, 1.3], [-3.3, 0, -0.9]].forEach((f, i) => { const well = smooth(140, 174, t), t0 = 116 + i * 6; friendAt(c, walkTo([-7, 0, f[2] * 1.6], f, t0 - 6, t0 + 20, t), 0.2 - 0.3 * i, { ...mixPose({ raiseR: 0.6, raiseL: 1.0, spreadL: -0.4, lean: 0.45, headPitch: 0.3, legR: 0.2, legL: -0.2 }, STAND, well), ...(t > t0 - 6 && t < t0 + 20 ? { legR: 0.6 * Math.sin(t * 0.7 + i), legL: -0.6 * Math.sin(t * 0.7 + i) } : {}) }); mend(c, [[-2.4, 2.9, 0.6], [-1.6, 3.2, -0.6]], chest(f), 140, 172, t, i); });
      }
      if (t > 14 && t < 60) puff(c, [P[0], 2.0, 0], 17, t, { n: 22, out: 1.5 });
    },
  });
  const WILDH = mkHedge(mkPath([[1.95, 0, -2.4], [1.7, 0, 0], [1.95, 0, 2.4]]), { seed: 14, per: 2.2 });

  // ---------------------------------------------------------------- fighting, and getting about
  /** A green cane that whips out of a hand: from h along d, L long, bent by w (blocks, along sd) at its middle. */
  function cane(c, h, d, sd, L, w, k) {
    if (k <= 0) return;
    const P = mkPath([h, add(add(h, mul(d, L * 0.33)), mul(sd, w * 0.55)), add(add(h, mul(d, L * 0.68)), mul(sd, w * 0.85)), add(h, mul(d, L))]);
    stem(c, P, P.len * k, { r: 0.085, tip: 0.22, fat: 0.5, bark: 0.25, leaves: 0.3, unfold: 0.4, leaf: 0.3, thorns: 0.36, thorn: 0.13, step: 0.13, seed: 3 });
  }
  scene({
    id: 'willow', name: 'Willow style', kind: 'The fighting style', length: 118, night: false,
    cam: { target: [0.35, 1.1, 0], yaw: LOOK + 0.3, pitch: 0.16, dist: 5.0 },
    options: [{ key: 'v', label: 'Move', start: 0, values: [['strikes', 'Three strikes'], ['sway', 'Sway and Snap Back']] }],
    about: 'It bends, and comes back. Your feet stay where they are and everything above them whips. A green cane comes out of your sleeve, backhand. Back again the other way, lower. Then both hands go down and up, and a root heaves out of the ground and takes them off their feet, with a burr on them to remember you by.',
    aboutFor(o) { return o.v === 'sway' ? 'You don\'t step back from a blow. You go over like a branch, flat to the ground, and it passes above you. Then you come up further along than you went down, and the bend is still in your back. The next blow comes out of that, twice as hard. A burr\'s growing where your hand touched the grass.' : this.about; },
    beats: [[6, 'The arm goes across the chest'], [13, 'Backhand, from the hip'], [30, 'And back the other way, lower'], [48, 'Both hands down'], [56, 'And up: a root comes with them'], [70, 'It lands with a burr on it']],
    beatsBy: { sway: [[10, 'It\'s going for your head'], [20, 'You go over like a branch. Your feet haven\'t moved'], [27, 'A hand brushes the grass'], [36, 'Up, four blocks along'], [48, 'The bend\'s still in your back'], [54, 'Snap Back'], [76, 'And there\'s a burr where your hand was']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['On the shared fighting engine: same input, evasion window and counter as every style, plus this art and these poses', 'The bend waits one beat at the bottom and comes back faster than it went', 'The cane is drawn from the wrist, one bent path a tick, so its tip always arrives last'],
    draw(c, t) {
      if (this.opt.v === 'sway') {
        const X = 3.0 * smooth(33, 42, t), P = [-0.55 - X * 0.0 + X * 0.9, 0, 1.0 * Math.sin(Math.PI * smooth(33, 43, t))], tb = 55, turn = Math.PI * smooth(38, 45, t);
        const B0 = { raiseR: 2.55, raiseL: 2.0, spreadR: 0.35, spreadL: 0.5, lean: -1.42, legR: 0.2, legL: -0.22, headPitch: -0.25, low: 0.05 };
        const pose = acts(t, [[0, STAND], [12, { ...STAND, lean: 0.06, legR: 0.2, legL: -0.22 }], [20, B0], [31, { ...B0, lean: -1.5 }], [36, { ...STAND, lean: -0.25, raiseR: 0.6, raiseL: 0.6, spreadR: 0.8, spreadL: 0.8, legR: 0.6, legL: -0.6 }], [43, { raiseR: -0.6, raiseL: 0.9, spreadR: 0.5, spreadL: 0.2, lean: -0.42, legR: -0.3, legL: 0.35 }], [51, { raiseR: -0.9, raiseL: 1.0, spreadR: 0.5, spreadL: 0.2, lean: -0.5, legR: -0.35, legL: 0.4 }], [55, { raiseR: 1.6, raiseL: -0.5, spreadR: -0.2, spreadL: 0.3, lean: 0.5, legR: 0.5, legL: -0.5, headPitch: -0.3, low: 0.06 }], [64, { raiseR: 1.3, raiseL: -0.4, spreadR: -0.4, lean: 0.4, legR: 0.45, legL: -0.45, low: 0.05 }], [80, STAND]]);
        const E = foe(c, [1.0 - 0.0 * t, 0, 0], Math.PI, t, { walk: t < 8, pose: t < tb ? { raiseR: mixN(mixN(1.45, 2.7, smooth(8, 16, t)), 0.9, smooth(18, 22, t)), raiseL: 0.5, spreadR: -0.5 * smooth(18, 22, t), lean: 0.42 * smooth(18, 23, t) - 0.12 * smooth(8, 16, t) * (1 - smooth(18, 22, t)), legR: 0.35 * smooth(16, 22, t), legL: -0.35 * smooth(16, 22, t) } : {}, hits: [[tb, 4.4, true]], dir: [-1, 0, 0], lift: 1.6, turns: 1.6, over: 18 });
        // where the blow went: a line of air over the bent body
        const G = [-1.3, 0, 0.45]; if (t > 27) burr(c, G, UP, Math.min(3, 0.15 + aged(t, 28, 2.6)), { s: 1.25 }); promise(c, G, 26, 30, t);
        hero(c, P, turn, pose, { rings: 6 });
        if (t > 44 && t < 74) { const h = handOf(P, turn, pose, 1), k = smooth(45, 50, t) * (1 - smooth(66, 74, t)), a = t < tb - 3 ? 0 : smooth(tb - 3, tb + 3, t), d = norm([mixN(1.0, -1, a), mixN(0.7, 0.05, a) + 0.7 * Math.sin(a * Math.PI), 0.3]); cane(c, h, d, [0, 1, 0.4], 2.4, mixN(0.5, -0.7, a) * (1 - smooth(tb + 1, tb + 6, t)), k); }
        K.chips(c, [1.1, 1.2, 0], [-1, 0.4, 0], tb, t, LEAF_L, 14, 5, 14, 0.2);
        puff(c, [1.2, 1.2, 0], tb, t, { n: 10, out: 0.9, col: LEAF });
        return;
      }
      const P = [-0.75, 0, 0], h1 = 15, h2 = 32, h3 = 58;
      const pose = acts(t, [[0, STAND], [8, { raiseR: 1.35, raiseL: 0.4, spreadR: -0.95, spreadL: 0.3, lean: 0.08, legR: 0.25, legL: -0.3 }], [11, { raiseR: 1.4, raiseL: 0.4, spreadR: -1.05, spreadL: 0.3, lean: 0.05, legR: 0.25, legL: -0.3 }], [16, { raiseR: 1.5, raiseL: -0.4, spreadR: 0.75, spreadL: 0.4, lean: 0.2, legR: 0.4, legL: -0.4, low: 0.04 }], [24, { raiseR: 1.2, raiseL: -0.3, spreadR: 1.25, spreadL: 0.4, lean: 0.12, legR: 0.4, legL: -0.4, low: 0.04 }], [28, { raiseR: 1.1, raiseL: -0.3, spreadR: 1.3, spreadL: 0.4, lean: 0.16, legR: 0.4, legL: -0.4, low: 0.05 }], [33, { raiseR: 1.1, raiseL: 0.2, spreadR: -0.7, spreadL: 0.3, lean: 0.34, legR: 0.45, legL: -0.45, low: 0.07 }], [44, { raiseR: 0.8, raiseL: 0.6, spreadR: -0.3, spreadL: 0, lean: 0.4, legR: 0.4, legL: -0.4, low: 0.06 }], [52, { ...KNEEL, lean: 0.95, raiseR: 1.0, raiseL: 1.0 }], [59, { raiseR: 2.5, raiseL: 2.5, spreadR: 0.25, spreadL: 0.25, lean: -0.25, legR: 0.3, legL: -0.3, headPitch: -0.3 }], [74, { raiseR: 2.2, raiseL: 2.2, spreadR: 0.3, spreadL: 0.3, lean: -0.15, legR: 0.2, legL: -0.2 }], [92, STAND]]);
      const E = foe(c, [1.15, 0, 0], Math.PI, t, { hits: [[h1, 0.25, false], [h2, 0.25, false], [h3, 2.3, true]], dir: [1, 0, 0], lift: 1.9, turns: 1.55, over: 20, pose: { roll: t < h3 ? 0.28 * fade(t - h1, 10, 1, 7) - 0.28 * fade(t - h2, 10, 1, 7) : 0 } });
      const yaw = 0.5 * smooth(4, 10, t) - 1.0 * smooth(11, 17, t) + 0.95 * smooth(28, 34, t) - 0.45 * smooth(44, 52, t);
      hero(c, P, -yaw * 0.55, pose, { rings: 6 });
      // the cane, sweeping one way and then the other
      const sw = (t0, dirn) => { const a = smooth(t0 - 4, t0 + 5, t), k = smooth(t0 - 7, t0 - 3, t) * (1 - smooth(t0 + 6, t0 + 11, t)); if (k <= 0) return; const h = handOf(P, -yaw * 0.55, pose, 1), ang = dirn * mixN(-1.5, 1.35, a), d = norm([Math.cos(ang), t0 === h1 ? 0.05 : -0.18, Math.sin(ang)]), sd = [-Math.sin(ang), 0.15, Math.cos(ang)]; cane(c, h, d, sd, 2.3, -dirn * 0.75 * Math.sin(Math.PI * a), k); };
      sw(h1, 1); sw(h2, -1);
      [[h1, 1.35], [h2, 0.95]].forEach(([q, y], i) => { K.chips(c, [0.95, y, 0], norm([0.3, 0.4, i ? -1 : 1]), q, t, LEAF_L, 8, i, 12, 0.12); puff(c, [0.95, y, 0], q, t, { n: 7, out: 0.7, col: LEAF, seed: i }); });
      // the root that comes up with the hands
      const g = smooth(54, 60, t), dn = smooth(74, 96, t); if (g > 0 && dn < 1) for (let i = 0; i < 3; i++) { const z = (i - 1) * 0.35, R = mkPath([[0.35, -0.3, z * 0.4], [0.75, 0.35, z], [1.15 + 0.1 * i, 1.05 + 0.25 * (i === 1 ? 1 : 0), z * 1.2], [1.65, 1.55 + 0.4 * (i === 1 ? 1 : 0), z * 0.8], [2.05, 1.5, z * 0.3]]); stem(c, moved(R, p => [p[0], p[1] - 1.9 * easeIn(dn), p[2]]), R.len * g, { r: i === 1 ? 0.15 : 0.1, tip: 0.3, fat: 0.8, bark: 1, curl: 1 - 0.5 * g, roll: [0, 1, 0], step: 0.14, seed: i, leaves: 0.7, leaf: 0.24 }); }
      soil(c, [0.6, 0, 0], 55, t, 18, 4); soil(c, [1.0, 0, 0.2], 57, t, 12, 7);
      if (t > h3) burr(c, onBody(E.p, E.yaw, E.pose, [2.2 * PX, 18 * PX, 1 * PX]), bodyWay(E.yaw, E.pose, [1, 0.2, 0.3]), 0.4 + aged(t, h3, 2.2), { s: 1.3 });
    },
  });

  // how far down a dandelion has let them by tick t, 0 to 1
  const dandy = t => t < 12 ? 0.0012 * t * t : clamp(0.1728 + 0.0288 * 6 * (1 - Math.exp(-(t - 12) / 6)) + 0.00615 * (t - 12), 0, 1);
  // two cliffs with a river between them
  const GAPX = 5, CL = 3, CR = 5;
  const RUN = mkPath([[-7.4, CL, 0.4], [-6.4, CL + 0.55, 0.3], [-4.6, CL + 0.8, 0], [-2.0, CL + 1.0, -0.3], [1.0, CL + 1.1, -0.1], [3.4, CL + 1.3, 0.2], [4.55, CL + 2.0, 0.2], [5.2, CR + 0.7, 0.1], [6.8, CR + 0.55, 0], [8.4, CR + 0.05, -0.2]]);
  scene({
    id: 'runner', name: 'The Runner', kind: 'Getting around', length: 150, night: false,
    camFor(o) { return { bridge: { target: [-0.3, 3.2, 0], yaw: LOOK + 0.42, pitch: 0.24, dist: 12.5 }, dandelion: { target: [0, 1.4, 0], yaw: LOOK + 0.3, pitch: 0.06, dist: 7.6 } }[o.v] || { target: [0.4, 3.9, 0], yaw: LOOK + 0.38, pitch: 0.22, dist: 10.4 }; },
    options: [{ key: 'v', label: 'How', start: 0, values: [['ride', 'Ride it'], ['bridge', 'Living Bridge'], ['dandelion', 'Dandelion']] }],
    about: 'A strawberry sends out long stems that root again wherever they touch down. So do you. Double-tap Jump and one as thick as you are comes up under your feet and carries you along on its tip: across a river, up a cliff, twice as fast as you can run. It stays behind you for half a minute, and anyone can use it. Every way you\'ve gone is a way for everybody else.',
    aboutFor(o) { return { bridge: 'From Level 20 you can stay sneaking as you step off, and that one doesn\'t wither. It thickens. Roots come down and find the bottom, and a rail grows up each side. It\'s a bridge now, and it\'s the one thing of yours that stays until you pick it.', dandelion: 'Hold Jump as you fall, and a seed clock opens over your hand. You drift, and the wind has a say in it. Everyone on your side who\'s falling near you can do the same, and nobody lands on their head.' }[o.v] || this.about; },
    beats: [[4, 'It comes up under your feet'], [16, 'Out over the river'], [46, 'And up the other side'], [66, 'It roots again. You step off'], [78, 'And it\'s everyone\'s now']],
    beatsBy: { bridge: [[0, 'The way you came'], [10, 'It thickens'], [26, 'Roots come down and find the bottom'], [44, 'A rail, each side'], [70, 'It\'s a bridge'], [96, 'In blossom, and it stays']], dandelion: [[0, 'Falling'], [10, 'A seed clock opens over your hand'], [22, 'And the same for your friend'], [60, 'The wind has a say'], [118, 'Down']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['You ride the tip: the server moves you along the same path the stem is drawn on', 'It\'s always joined to the ground behind you, so it isn\'t flight, and cutting it drops you', 'A bridge that stays is real blocks, placed as each length thickens, and only where you may build'],
    stage(c, o) { if (o.v === 'dandelion') return; cliff(c, -12, -GAPX, -4, 4, CL); cliff(c, GAPX, 12, -4, 4, CR); c.solid(); for (let x = -GAPX; x < GAPX; x++) for (let z = -8; z < 8; z++) c.box([x + 0.5, 0.05, z + 0.5], 0.5, 0.06, 0.5, 0, 0, 0, mul(WATER, 0.9 + 0.25 * hash(x + 20, z + 9)), 1); },
    follow(t, o) { return o.v === 'ride' ? [mixN(-4.6, 4.2, smooth(6, 62, t)) * (1 - 0.35 * smooth(84, 130, t)), mixN(0, 1.6, smooth(36, 62, t)), 0] : o.v === 'dandelion' ? [0.8 + 1.4 * smooth(20, 120, t), 7.6 * (1 - dandy(t)), 0] : [0, 0, 0]; },
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'dandelion') {
        const y = 7.6 * (1 - dandy(t)), wind = 2.0 * smooth(16, 120, t), one = (kind, off, t0, sd) => {
          const yy = Math.max(0, y + off[1] * (1 - smooth(60, 120, t))), at = [off[0] + wind, yy, off[2]], k = smooth(t0, t0 + 10, t), sway = 0.14 * Math.sin(t * 0.09 + sd), land = smooth(116, 124, t), gone = smooth(122, 146, t);
          const fall = { raiseR: 2.4 + 0.3 * Math.sin(t * 0.9), raiseL: 2.2 - 0.3 * Math.sin(t * 0.8), spreadR: 0.6, spreadL: 0.8, legR: 0.4 * Math.sin(t * 0.7), legL: -0.4 * Math.sin(t * 0.7), lean: 0.3 };
          const pose = mixPose(mixPose(fall, { raiseR: Math.PI - 0.05, raiseL: 0.35, spreadR: 0, spreadL: 0.35, legR: 0.22 + 0.12 * Math.sin(t * 0.13 + sd), legL: -0.12 + 0.12 * Math.cos(t * 0.12 + sd), headPitch: -0.25, roll: sway }, k), STAND, land);
          const yaw = 0.35 - sd * 0.5; if (kind === 'hero') hero(c, at, yaw, pose, { rings: 6 }); else friendAt(c, at, yaw, pose); shade(c, [at[0], 0, at[2]], 0.6, 0.22 * smooth(5, 0, yy));
          // the clock: a stalk, a head, and a ball of parachutes
          const h = handOf(at, yaw, pose, 1), top = add(h, [sway * -1.6, 1.0 * k, 0]), R = 0.95 * easeOut(k);
          if (k > 0 && gone < 1) { if (land < 0.5) { const P = mkPath([h, add(lerp(h, top, 0.5), [0.05, 0, 0]), top]); stem(c, P, P.len, { r: 0.03, tip: 0.8, fat: 0.2, bark: 0, step: 0.2, sides: 4 }); }
            if (c.solid()) { if (land < 0.5) c.shard(add(top, [0, -0.09, 0]), add(top, [0, 0.11, 0]), 0.09, 6, 0, own(c, BARK_L), 1);
              for (let i = 0; i < 46; i++) { const yq = 1 - 1.72 * (i + 0.5) / 46, w = Math.sqrt(1 - yq * yq), a = i * 2.4 + t * 0.01, d = [Math.cos(a) * w, yq, Math.sin(a) * w], loose = smooth(0, 1, (gone * 1.8) - 0.8 * hash(i, sd)), drift = [2.6 * loose + 0.4 * Math.sin(i), 1.2 * loose + 0.5 * hash(i, 3) * loose, 1.3 * loose * (hash(i, 4) - 0.5)], b = add(add(top, mul(d, 0.08)), drift), e = add(add(top, mul(d, R)), drift);
                if (loose >= 1) continue; const s = 1 - loose; const M = basis(d); for (const u of [M[0], M[1]]) tri(c, add(b, mul(u, 0.006)), add(b, mul(u, -0.006)), e, own(c, [0.86, 0.84, 0.76]), d);
                for (let j = 0; j < 5; j++) { const q = j / 5 * TAU, f = add(e, add(mul(add(mul(M[0], Math.cos(q)), mul(M[1], Math.sin(q))), 0.17 * s), mul(d, 0.09 * s))), n = add(mul(M[0], -Math.sin(q)), mul(M[1], Math.cos(q))); tri(c, e, add(f, mul(n, 0.045 * s)), add(f, mul(n, -0.045 * s)), own(c, [0.93, 0.92, 0.87]), d); } } } }
        };
        one('hero', [-0.9, 0, 0.2], 8, 0); one('ally', [1.15, 1.1, -0.6], 20, 1);
        if (c.solid()) for (let i = 0; i < 16; i++) { const q = ((t * 0.05 + hash(i, 1) * 9) % 9) - 3.5; petal(c, [q + wind, y + 3.6 * hash(i, 2) - 0.4, 3 * (hash(i, 3) - 0.5)], 0.05, t * 0.1 + i, i % 2 ? [0.93, 0.92, 0.87] : PINK_L); }
        return;
      }
      const bridge = v === 'bridge', L = RUN.len, k = bridge ? 1 : smooth(4, 64, t), g = Math.max(0.05, L * k), th = bridge ? smooth(6, 60, t) : 0;
      stem(c, RUN, g, { r: 0.2 + 0.1 * th, tip: 0.75 + 0.25 * th, fat: 2.2, bark: bridge ? 1 : 1, curl: bridge ? 0 : 1 - smooth(0.94, 1, k), curlLen: 0.16, leaves: 0.62, leaf: 0.46, seed: 4, sides: 7, step: 0.3, blooms: bridge ? [] : null });
      // where it touches down it takes root
      for (const [s0, w] of [[0.15, 1], [0.60, 0.7], [L - 1.7, 1], [L - 0.2, 1]]) if (g > s0 + 0.5) for (let i = 0; i < 4; i++) { const p = RUN.at(s0), q = i * 1.6 + s0, gy = p[0] < -GAPX ? CL : p[0] > GAPX ? CR : 0, R = mkPath([p, add(p, [Math.cos(q) * 0.3, -0.1, Math.sin(q) * 0.3]), [p[0] + Math.cos(q) * 0.6, gy - 0.06, p[2] + Math.sin(q) * 0.6]]); if (s0 !== 0.60) stem(c, R, R.len * smooth(s0 + 0.5, s0 + 1.8, g), { r: 0.07 * w, tip: 0.4, step: 0.15, fat: 0.3, seed: i }); }
      if (bridge) {
        // two more stems lie down beside the first and make a deck; roots go down; rails come up
        for (const z of [-0.42, 0.42]) { const Q = moved(RUN, p => add(p, [0, -0.03, z])); stem(c, Q, L * smooth(4, 34, t), { r: 0.21, tip: 0.95, fat: 2, sides: 6, step: 0.35, seed: z > 0 ? 7 : 9, curl: 1 - smooth(28, 34, t) }); }
        for (let i = 0; i < 5; i++) { const s = 4.0 + i * 1.65, p = RUN.at(s), t0 = 20 + i * 4, R = mkPath([add(p, [0, -0.1, 0.35 * (i % 2 ? 1 : -1)]), [p[0] + 0.15, p[1] * 0.6, p[2] + 0.5 * (i % 2 ? 1 : -1)], [p[0] - 0.1, p[1] * 0.25, p[2] + 0.3 * (i % 2 ? 1 : -1)], [p[0], -0.2, p[2] + 0.45 * (i % 2 ? 1 : -1)]]); stem(c, R, R.len * smooth(t0, t0 + 18, t), { r: 0.1, tip: 0.6, fat: 0.8, curl: 1 - smooth(t0 + 12, t0 + 18, t), roll: [0, 1, 0], step: 0.25, seed: i, leaves: 1.1, leaf: 0.3 }); }
        for (const z of [-0.72, 0.72]) {
          for (let i = 0; i < 15; i++) { const s = 1.3 + i * (L - 2.8) / 14, p = RUN.at(s), t0 = 42 + i * 1.2, P = mkPath([add(p, [0, -0.05, z * 0.85]), add(p, [0, 0.45, z * 1.08]), add(p, [0, 0.92, z])]); stem(c, P, P.len * smooth(t0, t0 + 8, t), { r: 0.05, tip: 0.7, fat: 0.4, step: 0.2, sides: 4, seed: i }); }
          const Q = moved(RUN, p => add(p, [0, 0.95 + 0.05 * Math.sin(p[0] * 3.4), z])), sub1 = { len: L - 2.7, at: s => Q.at(s + 1.3), dir: s => Q.dir(s + 1.3) };
          stem(c, sub1, sub1.len * smooth(54, 78, t), { r: 0.062, tip: 0.9, fat: 1, curl: 1 - smooth(72, 78, t), leaves: 0.36, leaf: 0.32, step: 0.28, seed: z > 0 ? 3 : 5, blooms: [0.06, 0.16, 0.26, 0.36, 0.46, 0.56, 0.66, 0.76, 0.86, 0.96].map((f, i) => [f, smooth(92 + i, 104 + i, t), 0.22]) });
        }
        hero(c, [6.6, CR, 1.3], Math.PI + 0.3, acts(t, [[0, { ...KNEEL }], [40, { ...KNEEL }], [54, { ...STAND, raiseR: 0.7 }], [80, STAND]]), { rings: 8, lv: 20 });
        [[80, 0.15], [90, -0.2]].forEach(([t0, z], i) => { const s = mixN(0.8, L - 0.6, clamp((t - t0) / 60, 0, 1)), p = t < t0 ? [-7.8 - i, CL, 0.4] : add(RUN.at(s), [0, 0.28, z]), r = t < t0 ? 0 : 0.75 * Math.sin(t * 0.75 + i); friendAt(c, p, Math.atan2(RUN.dir(s)[2], RUN.dir(s)[0]), { raiseR: -r, raiseL: r, legR: r, legL: -r, lean: 0.25 * (t < t0 ? 0 : 1) }); });
        return;
      }
      const tip = RUN.at(g), d = RUN.dir(g), off = smooth(66, 76, t), ride = add(tip, [-0.15, 0.24, 0]), at = t < 4 ? [-7.4, CL, 0.4] : lerp(ride, [9.2, CR, 0.9], off), up = clamp(d[1], 0, 1);
      hero(c, at, Math.atan2(d[2], d[0]) + 0.0, mixPose({ raiseR: 0.9, raiseL: -0.5, spreadR: 0.7, spreadL: 0.8, legR: 0.42, legL: -0.4, lean: 0.24 + 0.18 * Math.sin(t * 0.2) + 0.3 * up, headPitch: -0.25, low: 0.08 }, STAND, Math.max(off, 1 - smooth(0, 6, t))), { rings: 6 });
      soil(c, [-7.4, CL, 0.4], 3, t, 14);
      [[78, 0.12], [88, -0.12]].forEach(([t0, z], i) => { const s = mixN(0.6, L - 0.4, clamp((t - t0) / 62, 0, 1)), wait = t < t0, p = wait ? walkTo([-10 - i, CL, 0.8], [-7.6 - i * 0.9, CL, 0.5], 30, t0, t) : add(RUN.at(s), [0, 0.22, z]), r = (wait ? 0.45 : 0.8) * Math.sin(t * 0.75 + i); friendAt(c, p, 0, { raiseR: -r, raiseL: r, legR: r, legL: -r, lean: 0.25 }); });
    },
  });

  // ---------------------------------------------------------------- evolutions, signatures, Supers
  scene({
    id: 'evolutions', name: 'Move evolutions', kind: 'Two versions of a move, for good', length: 150, night: false,
    camFor(o) { return { timber: { target: [1.6, 1.9, 0], yaw: LOOK + 0.3, pitch: 0.24, dist: 11.6 }, weeds: { target: [1.0, 0.9, 0], yaw: LOOK + 0.4, pitch: 0.36, dist: 9.2 }, black: { target: [1.0, 1.6, 0], yaw: LOOK - 0.62, pitch: 0.22, dist: 9.6 } }[o.v] || { target: [-0.3, 1.1, 0], yaw: LOOK + 0.32, pitch: 0.2, dist: 6.0 }; },
    options: [{ key: 'v', label: 'Evolution', start: 0, values: [['strangler', 'Strangler'], ['weeds', 'Weeds'], ['black', 'Blackthorn'], ['timber', 'Timber']] }],
    about: 'Strangler, for the Tendril. When the leash runs out, the vine doesn\'t stop. It goes on, up the foe and round it, a turn at a time, and squeezes. Strangler figs do this to other trees. It takes them years.',
    aboutFor(o) { return { weeds: 'Weeds, for the Burr. Every pod that bursts throws three more, and they grow too. Turn your back on it and it\'s all over the garden, up to as many plants as you can keep.', black: 'Blackthorn, for the Hedge. It never walks, but it stands twice as high, and it hits back: strike it, or strike anyone behind it, and you get a thorn for it.', timber: 'Timber, for the Tree. It has a crop to drop like any other, but you\'ve got something better in mind. Pick it, and it goes over where you look: sixteen blocks of trunk.' }[o.v] || this.about; },
    beats: [[0, 'It\'s at the end of its leash'], [14, 'The vine goes on, up and round'], [60, 'And squeezes'], [84, 'And squeezes'], [104, 'In blossom'], [120, 'You pick it']],
    beatsBy: { weeds: [[6, 'One pod bursts'], [14, 'Three more land'], [44, 'They\'ve grown'], [58, 'Those burst too'], [68, 'Now there are nine'], [110, 'And you still haven\'t done anything']], black: [[0, 'Twice as high'], [22, 'It hits the hedge'], [26, 'The hedge hits it back'], [60, 'An arrow, over the top'], [68, 'And the archer gets a thorn for it']], timber: [[0, 'A ripe tree, and a line of them'], [24, 'You take hold'], [32, 'It creaks'], [44, 'Timber'], [58, 'Sixteen blocks of it'], [80, 'And it lies there a while. Good cover']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['An evolution changes one number or one ending of the move, never adds a key', 'Timber falls about its own root at the speed a tree does: slow, then all at once', 'The turns of the vine arrive one by one, and each one is a tick of damage'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'weeds') {
        const W = [-3.4, 0, 0.3], a1 = 8, a2 = 60, P0 = [0.6, 0, 0], ring3 = [0, 1, 2].map(i => { const q = i / 3 * TAU + 0.5; return [P0[0] + 2.1 * Math.cos(q), 0, 2.1 * Math.sin(q)]; }), ring9 = ring3.flatMap((p, i) => [0, 1, 2].map(j => { const q = i / 3 * TAU + 0.5 + (j - 1) * 0.95; return [p[0] + 1.75 * Math.cos(q), 0, p[2] + 1.75 * Math.sin(q)]; }));
        if (t < a1) burr(c, P0, UP, 3, { s: 1.6 }); burst(c, [0.6, 0.35, 0], UP, a1, t, { s: 1.2, n: 26 });
        ring3.forEach((p, i) => { if (t >= a1 && t < a1 + 9) burr(c, arc([0.6, 0.4, 0], p, a1, a1 + 9, t, 1.1), [0, 1, 0], 0.4, { s: 1.2, creep: false, seed: i }); else if (t >= a1 + 9 && t < a2 + i * 3) burr(c, p, UP, 0.3 + aged(t, a1 + 9, 3.9) * 0.95, { s: 1.5, seed: i + 2 }); burst(c, add(p, [0, 0.35, 0]), UP, a2 + i * 3, t, { s: 1.1, n: 22, seed: i }); });
        ring9.forEach((p, k) => { const i = Math.floor(k / 3), t0 = a2 + i * 3; if (t >= t0 && t < t0 + 9) burr(c, arc(add(ring3[i], [0, 0.4, 0]), p, t0, t0 + 9, t, 1.0), UP, 0.4, { s: 1.1, creep: false, seed: k }); else if (t >= t0 + 9) burr(c, p, UP, 0.3 + aged(t, t0 + 9, 3.6) * 0.95, { s: 1.4, seed: k + 3 }); });
        [[2.0, 1.4, 10], [3.6, -0.6, 50], [0.6, -2.6, 58]].forEach(([x, z, t1], i) => foe(c, walkTo([8, 0, z * 1.8], [x, 0, z], 0, t1 + 6, t), Math.PI, t, { walk: t < t1 + 6, seed: i, hits: [[a2 + i * 3 + 1, 1.8, i !== 1], ...(i === 1 ? [[a2 + 10, 0.8, false]] : [])], dir: norm(sub([x, 0, z], ring3[i === 0 ? 0 : i === 1 ? 2 : 2])), lift: 0.8 }));
        hero(c, W, 0, { ...STAND, spreadR: 0.05, spreadL: 0.05, headPitch: 0.15 * smooth(60, 80, t), lean: 0.03 * Math.sin(t * 0.08) }, { rings: 6 });
        return;
      }
      if (v === 'black') {
        const W = [-2.6, 0, 0.9], F = [-1.7, 0, -0.9]; hedge(c, BLACKH, { age: () => 3 });
        const E = foe(c, walkTo([4, 0, 0.9], [1.35, 0, 0.9], 0, 16, t), Math.PI, t, { walk: t < 16, swings: [24, 48, 88], hits: [[27, 0.12, false], [51, 0.12, false], [91, 1.6, true]], dir: [1, 0, 0], lift: 0.6 }), S = archer(c, [5.6, 0, -1.6], Math.PI, t, [62], { hits: [[72, 1.0, false]], dir: [1, 0, 0] });
        [[24, 0.35], [48, 0.2], [88, 0.3]].forEach(([q, z], i) => { K.chips(c, [0.75, 1.3, 0.9 + z], [1, 0.5, 0], q, t, LEAF, 7, i, 12, 0.13); if (t > q + 1 && t < q + 4) thorn(c, line([0.3, 1.5, 0.9 + z], add(E.p, [-0.1, 1.2, 0]), q + 1, q + 3, t), [1, -0.1, 0], 0.55, 0.06); });
        const hit = 67; if (t > 62) { const k = clamp((t - 62) / 5, 0, 1); if (t < hit) { const p = arc([5.3, 1.4, -1.6], [-1.5, 1.4, -0.9], 62, hit, t, 3.4), n = arc([5.3, 1.4, -1.6], [-1.5, 1.4, -0.9], 62, hit, t + 0.3, 3.4); K.arrow(c, p, norm(sub(n, p))); } }
        friendAt(c, F, 0.1, { ...STAND, lean: -0.2 * fade(t - hit, 10, 1, 6), raiseL: 0.5 * fade(t - hit, 14, 1, 8), hurt: 0.6 * fade(t - hit, 8, 1, 6) });
        if (t > hit + 1 && t < 73) { const p = arc([0.2, 3.4, -1.2], add(S.p, [0, 1.3, 0]), hit + 1, 72, t, 0.8); thorn(c, p, norm(sub(add(S.p, [0, 1.2, 0]), p)), 0.75, 0.075); }
        hero(c, W, 0, { ...STAND, raiseR: 0.1 }, { rings: 6 }); mend(c, [[-0.4, 2.2, -0.6]], chest(F), 96, 140, t);
        return;
      }
      if (v === 'timber') {
        const T = [-2.0, 0, 0], W = [-4.6, 0, 0.5], fall = t < 34 ? 0.03 * Math.max(0, Math.sin((t - 26) * 1.4)) * smooth(26, 30, t) : Math.min(1, ((t - 34) / 24) ** 2.7), ang = fall * (Math.PI / 2 - 0.09), bump = t > 58 ? 0.06 * Math.abs(Math.sin((t - 58) * 0.7)) * Math.exp(-(t - 58) * 0.25) : 0, X = turnAbout([T[0], 0.25, 0], [0, 0, 1], -(ang - bump));
        const dead = smooth(100, 140, t), keep = 1 - 0.55 * smooth(56, 64, t) - 0.45 * smooth(100, 130, t);
        tree(c, T, 3, { h: 7.6, r: 0.52, crown: 2.1, boughs: 7, seed: 5, X: t > 24 ? X : null, keep, dead, noRoots: false, bloom: 1 - smooth(54, 62, t) });
        if (t > 24) shade(c, [mixN(T[0], T[0] + 5, fall), 0, 0], 2.4, 0.2);
        [[2.0, 0.15, 0], [3.9, -0.35, 2], [5.4, 0.3, 1], [1.0, 2.3, 3]].forEach(([x, z, i]) => foe(c, walkTo([x + 4.4, 0, z], [x, 0, z], 0, 50, t), Math.PI, t, { walk: t < 40, seed: i, pose: t > 40 && t < 56 ? { headPitch: -0.6, raiseR: 2.2, raiseL: 2.1 } : {}, hits: i < 3 ? [[55 + 0.6 * i, 0.5, true]] : [[58, 0.8, false]], dir: i < 3 ? [1, 0, 0] : [0, 0, 1], over: 6, lift: 0.05, turns: 1.57 }));
        for (let i = 0; i < 7; i++) soil(c, [T[0] + 2 + i * 0.9, 0.1, 0.3 * (i % 2 ? 1 : -1)], 57, t, 8, i); soil(c, T, 36, t, 16, 9); puff(c, [4.4, 1, 0], 57, t, { n: 60, out: 3.6, life: 60, up: 1.6 }); puff(c, [4.4, 1, 0], 57, t, { n: 40, out: 3.2, life: 50, up: 1.4, col: LEAF, seed: 8 });
        hero(c, W, 0, acts(t, [[0, STAND], [22, REACH], [28, REACH], [34, { raiseR: 1.5, raiseL: 1.5, spreadR: 0.1, spreadL: 0.1, lean: 0.35, legR: 0.5, legL: -0.5, low: 0.05 }], [46, { raiseR: 1.7, raiseL: 1.7, spreadR: 0.1, spreadL: 0.1, lean: 0.5, legR: 0.55, legL: -0.55, low: 0.06 }], [58, { raiseR: 0.6, raiseL: 0.6, lean: 0.3, legR: 0.4, legL: -0.4 }], [76, STAND]]), { rings: 6, lv: 20 });
        return;
      }
      const W = [-2.7, 0, 0.3], R = [-0.7, 0, 0.2], F = [0.75, 0, 0], tp = 122, sq = [60, 84].reduce((m, q) => m + fade(t - q + 3, 4, 3, 7), 0), a = 1.6 + aged(t, 0, 1.6) * 0.5;
      const E = foe(c, F, Math.PI, t, { pose: t < tp ? { raiseR: 0.12, raiseL: 0.12, spreadR: -0.02, spreadL: -0.02, lean: 0.05 + 0.06 * Math.sin(t * 0.7) * (1 - smooth(50, 60, t)), roll: 0.08 * Math.sin(t * 0.9) * (1 - smooth(50, 60, t)), headPitch: -0.45 * sq, hurt: 0.8 * sq } : {}, hits: [[tp, 3.6, true]], dir: norm([1, 0, -0.2]), lift: 1.6, turns: 2.5, over: 20 });
      const die = smooth(tp + 3, tp + 16, t), P = mkPath([R, add(R, [0.3, 0.32, 0]), add(R, [0.8, 0.3, -0.1]), add(F, [-0.36, 0.35, 0])]);
      if (die < 1) { stem(c, moved(P, die ? p => [p[0], p[1] * (1 - 0.8 * die), p[2]] : null), P.len, { r: 0.12, tip: 0.8, seed: 2, step: 0.14, leaves: 0.6, leaf: 0.28, dead: die }); for (let i = 0; i < 5; i++) { const q = i * 1.26, G = mkPath([add(R, [0, 0.14, 0]), add(R, [Math.cos(q) * 0.3, 0.1, Math.sin(q) * 0.3]), add(R, [Math.cos(q + 0.4) * 0.7, -0.06, Math.sin(q + 0.4) * 0.7])]); stem(c, G, G.len, { r: 0.07, tip: 0.3, step: 0.15, sides: 4, dead: die }); } }
      if (t < tp + 2) for (let i = 0; i < 2; i++) wound(c, F, 0.3, 1.78, 0.42 - 0.075 * sq - 0.02 * i, 5.2, smooth(4 + i * 16, 62 + i * 18, t), { r: 0.075 - 0.012 * i, bark: BARKED(a), phase: Math.PI * (1 + i), seed: 3 + i, bloom: RIPE(aged(t, 0, 1.6)) });
      if (t > tp - 1) { puff(c, chest(F, 1.1), tp, t, { n: 34, out: 2.0 }); ringOfThorns(c, F, tp, t, 1.8, 20, 0.2); }
      hero(c, W, 0, acts(t, [[0, { ...STAND, raiseR: 1.2, lean: 0.1 }], [16, { ...STAND, raiseR: 1.35, lean: 0.1 }], [58, { ...STAND, raiseR: 1.3, lean: 0.05 }], [62, { ...STAND, raiseR: 1.0, lean: -0.08 }], [80, { ...STAND, raiseR: 1.3, lean: 0.05 }], [86, { ...STAND, raiseR: 1.0, lean: -0.08 }], [112, STAND], [118, PICK0], [123, PICK1], [138, STAND]]), { rings: 6 });
    },
  });
  const BLACKH = mkHedge(mkPath([[0.3, 0, -3.2], [0.1, 0, 0], [0.3, 0, 3.2]]), { seed: 17, h: 3.9, per: 2.4 });

  scene({
    id: 'seasons', name: 'Four Seasons', kind: 'Signature, Level 10', length: 134, night: false,
    cam: { target: [0.4, 1.3, 0], yaw: LOOK + 0.36, pitch: 0.36, dist: 12.6 },
    about: 'Both palms on the ground, and a whole year goes by inside a ring twelve blocks across. Spring comes up under them. Summer closes over them and holds. In autumn every leaf comes down, and every one cuts. In winter it\'s bare, and the boughs they\'re hanging in snap. Four seconds, start to finish.',
    beats: [[4, 'Palms down. Seed leaves show you the ring'], [22, 'Spring: up, and off their feet'], [42, 'Summer: it closes over them'], [64, 'Autumn: every leaf comes down hard'], [90, 'Winter: bare, and it snaps'], [104, 'They come down with it']],
    build: ['The ring is fixed when your palms touch, with a second of seed leaves to step out of it', 'One second a season, on the server\'s clock', 'Leaves fall as solid blades and stay in the ground a moment, points down'],
    draw(c, t) {
      const R = 5.4, W = [-7.0, 0, 0.6], O = [0.7, 0, 0], sp = smooth(20, 30, t), su = smooth(38, 52, t), au = smooth(56, 64, t), fall = clamp((t - 64) / 20, 0, 1), wi = smooth(84, 92, t), sn = 96, gone = smooth(104, 126, t);
      for (let i = 0; i < 28; i++) { const q = i / 28 * TAU, e = smooth(6 + i * 0.25, 12 + i * 0.25, t) * (1 - smooth(20, 30, t)); seedling(c, add(O, [Math.cos(q) * R, 0, Math.sin(q) * R]), e, q, 2.2); }
      const AUT = [0.78, 0.42, 0.16], GOLD = [0.85, 0.6, 0.22], leafCol = mixc(LEAF, AUT, au), dk = mixc(LEAF_D, mul(AUT, 0.62), au), lt = mixc(LEAF_L, GOLD, au);
      const spots = [[2.4, -0.4], [-0.6, 2.2], [-1.0, -2.0], [3.4, 2.4], [2.6, -3.0], [0.6, 0.2]];
      // thickets of saplings, one round each of them, whose crowns meet
      spots.forEach(([x, z], i) => {
        const B = add(O, [x, 0, z]);
        for (let j = 0; j < 4; j++) {
          const q = j / 4 * TAU + i, r = 0.75, h = 3.5 + 0.5 * hash(i, j), P = mkPath([add(B, [Math.cos(q) * r, 0, Math.sin(q) * r]), add(B, [Math.cos(q) * r * 1.5, h * 0.4, Math.sin(q) * r * 1.5]), add(B, [Math.cos(q) * r * 0.9, h * 0.75, Math.sin(q) * r * 0.9]), add(B, [Math.cos(q + 0.6) * r * 0.2, h, Math.sin(q + 0.6) * r * 0.2])]);
          const drop = t > sn ? easeIn(smooth(sn, sn + 9, t)) : 0, X = drop ? p => { const hh = p[1] / h, k = hh > 0.42 ? 1 : 0; return k ? [p[0] + (p[0] - B[0]) * 0.8 * drop, Math.max(0.06, p[1] * (1 - drop)), p[2] + (p[2] - B[2]) * 0.8 * drop] : p; } : null;
          const g = t < 20 ? 0 : 0.5 * easeOut(clamp((t - 20 - j) / 8, 0, 1)) + 0.5 * smooth(28, 48, t); if (g <= 0 || gone >= 1) continue;
          stem(c, moved(P, X), P.len * g, { r: 0.105 * (1 - 0.6 * gone), tip: 0.4, fat: 1.4, bark: smooth(30, 48, t), curl: 1 - smooth(0.7, 1, g), leaves: t < 64 ? 0.5 : 0, leaf: 0.34, seed: i * 4 + j, step: 0.25, dead: wi * 0.6 + 0.4 * gone });
          if (t > 30 && fall < 1 && t < sn) clump(c, P.at(P.len * Math.min(1, g)), 0.95, smooth(32 + j, 50 + j, t), i * 5 + j, { keep: 1 - smooth(0, 1, fall), col: leafCol, dark: dk, light: lt, n: 13 });
        }
        const up = 1.75 * (t < 22 ? 0 : easeOut(clamp((t - 22) / 9, 0, 1)) * 0.8 + 0.2 * su), dn = easeIn(clamp((t - sn - 1) / 7, 0, 1)), y = Math.max(0, up * (1 - dn)) + (t > sn + 8 ? 0.1 : 0), walk = t < 20 ? 0.5 : 0, st = [O[0] + x + 2.2 * (1 - smooth(0, 20, t)), y, O[2] + z];
        const cuts = [68, 73, 78, 83].reduce((m, q) => Math.max(m, fade(t - q - i * 0.7, 5, 1, 4)), 0);
        foe(c, st, Math.PI + 0.3 * Math.sin(i), t, { kind: i === 3 ? 'skeleton' : 'zombie', walk: walk || 0, seed: i, pose: t > 21 ? { raiseR: mixN(2.4, 1.0, su) + 0.15 * Math.sin(t * 0.6 + i), raiseL: mixN(2.3, 0.8, su), spreadR: 0.6, spreadL: 0.7, legR: 0.35, legL: -0.3, roll: 0.16 * Math.sin(i * 2 + t * 0.1), hurt: Math.max(0.7 * cuts, fade(t - 22, 7, 0.5, 5), fade(t - sn - 8, 9, 0.8, 6)), tumble: 1.5 * dn * (i % 2 ? 1 : -1) } : {} });
      });
      // autumn: hard leaves, straight down
      if (c.solid() && t > 62 && t < 122) for (let i = 0; i < 150; i++) {
        const q = hash(i, 1) * TAU, d = R * 0.95 * Math.sqrt(hash(i, 2)), t0 = 63 + 19 * hash(i, 3), f = (t - t0) / 5; if (f < 0) continue;
        const p = add(O, [Math.cos(q) * d, mixN(3.6, 0.16, Math.min(1, f * f)), Math.sin(q) * d]), go = 1 - smooth(108, 121, t);
        leaf(c, add(p, [0, 0.3, 0]), norm([0.15 * Math.sin(i), -1, 0.15 * Math.cos(i)]), 0.44 * go, 0.13, 0.55, own(c, i % 3 ? AUT : GOLD));
      }
      if (t > sn) for (let i = 0; i < 6; i++) K.chips(c, add(O, [spots[i][0], 2.2, spots[i][1]]), UP, sn, t, BARK_L, 10, i, 18, 0.18);
      hero(c, W, 0, acts(t, [[0, STAND], [6, KNEEL], [58, KNEEL], [64, { ...STAND, raiseR: 2.5, raiseL: 2.5, spreadR: 0.4, spreadL: 0.4 }], [84, { ...STAND, raiseR: 2.6, raiseL: 2.6, spreadR: 0.4, spreadL: 0.4 }], [96, { ...PICK0, raiseR: 0.4, raiseL: 0.4 }], [108, STAND]]), { rings: 6 });
    },
  });

  scene({
    id: 'woodwalks', name: 'The Wood Walks', kind: 'Signature, Level 25', length: 168, night: true,
    cam: { target: [1.0, 2.0, 0], yaw: LOOK + 0.34, pitch: 0.2, dist: 13.2 },
    about: 'You lift your arms, and everything you have growing pulls its feet out of the ground. Trees stand up on their roots. They\'re slow, and they\'re heavy, and they go where you look. After twelve seconds they stop where they are, root again, and they\'re only trees.',
    beats: [[4, 'Your arms go up'], [14, 'The roots come up out of the ground'], [34, 'They stand'], [44, 'And walk'], [84, 'A bough goes back'], [92, 'And comes round'], [132, 'They stop where they stand, and root again']],
    build: ['Four thick roots are legs: each plants, holds still and is stepped over, so nothing slides', 'The crown lags the trunk by a third of a second, so the weight shows', 'Age is size: a tree planted a minute ago walks bigger than one planted just now'],
    draw(c, t) {
      const W = [-6.4, 0, 1.6];
      const walker = (x0, z, s, sd, hitAt) => {
        const sp = 0.052, go = clamp(t - 44, 0, 84), step = go * sp, x = x0 + step, up = smooth(14, 38, t) * (1 - smooth(130, 146, t)), H = 3.7 * s, lift = 1.0 * s * up, ph = go * 0.115 + sd, bob = 0.12 * s * up * Math.abs(Math.sin(ph * Math.PI)) * (go > 0 && go < 84 ? 1 : 0), sway = 0.09 * Math.sin(ph * Math.PI) * up + 0.03 * Math.sin(t * 0.08), wind = smooth(hitAt - 12, hitAt - 3, t) - smooth(hitAt - 2, hitAt + 3, t), swing = smooth(hitAt - 2, hitAt + 3, t) * (1 - smooth(hitAt + 12, hitAt + 26, t));
        const O = [x, lift + bob, z], tw = -0.75 * wind + 1.0 * swing, T1 = turnAbout(O, [1, 0, 0], sway), T2 = turnAbout(O, [0, 0, 1], -0.1 * up * (go > 0 && go < 84 ? 1 : 0.3) - 0.22 * swing + 0.12 * wind), T3 = turnAbout(O, [0, 1, 0], tw);
        tree(c, O, 3, { h: H, r: 0.42 * s, crown: 1.7 * s, boughs: 6, seed: 3 + sd, X: p => T3(T2(T1(p))), noRoots: true, bloom: 1, leafy: 16 });
        // legs: roots that plant and are stepped over
        for (let i = 0; i < 5; i++) {
          const q = i / 5 * TAU + 0.5 + sd, ox = Math.cos(q) * 0.95 * s, oz = Math.sin(q) * 0.95 * s, L = 1.5, u = (go * sp) / L + i * 0.4 + sd * 0.3, n = Math.floor(u), f = u - n, sf = smooth(0.62, 1, f), foot = go > 0 ? (n + sf - (i * 0.4 + sd * 0.3)) * L : 0, fy = go > 0 && go < 84 ? 0.55 * s * Math.sin(Math.PI * clamp((f - 0.62) / 0.38, 0, 1)) : 0;
          const F = [mixN(x0 + ox * 1.35, x0 + foot + ox * 1.35, 1), mixN(-0.12, fy, up), z + oz * 1.35], hip = add(O, [Math.cos(q) * 0.2 * s, 0.35 * s, Math.sin(q) * 0.2 * s]), kn = add(lerp(hip, F, 0.5), [ox * 0.45 * up, 0.55 * s * up + 0.1, oz * 0.45 * up]);
          const P = mkPath([hip, kn, add(F, [0, 0.12, 0]), add(F, [ox * 0.3, -0.06 + fy * 0.6, oz * 0.3])]); stem(c, P, P.len, { r: 0.19 * s, tip: 0.35, fat: 0.4, step: 0.18, seed: i }); if (t > 14 && t < 60) soil(c, [x0 + ox * 1.3, 0, z + oz * 1.3], 15 + i * 2, t, 7, i + sd);
        }
        shade(c, [x, 0, z], 1.8 * s, 0.3);
        return x;
      };
      walker(-3.2, -0.6, 1.25, 0, 92); walker(-1.6, 3.1, 0.85, 1, 104); walker(-2.6, -4.2, 0.95, 2, 98);
      const F = (x, z, t0, dir, i, big) => foe(c, walkTo([x + 3.2, 0, z], [x, 0, z], 0, 70, t), Math.PI, t, { walk: t < 70 ? 0.4 : 0, seed: i, kind: i === 3 ? 'skeleton' : 'zombie', pose: t > 60 && t < t0 ? { headPitch: -0.5, lean: -0.1 } : {}, swings: t < t0 - 6 ? [76] : [], hits: [[t0, big || 5.5, true]], dir: norm(dir), lift: 2.4, turns: 2.5, over: 24 });
      F(1.6, -0.2, 93, [0.8, 0, 0.6], 0); F(1.9, -1.5, 94, [1, 0, 0.1], 1); F(2.5, 3.0, 105, [1, 0, 0.4], 2, 4); F(2.2, -4.0, 99, [1, 0, -0.4], 3, 4); F(4.4, 0.9, 109, [1, 0, 0.2], 4, 3);
      if (t > 92) puff(c, [1.2, 2.6, 0.3], 92, t, { n: 26, out: 2.2, life: 50 });
      hero(c, W, -0.1, acts(t, [[0, STAND], [6, KNEEL], [12, KNEEL], [30, { ...STAND, raiseR: 2.7, raiseL: 2.7, spreadR: 0.5, spreadL: 0.5, headPitch: -0.3, lean: -0.1 }], [48, { ...STAND, raiseR: 2.5, raiseL: 2.5, spreadR: 0.5, spreadL: 0.5 }], [56, { ...STAND, raiseR: 1.5, raiseL: 0.3, lean: 0.12 }], [122, { ...STAND, raiseR: 1.5, raiseL: 0.3, lean: 0.12 }], [136, STAND]]), { rings: 8, lv: 20 });
    },
  });

  /**
   * Flytrap: one of its two leaves, side sd, hinged along z through o. g: how far out the edge has grown; th: its angle
   * (0 flat on the ground, PI/2 shut); R: how far it reaches; L: half its length.
   */
  function trapLeaf(c, o, sd, g, th, R, L, o2 = {}) {
    if (!c.solid() || g <= 0.02) return;
    const nu = 14, nw = 6, dead = o2.dead || 0, cs = Math.cos(th), sn = Math.sin(th), B = 0.12 + 0.95 * sn;
    const at = (u, w, off) => { const W = R * Math.pow(Math.max(0, 1 - Math.abs(u) ** 2.4), 0.5) * g, r = w * W, bl = B * Math.sin(Math.PI * Math.min(1, w * 0.98)) * Math.pow(W / R / Math.max(0.01, g), 0.7) * g + off; return add(o, [sd * (r * cs + bl * sn), 0.24 + r * sn - (bl - off) * cs * smooth(0.15, 0.9, th) - off * cs + 0.3 * w * w * (1 - smooth(0.15, 0.9, th)), u * L * (0.35 + 0.65 * g)]); };
    const inn = own(c, mixc(PINK_D, DEAD, dead)), rim = own(c, mixc(PINK, DEAD, dead)), out = own(c, mixc(LEAF, DEAD, dead)), edge = own(c, mixc(LEAF_L, DEAD, dead));
    const q4 = (a, b, d, e, n, k1, k2) => { tri(c, a, b, d, k1, n); tri(c, a, d, e, k2, n); };
    for (let i = 0; i < nu; i++) for (let j = 0; j < nw; j++) {
      const u0 = -0.985 + 1.97 * i / nu, u1 = -0.985 + 1.97 * (i + 1) / nu, w0 = j / nw, w1 = (j + 1) / nw, a = at(u0, w0, 0), b = at(u1, w0, 0), d = at(u1, w1, 0), e = at(u0, w1, 0), n = norm(cross(sub(b, a), sub(e, a))), up = dot(n, [-sd * sn, cs, 0]) > 0 ? n : mul(n, -1);
      const wm = (w0 + w1) / 2, rb = i % 2 ? 0.94 : 1.05, ki = mul(mixc(inn, rim, wm), rb), ko = mul(mixc(out, edge, wm * wm), rb); q4(a, b, d, e, up, ki, ki);
      const A = at(u0, w0, 0.07), Bb = at(u1, w0, 0.07), D = at(u1, w1, 0.07), E = at(u0, w1, 0.07); q4(A, Bb, D, E, mul(up, -1), ko, ko);
    }
    for (let i = 0; i <= 15; i++) { const u = -0.93 + 1.86 * i / 15 + (sd > 0 ? 0.06 : 0), p = at(u, 1, 0.02), th2 = th < 0.5 ? 1.15 : th + 0.5 * smooth(1.2, 1.5, th), d = norm([sd * Math.cos(th2), Math.sin(th2), 0.12 * u]); c.shard(sub(p, mul(d, 0.05)), add(p, mul(d, 1.05 * smooth(0.6, 1, g) * (1 - 0.35 * Math.abs(u)))), 0.075, 4, i, edge, 1); }
  }
  scene({
    id: 'supers', name: 'The three Supers', kind: 'One for each class', length: 160, night: false,
    camFor(o) { return { oak: { target: [-0.2, 2.9, 0], yaw: LOOK + 0.34, pitch: 0.16, dist: 13.4 }, harvest: { target: [0.2, 1.7, -0.3], yaw: LOOK + 0.24, pitch: 0.18, dist: 9.6 } }[o.v] || { target: [1.3, 1.5, 0], yaw: LOOK + 0.46, pitch: 0.38, dist: 12.6 }; },
    options: [{ key: 'v', label: 'Super', start: 0, values: [['trap', 'Flytrap'], ['oak', 'Old Oak'], ['harvest', 'Harvest Home']] }],
    about: 'Offense: Flytrap. Two leaves as big as a house fold open flat under your foes, with spines standing up all along the rims. That\'s the warning, and it lasts half a second. Then they close. Three chews, and it spits out what\'s left.',
    aboutFor(o) { return { oak: 'Defense: Old Oak. It comes up behind your team, and it\'s older than anything near it. For twelve seconds its boughs reach down in front of you and take every shot there is. Whoever comes too close is swept off the lawn.', harvest: 'Support: Harvest Home. A tree for each friend, already in fruit. A bough bends down and hands them one. And if a friend is on the ground, the bough goes under their arms and sets them back on their feet.' }[o.v] || this.about; },
    beats: [[4, 'Both arms wide, palms up'], [14, 'It folds open under them'], [30, 'Spines up: half a second to get off'], [40, 'Shut'], [58, 'It chews'], [100, 'And spits']],
    beatsBy: { oak: [[4, 'Palms down'], [12, 'An oak comes up behind you'], [50, 'Boughs reach down in front'], [66, 'An arrow, and a bough'], [100, 'Somebody walks up to it'], [110, 'And leaves']], harvest: [[4, 'A sweep of the arm'], [12, 'A tree for each of them'], [56, 'In fruit'], [68, 'A bough bends down and holds one out'], [84, 'And the one on the ground is on their feet'], [116, 'Everyone\'s ready to go again']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['The open trap is the telegraph: it lies flat for exactly the half second you have', 'An oak bough that takes an arrow gets there on the tick the arrow does: the server says which, the drawing moves it', 'A bough that lifts somebody carries them on a path the server steps'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'oak') {
        const W = [-1.7, 0, 0.8], T = [-4.8, 0, -1.4], a = t < 12 ? 0 : 0.1 + 1.9 * smooth(12, 56, t) + 0.3 * smooth(60, 80, t), wt = smooth(150, 160, t);
        tree(c, T, a, { h: 6.8, r: 0.95, crown: 3.5, boughs: 9, seed: 11, leafy: 18, bloom: 0 }); soil(c, T, 13, t, 24, 5);
        // three boughs that come down in front, each with somewhere to be at certain ticks
        const arms = [{ rest: [0.9, 2.5, 1.9], z: 1.0, at: [[66, [0.75, 1.55, 1.1]], [92, [0.7, 1.2, 1.7]], [132, [0.8, 1.7, 0.9]]] }, { rest: [1.0, 2.9, 0], z: 0, at: [[74, [0.85, 1.7, -0.1]], [104, [0.6, 2.2, 0.3]], [111, [2.9, 0.9, -0.5]], [120, [3.4, 1.8, -1.2]]] }, { rest: [0.8, 2.6, -2.0], z: -1.1, at: [[82, [0.7, 1.35, -1.5]], [126, [0.8, 1.6, -1.0]]] }];
        arms.forEach((A, i) => {
          const g = smooth(34 + i * 3, 60 + i * 3, t); if (g <= 0) return;
          let e = add(A.rest, [0.1 * Math.sin(t * 0.07 + i), 0.12 * Math.sin(t * 0.09 + i * 2), 0]); for (const [q, p] of A.at) e = lerp(e, p, smooth(q - 9, q - 1, t) * (1 - smooth(q + 5, q + 20, t)));
          const s = add(T, [0.4, 4.6 + 0.3 * i, 0.5 * A.z]), P = mkPath([s, add(lerp(s, e, 0.35), [0, 1.3, A.z * 0.5]), add(lerp(s, e, 0.75), [0.1, 0.9, A.z * 0.25]), e]);
          stem(c, P, P.len * g, { r: 0.27, tip: 0.35, fat: 1.5, seed: i, sides: 7, curl: 1 - g, step: 0.3 }); if (g > 0.6) { clump(c, P.at(P.len * g), 0.95, smooth(0.6, 1, g), i * 7 + 2, { n: 18 }); clump(c, P.at(P.len * g * 0.78), 0.75, smooth(0.6, 1, g), i * 5 + 3, { n: 14 }); }
        });
        [[66, [0.9, 1.6, 1.1], 1.3], [74, [1.0, 1.75, -0.1], -0.9], [82, [0.9, 1.4, -1.5], -2.6], [92, [0.85, 1.25, 1.7], 1.3], [126, [0.95, 1.65, -1.0], -2.6], [132, [0.95, 1.75, 0.9], 1.3]].forEach(([q, p, z0]) => { shot(c, [8.2, 1.4, z0], p, q - 6, q, t, q + 6); K.chips(c, p, [1, 0.5, 0], q, t, LEAF, 8, q, 14, 0.15); });
        [[1.3, [60, 86, 126]], [-0.9, [68]], [-2.6, [76, 120]]].forEach(([z, s], i) => archer(c, [8.5, 0, z], Math.PI, t, s, {}));
        foe(c, walkTo([9, 0, -0.4], [2.4, 0, -0.4], 40, 104, t), Math.PI, t, { walk: t > 40 && t < 104, hits: [[111, 6.5, true]], dir: norm([1, 0, -0.35]), lift: 3.2, turns: 2.5, over: 26 });
        friendAt(c, [-1.1, 0, -0.9], 0, { ...STAND, raiseR: 0.4, lean: 0.05 }); friendAt(c, [-2.6, 0, 2.0], 0.1, STAND);
        hero(c, W, 0, acts(t, [[0, STAND], [6, KNEEL], [18, KNEEL], [34, { ...STAND, raiseR: 2.4, raiseL: 2.4, spreadR: 0.6, spreadL: 0.6, headPitch: -0.2 }], [58, { ...STAND, raiseR: 1.2, raiseL: 1.0, spreadR: 0.4, spreadL: 0.4 }], [104, { ...STAND, raiseR: 1.2, raiseL: 1.0, spreadR: 0.5, spreadL: 0.4 }], [111, { ...STAND, raiseR: 1.5, spreadR: -0.5, lean: 0.2 }], [130, STAND]]), { rings: 10, lv: 20 });
        return;
      }
      if (v === 'harvest') {
        const W = [-3.9, 0, 1.2], spots = [[-1.7, -0.9], [1.1, 0.5], [3.8, -0.8]];
        spots.forEach(([x, z], i) => {
          const F = [x, 0, z], T = add(F, [-0.2 + 0.2 * i, 0, -1.9]), t0 = 12 + i * 5, a = t < t0 ? 0 : 0.2 + 1.8 * smooth(t0, t0 + 32, t), ripe = smooth(50 + i * 3, 64 + i * 3, t);
          const ends = tree(c, T, a, { h: 3.9, r: 0.36, crown: 1.9, seed: 6 + i * 2, bloom: 1 - smooth(46, 60, t), boughs: 6 }); soil(c, T, t0, t, 8, i);
          if (ripe > 0) ends.forEach((e, j) => { for (let q = 0; q < 2; q++) fruit(c, add(e, [0.8 * Math.cos(j * 2 + q * 2.6), -0.45, 0.8 * Math.sin(j * 2 + q * 2.6)]), 0.17 * ripe, j); });
          const down = i === 1, g0 = 62 + i * 4, bend = smooth(g0, g0 + 16, t), up = down ? smooth(82, 104, t) : 0, h = [F[0] + 0.35, 1.25, F[2] - 0.1];
          const s = add(T, [0, 2.3, 0]), hi = add(F, [0.2, 3.0, -0.6]), lo = down ? lerp(add(F, [-0.1, 0.28, -0.45]), add(F, [-0.1, 1.15, -0.42]), up) : add(h, [0.05, 0.18, 0.05]), e = lerp(hi, lo, bend * (1 - smooth(112, 134, t)));
          const P = mkPath([s, add(lerp(s, e, 0.45), [0, 0.75, 0]), add(lerp(s, e, 0.85), [0, 0.35, 0]), e]); stem(c, P, P.len * smooth(t0 + 16, t0 + 40, t), { r: 0.13, tip: 0.35, fat: 0.8, seed: i, leaves: 0.4, leaf: 0.36, step: 0.2 });
          if (!down) { const took = smooth(g0 + 18, g0 + 26, t), ate = smooth(g0 + 36, g0 + 46, t); friendAt(c, F, -0.1, mixPose({ raiseR: 0.5, raiseL: 0.9, spreadL: -0.4, lean: 0.4, headPitch: 0.35, legR: 0.2, legL: -0.2 }, { ...STAND, raiseR: mixN(1.35, 2.2, smooth(g0 + 28, g0 + 34, t)) * (1 - ate) + 0.1, spreadR: -0.35 * (1 - ate) }, smooth(g0 + 4, g0 + 18, t))); const fp = { ...STAND, raiseR: mixN(1.35, 2.2, smooth(g0 + 28, g0 + 34, t)), spreadR: -0.35 }; if (ripe > 0 && ate < 1) fruit(c, took < 1 ? add(e, [0, -0.2, 0]) : add(onArm(F, -0.1, fp, 1, 12.5), [0, 0.1, 0]), 0.16 * ripe * (1 - ate)); if (c.glow()) c.glowAt(chest(F, 1), 0.9, PINK, 0.3 * fade(t - g0 - 44, 26, 1, 12)); }
          else { const q = 1 - up; friendAt(c, [F[0] - 0.9 * q, 0.14 * q, F[2]], 0, { ...STAND, tumble: -1.5 * q, raiseR: mixN(0.1, 1.2, Math.sin(up * Math.PI)), raiseL: mixN(0.1, 1.2, Math.sin(up * Math.PI)), spreadR: 0.4, spreadL: 0.4, headPitch: 0.3 * q }); if (c.glow()) c.glowAt(chest(F, 1), 0.9, PINK, 0.3 * fade(t - 100, 26, 1, 12)); }
        });
        hero(c, W, -0.25, acts(t, [[0, STAND], [5, SOW0], [12, { ...SOW1, spreadR: 0.8 }], [26, { ...STAND, raiseR: 1.4, raiseL: 1.4, spreadR: 0.9, spreadL: 0.9 }], [56, { ...STAND, raiseR: 1.2, raiseL: 1.2, spreadR: 0.8, spreadL: 0.8 }], [74, STAND]]), { rings: 10, lv: 20 });
        return;
      }
      const W = [-5.0, 0, 0.6], O = [1.9, 0, 0], g = smooth(12, 24, t) * (1 - 0.0 * t), open = 1.35 * (1 - smooth(12, 24, t)), shutK = easeIn(clamp((t - 38) / 5, 0, 1)), chew = [58, 72, 86].reduce((m, q) => m + fade(t - q + 4, 4, 1, 5), 0), spit = smooth(98, 103, t), dn = smooth(124, 148, t);
      const th = t < 30 ? open : mixN(0.0, 1.585, shutK) * (1 - 0.55 * spit) - 0.14 * Math.sin(Math.min(1, chew) * Math.PI) - 0.12 * chew * (chew < 1 ? 1 : 0);
      const bite = 0.0 + 0.16 * chew, Os = add(O, [0.12 * chew * Math.sin(t * 1.4), 0, 0]);
      for (const sd of [1, -1]) if (dn < 1) trapLeaf(c, add(Os, [sd * 0.05, -1.5 * easeIn(dn) * 0, 0]), sd, g * (1 - easeIn(dn)), th, 3.7 * (1 - 0.06 * bite), 3.6, { dead: dn });
      // a thick stalk along the hinge, and roots
      if (g > 0 && dn < 1) { const H = mkPath([add(O, [0, 0.1, -3.7]), add(O, [0, 0.24, -1.6]), add(O, [0, 0.24, 1.6]), add(O, [0, 0.1, 3.7])]); stem(c, H, H.len, { r: 0.24, tip: 0.7, fat: 0.5, bark: 0.35, seed: 2, dead: dn }); }
      soil(c, add(O, [0, 0, 2]), 12, t, 14, 2); soil(c, add(O, [0, 0, -2]), 12, t, 14, 3); if (t > 42) soil(c, O, 43, t, 20, 8);
      const inside = t > 41 && t < 99;
      [[1.2, 1.2], [2.8, 0.4], [1.6, -1.3], [3.0, -1.9]].forEach(([x, z], i) => { if (inside) return; const y = t < 38 ? 0.32 * g : 0, out = t >= 99, at = out ? add(O, [0, 1.6, z * 0.6]) : add(walkTo([x + 3.4, 0, z], [x, 0, z], 0, 26, t), [t > 38 ? (O[0] - x) * smooth(38, 42, t) : 0, y + 0.9 * smooth(38, 42, t), 0]); const d = norm([1, 0, (i - 1.5) * 0.45]); if (out) { const e = t - 99, k = clamp(e / 24, 0, 1), p = add(add(at, mul(d, 7.2 * easeOut(k))), [0, 3.0 * Math.sin(Math.PI * k) - 1.6 * k + 0.12 * k, 0]); K.figure(c, 'zombie', p, Math.PI, { tumble: -(1.5 + (i % 2 ? TAU : 0)) * k, raiseR: 1.2, raiseL: 1.6, legR: 0.3, legL: -0.3, hurt: 0.7 * (1 - k) }); shade(c, [p[0], 0, p[2]], 0.5, 0.2); } else foe(c, at, Math.PI, t, { walk: t < 26, seed: i, pose: t > 26 ? { headPitch: 0.3 * smooth(26, 32, t), raiseR: 1.45 + 0.9 * smooth(36, 40, t), raiseL: 1.4 + 0.9 * smooth(36, 40, t) } : {} }); });
      if (t > 98) { puff(c, add(O, [0, 2.2, 0]), 99, t, { n: 40, out: 3.2, life: 44, up: 1.5 }); if (c.solid()) for (let i = 0; i < 9; i++) { const e = t - 99; if (e < 0 || e > 40) continue; const a = hash(i, 4) * TAU, k = 1 - Math.exp(-e * 0.13), p = add(O, [2.5 * k * Math.cos(a), Math.max(0.08, 2.2 + 1.6 * k - 0.014 * e * e), 2.5 * k * Math.sin(a)]); c.box(p, 0.1, 0.1, 0.1, i, e * 0.2, 0, i % 2 ? rgb(0x3a6fa0) : rgb(0x5a8a55), 1); } }
      hero(c, W, 0, acts(t, [[0, STAND], [6, { raiseR: 1.3, raiseL: 1.3, spreadR: 1.2, spreadL: 1.2, lean: 0.15, legR: 0.3, legL: -0.3 }], [36, { raiseR: 1.45, raiseL: 1.45, spreadR: 1.35, spreadL: 1.35, lean: 0.1, legR: 0.3, legL: -0.3 }], [41, { raiseR: 1.55, raiseL: 1.55, spreadR: -0.12, spreadL: -0.12, lean: 0.3, legR: 0.4, legL: -0.4 }], [54, { raiseR: 1.45, raiseL: 1.45, spreadR: 0.12, spreadL: 0.12, lean: 0.15, legR: 0.3, legL: -0.3 }], [58, { raiseR: 1.5, raiseL: 1.5, spreadR: -0.12, spreadL: -0.12, lean: 0.3, legR: 0.3, legL: -0.3 }], [68, { raiseR: 1.45, raiseL: 1.45, spreadR: 0.12, spreadL: 0.12, lean: 0.15, legR: 0.3, legL: -0.3 }], [72, { raiseR: 1.5, raiseL: 1.5, spreadR: -0.12, spreadL: -0.12, lean: 0.3 }], [82, { raiseR: 1.45, raiseL: 1.45, spreadR: 0.12, spreadL: 0.12, lean: 0.15 }], [86, { raiseR: 1.5, raiseL: 1.5, spreadR: -0.12, spreadL: -0.12, lean: 0.3 }], [99, { raiseR: 1.6, raiseL: 1.6, spreadR: 0.9, spreadL: 0.9, lean: -0.1 }], [118, STAND]]), { rings: 10, lv: 20 });
    },
  });

  // ---------------------------------------------------------------- with other powers, and the burnt land
  const ROAD = mkPath([[-9.5, 0, 1.4], [-5.5, 0, 0.5], [-1.5, 0, 1.0], [2.5, 0, 0.2], [6, 0, -1.0], [10, 0, -1.3]]);
  const ROADH = mkHedge(ROAD, { seed: 31, per: 1.75, h: 2.1 });
  const SUNH = mkHedge(mkPath([[0.2, 0, -2.6], [0, 0, 0], [0.2, 0, 2.6]]), { seed: 23 });
  /** A plain copy of a Worldwalker's seam: an eye-shaped opening along u, with a bright rim and warm light behind it. */
  function gap(c, at, u, L, open, t) {
    if (open <= 0.02) return;
    const n = 16, side = norm(cross(u, sub(c.camera(), at))), pt = (i, s, m = 1) => { const k = -1 + 2 * i / n; return add(add(at, mul(u, k * L / 2)), mul(side, s * m * 0.34 * L / 2 * open * (1 - k * k))); };
    for (let i = 0; i < n; i++) {
      const a = pt(i, 1), b = pt(i, -1), d = pt(i + 1, -1), e = pt(i + 1, 1);
      if (c.solid()) { const k = i / n, col = mixc([0.62, 0.78, 0.5], [1, 0.86, 0.62], k); c.v(a, col, 1); c.v(b, col, 1); c.v(d, col, 1); c.v(a, col, 1); c.v(d, col, 1); c.v(e, col, 1); }
      for (const s of [1, -1]) { const p = pt(i, s), q = pt(i + 1, s), o1 = pt(i, s, 1.35), o2 = pt(i + 1, s, 1.35); if (c.solid()) { const col = [0.84, 0.88, 0.95], h = pt(i, s, 1.12), h2 = pt(i + 1, s, 1.12); c.v(p, col, 1); c.v(q, col, 1); c.v(h2, col, 1); c.v(p, col, 1); c.v(h2, col, 1); c.v(h, col, 1); } if (c.glow()) c.quad(p, q, o2, o1, [0.66, 0.42, 1], 0.5, 0.5, 0, 0); }
    }
  }
  scene({
    id: 'reactions', name: 'Reactions', kind: 'With another player\'s power', length: 150, night: true,
    camFor(o) { return { seam: { target: [0.45, 1.2, 0], yaw: LOOK + 0.12, pitch: 0.24, dist: 8.6 }, road: { target: [0.2, 0.9, 0], yaw: LOOK + 0.2, pitch: 0.36, dist: 13.4 } }[o.v] || { target: [0.6, 1.4, 0], yaw: LOOK + 0.44, pitch: 0.28, dist: 10.2 }; },
    options: [{ key: 'v', label: 'With', start: 0, values: [['sun', 'Sunborn'], ['seam', 'Worldwalking'], ['road', 'Redshift']] }],
    about: 'Sunborn\'s Sunspot is a circle of real sunlight. Slide it across a garden and everything it touches is ripe at once. You planted these a second ago.',
    aboutFor(o) { return { seam: 'A Worldwalker\'s seams all open onto the same place. Grow a Tendril into one and it comes out of every other, and takes hold there too.', road: 'Throw a handful of seeds into a runner\'s wake. A breath later they come up along the whole road, one after the other: a hedge as long as the run was.' }[o.v] || this.about; },
    beats: [[0, 'Planted a second ago: all still sprouts'], [18, 'The Sunspot slides over'], [30, 'The hedge is ripe'], [58, 'So is the tree'], [84, 'And so is the burr'], [108, 'You pick the lot']],
    beatsBy: { seam: [[0, 'Three seams. They\'ve walked past two of them'], [10, 'You throw a Tendril into the near one'], [30, 'It comes out of both the others, behind their backs'], [41, 'And has them by the waist'], [56, 'One root, two leashes, getting shorter'], [116, 'In blossom']], road: [[4, 'A handful of seed'], [12, 'The runner goes by, and takes it along'], [40, 'It comes up behind them'], [64, 'The whole road'], [100, 'In blossom, all the way']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Each reaction asks one question of the other power (is this plant in a Sunspot, which seams are open, what line did the runner take)', 'The other power\'s art stays its own: only the plants are drawn here for real'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'seam') {
        const W = [-4.4, 0, 0.6], S0 = [-1.75, 1.25, 0.3], S1 = [4.5, 1.45, 1.5], S2 = [3.7, 1.5, -2.2], up = norm([0.12, 1, 0.1]), R = [-3.5, 0, 0.4], a = t < 10 ? 0 : 0.2 + aged(t, 10, 1.7) * 0.95;
        gap(c, S0, up, 2.3, smooth(0, 5, t), t); gap(c, S1, norm([-0.14, 1, 0]), 2.3, smooth(1, 6, t), t); gap(c, S2, norm([0.18, 1, 0.1]), 2.3, smooth(2, 7, t), t);
        const g0 = smooth(10, 24, t), P = mkPath([R, add(R, [0.15, 0.7, 0]), add(R, [0.85, 1.35, -0.05]), S0]); stem(c, P, P.len * g0, { r: 0.12, tip: 0.8, bark: BARKED(a), curl: 1 - smooth(0.9, 1, g0), leaves: 0.42, leaf: 0.32, seed: 2, blooms: [0.35, 0.6, 0.82].map(f => [f, RIPE(a), 0.2]) }); soil(c, R, 10, t, 8);
        [[S1, 3.9, 1.35, 1.25, 1], [S2, 3.1, 0.95, -1.75, 2]].forEach(([S, x0, x1, z0, i]) => {
          // it walks past the seam, and gets two blocks further before the vine has it by the waist; then backward it goes, heels dug in
          const g = smooth(28, 41, t), pull = smooth(48, 116, t), stopped = smooth(41, 46, t), x = t < 42 ? mixN(x0, x1, clamp(t / 42, 0, 1)) : mixN(x1, S[0] - 0.75, pull), z = mixN(z0, S[2], 0.6 * pull);
          const tug = 0.12 * Math.sin(t * 0.55 + i * 2) * stopped * (1 - 0.6 * pull), E = foe(c, [x, 0, z], Math.PI, t, { walk: t < 42 ? 0.5 : 0, seed: i, pose: t >= 42 ? { raiseR: 1.5 + 0.35 * tug, raiseL: 1.35 - tug, lean: 0.42 * stopped * (1 - pull) - 0.16 * pull + tug * 0.5, legR: 0.5 * stopped, legL: -0.25 * stopped } : {} });
          const waist = add(E.p, [0.24, 1.0, 0]), tip = t < 41 ? lerp(S, waist, Math.max(0.04, g)) : waist;
          if (g > 0) { const Q = coilPath(S, tip, 0.8 * pull, 0.05 * (1 - stopped)); stem(c, Q, Q.len, { r: 0.12, tip: 0.8, bark: BARKED(a), curl: 1 - smooth(0.9, 1, g), leaves: 0.4, leaf: 0.32, seed: i + 4, step: pull > 0.05 ? 0.13 : 0.22, blooms: [0.15, 0.45, 0.75].map(f => [f, RIPE(a), 0.21]) }); }
          wound(c, E.p, 0.72, 1.4, 0.37, 2.4, smooth(40, 58, t), { r: 0.075, bark: BARKED(a), bloom: RIPE(a), phase: 0 });
          if (t > 42) for (const q of [44, 60, 78, 96]) soil(c, [x + 0.1, 0, z], q, t, 5, i + q);
        });
        hero(c, W, 0, acts(t, [[0, STAND], [6, { ...REACH, lean: -0.1, raiseR: 0.5 }], [12, REACH], [26, REACH], [44, STAND]]), { rings: 6 });
        friendAt(c, [-4.6, 0, -1.6], 0.2, { ...STAND, raiseR: 0.9 });
        return;
      }
      if (v === 'road') {
        const L = ROAD.len, sR = L * clamp((t - 12) / 17, 0, 1), W = [-7.2, 0, 2.7], X = q => aged(t, 40 + q.s * 1.5, 2.7);
        // the wake: Redshift's dark ember line along the road, cooling
        if (!c.solid()) for (let i = 0; i < 40; i++) { const s = (i + 0.5) / 40 * L, e = t - 12 - s / L * 17; if (e < 0) continue; const k = fade(e, 46, 1, 40) * (1 - smooth(30, 60, e)); if (k > 0) c.glowAt(add(ROAD.at(s), [0, 0.25, 0]), 0.6, c.soft() ? [0.24, 0.01, 0.03] : [0.85, 0.08, 0.1], (c.soft() ? 0.5 : 0.2) * k); }
        if (t > 11 && t < 31) { const p = ROAD.at(Math.max(0.1, sR)), d = ROAD.dir(clamp(sR, 0.1, L - 0.1)), r = 1.0 * Math.sin(t * 2.2); friendAt(c, p, Math.atan2(d[2], d[0]), { raiseR: -r, raiseL: r, spreadR: 0.1, spreadL: 0.1, legR: r, legL: -r, lean: 0.55, headPitch: -0.3 }); if (c.glow()) c.glowAt(add(p, add([0, 1, 0], mul(d, 0.5))), 0.8, [0.04, 0.82, 0.74], 0.4); }
        // seeds: thrown, caught, carried along
        if (c.solid()) for (let i = 0; i < 44; i++) { const s = (i + 0.5) / 44 * L, at = add(ROAD.at(s), [0, 0.05, 0.3 * (hash(i, 2) - 0.5)]), tc = 13 + s / L * 17, h0 = [-6.9, 1.0, 2.4], w = [-6.2 + 0.8 * hash(i, 3), 0.9 + 0.6 * hash(i, 4), 1.3 + 0.6 * hash(i, 5)]; let p; if (t < 5) continue; if (t < 13) p = lerp(h0, w, smooth(5, 13, t)); else if (t < tc) p = add(ROAD.at(L * (t - 13) / 17), [-0.8 - hash(i, 6), 0.5 + 0.8 * hash(i, 7), 0.6 * (hash(i, 8) - 0.5)]); else p = add(at, [0, Math.max(0, 0.6 - 0.02 * (t - tc) ** 2), 0]); if (t < 48 + s * 1.4) c.box(p, 0.05, 0.035, 0.035, i, t * 0.4 * (t < tc ? 1 : 0), 0, own(c, BARK_L), 1); }
        for (let i = 0; i < 26; i++) { const s = (i + 0.5) / 26 * L; promise(c, ROAD.at(s), 31 + s * 1.5, 42 + s * 1.5, t, i); }
        hedge(c, ROADH, { age: X });
        [[-3.5, 3.6, 1.9, 60], [0.6, 3.6, 1.75, 72], [4.2, 2.4, 0.6, 84], [-0.6, -4.5, -0.2, 70], [6.0, -5, -2.3, 92]].forEach(([x, z0, z1, t1], i) => foe(c, walkTo([x + 1, 0, z0 * 1.8], [x, 0, z1 + (z0 > 0 ? 0.15 : -0.1)], 0, t1, t), z0 > 0 ? -Math.PI / 2 : Math.PI / 2, t, { walk: t < t1 ? 0.45 : 0, seed: i, swings: [t1 + 10, t1 + 34] }));
        hero(c, W, -0.7, acts(t, [[0, SOW0], [5, SOW1], [14, SOW1], [30, STAND]]), { rings: 6 });
        return;
      }
      const W = [-3.6, 0, 0.4], tp = 112, sx = mixN(-1.4, 5.0, smooth(14, 96, t)), S = [sx, 0, 0], r = 2.0, hot = (x, t0 = 0) => { let a = 0; for (let q = 14; q <= Math.min(t, 100); q += 2) if (Math.abs(mixN(-1.4, 5.0, smooth(14, 96, q)) - x) < r) a = Math.max(a, q); return a; };
      const first = x => { for (let q = 14; q <= 100; q++) if (Math.abs(mixN(-1.4, 5.0, smooth(14, 96, q)) - x) < r - 0.2) return q; return 200; };
      const bring = x => { const q = first(x); return t < q ? 0.35 + 0.1 * smooth(0, 30, t) : Math.min(3, 0.45 + 2.55 * easeOut(clamp((t - q) / 12, 0, 1))); };
      // the Sunspot, in Sunborn's gold: a shaft of light and the bright ground under it
      const son = smooth(12, 18, t) * (1 - smooth(100, 108, t)); if (son > 0) { if (c.glow()) { c.disc([S[0], 0.03, S[2]], UP, r, [1, 0.78, 0.34], 0.42 * son, 0.12 * son); c.ring([S[0], 0.04, S[2]], UP, r - 0.14, 0.14, 0, TAU, [1, 0.93, 0.72], 0.75 * son); for (let i = 0; i < 24; i++) { const a = i / 24 * TAU, b = (i + 1) / 24 * TAU, p = q => [S[0] + r * Math.cos(q), 0.02, S[2] + r * Math.sin(q)], u = q => [S[0] - 1.6 + 1.1 * r * Math.cos(q), 9, S[2] + 1.1 * r * Math.sin(q)]; c.quad(p(a), p(b), u(b), u(a), [1, 0.78, 0.34], 0.14 * son, 0.14 * son, 0, 0); } } }
      const die = smooth(tp + 2, tp + 15, t), wt = smooth(tp + 14, tp + 34, t);
      if (die < 1) hedge(c, SUNH, { age: () => bring(0.1), dead: die });
      tree(c, [2.9, 0, -1.7], bring(2.9), { h: 4.2, crown: 1.9, r: 0.36, seed: 8, bloom: RIPE(bring(2.9)) * (1 - smooth(tp, tp + 4, t)), dead: wt, keep: 1 - 0.8 * wt });
      const E = foe(c, walkTo([8.6, 0, 0.9], [4.6, 0, 0.9], 0, 96, t), Math.PI, t, { walk: t < 96 ? 0.35 : 0, hits: [[tp + 2, 2.4, true]], dir: [1, 0, 0.2], lift: 0.9 }), n = bodyWay(E.yaw, E.pose, [1, 0.25, 0.35]), at = onBody(E.p, E.yaw, E.pose, [2.2 * PX, 18 * PX, 2.6 * PX]); if (t < tp + 2) burr(c, at, n, bring(4.9), { s: 1.45 }); burst(c, at, n, tp + 2, t, { s: 1.35, n: 28 });
      foe(c, walkTo([7, 0, -1.4], [3.2, 0, -0.9], 10, 104, t), Math.PI, t, { walk: t < 104 ? 0.35 : 0, seed: 3, hits: [[tp + 11, 0.4, true]], dir: [0.4, 0, 1], over: 9, lift: 0.1 }); foe(c, walkTo([6, 0, 1.6], [1.25, 0, 1.3], 0, 84, t), Math.PI, t, { walk: t < 84 ? 0.4 : 0, seed: 5, hits: [[tp + 1, 3.0, true]], dir: norm([1, 0, 0.3]), lift: 0.9 });
      if (t > tp - 26) crop(c, [2.9, 4.0, -1.7], [[3.2, 0, -0.9]], tp + 3, t, 20, 1.7);
      if (t >= tp) { volley(c, SUNH, [1, 0, 0], tp + 1, t, { n: 40 }); for (let i = 0; i < 5; i++) puff(c, SUNH.canes[i * 2].P.at(2.6), tp + 1, t, { seed: i + 2, n: 10, out: 1.4 }); }
      hero(c, W, 0, acts(t, [[0, STAND], [100, STAND], [107, PICK0], [109, PICK0], [113, PICK1], [130, PICK1], [142, STAND]]), { rings: 6 });
      K.figure(c, 'ally', [-3.9, 0, -1.7], 0.1, { ...STAND, raiseR: 1.5 * son + 0.1, raiseL: 1.4 * son });
    },
  });

  const ASHY = (x, z) => 0.17 + 0.09 * hash(x * 3 + 60, z * 5 + 70);
  scene({
    id: 'ash', name: 'Burnt land comes back', kind: 'What stays', length: 190, night: false, ground: false,
    cam: { target: [0.8, 1.0, -0.4], yaw: LOOK + 0.4, pitch: 0.4, dist: 12.6 },
    about: 'The flare burned the land from one end to the other. Wherever something of yours ripens, the ground round it comes back: ash to earth, earth to grass, and then flowers. That stays, after the plants have withered. So does a farm\'s next harvest. A fight you had in the ash is a green place now, and people will know who was here.',
    beats: [[0, 'Burnt, as far as you can see'], [10, 'A hedge, in ash. It grows fastest here of all'], [48, 'It ripens, and the ground under it turns to earth'], [70, 'Then grass, then flowers'], [84, 'A row of wheat somebody lost comes up again'], [130, 'The plants wither'], [150, 'The green stays']],
    build: ['Only ash and scorched ground change, back to what they were: never somebody\'s floor, wall or path', 'It spreads a block at a time from the plant outward, on the server, so it\'s the same for everyone', 'It asks the same question a player\'s hand would: may you build here? If not, nothing changes'],
    stage(c) {
      if (!c.solid()) return;
      for (let x = -24; x < 24; x++) for (let z = -24; z < 24; z++) { const k = ASHY(x, z); c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], [k * 1.06, k, k * 0.95], 1); }
      for (let i = -24; i < 24; i++) for (const f of [[[i, 0, -24], [i + 1, 0, -24], [i + 1, -1, -24], [i, -1, -24]], [[i + 1, 0, 24], [i, 0, 24], [i, -1, 24], [i + 1, -1, 24]], [[-24, 0, i + 1], [-24, 0, i], [-24, -1, i], [-24, -1, i + 1]], [[24, 0, i], [24, 0, i + 1], [24, -1, i + 1], [24, -1, i]]]) c.litFace(f[0], f[1], f[2], f[3], [0.16, 0.13, 0.11], 1);
      // what the fire left: trunks, and a farm with a fence
      for (const [x, z, h, y] of [[-7, -7, 3.4, 0.2], [6.5, -8.5, 4.2, 0.9], [10, -3, 2.6, 0.4], [-10, 2, 3, 0.1], [1.5, -11, 3.8, 0.5]]) { c.box([x, h / 2, z], 0.3, h / 2, 0.3, y, 0, 0.05, [0.07, 0.06, 0.06], 1); c.box([x + 0.5, h * 0.75, z], 0.6, 0.1, 0.1, y, 0, 0.5, [0.07, 0.06, 0.06], 1); }
      for (let i = 0; i < 6; i++) { c.box([2.5 + i, 0.5, -4.4], 0.08, 0.5, 0.08, 0, 0, 0, [0.2, 0.15, 0.11], 1); if (i < 5 && i !== 3) c.box([3 + i, 0.75, -4.4], 0.5, 0.06, 0.05, 0, 0, i === 1 ? 0.12 : 0, [0.2, 0.15, 0.11], 1); }
      for (let x = 3; x < 8; x++) for (let z = -4; z < -1; z++) c.box([x + 0.5, 0.01, z + 0.5], 0.47, 0.02, 0.47, 0, 0, 0, mul([0.2, 0.15, 0.12], 0.9 + 0.2 * hash(x, z + 9)), 1);
    },
    draw(c, t) {
      const H = ASHH, dead = smooth(128, 150, t), T = [4.0, 0, 1.6], aH = q => aged(t, 12 + Math.abs(q.s - 2.6) * 0.8, 4.2), aT = aged(t, 26, 4.0), srcs = [[H.HP.at(0.6), 48], [H.HP.at(2.6), 46], [H.HP.at(4.6), 48], [T, 66]];
      if (c.solid()) for (let x = -7; x < 11; x++) for (let z = -7; z < 7; z++) {
        let e = -1; for (const [p, t0] of srcs) { const d = Math.hypot(x + 0.5 - p[0], z + 0.5 - p[2]); if (d < 4.6 + 0.8 * hash(x, z)) e = Math.max(e, t - t0 - d * 9 - 5 * hash(x + 3, z)); } if (e <= 0) continue;
        const farm = x >= 3 && x < 8 && z >= -4 && z < -1, k = 0.88 + 0.16 * hash(x * 31 + 7, z * 17 + 3), ash = mul([1.06, 1, 0.95], ASHY(x, z)), y = 0.012 + 0.012 * smooth(0, 6, e), up = 0.05 * Math.sin(Math.PI * clamp(e / 10, 0, 1));
        const col = farm ? mixc([0.2, 0.15, 0.12], [0.32, 0.2, 0.12], smooth(0, 10, e)) : mixc(mixc(ash, mul(DIRT, k), smooth(0, 9, e)), mul(GRASS, k), smooth(12, 24, e));
        c.litFace([x, y + up, z], [x, y + up, z + 1], [x + 1, y + up, z + 1], [x + 1, y + up, z], col, 1);
        if (farm) { const g = smooth(12, 60, e); for (let j = 0; j < 5; j++) { const p = [x + 0.15 + 0.7 * hash(x + j, z), y, z + 0.15 + 0.7 * hash(z + j, x + 5)], h = 0.85 * g * (0.85 + 0.25 * hash(j, x)), cc = own(c, mixc(LEAF_L, rgb(0xd8b04a), smooth(0.7, 1, g))); if (h > 0.05) { tri(c, add(p, [0.03, 0, 0]), add(p, [-0.03, 0, 0]), add(p, [0.05 * Math.sin(t * 0.08 + x), h, 0]), cc, UP); tri(c, add(p, [0, 0, 0.03]), add(p, [0, 0, -0.03]), add(p, [0.05 * Math.sin(t * 0.08 + x), h, 0]), cc, UP); if (g > 0.75) c.box(add(p, [0.045 * Math.sin(t * 0.08 + x), h, 0]), 0.035, 0.1, 0.035, j, 0, 0, cc, 1); } } }
        else if (hash(x + 9, z + 21) < 0.62) { const g = smooth(20, 34, e), p = [x + 0.2 + 0.6 * hash(x, z + 2), y, z + 0.2 + 0.6 * hash(z, x + 2)], h = (0.2 + 0.2 * hash(x, z + 5)) * g; if (g > 0.05) { if (hash(x, z) < 0.42) { c.box(add(p, [0, h * 0.6, 0]), 0.014, h * 0.6, 0.014, 0, 0, 0, own(c, LEAF), 1); flower(c, add(p, [0, h * 1.2, 0]), [0.15, 1, 0.1], 0.14, smooth(26, 42, e), x + z); } else for (let j = 0; j < 4; j++) { const q = j * 1.6 + x, dd = norm([Math.cos(q) * 0.4, 1, Math.sin(q) * 0.4]), s = [-Math.sin(q) * 0.035, 0, Math.cos(q) * 0.035]; tri(c, add(p, s), sub(p, s), add(p, mul(dd, h * 1.3)), own(c, j % 2 ? LEAF : LEAF_L), UP); } } }
      }
      for (let i = 0; i < 8; i++) promise(c, H.HP.at((i + 0.5) / 8 * H.HP.len), 8, 17, t, i, 1.6); promise(c, T, 21, 30, t, 1, 2);
      if (dead < 1) hedge(c, H, { age: aH, dead }); if (dead < 1) tree(c, T, aT, { h: 3.9, crown: 1.8, r: 0.34, seed: 12, dead, keep: 1 - dead, bloom: RIPE(aT) * (1 - dead), X: dead > 0.6 ? p => [p[0], p[1] * (1 - easeIn((dead - 0.6) / 0.4)), p[2]] : null });
      if (t > 126) { for (let i = 0; i < 5; i++) puff(c, H.canes[i * 2].P.at(2.6), 128, t, { seed: i, n: 8, out: 1.2, life: 60 }); puff(c, add(T, [0, 3.6, 0]), 130, t, { n: 24, out: 1.9, life: 58 }); }
      // ash still coming down, away from the green
      if (c.solid()) for (let i = 0; i < 40; i++) { const y = 6 - ((t * 0.035 + hash(i, 1) * 6) % 6); c.box([-11 + 22 * hash(i, 2) + 0.4 * Math.sin(t * 0.05 + i), y, -10 + 14 * hash(i, 3)], 0.03, 0.012, 0.03, i + t * 0.05, i, 0, [0.42, 0.41, 0.4], 1); }
      const W = [-3.4, 0, 0.9]; hero(c, t < 150 ? W : walkTo(W, [-0.6, 0, 1.7], 152, 182, t), 0.02, { ...acts(t, [[0, { ...STAND, headPitch: 0.25 }], [5, SOW0], [10, SOW1], [17, STAND], [20, SOW0], [25, SOW1], [36, STAND], [60, { ...STAND, headPitch: 0.35 }], [150, STAND]]), ...(t > 152 && t < 182 ? { legR: 0.45 * Math.sin(t * 0.45), legL: -0.45 * Math.sin(t * 0.45) } : {}) }, { rings: 6 });
      friendAt(c, walkTo([9.5, 0, -0.6], [6.4, 0, -0.5], 96, 128, t), t < 128 ? Math.PI : -1.9 - 0.3 * smooth(128, 140, t), { ...mixPose(STAND, { ...STAND, headPitch: 0.4, raiseR: 0.7, lean: 0.12 }, smooth(130, 146, t)), ...(t > 96 && t < 128 ? { legR: 0.45 * Math.sin(t * 0.45), legL: -0.45 * Math.sin(t * 0.45) } : {}) });
    },
  });
  const ASHH = mkHedge(mkPath([[-0.3, 0, -2.5], [-0.4, 0, 0], [-0.2, 0, 2.7]]), { seed: 26, per: 2.1 });


  // the helpers reactions.js draws this power with
  (K.parts = K.parts || {}).overgrowth = { LEAF, LEAF_L, LEAF_D, BARK, PINK, PINK_L, DEAD, mkPath, moved, turnAbout, tube, leaf, flower, petal, puff, seedling, thorn, stem, ageOf, aged, fed, burr, burst, mkHedge, hedge, volley, coilPath, wound, tree, fruit, meadow, mend, soil, acts, hero, handOf, friendAt, foe, shot, shade, STAND, SOW0, SOW1, REACH, HAUL, PICK0, PICK1, KNEEL, SPREAD, own };
  window.SKETCHES = { power: 'Overgrowth', scenes, fit: 1.6 };
}
