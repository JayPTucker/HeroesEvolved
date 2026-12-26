// The keeper's fight, scene by scene; his body, his lamp and his room are keeper-model.js.
'use strict';
{
  const { add, sub, mul, norm, lerp, clamp, mixc, smooth, hash, TAU, UP, len, rgb } = K, { keys, runner, person, dust, burst, flash, shade, ease } = GUY;
  const { hat, scenes, scene, room, mirror, lens, beam, seen, lamplit, keeper, act, paces, breath, slit, strike, mark, pole, stick, under, polar, angle, wrap, lerp1, POSTS, POST, posts, MIRRORS, WALL, TOP, O, REST, LAMP, REACH, DARK, GOLD, BRASS, IRON, OIL } = KEEP;
  const face = (a, b) => Math.atan2(b[2] - a[2], b[0] - a[0]);
  /** Somebody, in whatever light falls on them there. */
  const guest = (c, who, r, light, more) => under(c, light, () => person(c, who, r, more));
  const CAM = { target: [0, 1.0, 0.6], yaw: 1.72, pitch: 0.42, dist: 11.8 };

  /** The lens in the crook of his arm, and where its light begins. */
  const HELD = 0.46, carried = (c, pos, yaw, a, k, small, t, up = 2.2) => { const at = add(pos, K.mv(K.rotY(-yaw), [0.82, 0, -0.3])); lens(c, [at[0], up - TOP * HELD, at[2]], a, k, small, t, HELD); return add(at, polar(a, 0.3)); };
  const HOLDS = { hl: [1.0, 1.72, -0.12], open: 0.4 };
  /** The light of somebody who shines: all round them, as far as {far0}, with a shadow behind every post. */
  const halo = (c, o, far0, k, things, col = GOLD) => {
    if (k <= 0 || !c.glow()) return; const n = 72; for (let i = 0; i < n; i++) { const q0 = i * TAU / n, q1 = q0 + TAU / n, r0 = Math.min(far0, KEEP.far(o, q0, WALL, things)), r1 = Math.min(far0, KEEP.far(o, q1, WALL, things)), al = r => 0.5 * k * (1 - r / far0) * (1 - r / far0), at = (q, r) => add([o[0], 0.07, o[2]], polar(q, r));
      for (let j = 0; j < 4; j++) { const f0 = j / 4, f1 = (j + 1) / 4; c.quad(at(q0, r0 * f0), at(q1, r1 * f0), at(q1, r1 * f1), at(q0, r0 * f1), col, al(r0 * f0), al(r1 * f0), al(r1 * f1), al(r0 * f1)); } }
  };

  // ---- 0
  const FLOORS = [-12, -8, -4, 0, 4, 8, 12], tower = c => {
    if (!c.solid()) return;
    under(c, 0.5, () => {
      const wall = [0.62, 0.6, 0.56], dirt = [0.3, 0.23, 0.18];
      for (let y = -12; y < 16; y += 1) for (let i = 0; i < 13; i++) { const a = i * Math.PI / 12, glass = y > 12 && y < 15; if (glass && i % 3) continue; c.box(polar(a, 5.4, y + 0.5), 0.3, 0.48, 0.72, a, 0, 0, y < 0 ? mul(IRON, 0.9 + 0.3 * hash(y + 40, i)) : mul(y % 8 > 3 ? wall : [0.55, 0.25, 0.22], 0.85 + 0.25 * hash(y + 40, i)), 1); }
      for (const f of FLOORS) for (let i = 0; i < 12; i++) { const a = (i + 0.5) * Math.PI / 12; for (const [d, w] of [[1.95, 0.5], [2.95, 0.5], [3.95, 0.5], [4.75, 0.3]]) c.box(polar(a, d, f - 0.12), w, 0.12, d * 0.135, a, 0, 0, mul(f < 0 ? IRON : [0.46, 0.36, 0.28], 0.85 + 0.3 * hash(i + f, d * 9)), 1); }
      for (let i = 0; i < 4; i++) c.box([0, 15.9 + i * 0.35, 1.2], 4.6 - i * 1.3, 0.18, 3.6 - i, 0, 0, 0, [0.3, 0.16, 0.15], 1);
      for (const [x, w] of [[-14.2, 8.4], [14.2, 8.4]]) { c.box([x, -7.2, 2], w, 7, 4.5, 0, 0, 0, dirt, 1); c.box([x, -0.12, 2], w, 0.14, 4.5, 0, 0, 0, [0.22, 0.32, 0.17], 1); }
      c.box([0, -13.4, 2], 22.6, 1.2, 4.5, 0, 0, 0, dirt, 1); c.box([0, -7, 6.6], 22, 7, 0.4, 0, 0, 0, mul(dirt, 0.8), 1);
      for (let i = 0; i < 9; i++) { const a = Math.PI * (0.06 + 0.11 * i); c.box(polar(a, 4.2, -11), 0.42, 1.05, 0.5, a, 0, 0, [0.2, 0.24, 0.3], 1); }
    });
  };
  scenes.push(scene({
    id: 'house', name: 'The lighthouse with no sea', kind: 'How you get up it', length: 300, cam: { target: [0, 1.2, 1], yaw: Math.PI / 2 - 0.12, pitch: 0.1, dist: 28 }, stage: c => { tower(c); if (c.glow()) for (let i = 0; i < 9; i++) c.glowAt(polar(Math.PI * (0.06 + 0.11 * i), 3.7, -10.8), 0.5, KEEP.GLASS, 0.5); },
    about: 'Sunborn wakes at the bottom of it, among nine people in pods, with no sunlight left. The rest of you come in at the door. The lamp’s light falls all the way down the middle of the house, and on every floor there’s a mirror in it that can be turned. Each one you turn sends some of that light down to Sunborn, and each bit is enough to burn through one ceiling.',
    beats: [[0, 'The cellar. The others are at the door.'], [40, 'The first mirror. A little light, a long way down.'], [70, 'Sunborn is through the first ceiling.'], [110, 'The second mirror, one floor up.'], [180, 'The third.'], [236, 'You meet in the middle, and go up together.']],
    build: ['One dungeon, sealed like the freighter: it can’t be dug into and the floors open in order. A fight on every floor, with every power good for something in it.', 'The two halves need each other. Nobody above can win Sunborn’s fights, and Sunborn has nothing to fight with until a mirror is turned.', 'Whoever plays Sunborn is never waiting: they hear the others on the radio, and can knock back.'],
    draw(c, t) {
      const TURN = [40, 112, 184], through = [64, 136, 208], ys = keys(t, [[0, -12], [62, -12], [74, -8, 'out'], [134, -8], [146, -4, 'out'], [206, -4], [218, 0, 'out'], [236, 0], [262, 8, 'soft'], [272, 8], [292, 12]]), xs = keys(t, [[0, -2.4], [30, -2.4], [52, 0.3], [232, 0.3], [238, 0.4], [264, 1.4]]);
      const drawn = [mixc(LAMP, GOLD, 0.2), LAMP], col = (x, y0, y1, w, k, tone = LAMP) => { if (!c.glow() || k <= 0) return; for (const d of [[w, 0, 0], [0, 0, w]]) c.quad([x - d[0], y0, 1.6 - d[2]], [x + d[0], y0, 1.6 + d[2]], [x + d[0], y1, 1.6 + d[2]], [x - d[0], y1, 1.6 - d[2]], tone, 0.36 * k, 0.36 * k, 0.55 * k, 0.55 * k); };
      if (c.glow()) { c.glowAt([0, 13.6, 1.6], 4.5, LAMP, 0.7); for (const q of [-1, 1]) { const a = t * 0.02, w = Math.cos(a) * q; c.quad([0, 13.2, 1.6], [0, 14.2, 1.6], [w * 30, 16.4, 1.6 + 6], [w * 30, 12.4, 1.6 + 6], LAMP, 0.5, 0.5, 0, 0); } } if (c.solid()) under(c, 1, () => { for (const h of [12.6, 14.6]) c.box([0, h, 1.6], 0.9, 0.08, 0.9, 0.4, 0, 0, BRASS, 1); c.box([0, 13.6, 1.6], 0.55, 0.9, 0.55, 0.4, 0, 0, [0.9, 0.95, 0.9], 1); });
      col(0, 0.05, 12.6, 0.75, 0.85); let have = 0;
      TURN.forEach((at, i) => { const y = i * 4 + 1.5, side = i % 2 ? 1.25 : -1.25, k = smooth(at, at + 10, t) * (1 - smooth(232, 246, t)); have = Math.max(have, 0); if (c.solid()) under(c, 0.7 + 0.3 * k, () => { c.box([side, y, 1.6], 0.62, 0.05, 0.5, 0, 0, (i % 2 ? 1 : -1) * lerp1(1.35, 0.72, smooth(at, at + 10, t)), [0.7, 0.8, 0.84], 1); c.box([side * 1.45, y - 0.75, 1.6], 0.05, 0.75, 0.05, 0, 0, 0, BRASS, 1); });
        if (c.glow() && k > 0) { c.glowAt([side, y, 1.5], 1.3, LAMP, 0.8 * k); const to = [xs, ys + 1.2, 1.4]; for (const w of [0.42, 0.2]) c.quad([side - w, y, 1.5], [side + w, y, 1.5], [to[0] + w * 0.8, to[1], to[2]], [to[0] - w * 0.8, to[1], to[2]], mixc(LAMP, GOLD, 0.35), 0.4 * k, 0.4 * k, 0.55 * k, 0.55 * k); } });
      through.forEach((at, i) => { const y = -8 + i * 4; burst(c, [xs, y, 1.3], at, t, 22, 40 + i, IRON, 0.16, 0.16); if (c.glow()) { const k = smooth(at - 14, at, t) * (1 - smooth(at + 30, at + 60, t)); c.ring([xs, y - 0.02, 1.3], UP, 0.85, 0.2, 0, TAU, GOLD, 0.9 * k); c.glowAt([xs, y, 1.3], 1.6, GOLD, 0.6 * k * (t < at + 6 ? 1 : 0.4)); } if (c.soft() && t > at) c.disc([xs, y + 0.015, 1.3], UP, 0.8, [0.02, 0.01, 0.01], 0.95, 0.95); });
      const power = clamp((t - 40) / 180, 0, 1), rising = through.some(q => t > q - 4 && t < q + 10) || t > 240; if (c.glow()) c.glowAt([xs, ys + 1, 1.2], 1.2 + 1.2 * power, GOLD, 0.25 + 0.5 * power * (t > 46 ? 1 : 0));
      under(c, 0.55 + 0.5 * power, () => K.figure(c, 'sun', [xs, ys, 1.3], t < 52 ? 0 : -Math.PI / 2, rising ? { raiseR: 2.9, raiseL: 2.6, legR: 0.3, legL: -0.3 } : t > 46 ? { raiseR: 1.2, raiseL: 1.2, headPitch: -0.6 } : { legR: 0.6 * Math.sin(t * 0.4), legL: -0.6 * Math.sin(t * 0.4) }));
      ['aur', 'shift', 'walker'].forEach((w, i) => { const e = i * 0.95, up = [[0, -8.4 - e, 0], [26, -2.6 - e * 0.8, 0], [58, -2.6 - e * 0.8, 0], [76, 3.6 - e, 0.4], [92, 4.1 - e * 0.5, 4], [104, 2.6 + e * 0.6, 4], [128, 2.6 + e * 0.6, 4], [146, -3.6 + e, 4.4], [164, -4.1 + e * 0.5, 8], [176, -2.6 - e * 0.6, 8], [270, -2.6 - e * 0.6, 8], [292, -2.8 - e * 0.6, 12]], q = keys(t, up.map(([a, x, y]) => [a, [x, y, 1.8 + 0.5 * (i % 2)]])), q1 = keys(t + 1, up.map(([a, x, y]) => [a, [x, y, 1.8 + 0.5 * (i % 2)]])), go = Math.abs(q1[0] - q[0]) + Math.abs(q1[1] - q[1]) > 0.02, sw = go ? 0.8 * Math.sin(t * 0.8 + i) : 0, turning = i === 0 && TURN.some(a => t > a - 8 && t < a + 12); under(c, 0.9, () => K.figure(c, w, q, q1[0] >= q[0] ? 0 : Math.PI, { legR: sw, legL: -sw, raiseR: turning ? 1.5 : -sw * 0.7, raiseL: turning ? 1.5 : sw * 0.7 })); });
    },
  }));

  // ---- 1
  scenes.push(scene({
    id: 'him', name: 'The keeper', kind: 'Blind, and he knows every board', length: 220,
    cam: { target: [1.5, 1.9, 4.2], yaw: 2.75, pitch: 0.1, dist: 8.2 },
    about: 'He was somebody’s lighthouse keeper once, coat and hat and all, and the hole mixed him with something else. His eyes haven’t opened in years. He feels his way with a brass pole, a tap to the left and a tap to the right, and he has never once walked into anything. Then the lamp comes round, and for as long as it is on you, he can see.',
    beats: [[0, 'Tap. Tap. He goes round the lamp room with the pole before him.'], [84, 'He stops, and puts his hand out toward the glass, as you would to a stove.'], [128, 'The light comes round over him, and over you. His head comes round with it.'], [176, 'It has gone past. He has lost you again.']],
    build: ['3.6 blocks tall and thin. His weight is always on the back foot, with the pole doing the looking.', 'His eyes stay shut for the whole fight but once.', 'He never hurries. What is quick about him is only ever what comes out of the light.'],
    draw(c, t) {
      const a = 1.3 + 0.0042 * Math.min(t, 84) + 0, walk = 1 - smooth(74, 88, t), pos = polar(a + 0, 4.4), yaw = a + Math.PI / 2 - 0.0 + smooth(86, 104, t) * 1.35, light = -2.9 + 0.034 * t, tap = Math.sin(t * 0.16);
      const you = [4.6, 0, 7.2], on = seen(O, light, 0.24, you), him = seen(O, light, 0.24, pos);
      const p = paces(breath(act(t, [[0, {}], [84, {}], [104, { hl: [1.25, 2.5, -0.35], open: 0, look: [-0.35, 0.05], chest: [0.32, 2.72, 0], pole: [0.1, -1, 0.05] }], [138, {}], [152, { look: [-1.5, 0.12], head: [0.4, 3.35, -0.2] }], [176, {}], [200, { hl: [0.35, 1.35, -0.7], look: [0, 0.25], head: [0.55, 3.2, 0], chest: [0.2, 2.78, 0] }]]), t), t, walk);
      if (walk > 0.05) p.pole = [0.62, -1, 0.42 * tap * walk];
      keeper(c, pos, yaw, p, t, 0.62 + 0.5 * him);
      lens(c, O, light, 1, on, t); beam(c, O, light, 0.24, 1, [...posts, [pos, 0.4], [you, 0.3]]);
      guest(c, 'sun', [you, face(you, pos), {}], 0.55 + 0.6 * on);
      for (let i = 0; i < 3; i++) if (c.glow() && walk > 0.5) { const s = (t * 0.16 / Math.PI - 0.5 + i) % 3, q = s < 0 ? s + 3 : s; }
    },
  }));

  // ---- 2
  scenes.push(scene({
    id: 'eye', name: 'The lamp is his eye', kind: 'His one rule', length: 236, cam: CAM,
    about: 'He sees what the light touches, and nothing else. In the light he knows exactly where you are, across the whole room. Out of it you could stand behind him and he wouldn’t know. So the fight is about where the light is: the four iron posts throw shadows, and so does whoever stands in front of you.',
    beats: [[0, 'It goes round slowly. The black in the middle of the glass is what is looking.'], [52, 'One of you is behind a post. It goes over them.'], [104, 'One of you isn’t. The black goes small, and he turns his head.'], [150, 'Somebody else’s shadow is as good as a post.']],
    build: ['One turn takes 12 seconds in the first part. The light is 28 degrees wide.', 'What the light touches is worked out on the server, and drawn from the same numbers: a shadow you can see is a shadow you are safe in.', 'Nobody has to be told: the black turns to whoever it has found, and narrows.'],
    draw(c, t) {
      const at = [[[7.0, 0, 7.0], 'shift'], [[-3.2, 0, 7.4], 'aur'], [[-8.0, 0, -2.6], 'walker'], [[-9.4, 0, -3.1], 'sun']], light = 0.2 + 0.0165 * t, things = [...posts, ...at.map(([p]) => [p, 0.36])], him = polar(-1.15, 4.3);
      let found = 0, who = null; at.forEach(([p, w]) => { const s = seen(O, light, 0.245, p, [...posts, ...at.filter(q => q[0] !== p).map(([q]) => [q, 0.36])]); if (s > found) { found = s; who = p; } guest(c, w, [p, face(p, O), {}], 0.55 + 0.6 * s); });
      const yaw = -1.15 + Math.PI, turn = who ? clamp(wrap(face(him, who) - yaw), -1.5, 1.5) : 0, p = breath({ ...REST, look: [turn * found, 0.2 - 0.1 * found], head: [0.55, 3.2 + 0.15 * found, 0] }, t);
      keeper(c, him, yaw + turn * found * 0.5, p, t); lens(c, O, light, 1, found, t); beam(c, O, light, 0.245, 1, things);
    },
  }));

  // ---- 3
  scenes.push(scene({
    id: 'reach', name: 'He can reach whatever it touches', kind: 'His strike', length: 150, cam: { target: [2.4, 1.5, 0.8], yaw: 1.2, pitch: 0.27, dist: 11 },
    options: [{ key: 'you', label: 'You', values: [['stand', 'Stand in it'], ['post', 'Get behind a post'], ['step', 'Step aside']] }],
    about: 'When it has found you the lamp stops, and the light closes on you. He puts his hand into it where he stands, and it comes out over your head. Distance is nothing to him. But he strikes at where the light has you: break the light and he has nothing to hit.',
    beats: [[0, 'The lamp comes round.'], [30, 'It has found you, and it stops.'], [44, 'He reaches into the light. The ring fills as it comes.'], [74, 'The hook lands.'], [92, 'His arm is still in there: hit him now.']],
    build: ['1.5 seconds from the first ring to the hook. It fills exactly as it lands.', 'Get anything between you and the lamp before then and the ring goes out, his hand comes back empty, and he feels about for you: a two second opening.', 'If it lands, he is held by his own arm for a second and a half.'],
    draw(c, t) {
      const you = this.opt.you, start = [7.6, 0, 3.4], post = POSTS[0], behind = polar(Math.PI / 4, 7.7), to = you === 'post' ? behind : you === 'step' ? [8.6, 0, -1.6] : start;
      const r = runner(t, you === 'stand' ? [[0, start]] : [[0, start], [42, start], [64, to, 'soft']], { yaw: Math.PI, face: undefined }), home = Math.atan2(3.4, 7.6), light = lerp1(home - 0.95, home, smooth(0, 32, t)) + 0, w = lerp1(0.245, 0.085, smooth(34, 56, t) * (1 - smooth(112, 130, t)));
      const things = [...posts], got = seen(O, light, w + 0.02, r[0], things), safe = you !== 'stand' && t > 58, him = polar(3.6, 4.2), yaw = face(him, start), hit = 74, lands = you === 'stand';
      const p = breath(act(t, [[0, {}], [30, {}], [38, { look: [0, 0.05], head: [0.5, 3.4, 0] }], [50, { hr: [1.35, 2.75, 0.45], chest: [0.35, 2.75, 0.1] }], ...(lands ? [[70, { hr: [0.9, 3.4, 0.5], chest: [0.05, 2.85, 0] }], [74, { hr: [1.75, 1.7, 0.2], chest: [0.75, 2.5, 0], head: [1.1, 2.8, 0], hip: [0.15, 1.6, 0], fr: [0.7, 0, 0.3] }, 'hit'], [104, {}], [126, { ...REST }]] : [[62, { hr: [1.5, 2.5, 0.3] }], [74, { hr: [1.5, 1.7, 0.9], chest: [0.5, 2.6, 0.2], look: [0.5, 0.4] }], [92, { hr: [1.4, 1.5, -0.4], look: [-0.5, 0.4], chest: [0.5, 2.6, -0.2] }], [112, { hr: [1.4, 1.6, 0.7], look: [0.4, 0.4] }], [132, { ...REST }]])]), t);
      const inIt = smooth(44, 50, t) * (1 - smooth(lands ? 98 : 60, lands ? 106 : 66, t)), h = keeper(c, him, yaw, { ...p, has: inIt > 0.5 ? 1 : 0 }, t); if (inIt > 0) slit(c, add(h.hR, h.dir([0.12, 0, 0])), h.dir([1, 0, 0]), 0.62, inIt, t);
      lens(c, O, light, 1, Math.max(got, smooth(30, 36, t) * (1 - smooth(56, 70, t) * (safe ? 1 : 0))), t); beam(c, O, light, w, 1, [...things, [r[0], 0.3]]);
      if (lands) { mark(c, start, clamp((t - 44) / 30, 0, 1)); strike(c, start, O, t, 46, hit, 106); } else { mark(c, start, clamp((t - 44) / 30, 0, 1) * (t < 60 ? 1 : 0)); if (c.glow() && t < 66) slit(c, add(start, [-0.9, 3.5, -0.5]), [1, -0.7, 0.4], 1.25, smooth(46, 53, t) * (1 - smooth(58, 66, t)), t); if (c.soft() && t < 66) slit(c, add(start, [-0.9, 3.5, -0.5]), [1, -0.7, 0.4], 1.25, smooth(46, 53, t) * (1 - smooth(58, 66, t)), t); }
      const flung = lands ? smooth(74, 86, t) : 0; guest(c, 'shift', [add(r[0], [1.6 * flung, 0.9 * Math.sin(flung * Math.PI), 0.7 * flung]), lands ? home + Math.PI : r[1], r[2]], 0.55 + 0.6 * got, lands && t > 74 ? { tumble: -1.45 * flung, hurt: 1 - smooth(74, 96, t), raiseR: 1.4, raiseL: 1.2 } : {});
      const fr = runner(t, [[0, [-1.5, 0, 6.5]], [80, [-1.5, 0, 6.5]], [96, add(him, [1.3, 0, 1.2]), 'in']], { yaw: -1.2 }); guest(c, 'walker', [fr[0], t > 96 ? face(fr[0], him) : fr[1], fr[2]], 0.55, t > 96 ? { raiseR: 1.4 + Math.sin(t * 0.6), lean: 0.2 } : {});
    },
  }));

  // ---- 4
  scenes.push(scene({
    id: 'round', name: 'Round with the lamp', kind: 'The whole room at once', length: 190, cam: CAM,
    options: [{ key: 'you', label: 'You', values: [['jump', 'Jump it'], ['stay', 'Stand there']] }],
    about: 'He hooks his pole into the brass of the lamp and leans, and the lamp takes it round: four blocks of pole at the height of your knees, just behind the light. So the light is the warning, and you jump as it leaves you. Then it stops with a clunk, and comes back the other way.',
    beats: [[0, 'He sets the hook in the lamp’s foot.'], [26, 'Round it goes, a little behind the light.'], [94, 'Clunk.'], [104, 'And back, faster.'], [160, 'He pulls it out. He is leaning on nothing, and it shows.']],
    build: ['The pole runs 14 degrees behind the light on the way out. On the way back it runs in front of it: that is the trick, and it is only ever done after the clunk.', 'Behind a post you’re safe from his eye, and not from the pole.', 'Two rounds in the first part, three with a second stop in the last.'],
    draw(c, t) {
      const a0 = -1.9, there = smooth(26, 40, t) * 0 + clamp((t - 26) / 68, 0, 1), back = ease.soft(clamp((t - 104) / 48, 0, 1)), sweep = a0 + TAU * 0.92 * ease.soft(there) - TAU * 0.92 * back, dirn = t < 99 ? 1 : -1, bar = sweep - 0.27 + 0 * dirn;
      const who = [['shift', polar(0.9, 5.4)], ['aur', polar(2.7, 7.2)], ['walker', polar(-0.4, 7.6)]], things = [...posts, ...who.map(([, p]) => [p, 0.32])]; let best = 0;
      const legs = [], him = polar(bar - 0.5, 2.6), k = smooth(8, 24, t) * (1 - smooth(156, 166, t));
      who.forEach(([w, p]) => {
        const at = angle(p), crossing = f => wrap(f - at), now = crossing(bar), jump = this.opt.you === 'jump' && k > 0.9 ? Math.max(0, 1 - Math.abs(now) / 0.42) : 0, s = seen(O, sweep, 0.245, p); best = Math.max(best, s);
        let hitAt = -1; if (this.opt.you === 'stay' && t > 30) for (let q = 30; q <= t; q++) { const b = a0 + TAU * 0.92 * ease.soft(clamp((q - 26) / 68, 0, 1)) - 0.27; if (q < 94 && Math.abs(wrap(b - at)) < 0.07 && len(p) < 6.6) { hitAt = q; break; } }
        const fl = hitAt < 0 ? 0 : clamp((t - hitAt) / 16, 0, 1), d = polar(at + Math.PI / 2, 2.6 * ease.out(fl));
        guest(c, w, [add(add(p, d), [0, 1.35 * Math.sin(jump * Math.PI / 2) + 0.8 * Math.sin(fl * Math.PI), 0]), at + Math.PI, {}], 0.55 + 0.6 * s, jump ? { legR: 0.9 * jump, legL: 0.5 * jump, raiseR: -0.7 * jump, raiseL: -0.5 * jump } : fl ? { tumble: 1.45 * fl, hurt: 1 - fl * 0.7 } : {});
        if (hitAt >= 0) flash(c, add(p, [0, 0.7, 0]), hitAt, t, LAMP, 0.8);
      });
      const yaw = bar - 0.5 + Math.PI / 2 * 0.55, p = breath(act(t, [[0, {}], [16, { hr: [1.5, 0.9, 0.2], hl: [1.3, 0.9, -0.3], chest: [0.75, 2.25, 0], hip: [0, 1.5, 0], head: [1.15, 2.5, 0], fr: [0.5, 0, 0.4], fl: [-0.8, 0, -0.3], has: 1 }], [156, {}], [164, { chest: [1.0, 2.0, 0.1], head: [1.4, 2.1, 0], has: 0, hr: [1.6, 0.7, 0.4], pole: [0.9, -0.4, 0.5] }, 'in'], [188, {}]]), t);
      keeper(c, him, yaw, paces(p, t * 1.6, k * (Math.abs(t - 99) < 5 ? 0 : 0.8)), t);
      if (k > 0) under(c, 0.8, () => { const n = polar(bar, 1); pole(c, add([0, 0.62, 0], mul(n, 6.2)), mul(n, -1), 0.2, 5.2, 1.1); });
      if (k > 0.8 && c.glow() && Math.abs(t - 99) > 5) for (let i = 0; i < 7; i++) { const q = bar - dirn * 0.055 * i, q1 = q - dirn * 0.055, al = 0.34 * (1 - i / 7); c.quad(polar(q, 1.6, 0.6), polar(q, 6.2, 0.6), polar(q1, 6.2, 0.6), polar(q1, 1.6, 0.6), REACH, al * 0.4, al, al, al * 0.4); }
      lens(c, O, sweep, 1, best * 0.4, t); beam(c, O, sweep, 0.245, 1, things); burst(c, polar(sweep, 1.4, 0.6), 94, t, 12, 5, BRASS, 0.14, 0.06);
    },
  }));

  // ---- 5
  scenes.push(scene({
    id: 'face', name: 'Show him his own face', kind: 'How you open him up', length: 200, cam: { target: [1.5, 1.4, 1.6], yaw: 1.18, pitch: 0.28, dist: 9.8 },
    options: [{ key: 'how', label: 'With', values: [['mirror', 'A mirror'], ['seam', 'Worldwalking'], ['curtain', 'Aurora']] }],
    about: 'You have turned mirrors on every floor on the way up, and there are three left in here. Get one round as the light crosses it, and the light goes to him. He sees what the lamp sees: a tall thing in a dead man’s coat. He stops where he is. He puts his hand up to its face, and it is his.',
    beats: [[0, 'The light is on its way to the mirror.'], [38, 'Somebody turns it.'], [58, 'It is on him, and he is looking at himself.'], [82, 'His hand goes to his face.'], [96, 'Five seconds. Everybody.'], [176, 'He breaks the mirror. There are two left.']],
    build: ['Five seconds in which he does nothing and takes double. Each mirror works once; a power that turns light can do it again every 40 seconds.', 'What turns it: a mirror, a seam (in on one side, out on the other), Aurora’s curtain, ice, still water, a lie of Mirage’s.', 'He never makes a sound in it. The room does: the lamp ticks.'],
    draw(c, t) {
      const how = this.opt.how, m = how === 'mirror' ? MIRRORS[0] : [8.4, 0, 3.2], him = [-1.6, 0, 6.4], home = angle(m), light = lerp1(home - 1.1, home, smooth(0, 40, t)) + 0.9 * smooth(176, 200, t), to = face(m, him), turn = smooth(34, 56, t), out = 1 - smooth(174, 179, t), on = turn * out, mf = lerp1(home + Math.PI + 0.9, (wrap(home + Math.PI - to) / 2 + to), turn);
      const yaw = face(him, m), mid = [m[0], 0, m[2]];
      const p = breath(act(t, [[0, {}], [54, {}], [62, { look: [0, 0.02], head: [0.42, 3.42, 0], chest: [0.05, 2.9, 0], pole: [0.2, -1, 0.3] }, 'out'], [78, {}], [94, { hl: [0.92, 3.3, -0.1], open: 0.2, head: [0.4, 3.3, 0] }], [130, { look: [0.12, 0.05] }], [164, {}], [170, { hr: [0.2, 3.6, 0.9], chest: [-0.1, 2.85, 0.1], hl: [0.6, 2.4, -0.7], pole: [-0.6, 0.6, 0.2] }], [176, { hr: [1.7, 2.1, 0.3], chest: [0.7, 2.5, 0], pole: [1, -0.05, 0], head: [1.0, 2.9, 0] }, 'hit'], [194, { ...REST }]]), t), sh = 0.02 * Math.sin(t * 2.1) * on;
      const h = keeper(c, add(him, [sh, 0, 0]), yaw, p, t, 0.62 + 0.55 * on, t > 98 && t < 172 ? 0.5 * Math.max(0, Math.sin(t * 0.8)) : 0);
      lens(c, O, light, 1, 0.9 * on, t); beam(c, O, light, 0.2, 1, [...posts, [m, how === 'mirror' ? 0.85 : 1.1]]);
      if (on > 0.02) beam(c, add(m, polar(to, 0.35)), to, 0.17, on, [[him, 0.42], ...posts], LAMP, WALL, 0.3);
      if (how === 'mirror') { if (t < 178) mirror(c, m, mf, on); else { under(c, 0.6, () => c.solid() && c.box([m[0], 0.6, m[2]], 0.1, 0.6, 0.1, mf, 0, 0, BRASS, 1)); } burst(c, add(m, [0, 1.9, 0]), 178, t, 34, 9, [0.75, 0.86, 0.9], 0.24, 0.13); }
      else if (how === 'seam') { slit(c, add(m, [0, 1.6, 0]), polar(home + Math.PI, 1), 1.7, smooth(30, 44, t) * out, t); slit(c, add(m, add(polar(to, 0.5), [0, 1.6, 0])), polar(to, 1), 1.7, smooth(34, 48, t) * out, t); }
      else if (c.glow() || c.soft()) for (let i = 0; i < 16; i++) { const q = (i - 8) * 0.17, a = home + Math.PI + 0.5, side = polar(a + Math.PI / 2, 1), w = 0.22 * Math.sin(i * 0.9 + t * 0.12), at = add(m, add(mul(side, q), polar(a, w))), nx = add(m, add(mul(side, q + 0.17), polar(a, 0.22 * Math.sin((i + 1) * 0.9 + t * 0.12)))), k = smooth(28, 46, t) * out, col = mixc([0.3, 0.9, 0.65], [0.55, 0.4, 0.95], i / 16); c.quad(at, nx, add(nx, [0, 3.4, 0]), add(at, [0, 3.4, 0]), col, 0.5 * k, 0.5 * k, 0.08 * k, 0.08 * k); }
      const hand = how === 'mirror' ? add(m, polar(home + 1.2, 1.1)) : add(m, polar(home - 1.5, 1.6)), one = how === 'mirror' ? 'shift' : how === 'seam' ? 'walker' : 'aur';
      guest(c, one, [hand, face(hand, m), {}], 0.75, { raiseR: 1.3 * smooth(26, 36, t), raiseL: how === 'mirror' ? 1.3 * smooth(26, 36, t) : 0, lean: 0.2 * smooth(30, 36, t) * (1 - smooth(52, 60, t)) });
      [['sun', [-5.6, 0, 8.4], [-2.7, 0, 7.3]], ['heavy', [-6.4, 0, 3.4], [-2.7, 0, 5.4]]].forEach(([w, a, b], i) => { const s = runner(t, [[0, a], [70 + i * 6, a], [94 + i * 4, b, 'in'], [172, b], [186, a, 'out']], { yaw: 0.2 }), near = t > 98 && t < 172; if (near) s[1] = face(s[0], him); guest(c, w, s, 0.7, near ? { raiseR: 1.3 + Math.sin(t * 0.5 + i * 2), lean: 0.22 } : {}); if (near) for (let j = 0; j < 4; j++) flash(c, add(him, [0.3 * (i ? 1 : -1), 1.7 + 0.3 * j, 0.2]), 100 + j * 18 + i * 8, t, LAMP, 0.4); });
    },
  }));

  // ---- 6
  scenes.push(scene({
    id: 'home', name: 'They find their way home by it', kind: 'His friends', length: 190, cam: { target: [2.8, 1.5, 0.6], yaw: 1.3, pitch: 0.28, dist: 12.4 },
    options: [{ key: 'way', label: 'The lamp', values: [['out', 'Shines out at the land'], ['wall', 'Turned on the iron door']] }],
    about: 'While the light goes out through the glass, the Endborn out there can follow it in: they walk up it as if it were a road, and step through. Turn the lamp to where there is no glass and there is no road.',
    beats: [[0, 'He holds the lamp still, out over the land.'], [30, 'Something is coming up the light.'], [84, 'It is in the room.'], [110, 'And there is another behind it.']],
    build: ['Two at a time, never more than five in the room.', 'The lamp can be turned by hand (it takes two), held by Heavyweight, or stuck fast by Entropy. Whoever is on the light when it moves falls off it, outside.', 'It is how they all get home. That matters when he is dead: nobody comes up it any more, and they are out there.'],
    draw(c, t) {
      const wall = this.opt.way === 'wall', a = 0.15 + (wall ? 1.75 * smooth(46, 74, t) : 0), him = polar(-2.3, 3.6), yaw = face(him, polar(0.15, 9)), k = 1;
      if (c.solid() && true) under(c, 0.45, () => { const q = 1.9; c.box(polar(q, WALL, 2.4), 0.2, 2.4, 1.6, q, 0, 0, mul(IRON, 1.3), 1); for (let i = 0; i < 4; i++) c.box(polar(q, WALL - 0.22, 0.8 + i * 1.1), 0.05, 0.12, 1.5, q, 0, 0, BRASS, 1); });
      const p = breath(act(t, [[0, { hl: [1.4, 2.5, -0.4], open: 1, look: [0, 0] }], [100, {}]]), t); keeper(c, him, yaw, p, t); lens(c, O, a, 1, 0.1, t); beam(c, O, a, 0.2, 1, posts);
      // out over the land
      if (c.glow()) { const go = wall ? 1 - smooth(46, 60, t) : 1; for (let i = -4; i < 4; i++) { const q0 = a + i * 0.05, q1 = q0 + 0.05, e = 1 - Math.abs(i + 0.5) / 5; c.quad(polar(q0, WALL + 0.3, 0.8), polar(q1, WALL + 0.3, 0.8), polar(q1, 46, -7), polar(q0, 46, -7), LAMP, 0.3 * e * go, 0.3 * e * go, 0, 0); c.quad(polar(q0, WALL + 0.3, 3.7), polar(q1, WALL + 0.3, 3.7), polar(q1, 46, 3), polar(q0, 46, 3), LAMP, 0.12 * e * go, 0.12 * e * go, 0, 0); } }
      [[0, 0.06], [44, -0.09], [96, 0.02]].forEach(([w, off], i) => {
        const start = 20 + w, s = clamp((t - start) / 74, 0, 1); if (t < start) return; const r = lerp1(38, 6.8, s), y = r > WALL ? -(r - WALL) * 0.2 : 0, fell = wall && r > WALL - 0.5 && t > 48 ? clamp((t - 48) / 26, 0, 1) : 0; if (wall && t < 48 && false) return; if (wall && start > 46) return;
        const rr = wall ? lerp1(38, 6.8, clamp((Math.min(t, 48) - start) / 74, 0, 1)) : r, at = polar(0.15 + off, rr, (rr > WALL ? -(rr - WALL) * 0.2 : 0) - 9 * fell * fell), sw = Math.sin(t * 0.5 + i) * (s < 1 ? 0.8 : 0);
        under(c, 0.95, () => { K.figure(c, 'gone', at, 0.15 + Math.PI, { legR: sw, legL: -sw, raiseR: 0.9 * smooth(0.7, 1, s), raiseL: 0.7 * smooth(0.7, 1, s), lean: 0.15, tumble: 1.6 * fell }); });
        if (c.glow()) { c.glowAt(add(at, [0, 1.6, 0]), 0.7, REACH, 0.7 * (1 - fell)); if (Math.abs(rr - WALL) < 1.6) slit(c, polar(0.15 + off, WALL + 0.2, 1.2), polar(0.15, 1), 1.3, 1 - Math.abs(rr - WALL) / 1.6, t); } else if (c.soft() && Math.abs(rr - WALL) < 1.6) slit(c, polar(0.15 + off, WALL + 0.2, 1.2), polar(0.15, 1), 1.3, 1 - Math.abs(rr - WALL) / 1.6, t);
      });
      const push = wall ? smooth(40, 46, t) * (1 - smooth(76, 84, t)) : 0; [['heavy', 2.5, 2.1], ['aur', 3.3, 2.2]].forEach(([w, q, r], i) => { const at = wall ? polar(q + (a - 0.15) * 1 - 0.9, r) : polar(q - 0.9 + (i ? 0.3 : 0), 5); guest(c, w, [at, wall ? angle(at) + Math.PI / 2 * 0.8 : face(at, polar(0.15, 9)), {}], 0.7, push > 0 ? { raiseR: 1.45, raiseL: 1.45, lean: 0.42 * push, legR: Math.sin(t * 0.4) * 0.6, legL: -Math.sin(t * 0.4) * 0.6 } : {}); });
    },
  }));

  // ---- 7
  scenes.push(scene({
    id: 'takes', name: 'He takes it out', kind: 'The second part begins', length: 210, cam: { target: [0.6, 1.7, 0.4], yaw: 1.35, pitch: 0.2, dist: 10.5 },
    about: 'He has been hurt enough to stop trusting the room. He puts both arms round the lens, lifts it out of the lamp, and holds it against his coat. Now the room is dark, and the light goes where he goes. The posts still throw shadows, but they move with him.',
    beats: [[0, 'He walks up to the lamp.'], [44, 'Both arms round it.'], [66, 'Out it comes. The room goes dark.'], [100, 'He looks for you with it.'], [160, 'And he comes after you.']],
    build: ['At 60% of his health. Nothing hurts him from the moment his arms are round it until he turns: 3 seconds.', 'The light is 40 degrees wide now, and turns as fast as he does. He can’t see behind him, and he knows it: every few seconds he turns right round.', 'Nobody can come up the light any more: it never stays out of the window long enough.'],
    draw(c, t) {
      const out = smooth(66, 86, t), walk0 = 1 - smooth(30, 42, t), go = smooth(158, 170, t), pos = keys(t, [[0, [4.6, 0, -2.6]], [40, [2.2, 0, -0.7]], [70, [2.2, 0, -0.7]], [92, [3.2, 0, -1.6]], [158, [3.2, 0, -1.6]], [210, [0.8, 0, -4.6]]]), look = keys(t, [[0, Math.PI - 0.3], [70, Math.PI - 0.3], [100, Math.PI + 0.9], [126, Math.PI - 1.4], [152, Math.PI + 0.72], [210, Math.PI + 0.72]]);
      const p = paces(breath(act(t, [[0, { pole: [0.6, -1, 0] }], [40, {}], [54, { hr: [1.75, 2.5, 0.75], hl: [1.75, 2.5, -0.75], chest: [0.5, 2.7, 0], head: [0.75, 3.3, 0], has: 1 }], [66, {}], [84, { hr: [1.05, 2.0, 0.2], hl: [1.0, 1.72, -0.12], chest: [-0.05, 2.75, 0], head: [0.25, 3.3, 0], look: [0, 0.1] }, 'out'], [100, { ...REST, ...HOLDS }], [140, {}]]), t), t, Math.max(walk0, go) * 0.9);
      const w = lerp1(0.245, 0.36, out), dead = smooth(58, 70, t) * (1 - smooth(92, 104, t)), who = [['shift', [-2.4, 0, -6.6]], ['aur', [-5.8, 0, 3.6]], ['walker', [-7.4, 0, -0.6]]];
      keeper(c, pos, look, p, t, 0.62 + 0.25 * out);
      if (t < 66) { lens(c, O, look, 1 - 0.7 * dead, 0, t); beam(c, O, 0.6 + 0.012 * t, 0.245, 1 - dead, posts); who.forEach(([k, q]) => guest(c, k, [q, face(q, pos), {}], 0.55)); }
      else { const lift = keys(t, [[66, [0, TOP, 0]], [80, [0, TOP + 0.9, 0]], [96, [0, 2.2, 0]]]), hold = smooth(78, 96, t), hand = add(pos, K.mv(K.rotY(-look), [0.82, 0, -0.3])), at = lerp([0, 0, 0], hand, hold), size = lerp1(1, HELD, smooth(66, 94, t)); lens(c, [at[0], lift[1] - TOP * size, at[2]], look, 0.35 + 0.65 * smooth(94, 104, t), 0, t, size); const o = add(at, polar(look, 0.3)), k = smooth(94, 104, t); beam(c, o, look, w, k, posts, LAMP, WALL, 0.5); who.forEach(([kk, q]) => { const s = k * seen(o, look, w, q); guest(c, kk, [q, face(q, pos), {}], 0.5 + 0.6 * s); }); }
    },
  }));

  // ---- 8
  scenes.push(scene({
    id: 'burn', name: 'Burning glass', kind: 'He gathers it', length: 180, cam: { target: [1.4, 0.9, 1.2], yaw: 1.45, pitch: 0.4, dist: 11 },
    options: [{ key: 'you', label: 'You', values: [['run', 'Run'], ['post', 'Round a post'], ['sun', 'Sunborn steps in']] }],
    about: 'He tips the lens, and all that light comes down to one white point on the boards. It follows you at a run, and what it crosses goes on burning. It can’t go through a post. And there’s one of you who has been waiting all night for somebody to do exactly this.',
    beats: [[0, 'The light draws in to a point.'], [30, 'It comes after you.'], [90, 'It burns whatever it stops on.'], [150, 'He lets it go wide again. While it is wide it is weak: go now.']],
    build: ['The point runs a little faster than a walk and a little slower than a sprint. It burns 5 blocks behind it for 6 seconds.', 'Against Sunborn it is no attack at all: it fills their Daylight for as long as he keeps it on them. He learns that, once, and never does it to them again.', 'A post that has been burned glows for ten seconds, and is no good to hide behind until it is dark again.'],
    draw(c, t) {
      const you = this.opt.you, him = [-4.2, 0, -2.4], path = you === 'post' ? [[0, [2.4, 0, -2]], [30, [2.4, 0, -2]], [62, [6.9, 0, 1.6]], [88, [6.4, 0, 6.6]], [180, [6.4, 0, 6.6]]] : you === 'sun' ? [[0, [2.4, 0, -2]], [30, [2.4, 0, -2]], [70, [5.2, 0, 2.2]], [110, [2.6, 0, 6.2]], [180, [0.6, 0, 7.6]]] : [[0, [2.4, 0, -2]], [30, [2.4, 0, -2]], [70, [6.8, 0, 0.6]], [104, [3.2, 0, 4.0]], [150, [-1.2, 0, 6.8]], [180, [-2.2, 0, 7.8]]];
      const flat = path.map(([a, q]) => [a, q, 'line']), body = runner(t, flat, { yaw: Math.PI }), late = f => f < 30 ? [1.2, 0, -2.2] : keys(f - 11, flat); let P = late(t); const stop = you === 'post' ? POSTS[0] : null, drinks = you === 'sun' ? smooth(66, 74, t) * (1 - smooth(140, 150, t)) : 0, sun = you === 'sun' ? runner(t, [[0, [5.6, 0, 6.6]], [44, [5.6, 0, 6.6]], [68, [3.6, 0, 1.6], 'in']], { yaw: -2 }) : null;
      if (stop && t > 66) P = add(stop, mul(norm(sub(him, stop)), 0.45)); if (sun && t > 66) P = sun[0]; const wide = smooth(150, 164, t), k = smooth(8, 26, t) * (1 - wide), look = face(him, P), yaw = look;
      const p = breath(act(t, [[0, { ...HOLDS }], [20, { hl: [1.15, 2.1, -0.2], hr: [1.05, 2.35, 0.3], chest: [0.35, 2.7, 0], head: [0.6, 3.25, 0], has: 1 }], [150, {}], [164, { ...REST, ...HOLDS, has: 0 }]]), t); keeper(c, him, yaw, p, t, 0.8); const o = carried(c, him, yaw, look, 1, 0.8 * k, t, 2.35), from = [o[0], 2.35, o[2]];
      if (k < 1) beam(c, o, look, lerp1(0.05, 0.36, 1 - k), (1 - k) * 0.9, posts, LAMP, WALL, 0.4);
      const y = stop && t > 66 ? 1.1 : sun && t > 66 ? 1.35 : 0.08, hit = [P[0], y, P[2]];
      if (c.glow() && k > 0) { const s = [-Math.sin(look), 0, Math.cos(look)]; for (const [w, a] of [[0.62, 0.3], [0.36, 0.42], [0.14, 0.7]]) { c.quad(add(from, mul(s, w)), add(from, mul(s, -w)), hit, hit, LAMP, a * k * 0.6, a * k * 0.6, a * k, a * k); c.quad(add(from, [0, w, 0]), add(from, [0, -w, 0]), hit, hit, LAMP, a * k * 0.6, a * k * 0.6, a * k, a * k); } c.glowAt(hit, 1.7, LAMP, 0.9 * k); c.glowAt(hit, 3.4, rgb(0xff8a3c), 0.4 * k * (1 - drinks)); if (!stop && !sun || t < 66) c.ring([P[0], 0.08, P[2]], UP, 0.55, 0.16, 0, TAU, LAMP, k); }
      // what it has crossed
      for (let f = 30; f < Math.min(t, stop || sun ? 66 : 150); f += 2) { const q = late(f), age = t - f, a = Math.min(1, age / 4) * (1 - smooth(70, 110, age)); if (a <= 0) continue; if (c.soft()) c.disc([q[0], 0.05, q[2]], UP, 0.55, [0.04, 0.02, 0.01], 0.75 * a, 0); if (c.glow()) { const h = (0.45 + 0.35 * hash(f, 2)) * a * (0.8 + 0.2 * Math.sin(t * 0.6 + f)), e = polar(f * 1.9, 0.16); c.tri(add(q, e), sub(q, e), add(q, [0.05 * Math.sin(t * 0.3 + f), h * 1.5, 0]), rgb(0xff8a3c), 0.85 * a, 0.85 * a, 0); c.glowAt([q[0], 0.12, q[2]], 0.75, rgb(0xff6a2a), 0.45 * a); } }
      if (stop && t > 66 && c.glow()) { const heat = smooth(66, 100, t) * (1 - 0.6 * smooth(150, 180, t)); c.glowAt(hit, 1.5, rgb(0xff5a2a), 0.7 * heat); c.quad(add(hit, [-0.3, -1, 0.3]), add(hit, [0.3, -1, -0.3]), add(hit, [0.3, 1.2, -0.3]), add(hit, [-0.3, 1.2, 0.3]), rgb(0xff5a2a), 0.5 * heat, 0.5 * heat, 0.1, 0.1); }
      guest(c, 'shift', body, 0.7); if (sun) { guest(c, 'sun', [sun[0], t > 66 ? face(sun[0], him) : sun[1], sun[2]], 0.6 + 0.6 * drinks, t > 62 ? { raiseR: 1.5, raiseL: 1.5, spreadR: 0.4, spreadL: 0.4, lean: -0.12 } : {}); if (c.glow() && drinks > 0) { const full = smooth(70, 140, t); c.glowAt(add(sun[0], [0, 1.1, 0]), 1.6 + 2.2 * full, GOLD, (0.35 + 0.5 * full) * drinks); for (let i = 0; i < 5; i++) { const q = (t * 0.03 + i / 5) % 1; c.ring(add(sun[0], [0, 1.2, 0]), norm(sub(him, sun[0])), 1.5 * (1 - q) + 0.1, 0.12, 0, TAU, GOLD, 0.8 * q * drinks); } } }
    },
  }));

  // ---- 9
  scenes.push(scene({
    id: 'pull', name: 'The long hook', kind: 'He brings you to him', length: 170, cam: { target: [0.9, 1.2, 0.2], yaw: 1.42, pitch: 0.3, dist: 10 },
    options: [{ key: 'help', label: 'A friend', values: [['no', 'Nobody helps'], ['yes', 'Steps into the light']] }],
    about: 'Lit, and too far off to hit? He puts the pole through the light, and the hook comes out behind you. It has you by the collar, and in you go: out of the light there, and out of it again at his feet. But he is holding on to somebody he can only see while the light is on them.',
    beats: [[0, 'The light is on you.'], [28, 'The hook comes out of it behind you.'], [50, 'It has you.'], [66, 'Through.'], [84, 'At his feet, with his foot coming down.']],
    build: ['The hook is a second in the air behind you, and it hums. Sprint, dodge or jump and it closes on nothing.', 'A friend’s shadow over you, for half a second, and he loses you: the hook lets go and he falls back a step.', 'Worldwalking can step out of the way through anywhere: it is their own trick, done badly.'],
    draw(c, t) {
      const help = this.opt.help === 'yes', him = [-4.4, 0, -1.6], you = [6.4, 0, 2.6], look = face(him, you), fr = help ? runner(t, [[0, [2.4, 0, 5.4]], [46, [2.4, 0, 5.4]], [60, lerp(him, you, 0.62), 'in'], [170, lerp(him, you, 0.62)]], { yaw: look }) : null, cover = help ? smooth(56, 62, t) : 0;
      const k = smooth(20, 28, t) * (1 - smooth(help ? 64 : 80, help ? 74 : 88, t)), got = help ? smooth(46, 50, t) * (1 - smooth(60, 63, t)) : smooth(46, 50, t), drag = help ? 0.28 * smooth(50, 60, t) : smooth(50, 68, t), back = [you[0] + Math.cos(look) * 1.1, 0, you[2] + Math.sin(look) * 1.1], exit = add(him, polar(look, 1.7));
      const p = breath(act(t, [[0, { ...HOLDS }], [18, {}], [30, { hr: [1.75, 2.0, 0.35], pole: [1, -0.05, 0], grip: 2.3, chest: [0.4, 2.7, 0.1] }], [50, {}], ...(help ? [[62, { hr: [0.9, 2.1, 0.5] }], [72, { hr: [0.3, 2.2, 0.9], chest: [-0.25, 2.7, 0], hip: [-0.2, 1.65, 0], fl: [-0.7, 0, -0.3], pole: [0.3, 1, 0.4], grip: 0.9 }, 'out'], [120, {}], [150, { ...REST, ...HOLDS }]] : [[66, { hr: [0.2, 2.2, 0.8], chest: [0, 2.8, 0.1] }], [84, { hr: [0.8, 1.6, 0.9], pole: [0.2, -1, 0.2], grip: 0.9, fr: [0.7, 1.15, 0.25] }], [94, { fr: [0.95, 0.15, 0.2], chest: [0.4, 2.65, 0], hip: [0.2, 1.6, 0] }, 'hit'], [130, {}], [155, { ...REST, ...HOLDS }]])]), t);
      const h = keeper(c, him, look, { ...p, has: k > 0.3 ? 1 : 0 }, t, 0.8), o = carried(c, him, look, look, 1, 0.7 * (1 - cover), t), things = [...posts, ...(fr ? [[fr[0], 0.42]] : [])]; beam(c, o, look, 0.34, 1, things, LAMP, WALL, 0.4);
      // his end of the pole goes into the light in front of him; the hook comes out of it behind you
      const inn = add(h.hR, polar(look, 1.25)), out = add(back, [0, 1.75, 0]); if (k > 0) { slit(c, inn, polar(look, 1), 0.5, k, t); slit(c, out, polar(look + Math.PI, 1), 1.15, k, t); under(c, 0.9, () => { if (c.solid()) stick(c, sub(h.hR, polar(look, 0.8)), inn, 0.055, 0.055, BRASS); const reach = lerp1(0.1, 0.85, smooth(28, 40, t)) - 0.9 * got * 0.4; pole(c, out, polar(look + Math.PI, 1), 0.0, Math.max(0.12, reach), 1.1); }); }
      let at = you, pose = {}, yaw = look + Math.PI; if (!help) { if (t < 60) at = lerp(you, back, smooth(50, 60, t)); else at = add(lerp(exit, add(him, polar(look, 1.1)), smooth(62, 72, t)), [0, 0.1, 0]); if (t >= 58 && t < 64) at = null; pose = t > 62 ? { tumble: 1.45, hurt: t > 93 ? 1 - smooth(93, 112, t) : 0, raiseR: 1.2, raiseL: 1.2 } : { raiseR: 1.6 * got, raiseL: 1.6 * got, lean: -0.35 * got, legR: 0.7 * got }; if (t > 128) { const g = smooth(128, 146, t); at = add(at, polar(look + 1.2, 2.6 * g)); pose = { tumble: 1.45 * (1 - g) }; } }
      else { at = lerp(you, back, 0.6 * drag / 0.28 * (1 - smooth(60, 70, t))); pose = { raiseR: 1.6 * got, raiseL: 1.6 * got, lean: -0.35 * got }; }
      if (!help && t > 54 && t < 78) slit(c, add(exit, [0, 0.9, 0]), polar(look, 1), 0.95, smooth(54, 62, t) * (1 - smooth(70, 78, t)), t);
      if (at) guest(c, 'shift', [at, yaw, {}], 0.55 + 0.6 * seen(o, look, 0.34, at, things), pose); if (fr) guest(c, 'heavy', [fr[0], t > 60 ? look + Math.PI : fr[1], fr[2]], 1.1, t > 60 ? { raiseR: 0.9, raiseL: 0.9, spreadR: 0.8, spreadL: 0.8, legR: 0.2, legL: -0.2 } : {});
      if (!help) { dust(c, add(him, polar(look, 1.1)), 94, t, 1.6, 0.4); flash(c, add(him, polar(look, 1.1)), 94, t, REACH, 0.8); }
    },
  }));

  // ---- 10
  scenes.push(scene({
    id: 'out', name: 'The lamp goes out', kind: 'The third part: Sunborn is the light', length: 230, cam: { target: [0.2, 0.9, 1.0], yaw: 1.7, pitch: 0.42, dist: 11 },
    options: [{ key: 'sun', label: 'Sunborn', values: [['shine', 'Shines, and moves'], ['dark', 'Goes dark'], ['flare', 'Lets it all go']] }],
    about: 'He puts his hand into the lens and closes it on the flame. Now there is one light in the room, and it’s Sunborn. Whatever Sunborn lights, he sees. So one of you decides, for all of you, what the keeper can see: lead him away from the others, go dark and leave him with nothing, or give him more light than he has ever had.',
    beats: [[0, 'He closes his hand on the flame.'], [34, 'Dark. Only Sunborn is left to see by.'], [70, 'He goes for the only thing he can see.'], [120, 'What you do with that is up to you.']],
    build: ['At 25% of his health. How far Sunborn shines follows their Daylight, and they can hold it in by sneaking.', 'Dark: he stops, and feels about with the pole. Everybody else has to find him by the sound of it.', 'All of it at once blinds him for six seconds, and takes everything Sunborn has: once in the fight, at the right moment, it ends it.', 'If Sunborn is down, the flare over the land lights the room a dull red. It is enough for all of you to see by, and for him.'],
    draw(c, t) {
      const mode = this.opt.sun, gone = smooth(24, 32, t), sunP = mode === 'shine' ? [[0, [4.6, 0, 3.4]], [66, [4.6, 0, 3.4]], [120, [-0.6, 0, 7.4]], [170, [-6.6, 0, 3.6]], [230, [-7.6, 0, -1.8]]] : [[0, [4.6, 0, 3.4]], [66, [4.6, 0, 3.4]], [84, [5.2, 0, 4.2]], [230, [5.2, 0, 4.2]]], sun = runner(t, sunP, { yaw: Math.PI + 0.6 });
      const dark = mode === 'dark' ? smooth(84, 92, t) * (1 - smooth(204, 214, t)) : 0, all = mode === 'flare' ? smooth(108, 113, t) * (1 - smooth(140, 200, t)) : 0, k = gone * (0.8 + 0.06 * Math.sin(t * 0.3)) * (1 - dark) * (mode === 'flare' && t > 150 ? 1 - 0.75 * smooth(150, 200, t) : 1), R = 6.6 + 9 * all;
      const chase = runner(t, mode === 'shine' ? [[0, [-3.4, 0, -2.6]], [60, [-3.4, 0, -2.6]], [100, [0.8, 0, 3.4]], [140, [-1.8, 0, 4.4]], [176, [-4.0, 0, 3.2]], [230, [-5.4, 0, 0.8]]] : [[0, [-3.4, 0, -2.6]], [60, [-3.4, 0, -2.6]], [98, [1.7, 0, 1.7]], [230, [1.7, 0, 1.7]]], { yaw: 0.6 }), him = chase[0], yaw = t < 60 ? 0.6 : face(him, sun[0]), go = mode === 'shine' ? (t > 60 ? 0.9 : 0) : t > 60 && t < 98 ? 0.9 : 0, lostIt = dark > 0.5, blind = all > 0.05 || mode === 'flare' && t > 110 && t < 215;
      let p = act(t, [[0, { ...HOLDS }], [16, { hr: [0.9, 2.3, -0.1], has: 1, chest: [0.3, 2.75, 0] }], [26, { hr: [0.85, 2.05, -0.25], head: [0.6, 3.05, 0], look: [0, 0.5] }], [44, { ...REST, hr: [0.95, 1.75, 0.75], hl: [0.3, 1.3, -0.65], has: 0, look: [0, 0.1] }], [98, { pole: [0.9, -0.5, 0.2] }]]);
      if (lostIt) p = { ...p, pole: [1, -0.62, 0.75 * Math.sin(t * 0.13)], look: [0.8 * Math.sin(t * 0.08), 0.3], hl: [0.95, 1.8 + 0.2 * Math.sin(t * 0.1), -0.5 - 0.3 * Math.sin(t * 0.07)], open: 1 };
      if (blind) { const b = smooth(108, 114, t) * (1 - smooth(204, 214, t)); p = { ...p, hl: lerp(p.hl, [0.7, 3.3, 0.05], b), hr: lerp(p.hr, [0.5, 3.0, 0.5], b), chest: lerp(p.chest, [-0.35, 2.65, 0.1 * Math.sin(t * 0.3)], b), head: lerp(p.head, [-0.15, 3.05, 0], b), hip: lerp(p.hip, [-0.2, 1.55, 0], b), pole: lerp(p.pole, [0.1, -0.4, 1], b), look: [p.look[0], lerp1(p.look[1], -0.35, b)], sway: -0.4 * b }; }
      const inLight = him && k * Math.max(0, 1 - Math.hypot(him[0] - sun[0][0], him[2] - sun[0][2]) / R); keeper(c, him, yaw, paces(breath(p, t), t, go), t, 0.34 + 0.25 * (1 - gone) + 1.1 * inLight + 0.6 * all, blind && t > 122 && t < 200 ? 0.45 * Math.max(0, Math.sin(t * 0.9)) : lostIt && t > 120 ? 0.45 * Math.max(0, Math.sin(t * 0.7)) : 0);
      if (t < 40) { const o = carried(c, him, yaw, 0.6, 1 - gone, 0, t); beam(c, o, 0.6, 0.36, 1 - gone, posts, LAMP, WALL, 0.4); if (c.glow()) c.glowAt(add(o, [0, 2.2, 0]), 1.2, rgb(0xff8a3c), 0.6 * smooth(18, 24, t) * (1 - smooth(26, 36, t))); } else under(c, 0.3, () => carried(c, him, yaw, yaw, 0, 0, t));
      halo(c, sun[0], R, k + all, posts); if (c.glow()) { c.glowAt(add(sun[0], [0, 1.1, 0]), 1.6 + 5 * all, GOLD, 0.6 * k + 0.4 * all); if (all > 0) { c.ring(add(sun[0], [0, 0.2, 0]), UP, 1 + 11 * smooth(108, 128, t), 0.8, 0, TAU, GOLD, 0.7 * all); for (let i = 0; i < 12; i++) { const q = i * TAU / 12 + t * 0.01, e = polar(q, 9, 5 + 3 * Math.sin(i * 2)), s = polar(q + Math.PI / 2, 0.8); const o = add(sun[0], [0, 1.2, 0]); c.tri(o, add(add(o, e), s), add(add(o, e), mul(s, -1)), GOLD, 0.4 * all, 0, 0); } } }
      guest(c, 'sun', sun, 0.5 + 0.6 * k, all > 0.1 ? { raiseR: 1.6, raiseL: 1.6, spreadR: 1.1, spreadL: 1.1, lean: -0.15 } : dark > 0.4 ? { lean: 0.4, legR: 0.5, legL: -0.4 } : {});
      [['walker', [-6.8, 0, -4.2], -0.3], ['aur', [-0.6, 0, -6.4], 0.6], ['shift', [6.8, 0, -3.2], 2.2]].forEach(([w, a, q], i) => { const hits = mode === 'shine' ? t > 118 : t > 118 && t < 206, tail = polar(yaw + Math.PI + (i - 1) * 0.8, 1.7), s = runner(t, [[0, a], [96 + i * 5, a], [118 + i * 3, add(mode === 'shine' ? keys(118 + i * 3, [[100, [0.8, 0, 3.4]], [140, [-1.8, 0, 4.4]]]) : [1.7, 0, 1.7], tail), 'in']], { yaw: q }), at = hits ? add(him, tail) : s[0], d = Math.hypot(at[0] - sun[0][0], at[2] - sun[0][2]); guest(c, w, [at, hits ? face(at, him) : s[1], s[2]], 0.36 + 0.9 * k * Math.max(0, 1 - d / R) + 0.5 * all, hits ? { raiseR: 1.3 + Math.sin(t * 0.5 + i * 2), lean: 0.2, legR: mode === 'shine' ? 0.5 * Math.sin(t * 0.5) : 0, legL: mode === 'shine' ? -0.5 * Math.sin(t * 0.5) : 0 } : {}); });
    },
  }));

  // ---- 11
  scenes.push(scene({
    id: 'lies', name: 'He believes what he sees', kind: 'What your powers do to him', length: 150, cam: { target: [1.7, 1.45, 1.3], yaw: 1.24, pitch: 0.24, dist: 9.4 },
    options: [{ key: 'who', label: 'Power', values: [['redshift', 'Redshift'], ['mirage', 'Mirage'], ['twice', 'Duplication'], ['leaves', 'Overgrowth'], ['heavy', 'Heavyweight']] }],
    about: 'He has only ever had the lamp’s word for it, so anything that lies to a light lies to him. Redshift’s light arrives late: he strikes where they were. Mirage shows him somebody who was never there. Duplication shows him four. Overgrowth puts leaves over the glass. Heavyweight takes hold of the lamp, and it looks where Heavyweight likes.',
    beats: [[0, 'The light stops on somebody.'], [40, 'He reaches for them.'], [72, 'They aren’t there.'], [84, 'And his arm is still in the light, up to the shoulder.']],
    build: ['Every 2.0 power has an answer in every part. Also: Worldwalking and Aurora send his light back at him; Entropy rusts the lamp fast where it stands, or fogs the lens; Shade is never lit at all unless they strike; Sunborn stands in it and drinks it, and there is shade behind them for everyone else.', 'A miss leaves his arm out for two seconds, and it takes double.', 'With no power at all: posts, mirrors, and the shadow of a friend.'],
    draw(c, t) {
      const who = this.opt.who, spotP = [5.6, 0, 1.6], home = angle(spotP), him = polar(3.7, 3.4), leaf = who === 'leaves' ? smooth(26, 52, t) : 0, held = who === 'heavy' ? smooth(40, 58, t) : 0, light = lerp1(home - 0.8, home, smooth(0, 26, t)) + 0.95 * held, w = lerp1(0.245, 0.1, smooth(30, 48, t) * (1 - leaf) * (1 - held)), yaw = face(him, spotP), tells = who === 'leaves' ? 0 : 1, target = who === 'heavy' ? polar(home + 0.95, 6.6) : spotP;
      const p = breath(act(t, [[0, {}], [32, { look: [0, 0.05], head: [0.5, 3.4, 0] }], [44, { hr: [1.35, 2.75, 0.45], chest: [0.35, 2.75, 0.1] }], ...(tells ? [[68, { hr: [0.9, 3.4, 0.5], chest: [0.05, 2.85, 0] }], [72, { hr: [1.75, 1.7, 0.2], chest: [0.75, 2.5, 0], head: [1.1, 2.8, 0], hip: [0.15, 1.6, 0], fr: [0.7, 0, 0.3] }, 'hit'], [120, {}], [142, { ...REST }]] : [[70, { hr: [1.4, 1.8, 0.8], look: [0.6, 0.3] }], [96, { hr: [1.4, 1.8, -0.4], look: [-0.6, 0.3] }], [124, { hr: [1.4, 1.8, 0.8], look: [0.6, 0.3] }]])]), t), inIt = tells * smooth(40, 46, t) * (1 - smooth(116, 124, t));
      const h = keeper(c, him, yaw, { ...p, has: inIt > 0.5 ? 1 : 0 }, t, 0.62, t > 88 && t < 118 && tells ? 0.5 * Math.max(0, Math.sin(t * 0.9)) : 0); if (inIt > 0) slit(c, add(h.hR, h.dir([0.12, 0, 0])), h.dir([1, 0, 0]), 0.62, inIt, t);
      lens(c, O, light, 1 - 0.55 * leaf, smooth(26, 34, t) * (1 - leaf), t); if (leaf < 1) beam(c, O, light, w, 1 - leaf, [...posts, [spotP, who === 'mirage' || who === 'redshift' ? 0.02 : 0.3]]);
      if (leaf > 0) { for (let i = 0; i < 6; i++) beam(c, O, light - 0.22 + i * 0.088, 0.017, leaf * 0.16, posts, rgb(0xbfe08a)); if (c.solid()) under(c, 0.95, () => { for (let i = 0; i < 90; i++) { const g = clamp(leaf * 1.5 - hash(5, i) * 0.5, 0, 1); if (g <= 0) continue; const q = hash(6, i) * TAU, y = 1.3 + 2.9 * hash(7, i), rr = 1.02 + 0.42 * Math.sin((y - 1.2) / 3 * Math.PI); c.box(polar(q, rr + 0.08, y), 0.03, 0.2 * g, 0.17 * g, q, 0, hash(8, i) * 2, mul([0.3, 0.56, 0.2], 0.7 + 0.6 * hash(9, i)), 1); } for (let i = 0; i < 5; i++) { let a = polar(i * 1.25, 1.5, 0); for (let j = 1; j <= 8; j++) { const b = polar(i * 1.25 + j * 0.16, 1.06 + 0.42 * Math.sin(Math.min(1, j / 8) * Math.PI), 1.1 + j * 0.38 * leaf); stick(c, a, b, 0.05, 0.05, [0.33, 0.24, 0.14]); a = b; } } }); }
      if (tells) { mark(c, target, clamp((t - 42) / 30, 0, 1)); strike(c, target, O, t, 44, 72, 124); }
      const lit = 1.1, near = add(him, polar(yaw + 1.9, 1.5)), hits = tells ? t > 88 && t < 122 : false;
      if (who === 'redshift') { const s = runner(t, [[0, spotP], [30, spotP], [54, [2.0, 0, 5.4]], [86, near, 'in']], { yaw: Math.PI }); for (let i = 0; i < 7; i++) { const f = t - 3 - i * 3; if (f > 28 && f < 90 && c.glow()) { const q = runner(f, [[0, spotP], [30, spotP], [54, [2.0, 0, 5.4]], [86, near, 'in']])[0]; c.quad(add(q, [0, 0.1, 0]), add(q, [0.25, 0.1, 0.1]), add(q, [0.25, 1.8, 0.1]), add(q, [0, 1.8, 0]), mixc(rgb(0x2ee0d0), rgb(0xff4a3a), i / 6), 0.28, 0.1, 0.1, 0.28); } } if (t > 30 && t < 74) { under(c, 1.1, () => K.figure(c, 'shift', spotP, home + Math.PI, {})); if (c.glow()) c.glowAt(add(spotP, [0, 1, 0]), 1.3, rgb(0xff4a3a), 0.4); } burst(c, add(spotP, [0, 0.8, 0]), 73, t, 14, 12, rgb(0xb03a34), 0.14, 0.1); guest(c, 'shift', [s[0], hits ? face(s[0], him) : s[1], s[2]], t < 30 ? lit : 0.62, hits ? { raiseR: 1.3 + Math.sin(t * 0.6), lean: 0.2 } : {}); }
      else if (who === 'mirage') { if (t < 74) { under(c, 1.0, () => K.figure(c, 'aur', add(spotP, [0.03 * Math.sin(t * 0.4), 0, 0]), home + Math.PI, { raiseR: 2.4 + 0.3 * Math.sin(t * 0.3) })); if (c.glow()) for (let i = 0; i < 5; i++) c.ring(add(spotP, [0, 0.2 + i * 0.4, 0]), UP, 0.5 + 0.05 * Math.sin(t * 0.3 + i), 0.1, 0, TAU, i % 2 ? rgb(0xf3b8b0) : rgb(0xb9a6e8), 0.35); } for (let i = 0; i < 16; i++) { const age = t - 73; if (age < 0 || age > 22 || !c.solid()) break; const q = hash(3, i) * TAU; c.box(add(spotP, polar(q, 0.3 + age * 0.05, 0.3 + 1.5 * hash(4, i) - 0.004 * age * age)), 0.07, 0.07, 0.07, q, age * 0.2, 0, rgb(0xe8cfa0), 1); } const s = runner(t, [[0, [-0.6, 0, 7.6]], [66, [-0.6, 0, 7.6]], [86, near, 'in']], { yaw: -1.6 }); guest(c, 'aur', [s[0], hits ? face(s[0], him) : s[1], s[2]], 0.62, hits ? { raiseR: 1.3 + Math.sin(t * 0.6), lean: 0.2 } : t < 66 ? { raiseR: 2.4 + 0.3 * Math.sin(t * 0.3) } : {}); }
      else if (who === 'twice') { const four = [[0, 0], [1.5, -0.9], [1.1, 1.5], [-1.7, 1.1]]; four.forEach(([x, z], i) => { const o = add(spotP, [x, 0, z]), out = smooth(10, 24, t), at = lerp(spotP, o, i ? out : 0), real = i === 3; if (i === 0 && t > 73) { const age = t - 73; if (c.solid() && age < 20) under(c, 1, () => { for (let j = 0; j < 14; j++) c.box(add(at, [(hash(2, j) - 0.5) * (0.6 + age * 0.1), Math.max(0.05, 1.7 * hash(3, j) + 0.05 * age - 0.012 * age * age), (hash(4, j) - 0.5) * (0.6 + age * 0.1)]), 0.1, 0.1, 0.1, j, age * 0.1, 0, j % 2 ? rgb(0xff8a70) : rgb(0xe4e08a), 1); }); return; } const s = real || i === 1 ? runner(t, [[0, at], [70, at], [90, add(him, polar(yaw + (real ? 1.9 : 0.9), 1.6)), 'in']], { yaw: home + Math.PI }) : [at, home + Math.PI, {}]; const on = seen(O, light, w, s[0]); guest(c, 'walker', [s[0], hits && (real || i === 1) ? face(s[0], him) : s[1], s[2]], 0.6 + 0.5 * on, hits && (real || i === 1) ? { raiseR: 1.3 + Math.sin(t * 0.6 + i), lean: 0.2 } : {}); }); }
      else if (who === 'leaves') { const g = [1.2, 0, -2.6]; guest(c, 'aur', [g, face(g, O), {}], 0.7, { raiseR: 1.5 * smooth(18, 28, t), raiseL: 1.5 * smooth(18, 28, t), lean: 0.15 }); guest(c, 'shift', runner(t, [[0, spotP], [70, spotP], [104, near, 'in']], { yaw: Math.PI }), lerp1(lit, 0.6, leaf), t > 106 ? { raiseR: 1.3 + Math.sin(t * 0.6), lean: 0.2 } : {}); }
      else { const g = polar(light - 2.0, 1.95); guest(c, 'heavy', [g, face(g, O) - 0.3, {}], 0.75, { raiseR: 1.45, raiseL: 1.45, lean: 0.35 * held, legR: 0.6 * held, legL: -0.5 * held }); guest(c, 'shift', runner(t, [[0, spotP], [76, spotP], [90, near, 'in']], { yaw: Math.PI }), lerp1(lit, 0.6, held), hits ? { raiseR: 1.3 + Math.sin(t * 0.6), lean: 0.2 } : {}); }
    },
  }));

  // ---- 12
  scenes.push(scene({
    id: 'morning', name: 'It’s morning', kind: 'How he ends', length: 330, near: 3, cam: { target: [3.6, 1.6, 0.4], yaw: 0.2, pitch: 0.1, dist: 9.6 },
    // (Cut like the film it is: over his shoulder, from behind everybody, his face through the glass, the floor where he sat.)
    view: t => t < 84 ? { eye: lerp([5.6, 1.9, 4.2], [6.2, 1.5, 3.6], t / 84), target: lerp([7.6, 1.9, -0.6], [8.9, 1.2, 0], smooth(0, 84, t)) } : t < 148 ? { eye: lerp([-0.6, 1.5, 0.5], [0.4, 1.55, 0.4], (t - 84) / 64), target: [9, 1.9, 0.1] } : t < 226 ? { eye: lerp([11.5, 1.7, -1.5], [11.1, 1.85, -1.1], (t - 148) / 78), target: [9.0, 1.62, 0.2], fov: 0.85 } : { eye: lerp([5.2, 1.7, 3.4], [5.9, 1.3, 2.8], (t - 226) / 104), target: [8.6, 0.55, -0.5] },
    about: 'He doesn’t fall. He gets to the glass by feel, and sits down in front of it like somebody at the end of a shift. Then it gets light. It isn’t the lamp’s light, and nobody is pointing it. One eye opens, the one that was a man’s, and he looks out at all that land. He puts his hat down beside him. When you look again there is only the coat.',
    beats: [[0, 'He finds the glass with his hand.'], [50, 'He sits down.'], [90, 'The sky goes grey, and then it doesn’t.'], [150, 'The eye opens.'], [190, 'He takes his hat off.'], [240, 'There is only the coat, and the lens beside it.']],
    build: ['This is a film, not a drop on the floor: 15 seconds, everybody there is in it, and nobody speaks. The lens is taken up by Sunborn, and that is the relic.', 'His one line comes earlier, as the lamp first swings round: “One of you is nothing. Two of you is a door shutting in our faces. So: one of you.”', 'After it the lamp stays dark, unless somebody lights it. What that would mean is for Chapter Three.'],
    draw(c, t) {
      const dawn = smooth(72, 180, t), at = [WALL - 2.1, 0, 0.2], pos = keys(t, [[0, [5.8, 0, -1.4]], [34, at], [300, at]]), sit = smooth(46, 72, t), fade = smooth(232, 258, t), eye = smooth(148, 162, t);
      if (c.glow()) { for (let i = 0; i < 30; i++) { const q0 = -1.7 + i * 3.4 / 30, q1 = q0 + 3.4 / 30, e = Math.cos((i - 14.5) / 15 * 1.5); for (const [y0, y1, col, a] of [[-2, 4.5, rgb(0xffcf8a), 0.9], [-2, 11, rgb(0xf08a6a), 0.6], [2, 24, rgb(0x6a86c8), 0.5]]) c.quad(polar(q0, 27, y0), polar(q1, 27, y0), polar(q1, 27, y1), polar(q0, 27, y1), col, a * dawn * e, a * dawn * e, 0, 0); } c.glowAt(polar(0.03, 26, lerp1(-2.5, 1.2, smooth(90, 250, t))), 4.5, rgb(0xfff0c0), dawn); for (let i = 0; i < 12; i++) { const x0 = WALL - 0.2, z = -3.2 + i * 0.55; c.quad([x0, 0.06, z], [x0, 0.06, z + 0.5], [x0 - 9 * dawn, 0.06, z + 0.5 - 0.6], [x0 - 9 * dawn, 0.06, z - 0.6], rgb(0xffc98a), 0.42 * dawn, 0.42 * dawn, 0, 0); } }
      const light = 0.5 + 0.55 * dawn, base = act(t, [[0, { hl: [1.25, 2.3, -0.2], open: 1, pole: [0.3, -1, 0.3], look: [0, 0.2] }], [40, { hl: [1.35, 2.3, -0.2] }], [72, { hip: [-0.15, 0.42, 0], chest: [0.02, 1.45, 0], head: [0.3, 1.9, 0], hl: [0.75, 0.75, -0.55], hr: [0.7, 0.7, 0.6], fr: [1.35, 0, 0.35], fl: [1.2, 0, -0.4], pole: [0.15, 0.25, 1], grip: 2, open: 0, look: [0, 0.35] }], [140, {}], [164, { look: [0, -0.02], head: [0.3, 1.98, 0], chest: [-0.02, 1.5, 0] }], [186, {}], [198, { hl: [0.55, 2.34, -0.42], open: 0.6 }], [206, { hl: [0.75, 2.5, -0.5] }], [226, { hl: [0.75, 0.55, -0.95] }], [330, {}]]);
      const p = breath({ ...paces(base, t, 1 - smooth(26, 36, t)), sway: 0 }, t);
      if (fade < 0.98) { if (fade > 0) p.hip = [p.hip[0], p.hip[1] - 0.12 * fade, 0]; const h = keeper(c, pos, 0, { ...p, open: Math.max(p.open, eye * 1.1), bare: t > 198 }, t, light); if (c.solid() && t > 198 && t < 226) under(c, light, () => hat(c, add(h.hL, [0.0, -0.06, 0.34 * (1 - smooth(204, 220, t))]), K.rotZ(-0.35 * (1 - smooth(214, 226, t))))); if (c.solid() && eye > 0 && fade < 0.6) under(c, 1.1, () => { const h1 = add(add(pos, p.head), [0.345, 0.2, 0.12]); c.box(h1, 0.012, 0.055 * eye, 0.075, 0, 0, 0, [0.93, 0.92, 0.88], 1); c.box(add(h1, [0.006, 0, 0]), 0.012, 0.045 * eye, 0.03, 0, 0, 0, [0.25, 0.45, 0.62], 1); }); }
      if (c.glow() && fade > 0) for (let i = 0; i < 40; i++) { const age = (t - 233 - hash(2, i) * 26); if (age < 0 || age > 50) continue; const o = add(at, [(hash(3, i) - 0.5) * 0.9 + age * 0.02, 0.3 + 1.7 * hash(4, i) + age * 0.03, (hash(5, i) - 0.5) * 0.9 + 0.3 * Math.sin(age * 0.1 + i)]); c.glowAt(o, 0.16, i % 3 ? REACH : LAMP, 0.9 * (1 - age / 50)); }
      if (fade > 0.6 && c.solid()) under(c, light, () => { const g = smooth(246, 266, t); for (let i = 0; i < 9; i++) c.box(add(at, [(hash(6, i) - 0.5) * 0.9, 0.12 + 0.35 * (1 - g) * hash(7, i) + 0.02 * i, (hash(8, i) - 0.5) * 1.1]), 0.3 + 0.12 * hash(9, i), 0.07, 0.24, hash(10, i) * 3, 0.15, 0.1, mul(KEEP.COAT, 0.8 + 0.4 * hash(11, i)), 1); });
      if (t >= 226 && c.solid()) under(c, light, () => hat(c, add(at, [0.75, 0.06, -0.95]), K.I3)); const by = add(at, [-0.5, 0, -1.7]); under(c, 0.45 + 0.5 * dawn, () => lens(c, [by[0], 0.72 - TOP * HELD, by[2]], 0.5, 0.05 + 0.35 * dawn * (0.8 + 0.2 * Math.sin(t * 0.06)), 0, t, HELD));
      [['sun', [4.6, 0, -2.4]], ['aur', [3.6, 0, 1.2]], ['walker', [4.2, 0, 2.6]], ['shift', [2.9, 0, -1.3]]].forEach(([w, q], i) => { const s = w === 'sun' ? runner(t, [[0, q], [270, q], [300, add(by, [-1.0, 0, 0])]], { yaw: 0 }) : [q, 0.05 * (i - 1), {}]; guest(c, w, s, 0.5 + 0.5 * dawn, w === 'sun' && t > 298 ? { lean: 0.5 * smooth(298, 308, t), raiseR: 1.0, raiseL: 1.0 } : {}); if (c.glow() && w === 'sun') c.glowAt(add(s[0], [0, 1, 0]), 1, GOLD, 0.16 + 0.2 * dawn); });
    },
  }));

  const order = ['house', 'him', 'eye', 'reach', 'round', 'face', 'home', 'lies', 'takes', 'burn', 'pull', 'out', 'morning'];
  window.SKETCHES = { power: 'keeper', fit: 1.15, scenes: order.map(id => scenes.find(s => s.id === id)) };
}
