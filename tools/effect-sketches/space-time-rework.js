// Space-Time's rework, sketched (docs/space-time-rework.md). Everything follows six rules, so it reads as one power:
//  1. Gold is time that's running, and yours. Violet is time that's stopped. Steel is Hiro's sword. No other colours.
//  2. A clock's shapes only: marks, hands, arcs that draw round. No panes of glass (Worldwalking's), no bolts, no drifting dust.
//  3. Whoever is held is held exactly: a foe has a clock of its own, and everything it does is drawn from that clock.
//  4. A second is one gold mark. It leaves the foe, flies to the dial behind the shoulders, and stands there till it's spent.
//  5. A cut of the sword is the path the blade really took, left in the air. It lands at the click of the guard, not before.
//  6. One exact movement, stopped dead. The body is quiet; the world does the moving.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, PX, hand, bodyPoint } = K;
  const GOLD = rgb(0xffc04d), AMBER = rgb(0xe08a24), BRONZE = rgb(0x5a340a), VIOLET = rgb(0x9a7cff), DEEP = rgb(0x5b3fd1), DUSK = rgb(0x24185c), ICE = rgb(0xd2caff), PALE = rgb(0xfff0d0), STEEL = rgb(0xbfcbd8), EDGE = rgb(0xf1f8ff);
  const STONE = rgb(0x7d7d80), DARK = rgb(0x33363c), LACQUER = rgb(0x15151a), WRAP = rgb(0x24242b), BRASS = rgb(0xc4963c), WOOD = rgb(0x6b4d2e), BRICK = rgb(0x8a5748), DIRT = rgb(0x7a573a), FIRE = rgb(0xff8a2a);
  const N = (a, b, k) => a + (b - a) * k, k01 = x => clamp(x, 0, 1), step = (t, a, n) => k01((t - a) / n), seg = (t, a, b) => k01((t - a) / (b - a));
  const chest = (p, y = 1.15) => [p[0], p[1] + y, p[2]], yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  const fwd = y => [Math.cos(y), 0, Math.sin(y)], rgt = y => [-Math.sin(y), 0, Math.cos(y)];
  const Z = 'zombie', S = 'skeleton', A = 'ally';

  // ---------------------------------------------------------------- clocks
  /** TimeArt.face, as the mod draws it: a rim, twelve marks and two hands. hour and minute are turns of the dial. */
  function face(c, at, axis, r, hour, minute, body, a) {
    if (a <= 0.004 || r <= 0.02 || c.solid()) return;
    const k = Math.min(1, r / 1.5) * 0.6 + 0.4, h = -hour * TAU, m = -minute * TAU, hot = body === GOLD || body === AMBER, day = c.daylight > 0.7 ? 1.8 : 1;
    if (c.soft()) { const d = hot ? BRONZE : DUSK; c.ring(at, axis, r, 0.11 * k, 0, TAU, d, k01(0.36 * a * day)); c.ring(at, axis, r * 0.86, 0.05 * k, 0, TAU, d, k01(0.25 * a * day)); c.spoke(at, axis, h, 0, r * 0.5, 0.1 * k, d, k01(0.35 * a * day)); c.spoke(at, axis, m, 0, r * 0.78, 0.08 * k, d, k01(0.35 * a * day)); if (day > 1) for (let i = 0; i < 12; i++) c.spoke(at, axis, i * TAU / 12, r * 0.68, r * 0.84, 0.05 * k, d, k01(0.6 * a)); return; }
    c.ring(at, axis, r, 0.2 * k, 0, TAU, hot ? AMBER : DEEP, 0.3 * a); c.ring(at, axis, r, 0.055 * k, 0, TAU, body, 0.85 * a); c.ring(at, axis, r, 0.018 * k, 0, TAU, hot ? PALE : ICE, 0.75 * a); c.ring(at, axis, r * 0.86, 0.03 * k, 0, TAU, body, 0.5 * a);
    for (let i = 0; i < 12; i++) { const big = i % 3 === 0; c.spoke(at, axis, i * TAU / 12, r * (big ? 0.66 : 0.74), r * 0.84, (big ? 0.05 : 0.03) * k, big ? (hot ? PALE : ICE) : body, 0.9 * a); }
    for (const [g, l, w] of [[h, 0.5, 0.07], [m, 0.78, 0.05]]) { c.spoke(at, axis, g, 0, r * l, w * k, body, 0.9 * a); c.spoke(at, axis, g, 0, r * l, w * 0.33 * k, hot ? PALE : ICE, a); }
  }
  const TEN = [10 / 12 + 1 / 72, 10 / 60];
  /** The answer to a touch: a clock's marks flung out from the spot, once. */
  function tick(c, at, axis, e, col = GOLD, size = 1) {
    if (c.solid() || e < 0 || e > 12) return;
    const k = easeOut(e / 8), a = 1 - smooth(3, 12, e), hot = col === GOLD, r = 0.16 + 0.62 * k * size;
    if (c.glow() && e < 5) c.glowAt(at, 0.55 * size, hot ? PALE : ICE, 0.8 * (1 - e / 5));
    for (let i = 0; i < 12; i++) { const L = (i % 3 ? 0.09 : 0.17) * size; c.spoke(at, axis, i * TAU / 12, r, r + L, c.soft() ? 0.05 : 0.032, c.soft() ? (hot ? BRONZE : DUSK) : col, (c.soft() ? 0.5 : 1) * a); }
  }
  /** A line of folded space. */
  function seam(c, a, b, w, col, al) {
    if (al <= 0.004 || c.solid()) return;
    const hot = col === GOLD;
    if (c.soft()) { c.line(a, b, w * 1.9, hot ? BRONZE : DUSK, 0.45 * al, 0.45 * al); return; }
    c.line(a, b, w * 3.4, hot ? AMBER : DEEP, 0.35 * al, 0.35 * al); c.line(a, b, w, col, 0.85 * al, 0.85 * al); c.line(a, b, w * 0.35, hot ? PALE : ICE, al, al);
  }

  // ---------------------------------------------------------------- bodies
  const KEYS = ['raiseR', 'raiseL', 'spreadR', 'spreadL', 'lean', 'legR', 'legL', 'headPitch', 'roll', 'tumble', 'y', 'yaw'];
  const mix = (a, b, k) => { const r = {}; for (const x of KEYS) r[x] = N(a[x] || 0, b[x] || 0, k); if (a.b || b.b) { const q = lerp(norm(a.b || b.b), norm(b.b || a.b), k); r.b = add(q, [1.25 * (1 - Math.min(1, len(q))), 0, 0]); } return r; }; // a blade swinging round goes by way of the front, never through the arm
  /** Poses in order: [[tick it is reached, pose, over how many ticks (6)], ...]. */
  const act = (t, keys) => { let p = mix(keys[0][1], keys[0][1], 0); for (let i = 1; i < keys.length; i++) { const [at, q, n = 6] = keys[i]; if (t > at - n) p = mix(p, q, smooth(at - n, at, t)); } return p; };
  const REST = { raiseR: 0.42, raiseL: 0.62, spreadR: -0.42, spreadL: -0.4, lean: 0, legR: 0.04, legL: -0.04, headPitch: 0.02 };
  const EASY = { raiseR: 0.08, raiseL: 0.08, spreadR: 0.08, spreadL: 0.08, legR: 0.03, legL: -0.03 };
  const TAKE = { raiseR: 1.6, raiseL: -0.12, spreadR: -0.06, spreadL: 0.12, lean: 0.1, legR: -0.32, legL: 0.3, headPitch: -0.06 };
  const HOLD = { raiseR: 1.0, raiseL: 1.0, spreadR: -0.5, spreadL: -0.5, lean: 0.12, legR: 0.1, legL: -0.12, headPitch: 0.22, y: -0.03 };
  const TURN = { raiseR: 1.18, raiseL: 0.98, spreadR: -0.55, spreadL: -0.5, lean: 0.08, legR: 0.04, legL: -0.04, headPitch: 0.5 };
  const HALT = { raiseR: 1.62, raiseL: 0.1, spreadR: 0, spreadL: 0.14, lean: -0.06, legR: 0.22, legL: -0.25 };
  const SNAP = { raiseR: 2.0, raiseL: 0.05, spreadR: 0.22, spreadL: 0.1, lean: -0.05, legR: 0.05, legL: -0.05, headPitch: 0.05 };
  const PALM = { raiseR: 1.42, raiseL: -0.35, spreadR: -0.05, spreadL: 0.2, lean: 0.2, legR: -0.42, legL: 0.42 };
  const HURT = { raiseR: 0.7, raiseL: 0.6, spreadR: 0.9, spreadL: 0.9, lean: -0.4, headPitch: -0.35, legR: 0.3, legL: -0.2 };
  const stride = (s, k = 1) => ({ raiseR: 0.55 * Math.sin(s) * k + 0.1, raiseL: -0.55 * Math.sin(s) * k + 0.1, spreadR: 0.06, spreadL: 0.06, lean: 0.1 * k, legR: -0.75 * Math.sin(s) * k, legL: 0.75 * Math.sin(s) * k });
  const at = (p, pose) => [p[0], p[1] + (pose.y || 0), p[2]];
  /** Draws solid things toward a colour: what's held in stopped time goes a little violet, and still. */
  const tinted = (c, col, k) => ({ solid: () => c.solid(), camera: () => c.camera(), boxM: (o, h, M, cc) => c.boxM(o, h, M, mixc(cc, col, k), 1) });
  /** A likeness of somebody: their own colours, seen through. */
  const ghost = (c, kind, p, yaw, pose, a, col, k = 0.35) => { if (!c.soft() || a <= 0.01) return; K.figure({ solid: () => true, camera: () => c.camera(), boxM: (o, h, M, cc) => c.boxM(o, h, M, col ? mixc(cc, col, k) : cc, a) }, kind, at(p, pose), yaw + (pose.yaw || 0), pose); };
  const hero = (c, p, yaw, pose, kind = 'hero') => { K.figure(c, kind, at(p, pose), yaw + (pose.yaw || 0), pose); return hand(at(p, pose), yaw + (pose.yaw || 0), pose); };
  /** A walk through places: [[tick, x, z, y], ...]. Gives where, which way, how far, and whether moving. */
  function go(t, keys) {
    let s = 0, yaw = null, i = 0; const P = k => [k[1], k[3] || 0, k[2]];
    if (t <= keys[0][0]) return { p: P(keys[0]), yaw: yawTo(P(keys[0]), P(keys[1])), s: 0, on: 0 };
    for (; i + 1 < keys.length; i++) { const a = P(keys[i]), b = P(keys[i + 1]), d = dist(a, b); if (d > 0.01) yaw = yawTo(a, b); if (t < keys[i + 1][0]) { const k = seg(t, keys[i][0], keys[i + 1][0]); return { p: lerp(a, b, k), yaw: yaw == null ? 0 : yaw, s: s + d * k, on: d > 0.01 ? Math.min(1, Math.min(t - keys[i][0], keys[i + 1][0] - t) / 3) : 0 }; } s += d; }
    return { p: P(keys[i]), yaw: yaw || 0, s, on: 0 };
  }
  const blend = (g, pose, w = 1) => mix(pose, stride(g.s * 2.7), g.on * w);

  /** How much of its own time somebody has had by tick t, if it is held (stopped) over these spans: [[from, to], ...]. */
  const ownTime = (t, held) => { let L = t; for (const [a, b] of held || []) if (t > a) L -= Math.min(t, b) - a; return L; };
  const isHeld = (t, held) => (held || []).some(([a, b]) => t >= a && t < b);
  /**
   * A foe, on its own clock. o.held: spans it is stopped; o.walk: [[own tick, x, z], ...]; o.swing: own ticks its blow lands;
   * o.hits: ticks it is struck; o.down: the tick it is knocked down, along o.dir by o.push; o.cage false: no clock of its own.
   */
  function foe(c, kind, p, yaw, t, o = {}) {
    const L = o.clock ? o.clock(t) : ownTime(t, o.held), held = isHeld(t, o.held) || o.still, s = hash(Math.round(p[0] * 9), Math.round(p[2] * 9)) * 9;
    let q = p, y = yaw, pose = kind === Z ? { raiseR: 1.35 + 0.06 * Math.sin(L * 0.13 + s), raiseL: 1.4 + 0.06 * Math.cos(L * 0.11 + s), lean: 0.05, legR: 0.08, legL: -0.08 } : kind === S ? { raiseR: 0.5, raiseL: 1.35, spreadL: 0.1, lean: 0.02, legR: -0.1, legL: 0.1 } : { ...EASY };
    if (o.walk) { const g = go(L, o.walk); q = g.p; if (g.on) { const w = Math.sin(g.s * 3.4 + s) * 0.55 * g.on; pose.legR = w; pose.legL = -w; } if (o.turn !== false) y = g.yaw; }
    for (const h of o.swing || []) { const e = L - h; if (e > -9 && e < 9) { const up = smooth(-9, -3, e) * (1 - smooth(-3, 0.5, e)), dn = smooth(-3, 0, e) * (1 - smooth(3, 9, e)); pose = mix(pose, { raiseR: 2.7, raiseL: 1.2, lean: -0.16, legR: 0.2, legL: -0.2 }, up); pose = mix(pose, { raiseR: 1.3, raiseL: 1.0, lean: 0.34, legR: -0.35, legL: 0.35 }, dn); } }
    if (o.pose) pose = mix(pose, o.pose(t, L), 1);
    for (const h of o.hits || []) { const e = t - h; if (e >= 0 && e < 10) { pose = mix(pose, HURT, (1 - e / 10) ** 2); pose.hurt = Math.max(0, 1 - e / 6); } }
    if (o.down != null && t >= o.down) {
      const e = t - o.down, k = easeOut(e / 13), d = norm(o.dir || [1, 0, 0]), back = mul(fwd(y), -1), sg = dot(d, back) >= 0 ? -1 : 1;
      q = add(add(q, mul(d, (o.push == null ? 1.6 : o.push) * k)), [0, 0.14 * k + 3 * (o.high || 0.5) * k * (1 - k), 0]);
      pose = { raiseR: 1.1 + 1.2 * k, raiseL: 0.7 + 1.5 * k, spreadR: 0.8, spreadL: 0.6, lean: 0.12 * sg, tumble: 1.45 * k * sg, legR: 0.4 * (1 - k) + 0.12, legL: -0.15, headPitch: 0.2, hurt: Math.max(0, 1 - e / 9) };
    }
    K.figure(held ? tinted(c, VIOLET, 0.3) : c, kind, at(q, pose), y, pose);
    if (o.cage !== false) for (const [a, b] of o.held || []) cage(c, q, t - a, b - a);
    return o.down != null && t >= o.down + 6 ? add(q, [0, 0.35, 0]) : bodyPoint(q, y, [0, 1.12, 0], pose.lean || 0);
  }
  /** Somebody's second, taken: a stopped clock under them, and round them the arc of what's left of it. */
  function cage(c, p, e, n, r = 0.78) {
    if (c.solid() || e < 0 || e > n + 7) return;
    const inn = smooth(0, 3, e), out = 1 - smooth(n, n + 6, e), k = 1 - k01(e / n), g = [p[0], p[1] + 0.05, p[2]];
    face(c, g, UP, r * (0.7 + 0.3 * easeOut(e / 4)) * (1 + 0.35 * smooth(n, n + 6, e)), TEN[0], TEN[1], VIOLET, inn * out);
    if (k > 0.01) { const w = [p[0], p[1] + 1.0, p[2]]; if (c.soft()) c.ring(w, UP, 0.56, 0.1, -Math.PI / 2, -Math.PI / 2 + TAU * k, DUSK, 0.5 * inn); else { c.ring(w, UP, 0.56, 0.08, -Math.PI / 2, -Math.PI / 2 + TAU * k, VIOLET, 0.7 * inn); c.ring(w, UP, 0.56, 0.022, -Math.PI / 2, -Math.PI / 2 + TAU * k, ICE, inn); } }
  }

  // ---------------------------------------------------------------- the dial
  const DIAL_R = 0.6;
  function slot(p, yaw, pose, n, i, r = DIAL_R + 0.09) { const y = yaw + (pose.yaw || 0), a = Math.PI / 2 - i / n * TAU, q = at(p, pose), m = bodyPoint(q, y, [-0.36, 1.2, 0], pose.lean || 0), o = add(mul(rgt(y), Math.cos(a)), mul(UP, Math.sin(a))); return { at: add(m, mul(o, r)), out: o, mid: m, f: fwd(y) }; }
  /** One mark: a small bar of gold, standing out from the middle. */
  function bar(c, s, k, big, col = GOLD) {
    const L = (big ? 0.12 : 0.085) * (0.4 + 0.6 * k), side = cross(s.out, s.f), M = [s.out[0], side[0], s.f[0], s.out[1], side[1], s.f[1], s.out[2], side[2], s.f[2]];
    if (c.solid()) { if (k > 0.05) c.boxM(s.at, [L, big ? 0.03 : 0.022, 0.018], M, mixc(col, PALE, 0.35), 1); return; }
    const a = add(s.at, mul(s.out, L * 1.25)), b = sub(s.at, mul(s.out, L * 1.25));
    if (c.soft()) c.line(a, b, 0.07, BRONZE, 0.4 * k, 0.4 * k); else { c.line(a, b, 0.13, AMBER, 0.45 * k, 0.45 * k); c.line(a, b, 0.045, col, 0.9 * k, 0.9 * k); }
  }
  /** The dial behind the shoulders: n places, lit of them holding a second (a fraction is one arriving or going out). */
  function dial(c, p, yaw, pose, n, lit, t, a = 1) {
    for (let i = 0; i < n; i++) {
      const s = slot(p, yaw, pose, n, i), k = k01(lit - i) * a, big = i % (n / 4) === 0;
      if (k > 0) bar(c, s, k, big);
      if (k < 1 && !c.solid()) { const x = add(s.at, mul(s.out, 0.07)), y = sub(s.at, mul(s.out, 0.07)); c.line(x, y, c.soft() ? 0.03 : 0.014, c.soft() ? BRONZE : AMBER, 0.35 * (1 - k) * a, 0.35 * (1 - k) * a); }
    }
  }
  /** A second on its way: a gold mark flying from a to b, turning like a thrown knife and trailing the way it came. */
  function second(c, a, b, e, n = 11, seed = 1) {
    if (e < 0 || e > n) return;
    const d = dist(a, b), m = add(lerp(a, b, 0.45), [0, 0.5 + 0.16 * d, 0.5 * (hash(seed, 3) - 0.5)]), f = x => lerp(lerp(a, m, x), lerp(m, b, x), x), k = e / n, x = k * k * (1.6 - 0.6 * k), q = f(x), v = norm(sub(f(Math.min(1, x + 0.03)), f(Math.max(0, x - 0.03))));
    const s = cross(v, UP), g = len(s) > 0.01 ? norm(s) : [0, 0, 1];
    if (c.solid()) { c.boxM(q, [0.12, 0.03, 0.022], K.along(v), mixc(GOLD, PALE, 0.4), 1); return; }
    const pts = [], w = [], al = [];
    for (let i = 0; i <= 10; i++) { const z = Math.max(0, x - 0.34 * (1 - i / 10)); pts.push(f(z)); w.push(0.075 * i / 10 + 0.004); al.push(0.85 * (i / 10) ** 1.4); }
    c.ribbonW(pts, w, c.soft() ? BRONZE : AMBER, al); if (c.glow()) { c.ribbonW(pts, w.map(z => z * 0.4), PALE, al); c.glowAt(q, 0.34, GOLD, 0.7); }
  }
  /** Marks going out of the dial as they are spent: each slides off its place and is gone. */
  function spent(c, p, yaw, pose, n, i, e) { if (e < 0 || e > 9 || c.solid()) return; const s = slot(p, yaw, pose, n, i, DIAL_R + 0.09 + 0.05 * e); const a = 1 - e / 9; c.line(add(s.at, mul(s.out, 0.13)), sub(s.at, mul(s.out, 0.13)), c.soft() ? 0.05 : 0.035, c.soft() ? BRONZE : GOLD, a, a); if (c.glow()) c.glowAt(s.at, 0.22, GOLD, 0.6 * a); }

  // ---------------------------------------------------------------- folds and fields
  /** Fold Space: the hole pinches shut where they were, a seam runs, and it opens where they are. e: ticks since. */
  function fold(c, a, b, e, o = {}) {
    if (e < 0 || e > 16) return;
    const A1 = chest(a, 1), B1 = chest(b, 1), k = e / 16, d = norm(sub(B1, A1));
    if (o.from) ghost(c, o.kind || 'hero', a, o.from.yaw, o.from.pose, 0.45 * (1 - smooth(0, 9, e)), VIOLET, 0.5);
    if (c.solid()) return;
    if (e < 9) { const r = 0.85 * (1 - easeOut(e / 8)); c.ring(A1, d, r, 0.08, 0, TAU, c.soft() ? DUSK : VIOLET, c.soft() ? 0.6 : 0.9); c.ring(A1, d, r * 0.6, 0.05, 0, TAU, c.soft() ? DUSK : ICE, 0.6); if (c.soft()) c.disc(A1, d, r * 0.9, DUSK, 0.6, 0.1); }
    if (e < 7) seam(c, lerp(A1, B1, easeIn(e / 7)), lerp(A1, B1, easeOut((e + 1) / 4)), 0.05, GOLD, 1 - e / 7);
    if (e < 12) { const r = 0.25 + 0.75 * easeOut(e / 6); face(c, [b[0], b[1] + 0.05, b[2]], UP, r, TEN[0] + e * 0.03, TEN[1] + e * 0.09, GOLD, 1 - smooth(5, 12, e)); if (e < 7) { c.ring(B1, d, r, 0.07, 0, TAU, c.soft() ? BRONZE : GOLD, 0.9 * (1 - e / 7)); if (c.glow()) c.glowAt(B1, 0.9, PALE, 0.5 * (1 - e / 7)); } }
  }
  /** A field's edge on the ground, with its low wall. stopped: violet and dead still; else amber, swaying. */
  function field(c, p, R, e, end, stopped, t) {
    if (c.solid() || e < 0 || e > end + 10) return;
    const a = smooth(0, 4, e) * (1 - smooth(end, end + 9, e)), r = R * easeOut(e / 9), col = stopped ? VIOLET : GOLD, dk = stopped ? DUSK : BRONZE, y = p[1] + 0.045;
    if (c.soft()) { c.disc([p[0], y, p[2]], UP, r, dk, 0.32 * a, 0.42 * a); c.ring([p[0], y, p[2]], UP, r, 0.16, 0, TAU, dk, 0.6 * a); return; }
    c.ring([p[0], y, p[2]], UP, r, 0.13, 0, TAU, stopped ? DEEP : AMBER, 0.55 * a); c.ring([p[0], y, p[2]], UP, r, 0.04, 0, TAU, col, 0.9 * a);
    for (let i = 0; i < 48; i++) { const g0 = i / 48 * TAU, g1 = (i + 1) / 48 * TAU, h = g => 0.55 + (stopped ? 0.12 * Math.sin(g * 9) : 0.14 * Math.sin(g * 9 + t * 0.06)), P = (g, z) => [p[0] + Math.cos(g) * r, y + z, p[2] + Math.sin(g) * r]; c.quad(P(g0, 0), P(g1, 0), P(g1, h(g1)), P(g0, h(g0)), col, 0.24 * a, 0.24 * a, 0, 0); }
  }
  /** Motes that hang in a stopped place, or fall as slow sand in a slowed one. */
  function motes(c, p, R, H, n, seed, fall, col, a) { if (!c.glow() || a <= 0.01) return; for (let i = 0; i < n; i++) { const g = hash(seed, i) * TAU, r = R * Math.sqrt(hash(seed, i + 300)); let y = hash(seed, i + 600) * H; y = ((y - fall) % H + H) % H; c.glowAt([p[0] + Math.cos(g) * r, p[1] + 0.1 + y, p[2] + Math.sin(g) * r], 0.05 + 0.05 * hash(seed, i + 900), col, a * (0.4 + 0.6 * hash(seed, i + 1200))); } }

  // ---------------------------------------------------------------- Hiro's sword
  const BLADE = 1.12;
  /** The katana: black wrap, dark guard, brass collar, a long blade bent gently away from its edge. g: { hand, dir, edge }. */
  function katana(c, g, a = 1) {
    const f = norm(g.dir); let e = sub(g.edge || [0, -1, 0], mul(f, dot(g.edge || [0, -1, 0], f))); e = len(e) < 0.01 ? basis(f)[0] : norm(e);
    const s = cross(f, e), M = [f[0], e[0], s[0], f[1], e[1], s[1], f[2], e[2], s[2]], box = (o, h, col) => c.boxM(o, h, M, col, a), P = (x, y = 0) => add(g.hand, add(mul(f, x), mul(e, y))), bend = x => -0.075 * (x / BLADE) ** 2;
    if (c.solid() || (c.soft() && a < 1)) {
      box(P(-0.03), [0.17, 0.026, 0.02], WRAP); box(P(0.145), [0.012, 0.065, 0.055], DARK); box(P(0.165), [0.018, 0.034, 0.018], BRASS);
      for (let i = 0; i < 7; i++) { const x0 = 0.18 + BLADE * i / 7, x = x0 + BLADE / 14, w = i === 6 ? 0.02 : 0.031; box(P(x, bend(x)), [BLADE / 14 + 0.004, w, 0.008], mixc(STEEL, EDGE, 0.25)); box(P(x, bend(x) + w * 0.75), [BLADE / 14 + 0.004, w * 0.3, 0.009], EDGE); }
    }
    if (a < 1 || c.solid()) return;
    const pts = []; for (let i = 0; i <= 6; i++) { const x = 0.18 + BLADE * i / 6; pts.push(P(x, bend(x) + 0.02)); }
    if (c.soft()) c.ribbon(pts, 0.03, STEEL, 0.7, 0.7); else c.ribbon(pts, 0.05, STEEL, 0.28, 0.36);
  }
  const MOUTH = [-0.2, 1.5, 0.24], TOE = [-0.27, 0.62, -0.42];
  /** The sheath on the back, right shoulder to left hip; full: the sword is in it, its grip over the shoulder. */
  function sheath(c, p, pose, yaw, full) {
    if (!c.solid()) return;
    const y = yaw + (pose.yaw || 0), q = at(p, pose), a = bodyPoint(q, y, MOUTH, pose.lean || 0), b = bodyPoint(q, y, TOE, pose.lean || 0), d = sub(b, a), M = K.along(d), L = len(d);
    c.boxM(lerp(a, b, 0.5), [L / 2, 0.038, 0.026], M, LACQUER, 1); c.boxM(lerp(a, b, 0.02), [0.03, 0.045, 0.034], M, BRASS, 1); c.boxM(lerp(a, b, 0.97), [0.03, 0.043, 0.03], M, BRASS, 1); c.boxM(lerp(a, b, 0.3), [0.03, 0.045, 0.032], M, DARK, 1);
    const u = bodyPoint(q, y, [0.13, 1.42, 0.2], pose.lean || 0), v = bodyPoint(q, y, [0.13, 0.82, -0.2], pose.lean || 0); c.boxM(lerp(u, v, 0.5), [dist(u, v) / 2, 0.04, 0.012], K.along(sub(v, u)), rgb(0x2a2320), 1);
    if (full) { const f = norm(d); c.boxM(sub(a, mul(f, 0.02)), [0.012, 0.055, 0.055], M, DARK, 1); c.boxM(sub(a, mul(f, 0.2)), [0.17, 0.026, 0.022], M, WRAP, 1); }
  }
  const IN = norm(sub(TOE, MOUTH));
  // the sword arm's poses. b: which way the blade points, in the body's own directions (forward, up, right)
  const SAFE = { raiseR: 0.55, raiseL: 0.5, spreadR: 0.12, spreadL: 0.1, lean: 0.04, legR: -0.2, legL: 0.22, b: [0.85, -0.35, 0.05] };
  const GUARD = { raiseR: 1.1, raiseL: 1.05, spreadR: -0.3, spreadL: -0.45, lean: 0.06, legR: -0.28, legL: 0.28, b: [0.72, 0.62, -0.05] };
  const REACH = { raiseR: 3.55, raiseL: 0.35, spreadR: 0.12, spreadL: 0.1, lean: 0.05, legR: 0.05, legL: -0.05, headPitch: 0.1, b: IN };
  const HIGH_R = { raiseR: 2.75, raiseL: 2.3, spreadR: 0.35, spreadL: -0.5, lean: -0.12, legR: 0.3, legL: -0.3, yaw: 0.45, b: [-0.55, 0.75, 0.35] };
  const LOW_L = { raiseR: 0.75, raiseL: 0.5, spreadR: -0.6, spreadL: 0.1, lean: 0.26, legR: -0.45, legL: 0.45, yaw: -0.5, b: [0.45, -0.72, -0.55] };
  const HIGH_R2 = { raiseR: 2.3, raiseL: 0.4, spreadR: 0.55, spreadL: 0.45, lean: -0.08, legR: 0.2, legL: -0.3, yaw: 0.35, b: [0.35, 0.8, 0.5] };
  const FLAT_R = { raiseR: 1.35, raiseL: 0.9, spreadR: 0.75, spreadL: -0.5, lean: 0.05, legR: 0.25, legL: -0.35, yaw: 0.75, b: [-0.25, 0.1, 1] };
  const FLAT_L = { raiseR: 1.4, raiseL: 0.2, spreadR: -0.7, spreadL: 0.6, lean: 0.14, legR: -0.4, legL: 0.4, yaw: -0.7, b: [0.25, 0.02, -1] };
  const LOW_R = { raiseR: 0.6, raiseL: 0.7, spreadR: 0.55, spreadL: -0.45, lean: 0.24, legR: -0.4, legL: 0.42, yaw: 0.45, b: [0.4, -0.75, 0.55] };
  const HIGH_L = { raiseR: 2.45, raiseL: 1.9, spreadR: -0.4, spreadL: 0.2, lean: -0.06, legR: 0.25, legL: -0.3, yaw: -0.4, b: [0.3, 0.85, -0.45] };
  const OVER = { raiseR: 2.95, raiseL: 2.9, spreadR: -0.12, spreadL: -0.2, lean: -0.16, legR: 0.3, legL: -0.3, b: [-0.7, 0.7, 0] };
  const DOWN = { raiseR: 0.95, raiseL: 0.9, spreadR: -0.2, spreadL: -0.25, lean: 0.34, legR: -0.5, legL: 0.5, b: [0.75, -0.65, 0] };
  /** The draw (out by from + 9) and the putting away (home, with a click, at click). */
  const DRAW = from => [[from, REST], [from + 5, REACH, 5], [from + 9, { ...HIGH_R2, b: [0.1, 0.95, 0.3] }, 4], [from + 15, SAFE, 6]];
  const AWAY = click => [[click - 15, SAFE, 6], [click - 6, { ...REACH, raiseR: 3.2, b: [0.12, -0.5, -0.45] }, 8], [click - 4, REACH, 3], [click, REACH], [click + 14, REST, 10]];
  /** Where the hand and blade are at t. */
  function arm(p, yaw, keys, t) { const pose = act(t, keys), y = yaw + (pose.yaw || 0), h = hand(at(p, pose), y, pose), b = norm(pose.b || [1, 0, 0]), dir = add(add(mul(fwd(y), b[0]), mul(UP, b[1])), mul(rgt(y), b[2])); return { pose, y, hand: h, dir, tip: add(h, mul(dir, 0.18 + BLADE)) }; }
  /**
   * Somebody with the sword. out: [drawn at, put away at]: before and after, it is on their back. slide: how far down the
   * sheath it has gone, so the click is the guard meeting the mouth. Returns the arm.
   */
  function swordsman(c, p, yaw, keys, t, out, o = {}) {
    const g = arm(p, yaw, keys, t), h = arm(p, yaw, keys, t - 0.4), v = sub(g.tip, h.tip), inHand = out && t >= out[0] && t < out[1], C = o.tint ? tinted(c, VIOLET, 0.3) : c;
    if (o.step) { const w = stride(o.step.s * 2.7 * (o.back ? -1 : 1), 0.7), k = o.step.on; g.pose.legR = N(g.pose.legR, w.legR, k); g.pose.legL = N(g.pose.legL, w.legL, k); }
    if (!o.ghost) { K.figure(C, o.kind || 'hero', at(p, g.pose), g.y, g.pose); sheath(c, p, g.pose, yaw, !inHand); } else ghost(c, o.kind || 'hero', p, yaw, g.pose, o.ghost, o.col, o.k);
    if (inHand) { const m = bodyPoint(at(p, g.pose), g.y, MOUTH, g.pose.lean || 0), k = t > out[1] - 4 ? seg(t, out[1] - 4, out[1]) : t < out[0] + 3 ? 1 - seg(t, out[0], out[0] + 3) : 0; katana(c, { hand: k > 0 ? add(g.hand, mul(g.dir, 0)) : g.hand, dir: g.dir, edge: len(v) > 0.02 ? v : [0, -1, 0] }, o.ghost || 1); g.mouth = m; }
    return g;
  }
  /** Rule 5: the path of the blade from tick a to tick b, longer than the blade by reach. */
  function pathOf(p, yaw, keys, a, b, reach = 1.18, off = [0, 0, 0]) {
    const inn = [], out = [], f = fwd(yaw);
    for (let i = 0; i <= 60; i++) { const g = arm(p, yaw, keys, N(a, b, i / 60)), h = add(g.hand, off), tip = add(h, mul(g.dir, (0.18 + BLADE) * reach)); if (dot(sub(tip, p), f) < 0.2) continue; inn.push(add(h, mul(g.dir, 0.6))); out.push(tip); }
    const L = [0]; for (let i = 1; i < out.length; i++) L.push(L[i - 1] + dist(out[i], out[i - 1]));
    const even = P => Array.from({ length: 25 }, (_, k) => { const s = L[L.length - 1] * k / 24; let j = 1; while (j < L.length - 1 && L[j] < s) j++; return lerp(P[j - 1], P[j], seg(s, L[j - 1], L[j])); });
    return { inn: even(inn), out: even(out) };
  }
  /** The middle of a cut's edge: where somebody has to be standing. */
  const middle = C => C.out[C.out.length >> 1];
  /** A straight cut from a to b (a fold's), standing on edge, as tall as h in the middle. */
  function lineCut(a, b, tilt = 0.3, h = 0.34) { const inn = [], out = []; for (let i = 0; i <= 24; i++) { const k = i / 24, m = lerp(a, b, k), w = h * Math.sin(k * Math.PI) ** 0.6; inn.push(add(m, [0, w * 0.5, -tilt * w])); out.push(add(m, [0, -w * 0.5, tilt * w])); } return { inn, out }; }
  /** A cut all the way round p. */
  function ringCut(p, r, y = 1.05) { const inn = [], out = []; for (let i = 0; i <= 56; i++) { const g = -i / 56 * TAU + 0.4; inn.push([p[0] + Math.cos(g) * (r - 0.55), y, p[2] + Math.sin(g) * (r - 0.55)]); out.push([p[0] + Math.cos(g) * r, y + 0.05 * Math.sin(g * 3), p[2] + Math.sin(g) * r]); } return { inn, out }; }
  /** A cut hanging: e ticks since it began (over grow ticks), f ticks since it landed (below 0: not yet). lost: it found nobody. */
  function hang(c, C, e, f, o = {}) {
    if (c.solid() || e < 0 || f > 10) return;
    const grow = o.grow || 3, n = C.out.length, m = Math.max(2, Math.ceil(n * k01((e + 0.6) / grow))), out = C.out.slice(0, m), inn = C.inn.slice(0, m), land = f >= 0, fresh = Math.max(0, 1 - e / 6), a = land ? Math.max(0, 1 - f / 9) : (o.a == null ? 1 : o.a), day = c.daylight > 0.7;
    const taper = i => Math.min(1, Math.min(i, (o.open ? n : m - 1) - i) / (n * 0.2) + 0.08), w = land ? 1.9 * a + 0.3 : 1 + 0.5 * fresh;
    // the flat of it: what the blade swept, faint, brightest at the edge
    const fa = (land ? 0.34 * Math.max(0, 1 - f / 5) : (day ? 0.2 : 0.1) + 0.2 * fresh) * a, col = land ? EDGE : c.soft() ? (day ? DUSK : STEEL) : STEEL;
    for (let i = 0; i + 1 < m; i++) c.quad(inn[i], out[i], out[i + 1], inn[i + 1], col, 0, fa * taper(i), fa * taper(i + 1), 0);
    const W = x => out.map((_, i) => x * w * (o.w || 1) * taper(i)), Al = x => out.map((_, i) => x * a * Math.min(1, taper(i) + 0.25));
    if (c.soft()) { c.ribbonW(out, W(day ? 0.1 : 0.06), DUSK, Al(0.75)); c.ribbonW(out, W(0.036), day ? EDGE : STEEL, Al(0.95)); return; }
    c.ribbonW(out, W(0.09), STEEL, Al(land ? 0.6 : 0.2)); c.ribbonW(out, W(0.022), EDGE, Al(land ? 1 : 0.75));
    if (!land) { const g = (e * 0.022) % 1.6; if (g < 1) c.glowAt(out[Math.min(m - 1, Math.floor(g * (m - 1)))], 0.13, EDGE, 0.8 * Math.sin(g * Math.PI)); }
  }
  /** What a cut does to whoever is in it: one bright line right across them, and it's done. */
  function slash(c, at0, dir, e, size = 1) {
    if (e < 0 || e > 12) return;
    const d = norm(dir), L = 0.95 * size * easeOut((e + 1.5) / 4), a = Math.max(0, 1 - e / 8);
    K.chips(c, at0, [0, 0.3, 1], 0, e, STEEL, 7, 5, 14, 0.17); if (c.solid()) return;
    const p = sub(at0, mul(d, L)), q = add(at0, mul(d, L)), pts = [p, lerp(p, q, 0.25), at0, lerp(p, q, 0.75), q], w = [0.004, 0.05, 0.075, 0.05, 0.004].map(x => x * size * (0.4 + a));
    c.ribbonW(pts, w.map(x => x * 1.8), c.soft() ? DUSK : VIOLET, pts.map(() => 0.6 * a)); c.ribbonW(pts, w, EDGE, pts.map(() => a)); if (c.glow() && e < 5) c.glowAt(at0, 0.8 * size, EDGE, 0.6 * (1 - e / 5));
  }
  /** The click: the guard meets the sheath over the shoulder. */
  const click = (c, g, e) => { if (!g.mouth && !g.at) return; const m = g.at || g.mouth; if (c.glow() && e >= 0 && e < 6) { c.glowAt(m, 0.5, PALE, 0.9 * (1 - e / 6)); } tick(c, m, [0.3, 0.2, 1], e, GOLD, 0.45); };
  const mouthOf = (p, yaw, pose) => bodyPoint(at(p, pose), yaw + (pose.yaw || 0), MOUTH, pose.lean || 0);

  // ---------------------------------------------------------------- things
  const block = (c, p, col, h = [0.5, 0.5, 0.5], yaw = 0) => { if (c.solid()) c.box(p, h[0], h[1], h[2], yaw, 0, 0, col, 1); };
  function creeper(c, p, yaw, L, swell = 0, tint = 0) {
    if (!c.solid()) return;
    const C = tint ? tinted(c, VIOLET, 0.3) : c, k = 1 + 0.18 * swell, g = mixc(rgb(0x4fa246), [1, 1, 1], 0.55 * swell * (Math.floor(L / 3) % 2)), M = rotY(-yaw), b = (o, h, col = g) => C.boxM(add(p, mv(M, mul(o, k))), mul(h, k), M, col, 1), w = 0.12 * Math.sin(L * 0.5);
    b([0, 0.74, 0], [0.12, 0.38, 0.23]); b([0, 1.36, 0], [0.24, 0.24, 0.24]); for (const x of [-1, 1]) for (const z of [-1, 1]) b([x * 0.16 + w * x * z, 0.18, z * 0.12], [0.12, 0.18, 0.11], mul(g, 0.85));
    const d = rgb(0x0c120c); for (const z of [-0.11, 0.11]) b([0.24, 1.42, z], [0.012, 0.05, 0.05], d); b([0.24, 1.28, 0], [0.012, 0.07, 0.05], d); for (const z of [-0.07, 0.07]) b([0.24, 1.24, z], [0.012, 0.07, 0.03], d);
  }
  /** A blow landing: a flash, chips and a short gold tick. */
  const thud = (c, at0, n, e, size = 1, col = STONE) => { K.chips(c, at0, n, 0, e, col, 7, 3, 14, 0.16); tick(c, at0, n, e, GOLD, size); };
  const shot = (c, p, d, tint) => K.arrow(tint ? tinted(c, VIOLET, 0.35) : c, p, d);
  function drops(c, C, R, H, n, fallen, a = 1) { if (c.solid()) return; for (let i = 0; i < n; i++) { const x = C[0] + (hash(41, i) - 0.5) * 2 * R, z = C[2] + (hash(42, i) - 0.5) * 2 * R, v = 0.8 + 0.4 * hash(44, i), y = ((hash(43, i) * H - fallen * v) % H + H) % H, l = 0.22; c.line([x, y, z], [x, y + l, z], c.soft() ? 0.016 : 0.012, c.soft() ? rgb(0x7d92c8) : ICE, 0.55 * a, 0.12 * a); } }

  const CAM = (x, y, dist, yaw = -0.98, pitch = 0.2, z = 0) => ({ target: [x, y, z], yaw, pitch, dist });
  const scenes = [], scene = s => scenes.push(s);
  /** How many seconds are on the dial: one more a moment after each tick in ins, one less at each in outs. */
  const count = (t, ins, outs = []) => ins.reduce((s, x) => s + step(t, x - 1, 3), 0) - outs.reduce((s, x) => s + step(t, x, 3), 0);
  /** Somebody with the power, and the dial at their back. */
  const player = (c, p, yaw, pose, n, lit, t) => { const H = hero(c, p, yaw, pose); dial(c, p, yaw, pose, n, lit, t); return H; };
  /** Taking a second: the ring of ticks at the touch, and the mark flying home to place i of the dial. */
  function took(c, from, home, e, seed = 1) { tick(c, from, norm(sub(home, from)), e, GOLD, 0.8); second(c, from, home, e - 1, 11, seed); }
  const wall = (c, x0, z0, nx, ny, nz, gone) => { for (let i = 0; i < nx; i++) for (let j = 0; j < ny; j++) for (let k = 0; k < nz; k++) if (!gone || !gone(i, j, k)) block(c, [x0 + i + 0.5, j + 0.5, z0 + k + 0.5], mul(BRICK, 0.9 + 0.2 * hash(i * 7 + j, k * 3 + j * 5)), [0.495, 0.495, 0.495]); };

  // ================================================================ 1 the rule
  scene({
    id: 'second', name: 'One second', kind: 'The rule everything follows', length: 116, night: true,
    camFor: o => o.v === 'take' ? CAM(0.75, 0.95, 6.0, -1.16, 0.32) : CAM(0.15, 1.0, 4.7, -1.2, 0.2),
    options: [{ key: 'v', label: 'Press', values: [['take', 'Take one'], ['give', 'Give one away']], start: 0 }],
    about: 'Touch a foe and you take the next second of its life. It stands there, half way through a swing, and the second joins the dial at your back as a mark of gold. Then it is yours to spend, or to give to a friend.',
    beatsFor: o => ({ take: [[16, 'Two fingers. Its second is yours'], [35, 'Another'], [36, 'The first one gets going again, and hits where you were'], [55, 'A third'], [62, 'A palm. Nothing happens yet'], [75, 'Its second is up, and it finds out']], give: [[14, 'A hand on their shoulder. The second is theirs'], [42, 'The blow that should have landed stops an inch short'], [48, 'They step aside'], [63, 'It lands on nobody'], [72, 'Their turn']] })[o.v],
    build: ['A robbed foe is one more branch in the question that already asks who is holding whom, so blows on it wait and land by the code there is.', 'Only two things are drawn on it: a stopped clock at its feet, and an arc round its chest that runs down as the second does.', 'The mark leaves the spot you touched, and lands in its own place on the dial.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'take') {
        const g = go(t, [[0, -3.7, 0.1], [13, -1.5, -0.42], [20, -1.5, -0.42], [32, 0.72, 0.55], [39, 0.72, 0.55], [51, 2.72, -0.42], [200, 2.72, -0.42]]);
        let pose = blend(g, EASY, 0.9), yaw = g.yaw; const T = [16, 35, 55];
        for (const h of T) { const w = smooth(h - 5, h - 0.5, t) * (1 - smooth(h + 5, h + 9, t)); pose = mix(pose, TAKE, w); if (w > 0.01) yaw = N(yaw, 0, w); }
        pose = act(t, [[58, pose], [62, { ...PALM, y: 0 }, 3], [69, PALM], [80, { ...REST, yaw: 0 }, 9]]); if (t < 58) pose = mix(pose, pose, 0);
        if (t >= 51) yaw = 0;
        const F = [[[0, 0.9, -0.42], [16, -0.62, -0.42]], [[0, 3.1, 0.55], [35, 1.6, 0.55]], [[0, 5.1, -0.42], [55, 3.6, -0.42]]], own = [21, 40, 60], kind = [Z, S, Z];
        F.forEach((w, i) => {
          const f = foe(c, kind[i], [w[1][1], 0, w[1][2]], Math.PI, t, { held: [[T[i], T[i] + 20]], walk: i < 2 ? [w[0], w[1], [T[i] + 6, w[1][1] - 0.35, w[1][2]], [T[i] + 60, w[1][1] - 0.5, w[1][2]]] : w, swing: [own[i]], down: i === 2 ? 75 : null, dir: [1, 0, 0.1], push: 2.6, hits: i === 2 ? [75] : [] });
          const p0 = [w[1][1] - 0.18, 1.18, w[1][2]], s = slot(g.p, yaw, pose, 4, i);
          took(c, p0, s.at, t - T[i], i + 1); if (i === 2) thud(c, [3.45, 1.2, -0.42], [-1, 0, 0], t - 75, 1, STEEL);
          if (i === 2 && c.glow() && t > 62 && t < 75) c.glowAt([3.42, 1.2, -0.42], 0.3 + 0.03 * (t - 62), GOLD, 0.7);
        });
        player(c, g.p, yaw, pose, 4, count(t, [28, 47, 67]), t);
        return;
      }
      // give: a friend's next blow is stopped
      const P = [-1.05, 0, 0.55], y = -0.5, pose = act(t, [[0, REST], [12, { ...TAKE, raiseR: 1.45, lean: 0.12 }, 8], [24, { ...TAKE, raiseR: 1.45, lean: 0.12 }], [36, REST, 10]]);
      const a = go(t, [[0, 0.02, 0], [47, 0.02, 0], [57, -0.05, 1.35], [120, -0.05, 1.35]]);
      let ap = act(t, [[0, { ...EASY, raiseR: 0.5, raiseL: 0.6 }], [40, { ...EASY, raiseR: 0.7, raiseL: 1.3, lean: -0.1 }, 6], [47, { ...EASY, raiseR: 0.7, raiseL: 1.3, lean: -0.1 }], [58, EASY, 6], [68, { ...EASY, raiseR: 2.4, lean: -0.1 }, 6], [72, { raiseR: 1.2, lean: 0.3, legR: -0.4, legL: 0.4 }, 3], [84, EASY, 9]]);
      ap = mix(ap, stride(t * 0.55, 0.8), t > 47 && t < 57 ? 0.6 : 0);
      K.figure(c, A, a.p, t < 58 ? 0 : N(0, -0.95, smooth(58, 66, t)), ap);
      const foeAt = [0.98, 0, 0]; foe(c, Z, foeAt, Math.PI, t, { held: [[42, 62]], walk: [[0, 3.2, 0], [34, 1.0, 0], [100, 1.0, 0]], turn: false, swing: [44], hits: [72], down: 72, dir: [0.8, 0, -0.6], push: 2 });
      thud(c, [0.86, 1.2, 0.1], [-0.5, 0, 0.8], t - 72, 0.9, STEEL);
      const H = player(c, P, y, pose, 4, 3 - step(t, 13, 3), t), sh = bodyPoint([0.02, 0, 0], 0, [-0.1, 1.5, 0.28]), s = slot(P, y, pose, 4, 2);
      second(c, s.at, sh, t - 13, 6, 4); tick(c, sh, [0, 1, 0.3], t - 18, GOLD, 0.6);
      if (t > 18 && t < 42) { const q = add(sh, [0, 0.3 + 0.03 * Math.sin(t * 0.2), 0]); bar(c, { at: q, out: UP, f: [1, 0, 0] }, 1, true); if (c.glow()) c.glowAt(q, 0.3, GOLD, 0.5); }
      if (t >= 40) { second(c, add(sh, [0, 0.3, 0]), [0.62, 1.5, 0.1], t - 39, 4, 2); tick(c, [0.5, 1.45, 0.08], [1, 0, 0], t - 42, GOLD, 1.1); }
    },
  });

  // ================================================================ 2 the sword
  scene({
    id: 'sword', name: 'Hiro\'s sword', kind: 'A cut stays where you made it until you put the sword away', length: 132, night: true,
    cam: CAM(0.15, 1.05, 6.4, -1.08, 0.29),
    about: 'With Hiro\'s sword, every cut stays hanging in the air where the edge went. So you don\'t cut where they are. You cut where they are going to be, walk away, and slide the sword home. At the click, all of it lands at once.',
    beats: [[4, 'Over the shoulder, and out'], [23, 'Down'], [35, 'Up. There is nobody there yet'], [46, 'Across'], [52, 'You back off, and they come after you'], [98, 'The click'], [98, 'Every cut lands on whoever is standing in it']],
    build: ['The hanging line is the blade\'s own path, sampled from the swing that made it, so it is where the player saw the edge go.', 'It is steel, not gold: thin, bright along the edge, with a faint sheet behind it for what the blade swept.', 'The click is the guard meeting the sheath. Sound, flash and damage all wait for that one moment.', 'New body motion for all of it: hips, then arm, then edge, and the sheathing slower than the draw.'],
    draw(c, t) {
      const g = go(t, [[0, -0.9, -0.2], [14, -0.9, -0.2], [21, 0.1, -1.0], [28, 0.1, -1.0], [35, 0.3, 0.75], [39, 0.3, 0.75], [45, -0.65, 0], [51, -0.65, 0], [80, -2.7, 0.05], [200, -2.7, 0.05]]), click0 = 98;
      const keys = [...DRAW(3), [22.5, HIGH_R, 4], [25.5, LOW_L, 3], [29, LOW_L], [34, LOW_R, 5], [37.5, HIGH_L, 3.5], [40, HIGH_L], [45, FLAT_R, 5], [48.5, FLAT_L, 3.5], [58, SAFE, 8], ...AWAY(click0)];
      const cuts = [[pathOf([0.1, 0, -1.0], 0, keys, 22.6, 25.4, 1.25), 23.4], [pathOf([0.3, 0, 0.75], 0, keys, 34.1, 37.4, 1.25), 35], [pathOf([-0.65, 0, 0], 0, keys, 45.1, 48.4, 1.35), 46]];
      const s = swordsman(c, g.p, 0, keys, t, [6, click0], { step: g });
      dial(c, g.p, 0, s.pose, 8, 6 + count(t, [], [24, 35, 47]) + count(t, [click0 + 8, click0 + 10, click0 + 12]), t);
      const F = [[Z, 7.4], [S, 8.4], [Z, 7.9]].map(([k, x], i) => { const m = middle(cuts[i][0]); return [k, x, m[2] * 1.15, m[0] - 0.08, m[2]]; });
      F.forEach(([k, x, z, x1, z1], i) => { foe(c, k, [x1, 0, z1], Math.PI, t, { walk: [[0, x, z], [click0 - 2, x1, z1], [click0 + 60, x1, z1]], turn: false, down: click0 + i, hits: [click0 + i], dir: [1, 0, 0.3 * (i - 1)], push: 1.7 + 0.4 * i, cage: false }); });
      cuts.forEach(([C, at0], i) => hang(c, C, t - at0, t - click0 - i));
      if (t >= click0) { click(c, { at: mouthOf(g.p, 0, s.pose) }, t - click0); F.forEach(([, , , x1, z1], i) => { const p = [x1 - 0.1, 1.15, z1]; slash(c, p, [[0.2, -1, -0.6], [0.1, 1, -0.7], [0.1, 0.1, 1]][i], t - click0 - i, 1.2); second(c, p, slot(g.p, 0, s.pose, 8, 3 + i).at, t - click0 - 2 - i, 9, i); }); }
    },
  });

  // ================================================================ 3 the dial
  scene({
    id: 'dial', name: 'The dial', kind: 'What you carry, and what everyone can read', length: 120, night: true,
    camFor: o => CAM(-0.1, 1.2, 4.1, 0.42, 0.1),
    options: [{ key: 'lv', label: 'Level', values: [[1, 'Level 1'], [10, 'Level 10'], [20, 'Level 20']], start: 1 }, { key: 's', label: 'The sword', values: [['no', 'Without'], ['yes', 'With']], start: 1 }],
    about: 'A mark for every second you have taken, standing behind your shoulders where the hours of a clock would be. Take one and it swings into place. Spend one and it goes out. With Hiro\'s sword on your back, the sheath is the hand.',
    beatsFor: o => o.lv === 1 ? [[8, 'Four places, at the quarters'], [70, 'Full'], [92, 'Two spent']] : o.lv === 10 ? [[8, 'Eight. Rain takes its time going past you'], [70, 'Full'], [92, 'Two spent']] : [[8, 'All twelve'], [74, 'Full, and one more: the thirteenth'], [92, 'When you stop, everything about you stops']],
    build: ['Solid little bars with a short glow, not a painted circle, so they read by day and never hide the skin.', 'Seen from the side the dial leans with the back. In first person the marks stand round the edge of the hand.'],
    draw(c, t) {
      const { lv, s } = this.opt, n = lv === 1 ? 4 : lv === 10 ? 8 : 12, pose = act(t, [[0, REST], [58, { ...REST, lean: 0.03 }, 50], [92, { ...REST, lean: 0.03 }], [96, SNAP, 4], [104, SNAP], [116, REST, 10]]), p = [0, 0, 0], ins = [];
      for (let i = 0; i < n; i++) ins.push(14 + i * 52 / n);
      const L = count(t, ins, [96, 98]);
      hero(c, p, 0, pose); if (s === 'yes') sheath(c, p, pose, 0, true);
      dial(c, p, 0, pose, n, L, t);
      ins.forEach((x, i) => { const g = hash(i, 5) * TAU, src = [1.8 + 1.4 * hash(i, 7), 0.7 + 1.3 * hash(i, 8), 3.2 * (i % 2 ? 1 : -1) * (0.7 + 0.3 * Math.cos(g))]; second(c, src, slot(p, 0, pose, n, i).at, t - x + 11, 11, i); });
      for (const [i, x] of [[n - 1, 96], [n - 2, 98]]) spent(c, p, 0, pose, n, i, t - x);
      if (lv === 20 && !c.solid()) { const k = smooth(72, 78, t) * (1 - smooth(94, 98, t)), m = slot(p, 0, pose, n, 0); if (k > 0) { bar(c, { at: m.mid, out: UP, f: [1, 0, 0] }, k, true, PALE); if (c.glow()) c.glowAt(m.mid, 0.9, GOLD, 0.6 * k); tick(c, m.mid, [1, 0, 0], t - 74, GOLD, 0.8); } }
      if (lv > 1) { const fall = t * (lv === 20 ? 0.02 : 0.05); drops(c, [0, 0, 0], 2.6, 3.4, 170, fall * 1.4, 0.9); }
    },
  });

  // ================================================================ 4 Fold Space
  scene({
    id: 'fold', name: 'Fold Space', kind: 'Level 1, how you press it changes it', length: 96, night: true,
    camFor: o => o.v === 'run' ? CAM(0.4, 1.0, 7.6, -1.14, 0.24) : CAM(0.2, 1.0, 6.2, -1.14, 0.2),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap at a foe'], ['hold', 'Hold'], ['run', 'Sprinting'], ['dodge', 'After a dodge']], start: 0 }],
    about: 'Where you are pinches shut and opens somewhere else. Tap while looking at a foe and you come out behind it with its second already in your hand. Hold, and you stand there first, faintly. At a sprint it is three folds in a row, foe to foe.',
    beatsFor: o => ({ tap: [[12, 'Gone'], [14, 'Behind it, two fingers on its back'], [34, 'It swings at where you were']], hold: [[8, 'You are there already, faintly'], [30, 'Turn, and it turns'], [48, 'Let go']], run: [[12, 'One'], [22, 'Two'], [32, 'Three. All three are standing still'], [48, 'And then they aren\'t']], dodge: [[10, 'The blow comes. You are not there'], [26, 'And you are back where you were a second ago'], [34, 'It is facing the wrong way']] })[o.v],
    build: ['A pinch and an opening, one tick apart, joined by a single gold seam. No smoke, no sparks.', 'The likeness you leave in the old place is your own skin going violet, and lasts under half a second.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const a = [-2.9, 0, 0], b = [1.72, 0, 0], T = 12, ya = 0, yb = Math.PI, before = act(t, [[0, REST], [9, { ...TAKE, raiseR: 1.0, lean: 0.22 }, 6]]), after = act(t, [[12, TAKE], [22, TAKE], [32, REST, 9], [44, { ...PALM, raiseR: 0.6, lean: -0.05 }, 6], [47, PALM, 2.5], [60, REST, 10]]);
        foe(c, Z, [0.86, 0, 0], Math.PI, t, { held: [[14, 34]], walk: [[0, 2.0, 0], [14, 0.86, 0], [90, 0.86, 0]], turn: false, swing: [19], hits: [47], down: 47, dir: [-1, 0, 0.15], push: 2.2 });
        const H = t < T ? player(c, a, ya, before, 4, 1, t) : player(c, b, yb, after, 4, 1 + step(t, 25, 3), t);
        fold(c, a, b, t - T, { from: { yaw: ya, pose: before } }); took(c, [1.02, 1.2, 0], slot(b, yb, after, 4, 1).at, t - 14, 2); thud(c, [1.0, 1.2, 0], [1, 0, 0], t - 47, 1, STEEL);
      } else if (v === 'hold') {
        const a = [-2.8, 0, 0.2], T = 48, y1 = N(0, 2.2, smooth(18, 38, t)), b = [2.0, 1, -0.3], pre = act(t, [[0, REST], [8, HOLD, 7]]), aft = act(t, [[48, { ...HOLD, lean: 0.1 }], [58, REST, 10]]);
        block(c, [2.0, 0.5, -0.3], STONE, [0.7, 0.5, 0.7]); block(c, [3.2, 0.5, -1.2], STONE, [0.5, 0.5, 0.5]);
        if (t < T) { player(c, a, 0, pre, 4, 2, t); const k = smooth(5, 11, t); ghost(c, 'hero', b, y1, REST, 0.34 * k, GOLD, 0.3); if (!c.solid()) face(c, [b[0], b[1] + 0.05, b[2]], UP, 0.7, TEN[0], TEN[1] + 0.35 * smooth(18, 38, t), GOLD, 0.8 * k); if (!c.solid()) { const p0 = chest(a, 1), p1 = chest(b, 1); for (let i = 1; i < 12; i++) if (i % 2) seam(c, lerp(p0, p1, i / 12), lerp(p0, p1, (i + 0.6) / 12), 0.018, GOLD, 0.5 * k); } } else player(c, b, y1, aft, 4, 2, t);
        fold(c, a, b, t - T, { from: { yaw: 0, pose: HOLD } });
      } else if (v === 'run') {
        const F = [[-0.5, -0.7], [1.5, 0.75], [3.4, -0.45]], T = [12, 22, 32], g0 = go(t, [[0, -4.4, 0], [12, -2.7, 0], [13, -2.6, 0]]);
        const S1 = F.map(([x, z]) => [x + 0.84, 0, z]), i = t < 12 ? -1 : t < 22 ? 0 : t < 32 ? 1 : 2, pos = i < 0 ? g0.p : S1[i], yaw = i < 0 ? 0 : Math.PI;
        const pose = i < 0 ? blend(g0, { ...EASY, lean: 0.24 }, 1) : act(t, [[T[i] + 0.5, TAKE], [T[i] + 6, TAKE], ...(i === 2 ? [[46, REST, 9], [52, SNAP, 4], [62, SNAP], [74, REST, 9]] : [])]);
        F.forEach(([x, z], k) => { foe(c, k === 1 ? S : Z, [x, 0, z], Math.PI, t, { held: [[T[k] + 2, 53]], swing: [T[k] + 6], hits: [53], down: k === 1 ? null : 53, dir: [-1, 0, 0.2 * (1 - k)], push: 1.3 }); took(c, [x + 0.15, 1.2, z], slot(pos, yaw, pose, 8, k + 1).at, t - T[k] - 2, k); thud(c, [x + 0.15, 1.2, z], [1, 0, 0], t - 53, 0.8, STEEL); });
        player(c, pos, yaw, pose, 8, 1 + count(t, [25, 35, 45]), t);
        fold(c, [-2.7, 0, 0], S1[0], t - 12, { from: { yaw: 0, pose: blend(g0, EASY, 1) } }); fold(c, S1[0], S1[1], t - 22, { from: { yaw: Math.PI, pose: TAKE } }); fold(c, S1[1], S1[2], t - 32, { from: { yaw: Math.PI, pose: TAKE } }); tick(c, bodyPoint(pos, yaw, [0.4, 1.8, 0.3]), [0, 0.3, 1], t - 53, GOLD, 0.5);
      } else {
        const a = [0, 0, 0], d = [-1.2, 0, -1.9], pre = act(t, [[0, REST], [8, { ...REST, lean: -0.1 }, 6]]), mid = act(t, [[10, { ...HOLD, lean: 0.3, y: -0.12, legR: -0.5, legL: 0.5 }], [22, { ...REST, lean: 0.1 }, 8]]), aft = act(t, [[26, TAKE], [36, TAKE], [44, { ...PALM, raiseR: 0.6 }, 6], [47, PALM, 2.5], [60, REST, 10]]);
        const q = t < 10 ? [a, 0, pre] : t < 26 ? [d, 0.8, mid] : [a, 0, aft];
        foe(c, Z, [0.95, 0, 0], N(Math.PI, Math.PI + 1.0, smooth(15, 23, t)), t, { held: [[28, 48]], swing: [11, 34], hits: [48], down: 48, dir: [1, 0, 0.1], push: 2.2 });
        player(c, q[0], q[1], q[2], 4, 1 + step(t, 39, 3), t); if (t >= 10 && t < 22) ghost(c, 'hero', a, 0, { ...REST, lean: -0.1 }, 0.42 * (1 - smooth(12, 22, t)), GOLD, 0.3);
        fold(c, d, a, t - 26, { from: { yaw: 0.8, pose: mid } }); took(c, [0.8, 1.2, 0], slot(a, 0, aft, 4, 1).at, t - 28, 5); thud(c, [0.8, 1.2, 0], [-1, 0, 0], t - 48, 1, STEEL);
      }
    },
  });

  // ================================================================ 5 Between Seconds
  const arrowAt = (c, a, b, k, tint) => shot(c, lerp(a, b, k), norm(sub(b, a)), tint);
  scene({
    id: 'slow', name: 'Between Seconds', kind: 'Level 1, slowed or stopped', length: 120, night: true,
    camFor: o => o.v === 'freeze' ? CAM(0.3, 1.1, 7.4, -1.1, 0.27) : o.v === 'hold' ? CAM(0.5, 1.0, 5.4, -1.16, 0.2) : o.v === 'dodge' ? CAM(0.1, 1.05, 4.5, -1.3, 0.16) : CAM(0.4, 1.0, 7.0, -1.12, 0.27),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap: slow'], ['hold', 'Hold on one foe'], ['freeze', 'Sneaking: Freeze'], ['run', 'Sprinting'], ['dodge', 'After a dodge']], start: 2 }],
    about: 'Slow everything, or stop only the one you are looking at. Sneaking stops the lot, and the seconds on your dial are spent before your stamina is. At a sprint the slowed air comes with you.',
    beatsFor: o => ({ tap: [[14, 'Everything around you slows'], [40, 'And it\'s an easy place to take a second'], [92, 'Let go']], hold: [[10, 'Only that one'], [30, 'Whatever you do to it waits'], [78, 'Let go, and it all lands']], freeze: [[14, 'Stopped. The seconds on your dial go first'], [34, 'Move an arrow'], [62, 'The dial is empty: now it\'s stamina'], [84, 'Time goes on']], run: [[10, 'Six blocks of slow air, and it goes where you go'], [52, 'You run through them; they wade']], dodge: [[10, 'The fist came to where your head was, and there it stays'], [24, 'Whoever threw it hangs off the end of it'], [60, 'Let go']] })[o.v],
    build: ['Slow is gold and stopped is violet, always, so a glance tells you which.', 'The edge is a low wall of light on the ground, dead level when time has stopped and swaying when it has only slowed.', 'Everything inside keeps its own clock: arrows, feet, falling blocks and the dust all come from it.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap' || v === 'run') {
        const T0 = v === 'tap' ? 14 : 10, T1 = v === 'tap' ? 92 : 100, slow = x => x < T0 ? x : x < T1 ? T0 + (x - T0) * 0.2 : T0 + (T1 - T0) * 0.2 + (x - T1);
        let g, pose;
        if (v === 'tap') { g = go(t, [[0, -1.6, 0], [28, -1.6, 0], [40, 0.35, 0.2], [48, 0.35, 0.2], [62, -0.8, 1.5], [200, -0.8, 1.5]]); pose = act(t, [[0, REST], [12, TURN, 9], [22, TURN], [30, EASY, 7]]); if (t > 30) pose = blend(g, EASY, 1); const w = smooth(36, 40, t) * (1 - smooth(47, 51, t)); pose = mix(pose, TAKE, w); pose = mix(pose, REST, smooth(63, 72, t)); }
        else { g = go(t, [[0, -5.2, 0.2], [10, -4, 0.2], [52, 0.2, 0.2], [96, 4.8, 0.3], [200, 4.8, 0.3]]); pose = blend(g, { ...EASY, lean: 0.24 }, 1.25); if (t > 96) pose = mix(pose, REST, smooth(96, 106, t)); }
        const yaw = v === 'tap' && t > 62 ? N(g.yaw, g.yaw - 2.4, smooth(62, 70, t)) : v === 'tap' && t < 28 ? 0 : g.yaw;
        const fc = v === 'tap' ? [-1.6, 0, 0] : g.p, R = v === 'tap' ? 4.6 : 2.7;
        field(c, fc, R, t - T0, T1 - T0, false, t); motes(c, fc, R, 2.2, 40, 3, slow(t) * 0.06, GOLD, 0.5 * smooth(T0, T0 + 8, t) * (1 - smooth(T1, T1 + 8, t)));
        const F = v === 'tap' ? [[Z, 3.4, 0.1, 1.2], [S, 4.4, 1.5, 2.6], [Z, 3.6, -1.6, 1.0]] : [[Z, -1.4, -0.75, -2], [S, 1.2, 1.3, 0.9], [Z, 3.0, -0.8, 2]];
        F.forEach(([k, x, z, x1], i) => {
          const near = v === 'tap' ? 1 : smooth(3.6, 2.4, Math.abs(g.p[0] - x)); let L = slow(t);
          if (v === 'run') { L = 0; for (let q = 0; q < t; q += 1) { const hx = go(q, [[0, -5.2, 0.2], [10, -4, 0.2], [52, 0.2, 0.2], [96, 4.8, 0.3], [200, 4.8, 0.3]]).p[0]; L += Math.abs(hx - x) < 2.7 && q > T0 && q < T1 ? 0.2 : 1; } }
          foe(c, k, [x, 0, z], Math.PI, t, { clock: () => L, walk: [[0, x, z], [v === 'tap' ? 40 : 90, x1, z * 0.8]], turn: false, cage: false, still: false, held: i === 0 && v === 'tap' ? [[42, 47]] : [] });
          if (i === 0 && v === 'tap') { const q = go(L, [[0, x, z], [40, x1, z * 0.8]]).p; took(c, [q[0] - 0.15, 1.2, q[2]], slot(g.p, yaw, pose, 4, 2).at, t - 42, 3); }
        });
        if (v === 'tap') for (let i = 0; i < 3; i++) arrowAt(c, [5.4, 1.5, 1.4 - i * 0.2], [-1.8, 1.1 + 0.2 * i, -0.2 + 0.3 * i], (slow(t) * 0.09 - i * 0.16 + 0.05) % 1.4);
        player(c, g.p, yaw, pose, 4, 2 + (v === 'tap' ? step(t, 52, 3) : 0), t);
      } else if (v === 'hold') {
        const P = [-1.5, 0, 0.1], b = -0.05, g = go(t, [[0, -1.5, 0.1], [22, -1.5, 0.1], [30, 0.08, 0.1], [54, 0.08, 0.1], [66, -1.4, 0.4], [200, -1.4, 0.4]]);
        let pose = act(t, [[0, REST], [10, HALT, 6], [20, HALT], [28, { ...HALT, raiseL: 1.4, raiseR: 0.5 }, 6]]);
        const pun = (h, side) => { const w = smooth(h - 5, h - 2.5, t) * (1 - smooth(h - 2.5, h, t)), k = smooth(h - 2.5, h, t) * (1 - smooth(h + 1.5, h + 5, t)); pose = mix(pose, side ? { ...PALM, raiseR: 0.4, lean: -0.05 } : { ...PALM, raiseL: 0.4, raiseR: 0.6, lean: -0.05 }, w); pose = mix(pose, side ? PALM : { ...PALM, raiseR: -0.3, raiseL: 1.45, legR: 0.4, legL: -0.4 }, k); };
        if (t > 22) pose = blend(g, t < 54 ? { ...EASY, raiseL: 0.5, raiseR: 0.6 } : EASY, 1); pun(35, true); pun(42, false); pun(49, true); if (t > 66) pose = mix(pose, act(t, [[66, REST], [74, SNAP, 6], [84, SNAP], [96, REST]]), smooth(66, 70, t));
        const F = [0.95, 0, 0.1]; foe(c, Z, F, Math.PI, t, { held: [[10, 78]], cage: false, swing: [14], hits: [78], down: 78, dir: [1, 0, 0.05], push: 3.6, high: 0.9 });
        foe(c, S, [3.0, 0, -1.4], Math.PI, t, { walk: [[0, 3.8, -1.5], [60, 1.9, -1.4], [200, 1.9, -1.4]], turn: false });
        if (!c.solid()) { const a = smooth(10, 15, t) * (1 - smooth(78, 84, t)); face(c, [F[0], 0.05, F[2]], UP, 0.85, TEN[0], TEN[1], VIOLET, a); const H = bodyPoint(g.p, 0, [0.7, 1.35, 0.3]); if (t < 24) { const k = smooth(8, 12, t) * (1 - smooth(18, 24, t)); seam(c, H, [0.8, 1.3, 0.1], 0.02, VIOLET, 0.7 * k); } }
        [35, 42, 49].forEach((h, i) => { const q = [0.78, 1.32 - 0.12 * i, 0.1 + 0.16 * (i - 1)]; if (t >= h && t < 78) { tick(c, q, [-1, 0, 0], t - h, VIOLET, 0.6); if (c.glow()) c.glowAt(q, 0.2 + 0.02 * Math.min(10, t - h), GOLD, 0.8); if (!c.solid()) c.ring(q, [1, 0, 0], 0.13, 0.03, 0, TAU, c.soft() ? BRONZE : GOLD, 0.9); } thud(c, q, [-1, 0, 0], t - 78 - i * 1.2, 1.1, STEEL); });
        tick(c, bodyPoint(g.p, g.yaw, [0.4, 1.8, 0.3]), [0, 0.3, 1], t - 76, GOLD, 0.4);
        player(c, g.p, t > 60 ? 0 : g.yaw, pose, 4, 2, t);
      } else if (v === 'freeze') {
        const T0 = 14, T1 = 84, held = [[T0, T1]], L = ownTime(t, held);
        const g = go(t, [[0, -2.2, 0.2], [22, -2.2, 0.2], [34, -0.55, 0.75], [44, -0.55, 0.75], [58, 1.35, 1.35], [200, 1.35, 1.35]]);
        let pose = act(t, [[0, REST], [10, { ...HOLD, y: -0.08 }, 7], [13, { ...HOLD, y: -0.12, lean: 0.2 }, 3], [15.5, HALT, 2.5], [22, HALT]]); if (t > 22) pose = blend(g, EASY, 1);
        const w = smooth(35, 38, t) * (1 - smooth(43, 46, t)); pose = mix(pose, { ...TAKE, raiseR: 1.55, lean: 0.02 }, w); if (t > 58) pose = act(t, [[58, pose], [68, REST, 9], [80, REST], [84, SNAP, 4], [92, SNAP], [104, REST]]);
        const yaw = t < 22 ? 0 : t < 58 ? g.yaw + (t > 34 && t < 44 ? 0.55 * smooth(34, 37, t) * (1 - smooth(41, 44, t)) : 0) : N(g.yaw, -2.5, smooth(58, 68, t));
        field(c, [0.4, 0, 0.1], 5.4, t - T0, T1 - T0, true, t); motes(c, [0.4, 0, 0.1], 5.2, 2.6, 70, 9, L * 0.05, ICE, 0.7 * smooth(T0, T0 + 6, t) * (1 - smooth(T1, T1 + 6, t)));
        foe(c, S, [3.7, 0, 0.1], Math.PI, t, { held, cage: false, hits: [90], down: 90, dir: [1, 0, 0], push: 1.2 }); foe(c, Z, [1.6, 0, -1.0], Math.PI, t, { held, cage: false, walk: [[0, 2.6, -1.0], [60, -0.4, -0.9]], turn: false, swing: [18] });
        foe(c, Z, [2.4, 0, -2.0], Math.PI, t, { held, cage: false, walk: [[0, 3.6, -2.0], [70, 0.4, -2]], turn: false });
        // three arrows on their way; one is turned round
        for (let i = 0; i < 3; i++) { const a = [3.2, 1.4, 0.1], b = [-2.4, 1.2, 0.2], k = (L - 4 - i * 3.6) * 0.075; if (k < 0) continue; const q = lerp(a, b, Math.min(k, 1.2)), turn = i === 1 ? smooth(38, 43, t) * Math.PI : 0; if (i === 1 && t >= T1) { const f = lerp(a, b, (T0 - 4 - 3.6) * 0.075), z = lerp(f, [3.6, 1.2, 0.1], k01((t - T1) / 5)); if (t < 90) shot(c, z, [1, 0, 0]); continue; } if (k < 1.15) shot(c, turn ? add(q, [0.4 * Math.sin(turn / 2), 0, 0]) : q, [-Math.cos(turn), 0, Math.sin(turn)], t > T0 && t < T1); }
        const n0 = 5, out = [18, 30, 42, 54, 66]; player(c, g.p, yaw, pose, 8, n0 + count(t, [], out), t); out.forEach((x, i) => spent(c, g.p, yaw, pose, 8, n0 - 1 - i, t - x));
        thud(c, [3.55, 1.2, 0.1], [-1, 0, 0], t - 90, 0.9);
      } else {
        const g = go(t, [[0, 0, 0], [9, 0, 0], [15, -0.75, -1.2], [200, -0.75, -1.2]]), pose = act(t, [[0, REST], [9, REST], [13, { ...HOLD, lean: 0.3, y: -0.14, legR: -0.6, legL: 0.5 }, 4], [24, HALT, 8], [50, HALT], [58, REST], [66, REST]]);
        const fist = [0.32, 1.62, 0.02], F = [0.98, 0, 0], sag = smooth(12, 24, t), held = t >= 10 && t < 62;
        const fp = t < 62 ? act(t, [[0, { raiseR: 1.3, raiseL: 1.35, lean: 0 }], [6, { raiseR: 2.6, raiseL: 1.0, lean: -0.15 }, 5], [10, { raiseR: 1.72, raiseL: 0.5, lean: 0.24, legR: -0.4, legL: 0.4 }, 3], [24, { raiseR: 2.15, raiseL: -0.1, lean: 0.05, legR: 0.35, legL: -0.4, y: 0.26 }, 9]]) : null;
        if (fp) { if (t > 24) { fp.legR += 0.3 * Math.sin(t * 0.42); fp.legL -= 0.3 * Math.sin(t * 0.42 + 0.4); fp.raiseL += 0.35 * Math.sin(t * 0.5); fp.roll = 0.05 * Math.sin(t * 0.21); } K.figure(c, Z, at(add(F, [0.06 * sag, 0, 0]), fp), Math.PI, fp); } else foe(c, Z, F, Math.PI, t, { down: 62, dir: [-1, 0, 0], push: 1.2, high: 0.3 });
        if (held && !c.solid()) { const h = hand(at(add(F, [0.06 * sag, 0, 0]), fp), Math.PI, fp), a = smooth(10, 13, t) * (1 - smooth(58, 62, t)); face(c, h, [1, 0, 0], 0.36, TEN[0], TEN[1], VIOLET, a); tick(c, h, [1, 0, 0], t - 10, VIOLET, 0.7); if (c.glow()) c.glowAt(h, 0.4, VIOLET, 0.35 * a); }
        if (t > 9 && t < 20) ghost(c, 'hero', [0, 0, 0], 0, REST, 0.4 * (1 - smooth(10, 20, t)), GOLD, 0.3);
        player(c, g.p, N(0, 0.62, smooth(9, 20, t)), pose, 4, 3, t); thud(c, [-0.1, 0.1, 0], [0, 1, 0], t - 70, 0.8, DIRT);
      }
    },
  });

  // ================================================================ 6 Rewrite the Moment
  scene({
    id: 'rewrite', name: 'Rewrite the Moment', kind: 'Level 3, that didn\'t happen', length: 116, night: true,
    camFor: o => o.v === 'tap' ? CAM(0.9, 1.2, 7.8, -1.14, 0.22) : o.v === 'run' ? CAM(0.2, 1.0, 7.2, -1.14, 0.27) : CAM(0.2, 1.0, 6.0, -1.16, 0.2),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap: everything'], ['me', 'Sneaking: only you'], ['road', 'Sprinting: only the road'], ['them', 'After a dodge: only them']], start: 0 }],
    about: 'Fifteen seconds back, for everyone and everything in reach. Or only you, with your health. Or only the road, so you run backwards through whoever was chasing. Or only them, sent back to where they came from with no idea why they were running.',
    beatsFor: o => ({ tap: [[14, 'It goes off'], [44, 'No'], [48, 'Brick by brick, the way it went'], [80, 'And this time you\'re ready for it']], me: [[12, 'Hit. And hit again'], [40, 'Only you'], [58, 'Your health, your place, and out go the flames']], road: [[0, 'Running, and they\'re gaining'], [34, 'Back down your own footprints'], [42, 'A second from each on the way through'], [66, 'Now you\'re behind them']], them: [[10, 'Not there'], [22, 'You wind one hand over the other'], [26, 'Back it goes, the way it came'], [62, 'It has no idea why it was running']] })[o.v],
    build: ['Everything runs backwards along its own path. Nothing fades out and nothing jumps.', 'A gold clock winds back on the ground while it lasts, one turn for each second undone.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        const A0 = 46, A1 = 76, u = t < A0 ? t : t < A1 ? N(A0, 4, smooth(A0, A1, t)) : 4 + (t - A1), back = t >= A0 && t < A1, T = 14, live = t < A1, boom = live ? u : 0, C0 = [2.2, 0, 0.35];
        const P = [-2.4, 0, 0.3], pose = act(t, [[0, REST], [18, { ...HURT, raiseR: 1.2, lean: -0.15 }, 4], [36, REST, 10], [45, TURN, 7], [74, TURN], [80, HALT, 4], [92, HALT], [104, REST, 8]]);
        if (t > 45 && t < 76) pose.raiseR += 0.12 * Math.sin(-t * 0.9), pose.spreadR += 0.12 * Math.cos(-t * 0.9);
        // the wall and the friend, on the scene's own clock u
        const e = boom - T, hole = (i, j, k) => Math.hypot(i + 0.5 - 1.5, j + 0.5 - 1.0) < 1.5;
        wall(c, 0.9, -1.5, 3, 3, 1, (i, j, k) => e > 0 && hole(i, j, k)); block(c, [0.4, 0.5, -1.0], mul(STONE, 0.8), [0.5, 0.5, 0.5]); block(c, [4.4, 0.5, -1.0], mul(STONE, 0.85), [0.5, 0.5, 0.5]);
        if (e > 0 && c.solid()) for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) if (hole(i, j)) for (let q = 0; q < 4; q++) { const s = i * 31 + j * 7 + q, d = norm([(i - 1) * 0.7 + hash(s, 1) - 0.5, 0.5 + hash(s, 2), -0.9 - hash(s, 3)]), sp = 0.14 + 0.1 * hash(s, 4), p0 = [1.4 + i + (q % 2 - 0.5) * 0.45, j + 0.3 + (q > 1 ? 0.45 : 0), -1.0], h = Math.min(e, 26), y = p0[1] + d[1] * sp * h - 0.011 * h * h; const p = [p0[0] + d[0] * sp * h, Math.max(0.12, y), p0[2] + d[2] * sp * h]; c.box(p, 0.2, 0.2, 0.2, s + h * 0.11, h * 0.13, 0, mul(BRICK, 0.85 + 0.3 * hash(s, 5)), 1); }
        if (e < 0 || !live) { if (live || t < 200) { const held = !live && t > 80; creeper(held ? c : c, C0, Math.PI, 0, live ? smooth(2, T, u) : 0.35 * (1 - smooth(80, 86, t)), held ? 1 : 0); if (held) cage(c, C0, t - 80, 200); if (!live) tick(c, [C0[0] - 0.2, 1, C0[2]], [-1, 0, 0], t - 80, GOLD, 0.9); } }
        if (live && e >= 0 && e < 16) { const k = easeOut(e / 9); if (c.glow()) c.glowAt([2.2, 0.9, 0.35], 2.4 * k + 0.4, FIRE, 0.95 * (1 - e / 16)); if (!c.solid()) { c.ring([2.2, 0.8, 0.35], UP, 0.4 + 2.4 * k, 0.2, 0, TAU, c.soft() ? rgb(0x3a2a22) : FIRE, 0.7 * (1 - e / 16)); if (c.soft()) for (let i = 0; i < 7; i++) c.disc(add([2.2, 0.9 + 0.08 * e, 0.35], [Math.cos(i * 2.4) * (0.4 + k), 0.5 * hash(i, 2), Math.sin(i * 2.4) * (0.4 + k)]), norm([-0.4, 0.3, 1]), 0.45 + 0.5 * k, rgb(0x4a4038), 0.55 * (1 - e / 16), 0); } }
        const aP = [0.1, 0, 1.0]; if (live && e > 0) { const k = easeOut(e / 14), f = add(aP, [-1.1 * k, 0.9 * 4 * k * (1 - k) * 0.5 + 0.12 * k, 0.75 * k]); K.figure(c, A, f, 0.2, { ...HURT, tumble: -1.45 * k, hurt: Math.max(0, 0.9 - e / 30) }); } else K.figure(c, A, aP, -0.3, { ...EASY, raiseR: 0.4 });
        if (!c.solid()) { const a = smooth(A0 - 6, A0, t) * (1 - smooth(A1, A1 + 8, t)), q = t < A1 ? -smooth(A0, A1, t) * 2.5 : -2.5; face(c, [0.4, 0.05, 0.3], UP, 3.6 * easeOut((t - A0 + 8) / 10), TEN[0] + q / 12, TEN[1] + q, GOLD, 0.9 * a); }
        player(c, P, 0, pose, 8, 5 - 3 * step(t, 46, 6), t);
      } else if (v === 'me') {
        const A0 = 42, A1 = 60, hits = [12, 24], pathAt = x => go(x, [[0, -0.6, 0], [12, -0.6, 0], [18, -1.4, 0.2], [24, -1.4, 0.2], [30, -2.4, 0.4], [60, -2.4, 0.4]]);
        const poseAt = x => { let p = { ...REST }; for (const h of hits) { const e = x - h; if (e >= 0 && e < 14) p = mix(p, HURT, (1 - e / 14) ** 1.2); } if (x > 30) p = mix(p, { ...HOLD, lean: 0.3, y: -0.14 }, smooth(30, 38, x)); return p; };
        const u = t < A0 ? t : N(A0, 3, smooth(A0, A1, t)), g = pathAt(u), pose = t < A1 ? poseAt(u) : act(t, [[A1, REST], [66, { ...PALM, raiseR: 0.6, lean: -0.05 }, 5], [69, PALM, 2.5], [84, REST, 11]]), back = t >= A0 && t < A1;
        const e2 = go(t, [[0, 0.7, 0], [12, 0.45, 0], [16, 0.45, 0], [24, -0.4, 0.1], [40, -0.4, 0.1], [66, 0.35, 0], [200, 0.35, 0]]);
        foe(c, Z, e2.p, Math.PI, t, { swing: [12, 24], hits: [69], down: 69, dir: [1, 0, 0.1], push: 2.4 }); thud(c, [0.18, 1.2, 0], [-1, 0, 0], t - 69, 1, STEEL);
        const burn = (t < A0 ? smooth(24, 28, t) : smooth(24, 28, u)); if (burn > 0.02 && !c.solid()) for (let i = 0; i < 9; i++) { const q = bodyPoint(g.p, 0, [0.25 * Math.cos(i * 2.4), 0.3 + ((i * 0.37 + t * 0.05) % 1) * 1.5, 0.3 * Math.sin(i * 2.4)]); if (c.glow()) c.glowAt(q, 0.2, FIRE, 0.55 * burn); else c.line(q, add(q, [0, 0.2, 0]), 0.09, FIRE, 0.7 * burn, 0); }
        if (back) { for (const [i, s] of [[1, 5], [2, 10]]) { const w = Math.min(42, u + s), q = pathAt(w); ghost(c, 'hero', q.p, 0, poseAt(w), 0.2 / i, GOLD, 0.4); } }
        if (!c.solid()) { const a = smooth(A0 - 5, A0, t) * (1 - smooth(A1, A1 + 8, t)), q = -smooth(A0, A1, t) * 2; face(c, [g.p[0], 0.05, g.p[2]], UP, 0.95, TEN[0] + q / 12, TEN[1] + q, GOLD, a); }
        player(c, g.p, 0, pose, 4, 2, t);
      } else if (v === 'road') {
        const A0 = 34, A1 = 62, K0 = [[0, -3.6, -0.3], [34, 2.9, 0.35], [40, 2.9, 0.35]], u = t < A0 ? t : N(34, 0, smooth(A0, A1, t)), g = go(u, K0);
        let pose = t < A0 ? blend(g, { ...EASY, lean: 0.24 }, 1.2) : mix(stride(g.s * 2.7, 1.1), { raiseL: 1.2, raiseR: 1.2, spreadR: 1.15, spreadL: 1.15, lean: -0.12 }, 0.6); if (t > A1) pose = act(t, [[A1, pose], [70, REST, 8], [84, REST], [88, SNAP, 4], [98, SNAP], [110, REST]]);
        const F = [[Z, 0.15, -0.75, 45.5], [S, -1.35, 0.75, 51], [Z, -2.4, -1.0, 55]];
        F.forEach(([k, x, z, h], i) => { foe(c, k, [x, 0, z], 0, t, { held: [[h, 90 + i]], walk: [[0, x - 3.0, z], [h, x, z], [h + 60, x + 2, z]], turn: false, hits: [90], down: null }); took(c, [x + 0.1, 1.2, z * 0.7], slot(g.p, 0, pose, 8, 2 + i).at, t - h, i); });
        if (t < A1 + 6 && !c.solid()) for (let i = 0; i < 12; i++) { const q = go(2.8 * i, K0), lit = u >= 2.8 * i; if (!lit) continue; const s = add(q.p, [0, 0.035, 0.12 * (i % 2 ? 1 : -1)]); c.line(add(s, [-0.14, 0, 0]), add(s, [0.14, 0, 0]), 0.1, c.soft() ? BRONZE : GOLD, 0.7 * (1 - smooth(A1, A1 + 6, t)), 0.7 * (1 - smooth(A1, A1 + 6, t))); }
        player(c, g.p, 0, pose, 8, 2 + count(t, [57, 62, 66]), t);
      } else {
        const g = go(t, [[0, 0.2, 0], [9, 0.2, 0], [15, -0.5, -1.2], [200, -0.5, -1.2]]), pose = act(t, [[0, REST], [9, REST], [13, { ...HOLD, lean: 0.28, y: -0.12, legR: -0.6, legL: 0.5 }, 4], [22, TURN, 8], [52, TURN], [62, REST]]); if (t > 22 && t < 54) { pose.raiseR += 0.14 * Math.sin(-t * 0.9); pose.spreadR += 0.14 * Math.cos(-t * 0.9); }
        const L = t < 26 ? t : t < 52 ? N(26, -14, smooth(26, 52, t)) : -14; let look = 0; if (t > 52) look = 0.7 * Math.sin((t - 52) * 0.13) * smooth(52, 58, t);
        foe(c, Z, [1.15, 0, 0], Math.PI + look, t, { clock: () => L + 14, walk: [[0, 4.6, 0.3], [22, 1.1, 0], [80, 1.1, 0]], turn: false, swing: [24], pose: () => (t > 52 ? { raiseR: 0.2, raiseL: N(1.2, 2.6, smooth(60, 70, t)), spreadL: -0.35 * smooth(60, 70, t), lean: 0, headPitch: -0.1 } : { raiseR: 1.35, raiseL: 1.4 }) });
        if (!c.solid()) { const q = go(L + 14, [[0, 4.6, 0.3], [22, 1.1, 0], [80, 1.1, 0]]).p, a = smooth(22, 27, t) * (1 - smooth(52, 60, t)), z = -smooth(26, 52, t) * 2; face(c, [q[0], 0.05, q[2]], UP, 0.9, TEN[0] + z / 12, TEN[1] + z, GOLD, a); }
        if (t > 9 && t < 20) ghost(c, 'hero', [0.2, 0, 0], 0, REST, 0.4 * (1 - smooth(10, 20, t)), GOLD, 0.3);
        player(c, g.p, N(0, 0.5, smooth(9, 18, t)), pose, 4, 3, t);
      }
    },
  });

  // ================================================================ 7 Trade Places
  /** Two places changing over: each pinches shut and opens as the other. */
  const swap = (c, a, b, e) => { fold(c, a, b, e); fold(c, add(b, [0, 0.12, 0]), add(a, [0, 0.12, 0]), e); };
  scene({
    id: 'trade', name: 'Trade Places', kind: 'Level 6, you there and them here', length: 92, night: true,
    camFor: o => o.v === 'two' ? CAM(0.7, 1.0, 6.4, -1.14, 0.24) : o.v === 'swing' ? CAM(-0.1, 1.0, 4.8, -1.2, 0.18) : CAM(0.3, 1.1, 6.4, -1.14, 0.22),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap at a foe'], ['two', 'Two of them'], ['arrow', 'Sneaking: an arrow'], ['swing', 'After a dodge']], start: 3 }],
    about: 'You are there, and they are here. It works on whoever you look at, on two foes at once, and on things: a barrel, lit TNT, or the arrow that was about to hit you. Right after a dodge, they end up in front of their own swing.',
    beatsFor: o => ({ tap: [[14, 'On the ledge, and it isn\'t'], [16, 'It arrives without its second']], two: [[8, 'One...'], [22, '...and the other'], [30, 'They trade. The arrow was for you']], arrow: [[12, 'It\'s on its way'], [20, 'You are where the arrow was'], [26, 'And it goes on, from where you were']], swing: [[12, 'It swings'], [14, 'You\'re standing where it stood'], [16, 'It\'s standing in front of its own swing']] })[o.v],
    build: ['Two folds at once, crossing. Each comes out standing the way the other stood.', 'Its swing stays behind: the arm of the blow is drawn where it was thrown, in violet, and comes down on its owner.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'tap') {
        for (let i = 0; i < 3; i++) for (let j = 0; j < 2; j++) block(c, [1.6 + i, j + 0.5, -0.4], mul(STONE, 0.86 + 0.16 * hash(i, j)), [0.5, 0.5, 0.6]);
        const a = [-2.0, 0, 0.3], b = [1.8, 2, -0.3], T = 14, pose = act(t, [[0, REST], [11, HALT, 6], [20, HALT], [32, REST, 9]]);
        foe(c, S, t < T ? b : a, t < T ? Math.PI : 0, t, { held: [[T + 1, T + 21]], pose: () => ({ raiseR: 0.6, raiseL: 1.2, lean: 0.12 }) });
        player(c, t < T ? a : b, t < T ? 0 : Math.PI, pose, 4, 1 + step(t, 26, 3), t); swap(c, a, b, t - T); took(c, chest(a, 1.2), slot(b, Math.PI, pose, 4, 1).at, t - T - 2, 6);
      } else if (v === 'two') {
        const P = [-2.6, 0, 0.7], F1 = [0.4, 0, -0.9], F2 = [3.0, 0, 1.0], T = 30, k = smooth(12, 22, t), pose = act(t, [[0, REST], [8, HALT, 6], [28, HALT], [31, { ...HALT, raiseR: 1.5, spreadR: -0.5 }, 3], [44, REST, 9]]), y = N(yawTo(P, F1), yawTo(P, F2), k);
        const one = t < T ? F1 : F2, two = t < T ? F2 : F1; foe(c, Z, one, yawTo(one, P), t, { held: [[T + 1, T + 21]], hits: [] }); foe(c, S, two, yawTo(two, P), t, { held: [[T + 1, T + 21]], hits: [44] });
        for (const [f, x] of [[F1, 8], [F2, 22]]) if (!c.solid()) face(c, [f[0], 0.05, f[2]], UP, 0.85, TEN[0], TEN[1] + 0.02 * (t - x), GOLD, smooth(x, x + 4, t) * (1 - smooth(T, T + 5, t)));
        swap(c, F1, F2, t - T); const q = lerp([5.6, 1.3, -2.8], F1, k01((t - 26) / 18)); if (t > 26 && t < 44) shot(c, add(q, [0, 0.0, 0]), norm(sub(F1, [5.6, 0.2, -2.8]))); if (t >= 44) thud(c, [0.6, 1.2, -1.0], [0.8, 0, -0.4], t - 44, 0.8);
        player(c, P, y, pose, 4, 2, t);
      } else if (v === 'arrow') {
        const a = [-2.2, 0, 0.2], from = [4.2, 1.35, 0.1], T = 20, s = x => add(from, [-(x - 6) * 0.24, -0.002 * (x - 6), 0]), at0 = s(T), b = [at0[0], 0, at0[2]], pose = act(t, [[0, REST], [10, { ...HOLD, y: -0.14 }, 8], [19, { ...HALT, y: -0.1 }, 5], [22, HALT, 3], [32, REST, 9], [40, { ...TAKE }, 6], [46, TAKE], [58, REST, 9]]);
        foe(c, S, [4.4, 0, 0.1], Math.PI, t, { held: [[40, 60]] }); block(c, [-5.0, 0.5, 0.2], WOOD); block(c, [-5.0, 1.5, 0.2], mul(WOOD, 1.1));
        const w = t < T ? s(t) : [Math.max(-4.45, a[0] - (t - T) * 0.24), 1.3, 0.2]; if (t > 6) shot(c, w, [-1, 0, 0]);
        const g = go(t, [[0, b[0], b[2]], [28, b[0], b[2]], [38, 3.52, 0.1], [200, 3.52, 0.1]]); let p2 = t > 28 && t < 38 ? blend(g, EASY, 1) : pose; player(c, t < T ? a : g.p, 0, p2, 4, 2 + step(t, 51, 3), t); swap(c, a, b, t - T); took(c, [4.2, 1.2, 0.1], slot(g.p, 0, p2, 4, 2).at, t - 40, 3); if (t > 29) thud(c, [-4.5, 1.3, 0.2], [1, 0, 0], t - 29.5, 0.5, WOOD);
      } else {
        const a = [-0.45, 0, 0], b = [0.55, 0, 0], T = 14, pose = act(t, [[0, REST], [13, { ...REST, lean: -0.14 }, 5], [15, { ...EASY, lean: 0.05 }, 2], [26, REST, 9]]);
        // the swing: it was thrown from b at a, and that is where it still comes down
        if (t < T) foe(c, Z, b, Math.PI, t, { swing: [16.5] }); else { foe(c, Z, a, Math.PI, t, { hits: [16.5], down: 16.5, dir: [-1, 0, -0.1], push: 1.5, held: [], cage: false }); if (t < 24) ghost(c, Z, b, Math.PI, act(t, [[14, { raiseR: 2.4, raiseL: 1.2, lean: -0.1 }], [16.5, { raiseR: 1.3, raiseL: 1, lean: 0.34, legR: -0.35, legL: 0.35 }, 2.5]]), 0.55 * (1 - smooth(17, 24, t)), VIOLET, 0.55); }
        thud(c, [-0.25, 1.35, 0], [1, 0, 0.1], t - 16.5, 1.2, STEEL); player(c, t < T ? a : add(b, [0.75 * smooth(14, 22, t), 0, 0]), t < T ? 0 : Math.PI, pose, 4, 2, t); swap(c, a, b, t - T);
      }
    },
  });

  // ================================================================ 8 The Other You
  scene({
    id: 'other', name: 'The Other You', kind: 'Level 10, you, a second ago', length: 116, night: true,
    camFor: o => o.v === 'catch' ? CAM(-0.2, 2.0, 7.6, -1.16, 0.12) : CAM(0.2, 1.0, 6.4, -1.14, 0.24),
    options: [{ key: 'v', label: 'Press', values: [['tap', 'Tap'], ['run', 'Sprinting'], ['catch', 'In the air']], start: 0 }],
    about: 'You, from a second ago. Tap and you step out of yourself, and there are two of you to fight. Press it at a sprint and it keeps running while you don\'t. Press it as you fall and it is already down there.',
    beatsFor: o => ({ tap: [[10, 'You step out of yourself'], [30, 'It takes the left'], [34, 'A second each'], [56, 'And land together']], run: [[22, 'It keeps running. You don\'t'], [30, 'They go after the one that\'s running'], [70, 'And you\'re behind them']], catch: [[0, 'Falling'], [14, 'It\'s already down there'], [26, 'It has you']] })[o.v],
    build: ['Its own skin and gear, a little gold at the edges, and everything it does is something you did.', 'One gold seam between the two of you when it steps out, and again when it folds home.'],
    draw(c, t) {
      const v = this.opt.v, gild = { solid: () => c.solid(), camera: () => c.camera(), boxM: (o, h, M, cc) => c.boxM(o, h, M, mixc(cc, GOLD, 0.2), 1) }, twin = (p, yaw, pose, a = 1) => { if (a < 1) ghost(c, 'hero', p, yaw, pose, a, GOLD, 0.3); else K.figure(gild, 'hero', at(p, pose), yaw + (pose.yaw || 0), pose); if (!c.solid()) face(c, [p[0], p[1] + 0.05, p[2]], UP, 0.55, TEN[0], TEN[1] + t * 0.004, GOLD, 0.45 * a); };
      if (v === 'tap') {
        const G = s => go(t, [[0, -2.4, 0], [10, -2.4, 0], [16, -2.2, 0.75 * s], [22, -2.2, 0.75 * s], [33, 0.35, 1.0 * s], [200, 0.35, 1.0 * s]]), fight = act(t, [[33, TAKE, 5], [42, TAKE], [50, { ...PALM, raiseR: 0.6, lean: -0.05 }, 6], [54, PALM, 3], [70, REST, 12]]), P = s => { const g = G(s); return [g, t < 33 ? mix(blend(g, REST, 1), TAKE, smooth(29, 33, t)) : fight]; };
        const [g1, p1] = P(1), [g2, p2] = P(-1); player(c, g1.p, 0, p1, 8, 3 + count(t, [46]), t);
        if (t >= 10) { twin(g2.p, 0, p2, t < 14 ? 0.5 : 1); if (t < 24) seam(c, chest(g1.p, 1), chest(g2.p, 1), 0.03, GOLD, 1 - smooth(16, 24, t)); if (t < 20) tick(c, [-2.4, 1.1, 0], [1, 0, 0], t - 10, GOLD, 1); }
        for (const s of [1, -1]) { foe(c, s > 0 ? Z : S, [1.2, 0, s], Math.PI, t, { held: [[34, 56]], walk: [[0, 3.4, 1.1 * s], [34, 1.2, s], [90, 1.2, s]], turn: false, swing: [38], hits: [56], down: 56, dir: [1, 0, 0.25 * s], push: 2.2 }); took(c, [1.05, 1.2, s], slot(g1.p, 0, p1, 8, s > 0 ? 3 : 4).at, t - 34, s + 2); thud(c, [1.02, 1.2, s], [-1, 0, 0], t - 56, 1, STEEL); }
      } else if (v === 'run') {
        const path = [[0, -3.8, 0], [22, -0.9, 0], [70, 4.6, 0.4], [80, 4.9, 0.4]], g = go(Math.min(t, 22), path), tw = go(t, path), pose = t < 22 ? blend(g, { ...EASY, lean: 0.22 }, 1.2) : act(t, [[22, { ...REST, lean: -0.15 }], [28, { ...HOLD, y: -0.1 }, 6], [62, { ...HOLD, y: -0.1 }], [70, REST, 7], [76, SNAP, 4], [92, SNAP], [104, REST]]);
        const F = [[Z, 1.6, -1.6], [S, 2.2, 1.7], [Z, 0.6, -2.4]]; F.forEach(([k, x, z], i) => foe(c, k, [x, 0, z], yawTo([x, 0, z], tw.p), t, { walk: [[0, x, z], [30 + 4 * i, x + 0.01, z], [86, 3.7 - 0.6 * i, 0.4 + 0.6 * (i - 1)], [200, 3.7 - 0.6 * i, 0.4 + 0.6 * (i - 1)]], swing: [90 + 3 * i] }));
        if (t >= 22) { twin(tw.p, tw.yaw, t < 80 ? blend(tw, { ...EASY, lean: 0.22 }, 1.2) : REST, t < 88 ? 1 : 1 - smooth(88, 94, t) * 0.99); if (t < 30) seam(c, chest(g.p, 1), chest(tw.p, 1), 0.03, GOLD, 1 - smooth(22, 30, t)); fold(c, tw.p, g.p, t - 88); }
        player(c, g.p, 0, pose, 8, 4 - step(t, 22, 3), t);
      } else {
        const D = [0, 0, 0], T = 26, y = t < T ? 3.0 * (1 - (t / T) ** 2) + 1.0 : 1.0, down = smooth(36, 48, t), falling = act(t, [[0, { raiseR: 2.3, raiseL: 2.5, spreadR: 0.8, spreadL: 0.8, legR: 0.5, legL: -0.4 }], [26, { raiseR: 1.6, raiseL: 1.5, spreadR: 0.5, spreadL: 0.3, legR: -1.0, legL: -0.9, lean: -0.5 }, 12], [38, { raiseR: 1.4, raiseL: 1.2, legR: -1.0, legL: -0.8, lean: -0.4 }], [48, REST, 10]]);
        for (let j = 0; j < 5; j++) for (let i = 0; i < 2; i++) block(c, [-2.4 - i, j + 0.5, -0.8], mul(STONE, 0.86 + 0.18 * hash(i, j)), [0.5, 0.5, 0.9]);
        const me = t < T ? [0.12, y, 0] : [N(0.42, 0.95, down), N(0.86, 0, down), 0], catchy = act(t, [[14, { ...REST, headPitch: -0.6 }], [24, { raiseR: 1.45, raiseL: 1.45, spreadR: 0.15, spreadL: 0.15, lean: -0.08, headPitch: -0.3 }, 7], [27, { raiseR: 1.2, raiseL: 1.2, spreadR: 0.15, spreadL: 0.15, lean: 0.12, y: -0.12, legR: -0.3, legL: 0.3 }, 3], [34, { raiseR: 1.3, raiseL: 1.3, spreadR: 0.1, spreadL: 0.1, lean: -0.05 }, 6], [48, REST, 12]]);
        player(c, me, t < T ? Math.PI / 2 - 0.4 : N(Math.PI / 2 - 0.4, 0.2, down), falling, 4, 3 - step(t, 14, 3), t); if (t >= 14) { twin([-0.35, 0, 0], 0, catchy, t < 18 ? 0.5 : 1); tick(c, [-0.35, 1.1, 0], [1, 0, 0], t - 14, GOLD, 1); if (t < 24) seam(c, chest(me, 1), [-0.35, 1.1, 0], 0.03, GOLD, 0.8 * (1 - smooth(18, 24, t))); } if (t > T) tick(c, [0.3, 1.0, 0], UP, t - T, GOLD, 0.9);
      }
    },
  });

  // ================================================================ 9 the sword on each of the five
  scene({
    id: 'swordkeys', name: 'The sword and the five moves', kind: 'Each of them leaves a cut behind', length: 112, night: true,
    camFor: o => ({ fold: CAM(0.1, 1.05, 6.8, -1.14, 0.22), round: CAM(0.1, 0.9, 6.6, -1.12, 0.36), never: CAM(0.4, 1.05, 6.2, -1.14, 0.24), stand: CAM(0.4, 1.05, 6.4, -1.14, 0.24), same: CAM(0, 1.05, 5.8, -1.3, 0.24) })[o.v],
    options: [{ key: 'v', label: 'Move', values: [['fold', 'Fold Space'], ['round', 'Between Seconds'], ['never', 'Rewrite the Moment'], ['stand', 'Trade Places'], ['same', 'The Other You']], start: 0 }],
    about: 'With the sword in your hand the five keys do what they always do, and each leaves a cut as well: the whole length of a fold, a ring round where you stood, every cut that already landed, the spot you were standing on, or the same cut from the other side.',
    beatsFor: o => ({ fold: [[20, 'Folding Cut: the whole way you went'], [32, 'You don\'t look round'], [54, 'The click']], round: [[16, 'Round Cut: one turn as the world stops'], [40, 'Out you walk'], [66, 'Time goes on, and so do they'], [80, 'The click']], never: [[12, 'They land'], [32, 'That didn\'t happen. The cuts did'], [52, 'Hanging there again'], [82, 'Put it away a second time']], stand: [[20, 'Stand Here: a cut on your own spot'], [32, 'You trade. It arrives in it'], [58, 'The click']], same: [[14, 'You step out of yourself. So does the sword'], [34, 'Two cuts, from both sides'], [66, 'You put yours away, and so does it']] })[o.v],
    build: ['A fold\'s cut stands on edge along the gold seam, so you see the seam go first and the steel stay.', 'The ring is drawn by the blade as the body turns, starting and ending where the turn did.', 'Never Happened hangs the very cuts that landed, in the same places, after the foes are back on their feet.'],
    draw(c, t) {
      const v = this.opt.v, H8 = (p, y, pose, n, L) => dial(c, p, y, pose, n, L, t);
      if (v === 'fold') {
        const a = [-3.3, 0, 0.1], b = [3.1, 0, 0.1], T = 20, K1 = 54, keys = [...DRAW(-4), [17, FLAT_R, 6], [20, FLAT_R], [21.5, FLAT_L, 1.5], [36, { ...FLAT_L, yaw: -0.2, b: [0.6, -0.3, -0.7] }, 10], ...AWAY(K1)], C = lineCut([-2.7, 1.1, 0.1], [2.5, 1.1, 0.1], 0.5, 0.5);
        const F = [[Z, -1.3, 0.1], [S, 0.2, -0.05], [Z, 1.6, 0.2]]; F.forEach(([k, x, z], i) => { foe(c, k, [x, 0, z], Math.PI, t, { held: [[T + 1, T + 21]], hits: [T + 21, K1 + i], down: K1 + i, dir: [0.4 * (i - 1), 0, i % 2 ? -1 : 1], push: 1.4, swing: [24], turn: false }); slash(c, [x - 0.1, 1.15, z], [1, 0.1, 0.3], t - K1 - i, 1.2); });
        const s = swordsman(c, t < T ? a : b, 0, keys, t, [-1, K1]); H8(t < T ? a : b, 0, s.pose, 8, 4 + count(t, [36, 38, 40], [T])); F.forEach(([, x, z], i) => took(c, [x, 1.2, z], slot(b, 0, s.pose, 8, 4 + i).at, t - T - 6 - 2 * i, i));
        fold(c, a, b, t - T, { from: { yaw: 0, pose: FLAT_R } }); hang(c, C, t - T - 1, t - K1, { grow: 4 }); if (t >= K1) click(c, { at: mouthOf(b, 0, s.pose) }, t - K1);
      } else if (v === 'round') {
        const T = 16, T1 = 66, K1 = 80, spin = TAU * smooth(14, 23, t), g = go(t, [[0, 0, 0], [38, 0, 0], [58, -3.3, 1.2], [200, -3.3, 1.2]]), keys = [...DRAW(-4), [13, FLAT_R, 6], [23, FLAT_R], [27, FLAT_L, 3], [36, SAFE, 8], ...AWAY(K1)];
        field(c, [0, 0, 0], 5.2, t - T, T1 - T, true, t); motes(c, [0, 0, 0], 5, 2.4, 50, 5, 0, ICE, 0.6 * smooth(T, T + 6, t) * (1 - smooth(T1, T1 + 6, t)));
        const C = ringCut([0, 0, 0], 2.3), gs = [0.35, 1.75, 3.4, 4.6]; gs.forEach((q, i) => { const p = [Math.cos(q) * 2.2, 0, Math.sin(q) * 2.2], far = [Math.cos(q) * 3.3, Math.sin(q) * 3.3]; foe(c, i % 2 ? S : Z, p, q + Math.PI, t, { held: [[T, T1]], cage: false, walk: [[0, far[0], far[1]], [T + 12, p[0], p[2]], [200, p[0], p[2]]], turn: false, hits: [K1 + i * 0.7], down: K1 + i * 0.7, dir: [Math.cos(q), 0, Math.sin(q)], push: 1.3 }); slash(c, [p[0] * 0.97, 1.1, p[2] * 0.97], [-Math.sin(q), 0.05, Math.cos(q)], t - K1 - i * 0.7, 1.2); });
        const yaw = t < 38 ? -spin : t < 58 ? g.yaw : g.yaw, s = swordsman(c, g.p, yaw, keys, t, [-1, K1], { step: g }); H8(g.p, yaw, s.pose, 8, 6 + count(t, [], [T, 24, 36, 48])); hang(c, C, t - 14.5, t - K1, { grow: 8 }); if (t >= K1) click(c, { at: mouthOf(g.p, yaw, s.pose) }, t - K1);
      } else if (v === 'never') {
        const K0 = 12, A0 = 30, A1 = 50, K1 = 82, P = [-1.9, 0, 0.1], sw = [[-14, HIGH_R], [-11, LOW_L, 3]], cut0 = (x, z, ks, a, b) => pathOf([x, 0, z], 0, ks, a, b, 1.3), CS = [cut0(-0.6, -0.5, [[0, HIGH_R], [3, LOW_L, 3]], 0.1, 2.9), cut0(-0.5, 0.65, [[0, LOW_R], [3, HIGH_L, 3]], 0.1, 2.9)];
        const pose1 = [[0, REACH], [K0, REACH], [22, REST, 8], [29, TURN, 6], [50, TURN], [58, REST, 8], [62, REACH, 5], [66, SAFE, 6], ...AWAY(K1)], u = t < A0 ? t : t < A1 ? N(A0, 6, smooth(A0, A1, t)) : 6;
        CS.forEach((C, i) => { const m = middle(C), p = [m[0] - 0.05, 0, m[2]], live = t < A1; foe(c, i ? S : Z, p, Math.PI, live ? u : t, { hits: live ? [K0] : [K1 + i], down: live ? (u >= K0 ? K0 : null) : (t >= K1 + i ? K1 + i : null), dir: [1, 0, i ? 0.35 : -0.25], push: 1.9 }); const q = [p[0] - 0.12, 1.15, p[2]], d = i ? [0.1, 1, -0.7] : [0.2, -1, -0.6]; slash(c, q, d, t - K0, 1.2); slash(c, q, d, t - K1 - i, 1.4); if (t < 24) hang(c, C, 30, t - K0); else if (t > A0 + 8) hang(c, C, t - A0 - 8, t - K1 - i, { grow: 8 }); });
        const s = swordsman(c, P, 0, pose1, t, t < 40 ? [-5, K0] : [62, K1]); H8(P, 0, s.pose, 8, 5 + count(t, [K0 + 9, K0 + 11, K1 + 9, K1 + 11], [31, 40])); for (const x of [K0, K1]) if (t >= x) click(c, { at: mouthOf(P, 0, s.pose) }, t - x);
        if (!c.solid()) { const a = smooth(A0 - 5, A0, t) * (1 - smooth(A1, A1 + 8, t)), q = -smooth(A0, A1, t) * 2; face(c, [0.4, 0.05, 0.1], UP, 2.6, TEN[0] + q / 12, TEN[1] + q, GOLD, 0.8 * a); }
      } else if (v === 'stand') {
        const a = [-1.9, 0, 0.1], b = [2.5, 0, -0.2], T = 32, K1 = 58, keys = [...DRAW(-4), [17, OVER, 6], [19, OVER], [22, DOWN, 3], [30, { ...SAFE, raiseL: 1.5 }, 6], ...AWAY(K1)], C = pathOf([-2.95, 0, 0.1], 0, keys, 19.2, 21.8, 0.98);
        foe(c, Z, t < T ? b : a, t < T ? Math.PI : 0, t, { held: [[T + 1, T + 21]], hits: [K1], down: K1, dir: [-1, 0, 0.1], push: 1.7, walk: t < T ? [[0, 3.4, -0.2], [30, 2.5, -0.2], [40, 2.5, -0.2]] : null, turn: false });
        const p = t < T ? a : b, y = t < T ? 0 : Math.PI, s = swordsman(c, p, y, keys, t, [-1, K1]); H8(p, y, s.pose, 8, 4 + count(t, [44, K1 + 9], [20])); hang(c, C, t - 20, t - K1); swap(c, a, b, t - T); took(c, chest(a, 1.2), slot(b, y, s.pose, 8, 3).at, t - T - 3, 4); slash(c, [-1.85, 1.15, 0.1], [0.15, -1, 0.1], t - K1, 1.4); if (t >= K1) click(c, { at: mouthOf(p, y, s.pose) }, t - K1);
      } else {
        const K1 = 66, G = s => go(t, [[0, -2.1, 0], [14, -2.1, 0], [26, s > 0 ? -1.55 : 1.55, s > 0 ? 0.1 : -0.1], [38, s > 0 ? -1.55 : 1.55, s > 0 ? 0.1 : -0.1], [50, 2.3 * -s, 0.5 * s], [200, 2.3 * -s, 0.5 * s]]), keys = [...DRAW(-4), [30, HIGH_R, 5], [33, LOW_L, 3], [36, LOW_L], [39, HIGH_R2, 3], [48, SAFE, 7], ...AWAY(K1)];
        const m = G(1), w = t < 14 ? m : { ...G(-1), p: t < 26 ? add([-2.1, 0, 0], [3.65 * smooth(14, 26, t), 0, -1.5 * Math.sin(Math.PI * smooth(14, 26, t)) - 0.1 * smooth(14, 26, t)]) : G(-1).p };
        foe(c, Z, [0, 0, 0], N(Math.PI, 0.6, smooth(20, 40, t)), t, { hits: [33, 34, K1], down: K1, dir: [0.2, 0, -1], push: 1.5, held: [[34, 54]] });
        const s = swordsman(c, m.p, 0, keys, t, [-1, K1], { step: m, back: t > 38 }); H8(m.p, 0, s.pose, 8, 5 + count(t, [46, K1 + 9, K1 + 11], [14, 33, 38])); let z = null; if (t >= 14) { const yw = t < 24 ? 0.0 : N(0, Math.PI, smooth(23, 28, t)); z = swordsman({ solid: () => c.solid(), soft: () => c.soft(), glow: () => c.glow(), ribbon: (...x) => c.ribbon(...x), camera: () => c.camera(), boxM: (o, h, M, cc, al) => c.boxM(o, h, M, mixc(cc, GOLD, 0.16), al) }, w.p, yw, keys, t, [-1, K1], { step: w, back: t > 38 }); if (!c.solid()) face(c, [w.p[0], 0.05, w.p[2]], UP, 0.55, TEN[0], TEN[1], GOLD, 0.45); if (t < 24) seam(c, chest(m.p, 1), chest(w.p, 1), 0.03, GOLD, 1 - smooth(18, 24, t)); }
        for (const [p, y] of [[[-1.55, 0, 0.1], 0], [[1.55, 0, -0.1], Math.PI]]) hang(c, pathOf(p, y, keys, 30.1, 32.8, 1.2), t - 31, t - K1); slash(c, [0, 1.2, 0.1], [0.3, 1, 0.2], t - K1, 1.5); slash(c, [0, 1.1, 0.1], [0.4, -1, 0.2], t - K1 - 1, 1.5); if (t >= K1) { click(c, { at: mouthOf(m.p, 0, s.pose) }, t - K1); click(c, { at: mouthOf(w.p, Math.PI, z.pose) }, t - K1); }
      }
    },
  });

  // ================================================================ 10 the overcharge
  scene({
    id: 'thirteenth', name: 'The Thirteenth Hour', kind: 'The overcharge: nothing moves unless you\'ve stopped', length: 136, night: true,
    cam: CAM(0.2, 1.05, 7.0, -1.12, 0.3),
    about: 'Fill the dial, take one more, and an hour that doesn\'t exist lights in the middle. For eight seconds the world stands still for as long as you keep moving. Stand still, and it all comes at you. And afterwards you owe it.',
    beats: [[8, 'Both hands up. The thirteenth mark strikes'], [16, 'You move. Nothing else does'], [52, 'You stop, and everything you did to them lands'], [62, 'So you don\'t stop for long'], [94, 'It\'s over, and now it\'s you who stands there'], [112, 'A friend\'s hand on your shoulder is enough']],
    build: ['Their clocks run only on the ticks you were standing still, so it\'s one switch and no new kind of freeze.', 'The thirteenth mark is the only pale one, and it stands where a clock has nothing.'],
    draw(c, t) {
      const held = [[14, 52], [62, 94]], g = go(t, [[0, -3.0, 0.2], [14, -3.0, 0.2], [24, -1.0, -0.35], [27, -1.0, -0.35], [37, 0.55, 0.95], [40, 0.55, 0.95], [52, 2.6, -0.9], [62, 2.6, -0.9], [72, 1.9, 1.4], [84, -1.6, 1.5], [94, -2.7, 0.3], [200, -2.7, 0.3]]), UPS = { raiseR: 2.7, raiseL: 2.7, spreadR: 0.35, spreadL: 0.35, lean: -0.1, headPitch: -0.2 };
      let pose = t < 14 ? act(t, [[0, REST], [9, UPS, 7]]) : t < 94 ? blend(g, { ...EASY, lean: 0.12 }, 1.2) : { ...stride(1.2, 0.9) }; if (t > 52 && t < 62) pose = mix(pose, REST, 0.8); if (t >= 112) pose = act(t, [[112, { ...stride(1.2, 0.9) }], [124, REST, 11]]);
      let yaw = t < 14 || t >= 52 && t < 62 ? (t < 14 ? 0 : Math.PI) : g.yaw; if (t >= 94) yaw = go(93, [[0, -1.6, 1.5], [94, -2.7, 0.3]]).yaw; const F = [[Z, -0.15, -0.4, 25], [S, 1.4, 0.95, 38], [Z, 1.2, -1.9, 0], [S, 3.8, 0.6, 0]];
      for (const h of [25, 38]) pose = mix(pose, PALM, smooth(h - 2, h, t) * (1 - smooth(h + 2, h + 4, t)));
      const over = smooth(10, 16, t) * (1 - smooth(94, 100, t)); motes(c, [0, 0, 0], 5.4, 2.8, 80, 12, ownTime(t, held) * 0.05, t < 94 && isHeld(t, held) ? ICE : GOLD, 0.6 * over);
      if (!c.solid()) { const a = over * (isHeld(t, held) ? 0.75 : 0.95); face(c, [0, 0.045, 0], UP, 5.0 * easeOut((t - 9) / 9), TEN[0] + ownTime(t, held) / 400, TEN[1] + ownTime(t, held) / 60, isHeld(t, held) ? VIOLET : GOLD, a); }
      F.forEach(([k, x, z, h], i) => { foe(c, k, [x, 0, z], i < 2 ? Math.PI : yawTo([x, 0, z], [2.6, 0, -0.9]), t, { held, cage: false, swing: [12, 21], hits: h ? [52 + i] : [], down: h ? 52 + i : null, dir: [1, 0, i ? 0.5 : -0.3], push: 1.8, walk: h ? null : [[0, x + (i === 2 ? -1.8 : 0.4), z + (i === 2 ? 0.2 : 1.6)], [15, x + (i === 2 ? -1.0 : 0.2), z + (i === 2 ? 0.1 : 1.0)], [30, x + (i === 2 ? 0.5 : -0.5), z + (i === 2 ? 0.6 : -0.9)], [200, i === 2 ? -1.4 : 0, 0.3]] }); if (h) { const q = [x - 0.15, 1.2, z]; if (c.glow() && t >= h && t < 52) c.glowAt(q, 0.32, GOLD, 0.8); tick(c, q, [-1, 0, 0], t - h, VIOLET, 0.6); thud(c, q, [-1, 0, 0], t - 52 - i, 1.1, STEEL); } });
      const owe = t >= 94 && t < 112; K.figure(owe ? tinted(c, VIOLET, 0.35) : c, 'hero', at(g.p, pose), yaw, pose); dial(c, g.p, yaw, pose, 12, 12 * (1 - smooth(16, 94, t)), t); if (owe || t < 118 && t >= 94) cage(c, g.p, t - 94, 18, 0.9);
      if (!c.solid() && t < 96) { const m = slot(g.p, yaw, pose, 12, 0), k = smooth(8, 11, t) * (1 - smooth(92, 96, t)); bar(c, { at: m.mid, out: UP, f: m.f }, k, true, PALE); if (c.glow()) c.glowAt(m.mid, 0.6, GOLD, 0.6 * k); tick(c, m.mid, m.f, t - 9, GOLD, 1.4); }
      const f = go(t, [[0, -4.6, 2.6], [92, -4.6, 2.6], [110, -3.35, 0.85], [200, -3.35, 0.85]]); if (t > 84) { const fp = mix(blend(f, EASY, 1), { ...TAKE, raiseR: 1.5 }, smooth(107, 111, t) * (1 - smooth(118, 128, t))); K.figure(c, A, f.p, f.yaw, fp); tick(c, [-2.8, 1.5, 0.45], [0.5, 0.5, 1], t - 111, GOLD, 0.8); }
    },
  });

  // ================================================================ 11 the fighting style
  scene({
    id: 'style', name: 'A Second Early', kind: 'The fighting style: one exact movement, stopped dead', length: 104, night: true,
    camFor: o => o.v === 'blade' ? CAM(0.3, 1.15, 5.2, -1.16, 0.18) : CAM(0.2, 1.05, 4.5, -1.16, 0.16),
    options: [{ key: 'v', label: 'Show', values: [['three', 'Empty hands'], ['dodge', 'Dodge and counter'], ['blade', 'With the sword']], start: 0 }],
    about: 'No wind-up and no follow-through. Two fingers, and its second is yours. A walk round the side of it, and a palm put exactly where you want it. Then you snap your fingers, and it finds out.',
    beatsFor: o => ({ three: [[10, 'Two fingers on the breastbone'], [16, 'Round the side of it, unhurried'], [25, 'A palm'], [36, 'Snap']], dodge: [[11, 'Not there'], [14, 'The blow you slipped is still hanging in the air'], [32, 'Your next hit turns it round']], blade: [[10, 'Down'], [22, 'Up'], [34, 'Across'], [48, 'Straight down, both hands'], [80, 'And away']] })[o.v],
    build: ['One class on the shared fighting engine, with whole-body motion of its own from the hips up.', 'The strikes arrive in two or three ticks and then hold still for five. The stillness is the style.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'three') {
        const g = go(t, [[0, -1.7, 0], [7, -0.85, 0], [14, -0.85, 0], [19, -0.35, -1.0], [23, 0.02, -1.0], [200, 0.02, -1.0]]), pose0 = act(t, [[0, EASY], [10, TAKE, 3], [14, TAKE], [19, { ...EASY, raiseL: 0.4 }, 4], [22, { ...PALM, raiseR: 0.5, lean: -0.04 }, 3], [25, PALM, 2], [30, PALM], [34, { ...SNAP, raiseR: 1.7 }, 4], [36, SNAP, 1.5], [52, SNAP], [64, REST, 11]]), pose = t < 8 || t > 14 && t < 20 ? mix(pose0, stride(g.s * 2.7, 0.8), 0.5 * g.on) : pose0;
        const yaw = t < 14 ? 0 : t < 30 ? N(0, Math.PI / 2 - 0.05, smooth(15, 22, t)) : N(Math.PI / 2 - 0.05, 0.5, smooth(30, 36, t));
        foe(c, Z, [0, 0, 0], Math.PI, t, { held: [[10, 36]], swing: [15], hits: [36], down: 36, dir: [0.45, 0, 1], push: 1.7 }); took(c, [-0.16, 1.25, 0], slot(g.p, yaw, pose, 4, 1).at, t - 10, 2); if (c.glow() && t >= 25 && t < 36) c.glowAt([0, 1.2, -0.2], 0.3 + 0.02 * (t - 25), GOLD, 0.8); tick(c, [0, 1.2, -0.2], [0, 0, 1], t - 25, VIOLET, 0.6);
        const H = player(c, g.p, yaw, pose, 4, 1 + step(t, 21, 3), t); tick(c, H, [0, 0.3, 1], t - 36, GOLD, 0.45); thud(c, [0, 1.2, -0.18], [0, 0, -1], t - 36, 1.2, STEEL);
      } else if (v === 'dodge') {
        const a = [-0.92, 0, 0], d = [-1.3, 0, -1.3], g = go(t, [[0, -0.92, 0], [10, -0.92, 0], [14, -1.3, -1.3], [22, -1.3, -1.3], [28, -0.55, -0.85], [200, -0.55, -0.85]]), pose = act(t, [[0, REST], [10, REST], [12, { ...HOLD, lean: 0.35, y: -0.18, legR: -0.7, legL: 0.5 }, 2], [20, REST, 7], [28, { ...PALM, raiseR: 0.5, lean: -0.04 }, 5], [32, PALM, 2.5], [38, PALM], [54, REST, 12]]), y = N(0, 0.85, smooth(10, 16, t));
        foe(c, Z, [0, 0, 0], Math.PI, t, { swing: [12], hits: [35], down: 35, dir: [1, 0, 0.35], push: 2.4 }); if (t < 24) ghost(c, 'hero', a, 0, REST, t < 11 ? 0 : 0.42 * (1 - smooth(13, 24, t)), GOLD, 0.3);
        // the blow itself: it hangs where it would have landed, then goes home
        const q = [-0.78, 1.35, 0], k = seg(t, 32, 35), w = lerp(q, [-0.1, 1.25, 0], k), al = smooth(11, 13, t) * (1 - smooth(35, 37, t)); if (al > 0) { const dir = t < 32 ? Math.PI : Math.PI + Math.PI * k, x = [Math.cos(dir), 0, Math.sin(dir)]; if (c.soft()) { const M = K.along(x); c.boxM(w, [0.2, 0.12, 0.12], M, mixc(rgb(0x5a8a4a), VIOLET, 0.6), 0.75 * al); } if (!c.solid()) { for (let i = 0; i < 3; i++) c.ring(sub(w, mul(x, 0.28 + 0.16 * i)), x, 0.17 + 0.05 * i, 0.03, 0, TAU, c.soft() ? DUSK : VIOLET, (0.8 - 0.22 * i) * al); } }
        player(c, g.p, y, pose, 4, 2, t); thud(c, [-0.12, 1.25, 0], [-1, 0, 0], t - 35, 1.3, STEEL); tick(c, q, [1, 0, 0], t - 32, GOLD, 0.9);
      } else {
        const P = [-0.9, 0, 0.1], K1 = 80, keys = [...DRAW(-8), [9, HIGH_R, 4], [12, LOW_L, 3], [17, LOW_L], [20.5, LOW_R, 3.5], [24, HIGH_L, 3], [29, HIGH_L], [32.5, FLAT_R, 3.5], [36, FLAT_L, 3.2], [41, FLAT_L], [46, OVER, 5], [49, DOWN, 2.6], [55, DOWN], [62, SAFE, 7], ...AWAY(K1)], cuts = [[9.1, 11.9], [21.1, 23.9], [32.8, 35.9], [46.4, 48.9]];
        cuts.forEach(([a, b], i) => hang(c, pathOf(P, 0, keys, a, b, 1.2), t - a - 0.8, t - K1 - i * 0.6)); const s = swordsman(c, P, 0, keys, t, [-1, K1]); dial(c, P, 0, s.pose, 8, 7 + count(t, [K1 + 9, K1 + 10], [10, 22, 34, 47]), t);
        const x1 = 1.05, z1 = 0.1; foe(c, Z, [x1, 0, z1], Math.PI, t, { walk: [[0, 5.2, 0.1], [K1 - 6, x1, z1], [200, x1, z1]], turn: false, hits: [K1], down: K1 + 2, dir: [1, 0, -0.1], push: 2.6 }); [[0.2, -1, -0.6], [0.1, 1, -0.7], [0.1, 0, 1], [0, -1, 0]].forEach((d, i) => slash(c, [x1 - 0.12, 1.2, z1], d, t - K1 - i * 0.6, 1.3)); if (t >= K1) click(c, { at: mouthOf(P, 0, s.pose) }, t - K1);
      }
    },
  });

  // ================================================================ 12 getting around
  scene({
    id: 'rain', name: 'Walk Up the Rain', kind: 'Getting around, once the world has stopped', length: 116, night: true,
    camFor: o => o.v === 'rain' ? CAM(0, 2.0, 8.4, -1.2, 0.1) : CAM(0.4, 2.3, 9.0, -1.2, 0.12),
    options: [{ key: 'v', label: 'Show', values: [['rain', 'Walk Up the Rain'], ['lift', 'Catch a Lift']], start: 0 }],
    about: 'When time has stopped, whatever hangs in the air will hold you. In a storm that\'s the rain: look up, walk, and climb it. And take hold of a shot that\'s hanging there, let time go, and you go with it.',
    beatsFor: o => ({ rain: [[0, 'It\'s pouring'], [12, 'It isn\'t'], [20, 'Up you go'], [84, 'Off at the top. Then let it rain']], lift: [[12, 'A rocket, a second after somebody lit it'], [36, 'Hold tight'], [46, 'Let time go'], [84, 'And get off when you like']] })[o.v],
    build: ['Each step rings outward from the drops under your foot. Nothing is placed: it\'s a pad only your feet can feel.', 'The rain keeps every drop where it was, so you climb the same storm you were standing in.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'rain') {
        const T0 = 12, T1 = 98, fall = ownTime(t, [[T0, T1]]), top = 3; for (let j = 0; j < top; j++) for (let i = 0; i < 2; i++) for (let k = 0; k < 2; k++) block(c, [3.4 + i, j + 0.5, -0.5 + k], mul(BRICK, 0.85 + 0.25 * hash(i * 3 + k, j)), [0.5, 0.5, 0.5]);
        drops(c, [0.6, 0, 0], 4.6, 5.6, 420, fall * 0.55, 1); const n = 12, x0 = -2.9, g = go(t, [[0, x0, 0], [20, x0, 0], [80, 2.7, 0], [88, 3.7, 0], [200, 3.7, 0]]), k = seg(t, 20, 80), y = t < 20 ? 0 : t > 80 ? 3 : 3 * k; const sy = t > 20 && t < 80 ? (Math.floor(k * n) + smooth(0.35, 1, k * n % 1)) / n * 3 : y;
        const pose = t < 20 ? act(t, [[0, { ...EASY, headPitch: -0.2 }], [11, { ...HOLD, y: -0.08 }, 6], [13.5, { ...HALT, raiseR: 2.2 }, 2], [20, EASY, 6]]) : t < 88 ? blend(g, { ...EASY, spreadR: 0.3, spreadL: 0.3 }, 1.15) : act(t, [[88, EASY], [94, SNAP, 5], [104, SNAP], [114, REST]]), p = [g.p[0], sy, 0];
        for (let i = 0; i <= n; i++) { const e = t - 20 - i * 5, q = [x0 + 5.6 * i / n + 0.15, 3 * i / n + 0.02, 0]; if (e < 0 || e > 30 || c.solid()) continue; const a = 1 - e / 30, r = 0.2 + 0.5 * easeOut(e / 14); c.ring(q, UP, r, 0.05, 0, TAU, c.soft() ? DUSK : VIOLET, 0.9 * a); c.ring(q, UP, r * 0.6, 0.03, 0, TAU, c.soft() ? DUSK : ICE, 0.7 * a); if (c.soft()) c.disc(q, UP, r, DUSK, 0.3 * a, 0); }
        if (t > T0 && t < T0 + 12) tick(c, [x0 + 0.4, 1.9, 0.3], [0, 0.4, 1], t - T0, VIOLET, 1); const L = 4 - (t > T0 ? Math.min(4, (t - T0) / 20) : 0); player(c, p, 0, pose, 8, L, t);
        if (t > T1 - 2 && t < T1 + 14) tick(c, [3.9, 4.6, 0.3], [0, 0.4, 1], t - T1 + 3, GOLD, 0.7);
      } else {
        const T0 = 4, T1 = 46, u = t < T1 ? 0 : t - T1, d = norm([1, 0.62, 0]), r0 = [-2.4, 1.9, 0], s = Math.min(u, 38) * 0.13, r = add(r0, mul(d, s)), off = t > 84;
        block(c, [-4.2, 0.5, 0], STONE); field(c, [-2.4, 0, 0], 3.2, t - T0, T1 - T0, true, t); motes(c, [-2.4, 0, 0], 3, 2.6, 40, 2, 0, ICE, 0.6 * smooth(T0, T0 + 5, t) * (1 - smooth(T1, T1 + 5, t)));
        // the rocket and its tail of sparks
        const rr = off ? add(r0, mul(d, 38 * 0.13 + (t - 84) * 0.2)) : r; if (t < 100) { if (c.solid()) { c.boxM(rr, [0.26, 0.09, 0.09], K.along(d), rgb(0xb8402c), 1); c.boxM(add(rr, mul(d, 0.3)), [0.07, 0.06, 0.06], K.along(d), rgb(0xe8e2d0), 1); c.boxM(sub(rr, mul(d, 0.5)), [0.3, 0.015, 0.015], K.along(d), WOOD, 1); } if (c.glow()) for (let i = 0; i < 16; i++) { const z = 0.3 + i * 0.13; c.glowAt(add(sub(rr, mul(d, z)), [0, 0.1 * (hash(i, 3) - 0.5) * i * 0.3, 0.1 * (hash(i, 4) - 0.5) * i * 0.3]), 0.2 - i * 0.008, i < 5 ? PALE : FIRE, 0.8 * (1 - i / 16)); } }
        for (let i = 0; i < 9; i++) { const e = t - 100, q = add(rr, [0, 0, 0]); if (e > 0 && e < 16 && c.glow()) for (let j = 0; j < 5; j++) c.glowAt(add(q, mul(norm([hash(i, j) - 0.5, hash(i, j + 9) - 0.4, hash(i, j + 17) - 0.5]), 0.12 * e)), 0.22, j % 2 ? GOLD : FIRE, 0.8 * (1 - e / 16)); }
        const g = go(t, [[0, -4.4, 0.5], [8, -4.4, 0.5], [24, -2.45, 0.3], [40, -2.45, 0.3]]), HANG = { raiseR: 3.0, raiseL: 2.9, spreadR: 0.1, spreadL: 0.1, lean: -0.1, legR: 0.35, legL: 0.1 }; let p, pose;
        if (t < T1) { p = [g.p[0], 0.42 * smooth(28, 36, t), g.p[2]]; pose = mix(blend(g, EASY, 1), HANG, smooth(26, 36, t)); } else if (!off) { p = add(r, [-0.05, -2.02 + 0.55 * 0.0, 0.3]); p[1] = r[1] - 1.98; pose = mix(HANG, { ...HANG, lean: 0.35, legR: 0.8 + 0.12 * Math.sin(t * 0.5), legL: 0.6 + 0.12 * Math.cos(t * 0.45) }, smooth(T1, T1 + 6, t)); } else { const e = t - 84, r9 = add(r0, mul(d, 38 * 0.13)); p = [r9[0] + 0.07 * Math.min(e, 14), 0, 0.3]; const y0 = r9[1] - 1.98; p[1] = Math.max(1, y0 + 0.1 * e - 0.014 * e * e); pose = p[1] > 1.01 ? { raiseR: 0.9, raiseL: 0.9, spreadR: 0.8, spreadL: 0.8, legR: -0.3, legL: 0.3 } : REST; }
        for (let i = 0; i < 3; i++) for (let k = 0; k < 2; k++) block(c, [2.2 + i, 0.5, -0.4 + k], mul(STONE, 0.9 + 0.15 * hash(i, k)), [0.5, 0.5, 0.5]); player(c, p, 0, pose, 8, 3 - 2 * smooth(T0, T1, t), t); tick(c, r0, [1, 0.6, 0], t - T1, GOLD, 1);
      }
    },
  });

  // ================================================================ 13 evolutions
  scene({
    id: 'evolve', name: 'Move evolutions', kind: 'Five times, you pick one of two', length: 104, night: true,
    camFor: o => ({ snap: CAM(0.2, 1.0, 6.4, -1.14, 0.26), held: CAM(0.3, 1.0, 6.2, -1.14, 0.3), except: CAM(0.4, 1.0, 6.0, -1.14, 0.22), chairs: CAM(0, 0.9, 6.6, -1.14, 0.42), place: CAM(0.6, 1.0, 6.4, -1.14, 0.22), later: CAM(0.2, 1.0, 5.8, -1.14, 0.22) })[o.v],
    options: [{ key: 'v', label: 'Evolution', values: [['snap', 'Snap Shut'], ['held', 'Rush Hour'], ['except', 'Except You'], ['chairs', 'Musical Chairs'], ['place', 'Take My Place'], ['later', 'Later You']], start: 3 }],
    about: 'Each core move splits into one of two versions, for good until a respec. Here are six of the ten.',
    beatsFor: o => ({ snap: [[16, 'You leave, and the hole drags them in'], [30, 'The nearest loses a second']], held: [[14, 'Slowed time, and your friend keeps pace'], [40, 'Both of you, at a run, through all of it']], except: [[12, 'Two of them, hurt'], [34, 'Back it all goes. Look at one as you press'], [58, 'The other is good as new. That one keeps every wound']], chairs: [[18, 'Everyone moves round by one'], [48, 'And again']], place: [[14, 'It winds up on your friend'], [20, 'Your friend is where you were. You\'re there, a second ahead of it'], [42, 'And it finds out']], later: [[12, 'It steps out from five seconds on'], [24, 'It was never going to be standing there'], [40, 'It knows where the next one\'s coming from']] })[o.v],
    build: ['An evolution changes the move\'s own drawing. None of them adds a second effect on top.', 'Picked once each at Levels 10, 10, 14, 14 and 16.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'snap') {
        const a = [-0.6, 0, 0], b = [3.0, 0, 0.5], T = 16, pose = act(t, [[0, REST], [14, { ...HOLD, lean: 0.15 }, 8], [22, HOLD], [34, REST, 9]]), k = easeIn(seg(t, T, T + 11));
        [[0.8, -1.3], [-2.6, 0.9], [-2.2, -1.5], [0.9, 1.5]].forEach(([x, z], i) => { const d = norm([-0.6 - x, 0, -z]), D = Math.hypot(-0.6 - x, z) - 0.8, e = t - T, p = [x + d[0] * D * k, 0.35 * Math.sin(Math.PI * seg(t, T, T + 11)), z + d[2] * D * k]; foe(c, i % 2 ? S : Z, p, yawTo([x, 0, z], a), t, { held: i === 0 ? [[30, 50]] : [], pose: () => (e > 0 && e < 24 ? { raiseR: 1.2, raiseL: 1.5, spreadR: 0.7, spreadL: 0.6, lean: -0.7 * k * (1 - smooth(12, 24, e)), legR: 0.5 * k, legL: 0.1 } : EASY) }); if (i === 0) took(c, [p[0], 1.2, p[2]], slot(b, Math.PI, pose, 8, 3).at, t - 30, 4); });
        player(c, t < T ? a : b, t < T ? 0 : Math.PI, pose, 8, 3 + step(t, 41, 3), t); fold(c, a, b, t - T, { from: { yaw: 0, pose: HOLD } });
        const e = t - T; if (!c.solid() && e >= 0 && e < 22) { const q = [-0.6, 1.0, 0], a2 = 1 - smooth(12, 22, e); if (c.soft()) { c.disc(q, norm([-0.3, 0.2, 1]), 0.32 * (1 - 0.5 * smooth(8, 20, e)), rgb(0x05030f), 0.95 * a2, 0.6 * a2); } for (let i = 0; i < 3; i++) { const z = ((e * 0.09 + i / 3) % 1); c.ring([q[0], 0.06, q[2]], UP, 2.6 * (1 - z) + 0.2, 0.07, 0, TAU, c.soft() ? DUSK : VIOLET, 0.8 * z * a2); c.ring(q, norm([-0.3, 0.2, 1]), 1.3 * (1 - z) + 0.25, 0.05, 0, TAU, c.soft() ? DUSK : ICE, 0.7 * z * a2); } }
      } else if (v === 'held') {
        const T0 = 14, T1 = 92, sl = x => x < T0 ? x : x < T1 ? T0 + (x - T0) * 0.2 : T0 + (T1 - T0) * 0.2 + x - T1; field(c, [0.4, 0, 0], 4.6, t - T0, T1 - T0, false, t); motes(c, [0.4, 0, 0], 4.4, 2.2, 46, 4, sl(t) * 0.06, GOLD, 0.5 * smooth(T0, T0 + 6, t) * (1 - smooth(T1, T1 + 6, t)));
        const W = s => go(t, [[0, -3.0, 0.55 * s], [30, -3.0, 0.55 * s], [68, 3.2, 1.0 * s], [200, 3.2, 1.0 * s]]), g1 = W(1), g2 = W(-1), q = t < 30 ? act(t, [[0, REST], [12, TURN, 8], [22, TURN], [30, EASY, 7]]) : blend(g1, { ...EASY, lean: 0.15 }, 1.1);
        for (const [k, x, z] of [[Z, 1.6, 0.05], [S, 3.4, -0.1], [Z, 2.4, 2.0]]) foe(c, k, [x, 0, z], Math.PI, t, { clock: sl, cage: false, walk: [[0, x + 1, z], [60, x - 1.6, z]], turn: false });
        player(c, g1.p, g1.yaw, q, 8, 4, t); K.figure(c, A, g2.p, g2.yaw, t < 30 ? EASY : blend(g2, { ...EASY, lean: 0.15 }, 1.1)); if (!c.solid() && t > T0) for (const p of [g1.p, g2.p]) face(c, [p[0], 0.06, p[2]], UP, 0.5, TEN[0] + t / 200, TEN[1] + t / 30, GOLD, 0.7 * smooth(T0, T0 + 6, t) * (1 - smooth(T1, T1 + 6, t)));
      } else if (v === 'except') {
        const A0 = 34, A1 = 58, u = t < A0 ? t : t < A1 ? N(A0, 4, smooth(A0, A1, t)) : 4, P = [-2.4, 0, 0.1], pose = act(t, [[0, REST], [9, { ...PALM, raiseR: 0.5 }, 5], [12, PALM, 2.5], [22, REST, 9], [32, TURN, 7], [56, TURN], [64, REST, 7]]);
        [[Z, 0.7, 0.85, true], [S, 1.4, -0.75, false]].forEach(([k, x, z, keep]) => { const w = keep ? Math.min(t, 40) : u, e = w - 14, kk = e > 0 ? easeOut(e / 12) : 0; const p = [x + 1.1 * kk, 0, z], dn = { ...EASY, raiseR: 1.5 * kk + 0.5, raiseL: 1.2 * kk + 0.4, tumble: -1.45 * kk, spreadR: 0.6 * kk, legL: -0.2 * kk, hurt: keep ? 0.35 * kk + Math.max(0, 0.6 - Math.max(0, e) / 12) * (e > 0 ? 1 : 0) : e > 0 ? Math.max(0, 1 - e / 12) : 0, y: 0.12 * kk + 0.9 * kk * (1 - kk) }; K.figure(c, k, at(p, dn), Math.PI, { ...dn, tumble: -dn.tumble * -1 }); if (e < 10 && e > 0) thud(c, [x - 0.1, 1.2, z], [-1, 0, 0], t < A0 ? e : 99, 0.9); if (keep && !c.solid()) { const a = smooth(30, 35, t) * (1 - smooth(84, 94, t)); face(c, [p[0] + 0.7, 0.05, p[2]], UP, 1.0, TEN[0], TEN[1], VIOLET, a); if (t < 60) seam(c, bodyPoint(P, 0, [0.3, 1.65, 0]), [p[0] + 0.4, 0.35, p[2]], 0.018, VIOLET, 0.7 * a); } });
        if (!c.solid()) { const a = smooth(A0 - 5, A0, t) * (1 - smooth(A1, A1 + 8, t)), q = -smooth(A0, A1, t) * 2; face(c, [0.6, 0.045, 0], UP, 2.8, TEN[0] + q / 12, TEN[1] + q, GOLD, 0.85 * a); } player(c, P, 0, pose, 8, 5 - 2 * step(t, 36, 4), t);
      } else if (v === 'chairs') {
        const n = 6, R = 1.9, T = [18, 48], turn = i => T.reduce((s, x) => s + (t >= x + 0.5 ? 1 : 0), 0), kinds = ['hero', Z, A, S, Z, S], P = i => { const g = i / n * TAU + 0.3; return [Math.cos(g) * R, 0, Math.sin(g) * R]; }, m = turn(), snap = act(t, [[0, REST], [14, { ...HALT, raiseR: 2.4, spreadR: 0.1 }, 6], [20, { ...HALT, raiseR: 2.4, spreadR: 0.1 }], [30, REST, 8], [44, { ...HALT, raiseR: 2.4 }, 6], [50, { ...HALT, raiseR: 2.4 }], [62, REST, 9]]);
        for (let i = 0; i < n; i++) { const p = P(i + m), y = Math.atan2(-p[2], -p[0]); if (i === 0) player(c, p, y, snap, 8, 5 - m, t); else if (i === 2) K.figure(c, A, p, y, EASY); else foe(c, kinds[i], p, y, t, { cage: false, swing: [30 + i * 3, 66 + i * 3] }); }
        for (const x of T) { const e = t - x; if (e >= 0 && e < 14 && !c.solid()) { for (let i = 0; i < n; i++) { const a = P(i), b = P(i + 1), g0 = i / n * TAU + 0.3, k0 = easeIn(e / 7), k1 = easeOut((e + 1) / 4); c.ring([0, 1.0, 0], UP, R, 0.06, g0 + k0 * TAU / n, g0 + k1 * TAU / n, c.soft() ? BRONZE : GOLD, 0.9 * (1 - e / 9)); face(c, [b[0], 0.05, b[2]], UP, 0.25 + 0.5 * easeOut(e / 6), TEN[0], TEN[1] + e * 0.05, GOLD, 1 - smooth(5, 13, e)); if (e < 6) c.ring(chest(a, 1), [Math.cos(g0 + 1.57), 0, Math.sin(g0 + 1.57)], 0.8 * (1 - easeOut(e / 6)), 0.06, 0, TAU, c.soft() ? DUSK : VIOLET, 0.8); } } }
        if (!c.solid()) face(c, [0, 0.045, 0], UP, 1.1, TEN[0] + m / 12, TEN[1] + smooth(18, 26, t) / 6 + smooth(48, 56, t) / 6, GOLD, 0.6);
      } else if (v === 'place') {
        const a = [-2.6, 0, 1.0], b = [1.3, 0, 0], T = 20, pose = act(t, [[0, REST], [18, REST], [21, TAKE, 2], [28, TAKE], [33, { ...PALM, raiseR: 0.5 }, 4], [36, PALM, 2.5], [40, PALM], [52, REST, 10]]), f = t < T ? b : a; K.figure(c, A, f, t < T ? 0 : -0.25, act(t, [[0, EASY], [17, { ...EASY, raiseR: 1.6, raiseL: 1.7, lean: -0.2 }, 6], [24, { ...EASY, raiseR: 1.6, raiseL: 1.7, lean: -0.2 }], [36, EASY, 9]]));
        foe(c, Z, [2.15, 0, 0], Math.PI, t, { held: [[22, 42]], swing: [24], hits: [42], down: 42, dir: [1, 0, 0.1], push: 2.4, walk: [[0, 3.4, 0], [14, 2.15, 0], [99, 2.15, 0]], turn: false }); player(c, t < T ? a : b, t < T ? -0.25 : 0, pose, 8, 3 + step(t, 33, 3), t); swap(c, a, b, t - T); took(c, [1.98, 1.2, 0], slot(b, 0, pose, 8, 3).at, t - 22, 2); thud(c, [1.98, 1.2, 0], [-1, 0, 0], t - 42, 1.1, STEEL);
      } else {
        const gild = { solid: () => c.solid(), camera: () => c.camera(), boxM: (o, h, M, cc) => c.boxM(o, h, M, mixc(cc, PALE, 0.24), 1) }, g = go(t, [[0, -2.0, -0.7], [12, -2.0, -0.7], [22, 0.2, -0.7], [23, 0.2, -0.7], [27, 0.35, 0.35], [38, 0.35, 0.35], [42, 0.25, -0.6], [200, 0.25, -0.6]]), q = mix(blend(g, REST, 1), PALM, smooth(47, 50, t) * (1 - smooth(54, 64, t)));
        player(c, [-2.2, 0, 0.7], 0, act(t, [[0, REST], [10, { ...TURN }, 7], [20, REST, 8]]), 8, 4 - step(t, 11, 3), t);
        if (t >= 12) { K.figure(gild, 'hero', g.p, t < 23 ? g.yaw : 0, q); if (t < 24) { seam(c, [-2.2, 1, 0.7], chest(g.p, 1), 0.03, GOLD, 1 - smooth(16, 24, t)); tick(c, [-2.0, 1.1, -0.7], [1, 0, 0], t - 12, GOLD, 1); } if (!c.solid()) face(c, [g.p[0], 0.05, g.p[2]], UP, 0.62, TEN[0] + 5 / 12, TEN[1] + t / 40, GOLD, 0.6); }
        foe(c, Z, [1.2, 0, -0.1], Math.PI, t, { swing: [27, 42], hits: [50], down: 50, dir: [1, 0, 0.1], push: 2.2, cage: false }); for (const [h, z] of [[27, -0.7], [42, 0.35]]) { const e = t - h; if (e > 0 && e < 12 && t < 50) ghost(c, 'hero', [0.3, 0, z], 0, REST, 0.35 * (1 - e / 12), VIOLET, 0.5); } thud(c, [1.05, 1.2, -0.2], [-1, 0, 0], t - 50, 1.1, STEEL);
      }
    },
  });

  // ================================================================ 14 the signature
  scene({
    id: 'signature', name: 'Singularity', kind: 'Level 10 signature', length: 124, night: true,
    cam: CAM(0.8, 1.2, 8.2, -1.12, 0.3),
    about: 'Space folds to a point, and everything near goes round and round and in. Time runs slower the nearer they get to it, so they hang on the edge for an age. And as each one goes over, its second comes out to you.',
    beats: [[8, 'Both hands together'], [16, 'Nothing, in the shape of a ball'], [22, 'Round they go'], [50, 'Slower. And slower'], [64, 'One second. Two. Three'], [96, 'It lets go of the lot']],
    build: ['Each body\'s own clock slows with its distance from the middle, and its colour goes violet with it, so the edge explains itself.', 'A black ball, one bright rim that bends the light behind it, and a flat ring of clock marks winding in.'],
    draw(c, t) {
      const P = [-3.0, 0, 0.4], C0 = [1.5, 1.35, 0], T = 16, E = 96, on1 = smooth(T, T + 10, t) * (1 - smooth(E, E + 4, t)), pose = act(t, [[0, REST], [9, { ...HOLD, lean: 0.2, y: -0.1 }, 7], [15, { ...HALT, raiseR: 1.6, raiseL: 1.6, spreadR: -0.2, spreadL: -0.2, lean: 0.1 }, 3], [90, { ...HALT, raiseR: 1.6, raiseL: 1.6, spreadR: -0.2, spreadL: -0.2, lean: 0.06 }], [97, { ...HALT, raiseR: 1.7, raiseL: 1.7, spreadR: 0.9, spreadL: 0.9, lean: -0.12 }, 4], [112, REST, 12]]), r = 0.62 * on1, ins = [];
      [[Z, 0.4, 2.6, 0], [S, 2.4, 3.1, 1], [Z, 4.1, 2.8, 2], [Z, 5.4, 3.6, 3]].forEach(([k, g0, R0, i]) => {
        const e = Math.max(0, t - T - 5 - i * 2), full = 40 + i * 9, q = Math.min(1, e / full), R = N(R0, 1.3, 1 - (1 - q) ** 2.2), g = g0 + 4.2 * (1 - (1 - q) ** 1.6), lift = smooth(0, 0.35, q), tint = 0.55 * smooth(0.45, 1, q), take = T + 7 + i * 2 + full; ins.push(take + 10);
        let p = [C0[0] + Math.cos(g) * R, 0.55 * lift, C0[2] + Math.sin(g) * R], y = g + Math.PI / 2, ps = { raiseR: N(1.35, 2.4, lift), raiseL: N(1.4, 2.0, lift), spreadR: 0.6 * lift, spreadL: 0.7 * lift, lean: -0.3 * lift, roll: 0.55 * lift, legR: 0.5 * lift, legL: -0.2 * lift };
        if (t > E) { const f = t - E, d = [Math.cos(g), 0, Math.sin(g)], z = easeOut(f / 14); p = add([p[0], 0, p[2]], [d[0] * 2.0 * z, 0.55 * (1 - z) + 1.0 * z * (1 - z) + 0.12 * z, d[2] * 2.0 * z]); ps = { raiseR: 1.6, raiseL: 1.8, spreadR: 0.7, spreadL: 0.7, tumble: 1.45 * z, lean: 0.1, hurt: Math.max(0, 1 - f / 9) }; y = g + Math.PI; }
        K.figure(tint > 0.02 && t <= E ? tinted(c, VIOLET, tint) : c, k, p, y, ps); took(c, [p[0], p[1] + 1.1, p[2]], slot(P, 0, pose, 8, 1 + i).at, t - take, i);
      });
      player(c, P, 0, pose, 8, 1 + count(t, ins), t);
      if (c.solid()) { if (on1 > 0.02) for (let i = 0; i < 3; i++) c.box(C0, r * 0.62, r * 0.62, r * 0.62, i * 0.52 + t * 0.03, i * 0.7, i * 0.4, [0.006, 0.004, 0.02], 1); }
      else if (on1 > 0.02) {
        const f = norm([-0.42, 0.3, 0.86]); if (c.soft()) { c.disc(C0, f, r * 1.25, rgb(0x05030f), 0.98, 0.9); c.disc(C0, UP, 3.0 * on1, DUSK, 0.55 * on1, 0); }
        c.ring(C0, f, r * 1.3, 0.16, 0, TAU, c.soft() ? DUSK : DEEP, 0.7 * on1); c.ring(C0, f, r * 1.27, 0.05, 0, TAU, c.soft() ? VIOLET : ICE, on1); c.ring(C0, f, r * 1.42, 0.025, 0.4 + t * 0.05, 3.4 + t * 0.05, c.soft() ? DUSK : GOLD, 0.8 * on1);
        for (let j = 0; j < 4; j++) { const z = (t * 0.012 + j / 4) % 1, R = 0.95 + 2.2 * (1 - z) ** 1.5, a = on1 * Math.sin(Math.PI * z) ** 0.7; for (let i = 0; i < 12; i++) c.spoke(C0, UP, i * TAU / 12 + z * 5 + j, R, R + (i % 3 ? 0.14 : 0.26), 0.05, c.soft() ? BRONZE : i % 3 ? GOLD : PALE, (c.soft() ? 0.5 : 0.95) * a); }
        c.ring(C0, UP, 2.95 * on1, 0.05, 0, TAU, c.soft() ? DUSK : VIOLET, 0.5 * on1);
      }
      if (t >= E) { tick(c, C0, UP, t - E, GOLD, 2.4); if (c.glow() && t < E + 9) c.glowAt(C0, 2.4, PALE, 0.8 * (1 - (t - E) / 9)); if (!c.solid() && t < E + 14) c.ring(C0, UP, 0.5 + 3.4 * easeOut((t - E) / 11), 0.12, 0, TAU, c.soft() ? BRONZE : GOLD, 0.8 * (1 - (t - E) / 14)); }
    },
  });

  // ================================================================ 15 the Supers
  scene({
    id: 'supers', name: 'Classes and Supers', kind: 'The three it has, played on the dial', length: 132, night: true,
    camFor: o => o.v === 'ten' ? CAM(0, 0.95, 6.6, -1.14, 0.34) : CAM(0.2, 1.0, 6.2, -1.14, 0.24),
    options: [{ key: 'v', label: 'Class', values: [['ten', 'Offense: Ten Past Ten'], ['life', 'Defense: Lifeline'], ['hours', 'Support: Borrowed Hours']], start: 0 }],
    about: 'Stop the world, walk once round the foe, and leave a cut at every step. Or mark this moment and come back to it if something kills you. Or hand your seconds round to your friends.',
    beatsFor: o => ({ ten: [[12, 'Everything stops'], [22, 'Once round, unhurried, a cut at every step'], [84, 'Time goes on. You don\'t look round'], [96, 'The click']], life: [[8, 'You mark this moment'], [34, 'That should have been the end of you'], [44, 'You\'re back in it, and the dial is full'], [50, 'And whoever did it is standing still']], hours: [[12, 'A second each'], [30, 'Quicker, all of them'], [52, 'And the first blow at each stops short']] })[o.v],
    build: ['Ten Past Ten\'s cuts all lean in on one point, so from above they draw the twelve marks of a clock.', 'Lifeline leaves you standing where you marked it, faint and gold, for as long as it lasts.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'ten') {
        const T0 = 12, T1 = 84, K1 = 96, n = 10, R = 1.95, go0 = 22, per = 5.6, u = clamp((t - go0) / per, 0, n), g0 = Math.PI, gg = g0 - u / n * TAU, w = u > 0 && u < n, tail = smooth(80, 94, t);
        const p = t < go0 ? [-R, 0, 0] : u < n ? [Math.cos(gg) * R, 0, Math.sin(gg) * R] : [-R - 1.1 * tail, 0, 0.3 * tail], stepK = (u % 1), sw = w ? (Math.floor(u) % 2 ? mix({ ...FLAT_L, yaw: -0.4 }, { ...HIGH_R2, yaw: 0.3 }, smooth(0.35, 0.75, stepK)) : mix({ ...HIGH_R2, yaw: 0.3 }, { ...FLAT_L, yaw: -0.4 }, smooth(0.35, 0.75, stepK))) : null;
        const yaw = w ? Math.atan2(-p[2], -p[0]) : t < go0 ? 0 : N(0, -Math.PI, smooth(78, 86, t)), keys = w ? [[-100, sw]] : t < go0 ? [...DRAW(0), [20, SAFE]] : [[78, FLAT_L], [84, SAFE, 6], ...AWAY(K1)];
        field(c, [0, 0, 0], 4.4, t - T0, T1 - T0, true, t); motes(c, [0, 0, 0], 4.2, 2.6, 50, 8, 0, ICE, 0.6 * smooth(T0, T0 + 5, t) * (1 - smooth(T1, T1 + 5, t)));
        foe(c, Z, [0, 0, 0], Math.PI, t, { held: [[T0, T1]], cage: false, swing: [16], hits: [K1], down: K1 + 2, dir: [1, 0, 0.2], push: 2.8, high: 0.9 });
        for (let i = 0; i < n; i++) { const g = g0 - (i + 0.55) / n * TAU, o = [Math.cos(g), 0, Math.sin(g)], s = [-o[2], 0, o[0]], tilt = i % 2 ? 0.5 : -0.35, inn = [], out = []; for (let q = 0; q <= 18; q++) { const z = q / 18 * 2 - 1, m = add(mul(o, 0.72 + 0.3 * z * z), add(mul(s, 0.82 * z), [0, 1.15 + tilt * z, 0])); out.push(m); inn.push(add(m, mul(o, 0.2 * (1 - z * z) + 0.03))); } hang(c, { out, inn }, t - go0 - (i + 0.5) * per, t - K1 - i * 0.25, { w: 0.7 }); if (t >= K1 && i % 2 === 0) slash(c, [o[0] * 0.15, 1.0 + 0.05 * i, o[2] * 0.15], add(s, [0, tilt, 0]), t - K1 - i * 0.4, 1.3); }
        const st = { s: u * 1.2, on: w ? 0.8 : 0 }, s = swordsman(c, p, yaw, keys, t, [3, K1], { step: st }); dial(c, p, yaw, s.pose, 12, 12 - u * 1.0 + count(t, [K1 + 8, K1 + 9, K1 + 10, K1 + 11]), t); if (t >= K1) click(c, { at: mouthOf(p, yaw, s.pose) }, t - K1); if (t > T1) tick(c, [0, 2.3, 0], [0, 0.3, 1], t - T1, GOLD, 0.8);
      } else if (v === 'life') {
        const M = [-1.4, 0, 0.3], D = 34, B = 44, B1 = 56, P = [0.5, 0, 0], g = go(t, [[0, -1.4, 0.3], [16, -1.4, 0.3], [26, 0.3, 0], [D, 0.3, 0]]), dead = t >= D && t < B, back = t >= B;
        const mark = act(t, [[0, REST], [8, { ...REST, raiseL: 1.5, raiseR: 1.35, headPitch: 0.35 }, 6], [14, { ...REST, raiseL: 1.5, raiseR: 1.35, headPitch: 0.35 }], [18, EASY, 4]]);
        if (t > 9 && t < B + 8 && t > 16) { ghost(c, 'hero', M, 0, REST, 0.34 * smooth(16, 22, t) * (1 - smooth(B, B + 8, t)), GOLD, 0.45); } if (!c.solid()) face(c, [M[0], 0.05, M[2]], UP, 0.9 + 0.5 * smooth(B, B + 5, t) * (1 - smooth(B + 5, B + 14, t)), TEN[0], TEN[1], GOLD, smooth(6, 12, t) * (1 - smooth(B + 6, B + 16, t)));
        foe(c, Z, [1.25, 0, 0], Math.PI, t, { held: [[50, 78]], swing: [36, 53], hits: [78], down: 78, dir: [1, 0, 0.1], push: 2.6, walk: [[0, 3.4, 0], [26, 1.25, 0], [200, 1.25, 0]], turn: false });
        if (dead || t < B + 4 && back) { const k = easeOut((t - 36) / 7), f = Math.max(0, k); ghost(c, 'hero', [0.3 - 0.5 * f, 0.1 * f, 0], 0, { ...HURT, tumble: -1.3 * f, hurt: 0.8 }, dead ? 1 : 1 - (t - B) / 4); if (dead && c.solid()) K.figure(c, 'hero', [0.3 - 0.5 * f, 0.1 * f, 0], 0, { ...HURT, tumble: -1.3 * f, hurt: 0.8 }); }
        if (back && t < B + 8) seam(c, [-0.1, 0.6, 0], chest(M, 1), 0.05, GOLD, 1 - (t - B) / 8); if (back) tick(c, chest(M, 1.1), [1, 0, 0], t - B, GOLD, 1.8);
        const g2 = go(t, [[0, M[0], M[2]], [56, M[0], M[2]], [66, 0.32, 0.05], [200, 0.32, 0.05]]), fight = act(t, [[B, REST], [50, SNAP, 4], [55, SNAP], [66, { ...EASY, raiseR: 0.6 }, 6], [70, PALM, 3], [74, PALM], [90, REST, 12]]); if (!dead) { const q = back ? mix(fight, stride(g2.s * 2.7), 0.7 * g2.on) : t < 16 ? mark : blend(g, EASY, 1); player(c, back ? g2.p : g.p, 0, q, 12, back ? 3 + 9 * smooth(B, B + 8, t) : 3, t); }
        if (t >= 70 && t < 78 && c.glow()) c.glowAt([1.08, 1.2, 0], 0.35, GOLD, 0.8); thud(c, [1.08, 1.2, 0], [-1, 0, 0], t - 78, 1.3, STEEL);
      } else {
        const P = [-2.2, 0, 0], pose = act(t, [[0, REST], [10, { raiseR: 1.5, raiseL: 1.5, spreadR: 0.9, spreadL: 0.9, lean: -0.05 }, 8], [26, { raiseR: 1.5, raiseL: 1.5, spreadR: 0.9, spreadL: 0.9, lean: -0.05 }], [40, REST, 12]]), Fz = [-1.5, 0, 1.5];
        player(c, P, 0, pose, 8, 7 - count(t, [12, 14, 16]), t); Fz.forEach((z, i) => {
          const h = 52 + i * 4, x = [0.6, 0.9, 0.5][i], g = go(t, [[0, -0.9, z * 0.8], [28, -0.9, z * 0.8], [40, x, z], [200, x, z]]), q = mix(blend(g, EASY, 1.1), act(t, [[h + 2, { ...EASY, raiseR: 0.6, raiseL: 1.2 }], [h + 7, { ...PALM, raiseR: 0.5 }, 4], [h + 10, PALM, 2.5], [h + 24, EASY, 12]]), smooth(40, 46, t)); K.figure(c, A, g.p, 0, q);
          const s = bodyPoint(g.p, 0, [-0.05, 2.15, 0]); second(c, slot(P, 0, pose, 8, 4 + i).at, bodyPoint([-0.9, 0, z * 0.8], 0, [-0.05, 2.15, 0]), t - 12 - 2 * i, 12, i); if (t > 24 + 2 * i && t < h) { bar(c, { at: s, out: UP, f: [1, 0, 0] }, 1, true); if (c.glow()) c.glowAt(s, 0.28, GOLD, 0.5); } if (t >= h) tick(c, [x + 0.42, 1.45, z], [1, 0, 0], t - h, GOLD, 1); if (t >= 26 && t < 44 && !c.solid()) for (const a of [0.5, 1.0, 1.5]) c.line(add(g.p, [-0.25, a, 0]), add(g.p, [-0.25 - 0.8 * g.on, a, 0]), 0.03, c.soft() ? BRONZE : GOLD, 0.7 * g.on, 0);
          foe(c, i === 1 ? S : Z, [x + 0.98, 0, z], Math.PI, t, { held: [[h, h + 20]], swing: [h + 2], hits: [h + 20], down: h + 20, dir: [1, 0, 0], push: 1.8, walk: [[0, x + 3, z], [h - 6, x + 0.98, z], [200, x + 0.98, z]], turn: false }); thud(c, [x + 0.82, 1.2, z], [-1, 0, 0], t - h - 20, 0.9, STEEL);
        });
      }
    },
  });

  // ================================================================ 16 hidden techniques
  scene({
    id: 'hidden', name: 'Hidden techniques', kind: 'Found by trying things', length: 112, night: true,
    camFor: o => o.v === 'paces' ? CAM(0, 1.1, 6.0, -1.45, 0.12) : CAM(0.2, 1.0, 5.4, -1.16, 0.2),
    options: [{ key: 'v', label: 'Technique', values: [['paces', 'Ten Paces'], ['fuse', 'Cut the Fuse'], ['turn', 'Turn It Round'], ['twice', 'Twice a Day']], start: 0 }],
    about: 'Nobody tells you about these. Leave the sword in its sheath and stand quite still in front of somebody with a blade. Touch a creeper as it swells. Look at a clock at the right moment. Found once, they\'re yours for good. Here are four of the seven.',
    beatsFor: o => ({ paces: [[0, 'Sword in its sheath. Neither of you moves'], [44, 'It goes for it'], [46, 'You were a second early'], [66, 'The click']], fuse: [[12, 'It swells'], [24, 'Two fingers'], [44, 'It has forgotten what it was about to do']], turn: [[8, 'An arrow, hanging'], [22, 'You turn it'], [48, 'It goes that way when time does']], twice: [[10, 'A stopped clock is right twice a day'], [28, 'Ten past ten'], [30, 'Every mark on the dial']] })[o.v],
    build: ['Each one is only the rule, taken at its word. None of them is a new system.'],
    draw(c, t) {
      const v = this.opt.v;
      if (v === 'paces') {
        const DR = 46, K1 = 66, T = { raiseR: 0.35, raiseL: 0.55, spreadR: 0.1, spreadL: -0.2, lean: 0.1, legR: -0.2, legL: 0.25, b: [0.8, -0.4, 0] }, READY = { ...REACH, lean: 0.12, legR: -0.25, legL: 0.3 }, keys = [[0, T], [30, READY, 14], [45, READY], [47, { ...FLAT_L, lean: 0.3 }, 1.6], [54, FLAT_L], [60, REACH, 5], [K1, REACH], [K1 + 14, REST, 10]], a = [-2.5, 0, 0], b = [1.75, 0, 0], g = go(t, [[0, -2.5, 0], [45, -2.5, 0], [47, 1.9, 0.0], [200, 1.9, 0]]), C = lineCut([-1.4, 1.25, 0.05], [1.5, 1.1, 0.05], 0.3, 0.3);
        const op = t < 44 ? { raiseR: 0.6 + 0.02 * Math.sin(t * 0.2), raiseL: 0.3, lean: 0.08, legR: -0.2, legL: 0.2 } : null, held = [[46, 66]], q = act(ownTime(t, held), [[0, { raiseR: 0.6, raiseL: 0.3, lean: 0.08, legR: -0.2, legL: 0.2 }], [47, { raiseR: 2.6, raiseL: 0.4, lean: -0.1, legR: 0.2, legL: -0.2 }, 4]]), O = [0.2, 0, 0]; if (t >= K1) { const e = t - K1, k = easeOut(e / 14); K.figure(c, S, add(O, [-0.5 * k, 0.12 * k + 0.6 * k * (1 - k), 0]), Math.PI, { ...HURT, tumble: 1.45 * k, hurt: Math.max(0, 1 - e / 9) }); } else { K.figure(isHeld(t, held) ? tinted(c, VIOLET, 0.3) : c, S, O, Math.PI, q); const h = hand(O, Math.PI, q); if (c.solid()) { const d = norm([-0.5, 0.86, 0]); c.boxM(add(h, mul(d, 0.4)), [0.36, 0.035, 0.012], K.along(d), rgb(0xb8bcc4), 1); c.boxM(add(h, mul(d, 0.05)), [0.02, 0.09, 0.03], K.along(d), rgb(0x6b6f78), 1); } } if (t >= 46) cage(c, O, t - 46, 20);
        for (const x of [-2.5, 0.2]) if (!c.solid()) { const al = smooth(8, 20, t) * (1 - smooth(44, 47, t)); face(c, [x, 0.05, 0], UP, 0.75, TEN[0], (t / 40), GOLD, 0.7 * al); }
        const s = swordsman(c, g.p, 0, keys, t, [45, K1]); dial(c, g.p, 0, s.pose, 8, 3 + count(t, [58], []), t); hang(c, C, t - 46, t - K1, { grow: 1.5 }); if (t > 45 && t < 52) for (const [i, x] of [-1.6, -0.3, 1.0].entries()) ghost(c, 'hero', [x, 0, 0], 0, { ...FLAT_R, lean: 0.35 }, 0.32 * (1 - smooth(46, 52, t)) * (0.5 + 0.25 * i), GOLD, 0.3); took(c, [0.2, 1.2, 0], slot(g.p, 0, s.pose, 8, 3).at, t - 47, 3); slash(c, [0.2, 1.2, 0.05], [1, -0.05, 0.1], t - K1, 1.6); if (t >= K1) click(c, { at: mouthOf(g.p, 0, s.pose) }, t - K1);
      } else if (v === 'fuse') {
        const F = [0.4, 0, 0], g = go(t, [[0, -2.2, 0], [10, -2.2, 0], [22, -0.42, 0], [200, -0.42, 0]]), pose = mix(blend(g, EASY, 1.1), TAKE, smooth(21, 24, t) * (1 - smooth(32, 42, t))), sw = t < 24 ? smooth(6, 30, t) : t < 44 ? smooth(6, 30, 24) : smooth(6, 30, 24) * (1 - smooth(44, 52, t)); const w = go(t, [[0, 0.4, 0], [60, 0.4, 0], [100, 2.4, -1.4], [200, 2.4, -1.4]]);
        creeper(c, t < 60 ? F : w.p, t < 50 ? Math.PI : t < 60 ? N(Math.PI, 1.4 * Math.PI, smooth(50, 60, t)) : N(1.4 * Math.PI, 2 * Math.PI + w.yaw, smooth(60, 66, t)), t < 24 || t > 44 ? t : 24, sw, t >= 24 && t < 44 ? 1 : 0); cage(c, F, t - 24, 20); took(c, [0.2, 1.2, 0], slot(g.p, 0, pose, 4, 1).at, t - 24, 4); player(c, g.p, 0, t > 60 ? act(t, [[60, REST], [70, REST]]) : pose, 4, 1 + step(t, 35, 3), t);
      } else if (v === 'turn') {
        const T1 = 48, q0 = [-0.6, 1.3, 0.1], P = [-1.35, 0, 0.35], k = smooth(22, 38, t), dir = Math.PI + Math.PI * k, d = [Math.cos(dir), 0, Math.sin(dir)], pose = act(t, [[0, REST], [16, { ...REST, raiseR: 1.35, spreadR: -0.25, y: -0.06 }, 8], [38, { ...REST, raiseR: 1.5, spreadR: 0.05, y: -0.06 }, 16], [44, { ...REST, raiseR: 1.5, spreadR: 0.05 }], [48, SNAP, 3], [58, SNAP], [72, REST, 12]]);
        field(c, [0.2, 0, 0], 4.2, t + 12, T1 + 12, true, t); motes(c, [0.2, 0, 0], 4, 2.4, 44, 6, 0, ICE, 0.6 * (1 - smooth(T1, T1 + 5, t))); const z = t < T1 ? q0 : add(q0, [(t - T1) * 0.55, 0, 0]); if (z[0] < 2.75) shot(c, sub(z, mul(d, 0.0)), d, t < T1); if (!c.solid()) { const a = smooth(18, 24, t) * (1 - smooth(40, 48, t)); c.ring(q0, UP, 0.62, 0.05, Math.PI, Math.PI + Math.PI * k + 0.01, c.soft() ? BRONZE : GOLD, 0.9 * a); for (let i = 0; i < 12; i++) c.spoke(q0, UP, i * TAU / 12, 0.68, i % 3 ? 0.74 : 0.8, 0.03, c.soft() ? BRONZE : GOLD, 0.6 * a); }
        foe(c, S, [2.95, 0, 0.1], Math.PI, t, { held: [[-1, T1]], cage: false, hits: [54], down: 54, dir: [1, 0, 0], push: 1.3 }); player(c, P, 0, pose, 8, 4 - 3 * smooth(0, T1, t), t); thud(c, [2.8, 1.3, 0.1], [-1, 0, 0], t - 54, 1);
      } else {
        const P = [-0.4, 0, 0], T = 28, pose = act(t, [[0, REST], [12, { ...REST, raiseR: 1.35, spreadR: -0.3, headPitch: 0.25 }, 9], [48, { ...REST, raiseR: 1.35, spreadR: -0.3, headPitch: 0.25 }], [62, REST, 12]]), H = player(c, P, 0.5, pose, 12, 1 + 11 * smooth(T + 2, T + 16, t), t), q = add(H, [0.1, 0.06, 0]);
        if (c.solid() && t < 60) { const f = norm([-0.5, 0.45, 0.72]), M = K.along(f); c.boxM(q, [0.03, 0.15, 0.15], M, rgb(0xd9a93c), 1); c.boxM(add(q, mul(f, 0.02)), [0.02, 0.11, 0.11], M, rgb(0x2a3a66), 1); }
        if (!c.solid()) { const m = t < T ? TEN[1] - 0.16 * (1 - smooth(4, T, t)) : TEN[1], big = smooth(6, 16, t) * (1 - smooth(52, 64, t)); face(c, add(P, [1.5, 1.7, 0]), norm([-0.42, 0.12, 0.9]), 0.8, TEN[0] - (TEN[1] - m) / 12 - 0.25, m - 0.25, t < T ? VIOLET : GOLD, big); tick(c, add(P, [1.5, 1.7, 0]), norm([-0.42, 0.12, 0.9]), t - T, GOLD, 2); if (c.glow() && t >= T && t < T + 14) c.glowAt(slot(P, 0.5, pose, 12, 0).mid, 1.4, GOLD, 0.7 * (1 - (t - T) / 14)); }
      }
    },
  });
  window.SKETCHES = { power: 'Space-Time', scenes, fit: 1.75 };
}
