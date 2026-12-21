// Aurora's effect sketches (docs/aurora.md). Everything Aurora draws follows four rules, so it reads as one power:
//  1. No thin lines, ever. Everything Aurora draws is aurora: sheets of curtain with a bright green hem, rays that
//     flicker, violet fading above, and waves of light running through them, as in the real sky. Storms turn it red.
//  2. Iron rides the aurora: a band of it reaches out first (the plan), then carries the iron home (the build).
//  3. Areas are telegraphed by compass needles: a ring of needles swings to point at the spot, and the hit lands
//     when the last one points in.
//  4. A shot that meets the field slides over the aurora instead of stopping, and the curtain ripples out from where
//     it struck (Telekinesis catches; Aurora bends).
'use strict';
{
  const { add, sub, mul, norm, cross, lerp, dist, len, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb } = K;

  // ---------------------------------------------------------------- palette (one per power)
  const GREEN = [0.3, 1, 0.6], TEAL = [0.18, 0.85, 0.86], VIOLET = [0.6, 0.36, 1], RED = [1, 0.2, 0.26];
  const SEAM = [0.72, 1, 1], STEEL = [0.55, 0.6, 0.66], HOT = [1, 0.96, 0.86];
  const NEEDLE_RED = [0.86, 0.16, 0.14], NEEDLE_WHITE = [0.88, 0.9, 0.92], STONE = rgb(0x7d7d7d), DIRT = rgb(0x6b4c33);

  /** The aurora's colour at a height fraction h (0 at the hem, 1 at the top), reddened by a storm (0 to 1). */
  const auroraColour = (h, red = 0) => {
    const base = h < 0.35 ? mixc(GREEN, TEAL, h / 0.35) : mixc(TEAL, VIOLET, (h - 0.35) / 0.65);
    return red > 0 ? mixc(base, RED, clamp(red * (0.35 + 0.9 * h), 0, 1)) : base;
  };
  const wrap = a => { while (a > Math.PI) a -= TAU; while (a < -Math.PI) a += TAU; return a; };
  const lerpAng = (a, b, k) => a + wrap(b - a) * k;
  const flat = (r, a, y = 0, at = [0, 0, 0]) => [at[0] + Math.cos(a) * r, at[1] + y, at[2] + Math.sin(a) * r];

  // ---------------------------------------------------------------- Aurora's own shapes
  // How bright a curtain is up its height: a sharp bright hem, fading to nothing at the top, as real aurora does.
  const prof = h => h < 0.07 ? 0.75 + 0.25 * (h / 0.07) : Math.pow((1 - h) / 0.93, 1.4);
  /**
   * NEW primitive (Canvas has no per-row colour yet): an aurora sheet. cols[j] is one column of points from the hem
   * (index 0, the bright lower edge) to the top, so the sheet can follow any curve: a dome, a loop, a band along a
   * path. Colour by height (green hem, teal, violet top; red in a storm), rays that flicker column by column, waves of
   * light running up it (lift; negative runs down) or along it (flow), and boost(p, h) to light it where something
   * strikes or slides. Glow pass only.
   *   reveal: how much of it has reached out along its columns (0 to 1); rise: how high it has climbed (0 to 1);
   *   open: soften its two ends over this many columns; fadeTail: fade it toward its last column.
   */
  function sheet(c, cols, t, o = {}) {
    if (!c.glow() || cols.length < 2) return;
    const n = cols.length, rows = cols[0].length - 1, alpha = o.alpha == null ? 1 : o.alpha, red = o.red || 0, seed = o.seed || 0;
    const lo = o.rayMin == null ? 0.3 : o.rayMin, rise = o.rise == null ? 1 : o.rise;
    if (alpha <= 0.005 || rise <= 0) return;
    const ray = new Array(n);
    for (let j = 0; j < n; j++) {
      const s = j * (o.rayScale || 1) + seed * 13.1;
      let k = Math.sin(s * 0.93 + t * 0.06) * Math.sin(s * 0.41 - t * 0.033 + seed) * 0.5 + 0.5;
      if (o.sharp) k = Math.pow(k, o.sharp) * (0.65 + 0.35 * Math.sin(s * 2.7 + t * 0.11 + seed));
      let r = lo + (1 - lo) * k;
      if (o.reveal != null) r *= clamp((o.reveal * (n + 6) - j) / 6, 0, 1);
      if (o.open) r *= clamp(Math.min(j, n - 1 - j) / o.open, 0, 1);
      if (o.fadeTail) r *= 1 - j / (n - 1);
      if (o.flow) r *= 0.4 + 0.6 * Math.max(0, Math.cos((j / (n - 1) * (o.bands || 3) - t * o.flow) * TAU)) ** 2;
      ray[j] = r;
    }
    const B = [], G = [];
    for (let j = 0; j < n; j++) {
      const bj = [], gj = [];
      for (let i = 0; i <= rows; i++) {
        const h = i / rows;
        let b = prof(h) * ray[j] * clamp((rise * 1.2 - h) * 5, 0, 1);
        if (o.topFade) b *= 1 - smooth(o.topFade, 1, h);
        if (o.lift) b *= 0.55 + 0.45 * Math.cos((h * (o.liftBands || 2) - t * o.lift) * TAU);
        const g = o.boost ? o.boost(cols[j][i], h) : 0;
        bj.push(alpha * (b + g * (0.35 + 0.65 * prof(h)) * clamp((rise * 1.2 - h) * 5, 0, 1))); gj.push(g);
      }
      B.push(bj); G.push(gj);
    }
    for (let i = 0; i < rows; i++) {
      const base = auroraColour(Math.min(1, (i + 0.5) / rows * (o.hue || 1)), red);
      for (let j = 0; j + 1 < n; j++) {
        const a00 = B[j][i], a01 = B[j + 1][i], a10 = B[j][i + 1], a11 = B[j + 1][i + 1];
        if (a00 + a01 + a10 + a11 < 0.01) continue;
        const g = (G[j][i] + G[j + 1][i] + G[j][i + 1] + G[j + 1][i + 1]) / 4;
        c.quad(cols[j][i], cols[j + 1][i], cols[j + 1][i + 1], cols[j][i + 1], g > 0.01 ? mixc(base, SEAM, Math.min(1, g)) : base, a00, a01, a11, a10);
      }
    }
  }
  /** An aurora curtain between a hem line (its bright lower edge) and a top line: a sheet with straight columns. */
  function curtain(c, hem, top, t, o = {}) {
    if (!c.glow() || hem.length < 2) return;
    const rows = o.rows || 7, cols = hem.map((p, j) => { const col = []; for (let i = 0; i <= rows; i++) col.push(lerp(p, top[j], i / rows)); return col; });
    sheet(c, cols, t, o);
  }
  /** A streamer: a narrow band of aurora along a path, its bright hem on the path and its rays leaning toward up. */
  function streamer(c, path, up, height, t, o = {}) {
    const n = path.length - 1;
    const top = path.map((p, j) => add(p, mul(typeof up === 'function' ? up(j / n, p) : up, typeof height === 'function' ? height(j / n) : height)));
    curtain(c, path, top, t, { rows: 4, open: 2, ...o });
  }
  /**
   * An auroral oval: a ring of curtain round a pole (the crown, a storm's eye). It also makes pillars (a tall narrow
   * one), waves (a low one that grows outward) and gauges (arc below 1).
   */
  function oval(c, at, radius, height, t, o = {}) {
    const n = o.n || 40, arc = o.arc == null ? 1 : o.arc, hem = [], top = [];
    if (arc <= 0.002 || radius <= 0.01) return;
    for (let i = 0; i <= n; i++) {
      const a = (o.start || 0) + i / n * TAU * arc + (o.spin || 0) * t, wob = 1 + (o.wobble == null ? 0.08 : o.wobble) * Math.sin(a * 3 + t * 0.07);
      const p = flat(radius * wob, a, 0, at);
      hem.push(p);
      top.push(add(p, add(mul(o.up || UP, height * (0.8 + 0.35 * Math.sin(a * 5 - t * 0.09))), mul(sub(p, at), o.flare == null ? 0.15 : o.flare))));
    }
    curtain(c, hem, top, t, { ...o, open: arc < 1 ? 2 : o.open });
  }
  /** A spindle of light along d: fine at both ends, widest in the middle, a bright core in a soft sheath. */
  function spindle(c, at, d, h, w, core, sheath, a) {
    if (!c.glow() || a <= 0) return;
    const pts = [], wc = [], ac = [], ws = [], as = [];
    for (let i = 0; i <= 8; i++) {
      const s = i / 8, k = Math.sin(Math.PI * s);
      pts.push(add(at, mul(d, (s * 2 - 1) * h)));
      wc.push(w * (0.2 + 0.8 * k)); ac.push(a * Math.pow(k, 0.7));
      ws.push(w * 3.4 * k + 0.002); as.push(a * 0.32 * k);
    }
    c.ribbonW(pts, ws, sheath, as);
    c.ribbonW(pts, wc, core, ac);
  }
  /**
   * One Lode: iron so charged that it shows as a spindle of light standing along the field, with no crystal faces.
   * seam is how lit it is; when Demagnetised (dull) the light goes out and a plain grey iron pin is left.
   */
  function lode(c, at, dir, o = {}) {
    const h = (o.size || 0.34) / 2, d = norm(dir), seam = o.seam == null ? 1 : o.seam;
    if (c.solid() && seam < 1) c.boxM(at, [h * 0.75, 0.011, 0.011], K.along(d), o.dull ? [0.38, 0.39, 0.41] : STEEL, 1);
    const core = o.red ? mixc(SEAM, RED, o.red) : SEAM, sheath = o.red ? mixc(TEAL, RED, o.red) : TEAL;
    spindle(c, at, d, h, 0.034, core, sheath, seam);
    if (c.glow() && seam > 0) c.glowAt(at, 0.12, sheath, 0.22 * seam);
  }
  /** A compass needle lying on the ground at angle (radians, 0 = +x), red end forward. */
  function needle(c, at, angle, size, o = {}) {
    const d = [Math.cos(angle), 0, Math.sin(angle)], s = [-d[2], 0, d[0]];
    const p = [at[0], at[1] + 0.03, at[2]];
    if (c.solid()) {
      const red = c.lit(0, 1, 0, o.grey ? [0.4, 0.4, 0.42] : NEEDLE_RED), white = c.lit(0, 1, 0, o.grey ? [0.5, 0.5, 0.52] : NEEDLE_WHITE);
      const tipN = add(p, mul(d, size)), tipS = sub(p, mul(d, size)), l = add(p, mul(s, size * 0.2)), r = sub(p, mul(s, size * 0.2));
      c.tri(l, tipN, r, red, 1, 1, 1); c.tri(r, tipS, l, white, 1, 1, 1);
      c.box([p[0], p[1] + 0.02, p[2]], size * 0.08, 0.03, size * 0.08, 0, 0, 0, [0.3, 0.3, 0.32], 1);
    }
    if (c.glow() && !o.grey) c.glowAt(add(p, mul(d, size * 0.85)), size * 0.35, [1, 0.3, 0.25], 0.35 * (o.lit == null ? 1 : o.lit));
  }
  /**
   * The body's field: a magnet's loops from the crown to the feet. s runs 0 (crown) to 1 (feet) along the outside.
   * at is the figure's feet; R is how far out the loop swings at the waist.
   */
  const bodyLoop = (at, az, s, R = 0.95, crown = 2.05) => {
    const a = s * Math.PI, rho = 0.12 + R * Math.pow(Math.sin(a), 1.6);
    return [at[0] + Math.cos(az) * rho, at[1] + crown / 2 + (crown / 2) * Math.cos(a), at[2] + Math.sin(az) * rho];
  };
  /**
   * Lodes on the body. flow 0: an upright ring at the waist, standing along the field like iron filings.
   * flow 1: a fountain pouring out of the crown, round the field lines and into the feet.
   */
  function bodyLodes(c, at, t, n, o = {}) {
    const R = o.R || 0.7, flow = o.flow || 0, red = o.red || 0;
    for (let i = 0; i < n; i++) {
      if (o.skip && o.skip(i)) continue;
      const az = i / n * TAU + t * 0.02 * (1 + flow * 1.5);
      const rest = [at[0] + Math.cos(az) * R, at[1] + 1.02 + 0.05 * Math.sin(t * 0.08 + i * 1.7), at[2] + Math.sin(az) * R];
      let p = rest, dir = [0.08 * Math.cos(az), 1, 0.08 * Math.sin(az)], seam = 1;
      if (flow > 0) {
        const s = ((i * 0.618 + t * 0.011 * (o.speed || 1)) % 1 + 1) % 1;
        const vis = s < 0.82 ? 1 : 0, sl = s / 0.82;
        const q = bodyLoop(at, az, sl, R + 0.25), q2 = bodyLoop(at, az, Math.min(1, sl + 0.02), R + 0.25);
        p = lerp(rest, q, flow); dir = lerp(dir, sub(q2, q), flow);
        seam = vis ? 1 : 1 - flow;
        if (!vis && flow > 0.5) continue;
      }
      lode(c, p, dir, { seam, red, twist: i });
    }
  }
  /** The forearm ribbons (Level 10): a spiral band of aurora curtain round each forearm, turning. */
  function armRibbons(c, pos, yaw, pose, t, a = 1) {
    if (!c.glow()) return;
    for (const side of [1, -1]) {
      const sh = K.bodyPoint(pos, yaw, [0, 22 * K.PX, side * 6 * K.PX], pose.lean || 0), hd = K.hand(pos, yaw, pose, side);
      const ax = sub(hd, sh), b = basis(ax), pts = [];
      for (let i = 0; i <= 30; i++) {
        const k = i / 30, ang = k * 1.6 * TAU + t * 0.12 * side;
        pts.push(on(lerp(sh, hd, 0.3 + 0.75 * k), b, ang, 0.16));
      }
      streamer(c, pts, mul(norm(ax), -1), 0.22, t, { alpha: a, seed: side + 2, rayMin: 0.4, lift: 0.05 });
      c.glowAt(hd, 0.25, GREEN, 0.35 * a);
    }
  }
  /** The cape (Level 30): a curtain hung from the shoulders, its bright hem trailing behind the legs. */
  function cape(c, pos, yaw, t, o = {}) {
    const hem = [], top = [], n = 22, lean = o.lean || 0, sweep = o.sweep || 0;
    for (let i = 0; i <= n; i++) {
      const u = i / n - 0.5, wave = Math.sin(u * 7 + t * 0.12) * 0.12 + Math.sin(t * 0.05 + u * 3) * 0.08;
      top.push(K.bodyPoint(pos, yaw, [-0.17, 1.38, u * 0.7], lean));
      hem.push(K.bodyPoint(pos, yaw, [-0.75 - sweep + wave, 0.12 + Math.abs(u) * 0.25, u * 1.5], lean * 0.5));
    }
    curtain(c, hem, top, t, { alpha: o.alpha == null ? 0.95 : o.alpha, rows: 6, red: o.red, seed: 3 });
  }
  /**
   * The dome's tiers as fractions of its radius L: [hem radius, hem height, curtain height]. Each tier is a ring of
   * curtain with its own bright hem, leaning in, so the tiers stack into a dome of waves. Shared by Deflection Field and
   * Magnetosphere (one shape, two sizes), and by the server's hit test (AuroraGeometry.dome).
   */
  const TIERS = [[1, 0, 0.56], [0.86, 0.38, 0.44], [0.63, 0.66, 0.32], [0.34, 0.86, 0.2]];
  /**
   * A dome of aurora: stacked waves of curtain, each tier's folds travelling round the opposite way to the one below,
   * waves of light climbing them. The tiers rise one after another (rise). shape(az) squashes it toward a threat,
   * stretch(az) pulls its lower tiers into a tail, boost(p) lights ripples where shots strike and slide.
   */
  function corona(c, at, L, t, o = {}) {
    const N = o.n || 96, rise = o.rise == null ? 1 : o.rise;
    TIERS.forEach(([rf, yf, hf], k) => {
      const tierRise = clamp(rise * TIERS.length - k, 0, 1);
      if (tierRise <= 0) return;
      const hem = [], top = [], dir = k % 2 ? -1 : 1;
      for (let j = 0; j <= N; j++) {
        const az = j / N * TAU;
        const fold = 1 + 0.085 * Math.sin(az * 5 + dir * t * 0.05 + k * 1.7) + 0.04 * Math.sin(az * 11 - dir * t * 0.08 + k);
        const sh = (o.shape ? o.shape(az) : 1) * (o.stretch ? 1 + (o.stretch(az) - 1) * (1 - k / 3) : 1);
        const r = L * rf * fold * sh, rTop = L * rf * 0.76 * fold * sh, y0 = L * yf * (o.shape ? Math.min(1, 0.6 + 0.4 * o.shape(az)) : 1) + L * (o.hemWave || 0) * Math.sin(az * 7 + dir * t * 0.04 + k * 2.1);
        hem.push([at[0] + Math.cos(az) * r, at[1] + y0, at[2] + Math.sin(az) * r]);
        top.push([at[0] + Math.cos(az) * rTop, at[1] + y0 + L * hf, at[2] + Math.sin(az) * rTop]);
      }
      curtain(c, hem, top, t, { rows: 8, alpha: (o.alpha == null ? 1 : o.alpha) * (0.85 - k * 0.1), seed: k * 2.3, rise: tierRise, lift: o.lift == null ? 0.03 : o.lift, boost: o.boost, red: o.red, rayMin: o.rayMin == null ? 0.05 : o.rayMin, sharp: o.sharp || 2, rayScale: o.rayScale || 1.1, hue: 1.25 });
    });
  }
  /** A hoop of aurora across a path (Rail Line, Mass Driver): a short ring of curtain, its hem facing the way things go. */
  function hoop(c, at, axis, r, lit, t, o = {}) {
    if (!c.glow() || r <= 0.01) return;
    const b = basis(axis), ax = norm(axis), len = o.len || 0.55, hem = [], top = [];
    for (let j = 0; j <= 28; j++) {
      const p = on(at, b, j / 28 * TAU + t * 0.04, r);
      hem.push(p); top.push(add(add(p, mul(ax, -len)), mul(sub(p, at), 0.3)));
    }
    curtain(c, hem, top, t, { rows: 4, alpha: (o.alpha == null ? 1 : o.alpha) * (0.3 + 0.7 * lit), seed: o.seed || 0, rayMin: 0.45, boost: lit > 0.6 ? () => (lit - 0.6) * 1.6 : null });
    if (o.flash) c.glowAt(at, r * 1.5, SEAM, 0.5 * o.flash);
  }
  /** A ripple of light through a sheet: rings that spread from where things struck, and a glow where things slide. */
  const ripples = (t, hits, sliders, o = {}) => (p) => {
    let g = 0;
    const speed = o.speed || 0.18, width = o.width || 0.5, life = o.life || 40, slide = o.slide || 0.7;
    for (const [hp, ht] of hits) {
      const dt = t - ht;
      if (dt < 0 || dt > life) continue;
      const d = dist(p, hp);
      g += 1.2 * Math.exp(-(((d - dt * speed) / width) ** 2)) * (1 - dt / life) + 1.6 * Math.exp(-((d / width) ** 2)) * Math.max(0, 1 - dt / 7);
    }
    for (const s of sliders) g += Math.exp(-((dist(p, s) / slide) ** 2));
    return g;
  };
  /** A struck-iron answer in Aurora's colours. */
  const hit = (c, at, n, t0, t, size = 1, seed = 3) => K.impact(c, at, n, t0, t, K.IRON, SEAM, size, seed);

  // Poses
  const idle = t => ({ raiseR: 0.08 + 0.03 * Math.sin(t * 0.1), raiseL: 0.08 + 0.03 * Math.sin(t * 0.1 + 1), spreadR: 0.12, spreadL: 0.12 });
  const reach = k => ({ raiseR: 1.5 * k, raiseL: 0.15, spreadR: 0.05, spreadL: 0.15 });

  // ---------------------------------------------------------------- the scenes
  const scenes = [];

  // 1. Lodes and the growing body ------------------------------------------------------------------------------
  scenes.push({
    id: 'body', name: 'Lodes and the growing body', kind: 'The resource on the body', length: 200,
    cam: { target: [0, 1.1, 0], yaw: Math.PI - 0.55, pitch: 0.16, dist: 5.2 },
    options: [{ key: 'level', label: 'Level', start: 3, values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']] }],
    about: 'Lodes stand upright in a ring at the waist, along the body\'s field like iron filings round a magnet. When Aurora casts, three petals of aurora wrap her from her feet to her crown and the Lodes pour round them, out of the crown and back in at the feet. The look grows: forearm ribbons of aurora at 10, a crown that is a real auroral oval round the head (the pole) at 20, a curtain cape at 30.',
    beats: [[0, 'At rest: Lodes stand along the field in a slow ring at the waist'], [96, 'Casting: petals of aurora wrap her and the Lodes pour from the crown to the feet'], [148, 'They settle back into the ring, one by one']],
    build: ['Lodes: a spindle of light (two Canvas.ribbon calls, a fine core in a soft sheath, tapered at both ends), no solid faces; a plain grey pin only when Demagnetised', 'Every aurora piece is the NEW sheet primitive: columns of points from a bright hem to a fading top, coloured green to violet, rays that flicker, waves that run through it', 'Body field: one bodyLoop function the server never needs (it is only drawn)', '8, 12, 16 and 20 Lodes at Levels 1, 10, 20 and 30'],
    draw(c, t) {
      const lv = this.opt.level, pos = [0, 0, 0], flow = smooth(92, 104, t) * (1 - smooth(140, 156, t));
      const pose = flow > 0 ? { raiseR: 1.2 * flow + 0.1, raiseL: 0.9 * flow + 0.1, spreadR: 0.3, spreadL: 0.3 } : idle(t);
      K.figure(c, 'hero', pos, 0, pose);
      const n = { 1: 8, 10: 12, 20: 16, 30: 20 }[lv], R = { 1: 0.62, 10: 0.7, 20: 0.8, 30: 1.0 }[lv];
      bodyLodes(c, pos, t, n, { R, flow });
      // Casting: three petals of aurora wrap her body from the feet (their bright hem) to the crown, turning, with
      // waves pouring down them the way the Lodes pour.
      if (flow > 0) for (let k = 0; k < 3; k++) {
        const cols = [];
        for (let j = 0; j <= 12; j++) {
          const az = k / 3 * TAU + t * 0.02 + j / 12 * 1.3, col = [];
          for (let i = 0; i <= 12; i++) col.push(bodyLoop(pos, az, 0.97 - 0.94 * i / 12, R + 0.3));
          cols.push(col);
        }
        sheet(c, cols, t, { alpha: 0.6 * flow, open: 3, lift: -0.05, seed: k, rayMin: 0.35 });
      }
      if (lv >= 10) armRibbons(c, pos, 0, pose, t, 0.8);
      if (lv >= 20) oval(c, [0, 2.06, 0], 0.36, 0.32, t, { n: 30, alpha: 0.9 });
      if (lv >= 30) cape(c, pos, 0, t);
      if (c.glow()) c.glowAt([0, 1.05, 0], 1.6, TEAL, 0.06 + 0.1 * flow);
    },
  });

  // 2. Lodestone Pull -----------------------------------------------------------------------------------------
  scenes.push({
    id: 'pull', name: 'Lodestone Pull', kind: 'Core move, tap', length: 70,
    cam: { target: [3.5, 1.3, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.2, dist: 7.5 },
    about: 'The plan first: four petals of aurora unfurl from the open palm to the armoured foe, their bright hems meeting down the middle, then draw in tight, and the iron\'s seams light. Then the build: the chest plate tears off with a flash, rides the aurora home with a hot tail while the zombie is dragged after it, and splits into two Lodes that snap into the ring.',
    beats: [[0, 'The palm opens; four petals of aurora unfurl toward the foe (the plan)'], [8, 'They draw in tight and brighten; the armour\'s seams light'], [14, 'The plate tears loose: flash, ring and chips on the chest'], [15, 'It rides the aurora home with a hot tail; the zombie is dragged'], [26, 'It splits into two Lodes that snap into the ring'], [40, 'The aurora lets go from the far end inward']],
    build: ['Petals: four streamers (sheet) on one path, each leaning out a quarter turn apart and turning, waves running toward the palm', 'The plate\'s flight and the drag share one arrival function (AuroraGeometry.pullArrives)', 'Tear: K.impact = glow + ring on the struck plane + chips (the Matter Assembly answer)'],
    draw(c, t) {
      const P = [0, 0, 0], tear = 14, home = 26;
      const pulling = smooth(tear, home, t);
      const pose = { ...reach(easeOut(t / 6) * (1 - smooth(48, 60, t))), lean: -0.08 * pulling * (1 - smooth(30, 44, t)) };
      pose.raiseR -= 0.45 * pulling * (1 - smooth(30, 44, t));
      K.figure(c, 'hero', P, 0, pose);
      const palm = add(K.hand(P, 0, pose, 1), [0.08, 0, 0]);
      const zx = 7 - 2.8 * pulling, Z = [zx, 0, 0.1];
      K.figure(c, 'zombie', Z, Math.PI, { raiseR: 1.5, raiseL: 1.45, lean: 0.35 * pulling * (1 - smooth(26, 34, t)), legR: 0.4 * Math.sin(t * 0.6) * pulling, armour: { helmet: true, chest: t < tear }, hurt: fade(t - tear, 8, 0.5, 6) });
      const T = K.bodyPoint(Z, Math.PI, [0.2, 18 * K.PX, 0], 0);
      // four petals of aurora from the palm to the foe, turning, their hems meeting down the middle
      const axis = sub(T, palm), b = basis(axis);
      const spread = t < 8 ? 1 : t < 13 ? 1 - 0.45 * smooth(8, 13, t) : 0.55;
      const retract = smooth(40, 56, t), taut = smooth(8, 13, t) * (1 - pulling);
      for (let k = 0; k < 4; k++) {
        const dir = on([0, 0, 0], b, k * TAU / 4 + t * 0.06, 1), pts = [];
        for (let i = 0; i <= 28; i++) pts.push(lerp(palm, T, i / 28));
        streamer(c, pts, dir, s => 0.15 + 1.25 * spread * Math.sin(Math.PI * s) ** 0.7, t, { rows: 6, reveal: smooth(0, 8, t) * (1 - retract), flow: -0.12, bands: 3, alpha: 1 - smooth(52, 58, t), seed: k, rayMin: 0.4, hue: 1.3, lift: 0.04, boost: taut > 0 ? () => 0.5 * taut : null });
      }
      // the armour glows from within before it goes
      if (c.glow() && t > 6 && t < tear + 1) {
        const k = smooth(6, 12, t), corners = [[2.8, 13.4, -4.7], [2.8, 24.6, -4.7], [2.8, 24.6, 4.7], [2.8, 13.4, 4.7]].map(q => K.bodyPoint(Z, Math.PI, [q[0] * K.PX, q[1] * K.PX, q[2] * K.PX]));
        for (const q of corners) c.glowAt(q, 0.22, SEAM, 0.7 * k);
        c.glowAt(T, 0.7, TEAL, 0.55 * k);
      }
      hit(c, T, [-1, 0, 0], tear, t, 1, 11);
      // the plate flies home
      if (t >= tear && t < home) {
        const k = easeIn(smooth(tear, home, t) ** 0.8), at = add(lerp(T, palm, k), [0, 0.6 * Math.sin(Math.PI * k), 0]);
        if (c.solid()) c.box(at, 0.05, 0.3, 0.28, t * 0.5, 0, t * 0.3, K.IRON, 1);
        // its tail is a streamer of aurora, hot where the plate is
        const tail = [];
        for (let j = 0; j < 12; j++) { const kk = Math.max(0, k - j * 0.03); tail.push(add(lerp(T, palm, kk), [0, 0.6 * Math.sin(Math.PI * kk), 0])); }
        streamer(c, tail, UP, 0.45, t, { fadeTail: true, open: 0, alpha: 0.95, seed: 9, rows: 4, boost: (p) => 0.9 * Math.exp(-((dist(p, at) / 0.5) ** 2)) });
        if (c.glow()) c.glowAt(at, 0.5, SEAM, 0.7);
      }
      // two new Lodes snap into the ring; the ring itself
      const gained = t >= home ? 2 : 0;
      bodyLodes(c, P, t, 8, { R: 0.62 });
      for (let j = 0; j < gained; j++) {
        const k = easeOut(smooth(home + j * 2, home + 6 + j * 2, t)), az = (j ? 0.6 : -0.6) + t * 0.02;
        const slot = [Math.cos(az) * 0.62, 1.02, Math.sin(az) * 0.62];
        const at = add(lerp(palm, slot, k), [0, 0.35 * Math.sin(Math.PI * k), 0]);
        lode(c, at, lerp(sub(slot, palm), UP, k), { twist: j });
        if (c.glow()) { const f = fade(t - home - 6 - j * 2, 10, 0.5, 8); c.glowAt(slot, 0.4, SEAM, f); c.glowAt(slot, 0.9, GREEN, 0.3 * f); }
      }
      if (c.glow()) { const f = fade(t - home, 10, 0.5, 8); c.glowAt(palm, 0.7, SEAM, f); }
    },
  });

  // 3. Deflection Field ---------------------------------------------------------------------------------------
  const shot = (from, to, t0, v, R, t, perfect) => {
    const d = norm(sub(to, from)), o = sub(from, [0, 0, 0]);
    const bq = K.dot(o, d), cq = K.dot(o, o) - R * R, disc = bq * bq - cq;
    const th = disc > 0 ? (-bq - Math.sqrt(disc)) / v : 1e9;
    const age = t - t0;
    if (age < 0) return null;
    if (age < th) { const p = add(from, mul(d, v * age)); return { p, dir: d, phase: 0 }; }
    const ph = add(from, mul(d, v * th)), n0 = norm(ph), w = v / R, al = (age - th) * w;
    // A perfect tap slides the shot round the dome level with where it struck; otherwise it rides a line up and over.
    const c0 = perfect ? [0, ph[1], 0] : [0, 0, 0], u = perfect ? norm([ph[0], 0, ph[2]]) : n0;
    const rho = perfect ? Math.hypot(ph[0], ph[2]) : R;
    const t0v = perfect ? norm(cross(UP, u)) : norm(sub(d, mul(n0, K.dot(d, n0))));
    const end = perfect ? Math.PI * 0.85 : 1.55, ws = perfect ? v / rho : w;
    const at = a => add(c0, add(mul(u, rho * Math.cos(a)), mul(t0v, rho * Math.sin(a))));
    const tan = a => add(mul(u, -Math.sin(a)), mul(t0v, Math.cos(a)));
    const slide = perfect ? (age - th) * ws : al, endT = t0 + th + end / ws;
    if (slide < end) return { p: at(slide), dir: tan(slide), phase: 1, hitAt: ph, hitT: t0 + th, n0 };
    const pe = at(end);
    const de = perfect ? norm(sub(add(from, [0, -0.2, 0]), pe)) : tan(end);
    const a2 = t - endT;
    let p = add(pe, mul(de, v * 1.15 * a2));
    if (perfect) {
      const back = dist(pe, from) / (v * 1.15);
      return { p, dir: de, phase: 2, hitAt: ph, hitT: t0 + th, n0, back: true, endT, arrive: endT + back, gone: a2 > back };
    }
    p = add(p, [0, -0.02 * a2 * a2, 0]);
    const landed = p[1] < 0.15;
    if (landed) p[1] = 0.15;
    return { p, dir: landed ? norm([de[0], -0.6, de[2]]) : norm(add(de, [0, -0.04 * a2, 0])), phase: 2, hitAt: ph, hitT: t0 + th, n0, done: landed, endT };
  };
  scenes.push({
    id: 'deflect', name: 'Deflection Field', kind: 'Core move, hold (the dome)', length: 110,
    cam: { target: [-2.5, 2, 2], yaw: 2.2, pitch: 0.12, dist: 12.5 },
    about: 'Not a bubble: an auroral corona, the northern lights as they look straight overhead. Curtains of aurora rise from a bright green hem on the ground and arch in over Aurora, folding, in four tiers, with fine rays flickering in them. Shots never stop at it: each one strikes, sends a ripple of light spreading across the curtains, and slides up and over, a wave of light following it. The fifth shot is tapped with perfect timing (the hidden Bullet Bend) and curves round and back at the archer.',
    beats: [[0, 'The aurora rises from the ground and arches in over her'], [10, 'Her own crown lights over her head'], [20, 'Arrows strike: a ripple spreads across the curtains, and each shot slides over with a wave of light'], [64, 'Perfect timing (Bullet Bend): this shot curves round and back at the archer'], [100, 'Released: the aurora sinks back into the ground']],
    build: ['corona() and its TIERS are shared with Magnetosphere: one shape, two sizes; each tier is a ring of curtain with its own hem', 'Ripples: the sheet\'s boost, a ring spreading from each strike at a fixed speed, and a glow on each sliding shot', 'The server bends the shot with the same dome and slide speed (AuroraGeometry.deflect), so the drawing and the arrow agree', 'Ground needles point outward under the dome (rule 3: needles show the field)'],
    draw(c, t) {
      const P = [0, 0, 0], f = easeOut(t / 14) * (1 - smooth(100, 110, t));
      K.figure(c, 'hero', P, Math.PI, { raiseR: 0.75, raiseL: 0.75, spreadR: 0.9 * f + 0.1, spreadL: 0.9 * f + 0.1, headPitch: -0.15 });
      bodyLodes(c, P, t, 8, { R: 0.62, flow: f * 0.6 });
      const S1 = [-12, 0, 0], S2 = [-6, 0, 10];
      const shots = [[S1, 20], [S2, 30], [S1, 40], [S2, 52], [S1, 64, true], [S2, 76]];
      const hits = [], sliders = [];
      for (const [S, t0, perfect] of shots) {
        const from = add(S, [Math.sign(-S[0]) * 0.5, 1.45, Math.sign(-S[2]) * 0.3]);
        const r = shot(from, [0, 1.3, 0], t0, 1.1, 3.35, t, perfect);
        if (!r) continue;
        if (r.hitAt) hits.push([r.hitAt, r.hitT]);
        if (r.back) hit(c, from, norm(sub([0, 1.3, 0], from)), r.arrive, t, 1.1, 99);
        if (r.gone || (r.done && t - r.endT > 30)) continue;
        K.arrow(c, sub(r.p, mul(r.dir, 0.9)), r.dir);
        if (r.phase === 1) { sliders.push(r.p); if (c.glow()) c.glowAt(r.p, 0.4, perfect ? GREEN : SEAM, 0.7); }
        if (r.back && c.glow()) c.glowAt(r.p, 0.5, GREEN, 0.7);
      }
      // the corona
      corona(c, P, 3.4, t, { rise: f, boost: ripples(t, hits, sliders), rayScale: 1.8, sharp: 3, rayMin: 0.02, lift: 0, hemWave: 0.03 });
      oval(c, [0, 2.12, 0], 0.4, 0.34, t, { n: 30, alpha: smooth(8, 14, t) * (1 - smooth(98, 104, t)) });
      for (let k = 0; k < 28; k++) { const a = k / 28 * TAU; needle(c, flat(3.75, a, 0), a, 0.22 * Math.max(0.01, f), { lit: f }); }
      for (const [S, ang] of [[S1, 0], [S2, Math.atan2(-10, 6)]]) K.figure(c, 'skeleton', S, ang, { raiseL: 1.5, raiseR: 1.35 });
    },
  });

  // 4. Rail Line ---------------------------------------------------------------------------------------------
  scenes.push({
    id: 'rail', name: 'Rail Line', kind: 'Lodestone branch, Level 3', length: 64,
    cam: { target: [7, 1.4, 0], yaw: -Math.PI / 2 + 0.15, pitch: 0.12, dist: 13 },
    stage(c) { if (c.solid()) c.box([14, 0.5, 0], 0.5, 0.5, 0.5, 0, 0, 0, STONE, 1); K.ironBlock(c, [14, 1.5, 0]); },
    about: 'A rail of aurora shoots to the iron block, a ribbon of curtain with its bright hem along the path, and hoops of aurora string themselves along it like a coilgun. Aurora drops into a crouch and rides it, each hoop flaring as she passes through, streamers of aurora pouring off her shoulders. A zombie on the rail is carried along and slammed into the iron.',
    beats: [[0, 'The rail of aurora reaches the iron; hoops string out along it (the plan)'], [8, 'The iron\'s seams light; Aurora crouches'], [12, 'She rides the rail; each hoop flares as she passes'], [22, 'The zombie on the rail is carried along'], [31, 'It slams into the iron: flash, ring, chips'], [36, 'The hoops fold and the rail flies back to her palm']],
    build: ['The rail: two streamers on one path (curtain rising above it, a shorter one hanging below), waves running toward the iron', 'Hoops: hoop(), a short ring of curtain, shared with Mass Driver', 'The ride uses SpeedService.swept and the hoops\' pass ticks from one function', 'The shoulder streamers follow her path sampled back in time (no particles kept)'],
    draw(c, t) {
      const end = [13.4, 1.4, 0], ride = k => 0.2 + 12.4 * Math.pow(clamp(k, 0, 1), 1.7);
      const rk = (t - 12) / 19, x = t < 12 ? 0 : ride(rk), riding = t >= 12 && t < 31;
      const crouch = smooth(8, 12, t) * (1 - smooth(31, 37, t));
      const P = [x, riding ? 0.45 * Math.sin(Math.PI * clamp(rk, 0, 1)) * 0.6 : 0, 0];
      const pose = riding ? { raiseR: 1.6, raiseL: -0.6, spreadL: 0.3, lean: 0.95, legR: -0.5, legL: 0.3 } : { ...reach(easeOut(t / 5)), lean: 0.3 * crouch, legR: -0.3 * crouch, legL: 0.3 * crouch };
      K.figure(c, 'hero', P, 0, pose);
      const palm = add(K.hand([0, 0, 0], 0, reach(1), 1), [0.1, 0, 0]);
      const lineOut = smooth(0, 7, t), back = smooth(32, 40, t);
      const from = riding || t >= 31 ? add(K.hand(P, 0, pose, 1), [0.1, 0, 0]) : palm;
      if (c.glow() && back < 1 && lineOut > 0) {
        const a = lerp(from, end, back), b2 = lerp(from, end, lineOut), path = [];
        for (let i = 0; i <= 30; i++) path.push(lerp(a, b2, i / 30));
        streamer(c, path, UP, 0.9, t, { flow: 0.2, bands: 4, alpha: 1, seed: 1, rayMin: 0.5, rows: 6, lift: 0.05 });
        streamer(c, path, mul(UP, -1), 0.5, t, { flow: 0.2, bands: 4, alpha: 0.75, seed: 4, rayMin: 0.5 });
      }
      const rings = [];
      for (let i = 0; i < 9; i++) rings.push(1.5 + i * 1.3);
      rings.forEach((rx, i) => {
        const appear = smooth(1 + i * 0.7, 3 + i * 0.7, t), gone = smooth(32 + (9 - i) * 0.5, 35 + (9 - i) * 0.5, t);
        if (appear <= 0 || gone >= 1) return;
        const passT = 12 + 19 * Math.pow(clamp((rx - 0.2) / 12.4, 0, 1), 1 / 1.7);
        const fl = t > passT ? Math.max(0, 1 - (t - passT) / 7) : 0;
        const at = lerp(palm, end, (rx - palm[0]) / (end[0] - palm[0]));
        hoop(c, at, [1, 0, 0], (0.5 + 0.3 * fl) * appear * (1 - gone), 0.3 + 0.7 * fl, t, { flash: fl, seed: i });
      });
      K.ironBlock(c, [14, 1.5, 0], smooth(6, 9, t) * (1 - smooth(40, 46, t)));
      // the trail
      if (riding && c.glow()) for (const side of [1, -1]) {
        const tr = [];
        for (let j = 0; j < 16; j++) { const tt = t - j * 0.7, xx = tt < 12 ? 0.2 : ride((tt - 12) / 19); tr.push([xx - 0.1, 1.2 + 0.08 * Math.sin(j * 0.8 + t * 0.4), side * 0.28]); }
        streamer(c, tr, [0, 0.8, side * 0.6], k => 0.15 + 0.55 * k, t, { fadeTail: true, alpha: 0.9, seed: side + 5, open: 0 });
      }
      // the zombie on the line
      const meet = 12 + 19 * Math.pow((7 - 0.2 - 0.9) / 12.4, 1 / 1.7);
      const zx = t < meet ? 7.5 : t < 31 ? Math.min(13, Math.max(7.5, x + 0.9)) : 13 - 0.4 * smooth(31, 36, t);
      const fallen = smooth(33, 40, t);
      K.figure(c, 'zombie', [zx, 0, 0.15], Math.PI, { raiseR: 1.5, raiseL: 1.5, hurt: fade(t - meet, 8, 0.5, 6) + fade(t - 31, 10, 0.5, 8), tumble: -fallen * 1.4, lean: t > meet && t < 31 ? -0.4 : 0 });
      hit(c, [13.45, 1.3, 0.15], [-1, 0, 0], 31, t, 1.3, 31);
      bodyLodes(c, P, t, 8, { R: 0.62, flow: riding ? 0.4 : 0 });
    },
  });

  // 5. Scrapstorm (Signature I) --------------------------------------------------------------------------------
  const STORM_C = [7, 0, 0];
  const stormLoop = (az, s) => {
    // Down the outside of a magnet's loop (s 0 to 0.72), then up the central column (0.72 to 1).
    if (s < 0.72) {
      const a = s / 0.72 * Math.PI, rho = 0.6 + 4.2 * Math.pow(Math.sin(a), 1.35);
      return [STORM_C[0] + Math.cos(az) * rho, 3.7 + 3.4 * Math.cos(a), STORM_C[2] + Math.sin(az) * rho];
    }
    const k = (s - 0.72) / 0.28, rho = 0.6 * (1 - Math.sin(Math.PI * k) * 0.5);
    return [STORM_C[0] + Math.cos(az) * rho, 0.3 + 6.8 * k, STORM_C[2] + Math.sin(az) * rho];
  };
  const debris = [];
  for (let i = 0; i < 22; i++) {
    const kind = i < 6 ? 'plate' : i < 11 ? 'ingot' : i < 12 ? 'anvil' : i < 14 ? 'block' : 'lode';
    const a0 = hash(5, i) * TAU, r0 = 2 + hash(6, i) * 4;
    const start = kind === 'lode' ? flat(0.7, i, 1.02) : flat(r0, a0, kind === 'anvil' ? 0.5 : kind === 'block' ? 0.3 : 0.08, STORM_C);
    debris.push({ kind, az: hash(7, i) * TAU, s: hash(8, i), start, spd: 0.8 + 0.4 * hash(9, i), out: a0, outR: 10 + hash(10, i) * 4 });
  }
  const drawThing = (c, kind, at, spin, i) => {
    if (kind === 'lode') return lode(c, at, [Math.cos(spin), Math.sin(spin * 0.7), Math.sin(spin)], { twist: i });
    if (!c.solid()) return;
    if (kind === 'plate') c.box(at, 0.05, 0.3, 0.28, spin, spin * 0.6, spin * 0.3, K.IRON, 1);
    if (kind === 'ingot') c.box(at, 0.2, 0.06, 0.1, spin, spin * 0.5, 0, K.IRON, 1);
    if (kind === 'block') c.box(at, 0.3, 0.3, 0.3, spin, spin * 0.4, spin * 0.2, K.IRON, 1);
    if (kind === 'anvil') K.anvil(c, at, 0, K.mm(K.rotY(spin), K.rotX(spin * 0.4)));
  };
  scenes.push({
    id: 'scrapstorm', name: 'Scrapstorm', kind: 'Signature, Ribbons branch, Level 10', length: 165,
    cam: { target: [5, 3.2, 0], yaw: -Math.PI / 2 + 0.35, pitch: 0.2, dist: 19 },
    about: 'A whirlwind shaped like a magnet\'s field, not a funnel. A ring of compass needles swings to point at the spot; when the last one points in, every loose piece of iron and every armoured foe rises into a fountain: up a column of aurora in the middle, out over the top and down the outside, where five petals of aurora turn round it with waves pouring down them. A second press throws it all out.',
    beats: [[0, 'Compass needles swing, one by one, to point at the spot (the telegraph)'], [24, 'The last needle points in: iron and foes rise into the field'], [36, 'The fountain: up the aurora column, out over the top, down the outside'], [120, 'Second press: everything is thrown out'], [138, 'It lands: a flash, ring and chips for each piece'], [142, 'Aurora\'s Lodes fly home']],
    build: ['A style of the shared tornado (AGENTS.md: a new vortex is a style, not a second system), with stormLoop() as its path', 'The needles\' swing is the telegraph: Scrapstorm.WINDUP is when the last one points in', 'Real iron (blocks, anvils) is lifted by the server at the tick the drawing shows it leave, and put back after'],
    draw(c, t) {
      const P = [0, 0, 0], up = smooth(0, 6, t) * (1 - smooth(118, 124, t)), thrown = t >= 120;
      K.figure(c, 'hero', P, 0, { raiseR: 2.7 * up + 0.1, raiseL: 2.7 * up + 0.1, spreadR: 0.25, spreadL: 0.25, headPitch: -0.3 * up });
      bodyLodes(c, P, t, 12, { R: 0.7, flow: up });
      for (let k = 0; k < 24; k++) {
        const th = k / 24 * TAU, at = flat(6, th, 0, STORM_C), turn = smooth(3 + k * 0.75, 7 + k * 0.75, t), back = smooth(124, 132, t);
        needle(c, at, lerpAng(lerpAng(-Math.PI / 2, th + Math.PI, turn), -Math.PI / 2, back), 0.42, { lit: 0.4 + turn * 0.6 });
      }
      const live = smooth(24, 34, t) * (1 - smooth(118, 126, t));
      // Five petals of aurora on the outside of the loop, hems at the bottom, turning, waves pouring down them.
      for (let k = 0; k < 5; k++) {
        const cols = [];
        for (let j = 0; j <= 14; j++) {
          const az = k / 5 * TAU + t * 0.02 + j / 14 * 0.8, col = [];
          for (let i = 0; i <= 16; i++) col.push(stormLoop(az, 0.7 * (1 - i / 16) + 0.01));
          cols.push(col);
        }
        sheet(c, cols, t, { alpha: Math.max(live, smooth(10, 24, t) * 0.3), rise: Math.max(live, smooth(10, 24, t) * 0.4), open: 3, lift: -0.04, seed: k, rayMin: 0.3, sharp: 1.3, hue: 1.1 });
      }
      const col = [], tops = [];
      for (let i = 0; i <= 28; i++) { const a = i / 28 * TAU; col.push(flat(0.55, a, 0.2, STORM_C)); tops.push(flat(0.9, a + 0.6, 7.2, STORM_C)); }
      curtain(c, col, tops, t, { alpha: 0.9 * live, rows: 8, seed: 2 });
      oval(c, [STORM_C[0], 7.1, 0], 1.3, 1.1, t, { alpha: live, n: 36, spin: 0.01 });
      debris.forEach((d, i) => {
        const az = d.az + t * 0.03, s = ((d.s + (t - 24) * 0.0065 * d.spd) % 1 + 1) % 1;
        const inLoop = stormLoop(az, s), rise = easeOut(clamp((t - 24 - i * 0.4) / 10, 0, 1));
        let at = lerp(d.start, inLoop, rise), spin = t * 0.15 + i;
        if (thrown) {
          const k = clamp((t - 120) / 18, 0, 1), fromP = (() => { const s2 = ((d.s + 96 * 0.0065 * d.spd) % 1 + 1) % 1; return stormLoop(d.az + 120 * 0.03, s2); })();
          const to = flat(d.outR, d.out, 0.15, STORM_C);
          at = add(lerp(fromP, to, k), [0, 3 * Math.sin(Math.PI * k), 0]);
          if (k >= 1) spin = d.az;
          hit(c, to, UP, 138, t, 0.7, i);
          if (d.kind === 'lode') {
            const hk = easeOut(clamp((t - 140 - (i - 14)) / 10, 0, 1));
            at = add(lerp(at, flat(0.7, i, 1.02), hk), [0, 1.5 * Math.sin(Math.PI * hk), 0]);
            if (hk >= 1) return;
          }
        }
        if (t < 24 && d.kind === 'lode') return;
        if (t < 24) spin = d.az;
        drawThing(c, d.kind, at, spin, i);
        if (c.glow() && rise > 0 && !thrown) c.glowAt(at, 0.3, TEAL, 0.25);
      });
      for (let z = 0; z < 3; z++) {
        const az = z / 3 * TAU + 0.5 + t * 0.02, s = ((z * 0.31 + (t - 24) * 0.004) % 1 + 1) % 1;
        const start = flat(3, z * 2.1, 0, STORM_C), inLoop = stormLoop(az, s * 0.72);
        let at = lerp(start, add(inLoop, [0, -1, 0]), easeOut(clamp((t - 26) / 14, 0, 1))), tumble = (t - 24) * 0.08 * smooth(24, 30, t), yaw = z * 2;
        if (thrown) {
          const k = clamp((t - 120) / 20, 0, 1), from = add(stormLoop(0.5 + z / 3 * TAU + 120 * 0.02, ((z * 0.31 + 96 * 0.004) % 1) * 0.72), [0, -1, 0]);
          const to = flat(12.5, z * 2.1 + 0.4, 0, STORM_C);
          at = add(lerp(from, to, k), [0, 3.5 * Math.sin(Math.PI * k), 0]);
          tumble = k >= 1 ? Math.PI / 2 : tumble + k * 3;
        }
        K.figure(c, 'zombie', at, yaw, { raiseR: 1.5, raiseL: 1.5, tumble, armour: { helmet: true }, hurt: t > 26 && t < 125 ? (Math.sin(t * 0.3 + z) > 0.85 ? 1 : 0) : fade(t - 140, 8, 0.5, 6) });
      }
    },
  });

  // 6. Pole Shift (Signature II) --------------------------------------------------------------------------------
  const foesPS = [[4, 0.4], [5.5, 2.1], [7, 3.6], [4.8, 4.6], [7.6, 5.6]].map(([r, a], i) => ({ r, a, h: 5 + hash(21, i) * 2.2 }));
  scenes.push({
    id: 'poleshift', name: 'Pole Shift', kind: 'Signature, Storm branch, Level 25', length: 185,
    cam: { target: [0, 3.5, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.22, dist: 24 },
    about: 'The planet\'s poles flip. A compass rose of needles pointing north spreads round Aurora under a low red aurora that sweeps out to the edge of the area; then a wave of aurora races outward, turning every needle round as it passes. Behind it the aurora overhead turns over: curtains now rise out of the ground, bright at the top. Every foe is thrown up and hangs in a pillar of aurora; an arrow in flight turns back. A second press slams them all down, and the needles swing north again.',
    beats: [[0, 'A compass rose: every needle points north; a low red aurora sweeps out to the edge (the telegraph)'], [18, 'The flip: a wave of aurora races outward, turning the needles round'], [22, 'The aurora turns over: curtains rise out of the ground'], [24, 'Foes are thrown up as the wave reaches them; the arrow turns back'], [40, 'They hang in pillars of aurora'], [110, 'Second press: everything slams down'], [120, 'The needles swing north again, outside in']],
    build: ['Pole Shift.WAVE: the flip\'s speed in blocks a tick, shared by the needles, the throws and the server', 'Inverted curtains: the same curtain, hem above, top on the ground', 'Hanging foes use the existing hold-in-air rules (a boss is never thrown: Signatures.fling)'],
    draw(c, t) {
      const P = [0, 0, 0], up = smooth(0, 8, t) * (1 - smooth(108, 112, t)), slam = smooth(110, 114, t) * (1 - smooth(126, 140, t));
      K.figure(c, 'hero', P, 0, { raiseR: 2.8 * up + 0.4 * slam, raiseL: 2.8 * up + 0.4 * slam, spreadR: 0.4 * up, spreadL: 0.4 * up, lean: 0.35 * slam, headPitch: -0.35 * up });
      bodyLodes(c, P, t, 16, { R: 0.8, flow: up });
      const N = -Math.PI / 2;
      for (const [r, n] of [[3, 10], [6, 18], [9, 26]]) {
        for (let k = 0; k < n; k++) {
          const a = k / n * TAU + r, flip = smooth(18 + r * 0.7, 21 + r * 0.7, t), ret = smooth(120 + (9 - r) * 0.7, 124 + (9 - r) * 0.7, t);
          needle(c, flat(r, a), N + Math.PI * flip * (1 - ret), 0.5, { lit: 0.5 + 0.5 * flip * (1 - ret) });
        }
      }
      // The telegraph: a low red aurora sweeps out to the edge of the area. The flip: a wave of aurora races outward.
      oval(c, [0, 0.02, 0], 9.5 * smooth(0, 18, t), 0.7, t, { n: 72, red: 1, alpha: 0.7 * (1 - smooth(16, 22, t)), rows: 4, seed: 7, flare: 0.05 });
      const wave = (t - 18) / 0.7;
      if (wave > 0 && wave < 10.5) oval(c, [0, 0.02, 0], wave, 1.6 * (1 - wave / 14), t, { n: 72, alpha: 1 - smooth(8.5, 10.5, wave), rows: 6, seed: 3, flare: 0.12, boost: () => 0.5, rayMin: 0.4 });
      // the sky before, the ground after
      const sky = (1 - smooth(18, 26, t)) * smooth(0, 10, t);
      for (let k = 0; k < 3; k++) {
        const hem = [], top = [];
        for (let i = 0; i <= 40; i++) { const a = -2.2 + k * 1.9 + i / 40 * 1.8, r = 15 + k * 2 + Math.sin(i * 0.4 + t * 0.05) * 0.8; hem.push(flat(r, a, 16)); top.push(flat(r + 2, a, 26)); }
        curtain(c, hem, top, t, { alpha: sky, seed: k + 4 });
      }
      const rise = smooth(22, 34, t) * (1 - smooth(112, 132, t));
      if (rise > 0) for (let k = 0; k < 5; k++) {
        // Five folded curtains with gaps between them, not a wall: the bright hem is on top now.
        const hem = [], top = [];
        for (let i = 0; i <= 24; i++) {
          const a = k / 5 * TAU + 0.2 + i / 24 * (TAU / 5 - 0.55), r = 9.8 + 0.7 * Math.sin(i * 0.7 + t * 0.06 + k);
          hem.push(flat(r, a, (6.5 + 2 * Math.sin(i * 0.4 + k)) * rise)); top.push(flat(r - 0.4, a, 0.1));
        }
        curtain(c, hem, top, t, { alpha: 0.75, rows: 8, seed: 9 + k, rayMin: 0.04 });
      }
      // foes
      foesPS.forEach((f, i) => {
        const tl = 18 + f.r * 0.7 + 2.5, lift = easeOut(clamp((t - tl) / 12, 0, 1)), drop = easeIn(clamp((t - 110 - i * 0.6) / 5, 0, 1));
        const y = f.h * lift * (1 - drop), pos = flat(f.r, f.a, y), hang = t > tl;
        const tumble = hang ? (t - tl) * 0.025 * (1 - drop) + drop * Math.PI / 2 : 0;
        K.figure(c, 'zombie', pos, f.a + Math.PI, { raiseR: 1.5, raiseL: 1.5, tumble, hurt: fade(t - tl, 8, 0.5, 6) + fade(t - 116, 8, 0.5, 6), armour: { helmet: i % 2 === 0 } });
        // Each hangs in a pillar of aurora rising from the ground under it.
        if (hang && drop < 1) oval(c, flat(f.r, f.a, 0.05), 0.42, y + 0.8, t, { n: 16, alpha: 0.8 * (1 - drop) * smooth(tl, tl + 6, t), rows: 8, seed: i, flare: 0.02, wobble: 0.15 });
        hit(c, flat(f.r, f.a, 0.1), UP, 116 + i * 0.6, t, 1.2, i + 40);
      });
      // the arrow that turns back
      // It turns where the wave meets it (radius 9.6), so it was loosed just before.
      const S = [-14, 0, 4], from = add(S, [0.5, 1.45, -0.1]), d = norm(sub([0, 1.3, 0], from)), v = 0.75, turn = 6;
      const reach = 18 + 9.6 * 0.7, t0 = reach - (Math.hypot(from[0], from[2]) - 9.6) / v;
      const pr = add(from, mul(d, v * (reach - t0))), side = norm(cross(UP, d)), R = v * turn / Math.PI;
      const pTurned = add(pr, mul(side, 2 * R)), backLen = dist(pTurned, from) / (v * 1.3), arrive = reach + turn + backLen;
      if (t >= t0 && t < arrive) {
        let p, dir;
        if (t < reach) { p = add(from, mul(d, v * (t - t0))); dir = d; }
        else if (t < reach + turn) {
          const ang = Math.PI * (t - reach) / turn;
          p = add(pr, add(mul(d, R * Math.sin(ang)), mul(side, R * (1 - Math.cos(ang)))));
          dir = add(mul(d, Math.cos(ang)), mul(side, Math.sin(ang)));
          if (c.glow()) c.glowAt(p, 0.5, SEAM, 0.8);
        } else { dir = norm(sub(from, pTurned)); p = add(pTurned, mul(dir, v * 1.3 * (t - reach - turn))); }
        K.arrow(c, sub(p, mul(norm(dir), 0.9)), dir);
      }
      hit(c, from, mul(d, 1), arrive, t, 1, 55);
      K.figure(c, 'skeleton', S, Math.atan2(-from[2], -from[0]), { raiseL: 1.5, raiseR: 1.35, hurt: fade(t - arrive, 8, 0.5, 6) });
    },
  });

  // 7. Geomagnetic Storm and Demagnetised -----------------------------------------------------------------------
  const drift = [[8, 0.5, 'plate'], [10, 1.4, 'ingot'], [7, 2.5, 'anvil'], [11, 3.3, 'ingot'], [9, 4.2, 'plate'], [12, 5.3, 'block']];
  scenes.push({
    id: 'storm', name: 'Geomagnetic Storm', kind: 'Overcharge, then Demagnetised', length: 290,
    cam: { target: [0, 4.5, 0], yaw: -Math.PI / 2 + 0.6, pitch: 0.02, dist: 13 },
    about: 'With the band of aurora round her waist full, Aurora starts a Storm: a pillar of aurora shoots skyward and real-sized aurora unfurls across the sky over her. The Lodes double and pour round her body, and streamers of aurora reach out and draw loose iron toward her, along with an arrow that would have missed. Past eight seconds the field pulls at the iron in her own blood: the aurora reddens from the top down, as real storm auroras do, and red streamers tear outward from her. When it ends she is Demagnetised: the Lodes drop, the sky fades, and the needles at her feet spin with no north at all.',
    beats: [[0, 'The band of aurora at her waist fills'], [10, 'Started: a pillar of aurora, and aurora unfurls across the sky'], [30, 'The Storm: Lodes doubled and pouring; loose iron creeps in'], [118, 'The risk: an arrow that would miss is drawn into her'], [160, 'Past eight seconds: the aurora reddens and her blood\'s iron tugs at her'], [210, 'Demagnetised: the Lodes drop and the needles find no north'], [250, 'She pulls the Lodes back up, one by one']],
    build: ['The sky curtains are long curtains at a real height: they must be drawn whatever the render distance (a sky-stage piece like FlareSkyRenderer)', 'Red comes from the same auroraColour(h, red), so every Aurora piece reddens together', 'Demagnetised Lodes are dropped items in look only: they are not real items and cannot be picked up by others'],
    draw(c, t) {
      const P = [0, 0, 0], on1 = smooth(10, 30, t), off = smooth(210, 236, t), live = on1 * (1 - off), red = smooth(160, 205, t) * (1 - off);
      const pulse = t > 168 && t < 210 ? (Math.sin(t * 0.6) > 0.7 ? 1 : 0) : 0;
      const arms = smooth(6, 12, t) * (1 - smooth(208, 214, t));
      K.figure(c, 'hero', P, 0, { raiseR: 2.5 * arms + 0.1, raiseL: 2.5 * arms + 0.1, spreadR: 0.6 * arms + 0.1, spreadL: 0.6 * arms + 0.1, headPitch: -0.4 * arms, hurt: pulse * 0.7 + fade(t - 134, 8, 0.5, 6), lean: 0.25 * smooth(208, 216, t) * (1 - smooth(240, 260, t)) });
      // The Overcharge gauge: a band of aurora round the waist that fills; then a pillar of aurora shoots skyward.
      const fill = t < 10 ? 0.55 + 0.45 * smooth(0, 9, t) : 1 - off;
      oval(c, [0, 0.85, 0], 0.95, 0.3, t, { n: 36, arc: fill, start: -Math.PI / 2, red, alpha: 0.95, rows: 3, seed: 6, flare: 0.05, wobble: 0.03 });
      const col = fade(t - 10, 14, 1, 12);
      if (col > 0) {
        oval(c, [0, 0.1, 0], 0.8 + 0.5 * (1 - col), 34 * smooth(10, 16, t), t, { n: 20, alpha: col, rows: 12, seed: 8, flare: 0.01, wobble: 0.12, boost: () => 0.4 * col });
        if (c.glow()) c.glowAt([0, 1, 0], 2.5, GREEN, 0.4 * col);
      }
      cape(c, P, 0, t, { alpha: live, red });
      oval(c, [0, 2.08, 0], 0.4, 0.4, t, { n: 30, alpha: live, red });
      // the sky
      for (let k = 0; k < 4; k++) {
        const hem = [], top = [];
        for (let i = 0; i <= 70; i++) {
          const a = -2.6 + k * 1.15 + i / 70 * 2.1, r = 15 + k * 3.5 + 1.6 * Math.sin(i * 0.22 + t * 0.045 + k) + 0.6 * Math.sin(i * 0.7 - t * 0.08);
          hem.push(flat(r, a, 12 + k * 1.2)); top.push(flat(r + 3, a, 24 + k * 1.6));
        }
        curtain(c, hem, top, t, { alpha: 0.95 * on1 * (1 - smooth(210, 230, t)), reveal: smooth(10 + k * 3, 30 + k * 3, t), red, seed: k + 1, rows: 9, rayMin: 0.15 });
      }
      // Lodes: doubled and pouring, then dropped, then pulled back
      if (t < 210) bodyLodes(c, P, t, live > 0.5 ? 16 : 8, { R: 0.75 + 0.2 * live, flow: live, speed: 1.6, red });
      else {
        for (let i = 0; i < 16; i++) {
          const a = i / 16 * TAU + 210 * 0.02 * 2.5, start = [Math.cos(a) * 0.95, 1.02, Math.sin(a) * 0.95];
          const fl = clamp((t - 210 - (i % 5)) / 10, 0, 1), rest = flat(0.9 + 0.5 * hash(3, i), a + 0.2 * hash(4, i), 0.06);
          const back = i < 8 ? easeOut(clamp((t - 250 - i * 3) / 8, 0, 1)) : 0;
          const bounce = Math.abs(Math.sin(fl * Math.PI * 1.5)) * (1 - fl) * 0.3;
          let at = add(lerp(start, rest, fl), [0, bounce, 0]), dir = lerp([0, 1, 0], [Math.cos(a + i), 0.05, Math.sin(a + i)], fl);
          if (back > 0) { const slot = [Math.cos(i / 8 * TAU + t * 0.02) * 0.62, 1.02, Math.sin(i / 8 * TAU + t * 0.02) * 0.62]; at = add(lerp(rest, slot, back), [0, 0.5 * Math.sin(Math.PI * back), 0]); dir = lerp(dir, UP, back); }
          if (i >= 8 && t > 260) continue;
          lode(c, at, dir, { dull: back < 1, seam: back, twist: i });
        }
        for (let k = 0; k < 10; k++) { const a = k / 10 * TAU; needle(c, flat(1.6, a), hash(30, k) * TAU + t * (0.15 + 0.25 * hash(31, k)) * (k % 2 ? 1 : -1), 0.3, { grey: true }); }
      }
      // iron creeping in
      drift.forEach(([r, a, kind], i) => {
        const k = smooth(30, 208, t) * 0.78, at = flat(r * (1 - k) + 2.2 * k, a + 0.3 * k, kind === 'anvil' ? 0.5 : 0.15);
        drawThing(c, kind, at, a * 3 + (kind === 'anvil' || kind === 'block' ? 0 : t * 0.02 * live), i);
        // A streamer of aurora reaches from her toward each piece, drawing it in.
        if (live > 0) {
          const path = []; for (let j = 0; j <= 14; j++) path.push(lerp([0, 0.15, 0], [at[0], 0.15, at[2]], 0.25 + 0.75 * j / 14));
          streamer(c, path, UP, s => 0.2 + 0.5 * Math.sin(Math.PI * s), t, { alpha: 0.55 * live * (0.6 + 0.4 * Math.sin(t * 0.1 + i)), red, flow: -0.15, seed: i, rows: 3 });
        }
      });
      // the arrow drawn in
      const S = [10, 0, -8], from = add(S, [-0.4, 1.45, 0.3]), miss = [1.5, 1.4, 4], t0 = 118, th = 16;
      if (t >= t0 && t < t0 + th) {
        const k = (t - t0) / th, straight = lerp(from, miss, k), bend = smooth(0.35, 1, k), p = lerp(straight, [0.15, 1.3, 0.1], bend * k);
        const p2 = (() => { const k2 = Math.min(1, k + 0.03), s2 = lerp(from, miss, k2), b2 = smooth(0.35, 1, k2); return lerp(s2, [0.15, 1.3, 0.1], b2 * k2); })();
        K.arrow(c, sub(p, mul(norm(sub(p2, p)), 0.9)), sub(p2, p));
        if (c.glow()) c.glowAt(p, 0.35, mixc(SEAM, RED, red), 0.6 * bend);
      }
      hit(c, [0.15, 1.3, 0.1], [0.6, 0, -0.8], t0 + th, t, 0.8, 5);
      K.figure(c, 'skeleton', S, Math.atan2(-S[2], -S[0]), { raiseL: 1.5, raiseR: 1.35 });
      // the blood's iron
      // Red streamers of aurora tear outward from her body, tugging at the iron in her blood.
      if (red > 0.3 && t < 210) for (let k = 0; k < 5; k++) {
        const a = k / 5 * TAU + 0.3, s = 0.6 + 0.4 * Math.sin(t * 0.3 + k), from2 = [Math.cos(a) * 0.3, 0.7 + (k % 3) * 0.4, Math.sin(a) * 0.3];
        const path = []; for (let j = 0; j <= 10; j++) { const q = j / 10; path.push([from2[0] + Math.cos(a) * 2.2 * s * q, from2[1] * (1 - q) + 0.05 + 0.3 * Math.sin(Math.PI * q), from2[2] + Math.sin(a) * 2.2 * s * q]); }
        streamer(c, path, UP, 0.45, t, { alpha: red, red: 1, fadeTail: true, open: 0, seed: k + 20, rows: 3, flow: 0.2 });
      }
    },
  });

  // 8. Mass Driver and Lodestar (the Pull evolutions) -------------------------------------------------------------
  scenes.push({
    id: 'evolutions', name: 'Mass Driver or Lodestar', kind: 'Pull\'s two evolutions, Level 10', length: 92,
    cam: { target: [6.5, 1.3, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.12, dist: 13 },
    options: [{ key: 'v', label: 'Evolution', start: 0, values: [['driver', 'Mass Driver'], ['star', 'Lodestar']] }],
    about: 'Mass Driver: the Lodes leave the ring and fuse into a slug in the palm while hoops of aurora string out along the aim and light up one by one; on release the slug goes through every hoop (each one kicks) and through a line of foes, leaving a wake of aurora, then splits back into Lodes that fly home. Lodestar: a star in the palm with a funnel of aurora pouring into it, and everything iron in the funnel drifting in, armour peeling off foes plate by plate to become new Lodes.',
    beats: [[0, 'Mass Driver: the Lodes fuse into a slug; hoops of aurora string out along the aim'], [10, 'The hoops light, one after another, out from the palm'], [32, 'Released: the slug goes through every hoop and every foe, leaving a wake of aurora'], [44, 'The slug splits back into Lodes that fly home']],
    beatsStar: [[0, 'Lodestar: the star lights in the palm; a funnel of aurora pours into it'], [16, 'Iron in the funnel drifts in: loose ingots first'], [22, 'Armour peels off the foes, plate by plate, into the star'], [70, 'Released: the star flares and the funnel lets go']],
    beatsFor(opt) { return opt.v === 'star' ? this.beatsStar : this.beats; },
    build: ['Mass Driver: hoop() shared with Rail Line; the slug\'s speed (4 blocks a tick) is swept and needs its own motion payload past 3.9 (AGENTS.md)', 'Lodestar: a held drain (OverexertionService.drain), each plate\'s arrival tick from the server\'s paced job', 'Both are a Pull evolution: one fork in the Lodestone branch, learning one locks the other'],
    draw(c, t) {
      if (this.opt.v === 'star') return this.star(c, t);
      const P = [0, 0, 0], pose = reach(easeOut(t / 5) * (1 - smooth(70, 84, t)));
      pose.lean = -0.12 * fade(t - 32, 14, 0.5, 10);
      K.figure(c, 'hero', P, 0, pose);
      const palm = add(K.hand(P, 0, reach(1), 1), [0.12, 0, 0]);
      // Lodes fuse into the slug
      let fused = 0;
      for (let i = 0; i < 8; i++) {
        const a = i / 8 * TAU, slot = [Math.cos(a) * 0.62, 1.02, Math.sin(a) * 0.62], go = clamp((t - i) / 5, 0, 1), home = clamp((t - 46 - i * 1.5) / 10, 0, 1);
        if (go >= 1 && home <= 0) { fused++; continue; }
        if (home > 0) {
          const from = [16.5, 1.35, 0], at = add(lerp(from, slot, easeOut(home)), [0, 2 * Math.sin(Math.PI * home), 0]);
          lode(c, at, home < 1 ? sub(slot, from) : UP, { twist: i });
          if (c.glow()) c.glowAt(slot, 0.35, SEAM, fade((t - 56 - i * 1.5), 8, 0.5, 6));
          continue;
        }
        lode(c, add(lerp(slot, palm, easeIn(go)), [0, 0.3 * Math.sin(Math.PI * go), 0]), lerp(UP, [1, 0, 0], go), { twist: i });
      }
      const fireT = 32, x = t < fireT ? palm[0] : palm[0] + (t - fireT) * 4, slugLen = 0.15 + 0.05 * fused;
      if (t < 46 && fused > 0) {
        const at = [x, palm[1], palm[2]];
        spindle(c, at, [1, 0, 0], slugLen * 1.3, 0.06 + 0.008 * fused, HOT, TEAL, 1);
        if (c.glow()) c.glowAt(at, 0.3 + 0.04 * fused, SEAM, 0.7);
        if (c.glow() && t < fireT) for (let k = 0; k < fused; k++) c.glowAt(palm, 0.2, SEAM, fade(t - k - 5, 6, 0.3, 5));
      }
      // the coil rings
      for (let i = 0; i < 6; i++) {
        const rx = palm[0] + 1.4 + i * 1.5, at = [rx, palm[1], palm[2]];
        const appear = smooth(2 + i * 1.2, 4 + i * 1.2, t), lit = smooth(10 + i * 3.3, 12 + i * 3.3, t), gone = smooth(52, 64, t);
        const passT = fireT + (rx - palm[0]) / 4, kick = t > passT ? Math.max(0, 1 - (t - passT) / 8) : 0;
        if (appear > 0 && gone < 1) hoop(c, at, [1, 0, 0], (0.45 + 0.4 * kick) * (1 - gone), Math.max(lit * 0.7, kick), t, { flash: kick, seed: i });
      }
      // the shot: a wake of aurora along its path (curtain above, a shorter one below), and a hoop thrown off the palm
      if (t >= fireT) {
        const k = 1 - smooth(fireT + 4, fireT + 18, t), endX = Math.min(x, 22), path = [];
        for (let j = 0; j <= 30; j++) path.push(lerp(palm, [endX, palm[1], palm[2]], j / 30));
        streamer(c, path, UP, s => 0.25 + 0.6 * s, t, { alpha: k, flow: 0.35, bands: 5, seed: 2, boost: () => 0.6 * k, rayMin: 0.3 });
        streamer(c, path, mul(UP, -1), s => 0.15 + 0.35 * s, t, { alpha: 0.7 * k, flow: 0.35, bands: 5, seed: 5, rayMin: 0.3 });
        const m = fade(t - fireT, 10, 0.3, 9);
        hoop(c, palm, [1, 0, 0], 0.25 + (t - fireT) * 0.16, 1, t, { alpha: m, len: 0.5 + (t - fireT) * 0.05 });
      }
      [[8, 0.3], [11, -0.2], [14, 0.1]].forEach(([zx, zz], i) => {
        const th = fireT + (zx - 0.4 - palm[0]) / 4, k = easeOut(clamp((t - th) / 6, 0, 1)), fall = smooth(th, th + 9, t);
        K.figure(c, 'zombie', [zx + 1.3 * k, 0, zz], Math.PI, { raiseR: 1.5, raiseL: 1.5, tumble: -1.45 * fall, hurt: fade(t - th, 8, 0.5, 6), armour: { chest: i === 1 } });
        hit(c, [zx - 0.25, 1.35, zz], [-1, 0, 0], th, t, 1, i + 70);
      });
      bodyLodes(c, P, t, 0, {});
    },
    star(c, t) {
      const P = [0, 0, 0], hold = smooth(0, 6, t) * (1 - smooth(76, 86, t)), pose = reach(hold);
      K.figure(c, 'hero', P, 0, pose);
      const palm = add(K.hand(P, 0, reach(1), 1), [0.18, 0, 0]), flare = fade(t - 70, 14, 1, 12);
      // The star: two hoops of aurora round the palm, breathing, round a hot core; it flares on release.
      const s = 0.6 + 0.15 * Math.sin(t * 0.3) + 1.2 * flare;
      hoop(c, palm, [-1, 0, 0], 0.32 * s * hold, 1, t, { len: 0.35 * s, seed: 3 });
      hoop(c, palm, [-1, 0, 0], 0.62 * s * hold, 0.6, t, { len: 0.5 * s, alpha: 0.7, seed: 6 });
      if (c.glow()) { c.glowAt(palm, 0.7 * s, SEAM, 0.8 * hold); c.glowAt(palm, 1.8 * s, TEAL, 0.25 * hold); }
      // A funnel of aurora: five petals on a cone from the far end into the star, waves pouring toward the palm.
      const cone = (a, s) => {
        const far = [12, 1.5 + Math.sin(a) * 2, Math.cos(a) * 4], ctl = [6, 1.4 + Math.sin(a) * 1.5, Math.cos(a) * 2.8], u = 1 - s;
        const p = add(add(mul(far, u * u), mul(ctl, 2 * u * s)), mul(palm, s * s));
        return [p[0], Math.max(0.05, p[1]), p[2]];
      };
      for (let k = 0; k < 5; k++) {
        const a0 = k / 5 * TAU + t * 0.015, hem = [], top = [];
        for (let i = 0; i <= 30; i++) { const s = i / 30; hem.push(cone(a0, s)); top.push(cone(a0 + 0.7, s)); }
        curtain(c, hem, top, t, { rows: 5, reveal: smooth(0, 10, t), flow: 0.12, bands: 4, alpha: 0.75 * (1 - smooth(74, 86, t)) * 1, seed: k, rayMin: 0.25, open: 0, boost: (p) => 0.6 * smooth(4, 0.5, dist(p, palm)) });
      }
      let joined = 0;
      const pieces = [[16, 'ingot', [6, 0.15, -1.5]], [22, 'helm', 0], [28, 'helm', 1], [34, 'chest', 0], [40, 'ingot', [9, 0.15, 2]], [44, 'chest', 1], [52, 'ingot', [7, 0.15, 1]], [60, 'ingot', [10.5, 0.15, -2.2]]];
      const zs = [[9, -1.2], [10.5, 1.5]].map(([x, z], i) => [x - 3.4 * smooth(10, 72, t) * (1 - i * 0.2), 0, z * (1 - 0.3 * smooth(10, 72, t))]);
      zs.forEach((Z, i) => K.figure(c, 'zombie', Z, Math.PI + (i ? -0.15 : 0.15), { raiseR: 1.5, raiseL: 1.5, lean: 0.3 * hold, legR: 0.3 * Math.sin(t * 0.3 + i), legL: -0.3 * Math.sin(t * 0.3 + i), armour: { helmet: t < pieces[1 + i][0], chest: t < pieces[3 + (i ? 2 : 0)][0] }, hurt: 0 }));
      pieces.forEach(([t0, kind, which], i) => {
        const k = clamp((t - t0) / 7, 0, 1);
        const from = kind === 'ingot' ? lerp(which, palm, 0.35 * smooth(10, t0, t)) : add(zs[which], [0.1, kind === 'helm' ? 1.95 : 1.15, 0]);
        if (t >= t0 + 7) { joined++; if (c.glow()) c.glowAt(palm, 0.6, SEAM, fade(t - t0 - 7, 8, 0.3, 7)); return; }
        const at = add(lerp(from, palm, easeIn(k)), [0, 0.4 * Math.sin(Math.PI * k), 0]);
        if (kind === 'ingot') drawThing(c, 'ingot', at, t * 0.2 * (k > 0) + i, i);
        else if (c.solid()) c.box(at, kind === 'helm' ? 0.26 : 0.05, kind === 'helm' ? 0.2 : 0.3, 0.27, t * 0.3 * (k > 0), 0, 0, K.IRON, 1);
        if (k > 0) { if (c.glow()) c.glowAt(at, 0.35, SEAM, 0.6); hit(c, from, [-1, 0, 0], t0, t, 0.6, i + 90); }
      });
      bodyLodes(c, P, t, 8 + Math.floor(joined / 2), { R: 0.62 + 0.02 * joined });
    },
  });

  // 9. Magnetosphere (Defense Super) ------------------------------------------------------------------------------
  const volleys = [];
  const archers = [[-20, -6], [-21, 0], [-20, 6], [-18, 11]];
  [30, 48, 66, 84].forEach((t0, v) => archers.forEach(([x, z], i) => volleys.push({ from: [x + 0.5, 1.45, z], t0: t0 + i * 1.5 + hash(v, i) * 2, aim: [hash(v * 3, i) * 4 - 2, 1.2 + hash(v * 5, i), hash(v * 7, i) * 6 - 3] })));
  scenes.push({
    id: 'magnetosphere', name: 'Magnetosphere', kind: 'Defense Super, Level 15', length: 175,
    cam: { target: [-4, 5.5, 1], yaw: -1.2, pitch: 0.1, dist: 31 },
    about: 'Deflection Field at full size, 24 blocks across, over Aurora and her friends: the same tiers of aurora, but it behaves like a planet\'s magnetosphere. It squashes toward whatever is attacking it and streams out into a long tail behind, so you can read where the fire comes from by its shape. Every arrow sends a ripple across it and slides off; a blast against it ripples out wide, and its light runs down into the hem and round the ground both ways. At the turning, this is the dome raised over the sky.',
    beats: [[0, 'Tier by tier, the aurora rises 12 blocks out and arches over them'], [30, 'Volleys: every arrow ripples the aurora; the dome squashes toward the archers and streams out behind'], [110, 'A blast meets it: a wide ripple, and light running round the hem both ways'], [160, 'It ends: the aurora sinks into the ground']],
    build: ['corona() at L = 12, each tier deformed per azimuth: the server uses the same squash for its hit test (AuroraGeometry.magnetosphere)', 'Squash toward the threat: the direction is the sum of recent incoming shots, eased', 'At the turning the same piece is drawn at sky scale (a story set piece), with Sunborn\'s light breaking against it'],
    draw(c, t) {
      const P = [0, 0, 0], f = easeOut(t / 16) * (1 - smooth(160, 172, t));
      K.figure(c, 'hero', P, Math.PI, { raiseR: 2.6 * f + 0.1, raiseL: 2.6 * f + 0.1, spreadR: 0.5, spreadL: 0.5, headPitch: -0.3 });
      bodyLodes(c, P, t, 16, { R: 0.8, flow: f });
      K.figure(c, 'ally', [1.5, 0, 2.2], Math.PI - 0.4, idle(t));
      K.figure(c, 'ally', [2.2, 0, -1.8], Math.PI + 0.5, idle(t + 9));
      for (const [x, z] of archers) K.figure(c, 'skeleton', [x, 0, z], Math.atan2(-z, -x), { raiseL: 1.5, raiseR: 1.35 });
      const press = smooth(26, 40, t) * (1 - smooth(140, 160, t)) * (0.85 + 0.15 * Math.sin(t * 0.2)), threat = Math.PI;
      const shape = az => 1 - 0.24 * press * Math.cos(az - threat);
      const tail = az => 1 + 0.35 * press * Math.max(0, -Math.cos(az - threat)) ** 2;
      const blastT = 110, blast = [-10, 1, -2.5], blastAz = Math.atan2(blast[2], blast[0]);
      const hits = [], sliders = [];
      for (const s of volleys) {
        const R = 11.5 * shape(Math.atan2(s.from[2], s.from[0]));
        const r = shot(s.from, s.aim, s.t0, 1.4, R, t, false);
        if (!r) continue;
        if (r.hitAt) hits.push([r.hitAt, r.hitT]);
        if (r.done && t - r.endT > 25) continue;
        K.arrow(c, sub(r.p, mul(r.dir, 0.9)), r.dir);
        if (r.phase === 1) { sliders.push(r.p); if (c.glow()) c.glowAt(r.p, 0.6, SEAM, 0.6); }
      }
      // the aurora: arrows ripple it; the blast ripples it wide and runs round the hem both ways
      const rip = ripples(t, hits, sliders, { speed: 0.35, width: 1.2, life: 50, slide: 1.6 }), bt = t - blastT;
      const boost = (p) => {
        let g = rip(p);
        if (bt > 0 && bt < 60) {
          const k = 1 - bt / 60;
          g += 2.2 * Math.exp(-(((dist(p, blast) - bt * 0.45) / 1.6) ** 2)) * k;
          if (p[1] < 2.5) { const arc = Math.abs(wrap(Math.atan2(p[2], p[0]) - blastAz)) * 11; g += 2 * Math.exp(-(((arc - bt * 0.7) / 2.2) ** 2)) * k * (1 - p[1] / 2.5); }
        }
        return g;
      };
      corona(c, P, 12, t, { shape, stretch: tail, rise: f, boost, n: 200, rayScale: 2.6, sharp: 3, rayMin: 0, lift: 0, hemWave: 0.025 });
      // the blast itself
      if (c.glow()) {
        const k = fade(t - blastT, 26, 0.5, 20);
        if (k > 0) { c.glowAt(blast, 3 + (t - blastT) * 0.15, HOT, k); c.glowAt(blast, 6, [1, 0.55, 0.25], 0.5 * k); }
      }
      if (c.solid() && t > blastT - 40 && t < blastT) {
        const crp = lerp([-17, 0, -6], [-10.5, 0, -2.6], smooth(blastT - 40, blastT - 8, t)), puff = smooth(blastT - 8, blastT, t);
        c.box(add(crp, [0, 0.55 + 0.1 * puff, 0]), 0.25 + 0.06 * puff, 0.4 + 0.06 * puff, 0.25 + 0.06 * puff, 0.3, 0, 0, [0.38, 0.62, 0.3], 1);
        c.box(add(crp, [0, 1.2 + 0.1 * puff, 0]), 0.26, 0.26, 0.26, 0.3, 0, 0, [0.45, 0.7, 0.35], 1);
      }
      K.chips(c, blast, [1, 0.3, 0], blastT, t, DIRT, 14, 77, 22, 0.3);
    },
  });

  // 10. Ribbons (core) -------------------------------------------------------------------------------------------
  /** A helix round a body from y0 to y1 above its feet: the path a coil of ribbon takes. */
  const helix = (at, y0, y1, r, turns, t, n = 44) => {
    const pts = [];
    for (let i = 0; i <= n; i++) { const s = i / n, a = s * turns * TAU + t * 0.05; pts.push([at[0] + Math.cos(a) * r, at[1] + y0 + (y1 - y0) * s, at[2] + Math.sin(a) * r]); }
    return pts;
  };
  const bez = (p0, p1, p2, k) => add(add(mul(p0, (1 - k) * (1 - k)), mul(p1, 2 * k * (1 - k))), mul(p2, k * k));
  scenes.push({
    id: 'ribbons', name: 'Ribbons', kind: 'Core move, Level 1', length: 96,
    cam: { target: [2.8, 1.2, 0], yaw: -Math.PI / 2 + 0.4, pitch: 0.16, dist: 8 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: bind the legs'], ['hold', 'Hold: hang it']] }],
    about: 'A ribbon of aurora. Aurora swings her hand overhead and lashes: the ribbon flies out in a loose S, its tip blazing, and cracks round the foe. Tap: it coils round the legs in a bright spiral and the foe is stuck where it stands, struggling, until the coil fades. Hold: the coil climbs the whole body and pins the arms; she lifts her hand and the foe rises, hung in the air on her ribbon and two more that rise out of the ground, until she lets go and it drops.',
    beats: [[0, 'She swings her hand up overhead'], [6, 'The lash: a ribbon of aurora flies out in a loose S, its tip blazing'], [11, 'It cracks round the knees: flash, ring and chips'], [12, 'It coils round the legs; the foe is stuck where it stands'], [26, 'The lash lets go; the coil holds'], [72, 'The coil fades and the foe walks on']],
    beatsHold: [[0, 'She swings her hand up overhead'], [6, 'The lash flies out, its tip blazing'], [11, 'It strikes the chest and coils up the whole body, pinning the arms'], [20, 'Two more ribbons rise out of the ground'], [22, 'She lifts her hand: the foe rises, hung on three ribbons (held drain)'], [76, 'She lets go: it drops']],
    beatsFor(opt) { return opt.v === 'hold' ? this.beatsHold : this.beats; },
    build: ['The lash and the coils are streamers (sheet) on a path; the coil\'s path is a helix round the foe, revealed from the feet up', 'The lash\'s tip and the bind share one landing tick (AuroraGeometry.lashLands), so the coil starts where the crack is', 'Hang: a held drain (OverexertionService.drain); the foe\'s height eases in, and the ribbons\' far ends follow it'],
    draw(c, t) {
      const hold = this.opt.v === 'hold', P = [0, 0, 0], whip = 11;
      const wind = smooth(0, 6, t), lash = smooth(6, 10, t), up2 = hold ? smooth(18, 30, t) * (1 - smooth(74, 78, t)) : 0;
      const pose = { raiseR: 0.2 + 2.4 * wind - 1.2 * lash + 0.9 * up2 - (hold ? 0 : 1.1 * smooth(30, 44, t)), raiseL: 0.2, spreadR: 0.15, spreadL: 0.2, lean: 0.12 * lash * (1 - smooth(14, 24, t)) };
      K.figure(c, 'hero', P, 0, pose);
      bodyLodes(c, P, t, 8, { R: 0.62 });
      const palm = K.hand(P, 0, pose, 1);
      // the foe walks in until the ribbon lands; then it is bound (and on a hold, hung in the air)
      const zx = 5.4 - Math.min(t, whip) * 0.05, drop = hold ? easeIn(smooth(76, 79, t)) : 0;
      const lift = hold ? easeOut(smooth(22, 36, t)) * (1 - drop) : 0;
      const Z = [zx, 1.35 * lift + 0.06 * Math.sin(t * 0.15) * lift, 0.2];
      const bound = t >= whip && (hold ? t < 79 : t < 80), walking = !bound;
      K.figure(c, 'zombie', Z, Math.PI, {
        raiseR: hold && bound ? 0.08 : 1.5, raiseL: hold && bound ? 0.08 : 1.45,
        legR: walking ? 0.45 * Math.sin(t * 0.4) : 0, legL: walking ? -0.45 * Math.sin(t * 0.4) : 0,
        lean: bound ? 0.14 * Math.sin(t * 0.5) : 0, hurt: fade(t - whip, 8, 0.5, 6) + fade(t - 79, 8, 0.5, 6),
      });
      // the lash: a ribbon in a loose S that pulls taut when it lands
      const tgt = add(Z, [-0.1, hold ? 1.05 : 0.42, 0]), n = 30, reveal = smooth(6, whip, t), taut = smooth(whip, whip + 4, t);
      const letGo = hold ? smooth(76, 80, t) : smooth(26, 40, t);
      const path = [];
      for (let i = 0; i <= n; i++) {
        const s = i / n, loose = 1 - taut;
        path.push(add(lerp(palm, tgt, s), [0, (1.3 * Math.sin(Math.PI * s) + 0.25 * Math.sin(s * TAU * 1.5 - t * 0.6)) * loose, 0.45 * Math.sin(s * TAU - t * 0.5) * loose]));
      }
      const tip = path[Math.round(reveal * n)];
      if (reveal > 0 && letGo < 1) streamer(c, path, UP, s => 0.34 + 0.1 * Math.sin(s * 9 - t * 0.3), t, { reveal: reveal * (1 - letGo), rows: 4, flow: 0.25, bands: 4, seed: 2, rayMin: 0.5, boost: p => (t < whip + 2 ? 1.3 * Math.exp(-((dist(p, tip) / 0.6) ** 2)) : 0) + 0.35 * taut });
      if (c.glow() && t < whip) c.glowAt(tip, 0.5, SEAM, 0.8 * reveal);
      // the coil, from the feet up
      if (t >= whip) {
        const wrap = smooth(whip, whip + (hold ? 12 : 8), t), gone = hold ? smooth(76, 80, t) : smooth(70, 82, t);
        streamer(c, helix(Z, 0.06, hold ? 1.95 : 0.7, 0.36, hold ? 5 : 2.6, t), UP, 0.15, t, { reveal: wrap, rows: 3, open: 0, flow: 0.3, bands: 5, alpha: 1 - gone, seed: 5, rayMin: 0.55, boost: () => 0.6 * fade(t - whip, 18, 1, 10) });
        hit(c, tgt, [-1, 0, 0], whip, t, 0.8, 4);
      }
      // hung on two more ribbons that rise out of the ground
      if (hold && t > 18) for (const side of [1, -1]) {
        const foot = [zx + 0.3, 0.02, 0.2 + side * 1.7], top = add(Z, [0, 0.9, 0]), pts = [];
        for (let i = 0; i <= 20; i++) { const s = i / 20; pts.push(add(lerp(foot, top, s), [0, 0, -side * 0.35 * Math.sin(Math.PI * s)])); }
        streamer(c, pts, [0.7, 0.7, 0], 0.32, t, { reveal: smooth(18, 28, t), rows: 4, flow: 0.15, alpha: 1 - smooth(75, 78, t), seed: side + 7, rayMin: 0.4 });
      }
      if (hold) { hit(c, [zx, 0.05, 0.2], UP, 79, t, 1, 9); K.chips(c, [zx, 0.05, 0.2], UP, 79, t, DIRT, 10, 31, 16, 0.2); }
      if (c.glow()) c.glowAt(palm, 0.45, GREEN, 0.4 * (reveal * (1 - letGo)));
    },
  });

  // 11. Lode Volley (core) --------------------------------------------------------------------------------------
  const ringSlot = (i, t, R = 0.62) => { const az = i / 8 * TAU + t * 0.02; return [Math.cos(az) * R, 1.02 + 0.05 * Math.sin(t * 0.08 + i * 1.7), Math.sin(az) * R]; };
  scenes.push({
    id: 'volley', name: 'Lode Volley', kind: 'Core move, Level 3', length: 84,
    cam: { target: [3.6, 1.5, 0], yaw: -Math.PI / 2 + 0.45, pitch: 0.24, dist: 11 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: three blades'], ['hold', 'Hold: the grinding orbit']] }],
    about: 'Tap: three Lodes leave the ring for her palm and she flings them as spinning blades, each on its own curve, trailing a streamer of aurora. Each strikes its foe (flash, ring, chips), then curves high and wide and flies home, snapping back into the ring: a miss costs nothing, and the way home can hit too. Hold: the Lodes leave the waist and whirl round her as blades in two rings turning opposite ways, their streamers making two bands of aurora; whatever reaches in is ground at, with sparks each time a blade passes, and then thrown back.',
    beats: [[0, 'Three Lodes leave the ring for her palm'], [6, 'She flings them: three spinning blades, each on its own curve'], [14, 'They strike, one after another'], [15, 'They curve high and wide and come home'], [28, 'Each snaps back into the ring']],
    beatsHold: [[0, 'The Lodes leave the waist ring'], [10, 'They whirl round her as blades in two rings, turning opposite ways'], [30, 'A zombie reaches in: sparks each time a blade passes'], [42, 'It is thrown back'], [70, 'She lets go; the Lodes settle back into the ring']],
    beatsFor(opt) { return opt.v === 'hold' ? this.beatsHold : this.beats; },
    build: ['One path function per Lode (out, strike, home) that the server also runs, so the way home hits what the drawing shows it passing', 'Blades: the Lode spindle turned about its flight line; tails are streamers through its last few positions', 'Hold: a held drain; each blade pass is a hit at the touch point, at most one per blade per pass'],
    draw(c, t) { return this.opt.v === 'hold' ? this.orbit(c, t) : this.blades(c, t); },
    blades(c, t) {
      const P = [0, 0, 0], throwT = 6;
      const poseAt = tt => { const sw = smooth(0, 6, tt), fl = smooth(6, 9, tt); return { raiseR: 1.3 * sw + 0.2 - 0.6 * smooth(16, 28, tt), raiseL: 0.15, spreadR: 0.9 * sw - 1.6 * fl * (1 - smooth(16, 28, tt)), spreadL: 0.15, lean: 0.1 * fl * (1 - smooth(14, 22, tt)) }; };
      K.figure(c, 'hero', P, 0, poseAt(t));
      const foes = [[7, -1.7], [7.6, 0.2], [7, 2]];
      const hitT = i => 14 + i * 0.8, homeT = i => 28 + i * 1.5;
      const posAt = (i, tt) => {
        const [fx, fz] = foes[i], chest = [fx - 0.25, 1.2, fz], palm = K.hand(P, 0, poseAt(Math.min(tt, throwT)), 1);
        const fan = add(palm, [0.15, 0.1 * (i - 1), 0.18 * (i - 1)]);
        if (tt < throwT) return lerp(ringSlot(i, tt), fan, smooth(1 + i * 0.6, 5, tt));
        if (tt < hitT(i)) return bez(fan, [fx * 0.5, 1.9 + 0.3 * i, fz * 0.4 + (i - 1) * 1.6], chest, (tt - throwT) / (hitT(i) - throwT));
        if (tt < homeT(i)) return bez(chest, [fx * 0.55, 3.4, fz * 1.4 + (i - 1) * 2.2], ringSlot(i, tt), smooth(hitT(i), homeT(i), tt));
        return ringSlot(i, tt);
      };
      bodyLodes(c, P, t, 8, { R: 0.62, skip: i => i < 3 });
      foes.forEach(([fx, fz], i) => {
        const h = hitT(i), Z = [fx + 0.7 * easeOut(smooth(h, h + 8, t)), 0, fz];
        K.figure(c, 'zombie', Z, Math.PI, { raiseR: 1.5, raiseL: 1.45, lean: -0.3 * fade(t - h, 14, 1, 10), hurt: fade(t - h, 8, 0.5, 6), legR: 0.4 * Math.sin(t * 0.4 + i), legL: -0.4 * Math.sin(t * 0.4 + i) });
        const at = posAt(i, t), flying = t > throwT && t < homeT(i);
        const v = sub(posAt(i, t + 0.3), at);
        const d = flying && len(v) > 1e-4 ? on([0, 0, 0], basis(v), t * 1.2 + i * 2, 1) : (t < throwT ? lerp(UP, [1, 0, 0], smooth(1, 5, t)) : UP);
        lode(c, at, d, { size: flying ? 0.55 : 0.34, twist: i });
        if (flying) {
          const tail = [];
          for (let j = 0; j <= 10; j++) tail.push(posAt(i, Math.max(throwT, t - j * 0.45)));
          streamer(c, tail, UP, 0.3, t, { fadeTail: true, open: 0, rows: 3, alpha: 0.95, seed: i + 4, rayMin: 0.5, boost: p => 0.8 * Math.exp(-((dist(p, at) / 0.4) ** 2)) });
          if (c.glow()) c.glowAt(at, 0.4, TEAL, 0.5);
        }
        hit(c, [fx - 0.25, 1.2, fz], [-1, 0, 0], h, t, 0.9, i + 3);
        if (c.glow()) { const f = fade(t - homeT(i), 10, 0.5, 8); c.glowAt(ringSlot(i, t), 0.4, SEAM, f); c.glowAt(ringSlot(i, t), 0.9, GREEN, 0.3 * f); }
      });
    },
    orbit(c, t) {
      const P = [0, 0, 0], spin = smooth(0, 10, t) * (1 - smooth(68, 80, t));
      K.figure(c, 'hero', P, 0, { raiseR: 0.2 + 0.6 * spin, raiseL: 0.2 + 0.6 * spin, spreadR: 0.15 + 0.9 * spin, spreadL: 0.15 + 0.9 * spin, headPitch: 0.1 * spin });
      const R = 0.62 + 0.5 * spin, heights = [0.78, 1.32], contact = smooth(28, 30, t) * (1 - smooth(41, 43, t));
      let phase = 0;
      for (let tt = 0; tt < t; tt += 0.5) phase += 0.5 * 0.3 * smooth(0, 10, tt) * (1 - smooth(68, 80, tt));
      const angleOf = i => i / 8 * TAU + (i % 2 ? -1 : 1) * (t * 0.02 + phase);
      for (let i = 0; i < 8; i++) {
        const ring = i % 2, sgn = ring ? -1 : 1, a = angleOf(i);
        const y = 1.02 + (heights[ring] - 1.02) * spin;
        const at = [Math.cos(a) * R, y, Math.sin(a) * R], tan = mul([-Math.sin(a), 0, Math.cos(a)], sgn);
        lode(c, at, lerp(UP, tan, spin), { size: 0.34 + 0.2 * spin, twist: i });
        if (spin > 0.05) {
          const tail = [];
          for (let j = 0; j <= 12; j++) { const b = a - sgn * j * 0.07; tail.push([Math.cos(b) * R, y - 0.08, Math.sin(b) * R]); }
          streamer(c, tail, UP, 0.26, t, { fadeTail: true, open: 0, rows: 3, alpha: spin, seed: i, rayMin: 0.5, boost: p => 0.7 * Math.exp(-((dist(p, at) / 0.3) ** 2)) });
        }
      }
      // a zombie reaches in, is ground at, and is thrown back
      const zx = 4.6 - 2.75 * smooth(8, 30, t) + 3.2 * easeOut(smooth(42, 54, t));
      K.figure(c, 'zombie', [zx, 0, 0.05], Math.PI, { raiseR: 1.5, raiseL: 1.45, lean: -0.35 * fade(t - 42, 16, 1, 10), legR: 0.4 * Math.sin(t * 0.4) * (1 - contact), legL: -0.4 * Math.sin(t * 0.4) * (1 - contact), hurt: contact * (0.5 + 0.5 * Math.sin(t * 1.5)) + fade(t - 42, 8, 0.5, 6) });
      [30, 33, 36, 39, 42].forEach((tk, k) => hit(c, [R + 0.02, heights[k % 2], 0.05], [1, 0, 0], tk, t, k === 4 ? 1.1 : 0.55, k + 50));
      if (c.glow() && contact > 0) for (const h of heights) c.glowAt([R + 0.02, h, 0.05], 0.4, SEAM, 0.6 * contact);
    },
  });

  // 12. Repulse (core) ------------------------------------------------------------------------------------------
  const foesR = [[2.6, 0.5], [3.1, 2.4], [5.8, 4.0], [7.2, 5.4], [6.4, 1.6]];
  const ingotsR = [[2.0, 3.3], [2.3, 5.0], [1.8, 1.4]];
  scenes.push({
    id: 'repulse', name: 'Repulse', kind: 'Core move, Level 6', length: 90,
    cam: { target: [0, 1.4, 0], yaw: -Math.PI / 2 + 0.5, pitch: 0.36, dist: 21 },
    options: [{ key: 'v', label: 'Press', start: 0, values: [['tap', 'Tap: a burst'], ['hold', 'Hold: charge it']] }],
    about: 'Tap: compass needles at the edge of its reach flick outward, Aurora throws her arms out, and a wave of aurora bursts outward along the ground, leaning out as it goes. Everything it reaches is thrown back and up: foes tumble, loose iron flies further, and an arrow in flight turns aside where it meets the wave. Hold: she crosses her arms and gathers it, the Lodes drawing in and a band of aurora at her waist filling while a ring of needles farther out swings outward; then two waves, taller and farther, that throw the whole crowd.',
    beats: [[0, 'Needles at the edge of its reach flick outward (the telegraph)'], [6, 'Arms out: a wave of aurora bursts outward'], [8, 'The near foes are thrown back and up; loose iron flies further'], [10, 'An arrow meets the wave and turns aside'], [16, 'The wave fades at the edge of its reach; the far foes are untouched']],
    beatsHold: [[0, 'She crosses her arms: the band at her waist fills, the Lodes draw in'], [4, 'Needles far out swing outward, one by one (the telegraph)'], [34, 'Released: two waves, taller and farther'], [36, 'Every foe in reach is thrown; loose iron flies'], [39, 'The arrow turns aside']],
    beatsFor(opt) { return opt.v === 'hold' ? this.beatsHold : this.beats; },
    build: ['The wave\'s radius is one function of time (AuroraGeometry.repulse), read by the server to throw each thing as the wave reaches it', 'Needles at the reach are the telegraph, as in Scrapstorm and Pole Shift', 'The wave is an oval (sheet) that grows outward, leaning out a fixed distance, its height shrinking as it goes'],
    draw(c, t) {
      const charged = this.opt.v === 'hold', P = [0, 0, 0];
      const fireT = charged ? 34 : 6, speed = charged ? 0.7 : 0.6, far = charged ? 10.5 : 4.8;
      const charge = charged ? smooth(0, 30, t) * (1 - smooth(fireT, fireT + 2, t)) : 0;
      const burst = smooth(fireT - 2, fireT + 2, t) * (1 - smooth(fireT + 16, fireT + 30, t));
      const arms = { raiseR: 0.4 + 0.8 * burst + 0.5 * charge, spreadR: 1.4 * burst - 0.7 * charge };
      K.figure(c, 'hero', P, 0, { raiseR: arms.raiseR, raiseL: arms.raiseR, spreadR: arms.spreadR, spreadL: arms.spreadR, lean: 0.15 * charge, headPitch: -0.15 * burst });
      bodyLodes(c, P, t, 8, { R: 0.62 - 0.2 * charge + 0.45 * burst });
      if (charged && t < fireT + 1) oval(c, [0, 0.85, 0], 0.95, 0.3, t, { n: 36, arc: smooth(0, 30, t), start: -Math.PI / 2, alpha: 0.95, rows: 3, seed: 6, flare: 0.05, wobble: 0.03 });
      // the telegraph: needles at the edge of its reach swing to point outward, then settle back
      const nN = charged ? 28 : 16;
      for (let k = 0; k < nN; k++) {
        const a = k / nN * TAU, at = flat(far, a), s0 = charged ? 3 + k * 0.9 : 0.5 + k * 0.2;
        const turn = smooth(s0, s0 + (charged ? 5 : 2.5), t) * (1 - smooth(fireT + far / speed + 8, fireT + far / speed + 16, t));
        needle(c, at, lerpAng(-Math.PI / 2, a, turn), charged ? 0.5 : 0.4, { lit: 0.4 + 0.6 * turn });
      }
      // the wave (two on a charged burst), and a flash where it starts
      for (const [w, a0] of charged ? [[0, 1], [3, 0.6]] : [[0, 1]]) {
        const r = (t - fireT - w) * speed;
        if (r > 0.2 && r < far) oval(c, [0, 0.02, 0], r, (charged ? 2.4 : 1.5) * (1 - 0.55 * r / far) * (w ? 0.7 : 1), t, { n: 80, alpha: a0 * (1 - smooth(far * 0.75, far, r)), rows: 6, seed: 3 + w, flare: 0.7 / Math.max(1, r), boost: () => 0.45, rayMin: 0.4, wobble: 0.05 });
      }
      if (c.glow()) { const f = fade(t - fireT, 12, 0.5, 9); c.glowAt([0, 1, 0], charged ? 3.2 : 2.2, SEAM, f); c.glowAt([0, 0.1, 0], charged ? 5 : 3.4, GREEN, 0.4 * f); }
      // everything the wave reaches is thrown back; iron flies further
      foesR.forEach(([r0, a], i) => {
        const tr = fireT + r0 / speed, thrown = r0 < far && t > tr, k = thrown ? easeOut(clamp((t - tr) / 16, 0, 1)) : 0;
        const pos = flat(r0 + (charged ? 5.5 : 3.5) * k, a, (charged ? 1.6 : 1.1) * Math.sin(Math.PI * k));
        K.figure(c, 'zombie', pos, a + Math.PI, { raiseR: 1.5, raiseL: 1.45, tumble: -1.3 * k * (1 - smooth(0.85, 1, k)), hurt: thrown ? fade(t - tr, 8, 0.5, 6) : 0, legR: thrown ? 0 : 0.4 * Math.sin(t * 0.4 + i), legL: thrown ? 0 : -0.4 * Math.sin(t * 0.4 + i), armour: { helmet: i % 2 === 0 } });
        if (r0 < far) hit(c, flat(r0 - 0.3, a, 1.1), [-Math.cos(a), 0, -Math.sin(a)], tr, t, 0.8, i + 60);
      });
      ingotsR.forEach(([r0, a], i) => {
        const tr = fireT + r0 / speed, k = t > tr ? easeOut(clamp((t - tr) / 18, 0, 1)) : 0;
        drawThing(c, 'ingot', flat(r0 + (charged ? 9 : 6) * k, a, 0.06 + 0.7 * Math.sin(Math.PI * k)), a + k * 9, i);
        if (c.glow() && k > 0 && k < 1) c.glowAt(flat(r0 + (charged ? 9 : 6) * k, a, 0.06 + 0.7 * Math.sin(Math.PI * k)), 0.3, SEAM, 0.5 * (1 - k));
      });
      // an arrow meets the wave and turns aside
      const S = [-11, 0, 3], from = add(S, [0.4, 1.45, -0.1]), to = [0, 1.2, 0], d0 = norm(sub(to, from)), D = dist(from, to);
      const rm = charged ? 3.5 : 2.4, tm = fireT + rm / speed, t0 = tm - (D - rm) / 1.2;
      K.figure(c, 'skeleton', S, Math.atan2(-S[2], -S[0]), { raiseL: 1.5, raiseR: 1.35 });
      if (t > t0 && t < tm + 22) {
        const pm = add(from, mul(d0, D - rm));
        let p, dir;
        if (t < tm) { p = add(from, mul(d0, 1.2 * (t - t0))); dir = d0; }
        else {
          const k = t - tm, side = norm(cross(UP, d0)), turn = smooth(0, 4, k);
          dir = norm(add(mul(d0, 1.2 * (1 - turn) + 0.5 * turn), add(mul(side, turn), [0, (0.35 - 0.024 * k) * turn, 0])));
          p = add(pm, add(mul(d0, k * (1.2 * (1 - turn) + 0.5 * turn)), add(mul(side, k * turn), [0, (0.35 * k - 0.012 * k * k) * turn, 0])));
        }
        K.arrow(c, sub(p, mul(dir, 0.9)), dir);
        if (c.glow()) c.glowAt(pm, 0.7, SEAM, fade(t - tm, 12, 0.5, 9));
      }
    },
  });

  // ---------------------------------------------------------------- Field Surf: getting around (every Aurora, Level 6; flight at 20)
  const surfGround = x => smooth(2.2, 2.8, x) * (1 - smooth(4.2, 4.8, x));
  /** How far along the board is at tick t: steady, then (on the ground) easing to a stop after she steps off at 70. */
  function surfX(t, fly) {
    const go = 16, v = fly ? 0.17 : 0.26;
    if (t < go) return -7;
    if (fly || t < 66) return -7 + v * (t - go);
    const tau = Math.min(t - 66, 8);
    return -7 + v * 50 + v * tau - v * tau * tau / 16;
  }
  /** Where the board is at tick t: on the ground it follows the step and weaves; flying, it climbs and banks. */
  function surfAt(t, fly) {
    const x = surfX(t, fly), z = 0.9 * Math.sin(x * 0.4) * smooth(-7, -4.5, x);
    const lift = fly ? 4.2 * smooth(-3, 4, x) + 0.4 * Math.sin(x * 0.6) * smooth(1, 4, x) : 0;
    return [x, 0.32 + (fly ? 0 : surfGround(x)) + lift + (t < 16 ? 0 : 0.05 * Math.sin(t * 0.3)), z];
  }
  scenes.push({
    id: 'fieldsurf', name: 'Field Surf', kind: 'Getting around, every Aurora: Level 6, flight at 20', length: 110,
    cam: { target: [-0.6, 1.5, 0], yaw: -Math.PI / 2 + 0.42, pitch: 0.2, dist: 14 },
    options: [{ key: 'v', label: 'Level', start: 0, values: [['surf', '6: surf'], ['fly', '20: it flies']] }],
    stage(c) {
      if (c.soft()) c.quad([-2.5, 0.03, -3], [0.5, 0.03, -3], [0.5, 0.03, 3], [-2.5, 0.03, 3], [0.12, 0.3, 0.62], 0.8, 0.8, 0.8, 0.8);
      if (c.solid()) for (const x of [3, 4]) for (let z = -2; z < 2; z++) c.box([x, 0.5, z + 0.5], 0.5, 0.5, 0.5, 0, 0, 0, STONE, 1);
    },
    about: 'Every Aurora gets around on the field itself. Double-tap jump and eight of her Lodes slide down out of their ring and line up under her feet as a board, a raft of spindles with a skirt of aurora beneath it. She rides just above the ground, faster than sprinting, weaving, straight across water (the field doesn\'t care) and up and down a block without slowing, a low curtain of aurora rising behind her and fading. The Lodes on the board are out of her orbit, so she has fewer to throw. At Level 20 the board lifts: she climbs and flies on the field, slower and steadier than Sunborn\'s wings, the curtain hanging down behind her in the sky.',
    beats: [[0, 'Standing, Lodes in their ring'], [4, 'Double-tap jump: the Lodes slide down under her feet'], [14, 'A board of Lodes, a skirt of aurora under it'], [16, 'She rides the field, faster than sprinting'], [33, 'Straight across the water'], [51, 'Up the step and down again without slowing'], [66, 'She steps off; the Lodes fly back to their ring']],
    beatsFly: [[0, 'Standing, Lodes in their ring'], [4, 'The Lodes slide down into a board'], [16, 'She rides low at first'], [40, 'The board lifts: she climbs on the field'], [78, 'Flying, slow and steady, the curtain hanging behind her']],
    beatsFor(opt) { return opt.v === 'fly' ? this.beatsFly : this.beats; },
    build: ['The board is the Lodes themselves: the orbit count drops by the eight on the board while riding, and they fly back when she steps off', 'Riding is a movement state on the server (SpeedService.swept for each step), with a held drain read lower over iron', 'The wake is a streamer along the last few blocks of the path, rising behind her on the ground and hanging down in flight'],
    draw(c, t) {
      const fly = this.opt.v === 'fly', go = 16, off = fly ? 1e9 : 66;
      const B = surfAt(t, fly), ahead = surfAt(t + 1, fly), f0 = sub(ahead, B), f = norm([f0[0], 0, f0[2]]);
      const s = [-f[2], 0, f[0]], yaw = t < go ? 0 : Math.atan2(f[2], f[0]);
      const ride = smooth(go - 2, go, t) * (1 - smooth(off, off + 6, t)), form = smooth(4, 14, t) * (1 - smooth(off + 2, off + 14, t));
      const climbing = fly ? smooth(40, 48, t) * (1 - smooth(72, 80, t)) : 0;
      const feet = t < 4 ? [-7, 0, 0] : t >= off + 6 ? [B[0], surfGround(B[0]), B[2]] : add(B, [0, 0.08 * form, 0]);
      const hop = t < 4 ? 0 : t < 8 ? 0.45 * Math.sin(Math.PI * (t - 4) / 4) : 0;
      const P = add(feet, [0, hop, 0]);
      const pose = { lean: 0.35 * ride + 0.2 * climbing, legR: 0.4 * ride, legL: -0.35 * ride, spreadR: 0.75 * ride, spreadL: 0.95 * ride, raiseR: 0.35 * ride + 0.4 * climbing, raiseL: 0.2 * ride };
      K.figure(c, 'hero', P, yaw, pose);
      const n = 10, boardN = 8;
      // the Lodes slide down out of their ring into board slots, and fly home when she steps off
      bodyLodes(c, P, t, n, { R: 0.7, skip: i => i < boardN && form > 0.02 });
      for (let i = 0; i < boardN && form > 0.02; i++) {
        const az = i / n * TAU + t * 0.02, ring = [P[0] + Math.cos(az) * 0.7, P[1] + 1.02, P[2] + Math.sin(az) * 0.7];
        const pr = Math.floor(i / 2), sg = i % 2 ? 1 : -1, fw = -0.54 + 0.36 * pr;
        const slot = add(add(B, mul(f, fw)), mul(s, sg * 0.17 * (1 - 0.3 * Math.abs(fw) / 0.54)));
        const k = easeOut(clamp((t - 4 - i * 0.7) / 7, 0, 1)) * (1 - smooth(off + 2 + i * 0.6, off + 9 + i * 0.6, t));
        const mid = add(lerp(ring, slot, 0.5), [0, 0.5, 0]), p = lerp(lerp(ring, mid, k), lerp(mid, slot, k), k);
        lode(c, p, lerp([0.08 * Math.cos(az), 1, 0.08 * Math.sin(az)], f, k), { size: 0.34 + 0.24 * k, twist: i });
      }
      if (form > 0.05) {
        oval(c, add(B, [0, -0.04, 0]), 0.66, 0.42 + 0.5 * climbing, t, { up: [0, -1, 0], n: 28, rows: 3, flare: 0.12, alpha: form, seed: 4, wobble: 0.05 });
        if (c.glow()) { c.glowAt(add(B, [0, -0.1, 0]), 1.2, GREEN, 0.45 * form); c.glowAt(B, 0.5, SEAM, 0.35 * form); }
      }
      // the wake: a curtain along the last few blocks, rising behind her on the ground, hanging down in the sky
      if (t > go + 1) {
        const path = [];
        for (let j = 0; j <= 20; j++) { const tj = Math.max(go, t - j * 1.2); path.push(add(surfAt(tj, fly), [0, -0.12, 0])); }
        const high = fly ? clamp((B[1] - 1.5) / 4, 0, 1) : 0;
        streamer(c, path, high > 0.5 ? [0, -1, 0] : UP, k => (high > 0.5 ? 3 : 1.7) * Math.pow(1 - k, 0.6) * (0.35 + 0.65 * smooth(0, 0.12, k)), t, { alpha: ride, rows: 5, seed: 7 });
      }
      // the water answers: rings where the board skims it
      if (c.glow() && !fly) for (let k = 0; k < 7; k++) {
        const tk = 33 + k * 2, w = surfAt(tk, false), age = t - tk;
        if (age < 0 || age > 24) continue;
        c.ring([w[0], 0.05, w[2]], UP, 0.3 + age * 0.09, 0.12, 0, TAU, TEAL, 0.6 * (1 - age / 24));
      }
    },
  });

  // The order on the page: the body, the five core moves, then the rest.
  const order = ['body', 'pull', 'ribbons', 'volley', 'repulse', 'deflect', 'fieldsurf', 'rail', 'scrapstorm', 'poleshift', 'storm', 'evolutions', 'magnetosphere'];
  scenes.sort((a, b) => order.indexOf(a.id) - order.indexOf(b.id));

  window.SKETCHES = { power: 'Aurora', scenes };
}
