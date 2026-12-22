// Redshift's effect sketches (docs/redshift.md). Everything Redshift draws follows six rules, so it reads as one power:
//  1. Teal is coming, ember red is leaving, magenta is here. No other colours but the runner's own.
//  2. A smear, never a line: broad bands in the runner's own colours, as in a long photograph. No bolts, no gold.
//  3. Rings bunch ahead and spread behind. Areas are telegraphed by rings bunching up on the spot.
//  4. What the light strikes answers: a teal disc pressed flat on the near side, a magenta flash, then a red smear out of the
//     far side, along the road.
//  5. The body stops first. Dust, wind, rings and light all get there after it.
//  6. Red runs slow. In Slow Light everything is ember red but the runner and their friends; what still moves wears its own
//     light, pressed teal in front and drawn out red behind.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotY, mv, PX } = K;

  // ---------------------------------------------------------------- palette (one per power)
  // coming (teal), here (hot magenta), leaving (ember red). Never pure blue beside red and white: together they read as a flag.
  const TEAL_D = [0.0, 0.32, 0.36], TEAL = [0.04, 0.82, 0.74], MINT = [0.5, 1, 0.9], HOT = [1, 0.2, 0.66];
  const RED = [0.97, 0.09, 0.09], RED_D = [0.55, 0.02, 0.05], EMBER = [0.24, 0.01, 0.03], DUSK = [0.4, 0.14, 0.62], DARK = [0.008, 0.008, 0.016];
  const STONE = rgb(0x7d7d80), DIRT = rgb(0x7a573a), WOOD = rgb(0x5b4127), LEAF = rgb(0x3f7a33), PATH = rgb(0x9a8152), WATER = [0.12, 0.3, 0.55];
  // The runner's own colours up the body, feet to head: [up to this height, colour]. In the mod they come from the skin.
  const S0 = K.SKIN.hero, BANDS = [[0.14, S0.shoe], [0.7, mul(S0.legs, 1.7)], [1.16, mul(S0.shirt, 1.7)], [1.3, mul(S0.trim, 0.6)], [1.41, mul(S0.shirt, 1.7)], [1.72, S0.skin], [3, S0.hair]];
  const band = y => BANDS.find(b => y <= b[0])[1];

  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const wrap = a => Math.atan2(Math.sin(a), Math.cos(a));
  const chest = (p, y = 1.2) => [p[0], p[1] + y, p[2]];
  const mixN = (a, b, k) => a + (b - a) * k;
  const camAxis = (c, at) => norm(sub(c.camera(), at));
  /** Smooth noise along x, 0 to 1. */
  const vn = (seed, x) => { const i = Math.floor(x), f = x - i, k = f * f * (3 - 2 * f); return hash(seed, i) * (1 - k) + hash(seed, i + 1) * k; };
  /** A quad with a colour and an alpha at each corner. */
  function vq(c, p, col, al) {
    c.v(p[0], col[0], al[0]); c.v(p[1], col[1], al[1]); c.v(p[2], col[2], al[2]);
    c.v(p[0], col[0], al[0]); c.v(p[2], col[2], al[2]); c.v(p[3], col[3], al[3]);
  }

  // ---------------------------------------------------------------- the path of a run
  /** A path through points (a smooth curve, or as given if raw): where it is, which way it goes and how it turns at s blocks along. */
  function mkPath(pts, raw) {
    const out = [];
    if (raw) out.push(...pts);
    else {
      const n = pts.length;
      for (let i = 0; i + 1 < n; i++) {
        const a = pts[Math.max(0, i - 1)], b = pts[i], d = pts[i + 1], e = pts[Math.min(n - 1, i + 2)], m = Math.max(4, Math.ceil(dist(b, d) * 4));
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
      if (s <= 0) return add(out[0], mul(norm(sub(out[1], out[0])), s));
      if (s >= L) return out[out.length - 1];
      let lo = 0, hi = cum.length - 1;
      while (hi - lo > 1) { const m = (lo + hi) >> 1; if (cum[m] <= s) lo = m; else hi = m; }
      return lerp(out[lo], out[hi], (s - cum[lo]) / Math.max(1e-6, cum[hi] - cum[lo]));
    };
    const dir = s => { const x = clamp(s, 0.12, L - 0.12); return norm(sub(at(x + 0.12), at(x - 0.12))); };
    const yaw = s => { const d = dir(s); return Math.atan2(d[2], d[0]); };
    return {
      len: L, at, dir, yaw,
      turn: s => wrap(yaw(s + 0.45) - yaw(s - 0.45)),
      /** How far along the path comes nearest to p (between a and b). */
      near(p, a = 0, b = L) { let best = a, bd = 1e9; for (let s = a; s <= b; s += 0.1) { const q = at(s), d = Math.hypot(q[0] - p[0], q[2] - p[2]); if (d < bd) { bd = d; best = s; } } return best; },
    };
  }
  const clearOn = (P, a, b, k) => { P.clear = s => mixN(1, k, smooth(a - 0.6, a + 0.6, s) * (1 - smooth(b - 0.6, b + 0.6, s))); return P; };
  /** Points round a circle, from one angle to another, for paths that swing round something. */
  const circle = (o, r, a0, a1, r1 = r) => { const n = Math.ceil(Math.abs(a1 - a0) * r * 4) + 2; return Array.from({ length: n + 1 }, (_, i) => { const k = i / n, a = mixN(a0, a1, k), q = mixN(r, r1, k); return [o[0] + Math.cos(a) * q, o[1], o[2] + Math.sin(a) * q]; }); };
  const straight = (a, b) => { const n = Math.max(1, Math.ceil(dist(a, b) * 4)); return Array.from({ length: n }, (_, i) => lerp(a, b, i / n)); };

  // ---------------------------------------------------------------- the body
  const BOX_FACES = [[0, 2, 3, 1], [4, 5, 7, 6], [0, 1, 5, 4], [2, 6, 7, 3], [0, 4, 6, 2], [1, 3, 7, 5]];
  /** A figure drawn see-through in this pass, each face coloured by f(its lit colour): the faces turned to the camera, or (hull) the ones turned away, which on a grown figure show only as a rim round the body. */
  function tinted(c, kind, pos, yaw, pose, a, f, grow = 1, hull = false) {
    if (c.solid() || a <= 0.003) return;
    K.figure({
      solid: () => true,
      boxM: (at, h, M, col) => {
        const k = [];
        for (let i = 0; i < 8; i++) k.push(add(at, mv(M, [(i & 1 ? 1 : -1) * h[0] * grow, (i & 2 ? 1 : -1) * h[1] * grow, (i & 4 ? 1 : -1) * h[2] * grow])));
        for (const q of BOX_FACES) {
          const A = k[q[0]], B = k[q[1]], D = k[q[2]], E = k[q[3]], n = norm(cross(sub(B, A), sub(E, A)));
          if (dot(n, sub(c.camera(), A)) <= 0 !== hull) continue;
          c.quad(A, B, D, E, f(c.lit(n[0], n[1], n[2], col)), a, a, a, a);
        }
      },
    }, kind, pos, yaw, pose);
  }
  /** Rule 1 as a colour: h from -1 (long gone, an ember) by 0 (its own colour) to 1 (almost here, pale teal). */
  const heat = h => h < 0 ? mixc(RED, mixc(RED_D, EMBER, clamp(-h * 2 - 1, 0, 1)), clamp(-h * 1.5, 0, 1)) : mixc(TEAL, MINT, h);
  /** A late image: the runner themself, in their own colours, reddening as they are left behind or going teal as they come. */
  function late(c, kind, pos, yaw, pose, h, a) {
    if (c.soft()) tinted(c, kind, pos, yaw, pose, 0.9 * a, col => h < 0 ? mixc(mul(col, 1.7), mul(heat(h), 0.3 + 0.55 * c.daylight), clamp(-h * 0.8, 0, 0.62)) : mixc(mul(col, 1.25), heat(h), 0.62 * h));
    if (c.glow()) tinted(c, kind, pos, yaw, pose, (0.07 + 0.12 * Math.abs(h)) * a, () => h < 0 ? RED : TEAL, 1.05);
  }
  /** A flash that lights the ground under it, so the ground never cuts it off in a straight line. */
  function flash(c, at, r, col, a) {
    if (!c.glow() || a <= 0.003) return;
    c.glowAt(at, r, col, a);
    if (at[1] <= 0 || at[1] >= r) return;
    // only the ground on this side of it: the glow itself already lies over the ground beyond
    const to = sub(c.camera(), at), flat = Math.max(0.1, Math.hypot(to[0], to[2])), f = [to[0] / flat, 0, to[2] / flat], slope = to[1] / flat, dn = at[1] * Math.hypot(1, slope);
    if (dn >= r) return;
    const sd = cross(f, UP), R = Math.sqrt(r * r - dn * dn), o = add([at[0], 0.03, at[2]], mul(f, at[1] * slope + 0.02)), n = 16;
    const p = i => add(o, add(mul(f, Math.cos((i / n - 0.5) * Math.PI) * R), mul(sd, Math.sin((i / n - 0.5) * Math.PI) * R)));
    for (let i = 0; i < n; i++) c.tri(o, p(i), p(i + 1), col, a * (1 - dn / r), 0, 0);
  }
  /** Light arriving in a body (magenta is here): the body itself lights up, e ticks after. */
  function home(c, kind, pos, yaw, pose, e) {
    if (c.solid() || e < 0 || e > 8) return;
    const k = (1 - e / 8) ** 1.4;
    tinted(c, kind, pos, yaw, pose, (c.soft() ? 0.12 : 0.22) * k, () => c.soft() ? [1, 0.5, 0.8] : HOT, 1.05);
    if (c.glow()) { tinted(c, kind, pos, yaw, pose, 0.8 * k, () => TEAL, 1.22, true); flash(c, chest(pos, 1.05), 1.5, TEAL, 0.3 * k); }
  }
  /** Light let go all round: a low front racing out from a spot, teal where it comes toward the eye, red where it leaves. */
  function burst(c, at, r, h, a) {
    if (c.solid() || a <= 0.003 || r <= 0.05) return;
    const eye = norm([c.camera()[0] - at[0], 0, c.camera()[2] - at[2]]), n = Math.max(28, Math.ceil(r * 9)), m = 7, soft = c.soft();
    for (let sh = 0; sh < 3; sh++) {
      const R = Math.max(0.05, r - sh * (0.16 + 0.07 * r)), al = a * [1, 0.5, 0.25][sh] * (soft ? 0.34 : 0.5) * (0.35 + 0.65 * smooth(0.6, 3, r));
      for (let i = 0; i < n; i++) {
        const g = [i, i + 1].map(j => { const th = j / n * TAU, d = [Math.cos(th), 0, Math.sin(th)], b = dot(d, eye), st = 0.7 + 0.3 * vn(33 + sh, (j % n) * 0.55); return { d, st, col: mixc(soft ? [0.82, 0.3, 0.56] : HOT, b > 0 ? soft ? TEAL_D : TEAL : soft ? RED_D : RED, smooth(0, 0.65, Math.abs(b))) }; });
        for (let j = 0; j < m; j++) {
          const P = (q, k) => { const e = k / m; return add(at, [q.d[0] * R * (1 - 0.1 * e * e), 0.03 + h * e, q.d[2] * R * (1 - 0.1 * e * e)]); }, A = k => al * (1 - k / m) ** 1.3;
          vq(c, [P(g[0], j), P(g[1], j), P(g[1], j + 1), P(g[0], j + 1)], [g[0].col, g[1].col, g[1].col, g[0].col], [A(j) * g[0].st, A(j) * g[1].st, A(j + 1) * g[1].st, A(j + 1) * g[0].st]);
        }
      }
    }
  }
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble', 'drop'];
  const mixPose = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = mixN(a[x] || 0, b[x] || 0, k); return r; };
  const STAND = { raiseR: 0.06, raiseL: 0.06, spreadR: 0.07, spreadL: 0.07 };
  const SET = { raiseR: -0.7, raiseL: 0.5, spreadR: 0.1, spreadL: 0.1, lean: 0.55, legR: -0.6, legL: 0.5, headPitch: -0.45, tumble: 0.08 };
  /** The run, k from 0 to 1 (how fast): one long line tipped forward, arms drawn back and low, long skater's strides. */
  function stride(s, k, turn = 0) {
    const ph = Math.sin(s * 1.05), lean = 0.14 + 0.34 * k, tumble = 0.05 + 0.3 * k;
    return { raiseR: -0.3 - 0.75 * k + 0.22 * ph, raiseL: -0.3 - 0.75 * k - 0.22 * ph, spreadR: 0.14 + 0.22 * k, spreadL: 0.14 + 0.22 * k, lean, tumble, legR: (0.5 + 0.55 * k) * ph + 0.1, legL: -(0.5 + 0.55 * k) * ph + 0.1, headPitch: -(lean + tumble) * 0.85, roll: clamp(turn * 1.1, -0.85, 0.85) * k };
  }

  // ---------------------------------------------------------------- Redshift's own shapes
  const ROWS = [0.04, 0.13, 0.15, 0.3, 0.46, 0.62, 0.72, 0.9, 1.06, 1.17, 1.29, 1.42, 1.56, 1.7, 1.86];
  /**
   * The road (rule 2): the path from a to b as one long photograph of the runner. A sheet as tall as they are, in bands of
   * their own colours streaked along the way they went, reddening from the new end (b) to the old, and a broad band on
   * the ground. o: a (alpha), len (over how many blocks it reddens), coming (0 to 1: light on its way in), up(s) (the way
   * the body stood, for a banked run), flat false (no band on the ground).
   */
  function road(c, P, a, b, t, o = {}) {
    if (c.solid() || b - a < 0.08) return;
    const al = o.a == null ? 1 : o.a, L = o.len || b - a, n = Math.max(2, Math.ceil((b - a) / 0.42)), coming = o.coming || 0, day = c.daylight > 0.7;
    const cols = [];
    for (let i = 0; i <= n; i++) {
      const s = a + (b - a) * i / n, p = P.at(s), k = clamp((b - s) / L, 0, 1), up = o.up ? o.up(s) : UP;
      const ends = smooth(0, Math.min(2.2, (b - a) * 0.4), s - a) * smooth(0, 0.5, b - s + 0.12) * (P.clear ? P.clear(s) : 1);
      cols.push({ s, p, k, up, ends, side: null });
    }
    const cell = (q, y, r) => {
      const st = 0.3 + 0.7 * vn(r * 13 + 5, q.s * 0.3 + r * 3.1), edge = r === 0 || r === ROWS.length - 1 ? 0 : 1, own = band(y);
      if (coming) {
        const w = clamp(1 - q.k * 1.3, 0, 1), col = mixc(mixc(TEAL_D, TEAL, w), mixc(MINT, own, 0.25), w * w);
        return [col, al * coming * edge * q.ends * st * (c.soft() ? 0.55 : 0.42)];
      }
      const cold = o.cold || 0, red = Math.max(cold, smooth(0.06, 0.72, q.k)), old = Math.max(cold, smooth(0.5, 1, q.k));
      if (c.soft()) return [mixc(mixc(mul(own, day ? 1.35 : 1.1), RED_D, 0.12 + 0.72 * red), EMBER, 0.7 * old), al * edge * q.ends * st * (day ? 0.85 : 0.72) * (1 - 0.45 * old)];
      return [mixc(mixc(mul(own, 1.1), RED, 0.3 + 0.62 * red), RED_D, 0.6 * old), al * edge * q.ends * st * (day ? 0.3 : 0.4) * (1 - 0.55 * old)];
    };
    for (let i = 0; i < n; i++) {
      const A = cols[i], B = cols[i + 1];
      for (let r = 0; r + 1 < ROWS.length; r++) {
        const y0 = ROWS[r], y1 = ROWS[r + 1], a0 = cell(A, y0, r), b0 = cell(B, y0, r), b1 = cell(B, y1, r + 1), a1 = cell(A, y1, r + 1);
        vq(c, [add(A.p, mul(A.up, y0)), add(B.p, mul(B.up, y0)), add(B.p, mul(B.up, y1)), add(A.p, mul(A.up, y1))], [a0[0], b0[0], b1[0], a1[0]], [a0[1], b0[1], b1[1], a1[1]]);
      }
    }
    if (o.flat === false) return;
    // the band on the ground: what you step off to let the light go by
    const flat = cols.map(q => { const d = P.dir(q.s), sd = norm(cross(d, q.up)); return { m: add(q.p, mul(q.up, 0.035)), sd, q }; });
    for (let i = 0; i < n; i++) {
      const A = flat[i], B = flat[i + 1], w = 0.62;
      const f = q => {
        const st = (0.6 + 0.4 * vn(91, q.s * 0.5)) * (1 - 0.55 * (o.cold || 0));
        if (coming) return [c.soft() ? TEAL : mixc(TEAL, MINT, 0.4), al * coming * q.ends * 0.5 * (1 - q.k)];
        return [c.soft() ? mixc(RED_D, EMBER, q.k * 0.8) : mixc(RED, RED_D, q.k), al * q.ends * st * (c.soft() ? 0.62 : 0.4) * (1 - 0.5 * q.k)];
      };
      const fa = f(A.q), fb = f(B.q);
      for (const sg of [1, -1]) vq(c, [A.m, B.m, add(B.m, mul(B.sd, sg * w)), add(A.m, mul(A.sd, sg * w))], [fa[0], fb[0], fb[0], fa[0]], [fa[1], fb[1], 0, 0]);
    }
  }
  /** Rule 3: a ring on the ground (or across axis), teal on the side the runner is going to and red on the side they left. */
  function dring(c, at, r, w, dir, a, axis = UP) {
    if (c.solid() || a <= 0.003 || r <= 0.02) return;
    const b = basis(axis), n = Math.max(20, Math.ceil(r * 12)), soft = c.soft();
    for (let i = 0; i < n; i++) {
      const pt = [i, i + 1].map(j => {
        const ang = j / n * TAU, d = on([0, 0, 0], b, ang, 1), q = dot(d, dir);
        const col = q > 0 ? mixc(soft ? [0.7, 0.24, 0.48] : HOT, soft ? TEAL_D : TEAL, smooth(0, 0.55, q)) : mixc(soft ? [0.7, 0.24, 0.48] : HOT, soft ? RED_D : RED, smooth(0, 0.55, -q));
        return { d, col, a: a * (soft ? 0.7 : 1) * (0.45 + 0.55 * Math.abs(q)) };
      });
      const P = (q, x) => add(at, mul(q.d, x)), [A, B] = pt;
      vq(c, [P(A, Math.max(0, r - w)), P(A, r), P(B, r), P(B, Math.max(0, r - w))], [A.col, A.col, B.col, B.col], [0, A.a, B.a, 0]);
      vq(c, [P(A, r), P(A, r + w), P(B, r + w), P(B, r)], [A.col, A.col, B.col, B.col], [A.a, 0, 0, B.a]);
    }
  }
  /** The rings a runner's feet leave: each opens from where it was made, so they bunch up ahead and spread out behind. */
  function footRings(c, run, t, o = {}) {
    if (c.solid()) return;
    const every = o.every || 3, life = o.life || 8, grow = o.grow || 0.36;
    for (let i = Math.ceil((t - life) / every); i * every <= t; i++) {
      const b = i * every, e = t - b;
      if (b < run.t0 + 1 || b > run.t1) continue;
      const s = run.S(b), p = run.P.at(s);
      if (p[1] > 0.25) continue;
      dring(c, [p[0], p[1] + 0.05, p[2]], 0.15 + grow * e, 0.1 + 0.05 * e, run.P.dir(s), 0.55 * run.speed(b) * (1 - e / life) * (o.a || 1));
    }
  }
  /** The bow: light squeezed up ahead of a runner, sheets of it pressed closer together the nearer the front. */
  function bow(c, at, dir, R, a, o = {}) {
    if (c.solid() || a <= 0.003) return;
    dir = norm([dir[0], 0, dir[2]]);
    const side = norm(cross(dir, UP)), N = 14, Y = 7, H = o.h || 2.15, rows = o.sheets || [0, 0.13, 0.31, 0.58, 0.95];
    rows.forEach((back, j) => {
      const g = [];
      for (let i = 0; i <= N; i++) for (let k = 0; k <= Y; k++) {
        const ph = (i / N - 0.5) * 2.5, y = 0.04 + H * k / Y * (0.5 + 0.5 * Math.max(0, Math.cos(ph))), v = k / Y * 2 - 1;
        const p = add(at, add(add(mul(side, Math.sin(ph) * R * (1 + 0.1 * j)), mul(dir, (Math.cos(ph) - 1) * R * 0.95 - back - 0.3 * R * v * v)), [0, y, 0]));
        const e = Math.max(0, 1 - Math.abs(i / N - 0.5) * 2) ** 0.7 * Math.max(0, 1 - Math.abs(v) ** 2.4), sh = 0.72 + 0.28 * Math.sin(ph * 3 + j * 2 + c.time() * 0.35);
        g.push([p, a * e * sh * [1, 0.8, 0.6, 0.42, 0.26][j]]);
      }
      const col = c.soft() ? [mixc(TEAL, MINT, 0.25), TEAL, TEAL, TEAL_D, TEAL_D][j] : [HOT, MINT, TEAL, TEAL, TEAL_D][j], m = c.soft() ? 0.5 : j === 0 ? 0.42 : 0.38;
      for (let i = 0; i < N; i++) for (let k = 0; k < Y; k++) { const q = [i * (Y + 1) + k, (i + 1) * (Y + 1) + k, (i + 1) * (Y + 1) + k + 1, i * (Y + 1) + k + 1].map(x => g[x]); c.quad(q[0][0], q[1][0], q[2][0], q[3][0], col, q[0][1] * m, q[1][1] * m, q[2][1] * m, q[3][1] * m); }
    });
  }
  /** The Starbow: the ring of light that gathers ahead at top speed, teal inside, magenta, red outside. k: how far it has closed. */
  function starbow(c, at, axis, r, k, a, t, o = {}) {
    if (c.solid() || k <= 0.01 || a <= 0.003) return;
    let u = sub(UP, mul(axis, dot(UP, axis))); u = len(u) < 1e-3 ? [1, 0, 0] : norm(u);
    const v = norm(cross(axis, u)), n = 72, w = (o.w || 0.32) * r, soft = c.soft();
    const B = soft ? [[-1, TEAL_D, 0], [-0.45, TEAL_D, 0.5], [-0.28, mul(DUSK, 0.8), 0.55], [-0.02, [0.82, 0.12, 0.5], 0.72], [0.34, RED_D, 0.6], [1, EMBER, 0]] : [[-1, TEAL_D, 0], [-0.55, TEAL, 0.62], [-0.3, DUSK, 0.5], [-0.02, HOT, 0.95], [0.36, RED, 0.7], [1, RED_D, 0]];
    const at2 = (ang, rr) => add(at, add(mul(u, Math.cos(ang) * rr), mul(v, Math.sin(ang) * rr)));
    for (let i = 0; i < n; i++) {
      const f0 = (i / n * 2 - 1), f1 = ((i + 1) / n * 2 - 1), a0 = f0 * k * Math.PI, a1 = f1 * k * Math.PI;
      const e = f => (k > 0.985 ? 1 : smooth(0, 0.22, 1 - Math.abs(f))) * (0.8 + 0.2 * Math.sin(f * 21 + t * 0.4));
      for (let j = 0; j + 1 < B.length; j++) {
        const r0 = r + w * B[j][0], r1 = r + w * B[j + 1][0];
        vq(c, [at2(a0, r0), at2(a0, r1), at2(a1, r1), at2(a1, r0)], [B[j][1], B[j + 1][1], B[j + 1][1], B[j][1]], [a * B[j][2] * e(f0), a * B[j + 1][2] * e(f0), a * B[j + 1][2] * e(f1), a * B[j][2] * e(f1)]);
      }
    }
  }
  /** Rule 4: at, a struck foe's middle; dir, the way the light was going. Pressed teal, magenta, then red out of the far side. */
  function land(c, at, dir, t0, t, size = 1, seed = 1) {
    const e = t - t0;
    if (c.solid() || e < -0.5 || e > 16) return;
    dir = norm(dir);
    const press = fade(e + 0.5, 4, 0.5, 3), near = sub(at, mul(dir, 0.3));
    if (press > 0) { c.disc(near, dir, 0.62 * size, TEAL, (c.soft() ? 0.6 : 0.5) * press, 0); c.ring(near, dir, 0.5 * size + 0.06 * e, 0.13 * size, 0, TAU, TEAL, 0.8 * press); }
    if (e < 0) return;
    if (c.glow()) { flash(c, at, 0.6 * size * (1 + 0.05 * e), HOT, 0.8 * Math.max(0, 1 - e / 4)); flash(c, at, 1.05 * size, RED, 0.26 * Math.max(0, 1 - e / 12)); }
    const out = easeOut(e / 9), gone = smooth(4, 16, e), b = basis(dir);
    for (let i = 0; i < 9; i++) {
      const ang = hash(seed, i) * TAU, sp = 0.12 + 0.3 * hash(seed, i + 20), d = norm(add(dir, on([0, 0, 0], b, ang, sp))), L = (1.0 + 1.5 * hash(seed, i + 40)) * size;
      const o = add(at, on([0, 0, 0], b, ang, 0.2 * size)), p0 = add(o, mul(d, 0.1 + L * gone * 0.8)), p1 = add(o, mul(d, 0.15 + L * out));
      const w = (0.12 + 0.12 * hash(seed, i + 60)) * size, col = c.soft() ? mixc(RED_D, EMBER, gone) : mixc(mixc(HOT, RED, smooth(0, 3, e)), RED_D, gone), al = (c.soft() ? 0.7 : 0.75) * (1 - gone);
      c.ribbonW([p0, lerp(p0, p1, 0.4), p1], [w, w * 0.75, 0.02], col, [al * 0.9, al, 0]);
    }
  }
  /** Rule 5: what gets there after the body has stopped: wind going on past in broad smears, then dust. */
  function rush(c, at, dir, t0, t, o = {}) {
    const e = t - t0;
    if (e < 0 || e > 26) return;
    dir = norm([dir[0], 0, dir[2]]);
    const side = norm(cross(dir, UP)), n = o.n || 9;
    if (!c.solid()) for (let i = 0; i < n; i++) {
      const z = (hash(61, i) - 0.5) * 2.6, y = 0.25 + 1.8 * hash(62, i), x = -2.5 + 0.75 * e * (0.7 + 0.6 * hash(63, i)) + 2 * hash(64, i), L = 1.3 + 1.6 * hash(65, i), a = fade(e, 15, 2, 10) * 0.34;
      const p = add(at, add(add(mul(dir, x), mul(side, z)), [0, y, 0]));
      c.ribbonW([sub(p, mul(dir, L)), p, add(p, mul(dir, L * 0.5))], [0.02, 0.14, 0.02], c.soft() ? [0.74, 0.86, 0.86] : MINT, [0, a * (c.soft() ? 1 : 0.6), 0]);
    }
    if (c.solid()) for (let i = 0; i < 16; i++) {
      const d = e - 3 - 3 * hash(71, i); if (d < 0 || d > 20) continue;
      const sp = 0.1 + 0.16 * hash(72, i), z = (hash(73, i) - 0.5) * 1.2, y = Math.max(0.04, 0.05 + (0.09 + 0.06 * hash(74, i)) * d - 0.009 * d * d), s = 0.05 * (1 - d / 24);
      c.box(add(at, add(add(mul(dir, -0.5 + sp * d), mul(side, z * (1 + 0.04 * d))), [0, y, 0])), s, s, s, i, d * 0.2, 0, i % 3 ? DIRT : STONE, 1);
    }
  }

  // ---------------------------------------------------------------- a run, from set to the light coming home
  /**
   * One road (docs/redshift.md): a run along path from t0 to t1, late images every gap blocks (n of them), and the light
   * coming down the road at arr. S(t) is how far the runner has got; times(s) are the ticks light passes s blocks along;
   * draw() draws road, images, runner and arrival. This is the timing the server would keep.
   */
  function makeRun(o) {
    const P = o.path, L = P.len, n = o.n || 5, gap = o.gap || 2.4, v = o.v || 1.7, t0 = o.t0, t1 = o.t1, r = o.r == null ? 0.3 : o.r, arr = o.arr, full = n * gap + 1.4;
    const S = t => { const k = clamp((t - t0) / (t1 - t0), 0, 1); return L * (k < r ? k * k / (2 * r) : k - r / 2) / (1 - r / 2); };
    const speed = t => t <= t0 || t >= t1 ? 0 : clamp((t - t0) / (t1 - t0) / r, 0, 1);
    const starts = [];
    for (let i = 0; i < n; i++) { const s = L - gap * (i + 0.8); if (s > 0.1) starts.unshift(s); }
    const go = e => e <= 0 ? 0 : v * (e - 1.2 * (1 - Math.exp(-e / 1.2)));
    const when = (a, b) => { let e = 0; while (go(e) < b - a && e < 90) e += 0.05; return arr + e; };
    const times = s => starts.filter(x => x < s - 0.25).map(x => when(x, s)).sort((a, b) => a - b);
    const homes = starts.map(x => when(x, L));
    const R = {
      P, S, speed, starts, times, homes, go, t0, t1, arr, L, end: P.at(L), done: Math.max(arr, ...homes),
      /** What the light does to a foe s blocks along: a small shove each time, and off its feet at the last. */
      hits: (s, push = 1.5) => times(s).map((x, i, all) => [x, i === all.length - 1 ? push : 0.12, i === all.length - 1]),
      /** Rule 4 on that foe, once for each image that goes through. */
      strikes(c, at, s, t, size = 0.8, seed = 1) { times(s).forEach((x, i, all) => land(c, add(chest(at), [0, 0.12 * (i % 3 - 1), 0]), P.dir(s), x, t, i === all.length - 1 ? size * 1.3 : size, seed + i)); },
      draw(c, t, q = {}) {
        const s = S(t), k = speed(t), run = t >= t0 && t < t1, sp = o.stride || (x => stride(x, 0.95, P.turn(x)));
        if (t > t0) {
          const rear = t < arr ? Math.max(0, s - full) : starts.length ? starts[0] + go(t - arr) : L;
          if (rear < s - 0.1) road(c, P, rear, s, t, { len: full, up: o.up, a: (q.a == null ? 1 : q.a) * (t < arr ? 1 : 0.8) });
        }
        starts.forEach((x, i) => {
          if (t < arr) {
            const a = smooth(x + 0.4, x + 1.6, s) * (q.a == null ? 1 : q.a);
            if (a > 0 && s - x < full) late(c, 'hero', P.at(x), P.yaw(x), sp(x), -clamp(0.2 + 0.75 * (s - x) / full, 0, 1), a * (1 - 0.3 * (s - x) / full));
            return;
          }
          const d = go(t - arr), y = x + d;
          if (y >= L) return;
          const h = mixN(-0.7, 1, smooth(0, 0.65, d / (L - x)));
          road(c, P, Math.max(x, y - 2.6), y, t, { coming: smooth(0, 3, d), up: o.up });
          late(c, 'hero', P.at(y), P.yaw(y), mixPose(sp(y), STAND, smooth(L - 2.4, L - 0.5, y)), h, 0.95 * (1 - smooth(L - 0.7, L, y)));
        });
        if (q.hide) return;
        if (run) {
          let pose = sp(s); pose = mixPose(stride(s, 0.1), pose, smooth(0, 0.7, k)); if (o.pose) pose = o.pose(t, s, pose) || pose;
          runner(c, P.at(s), P.yaw(s), P.dir(s), pose, k);
          if (o.bow) bow(c, add(P.at(s), mul(P.dir(s), 1.05)), P.dir(s), o.bow, 0.9 * smooth(0.5, 1, k));
          return;
        }
        const before = t < t0, base = before ? mixPose(o.first || STAND, SET, smooth(t0 - 8, t0 - 3, t)) : mixPose(sp(L), o.last ? o.last(t) : STAND, smooth(t1, t1 + 1.6, t));
        const nudge = before ? 0 : homes.reduce((m, x) => Math.max(m, fade(t - x, 7, 0.5, 6)), 0);
        base.lean = (base.lean || 0) + 0.12 * nudge;
        const face = before ? P.yaw(0) : (o.endYaw == null ? P.yaw(L) : mixN(P.yaw(L), o.endYaw, smooth(t1 + 3, t1 + 9, t)));
        K.figure(c, 'hero', before ? P.at(0) : R.end, face, base);
        if (!before) { const last = homes.filter(x => t >= x).reduce((m, x) => Math.min(m, t - x), 99); home(c, 'hero', R.end, face, base, last); }
      },
    };
    return R;
  }
  /** A runner at speed: the body, with its teal light pulling ahead of it and its red light falling behind. */
  function runner(c, p, yaw, dir, pose, k, kind = 'hero') {
    K.figure(c, kind, p, yaw, pose);
    late(c, kind, add(p, mul(dir, -0.42 * k)), yaw, pose, -0.4, 0.75 * k);
    late(c, kind, add(p, mul(dir, 0.2 * k)), yaw, pose, 0.9, 0.42 * k);
  }

  // ---------------------------------------------------------------- foes and scenery
  /** A foe: struck at each [tick, push, falls] in o.hits along o.dir, swinging at each tick in o.swings. Returns where it is. */
  function foe(c, at, yaw, t, o = {}) {
    const back = o.dir || fwd(yaw + Math.PI), way = dot(back, fwd(yaw)) >= 0 ? 1 : -1;
    let off = 0, tumble = 0, hurt = 0, lift = 0, struck = false;
    for (const [t1, push, falls] of o.hits || []) {
      if (t < t1) continue;
      struck = true;
      const k = easeOut(clamp((t - t1) / (o.over || 13), 0, 1));
      off += push * k; hurt = Math.max(hurt, fade(t - t1, 8, 0.5, 6));
      if (falls) { tumble = way * (o.turns || 1.45) * k; lift = (o.lift || 0.5) * Math.sin(Math.PI * k); } else tumble += way * 0.2 * fade(t - t1, 6, 1, 5);
    }
    const p = add(add(at, mul(back, off)), [0, lift, 0]), sw = (o.swings || []).reduce((m, x) => Math.max(m, t < x ? smooth(x - 8, x - 1, t) : 1 - smooth(x, x + 5, t)), 0), dn = (o.swings || []).reduce((m, x) => Math.max(m, fade(t - x, 7, 1, 5)), 0);
    const walk = o.walk && !struck ? 0.5 * Math.sin(t * 0.55 + (o.seed || 0)) : 0;
    const pose = Object.assign({ raiseR: 1.45 + 1.1 * sw - 0.7 * dn, raiseL: 1.4 + 1.0 * sw - 0.7 * dn, lean: 0.25 * dn - 0.1 * sw, legR: walk, legL: -walk, hurt, tumble, armour: o.armour }, o.pose || {});
    if (o.pose && o.pose.tumble != null) pose.tumble = o.pose.tumble + tumble;
    K.figure(c, o.kind || 'zombie', p, yaw, pose);
    return p;
  }
  /** Where something walking from a to b between two ticks is, and whether it is still walking. */
  const walkTo = (a, b, t0, t1, t) => lerp(a, b, smooth(t0, t1, t));
  function tree(c, x, z, h = 4, s = 1) {
    if (!c.solid()) return;
    c.box([x, h / 2, z], 0.3 * s, h / 2, 0.3 * s, 0, 0, 0, WOOD, 1);
    c.box([x, h + 0.4, z], 1.3 * s, 0.75, 1.3 * s, 0, 0, 0, LEAF, 1); c.box([x, h + 1.4, z], 0.8 * s, 0.5, 0.8 * s, 0, 0, 0, mul(LEAF, 1.12), 1);
  }
  const scenes = [];
  const scene = s => scenes.push(s);

  // ---------------------------------------------------------------- your light runs late (the resource and the body)
  const LP = mkPath([[-6.2, 0, 1.5], [-3, 0, 2.2], [1, 0, 2.3], [4.6, 0, 1.9], [6.4, 0, 0.1], [5.2, 0, -2.3], [1.4, 0, -3.3], [-2.6, 0, -3.1], [-5.2, 0, -1.6], [-4.4, 0, 0], [-1.8, 0, 0.35], [0.9, 0, 0.35]]);
  const NUM = { 1: 3, 10: 5, 20: 7, 30: 9 };
  const LRUN = {}; for (const lv of [1, 10, 20, 30]) LRUN[lv] = makeRun({ path: LP, t0: 20, t1: 54, n: NUM[lv], gap: 3, arr: 66, v: 1.9, endYaw: 1.2, bow: lv >= 20 ? 0.95 : 0, first: STAND });
  scene({
    id: 'late', name: 'Your light runs late', kind: 'The resource, and a body that grows', length: 118, night: true,
    cam: { target: [0.1, 0.8, -0.4], yaw: -Math.PI / 2 + 0.2, pitch: 0.36, dist: 10.6 },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'You run faster than your own light can follow. The path you ran hangs in the air as a long photograph of you, in bands of your own colours, and late images of you stand along it in mid-stride, slowly reddening: three at Level 1, five at 10, seven at 20, nine at 30. They are the gauge. Then you stop, dead, and your light runs the whole road to catch you up, going from red to teal as it turns to come your way.',
    beats: [[0, 'At rest, in your own colours'], [12, 'Set'], [20, 'Gone: teal pulls ahead, red falls behind'], [30, 'The road rolls out, a late image every few blocks'], [54, 'Stopped, in one step'], [57, 'The wind and the dust get there after you'], [66, 'Now your light comes down the road'], [80, 'Home, one image after another']],
    build: ['A late image is the player: skin, armour and held item, frozen in the stride they really had there, tinted by its age', 'The road\'s bands are averaged once from the player\'s own skin, so every Redshift\'s road is their own', 'The images are the Reserve: their number is synced, the drawing eases them in and out one at a time'],
    draw(c, t) {
      const lv = this.opt.lv, run = LRUN[lv], look = 0.7 * Math.sin(Math.PI * clamp((t - 2) / 9, 0, 1)), arm = p => Object.assign({}, STAND, { raiseR: 0.06 + p * 1.1, spreadR: 0.07 + 0.3 * p, headPitch: -0.12 * p });
      footRings(c, run, t);
      run.draw(c, t, { hide: t < 11 });
      rush(c, run.end, run.P.dir(run.L), 56, t);
      if (t < 11) {
        const f = tt => Math.sin(Math.PI * clamp((tt - 1) / 9, 0, 1)), P0 = LP.at(0), y = LP.yaw(0) + 0.4;
        K.figure(c, 'hero', P0, y, arm(f(t)));
        if (lv >= 20) late(c, 'hero', add(P0, [-0.05, 0, 0]), y, arm(f(t - 2.5)), -0.45, 0.8);
      }
      // at rest again: from Level 30 an arc of the Starbow stands behind the shoulders
      if (lv >= 30) {
        const at0 = t < 11 ? add(LP.at(0), [-0.25, 1.35, -0.12]) : add(run.end, [-0.1, 1.35, -0.32]), k = t < 11 ? 1 - smooth(8, 11, t) : smooth(run.done, run.done + 10, t);
        starbow(c, at0, t < 11 ? fwd(LP.yaw(0) + 0.4) : fwd(1.2), 0.85, 0.42 * k, 0.8 * k, t);
      }
      if (lv >= 20 && t > run.done + 6) { const f = tt => Math.sin(Math.PI * clamp((tt - run.done - 8) / 14, 0, 1)); late(c, 'hero', add(run.end, [-0.04, 0, 0]), 1.2, arm(0.35 * f(t - 3)), -0.45, 0.5 * f(t)); }
      if (lv >= 30 && run.speed(t) > 0.6) { const s = run.S(t), d = LP.dir(s); starbow(c, add(LP.at(s), add(mul(d, 1.9), [0, 1.0, 0])), d, 1.15, 0.5 + 0.35 * smooth(30, 54, t), 0.7, t); }
    },
  });

  // ---------------------------------------------------------------- One road: the rule
  const RP = mkPath([[-7.4, 0, 0.7], [-4.4, 0, 0.45], [-1.2, 0, 0], [2, 0, -0.1], [5.8, 0, 0.2]]);
  const RRUN = makeRun({ path: RP, t0: 10, t1: 24, n: 5, gap: 2.4, arr: 50, v: 1.5, last: () => STAND });
  scene({
    id: 'oneroad', name: 'One road', kind: 'The rule the whole power is made of', length: 96, night: true,
    cam: { target: [0, 0.95, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.22, dist: 9.8 },
    about: 'A run straight through three foes, and nothing happens to them yet. They see where the runner was: each goes for the nearest late image, and so walks onto the road by itself. The runner is already standing at the far end with their back to it all. About a second after they stopped, their light sets off. Five images run the road, through whoever is on it now. The foe near the start is struck twice, the next four times, the last one five. The fourth foe stepped off the red, and the light goes by.',
    beats: [[0, 'Four foes'], [10, 'Straight past them'], [24, 'Stopped. Nobody has felt a thing'], [27, 'They go for the light, and walk onto the road'], [41, 'They swing at someone who left a second ago'], [50, 'The light comes down the road'], [54, 'Through whoever is standing on it now'], [66, 'The nearer to where you stopped, the more goes through']],
    build: ['Nothing is stored on a foe: the server keeps the road\'s points and sweeps along them on this schedule when the light is let go', 'Deal one sum per foe (images that will pass, times each), or the hurt timer eats all but the first; the drawing still shows every pass', 'Foes are handed the nearest image as their target, the way Captives.hunt refuses the real one'],
    draw(c, t) {
      const F = [[[-2.4, 0, 2.1], [-2.35, 0, 0.12], 0.05, 2], [[1.5, 0, -2.1], [1.55, 0, -0.08], Math.PI - 0.05, 3], [[4.0, 0, 2.2], [4.25, 0, 0.08], Math.PI, 5]];
      footRings(c, RRUN, t); RRUN.draw(c, t); rush(c, RRUN.end, RP.dir(RRUN.L), 26, t);
      F.forEach(([a, b, face, seed], i) => {
        const w0 = 25 + i * 1.5, w1 = 38 + i, p = walkTo(a, b, w0, w1, t), y0 = yawTo(a, b), yaw = t < w1 ? mixN(i === 1 ? -y0 : y0, face, smooth(w1 - 5, w1, t)) : face, s = RP.near(b);
        const hits = RRUN.hits(s, 1.5 + 0.35 * i), turnIn = smooth(20, 27, t);
        foe(c, p, i === 1 ? (t < w1 ? mixN(mixN(Math.PI, yawTo(a, b), turnIn) , face, smooth(w1 - 5, w1, t)) : face) : (t < w0 ? mixN(Math.PI, yaw, turnIn) : yaw), t, { walk: t > w0 && t < w1, swings: [42 + i * 2], hits, dir: i === 2 ? norm([0.5, 0, 1]) : RP.dir(s), lift: 0.4 + 0.25 * i, seed });
        RRUN.strikes(c, b, s, t, 0.85, seed * 7);
      });
      // the one who steps off the red
      const off = walkTo([-5.4, 0, -1.9], [-4.9, 0, -1.5], 27, 37, t);
      foe(c, off, mixN(Math.PI * 0.9, 1.1, smooth(20, 28, t)), t, { walk: t > 27 && t < 37, seed: 9, kind: 'skeleton', pose: { raiseR: 0.3, raiseL: 1.3 } });
    },
  });

  // ---------------------------------------------------------------- What it looks like from inside
  const INS = makeRun({ path: mkPath([[0, 0, 0], [180, 0, 0]]), t0: 12, t1: 104, n: 9, gap: 4, arr: 110, r: 0.42 });
  scene({
    id: 'inside', name: 'From inside', kind: 'What the runner sees', length: 136, night: true, ground: false,
    cam: { target: [6, 1.4, 0], yaw: 0, pitch: 0, dist: 6 },
    options: [{ key: 'v', label: 'Speed view', start: 1, values: [['off', 'Off'], ['half', 'Half (start)'], ['full', 'Full']] }],
    about: 'The runner\'s own eyes. As speed builds, everything ahead crowds toward where you\'re going and turns teal, while the edges stretch and redden. At night the stars crowd together in front of you. With every image out and nothing slowing you, the Starbow gathers ahead and closes. Then you stop, everything snaps back to its own colours, and your light rushes in past your shoulders. The slider in Settings sets how far the view bends; off keeps only the colour at the edges.',
    beats: [[0, 'Standing: the world as it is'], [12, 'Setting off'], [36, 'Ahead squeezes and cools; the edges stretch and redden'], [60, 'The Starbow starts to gather'], [94, 'It closes'], [104, 'Dead stop: everything snaps back'], [110, 'Your light comes in past your shoulders']],
    build: ['A post chain, like Vibe\'s vision, so it runs after Iris\'s final pass and works with shader packs; at zero no chain is loaded', 'Only the runner sees it. The sketch bends it the way real light does at that speed (kit.js, warp); the mod can do the same sum per pixel', 'The field of view widens at most 1.12 times, the cap Superspeed already keeps for comfort'],
    kv(opt) { return { off: [0, 0.35, 0.02], half: [0.36, 0.5, 0.06], full: [0.62, 0.74, 0.12] }[opt.v]; },
    pace(t) { return INS.speed(t) * (t < 104 ? 1 : 0); },
    view(t, opt) {
      const k = this.pace(t) * (1 - smooth(102.5, 104, t)), s = INS.S(t), [beta, shift, fov] = this.kv(opt), bob = 0.05 * Math.sin(s * 1.05) * (0.3 + 0.7 * k), eye = [s, 1.62 + bob, 0.05 * Math.sin(s * 0.52)];
      return { eye, target: add(eye, [10, -0.75, 0]), beta: beta * k, shift: shift * k, dir: [1, 0, 0], fov: 1.12 * (1 + fov * k) };
    },
    draw(c, t) {
      const s = INS.S(t), k = this.pace(t), x0 = Math.floor(s) - 5;
      if (c.solid()) {
        for (let x = x0; x < x0 + 74; x++) for (let z = -17; z < 17; z++) {
          const h = 0.86 + 0.2 * hash(x * 31 + 7, z * 17 + 3), way = Math.abs(z + 0.5) < 1.6, col = way ? mul(PATH, h) : [0.36 * h, 0.6 * h, 0.24 * h];
          c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], col, 1);
        }
        for (let i = Math.floor(x0 / 7); i < (x0 + 74) / 7; i++) for (const sd of [1, -1]) {
          const x = i * 7 + 4 * hash(i, sd + 3), z = sd * (4 + 7 * hash(i, sd + 9));
          if (hash(i, sd + 20) < 0.72) tree(c, x, z, 3 + 2 * hash(i, sd + 5), 0.9); else c.box([x, 0.8, z], 0.5, 0.8, 0.5, 0, 0, 0, STONE, 1);
          if (i % 3 === 0) { c.box([i * 7, 1.0, sd * 2.2], 0.1, 1.0, 0.1, 0, 0, 0, WOOD, 1); c.box([i * 7, 2.1, sd * 2.2], 0.16, 0.16, 0.16, 0, 0, 0, [2.6, 2.1, 1.3], 1); }
        }
        for (const [fx, z] of [[40, 1.2], [44, -1.3], [92, 1.4], [97, -1.2], [186, 0.9], [190, -1.5]]) if (fx > s - 4 && fx < s + 60) K.figure(c, 'zombie', [fx, 0, z], Math.PI, { raiseR: 1.4, raiseL: 1.4, legR: 0.3 * Math.sin(t * 0.3 + fx), legL: -0.3 * Math.sin(t * 0.3 + fx) });
      }
      if (c.glow() && c.daylight < 0.7) {
        const e = c.camera();
        for (let i = 0; i < 300; i++) { const az = hash(191, i) * TAU, el = Math.asin(0.03 + 0.95 * hash(192, i)), r = 33; c.glowAt(add(e, [Math.cos(az) * Math.cos(el) * r, Math.sin(el) * r, Math.sin(az) * Math.cos(el) * r]), 0.09 + 0.13 * hash(193, i), [0.85, 0.9, 1], 0.45 + 0.55 * hash(194, i)); }
        for (let i = Math.floor(x0 / 21); i < (x0 + 74) / 21; i++) for (const sd of [1, -1]) c.glowAt([i * 21, 2.1, sd * 2.2], 1.3, [1, 0.72, 0.38], 0.5);
      }
      const close = smooth(58, 96, t) * (1 - smooth(103.5, 105, t));
      starbow(c, [s + 4.2, 1.5, 0], [-1, 0, 0], 1.12, close, 0.9 * smooth(56, 66, t), t, { w: 0.22 });
      if (!c.solid()) for (let i = 0; i < 9; i++) {
        const e = t - 110 - i * 1.7, sd = i % 2 ? 1 : -1; if (e < 0 || e > 7) continue;
        const x = s - 4 + 1.9 * e, z = sd * (1.7 - 0.13 * e), a = fade(e, 7, 1, 4) * 0.7;
        for (let r = 0; r < 5; r++) { const y = 0.45 + 0.35 * r, w = 0.2; c.ribbonW([[x - 3, y, z], [x - 0.6, y, z], [x + 0.8, y, z * 0.9]], [0.02, w, 0.04], c.soft() ? TEAL : r % 2 ? MINT : TEAL, [0, a * (c.soft() ? 0.35 : 0.5), 0]); }
      }
      if (c.glow()) { const a = [0, 1.7, 3.4, 5.1, 6.8, 8.5, 10.2, 11.9, 13.6].reduce((m, x) => Math.max(m, fade(t - 114 - x, 4, 0.4, 3.6)), 0); c.glowAt([s + 3, 1.62, 0], 1.55, MINT, 0.3 * a); }
    },
  });

  // ---------------------------------------------------------------- The run, water and banking
  const WZ = -2.6, BP = mkPath([[-17, 0, 1.6], [-11, 0, 1.5], [-5, 0, 1.3], [-1, 0, 0.9], [2.0, 0.12, -0.7], [4.0, 1.0, -2.3], [6.2, 1.55, -2.56], [9.4, 1.6, -2.56], [11.6, 1.1, -2.35], [13.4, 0.1, -0.9], [15.6, 0, 0.6], [18.5, 0, 1.4]]);
  const BRUN = makeRun({
    path: BP, t0: 10, t1: 46, n: 5, gap: 3.4, arr: 400, r: 0.55, bow: 0.9,
    up: s => { const p = BP.at(s), k = smooth(0.15, 1.3, p[1]); return norm([0, 1 - 0.72 * k, 0.95 * k]); },
    stride: s => { const p = BP.at(s), k = smooth(0.15, 1.3, p[1]), q = stride(s, 0.95, BP.turn(s) * (1 - k)); q.roll = q.roll * (1 - k) + 1.12 * k; return q; },
  });
  scene({
    id: 'run', name: 'The run, and banking', kind: 'Getting around, every Redshift: Level 1, walls from 6', length: 62, night: false,
    cam: { target: [0, 1.4, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.17, dist: 9.6 },
    follow(t) { return [clamp(BP.at(BRUN.S(t))[0], -14, 13), 0, 0]; },
    stage(c) {
      if (c.solid()) {
        c.quad([-9, 0.012, -9], [-9, 0.012, 12], [-2.4, 0.012, 12], [-2.4, 0.012, -9], c.lit(0, 1, 0, WATER), 1, 1, 1, 1);
        for (let x = 3; x < 13; x++) for (let y = 0; y < 5; y++) { const k = 0.85 + 0.25 * hash(x * 7, y * 13); c.box([x + 0.5, y + 0.5, WZ - 0.52], 0.5, 0.5, 0.5, 0, 0, 0, mul(STONE, k), 1); }
        for (let x = 3; x < 13; x += 2) c.box([x + 0.5, 5.25, WZ - 0.52], 0.5, 0.25, 0.5, 0, 0, 0, mul(STONE, 0.95), 1);
      }
      tree(c, -13, -4.2, 4); tree(c, -10.6, -6, 5); tree(c, 15.5, -4.6, 4.4); tree(c, 18.5, -3.4, 3.6);
    },
    about: 'There\'s no key and no speed setting: sprint, keep sprinting, and you gather speed over about twenty blocks. The body is one long line from heel to head, arms drawn back and low, in long skater\'s strides. Each footfall opens a ring, bunched up teal ahead and spread red behind. It carries you over water. Meet a wall on a slant (from Level 6) and you ride along it, leaning out, for as long as your speed holds, and come off it faster.',
    beats: [[0, 'Set'], [10, 'A sprint'], [18, 'Faster: teal pulls ahead, red falls behind'], [24, 'Over the water'], [31, 'Up onto the wall, leaning out'], [37, 'Along it'], [41, 'Off, faster than before'], [46, 'Gone']],
    build: ['Take the water surface, the stairs and the swept steps from Superspeed: ask "is this a runner" in one place', 'Banking is the client\'s move, checked by the server, as wall running is (speed/WallRun); the height comes from the speed', 'The road leans with the runner, so on the wall it lies out from the stone'],
    draw(c, t) {
      footRings(c, BRUN, t, { a: 1.1 });
      BRUN.draw(c, t, { hide: t > 46 });
      // the water is thrown up in two wings, opening behind the feet
      if (!c.solid()) {
        const wet = q => q[0] > -9 && q[0] < -2.4, N = 26, st = i => 15 + i * 0.55;
        const wing = i => { const tt = st(i), p = BP.at(BRUN.S(tt)), e = t - tt, d = BP.dir(BRUN.S(tt)), sd = norm(cross(d, UP)); return { p, e, sd, ok: e > 0 && e < 15 && wet(p), y: Math.max(0.02, 0.27 * e - 0.02 * e * e), out: 0.22 + 0.1 * e, a: smooth(0, 1.5, e) * (1 - e / 15) }; };
        for (let i = 0; i + 1 < N; i++) { const A = wing(i), B = wing(i + 1); if (!A.ok || !B.ok) continue; for (const g of [1, -1]) { const lo = q => add(q.p, add([0, 0.02, 0], mul(q.sd, g * q.out * 0.5))), hi = (q, x) => add(q.p, add([0, q.y * (0.45 + 0.75 * vn(47 + g, x * 0.8)), 0], mul(q.sd, g * q.out))), m = c.soft() ? 0.5 : 0.16, col = c.soft() ? [0.86, 0.94, 1] : MINT, k = x => 0.55 + 0.45 * vn(41 + g, x * 0.9); vq(c, [lo(A), lo(B), hi(B, i + 1), hi(A, i)], [col, col, col, col], [m * A.a * k(i + 9), m * B.a * k(i + 10), 0, 0]); } }
        for (let i = 0; i < N; i += 5) { const A = wing(i); if (A.ok) c.ringUp([A.p[0], 0.03, A.p[2]], 0.3 + 0.14 * A.e, 0.2, [0.85, 0.93, 1], (c.soft() ? 0.4 : 0.12) * A.a); }
      }
      // chips off the wall under the feet
      if (c.solid()) for (let i = 0; i < 14; i++) { const tt = 32 + i * 0.6, p = BP.at(BRUN.S(tt)), e = t - tt; if (e < 0 || e > 13 || p[1] < 0.8) continue; const s = 0.05 * (1 - e / 15); c.box(add(p, [-0.03 * e * hash(5, i), 0.05 * e - 0.012 * e * e, 0.05 + 0.08 * e * hash(6, i)]), s, s, s, e * 0.3, i, 0, STONE, 1); }
    },
  });

  // ---------------------------------------------------------------- Flyby
  const FTAP = makeRun({ path: mkPath([[-5.2, 0, -0.2], [-2, 0, -0.35], [0, 0, -0.42], [2, 0, -0.25], [4.2, 0, 0]]), t0: 9, t1: 18, n: 5, gap: 1.75, arr: 30, v: 1.25, pose: (t, s, p) => { const k = fade(s - 3.6, 3.4, 1.2, 1.6); return Object.assign({}, p, { raiseR: mixN(p.raiseR, 0.9, k), spreadR: mixN(p.spreadR, 1.25, k), roll: 0.15 * k }); } });
  const WPTS = [[-3.4, 0, -0.75], [-0.9, 0, 0.75], [1.6, 0, -0.75], [4.1, 0, 0.75]];
  const FWEAVE = makeRun({ path: mkPath([[-7, 0, 0.6], [-3.4, 0, 0.15], [-2.1, 0, 0], [-0.9, 0, -0.15], [0.4, 0, 0], [1.6, 0, 0.15], [2.9, 0, 0], [4.1, 0, -0.15], [6.8, 0, 0]]), t0: 9, t1: 27, n: 7, gap: 1.8, arr: 40, v: 1.3, r: 0.2 });
  const FBACK = makeRun({ path: mkPath([[-4.8, 0, 1.0], [-2, 0, 0.95], [0.2, 0, 0.75], [1.9, 0, 0.45], [2.6, 0, -0.45], [1.9, 0, -1.3], [0.2, 0, -1.35], [-2.2, 0, -1.1], [-4.8, 0, -0.75]]), t0: 9, t1: 25, n: 7, gap: 1.75, arr: 36, v: 1.35, r: 0.2 });
  scene({
    id: 'flyby', name: 'Flyby', kind: 'Core move, Level 1', length: 74, night: false,
    cam: { target: [-0.2, 1.05, 0], yaw: -Math.PI / 2 + 0.26, pitch: 0.17, dist: 8.2 },
    camFor(o) { return o.v === 'weave' ? { target: [0, 1.0, 0], yaw: -Math.PI / 2 + 0.24, pitch: 0.3, dist: 10.6 } : o.v === 'back' ? { target: [-1.0, 0.95, -0.1], yaw: -Math.PI / 2 + 0.24, pitch: 0.4, dist: 8.6 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: past one'], ['weave', 'Hold: foe to foe'], ['back', 'Sneaking: there and back']] }],
    about: 'Straight past the foe, close enough for an open palm to turn it round, and out the far side. That touch is light. What follows isn\'t: the road goes right by it, so when you stop, your light goes through. Held, you go from foe to foe and stitch the road through the whole crowd. Sneaking, you loop round behind and end where you began, so the light passes it going out and again coming home.',
    beats: [[0, 'A foe'], [5, 'Set'], [9, 'Gone'], [13, 'The palm turns it round in passing'], [18, 'Stopped, on its far side'], [22, 'The wind arrives'], [30, 'Then the light: once for every image behind it'], [42, 'Off its feet']],
    beatsBy: {
      weave: [[0, 'Four foes'], [9, 'Off'], [12, 'Past the first, and round'], [20, 'The road is stitched through all of them'], [27, 'Stopped'], [40, 'The light runs the stitch'], [52, 'Each in turn, harder toward the end']],
      back: [[0, 'A foe'], [9, 'Past it'], [16, 'Round behind'], [25, 'Back where you began'], [36, 'The light goes out along the road, through it'], [44, 'And again on the way home']],
    },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['The dash is a swept path (SpeedService.swept), sent as motion, never a teleport: the road needs its points', 'The touch deals little and turns the foe; the weight is all in the arrival', 'With no foe in reach it is a plain dash that still lays a road'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const R = FTAP, Z = [0, 0, 0.5], s = R.P.near(Z), touch = 14, spin = easeOut(clamp((t - touch) / 7, 0, 1));
        footRings(c, R, t, { every: 2 }); R.draw(c, t); rush(c, R.end, [1, 0, 0], 20, t);
        foe(c, Z, Math.PI + Math.PI * spin, t, { hits: R.hits(s, 1.7), dir: norm([1, 0, 0.45]), lift: 0.55, pose: { roll: 0.18 * Math.sin(Math.PI * spin) } });
        land(c, add(chest(Z), [0, 0, -0.25]), [1, 0, 0], touch, t, 0.4, 5); R.strikes(c, add(Z, [0, 0, -0.1]), s, t, 0.9, 11);
        return;
      }
      if (v === 'weave') {
        const R = FWEAVE;
        footRings(c, R, t, { every: 2 }); R.draw(c, t); rush(c, R.end, [1, 0, 0], 29, t);
        WPTS.forEach((Z, i) => {
          const s = R.P.near(Z), touch = (() => { let x = R.t0; while (R.S(x) < s && x < R.t1) x += 0.1; return x; })(), spin = easeOut(clamp((t - touch) / 7, 0, 1)), z2 = [Z[0], 0, Z[2] * 0.72];
          foe(c, z2, Math.PI + (i % 2 ? -1 : 1) * 2.7 * spin, t, { hits: R.hits(s, 1.3 + 0.2 * i), dir: norm([1, 0, Z[2] * 0.35]), lift: 0.3 + 0.2 * i, seed: i });
          land(c, add(chest(z2), [0, 0, -Math.sign(Z[2]) * 0.25]), [1, 0, 0], touch, t, 0.35, 20 + i); R.strikes(c, z2, s, t, 0.8, 30 + i * 9);
        });
        return;
      }
      const R = FBACK, Z = [0, 0, -0.25], s1 = R.P.near(Z, 0, 6.2), s2 = R.P.near(Z, 8.5, R.L), T1 = R.times(s1), T2 = R.times(s2), all = [...T1, ...T2].sort((a, b) => a - b);
      footRings(c, R, t, { every: 2 }); R.draw(c, t); rush(c, R.end, [-1, 0, 0], 27, t);
      const last = all[all.length - 1];
      foe(c, Z, 0 + Math.PI * (1 - easeOut(clamp((t - 14) / 7, 0, 1))), t, { hits: all.map(x => [x, x === last ? 1.6 : 0.03, x === last]), dir: norm([-0.8, 0, 0.75]), lift: 0.6 });
      T1.forEach((x, i) => land(c, add(chest(Z), [0, 0.1 * i, 0.2]), [1, 0, 0], x, t, 0.8, 50 + i)); T2.forEach((x, i) => land(c, add(chest(Z), [0, 0.1 * (i % 3), -0.2]), [-1, 0, 0], x, t, x === last ? 1.2 : 0.8, 60 + i));
    },
  });

  // ---------------------------------------------------------------- Orbit
  const OF = [-0.4, 0, 0], ORB = (() => { const r = 1.15, a0 = Math.PI / 2, a1 = a0 - TAU * 1.04; const enter = [OF[0], 0, r], pts = [...straight([-7, 0, 1.5], enter), ...circle(OF, r, a0, a1)], e = pts[pts.length - 1], d = norm(sub(e, pts[pts.length - 2])); return mkPath([...pts, ...straight(add(e, mul(d, 0.2)), add(e, mul(d, 6.2))), add(e, mul(d, 6.2))], true); })();
  clearOn(ORB, 6.6, 14.1, 0.42);
  const ORUN = makeRun({ path: ORB, t0: 8, t1: 30, n: 7, gap: 2.0, arr: 42, v: 1.5, r: 0.22, pose: (t, s, p) => { const k = fade(s - 6, 8.6, 1, 1.2); return Object.assign({}, p, { raiseR: mixN(p.raiseR, 1.1, k), spreadR: mixN(p.spreadR, 1.35, k), roll: mixN(p.roll, -0.62, k) }); } });
  const TT = [1.6, 0, 0], TREE = (() => { const r = 0.95, a0 = Math.PI / 2, a1 = a0 - Math.PI * 1.13; const pts = [...straight([-6.5, 0, 1.25], [TT[0], 0, r]), ...circle(TT, r, a0, a1)], e = pts[pts.length - 1], d = norm(sub(e, pts[pts.length - 2])); return mkPath([...pts, ...straight(add(e, mul(d, 0.2)), add(e, mul(d, 7.4))), add(e, mul(d, 7.4))], true); })();
  const TRUN = makeRun({ path: TREE, t0: 8, t1: 27, n: 5, gap: 2.1, arr: 38, v: 1.5, r: 0.25, pose: (t, s, p) => { const k = fade(s - 7.4, 4.6, 0.8, 1.2); return Object.assign({}, p, { raiseR: mixN(p.raiseR, 1.2, k), spreadR: mixN(p.spreadR, 1.5, k), roll: mixN(p.roll, -0.7, k) }); } });
  scene({
    id: 'orbit', name: 'Orbit', kind: 'Core move, Level 1', length: 78, night: true,
    cam: { target: [0.7, 0.9, 0.1], yaw: -Math.PI / 2 + 0.16, pitch: 0.4, dist: 9.2 },
    camFor(o) { return o.v === 'tree' ? { target: [-1.4, 1.1, -0.5], yaw: -Math.PI / 2 + 0.24, pitch: 0.34, dist: 9.8 } : this.cam; },
    options: [{ key: 'v', label: 'Round', start: 0, values: [['foe', 'A foe'], ['tree', 'A tree']] }],
    stage(c, opt) { if (opt.v === 'tree') tree(c, TT[0], TT[2], 3.4, 0.85); },
    about: 'Swing round something and leave it faster than you came. Round a foe: once and a bit, close in, the body hung out over the turn, and off where you aim into the next one. The foe turns on the spot trying to follow and ends up dizzy, inside a loop of road. Round a tree: a palm on the trunk, and you\'re going back the way you came with nothing lost, straight through whoever was chasing you.',
    beats: [[0, 'A foe, and another beyond it'], [8, 'In close'], [17, 'Round it, hung out over the turn'], [24, 'And off, faster'], [30, 'Stopped past the second'], [42, 'The light runs the road, loop and all'], [54, 'The second takes most of it']],
    beatsBy: { tree: [[0, 'A foe on your heels'], [8, 'Straight for the tree'], [16, 'A palm on the trunk'], [20, 'And back the way you came'], [27, 'Past the one who was chasing you'], [38, 'The light follows, round the tree and through it']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['What can be swung round: a foe, a post, a trunk, a corner, a fence end, up to 8 blocks off; show a faint ring round the one that will be used', 'The path is an arc then a tangent, worked out at the press, so the server and the drawing agree', 'Leaving speed is entering speed plus a step, up to the Level\'s top'],
    draw(c, t) {
      if (this.opt.v === 'tree') {
        const R = TRUN, ex = R.P.dir(R.L), Z = add(R.end, add(mul(ex, -2.6), [0, 0, 0])), s = R.P.near(Z), z0 = [-5.6, 0, 0.3], p = walkTo(z0, Z, 6, 30, t);
        footRings(c, R, t, { every: 2 }); R.draw(c, t); rush(c, R.end, ex, 29, t);
        dring(c, [TT[0], 0.06, TT[2]], 0.95, 0.16, [0, 0, 1], 0.7 * fade(t - 2, 14, 3, 5));
        foe(c, p, yawTo(z0, Z) + 0.0, t, { walk: t < 30, hits: R.hits(s, 1.9), dir: norm(add(ex, [0, 0, 1.2])), lift: 0.6 }); R.strikes(c, Z, s, t, 0.9, 5);
        if (c.solid() && t > 15 && t < 34) for (let i = 0; i < 9; i++) { const e = t - 16 - i * 0.4; if (e < 0) continue; const s2 = 0.09 * (1 - e / 18); if (s2 > 0) c.box([TT[0] + (hash(3, i) - 0.5) * 2.2, Math.max(0.05, 3 - 0.02 * e * e - hash(4, i)), TT[2] + (hash(5, i) - 0.5) * 2.2], s2, 0.02, s2, e * 0.2 + i, 0.4 * Math.sin(e * 0.4 + i), 0, LEAF, 1); }
        return;
      }
      const R = ORUN, ex = R.P.dir(R.L), Z2 = add(R.end, mul(ex, -1.7)), s2 = R.P.near(Z2, 14), sc = R.S(t), after = yawTo(OF, R.P.at(14.1)) + 0.9;
      footRings(c, R, t, { every: 2 }); R.draw(c, t); rush(c, R.end, ex, 32, t);
      dring(c, [OF[0], 0.06, OF[2]], 1.15, 0.18, [1, 0, 0], 0.7 * fade(t - 2, 12, 3, 5));
      const dizzy = smooth(21, 26, t), yaw = t < 17 ? mixN(Math.PI, 2.47, smooth(13, 17, t)) : t < 24 ? yawTo(OF, R.P.at(sc)) + 0.9 : after - 6 * (1 - Math.exp(-(t - 24) * 0.06)), LT = R.times(R.P.near(OF, 8, 13));
      foe(c, OF, yaw, t, { pose: { raiseR: 1.4 - 0.9 * dizzy, raiseL: 1.4 - 1.0 * dizzy, spreadR: 0.5 * dizzy, spreadL: 0.6 * dizzy, roll: 0.16 * dizzy * Math.sin(t * 0.3), headPitch: 0.3 * dizzy }, hits: LT.map((x, i) => [x, i === LT.length - 1 ? 0.9 : 0.02, i === LT.length - 1]), dir: norm([-0.4, 0, 1]), lift: 0.3 });
      LT.forEach((x, i) => land(c, chest(OF), fwd(i * 2.1), x, t, 0.65, 70 + i));
      foe(c, Z2, Math.PI, t, { hits: R.hits(s2, 2.2), dir: norm(add(ex, [0, 0, 1.1])), lift: 0.8, armour: { helmet: true, chest: true } }); R.strikes(c, Z2, s2, t, 0.95, 40);
    },
  });

  // ---------------------------------------------------------------- Dead Stop
  const DTAP = makeRun({ path: mkPath([[-13, 0, -1.6], [-8, 0, -1.2], [-3, 0, -0.4], [1.2, 0, 0.2]]), t0: 2, t1: 17, n: 7, gap: 1.85, arr: 31, v: 1.9, r: 0.2, last: () => STAND, bow: 0.95 });
  const MEET = makeRun({ path: mkPath([[-7.2, 0, 0], [-2, 0, 0.12], [2, 0, 0.1], [6.2, 0, 0]]), t0: 4, t1: 17, n: 5, gap: 2.4, arr: 28, v: 1.25, r: 0.25 });
  scene({
    id: 'deadstop', name: 'Dead Stop', kind: 'Core move, Level 3', length: 78, night: false,
    cam: { target: [0.2, 1.05, 0], yaw: -Math.PI / 2 - 0.5, pitch: 0.12, dist: 5.9 },
    camFor(o) { return o.v === 'meet' ? { target: [0, 1.2, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.24, dist: 10.6 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: stop'], ['meet', 'Sneaking: go and meet it']] }],
    about: 'Flat out, then standing. No skid, no stagger: one tick, upright, quite still. Everything else gets there afterwards, in order: the wind, the dust, the rings, and last of all your light, image after image. Sneaking, you turn on your heel and run back down your own road to meet it. You and your light run into each other in the middle, and the flash throws everyone near.',
    beats: [[0, 'Flat out'], [17, 'Stopped'], [19, 'The wind goes on past'], [23, 'The dust arrives'], [27, 'Quite still'], [31, 'Then the light'], [44, 'All of it, home']],
    beatsBy: { meet: [[0, 'A run through a crowd'], [17, 'Stopped'], [22, 'Turned on the heel'], [28, 'Back down your own road, and your light coming the other way'], [33, 'They meet'], [36, 'Everyone near is thrown']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['The body stops on the press; every effect here is late on purpose, in this order, and never drawn before it', 'No skid pose and no scorch: those are Superspeed\'s stop', 'Meeting it: the flash is where the two will be on the same tick, known at the press, so rings bunch there first as the warning'],
    draw(c, t) {
      if (this.opt.v === 'tap') {
        const R = DTAP, d = R.P.dir(R.L);
        footRings(c, R, t, { every: 2 }); R.draw(c, t); rush(c, R.end, d, 18, t, { n: 16 });
        for (let i = 0; i < 4; i++) { const e = t - 21 - i * 2; if (e > 0 && e < 14) dring(c, add(R.end, [0, 0.05, 0]), 0.3 + 0.24 * e, 0.12, d, 0.6 * (1 - e / 14)); }
        return;
      }
      const R = MEET, go = clamp((t - 27) / 6, 0, 1), X = [0.35, 0, 0.1], tm = 33, foes = [[-1.7, 1.0], [-0.4, -1.1], [1.5, -0.9], [2.0, 1.1], [0.4, 1.4]];
      if (t < tm) {
        footRings(c, R, t); R.draw(c, t, { hide: t >= 27 });
        if (t >= 27) { const p = lerp(R.end, X, easeIn(go) * 0.3 + go * 0.7), s = 30 - p[0]; runner(c, p, Math.PI, [-1, 0, 0], stride(s, 0.95), smooth(0, 0.4, go)); bow(c, add(p, [-1, 0, 0]), [-1, 0, 0], 0.95, 0.9 * go); }
      } else {
        const e = t - tm, pose = mixPose(stride(30, 0.9), STAND, smooth(tm, tm + 2, t)); K.figure(c, 'hero', X, Math.PI, pose);
        flash(c, chest(X), 2.0 + 0.2 * e, HOT, 0.95 * Math.max(0, 1 - e / 7)); flash(c, chest(X), 4, TEAL, 0.14 * Math.max(0, 1 - e / 12)); home(c, 'hero', X, Math.PI, pose, e);
        for (let i = 0; i < 3; i++) { const q = e - i * 1.6; if (q > 0 && q < 16) dring(c, add(X, [0, 0.06, 0]), 0.4 + 0.42 * q, 0.3, [1, 0, 0], 0.9 * (1 - q / 16)); }
        burst(c, X, 0.6 + 4.6 * easeOut(e / 13), 1.9, 1.1 * Math.max(0, 1 - e / 13));
        rush(c, X, [-1, 0, 0], tm + 2, t);
      }
      // the warning: rings bunching onto the spot where they'll meet
      for (let i = 0; i < 4; i++) { const k = clamp((t - 21 - i * 2) / (11 - i * 2), 0, 1); if (k > 0 && t < tm) dring(c, add(X, [0, 0.055, 0]), mixN(3.0, 0.5 + 0.18 * i, easeOut(k)), 0.12, [1, 0, 0], 0.7 * k); }
      foes.forEach(([x, z], i) => { const at = [x, 0, z], d = norm(sub(at, X)); foe(c, at, Math.PI - Math.sign(z) * 0.5 * smooth(18, 24, t), t, { hits: [[tm + 0.5, 2.4, true]], dir: d, lift: 0.9, over: 15, seed: i, walk: t < 12 }); land(c, chest(at), d, tm + 0.5, t, 0.8, 80 + i); });
    },
  });

  // ---------------------------------------------------------------- Slow Light (its slowed time: Dead Stop, held)
  /** World time at tick t when it runs at these rates from these ticks on: [[tick, rate], ...], each change eased. */
  function clock(steps) {
    const rate = t => steps.reduce((r, [a, v, e]) => mixN(r, v, smooth(a, a + (e || 4), t)), 1), W = [0];
    for (let i = 1; i <= 520; i++) W.push(W[i - 1] + rate(i * 0.5 - 0.25) * 0.5);
    const at = t => { const x = clamp(t * 2, 0, 519.99), i = Math.floor(x); return mixN(W[i], W[i + 1], x - i); };
    at.rate = rate;
    return at;
  }
  /**
   * Where light runs slow, for a scene's slow(): within r of every point given (the road, then the runner last). It opens
   * from the road outward as open goes 0 to 1, and closes from the outside in, onto the last point, as shut goes 0 to 1.
   */
  function redPlace(pts, r, open, shut, sky = 0.8) {
    const E = pts[pts.length - 1], far = Math.max(...pts.map(p => Math.hypot(p[0] - E[0], p[2] - E[2]))) + r, F = far * (1 - shut);
    const at = pts.map(p => [p[0], p[1], p[2], shut > 0 ? Math.max(0, Math.min(r, F - Math.hypot(p[0] - E[0], p[2] - E[2]))) : r * open + 1.4 * smooth(0, 0.1, open) * (1 - open)]);
    return { at: at.filter(q => q[3] > 0.05), by: 0.94 * smooth(0, 0.3, open), sky: sky * open * (1 - shut), rim: shut > 0 ? [0.1, 1.15, 1.0] : [1.1, 0.16, 0.12], rimBy: shut > 0 ? 1.1 * (1 - smooth(0.85, 1, shut)) : 0.55 };
  }
  /** How red a spot is, 0 to 1, in a redPlace. */
  const redAt = (S, p) => S ? Math.max(0, ...S.at.map(q => smooth(q[3], q[3] - 1.6, Math.hypot(p[0] - q[0], p[2] - q[2])))) : 0;
  /** Points every few blocks along a path between a and b, ten at most, b last. */
  const along = (P, a, b, n = 9) => Array.from({ length: n }, (_, i) => P.at(a + (b - a) * i / (n - 1)));
  /**
   * Rain that keeps the place's time: outside the red it falls in grey streaks; inside it hangs, and because each drop's
   * light is stretched as it leaves the sky and pressed as it nears the ground, it is a red thread with a teal bead under it.
   */
  function rain(c, t, W, S, o = {}) {
    if (c.solid()) return;
    const n = o.n || 190, H = 8.5, r = o.r || 11, cx = o.at || [0, 0, 0], day = c.daylight > 0.7;
    for (let i = 0; i < n; i++) {
      const a = hash(301, i) * TAU, q = Math.sqrt(hash(302, i)) * r, x = cx[0] + Math.cos(a) * q, z = cx[2] + Math.sin(a) * q, k = redAt(S, [x, 0, z]);
      const fell = mixN(t, W(t), k > 0.5 ? 1 : 0) * 0.95 + hash(303, i) * H, y = H - fell % H, p = [x, y, z], near = smooth(2.5, 6, dist(p, c.camera()));
      if (near <= 0.01) continue;
      if (k < 0.5) { c.ribbonW([[x, y + 1.2, z], [x, y + 0.4, z], [x, y - 0.3, z]], [0.012, 0.022, 0.012], c.soft() ? (day ? [0.5, 0.58, 0.68] : [0.4, 0.47, 0.56]) : [0.4, 0.5, 0.6], [0, (c.soft() ? 0.5 : 0.12) * near, 0]); continue; }
      const L = 0.55 + 0.7 * hash(304, i);
      c.ribbonW([[x, y + L, z], [x, y + L * 0.35, z], [x, y, z]], [0.01, 0.026, 0.034], c.soft() ? RED_D : RED, [0, (c.soft() ? 0.5 : 0.3) * near, (c.soft() ? 0.65 : 0.5) * near]);
      if (y > 0.15) c.glowAt([x, y - 0.03, z], 0.06, TEAL, (c.soft() ? 0.6 : 0.5) * near);
    }
  }
  /** A shot in slow light: the light ahead of it pressed into a stack of teal rings, the light behind it drawn out in red ones. */
  function slowShot(c, p, dir, k, o = {}) {
    dir = norm(dir);
    K.arrow(c, sub(p, mul(dir, 0.95)), dir);
    k *= smooth(0.7, 2.2, dist(p, c.camera()));
    if (c.solid() || k <= 0.01) return;
    for (let i = 0; i < 4; i++) c.ring(add(p, mul(dir, 0.08 + 0.075 * i + 0.016 * i * i)), dir, 0.09 + 0.055 * i, 0.05, 0, TAU, c.soft() ? TEAL_D : i ? TEAL : MINT, k * (c.soft() ? 0.75 : 0.9) * (1 - 0.17 * i));
    for (let i = 0; i < 6; i++) c.ring(sub(p, mul(dir, 1.05 + 0.34 * i + 0.13 * i * i)), dir, 0.11 + 0.06 * i, 0.07 + 0.012 * i, 0, TAU, c.soft() ? RED_D : RED, k * (c.soft() ? 0.8 : 0.62) * (1 - i / 6.5));
    c.ribbonW([sub(p, mul(dir, 4.4)), sub(p, mul(dir, 1.8)), sub(p, mul(dir, 0.3))], [0.02, 0.1, 0.07], c.soft() ? RED_D : RED, [0, k * 0.4, k * 0.55]);
  }
  /** The runner, who keeps their own colours and their own time where everything else is red. */
  function clear(c, p, yaw, dir, pose, k, kind = 'hero') {
    K.figure(K.own(c), kind, p, yaw, pose);
    if (k <= 0.01) return;
    late(c, kind, add(p, mul(dir, -0.45 * k)), yaw, pose, -0.35, 0.5 * k);
    late(c, kind, add(p, mul(dir, 0.22 * k)), yaw, pose, 0.7, 0.2 * k);
  }
  /** A late image used up for a second of slow: it burns red from the feet up and goes into the place around it. */
  function spend(c, p, yaw, pose, e) {
    if (c.solid() || e < 0 || e > 14) return;
    const k = e / 14;
    tinted(c, 'hero', p, yaw, pose, (c.soft() ? 0.55 : 0.6) * (1 - k) ** 1.5, () => c.soft() ? RED_D : mixc(HOT, RED, smooth(0, 0.25, k)), 1 + 0.35 * k);
    dring(c, add(p, [0, 0.05, 0]), 0.3 + 2.6 * easeOut(k), 0.3, [1, 0, 0], 0.7 * (1 - k));
    flash(c, chest(p, 1), 1.5, RED, 0.45 * Math.max(0, 1 - e / 7));
  }
  const KEEP = Object.assign({}, STAND, { raiseR: -1.1, spreadR: 0.42, headPitch: 0.05 });

  // through a crowd: a run in from the left, the stop, then the road drawn through everybody
  const SLA = mkPath([[-14, 0, 2.9], [-10, 0, 2.5], [-6.8, 0, 2.1], [-4.6, 0, 1.75]]), SLB = mkPath([[-4.6, 0, 1.75], [-3.2, 0, 1.62], [-1.7, 0, 1.3], [-0.75, 0, 0.2], [-0.35, 0, -1.5], [0.7, 0, -2.0], [1.45, 0, -1.1], [1.6, 0, 0.5], [2.1, 0, 1.75], [3.2, 0, 1.55], [3.75, 0, 0.3], [4.3, 0, -1.35], [5.5, 0, -1.75], [6.6, 0, -0.9], [6.9, 0, 0.5]]);
  const SLP = (() => { const pts = []; for (let s = 0; s < SLA.len; s += 0.25) pts.push(SLA.at(s)); for (let s = 0; s < SLB.len; s += 0.25) pts.push(SLB.at(s)); pts.push(SLB.at(SLB.len)); return mkPath(pts, true); })();
  const SLT = { stop: 17, go: 28, end: 70, let: 76, arr: 84 }, SLW = clock([[18, 0.5, 5], [27, 0.125, 6], [77, 1, 4]]), SLI = [1.0, 3.0, 5.0, 7.0, 8.8], SLGONE = [38, 58];
  const SLS = t => t < SLT.stop ? SLA.len * (0.18 + 0.82 * clamp((t - 3) / 14, 0, 1)) : t < SLT.go ? SLA.len : SLA.len + (SLP.len - SLA.len) * (k => k < 0.12 ? k * k / 0.24 : (k - 0.06) / 0.94)(clamp((t - SLT.go) / (SLT.end - SLT.go), 0, 1));
  const SLFO = [
    { at: [-1.55, 0, 0.55], face: 2.75, kind: 'zombie', seed: 1 }, { at: [0.55, 0, -1.15], face: 2.6, kind: 'zombie', seed: 4, swings: [34] }, { at: [2.7, 0, 0.7], face: 3.0, kind: 'zombie', seed: 7, armour: { helmet: true, chest: true } },
    { at: [5.15, 0, -0.85], face: 2.85, kind: 'skeleton', seed: 9 },
  ];
  // the faster you go: laps round someone who has just been thrown in the air
  const PLP = mkPath(circle([0, 0, 0], 3.1, 2.2, 2.2 - TAU * 5.2), true), PLW = clock([[6, 0.5, 4], [20, 0.25, 4], [46, 0.125, 5], [92, 1, 4]]);
  const PLS = t => t < 20 ? 0 : t < 46 ? 9.5 * ((t - 20) / 26) : t < 90 ? 9.5 + (PLP.len - 9.5) * (t - 46) / 44 : PLP.len;
  scene({
    id: 'slowlight', name: 'Slow Light', kind: 'Its slowed time: Dead Stop, held. Level 3', length: 128, night: false,
    cam: { target: [-0.4, 0.95, 0], yaw: -Math.PI / 2 + 0.16, pitch: 0.3, dist: 11 },
    camFor(o) { return o.v === 'pace' ? { target: [0, 1.55, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.25, dist: 9.2 } : this.cam; },
    options: [{ key: 'v', label: 'Watch', start: 0, values: [['crowd', 'A road through a crowd'], ['pace', 'The faster you go']] }],
    about: 'Hold the stop, and you hold your own light back. Stretched light is red, and a clock seen in it runs slow, so the place round your road goes ember red and nearly stops: rain hangs in threads, an arrow creeps along behind a stack of pressed rings. You and your friends keep your own colours and your own time. Now you can draw your road exactly where you want it, round and past every one of them. But each second uses up a late image, oldest first, and an image you spend won\'t strike. Let go, the edge turns teal and sweeps in, time picks up as it passes, and the light you kept runs the whole road. The faster you go, the slower they go: half speed while you stand, a quarter at a run, an eighth flat out.',
    beats: [[0, 'In, with five images out'], [17, 'The stop, and hold: your light stays where it is'], [21, 'The red washes out from your road'], [28, 'You keep your own time. They don\'t'], [38, 'One second: the oldest image is used up'], [44, 'The road goes wherever you want it'], [58, 'Two seconds, two images'], [70, 'Where you stop is still the aim'], [76, 'Let go: the edge turns teal and comes in'], [84, 'And the light you kept runs all of it']],
    beatsBy: { pace: [[0, 'Someone thrown in the air'], [6, 'Hold your light back. Standing still: half speed'], [20, 'At a run: a quarter'], [46, 'Flat out: an eighth. They hang there'], [90, 'You stop, and let go'], [96, 'They come down']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['A field like the ones TimeFlow gathers, with a new shape: within 16 blocks of the runner or of any point of their road. Send the road\'s points when an image goes, not every tick', 'The rate has three steps (2, 4, 8), from the runner\'s speed this second, so the mob clock, shots, rain, particles and blasts all follow it as they do for Perception', 'Friends are spared with TemporalSharing.spare. No clock face, no amber, no gold: those are Space-Time\'s and Superspeed\'s', 'The red is a colour grade by distance to the road, in the runner\'s post chain, and a tint for everyone else it holds; the runner and friends are drawn outside it'],
    slow(t, opt) {
      if (opt.v === 'pace') return t < 6 || t > 101 ? null : redPlace([PLP.at(PLS(t)), [0, 0, 0]].concat(along(PLP, Math.max(0, PLS(t) - 9), PLS(t), 6)), 6.4, smooth(6, 14, t), smooth(92, 100, t), 0.72);
      if (t < 18 || t > 85) return null;
      const s = SLS(t), rear = t > SLGONE[1] ? SLI[2] : t > SLGONE[0] ? SLI[1] : SLI[0];
      return redPlace(along(SLP, rear, s, 10), 7.6, smooth(18, 27, t), smooth(SLT.let, 85, t), 0.72);
    },
    draw(c, t) {
      const S = this.slow(t, this.opt), crowd = this.opt.v !== 'pace', W = crowd ? SLW : PLW, w = W(t);
      rain(c, t, W, S, { at: crowd ? [0.8, 0, 0] : [0, 0, 0] });
      if (!crowd) {
        const s = PLS(t), quick = t < 20 ? 0 : t < 46 ? 0.45 * smooth(20, 25, t) : t < 90 ? mixN(0.45, 1, smooth(46, 52, t)) : 0, p = PLP.at(s), d = PLP.dir(s);
        // the one in the air: up at tick 2, and down when time lets them
        const e = w - 2, up = clamp(e / 36, 0, 1), arc = x => Math.max(0, 0.3 * x - x * x / 120), body = [-0.9 + 1.7 * up, arc(Math.max(0, e)), 0.2], pose = { raiseR: 1.4 + 1.2 * up, raiseL: 1.2 + 1.5 * up, spreadR: 0.5 * up, spreadL: 0.7 * up, legR: 0.6 * up, legL: -0.5 * up, tumble: -1.55 * up };
        K.figure(c, 'zombie', body, Math.PI, pose);
        if (S) for (const b of [1.2, 2.4, 3.8]) { const e2 = Math.max(0, e - b), u2 = clamp(e2 / 36, 0, 1); if (up > 0 && up < 1) late(c, 'zombie', [-0.9 + 1.7 * u2, arc(e2), 0.2], Math.PI, Object.assign({}, pose, { tumble: -1.55 * u2 }), -0.75, 0.34 * (1 - b / 5)); }
        if (e > 0 && e < 8) land(c, [-0.9, 1.0, 0.2], [0.4, 1, 0], 2, W(t) < 9 ? w : 99, 0.9, 11);
        for (let i = 0; i < 9; i++) if (c.solid() && e > 0) { const q = e * (0.7 + 0.5 * hash(5, i)), y = 0.05 + (0.2 + 0.16 * hash(6, i)) * q - 0.0125 * q * q; if (y > 0) c.box([-0.9 + (hash(7, i) - 0.45) * 0.16 * q, y, 0.2 + (hash(8, i) - 0.5) * 0.16 * q], 0.07, 0.07, 0.07, i + q * 0.1, q * 0.08, 0, i % 3 ? DIRT : STONE, 1); }
        // the runner, their road and the images still out
        if (s > 0.2) road(c, PLP, Math.max(0, s - mixN(5, 13, quick)), s, t, { len: 13, a: 0.8 * (1 - smooth(94, 104, t)) });
                for (let i = 0; i < 5; i++) { const a0 = 2.35 + 0.82 * (i + 1), q = [Math.cos(a0) * 3.1, 0, Math.sin(a0) * 3.1], yaw = a0 - Math.PI / 2, sp = stride(i * 2 + 1, 0.9); const gone = [26, 46, 66, 86][4 - i]; if (gone == null || t < gone) { if (t < 100) late(c, 'hero', q, yaw, sp, -0.3 - 0.13 * i, 0.85); } else spend(c, q, yaw, sp, t - gone); }
        if (t < 20) clear(c, p, PLP.yaw(0), d, mixPose(mixPose(STAND, KEEP, smooth(4, 9, t)), SET, smooth(16, 20, t)), 0);
        else if (t < 90) clear(c, p, PLP.yaw(s), d, mixPose(stride(s, 0.3, PLP.turn(s)), stride(s, 1, PLP.turn(s) * 1.6), quick), quick);
        else { K.figure(K.own(c), 'hero', PLP.at(PLP.len), PLP.yaw(PLP.len), mixPose(stride(s, 0.9), STAND, smooth(90, 92, t))); home(c, 'hero', PLP.at(PLP.len), PLP.yaw(PLP.len), STAND, t - 101); }
        return;
      }
      const s = SLS(t), P = SLP, T = SLT, k = t < T.stop ? smooth(2, 6, t) : t < T.go ? 0 : t < T.end ? smooth(T.go, T.go + 6, t) : 0, v = 2.3, go = e => e <= 0 ? 0 : v * (e - 1.2 * (1 - Math.exp(-e / 1.2))), kept = SLI.slice(2);
      const when = (x, y) => { let e = 0; while (go(e) < y - x && e < 90) e += 0.05; return T.arr + e; };
      // the road, from the oldest image still out
      const rear = t < SLGONE[0] ? 0 : t < SLGONE[1] ? mixN(0, SLI[1] - 1, smooth(38, 46, t)) : t < T.arr ? mixN(SLI[1] - 1, SLI[2] - 1, smooth(58, 66, t)) : kept[0] + go(t - T.arr);
      if (rear < s - 0.1) road(c, P, rear, s, t, { len: 24, a: t < T.arr ? 0.92 : 0.7 });
      SLI.forEach((x, i) => {
        const sp = stride(x * 2.2, 0.95, P.turn(x)), gone = SLGONE[i];
        if (gone != null && t >= gone) { spend(c, P.at(x), P.yaw(x), sp, t - gone); return; }
        if (t < T.arr) { const a = smooth(x + 0.4, x + 1.6, s); if (a > 0) late(c, 'hero', P.at(x), P.yaw(x), sp, -0.85 + 0.13 * i, a * 0.9); return; }
        const y = x + go(t - T.arr); if (y >= P.len) return;
        const h = mixN(-0.6, 1, smooth(0, 7, y - x)); road(c, P, Math.max(x, y - 3), y, t, { coming: smooth(0, 3, y - x) }); late(c, 'hero', P.at(y), P.yaw(y), stride(y, 0.95, P.turn(y)), h, 0.95 * (1 - smooth(P.len - 0.7, P.len, y)));
      });
      // the crowd, on the place's own time
      SLFO.forEach((f, i) => {
        const near = P.near(f.at, SLA.len + 1), hits = kept.map(x => when(x, near)).sort((a, b) => a - b), step = f.kind === 'zombie' ? walkTo([0, 0, 0], mul(fwd(f.face), 0.5), 2, 40, w) : [0, 0, 0], at = add(f.at, step), d = P.dir(near);
        foe(c, at, f.face, w, { kind: f.kind, seed: f.seed, walk: f.kind === 'zombie', swings: f.swings, armour: f.armour, hits: hits.map((x, j) => [W(x), j === 2 ? 2.1 : 0.1, j === 2]), dir: norm([d[0] * 0.6 + 0.2, 0, i % 2 ? -0.7 : 0.8]), lift: 0.7, pose: f.kind === 'skeleton' ? { raiseR: 1.3, raiseL: 1.5 } : null });
        hits.forEach((x, j) => land(c, add(chest(at), [0, 0.12 * (j - 1), 0]), d, x, t, j === 2 ? 1.15 : 0.75, 40 + i * 9 + j));
      });
      // an arrow that was on its way
      const a0 = [4.6, 1.42, -0.55], aim = norm(sub([-4.6, 1.3, 1.75], a0)), fly = (w - 12) * 0.5, p0 = add(a0, mul(aim, fly));
      if (fly > 0 && fly < 11.4) slowShot(c, add(p0, [0, -0.0032 * fly * fly, 0]), norm(add(aim, [0, -0.0064 * fly, 0])), S ? redAt(S, p0) : 0.15);
      // the runner
      const p = P.at(s), d = P.dir(s), yaw = P.yaw(s);
      if (t < T.stop) { runner(c, p, yaw, d, mixPose(SET, stride(s, 0.95), smooth(0, 4, t)), k); footRings(c, { t0: 0, t1: T.stop, S: SLS, P, speed: () => 1 }, t); }
      else if (t < T.go) clear(c, p, yaw, d, mixPose(mixPose(stride(s, 0.95), KEEP, smooth(17, 19, t)), SET, smooth(25, 28, t)), 0);
      else if (t < T.end) clear(c, p, yaw, d, mixPose(SET, stride(s, 0.95, P.turn(s) * 1.4), smooth(28, 32, t)), k);
      else { const ps = mixPose(mixPose(stride(s, 0.9), KEEP, smooth(70, 72, t)), STAND, smooth(82, 85, t)); K.figure(K.own(c), 'hero', p, yaw, ps); kept.forEach(x => home(c, 'hero', p, yaw, ps, t - when(x, P.len))); }
      if (t > 17) rush(c, SLA.at(SLA.len), SLA.dir(SLA.len), 18, 18 + (w - W(18)), { n: 7 });
      if (t > T.let && t < 90) for (let i = 0; i < 2; i++) dring(c, add(p, [0, 0.05, 0]), mixN(3.4, 0.4, smooth(T.let + 3 + i * 2, 86 + i * 2, t)), 0.22, [1, 0, 0], 0.7 * fade(t - T.let - 3 - i * 2, 9, 2, 3));
    },
  });

  // from inside: the same thing through the runner's eyes
  const SIP = mkPath([[-15, 0, 0.1], [-9, 0, 0], [-5.4, 0, 0], [-3.9, 0, -0.12], [-2.4, 0, -0.55], [-0.4, 0, -0.55], [1.2, 0, 0.25], [2.9, 0, 0.75], [4.6, 0, 0.3], [6.2, 0, -0.6], [7.9, 0, -0.95], [9.6, 0, -1.05], [11.4, 0, -1.0]]);
  SIP.clear = s => 1 - smooth(SIP.len - 6, SIP.len - 2.3, s);
  const SIL = SIP.near([-5.4, 0, 0]), SIT = { stop: 14, go: 26, end: 70, let: 86, arr: 95 }, SIW = clock([[15, 0.5, 5], [25, 0.125, 6], [87, 1, 4]]);
  const SIS = t => t < 14 ? SIL * (0.15 + 0.85 * t / 14) : t < 26 ? SIL + 0.02 * (t - 14) : SIL + 0.24 + (SIP.len - SIL - 0.24) * (k => k < 0.2 ? k * k / 0.34 : k > 0.85 ? 1 - (1 - k) * (1 - k) / 0.255 : (k - 0.1) / 0.85)(clamp((t - 26) / 44, 0, 1));
  const SIF = [{ at: [-1.1, 0, 0.45], kind: 'zombie', seed: 2 }, { at: [2.3, 0, -0.75], kind: 'zombie', seed: 5, swings: [30] }, { at: [5.0, 0, -1.45], kind: 'zombie', seed: 8, armour: { helmet: true, chest: true } }, { at: [7.7, 0, 0.35], kind: 'skeleton', seed: 11 }];
  scene({
    id: 'slowinside', name: 'Slow Light, from inside', kind: 'What the runner sees', length: 126, night: false,
    cam: { target: [0, 1.4, 0], yaw: 0, pitch: 0.1, dist: 8 },
    stage(c) { for (const [x, z, h] of [[-9, -5, 3.6], [-3, 5.6, 3.2], [2, -6.2, 4], [8, 5.4, 3.4], [13, -4.2, 3.8], [15, 4.6, 3.2], [-13, 5, 3.6], [19, -1, 4]]) tree(c, x, z, h, 0.95); },
    about: 'The runner\'s own eyes. An arrow is already on its way when they hold their light back. The colour runs out of everything into red, the rain stops in the air, and the arrow hangs there with the light pressed flat in front of it. They lean round it, walk their road between the four of them, and turn to look. Then they let go. The colours come back from the far side of the field, and their light comes with them, straight at them, through everyone.',
    beats: [[0, 'Four of them, and an arrow on its way'], [14, 'Hold: everything goes red'], [26, 'The arrow hangs. Lean round it'], [40, 'Between them'], [56, 'Past the archer'], [68, 'And turn to look'], [86, 'Let go: the colours come back from the far edge in'], [95, 'And here comes your light']],
    build: ['The grade is the runner\'s own post chain, by distance to the road; foes and shots stay in it, hands and held item don\'t', 'Sound drops an octave with it (SlowedSounds already bends every sound by the field\'s rate); only the runner\'s own steps and breath stay at pitch', 'The Speed view slider sets the bend here too; the red stays, because it says who is slow'],
    slow(t) { return t < 15 || t > 96 ? null : redPlace(along(SIP, Math.max(0, SIL - 9), SIS(t), 9), 13, smooth(15, 25, t), smooth(SIT.let, 96, t), 0.86); },
    view(t) {
      const s = SIS(t), run = t < 14 ? 1 : t < 26 ? 0 : smooth(26, 34, t) * (1 - smooth(62, 70, t)), bob = 0.045 * Math.sin(s * 1.9) * (0.25 + run), p = SIP.at(s), d = SIP.dir(Math.min(SIP.len, s + 1.2)), yaw = Math.atan2(d[2], d[0]) * 0.8;
      const turn = smooth(66, 79, t), y = mixN(yaw, Math.PI - 0.12, turn), dirv = [Math.cos(y), -0.06 - 0.05 * turn, Math.sin(y)], eye = add(p, [0, 1.62 + bob, 0]);
      const kick = [0, 1, 2].reduce((m, i) => Math.max(m, fade(t - this.home(i), 6, 0.5, 5)), 0);
      return { eye: add(eye, mul(dirv, -0.12 * kick)), target: add(eye, mul(dirv, 10)), beta: 0.3 * (t < 14 ? 1 : 0.35 * run), shift: 0.35 * (t < 14 ? 1 - smooth(12.5, 14, t) : 0), dir: d, fov: 1.18 };
    },
    go(e) { return e <= 0 ? 0 : 2.1 * (e - 1.2 * (1 - Math.exp(-e / 1.2))); },
    from(i) { return SIL - 1.6 - 2.3 * i; },
    when(i, s) { let e = 0; while (this.go(e) < s - this.from(i) && e < 90) e += 0.05; return SIT.arr + e; },
    home(i) { return this.when(i, SIP.len); },
    draw(c, t) {
      const S = this.slow(t), w = SIW(t), s = SIS(t), eye = c.camera(), P = SIP;
      rain(c, t, SIW, S, { at: [eye[0] + mixN(4, -4, smooth(66, 79, t)), 0, 0], r: 12, n: 260 });
      SIF.forEach((f, i) => {
        const near = P.near(f.at, SIL + 1), hits = [0, 1, 2].map(j => this.when(j, near)).sort((a, b) => a - b), face = Math.PI + 0.12 * (i - 1.5), at = f.kind === 'zombie' ? add(f.at, mul(fwd(face), 0.035 * Math.min(w, 34))) : f.at;
        foe(c, at, face, w, { kind: f.kind, seed: f.seed, walk: f.kind === 'zombie', swings: f.swings, armour: f.armour, hits: hits.map((x, j) => [SIW(x), j === 2 ? 1.8 : 0.1, j === 2]), dir: norm([0.5, 0, f.at[2] > 0 ? 1 : -1]), lift: 0.8, pose: f.kind === 'skeleton' ? { raiseR: 1.3, raiseL: 1.5 } : null });
        hits.forEach((x, j) => land(c, chest(at), [1, 0, f.at[2] > 0 ? 0.5 : -0.5], x, t, j === 2 ? 0.75 : 0.45, 700 + i * 9 + j));
      });
      const a0 = [7.0, 1.5, 0.2], aim = norm(sub([-6, 1.52, 0.02], a0)), fly = (w - 5) * 0.5, q = add(a0, mul(aim, fly));
      if (fly > 0 && fly < 17) slowShot(c, q, aim, S ? redAt(S, q) : 0.15);
      // looking back: the road, the images standing on it, and then all of it on its way
      if (t > 64) {
        const show = smooth(64, 72, t), rear = t < SIT.arr ? this.from(2) - 1 : this.from(2) + this.go(t - SIT.arr), b = P.len - 2.2;
        if (rear < b) road(c, P, rear, b, t, { len: 26, a: 0.7 * show });
        for (let i = 0; i < 3; i++) {
          const x = this.from(i), y = x + this.go(t - SIT.arr); if (y > P.len - 0.9) continue;
          if (t < SIT.arr) { late(c, 'hero', P.at(x), P.yaw(x), stride(x * 2.2, 0.95), -0.45 - 0.14 * i, 0.9 * show); continue; }
          road(c, P, Math.max(x, y - 3), Math.min(b, y), t, { coming: 0.5 * smooth(0, 3, y - x) * smooth(P.len - 1.5, P.len - 5, y) }); late(c, 'hero', P.at(y), P.yaw(y), stride(y, 0.95, P.turn(y)), mixN(-0.5, 0.85, smooth(0, 6, y - x)), 0.95 * smooth(P.len - 1.2, P.len - 3.4, y));
        }
        if (c.glow()) for (let i = 0; i < 3; i++) { const e = t - this.home(i); if (e > -1 && e < 8) c.glowAt(add(eye, [-2, -0.15, 0]), 2.6, e < 0.6 ? TEAL : HOT, 0.2 * fade(e + 1, 9, 1, 7)); }
      }
    },
  });

  // what the moves do in it: an arrow swung round and sent home, and a friend run out from under a blast
  const MVA = [-0.6, 0, 0], MVP = (() => { const r = 0.85, a0 = Math.PI * 0.62, a1 = a0 - TAU * 0.86; const c0 = circle(MVA, r, a0, a1), d = norm(sub(c0[1], c0[0])), e = c0[c0.length - 1], x = norm(sub(e, c0[c0.length - 2])); return mkPath([...straight(add(c0[0], mul(d, -4.2)), c0[0]), ...c0, ...straight(add(e, mul(x, 0.2)), add(e, mul(x, 2.6))), add(e, mul(x, 2.6))], true); })();
  const MVW = clock([[13, 0.125, 5], [58, 1, 4]]), MVS = t => MVP.len * (k => k < 0.2 ? k * k / 0.4 : (k - 0.1) / 0.9)(clamp((t - 20) / 30, 0, 1));
  const BLW = clock([[14, 0.125, 5], [73, 1, 4]]), BLC = [1.6, 0, -0.2], BLIN = mkPath([[-6.6, 0, 1.6], [-4, 0, 1.75], [-1.6, 0, 1.2], [-0.35, 0, 0.55]]), BLOUT = mkPath([[-0.35, 0, 0.55], [-0.9, 0, 1.35], [-2.6, 0, 1.6], [-4.4, 0, 0.9], [-6.0, 0, 0.2]]);
  /** A creeper, k 0 to 1 how far it has swollen. */
  function creeper(c, p, yaw, k) {
    if (!c.solid()) return;
    const s = 1 + 0.22 * k, G = mixc(rgb(0x5aa84a), [1, 1, 1], 0.45 * k), R = K.rotY(-yaw), b = (o, h, col) => c.boxM(add(p, mv(R, mul(o, s))), mul(h, s), R, col, 1);
    for (const x of [1, -1]) for (const z of [1, -1]) b([x * 0.2, 0.17, z * 0.12], [0.12, 0.17, 0.12], mul(G, 0.8));
    b([0, 0.68, 0], [0.12, 0.36, 0.24], G); b([0, 1.28, 0], [0.24, 0.24, 0.24], mul(G, 1.06));
    for (const z of [1, -1]) b([0.245, 1.34, z * 0.11], [0.01, 0.055, 0.055], [0.04, 0.05, 0.04]);
    b([0.245, 1.16, 0], [0.01, 0.09, 0.05], [0.04, 0.05, 0.04]);
  }
  /** A blast of radius r, red where light runs slow (k) and fire's own colours where it doesn't. */
  function fireball(c, at, r, k, a) {
    if (r <= 0.02 || a <= 0.01) return;
    const n = 34, m = 18, W3 = (i, j) => 0.6 * vn(77 + Math.floor(j / 3), (i % n) * 0.36 + 0.4 * r) + 0.4 * vn(97 + Math.floor(j / 2), (i % n) * 0.8);
    const lump = (i, j) => mixN(W3(i, j), W3(i, j + 3), (j % 3) / 3), P = (i, j) => { const u = i / n * TAU, e = (j / m - 0.5) * Math.PI, q = r * (0.8 + 0.34 * lump(i, j) * Math.cos(e) + 0.1 * (1 - Math.cos(e))); return add(at, [Math.cos(u) * Math.cos(e) * q, Math.max(-at[1] + 0.02, Math.sin(e) * q), Math.sin(u) * Math.cos(e) * q]); };
    if (c.soft()) {
      const col = (i, j) => { const h = lump(i, j) * lump(i, j) * 1.9; return mixc(mixc([0.42, 0.13, 0.05], h > 0.5 ? [1, 0.8, 0.38] : [0.98, 0.45, 0.1], clamp(h * 1.6, 0, 1)), mixc(EMBER, [0.92, 0.16, 0.09], clamp(h, 0, 1)), k); };
      for (let i = 0; i < n; i++) for (let j = 0; j < m; j++) vq(c, [P(i, j), P(i + 1, j), P(i + 1, j + 1), P(i, j + 1)], [col(i, j), col(i + 1, j), col(i + 1, j + 1), col(i, j + 1)], [0.62 * a, 0.62 * a, 0.62 * a, 0.62 * a]);
    }
    if (c.glow()) { c.glowAt(at, r * 1.25, mixc([1, 0.62, 0.25], RED, k), 0.55 * a); c.glowAt(at, r * 0.6, mixc([1, 0.9, 0.6], [1, 0.42, 0.3], k), 0.6 * a); }
  }
  scene({
    id: 'slowmoves', name: 'What your moves do in it', kind: 'Slow Light with Orbit, and with There and Back', length: 104, night: false,
    cam: { target: [0.9, 1.0, 0], yaw: -Math.PI / 2 + 0.1, pitch: 0.5, dist: 6.9 },
    camFor(o) { return o.v === 'blast' ? { target: [-1.4, 1.2, 0.2], yaw: -Math.PI / 2 + 0.12, pitch: 0.24, dist: 9.4 } : this.cam; },
    options: [{ key: 'v', label: 'Show', start: 0, values: [['arrow', 'Turn an arrow'], ['blast', 'Outrun a blast']] }],
    about: 'Your other moves don\'t stop working in Slow Light; they get stranger. Orbit an arrow that\'s hanging there, one palm on it, and it leaves the way it came when time picks up, faster than it was shot. Tow hung shots or lit TNT in your Wake. Leave a Bow Shock standing on either side of a crowd: neither moves until time does. And a blast is only a slow red ball that hasn\'t reached your friend yet. Friends keep their own time, so take their hand and run.',
    beats: [[0, 'An arrow, just loosed'], [13, 'Hold: it hangs'], [26, 'Round it, one palm on the shaft'], [44, 'It has turned with you'], [58, 'Let go'], [62, 'And it goes home']],
    beatsBy: { blast: [[0, 'A creeper, about to go'], [12, 'It goes'], [14, 'Hold: the blast is a slow red ball'], [22, 'In past it'], [38, 'Take their hand. Friends keep their own time'], [58, 'And clear'], [73, 'Let go'], [75, 'It goes off where they were']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['A turned shot is Shots.turned along the runner\'s arc, owned by them; let it go at half as fast again', 'Blasts already spread at the field\'s pace (TimeBlasts), so the front reaches nobody who is faster than it', 'A friend led by the hand is There and Back\'s carry; nothing new'],
    slow(t, opt) {
      if (opt.v === 'blast') return t < 14 || t > 82 ? null : redPlace([[2.2, 0, 0], [0.2, 0, 0.2]].concat(along(BLIN, BLIN.len, 0, 4), [BLOUT.at(BLOUT.len)]), 6.2, smooth(14, 21, t), smooth(73, 81, t), 0.72);
      return t < 13 || t > 67 ? null : redPlace([[3, 0, 0], [1.4, 0, 0], [0, 0, 0], [-1.6, 0, 0.6], MVP.at(MVP.len)], 6.2, smooth(13, 20, t), smooth(58, 66, t), 0.72);
    },
    draw(c, t) {
      const S = this.slow(t, this.opt), k = S ? 1 : 0;
      if (this.opt.v === 'blast') {
        const w = BLW(t), F0 = [0.2, 0, 0.25], e = w - 12, R = e <= 0 ? 0 : 0.35 * smooth(0, 1, e) + 0.17 * Math.min(e, 9.4) + 2.4 * easeOut((e - 9.4) / 6), a = 1 - smooth(13, 23, e), at = add(BLC, [0, 0.75, 0]);
        rain(c, t, BLW, S, { at: [-1.4, 0, 0], r: 10 });
        if (e <= 0) creeper(c, BLC, Math.PI - 0.1, smooth(0, 12, w));
        fireball(c, at, R, S ? redAt(S, at) : 0, a);
        for (let i = 0; i < 26; i++) if (e > 0 && c.solid()) { const u = hash(21, i) * TAU, sp = 0.18 + 0.3 * hash(22, i), y = 0.1 + (0.2 + 0.26 * hash(23, i)) * e - 0.016 * e * e, q = Math.min(e, 26); if (y > 0) c.box(add(BLC, [Math.cos(u) * sp * q, y, Math.sin(u) * sp * q]), 0.11 - 0.05 * hash(24, i), 0.1, 0.1, i + e * 0.07, e * 0.09, 0, i % 3 ? DIRT : STONE, 1); }
        if (e > 0) dring(c, add(BLC, [0, 0.05, 0]), R * 1.1 + 0.1, 0.5, [-1, 0, 0], 0.4 * a);
        // the friend, who would have been in it, and the runner
        const tin = clamp((t - 21) / 15, 0, 1), sin = BLIN.len * (0.5 * tin + 0.5 * tin * tin * (3 - 2 * tin)), out = clamp((t - 42) / 17, 0, 1), so = BLOUT.len * (out < 0.25 ? out * out / 0.5 : (out - 0.125) / 0.875), going = out > 0, done = t >= 59;
        const fright = { raiseR: 1.3 * smooth(4, 10, t) * (1 - smooth(34, 40, t)), raiseL: 1.6 * smooth(4, 10, t) * (1 - smooth(34, 40, t)), lean: -0.2 * smooth(4, 10, t) * (1 - smooth(34, 40, t)), legL: 0.2 };
        if (!going) {
          const p = BLIN.at(sin), run = t > 21 && tin < 1, ps = run ? stride(sin, 0.95, BLIN.turn(sin)) : t < 21 ? mixPose(STAND, SET, smooth(15, 21, t)) : mixPose(stride(sin, 0.3), Object.assign({}, STAND, { raiseR: 1.3, spreadR: 0.5, lean: 0.25 }), smooth(36, 39, t));
          if (sin > 0.3) road(c, BLIN, 0, sin, t, { len: 9, a: 0.85 });
          clear(c, p, tin >= 1 ? yawTo(p, F0) : BLIN.yaw(sin), BLIN.dir(sin), ps, run ? 1 : 0);
          K.figure(K.own(c), 'ally', F0, mixN(0.1, Math.PI * 0.86, smooth(35, 41, t)), Object.assign({}, fright, { raiseR: Math.max(fright.raiseR, 1.1 * smooth(37, 41, t)) }));
        } else {
          road(c, BLIN, mixN(0, BLIN.len, smooth(42, 60, t)), BLIN.len, t, { len: 9, a: 0.7 * (1 - smooth(76, 90, t)) }); if (so > 0.2) road(c, BLOUT, 0, so, t, { len: 9, a: 0.85 * (1 - smooth(78, 92, t)) });
          const p = BLOUT.at(so), d = BLOUT.dir(so), q = done ? add(p, [0.95, 0, 0.55]) : BLOUT.at(Math.max(0, so - 0.95)), y = done ? 0.15 : BLOUT.yaw(so), st2 = stride(so, 0.9, BLOUT.turn(so));
          clear(c, p, mixN(BLOUT.yaw(so) > 0 ? BLOUT.yaw(so) : BLOUT.yaw(so) + TAU, TAU + 0.1, done ? smooth(59, 65, t) : 0), d, done ? mixPose(st2, STAND, smooth(59, 61, t)) : Object.assign({}, st2, { raiseL: -1.2, spreadL: 0.3 }), done ? 0 : 1);
          clear(c, q, done ? mixN(BLOUT.yaw(so) > 0 ? BLOUT.yaw(so) : BLOUT.yaw(so) + TAU, TAU + 0.1, smooth(59, 66, t)) : BLOUT.yaw(Math.max(0.3, so - 0.95)), d, done ? mixPose(st2, Object.assign({}, STAND, { raiseL: 0.9 * fade(t - 74, 18, 3, 6), lean: 0.05 }), smooth(59, 62, t)) : Object.assign({}, stride(so - 1.4, 0.8), { raiseR: 1.35, spreadR: 0.1 }), done ? 0 : 0.7, 'ally');
        }
        return;
      }
      const w = MVW(t), s = MVS(t), P = MVP, D = [4.4, 0, 0], start = [3.6, 1.36, 0], sIn = P.near(add(MVA, [Math.cos(Math.PI * 0.62) * 0.85, 0, Math.sin(Math.PI * 0.62) * 0.85])), lap = clamp((s - sIn) / (TAU * 0.86 * 0.85), 0, 1), turn = Math.PI * smooth(0.12, 0.85, lap), free = 61;
      rain(c, t, MVW, S, { at: [0.6, 0, 0], r: 9 });
      // the arrow: out, hung, swung round with the runner's palm on it, and home
      const X = add(MVA, [0.2, 1.3, 0]), fly = clamp((w - 4) / (MVW(24) - 4), 0, 1);
      let p, d;
      if (t < 24) { p = lerp(start, X, fly); d = [-1, -0.02, 0]; } else if (t < free) { const a = Math.PI - turn; d = [Math.cos(a), 0.02 * lap, Math.sin(a)]; p = add(X, [0.35 * Math.sin(turn / 2) - 0.0, 0, 0]); } else { const u = (t - free) / 5; d = [1, 0.02, 0]; p = lerp(add(X, [0.35, 0, 0]), add(D, [-0.2, 1.32, 0]), Math.min(1, u)); }
      const hit = free + 5;
      if (w > 4) slowShot(c, p, d, t < free ? (S ? redAt(S, p) : 0.2) : 1 - smooth(hit, hit + 4, t));
      if (t >= free - 1 && t < hit + 1 && !c.solid()) { c.ribbonW([X, lerp(X, p, 0.7), p], [0.05, 0.22, 0.1], c.soft() ? TEAL_D : TEAL, [0, 0.7, 0.9]); }
      const off = { hits: [[MVW(hit), 1.6, true]], dir: [1, 0, 0.15], lift: 0.6, kind: 'skeleton', seed: 3, pose: { raiseR: 1.3 - 0.5 * smooth(4, 8, w), raiseL: 1.5 } };
      foe(c, D, Math.PI, w, off); land(c, add(D, [0, 1.25, 0]), [1, 0, 0], hit, t, 1.15, 31);
      for (const [x, z, sd, sc] of [[2.3, -2.3, 8, 3.5]]) foe(c, add([x, 0, z], mul(fwd(sc), 0.03 * w)), sc, w, { walk: true, seed: sd });
      // the runner
      if (s > 0.2) road(c, P, Math.max(0, s - 7), s, t, { len: 8, a: 0.42 * (1 - smooth(66, 80, t)) });
      const q = P.at(s), yaw = P.yaw(s), moving = t >= 20 && t < 50, arm = fade(lap, 1.01, 0.08, 0.1) * (lap > 0 && lap < 1 ? 1 : 0);
      let ps = t < 13 ? STAND : t < 20 ? mixPose(KEEP, SET, smooth(16, 20, t)) : moving ? stride(s, 0.9, P.turn(s)) : mixPose(stride(s, 0.9), t < 58 ? KEEP : STAND, smooth(50, 52, t));
      if (arm > 0) ps = Object.assign({}, ps, { raiseR: mixN(ps.raiseR, 1.35, arm), spreadR: mixN(ps.spreadR, 0.95, arm), roll: mixN(ps.roll || 0, -0.4, arm) });
      const face = t >= 50 ? mixN(wrap(yaw), 0.05, smooth(50, 58, t)) : t < 20 ? mixN(0.05, wrap(yaw), smooth(14, 20, t)) : yaw;
      clear(c, q, face, P.dir(s), ps, moving ? 1 : 0);
      if (arm > 0) flash(c, p, 0.45, HOT, 0.3 * arm);
      dring(c, [MVA[0], 0.05, MVA[2]], 0.85, 0.16, [1, 0, 0], 0.7 * fade(t - 16, 14, 3, 6));
    },
  });

  // ---------------------------------------------------------------- Wake
  const DRAGP = mkPath([[-9, 0, -1.4], [-5, 0, -1.4], [-1, 0, -1.35], [2.4, 0, -1.2], [4.3, 0, -0.5], [4.7, 0, 0.8], [3.7, 0, 1.9], [1.6, 0, 2.2], [-1.6, 0, 2.1]]);
  const DRAG = makeRun({ path: DRAGP, t0: 6, t1: 30, n: 5, gap: 2.4, arr: 44, v: 1.7, r: 0.2, bow: 0.9 });
  const OPENP = mkPath([[-6.6, 0, -2.3], [-3.8, 0, -2.2], [-1.7, 0, -1.2], [-0.9, 0, 0.6], [0.8, 0, 1.8], [3.4, 0, 1.75], [4.9, 0, 1.3]]);
  const OPENR = makeRun({ path: OPENP, t0: 3, t1: 18, n: 5, gap: 2.9, arr: 400, r: 0.2 });
  const RINGP = mkPath([...circle([0, 0, 0], 1.9, Math.PI, Math.PI - TAU * 1.75), [1.6, 0, 0.2]], true);
  scene({
    id: 'wake', name: 'Wake', kind: 'Core move, Level 6', length: 88, night: false,
    cam: { target: [0.7, 0.9, 0.2], yaw: -Math.PI / 2 + 0.2, pitch: 0.34, dist: 10.4 },
    camFor(o) { return o.v === 'ring' ? { target: [1.7, 1.0, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.32, dist: 7.8 } : o.v === 'open' ? { target: [-0.2, 0.9, 0], yaw: -Math.PI / 2 + 0.12, pitch: 0.36, dist: 10.8 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['drag', 'Tap: drag them'], ['open', 'Hold: an open road'], ['ring', 'Sneaking: round you']] }],
    stage(c, opt) { if (opt.v === 'open' && c.solid()) { for (const [x, y, z] of [[1.4, 0, -0.5], [2.4, 0, -0.5], [1.4, 1, -0.5], [2.4, 1, -1.5], [1.4, 0, -1.5], [2.4, 0, -1.5], [1.4, 1, -1.5], [3.4, 0, -1.5]]) c.box([x, y + 0.5, z], 0.5, 0.5, 0.5, 0, 0, 0, mul(STONE, 0.85 + 0.3 * hash(x * 3, z * 7 + y)), 1); } },
    about: 'What goes behind you comes with you. Foes beside your road are pulled into it and strung along at your heels; turn hard, and they keep going, off the outside of the bend. Held, the road stays open behind you: a friend who steps on is run along it at your speed, and an arrow shot into it goes round the corner with it. Sneaking, the road curls round you, and shots go round and out again the way they came.',
    beats: [[0, 'Three foes beside the way'], [6, 'Past them'], [11, 'Pulled in behind you, one after another'], [21, 'A hard turn'], [23, 'They don\'t make it'], [30, 'Stopped'], [44, 'Your light follows, empty-handed']],
    beatsBy: {
      open: [[0, 'Round the rocks'], [18, 'The road stays open'], [24, 'An arrow shot into it'], [30, 'Goes round the corner'], [38, 'And out of the end at your speed'], [44, 'A friend steps on'], [58, 'And steps off beside you']],
      ring: [[0, 'An archer'], [6, 'The road curls round you'], [22, 'An arrow comes in'], [30, 'Round it goes'], [40, 'And back the way it came']],
    },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['What rides the road moves along its points at a set pace; let go, it keeps that speed along the road\'s direction there', 'Give a dragged foe back its collision on the bend, so a wall there hurts', 'Friends step on by walking in and can step off by sneaking; the road never picks up someone standing still beside a drop'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'drag') {
        const R = DRAG, F = [[4.3, -2.3, 1.7], [6.6, -0.5, 2.9], [8.9, -2.3, 4.1]], sb = 14.4;
        footRings(c, R, t); R.draw(c, t); rush(c, R.end, [-1, 0, 0], 32, t);
        F.forEach(([s0, z, lag], i) => {
          let tp = R.t0; while (R.S(tp) < s0 + lag * 0.4 && tp < R.t1) tp += 0.1;
          const stand = [DRAGP.at(s0)[0], 0, z];
          if (t < tp) { foe(c, stand, Math.PI, t, { seed: i, walk: true }); return; }
          const s = Math.min(sb, R.S(t) - lag); let tb = tp; while (R.S(tb) - lag < sb && tb < 80) tb += 0.1;
          if (t < tb) {
            const k = smooth(tp, tp + 3, t), p = lerp(stand, add(DRAGP.at(Math.max(s0, s)), [0, 0.45, 0]), k), y = DRAGP.yaw(s);
            K.figure(c, 'zombie', p, y + Math.PI, { raiseR: 2.5, raiseL: 2.3, spreadR: 0.4, spreadL: 0.3, tumble: -1.0 * k, legR: 0.5 + 0.2 * Math.sin(t), legL: 0.2 - 0.2 * Math.sin(t) }); return;
          }
          const d = norm([[0.55, 0, 1], [1, 0, 0.35], [0.95, 0, -0.55]][i]), p0 = add(DRAGP.at(sb), [0, 0.45, 0]), T = 15, k = clamp((t - tb) / T, 0, 1), D = [2.6, 3.0, 2.9][i], p = add(p0, add(mul(d, D * k), [0, 1.5 * Math.sin(Math.PI * k) - 0.45 * k, 0])), y = Math.atan2(d[2], d[0]);
          K.figure(c, 'zombie', p, y + Math.PI, { raiseR: 2.4, raiseL: 2.2, tumble: -1.0 - (Math.PI * 1.5 - 1.0 + Math.PI) * k + Math.PI, legR: 0.4 * (1 - k), legL: -0.3 * (1 - k), hurt: fade(t - tb - T, 8, 0.5, 6) });
          if (t > tb && k < 1 && !c.solid()) { const q = mkPath([p0, lerp(p0, p, 0.5), p]); if (q.len > 0.4) c.ribbonW([chest(p0, 0.4), chest(lerp(p0, p, 0.6), 0.4), chest(p, 0.4)], [0.05, 0.3, 0.1], c.soft() ? RED_D : RED, [0, 0.3 * (1 - k), 0.4 * (1 - k)]); }
          if (t > tb + T) { const e = t - tb - T; if (c.glow() && e < 12) dring(c, [p[0], 0.05, p[2]], 0.3 + 0.12 * e, 0.12, d, 0.6 * (1 - e / 12)); K.chips(c, [p[0], 0.1, p[2]], UP, tb + T, t, DIRT, 8, i); }
        });
        return;
      }
      if (v === 'open') {
        const R = OPENR, endD = OPENP.dir(OPENP.len);
        // the road stays: drawn whole, with light running along it to show which way it carries
        if (t < 18) { footRings(c, R, t); R.draw(c, t); }
        else {
          const a = 1 - smooth(76, 88, t); road(c, OPENP, 0, OPENP.len, t, { len: OPENP.len * 1.3, cold: 0.22, a });
          for (let i = 0; i < 4; i++) { const s = ((t - 18) * 0.62 + i * OPENP.len / 4) % OPENP.len; road(c, OPENP, Math.max(0, s - 1.8), s, t, { coming: 0.4 * a, flat: false }); if (!c.solid()) dring(c, add(OPENP.at(s), [0, 0.06, 0]), 0.6, 0.14, OPENP.dir(s), 0.6 * a); }
          K.figure(c, 'hero', OPENP.at(OPENP.len), mixN(OPENP.yaw(OPENP.len), OPENP.yaw(OPENP.len) + Math.PI - 0.6, smooth(20, 26, t)), STAND); rush(c, OPENP.at(OPENP.len), endD, 20, t);
        }
        // an arrow goes in, round the corner and out of the end
        const vA = 1.25, a0 = 25, s = (t - a0) * vA, from = [-9.8, 1.45, -2.4], tr = 5;
        if (t >= a0 - tr && t < a0) K.arrow(c, add(lerp(from, add(OPENP.at(0), [0, 1.35, 0]), (t - a0 + tr) / tr), [-0.6, 0, 0]), [1, -0.02, -0.05]);
        const Z = add(OPENP.at(OPENP.len), mul(endD, 2.7)), tz = a0 + (OPENP.len + 2.3) / vA;
        if (t >= a0 && t < tz) { const q = Math.min(s, OPENP.len), p = s < OPENP.len ? OPENP.at(q) : add(OPENP.at(OPENP.len), mul(endD, s - OPENP.len)), d = s < OPENP.len ? OPENP.dir(q) : endD, side = 0.32 * smooth(OPENP.len - 2, OPENP.len, s); const at = add(p, [0, 1.35, side]); K.arrow(c, sub(at, mul(d, 0.6)), d); if (!c.solid()) c.ribbonW([sub(at, mul(d, 1.8)), sub(at, mul(d, 0.4)), add(at, mul(d, 0.5))], [0.02, 0.13, 0.04], TEAL, [0, 0.6, 0.5]); }
        foe(c, Z, Math.PI, t, { hits: [[tz, 1.5, true]], dir: endD, lift: 0.5, walk: t < tz }); land(c, add(chest(Z), [0, 0.1, 0.2]), endD, tz, t, 1.0, 3);
        // a friend steps on and is run along it
        const f0 = 46, fv = 1.15, fs = clamp((t - f0) * fv, 0, OPENP.len - 1.3), fT = f0 + (OPENP.len - 1.3) / fv, ps = [-7.4, 0, -3.9];
        if (t < f0) { const p = walkTo(ps, OPENP.at(0.2), 34, f0, t); K.figure(c, 'ally', p, yawTo(ps, OPENP.at(0.2)), { raiseR: 0.3 * Math.sin(t * 0.5), raiseL: -0.3 * Math.sin(t * 0.5), legR: t > 34 ? 0.5 * Math.sin(t * 0.5) : 0, legL: t > 34 ? -0.5 * Math.sin(t * 0.5) : 0 }); }
        else if (t < fT) { runner(c, OPENP.at(fs), OPENP.yaw(fs), OPENP.dir(fs), stride(fs, 0.8, OPENP.turn(fs)), 0.8, 'ally'); road(c, OPENP, Math.max(0, fs - 2.5), fs, t, { coming: 0.5, flat: false }); }
        else K.figure(c, 'ally', OPENP.at(OPENP.len - 1.3), OPENP.yaw(OPENP.len), mixPose(stride(3, 0.6), { raiseR: 0.1, raiseL: 0.1, spreadR: 0.1, spreadL: 0.1 }, smooth(fT, fT + 3, t)));
        return;
      }
      // the road curled round you
      const k = smooth(5, 16, t), a = 1 - smooth(66, 78, t), n = RINGP.len, sR = k * n, sp = t * 0.55, C = [0, 0, 0];
      const skel = [6.1, 0, -0.6], tIn = 26, inAt = 0.18, r = 1.9;
      if (t < 16) { const run = Math.min(n, sR); road(c, RINGP, Math.max(0, run - 9), run, t, { len: 10 }); if (t > 5) runner(c, RINGP.at(run), RINGP.yaw(run), RINGP.dir(run), stride(run, 0.9, RINGP.turn(run)), smooth(5, 8, t) * (1 - smooth(14, 16, t))); else K.figure(c, 'hero', RINGP.at(0), RINGP.yaw(0), mixPose(STAND, SET, smooth(0, 4, t))); }
      else {
        for (let j = 0; j < 3; j++) { const q = mkPath(circle(C, r, -j * TAU / 3 - sp, -j * TAU / 3 - sp - TAU * 0.36), true); road(c, q, 0, q.len, t, { len: q.len * 1.3, a: 0.95 * a }); }
        K.figure(c, 'hero', C, mixN(-0.4, 0.05, smooth(16, 22, t)), mixPose(STAND, { raiseR: 0.5, raiseL: 0.5, spreadR: 0.5, spreadL: 0.5 }, smooth(17, 22, t) * a));
      }
      K.figure(c, 'skeleton', skel, Math.PI, { raiseL: 1.5, hurt: fade(t - 56, 8, 0.5, 6), tumble: -1.4 * easeOut(clamp((t - 56) / 12, 0, 1)) });
      if (t >= 19 && t < tIn) { const p = lerp([5.4, 1.45, -0.6], [r * Math.cos(inAt), 1.3, r * Math.sin(inAt)], (t - 19) / (tIn - 19)); K.arrow(c, add(p, [0.9, 0, 0]), [-1, -0.02, 0.1]); }
      const turns = TAU * 1.08, tOut = tIn + turns * r / 0.62;
      if (t >= tIn && t < tOut) { const ang = inAt - (t - tIn) * 0.62 / r, p = [Math.cos(ang) * r, 1.3, Math.sin(ang) * r], d = [Math.sin(ang), 0, -Math.cos(ang)]; K.arrow(c, sub(p, mul(d, 0.5)), d); const q = mkPath(circle(C, r, ang + 1.1, ang), true); if (!c.solid()) { const pts = [0, 0.5, 1].map(x => add(q.at(q.len * x), [0, 1.3, 0])); c.ribbonW(pts, [0.02, 0.12, 0.08], TEAL, [0, 0.5, 0.7]); } }
      if (t >= tOut) { const q0 = [Math.cos(inAt - turns) * r, 1.3, Math.sin(inAt - turns) * r], q1 = chest(skel, 1.25), kk = (t - tOut) / (56 - tOut); if (kk < 1) { const d = norm(sub(q1, q0)), p = lerp(q0, q1, kk); K.arrow(c, sub(p, mul(d, 0.8)), d); if (!c.solid()) c.ribbonW([sub(p, mul(d, 2)), sub(p, mul(d, 0.4)), p], [0.02, 0.12, 0.05], TEAL, [0, 0.6, 0.4]); } }
      land(c, chest(skel, 1.25), [1, 0, 0], 56, t, 0.9, 8);
    },
  });

  // ---------------------------------------------------------------- Bow Shock
  const BOWR = makeRun({ path: mkPath([[-9.5, 0, 0], [-4, 0, 0], [-1.4, 0, 0]]), t0: 3, t1: 17, n: 3, gap: 2.4, arr: 46, r: 0.3, bow: 1.0 });
  const CARR = makeRun({ path: mkPath([[-9, 0, 0.2], [-3, 0, 0], [3, 0, 0], [6.4, 0, 0.1]]), t0: 4, t1: 34, n: 5, gap: 2.6, arr: 50, r: 0.22 });
  scene({
    id: 'bowshock', name: 'Bow Shock', kind: 'Core move, Level 10', length: 74, night: true,
    cam: { target: [0.8, 1.1, 0], yaw: -Math.PI / 2 + 0.38, pitch: 0.18, dist: 10.4 },
    camFor(o) { return o.v === 'stand' ? { target: [1.2, 1.1, 0], yaw: -Math.PI / 2 + 0.42, pitch: 0.18, dist: 9.0 } : this.cam; },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: let it go'], ['carry', 'Hold: carry it'], ['stand', 'Sneaking: leave it standing']] }],
    about: 'Run fast enough and light piles up ahead of you, sheet on sheet, pressed teal. Stop short and it goes on without you, spreading as it goes, taking foes off their feet and turning shots. Held, you carry it: arrows flatten on it and foes are shouldered aside. Sneaking, you leave it standing. A friend\'s arrow through it leaves at twice the speed; an arrow coming the other way slows to a walk, reddens and drops.',
    beats: [[0, 'Light piling up ahead'], [17, 'You stop. It doesn\'t'], [20, 'Spreading as it goes'], [24, 'Off their feet'], [34, 'It thins and is gone'], [46, 'Your light comes home']],
    beatsBy: {
      carry: [[0, 'Off'], [10, 'The bow builds'], [16, 'An arrow flattens on it and drops'], [22, 'A foe is shouldered aside'], [28, 'Another arrow'], [34, 'Stopped']],
      stand: [[0, 'The bow, left standing'], [10, 'A friend shoots through it'], [14, 'Twice as fast on the far side'], [26, 'An arrow the other way'], [30, 'Slows to a walk, reddens, and drops']],
    },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['Its width and reach come from how long you\'ve run straight, read off the road when it leaves', 'It is a front, not a wall: one sweep on the server that ends when the drawing thins out', 'Shots are found and turned with the shared Shots class, as Aurora\'s field does'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const R = BOWR, e = Math.max(0, t - 17), x = 1.05 + 0.95 * e - 0.011 * e * e, f = 1 - smooth(12, 22, e), at = add(R.end, [x, 0, 0]);
        footRings(c, R, t); R.draw(c, t); rush(c, R.end, [1, 0, 0], 19, t);
        if (t >= 17 && f > 0) { bow(c, at, [1, 0, 0], 1.0 + 0.13 * e, 1.05 * f, { h: 2.15 + 0.05 * e, sheets: [0, 0.13, 0.31, 0.58, 0.95].map(q => q * (1 + 0.06 * e)) }); for (let i = 0; i < 5; i++) { const q = e - i * 2.2; if (q > 0) dring(c, [R.end[0] + 1.05 + 0.95 * (e - q) + 0.35 * q, 0.05, 0], 0.4 + 0.42 * q, 0.12, [1, 0, 0], 0.6 * Math.max(0, 1 - q / 14) * f); } }
        [[4.2, -0.5], [6.0, 0.7], [7.6, -0.8]].forEach(([fx, fz], i) => { let te = 0; while (R.end[0] + 1.05 + 0.95 * te - 0.011 * te * te < fx - 0.3) te += 0.1; const th = 17 + te, d = norm([1, 0, fz * 0.45]); foe(c, [fx, 0, fz], Math.PI, t, { hits: [[th, 2.6, true]], dir: d, lift: 0.9, over: 15, seed: i, walk: t < th }); land(c, chest([fx, 0, fz]), d, th, t, 1.0, 5 + i); });
        const ta = 22.5; { const p = t < ta ? [10.5 - 0.72 * Math.max(0, t - 12), 1.5, 1.9] : add([10.5 - 0.72 * (ta - 12), 1.5, 1.9], [0.35 * (t - ta), 0.28 * (t - ta) - 0.012 * (t - ta) ** 2, 0.5 * (t - ta)]); if (t > 12 && p[1] > 0.05) K.arrow(c, p, t < ta ? [-1, 0, 0] : [0.35, 0.28 - 0.024 * (t - ta), 0.5]); }
        return;
      }
      if (v === 'carry') {
        const R = CARR, s = R.S(t), p = R.P.at(s), on1 = smooth(8, 14, t) * (1 - smooth(34, 38, t));
        footRings(c, R, t); R.draw(c, t); rush(c, R.end, [1, 0, 0], 36, t);
        bow(c, add(p, [1.1 + (t > 34 ? 0.5 * (t - 34) : 0), 0, 0]), [1, 0, 0], 1.35, 1.1 * on1, { h: 2.3 });
        for (const [th, z, y] of [[16, 0.3, 1.45], [28, -0.45, 1.15]]) {
          const hx = R.P.at(R.S(th))[0] + 1.2;
          if (t < th) { if (t > th - 9) K.arrow(c, [hx + 0.95 * (th - t) + 0.95, y, z], [-1, 0, 0]); }
          else { const e = t - th, q = [hx + 0.25 + 0.2 * Math.min(e, 6), Math.max(0.05, y - 0.02 * e * e), z + 0.05 * e]; if (e < 24) K.arrow(c, q, [-0.4, -0.15 * Math.min(e, 6), 0.6]); land(c, [hx, y, z], [1, 0, 0], th, t, 0.4, th); if (c.glow() && e < 10) c.ring([hx + 0.3 * e, y, z], [1, 0, 0], 0.15 + 0.09 * e, 0.08, 0, TAU, MINT, 0.9 * (1 - e / 10)); }
        }
        const Z = [1.4, 0, 0.15]; let th = 10; while (R.P.at(R.S(th))[0] + 1.3 < Z[0] && th < 34) th += 0.1;
        foe(c, Z, Math.PI, t, { hits: [[th, 2.0, true]], dir: norm([0.45, 0, 0.9]), lift: 0.6, walk: t < th }); land(c, chest(Z), [0.5, 0, 0.8], th, t, 0.8, 3);
        K.figure(c, 'skeleton', [11.5, 0, 0], Math.PI, { raiseL: 1.5 });
        return;
      }
      const X = 0.6, a = smooth(0, 6, t) * (1 - smooth(62, 72, t));
      bow(c, [X, 0, 0], [1, 0, 0], 1.75, 1.05 * a, { h: 2.6 });
      for (let i = 0; i < 3; i++) dring(c, [X - 0.5, 0.05, 0], 1.0 + 0.3 * i + 0.04 * Math.sin(t * 0.3 + i), 0.09, [1, 0, 0], 0.45 * a);
      K.figure(c, 'hero', [-1.5, 0, 0.9], 0, mixPose({ raiseR: 1.4, raiseL: 1.4, spreadR: 0.2, spreadL: 0.2, lean: 0.1, legR: 0.3, legL: -0.3 }, STAND, smooth(4, 10, t)));
      K.figure(c, 'ally', [-4.6, 0, -0.3], 0, { raiseR: 1.45, raiseL: 1.5, spreadR: -0.2, legR: -0.15, legL: 0.2 });
      const Z = [6.2, 0, -0.3], t1 = 10 + (X + 4.0) / 0.75, t2 = t1 + (Z[0] - X) / 1.7;
      if (t >= 10 && t < t2) { const x = t < t1 ? -4.0 + 0.75 * (t - 10) : X + 1.7 * (t - t1), at = [x, 1.4, -0.3]; K.arrow(c, sub(at, [0.8, 0, 0]), [1, 0, 0]); if (t > t1 && !c.solid()) for (const w of [[0.16, TEAL, 0.6], [0.07, HOT, 0.7]]) c.ribbonW([[Math.max(X, x - 3.2), 1.4, -0.3], [x - 0.5, 1.4, -0.3], [x + 0.2, 1.4, -0.3]], [0.02, w[0], 0.03], w[1], [0, w[2], w[2]]); }
      if (!c.solid()) { const e = t - t1; if (e > 0 && e < 9) dring(c, [X, 1.4, -0.3], 0.15 + 0.13 * e, 0.09, [0, 0, 0], 0.8 * (1 - e / 9), [1, 0, 0]); }
      foe(c, Z, Math.PI, t, { hits: [[t2, 2.4, true]], dir: [1, 0, -0.1], lift: 0.8, kind: 'skeleton', pose: { raiseR: 0.4, raiseL: 1.4 } }); land(c, chest(Z, 1.25), [1, 0, 0], t2, t, 1.1, 9);
      // one coming the other way: fast, then a walk, then it drops
      const b0 = 24, bx = 7.2, bz = 0.55, b1 = b0 + (bx - X - 0.35) / 1.0, e = t - b1;
      if (t >= b0) { const x = t < b1 ? bx - (t - b0) : X + 0.35 - 1.7 * (1 - Math.exp(-Math.max(0, e) * 0.09)), drop = smooth(16, 26, e), y = mixN(1.35, 0.06, drop * drop); K.arrow(c, [x + 0.5, y, bz], [-1, -0.5 * Math.sin(Math.PI * drop), 0]); if (!c.solid() && e > 0 && e < 24) { c.ribbonW([[x + 1.4, y, bz], [x + 0.4, y, bz], [x - 0.4, y, bz]], [0.02, 0.15, 0.04], RED, [0, 0.55 * (1 - e / 24), 0.3 * (1 - e / 24)]); if (e < 12) dring(c, [X + 0.35, 1.35, bz], 0.15 + 0.06 * e, 0.1, [0, 0, 0], 0.7 * (1 - e / 12), [1, 0, 0]); } }
      K.figure(c, 'skeleton', [7.9, 0, 0.75], Math.PI, { raiseL: 1.5 });
    },
  });

  // ---------------------------------------------------------------- Late (the dodge) and the passing style
  const LATE1 = [0, 0, 0], LATE2 = [-1.75, 0, -0.95], LATE3 = [3.7, 0, 0];
  const CNT = mkPath([[0, 0, 0], [1.5, 0, 0.02], [LATE3[0], 0, LATE3[2]]]);
  const STY = makeRun({ path: mkPath([...straight([-2.6, 0, 0.55], [1.7, 0, 0.55]), ...circle([1.7, 0, 0], 0.55, Math.PI / 2, -Math.PI / 2), ...straight([1.7, 0, -0.55], [-1.7, 0, -0.5]), ...circle([-1.7, 0, -0.2], 0.3, -Math.PI / 2, -Math.PI * 1.35), ...straight([-1.75, 0, 0.12], [3.4, 0, 0.05]), [3.4, 0, 0.05]], true), t0: 8, t1: 36, n: 5, gap: 2.2, arr: 40, v: 1.5, r: 0.12, stride: s => stride(s, 0.6, 0),
    pose: (t, s, p) => {
      const a = fade(t - 12.8, 5, 1.2, 2), b = fade(t - 22, 5, 1.2, 2), d = fade(t - 30, 5, 1.2, 2), q = Object.assign({}, p, { roll: p.roll * 0.35, tumble: p.tumble * 0.6 });
      return Object.assign(q, { raiseL: mixN(q.raiseL, 1.45, a), spreadL: mixN(q.spreadL, 0.55, a), raiseR: mixN(mixN(q.raiseR, 1.7, b), 0.5, d), spreadR: mixN(q.spreadR, 0.9, b), lean: q.lean + 0.25 * d, roll: q.roll + 0.35 * d });
    } });
  scene({
    id: 'dodge', name: 'Late, and the three passes', kind: 'Movement: the dodge, its counter, and the style', length: 72, night: false,
    cam: { target: [1.2, 1.05, -0.3], yaw: -Math.PI / 2 + 0.24, pitch: 0.16, dist: 6.8 },
    camFor(o) { return o.v === 'style' ? { target: [0.4, 1.0, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.26, dist: 7.2 } : this.cam; },
    options: [{ key: 'v', label: 'Show', start: 0, values: [['dodge', 'The dodge and counter'], ['style', 'Three passes']] }],
    about: 'The dodge: you were already a step away, and the blow lands on your light. The fist goes through it. Then the image turns teal and comes home, straight through whoever hit it, to where you\'re standing. The style: every strike goes past. A palm to the ribs on the way by, an elbow on the way back, a shoulder straight through, and dead still. The third pass stops you, so the first two images arrive right behind it.',
    beats: [[0, 'A fist comes down'], [9, 'You\'re already elsewhere'], [13, 'It goes through your light'], [20, 'The image turns teal'], [24, 'And comes home, through them'], [34, 'Down']],
    beatsBy: { style: [[0, 'Set'], [8, 'One: a palm to the ribs, going by'], [18, 'Two: an elbow, on the way back'], [27, 'Three: a shoulder, straight through'], [36, 'Dead still'], [40, 'And the light of the first two arrives']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['The dodge and its evasion window are one timing the server and the drawing both read, as Step Aside\'s are', 'Passing style is one class on FightingStyles; each pass carries the body through on a swept path and leaves an image', 'The struck image wavers where the fist went through, so the miss reads'],
    draw(c, t) {
      if (this.opt.v === 'style') {
        const R = STY, Z = [0.1, 0, 0], T = [15.2, 24.5, 32.6], D = [[1, 0, -0.1], [-1, 0, 0.1], [1, 0, 0]], s = R.S(t);
        R.draw(c, t); rush(c, R.end, [1, 0, 0], 38, t);
        const H = R.times(R.P.near(Z, 9, R.L)), all = [[T[0], 0.06, false], [T[1], -0.06, false], [T[2], 0.1, false], ...H.map((x, i) => [x, i === H.length - 1 ? 1.5 : 0.08, i === H.length - 1])], spin = 0.9 * easeOut(clamp((t - T[0]) / 5, 0, 1)) + 1.4 * easeOut(clamp((t - T[1]) / 5, 0, 1)) - 0.8 * easeOut(clamp((t - T[2]) / 5, 0, 1));
        foe(c, Z, Math.PI + spin, t, { hits: all, dir: norm([0.8, 0, 0.8]), lift: 0.5 });
        T.forEach((x, i) => land(c, chest(Z, 1.1 + 0.15 * (i === 1)), D[i], x, t, 0.55, 5 + i)); H.forEach((x, i) => land(c, chest(Z), [1, 0, 0], x, t, i === H.length - 1 ? 1.1 : 0.75, 30 + i));
        return;
      }
      const away = smooth(8.5, 10.5, t), p = t < 14 ? lerp(LATE1, LATE2, away) : lerp(LATE2, LATE3, smooth(14, 21, t)), Z = [1.35, 0, 0], moving = Math.max(fade(t - 8.5, 2.5, 0.5, 1), fade(t - 14, 7, 1, 2)), imgT = 21, go = clamp((t - imgT) / 6, 0, 1), th = 24;
      const HP = mkPath([LATE1, [-1.0, 0, -0.35], LATE2]), HP2 = mkPath([LATE2, [-0.2, 0, -1.9], [1.9, 0, -1.7], [3.3, 0, -0.9], LATE3]);
      road(c, HP, 0, HP.len * away, t, { a: 0.8 * (1 - smooth(20, 26, t)) }); const k2 = smooth(14, 21, t); if (k2 > 0) road(c, HP2, 0, HP2.len * k2, t, { len: 7, a: 0.9 * (1 - smooth(24, 32, t)) });
      if (t >= 14 && t < 21) { const s = HP2.len * k2; runner(c, HP2.at(s), HP2.yaw(s), HP2.dir(s), stride(s, 0.9, HP2.turn(s)), moving); }
      else { const yaw = t < 14 ? 0.15 : mixN(HP2.yaw(HP2.len), Math.PI + 0.1, smooth(21, 25, t)); K.figure(c, 'hero', p, yaw, t < 8.5 ? mixPose(STAND, { raiseR: 0.7, raiseL: 0.7, lean: -0.08, legR: 0.25, legL: -0.25 }, smooth(2, 7, t)) : t < 14 ? { raiseR: -0.4, raiseL: 0.3, lean: 0.3, legR: -0.5, legL: 0.5, spreadR: 0.3 } : mixPose(stride(4, 0.9), STAND, smooth(21, 23, t))); }
      // the light they hit, left where you stood
      if (t > 9 && go < 1) {
        const s = CNT.len * go * go * (3 - 2 * go), wob = fade(t - 13, 8, 1, 6), q = add(CNT.at(s), [0, 0, 0.07 * wob * Math.sin(t * 2.6)]), h = go > 0 || t > 18 ? mixN(-0.45, 1, smooth(18, 22, t)) : -0.45, pose = go > 0 ? stride(s * 2, 0.9) : { raiseR: 0.7, raiseL: 0.7, lean: -0.08 + 0.12 * wob, legR: 0.25, legL: -0.25 };
        if (go > 0) road(c, CNT, 0, s, t, { coming: 0.9 }); late(c, 'hero', q, 0, pose, h, smooth(9, 10.5, t));
        if (!c.solid() && wob > 0) { const hole = add(q, [0.2, 1.3, 0]); c.ring(hole, [1, 0, 0], 0.18 + 0.05 * (t - 13), 0.1, 0, TAU, c.soft() ? RED_D : RED, 0.8 * wob); }
      }
      home(c, 'hero', LATE3, Math.PI + 0.1, STAND, t - 27);
      foe(c, add(Z, [-0.45 * smooth(9, 13, t) , 0, 0]), Math.PI, t, { swings: [13], hits: [[th, 1.6, true]], dir: norm([0.6, 0, 1]), lift: 0.5 }); land(c, add(chest(Z), [-0.45, 0, 0]), [1, 0, 0], th, t, 1.15, 4);
    },
  });

  // ---------------------------------------------------------------- Orbit's evolutions
  const LONGP = (() => { const o = [0, 0, 0], a0 = Math.PI * 0.75, a1 = a0 - TAU * 4.1, pts = circle(o, 2.1, a0, a1, 0.95), e = pts[pts.length - 1], d = norm(sub(e, pts[pts.length - 2])); return mkPath([...straight([-6.2, 0, 3.4], pts[0]), ...pts, ...straight(add(e, mul(d, 0.2)), add(e, mul(d, 5))), add(e, mul(d, 5))], true); })();
  clearOn(LONGP, 5.2, 44, 0.45);
  const LONGR = makeRun({ path: LONGP, t0: 5, t1: 42, n: 9, gap: 2.1, arr: 52, v: 2.0, r: 0.25, pose: (t, s, p) => { const k = fade(s - 5, 36, 2, 2); return Object.assign({}, p, { roll: mixN(p.roll, -0.6, k), raiseR: mixN(p.raiseR, 0.9, k), spreadR: mixN(p.spreadR, 1.2, k) }); } });
  scene({
    id: 'evolutions', name: 'Long Orbit or Let Fly', kind: 'Orbit\'s evolution, Level 10', length: 88, night: true,
    cam: { target: [0.6, 1.1, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.42, dist: 9.8 },
    options: [{ key: 'v', label: 'Evolution', start: 0, values: [['long', 'Long Orbit'], ['fly', 'Let Fly']] }],
    about: 'You pick one, for good until a respec. Long Orbit: hold on as long as you like. Every lap is tighter and quicker and leaves another image, and the foe in the middle is wound up like a top until it can\'t stand. Let Fly: you keep your place, and it\'s the foe that goes round. Two turns on your heel, faster and faster, and it leaves your hands where you\'re looking, into its friends.',
    beats: [[0, 'In from the side'], [9, 'Round, and round again, closer each time'], [24, 'The foe in the middle is spun off its balance'], [38, 'Out'], [42, 'Stopped'], [52, 'The light runs every lap'], [70, 'And it goes down']],
    beatsBy: { fly: [[0, 'Hold of its arm'], [8, 'Round once'], [18, 'Round twice, off its feet'], [28, 'And let go'], [34, 'Into its friends'], [46, 'Everyone down']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['Long Orbit costs by the second while it is held (drain); the images it leaves still count against your Level\'s number', 'Let Fly: the foe rides a circle at arm\'s length and is let go along its tangent; a boss is never swung', 'Whoever a thrown foe hits is struck too, once'],
    draw(c, t) {
      if (this.opt.v === 'long') {
        const R = LONGR, sc = R.S(t), wind = smooth(9, 30, t), yaw = t < 9 ? Math.PI : -(0.02 * (Math.min(t, 40) - 9) ** 2) - 3 * (1 - Math.exp(-Math.max(0, t - 40) * 0.1)), ex = R.P.dir(R.L), lt = R.done - 4;
        footRings(c, R, t, { every: 2, a: 0.7 }); R.draw(c, t); rush(c, R.end, ex, 44, t);
        const T = R.times(38);
        foe(c, [0, 0, 0], yaw, t, { pose: { raiseR: mixN(1.4, 1.5, wind), raiseL: mixN(1.4, 1.5, wind), spreadR: 1.4 * wind, spreadL: 1.4 * wind, roll: 0.12 * wind * Math.sin(t * 0.45), headPitch: -0.2 * wind }, hits: T.map((x, i) => [x, i === T.length - 1 ? 1.0 : 0.01, i === T.length - 1]), dir: ex, lift: 0.4, turns: 1.45 });
        T.forEach((x, i) => land(c, chest([0, 0, 0]), fwd(i * 1.7), x, t, 0.7, 90 + i));
        return;
      }
      const H = [-2.2, 0, 0], rel = 28, spin = tt => { const x = clamp(tt, 4, rel) - 4; return -(0.011 * x * x + 0.1 * x); }, A0 = -spin(rel), ang = A0 + spin(t), yaw = ang, r = 1.75, aim = [1, 0, 0];
      const at = tt => { const q = A0 + spin(tt) + Math.PI / 2; return [H[0] + Math.cos(q) * r, 0.15 + 1.0 * smooth(6, 20, tt), H[2] + Math.sin(q) * r]; };
      const pose = mixPose(STAND, { raiseR: 1.5, raiseL: 1.5, spreadR: -0.15, spreadL: -0.15, lean: -0.3, legR: 0.25, legL: -0.3 }, smooth(1, 5, t) * (1 - smooth(rel + 2, rel + 9, t)));
      const face = t < rel ? A0 + spin(t) + Math.PI / 2 : mixN(Math.PI / 2, 0, smooth(rel, rel + 3, t));
      K.figure(c, 'hero', H, face, pose);
      if (t > 6) { const seg = []; for (let i = 0; i <= 26; i++) seg.push(add(at(Math.max(4, Math.min(t, rel) - 9 * (1 - i / 26))), [0, -0.5, 0])); const q = mkPath(seg, true); if (q.len > 0.6) road(c, q, 0, q.len, t, { a: 0.9 * (1 - smooth(rel, rel + 8, t)), flat: false }); }
      for (let i = 0; i < 3; i++) dring(c, [H[0], 0.05, H[2]], 0.7 + 0.45 * i, 0.12, fwd(face), 0.5 * smooth(8, 18, t) * (1 - smooth(rel, rel + 8, t)));
      const others = [[4.4, -0.55], [5.0, 0.55]], hitT = 34.5;
      if (t < rel) { const p = at(t), out = norm(sub(p, chest(H, p[1]))); K.figure(c, 'zombie', p, Math.atan2(out[2], out[0]) + Math.PI, { raiseR: 2.9, raiseL: 2.9, tumble: 1.45 * smooth(6, 18, t), legR: 0.15 * Math.sin(t), legL: -0.15 * Math.sin(t) }); }
      else { const p0 = at(rel), k = clamp((t - rel) / (hitT - rel), 0, 1), q = lerp(p0, [4.3, 0.9, 0], k), e = clamp((t - hitT) / 14, 0, 1); K.figure(c, 'zombie', t < hitT ? q : [4.3 + 1.6 * easeOut(e), mixN(0.9, 0.12, easeIn(e)) + 0.5 * Math.sin(Math.PI * e), 0.1], 0, { raiseR: 2.9, raiseL: 2.9, tumble: 1.5, hurt: fade(t - hitT, 8, 0.5, 6) }); if (t < hitT) { const pp = mkPath([add(p0, [0, -0.6, 0]), add(q, [0.01, -0.6, 0])]); if (pp.len > 0.4) road(c, pp, 0, pp.len, t, { flat: false }); bow(c, add([q[0], 0, 0], [1.4, 0, 0]), [1, 0, 0], 0.8, 0.8 * k, { h: 1.8 }); } }
      others.forEach(([x, z], i) => { foe(c, [x, 0, z], Math.PI, t, { hits: [[hitT + i, 2.2, true]], dir: norm([1, 0, z * 0.8]), lift: 0.8, seed: i, walk: t < 30 }); land(c, chest([x, 0, z]), [1, 0, z * 0.6], hitT + i, t, 1.0, 50 + i); });
      rush(c, H, aim, rel + 2, t);
    },
  });

  // ---------------------------------------------------------------- Long Exposure (Signature, Level 10)
  /** The world dimmed inside a shutter: a dark dome behind everything and a dark floor. */
  function dim(c, at, r, k) {
    if (!c.soft() || k <= 0.003) return;
    c.disc(add(at, [0, 0.02, 0]), UP, r * 1.6, DARK, 0.86 * k, 0.93 * k);
    const n = 40, rows = 10;
    for (let i = 0; i < n; i++) for (let j = 0; j < rows; j++) {
      const P = (a, e) => add(at, [Math.cos(a) * Math.cos(e) * r, Math.sin(e) * r - 0.5, Math.sin(a) * Math.cos(e) * r]), a0 = i / n * TAU, a1 = (i + 1) / n * TAU, e0 = j / rows * Math.PI / 2, e1 = (j + 1) / rows * Math.PI / 2, q = [P(a0, e0), P(a1, e0), P(a1, e1), P(a0, e1)];
      if (dot(sub(q[0], at), sub(c.camera(), at)) > 0.15 * len(sub(q[0], at)) * len(sub(c.camera(), at))) continue; // only the far side: never between the eye and the picture
      c.quad(q[0], q[1], q[2], q[3], DARK, 0.93 * k, 0.93 * k, 0.93 * k, 0.93 * k);
    }
  }
  const LE = [[-3.5, 0.9], [-1.75, -1.0], [0.1, 0.8], [1.85, -0.9], [3.3, 0.7]];
  const BLOWS = [
    { raiseR: 1.5, raiseL: -0.5, lean: 0.35, legR: 0.7, legL: -0.6, spreadR: -0.1 }, { raiseR: 2.3, raiseL: 0.4, lean: -0.15, legR: 0.2, legL: -0.4, spreadL: 0.5 }, { raiseR: 0.2, raiseL: 1.6, lean: 0.5, legR: -0.6, legL: 0.6, roll: 0.25 },
    { raiseR: -0.6, raiseL: -0.6, spreadR: 0.6, spreadL: 0.6, lean: -0.35, legR: 1.55, legL: -0.15 }, { raiseR: 1.2, raiseL: 1.4, lean: 0.4, legR: 0.6, legL: -0.8, spreadR: 0.4, spreadL: 0.4 }, { raiseR: 1.7, raiseL: 0.2, spreadR: 0.35, lean: 0.2, legR: 0.5, legL: -0.5, roll: -0.2 },
  ];
  scene({
    id: 'exposure', name: 'Long Exposure', kind: 'Signature, Level 10', length: 104, night: false,
    cam: { target: [0.9, 1.1, 0.2], yaw: -Math.PI / 2 + 0.14, pitch: 0.2, dist: 9.6 },
    about: 'A shutter opens and the world goes dark. For three seconds nobody can follow you, and what they see isn\'t a smear but a photograph: you, sharp and in your own colours, at every one of them at once, each of you caught in the middle of a different blow. None of it has landed. You walk out of the edge of the picture, straighten your sleeve, and stop with your back to it. The shutter closes.',
    beats: [[0, 'Five foes'], [8, 'The shutter opens'], [12, 'You, everywhere at once'], [34, 'One photograph'], [44, 'You walk out of the edge of it'], [66, 'Your back to it'], [70, 'The shutter closes'], [71, 'Every blow lands']],
    build: ['Each self is SelfFigure (the player\'s skin and gear on a body we pose), held perfectly still: this is the one time the images are sharp', 'Six at most on a crowd, or all of them round one boss, each in a different pose', 'Everything lands on one tick, at the shutter\'s close; foes inside are held for the three seconds, a boss is only slowed'],
    draw(c, t) {
      const C = [0.6, 0, 0], k = smooth(7, 12, t) * (1 - smooth(69.5, 71, t)), shut = 70.5, W0 = [4.6, 0, 1.9], W1 = [6.2, 0, 2.5];
      dim(c, C, 28, k);
      const click = Math.max(fade(t - 8, 5, 0.6, 4), 1.2 * fade(t - shut, 7, 0.5, 6));
      flash(c, [0.6, 1.4, 0], 8, HOT, 0.4 * click);
      if (t < 9) K.figure(c, 'hero', [-5.4, 0, 0.2], 0, mixPose(STAND, SET, smooth(2, 7, t)));
      LE.forEach(([x, z], i) => {
        const Z = [x, 0, z], side = i === 4 ? 1 : -1, H = add(Z, [side * 1.0, 0, i % 2 ? 0.3 : -0.25]), yaw = side > 0 ? Math.PI : 0, on1 = t >= 11 + i * 1.1 && t < shut + 1, d = norm([-side, 0, 0.1 * side]);
        // each self snaps in out of a short smear, and is then perfectly still
        const q = mkPath([add(H, [-1.7, 0, 0.5 * side]), add(H, [-0.8, 0, 0.2 * side]), H]), e = t - 11 - i * 1.1;
        if (e > -2 && t < shut) road(c, q, 0, q.len, t, { a: 0.55 * smooth(-2, 0, e) * (1 - 0.55 * smooth(4, 16, e)), flat: false });
        if (on1) { K.figure(c, 'hero', H, yaw, BLOWS[i]); if (c.glow()) c.glowAt(chest(H, 1.1), 1.0, HOT, 0.7 * fade(e, 5, 0.4, 4)); if (!c.solid()) tinted(c, 'hero', H, yaw, BLOWS[i], (c.soft() ? 0.5 : 0.62) * k, () => TEAL, 1.16, true); }
        foe(c, Z, side > 0 ? 0 : Math.PI, t < 9 ? t : t < shut ? 9 : t, { seed: i, walk: t < 9, hits: [[shut, 2.6, true]], dir: d, lift: 1.0, over: 15, armour: { helmet: i % 3 === 1 } });
        land(c, chest(Z, 1.2 + 0.1 * (i % 2)), d, shut, t, 1.25, 200 + i * 11);
        if (t > shut && t < shut + 9) { const kk = (t - shut) / 9; late(c, 'hero', lerp(H, W1, easeIn(kk)), yawTo(H, W1), stride(kk * 9 + i, 0.95), mixN(-0.2, 1, kk), 0.8 * (1 - kk)); }
      });
      if (t > 42) { const w = clamp((t - 44) / 20, 0, 1), p = lerp(W0, W1, w), wk = w > 0 && w < 1 ? 0.45 * Math.sin((t - 44) * 0.55) : 0, sl = fade(t - 65, 9, 3, 3); K.figure(c, 'hero', p, 0.27, { raiseR: 0.1 - wk + 0.75 * sl, raiseL: 0.1 + wk + 0.95 * sl, spreadR: 0.07 - 0.3 * sl, spreadL: 0.07 - 0.35 * sl, legR: wk, legL: -wk, headPitch: 0.25 * sl }); if (t < 48) late(c, 'hero', p, 0.27, STAND, 0.5, 1 - smooth(42, 48, t)); home(c, 'hero', p, 0.27, { raiseR: 0.1, raiseL: 0.1, spreadR: 0.07, spreadL: 0.07 }, t - shut - 8); }
      for (let i = 0; i < 3; i++) { const e = t - shut - i * 1.5; if (e > 0 && e < 16) dring(c, add(C, [0, 0.05, 0]), 1.5 + 0.4 * e, 0.3, [1, 0, 0], 0.6 * (1 - e / 16)); }
    },
  });

  // ---------------------------------------------------------------- Past Red and Left Behind (the overcharge)
  const PR = (() => { const pts = [], n = 340; for (let i = 0; i <= n; i++) { const a = i / n * TAU * 2.76 - 1.2, w = 1 + 0.09 * Math.sin(i * 0.043); pts.push([Math.sin(a) * 6.1 * w, 0, -0.7 + Math.sin(2 * a) * 2.7 * (2 - w)]); } return mkPath(pts, true); })();
  scene({
    id: 'pastred', name: 'Past Red', kind: 'The overcharge, then Left Behind', length: 236, night: true,
    cam: { target: [0, 0.9, -0.4], yaw: -Math.PI / 2 + 0.14, pitch: 0.36, dist: 12.4 },
    options: [{ key: 'v', label: 'Afterwards', start: 0, values: [['wait', 'Wait for it'], ['meet', 'Go and meet it']] }],
    about: 'Flat out with every image out, a ring of colour gathers ahead: the Starbow. When it closes, you run through it, and you\'re past red. Your light has stretched until no eye can see it; only heat shimmers over the ground where you pass, and there\'s no end to your road. When you stop, there\'s the price. Your light is a long way back, and until it reaches you, you\'re Left Behind: grey, dark, and easy to hit. Then all of it comes, down the whole road, in one roar. Go and meet it and the dark ends sooner, but less of it lands.',
    beats: [[0, 'Flat out: the Starbow gathers ahead'], [40, 'It closes'], [46, 'Through it: past red'], [54, 'Nothing to see but the heat'], [78, 'The road has no end to it'], [118, 'Stopped. Left Behind: no light reaches you'], [152, 'Far back, your light sets off'], [160, 'All of it, down the whole road'], [184, 'It reaches you, and the dark ends']],
    beatsBy: { meet: [[0, 'Flat out: the Starbow gathers ahead'], [40, 'It closes'], [46, 'Through it: past red'], [54, 'Nothing to see but the heat'], [118, 'Stopped. Left Behind'], [136, 'You run back along your road, in the dark'], [152, 'Your light sets off'], [160, 'You meet: the dark ends early'], [166, 'Less of the road is run, so less of it lands']] },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['Past Red is Reserve\'s surge: 8 safe seconds, then each second more is another second of dark', 'Nobody\'s client is sent the runner\'s body while it lasts, only the heat over the ground', 'The dark is the runner\'s own screen and a grey body for everyone else; the light\'s pace is set so the whole road takes the promised time, however long it is'],
    draw(c, t) {
      const meet = this.opt.v === 'meet', L = PR.len, tb = 46, te = 118, S = t < te ? L * (t < 14 ? 0.05 * (t / 14) ** 2 * 1 : 0.05 + 0.95 * (t - 14) / (te - 14)) : L, k = smooth(0, 12, t) * (t < te ? 1 : 0), past = t >= tb && t < te;
      const FO = [[4.9, 0, 1.7], [-4.4, 0, 1.6], [-4.9, 0, -2.8], [4.2, 0, -3.1]], arr = 152, meetT = 160, V = 3.05, front = e => e <= 0 ? 0 : V * (e - 1.4 * (1 - Math.exp(-e / 1.4))), sMeet = L - 19, back = meet && t > 136 ? L - 19 * easeIn(clamp((t - 136) / (meetT - 136), 0, 1)) * 1 : L;
      const n = 11, st = i => 1 + (L - 6) * i / (n - 1), rear = t < arr ? (past || t >= te ? Math.max(0, S - 400) : Math.max(0, S - 17)) : front(t - arr), endS = meet ? (t > 136 ? back : L) : L, stopS = meet ? sMeet : L, homeT = meet ? meetT : 184;
      // the road: ordinary before the ring, an ember-dark one with no end past it
      if (rear < Math.min(S, endS)) { if (t < tb) road(c, PR, rear, S, t, { len: 17 }); else { road(c, PR, rear, Math.min(S, endS), t, { len: 60, cold: past ? smooth(tb, tb + 10, t) : 1, a: mixN(0.8, 0.34, smooth(tb, tb + 12, t)) * (t > homeT ? 1 - smooth(homeT, homeT + 10, t) : 1) }); } }
      if (t < tb) for (let i = 0; i < 5; i++) { const s = Math.floor(S / 3) * 3 - i * 3; if (s > 0) late(c, 'hero', PR.at(s), PR.yaw(s), stride(s, 0.9, PR.turn(s)), -0.25 - 0.15 * i, 0.9 * smooth(s, s + 1.5, S)); }
      // the runner, the ring gathering ahead, and going through it
      const p = PR.at(S), d = PR.dir(S);
      if (t < tb) { runner(c, p, PR.yaw(S), d, mixPose(SET, stride(S, 0.95, PR.turn(S)), smooth(0, 5, t)), k); bow(c, add(p, mul(d, 1)), d, 0.9, 0.8 * k); const near = smooth(38, tb, t); starbow(c, add(p, add(mul(d, mixN(2.7, 0.2, near)), [0, 1.05, 0])), d, mixN(1.5, 1.15, near), smooth(4, 40, t), smooth(3, 12, t), t); }
      { const q = PR.at(L * (0.05 + 0.95 * (tb - 14) / (te - 14))), dq = PR.dir(L * (0.05 + 0.95 * (tb - 14) / (te - 14))), e = t - tb; if (e > 0 && e < 18) { starbow(c, add(q, [0, 1.05, 0]), dq, 1.15 + 0.16 * e, 1, 1 - e / 18, t); if (c.glow()) c.glowAt(add(q, [0, 1.05, 0]), 2.4, HOT, 0.8 * Math.max(0, 1 - e / 7)); } }
      if (past && !c.solid()) for (let i = 0; i < 9; i++) { const s = S - i * 0.55, q = PR.at(s), y = 0.25 + 1.5 * hash(8, Math.floor(s * 2)) + 0.05 * Math.sin(t + i), a = 0.3 * (1 - i / 9); c.glowAt(add(q, [0, y, 0]), 0.55, c.soft() ? EMBER : RED_D, a); if (i % 3 === 0) c.ringUp([q[0], 0.05, q[2]], 0.35 + 0.1 * i, 0.12, c.soft() ? EMBER : RED_D, 0.6 * (1 - i / 9)); }
      // Left Behind: grey, in the dark
      if (t >= te) {
        const dark = smooth(te, te + 5, t) * (1 - smooth(homeT, homeT + 4, t)), q = PR.at(Math.max(stopS, back)), fr = back < L && t < meetT, yaw = fr ? PR.yaw(back) + Math.PI : mixN(PR.yaw(L), 1.2, smooth(te + 3, te + 9, t)), slump = dark * (fr ? 0 : 1);
        const pose = fr ? stride(back, 0.7) : { raiseR: 0.12, raiseL: 0.5 * slump, spreadR: 0.1, spreadL: 0.1, lean: 0.32 * slump, headPitch: 0.35 * slump, legR: 0.12, legL: -0.12 };
        const grey = col => { const g = 0.3 * col[0] + 0.55 * col[1] + 0.15 * col[2]; return mixc([g, g, g], DARK, 0.55); };
        K.figure({ solid: () => c.solid(), boxM: (at, h, M, col, a) => c.boxM(at, h, M, mixc(col, grey(col), dark), a) }, 'hero', q, yaw, pose);
        if (c.soft()) { c.disc(add(q, [0, 0.03, 0]), UP, 2.6, DARK, 0.92 * dark, 0); const hb = 0.86 + 0.14 * Math.sin(t * 0.25); for (let j = 0; j < 3; j++) c.glowAt(add(q, [0, 0.7 + 0.5 * j, 0]), 1.5 * hb, DARK, 0.3 * dark); }
        const f = t - homeT; if (f >= 0) { flash(c, chest(q), 2.3 + 0.1 * f, HOT, 0.85 * Math.max(0, 1 - f / 8)); flash(c, chest(q), 4, TEAL, 0.14 * Math.max(0, 1 - f / 14)); home(c, 'hero', q, yaw, pose, f); burst(c, q, 0.5 + 4.4 * easeOut(f / 14), 1.6, Math.max(0, 1 - f / 14)); }
        for (let i = 0; i < 3; i++) { const e = f - i * 1.7; if (e > 0 && e < 15) dring(c, add(q, [0, 0.06, 0]), 0.4 + 0.33 * e, 0.24, d, 0.8 * (1 - e / 15)); }
      }
      // all of it, coming home
      if (t > arr - 6) for (let i = 0; i < n; i++) { const s0 = st(i), s = s0 + front(t - arr); if (s >= stopS || t > homeT) continue; const kk = smooth(0, 8, s - s0); late(c, 'hero', PR.at(s), PR.yaw(s), stride(s, 0.95, PR.turn(s)), mixN(-0.85, 0.9, kk), 0.8 * smooth(arr - 6, arr, t)); road(c, PR, Math.max(s0, s - 3.4), s, t, { coming: 0.8 * kk }); }
      FO.forEach((Z, i) => {
        const pass = []; let prev = 9; for (let s = 0.2; s < stopS; s += 0.2) { const q = PR.at(s), dd = Math.hypot(q[0] - Z[0], q[2] - Z[2]); if (dd < 1.3 && prev >= 1.3) pass.push(s); prev = dd; }
        const T = []; for (const s of pass) for (let j = 0; j < n; j++) if (st(j) < s - 1) { let e = 0; while (front(e) < s - st(j) && e < 60) e += 0.1; const x = arr + e; if (x < homeT) T.push([x, PR.dir(s)]); }
        T.sort((a, b) => a[0] - b[0]); const last = T.length ? T[T.length - 1] : null, some = T.filter((x, j) => j === T.length - 1 || j % 3 === 0);
        foe(c, Z, yawTo(Z, t < te ? PR.at(S - 4) : PR.at(L)), t, { walk: t < arr && !past, seed: i, hits: some.map(x => [x[0], x === last ? 2 : 0.02, x === last]), dir: last ? last[1] : [1, 0, 0], lift: 0.8 }); some.forEach((x, j) => land(c, chest(Z), x[1], x[0], t, x === last ? 1.2 : 0.7, 300 + i * 20 + j));
      });
    },
  });

  // ---------------------------------------------------------------- The Long Way Round (Signature, Level 25)
  scene({
    id: 'longway', name: 'The Long Way Round', kind: 'Signature, Level 25', length: 122, night: true,
    cam: { target: [-0.6, 1.7, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.11, dist: 9.6 },
    about: 'You look at your foe, turn your back on it, and run away. In a blink you\'re over the horizon, and there\'s only a red smear cooling on the grass. Nothing happens. Then rings start to bunch on the ground behind it, closer and closer together. You come in from the other side of the world with the whole Starbow round you, through your foe, and stop where you started.',
    beats: [[0, 'Face to face'], [10, 'You turn your back'], [18, 'And run away, over the horizon'], [32, 'Nothing'], [46, 'Behind it, rings start to bunch'], [66, 'Closer and closer: step off the line'], [76, 'From the other side of the world'], [80, 'Through it'], [83, 'Stopped, where you started'], [100, 'And it comes down']],
    build: ['The body is really gone for the two seconds between (untouchable, as in Worldwalking\'s pieces), held where it started if the world changes', 'The line is fixed when the first ring shows: 64 blocks, straight through where the foe stood', 'A boss takes the blow and keeps its feet; everyone else is thrown over your head'],
    draw(c, t) {
      const H = [-3.2, 0, 0], Z = [0.9, 0, 0], out = mkPath([H, [-30, 0, -0.6]]), inn = mkPath([[34, 0, 0], H]), s1 = t < 18 ? 0 : out.len * easeIn(clamp((t - 18) / 9, 0, 1)), arrive = 83, s2 = inn.len * clamp((t - 75) / (arrive - 75), 0, 1), hitT = 75 + (34 - Z[0]) / inn.len * 8;
      if (t < 27) { const turn = smooth(9, 14, t), y = Math.PI * turn; if (t < 18) K.figure(c, 'hero', H, y, mixPose(STAND, SET, smooth(13, 17, t))); else runner(c, out.at(s1), Math.PI, [-1, 0, 0], stride(s1, 0.95), 1); }
      if (t >= 18 && t < 60) road(c, out, Math.max(0, s1 - 30), Math.max(0.1, s1), t, { len: 20, a: 1 - smooth(30, 58, t) });
      // the warning (rule 3): rings on the line behind the foe, bunching toward it
      for (let i = 0; i < 9; i++) { const b = 44 + i * 3.6, k = clamp((t - b) / (77 - b), 0, 1); if (k <= 0 || t > 79) continue; const x = mixN(20 - i * 0.6, Z[0] + 0.9 + 0.32 * i, easeOut(k)); dring(c, [x, 0.055, 0], 1.15 + 0.25 * (1 - k), 0.15, [-1, 0, 0], 0.85 * smooth(0, 0.15, k)); }
      if (!c.solid()) { const a = smooth(46, 72, t) * (1 - smooth(82, 90, t)); for (const [w, al] of [[0.85, 0.3], [0.4, 0.34]]) vq(c, [[Z[0], 0.035, -w], [24, 0.035, -w], [24, 0.035, w], [Z[0], 0.035, w]], [TEAL, TEAL_D, TEAL_D, TEAL], [al * a, 0, 0, al * a]); if (c.glow()) c.glowAt([24, 1.1, 0], 1 + 5 * smooth(60, 76, t), MINT, 0.7 * smooth(56, 75, t) * (1 - smooth(76, 80, t))); }
      if (t >= 75) {
        const p = inn.at(s2), here = t >= arrive;
        if (!here) { runner(c, p, Math.PI, [-1, 0, 0], stride(s2, 1), 1); bow(c, add(p, [-1.2, 0, 0]), [-1, 0, 0], 1.6, 1.2, { h: 2.8 }); starbow(c, add(p, [-0.9, 1.15, 0]), [-1, 0, 0], 2.1, 1, 1.1, t, { w: 0.4 }); }
        else { K.figure(c, 'hero', H, Math.PI, mixPose(stride(inn.len, 1), STAND, smooth(arrive, arrive + 1.5, t))); const e = t - arrive; if (e < 18) starbow(c, add(H, [-0.4 - 0.5 * e, 1.2, 0]), [-1, 0, 0], 2.1 + 0.22 * e, 1, 1.1 * (1 - e / 18), t, { w: 0.4 }); }
        road(c, inn, Math.max(0, s2 - 34), s2, t, { len: 26, a: 1 - smooth(92, 116, t) });
      }
      const k = clamp((t - hitT) / 24, 0, 1), up = 3.7 * Math.sin(Math.PI * Math.min(1, k * 1.0)), zx = Z[0] - 8.2 * k, hurt = fade(t - hitT, 12, 0.5, 10);
      if (t < hitT) K.figure(c, 'zombie', Z, mixN(Math.PI, 0, 0), { raiseR: 1.4 - 1.0 * smooth(28, 36, t) * (1 - smooth(60, 70, t)), raiseL: 1.4 - 1.0 * smooth(28, 36, t) * (1 - smooth(60, 70, t)), headPitch: -0.1 + 0.15 * Math.sin(t * 0.12), armour: { helmet: true, chest: true }, roll: 0.05 * Math.sin(t * 0.2) });
      else { const pose = { raiseR: 2.4, raiseL: 2.2, spreadR: 0.5, spreadL: 0.5, tumble: 1.5 + TAU * k * 0.999, legR: 0.3, legL: -0.3, hurt, armour: { helmet: true, chest: true } }, mid = [zx, 1.0 + up - 0.85 * k, 0.35 * k]; const feet = sub(mid, mv(K.mm(rotY(-Math.PI), K.rotZ(-pose.tumble)), [0, 0.95, 0])); K.figure(c, 'zombie', feet, Math.PI, pose); K.chips(c, [zx, 0.1, 0.35], UP, hitT + 24, t, DIRT, 14, 6, 20, 0.24); if (!c.solid() && t > hitT + 24 && t < hitT + 40) c.ringUp([zx, 0.05, 0.35], 0.5 + 0.16 * (t - hitT - 24), 0.25, c.soft() ? DIRT : RED_D, 0.6 * (1 - (t - hitT - 24) / 16)); }
      land(c, chest(Z), [-1, 0, 0], hitT, t, 2.4, 77); land(c, chest(Z, 1.0), [-1, 0.15, 0], hitT + 1, t, 1.7, 88);
      flash(c, chest(Z), 4.5, HOT, 0.7 * fade(t - hitT, 7, 0.4, 6)); burst(c, Z, 0.5 + 5 * easeOut((t - hitT) / 14), 1.6, t < hitT ? 0 : Math.max(0, 1 - (t - hitT) / 14));
      rush(c, H, [-1, 0, 0], arrive + 2, t, { n: 18 });
    },
  });

  // ---------------------------------------------------------------- Full Circle (a hidden technique)
  const FC = (() => { const o = [0, 0, 0], a0 = Math.PI * 0.5, pts = circle(o, 2.7, a0, a0 - TAU), e = [pts[pts.length - 1][0], 0, 2.7]; return mkPath([...straight([5.6, 0, 2.7].map((x, i) => i === 0 ? 5.6 : x), e), ...pts, ...straight([-0.1, 0, 2.7], [-4.8, 0, 2.7]), [-4.8, 0, 2.7]], true); })();
  clearOn(FC, 5.6, 22.6, 0.6);
  const FCR = makeRun({ path: FC, t0: 5, t1: 30, n: 9, gap: 2.45, arr: 44, v: 1.8, r: 0.2 });
  scene({
    id: 'fullcircle', name: 'Full Circle', kind: 'A hidden technique, found by doing it', length: 92, night: true,
    cam: { target: [0, 0.8, 0.2], yaw: -Math.PI / 2 + 0.12, pitch: 0.55, dist: 11 },
    about: 'Nobody tells you about this one. Run a loop, cross your own road, and stop. Where the road crosses itself it shuts, like a noose. As your light goes round, everything inside is pulled to the middle, and stays there while the last of it lands. It works on any loop, round one foe or a whole camp, as long as your road is long enough to close it.',
    beats: [[0, 'A camp of five'], [5, 'Round them'], [24, 'And across your own road'], [27, 'The loop shuts'], [30, 'Stopped'], [44, 'The light goes round'], [50, 'Everyone inside is pulled to the middle'], [62, 'Together']],
    build: ['The road crossing itself is a segment test as each point is added; the loop is the polygon between the two crossings', 'Pull what is inside with ordinary motion, eased over the light\'s trip round', 'Found through Techniques: the first time it happens it\'s theirs, and the card appears'],
    draw(c, t) {
      const R = FCR, F = [[-1.5, 0.6], [0.2, -1.4], [1.5, 0.4], [-0.5, 1.4], [0.8, -0.4]], X = [0, 0, 2.7], shutT = 26.5, pull = smooth(46, 58, t), boom = 61;
      footRings(c, R, t, { every: 2, a: 0.8 }); R.draw(c, t); rush(c, R.end, [-1, 0, 0], 32, t);
      if (c.glow()) { const e = t - shutT; if (e > 0) { c.glowAt(chest(X, 0.95), 0.9, HOT, 0.7 * fade(e, 9, 0.5, 8)); } }
      const e = t - shutT; if (e > 0 && e < 16) dring(c, add(X, [0, 0.06, 0]), 0.3 + 0.14 * e, 0.14, [-1, 0, 0], 0.8 * (1 - e / 16));
      const inside = smooth(shutT, shutT + 6, t) * (1 - smooth(60, 70, t));
      if (!c.solid()) { c.disc([0, 0.03, 0], UP, 2.6, c.soft() ? RED_D : RED, (c.soft() ? 0.34 : 0.16) * inside, 0); for (let i = 0; i < 4; i++) { const k = clamp((t - 44 - i * 2.6) / 12, 0, 1); if (k > 0 && k < 1) dring(c, [0, 0.06, 0], mixN(2.6, 0.3, easeIn(k) * 0.4 + 0.6 * k), 0.16, [0, 0, 0], 0.75 * Math.sin(Math.PI * k)); } }
      F.forEach(([x, z], i) => { const at = [x, 0, z], to = [x * 0.24, 0, z * 0.24], p = lerp(at, to, pull), d = norm([x || 0.1, 0, z]); foe(c, p, t < 20 ? yawTo(at, R.P.at(R.S(t))) : Math.atan2(-z, -x) + (t > 34 ? 0 : 0.6), t, { seed: i, walk: t < 24, hits: [[boom, 1.5, true]], dir: d, lift: 0.8, pose: { lean: -0.25 * pull * (t < boom ? 1 : 0) } }); land(c, chest(to), d, boom + 0.3 * i, t, 0.9, 400 + i); });
      flash(c, [0, 1.1, 0], 2.6, HOT, 0.7 * fade(t - boom, 8, 0.4, 7)); burst(c, [0, 0, 0], 0.4 + 3.6 * easeOut((t - boom) / 13), 1.5, t < boom ? 0 : Math.max(0, 1 - (t - boom) / 13));
      for (let i = 0; i < 2; i++) { const q = t - boom - i * 2; if (q > 0 && q < 15) dring(c, [0, 0.06, 0], 0.5 + 0.3 * q, 0.24, [1, 0, 0], 0.8 * (1 - q / 15)); }
    },
  });

  // ---------------------------------------------------------------- the three Supers
  const DSF = [[-1.6, 0.8], [0.4, 1.7], [1.7, -0.3], [-0.4, -1.5], [0.9, 0.7], [-1.0, -0.5]];
  const lap = (o, r, a0, a1) => mkPath(circle(o, r, a0, a1), true);
  scene({
    id: 'supers', name: 'The three Supers', kind: 'One for each class, Level 15', length: 128, night: true,
    cam: { target: [0, 1.3, 0], yaw: -Math.PI / 2 + 0.12, pitch: 0.2, dist: 11.6 },
    camFor(o) { return o.v === 'late' ? { target: [0.7, 1.0, 0], yaw: -Math.PI / 2 + 0.26, pitch: 0.24, dist: 8.6 } : o.v === 'all' ? { target: [0, 0.8, 0], yaw: -Math.PI / 2 + 0.12, pitch: 0.52, dist: 11.8 } : this.cam; },
    options: [{ key: 'v', label: 'Class', start: 0, values: [['star', 'Offense: Dark Star'], ['late', 'Defense: Too Late'], ['all', 'Support: Everybody Run']] }],
    about: 'Dark Star: you run a ring round them so fast that light can\'t get out. It goes black inside, with one bright rim, teal on the side that\'s coming round and red on the side that\'s going, and drags them to the middle. Then you stop, and everything it held comes out at once. Too Late: your whole team runs a step ahead of its own light, and every blow and shot lands on where they were. Everybody Run: your friends run as you do, each on a road of their own, and mend as they go. When you stop, everyone\'s light arrives together.',
    beats: [[0, 'Six foes'], [6, 'Round them, faster than light can leave'], [26, 'It goes black'], [40, 'A dark star: one bright rim'], [78, 'You stop'], [82, 'All the light it held comes out at once']],
    beatsBy: {
      late: [[0, 'Your team, under fire'], [8, 'Their light falls a step behind them'], [24, 'Arrows land on where they were'], [40, 'So does a fist'], [70, 'The light keeps taking it'], [104, 'And catches up, unhurt']],
      all: [[0, 'Three friends'], [6, 'You run, and so does everyone'], [24, 'Each on a road of their own'], [44, 'Foes chase the light'], [66, 'Everyone stops when you do'], [76, 'And all the light arrives together']],
    },
    beatsFor(opt) { return this.beatsBy[opt.v] || this.beats; },
    build: ['Dark Star: the black is a shell drawn over whoever is inside, in the soft pass; the rim faces the viewer, so it is round from everywhere', 'Its rim is brighter and bluer where the runner is coming toward you and redder where they\'re going away, worked out per viewer', 'Too Late and Everybody Run give friends late light through the same Road and Reserve, on a timer'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'star') {
        const C = [0, 0, 0], r = 3.3, stop = 80, spin = tt => { const x = clamp(tt, 6, stop) - 6; return 0.012 * Math.min(x, 24) ** 2 + (x > 24 ? (x - 24) * 0.576 : 0); }, a = Math.PI * 0.5 - spin(t), dark = smooth(20, 36, t) * (1 - smooth(stop + 1, stop + 2.5, t)), P = tt => { const q = Math.PI * 0.5 - spin(tt); return [Math.cos(q) * r, 0, Math.sin(q) * r]; }, out = t - stop - 1;
        const eye = camAxis(c, [0, 1.35, 0]), R = 2.95, face = norm([eye[0], 0, eye[2]]), lapP = lap(C, r, Math.PI * 0.5, Math.PI * 0.5 - TAU * 4), sd = Math.min(lapP.len, spin(t) * r);
        if (t > 6 && t < 44) road(c, lapP, Math.max(0, sd - 15), sd, t, { len: 15, a: 1 - smooth(28, 42, t) });
        // everyone inside is dragged in
        DSF.forEach(([x, z], i) => { const k = smooth(22, 60, t), at = lerp([x, 0, z], [x * 0.3, 0, z * 0.3], k), d = norm([x, 0, z]); foe(c, at, t < 24 ? yawTo(at, P(t)) : Math.atan2(-z, -x), t, { walk: t < 24, seed: i, hits: [[stop + 1, 3.6, true]], dir: d, lift: 1.5, over: 18, pose: { lean: -0.3 * k * (t < stop ? 1 : 0) } }); land(c, chest(at), d, stop + 1, t, 1.4, 500 + i); });
        if (c.soft() && dark > 0) { const n = 36, m = 14, cc = [0, 1.35, 0]; for (let j = 0; j < 3; j++) c.disc([0, 0.02 + 0.003 * j, 0], UP, 3.2, DARK, 0.8 * dark, 0.4 * dark); for (let i = 0; i < n; i++) for (let j = 0; j < m; j++) { const Q = (x, y) => { const th = x / n * TAU, ph = y / m * Math.PI, yy = 1.35 + Math.cos(ph) * R; return [Math.cos(th) * Math.sin(ph) * R, Math.max(0.03, yy), Math.sin(th) * Math.sin(ph) * R]; }, q = [Q(i, j), Q(i + 1, j), Q(i + 1, j + 1), Q(i, j + 1)]; if (dot(sub(q[0], cc), eye) < -0.4) continue; c.quad(q[0], q[1], q[2], q[3], [0, 0, 0.004], 0.985 * dark, 0.985 * dark, 0.985 * dark, 0.985 * dark); } }
        // the ring of light: bright and teal where it comes toward the eye, red and dim where it goes away
        if (!c.solid() && t > 6 && t < stop + 3) {
          const N = 96, tall = 0.9 + 0.7 * smooth(10, 40, t), full = smooth(18, 36, t) * (1 - smooth(stop, stop + 3, t)), soft = c.soft();
          const cell = th => { const vel = [Math.sin(th), 0, -Math.cos(th)], b = dot(vel, face), front = Math.cos(th) * face[0] + Math.sin(th) * face[2], w = smooth(0, 0.75, Math.abs(b)); return [mixc(soft ? [0.82, 0.3, 0.56] : HOT, b > 0 ? soft ? TEAL_D : TEAL : soft ? RED_D : RED, (b > 0 ? 0.85 : 0.95) * w), full * (0.5 + 0.5 * clamp(0.5 + 0.8 * b, 0, 1)) * mixN(1, smooth(-0.12, 0.12, front), dark)]; };
          for (let i = 0; i < N; i++) {
            const th0 = i / N * TAU, th1 = (i + 1) / N * TAU, A = cell(th0), B = cell(th1);
            for (let j = 0; j < 9; j++) { const y = q => 0.12 + tall * q / 9, w = q => Math.sin(Math.PI * q / 9), st = k => 0.55 + 0.45 * Math.sin(k / N * TAU * (3 + j % 4) + j * 2.1 - t * (0.9 + 0.1 * (j % 3))), pt = (th, q) => [Math.cos(th) * (r + 0.12 * Math.sin(q)), y(q), Math.sin(th) * (r + 0.12 * Math.sin(q))]; vq(c, [pt(th0, j), pt(th1, j), pt(th1, j + 1), pt(th0, j + 1)], [A[0], B[0], B[0], A[0]], [0.78 * A[1] * w(j) * st(i), 0.78 * B[1] * w(j) * st(i + 1), 0.78 * B[1] * w(j + 1) * st(i + 1), 0.78 * A[1] * w(j + 1) * st(i)]); }
          }
        }
        // the bright rim, always facing the eye
        if (c.glow() && dark > 0) { const b = basis(eye), right = norm(cross(eye, UP)), cc = [0, 1.35, 0], n = 96; for (let i = 0; i < n; i++) { const q = [i, i + 1].map(j => { const d = on([0, 0, 0], b, j / n * TAU, 1), side = dot(d, right); return { d, col: side > 0 ? mixc(HOT, TEAL, 0.75 * side) : mixc(HOT, RED, -0.95 * side), a: dark * (0.62 + 0.38 * side) * smooth(-0.46, -0.3, dot(d, UP)) }; }); for (const [r0, r1, r2, m] of [[R - 0.06, R + 0.08, R + 0.32, 1], [R + 0.05, R + 0.4, R + 1.2, 0.42]]) { const pt = (o, x) => add(cc, mul(o.d, x)); vq(c, [pt(q[0], r0), pt(q[0], r1), pt(q[1], r1), pt(q[1], r0)], [q[0].col, q[0].col, q[1].col, q[1].col], [0, m * q[0].a, m * q[1].a, 0]); vq(c, [pt(q[0], r1), pt(q[0], r2), pt(q[1], r2), pt(q[1], r1)], [q[0].col, q[0].col, q[1].col, q[1].col], [m * q[0].a, 0, 0, m * q[1].a]); } } }
        if (t < stop) { const p = P(t), d = [Math.sin(a), 0, -Math.cos(a)]; if (t < 6) K.figure(c, 'hero', P(6), 0, mixPose(STAND, SET, smooth(1, 5, t))); else if (t < 44) runner(c, p, Math.atan2(d[2], d[0]), d, stride(spin(t) * r, 0.95, -0.35), smooth(6, 14, t)); }
        else { const p = P(stop), q = [Math.sin(Math.PI * 0.5 - spin(stop)), 0, -Math.cos(Math.PI * 0.5 - spin(stop))]; K.figure(c, 'hero', p, Math.atan2(q[2], q[0]), mixPose(stride(3, 0.95), STAND, smooth(stop, stop + 1.5, t))); }
        if (out >= 0) {
          flash(c, [0, 1.4, 0], 5 + 0.3 * out, HOT, Math.max(0, 1 - out / 8)); flash(c, [0, 1.4, 0], 8, TEAL, 0.14 * Math.max(0, 1 - out / 15));
          for (let i = 0; i < 2; i++) { const e = out - i * 2.5; if (e > 0) burst(c, [0, 0, 0], 0.8 + 8 * easeOut(e / 18), 3.2 - i, 1.3 * Math.max(0, 1 - e / 18)); }
          if (out < 20) starbow(c, [0, 1.4, 0], eye, 1.5 + 0.42 * out, 1, 0.9 * (1 - out / 20), t);
          for (let i = 0; i < 4; i++) { const e = out - i * 1.6; if (e > 0 && e < 18) dring(c, [0, 0.06, 0], 0.8 + 0.5 * e, 0.34, [1, 0, 0], 0.85 * (1 - e / 18)); }
        }
        return;
      }
      if (v === 'late') {
        const on1 = smooth(6, 14, t) * (1 - smooth(102, 114, t)), sway = (i, tt) => [0.55 * Math.sin(tt * 0.085 + i * 2.1), 0, 0.42 * Math.cos(tt * 0.07 + i * 1.3)], TEAM = [['hero', [-1.5, 0, 0.1]], ['ally', [0.1, 0, -1.7]], ['ally', [0.3, 0, 1.7]]], hit = [[24, 0], [33, 1], [48, 2], [58, 0], [70, 1], [82, 2], [90, 0]];
        const walk = (i, tt) => { const a = sway(i, tt - 1), b = sway(i, tt + 1); return clamp(dist(a, b) * 2.2, 0, 0.6) * Math.sin(tt * 0.5 + i); }, lag = 9;
        TEAM.forEach(([kind, at], i) => {
          const p = add(at, sway(i, t)), q = add(at, sway(i, t - lag)), w = walk(i, t), y = 0.05 + 0.2 * Math.sin(t * 0.05 + i), pose = tt => { const ww = walk(i, tt); return { raiseR: 0.75 - 0.3 * ww, raiseL: 0.7 + 0.3 * ww, legR: ww, legL: -ww, lean: 0.08 }; };
          K.figure(c, kind, p, y, pose(t));
          const o = add(lerp(p, q, 1.0), [-0.95 * on1, 0, 0]), wob = Math.max(...hit.map(([x, j]) => j === i ? fade(t - x, 9, 0.5, 8) : 0));
          if (on1 > 0) { const s = mkPath([o, lerp(o, p, 0.5), add(p, [0.01, 0, 0])]); if (s.len > 0.2) road(c, s, 0, s.len, t, { a: 0.85 * on1 }); late(c, kind, add(o, [0, 0, 0.08 * wob * Math.sin(t * 2.7)]), y, pose(t - lag), -0.32, on1); }
          if (!c.solid() && wob > 0) c.ring(add(chest(o, 1.2), [0.2, 0, 0]), [1, 0, 0], 0.2 + 0.4 * (1 - wob), 0.12, 0, TAU, c.soft() ? RED_D : RED, 0.9 * wob);
        });
        if (!c.solid()) { dring(c, [-0.6, 0.05, 0], 3.3, 0.4, [1, 0, 0], 0.5 * on1); const e = t - 6; if (e > 0 && e < 14) dring(c, [-1.5, 0.06, 0.1], 0.4 + 0.3 * e, 0.24, [1, 0, 0], 0.8 * (1 - e / 14)); }
        K.figure(c, 'skeleton', [5.8, 0, -1.4], Math.PI, { raiseL: 1.5 }); K.figure(c, 'skeleton', [6.1, 0, 1.2], Math.PI, { raiseL: 1.5 });
        hit.forEach(([x, i], j) => { const src = j % 2 ? [5.5, 1.45, 1.2] : [5.2, 1.45, -1.4], o = add(TEAM[i][1], add(sway(i, x - lag), [-0.95, 1.25, 0])), dd = norm(sub(o, src)), L = dist(o, src), sp = 0.85, t0 = x - L / sp, far = 5; if (t >= t0 && t < x + far / sp) { const p = add(src, mul(dd, (t - t0) * sp)); if (p[1] > 0.05) K.arrow(c, sub(p, mul(dd, 0.9)), dd); } });
        const Z = [1.3, 0, 0.35]; foe(c, walkTo([3.4, 0, 0.3], [-0.75, 0, 0.15], 18, 41, t), Math.PI, t, { walk: t > 18 && t < 41, swings: [46, 62, 78], seed: 2 });
        return;
      }
      // Everybody Run: four runners, a road each
      const RUNS = [['hero', [0, 0], 5.4, 3.5, 0.2, 1, 1.15, 6, 2.6], ['ally', [-2.6, -0.5], 1.5, 1.15, 2.2, -1, 3.0, 4, 2.1], ['ally', [2.5, -0.9], 1.5, 1.1, 3.6, 1, 3.0, 4, 2.1], ['ally', [0.6, 1.5], 1.7, 0.9, 5.0, 1, 2.9, 4, 2.1]], t0 = 6, t1 = 66, arr = 76;
      const FO = [[-2.6, -0.5], [2.5, -0.9], [0.6, 1.5], [-0.2, -1.9], [4.4, 1.5]], land1 = arr + 5;
      RUNS.forEach(([kind, o, rx, rz, ph, sg, laps, n, gap], i) => {
        const pts = []; for (let j = 0; j <= 220; j++) { const q = ph + sg * j / 220 * TAU * laps; pts.push([o[0] + Math.cos(q) * rx, 0, o[1] + Math.sin(q) * rz + 0.15 * Math.sin(q * 3)]); } const P = mkPath(pts, true), R = makeRun({ path: P, t0, t1, n, gap, arr, v: 2.1, r: 0.2 }), s = R.S(t), full = n * gap;
        if (t > t0) { const rear = t < arr ? Math.max(0, s - full) : R.starts[0] + R.go(t - arr); if (rear < s) road(c, P, rear, s, t, { len: full, a: 0.8 }); }
        R.starts.forEach((x, j) => { if (t < arr) return; const y = x + R.go(t - arr); if (y < R.L) { late(c, kind, P.at(y), P.yaw(y), stride(y, 0.95, P.turn(y)), mixN(-0.6, 1, smooth(0, 5, y - x)), 0.9); road(c, P, Math.max(x, y - 2.4), y, t, { coming: 1 }); } });
        if (t < arr) for (let j = 0; j < n; j++) { const x = Math.floor(s / gap) * gap - j * gap; if (x > 0 && s - x < full) late(c, kind, P.at(x), P.yaw(x), stride(x, 0.95, P.turn(x)), -0.2 - 0.75 * (s - x) / full, 0.85 * smooth(x, x + 1.4, s) * (1 - 0.35 * (s - x) / full)); }
        if (t >= t0 && t < t1) runner(c, P.at(s), P.yaw(s), P.dir(s), stride(s, 0.95, P.turn(s)), smooth(t0, t0 + 6, t), kind); else K.figure(c, kind, t < t0 ? P.at(0) : R.end, t < t0 ? P.yaw(0) : P.yaw(R.L), t < t0 ? mixPose(STAND, SET, smooth(0, 5, t)) : mixPose(stride(s, 0.95), STAND, smooth(t1, t1 + 1.6, t)));
        home(c, kind, R.end, P.yaw(R.L), STAND, t - R.done + 2);
      });
      FO.forEach(([x, z], i) => { const at = [x + 0.2 * Math.sin(t * 0.05 + i), 0, z + 0.15 * Math.cos(t * 0.06 + i)], d = norm([Math.cos(i * 1.9), 0, Math.sin(i * 1.9)]); foe(c, t < land1 ? at : [x, 0, z], t * 0.05 + i * 1.7, t, { walk: true, seed: i, swings: [36 + i * 3, 56 + i * 2], hits: [[land1 - 2 + i * 0.6, 0.1, false], [land1 + i * 0.6, 2.0, true]], dir: d, lift: 0.8 }); land(c, chest([x, 0, z]), [d[2], 0, -d[0]], land1 - 2 + i * 0.6, t, 0.8, 600 + i); land(c, chest([x, 0, z]), d, land1 + i * 0.6, t, 1.2, 620 + i); });
    },
  });

  // the helpers reactions.js draws this power with
  (K.parts = K.parts || {}).redshift = { TEAL, MINT, HOT, RED, RED_D, EMBER, TEAL_D, fwd, yawTo, chest, mkPath, straight, circle, late, flash, home, burst, stride, STAND, SET, road, dring, footRings, bow, land, rush, makeRun, runner, foe, mixPose, tree };
  window.SKETCHES = { power: 'Redshift', scenes, fit: 1.6 };
}
