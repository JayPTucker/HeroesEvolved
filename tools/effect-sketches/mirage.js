// Mirage's effect sketches (docs/mirage.md). Everything Mirage draws follows six rules, so it reads as one power:
//  1. Sand is a lie nobody believes yet, rose is belief, dawn (pale lilac) is the nothing underneath. The truth has no
//     colour of its own: only its shadow.
//  2. A lie is cut in level slices, as hot air cuts up a far-off picture. They slide in to make it, stop sliding from the feet up
//     as it is believed, and slide apart when it is found out.
//  3. Every lie stands in a pool of pale sky, with itself upside down in it. Only you and your friends see the pool.
//  4. A lie casts no shadow. When it comes true its shadow lands first, then the blow.
//  5. The body points the wrong way: big open hands and a look to one side, and the thing itself happens on the other.
//  6. Nobody is ever shown twice. A lie is an animal, a place, a giant or a blow, never another of a person: that is Duplication's.
// Beasts and buildings in a lie wear their own real colours: only the cuts between the slices glow.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, I3, PX } = K;

  // ---------------------------------------------------------------- palette (one per power)
  const SAND = [0.95, 0.68, 0.33], SAND_D = [0.46, 0.27, 0.1], ROSE = [0.93, 0.3, 0.44], ROSE_D = [0.44, 0.08, 0.17], DAWN = [0.8, 0.76, 0.95], DAWN_D = [0.44, 0.4, 0.6], BLACK = [0.01, 0.01, 0.02];
  const STONE = rgb(0x85858a), COBBLE = rgb(0x6f6f73), PLANK = rgb(0xa9834f), LOG = rgb(0x5d452a), DIRT = rgb(0x7a573a), GRASS = [0.36, 0.6, 0.24], LEAF = rgb(0x3f7a33), PATH = rgb(0x9a8152), THATCH = rgb(0x8a4a38), GLASS = rgb(0xbfd6dc), DESERT = rgb(0xdcc38c), HAY = rgb(0xc9a227);

  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)];
  const yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const wrap = a => Math.atan2(Math.sin(a), Math.cos(a));
  const turnTo = (a, b, k) => a + wrap(b - a) * k;
  const chest = (p, y = 1.2) => [p[0], p[1] + y, p[2]];
  const mixN = (a, b, k) => a + (b - a) * k;
  const bump = (t, a, b, c, d) => smooth(a, b, t) * (1 - smooth(c, d, t));
  /** The belief in a lie, from 0 to 1, given when it starts to be believed and when it is steady. */
  const belief = (t, a, b) => clamp((t - a) / (b - a), 0, 1);
  /** Hot air: which way a slice is pushed, -1 to 1. */
  const waver = (i, t) => 0.62 * Math.sin(t * 0.21 + i * 0.95) + 0.38 * Math.sin(t * 0.13 - i * 1.7);
  function vq(c, p, col, al) {
    c.v(p[0], col[0], al[0]); c.v(p[1], col[1], al[1]); c.v(p[2], col[2], al[2]);
    c.v(p[0], col[0], al[0]); c.v(p[2], col[2], al[2]); c.v(p[3], col[3], al[3]);
  }

  // ---------------------------------------------------------------- bodies and buildings as lists of boxes, so any of them can be a lie
  const shim = () => { const B = []; return { B, solid: () => true, soft: () => false, glow: () => false, boxM: (at, h, M, col) => { B.push([at, h, M, col]); } }; };
  const body = (kind, pos, yaw, pose) => { const s = shim(); K.figure(s, kind, pos, yaw, pose); return s.B; };
  const FACES = [[0, 2, 3, 1], [4, 5, 7, 6], [0, 1, 5, 4], [2, 6, 7, 3], [0, 4, 6, 2], [1, 3, 7, 5]], EDGES = [[0, 1], [2, 3], [4, 5], [6, 7], [0, 2], [1, 3], [4, 6], [5, 7], [0, 4], [1, 5], [2, 6], [3, 7]];
  const corners = (b, map) => { const k = []; for (let i = 0; i < 8; i++) { const p = add(b[0], mv(b[2], [(i & 1 ? 1 : -1) * b[1][0], (i & 2 ? 1 : -1) * b[1][1], (i & 4 ? 1 : -1) * b[1][2]])); k.push(map ? map(p) : p); } return k; };
  const clipY = (poly, y, keep) => { const out = []; for (let i = 0; i < poly.length; i++) { const a = poly[i], b = poly[(i + 1) % poly.length], da = keep * (a[1] - y), db = keep * (b[1] - y); if (da >= 0) out.push(a); if (da >= 0 !== db >= 0) out.push(lerp(a, b, da / (da - db))); } return out; };
  /** The level cross-section of a box at y, for the glowing cut between two slices. */
  const section = (k, y) => { const p = []; for (const [a, b] of EDGES) { const A = k[a], B = k[b]; if (A[1] < y !== B[1] < y) p.push(lerp(A, B, (y - A[1]) / (B[1] - A[1]))); } if (p.length < 3) return p; const m = mul(p.reduce(add), 1 / p.length); return p.map(q => [Math.atan2(q[2] - m[2], q[0] - m[0]), q]).sort((u, v) => u[0] - v[0]).map(q => q[1]); };
  /**
   * Draws boxes cut into level slices bh high from y0 up. at(i) says how slice i is drawn, or null for not at all:
   * { o: how far it has slid, tint: [colour, share], a: alpha (soft and glow passes), cap: [colour, alpha] of its cut faces }.
   * In the solid pass it is opaque; in the others only the faces turned to the camera are drawn. map: moves every point first
   * (a giant, a picture upside down); mirror: map turns it inside out.
   */
  function cut(c, boxes, o) {
    const solid = c.solid(), eye = c.camera(), bh = o.bh || 0.155, y0 = o.y0 || 0, sign = o.mirror ? -1 : 1, fan = (p, col, a) => { for (let j = 1; j + 1 < p.length; j++) { c.v(p[0], col, a); c.v(p[j], col, a); c.v(p[j + 1], col, a); } };
    for (const b of boxes) {
      const k = corners(b, o.map); let lo = 1e9, hi = -1e9;
      for (const p of k) { if (p[1] < lo) lo = p[1]; if (p[1] > hi) hi = p[1]; }
      const i0 = Math.floor((lo - y0) / bh + 1e-4), i1 = Math.max(i0, Math.floor((hi - y0) / bh - 1e-4));
      for (let i = i0; i <= i1; i++) {
        const s = o.at(i); if (!s) continue;
        const off = s.o || [0, 0, 0], a0 = y0 + i * bh, a1 = a0 + bh, shift = p => add(p, off);
        if (solid ? !s.ghost : s.a > 0.003) for (const q of FACES) {
          const n = mul(norm(cross(sub(k[q[1]], k[q[0]]), sub(k[q[3]], k[q[0]]))), sign);
          let p = q.map(j => k[j]);
          if (i > i0) p = clipY(p, a0, 1); if (i < i1) p = clipY(p, a1, -1);
          if (p.length < 3) continue;
          p = p.map(shift);
          if (!solid && dot(n, sub(eye, p[0])) <= 0) continue;
          const l = c.lit(n[0], n[1], n[2], b[3]);
          fan(p, s.tint ? mixc(l, s.tint[0], s.tint[1]) : l, solid ? 1 : s.a);
        }
        if (s.cap && !c.soft()) { if (i > i0) fan(section(k, a0).map(shift), s.cap[0], solid ? 1 : s.cap[1]); if (i < i1) fan(section(k, a1).map(shift), s.cap[0], solid ? 1 : s.cap[1]); }
      }
    }
  }
  /** Boxes drawn as they are: a real thing. */
  const real = (c, boxes) => { if (c.solid()) for (const b of boxes) c.boxM(b[0], b[1], b[2], b[3], 1); };
  /** Boxes lit up from inside in the glow pass: f(height from 0 to 1) is how much. */
  function lightUp(c, boxes, H, col, f, y0 = 0, map) { if (c.glow()) cut(c, boxes.map(b => [b[0], add(b[1], [0.012, 0.012, 0.012]), b[2], b[3]]), { bh: H / 12, y0, map, at: i => { const a = f((i + 0.5) / 12); return a > 0.004 ? { a, tint: [col, 1] } : null; } }); }

  // ---------------------------------------------------------------- light, shadow and the pool
  /** Rule 4: what real things have and lies don't. */
  function shadow(c, at, r, a = 1, y = 0) { if (c.soft() && a > 0.01) { const p = [at[0], y + 0.022, at[2]]; c.disc(p, UP, r * 0.72, BLACK, 0.5 * a, 0.42 * a); c.ring(p, UP, r * 0.72, r * 0.28, 0, TAU, BLACK, 0.42 * a); } }
  /** A flash that lights the ground under it, so the ground never cuts it off in a straight line. */
  function flash(c, at, r, col, a) {
    if (!c.glow() || a <= 0.003) return;
    c.glowAt(at, r, col, a);
    if (at[1] <= 0 || at[1] >= r) return;
    const to = sub(c.camera(), at), flat = Math.max(0.1, Math.hypot(to[0], to[2])), f = [to[0] / flat, 0, to[2] / flat], slope = to[1] / flat, dn = at[1] * Math.hypot(1, slope);
    if (dn >= r) return;
    const sd = cross(f, UP), R = Math.sqrt(r * r - dn * dn), o = add([at[0], 0.03, at[2]], mul(f, at[1] * slope + 0.02)), n = 16;
    const p = i => add(o, add(mul(f, Math.cos((i / n - 0.5) * Math.PI) * R), mul(sd, Math.sin((i / n - 0.5) * Math.PI) * R)));
    for (let i = 0; i < n; i++) c.tri(o, p(i), p(i + 1), col, a * (1 - dn / r), 0, 0);
  }
  /**
   * Rule 3: a patch of pale sky lying on the ground, as on a hot road. Its edge is uneven and never still; b (belief) warms it
   * from sand to rose at the rim. rz: how deep it is if it isn't round; yaw: the way it lies.
   */
  function pool(c, at, r, a, t, b = 0, rz = r, yaw = 0, y = 0.028) {
    if (c.solid() || a <= 0.004 || r <= 0.02) return;
    const n = 44, soft = c.soft(), day = c.daylight > 0.7, cs = Math.cos(yaw), sn = Math.sin(yaw), rim = mixc(SAND, ROSE, b), rimD = mixc(SAND_D, ROSE_D, b);
    const R = soft ? [[0, 0.86, DAWN], [0.55, 0.8, DAWN], [0.8, 0.62, mixc(DAWN_D, rimD, 0.25)], [0.92, 0.42, mixc(rimD, rim, 0.45)], [1.04, 0, rimD]] : [[0, day ? 0.1 : 0.2, DAWN], [0.6, day ? 0.08 : 0.16, DAWN], [0.86, day ? 0.2 : 0.26, rim], [1.08, 0, rim]];
    const P = (j, k) => { const th = (j % n) / n * TAU, w = 1 + (0.05 * Math.sin(th * 5 + t * 0.09) + 0.04 * Math.sin(th * 3 - t * 0.13)) * k, x = Math.cos(th) * r * k * w, z = Math.sin(th) * rz * k * w; return [at[0] + x * cs - z * sn, at[1] + y, at[2] + x * sn + z * cs]; };
    for (let q = 0; q + 1 < R.length; q++) for (let j = 0; j < n; j++) vq(c, [P(j, R[q][0]), P(j, R[q + 1][0]), P(j + 1, R[q + 1][0]), P(j + 1, R[q][0])], [R[q][2], R[q + 1][2], R[q + 1][2], R[q][2]], [R[q][1] * a, R[q + 1][1] * a, R[q + 1][1] * a, R[q][1] * a]);
    // level ripples of light lying across it, the way the eye sees water far off
    const to = sub(c.camera(), at), l = Math.hypot(to[0], to[2]) || 1, sd = [-to[2] / l, 0, to[0] / l], up = [to[0] / l, 0, to[2] / l];
    for (let i = 0; i < 4; i++) {
      const v = ((i / 4 + t * 0.006) % 1) * 2 - 1, half = Math.sqrt(Math.max(0, 1 - v * v)) * 0.72, m = add(at, [0, y + 0.004, 0]), w = 0.05 * Math.min(r, 2.4), al = a * (soft ? 0.34 : 0.16) * (1 - v * v);
      const e = s => { const x = s * half * r, z = v * Math.min(r, rz) * 0.8 + 0.02 * Math.sin(s * 5 + t * 0.2 + i); return add(m, add(mul(sd, x), mul(up, z))); };
      const q0 = e(-1), q1 = e(0), q2 = e(1); for (const [A, B, a0, a1] of [[q0, q1, 0, al], [q1, q2, al, 0]]) for (const s of [-1, 1]) vq(c, [A, B, add(B, mul(up, s * w)), add(A, mul(up, s * w))], [soft ? [1, 0.97, 1] : DAWN, soft ? [1, 0.97, 1] : DAWN, DAWN, DAWN], [a0, a1, 0, 0]);
    }
  }
  /** The lie upside down in its pool: every face laid on the ground where the eye would see it in still water, fading at the rim. */
  function reflect(c, boxes, at, r, a, t, rz = r) {
    if (!c.soft() || a <= 0.01) return;
    const eye = c.camera(), g = at[1] + 0.034, h = eye[1] - g; if (h < 0.3) return;
    const lay = p => { const y = Math.max(0, p[1] - at[1]), s = h / (h + y), q = [eye[0] + (p[0] - eye[0]) * s, g, eye[2] + (p[2] - eye[2]) * s]; q[0] += 0.05 * Math.sin(y * 5 + t * 0.22) * Math.min(1, y); return q; };
    const list = boxes.map(b => [dist(b[0], eye), b]).sort((u, v) => v[0] - u[0]);
    const al = q => { const d = Math.hypot((q[0] - at[0]) / r, (q[2] - at[2]) / rz); return a * 0.74 * (1 - smooth(0.55, 0.98, d)); };
    for (const [, b] of list) {
      const k = corners(b), m = k.map(lay), under = [eye[0], 2 * at[1] - eye[1], eye[2]];
      for (const f of FACES) {
        const n = norm(cross(sub(k[f[1]], k[f[0]]), sub(k[f[3]], k[f[0]])));
        if (dot(n, sub(under, k[f[0]])) <= 0) continue;
        const col = mixc(mul(c.lit(n[0], Math.abs(n[1]), n[2], b[3]), 1.15), DAWN, 0.2), A = f.map(j => al(m[j]));
        if (Math.max(...A) < 0.01) continue;
        c.quad(m[f[0]], m[f[1]], m[f[2]], m[f[3]], col, A[0], A[1], A[2], A[3]);
      }
    }
  }
  /** Level sheets of hot air rising off a spot: broad, faint and never still. */
  function heat(c, at, w, h, a, t, col = DAWN, n = 5) {
    if (c.solid() || a <= 0.004) return;
    const to = sub(c.camera(), at), l = Math.hypot(to[0], to[2]) || 1, sd = [-to[2] / l, 0, to[0] / l], up = [0, 1, 0], soft = c.soft();
    for (let i = 0; i < n; i++) {
      const u = (i / n + t * 0.012) % 1, y = h * u, W = w * (1 - 0.35 * u), al = a * Math.sin(Math.PI * u) * (soft ? 0.5 : 0.32), hh = 0.05 + 0.05 * w * (0.6 + 0.4 * hash(5, i)), pts = [], wd = [], ap = [];
      for (let j = 0; j <= 10; j++) { const x = j / 10 * 2 - 1; pts.push(add(at, add(mul(sd, x * W + 0.12 * waver(i, t)), mul(up, y + 0.05 * Math.sin(x * 4 + t * 0.18 + i))))); wd.push(hh); ap.push(al * (1 - x * x)); }
      c.ribbonW(pts, wd, soft ? mixc(col, [1, 1, 1], 0.2) : col, ap);
    }
  }
  /** Belief leaving a lie as it lands: flat level plates of rose thrown out along dir, each at its own height, turning to sand. */
  function land(c, at, dir, t0, t, size = 1, seed = 1) {
    const e = t - t0;
    if (e < 0 || e > 18) return;
    dir = norm([dir[0], 0, dir[2]]);
    const sd = norm(cross(dir, UP));
    if (c.glow()) { flash(c, at, 0.75 * size * (1 + 0.06 * e), mixc(ROSE, [1, 0.8, 0.7], 0.35), 0.85 * Math.max(0, 1 - e / 5)); flash(c, at, 1.5 * size, ROSE, 0.34 * Math.max(0, 1 - e / 12)); }
    if (!c.solid()) for (let i = 0; i < 7; i++) {
      const u = i / 6, y = (u - 0.45) * 1.5 * size, s = (hash(seed, i) - 0.5) * 0.7, go = easeOut(e / 9) * (1.1 + 1.2 * hash(seed, i + 9)) * size, gone = smooth(5, 17, e), w = (0.4 + 0.5 * hash(seed, i + 5)) * size, th = 0.055 * size * (1 - gone * 0.6);
      const m = add(at, add(mul(dir, go), add(mul(sd, s * size + (i % 2 ? 1 : -1) * 0.25 * go), [0, y - 0.01 * e * e * 0.12, 0]))), col = c.soft() ? mixc(ROSE_D, SAND_D, gone) : mixc(ROSE, SAND, gone), al = (c.soft() ? 0.75 : 0.62) * (1 - gone);
      const pts = [-1, -0.5, 0, 0.5, 1].map(x => add(m, add(mul(sd, x * w), mul(dir, -0.35 * x * x * w))));
      c.ribbonW(pts, [0.01, th, th * 1.3, th, 0.01], col, [0, al, al, al, 0]);
    }
    K.chips(c, at, dir, t0, t, DIRT, 6, seed + 3);
  }

  // ---------------------------------------------------------------- a lie
  const BH = 0.155;
  /**
   * How a lie's slices stand (rule 2). o: H its height, n how many slices, side the way they slide, made (ticks since it was
   * begun), from (where it slides out of), b belief, gone (ticks since it was found out, or -1), theirs (seen by a foe).
   */
  function sliceAt(o, t) {
    const n = o.n, amp = o.theirs ? 0 : o.amp == null ? 0.12 : o.amp, side = o.side, b = o.b || 0, gone = o.gone == null ? -1 : o.gone, base = mixc(SAND, ROSE, b), climb = o.climb == null ? 7 : o.climb, slide = o.slide || 6, H = o.H;
    return i => {
      const u = clamp((i + 0.5) / n, 0, 1); let off = [0, 0, 0], open = 0;
      if (o.made != null) {
        const m = clamp((o.made - (o.theirs ? 0 : u * climb)) / slide, 0, 1); if (m <= 0) return null;
        const e = 1 - easeOut(m); open = e;
        off = o.from ? mul(o.from, e) : mul(side, (i % 2 ? 1 : -1) * e * (o.spread || 1));
      }
      const w = b >= 1 ? 0 : smooth(b - 0.1, b + 0.03, u);
      if (amp) off = add(off, mul(side, amp * w * waver(i, t)));
      let shake = amp * w;
      if (gone >= 0) {
        // found out: the slices part, every other one the other way, and fall back into the pool
        const h = hash(17, i), d = Math.max(0, gone - 2 - u * 3), y = u * H, drop = Math.min(y, 0.028 * H * d * d * 0.5), part = easeOut(gone / 9) * (0.35 + 0.75 * h) * (o.part || 1);
        if (drop >= y - 0.02 && gone > 5) return null;
        off = add(off, add(mul(side, (i % 2 ? 1 : -1) * part), [0, -drop, 0])); shake = 1;
      }
      const lit = shake > 0.01 || open > 0.02, col = gone >= 0 && !o.rosy ? mixc(base, SAND, smooth(0, 5, gone)) : base;
      return { o: off, tint: o.theirs ? null : [col, 0.1 * w + 0.22 * open], a: o.theirs ? 0 : c2a(w, open), cap: lit && !o.theirs || gone >= 0 ? [col, 0.5] : null };
    };
  }
  const c2a = (w, open) => 0.02 * w + 0.08 * open;
  /**
   * One lie, start to finish. o: boxes (or kind, pos, yaw, pose), pos, t0 (made), from (the maker's spot, or null: it slides
   * in from both sides), b (belief now), tc (told to come true), tg (found out, or let go), eyes ('yours' or 'theirs'), H, bh, r
   * (its pool), sh (its shadow, once it has one).
   */
  function lie(c, o, t) {
    const e = t - o.t0, gone = o.tg != null && t >= o.tg ? t - o.tg : -1, back = o.back != null && t >= o.back ? t - o.back : -1; if (e < 0 || gone > 30 || back > 11.5) return;
    const theirs = o.eyes === 'theirs', pos = o.pos, tr = o.tc != null && t >= o.tc ? t - o.tc : -1, H = o.H || 1.9, bh = o.bh || BH, boxes = o.boxes || body(o.kind || 'hero', pos, o.yaw || 0, o.pose || STAND), b = tr >= 0 ? 1 : clamp(o.b || 0, 0, 1), r = o.r || 1.05, rz = o.rz || r;
    const here = smooth(0, 7, e) * (gone < 0 ? 1 : 1 - smooth(12, 28, gone)) * (back < 0 ? 1 : 1 - smooth(0, 11, back)), side = o.side || (() => { const d = sub(c.camera(), pos), l = Math.hypot(d[0], d[2]) || 1; return [-d[2] / l, 0, d[0] / l]; })();
    if (!theirs || gone >= 0) {
      const k = theirs ? 0.6 * smooth(0, 4, gone) : 1;
      pool(c, pos, r * (0.4 + 0.6 * here) * (gone > 0 ? 1 + 0.03 * gone : 1), here * k, t, b * (gone < 0 ? 1 : 1 - smooth(0, 9, gone)), rz * (0.4 + 0.6 * here) * (gone > 0 ? 1 + 0.03 * gone : 1), o.lay || 0);
      if (gone < 4 && !theirs) reflect(c, boxes, pos, r * here, smooth(4, 12, e) * (gone < 0 ? 1 : 1 - gone / 4), t, rz * here);
    }
    if (tr >= 0) shadow(c, pos, (o.sh || 0.62) * (2.2 - 1.2 * smooth(0, 7, tr)), smooth(0, 6, tr) * (gone < 0 ? 1 : 1 - smooth(0, 5, gone)));
    const at = sliceAt({ H, n: Math.max(1, Math.round(H / bh)), side, made: back >= 0 ? 15 - back * 1.3 : o.whole ? null : e, from: o.from ? sub(o.from, pos) : null, b, gone, theirs, amp: o.amp, climb: o.climb, slide: o.slide, spread: o.spread, part: o.part, rosy: o.tc != null }, t);
    cut(c, boxes, { bh, y0: o.y0 == null ? pos[1] : o.y0, at, map: o.map, mirror: o.mirror });
    // the line belief has climbed to
    if (!theirs && c.glow() && b > 0.02 && b < 1 && gone < 0 && !o.noline) lightUp(c, boxes, H, ROSE, u => 0.55 * Math.exp(-(((u - b) / 0.06) ** 2)), pos[1], o.map);
    // the word is said: rose runs up it, and out
    if (tr >= 0 && tr < 12) lightUp(c, boxes, H, ROSE, u => 0.6 * Math.exp(-(((u * 9 - tr * 1.6 + 1) / 1.6) ** 2)) + 0.14 * fade(tr, 12, 1, 8), pos[1], o.map);
  }
  /** A false wall or house as you and your friends see it: you look through it, its slices waver above the line of belief. */
  function glassLie(c, boxes, pos, H, t, b, o = {}) {
    const bh = o.bh || 0.34, n = Math.round(H / bh), d = sub(c.camera(), pos), l = Math.hypot(d[0], d[2]) || 1, side = o.side || [-d[2] / l, 0, d[0] / l], k = o.k == null ? 1 : o.k, base = mixc(SAND, ROSE, b);
    if (o.r) pool(c, pos, o.r, (o.pa || 0.85) * k, t, b, o.rz, o.lay || 0);
    if (c.solid()) return;
    cut(c, boxes, { bh, y0: pos[1], at: i => { const u = (i + 0.5) / n, w = b >= 1 ? 0 : smooth(b - 0.12, b + 0.04, u); let off = mul(side, 0.16 * w * waver(i, t)); if (o.made != null) { const m = clamp((o.made - u * 8) / 7, 0, 1); if (m <= 0) return null; off = add(off, mul(o.from || side, (o.from ? 1 : i % 2 ? 2 : -2) * (1 - easeOut(m)))); } return { ghost: true, o: off, a: (c.soft() ? o.a || 0.42 : 0.012) * k, tint: [c.soft() ? mixc(DAWN, base, 0.35) : base, c.soft() ? o.tint == null ? 0.2 : o.tint : 1], cap: c.glow() ? [base, (0.03 + 0.12 * w) * (o.dim || 1) * k] : null }; } });
    if (c.glow() && b > 0.02 && b < 1 && o.span) { const y = pos[1] + b * H; c.line(add(o.span[0], [0, y, 0]), add(o.span[1], [0, y, 0]), 0.07, ROSE, 0.5 * k, 0.5 * k); }
  }
  /** Someone half out of sight (you, bent away for a second, or Only Light): every other slice, see-through. k: how far gone. */
  function faint(c, kind, pos, yaw, pose, k, t, o = {}) {
    const boxes = o.boxes || body(kind, pos, yaw, pose), n = 12, d = sub(c.camera(), pos), l = Math.hypot(d[0], d[2]) || 1, side = [-d[2] / l, 0, d[0] / l];
    if (k <= 0.01) { real(c, boxes); return; }
    if (c.solid()) return;
    cut(c, boxes, { bh: BH, y0: pos[1], at: i => ({ ghost: true, o: mul(side, 0.16 * k * waver(i, t * 1.4)), a: (c.soft() ? mixN(1, o.a == null ? 0.5 : o.a, k) : 0.02 * k) * (i % 2 ? 1 : 1 - 0.66 * k), tint: [c.soft() ? DAWN : o.col || DAWN, (c.soft() ? 0.3 : 1) * k], cap: c.glow() ? [o.col || DAWN, 0.07 * k] : null }) });
  }

  /** One level slit of light, always lying flat across the view: how a lie on its way, or a look, is drawn. */
  function slit(c, p, w, th, col, a) { if (a <= 0.004) return; const d = sub(c.camera(), p), l = Math.hypot(d[0], d[2]) || 1, s = [-d[2] / l * w, 0, d[0] / l * w]; c.ribbonW([sub(p, s), p, add(p, s)], [0.01, th, 0.01], col, [0, a, 0]); }
  /** The same boxes k times the size, about a spot. */
  const scaled = (boxes, at, k) => boxes.map(b => [add(at, mul(sub(b[0], at), k)), mul(b[1], k), b[2], b[3]]);
  /** Boxes turned about a spot by a matrix (a wall falling over). */
  const turned = (boxes, at, M) => boxes.map(b => [add(at, mv(M, sub(b[0], at))), b[1], mm(M, b[2]), b[3]]);
  /** Belief thrown straight up: torn level plates of rose, stacked, climbing and parting, turning to sand. */
  function rise(c, at, r, h, t0, t) {
    const e = t - t0; if (c.solid() || e < 0 || e > 20) return;
    if (c.glow()) flash(c, add(at, [0, 0.4, 0]), r * 1.3, ROSE, 0.7 * (1 - e / 8));
    for (let i = 0; i < 7; i++) {
      const u = i / 6, y = 0.1 + h * u * easeOut(clamp(e / 11, 0, 1)), k = clamp((e - i * 0.6) / 10, 0, 1); if (k <= 0) continue;
      const R = r * (0.35 + 0.65 * easeOut(k)) * (1 - 0.3 * u), col = c.soft() ? mixc(ROSE_D, SAND_D, k) : mixc(ROSE, SAND, k), al = (c.soft() ? 0.75 : 0.65) * (1 - smooth(8, 20, e));
      for (let j = 0; j < 3; j++) { const a0 = hash(51 + i, j) * TAU + j * 2.1, half = (0.3 + 0.35 * hash(52 + i, j)) * (1 - 0.3 * k), rr = R * (0.8 + 0.4 * hash(53 + i, j)), w = 0.1 * Math.min(1.6, 0.6 + 0.4 * r) * (1 - 0.45 * k), P = [], W = [], A = []; for (let q = 0; q <= 6; q++) { const v = q / 3 - 1, an = a0 + v * half; P.push(add(at, [Math.cos(an) * rr, y, Math.sin(an) * rr])); W.push(0.01 + w * (1 - v * v)); A.push(al * (1 - v * v)); } c.ribbonW(P, W, col, A); }
    }
    K.chips(c, add(at, [0, 0.1, 0]), UP, t0, t, DIRT, 9, 5);
  }
  /** Boxes thrown out from a middle, each turning, then thinned to nothing: a false thing that came true and has had its blow. */
  function burst(boxes, mid, e, o = {}) {
    boxes = boxes.flatMap(b => { const n = Math.round(b[1][0]), m = Math.round(b[1][2]); if (n < 2 && m < 2) return [b]; const out = []; for (let i = 0; i < Math.max(1, n); i++) for (let j = 0; j < Math.max(1, m); j++) out.push([add(b[0], mv(b[2], [n > 1 ? ((i + 0.5) / n * 2 - 1) * b[1][0] : 0, 0, m > 1 ? ((j + 0.5) / m * 2 - 1) * b[1][2] : 0])), [n > 1 ? b[1][0] / n : b[1][0], b[1][1], m > 1 ? b[1][2] / m : b[1][2]], b[2], b[3]]); return out; });
    const far = o.far || 2.4, end = o.end || 16;
    return boxes.map((b, i) => { const d = sub(b[0], mid), l = Math.hypot(d[0], d[2]) || 1, k = easeOut(clamp(e / 11, 0, 1)), h = hash(31, i), s = 1 - smooth(end * 0.5, end, e), q = [b[0][0] + d[0] / l * k * far * (0.5 + h), Math.max(b[1][1] * s, b[0][1] + (o.up || 1.1) * k * (0.4 + h) - 0.022 * e * e * (0.7 + 0.5 * h)), b[0][2] + d[2] / l * k * far * (0.5 + h)]; return s < 0.03 ? null : [q, mul(b[1], s), mm(mm(rotY(e * 0.12 * (h - 0.5)), rotZ(e * 0.16 * (hash(32, i) - 0.5))), b[2]), b[3]]; }).filter(Boolean);
  }

  // ---------------------------------------------------------------- bodies
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble'];
  const mixPose = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = mixN(a[x] || 0, b[x] || 0, k); if (a.armour || b.armour) r.armour = a.armour || b.armour; return r; };
  /** Poses in turn: [[tick, pose], ...], eased from one to the next. */
  const act = (t, keys) => { let p = keys[0][1]; for (let i = 0; i + 1 < keys.length; i++) { const [t0, a] = keys[i], [t1, b] = keys[i + 1]; if (t >= t0) p = mixPose(a, b, smooth(t0, t1, t)); } return p; };
  // The four families: the show (open hands), the look (the head goes the wrong way), the switch (small and quick), the clap.
  const STAND = { raiseR: 0.1, raiseL: -0.04, spreadR: 0.12, spreadL: 0.1, legR: 0.1, legL: -0.12, lean: -0.03 };
  const SHOW = { raiseR: 1.5, raiseL: -0.35, spreadR: 0.75, spreadL: 0.45, lean: -0.1, legR: 0.2, legL: -0.24, headPitch: 0.06 };
  const SWEEP = { raiseR: 1.35, raiseL: 0.3, spreadR: -0.5, spreadL: 0.5, lean: 0.12, legR: 0.28, legL: -0.2 };
  const WIDE = { raiseR: 1.35, raiseL: 1.35, spreadR: 0.95, spreadL: 0.95, lean: -0.12, legR: 0.18, legL: -0.18, headPitch: -0.05 };
  const CLAP = { raiseR: 1.42, raiseL: 1.42, spreadR: -0.42, spreadL: -0.42, lean: 0.14, legR: 0.24, legL: -0.2, headPitch: 0.08 };
  const KNEEL = { raiseR: 0.7, raiseL: 0.2, spreadR: 0.3, spreadL: 0.2, lean: 0.75, legR: 0.9, legL: -0.75, headPitch: 0.25 };
  const DUCK = { raiseR: 0.4, raiseL: -0.5, spreadR: 0.3, spreadL: 0.4, lean: 0.5, legR: 0.6, legL: -0.5, headPitch: -0.3 };
  const CUT0 = { raiseR: 2.6, raiseL: 0.5, spreadR: 0.3, spreadL: 0.3, lean: -0.16, legR: -0.3, legL: 0.3 }, CUT1 = { raiseR: 0.5, raiseL: -0.5, spreadR: -0.3, spreadL: 0.4, lean: 0.42, legR: 0.55, legL: -0.45, headPitch: -0.2 };
  /** A clap at tick tc: hands out wide before it, together on it. */
  const clap = (t, tc, base = STAND) => t < tc - 9 || t > tc + 14 ? base : act(t, [[tc - 9, base], [tc - 3, WIDE], [tc, CLAP], [tc + 5, CLAP], [tc + 14, base]]);
  /** What the clap itself looks like: level dashes of rose thrown forward from between the hands. */
  function clapped(c, pos, yaw, tc, t, y = 1.32) { const e = t - tc; if (c.solid() || e < 0 || e > 13) return; const p = add(pos, add(mul(fwd(yaw), 0.58), [0, y, 0])); flash(c, p, 0.5, ROSE, 0.8 * (1 - e / 6)); for (let i = 0; i < 2; i++) struck(c, add(p, mul(fwd(yaw), (0.1 + 0.05 * e) * (1 + i))), fwd(yaw), e - i * 2, i ? SAND : ROSE, 1.25 - 0.35 * i); }
  const walking = (s, k = 1) => { const p = Math.sin(s * 2.6); return { raiseR: -0.45 * p * k, raiseL: 0.45 * p * k, spreadR: 0.08, spreadL: 0.08, legR: 0.62 * p * k, legL: -0.62 * p * k, lean: 0.06 * k }; };
  const running = s => { const p = Math.sin(s * 1.75); return { raiseR: -1.0 * p + 0.3, raiseL: 1.0 * p + 0.3, spreadR: 0.12, spreadL: 0.12, legR: 1.0 * p, legL: -1.0 * p, lean: 0.3, headPitch: -0.2 }; };
  /** You, real: a body with a shadow, and n shimmers (slices that never quite line up; o.t for the time they waver by). */
  function you(c, pos, yaw, pose, t, n = 3, o = {}) {
    const g = o.ground == null ? 0 : o.ground; shadow(c, [pos[0], g, pos[2]], 0.62 * (1 - clamp((pos[1] - g) / 9, 0, 0.6)), (o.sh == null ? 1 : o.sh) * (1 - clamp((pos[1] - g) / 6, 0, 0.75)));
    const boxes = body(o.kind || 'hero', pos, yaw, pose), d = sub(c.camera(), pos), l = Math.hypot(d[0], d[2]) || 1, side = [-d[2] / l, 0, d[0] / l];
    if (n <= 0.02 || o.plain) { real(c, boxes); return; }
    // which slices: spread from the shins to the crown, the first three at shin, waist and brow
    const ORDER = [1, 6, 11, 4, 9, 2, 7, 10, 3], w = {};
    ORDER.forEach((x, j) => { w[x] = clamp(n - j, 0, 1); });
    cut(c, boxes, { bh: BH, y0: pos[1], at: i => { const k = w[i] || 0; return { o: k ? mul(side, (n > 5 ? 0.08 : 0.105) * k * waver(i * 1.3 + 2, t * 1.15)) : null, a: k ? 0.05 * k : 0, tint: k ? [SAND, (n > 5 ? 0.13 : 0.2) * k] : null, cap: k > 0.05 ? [c.solid() ? SAND_D : SAND, 0.3 * k] : null }; } });
  }
  /** A friend: real, with a shadow. */
  function pal(c, pos, yaw, pose, o = {}) { shadow(c, pos, 0.62, 1); K.figure(c, 'ally', pos, yaw, pose); if (o.bow) bowOf(c, pos, yaw, pose); }
  function bowOf(c, pos, yaw, pose) { if (!c.solid()) return; const h = K.hand(pos, yaw, pose, -1), M = mm(rotY(-yaw), I3), W = rgb(0x6b4a28); for (const s of [-1, 1]) c.boxM(add(h, mv(M, [-0.06, 0.28 * s, 0])), [0.03, 0.26, 0.03], mm(M, rotZ(0.28 * s)), W, 1); }
  /**
   * A foe, real, with a shadow. o: hits [[tick, push, falls]] along o.dir; swings [ticks]; trips [[tick, dir, how far]]: it goes
   * through a lie and stumbles out of the far side; walk; cower (0 to 1); kind; pose. Returns where it is.
   */
  function foe(c, at, yaw, t, o = {}) {
    const back = o.dir || fwd(yaw + Math.PI), way = dot(back, fwd(yaw)) >= 0 ? 1 : -1;
    let off = 0, tumble = 0, hurt = 0, lift = 0, still = false, trip = 0, extra = {}, p = at;
    for (const [t1, d, far] of o.trips || []) { const k = clamp((t - t1) / 9, 0, 1); if (t < t1) continue; p = add(p, mul(d, easeOut(k) * far)); trip = Math.max(trip, bump(t, t1 - 1, t1 + 3, t1 + 20, t1 + 28)); still = still || t < t1 + 26; }
    for (const [t1, push, falls] of o.hits || []) {
      if (t < t1) continue;
      still = true;
      const k = easeOut(clamp((t - t1) / (o.over || 13), 0, 1));
      off += push * k; hurt = Math.max(hurt, fade(t - t1, 8, 0.5, 6));
      if (falls) { tumble = way * 1.45 * k; lift = (o.lift || 0.45) * Math.sin(Math.PI * k); } else tumble += way * 0.22 * fade(t - t1, 7, 1, 6);
    }
    p = add(add(p, mul(back, off)), [0, lift, 0]);
    const sw = (o.swings || []).reduce((m, x) => Math.max(m, t < x ? smooth(x - 8, x - 1, t) : 1 - smooth(x, x + 5, t)), 0), dn = (o.swings || []).reduce((m, x) => Math.max(m, fade(t - x, 7, 1, 5)), 0), cw = o.cower || 0;
    const w = o.walk && !still ? 0.5 * Math.sin(t * 0.5 + (o.seed || 0)) * (o.walk === true ? 1 : o.walk) : 0, z = o.kind == null || o.kind === 'zombie';
    if (trip) extra = { lean: 0.75 * trip, raiseR: 1.9 * trip + 0.5 * Math.sin(t * 0.7) * trip, raiseL: 1.5 * trip - 0.5 * Math.sin(t * 0.7) * trip, spreadR: 0.8 * trip, spreadL: 0.8 * trip, legR: 0.7 * Math.sin(t * 0.55) * trip, legL: -0.6 * Math.sin(t * 0.55) * trip };
    const pose = Object.assign({ raiseR: (z ? 1.45 : 0.3) + (z ? 1.1 : 1.6) * sw - 0.7 * dn, raiseL: (z ? 1.4 : 0.2) + (z ? 1.0 : 0) * sw - 0.7 * dn * (z ? 1 : 0), lean: 0.25 * dn - 0.1 * sw, legR: w, legL: -w }, o.pose || {}, trip > 0.02 ? extra : {}, { hurt, armour: o.armour });
    if (cw > 0.01) Object.assign(pose, mixPose(pose, { raiseR: 2.35, raiseL: 2.35, spreadR: -0.35, spreadL: -0.35, lean: -0.32, legR: 0.4, legL: -0.4, headPitch: -0.45 }, cw), { hurt, armour: o.armour });
    pose.tumble = (o.pose && o.pose.tumble || 0) + tumble;
    if (!o.noshadow) shadow(c, p, 0.62 + 0.25 * Math.abs(Math.sin(pose.tumble)), 1 - clamp((p[1] - (o.gy || 0)) / 6, 0, 0.8), o.gy || 0);
    if (o.hide) return p;
    if (o.as) { const bx = body(o.as.kind, p, yaw, pose), s = o.as; cut(c, bx, { bh: BH, y0: p[1], at: s.at }); } else K.figure(c, o.kind || 'zombie', p, yaw, pose);
    return p;
  }
  const walkTo = (a, b, t0, t1, t) => lerp(a, b, clamp((t - t0) / (t1 - t0), 0, 1));

  // ---------------------------------------------------------------- places, as boxes
  const cube = (x, y, z, col, seed = 0) => { const k = 0.9 + 0.16 * hash(seed + x * 31 | 0, (y * 7 + z * 17) | 0); return [[x, y, z], [0.5, 0.5, 0.5], I3, mul(col, k)]; };
  /** A wall w wide and h high through at, facing yaw, block by block; pick(i, j) gives a block's colour or null for a gap. */
  function wallOf(at, yaw, w, h, pick, thick = 0.5) {
    const B = [], s = [-Math.sin(yaw), 0, Math.cos(yaw)], M = rotY(-yaw);
    for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) { const col = pick(i, j); if (col) B.push([add(at, add(mul(s, i - (w - 1) / 2), [0, j + 0.5, 0])), [thick, 0.5, 0.5], M, mul(col, 0.88 + 0.18 * hash(i * 13 + 5, j * 7 + 1))]); }
    return B;
  }
  const stonework = (i, j) => (hash(i + 3, j + 11) > 0.72 ? COBBLE : STONE);
  /** A small house: plank walls on log corners, a door, windows and a red roof. at: the middle of its floor; w along x, d along z. */
  function houseOf(at, w = 5, d = 5, h = 3, o = {}) {
    const B = [], hw = (w - 1) / 2, hd = (d - 1) / 2, put = (x, y, z, col, half) => B.push([add(at, [x, y, z]), half || [0.5, 0.5, 0.5], I3, mul(col, 0.9 + 0.15 * hash((x * 31 + z * 7) | 0, (y * 5) | 0))]);
    for (let x = -hw; x <= hw; x++) for (let z = -hd; z <= hd; z++) if (Math.abs(x) === hw || Math.abs(z) === hd) for (let y = 0; y < h; y++) {
      const corner = Math.abs(x) === hw && Math.abs(z) === hd, front = z === -hd, door = front && x === 0 && y < 2, win = !corner && y === 1 && !door && (Math.abs(x) === hw ? z === 0 : Math.abs(x) === (w > 5 ? 2 : 1));
      if (door) put(x, y + 0.5, z + 0.3, mul(LOG, 1.1), [0.45, 0.5, 0.1]); else put(x, y + 0.5, z, corner ? LOG : win ? o.lit ? [1, 0.8, 0.42] : GLASS : y === 0 && o.stone !== false ? COBBLE : PLANK);
    }
    const col = o.roof || THATCH; for (let k = 0; k <= Math.ceil(hd) ; k++) { const z = hd + 0.6 - k; if (z < -0.2) break; for (const s of z < 0.3 ? [1] : [1, -1]) B.push([add(at, [0, h + 0.3 + k * 0.72, s * Math.max(0, z)]), [w / 2 + 0.35, 0.38, z < 0.3 ? 0.55 : 0.56], I3, mul(col, 1 - 0.05 * k)]); if (k < hd) for (const s of [1, -1]) B.push([add(at, [s * hw, h + 0.3 + k * 0.72, 0]), [0.4, 0.38, Math.max(0.2, hd - k)], I3, PLANK]); }
    if (o.chimney !== false) B.push([add(at, [hw - 0.8, h + 1.7, hd - 1]), [0.4, 1.1, 0.4], I3, COBBLE]);
    return B;
  }
  const treeOf = (x, z, h = 3.4, s = 1) => [[[x, h / 2, z], [0.28 * s, h / 2, 0.28 * s], I3, LOG], [[x, h + 0.4, z], [1.3 * s, 0.8, 1.3 * s], I3, LEAF], [[x, h + 1.5, z], [0.8 * s, 0.5, 0.8 * s], I3, mul(LEAF, 1.12)]];
  const flat = (c, x0, x1, z0, z1, col, y = 0.012) => { if (c.solid()) for (let x = x0; x < x1; x++) for (let z = z0; z < z1; z++) c.litFace([x, y, z], [x, y, z + 1], [x + 1, y, z + 1], [x + 1, y, z], mul(col, 0.88 + 0.18 * hash(x * 13 + 5, z * 29 + 1)), 1); };

  // ---------------------------------------------------------------- the things that aren't there, as boxes. Never a person
  /**
   * A body built from parts about joints, in the vanilla models' pixels (x forward, y up, z right), s times the size.
   * f gets put(M, pivot, centre from the pivot, half size, colour). o: tip (a matrix for the whole body) about o.mid.
   */
  function rig(pos, yaw, s, f, o = {}) {
    const B = [], u = s / 16, Y = rotY(-yaw), W = o.tip ? mm(Y, o.tip) : Y, mid = o.mid || [0, 0, 0];
    f((M, piv, at, half, col) => { const l = add(piv, mv(M, at)), q = o.tip ? add(mv(o.tip, sub(l, mid)), mid) : l; B.push([add(pos, mul(mv(Y, q), u)), mul(half, u), mm(W, M), col]); });
    return B;
  }
  const NOSE = rgb(0x15110f), TOOTH = [0.96, 0.93, 0.86];
  /** A wolf. o: s size, run (a phase, or null) and gait (how much of a run, 0 to 1), crouch (0 to 1: head low, hackles up), jaw (0 to 1), head (up), tip (pitch), curl (lying down). */
  function wolfOf(pos, yaw, o = {}) {
    const G = rgb(0x8d8a89), PALE = rgb(0xc4beb6), D = rgb(0x5b5757), MUZ = rgb(0xab937c), EYE = rgb(0xd8452a), p = o.run == null ? 0 : Math.sin(o.run), q = o.run == null ? 0 : Math.sin(o.run + 2.1), cr = o.crouch || 0, jaw = o.jaw || 0, cu = o.curl || 0, y = -2.4 * cr - 5.6 * cu, gt = o.run == null ? 0 : o.gait == null ? 1 : o.gait;
    return rig(pos, yaw, o.s || 1.4, put => {
      const T = rotZ(-0.13 * cr);
      put(T, [0, 11.5 + y, 0], [-3.4, 0.4, 0], [5, 3, 3], G); put(T, [0, 11.5 + y, 0], [-3.6, 3.2, 0], [4.8, 0.5, 1.7], D); put(T, [0, 11.5 + y, 0], [3.2, 0.5, 0], [3.2, 3.7, 4], PALE); put(T, [0, 11.5 + y, 0], [3.0, 3.9, 0], [3.0, 0.7, 2.4], D);
      if (cr > 0.05) for (let i = 0; i < 5; i++) put(mm(T, rotZ(0.5)), [0, 11.5 + y, 0], [5 - i * 2.4, 4.0 - 2.3 + i * 1.05, 0], [0.35, 1.2 * cr, 0.8], D);
      for (const sd of [1, -1]) {
        const f = mixN(0.42 * cr + 1.4 * cu, (sd > 0 ? 0.95 : 0.8) * p + 0.1, gt), b = mixN(-0.3 * cr + 1.35 * cu, -(sd > 0 ? 0.85 : 1) * q - 0.05, gt), fy = 8.6 + y * mixN(1, 0.4, gt), k = clamp(fy / 8, 0.6, 1);
        put(rotZ(f), [4.6, fy, sd * 2.1], [0, -4 * k, 0], [1.05, 4.2 * k, 1.05], G); put(rotZ(f), [4.6, fy, sd * 2.1], [0.35, -7.6 * k, 0], [1.4, 0.7, 1.15], PALE);
        put(rotZ(b), [-6.8, fy, sd * 2.0], [0, -4 * k, 0], [1.05, 4.2 * k, 1.05], G); put(rotZ(b), [-6.6, fy, sd * 2.0], [0.2, -1.2, 0], [1.6, 2.2, 1.2], G); put(rotZ(b), [-6.8, fy, sd * 2.0], [0.35, -7.6 * k, 0], [1.4, 0.7, 1.15], PALE);
      }
      const H = rotZ((o.head || 0) - 0.12 * cr), N = [6.4, 13.2 + y - 2.2 * cr - 0.6 * cu, 0], J = mm(H, rotZ(-0.75 * jaw));
      put(H, N, [1.4, 0, 0], [2.3, 3, 3.1], G); put(H, N, [1.5, -1.6, 0], [2.4, 1.3, 3.2], PALE); put(H, N, [5.2, -0.5, 0], [2.0, 1.05, 1.5], MUZ); put(H, N, [7.2, 0.1, 0], [0.35, 0.6, 0.8], NOSE);
      const hinge = add(N, mv(H, [3.2, -1.6, 0])); put(J, hinge, [1.7, -0.45, 0], [1.75, 0.5, 1.25], MUZ);
      if (jaw > 0.05 || cr > 0.3) { for (const [x, z] of [[6.6, 1.1], [6.6, -1.1], [5.2, 1.35], [5.2, -1.35]]) put(H, N, [x, -1.95, z], [0.28, 0.75, 0.28], TOOTH); for (const z of [0.9, -0.9]) put(J, hinge, [2.9, 0.35, z], [0.28, 0.6, 0.28], TOOTH); }
      for (const sd of [1, -1]) { put(H, N, [3.75, 0.9, sd * 1.85], [0.12, 0.55, 0.75], EYE); put(H, N, [3.8, 0.9, sd * 1.6], [0.12, 0.35, 0.3], NOSE); put(mm(H, rotZ(0.55 * cr)), add(N, mv(H, [0.3, 3, sd * 2])), [0, 0.9, 0], [0.6, 1.3, 1], D); }
      put(rotZ(mixN(0.5 - 0.35 * cr + 0.9 * cu, 0.12 + 0.12 * p, gt)), [-8, 12.6 + y, 0], [-4, 0, 0], [4, 1.1, 1.1], G); put(rotZ(mixN(0.5 - 0.35 * cr + 0.9 * cu, 0.12 + 0.12 * p, gt)), [-8, 12.6 + y, 0], [-8, 0, 0], [1.3, 1.15, 1.15], PALE);
    }, { tip: o.tip ? rotZ(o.tip) : null, mid: [0, 9, 0] });
  }
  /** Cattle: long horns, no two the same colour. o: run (a phase), seed, s, low (head down, 0 to 1), tip. */
  function bullOf(pos, yaw, o = {}) {
    const C = [rgb(0x5a3a24), rgb(0x2b2320), rgb(0x9a6a3c), rgb(0x7a4a2c), rgb(0xb9a78c)][(o.seed || 0) % 5], W = rgb(0xd9d2c6), M = rgb(0x9c7f73), HN = rgb(0xe6dcc4), p = o.run == null ? 0 : Math.sin(o.run), q = o.run == null ? 0 : Math.sin(o.run + 2.3), low = o.low || 0;
    return rig(pos, yaw, o.s || 1.15, put => {
      put(I3, [0, 17, 0], [0, 0, 0], [9, 5.2, 5.6], C); put(I3, [0, 17, 0], [5.4, 1.6, 0], [4, 5, 5], C); if ((o.seed || 0) % 2 === 0) { put(I3, [0, 17, 0], [-2.5, -0.6, 0], [3.4, 3.8, 5.7], W); }
      for (const sd of [1, -1]) { put(rotZ(0.95 * p * (sd > 0 ? 1 : 0.85)), [6.4, 13, sd * 3.6], [0, -6.2, 0], [1.9, 6.6, 1.9], C); put(rotZ(0.95 * p * (sd > 0 ? 1 : 0.85)), [6.4, 13, sd * 3.6], [0, -12, 0], [2, 0.9, 2], NOSE); put(rotZ(-0.95 * q * (sd > 0 ? 0.85 : 1)), [-7, 13, sd * 3.6], [0, -6.2, 0], [1.9, 6.6, 1.9], C); put(rotZ(-0.95 * q * (sd > 0 ? 0.85 : 1)), [-7, 13, sd * 3.6], [0, -12, 0], [2, 0.9, 2], NOSE); }
      const H = rotZ(-0.25 - 0.75 * low), N = [9.5, 20 - 3 * low, 0];
      put(H, N, [2.6, 0, 0], [3.4, 3.8, 3.8], C); put(H, N, [6.4, -1.2, 0], [1.1, 2.3, 2.9], M); put(H, N, [4.4, 1.8, 0], [1.7, 1.2, 2.4], W);
      for (const sd of [1, -1]) { put(H, N, [7.5, -0.9, sd * 1.3], [0.12, 0.45, 0.45], NOSE); put(H, N, [6.05, 1.1, sd * 3], [0.12, 0.6, 0.6], NOSE); put(H, N, [1.8, 3.4, sd * 5.4], [0.8, 0.8, 2.2], HN); put(H, N, [2.6, 4.9, sd * 7.3], [0.75, 2.0, 0.75], HN); put(H, N, [1.2, 1.4, sd * 4.6], [0.5, 0.8, 1.2], C); }
      put(rotZ(0.5 + 0.3 * p), [-9, 21, 0], [0, -5, 0], [0.55, 5, 0.55], C); put(rotZ(0.5 + 0.3 * p), [-9, 21, 0], [0, -10.5, 0], [0.9, 1.4, 0.9], NOSE);
    }, { tip: o.tip ? rotZ(o.tip) : null, mid: [0, 14, 0] });
  }
  /** Something with wings, as wide as a house: a bald head, a hooked beak and very long feathers. flap: the wings' angle; claws: 0 to 1. */
  function wingsOf(pos, yaw, o = {}) {
    const F0 = rgb(0x2f2620), F1 = rgb(0x47392e), R = rgb(0xd8cdbb), SK = rgb(0xb5705f), BK = rgb(0xcaa65a), a = o.flap || 0, cl = o.claws || 0;
    return rig(pos, yaw, o.s || 2.3, put => {
      put(I3, [0, 0, 0], [-1, 0, 0], [6, 2.6, 2.9], F0); put(I3, [0, 0, 0], [5.4, 0.7, 0], [1.4, 2.2, 2.5], R);
      const H = rotZ(-0.35); put(H, [6.4, 1.6, 0], [1.8, 0, 0], [2, 1.0, 1.0], SK); put(H, [6.4, 1.6, 0], [4.4, 0.4, 0], [1.4, 1.3, 1.3], SK); put(H, [6.4, 1.6, 0], [6.6, 0.1, 0], [1.2, 0.6, 0.6], BK); put(H, [6.4, 1.6, 0], [7.7, -0.6, 0], [0.4, 0.8, 0.5], BK); for (const sd of [1, -1]) put(H, [6.4, 1.6, 0], [5, 0.8, sd * 1.32], [0.35, 0.35, 0.08], NOSE);
      for (const sd of [1, -1]) {
        const A = rotX(-sd * a), end = add([0, 1.4, sd * 2.4], mv(A, [0, 0, sd * 13])), B = rotX(-sd * a * 0.35);
        put(A, [0, 1.4, sd * 2.4], [1.8, 0.2, sd * 6.5], [1.5, 0.75, 6.8], F1); put(A, [0, 1.4, sd * 2.4], [-2.6, 0, sd * 6.5], [3.4, 0.35, 6.6], F0);
        put(B, end, [1.2, 0.2, sd * 3], [1.5, 0.6, 3.2], F1); put(B, end, [-2, 0, sd * 3], [2.6, 0.32, 3.2], F0);
        for (let i = 0; i < 5; i++) put(mm(B, rotY(-sd * (0.12 + 0.2 * i) + sd * 0.1)), add(end, mv(B, [2 - i * 1.25, 0, sd * 5.4])), [0, 0, sd * (3.6 - 0.35 * i)], [0.5, 0.2, 3.7 - 0.35 * i], F0);
        put(rotZ(-0.9 + 1.5 * cl), [-1, -2, sd * 1.5], [0, -1.9, 0], [0.5, 2, 0.5], BK); for (const z of [-0.8, 0, 0.8]) put(rotZ(-0.9 + 1.5 * cl), [-1, -2, sd * 1.5], [0.7, -4.0, z], [0.95, 0.35, 0.28], NOSE);
      }
      for (const z of [-1.6, 0, 1.6]) put(rotY(z * 0.09), [-6.6, 0, 0], [-3.6, 0, z], [3.6, 0.25, 0.9], z ? F0 : F1);
    }, { tip: o.tip ? rotZ(o.tip) : o.roll ? rotX(o.roll) : null, mid: [0, 0, 0] });
  }
  /** A snake wound round an arm that runs from a to b, its head reared up off the hand and looking at face. */
  function snakeOn(a, b, face, t, o = {}) {
    const B = [], d = sub(b, a), ax = basis(d), GR = rgb(0x5a8a3a), DK = rgb(0x3f6a2c), YE = rgb(0xd2b94e), n = 40, up = [0, 1, 0], to = norm([face[0] - b[0], 0, face[2] - b[2]]), off = add(b, mul(to, -0.1));
    const at = u => (u < 0.62 ? on(add(a, mul(d, 0.22 + 0.78 * u / 0.62)), ax, u * 21 + t * 0.1, 0.155) : (v => add(off, add(mul(to, -0.2 * Math.sin(v * 2.6) + 0.16 * v * v * (0.8 + 0.4 * Math.sin(t * 0.3))), add(mul(up, 0.12 + 0.66 * v), [0, 0.02 * Math.sin(t * 0.5), 0.06 * Math.sin(t * 0.35 + v * 4)]))))((u - 0.62) / 0.38));
    for (let i = 0; i < n; i++) { const p = at(i / n), q = at((i + 1) / n), l = dist(p, q), r = 0.03 + 0.032 * Math.sin(Math.PI * clamp((i + 4) / (n + 6), 0, 1)); B.push([lerp(p, q, 0.5), [l * 0.66, r, r], K.along(sub(q, p)), i % 5 === 2 ? YE : i % 2 ? GR : DK]); }
    const h = at(1), g = norm(sub(face, h)), M = K.along(g), J = o.jaw == null ? 0.5 + 0.5 * Math.sin(t * 0.5) : o.jaw; B.push([add(h, add(mul(g, 0.1), [0, 0.04, 0])), [0.15, 0.045, 0.1], mm(M, rotZ(0.35 * J)), GR], [add(h, add(mul(g, 0.08), [0, -0.045 - 0.035 * J, 0])), [0.13, 0.022, 0.08], mm(M, rotZ(-0.5 * J)), YE], [add(h, add(mul(g, 0.32), [0, -0.01, 0])), [0.09, 0.01, 0.014], M, rgb(0xc02a35)], [add(h, add(mul(g, 0.02), [0, 0.02, 0])), [0.05, 0.09, 0.13], M, DK]);
    return B;
  }
  /** The giant in the story: iron-shod boots, patched trousers, a belt you could moor a boat with, a beard like a hedge. 40 pixels to the crown of its hat. */
  const GIANT = 40;
  function giantOf(pos, yaw, k, p = {}) {
    const BT = rgb(0x4b3222), SOLE = rgb(0x241a14), IR = rgb(0x8d9096), TR = rgb(0x59643a), PT = rgb(0x9a5a34), CT = rgb(0x6d3a2c), SH = rgb(0xcdbf9c), BE = rgb(0x1d1917), BR = rgb(0xc99a45), SK = rgb(0xc58d6c), NS = rgb(0xc26a55), HR = rgb(0xa9552a), HAT = rgb(0xa98a4a);
    return rig(pos, yaw, k, put => {
      for (const sd of [1, -1]) {
        const M = rotZ(sd > 0 ? p.legR || 0 : p.legL || 0), P = [0, 15.2, sd * 4], kn = sd > 0 ? p.kneeR || 0 : p.kneeL || 0, S = kn ? mm(M, rotZ(-kn)) : M, Kp = add(P, mv(M, [0, -5, 0]));
        put(M, P, [0, -2.6, 0], [2.9, 3.2, 3], TR);
        put(S, Kp, [0, -0.6, 0], [2.7, 2.4, 2.8], TR); if (sd > 0) { put(S, Kp, [2.75, 0.2, 0.4], [0.15, 1.4, 1.5], PT); for (const z of [-1, 0.4, 1.8]) put(S, Kp, [2.92, 1.4, z], [0.08, 0.5, 0.14], SH); }
        put(S, Kp, [0, -3, 0], [3.4, 0.8, 3.5], BT); put(S, Kp, [0, -5.8, 0], [2.9, 2.6, 3], BT); put(S, Kp, [0, -5.2, 0], [3.1, 0.6, 3.2], SOLE); put(S, Kp, [3.15, -5.2, 0], [0.2, 1.1, 1.4], IR); put(S, Kp, [3.3, -5.2, 0], [0.1, 0.55, 0.8], SOLE);
        put(S, Kp, [1.7, -8.5, 0], [4.7, 1.3, 3.3], BT); put(S, Kp, [5.3, -8.6, 0], [1.3, 1.2, 3.35], IR); put(S, Kp, [1.7, -9.85, 0], [4.9, 0.35, 3.5], SOLE);
      }
      const L = rotZ(-(p.lean || 0)), O = [0, 14.6, 0];
      put(L, O, [0, 2.6, 0], [4.4, 3.4, 6.9], CT); put(L, O, [-1, -1.6, 0], [3.8, 2.4, 7.1], CT); put(L, O, [4.2, 5.2, 0], [1.2, 3.2, 5], SH); put(L, O, [0.4, 2.4, 0], [5.3, 1, 7.2], BE); put(L, O, [5.75, 2.4, 0], [0.2, 1.5, 1.7], BR); put(L, O, [5.9, 2.4, 0], [0.12, 0.8, 1], BE);
      put(L, O, [0, 9.8, 0], [4.2, 4.6, 7.4], CT); put(L, O, [4.25, 9.4, 0], [0.2, 4.4, 2.2], SH); for (const sd of [1, -1]) put(L, O, [4.4, 8.6, sd * 3], [0.25, 5.2, 0.8], mul(CT, 0.8));
      for (const sd of [1, -1]) {
        const up = sd > 0 ? p.raiseR || 0 : p.raiseL || 0, out = sd > 0 ? p.spreadR || 0 : p.spreadL || 0, M = mm(L, mm(rotX(-sd * out), rotZ(up))), P = add(O, mv(L, [0, 13, sd * 8.6]));
        put(M, P, [0, -4.6, 0], [2.3, 5.8, 2.4], CT); put(M, P, [0, -10.2, 0], [2.6, 0.9, 2.7], SH); put(M, P, [0, -12.6, 0], [1.6, 1.9, 2.2], SK); for (let i = 0; i < 4; i++) put(M, P, [0.2, -15.6, -1.65 + i * 1.1], [0.55, 1.6, 0.48], SK); put(M, P, [1.9, -13, -sd * 1.9], [0.6, 1.4, 0.6], SK);
      }
      const N = add(O, mv(L, [0.6, 14.4, 0])), H = mm(L, rotZ(-(p.headPitch || 0)));
      put(H, N, [0, 3.2, 0], [3.7, 3.6, 3.8], SK); put(H, N, [4.4, 2.7, 0], [1.1, 1.1, 1.2], NS); for (const sd of [1, -1]) { put(H, N, [3.75, 4.3, sd * 1.7], [0.12, 0.45, 0.55], [0.93, 0.9, 0.85]); put(H, N, [3.85, 4.2, sd * 1.6], [0.12, 0.3, 0.28], NOSE); put(H, N, [4.0, 5.2, sd * 1.8], [0.35, 0.4, 1.1], HR); put(H, N, [-0.2, 3.2, sd * 4.1], [0.9, 1.2, 0.5], NS); }
      put(H, N, [2.6, -1.6, 0], [2.2, 3.2, 4], HR); put(H, N, [3.4, -4.4, 0], [1.3, 1.8, 2.8], HR); put(H, N, [0, 1, 0], [3.9, 1.6, 4.05], HR);
      put(H, N, [0, 6.8, 0], [6.4, 0.45, 6.6], HAT); put(H, N, [0, 8.6, 0], [3.5, 1.8, 3.6], HAT); put(H, N, [0, 7.6, 0], [3.65, 0.5, 3.75], CT); put(mm(H, rotZ(0.5)), add(N, mv(H, [-0.5, 8.6, 3.6])), [0, 2, 0], [0.5, 2.4, 0.12], SH);
    });
  }
  const GH = k => GIANT * k / 16;
  /**
   * The giant as a lie: there as far up as they believe it, and above that only haze. show: how much of it, 0 to 1. o: b belief,
   * tc told true, tg let go, eyes, foot (where its shadow lands, given by the scene), plain (no pool).
   */
  function tallLie(c, pos, yaw, k, p, show, o, t) {
    const H = GH(k), bh = 0.055 * k, n = Math.ceil(H / bh), theirs = o.eyes === 'theirs', gone = o.tg != null && t >= o.tg ? t - o.tg : -1, tr = o.tc != null && t >= o.tc ? t - o.tc : -1, b = tr >= 0 ? 1 : o.b || 0, d = sub(c.camera(), pos), l = Math.hypot(d[0], d[2]) || 1, side = [-d[2] / l, 0, d[0] / l], base = mixc(SAND, ROSE, b), boxes = o.boxes || giantOf(pos, yaw, k, p);
    if (show <= 0.01 || gone > 26) return;
    const here = clamp(show * 4, 0, 1) * (gone < 0 ? 1 : 1 - smooth(8, 22, gone));
    if (!theirs || gone >= 0) { pool(c, [pos[0], 0, pos[2]], 0.62 * k * (0.4 + 0.6 * here), here, t, b); if (gone < 0 && !theirs) reflect(c, boxes.filter(q => q[0][1] < H * 0.55), pos, 0.6 * k, 0.8 * here, t); }
    cut(c, boxes, { bh, y0: 0, at: i => {
      const u = (i + 0.5) / n, w = tr >= 0 ? 0 : smooth(show - 0.13, show + 0.02, u); if (u > show + 0.02 && tr < 0) return null;
      let off = mul(side, (0.12 + 0.5 * w) * k * 0.3 * w * waver(i, t) * 2), cap = !theirs && w > 0.03 || w > 0.4 ? [theirs ? DAWN : base, 0.5 * w] : null;
      if (gone >= 0) { const h = hash(17, i), e = Math.max(0, gone - 1 - (1 - u) * 5), y = u * H, dr = Math.min(y, 0.05 * H * 0.12 * e * e); if (dr >= y - 0.02 && gone > 4) return null; off = add(mul(side, (i % 2 ? 1 : -1) * easeOut(gone / 10) * k * (0.25 + 0.5 * h)), [0, -dr, 0]); cap = [mixc(ROSE, SAND, smooth(0, 6, gone)), 0.5]; }
      return { o: off, a: theirs ? 0 : 0.05 * w, tint: theirs ? [DAWN, 0.35 * w] : [mixc(base, DAWN, 0.4), 0.3 * w], cap };
    } });
    // above the line of belief there's only hot air
    if (tr < 0 && gone < 0 && show < 0.97) heat(c, [pos[0], H * show - 0.35 * k * 0.5, pos[2]], 0.75 * k, 0.55 * k, 1.1, t, theirs ? DAWN : mixc(DAWN, SAND, 0.3), 7);
    if (tr >= 0 && tr < 12) lightUp(c, boxes, H, ROSE, u => 0.5 * Math.exp(-(((u * 9 - tr * 1.6 + 1) / 1.6) ** 2)) + 0.1 * fade(tr, 12, 1, 8));
  }
  /** One giant hand, palm down, its sleeve going up into the haze. */
  function handOf(at, yaw, k, curl = 0) {
    const SK = rgb(0xc58d6c), CT = rgb(0x6d3a2c), SH = rgb(0xcdbf9c);
    return rig(at, yaw, k, put => {
      put(I3, [0, 1.3, 0], [0, 0, 0], [3.2, 1.1, 3], SK); put(I3, [0, 1.3, 0], [0, 0.9, 0], [2.4, 0.6, 2.2], mul(SK, 0.95));
      for (let i = 0; i < 4; i++) { const M = mm(rotY(-0.12 * (i - 1.5)), rotZ(-curl)); put(M, [3.1, 1.2, -2.25 + i * 1.5], [2.1, 0, 0], [2.3 - 0.3 * Math.abs(i - 1.5) * 0.7, 0.8, 0.66], SK); put(M, [3.1, 1.2, -2.25 + i * 1.5], [3.9, 0.55, 0], [0.45, 0.3, 0.5], mul(SK, 1.25)); }
      put(rotY(0.75), [0.6, 1.0, 2.8], [1.6, 0, 0.6], [2.0, 0.85, 0.8], SK);
      const A = rotZ(-0.55); put(A, [-2.8, 1.8, 0], [-2.2, 0, 0], [2.4, 1.5, 2.1], SK); put(A, [-2.8, 1.8, 0], [-5.2, 0.1, 0], [1.2, 2.3, 2.9], SH); put(A, [-2.8, 1.8, 0], [-13, 0.2, 0], [7, 2.6, 3.2], CT);
    });
  }
  /** A great hammer held in both hands: at, the middle of its handle; M its turn (its head is along +x). */
  const hammerOf = (at, M, k = 1) => [[[0, 0, 0], [0.62, 0.05, 0.05], LOG], [[0.72, 0, 0], [0.24, 0.42, 0.24], STONE], [[0.72, 0.42, 0], [0.27, 0.07, 0.27], COBBLE], [[0.72, -0.42, 0], [0.27, 0.07, 0.27], COBBLE]].map(([p, h, col]) => [add(at, mul(mv(M, p), k)), mul(h, k), M, col]);
  const anvilAt = (at, yaw = 0) => { const s = shim(); K.anvil(s, add(at, [0, 0.5, 0]), yaw); return s.B; };

  /** A lie that's a wolf (or anything else on four legs): the numbers a wolf's height asks for, so scenes only say where and when. */
  const WS = 1.4, wolfLie = (c, o, t) => { const s = o.s || WS, bx = o.boxes || wolfOf(o.pos, o.yaw || 0, { s, ...(o.pose || {}) }); lie(c, { bh: 0.1 * s, H: 1.17 * s, r: 0.82 * s, rz: 0.55 * s, lay: o.yaw || 0, line: 0.42 * s, sh: 0.5 * s, amp: 0.1 * Math.sqrt(s / WS), spread: 0.8, part: 0.8, ...o, boxes: bx }, t); };
  /**
   * A wolf's one true blow: from L it springs at whoever is at E, hangs on by its teeth and drops back. Returns its place and pose at
   * tick t (told true at tc, lands at hit).
   */
  function spring(t, L, E, tc, hit, o = {}) {
    const d = norm([E[0] - L[0], 0, E[2] - L[2]]), end = sub(E, mul(d, 1.05)), k = clamp((t - (hit - 5)) / 5, 0, 1), off = clamp((t - hit - 6) / 7, 0, 1), y = t < hit ? 0.55 * Math.sin(Math.PI * 0.62 * k) : mixN(0.52, 0, off * off), cr = t < hit - 5 ? mixN(o.crouch == null ? 0.7 : o.crouch, 1, smooth(tc, hit - 6, t)) : 0.25 + 0.4 * smooth(hit + 12, hit + 18, t);
    return { pos: add(lerp(L, end, k), [0, y, 0]), yaw: Math.atan2(d[2], d[0]), pose: { crouch: cr, jaw: t < hit - 5 ? 0.35 : t < hit ? 1 : 0.2 + 0.4 * off, tip: t < hit - 5 ? 0 : 0.5 * (1 - off) * Math.min(1, k * 2), head: t >= hit && t < hit + 8 ? 0.25 * Math.sin(t * 1.4) : 0, run: t >= hit - 7 && t < hit + 12 ? 1.3 : null, gait: bump(t, hit - 7, hit - 3, hit + 3, hit + 11) } };
  }
  /** One wolf, one bite after another: S where it crouches, E whom it springs at, H when it lands each. The same wolf all the way. */
  function hunt(t, S, E, H, o) {
    let i = 0; while (i + 1 < H.length && t >= H[i + 1] - 7) i++; const a = spring(t, S[i], E[i], H[i] - 8, H[i], o); if (i + 1 >= H.length) return a;
    const k = smooth(H[i] + 7, H[i + 1] - 7, t); if (k <= 0) return a; const b = spring(H[i + 1] - 7, S[i + 1], E[i + 1], H[i + 1] - 8, H[i + 1], o), m = q => mixN(a.pose[q] || 0, b.pose[q] || 0, k), walk = Math.sin(Math.PI * k);
    return { pos: lerp(a.pos, b.pos, k), yaw: turnTo(a.yaw, b.yaw, smooth(0.5, 1, k)), pose: { crouch: m('crouch') * (1 - 0.6 * walk), jaw: m('jaw'), tip: m('tip'), head: m('head'), run: walk > 0.02 ? t * 0.7 : null, gait: 0.55 * walk } };
  }
  /** Backing away from something at `from`: a foe's place and the way it faces. path: [[tick, x, z], ...]. */
  function route(path, t) { let p = path[0]; for (let i = 0; i + 1 < path.length; i++) if (t >= path[i][0]) { const a = path[i], b = path[i + 1], u = clamp((t - a[0]) / (b[0] - a[0]), 0, 1), k = i === 0 ? u : smooth(0, 1, u); p = [t, mixN(a[1], b[1], k), mixN(a[2], b[2], k)]; } return [p[1], 0, p[2]]; }
  /** A lie for the ears: nothing to see but the pool its maker put it in, with level slices hopping in it like sand on a drum. Only its own side sees that. */
  function soundLie(c, at, t0, t, b, k = 1, r = 0.9) {
    const e = t - t0; if (c.solid() || e < 0 || k <= 0.01) return; pool(c, at, r * smooth(0, 6, e), k, t, b); const col = mixc(DAWN, mixc(SAND, ROSE, b), 0.75), g = smooth(0, 10, e);
    for (let i = 0; i < 13; i++) { const a = i * 2.4 + 0.3, q = r * (0.2 + 0.95 * Math.sqrt((i + 0.5) / 13)) * g, hop = Math.abs(Math.sin(e * 0.62 - q * 2.2 + i * 0.4)), p = add(at, [Math.cos(a) * q, 0.07 + 0.42 * hop * g, Math.sin(a) * q]), w = 0.13 + 0.1 * hash(i, 5); c.ribbonW([add(p, [-w, 0, 0.3 * w]), p, add(p, [w, 0, -0.3 * w])], [0.012, 0.055, 0.012], col, [0, (c.soft() ? 0.9 : 0.55) * k * (0.45 + 0.55 * hop), 0]); }
  }

  const EYES = { key: 'eyes', label: 'Seen by', values: [['yours', 'You and friends'], ['theirs', 'Your foes']] };
  const scenes = [], scene = s => scenes.push(s);

  // ---------------------------------------------------------------- the resource: you shimmer
  const NUM = { 1: 3, 10: 5, 20: 7, 30: 9 };
  const TOWN = (() => { const B = [...houseOf([-3.4, 0, 0], 5, 5, 3), ...houseOf([3.2, 0, 0.6], 5, 5, 3, { roof: rgb(0x5f6f86) }), ...treeOf(-0.1, 1.4, 3.6)]; for (let y = 0; y < 7; y++) B.push([[0, y + 0.5, -2.2], [1.1, 0.5, 1.1], I3, mul(y % 3 === 2 ? COBBLE : STONE, 0.95)]); B.push([[0, 7.6, -2.2], [1.4, 0.6, 1.4], I3, THATCH], [[0, 8.6, -2.2], [0.8, 0.5, 0.8], I3, THATCH]); return B; })();
  /** From Level 30: a whole town over your head, upside down, no bigger than a crown. */
  function crown(c, pos, t, a = 1) {
    if (c.solid()) return; const S = 0.088, turn = t * 0.012, cs = Math.cos(turn), sn = Math.sin(turn), base = pos[1] + 2.92 + 0.02 * Math.sin(t * 0.09), map = p => [pos[0] + (p[0] * cs - (p[2] + 0.4) * sn) * S, base - p[1] * S, pos[2] + (p[0] * sn + (p[2] + 0.4) * cs) * S], d = sub(c.camera(), pos), l = Math.hypot(d[0], d[2]) || 1, sd = [-d[2] / l, 0, d[0] / l];
    cut(c, TOWN, { bh: 0.055, map, mirror: true, at: i => ({ ghost: true, o: mul(sd, 0.028 * waver(i, t)), a: (c.soft() ? 0.8 : 0.03) * a, tint: [DAWN, c.soft() ? 0.3 : 1], cap: c.glow() ? [DAWN, 0.05 * a] : null }) });
    pool(c, [pos[0], base, pos[2]], 0.66, 0.5 * a, t, 0, 0.44, turn);
  }
  scene({
    id: 'shimmer', name: 'You never quite line up', kind: 'The resource, and a body that grows', length: 150, night: false,
    cam: { target: [0.25, 1.2, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.2, dist: 5.6 },
    options: [{ key: 'lv', label: 'Level', start: 1, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'Look at a Mirage closely and slices of them don\'t quite line up, the way hot air cuts up something far away. Each one is a shimmer: three at Level 1, five at 10, seven at 20, nine at 30. Every lie you tell uses one, and that slice of you slips back into place. Tell them all and you stand there sharp and plain. A pool of pale sky lies under your feet, with you in it upside down; from Level 20 the air smokes off your shoulders, and at Level 30 a little town hangs over your head the wrong way up, no bigger than a crown.',
    beats: [[0, 'At rest: slices of you waver, and the sky lies under your feet'], [18, 'A wolf. One shimmer goes with it'], [40, 'Somebody\'s boot. Another shimmer'], [62, 'A bull. And another'], [92, 'Folded up again: they come home, and you shimmer as before']],
    build: ['The shimmers are the Reserve: their number is synced, and the drawing eases each slice in and out of line', 'A slice is the body\'s own model moved sideways between two heights (a vertex wrapper round the player\'s render), so it works on any skin, armour or held item', 'Foes can see it too. Someone sharp and plain has nothing left to tell'],
    draw(c, t) {
      const n0 = NUM[this.opt.lv], T = [18, 40, 62], A = [1.55, 0, 0.85], B = [-1.95, 0, -0.6], D = [2.35, 0, -1.55], back = 92, home = [0, 0, 0];
      const out = T.reduce((m, x, i) => m + smooth(x, x + 7, t) * (1 - smooth(back + i * 4, back + i * 4 + 9, t)), 0), n = n0 - out, turn = 1.5 + 0.5 * bump(t, 14, 18, 26, 32) - 0.7 * bump(t, 36, 40, 48, 54) + 0.5 * bump(t, 58, 62, 70, 78);
      const pose = act(t, [[10, STAND], [16, SWEEP], [22, SHOW], [32, STAND], [36, { ...SHOW, raiseR: 0.2, raiseL: 1.4, spreadL: 0.8 }], [46, STAND], [58, SWEEP], [64, SHOW], [76, STAND], [86, WIDE], [94, CLAP], [104, STAND]]);
      const lv = this.opt.lv, big = lv >= 10 ? 1.25 : 0.7;
      pool(c, home, big, 0.9, t, 0.15); if (lv >= 10) reflect(c, body('hero', home, -turn, pose), home, big, 0.8, t);
      if (lv >= 20) { heat(c, [0, 1.2, 0], 0.55, 1.5, 0.8, t, DAWN, 5); heat(c, [0, 1.35, 0], 0.35, 1.1, 0.6, t + 30, SAND, 3); }
      wolfLie(c, { pos: A, yaw: -0.35, s: 1.2, pose: { crouch: 0.3 + 0.1 * Math.sin(t * 0.12), head: 0.12 }, t0: T[0], back, from: home, b: 0.3 }, t);
      if (t < back + 16) tallLie(c, B, -0.35, 2.1, {}, 0.32 * smooth(T[1], T[1] + 12, t) * (1 - smooth(back + 4, back + 15, t)), { b: 0.3, eyes: 'yours' }, t);
      wolfLie(c, { boxes: bullOf(D, 0.35, { seed: 0, s: 1, low: 0.2 + 0.15 * Math.sin(t * 0.1) }), pos: D, yaw: 0.35, H: 1.75, bh: 0.14, r: 1.15, rz: 0.75, line: 0.5, t0: T[2], back: back + 8, from: home, b: 0.3 }, t);
      you(c, home, -turn, pose, t, n, {}); if (lv >= 30) crown(c, home, t);
    },
  });

  // ---------------------------------------------------------------- the rule: one lie, two endings
  const LOW = wallOf([4.75, 0, 0.15], 0, 5, 1, stonework, 0.45);
  scene({
    id: 'rule', name: 'One lie, two endings', kind: 'The rule the whole power is made of', length: 124, night: false,
    cam: { target: [1.25, 0.95, 0], yaw: -Math.PI / 2 + 0.16, pitch: 0.21, dist: 6.9 },
    options: [{ key: 'end', label: 'Ending', values: [['true', 'You say so first'], ['touch', 'It touches it first']] }, EYES],
    about: 'There\'s a wolf. There isn\'t, but the zombie thinks so, and the surer it gets the more of the wolf stops wavering, from the feet up: that\'s how you read a lie. It gives ground. You keep it coming until there\'s a wall at its back. Then one of two things happens. You clap: a shadow lands under the wolf, and for one bite it\'s real, and it bites as hard as it was believed. Or the zombie runs out of places to stand and gets brave. Its fist goes through, the wolf comes apart, and it falls through the middle of where the wolf was, onto yours.',
    beatsFor: o => o.end === 'true' ? [[0, 'You, a zombie, and a wall behind it'], [10, 'A wolf comes out of the grass. There\'s no wolf'], [30, 'It believes: the picture steadies from the feet up'], [38, 'And it backs away'], [66, 'Nowhere left. You clap. The wolf gets a shadow'], [74, 'For one bite, it\'s real'], [90, 'And then it was never there']] : [[0, 'You, a zombie, and a wall behind it'], [10, 'A wolf comes out of the grass. There\'s no wolf'], [30, 'It believes: the picture steadies from the feet up'], [38, 'And it backs away'], [62, 'Nowhere left, so it gets brave'], [71, 'It strikes, and there\'s nothing to strike'], [90, 'But there\'s you']],
    beats: [[0, '']],
    build: ['A lie is one unsaved entity with no hitbox and no mind of its own. The server walks it', 'Belief is kept on the lie, not the foes: each tick it adds one step per believer (whoever can see it; a player who looks at it)', 'Believers get one goal, GiveGround: away from every lie they believe. No path left means cornered, and 30 ticks later they strike it', 'Come True places the shadow at the clap and the blow 8 ticks later: the warning everybody gets', 'Foes\' clients are sent an ordinary-looking wolf without the lie flag, so nothing on their side can give it away'],
    stage(c) { real(c, LOW); real(c, treeOf(-3.6, -6)); real(c, treeOf(7.4, -5, 3)); },
    draw(c, t) {
      const { end, eyes } = this.opt, tr = end === 'true', me = [-2.0, 0, 0.75], tc = 66, hit = 74, tg = tr ? 92 : 71, b = belief(t, 26, 60);
      const Z = tr ? route([[2, 4.4, -3.8], [34, 2.75, 0.1], [40, 2.75, 0.1], [62, 3.95, 0.1]], t) : route([[2, 4.4, -3.8], [34, 2.75, 0.1], [40, 2.75, 0.1], [58, 3.95, 0.1], [62, 3.95, 0.1], [69, 3.0, 0.08]], t);
      const L = [mixN(-0.2, 1.05, smooth(32, 60, t)), 0, 0.1], sp = spring(t, L, [3.95, 0, 0.1], tc, hit), at = tr || t < 74 ? me : lerp(me, [0.35, 0, 0.55], smooth(76, 86, t));
      const stalk = { crouch: mixN(0.35, 0.85, smooth(24, 44, t)), jaw: 0.15 + 0.25 * smooth(30, 44, t), head: 0.05 * Math.sin(t * 0.2), run: t * 0.16, gait: bump(t, 33, 38, 56, 62) };
      const pz = tr ? (t < 40 ? act(t, [[4, STAND], [10, SWEEP], [18, { ...SHOW, spreadR: 0.3 }], [32, STAND]]) : clap(t, tc)) : act(t, [[4, STAND], [10, SWEEP], [18, { ...SHOW, spreadR: 0.3 }], [32, STAND], [76, walking(t * 0.4)], [83, CUT0], [87, CUT0], [90, CUT1], [102, STAND]]);
      if (tr && t >= tc) wolfLie(c, { pos: sp.pos, yaw: sp.yaw, pose: sp.pose, t0: -40, b: 1, tc, tg, eyes }, t);
      else wolfLie(c, { pos: L, yaw: 0, pose: stalk, t0: 10, b, tg: tr ? null : tg, eyes }, t);
      you(c, at, tr ? -0.1 : 0.0, pz, t, 2 + (1 - smooth(8, 16, t)));
      const come = turnTo(yawTo([4.4, 0, -3.8], [2.75, 0, 0.1]), Math.PI, smooth(26, 36, t)), scared = 0.55 * bump(t, 36, 44, tr ? hit : 58, tr ? hit + 2 : 64);
      if (tr) { foe(c, Z, come, t, { walk: t < 62, cower: scared, hits: [[hit, 2.3, true]], lift: 1.25, dir: [1, 0, -0.04] }); land(c, [3.7, 1.15, 0.1], [1, 0, 0], hit, t, 1.05, 3); clapped(c, at, -0.1, tc, t); }
      else { foe(c, Z, come, t, { walk: t < 69, cower: scared, swings: [70], trips: [[71, [-1, 0, 0.05], 1.6]], hits: [[90, 2.2, true]], dir: [1, 0, -0.2] }); if (t >= 90) knock(c, [1.2, 1.2, 0.3], [1, 0, -0.2], 90, t, DIRT, [1, 0.9, 0.8], 0.9, 5); }
    },
  });

  // ---------------------------------------------------------------- two pairs of eyes
  const EYE_WALL = wallOf([2.9, 0, 0.3], -Math.PI / 2 + 0.12, 4, 3, stonework, 0.45);
  scene({
    id: 'eyes', name: 'Two pairs of eyes', kind: 'What foes see, and what you see', length: 150, night: false,
    cam: { target: [0.35, 1.25, 0], yaw: -Math.PI / 2 + 0.04, pitch: 0.24, dist: 8.2 },
    about: 'The same corner of a street, seen twice. First as a foe sees it: you, a wolf, a bull and a stone wall, and not somewhere it wants to go. One thing is wrong, if they think to look: only one of you has a shadow. Then the line sweeps across, and you see it as you and your friends do. The lies stand in pools of sky with themselves upside down in them, their slices waver where nobody believes in them, and through the wall you can see your friend with an arrow drawn.',
    beats: [[0, 'As a foe sees it: a wolf, a bull, and a wall'], [30, 'Only you have a shadow'], [58, 'Now as you see it'], [92, 'Pools under the lies, and a friend behind the wall'], [118, 'Rose means believed. Sand means not yet']],
    build: ['Friends\' clients get the lie flag with the entity and draw pool, reflection and slices; foes\' clients never get it', 'A foe\'s tells are true of the game too: no shadow, no smell, no splash, rain falls through it', 'Your own side sees through a False Front at a third of its strength, so you can always aim past it'],
    stage(c) { flat(c, -9, 10, -2, 3, PATH); real(c, houseOf([-4.4, 0, -5.4], 5, 5, 3, { lit: true })); real(c, treeOf(6.4, -4.6)); real(c, treeOf(-0.6, -8, 4.2)); real(c, houseOf([10.5, 0, -8], 5, 5, 3)); },
    draw(c, t) {
      const x0 = mixN(-9, 9, smooth(56, 92, t)), P = [[-3.0, 0, 0.9], [-1.15, 0, 1.6], [0.45, 0, -0.55]], line = x => (x < x0 ? 'yours' : 'theirs');
      wolfLie(c, { pos: P[0], yaw: 0.75, pose: { crouch: 0.45 + 0.12 * Math.sin(t * 0.08), jaw: 0.25, head: 0.08 * Math.sin(t * 0.11) }, t0: -30, b: 0.62, eyes: line(P[0][0]) }, t);
      wolfLie(c, { boxes: bullOf(P[2], 0.95, { seed: 3, low: 0.25 + 0.2 * Math.sin(t * 0.07) }), pos: P[2], yaw: 0.95, H: 2.0, bh: 0.155, r: 1.3, rz: 0.85, t0: -30, b: 0.14, eyes: line(P[2][0]) }, t);
      you(c, P[1], 1.35, act(t, [[0, STAND], [32, STAND], [46, { ...STAND, headPitch: 0.15 }]]), t, line(P[1][0]) === 'yours' ? 1 : 0);
      const yours = line(2.9) === 'yours', w = [2.9, 0, 0.3];
      // the friend is real, and only shows once you can see through the wall
      pal(c, [3.0, 0, -1.15], 1.35, { raiseR: 1.5, raiseL: 1.5, spreadR: -0.25, spreadL: 0.05, lean: -0.04 }, { bow: true });
      if (yours) glassLie(c, EYE_WALL, w, 3, t, 0.5, { r: 2.3, rz: 0.75, lay: 0.12 }); else real(c, EYE_WALL);
      if (c.glow() && t > 56 && t < 93) for (const s of [-1, 1]) vq(c, [[x0, 0, -6], [x0, 0, 4], [x0 + s * 0.5, 0, 4], [x0 + s * 0.5, 0, -6]].map(p => add(p, [0, 0.04, 0])), [SAND, SAND, SAND, SAND], [0.5, 0.3, 0, 0]);
      if (!c.solid() && t > 56 && t < 93) for (let i = 0; i < 11; i++) { const y = 0.15 + i * 0.27; c.ribbonW([[x0 - 0.5, y, -0.4 + 0.6 * waver(i, t)], [x0, y, -0.2], [x0 + 0.5, y, -0.4 - 0.4 * waver(i, t)]], [0.01, 0.07, 0.01], SAND, [0, 0.5, 0]); }
    },
  });

  // ---------------------------------------------------------------- Cry Wolf
  const LEDGE = (() => { const B = []; for (let x = -7; x < 0; x++) for (let z = -2; z < 2; z++) { B.push([[x + 0.5, 2.5, z + 0.5], [0.5, 0.5, 0.5], I3, mul(GRASS, 0.9 + 0.2 * hash(x * 7, z + 3))]); for (let y = 0; y < 2; y++) if (x === -1 || z === 1 || x === -7) B.push([[x + 0.5, y + 0.5, z + 0.5], [0.5, 0.5, 0.5], I3, mul(y ? DIRT : STONE, 0.88 + 0.2 * hash(x * 5 + y, z))]); } return B; })();
  const CW = {
    tap: { cam: { target: [1.4, 0.95, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.3, dist: 8.2 }, beats: [[0, 'Three of them, coming for you'], [12, 'Out of the grass, teeth first'], [30, 'They\'d rather not'], [44, 'You keep the wolf between you'], [70, 'You clap'], [78, 'And it goes for the nearest']] },
    hold: { cam: { target: [-0.9, 1.9, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.22, dist: 10.4 }, beats: [[0, 'Three of them, up on a ledge'], [12, 'You whistle up a wolf behind them'], [34, 'It goes where you look'], [48, 'They go where it isn\'t'], [66, 'There\'s not much of that left'], [80, 'There isn\'t any now'], [110, 'Good dog']] },
    air: { cam: { target: [0.9, 2.2, 0], yaw: -Math.PI / 2 + 0.16, pitch: 0.2, dist: 9.6 }, beats: [[0, 'Three of them, and one has a bow'], [10, 'You jump'], [22, 'Something with wings comes over, low and fast'], [36, 'Everybody down'], [62, 'You clap. It has a shadow now'], [84, 'It only wanted the one'], [108, 'And it didn\'t want that one very much']] },
    sprint: { cam: { target: [0.8, 1.0, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.42, dist: 10.4 }, beats: [[0, 'Five of them, between you and where you\'re going'], [8, 'You run at them'], [18, 'And you aren\'t the only one'], [44, 'The crowd splits down the middle'], [84, 'You\'re through. So are the cattle, wherever they went']] },
    sneak: { cam: { target: [1.0, 0.95, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.28, dist: 8 }, beats: [[0, 'They haven\'t seen you'], [14, 'You put a sound behind them: a hiss'], [26, 'They know that sound'], [44, 'There\'s nothing there'], [70, 'You clap'], [78, 'Now there is']] },
    dodge: { cam: { target: [0.35, 1.15, 0], yaw: -Math.PI / 2 - 0.12, pitch: 0.16, dist: 4.5 }, beats: [[0, 'It swings'], [20, 'You step back'], [26, 'And there\'s a snake on its arm'], [34, 'It can\'t swing until it\'s got that off'], [66, 'You clap'], [74, 'It was the wrong time to look at it']] },
  };
  const BUSH = [[[-1.2, 0.3, 1.5], [0.6, 0.3, 0.35], I3, LEAF], [[-1.5, 0.75, 1.5], [0.4, 0.2, 0.3], I3, mul(LEAF, 1.12)], [[-0.8, 0.7, 1.45], [0.28, 0.16, 0.25], I3, mul(LEAF, 0.9)]];
  scene({
    id: 'crywolf', name: 'Cry Wolf', kind: 'Core move · Level 1 · key 1', length: 126, night: false, ground: false, cam: CW.tap.cam, camFor: o => CW[o.how].cam,
    options: [{ key: 'how', label: 'Used', values: [['tap', 'Tap'], ['hold', 'Hold'], ['sprint', 'Sprinting'], ['sneak', 'Sneaking'], ['air', 'In the air'], ['dodge', 'After a dodge']] }, EYES],
    about: 'Something they\'d rather not meet. Tap, and a wolf comes out of the grass where you\'re looking, and they give ground. Hold it and you drive it like a sheepdog: they go where it isn\'t, into a corner or off an edge. In the air, something with wings comes over and they throw themselves flat. Sprinting, a herd of cattle runs with you and the crowd splits. Sneaking, there\'s only a hiss, right behind them. Right after a dodge, there\'s a snake on the arm that swung at you. None of it is there, until you clap.',
    beatsFor: o => CW[o.how].beats, beats: [[0, '']],
    build: ['Vanilla\'s own wolf and cow models and coats, so they look like the real ones. The thing with wings and the snake are ours', 'Foes back off three blocks from it and never turn their backs. Hold steers the lie along your look; each foe finds its own way round', 'The hiss is a sound sent from a place, and one step of belief for whoever hears it', 'What comes true is one hit with your name on it, so PvP rules, teams and claims all apply. The hiss breaks no block'],
    stage(c, opt) { K.ground(c); if (opt.how === 'hold') { real(c, LEDGE); real(c, treeOf(6.8, -5)); } if (opt.how === 'sneak') real(c, BUSH); if (opt.how === 'tap') { real(c, treeOf(-4.6, -6)); real(c, treeOf(7.8, -6, 3)); } },
    draw(c, t) { this[this.opt.how](c, t, this.opt.eyes, this.opt.eyes === 'yours'); },
    tap(c, t, eyes) {
      const me = [-2.6, 0, 0.7], tc = 70, hit = 78, b = belief(t, 26, 62), L = route([[12, 0.2, 0.2], [30, 0.4, 0.2], [44, 1.1, 0.75], [56, 1.35, -0.35], [66, 1.6, 0.1]], t), E = [4.15, 0, 0.35], sp = spring(t, [1.6, 0, 0.1], E, tc, hit), told = t >= tc;
      const face = turnTo(0, yawTo(L, lerp([3.6, 0, 1.6], [3.9, 0, -1.4], smooth(48, 60, t))), 0.8 * smooth(32, 40, t) * (1 - smooth(60, 68, t)));
      const pz = t < 50 ? act(t, [[4, STAND], [10, SWEEP], [18, { ...SHOW, raiseR: 1.7, spreadR: 0.1 }], [38, { ...STAND, raiseR: 0.8 }], [48, STAND]]) : clap(t, tc);
      wolfLie(c, { pos: told ? sp.pos : L, yaw: told ? sp.yaw : face, pose: told ? sp.pose : { crouch: mixN(0.3, 0.8, smooth(20, 40, t)), jaw: 0.35 + 0.15 * Math.sin(t * 0.2), run: t * 0.2, gait: 0.8 * bump(t, 29, 35, 62, 68), head: 0.05 * Math.sin(t * 0.16) }, t0: 12, b, tc: told ? tc : null, tg: 96, eyes }, t);
      you(c, me, -0.1, pz, t, 2); clapped(c, me, -0.1, tc, t);
      foe(c, route([[0, 5.8, 0.6], [26, 3.2, 0.4], [34, 3.2, 0.4], [62, 4.15, 0.35]], t), Math.PI, t, { walk: t < 62, cower: 0.55 * bump(t, 32, 42, hit, hit + 3), hits: [[hit, 2.5, true]], dir: [1, 0, 0.05], lift: 0.7 }); land(c, [3.95, 1.15, 0.35], [1, 0, 0], hit, t, 1.05, 3);
      foe(c, route([[0, 6.0, 2.6], [30, 3.4, 1.7], [36, 3.4, 1.7], [58, 4.7, 2.4], [82, 4.7, 2.4], [110, 7.6, 3.4]], t), turnTo(yawTo([4, 0, 2], L), 0.3, smooth(80, 88, t)), t, { walk: t < 58 || t > 82, seed: 2, cower: 0.5 * bump(t, 34, 44, 90, 100) });
      foe(c, route([[0, 6.4, -1.4], [30, 3.8, -1.3], [40, 3.8, -1.3], [62, 5.0, -1.9], [84, 5.0, -1.9], [112, 8, -3.2]], t), turnTo(yawTo([4.2, 0, -1.5], L), -0.4, smooth(82, 90, t)), t, { walk: t < 62 || t > 84, seed: 4, kind: 'skeleton', cower: 0.5 * bump(t, 40, 50, 90, 100), pose: { raiseR: 0.3, raiseL: 0.8 } });
    },
    hold(c, t, eyes, mine) {
      const at = [3.4, 0, 1.9], X = -5.8 + 5.1 * smooth(30, 96, t) ** 1.1, z = 0.75 * Math.sin((t - 30) * 0.11) * smooth(30, 40, t) * (1 - smooth(84, 96, t)), b = belief(t, 24, 52), k = bump(t, 12, 20, 100, 108), yaw = 0.5 * Math.cos((t - 30) * 0.11) * smooth(30, 40, t) * (1 - smooth(80, 92, t)), y0 = Math.PI + 0.45;
      const hands = { raiseR: 1.5 + 0.25 * z, raiseL: 1.35 - 0.25 * z, spreadR: 0.35 + 0.35 * z, spreadL: 0.35 - 0.35 * z, legR: 0.2, legL: -0.2, lean: 0.06, headPitch: -0.2 }, pz = act(t, [[2, STAND], [10, { ...STAND, raiseR: 2.35, spreadR: -0.45 }], [18, { ...STAND, raiseR: 2.35, spreadR: -0.45 }], [28, hands], [98, hands], [110, STAND]]);
      you(c, at, y0, pz, t, 2);
      wolfLie(c, { pos: [X, 3, z], y0: 3, yaw, pose: { crouch: 0.65, jaw: 0.4, run: t * 0.3, gait: 0.9 * bump(t, 28, 36, 90, 98) }, t0: 12, b, tg: 112, eyes }, t);
      if (mine && !c.solid() && k > 0.02) { const h = add(at, [-0.2, 1.65, 0]), e = [X, 3.6, z]; for (let i = 0; i < 9; i++) { const u = (i / 9 + t * 0.012) % 1, p = add(lerp(h, e, u), [0, 0.7 * Math.sin(Math.PI * u), 0]); slit(c, p, 0.2 + 0.16 * Math.sin(Math.PI * u), 0.055, mixc(DAWN, ROSE, b), 0.9 * k * Math.sin(Math.PI * u)); } }
      [[-3.6, 0, 82], [-2.9, 0.85, 74], [-2.4, -0.8, 66]].forEach(([x0, z0, te], i) => {
        const go = smooth(34, te, t), e = t - te, x1 = mixN(x0, 0.3, go), fall = Math.min(3, Math.max(0, e) ** 2 * 0.045), ld = te + 8.2, down = t >= ld, p = [e > 0 ? 0.3 + Math.min(e, 8.2) * 0.1 + (down ? 0.3 * easeOut(clamp((t - ld) / 6, 0, 1)) : 0) + 0.25 * i : x1, 3 - fall, z0 * (1 + 0.15 * go)]; if (down) p[1] = 0.12;
        foe(c, p, turnTo(0, yawTo([x1, 0, z0], [X, 0, z]), smooth(26 + i * 2, 34 + i * 2, t)), t, { seed: i, walk: e < 0 && t > 34, gy: x1 > 0.05 ? 0 : 3, cower: e < 0 ? 0.55 * smooth(32, 42, t) : 0, kind: i === 2 ? 'skeleton' : 'zombie', pose: e > 0 ? { raiseR: down ? 2.4 : 2.7, raiseL: down ? 1.2 : 2.6, spreadR: 0.8, spreadL: 0.8, legR: down ? 0.2 : 0.5 * Math.sin(t), legL: down ? -0.2 : -0.5 * Math.sin(t), tumble: -1.45 * clamp(e / 8.2, 0, 1) } : { raiseR: i === 2 ? 0.3 : 1.4, raiseL: i === 2 ? 0.6 : 1.35 } });
        if (down) { K.chips(c, [p[0] + 0.4, 0.1, p[2]], UP, ld, t, DIRT, 7, i + 4); if (c.soft()) c.ringUp([p[0] + 0.5, 0.05, p[2]], 0.4 + 0.13 * (t - ld), 0.22, DIRT, 0.45 * Math.max(0, 1 - (t - ld) / 12)); }
      });
    },
    sprint(c, t, eyes) {
      const X = s => -9.2 + 0.2 * s, x = X(t), stop = 88, at = [Math.min(x, X(stop)), 0, 0], pz = t < stop ? running(t * 0.6) : act(t, [[stop, running(stop * 0.6)], [stop + 8, { ...STAND, lean: -0.15 }], [stop + 18, STAND]]);
      you(c, at, mixN(0, Math.PI, smooth(96, 106, t)), pz, t, 1);
      [[1.5, 1.6], [-0.5, 1.75], [-2.4, 1.5], [2.3, 2.7], [0.3, 2.95], [-1.6, 2.8], [1.1, -1.55], [-0.9, -1.5], [-2.8, -1.7], [2.1, -2.75], [0.1, -2.85], [-1.8, -2.65]].forEach(([dx, dz], i) => { const p = [x + dx + 0.12 * Math.sin(t * 0.1 + i), 0.09 * Math.abs(Math.sin(t * 0.33 + i)), dz], g = 8.2 - 0.05 * i, tg = 5 * (g + 9.2 - dx); wolfLie(c, { boxes: bullOf(p, 0, { seed: i, run: t * 0.66 + i * 1.3, low: 0.75, s: 1.1 }), pos: [p[0], 0, dz], yaw: 0, H: 1.75, bh: 0.16, r: 1.15, rz: 0.6, t0: 15 + (i * 5) % 9, b: belief(t, 28, 52), tg, eyes, noline: true, slide: 7, amp: 0.13 }, t); });
      [[1.0, 0.45, 1], [2.0, -0.5, -1], [2.9, 0.25, 1], [4.0, -0.2, -1], [4.9, 0.7, 1]].forEach(([fx, fz, w], i) => { const te = 5 * (fx + 9.2) - 13, k = easeOut(clamp((t - te) / 11, 0, 1)), up = smooth(te + 34, te + 46, t), p = [fx + 0.5 * k, 0.55 * Math.sin(Math.PI * clamp((t - te) / 11, 0, 1)), fz + w * 3.6 * k], y = turnTo(Math.PI, w * Math.PI / 2, k); foe(c, p, turnTo(y, yawTo(p, at), up), t, { seed: i, walk: false, cower: 0.6 * bump(t, te - 14, te - 5, te, te + 5), kind: i === 1 || i === 4 ? 'skeleton' : 'zombie', pose: { tumble: 1.35 * k * (1 - up), raiseR: mixN(1.45, 2.8, k * (1 - up)), raiseL: mixN(1.4, 2.6, k * (1 - up)), lean: 0 } }); if (k > 0.9) K.chips(c, [p[0], 0.1, p[2]], UP, te + 10, t, DIRT, 6, i + 3); });
      if (c.soft() && t > 22 && t < 104) for (let i = 0; i < 16; i++) { const e = (t * 0.9 + i * 4.3) % 22, w = i % 2 ? 1 : -1; c.glowAt([x - 2.4 - 0.18 * e - (i % 5) * 0.5, 0.25 + 0.05 * e, w * (1.2 + (i % 4) * 0.5)], 0.5 + 0.07 * e, [0.6, 0.52, 0.38], 0.3 * (1 - e / 22) * smooth(22, 32, t) * (1 - smooth(86, 100, t))); }
    },
    sneak(c, t, eyes, mine) {
      const me = [-1.35, 0, 2.15], S = [4.6, 0, 0.1], tc = 70, hit = 78, F = [[1.0, 0, 0.3], [2.2, 0, -0.9], [2.5, 0, 0.95]], k = 1 - smooth(88, 98, t);
      const pz = t < 60 ? act(t, [[0, DUCK], [10, { ...KNEEL, raiseR: 1.9, spreadR: -0.35 }], [20, { ...KNEEL, raiseR: 1.9, spreadR: -0.35 }], [30, DUCK]]) : clap(t, tc, DUCK);
      you(c, me, -0.35, pz, t, 2); clapped(c, me, -0.35, tc, t, 0.95);
      if (mine) { soundLie(c, S, 14, t, belief(t, 24, 40) * 0.34, k); if (!c.solid() && t > 12 && t < 26) { const u = smooth(12, 20, t), h = add(me, [0.5, 1.1, -0.2]); for (let i = 0; i < 5; i++) { const v = clamp(u * 1.25 - i * 0.06, 0, 1), p = add(lerp(h, S, v), [0, 1.3 * Math.sin(Math.PI * v), 0]); slit(c, p, 0.3 - 0.03 * i, 0.07, SAND, 0.9 * (1 - smooth(20, 26, t)) * (1 - i / 6)); } } }
      if (t >= tc && t < hit) { shadow(c, S, 1.6 * (1.5 - 0.5 * smooth(tc, hit, t)), smooth(tc, tc + 5, t)); if (c.glow()) flash(c, add(S, [0, 0.6, 0]), 0.5 + 0.12 * (t - tc), [1, 0.92, 0.82], 0.5 * smooth(tc, hit, t)); }
      F.forEach((p, i) => { const y0 = Math.PI + [0.4, -0.3, 0.1][i], y1 = yawTo(p, S), turn = smooth(26 + i * 2, 32 + i * 2, t), look = bump(t, 46, 52, 64, 70); foe(c, add(p, [0.35 * smooth(44, 60, t), 0, 0]), turnTo(y0, y1, turn) + 0.4 * look * Math.sin(t * 0.25 + i * 2), t, { seed: i, kind: i === 1 ? 'skeleton' : 'zombie', walk: t < 14 ? 0.5 : t > 44 && t < 60 ? 0.5 : false, cower: 0.75 * bump(t, 28 + i * 2, 33 + i * 2, 42, 50), hits: [[hit, 2.6 + 0.3 * i, true]], lift: 1.2, over: 16, dir: norm(add(mul(norm(sub(p, S)), 1), [0, 0, 0.25 * (i - 1)])), pose: { raiseR: i === 1 ? 0.3 : 1.2, raiseL: i === 1 ? 0.8 : 1.15 } }); });
      if (t >= hit) { const e = t - hit; if (c.glow()) { flash(c, add(S, [0, 0.7, 0]), 1.4 + 0.2 * e, [1, 0.86, 0.68], Math.max(0, 0.85 - e / 8)); flash(c, add(S, [0, 0.7, 0]), 0.9 + 0.3 * e, ROSE, 0.6 * Math.max(0, 1 - e / 12)); } if (c.soft()) for (let i = 0; i < 13; i++) { const a = hash(3, i) * TAU, r = 0.5 + 0.13 * e * (0.5 + hash(4, i)); c.glowAt(add(S, [Math.cos(a) * r, 0.5 + 0.07 * e * hash(5, i) + 0.4 * hash(6, i), Math.sin(a) * r]), 0.8 + 0.06 * e, i % 3 ? [0.86, 0.84, 0.82] : [0.6, 0.58, 0.57], 0.55 * Math.max(0, 1 - e / 26)); } rise(c, S, 2.3, 1.0, hit, t); }
    },
    air(c, t, eyes) {
      const top = 3.2, y = top * Math.sin(Math.PI * clamp((t - 8) / 34, 0, 1)), at = [mixN(-4.4, -2.0, smooth(8, 42, t)), y, 1.4], tc = 62, hit = 86, b = belief(t, 26, 46);
      const jump = { ...WIDE, raiseR: 1.9, legR: 0.5, legL: -0.3 }, pz = t < 50 ? act(t, [[4, STAND], [8, DUCK], [13, jump], [34, jump], [42, KNEEL], [50, STAND]]) : clap(t, tc);
      // it comes over once, left to right, and then back the other way for one of them
      const s1 = (t - 16) / 34, s2 = clamp((t - 56) / 54, 0, 1), g = [3.6, 0, 0.7], first = t < 54, k2 = (t - hit) / 24, W = first ? [mixN(-9, 11, s1), 5.4 - 2.9 * Math.sin(Math.PI * clamp(s1 * 1.05, 0, 1)), -0.2] : t < hit ? lerp([13, 6.8, -1.2], [g[0] + 0.2, 2.5, g[2]], (1 - (1 - clamp((t - 58) / 28, 0, 1)) ** 1.4)) : [g[0] - 7.5 * k2, 2.5 + 3.6 * easeOut(k2 * 0.8), g[2] - 1.5 * k2], drop = 104, flap = first ? 0.25 + 0.35 * Math.sin(t * 0.32) : 0.2 + 0.55 * Math.sin(t * 0.42), wy = first ? 0 : Math.PI - (t < hit ? 0.06 : -0.12);
      if (t > 14 && t < 118) lie(c, { boxes: wingsOf(W, wy, { flap, claws: first ? 0 : smooth(72, 84, t), s: 2.3 }), pos: [W[0], 0, W[2]], y0: W[1] - 0.9, H: 2.4, bh: 0.17, t0: 14, whole: t > 26, slide: 9, b, tc: t >= tc ? tc : null, tg: 112, eyes, r: 1.7, rz: 1.2, sh: 1.5, noline: true, amp: 0.1 }, t);
      you(c, at, 0, pz, t, 2, { ground: 0 }); clapped(c, at, 0, tc, t);
      const flatOut = (a, z) => ({ down: smooth(a, a + 5, t) * (1 - smooth(z, z + 10, t)) }), dn = i => flatOut(33 + i * 3, 60 + i * 4).down;
      [[2.0, -1.1, 0, 'zombie'], [g[0], g[2], 1, 'zombie'], [5.4, -0.5, 2, 'skeleton']].forEach(([x, z, i, kind]) => {
        const d = dn(i), taken = i === 1 && t >= hit, y0 = Math.PI; let p = [x, 0, z], pose = { tumble: -1.42 * d, raiseR: mixN(kind === 'zombie' ? 1.45 : 1.4, 2.9, d), raiseL: mixN(kind === 'zombie' ? 1.4 : 1.5, 2.9, d), spreadR: -0.2 * d, spreadL: -0.2 * d, headPitch: d > 0.5 ? -0.2 : 0 };
        if (taken) { const e = t - drop, kick = 0.6 * Math.sin(t * 0.8); if (e < 0) { p = add(W, [0.1, -2.75, 0]); pose = { raiseR: 2.7 + kick, raiseL: 2.7 - kick, spreadR: 0.5, spreadL: 0.5, legR: kick, legL: -kick, lean: 0.15 }; } else { const s = drop, k0 = (s - hit) / 24, w0 = [g[0] - 7.5 * k0, 2.5 + 3.6 * easeOut(k0 * 0.8), g[2] - 1.5 * k0], fy = Math.max(0.12, w0[1] - 2.75 - 0.05 * e * e), dnn = fy <= 0.13; p = [w0[0] - 0.12 * Math.min(e, 9), fy, w0[2]]; pose = { raiseR: 2.6, raiseL: 1.4, spreadR: 0.8, spreadL: 0.8, legR: 0.3, legL: -0.3, tumble: Math.min(1.45, e * 0.2) }; if (dnn) { K.chips(c, p, UP, drop + 8, t, DIRT, 10, 4); if (c.soft()) c.ringUp([p[0], 0.05, p[2]], 0.4 + 0.14 * (e - 8), 0.22, DIRT, 0.45 * Math.max(0, 1 - (e - 8) / 12)); } } }
        foe(c, p, y0, t, { kind, seed: i, walk: t < 26 ? 0.6 : false, pose, cower: taken ? 0 : 0.5 * bump(t, 70, 78, hit, hit + 14) * (i === 1 ? 1 : 0.8), gy: 0 });
      });
      land(c, [g[0], 1.6, g[2]], [-1, 0, 0], hit, t, 1.2, 3);
    },
    dodge(c, t, eyes) {
      const E = [1.35, 0, 0.1], P = [0.05, 0, 0.2], at = lerp(P, [-1.15, 0, 0.45], easeOut(clamp((t - 17) / 7, 0, 1))), tc = 66, hit = 74, on1 = bump(t, 26, 33, 92, 98), b = belief(t, 30, 58);
      const pz = t < 50 ? act(t, [[8, { ...STAND, raiseR: 0.9, raiseL: 0.9 }], [16, { ...STAND, raiseR: 0.9, raiseL: 0.9 }], [21, { ...DUCK, lean: -0.35 }], [28, { ...SHOW, raiseR: 1.6, spreadR: 0.1 }], [40, STAND]]) : clap(t, tc);
      you(c, at, -0.12, pz, t, 2); clapped(c, at, -0.12, tc, t);
      const shake = bump(t, 32, 37, 62, 70), sw = Math.max(smooth(12, 19, t) * (1 - smooth(20, 24, t)), 0), look = bump(t, 28, 33, 70, 76), yaw = Math.PI + 0.22 * shake * Math.sin(t * 0.7), bit = bump(t, hit, hit + 2, hit + 16, hit + 26);
      const pose = { raiseR: 1.4 - 1.0 * look, raiseL: 1.4 + 1.1 * sw - 0.75 * bump(t, 19, 22, 25, 29) - 0.1 * look + 0.22 * shake * Math.sin(t * 1.25), spreadL: 0.15 * look + 0.3 * shake * Math.sin(t * 0.9), spreadR: 0.8 * look, lean: 0.3 * bump(t, 19, 22, 25, 30) - 0.28 * look, legR: 0.3 * shake * Math.sin(t * 0.6), legL: -0.3 * shake * Math.sin(t * 0.6), headPitch: 0.12 * look, hurt: 0 };
      if (bit > 0) { pose.raiseL = mixN(pose.raiseL, 2.7, bit); pose.spreadL = 0.2; pose.lean = -0.35 * bit; }
      const p = foe(c, E, yaw, t, { hits: [[hit, 0.55, false], [hit + 14, 0.8, true]], dir: [1, 0, -0.1], pose, armour: { helmet: 1 }, lift: 0.1 });
      if (on1 > 0.02 && t < 98) { const ps = { ...pose }, full = { ...ps }, h = K.hand(p, yaw, full, -1), a = K.bodyPoint(p, yaw, [0, 1.28, -0.36], ps.lean), f = add(K.bodyPoint(p, yaw, [0.3, 1.62, 0], ps.lean), [0, 0, 0]), J = t >= hit - 3 && t < hit + 3 ? 1 : null, bx = snakeOn(a, h, t >= hit - 1 && t < hit + 12 ? add(h, mul(sub(f, h), 0.5)) : f, t, { jaw: J }); if (t < 88) lie(c, { boxes: bx, pos: [E[0] - 0.55, 0, 0.3], y0: 0.6, H: 1.6, bh: 0.055, t0: 25, climb: 5, slide: 5, spread: 0.35, part: 0.3, b, tc: t >= tc ? tc : null, tg: 84, eyes, r: 0.65, sh: 0.35, noline: true, amp: 0.045 }, t); if (t >= hit) land(c, h, [1, 0, 0], hit, t, 0.7, 3); }
    },
  });

  // ---------------------------------------------------------------- Come True
  const CT = {
    sprint: { cam: { target: [1.6, 0.7, -0.9], yaw: -Math.PI / 2 + 0.3, pitch: 0.5, dist: 7.8 }, beats: [[0, 'Three wolves out already, all believed'], [22, 'You run past the first. It comes true behind you'], [36, 'The second'], [50, 'The third. You never slowed down']] },
    hold: { cam: { target: [1.2, 0.95, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.24, dist: 6.8 }, beats: [[0, 'Hands together, and keep them there'], [22, 'It has a shadow, and it keeps it'], [30, 'Real for one bite'], [48, 'And the next'], [68, 'For as long as you hold on, up to four seconds'], [90, 'Let go']] },
    air: { cam: { target: [0.2, 1.7, 0], yaw: -Math.PI / 2 + 0.16, pitch: 0.24, dist: 7.8 }, beats: [[0, 'They\'re keeping an eye on the bull'], [34, 'You jump, and clap'], [42, 'It comes true upward'], [52, 'Everybody near it is in the air']] },
    sneak: { cam: { target: [0.6, 0.95, 0], yaw: -Math.PI / 2 + 0.14, pitch: 0.26, dist: 7.4 }, beats: [[0, 'It\'s quite sure about the wolf on the left'], [28, 'You take the wolf back, without a word'], [44, 'The next one starts where that one left off'], [66, 'A clap'], [74, 'Somebody else entirely']] },
    dodge: { cam: { target: [0.4, 0.95, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.2, dist: 5.2 }, beats: [[0, 'It winds up'], [18, 'You aren\'t there'], [20, 'So you say something else is'], [26, 'It has just punched an anvil'], [60, 'It\'ll be a moment']] },
  };
  scene({
    id: 'cometrue', name: 'Come True', kind: 'Core move · Level 1 · key 2', length: 116, night: false, cam: CT.sprint.cam, camFor: o => CT[o.how].cam,
    options: [{ key: 'how', label: 'Used', values: [['sprint', 'Sprinting'], ['hold', 'Hold'], ['air', 'In the air'], ['sneak', 'Sneaking'], ['dodge', 'After a dodge']] }],
    about: 'You say so, and it is. One clap, and the lie you\'re looking at gets a shadow; then for one blow it\'s real, and it lands as hard as it was believed. Hold your hands together and it stays real for up to four seconds. In the air, it comes true straight up. Run past your lies and each comes true as you pass. Sneak, and you take one back unseen: what they believed goes into the next one you tell. And right after a dodge, it\'s the empty air where you were standing that comes true.',
    beatsFor: o => CT[o.how].beats, beats: [[0, '']],
    build: ['Belief is one of three steps, and the blow is multiplied by it: 1, 2, 3', 'The shadow is the telegraph: every client sees it 8 ticks before the blow, friends and foes alike', 'For its one blow the lie is a real attacker with your name on it, so PvP rules, teams and claims all apply', 'Holding drains stamina and never restarts the recovery pause', 'The anvil is told and made true in the dodge\'s own evasion window. The blow that was meant for you is thrown back at whoever threw it'],
    draw(c, t) { this[this.opt.how](c, t); },
    sprint(c, t) {
      const x = -4.2 + 0.19 * t * smooth(-6, 10, t), at = [Math.min(x, 9), 0, 0.9], pz = running(t * 0.6), T = [22, 34.5, 47];
      T.forEach((tc, i) => { const L = [i * 2.4, 0, -0.55], hit = tc + 8, E = [i * 2.4 + 0.05, 0, -2.5], sp = spring(t, L, E, tc, hit), told = t >= tc; wolfLie(c, { pos: told ? sp.pos : L, yaw: -Math.PI / 2, pose: told ? sp.pose : { crouch: 0.7, jaw: 0.4, head: 0.05 * Math.sin(t * 0.2 + i) }, t0: -40, b: 1, tc: told ? tc : null, tg: hit + 18 }, t); foe(c, E, Math.PI / 2, t, { hits: [[hit, 2.4, true]], dir: [0.12, 0, -1], seed: i, cower: 0.5 * (1 - smooth(hit, hit + 3, t)), pose: { raiseR: 1.4 + 0.1 * Math.sin(t * 0.2 + i), raiseL: 1.35 } }); land(c, [i * 2.4, 1.15, -2.3], [0, 0, -1], hit, t, 1, 3 + i); });
      const snap = T.reduce((m, tc) => Math.max(m, bump(t, tc - 6, tc - 1, tc + 1, tc + 6)), 0);
      you(c, at, 0, mixPose(pz, { ...pz, raiseR: 1.5, spreadR: -0.2, raiseL: 1.4, spreadL: -0.4 }, snap), t, 3 * smooth(60, 90, t)); T.forEach(tc => clapped(c, [-4.2 + 0.19 * tc, 0, 0.9], 0, tc, t));
    },
    hold(c, t) {
      const at = [-1.9, 0, 1.0], tc = 22, tg = 92, E = [[1.9, 0, 0], [2.9, 0, -0.95], [3.2, 0, 0.9]], H = [30, 48, 68], S = [[0, 0, 0], [0.95, 0, 0], [1.6, 0, -0.45]];
      const pz = act(t, [[10, STAND], [18, WIDE], [22, CLAP], [86, { ...CLAP, lean: 0.2 }], [94, WIDE], [104, STAND]]), sp = hunt(t, S, E, H);
      wolfLie(c, { pos: sp.pos, yaw: sp.yaw, pose: sp.pose, t0: -40, b: 1, tc: t >= tc ? tc : null, tg }, t); you(c, at, -0.35, pz, t, 2); clapped(c, at, -0.35, tc, t);
      if (c.glow() && t > 22 && t < 94) { const h = add(at, add(mul(fwd(-0.35), 0.58), [0, 1.32, 0])), k = smooth(22, 28, t) * (1 - smooth(88, 94, t)); flash(c, h, 0.26 + 0.03 * Math.sin(t * 0.7), ROSE, 0.7 * k); for (let j = 0; j < 3; j++) slit(c, add(h, [0, 0.1 * (j - 1), 0]), 0.34 - 0.08 * Math.abs(j - 1) + 0.03 * Math.sin(t * 0.5 + j), 0.045, j === 1 ? ROSE : SAND, 0.7 * k); }
      E.forEach((p, j) => { foe(c, j ? walkTo(add(p, [2.6, 0, 0]), p, 4, 26 + j * 14, t) : p, Math.PI, t, { walk: j && t < 26 + j * 14, seed: j * 2, cower: 0.45 * bump(t, 6 + j * 12, 14 + j * 12, H[j], H[j] + 3), hits: [[H[j], 2.5, true]], dir: norm([1, 0, [0.05, -0.35, 0.3][j]]) }); land(c, add(p, [-0.2, 1.15, 0]), [1, 0, 0], H[j], t, 1, 3 + j); });
    },
    air(c, t) {
      const L = [0.4, 0, 0], tc = 36, hit = 42, y = 1.5 * Math.sin(Math.PI * clamp((t - 26) / 24, 0, 1)), at = [-3.2, y, 0.9], tip = 0.95 * bump(t, 40, 44, 52, 62), ly = 0.5 * Math.sin(Math.PI * clamp((t - 41) / 18, 0, 1)), low = 0.4 + 0.6 * smooth(30, 40, t) - 1.0 * smooth(41, 44, t), bp = [L[0], ly, L[2]];
      wolfLie(c, { boxes: bullOf(bp, 0.25 + 0.35 * smooth(40, 56, t), { seed: 1, low: clamp(low, 0, 1), tip, s: 1.3 }), pos: bp, H: 2.2, bh: 0.17, r: 1.45, rz: 0.95, sh: 0.95, t0: -40, b: 1, tc: t >= tc ? tc : null, tg: 66 }, t); you(c, at, -0.2, clap(t, tc, y > 0.1 ? { ...STAND, legR: 0.4, legL: -0.5 } : STAND), t, 2); clapped(c, at, -0.2, tc, t);
      [[2.3, 0, 0.3, 1, 0.1], [-0.4, 0, -1.5, -0.5, -0.8], [0.4, 0, 1.55, -0.1, 1]].forEach(([x, , z, dx, dz], i) => foe(c, [x, 0, z], yawTo([x, 0, z], L), t, { hits: [[hit + i, 1.5, true]], over: 26, lift: 3.1 - 0.4 * i, dir: norm([dx, 0, dz]), seed: i, cower: 0.4 * (1 - smooth(hit, hit + 3, t)), kind: i === 1 ? 'skeleton' : 'zombie' }));
      rise(c, L, 1.9, 3.2, hit, t);
    },
    sneak(c, t) {
      const at = [-0.4, 0, 1.8], A = [-1.9, 0, 0], B = [1.2, 0, 0], tc = 66, hit = 76, yaw = mixN(-2.35, -0.75, smooth(34, 46, t));
      wolfLie(c, { pos: A, yaw: Math.PI, pose: { crouch: 0.7, jaw: 0.35 }, t0: -40, b: 1, back: 28, from: at }, t);
      const run = clamp((t - hit + 6) / 6, 0, 1), bp = [B[0] + 1.0 * run + 0.6 * smooth(hit, hit + 14, t), 0, 0]; wolfLie(c, { boxes: bullOf(bp, 0, { seed: 3, low: 0.3 + 0.7 * smooth(60, 72, t) - 0.8 * smooth(hit, hit + 4, t), run: t > hit - 6 && t < hit + 12 ? t * 0.8 : null, s: 1.2 }), pos: bp, H: 2.0, bh: 0.155, r: 1.35, rz: 0.85, sh: 0.85, t0: 42, from: at, b: 0.9 + 0.1 * smooth(46, 60, t), tc: t >= tc ? tc : null, tg: 94 }, t);
      const pz = t < 56 ? act(t, [[0, STAND], [18, DUCK], [26, { ...DUCK, raiseR: 1.4, spreadR: 0.3 }], [34, { ...DUCK, raiseR: 0.5, raiseL: 0.6, spreadR: -0.5 }], [42, { ...DUCK, raiseR: 1.4, spreadR: 0.5 }], [54, STAND]]) : clap(t, tc);
      you(c, at, yaw, pz, t, 2); clapped(c, at, yaw, tc, t);
      if (c.glow() && t > 30 && t < 46) { const h = K.hand(at, yaw, pz, 1); flash(c, h, 0.3, ROSE, 0.8 * bump(t, 30, 36, 40, 46)); }
      const lost = bump(t, 38, 46, 96, 110); foe(c, [-4.0, 0, 0], 0, t, { cower: 0.5 * (1 - smooth(30, 40, t)), pose: { raiseR: mixN(1.45, 2.3, lost), raiseL: mixN(1.4, 0.1, lost), spreadR: -0.5 * lost, headPitch: -0.12 * lost, roll: 0.05 * lost * Math.sin(t * 0.15) } });
      foe(c, walkTo([6.6, 0, 0], [3.9, 0, 0], 6, 56, t), Math.PI, t, { walk: t < 56, seed: 2, cower: 0.5 * bump(t, 52, 60, hit, hit + 3), hits: [[hit, 2.6, true]], dir: [1, 0, -0.1], lift: 1.1 }); land(c, [3.5, 1.15, 0], [1, 0, 0], hit, t, 1.15, 4);
    },
    dodge(c, t) {
      const P = [0, 0, 0], E = [1.2, 0, 0], at = lerp(P, [-0.95, 0, -1.6], easeOut(clamp((t - 16) / 7, 0, 1))), hit = 26, tg = 72, ow = bump(t, hit, hit + 3, 62, 84), G = { ...STAND, raiseR: 1.0, raiseL: 1.1, spreadR: -0.15, spreadL: -0.15 };
      const pz = act(t, [[0, G], [14, G], [18, { ...DUCK, roll: -0.45 }], [22, WIDE], [24, CLAP], [36, CLAP], [46, STAND], [66, { ...STAND, raiseR: 1.5, spreadR: -0.75, headPitch: 0.05 }], [92, STAND]]), yaw = mixN(0, 0.85, smooth(18, 26, t));
      you(c, at, yaw, pz, t, 2); clapped(c, at, yaw, 24, t);
      lie(c, { boxes: anvilAt([0, 0, 0], 0).map(b => [add(mul(b[0], 1.35), [0.05, 0, 0]), mul(b[1], 1.35), b[2], b[3]]), pos: [0.05, 0, 0], H: 1.05, bh: 0.1, t0: 19, climb: 2, slide: 3, spread: 0.5, b: 0.6, tc: 21, tg, r: 0.95, sh: 0.62, line: 0.4 }, t);
      foe(c, [E[0] + 0.35 * smooth(hit, hit + 8, t), 0, 0], Math.PI, t, { armour: { helmet: 1, chest: 1 }, swings: [24], pose: ow > 0.02 ? { raiseR: 1.45 + 0.25 * ow * Math.sin(t * 1.9), raiseL: 1.4 - 0.3 * ow, spreadR: -0.45 * ow, spreadL: -0.5 * ow, lean: 0.5 * ow, legR: 0.25 * ow * Math.sin(t * 0.7), legL: -0.25 * ow * Math.sin(t * 0.7), headPitch: 0.2 * ow } : {} });
      if (t >= hit) { knock(c, [0.55, 0.95, 0], [1, 0, 0], hit, t, rgb(0x45474b), [1, 0.92, 0.75], 1.1, 5); if (c.glow()) struck(c, [0.25, 1.0, 0], [0, 0, 1], t - hit, ROSE, 1.7); }
    },
  });

  // ---------------------------------------------------------------- False Front
  const FFW = wallOf([1.1, 0, 0], 0, 5, 3, stonework, 0.5), FFH = houseOf([0, 0, 0], 5, 5, 3, { lit: true }), REALW = wallOf([4.1, 0, 0], 0, 9, 4, (i, j) => (hash(i + 31, j + 7) > 0.7 ? COBBLE : STONE), 0.5);
  const grassTile = (c, x, z) => { const h = 0.86 + 0.2 * hash(x * 31 + 7, z * 17 + 3); c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], [0.36 * h, 0.6 * h, 0.24 * h], 1); };
  const HOLE = { x0: 0, x1: 4, z0: -2, z1: 2 }, inHole = (x, z, m = 0) => x >= HOLE.x0 && x < HOLE.x1 + m && z >= HOLE.z0 && z < HOLE.z1;
  /** Grass with a hole in it, its earth sides and its floor. */
  function holed(c, deep) { if (!c.solid()) return; for (let x = -26; x < 26; x++) for (let z = -26; z < 14; z++) if (!inHole(x, z)) grassTile(c, x, z); const { x0, x1, z0, z1 } = HOLE; for (let y = 0; y < deep; y++) { const col = (i, j) => mul(y === 0 ? DIRT : STONE, (0.62 - 0.07 * y) * (0.9 + 0.2 * hash(i * 7 + y, j * 3))); for (let x = x0; x < x1; x++) { c.box([x + 0.5, -y - 0.5, z0 - 0.5], 0.5, 0.5, 0.5, 0, 0, 0, col(x, 1), 1); c.box([x + 0.5, -y - 0.5, z1 + 0.5], 0.5, 0.499, 0.5, 0, 0, 0, col(x, 2), 1); } for (let z = z0; z < z1; z++) { c.box([x0 - 0.5, -y - 0.5, z + 0.5], 0.5, 0.499, 0.5, 0, 0, 0, col(3, z), 1); c.box([x1 + 0.5, -y - 0.5, z + 0.5], 0.5, 0.499, 0.5, 0, 0, 0, col(4, z), 1); } } c.box([(x0 + x1) / 2, -deep - 0.5, 0], 2, 0.5, 2, 0, 0, 0, mul(STONE, 0.3), 1); }
  /** A painted doorway: a dark arch with a passage running back to a light, w wide and h high, on a wall whose face is at x. */
  function doorway(c, x, z, w, h, t, k, mine) {
    if (c.solid() || k <= 0.01) return; const soft = c.soft(), N = 5;
    for (let i = 0; i <= N; i++) { const s = 1 - i / (N + 1) * 0.86, W = w / 2 * s, y0 = 0.02 + (1 - s) * h * 0.42, y1 = h * (0.42 + 0.58 * s), wv = mine ? 0.1 * waver(i * 2, t) : 0, X = x - 0.01 - 0.004 * i, col = i === N ? [1, 0.86, 0.6] : mixc([0.05, 0.045, 0.06], [0.5, 0.4, 0.28], (i / N) ** 1.6); if (soft) c.quad([X, y0, z - W + wv], [X, y1, z - W + wv], [X, y1, z + W + wv], [X, y0, z + W + wv], col, k, k, k, k); else if (i === N) flash(c, [X - 0.05, (y0 + y1) / 2, z + wv], 0.5, [1, 0.75, 0.45], 0.4 * k); }
    if (!soft && mine) for (let j = 0; j < 8; j++) { const y = 0.2 + j * h / 8, wv = 0.12 * waver(j, t); c.line([x - 0.06, y, z - w / 2 + wv], [x - 0.06, y, z + w / 2 + wv], 0.045, SAND, 0.34 * k, 0.34 * k); }
  }
  const FF = {
    wall: { cam: { target: [1.2, 1.1, 0], yaw: -Math.PI / 2 + 0.52, pitch: 0.34, dist: 8.6 }, beats: [[0, 'You, a friend, and two of them coming'], [16, 'A wall, made of whatever you were looking at'], [44, 'They can\'t see past it, and won\'t walk into it. You can'], [58, 'Your friend shoots straight through'], [84, 'You clap. The wall gets a shadow'], [92, 'And comes down, for real']] },
    house: { cam: { target: [0, 1.4, 0.4], yaw: -Math.PI / 2 + 0.42, pitch: 0.36, dist: 12.4 }, beats: [[0, 'Hold it, and a house folds up round you'], [30, 'Nobody\'s home, as far as they can tell'], [60, 'They wander by'], [84, 'You clap'], [92, 'Every wall of it goes outward']] },
    door: { cam: { target: [1.4, 1.2, -0.3], yaw: -Math.PI / 2 + 0.62, pitch: 0.3, dist: 8.8 }, beats: [[0, 'A solid wall ahead, and two of them behind'], [22, 'You paint a doorway on it'], [44, 'And step aside at the last moment'], [59, 'The first one finds out'], [69, 'So does the second']] },
    pit: { cam: { target: [2.0, 0.1, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.52, dist: 9.4 }, beats: [[0, 'Open ground, and three of them coming'], [14, 'Sneak, and there\'s a pit there now'], [48, 'They stop at the edge, and look for a way round'], [74, 'You clap'], [82, 'The ground they stopped on was the edge of it']] },
  };
  scene({
    id: 'falsefront', name: 'False Front', kind: 'Core move · Level 3 · key 3', length: 128, night: false, ground: false, cam: FF.wall.cam, camFor: o => FF[o.how].cam,
    options: [{ key: 'how', label: 'Used', values: [['wall', 'Tap'], ['house', 'Hold'], ['door', 'Sprinting'], ['pit', 'Sneaking']] }, EYES],
    about: 'A piece of the world that isn\'t there. Tap for a wall made of the blocks you were looking at. Foes can\'t see past it and walk round it; you and your friends see, shoot and step straight through. Hold it and a small house folds up round you. Running, you paint a doorway on a real wall and turn aside. Sneaking, you make a pit where there\'s ground, or ground where there\'s a pit. And any of them can come true, for one blow.',
    beatsFor: o => FF[o.how].beats, beats: [[0, '']],
    build: ['No blocks are placed, ever. The picture is drawn by each player\'s own game from a shape the server names', 'Mobs that believe it get it as an obstacle in their path-finding and as something that blocks sight; nothing else in the game sees it', 'It can\'t be put over a door, a chest, a bed, a sign, lava, fire or a deadly drop, and anybody can walk through it'],
    stage(c, opt) { if (opt.how === 'pit') holed(c, 4); else K.ground(c); if (opt.how === 'door') { real(c, REALW); real(c, treeOf(-3, -7)); } if (opt.how === 'house') { real(c, treeOf(-6, -6, 4)); real(c, treeOf(7.2, -5.4, 3.2)); } },
    draw(c, t) { this[this.opt.how](c, t, this.opt.eyes, this.opt.eyes === 'yours'); },
    wall(c, t, eyes, mine) {
      const tc = 84, hit = 95, base = [1.6, 0, 0], b = belief(t, 38, 78), at = [-1.7, 0, 0.9], fell = easeIn(clamp((t - 88) / 7, 0, 1)) * Math.PI / 2, gone = smooth(104, 118, t);
      const pz = t < 60 ? act(t, [[8, STAND], [15, { ...SWEEP, spreadR: 0.9 }], [24, { ...SWEEP, spreadR: -0.6 }], [38, STAND]]) : clap(t, tc);
      you(c, at, 0.05, pz, t, 2); clapped(c, at, 0.05, tc, t);
      const draw0 = act(t, [[38, STAND], [50, { raiseR: 1.5, raiseL: 1.5, spreadR: -0.35, spreadL: 0.05, lean: -0.05 }], [58, { raiseR: 1.5, raiseL: 1.5, spreadR: -0.35, spreadL: 0.05, lean: -0.05 }], [62, { raiseR: 1.4, raiseL: 1.5, spreadR: 0.4, spreadL: 0.05, lean: -0.02 }], [80, STAND]]), F = [-1.9, 0, -1.15], aim = yawTo(F, [4.2, 0, -1.3]);
      pal(c, F, aim, draw0, { bow: true });
      if (t >= 58 && t < 66) { const p = lerp([-1.3, 1.35, -1.15], [4.2, 1.35, -1.3], (t - 58) / 7); K.arrow(c, p, [1, 0, -0.02]); }
      struck(c, [1.1, 1.35, -1.2], [1, 0, 0], t - 61, SAND, 1.3);
      if (t >= 14 && t < tc) { const m = t - 14; if (mine) glassLie(c, FFW, [1.1, 0, 0], 3, t, b, { made: m, from: [-2.6, 0, 0.6], r: 1.0, rz: 2.9, bh: 0.3 }); else lie(c, { boxes: FFW, pos: [1.1, 0, 0], t0: 14, b, eyes, H: 3, bh: 0.3 }, t); }
      if (t >= tc && gone < 1) {
        const M = rotZ(-fell), bx = turned(FFW, base, M).map(x => [add(x[0], [0, 0.5 * Math.sin(Math.min(fell, Math.PI / 2)) , 0]), mul(x[1], 1), x[2], x[3]]), k = smooth(tc, tc + 6, t);
        if (gone <= 0) { real(c, bx); lightUp(c, bx, 3, ROSE, u => 0.42 * fade(t - tc, 12, 1, 8) * (0.4 + 0.6 * u)); } else cut(c, bx, { bh: 0.25, at: i => (i < 0 ? null : { o: [0, -gone * 0.4, (i % 2 ? 1 : -1) * gone * 2.2], ghost: gone > 0.15, a: (c.soft() ? 0.7 : 0.05) * (1 - gone), tint: [SAND, 0.3], cap: [SAND, 0.35 * (1 - gone)] }) });
        if (c.soft()) for (const [w, a] of [[3.1, 0.3], [2.7, 0.22]]) c.quad([1.6, 0.024, -w + 0.4], [1.6, 0.024, w - 0.4], [1.6 + w * k, 0.024, w - 0.4], [1.6 + w * k, 0.024, -w + 0.4], BLACK, a * (1 - gone), a * (1 - gone), a * (1 - gone), a * (1 - gone));
      }
      const walkY = [2.55, 0, mixN(0.5, 1.7, smooth(50, 80, t))], feel = smooth(40, 48, t);
      foe(c, t < 42 ? walkTo([6.6, 0, 0.6], [2.55, 0, 0.5], 4, 42, t) : walkY, Math.PI, t, { walk: t < 42 || t > 50 && t < 80 ? 0.7 : false, pose: { raiseR: 1.45 + 0.3 * feel * Math.sin(t * 0.35), raiseL: 1.45 - 0.3 * feel * Math.sin(t * 0.35), spreadR: 0.3 * feel, spreadL: 0.3 * feel }, hits: [[hit, 0.5, true]], dir: [1, 0, 0], lift: 0.01, over: 4 });
      foe(c, walkTo([7.4, 0, -1.6], [4.2, 0, -1.3], 4, 50, t), Math.PI, t, { kind: 'skeleton', walk: t < 50, seed: 2, pose: { raiseR: 0.3, raiseL: 1.4 }, hits: [[65, 1.5, true]], dir: [1, 0, -0.05] });
      if (t >= 65) knock(c, [4.1, 1.3, -1.3], [-1, 0, 0], 65, t, DIRT, [1, 0.9, 0.8], 0.7, 4);
      if (t >= hit) { land(c, [3.0, 0.5, 0], [1, 0, 0], hit, t, 1.7, 3); for (const z of [-1.6, 0, 1.6]) K.chips(c, [2.6, 0.2, z], UP, hit, t, STONE, 7, 5 + z, 18, 0.24); if (c.soft()) c.ringUp([3, 0.05, 0], 1.2 + 0.2 * (t - hit), 0.5, DIRT, 0.4 * Math.max(0, 1 - (t - hit) / 14)); }
    },
    house(c, t, eyes, mine) {
      const tc = 84, hit = 92, b = belief(t, 40, 80), pz = t < 70 ? act(t, [[0, STAND], [8, WIDE], [26, WIDE], [40, STAND]]) : clap(t, tc), show = mine || t < 12 || t >= hit;
      if (show) { you(c, [-0.5, 0, 0.3], 1.1, pz, t, 2); pal(c, [0.75, 0, -0.35], 1.4, t >= hit ? { ...STAND, raiseR: 1.2 } : { ...DUCK, headPitch: 0 }); } if (mine || t >= hit) clapped(c, [-0.5, 0, 0.3], 1.1, tc, t);
      if (t < hit) {
        const m = t - 6;
        if (t < tc) { if (m >= 0) { if (mine) glassLie(c, FFH, [0, 0, 0], 5.4, t, b, { made: m, r: 3.6, bh: 0.34, dim: 0.22, a: 0.9 }); else lie(c, { boxes: FFH, pos: [0, 0, 0], t0: 6, b, eyes, H: 5.4, bh: 0.34 }, t); } }
        else { shadow(c, [0, 0, 0], 4.4, smooth(tc, tc + 6, t)); if (mine) glassLie(c, FFH, [0, 0, 0], 5.4, t, 1, { r: 3.6, k: 1 }); else real(c, FFH); lightUp(c, FFH, 5.4, ROSE, u => (mine ? 0.14 : 0.4) * Math.exp(-(((u * 9 - (t - tc) * 1.6) / 2) ** 2)) + (mine ? 0.02 : 0.08)); }
      } else { real(c, burst(FFH, [0, 0, 0], t - hit, { far: 2.4, up: 1.0, end: 20 })); rise(c, [0, 0, 0], 3.6, 1.6, hit, t); }
      [[-7.4, 3.2, 5.8, 3.5, 0, 88], [7.6, 4.4, -0.6, 4.1, 1, 70], [6.4, -1.4, 3.6, -0.3, 2, 58]].forEach(([x0, z0, x1, z1, s, tw], i) => { const p = walkTo([x0, 0, z0], [x1, 0, z1], 6, tw, t), y = yawTo([x0, 0, z0], [x1, 0, z1]), d = norm([p[0], 0, p[2]]), look = i ? smooth(tw, tw + 10, t) : 0; foe(c, p, turnTo(y, yawTo(p, [0, 0, 0]), look * 0.8), t, { walk: t < tw, seed: s, hits: [[hit + 1 + i, 2.6, true]], dir: d, kind: i === 1 ? 'skeleton' : 'zombie', pose: i === 1 ? { raiseR: 0.3, raiseL: 0.9 } : { raiseR: 1.3, raiseL: 1.25 } }); });
    },
    door(c, t, eyes, mine) {
      const X = s => -5.6 + 0.2 * s, turn = 40, at = t < turn ? [X(t), 0, 0] : lerp([X(turn), 0, 0], [3.2, 0, -2.5], easeOut(clamp((t - turn) / 13, 0, 1))), k = smooth(20, 32, t) * (1 - smooth(74, 88, t));
      const pz = t < turn ? (t > 16 && t < 32 ? { ...running(t * 0.6), raiseR: 1.5, spreadR: 0.5 * Math.sin(t * 0.6) } : running(t * 0.6)) : act(t, [[turn, running(t * 0.6)], [54, { ...STAND, spreadR: 0.5, spreadL: 0.5, lean: -0.05 }], [80, STAND], [92, { ...STAND, raiseR: 1.4, spreadR: 0.5 }]]);
      you(c, at, t < turn ? 0 : mixN(-0.7, Math.PI * 0.62, smooth(48, 58, t)), pz, t, 2);
      doorway(c, 3.58, 0, 1.7, 2.5, t, k, mine); if (mine) { pool(c, [3.0, 0, 0], 0.6, k, t, belief(t, 28, 60), 1.1); if (c.glow() && t > 20 && t < 34) { const h = K.hand(at, 0, pz, 1); for (let i = 0; i < 3; i++) { const y = 0.5 + i * 0.8, u = smooth(20 + i * 2, 28 + i * 2, t); c.line(h, lerp(h, [3.55, y, 0], u), 0.05, SAND, 0.05, 0.4 * (1 - smooth(28, 34, t))); } } }
      for (const i of [0, 1]) { const s = t - 14 - i * 9, stop = i ? 2.35 : 3.2, hitT = (stop + 5.6) / 0.2 + 14 + i * 9, x = Math.min(X(s), stop), e = t - hitT; foe(c, [x, 0, i ? 0.25 : -0.05], 0, t, { pose: e < 0 ? { ...running(s * 0.6 + i), raiseR: 1.5, raiseL: 1.4, lean: 0.2 } : { raiseR: 2.6, raiseL: 2.6, spreadR: 0.9, spreadL: 0.9, lean: 0 }, hits: e >= 0 ? [[hitT, 0.5, false], [hitT + 11, 0.7, true]] : [], dir: [-1, 0, 0.1 - 0.4 * i], lift: 0.1 }); if (e >= 0) knock(c, [stop + 0.3, 1.4, 0], [-1, 0, 0], hitT, t, STONE, [1, 0.9, 0.8], i ? 0.7 : 1.2, 5 + i); }
    },
    pit(c, t, eyes, mine) {
      const tc = 74, hit = 82, at = [-1.7, 0, 0.3], pz = t < 60 ? act(t, [[0, STAND], [8, KNEEL], [18, { ...KNEEL, raiseR: 0.3, spreadR: 0.7 }], [34, KNEEL], [46, STAND]]) : clap(t, tc), k = smooth(12, 24, t), b = belief(t, 34, 70), open = t >= tc, shut = smooth(112, 122, t);
      you(c, at, 0, pz, t, 2); clapped(c, at, 0, tc, t);
      const covered = mine ? !open || shut > 0 : t < 14 || shut > 0;
      if (c.solid() && covered) for (let x = 0; x < 4; x++) for (let z = -2; z < 2; z++) grassTile(c, x, z);
      if (!mine && t >= 14 && t < 22 && c.solid()) for (let x = 0; x < 4; x++) for (let z = -2; z < 2; z++) if ((x + 0.5) / 4 > (t - 14) / 8) grassTile(c, x, z);
      // the edge itself: real grass until it comes true, when it goes too
      if (c.solid() && t >= hit) for (let z = -2; z < 2; z++) c.box([4.5, 0.006, z + 0.5], 0.5, 0.004, 0.5, 0, 0, 0, mul(DIRT, 0.4), 1);
      if (mine && !open && k > 0) {
        if (c.soft()) for (let i = 0; i < 9; i++) { const u = i / 9, m = 0.12 * waver(i, t) * (1 - b * 0.8), q = 1 - 0.09 * i, z0 = -2 * q + m, z1 = 2 * q + m, x0 = 2 - 2 * q, x1 = 2 + 2 * q, a = 0.3 * k; c.quad([x0, 0.03 + i * 0.002, z0], [x0, 0.03 + i * 0.002, z1], [x1, 0.03 + i * 0.002, z1], [x1, 0.03 + i * 0.002, z0], mixc(DIRT, [0.03, 0.03, 0.05], 0.4 + 0.6 * u), a, a, a, a); }
        const rim = mixc(SAND, ROSE, b), e = [[0, -2], [4, -2], [4, 2], [0, 2]]; if (!c.solid()) for (let i = 0; i < 4; i++) for (let j = 0; j < 8; j++) { const A = e[i], B = e[(i + 1) % 4], p = u => [mixN(A[0], B[0], u) + 0.09 * waver(j + i, t), 0.05, mixN(A[1], B[1], u) + 0.09 * waver(j + i + 4, t)]; c.line(p(j / 8), p((j + 1) / 8), 0.12, rim, (c.soft() ? 0.75 : 0.22) * k, (c.soft() ? 0.75 : 0.22) * k); }
      }
      if (open && shut <= 0) { if (c.glow()) { const e = t - tc, a = 0.7 * Math.max(0, 1 - e / 16); for (const y of [-0.05, -1, -2]) for (const [A, B] of [[[0, -2], [4, -2]], [[4, -2], [4, 2]], [[0, 2], [4, 2]], [[0, -2], [0, 2]]]) c.line([A[0], y - 0.12 * e, A[1]], [B[0], y - 0.12 * e, B[1]], 0.12, ROSE, a, a); } }
      [[8.4, -1.1, 4.6, -1.0, 46], [8.9, 0.3, 4.6, 0.25, 50], [8.2, 1.6, 4.55, 1.45, 48]].forEach(([x0, z0, x1, z1, tw], i) => {
        const e = t - hit - i * 1.5, f = clamp(e / 12, 0, 1), p = walkTo([x0, 0, z0], [x1, 0, z1], 4, tw, t), x = p[0] - 1.6 * easeOut(clamp(e / 9, 0, 1)), y = -3.99 * f * f, tilt = 0.28 * smooth(tw, tw + 5, t) * (1 - smooth(tw + 12, tw + 20, t)); if (shut >= 1) return;
        foe(c, [x, y, z1 === p[2] ? p[2] : p[2]], Math.PI, t, { walk: t < tw, seed: i * 2, noshadow: e > 2, kind: i === 1 ? 'skeleton' : 'zombie', pose: e > 0 ? { raiseR: 2.6, raiseL: 2.4, spreadR: 0.8, spreadL: 0.8, legR: 0.5 * Math.sin(t), legL: -0.5 * Math.sin(t), tumble: 1.2 * f } : { lean: tilt, headPitch: 0.35 * smooth(tw, tw + 5, t), raiseR: i === 1 ? 0.3 : mixN(1.45, 0.5, smooth(tw, tw + 6, t)), raiseL: i === 1 ? 1 : mixN(1.4, 0.4, smooth(tw, tw + 6, t)) } });
      });
      if (t >= hit) K.chips(c, [4.3, 0.1, 0], [-1, 0.4, 0], hit, t, DIRT, 14, 5, 20, 0.14);
    },
  });

  // ---------------------------------------------------------------- Turncoat: one blow that never happened
  /** One arm of a body, as boxes (no chest armour). */
  const armOf = (kind, pos, yaw, pose, left) => { const B = body(kind, pos, yaw, pose), i = (kind === 'hero' ? 6 : 5) + (left ? 2 : 0); return B.slice(i, i + 2); };
  /** An axe in a hand (side 1 the right, -1 the left). */
  function axeOf(pos, yaw, pose, side = 1) {
    const raise = side > 0 ? pose.raiseR || 0 : pose.raiseL || 0, spread = side > 0 ? pose.spreadR || 0 : pose.spreadL || 0, M = mm(rotY(-yaw), mm(rotZ(-(pose.lean || 0)), mm(rotX(-side * spread), rotZ(raise)))), h = K.hand(pos, yaw, pose, side), IR = rgb(0xa9afb5);
    return [[[0.2, 0, 0], [0.52, 0.035, 0.035], LOG], [[0.6, -0.13, 0], [0.1, 0.2, 0.03], IR], [[0.6, -0.3, 0], [0.15, 0.05, 0.022], mul(IR, 1.12)]].map(([p, q, col]) => [add(h, mv(M, p)), q, M, col]);
  }
  /**
   * Its own arm, striking somebody it never struck. mine: as you and friends see it, over the real one; k: how much of it has slid in; b belief;
   * tr: ticks since it was told true, or -1.
   */
  function falseArm(c, kind, pos, yaw, pose, left, k, t, o = {}) {
    if (k <= 0.02) return; const boxes = [...armOf(kind, pos, yaw, pose, left), ...(o.axe ? axeOf(pos, yaw, pose, left ? -1 : 1) : [])], d = sub(c.camera(), pos), l = Math.hypot(d[0], d[2]) || 1, sd = [-d[2] / l, 0, d[0] / l], b = o.b || 0, col = mixc(SAND, ROSE, b), w = o.tr >= 0 ? 0 : 1 - 0.75 * b;
    cut(c, boxes, { bh: 0.075, at: i => ({ o: mul(sd, 0.085 * w * waver(i * 1.4, t * 1.3) + (i % 2 ? 1 : -1) * 0.8 * (1 - k)), a: 0.05 * w, tint: [col, 0.16 * w + 0.2 * (1 - k)], cap: w > 0.05 || k < 1 ? [col, 0.5] : null }) });
    if (o.tr >= 0 && o.tr < 12 && c.glow()) for (const q of boxes) c.glowAt(q[0], 0.35, ROSE, 0.5 * (1 - o.tr / 12));
  }
  /** The pose of an arm held out level at something rel round from the way the body faces (left below 0). */
  const reach = rel => { const r = Math.PI / 2 - Math.min(Math.abs(rel), 1.95), s = 1.52 * smooth(0, 0.5, Math.abs(rel)); return rel < 0 ? { raiseL: r, spreadL: s } : { raiseR: r, spreadR: s }; }, wound = rel => (rel < 0 ? { raiseL: 2.75, spreadL: 0.45, lean: -0.05 } : { raiseR: 2.75, spreadR: 0.45, lean: -0.05 });
  /** One foe's real blow on another: chips and a small flash. */
  /** A solid blow: chips, a flash, and thick streaks thrown off the struck face. */
  function knock(c, at, n, t0, t, col, glow, size = 1, seed = 7) {
    const e = t - t0; if (e < 0 || e > 18) return; const N = norm(n), A = basis(N), u = easeOut(clamp(e / 9, 0, 1));
    if (c.glow()) c.glowAt(at, 0.8 * size * (1 + e * 0.06), glow, 0.9 * Math.max(0, 1 - e / 8));
    if (!c.solid() && e < 10) for (let i = 0; i < 6; i++) { const q = i / 6 * TAU + hash(seed, i) * 0.7, lean = 0.75 + 0.5 * hash(i, seed), d = norm(add(mul(N, 0.55), mul(sub(on([0, 0, 0], A, q, 1), [0, 0, 0]), lean))), r0 = size * (0.12 + 0.75 * u), r1 = r0 + size * (0.42 + 0.2 * hash(seed + 3, i)) * (1 - 0.8 * u); c.ribbonW([add(at, mul(d, r0)), add(at, mul(d, r0 * 0.4 + r1 * 0.6)), add(at, mul(d, r1))], [0.01, 0.07 * size * (1 - 0.6 * u), 0.012], glow, [0, (c.soft() ? 0.8 : 0.75) * (1 - e / 10), 0]); }
    K.chips(c, at, n, t0, t, col, 8, seed);
  }
  function thud(c, at, dir, t0, t, k = 0.7, seed = 1) { const e = t - t0; if (e < 0 || e > 14) return; K.chips(c, at, dir, t0, t, DIRT, 6, seed); if (c.glow()) flash(c, at, 0.45 * k, [1, 0.88, 0.74], 0.9 * Math.max(0, 1 - e / 5)); struck(c, at, dir, e, [1, 0.93, 0.85], 0.8 * k); }
  /** Where a blow that isn't there lands: level dashes that part and thin out, across the way it came. */
  function struck(c, at, dir, e, col = SAND, k = 1) {
    if (c.solid() || e < 0 || e > 11) return; const d = norm([dir[0], 0, dir[2]]), s = [-d[2], 0, d[0]], u = easeOut(e / 11), a = (c.soft() ? 0.85 : 0.7) * (1 - smooth(3, 11, e));
    for (let i = 0; i < 4; i++) { const y = (i - 1.5) * 0.13 * k, w = (0.2 + 0.12 * Math.sin(Math.PI * (i + 0.5) / 4)) * k * (0.6 + 0.8 * u), off = (i % 2 ? 1 : -1) * 0.3 * k * u, m = add(at, add(mul(s, off), add(mul(d, 0.14 * u * k), [0, y, 0]))); c.ribbonW([-1, 0, 1].map(x => add(m, mul(s, x * w))), [0.008, 0.045 * k * (1 - 0.5 * u), 0.008], col, [0, a, 0]); }
  }
  /** The road a false blow takes, from hand to whoever is meant to have had it: sand, then rose. */
  function sweepOf(c, f, t, t0, t1, col, k = 1) { if (c.solid() || t < t0 || t > t1 + 9) return; const P = [], W = [], A = []; for (let i = 0; i <= 10; i++) { const s = Math.min(t, t1) - (10 - i) * 0.55; if (s < t0 - 1) continue; P.push(f(s)); W.push(0.16 * (i / 10)); A.push((c.soft() ? 0.55 : 0.4) * (i / 10) * k * (1 - smooth(t1, t1 + 9, t))); } if (P.length > 1) c.ribbonW(P, W, col, A); }
  const TC = {
    tap: { cam: { target: [0.75, 1.0, 0.2], yaw: -Math.PI / 2 + 0.1, pitch: 0.24, dist: 6 }, beats: [[0, 'Three of them, all friends'], [18, 'You point one out'], [26, 'It never moved. They all saw it move'], [44, 'So they go for it'], [60, 'It would like to explain'], [72, 'You clap'], [80, 'And that blow lands, as hard as it really hits']] },
    hold: { cam: { target: [0.9, 0.9, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.42, dist: 7.2 }, beats: [[0, 'Five of them'], [14, 'One seems to hit another'], [24, 'Who seems to hit the next'], [54, 'And so on, right round'], [66, 'Nobody can remember who started it'], [92, 'You can']] },
    sprint: { cam: { target: [1.5, 0.95, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.34, dist: 6.6 }, beats: [[0, 'Two of them, side by side'], [26, 'You run between them'], [44, 'Each is sure it was the other'], [62, 'It gets out of hand'], [84, 'You were only passing']] },
    air: { cam: { target: [1.5, 1.5, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.24, dist: 8.2 }, beats: [[0, 'Two of them, and an archer'], [10, 'You jump'], [18, 'An arrow comes down that nobody shot'], [32, 'They all saw who shot it'], [58, 'It never even drew'], [70, 'That\'s what they all say']] },
  };
  scene({
    id: 'turncoat', name: 'Turncoat', kind: 'Core move · Level 6 · key 4', length: 124, night: false, cam: TC.tap.cam, camFor: o => TC[o.how].cam,
    options: [{ key: 'how', label: 'Used', values: [['tap', 'Tap'], ['hold', 'Hold'], ['sprint', 'Sprinting'], ['air', 'In the air']] }, EYES],
    about: 'A lie about who did it. A foe seems to turn and strike the one beside it. It never moved, but its friends all saw it, and they go for it. Hold it, and one more joins in every half second until it\'s a brawl. Run between two of them, and each is sure it was the other. In the air, an arrow that was never there drops on one of them, and they all saw which archer shot it. Clap while it lasts, and the blow they saw lands, as hard as that foe really hits.',
    beatsFor: o => TC[o.how].beats, beats: [[0, '']],
    build: ['The false blow is one more arm pose drawn over the real model, for about a second. There\'s never a second body', 'Its side goes for it through the same hook captives and thralls use (Captives.hunt), so gifted mobs and raids answer too', 'What comes true is the foe\'s own attack damage, with your name on it. Start it with the biggest thing in the room', 'An enemy player\'s side sees one false blow and nothing else. It never touches their controls'],
    stage(c) { real(c, treeOf(-4.4, -6)); real(c, treeOf(7.2, -5.4, 3)); },
    draw(c, t) { this[this.opt.how](c, t, this.opt.eyes === 'yours'); },
    tap(c, t, mine) {
      const at = [-2.0, 0, 1.5], tc = 72, hit = 80, A = [0.95, 0, -0.5], B = [2.3, 0, 0.55], C = [2.9, 0, -1.7], YA = yawTo(A, at), YB = yawTo(B, at), b = belief(t, 26, 50), tr = t >= tc ? t - tc : -1;
      const pz = t < 58 ? act(t, [[4, STAND], [14, { ...SHOW, raiseR: 1.35, spreadR: -0.3 }], [22, { ...SHOW, raiseR: 1.55, spreadR: 0.35 }], [40, STAND]]) : clap(t, tc); you(c, at, -0.45, pz, t, 2); clapped(c, at, -0.45, tc, t);
      const up = wound(-1), blow = reach(wrap(yawTo(A, B) - YA)), fp = act(t, [[18, up], [27, up], [32, blow], [40, blow], [52, up], [tc, up], [hit - 2, up], [hit, blow], [hit + 10, blow]]), k = smooth(18, 24, t) * (1 - smooth(92, 98, t));
      const yA = turnTo(YA, yawTo(A, B), smooth(60, 68, t) * (1 - smooth(70, 74, t)) * 0.6), shrug = bump(t, 56, 60, 68, 74), pa = { raiseL: 0.35 + 0.8 * shrug, raiseR: 0.4 + 0.8 * shrug, spreadR: 0.5 * shrug, spreadL: 0.15 + 0.5 * shrug, headPitch: -0.1 * shrug }, common = { armour: { helmet: 1 }, walk: t < 24, hits: [[52, 0.1, false], [58, 0.1, false], [66, 0.1, false]], dir: norm([-1, 0, -0.7]) }, Ap = walkTo([3.4, 0, -1.9], A, -10, 20, t);
      if (mine) { const p = foe(c, Ap, yA, t, { ...common, pose: pa }); real(c, axeOf(p, yA, pa, -1)); pool(c, p, 0.95, k * 0.9, t, b); falseArm(c, 'zombie', p, yA, fp, true, k, t, { axe: true, b, tr }); }
      else { const sw = k > 0.5 && (t < 46 || t >= tc) ? { ...pa, ...fp } : pa, p = foe(c, Ap, yA, t, { ...common, pose: sw }); real(c, axeOf(p, yA, sw, -1)); }
      const far = q => { const h = K.hand(A, YA, q, -1); return add(h, mul(norm(sub(h, add(A, [0, 1.4, 0]))), 0.6)); }, road = s => far(act(s, [[27, up], [32, blow]])), road2 = s => far(act(s, [[hit - 2, up], [hit, blow]])); if (mine) sweepOf(c, road, t, 27, 32, SAND); sweepOf(c, road2, t, hit - 2, hit, ROSE, 1.3);
      if (mine) struck(c, add(B, [-0.25, 1.35, -0.2]), [1, 0, 0.8], t - 32, SAND);
      if (tr >= 0) shadow(c, lerp(A, B, 0.55), 0.5 * (1.8 - 0.8 * smooth(tc, hit, t)), smooth(tc, tc + 5, t) * (1 - smooth(92, 98, t)));
      const wince = bump(t, 32, 34, 38, 46), yB = turnTo(YB, yawTo(B, A), smooth(36, 44, t));
      foe(c, walkTo([4.9, 0, -0.6], B, -10, 22, t), yB, t, { walk: t < 26, seed: 2, swings: [51, 65], hits: [[hit, 2.2, true]], dir: norm([1, 0, 0.7]), pose: { lean: -0.3 * wince } });
      foe(c, walkTo([5.2, 0, -3.0], C, -6, 26, t), turnTo(yawTo(C, at), yawTo(C, A), smooth(38, 46, t)), t, { walk: t < 30, seed: 4, kind: 'skeleton', pose: { raiseR: 0.4 + 1.1 * smooth(44, 50, t), raiseL: 1.4 * smooth(38, 46, t) + 0.2 } });
      for (const h of [52, 66]) thud(c, [1.25, 1.3, -0.25], [1, 0, 0.7], h, t, 0.9, h); if (t >= 51 && t < 58) K.arrow(c, lerp(add(C, [-0.4, 1.35, 0.3]), add(A, [0.25, 1.3, -0.25]), (t - 51) / 7), norm(sub(A, C))); thud(c, add(A, [0.25, 1.3, -0.25]), [1, 0, -0.6], 58, t, 0.8, 3);
      land(c, add(B, [-0.15, 1.2, -0.1]), [1, 0, 0.7], hit, t, 1.15, 3);
    },
    hold(c, t, mine) {
      const P = [[0.9, 0, 0.9], [2.4, 0, 1.4], [3.3, 0, 0.1], [2.4, 0, -1.25], [0.9, 0, -0.85]], out = smooth(82, 118, t), at = lerp([-2.5, 0, 0.5], [-4.0, 0, 1.3], out), beat = P.map((_, i) => 14 + i * 10);
      const wag = beat.reduce((m, x) => Math.max(m, bump(t, x - 5, x, x + 3, x + 7)), 0), pz = t < 70 ? mixPose(mixPose(STAND, { ...SHOW, raiseR: 1.0, spreadR: 0.1 }, smooth(6, 12, t) * (1 - smooth(62, 70, t))), { ...SHOW, raiseR: 1.75, spreadR: 0.35 }, wag) : t < 82 ? STAND : { ...walking(t * 0.18), raiseR: 0.35, raiseL: 0.35, spreadR: -0.12, spreadL: -0.12 }; you(c, at, mixN(-0.05, Math.PI - 0.5, smooth(76, 86, t)), pz, t, 3 - 0.55 * beat.filter(x => t > x).length);
      P.forEach((p, i) => {
        const T = beat[i], j = (i + 1) % 5, h = (i + 4) % 5, to = yawTo(p, P[j]), from = yawTo(p, P[h]), busy = smooth(beat[h] + 5, beat[h] + 11, t), y0 = Math.PI + 0.12 * (i - 2), y = turnTo(y0, i === 0 ? turnTo(from, to, smooth(64, 72, t)) : from, i === 0 ? smooth(57, 63, t) : busy), seed = i, late = t > 60;
        const sw = [beat[h] + 14, beat[h] + 30, beat[h] + 46, beat[h] + 60].map(x => (i === 0 ? x + 2 : x)).filter(x => x < 118), got = [T + 15, T + 31, T + 47, T + 61].filter(x => x < 118).map(x => [x, 0.05, false]), k = smooth(T - 5, T, t) * (1 - smooth(T + 12, T + 18, t));
        // the false arm reaches from where it stands to the next one along
        const rel = wrap(to - y), left = rel < 0, fp = act(t, [[T - 5, wound(rel)], [T, wound(rel)], [T + 5, reach(rel)]]);
        const o = { seed, kind: i === 3 ? 'skeleton' : 'zombie', swings: sw, hits: got, dir: norm(sub(p, P[h])), pose: i === 3 ? { raiseR: 1.0, raiseL: 0.8 } : {} };
        if (mine) { const q = foe(c, p, y, t, o); if (k > 0.02) { pool(c, q, 0.8, k * 0.9, t, 0.4); falseArm(c, i === 3 ? 'skeleton' : 'zombie', q, y, fp, left, k, t, { b: 0.35 }); } } else foe(c, p, y, t, k > 0.5 ? { ...o, pose: { ...o.pose, ...fp } } : o);
        if (mine) struck(c, add(lerp(p, P[j], 0.74), [0, 1.35, 0]), norm(sub(P[j], p)), t - T - 5, SAND);
        got.forEach(([x]) => thud(c, add(lerp(p, P[j], 0.25), [0, 1.3, 0]), norm(sub(P[j], p)), x, t, 0.8, i + x));
      });
    },
    sprint(c, t, mine) {
      const X = s => -6 + 0.19 * s, x = Math.min(X(t), 5.0), at = [x, 0, 0], stop = 58, pz = t < stop ? running(t * 0.6) : act(t, [[stop, running(stop * 0.6)], [stop + 9, { ...STAND, lean: -0.12 }], [stop + 20, STAND], [92, STAND], [102, { ...STAND, raiseR: 0.6, raiseL: 0.6, spreadR: 0.8, spreadL: 0.8 }]]); you(c, at, mixN(0, Math.PI, smooth(64, 74, t)), pz, t, 2);
      const Z = [[1.4, 0, -1.0], [1.4, 0, 1.0]];
      Z.forEach((p, i) => {
        const s = i ? -1 : 1, near = lerp(p, [1.4, 0, p[2] * 0.62], smooth(54, 64, t)), y = turnTo(turnTo(Math.PI, 0, smooth(36, 45, t)), s * Math.PI / 2, smooth(52, 60, t)), k = smooth(40, 44, t) * (1 - smooth(56, 62, t)), left = i === 1, rel = left ? -1.57 : 1.57, fp = act(t, [[40, wound(rel)], [46, wound(rel)], [50, reach(rel)]]);
        const sw = i ? [66, 82, 98] : [74, 90, 106], got = (i ? [75, 91, 107] : [67, 83, 99]).map(h => [h, 0.08, h > 98]), o = { seed: i * 2, swings: sw, hits: got, dir: [0, 0, -s], pose: { headPitch: 0 } };
        if (mine) { const q = foe(c, near, y, t, o); if (k > 0.02) { pool(c, q, 0.85, k * 0.9, t, 0.4); falseArm(c, 'zombie', q, y, fp, left, k, t, { b: 0.35 }); } } else foe(c, near, y, t, k > 0.5 ? { ...o, pose: { ...o.pose, ...fp } } : o);
        got.forEach(([h]) => thud(c, [1.4, 1.35, -0.1 * s], [0.4, 0, s], h, t, 0.9, h));
      });
      if (mine) for (const s of [1, -1]) struck(c, [1.4, 1.35, 0.55 * s], [0, 0, s], t - 50, SAND);
    },
    air(c, t, mine) {
      const y = 1.9 * Math.sin(Math.PI * clamp((t - 10) / 26, 0, 1)), at = [-2.7, y, 0.9], S = [5.3, 0, -0.8], A = [1.7, 0, 0.55], B = [2.9, 0, -1.3], fly = clamp((t - 18) / 10, 0, 1), from = add(S, [-0.4, 1.5, 0.1]), aim = add(A, [0.15, 1.5, 0]), arc = u => add(lerp(from, aim, u), [0, 2.5 * Math.sin(Math.PI * u), 0]);
      const jump = { ...WIDE, raiseR: 2.4, spreadR: 0.2, raiseL: 0.6, legR: 0.45, legL: -0.4 }; you(c, at, -0.05, act(t, [[5, STAND], [9, DUCK], [14, jump], [28, { ...jump, raiseR: 1.3, spreadR: -0.2 }], [37, KNEEL], [46, STAND], [84, STAND], [94, { ...STAND, raiseR: 0.4, raiseL: 0.4, spreadR: -0.3, spreadL: -0.3 }]]), t, 2);
      if (t >= 18 && t < 62) { const u = fly, p = u < 1 ? arc(u) : aim, d = u < 1 ? norm(sub(arc(Math.min(1, u + 0.02)), arc(Math.max(0, u - 0.02)))) : norm(sub(aim, arc(0.94))), s = shim(); K.arrow(s, sub(p, mul(d, 0.85)), d); const gone = smooth(50, 60, t); cut(c, s.B.map(q => [q[0], mul(q[1], mine ? 1.35 : 1), q[2], q[3]]), { bh: 0.05, at: i => ({ o: mine ? [0, 0, 0.05 * waver(i, t * 1.5) + (i % 2 ? 1 : -1) * gone * 0.7] : [0, 0, 0], ghost: gone > 0.5, a: 0.1 * (1 - gone), tint: mine ? [SAND, 0.3] : null, cap: mine ? [SAND, 0.6 * (1 - gone)] : null }) }); }
      if (mine) sweepOf(c, s => arc(clamp((s - 18) / 10, 0, 1)), t, 18, 28, SAND); if (mine) struck(c, aim, norm(sub(aim, from)), t - 28, SAND);
      const turn = smooth(32, 42, t), goA = lerp(A, [4.35, 0, -0.35], smooth(40, 66, t)), goB = lerp(B, [4.75, 0, -1.65], smooth(42, 62, t)), h = [68, 78, 90];
      foe(c, goA, turnTo(Math.PI, yawTo(A, S), turn), t, { walk: t > 40 && t < 66, swings: [67, 89], pose: { lean: -0.25 * bump(t, 28, 30, 34, 40) } }); foe(c, goB, turnTo(Math.PI, yawTo(goB, S), turn), t, { walk: t > 42 && t < 62, seed: 2, swings: [77, 90] });
      const no = bump(t, 42, 48, 62, 68); foe(c, S, Math.PI + 0.35 * no * Math.sin(t * 0.55), t, { kind: 'skeleton', seed: 4, hits: [[h[0], 0.12, false], [h[1], 0.12, false], [h[2], 1.9, true]], dir: [1, 0, 0.1], pose: { raiseR: 0.3 + 0.9 * no, raiseL: 0.7 + 0.4 * no, spreadR: 0.5 * no, spreadL: 0.4 * no } });
      h.forEach((x, i) => thud(c, add(S, [-0.25, 1.3, 0]), [1, 0, 0.2], x, t, i === 2 ? 1.3 : 0.8, x));
    },
  });

  // ---------------------------------------------------------------- Tall Tale: a giant, as far up as they believe it
  const TT = {
    tap: { cam: { target: [1.2, 3.7, 0], yaw: -Math.PI / 2 + 0.22, pitch: 0.11, dist: 14.5 }, beats: [[0, 'Four of them'], [10, 'There\'s a boot'], [36, 'They believe it, so there\'s more'], [58, 'And more, and it bends down and looks at them'], [96, 'You clap, and the shadow of a boot falls on them'], [110, 'One stamp']] },
    hold: { cam: { target: [1.0, 3.7, 0], yaw: -Math.PI / 2 + 0.18, pitch: 0.13, dist: 18.5 }, beats: [[0, 'Hold it, and it walks where you look'], [24, 'One slow stride at a time'], [44, 'With everybody running ahead of it'], [80, 'Let go, and this step is the one that\'s true'], [90, 'And that\'s the slowest of them']] },
    sprint: { cam: { target: [0.8, 4.2, 0], yaw: -Math.PI / 2 + 0.24, pitch: 0.16, dist: 20 }, beats: [[0, 'Five of them, between you and where you\'re going'], [14, 'It strides along over your head, a leg on each side of you'], [44, 'They find they\'re needed elsewhere'], [92, 'Thank you. That\'ll do']] },
    air: { cam: { target: [1.4, 3.1, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.16, dist: 14.5 }, beats: [[0, 'You jump'], [14, 'And so, by the look of it, does somebody else'], [30, 'You clap on the way down'], [42, 'Flat'], [70, 'It was only ever a hand']] },
  };
  const LEGH = 15.2 / 16, STANDG = { legR: 0.1, legL: -0.08, spreadR: 0.3, spreadL: 0.3, raiseR: 0.1, raiseL: 0.05 };
  /** One stride of the giant: how far its hips have come (dx) says how its legs stand. */
  function stride(dx, k) { const L = LEGH * k, half = 2 * L * Math.sin(0.5), ph = Math.PI * dx / half, s = Math.sin(ph), q = Math.cos(ph); return { p: { legR: 0.5 * s, legL: -0.5 * s, kneeR: 0.75 * Math.max(0, q), kneeL: 0.75 * Math.max(0, -q), raiseR: -0.35 * s + 0.1, raiseL: 0.35 * s + 0.1, spreadR: 0.22, spreadL: 0.22, headPitch: 0.35, lean: 0.05 }, y: -L * (1 - Math.cos(0.5 * s)) * 0.92 }; }
  /** Foes that throw themselves out of the way to either side when something big comes along +x. list: [x, z, side]; te(x): when it gets there. */
  function partWays(c, t, list, te0, at, far = 3.6, up0 = 34) { list.forEach(([fx, fz, w], i) => { const te = te0(fx), k = easeOut(clamp((t - te) / 11, 0, 1)), up = smooth(te + up0, te + up0 + 12, t), p = [fx + 0.5 * k, 0.55 * Math.sin(Math.PI * clamp((t - te) / 11, 0, 1)), fz + w * far * k], y = turnTo(Math.PI, w * Math.PI / 2, k); foe(c, p, turnTo(y, yawTo(p, at), up), t, { seed: i, cower: 0.6 * bump(t, te - 18, te - 8, te, te + 5), kind: i === 1 || i === 4 ? 'skeleton' : 'zombie', pose: { tumble: 1.35 * k * (1 - up), raiseR: mixN(1.45, 2.8, k * (1 - up)), raiseL: mixN(1.4, 2.6, k * (1 - up)) } }); if (k > 0.9) K.chips(c, [p[0], 0.1, p[2]], UP, te + 10, t, DIRT, 6, i + 3); }); }
  scene({
    id: 'talltale', name: 'Tall Tale', kind: 'Core move · Level 10 · key 5', length: 146, night: false, cam: TT.tap.cam, camFor: o => TT[o.how].cam,
    options: [{ key: 'how', label: 'Used', values: [['tap', 'Tap'], ['hold', 'Hold'], ['sprint', 'Sprinting'], ['air', 'In the air']] }, EYES],
    about: 'Everybody was told about the giant when they were small. First there\'s only a boot. As they believe it there\'s more: the knee, the belt, and then it bends down and looks at them. It\'s only there as far up as they believe it, and above that there\'s nothing but hot air. Foes run from it. Clap, and it has one stamp in it. Hold the key and it walks where you look. Sprint, and it strides along over your head. Jump, and it\'s only a hand, coming down where you\'re going to land.',
    beatsFor: o => TT[o.how].beats, beats: [[0, '']],
    build: ['Our own model, cut off at the height belief has climbed to, with heat over the cut. It never pushes anything', 'Indoors it stops at the ceiling, so there you mostly get boots', 'The stamp\'s shadow is the size of its reach, so what you see is what will be hit', 'Bosses stand their ground. It\'s only a story'],
    draw(c, t) { this[this.opt.how](c, t, this.opt.eyes); },
    tap(c, t, eyes) {
      const k = 3.6, tc = 96, hit = 110, at = [-3.1, 0, 2.0], b = belief(t, 26, 84), show = 0.23 * smooth(10, 20, t) + 0.23 * smooth(34, 46, t) + 0.54 * smooth(56, 72, t), bend = bump(t, 72, 84, 92, 100), up = bump(t, 98, 104, 107, 110), dn = smooth(106, 110, t);
      const g = { ...STANDG, lean: 0.62 * bend - 0.1 * up + 0.12 * dn, headPitch: 0.35 * smooth(60, 72, t) + 0.25 * bend, raiseR: 0.1 + 0.95 * bend, raiseL: 0.05 + 0.95 * bend, spreadR: 0.3 + 0.25 * up, spreadL: 0.3 + 0.25 * up, legR: 0.1 + 1.15 * up * (1 - dn) + 0.5 * dn, kneeR: 1.0 * up * (1 - dn), legL: -0.08 - 0.45 * dn }, G = [-0.2 + 1.9 * smooth(101, 110, t), -0.52 * dn, -0.95], F = [4.25, 0, -0.05];
      const pz = t < 70 ? act(t, [[0, STAND], [8, KNEEL], [18, { ...SHOW, raiseR: 1.3 }], [32, STAND], [54, { ...SHOW, raiseR: 1.6 }], [68, { ...SHOW, raiseR: 2.7, spreadR: 0.4 }]]) : t < 84 ? act(t, [[70, { ...SHOW, raiseR: 2.7, spreadR: 0.4 }], [82, STAND]]) : clap(t, tc);
      you(c, at, -0.15, pz, t, 2); clapped(c, at, -0.15, tc, t); tallLie(c, G, 0, k, g, show, { b, tc, tg: 126, eyes }, t);
      if (t >= tc && t < 134) { const u = smooth(tc, hit - 1, t); shadow(c, F, mixN(3.4, 2.4, u), u * (1 - smooth(hit + 12, hit + 22, t)) * 0.95); }
      [[2.9, -0.8, 0], [3.3, 0.75, 1], [4.2, -0.3, 2], [3.9, 1.6, 3]].forEach(([x, z, s], i) => { const p = [x + 1.0 * smooth(22, 40, t) + 0.45 * smooth(54, 76, t), 0, z], cw = bump(t, 22 + i * 3, 32 + i * 3, hit, hit + 3); foe(c, p, Math.PI, t, { seed: s, walk: t > 22 && t < 40 || t > 54 && t < 76 ? 0.7 : false, cower: 0.55 * cw + 0.4 * bump(t, 70, 80, hit, hit + 3), kind: i === 2 ? 'skeleton' : 'zombie', hits: [[hit + i, 2.8, true]], dir: norm([Math.max(0.25, p[0] - F[0] + 0.6), 0, p[2] - F[2]]), lift: 1.1, over: 17 }); });
      land(c, [4.7, 0.7, 0], [1, 0, 0.1], hit, t, 2.2, 3); if (t >= hit) { rise(c, F, 2.6, 1.0, hit, t); for (let i = 0; i < 5; i++) K.chips(c, [F[0] + 1.8 * Math.cos(i * 1.3), 0.1, F[2] + 1.4 * Math.sin(i * 1.3)], UP, hit, t, DIRT, 6, i + 4, 20, 0.26); }
    },
    hold(c, t, eyes) {
      const k = 3.6, v = 0.105, half = 2 * LEGH * k * Math.sin(0.5), hit = Math.round(12 + half * 2.5 / v), tc = hit - 11, dx = v * (Math.min(t, hit) - 12), s = stride(dx, k), G = [-5.6 + dx, s.y, -0.85], b = belief(t, 18, 50), show = 0.3 * smooth(6, 14, t) + 0.7 * smooth(22, 52, t), at = [-5.4, 0, 3.0], F = [-5.6 + half * 2.5 + LEGH * k * Math.sin(0.5) + 0.5, 0, 0.05];
      const lead = { ...STAND, raiseR: 1.5 + 0.12 * Math.sin(t * 0.2), spreadR: 0.35 - 0.5 * smooth(20, hit, t), lean: 0.05 }; you(c, at, mixN(0.1, -0.28, smooth(20, 80, t)), act(t, [[0, STAND], [10, { ...lead, raiseR: 2.5 }], [24, lead], [tc, lead], [tc + 5, { ...STAND, raiseR: 0.5, spreadR: 0.5 }], [tc + 20, STAND]]), t, 2);
      tallLie(c, G, 0, k, s.p, show, { b, tc, tg: hit + 16, eyes }, t); if (t >= tc && t < hit + 26) { const u = smooth(tc, hit - 1, t); shadow(c, F, mixN(3.2, 2.2, u), u * (1 - smooth(hit + 10, hit + 22, t)) * 0.95); }
      [[-1.0, 0.3, 0, 0.077], [0.2, -0.9, 1, 0.098], [0.6, 1.4, 2, 0.1], [1.7, 0.1, 3, 0.106]].forEach(([x, z, sd, sp], i) => { const go = smooth(18 + i * 2, 26 + i * 2, t), x1 = Math.min(x + sp * Math.max(0, t - 22 - i), 11), slow = i === 0; foe(c, [slow ? Math.min(x1, F[0] - 0.2) : x1, 0, z], turnTo(Math.PI, 0, go), t, { seed: sd, kind: i === 1 ? 'skeleton' : 'zombie', pose: go > 0.5 && (!slow || t < hit) ? { ...running(t * 0.5 + i), raiseR: 2.4 + 0.4 * Math.sin(t * 0.5 + i), raiseL: 2.4 - 0.4 * Math.sin(t * 0.5 + i), headPitch: 0 } : {}, cower: go < 0.5 ? 0.6 * smooth(10, 18, t) : 0, hits: slow ? [[hit, 1.2, true]] : [], dir: [1, 0, 0.6], lift: 0.8 }); });
      land(c, [F[0] + 0.4, 0.7, 0], [1, 0, 0.1], hit, t, 2.1, 3); if (t >= hit) rise(c, F, 2.4, 1.0, hit, t);
    },
    sprint(c, t, eyes) {
      const k = 4.6, v = 0.17, X = -8 + v * Math.min(t, 92), dx = v * Math.min(t, 92), s = stride(dx, k), show = (0.35 * smooth(6, 14, t) + 0.65 * smooth(16, 44, t)), at = [X + 0.2, 0, 0];
      you(c, at, mixN(0, Math.PI, smooth(104, 114, t)), t < 92 ? running(t * 0.55) : act(t, [[92, running(92 * 0.55)], [100, { ...STAND, lean: -0.12 }], [112, STAND], [118, { ...STAND, raiseR: 2.4, spreadR: 0.3 }]]), t, 2);
      tallLie(c, [X - 0.1, s.y, 0], 0, k, s.p, show, { b: belief(t, 14, 44), tg: 98, eyes }, t);
      partWays(c, t, [[0.2, 0.45, 1], [1.4, -0.5, -1], [2.6, 0.25, 1], [3.8, -0.2, -1], [5.0, 0.7, 1]], fx => (fx + 8) / v - 24, at, 3.9, 40);
    },
    air(c, t, eyes) {
      const k = 8, tc = 28, hit = 42, up = clamp((t - 8) / 34, 0, 1), top = 1.55, H = [3.0, 0, 0], x = mixN(-3.4, 3.1, smooth(0, 1, up)), y = t < hit ? 6.0 * Math.sin(Math.PI * Math.min(up, 1) * 0.93) + top * smooth(0.7, 1, up) - 6 * Math.sin(Math.PI * 0.93) * smooth(0.9, 1, up) : t < 72 ? top : Math.max(0, top - 0.05 * (t - 72) ** 2), at = [x, Math.max(0, y), 0.1];
      const jump = { raiseR: 2.4, raiseL: 2.3, spreadR: 0.4, spreadL: 0.4, legR: 0.6, legL: -0.3, lean: 0.1 }, pz = act(t, [[3, STAND], [8, DUCK], [14, jump], [22, { ...WIDE, legR: 0.5, legL: -0.3 }], [28, { ...CLAP, legR: 0.5, legL: -0.3 }], [36, { ...jump, lean: 0.2 }], [42, KNEEL], [54, KNEEL], [64, STAND]]);
      const yh = t < hit ? mixN(6.4, 0, easeIn(clamp((t - 24) / 18, 0, 1))) : 0, b = belief(t, 16, 28), gone = t >= 70 ? t - 70 : -1, boxes = handOf([H[0], yh, 0], 0, k, 0.18 * (1 - smooth(38, 42, t))), d = sub(c.camera(), H), l = Math.hypot(d[0], d[2]), sd = [-d[2] / l, 0, d[0] / l], made = t - 13, theirs = eyes === 'theirs', col = mixc(SAND, ROSE, t >= tc ? 1 : b);
      if (made > 0 && gone < 24) { if (t < hit + 2 && !theirs || gone >= 0) pool(c, H, 2.3 * smooth(0, 8, made), smooth(0, 8, made) * (gone < 0 ? 1 : 1 - smooth(10, 24, gone)), t, b, 1.6);
        cut(c, boxes, { bh: 0.24, at: i => { const yy = i * 0.24 - yh, m = clamp((made - clamp(yy / 9, 0, 1) * 5) / 6, 0, 1); if (m <= 0) return null; const w = t >= tc ? 0 : 1 - b, hz = smooth(5.2, 8.5, yy); if (hz > 0.96) return null; let off = mul(sd, (i % 2 ? 1 : -1) * (1 - easeOut(m)) * 2 + 0.22 * w * waver(i, t) + 0.9 * hz * waver(i, t)); if (gone >= 0) { const e = Math.max(0, gone - 1), dr = Math.min(Math.max(0, i * 0.24), 0.02 * e * e * 1.6); if (i * 0.24 - dr <= 0.02 && gone > 4) return null; off = add(off, [0, -dr, 0]); off = add(off, mul(sd, (i % 2 ? 1 : -1) * easeOut(gone / 10) * (0.8 + 1.6 * hash(17, i)))); } const lit = !theirs && (w > 0.05 || m < 1) || hz > 0.1 || gone >= 0; return { o: off, a: theirs ? 0 : 0.03 * w, tint: [hz > 0.05 ? DAWN : col, 0.12 * w * (theirs ? 0 : 1) + 0.4 * hz], cap: lit ? [hz > 0.1 ? DAWN : col, 0.45] : null }; } });
        if (gone < 0) heat(c, [H[0] - 5.6, yh + 4.6, 0], 2.6, 2.4, 1.1 * smooth(0, 8, made), t, DAWN, 6); if (t >= tc && t < tc + 12) lightUp(c, boxes, 7, ROSE, u => 0.4 * Math.exp(-(((u * 9 - (t - tc) * 1.6 + 1) / 1.6) ** 2)), yh); }
      if (t >= tc) shadow(c, [3.5, 0, 0], mixN(4.4, 2.7, smooth(tc, hit, t)), smooth(tc, hit - 4, t) * (1 - smooth(70, 78, t)));
      you(c, at, 0, pz, t, 1, { ground: t >= hit && t < 76 ? top : 0 }); clapped(c, at, 0, tc, t);
      [[2.2, -0.7, 0], [3.6, 0.8, 1], [4.9, -0.3, 2]].forEach(([x0, z, sd2], i) => { const fl = smooth(hit - 1, hit + 1, t), look = smooth(18 + i * 2, 24 + i * 2, t); if (t >= hit && t < 73) return; foe(c, [x0, 0, z], Math.PI, t, { seed: sd2, kind: i === 2 ? 'skeleton' : 'zombie', cower: 0.75 * look * (1 - fl), pose: { headPitch: -0.6 * look, tumble: 1.45 * fl, raiseR: 1.4 + 0.9 * fl, raiseL: 1.4 + 0.4 * fl, spreadR: 0.8 * fl, spreadL: 0.8 * fl } }); });
      const run = smooth(30, 52, t); foe(c, [mixN(6.2, 9.4, run), 0, 1.4], turnTo(Math.PI, 0.2, smooth(26, 34, t)), t, { seed: 5, pose: t > 28 && t < 52 ? { ...running(t * 0.5), raiseR: 2.4, raiseL: 2.4 } : {}, cower: 0.5 * bump(t, 18, 24, 28, 34) });
      if (t >= hit) { rise(c, [3.4, 0, 0], 3.0, 0.9, hit, t); land(c, [5.2, 0.5, 0], [1, 0, 0], hit, t, 2.0, 3); for (let i = 0; i < 6; i++) K.chips(c, [3.4 + 2.6 * Math.cos(i * 1.05), 0.1, 1.9 * Math.sin(i * 1.05)], UP, hit, t, DIRT, 6, i + 4, 20, 0.26); }
    },
  });

  // ---------------------------------------------------------------- Heatstroke, and Only Light
  scene({
    id: 'heatstroke', name: 'Heatstroke, then Only Light', kind: 'The overcharge and its price · keys 1 and 2 together', length: 150, night: false,
    cam: { target: [0.2, 1.05, 0], yaw: -Math.PI / 2 + 0.16, pitch: 0.3, dist: 9 },
    options: [{ key: 'end', label: 'Who touches you', values: [['friend', 'A friend'], ['foe', 'A foe']] }],
    about: 'Every shimmer out, and every one of them believed. Press Cry Wolf and Come True together, and for eight seconds a lie is true the moment you tell it. But the air is lying to you now as well: the marks that told you what was yours are gone, and there are things at the edge of your sight that nobody put there. Then it breaks, and the joke\'s on you. You\'re the one who isn\'t there. You have no shadow, and your hands go through everything, until somebody touches you.',
    beatsFor: o => [[0, 'Everything\'s out, and everything\'s believed'], [14, 'Heatstroke: a wolf, and it\'s true already'], [31, 'So is a bull'], [42, 'So is a boot'], [53, 'So is an anvil. You can\'t tell them apart from anything now'], [74, 'It breaks. You\'re only light'], [86, 'Your own fist goes through'], ...(o.end === 'friend' ? [[106, 'A friend puts a hand on your shoulder'], [112, 'And there you are']] : [[106, 'It hits you, and finds out you\'re there'], [112, 'That one lands twice as hard']])],
    beats: [[0, '']],
    build: ['While it lasts the lie flag is taken off your own client too, so you get exactly what foes get', 'The things at the edge are drawn on your screen only and never on a radar, a Jade plate or anybody else\'s screen', 'Only Light: you can\'t strike, use, mine or pick up; nothing can hurt you but a touch; it can\'t be started inside a wall or over a drop, and you don\'t fall through the floor'],
    draw(c, t) {
      const { end } = this.opt, me = [0, 0, 0], over = 74, back = 108, F = [[2.6, 0, 0.5], [-2.5, 0, 0.9], [0.9, 0, -2.2], [-1.9, 0, -1.7]], T = [22, 33, 44, 55], only = smooth(over, over + 6, t) * (1 - smooth(back, back + 4, t)), on = bump(t, 12, 20, 70, 78);
      const yaw = T.reduce((y, x, i) => turnTo(y, yawTo(me, F[i]), smooth(x - 7, x, t)), 0), y2 = turnTo(yaw, 0, smooth(76, 84, t));
      let pz = act(t, [[0, STAND], [8, WIDE], [13, CLAP], [18, WIDE], [70, { ...WIDE, raiseR: 1.0, raiseL: 1.0 }], [76, { ...DUCK, raiseR: 0.2, raiseL: 0.2 }], [82, STAND], [85, CUT0], [89, CUT1], [96, { ...STAND, raiseR: 0.9, raiseL: 0.9, spreadR: -0.15, spreadL: -0.15, headPitch: 0.35 }], [106, { ...STAND, raiseR: 0.9, raiseL: 0.9, spreadR: -0.15, spreadL: -0.15, headPitch: 0.35 }], [116, STAND]]);
      T.forEach(x => { pz = mixPose(pz, { ...SHOW, raiseR: 1.6 }, bump(t, x - 6, x, x + 3, x + 7)); });
      const at = end === 'foe' ? add(me, [-1.9 * easeOut(clamp((t - back) / 10, 0, 1)), 0, 0]) : me; if (end === 'foe' && t >= back) pz = { ...pz, lean: -0.5 * bump(t, back, back + 3, back + 14, back + 26), raiseR: 1.6 * bump(t, back, back + 3, back + 10, back + 22), raiseL: 1.4 * bump(t, back, back + 3, back + 10, back + 22), hurt: fade(t - back, 9, 0.6, 7) };
      // the air itself: broad sheets of heat across everything
      if (on > 0) { for (const [x, z, w, h] of [[-3.4, -2.5, 2.6, 3], [3.2, -2.8, 2.6, 3.2], [0, -3.6, 3, 3.6]]) heat(c, [x, 0, z], w, h, 0.9 * on, t + x * 9, DAWN, 6); if (c.glow()) c.glowAt([0, 1.2, 0], 3.2, SAND, 0.12 * on); clapped(c, me, 0, 13, t); }
      if (only > 0.02) { faint(c, 'hero', at, y2, pz, only, t, { a: 0.42 }); if (c.glow()) pool(c, at, 1.15, only, t, 0); if (c.soft()) pool(c, at, 1.15, only, t, 0); reflect(c, body('hero', at, y2, pz), at, 1.15, only, t); } else you(c, at, y2, pz, t, on > 0 ? 0 : t < 12 ? 0 : 2);
      // four lies, each one true as it's told: a wolf, a bull, a boot and an anvil
      const dirOf = i => norm(sub(F[i], me)), told = (i, bx, pos, H, bh, sh, o = {}) => { if (t >= T[i]) lie(c, { boxes: bx, pos, H, bh, t0: T[i], climb: 2, slide: 4, b: 1, eyes: 'theirs', tc: T[i], tg: T[i] + 22, sh, noline: true, ...o }, t); };
      { const h = T[0] + 8, L = sub(F[0], mul(dirOf(0), 2.1)), sp = spring(t, L, F[0], T[0], h); told(0, wolfOf(sp.pos, sp.yaw, { s: WS, ...sp.pose }), sp.pos, 1.64, 0.14, 0.7); }
      { const h = T[1] + 8, d = dirOf(1), run = clamp((t - T[1] - 2) / 6, 0, 1), p = add(sub(F[1], mul(d, 2.6 - 1.2 * run)), mul(d, 0.5 * smooth(h, h + 12, t))); told(1, bullOf(p, yawTo(me, F[1]), { seed: 1, s: 1.15, low: 1 - 0.9 * smooth(h - 1, h + 3, t), run: t < h + 8 ? t * 0.9 : null }), p, 1.95, 0.155, 0.8); }
      { const h = T[2] + 8, y = 3.4 * (1 - easeIn(clamp((t - T[2]) / 8, 0, 1))), k = 3.2, p = [F[2][0] - 0.4, y, F[2][2] - 0.8]; told(2, giantOf(p, 0, k, {}).filter(b => b[0][1] - y < 0.33 * GH(k) && b[0][2] > p[2]), [F[2][0], 0, F[2][2]], 2.7, 0.18, 1.0, { y0: y, noline: true }); }
      { const h = T[3] + 8, y = t < h ? 5 * (1 - easeIn(clamp((t - T[3]) / 8, 0, 1))) + 1.75 : Math.max(0, 1.75 - 0.05 * (t - h) ** 2); told(3, anvilAt([F[3][0], y, F[3][2]], 0.4), [F[3][0], 0, F[3][2]], 1, 0.1, 0.55, { y0: y }); }
      F.forEach((f, i) => { const d = dirOf(i), x = T[i], flatHit = i > 1; if (i === 0 && end === 'foe') return; if (i === 2 && t >= x + 7 && t < x + 27) { K.figure(c, 'skeleton', f, 0, { tumble: 1.45, raiseR: 2.4, raiseL: 1.4 }); return; } foe(c, f, yawTo(f, me), t, { seed: i, hits: [[x + 8, flatHit ? 0.35 : 2.4, true]], lift: i === 1 ? 1.5 : 0.3, dir: d, kind: i === 2 ? 'skeleton' : 'zombie' }); land(c, chest(sub(f, mul(d, 0.2)), flatHit ? 0.6 : 1.15), d, x + 8, t, 1, i + 3); });
      if (end === 'foe') { const h0 = T[0] + 8, q = t < h0 ? F[0] : t < 80 ? add(F[0], [1.6 * easeOut(clamp((t - h0) / 12, 0, 1)), 0, 0]) : walkTo([4.2, 0, 0.5], [1.05, 0, 0], 80, 100, t); foe(c, q, Math.PI, t, { hits: t < 60 ? [[h0, 0, false]] : [], walk: t > 80 && t < 100, swings: [107], pose: { lean: 0.5 * bump(t, 30, 36, 60, 74) } }); land(c, [2.4, 1.15, 0.4], [1, 0, 0.2], h0, t, 1, 3); if (t >= back) knock(c, [0.4, 1.25, 0], [-1, 0, 0], back, t, DIRT, [1, 0.85, 0.75], 1.4, 5); }
      else if (t > 82) pal(c, walkTo([-3.6, 0, 1.7], [-0.72, 0, 0.42], 82, 103, t), -0.25, t < 103 ? walking(t * 0.3) : act(t, [[103, STAND], [108, { ...STAND, raiseR: 1.35, spreadR: -0.15 }], [130, { ...STAND, raiseR: 1.35, spreadR: -0.15 }], [138, STAND]]));
      if (end === 'friend' && t > 82) foe(c, [1.15, 0, 0], Math.PI, t, { hits: [[132, 2.4, true]], dir: [1, 0, -0.2] });
      if (end === 'friend' && t <= 82 && t > 70) foe(c, [1.15 + (82 - t) * 0.3, 0, 0], Math.PI, t, { walk: true });
      if (end === 'friend' && t >= 132) knock(c, [0.95, 1.2, 0], [1, 0, 0], 132, t, DIRT, [1, 0.9, 0.8], 1, 5);
      if (t >= back && c.glow()) { flash(c, chest(at), 0.9, DAWN, 0.7 * Math.max(0, 1 - (t - back) / 8)); }
      // things at the edge of sight that nobody put there: only on your screen, never quite still
      for (const [x, z, s] of [[-4.9, -2.2, 0], [5.0, -1.9, 1], [-4.2, 2.0, 2]]) { const k = on * bump(t, 26 + s * 9, 32 + s * 9, 44 + s * 9, 52 + s * 9), p = [x, 0, z], y = yawTo(p, me); if (k > 0.02) faint(c, 'zombie', p, y, {}, 1, t + s * 20, { a: 0.55 * k, boxes: s === 1 ? body('zombie', p, y, { raiseR: 1.5, raiseL: 1.4, legR: 0.3 * Math.sin(t * 0.4), legL: -0.3 * Math.sin(t * 0.4) }) : wolfOf(p, y, { s: 1.6, crouch: 0.8, jaw: 0.5, run: t * 0.2 }) }); }
    },
  });

  // ---------------------------------------------------------------- Don't Look Down
  const GAP = 9, RAV = { far: -26, near: 12, deep: 13 };
  function ravine(c) {
    if (!c.solid()) return;
    for (let z = RAV.far; z < RAV.near; z++) { for (let x = -15; x < GAP + 15; x++) if (x < 0 || x >= GAP) grassTile(c, x, z); for (let y = 0; y < RAV.deep; y++) for (const [x, s] of [[0, 1], [GAP, -1]]) { const h = 0.8 + 0.25 * hash(z * 7 + y, x + 5), col = mul(y === 0 ? GRASS : y < 3 ? DIRT : STONE, h * (1 - y * 0.045)), q = [[x, -y, z], [x, -y - 1, z], [x, -y - 1, z + 1], [x, -y, z + 1]]; if (s > 0) c.litFace(q[3], q[2], q[1], q[0], col, 1); else c.litFace(q[0], q[1], q[2], q[3], col, 1); } for (let x = 0; x < GAP; x++) { const w = x > 2 && x < 6; c.litFace([x, -RAV.deep, z], [x, -RAV.deep, z + 1], [x + 1, -RAV.deep, z + 1], [x + 1, -RAV.deep, z], mul(w ? [0.2, 0.4, 0.62] : STONE, 0.5 + 0.15 * hash(x, z)), 1); } }
    for (const b of [...treeOf(-5, -5), ...treeOf(GAP + 5, -4, 3.8), ...treeOf(GAP + 3, -9, 3.2)]) c.boxM(b[0], b[1], b[2], b[3], 1);
  }
  /** The ground that goes on while you don't look down, as you see it: a few see-through tiles of the same grass round your feet. */
  function falseGround(c, p, k, t, o = {}) {
    if (c.solid() || k <= 0.01) return; const y = p[1], R = o.r || 1.9;
    for (let x = Math.floor(p[0] - R); x <= p[0] + R; x++) for (let z = Math.floor(p[2] - R); z <= p[2] + R; z++) { if (!o.all && (x < 0 || x >= GAP)) continue; const d = Math.hypot(x + 0.5 - p[0], z + 0.5 - p[2]), a = k * (1 - smooth(R * 0.35, R, d)); if (a < 0.02) continue; const s = 0.12 * waver(x + z, t) * (d / R), h = 0.9 + 0.2 * hash(x * 31 + 7, z * 17 + 3), g = 0.03, dy = o.drop ? -o.drop * (0.6 + hash(x, z)) : 0, q = [[x + g + s, y + 0.012 + dy, z + g], [x + g + s, y + 0.012 + dy, z + 1 - g], [x + 1 - g + s, y + 0.012 + dy, z + 1 - g], [x + 1 - g + s, y + 0.012 + dy, z + g]]; if (c.soft()) c.quad(q[0], q[1], q[2], q[3], mixc(mul(GRASS, h), DAWN, 0.22), 0.72 * a, 0.72 * a, 0.72 * a, 0.72 * a); else for (let i = 0; i < 4; i++) c.line(q[i], q[(i + 1) % 4], 0.04, SAND, 0.4 * a, 0.4 * a); }
  }
  const WK = {
    across: { cam: { target: [4.4, 0.2, 0], yaw: -Math.PI / 2 + 0.12, pitch: 0.24, dist: 12.2 }, beats: [[0, 'The ground stops here'], [16, 'You don\'t'], [40, 'A friend walks where you walked'], [58, 'It hasn\'t got a friend'], [96, 'The other side']] },
    down: { cam: { target: [4.2, -1.0, 0], yaw: -Math.PI / 2 + 0.12, pitch: 0.2, dist: 11.4 }, beats: [[0, 'Off you go'], [48, 'And then you look down'], [58, 'Oh'], [62, 'Nothing there. There never was'], [72, 'Look up, quick. The ground is wherever you stop looking'], [92, 'On you go, a little lower and a little wiser']] },
    stairs: { cam: { target: [4.0, 2.6, 0], yaw: -Math.PI / 2 + 0.14, pitch: 0.08, dist: 12.4 }, beats: [[0, 'Look up, and it goes up'], [20, 'One step at a time'], [96, 'The only way down is to look']] },
    eyes: { cam: { target: [4, 1.5, 0], yaw: 0, pitch: 0, dist: 6 }, beats: [[0, 'Your own eyes on the far side'], [20, 'The grass goes on in front of you, just enough of it'], [74, 'You look down'], [82, 'It slides apart'], [92, 'Look up again']] },
  };
  scene({
    id: 'walk', name: 'Don\'t Look Down', kind: 'Getting around · Level 1', length: 122, night: false, ground: false, cam: WK.across.cam, camFor: o => WK[o.how].cam,
    options: [{ key: 'how', label: 'Show', values: [['across', 'Across'], ['down', 'Look down'], ['stairs', 'Stairs'], ['eyes', 'Your own eyes']] }],
    about: 'Walk off an edge, and the ground goes on. It isn\'t there, but you believe it is, and that\'s enough, so long as you don\'t look down. Look down and it was never there. Look up in time and it catches you again. From Level 6 it climbs where you look; from Level 10 your friends can walk where you walked. Whoever is chasing you doesn\'t believe a word of it.',
    beatsFor: o => WK[o.how].beats, beats: [[0, '']],
    build: ['Standing on air as Superspeed stands on water: a surface only for you, checked on both sides, no block placed', 'Looking down is a pitch past 50 degrees; it has half a second\'s grace, and sneaking lets go on purpose', 'It gives no landing: whatever you\'ve fallen before you look up still counts as a fall', 'The tiles are the grass, stone or planks you last stood on, seen only by you and your friends'],
    stage(c) { ravine(c); },
    view(t, opt) { if (opt.how !== 'eyes') return null; const x = -2.4 + 0.072 * t, bob = 0.05 * Math.sin(t * 0.5), dn = bump(t, 74, 81, 90, 98), y = -0.8 * smooth(84, 91, t) ** 2 * (1 - smooth(100, 116, t)), a = -0.16 - 1.0 * dn; return { eye: [x, 1.62 + bob + y, 0], target: [x + 10 * Math.cos(a), 1.62 + bob + y + 10 * Math.sin(a), 0.6 * Math.sin(t * 0.03)], fov: 1.15 }; },
    draw(c, t) { this[this.opt.how](c, t); },
    prints(c, X, y, t, k = 1) { if (c.solid()) return; for (let i = 0; i < 12; i++) { const x = i * 0.95 + 0.3, s = (x - X[0]) / X[1], e = t - s; if (x < 0 || x > GAP || e < 0 || e > 40) continue; pool(c, [x, y(x) + 0.02, (i % 2 ? 1 : -1) * 0.12], 0.34 + 0.01 * e, k * (1 - e / 40), t, 0, 0.22 + 0.006 * e); } },
    across(c, t) {
      const v = 0.112, X = s => Math.min(-2.2 + v * Math.max(0, s), GAP + 1.8), x = X(t), fx = X(t - 22) - 0.4, W = (s, x1) => (x1 < GAP + 1.4 ? walking(s * 0.36) : STAND);
      const over = smooth(-0.4, 0.3, x) * (1 - smooth(GAP - 0.4, GAP + 0.3, x)), fo = smooth(-0.4, 0.3, fx) * (1 - smooth(GAP - 0.4, GAP + 0.3, fx));
      falseGround(c, [x, 0, 0], over, t); falseGround(c, [fx, 0, 0], fo * 0.7, t, { r: 1.4 }); this.prints(c, [-2.2, v], () => 0, t);
      you(c, [x, 0, 0], 0, { ...W(t, x), headPitch: -0.12 }, t, 3, { sh: 1 - over }); if (fo < 0.5) shadow(c, [fx, 0, 0], 0.62, 1 - fo * 2); K.figure(c, 'ally', [fx, 0, 0], 0, W(t - 22, fx));
      const z0 = X(t - 48) - 0.8, te = 48 + (0.35 + 2.2 + 0.8) / v, e = t - te, zx = e > 0 ? 0.35 + e * 0.05 : z0; if (e < 26) foe(c, [zx, e > 0 ? -0.05 * Math.max(0, e - 5) ** 2 : 0, 0], 0, t, { noshadow: e > 0, pose: { ...(e < 5 ? walking(t * 0.36) : { legR: 0.8 * Math.sin(t), legL: -0.8 * Math.sin(t) }), raiseR: e > 0 ? 2.7 : 1.45, raiseL: e > 0 ? 2.5 : 1.4, spreadR: e > 0 ? 0.6 : 0, headPitch: e > 0 ? 0.5 * smooth(0, 4, e) : 0, tumble: 0.05 * Math.max(0, e - 6) } });
    },
    down(c, t) {
      const x = -2.2 + 0.125 * Math.min(t, 50) + 0.115 * Math.max(0, t - 88), e = t - 60, fall = e > 0 ? Math.min(e, 14) : 0, y0 = -0.019 * fall * fall, y = y0, caught = t >= 74, over = smooth(-0.4, 0.3, x) * (1 - smooth(GAP - 0.4, GAP + 0.3, x)), gone = bump(t, 57, 60, 72, 75), look = bump(t, 48, 54, 68, 74);
      const pz = t < 50 ? walking(t * 0.38) : act(t, [[50, STAND], [56, { ...STAND, headPitch: 0.75, lean: 0.15 }], [61, { ...STAND, headPitch: 0.75, lean: 0.15 }], [65, { raiseR: 2.8, raiseL: 2.8, spreadR: 0.6, spreadL: 0.6, legR: 0.5, legL: -0.5, headPitch: 0.5 }], [71, { raiseR: 2.8, raiseL: 2.8, spreadR: 0.6, spreadL: 0.6, legR: -0.5, legL: 0.5, headPitch: -0.7 }], [76, { ...KNEEL, headPitch: -0.6 }], [88, STAND], [92, walking(t * 0.38)]]);
      falseGround(c, [x, caught ? y : 0, 0], over * (1 - gone), t); if (gone > 0.02 && t < 74) falseGround(c, [x, 0, 0], over * (1 - smooth(60, 70, t)), t, { drop: 0.02 * Math.max(0, t - 58) ** 2 });
      if (caught && t < 92) pool(c, [x, y, 0], 0.5 + 0.04 * (t - 74), 0.9 * (1 - (t - 74) / 18), t, 0);
      if (x < GAP - 0.2) you(c, [x, y, 0], 0, pz, t, 3, { sh: 1 - over }); else you(c, [GAP - 0.2, y, 0], 0, STAND, t, 3, { sh: 0 });
    },
    stairs(c, t) {
      const v = 0.092, x = -1.6 + v * t, st = q => (q < 0.4 ? 0 : 0.5 * Math.floor((q - 0.4) / 0.8 + 1)), rise0 = q => { const n = (q - 0.4) / 0.8, i = Math.floor(n), f = n - i; return q < 0.1 ? 0 : Math.max(0, 0.5 * (i + 1 + smooth(0.62, 1, f))) * (n > -0.38 ? 1 : 0) + (n < 0 && n > -0.38 ? 0 : 0); }, y = x < 0.1 ? 0 : rise0(x), over = smooth(0.1, 0.8, x);
      for (let i = 0; i < 13; i++) { const q = 0.4 + i * 0.8, sy = 0.5 * (i + 1), e = x - q + 1.4; if (e < 0) continue; const k = smooth(0, 0.5, e) * (1 - smooth(3.4, 6.2, e)); if (k < 0.02) continue; if (!c.solid()) { cut(c, [[[q + 0.4, sy - 0.09, 0], [0.4, 0.09, 0.8], I3, GRASS]], { bh: 0.09, y0: sy - 0.18, at: j => ({ ghost: true, o: [0, 0, 0.12 * waver(i * 3 + j, t)], a: (c.soft() ? 0.62 : 0.02) * k, tint: [c.soft() ? DAWN : SAND, c.soft() ? 0.25 : 1], cap: c.glow() ? [SAND, 0.18 * k] : null }) }); } }
      you(c, [x, y, 0], 0, { ...walking(t * 0.42), headPitch: -0.4 }, t, 3, { sh: 1 - over });
    },
    eyes(c, t) {
      const x = -2.4 + 0.072 * t, dn = bump(t, 78, 84, 91, 97), y = -0.8 * smooth(84, 91, t) ** 2 * (1 - smooth(100, 116, t)), over = smooth(-1.6, 0, x);
      falseGround(c, [x + 1.6, t > 91 ? y : 0, 0], over * (1 - dn), t, { r: 3.6 }); if (dn > 0.02) falseGround(c, [x + 1.2, 0, 0], over * (1 - smooth(82, 93, t)), t, { r: 3, drop: 0.02 * Math.max(0, t - 80) ** 2 });
    },
  });

  // ---------------------------------------------------------------- Misdirection, the fighting style
  /** The ground between two spots, slid open: pale sky with bands of grass come in across it from either side. k: how open. */
  function slidOpen(c, xa, xb, z, w, k, t, b = 0) {
    if (k <= 0.02 || xb - xa < 0.15) return; const step = 0.42, n = Math.max(1, Math.round((xb - xa) / step)), d = (xb - xa) / n, col = mixc(SAND, ROSE, b), hw = u => w * (1 - 0.28 * u * u);
    if (c.soft()) for (let i = 0; i < 24; i++) { const u0 = i / 12 - 1, u1 = (i + 1) / 12 - 1, x = u => mixN(xa, xb, (u + 1) / 2), e = u => k * 0.9 * smooth(1.0, 0.82, Math.abs(u)); for (const sd of [-1, 1]) { const a0 = e(u0), a1 = e(u1); vq(c, [[x(u0), 0.03, z], [x(u1), 0.03, z], [x(u1), 0.03, z + sd * hw(u1) * 0.8], [x(u0), 0.03, z + sd * hw(u0) * 0.8]], [DAWN, DAWN, DAWN, DAWN], [a0, a1, a1, a0]); vq(c, [[x(u0), 0.03, z + sd * hw(u0) * 0.8], [x(u1), 0.03, z + sd * hw(u1) * 0.8], [x(u1), 0.03, z + sd * hw(u1) * 1.12], [x(u0), 0.03, z + sd * hw(u0) * 1.12]], [DAWN, DAWN, col, col], [a0, a1, 0, 0]); } }
    for (let i = 0; i < n; i++) {
      const x0 = xa + (i + 0.22) * d, x1 = xa + (i + 0.8) * d, u = Math.abs((i + 0.5) / n * 2 - 1), sd = i % 2 ? 1 : -1, off = sd * (1.7 * (1 - easeOut(k)) + 0.3 + 0.12 * waver(i, t)), W = hw(u) * 0.95, P = (x, s) => [x, 0.045, z + off + s * W];
      if (c.solid()) for (let j = 0; j < 4; j++) { const a = -1 + j * 0.5, m = mul(GRASS, 0.86 + 0.26 * hash(i * 7 + 3, j)); c.litFace(P(x0, a), P(x0, a + 0.5), P(x1, a + 0.5), P(x1, a), m, 1); }
      if (c.glow()) for (const x of [x0, x1]) c.ribbonW([P(x, -1), P(x, -0.4), P(x, 0.4), P(x, 1)], [0.01, 0.035, 0.035, 0.01], col, [0, 0.5 * k, 0.5 * k, 0]);
    }
  }
  scene({
    id: 'style', name: 'Misdirection', kind: 'Fighting style · the left click', length: 128, night: false,
    cam: { target: [0.5, 1.0, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.2, dist: 5.8 },
    camFor: o => (o.how === 'blows' ? { target: [0.55, 1.15, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.18, dist: 4.9 } : { target: [0.7, 0.9, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.26, dist: 5.8 }),
    options: [{ key: 'how', label: 'Show', values: [['blows', 'The blows'], ['dodge', 'Just Out of Reach']] }],
    about: 'Every blow comes with something that isn\'t there. First a left that isn\'t, and a right that is. Then you point over its shoulder, and it looks, and you hit it. Then both your hands come down round nothing at all, as if they held a great hammer, and for that one blow they do. When something swings at you, the ground between you slides open, and there were three more blocks of it than it thought. Hit back, and the ground slides shut again, with your fist on the end of it.',
    beatsFor: o => o.how === 'blows' ? [[0, 'It has its guard up'], [18, 'A left that isn\'t there'], [25, 'A right that is'], [44, '"What\'s that?"'], [60, 'Nothing. It was nothing'], [76, 'Your hands close on something heavy'], [92, 'And for one blow it\'s there']] : [[0, 'One swings, one shoots'], [16, 'The ground slides open between you'], [22, 'It was sure it could reach'], [36, 'And it slides shut again'], [42, 'With your fist on the end of it'], [66, 'An arrow, and it\'s the same story'], [76, 'It was never that close']],
    beats: [[0, '']],
    build: ['One class on FightingStyles, like firebending: the same clicks, dodge, evasion and counter', 'The false left is your own arm drawn once more by the pose renderer, for a fifth of a second. The hammer is a model in the hands', 'A foe that looks where you point is open for half a second. Bosses only do it once a fight, and players only if they fall for it', 'The dodge is a real step back, checked for walls and edges. The sliding ground is only drawn', 'Pose families: the show, the look, the mime, the clap'],
    draw(c, t) { this[this.opt.how](c, t); },
    ghostArm(c, pos, yaw, pose, left, k, t) { if (k <= 0.02 || c.solid()) return; const B = armOf('hero', pos, yaw, pose, left); cut(c, B, { bh: 0.09, at: i => ({ ghost: true, o: [0, 0.02 * waver(i, t * 2), 0.06 * waver(i, t * 1.6)], a: (c.soft() ? 0.85 : 0.04) * k, tint: [SAND, c.soft() ? 0.12 : 1], cap: c.glow() ? [SAND, 0.4 * k] : null }) }); },
    blows(c, t) {
      const E = [1.35, 0, 0], h1 = 25, h2 = 62, h3 = 94, J0 = { ...STAND, raiseR: 1.1, raiseL: 1.2, spreadR: -0.2, spreadL: -0.2, lean: 0.05 }, JR = { ...J0, raiseR: 1.62, spreadR: -0.12, raiseL: 0.7, lean: 0.24, legR: 0.4, legL: -0.4 }, JL = { ...J0, raiseL: 1.62, spreadL: -0.12, raiseR: 0.7, lean: 0.24, legR: 0.3, legL: -0.4 };
      const POINT = { ...STAND, raiseL: 1.95, spreadL: 0.12, raiseR: 0.5, lean: -0.04, headPitch: -0.22, legR: 0.18, legL: -0.2 }, UPH = { ...STAND, raiseR: 2.85, raiseL: 2.8, spreadR: -0.32, spreadL: -0.32, lean: -0.22, legR: -0.25, legL: 0.35, headPitch: -0.1 }, DNH = { ...STAND, raiseR: 0.85, raiseL: 0.8, spreadR: -0.32, spreadL: -0.32, lean: 0.62, legR: 0.6, legL: -0.5, headPitch: -0.25 }, HOLD = { ...STAND, raiseR: 1.0, raiseL: 0.95, spreadR: -0.4, spreadL: -0.4, lean: 0.1, headPitch: 0.15 };
      const at = [0.25 - 0.35 * smooth(70, 82, t), 0, 0], pz = act(t, [[0, J0], [18, J0], [22, { ...J0, lean: 0.12, raiseR: 0.6 }], [25, JR], [30, JR], [38, J0], [45, POINT], [56, POINT], [59, { ...J0, raiseR: 0.4, spreadR: 0.4, lean: 0.05 }], [62, JR], [67, JR], [74, HOLD], [80, HOLD], [86, UPH], [91, UPH], [94, DNH], [106, DNH], [118, STAND]]);
      you(c, at, 0, pz, t, 2); this.ghostArm(c, at, 0, { ...JL, lean: pz.lean }, true, bump(t, 15, 19, 23, 27), t);
      // the hammer: it was never there, and then for one blow it is
      if (t > 75 && t < 122) { const a = K.hand(at, 0, pz, 1), b = K.hand(at, 0, pz, -1), m = lerp(a, b, 0.5), ang = act(t, [[74, { lean: 0.9 }], [80, { lean: 0.9 }], [86, { lean: 2.5 }], [91, { lean: 2.6 }], [94, { lean: -0.32 }], [120, { lean: -0.32 }]]).lean; lie(c, { boxes: hammerOf(add(m, mul([Math.cos(ang), Math.sin(ang), 0], 0.35)), rotZ(ang), 1.45), pos: [at[0] + 0.3, 0, 0], y0: 0, H: 3.4, bh: 0.09, t0: 75, climb: 2, slide: 7, spread: 0.5, b: 0.4 * smooth(78, 86, t), tc: t >= 87 ? 87 : null, tg: 104, r: 0.02, sh: 0.55, noline: true, amp: 0.05, part: 0.6 }, t); }
      const look = bump(t, 48, 54, 64, 74), g3 = bump(t, 82, 88, 93, 95); foe(c, E, Math.PI + 1.9 * look, t, { armour: { helmet: 1 }, hits: [[h1, 0.12, false], [h2, 0.18, false], [h3, 0.5, true]], dir: norm([1, 0, -0.1]), lift: 0.1, over: 8, pose: { raiseR: 1.7 - 1.3 * look + 0.6 * g3, raiseL: 1.7 - 1.3 * look + 0.6 * g3, spreadR: -0.35, spreadL: -0.35, headPitch: -0.3 * look - 0.4 * g3 } });
      if (c.glow() && t > 44 && t < 60) { const h = K.hand(at, 0, pz, -1), k = bump(t, 45, 48, 52, 60); for (let i = 0; i < 3; i++) slit(c, add(h, [0.5 + 0.7 * i, 0.32 + 0.3 * i, 0]), 0.24 + 0.06 * i, 0.06, SAND, 0.8 * k * (1 - i * 0.25)); }
      knock(c, [1.12, 1.35, 0.05], [-1, 0, 0], h1, t, DIRT, [1, 0.9, 0.8], 0.75, 4); knock(c, [1.2, 1.35, 0.1], [-1, 0, 0.2], h2, t, DIRT, [1, 0.9, 0.8], 1.0, 6); land(c, [1.55, 0.7, 0], [1, 0, 0.1], h3, t, 1.35, 3); if (t >= h3) for (let i = 0; i < 3; i++) K.chips(c, [1.5 + 0.4 * i, 0.1, 0.3 * (i - 1)], UP, h3, t, DIRT, 6, i + 5);
    },
    dodge(c, t) {
      const E = [1.15, 0, 0], sh = [5.6, 0, -0.3], o1 = smooth(14, 21, t) * (1 - smooth(35, 41, t)), o2 = smooth(66, 74, t) * (1 - smooth(100, 108, t)), G = { ...STAND, raiseR: 1.0, raiseL: 1.1, spreadR: -0.15, spreadL: -0.15 }, back = { ...G, lean: -0.22, legR: 0.45, legL: -0.1, raiseR: 0.8, raiseL: 0.85, spreadR: 0.2, spreadL: 0.2 };
      const x = -0.15 - 2.3 * o1 - 1.7 * o2, at = [x, 0, 0], pz = act(t, [[0, G], [13, G], [18, back], [28, STAND], [34, { ...G, raiseR: 0.5, raiseL: 1.2, lean: 0.1 }], [42, { ...G, raiseR: 1.6, raiseL: 0.6, spreadR: -0.1, lean: 0.3, legR: 0.55, legL: -0.45 }], [50, { ...G, raiseR: 1.6, raiseL: 0.6, spreadR: -0.1, lean: 0.3, legR: 0.55, legL: -0.45 }], [60, G], [66, G], [72, back], [84, STAND], [90, { ...STAND, raiseR: 0.4, raiseL: 0.35, spreadR: 0.7, spreadL: 0.7 }], [104, STAND]]);
      slidOpen(c, x + 0.45, 0.75, 0, 1.15, o1, t, 0.3 + 0.7 * smooth(34, 40, t)); if (o2 > 0.02) slidOpen(c, x + 0.45, 1.6, 0, 1.15, o2, t, 0.2);
      if (o1 > 0.02) heat(c, [(x + 0.8) / 2, 0, 0], 1.2, 0.7, 0.7 * o1, t, DAWN, 4); if (o2 > 0.02) heat(c, [(x + 1.6) / 2, 0, 0], 1.4, 0.7, 0.7 * o2, t, DAWN, 4);
      you(c, at, 0, pz, t, 2);
      const miss = bump(t, 22, 25, 36, 41); foe(c, E, Math.PI, t, { armour: { helmet: 1, chest: 1 }, swings: [22], hits: [[42, 2.6, true]], dir: [1, 0, 0.22], pose: miss > 0.02 && t < 42 ? { lean: 0.55 * miss, raiseR: 1.0, raiseL: 0.9, legR: 0.4 * miss, legL: -0.5 * miss } : {} }); knock(c, [0.95, 1.3, 0], [-1, 0, 0], 42, t, DIRT, [1, 0.88, 0.78], 1.2, 4); land(c, [1.0, 1.2, 0], [1, 0, 0.2], 42, t, 0.9, 3);
      const sp = bump(t, 48, 58, 66, 68); foe(c, sh, Math.PI, t, { kind: 'skeleton', pose: { raiseR: 1.5 - 0.6 * smooth(66, 68, t), raiseL: 1.5, spreadR: -0.3 - 0.3 * sp + 0.6 * smooth(66, 68, t) } });
      if (t >= 66 && t < 112) { const a = add(sh, [-0.5, 1.4, 0]), e = [-0.05, 0.06, 0.05], u = Math.min(1, (t - 66) / 9), p = [mixN(a[0], e[0], u), mixN(a[1], e[1], u * u), mixN(a[2], e[2], u)], v = u < 1 ? norm([-1, -0.45 * u, 0]) : norm([-1, -0.5, 0]); K.arrow(c, sub(p, mul(v, u < 1 ? 0 : 0.55)), v); K.chips(c, e, UP, 75, t, DIRT, 6, 4); }
    },
  });

  // ---------------------------------------------------------------- the two signatures
  const LV_R = 6.2, HAYB = rgb(0xc9a53a), PROPS = [
    [[2.5, 0.5, -1.7], [0.5, 0.5, 0.5], I3, HAYB], [[2.5, 0.5, -1.7], [0.52, 0.06, 0.52], I3, mul(HAYB, 0.6)],
    [[-2.6, 0.62, -2.3], [1.0, 0.09, 0.6], I3, PLANK], [[-2.6, 0.85, -2.85], [1.0, 0.18, 0.05], I3, LOG], [[-2.6, 0.85, -1.75], [1.0, 0.18, 0.05], I3, LOG], ...[-3.2, -2.0].flatMap(x => [-2.95, -1.65].map(z => [[x, 0.36, z], [0.36, 0.36, 0.06], I3, mul(LOG, 0.8)])), [[-1.2, 0.5, -2.3], [0.5, 0.05, 0.05], I3, LOG],
    ...[1.6, 2.6, 3.6, 4.6].flatMap((x, i) => [[[x, 0.6, 1.9], [0.12, 0.6, 0.12], I3, LOG], ...(i < 3 ? [[[x + 0.5, 0.85, 1.9], [0.4, 0.07, 0.06], I3, PLANK], [[x + 0.5, 0.45, 1.9], [0.4, 0.07, 0.06], I3, PLANK]] : [])]),
    [[-0.9, 0.24, 1.3], [0.27, 0.24, 0.27], I3, rgb(0x8c4a33)], [[-0.9, 0.5, 1.3], [0.32, 0.05, 0.32], I3, rgb(0x9d5a40)],
  ];
  /** The ground as lava, tile by tile, out to R. b: belief; mine: see-through and wavering; tr: ticks since it was told true, or -1. */
  function lavaLie(c, R, t, b, mine, tr, a = 1) {
    if (R < 0.2 || a <= 0.02) return; const hot = tr >= 0 ? 1 : 0, L0 = rgb(0xb8350a), L1 = rgb(0xf07a18), L2 = rgb(0xffc648), rim = mixc(SAND, ROSE, b), f = (x, z) => 0.5 + 0.5 * Math.sin(x * 1.3 + 0.045 * t + 1.6 * Math.sin(z * 0.9 - 0.03 * t)) * Math.cos(z * 1.1 - 0.05 * t + Math.sin(x * 0.7)), col = v => (v < 0.6 ? mixc(L0, L1, v / 0.6) : mixc(L1, L2, (v - 0.6) / 0.4));
    if (!c.solid()) { const s = 0.5, n = Math.ceil(R / s); for (let i = -n; i < n; i++) for (let j = -n; j < n; j++) { const x = i * s, z = j * s, d = Math.hypot(x + s / 2, z + s / 2), k = smooth(R + 0.35, R - 0.35, d); if (k <= 0.01) continue; const v = [[0, 0], [0, s], [s, s], [s, 0]].map(([u, w]) => f(x + u, z + w)), row = Math.round(j / 2), sl = mine ? 0.09 * (1 - 0.7 * b) * waver(row, t) : 0, al = c.soft() ? (mine ? 0.5 + 0.18 * b + 0.3 * hot : 0.97) * k * a : (0.16 + 0.4 * hot) * k * a; vq(c, [[x + sl, 0.03, z], [x + sl, 0.03, z + s], [x + s + sl, 0.03, z + s], [x + s + sl, 0.03, z]], v.map(col), [al, al, al, al]); }
      const N = 64, E = (i, q) => { const an = i / N * TAU, r = R + 0.1 * Math.sin(an * 7 + t * 0.1) + 0.06 * Math.sin(an * 11 - t * 0.14) + q; return [Math.cos(an) * r, 0.045, Math.sin(an) * r]; }; if (mine) for (let i = 0; i < N; i++) c.line(E(i, 0), E(i + 1, 0), 0.13, rim, (c.soft() ? 0.75 : 0.35) * a, (c.soft() ? 0.75 : 0.35) * a);
      if (c.glow()) for (let i = 0; i < 16; i++) { const e = (t * 0.7 + i * 5.3) % 20, an = hash(81, i) * TAU, r = R * 0.93 * Math.sqrt(hash(82, i)); if (e < 12) c.disc([Math.cos(an) * r, 0.05, Math.sin(an) * r], UP, 0.06 + 0.026 * e, L2, 0.7 * a * smooth(0, 4, e), 0.15 * a); else c.glowAt([Math.cos(an) * r, 0.1 + 0.02 * e, Math.sin(an) * r], 0.16, L2, 0.5 * a * (e - 12) / 8); } }
  }
  scene({
    id: 'lava', name: 'The Floor Is Lava', kind: 'Signature · Alarms · Level 10', length: 144, night: false,
    cam: { target: [0.1, 0.8, 0.2], yaw: -Math.PI / 2 + 0.18, pitch: 0.38, dist: 9.6 },
    options: [EYES],
    about: 'You point at the ground, and for eight seconds it\'s lava, all of it within sixteen blocks. Everybody goes up on whatever there is: a fence, a cart, a hay bale, each other. Whoever finds nothing hops from foot to foot. You stroll across the middle with your hands in your pockets, because you know better. Then you clap, and for one blow it\'s lava under everybody who\'s still standing in it.',
    beats: [[0, 'Six of them, and some farm things'], [14, 'You point at the ground'], [20, 'It\'s lava'], [36, 'Anything will do'], [54, 'You take a stroll'], [92, 'That was the last of its balance'], [104, 'You clap'], [112, 'And for one blow, it\'s lava']],
    build: ['Never the fluid: it\'s drawn over the top of each block, and only believers are told to get off the ground', 'They look for the nearest thing a block high, a friend\'s shoulders included. Ranged foes can\'t aim while they climb', 'The blow is one burst of fire damage with your name on it, for whoever has a foot on the ground', 'Things that swim in lava wade in, delighted, and find it\'s a field'],
    stage(c) { real(c, PROPS); real(c, treeOf(-7.4, -6.5)); real(c, treeOf(8.2, -6, 3)); },
    draw(c, t) {
      const mine = this.opt.eyes === 'yours', tc = 104, hit = 112, R = LV_R * easeOut(clamp((t - 17) / 16, 0, 1)), tr = t >= tc ? t - tc : -1, a = 1 - smooth(hit + 6, hit + 18, t), b = belief(t, 26, 60);
      lavaLie(c, R, t, tr >= 0 ? 1 : b, mine && tr < 0, tr >= 0 ? tr : -1, a); if (R > 1 && a > 0.05) for (const [x, z] of [[-4.6, -2.2], [4.6, -1.2], [0.4, -4.2]]) heat(c, [x, 0, z], 1.7, 1.2, 0.7 * a, t + x * 7, tr >= 0 ? ROSE : DAWN, 4);
      const go = smooth(50, 98, t), at = [mixN(-4.2, 3.2, go), 0, mixN(0.8, 3.0, smooth(48, 66, t))], PK = { raiseR: 0.32, raiseL: 0.32, spreadR: -0.14, spreadL: -0.14 };
      you(c, at, t > 97 ? turnTo(0, Math.PI + 0.75, smooth(97, 103, t)) : 0.45 * bump(t, 46, 52, 60, 68), t < 50 ? act(t, [[0, STAND], [8, { ...STAND, raiseR: 2.4 }], [14, { ...STAND, raiseR: 0.65, spreadR: 0.1, headPitch: 0.25 }], [24, { ...STAND, raiseR: 0.65, spreadR: 0.1, headPitch: 0.1 }], [38, STAND], [46, { ...STAND, ...PK }]]) : t < 97 ? { ...walking(t * 0.17), ...PK, headPitch: -0.08 } : clap(t, tc), t, 2);
      clapped(c, at, Math.PI + 0.75, tc, t);
      if (c.glow() && t >= 15 && t < 34) { const e = t - 15; flash(c, [-3.8, 0.4, 0.8], 0.5, SAND, 0.7 * (1 - e / 7)); }
      const hop = (t0, x0, z0, x1, z1, y1, n = 9) => { const u = clamp((t - t0) / n, 0, 1); return [mixN(x0, x1, u), y1 * u + 1.0 * Math.sin(Math.PI * u) * (u < 1 ? 1 : 0), mixN(z0, z1, u)]; }, wob = i => ({ raiseR: 1.5, raiseL: 1.5, spreadR: 1.0 + 0.25 * Math.sin(t * 0.35 + i), spreadL: 1.0 - 0.25 * Math.sin(t * 0.35 + i), roll: 0.1 * Math.sin(t * 0.3 + i), headPitch: 0.35, legR: 0.12 * Math.sin(t * 0.3 + i), legL: -0.12 * Math.sin(t * 0.3 + i) }), dance = i => { const s = Math.sin(t * 0.75 + i); return { raiseR: 2.1 + 0.4 * s, raiseL: 2.1 - 0.4 * s, spreadR: 0.5, spreadL: 0.5, legR: 1.25 * Math.max(0, s), legL: 1.25 * Math.max(0, -s), headPitch: 0.35, lean: -0.08 }; }, dy = i => 0.16 * Math.abs(Math.sin(t * 0.75 + i));
      const start = [[1.7, -0.5], [-1.5, -0.8], [-1.0, -1.6], [2.0, 1.1], [0.2, 0.9], [0.9, -2.4]], me0 = [-4.2, 0, 0.8];
      const stand = (i, p, yaw, o) => foe(c, p, yaw, t, { seed: i, kind: i === 2 ? 'skeleton' : 'zombie', ...o }), s0 = i => { const q = lerp([start[i][0] + 1.6, 0, start[i][1]], [start[i][0], 0, start[i][1]], smooth(-10, 20, t)); return q; }, calm = t < 24;
      const up = [[0, 30, 2.5, -1.7, 1.0], [1, 32, -3.1, -2.3, 0.71], [2, 36, -2.1, -2.3, 0.71], [3, 30, 2.6, 1.9, 1.2]];
      for (const [i, t0, x, z, y] of up) { if (calm || t < t0) { const f = !calm; stand(i, add(s0(i), [0, f ? dy(i) : 0, 0]), yawTo(s0(i), me0), { walk: calm, pose: f ? dance(i) : {} }); continue; } const q = hop(t0, start[i][0], start[i][1], x, z, y), on = t > t0 + 9, sq = i === 3 && on; stand(i, q, i === 3 ? Math.PI : turnTo(Math.PI, yawTo([x, 0, z], at), 0.8), { gy: on ? y : 0, pose: on ? { ...wob(i), ...(sq ? { legR: 0.5, legL: 0.45, lean: 0.25 } : {}) } : { raiseR: 2.6, raiseL: 2.6, legR: 0.8, legL: -0.4 } }); }
      // nothing left for these two: one on a flowerpot, and one on the first one's shoulders, until it isn't
      const P5 = [-0.9, 0.55, 1.3], q4 = t < 28 || calm ? add(s0(4), [0, calm ? 0 : dy(4), 0]) : hop(28, start[4][0], start[4][1], P5[0], P5[2], 0.55, 8), slip = t - 92, fell = slip > 0; stand(4, q4, Math.PI + 0.2 * Math.sin(t * 0.2), { gy: t > 36 ? 0.55 : 0, walk: calm, pose: calm ? {} : t < 36 ? dance(4) : { ...wob(4), legR: 0.02, legL: 0.6, raiseR: 1.3 + 0.8 * bump(t, 90, 94, 104, 116), raiseL: 1.3 } });
      { const T = 46, top = add(P5, [0, 1.42, 0]); let p, o = {}; if (calm) { p = s0(5); o = { walk: true }; } else if (t < T) { const run = smooth(26, 46, t), w = [mixN(0.9, -0.1, run), 0, mixN(-2.4, 0.6, run)]; p = add(w, [0, dy(5) * 1.3, 0]); o = { pose: dance(5) }; } else if (!fell) { p = hop(T, -0.1, 0.6, top[0], top[2], top[1], 10); o = { gy: t > T + 10 ? 9 : 0, noshadow: true, pose: t > T + 10 ? { ...wob(5), legR: 1.2, legL: 1.15, spreadR: 1.2, spreadL: 1.2, roll: 0.16 * Math.sin(t * 0.3) + 0.25 * smooth(84, 92, t) } : { raiseR: 2.6, raiseL: 2.6, legR: 0.8 } }; } else { const fy = Math.max(0, top[1] - 0.05 * slip * slip), dn = fy <= 0.01; p = [top[0] + 0.75 * easeOut(clamp(slip / 7, 0, 1)), dn ? dy(5) * 1.3 : fy, top[2] + 0.55 * easeOut(clamp(slip / 7, 0, 1))]; o = { hits: [[hit, 1.7, true]], lift: 2.0, over: 18, dir: norm([0.5, 0, 1]), pose: dn ? dance(5) : { raiseR: 2.8, raiseL: 2.8, spreadR: 0.8, spreadL: 0.8, legR: 0.7, legL: -0.5, roll: 0.4 } }; } if (t >= hit) o = { hits: [[hit, 1.7, true]], lift: 2.0, over: 18, dir: norm([0.5, 0, 1]) }; stand(5, t >= hit ? [top[0] + 0.75, 0, top[2] + 0.55] : p, Math.PI + 0.3, o); }
      // the seventh one never found anything at all
      { const p = [0.9 + 0.7 * Math.sin(t * 0.07), 0, -0.9 + 0.3 * Math.cos(t * 0.09)], q = t >= hit ? [0.9 + 0.7 * Math.sin(hit * 0.07), 0, -0.9 + 0.3 * Math.cos(hit * 0.09)] : p; foe(c, calm ? add([0.9, 0, -0.9], [1.2 * (1 - smooth(-10, 20, t)), 0, 0]) : add(q, [0, t < hit ? dy(7) * 1.4 : 0, 0]), Math.PI + 0.5 * Math.sin(t * 0.08), t, { seed: 7, kind: 'skeleton', walk: calm, pose: calm || t >= hit ? {} : dance(7), hits: [[hit + 1, 1.5, true]], lift: 2.3, over: 18, dir: norm([0.8, 0, -1]) }); }
      if (t >= hit && t < hit + 24) { const e = t - hit; for (const [x, z] of [[-0.15, 1.85], [0.9 + 0.7 * Math.sin(hit * 0.07), -0.9 + 0.3 * Math.cos(hit * 0.09)]]) { rise(c, [x, 0, z], 1.25, 1.9, hit, t); if (c.glow()) for (let i = 0; i < 9; i++) { const an = i / 9 * TAU, s = 0.5 + 0.5 * hash(91, i); c.glowAt([x + Math.cos(an) * 0.09 * e * s, Math.max(0.1, 0.24 * e * s - 0.013 * e * e), z + Math.sin(an) * 0.09 * e * s], 0.3 * (1 - e / 26), rgb(0xf07a18), 0.9 * (1 - e / 24)); } } }
    },
  });

  scene({
    id: 'fata', name: 'Fata Morgana', kind: 'Signature · Truth · Level 25', length: 142, night: false,
    cam: { target: [0.4, 8.7, -1], yaw: -Math.PI / 2 + 0.12, pitch: 0.06, dist: 26 },
    about: 'Sailors used to see towns hanging upside down over the sea. You hang one over them: whatever place you\'re standing in, roofs and all, the wrong way up in the sky. Everybody within thirty blocks looks up. There\'s no shadow, so there\'s nothing to fear. Then there\'s a shadow. It\'s the heaviest blow a Mirage has, and it\'s made of something that was never there. When the dust settles, no block has moved.',
    beats: [[0, 'A village, and six of them in front of it'], [14, 'You lift both hands'], [22, 'There it is again, in the sky, upside down'], [50, 'They can\'t stop looking'], [84, 'You clap. The shadow comes first'], [104, 'Then the village'], [120, 'Not a stone of it was moved']],
    build: ['A copy of the blocks round you, taken once and drawn upside down; nothing is placed and nothing is broken', 'It needs open sky, and it warns for a full second: the shadow covers exactly what will be hit', 'High up it\'s stretched and cut in slices, as the real thing is; they draw together as it\'s believed', 'Drawn as one baked mesh per picture, so a big town costs no more than a big mob'],
    stage(c) { real(c, TOWN.map(b => [add(b[0], [0, 0, -9]), b[1], b[2], b[3]])); real(c, treeOf(-9, -8, 4)); real(c, treeOf(9.4, -7, 3.4)); flat(c, -9, 10, -6, -4, PATH); },
    draw(c, t) {
      const tc = 84, hit = 104, at = [-5.6, 0, 2.6], b = belief(t, 30, 78), show = smooth(18, 40, t), fall = clamp((t - 89) / 15, 0, 1), low = 9.1, base = mixN(17.2, low, fall ** 2.2), sy = mixN(1.12, 1, smooth(60, 84, t)), S = 0.92;
      const pz = t < 70 ? act(t, [[0, STAND], [14, { ...WIDE, raiseR: 2.5, raiseL: 2.5, headPitch: -0.4 }], [60, { ...WIDE, raiseR: 2.5, raiseL: 2.5, headPitch: -0.4 }]]) : clap(t, tc, mixPose({ ...WIDE, raiseR: 2.5, raiseL: 2.5, headPitch: -0.4 }, STAND, smooth(tc, tc + 12, t)));
      you(c, at, 0.1 - 0.3, pz, t, 1 - smooth(20, 40, t) + 3 * smooth(124, 136, t)); clapped(c, at, -0.2, tc, t, 1.4);
      const M = [0.7, 0, 0.6], map = p => [M[0] + p[0] * S, base - p[1] * sy * S, M[2] + p[2] * S], d = sub(c.camera(), M), l = Math.hypot(d[0], d[2]), sd = [-d[2] / l, 0, d[0] / l];
      if (t < hit && show > 0) {
        const w = t < tc ? 1 - 0.8 * b : 0;
        if (t < tc) { if (!c.solid()) cut(c, TOWN, { bh: 0.62, y0: 0, map, mirror: true, at: i => { const u = clamp((i * 0.62 - 8) / 11, 0, 1), k = clamp((show * 1.5 - (1 - u) * 0.5), 0, 1); return { ghost: true, o: add(mul(sd, (0.62 * w * waver(i, t) + (1 - k) * (i % 2 ? 3 : -3))), [0, 0, 0]), a: (c.soft() ? 0.78 : 0.02) * k * (0.62 + 0.38 * b), tint: [c.soft() ? DAWN : SAND, c.soft() ? 0.34 - 0.2 * b : 1], cap: c.glow() ? [mixc(SAND, ROSE, b), 0.1 * w * k] : null }; } }); }
        else { if (c.solid()) cut(c, TOWN, { bh: 40, y0: -20, map, mirror: true, at: () => ({}) }); lightUp(c, TOWN, 10, ROSE, u => 0.16 * fade(t - tc, 14, 1, 8), base - 9.6, map); }
      }
      if (t >= tc && t < 126 && c.soft()) { const k = smooth(tc, tc + 9, t) * (1 - smooth(110, 124, t)), g = mixN(1.25, 1, smooth(tc, hit, t)); for (const [q, a] of [[1, 0.36], [0.93, 0.26]]) { const x0 = M[0] - 6.3 * g * q, x1 = M[0] + 6.1 * g * q, z0 = M[2] - 3.4 * g * q, z1 = M[2] + 3.4 * g * q; c.quad([x0, 0.024, z0], [x0, 0.024, z1], [x1, 0.024, z1], [x1, 0.024, z0], BLACK, a * k, a * k, a * k, a * k); } }
      if (t >= hit) { const e = t - hit, bx = TOWN.map(q => [map(q[0]), mul(q[1], S), mm(q[2], I3), q[3]]).filter(q => q[0][1] < 9.5); real(c, burst(bx, M, e, { far: 1.6, up: 0.5, end: 20 }).map(q => [[q[0][0], Math.max(q[1][1], q[0][1] - Math.min(q[0][1], 0.05 * e * e)), q[0][2]], q[1], q[2], q[3]])); rise(c, M, 5.8, 1.6, hit, t); for (let i = 0; i < 9; i++) K.chips(c, [M[0] + 5 * Math.cos(i * 0.7), 0.1, M[2] + 2.8 * Math.sin(i * 0.7)], UP, hit, t, i % 2 ? DIRT : STONE, 6, i, 20, 0.28); if (c.soft()) for (let i = 0; i < 10; i++) c.glowAt([M[0] + (4 + 0.12 * e) * Math.cos(i * 0.63), 0.6 + 0.05 * e, M[2] + (2.4 + 0.1 * e) * Math.sin(i * 0.63)], 1.3 + 0.07 * e, [0.62, 0.55, 0.45], 0.5 * (1 - e / 30)); land(c, [M[0], 1, M[2] + 1], [0, 0, 1], hit, t, 3.4, 4); }
      [[-3, 0, 1.6], [-0.9, 0, 0.4], [0.9, 0, 2.2], [2.6, 0, 0.5], [4.4, 0, 1.8], [5.4, 0, -0.4]].forEach(([x, , z], i) => { const up = smooth(28 + i * 2, 40 + i * 2, t), d2 = norm([x - M[0], 0, z - M[2] + 0.1]); foe(c, [x, 0, z], turnTo(yawTo([x, 0, z], at), Math.PI * 0.5 + 0.5 * Math.sin(i * 2), up), t, { seed: i, kind: i % 3 === 2 ? 'skeleton' : 'zombie', pose: { headPitch: -0.75 * up, raiseR: mixN(1.4, 0.2, up), raiseL: mixN(1.35, 0.15, up), lean: -0.12 * up }, cower: bump(t, 88 + i * 0.6, 95 + i * 0.6, 106, 110), hits: [[hit, 1.2, true]], dir: d2, lift: 0.2 }); });
    },
  });

  // ---------------------------------------------------------------- the five choices
  const LONG = [...wallOf([1.0, 0, 1.2], 0, 9, 3, stonework, 0.45), ...wallOf([-2.4, 0, -3.35], Math.PI / 2, 6, 3, stonework, 0.45)];
  const EVO = [
    ['pack', 'Wolf Pack', 'Cry Wolf · Level 10', 'Three for one shimmer, and whatever a foe believes of one, it believes of all. Touch one, though, and all three go.', { target: [0.6, 0.8, 0], yaw: -Math.PI / 2 + 0.28, pitch: 0.44, dist: 7.4 }],
    ['big', 'Big Bad Wolf', 'Cry Wolf · Level 10', 'One, the size of a horse. It takes three blows before anybody finds out.', { target: [0.3, 1.3, 0], dist: 7.2 }],
    ['long', 'Long Front', 'False Front · Level 10', 'Fifteen blocks of wall, and it turns corners.', { target: [-0.4, 1.0, 0], yaw: -Math.PI / 2 + 0.55, pitch: 0.42, dist: 11 }],
    ['moving', 'Moving Picture', 'False Front · Level 10', 'The wall walks when you walk. From the front it\'s a wall. It was always this close.', { target: [0.6, 1.0, 0], yaw: -Math.PI / 2 + 0.45, pitch: 0.3, dist: 8.4 }],
    ['spreads', 'It Spreads', 'Turncoat · Level 14', 'Whoever strikes it is seen turning on the next one along. Up to six, and then nobody\'s sure of anybody.', { target: [0.9, 0.9, 0], pitch: 0.38, dist: 8 }],
    ['grudge', 'Old Grudge', 'Turncoat · Level 14', 'Only two of them, but they\'ll fight until one is dead. Nobody else can talk them out of it.', { target: [0.9, 1.0, 0], pitch: 0.26, dist: 7 }],
    ['longs', 'Long Story', 'Tall Tale · Level 14', 'There\'s always more of it. Twenty blocks, if they\'ll go on listening.', { target: [1.6, 7.6, 0], pitch: 0.02, dist: 28 }],
    ['shorts', 'Short Story', 'Tall Tale · Level 14', 'All of it at once, one stamp, the end. For when there isn\'t time to be believed.', { target: [1.4, 3.6, 0], pitch: 0.12, dist: 14.5 }],
    ['all', 'All at Once', 'Come True · Level 23', 'One clap, and every lie you\'ve told comes true together.', { target: [0.4, 1, 0], pitch: 0.34, dist: 8.8 }],
    ['stays', 'Stays True', 'Come True · Level 23', 'One of them comes true and stays true for ten seconds, with no holding. Have a seat.', { dist: 7 }],
  ];
  const evo = k => EVO.find(e => e[0] === k), EV_BEATS = {
    pack: [[8, 'Three for one'], [30, 'What a foe believes of one, it believes of all'], [66, 'It found out about one, and that\'s all three gone']], big: [[8, 'That\'s a big one'], [30, 'Once'], [46, 'Twice'], [66, 'The third time, it finds out']], long: [[8, 'It runs on past the corner'], [40, 'They\'ll be a while']], moving: [[8, 'A wall'], [24, 'It\'s nearer than it was'], [60, 'Still a wall']], spreads: [[8, 'One blow that never happened'], [24, 'The one that answered it is next'], [42, 'And so on'], [70, 'Nobody\'s sure of anybody']], grudge: [[8, 'It hit me'], [24, 'It hit me first'], [46, 'Leave them to it'], [84, 'That\'s settled, then']], longs: [[8, 'Tall'], [36, 'Taller'], [64, 'They\'re still listening']], shorts: [[6, 'Nine blocks, at once'], [20, 'The end']], all: [[10, 'Four lies, four foes'], [30, 'One clap'], [38, 'All of them']], stays: [[8, 'A clap'], [16, 'It has a shadow and it\'s keeping it'], [30, 'Have a seat'], [44, 'It\'ll manage'], [84, 'Good dog']],
  };
  scene({
    id: 'evolutions', name: 'The five choices', kind: 'Move evolutions · Levels 10, 14 and 23', length: 96, night: false, cam: { target: [0.4, 0.95, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.24, dist: 7 },
    camFor(o) { return { target: [0.4, 0.95, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.24, dist: 7, ...evo(o.evo)[4] }; },
    options: [{ key: 'evo', label: 'Choice', values: EVO.map(e => [e[0], e[1]]) }],
    about: 'Five of your moves split in two, and you keep one of each pair. A pack, or one very big one. A longer wall, or one that walks. A quarrel that spreads, or one that never ends. A story that goes on, or one that\'s over at once. Every lie together, or one that stays true.',
    beatsFor: o => [[0, evo(o.evo)[1] + ': ' + evo(o.evo)[2]], ...EV_BEATS[o.evo]], beats: [[0, '']],
    build: ['Each is a flag on the same move, so the art and the rules are shared', 'You can change a choice for a level\'s worth of practice, as with other sets'],
    draw(c, t) { this['e_' + this.opt.evo](c, t); },
    e_pack(c, t) {
      const me = [-2.2, 0, 0.2], S = [[-0.3, 0, 1.75], [0.95, 0, 0.1], [-0.1, 0, -1.75]], tg = 67, b = belief(t, 24, 50), Z = [[2.35, 0, 1.6], [3.4, 0, 0], [2.5, 0, -1.8]];
      S.forEach((p, i) => wolfLie(c, { pos: add(p, [0.5 * smooth(28, 56, t), 0, 0]), yaw: [-0.15, 0, 0.12][i], s: 1.3, pose: { crouch: mixN(0.35, 0.8, smooth(20, 40, t)), jaw: 0.3 + 0.2 * Math.sin(t * 0.2 + i), head: 0.05 * Math.sin(t * 0.15 + i) }, t0: 8 + i * 2, from: [me[0] - p[0], 0, me[2] - p[2]].map((v, j) => v + p[j]), b, tg: tg + i * 2 }, t));
      you(c, me, 0, act(t, [[0, STAND], [8, WIDE], [24, STAND], [74, STAND], [82, { ...STAND, raiseR: 0.5, raiseL: 0.5, spreadR: 0.9, spreadL: 0.9 }]]), t, 2); if (!c.solid()) for (const [a, d] of [[0, 1], [1, 2]]) { const k = b * (1 - smooth(tg, tg + 3, t)), o = [0.5 * smooth(28, 56, t), 0.04, 0]; c.line(add(S[a], o), add(S[d], o), 0.14, ROSE, 0.5 * k, 0.5 * k); }
      Z.forEach((z, i) => { const p = lerp(add(z, [2.2, 0, 0]), z, smooth(0, 24, t)), q = add(p, [0.9 * smooth(30, 54, t), 0, 0]), brave = i === 0; foe(c, brave ? lerp(q, [1.35, 0, 1.72], smooth(56, 66, t)) : q, Math.PI, t, { seed: i, kind: i === 2 ? 'skeleton' : 'zombie', walk: t < 24 || brave && t > 55 && t < 66 ? true : t < 54 ? 0.5 : false, cower: 0.55 * bump(t, 28 + i * 2, 36 + i * 2, brave ? 50 : 70, brave ? 56 : 80), swings: brave ? [66] : [], trips: brave ? [[67, [-1, 0, 0.05], 1.3]] : [] }); });
    },
    e_big(c, t) {
      const me = [-2.9, 0, 1.6], L = [-0.3, 0, 0], H = [30, 46, 66], s = 2.7, rec = H.slice(0, 2).reduce((m, h) => Math.max(m, bump(t, h, h + 2, h + 5, h + 14)), 0), E = [2.35, 0, 0.05];
      wolfLie(c, { pos: L, yaw: 0, s, pose: { crouch: 0.35 + 0.4 * bump(t, 18, 26, 66, 70) - 0.3 * rec, jaw: 0.35 + 0.65 * bump(t, 18, 24, 34, 40) + 0.4 * rec, head: -0.12 + 0.1 * Math.sin(t * 0.14) + 0.2 * rec }, t0: 6, from: me, b: 1, tg: 67, amp: 0.1 + 0.25 * rec, noline: true, r: 1.7, rz: 1.1 }, t);
      for (const h of H.slice(0, 2)) struck(c, [L[0] + 1.35, 1.35, 0.05], [1, 0, 0], t - h, ROSE, 1.3);
      you(c, me, -0.3, act(t, [[0, SHOW], [16, STAND], [30, { ...STAND, raiseR: 1.9, raiseL: 1.9, spreadR: -0.6, spreadL: -0.6 }], [60, { ...STAND, raiseR: 1.9, raiseL: 1.9, spreadR: -0.6, spreadL: -0.6 }], [74, STAND]]), t, 2);
      foe(c, E, Math.PI, t, { swings: H, trips: [[67, [-1, 0, -0.05], 1.6]], cower: 0.7 * Math.max(bump(t, 12, 18, 20, 23), bump(t, 32, 35, 36, 39), bump(t, 48, 52, 55, 59)) }); foe(c, [3.6, 0, -1.3], Math.PI, t, { seed: 3, kind: 'skeleton', cower: 0.8 * bump(t, 14, 22, 70, 80) });
    },
    e_long(c, t) {
      const me = [-1.3, 0, 1.6], b = belief(t, 26, 60); glassLie(c, LONG, [-0.6, 0, 0], 3, t, b, { made: t - 6, bh: 0.3, dim: 0.45 }); pool(c, [1.0, 0, 1.2], 0.8, smooth(6, 18, t), t, b, 4.9); pool(c, [-2.2, 0, -3.35], 3.3, smooth(6, 18, t), t, b, 0.8);
      you(c, me, 0, act(t, [[0, STAND], [6, WIDE], [24, STAND]]), t, 2); pal(c, [-2.6, 0, 0.1], -1.2, STAND);
      foe(c, walkTo([4.6, 0, 2.6], [2.3, 0, 2.9], 0, 30, t), Math.PI - 0.1, t, { walk: t < 30, pose: { raiseR: 1.5 + 0.3 * Math.sin(t * 0.4) } }); foe(c, t < 34 ? walkTo([5, 0, -0.6], [2.3, 0, -0.6], 0, 34, t) : walkTo([2.3, 0, -0.6], [2.4, 0, -4.9], 34, 86, t), t < 34 ? Math.PI : mixN(Math.PI, Math.PI * 1.5, smooth(32, 40, t)), t, { walk: true, seed: 2 }); foe(c, walkTo([-0.4, 0, -7.6], [-1.6, 0, -4.7], 0, 44, t), Math.PI / 2 + 0.3, t, { walk: t < 44, kind: 'skeleton', pose: { raiseR: 0.4, raiseL: 1 } });
    },
    e_moving(c, t) {
      const dx = 2.6 * smooth(18, 84, t), W = wallOf([0.4 + dx, 0, 0], 0, 5, 3, stonework, 0.45); glassLie(c, W, [0.4 + dx, 0, 0], 3, t, belief(t, 10, 40), { made: t - 2, r: 0.9, rz: 2.8, bh: 0.3, dim: 0.55 });
      const w = mixPose(STAND, walking(t * 0.22, 0.7), bump(t, 16, 24, 80, 88)); you(c, [-1.6 + dx, 0, 0.8], 0, { ...w, raiseR: 1.35, raiseL: 1.35, spreadR: 0.2, spreadL: 0.2 }, t, 2); pal(c, [-1.9 + dx, 0, -0.9], 0, w);
      [[4.4, 0.9, 0], [5.0, -0.8, 1]].forEach(([x, z, s]) => { const bk = 1.7 * smooth(34, 90, t); foe(c, [x + bk, 0, z], Math.PI, t, { seed: s, walk: t > 34 ? 0.5 : false, kind: s ? 'skeleton' : 'zombie', pose: { raiseR: mixN(1.45, 0.7, smooth(24, 40, t)), raiseL: mixN(1.4, 0.8, smooth(24, 40, t)), headPitch: -0.15 * smooth(24, 40, t), lean: -0.15 * smooth(24, 40, t) } }); });
    },
    /** One foe that seems to strike the one at `to`, at tick T: its real body, and its own arm once more over it. */
    seems(c, kind, p, y, T, to, t, o) {
      const k = smooth(T - 6, T - 1, t) * (1 - smooth(T + 11, T + 17, t)), rel = wrap(yawTo(p, to) - y), left = rel < 0, A = wound(rel), B = reach(rel), q = foe(c, p, y, t, { kind, ...o });
      if (k > 0.02) { pool(c, q, 0.85, k * 0.9, t, 0.4); falseArm(c, kind, q, y, act(t, [[T - 6, A], [T, A], [T + 4, B]]), left, k, t, { b: 0.35 }); }
      struck(c, add(lerp(p, to, 0.74), [0, 1.35, 0]), sub(to, p), t - T - 4, SAND);
    },
    e_spreads(c, t) {
      const me = [-3.0, 0, 1.3], P = [[0.1, 0, 0.9], [0.9, 0, -0.5], [2.1, 0, 0.6], [2.9, 0, -0.9], [3.9, 0, 0.5]], T = [12, 28, 44, 60];
      you(c, me, -0.2, act(t, [[0, STAND], [8, { ...SHOW, spreadR: 0.8 }], [24, STAND], [50, { ...STAND, raiseR: 0.6, raiseL: 0.6, spreadR: -0.4, spreadL: -0.4 }]]), t, 2);
      P.forEach((p, i) => { const pv = i ? P[i - 1] : P[1], y = turnTo(Math.PI + 0.1 * (i - 2), yawTo(p, pv), i ? smooth(T[i - 1] + 6, T[i - 1] + 12, t) : smooth(T[0] + 13, T[0] + 20, t)), o = { seed: i, swings: i ? [T[i - 1] + 14, T[i - 1] + 34, T[i - 1] + 54].filter(x => x < 95) : [T[0] + 26, T[0] + 46, T[0] + 66], hits: i < 4 ? [[T[i] + 15, 0.06, false], [T[i] + 35, 0.06, false]].filter(h => h[0] < 95) : [], dir: norm(sub(p, P[Math.min(4, i + 1)])), pose: i === 3 ? { raiseR: 1.0, raiseL: 0.8 } : {} }, kind = i === 3 ? 'skeleton' : 'zombie';
        if (i < 4) this.seems(c, kind, p, y, T[i], P[i + 1], t, o); else foe(c, p, y, t, { kind, ...o }); if (i) struck(c, chest(lerp(p, pv, 0.7), 1.3), sub(pv, p), t - T[i - 1] - 14, ROSE); });
    },
    e_grudge(c, t) {
      const me = [-2.9, 0, 1.7], A = [0.3, 0, 0], B = [1.55, 0, 0.1], fall = 84; you(c, me, -0.35, act(t, [[0, STAND], [6, { ...SHOW, raiseR: 1.4, spreadR: -0.3 }], [13, { ...SHOW, raiseR: 1.5, spreadR: 0.4 }], [26, STAND], [44, { ...STAND, raiseR: 0.6, raiseL: 0.6, spreadR: -0.4, spreadL: -0.4 }]]), t, 2);
      const yA = turnTo(Math.PI + 0.7, 0, smooth(22, 28, t)), yB = turnTo(Math.PI - 0.5, Math.PI, smooth(14, 19, t)), sA = [34, 50, 62, 74, 84], sB = [26, 42, 56, 68]; this.seems(c, 'zombie', A, yA, 9, B, t, { swings: sA, hits: sB.map(h => [h, 0.05, false]), dir: [-1, 0, 0] });
      foe(c, B, yB, t, { seed: 2, swings: sB, hits: [...sA.slice(0, 4).map(h => [h, 0.05, false]), [fall, 1.2, true]], dir: [1, 0, 0.1], armour: { helmet: 1 } }); for (const h of [...sA, ...sB]) thud(c, [0.95, 1.3, 0.05], [sA.includes(h) ? 1 : -1, 0, 0.2], h, t, h === fall ? 1.5 : 0.8, h);
      if (!c.solid()) { const k = bump(t, 18, 28, fall, fall + 5); const d = sub(B, A); pool(c, mul(add(A, B), 0.5), Math.hypot(d[0], d[2]) / 2 + 0.75, k, t, 1, 0.85, Math.atan2(d[2], d[0])); }
      const sh = i => 0.7 + 0.5 * Math.sin(t * 0.13 + i); foe(c, [1.3, 0, -1.9], Math.PI / 2 + 0.2, t, { seed: 3, pose: { raiseR: 0.4 + sh(0) * bump(t, 40, 48, 70, 78), raiseL: 0.3, headPitch: -0.05 } }); foe(c, [3.1, 0, -1.1], Math.PI - 0.5, t, { seed: 4, kind: 'skeleton', pose: { raiseR: 0.3, raiseL: 0.3 + sh(2) * bump(t, 44, 52, 74, 80) } });
    },
    e_longs(c, t) {
      const k = 2.2 + 5.8 * smooth(8, 90, t) ** 0.9, b = belief(t, 14, 60), at = [-0.4, 0, -1.4]; you(c, [-4.4, 0, 2.2], -0.1, act(t, [[0, STAND], [8, { ...WIDE, raiseR: 2.4, raiseL: 2.4 }]]), t, 2);
      tallLie(c, at, 0, k, { ...STANDG, headPitch: 0.35, raiseR: 0.3 + 0.1 * Math.sin(t * 0.06), raiseL: 0.2, spreadR: 0.4, spreadL: 0.4 }, 0.2 * smooth(4, 10, t) + 0.8 * smooth(10, 30, t), { b }, t);
      [[4.6, -0.9, 0], [5.4, 0.8, 1], [6.6, -0.2, 2], [6.2, 2.0, 3]].forEach(([x, z, s], i) => { const bk = smooth(16, 90, t); foe(c, [x + 3.0 * bk, 0, z], Math.PI, t, { seed: s, walk: 0.5, cower: smooth(16 + i * 4, 30 + i * 4, t), kind: i === 2 ? 'skeleton' : 'zombie' }); });
    },
    e_shorts(c, t) {
      const hit = 24, k = 3.7, F = [4.6, 0, -0.1], up = bump(t, 13, 18, 21, 24), dn = smooth(20, 24, t), g = { ...STANDG, headPitch: 0.35, lean: -0.1 * up + 0.14 * dn, legR: 0.1 + 1.15 * up * (1 - dn) + 0.5 * dn, kneeR: 1.0 * up * (1 - dn), legL: -0.08 - 0.45 * dn, spreadR: 0.3 + 0.35 * up, spreadL: 0.3 + 0.35 * up }, G = [mixN(0.1, 2.0, smooth(16, 24, t)), -0.53 * dn, -1.0];
      you(c, [-3.0, 0, 1.9], -0.12, clap(t, 12), t, 2); clapped(c, [-3.0, 0, 1.9], -0.12, 12, t); tallLie(c, G, 0, k, g, smooth(3, 9, t), { b: 1, tc: 12, tg: 40 }, t); if (t >= 10 && t < 50) { const u = smooth(10, 23, t); shadow(c, F, mixN(3.6, 2.5, u), u * (1 - smooth(38, 48, t))); }
      [[3.7, -0.7], [4.5, 0.8], [5.6, -0.2], [5.1, 1.9]].forEach(([x, z], i) => foe(c, [x, 0, z], Math.PI, t, { seed: i, kind: i === 2 ? 'skeleton' : 'zombie', hits: [[hit + i, 2.8, true]], dir: norm([Math.max(0.25, x - F[0]), 0, z - F[2]]), lift: 1.1, over: 17 })); land(c, [4.9, 0.7, -0.1], [1, 0, 0.1], hit, t, 2.3, 3); rise(c, F, 2.7, 1.0, hit, t); if (t >= hit) for (let i = 0; i < 5; i++) K.chips(c, [F[0] + 1.8 * Math.cos(i * 1.3), 0.1, F[2] + 1.4 * Math.sin(i * 1.3)], UP, hit, t, DIRT, 6, i + 4, 20, 0.26);
    },
    e_all(c, t) {
      const me = [-0.2, 0, 0.3], tc = 30, hit = 38, Q = [[1.6, 0, 0.9], [-2.0, 0, 0.8], [0.9, 0, -1.8], [-1.4, 0, -1.4]]; you(c, me, 0.6, clap(t, tc), t, 4 * smooth(70, 90, t)); clapped(c, me, 0.6, tc, t);
      Q.forEach((p, i) => {
        const d = norm(sub(p, me)), y = Math.atan2(d[2], d[0]), E = add(p, mul(d, 1.55)), told = t >= tc, idle = { crouch: 0.6 + 0.1 * Math.sin(t * 0.2 + i), jaw: 0.35 };
        if (i === 0 || i === 3) { const sp = spring(t, p, E, tc, hit); wolfLie(c, { pos: told ? sp.pos : p, yaw: y, pose: told ? sp.pose : idle, t0: -40, b: 1, tc: told ? tc : null, tg: 56 }, t); }
        else if (i === 1) { const run = clamp((t - tc - 2) / 6, 0, 1), q = add(p, mul(d, 0.55 * run + 0.4 * smooth(hit, hit + 12, t))); wolfLie(c, { boxes: bullOf(q, y, { seed: 1, s: 1.15, low: told ? 1 - 0.9 * smooth(hit - 1, hit + 3, t) : 0.4, run: t > tc && t < hit + 8 ? t * 0.9 : null }), pos: q, H: 1.95, bh: 0.155, r: 1.3, rz: 0.8, lay: y, sh: 0.8, t0: -40, b: 1, tc: told ? tc : null, tg: 56 }, t); }
        else { const k = 3.0, yy = told ? 0.9 * (1 - easeIn(clamp((t - tc) / 8, 0, 1))) + 0.9 * 0 : 0.9 + 0.08 * Math.sin(t * 0.12), g = [E[0] - 0.35, yy, E[2] - 0.75]; if (t < 80) lie(c, { boxes: giantOf(g, 0, k, {}).filter(b => b[0][1] - yy < 0.33 * GH(k) && b[0][2] > g[2]), pos: [E[0], 0, E[2]], y0: yy, H: 2.6, bh: 0.17, r: 1.2, sh: 1.0, t0: -40, b: 1, tc: told ? tc : null, tg: 56, noline: true }, t); }
        if (i === 2 && t >= hit - 1 && t < 58) return; foe(c, i === 2 && t >= 58 ? E : E, y + Math.PI, t, { seed: i, hits: i === 2 ? [] : [[hit, 2.4, true]], dir: d, kind: i === 2 ? 'skeleton' : 'zombie', cower: 0.5 * (1 - smooth(hit, hit + 2, t)), pose: i === 2 && t >= 58 ? { tumble: 1.45, raiseR: 2.4, raiseL: 1.4 } : {} }); land(c, chest(add(E, mul(d, -0.2)), 1.15), d, hit, t, 1, i + 3);
      });
    },
    e_stays(c, t) {
      const me = [-2.1, 0, 1.2], tc = 8, H = [26, 44, 64], E = [[1.5, 0, 0], [2.6, 0, -0.9], [2.8, 0, 0.9]], S = [[0, 0, 0], [0.95, 0, 0], [1.6, 0, -0.45]], home = [-1.2, 0, 0.35];
      const sp = hunt(t, S, E, H); let pos = sp.pos, yaw = sp.yaw, ps = sp.pose;
      if (t > 78) { const u = smooth(78, 89, t); pos = lerp(sp.pos, home, u); yaw = turnTo(turnTo(sp.yaw, yawTo(S[2], home), smooth(78, 82, t)), -0.5, smooth(86, 91, t)); ps = { crouch: (sp.pose.crouch || 0) * (1 - u), run: t * 0.75, gait: bump(t, 78, 81, 85, 90), curl: smooth(88, 94, t), jaw: 0.25 }; }
      wolfLie(c, { pos, yaw, pose: ps, t0: -40, b: 1, tc }, t);
      const sit = smooth(26, 38, t); if (c.solid()) c.box([me[0] - 0.1, 0.25, me[2]], 0.4, 0.25, 0.4, 0, 0, 0, LOG, 1); you(c, add(me, [0.3 * (1 - sit), -0.22 * sit, 0]), -0.4, t < 24 ? clap(t, tc) : mixPose(STAND, { raiseR: 0.7 + 0.5 * smooth(88, 94, t), raiseL: 0.7, spreadR: -0.3, spreadL: -0.3, legR: 1.45, legL: 1.35, lean: -0.1 }, sit), t, 2); clapped(c, me, -0.4, tc, t);
      E.forEach((q, j) => { foe(c, j ? walkTo(add(q, [2.4, 0, 0]), q, 6, 22 + j * 14, t) : q, Math.PI, t, { seed: j, walk: j && t < 22 + j * 14, hits: [[H[j], 2.4, true]], dir: norm([1, 0, [0.05, -0.5, 0.4][j]]) }); land(c, chest(add(q, [-0.2, 0, 0]), 1.15), [1, 0, 0], H[j], t, 1, H[j]); });
    },
  });

  // ---------------------------------------------------------------- the three Supers
  const SKY_R = 5.6, tileD = (x, z) => Math.hypot(x + 0.5, z + 0.5), SUP = {
    under: { cam: { target: [0, -0.7, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.62, dist: 12.6 }, beats: [[0, 'Offense: six of them, all round you'], [14, 'You point down'], [22, 'There isn\'t any ground. It\'s sky'], [40, 'You and your friend don\'t look'], [84, 'You clap, and the ground comes true'], [94, 'It\'s the ground that hits them']] },
    house: { cam: { target: [0, 1.5, 0.3], yaw: -Math.PI / 2 + 0.44, pitch: 0.34, dist: 12.6 }, beats: [[0, 'Defense: your friends, and a lot of arrows'], [12, 'A house. A real one, for now'], [30, 'It has a shadow. Nothing gets in'], [52, 'Your side can still shoot out'], [96, 'And then it was never there']] },
    fine: { cam: { target: [-0.5, 0.95, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.3, dist: 6.8 }, beats: [[0, 'Support: two friends in trouble'], [12, 'You tell them they\'re fine'], [30, 'It lands, and the mark of it slides off'], [44, 'They\'re fine'], [72, 'Honestly, they\'re fine'], [98, 'Only half of it turns out to be true']] },
  };
  scene({
    id: 'supers', name: 'The three Supers', kind: 'Super · with a class', length: 128, night: false, ground: false, cam: SUP.under.cam, camFor: o => SUP[o.role].cam,
    options: [{ key: 'role', label: 'Class', values: [['under', 'Nothing Under Them'], ['house', 'Safe as Houses'], ['fine', 'You\'re Fine']] }],
    about: 'Offense: for five seconds the ground round you is sky, and your foes fall through it, over and over, while you and your friends stand on nothing. Then the ground comes true. Defense: a whole house goes up round your team, and it\'s real until you\'re done with it. Support: your friends believe they\'re unhurt, so they are. Afterwards, only half of it turns out to be true.',
    beatsFor: o => SUP[o.role].beats, beats: [[0, '']],
    build: ['Nothing Under Them: foes are held where they are and shown falling; they\'re never moved below ground, so nobody can be lost or stuck', 'Safe as Houses: the walls stop shots and foes for ten seconds and place no blocks', 'You\'re Fine: damage taken is counted, half is forgiven, and the half that\'s true can\'t kill', 'Bosses: the sky holds one for a second and a half, and the landing counts for half'],
    stage(c, opt) { if (opt.role !== 'under') K.ground(c); else if (c.solid()) for (let x = -26; x < 26; x++) for (let z = -26; z < 16; z++) if (tileD(x, z) >= SKY_R) grassTile(c, x, z); },
    draw(c, t) { this[this.opt.role](c, t); },
    under(c, t) {
      const open = 18, tc = 84, hit = 94, R = SKY_R * smooth(open, open + 12, t) * (1 - smooth(hit - 5, hit, t)), sky = R > 0.05, me = [0, 0, 0], fr = [-1.5, 0, 1.2];
      if (c.solid()) for (let x = -6; x < 6; x++) for (let z = -6; z < 6; z++) { const d = tileD(x, z); if (d < SKY_R && d >= R) grassTile(c, x, z); }
      if (c.soft() && sky) for (let i = 0; i < 16; i++) { const a = hash(41, i) * TAU, r = 1 + 7 * hash(42, i), y = -19 + ((hash(43, i) * 15 + t * 0.3) % 15), x = Math.cos(a) * r, z = Math.sin(a) * r - 4, w = 0.9 + 1.3 * hash(44, i), k = 0.75 * smooth(-19, -16, y) * (1 - smooth(-6.5, -4, y)) * smooth(open + 4, open + 12, t) * (1 - smooth(hit - 6, hit - 1, t)); for (const s of [1, 0.7]) c.disc([x, y + (1 - s), z], UP, w * s, [1, 1, 1], k * 0.8, k * 0.25); }
      if (!c.solid() && sky) for (let q = 0; q < 2; q++) { const n = 60, rr = R + 0.15 * q, P = i => { const a = i / n * TAU; return [Math.cos(a) * (rr + 0.12 * Math.sin(a * 7 + t * 0.2)), 0.03, Math.sin(a) * (rr + 0.12 * Math.sin(a * 7 + t * 0.2))]; }; for (let i = 0; i < n; i++) c.line(P(i), P(i + 1), 0.16, t < tc ? mixc(SAND, ROSE, belief(t, 30, 74)) : ROSE, (c.soft() ? 0.7 : 0.3), (c.soft() ? 0.7 : 0.3)); }
      const pz = t < 76 ? act(t, [[0, STAND], [10, { ...STAND, raiseR: 2.6 }], [15, { ...STAND, raiseR: 0.7, spreadR: 0.2, headPitch: 0.2 }], [22, { ...STAND, raiseR: 0.7, spreadR: 0.2, headPitch: 0 }], [34, STAND]]) : clap(t, tc);
      if (sky) for (const p of [me, fr]) falseGround(c, p, smooth(open, open + 8, t) * (1 - smooth(hit - 6, hit - 1, t)), t, { r: 1.35, all: true });
      you(c, me, 0.3, pz, t, 1, { sh: 1 - smooth(open, open + 5, t) + smooth(hit - 2, hit + 2, t) }); clapped(c, me, 0.3, tc, t); if (R < 1) shadow(c, fr, 0.62, 1); K.figure(c, 'ally', fr, -0.6, { ...STAND, headPitch: -0.15 });
      [[2.4, 0.4], [1.2, -2.7], [-1.6, -2.4], [-3.4, -0.4], [3.4, 2.1], [0.6, 3.3]].forEach(([x, z], i) => {
        const te = open + 2 + Math.hypot(x, z) * 1.9, e = t - te, seed = i, y0 = yawTo([x, 0, z], me);
        if (e < 0) { foe(c, [x, 0, z], y0, t, { seed }); return; }
        if (t < hit) { const drop = 2.7 * (1 - Math.exp(-0.012 * e * e)), up = easeIn(clamp((t - 88) / 6, 0, 1)), y = -(drop + 0.35 * Math.sin(t * 0.09 + i)) * (1 - up); K.figure(c, i % 3 === 2 ? 'skeleton' : 'zombie', [x, Math.min(0, y), z], y0, { raiseR: 2.4 + 0.4 * Math.sin(t * 0.4 + i), raiseL: 2.2 - 0.4 * Math.sin(t * 0.4 + i), spreadR: 0.7, spreadL: 0.7, legR: 0.6 * Math.sin(t * 0.35 + i), legL: -0.6 * Math.sin(t * 0.35 + i), tumble: (e * 0.11) % TAU * (1 - up) + 1.45 * up }); return; }
        const b = 0.9 * Math.sin(Math.PI * clamp((t - hit) / 11, 0, 1)); foe(c, [x, b, z], y0, t, { seed, kind: i % 3 === 2 ? 'skeleton' : 'zombie', pose: { tumble: 1.45 + 0.4 * Math.sin(Math.PI * clamp((t - hit) / 11, 0, 1)), raiseR: 2.4, raiseL: 1.2, hurt: 0 } }); knock(c, [x, 0.15, z], UP, hit, t, DIRT, mixc(ROSE, [1, 0.9, 0.8], 0.4), 1.25, i + 3);
      });
      if (t >= hit) rise(c, me, 5.2, 0.5, hit, t);
    },
    house(c, t) {
      const t0 = 10, tg = 100, H = houseOf([0, 0, 0], 7, 5, 3, { lit: true }), on = t >= t0 + 14 && t < tg;
      if (t >= t0 && t < tg) { glassLie(c, H, [0, 0, 0], 5.4, t, belief(t, t0 + 2, t0 + 16), { made: t - t0, bh: 0.34, r: 4.4, rz: 3.4, pa: 0.5, a: 0.5, tint: 0.1, dim: 0.4 }); if (c.soft()) { const k = smooth(t0 + 8, t0 + 18, t); c.quad([-3.7, 0.024, -2.8], [-3.7, 0.024, 2.9], [3.7, 0.024, 2.9], [3.7, 0.024, -2.8], BLACK, 0.42 * k, 0.42 * k, 0.42 * k, 0.42 * k); } if (c.glow() && on) for (const [a, b] of [[[-3.5, 3], [3.5, 3]], [[-3.5, -2.5], [3.5, -2.5]]]) c.line([a[0], 3, b[1] > 0 ? 2.5 : -2.5], [b[0], 3, b[1] > 0 ? 2.5 : -2.5], 0.06, ROSE, 0.35, 0.35); }
      else if (t >= tg && t < tg + 14) { const e = (t - tg) / 14; if (!c.solid()) cut(c, H, { bh: 0.34, at: i => ({ ghost: true, o: [(i % 2 ? 1 : -1) * 3.2 * easeIn(e), 0, 0], a: (c.soft() ? 0.5 : 0.01) * (1 - e), tint: [SAND, 0.15], cap: c.glow() ? [SAND, 0.06 * (1 - e)] : null }) }); }
      you(c, [0.2, 0, 0.6], 0.4, act(t, [[0, STAND], [8, WIDE], [14, { ...WIDE, raiseR: 2.6, raiseL: 2.6, spreadR: 0.3, spreadL: 0.3 }], [26, STAND]]), t, 2);
      const sh = bump(t, 40, 48, 54, 58) + bump(t, 70, 78, 84, 88); pal(c, [1.4, 0, -0.4], 0.02, { raiseR: 1.5 * sh + 0.1, raiseL: 1.5 * sh + 0.1, spreadR: -0.3 * sh }, { bow: true }); pal(c, [-1.6, 0, 0.7], 2.6, { ...KNEEL, headPitch: 0 }); pal(c, [-1.0, 0, -0.9], -1.9, STAND);
      const SK = [[6.6, 0, -0.5], [6.3, 0, 1.6]]; SK.forEach((p, i) => foe(c, p, Math.PI, t, { kind: 'skeleton', seed: i, pose: { raiseR: 1.45, raiseL: 1.5, spreadR: -0.3 }, hits: i ? [[93, 1.6, true]] : [[62, 1.6, true]], dir: [1, 0, 0] })); foe(c, walkTo([-7.4, 0, 1.6], [-4.35, 0, 0.9], 0, 40, t), 0, t, { walk: t < 40, seed: 3, swings: [50, 66, 82] }); foe(c, walkTo([1.2, 0, 7], [0.9, 0, 3.4], 0, 44, t), -Math.PI / 2, t, { walk: t < 44, seed: 5, swings: [58, 74, 90] });
      for (const [a, z, y] of [[20, -0.5, 1.4], [30, 1.6, 1.3], [44, -0.5, 1.6], [68, 1.6, 1.4], [82, 1.6, 1.2]]) { const e = t - a, s = e / 6; if (e >= 0 && e < 6) K.arrow(c, [6 - 2.6 * s, y, z * 0.98], [-1, 0, 0]); else if (e >= 6 && e < 18) { const q = e - 6; K.arrow(c, [3.7 + 0.1 * q, Math.max(0.05, y + 0.06 * q - 0.02 * q * q), z], [-1, 0.6 * Math.sin(q), 0.3]); struck(c, [3.55, y, z], [1, 0, 0], q, ROSE, 1.2); } }
      for (const [a, z, p] of [[56, -0.45, SK[0]], [87, 0.6, SK[1]]]) { const s = (t - a) / 6; if (s >= 0 && s < 1) K.arrow(c, lerp([1.9, 1.35, -0.4], chest(p, 1.35), s), norm(sub(p, [1.4, 0, -0.4]))); }
      for (const [h, p] of [[50, [-3.6, 1.3, 0.8]], [66, [-3.6, 1.3, 0.8]], [82, [-3.6, 1.3, 0.8]], [58, [0.9, 1.3, 2.6]], [74, [0.9, 1.3, 2.6]], [90, [0.9, 1.3, 2.6]]]) { struck(c, p, p[0] < -3 ? [1, 0, 0] : [0, 0, 1], t - h, ROSE, 1.4); }
    },
    fine(c, t) {
      const me = [-3.5, 0, 1.5], A = [[-1.5, 0, 0], [1.3, 0, -0.2]], E = [[-0.35, 0, -0.35], [2.45, 0, -0.35]], HI = [[30, 58], [44, 72]], end = 98, on = bump(t, 12, 20, end, end + 4);
      you(c, me, -0.45, act(t, [[0, STAND], [10, SHOW], [16, { ...SHOW, raiseR: 1.7, spreadR: 0.3 }], [30, STAND], [92, STAND], [102, { ...STAND, raiseR: 0.6, raiseL: 0.6, spreadR: 0.8, spreadL: 0.8 }]]), t, 2);
      A.forEach((p, i) => {
        const back = HI[i][0], q = i ? 1 : 1, hurtNow = t >= end + 6 ? fade(t - end - 6, 9, 0.6, 7) : 0, sw = i ? 58 : 52, guard = { ...STAND, raiseR: 1.0, raiseL: 0.9 };
        shadow(c, p, 0.62, 1); K.figure(c, 'ally', p, 0, { ...mixPose(guard, CUT1, bump(t, sw - 8, sw - 3, sw + 2, sw + 10) * 0.8), hurt: hurtNow, lean: -0.25 * hurtNow });
        if (c.glow() && on > 0) { const bx = body('ally', p, 0, guard); lightUp(c, bx, 1.9, ROSE, u => 0.12 * on + 0.3 * on * Math.exp(-(((u * 6 - (t % 26) * 0.32) / 0.7) ** 2))); } if (on > 0) heat(c, [p[0], 0, p[2]], 0.8, 2.3, 0.8 * on, t + p[0] * 9, mixc(DAWN, ROSE, 0.4), 6);
        // each blow lands, and the mark of it slides off them and hangs there
        HI[i].forEach((h, j) => { const e = t - h, ret = j === 0, back1 = ret ? smooth(end, end + 6, t) : 0, gone = ret ? smooth(end + 6, end + 10, t) : smooth(end, end + 10, t); if (e < 0 || gone > 0.98) return; const so = easeOut(clamp(e / 12, 0, 1)) * (1 - back1), y0 = j ? 0.95 : 1.12, rec = 0.03 * Math.sin(t * 0.12 + j);
          for (let s = 0; s < 4; s++) { const o = so * (0.75 + 0.42 * j + (s % 2 ? 0.16 : 0)), m = add(p, [-o, y0 - 0.15 + 0.19 * s + rec, 0.1 + (0.5 + 0.2 * j) * o]), w = 0.46 - 0.08 * Math.abs(s - 1.5), a = (c.soft() ? 0.85 : 0.5) * (1 - gone), col = mixc(ROSE, SAND, gone); if (c.solid()) continue; const drop = ret ? 0 : -0.5 * gone; c.ribbonW([-1, -0.5, 0, 0.5, 1].map(x => add(m, [0.1 * (1 - x * x) - 0.03, drop, x * w])), [0.015, 0.075, 0.095, 0.075, 0.015], c.soft() ? mixc(col, ROSE_D, 0.25) : col, [0.1 * a, a, a, a, 0.1 * a]); }
          struck(c, chest(p, 1.2), [1, 0, 0], e, ROSE, 1.2); });
        foe(c, E[i], Math.PI, t, { seed: i, swings: HI[i], kind: 'zombie', hits: i ? [[59, 0.15, false]] : [[53, 0.15, false]], dir: [1, 0, 0] });
      });
      if (c.glow() && t > 10 && t < 30) { const h = K.hand(me, -0.45, SHOW, 1); A.forEach(p => { const u = smooth(12, 20, t); c.line(h, lerp(h, chest(p), u), 0.09, ROSE, 0.1, 0.5 * (1 - smooth(22, 30, t))); }); }
    },
  });

  // ---------------------------------------------------------------- hidden techniques
  const PALMS = [...[0, 1].flatMap(k => { const x = k ? 1.9 : -1.7, z = k ? -1.7 : -1.2, B = [[[x, 1.6, z], [0.18, 1.6, 0.18], rotZ(k ? -0.08 : 0.1), LOG]]; for (let i = 0; i < 6; i++) { const a = i / 6 * TAU; B.push([[x + 0.6 * Math.cos(a), 3.15, z + 0.6 * Math.sin(a)], [0.62, 0.05, 0.2], mm(rotY(-a), rotZ(-0.35)), LEAF]); } return B; }), ...Array.from({ length: 9 }, (_, i) => { const a = i * 0.8 + 0.4; return [[1.95 * Math.cos(a) * 1.2, 0.28, 1.35 * Math.sin(a) * 1.15], [0.05, 0.28, 0.05], rotZ(0.1 * (i % 3 - 1)), LEAF]; })];
  const SIGN = [[[-0.75, 0.5, 1.7], [0.08, 0.5, 0.08], I3, LOG], [[-0.75, 1.1, 1.72], [0.5, 0.27, 0.06], I3, PLANK], ...[0, 1, 2].map(i => [[-0.75 - 0.05 * (i % 2), 1.22 - 0.12 * i, 1.79], [0.36 - 0.07 * (i % 2), 0.025, 0.01], I3, mul(LOG, 0.7)])], FENCES = [-4, -3, -2, 2, 3, 4].flatMap(x => [[[x, 0.6, 1.9], [0.12, 0.6, 0.12], I3, LOG], [[x + 0.5, 0.85, 1.9], [0.4, 0.07, 0.06], I3, LOG], [[x + 0.5, 0.45, 1.9], [0.4, 0.07, 0.06], I3, LOG]]);
  const HID = {
    oasis: { cam: { target: [0.2, 1.2, 0], yaw: -Math.PI / 2 + 0.16, pitch: 0.26, dist: 10 }, beats: [[0, 'Hot sand, clear sky, about noon'], [10, 'A False Front, and it\'s water'], [34, 'Everything thirsty can see it'], [60, 'They forget all about you'], [90, 'It tastes of sand']] },
    dog: { cam: { target: [0, 1.0, 0], yaw: -Math.PI / 2 + 0.14, pitch: 0.24, dist: 9 }, beats: [[0, 'A gate, and a sign on it'], [14, 'You read the sign, and cry wolf'], [26, 'So now there\'s a dog'], [48, 'It hears something'], [60, 'It says so'], [74, 'They think of somewhere else to be'], [104, 'Good dog']] },
    picture: { cam: { target: [0.4, 1.4, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.16, dist: 7.6 }, beats: [[0, 'Two of them behind you, and a painting'], [18, 'You look at it, and tell it you\'re in it'], [30, 'You\'re in it'], [54, 'They look everywhere'], [92, 'Then you step out again']] },
  };
  scene({
    id: 'hidden', name: 'Hidden techniques', kind: 'Found by trying things', length: 120, night: false, ground: false, cam: HID.oasis.cam, camFor: o => HID[o.how].cam,
    options: [{ key: 'how', label: 'Which', values: [['oasis', 'Oasis'], ['dog', 'Beware of the Dog'], ['picture', 'In the Picture']] }],
    about: 'Nobody tells you about these. Put a False Front on hot sand at noon and it\'s an oasis, and everything thirsty for thirty blocks goes to drink. Cry wolf at a sign, and there\'s a dog under it until morning. Look at a painting while you make a False Front, and you\'re in the painting.',
    beatsFor: o => HID[o.how].beats, beats: [[0, '']],
    build: ['Hidden techniques register with Techniques.register, which gives the hint, the advancement and the Guide page', 'Beware of the Dog: hostile mobs turn round ten blocks off; one per player, and it\'s gone when touched', 'In the Picture: you\'re hidden and can\'t act for up to twelve seconds; breaking the painting puts you out'],
    stage(c, opt) {
      if (opt.how === 'oasis') { if (c.solid()) for (let x = -26; x < 26; x++) for (let z = -26; z < 14; z++) { const k = 0.9 + 0.12 * hash(x * 31 + 7, z * 17 + 3); c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], mul(DESERT, k), 1); } real(c, [[[-7, 1.2, -6], [0.45, 1.2, 0.45], I3, rgb(0x4f8a3a)], [[7.6, 0.9, -5], [0.45, 0.9, 0.45], I3, rgb(0x4f8a3a)], [[8, 1.5, -9], [2.4, 1.5, 1.6], I3, mul(DESERT, 0.86)]]); }
      else if (opt.how === 'dog') { K.ground(c); if (c.solid()) for (let x = -5; x < 5; x++) for (let z = -3; z < 1; z++) { c.litFace([x, 0.014, z], [x, 0.014, z + 1], [x + 1, 0.014, z + 1], [x + 1, 0.014, z], mul(DIRT, 0.7 + 0.12 * (z & 1)), 1); for (let k = 0; k < 3; k++) c.box([x + 0.2 + 0.3 * k, 0.32, z + 0.5 + 0.12 * (k - 1)], 0.03, 0.32, 0.03, 0, 0, 0, mul(HAY, 0.85 + 0.2 * hash(x * 5 + k, z)), 1); } real(c, FENCES); real(c, SIGN); }
      else { if (c.solid()) for (let x = -12; x < 12; x++) for (let z = -2; z < 10; z++) c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], mul(PLANK, 0.72 + 0.12 * hash(x * 3, z * 7)), 1); real(c, wallOf([0, 0, -2.4], Math.PI / 2, 24, 6, (i, j) => (j === 0 ? COBBLE : i % 6 === 2 ? LOG : mul(PLANK, 0.92)), 0.4)); if (c.solid()) { c.box([1.2, 1.75, -1.98], 1.62, 1.22, 0.05, 0, 0, 0, rgb(0x5a3a20), 1); c.box([1.2, 1.75, -1.95], 1.5, 1.1, 0.05, 0, 0, 0, rgb(0x9cb7c9), 1); c.box([1.2, 1.02, -1.93], 1.5, 0.37, 0.05, 0, 0, 0, rgb(0x7f9a58), 1); c.box([0.35, 1.5, -1.92], 0.4, 0.22, 0.05, 0, 0, 0, rgb(0xb7a07a), 1); c.box([0.35, 1.82, -1.92], 0.48, 0.12, 0.05, 0, 0, 0, rgb(0x8a4a38), 1); c.box([2.25, 2.4, -1.92], 0.2, 0.2, 0.05, 0, 0, 0, rgb(0xf2dfa2), 1); } }
    },
    draw(c, t) { this[this.opt.how](c, t); },
    oasis(c, t) {
      const at = [0, 0, 0], k = smooth(8, 24, t), b = belief(t, 30, 64), me = [-4.4, 0, 2.6];
      pool(c, at, 2.35 * k, k, t, b, 1.6 * k); if (c.soft()) for (const [r, a] of [[0.8, 0.5], [0.55, 0.4]]) { const P = i => [Math.cos(i / 40 * TAU) * 2.2 * r * k, 0.05, Math.sin(i / 40 * TAU) * 1.5 * r * k]; for (let i = 0; i < 40; i++) c.tri([0, 0.05, 0], P(i), P(i + 1), [0.42, 0.62, 0.82], a * k, a * k * 0.5, a * k * 0.5); }
      reflect(c, PALMS, at, 2.2 * k, k * 0.9, t, 1.5 * k); lie(c, { boxes: PALMS, pos: at, t0: 8, b, H: 3.6, bh: 0.24, r: 0.02, noline: true, amp: 0.13 }, t);
      heat(c, [4, 0, -3], 3, 1.2, 0.8, t, DAWN, 4); heat(c, [-5, 0, -4], 3, 1.2, 0.8, t + 40, DAWN, 4);
      you(c, me, -0.55, act(t, [[0, STAND], [8, SWEEP], [16, { ...SWEEP, spreadR: 0.8 }], [34, STAND], [70, { ...STAND, raiseR: 0.6, raiseL: 0.6, spreadR: -0.4, spreadL: -0.4 }]]), t, 2);
      [[7.4, 2.2, 1.75, 1.05, 0], [8, -1.2, 2.45, -0.1, 1], [-7.6, -2.6, -2.0, -0.95, 2]].forEach(([x0, z0, x1, z1], i) => { const te = 62 + i * 5, p = walkTo([x0, 0, z0], [x1, 0, z1], 6, te, t), dr = smooth(te, te + 10, t), y = yawTo(p, at), chase = t < 34 ? turnTo(y, yawTo(p, me), 1 - smooth(26, 34, t)) : y; foe(c, p, chase, t, { walk: t < te, seed: i * 2, pose: { ...mixPose({ raiseR: 1.4, raiseL: 1.35 }, { raiseR: 1.1, raiseL: 1.0, spreadR: 0.2, spreadL: 0.2, lean: 1.0 + 0.06 * Math.sin(t * 0.3 + i), headPitch: 0.35, legR: 0.4, legL: -0.4 }, dr) } }); if (c.soft() && dr > 0.9) c.ringUp(add(lerp(p, at, 0.32), [0, 0.07, 0]), 0.1 + 0.05 * ((t + i * 5) % 12), 0.04, [1, 1, 1], 0.6 * (1 - ((t + i * 5) % 12) / 12)); });
    },
    dog(c, t) {
      const L = [0.55, 0, 2.15], me = [-2.3, 0, 3.2], up = bump(t, 46, 54, 92, 102), bark = x => fade(t - x, 7, 1, 5), B = [58, 65, 74, 81], bk = Math.max(...B.map(x => (t >= x ? bark(x) : 0))), y = turnTo(0.5, -0.75, up);
      wolfLie(c, { pos: add(L, [0, 0, 0]), yaw: y, s: 1.3, pose: { curl: 1 - up, jaw: 0.05 + 0.95 * bk, head: 0.1 * up + 0.3 * bk + 0.03 * Math.sin(t * 0.08), crouch: 0 }, t0: 14, from: me, b: belief(t, 30, 66), noline: t < 30 }, t);
      if (!c.solid()) for (const x of B) { const e = t - x; if (e >= 0 && e < 14) for (let i = 0; i < 9; i++) { const j = i % 3, m = (i - j) / 3, f = fwd(y), s = [-f[2], 0, f[0]], d = 0.95 + 0.26 * j + 0.13 * e, w = 0.1 + 0.07 * j + 0.03 * e, p = add(L, add(mul(f, d), [0, 1.0 + (m - 1) * (0.1 + 0.035 * e + 0.05 * j), 0])); c.ribbonW([add(p, mul(s, -w)), p, add(p, mul(s, w))], [0.01, 0.05, 0.01], mixc(SAND, ROSE, 0.5), [0, (c.soft() ? 0.8 : 0.6) * (1 - e / 14), 0]); } }
      const out = smooth(30, 56, t); you(c, lerp(me, [-5.2, 0, 4.4], out), turnTo(-0.75, 2.5, smooth(26, 34, t)), mixPose(act(t, [[0, STAND], [10, SHOW], [22, STAND]]), walking(t * 0.24), bump(t, 27, 33, 50, 57)), t, 2);
      [[4.6, -3.0, 0], [-3.6, -3.4, 1], [1.4, -4.6, 2]].forEach(([x, z, s], i) => { const p0 = lerp([x * 1.25, 0, z * 1.3], [x * 0.8, 0, z * 0.72], smooth(0, 54, t)), p = lerp(p0, [x * 1.5, 0, z * 1.55], smooth(74 + i * 2, 118, t)), q = yawTo([x, 0, z], L); foe(c, p, turnTo(q, q + Math.PI, smooth(72 + i * 2, 80 + i * 2, t)), t, { seed: s, kind: i === 2 ? 'skeleton' : 'zombie', walk: t < 52 || t > 76, cower: 0.8 * bump(t, 58 + i, 62 + i, 70, 78) }); });
    },
    picture(c, t) {
      const inn = smooth(20, 32, t) * (1 - smooth(92, 102, t)), from = t < 60 ? [0.9, 0, -0.9] : [1.5, 0, -0.9], P = [1.5, 0.78, -1.86], x = -5 + 0.33 * t, at = t < 18 ? [Math.min(0.9, x), 0, -0.3 - 0.6 * smooth(10, 18, t)] : from, s = mixN(1, 0.62, inn);
      if (inn <= 0.01) you(c, at, t < 18 ? mixN(0, -1.57, smooth(14, 18, t)) : t < 60 ? -1.57 : 1.2, t < 17 ? running(t * 0.6) : t < 40 ? act(t, [[17, STAND], [22, { ...SHOW, raiseR: 1.5 }]]) : act(t, [[102, { ...SHOW, raiseR: 1.2 }], [112, STAND]]), t, 2);
      else { const q = lerp(from, P, inn), y = -1.57 + (t > 60 ? 2.77 : 3.1) * inn, flat0 = body('hero', q, y, inn > 0.95 ? { ...STAND, raiseR: 0.25, raiseL: 0.2, headPitch: 0.03 * Math.sin(t * 0.1) } : SHOW).map(b => { const p = add(q, mul(sub(b[0], q), s)), z = mixN(p[2], -1.89, smooth(0.5, 1, inn)); return [[p[0], p[1], z], mul(b[1], s), b[2], b[3]]; }); const sq = boxes => boxes.map(b => { const M = b[2], f = mixN(1, 0.06, smooth(0.5, 1, inn)); return [b[0], b[1], [[M[0][0], M[0][1], M[0][2]], [M[1][0], M[1][1], M[1][2]], [M[2][0] * f, M[2][1] * f, M[2][2] * f]], b[3]]; }); const S0 = Array.isArray(flat0[0][2][0]) ? sq(flat0) : flat0; cut(c, S0, { bh: 0.1, y0: q[1], at: i => ({ o: [0.1 * waver(i, t * 1.5) * (inn < 0.98 ? 1 : 0.12), 0, 0], a: 0.02, tint: inn < 0.98 ? [SAND, 0.12] : null, cap: inn < 0.98 ? [SAND, 0.4] : null }) }); }
      if (c.glow()) { const a = bump(t, 18, 26, 34, 44) + bump(t, 90, 95, 99, 106); for (let i = 0; i < 6; i++) c.line([-0.2, 0.85 + i * 0.36, -1.85], [2.6, 0.85 + i * 0.36 + 0.05 * waver(i, t), -1.85], 0.06, SAND, 0.5 * a, 0.5 * a); }
      for (const i of [0, 1]) { const te = 44 + i * 6, p = walkTo([-7 - i, 0, 0.2 + i * 0.5], [0.3 + i * 1.9, 0, 0.1 + i * 0.4], 4, te, t), go = smooth(66, 90, t); const q = add(p, [5.4 * go, 0, 0.4 * go]), look = t < te ? 0 : t < 66 ? -1.3 * Math.sin((t - te) * 0.16 + i * 2) : 0; foe(c, q, look, t, { walk: t < te || t > 66 && t < 90, seed: i, pose: { raiseR: mixN(1.45, 0.4, smooth(te, te + 5, t)), raiseL: mixN(1.4, 0.35, smooth(te, te + 5, t)) } }); }
    },
  });

  // ---------------------------------------------------------------- what gives a lie away, and what other powers make of one
  const TELL = {
    beam: { cam: { target: [0.6, 1.0, 0], yaw: -Math.PI / 2 + 0.2, pitch: 0.26, dist: 9 }, beats: [[0, 'A friend, Sunborn, with a beam'], [22, 'It goes straight through a wolf: they\'re both only light'], [30, 'And hits what\'s behind'], [62, 'The Sun Shield drinks one in']] },
    seam: { cam: { target: [0.2, 1.1, 0], yaw: -Math.PI / 2 + 0.02, pitch: 0.12, dist: 7.6 }, beats: [[0, 'A wolf, you, and a bull'], [20, 'Look at them through a Worldwalker\'s seam'], [40, 'That one isn\'t in either world'], [62, 'You are'], [82, 'And that one isn\'t']] },
    rain: { cam: { target: [0.2, 1.0, 0], yaw: -Math.PI / 2 + 0.12, pitch: 0.26, dist: 6.6 }, beats: [[0, 'Rain'], [24, 'It runs off you'], [46, 'It goes straight through the others'], [80, 'Mirages stay home on wet days']] },
  };
  scene({
    id: 'tells', name: 'What gives it away', kind: 'Light, seams and rain', length: 116, night: false, cam: TELL.beam.cam, camFor: o => TELL[o.how].cam,
    options: [{ key: 'how', label: 'By', values: [['beam', 'A sunbeam'], ['seam', 'A seam'], ['rain', 'Rain']] }],
    about: 'A lie is only light, and some things know it. A Sunborn\'s beam goes straight through one, and their Sun Shield can drink it in. Seen through a Worldwalker\'s seam, it isn\'t there. Rain falls through it. And at any time of day there\'s the oldest tell of all: look at the ground.',
    beatsFor: o => TELL[o.how].beats, beats: [[0, '']],
    build: ['The Sunborn and Worldwalking answers were promised on their own pages, and hold exactly', 'Rain and snow: the server treats a lie in the open as one belief step lower, and every client draws the drops passing through', 'Real wolves, cats and Sound Sight aren\'t fooled at all'],
    draw(c, t) { this[this.opt.how](c, t); },
    beam(c, t) {
      const G = [1, 0.78, 0.34], S = [-3.4, 0, 0.6], L = [0.2, 0, 0.3], E = [3.0, 0, 0.05], on = bump(t, 20, 24, 46, 52), L2 = [-1.3, 0, -1.5], me = [-4.9, 0, 1.6], y = yawTo(S, E), sip = smooth(62, 80, t);
      const pz = act(t, [[0, STAND], [14, { ...STAND, raiseR: 1.0 }], [20, { ...STAND, raiseR: 1.55, spreadR: -0.1 }], [48, { ...STAND, raiseR: 1.55, spreadR: -0.1 }], [58, { ...STAND, raiseL: 1.5, spreadL: 0.3 }], [84, { ...STAND, raiseL: 1.5, spreadL: 0.3 }], [96, STAND]]);
      wolfLie(c, { pos: L, yaw: 0, pose: { crouch: 0.4, jaw: 0.3, head: 0.04 * Math.sin(t * 0.12) }, t0: -40, b: 0.6 }, t);
      if (t < 82) wolfLie(c, { boxes: bullOf(L2, 0.15, { seed: 0, low: 0.3 + 0.1 * Math.sin(t * 0.1), s: 1.1 }), pos: L2, yaw: 0.15, H: 1.9, bh: 0.15, r: 1.25 * (1 - 0.8 * sip), rz: 0.8 * (1 - 0.8 * sip), line: 0.5, t0: -40, b: 0.4, ...(t >= 62 ? { back: 62, from: add(S, [0.5, 0.4, -0.3]) } : {}) }, t);
      you(c, me, -0.5, act(t, [[0, STAND], [30, STAND], [60, { ...STAND, raiseR: 0.5, raiseL: 0.5, spreadR: 0.6, spreadL: 0.6 }]]), t, 1); pal(c, S, y + (-0.75 * bump(t, 54, 62, 84, 94)), pz);
      const h = K.hand(S, y, { ...STAND, raiseR: 1.55, spreadR: -0.1 }, 1), T = add(E, [-0.2, 1.3, 0]); if (on > 0 && !c.solid()) { c.line(h, T, c.soft() ? 0.16 : 0.3, G, (c.soft() ? 0.7 : 0.6) * on, (c.soft() ? 0.7 : 0.6) * on); c.line(h, T, 0.1, [1, 0.97, 0.88], 0.9 * on, 0.9 * on); if (c.glow()) { flash(c, h, 0.6, G, 0.8 * on); flash(c, T, 0.8, G, 0.8 * on); const m = lerp(h, T, (L[0] - h[0]) / (T[0] - h[0])); for (let i = 0; i < 3; i++) c.ring(m, [1, 0, 0], 0.18 + 0.13 * ((t * 0.12 + i / 3) % 1) * 3, 0.04, 0, TAU, DAWN, 0.5 * on * (1 - (t * 0.12 + i / 3) % 1)); } }
      foe(c, E, Math.PI, t, { hits: [[30, 0.1, false], [46, 2.2, true]], dir: [1, 0, -0.1], pose: { hurt: 0 } }); if (t > 24 && t < 48 && c.solid() && t % 4 < 2) K.chips(c, T, [-1, 0.4, 0], t - 3, t, DIRT, 3, t | 0);
      if (!c.solid() && t > 56 && t < 98) { const k = bump(t, 56, 62, 86, 97), a = y - 0.75, p = add(S, [0.72 * Math.cos(a), 1.2, 0.72 * Math.sin(a)]), n = fwd(a); c.disc(p, n, 0.62, G, 0.5 * k, 0.16 * k); c.ring(p, n, 0.6, 0.08, 0, TAU, G, 0.9 * k); if (c.glow()) flash(c, p, 0.8 + 0.5 * bump(t, 72, 78, 82, 92), G, 0.5 * k); }
    },
    seam(c, t) {
      const P = [[-2.0, 0, 0], [0.25, 0, 0], [2.4, 0, 0]], w = 0.86, x = mixN(-5.0, 5.0, smooth(14, 104, t)), pose = i => ({ ...STAND, raiseR: 0.15 + 0.1 * Math.sin(t * 0.08 + i), headPitch: 0.03 * Math.sin(t * 0.07 + i) });
      real(c, treeOf(-4.6, -6, 3.6)); real(c, treeOf(5.6, -7, 4)); you(c, P[1], 1.55, pose(1), t, 0);
      // what's behind the seam isn't drawn at all: each box is cut off at the seam's edges
      const Z = 1.5, eye = c.camera(), at = z => { const f = (eye[2] - z) / (eye[2] - Z); return [eye[0] + (x - w - eye[0]) * f, eye[0] + (x + w - eye[0]) * f]; }, out = bx => bx.flatMap(q => { const [a, b] = at(q[0][2]), r = Math.max(...[0, 1, 2].map(i => Math.abs(q[2][i] || 0))) ? Math.abs(q[2][0]) * q[1][0] + Math.abs(q[2][1]) * q[1][1] + Math.abs(q[2][2]) * q[1][2] : q[1][0]; const lo = q[0][0] - r, hi = q[0][0] + r; if (hi <= a || lo >= b) return [q]; if (lo >= a && hi <= b) return []; const n = 8, o = []; for (let i = 0; i < n; i++) { const s = (i + 0.5) / n * 2 - 1, m = add(q[0], mv(q[2], [s * q[1][0], 0, 0])); if (m[0] < a || m[0] > b) o.push([m, [q[1][0] / n, q[1][1], q[1][2]], q[2], q[3]]); } return o; });
      const W0 = wolfOf(P[0], 0.25, { s: 1.4, crouch: 0.3 + 0.1 * Math.sin(t * 0.09), jaw: 0.2 }), W2 = bullOf(P[2], 2.95, { seed: 1, s: 1.05, low: 0.25 + 0.15 * Math.sin(t * 0.07) }); real(c, out(W0)); real(c, out(W2));
      const H = 2.7; if (!c.solid()) { const n = 14, W = u => w * Math.sin(Math.PI * clamp(u * 0.94 + 0.03, 0, 1)) ** 0.4; for (let i = 0; i < n; i++) { const a = i / n, b = (i + 1) / n, y0 = 0.05 + a * H, y1 = 0.05 + b * H, wa = W(a), wb = W(b); if (c.soft()) vq(c, [[x - wa, y0, Z], [x - wb, y1, Z], [x + wb, y1, Z], [x + wa, y0, Z]], [0, 1, 1, 0].map(k => mixc([1, 0.86, 0.6], [0.98, 0.62, 0.45], k ? b : a)), [0.3, 0.3, 0.3, 0.3]); for (const s of [-1, 1]) c.line([x + s * wa, y0, Z], [x + s * wb, y1, Z], 0.07, [0.84, 0.88, 0.95], c.soft() ? 0.9 : 0.5, c.soft() ? 0.9 : 0.5); } }
    },
    rain(c, t) {
      const P = [[-1.7, 0, -0.3], [0.2, 0, 0.6], [2.1, 0, -0.4]];
      you(c, P[1], 1.2, STAND, t, 2); wolfLie(c, { pos: P[0], yaw: 0.5, pose: { crouch: 0.2, head: 0.05 * Math.sin(t * 0.1) }, t0: -40, b: 0.33 }, t); wolfLie(c, { boxes: bullOf(P[2], 2.7, { seed: 0, low: 0.3 + 0.1 * Math.sin(t * 0.08), s: 1.05 }), pos: P[2], yaw: 2.7, H: 1.85, bh: 0.145, r: 1.2, rz: 0.8, line: 0.5, t0: -40, b: 0.45 }, t);
      if (!c.solid()) for (let i = 0; i < 420; i++) { const x = -7 + 14 * hash(61, i), z = -5 + 9 * hash(62, i), v = 0.62, off = hash(63, i) * 9, y = 7 - ((t * v + off) % 7.2), roof = Math.hypot(x - P[1][0], z - P[1][2]) < 0.42 ? 1.9 : 0; if (y > roof) c.line([x, y, z], [x, Math.max(roof, y - 0.42), z], 0.018, c.soft() ? [0.74, 0.82, 0.95] : [0.5, 0.6, 0.8], c.soft() ? 0.55 : 0.12, 0); const since = (t * v + off) % 7.2 - (7 - roof); if (since > 0 && since < 0.9 && !c.soft()) c.ringUp([x, roof + 0.03, z], 0.04 + 0.14 * since, 0.02, [0.7, 0.8, 0.95], 0.5 * (1 - since / 0.9)); }
      if (!c.solid()) for (let i = 0; i < 26; i++) { const e = (t * 0.9 + i * 3.7) % 12, a = hash(71, i) * TAU, r = 0.26 + 0.05 * e; if (e < 8) c.glowAt([P[1][0] + Math.cos(a) * r, 1.95 + 0.06 * e - 0.016 * e * e - (e > 4 ? 0.02 * (e - 4) ** 2 : 0), P[1][2] + Math.sin(a) * r], 0.045, c.soft() ? [0.85, 0.92, 1] : [0.4, 0.5, 0.7], 0.8 * (1 - e / 8)); }
    },
  });
  scenes.unshift(scenes.splice(scenes.findIndex(s => s.id === 'rule'), 1)[0]);  // the rule comes first
  window.SKETCHES = { power: 'Mirage', scenes, fit: 1.55 };
}
