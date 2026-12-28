// The train that never arrived, scene by scene; the Signalman, his hall and the 9:14 are signalman-model.js.
'use strict';
{
  const { add, sub, mul, norm, lerp, clamp, mixc, smooth, hash, TAU, UP, rgb } = K, { keys, runner, dust, burst, shade, ease } = GUY, { under } = KEEP;
  const { scenes, scene, tunnel, hall, stopped, engine, real, ghost, sings, seen, late, road, mark, lands, act, breath, paces, shows, signalman, shine, guest, held, hammer, face, LINES, REST, WIDE, A, RED, TEAL, HOT, WARM, BRICK, STONE, IRON, STEEL, BRASS, HIDE, ENAMEL, CREAM, WOOD } = SIG;
  const [FAR, NEAR] = LINES, mix = (a, b, k) => a + (b - a) * k, FLOOR = 0.12, L = p => [p[0], FLOOR, p[2]];
  const CAM = { target: [0, 1.7, 0], yaw: -1.02, pitch: 0.24, dist: 13.5 }, FACE = Math.PI - 0.35;     // (over your shoulders, with him turned a little to us: that is how his arm is seen whole)
  /** An arrow that somebody has loosed: held back in the red, home as it clears. */
  const arrow = (c, at, to) => { if (c.solid()) { const M = K.along(sub(to, at)); c.boxM(at, [0.42, 0.028, 0.028], M, [0.62, 0.48, 0.3], A); c.boxM(add(at, mul(norm(sub(to, at)), 0.45)), [0.07, 0.06, 0.06], M, STEEL, A); c.boxM(sub(at, mul(norm(sub(to, at)), 0.36)), [0.08, 0.08, 0.02], M, CREAM, A); } if (c.glow()) c.glowAt(at, 0.4, RED, 0.35); };
  const orb = (c, at, r, col) => { if (c.solid()) c.sphere ? c.box(at, r * 0.5, r * 0.5, r * 0.5, at[0], at[1], 0, mixc(col, [1, 1, 1], 0.3), A) : 0; if (c.soft()) c.disc(at, sub(c.camera(), at), r, col, 0.75, 0.1); if (c.glow()) c.glowAt(at, r * 2.1, col, 0.65); };
  /** The hall as his light has it: red over everything but them. */
  const redOf = (t, list) => keys(t, list);
  /** The bell in the box by the wall: once for red, twice for clear. */
  const bell = (c, t0, t, n = 1) => { for (let i = 0; i < n; i++) { const age = t - t0 - i * 6; if (c.glow() && age >= 0 && age < 12) c.ring([10, 6.2, 0], [0, 0, 1], 0.3 + age * 0.12, 0.08, 0, TAU, WARM, 0.8 * (1 - age / 12)); } };

  // ---- 0
  const HOLES = [-16, -4, 14];
  scenes.push(scene({
    id: 'line', name: 'Walk the line', kind: 'The way in', length: 330, cam: { target: [0, 2.0, -1.5], yaw: -Math.PI / 2 + 0.24, pitch: 0.2, dist: 13.5 },
    stage: c => tunnel(c, -44, 36, HOLES), follow: t => [keys(t, [[0, -13], [80, -13], [132, -5], [214, -5], [262, 8], [330, 11]]), 0, 0], slow: t => held(redOf(t, [[0, 0], [196, 0], [204, 1], [284, 1], [290, 0]])),
    about: 'Two miles of tunnel, and the 9:14 still runs in it: not the train, only the light of it, round and round, and it hits like the train. There are holes in the wall where men who worked the line used to stand while one went by. You go from one to the next. Then there’s one that’s too far, and somebody has to stay behind and hold the lever at red while the others cross.',
    beats: [[0, 'The rails start to sing. Get in the wall.'], [44, 'It goes by, a hand from your face.'], [84, 'Now. Ten blocks to the next one.'], [150, 'And again.'], [196, 'The next is too far. One of you holds the signal at red.'], [214, 'It has stopped short, and it doesn’t like it.'], [262, 'There’s a lever at this end, too.'], [288, 'Everybody in. Let go.']],
    build: ['The train’s light comes every 9 seconds. The rails glow for 2 of them before it, thicker and thicker, on the line it will take.', 'A refuge holds two. A lever stays at red only while a hand is on it, and there is always another at the far side, so nobody is ever left.', 'Redshift can outrun it. Heavyweight can stand in front of it once. With no power at all, you count to nine.', 'Endborn come out of the dark between the lamps, and they know the timetable.'],
    draw(c, t) {
      const pass = [[44, 0], [150, 0]], v = 1.9;
      for (const [at] of pass) { sings(c, FAR, smooth(at - 34, at - 4, t) * (1 - smooth(at + 24, at + 34, t)), -44, 36); const x = -44 + (t - at + 16) * v; if (t > at - 16 && x < 60) ghost(c, x, FAR, 1); }
      const redK = redOf(t, [[196, 0], [204, 1], [284, 1], [290, 0]]), hx = t < 290 ? -10.5 + 0.006 * (t - 214) : -10.5 + (t - 290) * v; sings(c, FAR, smooth(176, 200, t) * (1 - smooth(322, 330, t)), -44, 36, t < 200 || t > 288 ? TEAL : RED); if (t > 190 && hx < 60) ghost(c, t < 206 ? mix(-44, -10.5, ease.out(clamp((t - 190) / 16, 0, 1))) : hx, FAR, 1, redK);
      const back = -WIDE - 0.05, near = -5.9;
      const walk = (off, late0, hold) => {
        const a = [-16 + off, FLOOR, back], b = [-4 + off, FLOOR, back], d = [14 + off, FLOOR, back], keysOf = hold ? [[0, a], [82 + late0, a], [90 + late0, [-14, FLOOR, near]], [122 + late0, [-6, FLOOR, near]], [130 + late0, b], [262, b], [266, [-2, FLOOR, near]], [282, [12, FLOOR, near]], [288, d]] : [[0, a], [82 + late0, a], [90 + late0, [-14, FLOOR, near]], [122 + late0, [-6, FLOOR, near]], [130 + late0, b], [204 + late0, b], [212 + late0, [-2, FLOOR, near]], [248 + late0, [12, FLOOR, near]], [256 + late0, d]];
        return runner(t, keysOf, { yaw: Math.PI / 2 });
      };
      const shuts = pass.some(([at]) => t > at - 10 && t < at + 26), flat = shuts ? { raiseR: 0.3, raiseL: 0.3, spreadR: 0.4, spreadL: 0.4, headPitch: 0.1 } : {};
      for (const [who, off, wait, hold] of [['shift', 0.45, 6, true], ['aur', -0.4, 0, false], ['walker', 0.35, 8, false]]) { const r = walk(off, wait, hold); if (hold && t > 192 && t < 262) r[2] = { raiseR: 1.5, lean: 0.12 }; if (who === 'aur' && t > 262) r[2] = { raiseR: 1.5, lean: 0.12 }; guest(c, who, r, 0.75, shuts ? flat : {}); }
      // a lever in every refuge, and the little lamp over it
      for (const h of HOLES) { const down = h === -4 ? smooth(194, 200, t) * (1 - smooth(260, 264, t)) : h === 14 ? smooth(258, 263, t) * (1 - smooth(286, 290, t)) : 0; if (c.solid()) c.box([h + 0.72 + 0.3 * down - 0.15, 0.9, -WIDE + 0.12], 0.05, 0.75, 0.05, 0, 0, 0.35 - 0.8 * down, STEEL, A); if (c.glow()) c.glowAt([h, 3.45, -WIDE + 0.3], 0.55 + 0.5 * down, mixc(WARM, RED, down), 0.6 + 0.4 * down); }
      if (c.soft() && redK < 0.5) for (const [at] of pass) { const k = smooth(at - 2, at + 4, t) * (1 - smooth(at + 18, at + 30, t)); for (let i = 0; i < 10; i++) c.disc([-24 + ((i * 7.1 + t * 1.4) % 40), 1 + 2 * hash(2, i), -4.6], [0, 0, 1], 1.1, [0.5, 0.46, 0.44], 0.16 * k, 0); }
    },
  }));

  // ---- 1  what is at the far end of it
  const CARS = [{ o: [9.6, 0.35, 0], M: K.rotZ(-0.05) }, { o: [3.3, 1.5, -0.5], M: K.mm(K.rotY(0.2), K.rotZ(-0.3)) }, { o: [-3.6, 1.5, 0.35], M: K.mm(K.rotY(-0.16), K.rotZ(0.26)) }, { o: [-10.8, 0.15, 0], M: K.rotZ(0.02) }];
  const spot = (i, p) => add(CARS[i].o, K.mv(CARS[i].M, p));
  /** The wreck, however far it has got: on is how much of it has happened, 0 for never. */
  const wreck = (c, on, t, light = 0.75, alpha = 1) => {
    CARS.forEach((q, i) => { const j = [on * (2.6 - i * 0.3), -q.o[1] * smooth(0.2, 1, on) * 0.9, 0], w = K.mm(q.M, K.rotZ(i % 2 ? 0.2 * on : -0.2 * on)); real(c, i ? 1 : 0, add(q.o, j), w, light, alpha); });
    if (c.solid()) under(c, light, () => { for (let i = 0; i < 80; i++) { const a = hash(61, i) * TAU, r = 1.4 + 3.8 * hash(62, i), y = 1.0 + 5.4 * hash(63, i), o = [12.6 + 1.6 * hash(64, i) - r * 0.35 - 2.2 * on * hash(68, i), Math.max(0.2, y - 5 * on * on * hash(69, i)), Math.sin(a) * r]; c.box(o, 0.22 + 0.24 * hash(65, i), 0.14, 0.16, a + 0.0008 * t, 0.001 * t + i, i, mul(BRICK, 0.8 + 0.5 * hash(66, i)), alpha); } });
    if (c.glow()) for (let i = 1; i < 4; i++) for (let j = 0; j < 5; j++) c.glowAt(add(spot(i, [-2.66 + j * 1.33, 2.4, 0]), [on * (2.6 - i * 0.3), -CARS[i].o[1] * smooth(0.2, 1, on) * 0.9, 0]), 0.75, WARM, 0.4);
  };
  /** Whoever is aboard: [the carriage, where in it, who, how the jolt has them]. */
  const ABOARD = [[1, [-1.9, 0.98, 0.35], 'p1', { raiseR: 1.6, raiseL: 1.2, legR: 0.9, legL: 0.5, lean: 0.4 }], [1, [0.9, 1.1, -0.2], 'p2', { raiseR: 2.4, raiseL: 2.0, legR: 1.2, legL: 1.0, lean: 0.2 }], [2, [1.8, 1.2, -0.3], 'p2', { raiseR: 1.2, raiseL: 1.6, legR: 1.3, legL: 1.1, lean: 0.3 }], [2, [-2.2, 1.0, 0.1], 'p1', { raiseR: 0.8, raiseL: 2.2, legR: 0.4, legL: 0.9, lean: 0.35 }], [3, [1.0, 0.98, -0.3], 'p1', { legR: 1.3, legL: 1.3, raiseR: 0.9 }], [3, [-1.6, 0.98, -0.3], 'p2', { legR: 1.3, legL: 1.3, raiseL: 0.7 }]];
  const NELL = [2, [0.1, 1.38, 0.78]];
  const riders = (c, light, gone = () => false, wave = 2.5) => { const q = c.solid() ? { solid: () => true, camera: () => c.camera(), boxM: (at, h, M, col) => c.boxM(at, h, M, col, A) } : null; if (!q) return; under(c, light, () => { ABOARD.forEach(([i, p, who, pose], n) => { if (!gone(n)) K.figure(small(q, spot(i, p), 0.88), who, spot(i, p), 0, pose); }); if (!gone('nell')) K.figure(small(q, spot(NELL[0], NELL[1]), 0.72), 'nell', spot(NELL[0], NELL[1]), Math.PI / 2, { raiseR: wave, spreadR: 0.7, raiseL: 1.1, headPitch: 0 }); }); };
  const hughs = c => {      // where Hugh has sat: a chair, his cans, and a stroke of chalk for every night he came
    if (!c.solid()) return; const o = [-3.4, 0, 5.0]; under(c, 1, () => { c.box([-5.6, 0.95, 4.4], 0.95, 0.72, 0.05, 0.12, 0, 0, mul(HIDE, 1.5), A); for (let i = 0; i < 75; i++) { const g = Math.floor((i % 25) / 5), five = i % 5 === 4; c.box([-6.36 + g * 0.34 + (five ? 0.12 : (i % 5) * 0.06), 1.42 - Math.floor(i / 25) * 0.42, 4.466 + 0.12 * (-0.76 + g * 0.34 + (i % 5) * 0.06)], five ? 0.15 : 0.012, five ? 0.014 : 0.13, 0.01, 0.12, 0, five ? 0.5 : 0.04, CREAM, A); } c.box(add(o, [0, 0.46, 0]), 0.26, 0.04, 0.26, 0, 0, 0, WOOD, A); c.box(add(o, [0, 0.82, 0.25]), 0.26, 0.34, 0.03, 0, 0, 0, WOOD, A); for (const x of [-0.22, 0.22]) for (const z of [-0.22, 0.22]) c.box(add(o, [x, 0.22, z]), 0.03, 0.22, 0.03, 0, 0, 0, WOOD, A); for (let i = 0; i < 14; i++) { const p = add(o, [0.75 + (i % 5) * 0.36, 0.2 + Math.floor(i / 5) * 0.4, 0.1 + 0.05 * hash(3, i)]); c.box(p, 0.14, 0.19, 0.14, hash(4, i), 0, 0, i % 4 ? ENAMEL : mul(CREAM, 0.8), A); c.box(add(p, [0.05, 0.21, 0]), 0.04, 0.05, 0.04, 0, 0, 0, STEEL, A); c.box(add(p, [-0.06, 0.24, 0]), 0.08, 0.015, 0.02, 0, 0, 0, STEEL, A); } });
  };
  scenes.push(scene({
    id: 'never', name: 'The train that never arrived', kind: 'What is holding it', length: 330, cam: { target: [-1, 1.9, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.16, dist: 15 },
    stage: c => { tunnel(c, -20, 16, [-6, 6]); stopped(c, [16, 0, 0]); }, slow: () => held(0.8),
    view: t => t < 118 ? { eye: lerp([-13, 2.2, 11.5], [-6, 2.0, 10.5], smooth(0, 118, t)), target: lerp([-5, 2.0, 0], [2.5, 2.2, 0], smooth(0, 118, t)) } : t < 236 ? { eye: lerp([-5.6, 2.2, 8.8], [-4.2, 2.9, 4.4], smooth(140, 226, t)), target: lerp([-4.2, 1.5, 2], [-3.5, 3.35, 0.9], smooth(134, 210, t)), fov: 0.9 } : { eye: lerp([4.4, 2.6, 7.5], [7.4, 2.8, 6.2], smooth(236, 330, t)), target: lerp([9, 2.4, 0], [12, 2.6, 0], smooth(236, 330, t)) },
    about: 'One morning, a long time ago, the roof came down in here with the 9:14 on its way. Hugh ran down the line with his red lamp to stop it, and he was too late. Then something fell out of the sky into the lamp. The train hit, and it hasn’t finished hitting. It has been arriving ever since. He came every night with a can of oil, because nobody aboard is hurt until it gets there.',
    beats: [[0, 'All of it is still happening. It is only very, very late.'], [70, 'Bricks, bags, somebody’s tea.'], [120, 'Hugh’s chair is here, and his cans, and a chalk mark for every night.'], [172, 'His daughter is at the window. She has been waving at him since he was thirty-one.'], [240, 'And this is what they’re late for.']],
    build: ['A room with nobody in it to fight. You walk along the outside of the train, and in at the back of it.', 'Everything in it does move: a hair in a minute. Come back an hour later and her hand is a little higher.', 'The chalk marks can be counted. They stop on the night the lighthouse took him.', 'New, and yours to change: that Hugh kept the lamp all this time, and that Nell is his.'],
    draw(c, t) {
      wreck(c, 0, t, 1.5); riders(c, 1.5, undefined, 2.45 + 0.0004 * t); hughs(c);
      if (c.solid()) under(c, 0.9, () => { for (let i = 0; i < 26; i++) { const along = -3 + 6 * hash(71, i); if (i % 3 === 1 && Math.abs(along) < 1.2) continue; const o = spot(1 + i % 3, [along, 1.7 + 1.1 * hash(72, i), 1.25 + 1.3 * hash(73, i)]); c.box(o, 0.05 + 0.16 * hash(74, i), 0.05 + 0.1 * hash(75, i), 0.05 + 0.13 * hash(76, i), i, i * 2 + 0.0006 * t, 0, i % 3 ? CREAM : [0.6, 0.35, 0.25], 1); } });
      const go = runner(t, [[0, L([-14, 0, 5.2])], [110, L([-7.6, 0, 5.4])], [330, L([-7.5, 0, 5.4])]], { yaw: -0.9 }); guest(c, 'shift', [go[0], t > 112 ? -0.95 : go[1], go[2]], 0.85, t > 130 ? { headPitch: -0.5 } : {});
      guest(c, 'aur', runner(t, [[0, L([-16, 0, 5.8])], [130, L([-9.4, 0, 5.8])], [330, L([-9.3, 0, 5.8])]], { yaw: -0.8 }), 0.85, t > 130 ? { headPitch: -0.4 } : {});
      if (c.glow()) c.glowAt([14, 3, 0], 7, RED, 0.22 + 0.03 * Math.sin(t * 0.1));
    },
  }));

  // ---- 2
  scenes.push(scene({
    id: 'him', name: 'The Signalman', kind: 'His arm is the signal', length: 300, cam: { target: [2.4, 2.0, -0.6], yaw: -0.5, pitch: 0.05, dist: 7.4 }, slow: t => held(0.9 * shows(act(t, HIM))[0]),
    about: 'Something of theirs came down here out of the dark, and found a lamp burning low on the ground, and picked it up. In its light the end of its world hadn’t happened yet. So it stayed, and kept it lit. It has a railwayman’s coat now, and a signal’s arm where one of its own was. Two glasses swing across the lamp as the arm goes up and down. Straight out is red. Dropped is clear. He never does anything his arm hasn’t told you.',
    beats: [[0, 'He sounds the rails with a long hammer, and listens.'], [96, 'The arm goes up. The red glass comes across the lamp.'], [130, 'Stop.'], [186, 'It drops. The other glass.'], [204, 'Clear.'], [250, 'Hanging, it means nothing. He is only walking.']],
    build: ['3.5 blocks tall. The arm is two and a half more, and nothing about him is ever where you can’t see it.', 'His voice is dry and exact, and he gives the time as if you had asked. “Nine-fourteen. And a second. It’s always been nine-fourteen and a second.”', 'His lamp is the relic. It’s been Hugh’s since before you were born.'],
    draw(c, t) {
      const p = breath(paces(act(t, HIM), t, 1 - smooth(62, 78, t)), t), pos = [keys(t, [[0, 5.4], [76, 2.6], [300, 2.6]]), FLOOR, 0], tap = t < 76 ? 0.55 * Math.sin(t * 0.17 + 1) : 0; if (t < 80) p.ham = [0.55, -1, tap];
      const h = signalman(c, pos, Math.PI, p, t, 0.95); if (c.glow() && t < 76) { const k = Math.max(0, Math.abs(Math.sin(t * 0.085 + 0.5)) - 0.82) / 0.18; c.ring([h.hammer[0], 0.28, h.hammer[2]], UP, 0.3 + (1 - k) * 0.8, 0.07, 0, TAU, WARM, 0.7 * k); }
      shine(c, h, h.col, 0.9 * Math.max(h.red, h.teal), 9, 0.5, Math.PI);
    },
  }));
  const HIM = [[0, { hl: [0.8, 1.5, -0.7], look: [0, 0.42] }], [76, {}], [92, { hl: [0.42, 1.35, -0.8], ham: [0.25, -1, -0.15], look: [0, 0.05], chest: [0.02, 2.66, 0] }], [100, { sem: -1.6 }], [118, { sem: 0.12, head: [0.3, 3.24, 0] }, 'out'], [126, { sem: 0 }], [184, {}], [190, { sem: 0.1 }], [200, { sem: -1.08 }, 'in'], [208, { sem: -0.9 }], [214, { sem: -0.95 }], [246, {}], [268, { sem: -1.45, look: [0.3, 0.12] }], [300, {}]];

  // ---- 3
  const STOP = [[0, {}], [16, { sem: -1.6, look: [0, 0.05] }], [32, { sem: 0.1, chest: [0, 2.68, 0], head: [0.28, 3.22, 0] }, 'out'], [38, { sem: 0 }]];
  scenes.push(scene({
    id: 'red', name: 'On red, nothing arrives', kind: 'His one rule', length: 240, cam: { ...CAM, target: [0.6, 1.8, 0.4], dist: 12.5 }, slow: t => held(redOf(t, [[24, 0], [34, 1], [146, 1], [152, 0]])),
    about: 'While his arm is up, everything on its way to somebody stops short: an arrow, a blow, a falling stone, the train. It isn’t gone. It’s waiting. When the arm drops, all of it arrives at once. That goes for you, and it goes for him. So the red is when both sides get ready, and the clear is when you find out who did it better.',
    beats: [[0, 'One of you shoots. It hits, as it should.'], [32, 'Red.'], [48, 'This one doesn’t get there. Nor does the next.'], [80, 'So keep going. All of you. Everything you have.'], [146, 'The arm drops.'], [152, 'Everything arrives.']],
    build: ['Red lasts 5 seconds in the first part, 4 in the second, and as long as he can manage in the last. The bell says it once as it comes, twice as it goes.', 'What is held stays exactly where you see it, and is worth all of its damage. More than a tenth of his health landing in one second knocks him down for five.', 'He walks through the red as he likes, so what hangs in it is where he was. Clever players shoot where he’ll be standing when it clears.'],
    draw(c, t) {
      const down = smooth(152, 164, t) * (1 - smooth(222, 240, t)), pos = [4.6, FLOOR, 0], p = breath(act(t, [...STOP, [142, {}], [147, { sem: 0.12 }], [152, { sem: -1.05 }, 'in'], [156, { sem: -0.95 }], [166, { hip: [-0.25, 0.75, 0], chest: [-0.35, 1.72, 0], head: [-0.2, 2.2, 0], look: [0.2, -0.3], sem: -1.2, hl: [-0.4, 0.3, -0.9], ham: [-1, 0.05, -0.3], fr: [0.75, 0, 0.35], fl: [0.6, 0, -0.35], bare: 1 }, 'out'], [214, {}], [238, { ...REST }]]), t), h = signalman(c, pos, FACE, p, t, 0.95, t > 152 && t < 172 ? 1 - (t - 152) / 20 : 0);
      shine(c, h, h.col, 0.8 * Math.max(h.red, h.teal) * (1 - down), 12, 0.7, FACE); bell(c, 34, t); bell(c, 148, t, 2);
      const at = add(pos, [0, 2.3, 0]), shot = (from, t0, stop, col, size) => { if (t < t0) return; const far = 0.08 * (t - t0), free = t0 < 24, k = free ? clamp((t - t0) / 10, 0, 1) : t < 150 ? stop * ease.out(clamp((t - t0) / 9, 0, 1)) + 0.0005 * far : mix(stop, 1, ease.in(clamp((t - 150) / 5, 0, 1))); if (k >= 1) { lands(c, lerp(from, at, 0.96), free ? t0 + 10 : 155, t, free ? 0.6 : 0.8 + size); return; } const o = lerp(from, at, k); size ? orb(c, o, size, col) : arrow(c, o, at); };
      const who = [['walker', [-5.6, 0, 1.8]], ['aur', [-4.2, 0, 4.6]], ['sun', [-4.4, 0, -3.0]], ['heavy', [-1.4, 0, 5.2]]], hands = who.map(([, q]) => add(L(q), [0.5, 1.45, 0]));
      shot(hands[0], 4, 1, 0, 0); shot(hands[0], 44, 0.62, 0, 0); shot(add(hands[0], [0, 0.1, 0.1]), 60, 0.55, 0, 0);
      for (let i = 0; i < 4; i++) shot(add(hands[0], [0, 0.12 * Math.sin(i * 2), 0.14 * (i - 1.5)]), 82 + i * 14, 0.5 + 0.07 * (i % 3), 0, 0); for (let i = 0; i < 3; i++) { shot(add(hands[1], [0, 0.3 * i, 0]), 80 + i * 18, 0.56 + 0.06 * i, rgb(0x4fe0a8), 0.32); shot(add(hands[2], [0, 0.35 * i, 0]), 86 + i * 18, 0.52 + 0.07 * i, rgb(0xffc23c), 0.38); } shot(add(hands[3], [0, 0.7, 0]), 104, 0.42, rgb(0x8a7f9a), 0.62);
      who.forEach(([w, q], i) => { const busy = i ? t > 78 && t < 142 : t < 142, s = Math.max(0, Math.sin(t * 0.36 + i)); guest(c, w, [L(q), face(q, pos), {}], 0.85, busy ? { raiseR: 1.45 + 0.15 * s, raiseL: i ? 1.3 * s : 1.5, lean: 0.08 * s } : t > 152 ? { lean: 0.1, raiseR: 0.4 } : {}); });
    },
  }));

  // ---- 4
  scenes.push(scene({
    id: 'steps', name: 'Your own steps', kind: 'What the red does to you', length: 240, cam: { ...CAM, target: [-0.4, 1.4, 1.2], yaw: -1.1, pitch: 0.36, dist: 11.5 }, slow: t => held(redOf(t, [[24, 0], [34, 1], [128, 1], [134, 0]])),
    options: [{ key: 'you', label: 'You', values: [['run', 'Run about'], ['still', 'Stand still'], ['aside', 'Run, then step off']] }],
    about: 'You can move in the red, but the light of you can’t keep up. Every couple of steps it leaves a you behind, and when the arm drops they all come home, along the way you went, as hard as you ran. Stand still and there’s nobody to come. Or go where you must, and be off the end of your own road when it clears.',
    beatsFor: o => o.you === 'still' ? [[0, 'He is putting his arm up.'], [34, 'Red. You don’t move a foot.'], [132, 'Clear, and nothing comes.']] : [[0, 'He is putting his arm up.'], [34, 'Red, and you run.'], [60, 'There you are, and there, and there.'], [132, 'Clear. Here they come.'], [142, o.you === 'aside' ? 'You aren’t there any more.' : 'And you’re standing at the end of it.']],
    build: ['One every 2 blocks, 3 damage each, and they can’t be blocked. They run your path, never at you: one step to the side and they go by.', 'Everybody sees everybody’s. A friend standing in your road is hit by you.', 'In Redshift’s hands this is no trap. Their late images are theirs, and go for him.', 'It’s how a child’s game goes, so nobody needs telling twice.'],
    draw(c, t) {
      const you = this.opt.you, pos = [6.6, FLOOR, 0], p = breath(act(t, [...STOP, [126, {}], [129, { sem: 0.12 }], [134, { sem: -1.05 }, 'in'], [138, { sem: -0.95 }], [190, {}], [214, { sem: -1.45 }]]), t), h = signalman(c, pos, FACE, p, t, 0.95); shine(c, h, h.col, 0.7 * Math.max(h.red, h.teal), 13, 0.7, FACE); bell(c, 34, t); bell(c, 130, t, 2);
      const path = you === 'still' ? [[0, L([-1.5, 0, 3.4])]] : [[0, L([-6.4, 0, 4.2])], [40, L([-6.4, 0, 4.2])], [64, L([-3.2, 0, -0.6])], [84, L([0.6, 0, 0.4])], [102, L([2.2, 0, 4.2])], [122, L([-1.6, 0, 4.8])], ...(you === 'aside' ? [[132, L([-1.6, 0, 4.8])], [138, L([-2.4, 0, 2.6]), 'out']] : [])];
      const r = you === 'still' ? [path[0][1], 0, {}] : runner(t, path, { yaw: 0 }), way = you === 'still' ? null : road(path, 40, 122); let struck = -1;
      if (way) {
        const n = Math.floor(way.long / 1.7);
        for (let i = 0; i < n; i++) {
          const s = i * 1.7 + 0.3, born = way.when(s); if (t < born + 3) continue; const run = t < 134 ? 0 : (t - 134) * 1.15, at = s + run, hit = 134 + (way.long - s) / 1.15, col = t < 134 ? mixc(RED, HOT, 0.12 + 0.25 * i / n) : TEAL;
          if (at < way.long) late(c, 'shift', way.at(at), way.yaw(at), t < 134 ? { legR: 0.8 * (i % 2 ? 1 : -1), legL: -0.8 * (i % 2 ? 1 : -1), raiseR: -0.6, raiseL: 0.6, lean: 0.2 } : { legR: Math.sin(t + i), legL: -Math.sin(t + i), lean: 0.4, raiseR: 1.2 }, col, 0.6 * smooth(born, born + 8, t));
          else { if (you === 'run') { struck = Math.max(struck, hit); lands(c, add(way.at(way.long), [0, 0.7 + 0.8 * hash(8, i), 0]), hit, t, 0.4); } else if (t < hit + 14) { const o = t - hit, end = way.at(way.long), y = way.yaw(way.long); late(c, 'shift', add(end, [Math.cos(y) * o * 0.4, 0, Math.sin(y) * o * 0.4]), y, { lean: 0.4 }, TEAL, 0.4 * (1 - o / 14)); } }
          if (c.glow() && t > 134 && at < way.long) { const a = way.at(at), b = way.at(Math.max(0, at - 1.6)); c.quad(add(b, [0, 0.15, 0]), add(a, [0, 0.15, 0]), add(a, [0, 1.7, 0]), add(b, [0, 1.7, 0]), RED, 0, 0.35, 0.35, 0); }
        }
        if (c.soft()) for (let s = 0; s < way.long - 0.5; s += 0.5) if (t > way.when(s)) { const a = way.at(s), b = way.at(s + 0.5), y = way.yaw(s + 0.25), n2 = [-Math.sin(y) * 0.42, 0.16, Math.cos(y) * 0.42], m2 = [Math.sin(y) * 0.42, 0.16, -Math.cos(y) * 0.42], al = 0.55 * (1 - smooth(160, 185, t)); c.quad(add(a, n2), add(b, n2), add(b, m2), add(a, m2), RED, al, al, al, al); }
      }
      const hurt = struck > 0 ? Math.max(0, 1 - (t - struck) / 14) : 0, first = way ? 134 + 0.4 : 999, fall = you === 'run' ? smooth(150, 162, t) * (1 - smooth(214, 232, t)) : 0;
      guest(c, 'shift', [add(r[0], [-0.6 * fall, 0, 0.3 * fall]), r[1], r[2]], 0.9, you === 'run' && t > first ? { hurt: 0.45 * hurt, lean: 0.3 * hurt - 0.9 * fall, tumble: -0.4 * fall, raiseR: 0.8 * hurt } : you === 'still' && t > 34 && t < 136 ? { raiseR: 0.2, raiseL: 0.2, spreadR: 0.25, spreadL: 0.25 } : {});
    },
  }));

  // ---- 5
  const SPOTS = [[-2.6, 0, 4.0], [0.4, 0, 3.4], [2.6, 0, 4.6]];
  scenes.push(scene({
    id: 'taps', name: 'Three taps', kind: 'A blow you’ve already seen', length: 230, cam: { ...CAM, target: [0.4, 1.6, 2.2], yaw: -1.2, pitch: 0.3, dist: 10.5 }, slow: t => held(redOf(t, [[12, 0], [20, 1], [140, 1], [146, 0]])),
    options: [{ key: 'you', label: 'You', values: [['out', 'Get out from under'], ['stay', 'Stay put']] }],
    about: 'He uses the red as you do. He walks round you with the long hammer and swings it, once, twice, three times, and each one stops in the air over the place it’s meant for. You can see every one of them. You can count them. Then he goes back to his line, and puts his arm down.',
    beats: [[0, 'Red.'], [28, 'One.'], [62, 'Two.'], [96, 'Three. That one’s over you.'], [128, 'He is back on his line.'], [144, 'The arm drops, and so do they.']],
    build: ['Two blows in the first part, three in the second, five in the last. 9 damage each, 1.6 blocks across, and the place is fixed when he swings.', 'Three steps get you out from under one, and three steps cost you two of your own images. That’s the choice, every time.', 'A blow that hangs can be hit. Break it with something strong and it falls to bits: Heavyweight, Sunborn, Entropy, or three of you together.'],
    draw(c, t) {
      const stay = this.opt.you === 'stay', T = [40, 74, 108], from = SPOTS.map(q => add(q, [1.6, 0, -1.5])), home = [5.6, 0, 0], path = [[0, L(home)], [12, L(home)], [30, L(from[2])], [42, L(from[2])], [62, L(from[1])], [76, L(from[1])], [96, L(from[0])], [110, L(from[0])], [136, L(home)]], order = [2, 1, 0], pos = keys(t, path), nx = keys(t + 1, path), go = Math.min(1, K.dist(pos, nx) * 8);
      const which = t < 52 ? 0 : t < 86 ? 1 : t < 120 ? 2 : 3, aim = which < 3 ? SPOTS[order[which]] : [-6, 0, 2], yaw = go > 0.2 ? face(pos, nx) : face(pos, aim), swing = T.map(q => smooth(q - 10, q - 3, t) - smooth(q - 3, q, t) * 1), up = which < 3 ? smooth(T[which] - 14, T[which] - 4, t) : 0, dn = which < 3 ? smooth(T[which] - 3, T[which], t) * (1 - smooth(T[which] + 4, T[which] + 12, t)) : 0;
      const base = act(t, [[0, { sem: -1.45 }], [6, { sem: -1.6 }], [18, { sem: 0 }, 'out'], [138, {}], [141, { sem: 0.12 }], [146, { sem: -1.05 }, 'in'], [150, { sem: -0.95 }], [200, {}], [224, { sem: -1.45 }]]), p = { ...paces(breath(base, t), t * 1.4, go) }; const w = Math.max(0, up - dn);
      p.hl = lerp(p.hl, dn > 0 ? [1.15, 1.7, -0.2] : [0.1, 3.5, -0.7], Math.max(w, dn)); p.ham = lerp(p.ham, dn > 0 ? [0.8, -0.75, 0.05] : [-0.7, 0.8, 0.1], Math.max(w, dn)); p.grip = mix(0.5, 0.25, Math.max(w, dn)); p.chest = add(p.chest, [0.35 * dn - 0.18 * w, -0.12 * dn, 0]);
      const h = signalman(c, pos, yaw, p, t, 0.95); shine(c, h, h.col, 0.5 * Math.max(h.red, h.teal), 11, 0.7, yaw); bell(c, 20, t); bell(c, 142, t, 2);
      const from0 = L([-2.4, 0, 3.9]), r = stay ? [from0, 0.3, {}] : runner(t, [[0, from0], [114, from0], [128, L([-4.6, 0, 1.8]), 'soft'], [156, L([-4.6, 0, 1.8])], [160, L([-4.9, 0, 0.3])]], { yaw: 0.2 });
      order.forEach((s, i) => {
        const q = L(SPOTS[s]), t0 = T[i], drop = ease.in(clamp((t - 146) / 4, 0, 1)), top = add(q, [1.1, 2.5, -1.0]), head = lerp(add(q, [0, 1.75, 0]), add(q, [0, 0.25, 0]), drop); if (t < t0) return; if (c.glow() && t < 146) for (let j = 0; j < 6; j++) c.quad(add(q, [-0.03, 0.2 + j * 0.24, 0.03]), add(q, [0.03, 0.2 + j * 0.24, -0.03]), add(q, [0.03, 0.32 + j * 0.24, -0.03]), add(q, [-0.03, 0.32 + j * 0.24, 0.03]), HOT, 0.8, 0.8, 0.8, 0.8);
        if (t < 150) { const v = seen(c, RED, 0.72, 0.55); if (!c.solid()) { const put = (at, hh, M, col) => v.boxM(at, hh, M, col), d = norm(sub(head, lerp(top, add(q, [1.1, 1.2, -1.0]), drop))); hammer(put, sub(head, mul(d, 1.5)), d, 0.3, 1.8); for (let j = 1; j < 4; j++) { const o = add(head, mul([0.42, 0.42, -0.36], j)); if (c.glow()) c.glowAt(o, 0.5 - 0.09 * j, RED, 0.3); } } if (c.solid()) hammer((at, hh, M, col) => c.boxM(at, hh, M, col, A), sub(head, mul(norm(sub(head, top)), 1.5)), norm(sub(head, top)), 0.3, 1.8); }
        mark(c, q, 1.6, t < 146 ? smooth(t0, 146, t) * 0.92 : t < 150 ? 1 : 0, t > 146 ? HOT : RED); lands(c, add(q, [0, 0.3, 0]), 150, t, 0.6); dust(c, q, 150, t, 1.5, 0.5); burst(c, q, 150, t, 12, 20 + i, STONE, 0.2, 0.12);
      });
      const hit = stay && t > 150, fl = hit ? ease.out(clamp((t - 150) / 16, 0, 1)) : 0, moved = !stay && t > 118 ? road([[0, from0], [114, from0], [128, L([-4.6, 0, 1.8]), 'soft']], 114, 128) : null;
      if (moved) for (let i = 0; i < 2; i++) { const s = 0.5 + i * 1.5, at = s + (t < 146 ? 0 : (t - 146) * 1.0); if (at < moved.long) late(c, 'aur', moved.at(at), moved.yaw(at), { legR: 0.7, legL: -0.7, lean: 0.2 }, t < 146 ? RED : TEAL, 0.55); }
      guest(c, 'aur', [add(r[0], [-2.2 * fl, 0.9 * Math.sin(fl * Math.PI), 0.8 * fl]), hit ? 0.3 : r[1], r[2]], 0.9, hit ? { tumble: 1.45 * fl, hurt: 1 - fl * 0.7 } : t > 100 && t < 114 ? { headPitch: -0.6 } : {});
    },
  }));

  // ---- 6
  scenes.push(scene({
    id: 'clear', name: 'The 9:14', kind: 'What clear means', length: 220, cam: { target: [-2.4, 1.9, 0], yaw: -1.05, pitch: 0.27, dist: 16 }, slow: t => held(redOf(t, [[8, 0], [16, 1], [96, 1], [102, 0]])),
    options: [{ key: 'you', label: 'You', values: [['off', 'Get off the line'], ['on', 'Stand on it']] }],
    about: 'All through the red it’s been standing at the mouth of the tunnel, light packed up against light. The rails say which line it’s on. When the arm drops the line is clear, and that’s all the warning there is ever going to be. It goes through the hall from end to end in half a second.',
    beats: [[0, 'He puts the line at red.'], [30, 'Something has pulled up in the tunnel. The far line is singing.'], [70, 'Louder.'], [98, 'Clear.'], [102, 'The 9:14, a second late.'], [140, 'And round it goes.']],
    build: ['15 damage and thrown: the hardest blow he has. It is only ever on a line that has been singing for 4 seconds.', 'It never comes in the red, so the red is when you cross.', 'It takes no notice of whose side anybody is on. See “Change the points”.', 'From the second part on, both lines can sing, and one of them is lying: only one has the light bunched up at the end of it.'],
    draw(c, t) {
      const on = this.opt.you === 'on', line = FAR, pos = [7.4, FLOOR, 1.2], p = breath(act(t, [[0, { sem: -1.45 }], [4, { sem: -1.6 }], [14, { sem: 0 }, 'out'], [92, {}], [96, { sem: 0.12 }], [101, { sem: -1.05 }, 'in'], [105, { sem: -0.95 }], [160, {}], [186, { sem: -1.45 }]]), t), h = signalman(c, pos, FACE, p, t, 0.95); shine(c, h, h.col, 0.6 * Math.max(h.red, h.teal), 13, 0.7, FACE); bell(c, 16, t); bell(c, 98, t, 2);
      sings(c, line, smooth(22, 92, t) * (1 - smooth(126, 140, t)), -24, 16, t < 98 ? mixc(RED, TEAL, 0.15) : TEAL); const x = t < 102 ? mix(-30, -10.4, ease.out(clamp((t - 14) / 22, 0, 1))) + 0.004 * t : -10 + (t - 102) * 3.1; ghost(c, x, line, smooth(16, 32, t) * (1 - smooth(134, 150, t)), t < 102 ? 1 : 0);
      const stand = L([-0.6, 0, -3.2]), r = on ? [stand, Math.PI, {}] : runner(t, [[0, stand], [76, stand], [92, L([0.2, 0, 0.4])]], { yaw: Math.PI }), hitAt = 102 + (9.4 / 3.1), fl = on ? clamp((t - hitAt) / 26, 0, 1) : 0, wind = !on ? smooth(106, 112, t) * (1 - smooth(120, 134, t)) : 0;
      if (on) lands(c, add(stand, [0, 1, 0]), hitAt, t, 1.6);
      guest(c, 'walker', [on ? add(stand, [7.5 * ease.out(fl), 2.6 * Math.sin(fl * Math.PI), 2.4 * fl]) : r[0], on ? Math.PI : r[1], r[2]], 0.9, on && fl > 0 ? { tumble: -4.4 * fl, hurt: 1 - 0.7 * fl, raiseR: 2, raiseL: 1.4 } : { lean: 0.35 * wind, raiseR: 1.6 * wind });
      const a = L([-4.6, 0, 3.4]); guest(c, 'aur', [a, 0.05, {}], 0.85, { raiseR: 1.5 * wind, lean: 0.3 * wind });
      for (let i = 0; i < 18 && c.glow(); i++) { const q = t - 104 - i * 0.4; if (q > 0 && q < 18) c.glowAt([-16 + i * 1.7 + q * 0.3, 0.3 + 0.12 * q * hash(5, i) - 0.012 * q * q, line + (i % 2 ? 0.8 : -0.8)], 0.16, WARM, 0.9 * (1 - q / 18)); }
    },
  }));

  // ---- 7
  scenes.push(scene({
    id: 'arm', name: 'Neck and knee', kind: 'The arm itself', length: 200, cam: { target: [0, 1.5, 0.4], yaw: -Math.PI / 2 + 0.25, pitch: 0.32, dist: 10.5 },
    options: [{ key: 'you', label: 'You', values: [['right', 'Read it'], ['wrong', 'Don’t']] }],
    about: 'Come close and he turns on his heel with the arm out, all the way round: two and a half blocks of iron board. If it goes out level, it’s coming at your neck, so crouch. If it goes out low, it’s your knees, so jump. The arm shows you which before it moves, because that is what a signal is for.',
    beats: [[0, 'You have got in close.'], [18, 'Level.'], [36, 'Round. Crouch.'], [78, 'Low.'], [96, 'Round the other way. Jump.'], [136, 'He has gone too far round. His back is to you.']],
    build: ['Within 4 blocks of him: 8 damage and thrown. A second and a bit from the arm to the blow.', 'Miss with both and he overreaches: two seconds of his back, at one and a half times the damage.', 'In the second part he has two arms, one at each height, and you go through the gap between them.'],
    draw(c, t) {
      const right = this.opt.you === 'right', spin = TAU * ease.soft(clamp((t - 34) / 24, 0, 1)) - (TAU + 2.4) * ease.soft(clamp((t - 94) / 26, 0, 1)) + 2.4 * smooth(168, 190, t), pos = [0, FLOOR, 0], yaw = Math.PI + 0.3 + spin, low = smooth(74, 84, t) * (1 - smooth(126, 140, t));
      const p = breath(act(t, [[0, {}], [16, { sem: 0.18, semF: -0.5, chest: [0, 2.62, 0.05] }, 'out'], [32, { semF: -0.75, sem: 0.02 }], [38, { semF: 0.1, sem: 0 }, 'hit'], [60, {}], [70, { sem: -0.3, semF: 0.6 }], [82, { sem: -0.52, semF: 0.95, hip: [0, 1.15, 0], chest: [0.35, 2.0, 0.1], head: [0.65, 2.45, 0.05], fr: [0.45, 0, 0.45], fl: [-0.45, 0, -0.4] }], [96, { semF: 0.1 }, 'hit'], [122, {}], [134, { sem: -1.2, hip: [0.1, 1.35, 0], chest: [0.55, 2.2, 0.1], head: [0.95, 2.5, 0], look: [0, 0.6] }], [164, {}], [186, { ...REST }]]), t), h = signalman(c, pos, yaw, p, t, 0.95);
      const going = (t > 34 && t < 58) || (t > 94 && t < 120); if (!c.solid() && going) { const dirn = t < 60 ? 1 : -1; for (let i = 0; i < 7; i++) { const q = i * 0.13 * dirn, rot = v => { const d = sub(v, pos), cs = Math.cos(-q), sn = Math.sin(-q); return add(pos, [d[0] * cs - d[2] * sn, d[1], d[0] * sn + d[2] * cs]); }, q1 = (i + 1) * 0.13 * dirn, rot1 = v => { const d = sub(v, pos), cs = Math.cos(-q1), sn = Math.sin(-q1); return add(pos, [d[0] * cs - d[2] * sn, d[1], d[0] * sn + d[2] * cs]); }; c.quad(rot(h.arm[0]), rot(h.tip), rot1(h.tip), rot1(h.arm[0]), RED, (c.soft() ? 0.34 : 0.2) * (1 - i / 7), (c.soft() ? 0.5 : 0.34) * (1 - i / 7), (c.soft() ? 0.5 : 0.34) * (1 - (i + 1) / 7), (c.soft() ? 0.34 : 0.2) * (1 - (i + 1) / 7)); } }
      if (c.soft() || c.glow()) { const k = Math.max(smooth(16, 24, t) * (1 - smooth(56, 60, t)), smooth(78, 86, t) * (1 - smooth(118, 124, t))), y = t < 66 ? 1.62 : 0.55; if (c.soft()) c.disc([0, 0.24, 0], UP, 3.7, mul(RED, 0.5), 0.2 * k, 0.4 * k); if (c.glow()) { c.ringUp([0, 0.26, 0], 3.7, 0.09, RED, 0.8 * k); c.ringUp([0, y, 0], 3.3, 0.06, RED, 0.5 * k); } }
      const people = [['shift', [2.2, 0, 1.9]], ['heavy', [-2.3, 0, 1.4]], ['walker', [-0.6, 0, 2.7]]];
      people.forEach(([w, q], i) => { const wrong = !right && i < 2, y = face(q, pos), duck = smooth(26, 34, t) * (1 - smooth(58, 66, t)), jump = Math.max(0, Math.sin(clamp((t - 96 - i * 2) / 18, 0, 1) * Math.PI)), hit = i ? 104 : 44, fl = wrong ? ease.out(clamp((t - hit) / 14, 0, 1)) * (1 - 0) : 0, d = norm([q[0], 0, q[2]]); if (wrong) lands(c, add(L(q), [0, i ? 0.6 : 1.5, 0]), hit, t, 0.8); const dk = wrong ? 0 : duck, jp = wrong ? 0 : jump, back = t > 136 && !wrong ? smooth(136, 146, t) * (1 - smooth(168, 176, t)) : 0, at = lerp(L(q), add(pos, mul(d, 1.5)), back); guest(c, w, [add(at, [d[0] * 2.4 * fl, 1.5 * jp + 0.9 * Math.sin(fl * Math.PI), d[2] * 2.4 * fl]), y, {}], 0.9, fl ? { tumble: (i ? 1.45 : -1.45) * fl, hurt: 1 - 0.7 * fl } : dk ? { lean: 0.75 * dk, legR: 0.7 * dk, legL: -0.5 * dk, headPitch: 0.3 * dk } : jp ? { legR: 1.1 * jp, legL: 0.8 * jp, raiseR: -0.6 * jp, raiseL: -0.6 * jp } : back > 0.9 ? { raiseR: 1.4 + 0.6 * Math.sin(t * 0.7 + i), lean: 0.2 } : { raiseR: 0.5 }); });
    },
  }));

  // ---- 8
  scenes.push(scene({
    id: 'points', name: 'Change the points', kind: 'What opens him', length: 270, cam: { target: [1.0, 1.9, 0.2], yaw: -1.1, pitch: 0.27, dist: 14.5 }, slow: t => held(redOf(t, [[8, 0], [16, 1], [118, 1], [124, 0]])),
    about: 'A signalman stands by his line, and he won’t leave it with a train due. So in the red, find out which line is singing, get two of you to the lever by the wall, and send the 9:14 down the other one. His. He’ll hear the points go over. He just can’t be anywhere else, not with his arm up.',
    beats: [[0, 'Red. The far line is singing, and he’s standing by the near one.'], [40, 'Two of you to the lever. It’s stiff.'], [84, 'Over it goes, and the light jumps lines.'], [104, 'He looks down.'], [122, 'Clear.'], [130, 'Nine-fourteen, and a second.'], [146, 'The glasses are off the lamp. Now, all of you.']],
    build: ['It costs him a twentieth of his health, and he’s down for 6 seconds with the lamp bare. While it’s bare, every blow on it counts double.', 'The lever takes 4 seconds alone, 2 with two of you. Aurora can throw it from across the hall, and Overgrowth can hold it over.', 'He learns. In the second part he stands off the line until the last second, so throw it late.', 'His line: “That’s not the right road. That’s not the —”'],
    draw(c, t) {
      const over = smooth(84, 92, t), lever = [-5.2, 0, -6.6], pos0 = [4.4, 0, 3.1], hitAt = 124 + (17.2 / 3.1), fl = ease.out(clamp((t - hitAt) / 22, 0, 1)), up = smooth(228, 256, t), pos = add(L(pos0), [4.6 * fl, 0.9 * Math.sin(Math.min(1, fl * 1.05) * Math.PI) * (1 - up), -1.6 * fl]), down = { hip: [-0.1, 0.5, 0], chest: [-0.85, 0.75, 0], head: [-1.35, 1.0, 0], look: [0, -0.9], sem: 0.4, semF: 0.4, hl: [-1.0, 0.3, -1.3], ham: [-0.2, 0.05, -1], fr: [0.95, 0.05, 0.4], fl: [0.8, 0.1, -0.45], bare: 1 };
      const p = breath(act(t, [[0, {}], [4, { sem: -1.6 }], [14, { sem: 0 }, 'out'], [92, {}], [106, { look: [0.5, 0.5], head: [0.42, 3.05, 0.05] }], [116, { look: [0, 0.1], sem: 0.1 }], [122, { sem: -1.05 }, 'in'], [128, { sem: -0.95, look: [0, -0.1], hl: [0.9, 2.2, -0.6] }], [136, down, 'out'], [226, {}], [258, { ...REST }]]), t), h = signalman(c, pos, FACE, p, t, 0.95, fl > 0 && t < hitAt + 30 ? 1 - (t - hitAt) / 30 : 0); if (fl === 0) shine(c, h, h.col, 0.6 * Math.max(h.red, h.teal), 12, 0.7, FACE); bell(c, 16, t); bell(c, 120, t, 2);
      sings(c, FAR, smooth(20, 60, t) * (1 - over), -24, 16, mixc(RED, TEAL, 0.15)); sings(c, NEAR, over * (1 - smooth(150, 164, t)), -24, 16, t < 120 ? mixc(RED, TEAL, 0.15) : TEAL);
      const x = t < 124 ? mix(-34, -18.4, ease.out(clamp((t - 14) / 22, 0, 1))) : -18.2 + (t - 124) * 3.1, k = smooth(16, 32, t) * (1 - smooth(156, 172, t)); ghost(c, x, FAR, k * (1 - over), t < 124 ? 1 : 0); ghost(c, x, NEAR, k * over, t < 124 ? 1 : 0); lands(c, add(L(pos0), [0, 1.7, 0]), hitAt, t, 2.2); burst(c, L(pos0), hitAt, t, 16, 9, IRON, 0.3, 0.12);
      if (c.solid()) under(c, 0.9, () => { c.box([lever[0], 0.25, lever[2]], 0.5, 0.25, 0.3, 0, 0, 0, IRON, A); c.box([lever[0] + mix(-0.4, 0.4, over), 1.0, lever[2]], 0.06, 0.75, 0.06, 0, 0, mix(0.5, -0.5, over), STEEL, A); c.box([lever[0] + mix(-0.75, 0.75, over), 1.66, lever[2]], 0.09, 0.14, 0.09, 0, 0, 0, ENAMEL, A); }); if (c.glow()) c.glowAt([lever[0], 2.5, lever[2] - 0.5], 0.7, mixc(RED, TEAL, over), 0.7);
      const pull = smooth(44, 50, t) * (1 - smooth(94, 100, t)), near = q => add(pos, q);
      [['walker', L([-8, 0, 1]), add(L(lever), [-1.0, 0, 0.9]), [-1.8, 0, 0.3]], ['heavy', L([-6.5, 0, 3.6]), add(L(lever), [0.2, 0, 1.1]), [-1.2, 0, -1.7]], ['sun', L([-3.4, 0, 0.8]), L([-3.0, 0, 0.4]), [-0.4, 0, 1.8]], ['aur', L([-6, 0, -1]), L([-1.4, 0, -0.9]), [0.9, 0, -1.9]]].forEach(([w, a, b, d], i) => { const end = L(add(add(pos0, [4.6, 0, -1.6]), d)), r = runner(t, [[0, a], [14, a], [42, b], [140 + i * 3, b], [160 + i * 3, end]], { yaw: i < 2 ? -Math.PI / 2 : 0.4 }), hits = t > 162 + i * 3 && t < 226; guest(c, w, [r[0], hits ? face(r[0], pos) : r[1], r[2]], 0.9, hits ? { raiseR: 1.0 + 0.9 * Math.sin(t * 0.62 + i * 2), raiseL: i % 2 ? 1.2 : 0, lean: 0.32 } : i < 2 && pull > 0 ? { raiseR: 1.4, raiseL: 1.4, lean: mix(-0.25, 0.3, smooth(50, 88, t)) * pull } : {}); if (hits && c.glow() && (t + i * 5) % 14 < 5) c.glowAt(h.lamp, 0.9, HOT, 0.6); });
    },
  }));

  // ---- 9
  scenes.push(scene({
    id: 'both', name: 'Both arms', kind: 'The second part', length: 300, cam: { target: [0, 1.9, 0.4], yaw: -Math.PI / 2 + 0.3, pitch: 0.34, dist: 14.5 },
    slow: t => { const s = keys(t, [[0, 0], [82, 0], [92, 1], [300, 1]]), x = split(t); return { at: s > 0 ? [0, 1, 2, 3, 4].map(i => [x < 0 ? -26 : 26, 0, -10 + i * 5, 26 + 0]) : [[0, 0, 900, 1]], by: s, sky: 0.3 * s, rim: HOT, rimBy: 0.5 }; },
    about: 'He throws the hammer down, puts his hand up to the gantry, and takes the other arm off it. Now one of them is up while the other is down, and the hall is cut in two. Red on that side: what you do there waits. Clear on this one: what was waiting there comes down. Then he changes them over.',
    beats: [[0, 'He lets go of the hammer.'], [34, 'He takes the other one.'], [84, 'Red here. Clear there.'], [120, 'What he hung on the red side hangs. On the clear side, it lands.'], [168, 'Over.'], [174, 'And now the other way about.'], [236, 'Stand on the seam and you’re in both.']],
    build: ['From two thirds of his health to one third. The halves change every 4 seconds, then every 3.', 'Cross with nothing behind you: your images on the red side come after you when it changes, straight over the line.', 'It’s the best part for the four of you to split up. Two fill the red side with everything they have, and call it when he is standing in it.'],
    draw(c, t) {
      const pos = [0, FLOOR, -3.4], cut = smooth(82, 92, t), x = split(t), swap = 168;
      const p = breath(act(t, [[0, {}], [14, { hl: [1.0, 1.7, -1.0], ham: [1, -0.4, -0.5] }], [22, { hl: [0.7, 2.9, -0.9] }, 'out'], [34, { hl: [0.1, 3.9, -0.7], head: [0.2, 3.25, 0], look: [-0.4, -0.5] }], [50, { hl: [0.3, 2.7, -0.6], two: 0, look: [0, 0.1] }], [56, { two: 0 }], [57, { two: 1, semL: -1.2 }, 'line'], [70, { semL: -1.55, sem: -1.55 }], [84, { sem: 0, semL: -0.95 }, 'out'], [164, {}], [168, { sem: 0.1, semL: -0.85 }], [174, { sem: -0.95, semL: 0 }, 'hit'], [262, {}], [280, { sem: -1.45, semL: -1.45 }]]), t);
      const h = signalman(c, pos, Math.PI / 2, p, t, 0.95);
      if (c.solid() && t > 16 && t < 200) { const f = clamp((t - 18) / 14, 0, 1); hammer((at, hh, M, col) => c.boxM(at, hh, M, col, A), lerp(add(pos, [0.8, 2.0, 1.1]), [2.6, 0.3, -0.6], f), norm(lerp([0.4, -0.3, 1], [1, 0, 0.3], f)), 0.5); }
      if (cut > 0) { if (c.glow()) { c.quad([0, 0.2, -7.4], [0, 0.2, 7.6], [0, 6.2, 7.6], [0, 7.6, -7.4], HOT, 0.16 * cut, 0.16 * cut, 0.03, 0.03); c.quad([-0.09, 0.27, -7.4], [-0.09, 0.27, 7.6], [0.09, 0.27, 7.6], [0.09, 0.27, -7.4], HOT, 0.95 * cut, 0.95 * cut, 0.95 * cut, 0.95 * cut); } if (c.soft()) { const s = x < 0 ? 1 : -1; c.quad([0, 0.23, -7.4], [0, 0.23, 7.6], [s * 13, 0.23, 7.6], [s * 13, 0.23, -7.4], TEAL, 0.26 * cut, 0.26 * cut, 0.05, 0.05); } }
      const blows = [[[-3.0, 0, 2.6], 100, 172], [[-5.6, 0, 0.2], 116, 172], [[-2.6, 0, 5.4], 132, 172], [[3.2, 0, 2.2], 96, 110], [[5.8, 0, 3.6], 120, 134], [[3.0, 0, 4.4], 186, 262], [[5.2, 0, 1.4], 206, 262], [[-3.6, 0, 3.6], 196, 210]];
      for (const [q, a, b] of blows) { if (t < a || t > b + 30) continue; const at = L(q), k = ease.in(clamp((t - b) / 4, 0, 1)), hd = lerp(add(at, [0, 2.3, 0]), add(at, [0, 0.35, 0]), k); if (t < b + 4) { const v = seen(c, RED, 0.75, 0.5), put = c.solid() ? (o, hh, M, col) => c.boxM(o, hh, M, mixc(col, RED, 0.35), A) : (o, hh, M, col) => v.boxM(o, hh, M, col); put(add(hd, [0, 0.6, 0]), [0.24, 0.24, 0.55], K.rotY(0.4), STEEL); if (c.glow()) c.line(add(hd, [0, 0.8, 0]), add(hd, [0, 2.6, 0]), 0.2, RED, 0.4 * smooth(a, a + 6, t), 0); } mark(c, at, 1.4, t < b ? smooth(a, b, t) : t < b + 4 ? 1 : 0, t > b ? HOT : RED); lands(c, add(at, [0, 0.4, 0]), b + 4, t, 0.9); dust(c, at, b + 4, t, 1.2, 0.4); }
      for (const [w, path] of [['shift', [[0, [4, 0, 5]], [96, [4, 0, 5]], [112, [1.2, 0, 5.4]], [160, [1.2, 0, 5.4]], [182, [-1.6, 0, 5.6]], [300, [-1.6, 0, 5.6]]]], ['aur', [[0, [5.4, 0, 0.4]], [170, [5.4, 0, 0.4]], [190, [7.6, 0, 3.0]], [300, [7.6, 0, 3.0]]]], ['sun', [[0, [-4.4, 0, 4.4]], [160, [-4.4, 0, 4.4]], [172, [-7.0, 0, 3.6]], [300, [-7.0, 0, 3.6]]]], ['heavy', [[0, [-7.4, 0, 1.2]], [300, [-7.4, 0, 1.2]]]]]) { const r = runner(t, path.map(([a, q]) => [a, L(q)]), { yaw: 0 }), busy = Math.max(0, Math.sin(t * 0.3 + w.length * 2)); guest(c, w, [r[0], Math.abs(r[2].legR) < 0.02 ? face(r[0], pos) : r[1], r[2]], 0.9, Math.abs(r[2].legR) < 0.02 && cut ? { raiseR: 1.4 * busy, lean: 0.12 * busy } : {}); }
    },
  }));
  function split(t) { return t < 171 ? -1 : 1; }

  // ---- 10
  const NINE = [[[1.5, 0, 3.4], 0], [[-0.6, 0, 3.1], 0.2], [[2.3, 0, 5.0], -0.4]];
  scenes.push(scene({
    id: 'powers', name: 'What some of you can do', kind: 'Your powers and his rule', length: 200, cam: { target: [0.6, 1.8, 0.8], yaw: -1.08, pitch: 0.26, dist: 12.5 }, slow: t => held(redOf(t, [[4, 0], [12, 1], [112, 1], [118, 0]])),
    options: [{ key: 'who', label: 'Power', values: [['redshift', 'Redshift'], ['heavy', 'Heavyweight'], ['walker', 'Worldwalking'], ['sun', 'Sunborn'], ['rust', 'Entropy']] }],
    about: 'Redshift’s light has always been late, so in the red it’s theirs: every image they leave goes for him when it clears. Heavyweight stands on the line and holds the train. Worldwalking opens a seam where a blow is going to land, and another over his head. Round Sunborn there’s daylight, and in daylight it isn’t red. Entropy rusts the arm, and it can’t go up at all.',
    beatsFor: o => ({ redshift: [[0, 'Red. Redshift runs.'], [60, 'Everywhere they’ve been, they still are.'], [116, 'Clear, and all of them know where he is.']], heavy: [[0, 'Red. The far line is singing.'], [40, 'Heavyweight walks out onto it.'], [116, 'Clear.'], [124, 'It stops. It pushes, and it stops.']], walker: [[0, 'Red. A blow is hanging over somebody.'], [50, 'A seam under it.'], [80, 'And another over him.'], [116, 'Clear.']], sun: [[0, 'Red.'], [30, 'But not there.'], [60, 'What is thrown from in there arrives when it’s thrown.']], rust: [[0, 'Red is coming.'], [20, 'Entropy has a hand on the arm’s light.'], [60, 'It stops half way. Half way means nothing.'], [110, 'He has to bend it straight again. Go.']] })[o.who],
    build: ['Every 2.0 power has a strong answer in every part. Also: Aurora takes hold of the rails and turns the train, or throws the lever from anywhere. Shade’s steps are never seen, so none come home. Duplication sends one of them to be somebody’s steps for them. Overgrowth holds the points over, or his foot down. Mirage shows him a train on the wrong line.', 'With no power at all: count, stand still, pull the lever, crouch, jump.', 'Any power used in the moment before a blow lands gets its user out of it, as in every great fight.'],
    draw(c, t) {
      const who = this.opt.who, rust = who === 'rust' ? smooth(18, 44, t) : 0, pos = [5.6, FLOOR, who === 'heavy' ? -0.4 : 0.6], struck = who === 'redshift' ? 126 : who === 'walker' ? 122 : who === 'sun' ? 999 : 999, dn = t > struck ? 1 : 0;
      const list = rust ? [[0, {}], [6, { sem: -1.6 }], [18, { sem: -0.75 }], [30, { sem: -0.5 }], [40, { sem: -0.56 }], [100, { sem: -0.5 }], [112, { hl: [0.6, 2.6, 0.5], ham: [0.2, 1, -0.4], look: [0.7, 0], chest: [0.2, 2.55, 0.1] }], [190, {}]] : [[0, {}], [3, { sem: -1.6 }], [11, { sem: 0 }, 'out'], [108, {}], [112, { sem: 0.12 }], [117, { sem: -1.05 }, 'in'], [121, { sem: -0.95 }], ...(dn || struck < 200 ? [[struck + 1, {}], [struck + 9, { hip: [-0.2, 0.85, 0], chest: [-0.45, 1.8, 0], head: [-0.3, 2.3, 0], look: [0, -0.3], fr: [0.7, 0, 0.35], fl: [0.55, 0, -0.35], hl: [-0.5, 0.5, -0.9], ham: [-1, 0.1, -0.2], bare: 1 }, 'out'], [185, {}]] : [[185, {}]])];
      const h = signalman(c, pos, FACE, breath(act(t, list), t), t, 0.95, t > struck && t < struck + 24 ? 1 - (t - struck) / 24 : who === 'sun' && t > 62 ? 0.4 * Math.max(0, Math.sin(t * 0.5)) : 0); shine(c, h, h.col, 0.6 * Math.max(h.red, h.teal) * (dn ? 0 : 1), 12, 0.7, FACE);
      if (who === 'redshift') {
        const path = [[0, [-6, 0, 4.4]], [14, [-6, 0, 4.4]], [36, [-1.6, 0, 5.6]], [54, [2.4, 0, 3.2]], [74, [1.0, 0, -2.6]], [92, [-3.4, 0, -1.6]], [106, [-4.6, 0, 1.6]]].map(([a, q]) => [a, L(q)]), way = road(path, 14, 106), r = runner(t, path, { yaw: 0 }), n = Math.floor(way.long / 1.8);
        for (let i = 0; i < n; i++) { const s = i * 1.8 + 0.4, b = way.when(s), o = way.at(s), k = ease.in(clamp((t - 118 - i * 0.35) / 8, 0, 1)); if (t < b + 2 || k >= 1) { if (k >= 1) lands(c, add(pos, [-0.4, 1.4 + 0.5 * hash(3, i), 0.5 * (hash(4, i) - 0.5)]), 126 + i * 0.35, t, 0.7); continue; } const q = lerp(o, add(pos, [-0.5, 0, 0]), k), y = t < 118 ? way.yaw(s) : face(o, pos); late(c, 'shift', q, y, { legR: 0.8, legL: -0.8, lean: t < 118 ? 0.25 : 0.5, raiseR: t < 118 ? -0.5 : 1.5 }, t < 118 ? mixc(TEAL, RED, 0.35 + 0.65 * i / n) : TEAL, 0.62); }
        guest(c, 'shift', [r[0], t > 108 ? face(r[0], pos) : r[1], r[2]], 0.95, t > 110 ? { raiseR: 1.5, lean: 0.1 } : {});
      } else if (who === 'heavy') {
        const hold = L([0.6, 0, FAR]), r = runner(t, [[0, L([-2.4, 0, 3.6])], [30, L([-2.4, 0, 3.6])], [66, hold]], { yaw: Math.PI }), push = smooth(121, 126, t) * (1 - smooth(182, 196, t)); sings(c, FAR, smooth(12, 70, t) * (1 - smooth(186, 198, t)), -24, 16, t < 114 ? mixc(RED, TEAL, 0.15) : TEAL); const x = t < 118 ? mix(-30, -9.4, ease.out(clamp((t - 10) / 22, 0, 1))) : Math.min(-0.25 + 0.05 * Math.sin(t * 2.1), -9.2 + (t - 118) * 2.4); ghost(c, x, FAR, smooth(12, 28, t) * (1 - smooth(184, 198, t)), t < 118 ? 1 : 0.9 * push);
        guest(c, 'heavy', [r[0], t > 66 ? Math.PI : r[1], r[2]], 0.95, t > 70 ? { raiseR: 1.45, raiseL: 1.45, lean: 0.2 + 0.25 * push, legR: 0.55, legL: -0.6 } : {}); if (c.glow() && push > 0) { c.glowAt([x + 0.3, 1.5, FAR], 2.4, HOT, 0.6 * push); for (let i = 0; i < 14; i++) { const a = (t * 0.9 + i * 5) % 16; c.glowAt([0.7 + a * 0.12, 0.3 + 0.06 * a, FAR + (i % 2 ? 0.75 : -0.75) + (hash(5, i) - 0.5) * 0.1 * a], 0.16, WARM, 0.9 * push * (1 - a / 16)); } }
        guest(c, 'aur', runner(t, [[0, L([5, 0, -4.4])], [128, L([3.4, 0, -3.6])], [146, L([4.4, 0, 0.9]), 'in']], { yaw: 0 }), 0.9, t > 148 ? { raiseR: 1.3 + Math.sin(t * 0.6), lean: 0.2 } : {});
      } else if (who === 'walker') {
        const q = L([-1.4, 0, 3.4]), k = smooth(50, 60, t) * (1 - smooth(150, 164, t)), k2 = smooth(80, 90, t) * (1 - smooth(150, 164, t)), SILVER = rgb(0xd6dbe6), VIO = rgb(0xb072ff), seam = (at, r, o) => { if (o <= 0) return; if (c.soft()) c.disc(at, UP, r * o, [0.05, 0.02, 0.1], 0.95, 0.9); if (c.glow()) { c.ringUp(at, r * o, 0.1, SILVER, 0.95 * o); c.ringUp(at, r * o * 1.12, 0.22, VIO, 0.5 * o); } }, A1 = add(q, [0, 1.95, 0]), B1 = add(pos, [-0.15, 4.4, 0]), drop = clamp((t - 116) / 6, 0, 1);
        seam(A1, 1.0, k); seam(B1, 1.0, k2); const s = drop < 0.4 ? lerp(add(q, [0, 3.0, 0]), A1, drop / 0.4) : lerp(B1, add(pos, [0, 3.3, 0]), (drop - 0.4) / 0.6); if (t < 124) { const put = c.solid() ? (o, hh, M, col) => c.boxM(o, hh, M, mixc(col, RED, 0.35), A) : (o, hh, M, col) => seen(c, RED, 0.7, 0.5).boxM(o, hh, M, col); put(s, [0.26, 0.26, 0.6], K.rotY(0.4), STEEL); } mark(c, q, 1.5, t < 116 ? smooth(0, 116, t) : 0); lands(c, add(pos, [0, 3.2, 0]), 122, t, 1.4);
        guest(c, 'aur', [q, 0.1, {}], 0.95, { headPitch: -0.7 + 0.5 * smooth(122, 132, t), raiseR: 0.4 }); const w = L([-3.8, 0, 1.6]); guest(c, 'walker', [w, 0.1, {}], 0.95, { raiseR: 1.4 * smooth(44, 52, t) + 0.6 * smooth(76, 84, t) * (1 - smooth(130, 140, t)), lean: 0.12 });
      } else if (who === 'sun') {
        const s = L([-1.6, 0, 1.4]), k = smooth(26, 44, t); if (c.glow()) { for (let i = 0; i < 5; i++) c.disc([s[0], 0.25 + 0.01 * i, s[2]], UP, 4.3 * k * (1 - i * 0.14), rgb(0xffc65a), 0.2, 0.02); c.ringUp([s[0], 0.28, s[2]], 4.3 * k, 0.16, rgb(0xffe2a0), 0.95 * k); c.glowAt(add(s, [0, 1.2, 0]), 3.0, rgb(0xffb23c), 0.55 * k); c.shell([s[0], 0.2, s[2]], 4.3 * k, 3.6 * k, 4.3 * k, Math.PI / 2, rgb(0xffcf70), 0.22 * k, 0.12, null, 0); }
        guest(c, 'sun', [s, 0, {}], 1.1, { raiseR: 2.4 * k, raiseL: 2.4 * k, headPitch: -0.3 * k }); const at = add(pos, [0, 2.2, 0]); for (let i = 0; i < 7; i++) { const a = 58 + i * 8, f = clamp((t - a) / 9, 0, 1), o = lerp(add(L([-1.0, 0, 3.2]), [0.5, 1.4, 0]), at, f); if (t > a && f < 1) arrow(c, o, at); lands(c, add(at, [-0.3, 0.3 * Math.sin(i), 0]), a + 9, t, 0.55); }
        guest(c, 'walker', [L([-1.0, 0, 3.2]), face([-1, 0, 3.2], pos), {}], 1.0, t > 54 && t < 118 ? { raiseR: 1.5, raiseL: 1.4 + 0.2 * Math.sin(t * 0.8) } : {}); const out = L([-6.4, 0, -2.4]); guest(c, 'shift', [out, 0, {}], 0.8, { raiseR: 1.45, raiseL: 1.45 }); for (let i = 0; i < 3; i++) if (t > 30 + i * 20 && t < 122) arrow(c, lerp(add(out, [0.6, 1.4, 0.1 * i]), at, t < 116 ? 0.22 + 0.07 * i : mix(0.22 + 0.07 * i, 1, (t - 116) / 6)), at);
      } else {
        const e = L([1.6, 0, 3.6]), VERD = rgb(0x5fae94), RUST = rgb(0xb5602c); guest(c, 'heavy', [e, face(e, pos), {}], 0.95, { raiseR: 1.6 * smooth(12, 20, t) * (1 - smooth(120, 130, t)), lean: 0.1 }); const a = h.arm[0], b = h.tip; for (let i = 0; i < 26 && rust > 0; i++) { const f = hash(6, i), o = lerp(a, b, f), g = clamp(rust * 1.6 - f * 0.6, 0, 1), s = 0.05 + 0.11 * hash(7, i) * g; if (c.solid() && g > 0) c.box(add(o, [-0.05, 0.2 * (hash(8, i) - 0.5), 0]), 0.05, s, s, 0, 0, i, i % 3 ? RUST : VERD, A); const age = (t * 0.6 + i * 4) % 26; if (c.solid() && t < 120) c.box(add(o, [0, -0.2 - 0.09 * age, 0]), 0.03, 0.03, 0.03, i, age, 0, RUST, A); } if (c.glow()) c.glowAt(lerp(a, b, 0.4), 1.5, RUST, 0.35 * rust);
        for (const [w, s, d] of [['shift', [-4, 0, 1.8], [-1.6, 0, 0.6]], ['aur', [-3, 0, -2.4], [-0.9, 0, -1.7]]]) { const r = runner(t, [[0, L(s)], [104, L(s)], [122, L(add(pos, d)), 'in']], { yaw: 0 }); guest(c, w, [r[0], t > 122 ? face(r[0], pos) : r[1], r[2]], 0.9, t > 124 ? { raiseR: 1.2 + Math.sin(t * 0.6 + d[2]), lean: 0.25 } : {}); }
      }
    },
  }));

  // ---- 11
  scenes.push(scene({
    id: 'last', name: 'It’s going out', kind: 'The last part', length: 330, cam: { target: [2.4, 2.2, 0], yaw: -Math.PI / 2 + 0.28, pitch: 0.24, dist: 16 }, stage: c => { tunnel(c, -20, 16, [-6, 6]); stopped(c, [16, 0, 0]); }, slow: t => held(gutter(t)[0]),
    about: 'The lamp is cracked, and he can’t keep his arm up. Every time it dips, the thing behind him gets a little further. A carriage comes down. The bricks come nearer. He isn’t fighting you any more, he’s trying to hold it, with you hitting him. So here is the thing to notice, and nobody tells you: it isn’t him you’re racing.',
    beats: [[0, 'The arm shakes. It’s up, but only just.'], [58, 'It dips. The train moves.'], [96, 'Up again.'], [150, 'Longer, this time.'], [208, 'He has both hands on it.'], [262, 'He goes down on one knee, and it’s still up.'], [300, '“How fast are you?”']],
    build: ['The last third of his health, or eight dips, whichever comes first. Each dip takes two blocks off the near end of the hall.', 'If the train gets there first nobody dies of it. The light catches all of you, and you’re back at the start of this part, as it was.', 'His last line is to whoever has Redshift. He says it to them because he’s been watching them all through the fight.', 'He is not killed. At nothing left he’s on one knee with the arm up, and he stays there.'],
    draw(c, t) {
      const [red, on] = gutter(t); wreck(c, on * 0.55, t, 0.8); riders(c, 0.9, () => on > 9);
      const pos = [1.2, FLOOR, 4.6], sh = 0.05 * Math.sin(t * 1.3) + 0.04 * Math.sin(t * 2.3), lift = keys(t, GUT), p = breath(act(t, [[0, { chest: [-0.05, 2.6, 0], look: [0, -0.05], crack: 0.7 }], [200, {}], [216, { hl: [0.35, 2.75, 0.55], ham: [0.1, 1, 0.3], grip: 1.2, look: [0.5, -0.2], chest: [0, 2.5, 0.05] }], [250, {}], [268, { hip: [-0.1, 0.92, 0], chest: [0.1, 1.95, 0], head: [0.38, 2.42, 0.05], fr: [0.7, 0, 0.3], fl: [-0.75, 0.05, -0.2], hl: [0.35, 2.1, 0.55], look: [0.25, 0.05] }], [296, {}], [308, { look: [0, 0.1], open: 1 }], [330, {}]]), t);
      p.sem = mix(-0.95, 0, lift) + sh * (1.1 - 0.5 * lift); const yaw = Math.PI - 0.35, h = signalman(c, pos, yaw, p, t, 0.95, t < 250 ? 0.35 * Math.max(0, Math.sin(t * 0.45)) : 0); shine(c, h, h.col, 0.55 * Math.max(h.red, h.teal), 9, 0.7, yaw);
      if (c.glow()) { for (let i = 0; i < 5; i++) { const q = add(h.lamp, h.dir([0.12, 0.14 * Math.sin(i * 2.1), 0.14 * Math.cos(i * 2.1)])); c.line(add(h.lamp, h.dir([0.12, 0, 0])), q, 0.03, WARM, 0.9, 0.9); } c.glowAt([13, 3, 0], 6.5, mixc(TEAL, RED, red), 0.25 + 0.3 * (1 - red)); }
      for (let i = 0; i < 24; i++) { const a = [58, 150][i % 2] + 2 + hash(3, i) * 22; dust(c, [8 + 5 * hash(4, i), 0.1, 6 * (hash(5, i) - 0.5)], i < 6 ? a : 999, t, 1.2, 0.35); if (c.solid() && t > a && t < a + 26) { const q = t - a; c.box([-2 + 11 * hash(6, i), Math.max(0.2, 6.6 - 0.05 * q * q), 5 * (hash(7, i) - 0.3)], 0.2, 0.13, 0.15, q * 0.2, q * 0.1, i, mul(BRICK, 1.2), A); } }
      [['heavy', [-1.4, 0, 5.6]], ['walker', [-1.2, 0, 3.4]], ['aur', [0.6, 0, 6.6]], ['shift', [-2.8, 0, 4.4]]].forEach(([w, q], i) => { const stop = t > 250, y = face(q, pos), s = Math.sin(t * 0.55 + i * 1.7); guest(c, w, [L(q), y, {}], 0.9, stop ? { headPitch: w === 'shift' && t > 300 ? -0.1 : 0.1 } : { raiseR: 1.1 + 0.9 * s, lean: 0.2 + 0.1 * s, legR: 0.3, legL: -0.3 }); });
    },
  }));
  const GUT = [[0, 1], [54, 1], [62, 0, 'in'], [80, 0.05], [94, 1, 'out'], [144, 1], [152, 0, 'in'], [184, 0.08], [200, 1, 'out'], [330, 1]];
  function gutter(t) { const l = keys(t, GUT); let on = 0; for (let q = 0; q < t; q += 2) on += (1 - keys(q, GUT)) * 0.026; return [smooth(0.35, 0.85, l), Math.min(1, on)]; }

  // ---- 12
  const DOOR = [-3.6, 0, 3.2], OUTSIDE = [-13.4, 0, 3.8];
  scenes.push(scene({
    id: 'off', name: 'Get them off', kind: 'What it was all for', length: 340, cam: { target: [-3.7, 2.0, 0.6], yaw: -Math.PI / 2 + 0.2, pitch: 0.27, dist: 17.6 }, stage: c => { tunnel(c, -24, 16, [-6, 6]); stopped(c, [16, 0, 0]); }, slow: () => held(0.92),
    about: 'He can hold it for twenty seconds. The rest of you get under his arm and hold it up with him: every pair of hands is five seconds more. And whoever has Redshift is the only one here who isn’t late, so they run. In at the door, somebody over the shoulder, out down the line, and back. Seven people, and Nell is in the carriage that’s moved the most.',
    beats: [[0, 'Somebody takes the weight of the arm.'], [36, 'The other two.'], [50, 'Go.'], [110, 'One. Two.'], [190, 'It’s slipping.'], [236, 'Six.'], [262, 'She’s still at the window.'], [312, 'Seven.']],
    build: ['Redshift plays it, and so does everybody else: the holders keep their own stamina up under the weight, and Endborn come for them.', 'A trip is about 3 seconds at a good run. Bending round the carriage ends saves one.', 'If it slips, nobody is lost: the arm goes back up, with whoever you had already got out still out.', 'This is why the lamp’s relic is Redshift’s, and it’s why this one needs Redshift there. The door of the tunnel says so.'],
    draw(c, t) {
      const on = 0.12 + 0.0013 * t, trips = [[50, 0], [80, 1], [110, 2], [140, 3], [170, 4], [200, 5], [262, 'nell']], gone = n => trips.some(([a, w]) => w === n && t > a + 14), out = trips.filter(([a]) => t > a + 29).length; wreck(c, on * 0.5, t, 0.85); riders(c, 0.95, gone);
      const pos = [6.2, FLOOR, 5.0], yaw = Math.PI, slip = 0.05 * Math.sin(t * 1.7) + 0.12 * smooth(188, 200, t) * (1 - smooth(214, 226, t)), h = signalman(c, pos, yaw, breath({ ...REST, crack: 0.9, hip: [-0.1, 0.92, 0], chest: [0.1, 1.95, 0], head: [0.38, 2.42, 0.05], fr: [0.7, 0, 0.3], fl: [-0.75, 0.05, -0.2], hl: [0.35, 2.1, 0.55], ham: [0.1, 1, 0.3], grip: 1.2, look: [0.15, -0.1], sem: -0.06 - slip }, t), t, 0.95);
      shine(c, h, RED, 0.5, 14, 0.8, Math.PI); if (c.glow()) c.glowAt(h.lamp, 1.6 + 0.3 * Math.sin(t * 0.9), RED, 0.6);
      [['heavy', 1.05, 0], ['aur', 1.75, 26], ['walker', 2.35, 34]].forEach(([w, d, a], i) => { const u = norm(sub(h.tip, h.arm[0])), q = L(add(pos, add(mul(u, d + 0.35), [0.35 * (i % 2 ? 1 : -1), 0, 0]))), r = runner(t, [[0, add(q, [-3 - i, 0, 1.4])], [a, add(q, [-3 - i, 0, 1.4])], [a + 18, q]], { yaw: i % 2 ? Math.PI : 0 }); r[0][1] = FLOOR; const up = smooth(a + 14, a + 20, t); guest(c, w, r, 0.95, up ? { raiseR: 2.75 * up, raiseL: 2.75 * up, lean: 0.05 + 0.05 * Math.sin(t * 0.7 + i), legR: 0.2, legL: -0.2 } : {}); });
      // Redshift: in, out and back, and the smear of it behind them
      const path = [[0, L([-1, 0, 6.2])], [46, L([-1, 0, 6.2])]]; for (const [a, w] of trips) { const door = w === 'nell' ? add(spot(2, [0.1, 0, 1.4]), [on * 1.0, 0, 0]) : [DOOR[0] + (typeof w === 'number' ? (w % 3) * 2.6 - 1.2 : 0), 0, DOOR[2] - 0.6]; path.push([a + 6, L([door[0] - 1.5, 0, 4.6])], [a + 12, [door[0], w === 'nell' ? 1.4 : FLOOR, 2.0]], [a + 15, [door[0], w === 'nell' ? 1.4 : FLOOR, 2.0]], [a + 29, L([OUTSIDE[0] + 0.55 * trips.findIndex(q => q[1] === w), 0, 5.6]), 'soft']); }
      const r = runner(t, path, { yaw: Math.PI }), busy = trips.find(([a]) => t >= a + 14 && t < a + 29); if (!c.solid() && t > 48 && t < 294) for (let i = 1; i < 16; i++) { const a = keys(t - i * 0.7, path), b = keys(t - (i + 1) * 0.7, path), al = (c.soft() ? 0.5 : 0.22) * (1 - i / 16); if (K.dist(a, b) > 0.05) c.quad(add(a, [0, 0.1, 0]), add(b, [0, 0.1, 0]), add(b, [0, 1.75, 0]), add(a, [0, 1.75, 0]), mixc(TEAL, RED, Math.min(1, i / 9)), al, al * 0.92, al * 0.92, al); }
      guest(c, 'shift', r, 1, busy ? { raiseR: 1.5, raiseL: 1.5, lean: 0.35 } : { lean: Math.max(r[2].lean, 0.05) }); if (busy) { const w = busy[1] === 'nell' ? 'nell' : ABOARD[busy[1]][2]; under(c, 1, () => K.figure(K.own(c), w, add(r[0], [Math.cos(r[1]) * 0.25, 0.95, Math.sin(r[1]) * 0.25]), r[1] + Math.PI / 2, { tumble: 0, roll: 0, legR: 1.3, legL: 1.2, raiseR: 0.6, lean: -0.5 })); }
      trips.forEach(([a, w], i) => { if (t > a + 29) guest(c, w === 'nell' ? 'nell' : ABOARD[w][2], [L([OUTSIDE[0] + 0.62 * i, 0, 5.2 + 0.5 * (i % 2)]), -0.5, {}], 0.95, w === 'nell' ? { raiseR: 2.45 } : { headPitch: 0.1, lean: 0.12 * (1 - smooth(a + 30, a + 50, t)) }); });
      if (c.glow()) for (let i = 0; i < out; i++) c.glowAt(add(h.lamp, [-0.3, 0.75, -0.5 + i * 0.17]), 0.13, WARM, 0.9);
    },
  }));

  // ---- 13
  const MOUTH = 0, outside = c => {
    if (c.solid()) under(c, 0.62, () => {
      for (let x = -14; x < 22; x++) for (let z = -12; z < 12; z++) { const p = 0.8 + 0.3 * hash(x * 13 + 5, z * 7 + 2), bed = Math.abs(z + 0.5) < 2.4; c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], mul(bed ? [0.42, 0.39, 0.36] : [0.3, 0.42, 0.2], p), 1); }
      for (let x = -14; x < 22; x++) c.box([x + 0.5, 0.05, 0], 0.17, 0.06, 1.25, 0, 0, 0, mul(WOOD, 0.8 + 0.4 * hash(x, 3)), 1); for (const s of [-0.75, 0.75]) c.box([4, 0.17, s], 18, 0.08, 0.06, 0, 0, 0, [0.5, 0.32, 0.2], 1);
      // the cutting, and the mouth of the tunnel in the end of it
      for (const s of [-1, 1]) for (let i = 0; i < 9; i++) for (let j = 0; j < 4; j++) c.box([-12 + i * 4, 0.6 + j * 1.2, s * (6.4 + j * 1.5)], 2.0, 0.62, 1.5, 0, 0, 0, mul(j < 3 ? [0.38, 0.31, 0.24] : [0.27, 0.4, 0.19], 0.8 + 0.35 * hash(i * 9 + j, s)), 1);
      for (let i = 0; i <= 12; i++) { const a = i * Math.PI / 12; c.box([-0.2, 1.8 + Math.sin(a) * 2.7, -Math.cos(a) * 2.9], 0.5, 0.38, 0.44, 0, a, 0, mul(STONE, 0.9 + 0.3 * hash(5, i)), 1); } for (const s of [-1, 1]) c.box([-0.2, 0.9, s * 2.9], 0.5, 0.95, 0.42, 0, 0, 0, STONE, 1);
      for (let y = 0; y < 9; y++) for (let z = -8; z < 8; z++) { const Y = y + 0.5, Z = z + 0.5; if (Math.abs(Z) < 3 && Y < 1.8 + Math.sqrt(Math.max(0, 9 - Z * Z)) * 0.95) continue; c.box([-0.9, Y, Z], 0.5, 0.48, 0.48, 0, 0, 0, mul(BRICK, 0.75 + 0.4 * hash(y * 17, z)), 1); } c.box([-0.7, 9.1, 0], 0.7, 0.16, 8, 0, 0, 0, STONE, 1); c.box([-6, 3, 0], 0.1, 3.2, 3.2, 0, 0, 0, [0.02, 0.015, 0.02], 1);
    });
    if (c.glow()) for (let i = 0; i < 26; i++) { const e = Math.sin((i + 0.5) / 26 * Math.PI); c.quad([30, -2, -40 + i * 3.1], [30, -2, -37 + i * 3.1], [30, 16, -37 + i * 3.1], [30, 16, -40 + i * 3.1], rgb(0xe08a52), 0.5 * e, 0.5 * e, 0, 0); }
  };
  scenes.push(scene({
    id: 'wave', name: 'Nine-fifteen', kind: 'How it ends', length: 440, cam: { target: [4, 1.6, 0], yaw: Math.PI - 0.3, pitch: 0.1, dist: 10 }, stage: outside, slow: () => ({ at: [[-4, 0, 0, 4.4]], by: 0 }),
    // (Cut like the film it is: his back and the dark, his face, the dust, her hand, the two of them, the arm in the bricks.)
    view: t => t < 96 ? { eye: lerp([9.4, 2.1, 1.7], [8.4, 2.0, 1.4], t / 96), target: [0, 2.0, 0] } : t < 150 ? { eye: lerp([3.6, 1.9, 1.5], [3.9, 1.85, 1.3], (t - 96) / 54), target: [6.2, 1.62, 0.1], fov: 0.72 } : t < 250 ? { eye: lerp([8.2, 1.7, -1.6], [7.8, 1.7, -1.3], (t - 150) / 100), target: lerp([0.4, 1.8, 0], [1.4, 1.4, 0], smooth(170, 250, t)) } : t < 318 ? { eye: lerp([4.8, 1.55, 0.9], [4.6, 1.5, 0.75], (t - 250) / 68), target: [2.6, 1.35, 0.05], fov: 0.66 } : t < 392 ? { eye: lerp([5.0, 1.6, 4.6], [5.0, 1.7, 5.2], (t - 318) / 74), target: [4.5, 1.0, 0] } : { eye: lerp([2.7, 2.75, -0.5], [2.2, 2.65, -0.4], (t - 392) / 48), target: [-1.0, 1.55, 0.05], fov: 0.8 },
    about: 'Hugh wouldn’t come in. He’s stood at the mouth of the tunnel with his cap in his hands since you left. Then he hears it: the sound he has been listening for all his life, finally. He thinks he knows what that means. Out of the dust come some people he has only ever seen through a window. The last of them is seven, and she’s in the middle of a wave. She finishes it.',
    beats: [[0, 'Hugh, and the dark.'], [70, 'It arrives.'], [98, 'He takes his cap off.'], [152, 'Dust. Then somebody’s feet.'], [212, 'All of them.'], [252, 'She has had her hand up since he was thirty-one. She finishes the wave.'], [326, '“You’re late,” says Nell. “I know, love,” says Hugh.'], [394, 'In the bricks, a signal’s arm. It drops to clear.']],
    build: ['A film, 22 seconds, everybody who was there is in it. It has two lines, and both of them are above.', 'The wave is the whole of it, so it’s held, close, with no music under it until her hand comes down.', 'Then Hugh gives the lamp to whoever has Redshift: “It was only ever any good for holding on. You have it.” That is the relic.', 'Afterwards he and Nell live in the town. Six more people do, too, and they all want to know what year it is.'],
    draw(c, t) {
      const boom = 70, shake = t > boom && t < boom + 30 ? 0.06 * (1 - (t - boom) / 30) * Math.sin(t * 2.6) : 0, hugh = [6.4, 0, 0], knee = smooth(318, 334, t), off = smooth(98, 112, t), turn = smooth(74, 84, t);
      if (c.soft()) { for (let i = 0; i < 46; i++) { const a = t - boom - 4 - hash(11, i) * 40; if (a < 0) continue; const x = -5 + a * (0.16 + 0.1 * hash(12, i)), k = Math.min(1, a / 10) * (1 - smooth(150 + 60 * hash(13, i), 260 + 60 * hash(13, i), t)); if (x > 11) continue; c.disc([x, 0.6 + 3.2 * hash(14, i) + 0.004 * a, (hash(15, i) - 0.5) * 5.2], sub(c.camera(), [x, 1.5, 0]), 1.5 + 0.02 * a, [0.62, 0.52, 0.45], 0.3 * k, 0); } }
      if (c.glow()) { c.glowAt([-5.4, 2, 0], 3.6, RED, 0.5 * (1 - smooth(boom - 6, boom, t))); c.glowAt([-5.0, 2, 0], 6 , HOT, 0.9 * smooth(boom - 2, boom, t) * (1 - smooth(boom, boom + 12, t))); }
      under(c, 0.95, () => {
        K.figure(c, 'hugh', add(hugh, [0, 0, 0]), Math.PI, { headPitch: 0.3 * smooth(boom, boom + 14, t) * (1 - smooth(168, 186, t)), lean: 0.12 + 0.12 * smooth(boom, boom + 6, t) * (1 - smooth(176, 190, t)) + 0.3 * knee, raiseR: 0.75 + 0.35 * off + 0.6 * knee, raiseL: 0.75 + 0.6 * knee + 1.7 * smooth(286, 300, t) * (1 - knee), legR: 0.9 * knee, legL: -0.9 * knee, });
        const cap = lerp(add(hugh, [-0.03, 1.94 - 0.28, 0]), lerp(add(hugh, [-0.5, 1.02, 0]), add(hugh, [-0.35, 0.03, 0.85]), ease.in(clamp((t - 316) / 8, 0, 1))), off); c.box(add(cap, [0, 0.12, 0]), 0.27, 0.06, 0.27, 0, 0, 0, rgb(0x2e2f33), 1); c.box(add(cap, [-0.3, 0.08, 0]), 0.09, 0.02, 0.2, 0, 0, 0, rgb(0x1c1d20), 1);
        const out = (w, t0, z, x1, pose) => { const r = runner(t, [[t0, [-4.5, 0, z * 0.6]], [t0 + 70, [x1, 0, z]]], { yaw: 0 }); if (t > t0) K.figure(c, w, r[0], r[1], { ...r[2], legR: r[2].legR * 0.6, legL: r[2].legL * 0.6, raiseR: 0, raiseL: 0, ...pose }); return r; };
        out('p1', 156, 1.6, 2.6, { raiseR: 0.4 }); out('p2', 168, -1.7, 2.9, {}); out('p1', 180, 2.2, 1.2, { lean: 0.15 }); out('p2', 190, -2.2, 1.0, {}); out('heavy', 184, -1.0, 0.6, {}); out('aur', 196, 1.1, 0.4, {});
        const s = out('shift', 200, 0.45, 2.2, {}), nx = keys(t, [[200, [-4.5, 0, -0.1]], [262, [2.6, 0, 0.0]], [318, [2.6, 0, 0.0]], [346, [5.65, 0, 0.0], 'in']]), run = t > 318 && t < 346 ? Math.sin(t * 1.0) : t < 262 ? 0.5 * Math.sin(t * 0.8) : 0, w = 2.45 + (t < 266 ? 0 : t < 306 ? 0.42 * Math.sin((t - 266) * 0.38) : 0), hug = smooth(340, 350, t); if (t > 200) K.figure(small(c, nx, 0.72), 'nell', nx, 0, { legR: run, legL: -run, raiseR: t < 306 ? w : mix(w, 1.3, smooth(306, 316, t)) + 0.4 * hug, spreadR: -0.5 * (1 - hug), raiseL: 1.6 * hug, lean: 0.2 * hug + (t > 318 ? 0.15 : 0) });
        // what is left of him, in the bricks
        for (let i = 0; i < 50; i++) if (t > boom + 20) c.box([-1.6 - 2.4 * hash(21, i), 0.25 + 2.6 * hash(22, i) * hash(23, i), 5.2 * (hash(24, i) - 0.5)], 0.45, 0.28, 0.35, i, i * 2, 0, mul(i % 3 ? BRICK : STONE, 0.42 + 0.25 * hash(25, i)), 1);
        if (t > 380) { const a = mix(0, -0.95, ease.hit(clamp((t - 412) / 7, 0, 1))) + 0.08 * Math.max(0, 1 - Math.abs(t - 422) / 5), o = [-0.95, 1.75, 0.95], d = [0, Math.sin(a), -Math.cos(a)], M = [0, 0, 1, d[1], -d[2], 0, d[2], d[1], 0], at = (x, y = 0) => add(o, add(mul(d, x), mul([0, -d[2], d[1]], y))); c.boxM(at(1.0), [1.05, 0.19, 0.035], M, ENAMEL, 1); c.boxM(at(1.6), [0.12, 0.195, 0.045], M, CREAM, 1); c.boxM(o, [0.17, 0.17, 0.1], M, BRASS, 1); }
      }); shade(c, hugh, 0.55, 0.4);
      if (t > 380 && c.glow()) { const k = smooth(414, 420, t); c.glowAt([-0.85, 1.75, 1.4], 0.9, mixc(RED, TEAL, k), 0.7); }
    },
  }));
  // ---- 14
  /** The relic itself: brass, a wire cage and red glass, swinging from a hook on the belt. big: how big it is drawn. */
  const lampOf = (c, at, yaw, swing, on, big = 1) => {
    const M = K.mm(K.rotY(-yaw), K.rotZ(swing)), put = (o, h, col) => c.boxM(add(at, K.mv(M, mul(o, big))), mul(h, big), M, col, A);
    if (c.solid()) {
      put([0, -0.40, 0], [0.105, 0.035, 0.105], BRASS); put([0, -0.345, 0], [0.08, 0.02, 0.08], mul(BRASS, 0.75)); put([0, -0.225, 0], [0.062, 0.1, 0.062], mixc(rgb(0x8f1c10), RED, 0.35 + 0.65 * on)); put([0, -0.105, 0], [0.09, 0.025, 0.09], BRASS); put([0, -0.06, 0], [0.055, 0.025, 0.055], mul(BRASS, 0.8)); put([0, -0.02, 0], [0.012, 0.03, 0.05], IRON);
      for (const x of [-1, 1]) for (const z of [-1, 1]) put([x * 0.078, -0.225, z * 0.078], [0.009, 0.105, 0.009], IRON); for (const y of [-0.26, -0.19]) { for (const z of [-1, 1]) put([0, y, z * 0.082], [0.082, 0.007, 0.006], IRON); for (const x of [-1, 1]) put([x * 0.082, y, 0], [0.006, 0.007, 0.082], IRON); }
    }
    const l = add(at, K.mv(M, [0, -0.225 * big, 0])); if (c.glow()) { c.glowAt(l, (0.34 + 0.5 * on) * big, RED, 0.55 + 0.35 * on); c.glowAt(l, 0.12 * big, WARM, 0.7); } return l;
  };
  /** Where it hangs: the left hip, a little behind the arm. */
  const belt = (at, yaw) => add(at, K.mv(K.rotY(-yaw), [0.02, 0.76, -0.33]));
  const ROAD = (c, o) => { if (c.solid()) under(c, 0.72, () => { for (let x = -13; x < 13; x++) for (let z = -8; z < 8; z++) { const p = 0.8 + 0.3 * hash(x * 13 + 5, z * 7 + 2), way = Math.abs(z - 0.6 * Math.sin(x * 0.4)) < 1.8; c.litFace([x, 0, z], [x, 0, z + 1], [x + 1, 0, z + 1], [x + 1, 0, z], mul(way ? [0.5, 0.43, 0.34] : [0.3, 0.42, 0.2], p), 1); } for (let i = 0; i < 16; i++) { const x = -12 + 24 * hash(51, i), z = -7.5 + 2.6 * hash(52, i), h = 0.35 + 0.5 * hash(53, i); c.box([x, h, z], 0.5, h, 0.5, 0, 0, 0, mul(i % 3 ? [0.24, 0.36, 0.17] : STONE, 0.8 + 0.3 * hash(54, i)), 1); } }); };
  scenes.push(scene({
    id: 'lamp', name: 'The Red Signal Lamp', kind: 'The relic', length: 220, cam: { target: [0.4, 1.0, 0], yaw: -Math.PI / 2 + 0.3, pitch: 0.36, dist: 7.6 }, stage: ROAD, slow: (t, o) => { const k = smooth(48, 58, t) * (1 - smooth(158, 168, t)); return o.who === 'else' && k > 0 ? { at: [[-1.2, 1, 0, 7.5 * k]], by: 0.85 * k, rim: RED, rimBy: 0.8 * k } : held(0); },
    options: [{ key: 'who', label: 'Who wears it', values: [['shift', 'Redshift'], ['else', 'Anybody else']] }],
    view(t) { return this.opt.who === 'else' ? null : t > 78 && t < 134 ? { eye: lerp([1.5, 1.35, -3.0], [1.1, 1.25, -2.7], (t - 78) / 56), target: [0.1, 0.95, 0], fov: 0.7 } : null; },
    about: 'Brass, a wire cage and a red glass, on a hook at your left hip where everybody can see it, and it swings when you run. It is still lit. Redshift runs a quarter faster with it on, and can stand still for three seconds without losing any of their speed: the red holds it for them. Anybody else can tap it, and for five seconds foes and their shots near them crawl.',
    beatsFor: o => o.who === 'else' ? [[0, 'A bad moment.'], [44, 'You tap the lamp.'], [60, 'Red, 10 blocks round you. They crawl, and so does what they shot.'], [100, 'Your friends don’t.'], [164, 'And it lets go.']] : [[0, 'You at a run, a quarter faster than you were.'], [78, 'You stop.'], [100, 'Your speed doesn’t. It stands behind you, waiting.'], [134, 'And off again, as fast as you came.']],
    build: ['Worn with a right-click, like the other relics: in 3D, on the body, both hands free.', 'The red light is once every 90 seconds. Never on friends, and a boss only drops to half speed.', 'All the other numbers in the relics’ table stay as you’ve seen them.'],
    draw(c, t) {
      const other = this.opt.who === 'else';
      if (!other) {
        const go = q => q < 78 ? -13 + 13 * q / 78 : q < 134 ? 0 : (q - 134) * 0.28 * (q - 134 < 6 ? (q - 134) / 6 : 1), x = go(t), still = t >= 78 && t < 134, r = [[x, 0, 0], 0], s = Math.sin(t * 0.95), run = still ? 0 : 1; if (x > 14) return;
        for (let i = 1; i < 12 && !c.solid(); i++) { const back = still ? Math.min(i * 0.42, 6) * (1 - 0.35 * smooth(78, 100, t)) : i * 0.42, a = [x - back, 0, 0], b = [x - back - 0.42, 0, 0], al = (c.soft() ? 0.42 : 0.2) * (1 - i / 12); c.quad(add(a, [0, 0.08, 0]), add(b, [0, 0.08, 0]), add(b, [0, 1.75, 0]), add(a, [0, 1.75, 0]), mixc(TEAL, RED, Math.min(1, i / 7)), al, al * 0.9, al * 0.9, al); }
        for (let i = 1; i < 4; i++) late(c, 'shift', [x - i * 0.95 * (still ? 1 - 0.3 * smooth(78, 100, t) : 1), 0, 0], 0, { legR: 0.9 * (i % 2 ? 1 : -1), legL: 0.9 * (i % 2 ? -1 : 1), raiseR: i % 2 ? -0.7 : 0.7, raiseL: i % 2 ? 0.7 : -0.7, lean: 0.3 }, mixc(TEAL, RED, i / 3), 0.4 - 0.07 * i);
        guest(c, 'shift', [r[0], r[1], {}], 1.1, run ? { legR: 1.0 * s, legL: -1.0 * s, raiseR: -0.8 * s, raiseL: 0.8 * s, lean: 0.3 } : { legR: 0.12, legL: -0.12, raiseR: 0.05, raiseL: -0.25, spreadL: 0.12, headPitch: 0.05 * Math.sin(t * 0.1) });
        lampOf(c, belt(r[0], 0), 0, run ? -0.35 + 0.3 * Math.sin(t * 0.95 + 0.6) : 0.3 * Math.exp(-(t - 78) * 0.06) * Math.cos((t - 78) * 0.45), 0.35 + 0.3 * (still ? 1 : 0));
        return;
      }
      const you = [-1.2, 0, 0], on = smooth(48, 56, t) * (1 - smooth(158, 168, t)), tap = smooth(36, 44, t) * (1 - smooth(52, 60, t));
      guest(c, 'heavy', [you, 0.1, {}], 1.0, { raiseL: 0.15 - 0.55 * tap, spreadL: 0.3 * tap, headPitch: 0.35 * tap, raiseR: 1.2 * (1 - smooth(20, 40, t)) + 0.2, legR: 0.15, legL: -0.15 }); lampOf(c, belt(you, 0.1), 0.1, 0.2 * tap, 0.3 + 0.7 * on);
      let slowT = 0; for (let q = 0; q < t; q++) slowT += q > 52 && q < 162 ? 0.12 : 1;
      [[3.4, 1.4, 0], [4.0, -1.1, 2], [5.0, 0.5, 4]].forEach(([x, z, i]) => { const w = slowT * 0.05, at = [Math.max(x + 1.4 - w, 0.1 + i * 0.4), 0, z], s = Math.sin(slowT * 0.35 + i); guest(c, 'zombie', [at, Math.PI, {}], 0.95, { legR: 0.6 * s, legL: -0.6 * s, raiseR: 1.5, raiseL: 1.45, lean: 0.12 }); });
      const arch = [5.6, 0, -2.6]; guest(c, 'skeleton', [arch, Math.PI - 0.15, {}], 0.95, { raiseR: 1.5, raiseL: 1.4 });
      for (let i = 0; i < 4; i++) { const a = (slowT - 22 - i * 11) / 22; if (a > 0 && a < 1) arrow(c, lerp(add(arch, [-0.4, 1.4, 0]), add(you, [0, 1.3, 0.2 * i - 0.3]), a), add(you, [0, 1.3, 0])); }
      const f = runner(t, [[0, [-5, 0, -2.2]], [84, [-5, 0, -2.2]], [106, [1.7, 0, -2.2]], [150, [1.7, 0, -2.2]]], { yaw: 0 }); guest(c, 'shift', [f[0], t > 106 ? 0.7 : f[1], f[2]], 1.0, t > 110 && t < 158 ? { raiseR: 1.4 + 0.7 * Math.sin(t * 0.7), lean: 0.2 } : {});
      if (c.glow() && on > 0) { const R = 7.2 * on; c.ringUp([you[0], 0.06, you[2]], R, 0.14, RED, 0.8 * on); c.glowAt(add(you, [0, 0.7, -0.3]), 1.6, RED, 0.25 * on); }
    },
  }));
  /** Somebody smaller: a child. */
  function small(c, at, k) { return { solid: () => c.solid(), camera: () => c.camera(), boxM: (p, h, M, col) => c.boxM(add(at, mul(sub(p, at), k)), mul(h, k), M, col, A) }; }

  window.SKETCHES = { power: 'signalman', fit: 1.15, scenes };
}
