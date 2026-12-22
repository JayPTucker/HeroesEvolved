// Entropy's effect sketches (docs/entropy.md). Everything Entropy draws follows five rules, so it reads as one power:
//  1. Green is going, brown is gone old, grey is done. Verdigris is only ever the creeping edge; rust brown is only ever
//     what the edge has been over; ash grey is only ever what has given way, and what is on your own hands.
//  2. The thing itself changes. Nothing is laid over it: its own skin crusts, lifts in flakes, sags and drops. No clouds, no
//     tendrils, no beams, and nothing shines but the edge, faintly, in the dark, as rotting wood does.
//  3. It starts at a handprint. Every edge has one at its middle, and it is always where a hand was.
//  4. It sags before it falls. Cracks run through it, it droops, and then it lets go from the struck place outward.
//  5. What falls is matter: flakes and grit that land, lie there and settle. Ash is not smoke.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX, IRON } = K;

  // ---------------------------------------------------------------- palette (one per power)
  // going (verdigris, chalky, never bright teal), gone old (rust brown, never orange), done (warm ash grey, never white).
  // Never the three side by side in equal bands with the grey pale: green, white and orange is a flag.
  const VERD_L = rgb(0xb9e6cd), VERD = rgb(0x74c2a2), VERD_D = rgb(0x2f6d5b);
  const RUST_L = rgb(0xa06a45), RUST = rgb(0x74462c), RUST_D = rgb(0x3d2719);
  const ASH_L = rgb(0xada79d), ASH = rgb(0x7f7971), ASH_D = rgb(0x494541);
  const LEAF = rgb(0x755435), LEAF_D = rgb(0x3b2a1b), EARTH = rgb(0x5d432c), EARTH_D = rgb(0x2a1d13), GOLD = rgb(0xe8b93c), COPPER = rgb(0xc4714c);
  const WOOD = rgb(0x9d7a4a), WOOD_D = rgb(0x6d5130), STONE = rgb(0x85858a), DIRT = rgb(0x73532f), GRASS = [0.36, 0.6, 0.24], BONE = rgb(0xcfcfc6);
  const PEOPLE = {
    hero: { skin: rgb(0xc89a78), hair: rgb(0x2c1d14), shirt: rgb(0x3b4a5e), sleeve: rgb(0x3b4a5e), legs: rgb(0x2a313d), shoe: rgb(0x1b1e24), trim: rgb(0x6b5844) },
    friend: { skin: rgb(0xb98a66), hair: rgb(0x6b4a2a), shirt: rgb(0x8a3b2e), sleeve: rgb(0x8a3b2e), legs: rgb(0x34302b), shoe: rgb(0x1c1a18), trim: rgb(0xc9ab62) },
    other: { skin: rgb(0x8d5f43), hair: rgb(0x17120f), shirt: rgb(0x3f5f7d), sleeve: rgb(0x3f5f7d), legs: rgb(0x2c2f36), shoe: rgb(0x191a1d), trim: rgb(0x2a3f55) },
    guard: { skin: rgb(0xc39a7c), hair: rgb(0x3a2b20), shirt: rgb(0x474f5c), sleeve: rgb(0x474f5c), legs: rgb(0x31353d), shoe: rgb(0x1f2023) },
    zombie: { skin: rgb(0x5d8a48), hair: rgb(0x4a7139), shirt: rgb(0x2a9c9c), sleeve: rgb(0x2a9c9c), legs: rgb(0x3d3d8c), shoe: rgb(0x2e2e6a), eye: [0.05, 0.08, 0.05] },
    skeleton: { skin: BONE, hair: rgb(0xb5b5ad), shirt: BONE, sleeve: BONE, legs: BONE, shoe: rgb(0xb5b5ad), eye: [0.12, 0.12, 0.13], thin: true },
  };

  const mixN = (a, b, k) => a + (b - a) * k;
  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const right = yaw => [-Math.sin(yaw), 0, Math.cos(yaw)];
  const chest = (p, y = 1.1) => [p[0], p[1] + y, p[2]];
  const P3 = (x, y, z) => [x * PX, y * PX, z * PX];
  const col3 = (M, i) => [M[i], M[3 + i], M[6 + i]];
  const litK = (c, n) => c.lit(n[0], n[1], n[2], [0.5, 0.5, 0.5])[0] * 2;

  const ZERO = [0, 0, 0];
  // ---------------------------------------------------------------- noise, for ragged edges and mottled rust
  const h3 = (s, x, y, z) => hash(s + y * 131 + z * 8191, x + y * 57 + z * 911);
  const sm = f => f * f * (3 - 2 * f);
  function vn3(s, x, y, z) {
    const i = Math.floor(x), j = Math.floor(y), k = Math.floor(z), u = sm(x - i), v = sm(y - j), w = sm(z - k);
    const e = (a, b) => mixN(h3(s, i, a, b), h3(s, i + 1, a, b), u);
    return mixN(mixN(e(j, k), e(j + 1, k), v), mixN(e(j, k + 1), e(j + 1, k + 1), v), w);
  }
  /** How far the edge runs ahead or hangs back at a spot, so it is never a clean curve. */
  const ragged = r => (vn3(5, r[0] * 4.4, r[1] * 4.4, r[2] * 4.4) - 0.5) * 0.34 + (vn3(9, r[0] * 13, r[1] * 13, r[2] * 13) - 0.5) * 0.12;
  const mottle = r => vn3(21, r[0] * 7, r[1] * 7, r[2] * 7) * 0.65 + vn3(23, r[0] * 17, r[1] * 17, r[2] * 17) * 0.35;

  // ---------------------------------------------------------------- one touch
  /**
   * An edge that starts at a handprint and creeps out by itself: at (on a body: where on it, standing straight; on a wall or
   * the ground: where in the world), from tick t0, at v blocks a tick (a number, or v(t)). o: max (how far it can get before it has
   * nothing new and dies), n and u (which way the print faces and which way is up on it), far(p) (another way to measure how
   * far off a spot is), print false (none to be seen).
   */
  function touch(at, t0, v, o = {}) {
    const tab = [0], max = o.max == null ? 99 : o.max, f = typeof v === 'function' ? v : () => v;
    for (let i = 0; i < 360; i++) tab.push(Math.min(max, tab[i] + f(t0 + i + 0.5) * Math.min(1, (i + 1) / 4)));
    const T = {
      at, t0, max, n: o.n, u: o.u, print: o.print !== false && !!o.n, flip: o.flip ? -1 : 1, size: o.size || 1,
      far: o.far || (p => Math.hypot(p[0] - at[0], p[1] - at[1], p[2] - at[2])),
      R: t => { const x = t - t0; if (x <= 0) return -1; const i = Math.min(359, Math.floor(x)); return tab[i] + (tab[i + 1] - tab[i]) * Math.min(1, x - i); },
      when: d => { if (d <= 0) return t0; if (d >= tab[360]) return 1e9; let a = 0, b = 360; while (b - a > 1) { const m = (a + b) >> 1; if (tab[m] < d) a = m; else b = m; } return t0 + a + (d - tab[a]) / Math.max(1e-6, tab[b] - tab[a]); },
    };
    T.dies = max < 90 ? T.when(max - 1e-4) : 1e9;
    return T;
  }
  /** An edge going the other way, back into the hand: how far out it still is at t. */
  const drawn = (at, R, o = {}) => ({ at, t0: -1, max: 99, R, when: () => 1e9, dies: 1e9, far: o.far || (p => dist(p, at)), n: o.n, u: o.u, print: false, flip: 1, size: 1 });
  const handsFar = p => Math.min(dist(p, P3(0, 12, 6)), dist(p, P3(0, 12, -6)));
  /** The edge that comes back over the player: out from both hands from tick a, and drawn off again into them between b and e. */
  const drawnBack = (a, b, e) => ({ at: ZERO, t0: a, max: 99, dies: 1e9, print: false, when: () => 1e9, far: handsFar, R: u => 1.35 * smooth(a, a + 26, u) * (1 - smooth(b, e, u)) });
  /** How far behind the nearest edge a spot is, in blocks (below 0: it hasn't got there yet), and which edge. */
  function behind(touches, r, wob, t) {
    let b = -9, T = null;
    for (const q of touches) { const R = q.R(t); if (R < 0) continue; const x = R - q.far(r) + (R > 0 ? wob : 0); if (x > b) { b = x; T = q; } }
    return [b, T];
  }
  // the print: a palm and five fingers, in the mod's own pixels (x across, y up from the heel of the hand)
  const HAND = ['X.X.X..', 'X.X.X..', 'XXXXX.X', 'XXXXXXX', 'XXXXXX.', '.XXXX..', '.XXX...'];
  const inHand = (x, y) => { const i = Math.floor(x + 3.5), j = Math.floor(3.5 - y); return j >= 0 && j < 7 && i >= 0 && i < 7 && HAND[j][i] === 'X'; };
  /** Whether a spot is under the print itself. */
  function printed(T, r) {
    if (!T.print) return false;
    const d = sub(r, T.at), s = cross(T.u, T.n);
    return Math.abs(dot(d, T.n)) < 0.09 && inHand(dot(d, s) / PX * T.flip / T.size, dot(d, T.u) / PX / T.size);
  }

  // ---------------------------------------------------------------- how things go old
  /** The colour a spot of this stuff has once the edge is b blocks past it. q: its own noise ({ h1, h2, h3, m }). */
  function old(mat, base, q) {
    const m = q.m;
    if (mat === 'iron') return m < 0.4 ? mixc(RUST_D, RUST, m / 0.4 * 0.9) : mixc(RUST, RUST_L, (m - 0.4) * 1.5);
    if (mat === 'copper') return m < 0.45 ? mixc(VERD_D, VERD, m / 0.45) : mixc(VERD, VERD_L, (m - 0.45) * 1.1);
    if (mat === 'self') return q.h2 > 0.9 ? mixc(ASH, ASH_D, 0.65) : mixc(ASH, ASH_L, m);
    if (mat === 'stone') return q.h2 > 0.9 ? EARTH_D : mixc(mixc(base, EARTH, 0.62), rgb(0x8b7458), m * 0.7);
    if (mat === 'earth') return q.h2 > 0.88 ? EARTH_D : mixc(EARTH_D, EARTH, 0.5 + 0.6 * m);
    if (mat === 'wood') return q.h2 > 0.86 ? LEAF_D : mixc(LEAF_D, LEAF, 0.35 + 0.75 * m);
    // skin, cloth, leather and bone: brown and papery, like a leaf in winter
    const l = base[0] * 0.35 + base[1] * 0.5 + base[2] * 0.15;
    return q.h2 > 0.87 ? LEAF_D : mixc(mul(LEAF, 0.75 + 0.8 * l), mul(rgb(0x9a7448), 0.8 + 0.4 * l), m);
  }
  const EDGE = 0.12;
  const NEVER = { gold: 1, glass: 1, wax: 1 };
  /** A spot's colour, b blocks behind the edge. dead: 0 to 1, how grey the edge has gone (it ran out of anything new). */
  function tone(mat, base, b, q, dead, spent) {
    if (b < -0.05) return base;
    if (b < 0) return mixc(base, ASH_D, 0.3 * (1 + b / 0.05));
    let c;
    if (b < EDGE) { c = q.h1 < 0.18 ? VERD_D : q.h1 < 0.55 ? VERD : VERD_L; if (dead) c = mixc(c, q.h1 < 0.5 ? ASH : ASH_L, dead); }
    else if (b < EDGE + 0.14 && q.h3 > (b - EDGE) / 0.14) c = dead ? mixc(VERD_D, ASH_D, dead) : q.h1 < 0.6 ? VERD_D : VERD;
    else c = old(mat, base, q);
    return spent ? mixc(c, q.m < 0.4 ? ASH_D : q.m < 0.62 ? ASH : ASH_L, spent) : c;
  }

  // ---------------------------------------------------------------- surfaces made of pixels
  const quad3 = (c, a, b, d, e, col, k) => { const f = [Math.min(1, col[0] * k), Math.min(1, col[1] * k), Math.min(1, col[2] * k)]; c.quad(a, b, d, e, f, 1, 1, 1, 1); };
  const CELLS = new Map();
  /** The pixels of a box, once: for each face its cells, with where each is on the thing standing straight, and its noise. */
  function cellsOf(key, ctr, h, s) {
    let F = CELLS.get(key);
    if (F) return F;
    F = [];
    for (let a = 0; a < 3; a++) for (const sg of [1, -1]) {
      const u = (a + 1) % 3, v = (a + 2) % 3, nu = Math.max(1, Math.round(2 * h[u] / s)), nv = Math.max(1, Math.round(2 * h[v] / s)), cells = [];
      for (let i = 0; i < nu; i++) for (let j = 0; j < nv; j++) {
        const l = [0, 0, 0]; l[a] = sg * h[a]; l[u] = -h[u] + (i + 0.5) * 2 * h[u] / nu; l[v] = -h[v] + (j + 0.5) * 2 * h[v] / nv;
        const r = add(ctr, l), id = F.length * 4096 + i * 64 + j, sd = Math.round((ctr[0] * 7 + ctr[1] * 131 + ctr[2] * 977) * 100);
        cells.push({ i, j, r, wob: ragged(r), m: mottle(r), h1: hash(sd, id), h2: hash(sd + 1, id), h3: hash(sd + 2, id), rim: i === 0 || j === 0 || i === nu - 1 || j === nv - 1 });
      }
      F.push({ a, sg, u, v, nu, nv, cells });
    }
    CELLS.set(key, F);
    return F;
  }
  /** Where a loose flake is, e ticks after it let go of p: thrown by vel, falling, turning over, and lying where it lands. */
  function fallen(p, vel, e, q, g = 0.013, floor = 0) {
    const x = p[0] + vel[0] * e, z = p[2] + vel[2] * e, y0 = p[1] + vel[1] * e - g * e * e, y = Math.max(floor + 0.012 + 0.03 * q.h3, y0);
    const down = y > y0, stop = down ? Math.min(e, (vel[1] + Math.sqrt(vel[1] * vel[1] + 4 * g * Math.max(0, p[1] - floor))) / (2 * g)) : e;
    return { p: down ? [p[0] + vel[0] * stop, y, p[2] + vel[2] * stop] : [x, y, z], spin: down ? stop : e, down: down ? e - stop : -1 };
  }
  /** One loose flake, s across, lit; lying flat once it is down. */
  function flake(c, F, s, col, q, a = 1) {
    if (s <= 0.001) return;
    const w = F.spin * (0.2 + 0.3 * q.h1) + q.h2 * 6, M = F.down >= 0 ? rotY(q.h1 * 6) : mm(rotY(w), rotZ(w * 0.8 + q.h3 * 3));
    const X = mul(col3(M, 0), s), Z = mul(col3(M, 2), s), n = col3(M, 1);
    quad3(c, sub(sub(F.p, X), Z), add(sub(F.p, X), Z), add(add(F.p, X), Z), sub(add(F.p, X), Z), col, Math.max(litK(c, n), litK(c, mul(n, -1))) * a);
  }
  /**
   * A box drawn pixel by pixel, each as old as the edge has made it (rules 1 to 4). ctr and h: the box on the thing standing
   * straight (rest); at and M: where it is now. o: touches, mat, base, size (of a pixel), key, lag (the edge gets here that much later), rim (a
   * darker border, for plates), holes, gone ({ t, from, dir, speed, keep, sweep, at, M }: gives way at t, from that spot outward; keep: only
   * its skin comes off; at and M: where it was at that tick), age(r, q) (its own way of being old), t, floor.
   */
  function pixels(c, ctr, h, at, M, o) {
    if (c.soft()) return;
    const t = o.t, touches = o.touches || [], g = o.gone, never = NEVER[o.mat];
    const rad = len(h) + 0.3, near = !never && (o.age || o.over || touches.some(T => T.R(t) - T.far(ctr) + rad - (o.lag || 0) > -0.05));
    const start = g ? g.t : 1e9;
    if (c.glow()) { if (!near || c.daylight > 0.7 || t > start + 14) return; }
    if (!near && !g && !o.rim) {
      for (let a = 0; a < 3; a++) for (const sg of [1, -1]) {
        const u = (a + 1) % 3, v = (a + 2) % 3, N = mul(col3(M, a), sg), O = add(at, mul(N, h[a])), U = mul(col3(M, u), h[u]), V = mul(col3(M, v), h[v]);
        if (dot(N, sub(c.cam, O)) <= 0) continue;
        quad3(c, sub(sub(O, U), V), sub(add(O, U), V), add(add(O, U), V), add(sub(O, U), V), o.base, litK(c, N));
      }
      return;
    }
    const F = cellsOf(o.key, ctr, h, o.size || PX), sagK = g && !g.keep ? smooth(start - 7, start, t) : 0;
    for (const f of F) {
      const place = (A, B) => { const N = mul(col3(B, f.a), f.sg), U = mul(col3(B, f.u), 2 * h[f.u] / f.nu), V = mul(col3(B, f.v), 2 * h[f.v] / f.nv); return { N, U, V, O: add(A, add(mul(N, h[f.a]), add(mul(col3(B, f.u), -h[f.u]), mul(col3(B, f.v), -h[f.v])))), k: litK(c, N) }; };
      const W = place(at, M), away = dot(W.N, sub(c.cam, W.O)) <= 0;
      if (away && !g && !o.holes) continue;
      const B = g && t > start && !g.keep ? place(g.at || at, g.M || M) : null;
      for (const q of f.cells) {
        let b = -9, T = null;
        if (!never) { if (o.age) b = o.age(q.r, q); if (touches.length) { const x = behind(touches, q.r, q.wob, t); if (x[0] - (o.lag || 0) > b) { b = x[0] - (o.lag || 0); T = x[1]; } } }
        let mat = o.mat; if (o.over) { const x = behind(o.over.touches, q.r, q.wob, t); if (x[0] > -0.04) { b = x[0]; T = x[1]; mat = o.over.mat; } }
        const from = g ? g.from ? dist(q.r, g.from) : 0.3 : 0, tc = g ? start + from * 9 + q.h1 * 3 : 1e9, loose = t >= tc;
        if (loose && !g.keep) {
          // it has let go
          if (c.glow()) continue;
          const e = t - tc, sweep = (g.sweep || 46) + q.h2 * 20;
          if (e > sweep + 14) continue;
          const p0 = add(B.O, add(mul(B.U, q.i + 0.5), mul(B.V, q.j + 0.5))), dir = g.dir || ZERO, sp = (g.speed == null ? 0.05 : g.speed) * (0.3 + q.h2);
          const vel = add(mul(dir, sp), add(mul(B.N, 0.012 + 0.03 * q.h3), [(q.h1 - 0.5) * 0.03, 0.01 + 0.05 * q.h2 * (g.lift || 0.6), (q.h3 - 0.5) * 0.03]));
          const s = Math.max(len(B.U), len(B.V)) * 0.62 * (1 - smooth(sweep, sweep + 14, e));
          flake(c, fallen(p0, vel, e, q, q.h3 < 0.25 ? 0.011 : 0.021, o.floor || 0), s, tone(mat, o.base, Math.max(b, 0.5), q, 0, smooth(2, 22, e)), q);
          continue;
        }
        const crackle = g ? smooth(start - 9 + from * 4, start - 3 + from * 4, t) : 0;
        if (c.glow()) {
          // rotting wood glows a little in the dark: only the edge does, and the cracks that run through a thing before it goes
          const e = b >= -0.02 && b < EDGE && !(T && t > T.dies + 8) ? 0.34 * (1 - b / EDGE) * (0.6 + 0.4 * q.h1) : 0;
          const x = Math.max(e, crackle && !loose && q.h2 > 0.8 ? 0.5 * crackle : 0);
          if (x <= 0.02 || away) continue;
          const p = add(W.O, add(add(mul(W.U, q.i), mul(W.V, q.j)), mul(W.N, 0.02)));
          c.quad(p, add(p, W.U), add(add(p, W.U), W.V), add(p, W.V), VERD, x, x, x, x);
          continue;
        }
        if (o.holes && b > 0.42 + q.h2 * 1.6 && q.h1 < o.holes) continue;
        let base = o.rim && q.rim ? mul(o.base, 0.8) : o.base;
        if (o.paint) base = o.paint(q, f, base);
        const dead = T && t > T.dies ? smooth(T.dies, T.dies + 16, t) : 0;
        let col = tone(mat, base, b, q, dead, g && g.keep ? smooth(start, start + 10, t) * 0.85 : o.spent || 0), k = W.k, lift = 0;
        if (T && printed(T, q.r)) { const e = t - T.t0; col = e < 7 ? mixc(VERD_L, VERD, e / 7) : b < EDGE + 0.1 ? VERD_D : mixc(col, mat === 'self' ? ASH_D : RUST_D, 0.8); if (e < 7) k = Math.max(k, 0.8); }
        if (b >= 0 && b < EDGE) { lift = 0.006 + 0.02 * q.h1; k = Math.max(k, 0.62); }
        if (crackle && q.h2 > 0.8 && !loose) { col = mixc(col, VERD_L, crackle); k = Math.max(k, 0.7); }
        const sag = sagK ? -0.05 * sagK * (0.4 + q.m) : 0;
        const p = add(W.O, add(add(mul(W.U, q.i), mul(W.V, q.j)), [W.N[0] * lift, W.N[1] * lift + sag, W.N[2] * lift]));
        const lifting = !away && b > 0.04 && q.h2 < 0.17 && b < 0.42 && !o.quiet;
        quad3(c, p, add(p, W.U), add(add(p, W.U), W.V), add(p, W.V), lifting ? mul(col, 0.55) : col, k);
        if (lifting && b < 0.34) {
          // a flake coming up by one side
          const a = 1.5 * smooth(0.04, 0.34, b), hy = q.h1 < 0.5 ? W.V : W.U, wx = q.h1 < 0.5 ? W.U : W.V, l = len(hy), out = add(mul(hy, Math.cos(a)), mul(W.N, Math.sin(a) * l)), o2 = add(p, mul(W.N, 0.008));
          quad3(c, o2, add(o2, wx), add(add(o2, wx), out), add(o2, out), b < 0.16 && q.h3 < 0.5 ? mixc(VERD, col, 0.4) : tone(mat, base, 0.5, q, 0, 0), Math.max(0.5, k * 1.1));
        }
        if (!away && q.h2 < 0.15 && b >= 0.34 && T && !o.quiet) {
          // and one that has come off
          const e = t - T.when(T.far(q.r) - q.wob + 0.34 + (o.lag || 0));
          if (e >= 0 && e < 34) flake(c, fallen(p, add(mul(W.N, 0.014 + 0.02 * q.h1), [(q.h3 - 0.5) * 0.03, 0.012, (q.h1 - 0.5) * 0.02]), e, q, 0.0035, o.floor || 0), len(W.U) * 0.6 * (1 - smooth(24, 34, e)), mixc(tone(mat, base, 0.5, q, 0, 0), ASH, smooth(0, 26, e)), q);
        }
        if (g && g.keep && loose && q.h1 < 0.5) {
          const e = t - tc;
          if (e < 44) flake(c, fallen(p, add(mul(g.dir || ZERO, 0.05 * q.h2), add(mul(W.N, 0.03 * q.h3), [0, 0.02, 0])), e, q, 0.01, o.floor || 0), len(W.U) * 0.6 * (1 - smooth(32, 44, e)), mixc(old(mat, base, q), ASH, smooth(2, 18, e)), q);
        }
      }
    }
  }

  // ---------------------------------------------------------------- the body: hips, waist, head, elbows and knees
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'swingR', 'swingL', 'bendR', 'bendL', 'legR', 'legL', 'splayR', 'splayL', 'kneeR', 'kneeL', 'lean', 'side', 'twist', 'headPitch', 'headYaw', 'roll', 'tumble', 'kR', 'kL', 'item', 'up'];
  const blend = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = mixN(a[x] || 0, b[x] || 0, k); r.toR = b.toR || a.toR; r.toL = b.toL || a.toL; r.air = k < 0.5 ? a.air : b.air; return r; };
  /** The pose at t from [tick, pose] keys, eased between them. A pose may aim a hand at a spot: toR with kR (0 to 1) how far it gets there. */
  function track(keys, t) {
    if (t <= keys[0][0]) return blend(keys[0][1], keys[0][1], 0);
    for (let i = 0; i + 1 < keys.length; i++) if (t < keys[i + 1][0]) return blend(keys[i][1], keys[i + 1][1], smooth(keys[i][0], keys[i + 1][0], t));
    const z = keys[keys.length - 1][1]; return blend(z, z, 0);
  }
  /** A place at t from [tick, spot] keys: straight between them, eased at both ends. */
  function way(keys, t) {
    if (t <= keys[0][0]) return keys[0][1];
    for (let i = 0; i + 1 < keys.length; i++) if (t < keys[i + 1][0]) return lerp(keys[i][1], keys[i + 1][1], smooth(keys[i][0], keys[i + 1][0], t));
    return keys[keys.length - 1][1];
  }
  const turnTo = (keys, t) => way(keys.map(([a, y]) => [a, [y, 0, 0]]), t)[0];
  const L1 = 4 * PX, L2 = 6 * PX;
  /** Every joint of a body at pos, facing yaw, in pose p: { bone: { M, p, o } }, a spot r of the standing body being at p + M (r - o). */
  function rig(pos, yaw, p) {
    const W = mm(mm(rotY(-yaw), rotX(p.roll || 0)), rotZ(-(p.tumble || 0))), hip = P3(0, 12, 0);
    const legs = o => [1, -1].map(sg => {
      const S = sg > 0 ? 'R' : 'L', piv = P3(0, 12, sg * 2), M1 = mm(W, mm(rotX(-sg * (p['splay' + S] || 0)), rotZ(p['leg' + S] || 0))), a = add(o, mv(W, piv)), kn = add(a, mv(M1, [0, -6 * PX, 0])), M2 = mm(M1, rotZ(-(p['knee' + S] || 0)));
      return { M1, a, piv, kn, M2, low: Math.min(add(kn, mv(M2, [0, -6 * PX, 0]))[1], kn[1] - 2 * PX) };
    });
    let root = pos.slice();
    const flat = Math.abs(p.tumble || 0) + Math.abs(p.roll || 0);
    if (!p.air) { const lo = Math.min(...legs(pos).map(l => l.low)) - pos[1]; root[1] -= lo * (1 - smooth(0.2, 0.8, flat)); root[1] += 2.2 * PX * Math.min(1, Math.abs(Math.sin(p.tumble || 0)) + Math.abs(Math.sin(p.roll || 0))); }
    root[1] += p.up || 0;
    const [r, l] = legs(root), hw = add(root, mv(W, hip)), T = mm(mm(mm(W, rotY(-(p.twist || 0))), rotX(p.side || 0)), rotZ(-(p.lean || 0)));
    const B = { hips: { M: W, p: hw, o: hip }, torso: { M: T, p: hw, o: hip }, thighR: { M: r.M1, p: r.a, o: r.piv }, shinR: { M: r.M2, p: r.kn, o: P3(0, 6, 2) }, thighL: { M: l.M1, p: l.a, o: l.piv }, shinL: { M: l.M2, p: l.kn, o: P3(0, 6, -2) } };
    B.head = { M: mm(T, mm(rotY(-(p.headYaw || 0)), rotZ(-(p.headPitch || 0)))), p: add(hw, mv(T, P3(0, 12, 0))), o: P3(0, 24, 0) };
    for (const sg of [1, -1]) {
      const S = sg > 0 ? 'R' : 'L', sh = add(hw, mv(T, P3(0, 10, sg * 6)));
      let M1 = mm(T, mm(mm(rotY(-sg * (p['swing' + S] || 0)), rotX(-sg * (p['spread' + S] || 0))), rotZ(p['raise' + S] || 0))), el = add(sh, mv(M1, [0, -L1, 0])), M2 = mm(M1, rotZ(p['bend' + S] || 0));
      let hand = add(el, mv(M2, [0, -L2, 0]));
      const k = p['k' + S] || 0, goal = p['to' + S];
      if (k > 0.002 && goal) {
        // the arm finds the spot: the elbow bends out and down to get there
        const to = lerp(hand, goal, k), d0 = sub(to, sh), d = clamp(len(d0), 0.12, L1 + L2 - 0.002), u = norm(d0), pole = mv(T, norm([-0.55, -0.7, sg * 0.75])), w = norm(sub(pole, mul(u, dot(pole, u))));
        const ca = clamp((L1 * L1 + d * d - L2 * L2) / (2 * L1 * d), -1, 1);
        el = add(sh, add(mul(u, L1 * ca), mul(w, L1 * Math.sqrt(1 - ca * ca)))); hand = add(sh, mul(u, d));
        const y1 = norm(sub(sh, el)), y2 = norm(sub(el, hand)); let x1 = sub(mul(y2, -1), mul(y1, dot(mul(y2, -1), y1))); x1 = len(x1) < 1e-3 ? col3(T, 0) : norm(x1);
        const z1 = norm(cross(x1, y1)), x2 = norm(cross(y2, z1));
        M1 = [x1[0], y1[0], z1[0], x1[1], y1[1], z1[1], x1[2], y1[2], z1[2]]; M2 = [x2[0], y2[0], z1[0], x2[1], y2[1], z1[1], x2[2], y2[2], z1[2]];
      }
      B['arm' + S] = { M: M1, p: sh, o: P3(0, 22, sg * 6) }; B['fore' + S] = { M: M2, p: el, o: P3(0, 18, sg * 6) }; B['hand' + S] = hand;
      B['item' + S] = { M: mm(M2, rotZ((p.item == null ? 0 : p.item) + 0.3)), p: add(el, mv(M2, [0, -5.4 * PX, 0])), o: P3(0, 12.6, sg * 6) };
    }
    return B;
  }
  const onBone = (B, r) => add(B.p, mv(B.M, sub(r, B.o)));

  // [bone, which place it belongs to, middle, half size (all in pixels of the standing body), what it is made of, its colour]
  const BODY = [
    ['head', 'head', [0, 28, 0], [4, 4, 4], 'skin', 'skin'], ['head', 'head', [-0.3, 31.4, 0], [4.15, 0.9, 4.15], 'skin', 'hair'], ['head', 'head', [-3.7, 29.2, 0], [0.6, 2.2, 4.12], 'skin', 'hair'],
    ['torso', 'chest', [0, 18, 0], [2, 6, 4], 'cloth', 'shirt'],
    ['armR', 'hold', [0, 21, 6], [2, 3, 2], 'cloth', 'sleeve'], ['foreR', 'hold', [0, 15, 6], [2, 3, 2], 'skin', 'skin'],
    ['armL', 'chest', [0, 21, -6], [2, 3, 2], 'cloth', 'sleeve'], ['foreL', 'chest', [0, 15, -6], [2, 3, 2], 'skin', 'skin'],
    ['thighR', 'legs', [0, 9, 2], [2, 3, 2], 'cloth', 'legs'], ['shinR', 'legs', [0, 3.2, 2], [1.98, 2.9, 1.98], 'cloth', 'legs'], ['shinR', 'legs', [0.1, 1, 2], [2.2, 1.1, 2.15], 'cloth', 'shoe'],
    ['thighL', 'legs', [0, 9, -2], [2, 3, 2], 'cloth', 'legs'], ['shinL', 'legs', [0, 3.2, -2], [1.98, 2.9, 1.98], 'cloth', 'legs'], ['shinL', 'legs', [0.1, 1, -2], [2.2, 1.1, 2.15], 'cloth', 'shoe'],
  ];
  const THIN = BODY.map(p => { const h = p[3].slice(); if (/arm|fore|thigh|shin/.test(p[0])) { h[0] *= 0.55; h[2] *= 0.55; } if (p[0] === 'torso') h[0] = 1.4; return [p[0], p[1], p[2], h, 'bone', p[5]]; });
  const PLATES = {
    helmet: [['head', 'head', [0, 32.7, 0], [4.9, 0.6, 4.9]], ['head', 'head', [-4.75, 28.9, 0], [0.4, 3.4, 4.9]], ['head', 'head', [-0.7, 28.9, 4.7], [3.8, 3.4, 0.4]], ['head', 'head', [-0.7, 28.9, -4.7], [3.8, 3.4, 0.4]], ['head', 'head', [4.7, 31.2, 0], [0.4, 1.2, 4.9]], ['head', 'head', [4.75, 28.7, 0], [0.32, 1.6, 0.8]]],
    chest: [['torso', 'chest', [0, 18.3, 0], [2.9, 5.6, 4.7]], ['armR', 'chest', [0, 22.7, 6.2], [2.9, 1.9, 2.7]], ['armL', 'chest', [0, 22.7, -6.2], [2.9, 1.9, 2.7]]],
    legs: [['thighR', 'legs', [0, 9, 2.1], [2.6, 3.2, 2.35]], ['thighL', 'legs', [0, 9, -2.1], [2.6, 3.2, 2.35]], ['shinR', 'legs', [0.1, 2, 2.1], [2.8, 2.2, 2.5]], ['shinL', 'legs', [0.1, 2, -2.1], [2.8, 2.2, 2.5]]],
  };
  // held things lie along the way the forearm's front faces: x is out along them from the fist
  const HELD = {
    sword: [[[9.4, 0, 0], [7, 0.3, 1.05], 'iron', IRON], [[17.2, 0, 0], [0.9, 0.26, 0.6], 'iron', IRON], [[2, 0, 0], [0.45, 0.6, 2.7], 'iron', rgb(0x8f949b)], [[-0.7, 0, 0], [2.3, 0.5, 0.55], 'wood', WOOD_D]],
    gold: [[[9.4, 0, 0], [7, 0.3, 1.05], 'gold', GOLD], [[17.2, 0, 0], [0.9, 0.26, 0.6], 'gold', GOLD], [[2, 0, 0], [0.45, 0.6, 2.7], 'gold', mul(GOLD, 0.8)], [[-0.7, 0, 0], [2.3, 0.5, 0.55], 'wood', WOOD_D]],
    pick: [[[4, 0, 0], [7.5, 0.5, 0.5], 'wood', WOOD_D], [[11, 0, 0], [0.8, 0.7, 5.4], 'iron', IRON], [[9.9, 0, 5.2], [0.9, 0.6, 0.8], 'iron', IRON], [[9.9, 0, -5.2], [0.9, 0.6, 0.8], 'iron', IRON]],
    bow: [[[0, 0, 0], [0.55, 2.2, 0.5], 'wood', WOOD_D], [[-0.6, 4.2, 0], [0.5, 2.4, 0.45], 'wood', WOOD_D], [[-0.6, -4.2, 0], [0.5, 2.4, 0.45], 'wood', WOOD_D], [[-2, 7, 0], [1.2, 0.9, 0.4], 'wood', WOOD_D], [[-2, -7, 0], [1.2, 0.9, 0.4], 'wood', WOOD_D], [[-2.9, 0, 0], [0.09, 7.2, 0.09], 'cloth', ASH_L]],
  };
  /** The four places of a body, and where the edge counts as having reached each. */
  const PLACE = { hold: P3(3, 13, 6), head: P3(4, 28, 0), chest: P3(2.9, 18, 0), legs: P3(1, 6, 0) };
  const TOUCHED = { hold: [P3(2.1, 14, 6), [1, 0, 0], UP], head: [P3(4.8, 30.5, 0), [1, 0, 0], UP], chest: [P3(2.9, 19, 0), [1, 0, 0], UP], legs: [P3(2.6, 8.6, 2), [1, 0, 0], UP], back: [P3(-2.9, 19, 0), [-1, 0, 0], UP], shoulderR: [P3(0, 24.6, 6), UP, [1, 0, 0]], shoulderL: [P3(0, 24.6, -6), UP, [1, 0, 0]] };
  /** A hand laid on a body: where ('hold', 'head', 'chest', 'legs', 'back', or a spot of the standing body), when, how fast. */
  const laid = (where, t0, v = 0.034, o = {}) => { const w = typeof where === 'string' ? TOUCHED[where] : where; return touch(w[0], t0, v, Object.assign({ n: w[1], u: w[2] }, o)); };
  const oldAt = (A, place, t) => A.touches && A.touches.length ? smooth(0.02, 0.4, behind(A.touches, A.lefty && place === 'hold' ? P3(3, 13, -6) : PLACE[place], 0, t)[0]) : 0;

  /**
   * Someone: { kind, at (or path: [tick, spot] keys), yaw (or turn: [tick, yaw] keys), keys (poses), touches, armour ({ helmet, chest, legs }), hold, gone ({ hold,
   * head, chest, legs, all: { t, from, dir... } }), hurt: [ticks], grey (the player's hands: see streaks) }.
   */
  function stateOf(A, t) {
    const go = A.move ? A.move(t) : null, yaw = go && go.yaw != null ? go.yaw : A.turn ? turnTo(A.turn, t) : A.yaw || 0, pose = go && go.pose ? blend(go.pose, go.pose, 0) : track(A.keys || [[0, REST]], t);
    let pos = go ? go.pos : A.path ? way(A.path, t) : A.at;
    if (go && go.hip) pos = hung(go.hip, yaw, pose.tumble || 0, pose.roll || 0);
    if (A.step && A.path) { const e = 0.6, v = len(sub(A.path ? way(A.path, t + e) : pos, A.path ? way(A.path, t - e) : pos)) / (2 * e), k = clamp(v / 0.08, 0, 1) * (A.step === true ? 1 : A.step), ph = Math.sin((A.path ? walked(A, t) : 0) * 3.4 + (A.seed || 0)); pose.legR += 0.6 * ph * k; pose.legL -= 0.6 * ph * k; pose.kneeR += 0.35 * k * Math.max(0, -ph); pose.kneeL += 0.35 * k * Math.max(0, ph); }
    if (A.idle) { const s = Math.sin(t * 0.13 + (A.seed || 0)); pose.lean += 0.02 * s; pose.raiseR += 0.04 * s; pose.raiseL -= 0.03 * s; pose.headYaw += 0.05 * Math.sin(t * 0.07 + (A.seed || 0) * 2); }
    if (A.lefty) for (const k of ['raise', 'spread', 'swing', 'bend', 'leg', 'splay', 'knee', 'k', 'to']) { const x = pose[k + 'R']; pose[k + 'R'] = pose[k + 'L']; pose[k + 'L'] = x; }
    if (A.touches && !A.proud) {
      // rule 2 for a body: what's old stoops
      const l = oldAt(A, 'legs', t), h = oldAt(A, 'head', t), b = oldAt(A, 'chest', t), a = oldAt(A, 'hold', t);
      pose.kneeR += 0.32 * l; pose.kneeL += 0.26 * l; pose.legR += 0.18 * l; pose.legL += 0.1 * l; pose.lean += 0.16 * b + 0.1 * l; pose.headPitch += 0.24 * h; const H = A.lefty ? 'raiseL' : 'raiseR'; pose[H] -= 0.45 * a * Math.max(0, pose[H] - 0.4);
      const shake = 0.03 * Math.sin(t * 1.9 + (A.seed || 0)) * Math.max(l, a, b); pose[H] += shake; pose.lean += shake * 0.4;
    }
    let hurt = 0; for (const x of A.hurt || []) hurt = Math.max(hurt, fade(t - x, 7, 0.5, 6));
    return { pos, yaw, pose, hurt };
  }
  const walked = (A, t) => { let d = 0; for (let i = 0; i + 1 < A.path.length; i++) { const [a, p] = A.path[i], [b, q] = A.path[i + 1]; if (t <= a) break; d += dist(p, q) * smooth(a, b, Math.min(t, b)); } return d; };
  /** Where the feet of a body are when its hips are at `hip` and it is turned over: for anything done in the air. */
  const hung = (hip, yaw, tumble, roll = 0) => sub(hip, mv(mm(mm(rotY(-yaw), rotX(roll)), rotZ(-tumble)), P3(0, 12, 0)));
  /** A path through the air: hips at t from [tick, spot] keys, falling over in a smooth curve through them. */
  function flown(keys, t) {
    if (t <= keys[0][0]) return keys[0][1];
    const n = keys.length; if (t >= keys[n - 1][0]) return keys[n - 1][1];
    let i = 0; while (t >= keys[i + 1][0]) i++;
    const [a, p] = keys[i], [b, q] = keys[i + 1], h = b - a, u = (t - a) / h, v = (j, end) => { if (j <= 0 || j >= n - 1) return mul(sub(keys[Math.min(n - 1, j + 1)][1], keys[Math.max(0, j - 1)][1]), 1 / Math.max(1, keys[Math.min(n - 1, j + 1)][0] - keys[Math.max(0, j - 1)][0])); return mul(sub(keys[j + 1][1], keys[j - 1][1]), 1 / (keys[j + 1][0] - keys[j - 1][0])); };
    const m0 = mul(v(i), h), m1 = mul(v(i + 1), h), u2 = u * u, u3 = u2 * u;
    return add(add(mul(p, 2 * u3 - 3 * u2 + 1), mul(m0, u3 - 2 * u2 + u)), add(mul(q, -2 * u3 + 3 * u2), mul(m1, u3 - u2)));
  }
  const REST = { raiseR: 0.12, raiseL: 0.12, spreadR: 0.26, spreadL: 0.26, bendR: 0.42, bendL: 0.42, legR: 0.1, legL: -0.12, kneeR: 0.12, kneeL: 0.12 };
  const HURT = [1, 0.25, 0.2];
  function person(c, A, t) {
    if (c.soft() || A.hide && A.hide(t)) return null;
    const S = stateOf(A, t), R = rig(S.pos, S.yaw, S.pose), look = PEOPLE[A.kind || 'zombie'], tint = col => S.hurt ? mixc(col, HURT, 0.3 * S.hurt) : col, G = A.gone || {}, was = {};
    const lost = (bone, id) => {
      const g = G[id] || G.all; if (!g) return null;
      if (t <= g.t) return g;
      const key = g.t; if (!was[key]) { const s = stateOf(A, g.t); was[key] = rig(s.pos, s.yaw, s.pose); }
      const b = was[key][bone]; return Object.assign({}, g, { bone: b });
    };
    const box = (bone, id, m, h, mat, base, extra, isPlate) => {
      const B = R[bone], ctr = P3(...m), hh = P3(...h), all = G.all && t > G.all.t ? G.all : null;
      let g = isPlate ? lost(bone, id) : all ? lost(bone, 'all') : G[id] && !(A.armour && armoured(A, id)) ? Object.assign({ }, G[id], { keep: true }) : null;
      if (isPlate && all && G[id] && G[id].t > all.t) g = lost(bone, 'all');
      if (g && g.bone) { g.at = onBone(g.bone, ctr); g.M = g.bone.M; }
      const o = Object.assign({ t, touches: A.touches || [], mat, base: tint(base), size: PX * (A.px || 1), key: (look.thin ? 't' : 'b') + (A.px || 1) + bone + m + h + mat, gone: g, floor: A.floor || 0 }, extra);
      pixels(c, ctr, hh, onBone(B, ctr), B.M, o);
    };
    const parts = look.thin ? THIN : BODY;
    for (const [bone, id0, m, h, mat, key] of parts) {
      const id = A.lefty && /arm|fore/.test(bone) ? id0 === 'hold' ? 'chest' : 'hold' : id0;
      const covered = A.armour && armoured(A, id) && !/fore/.test(bone);
      const extra = { lag: covered ? 9 : 0 };
      if (A.grey && (/fore|arm/.test(bone) || (A.grey.lv >= 30 && (bone === 'torso' || bone === 'head')) || A.grey.all)) { extra.age = streaks(A.grey, bone, t); extra.mat = 'self'; extra.key = 's' + (A.px || 1) + bone + m; extra.quiet = true; if (A.worn && t > A.worn.t0) extra.over = { touches: [A.worn], mat }; }
      box(bone, id, m, h, mat, key === 'hair' && A.grey && A.grey.lv >= 20 ? mixc(look.hair, ASH, A.grey.lv >= 30 ? 0.55 : 0.25) : look[key], extra, false);
    }
    // the face, and a strap across the chest
    if (c.solid() && !(G.all && t > G.all.t + 4)) {
      const H = R.head, eye = look.eye || [0.1, 0.1, 0.13], k = litK(c, col3(H.M, 0));
      for (const z of [1.8, -1.8]) { const q = (y, w) => onBone(H, P3(4.06, y, w)); quad3(c, q(27.1, z - 0.9), q(27.1, z + 0.9), q(28.3, z + 0.9), q(28.3, z - 0.9), eye, k); }
      if (look.trim) { const T = R.torso, q = (x, y, w) => onBone(T, P3(x, y, w)); quad3(c, q(2.06, 23, 3.4), q(2.06, 24, 2), q(2.06, 14, -4), q(2.06, 13, -2.8), look.trim, litK(c, col3(T.M, 0))); }
    }
    for (const [what, list] of Object.entries(PLATES)) if (A.armour && A.armour[what]) for (const [bone, id, m, h] of list) box(bone, id, m, h, A.armour.mat || 'iron', A.armour.mat === 'gold' ? GOLD : IRON, { rim: true, holes: 0.1 }, true);
    if (A.hold) for (const [m, h, mat, base] of HELD[A.hold]) {
      const side = A.lefty ? -1 : 1, bone = side > 0 ? 'itemR' : 'itemL', mid = [m[0], 12.6 + m[1], side * 6 + m[2]], B = R[bone], ctr = P3(...mid), g = lost(bone, 'hold');
      if (g && g.bone) { g.at = onBone(g.bone, ctr); g.M = g.bone.M; }
      const keepGrip = g && m[0] < 2.4 && !(G.all && t > G.all.t);
      pixels(c, ctr, P3(...h), onBone(B, ctr), B.M, { t, touches: A.touches || [], mat, base, size: PX / 2 * (A.px || 1), key: A.hold + (A.px || 1) + m + side, gone: keepGrip ? null : g, holes: mat === 'iron' ? 0.12 : 0, floor: A.floor || 0 });
    }
    return Object.assign(R, { pos: S.pos, yaw: S.yaw, pose: S.pose });
  }
  const armoured = (A, id) => id === 'head' ? A.armour.helmet : id === 'chest' ? A.armour.chest : id === 'legs' ? A.armour.legs : false;
  /**
   * The grey in the player's hands: a streak for every touch they have in them, up from the fingertips, cracked like dry
   * earth, with the same green edge at the top of it that they put on everything else. n(t) or n: how many are full. lv: how far up they reach.
   */
  function streaks(G, bone, t) {
    const n = typeof G.n === 'function' ? G.n(t) : G.n, reach = ({ 1: 4.6, 10: 7.6, 14: 8.6, 20: 11.5, 30: 13 })[G.lv] * PX, all = G.all ? G.all(t) : 0;
    const rightArm = /R$/.test(bone), first = G.lv === 1 ? 5 : 0;
    return (r, q) => {
      let b = -9;
      if (/fore|arm/.test(bone)) {
        const z = r[2] - (rightArm ? 6 : -6) * PX, a = (Math.atan2(z, r[0]) / TAU + 0.5) * 5, s = Math.min(4, Math.floor(a)), side = Math.abs(a - s - 0.5) * 2, up = r[1] - 12 * PX;
        // the right hand fills first; the left has streaks of its own from Level 10
        const order = rightArm ? s : 5 + s, full = clamp(n - order, 0, 1), can = rightArm || !first;
        const top = (can ? full : 0) * reach * (0.78 + 0.22 * hash(77, order)) + 1.3 * PX;
        b = top - up - 0.05 * side * side + q.wob * 0.28;
      } else if (bone === 'torso') b = 0.17 + q.wob * 0.5 - Math.min(dist(r, P3(1, 23.5, 4)), dist(r, P3(1, 23.5, -4)));
      else if (bone === 'head') b = 0.14 + q.wob * 0.5 - Math.min(dist(r, P3(-1, 24, 4)), dist(r, P3(-1, 24, -4)));
      if (all > 0) b = Math.max(b, all - Math.min(dist(r, P3(0, 12, 6)), dist(r, P3(0, 12, -6))) + q.wob);
      return b > 0 ? b * 3.2 : b;
    };
  }

  // ---------------------------------------------------------------- ground, and what grows on it
  const GN = new Map();
  /** The noise of one small square of ground: how ragged the edge is there, which cracked plate it is on, and how near a crack. */
  function gcell(i, j, s) {
    const key = s + ':' + i + ':' + j; let q = GN.get(key);
    if (q) return q;
    const x = (i + 0.5) * s, z = (j + 0.5) * s, w = 0.62; let f1 = 9, f2 = 9, id = 0;
    const gx = Math.floor(x / w), gz = Math.floor(z / w);
    for (let a = -1; a < 2; a++) for (let b = -1; b < 2; b++) { const px = (gx + a + hash(301, (gx + a) * 57 + (gz + b) * 131)) * w, pz = (gz + b + hash(302, (gx + a) * 57 + (gz + b) * 131)) * w, d = Math.hypot(px - x, pz - z); if (d < f1) { f2 = f1; f1 = d; id = (gx + a) * 57 + (gz + b) * 131; } else if (d < f2) f2 = d; }
    q = { x, z, wob: (vn3(5, x * 1.5, 0, z * 1.5) - 0.5) * 0.7 + (vn3(9, x * 5, 0, z * 5) - 0.5) * 0.24, crack: f2 - f1, plate: hash(303, id), m: mottle([x, 0, z]), h1: hash(311, i * 977 + j), h2: hash(312, i * 977 + j), h3: hash(313, i * 977 + j) };
    GN.set(key, q); return q;
  }
  /** Ground the edge has been over: a raised green lip, then dead brown earth cracked into plates. o: s (how fine), y, heal (0 to 1, coming right again), dip(x, z). */
  function soil(c, touches, t, o = {}) {
    if (c.soft() || (c.glow() && c.daylight > 0.7)) return;
    const s = o.s || 0.125, y = (o.y || 0) + 0.012, up = litK(c, UP), seen = new Set();
    for (const T of touches) {
      const R = T.R(t); if (R <= 0) continue;
      const box = T.box ? T.box(R + 0.5) : [T.at[0] - R - 0.5, T.at[0] + R + 0.5, T.at[2] - R - 0.5, T.at[2] + R + 0.5];
      for (let i = Math.floor(box[0] / s); i <= box[1] / s; i++) for (let j = Math.floor(box[2] / s); j <= box[3] / s; j++) {
        const key = i * 100003 + j; if (seen.has(key)) continue;
        const q = gcell(i, j, s), [b0, W] = behind(touches, [q.x, T.at[1], q.z], q.wob * (o.wob == null ? 1 : o.wob), t); let b = b0;
        if (o.heal) b -= o.heal * 3 * (0.6 + q.m);
        if (b < 0) continue;
        seen.add(key); if (o.only && !o.only(q.x, q.z)) continue;
        const dead = W && t > W.dies ? smooth(W.dies, W.dies + 16, t) : 0;
        if (c.glow()) { if (b < EDGE * 1.4 && dead < 0.9) { const a = 0.3 * (1 - b / EDGE / 1.4) * (1 - dead), x0 = i * s, z0 = j * s; c.quad([x0, y + 0.03, z0], [x0 + s, y + 0.03, z0], [x0 + s, y + 0.03, z0 + s], [x0, y + 0.03, z0 + s], VERD, a, a, a, a); } continue; }
        let col, lift = 0;
        if (b < EDGE * 1.4) { col = dead ? mixc(q.h1 < 0.5 ? VERD : VERD_L, q.h1 < 0.5 ? ASH : ASH_L, dead) : q.h1 < 0.2 ? VERD_D : q.h1 < 0.6 ? VERD : VERD_L; lift = 0.02 + 0.03 * q.h2; }
        else if (b < 0.36 && q.h3 > (b - 0.168) / 0.19) col = q.h1 < 0.5 ? VERD_D : mixc(VERD_D, EARTH, 0.5);
        else { col = q.crack < 0.05 ? EARTH_D : mixc(mixc(EARTH_D, EARTH, 0.55 + 0.6 * q.m), rgb(0x86663f), 0.45 * q.plate); lift = q.crack < 0.05 ? 0 : 0.012 * smooth(0.05, 0.16, q.crack); }
        const x0 = i * s, z0 = j * s, yy = y + lift + (o.dip ? o.dip(q.x, q.z) : 0);
        quad3(c, [x0, yy, z0], [x0, yy, z0 + s], [x0 + s, yy, z0 + s], [x0 + s, yy, z0], col, b < EDGE * 1.4 ? Math.max(0.6, up) : up);
      }
    }
  }
  /** Grass and a few flowers, which go brown and lie down as the edge passes. spots: [x, z] list. */
  function tufts(c, spots, touches, t, y = 0) {
    if (!c.solid()) return;
    spots.forEach(([x, z], n) => {
      const b = touches && touches.length ? behind(touches, [x, touches[0].at[1], z], 0, t)[0] : -1, k = smooth(0, 0.5, b), fl = n % 5 === 0;
      for (let i = 0; i < 4; i++) {
        const a = hash(401, n * 7 + i) * TAU, h = (0.2 + 0.16 * hash(402, n * 7 + i)) * (1 - 0.25 * k), tip = 0.05 + 0.24 * k, d = [Math.cos(a), 0, Math.sin(a)], s = mul(cross(d, UP), 0.028), p = [x + d[0] * 0.05, y, z + d[2] * 0.05], q = add(p, add(mul(d, tip), [0, h * (1 - 0.62 * k), 0]));
        const col = mixc(mixc([0.3, 0.55, 0.2], [0.42, 0.66, 0.28], hash(403, n * 7 + i)), mixc(LEAF, LEAF_D, hash(404, n * 7 + i)), k);
        quad3(c, sub(p, s), add(p, s), add(q, mul(s, 0.3)), sub(q, mul(s, 0.3)), col, 0.55 + 0.45 * litK(c, UP) * 0.8);
        if (fl && i === 0) c.box(add(q, [0, 0.02, 0]), 0.045, 0.035, 0.045, a, 0.3 * k, k, mixc([0.92, 0.88, 0.72], ASH_D, k), 1);
      }
    });
  }
  const meadow = (n, x0, x1, z0, z1, seed = 1) => Array.from({ length: n }, (_, i) => [mixN(x0, x1, hash(410 + seed, i)), mixN(z0, z1, hash(430 + seed, i))]);
  /** The stage's own ground, with a hole left where skip says (in whole blocks). */
  function turf(c, skip, half = 24) {
    if (!c.solid()) return;
    for (let x = -half; x < half; x++) for (let z = -half; z < half; z++) {
      if (skip && skip(x, z)) continue;
      const k = 0.88 + 0.16 * hash(x * 31 + 7, z * 17 + 3);
      c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], [GRASS[0] * k, GRASS[1] * k, GRASS[2] * k], 1);
    }
  }

  // ---------------------------------------------------------------- walls, doors and blocks, in small cubes
  const TEX = {
    planks: (x, y, h) => { const row = Math.floor(y / 2), seam = y % 2 === 0, joint = (x + Math.floor(hash(61, row) * 16)) % 16 === 0; return mul(WOOD, (seam ? 0.78 : 1) * (joint ? 0.72 : 1) * (0.9 + 0.16 * hash(62, row * 31 + Math.floor((x + hash(61, row) * 16) / 16))) * (0.95 + 0.1 * h)); },
    bricks: (x, y, h) => { const row = Math.floor(y / 4), m = y % 4 === 0 || (x + (row % 2) * 4) % 8 === 0; return mul(STONE, (m ? 0.66 : 0.98) * (0.92 + 0.14 * h)); },
    stone: (x, y, h) => mul(STONE, 0.86 + 0.2 * h),
    iron: (x, y, h) => mul(IRON, (y % 8 === 0 || y % 8 === 7 || x % 8 === 0 || x % 8 === 7 ? 0.82 : 1) * (0.97 + 0.05 * h)),
    copper: (x, y, h) => mul(COPPER, (y % 8 === 0 || x % 8 === 0 ? 0.8 : 1) * (0.94 + 0.1 * h)),
    gold: (x, y, h) => mul(GOLD, (y % 8 === 0 || y % 8 === 7 || x % 8 === 0 || x % 8 === 7 ? 0.84 : 1) * (0.95 + 0.1 * h)),
    wax: (x, y, h) => mixc(mul(COPPER, (y % 8 === 0 || x % 8 === 0 ? 0.8 : 1) * (0.94 + 0.1 * h)), rgb(0xf0a93a), 0.12),
    glass: () => rgb(0xcfe4ea),
    dirt: (x, y, h) => mul(DIRT, 0.82 + 0.3 * h), grass: (x, y, h) => mul(GRASS, 0.85 + 0.25 * h),
    log: (x, y, h) => mul(rgb(0x5a432a), (x % 2 ? 0.86 : 1) * (0.88 + 0.2 * h)), leaves: (x, y, h) => mul([0.24, 0.45, 0.17], 0.7 + 0.6 * h),
  };
  const STUFF = { planks: 'wood', log: 'wood', leaves: 'cloth', bricks: 'stone', stone: 'stone', dirt: 'earth', grass: 'earth' };
  /**
   * Something built, as small cubes of side s: corner at, size n ([along x, up, along z] in cubes), what(i, j, k): its look or null for
   * nothing there. Made once; drawn by cubes().
   */
  function built(at, n, s, what) {
    const V = [], id = (i, j, k) => i < 0 || j < 0 || k < 0 || i >= n[0] || j >= n[1] || k >= n[2] ? -1 : (i * n[1] + j) * n[2] + k, at3 = new Array(n[0] * n[1] * n[2]).fill(null);
    for (let i = 0; i < n[0]; i++) for (let j = 0; j < n[1]; j++) for (let k = 0; k < n[2]; k++) {
      const m = what(i, j, k); if (!m) continue;
      const r = [at[0] + (i + 0.5) * s, at[1] + (j + 0.5) * s, at[2] + (k + 0.5) * s], g = [Math.round((at[0] % 8 + 8) / 0.125) + Math.round((i) * s / 0.125), Math.round(at[1] / 0.125) + Math.round(j * s / 0.125), Math.round((at[2] % 8 + 8) / 0.125) + Math.round(k * s / 0.125)];
      const seed = id(i, j, k); at3[seed] = { i, j, k, r, m, g, wob: ragged(r), mo: mottle(r), h1: hash(501, seed), h2: hash(502, seed), h3: hash(503, seed) };
      V.push(at3[seed]);
    }
    for (const v of V) v.by = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]].map(d => { const q = id(v.i + d[0], v.j + d[1], v.k + d[2]); return q < 0 ? null : at3[q]; });
    return { V, s, sub: Math.max(1, Math.round(s / 0.125)), n, at };
  }
  const SIDE = [[0, 1, 1, 2], [0, -1, 1, 2], [1, 1, 0, 2], [1, -1, 0, 2], [2, 1, 0, 1], [2, -1, 0, 1]];
  /**
   * Draws something built at t. o: touches, drop(v) (the tick that cube lets go; 1e9: never), sag(v) (how far it has drooped), push (which way
   * falling cubes go), floor(p) (what they land on), home (0 to 1: everything flying back into its place), back(v) (the tick it is back), spent, sweep (how long bits lie).
   */
  function cubes(c, B, t, o = {}) {
    if (c.soft() || (c.glow() && c.daylight > 0.7)) return;
    const { s, sub: S } = B, touches = o.touches || [], half = s / 2, M0 = o.M, org = o.org || ZERO, live = touches.length > 0;
    const drops = o.drop ? new Map(B.V.map(v => [v, o.drop(v)])) : null, here = v => !drops || t < drops.get(v) || (o.back && t >= o.back(v));
    const put = p => (M0 ? add(org, mv(M0, sub(p, org))) : p);
    for (const v of B.V) {
      const mat = STUFF[v.m] || v.m, never = NEVER[mat];
      let b = -9, T = null; if (live && !never) [b, T] = behind(touches, v.r, v.wob, t);
      const q0 = { h1: v.h1, h2: v.h2, h3: v.h3, m: v.mo }, dead = T && t > T.dies ? smooth(T.dies, T.dies + 16, t) : 0;
      if (!here(v)) {
        if (c.glow()) continue;
        const e = t - drops.get(v), sweep = (o.sweep || 40) + v.h2 * 24; if (e > sweep + 14) continue;
        const push = typeof o.push === 'function' ? o.push(v) : o.push || ZERO, P0 = put(v.r), F = fallen(P0, add(mul(push, 0.4 + v.h2), [(v.h1 - 0.5) * 0.04, 0.02 * v.h3, (v.h3 - 0.5) * 0.04]), e, v, 0.016, (o.floor ? o.floor(P0) : 0) + s * 0.3 * v.h1);
        const z = half * (0.5 + 0.35 * v.h1) * (1 - smooth(sweep, sweep + 14, e)), w = F.spin * 0.22, col = tone(mat, TEX[v.m](v.g[0], v.g[1], v.h1), Math.max(b, 0.5), q0, 0, smooth(3, 24, e));
        if (z > 0.004) c.boxM(F.p, [z, z, z], F.down >= 0 ? rotY(v.h1 * 6) : mm(rotY(w), rotZ(w * v.h2 + v.h3)), col, 1);
        continue;
      }
      const sag = o.sag ? o.sag(v, b) : 0, cr = drops ? smooth(drops.get(v) - 7, drops.get(v) - 1, t) * (drops.get(v) < 1e8 ? 1 : 0) : 0;
      for (let f = 0; f < 6; f++) {
        const nb = v.by[f]; if (nb && here(nb) && NEVER[nb.m] !== undefined === (NEVER[v.m] !== undefined)) continue;
        const [a, sg, u, w] = SIDE[f], n = [0, 0, 0]; n[a] = sg; const N = M0 ? mv(M0, n) : n, mid = v.r.slice(); mid[a] += sg * half;
        if (dot(N, sub(c.cam, put(mid))) <= 0) continue;
        const k = litK(c, N);
        for (let x = 0; x < S; x++) for (let y = 0; y < S; y++) {
          const st = s / S, p = mid.slice(); p[u] += -half + x * st; p[w] += -half + y * st; p[1] += sag;
          const uu = v.g[u] + x, ww = v.g[w] + y, tx = a === 0 ? ww : uu, ty = a === 1 ? ww : a === 0 ? uu : ww, hh = hash(uu * 71 + a, ww * 37 + v.g[a]);
          const r = [p[0] + (a === 0 ? 0 : st / 2), p[1] + (a === 1 ? 0 : st / 2), p[2] + (a === 2 ? 0 : st / 2)];
          let bb = -9; if (live && !never) bb = S > 1 ? b + (hh - 0.5) * 0.12 : b;
          const q = { h1: hh, h2: hash(uu * 13 + a, ww * 91), h3: hash(uu * 29, ww * 17 + a), m: clamp(v.mo + (hh - 0.5) * 0.35, 0, 1) };
          const e1 = p.slice(), e2 = p.slice(), e3 = p.slice(); e1[u] += st; e2[u] += st; e2[w] += st; e3[w] += st;
          const lift = bb >= 0 && bb < EDGE * 1.3 ? 0.012 + 0.02 * hh : 0, L = z => add(put(z), mul(N, lift));
          if (c.glow()) { const g = Math.max(bb >= 0 && bb < EDGE * 1.4 ? 0.3 * (1 - bb / EDGE / 1.4) * (1 - dead) : 0, cr * (q.h2 > 0.75 ? 0.4 : 0)); if (g > 0.02) c.quad(L(p), L(e1), L(e2), L(e3), VERD, g, g, g, g); continue; }
          let col = tone(mat, TEX[v.m](tx, ty, hh), bb, q, dead, o.spent || 0), kk = bb >= 0 && bb < EDGE ? Math.max(0.62, k) : k;
          for (const Q of touches) if (Q.print && Q.R(t) >= 0 && printed(Q, r)) { const e = t - Q.t0; col = e < 7 ? VERD_L : bb < 0.25 ? VERD_D : mixc(col, RUST_D, 0.8); }
          if (cr && q.h2 > 0.78) { col = mixc(col, VERD_L, cr); kk = Math.max(kk, 0.66); }
          quad3(c, L(p), L(e1), L(e2), L(e3), col, kk);
        }
      }
    }
  }
  /** A hand's print left on something flat (n: the way it faces, u: up the fingers), fine enough to see the fingers; k: 0 to 1 how far it has come up. */
  function print(c, at, n, u, t0, t, o = {}) {
    if (!c.solid() || t < t0) return;
    const s = PX * 0.5 * (o.size || 1), a = cross(u, n), e = t - t0, k = Math.max(0.6, litK(c, n)), gone = o.until ? smooth(o.until, o.until + 10, t) : 0;
    if (gone >= 1) return;
    for (let i = -7; i < 7; i++) for (let j = -7; j < 7; j++) {
      const x = (i + 0.5) / 2 * (o.flip ? -1 : 1), y = (j + 0.5) / 2; if (!inHand(x, y) || hash(i * 7, j) < gone) continue;
      const p = add(at, add(mul(n, 0.02), add(mul(a, i * s), mul(u, j * s)))), col = e < 7 ? mixc(VERD_L, VERD, e / 7) : mixc(VERD, o.col || RUST_D, smooth(7, 20, e));
      quad3(c, p, add(p, mul(a, s)), add(p, add(mul(a, s), mul(u, s))), add(p, mul(u, s)), col, k);
    }
  }

  // ---------------------------------------------------------------- what a touch, a knock and a fall look like
  /** A knock (rule 4): a flat puff of dust pressed out along the struck face, and grit off it. No flash. */
  function knock(c, at, n, t0, t, size = 1, seed = 3) {
    const e = t - t0; if (e < 0 || e > 26) return;
    n = norm(n); const b = basis(n);
    if (c.soft() && e < 9) { const k = 1 - e / 9; c.ring(add(at, mul(n, 0.05)), n, (0.12 + 0.11 * e) * size, (0.07 + 0.02 * e) * size, 0, TAU, mixc(ASH_L, ASH, e / 9), 0.75 * k); if (e < 3) c.disc(add(at, mul(n, 0.06)), n, 0.32 * size, ASH_L, 0.6 * (1 - e / 3), 0); }
    if (c.solid()) for (let i = 0; i < 16 * size; i++) {
      const q = { h1: hash(seed, i), h2: hash(seed + 1, i), h3: hash(seed + 2, i) }, a = q.h1 * TAU, v = add(mul(n, 0.02 + 0.05 * q.h2), on(ZERO, b, a, 0.05 + 0.08 * q.h3));
      flake(c, fallen(at, add(v, [0, 0.03, 0]), e, q, 0.011), 0.034 * size * (1 - e / 27), i % 3 ? ASH : i % 2 ? RUST : ASH_L, q);
    }
  }
  /** Dust thrown out low along the ground from something coming down there. */
  function skirt(c, at, t0, t, r = 1.4, n = 30, col = ASH, seed = 11) {
    const e = t - t0; if (e < 0 || e > 34 || !c.solid()) return;
    for (let i = 0; i < n; i++) {
      const q = { h1: hash(seed, i), h2: hash(seed + 1, i), h3: hash(seed + 2, i) }, a = q.h1 * TAU, k = easeOut(e / (14 + 10 * q.h2)), d = r * (0.35 + 0.75 * q.h3) * k;
      const p = [at[0] + Math.cos(a) * d, at[1] + 0.02 + 0.3 * q.h2 * Math.sin(Math.PI * Math.min(1, e / 13)) * (0.4 + q.h3), at[2] + Math.sin(a) * d];
      flake(c, { p, spin: Math.min(e, 13), down: e > 13 ? 1 : -1 }, 0.045 * (1 - smooth(20, 34, e)), q.h2 < 0.4 ? mul(col, 0.7) : mixc(col, ASH_L, q.h3 * 0.7), q);
    }
  }
  /** The dust of what gave way going back up into a hand: the grey coming home. to: a spot, or to(t). */
  function home(c, from, to, t0, t, n = 16, seed = 21, spread = 0.35) {
    if (!c.solid()) return;
    for (let i = 0; i < n; i++) {
      const q = { h1: hash(seed, i), h2: hash(seed + 1, i), h3: hash(seed + 2, i) }, e = (t - t0 - q.h1 * 8) / (11 + 6 * q.h2); if (e < 0 || e > 1) continue;
      const a = add(from, [(q.h1 - 0.5) * 2 * spread, (q.h2 - 0.5) * spread, (q.h3 - 0.5) * 2 * spread]), z = typeof to === 'function' ? to(t) : to, k = e * e * (3 - 2 * e), p = add(lerp(a, z, k), [0, 0.35 * Math.sin(Math.PI * k) * (0.4 + q.h2), 0]);
      flake(c, { p, spin: e * 14, down: -1 }, 0.036 * (1 - 0.5 * k), q.h3 < 0.4 ? ASH_D : q.h3 < 0.75 ? ASH : ASH_L, q);
    }
  }
  /** A low heap of ash, r across, that has settled k of the way. */
  function heap(c, at, r, h, k, seed = 5) {
    if (!c.solid() || k <= 0.01) return;
    const n = Math.ceil(r / 0.09), s = r / n, H = (i, j) => { const d = Math.hypot(i, j) / n; return d >= 1 ? -1 : at[1] + 0.012 + h * k * (1 - d) ** 1.4 * (0.7 + 0.6 * vn3(seed, i * 0.4, 0, j * 0.4)); };
    for (let i = -n; i < n; i++) for (let j = -n; j < n; j++) {
      const y = H(i + 0.5, j + 0.5); if (y < 0 || Math.hypot(i + 0.5, j + 0.5) / n > 0.98 - 0.25 * hash(seed, i * 31 + j) || hash(seed + 2, i * 17 + j) > k * 1.4) continue;
      const dx = H(i + 1.5, j + 0.5) - H(i - 0.5, j + 0.5), dz = H(i + 0.5, j + 1.5) - H(i + 0.5, j - 0.5), nn = norm([-dx / 2 / s, 1, -dz / 2 / s]), h1 = hash(seed + 1, i * 13 + j), p = [at[0] + i * s, y, at[2] + j * s];
      quad3(c, p, add(p, [0, 0, s]), add(p, [s, 0, s]), add(p, [s, 0, 0]), h1 < 0.25 ? ASH_D : h1 < 0.7 ? ASH : ASH_L, litK(c, nn));
    }
  }
  /** Ground that is about to be hit, or be worn: a broken green line on it, filling as it comes (k 0 to 1). pts: a closed outline. */
  function outline(c, pts, k, a = 1) {
    if (c.glow() ? c.daylight > 0.7 : !c.soft()) return;
    const n = Math.floor(pts.length * clamp(k, 0, 1));
    for (let i = 0; i < n; i++) { const p = pts[i], q = pts[(i + 1) % pts.length]; if (hash(83, i) > 0.12) c.ribbon([p, q], 0.09, c.glow() ? VERD_D : VERD_L, 0.75 * a, 0.75 * a); }
  }
  /** An arrow that has been in the air for `gone` (0 to 1) of its life: the feathers go, the shaft browns from the middle, sags and breaks. */
  function arrow(c, tip, dir, age, t, seed = 1) {
    if (!c.solid()) return;
    dir = norm(dir); const M = K.along(dir), n = 9, L = 0.92;
    for (let i = 0; i < n; i++) {
      const u = (i + 0.5) / n, bend = -0.55 * age * age * (Math.abs(u - 0.5) * 2) ** 2, p = add(tip, add(mul(dir, -L * u), [0, bend, 0])), b = age * 1.5 - Math.abs(u - 0.45) * 1.2 + 0.15 * (hash(seed, i) - 0.5);
      const q = { h1: hash(seed, i), h2: hash(seed + 1, i) * 0.8, h3: hash(seed + 2, i), m: hash(seed + 3, i) };
      if (age > 0.9 && hash(seed + 5, i) < (age - 0.9) * 8) continue;
      c.boxM(p, [L / n / 2 * 0.98, 0.026, 0.026], mm(M, rotZ(bend * (u < 0.5 ? -1.4 : 1.4))), b > 0 ? tone('wood', WOOD_D, b * 0.4, q, 0, 0) : WOOD_D, 1);
    }
    c.boxM(add(tip, add(mul(dir, 0.02), [0, -0.55 * age * age, 0])), [0.06, 0.05, 0.05], M, mixc(IRON, RUST, smooth(0.2, 0.7, age)), 1);
    if (age < 0.7) c.boxM(add(tip, mul(dir, -L * 0.94)), [0.09, 0.07 * (1 - age), 0.014], M, mixc([0.92, 0.92, 0.92], ASH_D, age), 1);
  }

  const scenes = [];
  const scene = s => scenes.push(s);
  /** Two hands' worth of the player: grey in the arms, at Level lv with n streaks. */
  const me = (o, lv = 10, n = 7) => Object.assign({ kind: 'hero', grey: { lv, n } }, o);
  /** How a player stands ready: hands open, low, a little away from themselves, as if not to touch anything by mistake. */
  const READY = Object.assign({}, REST, { raiseR: 0.75, raiseL: 0.5, spreadR: 0.22, spreadL: 0.3, bendR: 0.7, bendL: 0.6, legR: 0.28, legL: -0.3, kneeR: 0.3, kneeL: 0.22, lean: 0.06 });
  const MARCH = { raiseR: 1.42, raiseL: 1.36, legR: 0, legL: 0 };
  const HOLD = Object.assign({}, REST, { raiseR: 0.7, bendR: 0.8, spreadR: 0.15, item: -0.72 });
  const POST = built([0.98, 0, 0.11], [2, 13, 4], 0.125, (i, j) => (j === 12 ? "log" : "planks"));
  const pose = (...o) => Object.assign({}, REST, ...o);
  /** Down on one knee with a palm flat on the ground. */
  const PALM = pose({ legR: 1.4, kneeR: 1.5, legL: -0.1, kneeL: 1.5, lean: 1.1, headPitch: -0.75, raiseL: 0.9, bendL: 0.9, spreadL: 0.3, twist: 0.25 });
  const RUN = pose({ lean: 0.3, headPitch: -0.2, raiseR: 0.4, raiseL: 0.4, bendR: 1.4, bendL: 1.4, spreadR: 0.12, spreadL: 0.12 });
  const FLINCH = pose({ raiseR: 0.6, raiseL: 0.6, spreadR: 0.5, spreadL: 0.5, lean: -0.2, headPitch: 0.35, legR: 0.35, legL: -0.25 });
  const KNEES = pose({ legR: 1.4, kneeR: 1.5, legL: -0.2, kneeL: 1.45, lean: 0.35, headPitch: 0.35, raiseR: 0.4, raiseL: 0.5 });
  const FLAT = pose({ tumble: -1.5, raiseR: 0.5, raiseL: 0.8, spreadR: 0.6, spreadL: 0.4, legR: 0.25, kneeR: 0.4, legL: 0.05, kneeL: 0.1 });
  /** The same canvas, drawing everything s times its size about `at` (its feet). */
  function scaled(c, at, s) {
    const p = Object.create(c), T = q => [at[0] + (q[0] - at[0]) * s, at[1] + (q[1] - at[1]) * s, at[2] + (q[2] - at[2]) * s];
    p.cam = [at[0] + (c.cam[0] - at[0]) / s, at[1] + (c.cam[1] - at[1]) / s, at[2] + (c.cam[2] - at[2]) / s];
    p.quad = (a, b, d, e, ...r) => c.quad(T(a), T(b), T(d), T(e), ...r);
    return p;
  }
  const CREEP = rgb(0x55a548), CREEPER = [['head', [0, 22, 0], [4, 4, 4]], ['body', [0, 12, 0], [2, 6, 4]], ['l1', [3, 3, 2], [2, 3, 2]], ['l2', [3, 3, -2], [2, 3, 2]], ['l3', [-3, 3, 2], [2, 3, 2]], ['l4', [-3, 3, -2], [2, 3, 2]]];
  /** A creeper: o: { touches, swell (0 to 1), sag (0 to 1), flash }. */
  function creeper(c, at, yaw, t, o) {
    if (c.soft()) return;
    const W = rotY(-yaw), sw = 1 + 0.16 * (o.swell || 0), base = mixc(CREEP, [1, 1, 1], o.flash || 0), hang = o.sag || 0;
    for (const [id, m, h] of CREEPER) {
      const ctr = P3(...m), M = id === 'head' ? mm(W, rotZ(-0.5 * hang)) : id === 'body' ? mm(W, rotZ(-0.16 * hang)) : W, off = id === 'head' ? P3(1.6 * hang, -1.4 * hang, 0) : ZERO;
      pixels(c, ctr, mul(P3(...h), sw), add(at, mv(W, mul(add(ctr, off), sw))), M, { t, touches: o.touches || [], mat: 'cloth', base, key: 'creeper' + id, paint: (q, f, b) => mul(b, 0.8 + 0.4 * q.h1), floor: 0 });
      if (id === 'head' && c.solid()) for (const [y, z, a, b] of [[1.2, 2, 1, 1], [1.2, -2, 1, 1], [-1, 0, 1.4, 1], [-2.6, 1.5, 0.9, 0.6], [-2.6, -1.5, 0.9, 0.6]]) { const q = (yy, zz) => add(add(at, mv(W, mul(add(ctr, off), sw))), mv(M, mul(P3(4.06, yy, zz), sw))); quad3(c, q(y - a, z - b), q(y - a, z + b), q(y + a, z + b), q(y + a, z - b), [0.05, 0.07, 0.05], 0.8); }
    }
  }
  const ROADSIDE = meadow(420, -22, 18, -5, 4, 9).filter(([x, z]) => Math.abs(z) > 0.2);
  const FULL = { helmet: true, chest: true, legs: true };

  // ---------------------------------------------------------------- 1. the grey
  scene({
    id: 'grey', name: 'The Grey', kind: 'Your hands, and what is in them', length: 150, night: false,
    options: [{ key: 'lv', label: 'Level', values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']], start: 1 }],
    camFor: o => ({ target: [0.35, o.lv >= 20 ? 1.34 : 1.2, 0], yaw: -Math.PI / 2 + 0.72, pitch: 0.12, dist: 3.5 }),
    about: 'Grey comes up from your fingertips in streaks, cracked like dry earth. Each streak is one touch. Lay a hand on something and a streak runs down into the print; when that thing gives way, its dust flies home and the streak is back. Nothing glows. You can count what you have left by looking down.',
    beats: [[0, 'Grey comes up from the fingertips, a streak at a time'], [56, 'You lay a hand on an old gatepost'], [64, 'One streak runs down your arm and into the print'], [74, 'The edge goes out from it by itself'], [104, 'You knock on it: it gives way'], [112, 'The dust flies home, and the streak is back']],
    build: ['Levels 1, 10, 20 and 30: the wrist (4 streaks), the elbow (6), the shoulder with grey at the temples (8), the collarbones and neck (10).', 'The streaks are drawn on the skin and the sleeve, pixel by pixel, never as a floating thing. In first person they are on both hands.', 'The ring gauge at the top left shows the same count.'],
    draw(c, t) {
      const lv = this.opt.lv, max = { 1: 4, 10: 6, 20: 8, 30: 10 }[lv], full = max * clamp((t - 4) / 44, 0, 1), n = u => full - smooth(62, 74, u) + smooth(116, 128, u);
      const at = [0.98, 1.2, 0.36], T = touch(at, 64, 0.03, { n: [-1, 0, 0], u: UP });
      const post = POST; cubes(c, post, t, { touches: [T], drop: v => 104 + dist(v.r, at) * 9 + v.h1 * 3, push: [0.05, 0.02, 0], sweep: 60 });
      knock(c, at, [-1, 0.2, 0], 104, t, 0.9);
      const up = { raiseR: 1.0, raiseL: 0.95, spreadR: 0.05, spreadL: 0.05, bendR: 1.05, bendL: 1.1, headPitch: 0.42, legR: 0.12, legL: -0.12 };
      const A = me({ at: [0, 0, 0], yaw: 0, idle: true, keys: [[0, up], [48, up], [62, Object.assign({}, READY, { toR: at, kR: 1, lean: 0.12, headPitch: 0.1, raiseL: 0.3 })], [92, Object.assign({}, READY, { toR: at, kR: 1, lean: 0.12, raiseL: 0.3 })], [99, Object.assign({}, READY, { raiseR: 1.5, bendR: 1.2, lean: 0, twist: 0.15 })], [104, Object.assign({}, READY, { toR: at, kR: 1, lean: 0.16 })], [112, Object.assign({}, up, { raiseL: 0.3, bendL: 0.5 })], [150, Object.assign({}, up, { raiseL: 0.3, bendL: 0.5 })]] }, lv, n(t));
      const R = person(c, A, t);
      if (R) home(c, [1.05, 0.5, 0.36], R.handR, 110, t, 18, 21, 0.3);
    },
  });

  // ---------------------------------------------------------------- 2. the rule
  scene({
    id: 'onetouch', name: 'One Touch', kind: 'The rule the whole power is made of', length: 210, night: false,
    cam: { target: [0.75, 0.98, 0], yaw: -Math.PI / 2 + 0.34, pitch: 0.13, dist: 5.3 },
    about: 'What you touch goes on getting old after you let go: from where your hand was, over the whole thing, and onto whatever it is touching. It does no harm by itself. But old things break when they are hit.',
    beats: [[0, 'Three soldiers. Two stand close, one stands apart'], [16, 'One hand, laid on the first one\'s breastplate'], [26, 'You let go. The green edge goes on without you; what it leaves is rust'], [60, 'The two are touching, so it goes on over the second'], [112, 'It never reaches the third: nothing joins them. With nothing new left, the edge goes grey and dies'], [140, 'Nobody is hurt yet. They are only old'], [150, 'One knock'], [154, 'and everything old gives way, all down the line']],
    build: ['One edge per touch, held by the server as a list of what it has reached and when: places on a body, whole blocks. The drawing works out the pixels.', 'An edge that finds nothing new for 5 seconds dies. What is old stays old for 10 more.', 'The print stays on the thing for as long as it is old.'],
    draw(c, t) {
      const Ta = laid('chest', 20, 0.024), Tb = touch(P3(2.9, 17, 0), Ta.when(0.42), 0.024, { max: 1.75 });
      Ta.max = 1.75; Ta.dies = Tb.dies;
      const K0 = 152, from = P3(2.9, 18, 0), g = (d, s) => ({ t: K0 + d, from, dir: [1, 0.2, 0], speed: s || 0.05, sweep: 60 });
      person(c, me({ yaw: 0, path: [[0, [-2.3, 0, 0.1]], [15, [-0.92, 0, 0.1]], [28, [-0.92, 0, 0.1]], [48, [-1.75, 0, 0.3]], [138, [-1.75, 0, 0.3]], [149, [-0.95, 0, 0.1]], [160, [-1.0, 0, 0.1]], [180, [-1.3, 0, 0.2]]], step: true, idle: true,
        keys: [[0, READY], [10, READY], [18, Object.assign({}, READY, { toR: [-0.2, 1.14, 0.05], kR: 1, lean: 0.12, twist: 0.2 })], [26, Object.assign({}, READY, { toR: [-0.2, 1.14, 0.05], kR: 1, lean: 0.12, twist: 0.2 })], [36, READY], [60, Object.assign({}, REST, { raiseR: 0.3, raiseL: 0.3 })], [138, REST], [147, Object.assign({}, READY, { raiseR: 1.2, bendR: 1.7, twist: -0.35, lean: -0.05 })], [K0, Object.assign({}, READY, { toR: [-0.22, 1.1, 0.02], kR: 1, lean: 0.22, twist: 0.4 })], [160, Object.assign({}, READY, { toR: [-0.3, 1.1, 0.02], kR: 0.8, lean: 0.15, twist: 0.3 })], [178, REST]] }, 10, u => 6 - smooth(18, 26, u) + smooth(168, 180, u)), t);
      const stand = Object.assign({}, HOLD, { raiseL: 0.2 }), shocked = Object.assign({}, REST, { raiseR: 0.5, raiseL: 0.5, spreadR: 0.5, spreadL: 0.5, lean: -0.18, headPitch: 0.35, legR: 0.35, legL: -0.25 }), down = Object.assign({}, REST, { legR: 1.45, kneeR: 1.5, legL: -0.2, kneeL: 1.45, lean: 0.35, headPitch: 0.3, raiseR: 0.4, raiseL: 0.5 });
      person(c, { kind: 'guard', lefty: true, at: [0, 0, 0], yaw: Math.PI, seed: 1, idle: true, armour: FULL, hold: 'sword', touches: [Ta], hurt: [K0], path: [[0, [0, 0, 0]], [K0, [0, 0, 0]], [K0 + 8, [0.12, 0, 0]]], gone: { chest: g(0), hold: g(2), legs: g(3), head: g(3) }, keys: [[0, stand], [30, stand], [40, Object.assign({}, stand, { headPitch: 0.5, raiseL: 0.7, bendL: 1.4 })], [100, Object.assign({}, stand, { headPitch: 0.3 })], [K0, stand], [K0 + 6, shocked], [K0 + 22, down]] }, t);
      person(c, { kind: 'guard', lefty: true, at: [0.82, 0, -0.04], yaw: Math.PI, seed: 4, idle: true, armour: FULL, hold: 'sword', touches: [Tb], hurt: [K0 + 5], path: [[0, [0.82, 0, -0.04]], [K0 + 4, [0.82, 0, -0.04]], [K0 + 14, [1.05, 0, -0.04]]], gone: { chest: g(5), hold: g(7), legs: g(8), head: g(8) }, keys: [[0, stand], [K0 + 4, stand], [K0 + 11, shocked], [K0 + 28, Object.assign({}, down, { raiseL: 1 })]] }, t);
      person(c, { kind: 'guard', lefty: true, at: [2.7, 0, -0.1], yaw: Math.PI, seed: 7, idle: true, armour: FULL, hold: 'sword', keys: [[0, stand], [K0 + 8, stand], [K0 + 18, Object.assign({}, stand, { lean: -0.12, headPitch: 0.15, raiseL: 0.8, bendL: 0.9, legL: -0.4 })]] }, t);
      knock(c, [-0.2, 1.08, 0.02], [-1, 0.2, 0], K0, t, 1.2); skirt(c, [0.1, 0, 0], K0 + 8, t, 1.3, 30, RUST); skirt(c, [1.0, 0, 0], K0 + 13, t, 1.2, 26, RUST);
    },
  });

  // ---------------------------------------------------------------- 3. piece by piece
  {
    const WHERE = {
      hold: { p: [-0.42, 1.0, 0.36], say: ['You catch its hand', 'The sword goes brown from the grip up', 'It breaks across the first thing it hits'] },
      head: { p: [-0.29, 1.8, 0], say: ['A palm on the brow', 'The helmet rusts shut round its eyes: it can\'t see past a few steps', 'Knocked, it drops off in pieces and leaves it dazed'] },
      chest: { p: [-0.2, 1.12, 0], say: ['A palm on the breastplate', 'The plate goes to rust and stops nothing', 'The next blow lands on nothing but a shirt'] },
      legs: { p: [-0.18, 0.56, -0.1], say: ['Low, on the thigh', 'The greaves seize and the knees go stiff: it can\'t run or jump', 'Kicked, the leg goes from under it'] },
    };
    scene({
      id: 'pieces', name: 'Piece by Piece', kind: 'Where you touch is what goes first', length: 130, night: false,
      options: [{ key: 'on', label: 'On', values: [['hold', 'The hand'], ['head', 'The head'], ['chest', 'The chest'], ['legs', 'The legs']] }, { key: 'gear', label: 'Foe', values: [['yes', 'A soldier'], ['no', 'Nothing to rust']] }],
      cam: { target: [-0.25, 0.98, 0], yaw: -Math.PI / 2 + 0.62, pitch: 0.12, dist: 3.7 },
      about: 'Every body has four places: what it holds, its head, its chest and its legs. The one you touch goes first, and each one takes something different away. A foe with no armour has the same four places; they go stiff and brown instead of rusty, like a leaf in winter.',
      beatsFor: o => { const s = WHERE[o.on].say, bare = o.gear === 'no', alt = { hold: ['You catch its hand', 'The arm goes stiff and brown: its blows land at half', 'Struck, it drops to its side and stays there'], head: ['A palm on the brow', 'Its sight goes dim: it can\'t see past a few steps', 'Knocked, it reels'], chest: ['A palm on the chest', 'Brown and papery, and nothing holds the next blow off', 'It folds round it'], legs: ['Low, on the thigh', 'The knees go stiff: it can\'t run or jump', 'Kicked, the leg goes from under it'] }[o.on]; return [[0, bare ? 'No armour, no weapon' : 'Armoured from head to foot'], [18, bare ? alt[0] : s[0]], [34, bare ? alt[1] : s[1]], [82, bare ? alt[2] : s[2]]]; },
      beats: [],
      build: ['Aiming picks the place; with no aim it is the chest. A boss has its own four places, named on its page, and each takes three times as long.', 'Armour on a place has to go before what is under it.'],
      draw(c, t) {
        const o = this.opt, W = WHERE[o.on], bare = o.gear === 'no', T = laid(o.on === 'legs' ? [P3(2.8, 8.6, 2), [1, 0, 0], UP] : o.on === 'hold' ? [P3(2.1, 13.2, -6), [1, 0, 0], UP] : o.on, 22, 0.02, { max: 0.62 }), K0 = 84;
        const p = W.p, low = o.on === 'legs', hitWith = low ? { legR: 1.05, kneeR: 0.05, lean: -0.3, raiseR: 0.6, raiseL: 0.9, kneeL: 0.25 } : { toR: p, kR: 1, lean: 0.24, twist: 0.42 };
        person(c, me({ yaw: 0, path: [[0, [-2.1, 0, -0.3]], [18, [-0.96, 0, -0.34]], [32, [-0.96, 0, -0.34]], [46, [-1.75, 0, -0.5]], [72, [-1.75, 0, -0.5]], [82, [-0.98, 0, -0.34]], [94, [-1.0, 0, -0.34]], [112, [-1.45, 0, -0.5]]], step: true, idle: true,
          keys: [[0, READY], [12, READY], [20, Object.assign({}, READY, { toR: p, kR: 1, lean: low ? 0.5 : 0.16, twist: 0.2, kneeR: low ? 0.7 : 0.3, kneeL: low ? 0.8 : 0.22, legR: low ? 0.6 : 0.28 })], [30, Object.assign({}, READY, { toR: p, kR: 1, lean: low ? 0.5 : 0.16, twist: 0.2, kneeR: low ? 0.7 : 0.3, kneeL: low ? 0.8 : 0.22, legR: low ? 0.6 : 0.28 })], [42, READY], [70, READY], [79, Object.assign({}, READY, low ? { legR: 0.5, kneeR: 1.5, lean: -0.1 } : { raiseR: 1.2, bendR: 1.7, twist: -0.35, lean: -0.05 })], [K0, Object.assign({}, READY, hitWith)], [92, Object.assign({}, READY, hitWith)], [106, READY]] }, 10, u => 6 - smooth(20, 28, u) + smooth(100, 110, u)), t);
        const base = bare ? Object.assign({}, MARCH, { raiseR: 1.1, raiseL: 1.0, bendR: 0.3, bendL: 0.3 }) : Object.assign({}, HOLD, { raiseL: 0.2 });
        const after = { hold: { raiseR: 0.05, bendR: 0.1, lean: 0.1, side: 0.12, headPitch: 0.4 }, head: { headPitch: -0.2, lean: -0.22, raiseR: 0.9, raiseL: 1.2, bendR: 1.6, bendL: 1.8, side: 0.12 }, chest: { lean: 0.6, headPitch: 0.2, raiseR: 0.6, raiseL: 0.7, bendR: 1.4, bendL: 1.4, legR: 0.35, legL: -0.3, kneeR: 0.5, kneeL: 0.4 }, legs: { legR: -0.1, kneeR: 1.6, legL: 1.35, kneeL: 1.45, lean: 0.3, raiseR: 0.5, raiseL: 0.8 } }[o.on];
        const g = { t: K0, from: o.on === 'hold' ? P3(9, 12.6, -6) : T.at, dir: [1, 0.15, 0], speed: 0.05, sweep: 60 };
        person(c, { kind: bare ? 'zombie' : 'guard', yaw: Math.PI - 0.12, seed: 2, lefty: true, idle: true, armour: bare ? null : FULL, hold: bare ? null : 'sword', touches: [T], hurt: [K0], path: [[0, [0, 0, 0]], [K0, [0, 0, 0]], [K0 + 8, [low || o.on === 'hold' ? 0.05 : 0.3, 0, 0]]], gone: { [o.on]: g }, keys: [[0, base], [K0, base], [K0 + 8, Object.assign({}, base, after)], [K0 + 26, Object.assign({}, base, after, o.on === 'head' ? { side: -0.14, headPitch: 0.3 } : {})]] }, t);
        knock(c, add(p, [0.05, 0, 0]), [-1, 0.25, 0], K0, t, 1);
        skirt(c, [0.1, 0, 0], K0 + 9, t, 0.9, bare ? 12 : 24, bare ? LEAF : RUST);
      },
    });
  }

  // ---------------------------------------------------------------- 4. Handprint
  const all = (t, from, dir, speed = 0.05, more) => { const g = Object.assign({ t, from, dir, speed, sweep: 60 }, more); return { hold: Object.assign({}, g, { t: t + 2 }), head: Object.assign({}, g, { t: t + 2 }), chest: g, legs: Object.assign({}, g, { t: t + 3 }) }; };
  const RANKS = [-1.7, -0.45, 0.8, 2.05];
  scene({
    id: 'handprint', name: 'Handprint', kind: 'Core move · Level 1', length: 130, night: false,
    options: [{ key: 'how', label: 'How', values: [['hold', 'Hold on'], ['air', 'Over its head'], ['run', 'On the run'], ['sneak', 'Unnoticed']] }],
    camFor: o => o.how === 'run' ? { target: [0.2, 1.0, -0.5], yaw: -Math.PI / 2 + 0.16, pitch: 0.16, dist: 5.6 } : o.how === 'air' ? { target: [0, 1.5, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.08, dist: 5.8 } : { target: [0, 1.0, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.1, dist: 4.3 },
    about: 'Lay a hand on it. That is the whole move, and everything else in this power starts with it. Hold on, and the edge runs three times as fast for as long as your palm stays there. In the air you go over its head with a hand on each shoulder. Running, you trail your hand along a line of them. Sneaking, it doesn\'t feel a thing.',
    beats: [],
    beatsFor: o => ({
      hold: [[0, 'An iron-clad soldier'], [16, 'You catch its arm and lay a palm on the plate, and you don\'t let go'], [26, 'The edge runs three times as fast while your hand is on it'], [58, 'Rusted from head to foot in a second and a half'], [72, 'You let go and push']],
      air: [[0, 'You run at it and jump'], [24, 'A hand on each shoulder, over the top'], [40, 'Two prints, two edges, and you are behind it'], [80, 'They meet in the middle'], [92, 'One tap in the back']],
      run: [[0, 'Four in a row'], [14, 'You run along the line with your hand trailing'], [44, 'Four prints'], [70, 'and four edges, and you have gone'], [104, 'They try to follow']],
      sneak: [[0, 'It is looking the other way'], [30, 'Two fingers on its back. It doesn\'t feel them'], [44, 'You go'], [84, 'It hears something, and turns to look'], [92, 'and comes apart at the knees']],
    })[o.how],
    build: ['Reach: 3 blocks, with one short step if it needs it. A print lands on the place you aim at.', 'Each press is one streak, whatever the number of prints: On the run is one streak for up to four foes.', 'Unnoticed: monsters don\'t wake or turn; other players feel it as a cold spot, and see it on themselves.'],
    draw(c, t) {
      const how = this.opt.how;
      if (how === 'hold') {
        const p = [-0.2, 1.12, -0.12], T = laid('chest', 20, u => 0.036 + 0 * u), g = all(76, P3(2.9, 18, 0), [1, 0.1, 0], 0.06), kept = pose({ toL: p, kL: 1, kR: 1, lean: 0.18, twist: -0.1, legR: 0.35, legL: -0.35, kneeR: 0.35, kneeL: 0.2 });
        const w = Math.sin(t * 0.9) * smooth(24, 30, t) * (1 - smooth(50, 64, t)) * 0.12;
        const F = person(c, { kind: 'guard', at: [0, 0, 0], yaw: Math.PI, lefty: true, seed: 3, armour: FULL, hold: 'sword', touches: [T], hurt: [76], path: [[0, [0, 0, 0]], [76, [0, 0, 0]], [86, [0.5, 0, 0]]], gone: g, keys: [[0, HOLD], [18, HOLD], [24, pose({ raiseR: 1.15, bendR: 0.9, spreadR: 0.55, raiseL: 0.7, twist: w * 2, lean: -0.1 + w, side: w, item: 0.3 })], [60, pose({ raiseR: 1.0, bendR: 0.7, spreadR: 0.55, raiseL: 0.5, twist: w, lean: 0.1, item: 0.3 })], [76, pose({ raiseR: 0.5, bendR: 0.6, spreadR: 0.5, raiseL: 0.5, item: 0 })], [82, FLINCH], [98, KNEES]] }, t);
        if (F) kept.toR = add(F.handL, [-0.04, 0.05, 0.02]);
        person(c, me({ yaw: 0, step: true, path: [[0, [-2.2, 0, 0]], [18, [-0.95, 0, 0]], [72, [-0.95, 0, 0]], [76, [-0.86, 0, 0]], [98, [-1.1, 0, 0]]], keys: [[0, READY], [12, READY], [20, kept], [68, kept], [73, pose({ raiseR: 1.2, bendR: 1.7, raiseL: 1.2, bendL: 1.7, lean: -0.05 })], [77, pose({ toR: [-0.1, 1.15, 0.1], kR: 1, toL: [-0.1, 1.15, -0.12], kL: 1, lean: 0.3, legR: 0.45, kneeR: 0.4, legL: -0.4 })], [84, pose({ toR: [-0.1, 1.15, 0.1], kR: 1, toL: [-0.1, 1.15, -0.12], kL: 1, lean: 0.24, legR: 0.45, kneeR: 0.4, legL: -0.4 })], [102, READY]] }, 10, u => 6 - smooth(18, 26, u)), t);
        knock(c, [-0.15, 1.1, 0], [-1, 0.2, 0], 76, t, 1.2); skirt(c, [0.35, 0, 0], 86, t, 1.3, 34, RUST);
      } else if (how === 'air') {
        const a = laid('shoulderR', 26, 0.02), b = laid('shoulderL', 26, 0.02, { flip: true }), g = all(96, P3(-2.9, 18, 0), [-1, 0.1, 0], 0.06), sh = [[0, 1.5, -0.33], [0, 1.5, 0.33]];
        person(c, { kind: 'guard', at: [0, 0, 0], yaw: Math.PI, seed: 3, idle: true, armour: FULL, hold: 'sword', touches: [a, b], hurt: [96], turn: [[0, Math.PI], [50, Math.PI], [74, Math.PI + 1.1]], gone: g, path: [[0, [0, 0, 0]], [96, [0, 0, 0]], [106, [-0.25, 0, 0.1]]], keys: [[0, HOLD], [21, HOLD], [26, pose({ raiseR: 0.7, bendR: 0.8, kneeR: 0.7, kneeL: 0.7, legR: 0.45, legL: 0.35, headPitch: 0.35, item: -1.2 })], [44, pose({ raiseR: 1.8, bendR: 0.6, item: -0.6, headPitch: -0.3 })], [74, HOLD], [96, HOLD], [102, FLINCH], [118, KNEES]] }, t);
        const tum = 1.15 * smooth(13, 22, t) * (1 - smooth(27, 36, t)), hip = flown([[0, [-4.2, 0.7, 0]], [13, [-1.75, 0.74, 0]], [23, [-0.62, 1.95, 0]], [28, [-0.05, 2.3, 0]], [34, [0.75, 2.05, 0]], [42, [1.55, 0.72, 0]]], t);
        const flying = t > 13 && t < 42;
        person(c, me({ move: u => t < 13 ? { pos: [hip[0], 0, 0], pose: pose(RUN, { raiseR: 1.2 * Math.sin(u * 0.75), raiseL: -1.2 * Math.sin(u * 0.75), legR: -1.0 * Math.sin(u * 0.75), legL: 1.0 * Math.sin(u * 0.75), kneeR: 0.7, kneeL: 0.7 }), yaw: 0 }
          : flying ? { hip, yaw: Math.PI * smooth(28, 40, t), pose: pose({ air: true, tumble: tum, headPitch: 0.2, raiseR: 1.3, raiseL: 1.3, spreadR: 0.35, spreadL: 0.35, bendR: 0.1, bendL: 0.1, toR: sh[1], toL: sh[0], kR: fade(t - 19, 4, 5, 3), kL: fade(t - 19, 4, 5, 3), legR: 0.9 * smooth(14, 26, t), legL: 0.9 * smooth(14, 26, t), splayR: 0.95 * fade(t - 17, 6, 6, 8), splayL: 0.95 * fade(t - 17, 6, 6, 8), kneeR: 0.25 + 0.9 * smooth(30, 38, t), kneeL: 0.25 + 0.9 * smooth(30, 38, t) }) }
          : { pos: way([[42, [1.55, 0, 0]], [84, [1.55, 0, 0]], [94, [0.95, 0, 0]], [116, [1.2, 0, 0]]], t), yaw: Math.PI, pose: track([[42, pose({ legR: 0.9, kneeR: 1.5, legL: 0.5, kneeL: 1.5, lean: 0.5, raiseR: 0.6, raiseL: 0.6, spreadR: 0.7, spreadL: 0.7 })], [54, READY], [84, READY], [92, pose({ raiseR: 1.3, bendR: 1.5, twist: -0.3 })], [96, pose({ toR: [0.22, 1.2, 0], kR: 1, lean: 0.18, twist: 0.35 })], [103, pose({ toR: [0.22, 1.2, 0], kR: 1, lean: 0.16, twist: 0.35 })], [118, READY]], t) } }, 10, u => 6 - smooth(25, 32, u)), t);
        skirt(c, [1.5, 0, 0], 42, t, 0.8, 14, DIRT); knock(c, [0.2, 1.2, 0], [1, 0.2, 0], 96, t, 1.1); skirt(c, [-0.1, 0, 0], 105, t, 1.3, 34, RUST);
      } else if (how === 'run') {
        const x = u => mixN(-4.4, 5.2, clamp((u - 2) / 56, 0, 1)), when = X => 2 + (X + 4.4) / 9.6 * 56, y = 1.1;
        RANKS.forEach((X, i) => {
          const T = laid([P3(2.9, 18.4, 0), [1, 0, 0], UP], when(X), 0.018), k = i === 1 ? 'zombie' : 'guard', s = i * 3 + 1, soldier = k === 'guard', fall = 104 + i * 3;
          person(c, { kind: k, at: [X, 0, -0.98], turn: [[0, Math.PI / 2], [when(X) + 4, Math.PI / 2], [when(X) + 18, Math.PI / 2 - 1.1]], seed: s, idle: true, lefty: i % 2 === 0, armour: soldier ? (i === 3 ? { chest: true, legs: true } : FULL) : null, hold: soldier ? 'sword' : null, touches: [T], gone: soldier ? { legs: { t: fall, dir: [0, 0, 0], speed: 0.02, sweep: 60 } } : null, path: [[0, [X, 0, -0.98]], [98, [X, 0, -0.98]], [fall + 6, [X + 0.5, 0, -0.85]]],
            keys: [[0, soldier ? HOLD : pose(MARCH)], [when(X), soldier ? HOLD : pose(MARCH)], [when(X) + 5, pose({ lean: -0.16, raiseR: 0.7, raiseL: 0.7, item: -1.2 })], [when(X) + 24, soldier ? HOLD : pose(MARCH)], [96, soldier ? HOLD : pose(MARCH)], [fall, soldier ? pose(HOLD, { legR: 0.5, legL: -0.5, lean: 0.2 }) : pose(MARCH, { legR: 0.5, legL: -0.4 })], [fall + 12, soldier ? pose(KNEES, { lean: 0.8, raiseR: 1.4, raiseL: 1.4 }) : pose(MARCH, { legR: 0.3, legL: -0.4, lean: 0.35, kneeR: 0.5, kneeL: 0.5 })]] }, t);
        });
        const X = x(t), s = Math.sin(t * 0.62);
        person(c, me({ move: () => ({ pos: [X, 0.06 * Math.abs(Math.cos(t * 0.62)), 0], yaw: 0, pose: pose(RUN, { air: true, raiseR: 0.4 + 1.1 * s, legR: -0.95 * s, legL: 0.95 * s, kneeR: 0.5 + 0.7 * Math.max(0, s), kneeL: 0.5 + 0.7 * Math.max(0, -s), toL: [X - 0.02, y, -0.74], kL: smooth(8, 13, t) * (1 - smooth(when(2.05) + 2, when(2.05) + 8, t)), twist: -0.35, headYaw: -0.4 }) }) }, 10, u => 6 - smooth(14, 22, u)), t);
      } else {
        const T = laid([P3(-2.9, 19, 1), [-1, 0, 0], UP], 32, 0.021), g = all(98, P3(0, 8, 0), [0.2, 0, 0], 0.02), creep = pose({ lean: 0.42, headPitch: -0.3, kneeR: 0.7, kneeL: 0.7, legR: 0.5, legL: 0.1, raiseR: 0.9, raiseL: 0.7, bendR: 1.2, bendL: 1.1 });
        person(c, { kind: 'guard', at: [0, 0, 0], turn: [[0, 0], [82, 0], [96, Math.PI * 0.72]], lefty: false, seed: 5, idle: true, armour: FULL, hold: 'sword', touches: [T], gone: { legs: g.legs, chest: Object.assign({}, g.chest, { t: 105 }), head: Object.assign({}, g.head, { t: 110 }) }, keys: [[0, HOLD], [44, HOLD], [54, pose(HOLD, { headYaw: 0.3 })], [66, HOLD], [96, HOLD], [101, pose(HOLD, { raiseL: 0.9, spreadL: 0.9, spreadR: 0.6, kneeR: 0.6, kneeL: 0.6, legR: 0.4, legL: 0.3 })], [116, pose(KNEES, { raiseR: 0.2, headPitch: 0.6, item: -0.4 })]] }, t);
        person(c, me({ yaw: 0, step: 0.7, path: [[0, [-2.6, 0, 0.15]], [26, [-0.98, 0, 0.1]], [40, [-0.98, 0, 0.1]], [74, [-2.1, 0, -0.9]]], keys: [[0, creep], [24, creep], [32, pose(creep, { toR: [-0.2, 1.17, 0.06], kR: 1 })], [38, pose(creep, { toR: [-0.2, 1.17, 0.06], kR: 1 })], [46, creep], [78, pose(creep, { lean: 0.2, kneeR: 0.3, kneeL: 0.3, legR: 0.2, legL: -0.1 })], [96, READY]] }, 10, u => 6 - smooth(30, 38, u)), t);
        skirt(c, [0.05, 0, 0], 108, t, 1.1, 30, RUST);
      }
    },
  });

  // ---------------------------------------------------------------- 5. Bare Hand
  scene({
    id: 'barehand', name: 'Bare Hand', kind: 'Core move · Level 1', length: 120, night: false,
    options: [{ key: 'how', label: 'What comes', values: [['blade', 'A blade'], ['shots', 'Arrows'], ['fall', 'The ground']] }],
    camFor: o => o.how === 'shots' ? { target: [0.95, 1.0, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.12, dist: 4.9 } : o.how === 'fall' ? { target: [0, 1.9, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.16, dist: 6.6 } : { target: [-0.35, 1.15, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.07, dist: 3.9 },
    about: 'Nothing old can hurt you, so let it come to your hand. Put your palm up at the right moment and the blade goes brown in it and snaps. Hold both hands up and arrows reach you old: the feathers go, the shaft sags, and they drop at your feet. Falling, you put your hands out and the ground goes to powder under them.',
    beats: [],
    beatsFor: o => ({
      blade: [[0, 'A blow coming down'], [22, 'You put up a bare hand, and it stops'], [28, 'From your palm to the hilt'], [52, 'You close your fingers'], [66, 'It looks at what is left']],
      shots: [[0, 'Two archers'], [18, 'Both palms up'], [34, 'Four blocks out, every arrow starts to go'], [60, 'The feathers go first, then the shaft sags, then it breaks'], [96, 'They drop at your feet']],
      fall: [[0, 'A long way down'], [16, 'You put your hands out'], [27, 'The ground is powder before you hit it'], [44, 'A soft hole, and you get up']],
    })[o.how],
    build: ['Tap: a window of about half a second. Caught, the weapon is out of the fight for 10 seconds (a player gets it back whole).', 'Hold: a steady drain. It takes arrows, thrown things, TaCZ rounds and mob shots; fire, light and magic aren\'t things, and still hurt.', 'Heavy blows (a ravager, a boss\'s slam) are caught at half: you slide back, and it still leaves with a print.'],
    draw(c, t) {
      const how = this.opt.how;
      if (how === 'blade') {
        const T = touch(P3(12.5, 12.6, -6), 22, 0.036, { max: 0.95 }), up = pose({ raiseR: 2.5, bendR: 0.5, item: 0.1, raiseL: 0.6, lean: -0.12, twist: -0.3, legR: -0.3, legL: 0.4 }), dn = pose({ raiseR: 1.35, bendR: 0.42, item: -0.72, raiseL: 0.4, lean: 0.12, twist: 0.15, legR: 0.35, kneeR: 0.35, legL: -0.35 });
        const G = { kind: 'guard', lefty: true, seed: 2, yaw: Math.PI, armour: { chest: true, legs: true }, hold: 'sword', touches: [T], gone: { hold: { t: 53, from: P3(12.5, 12.6, -6), dir: [0.2, 0.3, 0.2], speed: 0.03, sweep: 60 } }, path: [[0, [1.15, 0, 0]], [14, [1.0, 0, 0]], [22, [0.55, 0, 0]], [56, [0.55, 0, 0]], [70, [0.95, 0, 0]]], step: true,
          keys: [[0, HOLD], [12, up], [16, up], [22, dn], [30, pose(dn, { lean: 0.2 })], [46, pose(dn, { lean: -0.04, legR: 0.5 })], [53, pose(dn, { lean: -0.1 })], [60, pose({ raiseR: 1.2, bendR: 1.0, item: -0.7, lean: -0.14, headPitch: 0.4 })], [100, pose({ raiseR: 1.2, bendR: 1.0, item: -0.7, headPitch: 0.45, raiseL: 0.8, bendL: 1.2, twist: 0.2 })]] };
        const R = person(c, G, t), on = R ? onBone(R.itemL, P3(12.5, 12.6, -6)) : [0, 1.6, 0], hold = [on[0] - 0.05, on[1], on[2]];
        const catchIt = pose({ toR: hold, kR: 1, raiseL: 0.2, bendL: 0.3, lean: -0.04, legR: 0.3, kneeR: 0.35, legL: -0.38, kneeL: 0.2, twist: 0.12, headPitch: -0.25 });
        const F = person(c, me({ yaw: 0, path: [[0, [-0.85, 0, 0.1]], [18, [-0.68, 0, 0.1]], [24, [-0.76, 0, 0.1]]], idle: true, keys: [[0, READY], [12, READY], [20, catchIt], [54, catchIt], [57, pose(catchIt, { kR: 0.5, raiseR: 1.7, bendR: 0.6 })], [72, pose({ raiseR: 1.0, bendR: 1.3, headPitch: 0.1 })], [92, READY]] }, 10, u => 6 - smooth(22, 30, u) + smooth(66, 76, u)), t);
        knock(c, on, [-0.6, 0.6, 0.4], 22, t, 0.7); if (F) home(c, on, F.handR, 56, t, 14, 21, 0.3);
      } else if (how === 'shots') {
        const both = pose({ raiseR: 1.62, raiseL: 1.62, bendR: 0.12, bendL: 0.12, spreadR: 0.12, spreadL: 0.12, lean: 0.06, legR: 0.35, legL: -0.35, kneeR: 0.3 });
        person(c, me({ at: [-1.5, 0, 0], yaw: 0, idle: true, keys: [[0, READY], [10, READY], [18, both], [98, both], [112, READY]] }, 10, u => 6 - 2.5 * smooth(18, 98, u)), t);
        const draw = 9, shoot = [22, 34, 46, 58, 70, 82];
        [[3.7, -0.75, 0], [3.95, 0.45, 1]].forEach(([x, z, k]) => { const mine = shoot.filter((s, i) => i % 2 === k), pull = Math.max(...mine.map(s => t < s ? smooth(s - draw, s - 1, t) : 1 - smooth(s, s + 2, t)).concat(0).map((v, i) => (i < mine.length && (t > mine[i] + 2 || t < mine[i] - draw) ? 0 : v))); person(c, { kind: 'skeleton', lefty: true, at: [x, 0, z], yaw: Math.PI, seed: k * 4, idle: true, hold: 'bow', keys: [[0, pose({ raiseR: 1.5, bendR: 0, item: -0.3, raiseL: 1.45, bendL: 0.3 + 1.6 * pull, swingL: 0.5, twist: 0.4 * pull })]] }, t); });
        shoot.forEach((s, i) => {
          const z0 = i % 2 ? 0.45 : -0.75, x0 = 3.2, stop = -0.95 + 0.7 * hash(4, i), e = t - s; if (e < 0) return;
          const v = 0.3, x = x0 - v * e, age = clamp((2.0 - x) / 2.7, 0, 1), z = mixN(z0, 0.25 * (hash(5, i) - 0.5), clamp(e * v / 4, 0, 1)), fall = 1.1 * age * age;
          if (x > stop) arrow(c, [x, 1.38 - fall, z], [-1, -0.75 * age * age, 0], age, t, 30 + i);
          else { const e2 = e - (x0 - stop) / v; for (let j = 0; j < 13; j++) { const q = { h1: hash(40 + i, j), h2: hash(41 + i, j), h3: hash(42 + i, j) }; flake(c, fallen([stop + 0.07 * j, 0.36 - 0.02 * j, z], [-0.05 * q.h1, 0.02, 0.05 * (q.h3 - 0.5)], e2, q), 0.05, mul(j < 2 ? RUST : q.h2 < 0.5 ? LEAF : ASH, 0.72), q); } }
        });
      } else {
        const T = touch([0, 0, 0], 20, 0.12, { max: 1.35 }), y = 4.5 * (1 - (t / 30) ** 2), land = 30, dip = (x, z) => -0.24 * smooth(26, 33, t) * (1 - smooth(0.25, 1.05, Math.hypot(x, z)));
        tufts(c, meadow(34, -3, 3, -3, 2.6, 3).filter(([x, z]) => Math.hypot(x, z) > 0.4), [T], t); soil(c, [T], t, { s: 0.1, y: 0.02, dip: (x, z) => 0.03 + Math.max(-0.02, dip(x, z)) });
        const yy = Math.max(0, y), sink = 0;
        const fallP = pose({ air: true, tumble: 0.35, raiseR: 2.4, raiseL: 2.4, spreadR: 0.7, spreadL: 0.7, legR: 0.3, legL: -0.4, kneeR: 0.7, kneeL: 0.9 }), reach = pose({ air: true, tumble: 0.75, raiseR: 1.5, raiseL: 1.5, spreadR: 0.2, spreadL: 0.2, bendR: 0.15, bendL: 0.15, legR: 0.7, kneeR: 1.1, legL: 0.3, kneeL: 1.1, headPitch: -0.3 });
        const both = pose({ legR: 1.5, kneeR: 1.7, legL: 0.4, kneeL: 1.75, lean: 1.15, headPitch: -0.6, toR: [0.42, 0.08, 0.3], toL: [0.42, 0.08, -0.3], kR: 1, kL: 1 });
        person(c, me({ move: () => t < land ? { pos: [-0.1, yy, 0], yaw: 0, pose: track([[0, fallP], [12, fallP], [22, reach], [30, reach]], t) } : { pos: [-0.1, sink, 0], yaw: 0, pose: track([[30, both], [44, both], [62, pose(READY, { headPitch: 0.3 })], [90, READY]], t) } }, 10, u => 6 - smooth(22, 30, u)), t);
        skirt(c, [0, 0, 0], 29, t, 2.1, 70, EARTH); skirt(c, [0, 0, 0], 31, t, 1.4, 40, ASH, 17);
      }
    },
  });

  // ---------------------------------------------------------------- 6. Give Way
  const WALL2 = built([1.95, 0, -1.5], [1, 8, 12], 0.25, () => 'bricks');
  const SLAB = built([-2, -2.25, -2], [16, 9, 16], 0.25, (i, j) => (j === 8 ? 'grass' : j > 3 ? 'dirt' : 'stone'));
  const inHole = (x, z) => x >= -2 && x < 2 && z >= -2 && z < 2;
  scene({
    id: 'giveway', name: 'Give Way', kind: 'Core move · Level 3', length: 130, night: false,
    options: [{ key: 'how', label: 'How', values: [['lean', 'Lean'], ['air', 'Heels down'], ['pull', 'Pull it off']] }],
    ground: false, stage(c, o) { turf(c, o.how === 'air' ? inHole : null); },
    camFor: o => o.how === 'air' ? { target: [0, 0.75, 0], yaw: -Math.PI / 2 + 0.42, pitch: 0.34, dist: 6.6 } : o.how === 'pull' ? { target: [-0.4, 1.0, 0], yaw: -Math.PI / 2 + 0.42, pitch: 0.1, dist: 4.0 } : { target: [0.55, 1.0, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.12, dist: 5.2 },
    about: 'Old things break when they are hit, so hit them. A tap breaks every old place on whoever is in front of you. Lean on it instead, and the push goes on through: out of the one you are touching and into whatever it is touching. From the air your heels do it to the ground. Sneaking, you hook your fingers in and pull a piece off whole, to keep.',
    beats: [],
    beatsFor: o => ({
      lean: [[0, 'Two old soldiers and an old wall, all in a line'], [22, 'A palm on the first, and you lean'], [34, 'It cracks through the first'], [42, 'into the second'], [50, 'and into the wall behind them']],
      air: [[0, 'Old ground, and three standing on it'], [22, 'You come down on it with both heels'], [28, 'It caves in under everyone but you'], [70, 'Two blocks down, and in no hurry to climb out'], [104, 'In 20 seconds it is a lawn again']],
      pull: [[0, 'Its breastplate is rusted through at the straps'], [20, 'You hook your fingers in behind the edge'], [32, 'and pull it off'], [48, 'It makes a fair shield'], [66, 'for exactly one blow'], [72, 'and that is the end of it']],
    })[o.how],
    build: ['Until Level 3 any hard blow (yours, a friend\'s, a falling block) breaks an old place, for half the hurt. Give Way does it all, for all of them at once.', 'Each place that gives way sends a streak of grey home.', 'A piece pulled off lasts one blow, or can be thrown. A player\'s own piece goes back to them, whole, in 10 seconds.'],
    draw(c, t) {
      const how = this.opt.how;
      if (how === 'lean') {
        const T = laid('chest', -200, 0.03), p = [-0.2, 1.12, 0], g1 = all(32, P3(2.9, 18, 0), [1, 0.1, 0], 0.07), g2 = all(41, P3(2.9, 18, 0), [1, 0.1, 0], 0.07), hit = [1.95, 1.1, 0], W = touch(hit, -200, 0.03, { max: 1.35 }), stoop = pose(HOLD, { lean: 0.12 });
        const drop = v => { const d = dist([0, v.r[1], v.r[2]], [0, hit[1], hit[2]]); return d < 1.0 + 0.25 * v.h1 ? 50 + d * 8 : 1e9; };
        cubes(c, WALL2, t, { touches: [W], drop, push: v => [0.07, 0.02, 0.05 * (v.r[2] - hit[2])], sag: v => -0.03 * smooth(44, 50, t) * (1 - clamp(Math.abs(v.r[2]), 0, 1)), sweep: 60 });
        const lean = pose({ toR: [-0.18, 1.14, 0.06], kR: 1, toL: [-0.18, 1.1, -0.1], kL: 1, lean: 0.3, legR: 0.55, kneeR: 0.5, legL: -0.55, kneeL: 0.1, twist: 0 });
        person(c, { kind: 'guard', lefty: true, at: [0.98, 0, 0.02], yaw: Math.PI, seed: 5, idle: true, armour: FULL, hold: 'sword', touches: [T], hurt: [41], path: [[0, [0.98, 0, 0.02]], [40, [0.98, 0, 0.02]], [56, [1.75, 0, 0.1]]], gone: g2, keys: [[0, stoop], [40, stoop], [46, FLINCH], [60, pose(FLINCH, { lean: -0.5, legR: 0.9, legL: 0.5, kneeL: 0.5 })], [76, pose({ legR: 1.5, legL: 1.4, kneeR: 0.2, kneeL: 0.5, lean: -0.35, headPitch: 0.5, raiseR: 0.2, raiseL: 0.3, spreadR: 0.6, spreadL: 0.6 })]] }, t);
        person(c, { kind: 'guard', lefty: true, at: [0, 0, 0], yaw: Math.PI, seed: 2, idle: true, armour: FULL, hold: 'sword', touches: [T], hurt: [32], path: [[0, [0, 0, 0]], [31, [0, 0, 0]], [44, [0.62, 0, -0.05]]], gone: g1, keys: [[0, stoop], [24, stoop], [31, pose(stoop, { lean: -0.08 })], [38, FLINCH], [58, KNEES]] }, t);
        person(c, me({ yaw: 0, step: true, path: [[0, [-1.9, 0, 0]], [20, [-0.88, 0, 0]], [30, [-0.84, 0, 0]], [42, [-0.5, 0, 0]], [84, [-0.62, 0, 0]]], keys: [[0, READY], [14, READY], [22, pose(lean, { lean: 0.12, legR: 0.35, legL: -0.4 })], [31, lean], [40, pose(lean, { toR: [0.28, 1.12, 0.1], toL: [0.28, 1.12, -0.1] })], [62, pose(lean, { toR: [0.28, 1.12, 0.1], toL: [0.28, 1.12, -0.1] })], [84, READY]] }, 10, u => 1 + 5 * smooth(44, 74, u)), t);
        [[-0.15, 32], [0.85, 41], [1.92, 50]].forEach(([x, k], i) => knock(c, [x, 1.12, 0], [-1, 0.2, 0], k, t, 1 + 0.3 * i, 3 + i)); skirt(c, [0.4, 0, 0], 42, t, 1.2, 30, RUST); skirt(c, [1.4, 0, 0], 50, t, 1.3, 30, RUST, 15); skirt(c, [2.4, 0, 0], 60, t, 1.5, 36, STONE, 18);
        home(c, [0.4, 0.4, 0], [-0.3, 1.1, 0.1], 52, t, 16, 21, 0.5); home(c, [1.4, 0.4, 0], [-0.3, 1.1, 0.1], 58, t, 16, 31, 0.5);
      } else if (how === 'air') {
        const T = touch([0, 0, 0], -300, 0.05, { max: 1.75, n: UP, u: [1, 0, 0] }), hit = 24;
        const over = v => Math.hypot(v.r[0], v.r[2]);
        cubes(c, SLAB, t, { touches: [T], drop: v => (v.j >= 3 && over(v) < 1.72 ? hit + 2 + over(v) * 5 + v.h1 * 2 : 1e9), sag: v => (v.j >= 3 ? -0.16 * smooth(hit - 1, hit + 3, t) * clamp(1.7 - over(v), 0, 1) : 0), push: [0, 0, 0], floor: () => -1.5, sweep: 500 });
        [[[1.05, 0, -0.5], 'zombie', Math.PI * 0.85, 1], [[-0.75, 0, -1.0], 'guard', 0.9, 4], [[0.55, 0, 1.1], 'guard', -2.1, 7]].forEach(([at, k, yaw, s], i) => {
          const t0 = hit + 2 + Math.hypot(at[0], at[2]) * 5, e = Math.max(0, t - t0), y = Math.max(-1.42, -0.022 * e * e), sol = k === 'guard', B = laid([P3(0, 0.5, 0), [1, 0, 0], UP], -40, 0.02, { max: 0.75, print: false });
          person(c, { kind: k, at: [at[0] * (1 - 0.15 * smooth(t0, t0 + 14, t)), y, at[2] * (1 - 0.15 * smooth(t0, t0 + 14, t))], yaw: yaw + 0.3 * smooth(t0, t0 + 14, t), seed: s, idle: true, floor: y, armour: sol ? { chest: true, legs: true, helmet: i === 1 } : null, hold: sol ? 'sword' : null, touches: [B], keys: [[0, sol ? HOLD : MARCH], [t0, sol ? HOLD : MARCH], [t0 + 5, pose({ raiseR: 2.2, raiseL: 2.3, spreadR: 0.7, spreadL: 0.7, legR: 0.4, legL: -0.3 })], [t0 + 9, pose({ raiseR: 1.6, raiseL: 1.6, spreadR: 0.6, spreadL: 0.6, legR: 1.2, kneeR: 1.5, legL: 0.7, kneeL: 1.5, lean: 0.5 })], [t0 + 30, pose(sol ? HOLD : MARCH, { headPitch: -0.35 })]] }, t);
        });
        const hip = flown([[0, [-4.4, 0.7, 0.2]], [6, [-3.6, 0.72, 0.2]], [15, [-1.6, 2.7, 0.1]], [20, [-0.4, 2.2, 0]], [24, [0, 0.62, 0]]], t), up = t > hit;
        const back = flown([[hit, [0, 0.62, 0]], [hit + 8, [-0.8, 1.55, 0.2]], [hit + 17, [-2.2, 0.62, 0.45]]], t), done = t > hit + 17;
        person(c, me({ move: () => done ? { pos: [-2.2, 0, 0.45], yaw: 0.05, pose: track([[hit + 17, pose({ legR: 1.0, kneeR: 1.4, legL: 0.4, kneeL: 1.4, lean: 0.5, raiseR: 0.4, raiseL: 0.6 })], [hit + 28, pose(READY, { headPitch: 0.3 })]], t) } : { hip: up ? back : hip, yaw: 0, pose: Object.assign(track([[0, RUN], [6, RUN], [14, pose({ raiseR: 1.8, raiseL: 1.8, spreadR: 0.6, spreadL: 0.6, legR: 1.2, kneeR: 1.9, legL: 1.1, kneeL: 1.9, lean: 0.3 })], [23, pose({ raiseR: 2.2, raiseL: 2.2, spreadR: 0.8, spreadL: 0.8, legR: 0.35, kneeR: 0.15, legL: 0.3, kneeL: 0.15, lean: 0.1 })], [hit + 1, pose({ legR: 0.8, kneeR: 1.2, legL: 0.7, kneeL: 1.2, lean: 0.5 })], [hit + 8, pose({ legR: 1.0, kneeR: 1.6, legL: 0.6, kneeL: 1.6, raiseR: 1.4, raiseL: 1.4, spreadR: 0.8, spreadL: 0.8, lean: 0.2 })], [hit + 17, pose({ legR: 1.0, kneeR: 1.4, legL: 0.4, kneeL: 1.4, lean: 0.5 })]], t), { air: true }) } }, 10, 5), t);
        skirt(c, [0, 0.02, 0], hit, t, 2.2, 60, EARTH); if (c.soft()) { const e = t - hit; if (e >= 0 && e < 9) c.ringUp([0, 0.06, 0], 0.3 + 0.19 * e, 0.16, ASH_L, 0.6 * (1 - e / 9)); }
      } else {
        const T = laid('chest', -200, 0.03, { max: 0.75 }), PULL = 32, plate = P3(0, 18.3, 0), hook = [-0.18, 1.33, 0.18];
        const guard = { kind: 'guard', at: [0, 0, 0], yaw: Math.PI, lefty: true, seed: 3, idle: true, armour: { helmet: true, chest: t < PULL, legs: true }, hold: 'sword', touches: [T], path: [[0, [0, 0, 0]], [30, [0, 0, 0]], [36, [-0.12, 0, 0]], [48, [0.42, 0, 0]], [58, [0.42, 0, 0]], [66, [0.05, 0, 0]], [90, [0.35, 0, 0]]], step: true, keys: [[0, HOLD], [24, HOLD], [33, pose(HOLD, { lean: 0.45, raiseL: 0.6, headPitch: 0.3 })], [44, pose(FLINCH, { item: -1 })], [56, pose({ raiseR: 2.5, bendR: 0.5, item: 0.1, lean: -0.12, twist: -0.3 })], [59, pose({ raiseR: 2.5, bendR: 0.5, item: 0.1, lean: -0.12, twist: -0.3 })], [66, pose({ raiseR: 1.3, bendR: 0.3, item: -0.9, lean: 0.2, legR: 0.35, legL: -0.35 })], [82, pose({ raiseR: 1.1, bendR: 0.4, item: -0.9, lean: 0.05, headPitch: 0.3 })], [100, HOLD]] };
        person(c, guard, t);
        const R = person(c, me({ yaw: 0, step: true, path: [[0, [-1.7, 0, 0.05]], [16, [-0.92, 0, 0.05]], [30, [-0.92, 0, 0.05]], [44, [-1.35, 0, 0.05]], [66, [-1.3, 0, 0.05]], [72, [-1.42, 0, 0.05]]], keys: [[0, pose(READY, { kneeR: 0.5, kneeL: 0.5, legR: 0.5, legL: -0.1 })], [12, pose(READY, { kneeR: 0.5, kneeL: 0.5, legR: 0.5 })], [20, pose({ toR: hook, kR: 1, toL: [-0.18, 1.3, -0.2], kL: 1, lean: 0.14, kneeR: 0.4, legR: 0.45, legL: -0.2 })], [28, pose({ toR: hook, kR: 1, toL: [-0.18, 1.3, -0.2], kL: 1, lean: 0.05, kneeR: 0.4, legR: 0.6, legL: -0.2 })], [36, pose({ raiseR: 1.3, bendR: 1.1, raiseL: 1.3, bendL: 1.1, spreadR: 0, spreadL: 0, lean: -0.3, legR: 0.5, kneeR: 0.3, legL: -0.25 })], [48, pose({ raiseR: 0.9, bendR: 0.9, raiseL: 0.6, bendL: 0.9, legR: 0.3, legL: -0.3 })], [60, pose({ raiseR: 1.6, bendR: 0.75, swingR: -0.45, spreadR: 0.05, raiseL: 0.5, bendL: 0.9, legR: 0.4, kneeR: 0.4, legL: -0.4, lean: 0.05, headPitch: 0.1 })], [66, pose({ raiseR: 1.55, bendR: 0.85, swingR: -0.45, spreadR: 0.05, raiseL: 0.5, bendL: 0.9, legR: 0.4, kneeR: 0.5, legL: -0.45, lean: -0.08 })], [82, pose({ raiseR: 1.2, bendR: 1.0, raiseL: 0.6, bendL: 0.8 })], [98, READY]] }, 10, u => 4 + smooth(74, 84, u)), t);
        if (t >= PULL && R) {
          // the plate, whole, off its owner and on your arm
          const own = rig(way(guard.path, PULL), Math.PI, track(guard.keys, PULL)), a0 = onBone(own.torso, plate), M0 = own.torso.M, arm = R.foreR, on2 = add(onBone(arm, P3(3.4, 15, 6)), [0.02, 0, 0]), k = smooth(PULL + 6, 50, t);
          const held = add(lerp(R.handR, R.handL, 0.5), [0.1, -0.12, 0]), k0 = smooth(PULL, PULL + 5, t), at = lerp(lerp(a0, held, k0), on2, k), M = k > 0.6 ? mm(arm.M, rotZ(0)) : M0;
          const was = rig([-1.3, 0, 0.05], 0, track([[60, REST], [66, pose({ raiseR: 1.55, bendR: 0.85, swingR: -0.45, spreadR: 0.05, lean: -0.08 })]], 66)).foreR;
          const o = { t, touches: [T], mat: 'iron', base: IRON, rim: true, holes: 0.14, key: 'plate', gone: { t: 67, from: P3(2.9, 20, 0), dir: [-0.6, 0.2, 0], speed: 0.05, sweep: 60, at: add(onBone(was, P3(3.4, 15, 6)), [0.02, 0, 0]), M: was.M } };
          pixels(c, plate, P3(k > 0.6 ? 0.9 : 2.9 - 2 * k, 5.6, 4.7), at, M, Object.assign(o, { key: 'plate' + (k > 0.6 ? 1 : 0) }));
        }
        knock(c, [-0.62, 1.35, 0.25], [1, 0.3, 0], 66, t, 1); knock(c, [-0.2, 1.3, 0.1], [-1, 0.3, 0], PULL, t, 0.7); skirt(c, [-0.75, 0, 0], 76, t, 1, 22, RUST);
      }
    },
  });

  // ---------------------------------------------------------------- 7. Hand It On
  const TOWER = built([3.1, 0, -0.75], [6, 11, 6], 0.25, (i, j, k) => { const post = (i === 0 || i === 5) && (k === 0 || k === 5); return j === 9 ? 'planks' : j < 9 && post ? 'log' : j === 10 && (i === 0 || k === 0 || k === 5) && (i + k) % 5 === 0 ? 'log' : null; });
  scene({
    id: 'handiton', name: 'Hand It On', kind: 'Core move · Level 6', length: 150, night: false,
    options: [{ key: 'how', label: 'How', values: [['throw', 'Throw a handful'], ['walk', 'Walk it into them'], ['take', 'Take it back']] }],
    camFor: o => o.how === 'throw' ? { target: [0.7, 1.7, 0], yaw: -Math.PI / 2 + 0.26, pitch: 0.06, dist: 6.6 } : o.how === 'walk' ? { target: [0.3, 1.0, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.15, dist: 5.2 } : { target: [0.1, 0.95, 0], yaw: -Math.PI / 2 + 0.36, pitch: 0.12, dist: 4.4 },
    about: 'What you have in your hands doesn\'t have to stay there. Scrape a handful off your arm and throw it: it lands as a print, 16 blocks away, and that is how you reach whatever won\'t come to you. Keep hold of a foe and walk it into its friends. Or go the other way: lay a hand on a friend and take the rot, the poison or the stiffness out of them. It has to go somewhere, and it goes into you, as grey.',
    beats: [],
    beatsFor: o => ({
      throw: [[0, 'An archer up on a stand, where you can\'t reach it'], [16, 'You scrape a handful of grey off your arm'], [30, 'and throw it'], [44, 'It lands as a print. Not on the archer: on what the archer is standing on'], [86, 'The legs of the stand are old now too'], [98, 'and it comes down to you']],
      walk: [[0, 'One in front, two behind it'], [20, 'You get it by the strap, with your other palm on its chest'], [34, 'and walk it back into the others'], [48, 'They touch, so the edge goes on'], [92, 'You let go with a shove, and all three go over']],
      take: [[0, 'A friend with old age in their legs'], [22, 'You lay a hand on their shoulder'], [34, 'It comes back up out of them, and into you'], [78, 'They stand up straight. Your arm is full'], [92, 'You know just who should have it'], [104, 'There']],
    })[o.how],
    build: ['Throw: 16 blocks, 20 from Level 14. It costs two streaks. It falls like a snowball, with a mark where it will land.', 'Take it back draws out rot, slowness, weakness, poison and mining fatigue, a second each, and each gives one streak. It works on things too: a friend\'s seized door, a rusted golem.', 'What you take out never hurts you.'],
    draw(c, t) {
      const how = this.opt.how;
      if (how === 'throw') {
        const hit = [3.08, 2.1, 0.63], from = [-2.15, 1.75, 0.3], T = touch(hit, 44, u => 0.05, { n: [-1, 0, 0], u: UP }), F = 98;
        const drop = v => v.j >= 9 ? F + 2 + v.h1 * 5 + (v.r[0] - 3.1) * 2 : F + v.h1 * 7 + (9 - v.j) * 0.6;
        cubes(c, TOWER, t, { touches: [T], drop, push: v => [-0.02, 0, 0], sag: v => (v.j >= 9 ? -0.12 * smooth(84, F, t) : 0), sweep: 60 });
        print(c, [hit[0], hit[1], hit[2]], [-1, 0, 0], UP, 44, t, { until: F });
        const e = Math.max(0, t - F - 2), y = Math.max(0, 2.5 - 0.12 * smooth(84, F, t) - 0.02 * e * e), land = F + 14;
        const shot = [22, 60, 78], pull = shot.reduce((m, s) => Math.max(m, t < s && t > s - 12 ? smooth(s - 12, s - 2, t) : 0), 0);
        person(c, { kind: 'skeleton', lefty: true, seed: 3, idle: t < F, yaw: Math.PI, at: [3.8 - 0.7 * smooth(F, land, t), y, 0], floor: 0, hold: 'bow', hurt: [land], keys: [[0, pose({ raiseR: 1.35, bendR: 0, item: -0.3, raiseL: 1.4, bendL: 0.3 + 1.6 * pull, swingL: 0.5, twist: 0.4 * pull, lean: 0.1 })], [84, pose({ raiseR: 1.35, bendR: 0, item: -0.3, raiseL: 1.4, bendL: 0.3 + 1.6 * pull, swingL: 0.5, twist: 0.4 * pull, lean: 0.1 })], [92, pose({ raiseR: 0.6, raiseL: 0.6, spreadR: 0.8, spreadL: 0.8, headPitch: 0.6 })], [104, pose({ raiseR: 2.4, raiseL: 2.4, spreadR: 0.8, spreadL: 0.8, legR: 0.5, legL: -0.5, air: false })], [land, pose({ legR: 1.4, kneeR: 1.7, legL: 0.6, kneeL: 1.6, lean: 0.9 })], [land + 8, pose(FLAT, { tumble: 1.45 })]] }, t);
        shot.slice(0, 2).forEach((s, i) => { const u = t - s; if (u > 0 && u < 12) arrow(c, lerp([3.2, 3.6, 0], [-1.2 + i * 0.5, 0.1, -0.9 + 1.7 * i], u / 12), [-4.4, -3.4, 0], 0, t, i); else if (u >= 12) arrow(c, [-1.2 + i * 0.5, 0.05, -0.9 + 1.7 * i], [-4.4, -3.4, 0], 0, t, i); });
        const R = person(c, me({ yaw: 0, idle: true, step: true, path: [[0, [-2.3, 0, 0]], [34, [-2.3, 0, 0]], [38, [-2.1, 0, 0]], [100, [-2.1, 0, 0]], [116, [0.9, 0, 0]]], keys: [[0, pose(READY, { headPitch: -0.3 })], [8, pose({ raiseL: 1.3, bendL: 0.6, swingL: -0.5, toR: [-1.95, 1.35, -0.12], kR: 0.9, headPitch: 0.2 })], [18, pose({ raiseL: 1.3, bendL: 0.6, swingL: -0.5, toR: [-2.0, 1.12, 0.05], kR: 0.9, headPitch: 0.25 })], [27, pose({ raiseR: -0.5, bendR: 1.0, spreadR: 0.5, twist: 0.6, lean: -0.15, raiseL: 1.2, legR: -0.3, legL: 0.45, headPitch: -0.3 })], [34, pose({ raiseR: 2.4, bendR: 0.2, twist: -0.3, lean: 0.25, raiseL: 0.3, legR: 0.45, legL: -0.4, headPitch: -0.2 })], [42, pose({ raiseR: 1.0, bendR: 0.1, twist: -0.5, lean: 0.3, legR: 0.5, legL: -0.45 })], [56, pose(READY, { headPitch: -0.35 })], [96, pose(READY, { headPitch: -0.35 })], [118, READY], [128, pose(READY, { headPitch: 0.4 })]] }, 10, u => 6 - 2 * smooth(8, 20, u) + smooth(118, 128, u)), t);
        if (R && c.solid() && t > 10 && t < 45) {
          // a handful: a loose fist of flakes, that opens out into a hand as it flies
          const k = clamp((t - 33) / 11, 0, 1), base = t < 33 ? add(R.handR, [0.03, 0.05, 0]) : add(lerp(from, hit, k), [0, 1.0 * Math.sin(Math.PI * k) * 0.6, 0]), n = 48;
          for (let i = 0; i < n; i++) { const q = { h1: hash(60, i), h2: hash(61, i), h3: hash(62, i) }; if (i / n > smooth(10, 20, t)) continue; const open = 0.35 + 0.9 * k, hx = [0, (q.h1 - 0.5) * 0.46 * open, (q.h2 - 0.5) * 0.46 * open], tail = -0.5 * k * (1 - k) * 4 * q.h3 * 0.6; flake(c, { p: add(base, [hx[0] + tail, hx[1], hx[2]]), spin: t * (0.5 + q.h1), down: -1 }, 0.034 + 0.02 * k, q.h3 < 0.25 ? VERD : q.h3 < 0.6 ? ASH : RUST, q); }
        }
        // where it will land
        if (t > 24 && t < 44) print(c, hit, [-1, 0, 0], UP, 24, 26, {});
        knock(c, hit, [-1, 0, 0], 44, t, 0.6); skirt(c, [3.8, 0, 0], F + 8, t, 1.7, 40, LEAF); skirt(c, [3.1, 0, 0], land, t, 1.1, 20, ASH, 17);
      } else if (how === 'walk') {
        const T = laid('chest', 20, 0.028), join = 50, Tb = touch(P3(2.9, 17, 0), join, 0.03), K0 = 94, march = u => way([[0, 0], [34, 0], [50, 1.05], [88, 1.2]].map(([a, b]) => [a, [b, 0, 0]]), u)[0];
        const ga = all(K0 + 1, P3(2.9, 18, 0), [1, 0.1, 0], 0.07), gb = all(K0 + 5, P3(2.9, 18, 0), [1, 0.1, 0], 0.07);
        const struggle = Math.sin(t * 0.8) * 0.12 * fade(t - 22, 5, 60, 6);
        [[[1.62, 0, -0.42], 5], [[1.68, 0, 0.42], 8]].forEach(([at, s], i) => { const push = 0.35 * smooth(join - 1, join + 14, t), x = at[0] + push; person(c, { kind: i ? 'zombie' : 'guard', lefty: true, yaw: Math.PI, seed: s, idle: true, armour: i ? null : FULL, hold: i ? null : 'sword', touches: [Tb], hurt: [K0 + 5], path: [[0, [x, 0, at[2]]], [K0 + 4, [x, 0, at[2]]], [K0 + 16, [x + 0.8, 0, at[2] * 1.7]]], gone: gb, keys: [[0, i ? pose(MARCH) : HOLD], [join, i ? pose(MARCH) : HOLD], [join + 8, pose({ lean: -0.18, raiseR: 0.9, raiseL: 0.9, bendR: 0.5, bendL: 0.5, legR: 0.4, legL: -0.4 })], [K0 + 4, pose({ lean: 0.05, raiseR: 0.9, raiseL: 0.9, bendR: 0.5, bendL: 0.5, legR: 0.4, legL: -0.4 })], [K0 + 10, FLINCH], [K0 + 22, pose(FLAT, { tumble: -1.4, twist: 0.2 * (i ? 1 : -1) })]] }, t); });
        const x = march(t), A = person(c, { kind: 'guard', lefty: true, yaw: Math.PI, seed: 2, armour: FULL, hold: 'sword', touches: [T], hurt: [K0], path: [[0, [0, 0, 0]], [34, [0, 0, 0]], [50, [1.05, 0, 0]], [88, [1.2, 0, 0]], [K0, [1.2, 0, 0]], [K0 + 14, [2.15, 0, 0]]], step: true, gone: ga, keys: [[0, HOLD], [20, HOLD], [30, pose({ raiseR: 1.0, spreadR: 0.8, bendR: 0.4, raiseL: 0.8, lean: -0.15 + struggle, twist: struggle, item: 0 })], [86, pose({ raiseR: 0.7, spreadR: 0.8, bendR: 0.4, raiseL: 0.7, lean: 0.0 + struggle, twist: struggle, item: 0 })], [K0, pose({ raiseR: 0.7, spreadR: 0.6, raiseL: 0.7, lean: 0, item: 0 })], [K0 + 7, pose(FLINCH, { lean: -0.4 })], [K0 + 18, pose(FLAT, { tumble: -1.45 })]] }, t);
        const grip = pose({ toR: [x - 0.18, 1.3, 0.2], kR: 1, toL: [x - 0.2, 1.1, -0.08], kL: 1, lean: 0.26, headPitch: -0.1 });
        person(c, me({ yaw: 0, step: true, path: [[0, [-2.1, 0, 0]], [18, [-0.9, 0, 0]], [34, [-0.88, 0, 0]], [50, [0.18, 0, 0]], [88, [0.33, 0, 0]], [K0, [0.42, 0, 0]], [120, [0.1, 0, 0]]], keys: [[0, READY], [12, READY], [20, grip], [86, grip], [91, pose({ raiseR: 1.3, raiseL: 1.3, bendR: 1.7, bendL: 1.7, lean: 0 })], [K0 + 1, pose({ raiseR: 1.55, raiseL: 1.55, bendR: 0, bendL: 0, spreadR: 0, spreadL: 0, lean: 0.32, legR: 0.6, kneeR: 0.5, legL: -0.5 })], [K0 + 8, pose({ raiseR: 1.5, raiseL: 1.5, bendR: 0.1, bendL: 0.1, spreadR: 0, spreadL: 0, lean: 0.26, legR: 0.6, kneeR: 0.5, legL: -0.5 })], [122, READY]] }, 10, u => 6 - smooth(19, 27, u) + 2 * smooth(112, 130, u) - smooth(112, 130, u)), t);
        knock(c, [1.05, 1.1, 0], [-1, 0.2, 0], K0, t, 1.2); skirt(c, [2.2, 0, 0], K0 + 12, t, 1.8, 50, RUST);
      } else {
        const mend = u => 1.5 * (1 - smooth(30, 78, u)), D = drawn(P3(0, 24, -6), mend), fr = [0.55, 0, 0], sh = [0.56, 1.3, 0.24], Z0 = 104, Tz = laid('chest', Z0, u => 0.03, {});
        const bad = pose({ lean: 0.55, headPitch: 0.35, kneeR: 0.8, kneeL: 0.7, legR: 0.55, legL: 0.3, raiseR: 0.5, bendR: 0.7, raiseL: 0.3, bendL: 0.4 });
        const FR = person(c, { kind: 'friend', at: fr, turn: [[0, Math.PI], [84, Math.PI], [98, 0.3]], proud: true, seed: 3, idle: true, touches: [Object.assign(D, { t0: 0 })], keys: [[0, bad], [34, bad], [74, pose({ raiseR: 0.4, bendR: 1.0, raiseL: 0.4, bendL: 1.0, lean: -0.05, headPitch: 0.2 })], [90, REST]] }, t);
        const top = FR ? onBone(FR.torso, P3(0, 24.4, -5.2)) : sh, give = [1.75 - 0.2, 1.12, 0.4];
        const n = u => clamp(1 + 5 * smooth(32, 76, u) - 1 * smooth(Z0, Z0 + 8, u), 0, 6);
        person(c, { kind: 'zombie', yaw: Math.PI, seed: 6, idle: true, step: true, path: [[0, [4.6, 0, 0.45]], [100, [1.78, 0, 0.42]], [150, [1.72, 0, 0.42]]], touches: [Tz], keys: [[0, MARCH], [100, MARCH], [112, pose(MARCH, { raiseR: 1.2, raiseL: 1.1 })], [150, pose(MARCH, { raiseR: 0.8, raiseL: 0.7, kneeR: 0.4 })]] }, t);
        person(c, me({ yaw: 0, step: true, path: [[0, [-1.9, 0, 0.1]], [20, [-0.28, 0, 0.12]], [86, [-0.28, 0, 0.12]], [102, [0.95, 0, 0.66]], [120, [0.95, 0, 0.66]], [132, [0.75, 0, 0.75]]], keys: [[0, READY], [14, READY], [22, pose({ toR: top, kR: 1, lean: 0.06, headPitch: 0.15, raiseL: 0.4 })], [78, pose({ toR: top, kR: 1, lean: 0.02, headPitch: 0.1, raiseL: 0.4 })], [88, pose({ raiseR: 1.1, bendR: 1.3, headPitch: 0.35 })], [97, pose({ raiseR: 0.8, bendR: 1.5, twist: 0.3 })], [Z0, pose({ toR: give, kR: 1, lean: 0.15, twist: -0.2 })], [112, pose({ toR: give, kR: 1, lean: 0.15, twist: -0.2 })], [126, READY]] }, 10, n), t);
        if (FR) home(c, [0.55, 0.7, 0.1], () => top, 34, t, 16, 21, 0.25), home(c, [0.55, 0.9, 0.1], () => top, 52, t, 16, 33, 0.25);
      }
    },
  });

  // ---------------------------------------------------------------- 8. Old Ground
  const FANC = [-2.6, 0, 0], fanFar = p => { const x = p[0] - FANC[0], z = p[2] - FANC[2], d = Math.hypot(x, z), a = Math.abs(Math.atan2(z, x)); return d + Math.max(0, a - 0.42) * (d + 0.6) * 5; };
  const YARD = built([-0.12, 0, -3], [1, 11, 24], 0.25, (i, j) => (j < 11 ? 'planks' : null));
  scene({
    id: 'oldground', name: 'Old Ground', kind: 'Core move · Level 10', length: 150, night: false,
    options: [{ key: 'how', label: 'How', values: [['fan', 'Ahead of you'], ['ring', 'All round you'], ['door', 'A way through']] }],
    camFor: o => o.how === 'fan' ? { target: [0.6, 0.6, 0], yaw: -Math.PI / 2 + 0.34, pitch: 0.32, dist: 7.4 } : o.how === 'ring' ? { target: [0, 0.55, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.42, dist: 7.6 } : { target: [-0.1, 1.15, 0], yaw: -Math.PI / 2 + 0.75, pitch: 0.16, dist: 6.2 },
    about: 'A palm on the ground, and the ground goes. A fan of it 10 blocks long, or a ring that keeps growing for as long as you hold it. Whatever is standing on old ground gets old from the feet up: first it can\'t run, then its knees go. Friends don\'t. Put the hand on a wall instead and it opens a way through, and shuts it again behind you.',
    beats: [],
    beatsFor: o => ({
      fan: [[0, 'Four of them, coming fast'], [14, 'A palm on the ground'], [20, 'The grass goes first'], [48, 'Then their legs'], [100, 'Nobody is running now']],
      ring: [[0, 'All round you'], [14, 'One knee, one palm, and hold it'], [30, 'The ring grows for as long as you keep your hand down'], [80, 'They come in slower and slower'], [104, 'You get up']],
      door: [[0, 'A wall, and something behind the two of you'], [18, 'A palm on the boards'], [36, 'The shape of a doorway'], [48, 'goes to powder'], [54, 'Friends first'], [112, 'Twenty seconds later there was never a door']],
    })[o.how],
    build: ['Tap: a fan 10 blocks long. Hold: a ring, out to 8 blocks, on a steady drain. A way through: 3 blocks thick at most, for 20 seconds.', 'Only the look of the ground changes, on every client that can see it; the real blocks under it are never touched. The way through does take blocks out, and puts back exactly what was there.', 'Never someone else\'s build, a claim, spawn, or anything that holds items.'],
    draw(c, t) {
      const how = this.opt.how;
      if (how !== 'door') {
        const ring = how === 'ring', P = ring ? [0, 0, 0] : FANC, hand = [P[0] + 0.62, 0.03, 0.16];
        const T = ring ? touch([hand[0] - 0.3, 0, 0], 18, u => (u < 100 ? 0.085 : 0.0), { max: 4.0, n: UP, u: [1, 0, 0] }) : touch([hand[0], 0, hand[2]], 18, 0.11, { max: 7.6, far: p => Math.max(0, fanFar(p) - 0.5), n: UP, u: [1, 0, 0], });
        if (!ring) T.box = R => [P[0] - 0.4, P[0] + R + 1.2, -R * 0.62 - 1, R * 0.62 + 1];
        soil(c, [T], t, { s: 0.14 }); tufts(c, meadow(120, -4, 5.4, -4, 3.4, ring ? 7 : 5).filter(([x, z]) => Math.hypot(x - P[0], z) > 0.7), [T], t);
        print(c, [hand[0] + 0.06, 0.045, hand[2]], UP, [1, 0, 0], 18, t, {});
        const foes = ring ? [[5.0, -1.8, 1], [-4.5, -2.4, 4], [3.6, 3.0, 8], [-4.1, 2.3, 3], [0.6, -5.2, 6]] : [[5.6, 0.2, 1], [5.0, -1.5, 4], [6.4, 1.6, 8], [6.8, -0.6, 3]];
        foes.forEach(([x, z, s], i) => {
          // each runs in, and slows as its legs go
          const stop = ring ? 1.35 : 2.0, d0 = Math.hypot(x - P[0], z - P[2]), u = norm([P[0] - x, 0, P[2] - z * (ring ? 1 : 0.3)]), runTo = d => add([x, 0, z], mul(u, d)); let when = 1e9;
          const v0 = ring ? 0.045 : 0.075; let d = 0, tt = null, walkedD = 0;
          for (let k = 0; k < t; k++) { const p = runTo(d), on = T.R(k) > T.far(p); if (on && tt == null) tt = k; const age = tt == null ? 0 : smooth(tt, tt + 34, k); if (d0 - d > stop) d += v0 * (1 - 0.86 * age); }
          if (tt == null) for (let k = Math.ceil(t); k < 160 && tt == null; k++) if (T.R(k) > T.far(runTo(Math.min(d0 - stop, d + (k - t) * v0)))) tt = k;
          const L = laid([P3(0, 0.2, 0), [1, 0, 0], UP], tt == null ? 999 : tt, 0.014, { max: 0.72, print: false }), k = i % 3 === 0 ? 'guard' : i % 3 === 1 ? 'zombie' : 'skeleton', age = tt == null ? 0 : smooth(tt, tt + 40, t), ph = Math.sin(d * 3.0 + s);
          const amp = (0.75 - 0.5 * age) * (d0 - d > stop + 0.02 ? 1 : 0.2), base = k === 'guard' ? HOLD : MARCH;
          person(c, { kind: k, lefty: z > 0, at: runTo(d), yaw: Math.atan2(u[2], u[0]), seed: s, idle: true, armour: k === 'guard' ? { helmet: true, chest: true, legs: true } : null, hold: k === 'guard' ? 'sword' : null, touches: [L], keys: [[0, pose(base, { lean: 0.22 * (1 - age) + 0.18 * age, legR: amp * ph, legL: -amp * ph, kneeR: 0.2 + 0.5 * Math.max(0, -ph) * amp, kneeL: 0.2 + 0.5 * Math.max(0, ph) * amp })]] }, t);
        });
        const down = pose(PALM, { toR: hand, kR: 1 });
        person(c, me({ yaw: 0, at: [P[0], 0, 0], idle: true, keys: ring ? [[0, READY], [6, READY], [16, down], [104, down], [118, READY]] : [[0, READY], [6, READY], [16, down], [44, down], [60, READY]] }, 10, u => 6 - (ring ? 4 * smooth(18, 104, u) : 2 * smooth(18, 28, u))), t);
      } else {
        const at = [-0.12, 1.15, 0.12], T = touch(at, 20, 0.045, { n: [-1, 0, 0], u: UP, max: 1.6, far: p => Math.max(Math.abs(p[2] - 0) * 1.15 + 0.0, Math.abs(p[1] - 1.05) * 0.62, Math.abs(p[2]) > 0.74 ? Math.abs(p[2]) * 1.9 : 0, p[1] > 2.2 ? 1.1 + (p[1] - 2.2) * 2 : 0) }), gone = v => Math.abs(v.r[2]) < 0.75 && v.r[1] < 2.25, back = v => 112 + v.r[1] * 5 + v.h1 * 3;
        const heal = Object.assign({}, T, { R: u => (u > 108 ? T.R(108) * (1 - smooth(108, 130, u)) : T.R(u)) });
        cubes(c, YARD, t, { touches: [heal], drop: v => (gone(v) ? 47 + (2.3 - v.r[1]) * 3 + v.h1 * 4 : 1e9), back, sag: v => (gone(v) ? -0.06 * smooth(40, 47, t) : 0), push: [0.02, 0, 0], sweep: 46 });
        const friendRun = t < 52 ? null : 1;
        person(c, { kind: 'friend', seed: 4, idle: true, step: 1.3, yaw: 0, path: [[0, [-2.2, 0, -0.75]], [48, [-1.9, 0, -0.7]], [56, [-0.9, 0, 0]], [72, [1.6, 0, 0]], [84, [2.4, 0, -0.5]]], turn: [[0, Math.PI], [40, Math.PI], [50, 0.4], [60, 0], [84, 0], [96, Math.PI]], keys: [[0, pose({ raiseR: 1.0, raiseL: 1.0, bendR: 0.6, bendL: 0.6, legR: 0.3, legL: -0.3 })], [44, pose({ raiseR: 1.0, raiseL: 1.0, bendR: 0.6, bendL: 0.6 })], [54, RUN], [80, RUN], [92, REST]] }, t);
        person(c, me({ step: true, yaw: 0, path: [[0, [-1.5, 0, 0.05]], [16, [-0.72, 0, 0.05]], [60, [-0.72, 0, 0.3]], [70, [-0.72, 0, 0.3]], [92, [1.7, 0, 0.1]]], turn: [[0, 0], [92, 0], [106, Math.PI]], keys: [[0, READY], [10, READY], [20, pose({ toR: at, kR: 1, lean: 0.14, legR: 0.4, legL: -0.4 })], [40, pose({ toR: at, kR: 1, lean: 0.18, legR: 0.4, legL: -0.4 })], [50, pose({ raiseR: 0.9, bendR: 0.9 })], [58, pose({ raiseR: 1.3, swingR: 0.9, bendR: 0.2, headYaw: -0.6 })], [68, READY], [120, READY]] }, 10, u => 6 - 2 * smooth(20, 30, u)), t);
        [[-6.4, -1.0, 2], [-6.9, -1.9, 7]].forEach(([x, z, s]) => person(c, { kind: 'zombie', yaw: 0, seed: s, idle: true, step: true, path: [[0, [x, 0, z]], [118, [-1.0 - 0.3 * (s === 7), 0, z * 0.7]], [150, [-0.75 - 0.3 * (s === 7), 0, z * 0.7]]], keys: [[0, MARCH]] }, t));
        skirt(c, [0, 0, 0], 52, t, 1.3, 40, LEAF);
      }
    },
  });

  // ---------------------------------------------------------------- 9. getting around
  const BARN = built([-0.12, 0, -2.5], [1, 12, 20], 0.25, () => 'planks');
  const CLIFF = built([0, 0, -1.75], [2, 18, 14], 0.25, (i, j) => (j > 16 ? 'stone' : 'bricks'));
  const LOFT = built([-2.25, 2.25, -1.5], [18, 1, 12], 0.25, () => 'planks');
  const LEGS4 = [[-2.25, -1.5], [2, -1.5], [-2.25, 1.25], [2, 1.25]].map(([x, z]) => built([x, 0, z], [1, 9, 1], 0.25, () => 'log'));
  // the climb: which hold each hand is on, and when
  const CL = { v: 0.05, y: t => clamp((t - 10) * 0.05, 0, 4.5), hold(side, n) { const at = 4 + side * 9 + n * 18; return { t: at, p: [-0.02, this.y(at) + 1.84 + (side ? 0.02 : 0), side ? -0.375 : 0.375] }; } };
  const HOLDS = [0, 1].flatMap(s => [0, 1, 2, 3, 4].map(n => CL.hold(s, n))).filter(h => h.p[1] < 4.45 && h.t < 92);
  const HOLD_CUBE = HOLDS.map(h => CLIFF.V.reduce((m, v) => (dist(v.r, add(h.p, [0.12, 0, 0])) < dist(m.r, add(h.p, [0.12, 0, 0])) ? v : m)));
  const climber = (t, late) => {
    const u = t - late, y = CL.y(u), hand = s => { const n = Math.max(0, Math.floor((u - 4 - s * 9) / 18)), a = CL.hold(s, n), b = CL.hold(s, n + 1), k = smooth(b.t - 7, b.t, u), p = lerp(a.p, b.p, k); return [p[0] - 0.12 * Math.sin(Math.PI * k), Math.min(p[1], 4.5), p[2]]; };
    const over = smooth(92, 104, u), ph = Math.sin((u - 4) / 18 * TAU), climb = pose({ air: true, toR: hand(0), toL: hand(1), kR: smooth(0, 4, u) * (1 - smooth(90, 96, u)), kL: smooth(4, 12, u) * (1 - smooth(92, 98, u)), raiseR: 1.6, raiseL: 1.6, legR: 0.85 + 0.55 * ph, kneeR: 1.35 + 0.5 * ph, legL: 0.85 - 0.55 * ph, kneeL: 1.35 - 0.5 * ph, lean: 0.06, headPitch: -0.45 });
    return { pos: [-0.36 + 0.62 * over, y + 0.0, 0], yaw: 0, pose: over > 0 ? blend(climb, pose({ air: false, legR: 0.2, legL: -0.2 }), over) : u < 0 ? pose({ headPitch: -0.5, raiseR: 0.4 }) : climb };
  };
  scene({
    id: 'through', name: 'Straight Through', kind: 'Getting around', length: 140, night: false,
    options: [{ key: 'how', label: 'Way', values: [['wall', 'Straight Through'], ['climb', 'Fingerholds'], ['floor', 'Fall Through'], ['road', 'Worn Road']] }],
    camFor: o => ({ wall: { target: [0.4, 1.1, 0], yaw: -Math.PI / 2 - 0.8, pitch: 0.13, dist: 6.2 }, climb: { target: [-0.1, 2.35, 0], yaw: -Math.PI / 2 + 0.95, pitch: 0.06, dist: 7.6 }, floor: { target: [0, 2.05, 0], yaw: -Math.PI / 2 + 0.34, pitch: -0.055, dist: 6.6 }, road: { target: [0.4, 0.8, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.26, dist: 6.4 } })[o.how],
    follow: (t, o) => (o.how === 'road' ? [-13 + 0.2 * t, 0, 0] : [0, 0, 0]),
    about: 'Walls are only new for so long. You run at one and it is old by the time you get there, so you go through and leave a hole your own shape. Where there is no going through there is going up: your hands sink into stone, and the holds stay for whoever comes after. Floors let you down gently. And from Level 20, the ground ahead of you wears into a road, and everyone on it is twice as fast.',
    beats: [],
    beatsFor: o => ({
      wall: [[0, 'The far side of a good wall. You are running at the other one'], [20, 'It is old where you are about to be'], [28, 'and you are through'], [40, 'It leaves a hole your own shape'], [96, 'Twenty seconds on, the wall is as it was']],
      climb: [[0, 'Four and a half blocks of good brick'], [6, 'Your hands sink into it'], [30, 'Each one leaves a hold'], [48, 'and a friend can use them'], [102, 'Up']],
      floor: [[0, 'They have you cornered upstairs'], [16, 'A palm on the boards'], [34, 'The floor lets you through'], [50, 'and puts itself back before they get there']],
      road: [[0, 'Open grass'], [10, 'It wears into a road ahead of you, as if people had been walking there for a hundred years'], [40, 'Twice as fast, for anyone on it'], [110, 'In a minute it is grass again']],
    })[o.how],
    build: ['Straight Through: wood and doors at Level 1, brick and stone at Level 6, two blocks thick at Level 14, iron at Level 20. Blocks come back exactly as they were after 20 seconds, and never on top of anyone.', 'Geokinesis tunnels through the ground. This goes through what people have made.', 'Obsidian, reinforced walls, claims, and other players\' builds unless they are on your team: no.'],
    draw(c, t) {
      const how = this.opt.how;
      if (how === 'wall') {
        const X = u => (u < 21 ? -4.4 + 0.176 * u : u < 26 ? -0.704 + 0.012 * (u - 21) : -0.644 + 0.166 * (u - 26)), hitT = 22, T = touch([-0.12, 1.25, 0], hitT - 3, 0.3, { print: false, max: 1.25, far: p => Math.max(Math.abs(p[2]) - (p[1] > 1.45 ? 0.27 : p[1] > 0.7 ? 0.5 : 0.36), p[1] - 1.98, 0) * 2.2 + 0.25 * dist([0, p[1], p[2]], [0, 1.2, 0]) });
        const shape = v => Math.abs(v.r[2]) < (v.r[1] > 1.5 ? 0.3 : v.r[1] > 0.75 ? 0.55 : 0.42) && v.r[1] < 2.0;
        cubes(c, BARN, t, { touches: [Object.assign({}, T, { R: u => T.R(u) * (1 - smooth(92, 108, u)) })], drop: v => (shape(v) ? 25 + dist([0, v.r[1], v.r[2]], [0, 1.2, 0]) * 5 + v.h1 * 2 : 1e9), back: v => 96 + v.r[1] * 5 + v.h1 * 3, push: v => [0.09, 0.02, v.r[2] * 0.04], sweep: 44 });
        const x = X(Math.min(t, 45)), s = Math.sin(t * 0.72), slow = t > 45, brace = smooth(14, 22, t) * (1 - smooth(34, 42, t));
        const run = pose(RUN, { air: true, raiseR: 0.4 - 1.1 * s, raiseL: 0.4 + 1.1 * s, legR: 0.95 * s, legL: -0.95 * s, kneeR: 0.4 + 0.7 * Math.max(0, -s), kneeL: 0.4 + 0.7 * Math.max(0, s) }), push = pose(RUN, { air: true, raiseR: 1.45, raiseL: 1.45, bendR: 0.25, bendL: 0.25, spreadR: 0, spreadL: 0, lean: 0.42, legR: 0.8 * s, legL: -0.8 * s, kneeR: 0.5, kneeL: 0.5 });
        person(c, me({ move: () => ({ pos: [x, slow ? 0 : 0.05 * Math.abs(s), 0], yaw: slow ? -Math.PI * smooth(50, 64, t) : 0, pose: slow ? track([[45, run], [54, READY]], t) : blend(run, push, brace) }) }, 10, u => 6 - smooth(20, 28, u)), t);
        knock(c, [-0.1, 1.2, 0], [1, 0.1, 0], 25, t, 1.5); skirt(c, [0.4, 0, 0], 33, t, 1.4, 40, LEAF);
      } else if (how === 'climb') {
        const T = HOLDS.map(h => touch([0, h.p[1], h.p[2]], h.t - 1, 0.05, { max: 0.24, print: false }));
        cubes(c, CLIFF, t, { touches: T, drop: v => { const i = HOLD_CUBE.indexOf(v); return i < 0 ? 1e9 : HOLDS[i].t + 1; }, push: [-0.05, 0.02, 0], sweep: 30 });
        HOLDS.forEach((h, i) => { const e = t - h.t; if (c.solid() && e >= 0 && e < 20) for (let j = 0; j < 7; j++) { const q = { h1: hash(70 + i, j), h2: hash(90 + i, j), h3: hash(110 + i, j) }; flake(c, fallen([-0.02, h.p[1] - 0.1, h.p[2]], [-0.03 * q.h1, 0, 0.03 * (q.h2 - 0.5)], e, q, 0.012), 0.035, j % 2 ? ASH : mul(STONE, 0.6), q); } });
        person(c, me({ move: () => climber(t, 0) }, 10, u => 6 - 3 * smooth(4, 90, u)), t);
        const f = t - 40; person(c, { kind: 'friend', move: () => (f < 0 ? { pos: way([[0, [-2.2, 0, -0.2]], [24, [-0.6, 0, 0]], [40, [-0.36, 0, 0]]], t), yaw: 0, pose: pose({ headPitch: -0.6, legR: t < 24 ? 0.5 * Math.sin(t * 0.5) : 0.1, legL: t < 24 ? -0.5 * Math.sin(t * 0.5) : -0.1 }) } : climber(t, 40)) }, t);
      } else if (how === 'floor') {
        const at = [0.42, 2.52, 0.1], T = touch(at, 18, 0.06, { max: 0.95, n: UP, u: [1, 0, 0] }), over = v => Math.hypot(v.r[0] - 0.3, v.r[2] - 0.05), F = 33;
        cubes(c, LOFT, t, { touches: [Object.assign({}, T, { R: u => T.R(u) * (1 - smooth(62, 74, u)) })], drop: v => (over(v) < 0.72 ? F + over(v) * 3 + v.h1 * 2 : 1e9), back: v => 60 + (0.8 - over(v)) * 8 + v.h1 * 3, sag: v => -0.1 * clamp(0.9 - over(v), 0, 1) * smooth(24, F, t) * (1 - smooth(58, 62, t)), sweep: 50 });
        for (const L of LEGS4) cubes(c, L, t);
        const e = Math.max(0, t - F - 1), y = Math.max(0, 2.5 - 0.026 * e * e), land = F + 1 + Math.sqrt(2.5 / 0.026);
        person(c, me({ move: () => t < F + 1 ? { pos: [way([[0, [-0.6, 0, 0]], [10, [-0.15, 0, 0]]], t)[0], 2.5 - 0.06 * smooth(24, F, t), 0], yaw: 0, pose: track([[0, READY], [8, READY], [17, pose(PALM, { toR: [0.42, 2.55, 0.1], kR: 1 })], [F, pose(PALM, { toR: [0.42, 2.5, 0.1], kR: 1 })]], t) }
          : t < land ? { pos: [0.1, y, 0], yaw: 0, pose: track([[F + 1, pose(PALM, { air: true, raiseR: 1.2 })], [F + 7, pose({ air: true, raiseR: 2.6, raiseL: 2.6, spreadR: 0.3, spreadL: 0.3, legR: 0.3, legL: -0.1, kneeR: 0.4, kneeL: 0.5 })]], t) }
          : { pos: way([[land, [0.1, 0, 0]], [78, [0.1, 0, 0]], [116, [-3.2, 0, 0.6]]], t), yaw: turnTo([[land, 0], [70, 0], [82, Math.PI]], t), pose: track([[land, pose({ legR: 1.3, kneeR: 1.6, legL: 0.5, kneeL: 1.6, lean: 0.7, toR: [0.55, 0.05, 0.3], kR: 1 })], [land + 8, pose({ legR: 1.3, kneeR: 1.6, legL: 0.5, kneeL: 1.6, lean: 0.7, toR: [0.55, 0.05, 0.3], kR: 1 })], [land + 18, pose(READY, { headPitch: -0.6 })], [78, pose(READY, { headPitch: -0.6 })], [86, pose(READY, { legR: 0.4 * Math.sin(t * 0.5), legL: -0.4 * Math.sin(t * 0.5) })]], t) } }, 10, u => 6 - 2 * smooth(18, 28, u)), t);
        [[1.9, 0.35, 2, 1.2], [2.1, -0.75, 5, 0.75]].forEach(([x, z, s, end]) => person(c, { kind: 'guard', lefty: true, seed: s, idle: true, step: true, yaw: Math.PI, armour: FULL, hold: 'sword', path: [[0, [x, 2.5, z]], [30, [1.45, 2.5, z]], [58, [1.35, 2.5, z]], [84, [end, 2.5, z]]], keys: [[0, pose(HOLD, { raiseR: 1.4 })], [34, pose(HOLD, { raiseR: 1.4 })], [44, pose(HOLD, { headPitch: 0.55, lean: 0.25 })], [140, pose(HOLD, { headPitch: 0.6, lean: 0.3, item: -1.6 })]] }, t));
        skirt(c, [0.3, 0, 0], F + 10, t, 1.2, 30, LEAF);
      } else {
        const X = -13 + 0.2 * t, front = u => 2 + 2.4 * smooth(6, 30, u) + 0.2 * u, x0 = -14.5, heal = smooth(112, 138, t);
        const T = { at: [x0, 0, 0], t0: 4, max: 99, R: u => (u < 6 ? -1 : (front(u) + 0.6) * smooth(5, 16, u)), when: () => 0, dies: 1e9, print: false, far: p => (p[0] - x0) + Math.max(0, Math.abs(p[2] + 0.25 * Math.sin(p[0] * 0.5)) - 0.85) * 7 };
        T.box = R => [Math.max(x0, X - 7), x0 + R + 0.4, -1.7, 1.7];
        soil(c, [T], t, { s: 0.14, heal: heal * 0.9 }); tufts(c, ROADSIDE.filter(([x]) => Math.abs(x - X) < 9), heal < 0.3 ? [T] : null, t);
        // two ruts, worn by nobody
        if (c.solid()) for (let i = Math.floor((X - 7) / 0.28); i < (x0 + T.R(t) - 0.5) / 0.28; i++) for (const s of [-0.42, 0.42]) { const x = i * 0.28, z = s - 0.25 * Math.sin(x * 0.5); if (heal > hash(5, i)) continue; const q = z + 0.07 * (hash(6, i) - 0.5); quad3(c, [x, 0.035, q - 0.11], [x, 0.035, q + 0.11], [x + 0.28, 0.035, q + 0.11], [x + 0.28, 0.035, q - 0.11], EARTH_D, litK(c, UP) * (0.8 + 0.3 * hash(7, i))); }
        const runner = (dx, z, ph, o) => { const s = Math.sin(t * 0.8 + ph); person(c, Object.assign(o, { move: () => ({ pos: [X + dx, 0.05 * Math.abs(Math.cos(t * 0.8 + ph)), z - 0.25 * Math.sin((X + dx) * 0.5)], yaw: 0, pose: pose(RUN, { air: true, raiseR: 0.4 - 1.2 * s, raiseL: 0.4 + 1.2 * s, legR: 1.05 * s, legL: -1.05 * s, kneeR: 0.45 + 0.8 * Math.max(0, -s), kneeL: 0.45 + 0.8 * Math.max(0, s) }) }) }), t); };
        runner(0.5, 0.1, 0, me({}, 20, 7)); runner(-1.4, -0.42, 2, { kind: 'friend' }); runner(-2.6, 0.4, 4, { kind: 'other' });
      }
    },
  });

  // ---------------------------------------------------------------- 10. the dodge, the counter and the strikes
  scene({
    id: 'inside', name: 'Inside', kind: 'Open Hand · the dodge and its counter', length: 150, night: false,
    cam: { target: [0.05, 1.0, 0.1], yaw: -Math.PI / 2 - 0.42, pitch: 0.24, dist: 4.8 },
    about: 'Everyone else steps back from a sword. You step in. The dodge goes toward the blow and along the arm that is making it, and you come out behind with your hand having trailed the whole way. The next thing that arm does is its last. Every strike of the style is a touch: palm, back of the hand, both.',
    beats: [[0, 'It winds up'], [16, 'You go in, not back'], [22, 'along the arm, with your hand on it'], [34, 'and out behind it'], [44, 'The back of the hand'], [58, 'It turns, and swings again'], [70, 'The arm has had enough: the blade comes apart in the air'], [84, 'Palm'], [94, 'back of the hand'], [106, 'and both']],
    build: ['Movement key with a direction: 4 blocks, always past the nearest foe if there is one within reach. The evasion window is the shared one in FightingStyles.', 'Dodged within a quarter second of the blow, the trail is worth a full print; early or late, it only marks.', 'Every third strike of the chain leaves a print and costs nothing.'],
    draw(c, t) {
      const Ta = laid([P3(2.1, 14, -6), [1, 0, 0], UP], 23, 0.022, { max: 0.95 }), Tb = laid('back', 46, 0.016, { max: 0.7 }), Tc = laid('chest', 86, 0.03), g = { t: 71, from: P3(16, 12.6, -6), dir: [-0.6, 0.3, 0.6], speed: 0.06, sweep: 60 }, K0 = 108, ga = all(K0, P3(2.9, 18, 0), [1, 0.15, 0], 0.07);
      const wind = pose({ raiseR: 2.5, bendR: 0.5, item: 0.1, lean: -0.14, twist: -0.4, legR: -0.3, legL: 0.4 }), cut = pose({ raiseR: 0.9, bendR: 0.1, item: -1.1, lean: 0.35, twist: 0.4, legR: 0.55, kneeR: 0.5, legL: -0.5 });
      const G = { kind: 'guard', lefty: true, seed: 2, armour: FULL, hold: 'sword', touches: [Ta, Tb, Tc], hurt: [K0], turn: [[0, Math.PI], [50, Math.PI], [64, 0.02], [150, 0.02]], path: [[0, [0.3, 0, 0]], [14, [0.2, 0, 0]], [22, [-0.05, 0, 0]], [46, [-0.1, 0, 0]], [50, [-0.25, 0, 0]], [66, [-0.2, 0, 0]], [72, [0.0, 0, 0]], [K0, [-0.1, 0, 0]], [K0 + 14, [-0.95, 0, 0]]], gone: Object.assign({}, ga, { hold: g }),
        keys: [[0, HOLD], [10, wind], [15, wind], [22, cut], [34, cut], [46, HOLD], [50, pose({ lean: 0.3, headPitch: -0.2, raiseR: 0.8, raiseL: 0.6 })], [63, wind], [66, wind], [73, cut], [82, pose({ raiseR: 1.1, bendR: 0.9, headPitch: 0.4 })], [86, pose({ lean: -0.14, raiseR: 0.7, raiseL: 0.7 })], [94, pose({ lean: -0.1, twist: 0.4, raiseR: 0.7, raiseL: 0.7 })], [102, pose({ lean: 0.05, raiseR: 0.6, raiseL: 0.6 })], [K0, pose({ lean: 0.05, raiseR: 0.6, raiseL: 0.6 })], [K0 + 8, FLINCH], [K0 + 24, pose(FLAT, { tumble: -1.4 })]] };
      const F = person(c, G, t), arm = u => { const s = stateOf(G, u), r = rig(s.pos, s.yaw, s.pose), k = clamp((u - 18) / 13, 0, 1); return k < 0.4 ? lerp(r.handL, onBone(r.foreL, P3(0, 17, -6)), k / 0.4) : k < 0.75 ? lerp(onBone(r.foreL, P3(0, 17, -6)), onBone(r.torso, P3(0, 21, -8)), (k - 0.4) / 0.35) : lerp(onBone(r.torso, P3(0, 21, -8)), onBone(r.torso, P3(-3, 19, -2)), (k - 0.75) / 0.25); };
      const trail = t > 16 && t < 33 ? arm(t) : null, kL = trail ? fade(t - 16, 4, 9, 4) : 0, hp = t < 44 ? 0 : 1;
      const path = flown([[0, [-1.5, 0, 0]], [15, [-1.45, 0, 0]], [21, [-0.75, 0, 0.72]], [27, [0.05, 0, 0.84]], [35, [0.95, 0, 0.12]], [36, [0.95, 0, 0.12]]], t);
      const P = t < 36 ? path : way([[36, [0.95, 0, 0.1]], [42, [0.95, 0, 0.1]], [46, [0.72, 0, 0.1]], [54, [0.85, 0, 0.1]], [66, [1.2, 0, 0.1]], [74, [1.3, 0, 0.1]], [84, [0.86, 0, 0.05]], [K0, [0.78, 0, 0.05]], [126, [0.95, 0, 0.05]]], t);
      const front = [0.28, 1.15, 0.05], low = pose({ legR: 0.75, kneeR: 0.8, legL: -0.4, kneeL: 0.8, lean: 0.4, raiseR: 0.7, bendR: 1.0, raiseL: 1.2, headPitch: -0.2 });
      const spin = u => (u < 16 ? 0 : u < 38 ? Math.PI * smooth(24, 37, u) : Math.PI);
      const K = track([[0, READY], [12, READY], [18, low], [30, low], [38, READY], [42, pose({ raiseR: 1.2, bendR: 1.8, twist: 0.7, swingR: 0.6 })], [46, pose({ toR: [0.12, 1.25, 0.02], kR: 1, twist: -0.3, lean: 0.12 })], [51, pose({ toR: [0.12, 1.25, 0.02], kR: 0.8, twist: -0.3, lean: 0.1 })], [62, READY], [70, pose(READY, { lean: -0.2, headPitch: 0.1 })], [79, pose({ raiseR: 1.2, bendR: 1.7, twist: -0.3 })], [85, pose({ toR: front, kR: 1, lean: 0.16, twist: 0.35 })], [89, pose({ raiseR: 1.0, bendR: 1.2, raiseL: 1.3, bendL: 1.9, twist: 0.5, swingL: 0.7 })], [94, pose({ toL: [0.3, 1.3, 0.02], kL: 1, lean: 0.12, twist: -0.3 })], [102, pose({ raiseR: 1.25, raiseL: 1.25, bendR: 1.8, bendL: 1.8, lean: -0.08, legR: 0.4, legL: -0.4 })], [K0, pose({ toR: [0.24, 1.2, -0.1], kR: 1, toL: [0.24, 1.2, 0.12], kL: 1, lean: 0.34, legR: 0.6, kneeR: 0.5, legL: -0.5 })], [K0 + 8, pose({ toR: [0.24, 1.2, -0.1], kR: 0.9, toL: [0.24, 1.2, 0.12], kL: 0.9, lean: 0.28, legR: 0.6, kneeR: 0.5, legL: -0.5 })], [132, READY]], t);
      // his hand trails: the one nearer the arm
      if (trail) { K.toL = trail; K.kL = kL; }
      person(c, me({ move: () => ({ pos: P, yaw: spin(t), pose: K }) }, 10, u => 6 - smooth(22, 32, u) + smooth(72, 82, u)), t);
      if (F) home(c, [0.5, 1.3, 0.4], [1.0, 1.2, 0], 74, t, 14, 21, 0.4);
      knock(c, [0.1, 1.25, 0.02], [1, 0.1, 0], 46, t, 0.7); knock(c, front, [1, 0.1, 0], 85, t, 0.7); knock(c, [0.3, 1.3, 0], [1, 0.1, 0], 94, t, 0.7); knock(c, [0.24, 1.2, 0], [1, 0.2, 0], K0, t, 1.4); skirt(c, [-0.5, 0, 0], K0 + 10, t, 1.5, 36, RUST);
      home(c, [-0.4, 0.4, 0], [0.8, 1.1, 0], K0 + 14, t, 20, 41, 0.5);
    },
  });

  // ---------------------------------------------------------------- 11. evolutions
  scene({
    id: 'evolutions', name: 'Your Way', kind: 'Evolutions · Levels 10 and 14', length: 130, night: false,
    options: [{ key: 'pick', label: 'Evolution', values: [['both', 'Left and Right'], ['tip', 'Fingertip'], ['family', 'Runs in the Family']] }],
    camFor: o => (o.pick === 'both' ? { target: [0, 1.05, 0], yaw: -Math.PI / 2 + 0.12, pitch: 0.13, dist: 5.0 } : o.pick === 'tip' ? { target: [-0.2, 1.1, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.1, dist: 3.8 } : { target: [1.1, 0.9, -0.2], yaw: -Math.PI / 2 + 0.22, pitch: 0.17, dist: 5.9 }),
    about: 'Every core move grows one of two ways, and it stays that way until you respec. Three of the ten. Left and Right: two prints for one streak, on two foes at once or on both sides of one. Fingertip: one finger, one place, and it is old before you have taken the finger away. Runs in the Family: what you do to one of them happens to all of its kind.',
    beats: [],
    beatsFor: o => ({
      both: [[0, 'One on each side'], [16, 'You put your arms out'], [24, 'Two prints, one streak'], [70, 'Neither has reached you'], [84, 'You clap'], [90, 'Both']],
      tip: [[0, 'All that armour'], [20, 'One finger, on one rivet'], [26, 'That one place is old at once. The rest isn\'t touched'], [44, 'You flick it'], [50, 'and there is a way in']],
      family: [[0, 'Three of a kind, and one who isn\'t'], [20, 'One touch'], [28, 'The same print comes up on every one of them, in the same place'], [70, 'The zombie has nothing to worry about, yet'], [92, 'One knock']],
    })[o.pick],
    build: ['Handprint, Level 10: Left and Right or Fingertip. Bare Hand, Level 10: Shake Hands or Never Arrives. Hand It On, Level 14: Runs in the Family or All Yours. Old Ground, Level 14: Falls In or Keeps Going. Give Way, Level 23: All at Once or One Good Knock.', 'Runs in the Family: the same kind of foe within 8 blocks, six at most, each a third slower. Players are never "a kind".'],
    draw(c, t) {
      const pick = this.opt.pick;
      if (pick === 'both') {
        const K0 = 90;
        for (const s of [1, -1]) {
          const x = 0.83 * s, T = laid('chest', 24, 0.026, { flip: s < 0 }), g = all(K0 + 2, P3(2.9, 18, 0), [s, 0.1, 0], 0.07), k = s > 0 ? 'guard' : 'zombie';
          person(c, { kind: k, lefty: s > 0, seed: s + 3, idle: true, step: true, yaw: s > 0 ? Math.PI : 0, armour: { helmet: s > 0, chest: true, legs: s > 0 }, hold: s > 0 ? 'sword' : null, touches: [T], hurt: [K0 + 2], path: [[0, [2.4 * s, 0, 0]], [22, [x, 0, 0]], [K0, [x, 0, 0]], [K0 + 14, [1.55 * s, 0, 0]]], gone: g, keys: [[0, s > 0 ? pose(HOLD, { raiseR: 1.3 }) : MARCH], [18, s > 0 ? pose(HOLD, { raiseR: 2.2 }) : MARCH], [28, pose({ raiseR: s > 0 ? 1.9 : 1.2, raiseL: 1.0, bendR: 0.5, bendL: 0.6, lean: 0.12, item: 0 })], [64, pose({ raiseR: 1.0, raiseL: 0.7, bendR: 0.5, bendL: 0.6, lean: 0.2, item: -0.6 })], [K0, pose({ raiseR: 0.7, raiseL: 0.6, bendR: 0.5, bendL: 0.6, lean: 0.2, item: -0.6 })], [K0 + 8, FLINCH], [K0 + 24, KNEES]] }, t);
        }
        const out = pose({ raiseR: 0, raiseL: 0, spreadR: 1.5, spreadL: 1.5, bendR: 0, bendL: 0, toR: [0.62, 1.15, 0], toL: [-0.62, 1.15, 0], kR: 1, kL: 1, legR: 0, legL: 0, splayR: 0.18, splayL: 0.18 }), clap = pose({ toR: [0.08, 1.3, 0.42], toL: [-0.08, 1.3, 0.42], kR: 1, kL: 1, headPitch: 0.15 });
        person(c, me({ at: [0, 0, 0.02], yaw: Math.PI / 2, idle: true, keys: [[0, READY], [12, READY], [21, out], [72, out], [82, pose({ raiseR: 1.3, raiseL: 1.3, spreadR: 0.8, spreadL: 0.8, bendR: 0.4, bendL: 0.4 })], [88, pose({ raiseR: 1.3, raiseL: 1.3, spreadR: 0.9, spreadL: 0.9, bendR: 0.4, bendL: 0.4 })], [K0, clap], [102, clap], [116, REST]] }, 10, u => 6 - smooth(22, 32, u) + smooth(108, 118, u)), t);
        if (c.soft()) { const e = t - K0; if (e >= 0 && e < 11) { c.ring([0, 1.3, 0.44], [0, 0, 1], 0.1 + 0.13 * e, 0.09, 0, TAU, ASH_L, 0.7 * (1 - e / 11)); } }
        knock(c, [0.64, 1.1, 0], [-1, 0.2, 0], K0 + 2, t, 1); knock(c, [-0.64, 1.1, 0], [1, 0.2, 0], K0 + 2, t, 1, 8); skirt(c, [1.2, 0, 0], K0 + 12, t, 1.2, 30, RUST); skirt(c, [-1.2, 0, 0], K0 + 12, t, 1.2, 26, LEAF, 17);
      } else if (pick === 'tip') {
        const at = [-0.2, 1.27, 0.08], T = laid([P3(2.9, 20.6, -1.4), [1, 0, 0], UP], 24, u => 0.2, { max: 0.3, print: false }), K0 = 50, g = { t: K0, from: P3(2.9, 20.6, -1.4), dir: [-0.3, 0.2, 0], speed: 0.04, sweep: 60 };
        person(c, { kind: 'guard', seed: 3, idle: true, yaw: Math.PI + 0.25, armour: FULL, hold: 'sword', touches: [T], hurt: [86], gone: { chest: g }, path: [[0, [0, 0, 0]], [84, [0, 0, 0]], [98, [0.8, 0, 0]]], keys: [[0, HOLD], [26, HOLD], [34, pose(HOLD, { headPitch: 0.45 })], [K0 + 2, pose(HOLD, { headPitch: 0.45 })], [62, pose(HOLD, { headPitch: 0.5, raiseL: 0.9, bendL: 1.5 })], [84, pose(HOLD, { headPitch: 0.5, raiseL: 0.9, bendL: 1.5 })], [92, pose(FLINCH, { lean: -0.35 })], [112, pose(KNEES, { raiseL: 1.1, bendL: 1.4 })]] }, t);
        const point = pose({ toR: at, kR: 1, lean: 0.08, twist: 0.25 });
        person(c, me({ yaw: 0, step: true, path: [[0, [-1.9, 0, 0]], [18, [-0.86, 0, 0]], [60, [-0.86, 0, 0]], [78, [-1.0, 0, 0]], [86, [-0.82, 0, 0]], [110, [-0.95, 0, 0]]], keys: [[0, READY], [14, READY], [23, point], [30, point], [38, pose({ raiseR: 1.35, bendR: 0.8, twist: 0.1 })], [46, pose({ raiseR: 1.4, bendR: 0.75, twist: 0.05 })], [K0, point], [58, pose({ raiseR: 1.1, bendR: 0.9 })], [79, pose({ raiseR: 1.2, bendR: 1.8, twist: -0.4, lean: -0.05 })], [86, pose({ toR: [-0.12, 1.15, 0.02], kR: 1, lean: 0.26, twist: 0.4 })], [92, pose({ toR: [-0.05, 1.15, 0.02], kR: 1, lean: 0.24, twist: 0.4 })], [112, READY]] }, 10, u => 6 - smooth(22, 30, u) + smooth(66, 76, u)), t);
        knock(c, at, [-1, 0.1, 0], 24, t, 0.35); knock(c, at, [-1, 0.2, 0], K0, t, 0.8); knock(c, [-0.15, 1.15, 0], [-1, 0.2, 0], 86, t, 1.2); skirt(c, [-0.1, 0, 0], K0 + 12, t, 0.9, 24, RUST);
      } else {
        const K0 = 92, spots = [[0, 0, 0], [1.2, 0, -1.15], [2.15, 0, 0.1], [3.0, 0, -1.4]];
        spots.forEach((p, i) => { const T = laid('chest', 20 + (i ? 5 + i * 3 : 0), i ? 0.02 : 0.026), g = all(K0 + i * 4, P3(2.9, 18, 0), [1, 0.1, 0], 0.07), yaw = Math.PI + [0, 0.15, -0.1, 0.25][i]; person(c, { kind: 'guard', lefty: i % 2 === 0, seed: i * 3 + 1, idle: true, yaw, armour: { helmet: true, chest: true, legs: true }, hold: 'sword', touches: [T], hurt: [K0 + i * 4], gone: g, path: [[0, p], [K0 + i * 4, p], [K0 + i * 4 + 12, add(p, [0.35, 0, 0])]], keys: [[0, HOLD], [24 + i * 4, HOLD], [34 + i * 4, pose(HOLD, { headPitch: 0.5 })], [50 + i * 4, pose(HOLD, { headYaw: i % 2 ? 0.7 : -0.7 })], [K0 + i * 4, HOLD], [K0 + i * 4 + 7, FLINCH], [K0 + i * 4 + 22, KNEES]] }, t); });
        person(c, { kind: 'zombie', at: [3.5, 0, 0.75], yaw: Math.PI - 0.3, seed: 9, idle: true, keys: [[0, MARCH], [K0 + 4, MARCH], [K0 + 16, pose(MARCH, { headYaw: -0.8, lean: -0.1, raiseR: 1.1 })]] }, t);
        person(c, me({ yaw: 0, step: true, path: [[0, [-2.0, 0, 0]], [16, [-0.92, 0, 0]], [30, [-0.92, 0, 0]], [44, [-1.4, 0, 0]], [82, [-1.4, 0, 0]], [90, [-0.9, 0, 0]], [116, [-1.1, 0, 0]]], keys: [[0, READY], [12, READY], [19, pose({ toR: [-0.2, 1.14, 0.05], kR: 1, lean: 0.14, twist: 0.2 })], [27, pose({ toR: [-0.2, 1.14, 0.05], kR: 1, lean: 0.14, twist: 0.2 })], [40, READY], [82, READY], [88, pose({ raiseR: 1.2, bendR: 1.7, twist: -0.35 })], [K0, pose({ toR: [-0.2, 1.12, 0.03], kR: 1, lean: 0.24, twist: 0.4 })], [100, pose({ toR: [-0.2, 1.12, 0.03], kR: 0.9, lean: 0.2, twist: 0.4 })], [118, READY]] }, 14, u => 6 - 2 * smooth(18, 28, u) + 2 * smooth(110, 126, u)), t);
        knock(c, [-0.2, 1.1, 0], [-1, 0.2, 0], K0, t, 1.2); spots.forEach((p, i) => skirt(c, add(p, [0.2, 0, 0]), K0 + 8 + i * 4, t, 1.1, 24, RUST, 11 + i * 3));
      }
    },
  });

  // ---------------------------------------------------------------- 12. Taken Apart
  scene({
    id: 'takenapart', name: 'Taken Apart', kind: 'Signature · Level 10', length: 200, night: false,
    cam: { target: [-0.25, 1.05, 0], yaw: -Math.PI / 2 + 0.42, pitch: 0.09, dist: 4.4 },
    about: 'One palm over the heart, and then you put your hands down. For 6 seconds you don\'t have to do anything. Whatever it tries is the thing that goes: the sword as it swings, the arm as it grabs, the leg as it steps, the helmet as it looks up to see what is happening. Then you push it over with one finger.',
    beats: [[0, 'The best-armoured one they have'], [18, 'One palm over the heart'], [32, 'You put your hands down'], [52, 'It swings. The sword stays behind'], [80, 'It grabs. Its shoulders come off'], [104, 'It steps. The leg isn\'t up to it'], [132, 'It looks up'], [156, 'One finger']],
    build: ['Range: a touch. It costs 40 stamina and all your streaks, and they come home one at a time as the pieces fall.', 'It is what the foe does that breaks it: a foe that stands still and keeps its guard up loses only its breastplate. Other players soon learn to stand still, which is also a win.', 'On a boss the next four things it tries each go wrong instead (its own named places), and the finger is a heavy hit.', 'You can\'t attack while it runs; you can walk, dodge, and be hit by others.'],
    draw(c, t) {
      const T = laid([P3(2.9, 19.5, 0.8), [1, 0, 0], UP], 20, 0.034), K1 = 54, K2 = 82, K3 = 106, K4 = 134, F = 164;
      const brk = (k, from, dir, sp = 0.05) => ({ t: k, from, dir, speed: sp, sweep: 90 });
      const top = pose({ raiseR: 2.6, bendR: 0.5, item: 0.15, lean: -0.12, twist: -0.35, legR: -0.25, legL: 0.35 }), swing = pose({ raiseR: 1.2, bendR: 0.2, item: -0.9, lean: 0.24, twist: 0.3, legR: 0.45, kneeR: 0.4, legL: -0.4 });
      const guard = { kind: 'guard', lefty: true, yaw: Math.PI, seed: 3, idle: t < F, armour: FULL, hold: 'sword', touches: [T], hurt: [F], gone: { hold: brk(K1, P3(9, 12.6, -6), [0.25, 0.1, 0]), chest: brk(K2, P3(0, 23, -6), [0, 0, 0.3], 0.04), legs: brk(K3, P3(2, 6, 2), [0, 0, 0], 0.03), head: brk(K4, P3(4.8, 31, 0), [0.1, 0, 0], 0.03) },
        path: [[0, [0.1, 0, 0]], [K3 - 6, [0.1, 0, 0]], [K3 + 8, [-0.05, 0, 0]], [F, [-0.05, 0, 0]], [F + 12, [0.3, 0, 0]]],
        keys: [[0, HOLD], [24, pose(HOLD, { headPitch: 0.45 })], [38, pose(HOLD, { headPitch: 0.2 })], [48, top], [K1, top], [K1 + 7, swing], [K1 + 14, pose(swing, { headPitch: 0.35 })], [72, pose({ raiseR: 0.8, bendR: 0.8, raiseL: 0.6 })], [79, pose({ raiseL: 1.6, bendL: 0.1, raiseR: 1.55, bendR: 0.1, spreadR: 0.05, spreadL: 0.05, lean: 0.2, legR: 0.3, legL: -0.3 })], [K2 + 2, pose({ raiseL: 1.6, bendL: 0.1, raiseR: 1.55, bendR: 0.1, spreadR: 0.05, spreadL: 0.05, lean: 0.2, legR: 0.3, legL: -0.3 })], [K2 + 10, pose({ raiseL: 0.25, raiseR: 0.2, bendR: 0.15, bendL: 0.15, lean: 0.12, headPitch: 0.4 })], [K3 - 6, pose({ raiseL: 0.3, raiseR: 0.2, bendR: 0.15, bendL: 0.15, lean: 0.12 })], [K3, pose({ legR: 0.9, kneeR: 0.5, legL: -0.25, lean: 0.1, raiseR: 0.4, raiseL: 0.4 })], [K3 + 9, KNEES], [K4 - 8, KNEES], [K4, pose(KNEES, { headPitch: -0.45, lean: 0.15 })], [F - 4, pose(KNEES, { headPitch: -0.35, lean: 0.12 })], [F, pose(KNEES, { headPitch: -0.6, lean: 0.02 })], [F + 14, pose({ tumble: -1.45, legR: 1.0, kneeR: 1.4, legL: 0.5, kneeL: 1.3, raiseR: 0.8, raiseL: 0.8, spreadR: 0.8, spreadL: 0.8 })]] };
      const F0 = person(c, guard, t);
      const s0 = stateOf(guard, Math.min(t, F)), r0 = rig(s0.pos, s0.yaw, s0.pose), brow = onBone(r0.head, P3(4.3, 29.5, 0)), still = pose({ raiseR: 0.02, raiseL: 0.02, spreadR: 0.07, spreadL: 0.07, bendR: 0.12, bendL: 0.12, legR: 0.03, legL: -0.03, kneeR: 0, kneeL: 0, headPitch: 0.02 });
      const at = [-0.1, 1.2, -0.05];
      person(c, me({ yaw: 0, step: true, path: [[0, [-2.0, 0, 0.05]], [17, [-0.86, 0, 0.05]], [30, [-0.86, 0, 0.05]], [40, [-1.12, 0, 0.05]], [150, [-1.12, 0, 0.05]], [158, [-0.9, 0, 0.05]], [178, [-0.95, 0, 0.05]]], keys: [[0, READY], [12, READY], [20, pose({ toR: at, kR: 1, lean: 0.12, twist: 0.2 })], [29, pose({ toR: at, kR: 1, lean: 0.12, twist: 0.2 })], [40, still], [K1 - 2, still], [K1 + 4, pose(still, { headPitch: -0.06 })], [100, still], [K3 + 6, pose(still, { headPitch: 0.22 })], [150, pose(still, { headPitch: 0.25 })], [F - 2, pose({ toR: brow, kR: 1, lean: 0.05, headPitch: 0.25, raiseL: 0.02, bendL: 0.12, legR: 0.1, legL: -0.1 })], [F + 5, pose({ toR: brow, kR: 1, lean: 0.07, headPitch: 0.25, raiseL: 0.02, bendL: 0.12, legR: 0.1, legL: -0.1 })], [F + 18, pose(still, { headPitch: 0.4 })]] }, 10, u => 6 - 6 * smooth(19, 30, u) + 1.5 * (smooth(66, 74, u) + smooth(94, 102, u) + smooth(118, 126, u) + smooth(148, 156, u))), t);
      const R = [-1.12, 0.9, 0.35];
      home(c, [0.0, 1.5, 0.3], R, K1 + 6, t, 14, 21, 0.4); home(c, [0.1, 1.0, 0], R, K2 + 6, t, 14, 31, 0.4); home(c, [0, 0.4, 0], R, K3 + 6, t, 14, 41, 0.4); home(c, [-0.1, 1.1, 0], R, K4 + 6, t, 14, 51, 0.3);
      skirt(c, [0.1, 0, 0.1], K2 + 12, t, 1.1, 30, RUST); skirt(c, [-0.1, 0, 0], K3 + 8, t, 1.0, 26, RUST, 17); knock(c, brow, [-1, 0.1, 0], F, t, 0.5); skirt(c, [1.1, 0, 0], F + 12, t, 1.4, 34, EARTH);
      if (F0) heap(c, [0.1, 0, 0.05], 0.55, 0.09, smooth(K2 + 24, K4 + 30, t), 5);
    },
  });

  // ---------------------------------------------------------------- 13. Gone Grey
  scene({
    id: 'gonegrey', name: 'Gone Grey', kind: 'Overcharge', length: 180, night: false,
    options: [{ key: 'end', label: 'Then', values: [['give', 'Give it away'], ['keep', 'Hold on too long']] }],
    cam: { target: [0.5, 1.0, 0], yaw: -Math.PI / 2 + 0.24, pitch: 0.14, dist: 6.2 },
    about: 'Every streak full, and you let them have the rest of you. For 8 seconds you are grey from head to foot. Touches cost nothing, one crosses a foe in a second, a blade that hits you is the one that breaks, and the ground goes old under your feet. But the same edge is coming for you. When the time is up it runs over you, and you are Worn: slow, stooped, easy to hurt. Unless you give it to someone first. Age has to go somewhere.',
    beats: [], beatsFor: o => [[0, 'Every streak full'], [10, 'You put your palms together'], [18, 'The grey goes over the rest of you'], [44, 'A sword on your shoulder: the sword breaks'], [52, 'The back of your hand'], [72, 'A touch in passing'], [96, 'The green edge comes back, over you'], ...(o.end === 'give' ? [[112, 'You get hold of the last one'], [122, 'and it takes the lot'], [142, 'There is nothing left of it. You are yourself']] : [[112, 'and there is nobody close enough to give it to'], [128, 'Worn. You can\'t run, and everything hurts more'], [150, 'and it has all day']])],
    build: ['Press Handprint and Bare Hand together with every streak full. 8 seconds.', 'Worn: your four places are old for 6 seconds, and a second more for every second you went past 8.', 'Given away, the foe that takes it is old in every place at once and at its end: a monster falls to ash, a player or a boss takes one heavy hit. Your streaks go with it.', 'You can end it early by giving it away early.'],
    draw(c, t) {
      const give = this.opt.end === 'give', still = pose({ raiseR: 0.05, raiseL: 0.05, spreadR: 0.12, spreadL: 0.12, bendR: 0.2, bendL: 0.2 });
      const path = [[0, [-2.2, 0, 0]], [34, [-2.2, 0, 0]], [48, [-1.6, 0, 0]], [56, [-1.45, 0, 0]], [78, [0.1, 0, 0]], [98, [1.15, 0, 0]], [give ? 114 : 120, give ? [1.72, 0, 0] : [1.35, 0, 0]], [give ? 160 : 170, give ? [1.6, 0, 0] : [1.3, 0, 0]]];
      // old ground in every footstep
      const walkedTo = u => way(path, u), steps = []; { let d = 0, n = 0, p = walkedTo(34); for (let u = 35; u < 100; u++) { const q = walkedTo(u); d += dist(p, q); p = q; if (d > 0.42 * (n + 1)) { steps.push(touch([q[0], 0, n % 2 ? 0.13 : -0.13], u, 0.03, { print: false, max: 0.42 + 0.1 * hash(9, n) })); n++; } } }
      soil(c, steps, t, { s: 0.1, heal: smooth(140, 176, t) * 0.5 });
      const w0 = 96, W = give ? drawnBack(w0, 121, 138) : { at: ZERO, t0: w0, max: 99, dies: 1e9, print: false, R: u => 1.35 * smooth(w0, w0 + 26, u), when: () => 1e9, far: handsFar };
      const all0 = u => 1.7 * smooth(14, 34, u) * (u < w0 + 34 ? 1 : 0), G = { lv: 10, n: u => (u < w0 + 30 ? 6 : 0), all: all0 };
      const g1 = { t: 44, from: P3(14, 12.6, -6), dir: [0.3, 0.4, 0.2], speed: 0.06, sweep: 70 }, a1 = all(64, P3(2.9, 18, 0), [0.6, 0.1, -0.5], 0.06);
      const T1 = touch(P3(14, 12.6, -6), 43, 0.09, { print: false }), T1b = laid('chest', 53, 0.09);
      const sw = pose({ raiseR: 1.45, bendR: 0.2, item: -0.75, lean: 0.12, twist: 0.12, legR: 0.35, kneeR: 0.35, legL: -0.35 });
      const F1 = { kind: 'guard', lefty: true, seed: 2, turn: [[0, Math.PI], [54, Math.PI], [64, Math.PI + 0.5]], step: true, armour: FULL, hold: 'sword', touches: [T1, T1b], hurt: [54], path: [[0, [1.0, 0, 0.1]], [34, [-0.35, 0, 0.1]], [54, [-0.55, 0, 0.1]], [66, [-0.4, 0, -0.85]], [120, [-0.4, 0, -0.85]]], gone: Object.assign({}, a1, { hold: g1 }), keys: [[0, HOLD], [30, pose({ raiseR: 2.5, bendR: 0.5, item: 0.1, lean: -0.12, twist: -0.3 })], [36, pose({ raiseR: 2.5, bendR: 0.5, item: 0.1, lean: -0.12, twist: -0.3 })], [43, sw], [52, sw], [57, pose({ lean: -0.2, side: 0.3, raiseR: 1.2, raiseL: 1.0 })], [70, pose({ lean: 0.1, raiseR: 0.4, raiseL: 0.4 })], [88, KNEES]] };
      person(c, F1, t); knock(c, [-1.35, 1.5, 0.3], [0.3, 1, 0.2], 44, t, 0.7);
      const T2 = laid('head', 74, 0.08), g2 = all(94, P3(2.9, 18, 0), [0, 0, 0], 0.02);
      person(c, { kind: 'zombie', seed: 6, idle: true, step: true, turn: [[0, Math.PI], [74, Math.PI + 0.7]], touches: [T2], hurt: [74], path: [[0, [2.6, 0, -0.75]], [70, [0.75, 0, -0.75]], [110, [0.75, 0, -0.75]]], gone: g2, keys: [[0, MARCH], [70, MARCH], [77, pose({ lean: -0.28, headPitch: -0.4, raiseR: 1.2, raiseL: 1.2 })], [96, pose({ lean: 0.4, headPitch: 0.5, raiseR: 0.5, raiseL: 0.5, kneeR: 0.6, kneeL: 0.6, legR: 0.4, legL: 0.1 })], [116, KNEES]] }, t);
      const T3 = laid('chest', 120, 0.12), F3x = give ? 2.62 : 3.6;
      person(c, { kind: 'zombie', seed: 9, lefty: true, idle: true, step: true, yaw: Math.PI, armour: { helmet: true, chest: true }, hold: 'sword', touches: give ? [T3] : [], path: [[0, [5.2, 0, 0]], [give ? 110 : 178, [F3x - (give ? 0 : 0.9), 0, 0]], [180, [F3x - (give ? 0 : 0.9), 0, 0]]], gone: give ? { all: { t: 140, from: P3(2.9, 18, 0), dir: [0.6, 0.1, 0], speed: 0.03, sweep: 60 } } : null,
        keys: give ? [[0, HOLD], [108, pose({ raiseR: 1.9, bendR: 0.6, item: 0 })], [118, pose({ raiseR: 1.9, bendR: 0.6, item: 0, lean: -0.1 })], [128, pose({ raiseR: 1.0, bendR: 0.6, lean: -0.2, headPitch: -0.3, raiseL: 1.0 })], [140, pose({ raiseR: 0.7, bendR: 0.6, lean: -0.1, headPitch: -0.2, raiseL: 0.8, kneeR: 0.3, kneeL: 0.3 })]] : [[0, HOLD], [160, HOLD], [178, pose({ raiseR: 1.7, bendR: 0.6, item: 0 })]] }, t);
      const hands = [2.42, 1.2, 0.12], hands2 = [2.42, 1.2, -0.14], bent = pose({ lean: 0.62, headPitch: 0.35, kneeR: 0.9, kneeL: 0.8, legR: 0.6, legL: 0.3, raiseR: 0.7, raiseL: 0.6, bendR: 0.5, bendL: 0.5 }), back = [-0.85, 1.25, 0.05], face = [0.52, 1.62, -0.62];
      const grabbed = pose({ toR: hands, kR: 1, toL: hands2, kL: 1, lean: 0.3, legR: 0.5, kneeR: 0.45, legL: -0.4 });
      const pray = pose({ toR: [-1.82, 1.18, 0.03], toL: [-1.82, 1.18, -0.03], kR: 1, kL: 1, headPitch: 0.3, legR: 0.02, legL: -0.02 });
      person(c, { kind: 'hero', grey: G, worn: t > w0 ? W : null, yaw: 0, step: 0.8, path, keys: [[0, READY], [10, pray], [22, pray], [32, still], [42, still], [48, pose(still, { headYaw: 0.25 })], [51, pose({ raiseR: 1.3, bendR: 1.4, swingR: 0.7, twist: 0.4 })], [55, pose({ toR: back, kR: 1, twist: -0.3 })], [62, still], [70, pose({ toL: face, kL: 0.9, headYaw: -0.4 })], [77, pose({ toL: face, kL: 0.9, headYaw: -0.5 })], [86, still], [96, pose({ raiseR: 1.1, raiseL: 1.1, bendR: 0.9, bendL: 0.9, headPitch: 0.4 })], ...(give ? [[108, pose({ raiseR: 0.9, raiseL: 0.9, bendR: 0.9, bendL: 0.9, lean: 0.35 })], [118, grabbed], [140, pose(grabbed, { lean: 0.2 })], [152, pose({ raiseR: 1.1, raiseL: 1.1, bendR: 1.1, bendL: 1.1, headPitch: 0.35 })], [170, REST]] : [[108, pose({ lean: 0.3, headPitch: 0.4, raiseR: 0.9, raiseL: 0.9 })], [126, bent], [150, pose(bent, { headPitch: -0.1 })], [176, pose(bent, { headPitch: -0.2, raiseR: 1.2, bendR: 0.9 })]])] }, t);
      if (give) { skirt(c, [2.7, 0, 0], 150, t, 1.1, 30, ASH); heap(c, [2.7, 0, 0], 0.6, 0.13, smooth(152, 168, t), 9); }
      skirt(c, [-0.4, 0, -0.85], 74, t, 1.1, 26, RUST);
    },
  });

  // ---------------------------------------------------------------- 14. Handful
  const HX = -3.0, seg = (px, py, ax, ay, bx, by, r) => { const dx = bx - ax, dy = by - ay, k = clamp(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy), 0, 1); return Math.hypot(px - ax - dx * k, py - ay - dy * k) - r; };
  /** How far a spot of ground is outside the great hand (below 0: under it). It lies with its heel at HX and its fingers toward +x. */
  const handAt = (x, z) => { const u = x - HX, v = z; const palm = Math.max(Math.abs(u - 2.0) - 1.75, Math.abs(v + 0.05) - 1.65), round = Math.hypot(Math.max(0, Math.abs(u - 2.0) - 1.15), Math.max(0, Math.abs(v + 0.05) - 1.05)) - 0.62; let d = Math.min(Math.max(palm, round), 9); for (const f of [[3.4, -1.35, 6.3, -1.95, 0.38], [3.6, -0.45, 7.2, -0.62, 0.42], [3.6, 0.45, 7.0, 0.62, 0.42], [3.4, 1.25, 6.1, 1.85, 0.36], [1.2, 1.2, 3.3, 3.05, 0.42]]) d = Math.min(d, seg(u, v, ...f)); return d; };
  const HCELL = []; for (let i = -16; i < 20; i++) for (let j = -16; j < 16; j++) { const x = (i + 0.5) * 0.25, z = (j + 0.5) * 0.25; HCELL.push({ i, j, x, z, d: handAt(x, z), q: gcell(i, j, 0.25), g: 0.88 + 0.16 * hash(Math.floor(x) * 31 + 7, Math.floor(z) * 17 + 3) }); }
  const HGRID = new Map(HCELL.map(h => [h.i * 100 + h.j, h]));
  scene({
    id: 'handful', name: 'Handful', kind: 'Signature · Level 25', length: 170, night: false, ground: false,
    stage(c) { turf(c, (x, z) => x >= -4 && x < 5 && z >= -4 && z < 4); },
    cam: { target: [0.1, 0.1, 0], yaw: -Math.PI / 2 + 0.36, pitch: 0.55, dist: 10.2 },
    about: 'You hold up an open hand, and the ground up ahead takes the print of it, as long as a house. It fills in green from the heel to the fingertips, so everyone can see it coming. Then it sinks, and everything under it is old at once. Close your fist and all of it gives way. Between the fingers is safe, and friends learn to stand there.',
    beats: [[0, 'A crowd'], [14, 'You hold up your hand'], [20, 'Its print comes up on the ground, heel to fingertips'], [56, 'You lean on nothing, and it sinks'], [66, 'Everything under it goes old'], [84, 'Between the fingers, nothing has happened'], [112, 'You close your fist'], [118, 'All of it']],
    build: ['14 blocks long, up to 24 blocks away. The outline fills for 1.8 seconds before it presses, and its place is fixed when the outline starts.', '60 stamina, every 60 seconds.', 'Anyone between the fingers, friend or foe, is untouched. Friends under the hand are left alone too, but the ground still drops under them.', 'The ground comes back up after 20 seconds.'],
    draw(c, t) {
      const plan = clamp((t - 18) / 34, 0, 1), sink = smooth(55, 63, t), K0 = 114, shut = smooth(K0, K0 + 8, t), y0 = -0.42 * sink - 0.3 * shut, up = litK(c, UP);
      const low = (x, z) => (handAt(x, z) < 0 ? y0 : 0), R = t < 62 ? -1 : (t - 62) * 0.24;
      if (c.solid() && shut) quad3(c, [-3.1, y0 - 0.16, -2.2], [-3.1, y0 - 0.16, 3.4], [4.6, y0 - 0.16, 3.4], [4.6, y0 - 0.16, -2.2], EARTH_D, up);
      if (c.solid()) for (const h of HCELL) {
        const inside = h.d < 0, y = inside ? y0 - (shut ? 0.12 * h.q.h1 * shut : 0) : 0, lit1 = clamp((h.x - HX + 0.6) / 7.8, 0, 1) < plan, edge = Math.abs(h.d + 0.1) < 0.15 && t > 18;
        let col = mul(GRASS, h.g), k = up;
        if (inside && R > 0) { const b = R - Math.hypot(h.x - HX - 2.2, h.z) + h.q.wob * 0.7; if (b > 0) { col = b < 0.3 ? (h.q.h1 < 0.5 ? VERD : VERD_L) : h.q.crack < 0.05 ? EARTH_D : mixc(mixc(EARTH_D, EARTH, 0.5 + 0.7 * h.q.m), rgb(0x86663f), 0.4 * h.q.plate); if (shut) col = mixc(col, ASH, shut * (0.3 + 0.5 * h.q.h2)); } }
        else if (inside && lit1 && t < 64) col = mixc(col, VERD_D, 0.45 + 0.25 * h.q.h1);
        if (edge && lit1 && t < K0) { col = t < 62 ? (h.q.h1 < 0.4 ? VERD_L : VERD) : mixc(h.q.h1 < 0.4 ? VERD_L : VERD, VERD_D, 0.5 * smooth(64, 100, t)); k = Math.max(0.6, up); }
        const x0 = h.i * 0.25, z0 = h.j * 0.25; quad3(c, [x0, y, z0], [x0, y, z0 + 0.25], [x0 + 0.25, y, z0 + 0.25], [x0 + 0.25, y, z0], col, k);
        if (inside && y < -0.01) for (const [a, b, p, q, n] of [[1, 0, [0.25, 0], [0.25, 0.25], [-1, 0, 0]], [-1, 0, [0, 0], [0, 0.25], [1, 0, 0]], [0, 1, [0, 0.25], [0.25, 0.25], [0, 0, -1]], [0, -1, [0, 0], [0.25, 0], [0, 0, 1]]]) { const o = HGRID.get((h.i + a) * 100 + h.j + b); if (!o || o.d >= 0) quad3(c, [x0 + p[0], y, z0 + p[1]], [x0 + q[0], y, z0 + q[1]], [x0 + q[0], 0, z0 + q[1]], [x0 + p[0], 0, z0 + p[1]], mul(DIRT, 0.7 + 0.3 * h.q.h2), litK(c, n)); }
      }
      if (c.glow() && c.daylight < 0.7 && t > 18 && t < K0) for (const h of HCELL) if (Math.abs(h.d + 0.1) < 0.15 && clamp((h.x - HX + 0.6) / 7.8, 0, 1) < plan) { const x0 = h.i * 0.25, z0 = h.j * 0.25, y = 0.04 + (h.d < 0 ? y0 : 0), a = 0.3 * (1 - 0.7 * smooth(70, 110, t)); c.quad([x0, y, z0], [x0 + 0.25, y, z0], [x0 + 0.25, y, z0 + 0.25], [x0, y, z0 + 0.25], VERD, a, a, a, a); }
      const crowd = [[-1.7, 0.6, 1], [-0.9, -0.7, 4], [0.1, 0.5, 7], [-0.2, -1.0, 2], [2.2, 0.55, 5], [2.7, -0.62, 8], [3.7, 0.65, 3], [2.4, -1.75, 6], [-0.6, 2.1, 9]];
      crowd.forEach(([x, z, s], i) => {
        const y = low(x, z), hit = handAt(x, z) < 0.05, d = Math.hypot(x - HX - 2.2, z), T = laid([P3(0, 0.5, 0), [1, 0, 0], UP], 62 + d * 4, 0.045, { print: false }), k = i % 3 === 0 ? 'guard' : i % 3 === 1 ? 'zombie' : 'skeleton', sol = k === 'guard', b = K0 + 2 + d * 1.2, base = sol ? HOLD : MARCH;
        person(c, { kind: k, px: 2, lefty: i % 2 === 0, at: [x, y, z], yaw: Math.PI + 0.5 * (hash(3, i) - 0.5), seed: s, idle: t < b, floor: y, armour: sol ? FULL : null, hold: sol ? 'sword' : null, touches: hit ? [T] : [], hurt: hit ? [b] : [], gone: hit ? all(b, P3(0, 4, 0), [0, 0, 0], 0.03) : null, keys: [[0, base], [55, base], [60, pose(base, { kneeR: 0.5, kneeL: 0.5, legR: 0.4, legL: 0.3, spreadR: 0.6, spreadL: 0.6 })], [76, pose(base, { lean: 0.1 })], [b, pose(base, { lean: 0.2, kneeR: 0.4, kneeL: 0.4, legR: 0.3, legL: 0.2 })], [b + 8, pose(KNEES, { lean: 0.6 })], [b + 20, pose(FLAT, { tumble: i % 2 ? 1.45 : -1.4 })]] }, t); if (hit) skirt(c, [x, y, z], b + 4, t, 1.0, 14, sol ? RUST : LEAF, 11 + i);
      });
      // a friend between two fingers
      person(c, { kind: 'friend', at: [2.6, 0, -0.03], yaw: Math.PI, seed: 4, idle: true, keys: [[0, READY], [56, READY], [66, pose({ raiseR: 1.0, raiseL: 1.0, spreadR: 0.9, spreadL: 0.9, headPitch: 0.45, legR: 0, legL: 0 })], [100, pose({ raiseR: 0.6, raiseL: 0.6, spreadR: 0.6, spreadL: 0.6, headYaw: 0.5, legR: 0, legL: 0 })], [126, REST]] }, t);
      const open = pose({ raiseR: 1.75, bendR: 0.05, spreadR: 0, lean: 0.02, raiseL: 0.2, headPitch: -0.05 }), press = pose({ raiseR: 1.35, bendR: 0.05, spreadR: 0, lean: 0.24, raiseL: 0.3, legR: 0.45, kneeR: 0.4, legL: -0.4 });
      const R1 = person(c, me({ at: [-5.0, 0, 0.1], yaw: 0, idle: true, keys: [[0, READY], [10, READY], [18, open], [50, open], [58, press], [106, press], [K0, pose({ raiseR: 1.5, bendR: 0.9, lean: 0.02, twist: -0.1, raiseL: 0.2 })], [130, pose({ raiseR: 1.5, bendR: 0.9, lean: 0.02, twist: -0.1, raiseL: 0.2 })], [150, READY]] }, 20, u => 8 - 6 * smooth(18, 60, u) + 4 * smooth(130, 150, u)), t);
      if (R1) home(c, [-1.0, 0, 0], R1.handR, 126, t, 26, 21, 1.5);
    },
  });

  // ---------------------------------------------------------------- 15. hidden techniques
  const COPPER_STEPS = [COPPER, rgb(0xa1786b), rgb(0x6c9a7e), rgb(0x52a385)];
  const ROOF = [0, 1, 2].map(n => built([-1.5 + n, 0, -0.2], [4, 4, 4], 0.25, () => 'copper'));
  scene({
    id: 'hidden', name: 'Found by Doing', kind: 'Hidden techniques', length: 140, night: false,
    options: [{ key: 'which', label: 'Technique', values: [['weather', 'Weathering'], ['dust', 'Gather Dust'], ['dud', 'Dud'], ['age', 'Act Your Age']] }],
    camFor: o => ({ weather: { target: [0, 0.85, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.24, dist: 4.6 }, dust: { target: [0, 1.0, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.12, dist: 4.8 }, dud: { target: [-0.1, 0.95, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.1, dist: 4.0 }, age: { target: [0, 0.95, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.1, dist: 4.3 } })[o.which],
    about: 'Seven things the game never tells you. Here are four. The other three: suspicious sand gives up what is in it, machines and redstone seize up, and an iron golem that is cracked and rusty can have the rust pulled out of it, and remembers.',
    beats: [],
    beatsFor: o => ({
      weather: [[0, 'Your own new copper'], [16, 'A hand on the first block'], [24, 'One touch, one step older, and it stays that way'], [48, 'Two for the second'], [84, 'Three for the last'], [116, 'Years of weather, in an afternoon']],
      dust: [[0, 'You stand still, and go on standing still'], [30, 'Dust settles on you'], [70, 'It goes straight past'], [100, 'You step out of it'], [106, 'and there you are']],
      dud: [[0, 'It is a second away from going off'], [18, 'You put your hand on its head'], [30, 'Whatever is in there has been in there for years'], [66, 'It tries again'], [84, 'Nothing. It is quite embarrassed']],
      age: [[0, 'The small fast one'], [20, 'A hand on its head'], [28, 'It grows up'], [70, 'Now it is slow, like all the others'], [96, 'which you can deal with']],
    })[o.which],
    build: ['Weathering is the only lasting thing this power does to blocks, and only to blocks you may build on: copper and cut stone and bricks, one step per touch. Waxed copper doesn\'t change.', 'Gather Dust: 20 seconds without moving. Monsters don\'t notice a statue. Players can, if they look hard: statues don\'t blink.', 'Dud works on creepers, lit TNT and grenades, within half a second of going off at the latest.'],
    draw(c, t) {
      const w = this.opt.which;
      if (w === 'weather') {
        const plan = [[18], [46, 62], [80, 94, 108]];
        ROOF.forEach((B, n) => { const ts = plan[n], done = ts.filter(k => t > k + 16).length, now = ts.find(k => t >= k && t <= k + 16), at = [-1.0 + n, 1.0, -0.06], R = now == null ? -1 : (t - now) * 0.085; copperBlock(c, B, done, now == null ? null : { at, R }, t); if (now != null) print(c, at, UP, [0, 0, 1], now, t, { until: now + 10, col: VERD_D }); });
        const lay = n => pose({ toR: [-1.0 + n, 1.05, -0.1], kR: 1, lean: 0.14, headPitch: 0.35 }), off = pose({ raiseR: 1.0, bendR: 0.9 });
        person(c, me({ yaw: Math.PI / 2, step: true, idle: true, path: [[0, [-1.6, 0, -1.2]], [14, [-0.65, 0, -0.62]], [32, [-0.65, 0, -0.62]], [42, [0.35, 0, -0.62]], [68, [0.35, 0, -0.62]], [77, [1.35, 0, -0.62]], [116, [1.35, 0, -0.62]], [132, [1.5, 0, -1.0]]], keys: [[0, READY], [12, READY], [18, lay(0)], [28, lay(0)], [34, off], [40, off], [46, lay(1)], [54, lay(1)], [58, off], [62, lay(1)], [68, lay(1)], [73, off], [80, lay(2)], [87, lay(2)], [90, off], [94, lay(2)], [101, lay(2)], [104, off], [108, lay(2)], [114, lay(2)], [128, READY]] }, 10, u => 6 - 2 * smooth(18, 110, u)), t);
      } else if (w === 'dust') {
        const D = smooth(18, 62, t), off = 102, still = pose({ raiseR: 0.9, raiseL: 0.35, bendR: 1.0, bendL: 0.5, legR: 0.12, legL: -0.12, headPitch: 0.05, headYaw: -0.25 });
        const G = { lv: 10, n: 6, all: u => (u < off ? 1.75 * D : 1.75) }, step = smooth(off, off + 10, t);
        // the dust keeps the shape of you for a moment after you have gone
        const statue = { kind: 'hero', grey: G, at: [0, 0, 0], yaw: 0, keys: [[0, still]], gone: { all: { t: off + 4, from: P3(2, 24, 0), dir: ZERO, speed: 0.02, sweep: 60 } } };
        if (t < off) person(c, Object.assign({}, statue, { gone: null }), t); else { person(c, statue, t); person(c, me({ yaw: 0, step: true, path: [[off, [0.05, 0, 0]], [off + 12, [0.95, 0, 0.25]], [140, [1.0, 0, 0.25]]], keys: [[off, still], [off + 8, READY], [off + 24, pose({ raiseR: 1.0, bendR: 1.4, raiseL: 0.9, bendL: 1.3, headPitch: 0.35 })]] }, 10, 6), t); }
        // it settles from above
        if (c.solid()) for (let i = 0; i < 60; i++) { const q = { h1: hash(140, i), h2: hash(141, i), h3: hash(142, i) }, e = ((t + q.h1 * 60) % 60) / 60; if (t < 10 || t > 70) continue; flake(c, { p: [(q.h2 - 0.5) * 1.1 + 0.05 * Math.sin(t * 0.1 + i), 2.6 - 2.4 * e, (q.h3 - 0.5) * 1.1], spin: t * 0.3, down: -1 }, 0.018, ASH_L, q); }
        person(c, { kind: 'zombie', seed: 3, idle: true, step: true, turn: [[0, Math.PI], [140, Math.PI]], path: [[0, [4.4, 0, -0.75]], [50, [1.0, 0, -0.75]], [66, [0.55, 0, -0.75]], [140, [-3.2, 0, -0.8]]], keys: [[0, MARCH], [50, MARCH], [58, pose(MARCH, { headYaw: -0.7, raiseR: 1.0, raiseL: 1.0 })], [66, pose(MARCH, { headYaw: -0.8, raiseR: 1.0, raiseL: 1.0 })], [76, MARCH]] }, t);
        skirt(c, [0, 0, 0], off + 14, t, 0.9, 30, ASH);
      } else if (w === 'dud') {
        const T = touch(P3(3, 26.2, 0), 20, 0.05, { n: UP, u: [1, 0, 0] }), hiss = t < 22 ? smooth(0, 20, t) : 0.0 + (1 - smooth(22, 40, t)), again = fade(t - 62, 14, 8, 6), swell = clamp(hiss + 0.7 * again, 0, 1), flash = t < 22 ? 0.5 * (Math.floor(t / 4) % 2) * hiss : 0.25 * again * (Math.floor(t / 3) % 2);
        const x = way([[0, [0.95, 0, 0]], [10, [0.55, 0, 0]], [86, [0.55, 0, 0]], [104, [0.85, 0, 0]]], t);
        creeper(c, x, Math.PI - 0.55, t, { touches: [T], swell, flash, sag: smooth(84, 100, t) });
        const hd = [x[0] - 0.12, 1.55 + 0.2 * swell, 0], e = t - 84;
        if (e > 0 && e < 30 && c.solid()) for (let i = 0; i < 26; i++) { const q = { h1: hash(150, i), h2: hash(151, i), h3: hash(152, i) }, a = q.h1 * TAU; flake(c, fallen([x[0], 1.5, 0], [0.05 * Math.cos(a) * q.h2, 0.04 + 0.05 * q.h3, 0.05 * Math.sin(a) * q.h2], e, q, 0.005), 0.03 * (1 - e / 31), q.h3 < 0.5 ? ASH : ASH_L, q); }
        person(c, me({ yaw: 0, step: true, idle: true, path: [[0, [-1.3, 0, 0]], [14, [-0.3, 0, 0.05]], [40, [-0.3, 0, 0.05]], [56, [-0.62, 0, 0.05]]], keys: [[0, pose(READY, { raiseR: 1.4 })], [12, pose({ raiseR: 1.9, bendR: 0.3 })], [20, pose({ toR: hd, kR: 1, lean: 0.08 })], [38, pose({ toR: hd, kR: 1, lean: 0.08 })], [52, REST], [64, pose(REST, { lean: -0.1, raiseR: 0.6, raiseL: 0.6, headPitch: 0.1 })], [90, pose(REST, { headPitch: 0.25 })], [140, pose(REST, { headPitch: 0.3, raiseR: 0.9, bendR: 1.7 })]] }, 10, u => 6 - smooth(20, 28, u)), t);
      } else {
        const at0 = 22, k = 0.5 + 0.5 * smooth(28, 58, t), T = touch(P3(0, 32.3, 0), at0, 0.05, { n: UP, u: [1, 0, 0] }), x = way([[0, [2.6, 0, 0]], [16, [0.42, 0, 0]], [70, [0.42, 0, 0]], [84, [0.62, 0, 0]]], t), run = t < 16 ? Math.sin(t * 1.3) : 0;
        const heal = { at: T.at, t0: at0, max: 99, n: T.n, u: T.u, print: false, flip: 1, size: 1, dies: 1e9, when: T.when, far: T.far, R: u => (u < 62 ? T.R(u) : T.R(62) * (1 - smooth(62, 84, u))) };
        person(scaled(c, x, k), { kind: 'zombie', at: x, yaw: Math.PI, seed: 4, proud: true, idle: true, touches: t < 84 ? [heal] : [], hurt: [102], keys: [[0, pose(MARCH, { lean: 0.15, legR: 0.9 * run, legL: -0.9 * run })], [16, pose(MARCH, { lean: 0.1 })], [28, pose(MARCH, { raiseR: 1.0, raiseL: 1.0, headPitch: -0.4 })], [58, pose({ raiseR: 0.8, raiseL: 0.7, headPitch: 0.3, lean: 0.05 })], [74, pose({ raiseR: 1.0, raiseL: 1.0, bendR: 0.9, bendL: 0.9, headPitch: 0.5 })], [90, MARCH], [102, MARCH], [110, FLINCH], [126, pose(FLAT, { tumble: -1.45 })]] }, t);
        const top = [x[0] - 0.02, 1.9 * k + 0.02, 0.04], away = pose({ raiseR: 0.9, raiseL: 0.8, bendR: 0.7, bendL: 0.7, lean: -0.1 });
        person(c, me({ yaw: 0, step: true, idle: true, path: [[0, [-0.5, 0, 0]], [56, [-0.5, 0, 0]], [66, [-0.62, 0, 0]], [94, [-0.62, 0, 0]], [101, [-0.36, 0, 0]], [120, [-0.5, 0, 0]]], keys: [[0, READY], [12, pose(READY, { raiseR: 1.0, headPitch: 0.4, lean: 0.12 })], [21, pose({ toR: top, kR: 1, lean: 0.24, headPitch: 0.4, legR: 0.35, legL: -0.3 })], [46, pose({ toR: top, kR: 1, lean: 0.08, headPitch: 0.1 })], [56, pose({ toR: top, kR: 0.9, headPitch: -0.1 })], [66, away], [94, pose({ raiseR: 1.2, bendR: 1.8, twist: -0.35 })], [102, pose({ toR: [0.42, 1.2, 0], kR: 1, lean: 0.2, twist: 0.4 })], [110, pose({ toR: [0.42, 1.2, 0], kR: 0.8, lean: 0.16, twist: 0.4 })], [126, READY]] }, 10, u => 6 - smooth(20, 30, u)), t);
        knock(c, [0.42, 1.2, 0], [-1, 0.2, 0], 102, t, 1);
      }
    },
  });
  /** A copper block `done` steps along, with the next step creeping over it from a touch. */
  function copperBlock(c, B, done, T, t) {
    if (!c.solid()) return;
    const { s } = B, half = s / 2;
    for (const v of B.V) for (let f = 0; f < 6; f++) {
      if (v.by[f]) continue; const [a, sg, u, w] = SIDE[f], n = [0, 0, 0]; n[a] = sg; const mid = v.r.slice(); mid[a] += sg * half; if (dot(n, sub(c.cam, mid)) <= 0) continue;
      for (let x = 0; x < 2; x++) for (let y = 0; y < 2; y++) {
        const p = mid.slice(); p[u] += -half + x * half; p[w] += -half + y * half; const e1 = p.slice(), e2 = p.slice(), e3 = p.slice(); e1[u] += half; e2[u] += half; e2[w] += half; e3[w] += half;
        const r = lerp(p, e2, 0.5), uu = v.g[u] + x, ww = v.g[w] + y, hh = hash(uu * 71 + a, ww * 37 + v.g[a]), rim = uu % 8 === 0 || ww % 8 === 0 || uu % 8 === 7 || ww % 8 === 7;
        const b = T ? T.R - dist(r, T.at) + ragged(r) : -1, lvl = Math.min(3, done + (b > 0.1 ? 1 : 0)), col = b > 0 && b < 0.1 ? (hh < 0.5 ? VERD : VERD_L) : mul(mixc(COPPER_STEPS[lvl], COPPER_STEPS[Math.max(0, lvl - 1)], hh > 0.72 && lvl ? 0.55 : 0), (rim ? 0.8 : 1) * (0.94 + 0.1 * hh));
        quad3(c, p, e1, e2, e3, col, litK(c, n));
      }
    }
  }

  // ---------------------------------------------------------------- 16. what it's made of
  const ROW = [['iron', 'iron'], ['copper', 'copper'], ['planks', 'wood'], ['bricks', 'stone'], ['gold', 'gold'], ['wax', 'waxed copper'], ['glass', 'glass']].map(([m], i) => built([-3.85 + i * 1.12, 0, -0.5], [4, 4, 4], 0.25, () => m));
  scene({
    id: 'madeof', name: 'What It\'s Made Of', kind: 'What rusts, what rots, and what never will', length: 170, night: false,
    cam: { target: [0, 0.75, 0], yaw: -Math.PI / 2 + 0.24, pitch: 0.22, dist: 6.7 },
    about: 'Iron rusts. Copper goes green, and stays green. Wood rots, stone crumbles. Gold, glass, obsidian and anything waxed don\'t age at all, and that is worth knowing on both sides: a soldier in a gold helmet keeps it, and a player who expects you can wax their armour with a honeycomb. Diamond and netherite do go, at half the speed.',
    beats: [[0, 'Iron, copper, wood, brick. Then gold, waxed copper and glass'], [14, 'You run a hand along the lot'], [48, 'The first four take it'], [64, 'It stops at the gold'], [112, 'A knock on each end'], [118, 'Four of them go'], [150, 'and three are as good as the day they were made']],
    build: ['A tag for each: rusts, greens, rots, crumbles, slow, never. The same tags read a player\'s armour, a mob\'s held item and a wall.', 'Waxing armour is new: a honeycomb on a piece in the crafting grid, good for ten of an Entropy\'s touches. It is worth it only against one, so nobody has to.'],
    draw(c, t) {
      const x = u => -4.6 + 9.4 * smooth(10, 84, u) * 1.0, when = X => { let u = 10; while (u < 84 && x(u) < X) u += 0.5; return u; };
      ROW.forEach((B, i) => {
        const X = -3.35 + i * 1.12, T = touch([X, 1.0, -0.36], when(X), 0.028, { n: UP, u: [1, 0, 0], print: i < 4 }), k0 = 114 + i * 2.5, fallsAt = i < 4 ? v => k0 + (1 - v.r[1]) * 5 + v.h1 * 6 : null;
        cubes(c, B, t, { touches: [T], drop: fallsAt, push: v => [0.03 * (v.h1 - 0.5), 0, 0.05 * (v.r[2] + 0.1)], sag: v => (i < 4 ? -0.08 * v.r[1] * smooth(k0 - 5, k0, t) : 0), sweep: 90 });
        if (i === 6 && c.soft()) { /* the glass keeps its shine */ const y = 0.5; c.quad([X - 0.3, y + 0.35, 0.51], [X - 0.1, y + 0.42, 0.51], [X - 0.28, y - 0.3, 0.51], [X - 0.42, y - 0.32, 0.51], [1, 1, 1], 0.35, 0.35, 0.1, 0.1); }
        if (i < 4) skirt(c, [X, 0, 0.1], k0 + 8, t, 0.9, 20, [RUST, VERD_D, LEAF, STONE][i], 60 + i);
      });
      const X = x(t), s = Math.sin(X * 3.2), walking = t > 11 && t < 84 ? 1 : 0, on2 = smooth(when(-3.6) - 4, when(-3.6), t) * (1 - smooth(82, 90, t));
      const back = turnTo([[0, 0], [86, 0], [96, Math.PI], [140, Math.PI], [152, Math.PI / 2]], t), P = t < 90 ? [X, 0, -1.02] : way([[90, [x(84), 0, -1.02]], [108, [0.35, 0, -1.05]], [150, [0.35, 0, -1.05]]], t), K0 = 113;
      const pz = t < 90 ? pose({ legR: 0.5 * s * walking, legL: -0.5 * s * walking, kneeR: 0.2, kneeL: 0.2, toR: [X + 0.08, 1.05, -0.42], kR: on2, headYaw: 0.35 * on2, headPitch: 0.2 }) : track([[90, READY], [104, READY], [109, pose({ raiseL: 1.7, bendL: 1.0, raiseR: 0.4 })], [K0, pose({ toL: [0.03, 1.04, -0.42], kL: 1, lean: 0.1, twist: -0.2 })], [120, pose({ toL: [0.03, 1.04, -0.42], kL: 1, lean: 0.1, twist: -0.2 })], [134, REST]], t);
      if (t >= 90 && t < 108) { const q = Math.sin(t * 0.7); pz.legR = 0.5 * q; pz.legL = -0.5 * q; }
      person(c, me({ move: () => ({ pos: P, yaw: back, pose: pz }) }, 10, u => 6 - 4 * smooth(14, 66, u) + 4 * smooth(124, 148, u)), t);
      knock(c, [0.03, 1.02, -0.3], UP, K0, t, 0.9);
    },
  });

  // ---------------------------------------------------------------- 17. Supers
  const SHED = built([2.6, 0, -3.4], [8, 8, 1], 0.25, () => 'planks'), POST2 = built([-3.6, 0, 1.6], [2, 9, 2], 0.25, () => 'bricks');
  scene({
    id: 'supers', name: 'Supers', kind: 'Super · one for each role', length: 180, night: false,
    options: [{ key: 'role', label: 'Role', values: [['all', 'Everything Goes'], ['none', 'Nothing Lands'], ['good', 'Good as New']] }],
    camFor: o => (o.role === 'all' ? { target: [0, 0.4, 0], yaw: -Math.PI / 2 + 0.34, pitch: 0.42, dist: 11.5 } : o.role === 'none' ? { target: [0, 1.1, 0], yaw: -Math.PI / 2 + 0.28, pitch: 0.2, dist: 8.2 } : { target: [0.35, 0.9, 0], yaw: -Math.PI / 2 + 0.26, pitch: 0.2, dist: 6.8 }),
    about: 'Offense, Everything Goes: the edge goes out from your hands as far as it can, over everything, and then it comes back, and on the way back it all gives way. Defense, Nothing Lands: for 10 seconds, whatever is thrown, shot or swung at anyone near you is old before it arrives. Support, Good as New: all the wear in your friends goes into you, and then into whoever put it there.',
    beats: [],
    beatsFor: o => ({
      all: [[0, 'Both hands down'], [20, 'Out it goes, over everything'], [70, 'As far as it can reach. Nothing has fallen'], [84, 'Then it comes back'], [130, 'and everything it passes gives way']],
      none: [[0, 'They have you, and they know it'], [16, 'You open your hands'], [24, 'Nothing new gets inside the ring'], [40, 'Arrows drop as sticks'], [78, 'A sword folds on a friend\'s arm'], [104, 'A bomb goes off like an old firework'], [150, 'Ten seconds of that']],
      good: [[0, 'Three friends, worn out, and one of them down'], [18, 'You hold out your arms'], [26, 'It all comes out of them'], [60, 'and into you'], [84, 'They stand up'], [100, 'You have never been so tired'], [112, 'So you give it to someone else']],
    })[o.role],
    build: ['Everything Goes: 24 blocks out in 3 seconds, back in 2. Friends, their gear, and blocks you may not break are passed over.', 'Nothing Lands: 12 blocks, 10 seconds, moves with you. Magic, fire and falling still work. A boss\'s big blow lands at half.', 'Good as New: 16 blocks. Mends half of everyone\'s hearts, gear by a tenth, lifts anyone downed, and clears every harmful effect. What you took goes into up to five foes in front of you as whole-body edges.'],
    draw(c, t) {
      const role = this.opt.role;
      if (role === 'all') {
        const max = 6.4, out = u => max * smooth(18, 72, u), back = u => max * (1 - smooth(86, 132, u)), T = touch(ZERO, 18, 0, { print: false }); T.R = u => (u < 18 ? -1 : out(u) + 0.12); T.far = p => Math.hypot(p[0], p[2]);
        T.when = d => { for (let u = 18; u < 90; u++) if (out(u) >= d) return u; return 1e9; }; T.dies = 76;
        const passes = d => { for (let u = 86; u < 140; u += 0.5) if (back(u) <= d) return u; return 1e9; };
        const inner = Object.assign({}, T, { R: u => (u < 86 ? T.R(u) : back(u)), dies: 1e9, box: undefined });
        // out: new earth goes old behind the edge. back: a second edge, and behind that the grass is coming up again
        soil(c, [inner], t, { s: 0.25 });
        if (t > 72) { const b = t < 86 ? max : back(t); if (c.solid()) for (let i = 0; i < 150; i++) { const a = i / 150 * TAU, r = b + 0.22 * (vn3(5, Math.cos(a) * 4, 0, Math.sin(a) * 4) - 0.5); const p = [Math.cos(a) * r, 0, Math.sin(a) * r]; c.box([p[0], 0.05, p[2]], 0.1, 0.05 + 0.05 * hash(8, i), 0.1, a, 0, 0, i % 3 ? VERD : VERD_L, 1); if (t > 86) for (let j = 0; j < 2; j++) { const q = { h1: hash(160 + j, i), h2: hash(162 + j, i), h3: hash(164 + j, i) }; flake(c, { p: [Math.cos(a) * (r + 0.7 * q.h1), 0.06 + 0.3 * q.h2 * q.h1, Math.sin(a) * (r + 0.7 * q.h1)], spin: t * 0.3, down: -1 }, 0.045, j ? ASH : EARTH, q); } } }
        tufts(c, meadow(110, -6, 6, -6, 5, 13), t < 86 ? [T] : [inner], t);
        const sD = v => passes(Math.hypot(v.r[0], v.r[2])) + v.h1 * 4; cubes(c, SHED, t, { touches: [T], drop: sD, push: v => mul(norm([-v.r[0], 0, -v.r[2]]), 0.03), sweep: 70 }); cubes(c, POST2, t, { touches: [T], drop: sD, push: v => mul(norm([-v.r[0], 0, -v.r[2]]), 0.03), sweep: 70 });
        [[1.9, 0.9, 1], [-1.7, -1.1, 4], [3.4, 2.0, 7], [-3.0, -2.6, 2], [0.4, 3.0, 5], [4.4, -1.2, 8], [-4.4, -0.3, 3], [0.8, -3.6, 9], [-1.6, 2.6, 6]].forEach(([x, z, s], i) => {
          const d = Math.hypot(x, z), k = i % 3 === 1 ? 'zombie' : 'guard', sol = k === 'guard', T1 = laid([P3(0, 0.5, 0), [1, 0, 0], UP], T.when(d), 0.06, { print: false }), b = passes(d), base = sol ? HOLD : MARCH;
          person(c, { kind: k, px: 2, lefty: i % 2 === 0, at: [x, 0, z], yaw: Math.atan2(-z, -x), seed: s, idle: t < b, armour: sol ? FULL : null, hold: sol ? 'sword' : null, touches: [T1], hurt: [b], gone: all(b, P3(-2, 10, 0), norm([-x, 0, -z]), 0.05), keys: [[0, base], [b, base], [b + 6, FLINCH], [b + 20, i % 2 ? KNEES : pose(FLAT, { tumble: 1.45 })]] }, t); skirt(c, [x, 0, z], b + 6, t, 1.1, 14, sol ? RUST : LEAF, 90 + i);
        });
        const slam = pose({ legR: 1.4, kneeR: 1.5, legL: -0.1, kneeL: 1.5, lean: 1.1, headPitch: -0.75, toR: [0.5, 0.05, 0.3], toL: [0.5, 0.05, -0.3], kR: 1, kL: 1 });
        person(c, me({ at: [-0.2, 0, 0], yaw: 0, idle: true, keys: [[0, READY], [8, pose({ raiseR: 2.7, raiseL: 2.7, bendR: 0.3, bendL: 0.3, lean: -0.12, headPitch: -0.2 })], [12, pose({ raiseR: 2.7, raiseL: 2.7, bendR: 0.3, bendL: 0.3, lean: -0.12, headPitch: -0.2 })], [18, slam], [80, slam], [90, pose(READY, { raiseR: 1.1, raiseL: 1.1, headPitch: 0 })], [132, pose({ raiseR: 1.2, raiseL: 1.2, bendR: 1.2, bendL: 1.2 })], [150, READY]] }, 20, u => 8 - 8 * smooth(18, 70, u) + 8 * smooth(100, 138, u)), t);
      } else if (role === 'none') {
        const RR = 3.1, k = smooth(18, 30, t) * (1 - smooth(160, 172, t));
        // the ring: a creeping lip on the ground, always moving round, and only as wide as a hand
        if (k > 0) soil(c, [{ at: ZERO, t0: 0, dies: 1e9, print: false, R: () => 0.16, far: p => Math.abs(Math.hypot(p[0], p[2]) - RR * k - 0.1 * Math.sin(Math.atan2(p[2], p[0]) * 9 + t * 0.06)) + 0.0, box: () => [-RR - 0.5, RR + 0.5, -RR - 0.5, RR + 0.5] }], t, { s: 0.1, wob: 0.22 });
        const op = pose({ raiseR: 1.3, raiseL: 1.3, spreadR: 0.9, spreadL: 0.9, bendR: 0.25, bendL: 0.25, headPitch: -0.12, legR: 0.12, legL: -0.12 });
        person(c, me({ at: [0, 0, 0], yaw: 0, idle: true, keys: [[0, READY], [12, READY], [20, op], [158, op], [172, READY]] }, 20, u => 8 - 7 * smooth(20, 160, u)), t);
        const swingT = 78, FRp = [1.55, 0, 0.5];
        const T = touch(P3(16, 12.6, -6), 71, 0.13, { print: false, max: 1.0 }), g = { hold: { t: swingT, from: P3(14, 12.6, -6), dir: [0.3, 0.3, 0.2], speed: 0.05, sweep: 60 } }, up = pose({ raiseR: 2.5, bendR: 0.5, item: 0.1, lean: -0.12, twist: -0.3 }), dn = pose({ raiseR: 1.3, bendR: 0.2, item: -0.8, lean: 0.2, twist: 0.3, legR: 0.35, kneeR: 0.35, legL: -0.35 });
        person(c, { kind: 'guard', lefty: true, seed: 2, idle: true, step: true, yaw: Math.PI, armour: FULL, hold: 'sword', touches: [T], gone: g, path: [[0, [5.4, 0, 0.5]], [66, [2.75, 0, 0.5]], [100, [2.75, 0, 0.5]], [130, [3.5, 0, 0.6]]], keys: [[0, HOLD], [60, HOLD], [70, up], [73, up], [swingT + 1, dn], [96, pose(dn, { headPitch: 0.5, lean: 0.05 })], [130, REST]] }, t);
        person(c, { kind: 'friend', at: FRp, yaw: 0, seed: 5, idle: true, keys: [[0, READY], [66, READY], [73, pose({ raiseL: 2.0, bendL: 1.2, raiseR: 2.0, bendR: 1.2, lean: -0.2, headPitch: 0.4, kneeR: 0.5, kneeL: 0.5, legR: 0.4, legL: 0.1 })], [90, pose({ raiseL: 2.0, bendL: 1.2, raiseR: 2.0, bendR: 1.2, lean: -0.15, headPitch: 0.3, kneeR: 0.4, kneeL: 0.4, legR: 0.35, legL: 0.05 })], [104, pose({ raiseR: 0.9, bendR: 1.2, headPitch: 0.2 })], [130, READY]] }, t); person(c, { kind: 'other', at: [-1.1, 0, -1.1], yaw: 2.6, seed: 8, idle: true, keys: [[0, READY]] }, t); knock(c, [2.0, 1.55, 0.6], [1, 0.5, 0], swingT, t, 0.8);
        // arrows from all round
        for (let i = 0; i < 16; i++) {
          const s = 26 + i * 7.5, e = t - s; if (e < 0) continue; const a = Math.PI * (0.92 + 1.16 * hash(180, i)), aim = [0.7 * Math.cos(i * 2.4), 1.2, 0.7 * Math.sin(i * 2.4)], src = [Math.cos(a) * 8, 2.6, Math.sin(a) * 8], v = 0.42, len0 = dist(src, aim), p = lerp(src, aim, clamp(e * v / len0, 0, 1)), dd = Math.hypot(p[0], p[2]), age = clamp((RR + 0.5 - dd) / 1.7, 0, 1), dir = norm(sub(aim, src)), stop = RR - 1.2 - 0.4 * hash(181, i);
          if (dd > stop) arrow(c, sub(p, [0, 1.0 * age * age, 0]), [dir[0], dir[1] - 0.7 * age * age, dir[2]], age, t, 200 + i);
          else { const q0 = norm([p[0], 0, p[2]]), e2 = (stop - dd) / v; for (let j = 0; j < 11; j++) { const q = { h1: hash(182 + i, j), h2: hash(183 + i, j), h3: hash(184 + i, j) }; const F = fallen([q0[0] * stop + 0.07 * j * q0[0], 0.5, q0[2] * stop + 0.07 * j * q0[2]], [0.03 * (q.h1 - 0.5), 0.02, 0.03 * (q.h3 - 0.5)], e2, q); flake(c, F, 0.045, mul(j < 2 ? RUST : q.h2 < 0.5 ? LEAF : ASH, 0.75), q); } }
        }
        // and a bomb, which fizzles
        const bs = 88, bl = 104, be = clamp((t - bs) / (bl - bs), 0, 1); if (t > bs && t < bl + 34) { const p = [mixN(-6.5, -2.0, be), 0.18 + 2.2 * Math.sin(Math.PI * be) * (1 - 0.2 * be), mixN(3, 1.0, be)], old2 = smooth(0.55, 1, be); if (t < bl + 4) c.box(p, 0.17, 0.17, 0.17, t * 0.2 * (1 - be), t * 0.3 * (1 - be), 0, mixc(rgb(0xb23b2e), LEAF, old2), 1); const e = t - bl - 4; if (e >= 0 && c.solid()) for (let i = 0; i < 30; i++) { const q = { h1: hash(190, i), h2: hash(191, i), h3: hash(192, i) }, a = q.h1 * TAU; flake(c, fallen(p, [0.05 * Math.cos(a) * q.h2, 0.05 + 0.05 * q.h3, 0.05 * Math.sin(a) * q.h2], e, q, 0.006), 0.05 * (1 - e / 31), q.h3 < 0.5 ? ASH : LEAF, q); } }
      } else {
        const mend = d => u => 1.5 * (1 - smooth(28 + d, 66 + d, u)), friends = [[[1.15, 0, -0.95], 'friend', 3, 2], [[-1.1, 0, 0.75], 'other', 6, 8], [[-0.9, 0, -1.15], 'friend', 9, 14]], hands = [];
        const G = { lv: 20, n: 8, all: u => 1.7 * smooth(34, 84, u) * (1 - smooth(116, 130, u)) }, op = pose({ raiseR: 0.6, raiseL: 0.6, spreadR: 1.0, spreadL: 1.0, bendR: 0.4, bendL: 0.4, headPitch: 0.1 }), tired = pose({ raiseR: 0.4, raiseL: 0.4, lean: 0.35, headPitch: 0.4, kneeR: 0.4, kneeL: 0.4, legR: 0.3, legL: 0.1 });
        const foes = [[3.3, 0.1, 1], [4.0, -1.0, 4], [4.1, 1.1, 7]];
        const push = pose({ toR: [1.9, 1.25, 0.18], toL: [1.9, 1.25, -0.18], kR: 1, kL: 1, lean: 0.34, legR: 0.6, kneeR: 0.5, legL: -0.5 });
        const H = person(c, { kind: 'hero', grey: G, yaw: 0, idle: true, step: true, path: [[0, [0, 0, 0]], [100, [0, 0, 0]], [113, [1.35, 0, 0]], [150, [1.3, 0, 0]]], keys: [[0, READY], [12, READY], [22, op], [80, op], [94, tired], [104, tired], [109, pose({ raiseR: 1.2, raiseL: 1.2, bendR: 1.7, bendL: 1.7 })], [115, push], [128, push], [148, READY]] }, t);
        friends.forEach(([p, k, s, d], i) => {
          const D = Object.assign(drawn(PLACE.chest, mend(d)), { t0: 0 }), dn = i === 1, up2 = 66 + d, worn = pose({ lean: 0.6, headPitch: 0.4, kneeR: 0.8, kneeL: 0.75, legR: 0.55, legL: 0.3, raiseR: 0.4, raiseL: 0.3, bendR: 0.6, bendL: 0.5 }), start = dn ? pose(FLAT, { tumble: 1.45, raiseR: 1.2, raiseL: 0.9 }) : worn;
          person(c, { kind: k, at: p, yaw: Math.atan2(-p[2], -p[0]), seed: s, idle: true, proud: true, touches: [D], keys: [[0, start], [dn ? 40 : 34, start], [dn ? 66 : up2, dn ? KNEES : pose({ lean: 0.1, raiseR: 0.6, raiseL: 0.6, bendR: 0.9, bendL: 0.9 })], [up2 + 18, REST]] }, t);
          for (let j = 0; j < 4; j++) home(c, add(p, [0, dn ? 0.4 : 0.9, 0]), () => (H ? (i % 2 ? H.handR : H.handL) : [0, 1, 0]), 28 + d + j * 9, t, 14, 200 + i * 10 + j, 0.4);
        });
        foes.forEach(([x, z, s], i) => { const T = laid('chest', 116 + i * 3, 0.09, { print: i === 0 }), b = 142 + i * 5, sol = i !== 1; person(c, { kind: sol ? 'guard' : 'zombie', lefty: z >= 0, yaw: Math.PI, seed: s, idle: true, step: true, armour: sol ? FULL : null, hold: sol ? 'sword' : null, touches: [T], gone: all(b, P3(2.9, 18, 0), [0.4, 0, 0], 0.03), path: [[0, [x + 1.4, 0, z * 1.3]], [112, [x - 1.25 + (i ? 0.35 : 0), 0, z]], [118, [x - 1.25 + (i ? 0.35 : 0), 0, z]], [130, [x - 0.8 + (i ? 0.35 : 0), 0, z * 1.1]]], keys: [[0, sol ? HOLD : MARCH], [114, sol ? pose(HOLD, { raiseR: 1.6 }) : MARCH], [122, FLINCH], [138, pose({ lean: 0.35, headPitch: 0.3, kneeR: 0.5, kneeL: 0.5, legR: 0.4, legL: 0.2 })], [b + 12, KNEES]] }, t); skirt(c, [x - 0.8, 0, z], b + 8, t, 1.0, 20, sol ? RUST : LEAF, 70 + i); });
        if (c.soft()) { const e = t - 115; if (e >= 0 && e < 11) c.ring([1.98, 1.22, 0], [1, 0, 0], 0.2 + 0.14 * e, 0.12, 0, TAU, ASH_L, 0.6 * (1 - e / 11)); }
      }
    },
  });
  // the helpers reactions.js draws this power with
  (K.parts = K.parts || {}).entropy = { VERD, VERD_L, VERD_D, RUST, RUST_D, ASH, ASH_L, ASH_D, touch, behind, tone, old, ragged, mottle, laid, person, rig, track, way, flown, onBone, soil, tufts, turf, built, cubes, print, knock, skirt, home, heap, me, REST, READY, RUN, FLINCH, KNEES, FLAT, PALM, pose, PLACE, FULL, gcell, flake, fallen, quad3, litK, drawnBack };
  window.SKETCHES = { power: 'Entropy', scenes, fit: 1.6 };
}
