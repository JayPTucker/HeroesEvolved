// The effect sketchbook's kit: a JavaScript copy of the mod's set-piece Canvas
// (src/main/java/com/jayptucker/heroesevolved/client/effects/setpiece/Canvas.java), a blocky stage and figures.
//
// The primitives keep the Java names, arguments and meaning, and a frame is drawn in the same three passes
// (SOLID: lit and opaque; SOFT: ordinary transparency; GLOW: additive light), so a sketch's drawing code ports to
// <Power>Art nearly line for line. Positions are in blocks, colours are [r, g, b] from 0 to 1, time is game ticks
// (20 a second). Shapes the Java Canvas does not have yet are marked NEW where they are defined.
'use strict';
const K = (() => {
  // ---------------------------------------------------------------- vectors ([x, y, z] arrays)
  const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
  const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
  const mul = (a, k) => [a[0] * k, a[1] * k, a[2] * k];
  const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const len = a => Math.hypot(a[0], a[1], a[2]);
  const norm = a => { const l = len(a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };
  const lerp = (a, b, k) => [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k];
  const dist = (a, b) => len(sub(a, b));
  const UP = [0, 1, 0];
  const clamp = (x, a, b) => Math.min(b, Math.max(a, x));
  const mixc = (a, b, k) => [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k];
  const rgb = hex => [(hex >> 16 & 255) / 255, (hex >> 8 & 255) / 255, (hex & 255) / 255];
  const TAU = Math.PI * 2;

  /** Canvas.hash: a repeatable random number from 0 to 1. */
  const hash = (seed, i) => {
    let h = (Math.imul(seed | 0, 374761393) + Math.imul(i | 0, 668265263)) | 0;
    h = Math.imul(h ^ (h >>> 13), 1274126177);
    return ((h ^ (h >>> 16)) & 0xFFFF) / 65535;
  };
  /** Canvas.smooth and Canvas.fade. */
  const smooth = (a, b, x) => { const k = clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); };
  const fade = (age, life, inn, out) => clamp(age / Math.max(inn, 1e-3), 0, 1) * clamp((life - age) / Math.max(out, 1e-3), 0, 1);
  const easeOut = k => 1 - (1 - clamp(k, 0, 1)) ** 3;
  const easeIn = k => clamp(k, 0, 1) ** 3;

  /** Two directions across the plane whose normal is axis (Canvas.basis). */
  const basis = axis => {
    const n = norm(axis);
    let u = Math.abs(n[1]) > 0.9 ? cross([1, 0, 0], n) : cross([0, 1, 0], n);
    u = norm(u);
    return [u, norm(cross(n, u))];
  };
  const on = (at, b, angle, r) => {
    const cs = Math.cos(angle) * r, sn = Math.sin(angle) * r;
    return [at[0] + b[0][0] * cs + b[1][0] * sn, at[1] + b[0][1] * cs + b[1][1] * sn, at[2] + b[0][2] * cs + b[1][2] * sn];
  };

  // ---------------------------------------------------------------- rotation matrices (row-major 3x3)
  const rotX = a => { const c = Math.cos(a), s = Math.sin(a); return [1, 0, 0, 0, c, -s, 0, s, c]; };
  const rotY = a => { const c = Math.cos(a), s = Math.sin(a); return [c, 0, s, 0, 1, 0, -s, 0, c]; };
  const rotZ = a => { const c = Math.cos(a), s = Math.sin(a); return [c, -s, 0, s, c, 0, 0, 0, 1]; };
  const mm = (A, B) => {
    const r = new Array(9);
    for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) r[i * 3 + j] = A[i * 3] * B[j] + A[i * 3 + 1] * B[3 + j] + A[i * 3 + 2] * B[6 + j];
    return r;
  };
  const mv = (M, v) => [M[0] * v[0] + M[1] * v[1] + M[2] * v[2], M[3] * v[0] + M[4] * v[1] + M[5] * v[2], M[6] * v[0] + M[7] * v[1] + M[8] * v[2]];
  const I3 = [1, 0, 0, 0, 1, 0, 0, 0, 1];
  /** A rotation that turns +x to point along dir (for arrows, slugs and other things that fly). */
  const along = dir => {
    const f = norm(dir);
    let s = cross(f, UP);
    if (len(s) < 1e-4) s = [0, 0, 1];
    s = norm(s);
    const u = cross(s, f);
    return [f[0], u[0], s[0], f[1], u[1], s[1], f[2], u[2], s[2]];
  };

  // ---------------------------------------------------------------- vertex buffers
  class Buf {
    constructor() { this.a = new Float32Array(7 * 4096); this.n = 0; }
    push(x, y, z, r, g, b, al) {
      if (this.n + 7 > this.a.length) { const b2 = new Float32Array(this.a.length * 2); b2.set(this.a); this.a = b2; }
      const a = this.a; let i = this.n;
      a[i++] = x; a[i++] = y; a[i++] = z; a[i++] = r; a[i++] = g; a[i++] = b; a[i++] = al < 0 ? 0 : al > 1 ? 1 : al;
      this.n = i;
    }
  }

  // ---------------------------------------------------------------- the Canvas
  const LX = 0.36, LY = 0.84, LZ = 0.41;
  class Canvas {
    constructor() {
      this.pass = 'solid';
      this.out = { solid: new Buf(), soft: new Buf(), glow: new Buf() };
      this.cam = [0, 0, 0];
      this.daylight = 0.45;
      this.t = 0;
      /** NEW: openings onto a scene's other land, pushed in the solid pass ({ fan, at, n, off, cover }; see Renderer.window). */
      this.windows = [];
      this.hasLand = false;
      this.inLand = false;
    }
    solid() { return this.pass === 'solid'; }
    soft() { return this.pass === 'soft'; }
    /** As in Java: glow() asks whether this is the glow pass; glow(at, radius, c, alpha) draws a glow. */
    glow(...args) { return args.length ? this.glowAt(...args) : this.pass === 'glow'; }
    camera() { return this.cam; }
    time() { return this.t; }

    /** base lit from above by the sun and the sky, for faces with this normal (Canvas.lit). */
    lit(nx, ny, nz, base) {
      const sun = Math.max(0, nx * LX + ny * LY + nz * LZ);
      const k = 0.22 + 0.28 * this.daylight + 0.55 * this.daylight * sun + 0.08 * Math.max(0, -ny);
      return [clamp(base[0] * k, 0, 1), clamp(base[1] * k, 0, 1), clamp(base[2] * k, 0, 1)];
    }
    v(p, c, a) { this.out[this.pass].push(p[0] - this.cam[0], p[1] - this.cam[1], p[2] - this.cam[2], c[0], c[1], c[2], a); }
    tri(a, b, d, col, aa, ab, ad) { this.v(a, col, aa); this.v(b, col, ab); this.v(d, col, ad); }
    quad(p0, p1, p2, p3, c, a0, a1, a2, a3) {
      this.v(p0, c, a0); this.v(p1, c, a1); this.v(p2, c, a2);
      this.v(p0, c, a0); this.v(p2, c, a2); this.v(p3, c, a3);
    }

    // ---- light
    /** A disc of light facing the camera, bright in the middle and fading to nothing at its rim. */
    glowAt(at, radius, c, alpha) {
      if (alpha <= 0.003 || radius <= 0) return;
      const d = norm(sub(this.cam, at));
      let u = Math.abs(d[1]) > 0.95 ? [1, 0, 0] : [0, 1, 0];
      const a = norm(cross(u, d)), b = cross(d, a);
      const sides = radius > 3 ? 24 : 12;
      for (let i = 0; i < sides; i++) {
        const a0 = i * TAU / sides, a1 = (i + 1) * TAU / sides;
        this.v(at, c, alpha);
        this.v(add(at, add(mul(a, Math.cos(a0) * radius), mul(b, Math.sin(a0) * radius))), c, 0);
        this.v(add(at, add(mul(a, Math.cos(a1) * radius), mul(b, Math.sin(a1) * radius))), c, 0);
      }
    }

    // ---- ribbons (camera-facing soft bands, bright along the line, fading at the edges)
    /** Canvas.ribbon(Vec3[] points, float[] width, c, float[] alpha). */
    ribbonW(pts, width, c, alpha) {
      const n = pts.length;
      if (n < 2) return;
      const L = new Array(n), R = new Array(n);
      for (let i = 0; i < n; i++) {
        const a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
        const t = sub(pts[b], pts[a]), vv = sub(pts[i], this.cam);
        let s = cross(t, vv), l = len(s);
        if (l < 1e-6) { s = [1, 0, 0]; l = 1; }
        const w = width[i] / l;
        L[i] = sub(pts[i], mul(s, w)); R[i] = add(pts[i], mul(s, w));
      }
      for (let i = 0; i + 1 < n; i++) {
        if (alpha[i] <= 0.003 && alpha[i + 1] <= 0.003) continue;
        const j = i + 1;
        this.quad(L[i], pts[i], pts[j], L[j], c, 0, alpha[i], alpha[j], 0);
        this.quad(pts[i], R[i], R[j], pts[j], c, alpha[i], 0, 0, alpha[j]);
      }
    }
    /** Canvas.ribbon(Vec3[] points, float width, c, from, to): even width, alpha from -> to. */
    ribbon(pts, width, c, from, to) {
      const n = pts.length, w = new Array(n).fill(width), a = new Array(n);
      for (let i = 0; i < n; i++) a[i] = from + (to - from) * (n === 1 ? 0 : i / (n - 1));
      this.ribbonW(pts, w, c, a);
    }
    line(a, b, width, c, alphaA, alphaB) { this.ribbon([a, b], width, c, alphaA, alphaB); }
    /** A jagged bolt from a to b; the same seed gives the same bolt. */
    bolt(a, b, seed, jitter, width, c, alpha) {
      const segments = Math.max(4, Math.floor(dist(a, b) * 2)), d = sub(b, a);
      let side = cross(d, UP); if (len(side) < 1e-6) side = [1, 0, 0]; side = norm(side);
      const up = norm(cross(side, d)), pts = [];
      for (let i = 0; i <= segments; i++) {
        const k = i / segments, taper = Math.sin(k * Math.PI);
        const ox = (hash(seed, i * 2) - 0.5) * 2 * jitter * taper, oy = (hash(seed, i * 2 + 1) - 0.5) * 2 * jitter * taper;
        pts.push(add(add(add(a, mul(d, k)), mul(side, ox)), mul(up, oy)));
      }
      this.ribbon(pts, width * 3, c, alpha * 0.35, alpha * 0.35);
      this.ribbon(pts, width, [Math.min(1, c[0] + 0.5), Math.min(1, c[1] + 0.5), Math.min(1, c[2] + 0.5)], alpha, alpha);
    }
    /** A spiral of turns round an upright axis from base, between two radii, as a ribbon. */
    helix(base, height, r0, r1, turns, phase, width, c, alpha, steps) {
      const pts = [], w = [], a = [];
      for (let i = 0; i <= steps; i++) {
        const k = i / steps, ang = phase + k * turns * TAU, r = r0 + (r1 - r0) * k;
        pts.push([base[0] + Math.cos(ang) * r, base[1] + k * height, base[2] + Math.sin(ang) * r]);
        a.push(alpha * Math.sin(k * Math.PI)); w.push(width);
      }
      this.ribbonW(pts, w, c, a);
    }

    // ---- flat shapes
    /** A soft band round a circle in the plane across axis, from one angle to another. */
    ring(at, axis, radius, width, from, to, c, alpha) {
      if (alpha <= 0.003 || radius <= 0) return;
      const b = basis(axis);
      const n = Math.max(6, Math.ceil(Math.abs(to - from) / TAU * Math.min(96, 24 + radius * 6)));
      const inn = Math.max(0, radius - width), outR = radius + width;
      for (let i = 0; i < n; i++) {
        const a0 = from + (to - from) * i / n, a1 = from + (to - from) * (i + 1) / n;
        const i0 = on(at, b, a0, inn), m0 = on(at, b, a0, radius), o0 = on(at, b, a0, outR);
        const i1 = on(at, b, a1, inn), m1 = on(at, b, a1, radius), o1 = on(at, b, a1, outR);
        this.quad(i0, m0, m1, i1, c, 0, alpha, alpha, 0);
        this.quad(m0, o0, o1, m1, c, alpha, 0, 0, alpha);
      }
    }
    ringUp(at, radius, width, c, alpha) { this.ring(at, UP, radius, width, 0, TAU, c, alpha); }
    /** A filled disc across axis: centre alpha in the middle to edge at the rim. */
    disc(at, axis, radius, c, centre, edge) {
      if (Math.max(centre, edge) <= 0.003 || radius <= 0) return;
      const b = basis(axis), n = 32;
      for (let i = 0; i < n; i++) {
        this.v(at, c, centre);
        this.v(on(at, b, i * TAU / n, radius), c, edge);
        this.v(on(at, b, (i + 1) * TAU / n, radius), c, edge);
      }
    }
    /** A soft radial bar on a plane: along angle from radius r0 to r1. */
    spoke(at, axis, angle, r0, r1, width, c, alpha) {
      const b = basis(axis);
      this.line(on(at, b, angle, r0), on(at, b, angle, r1), width, c, alpha, alpha);
    }

    // ---- shells
    /** A see-through shell, brightest at its rim (Canvas.shell). pattern(theta, phi) shapes its alpha. */
    shell(at, rx, ry, rz, bottom, c, alpha, face, pattern, spin) {
      if (alpha <= 0.003 || rx <= 0) return;
      const rows = 16, cols = 36, p = [], a = [];
      for (let i = 0; i <= rows; i++) {
        const phi = bottom * i / rows;
        for (let j = 0; j <= cols; j++) {
          const theta = j * TAU / cols + spin;
          const nx = Math.sin(phi) * Math.cos(theta), ny = Math.cos(phi), nz = Math.sin(phi) * Math.sin(theta);
          const x = [at[0] + nx * rx, at[1] + ny * ry, at[2] + nz * rz];
          const vv = sub(this.cam, x), l = len(vv) + 1e-6;
          const facing = Math.abs((nx * vv[0] + ny * vv[1] + nz * vv[2]) / l);
          const edgeOn = (1 - facing) * (1 - facing), rim = edgeOn + (1 - edgeOn) * face;
          p.push(x); a.push(alpha * Math.max(rim, 0.08) * (pattern ? pattern(theta, phi) : 1));
        }
      }
      for (let i = 0; i < rows; i++) for (let j = 0; j < cols; j++) {
        const k0 = i * (cols + 1) + j, k1 = k0 + 1, k2 = k0 + cols + 2, k3 = k0 + cols + 1;
        this.quad(p[k0], p[k1], p[k2], p[k3], c, a[k0], a[k1], a[k2], a[k3]);
      }
    }
    sphere(at, radius, c, alpha) { this.shell(at, radius, radius, radius, Math.PI, c, alpha, 0.1, null, 0); }

    // ---- solid things
    litFace(a, b, d, e, base, alpha) {
      const n = norm(cross(sub(b, a), sub(e, a)));
      this.quad(a, b, d, e, this.lit(n[0], n[1], n[2], base), alpha, alpha, alpha, alpha);
    }
    /** A shard: a sides-sided crystal from base to tip, widest a third of the way up, lit by the sun. */
    shard(base, tip, radius, sides, twist, c, alpha) {
      const axis = sub(tip, base);
      if (len(axis) < 1e-3 || radius <= 0) return;
      const b = basis(axis), waist = add(base, mul(axis, 0.3));
      for (let i = 0; i < sides; i++) {
        const a0 = twist + i * TAU / sides, a1 = twist + (i + 1) * TAU / sides;
        const w0 = on(waist, b, a0, radius), w1 = on(waist, b, a1, radius);
        this.litFace(w0, w1, tip, tip, c, alpha);
        this.litFace(w1, w0, base, base, c, alpha);
      }
    }
    /** A box turned by yaw about the vertical and tipped by pitch and roll (Canvas.box). sx, sy, sz are half sizes. */
    box(at, sx, sy, sz, yaw, pitch, roll, c, alpha) {
      // Canvas.box turns by roll about z, then pitch about x, then yaw about y.
      const M = mm(rotYJava(yaw), mm(rotX(pitch), rotZ(roll)));
      this.boxM(at, [sx, sy, sz], M, c, alpha);
    }
    /** A box of half sizes h turned by the matrix M: used by the figures, whose limbs turn about joints. */
    boxM(at, h, M, c, alpha) {
      const k = [];
      for (let i = 0; i < 8; i++) {
        const l = [(i & 1) ? h[0] : -h[0], (i & 2) ? h[1] : -h[1], (i & 4) ? h[2] : -h[2]];
        k.push(add(at, mv(M, l)));
      }
      for (const f of BOX_FACES) this.litFace(k[f[0]], k[f[1]], k[f[2]], k[f[3]], c, alpha);
    }
  }
  // Canvas.box's yaw: x3 = x1 cos - z2 sin, z3 = x1 sin + z2 cos.
  const rotYJava = a => { const c = Math.cos(a), s = Math.sin(a); return [c, 0, -s, 0, 1, 0, s, 0, c]; };
  const BOX_FACES = [[0, 2, 3, 1], [4, 5, 7, 6], [0, 1, 5, 4], [2, 6, 7, 3], [0, 4, 6, 2], [1, 3, 7, 5]];

  // ---------------------------------------------------------------- figures
  // Model space: forward is +x, up is +y, the right hand side is +z. One pixel of the vanilla model is PX blocks.
  const PX = 0.9375 / 16;
  const SKIN = {
    hero: { skin: rgb(0xc89a78), hair: rgb(0x2c1d14), shirt: rgb(0x23313f), trim: rgb(0x3fd9a0), legs: rgb(0x1b222b), shoe: rgb(0x14171c) },
    zombie: { skin: rgb(0x5d8a48), hair: rgb(0x4a7139), shirt: rgb(0x2a9c9c), trim: rgb(0x2a9c9c), legs: rgb(0x3d3d8c), shoe: rgb(0x2e2e6a) },
    skeleton: { skin: rgb(0xcfcfc6), hair: rgb(0xb5b5ad), shirt: rgb(0xcfcfc6), trim: rgb(0xcfcfc6), legs: rgb(0xcfcfc6), shoe: rgb(0xb5b5ad) },
    ally: { skin: rgb(0xb98a66), hair: rgb(0x6b4a2a), shirt: rgb(0x8a3b2e), trim: rgb(0xe0c070), legs: rgb(0x34302b), shoe: rgb(0x1c1a18) },
  };
  const IRON = rgb(0xc9cdd2);
  const HURT = [1, 0.25, 0.2];
  /**
   * Draws a blocky figure at pos (its feet), facing yaw (0 faces +x; positive turns toward +z), in pose:
   * raiseR/raiseL (arm forward, radians), spreadR/spreadL (arm out to the side), legR/legL (forward swing),
   * lean (forward), headPitch, roll (whole body about its forward axis), tumble (whole body about its side axis,
   * for things thrown), drop (feet lowered), armour {helmet, chest} hurt (0 to 1, the red flash)
   * soot (0 to 1, blackened), wet (0 to 1, soaked through) and ice (0 to 1, rimed over).
   */
  /** NEW: a canvas that draws solid things in their own colours, even where a scene's light runs slow. */
  const own = c => ({ solid: () => c.solid(), camera: () => c.camera(), boxM: (at, h, M, col) => c.boxM(at, h, M, col, 0.5) });
  function figure(c, kind, pos, yaw, pose = {}) {
    if (!c.solid()) return;
    const s = SKIN[kind] || SKIN.hero, thin = kind === 'skeleton';
    const sooty = col => pose.soot ? mixc(col, [0.07, 0.05, 0.05], 0.72 * pose.soot) : col, damp = col => pose.wet ? mixc(sooty(col), [0.05, 0.16, 0.22], 0.45 * pose.wet) : sooty(col), cold = col => pose.ice ? mixc(damp(col), [0.66, 0.86, 0.95], 0.5 * pose.ice) : damp(col), tint = col => pose.hurt ? mixc(cold(col), HURT, 0.55 * pose.hurt) : cold(col);
    const W = mm(mm(rotY(-yaw), rotX(pose.roll || 0)), rotZ(-(pose.tumble || 0)));
    const hip = [0, 12 * PX, 0];
    const L = mm(W, rotZ(-(pose.lean || 0)));
    const toWorld = (M, local) => add(pos, add(mv(W, hip), mv(M, sub(local, hip))));
    const part = (M, pivot, center, half, col) => {
      // center is relative to pivot before the part's own turn M2 = M
      c.boxM(toWorld(L, add(pivot, mv(M, center))), half, mm(L, M), tint(col), 1);
    };
    const limbW = thin ? 1 : 2;
    // legs
    for (const side of [1, -1]) {
      const swing = side > 0 ? (pose.legR || 0) : (pose.legL || 0);
      const M = rotZ(swing);
      const pivot = [0, 12 * PX, side * 2 * PX];
      const legM = mm(W, M);
      const at = add(pos, add(mv(W, pivot), mv(legM, [0, -6 * PX, 0])));
      c.boxM(at, [limbW * PX, 6 * PX, limbW * PX], legM, tint(s.legs), 1);
      c.boxM(add(pos, add(mv(W, pivot), mv(legM, [0, -11 * PX, 0]))), [(limbW + 0.2) * PX, 1.1 * PX, (limbW + 0.2) * PX], legM, tint(s.shoe), 1);
    }
    // body
    part(I3, [0, 12 * PX, 0], [0, 6 * PX, 0], [thin ? 1.5 * PX : 2 * PX, 6 * PX, 4 * PX], s.shirt);
    if (!thin && kind === 'hero') part(I3, [0, 12 * PX, 0], [2.1 * PX, 9 * PX, 0], [0.15 * PX, 1 * PX, 3.6 * PX], s.trim);
    if (pose.armour && pose.armour.chest) part(I3, [0, 12 * PX, 0], [0, 7 * PX, 0], [2.6 * PX, 5.4 * PX, 4.6 * PX], IRON);
    // arms
    for (const side of [1, -1]) {
      const raise = side > 0 ? (pose.raiseR || 0) : (pose.raiseL || 0);
      const spread = side > 0 ? (pose.spreadR || 0) : (pose.spreadL || 0);
      const M = mm(rotX(-side * spread), rotZ(raise));
      const pivot = [0, 22 * PX, side * (thin ? 5 : 6) * PX];
      part(M, pivot, [0, -4 * PX, 0], [limbW * PX, 6 * PX, limbW * PX], side > 0 ? s.skin : s.skin);
      part(M, pivot, [0, -0.5 * PX, 0], [(limbW + 0.15) * PX, 2.5 * PX, (limbW + 0.15) * PX], s.shirt);
      if (pose.armour && pose.armour.chest) part(M, pivot, [0, -0.5 * PX, 0], [(limbW + 0.6) * PX, 2.8 * PX, (limbW + 0.6) * PX], IRON);
    }
    // head
    const H = mm(rotZ(-(pose.headPitch || 0)), I3);
    part(H, [0, 24 * PX, 0], [0, 4 * PX, 0], [4 * PX, 4 * PX, 4 * PX], s.skin);
    part(H, [0, 24 * PX, 0], [-0.3 * PX, 7.3 * PX, 0], [4.15 * PX, 0.9 * PX, 4.15 * PX], s.hair);
    part(H, [0, 24 * PX, 0], [4.05 * PX, 3.6 * PX, 1.8 * PX], [0.1 * PX, 0.6 * PX, 0.9 * PX], kind === 'zombie' ? [0.05, 0.08, 0.05] : [0.12, 0.12, 0.16]);
    part(H, [0, 24 * PX, 0], [4.05 * PX, 3.6 * PX, -1.8 * PX], [0.1 * PX, 0.6 * PX, 0.9 * PX], kind === 'zombie' ? [0.05, 0.08, 0.05] : [0.12, 0.12, 0.16]);
    if (pose.armour && pose.armour.helmet) part(H, [0, 24 * PX, 0], [0, 4.6 * PX, 0], [4.6 * PX, 4 * PX, 4.6 * PX], IRON);
    if (kind === 'skeleton') {
      const M = rotZ(pose.raiseL || 0);
      part(M, [0, 22 * PX, -5 * PX], [0, -11 * PX, 0], [7 * PX, 0.5 * PX, 0.5 * PX], rgb(0x6b4a28));
    }
  }
  /** Where a figure's hand is (the end of the arm), for things that leave the visible hand. */
  function hand(pos, yaw, pose = {}, side = 1) {
    const W = mm(rotY(-yaw), I3), hip = [0, 12 * PX, 0];
    const L = mm(W, rotZ(-(pose.lean || 0)));
    const raise = side > 0 ? (pose.raiseR || 0) : (pose.raiseL || 0);
    const spread = side > 0 ? (pose.spreadR || 0) : (pose.spreadL || 0);
    const M = mm(rotX(-side * spread), rotZ(raise));
    const pivot = [0, 22 * PX, side * 6 * PX];
    const local = add(pivot, mv(M, [0, -11 * PX, 0]));
    return add(pos, add(mv(W, hip), mv(L, sub(local, hip))));
  }
  /** A point on the body in model space (x forward, y up, z right), turned into the world. */
  function bodyPoint(pos, yaw, local, lean = 0) {
    const W = mm(rotY(-yaw), I3), hip = [0, 12 * PX, 0];
    const L = mm(W, rotZ(-lean));
    return add(pos, add(mv(W, hip), mv(L, sub(local, hip))));
  }

  // ---------------------------------------------------------------- things
  function ironBlock(c, at, seam = 0) {
    if (c.solid()) c.box(at, 0.5, 0.5, 0.5, 0, 0, 0, IRON, 1);
    if (c.glow() && seam > 0) {
      const e = [[-1, -1], [1, -1], [1, 1], [-1, 1]];
      for (let i = 0; i < 4; i++) {
        const a = e[i], b = e[(i + 1) % 4];
        c.line([at[0] + a[0] * 0.5, at[1] + 0.5, at[2] + a[1] * 0.5], [at[0] + b[0] * 0.5, at[1] + 0.5, at[2] + b[1] * 0.5], 0.03, [0.7, 1, 1], seam, seam);
        c.line([at[0] + a[0] * 0.5, at[1] - 0.5, at[2] + a[1] * 0.5], [at[0] + a[0] * 0.5, at[1] + 0.5, at[2] + a[1] * 0.5], 0.03, [0.7, 1, 1], seam, seam);
      }
    }
  }
  function anvil(c, at, yaw = 0, M = null) {
    if (!c.solid()) return;
    const col = rgb(0x45474b), R = M || rotY(-yaw);
    const p = (o, h) => c.boxM(add(at, mv(R, o)), h, R, col, 1);
    p([0, -0.38, 0], [0.38, 0.12, 0.3]); p([0, -0.18, 0], [0.18, 0.1, 0.16]); p([0, 0.1, 0], [0.5, 0.18, 0.3]);
  }
  function arrow(c, tail, dir, M = null) {
    if (!c.solid()) return;
    const R = M || along(dir), f = norm(dir);
    c.boxM(add(tail, mul(f, 0.45)), [0.45, 0.025, 0.025], R, rgb(0x7a5a33), 1);
    c.boxM(add(tail, mul(f, 0.92)), [0.06, 0.05, 0.05], R, rgb(0x9a9ea4), 1);
    c.boxM(add(tail, mul(f, 0.08)), [0.08, 0.06, 0.012], R, rgb(0xe8e8e8), 1);
  }

  /**
   * Chips thrown off a struck face: n small cubes from at, out along normal and up, falling under gravity, over
   * life ticks from t0 (Matter Assembly's "every hit answers").
   */
  function chips(c, at, normal, t0, t, col, n = 8, seed = 1, life = 16, speed = 0.18) {
    if (!c.solid()) return;
    const age = t - t0;
    if (age < 0 || age > life) return;
    const b = basis(normal), nn = norm(normal);
    for (let i = 0; i < n; i++) {
      const ang = hash(seed, i) * TAU, sp = speed * (0.5 + hash(seed, i + 50));
      const dir = norm(add(mul(nn, 0.8), add(on([0, 0, 0], b, ang, 0.7), [0, 0.5, 0])));
      const p = add(at, add(mul(dir, sp * age), [0, -0.012 * age * age, 0]));
      if (p[1] < 0.03) p[1] = 0.03;
      const sz = 0.045 * (1 - age / life * 0.5);
      c.box(p, sz, sz, sz, age * 0.4 + i, age * 0.3, 0, col, 1);
    }
  }
  /** A struck face answers: a flash, a ring on its plane, and (in the solid pass) chips. */
  function impact(c, at, normal, t0, t, col, glowCol, size = 1, seed = 7) {
    const age = t - t0;
    if (age < 0 || age > 18) return;
    if (c.glow()) {
      c.glowAt(at, 0.9 * size * (1 + age * 0.08), glowCol, 0.9 * (1 - age / 10));
      c.ring(at, normal, 0.2 * size + age * 0.12 * size, 0.07 * size, 0, TAU, glowCol, 0.8 * (1 - age / 14));
    }
    chips(c, at, normal, t0, t, col, 8, seed);
  }

  // ---------------------------------------------------------------- the stage: ground, sky, stars
  function ground(c, half = 24) {
    if (!c.solid()) return;
    const grass = [0.36, 0.6, 0.24], dirt = [0.45, 0.32, 0.22];
    for (let x = -half; x < half; x++) for (let z = -half; z < half; z++) {
      const k = 0.88 + 0.16 * hash(x * 31 + 7, z * 17 + 3);
      const col = [grass[0] * k, grass[1] * k, grass[2] * k];
      c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], col, 1);
    }
    for (let i = -half; i < half; i++) for (const [a, b, d, e] of [
      [[i, 0, -half], [i + 1, 0, -half], [i + 1, -1, -half], [i, -1, -half]],
      [[i + 1, 0, half], [i, 0, half], [i, -1, half], [i + 1, -1, half]],
      [[-half, 0, i + 1], [-half, 0, i], [-half, -1, i], [-half, -1, i + 1]],
      [[half, 0, i], [half, 0, i + 1], [half, -1, i + 1], [half, -1, i]]]) c.litFace(a, b, d, e, dirt, 1);
  }

  /** Stars on a far dome, for night scenes (drawn into the recorded stage). */
  function stars(c, n = 420) {
    if (!c.glow()) return;
    for (let i = 0; i < n; i++) {
      const az = hash(91, i) * TAU, el = Math.asin(0.08 + 0.92 * hash(92, i)), r = 160;
      const p = [Math.cos(az) * Math.cos(el) * r, Math.sin(el) * r, Math.sin(az) * Math.cos(el) * r];
      c.glowAt(p, 0.35 + hash(93, i) * 0.5, [0.8, 0.85, 1], 0.35 + 0.5 * hash(94, i));
    }
  }

  // ---------------------------------------------------------------- the renderer
  // NEW: warp (a runner's own view, Redshift): xyz the way the eye is moving, w its speed as a part of light's. Everything
  // seen crowds toward where the eye is going, as it does for a real eye at that speed; shift is how teal the middle and
  // how ember red the edges go. Both are 0 unless a scene's view asks for them, and then nothing here changes.
  // NEW: slow (Redshift's Slow Light): up to ten round places (x, y, z, radius) where all light has gone ember red, how
  // red, and the colour of their edge. Anything drawn solid with an alpha under 1 (own, below) keeps its own colours.
  const VS = `attribute vec3 p; attribute vec4 c; uniform mat4 m; uniform vec3 off; uniform vec4 warp; uniform float shift; varying vec4 vc; varying float vd; varying vec3 vq; varying float vs; varying vec3 vw;
    void main(){ vec3 q = p - off; vc = c; vd = length(q); vq = q; vs = 0.0; vw = q;
      if (warp.w > 0.0 || shift > 0.0) {
        float l = max(vd, 0.0001); vec3 d = q / l; float ct = clamp(dot(d, warp.xyz), -1.0, 1.0), k = (ct + warp.w) / (1.0 + warp.w * ct);
        vec3 side = d - warp.xyz * ct; float sl = length(side);
        if (sl > 0.00001) q = l * (warp.xyz * k + side / sl * sqrt(max(0.0, 1.0 - k * k)));
        vs = shift * clamp((k - 0.88) / 0.12, -1.0, 1.0);
      }
      gl_Position = m * vec4(q, 1.0); }`;
  const FS = `precision mediump float; varying vec4 vc; varying float vd; varying vec3 vq; varying float vs; uniform int mode; uniform vec3 fog; uniform vec2 haze; uniform vec3 tint; uniform vec4 clip; varying vec3 vw; uniform vec4 slow[10]; uniform float slowBy; uniform vec4 slowRim;
    vec3 slowed(vec3 c){ if (slowBy <= 0.0) return c; float k = 0.0;
      for (int i = 0; i < 10; i++) if (slow[i].w > 0.0) k = max(k, smoothstep(slow[i].w, slow[i].w - 1.6, length(vw.xz - slow[i].xz)));
      float l = dot(c, vec3(0.3, 0.55, 0.15)), e = k * (1.0 - k) * 4.0;
      vec3 r = vec3(0.02, 0.0, 0.004) + vec3(0.62, 0.05, 0.05) * l + vec3(0.85, 0.36, 0.26) * l * l;
      return mix(c, r, k * slowBy) + slowRim.rgb * slowRim.a * e * (0.25 + l); }
    vec3 shifted(vec3 c){ if (vs == 0.0) return c; float l = dot(c, vec3(0.3, 0.55, 0.15));
      return vs > 0.0 ? mix(c, l * vec3(0.3, 1.45, 1.4), vs) : mix(c, l * vec3(1.95, 0.4, 0.22), -vs); }
    void main(){ if (dot(vq, clip.xyz) < clip.w) discard; float f = clamp((vd - haze.x) / haze.y, 0.0, 1.0);
      if (mode == 0) { vec3 o = vc.rgb * tint; gl_FragColor = vec4(shifted(vc.a < 0.99 ? mix(o, fog, f) : slowed(mix(o, fog, f))), 1.0); }
      else gl_FragColor = vec4(shifted(vc.rgb), vc.a * (1.0 - f)); }`;
  const SKY_VS = `attribute vec2 q; varying vec2 uv; void main(){ uv = q; gl_Position = vec4(q, 0.999, 1.0); }`;
  const SKY_FS = `precision mediump float; varying vec2 uv; uniform vec3 top; uniform vec3 low; uniform float tilt; uniform float bend; uniform float shift; uniform float slowBy;
    void main(){ float k = clamp(uv.y * 0.5 + 0.5 + tilt, 0.0, 1.0); vec3 c = mix(low, top, pow(k, bend));
      if (shift > 0.0) { float s = shift * clamp((0.75 - length(uv)) / 0.75, -1.0, 1.0), l = dot(c, vec3(0.3, 0.55, 0.15)); c = s > 0.0 ? mix(c, l * vec3(0.3, 1.45, 1.4), s) : mix(c, l * vec3(1.95, 0.4, 0.22), -s); }
      if (slowBy > 0.0) { float l = dot(c, vec3(0.3, 0.55, 0.15)); c = mix(c, vec3(0.03, 0.0, 0.006) + l * vec3(0.6, 0.05, 0.05), slowBy); }
      gl_FragColor = vec4(c, 1.0); }`;

  function compile(gl, vs, fs) {
    const pr = gl.createProgram();
    for (const [type, src] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]]) {
      const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s);
      if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
      gl.attachShader(pr, s);
    }
    gl.linkProgram(pr);
    return pr;
  }
  function perspective(fovy, aspect, near, far) {
    const f = 1 / Math.tan(fovy / 2), nf = 1 / (near - far);
    return [f / aspect, 0, 0, 0, 0, f, 0, 0, 0, 0, (far + near) * nf, -1, 0, 0, 2 * far * near * nf, 0];
  }
  function lookRot(dir) {
    const f = norm(dir), s = norm(cross(f, UP)), u = cross(s, f);
    return [s[0], u[0], -f[0], 0, s[1], u[1], -f[1], 0, s[2], u[2], -f[2], 0, 0, 0, 0, 1];
  }
  function mat4(a, b) {
    const r = new Array(16);
    for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) {
      let s = 0; for (let k = 0; k < 4; k++) s += a[k * 4 + j] * b[i * 4 + k]; r[i * 4 + j] = s;
    }
    return r;
  }

  class Renderer {
    constructor(el) {
      const gl = el.getContext('webgl', { antialias: true, alpha: false, stencil: true });
      if (!gl) throw new Error('WebGL is not available');
      this.gl = gl; this.el = el;
      this.pr = compile(gl, VS, FS);
      this.sky = compile(gl, SKY_VS, SKY_FS);
      this.vbo = gl.createBuffer(); this.sbo = gl.createBuffer(); this.qbo = gl.createBuffer(); this.wbo = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, this.qbo);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1]), gl.STATIC_DRAW);
      this.canvas = new Canvas();
      this.statics = null;
      this.land = null;
      this.landCanvas = new Canvas(); this.landCanvas.inLand = true; this.landCanvas.daylight = 0.95;
    }
    /** Records geometry that is the same every frame (the stage), as Canvas.Recording does, and uploads it once. */
    record(draw, night) { this.statics = this.upload(draw, night ? 0.45 : 1, this.statics, false); }
    /** NEW: records the other land a scene's windows open on (null: none), always in its own light. */
    recordLand(draw) { this.land = draw ? this.upload(draw, 0.95, this.land, true) : null; }
    upload(draw, daylight, old, inLand) {
      const gl = this.gl, c = new Canvas(); c.cam = [0, 0, 0]; c.daylight = daylight; c.inLand = inLand;
      const out = {};
      for (const pass of ['solid', 'soft', 'glow']) {
        c.pass = pass; draw(c);
        const buf = gl.createBuffer(), n = c.out[pass].n;
        gl.bindBuffer(gl.ARRAY_BUFFER, buf);
        gl.bufferData(gl.ARRAY_BUFFER, c.out[pass].a.subarray(0, n), gl.STATIC_DRAW);
        if (old && old[pass]) gl.deleteBuffer(old[pass].buf);
        out[pass] = { buf, n };
      }
      return out;
    }
    /** The sky: a gradient over the whole view (bend: above 1 keeps the horizon's colour higher). */
    drawSky(top, low, tilt, bend = 0.8, shift = 0, slowBy = 0) {
      const gl = this.gl;
      gl.useProgram(this.sky);
      gl.uniform3fv(gl.getUniformLocation(this.sky, 'top'), top); gl.uniform3fv(gl.getUniformLocation(this.sky, 'low'), low);
      gl.uniform1f(gl.getUniformLocation(this.sky, 'tilt'), tilt); gl.uniform1f(gl.getUniformLocation(this.sky, 'bend'), bend);
      gl.uniform1f(gl.getUniformLocation(this.sky, 'shift'), shift);
      gl.uniform1f(gl.getUniformLocation(this.sky, 'slowBy'), slowBy);
      gl.bindBuffer(gl.ARRAY_BUFFER, this.qbo);
      const q = gl.getAttribLocation(this.sky, 'q');
      gl.enableVertexAttribArray(q); gl.vertexAttribPointer(q, 2, gl.FLOAT, false, 8, 0);
      gl.drawArrays(gl.TRIANGLES, 0, 6);
      gl.disableVertexAttribArray(q);
    }
    /** Draws n floats of buf in this program, moved by off. */
    drawBuf(buf, n, off) {
      const gl = this.gl, P = gl.getAttribLocation(this.pr, 'p'), C = gl.getAttribLocation(this.pr, 'c');
      gl.uniform3fv(gl.getUniformLocation(this.pr, 'off'), off);
      gl.bindBuffer(gl.ARRAY_BUFFER, buf);
      gl.enableVertexAttribArray(P); gl.enableVertexAttribArray(C);
      gl.vertexAttribPointer(P, 3, gl.FLOAT, false, 28, 0); gl.vertexAttribPointer(C, 4, gl.FLOAT, false, 28, 12);
      gl.drawArrays(gl.TRIANGLES, 0, n / 7);
    }
    drawCanvas(c, pass) {
      const n = c.out[pass].n, gl = this.gl;
      if (!n) return;
      gl.bindBuffer(gl.ARRAY_BUFFER, this.vbo);
      gl.bufferData(gl.ARRAY_BUFFER, c.out[pass].a.subarray(0, n), gl.DYNAMIC_DRAW);
      this.drawBuf(this.vbo, n, [0, 0, 0]);
    }
    /**
     * NEW: one window onto the other land, as the mod's breach view draws it: the opening is marked in the stencil, its
     * depth is pushed to the far plane, the land's own sky and terrain are drawn inside it (nothing nearer than the
     * opening's plane), then the opening's depth is put back. w.fan: the opening's middle and its rim, in order; w.n: the
     * way it faces; w.off: how far the land is moved for it (a seam in the ground looks down on it from its sky);
     * w.cover: it opens over everything in front of it and stays the picture (standing in the other land).
     * scene.inLand(c, t, w) draws what moves in the land: c.win is this window and c.others all of them, and a thing at p in
     * this world is at p - w.off there.
     */
    window(w, ref, cam, dir, m, scene, t, others) {
      const gl = this.gl, off = w.off || [0, 0, 0], tri = [], of = x => typeof x === 'function' ? x.call(scene, scene.opt) : x;
      const landSky = of(scene.landSky), tint = of(scene.landTint) || [1, 1, 1];
      const put = p => { tri.push(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 1, 1, 1, 1); };
      for (let i = 1; i + 1 < w.fan.length; i++) { put(w.fan[0]); put(w.fan[i]); put(w.fan[i + 1]); }
      put(w.fan[0]); put(w.fan[w.fan.length - 1]); put(w.fan[1]);
      const shape = new Float32Array(tri), U = n => gl.getUniformLocation(this.pr, n);
      const drawShape = () => { gl.bindBuffer(gl.ARRAY_BUFFER, this.wbo); this.drawBuf(this.wbo, shape.length, [0, 0, 0]); };
      gl.bindBuffer(gl.ARRAY_BUFFER, this.wbo); gl.bufferData(gl.ARRAY_BUFFER, shape, gl.DYNAMIC_DRAW);
      gl.useProgram(this.pr);
      gl.uniform4f(U('clip'), 0, 0, 0, -1); gl.uniform1i(U('mode'), 0);
      gl.enable(gl.STENCIL_TEST); gl.disable(gl.BLEND);
      gl.colorMask(false, false, false, false); gl.depthMask(false);
      gl.depthFunc(w.cover ? gl.ALWAYS : gl.LEQUAL);
      gl.stencilFunc(gl.ALWAYS, ref, 255); gl.stencilOp(gl.KEEP, gl.KEEP, gl.REPLACE); drawShape();
      gl.stencilFunc(gl.EQUAL, ref, 255); gl.stencilOp(gl.KEEP, gl.KEEP, gl.KEEP);
      gl.depthMask(true); gl.depthFunc(gl.ALWAYS); gl.depthRange(1, 1); drawShape(); gl.depthRange(0, 1);
      gl.colorMask(true, true, true, true); gl.depthMask(false); gl.disable(gl.DEPTH_TEST);
      this.drawSky(landSky[0], landSky[1], dir[1] * 0.8, landSky[2]);
      gl.enable(gl.DEPTH_TEST); gl.depthFunc(gl.LEQUAL);
      gl.useProgram(this.pr);
      gl.uniform3fv(U('fog'), landSky[1]); gl.uniform2f(U('haze'), 24, 78); gl.uniform3fv(U('tint'), tint);
      if (!w.cover) {
        // away from the viewer: only what is beyond the opening's plane
        let n = w.n; if (dot(n, sub(w.at, cam)) < 0) n = mul(n, -1);
        gl.uniform4f(U('clip'), n[0], n[1], n[2], dot(n, sub(w.at, cam)));
      }
      const c = this.landCanvas; c.cam = sub(cam, off); c.t = t; c.win = w; c.others = others;
      for (const pass of ['solid', 'soft', 'glow']) {
        gl.uniform1i(U('mode'), pass === 'solid' ? 0 : 1);
        if (pass === 'solid') { gl.disable(gl.BLEND); gl.depthMask(true); }
        else { gl.enable(gl.BLEND); gl.depthMask(false); gl.blendFunc(gl.SRC_ALPHA, pass === 'glow' ? gl.ONE : gl.ONE_MINUS_SRC_ALPHA); }
        if (this.land[pass].n) this.drawBuf(this.land[pass].buf, this.land[pass].n, c.cam);
        c.pass = pass; c.out[pass].n = 0;
        if (scene.inLand) scene.inLand(c, t, w);
        this.drawCanvas(c, pass);
      }
      gl.uniform4f(U('clip'), 0, 0, 0, -1); gl.uniform1i(U('mode'), 0);
      gl.disable(gl.BLEND);
      if (!w.cover) { gl.colorMask(false, false, false, false); gl.depthMask(true); gl.depthFunc(gl.ALWAYS); drawShape(); gl.colorMask(true, true, true, true); gl.depthFunc(gl.LEQUAL); }
      gl.disable(gl.STENCIL_TEST); gl.depthMask(true);
    }
    /**
     * Draws a scene at tick t. view (NEW, optional): { fov, beta, dir, shift }, the runner's own bent view (see VS). A scene's
     * slow(t, opt) (NEW, optional) says where light runs slow: { at: [[x, y, z, r], ...], by, sky, rim, rimBy }.
     */
    frame(cam, target, scene, t, night, view = null) {
      const gl = this.gl, el = this.el, dpr = Math.min(2, window.devicePixelRatio || 1);
      const w = Math.floor(el.clientWidth * dpr), h = Math.floor(el.clientHeight * dpr);
      if (el.width !== w || el.height !== h) { el.width = w; el.height = h; }
      gl.viewport(0, 0, w, h);
      const fog = night ? [0.03, 0.05, 0.09] : [0.62, 0.75, 0.9];
      gl.disable(gl.DEPTH_TEST); gl.disable(gl.BLEND); gl.depthMask(false);
      const dir = norm(sub(target, cam));
      const shift = view && view.shift || 0, beta = view && view.beta || 0, way = view && view.dir ? norm(view.dir) : dir;
      const slow = scene.slow ? scene.slow(t, scene.opt || {}) : null;
      this.drawSky(night ? [0.01, 0.015, 0.04] : [0.36, 0.55, 0.9], fog, dir[1] * 0.8, 0.8, shift, slow ? slow.sky || 0 : 0);

      const c = this.canvas;
      c.cam = cam; c.t = t; c.daylight = night ? 0.45 : 1; c.windows = []; c.hasLand = !!(this.land && scene.landSky);
      const m = mat4(perspective(view && view.fov || 1.0, w / h, 0.05, 400), lookRot(dir));
      gl.useProgram(this.pr);
      gl.uniformMatrix4fv(gl.getUniformLocation(this.pr, 'm'), false, new Float32Array(m));
      const U = n => gl.getUniformLocation(this.pr, n);
      gl.uniform4f(U('warp'), way[0], way[1], way[2], beta); gl.uniform1f(U('shift'), shift);
      gl.uniform1f(U('slowBy'), slow ? slow.by : 0);
      if (slow) {
        const at = new Float32Array(40), rim = slow.rim || [0, 0, 0];
        slow.at.slice(0, 10).forEach((q, i) => at.set([q[0] - cam[0], q[1] - cam[1], q[2] - cam[2], q[3]], i * 4));
        gl.uniform4fv(U('slow'), at); gl.uniform4f(U('slowRim'), rim[0], rim[1], rim[2], slow.rimBy || 0);
      }
      const world = () => { gl.useProgram(this.pr); gl.uniform3fv(U('fog'), fog); gl.uniform2f(U('haze'), 34, 50); gl.uniform3f(U('tint'), 1, 1, 1); gl.uniform4f(U('clip'), 0, 0, 0, -1); };
      world();
      gl.enable(gl.DEPTH_TEST); gl.depthFunc(gl.LEQUAL);
      gl.depthMask(true); gl.clearStencil(0); gl.clear(gl.DEPTH_BUFFER_BIT | gl.STENCIL_BUFFER_BIT);
      for (const pass of ['solid', 'soft', 'glow']) {
        c.pass = pass; c.out[pass].n = 0;
        scene.draw(c, t);
        gl.uniform1i(U('mode'), pass === 'solid' ? 0 : 1);
        if (pass === 'solid') { gl.disable(gl.BLEND); gl.depthMask(true); }
        else { gl.enable(gl.BLEND); gl.depthMask(false); gl.blendFunc(gl.SRC_ALPHA, pass === 'glow' ? gl.ONE : gl.ONE_MINUS_SRC_ALPHA); }
        const st = this.statics && this.statics[pass];
        // The stage was recorded at the origin: the shader moves it by the camera.
        if (st && st.n) this.drawBuf(st.buf, st.n, cam);
        this.drawCanvas(c, pass);
        if (pass === 'solid' && c.hasLand && c.windows.length) {
          // far windows first, so a near one covers what is behind it
          const ws = c.windows.sort((a, b) => (a.cover ? 1 : 0) - (b.cover ? 1 : 0) || dist(b.at, cam) - dist(a.at, cam));
          ws.forEach((w, i) => this.window(w, i + 1, cam, dir, m, scene, t, ws));
          world();
        }
      }
      gl.depthMask(true);
    }
  }

  return {
    add, sub, mul, dot, cross, len, norm, lerp, dist, UP, clamp, mixc, rgb, TAU, hash, smooth, fade, easeOut, easeIn,
    basis, on, rotX, rotY, rotZ, mm, mv, along, I3, Canvas, Renderer, figure, own, hand, bodyPoint, ironBlock, anvil, arrow,
    chips, impact, ground, stars, IRON, PX, SKIN,
  };
})();
