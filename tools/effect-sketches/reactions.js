// What 2.0's five newest powers do to each other (docs/new-power-reactions.md): one scene for each pair, ten in all.
// Each power is drawn with its own sketches' helpers (K.parts, set at the end of redshift.js, heavyweight.js, shade.js,
// overgrowth.js and entropy.js), so load those five first. Three rules for this page:
//  1. Nobody presses a new button. Each player makes an ordinary move of their own, and the two rules meet.
//  2. Each power keeps its own colours and shapes. What is new is what happens, never a mixed colour.
//  3. The same person plays the same power all the way through.
'use strict';
{
  const { add, sub, mul, dot, norm, cross, lerp, len, dist, clamp, mixc, TAU, hash, smooth, fade, easeOut, easeIn, basis, on, UP, rgb, rotX, rotY, rotZ, mm, mv, I3, PX } = K;
  const R = K.parts.redshift, H = K.parts.heavyweight, S = K.parts.shade, G = K.parts.overgrowth, E = K.parts.entropy;
  const PI = Math.PI, LOOK = -PI / 2, mixN = (a, b, k) => a + (b - a) * k, ZERO = [0, 0, 0];
  const fwd = yaw => [Math.cos(yaw), 0, Math.sin(yaw)], yawTo = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]), chest = (p, y = 1.15) => [p[0], p[1] + y, p[2]];
  const between = (t, a, b, c, d) => smooth(a, b, t) * (1 - smooth(c, d, t));

  // who plays whom: Redshift is the kit's hero, Heavyweight and Entropy have looks of their own already
  K.SKIN.shade = { skin: rgb(0xd9b79c), hair: rgb(0x17151f), shirt: rgb(0x34344c), trim: rgb(0xf4ebcf), legs: rgb(0x20202e), shoe: rgb(0x111118) };
  K.SKIN.grower = { skin: rgb(0x9a6b4a), hair: rgb(0x3d2a1a), shirt: rgb(0x66803f), trim: rgb(0x9fb56a), legs: rgb(0x4d3a27), shoe: rgb(0x2e2318) };

  /** Anything solid, drawn see-through in this pass: f turns its lit colour, a is how much of it there is. Faces turned away are left out. */
  function see(c, a, f, draw) {
    if (c.solid() || a <= 0.004) return;
    const g = Object.create(c);
    g.solid = () => true; g.soft = () => false; g.glow = () => false;
    g.v = (p, col, al) => c.v(p, f(col), al * a);
    g.quad = (p0, p1, p2, p3, col, a0, a1, a2, a3) => { if (dot(cross(sub(p1, p0), sub(p3, p0)), sub(c.cam, p0)) > 0) Object.getPrototypeOf(Object.getPrototypeOf(g)).quad.call(g, p0, p1, p2, p3, col, a0, a1, a2, a3); };
    draw(g);
  }
  /** Redshift's rule for anybody's late light: h from -1 (left behind, ember) to 1 (almost here, teal). */
  function lateOf(c, h, a, draw) {
    const heat = h < 0 ? mixc(R.RED, R.RED_D, clamp(-h, 0, 1)) : mixc(R.TEAL, R.MINT, h);
    if (c.soft()) see(c, 0.88 * a, col => mixc(mul(col, h < 0 ? 1.6 : 1.25), mul(heat, h < 0 ? 0.35 + 0.5 * c.daylight : 1), 0.62 * Math.abs(h)), draw);
    if (c.glow()) see(c, (0.06 + 0.1 * Math.abs(h)) * a, () => (h < 0 ? R.RED : R.TEAL), draw);
  }
  /** Shade: her body, with her own ink shadow (and as many more as she casts) a moment ahead of it. */
  function shadeAt(c, at, yaw, t, pose, L, o = {}) {
    K.figure(c, 'shade', at, yaw, pose(t));
    if (L) S.own(c, 'hero', at, yaw, pose(t + S.LEAD), L, o);
  }

  const scenes = [], scene = s => scenes.push(s);

  // ---------------------------------------------------------------- 1. Redshift and Heavyweight: the weight arrives late
  const ROAD1 = R.mkPath([[-8, 0, 1.0], [-4.6, 0, 0.1], [-1, 0, -0.35], [2.4, 0, 0.0], [5.0, 0, 0.3]]);
  scene({
    id: 'wait', name: 'Wait for It', kind: 'Redshift and Heavyweight', length: 150, night: false, ground: false,
    cam: { target: [-0.9, 1.35, 0], yaw: LOOK + 0.3, pitch: 0.3, dist: 11 },
    about: 'Redshift outruns their own light. On Redshift\'s road, a Heavyweight outruns their own weight. They go down it as if their hands were empty, golem and all, and stop on tiptoe at the end. Then the weight catches up, one slab at a time, through everybody who followed them.',
    beats: [[0, 'Redshift runs, and leaves the road open'], [18, 'Heavyweight has a golem overhead: four weights'], [28, 'On the road, they outrun them'], [44, 'There. On tiptoe, and as light as a feather'], [54, 'Everyone comes after them'], [66, 'Here comes the first weight'], [76, 'The second'], [86, 'The third'], [96, 'And the last'], [116, 'Now they\'re heavy again']],
    build: ['The road already runs friends to its end (Wake, held). While a Heavyweight is on it, their weights count as none', 'Each weight is one of their own late images, and comes home on the timing the images already have', 'A weight\'s hit is Come Down\'s, for one weight. The dent gets one step deeper each time', 'If they are knocked off the spot first, the weights still land where the road ends'],
    stage(c) { H.stageGround(c, [-10, 11, -6, 6]); H.tree(c, -7, -9, 4); H.tree(c, 9.5, -9, 5, 1.2); H.tree(c, 1.5, -12, 4.6); },
    follow(t) { return H.jolt(t, [[66, 0.6], [76, 0.9], [86, 1.2], [96, 2.0]]); },
    draw(c, t) {
      const P = ROAD1, L = P.len, A = [66, 76, 86, 96], from = [0.76, 0.55, 0.34, 0.12].map(k => k * L), took = [7, 9, 10, 11], end = P.at(L);
      const D = [H.dent(end[0], end[2], 3.5, 1.5, A[0], { n: 4, every: 10, lip: 0.3 })];
      // where each weight is along the road; the ground gives under it as it goes by
      const sOf = i => { const e = (t - (A[i] - took[i])) / took[i]; return e <= 0 ? from[i] : mixN(from[i], L, clamp(e, 0, 1) ** 1.7); };
      const wave = (x, z) => { let y = 0, gx = 0, torn = 0; for (let i = 0; i < 4; i++) { const e = t - (A[i] - took[i]); if (e < 0 || e > took[i]) continue; const p = P.at(sOf(i)), dx = x - p[0], q = Math.hypot(dx, z - p[2]); if (q < 1.7) { const k = Math.cos(q / 1.7 * PI / 2) * smooth(0, 3, e); y -= 0.2 * k; gx += 0.16 * k * Math.sign(dx); torn = Math.max(torn, 0.5 * k); } } return [y, gx, 0, torn, 0]; };
      H.terrain(c, t, [-10, 11, -6, 6], D, { wave });
      // Redshift, who opens the road and gets out of the way
      const run = R.makeRun({ path: P, t0: 2, t1: 15, n: 5, gap: 2.5, arr: 900 }), left = 1 - smooth(30, 46, t);
      run.draw(c, t, { hide: t > 16.5, a: t < 16 ? 1 : left });
      if (t > 16.5) { const q = lerp(end, [6.4, 0, -3.1], smooth(17, 27, t)), y = H.groundY(q, t, D); K.figure(c, 'hero', [q[0], y, q[2]], mixN(P.yaw(L) - 0.9, PI - 0.55, smooth(24, 32, t)), R.mixPose(t < 27 ? R.stride(t * 0.9, 0.35 * (1 - smooth(22, 27, t))) : R.STAND, { raiseR: 0.5, raiseL: 0.5, spreadR: 0.5, spreadL: 0.5, lean: -0.15 }, A.reduce((m, a) => Math.max(m, fade(t - a, 9, 0.5, 8)), 0))); }
      // Heavyweight: under it, then on the road and light, then weight by weight themself again
      const go = clamp((t - 28) / 15, 0, 1), s = L * (go < 0.2 ? go * go / 0.4 : go - 0.1) / 0.9, on1 = t >= 28 && t < 43;
      const land = A.map(a => smooth(a - 0.5, a + 2, t)), w = t < 26 ? 4 * (1 - smooth(24, 28, t)) : land[0] + land[1] + land[2] + land[3];
      const START = [-7.9, 0, 2.9], foot = t < 28 ? lerp(START, P.at(0), smooth(17, 28, t)) : P.at(s), gy = H.groundY(foot, t, D), at = [foot[0], gy, foot[2]], yaw = t < 28 ? mixN(yawTo(START, P.at(0)), P.yaw(0), smooth(18, 27, t)) : t < 44 ? P.yaw(s) : mixN(P.yaw(L), PI - 0.35, smooth(45, 52, t));
      const light = 1 - clamp(w, 0, 1), bob = Math.sin(t * 0.35);
      const HEAVY = [H.OVER, H.OVER, Object.assign({}, H.OVER, { sink: 2.2, fold: 0.05 }), Object.assign({}, H.OVER, { sink: 3.6, fold: 0.1, nod: 0.1 }), Object.assign({}, H.OVER, { sink: 5.2, fold: 0.16, nod: 0.2, fr: [-3, 3.6], fl: [3, 3.6] })];
      const TOE = { lift: 2.4 + 0.5 * bob, fr: [-0.5, 0.6, 2.2], fl: [0.6, 0.6, 2.2], fold: -0.08, aR: [3.0, 0.14], aL: [0.35, 0.85 + 0.1 * bob], nod: -0.1, turn: -0.1 };
      const ph = s * 1.5, RUN = { air: 1, lift: 3.2 + 1.2 * Math.sin(ph * 2), legR: 0.95 * Math.sin(ph), legL: -0.95 * Math.sin(ph), kneeR: 0.35 + 0.35 * Math.cos(ph), kneeL: 0.35 - 0.35 * Math.cos(ph), fold: 0.3, aR: [3.05, 0.1], aL: [-0.5, 0.5], nod: -0.35 };
      const walk = t > 17 && t < 28 ? { legR: 0, fr: [3.5 * Math.sin(t * 0.8), 2.4, Math.max(0, 1.6 * Math.cos(t * 0.8))], fl: [-3.5 * Math.sin(t * 0.8), 2.4, Math.max(0, -1.6 * Math.cos(t * 0.8))] } : {};
      let pose = t < 28 ? H.mixPose(Object.assign({}, H.OVER, { sink: 2.6 }, walk), RUN, smooth(25, 28, t)) : on1 ? RUN : t < A[0] ? H.mixPose(RUN, TOE, smooth(43, 47, t)) : H.keys(t, [[A[0], TOE], [A[0] + 3, HEAVY[1], 'o'], [A[1], HEAVY[1]], [A[1] + 3, HEAVY[2], 'o'], [A[2], HEAVY[2]], [A[2] + 3, HEAVY[3], 'o'], [A[3], HEAVY[3]], [A[3] + 3, HEAVY[4], 'o'], [112, HEAVY[4]], [126, Object.assign({}, H.OVER, { fold: -0.1 })]]);
      if (on1) pose.air = 1;
      const one = t > 27 && t < A[0] + 1, tip = { aR: 0.5 * bob, aL: 0.6 + 0.4 * bob, legR: 0.3 * bob, legL: -0.2 * bob, nod: 0.2 };
      const body = (g, p, y, q, load) => (load ? H.carry(g, 'hero', p, y, Object.assign({ strain: 0.12 + 0.2 * w }, q), 'golem', 0, { keep: one ? 'L' : null, look: one ? tip : {}, palm: 0 }) : H.man(g, 'hero', p, y, q));
      if (on1) for (const [back, h, a] of [[-0.55, -0.45, 0.7], [0.3, 0.9, 0.4]]) lateOf(c, h, a, g => body(g, add(at, mul(P.dir(s), back)), yaw, pose, true));
      body(c, at, yaw, pose, true);
      // the four images they left behind, each with one weight on its back
      for (let i = 0; i < 4; i++) {
        const e = t - (A[i] - took[i]), q = e < 0 ? from[i] : sOf(i); if (t < 28 || s < from[i] + 0.5 && on1 || t >= A[i] - 0.5) continue;
        const a = on1 ? smooth(0.5, 1.6, s - from[i]) : 1, p = P.at(q), d = P.dir(q), run2 = Object.assign({}, RUN, { legR: 0.95 * Math.sin(q * 1.5), legL: -0.95 * Math.sin(q * 1.5), kneeR: 0.35 + 0.35 * Math.cos(q * 1.5), kneeL: 0.35 - 0.35 * Math.cos(q * 1.5), lift: 1, aR: [2.6, 0.25], aL: [2.6, 0.25], fold: 0.42 }), h = e < 0 ? -0.35 - 0.35 * smooth(44, 60, t) : mixN(-0.3, 0.9, smooth(0, 4, e));
        if (e > 0) R.road(c, P, Math.max(from[i], q - 2.8), q, t, { coming: smooth(0, 3, e) });
        lateOf(c, h, 0.9 * a, g => H.man(g, 'hero', p, P.yaw(q), run2));
        // its slab: carried flat above its head, tipping forward into a ram as it comes
        const tilt = smooth(0, 5, e), ax = norm(add(mul(UP, 1 - tilt), mul(d, tilt))), over = smooth(took[i] - 3.5, took[i], e);
        const pos = lerp(add(p, add(mul(d, 0.95 * tilt), [0, 2.32 - 1.15 * tilt, 0])), add(end, [0, 3.7, 0]), over);
        H.slab(c, pos, over > 0 ? norm(lerp(ax, UP, over)) : ax, 0.82, 0.12, a);
      }
      // the ones that have landed lie on the golem, pressing down, till the last shakes them all off
      for (let i = 0; i < 4; i++) { const e = t - A[i]; if (e < -0.5 || t > 106) continue; const br = smooth(99, 106, t); H.slab(c, add(at, [0, 3.12 + 0.27 * i - (pose.sink || 0) * PX, 0]), UP, 0.82 * (1 + 0.4 * br), 0.12 * (1 - 0.6 * br), 1 - br); }
      A.forEach((a, i) => { H.crown(c, [end[0], H.groundY([end[0] + 1.6, 0, end[2]], t, D) * 0.5, end[2]], 1.5 + 0.6 * i, 0.5 + 0.35 * i, a, t, { seed: 5 + i, life: i === 3 ? 34 : 16 }); H.clods(c, [end[0], 0.2, end[2]], 6 + 5 * i, a, t, { seed: 71 + i, up: 0.2 + 0.06 * i, out: 0.12 + 0.04 * i }); });
      // those who came after them
      const when = (i, x) => { const e = P.near([x, 0, 0]); if (from[i] > e) return null; const k = ((e - from[i]) / (L - from[i])) ** (1 / 1.7); return A[i] - took[i] + k * took[i]; };
      [[-3.0, 2.7, -0.2, 'zombie', 1], [-0.2, -2.6, -0.25, 'husk', 2], [2.4, 2.6, 0.1, 'zombie', 3], [1.2, -3.0, -0.5, 'skeleton', 5]].forEach(([x, z0, z1, kind, sd], j) => {
        const p0 = [x - 1.6, 0, z0], stop = [x, 0, z1], t1 = 58 + 2 * j, p = lerp(p0, stop, smooth(30, t1, t)), hits = [];
        const all = [0, 1, 2, 3].map(i => when(i, x)).filter(q => q != null);
        all.forEach((q, i) => { const last = i === all.length - 1, d = P.dir(P.near(stop)); hits.push([q, norm(add(d, [0, 0, (j % 2 ? -1 : 1) * (last ? 0.9 : 0.15)])), last ? 2.6 : 0.3, last ? 1.0 : 0, last]); H.smack(c, chest(stop), d, q, t, last ? 1.4 : 0.9); });
        H.foe(c, p, t < t1 ? yawTo(p0, add(stop, [1.2, 0, 0])) : 0.05, t, { kind, seed: sd, walk: t < t1 && t > 30, hits, swings: j === 2 ? [62] : [] });
      });
    },
  });

  // ---------------------------------------------------------------- 2. Redshift and Shade: the images hold still, their shadows don't
  const ROAD2 = R.mkPath([[-7, 0, -2.5], [-3.6, 0, -1.6], [0, 0, -1.3], [3.8, 0, -1.6], [7.2, 0, -2.4]]);
  const HIGH = S.SUN(-PI / 2 - 0.32, 0.72);
  scene({
    id: 'pose', name: 'Hold That Pose', kind: 'Redshift and Shade', length: 156, night: false,
    cam: { target: [-0.5, 0.7, 0.2], yaw: LOOK + 0.12, pitch: 0.52, dist: 10.5 },
    about: 'Late images never fight. They only do what Redshift did. But each one throws a real shadow, and a shadow is something Shade can use. One touch on the nearest, and it goes hand to hand down the whole road. The images hold their pose. Their shadows don\'t.',
    beats: [[0, 'Noon, and Redshift runs'], [22, 'The foes do what they always do: swing at the nearest image'], [46, 'Every image has a shadow. Shade touches the first one'], [60, 'Hand to hand, down the line'], [84, 'The images hold still. Their shadows wind up'], [94, 'From behind, one after another'], [124, 'Then Redshift\'s light comes home']],
    build: ['Each image within Shade\'s reach of the last counts as one more shadow of Shade\'s own, for one strike', 'One shadow of Shade\'s is spent, however many images there are', 'The strike is Underhand\'s, from behind whoever stands nearest that image', 'When the light goes home it takes the shadows with it, and throws out anyone hiding in them'],
    stage(c) { R.tree(c, -9, -8, 4); R.tree(c, 9, -10, 5, 1.2); R.tree(c, 1.5, -12, 4.4); },
    draw(c, t) {
      const P = ROAD2, L = P.len, L0 = HIGH, run = R.makeRun({ path: P, t0: 2, t1: 17, n: 5, gap: 2.75, arr: 126, v: 1.5 });
      const spots = run.starts, touchAt = i => 58 + 6.5 * i, hitAt = i => 94 + 5.5 * i, shut = t < 126 ? 1 : 1 - smooth(126, 129, t);
      const FIGHT0 = { raiseR: 2.9, raiseL: 0.9, spreadR: 0.35, spreadL: 0.6, lean: -0.25, legR: -0.35, legL: 0.45 }, FIGHT1 = { raiseR: 1.15, raiseL: -0.5, spreadR: 0.1, spreadL: 0.4, lean: 0.75, legR: 0.7, legL: -0.6 };
      const fall = S.falls(L0, ZERO)[0], me = [-7.0, 0, 1.3], my = 0.0;
      // Shade, and the arm that gets there first
      const pose = u => S.play(u, [[0, S.REST], [38, S.REST], [46, S.LOW], [56, S.REACH], [82, S.REACH], [90, { ...S.SNAP, raiseR: 2.6 }], [94, S.SNAP], [122, S.SNAP], [136, S.REST]]);
      shadeAt(c, me, my, t, pose, L0);
      const palm = i => add(P.at(spots[i]), mul(fall, 1.15)), arm = smooth(46, 58, t) * (1 - smooth(116, 124, t));
      S.reach(c, add(me, [0.35, 0, 0.35]), palm(0), arm, { bow: 0.35, size: 1.5, w: 0.34 });
      // the images, and what their shadows get up to
      spots.forEach((x, i) => {
        if (t < 17 && run.S(t) < x + 1) return;
        const p = P.at(x), yaw = P.yaw(x), still = R.stride(x, 0.95, P.turn(x)), hot = smooth(touchAt(i) - 1, touchAt(i) + 3, t) * shut;
        if (t < 126) {
          if (hot < 0.02) S.plain(c, 'hero', p, yaw, still, L0, { a: 0.75 });
          else {
            // it turns round to look at whoever is swinging, winds up, and hits
            const h = hitAt(i), q = S.play(t, [[touchAt(i), still], [touchAt(i) + 6, S.REST], [h - 9, { ...S.REST, raiseR: 0.6 }], [h - 3, FIGHT0], [h + 1, FIGHT1], [h + 14, FIGHT1], [h + 22, still]]), k = smooth(touchAt(i) + 1, touchAt(i) + 8, t) * (1 - smooth(h + 14, h + 22, t));
            S.own(c, 'hero', p, mixN(yaw, 0.35, k), q, L0, { a: hot });
            if (i < spots.length - 1) S.reach(c, add(palm(i), mul(fall, 0.35)), add(palm(i + 1), [-0.2, 0, 0]), smooth(touchAt(i) + 1, touchAt(i + 1), t) * (1 - smooth(82, 90, t)), { bow: -0.5, size: 1.2, w: 0.2 });
            const up = between(t, h - 9, h - 2, h + 7, h + 13), over = smooth(h - 2, h + 1, t);
            S.riser(c, add(p, [0.55, 0, 2.75]), [-0.1, 0, -1], up, 0.18 + 0.75 * over, 1.35, { stand: 1.45, open: 0.7 - 0.5 * over });
          }
        }
      });
      run.draw(c, t);
      // whoever was swinging at them
      spots.forEach((x, i) => {
        const p = P.at(x), kind = i === 2 ? 'skeleton' : 'zombie', stop = add(p, [0.35, 0, 1.5]), from = add(stop, [1.4 - 0.7 * i, 0, 3.0 + 0.5 * (i % 2)]), t0 = 16 + 2 * i, t1 = 40 + 3 * i, h = hitAt(i);
        const sw = [t1 + 6, t1 + 22, t1 + 38].filter(q => q < h - 6), pose2 = u => { const a = sw.reduce((m, q) => Math.max(m, u < q ? smooth(q - 7, q - 1, u) : 1 - smooth(q, q + 4, u)), 0), b = sw.reduce((m, q) => Math.max(m, fade(u - q, 7, 1, 5)), 0); return kind === 'skeleton' ? { raiseL: 1.5, raiseR: 1.1 + 0.4 * a } : { raiseR: 1.45 + 1.1 * a - 0.7 * b, raiseL: 1.4 + 1.0 * a - 0.7 * b, lean: 0.3 * b - 0.1 * a }; };
        const at = u => lerp(from, stop, smooth(t0, t1, u));
        S.foe(c, at(t), yawTo(from, stop) * (1 - smooth(t1 - 6, t1, t)) + (-PI / 2 - 0.15) * smooth(t1 - 6, t1, t), t, L0, { kind, seed: i, walk: u => (u > t0 && u < t1 ? 1 : 0), path: at, pose: pose2, hits: [[h, 2.5, true, 0.5]], dir: norm([0.12, 0, -1]) });
        S.answer(c, add(stop, [0, 1.25, 0.25]), [0, 0, -1], h, t, 1.15, i + 2);
      });
    },
  });

  // ---------------------------------------------------------------- 3. Redshift and Overgrowth: foes see it as it was
  const LINE3 = R.mkPath([[-5.2, 0, -3.3], [-2.2, 0, -2.0], [0.4, 0, 0.0], [2.2, 0, 2.6]]), ROAD3 = R.mkPath([[-6.6, 0, -3.2], [-3.2, 0, -1.7], [-0.75, 0, 0.35], [1.0, 0, 2.9], [1.5, 0, 4.0]]);
  const HEDGE3 = G.mkHedge(G.mkPath([[-5.0, 0, -3.9], [-2.0, 0, -2.6], [0.7, 0, -0.4], [2.6, 0, 2.4]]), { seed: 5, per: 1.9, h: 2.1 });
  scene({
    id: 'late', name: 'Before You Know It', kind: 'Redshift and Overgrowth', length: 176, night: false,
    cam: { target: [0.2, 1.1, 0], yaw: LOOK + 0.05, pitch: 0.36, dist: 11 },
    options: [{ key: 'eyes', label: 'Seen by', values: [['friend', 'You and your friends'], ['foe', 'Everybody else']] }],
    about: 'Redshift\'s light runs late, and so does the light off whatever they run close to. Overgrowth plants a row of seeds and Redshift runs along it. From then on a foe sees two seed leaves in the grass, because that is what was there when Redshift went by. It has been a hedge for five seconds. They find it with their faces. Then the light catches up.',
    beats: [[0, 'Overgrowth plants a hedge'], [16, 'Seed leaves. That\'s all there is to see yet'], [22, 'Redshift runs close along the row'], [40, 'It goes on growing. Its light doesn\'t'], [62, 'To a foe there\'s nothing here but seed leaves'], [74, 'And yet'], [122, 'The light catches up'], [146, 'And Overgrowth picks it']],
    beatsFor(o) { return o.eyes === 'foe' ? this.beats : this.beats.map(b => (b[0] === 40 ? [40, 'It goes on growing. Friends see it as it is: teal, still on its way'] : b)); },
    build: ['Any plant within 3 blocks of the road is late: foes are sent the age it was when the runner passed', 'It really is there. It holds, pricks and stops arrows at its true age', 'It ends when the runner\'s light comes home, or after 10 seconds', 'Seed leaves always show, with a red edge to them. Anyone who knows the trick can see it\'s there'],
    stage(c) { R.tree(c, -9, -9, 4); R.tree(c, 9, -9, 5, 1.2); R.tree(c, 0.5, -13, 4.6); },
    draw(c, t) {
      const HD = HEDGE3, HP = HD.HP, arr = 122, run = R.makeRun({ path: ROAD3, t0: 20, t1: 36, n: 4, gap: 2.5, arr, v: 0.62 }), foeEyes = this.opt.eyes === 'foe';
      // when the light that saw each stretch goes by it
      const shown = HD.canes.map(q => { const s = clamp(ROAD3.near(q.root), run.starts[0] + 0.1, ROAD3.len); let e = 0; while (run.go(e) < s - run.starts[0] && e < 60) e += 0.1; return arr + e; });
      const born = q => 9 + 0.7 * q.s, age = q => G.aged(t, born(q), 1.9), seen = i => t >= shown[i], pick = 150, die = smooth(pick + 3, pick + 16, t);
      HD.canes.forEach((q, i) => {
        const k = smooth(born(q), born(q) + 7, t) * (seen(i) ? 1 - smooth(shown[i], shown[i] + 3, t) : 1);
        if (t < pick) G.seedling(c, add(q.root, [0.05, 0, 0.1]), k, q.seed, 1.75);
        // the tell: the leaves are redder than they should be
        if (c.soft() && t > 34 && !seen(i)) c.disc(add(q.root, [0.05, 0.03, 0.1]), UP, 0.34, R.RED_D, 0.42 * k, 0);
      });
      const part = i => q => (seen(HD.canes.indexOf(q)) === i ? age(q) : 0);
      if (!foeEyes && t > 30) see(c, 0.3 * smooth(30, 44, t), col => mixc(mul(col, 1.3), R.TEAL, 0.6), g => G.hedge(g, HD, { age: part(false) }));
      if (t >= arr && die < 1) G.hedge(c, HD, { age: part(true), dead: die });
      // it arrives: magenta, stretch by stretch
      if (!c.solid()) HD.canes.forEach((q, i) => { const e = t - shown[i]; if (e < 0 || e > 9) return; const m = q.P.at(q.P.len * 0.4), k = (1 - e / 9) ** 1.5; if (c.glow()) { c.glowAt(m, 1.0, R.HOT, 0.34 * k); c.glowAt(add(m, [0, -0.5, 0]), 1.3, R.TEAL, 0.22 * k); } else see(c, 0.5 * k, () => mixc(R.HOT, [1, 1, 1], 0.25), g => G.hedge(g, { HP, canes: [q], seed: 1 }, { age: () => 3 })); });
      if (t >= pick) { G.volley(c, HD, norm([1, 0, -0.35]), pick, t, { n: 60, fan: 0.5 }); for (let i = 0; i < HD.canes.length; i += 2) G.puff(c, HD.canes[i].P.at(2.4), pick, t, { seed: i + 2, n: 9, out: 1.5 }); }
      // Overgrowth: the sow, a wait, and the pick
      const W = [-3.4, 0, 1.5], A = [[0, G.SOW0], [5, G.SOW1], [14, G.SOW1], [26, G.STAND], [138, G.STAND], [145, G.PICK0], [148, G.PICK0], [152, G.PICK1], [166, G.PICK1], [174, G.STAND]];
      G.hero(c, W, -0.35, G.acts(t, A), { rings: 6, kind: 'grower' });
      if (c.solid() && t > 3 && t < 16) HD.canes.forEach((q, i) => { const a = 4 + i * 0.35, k = clamp((t - a) / (born(q) - a + 1), 0, 1); if (k <= 0 || k >= 1) return; const p = lerp([-2.9, 1.0, 1.3], q.root, k); c.box([p[0], p[1] + 1.4 * Math.sin(PI * k) * (1 - 0.4 * k), p[2]], 0.05, 0.035, 0.035, t, i, 0, G.BARK, 1); });
      run.draw(c, t, { a: 1 - 0.55 * between(t, 40, 56, arr - 4, arr) });
      // the ones who came for Redshift's images
      const F = [[5.6, -2.9, -2.15, -3.0, 'zombie', 74, 1], [6.6, -1.2, 0.35, -1.35, 'zombie', 80, 2], [6.8, 1.0, 1.95, 0.35, 'zombie', 86, 4], [7.4, 2.6, 3.0, 1.75, 'zombie', 95, 6]];
      F.forEach(([x0, z0, x1, z1, kind, t1, sd]) => {
        const a = [x0 + 0.6, 0, z0], b = [x1 + 0.15, 0, z1], stuck = smooth(t1, t1 + 3, t), tug = Math.sin(t * 0.7 + sd) * stuck, hit = pick + 2.5 + 0.4 * dist(b, HP.at(HP.len / 2)) * 0.6;
        const D = norm([1, 0, -0.35]);
        G.foe(c, lerp(a, b, clamp((t - 46) / (t1 - 46), 0, 1)), yawTo(a, b), t, { seed: sd, walk: t > 46 && t < t1 ? 0.5 : 0, hits: [[t1, -0.22, false], [t1 + 17, 0.12, false], [hit, 3.0, true]].map(h => (h[2] ? h : [h[0], 0, false])), dir: D, lift: 0.9, pose: t > t1 && t < hit ? { raiseR: 1.0 + 1.2 * stuck + 0.4 * tug, raiseL: 1.2 + 0.7 * stuck - 0.5 * tug, spreadR: 0.8 * stuck, spreadL: 0.7 * stuck, lean: 0.12 * tug - 0.12, legR: 0.35 * tug, legL: -0.3 * tug, headPitch: -0.2 } : {} });
        K.chips(c, add(b, [-0.3, 1.2, 0]), [1, 0.3, 0], t1, t, G.LEAF, 7, sd);
      });
      // an arrow that stops in the empty air
      const AR = [7.6, 0, 4.4]; G.foe(c, AR, yawTo(AR, W), t, { kind: 'skeleton', pose: { raiseL: 1.5, raiseR: 1.2 + 0.3 * smooth(88, 100, t) }, hits: [[pick + 12, 1.8, true]], dir: norm([1, 0, -0.2]) });
      const hedgeAt = [2.35, 1.25, 1.95]; G.shot(c, [7.0, 1.5, 4.1], hedgeAt, 102, 108, t, pick + 3); K.chips(c, hedgeAt, [1, 0.3, 0.4], 108, t, G.LEAF, 7, 9);
      if (t >= pick) F.forEach(([, , x1, z1], j) => K.chips(c, add([x1, 1.2, z1], ZERO), [1, 0.4, 0], pick + 2, t, G.PINK_L, 6, 30 + j));
    },
  });

  // ---------------------------------------------------------------- 4. Redshift and Entropy: one print on the runner is on every image
  const ROAD4 = R.mkPath([[-7.4, 0, 0.5], [-3.6, 0, 0.0], [1, 0, -0.1], [5, 0, 0.1], [8.2, 0, 0.3]]);
  scene({
    id: 'stripped', name: 'Stripped', kind: 'Redshift and Entropy', length: 150, night: false,
    cam: { target: [0.1, 0.9, 0.2], yaw: LOOK + 0.12, pitch: 0.3, dist: 10.6 },
    about: 'Entropy lays a hand on Redshift\'s back, and Redshift goes. Every image they leave behind has the same print on it. When the light comes home, each one that goes through a soldier ages one more piece of them: sword, helmet, legs, chest. The last one knocks, and what is old breaks at a knock.',
    beats: [[0, 'Entropy lays a hand on Redshift\'s back'], [14, 'Redshift runs. Every image wears the print'], [34, 'Four soldiers step into the road after them'], [72, 'The light comes home, and the rot comes with it'], [82, 'Sword. Helmet. Legs'], [94, 'And the last one breaks the lot'], [128, 'Entropy only ever touched a friend']],
    build: ['The print does the runner no harm. It is spent when their light comes home', 'Each image that goes through a foe is one touch of Entropy\'s, on the next piece they wear', 'The last image\'s knock is Redshift\'s own, and counts as a hit for Entropy\'s rule', 'A shield takes the print for whoever is behind it. Gold and wax don\'t age'],
    stage(c) { R.tree(c, -9, -8, 4); R.tree(c, 9.5, -9, 5, 1.2); R.tree(c, 1.5, -12, 4.4); },
    draw(c, t) {
      const P = ROAD4, L = P.len, arr = 72, run = R.makeRun({ path: P, t0: 14, t1: 28, n: 4, gap: 3.6, arr, v: 0.42 });
      // four images close together at the start of the road, so that all four go through everybody
      const starts = [1.2, 3.2, 5.2, 7.2]; run.starts.length = 0; run.starts.push(...starts); run.homes.length = 0; run.homes.push(...run.times(L));
      run.draw(c, t);
      // the print: on the runner, and on the back of every image
      const hand = (p, d, k, big) => { const at = add(p, add(mul(d, -0.2), [0, 1.18, 0])); E.print(c, at, mul(d, -1), UP, 6, t, { col: E.VERD, size: 1.5 * big }); if (c.glow()) c.glowAt(at, 0.42 * big, E.VERD, 0.5 * k); if (c.soft()) c.disc(add(at, mul(d, -0.03)), mul(d, -1), 0.3 * big, E.VERD_D, 0.55 * k, 0); };
      if (t >= 6 && t < 14) hand(add(P.at(0), [0.02, -0.12, 0]), P.dir(0), 1, 1); else if (t >= 14 && t < 28) hand(P.at(run.S(t)), P.dir(run.S(t)), 1, 1);
      starts.forEach(x => { const s = t < arr ? x : x + run.go(t - arr); if (run.S(t) < x + 1 || s >= L - 0.4) return; hand(add(P.at(s), mul(P.dir(s), 0.1)), P.dir(s), 1, 1.25);
        // and what comes off it on the way
        if (t > arr && c.solid()) for (let i = 0; i < 9; i++) { const q = { h1: hash(60 + i, Math.floor(t) + i), h2: hash(61, i), h3: hash(62, i) }, b = s - 0.35 - 1.6 * ((i / 9 + t * 0.09) % 1); if (b > x - 0.3) E.flake(c, { p: add(P.at(b), [0, 0.35 + 1.2 * q.h2, (q.h3 - 0.5) * 0.6]), spin: t * 0.4 + i, down: -1 }, 0.05, i % 3 ? E.VERD : E.RUST, q); } });
      // Entropy, who hardly moves
      const back = add(P.at(0), [-0.26, 1.02, 0.02]), EP = [-8.25, 0, 0.62], palm = Object.assign({}, E.READY, { toR: [0.62, 1.1, -0.06], kR: 1, lean: 0.12 });
      E.person(c, E.me({ at: EP, yaw: 0, idle: true, keys: [[0, E.REST], [5, palm], [13, palm], [20, Object.assign({}, E.READY, { raiseR: 1.2, bendR: 0.5 })], [44, E.REST], [126, E.REST], [136, Object.assign({}, E.READY, { raiseR: 1.0, raiseL: 1.0, bendR: 1.5, bendL: 1.5, headPitch: 0.25 })]] }, 10, u => 5 - 2 * smooth(5, 12, u) + 3 * smooth(110, 134, u)), t);
      // the soldiers
      [[8.6, 1], [10.4, 2], [12.2, 3], [14.0, 4]].forEach(([s, sd], i) => {
        const T = run.times(s), stop = P.at(s), side = i % 2 ? 1 : -1, from = add(stop, [-1.2, 0, side * 2.6]), last = T[3], f = P.dir(s), yaw = P.yaw(s);
        const what = ['hold', 'head', 'legs', 'chest'], touches = what.map((w, j) => E.laid(w, T[j], 0.17, { max: 0.62, print: false }));
        const gone = {}; what.forEach((w, j) => { gone[w] = { t: last + 0.6 * j, from: [0, 1.1, 0], dir: [f[0], 0.35, side * 0.25 * (j % 2 ? 1 : -1)], speed: 0.09, sweep: 60 }; });
        const HOLD = Object.assign({}, E.READY, { raiseR: 1.0, bendR: 0.9, item: 0.4 }), jolt = Object.assign({}, HOLD, { lean: 0.22, headPitch: 0.3 }), keys = [[0, HOLD], [T[0], HOLD]];
        for (const x of T.slice(0, 3)) keys.push([x + 1.5, jolt], [x + 4, HOLD]); keys.push([last, HOLD], [last + 4, E.FLINCH], [last + 13, E.KNEES], [last + 40, E.KNEES]);
        E.person(c, { kind: 'guard', seed: sd, idle: t < last, step: true, armour: E.FULL, hold: 'sword', touches, gone, hurt: [last], turn: [[0, yawTo(from, stop)], [44 + 2 * i, yawTo(from, stop)], [52 + 2 * i, yaw]], path: [[0, from], [30 + 2 * i, from], [50 + 2 * i, stop], [last, stop], [last + 9, add(stop, mul(f, 0.7))]], keys }, t);
        T.forEach((x, j) => { E.knock(c, add(stop, [-0.25, [1.0, 1.7, 0.5, 1.2][j], 0.1]), mul(f, -1), x, t, j === 3 ? 1.3 : 0.55, 20 + i * 4 + j); });
        E.skirt(c, add(stop, mul(f, 0.5)), last + 4, t, 1.1, 16, E.RUST, 40 + i);
        E.home(c, add(stop, [0, 0.7, 0]), () => add(EP, [0.4, 1.0, 0.3]), last + 14, t, 7, 70 + i, 0.4);
      });
    },
  });

  // ---------------------------------------------------------------- 5. Heavyweight and Shade: the shadow lands first
  const NOON5 = S.SUN(-PI / 2 - 0.35, 1.12);
  /** Any solid thing's shadow as Shade's ink, put down round `to`, k times as big. */
  function inkOf(c, draw, L, from, to, k, o = {}) {
    if (!c.soft()) return;
    const polys = S.boxesOf(draw).map(([at, h, M]) => S.hull(S.corners(at, h, M).map(p => { const q = S.cast(L, [p[0], Math.max(0, p[1]), p[2]]); return [(q[0] - from[0]) * k, (q[1] - from[2]) * k]; })));
    S.ink(c, S.rows(polys, 0.08), (u, v) => [to[0] + u, 0.024, to[2] + v], Object.assign({ deep: (u, v) => 0.8 * (1 - smooth(0, 1.7 * k, Math.hypot(u, v))), w: 0.07, rim: 1 }, o));
  }
  scene({
    id: 'lookup', name: 'Look Up', kind: 'Heavyweight and Shade', length: 150, night: false, ground: false,
    cam: { target: [-0.6, 2.1, 0.2], yaw: LOOK + 0.24, pitch: 0.36, dist: 12 },
    about: 'A Heavyweight with a golem overhead makes a great patch of shade, even at noon, and Shade can use all of it. When the golem is thrown, its shadow gets there first. It slides over the grass, stops under the foes\' feet, and hands come up out of it and hold them still. They have about a second to look up.',
    beats: [[0, 'Noon. A golem overhead makes a lot of shade'], [18, 'Shade takes hold of it'], [36, 'Heavyweight winds up'], [48, 'It\'s thrown, and its shadow goes on ahead'], [62, 'The shadow lands first'], [68, 'Hands. Nobody\'s going anywhere'], [78, 'Look up'], [92, 'There it is']],
    build: ['Anything a Heavyweight holds overhead casts a shadow of its own size that is dark enough for Shade, at any hour with a sky', 'The shadow goes to where the throw will land, which the server knows when it is let go. It is the throw\'s warning too', 'It holds whoever it covers until the thing lands: about a second, and never longer than the flight', 'A light set down inside it, or a step out of it before the hands close, beats it'],
    stage(c) { H.stageGround(c, [-10, 9, -6, 7]); H.tree(c, -8.5, -9, 4); H.tree(c, 8.5, -10, 5, 1.2); H.tree(c, 0.5, -13, 4.6); },
    follow(t) { return H.jolt(t, [[92, 2.4]]); },
    draw(c, t) {
      const TO = [2.9, 0, 0.2], HIT = 92, GO = 48, L0 = NOON5, D = [H.dent(TO[0], TO[2], 3.1, 1.5, HIT, { lip: 0.4 })];
      H.terrain(c, t, [-10, 9, -6, 7], D);
      // Heavyweight
      const at = [-4.9, 0, -0.6], yaw = yawTo(at, TO), BACK = Object.assign({}, H.OVER, { sink: 4.2, fold: -0.34, fr: [-5, 3], fl: [3.5, 3], nod: 0.1 }), THROW = { sink: 1.8, fr: [-4.5, 2.6], fl: [5, 2.6], fold: 0.62, aR: [1.7, 0.1], aL: [1.7, 0.1], nod: -0.45 };
      const ps = u => H.keys(u, [[0, H.OVER], [30, H.OVER], [42, BACK, 's'], [46, BACK], [GO + 1, THROW, 'swing'], [62, THROW], [78, Object.assign({}, H.READY, { nod: -0.3 })]]);
      const q = ps(t); q.strain = 0.3 * (1 - smooth(GO, GO + 8, t));
      const held = t < GO; let G0;
      if (held) G0 = H.carry(c, 'hero', at, yaw, q, 'golem', 0, { palm: 0 }).load; else { const b = H.bones('hero', at, yaw, ps(GO - 0.5)); G0 = H.seat(b, 'golem', 0); H.man(c, 'hero', at, yaw, q); }
      // the golem on its way: high, slow, and turning over
      const k = clamp((t - GO) / (HIT - GO), 0, 1), dir = norm(sub(TO, at)), top = 5.4;
      if (!held && t < HIT) { const p = lerp(G0.at, [TO[0], 0.55, TO[2]], k), h = p[1] + 4 * top * k * (1 - k); H.thing(c, 'golem', [p[0], h, p[2]], H.tumbling(G0.M, dir, 1.0 * TAU * smooth(0, 1, k))); }
      if (t >= HIT) H.thing(c, 'golem', [TO[0], H.groundY(TO, t, D) + 0.42, TO[2]], G0.M);
      // its shadow, which is Shade's from tick 26 and gets there long before it does
      const own = smooth(26, 31, t), slide = smooth(GO + 1, GO + 13, t), home0 = (() => { const s = S.cast(L0, G0.at); return [s[0], 0, s[1]]; })(), spot = lerp(home0, TO, slide), big = 1.12 + 0.62 * slide;
      const shape = g => H.golem(g, G0.at, G0.M);
      if (own < 1) S.shades(c, S.boxesOf(shape), L0, 0.5 * (1 - own));
      if (own > 0 && t < HIT + 1) {
        for (let i = 3; i > 0 && slide > 0.01 && slide < 0.99; i--) inkOf(c, shape, L0, home0, lerp(home0, TO, smooth(GO + 1, GO + 13, t - 1.3 * i)), big * 0.95, { a: 0.22, rim: 0 });
        inkOf(c, shape, L0, home0, spot, big, { a: own });
      }
      // Shade: a hand into it, then the hand closes
      const sp = [-6.9, 0, 1.9], pose = u => S.play(u, [[0, S.REST], [16, S.LOW], [25, S.REACH], [50, S.REACH], [60, { ...S.REACH, raiseR: 1.7, lean: 0.35 }], [68, S.SNAP], [90, S.SNAP], [108, S.REST]]);
      shadeAt(c, sp, yawTo(sp, TO), t, pose, L0); S.reach(c, add(sp, [0.3, 0, 0.1]), add(home0, [-0.7, 0, 0.35]), smooth(17, 26, t) * (1 - smooth(GO + 1, GO + 7, t)), { bow: 0.25, size: 1.3, w: 0.3 });
      // who it lands on
      [[1.6, -0.55, 'zombie', 1], [2.7, 0.95, 'zombie', 2], [3.8, -0.35, 'skeleton', 3], [4.3, 1.0, 'zombie', 4], [2.8, -1.1, 'zombie', 6]].forEach(([x, z, kind, sd], i) => {
        const from = [x + 4.6, 0, z * 1.7 + 0.2], stop = [x, 0, z], t0 = 4 + 2 * i, t1 = 60 + i, pathOf = u => lerp(from, stop, clamp((u - t0) / (t1 - t0), 0, 1)), stuck = smooth(68 + i, 73 + i, t), look = smooth(76 + i, 82 + i, t), tug = Math.sin(t * 0.8 + sd * 2) * stuck * (1 - look);
        const out = norm([x - TO[0], 0, z - TO[2]]);
        S.foe(c, pathOf(t), yawTo(from, stop), t, L0, { kind, seed: sd, walk: u => (u > t0 && u < t1 ? 1 : 0), path: pathOf, pose: () => ({ raiseR: 1.4 - 1.0 * look + 0.4 * tug, raiseL: 1.35 - 1.0 * look - 0.4 * tug, spreadR: 0.35 * look, spreadL: 0.35 * look, lean: 0.16 * tug - 0.2 * look, headPitch: -1.0 * look }), hits: [[HIT, 2.9, true, 1.0]], dir: out });
        // the hand: up beside the legs, over, and shut
        const up = smooth(65 + i, 72 + i, t) * (1 - smooth(HIT - 1, HIT + 2, t)), d = norm([-0.35 * Math.cos(sd), 0, -1]);
        S.riser(c, add(stop, mul(d, -0.62)), d, up, 0.15 + 0.7 * smooth(70 + i, 74 + i, t), 1.0, { open: 0.75 - 0.4 * smooth(70 + i, 74 + i, t) });
      });
      H.crown(c, [TO[0], 0, TO[2]], 3.0, 1.9, HIT, t, { seed: 4, life: 40 }); H.clods(c, [TO[0], 0.2, TO[2]], 34, HIT, t, { seed: 19, up: 0.4, out: 0.24 }); H.smack(c, [TO[0], 0.6, TO[2]], UP, HIT, t, 2.2);
    },
  });

  // ---------------------------------------------------------------- 6. Heavyweight and Overgrowth: the load that grows
  scene({
    id: 'growing', name: 'Growing on Me', kind: 'Heavyweight and Overgrowth', length: 200, night: false, ground: false,
    cam: { target: [0.9, 1.9, 0], yaw: LOOK + 0.12, pitch: 0.27, dist: 11.8 },
    about: 'What you lift, you weigh, and a plant goes on growing while it\'s carried. Overgrowth drops a seed in a clod of earth on a Heavyweight\'s shoulder. It weighs one. Then two. Every step sinks deeper than the last, until there\'s a whole tree up there in blossom, and four weights to swing it with. Thrown, it takes root where it lands.',
    beats: [[0, 'Overgrowth drops a seed on Heavyweight\'s shoulder'], [16, 'A sprout. It weighs one'], [44, 'Two'], [70, 'Three, and every step goes deeper'], [92, 'Four. That\'s a tree'], [106, 'Heavyweight takes it by the trunk'], [112, 'And goes round'], [132, 'Lets go'], [152, 'It takes root where it lands'], [164, 'And mends whoever is under it']],
    build: ['A plant that is carried goes on growing at its own pace, and its weight goes up with its age: 1, 2, 3 (a grown tree now), then 4 in blossom', 'The swing is Swing\'s, with the tree\'s own reach: four blocks', 'It lands as a planted tree of the same age, and counts as one of Overgrowth\'s own', 'An enemy\'s tree won\'t be stolen: its roots take hold of whoever lifts it, and it grows twice as fast'],
    stage(c) { H.stageGround(c, [-10, 12, -6, 6]); H.tree(c, -9, -9, 4); H.tree(c, 11, -9, 5, 1.2); H.tree(c, 1.5, -13, 4.6); },
    follow(t) { return H.jolt(t, [[152, 1.5]]); },
    draw(c, t) {
      const W = H.trudge([-5.2, 0, 0.2], [1, 0, 0], 8, 0.74, 9.4, 24, 2), age = 0.3 * smooth(13, 26, t) + 2.1 * smooth(22, 100, t), LAND = [7.6, 0, 0.1], HIT = 152, GO = 132;
      const D = W.falls.map(([u, p], i) => H.dent(p[0], p[2], 0.6 + 0.045 * i, 0.06 + 0.024 * i, u, { lip: 0.05 })).concat([H.dent(W.end[0], W.end[2], 1.6, 0.12, 113, { lip: 0.08 }), H.dent(LAND[0], LAND[2], 1.6, 0.3, HIT, { lip: 0.35 })]);
      H.terrain(c, t, [-10, 12, -6, 6], D);
      const w = W.at(t), walking = t > 24 && t < W.t1, base0 = walking || t <= 24 ? w.p : W.end, y = H.groundY(base0, t, D) * 0.45, at = [base0[0], y, base0[2]], heavy = smooth(24, 98, t);
      // the turn: twice round, faster and faster
      const spin = u => PI + 3 * PI * clamp((u - 112) / (GO - 112), 0, 1) ** 1.45, turning = smooth(103, 111, t), yaw = t < 103 ? 0 : t < 112 ? PI * turning : t < GO ? spin(t) : 0;
      const CARRY = Object.assign({}, H.YOKE_L, { sink: 1.0 + 1.5 * heavy, fold: 0.08 + 0.14 * heavy, tilt: 0.1 + 0.08 * heavy }), SWING = { sink: 3, fr: [-3, 3.8], fl: [3, 3.8], fold: -0.34, aR: [1.5, 0.05], aL: [1.5, 0.05], nod: 0.1 }, DONE = { sink: 2, fr: [-3, 3], fl: [4, 3], fold: 0.45, aR: [1.8, 0.2], aL: [1.8, 0.2], nod: -0.4 };
      let pose = t < 103 ? (walking ? H.walkPose(CARRY, w) : CARRY) : H.keys(t, [[103, CARRY], [111, SWING, 's'], [GO, SWING], [GO + 3, DONE, 'o'], [150, DONE], [166, H.STAND]]);
      pose = Object.assign({}, pose, { strain: 0.35 * heavy * (1 - smooth(GO, GO + 10, t)) });
      if (t > 112 && t < GO) Object.assign(pose, { fr: [-3 * Math.cos(t), 3.6, 1.2 * Math.max(0, Math.sin(t * 1.1))], fl: [3 * Math.cos(t), 3.6, 1.2 * Math.max(0, -Math.sin(t * 1.1))] });
      // where the tree is held, and which way it stands: Y turns it round the holder, a is how far it is tipped away from upright
      const f = fwd(yaw), sh = add(at, [-0.06, 1.62 - (pose.sink || 0) * PX * 0.9, -0.44]), grip = add(at, add(mul(f, 0.72), [0, 1.12 - (pose.sink || 0) * PX * 0.7, 0]));
      const swingK = smooth(103, 111, t), fly = clamp((t - GO) / (HIT - GO), 0, 1);
      const Y = t < 112 ? PI : t < GO ? yaw : 0, a = t < 112 ? mixN(0.16 + 0.06 * Math.sin(t * 0.42) * heavy, 1.42, swingK) : t < GO ? 1.42 : mixN(1.42, TAU, fly);
      const M = mm(rotY(-Y), rotZ(-a)), rel = add(at, [0.72, 0.85, 0]), hold = t < GO ? lerp(sh, grip, swingK) : add(lerp(rel, LAND, fly), [0, 4 * 2.6 * fly * (1 - fly), 0]), low = 0.55 * swingK * (1 - fly);
      const X = p => add(hold, mv(M, sub(p, [0, low, 0]))), o = { h: 4.3, r: 0.36, crown: 1.75, seed: 6 };
      if (t < HIT) { if (t > 12) G.tree(c, ZERO, age, Object.assign({ X, noRoots: true }, o)); if (c.solid()) { const s = 0.24 + 0.1 * heavy; c.boxM(X([0, -0.12, 0]), [s, 0.2, s], M, rgb(0x73523a), 1); c.boxM(X([0, 0.08, 0]), [s * 1.02, 0.045, s * 1.02], M, rgb(0x5c8f3c), 1); } }
      else G.tree(c, LAND, age + 0.3 * smooth(HIT, HIT + 16, t), o);
      // Heavyweight, with hands on it
      if (t < 103) { pose.onL = X([0, 0.32, 0.12]); pose.kL = smooth(0, 6, t); } else if (t < GO) { pose.onL = lerp(sh, X([0, 0.75, 0.05]), swingK); pose.onR = X([0, 0.32, -0.05]); pose.kL = 1; pose.kR = swingK; }
      H.man(c, 'hero', at, yaw, pose);
      W.falls.forEach(([u, p], i) => { H.footfall(c, p, 1 + 0.42 * i, u, t); if (i > 3) H.clods(c, [p[0], 0.1, p[2]], 2 + i, u, t, { seed: 30 + i, up: 0.08 + 0.015 * i, out: 0.07 }); });
      // petals off it as it goes round
      if (t > 112 && t < 158) for (let i = 0; i < 44; i++) { const u = 112 + i * 0.5, e = t - u; if (e < 0 || e > 26 || u > GO + 1) continue; const an = spin(u), d = 3 + 1.8 * hash(80, i), p = [at[0] + Math.cos(an) * d - Math.sin(an) * 0.05 * e, 1.6 + 0.6 * hash(81, i) + 0.02 * e - 0.0035 * e * e, at[2] + Math.sin(an) * d + Math.cos(an) * 0.05 * e]; G.petal(c, p, 0.13, e * 0.3 + i, i, 1 - e / 27); }
      // Overgrowth: the seed, then well out of the way
      const OG = [-6.7, 0, 1.9]; G.hero(c, OG, -0.35, G.acts(t, [[0, G.SOW0], [5, G.SOW1], [12, G.SOW1], [26, G.STAND], [146, G.STAND], [156, G.SPREAD], [184, G.SPREAD], [196, G.STAND]]), { rings: 6, kind: 'grower' });
      if (c.solid() && t > 4 && t < 13) { const e = (t - 4) / 9, p = lerp([-6.2, 1.2, 1.7], add(sh, [0, 0.1, 0]), e); c.box([p[0], p[1] + 1.1 * Math.sin(PI * e), p[2]], 0.075, 0.055, 0.055, t, 0, 0, G.BARK, 1); }
      // the foes who thought that was a good moment
      const C = W.end; [[0.1, 3.3, 'zombie', 1], [0.8, 3.4, 'zombie', 2], [2.65, 3.6, 'husk', 3], [-0.95, 3.4, 'zombie', 4], [-2.1, 3.3, 'skeleton', 5]].forEach(([an, d, kind, sd], i) => {
        const p = [C[0] + Math.cos(an) * d, 0, C[2] + Math.sin(an) * d], from = [C[0] + Math.cos(an) * (d + 4), 0, C[2] + Math.sin(an) * (d + 3)]; let u = 112; const want = ((an - PI) % TAU + TAU) % TAU + PI; while (spin(u) < want && u < GO) u += 0.1;
        const tan = norm([-Math.sin(an) + 0.7 * Math.cos(an), 0, Math.cos(an) + 0.7 * Math.sin(an)]);
        H.foe(c, lerp(from, p, clamp((t - 58) / 48, 0, 1)), an + PI, t, { kind, seed: sd, walk: t > 58 && t < 106, hits: [[u, tan, 2.7, 1.3]] }); H.smack(c, chest(p), tan, u, t, 1.3); G.burst(c, chest(p), 5, u, t, { s: 0.12 });
      });
      // where it lands, and who was lying there
      G.soil(c, LAND, HIT, t, 16, 8); H.crown(c, [LAND[0], 0, LAND[2]], 1.3, 0.6, HIT, t, { seed: 9, life: 20 });
      const hurt = [6.0, 0, 1.5], better = smooth(168, 184, t); G.friendAt(c, hurt, -0.7, K.parts.redshift.mixPose({ raiseR: 0.5, raiseL: 0.9, spreadL: 0.2, lean: 0.75, legR: 1.2, legL: -0.7, headPitch: 0.35, low: 0.42 }, Object.assign({ low: 0 }, G.STAND, { raiseR: 1.2 * between(t, 184, 189, 194, 199) }), better));
      G.mend(c, [[7.3, 3.2, 0.5], [6.8, 3.0, 0.9], [7.9, 3.4, 0.8]], chest(hurt, 0.9), 160, 186, t); if (t > HIT) G.meadow(c, LAND, 0.6, 2.7, (d, i) => smooth(HIT + 4 + 5 * d, HIT + 14 + 6 * d, t), 7, 4);
    },
  });

  // ---------------------------------------------------------------- 7. Heavyweight and Entropy: a walk past an old fort
  const FORT = (() => {
    const s = 0.25, gate = E.built([-1.5, 0, -1.75], [9, 12, 3], s, (i, j, k) => (i < 2 || i > 6 || j > 9 ? 'stone' : k === 1 ? (j === 3 || j === 7 ? 'iron' : 'planks') : null));
    const wall = E.built([0.75, 0, -1.75], [14, 11, 3], s, (i, j, k) => (j === 10 && i % 4 > 1 ? null : 'bricks'));
    const tower = E.built([4.25, 0, -2.5], [9, 18, 9], s, (i, j, k) => { const edge = i === 0 || k === 0 || i === 8 || k === 8; if (j >= 16) return edge && (j === 16 || (i + k) % 4 < 2) ? 'stone' : null; if (j === 15) return 'planks'; return edge ? (k === 8 && i === 4 && (j === 9 || j === 10) ? null : 'bricks') : null; });
    return { gate, wall, tower };
  })();
  scene({
    id: 'tread', name: 'Tread Lightly', kind: 'Heavyweight and Entropy', length: 188, night: false, ground: false,
    cam: { target: [0.9, 1.6, -0.2], yaw: LOOK + 0.2, pitch: 0.24, dist: 12.5 },
    about: 'What is old breaks at a knock, and with four weights on, a Heavyweight\'s every footstep is a knock. Entropy lays one hand on the gatepost and waits. Then a Heavyweight walks past with a golem on one shoulder. They don\'t push anything. They don\'t even look at it.',
    beats: [[0, 'Entropy lays one hand on the gatepost'], [16, 'And it creeps along the whole fort'], [52, 'A Heavyweight is just walking by'], [97, 'Step. There goes the gate'], [118, 'Step. The wall'], [145, 'Step. And the tower, with everyone on it'], [172, 'They don\'t look back']],
    build: ['With 4 weights or more, each footfall is a hard knock on everything old that stands on the same ground, one block out for each weight', 'Only what Entropy has aged feels it. Sound walls and people don\'t', 'The rot has to get there first, at its own creeping pace', 'It is told by the ground: each step\'s dent, and dust shaken out of the walls one step early'],
    stage(c) { H.stageGround(c, [-10, 11, -6, 6]); H.tree(c, -8, -9, 4); H.tree(c, 11, -8, 5, 1.2); H.tree(c, 1.5, -13, 4.6); },
    follow(t) { const W = this.walk(); return H.jolt(t, W.falls.map(([u]) => [u, 0.7])); },
    walk() { return this.W || (this.W = H.trudge([-7.6, 0, 1.7], [1, 0, 0], 19, 0.76, 6.8, 38, 4)); },
    draw(c, t) {
      const W = this.walk(), near = x => W.falls.reduce((m, q) => (Math.abs(q[1][0] - x) < Math.abs(m[1][0] - x) ? q : m), W.falls[0])[0], TG = near(-0.6), TW = near(2.0), TT = near(4.9);
      const D = W.falls.map(([u, p], i) => H.dent(p[0], p[2], 0.95, 0.15, u, { lip: 0.08 })); H.terrain(c, t, [-10, 11, -6, 6], D);
      // the hand, and how far it has crept
      const spot = [-1.38, 1.15, -1.0], T = E.touch(spot, 9, u => (u < 20 ? 0.06 : 0.16), { n: [0, 0, 1], u: UP, max: 12 });
      const shake = B => { let y = 0; for (const [u] of W.falls) { const e = t - u; if (e >= 0 && e < 8) y = Math.max(y, 0.05 * Math.exp(-e * 0.5) * Math.abs(Math.sin(e * 2))); } return y; };
      for (const [B, at, lean] of [[FORT.gate, TG, 0.02], [FORT.wall, TW, 0.024], [FORT.tower, TT, 0.03]]) {
        const y = shake(B), top = B.n[1] * B.s; // what's low goes first, so the rest comes down on top of it
        E.cubes(c, B, t, { touches: [T], drop: v => at + 1 + 5 * (v.r[1] / top) + 3 * v.h1, push: v => [0.015 * (v.h2 - 0.5), 0, (v.h3 - 0.62) * lean * 2], sag: v => -y * v.h1, sweep: 60 });
        // dust shaken out of it one step early
        E.home(c, [B.at[0] + B.n[0] * B.s / 2, top * 0.8, -1.0], [B.at[0] + B.n[0] * B.s / 2, 0.1, -0.7], at - 11, t, 18, 90 + at, B.n[0] * B.s / 2); E.skirt(c, [B.at[0] + B.n[0] * B.s / 2, 0, -1.2], at + 5, t, 2.0, 46, E.ASH, 50 + at); E.skirt(c, [B.at[0] + B.n[0] * B.s / 2, 0, -1.2], at + 8, t, 2.6, 34, E.RUST, 51 + at);
        E.heap(c, [B.at[0] + B.n[0] * B.s / 2, 0, -1.4], Math.min(1.5, B.n[0] * B.s * 0.48), 0.42, smooth(at + 8, at + 34, t), 3 + at);
      }
      // Heavyweight: past it, and on
      const w = W.at(t), y = H.groundY(w.p, t, D) * 0.6, base = Object.assign({}, H.YOKE, { sink: 2.4, fold: 0.18 });
      if (t > 20) { const e = H.carry(c, 'hero', [w.p[0], y, w.p[2]], W.yaw, Object.assign(t > 38 && t < W.t1 ? H.walkPose(base, w) : base, { strain: 0.18 }), 'golem', 1, { palm: 0 }); }
      W.falls.forEach(([u, p]) => { H.footfall(c, p, 4, u, t); H.clods(c, [p[0], 0.1, p[2]], 5, u, t, { seed: 11 + Math.round(u), up: 0.13, out: 0.1 }); });
      // Entropy
      const EP = [-2.05, 0, -0.62], face = yawTo(EP, spot), palm = Object.assign({}, E.READY, { toR: [0.62, 1.15, -0.02], kR: 1, lean: 0.1 }), wait = Object.assign({}, E.REST, { raiseR: 0.9, raiseL: 0.9, bendR: 1.9, bendL: 1.9, spreadR: 0.05, spreadL: 0.05 });
      E.person(c, E.me({ turn: [[0, face], [24, face], [34, 1.2], [70, 1.2], [90, 0.35]], idle: true, step: true, path: [[0, EP], [24, EP], [40, [-3.2, 0, -0.5]]], keys: [[0, E.REST], [8, palm], [22, palm], [34, E.REST], [44, wait], [150, wait], [160, E.REST]] }, 14, u => 7 - 3 * smooth(8, 20, u) + 3 * smooth(TT + 10, TT + 40, u)), t);
      // the garrison
      const top = 4.05, down = u => Math.max(0, top - 0.028 * Math.max(0, u - TT - 3) ** 2);
      [[4.85, -1.0, 1, 0.9], [5.9, -0.9, 2, 1.5]].forEach(([x, z, sd, out], i) => {
        const land = TT + 3 + Math.sqrt(top / 0.028), S0 = u => { const e = smooth(TT + 3, land, u); return { pos: [x + 0.4 * i * e, down(u), z + out * e], yaw: 1.7 }; }, AIM = Object.assign({}, E.REST, { raiseL: 1.4, raiseR: 1.35, bendR: 1.4, lean: 0.12, headPitch: 0.35 });
        E.person(c, { kind: 'skeleton', seed: sd, hold: 'bow', lefty: true, idle: true, move: u => Object.assign(S0(u), { pose: null }), keys: [[0, AIM], [TT, AIM], [TT + 4, E.FLINCH], [land - 2, Object.assign({}, E.FLINCH, { raiseR: 2.4, raiseL: 2.4, tumble: -0.7 })], [land + 3, E.FLAT]], hurt: [land] }, t);
      });
      const run = TG + 16, gp = [-0.4, 0, -3.0]; E.person(c, { kind: 'guard', seed: 5, armour: E.FULL, hold: 'sword', idle: true, step: true, turn: [[0, PI / 2], [run, PI / 2], [run + 5, -0.7]], path: [[0, gp], [run + 4, gp], [run + 60, [6.5, 0, -8]]], keys: [[0, E.READY], [TG + 2, E.READY], [TG + 6, E.FLINCH], [run, E.FLINCH], [run + 6, E.RUN]] }, t);
      E.home(c, [2.4, 0.4, -1.0], () => [-2.95, 1.0, -0.2], TT + 16, t, 22, 200, 1.6);
    },
  });

  // ---------------------------------------------------------------- 8. Shade and Overgrowth: down under the tree, up by the flowers
  const NOON8 = S.SUN(-PI / 2 - 0.12, 1.08);
  /** The shade of one of Overgrowth's trees as Shade's ink: a ragged round for each clump of leaves, and the trunk. ends: what tree() gave back. */
  function treeInk(c, ends, foot, L, k, a, plain) {
    if (!c.soft() || !ends.length || a <= 0.01) return;
    const polys = ends.map((e, i) => { const q = S.cast(L, e), n = 15, r = (1.2 + 0.35 * hash(300, i)) * k; return Array.from({ length: n }, (_, j) => { const w = j / n * TAU, d = r * (0.86 + 0.22 * hash(301 + i, j)); return [q[0] + Math.cos(w) * d - foot[0], q[1] + Math.sin(w) * d - foot[2]]; }); });
    const top = ends[ends.length - 1], q = S.cast(L, top); polys.push(S.hull([[-0.2, 0], [0.2, 0], [q[0] - foot[0] + 0.14, q[1] - foot[2]], [q[0] - foot[0] - 0.14, q[1] - foot[2]]]));
    S.ink(c, S.rows(polys, 0.08), (u, v) => [foot[0] + u, 0.022, foot[2] + v], { a, w: 0.07, rim: plain ? 0 : 0.9, body: plain ? 0.5 : 0.95, deep: (u, v) => 0.75 * smooth(2.4, 0.2, Math.hypot(u, v - 2.3)) });
  }
  scene({
    id: 'daisies', name: 'Pushing Up Daisies', kind: 'Shade and Overgrowth', length: 190, night: false,
    cam: { target: [0.1, 1.55, -0.3], yaw: LOOK + 0.18, pitch: 0.4, dist: 11.5 },
    about: 'At noon there\'s hardly a shadow to work with, unless somebody grows a tree. Its shade is deep enough for Shade to pull people right under. Then it goes quiet. A flower comes up over each of them, twice as fast as flowers should. Overgrowth walks out, takes hold, and picks them.',
    beats: [[0, 'Noon, under Overgrowth\'s tree'], [26, 'The foes walk into its shade'], [44, 'It isn\'t a tree\'s shadow any more'], [52, 'Down they go'], [76, 'Quiet'], [84, 'A flower comes up over each of them'], [124, 'Overgrowth takes hold'], [132, 'And picks them'], [160, 'Fresh as anything']],
    build: ['A grown tree\'s shade counts as a dark place at any hour: Shade can hide in it, step out of it, and pull others down', 'They stay under as long as Shade holds them there, as now, or until their flower is picked', 'Overgrowth\'s flowers root in them, and ripen twice as fast', 'Picked early they come up gently. Picked in blossom they are thrown four blocks up'],
    stage(c) { H.tree(c, -9, -9, 4); H.tree(c, 9, -10, 5, 1.2); },
    draw(c, t) {
      const foot = [0.1, 0, -2.6], L0 = NOON8, own = between(t, 40, 46, 118, 126);
      const ends = G.tree(c, foot, 2.25, { h: 4.5, r: 0.42, crown: 2.3, seed: 4 });
      treeInk(c, ends, foot, L0, 1, 1 - own, true); treeInk(c, ends, foot, L0, 1, own);
      const WHO = [[-1.5, -0.35, 'zombie', 1], [-0.35, 0.75, 'skeleton', 2], [0.95, -0.45, 'zombie', 3], [1.75, 0.6, 'zombie', 5]];
      // Shade, with a hand on the trunk's shadow, then a fist
      const sp = [-4.5, 0, 0.6], pose = u => S.play(u, [[0, S.REST], [30, S.LOW], [40, S.REACH], [50, S.REACH], [55, { ...S.LOW, raiseR: 0.2, raiseL: 0.2, lean: 0.75 }], [74, { ...S.LOW, raiseR: 0.2, raiseL: 0.2, lean: 0.75 }], [88, S.REST]]);
      shadeAt(c, sp, 0.05, t, pose, L0); S.reach(c, add(sp, [0.2, 0, 0.1]), [-1.9, 0, 0.3], smooth(31, 41, t) * (1 - smooth(76, 84, t)), { bow: 0.2, size: 1.3, w: 0.28 });
      WHO.forEach(([x, z, kind, sd], i) => {
        const p = [x, 0, z], from = [x + 5.4, 0, z * 1.5 + 0.9], t0 = 2 + i, t1 = 40 + 1.5 * i, go = 52 + 2.5 * i, up = 132 + 3.5 * i, face = yawTo(from, p), w = t > t0 && t < t1 ? 0.55 * Math.sin(t * 0.55 + sd) : 0;
        const stuck = smooth(46, 51, t), tug = Math.sin(t * 0.9 + sd) * stuck;
        if (t < go) { const q = lerp(from, p, clamp((t - t0) / (t1 - t0), 0, 1)), ps = { raiseR: 1.45 + 0.3 * tug, raiseL: 1.4 - 0.3 * tug, legR: w, legL: -w, lean: 0.12 * tug, headPitch: 0.7 * stuck }; K.figure(c, kind, q, face, ps); if (Math.hypot(q[0] - 0.2, q[2] - 0.1) > 2.4) S.plain(c, kind, q, face, ps, L0); }
        else if (t < go + 20) { S.sinking(c, kind, p, face, smooth(0, 17, t - go), { raiseR: 1.6, raiseL: 1.6 }); if (c.solid() && t > go + 9 && t < go + 19) { const h = (1 - smooth(go + 14, go + 19, t)) * 0.75; c.box([p[0] + 0.1, h - 0.38, p[2]], 0.1, 0.38, 0.1, 0, 0, 0.3 * Math.sin(t), K.SKIN[kind].skin, 1); } }
        S.ripple(c, p, face, go + 13, t);
        // the flower: up out of the ink, nodding, then with somebody on the end of it
        const g = 1 * smooth(84 + 3 * i, 112 + 3 * i, t), e = t - up, T = 26, air = e > 0 ? clamp(e / T, 0, 1) : 0;
        const out = norm([x - 0.2 + 0.6 * (i - 1.5), 0, 0.9]), land = add(p, mul(out, 2.2)), feet = e <= 0 ? null : [mixN(p[0], land[0], air), mixN(-1.95, 0, smooth(0, 0.16, air)) + 4 * 3.5 * air * (1 - air), mixN(p[2], land[2], air)];
        if (e > 0) { const lie = smooth(0.75, 1, air), sp2 = air < 1 ? 4.7 * air * (air < 0.12 ? 0 : 1) * smooth(0.1, 0.3, air) : 4.712, q = add(feet, [0, 0.14 * lie, 0]); K.figure(c, kind, air < 1 ? q : [land[0], 0.14 - 0.0, land[2]], face, { tumble: air < 1 ? sp2 : -1.5, raiseR: 2.4 - 1.6 * lie, raiseL: 2.4 - 1.4 * lie, spreadR: 0.5, spreadL: 0.6, legR: 0.4, legL: -0.4, hurt: fade(e, 7, 0.5, 6) }); if (air > 0.2) S.plain(c, kind, [feet[0], 0, feet[2]], face, {}, L0, { a: 0.5 * lie + 0.2 }); }
        if (g > 0 && e < 60) {
          const tugs = t > 122 && t < up ? 0.05 * Math.sin(t * 2.4) : 0, base = e <= 0 ? [p[0], 0, p[2]] : air < 0.16 ? [p[0], Math.max(0, feet[1] + 1.9), p[2]] : null;
          if (base) { const lean = 0.12 * Math.sin(t * 0.12 + i), P = G.mkPath([base, add(base, [0.04 + lean * 0.3, 0.5, 0.03]), add(base, [lean + tugs, 1.15 + tugs, 0.06])]); G.stem(c, P, P.len * g, { r: 0.055, tip: 0.6, fat: 0.4, leaves: 0.28, leaf: 0.28, seed: i + 3 }); const n = norm([lean, 0.8, 0.75]); if (g > 0.55) G.flower(c, P.at(P.len * g), n, 0.44 * smooth(0.55, 1, g), smooth(0.6, 1, g), i); if (t < 100) G.seedling(c, base, 1 - smooth(94, 100, t), i, 1.5); }
        }
        if (e > 0) { G.soil(c, p, up, t, 13, 40 + i); G.burst(c, [p[0], 0.8, p[2]], 12, up, t, { s: 0.15 }); G.puff(c, [p[0], 0.7, p[2]], up, t, { seed: i, n: 8 }); G.soil(c, land, up + T, t, 8, 50 + i); }
        if (e > 0 && c.soft()) c.disc([p[0], 0.028, p[2]], UP, 0.42, [0.1, 0.06, 0.04], 0.75 * smooth(0, 3, e), 0.3);
      });
      // Overgrowth, who was behind the tree all along
      const a0 = [2.4, 0, -3.2], b0 = [3.3, 0, 0.5], walk = clamp((t - 96) / 24, 0, 1), W = lerp(a0, b0, walk), wy = walk > 0 && walk < 1 ? 0.5 * Math.sin(t * 0.5) : 0, yaw = t < 96 ? 2.7 : mixN(1.3, PI + 0.05, smooth(112, 122, t));
      const ps = G.acts(t, [[0, G.STAND], [116, G.STAND], [124, G.PICK0], [131, G.PICK0], [135, G.PICK1], [160, G.PICK1], [174, G.STAND]]); if (wy) { ps.legR = wy; ps.legL = -wy; ps.raiseR = -0.6 * wy; ps.raiseL = 0.6 * wy; }
      G.hero(c, W, yaw, ps, { rings: 6, kind: 'grower' });
      // little vines from the hands to each flower while they are being pulled
      if (t > 124 && t < 146) WHO.forEach(([x, z], i) => { const up = 132 + 3.5 * i; if (t > up + 2) return; const h = K.hand(W, yaw, ps, i % 2 ? 1 : -1), P = G.mkPath([h, add(lerp(h, [x, 0.5, z], 0.5), [0, -0.35, 0.1]), [x, 0.45, z]]); G.stem(c, P, P.len * smooth(124, 129, t), { r: 0.04, tip: 0.7, fat: 0.2, leaves: 0.4, leaf: 0.2, seed: 60 + i }); });
    },
  });

  // ---------------------------------------------------------------- 9. Shade and Entropy: the rot goes from shadow to shadow
  const DUSK9 = S.SUN(PI + 0.1, 0.5);
  /** Is this spot in any of these outlines (each a closed convex ring)? */
  const inside = (polys, u, v) => polys.some(q => { let s = 0; for (let i = 0; i < q.length; i++) { const a = q[i], b = q[(i + 1) % q.length], x = (b[0] - a[0]) * (v - a[1]) - (b[1] - a[1]) * (u - a[0]); if (Math.abs(x) < 1e-9) continue; if (s && s * x < 0) return false; s = s || x; } return true; });
  const vnoise = (x, z) => { const i = Math.floor(x), j = Math.floor(z), f = x - i, g = z - j, a = f * f * (3 - 2 * f), b = g * g * (3 - 2 * g), n = (p, q) => hash(p * 57 + 900, q * 131 + 7); return mixN(mixN(n(i, j), n(i + 1, j), a), mixN(n(i, j + 1), n(i + 1, j + 1), a), b); };
  /** A shadow with the green edge going through it: little squares of it, with holes where the edge has been a while. safe: only the edge shows, nothing is eaten. */
  function eaten(c, kind, pos, yaw, pose, L, T, t, o = {}) {
    if (!c.soft()) return;
    const O = S.outline(kind, pos, yaw, pose, L), s = 0.085; let u0 = 9, u1 = -9, v0 = 9, v1 = -9;
    for (const q of O.polys) for (const [u, v] of q) { u0 = Math.min(u0, u); u1 = Math.max(u1, u); v0 = Math.min(v0, v); v1 = Math.max(v1, v); }
    const N = [0, 0, 0], sq = (u, v, y, col, a) => { const p = (x, z) => { const q = O.map(x, z); return [q[0], y, q[2]]; }; c.quad(p(u, v), p(u, v + s), p(u + s, v + s), p(u + s, v), col, a, a, a, a); };
    for (let u = Math.floor(u0 / s) * s; u < u1; u += s) for (let v = Math.floor(v0 / s) * s; v < v1; v += s) {
      if (!inside(O.polys, u + s / 2, v + s / 2)) continue;
      const w = O.map(u + s / 2, v + s / 2), wob = (vnoise(w[0] * 2.4, w[2] * 2.4) - 0.5) * 0.7, b = E.behind([T], [w[0], 0, w[2]], wob, t)[0], n = vnoise(w[0] * 2.7 + 40, w[2] * 2.7);
      const heal = o.heal || 0, B = b > 0 ? b * (1 - heal) : b;
      if (B > 0 && B < 0.2) { sq(u, v, 0.03, hash(Math.round(u / s) + 50, Math.round(v / s) + 50) < 0.5 ? E.VERD : E.VERD_L, 0.95); continue; }
      if (!o.safe && B >= 0.2) { const h = 0.56 * smooth(0.2, 2.4, B); if (n < h) continue; if (n < h + 0.06) { sq(u, v, 0.028, E.RUST, 0.8); continue; } }
      sq(u, v, 0.026, o.ink ? S.INK : mixc([0.02, 0.03, 0.05], S.INK, 0.5), o.ink ? 0.95 : 0.62);
    }
  }
  scene({
    id: 'moth', name: 'Moth-Eaten', kind: 'Shade and Entropy', length: 176, night: false,
    cam: { target: [0.75, 0.45, 0.05], yaw: LOOK + 0.1, pitch: 0.78, dist: 8.4 },
    about: 'Entropy has the shortest reach there is: a hand. Shade has the longest: every shadow that touches another. Late in the day they all touch. Entropy kneels and lays a palm on Shade\'s shadow, and the green edge runs along it into the next one, and the next. Holes open in the shadows first. Then they open in the people.',
    beats: [[0, 'Late in the day. Every shadow touches the next'], [16, 'Entropy lays a hand on Shade\'s'], [30, 'It runs along the shadow, and does Shade no harm'], [48, 'Into the first one. Holes in the shadow'], [62, 'And then in him'], [84, 'And the next. And the next'], [120, 'Shade closes a hand'], [128, 'What\'s old breaks at a knock']],
    build: ['Where two shadows overlap, they count as touching, for Entropy\'s edge only while Shade lets it through', 'The edge runs four times as fast along a shadow as over a body', 'A body ages from the feet up, a second after its shadow', 'Noon, a lamp set between two of them, or a step apart breaks the chain'],
    stage(c) { R.tree(c, -9.5, -8, 4); R.tree(c, 8.5, -9.5, 5, 1.2); R.tree(c, 0.5, -12, 4.4); },
    draw(c, t) {
      const L0 = DUSK9, sp = [-4.5, 0, -0.1], spot = [-3.45, 0.0, 0.0], T = E.touch([spot[0], 0, spot[2]], 20, 0.115, { max: 14 }), FALL = 126;
      const pose = u => S.play(u, [[0, S.REST], [24, S.REST], [34, S.LOW], [44, S.REACH], [112, S.REACH], [120, { ...S.REACH, raiseR: 1.9, lean: 0.2 }], [126, S.SNAP], [150, S.SNAP], [164, S.REST]]);
      K.figure(c, 'shade', sp, 0.02, pose(t));
      if (t < 112) eaten(c, 'hero', sp, 0.02, pose(t), L0, T, t, { ink: true, safe: true, heal: smooth(70, 100, t) }); else S.own(c, 'hero', sp, 0.02, pose(t), L0);
      if (t < 20) S.plain(c, 'hero', sp, 0.02, pose(t), L0, { hot: 0.6 });
      // Entropy, on one knee by the shadow
      const EP = [-3.5, 0, 0.98], palm = Object.assign({}, E.PALM, { toR: [0.62, 0.06, -0.02], kR: 1, raiseR: 0.6 });
      E.person(c, E.me({ at: EP, yaw: -PI / 2 + 0.05, idle: true, keys: [[0, E.REST], [8, E.REST], [18, palm], [46, palm], [60, E.REST]] }, 10, u => 6 - 3 * smooth(18, 28, u) + 3 * smooth(140, 160, u)), t);
      const ep = { pos: EP }; S.plain(c, 'hero', EP, -PI / 2, t > 12 && t < 54 ? { lean: 0.9, legR: 1.1, legL: -0.6 } : {}, L0); E.print(c, [spot[0], 0.03, spot[2]], UP, [0, 0, -1], 20, t, { col: E.VERD, size: 1.5, until: 70 });
      if (c.glow()) c.glowAt([spot[0], 0.1, spot[2]], 0.5, E.VERD, 0.5 * between(t, 19, 22, 34, 48));
      // the row of them, each standing on the end of the last one's shadow
      [[-1.35, 0.1, 'zombie', 1], [1.05, -0.3, 'guard', 2], [3.45, 0.25, 'zombie', 4]].forEach(([x, z, kind, sd], i) => {
        const p = [x, 0, z], from = [x + 2.4, 0, z], sol = kind === 'guard', T0 = T.when(dist([x + 0.35, 0, z], T.at) + 0.1), t1 = 12 + 3 * i, off = FALL + 3.5 * i, yaw = PI;
        const at = u => lerp(from, p, smooth(0, t1, u)), body = E.laid([[0, -0.1, 0], [1, 0, 0], UP], T0 + 11, 0.055, { print: false });
        const HOLD = sol ? Object.assign({}, E.READY, { raiseR: 1.0, bendR: 0.9, item: 0.4 }) : Object.assign({}, E.REST, { raiseR: 1.45, raiseL: 1.4, bendR: 0.1, bendL: 0.1 });
        const LOOKS = Object.assign({}, HOLD, { headPitch: 0.6, lean: 0.12, raiseR: 0.7, raiseL: 0.6 });
        E.person(c, { kind, seed: sd, idle: t < off, yaw, step: true, armour: sol ? E.FULL : null, hold: sol ? 'sword' : null, touches: [body], hurt: [off], path: [[0, from], [t1, p]], gone: { all: { t: off, from: [0.2, 1.1, 0], dir: [1, 0.3, 0.2 * (i % 2 ? 1 : -1)], speed: 0.06, sweep: 50 } }, keys: [[0, HOLD], [T0 + 4, HOLD], [T0 + 12, LOOKS], [off - 8, LOOKS], [off - 2, E.FLINCH], [off + 8, E.KNEES]] }, t);
        // the shadow, in the same pose; it goes when he does
        if (t < off + 7) { const q = { raiseR: 1.4 - 0.7 * smooth(T0 + 4, T0 + 12, t), raiseL: 1.35 - 0.7 * smooth(T0 + 4, T0 + 12, t), armour: sol ? { helmet: 1, chest: 1 } : null }; if (t < T0 - 6) S.plain(c, 'hero', at(t), yaw, q, L0); else eaten(c, 'hero', at(t), yaw, q, L0, T, t); }
        E.knock(c, add(p, [-0.2, 1.1, 0]), [-1, 0.2, 0], off, t, 1.0, 30 + i); S.answer(c, add(p, [0, 1.1, 0]), [1, 0, 0], off, t, 1.0, 5 + i); E.skirt(c, p, off + 5, t, 1.2, 22, sol ? E.RUST : E.ASH, 60 + i); E.heap(c, p, 0.55, 0.22, smooth(off + 6, off + 26, t), 8 + i);
        const up = between(t, off - 7, off - 1, off + 4, off + 10); S.riser(c, add(p, [0.95, 0, 0]), [-1, 0, 0], up, 0.2 + 0.7 * smooth(off - 2, off + 1, t), 1.15, { open: 0.7 });
      });
    },
  });

  // ---------------------------------------------------------------- 10. Overgrowth and Entropy: every ruin comes up roses, and every rose is a knock
  const PILE = (() => { const s = 0.2; return E.built([-3.9, 0, -1.7], [4, 9, 17], s, (i, j, k) => { const post = k % 8 === 0; return post ? (i === 1 || i === 2 ? 'log' : null) : (i === 2 && (j === 2 || j === 3 || j === 6 || j === 7) ? 'planks' : null); }); })();
  /** A rose bush coming up out of a heap: k of the way, then ripe, then burst at t1. */
  function bush(c, at, k, t, t1, seed, n = 6, tall = 1.25) {
    if (k <= 0) return; const e = t - t1, gone = smooth(2, 26, e);
    for (let i = 0; i < n; i++) {
      const a = i * 2.4 + seed, d = 0.25 + 0.5 * hash(seed + 400, i), h = tall * (0.65 + 0.5 * hash(seed + 401, i)), dir = [Math.cos(a), 0, Math.sin(a)], P = G.mkPath([at, add(at, add(mul(dir, d * 0.5), [0, h * 0.55, 0])), add(at, add(mul(dir, d * 1.15), [0, h, 0]))]), g = clamp(k * 1.25 - 0.05 * i, 0, 1);
      G.stem(c, P, P.len * g, { r: 0.05, tip: 0.6, fat: 0.5, bark: 0.4, leaves: 0.26, leaf: 0.24, thorns: 0.3, curl: 1 - g, dead: e > 0 ? 0.2 * gone : 0, seed: seed + i });
      const big = 0.36 * smooth(0.55, 1, g) * (1 + 0.35 * smooth(-6, 0, e)); if (e < 0 && g > 0.5) G.flower(c, P.at(P.len * g), norm(add(dir, [0, 0.9, 0.5])), big, smooth(0.6, 1, g), i + seed);
    }
    if (e >= 0) { G.burst(c, add(at, [0, tall, 0]), 16, t1, t, { s: 0.16 }); G.puff(c, add(at, [0, tall * 0.8, 0]), t1, t, { seed, n: 12, out: 1.6 }); }
  }
  scene({
    id: 'roses', name: 'Come Up Roses', kind: 'Overgrowth and Entropy', length: 184, night: false,
    cam: { target: [0.1, 0.75, 0], yaw: LOOK + 0.5, pitch: 0.42, dist: 10 },
    about: 'Whatever Entropy rots is good soil, so it comes up again out of its own rust, ripe. And a ripe plant bursting is a knock, and what\'s old breaks at a knock. So one tap on a rotten barricade brings up roses, the roses take the first rank, the first rank comes up roses, and so on until there\'s nothing old left standing.',
    beats: [[0, 'Everything on this ground has gone old'], [22, 'One tap'], [34, 'Out of the wreck: roses, already ripe'], [58, 'They burst, and that\'s a knock'], [68, 'The first rank come up as roses too'], [92, 'And they burst'], [104, 'And so do the second rank'], [132, 'Nothing old left. Overgrowth picks one']],
    build: ['Anything that breaks from rot leaves a plant in blossom where it stood, if Overgrowth is within 16 blocks', 'It bursts by itself after 1.5 seconds, unless Overgrowth picks it first and chooses where the thorns go', 'The burst breaks old things within 3 blocks. It does sound ones no harm, so the chain ends by itself', 'The gap between one and the next is the way out: get clear of the others'],
    stage(c) { R.tree(c, -9, -8, 4); R.tree(c, 9.5, -9, 5, 1.2); R.tree(c, 1.5, -12, 4.4); },
    draw(c, t) {
      const TAP = 22, B1 = 58, B2 = 92, B3 = 134, T = E.touch([-4.4, 0, 0.3], -60, 0.16, { print: false, max: 10.5 });
      const PATCH = this.patch || (this.patch = [[-3.5, -1.2, 0.9], [-3.4, 0.1, 0.95], [-3.5, 1.35, 0.85], [-0.75, -1.2, 0.75], [-0.35, 0.15, 0.8], [-0.8, 1.35, 0.7], [2.3, -1.5, 0.7], [2.75, -0.35, 0.75], [2.4, 0.85, 0.75], [3.5, 1.7, 0.7], [4.1, 0.2, 0.75]].map(([x, z, d]) => E.touch([x, 0, z], -60, 0.05, { print: false, max: d })));
      E.soil(c, PATCH, t, { s: 0.125 });
      // the barricade
      E.cubes(c, PILE, t, { touches: [T], drop: v => TAP + 1 + 0.9 * Math.abs(v.r[2] - 0.3) + 0.35 * (9 - v.j) * v.h1, push: v => [0.03, 0, 0.02 * (v.h3 - 0.5)], sag: (v, b) => -0.05 * Math.max(0, Math.sin(v.k * 0.4)), sweep: 26 });
      E.knock(c, [-3.9, 1.1, 0.3], [-1, 0, 0], TAP, t, 1.2); E.skirt(c, [-3.4, 0, 0], TAP + 7, t, 1.7, 40, E.RUST, 5);
      const beds = [[-3.4, -1.3], [-3.45, -0.35], [-3.35, 0.6], [-3.4, 1.45]]; beds.forEach(([x, z], i) => bush(c, [x, 0, z], smooth(TAP + 10 + i, B1 - 8 + i, t), t, B1 + 0.8 * i, 11 + i * 5));
      // the ranks behind it
      const A = [[-0.75, -1.2, 'zombie', 1], [-0.35, 0.15, 'zombie', 2], [-0.8, 1.35, 'skeleton', 3]], Z = [[2.3, -1.5, 'zombie', 4], [2.75, -0.35, 'skeleton', 5], [2.4, 0.85, 'zombie', 6], [3.5, 1.7, 'zombie', 7], [4.1, 0.2, 'zombie', 8]];
      const rank = (list, from, burst, next, base) => list.forEach(([x, z, kind, sd], i) => {
        const p = [x, 0, z], off = burst + 5 + 1.6 * i, src = from[i % from.length], M = Object.assign({}, E.REST, { raiseR: 1.4, raiseL: 1.35, bendR: 0.15, bendL: 0.15, headPitch: 0.1 }), old = E.laid([[0, -0.1, 0], [1, 0, 0], UP], -60, 0.05, { print: false, max: 1.15 }), start = [x + 0.9, 0, z];
        E.person(c, { kind, seed: sd, yaw: PI, idle: t < off, step: true, touches: [old], hurt: [off], path: [[0, start], [burst - 6, p]], gone: { all: { t: off, from: [-0.1, 1.2, 0], dir: [1, 0.25, 0.15 * (i - 1)], speed: 0.07, sweep: 22 } }, keys: [[0, M], [off - 1, M], [off + 4, E.FLINCH], [off + 10, E.KNEES]] }, t);
        for (let j = 0; j < 4; j++) G.shot(c, [src[0], 1.0 + 0.2 * j, src[1]], add(p, [-0.15, 0.7 + 0.28 * j, 0.12 * (j - 1.5)]), burst + 0.4 * j, off + 0.3 * j, t, off + 5);
        E.knock(c, add(p, [-0.2, 1.1, 0]), [-1, 0.1, 0], off, t, 0.9, 40 + sd); E.skirt(c, p, off + 5, t, 1.0, 18, E.ASH, 70 + sd); E.heap(c, p, 0.5, 0.2, smooth(off + 5, off + 18, t) * (1 - 0.6 * smooth(off + 30, off + 50, t)), 4 + sd);
        bush(c, p, smooth(off + 7, Math.min(next - 6 + i, off + 26), t), t, next + 0.9 * i, base + 5 * i, 6, 1.3);
      });
      rank(A, beds, B1, B2, 40); rank(Z, A, B2, 9e3, 70);
      // meadow in what's left
      if (t > B3 - 12) G.meadow(c, [0, 0, 0], 0.4, 5.2, (d, i) => 0.9 * smooth(B3 - 10 + 5 * d, B3 + 4 + 6 * d, t), 9, 1.6);
      // Entropy: one tap, with one finger
      const palm = Object.assign({}, E.READY, { toR: [0.66, 1.12, 0], kR: 1, lean: 0.08 });
      E.person(c, E.me({ at: [-4.75, 0, 0.3], yaw: 0, idle: true, keys: [[0, E.REST], [12, Object.assign({}, E.READY, { raiseR: 1.1, bendR: 1.4 })], [18, Object.assign({}, E.READY, { raiseR: 1.2, bendR: 1.6 })], [TAP, palm], [TAP + 5, palm], [TAP + 16, E.REST], [44, Object.assign({}, E.REST, { raiseR: 0.9, raiseL: 0.9, bendR: 1.9, bendL: 1.9 })]] }, 10, 5), t);
      // Overgrowth: walks out into it at the end
      const a0 = [-5.9, 0, 1.6], b0 = [2.9, 0, 1.95], w = clamp((t - 116) / 40, 0, 1), W = lerp(a0, b0, w), sw = w > 0 && w < 1 ? 0.55 * Math.sin(t * 0.55) : 0, ps = G.acts(t, [[0, G.STAND], [24, G.STAND], [32, G.PICK1], [40, G.PICK1], [50, G.STAND], [157, G.STAND], [165, { raiseR: 1.35, raiseL: 0.1, lean: 0.25, legR: 0.2, legL: -0.2, headPitch: 0.2 }], [176, { raiseR: 2.0, raiseL: 0.1, spreadR: 0, lean: -0.05, headPitch: 0.05 }]]);
      if (sw) { ps.legR = sw; ps.legL = -sw; ps.raiseR = -0.6 * sw; ps.raiseL = 0.6 * sw; } G.hero(c, W, w > 0 && w < 1 ? 0.04 : mixN(-0.2, -0.75, smooth(156, 162, t)), ps, { rings: 6, kind: 'grower' });
      if (t > 166) { const h = K.hand(W, -0.75, ps, 1); G.flower(c, add(h, [0.05, 0.16, 0]), norm([0.2, 0.7, 0.9]), 0.3, 1, 3); }
    },
  });


  window.SKETCHES = { power: 'Reactions', scenes, fit: 1.6 };
}
