// Vibe's rework, sketched (docs/vibe-rework.md). Everything follows six rules, so it reads as one power:
//  1. Three colours. Cobalt is a beat that has been found, pale aqua is shaking, apricot is now (and whatever is open).
//  2. A ring closes on whoever has been touched. It is cobalt far out, aqua near, apricot as it lands: that is when to hit.
//  3. Every ring is a standing wave: it has lobes that swing in and out between points that never move. The more a thing
//     shakes, the more lobes it has: three, then four, then six, and six is open.
//  4. Nothing is jagged. Strings swing, rings breathe, sand gathers on the lines that stay still.
//  5. A door has a deep edge, six slow lobes and the other place inside it, in depth.
//  6. A hit rings on: a flash, rings running out on its plane, and the thing it struck goes on shaking.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX, hand, bodyPoint } = K;
  const DEEP = rgb(0x0a1c4e), COBALT = rgb(0x3a72ff), AQUA = rgb(0x9ff2ee), WHITE = rgb(0xf2ffff), APRICOT = rgb(0xffa552), EMBER = rgb(0x7a3a10);
  const STONE = rgb(0x7d7d80), WOOD = rgb(0x8a6238), WOOD_D = rgb(0x5a3f22), SAND = rgb(0xe9dfc0), DIRT = rgb(0x7a573a), GREY = rgb(0x8a909a);
  const N = (a, b, k) => a + (b - a) * k, k01 = x => clamp(x, 0, 1), step = (t, a, n) => k01((t - a) / n);
  const chest = (p, y = 1.12) => [p[0], p[1] + y, p[2]], yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]), BEAT = 20;
  const seen = (c, p) => norm(sub(c.camera(), p)), dayOf = c => c.daylight > 0.7;
  let day = false;

  // ---------------------------------------------------------------- waves
  /** A line of light that is smooth and round, with a dark edge so that it reads by day. */
  function line(c, pts, w, a, col) {
    if (c.solid() || a <= 0.004) return;
    if (c.soft()) { c.ribbon(pts, w * 2.1, mixc(col, col === APRICOT ? EMBER : DEEP, 0.75), a * (dayOf(c) ? 0.75 : 0.4), a * (dayOf(c) ? 0.75 : 0.4)); if (dayOf(c)) c.ribbon(pts, w, col, a * 0.8, a * 0.8); return; }
    c.ribbon(pts, w * 4, col, a * 0.16, a * 0.16); c.ribbon(pts, w * 1.15, mixc(col, WHITE, 0.3), a * 0.9, a * 0.9);
  }
  const gleam = (c, p, r, a, col = COBALT) => { if (a <= 0.01) return; if (c.soft()) c.glowAt(p, r * 0.85, mixc(col, col === APRICOT ? EMBER : DEEP, 0.7), 0.45 * a); else if (c.glow()) c.glowAt(p, r, col, a); };
  /** Rule 3: a ring about n at p whose lobes swing between still points. */
  function ring(c, p, n, r, t, o = {}) {
    if (c.solid() || r <= 0.01) return;
    const L = o.lobes || 3, a = o.a == null ? 1 : o.a, amp = (o.amp == null ? 0.09 : o.amp) * Math.sin(t * 1.25 + (o.seed || 0)), b = basis(n), S = 36 + L * 6, pts = [], ph = (o.turn || 0) + (o.seed || 0);
    if (a <= 0.004) return;
    for (let i = 0; i <= S; i++) { const g = i / S * TAU; pts.push(on(p, b, g + ph, r * (1 + amp * Math.sin(L * g)))); }
    line(c, pts, o.w || 0.035, a, o.col || AQUA);
    if (o.still !== false && c.glow()) for (let i = 0; i < 2 * L; i++) c.glowAt(on(p, b, i / (2 * L) * TAU + ph, r), 0.05 + 0.05 * r, WHITE, 0.65 * a);
  }
  /** A string from a to b, swinging between still points, thick with light. */
  function string(c, a, b, t, o = {}) {
    if (c.solid()) return;
    const L = dist(a, b), m = o.loops || Math.max(2, Math.round(L / 0.9)), S = m * 8, al = o.a == null ? 1 : o.a, [u, v] = basis(L < 1e-4 ? UP : sub(b, a)), size = o.size || 0.13;
    for (const s of o.single ? [1] : [1, -1]) { const pts = []; for (let i = 0; i <= S; i++) { const k = i / S, q = s * size * Math.sin(k * m * Math.PI) * Math.sin(t * 1.3 + (o.seed || 0)); pts.push(add(add(lerp(a, b, k), mul(u, q * 0.4)), mul(v, q))); } line(c, pts, o.w || 0.045, al * (s > 0 ? 1 : 0.6), o.col || COBALT); }
    if (c.glow()) for (let i = 0; i <= m; i++) c.glowAt(lerp(a, b, i / m), 0.14, o.dot || AQUA, 0.7 * al);
  }
  /** Rule 6: rings running out on the plane struck. e: ticks since. */
  function knock(c, p, n, e, size = 1, col = AQUA, seed = 1) {
    if (e < 0 || e > 16) return;
    n = norm(n); K.chips(c, p, n, 0, e, mixc(col, WHITE, 0.5), 7, seed, 13, 0.17 * Math.sqrt(size));
    if (c.solid()) return;
    gleam(c, p, 0.9 * size, 0.75 * Math.max(0, 1 - e / 6), col); if (c.glow()) c.glowAt(p, 0.4 * size, WHITE, Math.max(0, 1 - e / 3));
    for (let i = 0; i < 3; i++) { const q = e - i * 1.8; if (q > 0) ring(c, add(p, mul(n, 0.06 + 0.05 * i)), n, size * 0.95 * easeOut(q / 12), t0(e, i), { lobes: 3 + i + (i > 1 ? 1 : 0), amp: 0.1, a: (1 - q / 15) * (1 - 0.25 * i), col: i ? COBALT : col, w: 0.04 * Math.sqrt(size), seed: i, still: false }); }
  }
  const t0 = (e, i) => e + i * 2;
  /** One ring thrown off a palm: e ticks out, speed blocks a tick, widening as it goes. */
  function shot(c, from, to, e, o = {}) {
    const L = dist(from, to), v = o.speed || 1.6, d = norm(sub(to, from));
    if (e < 0) return;
    for (let i = 0; i < 4; i++) { const s = (e - i * 0.7) * v; if (s > 0 && s < L) ring(c, add(from, mul(d, s)), d, (0.18 + 0.09 * s) * (o.size || 1), e, { lobes: 3, a: 1 - 0.25 * i, col: i ? COBALT : o.col || AQUA, w: 0.045 - 0.008 * i, seed: i, amp: 0.13, still: i === 0 }); }
    if (e < 5) for (let i = 0; i < 2; i++) ring(c, add(from, mul(d, 0.08)), d, 0.14 + 0.09 * (e - i), e, { a: 0.8 * (1 - e / 5), lobes: 3, w: 0.026, still: false });
  }
  /**
   * Rule 2: the beat of whoever stands at p. t since it was first felt at from; hits: the ticks it was struck in time; it
   * closes every BEAT ticks (or o.every) until o.end. Returns how many have counted.
   */
  function beat(c, p, t, from, hits = [], o = {}) {
    const every = o.every || BEAT, got = hits.filter(h => t >= h).length, end = o.end == null ? 1e9 : o.end, size = o.size || 1;
    if (t < from || t > end || c.solid()) return got;
    const e = t - from, k = (e % every) / every, near = k > 0.86 || (k < 0.1 && e > every * 0.5), n = seen(c, p), q = add(p, mul(n, 0.45)), r0 = 0.62 * size, r = near ? r0 : r0 + (1 - k) * 0.95 * size, col = near ? APRICOT : mixc(COBALT, AQUA, k01(k * 1.25)), L = got > 1 ? 6 : got ? 4 : 3, a = (o.a == null ? 1 : o.a) * smooth(end, end - 4, t) * smooth(from, from + 3, t);
    ring(c, q, n, r0, t, { lobes: L, a: 0.45 * a, col: near ? APRICOT : COBALT, w: 0.022, amp: 0.05, still: false });
    ring(c, q, n, r, t, { lobes: L, a: a * (0.35 + 0.65 * k01(near ? 1 : k * 1.3)), col, w: (near ? 0.06 : 0.036) * size, amp: near ? 0.05 : 0.1, turn: 0.012 * t });
    if (near) gleam(c, q, 0.95 * size, 0.42 * a, APRICOT);
    return got;
  }
  /** Sand on a struck plate: scattered at k 0, gathered on the still lines at k 1. A square of half-width R at p. */
  const plates = new Map();
  function plate(c, p, R, k, t, o = {}) {
    if (c.solid() || (o.a != null && o.a <= 0.01)) return;
    const [m, n] = o.fig || [3, 5], num = o.count || 620, id = m * 100 + n * 10000 + num;
    let P = plates.get(id);
    if (!P) {
      const f = (x, z) => Math.cos(n * Math.PI * x / 2) * Math.cos(m * Math.PI * z / 2) - Math.cos(m * Math.PI * x / 2) * Math.cos(n * Math.PI * z / 2), h = 0.004;
      P = []; for (let i = 0; i < num; i++) { const s = [hash(17, i) * 2 - 1, hash(18, i) * 2 - 1]; let [x, z] = s; for (let j = 0; j < 26; j++) { const v = f(x, z), gx = (f(x + h, z) - v) / h, gz = (f(x, z + h) - v) / h, g = gx * gx + gz * gz + 0.6; x = clamp(x - 0.6 * v * gx / g, -1, 1); z = clamp(z - 0.6 * v * gz / g, -1, 1); } P.push([s[0], s[1], x + 0.018 * (hash(19, i) - 0.5), z + 0.018 * (hash(20, i) - 0.5)]); }
      plates.set(id, P);
    }
    const a = o.a == null ? 1 : o.a, hop = o.hop || 0, s = o.grain || 0.045, col = o.col || (c.soft() ? SAND : AQUA);
    P.forEach((g, i) => { const q = easeInOut(clamp(k * 1.35 - 0.35 * hash(21, i), 0, 1)), x = p[0] + R * N(g[0], g[2], q), z = p[2] + R * N(g[1], g[3], q), y = p[1] + 0.03 + hop * Math.abs(Math.sin(t * 0.9 + i)) * hash(22, i), w = s * (0.7 + 0.6 * hash(23, i)); c.quad([x - w, y, z - w], [x + w, y, z - w], [x + w, y, z + w], [x - w, y, z + w], col, c.soft() ? 0.85 * a : 0.3 * a, c.soft() ? 0.85 * a : 0.3 * a, c.soft() ? 0.85 * a : 0.3 * a, c.soft() ? 0.85 * a : 0.3 * a); });
  }
  const easeInOut = x => x * x * (3 - 2 * x);

  // ---------------------------------------------------------------- doors
  /**
   * Rule 5: a door at `at`, facing n, w by h (half-sizes), open 0 to 1. off: how far the other place is moved to be seen
   * through it (near door minus far door); without it the inside is only dark, with rings going down. hot: apricot, 0 to 1.
   */
  function door(c, at, n, w, h, open, t, o = {}) {
    if (open <= 0.02) return;
    n = norm(n); const flat = Math.abs(n[1]) > 0.7, u = flat ? [1, 0, 0] : UP, v = flat ? [0, 0, 1] : norm(cross(n, UP)), S = 60, amp = 0.05 * Math.sin(t * 0.55) + 0.02, k = open < 1 ? easeOut(open) * (1 + 0.08 * Math.sin(open * 9)) : 1, L = open < 0.5 ? 3 : open < 0.9 ? 4 : 6;
    const rim = f => { const p = []; for (let i = 0; i <= S; i++) { const g = i / S * TAU, m = k * f * (1 + amp * Math.sin(L * g)); p.push(add(at, add(mul(v, Math.cos(g) * w * m), mul(u, Math.sin(g) * h * m)))); } return p; };
    if (c.solid()) { if (o.off && c.hasLand && open > 0.06) { const r = rim(1); r.pop(); c.windows.push({ at, n, fan: [at, ...r], up: [], dn: [], off: o.off }); } return; }
    const a = o.a == null ? 1 : o.a, hot = o.hot || 0, col = mixc(COBALT, APRICOT, hot), sz = clamp(Math.max(w, h) / 0.9, 0.3, 1), side = dot(n, sub(c.camera(), at)) < 0 ? -1 : 1, front = mul(n, 0.025 * side), sh = p => p.map(q => add(q, front)), R = sh(rim(1)), I = sh(rim(0.8)), O = sh(rim(1.13));
    if (c.soft()) {
      if (!o.off) for (let i = 0; i < S; i++) c.tri(add(at, front), R[i], R[i + 1], DEEP, 0.95 * a, 0.8 * a, 0.8 * a);
      for (let i = 0; i < S; i++) { c.quad(R[i], I[i], I[i + 1], R[i + 1], DEEP, 0.8 * a, 0, 0, 0.8 * a); c.quad(R[i], O[i], O[i + 1], R[i + 1], hot > 0.5 ? EMBER : DEEP, 0.7 * a, 0, 0, 0.7 * a); }
      c.ribbon(R, 0.055 * sz, mixc(col, WHITE, 0.25), a * (dayOf(c) ? 0.95 : 0.5), a * (dayOf(c) ? 0.95 : 0.5)); return;
    }
    c.ribbon(O, 0.2 * sz, col, 0.14 * a, 0.14 * a); c.ribbon(R, 0.16 * sz, col, 0.4 * a, 0.4 * a); c.ribbon(R, 0.05 * sz, mixc(mixc(AQUA, APRICOT, hot), WHITE, 0.35), a, a);
    for (let i = 0; i < 2 * L; i++) c.glowAt(R[Math.round(i / (2 * L) * S)], 0.16 * sz, WHITE, 0.6 * a);
    if (!o.off) for (let i = 0; i < 3; i++) { const f = 1 - ((t * 0.03 + i / 3) % 1), p = sh(rim(f * 0.95)); c.ribbon(p, 0.03 * sz, col, 0.5 * f * a, 0.5 * f * a); }
    if (open < 0.95 || (o.flash || 0) > 0) c.glowAt(add(at, front), Math.max(w, h) * 1.1, col, 0.5 * Math.max(o.flash || 0, 1 - open) * a);
  }
  /** Opens at a over n ticks, shuts at b. */
  const gate = (t, a, b, n = 6) => step(t, a, n) * (1 - step(t, b, 4));
  /**
   * Somebody going into a door at A along da and out of one at B along db. s: blocks past the first door's face (below 0:
   * not there yet). Gives every place they must be drawn at: [place, yaw].
   */
  function cross2(s, A, da, B, db) {
    const r = [], P = (F, d) => [F[0] + d[0] * s, 0, F[2] + d[2] * s];
    if (s < 0.75) r.push([P(A, da), Math.atan2(da[2], da[0])]);
    if (s > -0.75) r.push([P(B, db), Math.atan2(db[2], db[0])]);
    return r;
  }

  // ---------------------------------------------------------------- bodies
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble'];
  const mix = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = N(a[x] || 0, b[x] || 0, k); r.y = N(a.y || 0, b.y || 0, k); return r; };
  /** Poses in order: [[tick it is reached, pose, ticks it takes], ...]. */
  const act = (t, keys) => { let p = keys[0][1]; for (let i = 1; i < keys.length; i++) { const [at, q, n = 5] = keys[i]; if (t > at - n) p = mix(p, q, smooth(at - n, at, t)); } return p; };
  const EASY = { raiseR: 0.1, raiseL: 0.16, spreadR: 0.12, spreadL: 0.12, lean: -0.03, legR: 0.1, legL: -0.12 };
  const FEEL = { raiseR: 0.35, raiseL: 1.35, spreadR: 0.2, spreadL: 0.12, lean: -0.08, legR: -0.25, legL: 0.3, headPitch: 0.05 };
  const COCK = { raiseR: -0.5, raiseL: 0.9, spreadR: 0.2, spreadL: 0.1, lean: -0.16, legR: -0.3, legL: 0.32 };
  const PALM = { raiseR: 1.6, raiseL: -0.4, spreadR: -0.05, spreadL: 0.25, lean: 0.2, legR: -0.48, legL: 0.46, headPitch: -0.12, y: -0.05 };
  const PALM_L = { raiseR: -0.4, raiseL: 1.6, spreadR: 0.25, spreadL: -0.05, lean: 0.18, legR: 0.42, legL: -0.46, headPitch: -0.1, y: -0.05 };
  const LOCK = { raiseR: 1.57, raiseL: 1.45, spreadR: -0.05, spreadL: -0.2, lean: 0.04, legR: -0.4, legL: 0.4, y: -0.04 };
  const PULL = { raiseR: 1.45, raiseL: 1.45, spreadR: 0.85, spreadL: 0.85, lean: -0.12, legR: -0.3, legL: 0.35, y: -0.03 };
  const SHUT = { raiseR: 1.45, raiseL: 1.45, spreadR: -0.2, spreadL: -0.2, lean: 0.12, legR: -0.3, legL: 0.35 };
  const LOW = { raiseR: 1.1, raiseL: 1.1, spreadR: 0.5, spreadL: 0.5, lean: 0.75, legR: -0.6, legL: 0.75, headPitch: -0.5, y: -0.2 };
  const CALL = { raiseR: 2.8, raiseL: 2.8, spreadR: 0.35, spreadL: 0.35, lean: -0.14, headPitch: -0.35, legR: -0.12, legL: 0.16 };
  const TOUCH = { raiseR: 1.0, raiseL: 0.3, spreadR: 0.05, spreadL: 0.3, lean: 0.92, legR: -0.7, legL: 1.05, headPitch: -0.1, y: -0.32 };
  const KICK = { raiseR: 0.5, raiseL: 0.7, spreadR: 0.7, spreadL: 0.6, lean: -0.45, legR: 1.6, legL: -0.12, headPitch: 0.35 };
  const stride = (s, k = 1) => ({ raiseR: 0.9 * Math.sin(s) * k, raiseL: -0.9 * Math.sin(s) * k, spreadR: 0.1, spreadL: 0.1, lean: 0.2 * k, legR: -0.95 * Math.sin(s) * k, legL: 0.95 * Math.sin(s) * k, headPitch: -0.16 * k });
  const at = (p, pose) => [p[0], p[1] + (pose.y || 0), p[2]];
  const hero = (c, p, yaw, pose, kind = 'hero') => { K.figure(c, kind, at(p, pose), yaw, pose); return hand(at(p, pose), yaw, pose); };
  /** A body drawn as light: a ghost, a shaken body's blur, a blow that hasn't been thrown yet. */
  const ghost = (c, kind, p, yaw, pose, col, a) => { if (c.solid() || a <= 0.01) return; const soft = c.soft(); if (dayOf(c)) a *= 0.75; K.figure({ solid: () => true, boxM: (o, h, M) => c.boxM(o, mul(h, 1.02), M, soft ? mixc(col, DEEP, dayOf(c) ? 0.25 : 0.5) : col, a * (soft ? 0.45 : 0.3)) }, kind, p, yaw, Object.assign({}, pose, { hurt: 0 })); };
  const STANCE = (z, t, s) => z ? { raiseR: 1.35 + 0.05 * Math.sin(t * 0.13 + s), raiseL: 1.4 + 0.05 * Math.cos(t * 0.11 + s), lean: 0.05, legR: 0.08, legL: -0.08 } : { raiseR: 0.5, raiseL: 1.35, spreadL: 0.1, lean: 0.02, legR: -0.1, legL: 0.1 };
  /**
   * A foe. o.hits: ticks it is struck; o.shake: how hard it shakes now (0 to 1); o.open: the tick it opened; o.down: the
   * tick it is knocked down, along o.dir by o.push; o.walk: [from, to, place]; o.pose: over everything else. Returns its chest.
   */
  function foe(c, kind, p, yaw, t, o = {}) {
    const z = kind !== 'skeleton', s = hash(Math.round(p[0] * 9), Math.round(p[2] * 9)) * 9;
    let q = p, pose = STANCE(z, t, s), sh = o.shake || 0;
    if (o.walk && t > o.walk[0]) { const k = step(t, o.walk[0], o.walk[1] - o.walk[0]), g = k < 1 ? Math.sin(t * 0.5) * 0.45 : 0; q = lerp(p, o.walk[2], k); pose.legR = g; pose.legL = -g; }
    if (o.pose) pose = Object.assign(pose, o.pose);
    for (const h of o.hits || []) { const e = t - h; if (e >= 0 && e < 9) { pose = mix(pose, { raiseR: 0.8, raiseL: 0.8, spreadR: 0.8, spreadL: 0.8, lean: -0.38, headPitch: -0.35, legR: 0.3, legL: -0.2 }, (1 - e / 9) ** 2); pose.hurt = Math.max(0, 0.8 - e / 7); } if (e >= 0) sh = Math.max(sh, 1 - e / 22); }
    const open = o.open != null && t >= o.open && t < o.open + (o.openFor || 80);
    if (open) { const j = Math.sin(t * 0.35); pose = mix(pose, { raiseR: 0.4, raiseL: 0.4, spreadR: 0.55, spreadL: 0.55, lean: -0.1 + 0.05 * j, roll: 0.08 * j, headPitch: -0.2, legR: 0.12, legL: -0.12 }, smooth(o.open, o.open + 6, t)); }
    if (o.down != null && t >= o.down) {
      const e = t - o.down, k = easeOut(e / 13), d = norm(o.dir || [1, 0, 0]), push = o.push == null ? 1.8 : o.push, sg = dot(d, [-Math.cos(yaw), 0, -Math.sin(yaw)]) >= 0 ? -1 : 1;
      q = add(add(q, mul(d, push * k)), [0, 0.14 * k + 3 * (o.high || 0.5) * k * (1 - k), 0]);
      pose = { raiseR: 1.1 + 1.2 * k, raiseL: 0.7 + 1.5 * k, spreadR: 0.8, spreadL: 0.6, lean: 0.12 * sg, tumble: 1.45 * k * sg, legR: 0.4 * (1 - k) + 0.12, legL: -0.15, headPitch: 0.2, hurt: Math.max(0, 1 - e / 9) };
    }
    K.figure(c, kind, q, yaw, pose);
    if (sh > 0.02 || open) { const w = norm(cross(UP, seen(c, chest(q)))), m = (open ? 0.13 : 0.02 + 0.09 * sh) * Math.sin(t * 2.3 + s); for (const g of [1, -1]) ghost(c, kind, add(q, mul(w, g * m)), yaw, pose, open ? APRICOT : AQUA, open ? 0.7 * smooth(o.open + (o.openFor || 80), o.open + (o.openFor || 80) - 8, t) : 0.75 * sh); }
    const C = o.down != null && t >= o.down + 6 ? add(q, [0, 0.35, 0]) : bodyPoint(q, yaw, [0, 1.08, 0], pose.lean || 0);
    if (open && !(o.down != null && t > o.down)) { const e = t - o.open, n = seen(c, C); ring(c, add(C, mul(n, 0.4)), n, 0.72 + 0.03 * Math.sin(t * 0.6), t, { lobes: 6, col: APRICOT, a: 0.85 * smooth(o.open + (o.openFor || 80), o.open + (o.openFor || 80) - 8, t), w: 0.045, amp: 0.12, turn: t * 0.01 }); if (e < 12) knock(c, add(C, mul(n, 0.3)), n, e, 1.15, APRICOT, 4); }
    return C;
  }
  /** The bands: n of them round the forearms, from the wrists up, right and left in turn. lit of them are on. */
  function bands(c, p, yaw, pose, lit, t, col = AQUA) {
    if (c.solid()) return;
    const q = at(p, pose);
    for (let i = 0; i < Math.ceil(lit); i++) {
      const s = i % 2 ? -1 : 1, k = Math.min(1, lit - i), h = hand(q, yaw, pose, s), sh = bodyPoint(q, yaw, [0, 22 * PX, s * 6 * PX], pose.lean || 0), d = norm(sub(sh, h)), m = add(h, mul(d, 0.13 + 0.125 * Math.floor(i / 2)));
      ring(c, m, d, 0.165 + 0.02 * Math.sin(t * 0.4 + i), t, { lobes: 3, a: k, col, w: 0.022, amp: 0.1, seed: i, still: false }); if (c.glow()) c.glowAt(m, 0.3, col, 0.16 * k);
    }
  }
  /** Bands for hits in time: how many are on at t, starting with n. */
  const worn = (t, n, hits, max = 9) => Math.min(max, n + hits.filter(h => t >= h + 1).length);

  // ---------------------------------------------------------------- things
  const block = (c, p, col, h = [0.5, 0.5, 0.5], yaw = 0) => { if (c.solid()) c.box(p, h[0], h[1], h[2], yaw, 0, 0, col, 1); };
  const wall = (c, x0, x1, z0, z1, h, col = STONE) => { if (!c.solid()) return; for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) for (let y = 0; y < h; y++) c.box([x + 0.5, y + 0.5, z + 0.5], 0.5, 0.5, 0.5, 0, 0, 0, mul(col, 0.88 + 0.2 * hash(x * 7 + z, y)), 1); };
  /** The Rift Beast: something long and low out of a worse place. bite 0 to 1. */
  function beast(c, p, yaw, t, bite = 0, run = 0, a = 1) {
    const F = rotY(-yaw), P = v => add(p, mv(F, mul(v, 1.25))), M = r => mm(F, rotZ(r)), SK = rgb(0x1a2036), SK2 = rgb(0x2b3558), h = v => mul(v, 1.25);
    if (c.solid()) {
      const b = 0.05 * Math.sin(t * 0.2);
      c.boxM(P([0, 0.78 + b, 0]), h([0.52, 0.2, 0.2]), M(0.08), SK, 1); c.boxM(P([0.36, 0.86 + b, 0]), h([0.24, 0.26, 0.25]), M(0.1), SK2, 1);
      c.boxM(P([0.84, 0.98 + b - 0.1 * bite, 0]), h([0.24, 0.12, 0.15]), M(0.25 * bite), SK2, 1); c.boxM(P([0.86, 0.8 + b - 0.16 * bite, 0]), h([0.2, 0.05, 0.12]), M(-0.55 * bite), SK, 1);
      for (const [x, z, s] of [[0.42, 0.2, 0], [0.42, -0.2, Math.PI], [-0.42, 0.18, Math.PI], [-0.42, -0.18, 0]]) { const g = run * 0.7 * Math.sin(t * 0.7 + s); c.boxM(P([x + 0.26 * Math.sin(g), 0.36, z]), h([0.075, 0.38, 0.075]), M(g), SK, 1); }
      for (let i = 0; i < 6; i++) c.boxM(P([-0.6 - 0.13 * i, 0.82 + b + 0.05 * i, 0.1 * Math.sin(t * 0.25 + i * 0.7) * i * 0.4]), h([0.08, 0.09 - 0.011 * i, 0.09 - 0.011 * i]), M(0.2), i % 2 ? SK2 : SK, 1);
      for (let i = 0; i < 5; i++) c.boxM(P([0.4 - 0.22 * i, 1.14 - 0.04 * i + b, 0]), h([0.03, 0.12, 0.03]), M(0.6), SK2, 1);
      return;
    }
    for (const z of [0.1, -0.1]) gleam(c, P([1.02, 1.06 - 0.1 * bite, z]), 0.13, a, AQUA);
    for (let i = 0; i < 4; i++) ring(c, P([0.3 - 0.24 * i, 0.8, 0]), mv(F, [1, 0, 0]), 0.36, t, { lobes: 3, col: COBALT, a: 0.65 * a, w: 0.022, seed: i, still: false });
  }

  const CAM = (x, y, dist, yaw = -1.35, pitch = 0.2, z = 0) => ({ target: [x, y, z], yaw, pitch, dist });
  const Z = 'zombie', S = 'skeleton', scenes = [];
  /**
   * What is seen through a door is drawn a little bluer than it is, so that a doorway onto the same field still reads as one.
   * A scene. cast draws everybody, and draws them again in what is seen through a door, since the other side of every door
   * here is somewhere else on the same stage. doors draws the doors.
   */
  const scene = s => scenes.push(Object.assign({
    land(c, o) { K.ground(c); if (s.stage) s.stage(c, o); }, landSky: () => day ? [[0.16, 0.34, 0.86], [0.5, 0.72, 1], 0.8] : [[0.03, 0.07, 0.24], [0.09, 0.2, 0.5], 0.9], landTint: () => day ? [0.6, 0.82, 1.15] : [0.42, 0.62, 1.05],
    inLand(c, t, w) { this.cast(c, t, w); }, draw(c, t) { day = dayOf(c); this.cast(c, t); if (this.doors) this.doors(c, t); },
  }, s));

  // ================================================================ the scenes
  {
    const A = [3.4, 1.1, -0.5], dA = norm([0.8, 0, -0.6]), B = [-3.9, 3.7, -0.8], dB = norm([0.8, 0, 0.5]);
    scene({
      id: 'beat', name: 'One beat', kind: 'The rule', length: 136, night: true, cam: CAM(-0.2, 1.8, 8.8),
      about: 'The whole power in seven seconds. A touch finds the foe\'s beat, and a ring starts closing on it. Each time it turns apricot you hit. The third one opens it, and an open foe goes through a door.',
      beats: [[0, 'A hand out. You can feel it'], [10, 'Touched. Now there\'s a ring, closing once a second'], [30, 'Apricot: hit. It shakes'], [50, 'Again. It staggers'], [70, 'Three. It\'s open'], [80, 'So is the air behind it'], [92, 'In here...'], [100, '...and out up there']],
      build: ['One Beat per foe on the server: when it started, how long it is, how many have counted', 'The client sends the ring\'s phase it saw with each blow, and the server checks it against the last second, so a bad connection loses nothing', 'Window: 5 ticks either side'],
      cast(c, t) {
        const p = [-0.7, 0, 0.1], hits = [30, 50, 70], pose = act(t, [[0, FEEL], [9, PALM_L, 3], [22, FEEL, 6], [27, COCK], [30, PALM, 2], [40, FEEL, 6], [47, COCK], [50, PALM, 2], [60, FEEL, 6], [66, COCK], [70, { ...PALM, lean: 0.3 }, 2], [79, SHUT, 5], [86, PULL, 5], [89, COCK, 3], [92, { ...PALM, lean: 0.34 }, 2], [118, EASY, 10]]), H = hero(c, p, 0, pose), H2 = hand(at(p, pose), 0, pose, -1), f = [1.6, 0, 0];
        bands(c, p, 0, pose, worn(t, 0, hits), t);
        if (t < 92) { const C = foe(c, Z, f, Math.PI, t, { hits: [11, ...hits], open: 70 }); beat(c, C, t, 10, hits, { end: 72 }); shot(c, t < 20 ? H2 : H, C, t - (t < 20 ? 9 : t < 40 ? 29 : t < 60 ? 49 : 69), { size: 0.8 }); [11, 30, 50, 70].forEach((h, i) => knock(c, add(C, [-0.28, 0, 0]), [-1, 0, 0], t - h, 0.8 + 0.15 * i, i ? APRICOT : AQUA, i)); return; }
        const e = t - 92, v = 0.34, d0 = dist([f[0], 0, f[2]], [A[0], 0, A[2]]), s = v * e - d0, fly = { raiseR: 0.9, raiseL: 1.2, spreadR: 0.9, spreadL: 0.8, lean: -0.3, tumble: -0.5 - 0.05 * e, legR: 0.7, legL: 0.3 };
        shot(c, H, chest(f), e + 1, { size: 1.2 }); knock(c, [f[0] - 0.28, 1.1, 0], [-1, 0, 0], e, 1.6, APRICOT, 7);
        if (s < 0.75) { const q = lerp(f, [A[0], 0, A[2]], (s + d0) / d0); foe(c, Z, [q[0], 0.1 + 0.02 * e, q[2]], Math.PI, t, { pose: fly, open: 70 }); }
        if (s > -0.75) { const g = Math.max(0, s / v), h = 2.6 - 0.035 * g * g, land = Math.sqrt(2.6 / 0.035), hit = g >= land, q = [B[0] + dB[0] * Math.min(s, land * v), Math.max(0.14, h), B[2] + dB[2] * Math.min(s, land * v)]; foe(c, Z, q, Math.PI, t, { pose: hit ? { tumble: -1.45, raiseR: 2, raiseL: 1.8, spreadR: 0.8, spreadL: 0.6 } : { ...fly, tumble: -0.9 - 0.06 * g } }); knock(c, [q[0], 0.06, q[2]], UP, g - land, 1.8, AQUA, 9); }
      },
      doors(c, t) { const o = gate(t, 78, 112, 8), off = sub(A, B); door(c, A, dA, 0.95, 1.25, o, t, { off, hot: fade(t - 78, 16, 2, 10) }); door(c, B, dB, 0.95, 1.25, o, t, { off: mul(off, -1), hot: fade(t - 78, 16, 2, 10) }); },
    });
  }

  scene({
    id: 'step', name: 'They fall into step', kind: 'The rule, on a crowd', length: 132, night: true, cam: CAM(0.4, 1.0, 9.4, -1.3, 0.34),
    about: 'Four foes, four beats, all at odds. Both palms to the ground, and they catch each other\'s, the way two clocks on one wall end up ticking together. After that one blow counts on all of them.',
    beats: [[0, 'Four beats, all different'], [32, 'Both palms, low and wide'], [40, 'Now there is only one'], [60, 'Hit one. They all shake'], [80, 'Again'], [100, 'All four open']],
    build: ['Foes within 4 blocks of each other share the oldest one\'s Beat object', 'The figure on the ground is the drawing of the shared beat: more foes, a busier figure'],
    cast(c, t) {
      const p = [-2.6, 0, 0], T = [60, 80, 100], pose = act(t, [[0, FEEL], [30, { ...CALL, raiseR: 2, raiseL: 2, headPitch: 0 }, 8], [34, LOW, 3], [46, FEEL, 8], [57, COCK], [60, PALM, 2], [70, FEEL, 6], [77, COCK], [80, PALM, 2], [90, FEEL, 6], [97, COCK], [100, { ...PALM, lean: 0.3 }, 2], [122, EASY, 12]]), H = hero(c, p, 0, pose), P = [[0.6, 0, 0.1], [2.2, 0, -1.6], [2.4, 0, 1.6], [3.9, 0, -0.1]], own = [6, 13, 1, 18], len = [20, 17, 23, 15];
      plate(c, [1.9, 0, 0], 3.2, smooth(36, 62, t), t, { a: smooth(34, 40, t) * (1 - smooth(120, 132, t)), hop: 0.14 * (1 - smooth(36, 70, t)) + 0.1 * Math.max(...T.map(x => fade(t - x, 10, 1, 8))), count: 900 });
      if (t > 33 && t < 52) for (let i = 0; i < 3; i++) ring(c, [p[0] + 0.7, 0.06, 0], UP, Math.max(0.01, 6 * easeOut((t - 34 - i * 2) / 14)), t, { lobes: 6, a: 1 - (t - 34) / 18, col: i ? COBALT : AQUA, w: 0.06, amp: 0.05, seed: i });
      P.forEach((q, i) => { const C = foe(c, i === 1 ? S : Z, q, Math.PI, t, { hits: T, open: 100, shake: 0.4 * fade(t - 36, 14, 3, 8) }); if (t < 40) beat(c, C, t + 60, own[i], [], { every: len[i], a: 1 - smooth(34, 39, t) }); else beat(c, C, t, 40, T, { end: 102 }); T.forEach((x, j) => knock(c, add(C, [-0.28, 0, 0]), [-1, 0, 0], t - x, (i ? 0.6 : 1) + 0.1 * j, i ? AQUA : APRICOT, i + j)); if (!i) shot(c, H, C, t - (t < 70 ? 58.5 : t < 90 ? 78.5 : 98.5), {}); });
      bands(c, p, 0, pose, worn(t, 1, T), t);
    },
  });

  scene({
    id: 'blast', name: 'Vibe Blast', kind: 'Core move, Level 1', length: 106, night: true, cam: CAM(0, 1.2, 8.8),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap'], ['hold', 'Hold'], ['down', 'In the air']] }],
    about: 'Tapped, it\'s one ring off the palm, and in time it throws. Held, it\'s the humming blast you know, which feels about for the beat and has it by the third ring. In the air it goes straight down, and you go up.',
    beatsFor: o => ({ tap: [[8, 'One ring. It finds the beat'], [30, 'In time: it throws']], hold: [[8, 'The steady blast'], [30, 'Feeling for it'], [50, 'Nearly'], [68, 'Got it: from here every ring is in time'], [88, 'Open, without a single tap']], down: [[8, 'Up'], [18, 'Straight down, both palms'], [22, 'You go up. They shake']] })[o.v],
    build: ['Hold is today\'s blast, standing string and all', 'The string turns from cobalt to aqua as it finds the beat'],
    cast(c, t) {
      const v = this.opt.v;
      if (v === 'tap') { const p = [-2.4, 0, 0], pose = act(t, [[0, FEEL], [5, COCK, 4], [8, PALM, 2], [20, FEEL, 7], [27, COCK], [30, { ...PALM, lean: 0.3 }, 2], [52, EASY, 12]]), H = hero(c, p, 0, pose), C = foe(c, Z, [1.6, 0, 0], Math.PI, t, { hits: [10], down: 30, dir: [1, 0, 0], push: 3, high: 1.2 }); bands(c, p, 0, pose, worn(t, 0, [30]), t); beat(c, C, t, 10, [], { end: 31 }); shot(c, H, C, t - 8, {}); shot(c, H, [1.6, 1.1, 0], t - 28.5, { size: 1.5 }); knock(c, [1.3, 1.1, 0], [-1, 0, 0], t - 10.5, 0.8); knock(c, [1.3, 1.1, 0], [-1, 0, 0], t - 30.5, 2, APRICOT, 3); return; }
      if (v === 'hold') {
        const p = [-2.8, 0, 0], live = t > 8 && t < 92, pose = act(t, [[0, FEEL], [8, LOCK, 4], [90, { ...LOCK, lean: -0.02 }], [102, EASY, 8]]), H = hero(c, p, 0, pose), hum = t > 68, hits = [28, 48, 68, 88], C = foe(c, Z, [2, 0, 0], Math.PI, t, { shake: live ? 0.25 + 0.5 * step(t, 10, 60) : 0, hits, open: 88 });
        if (live) { string(c, H, add(C, [-0.25, 0, 0]), t, { col: mixc(COBALT, AQUA, smooth(30, 70, t)), size: 0.12 + 0.05 * step(t, 8, 60), w: 0.05 }); for (let i = 0; i < 3; i++) { const k = ((t - 8) / 12 + i / 3) % 1; ring(c, lerp(H, C, k), [1, 0, 0], 0.26 + 0.12 * k, t, { lobes: 3 + (hum ? 3 : 0), a: 0.9 * Math.sin(k * Math.PI), col: hum ? APRICOT : AQUA, w: 0.034 }); } gleam(c, H, 0.5, 0.6, COBALT); }
        beat(c, C, t, 8, hits, { end: 90 }); hits.forEach((h, i) => knock(c, add(C, [-0.28, 0, 0]), [-1, 0, 0], t - h, 0.7 + 0.2 * i, i > 1 ? APRICOT : AQUA, i)); bands(c, p, 0, pose, worn(t, 0, hits.slice(1)), t); return;
      }
      const h = t < 8 ? 0 : t < 18 ? 1.5 * easeOut((t - 8) / 10) : t < 32 ? 1.5 + 2 * easeOut((t - 18) / 14) : Math.max(0, 3.5 - 0.03 * (t - 32) ** 2), p = [0, h, 0], pose = act(t, [[0, { ...EASY, y: 0 }], [7, { ...EASY, legR: 0.6, legL: 0.6, y: -0.15 }], [14, { ...CALL, raiseR: 1.4, raiseL: 1.4, legR: 0.8, legL: 0.4 }], [18, { raiseR: 0.25, raiseL: 0.25, spreadR: 0.25, spreadL: 0.25, lean: 0.45, legR: 0.9, legL: 0.6, headPitch: 0.4 }, 3], [30, { raiseR: 0.6, raiseL: 0.6, spreadR: 1.1, spreadL: 1.1, lean: 0.1, legR: 0.4, legL: -0.2 }, 6], [44, { ...LOW, lean: 0.4, headPitch: -0.2 }, 5], [60, EASY, 12]]), H = hero(c, p, 0, pose), H2 = hand(at(p, pose), 0, pose, -1);
      [[2, 0, -1], [-2.1, 0, 0.9], [0.8, 0, 2.2], [-1, 0, -2.2]].forEach((q, i) => { const d = norm(q), C = foe(c, i % 2 ? S : Z, q, yawTo(q, [0, 0, 0]), t, { hits: [22 + i % 2], walk: [22, 30, add(q, mul(d, 0.9))], shake: t > 22 ? 0.5 : 0 }); beat(c, C, t, 24, [], { a: 0.9 }); });
      if (t > 17 && t < 30) { const e = t - 18; for (const g of [H, H2]) string(c, g, [g[0], 0.05, g[2]], t, { a: 1 - e / 12, size: 0.1, col: AQUA }); } for (let i = 0; i < 3; i++) { const e = t - 19 - i * 2.5; if (e > 0 && e < 18) ring(c, [0, 0.07, 0], UP, 4.2 * easeOut(e / 14), t, { lobes: 6, a: 1 - e / 18, col: i ? COBALT : AQUA, w: 0.07, amp: 0.06, seed: i }); } K.chips(c, [0, 0.1, 0], UP, 19, t, DIRT, 14, 3, 18, 0.2);
    },
  });

  {
    const A = [2.7, 1.1, -0.5], dA = norm([0.8, 0, -0.6]), B = [-3.7, 1.1, -0.9], dB = norm([0.75, 0, 0.6]), F0 = [-1.6, 0.03, 0], F1 = [2.2, 4.6, 0];
    scene({
      id: 'breach', name: 'Breach', kind: 'Core move, Level 1', length: 120, night: false, cam: CAM(-0.3, 1.3, 9.6),
      options: [{ key: 'v', label: 'Press', values: [['hold', 'Hold'], ['floor', 'In the air'], ['fist', 'Right after a dodge']] }],
      camFor(o) { return o.v === 'fist' ? CAM(0.35, 1.25, 4.8, -1.45, 0.12) : o.v === 'floor' ? CAM(-0.6, 2.3, 10.6, -1.35, 0.26) : CAM(-0.4, 1.3, 9.4); },
      about: 'Tap marks, hold opens, Shift brings the wheel, as now. Two presses are new. In the air it opens under your feet and you come out still falling, on somebody. Right after a dodge it opens under the blow that missed you, and their own fist comes out behind their head.',
      beatsFor: o => ({ hold: [[8, 'The hum, and a tear at the end of it'], [26, 'Open. That\'s the far side in there'], [34, 'In'], [48, 'Out, without breaking step'], [64, 'Anyone can follow']], floor: [[14, 'Off the edge'], [18, 'It opens under you'], [25, 'Into the ground...'], [29, '...and out of the sky, at the speed you fell']], fist: [[12, 'It swings'], [18, 'You\'re not there. A door is'], [24, 'And that\'s its own fist']] })[o.v],
      build: ['A door keeps your velocity: the body\'s motion is turned from one mouth to the other and sent with its own motion payload', 'Under the blow: a pair of small doors for 12 ticks, the attack re-aimed at its owner at half as much again'],
      stage(c, o) { if (o.v === 'floor') wall(c, -5, -4, -1, 0, 5); },
      cast(c, t) {
        const v = this.opt.v;
        if (v === 'hold') {
          const go = [-1.6, 0, 0.2], d = dist(go, [A[0], 0, A[2]]), s = t < 32 ? -d : -d + 0.27 * (t - 32), k = Math.min(1, (s + d) / d), run = t > 32, out = Math.min(s, 2.6);
          if (s < 0.75) { const q = k < 1 ? lerp(go, [A[0], 0, A[2]], k) : [A[0] + dA[0] * s, 0, A[2] + dA[2] * s], pose = run ? stride(t * 0.62, 0.9) : act(t, [[0, EASY], [7, LOCK, 5], [26, LOCK], [31, PULL, 4]]), H = hero(c, q, run ? yawTo(go, A) : 0, pose); if (t > 7 && t < 28) { string(c, H, A, t, { a: 1 - smooth(24, 28, t), col: COBALT }); } bands(c, q, run ? yawTo(go, A) : 0, pose, 3, t); }
          if (s > -0.75) { const q = [B[0] + dB[0] * out, 0, B[2] + dB[2] * out], pose = s < 2.6 ? stride(t * 0.62, 0.9) : EASY, y = yawTo([0, 0, 0], dB); hero(c, q, y, pose); bands(c, q, y, pose, 3, t); }
          const d2 = 5.6, s2 = t < 46 ? -d2 : -d2 + 0.24 * (t - 46), a0 = [-2.2, 0, 1.9], y2 = yawTo(a0, A), o2 = Math.min(s2, 1.3); if (s2 < 0.75) K.figure(c, 'ally', s2 < 0 ? lerp(a0, [A[0], 0, A[2]], (s2 + d2) / d2) : [A[0] + dA[0] * s2, 0, A[2] + dA[2] * s2], y2, t > 46 ? stride(t * 0.55, 0.8) : EASY); if (s2 > -0.75) K.figure(c, 'ally', [B[0] + dB[0] * o2, 0, B[2] + dB[2] * o2], yawTo([0, 0, 0], dB), s2 < 1.3 ? stride(t * 0.55, 0.8) : EASY);
          return;
        }
        if (v === 'floor') {
          const T = 14, g = 0.045, X = N(-3.9, F0[0], step(t, 8, 12)), e = t - T, y = t < T ? 5 : 5 - g * e * e, hitT = T + Math.sqrt(5 / g), v0 = 2 * g * (hitT - T), pose = t < T ? act(t, [[0, EASY], [13, { ...EASY, lean: 0.3, legR: 0.6 }, 5]]) : { raiseR: 1.9, raiseL: 1.9, spreadR: 0.7, spreadL: 0.7, lean: 0.05, legR: 0.35, legL: -0.1, headPitch: 0.35 }, q = [X, y, 0], y2 = F1[1] + (y - 0), land = t > hitT + F1[1] / v0;
          if (t < T || y > -2) hero(c, q, 0, pose); const f = [F1[0], Math.max(0, y2), 0], T2 = hitT + F1[1] / v0; if (t > T && y < 1.9) { const P = land ? act(t, [[T2, { ...LOW, lean: 0.5, headPitch: -0.3 }], [T2 + 26, { ...LOW, lean: 0.5, headPitch: -0.3 }], [T2 + 38, EASY, 10]]) : { ...pose, legR: 0.9, legL: 0.5, raiseR: 2.4, raiseL: 2.4 }; hero(c, land ? [f[0], 0, 0] : f, 0, P); bands(c, land ? [f[0], 0, 0] : f, 0, P, 5, t); }
          foe(c, Z, [F1[0] + 0.25, 0, 0.1], Math.PI, t, { down: T2, dir: [1, 0, 0.3], push: 2.2, high: 0.7 }); foe(c, S, [F1[0] + 1.6, 0, -1.6], 2.4, t, { down: T2 + 1, dir: [0.7, 0, -0.7], push: 1.5 }); foe(c, Z, [F1[0] - 0.2, 0, 2], -1.6, t, { down: T2 + 1, dir: [-0.2, 0, 1], push: 1.4 });
          knock(c, [f[0], 0.07, 0], UP, t - T2, 2.8, APRICOT, 4); for (let i = 0; i < 2; i++) { const w = t - T2 - 2 * i; if (w > 0 && w < 18) ring(c, [f[0], 0.06, 0], UP, 3.4 * easeOut(w / 12), t, { lobes: 6, a: 1 - w / 18, w: 0.06, col: i ? COBALT : AQUA, amp: 0.05 }); } K.chips(c, [f[0], 0.1, 0], UP, T2, t, DIRT, 16, 6, 20, 0.24); return;
        }
        // their own fist: it swings along -x at where you were
        const f = [1.15, 0, 0], p = t < 15 ? [-0.35, 0, 0] : lerp([-0.35, 0, 0], [-1.35, 0, 0.75], easeOut((t - 15) / 5)), pose = act(t, [[0, FEEL], [14, FEEL], [18, { ...EASY, lean: -0.4, raiseR: 0.9, raiseL: 1.3, spreadL: 0.4, roll: 0.25 }, 3], [24, { ...PULL, lean: -0.15 }, 4], [46, EASY, 14]]);
        hero(c, p, yawTo(p, f), pose); bands(c, p, yawTo(p, f), pose, 5, t); const sw = act(t, [[0, { raiseR: 1.35, raiseL: 1.4 }], [11, { raiseR: 2.5, raiseL: 0.9, lean: -0.2 }, 7], [18, { raiseR: 1.5, raiseL: 0.3, lean: 0.35 }, 4], [30, { raiseR: 1.5, raiseL: 0.3, lean: 0.35 }], [44, { raiseR: 1.3, raiseL: 1.3, lean: 0 }, 8]]);
        foe(c, Z, f, Math.PI, t, t < 23 ? { pose: sw } : { hits: [23], down: 25, dir: [-0.3, 0, -1], push: 1.2, pose: sw });
        if (c.solid() && t > 18.5 && t < 27) { const k = easeOut((t - 18.5) / 4), x = f[0] + 1.02 - 0.62 * k * (1 - smooth(24, 27, t)); c.box([x + 0.28, 1.66, 0.02], 0.28, 0.11, 0.11, 0, 0, 0, rgb(0x4f8a4a), 1); } knock(c, [f[0] + 0.27, 1.66, 0], [1, 0, 0], t - 23, 0.8, APRICOT, 3);
      },
      doors(c, t) {
        const v = this.opt.v, off = sub(A, B);
        if (v === 'hold') { const o = gate(t, 12, 92, 14), hot = fade(t - 14, 24, 8, 12); door(c, A, dA, 0.95, 1.25, o, t, { off, hot }); door(c, B, dB, 0.95, 1.25, o, t, { off: mul(off, -1), hot }); }
        else if (v === 'floor') { const o = gate(t, 17, 40, 5), w = sub(F0, F1); door(c, F0, UP, 1.0, 1.0, o, t, { off: w, hot: 1 - step(t, 18, 14) }); door(c, F1, UP, 1.0, 1.0, o, t, { off: mul(w, -1), hot: 1 - step(t, 18, 14) }); }
        else { const o = gate(t, 15, 32, 3); door(c, [0.42, 1.28, -0.02], norm([0.9, 0, 0.45]), 0.34, 0.34, o, t, { hot: 0.6 }); door(c, [2.02, 1.66, 0.02], norm([-0.9, 0, 0.5]), 0.34, 0.34, o, t, { hot: 0.6 }); }
      },
    });
  }

  scene({
    id: 'read', name: 'Read the Vibe', kind: 'Core move, Level 3', length: 112, night: true, cam: CAM(0.6, 1.2, 8, -1.2, 0.2),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap: what happened here'], ['hold', 'Hold: through walls'], ['next', 'Right after a dodge']] }],
    camFor(o) { return o.v === 'hold' ? CAM(1.6, 1.4, 9.4, -0.55, 0.2) : o.v === 'next' ? CAM(0.2, 1.15, 5.6, -1.4, 0.12) : CAM(0.8, 1.1, 7.4, -1.25, 0.18); },
    about: 'The one that sees. A hand on the ground plays back what happened there, as it does now. Held, every beat within 32 blocks shows through the walls. Right after a dodge, their next blow hangs in the air before they\'ve thrown it.',
    beatsFor: o => ({ tap: [[10, 'A hand on the ground'], [24, 'There were two of them'], [44, 'And this is what it did']], hold: [[8, 'Eyes shut'], [18, 'Three of them back there. The slow one is big']], next: [[8, 'You see it first'], [28, 'Then it happens, exactly like that'], [34, 'You\'re not there'], [48, 'It\'s your turn']] })[o.v],
    build: ['Visions, traces and block history all stay as they are', 'Their next blow: the attack goal\'s own swing, asked for early and drawn as a ghost; it can still miss'],
    stage(c, o) { if (o.v === 'hold') wall(c, 1, 1, -4, 3, 4); },
    cast(c, t) {
      const v = this.opt.v, lunge = e => ({ raiseR: N(2.4, 1.2, easeOut(e / 6)), raiseL: 0.8, lean: N(-0.15, 0.4, easeOut(e / 6)), legR: -0.4, legL: 0.5 });
      if (v === 'tap') {
        const p = [-2.1, 0, 0.5], pose = act(t, [[0, EASY], [10, TOUCH, 7], [92, TOUCH], [106, EASY, 10]]), H = hero(c, p, 0, pose), a = fade(t - 18, 78, 8, 12), L = (t - 24) % 40, e = L - 20, x = N(3.4, 2.1, easeInOut(step(L, 0, 20)));
        for (let i = 0; i < 4; i++) { const w = t - 10 - i * 5; if (w > 0 && w < 26) ring(c, [H[0], 0.05, H[2]], UP, 5 * easeOut(w / 24), t, { lobes: 6, a: 0.8 * (1 - w / 26), col: i ? COBALT : AQUA, w: 0.045, amp: 0.05, seed: i }); } plate(c, [H[0] + 2, 0, H[2] - 0.4], 2.6, smooth(12, 40, t), t, { a: 0.8 * a, hop: 0.05, fig: [2, 5] });
        if (t > 18) { const g = (e > 0 ? lunge(e) : { ...STANCE(true, t, 1), legR: 0.4 * Math.sin(L * 0.5), legL: -0.4 * Math.sin(L * 0.5) }), f = 0.75 + 0.25 * Math.sin(t * 1.9); ghost(c, Z, [x, 0, -0.2], Math.PI, g, COBALT, 1.5 * a * f); ghost(c, 'ally', [1.0, 0, -0.1], 0, e > 3 ? { raiseR: 0.9, raiseL: 0.9, lean: -0.35 * fade(e - 3, 14, 2, 8), spreadR: 0.4, spreadL: 0.4, headPitch: -0.2 } : { raiseR: 0.5, raiseL: 0.8 }, e > 3 && e < 12 ? APRICOT : AQUA, 1.5 * a * f); if (e > 0) string(c, [x - 0.4, 1.3, -0.15], [1.2, 1.2, -0.1], t, { a: 0.8 * a, size: 0.06, w: 0.025, loops: 3, col: AQUA }); if (e > 3) knock(c, [1.25, 1.2, -0.1], [1, 0, 0], e - 3, 0.8, APRICOT, 2); }
        return;
      }
      if (v === 'hold') {
        const p = [-2.6, 0, 0], pose = act(t, [[0, EASY], [8, { raiseR: 1.3, raiseL: 1.3, spreadR: 0.6, spreadL: 0.6, lean: -0.05, headPitch: 0.35 }]]); hero(c, p, 0, pose); bands(c, p, 0, pose, 3, t);
        const P = [[[4, 0, -2.2], Z, 0, 14, 0.8], [[4.6, 0, 0.3], S, 6, 20, 1], [[5.2, 0, 2.6], Z, 3, 32, 1.5]]; for (const [q, k, s] of P) foe(c, k, q, Math.PI, t, {});
        // each beat is drawn on the near side of the wall, where the sight line to it crosses
        const cam = c.camera(); if (!c.inLand) for (const [q, , s, ev, z] of P) { const C = chest(q, 1.1 * (z > 1.2 ? 1.2 : 1)), k = (0.86 - cam[0]) / (C[0] - cam[0]), g = add(cam, mul(sub(C, cam), k)), a = smooth(10, 22, t); beat(c, sub(g, mul(seen(c, g), 0.42)), t + 40, s, [], { every: ev, size: k * z, a }); gleam(c, g, 0.6 * k * z, 0.3 * a, COBALT); }
        for (let i = 0; i < 3; i++) { const w = (t + i * 12) % 36; if (t > 8 && t - 8 > (t + i * 12) % 36) ring(c, [p[0], 0.05, p[2]], UP, 0.3 + 0.2 * w, t, { lobes: 6, a: 0.7 * (1 - w / 36), col: COBALT, w: 0.045, amp: 0.04 }); } return;
      }
      const f = [1.05, 0, 0], T = 28, step2 = t > T - 5, p = step2 ? lerp([-0.45, 0, 0], [-0.35, 0, -1.0], easeOut((t - T + 5) / 6)) : [-0.45, 0, 0], pose = act(t, [[0, FEEL], [T - 5, FEEL], [T, { ...EASY, lean: -0.2, roll: 0.3, raiseR: 0.7, raiseL: 0.9, spreadL: 0.4 }], [44, COCK, 6], [48, PALM, 2], [70, EASY, 14]]), y = step2 ? yawTo(p, f) : 0; const H = hero(c, p, y, pose); bands(c, p, y, pose, 3, t);
      const sw = e => act(e, [[0, { raiseR: 1.35, raiseL: 1.4 }], [10, { raiseR: 2.6, raiseL: 1.0, lean: -0.2 }, 8], [15, { raiseR: 1.0, raiseL: 0.4, lean: 0.4 }, 4], [30, { raiseR: 1.3, raiseL: 1.3 }, 10]]);
      foe(c, Z, f, Math.PI, t, t < 48 ? { pose: sw(t - 14) } : { down: 48, dir: [1, 0, 0.6], push: 2.4, high: 0.8, pose: sw(30) }); if (t > 4 && t < 34) { const e = Math.min(20, t - 2); ghost(c, Z, [f[0] - 0.04, 0, 0.02], Math.PI, { legR: 0.08, legL: -0.08, ...sw(e) }, APRICOT, 1.8 * fade(t - 4, 30, 3, 8)); const h = hand(f, Math.PI, sw(Math.min(e, 16))), pts = []; for (let i = 0; i <= 14; i++) pts.push(hand(f, Math.PI, sw(N(8, Math.min(e, 16), i / 14)))); if (e > 8) line(c, pts, 0.05, 0.9 * fade(t - 10, 24, 2, 8), APRICOT); if (c.glow()) c.glowAt(h, 0.22, APRICOT, 0.8 * fade(t - 4, 30, 3, 8)); } shot(c, H, chest(f), t - 47.4, {}); knock(c, [f[0] - 0.2, 1.1, -0.2], [-0.8, 0, -0.6], t - 48, 1.6, APRICOT, 3);
    },
  });

  scene({
    id: 'guard', name: 'Breach Guard', kind: 'Core move, Level 6', length: 112, night: true, cam: CAM(0.6, 1.2, 8, -0.95, 0.2),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap: eat and return'], ['run', 'Sprinting: run behind it']] }],
    camFor(o) { return o.v === 'run' ? CAM(-0.7, 1.1, 10, -1.2, 0.24) : CAM(0.8, 1.15, 7.6, -0.85, 0.2); },
    about: 'A round door in front of you eats what is shot at it, and each shot hangs in it as a ring you can count. Press again and they all come back out. Run behind it, and whoever it meets comes out behind you.',
    beatsFor: o => (o.v === 'tap' ? [[6, 'Up'], [18, 'One ring for every shot'], [58, 'Press again'], [60, 'Three back']] : [[8, 'Run'], [22, 'In at the front...'], [26, '...and out at the back'], [44, 'And the next']]),
    build: ['Today\'s guard and its banked rings; the walk, the run and the leave-behind are new', 'Run behind it: a pair of doors that move with you, one ahead, one 3 blocks behind'],
    cast(c, t) {
      if (this.opt.v === 'tap') {
        const p = [-2, 0, 0], pose = act(t, [[0, FEEL], [6, { ...PALM_L, lean: -0.02, raiseR: 0.4 }, 4], [54, { ...PALM_L, lean: -0.02, raiseR: 0.4 }], [58, { ...PALM, lean: 0.28 }, 3], [80, EASY, 14]]), H = hero(c, p, 0, pose), G = [-0.9, 1.25, 0], shots = [16, 26, 36], P = [[4.4, 0, -1.4], [5, 0, 0.2], [4.4, 0, 1.6]]; bands(c, p, 0, pose, 5, t);
        P.forEach((q, i) => { foe(c, S, q, Math.PI + 0.02, t, { hits: [], down: 64 + i * 1.5, dir: [1, 0, 0.2 * (i - 1)], push: 1.8 }); const a = chest(q, 1.35), g = add(G, [0, 0.12 * (i - 1), 0.18 * (i - 1)]), k = (t - shots[i] + 8) / 8, b = (t - 59 - i * 1.5) / 5; if (k > 0 && k < 1) K.arrow(c, lerp(a, g, k), sub(g, a)); if (b > 0 && b < 1) K.arrow(c, lerp(g, a, b), sub(a, g)); if (b > 0 && b < 1.6) shot(c, g, a, b * 5, { speed: 1.2, size: 0.7 }); knock(c, g, [1, 0, 0], t - shots[i], 0.55, AQUA, i); });
        const o = gate(t, 5, 68, 5), n = shots.filter(s => t >= s).length; for (let i = 0; i < n; i++) if (t < 59 + i * 1.5) ring(c, add(G, [-0.05, 0, 0]), [1, 0, 0], (0.28 + 0.2 * i) * o, t, { lobes: 3 + i, col: t > 55 ? APRICOT : AQUA, w: 0.045, seed: i }); door(c, G, [1, 0, 0], 0.92, 0.92, o, t, { a: 0.75, hot: fade(t - 56, 12, 2, 6) }); return;
      }
      const X = t < 8 ? -4.2 : Math.min(3.4, -4.2 + 0.17 * (t - 8)), run = t > 8 && X < 3.4, pose = run ? { ...stride((X + 5) * 2.4, 0.9), raiseL: 1.5, spreadL: 0 } : act(t, [[0, FEEL], [54, FEEL], [66, EASY, 10]]); hero(c, [X, 0, 0], 0, pose); bands(c, [X, 0, 0], 0, pose, 5, t);
      [[-0.6, 0, 0], [1.9, 0, 0.1]].forEach((q, i) => { const T = 8 + (q[0] - 0.95 + 4.2) / 0.17; if (t < T + 2) foe(c, i ? S : Z, q, Math.PI, t, {}); if (t > T - 2) { const b = [q[0] - 3.7, 0, q[2]]; foe(c, i ? S : Z, b, Math.PI, t, { down: T, dir: [-0.8, 0, 0.7], push: 1.5, high: 0.8 }); knock(c, chest(b), [-0.8, 0, 0.6], t - T, 0.9, AQUA, i); } });
    },
    doors(c, t) { if (this.opt.v !== 'run') return; const X = t < 8 ? -4.2 : Math.min(3.4, -4.2 + 0.17 * (t - 8)), o = gate(t, 3, 56, 5), A = [X + 0.95, 1.1, 0], B = [X - 2.75, 1.1, 0]; door(c, A, norm([1, 0, 0]), 0.95, 1.2, o, t, { off: sub(A, B) }); door(c, B, norm([-0.75, 0, 0.66]), 0.95, 1.2, o, t, { off: sub(B, A) }); },
  });

  {
    const H0 = 6.2, P = [[1.1, 0, -1.5], [3, 0, -0.2], [1.3, 0, 1.6], [-0.4, 0, 0.1]], T = i => 34 + i * 6;
    scene({
      id: 'rift', name: 'Rift Fall', kind: 'Core move, Level 10', length: 118, night: true, cam: CAM(0.2, 2.9, 12.4, -1.25, 0.2),
      options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap'], ['turn', 'Sneaking: turned over']] }],
      about: 'A ring fills on the ground for a second. Then the floor opens under every foe still in it, and the sky opens over it. Turned over, the ground does the throwing.',
      beatsFor: o => (o.v === 'tap' ? [[8, 'Both hands up. The sky tears'], [14, 'One second to get out of the ring'], [34, 'The floor opens, foe by foe'], [44, 'And here they come']] : [[8, 'Both hands down'], [34, 'Up they go'], [58, 'And down']]),
      build: ['Today\'s move and its telegraph; the floor that stays open and the turned one are new'],
      cast(c, t) {
        const p = [-3.8, 0, 0.6], turn = this.opt.v === 'turn', pose = turn ? act(t, [[0, FEEL], [14, LOW, 7], [32, LOW], [36, CALL, 3], [60, CALL], [76, EASY, 12]]) : act(t, [[0, FEEL], [10, CALL, 6], [32, CALL], [36, { ...LOW, lean: 0.4 }, 4], [60, EASY, 14]]), H = hero(c, p, 0, pose), H2 = hand(at(p, pose), 0, pose, -1), Q = [1.25, 0, 0.05]; bands(c, p, 0, pose, 5, t);
        if (!turn && t > 8 && t < 24) for (const h of [H, H2]) string(c, h, [Q[0] - 2, H0, 0], t, { a: 1 - smooth(18, 24, t), size: 0.16 });
        const f = step(t, 14, 20); if (t > 12 && t < 40) { ring(c, [Q[0], 0.06, Q[2]], UP, 3.3, t, { lobes: 6, a: 0.9 * (1 - smooth(36, 40, t)), col: COBALT, w: 0.05, amp: 0.03 }); ring(c, [Q[0], 0.06, Q[2]], UP, 3.3 * f, t, { lobes: 6, a: 1 - smooth(36, 40, t), col: f > 0.9 ? APRICOT : AQUA, w: 0.06, amp: 0.04 }); if (c.soft()) c.disc([Q[0], 0.035, Q[2]], UP, 3.3 * f, DEEP, 0.35 * (1 - smooth(36, 40, t)), 0.15 * (1 - smooth(36, 40, t))); }
        P.forEach((q, i) => {
          const k = i === 2 ? S : Z, e = t - (turn ? 34 : T(i)), fall = { raiseR: 2.5, raiseL: 2.4, spreadR: 0.6, spreadL: 0.6, legR: 0.4, legL: -0.2, lean: 0.05, headPitch: -0.3 };
          if (e < 0) { foe(c, k, q, yawTo(q, p), t, { shake: turn ? 0.5 * step(t, 22, 12) : 0 }); return; }
          if (turn) { const g = 0.03, v = 0.72 - 0.05 * i, y = Math.max(0.14, v * e - g * e * e), L = v / g; foe(c, k, [q[0], y, q[2]], yawTo(q, p), t, { pose: e < L ? { ...fall, tumble: 0.07 * e } : { tumble: -1.45, raiseR: 2, raiseL: 1.8, spreadR: 0.8 } }); knock(c, [q[0], 0.06, q[2]], UP, e, 1.6, APRICOT, i); if (e < 14) string(c, [q[0], 0.05, q[2]], [q[0], y, q[2]], t, { a: 1 - e / 14, col: AQUA }); knock(c, [q[0], 0.06, q[2]], UP, e - L, 1.5, AQUA, i + 5); return; }
          const y = -0.035 * e * e, Y = H0 + y, v = 0.07 * Math.sqrt(1.9 / 0.035); if (y > -2.2) foe(c, k, [q[0], y, q[2]], yawTo(q, p), t, { pose: fall }); if (y < (c.inLand ? 0.3 : -1.2)) { const L = Math.sqrt(H0 / 0.035), dn = e >= L; foe(c, k, [q[0], Math.max(0.14, Y), q[2]], yawTo(q, p), t, { pose: dn ? { tumble: -1.45, raiseR: 2, raiseL: 1.8, spreadR: 0.8 } : { ...fall, tumble: -0.5 * step(e, 6, 8) } }); if (!dn && Y > 0.5 && Y < H0 - 3) for (const s of [-0.2, 0.2]) line(c, [[q[0] + s, Y + 1.6, q[2]], [q[0] + s, Y + 3, q[2]]], 0.03, 0.5, AQUA); knock(c, [q[0], 0.06, q[2]], UP, e - L, 2, APRICOT, i); K.chips(c, [q[0], 0.1, q[2]], UP, L, e, DIRT, 9, i, 16, 0.2); }
        });
      },
      doors(c, t) {
        if (this.opt.v === 'turn') { const o = gate(t, 34, 42, 3); P.forEach(q => door(c, [q[0], 0.03, q[2]], UP, 0.85, 0.85, o, t, { hot: 1 })); return; }
        const sky = gate(t, 12, 84, 18); door(c, [1.25, H0, 0.05], UP, 3, 3, sky, t, { off: [0, H0, 0], hot: 0.2 }); P.forEach((q, i) => door(c, [q[0], 0.03, q[2]], UP, 0.8, 0.8, gate(t, T(i) - 3, T(i) + 12, 3), t, { off: [0, -H0, 0], hot: 1 - step(t, T(i), 10) }));
      },
    });
  }

  scene({
    id: 'bands', name: 'The bands, and a body that grows', kind: 'The resource', length: 90, night: true, sway: 0.3, cam: CAM(0.1, 0.95, 4.1, -2.25, 0.2),
    options: [{ key: 'lv', label: 'Level', values: [[1, '1'], [10, '10'], [20, '20'], [30, '30']], start: 3 }],
    about: 'Each blow in time puts one band on your forearms, from the wrists up. Every one makes your rings throw further and your doors open faster. Six seconds without one and they slip off again.',
    beats: [[0, 'On they go, one for each in time'], [56, 'All of them'], [70, 'And off, if you stop']],
    build: ['Drawn on the forearms, so you see your own in first person', 'The dust under you settles into a figure from Level 10; pebbles bob on the beat at Level 30'],
    cast(c, t) {
      const lv = this.opt.lv, n = { 1: 3, 10: 5, 20: 7, 30: 9 }[lv], p = [0, 0, 0], j = lv >= 20 ? 0.03 * Math.sin(t * 2.4) : 0, pose = { raiseR: 0.75 + j + 0.04 * Math.sin(t * 0.1), raiseL: 0.85 - j, spreadR: 0.35, spreadL: 0.35, lean: -0.04, legR: 0.1, legL: -0.1, headPitch: 0.1 }, lit = t < 60 ? n * step(t, 4, 50) : n * (1 - step(t, 68, 20)); hero(c, p, 0, pose); bands(c, p, 0, pose, lit, t);
      if (lv >= 10) plate(c, p, 1.9, 0.25 + 0.75 * smooth(0, 40, t), t, { count: 520, grain: 0.028, hop: 0.03, fig: lv >= 20 ? [3, 5] : [1, 4] }); else plate(c, p, 1.1, 0, t, { count: 90, grain: 0.028, hop: 0.05 });
      if (lv === 30 && c.solid()) for (let i = 0; i < 9; i++) { const g = i / 9 * TAU + t * 0.01, r = 0.75 + 0.2 * hash(i, 3), y = 0.45 + 0.2 * hash(i, 5) + 0.09 * Math.abs(Math.cos(t * Math.PI / BEAT)); c.box([Math.cos(g) * r, y, Math.sin(g) * r], 0.05 + 0.03 * hash(i, 7), 0.05, 0.05, i, t * 0.03 + i, 0, mul(STONE, 0.8 + 0.4 * hash(i, 9)), 1); } if (lv >= 20 && c.glow()) for (const z of [-0.105, 0.105]) c.glowAt(bodyPoint(p, 0, [0.27, 1.62, z], -0.04), 0.09, AQUA, 0.9);
    },
  });

  {
    const P = [[3, 0, -1], [1.8, 0, 2.6], [-1.9, 0, 2.8], [-3.3, 0, 0], [-1.6, 0, -2.8], [1.7, 0, -2.8]], T = [30, 50, 70], D = [[2.6, 1.1, -2.6], [-3, 1.1, -2.2]], n1 = norm([-0.35, 0, 1]);
    scene({
      id: 'feedback', name: 'Feedback', kind: 'The overcharge, and its price', length: 154, night: true, cam: CAM(0, 1.2, 10.4, -1.35, 0.32),
      about: 'For eight seconds (shortened here) everything near you keeps your beat, so every blow is in time and every door is open. Then it cuts out. No beat, no doors, and you can\'t hear a thing, until a friend lands a blow beside you.',
      beats: [[0, 'One more, and the air starts to scream'], [16, 'Let go. Everything takes up your beat'], [30, 'In time'], [50, 'In time'], [70, 'All of them'], [94, 'Out of Tune. Every door slams'], [128, 'A friend gives you the beat again']],
      build: ['The Reserve\'s Overcharge: 8 safe seconds', 'Out of Tune mutes the client\'s own sound but never voice chat', 'Any friend\'s hit within 6 blocks ends it'],
      cast(c, t) {
        const p = [0, 0, 0], on1 = smooth(16, 22, t) * (1 - smooth(90, 94, t)), pose = act(t, [[0, SHUT], [14, { ...SHUT, lean: 0.2, headPitch: 0.3 }], [19, { ...PULL, spreadR: 1.3, spreadL: 1.3, lean: -0.25, headPitch: -0.4 }, 4], [27, CALL, 5], [30, LOW, 2], [42, CALL, 8], [50, LOW, 2], [62, CALL, 8], [70, LOW, 2], [88, PULL, 8], [97, { raiseR: 2.35, raiseL: 2.35, spreadR: -0.35, spreadL: -0.35, lean: 0.45, headPitch: 0.5, legR: -0.3, legL: 0.3, y: -0.05 }, 4], [126, { raiseR: 2.35, raiseL: 2.35, spreadR: -0.35, spreadL: -0.35, lean: 0.45, headPitch: 0.5, legR: -0.3, legL: 0.3, y: -0.05 }], [133, FEEL, 5]]); hero(c, p, 0, pose); bands(c, p, 0, pose, t < 94 ? 7 : t < 128 ? 0 : 7 * step(t, 130, 14), t, t < 94 && t > 14 ? mixc(AQUA, APRICOT, 0.5 + 0.5 * Math.cos((t - 30) * TAU / BEAT)) : AQUA);
        P.forEach((q, i) => { const C = foe(c, i % 3 === 1 ? S : Z, q, yawTo(q, p), t, { hits: T, open: 70, openFor: 26, down: 94 - i % 2, dir: q, push: 1.4, shake: 0.35 * on1 }); if (t > 18 && t < 72) beat(c, C, t, 10, T, {}); T.forEach((x, j) => knock(c, add(C, mul(norm(sub(chest(p), C)), 0.3)), sub(chest(p), C), t - x, 0.8 + 0.15 * j, APRICOT, i + j)); });
        T.forEach((x, i) => { for (let j = 0; j < 3; j++) { const e = t - x - j * 2.2; if (e > 0 && e < 18) ring(c, [0, 0.07, 0], UP, 5 * easeOut(e / 13), t, { lobes: 6, a: 1 - e / 18, col: j ? COBALT : APRICOT, w: 0.07, amp: 0.05, seed: j }); } }); plate(c, p, 5.2, 0.4 + 0.6 * smooth(20, 60, t), t, { a: on1, hop: 0.32 * Math.max(...T.map(x => fade(t - x, 12, 1, 10))) + 0.05, count: 1300, fig: [4, 7], grain: 0.05 });
        if (on1 > 0) { gleam(c, chest(p), 1.5, 0.35 * on1, COBALT); for (let i = 0; i < 2; i++) ring(c, chest(p), seen(c, chest(p)), 0.9 + 0.25 * i + 0.1 * Math.sin(t * 0.63), t, { lobes: 6, a: 0.7 * on1, col: i ? COBALT : AQUA, w: 0.035, seed: i }); }
        if (t > 92 && t < 130 && !c.solid()) { const a = fade(t - 92, 38, 3, 6), e = t - 92; if (c.soft()) c.shell([0, 0.9, 0], 1.5, 1.35, 1.5, Math.PI, GREY, 0.35 * a, 0.35, null, 0); for (let i = 0; i < 2; i++) { const q = []; for (let j = 0; j <= 30; j++) { const g = j / 30 * TAU; q.push([Math.cos(g) * (1.1 + 0.2 * i), 0.9 + 0.35 * i, Math.sin(g) * (1.1 + 0.2 * i)]); } line(c, q, 0.02, 0.5 * a, GREY); } if (e < 8) knock(c, [0, 0.07, 0], UP, e, 2.4, GREY, 3); }
        if (t > 100) { const k = step(t, 100, 24), q = [-4.8 + 4 * k, 0, 0.9], y = k < 1 ? 0 : -0.7, po = k < 1 ? stride(t * 0.55, 0.8) : act(t, [[124, COCK], [128, { ...LOW, raiseR: 0.9 }, 3], [146, EASY, 12]]); K.figure(c, 'ally', at(q, po), y, po); for (let i = 0; i < 3; i++) { const e = t - 128 - i * 2; if (e > 0 && e < 18) ring(c, [q[0] + 0.5, 0.06, 0.5], UP, 2.6 * easeOut(e / 12), t, { lobes: 4, a: 1 - e / 18, col: i ? AQUA : APRICOT, w: 0.055, seed: i }); } }
      },
      doors(c, t) { const o = gate(t, 20, 93, 5), off = sub(D[0], D[1]); door(c, D[0], n1, 0.9, 1.15, o, t, { off }); door(c, D[1], n1, 0.9, 1.15, o, t, { off: mul(off, -1) }); },
    });
  }

  scene({
    id: 'boxing', name: 'Breach Boxing', kind: 'Fists, a dodge and a counter', length: 96, night: true, cam: CAM(0.2, 1.15, 5.8, -1.4, 0.13),
    options: [{ key: 'v', label: 'Show', values: [['three', 'Three strikes'], ['hop', 'Breach Hop, and the counter']] }],
    about: 'Don\'t mash. Hit, hit, hit. Thrown in time, those three are all it takes to open somebody. The kick goes into one tear and comes out of another. The dodge does the same with all of you.',
    beatsFor: o => (o.v === 'three' ? [[8, 'The palm that finds it'], [28, 'The other, wrists uncrossing'], [48, 'The Breach Kick, in here and out there'], [52, 'Open']] : [[10, 'It swings'], [13, 'In one tear, out of another'], [30, 'The counter comes from behind it']]),
    build: ['FightingStyles, its poses and its tears stay; what is new is that a blow in time counts', 'The style never asks for the beat: out of time, it hits as hard as it does today'],
    cast(c, t) {
      if (this.opt.v === 'three') {
        const G = { raiseR: 1.0, raiseL: 1.3, spreadR: -0.05, spreadL: -0.08, lean: 0.08, legR: -0.3, legL: 0.3 }, p = [-0.75, 0, 0], bob = 0.02 * Math.sin(t * TAU / BEAT * 2), pose = act(t, [[0, G], [5, { ...G, raiseL: 0.7 }, 4], [8, { ...G, raiseL: 1.65, lean: 0.24 }, 2], [16, G], [24, { ...G, raiseR: 0.4, spreadR: -0.4, lean: -0.05 }], [28, { ...G, raiseR: 1.65, raiseL: 0.7, lean: 0.3 }, 2], [37, G], [44, { ...G, legR: 0.7, lean: -0.25 }], [48, KICK, 3], [56, KICK], [68, G, 8]]); pose.y = (pose.y || 0) + bob; hero(c, p, 0, pose); bands(c, p, 0, pose, worn(t, 0, [28, 48]), t); const f = [0.75, 0, 0], C = foe(c, Z, f, Math.PI, t, { hits: [8, 28, 48], open: 50, down: 84, push: 0 }); beat(c, C, t, 8, [28, 48], { end: 50 });
        knock(c, add(C, [-0.28, 0.1, 0]), [-1, 0, 0], t - 8, 0.8); knock(c, add(C, [-0.28, 0.1, 0]), [-1, 0, 0], t - 28, 1.1, APRICOT); knock(c, [f[0] + 0.28, 1.45, 0], [1, 0, 0], t - 48, 1.4, APRICOT, 4); if (c.solid() && t > 45.5 && t < 60) { const k = easeOut((t - 45.5) / 3) * (1 - smooth(55, 60, t)); c.box([f[0] + 1.3 - 0.72 * k, 1.42, 0.02], 0.32, 0.12, 0.12, 0, 0, 0.12, rgb(0x14161c), 1); } return;
      }
      const f = [0.8, 0, 0], a = [-0.5, 0, 0], b = [2.55, 0, 0.2], gone = t >= 14, p = gone ? b : a, y = gone ? Math.PI : 0, pose = act(t, [[0, FEEL], [12, { ...EASY, lean: -0.3, raiseR: 0.6, raiseL: 0.8 }], [15, { ...EASY, lean: -0.3, raiseR: 0.6, raiseL: 0.8, legR: 0.5 }, 1], [26, COCK, 7], [30, { ...PALM, lean: 0.32 }, 2], [52, EASY, 14]]), H = hero(c, p, y, pose); bands(c, p, y, pose, worn(t, 1, [30]), t); const sw = act(t, [[0, { raiseR: 1.35, raiseL: 1.4 }], [9, { raiseR: 2.5, raiseL: 1, lean: -0.2 }, 6], [15, { raiseR: 1.0, raiseL: 0.4, lean: 0.42 }, 4], [28, { raiseR: 1.2, raiseL: 1.2 }, 8]]);
      foe(c, Z, f, Math.PI, t, { pose: sw, down: 30, dir: [-1, 0, 0], push: 2.6, high: 0.8 }); shot(c, H, chest(f), t - 29.4, {}); knock(c, [f[0] + 0.28, 1.15, 0], [1, 0, 0], t - 30, 1.8, APRICOT, 3);
    },
    doors(c, t) { if (this.opt.v === 'three') { const o = gate(t, 44, 60, 3); door(c, [0.0, 1.4, 0.02], norm([-0.9, 0, 0.45]), 0.34, 0.34, o, t, { hot: 0.7 }); door(c, [2.35, 1.42, 0.02], norm([-0.9, 0, 0.45]), 0.34, 0.34, o, t, { hot: 0.7 }); return; } const A = [-0.75, 1.05, -0.05], B = [2.8, 1.05, 0.15], o = gate(t, 10, 21, 3); door(c, A, norm([-0.7, 0, -0.7]), 0.7, 1.1, o, t, { off: sub(A, B) }); door(c, B, norm([-0.6, 0, 0.8]), 0.7, 1.1, o, t, { off: sub(B, A) }); },
  });

  {
    const X0 = -14.5, V = 0.2, J = [[34, 4], [74, 6]], pos = t => { let x = X0 + V * t; for (const [a, d] of J) x += t >= a + 5 ? d : 0; return x; }, near = i => X0 + V * (J[i][0] + 5) + J.slice(0, i).reduce((s, q) => s + q[1], 0);
    scene({
      id: 'stride', name: 'Stride', kind: 'Getting around', length: 100, night: false, cam: CAM(0, 1.5, 9.5, -1.4, 0.17),
      about: 'Your own footsteps are a beat. A ring closes round your feet as you run; jump as it lands and there\'s a door in front of you, and you\'re out of the other one, still running. Keep time and each is longer than the last.',
      beats: [[0, 'Run. The ring is round your feet'], [34, 'Apricot: jump'], [39, 'In, and out further on, without slowing'], [74, 'Again, in time'], [79, 'Longer, this time']],
      build: ['Server: the same swept move as Breach Hop, asked for by the jump, never through a claim', '6 blocks at Level 1, up to 24 at Level 30'],
      stage(c) { for (const [x, z, h] of [[-13, -5, 3], [-8, -4, 2], [-3, -5, 4], [3, -4, 2], [8, -5, 5], [13, -4, 3]]) wall(c, x, x + 1, z, z + 1, h); },
      follow(t) { let x = X0 + V * t; for (const [a, d] of J) x += d * smooth(a + 1, a + 11, t); return [Math.min(x, 13) + 0.8, 0, 0]; },
      cast(c, t) {
        const x = pos(t); let y = 0, hop = 0; for (const [a] of J) { const e = t - a; if (e > 0 && e < 11) { y = 0.75 * Math.sin(e / 11 * Math.PI); hop = 1; } } const p = [x, y, 0], pose = hop ? { ...stride(1.2, 0.9), raiseR: 1.3, raiseL: -0.3, lean: 0.25 } : stride(x * 2.2, 0.9), k = t % BEAT / BEAT, T = J.some(([a]) => Math.abs(t - a) < 3); hero(c, p, 0, pose); bands(c, p, 0, pose, t < 34 ? 1 : t < 74 ? 2 : 3, t);
        const g = [p[0], 0.06, 0], ph = ((t - 34 + 200) % BEAT) / BEAT, now = ph > 0.86 || ph < 0.1; if (!hop) { ring(c, g, UP, now ? 0.55 : 0.55 + 1.3 * (1 - ph), t, { lobes: 3, a: now ? 1 : 0.35 + 0.6 * ph, col: now ? APRICOT : mixc(COBALT, AQUA, ph), w: now ? 0.06 : 0.04, amp: 0.07 }); } J.forEach(([a], i) => { knock(c, [near(i) - V * 5, 0.06, 0], UP, t - a, 1.2, APRICOT, i); knock(c, [near(i) + J[i][1], 1.1, 0], [1, 0, 0], t - a - 5, 1, AQUA, i + 3); });
      },
      doors(c, t) { J.forEach(([a, d], i) => { const A = [near(i) + 0.1, 1.25, 0], B = [near(i) + d, 1.25, 0], o = gate(t, a, a + 12, 4); door(c, A, norm([0.7, 0, -0.72]), 0.9, 1.25, o, t, { off: sub(A, B), hot: 0.5 }); door(c, B, norm([0.7, 0, 0.72]), 0.9, 1.25, o, t, { off: sub(B, A), hot: 0.5 }); }); },
    });
  }

  {
    const D3 = [[-0.6, 1.1, -1.5], [2.1, 1.1, 0.3], [4.9, 1.1, -1.4]], n3 = [norm([0.55, 0, -0.85]), norm([-0.2, 0, 1]), norm([-0.5, 0, 0.9])];
    scene({
      id: 'evolve', name: 'Evolutions', kind: 'Pick one of two, five times', length: 110, night: true, cam: CAM(0.6, 1.2, 9.4),
      options: [{ key: 'v', label: 'Show', values: [['hum', 'Left Humming'], ['wall', 'Off the Wall'], ['third', 'Third Door'], ['twice', 'Give It Back Twice']] }],
      camFor(o) { return o.v === 'wall' ? CAM(0.6, 0.8, 9.6, -1.35, 0.55) : o.v === 'third' ? CAM(0.9, 1.1, 8.8, -1.45, 0.26) : o.v === 'twice' ? CAM(0.9, 1.15, 7.6, -0.9, 0.2) : CAM(0.6, 1.2, 8.6, -1.2, 0.26); },
      about: 'Four of the ten. A wave left standing in the air for whoever walks into it. Rings that bounce, and keep time. Three doors, each leading to the next. And a guard that gives back more than it got.',
      beatsFor: o => ({ hum: [[8, 'Held'], [28, 'Let go. It stays'], [46, 'And anyone who crosses it is shaken']], wall: [[8, 'One ring'], [16, 'Off one wall'], [26, 'Off the other'], [36, 'Into somebody\'s back']], third: [[10, 'In at the first'], [24, 'Out of the second'], [40, 'In at the second, out of the third']], twice: [[18, 'One arrow in'], [44, 'Two arrows out']] })[o.v],
      build: ['Pairs of nodes with rival naming each other, as in every 2.0 tree'],
      stage(c, o) { if (o.v === 'wall') { wall(c, -2, 5, -4, -4, 3); wall(c, -4, 4, 3, 3, 1); } },
      cast(c, t) {
        const v = this.opt.v;
        if (v === 'hum') {
          const p = [-3, 0, 0], pose = act(t, [[0, FEEL], [8, LOCK, 4], [28, LOCK], [40, EASY, 9]]), H = hero(c, p, 0, pose), a = [-2.2, 1.2, 0], b = [4.4, 1.2, 0], w = (1 - smooth(96, 108, t)) * smooth(8, 12, t); string(c, t < 28 ? H : a, b, t, { a: w, size: 0.24, col: t < 28 ? COBALT : AQUA, w: 0.05 }); bands(c, p, 0, pose, 3, t);
          [[0.4, 0, -2.6, 46], [2.4, 0, 2.6, 58], [3.7, 0, -2.6, 68]].forEach((q, i) => { const T = q[3], s = q[2] < 0 ? 1 : -1, C = foe(c, i === 1 ? S : Z, [q[0], 0, q[2]], s * Math.PI / 2, t, { walk: [T - 26, T, [q[0], 0, -0.3 * s]], hits: [T], shake: t > T ? 0.7 : 0 }); knock(c, [q[0], 1.2, 0], [0, 0, -s], t - T, 1.1, APRICOT, i); beat(c, C, t, T, [], { a: 0.9 }); }); return;
        }
        if (v === 'wall') {
          const p = [-2.8, 0, 1.2], W = [[-2.3, 1.2, 1.1], [0.3, 1.2, -2.95], [2.7, 0.9, 2.95], [4.1, 1.1, 0.5]], pose = act(t, [[0, FEEL], [8, PALM, 3], [26, EASY, 10]]), L = [dist(W[0], W[1]), dist(W[1], W[2]), dist(W[2], W[3])], sp = 0.45, T1 = 8 + L[0] / sp, T2 = T1 + L[1] / sp, T3 = T2 + L[2] / sp; hero(c, p, -0.9, pose); bands(c, p, -0.9, pose, 3, t); W.slice(0, 3).forEach((q, i) => { const s = [8, T1, T2][i], e = t - s, d = norm(sub(W[i + 1], q)); for (let j = 0; j < 4; j++) { const m = (e - j * 1.6) * sp; if (m > 0 && m < L[i]) ring(c, add(q, mul(d, m)), d, 0.34 + 0.03 * m, t, { lobes: 3 + i, a: 1 - 0.23 * j, col: j ? COBALT : i === 2 ? APRICOT : AQUA, w: 0.05, seed: j }); } });
          knock(c, W[1], [0, 0, 1], t - T1, 1.2, AQUA, 1); knock(c, W[2], [0, 0, -1], t - T2, 1.2, AQUA, 2); foe(c, Z, [4.2, 0, 0.1], -2.6, t, { down: T3, dir: [0.4, 0, -0.9], push: 1.9, high: 0.8 }); foe(c, S, [2.2, 0, -0.9], Math.PI, t, {}); knock(c, W[3], [-0.4, 0, 0.9], t - T3, 1.7, APRICOT, 3); return;
        }
        if (v === 'third') {
          const sp = 0.24, legs = [[[-3.4, 0, 0.9], D3[0], 10], [D3[1], [0.8, 0, 1.9], 0], [[0.8, 0, 1.9], D3[1], 0], [D3[2], [4.0, 0, 0.6], 0]]; let T = 10; const pose0 = act(t, [[0, FEEL], [6, PULL, 5]]);
          let done = false; legs.forEach(([a, b], i) => { const A = [a[0], 0, a[2]], B = [b[0], 0, b[2]], L = dist(A, B), e = (t - T) * sp, y = yawTo(A, B); if (i === 0 && t <= T) { hero(c, A, y, pose0); bands(c, A, y, pose0, 5, t); done = true; } else if (e > 0 && e <= L && !done) { const q = lerp(A, B, e / L), po = stride(t * 0.6, 0.9); hero(c, q, y, po); bands(c, q, y, po, 5, t); done = true; } else if (i === 3 && e > L) { hero(c, B, y, EASY); bands(c, B, y, EASY, 5, t); } T += L / sp + (i === 1 ? 3 : 0); }); return;
        }
        const p = [-2, 0, 0], G = [-0.9, 1.25, 0], pose = act(t, [[0, FEEL], [6, { ...PALM_L, lean: -0.02, raiseR: 0.4 }, 4], [40, { ...PALM_L, lean: -0.02, raiseR: 0.4 }], [44, { ...PALM, lean: 0.28 }, 3], [66, EASY, 14]]); hero(c, p, 0, pose); bands(c, p, 0, pose, 5, t); const P = [[4.6, 0, -1.1], [4.8, 0, 1.1]], k = (t - 10) / 8, a = chest(P[0], 1.35); if (k > 0 && k < 1) K.arrow(c, lerp(a, G, k), sub(G, a)); knock(c, G, [1, 0, 0], t - 18, 0.6, AQUA); P.forEach((q, i) => { foe(c, S, q, Math.PI, t, { down: 51 + i, dir: [1, 0, 0.3 * (i * 2 - 1)], push: 1.9 }); const b = (t - 45 - i) / 6, m = chest(q, 1.25); if (b > 0 && b < 1) K.arrow(c, lerp(G, m, b), sub(m, G)); shot(c, G, m, t - 45 - i, { speed: 1, size: 0.7 }); knock(c, m, [-1, 0, 0], t - 51 - i, 1, APRICOT, i); });
        const o = gate(t, 5, 58, 5), n = t < 18 ? 0 : t < 30 ? 1 : 2; for (let i = 0; i < n; i++) if (t < 45 + i) ring(c, add(G, [-0.05, 0, 0]), [1, 0, 0], (0.34 + 0.24 * i) * (i ? easeOut((t - 30) / 6) : 1), t, { lobes: 3 + i, col: t > 40 ? APRICOT : AQUA, w: 0.05, seed: i }); door(c, G, [1, 0, 0], 0.92, 0.92, o, t, { a: 0.75, hot: fade(t - 42, 12, 2, 6) });
      },
      doors(c, t) { if (this.opt.v !== 'third') return; const o = gate(t, 4, 96, 6); D3.forEach((q, i) => { const to = D3[(i + 1) % 3]; door(c, q, n3[i], 0.85, 1.15, o, t, { off: sub(q, to) }); }); },
    });
  }

  scene({
    id: 'beast', name: 'Rift Beast', kind: 'Signature, Level 10', length: 118, night: true, cam: CAM(0.2, 1.15, 8.2, -1.35, 0.2),
    about: 'You have this one already: you reach into a worse world and pull something out of it, and for 45 seconds it\'s yours. What\'s new is that it keeps your beat. Strike in time, and it strikes with you, on the same tick, from the other side.',
    beats: [[8, 'Into somewhere worse'], [24, 'It comes out'], [50, 'In time, with you'], [70, 'And again'], [90, 'Open, from both sides']],
    build: ['VibeBeast.summon stays; its attack goal waits for the owner\'s beat when there is one'],
    cast(c, t) {
      const p = [-2, 0, 0.3], T = [50, 70, 90], pose = act(t, [[0, FEEL], [7, SHUT, 5], [20, { ...PULL, lean: -0.3 }, 8], [38, FEEL, 8], [47, COCK], [50, PALM, 2], [60, FEEL, 6], [67, COCK], [70, PALM_L, 2], [80, FEEL, 6], [87, COCK], [90, { ...PALM, lean: 0.3 }, 2], [112, EASY, 12]]), H = hero(c, p, 0, pose), f = [0.95, 0, 0.1], C = foe(c, Z, f, Math.PI, t, { hits: T, open: 90 }); bands(c, p, 0, pose, worn(t, 1, T), t);
      const out = t < 24 ? null : t < 40 ? lerp([-0.4, 0, -2.3], [3.3, 0, -0.6], easeInOut(step(t, 24, 16))) : [3.3 - 0.75 * Math.max(...T.map(x => fade(t - x + 4, 12, 4, 7))), 0, -0.5 + 0.3 * step(t, 40, 6)]; if (out) beast(c, out, t < 38 ? 0.42 : Math.PI - 0.12, t, Math.max(0, ...T.map(x => fade(t - x + 4, 10, 4, 5))), t < 40 ? 1 : 0.15);
      if (t > 28) beat(c, C, t, 30, T, { end: 92 }); T.forEach((x, i) => { knock(c, add(C, [-0.28, 0, 0]), [-1, 0, 0], t - x, 1 + 0.2 * i, APRICOT, i); knock(c, add(C, [0.3, -0.1, -0.1]), [1, 0, 0], t - x, 1 + 0.2 * i, COBALT, i + 4); if (t - x > -3 && t - x < 3) shot(c, i === 1 ? hand(p, 0, pose, -1) : H, C, t - x + 1.5, { size: 0.7 }); });
    },
    land(c) { if (!c.solid()) return; for (let x = -12; x < 14; x++) for (let z = -16; z < 3; z++) { const h = Math.floor(4 * hash(Math.floor(x / 3) + 40, Math.floor(z / 3) + 9) ** 3); c.box([x + 0.5, h / 2 - 0.5, z + 0.5], 0.5, 0.5 + h / 2, 0.5, 0, 0, 0, mul(rgb(0x4a3a5e), 0.7 + 0.5 * hash(x, z)), 1); } },
    landSky: () => [[0.16, 0.05, 0.2], [0.75, 0.3, 0.35], 1], landTint: () => [1, 0.8, 1], inLand(c, t) { if (t < 25) beast(c, lerp([-1, 0, -7], [-0.4, 0, -2.4], easeIn(step(t, 8, 16))), 1.4, t, 0.3, 1); },
    doors(c, t) { door(c, [-0.4, 0.95, -2.3], norm([0.25, 0, 1]), 1.05, 1.1, gate(t, 9, 34, 10), t, { off: [0, 0, 0], hot: 0.25 }); },
  });

  {
    const P = [[1.6, 0, -1.4], [3.2, 0, 1.2], [-1.4, 0, 2.6], [0.6, 0, 3.4], [3.6, 0, -2.6], [-1.8, 0, -2.9], [0.4, 0, 0.7]], HI = 13, T = 92;
    scene({
      id: 'note', name: 'One Long Note', kind: 'Signature, Level 25', length: 170, night: true, cam: CAM(-0.4, 1.6, 13.4, -1.35, 0.4),
      about: 'One hand out, and everything goes quiet. The dust of the whole field runs together into one enormous figure. It beats, once, twice. On the third the ground isn\'t there, and there\'s sky underneath.',
      beats: [[0, 'One hand, one note. Nothing else makes a sound'], [16, 'Grass and gravel begin to lift'], [52, 'One'], [72, 'Two'], [92, 'Three. The ground opens, all of it'], [102, 'And they come out of the real one'], [117, 'Down']],
      build: ['24 blocks across at full size: the hole is a drawing and a teleport, no block is touched', 'Three beats of warning, and the still lines of the figure are safe to stand on', 'A boss is dropped to its knees instead'],
      cast(c, t) {
        const p = [-6, 0, 0.4], pose = act(t, [[0, EASY], [10, { ...FEEL, raiseL: 0.1, raiseR: 1.5, lean: 0 }, 8], [88, { ...FEEL, raiseL: 0.1, raiseR: 1.5, lean: 0 }], [92, { ...FEEL, raiseL: 0.1, raiseR: 0.7, lean: 0.12 }, 3], [130, EASY, 16]]), H = hero(c, p, 0, pose), B = [52, 72, 92], pul = Math.max(0, ...B.map(x => fade(t - x, 14, 1, 12))), a = smooth(8, 20, t) * (1 - smooth(140, 165, t)); bands(c, p, 0, pose, 7, t);
        plate(c, [0.6, 0, 0], 5.2, smooth(16, 54, t), t, { a, count: 2600, fig: [4, 9], grain: 0.055, hop: 0.12 * (1 - smooth(20, 50, t)) + 0.45 * pul * (t < T ? 1 : 0.4), col: c.glow() && pul > 0.1 ? mixc(AQUA, APRICOT, pul) : undefined });
        if (c.solid()) for (let i = 0; i < 40; i++) { const k = fade(t - 18, 78, 30, 5), x = 0.6 + 10 * (hash(i, 1) - 0.5), z = 10 * (hash(i, 2) - 0.5), y = k * (0.4 + 1.4 * hash(i, 3)) + 0.05 * Math.sin(t * 0.2 + i); if (k > 0.02) c.box([x, y, z], 0.06 + 0.06 * hash(i, 4), 0.06, 0.06, i, t * 0.02 * i % 6, i, i % 3 ? DIRT : rgb(0x5e9a3c), 1); }
        for (let i = 0; i < 5; i++) { const w = (t + i * 8) % 40; if (t > 8 && t < 92) ring(c, H, [1, 0, 0], 0.15 + 0.05 * w, t, { lobes: 6, a: 0.8 * (1 - w / 40), col: COBALT, w: 0.025, still: false }); } B.forEach((x, j) => { const e = t - x; if (e > 0 && e < 18) ring(c, [0.6, 0.08, 0], UP, 6.6 * easeOut(e / 12), t, { lobes: 6, a: 1 - e / 18, col: j === 2 ? APRICOT : AQUA, w: 0.1, amp: 0.04 }); });
        P.forEach((q, i) => { const k = i % 3 === 1 ? S : Z, e = t - T - i % 3, fall = { raiseR: 2.5, raiseL: 2.3, spreadR: 0.7, spreadL: 0.7, legR: 0.4, legL: -0.3 }; if (e < 0) { foe(c, k, q, yawTo(q, p), t, { shake: Math.max(pul, 0.25 * smooth(30, 52, t)), hits: [52, 72] }); return; } const y = -0.02 * e * e; if (y > -6) foe(c, k, [q[0], y, q[2]], yawTo(q, p), t, { pose: fall }); if (y < (c.inLand ? 0.4 : -1.2)) { const Y = Math.max(0.14, HI + y), dn = Y <= 0.15; foe(c, k, [q[0], Y, q[2]], yawTo(q, p), t, { pose: dn ? { tumble: -1.45, raiseR: 2, raiseL: 1.8, spreadR: 0.8 } : { ...fall, tumble: -0.03 * e } }); const D = Math.sqrt((HI - 0.14) / 0.02); knock(c, [q[0], 0.07, q[2]], UP, e - D, 2, APRICOT, i); K.chips(c, [q[0], 0.1, q[2]], UP, D, e, DIRT, 10, i, 18, 0.24); } });
      },
      doors(c, t) { const o = gate(t, T - 2, 108, 5); door(c, [0.6, 0.03, 0], UP, 5.4, 5.4, o, t, { off: [0, -HI, 0], hot: 1 - step(t, T, 14) }); },
    });
  }

  {
    const A = [-2.6, 0, -1], B = [3, 0, -1], frame = (c, [x, , z]) => { if (!c.solid()) return; for (const dx of [-1, 1]) for (let y = 0; y < 3; y++) c.box([x + dx, y + 0.5, z], 0.5, 0.5, 0.5, 0, 0, 0, mul(STONE, 0.9 + 0.2 * hash(x + dx + 9, y)), 1); c.box([x, 2.5, z], 0.5, 0.5, 0.5, 0, 0, 0, STONE, 1); for (const dx of [-1, 0, 1]) c.box([x + dx, 3.15, z], 0.55, 0.15, 0.7, 0, 0, 0, WOOD_D, 1); };
    scene({
      id: 'knock', name: 'Knock Knock', kind: 'Everywhere, Level 21', length: 124, night: false, cam: CAM(0.2, 1.4, 7.6, -1.45, 0.16),
      about: 'Knock on a real door, then on any other in the world, and for a minute one opens onto the other. Any wooden door in any village. The two here stand side by side only so you can see both.',
      beats: [[8, 'Knock, knock'], [18, 'Its frame takes up the beat. So does the other one\'s'], [34, 'Open it'], [44, 'That isn\'t the back garden'], [64, 'Out of the other one']],
      build: ['A pair saved in Vibe\'s own data; the door\'s interact opens a Breach the size of its frame', 'Never through a door in a claim you can\'t open'],
      stage(c) { frame(c, A); frame(c, B); if (c.solid()) for (let i = 0; i < 5; i++) c.box([3 + 1.2 * Math.cos(i), 0.1 + 0.05 * i, 0.6 + 0.2 * i], 0.08, 0.1, 0.08, i, 0, 0, i % 2 ? rgb(0xe3b43a) : rgb(0xc8483a), 1); },
      cast(c, t) {
        const op = smooth(34, 42, t) * (1 - smooth(92, 100, t)); for (const D of [A, B]) if (c.solid()) { const g = -1.45 * op, w = 0.48; c.box([D[0] - 0.48 + w * Math.cos(g), 1, D[2] + 0.42 - w * Math.sin(g) * (D === B ? 1 : 1)], w, 0.98, 0.08, g, 0, 0, WOOD, 1); }
        const s = t < 46 ? -2.2 : -2.2 + 0.17 * (t - 46), wait = t < 46, y = -Math.PI / 2, kn = Math.max(fade(t - 7, 5, 2, 2), fade(t - 13, 5, 2, 2)), z0 = A[2] + 0.42; if (s < 0.75) { const q = [A[0] + (wait ? 0.15 : 0.15 * (1 - step(t, 46, 8))), 0, wait ? N(z0 + 0.95, z0 + 1.6, smooth(28, 36, t)) : z0 - Math.max(-1.6, s + 0.6)], po = wait ? act(t, [[0, { ...EASY, raiseR: 1.4 }], [20, { ...EASY, raiseR: 1.4 + 0 }], [30, { ...EASY, raiseR: 1.2 }], [38, EASY]]) : stride(t * 0.6, 0.8); if (wait && t < 20) po.raiseR = 1.25 + 0.35 * kn; hero(c, q, y, po); bands(c, q, y, po, 3, t); }
        if (s > -0.3) { const o = Math.min(2.4, s + 0.3), q = [B[0], 0, B[2] + 0.42 + o - 0.6], po = o < 2.4 ? stride(t * 0.6, 0.8) : EASY; hero(c, q, -y, po); bands(c, q, -y, po, 3, t); } [8, 14].forEach((k, i) => { for (const D of [A, B]) knock(c, [D[0] + 0.15, 1.35, D[2] + 0.52], [0, 0, 1], t - k - (D === B ? 6 : 0), D === A ? 0.8 : 0.6, D === A ? AQUA : COBALT, i); });
        if (t > 14 && t < 104) for (const D of [A, B]) { const a = smooth(16, 26, t) * (1 - smooth(96, 104, t)), pts = [], R = [[-0.5, 0], [-0.5, 2], [0.5, 2], [0.5, 0]]; for (let i = 0; i < 3; i++) for (let j = 0; j < 14; j++) { const k = j / 14, u = R[i], v = R[i + 1], x = N(u[0], v[0], k), Y = N(u[1], v[1], k), m = 0.05 * Math.sin(k * Math.PI * 3) * Math.sin(t * 0.9); pts.push([D[0] + x + (i === 1 ? 0 : (i ? 1 : -1) * m), Y + (i === 1 ? m : 0), D[2] + 0.53]); } line(c, pts, 0.05, a, op > 0.1 ? APRICOT : COBALT); }
      },
      doors(c, t) { const op = smooth(34, 40, t) * (1 - smooth(94, 100, t)); if (op > 0.05 && c.solid() && c.hasLand) for (const [D, O] of [[A, B], [B, A]]) { const z = D[2] + 0.51, a = [D[0], 1, z], k = [[-0.49, 0.02], [0.49, 0.02], [0.49, 1.98], [-0.49, 1.98]].map(q => [D[0] + q[0], q[1], z]), off = sub(D, O); c.windows.push({ at: a, n: [0, 0, 1], fan: [a, ...k], up: [], dn: [], off: [off[0], 0, 3.2] }); } },
    });
  }

  {
    const DR = [[3.6, 1.5, -0.6], [-2.6, 2.2, -1.2], [2.6, 3.0, 0.6], [-3.2, 1.6, 0.4], [3.4, 2.4, -1.4], [-0.2, 5.4, 0]], TT = [14, 24, 33, 41, 48, 55];
    const FR = [[4.4, 0, -2.2], [4.8, 0, 1.6], [-4.8, 0, -1.8]];
    scene({
      id: 'supers', name: 'The three Supers', kind: 'One for each class', length: 128, night: true, cam: CAM(0.2, 1.8, 11, -1.4, 0.2),
      options: [{ key: 'v', label: 'Class', values: [['drop', 'Offense: Dimension Drop'], ['half', 'Defense: Between Worlds'], ['safe', 'Support: Safe Harbor']] }],
      camFor(o) { return o.v === 'half' ? CAM(0.4, 1.2, 7.6, -1.25, 0.18) : o.v === 'safe' ? CAM(0, 1.3, 11, -1.35, 0.3) : CAM(0.2, 2.4, 9.8, -1.4, 0.12); },
      about: 'The three it has now, on the beat. One foe hit from door to door, each harder, and dropped out of the sky. Half a beat behind the world, where nothing lands. And a door beside every friend, all leading home.',
      beatsFor: o => ({ drop: [[12, 'In'], [24, 'Out, hit, in again'], [33, 'Again'], [41, 'Again'], [48, 'Again'], [55, 'And from the top']], half: [[8, 'Half a beat behind'], [22, 'It goes through where you were'], [42, 'And its friend\'s arrow comes out beside its friend']], safe: [[10, 'A door beside every friend'], [22, 'Through they come'], [40, 'Under one roof that nobody can see into']] })[o.v],
      build: ['Same three classes and ids as today'],
      cast(c, t) {
        const v = this.opt.v;
        if (v === 'drop') {
          const p = [-0.4, 0, 0.9], pose = act(t, [[0, FEEL], [10, COCK], [13, PALM, 2], ...TT.slice(1).flatMap((x, i) => [[x - 3, i % 2 ? COCK : { ...COCK, raiseL: -0.4, raiseR: 0.9 }, 4], [x, i % 2 ? PALM : PALM_L, 2]]), [58, CALL, 3], [66, LOW, 5], [90, EASY, 14]]), y = act2(t); function act2(q) { let a = 0; TT.forEach((x, i) => { if (q > x - 4) a = N(a, yawTo(p, DR[(i + 1) % 6]), smooth(x - 4, x, q)); }); return a; } hero(c, p, y, pose); bands(c, p, y, pose, 5 + Math.min(4, TT.filter(x => t > x).length), t);
          let q, seg = TT.findIndex(x => t < x); const start = [1.2, 1.1, 0]; if (seg === 0) { const k = t < 10 ? 0 : easeIn((t - 10) / 4); q = lerp(start, DR[0], k); } else if (seg > 0) { const a = DR[seg - 1 === 0 ? 1 : seg], from = DR[seg], to = DR[(seg + 1) % 6 === 0 ? 5 : seg === 5 ? 5 : seg + 0]; q = null; }
          // from door i+1 it flies across the hero and into the next one
          const legs = [[start, DR[0], 10, 15], [DR[1], DR[2], 16, 25], [DR[2], DR[3], 25, 34], [DR[3], DR[4], 34, 42], [DR[4], DR[1], 42, 49]]; let P0 = null; for (const [a, b, f, g] of legs) if (t >= f && t < g) P0 = add(lerp(a, b, (t - f) / (g - f)), [0, 0.35 * Math.sin((t - f) / (g - f) * Math.PI), 0]); if (t < 10) P0 = start; if (t >= 49) { const e = t - 50, Y = 5.4 - 0.05 * Math.max(0, e) ** 2; P0 = [-0.2 + 1.6, Math.max(0.4, Y), -0.2]; } const dn = P0[1] <= 0.41;
          foe(c, Z, [P0[0], P0[1] - 1.05 + (dn ? 0.8 : 0), P0[2]], Math.PI, t, t < 10 ? { open: 0 } : { pose: dn ? { tumble: -1.45, raiseR: 2, raiseL: 1.8, spreadR: 0.8 } : { raiseR: 1.4, raiseL: 1.2, spreadR: 0.9, spreadL: 0.9, tumble: t * 0.35, legR: 0.6, legL: 0.2 }, shake: 0.8 }); [12, 20, 29, 38, 45].forEach((x, i) => { const L = legs[i], m = lerp(L[0], L[1], k01((x - L[2]) / (L[3] - L[2]))); knock(c, add(m, [0, 0.2, 0]), seen(c, m), t - x, 1 + 0.25 * i, APRICOT, i); if (t > x - 1 && t < x + 3) shot(c, chest(p, 1.3), m, t - x + 1.5, { size: 0.8 }); }); const DL = 50 + Math.sqrt(5 / 0.05); knock(c, [1.4, 0.07, -0.2], UP, t - DL, 3.4, APRICOT, 8); K.chips(c, [1.4, 0.1, -0.2], UP, DL, t, DIRT, 22, 5, 22, 0.32); for (let i = 0; i < 3; i++) { const e = t - DL - i * 2; if (e > 0 && e < 20) ring(c, [1.4, 0.06, -0.2], UP, 4.6 * easeOut(e / 14), t, { lobes: 6, a: 1 - e / 20, col: i ? COBALT : AQUA, w: 0.08, amp: 0.05 }); } return;
        }
        if (v === 'half') {
          const p = [-1.2, 0, 0], on1 = smooth(8, 14, t) * (1 - smooth(108, 122, t)), pose = act(t, [[0, EASY], [12, { ...FEEL, raiseL: 0.7 }]]), late = act(t - 7, [[0, EASY], [12, { ...FEEL, raiseL: 0.7 }]]); if (t < 11 || t > 116) hero(c, p, 0, pose); else if (c.solid()) K.figure(c, 'hero', add(p, [0.03 * Math.sin(t * 1.7), 0, 0]), 0, pose); for (let i = 1; i <= 3; i++) ghost(c, 'hero', add(p, [-0.24 * i * on1, 0, 0.1 * i * on1]), 0, late, i === 1 ? AQUA : COBALT, (1.2 - 0.25 * i) * on1); const n = seen(c, chest(p)); for (let i = 0; i < 2; i++) ring(c, chest(p), n, 1.15 + 0.2 * i, t, { lobes: 6, a: 0.6 * on1, col: i ? COBALT : AQUA, w: 0.03, seed: i, turn: t * 0.02 });
          const sw = act(t % 44, [[0, { raiseR: 1.35, raiseL: 1.4 }], [16, { raiseR: 2.6, raiseL: 1, lean: -0.2 }, 7], [22, { raiseR: 0.7, raiseL: 0.4, lean: 0.55 }, 4], [36, { raiseR: 1.35, raiseL: 1.4 }, 9]]); foe(c, Z, [-0.1, 0, 0.05], Math.PI, t, { pose: sw, walk: [0, 14, [-0.45, 0, 0.05]] }); [22, 66].forEach((x, i) => { const e = t - x; if (e > -2 && e < 8) { const pts = []; for (let j = 0; j <= 10; j++) pts.push([-0.9 - 0.35 * Math.sin(j / 10 * 2), 1.9 - 1.2 * j / 10, 0.1]); line(c, pts, 0.04, 0.8 * (1 - e / 8), AQUA); } });
          const a = [4.4, 1.35, -1.1], b = [4.9, 1.35, 0.9], G = [-0.5, 1.35, -0.3], O = [3.2, 1.4, 0.9]; foe(c, S, [4.4, 0, -1.1], Math.PI, t, {}); foe(c, S, [4.9, 0, 0.9], Math.PI, t, { hits: [48, 92], down: 92 }); [36, 80].forEach(x => { const k = (t - x) / 6, m = (t - x - 7) / 5; if (k > 0 && k < 1) K.arrow(c, lerp(a, G, k), sub(G, a)); if (m > 0 && m < 1) K.arrow(c, lerp(O, b, m), sub(b, O)); knock(c, G, [1, 0, 0], t - x - 6, 0.6, AQUA); knock(c, add(b, [-0.3, 0, 0]), [-1, 0, 0], t - x - 12, 1, APRICOT); }); return;
        }
        const p = [0, 0, 0.2], pose = act(t, [[0, EASY], [10, PULL, 7], [40, CALL, 10], [100, CALL], [116, EASY, 12]]); hero(c, p, 0, pose); bands(c, p, 0, pose, 7, t); const IN = [[-1.2, 0, -0.8], [1.2, 0, -0.7], [-0.9, 0, 1.4]], a = smooth(36, 46, t) * (1 - smooth(104, 116, t));
        FR.forEach((q, i) => { const T = 22 + i * 3, d = add(q, [-Math.sign(q[0]) * 0.9, 0, -0.5]), w = act(t, [[0, { raiseR: 0.2, raiseL: 0.4, lean: 0.35, headPitch: 0.4 }], [44, { raiseR: 0.2, raiseL: 0.4, lean: 0.3, headPitch: 0.3 }], [70, EASY, 20]]); if (t < T + 5) { const k = step(t, T - 4, 8); K.figure(c, 'ally', lerp(q, d, k), yawTo(q, d), k > 0 ? stride(t * 0.7, 0.8) : w); } if (t > T + 3) { const k = step(t, T + 3, 8), s = add(IN[i], [0, 0, -0.9]); K.figure(c, 'ally', lerp(s, IN[i], k), k < 1 ? Math.PI / 2 : yawTo(IN[i], [IN[i][0] * 4, 0, IN[i][2] * 4]), k < 1 ? stride(t * 0.7, 0.8) : w); if (k === 1) for (let j = 0; j < 2; j++) { const e = (t + j * 10 + i * 5) % 20 / 20; ring(c, [IN[i][0], 0.2 + 1.7 * e, IN[i][2]], UP, 0.5, t, { lobes: 3, a: 0.8 * a * Math.sin(e * Math.PI), col: AQUA, w: 0.028, still: false }); } } });
        [[3.4, 0, 0.2], [-3.4, 0, 0.8], [4, 0, -1.2]].forEach((q, i) => foe(c, i === 1 ? S : Z, add(q, [1.8 * Math.sign(q[0]), 0, 0.4]), yawTo(q, p), t, { walk: [20, 70, q], pose: t > 70 ? { headPitch: 0.15, raiseR: 0.3, raiseL: 0.35, roll: 0.05 * Math.sin(t * 0.1 + i) } : undefined })); plate(c, [0, 0, 0.2], 2.1, smooth(36, 60, t), t, { a, count: 520, hop: 0.03, fig: [2, 5] });
        if (!c.solid() && a > 0) { c.shell([0, 0, 0.2], 2.6, 2.75, 2.6, Math.PI / 2, c.soft() ? DEEP : COBALT, (c.soft() ? 0.4 : 0.2) * a, 0.06, null, 0); for (let i = 0; i < 3; i++) { const el = 0.25 + 0.42 * i; ring(c, [0, 2.75 * Math.sin(el), 0.2], UP, 2.6 * Math.cos(el), t, { lobes: 6, a: 0.7 * a, col: i ? COBALT : AQUA, w: 0.035, amp: 0.03, seed: i }); } }
      },
      doors(c, t) {
        const v = this.opt.v;
        if (v === 'drop') { const use = [[10, 20], [12, 60], [18, 40], [28, 46], [36, 54]]; use.forEach(([a, b], i) => { const D = DR[i], o = gate(t, a, b, 3); door(c, D, norm([D[0] > 0 ? -0.6 : 0.6, 0, 0.8]), 0.8, 1.05, o, t, { off: sub(D, DR[(i + 1) % 5]), hot: 0.4 }); }); door(c, [1.4, 5.5, -0.2], UP, 1.1, 1.1, gate(t, 46, 66, 4), t, { off: [0, 5, 0], hot: 0.6 }); return; }
        if (v === 'half') { for (const x of [36, 80]) { door(c, [-0.5, 1.35, -0.3], norm([1, 0, 0.5]), 0.36, 0.36, gate(t, x, x + 9, 3), t, { hot: 0.5 }); door(c, [3.2, 1.4, 0.9], norm([-0.5, 0, 1]), 0.36, 0.36, gate(t, x + 2, x + 13, 3), t, { hot: 0.5 }); } return; }
        const IN = [[-1.2, 0, -0.8], [1.2, 0, -0.7], [-0.9, 0, 1.4]]; FR.forEach((q, i) => { const T = 22 + i * 3, A = add(q, [-Math.sign(q[0]) * 0.9, 1.1, -0.5]), B = add(IN[i], [0, 1.1, -0.9]), o = gate(t, 10 + i * 2, T + 14, 6); door(c, A, norm([-Math.sign(q[0]) * 0.4, 0, 1]), 0.75, 1.1, o, t, { off: sub(A, B) }); door(c, B, [0, 0, 1], 0.75, 1.1, o, t, { off: sub(B, A) }); });
      },
    });
  }

  window.SKETCHES = { power: 'Vibe', scenes, fit: 1.6 };
  (K.parts = K.parts || {}).vibe = { ring, string, knock, beat, plate, door, COBALT, AQUA, APRICOT, DEEP };
}
