// The keeper of the lighthouse with no sea, as moving sketches: he is blind, the lamp is his eye, and he can reach whatever its light
// touches. Designed from docs/volume-two-chapter-two.md, "The lighthouse with no sea"; the helpers are Guynorman's sketchbook's (window.GUY).
'use strict';
{
  const { add, sub, mul, norm, cross, dot, lerp, clamp, mixc, rgb, smooth, hash, TAU, UP, len } = K;
  const { keys, runner, person, dust, burst, flash, shade, ease } = GUY;
  // Three colours, always the same three: what he sees, where he reaches, and the dark.
  const LAMP = rgb(0xfff0cc), REACH = rgb(0x9a62ff), DARK = rgb(0x0b1220), GOLD = rgb(0xffc23c), BRASS = rgb(0xb58a45), IRON = rgb(0x39424c);
  const COAT = rgb(0x24334a), HIDE = rgb(0x1c1826), OIL = rgb(0x8f7434), GLASS = rgb(0x9fd6cf);
  Object.assign(K.SKIN, {
    sun: { skin: rgb(0xc89a78), hair: rgb(0x7a4a1c), shirt: rgb(0x8a4a1e), trim: GOLD, legs: rgb(0x33271c), shoe: rgb(0x1c1610) },
    aur: { skin: rgb(0x9a6a4a), hair: rgb(0x14181c), shirt: rgb(0x1f5a50), trim: rgb(0x4fe0a8), legs: rgb(0x20303a), shoe: rgb(0x12181c) },
    gone: { skin: rgb(0x211a2c), hair: rgb(0x100c18), shirt: rgb(0x43384c), trim: rgb(0x9a62ff), legs: rgb(0x1c1826), shoe: rgb(0x0e0b14) },
  });
  const POSTS = [0, 1, 2, 3].map(i => { const a = Math.PI / 4 + i * Math.PI / 2; return [Math.cos(a) * 6.2, 0, Math.sin(a) * 6.2]; }), POST = 0.5, WALL = 11, MIRRORS = [0.35, 2.2, 4.4].map(a => [Math.cos(a) * 9.2, 0, Math.sin(a) * 9.2]);
  const TOP = 2.75, polar = (a, r, y = 0) => [Math.cos(a) * r, y, Math.sin(a) * r], angle = p => Math.atan2(p[2], p[0]);
  const wrap = a => { a = (a + Math.PI) % TAU; return (a < 0 ? a + TAU : a) - Math.PI; };

  // ---------------------------------------------------------------- light, and what stands in it
  /** Something solid drawn in so much light. */
  const under = (c, k, draw) => { const was = c.daylight; c.daylight = k; draw(); c.daylight = was; };
  /** How far light from {o} goes that way before something stands in it. */
  const far = (o, a, max, things) => {
    const d = [Math.cos(a), Math.sin(a)]; let r = max;
    // the wall all round, from wherever the light stands
    const b = o[0] * d[0] + o[2] * d[1], q = o[0] * o[0] + o[2] * o[2] - max * max; r = -b + Math.sqrt(Math.max(0, b * b - q));
    for (const [p, w] of things) { const x = p[0] - o[0], z = p[2] - o[2], on = x * d[0] + z * d[1], off = Math.abs(-x * d[1] + z * d[0]); if (on > 0.3 && off < w) r = Math.min(r, on - Math.sqrt(w * w - off * off) * 0.7); }
    return Math.max(0.4, r);
  };
  const posts = POSTS.map(p => [p, POST]);
  /** The light itself: a slice of it from {o}, over the floor and in the air, with a shadow behind whatever stands in it. */
  const beam = (c, o, a, w, k, things = posts, col = LAMP, max = WALL, from = 1.7) => {
    if (k <= 0 || !c.glow()) return; const n = 34, rows = [];
    for (let i = 0; i <= n; i++) { const q = a - w + 2 * w * i / n; rows.push([q, far(o, q, max, things), Math.pow(1 - Math.abs(i / n * 2 - 1), 0.5)]); }
    const p = (q, r, y) => add([o[0], 0, o[2]], polar(q, r, y)), hi = r => 2.9 + 0.07 * r;
    for (let i = 0; i < n; i++) {
      const [q0, r0, e0] = rows[i], [q1, r1, e1] = rows[i + 1];
      c.quad(p(q0, from, 0.06), p(q1, from, 0.06), p(q1, r1, 0.06), p(q0, r0, 0.06), col, 0.5 * k * e0, 0.5 * k * e1, 0.4 * k * e1, 0.4 * k * e0);
      if (i % 3 === 0) c.quad(p(q0, from * 0.7, 1.5), p(q0, r0, 0.1), p(q0, r0, hi(r0)), p(q0, from * 0.7, TOP + 0.6), col, 0.05 * k, 0.04 * k * e0, 0.02 * k * e0, 0.05 * k);
      c.quad(p(q0, from, TOP), p(q1, from, TOP), p(q1, r1, 1.5 + 0.08 * r1), p(q0, r0, 1.5 + 0.08 * r0), col, 0.07 * k * e0, 0.07 * k * e1, 0.045 * k * e1, 0.045 * k * e0);
      // on whatever it stops at
      if (Math.abs(r1 - r0) < 1) c.quad(p(q0, r0 - 0.03, 0), p(q1, r1 - 0.03, 0), p(q1, r1 - 0.03, 3), p(q0, r0 - 0.03, 3), col, 0.34 * k * e0, 0.34 * k * e1, 0.1 * k * e1, 0.1 * k * e0);
    }
  };
  /** Whether that light is on {p}: 0 to 1. */
  const seen = (o, a, w, p, things = posts) => { const d = [p[0] - o[0], p[2] - o[2]], r = Math.hypot(d[0], d[1]), q = Math.atan2(d[1], d[0]), off = Math.abs(wrap(q - a)); return off > w + 0.05 || far(o, q, WALL, things) < r - 0.7 ? 0 : 1 - smooth(w * 0.85, w + 0.05, off); };
  const lamplit = (o, a, w, p, k = 1, things) => 0.55 + 0.6 * k * seen(o, a, w, p, things);

  /** The lens: rings of glass round a flame. While he has it, it is his eye: something in it turns, and narrows when it has found you. */
  const lens = (c, o, a, k, small, t, s = 1) => {
    const y = o[1] + TOP * s;
    if (c.solid()) { under(c, 0.3 + 0.5 * k, () => { for (const [h, r] of [[-1.5, 1.05], [1.5, 0.95], [0.78, 1.3], [-0.78, 1.3]]) for (let i = 0; i < 12; i++) { const q = i * TAU / 12 + a; c.box(add([o[0], y + h * s, o[2]], polar(q, r * s)), 0.09 * s, 0.05 * s, 0.36 * r * s, q, 0, 0, BRASS, 1); } }); }
    const ring = (h, r, h1, r1, i, n) => { const q0 = i * TAU / n + a, q1 = q0 + TAU / n, at = [o[0], y, o[2]]; return [add(at, polar(q0, r * s, h * s)), add(at, polar(q1, r * s, h * s)), add(at, polar(q1, r1 * s, h1 * s)), add(at, polar(q0, r1 * s, h1 * s))]; };
    const bands = [[-1.45, 0.95, -0.85, 1.25], [-0.75, 1.28, 0, 1.42], [0, 1.42, 0.75, 1.28], [0.85, 1.25, 1.45, 0.95]];
    for (const [h, r, h1, r1] of bands) for (let i = 0; i < 16; i++) {
      const q = ring(h, r, h1, r1, i, 16), f = 0.6 + 0.4 * hash(3, i);
      if (c.soft()) c.quad(...q, mixc(GLASS, LAMP, 0.5 * k), 0.3 * f, 0.3, 0.22 * f, 0.22);
      if (c.glow()) c.quad(...q, mixc(GLASS, LAMP, 0.75 * k), 0.05 + 0.13 * k * f, 0.05 + 0.1 * k, 0.03 + 0.07 * k * f, 0.03 + 0.08 * k);
    }
    const f = polar(a, 1.46 * s), at = [o[0] + f[0], y, o[2] + f[2]], r = 0.62 * s;
    if (c.glow()) { c.glowAt([o[0], y, o[2]], 3.1 * s, LAMP, 0.2 * k * (0.92 + 0.08 * Math.sin(t * 0.9))); c.ring(at, f, r * 1.05, 0.12 * s, 0, TAU, REACH, 0.7 * k); }
    if (c.soft() && k > 0.02) { const n = add(at, mul(norm(f), 0.03)), wide = r * lerp1(0.62, 0.2, small); c.disc(n, f, wide * 1.4, REACH, 0.7 * k, 0); c.disc(add(n, mul(norm(f), 0.02)), f, wide, DARK, k, 0.9 * k); }
  };
  const lerp1 = (a, b, k) => a + (b - a) * k;

  // ---------------------------------------------------------------- where it happens
  /** The lamp room: boards, eight walls of glass, four iron posts and three mirrors on stands. Outside it, a dark land and half a sky of fire. */
  const room = (c, bare = false, from = null) => {
    // (The wall between you and it is left out.)
    const shut = a => from === null || Math.cos(a - from - Math.PI) < 0.35;
    if (c.solid()) {
      under(c, 0.36, () => {
        for (let x = -12; x < 12; x++) for (let z = -6; z < 6; z++) { const px = x + 0.5, pz = z * 2 + 1 + (x % 2 ? 1 : 0); if (Math.hypot(px, pz) > WALL + 0.6) continue; const j = 0.025; c.litFace([x + j, 0, pz - 1 + j], [x + j, 0, pz + 1 - j], [x + 1 - j, 0, pz + 1 - j], [x + 1 - j, 0, pz - 1 + j], mul([0.44, 0.36, 0.3], 0.75 + 0.45 * hash(x * 7 + 3, z * 11 + 5)), 1); }
        c.box([0, -0.4, 0], WALL + 0.8, 0.32, WALL + 0.8, 0, 0, 0, [0.12, 0.13, 0.16], 1);
        for (let i = 0; i < 24; i++) { const a = i * TAU / 24; c.box(polar(a, WALL + 0.25, 0.35), 0.25, 0.42, 1.5, a, 0, 0, mul(IRON, 1.1), 1); if (!shut(a)) continue; if (i % 3 === 0) c.box(polar(a, WALL + 0.25, 2.6), 0.16, 2.6, 0.16, a, 0, 0, IRON, 1); c.box(polar(a, WALL + 0.25, 5.2), 0.2, 0.16, 1.5, a, 0, 0, IRON, 1); }
        c.box([0, 0.35, 0], 1.25, 0.35, 1.25, 0.4, 0, 0, IRON, 1); c.box([0, 0.85, 0], 0.8, 0.2, 0.8, 0.1, 0, 0, BRASS, 1);
      });
    }
    if (c.glow() && !bare) {
      for (let i = 0; i < 40; i++) { const q = Math.PI * 0.1 + i / 40 * Math.PI * 1.1, q1 = q + Math.PI * 1.1 / 40, e = Math.sin(i / 40 * Math.PI), w = 5 * Math.sin(i * 0.7) + 3 * Math.sin(i * 1.9); c.quad(polar(q, 70, -6), polar(q1, 70, -6), polar(q1, 70, 22 + w), polar(q, 70, 22 + w), rgb(0xd0482c), 0.34 * e, 0.34 * e, 0, 0); c.quad(polar(q, 69, -4), polar(q1, 69, -4), polar(q1, 69, 7 + w * 0.6), polar(q, 69, 7 + w * 0.6), rgb(0xffa65a), 0.3 * e, 0.3 * e, 0, 0); }
      for (let i = 0; i < 24; i++) { const a = i * TAU / 24, b = a + TAU / 24; if (shut(a)) c.quad(polar(a, WALL + 0.25, 0.8), polar(b, WALL + 0.25, 0.8), polar(b, WALL + 0.25, 5), polar(a, WALL + 0.25, 5), GLASS, 0.02, 0.02, 0.045, 0.045); }
    }
  };
  /** One of the mirrors, turned to face {face}. */
  const mirror = (c, at, face, k = 0) => {
    under(c, 0.3 + 0.6 * k, () => { if (c.solid()) { c.box([at[0], 0.6, at[2]], 0.1, 0.6, 0.1, face, 0, 0, BRASS, 1); c.box([at[0], 1.95, at[2]], 0.07, 1.02, 0.86, face, 0, 0, BRASS, 1); c.box(add([at[0], 1.95, at[2]], polar(face, 0.06)), 0.05, 0.9, 0.74, face, 0, 0, [0.62, 0.72, 0.76], 1); } });
    if (c.glow() && k > 0) { c.glowAt(add([at[0], 1.95, at[2]], polar(face, 0.3)), 2.2, LAMP, 0.8 * k); }
  };

  // ---------------------------------------------------------------- him
  /** How he stands when he does nothing: points of him, in blocks; ahead of him, up, and to his right. */
  const REST = { hip: [0, 1.72, 0], chest: [0.2, 2.78, 0], head: [0.55, 3.2, 0], look: [0, 0.25], hr: [0.95, 1.75, 0.75], hl: [0.35, 1.35, -0.7], fr: [0.1, 0, 0.26], fl: [-0.1, 0, -0.26], pole: [0.45, -1, 0.1], grip: 0.9, open: 0, sway: 0, has: 0 };
  const act = (t, list) => { let on = { ...REST }; return keys(t, list.map(([at, p, how]) => [at, on = { ...on, ...p }, how])); };
  const place = (pos, yaw, p) => add(pos, K.mv(K.rotY(-yaw), p));
  /** A limb from a to b, bent toward {way}, and where it bends. */
  const bend = (a, b, l0, l1, way) => { const d = sub(b, a), r = Math.min(len(d), (l0 + l1) * 0.995), n = norm(d), x = (l0 * l0 - l1 * l1 + r * r) / (2 * r), h = Math.sqrt(Math.max(0, l0 * l0 - x * x)), s = norm(sub(way, mul(n, dot(way, n)))); return [add(a, add(mul(n, x), mul(s, h))), add(a, mul(n, r))]; };
  const stick = (c, a, b, w, d, col) => { const v = sub(b, a); c.boxM(lerp(a, b, 0.5), [len(v) / 2 + 0.02, w, d], K.along(v), col, 1); };
  /** The pole he feels his way with: brass, twice as long as he can reach, and the hook on the end of it. Returns where the hook is. */
  const pole = (c, at, dir, grip = 0.9, long = 4.1, s = 1) => {
    const n = norm(dir), a = add(at, mul(n, -grip * s)), b = add(at, mul(n, (long - grip) * s));
    if (c.solid()) {
      stick(c, a, b, 0.055 * s, 0.055 * s, BRASS); const side = norm(cross(n, Math.abs(n[1]) > 0.9 ? [1, 0, 0] : UP)), up = norm(cross(side, n));
      let p = b; for (let i = 1; i <= 7; i++) { const q = i / 7 * Math.PI * 1.25, e = add(b, add(mul(n, Math.sin(q) * 0.5 * s), mul(up, (Math.cos(q) - 1) * 0.42 * s))); stick(c, p, e, 0.07 * s * (1.2 - i * 0.1), 0.07 * s * (1.2 - i * 0.1), mul(BRASS, 1.2)); p = e; }
    }
    return b;
  };
  /** His sou'wester, wherever it is; {at} is the middle of its brim. */
  const hat = (c, at, H, tint = q => q) => { const on = (q, h, col) => c.boxM(add(at, K.mv(H, q)), h, H, tint(col), 1); on([0.02, 0.14, 0], [0.31, 0.1, 0.3], OIL); on([-0.02, 0.3, 0], [0.22, 0.09, 0.21], mul(OIL, 1.1)); on([-0.26, 0.02, 0], [0.22, 0.04, 0.36], mul(OIL, 0.85)); on([0.34, 0.09, 0], [0.12, 0.03, 0.27], mul(OIL, 0.9)); };
  /** An Endborn who was once somebody's lighthouse keeper: his coat and his hat, and eyes that have not opened in years. Returns his places. */
  const keeper = (c, pos, yaw, p, t, light = 0.62, hurt = 0) => {
    const W = q => place(pos, yaw, q), dir = q => K.mv(K.rotY(-yaw), q), tint = col => hurt ? mixc(col, [1, 0.3, 0.25], 0.55 * hurt) : col;
    const hip = W(p.hip), chest = W(p.chest), head = W(p.head), up = norm(sub(chest, hip)), right = dir([0, 0, 1]), sR = add(chest, mul(right, 0.5)), sL = add(chest, mul(right, -0.5));
    const [eR, hR] = bend(sR, W(p.hr), 0.98, 1.02, dir([-0.6, -0.6, 0.7])), [eL, hL] = bend(sL, W(p.hl), 0.98, 1.02, dir([-0.6, -0.6, -0.7]));
    const jR = add(hip, mul(right, 0.2)), jL = add(hip, mul(right, -0.2)), [kR, aR] = bend(jR, W(p.fr), 0.9, 0.95, dir([1, 0, 0.1])), [kL, aL] = bend(jL, W(p.fl), 0.9, 0.95, dir([1, 0, -0.1]));
    const flesh = tint(HIDE), coat = tint(COAT);
    if (c.solid()) under(c, light, () => {
      for (const [j, k, a] of [[jR, kR, aR], [jL, kL, aL]]) { stick(c, j, k, 0.12, 0.12, flesh); stick(c, k, a, 0.1, 0.1, flesh); c.box(add(a, dir([0.12, 0.07, 0])), 0.24, 0.08, 0.13, yaw, 0, 0, mul(flesh, 0.7), 1); }
      // the coat: narrow at the shoulders, wide at the hem, and the hem in strips
      const M = K.along(up), at = k => lerp(hip, chest, k), layer = (k, w, d, col) => c.boxM(at(k), [0.2, d, w], K.mm(M, K.I3), col, 1);
      layer(0.02, 0.4, 0.27, coat); layer(0.35, 0.4, 0.27, coat); layer(0.7, 0.44, 0.28, coat); layer(1.02, 0.5, 0.3, coat);
      c.boxM(add(at(1.2), dir([0.03, 0, 0])), [0.1, 0.3, 0.36], M, mul(coat, 1.35), 1);
      for (let i = 0; i < 4; i++) c.boxM(add(at(0.05 + i * 0.27), dir([0.29, 0, i % 2 ? 0.13 : -0.13])), [0.045, 0.03, 0.045], M, tint(BRASS), 1);
      for (let i = 0; i < 9; i++) { const q = i * TAU / 9, o = dir([Math.cos(q) * 0.24, 0, Math.sin(q) * 0.36]), a = add(hip, o), sw = 0.12 * Math.sin(t * 0.09 + i * 1.3) + p.sway * 0.4, b = add(a, add(mul(o, 0.75 + 0.2 * hash(6, i)), dir([-sw - 0.1 * p.sway, -1.05 - 0.3 * hash(7, i), 0.05 * Math.sin(t * 0.07 + i)]))); stick(c, a, b, 0.05, 0.17, mul(coat, 0.75 + 0.3 * hash(8, i))); }
      for (const [s, e, h] of [[sR, eR, hR], [sL, eL, hL]]) { stick(c, s, e, 0.16, 0.16, coat); stick(c, e, lerp(e, h, 0.55), 0.17, 0.17, coat); stick(c, lerp(e, h, 0.5), h, 0.085, 0.085, flesh); c.boxM(lerp(e, h, 0.55), [0.05, 0.19, 0.19], K.along(sub(h, e)), tint(BRASS), 1); for (let i = -1; i <= 1; i++) stick(c, h, add(h, add(mul(norm(sub(h, e)), 0.26 - 0.1 * p.open), mul(right, i * 0.08 * (1 + p.open)))), 0.03, 0.03, mul(flesh, 1.2)); }
      stick(c, add(chest, mul(up, 0.3)), head, 0.12, 0.12, flesh);
      const H = K.mm(K.rotY(-(yaw + p.look[0])), K.rotZ(-p.look[1])), on = (q, h, col) => c.boxM(add(head, K.mv(H, q)), h, H, tint(col), 1);
      on([0.06, 0.2, 0], [0.27, 0.32, 0.25], HIDE); on([0.2, 0.0, 0], [0.18, 0.15, 0.2], mul(HIDE, 1.15));
      // shut, both of them: one was somebody's, and has a lid; the other is an enderman's, and is only a seam
      on([0.335, 0.2, 0.12], [0.012, 0.022 + 0.05 * p.open, 0.085], [0.62, 0.48, 0.42]); on([0.335, 0.2, -0.12], [0.012, 0.012, 0.1], [0.34, 0.2, 0.5]); on([0.335, -0.06, 0], [0.02, 0.014, 0.12], [0.06, 0.04, 0.08]);
      if (!p.bare) hat(c, add(head, K.mv(H, [0, 0.36, 0])), H, tint); else on([0.02, 0.54, 0], [0.24, 0.05, 0.22], mul(HIDE, 0.8));
    });
    shade(c, pos, 1.1, 0.4);
    const hook = p.has ? null : under2(c, light, () => pole(c, hR, dir(p.pole), p.grip));
    return { hR, hL, head, chest, hook, dir, W };
  };
  const under2 = (c, k, f) => { let out; under(c, k, () => { out = f(); }); return out; };
  /** Walking, over points of him: long slow steps, and the pole going before him like a stick. */
  const paces = (p, t, go) => { const s = Math.sin(t * 0.16), q = Math.cos(t * 0.16); return go <= 0 ? p : { ...p, fr: [p.fr[0] + 0.55 * s * go, Math.max(0, 0.22 * q) * go, p.fr[2]], fl: [p.fl[0] - 0.55 * s * go, Math.max(0, -0.22 * q) * go, p.fl[2]], hip: [p.hip[0], p.hip[1] - 0.05 * Math.abs(s) * go, p.hip[2]], sway: p.sway + 0.5 * go }; };
  const breath = (p, t) => { const b = Math.sin(t * 0.07); return { ...p, chest: [p.chest[0], p.chest[1] + 0.02 * b, p.chest[2]], head: [p.head[0], p.head[1] + 0.03 * b, p.head[2]], look: [p.look[0] + 0.05 * Math.sin(t * 0.045), p.look[1]] }; };

  /** The way through that he makes in the light: a slit in it, violet at the lips, and nothing behind. */
  const slit = (c, at, n, r, k, t) => {
    if (k <= 0.01) return; const b = K.basis(n), pts = 18, p = (i, s) => { const q = i / pts * TAU; return add(at, add(mul(b[0], Math.cos(q) * r * s * 0.42 * k), mul(b[1], Math.sin(q) * r * s * (0.6 + 0.4 * k)))); };
    for (let i = 0; i < pts; i++) { if (c.soft()) c.tri(at, p(i, 1), p(i + 1, 1), [0.03, 0.01, 0.06], 0.98, 0.92, 0.92); if (c.glow()) c.quad(p(i, 0.92), p(i + 1, 0.92), p(i + 1, 1.35 + 0.1 * Math.sin(i * 2 + t * 0.4)), p(i, 1.35 + 0.1 * Math.sin((i - 1) * 2 + t * 0.4)), REACH, 0.85 * k, 0.85 * k, 0, 0); }
  };
  /** His arm and his hook come out of the light over {at}, and down on it. k: how far it is down. */
  const strike = (c, at, from, t, t0, hit, end) => {
    const open = smooth(t0, t0 + 7, t) * (1 - smooth(end - 8, end, t)); if (open <= 0) return;
    const way = norm([at[0] - from[0], 0, at[2] - from[2]]), top = add(at, add(mul(way, -1.5), [0, 3.5, 0])), k = t < hit - 4 ? 0.12 * smooth(t0 + 4, hit - 6, t) - 0.1 * smooth(hit - 12, hit - 4, t) : ease.hit(clamp((t - hit + 4) / 4, 0, 1)) * (1 - smooth(end - 16, end - 4, t));
    slit(c, top, add(way, [0, -0.7, 0]), 1.25, open, t);
    const hand = lerp(add(top, mul(way, 0.1)), add(at, add(mul(way, -0.75), [0, 1.5, 0])), k), dir = norm(sub(add(at, [0, 0.35 - 0.3 * k, 0]), hand));
    if (open > 0.5) under(c, 0.95, () => { if (c.solid()) { stick(c, top, hand, 0.17, 0.17, COAT); stick(c, lerp(top, hand, 0.75), add(hand, mul(dir, 0.1)), 0.11, 0.11, HIDE); } pole(c, hand, dir, 0.2, 1.75, 1.15); });
    dust(c, at, hit, t, 1.5, 0.45); burst(c, at, hit, t, 16, 31, [0.44, 0.36, 0.3], 0.22, 0.13); flash(c, at, hit, t, REACH, 0.9);
  };
  /** Where it is about to come down: the light closes on that one place, and is there as it does. */
  const mark = (c, at, k, r = 1.5) => { if (k <= 0 || k >= 1) return; if (c.glow()) { c.ring([at[0], 0.09, at[2]], UP, r, 0.1, 0, TAU, REACH, 0.95 * Math.min(1, k * 4)); c.disc([at[0], 0.08, at[2]], UP, r * k, REACH, 0.35, 0.55); } };

  /** The four posts. One that stands between you and what you are looking at is cut off low, so it hides nothing. */
  const pillars = (c, dist) => { if (c.solid()) under(c, 0.36, () => { for (const p of POSTS) { const near = Math.hypot(p[0] - c.cam[0], p[2] - c.cam[2]) < dist * 0.82; c.box([p[0], near ? 0.35 : 2.6, p[2]], 0.3, near ? 0.35 : 2.6, 0.3, Math.PI / 4, 0, 0, mul(IRON, near ? 1.9 : 1.35), 1); c.box([p[0], 0.2, p[2]], 0.45, 0.2, 0.45, Math.PI / 4, 0, 0, BRASS, 1); if (!near) c.box([p[0], 5, p[2]], 0.45, 0.2, 0.45, Math.PI / 4, 0, 0, BRASS, 1); } }); };
  const scene = s => ({ ground: false, night: true, ...s, stage: (c, o) => { c.daylight = 0.45; (s.stage || (q => room(q, false, s.cam.yaw)))(c, o); }, draw(c, t) { c.daylight = 0.45; if (!s.stage) pillars(c, s.near === undefined ? s.cam.dist : s.near); s.draw.call(this, c, t); } });
  const O = [0, 0, 0], scenes = [];
  window.KEEP = { hat, scenes, scene, room, mirror, lens, beam, far, seen, lamplit, keeper, act, paces, breath, slit, strike, mark, pole, stick, under, polar, angle, wrap, lerp1, POSTS, POST, posts, MIRRORS, WALL, TOP, O, REST, LAMP, REACH, DARK, GOLD, BRASS, IRON, COAT, HIDE, OIL, GLASS };
}
