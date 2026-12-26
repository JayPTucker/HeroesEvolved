// Shade's effect sketches (docs/shade.md). Everything Shade draws follows five rules, so it reads as one power:
//  1. Ink is your shadow, midnight blue is where a shadow is deep enough to go into, moonlight is the edge that faces the
//     light. No other colours but the player's own.
//  2. Flat where it lies, a body where it stands. On the ground it is as soft as a real shadow, with the ground showing
//     through its edge; what gets up is round and dark, the light lies on it, and its foot melts into the ground. Never smoke.
//  3. Hands and people, never blobs. What reaches, holds and strikes is a hand; what moves is a person's outline.
//  4. Every shadow in the scene is a real one: thrown by the body that casts it, away from the light that is there.
//  5. The shadow moves first. The body does it a moment later, and so does whoever it is done to.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, mv, mm, rotX, rotY, rotZ, PX } = K;
  // people who have lost their shadow (Shadowless, Cut Loose), and townsfolk
  const grey = (s, k) => Object.fromEntries(Object.entries(s).map(([n, c]) => { const l = (c[0] + c[1] + c[2]) / 3; return [n, mixc(mul([l, l, l * 1.06], 0.95), c, k)]; }));
  K.SKIN.shadowless = grey(K.SKIN.hero, 0.08); K.SKIN.greyzombie = grey(K.SKIN.zombie, 0.08);
  K.SKIN.villager = { skin: rgb(0xb98b6a), hair: rgb(0x8d6448), shirt: rgb(0x6b4a34), trim: rgb(0x6b4a34), legs: rgb(0x5a3f2c), shoe: rgb(0x3a2a1e) };

  // ---------------------------------------------------------------- palette (one per power)
  const INK = [0.012, 0.014, 0.034], DEEP = rgb(0x1d2c70), MOON = rgb(0xf4ebcf);
  // the world's own: an ordinary shadow, and lamplight on grass
  const PLAIN = [0.012, 0.026, 0.05], STONE = rgb(0x7d7d80), WOOD = rgb(0x5b4127), PLANK = rgb(0x9a7748), LEAF = rgb(0x3f7a33), FLAME = [1, 0.62, 0.22], EMBER = rgb(0x8a3a12);

  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const chest = (p, y = 1.2) => [p[0], p[1] + y, p[2]];
  const mixN = (a, b, k) => a + (b - a) * k;
  const vn = (seed, x) => { const i = Math.floor(x), f = x - i, k = f * f * (3 - 2 * f); return hash(seed, i) * (1 - k) + hash(seed, i + 1) * k; };
  const bump = (t, a, b, c, d) => smooth(a, b, t) * (1 - smooth(c, d, t));
  function vq(c, p, col, al) {
    c.v(p[0], col[0], al[0]); c.v(p[1], col[1], al[1]); c.v(p[2], col[2], al[2]);
    c.v(p[0], col[0], al[0]); c.v(p[2], col[2], al[2]); c.v(p[3], col[3], al[3]);
  }

  // ---------------------------------------------------------------- flat shapes: polygons in (u, v), filled in rows
  // A shape is a list of polygons [[u, v], ...] that may overlap: rows() joins them, so a see-through shadow never darkens
  // twice where an arm crosses a body. fill() lays the rows on anything: map(u, v) says where on the ground, up a wall or
  // along a sheet that is peeling up.
  function hull(pts) {
    pts = pts.slice().sort((a, b) => a[0] - b[0] || a[1] - b[1]);
    const x = (o, a, b) => (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]), lo = [], hi = [];
    for (const p of pts) { while (lo.length > 1 && x(lo[lo.length - 2], lo[lo.length - 1], p) <= 1e-9) lo.pop(); lo.push(p); }
    for (const p of pts.reverse()) { while (hi.length > 1 && x(hi[hi.length - 2], hi[hi.length - 1], p) <= 1e-9) hi.pop(); hi.push(p); }
    lo.pop(); hi.pop(); return lo.concat(hi);
  }
  function rows(polys, step = 0.07, max = 110) {
    let a = 1e9, b = -1e9;
    for (const q of polys) for (const p of q) { a = Math.min(a, p[1]); b = Math.max(b, p[1]); }
    const n = clamp(Math.ceil((b - a) / step), 2, max), at = v => {
      const all = [];
      for (const q of polys) {
        const xs = [];
        for (let i = 0; i < q.length; i++) { const p = q[i], r = q[(i + 1) % q.length]; if ((p[1] <= v) !== (r[1] <= v)) xs.push(p[0] + (r[0] - p[0]) * (v - p[1]) / (r[1] - p[1])); }
        xs.sort((m, k) => m - k);
        for (let i = 0; i + 1 < xs.length; i += 2) all.push([xs[i], xs[i + 1]]);
      }
      all.sort((m, k) => m[0] - k[0]);
      const out = [];
      for (const s of all) { const l = out[out.length - 1]; if (l && s[0] <= l[1] + 0.004) l[1] = Math.max(l[1], s[1]); else out.push([s[0], s[1]]); }
      return out;
    };
    const R = [];
    for (let i = 0; i < n; i++) {
      const v0 = a + (b - a) * i / n, v1 = a + (b - a) * (i + 1) / n, e = (v1 - v0) * 0.002, A = at(v0 + e), B = at(v1 - e);
      if (A.length === B.length && A.every((s, j) => Math.max(s[0], B[j][0]) < Math.min(s[1], B[j][1]))) A.forEach((s, j) => R.push([v0, v1, s[0], s[1], B[j][0], B[j][1]]));
      else for (const s of at((v0 + v1) / 2)) R.push([v0, v1, s[0], s[1], s[0], s[1]]);
    }
    R.across = at; return R;
  }
  /** The rows of A with those of B cut out of them, for a film. */
  function less(A, B) {
    const R = A.slice();
    R.across = v => { let out = A.across(v); for (const [m, n] of B.across(v)) out = out.flatMap(([a, b]) => n <= a || m >= b ? [[a, b]] : [[a, m], [n, b]].filter(q => q[1] - q[0] > 1e-4)); return out; };
    return R;
  }
  const val = (f, u, v) => typeof f === 'function' ? f(u, v) : f;
  function fill(c, R, map, col, a, du = 0, dv = 0, wide = 9) {
    if (typeof a === 'number' && a <= 0.003) return;
    for (const [v0, v1, a0, a1, b0, b1] of R) {
      const n = Math.max(1, Math.ceil(Math.max(a1 - a0, b1 - b0) / wide));
      for (let i = 0; i < n; i++) {
        const k0 = i / n, k1 = (i + 1) / n, q = [[mixN(a0, a1, k0), v0], [mixN(a0, a1, k1), v0], [mixN(b0, b1, k1), v1], [mixN(b0, b1, k0), v1]];
        vq(c, q.map(p => map(p[0] + du, p[1] + dv)), q.map(p => val(col, p[0], p[1])), q.map(p => val(a, p[0], p[1])));
      }
    }
  }
  // ---------------------------------------------------------------- the film: how every shadow is drawn
  // A shape is painted into a small picture of its own first and only then laid down, so its edge can be as soft as a real
  // shadow's: sharp where it is touching what throws it, wider and wider the further out it falls. A picture holds, texel by
  // texel, how much light is gone (its alpha) and what is left of it (its colour): nothing in the middle, the blue of the sky
  // in the half light round the edge, and moonlight just inside the side that faces the light, when something is happening.
  const TILE = 176, BIG = 400, HARD = new Float32Array(BIG * BIG), SOFT = new Float32Array(BIG * BIG), WIDE = new Float32Array(BIG * BIG), SUMS = new Float32Array(BIG + 1);
  /** One way of a blur whose width changes along the shape: every line has its own (rad, in texels). */
  function blur(src, dst, n, lines, step, line, rad) {
    for (let j = 0; j < lines; j++) {
      const o = j * line;
      SUMS[0] = 0; for (let i = 0; i < n; i++) SUMS[i + 1] = SUMS[i] + src[o + i * step];
      for (let i = 0; i < n; i++) {
        const r = rad(i, j), x0 = Math.max(0, i + 0.5 - r), x1 = Math.min(n, i + 0.5 + r), a = x0 | 0, b = Math.min(n - 1, x1 | 0);
        dst[o + i * step] = (SUMS[b] + (SUMS[b + 1] - SUMS[b]) * (x1 - b) - SUMS[a] - (SUMS[a + 1] - SUMS[a]) * (x0 - a)) / (2 * r);
      }
    }
  }
  /**
   * Paints rows into a picture. o: soft(v) (how wide its edge is there, in blocks), rim (how much moonlight), rimAt(u, v),
   * w (how wide that is), du/dv (which way the light is), deep(u, v) (0 to 1: how blue inside), dark (how much light it takes),
   * lit(u, v) (0 to 1: light lying on it, where it is no shadow on the ground but the hide of something).
   */
  function paint(R, o) {
    let u0 = 1e9, u1 = -1e9, v0 = 1e9, v1 = -1e9;
    for (const r of R) { u0 = Math.min(u0, r[2], r[4]); u1 = Math.max(u1, r[3], r[5]); v0 = Math.min(v0, r[0]); v1 = Math.max(v1, r[1]); }
    if (!(u1 > u0) || !(v1 > v0)) return null;
    const soft = typeof o.soft === 'function' ? o.soft : () => o.soft, halo = o.halo || 0, pad = Math.max(soft(v0), soft((v0 + v1) / 2), soft(v1), halo) * 1.6 + 0.03;
    u0 -= pad; u1 += pad; v0 -= pad; v1 += pad;
    // one that is kept is worth more texels than one that is painted again every frame
    const most = o.key ? BIG : o.most || TILE, px = Math.max(o.fine || 0.012, (u1 - u0) / most, (v1 - v0) / most), W = Math.min(most, Math.ceil((u1 - u0) / px)), H = Math.min(most, Math.ceil((v1 - v0) / px));
    HARD.fill(0, 0, W * H);
    // how much of every texel the shape covers: two lines a row, exact along each
    const add = (at, m0, m1) => {
      const x0 = (m0 - u0) / px, x1 = (m1 - u0) / px, i0 = Math.max(0, x0 | 0), i1 = Math.min(W - 1, x1 | 0);
      if (i0 >= i1) { HARD[at + i0] += (x1 - x0) / 2; return; }
      HARD[at + i0] += (i0 + 1 - x0) / 2; for (let i = i0 + 1; i < i1; i++) HARD[at + i] += 0.5; HARD[at + i1] += (x1 - i1) / 2;
    };
    if (R.across) for (let k = 0; k < H * 2; k++) for (const [m, n] of R.across(v0 + (k + 0.5) / 2 * px)) add((k >> 1) * W, m, n);
    else for (const [a, b, a0, a1, b0, b1] of R) for (let k = Math.max(0, Math.ceil((a - v0) / px * 2 - 0.5)), e = Math.min(H * 2 - 1, Math.floor((b - v0) / px * 2 - 0.5 - 1e-6)); k <= e; k++) { const f = b - a < 1e-9 ? 0 : clamp((v0 + (k + 0.5) / 2 * px - a) / (b - a), 0, 1); add((k >> 1) * W, mixN(a0, b0, f), mixN(a1, b1, f)); }
    const rad = new Float32Array(H); for (let j = 0; j < H; j++) rad[j] = Math.max(0.8, soft(v0 + (j + 0.5) * px) / px * 0.62);
    for (let n = 0; n < 2; n++) { blur(HARD, SOFT, W, H, 1, W, (i, j) => rad[j]); blur(SOFT, HARD, H, W, W, 1, i => rad[i]); }
    // the dark round it: a thing with no light in it takes a little from the air beside it too
    if (halo) { const r = halo / px; blur(HARD, SOFT, W, H, 1, W, () => r); blur(SOFT, WIDE, H, W, W, 1, () => r); blur(WIDE, SOFT, W, H, 1, W, () => r); blur(SOFT, WIDE, H, W, W, 1, () => r); }
    const out = new Uint8Array(W * H * 4), l = Math.hypot(o.du, o.dv) || 1, away = Math.max(1.6, o.w / px), lu = o.du / l * away, lv = o.dv / l * away, dark = o.dark == null ? 1 : o.dark;
    const at = (i, j) => { if (i < 0 || j < 0 || i >= W - 1 || j >= H - 1) return 0; const a = i | 0, b = j | 0, x = i - a, y = j - b, q = b * W + a; return (HARD[q] * (1 - x) + HARD[q + 1] * x) * (1 - y) + (HARD[q + W] * (1 - x) + HARD[q + W + 1] * x) * y; };
    // what changes slowly over it is worked out on a coarse grid
    const G = 12, coarse = f => { if (typeof f !== 'function') return () => f || 0; const g = new Float32Array((G + 1) ** 2); for (let j = 0; j <= G; j++) for (let i = 0; i <= G; i++) g[j * (G + 1) + i] = clamp(f(u0 + (u1 - u0) * i / G, v0 + (v1 - v0) * j / G), 0, 1); return (i, j) => { const x = i / W * G, y = j / H * G, a = x | 0, b = y | 0, m = x - a, n = y - b, q = b * (G + 1) + a; return (g[q] * (1 - m) + g[q + 1] * m) * (1 - n) + (g[q + G + 1] * (1 - m) + g[q + G + 2] * m) * n; }; };
    const deep = coarse(o.deep), lit = o.lit && coarse(o.lit), rimAt = o.rimAt ? coarse(o.rimAt) : () => 1, base = o.ink || INK, SKY = mul(o.sky || HALF, o.dim || 1), LOW = mul(DEEP, o.dim || 1);
    for (let j = 0, q = 0, m = 0; j < H; j++) for (let i = 0; i < W; i++, q += 4, m++) {
      const s = Math.min(1, HARD[m]), g = o.rim > 0 && s > 0.02 ? clamp(s - at(i + lu, j + lv), 0, 1) ** 1.4 * smooth(0.3, 0.8, s) * o.rim * rimAt(i, j) : 0, half = 4 * s * (1 - s), d = deep(i, j) * s;
      for (let k = 0; k < 3; k++) out[q + k] = 255 * mixN(mixN(mixN(base[k], LOW[k], d), SKY[k], half * (o.blue == null ? 0.55 : o.blue)), MOON[k], g);
      if (lit) { const x = lit(i, j) * s * 255 * (o.dim || 1); out[q] = Math.min(255, out[q] + 0.15 * x); out[q + 1] = Math.min(255, out[q + 1] + 0.16 * x); out[q + 2] = Math.min(255, out[q + 2] + 0.2 * x); }
      out[q + 3] = 255 * (halo ? 1 - (1 - s * dark) * (1 - 0.42 * WIDE[m]) : s * mixN(dark, 1, g));
    }
    return { W, H, u0, v0, u1: u0 + W * px, v1: v0 + H * px, out };
  }
  const HALF = [0.05, 0.085, 0.21], KEPT = new Map();
  /** Lays a painted shape down: map(u, v) says where, a how much of it there is, and wide how finely it has to bend. key: a shape that stays the same is painted once. */
  function film(c, R, map, o) {
    if (!c.soft() || !R.length || typeof o.a === 'number' && o.a <= 0.01) return;
    // no finer than the eye can see from there: small and far, or nearly edge on, a fine edge would only glitter
    let u0 = 1e9, u1 = -1e9, fine = o.fine || 0.012;
    for (const r of R) { u0 = Math.min(u0, r[2]); u1 = Math.max(u1, r[3]); }
    if (c.cam) {
      const um = (u0 + u1) / 2, vm = (R[0][0] + R[R.length - 1][1]) / 2, q = map(um, vm), a = sub(map(um + 0.02, vm), q), b = sub(map(um, vm + 0.02), q), n = cross(a, b), to = sub(c.cam, q), far = len(to), big = Math.max(0.05, Math.sqrt(len(n)) / 0.02);
      fine = Math.max(fine, far * 0.0016 / big / clamp(Math.abs(dot(n, to)) / Math.max(1e-9, len(n) * far), 0.35, 1));
    }
    const step = Math.max(0, Math.round(Math.log2(fine / (o.fine || 0.012)))), dim = c.daylight > 0.7 ? 1 : 0.6, key = o.key && o.key + '|' + step + '|' + dim; // no shadow is brighter than the night it lies in
    let p = key && KEPT.get(key);
    if (!p) { p = paint(R, { ...o, dim, fine: key ? (o.fine || 0.012) * 2 ** step : fine }); if (!p) return; if (key) { if (KEPT.size > 160) KEPT.clear(); KEPT.set(key, p); } }
    const nu = clamp(Math.ceil((p.u1 - p.u0) / (o.wide || 0.3)), 1, 26), nv = clamp(Math.ceil((p.v1 - p.v0) / (o.tall || 0.09)), 1, 70), P = [], A = [], v = [];
    for (let j = 0; j <= nv; j++) for (let i = 0; i <= nu; i++) { const u = mixN(p.u0, p.u1, i / nu), w = mixN(p.v0, p.v1, j / nv); P.push(map(u, w)); A.push(val(o.a == null ? 1 : o.a, u, w)); }
    const put = (i, j) => { const q = j * (nu + 1) + i, x = P[q]; v.push(x[0], x[1], x[2], i / nu, j / nv, A[q]); };
    for (let j = 0; j < nv; j++) for (let i = 0; i < nu; i++) { put(i, j); put(i + 1, j); put(i + 1, j + 1); put(i, j); put(i + 1, j + 1); put(i, j + 1); }
    (c.films = c.films || []).push({ at: c.out.soft.n, p, v: new Float32Array(v) });
  }
  // ---------------------------------------------------------------- the body: what a shadow has once it gets up
  // On the ground a shadow is flat. Standing, a flat one is a card, whatever its edge is like, so it gets a body: bones, each
  // thicker or thinner at its two ends, run together into one dark thing. It is drawn as thick dark in the air would be: nothing
  // gets through the middle, a little through the edge, and at the root it comes apart into the ground it got up from. The
  // light it stands in lies on it as on anything else, faintly, and that is what tells a palm from a cut-out of one.
  const NOISE = (() => { const n = 64, a = new Float32Array(n * n), h = (x, y, m, s) => hash(((x % m) + m) % m + 57 * (((y % m) + m) % m), s); const oct = (x, y, m, s) => { const g = x * m / n, k = y * m / n, i = Math.floor(g), j = Math.floor(k), e = smooth(0, 1, g - i), f = smooth(0, 1, k - j); return (h(i, j, m, s) * (1 - e) + h(i + 1, j, m, s) * e) * (1 - f) + (h(i, j + 1, m, s) * (1 - e) + h(i + 1, j + 1, m, s) * e) * f; }; for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) a[y * n + x] = oct(x, y, 8, 3) * 0.6 + oct(x, y, 16, 7) * 0.28 + oct(x, y, 32, 11) * 0.12; return a; })();
  const noise = (x, y) => { x = ((x % 1) + 1) % 1 * 64; y = ((y % 1) + 1) % 1 * 64; const i = x | 0, j = y | 0, a = x - i, b = y - j, I = (i + 1) & 63, J = (j + 1) & 63; return (NOISE[j * 64 + i] * (1 - a) + NOISE[j * 64 + I] * a) * (1 - b) + (NOISE[J * 64 + i] * (1 - a) + NOISE[J * 64 + I] * a) * b; };
  let LIT = { dir: norm([-0.6, 0.6, -0.5]) }; // the light the last shadow on the ground was thrown by
  const NXS = new Float32Array(BIG * BIG), NYS = new Float32Array(BIG * BIG), NZS = new Float32Array(BIG * BIG), DEEPS = new Float32Array(BIG * BIG), FLOW = new Float32Array(BIG * BIG), LAMPS = new Float32Array(BIG * BIG), WHOSE = new Float32Array(BIG * BIG);
  /**
   * bones: [{ a, b, r, q, s, e, d }]: from a to b in the world, r and q how thick at each, s and e how soft at each (as a part of
   * that), d how much of it there is. o: a (all of it), ground (the height it comes out of; null: nowhere), melt (how far up it
   * is still coming apart), rim (how much light on its edge), light, most, fine.
   */
  function dark(c, bones, o = {}) {
    if (!c.soft() || !bones.length || o.a != null && o.a <= 0.01) return;
    const lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9];
    for (const B of bones) for (let k = 0; k < 3; k++) { lo[k] = Math.min(lo[k], B.a[k] - B.r, B.b[k] - B.q); hi[k] = Math.max(hi[k], B.a[k] + B.r, B.b[k] + B.q); }
    const mid = mul(add(lo, hi), 0.5), to = sub(mid, c.cam), Z = len(to), f = mul(to, 1 / Z), r = norm(cross(f, UP)), u = cross(r, f);
    const put = (p, rad) => { const q = sub(p, c.cam), z = Math.max(0.05, dot(q, f)), k = Z / z; return [dot(q, r) * k, dot(q, u) * k, z, rad * k]; };
    const P = bones.map(B => ({ B, A: put(B.a, B.r), E: put(B.b, B.q) }));
    let x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
    for (const { B, A, E } of P) for (const [q, s] of [[A, B.s], [E, B.e]]) { const w = q[3] * (1 + s) + 0.02; x0 = Math.min(x0, q[0] - w); x1 = Math.max(x1, q[0] + w); y0 = Math.min(y0, q[1] - w); y1 = Math.max(y1, q[1] + w); }
    const most = o.most || 300, px = Math.max(o.fine || 0.008, (x1 - x0) / most, (y1 - y0) / most, Z * 0.0015), W = Math.max(2, Math.min(most, Math.ceil((x1 - x0) / px))), H = Math.max(2, Math.min(most, Math.ceil((y1 - y0) / px))), N = W * H, t = c.time();
    HARD.fill(0, 0, N); DEEPS.fill(1e6, 0, N);
    for (let n = 0; n < P.length; n++) {
      const { B, A, E } = P[n], dx = E[0] - A[0], dy = E[1] - A[1], dz = E[2] - A[2], l2 = Math.max(1e-9, dx * dx + dy * dy), flat = Math.sqrt(l2), long = Math.hypot(flat, dz), lean = dz / long, sn = Math.max(0.05, flat / long), d = B.d == null ? 1 : B.d, lit = B.lit || 0, seed = Math.fround((B.n == null ? n : B.n) * 0.37), from = B.v || 0;
      const wa = A[3] * (1 + B.s) + px, we = E[3] * (1 + B.e) + px, i0 = Math.max(0, Math.floor((Math.min(A[0] - wa, E[0] - we) - x0) / px)), i1 = Math.min(W - 1, Math.ceil((Math.max(A[0] + wa, E[0] + we) - x0) / px)), j0 = Math.max(0, Math.floor((Math.min(A[1] - wa, E[1] - we) - y0) / px)), j1 = Math.min(H - 1, Math.ceil((Math.max(A[1] + wa, E[1] + we) - y0) / px));
      for (let j = j0; j <= j1; j++) for (let i = i0; i <= i1; i++) {
        const X = x0 + (i + 0.5) * px - A[0], Y = y0 + (j + 0.5) * px - A[1];
        let k = clamp((X * dx + Y * dy) / l2, 0, 1), R = A[3] + (E[3] - A[3]) * k, ex = X - dx * k, ey = Y - dy * k, m = Math.sqrt(ex * ex + ey * ey), q = m / R;
        const sf = B.s + (B.e - B.s) * k;
        if (q > 1 + sf + px / R) continue;
        // it frays where it is soft, and the fraying runs along it
        const side = (X * dy - Y * dx) / flat / R, along = from + k * long, g = noise(side * 0.3 + seed, along * 0.32 - t * 0.0035 + seed * 1.7), soft = Math.max(sf, px / R * 0.9);
        const al = d * (1 - smooth(1 - soft, 1 + soft * 0.9, q + (g - 0.5) * 2.2 * sf));
        if (al <= 0.003) continue;
        // where the eye meets it: on its side, or on the round of one of its ends
        let nx, ny, nz, z; const hh = Math.sqrt(Math.max(0, 1 - q * q)) * R, back = k - hh / sn * lean / long;
        if (back >= 0 && back <= 1) { nx = X - dx * back; ny = Y - dy * back; z = A[2] + dz * back; const w = Math.sqrt(Math.max(1e-6, R * R - 0)); nx /= w; ny /= w; nz = Math.sqrt(Math.max(0, 1 - Math.min(1, nx * nx + ny * ny))); z -= nz * R; }
        else { const e = back > 1 ? 1 : 0, cx = X - dx * e, cy = Y - dy * e, Q = e ? E[3] : A[3], w = Math.min(1, Math.sqrt(cx * cx + cy * cy) / Q), l = Math.max(1e-6, Math.sqrt(cx * cx + cy * cy)); nx = cx / l * w; ny = cy / l * w; nz = Math.sqrt(1 - w * w); z = A[2] + dz * e - nz * Q; }
        const at = j * W + i, a0 = HARD[at];
        if (a0 <= 0.003) { HARD[at] = al; DEEPS[at] = z; NXS[at] = nx; NYS[at] = ny; NZS[at] = nz; FLOW[at] = g; LAMPS[at] = lit; WHOSE[at] = seed; continue; }
        // run together: near the seam they are one, further off the nearer hides the other as far as there is any of it
        const run = (WHOSE[at] === seed ? 0.14 : 0.75) * Math.min(R, 0.3), front = clamp(0.5 + (DEEPS[at] - z) / (2 * run), 0, 1), w2 = al * (front + (1 - front) * (1 - a0)), w1 = a0 * (1 - front + front * (1 - al)), w = Math.max(1e-5, w1 + w2), b = w2 / w;
        DEEPS[at] = DEEPS[at] * (1 - b) + z * b; NXS[at] = NXS[at] * (1 - b) + nx * b; NYS[at] = NYS[at] * (1 - b) + ny * b; NZS[at] = NZS[at] * (1 - b) + nz * b; FLOW[at] = FLOW[at] * (1 - b) + g * b; LAMPS[at] = LAMPS[at] * (1 - b) + lit * b;
        HARD[at] = WHOSE[at] === seed ? Math.max(a0, al) : 1 - (1 - a0) * (1 - al); if (b > 0.5) WHOSE[at] = seed;
      }
    }
    // the light on it: from where the sun is, a breath of sky from above, and a thin line where it turns away
    const L = o.light || LIT, ld = L.dir ? L.dir : norm(sub(L.at, mid)), lx = dot(ld, r), ly = dot(ld, u), lz = -dot(ld, f), day = c.daylight > 0.7, rim = o.rim == null ? 1 : o.rim, SUNNY = day ? [0.125, 0.13, 0.16] : L.at ? [0.15, 0.105, 0.07] : [0.05, 0.06, 0.1], SKYISH = day ? [0.03, 0.042, 0.088] : [0.012, 0.018, 0.045];
    const ground = o.ground === undefined ? 0 : o.ground, melt = o.melt == null ? 0.3 : o.melt, out = new Uint8Array(N * 4);
    for (let j = 0, m = 0, q = 0; j < H; j++) for (let i = 0; i < W; i++, m++, q += 4) {
      let a = HARD[m], out_ = 1; if (a <= 0.003) continue;
      const z = DEEPS[m];
      if (ground != null) { const h = c.cam[1] + (f[1] * Z + u[1] * (y0 + (j + 0.5) * px) + r[1] * (x0 + (i + 0.5) * px)) * z / Z - ground; const x = h + (FLOW[m] - 0.5) * melt * 1.3; a *= smooth(-0.03, melt, x); out_ = smooth(0, melt * 2.2, x); }
      let nx = NXS[m] + (FLOW[m] - 0.5) * 0.5, ny = NYS[m], nz = NZS[m]; const l = 1 / Math.max(1e-4, Math.sqrt(nx * nx + ny * ny + nz * nz)); nx *= l; ny *= l; nz *= l;
      const face = nx * lx + ny * ly + nz * lz, sun = Math.max(0, face) ** 1.3 * (0.4 + 1.2 * FLOW[m]), up = (0.5 + 0.5 * (ny * u[1] - nz * f[1])) ** 2 * (0.5 + FLOW[m]), edge = (1 - nz) ** 4 * smooth(-0.15, 0.6, nx * lx + ny * ly) * (1 - 0.7 * smooth(0.8, 1, HARD[m])) * rim;
      const eye = LAMPS[m]; for (let k = 0; k < 3; k++) out[q + k] = 255 * Math.min(1, MOON[k] * eye + INK[k] * 0.7 + (SUNNY[k] * sun + SKYISH[k] * up + MOON[k] * (day ? 0.3 : 0.5) * edge) * out_);
      out[q + 3] = 255 * a;
    }
    // laid on a net that bends to its front, so whatever is nearer or further is before or behind it
    const nu = clamp(Math.ceil(W / 7), 1, 40), nv = clamp(Math.ceil(H / 7), 1, 60), D = new Float32Array((nu + 1) * (nv + 1)), on = new Uint8Array(D.length);
    for (let j = 0; j <= nv; j++) for (let i = 0; i <= nu; i++) { const x = Math.min(W - 1, Math.round(i / nu * W)), y = Math.min(H - 1, Math.round(j / nv * H)); let w = 0, z = 0; for (let b = -3; b <= 3; b += 3) for (let a = -3; a <= 3; a += 3) { const X = x + a, Y = y + b; if (X < 0 || Y < 0 || X >= W || Y >= H) continue; const h = HARD[Y * W + X]; w += h; z += h * DEEPS[Y * W + X]; } const k = j * (nu + 1) + i; if (w > 0.05) { D[k] = z / w; on[k] = 1; } }
    for (let n = 0, left = 1; n < 60 && left; n++) { left = 0; const was = on.slice(); for (let j = 0; j <= nv; j++) for (let i = 0; i <= nu; i++) { const k = j * (nu + 1) + i; if (was[k]) continue; let w = 0, z = 0; for (const [a, b] of [[-1, 0], [1, 0], [0, -1], [0, 1]]) { const I = i + a, J = j + b; if (I < 0 || J < 0 || I > nu || J > nv) continue; const h = J * (nu + 1) + I; if (was[h]) { w++; z += D[h]; } } if (w) { D[k] = z / w; on[k] = 1; } else left = 1; } }
    const v = [], X1 = x0 + W * px, Y1 = y0 + H * px, al = o.a == null ? 1 : o.a, pt = (i, j) => { const x = mixN(x0, X1, i / nu), y = mixN(y0, Y1, j / nv), k = D[j * (nu + 1) + i] / Z; v.push(c.cam[0] + (f[0] * Z + r[0] * x + u[0] * y) * k, c.cam[1] + (f[1] * Z + r[1] * x + u[1] * y) * k, c.cam[2] + (f[2] * Z + r[2] * x + u[2] * y) * k, i / nu, j / nv, al); };
    for (let j = 0; j < nv; j++) for (let i = 0; i < nu; i++) { pt(i, j); pt(i + 1, j); pt(i + 1, j + 1); pt(i, j); pt(i + 1, j + 1); pt(i, j + 1); }
    (c.films = c.films || []).push({ at: c.out.soft.n, p: { W, H, out }, v: new Float32Array(v) });
  }
  /** A run of bones through points: r a list of how thick at each, s how soft at each. */
  const chain = (pts, r, s, d = 1, n = 0) => { const out = []; let v = 0; for (let i = 0; i + 1 < pts.length; i++) { out.push({ a: pts[i], b: pts[i + 1], r: r[i], q: r[i + 1], s: Array.isArray(s) ? s[i] : s, e: Array.isArray(s) ? s[i + 1] : s, d, n, v }); v += len(sub(pts[i + 1], pts[i])); } return out; };
  /** One great finger along v: thick at the joints, and a point at the end of it. */
  const digit = (long, r0, r1) => { const n = 10; const pts = Array.from({ length: n + 1 }, (_, i) => [0, long * i / n, 0]); return chain(pts, pts.map((_, i) => { const x = i / n; return mixN(r0, r1, x) * (1 + 0.2 * Math.exp(-(((x - 0.42) / 0.09) ** 2)) + 0.18 * Math.exp(-(((x - 0.72) / 0.07) ** 2))) * (i === n ? 0.25 : i === n - 1 ? 0.8 : 1); }), pts.map((_, i) => mixN(0.8, 0.12, smooth(0, 0.5, i / n)))); };
  /** Bones given in (u, v, w) laid over a map: w is how far they stand off it. */
  function onto(m, bones) {
    const put = p => { const q = m(p[0], p[1]); if (!p[2]) return q; const a = sub(m(p[0] + 0.03, p[1]), m(p[0] - 0.03, p[1])), b = sub(m(p[0], p[1] + 0.03), m(p[0], p[1] - 0.03)), n = cross(a, b); return add(q, mul(n, p[2] / Math.max(1e-6, len(n)))); };
    return bones.map(B => ({ ...B, a: put(B.a), b: put(B.b) }));
  }
  /** A hand and the arm it is on in (u, v, w), wrist at v = 0: for a map that does the bending. arm: how far down it goes, and how thick that is at its two ends. */
  function handBones(open, long, side, wrist, size = 1, shut = 0.5, thick = [0.105, 0.16], soft = 0.8) {
    const B = grasp([0, 0, 0], [side, 0, 0], [0, 1, 0], [0, 0, 1], size, open, shut, long), n = Math.max(3, Math.ceil(wrist / size * 6)), pts = Array.from({ length: n + 1 }, (_, i) => [0, -wrist * (1 - i / n), 0]);
    return [...chain(pts, pts.map((_, i) => size * mixN(0.075, thick[0], Math.sin(Math.PI * clamp(1.15 - i / n * 0.95, 0, 1))) + (thick[1] - 0.075 * size) * (1 - i / n) ** 3), pts.map((_, i) => mixN(soft, 0.16, smooth(0, 0.8, i / n)))), ...B];
  }
  /**
   * What stands where somebody's shadow lay, with nobody in it: their own body, box by box, but round, longer in the leg, and with
   * hands that are too long. up: 0 (still flat on the ground, along lie) to 1 (standing).
   */
  function risen(c, kind, at, yaw, pose, o = {}) {
    if (!c.soft()) return;
    const k = o.k || 1, up = o.up == null ? 1 : o.up, an = up * 1.52, lie = o.lie || fwd(yaw + Math.PI), tall = o.tall == null ? 0.26 : o.tall, B = [];
    const put = ([x, y, z]) => { y = y < 0.75 ? y * (1 + tall / 0.75) : y + tall; const h = y * k * Math.sin(an), l = y * k * Math.cos(an); return [at[0] + x * k + lie[0] * l, (at[1] || 0) + h, at[2] + z * k + lie[2] * l]; };
    const low = at[1] || 0, soft = p => 0.16 + 0.75 * clamp(1 - (p[1] - low) / (0.6 * k), 0, 1), heart = [0, 1.1, 0], man = !(kind in BEASTS), parts = [];
    const run = (P, r, n) => { const q = P.map(put); B.push(...chain(q, r.map(x => x * k), q.map(soft), 1, n)); }, mid = (a, b, x = 0.5) => lerp(a, b, x);
    bodyBoxes(kind, [0, 0, 0], yaw, pose).forEach(([m, h, M]) => {
      const ax = [0, 1, 2].sort((a, b) => h[b] - h[a]), [L, W, T] = ax.map(i => h[i]); if (T < 0.07 || L < 0.1) return;
      const dir = i => mv(M, [0, 1, 2].map(j => j === i ? 1 : 0)), up = i => { const d = dir(i); return d[1] < 0 ? mul(d, -1) : d; }; parts.push({ m, L, W, T, dl: dir(ax[0]), dw: dir(ax[1]), up: L / T < 1.3 ? up([0, 1, 2].reduce((a, b) => Math.abs(dir(b)[1]) > Math.abs(dir(a)[1]) ? b : a)) : up(ax[0]) });
    });
    const limbs = parts.filter(p => p.L / p.T > 2 && p.W / p.T < 1.35 && p.L > 0.3), head = parts.find(p => p.L / p.T < 1.3 && p.L > 0.2), chest = parts.find(p => p.W / p.T > 1.35 && p.L > 0.3);
    if (man && head && chest && limbs.length > 3) {
      // a person: a long narrow head on a neck, shoulders that slope, a waist, and legs that run out before they get to the ground
      const u = chest.up, w = chest.dw, on = (y, x = 0) => add(chest.m, add(mul(u, y), mul(w, x))), hd = y => add(head.m, mul(head.up, y)), neck = on(0.4);
      run([hd(0.12), hd(-0.02), hd(-0.16), hd(-0.25), neck, on(0.27)], [0.145, 0.168, 0.125, 0.085, 0.09, 0.16], 1);
      for (const x of [0.105, -0.105]) run([on(0.24, x), on(0.08, x * 0.95), on(-0.16, x * 0.62), on(-0.36, x * 0.85)], [0.15, 0.155, 0.115, 0.125], 2);
      for (const p of limbs) {
        const a = add(p.m, mul(p.dl, p.L)), b = sub(p.m, mul(p.dl, p.L)), [near, far] = dist(a, on(0)) < dist(b, on(0)) ? [a, b] : [b, a], arm = dist(near, on(0.34)) < dist(near, on(-0.38)), thin = p.T / 0.125;
        if (arm) run([neck, mid(neck, near, 0.72), mid(near, far, 0.1), mid(near, far, 0.45), mid(near, far, 0.75), far], [0.1, 0.115, 0.108 * thin, 0.082 * thin, 0.07 * thin, 0.052 * thin], 3);
        else run([on(-0.28, dot(sub(near, chest.m), w) * 0.8), mid(near, far, 0.12), mid(near, far, 0.42), mid(near, far, 0.7), far], [0.13, 0.128 * thin, 0.095 * thin, 0.075 * thin, 0.035 * thin], 4);
      }
      // and what hangs off it: torn edges with nothing holding them, that swing after it
      const f = norm(cross(w, u)), tt = c.time();
      for (let i = 0; i < 9; i++) { const g = i / 9 * TAU + 0.3, x = Math.cos(g), z = Math.sin(g), out = add(mul(w, x * 0.15), mul(f, z * 0.09)), sw = 0.05 * Math.sin(tt * 0.11 + i * 1.7), y0 = -0.2 - 0.06 * (i % 3), long = 0.42 + 0.3 * hash(17, i), P = y => add(add(on(0), mul(u, y0)), add(mul(out, 1 + 0.75 * y), [sw * y * y, -long * y, sw * y * y])); run([P(0), P(0.35), P(0.7), P(1)], [0.075, 0.07, 0.045, 0.01], 20 + i); }
    } else parts.forEach(({ m, L, W, T, dl, dw }, n) => {
      const bone = (p, q, a, b) => { p = put(p); q = put(q); B.push({ a: p, b: q, r: a * k, q: b * k, s: soft(p), e: soft(q), n }); };
      if (W / T > 1.35) { const many = Math.round(W / T) + 1; for (let i = 0; i < many; i++) { const x = mixN(-1, 1, i / (many - 1)) * (W - T * 0.8); bone(add(m, add(mul(dw, x), mul(dl, -L + T * 0.7))), add(m, add(mul(dw, x), mul(dl, L - T * 0.7))), T, T); } return; }
      const e = L - T * 0.6, a = add(m, mul(dl, -e)), b = add(m, mul(dl, e)), far = dist(b, heart) > dist(a, heart), q = Math.sqrt(W * T), w = L > T * 1.6 ? 0.58 : 0.95; bone(far ? a : b, far ? b : a, q * 0.98, q * w);
    });
    if (o.hands !== 0 && !(kind in BEASTS)) for (const sd of [1, -1]) {
      const h = K.hand([0, 0, 0], yaw, pose, sd), side = [-Math.sin(yaw) * sd * 0.35, 22 * PX, Math.cos(yaw) * sd * 0.35], a = put(side), b = put(h), way = norm(sub(b, a)), f = fwd(yaw), out = norm(cross(way, norm(cross(f, way)))), face = norm(cross(out, way));
      B.push(...grasp(sub(b, mul(way, 0.1 * k)), mul(norm(cross(way, face)), 1), way, mul(out, -1), 0.56 * k * (o.hands || 1), 0.55, 0.7, 1.25));
    }
    const a = o.a == null ? 1 : o.a; if (o.seat !== 0) seated(c, B, at, 0.42 * k, { a: a * up });
    dark(c, B, { a, ground: at[1] || 0, melt: 0.5 * k, rim: o.rim, most: o.most || 340 });
  }
  /** What darkens the ground where a body comes out of it, and the shadow it throws in its turn. */
  function seated(c, bones, at, r, o = {}) {
    const a = o.a == null ? 1 : o.a, L = o.light || LIT, k = [];
    film(c, rows([Array.from({ length: 24 }, (_, i) => { const g = i / 24 * TAU, q = r * (1 + 0.1 * Math.sin(g * 3 + 1)); return [q * Math.cos(g), q * Math.sin(g)]; })], r / 8), (u, v) => [at[0] + u, (at[1] || 0) + 0.02, at[2] + v], { a: 1, soft: r * 0.8, dark: 0.85 * a, rim: 0, w: 0.1, du: 1, dv: 0, deep: 0.1, fine: 0.02 });
    if (o.throws === 0) return;
    const [al, ac] = falls(L, at), y0 = at[1] || 0, on = p => { const q = cast(L, [p[0], Math.max(0, p[1] - y0), p[2]]), d = [q[0] - at[0], 0, q[1] - at[2]], v = dot(d, al), w = dot(d, ac), g = Math.hypot(v, w), m = g > 9 ? 9 / g : 1; return [w * m, v * m]; };
    for (const B of bones) if ((B.d == null ? 1 : B.d) > 0.6) { const p = on(B.a), q = on(B.b); k.push(hull([...Array.from({ length: 8 }, (_, i) => [p[0] + B.r * Math.cos(i / 8 * TAU), p[1] + B.r * Math.sin(i / 8 * TAU)]), ...Array.from({ length: 8 }, (_, i) => [q[0] + B.q * Math.cos(i / 8 * TAU), q[1] + B.q * Math.sin(i / 8 * TAU)])])); }
    film(c, rows(k, 0.08), (u, v) => [at[0] + ac[0] * u + al[0] * v, y0 + 0.018, at[2] + ac[2] * u + al[2] * v], { a: a * (o.throws == null ? 1 : o.throws), soft: fallen(0.05, 0.07, 0.3), dark: c.daylight > 0.7 ? 0.42 : L.at ? 0.5 : 0.3, rim: 0, w: 0.1, du: 1, dv: 0, blue: 0.5, deep: 0, ink: PLAIN, fine: 0.022 });
  }

  // the kit's renderer, taught to lay the pictures between its own triangles, in the order they were asked for
  if (!K.filmed) {
    K.filmed = true;
    const VS = 'attribute vec3 p; attribute vec3 t; uniform mat4 m; uniform vec3 off; varying vec3 vt; varying float vd; void main(){ vec3 q = p - off; vt = t; vd = length(q); gl_Position = m * vec4(q, 1.0); }';
    const FS = 'precision mediump float; varying vec3 vt; varying float vd; uniform sampler2D s; uniform vec2 haze; void main(){ vec4 c = texture2D(s, vt.xy); gl_FragColor = vec4(c.rgb, c.a * vt.z * (1.0 - clamp((vd - haze.x) / haze.y, 0.0, 1.0))); }';
    const P = K.Renderer.prototype, drawCanvas = P.drawCanvas, upload = P.upload;
    P.films = function (films, off) {
      const gl = this.gl, was = this.pr, m = gl.getUniform(was, gl.getUniformLocation(was, 'm')), haze = gl.getUniform(was, gl.getUniformLocation(was, 'haze'));
      if (!this.fp) {
        const pr = this.fp = gl.createProgram();
        for (const [type, src] of [[gl.VERTEX_SHADER, VS], [gl.FRAGMENT_SHADER, FS]]) { const x = gl.createShader(type); gl.shaderSource(x, src); gl.compileShader(x); if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(x)); gl.attachShader(pr, x); }
        gl.linkProgram(pr); this.fb = gl.createBuffer(); this.ft = gl.createTexture();
      }
      const pr = this.fp, A = gl.getAttribLocation(pr, 'p'), T = gl.getAttribLocation(pr, 't');
      gl.useProgram(pr); gl.uniformMatrix4fv(gl.getUniformLocation(pr, 'm'), false, m); gl.uniform2fv(gl.getUniformLocation(pr, 'haze'), haze); gl.uniform3fv(gl.getUniformLocation(pr, 'off'), off);
      gl.bindBuffer(gl.ARRAY_BUFFER, this.fb); gl.enableVertexAttribArray(A); gl.enableVertexAttribArray(T);
      gl.vertexAttribPointer(A, 3, gl.FLOAT, false, 24, 0); gl.vertexAttribPointer(T, 3, gl.FLOAT, false, 24, 12);
      gl.bindTexture(gl.TEXTURE_2D, this.ft);
      for (const [k, x] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, x);
      for (const f of films) { gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, f.p.W, f.p.H, 0, gl.RGBA, gl.UNSIGNED_BYTE, f.p.out); gl.bufferData(gl.ARRAY_BUFFER, f.v, gl.DYNAMIC_DRAW); gl.drawArrays(gl.TRIANGLES, 0, f.v.length / 6); }
      gl.disableVertexAttribArray(A); gl.disableVertexAttribArray(T); gl.useProgram(was);
    };
    P.upload = function (draw, ...rest) { let films = []; const out = upload.call(this, c => { c.films = films; draw(c); }, ...rest); out.films = films; return out; };
    P.drawCanvas = function (c, pass) {
      if (pass !== 'soft') return drawCanvas.call(this, c, pass);
      const stage = c.inLand ? this.land : this.statics, films = c.films || [], buf = c.out.soft, all = buf.n, a = buf.a;
      if (stage && stage.films && stage.films.length) this.films(stage.films, c.cam);
      let from = 0;
      const upTo = n => { if (n > from) { buf.a = a.subarray(from, n); buf.n = n - from; drawCanvas.call(this, c, pass); from = n; } };
      for (let i = 0; i < films.length;) { let j = i; while (j < films.length && films[j].at === films[i].at) j++; upTo(films[i].at); this.films(films.slice(i, j), c.cam); i = j; }
      upTo(all); buf.a = a; buf.n = all; c.films = [];
    };
  }

  /**
   * Rule 1: a flat piece of Shade's own shadow: more light gone than any shadow should take, and its edge as soft as the
   * light makes it. o: a (how much of it there is), rim (how much moonlight is on its edge), du/dv (which way the light is, in
   * the shape's own directions), deep(u, v) (0 to 1: how blue), soft (how wide its edge is: a number, or by v), wide (cut
   * across, for a map that bends sideways), key (a shape that stays the same).
   */
  function ink(c, R, map, o = {}) {
    if (!c.soft()) return;
    const deep = o.deep, k = typeof deep === 'number' ? deep : (u, v) => 0.75 * clamp(val(deep || 0.1, u, v), 0, 1);
    film(c, R, map, { a: o.a == null ? 1 : o.a, soft: o.soft == null ? 0.03 : o.soft, rim: (o.rim == null ? 0.85 : o.rim) * 0.8, rimAt: o.rimAt, lit: o.lit, halo: o.halo, w: o.w == null ? 0.07 : o.w, du: o.du == null ? 0.8 : o.du, dv: o.dv == null ? -0.6 : o.dv, deep: k, dark: o.body == null ? 0.88 : o.body, wide: o.wide, tall: o.tall, most: o.most, key: o.key && o.key + '|' + (o.rim == null ? 0.85 : o.rim) + '|' + o.du + '|' + o.dv, fine: o.fine });
  }
  /** How a person of shadow stands: sharp, with the light down one side, and running out into the ground at the feet. */
  const STAND = { rim: 0.8, w: 0.04, dv: 0.5, soft: v => 0.012 + 0.09 * (1 - smooth(0, 0.7, v)), halo: 0.14, a: (u, v) => smooth(-0.12, 0.3, v), deep: (u, v) => 0.08 + 0.85 * (1 - smooth(0, 1.5, v)), fine: 0.012 };
  /** A shape that has got up on its own: a beast, a limb, a blade. The same, and it runs out into the ground it stands on. */
  const RISEN = { rim: 0.7, w: 0.034, soft: v => 0.013 + 0.1 * (1 - smooth(0, 0.6, v)), halo: 0.14, a: (u, v) => smooth(-0.12, 0.35, v), deep: (u, v) => 0.05 + 0.6 * (1 - smooth(0, 1.3, v)), fine: 0.012 };
  /** A place in the ground deep enough to go into: black, and blue a long way down in the middle. */
  const DEPTH = { rim: 0.3, w: 0.12, soft: 0.2, deep: (u, v) => 1.15 - 1.5 * Math.hypot(u, v), fine: 0.018 };
  /** o.a times what a preset fades by itself. */
  const faded = (o, a) => ({ ...o, a: typeof o.a === 'function' ? (u, v) => a * o.a(u, v) : a });
  /** How wide the edge of a shadow is v blocks out from the feet that throw it. */
  const fallen = (near, per, most) => v => Math.min(most, near + per * Math.max(0, v));

  // ---------------------------------------------------------------- light, and the shadows it really throws (rule 4)
  const SUN = (az, el) => ({ dir: [Math.cos(az) * Math.cos(el), Math.sin(el), Math.sin(az) * Math.cos(el)] });
  const LAMP = (x, y, z) => ({ at: [x, y, z] });
  /** Where on the ground the shadow of point p falls. */
  function cast(L, p) {
    if (L.dir) { const k = p[1] / Math.max(0.04, L.dir[1]); return [p[0] - L.dir[0] * k, p[2] - L.dir[2] * k]; }
    const h = L.at[1], k = h / Math.max(h - p[1], h * 0.11);
    return [L.at[0] + (p[0] - L.at[0]) * k, L.at[2] + (p[2] - L.at[2]) * k];
  }
  const corners = (at, h, M) => Array.from({ length: 8 }, (_, i) => add(at, mv(M, [(i & 1 ? 1 : -1) * h[0], (i & 2 ? 1 : -1) * h[1], (i & 4 ? 1 : -1) * h[2]])));
  /** Which way a shadow from this light falls at p: [along it, across it] on the ground. */
  function falls(L, p) {
    LIT = L;
    const d = L.dir ? [-L.dir[0], 0, -L.dir[2]] : [p[0] - L.at[0], 0, p[2] - L.at[2]], a = len(d) < 1e-3 ? [1, 0, 0] : norm(d);
    return [a, [-a[2], 0, a[0]]];
  }
  /** What draw() would draw, as boxes [middle, half sizes, turn], so that anything made of boxes can throw its real shadow. */
  const boxesOf = draw => { const out = []; draw({ solid: () => true, boxM: (at, h, M) => out.push([at, h, M]), box: (at, x, y, z, yaw = 0) => out.push([at, [x, y, z], rotY(-yaw)]) }); return out; };
  const bodyBoxes = (kind, pos, yaw, pose) => boxesOf(c => kind in BEASTS ? BEASTS[kind](c, pos, yaw, pose) : K.figure(c, kind, pos, yaw, pose));
  /** The outline a body throws on the ground, in (across, along) from its feet. */
  function outline(kind, pos, yaw, pose, L, grow = 0) {
    const [al, ac] = falls(L, pos), put = q => { const d = [q[0] - pos[0], 0, q[1] - pos[2]], v = dot(d, al), r = Math.hypot(v, dot(d, ac)); const k = r > 17 ? 17 / r : 1; return [dot(d, ac) * k, v * k]; };
    const polys = bodyBoxes(kind, pos, yaw, pose).map(([at, h, M]) => hull(corners(at, h.map(x => x + grow), M).map(p => put(cast(L, [p[0], Math.max(0, p[1]), p[2]])))));
    return { polys, al, ac, map: (u, v) => [pos[0] + ac[0] * u + al[0] * v, 0.02, pos[2] + ac[2] * u + al[2] * v] };
  }
  /** A body's own outline at its full length, feet at v = 0: for shadows that go off or stand up by themselves. */
  const man = (pose, yaw = 0, grow = 0) => outline('hero', [0, 0, 0], yaw, pose, SUN(Math.PI, Math.PI / 4), grow).polys;
  /** The hands at the ends of a flat person's arms, with fingers. */
  const handsOf = (pose, yaw, k, open = 0.55) => [1, -1].map(s => { const h = K.hand([0, 0, 0], yaw, pose, s), side = [-Math.sin(yaw) * s * 0.35, 0, Math.cos(yaw) * s * 0.35], a = [side[2], side[0] + 22 * PX], b = [h[2], h[0] + h[1]], d = Math.atan2(b[0] - a[0], b[1] - a[1]); return move(handShape(open, 1.2, s), b[0] - Math.sin(d) * 0.1, b[1] - Math.cos(d) * 0.1, k, d); }).flat();
  /** A shadow that has got up: the same person, longer in the leg, with hands that are too long. yaw: which way it is turned (0: facing us). */
  function stood(pose, yaw = 0.6, hands = 1, kind = 'hero') {
    const long = ([u, v]) => [u, v < 0.75 ? v * 1.35 : v + 0.26], polys = outline(kind, [0, 0, 0], yaw, pose, SUN(Math.PI, Math.PI / 4)).polys;
    if (hands > 0.05) polys.push(...handsOf(pose, yaw, 0.62 * hands));
    return polys.map(q => q.map(long));
  }
  /** An ordinary shadow. hot: how much its edge lights up, because Shade has hold of it. */
  function plain(c, kind, pos, yaw, pose, L, o = {}) {
    if (!c.soft()) return;
    const S = outline(kind, pos, yaw, pose, L), R = rows(S.polys, 0.08), far = L.at ? 15 : 99, hot = clamp(o.hot || 0, 0, 1);
    film(c, R, S.map, { a: (u, v) => (o.a == null ? 1 : o.a) * (1 - smooth(far * 0.45, far, v)), soft: fallen(0.03, 0.075, L.at ? 0.5 : 0.24), dark: mixN(c.daylight > 0.7 ? 0.52 : L.at ? 0.72 : 0.55, 0.93, hot), rim: 0.6 * hot, w: 0.055, du: 0.8, dv: -0.6, blue: 0.5, deep: 0.25 * hot, ink: PLAIN, fine: 0.018 });
  }
  /** Shade's own shadow of a body: darker than a shadow should be, and it only shows its moonlit edge when it is up to something (o.rim). */
  function own(c, kind, pos, yaw, pose, L, o = {}) {
    if (!c.soft()) return;
    const S = outline(kind, pos, yaw, pose, L);
    ink(c, rows(S.polys, 0.075), S.map, Object.assign({ deep: (u, v) => 0.12 + smooth(0.6, 4, v) * 0.4, soft: fallen(0.02, 0.06, 0.2), rim: 0.28, du: 0.75, dv: -0.65, fine: 0.016 }, o));
  }
  /** The shadows of scenery, from its boxes [middle, half sizes], joined into one. */
  function shades(c, boxes, L, a) {
    if (!c.soft()) return;
    const polys = boxes.map(([at, h]) => hull(corners(at, h, K.I3).map(p => cast(L, [p[0], Math.max(0, p[1]), p[2]]))));
    film(c, rows(polys, 0.1, 260), (u, v) => [u, 0.012, v], { a: 1, soft: 0.16, dark: a == null ? 0.52 : a, rim: 0, w: 0.1, du: 1, dv: 0, blue: 0.5, deep: 0, ink: PLAIN, wide: 9, tall: 9 });
  }
  /** Lamplight lying on the ground, by night. k: how much of it there is. */
  function pool(c, at, r, k) {
    if (c.daylight > 0.7 || k <= 0.01) return;
    const N = 6, M = 40;
    if (c.soft()) for (let j = 0; j < N; j++) for (let i = 0; i < M; i++) {
      const f = x => (1 - x) ** 1.35 * 0.8 * k, p = (x, m) => [at[0] + Math.cos(m / M * TAU) * r * x, 0.006, at[2] + Math.sin(m / M * TAU) * r * x], a = j / N, b = (j + 1) / N, col = [0.62, 0.6, 0.27];
      c.quad(p(a, i), p(b, i), p(b, i + 1), p(a, i + 1), col, f(a), f(b), f(b), f(a));
    }
    if (c.glow()) c.glowAt([at[0], Math.max(at[1], 0.3), at[2]], 1.5, FLAME, 0.5 * k);
  }

  // ---------------------------------------------------------------- hands (rule 3)
  /** A straight finger, thick at its root: for whatever is one finger by itself. */
  const finger = (u, v, ang, L, w0, w1) => {
    const d = [Math.sin(ang), Math.cos(ang)], s = [d[1], -d[0]], P = (k, w) => [u + d[0] * L * k + s[0] * w, v + d[1] * L * k + s[1] * w], out = [P(0, -w0), P(0.45, -mixN(w0, w1, 0.35) * 1.02)];
    for (let i = 0; i <= 4; i++) { const a = Math.PI * i / 4, e = P(1, -Math.cos(a) * w1); out.push([e[0] + d[0] * Math.sin(a) * w1, e[1] + d[1] * Math.sin(a) * w1]); }
    out.push(P(0.45, mixN(w0, w1, 0.35) * 1.02), P(0, w0)); return out;
  };
  /** A finger with bones in it: three of them, each turned a little further than the last (curl), thicker at the joints and running out to a point. */
  const boned = (u, v, ang, L, w, curl) => {
    const l = [], r = [], N = 14, WIDE = x => w * (1 - 0.3 * x) * (1 + 0.13 * Math.exp(-(((x - 0.42) / 0.07) ** 2)) + 0.1 * Math.exp(-(((x - 0.72) / 0.06) ** 2)) - 0.1 * Math.exp(-(((x - 0.22) / 0.12) ** 2))) * Math.sqrt(Math.max(0, 1 - Math.max(0, (x - 0.8) / 0.2) ** 1.7));
    let x = u, y = v;
    for (let i = 0; i <= N; i++) {
      const k = i / N, a = ang + curl * (0.75 * smooth(0.34, 0.5, k) + 0.6 * smooth(0.64, 0.8, k)), q = WIDE(k);
      l.push([x - Math.cos(a) * q, y + Math.sin(a) * q]); r.unshift([x + Math.cos(a) * q, y - Math.sin(a) * q]);
      x += Math.sin(a) * L / N; y += Math.cos(a) * L / N;
    }
    return l.concat(r);
  };
  /** An open hand, wrist at v = 0, fingers along v, about 1.2 long. open: how far the fingers spread; long: how long they are. */
  function handShape(open = 0.5, long = 1, side = 1) {
    const s = x => x * side, f = 0.58 + 0.45 * long, c = 0.16 + 0.12 * open, q = side > 0 ? p => p : p => p.reverse();
    return [
      q([[-0.092, -0.04], [-0.1, 0.04], [-0.15, 0.12], [-0.2, 0.24], [-0.208, 0.38], [-0.2, 0.5], [-0.12, 0.545], [0, 0.555], [0.11, 0.535], [0.19, 0.47], [0.2, 0.34], [0.172, 0.18], [0.112, 0.05], [0.092, -0.04]].map(([u, v]) => [s(u), v])),
      boned(s(-0.15), 0.45, s(-0.26 * open - 0.03), 0.43 * f, 0.056, s(c)), boned(s(-0.052), 0.49, s(-0.085 * open), 0.53 * f, 0.058, s(c * 0.5)),
      boned(s(0.055), 0.485, s(0.1 * open + 0.01), 0.49 * f, 0.056, s(-c * 0.5)), boned(s(0.15), 0.42, s(0.32 * open + 0.03), 0.37 * f, 0.049, s(-c)),
      boned(s(-0.13), 0.16, s(-0.72 - 0.36 * open), 0.45 * f, 0.068, s(0.42)),
    ];
  }
  const move = (polys, du, dv, k = 1, turn = 0) => { const cs = Math.cos(turn), sn = Math.sin(turn); return polys.map(q => q.map(([u, v]) => [(u * cs + v * sn) * k + du, (-u * sn + v * cs) * k + dv])); };
  const HANDS = new Map();
  /** A hand's rows, kept: open and long are rounded so that a hand opening uses a few dozen shapes, not one a frame. */
  /** What a hand is on the end of, back to v = -wrist: narrow at the wrist, fuller below it, and wide where it comes out of the ground. */
  const forearm = wrist => { const l = [], r = []; for (let i = 0; i <= 10; i++) { const x = i / 10 * wrist, w = 0.093 + 0.035 * smooth(0, 0.5, x) + 0.03 * smooth(0.45, 1.1, x) + 0.16 * smooth(0.55, 1, i / 10) ** 2; l.push([-w, 0.01 - x]); r.unshift([w, 0.01 - x]); } return l.concat(r); };
  function handRows(open, long, side = 1, wrist = 0) {
    const key = [open, long, wrist].map(x => Math.round(x * 12)).join() + side;
    if (!HANDS.has(key)) { const p = handShape(Math.round(open * 12) / 12, Math.round(long * 12) / 12, side); if (wrist) p.push(forearm(wrist)); const R = rows(p, 0.03, 170); R.key = key; HANDS.set(key, R); }
    return HANDS.get(key);
  }
  /**
   * A sheet lying on the ground at its foot and standing up from it (rule 2): dir is the way it leans, bend(s) its angle to
   * the ground s blocks along (0 lying, a half turn folded right over). Returns map(u, v), v from the foot.
   */
  function sheet(at, dir, bend, long, n = 40) {
    const side = [-dir[2], 0, dir[0]], h = [0], y = [0];
    for (let i = 0; i < n; i++) { const a = bend((i + 0.5) / n * long); h.push(h[i] + Math.cos(a) * long / n); y.push(y[i] + Math.sin(a) * long / n); }
    return (u, v) => {
      const x = clamp(v / long, 0, 1) * n, i = Math.min(n - 1, Math.floor(x)), f = x - i, a = mixN(h[i], h[i + 1], f), b = mixN(y[i], y[i + 1], f), low = Math.min(0, v);
      return [at[0] + dir[0] * (a + low) + side[0] * u, at[1] + Math.max(0.025, b), at[2] + dir[2] * (a + low) + side[2] * u];
    };
  }
  /**
   * A hand peeling up out of the ground at `at`, leaning along dir, and closing. up: 0 (lying) to 1 (standing); shut: 0 open
   * to 1 closed over what is in front of it; size: blocks a hand's length.
   */
  function riser(c, at, dir, up, shut, size, o = {}) {
    if (!c.soft() || up <= 0.01) return;
    const wrist = o.wrist == null ? 1.1 : o.wrist, long = (wrist + 1.2) * size, k = smooth(0, 1, up);
    const bend = s => { const x = s / size, foot = smooth(0, 0.5, x) * (o.stand || 1.5) * k, over = smooth(wrist + 0.35, wrist + 1.05, x) * (0.35 + 1.9 * shut) * k; return foot + over; };
    const m = sheet(at, dir, bend, long), a = (o.a == null ? 1 : o.a) * smooth(0, 0.25, up), P = v => m(0, (v + wrist) * size), side = [-dir[2], 0, dir[0]], sd = o.side || 1;
    // the arm, up along its bend; then a palm, and fingers that carry the bend on, each joint its own share
    const open = o.open == null ? 0.8 - 0.4 * shut : o.open, w = 0.05, way = norm(sub(P(w), P(-w))), face = norm(cross(side, way)), hand = grasp(P(0), mul(side, sd), way, face, size, open, (0.35 + 1.9 * shut) * k, o.long || 1);
    const arm = []; for (let i = 0; i <= 7; i++) arm.push(P(-wrist * (1 - i / 7)));
    const th = arm.map((_, i) => { const x = i / 7; return size * (0.075 + 0.05 * Math.sin(Math.PI * clamp(x * 0.85 + 0.25, 0, 1)) + 0.2 * (1 - x) ** 5); });
    const B = [...chain(arm, th, arm.map((_, i) => mixN(0.75, 0.16, smooth(0, 0.8, i / 7)))), ...hand];
    seated(c, B, arm[0], 0.34 * size * k, { a });
    dark(c, B, { a, ground: arm[0][1] - 0.025, melt: 0.32 * size * Math.min(1, wrist), rim: o.rim });
  }
  /**
   * An open hand with bones in it, from the wrist at `at`: along the fingers way, the thumb toward -out, closing toward face.
   * open: how far it spreads; shut: how far each finger has turned in all, in radians; long: how long they are.
   */
  function grasp(at, out, way, face, size, open, shut, long) {
    const on = (p, x, y, z) => add(p, mul(add(add(mul(out, x), mul(way, y)), mul(face, z)), size)), B = [], f = 0.58 + 0.45 * long, put = (p, r, s, n) => B.push(...chain(p, r.map(q => q * size), s, 1, n));
    // turns further in with every joint, and out to its own side
    const finger = (x, y, z, dx, l, w, share, n, first = 0) => {
      const pts = [on(at, x, y, z)], r = [w], cut = [0.44, 0.31, 0.25]; let g = first, p = [x, y, z];
      cut.forEach((q, i) => { g += shut * share[i]; const h = l * f * q; for (const e of i === 2 ? [0.5, 1] : [1]) { const s = h * (i === 2 ? 0.5 : 1); p = [p[0] + Math.sin(dx) * Math.cos(g) * s, p[1] + Math.cos(dx) * Math.cos(g) * s, p[2] + Math.sin(g) * s]; pts.push(on(at, ...p)); r.push(w * [0.92, 0.76, 0.56, 0.16][pts.length - 2]); } });
      put(pts, r, 0.12, n);
    };
    const x = [-0.15, -0.052, 0.055, 0.15], y = [0.45, 0.49, 0.485, 0.42];
    x.forEach((q, i) => put([on(at, q * 0.42, 0.0, 0), on(at, q * 0.85, y[i] * 0.55, -0.012), on(at, q, y[i], 0)], [0.085, 0.082, 0.068], [0.16, 0.12, 0.12], i + 3));
    finger(x[0], y[0], 0, -0.26 * open - 0.03, 0.43, 0.056, [0.3, 0.42, 0.28], 11); finger(x[1], y[1], 0, -0.085 * open, 0.53, 0.058, [0.3, 0.42, 0.28], 12);
    finger(x[2], y[2], 0, 0.1 * open + 0.01, 0.49, 0.056, [0.32, 0.42, 0.26], 13); finger(x[3], y[3], 0, 0.32 * open + 0.03, 0.37, 0.049, [0.34, 0.42, 0.24], 14);
    put([on(at, -0.05, 0.06, 0.01), on(at, -0.13, 0.17, 0.04)], [0.08, 0.075], 0.14, 8);
    finger(-0.13, 0.17, 0.04, -0.72 - 0.36 * open, 0.45, 0.064, [0.16, 0.24, 0.2], 15, 0.25);
    return B;
  }
  /**
   * An arm of shadow reaching along the ground from one point to another, k of the way, with an open hand at its end (rule 5:
   * this is what everyone sees coming). o: w (its width at the shoulder), bow (how far it swings out), open, size.
   */
  function reach(c, a, b, k, o = {}) {
    if (!c.soft() || k <= 0.01) return;
    const size = o.size || 1.7, full = Math.hypot(b[0] - a[0], b[2] - a[2]), L = Math.max(0.25, full * k), d = norm([b[0] - a[0], 0, b[2] - a[2]]), s = [-d[2], 0, d[0]], w = o.w || 0.4, bow = o.bow || 0;
    const hand = 1.0 * size, arm = Math.max(0.05, L - hand), n = 18, l = [], r = [];
    // an arm and not a ribbon: full at the shoulder, thinner to the elbow, fuller again below it, and narrow at the wrist
    for (let i = 0; i <= n; i++) { const x = i / n, q = mixN(w * 0.8, 0.093 * size, smooth(0, 1, x)) + 0.07 * size * Math.exp(-(((x - 0.62) / 0.16) ** 2)) * Math.min(1, arm / 2.5) + 0.018 * Math.sin(x * 7 + c.time() * 0.22) * (1 - x); l.push([-q, arm * x]); r.unshift([q, arm * x]); }
    const polys = [l.concat(r), ...move(handShape(o.open == null ? 0.9 : o.open, o.long || 1.15, o.side || 1), 0, arm - 0.02, size)];
    const map = (u, v) => { const x = clamp(v / full, 0, 1), sw = bow * Math.sin(Math.PI * x); return [a[0] + d[0] * v + s[0] * (u + sw), 0.026, a[2] + d[2] * v + s[2] * (u + sw)]; };
    ink(c, rows(polys, 0.04, 170), map, { a: o.a == null ? 1 : o.a, soft: v => mixN(0.2, 0.016, smooth(0, Math.max(0.6, arm), v)), rim: o.rim == null ? 0.42 : o.rim, rimAt: (u, v) => smooth(arm * 0.7, arm + 0.3, v), w: 0.05, du: o.du == null ? 0.85 : o.du, dv: o.dv == null ? 0.3 : o.dv, deep: (u, v) => 0.1 + 0.4 * smooth(0, L, v), wide: 0.5, fine: 0.014 });
  }
  /** A crescent of moonlight across axis: thick in the middle, gone at its ends (the mark of a touch, and of every blow). */
  function crescent(c, at, axis, r, mid, span, w, a, col = MOON) {
    if (c.solid() || a <= 0.003) return;
    const b = basis(axis), n = 26, m = c.soft() ? 0.62 : 0.5, X = [-0.95, -0.42, -0.06, 0.32], Y = [0, 0.3, 1, 0];
    for (let i = 0; i < n; i++) {
      const e = [i, i + 1].map(j => { const x = j / n * 2 - 1, th = mid + x * span / 2, q = Math.sqrt(Math.max(0, 1 - x * x)), al = a * m * (1 - x * x) ** 0.7; return [X.map(k => on(at, b, th, r + w * q * k)), Y.map(k => k * al)]; });
      for (let k = 0; k < 3; k++) c.quad(e[0][0][k], e[0][0][k + 1], e[1][0][k + 1], e[1][0][k], col, e[0][1][k], e[0][1][k + 1], e[1][1][k + 1], e[1][1][k]);
    }
  }
  /** Every hit answers: a crescent sweeps through on the shadow's side, and scraps of ink come away and drift down like burnt paper. */
  function answer(c, at, dir, t0, t, size = 1, seed = 1, axis = null) {
    const e = t - t0;
    if (e < 0 || e > 34) return;
    const side = axis || norm(cross(dir, UP));
    if (e < 8) crescent(c, at, side, (0.6 + 0.05 * e) * size, mixN(-1.2, 1.5, easeOut(e / 6)), 2.5, 0.3 * size, (1 - e / 8) ** 1.4);
    if (c.glow() && e < 5) c.glowAt(at, 0.5 * size, MOON, 0.3 * (1 - e / 5));
    // bits of the shadow it hit, torn long the way they fly, curling, and gone before they come down
    if (c.soft()) {
      const B = [], gone = fade(e, 30, 0.5, 14);
      for (let i = 0; i < 13; i++) {
        const v = add(mul(dir, 0.03 + 0.1 * hash(seed, i)), [0.09 * (hash(seed, i + 20) - 0.5), 0.05 + 0.07 * hash(seed, i + 40), 0.09 * (hash(seed, i + 60) - 0.5)]), q = u => 1 - Math.exp(-u / 6), P = u => { const g = Math.max(0, u), p = add(at, [v[0] * 7 * q(g), v[1] * 9 * q(g) - 0.0022 * g * g, v[2] * 7 * q(g)]); p[1] = Math.max(0.05, p[1]); return p; };
        const w = (0.03 + 0.055 * hash(seed, i + 80)) * size * (1 - 0.6 * e / 34), d = sub(P(e + 0.6), P(e - 0.6)), way = len(d) < 1e-3 ? UP : norm(d), long = w * (2.2 + 26 * len(d)), g = i + e * 0.09, side = [Math.cos(g * 2.1), 0.3 * Math.sin(g * 3), Math.sin(g * 2.1)], m = P(e), on = x => add(add(m, mul(way, long * x)), mul(side, w * 1.1 * Math.cos(x * 1.5)));
        B.push(...chain([-1, -0.6, -0.2, 0.2, 0.55, 0.8].map(on), [0.08, 0.4, 0.75, 0.9, 0.65, 0.15].map(q => q * w), 0.7, 0.9 * gone, i * 3));
      }
      dark(c, B, { ground: null, rim: 0.7, most: 260 });
    }
  }
  /** One scrap of shadow going the way of v: long, thin, and with no edge anywhere. */
  function wisp(c, p, v, s, a, col = INK) {
    const e = c.camera ? c.camera() : c.cam, d = len(v) < 1e-4 ? UP : norm(v), w = cross(d, sub(e, p)), x = len(w) < 1e-4 ? [1, 0, 0] : norm(w), long = mul(d, s * 1.3 + Math.min(0.3, len(v) * 1.1)), wide = mul(x, s), n = 10, put = (i, k) => { const g = i / n * TAU; return add(p, add(mul(long, Math.cos(g) * k), mul(wide, Math.sin(g) * k))); };
    if (a <= 0.004) return;
    for (let i = 0; i < n; i++) { c.quad(p, p, put(i, 0.45), put(i + 1, 0.45), col, a, a, a * 0.75, a * 0.75); c.quad(put(i, 0.45), put(i, 1), put(i + 1, 1), put(i + 1, 0.45), col, a * 0.75, 0, 0, a * 0.75); }
  }

  // ---------------------------------------------------------------- the body
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble'];
  const mixPose = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = mixN(a[x] || 0, b[x] || 0, k); return r; };
  /** The pose at tick t from keys [[tick, pose], ...], each eased into the next. */
  function play(t, keys) {
    let i = 0; while (i + 1 < keys.length && t >= keys[i + 1][0]) i++;
    if (i + 1 >= keys.length) return Object.assign({}, keys[i][1]);
    return mixPose(keys[i][1], keys[i + 1][1], smooth(keys[i][0], keys[i + 1][0], t));
  }
  // Shade's four families of motion: low and still, the reach, the drop, and the snap
  const REST = { raiseR: 0.05, raiseL: 0.12, spreadR: 0.08, spreadL: 0.06, lean: 0.06, legR: 0.1, legL: -0.1, headPitch: 0.1 };
  const LOW = { raiseR: 0.5, raiseL: 0.35, spreadR: 0.15, spreadL: 0.3, lean: 0.55, legR: 0.55, legL: -0.6, headPitch: -0.45 };
  const REACH = { raiseR: 1.25, raiseL: -0.55, spreadR: 0.1, spreadL: 0.45, lean: 0.6, legR: 0.75, legL: -0.65, headPitch: -0.5 };
  const SNAP = { raiseR: 2.35, raiseL: -0.3, spreadR: 0.05, spreadL: 0.3, lean: 0.12, legR: 0.4, legL: -0.4, headPitch: -0.15 };
  const ZOM = { raiseR: 1.42, raiseL: 1.36 };

  /**
   * A foe: struck at each [tick, push, falls] along dir, looking where yaw(t) says. Draws it with its real shadow, which does
   * everything LEAD ticks before the body (rule 5). Returns where it is.
   */
  const LEAD = 2.5;
  function foePose(at, yaw, t, o) {
    const dir = o.dir || [1, 0, 0], y = typeof yaw === 'function' ? yaw(t) : yaw, way = dot(dir, fwd(y)) >= 0 ? 1 : -1;
    let off = 0, tumble = 0, hurt = 0, lift = 0, struck = false;
    for (const [t1, push, falls, up] of o.hits || []) {
      if (t < t1) continue; struck = true;
      const k = easeOut(clamp((t - t1) / 13, 0, 1)); off += push * k; hurt = Math.max(hurt, fade(t - t1, 8, 0.5, 6));
      if (falls) { tumble += way * 1.5 * k; lift += (up == null ? 0.6 : up) * Math.sin(Math.PI * clamp((t - t1) / 13, 0, 1)); } else tumble += way * 0.24 * fade(t - t1, 8, 1, 6);
    }
    const walk = o.walk && !struck ? 0.5 * Math.sin(t * 0.55 + (o.seed || 0)) * val(o.walk, t) : 0, base = o.kind === 'skeleton' ? { raiseR: 0.3, raiseL: 1.4 } : ZOM;
    const pose = Object.assign({ legR: walk, legL: -walk }, base, o.pose ? o.pose(t) : {}); pose.hurt = Math.max(hurt, pose.hurt || 0); pose.tumble = (pose.tumble || 0) + tumble; pose.armour = o.armour;
    return { p: add(add(at, mul(dir, off)), [0, lift + (pose.up || 0), 0]), y, pose };
  }
  function foe(c, at, yaw, t, L, o = {}) {
    const F = foePose(at, yaw, t, o), G = foePose(o.path ? o.path(t + LEAD) : at, yaw, t + LEAD, o);
    if (o.hide) return F.p;
    body(c, o.kind || 'zombie', F.p, F.y, F.pose);
    if (L) plain(c, o.kind || 'zombie', G.p[1] > 0.05 ? [F.p[0], G.p[1], F.p[2]] : F.p, G.y, G.pose, L, { hot: o.hot ? o.hot(t) : 0 });
    return F.p;
  }
  /** The Shade: the body, and its own shadow doing everything a moment before. pose(t) gives the pose. */
  function shade(c, at, yaw, t, pose, L, o = {}) {
    if (!o.gone) K.figure(c, 'hero', at, yaw, pose(t));
    if (L) own(c, 'hero', at, yaw, pose(t + LEAD), L, o);
  }

  // ---------------------------------------------------------------- beasts, made of boxes like everything else
  const BEASTS = {
    /** A phantom: wings that beat (pose.flap, up to 1). */
    phantom(c, p, yaw, o) {
      const W = mm(rotY(-yaw), rotZ(-(o.tumble || 0))), B = (at, h, M, col) => c.boxM(add(p, mv(W, at)), h, M ? mm(W, M) : W, o.hurt ? mixc(col, [1, 0.25, 0.2], 0.5 * o.hurt) : col, 1), a = 0.55 * (o.flap || 0), skin = rgb(0x4a5a8c);
      B([0, 0, 0], [0.55, 0.12, 0.2], null, skin); B([0.68, 0.05, 0], [0.2, 0.12, 0.2], null, mul(skin, 1.15)); B([-0.8, 0, 0], [0.32, 0.05, 0.08], null, mul(skin, 0.9));
      for (const s of [1, -1]) { B([-0.05, 0.02 + Math.sin(a) * 0.5, s * (0.2 + Math.cos(a) * 0.5)], [0.36, 0.05, 0.5], rotX(-s * a), mul(skin, 0.95)); B([-0.12, 0.02 + Math.sin(a) + Math.sin(a * 1.9) * 0.45, s * (0.2 + Math.cos(a) + Math.cos(a * 1.9) * 0.45)], [0.28, 0.04, 0.45], rotX(-s * a * 1.9), mul(skin, 0.85)); }
    },
    creeper(c, p, yaw, o) {
      const W = rotY(-yaw), g = mixc(rgb(0x5aa648), [1, 1, 1], 0.55 * (o.flash || 0)), k = 1 + 0.12 * (o.swell || 0), B = (at, h, col) => c.boxM(add(p, mv(W, mul(at, k))), mul(h, k), W, col, 1);
      for (const x of [0.2, -0.2]) for (const z of [0.12, -0.12]) B([x, 0.18, z], [0.12, 0.18, 0.12], mul(g, 0.85));
      B([0, 0.72, 0], [0.125, 0.37, 0.25], g); B([0, 1.34, 0], [0.25, 0.25, 0.25], g);
      for (const z of [0.11, -0.11]) B([0.255, 1.4, z], [0.01, 0.06, 0.06], [0.03, 0.05, 0.03]); B([0.255, 1.22, 0], [0.01, 0.09, 0.06], [0.03, 0.05, 0.03]);
    },
    cat(c, p, yaw, o) {
      const W = rotY(-yaw), g = rgb(0xc98a45), B = (at, h, col, M) => c.boxM(add(p, mv(W, at)), h, M ? mm(W, M) : W, col, 1);
      for (const x of [0.2, -0.2]) for (const z of [0.07, -0.07]) B([x, 0.12, z], [0.04, 0.12, 0.04], mul(g, 0.8));
      B([0, 0.32, 0], [0.28, 0.1, 0.1], g, rotZ(-0.12 * (o.stare || 0))); B([0.36, 0.43 + 0.04 * (o.stare || 0), 0], [0.11, 0.1, 0.12], mul(g, 1.12)); for (const z of [0.07, -0.07]) B([0.34, 0.56 + 0.04 * (o.stare || 0), z], [0.03, 0.04, 0.03], g);
      B([-0.36, 0.42 + 0.12 * (o.stare || 0), 0], [0.03, 0.2, 0.03], mul(g, 0.85), rotZ(0.5));
    },
    horse(c, p, yaw, o) {
      const W = rotY(-yaw), g = rgb(0x7a5230), B = (at, h, col, M) => c.boxM(add(p, mv(W, at)), h, M ? mm(W, M) : W, col, 1);
      [[0.5, 0.2, 0], [0.5, -0.2, 2.2], [-0.5, 0.2, 3.4], [-0.5, -0.2, 1.1]].forEach(([x, z, ph]) => { const a = 0.6 * Math.sin((o.gait || 0) + ph), M = rotZ(a); B(add([x, 0.95, z], mv(M, [0, -0.45, 0])), [0.09, 0.48, 0.09], mul(g, 0.8), M); });
      B([0, 1.15, 0], [0.72, 0.28, 0.27], g); B([0.85, 1.6, 0], [0.15, 0.42, 0.12], g, rotZ(-0.45)); B([1.15, 1.95, 0], [0.3, 0.13, 0.12], mul(g, 1.05), rotZ(-0.3)); B([-0.82, 1.1, 0], [0.06, 0.35, 0.06], mul(g, 0.5), rotZ(0.25)); B([0.05, 1.46, 0], [0.28, 0.06, 0.29], rgb(0x4a2f1c));
    },
  };
  const body = (c, kind, p, yaw, pose) => { if (!c.solid()) return; if (kind in BEASTS) BEASTS[kind](c, p, yaw, pose || {}); else K.figure(c, kind, p, yaw, pose); };

  // ---------------------------------------------------------------- going under, and standing up
  /** The whole picture dimmed or tinted from in front of the eye. Ask for it before anything else in the soft pass. */
  function veil(c, a, col = INK) {
    if (!c.soft() || a <= 0.003) return;
    const e = c.camera(), r = 0.4, q = (x, y, z) => add(e, [x * r, y * r, z * r]);
    for (const f of [[[-1, -1, -1], [1, -1, -1], [1, 1, -1], [-1, 1, -1]], [[-1, -1, 1], [1, -1, 1], [1, 1, 1], [-1, 1, 1]], [[-1, -1, -1], [-1, -1, 1], [-1, 1, 1], [-1, 1, -1]], [[1, -1, -1], [1, -1, 1], [1, 1, 1], [1, 1, -1]], [[-1, 1, -1], [1, 1, -1], [1, 1, 1], [-1, 1, 1]], [[-1, -1, -1], [1, -1, -1], [1, -1, 1], [-1, -1, 1]]]) c.quad(...f.map(p => q(...p)), col, a, a, a, a);
  }
  /** The way in or out: a hole in the ground in the shape of whoever stands over it, k open, blue in the middle. */
  function hole(c, pos, yaw, pose, k, o = {}) {
    if (!c.soft() || k <= 0.01) return;
    const S = outline('hero', [pos[0], 0, pos[2]], yaw, pose || REST, SUN(yaw + Math.PI - 0.4, 1.25), 0.05 + 0.26 * k);
    ink(c, rows(S.polys, 0.06), S.map, { ...DEPTH, a: smooth(0, 0.3, k), rim: 0.45, deep: (u, v) => 1.2 - 1.6 * Math.hypot(u, v - 0.3), du: o.du == null ? 0.7 : o.du, dv: o.dv == null ? 0.7 : o.dv });
  }
  /** Rings of its own outline running out over the ground from where someone went in or came up. */
  function ripple(c, pos, yaw, t0, t) {
    const e = t - t0; if (c.solid() || e < 0 || e > 14) return;
    for (const [b, w] of [[0, 1], [3, 0.6]]) { const q = e - b; if (q > 0) for (const s of [0, 1]) crescent(c, [pos[0], 0.03, pos[2]], UP, 0.45 + 0.13 * q, yaw + s * Math.PI + 0.3, 2.5, 0.16, w * (1 - e / 14) * (c.soft() ? 1 : 0.7)); }
  }
  /** Someone k of the way under (0 standing, 1 gone): the knees go, and the body folds straight down. */
  function sinking(c, kind, pos, yaw, k, pose = REST) {
    if (k >= 0.995 || !c.solid()) return;
    const p = mixPose(pose, { raiseR: 1.1, raiseL: 1.3, spreadR: 0.5, spreadL: 0.5, lean: 0.35, legR: 0.9, legL: -0.7, headPitch: 0.2 }, Math.sin(Math.PI * Math.min(1, k * 1.1)) * 0.8);
    K.figure(c, kind, [pos[0], pos[1] - 2.05 * k, pos[2]], yaw, p);
  }
  /** A flat thing hinged on the ground at its foot line: ang is how far it has stood up, k its size. */
  const hinge = (at, dir, ang, k = 1) => { const s = [-dir[2], 0, dir[0]], cs = Math.cos(ang) * k, sn = Math.sin(ang) * k; return (u, v) => [at[0] + s[0] * u * k + dir[0] * v * cs, at[1] + Math.max(0.025, 0.025 + v * sn), at[2] + s[2] * u * k + dir[2] * v * cs]; };
  /** A flat thing standing upright in the plane of dir: u along dir, v up. */
  const upright = (at, dir, k = 1) => (u, v) => [at[0] + dir[0] * u * k, at[1] + Math.max(0.02, v * k), at[2] + dir[2] * u * k];
  /** Someone's shadow with nobody in it, lying at pos along dir. lit: how much light it lies in (in the dark only its edge shows). */
  function loner(c, pos, dir, t, o = {}) {
    if (!c.soft()) return;
    const w = t * 0.55 * (o.speed == null ? 1 : o.speed), sw = o.speed === 0 ? 0 : 1, lit = o.lit == null ? 1 : o.lit;
    const pose = o.pose || { raiseR: 2.7 + 0.35 * Math.sin(w) * sw, raiseL: 2.7 - 0.35 * Math.sin(w) * sw, spreadR: 0.55, spreadL: 0.55, legR: 0, legL: 0 }, k = o.k || 1;
    if (lit < 0.6) { // only the edge of it, all round, and hardly any body
      const al = o.a == null ? 1 : o.a;
      ink(c, rows([...man(pose), ...handsOf(pose, 0, 0.5)], 0.05), o.map || hinge(sub(pos, mul(dir, 1.1 * k)), dir, 0, k), { a: al, body: 0.42, rim: (o.rim == null ? 0.5 : o.rim) * 0.8, w: 0.045, soft: 0.05, deep: 0.15, du: 0.6, dv: 0.6 }); return;
    }
    ink(c, rows([...man(pose), ...handsOf(pose, 0, 0.5)], 0.05), o.map || hinge(sub(pos, mul(dir, 1.1 * k)), dir, 0, k), { a: o.a == null ? 1 : o.a, body: 0.95 * mixN(0.25, 1, lit), rim: (o.rim == null ? mixN(0.35, 0.5, lit) : o.rim) * 0.8, w: 0.055, soft: v => 0.03 + 0.05 * Math.abs(v - 1.1), deep: (u, v) => 0.08 + 0.35 * bump(v, 0.3, 1.0, 1.2, 1.9), fine: 0.016, du: o.du == null ? 0.8 : o.du, dv: o.dv == null ? -0.4 : o.dv });
  }

  // ---------------------------------------------------------------- scenery
  const WALL = (x0, x1, h, z, d = 0.5) => { const B = []; for (let x = x0; x < x1; x++) for (let y = 0; y < h; y++) B.push([[x + 0.5, y + 0.5, z], [0.5, 0.5, d], mul(STONE, 0.85 + 0.25 * hash(x * 7 + 3, y * 13))]); return B; };
  const build = (c, B) => { if (c.solid()) for (const [at, q, col] of B) c.box(at, q[0], q[1], q[2], 0, 0, 0, col, 1); };
  function tree(c, x, z, h = 4, s = 1) {
    if (!c.solid()) return;
    for (const [at, q, col] of treeBoxes(x, z, h, s)) c.box(at, q[0], q[1], q[2], 0, 0, 0, col, 1);
  }
  const treeBoxes = (x, z, h = 4, s = 1) => [[[x, h / 2, z], [0.3 * s, h / 2, 0.3 * s], WOOD], [[x, h + 0.4, z], [1.3 * s, 0.75, 1.3 * s], LEAF], [[x, h + 1.4, z], [0.8 * s, 0.5, 0.8 * s], mul(LEAF, 1.12)]];
  /** A campfire: logs, and flames that are only the world's own. k: how much it burns. */
  function campfire(c, at, t, k) {
    if (c.solid()) { for (const r of [0, 1]) for (const s of [-0.28, 0.28]) c.box(add(at, [r ? s : 0, 0.1 + r * 0.14, r ? 0 : s]), r ? 0.1 : 0.5, 0.09, r ? 0.5 : 0.1, 0, 0, 0, WOOD, 1); c.box(add(at, [0, 0.08, 0]), 0.28, 0.06, 0.28, 0, 0, 0, k > 0.1 ? mul(EMBER, 2.4) : rgb(0x2b2523), 1); }
    if (k <= 0.01) return;
    if (!c.solid()) for (let i = 0; i < 7; i++) { const a = i * 2.4, h = (0.55 + 0.5 * hash(3, i) + 0.18 * Math.sin(t * 0.7 + i * 2)) * k, b = add(at, [0.16 * Math.cos(a), 0.18, 0.16 * Math.sin(a)]); c.ribbonW([b, add(b, [0.04 * Math.sin(t * 0.5 + i), h * 0.5, 0]), add(b, [0, h, 0])], [0.16, 0.13, 0.01], i % 2 ? FLAME : [1, 0.82, 0.4], c.soft() ? [0.7, 0.75, 0] : [0.55, 0.5, 0]); }
  }
  /** A torch on a post, or a lantern: k is how lit it is. */
  function torch(c, at, k, h = 1.5) {
    if (c.solid()) { c.box([at[0], h / 2, at[2]], 0.09, h / 2, 0.09, 0, 0, 0, WOOD, 1); c.box([at[0], h + 0.16, at[2]], 0.13, 0.16, 0.13, 0, 0, 0, k > 0.05 ? mixc(rgb(0x2b2523), [2.6, 1.9, 0.9], k) : rgb(0x2b2523), 1); }
    if (c.glow()) c.glowAt([at[0], h + 0.18, at[2]], 0.75, FLAME, 0.75 * k);
  }

  const scenes = [];
  const scene = s => scenes.push(s);

  // ---------------------------------------------------------------- the rule
  scene({
    id: 'touch', name: 'What your shadow touches', kind: 'The rule the whole power is made of', length: 112, night: false,
    cam: { target: [0.2, 0.45, 0.1], yaw: -Math.PI / 2 + 0.5, pitch: 0.62, dist: 10 },
    options: [{ key: 'v', label: 'The light', start: 0, values: [['low', 'Low sun'], ['noon', 'Noon'], ['wall', 'Noon, shade between']] }],
    about: 'Whatever your shadow touches, you can touch, and only lit ground counts as distance. With the sun low behind you, your own shadow does most of the way. At noon it has to stretch over bright grass, and it only has so much in it: the moonlit marks on the ground are the blocks of light it can cross, and when they run out it stops, reaching. So you walk closer. Or you find some shade: dark ground costs nothing, so with a wall\'s shadow in between, the same foe at the same hour is easy.',
    beats: [[0, 'The sun is low, and behind you'], [10, 'You reach. Your shadow goes on where your hand stops'], [28, 'It touches the foe\'s shadow, and the edge lights up'], [33, 'A hand gets up behind it'], [37, 'Struck, from the side nobody was watching'], [50, 'Your shadow slides home']],
    beatsBy: {
      noon: [[0, 'High sun. Shadows are puddles'], [10, 'You reach, over bright grass'], [22, 'Six blocks of light, and no more in it'], [34, 'So you walk closer'], [58, 'Now it gets there'], [67, 'Struck from behind']],
      wall: [[0, 'The same hour, the same foe'], [12, 'Two blocks of light to the wall\'s shade'], [18, 'Dark ground costs nothing'], [28, 'Out the other side, with plenty left'], [37, 'Struck from behind']],
    },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['Shadows is one class: is this ground dark, which way does this body\'s shadow fall, and can a shadow get from here to there', 'The line is walked half a block at a time and only lit steps are added up; a foe\'s own shadow is dark ground', 'The marks are the caster\'s own aiming line. Everyone else sees only the arm'],
    light(o) { return o.v === 'low' ? SUN(Math.PI - 0.16, 0.34) : o.v === 'wall' ? SUN(-Math.PI / 2 + 0.1, 0.92) : SUN(2.5, 1.2); },
    B: WALL(-2, 3, 4, -3.2),
    stage(c, o) { if (o.v === 'wall') { build(c, this.B); shades(c, this.B, this.light(o)); } },
    draw(c, t) {
      const v = this.opt.v, L = this.light(this.opt), noon = v === 'noon', Z = [4.6, 0, 0], step = noon ? 3.1 * smooth(32, 50, t) : 0, H = [-4.6 + step, 0, 0], s = noon ? 30 : 0, u0 = t - s;
      const walk = noon ? bump(t, 32, 35, 47, 51) : 0, gait = { legR: 0.5 * Math.sin(t * 0.6), legL: -0.5 * Math.sin(t * 0.6), raiseR: 0.4 - 0.2 * Math.sin(t * 0.6), raiseL: 0.2 + 0.2 * Math.sin(t * 0.6), lean: 0.4, headPitch: -0.3, spreadR: 0.1, spreadL: 0.1 };
      const pose = u => mixPose(noon && u < 56 ? play(u, [[0, REST], [5, LOW], [12, REACH], [30, REACH], [36, LOW]]) : play(u - s, [[0, REST], [5, noon ? LOW : REST], [13, REACH], [31, REACH], [35, SNAP], [45, SNAP], [58, REST]]), gait, noon ? bump(u, 32, 35, 47, 51) : 0);
      foe(c, Z, Math.PI, t, L, { hits: [[37 + s, 1.5, 1]], dir: norm([-0.85, 0, 0.45]), hot: u => bump(u, 28 + s, 30 + s, 48 + s, 58 + s) });
      const reachTo = [Z[0] - (v === 'low' ? 0.05 : 0.45), 0, v === 'wall' ? 0.25 : 0], full = dist(H, reachTo), k1 = noon ? 6 / full * bump(t, 9, 22, 30, 40) * (1 + 0.012 * Math.sin(t * 1.7)) : 0, k = Math.max(noon && t < 52 ? k1 : 0, smooth(9 + s, 28 + s, t) * (1 - smooth(46 + s, 60 + s, t)));
      // the marks: one for each block of light it can still cross
      if (!c.solid() && t < 40 + s) for (let i = 0; i < 6; i++) {
        const lit = v === 'wall' ? [0.75, 1.75, 5.9, 6.9, 7.9, 8.9] : [1, 2, 3, 4, 5, 6].map(x => x + 0.2), x = lit[i] + (v === 'low' ? 3.4 : 0), a = bump(t, 3 + i, 7 + i, 30 + s, 38 + s) * (x < full * k ? 1 : 0.4);
        if (x < full - 0.3) crescent(c, [H[0] + x - 0.35, 0.03, 0.02 * i], UP, 0.62, Math.PI / 2, 1.9, 0.13, a);
      }
      shade(c, H, 0, t, pose, L);
      reach(c, H, reachTo, k, { open: 0.35 + 0.65 * smooth(22 + s, 29 + s, t) * (noon && t < 52 ? 0 : 1) + (noon && t < 34 ? 0.6 * smooth(18, 23, t) : 0) });
      riser(c, add(Z, [0.95, 0, -0.1]), [-1, 0, 0], bump(u0, 31, 35, 44, 53), smooth(35, 39, u0) * 0.65, 1.7);
      answer(c, chest(Z), norm([-0.85, 0.35, 0.45]), 36.5 + s, t, 1.25, 5);
    },
  });

  // ---------------------------------------------------------------- the gauge and the body
  const AZ = 3.84, FAN = [[0, 1, 0], [2.4, 0.95, 1], [-1.35, 1, 2], [1.35, 0.9, 3], [-2.4, 1.45, 4], [3.05, 1.35, 5], [0.7, 0.75, 6], [-0.65, 0.95, 7]];
  scene({
    id: 'shadows', name: 'You cast more than one', kind: 'The resource, and a body that grows', length: 128, night: false,
    cam: { target: [0, 0.75, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.55, dist: 6.6 },
    camFor(o) { return { target: [0, o.lv >= 30 ? 1.25 : 0.75, -0.2], yaw: -Math.PI / 2 + 0.35, pitch: 0.7, dist: 5.9 + 0.045 * o.lv }; },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'Nobody else casts more than one shadow. You cast two at Level 1, four at 10, six at 20 and eight at 30, fanned round your feet like a footballer\'s under floodlights. They are the gauge: each thing your shadow does takes one away, and it slides home when it\'s done. They are also early. Watch them, not the body: the hand goes up on the ground before it goes up. From Level 20 they climb whatever they fall on, and at 30 two of them won\'t lie down.',
    beats: [[0, 'At rest. Only the first is where the light says'], [16, 'The shadows lift a hand'], [22, 'Then you do'], [48, 'One is sent off on an errand'], [92, 'And comes home']],
    build: ['The fan is the Reserve: its number is synced and eased one shadow at a time', 'Each is the body\'s real outline, thrown by a light that isn\'t there; the pose is the body\'s own, a few ticks early', 'Sneaking folds them into one'],
    stage(c, o) { if (o.lv >= 20) { const B = WALL(-4, 4, 3, -2.4); build(c, B); shades(c, B, this.light()); } },
    light() { return SUN(AZ, 0.72); },
    draw(c, t) {
      const lv = this.opt.lv, n = { 1: 2, 10: 4, 20: 6, 30: 8 }[lv], L = this.light(), at = [0, 0, 0], yaw = 1.1, wz = -1.88;
      const pose = u => { const k = bump(u, 20, 27, 40, 50), b = 0.04 * Math.sin(u * 0.09); return Object.assign(mixPose(REST, { raiseR: 2.5, spreadR: 0.5, raiseL: -0.1, spreadL: 0.2, lean: 0.02, legR: 0.1, legL: -0.1, headPitch: 0.25 }, k), { headPitch: 0.12 + b - 0.3 * bump(u, 92, 98, 112, 120) }); };
      const tall = lv >= 30 ? 2 : 0;
      for (let j = n - 1; j >= 0; j--) {
        const [turn, ln, i] = FAN[j], sway = j ? 0.1 * Math.sin(t * 0.05 + i * 2) : 0, a0 = AZ + turn + sway, S = SUN(a0, 0.72 / ln);
        if (j >= n - tall) continue;
        const away = j === 1 ? smooth(48, 74, t) * (1 - smooth(92, 112, t)) : 0, P = outline('hero', at, yaw, pose(t + 5 + (j ? 1.5 : 0)), S), d = away * 3.4;
        const map = (u, v) => { const p = P.map(u, v * (1 + 0.35 * bump(away, 0.01, 0.2, 0.5, 1)) + d); if (lv >= 20 && p[2] < wz) return [p[0], Math.min(2.98, 0.02 + wz - p[2]), wz + 0.02]; return p; };
        const long = lv >= 20 ? 1.28 : 1;
        ink(c, rows(P.polys.map((q, m) => long > 1 && m > 5 && m < 11 ? q.map(([u, v]) => [u * 1.12, v * long]) : q), 0.06), map, { a: 1, rim: 0.14 + 0.2 * bump(t, 14, 20, 42, 50) + 0.3 * away, soft: fallen(0.02, 0.055, 0.2), deep: (u, v) => 0.1 + 0.4 * smooth(0.3, 2.4, v), w: 0.06, fine: 0.016 });
      }
      K.figure(c, 'hero', at, yaw, pose(t));
      if (tall) for (const s of [-1, 1]) { const dir = fwd(yaw + Math.PI), sd = [-dir[2], 0, dir[0]], u = t + 7, b = add(at, add(mul(dir, 0.85 + 0.12 * (s > 0 ? 1 : 0)), mul(sd, s * 1.3))); const G = pose(u); G.spreadR += 0.3; G.spreadL += 0.35; risen(c, 'hero', b, yaw - s * 0.3, G, { k: 1.42, up: 0.94 + 0.02 * Math.sin(t * 0.06 + s) }); }
    },
  });

  // ---------------------------------------------------------------- at night, light is the wall
  scene({
    id: 'night', name: 'Round the fire', kind: 'After dark, light is the wall', length: 150, night: true,
    cam: { target: [0.2, 0.3, 0.2], yaw: -Math.PI / 2 + 0.28, pitch: 0.72, dist: 11.4 },
    about: 'By night you look for light instead. Four foes stand round a fire, warm and safe, and every one of them is throwing a long shadow outward into the dark, to you. You never come near the fire. Three of your shadows go out over the grass and take hold of theirs by the tip. Then one more goes for the fire itself, a hand closes over it, and there\'s no light anywhere: the whole clearing is one shadow, and all of it is yours. When the hand opens again the fire is still burning.',
    beats: [[0, 'Four foes and a fire'], [12, 'Their shadows reach further than they do'], [18, 'Yours go out to meet them'], [36, 'Three are caught by the tip'], [58, 'A hand comes up over the fire'], [70, 'Dark. Now it\'s all one shadow'], [80, 'And it has hands everywhere'], [122, 'The hand opens. The fire is still there']],
    build: ['Which way a lamp throws a shadow needs no search: block light falls by one a block, so the way it drops off is the way the shadow points', 'The fire is never touched: it is on a list of covered lights, and asked how bright it is, it says nothing', 'By day the same scene has the sun\'s shadows, all pointing one way'],
    draw(c, t) {
      const day = c.daylight > 0.7, fire = [0, 0, 0], k = 1 - bump(t, 66, 70, 122, 132) * 1, L = day ? SUN(-2.2, 0.42) : LAMP(0, 1.75, 0), H = [-6.9, 0, 3.4];
      veil(c, (day ? 0.42 : 0.3) * (1 - k));
      pool(c, fire, 9, k);
      campfire(c, fire, t, k);
      const Zs = [[[-2.0, 0, 1.0], 0], [[0.5, 0, 2.15], 1], [[2.05, 0, 0.3], 2], [[-0.5, 0, -2.1], 3]];
      const tips = Zs.map(([z], i) => { const y = yawTo(z, fire), F = { raiseR: 0.2, raiseL: 0.15 }, d = falls(L, z)[0]; return { z, y, d, tip: add(z, mul(d, day ? 2.6 : 4.4)) }; });
      Zs.forEach(([z, i]) => {
        const T = tips[i], caught = i < 3 ? 38 + i * 3 : 82, look = u => T.y + (i === 1 ? 0.5 : -0.4) * bump(u, 44, 52, 70, 90);
        const pull = u => smooth(caught, caught + 6, u) * (0.35 + 0.25 * Math.sin(u * 0.8 + i)) * (1 - smooth(136, 146, u)) + 0.9 * smooth(84, 96, u) * (1 - smooth(130, 142, u));
        const G = Object.assign({}, ZOM, { raiseR: 0.5 + 0.8 * pull(t), raiseL: 0.4 + 0.9 * pull(t), lean: -0.12 * pull(t), headPitch: 0.35 * pull(t) });
        body(c, 'zombie', add(z, [0, -0.42 * smooth(84, 100, t) * (1 - smooth(132, 146, t)), 0]), look(t), G);
        if (k > 0.02) plain(c, 'zombie', z, look(t), G, L, { hot: bump(t, caught, caught + 2, 60, 68) * k, a: k });
      });
      // the Shade: well outside the light
      const pose = u => play(u, [[0, LOW], [12, LOW], [22, REACH], [54, REACH], [60, SNAP], [72, SNAP], [84, Object.assign({}, LOW, { raiseR: 1.7, raiseL: 1.6, spreadR: 0.5, spreadL: 0.5 })], [122, LOW]]);
      K.figure(c, 'hero', H, -0.45, pose(t));
      own(c, 'hero', H, -0.45, pose(t + LEAD), day ? L : SUN(2.2, 0.6), { rim: 0.8 });
      [0, 1, 2].forEach(i => reach(c, H, tips[i].tip, smooth(16 + 3 * i, 38 + 3 * i, t) * (1 - smooth(62, 72, t)), { size: 1.5, w: 0.3, bow: [-0.5, 1.2, 2.6][i], open: smooth(30 + 3 * i, 38 + 3 * i, t) }));
      // the hand over the fire
      const up = bump(t, 54, 64, 126, 138);
      reach(c, H, [-0.9, 0, 0.45], bump(t, 48, 58, 126, 140), { size: 1.4, w: 0.34, bow: -0.6, open: 0.7 });
      riser(c, [-1.15, 0, 0.5], norm([1, 0, -0.45]), up, 0.45 + 0.55 * bump(t, 60, 68, 122, 130), 1.55, { wrist: 0.5, open: 0.55 });
      Zs.forEach(([z], i) => { for (let j = 0; j < 4; j++) { const a = j / 4 * TAU + i, o = [Math.cos(a) * 0.62, 0, Math.sin(a) * 0.62]; riser(c, add(z, mul(o, 1.35)), mul(norm(o), -1), bump(t, 74 + i * 2 + j, 84 + i * 2 + j, 124, 134), bump(t, 82 + i * 2, 92 + i * 2, 122, 130) * 0.6, 1.35, { wrist: 0.7 }); } });
    },
  });

  // ---------------------------------------------------------------- from underneath
  /** The lit part of the ground with everyone's shadows cut out of it. */
  function rowsLess(lit, dark, step) {
    const cut = (polys, v) => { const out = []; for (const q of polys) { const xs = []; for (let i = 0; i < q.length; i++) { const p = q[i], r = q[(i + 1) % q.length]; if ((p[1] <= v) !== (r[1] <= v)) xs.push(p[0] + (r[0] - p[0]) * (v - p[1]) / (r[1] - p[1])); } xs.sort((a, b) => a - b); for (let i = 0; i + 1 < xs.length; i += 2) out.push([xs[i], xs[i + 1]]); } out.sort((a, b) => a[0] - b[0]); const m = []; for (const s of out) { const l = m[m.length - 1]; if (l && s[0] <= l[1]) l[1] = Math.max(l[1], s[1]); else m.push(s.slice()); } return m; };
    const left = v => { let keep = cut(lit, v); for (const [x, y] of cut(dark, v)) keep = keep.flatMap(([p, q]) => y <= p || x >= q ? [[p, q]] : [[p, x], [y, q]].filter(s => s[1] - s[0] > 0.004)); return keep; };
    let a = 1e9, b = -1e9; for (const q of lit) for (const p of q) { a = Math.min(a, p[1]); b = Math.max(b, p[1]); }
    const R = [], n = Math.ceil((b - a) / step);
    for (let i = 0; i < n; i++) { const v0 = a + (b - a) * i / n, v1 = a + (b - a) * (i + 1) / n, e = (v1 - v0) * 0.01, A = left(v0 + e), B = left(v1 - e); if (A.length === B.length && A.every((s, j) => Math.max(s[0], B[j][0]) < Math.min(s[1], B[j][1]))) A.forEach((s, j) => R.push([v0, v1, s[0], s[1], B[j][0], B[j][1]])); else for (const s of left((v0 + v1) / 2)) R.push([v0, v1, s[0], s[1], s[0], s[1]]); }
    return R;
  }
  scene({
    id: 'under', name: 'From underneath', kind: 'What you see when you go under', length: 132, night: false, ground: false,
    cam: { target: [4, 1, 0], yaw: 0, pitch: 0, dist: 6 },
    about: 'Going under isn\'t going dark. It\'s the other way up. Where light falls, the ground is a pale ceiling over your head that you can\'t see through. Where a shadow falls there\'s a hole in it, and through the hole you see the world: everyone\'s shadow is a window in their own shape, with them standing at its edge. You swim to the one you want and come up through it, behind them. After dark it\'s the other way about: it\'s nearly all window, and only the lamps are ceiling.',
    beats: [[0, 'Your own eyes. Two foes, an hour or two past noon'], [16, 'Down, into your own shadow'], [26, 'The lit ground is a ceiling. The shadows are holes in it'], [44, 'You swim between them'], [78, 'This one'], [90, 'Up, behind it'], [102, 'It never saw you']],
    build: ['A pale sheet drawn at the height of the ground, with everyone\'s shadows cut out of it: the same outlines Shadows already works out', 'It is a drawing, not another place: the world above is the real one, and the eye is only moved down (at the end of Camera.setup)', 'Up is still up. The first idea turned the view over, and nobody could steer it'],
    path: [[0, 1.62, 0], [0.7, -1.5, 0.05], [3.6, -1.75, 0.9], [6.6, -1.5, 0.5], [9.0, 1.62, 0.1]],
    eye(t) { const P = this.path; if (t < 14) return P[0]; if (t < 26) return lerp(P[0], P[1], smooth(14, 26, t)); if (t < 58) return lerp(P[1], P[2], smooth(24, 60, t)); if (t < 88) return lerp(lerp(P[1], P[2], smooth(24, 60, t)), P[3], smooth(54, 88, t)); return lerp(P[3], P[4], smooth(88, 100, t)); },
    view(t) {
      const e = this.eye(t), dn = smooth(15, 26, t) * (1 - smooth(88, 100, t)), back = smooth(86, 100, t), yaw = mixN(0.04 + 0.22 * Math.sin(t * 0.05) * dn, Math.PI, back), pit = mixN(-0.12, 0.6, dn) - 0.5 * bump(t, 12, 15, 17, 24);
      return { eye: e, target: add(e, [Math.cos(yaw) * Math.cos(pit), Math.sin(pit), Math.sin(yaw) * Math.cos(pit)]), fov: 1.12 + 0.18 * dn };
    },
    draw(c, t) {
      const day = c.daylight > 0.7, e = this.eye(t), below = e[1] < 0, L = day ? SUN(-2.5, 0.72) : LAMP(5.4, 3.4, 4.4), B = [...treeBoxes(4.2, -4.2, 3.4, 1.1), ...treeBoxes(12.5, 4.5, 4, 1.2), ...treeBoxes(11, -6, 3.8, 1)];
      const zs = [[[6.7, 0, 0.35], 'zombie', 0], [[3.4, 0, 2.7], 'skeleton', 1]], hit = 104;
      if (c.solid()) {
        for (const [at, q, col] of B) c.box(at, q[0], q[1], q[2], 0, 0, 0, col, 1);
        c.box([5.4, 1.7, 4.4], 0.09, 1.7, 0.09, 0, 0, 0, WOOD, 1); c.box([5.4, 3.5, 4.4], 0.18, 0.2, 0.18, 0, 0, 0, day ? rgb(0x8a7a5a) : [2.6, 2, 1], 1);
      }
      const dark = zs.flatMap(([z, kind, i]) => { const F = foePose(z, Math.PI, t, { kind, hits: i ? [] : [[hit, 1.6, 1]], dir: [-1, 0, 0.2] }), S = outline(kind, F.p, F.y, F.pose, L); return S.polys.map(q => q.map(([u, v]) => { const m = S.map(u, v); return [m[0], m[2]]; })); });
      if (!day) dark.length = 0;
      const flatB = B.map(([at, h]) => hull(corners(at, h, K.I3).map(p => cast(L, [p[0], Math.max(0, p[1]), p[2]]))));
      const own0 = outline('hero', [0, 0, 0], 0, REST, day ? L : SUN(-2.5, 0.72)).polys.map(q => q.map(([u, v]) => { const m = outline('hero', [0, 0, 0], 0, REST, day ? L : SUN(-2.5, 0.72)).map(u, v); return [m[0], m[2]]; }));
      if (c.solid()) {
        const lit = day ? [[[-12, -14], [26, -14], [26, 14], [-12, 14]]] : [Array.from({ length: 28 }, (_, i) => [5.4 + 5.2 * Math.cos(i / 28 * TAU), 4.4 + 5.2 * Math.sin(i / 28 * TAU)])];
        if (below) {
          const R = rowsLess(lit, day ? [...dark, ...flatB, ...own0] : [], day ? 0.035 : 0.12), base = day ? [0.86, 0.84, 0.7] : [0.8, 0.72, 0.5];
          // seen from beneath, the lit ground glows, tile by tile
          for (const [v0, v1, a0, a1, b0, b1] of R) { const xs = [[a0, b0]]; for (let i = Math.floor(Math.max(a0, b0)) + 1; i < Math.min(a1, b1); i++) xs.push([i, i]); xs.push([a1, b1]); for (let i = 0; i + 1 < xs.length; i++) { const [x, x1] = xs[i], [y, y1] = xs[i + 1], h = 0.92 + 0.1 * hash(Math.floor(x + 0.01) * 31 + 7, Math.floor(v0 + 0.01) * 17 + 3), far = smooth(4, 15, Math.hypot(x - e[0], v0 - e[2])); const col = mixc(mul(base, h), mul(DEEP, 0.8), 0.75 * far); c.quad([x, 0, v0], [y, 0, v0], [y1, 0, v1], [x1, 0, v1], col, 1, 1, 1, 1); } }
          // and under you, nothing: midnight blue going down to black
          const g = 34, dp = (x, y, z) => [e[0] + x * g, y, e[2] + z * g];
          for (let i = 0; i < 16; i++) { const a = i / 16 * TAU, b = (i + 1) / 16 * TAU; vq(c, [dp(Math.cos(a), 0, Math.sin(a)), dp(Math.cos(b), 0, Math.sin(b)), dp(Math.cos(b), -7, Math.sin(b)), dp(Math.cos(a), -7, Math.sin(a))], [mul(DEEP, 0.55), mul(DEEP, 0.55), INK, INK], [1, 1, 1, 1]); c.tri(dp(0, -7, 0), dp(Math.cos(a), -7, Math.sin(a)), dp(Math.cos(b), -7, Math.sin(b)), INK, 1, 1, 1); }
        } else for (let x = -14; x < 28; x++) for (let z = -16; z < 16; z++) { const h = 0.88 + 0.16 * hash(x * 31 + 7, z * 17 + 3); c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], [0.36 * h, 0.6 * h, 0.24 * h], 1); }
      }
      if (!day && !below) pool(c, [5.4, 3.4, 4.4], 6, 1);
      if (!below) shades(c, B, day ? L : SUN(-2.5, 0.72));
      zs.forEach(([z, kind, i]) => foe(c, z, Math.PI, t, below ? null : day ? L : SUN(-2.5, 0.72), { kind, hits: i ? [] : [[hit, 1.6, 1]], dir: [-1, 0, 0.2] }));
      // the edges of the windows, moonlit
      if (below && c.soft() && day) zs.forEach(([z, kind]) => { const S = outline(kind, z, Math.PI, kind === 'skeleton' ? { raiseR: 0.3, raiseL: 1.4 } : ZOM, L, 0.07), S0 = outline(kind, z, Math.PI, kind === 'skeleton' ? { raiseR: 0.3, raiseL: 1.4 } : ZOM, L); film(c, less(rows(S.polys, 0.05), rows(S0.polys, 0.05)), (u, v) => { const p = S.map(u, v); return [p[0], -0.02, p[2]]; }, { soft: 0.06, ink: MOON, blue: 0, rim: 0, dark: 0.9, fine: 0.014, wide: 0.6 }); });
      // your own arms, swimming
      const dn = smooth(20, 28, t) * (1 - smooth(86, 92, t)), V = this.view(t), f = norm(sub(V.target, V.eye)), sd = norm(cross(f, UP)), up = cross(sd, f);
      if (dn > 0) for (const s of [1, -1]) { const w = t * 0.2, x = Math.cos(w), at = add(add(V.eye, mul(f, 0.75 + 0.12 * Math.sin(w))), add(mul(sd, s * (0.33 + 0.2 * (0.5 - 0.5 * x))), mul(up, -0.5 - 0.6 * (1 - dn)))), way = norm(add(mul(f, 0.27), mul(up, 0.13))), out = norm(add(sd, mul(f, 0.15 * s))), pts = [0, 1, 2, 3, 4].map(i => add(at, mul(way, -0.3 * (1 - i / 4)))); dark(c, [...chain(pts, [0.05, 0.042, 0.036, 0.03, 0.023], [0.9, 0.7, 0.4, 0.25, 0.16]), ...grasp(at, mul(out, -s), way, mul(norm(cross(out, way)), -1), 0.3, 0.35 + 0.3 * (0.5 - 0.5 * x), 0.8, 1.1)], { ground: null, fine: 0.002, rim: 1.2 }); }
      if (!below && t > 92) { reach(c, [e[0] - 0.3, 0, 0.3], [6.9, 0, 0.35], bump(t, 96, 103, 112, 120), { size: 1.2, w: 0.3 }); riser(c, [7.55, 0, -0.55], norm([-1, 0, 0.25]), bump(t, 98, 102, 110, 118), 0.5 * smooth(101, 106, t), 0.95); answer(c, [6.75, 1.2, 0.35], [-1, 0.3, 0.1], hit, t, 1, 4, norm([-1, 0.1, 0.2])); }
      veil(c, 0.55 * Math.max(bump(t, 18, 20.5, 21, 24), bump(t, 91, 93.5, 94, 97)));
    },
  });

  // ---------------------------------------------------------------- move 1
  /** A round shield held out in front of a foe: a plank box, for blows that come from the wrong side of it. */
  const shield = (c, p, yaw, drop = 0) => { if (c.solid()) { const f = fwd(yaw), s = [-f[2], 0, f[0]], at = add(add(p, mul(f, 0.62)), add(mul(s, -0.22), [0, 1.15 - 0.55 * drop, 0])); c.box(at, 0.05, 0.5, 0.33, yaw, 0, 0.9 * drop, PLANK, 1); c.box(add(at, mul(f, 0.05)), 0.03, 0.12, 0.12, yaw, 0, 0.9 * drop, rgb(0x6d6f74), 1); } };
  const PM = () => SUN(Math.PI - 0.5, 0.5);
  scene({
    id: 'underhand', name: 'Underhand', kind: 'Level 1 · core move', length: 104, night: false,
    cam: { target: [0.4, 0.6, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.55, dist: 8.6 },
    camFor(o) { return o.p === 'air' ? { target: [0, 1.5, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.5, dist: 9 } : o.p === 'run' ? { target: [0, 0.6, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.55, dist: 8.2 } : { target: [0.3, 0.75, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.55, dist: 7.6 }; },
    options: [{ key: 'p', label: 'Press', start: 0, values: [['tap', 'Tap'], ['hold', 'Hold'], ['sneak', 'Sneaking'], ['air', 'In the air'], ['run', 'Sprinting']] }],
    about: 'Your shadow\'s hand runs out along the ground to the foe you look at. Where it touches their shadow, a hand comes up behind them, and that is where the blow lands from. Shields and raised arms are facing the wrong way.',
    abouts: {
      hold: 'Hold it, and the hand waits. It lies in their shadow with its fingers under their feet, up to three seconds, and they stand there. The longer it waits unseen, the harder it lands.',
      sneak: 'Sneak, and it\'s only a tap on the shoulder. No harm, no sound. They turn round to look, and so does everyone beside them, and that is when you walk past.',
      air: 'Coming down from a height you see your own shadow waiting for you. It gets up first. Its hand opens under you like a crown, and everyone within three blocks is thrown off the tips of its fingers.',
      run: 'Running, your shadow goes on ahead of you and takes their legs out from under them. By the time you get there they are on the floor.',
    },
    aboutFor(o) { return this.abouts[o.p] || this.about; },
    beats: [[0, 'Shield up, and looking straight at you'], [8, 'You reach, close to the ground'], [24, 'The edge of its shadow lights up'], [28, 'A hand gets up behind it'], [35, 'Struck in the back'], [48, 'And home']],
    beatsBy: {
      hold: [[0, 'Your hand is already on its way'], [18, 'It lies down in the foe\'s shadow, and waits'], [30, 'Still there. The longer, the harder'], [62, 'Now'], [66, 'Struck, twice as hard']],
      sneak: [[0, 'Two guards'], [22, 'A hand comes up'], [30, 'Tap, tap'], [40, 'They turn round. Nobody there'], [52, 'And you go by behind them']],
      air: [[0, 'Your shadow is down there already'], [18, 'It gets bigger as you come'], [26, 'Its hand opens, fingers first'], [32, 'Everyone is thrown'], [38, 'You step off the palm']],
      run: [[0, 'Running'], [10, 'Your shadow gets ahead of you'], [24, 'It takes their legs'], [34, 'You\'re there'], [38, 'And they are on the floor']],
    },
    beatsFor(o) { return this.beatsBy[o.p] || this.beats; },
    build: ['The hand is what everyone sees: it always crosses the ground first, 8 to 14 ticks before the blow', 'The blow is dealt from behind the foe\'s body for shields, knockback and backstabs alike', 'Waiting costs one shadow, not stamina; the crescents round the foe\'s feet count it for you only'],
    draw(c, t) {
      const p = this.opt.p, L = PM();
      if (p === 'air') {
        const y = Math.max(0, 8.4 - 0.0092 * t * t), land = 31, open = smooth(24, 31, t) * (1 - smooth(48, 62, t));
        const H = [0, t < land ? Math.max(1.0 * smooth(26, 31, t), y) : mixN(1.0, 0, smooth(44, 58, t)), 0], foes = [[2.1, 0, 0.5], [-1.5, 0, 1.6], [-0.4, 0, -2.0], [-2.3, 0, -0.5]];
        const pose = u => play(u, [[0, { raiseR: 2.6, raiseL: -0.6, spreadR: 0.2, spreadL: 0.5, lean: 0.3, legR: 0.9, legL: -0.5, headPitch: -0.4 }], [22, { raiseR: 2.7, raiseL: -0.6, spreadR: 0.2, spreadL: 0.5, lean: 0.5, legR: 1.1, legL: -0.4, headPitch: -0.6 }], [32, { raiseR: 0.2, raiseL: -0.7, spreadR: 0.2, spreadL: 0.6, lean: 0.9, legR: 1.25, legL: -0.7, headPitch: -0.5 }], [46, LOW], [62, REST]]);
        foes.forEach((z, i) => foe(c, z, yawTo(z, [0, 0, 0]), t, L, { hits: [[land + 1 + i % 2, 1.7, 1, 1.3]], dir: norm([z[0], 0, z[2]]), hot: u => bump(u, 27, 30, 44, 54) }));
        // the shadow on the ground under the body: a hand, growing as you come down
        const big = mixN(0.7, 2.3, smooth(2, 28, t)) * (1 - 0.6 * smooth(50, 64, t));
        if (c.soft() && open < 0.05) ink(c, rows(move(handShape(0.9, 1), 0, -0.5 * big, big, 0.5), 0.06), (u, v) => [u, 0.03, v], { rim: 0.55, w: 0.05, soft: mixN(0.2, 0.05, smooth(2, 28, t)), a: 1 - smooth(56, 64, t), deep: (u, v) => 0.5 - 0.4 * Math.hypot(u, v), fine: 0.016 });
        if (open > 0) {
          const F = [0.1, 1.15, 2.35, 3.6, 4.9];
          if (c.soft()) ink(c, rows([Array.from({ length: 20 }, (_, i) => [1.0 * Math.cos(i / 20 * TAU), 1.0 * Math.sin(i / 20 * TAU)])], 0.08), (u, v) => [u, 0.03, v], { ...DEPTH, soft: 0.22, a: open });
          const eye = c.camera(), far = F.slice().sort((a, b) => dist([Math.cos(b), 0, Math.sin(b)], eye) - dist([Math.cos(a), 0, Math.sin(a)], eye));
          far.forEach((a, i) => { const d = fwd(a), len0 = 2.7 + 0.35 * Math.sin(a * 3), m = sheet(mul(d, 0.75), d, s => (0.55 + 0.95 * smooth(0, 1.4, s) - 0.45 * smooth(1.9, 2.8, s)) * open, len0 * mixN(0.5, 1, open)); if (c.soft()) { const B = onto(m, digit(len0, 0.3, 0.08)); seated(c, B, B[0].a, 0.45 * open, { a: open }); dark(c, B, { a: smooth(0, 0.25, open), melt: 0.4 }); } });
        }
        K.figure(c, 'hero', H, 0.3, pose(t));
        foes.forEach((z, i) => answer(c, chest(mul(z, 1.05)), norm([z[0], 0.5, z[2]]), land + 1 + i % 2, t, 1.1, i));
        return;
      }
      if (p === 'run') {
        const x = -7 + 0.36 * Math.min(t, 34) + 2.4 * easeOut(clamp((t - 34) / 14, 0, 1)), H = [x, 0, 0], g = t * 0.75, k = 1 - smooth(34, 46, t), foes = [[1.0, 0, -0.5], [2.7, 0, 0.55], [4.2, 0, -0.35]];
        const run = u => mixPose(REST, { raiseR: 0.9 * Math.sin(u * 0.75), raiseL: -0.9 * Math.sin(u * 0.75), spreadR: 0.1, spreadL: 0.1, lean: 0.5, legR: -1.0 * Math.sin(u * 0.75), legL: 1.0 * Math.sin(u * 0.75), headPitch: -0.35 }, 1 - smooth(36, 48, u));
        foes.forEach((z, i) => foe(c, z, Math.PI, t, L, { hits: [[24 + i * 5, -0.35, 1, 0.45]], dir: [1, 0, 0], hot: u => bump(u, 21 + i * 5, 23 + i * 5, 40, 52), walk: 1, seed: i }));
        shade(c, H, 0, t, run, SUN(Math.PI - 0.5, 0.8));
        // your shadow, gone on ahead: a runner on the ground, scooping
        const sx = mixN(x + 0.4, 5.6, smooth(8, 42, t)), back = smooth(50, 66, t), q = [mixN(sx, x + 0.6, back), 0, 0.1];
        loner(c, q, [1, 0, 0], t, { a: smooth(6, 10, t) * (1 - smooth(60, 68, t)), k: 1.35, pose: { raiseR: 2.3 + 0.7 * Math.sin(t * 0.8), raiseL: 2.3 - 0.7 * Math.sin(t * 0.8), spreadR: 0.8, spreadL: 0.8, legR: 0, legL: 0 } });
        foes.forEach((z, i) => { const s = i % 2 ? 1 : -1; riser(c, add(z, [0.15, 0, s * 0.75]), [0, 0, -s], bump(t, 20 + i * 5, 24 + i * 5, 30 + i * 5, 38 + i * 5), 0.95, 1.0, { wrist: 0.4, side: s }); answer(c, add(z, [0, 0.4, 0]), [-0.7, 0.4, 0], 24 + i * 5, t, 0.9, i + 3); });
        return;
      }
      if (p === 'sneak') {
        const Z = [[1.9, 0, -0.75], [1.9, 0, 0.85]], H0 = [-3.6, 0, 0], turn = u => Math.PI + (Math.PI) * smooth(38, 45, u), wk = smooth(50, 96, t), H = lerp(H0, [3.4, 0, 2.5], wk), mv0 = bump(t, 48, 54, 92, 98), hy = mixN(0, yawTo(H0, [3.4, 0, 2.5]), smooth(46, 52, t));
        const pose = u => mixPose(play(u, [[0, LOW], [6, LOW], [14, REACH], [32, REACH], [42, LOW]]), { raiseR: 0.4, raiseL: 0.3, spreadR: 0.2, spreadL: 0.2, lean: 0.55, legR: 0.45 * Math.sin(u * 0.45), legL: -0.45 * Math.sin(u * 0.45), headPitch: -0.4 }, mv0);
        Z.forEach((z, i) => foe(c, z, u => turn(u - i * 3), t, L, { pose: u => ({ headPitch: 0.05, raiseR: 0.3, raiseL: 0.25, legR: 0.15 * Math.sin(u * 0.5) * bump(u, 38, 40, 45, 47), legL: -0.15 * Math.sin(u * 0.5) * bump(u, 38, 40, 45, 47) }), hot: u => i ? 0 : bump(u, 18, 21, 36, 44) }));
        shade(c, H, hy, t, pose, L);
        reach(c, H0, [2.1, 0, -0.6], smooth(8, 22, t) * (1 - smooth(34, 46, t)), { size: 1.3, w: 0.34, bow: -0.7, open: 0.4 });
        const tap = 0.35 + 0.5 * (Math.max(0, Math.sin(clamp((t - 27) / 9, 0, 1) * TAU * 1.0 - 0.3)) + Math.max(0, Math.sin(clamp((t - 31) / 9, 0, 1) * TAU - 0.3)) * 0.8);
        riser(c, [2.95, 0, -0.75], [-1, 0, 0], bump(t, 20, 27, 36, 41), tap * 0.75, 1.05, { wrist: 1.0, open: 0.15 });
        for (const s of [28, 33]) if (t > s && t < s + 7) crescent(c, [2.05, 1.62, -0.75], [0, 0, 1], 0.2 + 0.05 * (t - s), 1.0, 2, 0.1, 1 - (t - s) / 7);
        return;
      }
      const hold = p === 'hold', hit = hold ? 66 : 35, u0 = t - (hold ? 31 : 0), Z = [3.2, 0, 0], H = [-3.8, 0, 0], wait = hold ? bump(t, 18, 24, 58, 63) : 0;
      const F = foe(c, Z, Math.PI, t, L, { hits: [[hit, hold ? 3.0 : 1.7, 1, hold ? 1.1 : 0.6]], dir: norm([-0.95, 0, 0.25]), hot: u => bump(u, hold ? 14 : 23, hold ? 18 : 26, hit + 12, hit + 24), pose: u => ({ raiseR: 0.25, raiseL: 0.95, headPitch: hold ? 0.12 + 0.35 * bump(u, 40, 44, 54, 58) : 0 }) });
      if (t < hit) shield(c, F, Math.PI, 0); else if (c.solid()) { const e = t - hit, k = easeOut(clamp(e / 14, 0, 1)); c.box([Z[0] - 0.6 - 1.5 * k, Math.max(0.07, 1.1 + 0.9 * Math.sin(Math.PI * k) - 1.05 * k), 0.8 * k], 0.05, 0.5, 0.33, e < 14 ? 0.3 * e : 4.2, 0, Math.PI / 2 * k, PLANK, 1); }
      const pose = u => play(u, hold ? [[0, REST], [4, LOW], [12, REACH], [60, Object.assign({}, REACH, { lean: 0.75 })], [66, SNAP], [76, SNAP], [90, REST]] : [[0, REST], [5, LOW], [13, REACH], [29, REACH], [34, SNAP], [44, SNAP], [60, REST]]);
      shade(c, H, 0, t, pose, L);
      const k = smooth(hold ? 5 : 8, hold ? 18 : 25, t) * (1 - smooth(hit + 10, hit + 24, t));
      reach(c, H, [Z[0] + 0.1, 0, hold ? 0.45 : 0.1], k, { open: 0.4 + 0.6 * smooth(18, 26, t) - 0.35 * wait * (0.5 + 0.5 * Math.sin(t * 0.35)), size: 1.7 + 0.35 * wait });
      if (hold) for (let i = 0; i < 6; i++) { const a = i / 6 * TAU - 1.4, on1 = smooth(22 + i * 6, 25 + i * 6, t) * (1 - smooth(62, 66, t)); if (on1 > 0) crescent(c, [Z[0], 0.05, 0], UP, 1.05, a, 0.8, 0.13, on1); }
      riser(c, add(Z, [0.95, 0, -0.1]), [-1, 0, 0], bump(t, hit - 7, hit - 2, hit + 9, hit + 19), smooth(hit - 1, hit + 3, t) * 0.65, hold ? 2.5 : 1.7);
      answer(c, chest(Z), norm([-0.9, 0.35, 0.25]), hit - 0.5, t, hold ? 1.9 : 1.25, 5);
    },
  });

  // ---------------------------------------------------------------- move 2
  scene({
    id: 'gounder', name: 'Go Under', kind: 'Level 1 · core move', length: 112, night: false,
    cam: { target: [0.2, 0.7, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.55, dist: 9 },
    options: [{ key: 'p', label: 'Press', start: 0, values: [['tap', 'Tap'], ['run', 'Sprinting'], ['ride', 'Sneaking'], ['fall', 'In the air']] }],
    about: 'Your knees go and you fold straight down into your own shadow. What is left is a shadow with nobody standing in it, and it runs. It comes up out of whatever shadow it touches, behind whoever casts it, and they have about half a second to notice that theirs has two heads.',
    abouts: {
      run: 'Dive flat under their feet. The whole crowd is standing on the one thing you can move through, and none of them can hit the floor fast enough. You come up running.',
      ride: 'Slip into the shadow of whoever you look at and ride along. They walk through the gate for you. The only thing that gives you away is that they are casting one shadow too many.',
      fall: 'Off a tower, and your shadow is waiting at the bottom. You fall into it, however far down it is. There is no landing at all.',
    },
    aboutFor(o) { return this.abouts[o.p] || this.about; },
    beats: [[0, 'It\'s looking at you'], [10, 'The knees go'], [18, 'A shadow, with nobody in it'], [34, 'It meets the foe\'s'], [42, 'And there you are'], [56, 'It hasn\'t turned round yet'], [62, 'Struck']],
    beatsBy: {
      run: [[0, 'Four of them, and you running at them'], [16, 'Down'], [22, 'Flat, under their feet'], [44, 'Up, still running'], [54, 'They are looking at the wrong bit of grass']],
      ride: [[0, 'A guard on his round'], [14, 'You go under, and into his shadow'], [28, 'Two shadows. One is you'], [60, 'Through the gate'], [76, 'Up, behind him']],
      fall: [[0, 'A long way down'], [20, 'Your shadow opens'], [30, 'In'], [34, 'No landing'], [50, 'Up again, dusting your hands']],
    },
    beatsFor(o) { return this.beatsBy[o.p] || this.beats; },
    build: ['Under, you are a flat hitbox 0.2 high with its own mover; the body is hidden and held', 'It goes where a shadow could go. A torch in the gap stops it', 'Anyone can see it on lit ground, and hit it, and it hurts half as much again'],
    gate: [...WALL(1, 2, 3, -1.9, 0.5), ...WALL(1, 2, 3, -2.9, 0.5), ...WALL(1, 2, 2, -3.9, 0.5), ...WALL(1, 2, 1, 2.1, 0.5), ...WALL(1, 2, 1, 3.1, 0.5), ...WALL(1, 2, 1, 4.1, 0.5)],
    stage(c, o) { if (o.p === 'ride') { build(c, this.gate); shades(c, this.gate, PM()); } },
    camFor(o) { return o.p === 'fall' ? { target: [0, 2.1, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.42, dist: 9.6 } : o.p === 'ride' ? { target: [0, 0.7, 0.3], yaw: -Math.PI / 2 + 0.2, pitch: 0.62, dist: 8.8 } : { target: [0.3, 0.7, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.55, dist: 7.9 }; },
    draw(c, t) {
      const p = this.opt.p, L = PM();
      if (p === 'fall') {
        const y = 7.4 - 0.0098 * t * t, k = smooth(28, 32, t), up = smooth(46, 56, t), pose = u => play(u, [[0, { raiseR: 2.4, raiseL: 2.4, spreadR: 0.7, spreadL: 0.7, lean: 0.2, legR: 0.6, legL: -0.5 }], [26, { raiseR: 3.0, raiseL: 3.0, spreadR: 0.1, spreadL: 0.1, lean: 0, legR: 0.05, legL: -0.05 }], [46, REST], [60, REST]]);
        hole(c, [0, 0, 0], 0.4, REST, 0.35 + 1.1 * bump(t, 12, 28, 38, 44) - 0.35 * smooth(54, 62, t));
        if (t < 33) { if (c.solid()) K.figure(c, 'hero', [0, Math.max(-2.3, y), 0], 0.4, pose(t)); } else if (t > 45) sinking(c, 'hero', [0, 0, 0], 0.4, 1 - up, pose(t));
        if (t > 50) own(c, 'hero', [0, 0, 0], 0.4, pose(t), L, { a: smooth(52, 60, t) });
        ripple(c, [0, 0, 0], 0.4, 30, t); ripple(c, [0, 0, 0], 0.4, 47, t);
        // the tower you came off
        build(c, this.tower || (this.tower = WALL(-4, -2, 7, -2.2, 1)));
        shades(c, this.tower, L);
        return;
      }
      if (p === 'run') {
        const foes = [[-0.6, 0, -0.7], [0.5, 0, 0.75], [1.7, 0, -0.5], [2.6, 0, 0.7]], x = -7 + 0.42 * Math.min(t, 16) + 9.6 * smooth(14, 46, t) + 0.2 * Math.max(0, Math.min(t, 72) - 46), k = bump(t, 15, 19, 43, 48), H = [x, 0, 0], g = 0.8;
        const run = u => mixPose({ raiseR: 0.9 * Math.sin(u * g), raiseL: -0.9 * Math.sin(u * g), spreadR: 0.1, spreadL: 0.1, lean: 0.5, legR: -Math.sin(u * g), legL: Math.sin(u * g), headPitch: -0.35 }, REST, smooth(68, 78, u));
        foes.forEach((z, i) => foe(c, z, u => yawTo(z, [-4, 0, 0]) + (i % 2 ? 1 : -1) * 2.6 * smooth(46 + 3 * i, 58 + 3 * i, u), t, L, { hot: u => bump(u, 20 + 5 * i, 22 + 5 * i, 26 + 5 * i, 34 + 5 * i), pose: u => ({ headPitch: -0.55 * bump(u, 20 + 5 * i, 24 + 5 * i, 44 + 3 * i, 52 + 3 * i), lean: 0.2 * bump(u, 20 + 5 * i, 24 + 5 * i, 44 + 3 * i, 52 + 3 * i) }) }));
        if (k < 1) sinking(c, 'hero', H, 0, k, run(t));
        own(c, 'hero', H, 0, run(t + LEAD), L, { a: 1 - k });
        loner(c, add(H, [0.4, 0, 0]), [1, 0, 0], t, { a: k, k: 1.3, speed: 1.4 });
        ripple(c, [-1.1, 0, 0], 0, 16, t); ripple(c, [3.4, 0, 0], 0, 45, t);
        return;
      }
      if (p === 'ride') {
        const gx = u => -4.2 + 8.2 * smooth(4, 84, u), G = [gx(t), 0, 0], H0 = [-5.0, 0, 2.6], inn = smooth(16, 28, t), out = smooth(76, 84, t), k = smooth(10, 16, t), gp = { raiseR: 0.4 * Math.sin(t * 0.5), raiseL: -0.4 * Math.sin(t * 0.5), legR: -0.5 * Math.sin(t * 0.5), legL: 0.5 * Math.sin(t * 0.5) }, st = smooth(80, 88, t), gpose = u => mixPose(gp, { raiseR: 0.1, raiseL: 0.1 }, st);
        if (c.solid()) K.figure(c, 'villager', G, 0, gpose(t));
        const al = falls(L, G)[0], pass = add(G, mul(al, 0.2));
        plain(c, 'villager', G, 0, gpose(t), L, { hot: bump(t, 26, 29, 32, 44) });
        // the passenger: the same feet, one head too many
        if (inn > 0 && out < 1) { const S = outline('hero', G, 0.7, Object.assign({}, gpose(t + 3), { raiseR: 2.2, spreadR: 0.5 }), SUN(Math.PI - 0.5 - 0.62 - 0.1 * Math.sin(t * 0.12), 0.46)); ink(c, rows(S.polys, 0.07), S.map, { a: smooth(24, 30, t) * (1 - out), rim: 0.4, soft: fallen(0.02, 0.06, 0.2), deep: (u, v) => 0.1 + 0.35 * smooth(0.6, 3, v), fine: 0.016 }); }
        if (t < 16) { sinking(c, 'hero', H0, -0.6, k, LOW); own(c, 'hero', H0, -0.6, LOW, L, { a: 1 - k }); }
        else if (t < 30) loner(c, lerp(H0, add(pass, [0.4, 0, 0.3]), inn), norm(sub(pass, H0)), t, { a: 1 - smooth(25, 29, t), k: 1.1, speed: 1.4 });
        const Hb = [gx(84) - 1.0, 0, 0.35]; ripple(c, Hb, 0, 77, t); if (t > 76) { sinking(c, 'hero', Hb, 0, 1 - out, LOW); own(c, 'hero', Hb, 0, LOW, L, { a: out }); }
        ripple(c, H0, -0.6, 11, t);
        return;
      }
      const H0 = [-3.9, 0, 0], Z = [2.4, 0, 0], B = [3.65, 0, 0.15], k = smooth(9, 16, t), run = smooth(16, 36, t), up = smooth(39, 47, t), hit = 62;
      const pose = u => play(u, [[0, LOW], [44, LOW], [52, LOW], [58, { raiseR: 2.4, raiseL: -0.3, spreadR: 0.1, spreadL: 0.4, lean: 0.1, legR: 0.6, legL: -0.5, headPitch: -0.1 }], [62, { raiseR: 1.0, raiseL: -0.6, spreadR: 0, spreadL: 0.5, lean: 0.65, legR: 0.9, legL: -0.6, headPitch: -0.3 }], [72, REACH], [86, REST]]);
      foe(c, Z, Math.PI, t, L, { hits: [[hit, 1.6, 1]], dir: [-1, 0, 0], hot: u => bump(u, 32, 36, 48, 56), pose: u => ({ headPitch: -0.35 * bump(u, 22, 26, 52, 58) }) });
      if (t < 17) { hole(c, H0, 0, LOW, bump(t, 5, 12, 16, 22)); sinking(c, 'hero', H0, 0, k, LOW); own(c, 'hero', H0, 0, LOW, L, { a: 1 - k }); }
      ripple(c, H0, 0, 11, t); ripple(c, B, Math.PI, 40, t);
      if (t > 14 && t < 42) loner(c, lerp(H0, B, run), [1, 0, 0], t, { a: smooth(14, 17, t) * (1 - smooth(37, 41, t)), k: 1.15, speed: 1.5 });
      if (t > 37) { hole(c, B, Math.PI, LOW, bump(t, 36, 41, 48, 55)); sinking(c, 'hero', B, Math.PI, 1 - up, pose(t)); own(c, 'hero', B, Math.PI, pose(t + LEAD), L, { a: up }); }
      answer(c, chest(Z), [-1, 0.3, 0], hit, t, 1.2, 8);
    },
  });

  // ---------------------------------------------------------------- move 3
  scene({
    id: 'stayput', name: 'Stay Put', kind: 'Level 3 · core move', length: 120, night: false,
    cam: { target: [1.4, 0.7, 0], yaw: -Math.PI / 2 + 0.45, pitch: 0.5, dist: 7.4 },
    camFor(o) { return o.p === 'fly' ? { target: [0, 2.0, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.4, dist: 9.8 } : o.p === 'catch' ? { target: [-0.2, 1.6, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.45, dist: 8.4 } : { target: [0.9, 0.7, 0], yaw: -Math.PI / 2 + 0.45, pitch: 0.52, dist: 6.4 }; },
    options: [{ key: 'p', label: 'Press', start: 0, values: [['tap', 'Tap'], ['fly', 'A flyer'], ['hold', 'Hold'], ['catch', 'In the air']] }],
    about: 'Hands climb out of the foe\'s own shadow and take it by the legs. It can still turn and swing at whatever comes near, but it isn\'t going anywhere. And because the hands are its own shadow\'s, anyone who moves the light sets it free.',
    abouts: {
      fly: 'A flyer thinks it\'s safe up there. But its shadow is on the ground like everyone else\'s, so that is where the hands come from, and they are as long as they need to be.',
      hold: 'Keep holding and they pull. To the knees, then the waist, then the neck. In the dark it goes right under, and is coughed up again when you let go.',
      catch: 'You fall, or a friend does, and one great hand gets up off the ground and catches them.',
    },
    aboutFor(o) { return this.abouts[o.p] || this.about; },
    beats: [[0, 'It\'s coming'], [14, 'Your hand closes'], [20, 'Its shadow stops walking'], [23, 'So does it'], [30, 'Held by the legs'], [50, 'It can turn. It can\'t leave'], [86, 'Three seconds']],
    beatsBy: {
      fly: [[0, 'Up there, out of reach'], [16, 'But look where its shadow is'], [24, 'Hands come up out of it'], [42, 'Got it'], [54, 'Down'], [68, 'On the ground, like anybody']],
      hold: [[0, 'Dusk'], [16, 'Held'], [34, 'To the knees'], [48, 'The waist'], [62, 'The neck'], [76, 'Gone'], [96, 'And given back']],
      catch: [[0, 'A friend, falling'], [16, 'A hand gets up'], [26, 'Caught'], [44, 'And set down']],
    },
    beatsFor(o) { return this.beatsBy[o.p] || this.beats; },
    build: ['A hold in the shared Captives, tied to the light that makes the shadow: move the lamp and it lets go', 'The body stops on the server two ticks after its shadow does, so the drawing is never late', 'Bosses are only slowed, and players never held over 1.5 seconds'],
    draw(c, t) {
      const p = this.opt.p, day = c.daylight > 0.7, L = SUN(Math.PI - 0.6, p === 'hold' ? 0.3 : 0.55);
      if (p === 'fly') {
        const H = [-4.2, 0, 1.2], y = u => mixN(4.7 + 0.15 * Math.sin(u * 0.2), 0.35, smooth(50, 64, u) ** 1.4), P = u => [1.9 + 0.5 * Math.cos(u * 0.09) * (1 - smooth(30, 42, u)), y(u), 0.4 * Math.sin(u * 0.09) * (1 - smooth(30, 42, u))], held = bump(t, 40, 44, 100, 110), q = P(t), sh = SUN(Math.PI - 0.6, 1.1);
        const flap = u => Math.sin(u * (0.35 + 0.35 * smooth(40, 46, u) * (1 - smooth(62, 68, u)))) * (1 - 0.7 * smooth(62, 70, u)), fy = u => Math.PI + 0.35 * Math.sin(u * 0.05);
        body(c, 'phantom', q, fy(t), { flap: flap(t), tumble: 0.5 * bump(t, 42, 46, 60, 70) });
        plain(c, 'phantom', q, fy(t), { flap: flap(t + 2) }, sh, { hot: bump(t, 18, 22, 90, 104) });
        const pose = u => play(u, [[0, REST], [6, LOW], [14, REACH], [40, Object.assign({}, REACH, { raiseR: 1.9 })], [52, SNAP], [60, { raiseR: 0.3, raiseL: -0.3, spreadR: 0.1, spreadL: 0.5, lean: 0.7, legR: 0.8, legL: -0.6, headPitch: -0.4 }], [92, LOW], [108, REST]]);
        shade(c, H, -0.15, t, pose, L); reach(c, H, [q[0] + 0.6, 0, q[2]], smooth(8, 22, t) * (1 - smooth(96, 110, t)), { size: 1.5, bow: 0.4 });
        const g = mv0 => { const [gx, gz] = cast(sh, q); return [gx, 0, gz]; }, G = g();
        for (const [i, a] of [[0, 0.4], [1, 2.6], [2, 4.4]]) { const o = add(G, [0.55 * Math.cos(a), 0, 0.55 * Math.sin(a)]), k = smooth(22 + i * 3, 42 + i * 2, t) * (1 - smooth(98, 110, t)); if (k <= 0) continue;
          const to = sub(add(q, [0.4 * Math.cos(a), 0, 0.45 * Math.sin(a)]), o), hd = Math.hypot(to[0], to[2]), dir = hd < 0.1 ? [1, 0, 0] : [to[0] / hd, 0, to[2] / hd], tall = Math.max(1.5, Math.hypot(hd, to[1]) + 0.35) * k, inc = Math.atan2(Math.max(0.3, to[1]), hd), sd = [-dir[2], 0, dir[0]], sway = 0.22 * Math.sin(t * 0.13 + i * 2) * k;
          const arm = Math.max(0.1, tall - 1.15);
          const map = (u, v) => { const x = v / tall, an = mixN(1.55, inc, smooth(0, 0.6, x)), over = held * 1.3 * smooth(arm + 0.4, arm + 1.3, v); const hz = v * Math.cos(inc) * smooth(0, 1, x) + 0.35 * over, vy = v * Math.sin(inc) - 0.25 * over; return [o[0] + dir[0] * hz + sd[0] * (u + sway * Math.sin(Math.PI * x)), Math.max(0.03, vy), o[2] + dir[2] * hz + sd[2] * (u + sway * Math.sin(Math.PI * x))]; };
          if (c.soft()) { const B = onto((u, v) => map(u, v + arm), handBones(0.9 - 0.6 * held, 1.1, 1, arm, 1.25, 0.3 + 1.3 * held, [0.13, 0.3])); seated(c, B, o, 0.4 * k, { a: k }); dark(c, B, { a: smooth(0, 0.2, k), melt: 0.5, most: 340 }); } }
        for (let i = 0; i < 1; i++) answer(c, add(P(64), [0, 0.2, 0]), [0, 0.6, 0.2], 63, t, 1.3, 9);
        return;
      }
      if (p === 'catch') {
        const y = Math.max(1.35, 8.5 - 0.011 * t * t), got = 25.5, dn = smooth(46, 62, t), F = [1.6, t < got ? y : mixN(1.35 - 0.3 * bump(t, 25, 28, 30, 38), 0, dn), 0], H = [-3.6, 0, 0.6], fp = u => u < got ? { raiseR: 2.3 + 0.4 * Math.sin(u * 0.9), raiseL: 2.3 - 0.4 * Math.sin(u * 0.9), spreadR: 0.8, spreadL: 0.8, legR: 0.6, legL: -0.5, tumble: -0.5 } : mixPose({ raiseR: 1.3, raiseL: 1.3, spreadR: 0.6, spreadL: 0.6, legR: 1.2, legL: 0.9, lean: -0.2, headPitch: 0.2, tumble: -0.5 }, REST, smooth(44, 60, u));
        K.figure(c, 'villager', F, 0.2, fp(t));
        const pose = u => play(u, [[0, { raiseR: 0.3, raiseL: 0.2, headPitch: 0.7, lean: 0 }], [6, LOW], [14, REACH], [22, { raiseR: 1.5, raiseL: 1.4, spreadR: 0.1, spreadL: 0.1, lean: 0.4, legR: 0.7, legL: -0.6, headPitch: 0.1 }], [44, { raiseR: 1.5, raiseL: 1.4, spreadR: 0.1, spreadL: 0.1, lean: 0.4, legR: 0.7, legL: -0.6, headPitch: 0.1 }], [60, LOW], [72, REST]]);
        shade(c, H, 0, t, pose, L); reach(c, H, [0.6, 0, 0], smooth(5, 15, t) * (1 - smooth(60, 74, t)), { size: 1.6 });
        // the great hand: palm up, cupped, knuckles on the ground
        const k = smooth(12, 24, t) * (1 - dn);
        if (k > 0.01 && c.soft()) { const m = (u, v) => { const x = clamp((v + 0.9) / 3.4, 0, 1), cup = 0.55 * (u * u) / 1.2; const hgt = k * (0.1 + 1.15 * smooth(0, 0.45, x) + 1.15 * smooth(0.6, 1, x) + cup) - (t > got ? 0.3 * bump(t, 25, 28, 30, 38) : 0) * smooth(0, 0.4, x); return [0.1 + 2.9 * x - 0.25 * smooth(0.75, 1, x), Math.max(0.03, hgt), u]; }; const B = onto(m, handBones(0.9, 1.1, 1, 0.5 * 2.6, 2.6, 0.35, [0.12, 0.4])); seated(c, B, [0.3, 0, 0], 0.9 * k, { a: k }); dark(c, B, { a: smooth(0, 0.15, k), melt: 0.45, most: 380 }); }
        if (t < 12) plain(c, 'villager', [1.6, 0, 0], 0.2, fp(t), SUN(Math.PI - 0.6, 1.2)); else if (dn > 0.5) plain(c, 'villager', F, 0.2, fp(t), L, { a: dn });
        if (t > got && t < got + 9) crescent(c, [1.6, 1.3, 0], UP, 0.8 + 0.1 * (t - got), 0.5, 2.6, 0.2, 1 - (t - got) / 9);
        return;
      }
      const hold = p === 'hold', stop = 21, x = u => 4.2 - 0.075 * Math.min(u, stop), Z = [x(t), 0, 0], H = [-2.6, 0, 0.3];
      const down = hold ? 0.55 * smooth(28, 38, t) + 0.42 * smooth(44, 52, t) + 0.5 * smooth(58, 66, t) + 0.8 * smooth(72, 80, t) : 0, out = hold ? smooth(92, 99, t) : 0, tug = u => bump(u, stop + 2, stop + 5, hold ? 70 : 84, hold ? 78 : 90) * Math.sin(u * 0.55);
      const yaw = u => Math.PI + (hold ? 0.25 : 0.9) * Math.sin((u - 44) * 0.09) * bump(u, 42, 48, hold ? 60 : 78, hold ? 70 : 86);
      const fp = u => ({ lean: 0.22 * tug(u) - 0.25 * bump(u, stop + 1, stop + 3, stop + 6, stop + 12), raiseR: 1.42 + 0.5 * tug(u + 1) + 1.1 * down * 0.6, raiseL: 1.36 - 0.5 * tug(u + 2) + 1.1 * down * 0.6, headPitch: 0.35 * smooth(0.6, 1.3, down) - 0.35 * bump(u, 28, 32, 40, 46) });
      const pos = [Z[0], -down * (1 - out) + 1.3 * Math.sin(Math.PI * out) * (out < 1 ? 1 : 0), 0];
      if (down < 1.98 * 1.2 || out > 0) body(c, 'zombie', add(pos, [0, out > 0 ? 0 : 0, 0]), yaw(t) + (hold ? 0 : 0), Object.assign(fp(t), { legR: t < stop ? 0.5 * Math.sin(t * 0.5) : 0.12, legL: t < stop ? -0.5 * Math.sin(t * 0.5) : -0.12, tumble: out > 0 ? -1.5 * smooth(0.4, 1, out) : 0 }));
      const sp = t < stop - LEAD ? 0.5 * Math.sin((t + LEAD) * 0.5) : 0.1;
      if (down < 0.5) plain(c, 'zombie', Z, yaw(t), Object.assign(fp(t + LEAD), { legR: sp, legL: -sp }), L, { hot: bump(t, 18, 20, 82, 96) });
      else if (c.soft()) { const r = 0.85 + 0.35 * Math.min(1, down); ink(c, rows([Array.from({ length: 26 }, (_, i) => { const a = i / 26 * TAU, q = r * (1 + 0.1 * Math.sin(a * 3 + 1) + 0.05 * Math.sin(a * 5 + t * 0.1)); return [q * Math.cos(a), q * Math.sin(a)]; })], 0.06), (u, v) => [Z[0] + u, 0.025, v], { ...DEPTH, a: 1 - smooth(104, 114, t), deep: (u, v) => 1.05 - 0.9 * Math.hypot(u, v), du: 0.7, dv: 0.6 }); }
      const pose = u => play(u, hold ? [[0, LOW], [8, REACH], [18, Object.assign({}, REACH, { raiseL: 1.1 })], [30, { raiseR: 0.7, raiseL: 0.6, spreadR: 0.1, spreadL: 0.1, lean: 0.8, legR: 0.8, legL: -0.8, headPitch: -0.5 }], [80, { raiseR: 0.4, raiseL: 0.3, spreadR: 0.15, spreadL: 0.15, lean: 0.95, legR: 0.95, legL: -0.8, headPitch: -0.6 }], [90, LOW], [98, SNAP], [112, REST]] : [[0, REST], [8, LOW], [14, REACH], [20, { raiseR: 1.0, raiseL: -0.4, spreadR: 0, spreadL: 0.4, lean: 0.5, legR: 0.6, legL: -0.6, headPitch: -0.4 }], [84, { raiseR: 1.0, raiseL: -0.4, spreadR: 0, spreadL: 0.4, lean: 0.5, legR: 0.6, legL: -0.6, headPitch: -0.4 }], [98, REST]]);
      shade(c, H, 0, t, pose, L);
      reach(c, H, [Z[0] - 0.4, 0, 0.1], smooth(6, 18, t) * (1 - smooth(hold ? 88 : 86, 104, t)), { size: 1.4, open: 1 - 0.7 * smooth(17, 21, t) });
      const n = hold ? 7 : 5, eye = c.camera(), hs = Array.from({ length: n }, (_, i) => { const a = i / n * TAU + 0.5; return [a, add(Z, [0.62 * Math.cos(a), 0, 0.62 * Math.sin(a)]), i]; }).sort((a, b) => dist(b[1], eye) - dist(a[1], eye));
      hs.forEach(([a, q, i]) => riser(c, q, [-Math.cos(a), 0, -Math.sin(a)], bump(t, 17 + i, 24 + i, 84, hold ? 92 : 94), smooth(22 + i, 29 + i, t) * (0.75 + 0.1 * Math.sin(t * 0.4 + i)), hold ? 0.95 - 0.2 * Math.min(1, down) - 0.36 * smooth(0.9, 1.4, down) : 0.85 + 0.2 * (i % 2), { wrist: 0.35 + 0.35 * (i % 3) * 0.6 * (hold ? 1 - 0.5 * Math.min(1, down) : 1), side: i % 2 ? 1 : -1 }));
      if (hold) { ripple(c, Z, 0, 74, t); ripple(c, Z, 0, 92, t); }
    },
  });

  // ---------------------------------------------------------------- move 4
  scene({
    id: 'lightsout', name: 'Lights Out', kind: 'Level 6 · core move', length: 132, night: true,
    cam: { target: [0.6, 0.8, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.55, dist: 10 },
    camFor(o) { return o.p === 'dusk' ? { target: [0, 0.5, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.75, dist: 11.4 } : o.p === 'carry' ? { target: [0, 0.6, 0.2], yaw: -Math.PI / 2 + 0.25, pitch: 0.72, dist: 10 } : { target: [0.3, 0.9, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.55, dist: 8 }; },
    options: [{ key: 'p', label: 'Press', start: 0, values: [['tap', 'Tap'], ['dusk', 'Hold'], ['carry', 'Sneaking']] }],
    about: 'A hand closes over the light you look at. Nothing is broken, and nobody\'s torch is taken: it is still burning in there. Thirty seconds later the hand opens. But until then, whoever was standing in its light is standing in the dark, and the dark is yours.',
    abouts: {
      dusk: 'Hold it and draw the dusk in. Every light for twelve blocks round you is covered, nearest first, until there is one shadow and everybody is in it. By day the ground dims as if a cloud had stopped overhead.',
      carry: 'Or take the light with you. It goes out there and it\'s in your closed fist. Set it down somewhere else, and every shadow near it swings round to where you wanted it.',
    },
    aboutFor(o) { return this.abouts[o.p] || this.about; },
    beats: [[0, 'A lamp, and two who feel safe beside it'], [14, 'Your hand goes up its post'], [28, 'Closes'], [34, 'Dark'], [42, 'And there you are, all round them'], [104, 'The hand opens. Still burning']],
    beatsBy: {
      dusk: [[0, 'Four lamps'], [12, 'You draw it in, with both hands'], [20, 'The nearest goes'], [28, 'And the next'], [44, 'One shadow, and everybody in it'], [104, 'They come back as they went']],
      carry: [[0, 'The lamp is on the wrong side: their shadows fall away from you'], [16, 'A hand over it'], [26, 'And it\'s in your fist'], [46, 'Set it down over there'], [56, 'Every shadow swings round'], [70, 'To you'], [80, 'Close your hand']],
    },
    beatsFor(o) { return this.beatsBy[o.p] || this.beats; },
    build: ['No block is ever changed: the light is on a list of covered ones, and asked how bright it is, it says nothing', 'Everyone\'s builds are safe, and so are their farms: no monster appears in a dark you made', 'Setting a light down is the same list, with a place and a time on it'],
    draw(c, t) {
      const p = this.opt.p, day = c.daylight > 0.7;
      if (p === 'dusk') {
        const lamps = [[2.3, 0, 0.9], [-1.8, 0, -2.4], [-3.6, 0, 2.2], [4.3, 0, -2.6]].sort((a, b) => len(a) - len(b)), on1 = i => 1 - bump(t, 18 + i * 8, 24 + i * 8, 106 + (3 - i) * 4, 112 + (3 - i) * 4), H = [0, 0, 0.4], dk = bump(t, 16, 50, 104, 124), foes = [[3.3, 0, 0.1], [1.7, 0, 2.6], [-2.7, 0, -1.6], [-4.4, 0, 1.2], [3.6, 0, -3.3]];
        if (day && c.soft()) { const N = 5, M = 44, R = 1.2 + 6.6 * dk, f = x => 0.62 * dk * (1 - smooth(0.82, 1, x)); for (let j = 0; j < N; j++) for (let i = 0; i < M; i++) { const e = [0, 0.4, 0.7, 0.85, 0.94, 1], q = (k, m) => [H[0] + R * k * Math.cos(m / M * TAU), 0.008, H[2] + R * k * Math.sin(m / M * TAU)]; c.quad(q(e[j], i), q(e[j + 1], i), q(e[j + 1], i + 1), q(e[j], i + 1), INK, f(e[j]), f(e[j + 1]), f(e[j + 1]), f(e[j])); } }
        lamps.forEach((l, i) => pool(c, [l[0], 1.6, l[2]], 4.4, on1(i)));
        const near = z => lamps.map((l, i) => [dist(l, z), i]).sort((a, b) => a[0] - b[0])[0][1];
        foes.forEach((z, j) => { const i = near(z), LL = day ? SUN(-2.3, 0.7) : LAMP(lamps[i][0], 2.6, lamps[i][2]), k = on1(i), y0 = yawTo(z, H); const FF = u => ({ headPitch: 0.3 * Math.sin(u * 0.2 + j) * dk, raiseR: 1.42 - 0.9 * dk, raiseL: 1.36 - 0.9 * dk }); body(c, 'zombie', z, y0 + 0.9 * Math.sin(t * 0.07 + j * 2) * smooth(40, 52, t) * (1 - smooth(106, 114, t)), FF(t)); if (day || k > 0.02) plain(c, 'zombie', z, y0, FF(t + LEAD), LL, { a: day ? 1 : k }); });
        lamps.forEach((l, i) => torch(c, l, on1(i)));
        const pose = u => play(u, [[0, REST], [8, { raiseR: 1.5, raiseL: 1.5, spreadR: 1.3, spreadL: 1.3, lean: 0.05, legR: 0.2, legL: -0.2, headPitch: 0.1 }], [22, { raiseR: 1.3, raiseL: 1.3, spreadR: 0.2, spreadL: 0.2, lean: 0.35, legR: 0.4, legL: -0.4, headPitch: -0.2 }], [46, { raiseR: 1.0, raiseL: 1.0, spreadR: 0, spreadL: 0, lean: 0.6, legR: 0.7, legL: -0.7, headPitch: -0.4 }], [104, { raiseR: 1.0, raiseL: 1.0, spreadR: 0, spreadL: 0, lean: 0.6, legR: 0.7, legL: -0.7, headPitch: -0.4 }], [116, REST]]);
        K.figure(c, 'hero', H, 0.2, pose(t)); own(c, 'hero', H, 0.2, pose(t + LEAD), SUN(-2.3, 0.7));
        lamps.forEach((l, i) => { const d = norm([l[0] - H[0], 0, l[2] - H[2]]), b = bump(t, 6 + i * 8, 18 + i * 8, 108 + (3 - i) * 4, 120 + (3 - i) * 4); reach(c, H, sub(l, mul(d, 0.4)), b, { size: 1.0, w: 0.26, bow: 0.5 * (i % 2 ? 1 : -1), open: 0.6 }); riser(c, sub(l, mul(d, 0.42)), d, bump(t, 14 + i * 8, 20 + i * 8, 108 + (3 - i) * 4, 116 + (3 - i) * 4), 0.35 + 0.6 * bump(t, 18 + i * 8, 24 + i * 8, 106 + (3 - i) * 4, 112 + (3 - i) * 4), 1.05, { wrist: 0.95 }); });
        return;
      }
      if (p === 'carry') {
        const A = [-3.4, 0, -0.4], B = [4.6, 0, -0.9], H = [-4.9, 0, 1.2], foes = [[0.6, 0, -1.5], [1.6, 0, 0.5], [-0.1, 0, 1.5]], out = smooth(16, 24, t), set = smooth(50, 60, t), back = smooth(112, 122, t);
        const at1 = add(A, [0, 2.6, 0]), at2 = add(B, [0, 2.6, 0]), lit1 = (1 - out) + back, lit2 = set * (1 - smooth(106, 114, t));
        pool(c, [A[0], 1.6, A[2]], 7, lit1); pool(c, [B[0], 0.4, B[2]], 7.5, lit2);
        const LL = lit1 > 0.02 ? LAMP(...at1) : LAMP(...at2), k = Math.max(lit1, lit2), sunA = -2.3 + 2.2 * smooth(50, 72, t) * (1 - smooth(106, 118, t)), D = SUN(day ? sunA : -2.3, 0.6);
        // a second lamp arriving: the shadows swing, they don't jump
        const swing = lerp([1.0, 6, -5.5], at2, smooth(50, 68, t)), LS = day ? D : lit1 > 0.02 ? LL : LAMP(...swing);
        const got = 82;
        foes.forEach((z, i) => foe(c, z, u => yawTo(z, A) + 2.4 * smooth(54 + 2 * i, 64 + 2 * i, u) * (1 - smooth(got, got + 1, u)), t, null, { hits: [[got + i, 1.6, 1]], dir: norm(sub(H, z)) }));
        foes.forEach((z, i) => { const F = foePose(z, yawTo(z, A) + 2.4 * smooth(54 + 2 * i, 64 + 2 * i, t), t + 1, { hits: [[got + i, 1.6, 1]], dir: norm(sub(H, z)) }); if (day || k > 0.02) plain(c, 'zombie', F.p[1] > 0.05 ? [F.p[0], 0, F.p[2]] : F.p, F.y, F.pose, LS, { a: day ? 1 : k, hot: bump(t, 72, 76, got + 10, got + 20) }); });
        torch(c, A, lit1);
        const pose = u => play(u, [[0, LOW], [6, REACH], [22, REACH], [30, { raiseR: 1.0, raiseL: 0.2, spreadR: -0.2, spreadL: 0.2, lean: 0.15, legR: 0.1, legL: -0.1, headPitch: -0.45 }], [44, { raiseR: 1.0, raiseL: 0.2, spreadR: -0.2, spreadL: 0.2, lean: 0.15, legR: 0.1, legL: -0.1, headPitch: -0.45 }], [52, REACH], [70, REACH], [76, LOW], [82, SNAP], [98, REST]]);
        K.figure(c, 'hero', H, -0.2, pose(t)); own(c, 'hero', H, -0.2, pose(t + LEAD), day ? D : LAMP(...(lit1 > 0.02 ? at1 : at2)), { rim: 0.8 });
        reach(c, H, add(A, [-0.3, 0, 0.1]), bump(t, 4, 14, 24, 32), { size: 1.0, w: 0.28 }); riser(c, add(A, [-0.4, 0, 0.1]), [1, 0, 0], bump(t, 12, 18, 24, 32), 0.4 + 0.6 * smooth(16, 22, t), 1.05, { wrist: 0.95 });
        const hand = K.hand(H, -0.2, pose(t), 1), hl = bump(t, 28, 33, 46, 50);
        if (c.solid() && hl > 0.3) c.box(hand, 0.1, 0.1, 0.1, 0.5, 0.4, 0, mixc(EMBER, [2.6, 1.9, 0.9], hl), 1); if (c.glow() && hl > 0) c.glowAt(hand, 0.55, FLAME, 0.7 * hl);
        const go = smooth(48, 56, t); reach(c, H, B, bump(t, 46, 55, 62, 74), { size: 1.2, w: 0.3, bow: 2.4, open: 0.2 + 0.8 * smooth(55, 60, t) });
        if (lit2 > 0) { if (c.solid()) c.box(add(B, [0, 0.16, 0]), 0.13, 0.16, 0.13, 0, 0, 0, mixc(rgb(0x2b2523), [2.6, 1.9, 0.9], lit2), 1); if (c.glow()) c.glowAt(add(B, [0, 0.3, 0]), 0.8, FLAME, 0.75 * lit2); }
        foes.forEach((z, i) => { const d = norm(sub(H, z)); reach(c, H, add(z, mul(d, 1.6)), bump(t, 68 + i, 78 + i, 88, 98), { size: 1.3, w: 0.3, bow: 0.4 * (i - 1) }); riser(c, sub(z, mul(d, 0.95)), d, bump(t, got - 6 + i, got - 1 + i, got + 9, got + 18), 0.65 * smooth(got - 1 + i, got + 3 + i, t), 1.6); answer(c, chest(z), add(d, [0, 0.35, 0]), got + i, t, 1.15, i); });
        return;
      }
      const T0 = [1.6, 0, 0], H = [-3.7, 0, 0.5], on1 = 1 - bump(t, 28, 33, 104, 110), foes = [[3.1, 0, -0.9], [2.7, 0, 1.4]], L = day ? SUN(Math.PI - 0.6, 0.6) : LAMP(1.6, 2.7, 0);
      pool(c, [1.6, 1.6, 0], 7, on1);
      foes.forEach((z, i) => { const hd = 48 + i * 5, y = u => yawTo(z, H) + (1.2 * Math.sin(u * 0.11 + i * 2)) * bump(u, 38, 44, 92, 100), G = u => ({ raiseR: 0.3 + 0.9 * bump(u, hd, hd + 4, 92, 100), raiseL: 0.25 + 0.9 * bump(u, hd + 2, hd + 6, 92, 100), headPitch: 0.3 * Math.sin(u * 0.25 + i) * bump(u, 38, 42, 92, 100), lean: 0.15 * Math.sin(u * 0.5) * bump(u, hd, hd + 4, 90, 98) }); body(c, 'zombie', z, y(t), G(t)); if (day || on1 > 0.02) plain(c, 'zombie', z, y(t), G(t + LEAD), L, { a: day ? 1 : on1 });
        const eye = c.camera(); Array.from({ length: 5 }, (_, j) => j / 5 * TAU + i).map(a => [a, add(z, [0.85 * Math.cos(a), 0, 0.85 * Math.sin(a)])]).sort((a, b) => dist(b[1], eye) - dist(a[1], eye)).forEach(([a, q], j) => riser(c, q, [-Math.cos(a), 0, -Math.sin(a)], bump(t, hd - 8 + j, hd + j, 92, 101), 0.65 * smooth(hd - 2 + j, hd + 6 + j, t), 1.25, { wrist: 0.7 })); });
      torch(c, T0, on1);
      const pose = u => play(u, [[0, LOW], [8, REACH], [20, Object.assign({}, REACH, { raiseR: 1.7 })], [30, SNAP], [44, LOW], [100, LOW], [108, REST]]);
      K.figure(c, 'hero', H, 0, pose(t)); own(c, 'hero', H, 0, pose(t + LEAD), day ? L : LAMP(1.6, 2.7, 0), { rim: 0.85 });
      reach(c, H, [1.15, 0, 0.05], bump(t, 6, 20, 106, 118), { size: 1.2, w: 0.34, open: 0.7 });
      riser(c, [1.05, 0, 0.05], [1, 0, 0], bump(t, 18, 27, 106, 116), 0.4 + 0.6 * bump(t, 27, 33, 103, 109), 1.35, { wrist: 0.75, open: 0.6 });
    },
  });

  // ---------------------------------------------------------------- hand shadows: beasts cut out of the dark, in profile
  /** A thick line through points as one outline: w is its half width at each point. */
  function limb(pts, w) {
    const l = [], r = [];
    pts.forEach((p, i) => { const a = pts[Math.max(0, i - 1)], b = pts[Math.min(pts.length - 1, i + 1)], d = Math.hypot(b[0] - a[0], b[1] - a[1]) || 1, n = [-(b[1] - a[1]) / d, (b[0] - a[0]) / d], q = Array.isArray(w) ? w[i] : w; l.push([p[0] + n[0] * q, p[1] + n[1] * q]); r.unshift([p[0] - n[0] * q, p[1] - n[1] * q]); });
    return l.concat(r);
  }
  /** A smooth line through a few points, for necks and antlers. */
  const curve = (P, n = 5) => { const out = []; for (let i = 0; i + 1 < P.length; i++) { const a = P[Math.max(0, i - 1)], b = P[i], d = P[i + 1], e = P[Math.min(P.length - 1, i + 2)]; for (let j = 0; j < n; j++) { const k = j / n, f = (x, y, z, w) => 0.5 * (2 * y + (z - x) * k + (2 * x - 5 * y + 4 * z - w) * k * k + (3 * y - x - 3 * z + w) * k * k * k); out.push([f(a[0], b[0], d[0], e[0]), f(a[1], b[1], d[1], e[1])]); } } out.push(P[P.length - 1]); return out; };
  const round = (u, v, r, n = 14) => Array.from({ length: n }, (_, i) => [u + r * Math.cos(i / n * TAU), v + r * Math.sin(i / n * TAU)]);
  const spin = (polys, o, a) => { const cs = Math.cos(a), sn = Math.sin(a); return polys.map(q => q.map(([u, v]) => [o[0] + (u - o[0]) * cs - (v - o[1]) * sn, o[1] + (u - o[0]) * sn + (v - o[1]) * cs])); };
  const tooth = (u, v, w, h) => [[u - w, v], [u + w, v], [u + w * 0.2, v + h]];
  const SHAPES = {
    /** Jaws hinged low on the left, looking along +u. open: 0 shut to 1. */
    crocodile(open) {
      const h = [0, 0.42], up = [[[-0.55, 0.42], [-0.45, 0.95], [-0.05, 1.12], [0.3, 1.0], [0.42, 1.14], [0.68, 1.12], [0.82, 0.92], [1.6, 0.72], [2.3, 0.7], [2.5, 0.82], [2.72, 0.76], [2.78, 0.55], [2.7, 0.42]], ...[0.75, 1.05, 1.35, 1.65, 1.95, 2.25, 2.55].map((u, i) => tooth(u, 0.45, 0.1, -0.2 - 0.07 * (i % 2)))];
      const low = [[[-0.6, 0.45], [2.62, 0.42], [2.66, 0.28], [1.8, 0.1], [0.5, 0.0], [-0.6, 0.0]], ...[0.9, 1.2, 1.5, 1.8, 2.1, 2.42].map((u, i) => tooth(u, 0.4, 0.09, 0.17 + 0.06 * (i % 2)))];
      const U = spin(up, h, 0.02 + 0.95 * open), eye = spin([round(0.5, 1.0, 0.075)], h, 0.02 + 0.95 * open);
      return { polys: [...U, ...spin(low, h, -0.03 * open), [[-0.45, 1.05], [-0.3, 0], [-1.6, 0], [-2.6, 0.02], [-1.5, 0.45]]], eye };
    },
    /** A running stag. gait: where in its stride; toss: how far the head is down (-) or thrown up (+). */
    stag(gait, toss) {
      const leg = (x, ph, back) => { const a = 0.75 * Math.sin(gait + ph), kn = [x + 0.55 * Math.sin(a), 1.15 - 0.55 * Math.cos(a)], b = a + (back ? -1 : -1) * (0.35 + 0.45 * Math.max(0, Math.cos(gait + ph))), ft = [kn[0] + 0.6 * Math.sin(b), kn[1] - 0.6 * Math.cos(b)]; return limb([[x, 1.25], kn, ft], [0.15, 0.075, 0.05]); };
      const head = [limb(curve([[0.55, 1.35], [0.85, 1.75], [1.08, 2.12]]), [0.3, 0.28, 0.25, 0.23, 0.21, 0.19, 0.17, 0.16, 0.15, 0.15, 0.15]), [[0.95, 2.08], [1.05, 2.34], [1.25, 2.3], [1.62, 2.06], [1.68, 1.95], [1.55, 1.88], [1.2, 1.94]], [[0.98, 2.25], [0.7, 2.38], [0.95, 2.36]]];
      for (const [s, k] of [[0, 1], [0.24, 0.94]]) { const m = curve([[1.1 + s * 0.4, 2.28], [0.78 + s, 2.6], [0.82 + s, 3.02], [1.2 + s, 3.35 * k]]); head.push(limb(m, m.map((_, i) => 0.075 - 0.045 * i / m.length)), limb([[0.9 + s, 2.45], [1.25 + s, 2.62], [1.4 + s, 2.85]], [0.05, 0.045, 0.015]), limb([[0.78 + s, 2.75], [1.12 + s, 2.86], [1.24 + s, 3.08]], [0.045, 0.04, 0.012]), limb([[0.84 + s, 3.02], [0.62 + s, 3.22], [0.6 + s, 3.42]], [0.04, 0.035, 0.012])); }
      return { polys: [hull([[-0.95, 1.15], [-1.0, 1.5], [-0.6, 1.62], [0.3, 1.55], [0.75, 1.62], [0.85, 1.25], [0.55, 1.02], [-0.5, 1.08]]), [[-0.95, 1.5], [-1.2, 1.62], [-1.12, 1.35]], leg(0.55, 0, 0), leg(0.42, 0.9, 0), leg(-0.72, 2.6, 1), leg(-0.6, 3.5, 1), ...spin(head, [0.55, 1.35], toss)], eye: spin([round(1.24, 2.14, 0.045)], [0.55, 1.35], toss) };
    },
    /** A heron on its legs; jab: 0 drawn back, 1 beak out as far as it goes. */
    heron(jab) {
      const P = (a, b) => [mixN(a[0], b[0], jab), mixN(a[1], b[1], jab)], neck = curve([P([0.18, 1.72], [0.3, 1.75]), P([0.62, 2.1], [0.85, 1.85]), P([0.22, 2.55], [1.35, 1.72]), P([0.5, 2.98], [1.95, 1.5])], 6), h = neck[neck.length - 1], a = mixN(-0.12, -0.3, jab);
      return { polys: [hull([[-1.15, 1.2], [-0.7, 1.62], [0.0, 1.95], [0.4, 1.85], [0.42, 1.6], [0.0, 1.35], [-0.5, 1.28]]), limb([[-0.12, 1.45], [-0.02, 0.75], [-0.12, 0.05], [0.18, 0.02]], [0.06, 0.045, 0.045, 0.035]), limb([[-0.35, 1.4], [0.1, 1.0], [-0.12, 0.72]], [0.055, 0.045, 0.035]), limb(neck, neck.map((_, i) => 0.15 - 0.07 * Math.sin(Math.PI * i / neck.length) + 0.0)), round(h[0], h[1], 0.17), ...spin([[[h[0] + 0.08, h[1] + 0.12], [h[0] + 1.15, h[1] - 0.03], [h[0] + 0.08, h[1] - 0.1]]], h, a), ...spin([[[h[0] - 0.05, h[1] + 0.14], [h[0] - 0.75, h[1] + 0.06], [h[0] - 0.1, h[1] + 0.02]]], h, a - 0.2)], eye: [round(h[0] + 0.05, h[1] + 0.04, 0.04)] };
    },
  };
  /** The same three with bodies: bones in (u, v, w), w off to the side they aren't seen from. Both sides of whatever comes in pairs. */
  const pair = f => [1, -1].flatMap(f), about = (p, o, a) => { const cs = Math.cos(a), sn = Math.sin(a); return [o[0] + (p[0] - o[0]) * cs - (p[1] - o[1]) * sn, o[1] + (p[0] - o[0]) * sn + (p[1] - o[1]) * cs, p[2]]; };
  const bent = (B, o, a) => B.map(b => ({ ...b, a: about(b.a, o, a), b: about(b.b, o, a) })), eyes = (p, w, r) => pair(s => [{ a: [p[0], p[1], w * s], b: [p[0] + r * 0.4, p[1], w * s], r, q: r, s: 0.25, e: 0.25, lit: 1 }]);
  const flesh = {
    crocodile(open) {
      const h = [0, 0.42], fang = (u, y, w, hi, n) => chain([[u, y, w], [u + 0.02, y + hi * 0.6, w * 1.02], [u + 0.05, y + hi, w]], [0.06, 0.035, 0.006], 0.1, 1, n), at = u => mixN(0.27, 0.12, smooth(0.6, 2.6, u));
      const up = [...chain([[-0.35, 0.74, 0], [0.2, 0.8, 0], [0.75, 0.74, 0], [1.6, 0.6, 0], [2.3, 0.57, 0], [2.66, 0.6, 0]], [0.32, 0.33, 0.24, 0.16, 0.14, 0.13], 0.12), ...pair(s => [...chain([[-0.1, 0.62, 0.26 * s], [0.7, 0.6, 0.23 * s], [1.6, 0.55, 0.16 * s], [2.5, 0.54, 0.09 * s]], [0.22, 0.17, 0.12, 0.12], 0.12, 1, 2 + s), ...chain([[0.2, 1.0, 0.2 * s], [0.42, 1.08, 0.21 * s], [0.66, 0.98, 0.19 * s]], [0.08, 0.12, 0.07], 0.12, 1, 5 + s), ...chain([[2.45, 0.7, 0.06 * s], [2.62, 0.72, 0.06 * s]], [0.06, 0.055], 0.12, 1, 7 + s), ...[0.78, 1.08, 1.38, 1.68, 1.98, 2.28, 2.56].flatMap((u, i) => fang(u, 0.46, at(u) * s, -0.22 - 0.09 * (i % 2), i))]), ...eyes([0.5, 1.07], 0.29, 0.05)];
      const low = [...chain([[-0.4, 0.3, 0], [0.6, 0.24, 0], [1.7, 0.2, 0], [2.5, 0.27, 0]], [0.26, 0.2, 0.13, 0.1], 0.14, 1, 20), ...pair(s => [...chain([[-0.2, 0.3, 0.22 * s], [0.8, 0.27, 0.2 * s], [1.7, 0.24, 0.14 * s], [2.52, 0.3, 0.07 * s]], [0.18, 0.13, 0.1, 0.09], 0.13, 1, 22 + s), ...[0.93, 1.23, 1.53, 1.83, 2.13, 2.43].flatMap((u, i) => fang(u, 0.33, (at(u) - 0.03) * s, 0.2 + 0.08 * (i % 2), i + 9))])];
      const back = [...chain([[-0.1, 0.66, 0], [-0.7, 0.58, 0], [-1.4, 0.34, 0], [-2.1, 0.06, 0], [-2.7, -0.12, 0]], [0.4, 0.45, 0.4, 0.28, 0.14], [0.14, 0.2, 0.45, 0.8, 0.95], 1, 30), ...[0, 1, 2, 3, 4].flatMap(i => pair(s => chain([[-0.25 - 0.3 * i, 1.0 - 0.1 * i - 0.02 * i * i, 0.12 * s], [-0.38 - 0.3 * i, 1.17 - 0.12 * i - 0.025 * i * i, 0.13 * s]], [0.08, 0.012], 0.14 + 0.08 * i, 1, 33 + i)))];
      return [...bent(up, h, 0.02 + 0.95 * open), ...bent(low, h, -0.03 * open), ...back];
    },
    stag(gait, toss) {
      const o = [0.55, 1.35], leg = (x, ph, w, n) => { const a = 0.75 * Math.sin(gait + ph), kn = [x + 0.55 * Math.sin(a), 1.15 - 0.55 * Math.cos(a)], b = a - (0.35 + 0.45 * Math.max(0, Math.cos(gait + ph))), ft = [kn[0] + 0.6 * Math.sin(b), kn[1] - 0.6 * Math.cos(b)]; return chain([[x, 1.28, w * 0.8], [mixN(x, kn[0], 0.5), mixN(1.28, kn[1], 0.5), w], [kn[0], kn[1], w], [mixN(kn[0], ft[0], 0.45), mixN(kn[1], ft[1], 0.45), w], [ft[0], ft[1], w], [ft[0] + 0.05, ft[1] - 0.07, w]], [0.19, 0.125, 0.075, 0.048, 0.05, 0.06], [0.14, 0.14, 0.2, 0.3, 0.5, 0.6], 1, n); };
      const curl = (P, r0, r1, n) => { const m = curve(P.map(p => [p[0], p[1]])), w = curve(P.map((p, i) => [p[2], i])); return chain(m.map((p, i) => [p[0], p[1], w[i][0]]), m.map((_, i) => mixN(r0, r1, i / (m.length - 1))), 0.1, 1, n); };
      const head = [...curl([[0.55, 1.4, 0], [0.86, 1.76, 0], [1.08, 2.14, 0]], 0.3, 0.145, 2), ...chain([[0.72, 1.36, 0], [0.98, 1.72, 0], [1.14, 1.98, 0]], [0.19, 0.13, 0.08], 0.3, 1, 3), ...chain([[1.06, 2.2, 0], [1.26, 2.16, 0], [1.5, 2.03, 0], [1.66, 1.95, 0]], [0.16, 0.145, 0.095, 0.075], 0.12, 1, 4),
        ...pair(s => [...chain([[1.02, 2.27, 0.1 * s], [0.9, 2.34, 0.26 * s], [0.8, 2.35, 0.38 * s]], [0.045, 0.065, 0.01], 0.12, 1, 6), ...curl([[1.1, 2.3, 0.07 * s], [0.84, 2.62, 0.3 * s], [0.88, 3.04, 0.52 * s], [1.22, 3.36, 0.5 * s]], 0.06, 0.018, 7), ...curl([[0.93, 2.47, 0.2 * s], [1.26, 2.6, 0.3 * s], [1.42, 2.86, 0.28 * s]], 0.045, 0.01, 8), ...curl([[0.83, 2.78, 0.42 * s], [1.14, 2.9, 0.52 * s], [1.26, 3.12, 0.5 * s]], 0.04, 0.01, 9), ...curl([[0.88, 3.04, 0.52 * s], [0.66, 3.2, 0.62 * s], [0.62, 3.44, 0.64 * s]], 0.036, 0.009, 10)]), ...eyes([1.26, 2.19], 0.135, 0.036)];
      return [...chain([[-0.86, 1.36, 0], [-0.45, 1.36, 0], [0.05, 1.33, 0], [0.5, 1.38, 0], [0.7, 1.42, 0]], [0.25, 0.3, 0.29, 0.34, 0.27], 0.14, 1, 1), ...chain([[-1.04, 1.5, 0], [-1.2, 1.5, 0], [-1.26, 1.38, 0]], [0.07, 0.07, 0.02], 0.3, 1, 5), ...pair(s => [...leg(s > 0 ? 0.55 : 0.42, s > 0 ? 0 : 0.9, 0.18 * s, 12 + s), ...leg(s > 0 ? -0.72 : -0.6, s > 0 ? 2.6 : 3.5, 0.18 * s, 15 + s)]), ...bent(head, o, toss)];
    },
    heron(jab) {
      const P = (a, b) => [mixN(a[0], b[0], jab), mixN(a[1], b[1], jab)], neck = curve([P([0.18, 1.72], [0.3, 1.75]), P([0.62, 2.1], [0.85, 1.85]), P([0.22, 2.55], [1.35, 1.72]), P([0.5, 2.98], [1.95, 1.5])], 6), h = neck[neck.length - 1], a = mixN(-0.12, -0.3, jab), w = p => [p[0], p[1], 0];
      const beak = bent([...chain([[h[0], h[1], 0], [h[0] + 0.14, h[1], 0], [h[0] + 0.62, h[1] - 0.02, 0], [h[0] + 1.18, h[1] - 0.04, 0]], [0.15, 0.1, 0.05, 0.008], 0.1, 1, 3), ...pair(s => chain([[h[0] - 0.05, h[1] + 0.12, 0.03 * s], [h[0] - 0.4, h[1] + 0.14, 0.06 * s], [h[0] - 0.78, h[1] + 0.04 + 0.03 * s, 0.09 * s]], [0.05, 0.035, 0.008], 0.2, 1, 4)), ...eyes([h[0] + 0.09, h[1] + 0.05], 0.115, 0.032)], h, a);
      return [...chain([[-1.2, 1.2, 0], [-0.75, 1.42, 0], [-0.3, 1.58, 0], [0.12, 1.68, 0], [0.34, 1.74, 0]], [0.06, 0.18, 0.27, 0.25, 0.15], [0.3, 0.16, 0.14, 0.14, 0.14], 1, 1), ...pair(s => chain([[0.12, 1.78, 0.17 * s], [-0.45, 1.58, 0.21 * s], [-1.15, 1.22, 0.1 * s]], [0.14, 0.15, 0.03], 0.18, 1, 6 + s)), ...chain(neck.map(w), neck.map((_, i) => 0.15 - 0.075 * Math.sin(Math.PI * i / neck.length)), 0.12, 1, 2),
        ...chain([[-0.12, 1.45, 0.1], [-0.02, 0.75, 0.1], [-0.12, 0.04, 0.1], [0.2, 0.02, 0.12]], [0.07, 0.045, 0.036, 0.02], [0.14, 0.2, 0.4, 0.5], 1, 10), ...chain([[-0.35, 1.42, -0.1], [0.1, 1.0, -0.1], [-0.12, 0.66, -0.1]], [0.07, 0.045, 0.026], 0.14, 1, 11), ...beak];
    },
  };
  /** The owl on your back, seen from above: (across, along, up). k: how far its wings are out. */
  function owlBones(k) {
    const B = [], w = u => u * (0.22 + 0.78 * k);
    for (const s of [1, -1]) {
      const top = [[0.12, 0.5], [0.6, 0.78], [1.3, 0.82], [2.0, 0.6], [2.55, 0.22]], on = x => { const q = clamp(x, 0, 1) * 4, i = Math.min(3, Math.floor(q)), f = q - i; return [mixN(top[i][0], top[i + 1][0], f), mixN(top[i][1], top[i + 1][1], f)]; };
      // the feathers, longest at the tip and shorter towards the back; then a second row half as long over the roots of them
      for (const [n, row, up] of [[14, 1, 0], [11, 0.52, 0.05]]) for (let i = 0; i < n; i++) {
        const x = 1 - i / (n - 0.3) * 0.97, a = on(x), turn = mixN(0.02, 1.25, smooth(0.35, 1, x)), long = (x > 0.55 ? 1.15 - 0.25 * Math.abs(x - 0.85) : 0.98 + 0.12 * Math.sin(x * 5)) * row, d = [Math.sin(turn), -Math.cos(turn)], P = [0, 0.35, 0.75, 1].map(q => [w((a[0] + d[0] * long * q) * s), a[1] + d[1] * long * q - 0.05 * q * q, up - 0.05 * q * q]);
        B.push(...chain(P, [0.05, 0.085, 0.08, 0.03].map(z => z * (row < 1 ? 1 : 1.05)), [0.14, 0.14, 0.2, 0.42], 1, i * 2 + (row < 1 ? 40 : 60)));
      }
      B.push(...chain(top.map(([u, v]) => [w(u * s), v, 0.03]), [0.13, 0.11, 0.09, 0.07, 0.035], 0.14, 1, 80));
      B.push(...chain([[0.2 * s, 1.06, 0.12], [0.3 * s, 1.1, 0.24], [0.36 * s, 1.08, 0.42]], [0.12, 0.08, 0.01], 0.14, 1, 84), { a: [0.15 * s, 1.22, 0.14], b: [0.15 * s, 1.27, 0.13], r: 0.055, q: 0.055, s: 0.25, e: 0.25, lit: 1 });
    }
    for (let i = -2; i <= 2; i++) B.push(...chain([[0.09 * i, -0.4, 0], [0.13 * i, -0.95, -0.02], [0.17 * i, -1.42 + 0.05 * Math.abs(i), -0.04]], [0.1, 0.12, 0.05], [0.14, 0.2, 0.45], 1, 90 + i));
    B.push(...chain([[0, 0.95, 0.08], [0, 0.45, 0.02], [0, -0.1, 0], [0, -0.6, 0]], [0.34, 0.33, 0.29, 0.16], 0.14, 1, 95));
    return B;
  }
  /** One of those shapes, standing on the ground along dir, coming up out of it as k goes 0 to 1. */
  function beastly(c, name, args, at, dir, size, k, o = {}) {
    if (!c.soft() || k <= 0.01) return;
    const g = smooth(0, 1, k), sd = [-dir[2], 0, dir[0]], put = ([u, v, w]) => [at[0] + (dir[0] * u + sd[0] * w) * size * mixN(0.7, 1, g), at[1] + v * size * g - 0.12 * size * (1 - g), at[2] + (dir[2] * u + sd[2] * w) * size * mixN(0.7, 1, g)];
    const B = flesh[name](...args).map(b => ({ ...b, a: put(b.a), b: put(b.b), r: b.r * size, q: b.q * size })), a = (o.a == null ? 1 : o.a) * smooth(0, 0.3, k);
    seated(c, B, add(at, mul(dir, (o.seat || 0) * size)), 0.5 * size, { a });
    dark(c, B, { a, melt: (o.melt || 0.3) * size, most: 400 });
  }
  scene({
    id: 'handshadows', name: 'Hand Shadows', kind: 'Level 10 · core move', length: 100, night: false,
    cam: { target: [0.8, 1.1, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.3, dist: 7.6 },
    camFor(o) { return o.p === 'owl' ? { target: [0.4, 1.3, 0.2], yaw: -0.62, pitch: 0.6, dist: 10.4 } : o.p === 'tortoise' ? { target: [0, 0.8, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.5, dist: 6.6 } : o.p === 'big' ? { target: [1.0, 2.0, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.28, dist: 11 } : { target: [0.7, 1.25, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.3, dist: 7.2 }; },
    options: [{ key: 'p', label: 'Shape', start: 0, values: [['croc', 'Crocodile'], ['big', 'Crocodile, held'], ['owl', 'Owl'], ['stag', 'Stag'], ['tortoise', 'Tortoise'], ['heron', 'Heron']] }],
    about: 'Everyone has made a dog on a bedroom wall. You do it with your whole arms, and your shadow takes it seriously. Open your arms and shut them: jaws as long as you are tall come up off the ground and shut with you.',
    abouts: {
      big: 'Keep your arms open and the Crocodile keeps growing, up to three times the size. Then bring your hands together.',
      owl: 'Jump and spread your arms, and wings of shadow open over your back. One long glide, and not a sound from it: an owl\'s wings don\'t make any.',
      stag: 'Running, put your hands to your head with the fingers up. The antlers aren\'t yours any more: they go on in front of you, on a stag, and toss whoever they meet.',
      tortoise: 'Curl up small. A shell closes over you, and over whoever is crouching beside you. Four seconds, and nothing that lands on it gets in.',
      heron: 'Right after a dodge, bend one arm over your head, quite still. The Heron\'s neck goes back. Then its beak goes in, once.',
    },
    aboutFor(o) { return this.abouts[o.p] || this.about; },
    beats: [[0, 'Arms open'], [10, 'Your shadow gets up, and opens too'], [28, 'Wider'], [36, 'You shut your arms. It shuts its mouth'], [52, 'And it\'s only a shadow again']],
    beatsBy: {
      big: [[0, 'Arms open, and held'], [14, 'It grows'], [40, 'And grows'], [60, 'Now'], [72, 'Two at once']],
      owl: [[0, 'Off the ground'], [8, 'Arms out, and the wings open'], [20, 'One long glide'], [66, 'They fold as you land']],
      stag: [[0, 'Running'], [10, 'Hands to your head'], [18, 'The stag goes on ahead'], [38, 'Head down'], [42, 'Tossed'], [54, 'And again']],
      tortoise: [[0, 'Arrows coming'], [8, 'Down, both of you'], [16, 'The plates come up and meet'], [26, 'Nothing gets in'], [72, 'It opens']],
      heron: [[0, 'It has just missed you'], [8, 'One arm up, bent. Quite still'], [24, 'The neck goes back'], [32, 'Once'], [46, 'Gone']],
    },
    beatsFor(o) { return this.beatsBy[o.p] || this.beats; },
    build: ['Five gestures, five shapes, one beat each. None of them stays, follows you or fights on its own', 'The shape gets up off the ground with a body of its own, so it reads from every side; its near teeth are in front of the foe and its far ones behind', 'Size follows how near you are to a light, as on any wall; the server uses the same number'],
    draw(c, t) {
      const p = this.opt.p, L = SUN(Math.PI - 0.7, 0.6);
      if (p === 'owl') {
        const k = bump(t, 6, 16, 66, 74), x = -6 + 11.5 * smooth(0, 76, t) ** 0.9, y = t < 72 ? Math.max(0, 1.2 * smooth(0, 10, t) + 2.0 * smooth(6, 24, t) - 3.2 * smooth(34, 72, t)) : 0, H = [x, y, 1.2 * Math.sin(t * 0.05)], hd = 0.06 * Math.cos(t * 0.05) * 4;
        const fl = mixPose(REST, { raiseR: 0.6, raiseL: 0.6, spreadR: 1.5, spreadL: 1.5, lean: 1.15, legR: -1.0, legL: -1.1, headPitch: 0.7 }, k);
        K.figure(c, 'hero', H, hd, fl);
        const f = fwd(hd), s = [-f[2], 0, f[0]], flap = 0.14 * Math.sin(t * 0.13), wing = sd => { const top = [[0.1, 0.55], [0.6, 0.82], [1.3, 0.85], [2.0, 0.62], [2.65, 0.15]], tips = []; for (let i = 0; i < 6; i++) { const u = 2.65 - i * 0.42, v = 0.12 - 0.16 * i - (i > 3 ? 0.08 * (i - 3) : 0); tips.push([u + 0.02, v - 0.16], [u - 0.18, v - 0.34], [u - 0.36, v - 0.12]); } return [...top, ...tips, [0.1, -0.75]].map(([u, v]) => [u * sd, v]); };
        const S = [wing(1), wing(-1), [[-0.32, -0.6], [0.32, -0.6], [0.45, -1.35], [0.15, -1.5], [-0.15, -1.5], [-0.45, -1.35]], round(0, 0.92, 0.38, 20), [[-0.36, 1.0], [-0.34, 1.42], [-0.1, 1.24]], [[0.36, 1.0], [0.34, 1.42], [0.1, 1.24]]].map(q => q.map(([u, v]) => [u * (0.25 + 0.75 * k), v]));
        const m = (u, v) => add(add(H, [0, 1.28 + 0.5 * v * -0.1 + (flap + 0.1) * Math.abs(u) ** 1.35 * 0.7, 0]), add(mul(s, u), mul(f, v + 0.1)));
        if (k > 0.05 && c.soft()) {
          const g = (u, v) => [H[0] + s[0] * u + f[0] * (v + 0.1) + y * 0.5, 0.02, H[2] + s[2] * u + f[2] * (v + 0.1) + y * 0.35];
          ink(c, rows(S, 0.06), g, { a: 0.8 * k, rim: 0, soft: 0.16, deep: 0.1, wide: 0.6 });
          dark(c, owlBones(k).map(b => ({ ...b, a: add(m(b.a[0], b.a[1]), [0, b.a[2], 0]), b: add(m(b.b[0], b.b[1]), [0, b.b[2], 0]) })), { a: k, ground: null, most: 420 });
        } else if (k <= 0.05) own(c, 'hero', [H[0], 0, H[2]], hd, fl, L);
        foe(c, [-0.6, 0, 1.9], -2.4, t, L, { pose: () => ({ raiseR: 0.2, raiseL: 0.2 }) }); foe(c, [2.3, 0, -1.4], 0.6, t, L, { pose: () => ({ raiseR: 0.2, raiseL: 0.2 }) });
        return;
      }
      if (p === 'tortoise') {
        const H = [-0.35, 0, 0.1], F = [0.45, 0, -0.15], k = bump(t, 12, 24, 74, 86), cr = bump(t, 4, 12, 76, 88), curl = { raiseR: 1.4, raiseL: 1.4, spreadR: -0.2, spreadL: -0.2, lean: 1.1, legR: 1.25, legL: 1.15, headPitch: -0.7 };
        const R = 1.75, N = 8, eye = c.camera(), plate = w => { const l = [], r = []; for (let i = 0; i <= 10; i++) { const q = i / 10, x = Math.PI * R / N * Math.cos(q * Math.PI / 2 * 0.985) * w; l.push([-x, q * Math.PI * R / 2]); r.unshift([x, q * Math.PI * R / 2]); } return l.concat(r); };
        // the tortoise itself, flat on the ground round them: head, feet and tail
        if (c.soft()) { const g = smooth(8, 18, t) * (1 - smooth(84, 94, t)), pol = [round(0, 0, 1.75 * g + 0.2, 34), limb([[1.5 * g, 0], [2.35 * g, 0.03]], [0.3, 0.22]), round(2.5 * g, 0.03, 0.34 * g + 0.01), ...[[1.25, 1.25], [1.25, -1.25], [-1.25, 1.25], [-1.25, -1.25]].map(([a, b]) => hull([...round(a * g, b * g, 0.42 * g + 0.01), ...round(a * 1.32 * g, b * 1.28 * g, 0.3 * g + 0.01)])), [[-1.6 * g, 0.2], [-2.3 * g, 0], [-1.6 * g, -0.2]]]; ink(c, rows(pol, 0.07), (u, v) => [u, 0.02, v], { a: g, rim: 0.35, soft: 0.1, deep: 0.12, fine: 0.018 }); }
        K.figure(c, 'hero', add(H, [0, -0.35 * cr, 0]), 2.9, mixPose(REST, curl, cr)); K.figure(c, 'ally', add(F, [0, -0.35 * cr, 0]), 0.2, mixPose(REST, curl, smooth(6, 14, t) * (1 - smooth(78, 88, t))));
        const pl = Array.from({ length: N }, (_, i) => i / N * TAU + 0.2).sort((a, b) => dist([R * Math.cos(b), 0, R * Math.sin(b)], eye) - dist([R * Math.cos(a), 0, R * Math.sin(a)], eye));
        // each plate of it is a little domed, so the sun is on one side of every one
        const HORN = [[[-0.36, 0.1], [0.36, 0.1], [0.58, 0.62], [0.45, 1.22], [-0.45, 1.22], [-0.58, 0.62]], [[-0.4, 1.28], [0.4, 1.28], [0.29, 1.95], [0, 2.4], [-0.29, 1.95]]];
        const hide = (a, kk) => (u, v) => { const low = v < 1.25, e = v / R * kk, x = u / (low ? 0.55 : 0.36), y = (v - (low ? 0.66 : 1.75)) / 0.55, out = [Math.cos(a), 0, Math.sin(a)], sd = [-Math.sin(a), 0, Math.cos(a)], n = norm(add(add(mul(out, Math.cos(e) - 0.7 * y * Math.sin(e)), [0, Math.sin(e) + 0.7 * y * Math.cos(e), 0]), mul(sd, 0.7 * x))); return (0.06 + 0.94 * Math.max(0, dot(n, L.dir)) ** 1.8 + 0.25 * Math.max(0, n[1]) ** 2) * (0.8 + 0.2 * Math.sin(9 * Math.max(Math.abs(x), Math.abs(y)))); };
        const shots = [[28, -0.9, 0.9], [38, 0.5, 0.6], [46, -2.4, 0.7], [54, 1.4, 0.95]], knock = shots.reduce((x, [h]) => Math.max(x, fade(t - h, 6, 0.3, 5)), 0);
        if (k > 0.01) pl.forEach((a, i) => { const front = dot(norm([Math.cos(a), 0, Math.sin(a)]), norm([eye[0], 0, eye[2]])) > 0.2, kk = smooth(0, 1, clamp(k * 1.5 - 0.06 * i, 0, 1)), m0 = sheet([R * Math.cos(a), 0, R * Math.sin(a)], [-Math.cos(a), 0, -Math.sin(a)], s => (Math.PI / 2 * (1 - s / (Math.PI * R / 2)) + 0.12) * kk + (1 - kk) * -0.0, Math.PI * R / 2, 16), al = front ? 0.93 : 1; if (c.soft()) { const A = al * smooth(0, 0.2, kk), up1 = (u, v) => add(m0(u, v), [0.014 * Math.cos(a), 0.014, 0.014 * Math.sin(a)]); ink(c, rows([plate(1.02)], 0.14), m0, { rim: 0, a: A, wide: 0.6, deep: 0.05 }); ink(c, rows([HORN[0], HORN[1]], 0.06), up1, { lit: hide(a, kk), rim: 0.7 * smooth(0.5, 1, kk), w: 0.03, soft: 0.02, halo: 0.05, du: 0.3, dv: 0.8, a: A, deep: 0.12 + 0.4 * knock, wide: 0.6, fine: 0.014 }); }});
        for (const [h, a, e] of shots) { const n = [Math.cos(a) * Math.cos(e), Math.sin(e), Math.sin(a) * Math.cos(e)], at = mul(n, R + 0.05), from = add(mul(n, 9), [0, 1.5, 0]), b = t - h, side = norm(cross(n, UP)); if (b > -9 && b < 0) { const q = lerp(at, from, -b / 9); K.arrow(c, q, norm(sub(at, from))); } else if (b >= 0 && b < 16) { const q = add(at, [n[0] * 0.13 * b + side[0] * 0.05 * b, n[1] * 0.1 * b + 0.12 * b - 0.014 * b * b, n[2] * 0.13 * b + side[2] * 0.05 * b]); if (q[1] > 0) K.arrow(c, q, norm([Math.cos(b * 0.8), Math.sin(b * 0.8), 0.4])); } if (b >= 0 && b < 9) { crescent(c, add(at, mul(n, 0.05)), n, 0.3 + 0.08 * b, a + b * 0.1, 3.4, 0.14, 1 - b / 9); } }
        return;
      }
      if (p === 'stag') {
        const run = u => mixPose({ raiseR: 0.9 * Math.sin(u * 0.75), raiseL: -0.9 * Math.sin(u * 0.75), spreadR: 0.1, spreadL: 0.1, lean: 0.45, legR: -Math.sin(u * 0.75), legL: Math.sin(u * 0.75), headPitch: -0.2 }, { raiseR: 2.75, raiseL: 2.75, spreadR: -0.25, spreadL: -0.25, lean: 0.55, legR: -Math.sin(u * 0.75), legL: Math.sin(u * 0.75), headPitch: -0.25 }, bump(u, 8, 14, 62, 72)), pose = u => mixPose(run(u), REST, smooth(66, 78, u));
        const x = -5.6 + 0.13 * t - 0.13 * Math.max(0, t - 70), sx = mixN(x + 0.4, x + 3.2 + 0.03 * t, smooth(12, 32, t)), k = bump(t, 12, 22, 66, 76), toss = -0.55 * smooth(26, 36, t) + 0.95 * bump(t, 39, 43, 48, 52) + 0.95 * bump(t, 55, 59, 64, 70) + 0.35 * smooth(66, 72, t);
        const foes = [[2.0, 0, 0], [4.1, 0, 0.15]], hits = [41, 57];
        foes.forEach((z, i) => foe(c, z, Math.PI, t, L, { hits: [[hits[i], 2.4, 1, 2.6]], dir: norm([0.75, 0, i ? 0.5 : -0.55]) }));
        shade(c, [x, 0, 0], 0, t, pose, L, { a: 1 - 0.6 * k });
        beastly(c, 'stag', [-t * 0.62, toss], [sx, 0, 0], [1, 0, 0], 1.05, k);
        foes.forEach((z, i) => answer(c, chest(z), [0.5, 0.8, 0], hits[i], t, 1.4, i + 2));
        return;
      }
      if (p === 'heron') {
        const H = [-1.9, 0, 0.35], Z = [2.35, 0, 0], jab = -0.25 * bump(t, 18, 28, 30, 31) + bump(t, 30.5, 33, 38, 48), k = bump(t, 8, 18, 50, 60);
        const pose = u => play(u, [[0, LOW], [8, { raiseR: 2.9, raiseL: 0.1, spreadR: -0.2, spreadL: 0.1, lean: 0.05, legR: 0.75, legL: -0.05, headPitch: 0.15 }], [28, { raiseR: 3.2, raiseL: 0.1, spreadR: -0.2, spreadL: 0.1, lean: -0.12, legR: 0.95, legL: -0.05, headPitch: 0.2 }], [32, { raiseR: 1.45, raiseL: -0.5, spreadR: 0, spreadL: 0.2, lean: 0.65, legR: 0.7, legL: -0.6, headPitch: -0.3 }], [44, { raiseR: 1.45, raiseL: -0.5, spreadR: 0, spreadL: 0.2, lean: 0.65, legR: 0.7, legL: -0.6, headPitch: -0.3 }], [60, REST]]);
        foe(c, Z, Math.PI, t, L, { hits: [[33, 2.2, 1, 0.5]], dir: [1, 0, 0], pose: u => play(u, [[0, { raiseR: 0.4, raiseL: 0.3, lean: 0.55, headPitch: -0.2 }], [14, { raiseR: 0.4, raiseL: 0.3, lean: 0.1 }], [24, { raiseR: 2.4, raiseL: 0.6, lean: -0.1 }]]) });
        shade(c, H, 0, t, pose, L, { a: 1 - 0.6 * k });
        beastly(c, 'heron', [jab], [-0.45 + 0.2 * jab, 0, 0], [1, 0, 0], 1.02, k);
        answer(c, chest(Z, 1.35), [1, 0.15, 0], 33, t, 1.6, 6);
        return;
      }
      const big = p === 'big', bite = big ? 60 : 36, size = big ? mixN(0.9, 2.5, smooth(8, 56, t)) : 1.05, H = [-2.7, 0, 0.45], foes = big ? [[1.7, 0, 0], [3.0, 0, 0.1]] : [[1.35, 0, 0]], k = bump(t, 6, 16, bite + 14, bite + 26);
      const open = smooth(8, 26, t) * (1 - smooth(bite - 1.5, bite + 1.5, t)) * (1 + 0.04 * Math.sin(t * 0.7)) + 0.06 * bump(t, bite + 1, bite + 3, bite + 5, bite + 8);
      const wide = { raiseR: 2.35, raiseL: 0.45, spreadR: -0.12, spreadL: -0.12, lean: 0.12, legR: 0.55, legL: -0.5, headPitch: 0 }, shutp = { raiseR: 1.4, raiseL: 1.25, spreadR: -0.18, spreadL: -0.18, lean: 0.4, legR: 0.8, legL: -0.6, headPitch: -0.15 };
      const pose = u => play(u, [[0, REST], [10, wide], [bite - 2, big ? Object.assign({}, wide, { raiseR: 2.75, raiseL: 0.25, lean: -0.05 }) : wide], [bite, shutp], [bite + 12, shutp], [bite + 26, REST]]);
      foes.forEach((z, i) => foe(c, z, Math.PI, t, L, { hits: [[bite + 1, big ? 1.4 : 0.9, 1, big ? 1.3 : 0.8]], dir: norm([-0.2, 0, i ? 1 : 0.9]), pose: u => ({ lean: -0.2 * smooth(20, 28, u), headPitch: 0.4 * smooth(18, 26, u) }) }));
      shade(c, H, 0, t, pose, L, { a: 1 - 0.6 * k });
      beastly(c, 'crocodile', [open], [-1.55 + (big ? 0.35 * (size - 0.9) : 0), 0, -0.1], [1, 0, 0], size, k);
      foes.forEach((z, i) => answer(c, chest(z), [-0.2, 0.7, 0.7], bite + 1, t, big ? 1.9 : 1.4, 3 + i));
    },
  });

  // ---------------------------------------------------------------- the overcharge and its price
  scene({
    id: 'turnabout', name: 'Turnabout', kind: 'The overcharge, and its price', length: 120, night: false,
    cam: { target: [0.6, 1.5, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.42, dist: 9.2 },
    camFor(o) { return o.v === 'price' ? { target: [0.4, 0.7, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.62, dist: 9.6 } : { target: [0.5, 1.5, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.4, dist: 8.8 }; },
    options: [{ key: 'v', label: 'Show', start: 0, values: [['up', 'It stands up'], ['price', 'It runs off']] }],
    about: 'You change places. Your shadow gets up, twice your height, and you lie down where it was. For eight seconds you move as it: it strikes twice as far, nothing costs a shadow, and blows go straight through it. But you are the dark shape on the ground now, and anyone who thinks to look down can hit you.',
    aboutFor(o) { return o.v === 'price' ? 'It likes it up there. When the time is up it stops listening, and then it runs. You sit up without it: grey in the face, casting nothing, and none of your moves will answer. It makes for the nearest dark, and it won\'t cross light, so a friend with a torch can head it off. Step on it and it\'s yours again.' : this.about; },
    beats: [[0, 'Its edge is already off the ground'], [12, 'It gets up'], [18, 'And you lie down'], [34, 'It swings, twice as far'], [40, 'Two at once'], [56, 'A sword goes straight through it'], [66, 'Nobody has looked down'], [78, 'Again']],
    beatsFor(o) { return o.v === 'price' ? [[0, 'It has stopped listening'], [14, 'And it runs'], [22, 'You sit up without it'], [40, 'It makes for the trees'], [54, 'It won\'t cross light'], [66, 'Back the way it came'], [78, 'Under your foot'], [84, 'Yours again']] : this.beats; },
    build: ['Two bodies trade jobs: the standing one is a drawing with a sword\'s reach, the lying one is the real hitbox', 'While it is loose the shadow is a mob with one wish: the nearest dark, by a path that never crosses light 8 or more', 'It comes back by itself in 5 seconds, and one more for each second you stayed up too long'],
    stage(c, o) { if (o.v === 'price') { for (const [x, z] of [[5.4, -1.6], [6.6, 1.4]]) { tree(c, x, z, 3.6, 1.2); shades(c, treeBoxes(x, z, 3.6, 1.2), SUN(Math.PI - 0.5, 0.75)); } } },
    draw(c, t) {
      const L = SUN(Math.PI - 0.5, 0.75);
      if (this.opt.v === 'price') {
        const H0 = [-2.4, 0, 0.3], sit = smooth(14, 26, t), got = 80, col = smooth(got, got + 9, t);
        // where the shadow is: out toward the trees, the torch, and back past you
        const P = u => { const a = [-1.6, 0, 0.2], b = [3.1, 0, 0.2], e = [-0.4, 0, 1.5]; return u < 58 ? lerp(a, b, smooth(12, 58, u) ** 0.8) : lerp(b, e, smooth(60, got - 1, u)); };
        const q = P(t), v = norm(add(sub(P(t + 1), P(t - 1)), [1e-4, 0, 0])), hx = lerp(H0, [-0.5, 0, 0.85], smooth(56, 76, t)), wk = bump(t, 56, 60, 72, 77), yaw = mixN(0.1, 0.9, smooth(70, 78, t));
        const pose = u => mixPose(play(u, [[0, { raiseR: 0.2, raiseL: 0.2, legR: 0.1, legL: 0.1, lean: 0 }], [14, { raiseR: 0.4, raiseL: 0.4, legR: 1.4, legL: 1.4, lean: 0.5 }], [26, { raiseR: 1.7, raiseL: 0.2, legR: 0.4, legL: -0.4, lean: 0.35, headPitch: -0.2 }], [54, { raiseR: 1.5, raiseL: 0.2, legR: 0.4, legL: -0.4, lean: 0.35, headPitch: -0.2 }], [72, LOW], [got - 2, { raiseR: 0.8, raiseL: 0.6, spreadR: 0.4, spreadL: 0.5, legR: 1.4, legL: -0.1, lean: 0.1, headPitch: -0.5 }], [got, { raiseR: 0.4, raiseL: 0.3, spreadR: 0.5, spreadL: 0.6, legR: 0.35, legL: -0.25, lean: 0.35, headPitch: -0.5 }], [96, REST]]), { raiseR: 0.8 * Math.sin(u * 0.7), raiseL: -0.8 * Math.sin(u * 0.7), legR: -0.9 * Math.sin(u * 0.7), legL: 0.9 * Math.sin(u * 0.7), lean: 0.45, headPitch: -0.3, spreadR: 0.1, spreadL: 0.1 }, wk);
        K.SKIN.fading = Object.fromEntries(Object.entries(K.SKIN.hero).map(([n, x]) => [n, mixc(K.SKIN.shadowless[n], x, Math.max(col, 1 - smooth(10, 20, t)))]));
        const tb = Object.assign(pose(t), { tumble: -1.5 * (1 - sit) }); K.figure(c, 'fading', add(hx, [0, 0.12 * (1 - sit) + 0.05, 0]), yaw, tb);
        // the friend, with a torch set down in the way
        const A = [3.6, 0, 1.9], fk = smooth(46, 54, t); K.figure(c, 'ally', add(A, [0, 0, 1.5 * (1 - fk)]), -Math.PI / 2 - 0.2, { raiseR: 0.4 + 1.0 * fk, raiseL: 0.1, legR: 0.4 * Math.sin(t * 0.7) * (1 - fk), legL: -0.4 * Math.sin(t * 0.7) * (1 - fk), lean: 0.25 * fk, headPitch: -0.2 });
        plain(c, 'ally', add(A, [0, 0, 1.5 * (1 - fk)]), -Math.PI / 2 - 0.2, { raiseR: 0.4 + fk }, L);
        const T = [4.05, 0, 0.6]; if (fk > 0.6) { torch(c, T, 1, 0.65); if (c.soft()) for (let i = 0; i < 40; i++) { const a = i / 40 * TAU, b = (i + 1) / 40 * TAU, g = (x, r) => [T[0] + r * Math.cos(x), 0.015, T[2] + r * Math.sin(x)]; c.quad(T, g(a, 1.7), g(b, 1.7), T, [1, 0.86, 0.5], 0.5 * fk, 0, 0, 0.5 * fk); } } else if (c.solid()) { const h = K.hand(add(A, [0, 0, 1.5 * (1 - fk)]), -Math.PI / 2 - 0.2, { raiseR: 0.4 + 1.0 * fk }, 1); c.box(add(h, [0, 0.12, 0]), 0.05, 0.2, 0.05, 0, 0, 0, WOOD, 1); c.box(add(h, [0, 0.36, 0]), 0.08, 0.07, 0.08, 0, 0, 0, [2.6, 1.9, 0.9], 1); }
        if (t < got) loner(c, q, v, t, { k: mixN(1.5, 1.15, smooth(8, 24, t)), speed: t < 12 ? 0 : 1.9, pose: t < 12 ? man && { raiseR: 0.6, raiseL: 0.6, spreadR: 0.3, spreadL: 0.3, legR: 0.1, legL: -0.1 } : { raiseR: 2.4 + 0.6 * Math.sin(t * 0.9) - (t > 54 && t < 62 ? 1.4 : 0), raiseL: 2.4 - 0.6 * Math.sin(t * 0.9) - (t > 54 && t < 62 ? 1.4 : 0), spreadR: 0.5, spreadL: 0.5, legR: 0.7 * Math.sin(t * 0.9), legL: -0.7 * Math.sin(t * 0.9) } });
        else { own(c, 'fading', hx, yaw, pose(t + LEAD), L); }
        ripple(c, hx, yaw, got, t);
        if (t > got && t < got + 10) crescent(c, add(hx, [0, 0.05, 0]), UP, 0.7 + 0.09 * (t - got), 0.5, 4.6, 0.2, 1 - (t - got) / 10);
        return;
      }
      const H = [-2.0, 0, 0.6], k = smooth(10, 24, t), hits = [41, 83], foes = [[2.0, 0, -0.5], [2.9, 0, 0.9], [2.5, 0, -1.7]], big = 1 + smooth(12, 26, t) * 0.8;
      const sp = play(t, [[0, REST], [24, { raiseR: 0.4, raiseL: 0.5, spreadR: 0.35, spreadL: 0.5, legR: 0.3, legL: -0.3 }], [34, { raiseR: 2.6, raiseL: 0.7, spreadR: 0.5, spreadL: 0.5, legR: 0.5, legL: -0.4 }], [41, { raiseR: 1.15, raiseL: -0.4, spreadR: 0, spreadL: 0.4, lean: 0.35, legR: 0.7, legL: -0.6 }], [52, { raiseR: 0.6, raiseL: 0.5, spreadR: 0.35, spreadL: 0.5, legR: 0.3, legL: -0.3 }], [74, { raiseR: 2.6, raiseL: 2.4, spreadR: 0.4, spreadL: 0.4, lean: -0.1, legR: 0.4, legL: -0.4 }], [83, { raiseR: 1.0, raiseL: 1.1, spreadR: 0, spreadL: 0, lean: 0.5, legR: 0.8, legL: -0.6 }], [100, { raiseR: 0.4, raiseL: 0.5, spreadR: 0.35, spreadL: 0.5, legR: 0.3, legL: -0.3 }]]);
      foes.forEach((z, i) => foe(c, z, u => yawTo(z, [-1, 0, 0.2]), t, L, { hits: i < 2 ? [[hits[0] + i, 2.6, 1, 0.9]] : [[hits[1], 2.6, 1, 0.9]], dir: norm([1, 0, [-0.2, 0.3, -0.5][i]]), pose: u => i === 2 ? play(u, [[0, ZOM], [44, { raiseR: 2.7, raiseL: 0.5, lean: -0.1 }], [52, { raiseR: 2.7, raiseL: 0.5, lean: -0.1 }], [57, { raiseR: 0.6, raiseL: 0.3, lean: 0.6 }], [70, ZOM]]) : { headPitch: 0.5 * smooth(18, 28, u) }, path: null }));
      // you, lying where your shadow was, feet to feet with it
      const lie = smooth(14, 26, t); K.figure(c, 'hero', add(H, [0, 0.13 * lie, 0]), Math.PI + 0.45, Object.assign(mixPose(REST, sp, lie), { tumble: 1.5 * lie, lean: 0 }));
      if (lie < 1) own(c, 'hero', H, Math.PI + 0.45, REST, L, { a: 1 - lie });
      if (c.soft() && lie > 0.4) ink(c, rows([hull([...round(0, 0, 0.42), ...round(0, 1.9, 0.5)])], 0.08), hinge(H, [Math.cos(0.45) * -1, 0, -Math.sin(0.45)], 0, 1), { a: 0.85 * lie, rim: 0.15, soft: 0.16, deep: 0.3 });
      // and it, standing
      const st = 1.5 * k, sway = 0.05 * Math.sin(t * 0.08);
      if (k > 0.02) risen(c, 'hero', add(H, [0, 0, -0.25 * k]), 0.1 + sway, sp, { k: big, up: k, lie: norm([0.8, 0, -0.4]), a: smooth(0, 0.15, k) });
      foes.forEach((z, i) => { const h = i < 2 ? hits[0] + i : hits[1]; answer(c, chest(z), [1, 0.3, 0], h, t, 1.7, i); });
      for (const h of hits) if (t > h - 4 && t < h + 5) crescent(c, add(H, [1.6, 2.4, 0]), [0, 0, 1], 2.3, mixN(1.3, -0.5, (t - h + 4) / 9), 1.7, 0.55, bump(t, h - 4, h - 1, h + 1, h + 5));
      if (t > 54 && t < 64) crescent(c, add(H, [0.5, 1.9, 0]), [0, 0, 1], 0.5, 0.2, 2, 0.1, bump(t, 54, 57, 58, 64) * 0.6);
    },
  });

  // ---------------------------------------------------------------- fighting
  scene({
    id: 'fight', name: 'Shadowboxing', kind: 'The fighting style', length: 96, night: false,
    cam: { target: [0.2, 0.95, 0.2], yaw: -Math.PI / 2 + 0.25, pitch: 0.4, dist: 5.6 },
    options: [{ key: 'v', label: 'Show', start: 0, values: [['three', 'Three blows'], ['duck', 'Duck, and the counter']] }],
    about: 'You box with their shadow. The jab stops a hand\'s width short and its head snaps round all the same. The cross goes low, into the shadow lying at its feet, and it folds. Then you open your hand and lift it, and the thing\'s own shadow gets up behind it and finishes the job.',
    aboutFor(o) { return o.v === 'duck' ? 'The dodge doesn\'t step back. You drop flat into your own shadow, the blow goes over, and there it is, leaning out over the ground with nobody in front of it. Then a hand comes up out of the ground, under the chin.' : this.about; },
    beats: [[0, 'Side-on, and quite still'], [10, 'A jab, at the air'], [13, 'Its shadow\'s head goes, and then its own'], [26, 'A cross, thrown at the ground'], [31, 'It folds'], [42, 'You open your hand and lift'], [48, 'Its own shadow gets up behind it'], [53, 'And hits it']],
    beatsFor(o) { return o.v === 'duck' ? [[0, 'Here it comes'], [15, 'Duck'], [20, 'Over your head'], [28, 'It\'s leaning over your shadow, looking'], [34, 'A hand, under the chin'], [46, 'And you, off to one side']] : this.beats; },
    build: ['One class on FightingStyles, with the shared inputs, evasion window and counter', 'A blow is measured against the foe\'s shadow or its body, whichever is nearer, so a jab reaches further when the light is low', 'Three gestures, all from the hips: the fist stops, the shadow goes on'],
    draw(c, t) {
      const L = SUN(-2.25, 0.72);
      if (this.opt.v === 'duck') {
        const H = [-0.9, 0, 0], Z = [0.95, 0, 0], k = smooth(14, 18.5, t), B = [-2.4, 0, 0.55], up = smooth(46, 53, t), hit = 37;
        const pose = u => play(u, [[0, { raiseR: 0.9, raiseL: 0.7, spreadR: -0.1, spreadL: 0.3, lean: 0.25, legR: 0.45, legL: -0.45, headPitch: -0.1 }], [14, LOW], [46, LOW], [58, { raiseR: 0.9, raiseL: 0.7, spreadR: -0.1, spreadL: 0.3, lean: 0.25, legR: 0.45, legL: -0.45, headPitch: -0.1 }]]);
        foe(c, Z, Math.PI, t, L, { hits: [[hit, 1.5, 1, 1.9]], dir: [1, 0, -0.1], pose: u => play(u, [[0, ZOM], [10, { raiseR: 2.8, raiseL: 0.8, lean: -0.2 }], [15, { raiseR: 2.8, raiseL: 0.8, lean: -0.2 }], [20, { raiseR: 0.9, raiseL: 0.2, lean: 0.75, headPitch: -0.2, legR: 0.6, legL: -0.4 }], [27, { raiseR: 0.3, raiseL: 0.2, lean: 0.75, headPitch: -0.5, legR: 0.6, legL: -0.4 }], [35, { raiseR: 0.3, raiseL: 0.2, lean: 0.8, headPitch: -0.55, legR: 0.6, legL: -0.4 }], [40, { raiseR: 2.2, raiseL: 2.0, lean: -0.3, headPitch: 0.8 }]]) });
        if (t < 19) { sinking(c, 'hero', H, 0, k, pose(t)); own(c, 'hero', H, 0, pose(t + LEAD), L, { a: 1 - 0.6 * k }); }
        hole(c, H, 0, LOW, bump(t, 12, 17, 40, 47));
        if (t > 15 && t < 26) crescent(c, [-0.75, 1.1, 0], [0, 0, 1], 0.75, mixN(1.9, 0, (t - 16) / 5), 1.4, 0.16, bump(t, 15, 18, 20, 25) * 0.8);
        riser(c, [0.2, 0, 0.62], [0.1, 0, -0.995], bump(t, 31, 37, 43, 50), 0.1, 1.2, { wrist: 0.5, open: 0.35, stand: 1.35 });
        answer(c, [0.35, 1.45, 0], [0.3, 1, 0], hit, t, 1.35, 4);
        if (t > 40 && t < 47) loner(c, lerp(H, B, smooth(38, 47, t)), norm(sub(B, H)), t, { a: bump(t, 39, 41, 44, 47), k: 0.9, speed: 2 });
        if (t > 44) { hole(c, B, 0.4, LOW, bump(t, 43, 47, 50, 54)); sinking(c, 'hero', B, 0.4, 1 - up, pose(t)); own(c, 'hero', B, 0.4, pose(t + LEAD), L, { a: up }); }
        return;
      }
      const H = [-1.05, 0, 0], Z = [0.95, 0, 0], h = [13, 30, 53], G = { raiseR: 0.95, raiseL: 1.25, spreadR: -0.05, spreadL: -0.15, lean: 0.22, legR: -0.45, legL: 0.5, headPitch: -0.05 };
      const pose = u => play(u, [[0, G], [8, Object.assign({}, G, { raiseL: 0.8, lean: 0.05 })], [11.5, { raiseR: 0.7, raiseL: 1.55, spreadR: 0.1, spreadL: 0, lean: 0.35, legR: -0.55, legL: 0.7, headPitch: -0.05 }], [16, { raiseR: 0.7, raiseL: 1.5, spreadR: 0.1, spreadL: 0, lean: 0.35, legR: -0.55, legL: 0.7, headPitch: -0.05 }], [22, { raiseR: 2.5, raiseL: 0.9, spreadR: 0.3, spreadL: 0, lean: 0.1, legR: -0.6, legL: 0.6, headPitch: -0.3 }], [28.5, { raiseR: 0.75, raiseL: -0.3, spreadR: -0.2, spreadL: 0.4, lean: 1.0, legR: -0.9, legL: 1.1, headPitch: -0.2 }], [35, { raiseR: 0.75, raiseL: -0.3, spreadR: -0.2, spreadL: 0.4, lean: 1.0, legR: -0.9, legL: 1.1, headPitch: -0.2 }], [43, { raiseR: 0.5, raiseL: 0.2, spreadR: 0.1, spreadL: 0.3, lean: 0.4, legR: -0.4, legL: 0.6, headPitch: -0.1 }], [51, { raiseR: 2.35, raiseL: -0.1, spreadR: 0.05, spreadL: 0.4, lean: -0.05, legR: -0.35, legL: 0.45, headPitch: 0.1 }], [64, { raiseR: 2.35, raiseL: -0.1, spreadR: 0.05, spreadL: 0.4, lean: -0.05, legR: -0.35, legL: 0.45, headPitch: 0.1 }], [80, G]]);
      const fp = u => ({ headPitch: 0.75 * bump(u, h[0], h[0] + 1.5, h[0] + 4, h[0] + 10) - 0.2 * bump(u, h[1], h[1] + 2, 60, 62), roll: 0.35 * bump(u, h[0], h[0] + 1.5, h[0] + 4, h[0] + 10), lean: 0.95 * bump(u, h[1], h[1] + 2, 50, 54), raiseR: 1.42 - 1.0 * bump(u, h[1], h[1] + 2, 60, 62), raiseL: 1.36 - 1.0 * bump(u, h[1], h[1] + 2, 60, 62), hurt: bump(u, h[0], h[0] + 1, h[0] + 3, h[0] + 6) + bump(u, h[1], h[1] + 1, h[1] + 3, h[1] + 6) });
      const FO = { hits: [[h[2], -1.1, 1, 0.7]], dir: [1, 0, 0], pose: fp }, F = foePose(Z, Math.PI, t, FO), GG = foePose(Z, Math.PI, t + LEAD, FO), up = bump(t, 42, 50, 62, 74);
      body(c, 'zombie', F.p, F.y, F.pose);
      const hot = Math.max(bump(t, h[0] - 3, h[0] - 1, h[0] + 4, h[0] + 9), bump(t, h[1] - 3, h[1] - 1, 66, 78)); if (up < 0.03) plain(c, 'zombie', F.p, GG.y, GG.pose, L, { hot });
      else { // its own shadow, getting up behind it, and swinging
        const back = [Z[0] + 1.15, 0, 0.1], sw = play(t, [[42, ZOM], [49, { raiseR: 2.7, raiseL: 0.4, spreadR: 0.2, spreadL: 0.4 }], [53, { raiseR: 0.9, raiseL: -0.3, lean: 0.55 }], [62, { raiseR: 0.9, raiseL: -0.3, lean: 0.55 }], [74, ZOM]]), al = falls(L, Z)[0];
        risen(c, 'zombie', [mixN(Z[0], back[0], up), 0, 0.1 * up], Math.PI, sw, { k: 1.12, up, lie: al, tall: 0.12 });
      }
      shade(c, H, 0, t, pose, L);
      // the jab lands on nothing; the cross goes into the ground
      if (t > 10 && t < 20) crescent(c, [0.0, 1.35, 0.1], [0, 0, 1], 0.32 + 0.05 * (t - 10), 0, 2.4, 0.13, bump(t, 10, 12, 14, 20));
      answer(c, [0.95, 1.62, 0], [0.9, 0.2, -0.3], h[0], t, 0.8, 2);
      const lowp = add(Z, mul(falls(L, Z)[0], 0.55)); if (t > 27 && t < 38) for (const r of [0, 0.35]) crescent(c, [lowp[0] - 0.5, 0.05, lowp[2]], UP, 0.35 + r + 0.09 * (t - 27), 0.6, 4.4, 0.16, bump(t, 27, 29, 31, 38));
      answer(c, [0.95, 1.0, 0], [0.4, 0.4, 0.5], h[1], t, 0.9, 7); answer(c, [1.05, 1.35, 0], [-1, 0.25, 0], h[2], t, 1.4, 5);
    },
  });

  // ---------------------------------------------------------------- getting around
  const WX = 1.4, WH = 4, GATE = (() => { const B = []; for (let z = -4; z < 5; z++) { if (z % 2 === 0) B.push([[-3, 0.95, z], [0.08, 0.85, 0.08], rgb(0x4b4f55)]); } B.push([[-3, 1.75, 0], [0.08, 0.07, 4.5], rgb(0x565b62)], [[-3, 0.35, 0], [0.08, 0.06, 4.5], rgb(0x565b62)]); for (let z = -4; z < 5; z++) for (let i = 0; i < 2; i++) B.push([[-3, 1.05, z + 0.33 * (i + 1)], [0.04, 0.72, 0.04], rgb(0x5d636b)]); return B; })();
  const HIGH = (() => { const B = []; for (let y = 0; y < WH; y++) for (let z = -4; z < 5; z++) B.push([[WX + 0.75, y + 0.5, z], [0.75, 0.5, 0.5], mul(y === WH - 1 ? mul(STONE, 1.1) : STONE, 0.85 + 0.25 * hash(z * 7 + 31, y * 13))]); return B; })();
  scene({
    id: 'flat', name: 'Flat', kind: 'Getting around · Levels 1, 6 and 20', length: 128, night: false,
    cam: { target: [0, 1.4, 0], yaw: -Math.PI / 2 - 0.35, pitch: 0.42, dist: 9.6 },
    camFor(o) { return o.v === 'road' ? { target: [1.0, 1.0, 0.4], yaw: -0.55, pitch: 0.48, dist: 15 } : { target: [0, 1.3, 0], yaw: -Math.PI / 2 + 0.55, pitch: 0.42, dist: 9.2 }; },
    options: [{ key: 'v', label: 'Show', start: 0, values: [['wall', 'Under and up'], ['road', 'Evening Road']] }],
    about: 'A shadow doesn\'t care what it lies on. Hold Go Under and move, and you go flat over the ground, half as fast again as a run. Bars are nothing. And a shadow bends where the ground meets a wall and goes on up, so from Level 6 you do too, and over the top, and down the far side.',
    aboutFor(o) { return o.v === 'road' ? 'When the sun is low your shadow lies right across the land, over the river and up the hill. From Level 20 that is a road, and you can go the whole length of it in one breath: up to 200 blocks, straight away from the light.' : this.about; },
    beats: [[0, 'Bars, and a wall'], [10, 'Down'], [24, 'Under the gate'], [44, 'The ground bends, and so do you'], [70, 'Over the top'], [84, 'Down the far side'], [100, 'And up']],
    beatsFor(o) { return o.v === 'road' ? [[0, 'The sun behind you, very low'], [16, 'Your shadow gets to the hill before you'], [40, 'Down'], [46, 'And along it, all in one breath'], [70, 'Up at the far end, long after the river']] : this.beats; },
    build: ['Its own mover, which keeps the face of the block it lies on; walls, ceilings and edges are all one surface to it', 'The hitbox is a slab 0.2 thick, so it fits wherever a 0.2 slab fits: under doors, between bars', 'Evening Road is one swept trip along the shadow\'s own line, stopped by the first light in the way'],
    // the camera walks round the wall with it, so both faces are seen
    view(t, o) {
      if (o.v === 'road') return null;
      const a = -Math.PI / 2 + mixN(0.62, -0.72, smooth(56, 84, t)), p = 0.45, d = 8.6, T = [mixN(-1.0, 3.4, smooth(30, 96, t)), 1.3, 0];
      return { eye: add(T, [-Math.cos(a) * Math.cos(p) * d, Math.sin(p) * d, -Math.sin(a) * Math.cos(p) * d]), target: T };
    },
    stage(c, o) {
      const L = this.light(o);
      if (o.v === 'road') { this.country(c); return; }
      build(c, GATE); build(c, HIGH); shades(c, GATE, L); shades(c, HIGH, L);
    },
    light(o) { return o.v === 'road' ? SUN(Math.PI + 0.12, 0.07) : SUN(-2.2, 0.8); },
    country(c) {
      // a river across the way, and a hill beyond it
      if (c.solid()) { for (let z = -14; z < 14; z++) for (let x = 3; x < 7; x++) c.litFace([x, 0.008, z], [x, 0.008, z + 1], [x + 1, 0.008, z + 1], [x + 1, 0.008, z], mul(rgb(0x2f5f9a), 0.9 + 0.2 * hash(x * 5, z * 11)), 1); for (let s = 0; s < 4; s++) for (let z = -8 + s; z < 8 - s; z++) for (let x = 11 + s; x < 17; x++) c.box([x + 0.5, s + 0.5, z + 0.5], 0.5, 0.5, 0.5, 0, 0, 0, mul([0.36, 0.6, 0.24], 0.88 + 0.16 * hash(x * 31 + s, z * 17)), 1); }
      for (const [x, z] of [[-1, -5], [9, 5], [8.6, -6], [1.2, -7.4]]) { tree(c, x, z, 3.4, 1); if (c.soft()) film(c, rows(treeBoxes(x, z, 3.4, 1).map(([at, h]) => hull(corners(at, h, K.I3).map(p => cast(SUN(Math.PI + 0.12, 0.16), [p[0], Math.max(0, p[1]), p[2]])))), 0.1), (u, v) => [u, 0.02, v], { a: (u, v) => u > 11 ? 0 : 0.8, soft: 0.22, ink: PLAIN, dark: 0.45, rim: 0, wide: 0.5, tall: 0.5 }); }
    },
    draw(c, t) {
      const o = this.opt, L = this.light(o);
      if (o.v === 'road') {
        const H = [-8, 0, 0], long = smooth(6, 34, t), go = smooth(44, 70, t), end = 22, hgt = x => x < 11 ? 0.03 : Math.min(4, Math.floor(x - 11) + 1) + 0.03;
        const dir = norm([1, 0, -0.03]), pose = u => play(u, [[0, REST], [12, { raiseR: 2.7, raiseL: 2.7, spreadR: 0.3, spreadL: 0.3, lean: -0.05, legR: 0.1, legL: -0.1, headPitch: 0.1 }], [34, { raiseR: 2.7, raiseL: 2.7, spreadR: 0.3, spreadL: 0.3, lean: -0.05, legR: 0.1, legL: -0.1, headPitch: 0.1 }], [42, LOW], [72, LOW], [84, REST]]), k = smooth(38, 45, t), up = smooth(68, 76, t);
        const map = (u, v) => { const x = v * (0.35 + 0.65 * long) * end / 2.35, X = H[0] + dir[0] * x, st = X >= 11 && X < 15 ? 1 : 0, f = X - Math.floor(X); void st; void f; return [X, hgt(X), dir[2] * x + u * (1 + 0.6 * x / end)]; };
        if (c.soft()) { const man1 = man(Object.assign({}, pose(t + LEAD), { legR: 0.05, legL: -0.05 }), 0.6), R = rows(man1, 0.02, 160); ink(c, R, map, { rim: 0.4, w: 0.05, dv: 0, du: 0.9, soft: v => 0.02 + 0.07 * v, tall: 0.05, fine: 0.012, a: 1 - smooth(76, 96, t), deep: (u, v) => { const x = v / 2.35; return 0.08 + 0.9 * Math.max(0, 1 - Math.abs(x - go) * 7) * (t > 42 && t < 74 ? 1 : 0) + 0.2 * x; } }); }
        if (k < 1) sinking(c, 'hero', H, 0, k, pose(t)); 
        const E = [H[0] + end * 0.985, hgt(H[0] + end * 0.985), dir[2] * end]; if (t > 66) { K.figure(c, 'hero', add(E, [0, -2 * (1 - up), 0]), 0, pose(t)); }
        // what runs along it: crescents, bow waves on a dark road
        if (t > 43 && t < 74) for (let i = 0; i < 3; i++) { const x = H[0] + end * clamp(go - 0.05 * i, 0, 1); crescent(c, [x - 0.5, hgt(x) + 0.03, dir[2] * end * go], UP, 0.75 + 0.2 * i, 0, 2.2, 0.26, bump(t, 43, 47, 68, 74) * (1 - 0.3 * i)); }
        ripple(c, H, 0, 41, t); if (t > 68) ripple(c, [E[0], E[1], E[2]], 0, 68, t);
        return;
      }
      const H0 = [-5.4, 0, 0], k = smooth(8, 14, t), up = smooth(98, 106, t), S = [6.8 - 0.0, WH, 1.5, WH]; // along the ground, up, over, down
      const s = -0.2 + 20.4 * (0.36 * smooth(12, 44, t) + 0.215 * smooth(42, 68, t) + 0.09 * smooth(64, 78, t) + 0.335 * smooth(74, 100, t));
      const surf = q => { const g = WX - H0[0], o = 0.03; if (q < g) return [H0[0] + q, o]; if (q < g + WH) return [WX - o, q - g]; if (q < g + WH + 1.5) return [WX + q - g - WH, WH + o]; if (q < g + 2 * WH + 1.5) return [WX + 1.5 + o, WH - (q - g - WH - 1.5)]; return [WX + 1.5 + (q - g - 2 * WH - 1.5), o]; };
      const pose = u => play(u, [[0, LOW], [98, LOW], [112, REST]]), B = surf(20.2);
      if (t < 15) { hole(c, H0, 0, LOW, bump(t, 5, 11, 14, 20)); sinking(c, 'hero', H0, 0, k, LOW); own(c, 'hero', H0, 0, LOW, L, { a: 1 - k }); }
      ripple(c, H0, 0, 9, t);
      const mv1 = bump(t, 12, 15, 98, 103);
      if (mv1 > 0) loner(c, [0, 0, 0], [1, 0, 0], t, { a: mv1, speed: 1.6, k: 1, map: (u, v) => { const p = surf(s + v * 1.15 - 1.4); return [p[0], p[1], u * 1.2]; }, du: 0.8, dv: 0.3 });
      if (t > 96) { const P = [B[0] - 0.2, 0, 0]; hole(c, P, 0, LOW, bump(t, 95, 100, 108, 114)); sinking(c, 'hero', P, 0, 1 - up, pose(t)); own(c, 'hero', P, 0, pose(t + LEAD), L, { a: up }); ripple(c, P, 0, 99, t); }
    },
  });

  // ---------------------------------------------------------------- evolutions
  scene({
    id: 'evolutions', name: 'Choosing a way to do it', kind: 'Move evolutions · three of the ten', length: 104, night: false,
    cam: { target: [0.4, 0.9, 0], yaw: -Math.PI / 2 + 0.45, pitch: 0.5, dist: 8 },
    camFor(o) { return o.v === 'line' ? { target: [1.4, 0.4, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.62, dist: 10.6 } : o.v === 'both' ? { target: [0, 1.0, 0.3], yaw: -Math.PI / 2 + 0.14, pitch: 0.42, dist: 8.6 } : { target: [0.4, 1.1, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.45, dist: 8 }; },
    options: [{ key: 'v', label: 'Evolution', start: 0, values: [['knife', 'Knife in the Back'], ['line', 'Down the Line'], ['both', 'Both Hands']] }],
    about: 'Underhand, chosen for one heavy blow. The hand that gets up isn\'t open any more. It\'s held flat, like a blade, and if the foe isn\'t looking your way it comes down three times as hard.',
    abouts: { line: 'Underhand, chosen for a crowd. The blow doesn\'t stop at the first shadow. It runs on into the next one, for as long as they touch, through up to eight. Late in the day a whole patrol is one long line.', both: 'Hand Shadows, chosen twice over. Two at once, one from each side, and nowhere to stand in the middle.' },
    aboutFor(o) { return this.abouts[o.v] || this.about; },
    beats: [[0, 'Its back is to you'], [24, 'A hand, held flat'], [40, 'It draws back'], [47, 'Once']],
    beatsFor(o) { return o.v === 'line' ? [[0, 'Six of them, and a low sun'], [22, 'The first one\'s shadow'], [28, 'Runs into the second\'s'], [34, 'And on, to the end'], [58, 'One blow']] : o.v === 'both' ? [[0, 'Arms wide'], [14, 'One each side'], [36, 'Shut']] : this.beats; },
    build: ['An evolution is a branch in the same cast, not a new move', 'The line is found once, at the first touch: shadow outlines that overlap, nearest first, up to eight', 'Each foe is struck as the drawing reaches it'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'line') {
        const L = SUN(Math.PI - 0.08, 0.62 * 0.75), foes = Array.from({ length: 6 }, (_, i) => [-1.4 + 1.62 * i, 0, 0.22 * Math.sin(i * 2.1)]), H = [-5.6, 0, 0], h = i => 26 + 5 * i;
        foes.forEach((z, i) => foe(c, z, i * 0.01, t, L, { hits: [[h(i), 0.8, 1, 0.7]], dir: norm([-0.35, 0, i % 2 ? 1 : -1]), hot: u => bump(u, h(i) - 5, h(i) - 2, h(i) + 12, h(i) + 26), walk: 0.7, seed: i, pose: () => ({ raiseR: 0.3, raiseL: 0.2 }) }));
        const pose = u => play(u, [[0, LOW], [8, REACH], [24, REACH], [28, SNAP], [60, SNAP], [76, REST]]);
        shade(c, H, 0, t, pose, L); reach(c, H, [-1.2, 0, 0], smooth(6, 21, t) * (1 - smooth(36, 50, t)), { size: 1.6 });
        const x = (t - 24) / 5, X = -1.4 + 1.62 * x; if (t > 22 && t < 56) for (let i = 0; i < 3; i++) crescent(c, [X + 0.4 - 0.4 * i, 0.05, 0.1], UP, 0.95, 0, 2.0, 0.3, bump(t, 22, 25, 50, 56) * (1 - 0.3 * i));
        foes.forEach((z, i) => { riser(c, add(z, [0.85, 0, 0]), [-1, 0, 0], bump(t, h(i) - 5, h(i) - 1, h(i) + 4, h(i) + 12), 0.65 * smooth(h(i) - 1, h(i) + 2, t), 1.15, { wrist: 0.7 }); answer(c, chest(z), [-0.4, 0.5, i % 2 ? 0.6 : -0.6], h(i), t, 1, i); });
        return;
      }
      if (v === 'both') {
        const L = SUN(Math.PI / 2 + 0.3, 0.8), H = [0, 0, 2.9], bite = 37, k = bump(t, 8, 18, 52, 64), open = smooth(10, 30, t) * (1 - smooth(bite - 1.5, bite + 1.5, t)), foes = [[-0.55, 0, -0.35], [0.6, 0, -0.35]];
        const w = { raiseR: 1.5, raiseL: 1.5, spreadR: 1.35, spreadL: 1.35, lean: 0, legR: 0.3, legL: -0.3, headPitch: 0.1 }, sh = { raiseR: 1.5, raiseL: 1.5, spreadR: -0.2, spreadL: -0.2, lean: 0.35, legR: 0.6, legL: -0.5, headPitch: -0.1 }, pose = u => play(u, [[0, REST], [10, w], [bite - 2, w], [bite, sh], [bite + 14, sh], [bite + 28, REST]]);
        foes.forEach((z, i) => foe(c, z, Math.PI / 2, t, L, { hits: [[bite + 1, 1.1, 1, 1.5]], dir: [i ? -0.15 : 0.15, 0, -1], pose: u => ({ headPitch: 0.3 * smooth(16, 26, u) }) }));
        beastly(c, 'crocodile', [open], [-2.75, 0, -0.35], [1, 0, 0], 1.0, k); beastly(c, 'crocodile', [open], [2.75, 0, -0.35], [-1, 0, 0], 1.0, k);
        foes.forEach((z, i) => answer(c, chest(z), [i ? 0.5 : -0.5, 0.8, 0], bite + 1, t, 1.6, i + 1));
        shade(c, H, -Math.PI / 2, t, pose, L, { a: 1 - 0.5 * k });
        return;
      }
      const L = PM(), Z = [2.3, 0, 0], H = [-3.4, 0, 0], hit = 48, pose = u => play(u, [[0, LOW], [10, REACH], [26, REACH], [40, Object.assign({}, SNAP, { raiseR: 2.9 })], [48, { raiseR: 0.7, raiseL: -0.5, spreadR: 0, spreadL: 0.4, lean: 0.95, legR: 0.9, legL: -0.8, headPitch: -0.3 }], [62, { raiseR: 0.7, raiseL: -0.5, spreadR: 0, spreadL: 0.4, lean: 0.95, legR: 0.9, legL: -0.8, headPitch: -0.3 }], [80, REST]]);
      foe(c, Z, 0, t, L, { hits: [[hit, 0.5, 1, 0.1]], dir: [1, 0, 0], hot: u => bump(u, 20, 24, 58, 72), armour: { chest: true, helmet: true }, pose: () => ({ raiseR: 0.2, raiseL: 0.2 }) });
      shade(c, H, 0, t, pose, L); reach(c, H, [Z[0] - 0.6, 0, 0.1], smooth(8, 24, t) * (1 - smooth(60, 76, t)), { open: 0.1 });
      const up = bump(t, 24, 38, 58, 70), fall = smooth(46, 49, t);
      if (up > 0 && c.soft()) { const long = 3.6, m = sheet([Z[0] - 1.35, 0, 0.05], [1, 0, 0], s => (1.62 + 0.28 * smooth(38, 45, t) * (1 - fall)) * smooth(0, 0.4, s) * smooth(0, 1, up) - 1.05 * fall * smooth(0.7, 1.6, s), long); const B = onto((u, v) => m(u, v + 1.4), handBones(0.05, 1.25, 1, 1.4, 1.85, 0.15, [0.13, 0.4])); seated(c, B, B[0].a, 0.6 * up, { a: up }); dark(c, B, { a: smooth(0, 0.2, up), melt: 0.45, most: 380 }); }
      crescent(c, [Z[0] - 0.9, 0.6, 0], [0, 0, 1], 2.4, mixN(1.9, 0.5, (t - 45) / 6), 1.6, 0.6, bump(t, 45, 47, 49, 55));
      answer(c, chest(Z), [0.4, 0.8, 0.2], hit, t, 2.2, 11); if (t > hit && t < hit + 14) for (const s of [0, 1]) crescent(c, [Z[0], 0.05, 0], UP, 0.7 + 0.14 * (t - hit), 0.3 + s * Math.PI, 2.6, 0.24, 1 - (t - hit) / 14);
    },
  });

  // ---------------------------------------------------------------- the two Signatures
  scene({
    id: 'lowsun', name: 'Low Sun', kind: 'Signature · Level 10 · Dusk', length: 136, night: false,
    cam: { target: [0.4, 1.0, 0], yaw: -0.5, pitch: 0.42, dist: 12.5 },
    about: 'You kneel and lay one hand flat on the ground, and the sun goes down. Only here, and only for three seconds. It slides low behind your foes, and every shadow swings round and stretches, longer and longer, until all of them run in under your hand. Then you close it, and everyone is pulled off their feet by their own shadow.',
    beats: [[0, 'High sun, short shadows, all one way'], [14, 'One hand, flat on the ground'], [22, 'The sun slides down behind them'], [34, 'The shadows swing round'], [56, 'And stretch, until they reach you'], [68, 'You close your hand'], [72, 'Pulled off their feet by their own shadows'], [90, 'In a heap'], [104, 'And the sun comes back up']],
    build: ['The world\'s real sun never moves: inside 24 blocks the ground is dimmed and each body\'s shadow is drawn from the light you brought', 'Each shadow\'s bearing and length are worked out once and eased on the server\'s clock, so the pull starts as the tip arrives', 'At night it is the moon that comes down'],
    foes: [[1.8, 0, -2.6], [3.2, 0, -0.7], [2.6, 0, 1.5], [0.6, 0, 3.0], [4.8, 0, 0.6]],
    draw(c, t) {
      const H = [-4.6, 0, 0], palm = [-3.75, 0, 0.12], k = bump(t, 20, 60, 100, 118), shut = 69, day = c.daylight > 0.7;
      veil(c, (day ? 0.5 : 0.25) * k, mixc(INK, DEEP, 0.35));
      const sy = mixN(15, 3.0, k); c.soft() && c.disc([26, sy, mixN(-14, -2, k)], norm([1, 0.05, 0]), 2.1, MOON, 0.95 * smooth(0.02, 0.2, k), 0.9 * smooth(0.02, 0.2, k)); if (c.glow()) c.glowAt([25.5, sy, mixN(-14, -2, k)], 7, MOON, 0.55 * smooth(0.02, 0.3, k));
      const sun = SUN(-2.2, 1.05), a0 = 0.94;
      this.foes.forEach((z, i) => {
        const to = sub(palm, z), d = Math.hypot(to[0], to[2]), hit = shut + 2 + i * 1.5, pull = smooth(hit, hit + 17, t), stop = 1.25 + 0.42 * (i % 3), P = add(z, mul(norm(to), (d - stop) * pull)), y = Math.max(0, 0.9 * Math.sin(Math.PI * clamp((t - hit) / 12, 0, 1)) * 0.7) + (t > hit + 12 ? 0.28 * (i % 2) : 0), f = yawTo(z, H);
        const a1 = Math.atan2(to[2], to[0]); let da = a1 - a0; while (da > Math.PI) da -= TAU; while (da < -Math.PI) da += TAU;
        const ks = smooth(28 + i, 58 + i, t) * (1 - smooth(96, 114, t)), e0 = 1.05, e1 = Math.atan(1.95 / Math.max(0.6, d + 0.2)), len0 = mixN(1.9 / Math.tan(e0), 1.95 / Math.tan(e1), ks), el = Math.atan(1.92 / len0), LL = SUN(a0 + da * smooth(24 + i, 46 + i, t) * (1 - smooth(100, 116, t)) + Math.PI, el);
        const tum = pull > 0 ? 1.5 * smooth(hit, hit + 7, t) : 0, pose = { raiseR: 0.3 + 2.4 * smooth(hit, hit + 5, t), raiseL: 0.3 + 2.2 * smooth(hit, hit + 5, t), headPitch: -0.3 * bump(t, 34, 44, 66, 70), legR: 0.2 * tum, legL: -0.2 * tum, tumble: tum, hurt: bump(t, hit, hit + 2, hit + 4, hit + 9) };
        if (t < hit) plain(c, 'zombie', z, f, pose, LL, { hot: smooth(56, 64, t) });
        else { const S = outline('zombie', z, f, { raiseR: 0.3, raiseL: 0.3 }, LL), g = 1 - pull * 0.8, R = rows(S.polys, 0.08); if (t < hit + 20) ink(c, R, (u, v) => { const x = d - (d - v) * 1; const p = S.map(u, x * g + (d - stop) * pull * (1 - 0) * (1 - x / Math.max(0.1, d))); return p; }, { a: 1 - smooth(hit + 10, hit + 19, t), rim: 0.6, soft: fallen(0.03, 0.05, 0.3), deep: 0.12, fine: 0.018 }); }
        body(c, 'zombie', add(P, [0, y + (tum > 0.8 ? 0.12 : 0), 0]), f, pose);
        if (t > hit + 14) plain(c, 'zombie', P, f, pose, sun, { a: smooth(100, 112, t) });
      });
      const pose = u => play(u, [[0, REST], [8, LOW], [16, { raiseR: 0.75, raiseL: -0.6, spreadR: 0, spreadL: 0.5, lean: 1.05, legR: 1.2, legL: -0.5, headPitch: -0.6 }], [66, { raiseR: 0.75, raiseL: -0.6, spreadR: 0, spreadL: 0.5, lean: 1.05, legR: 1.2, legL: -0.5, headPitch: -0.55 }], [71, { raiseR: 0.35, raiseL: 0.3, spreadR: 0, spreadL: 0.6, lean: 0.55, legR: 1.1, legL: -0.7, headPitch: -0.3 }], [92, { raiseR: 0.35, raiseL: 0.3, spreadR: 0, spreadL: 0.6, lean: 0.55, legR: 1.1, legL: -0.7, headPitch: -0.3 }], [112, REST]]);
      const HP = add(H, [0, -0.3 * bump(t, 8, 16, 96, 108), 0]); K.figure(c, 'hero', HP, 0, pose(t)); own(c, 'hero', H, 0, pose(t + LEAD), SUN(mixN(-2.2, 0.0, k), mixN(1.05, 0.5, k)), { rim: 0.5 });
      // your hand's own shadow, spread on the ground where theirs all come in
      const g = bump(t, 14, 26, 96, 110), cl = smooth(66, 70, t); if (g > 0 && c.soft()) ink(c, handRows(1 - 0.85 * cl, 1.1, 1, 0.3), (u, v) => [palm[0] + (v * 1.9 - 0.4) * g, 0.03, palm[2] + u * 1.9 * g], { rim: 0.6, w: 0.03, soft: v => 0.025 + 0.12 * (1 - smooth(-0.3, 0.2, v)), deep: (u, v) => 0.55 - 0.5 * Math.hypot(u, v), fine: 0.01 });
      if (t > 66 && t < 80) for (const r of [0, 0.5]) crescent(c, add(palm, [0.7, 0.05, 0]), UP, Math.max(0.2, 2.6 - r - 0.17 * (t - 66)), 0, 2.4, 0.24, bump(t, 66, 69, 74, 80));
      answer(c, [-2.2, 0.6, 0.1], [0.2, 0.8, 0], 88, t, 1.8, 4);
    },
  });

  scene({
    id: 'cutloose', name: 'Cut Loose', kind: 'Signature · Level 25 · Midnight', length: 148, night: false,
    cam: { target: [0.9, 0.95, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.36, dist: 6.8 },
    about: 'You bend down behind them and cut their shadow off at the heels. It gets up. For fifteen seconds it does to them whatever they do: swing a sword and it swings one back, and it never misses, because it knows what they\'re going to do. They\'ve gone quite grey, and there is nowhere they can hide from you.',
    beats: [[0, 'Behind it'], [12, 'You reach for its heels'], [20, 'Cut'], [28, 'The shadow gets up'], [36, 'The colour goes out of its owner'], [54, 'It swings. So does the other'], [58, 'Only one of them gets hurt'], [82, 'Again'], [110, 'You leave them to it']],
    build: ['The foe\'s own blows are sent back at it at half strength; nothing is copied but what it does', 'Dark, silent, in its owner\'s own shape. It has no will, no name and no health, and it goes when the time is up', 'A boss\'s only comes half away: three blows, and it stays at its feet'],
    draw(c, t) {
      const L = SUN(Math.PI + 0.35, 0.6), Z = [0.3, 0, 0], cut = 21, up = smooth(27, 40, t), end = smooth(128, 142, t), H0 = [-1.35, 0, 0.1], leave = smooth(94, 146, t), H = add(H0, [-3.4 * leave, 0, 0.9 * leave]), hits = [58, 86, 112];
      const swing = u => { let q = { raiseR: 0.6, raiseL: 0.4, spreadR: 0.1, spreadL: 0.1, legR: 0.15, legL: -0.15, lean: 0.05 }; for (const h of hits) if (u > h - 14 && u < h + 14) q = play(u, [[h - 14, q], [h - 5, { raiseR: 2.7, raiseL: 0.7, spreadR: 0.2, spreadL: 0.3, lean: -0.15, legR: 0.35, legL: -0.4 }], [h, { raiseR: 1.1, raiseL: -0.3, spreadR: 0, spreadL: 0.3, lean: 0.45, legR: 0.7, legL: -0.5 }], [h + 5, { raiseR: 1.1, raiseL: -0.3, spreadR: 0, spreadL: 0.3, lean: 0.45, legR: 0.7, legL: -0.5 }], [h + 14, q]]); return q; };
      const hurt = hits.reduce((x, h) => Math.max(x, bump(t, h, h + 1, h + 4, h + 9)), 0), back = hits.reduce((x, h) => x + 0.22 * smooth(h, h + 5, t), 0), F = [Z[0] - back * 0.55, 0, 0], turn = 0;
      K.SKIN.paling = Object.fromEntries(Object.entries(K.SKIN.ally).map(([n, x]) => { const l = (x[0] + x[1] + x[2]) / 3; return [n, mixc(x, mul([l, l, l * 1.06], 0.95), smooth(24, 44, t) * (1 - end))]; }));
      const fp = u => Object.assign({ headPitch: 0.35 * bump(u, 24, 28, 34, 40) }, swing(u)), pf = fp(t); pf.hurt = hurt; pf.lean = (pf.lean || 0) - 0.55 * hurt; body(c, 'paling', F, turn, pf);
      if (up <= 0) plain(c, 'ally', F, turn, fp(t), L, { hot: bump(t, 16, 20, 60, 61) });
      // it gets up from the far end of where it lay, facing its owner
      else if (end < 1) risen(c, 'ally', [mixN(F[0], Z[0] + 1.75, up), 0, mixN(0, 0.05, up)], Math.PI, swing(t + 1.5), { up, lie: falls(L, Z)[0], tall: 0.05, hands: 0, a: 1 - end });
      const pose = u => mixPose(play(u, [[0, LOW], [10, { raiseR: 0.9, raiseL: 0.2, spreadR: 0, spreadL: 0.4, lean: 1.1, legR: 1.25, legL: -0.5, headPitch: -0.4 }], [18, { raiseR: 0.6, raiseL: 0.2, spreadR: 0.5, spreadL: 0.4, lean: 1.2, legR: 1.25, legL: -0.5, headPitch: -0.4 }], [23, { raiseR: 0.9, raiseL: 0.1, spreadR: -0.4, spreadL: 0.4, lean: 1.15, legR: 1.2, legL: -0.5, headPitch: -0.4 }], [40, { raiseR: 0.9, raiseL: 0.1, spreadR: -0.2, spreadL: 0.4, lean: 0.9, legR: 1.0, legL: -0.5, headPitch: -0.1 }], [58, LOW], [90, REST]]), { raiseR: 0.4 * Math.sin(u * 0.4), raiseL: -0.4 * Math.sin(u * 0.4), legR: -0.5 * Math.sin(u * 0.4), legL: 0.5 * Math.sin(u * 0.4), lean: 0.05 }, smooth(94, 102, u));
      const hy = Math.PI * smooth(90, 98, t) * 0.92, bend = bump(t, 6, 14, 42, 58); K.figure(c, 'hero', add(H, [0, -0.32 * bend, 0]), hy, pose(t)); own(c, 'hero', H, hy, pose(t + LEAD), L);
      if (t > cut - 5 && t < cut + 7) crescent(c, [Z[0] - 0.05, 0.07, 0], UP, 0.55, mixN(-2.4, 1.2, (t - cut + 5) / 9), 1.8, 0.26, bump(t, cut - 5, cut - 2, cut + 1, cut + 7));
      answer(c, [Z[0] + 0.1, 0.15, 0], [0.4, 0.7, 0], cut, t, 0.9, 3);
      hits.forEach((h, i) => { answer(c, chest(F, 1.3), [-0.9, 0.35, 0], h, t, 1.35, i); });
    },
  });

  // ---------------------------------------------------------------- the three Supers
  scene({
    id: 'supers', name: 'The three Supers', kind: 'One for each class', length: 150, night: false,
    cam: { target: [0, 1.2, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.4, dist: 10 },
    camFor(o) { return o.v === 'defense' ? { target: [0, 1.3, 0], yaw: -Math.PI / 2 + 0.42, pitch: 0.58, dist: 9.6 } : o.v === 'support' ? { target: [0, 1.7, -0.5], yaw: -Math.PI / 2 + 0.1, pitch: 0.13, dist: 9.5 } : { target: [0, 0.9, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.42, dist: 9.2 }; },
    options: [{ key: 'v', label: 'Class', start: 0, values: [['offense', 'Offense'], ['defense', 'Defense'], ['support', 'Support']] }],
    about: 'Falls First. Every light goes out. For two seconds there is nothing but pale crescents, one after another, in the dark. When the light comes back you\'re already walking away, and nobody has moved. Then, on the ground, their shadows fall down. A moment later, so do they.',
    aboutFor(o) { return o.v === 'defense' ? 'Cupped Hands. Two hands, each as big as a house, come up out of the ground on either side of your team and close over it, the way you\'d shelter a match. For ten seconds nothing gets in. Then they open, and everything they caught goes back where it came from.' : o.v === 'support' ? 'Good Night. You take hold of the edge of the dark and pull it over everyone like a blanket. Fifteen seconds of night: your friends get a whole night\'s sleep out of it and stand up mended. Your enemies nod off where they are, and stay that way until something touches them.' : this.about; },
    beats: [[0, 'Four of them, and you'], [16, 'The light goes'], [24, 'One'], [30, 'Two, three, four'], [58, 'Light again. You\'re walking away'], [76, 'Nobody has moved'], [92, 'Their shadows fall down'], [104, 'And then they do']],
    beatsFor(o) { return o.v === 'defense' ? [[0, 'Everything is coming at once'], [14, 'Two great hands get up'], [34, 'And close'], [44, 'Nothing gets in'], [98, 'They open'], [104, 'And give it all back']] : o.v === 'support' ? [[0, 'Your friends, worn out'], [12, 'You take hold of the edge of the dark'], [18, 'And pull it over'], [50, 'Night'], [58, 'Your enemies nod'], [84, 'Your friends get up as good as new'], [124, 'Morning']] : this.beats; },
    build: ['Falls First is decided in the dark on the server, and paid out when the shadows land', 'Cupped Hands is one shared shell with two halves; what it catches is kept as a list and thrown back', 'Good Night is a real change of light for everyone inside it, never on anyone\'s screen who is outside'],
    draw(c, t) {
      const v = this.opt.v, day = c.daylight > 0.7;
      if (v === 'defense') {
        const L = SUN(-2.3, 0.9), k = bump(t, 12, 36, 98, 112), team = [['hero', [0, 0, 0.2], 0.4], ['ally', [-0.95, 0, -0.5], 2.6], ['villager', [0.85, 0, -0.6], -0.6]], eye = c.camera();
        const pose = u => play(u, [[0, REST], [12, { raiseR: 1.5, raiseL: 1.5, spreadR: 1.2, spreadL: 1.2, lean: 0.2, legR: 0.5, legL: -0.5 }], [34, { raiseR: 2.4, raiseL: 2.4, spreadR: -0.15, spreadL: -0.15, lean: 0, legR: 0.3, legL: -0.3 }], [96, { raiseR: 2.4, raiseL: 2.4, spreadR: -0.15, spreadL: -0.15, lean: 0, legR: 0.3, legL: -0.3 }], [104, { raiseR: 1.6, raiseL: 1.6, spreadR: 1.3, spreadL: 1.3, lean: 0.1, legR: 0.4, legL: -0.4 }], [128, REST]]);
        team.forEach(([kind, p, y], i) => { const q = i ? { raiseR: 1.2 * (1 - 0) * bump(t, 6, 14, 40, 50) + 0.1, raiseL: 1.3 * bump(t, 6, 14, 40, 50) + 0.1, lean: 0.3 * bump(t, 6, 14, 40, 50) } : pose(t); K.figure(c, kind, p, y, q); if (i) plain(c, kind, p, y, q, L); else own(c, 'hero', p, y, pose(t + LEAD), L); });
        const R = 3.0, shots = [[46, 0.6, 0.6], [53, 2.4, 0.5], [60, 0.1, 0.75], [68, 2.9, 0.9], [76, -2.6, 0.55], [84, -0.3, 0.85]];
        if (c.soft() && k > 0) for (const s of [0, 1]) crescent(c, [0, 0.04, 0], UP, 3.3, s * Math.PI, 2.2, 0.4, 0.8 * bump(t, 6, 12, 26, 38));
        // each hand is bent over the team from its own side: up from the wrist, over the top, fingers down between the other's
        const handMap = side => { const shutA = smooth(0, 1, k), th = (1 - shutA) * 1.75; return (u, v) => { const z = u * 5.6 + side * 0.17, ph = (v + 0.22) / 1.32 * 1.95, q = Math.sqrt(Math.max(0.06, 1 - (z / (R * 1.3)) ** 2)), x0 = R - R * Math.cos(ph) * mixN(1, q, 0.7), y0 = R * Math.sin(ph) * mixN(1, q, 0.7), x = x0 * Math.cos(th) - y0 * Math.sin(th) * -1 * -1, y = x0 * Math.sin(th) * -1 + y0 * Math.cos(th); return [-side * (R - x), Math.max(0.03, y), z]; }; };
        const near = eye[0] > 0 ? [1, -1] : [-1, 1];
        for (const side of near) if (k > 0 && c.soft()) { const m = handMap(side), B = onto((u, v) => m(u / 5.6, v / 5.6), handBones(0.5, 1.15, side, 0.25 * 5.6, 5.6 * 0.9, 0.12, [0.12, 0.7])); dark(c, B, { a: smooth(0, 0.15, k), melt: 0.8, most: 400 }); }
        shots.forEach(([h, a, e], i) => { const n = norm([Math.cos(a) * Math.cos(e), Math.sin(e), Math.sin(a) * Math.cos(e)]), at = mul(n, 3.1), from = add(mul(n, 13), [0, 1.0, 0]), b = t - h; if (b > -9 && b < 0) K.arrow(c, lerp(at, from, -b / 9), norm(sub(at, from))); else if (b >= 0 && t < 100) K.arrow(c, add(at, mul(n, 0.1)), mul(n, -1)); else if (t >= 100 && t < 122) K.arrow(c, add(at, mul(n, 0.75 * (t - 100))), n); if (b >= 0 && b < 9) crescent(c, add(at, mul(n, 0.12)), n, 0.4 + 0.1 * b, a + b * 0.1, 3.6, 0.18, 1 - b / 9); });
        return;
      }
      if (v === 'support') {
        const k = bump(t, 16, 50, 122, 142), H = [-0.4, 0, 0.6], L = SUN(-2.4, 0.6), R = 27, eye = c.camera();
        // the dark, pulled over from the far side like a blanket
        if (c.soft() && k > 0) { const A = 24, E = 14, top = Math.PI * 1.0 * smooth(16, 50, t), gone = smooth(122, 142, t), P = (i, j) => { const a = i / A * Math.PI, b = j / E * top; return [eye[0] * 0 + R * Math.cos(a), R * Math.sin(a) * Math.sin(b), -R * Math.sin(a) * Math.cos(b)]; }; for (let j = 0; j < E; j++) for (let i = 0; i < A; i++) { const col = j === E - 1 && top < 3.1 ? mixc(DEEP, MOON, 0.5) : mixc(INK, DEEP, 0.75), al = (day ? 0.94 : 0.8) * (1 - gone); c.quad(P(i, j), P(i, j + 1), P(i + 1, j + 1), P(i + 1, j), col, al, al, al, al); }
          for (let i = 0; i < 90; i++) { const a = 0.15 + 2.85 * hash(5, i), b = 0.05 + 2.2 * hash(6, i), s = 0.05 + 0.08 * hash(7, i) * (0.7 + 0.3 * Math.sin(t * 0.2 + i)), q = mul([Math.cos(a), Math.sin(a) * Math.sin(b), -Math.sin(a) * Math.cos(b)], 25), al = smooth(b, b + 0.25, top) * (1 - gone); if (al > 0) c.quad(add(q, [-s, 0, 0]), add(q, [0, s, 0]), add(q, [s, 0, 0]), add(q, [0, -s, 0]), MOON, al, al, al, al); } }
        if (k > 0.3) crescent(c, [5.6, 7.4, -22], norm([-0.2, -0.25, 1]), 1.5, 2.4, 3.6, 0.95, smooth(40, 56, t) * (1 - smooth(120, 136, t)));
        veil(c, (day ? 0.42 : 0.12) * k, mixc(INK, DEEP, 0.4));
        const pose = u => play(u, [[0, REST], [12, { raiseR: 0.9, raiseL: 1.0, spreadR: 0.3, spreadL: 0.3, lean: -0.1, legR: 0.4, legL: -0.4, headPitch: 0.4 }], [20, { raiseR: 2.8, raiseL: 2.8, spreadR: 0.3, spreadL: 0.3, lean: -0.15, legR: 0.4, legL: -0.4, headPitch: 0.5 }], [46, { raiseR: 1.0, raiseL: 1.0, spreadR: 0.4, spreadL: 0.4, lean: 0.4, legR: 0.6, legL: -0.5, headPitch: -0.1 }], [70, REST], [140, REST]]);
        K.figure(c, 'hero', H, -Math.PI / 2 + 0.2, pose(t)); own(c, 'hero', H, -Math.PI / 2 + 0.2, pose(t + LEAD), L);
        [['ally', [-2.0, 0, 0.1], 0.3], ['villager', [1.2, 0, 0.7], 2.7]].forEach(([kind, p, y], i) => { const sit = 1 - smooth(82 + 5 * i, 96 + 5 * i, t), st = bump(t, 94 + 5 * i, 102 + 5 * i, 110 + 5 * i, 120 + 5 * i), q = { raiseR: 0.4 * sit + 2.8 * st, raiseL: 0.3 * sit + 2.8 * st, spreadR: 0.35 * st, spreadL: 0.35 * st, legR: 1.45 * sit, legL: 1.35 * sit, lean: 0.35 * sit - 0.1 * st, headPitch: -0.6 * sit * (1 - 0.3 * Math.sin(t * 0.1)) + 0.25 * st }; K.figure(c, kind, add(p, [0, -0.6 * sit, 0]), y, q); plain(c, kind, p, y, q, L); if (t > 82 + 5 * i && t < 96 + 5 * i) crescent(c, add(p, [0, 0.05, 0]), UP, 0.6 + 0.05 * (t - 82 - 5 * i), 1, 4.8, 0.16, bump(t, 82 + 5 * i, 86 + 5 * i, 88 + 5 * i, 96 + 5 * i)); });
        [[-3.6, 0, -3.4], [-1.0, 0, -4.4], [1.9, 0, -3.8], [4.0, 0, -2.6]].forEach((z, i) => { const s = smooth(56 + 3 * i, 72 + 3 * i, t) * (1 - smooth(140, 150, t)), q = { raiseR: 1.42 - 1.3 * s, raiseL: 1.36 - 1.25 * s, headPitch: -0.75 * s - 0.08 * Math.sin(t * 0.12 + i) * s, lean: 0.18 * s, roll: 0.1 * Math.sin(t * 0.07 + i * 2) * s, legR: 0.35 * Math.sin(t * 0.4 + i) * (1 - s), legL: -0.35 * Math.sin(t * 0.4 + i) * (1 - s) }; body(c, 'zombie', add(z, [0.0, 0, 0.9 * smooth(0, 60, t)]), yawTo(z, H), q); plain(c, 'zombie', add(z, [0, 0, 0.9 * smooth(0, 60, t)]), yawTo(z, H), q, L); });
        return;
      }
      const L = PM(), black = bump(t, 14, 19, 56, 62), foes = [[0.4, 0, -1.4], [1.9, 0, 0.2], [0.2, 0, 1.4], [-1.3, 0, -0.1]], H0 = [-4.2, 0, 0.3], walk = Math.max(0, t - 56), H = t < 40 ? H0 : [3.1 + 0.045 * walk, 0, 0.9 + 0.012 * walk], ord = [3, 0, 2, 1, 0, 1, 3, 2];
      foes.forEach((z, i) => { const f = yawTo(z, H0) + (t > 40 ? 0.35 * Math.sin(i * 5) : 0), sh = 92 + 3 * i, bd = 104 + 3 * i, fk = smooth(sh, sh + 9, t), bk = smooth(bd, bd + 11, t), way = 1.5, g = { raiseR: 0.9, raiseL: 0.5 }; body(c, 'zombie', add(z, [0, 0.12 * bk, 0]), f, Object.assign({}, g, { tumble: way * bk, headPitch: bump(t, sh + 2, sh + 6, bd, bd + 4) * -0.5 })); if (black < 0.98) { if (bk > 0.9) plain(c, 'zombie', z, f, Object.assign({}, g, { tumble: way }), L, {}); else { const S = outline('zombie', z, f, Object.assign({}, g, { tumble: way * fk }), L); if (c.soft()) { const R1 = rows(S.polys, 0.08); if (fk > 0) ink(c, R1, S.map, { rim: 0.8 * bump(fk, 0, 0.1, 0.8, 1), soft: fallen(0.025, 0.06, 0.22), fine: 0.018 }); else film(c, R1, S.map, { soft: fallen(0.03, 0.075, 0.24), dark: 0.52, rim: 0, ink: PLAIN, blue: 0.5, fine: 0.02 }); } } } });
      if (black > 0) veil(c, 0.985 * black, INK);
      if (black < 1) { const w = t > 56 ? { raiseR: 0.4 * Math.sin(t * 0.35), raiseL: -0.4 * Math.sin(t * 0.35), legR: -0.45 * Math.sin(t * 0.35), legL: 0.45 * Math.sin(t * 0.35), lean: 0.03 } : play(t, [[0, REST], [10, LOW], [18, REACH]]); K.figure(c, 'hero', H, t > 56 ? 0.25 : 0, w); if (black < 0.9) own(c, 'hero', H, t > 56 ? 0.25 : 0, w, L, { a: 1 - black }); }
      ord.forEach((i, n) => { const h = 22 + n * 4, z = foes[i], a = hash(9, n) * 3; if (t > h - 1 && t < h + 7) { const b = t - h + 1; crescent(c, add(z, [0, 1.15, 0]), norm([Math.sin(a), 0.5 * Math.cos(a * 2), Math.cos(a)]), 0.95 + 0.06 * b, mixN(-1.4, 1.6, easeOut(b / 6)) + a, 2.3, 0.42, bump(t, h - 1, h + 1, h + 2, h + 7)); } });
    },
  });

  // ---------------------------------------------------------------- how they find you
  scene({
    id: 'found', name: 'Count the shadows', kind: 'How the people you hunt can find you', length: 124, night: false,
    cam: { target: [0.2, 0.7, 0.2], yaw: -Math.PI / 2 + 0.35, pitch: 0.55, dist: 8 },
    camFor(o) { return o.v === 'pass' ? { target: [0, 0.5, 0.2], yaw: -Math.PI / 2 + 0.2, pitch: 0.7, dist: 7.6 } : o.v === 'shade' ? { target: [0.4, 0.6, 0.3], yaw: -Math.PI / 2 + 0.3, pitch: 0.62, dist: 8.6 } : o.v === 'cat' ? { target: [0.1, 0.25, 0.5], yaw: -Math.PI / 2 + 0.3, pitch: 0.58, dist: 5.2 } : { target: [0.1, 0.6, 0.2], yaw: -Math.PI / 2 + 0.35, pitch: 0.55, dist: 7.6 }; },
    options: [{ key: 'v', label: 'Where you are', start: 0, values: [['open', 'In the open'], ['shade', 'In the shade'], ['pass', 'In their shadow'], ['light', 'Near a torch'], ['cat', 'Near a cat']] }],
    about: 'On lit ground anyone can see you: you are a shadow with nobody standing in it. Hit it, and they\'ve hit you, half as hard again.',
    abouts: { shade: 'In shade nobody can, while you keep still. Move, and a thin pale edge shows, and it shows more the faster you go. So you move while they look away, and stop when they don\'t.', pass: 'Somebody with one shadow too many has you in it. Ten seconds at most, and if they look down and count, they have you.', light: 'Light throws you out. A torch in the hand, a lamp set down beside you, a flash: any of them, close to, and you\'re standing there blinking.', cat: 'Cats always know. So do wolves and foxes. They stop, and turn, and stare at a bit of ground with nothing on it.' },
    aboutFor(o) { return this.abouts[o.v] || this.about; },
    beats: [[0, 'Out in the sun'], [16, 'A shadow, all by itself'], [34, 'They\'ve seen it'], [46, 'Struck'], [50, 'And it\'s you']],
    beatsBy: { shade: [[0, 'Under a tree'], [8, 'Moving: a pale edge'], [36, 'They look round. You stop'], [44, 'Nothing there'], [72, 'They walk on'], [84, 'So do you']], pass: [[0, 'Somebody out for a walk'], [26, 'One, two'], [46, 'They look down, and count'], [62, 'A boot'], [66, 'And out you come']], light: [[0, 'Dark, and quite safe'], [22, 'A torch, coming this way'], [54, 'Too close'], [58, 'Hello']], cat: [[0, 'A cat, washing'], [24, 'You go by'], [32, 'It stops'], [40, 'And stares, wherever you go'], [84, 'It\'s still staring']] },
    beatsFor(o) { return this.beatsBy[o.v] || this.beats; },
    build: ['What shows is worked out from the same question as everything else: is this ground lit, and how fast are you moving', 'Players see it, not only mobs: the edge is drawn for everyone', 'Nothing in the power can hide the second shadow'],
    tree: treeBoxes(0.6, -1.6, 3.1, 1.75),
    stage(c, o) { if (o.v === 'shade') { build(c, this.tree); shades(c, this.tree, SUN(-1.9, 0.82), 0.62); } },
    draw(c, t) {
      const v = this.opt.v, day = c.daylight > 0.7, L = PM(), walkp = (u, s = 0.5) => ({ raiseR: 0.4 * Math.sin(u * s), raiseL: -0.4 * Math.sin(u * s), legR: -0.5 * Math.sin(u * s), legL: 0.5 * Math.sin(u * s) });
      const out = (at, yaw, t0, dir) => { if (t < t0) return; const e = t - t0, k = easeOut(clamp(e / 14, 0, 1)), p = add(at, mul(dir, 1.3 * k)), y = 0.6 * Math.sin(Math.PI * clamp(e / 12, 0, 1)); const q = play(t, [[t0, { raiseR: 2.2, raiseL: 2.0, spreadR: 0.6, spreadL: 0.6, lean: -0.4, legR: 0.8, legL: -0.4, headPitch: 0.3 }], [t0 + 14, { raiseR: 1.9, raiseL: 1.7, spreadR: 0.1, spreadL: 0.1, lean: 0.15, legR: 0.3, legL: -0.4, headPitch: 0.1 }], [t0 + 40, LOW]]); q.hurt = bump(t, t0, t0 + 1, t0 + 5, t0 + 10); K.figure(c, 'hero', add(p, [0, y - 1.2 * (1 - smooth(t0, t0 + 3, t)), 0]), yaw, q); own(c, 'hero', p, yaw, q, L); hole(c, at, yaw, LOW, bump(t, t0 - 1, t0 + 1, t0 + 5, t0 + 12)); };
      if (v === 'shade') {
        const LL = SUN(-1.9, 0.82), S = [0.95, 0, 0.75], still = bump(t, 36, 42, 74, 84), px = u => -1.0 + 1.5 * smooth(4, 38, u) + 1.5 * smooth(82, 116, u), P = [px(t), 0, 0.75 + 0.35 * Math.sin(px(t) * 1.4)], sp = 1 - still;
        loner(c, P, [1, 0, 0.1], t, { lit: 0, speed: sp, k: 0.8, rim: 0.85 * sp, a: 0.25 + 0.75 * sp, pose: { raiseR: 2.7 + 0.35 * Math.sin(px(t) * 5), raiseL: 2.7 - 0.35 * Math.sin(px(t) * 5), spreadR: 0.35, spreadL: 0.35, legR: 0, legL: 0 } }); void S;
        const G = [mixN(-3.4, -1.9, smooth(0, 30, t)) - 2.6 * smooth(74, 122, t), 0, 2.7], face = u => mixN(-0.1, -0.65, smooth(32, 38, u)) + 3.6 * smooth(66, 76, u), gm = Math.max(1 - smooth(28, 32, t), smooth(72, 78, t)), gp = mixPose({ raiseR: 1.5 * bump(t, 40, 46, 60, 66), raiseL: 0, headPitch: -0.25 * bump(t, 36, 42, 60, 66), lean: 0.12 * bump(t, 36, 42, 60, 66) }, walkp(t), gm);
        K.figure(c, 'ally', G, face(t), gp); plain(c, 'ally', G, face(t), gp, LL);
        return;
      }
      if (v === 'pass') {
        const gx = -3.4 + 3.4 * smooth(0, 44, t), G = [gx, 0, 0], w = 1 - smooth(40, 46, t), look = smooth(44, 50, t) * (1 - smooth(64, 72, t)), stamp = bump(t, 54, 59, 62, 68), q = Object.assign(mixPose({ headPitch: -0.75 * look, lean: 0.12 * look, legR: 1.2 * bump(t, 53, 58, 61, 63) }, walkp(t), w)), ex = 63, yaw = 0.0 + 0.9 * smooth(46, 53, t);
        K.figure(c, 'ally', G, yaw, q); plain(c, 'ally', G, yaw, q, SUN(Math.PI - 0.95, 0.5));
        if (t < ex + 2) { const S = outline('hero', G, 0.7, Object.assign({}, walkp(t + 3), { raiseR: 2.2 - 1.6 * smooth(44, 50, t), spreadR: 0.5 }), SUN(Math.PI - 0.95 + 0.95 + 0.08 * Math.sin(t * 0.12), 0.5)); ink(c, rows(S.polys, 0.07), S.map, { rim: 0.3 + 0.35 * look, soft: fallen(0.02, 0.06, 0.2), a: 1 - smooth(ex - 1, ex + 2, t), deep: (u, v) => 0.1 + 0.35 * smooth(0.6, 3, v), fine: 0.016 }); }
        const e = [1.5, 0, 0.1]; answer(c, [1.2, 0.2, 0.1], [0.4, 0.8, 0], ex, t, 1.1, 5); out(e, Math.PI, ex, norm([1, 0, 0.3]));
        return;
      }
      if (v === 'light') {
        const g = smooth(8, 56, t), T = lerp([5.2, 0, -0.6], [1.75, 0, 0.1], g), back = 0.35 * bump(t, 58, 62, 80, 96), G = add(T, [back, 0, 0]), w = 1 - smooth(52, 58, t), q = Object.assign({}, walkp(t), { raiseR: 1.35 }); if (w < 1) Object.assign(q, { legR: q.legR * w + 0.3 * (1 - w), legL: q.legL * w - 0.3 * (1 - w), raiseL: 0.2, lean: -0.15 * bump(t, 58, 61, 72, 84) });
        const h = K.hand(G, Math.PI, q, 1), f = [h[0], 0, h[2]], P = [-0.75, 0, 0.35], near = smooth(2.9, 1.6, dist(f, P)), kick = 57;
        pool(c, [f[0], 1.6, f[2]], 3.1, 1); if (day && c.soft()) for (let i = 0; i < 40; i++) { const a = i / 40 * TAU, b = (i + 1) / 40 * TAU, m = (x, r) => [f[0] + r * Math.cos(x), 0.012, f[2] + r * Math.sin(x)]; c.quad(f, m(a, 2.4), m(b, 2.4), f, [1, 0.86, 0.5], 0.4, 0, 0, 0.4); }
        K.figure(c, 'ally', G, Math.PI, q); plain(c, 'ally', G, Math.PI, q, day ? L : LAMP(h[0], 2.6, h[2] + 0.01), { a: 0.8 }); if (c.solid()) { c.box(add(h, [0, 0.12, 0]), 0.05, 0.2, 0.05, 0, 0, 0, WOOD, 1); c.box(add(h, [0, 0.37, 0]), 0.08, 0.08, 0.08, 0, 0, 0, [2.6, 1.9, 0.9], 1); } if (c.glow()) c.glowAt(add(h, [0, 0.4, 0]), 0.7, FLAME, 0.7);
        if (t < kick) loner(c, P, [1, 0, -0.1], t, { lit: day ? 1 : 0.1 + near, speed: 0.15, rim: day ? 0.9 : 0.12 + 0.88 * near, a: 1, k: 1, pose: { raiseR: 0.9 + 1.2 * near, raiseL: 0.9 + 1.2 * near, spreadR: 0.4, spreadL: 0.4, legR: 0.15, legL: -0.15 } });
        if (t >= kick) { const e = t - kick, k = easeOut(clamp(e / 12, 0, 1)), p = add(P, [-0.6 * k, 0, 0]), q2 = play(t, [[kick, { raiseR: 2.3, raiseL: 2.1, spreadR: 0.5, spreadL: 0.5, lean: -0.35, legR: 0.5, legL: -0.5 }], [kick + 10, { raiseR: 2.15, raiseL: 1.5, spreadR: -0.35, spreadL: 0, lean: -0.15, legR: 0.3, legL: -0.4, headPitch: -0.1 }], [kick + 50, { raiseR: 2.15, raiseL: 0.3, spreadR: -0.35, spreadL: 0.2, lean: -0.05, legR: 0.2, legL: -0.2, headPitch: 0 }]]); K.figure(c, 'hero', add(p, [0, 0.35 * Math.sin(Math.PI * clamp(e / 10, 0, 1)) - 1.1 * (1 - smooth(kick, kick + 3, t)), 0]), 0, q2); own(c, 'hero', p, 0, q2, day ? L : SUN(yawTo(p, h), 0.55)); ripple(c, P, 0, kick, t); }
        return;
      }
      if (v === 'cat') {
        const C = [0.4, 0, -0.5], P = [-3.4 + 6.6 * smooth(14, 96, t), 0, 1.35 + 0.2 * Math.sin(t * 0.07)], st = smooth(28, 34, t), f = mixN(-0.6, yawTo(C, P), smooth(28, 36, t));
        body(c, 'cat', C, f, { stare: st }); plain(c, 'cat', C, f, { stare: st }, L);
        const lit = day ? 1 : 0.15; loner(c, P, [1, 0, 0.05], t, { lit, speed: 1, k: 0.95, rim: day ? 0.95 : 0.4 });
        if (t > 30 && t < 40) crescent(c, add(C, [0.1, 0.85, 0]), [0, 0, 1], 0.2 + 0.02 * (t - 30), Math.PI / 2, 1.8, 0.08, bump(t, 30, 32, 35, 40));
        return;
      }
      const px = u => -3.2 + 3.0 * smooth(6, 40, u), P = [px(t), 0, 0.2], G = [2.9 - 1.6 * smooth(34, 44, t), 0, 0.2], hit = 47, see = smooth(26, 32, t), q = play(t, [[0, { raiseR: 0.1, raiseL: 0.1, headPitch: 0 }], [34, { raiseR: 0.3, raiseL: 0.2, headPitch: -0.3 }], [42, { raiseR: 2.8, raiseL: 0.4, lean: -0.1, legR: 0.5, legL: -0.4, headPitch: -0.4 }], [47, { raiseR: 0.6, raiseL: -0.3, lean: 0.95, legR: 0.9, legL: -0.5, headPitch: -0.3 }], [58, { raiseR: 0.6, raiseL: -0.3, lean: 0.95, legR: 0.9, legL: -0.5, headPitch: -0.3 }], [76, { raiseR: 0.4, raiseL: 0.2, lean: 0.1 }]]), y = mixN(-1.2, -Math.PI, see);
      K.figure(c, 'ally', G, y, q); plain(c, 'ally', G, y, q, L);
      if (c.solid()) { const h = K.hand(G, y, q, 1), f = fwd(y), a = (q.raiseR || 0) - (q.lean || 0), d = norm(add(mul(f, Math.sin(a + 1.2)), [0, -Math.cos(a + 1.2), 0])); c.box(add(h, mul(d, 0.45)), 0.45, 0.05, 0.03, y, Math.asin(clamp(d[1], -1, 1)), 0, K.IRON, 1); }
      if (t < hit) loner(c, P, [1, 0, 0], t, { a: smooth(0, 6, t), speed: 1.2, k: 1.05 });
      answer(c, [0.15, 0.25, 0.2], [-0.5, 0.8, 0], hit, t, 1.2, 6); out([0, 0, 0.2], 0, hit, norm([-1, 0, 0.1]));
    },
  });

  // ---------------------------------------------------------------- hidden techniques
  scene({
    id: 'hidden', name: 'Hidden techniques', kind: 'Three of the seven', length: 128, night: true,
    cam: { target: [0, 1, 0], yaw: -Math.PI / 2, pitch: 0.4, dist: 9 },
    camFor(o) { return o.v === 'puppet' ? { target: [0.2, 1.7, -1.4], yaw: -Math.PI / 2 + 0.12, pitch: 0.36, dist: 10 } : o.v === 'fuse' ? { target: [0.6, 0.9, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.45, dist: 7 } : { target: [0.3, 0.8, 0.1], yaw: -Math.PI / 2 + 0.3, pitch: 0.55, dist: 6.6 }; },
    options: [{ key: 'v', label: 'Technique', start: 0, values: [['puppet', 'Puppet Show'], ['fuse', 'Dead Fuse'], ['tag', 'Shadow Tag']] }],
    about: 'Puppet Show. Make a Hand Shadow between a fire and a wall with people watching, and it\'s as big as the wall. Villagers gather round and clap. Monsters take one look and run.',
    aboutFor(o) { return o.v === 'fuse' ? 'Dead Fuse. A fuse is a light too. Put your hand over a creeper that has just started to hiss, and it goes out, and the creeper stands there looking embarrassed.' : o.v === 'tag' ? 'Shadow Tag. Stand on a foe\'s shadow and stay there, and it can\'t get away from you. It runs as hard as it can, on the spot, until you step off.' : this.about; },
    beats: [[0, 'A fire, a wall and an audience'], [16, 'Hands to your head'], [24, 'As big as the wall'], [44, 'It looks round at them'], [62, 'They love it']],
    beatsFor(o) { return o.v === 'fuse' ? [[0, 'Hissing'], [22, 'It swells'], [30, 'A hand comes down over it'], [40, 'Out'], [56, 'Oh.']] : o.v === 'tag' ? [[0, 'It\'s leaving'], [18, 'You step on its shadow'], [22, 'It isn\'t leaving'], [84, 'You step off'], [88, 'Off it goes']] : this.beats; },
    build: ['Each is found by doing it, and stays yours for good', 'Puppet Show is a gathering for villagers and a scare for monsters, and it works with every shape', 'The fuse is set back to its start on the server, as flint would light it'],
    W: WALL(-5, 6, 5, -3.6),
    stage(c, o) { if (o.v === 'puppet') build(c, this.W); },
    draw(c, t) {
      const v = this.opt.v, day = c.daylight > 0.7;
      if (v === 'fuse') {
        const Z = [2.0, 0, 0], H = [-2.4, 0, 0.2], L = day ? PM() : SUN(Math.PI - 0.5, 0.6), out = smooth(38, 41, t), sw = smooth(4, 36, t) * (1 - smooth(40, 46, t)), fl = (1 - out) * sw * (0.5 + 0.5 * Math.sin(t * (0.5 + 0.5 * sw)));
        const nod = bump(t, 54, 60, 84, 92); body(c, 'creeper', Z, Math.PI + 0.5 * nod * Math.sin(t * 0.13), { swell: sw, flash: fl });
        plain(c, 'creeper', Z, Math.PI, { swell: sw }, L);
        if (c.glow() && !out) c.glowAt([Z[0], 1.0, 0], 1.1, FLAME, 0.35 * fl);
        const pose = u => play(u, [[0, LOW], [10, REACH], [28, Object.assign({}, REACH, { raiseR: 1.9 })], [39, { raiseR: 1.1, raiseL: -0.3, spreadR: 0, spreadL: 0.4, lean: 0.5, legR: 0.6, legL: -0.6, headPitch: -0.2 }], [60, { raiseR: 1.1, raiseL: -0.3, spreadR: 0, spreadL: 0.4, lean: 0.5, legR: 0.6, legL: -0.6, headPitch: -0.2 }], [78, REST]]);
        shade(c, H, 0, t, pose, L); reach(c, H, [2.4, 0, 0.55], smooth(6, 20, t) * (1 - smooth(68, 82, t)), { bow: 0.5 });
        riser(c, [2.75, 0, 0.1], [-1, 0, 0], bump(t, 18, 28, 54, 68), 0.3 + 0.7 * bump(t, 32, 39, 50, 60), 1.5, { wrist: 0.85, open: 0.75 });
        if (t > 38 && t < 48) crescent(c, [2.0, 1.75, 0], UP, 0.5 + 0.06 * (t - 38), 0, 5, 0.12, 1 - (t - 38) / 10);
        return;
      }
      if (v === 'tag') {
        const L = SUN(-0.35, 0.42), Z0 = [0.4, 0, 0], on1 = bump(t, 17, 20, 84, 87), run = u => Math.sin(u * 0.95), zx = u => 0.4 - 0.05 * (20 - Math.min(20, u)) * -1 * 0 + (u < 20 ? -0.9 + 0.045 * u : 0) + (u > 86 ? 0.16 * (u - 86) : 0), Z = [zx(t) + 0.07 * Math.sin(t * 0.9) * on1, 0, 0], al = falls(L, Z0)[0], spot = add(Z0, mul(al, 1.9));
        const g = { raiseR: 0.9 * run(t), raiseL: -0.9 * run(t), legR: -run(t), legL: run(t), lean: 0.2 + 0.4 * on1, headPitch: -0.1 };
        body(c, 'zombie', Z, 0, g); plain(c, 'zombie', Z, 0, g, L, { hot: on1 });
        const step = smooth(10, 17, t), H = lerp(add(spot, [-1.5, 0, 0.8]), spot, step), off = smooth(84, 92, t), HH = add(H, [0, 0, 0.8 * off]);
        const pose = u => play(u, [[0, LOW], [12, { raiseR: 0.5, raiseL: 0.5, spreadR: 0.6, spreadL: 0.6, lean: 0, legR: 1.0, legL: -0.1, headPitch: -0.3 }], [18, { raiseR: 0.2, raiseL: 0.2, spreadR: 0.3, spreadL: 0.3, lean: 0.05, legR: 0.12, legL: -0.12, headPitch: -0.1 }], [30, { raiseR: 1.1, raiseL: 1.05, spreadR: -0.75, spreadL: -0.7, lean: -0.08, legR: 0.12, legL: -0.12, headPitch: 0.1 }], [80, { raiseR: 1.1, raiseL: 1.05, spreadR: -0.75, spreadL: -0.7, lean: -0.08, legR: 0.12, legL: -0.12, headPitch: 0.1 }], [90, REST]]);
        shade(c, HH, 0.1, t, pose, L); if (t > 17 && t < 28) crescent(c, add(spot, [0, 0.05, 0]), UP, 0.5 + 0.09 * (t - 17), 0.4, 4.8, 0.18, 1 - (t - 17) / 11);
        return;
      }
      const F = [0.4, 0, 1.5], H = [0.4, 0, -0.35], wz = -3.09, LL = LAMP(0.4, 0.9, 1.5), k = smooth(18, 30, t) * (1 - smooth(108, 120, t)), nod = 0.28 * Math.sin(t * 0.09) * smooth(36, 44, t);
      pool(c, F, 8, 1); campfire(c, F, t, 1);
      // firelight on the wall
      if (!day && c.soft()) for (let j = 0; j < 6; j++) for (let i = 0; i < 44; i++) { const f = x => (1 - x) ** 1.2 * 0.62 * (1 + 0.05 * Math.sin(t * 0.5)), p = (x, m) => { const a = m / 44 * TAU; return [0.4 + 6 * x * Math.cos(a), clamp(1.9 + 4.6 * x * Math.sin(a), 0, 5), wz]; }, a = j / 6, b = (j + 1) / 6; if (Math.abs(0.4 + 6 * b * Math.cos(i / 44 * TAU)) > 5.4 && a > 0.8) continue; c.quad(p(a, i), p(b, i), p(b, i + 1), p(a, i + 1), [0.86, 0.66, 0.34], f(a), f(b), f(b), f(a)); }
      const S = SHAPES.stag(1.2 + 0.0 * t, nod), z = 1.32; if (c.soft() && k > 0) { const m = (u, v) => [0.55 + u * z * mixN(0.5, 1, k), clamp(v * z * k, 0.02, 4.98), wz + 0.02]; ink(c, rows(S.polys, 0.045, 100), m, { a: k, rim: 0.4, w: 0.04, soft: 0.05, du: 0.2, dv: -0.8, deep: 0.08, fine: 0.014 }); fill(c, rows(S.eye, 0.02), (u, v) => add(m(u, v), [0, 0, 0.01]), MOON, k); }
      if (k < 1 && c.soft()) ink(c, rows(man(REST, Math.PI / 2), 0.06), (u, v) => [0.4 + u * 1.9, clamp(v * 1.7, 0.02, 4.98), wz + 0.02], { a: 1 - k, rim: 0.3, soft: 0.09, deep: 0.08, fine: 0.016 });
      const pose = u => play(u, [[0, REST], [16, { raiseR: 2.9, raiseL: 2.9, spreadR: -0.3, spreadL: -0.3, lean: 0.05, headPitch: 0.1, legR: 0.1, legL: -0.1 }], [104, { raiseR: 2.9, raiseL: 2.9, spreadR: -0.3, spreadL: -0.3, lean: 0.05, headPitch: 0.1, legR: 0.1, legL: -0.1 }], [118, REST]]);
      K.figure(c, 'hero', H, -0.1, Object.assign(pose(t), { roll: 0.12 * Math.sin(t * 0.09) * smooth(36, 44, t) }));
      [[-2.6, 0, 0.2, 'villager'], [-3.3, 0, 1.5, 'ally'], [3.3, 0, 0.1, 'villager'], [3.9, 0, 1.4, 'villager'], [-1.9, 0, 1.9, 'villager']].forEach(([x, , zz, kind], i) => { const p = [x, 0, zz], cl = smooth(56 + 3 * i, 62 + 3 * i, t) * (1 - smooth(116, 124, t)), b = Math.abs(Math.sin(t * 0.55 + i)), y = yawTo(p, [0.6, 0, -3.6]), q = { raiseR: 0.1 + 1.3 * cl, raiseL: 0.1 + 1.3 * cl, spreadR: -0.45 * cl * b + 0.05, spreadL: -0.45 * cl * b + 0.05, headPitch: 0.35 * smooth(20, 30, t) }; K.figure(c, kind, add(p, [0, 0.1 * cl * b, 0]), y, q); plain(c, kind, p, y, q, day ? SUN(1.2, 0.8) : LAMP(0.4, 2.4, 1.5), { a: 0.8 }); });
      if (day) own(c, 'hero', H, -0.1, pose(t), SUN(1.2, 0.8)); void LL;
    },
  });

  // the helpers reactions.js draws this power with
  (K.parts = K.parts || {}).shade = { INK, DEEP, MOON, SUN, LAMP, cast, rows, fill, ink, hull, boxesOf, outline, plain, own, shades, pool, riser, reach, crescent, answer, play, foe, shade, hole, ripple, sinking, loner, stood, hinge, upright, REST, LOW, REACH, SNAP, ZOM, LEAD, tree, treeBoxes, torch, campfire, mixPose, corners, falls };
  window.SKETCHES = { power: 'Shade', scenes, fit: 1.6 };
}
