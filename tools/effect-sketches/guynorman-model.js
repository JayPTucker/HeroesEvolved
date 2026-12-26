// Guynorman, for the sketches: his body as Jay approved it (docs/volume-two-chapter-two.md, "How he looks"), painted a pixel a unit
// and hung on bones, with his arm, his legs and his hand put where a scene says and the joints between worked out from that. The
// kit's own passes draw everything round him; this adds one of its own, straight after the solid one. The rig (the bones, their
// lengths, the two-bone reach) is what his real model is to be built from.
//
// He is drawn in pixels: x to his left, y up, z the way he faces, sixteen to a block. G.him(c, pos, yaw, pose) puts him in the kit's
// blocks (x forward, z to the right).
'use strict';
const G = (() => {
  const { add, sub, mul, dot, cross, len, norm, lerp, clamp, mixc, rgb, mm, mv, rotX, rotY, rotZ, I3 } = K;

  // ---------------------------------------------------------------- his colours
  const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255];
  const C = {
    SKIN: hex(0xe0b592), PALE: hex(0xc4aaa0), RAW: hex(0x94535a), BRUISE: hex(0x61506e), SCAR: hex(0xe9dcd6), TEAL: hex(0x2c9aa0), KHAKI: hex(0xb9a176),
    STEEL: hex(0xc6ccd6), DARK: hex(0x707988), YELLOW: hex(0xf0bb35), LEATHER: hex(0x5a3a22), WOOD: hex(0x4a3020), VIOLET: hex(0xb58cff), WHITE: hex(0xf2e6ff),
  };
  /** Each ability's blade, in the colour it lights up in: [the blade, its name]. */
  const LIT = {
    time: rgb(0xb072ff), lift: rgb(0xffb347), volt: rgb(0x7fd4ff), cold: rgb(0xd8fbff), heal: rgb(0xff5a6e),
  };

  // ---------------------------------------------------------------- painting: every face of every box, into one sheet
  let seed = 77;
  const R = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647; };
  const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
  const SHEET = 1024;
  let base, light, shelf = { x: 0, y: 0, h: 0 };
  function room(w, h) {
    if (shelf.x + w + 1 > SHEET) { shelf.x = 0; shelf.y += shelf.h + 1; shelf.h = 0; }
    const at = [shelf.x, shelf.y];
    shelf.x += w + 1; shelf.h = Math.max(shelf.h, h);
    if (shelf.y + h > SHEET) throw new Error('His sheet is full');
    return at;
  }
  const put = (img, x, y, c, m = 1) => { const i = (y * SHEET + x) * 4; for (let k = 0; k < 3; k++) img[i + k] = clamp(c[k] * m, 0, 255) | 0; img[i + 3] = 255; };
  /** One face, w by h pixels of kind: flesh, teal, khaki, steel, yellow, leather, wood, shoe, core or a colour. */
  function face(w, h, kind, o) {
    const W = Math.max(1, Math.round(w)), H = Math.max(1, Math.round(h)), [X, Y] = room(W, H), blob = [];
    for (let i = 0; i < Math.max(2, W * H / 70); i++) blob.push([R() * W, R() * H, 1.5 + R() * 3.5, R()]);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      let k; const n = (R() - 0.5) * 0.13;
      if (kind === 'flesh') {
        k = C.PALE;
        for (const b of blob) if (Math.hypot(x - b[0], (y - b[1]) * 0.8) < b[2]) k = mix(k, b[3] < 0.45 ? C.RAW : b[3] < 0.7 ? C.BRUISE : C.SKIN, 0.55);
        if ((y + Math.round(Math.sin(x * 0.6 + (o.s || 0)) * 1.6)) % 7 === 0) k = mix(k, C.SCAR, 0.55);
        if (o.dark) k = mix(k, C.BRUISE, o.dark * (y / H));
      } else if (kind === 'skin') k = C.SKIN;
      else if (kind === 'teal') {
        k = C.TEAL;
        if (o.torn && y > H - 2 - ((x * 7 + 3 * (o.s || 1)) % 5) - (R() * 2 | 0)) k = null;
        for (const b of blob) if (o.holes && b[3] < o.holes && Math.hypot(x - b[0], y - b[1]) < b[2] * 0.8) k = null;
      } else if (kind === 'khaki') { k = C.KHAKI; if (o.torn && y > H - 1 - ((x * 5 + 2) % 4)) k = null; }
      else if (kind === 'steel') {
        k = mix(C.STEEL, C.DARK, (o.v ? x / W : y / H) * 0.75);
        const tl = (o.v ? W : H) * 0.35 + Math.sin((o.v ? y : x) * 0.7) * 1.1;
        if (Math.abs((o.v ? x : y) - tl) < 0.8) k = [245, 248, 252];
      } else if (kind === 'yellow') k = mix(C.YELLOW, hex(0xb57f14), (x + y) % 4 === 0 ? 0.5 : 0);
      else if (kind === 'leather') k = mix(C.LEATHER, [20, 10, 5], y === 0 || y === H - 1 ? 0.5 : 0);
      else if (kind === 'wood') k = mix(C.WOOD, [20, 12, 8], y % 3 === 0 ? 0.35 : 0);
      else if (kind === 'shoe') k = [214, 212, 204];
      else k = hex(kind);
      if (!k) k = mix(C.PALE, C.RAW, 0.25 + R() * 0.3);
      put(base, X + x, Y + y, k, 1 + n - (y / H) * 0.1);
      if (o.core) put(light, X + x, Y + y, mix(hex(kind), C.WHITE, R() < 0.18 ? 0.7 : 0), 0.75 + R() * 0.3);
    }
    for (let i = 0; i < (o.cracks || 0); i++) {
      let x = R() * W, y = R() * H * 0.2; const dx = R() - 0.5;
      for (let s = 0; s < H * 1.1; s++) {
        const px = x | 0, py = y | 0;
        if (px >= 0 && px < W && py < H) { const col = R() < 0.2 ? C.WHITE : C.VIOLET; put(base, X + px, Y + py, col); put(light, X + px, Y + py, col); if (px + 1 < W) put(base, X + px + 1, Y + py, hex(0x4a2f52)); }
        y += R() < 0.75 ? 1 : 0; x += dx + (R() - 0.5) * 1.5;
      }
    }
    return [X, Y, W, H];
  }
  // His own head, off his skin: thirty-two by sixteen pixels.
  const FACE = '000000,8d6741,916b45,8e6842,a78155,8c6640,8f6943,e7bfa1,e4bc9e,e8c0a2,e6bea0,e9c1a3,ab8559,8b653f,e5bd9f,906a44,e3bb9d,a98357,ad875b,ac865a,aa8458,78522c,6e4e30,d8b092,f5f5f5,607846,cea688,c4a084,b06e62,e8dcd2'.split(',').map(x => hex(parseInt(x, 16)));
  const HEAD = '00000000121134567898aba70000000000000000c23d23237a79a7e700000000000000006ffc1f51gb7a79be000000000000000016135dhdaa9ae9gb00000000000000003i221fd39b9gaba800000000000000006622j365g8aeeeab00000000000000002256151iaa8e879a0000000000000000f3k5d33598b998890000000033333333l33l33l33333333333333333333333333aaaaa33333333333333333333333333ammaamma3333333333333333aaaaaaaanopaaponaaaaaaaa33333333aaaaaaaaaaaqqaaaaaaaaaaa33333333aaaaaaaaaaaaaaaaaaaaaaaaallllllarrrrrrrraasttsaarrrrrrrraaaaaaaarrrrrrrrararararrrrrrrrrraaaaaaaa';
  const SIDES = [[16, 8], [0, 8], [8, 0], [16, 0], [8, 8], [24, 8]];     // +x (his left), -x, top, bottom, front, back
  function headFace(i) {
    const [X, Y] = room(8, 8), [u, v] = SIDES[i];
    for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) put(base, X + x, Y + y, FACE[parseInt(HEAD[(v + y) * 32 + u + x], 36)]);
    const dot2 = (x, y, c) => { put(base, X + x, Y + y, c); put(light, X + x, Y + y, c); };
    // the light has got into the side of his face
    if (i === 4) { for (const [a, b] of [[0, 0], [0, 1], [1, 2], [0, 4], [1, 5], [0, 6], [1, 6]]) dot2(a, b, C.VIOLET); dot2(1, 3, C.WHITE); dot2(2, 3, C.WHITE); }
    if (i === 1) for (const [a, b] of [[7, 1], [6, 2], [7, 3], [5, 4], [6, 5], [4, 6], [5, 7]]) dot2(a, b, C.VIOLET);
    return [X, Y, 8, 8];
  }

  // ---------------------------------------------------------------- his bones, each with its boxes
  const MESH = {};
  const euler = (r = [0, 0, 0]) => mm(mm(rotX(r[0]), rotY(r[1])), rotZ(r[2]));
  const AX = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
  const UV = [[[0, 0, -1], [0, 1, 0]], [[0, 0, 1], [0, 1, 0]], [[1, 0, 0], [0, 0, -1]], [[1, 0, 0], [0, 0, 1]], [[1, 0, 0], [0, 1, 0]], [[-1, 0, 0], [0, 1, 0]]];  // which way u runs, and which way is up the picture
  /** A box of w, h and d pixels round (x, y, z) of a bone. o: r (turned), and what face() reads. */
  function box(bone, w, h, d, x, y, z, kind, o = {}) {
    const a = (MESH[bone] = MESH[bone] || []), M = euler(o.r), half = [w / 2, h / 2, d / 2];
    for (let i = 0; i < 6; i++) {
      const dims = i < 2 ? [d, h] : i < 4 ? [w, d] : [w, h];
      const [X, Y, W, H] = kind === 'head' ? headFace(i) : face(dims[0], dims[1], kind, i === 2 || i === 3 ? { ...o, torn: 0, cracks: (o.cracks || 0) > 1 ? 1 : 0 } : o);
      const n = AX[i], [u, v] = UV[i], N = mv(M, n), P = (su, sv) => add([x, y, z], mv(M, [0, 1, 2].map(k => half[k] * (n[k] + u[k] * su + v[k] * sv))));
      const p = [P(-1, 1), P(1, 1), P(1, -1), P(-1, -1)], e = 0.02, t = [[X + e, Y + e], [X + W - e, Y + e], [X + W - e, Y + H - e], [X + e, Y + H - e]];
      for (const k of [0, 1, 2, 0, 2, 3]) a.push(p[k][0], p[k][1], p[k][2], N[0], N[1], N[2], t[k][0] / SHEET, t[k][1] / SHEET);
    }
  }
  const BLADES = {   // where each ability's blade stands out of the forearm: [length, width, x, y, z, turned]
    time: [32, 7, -9, -13, -3, [-0.1, 0.3, 0.95]], cold: [26, 6, -11, -23, 1, [0.15, -0.2, 1.3]], volt: [23, 5, -1, -8, 7, [0.95, 0.1, 0.12]],
    lift: [19, 5, 1, -20, 8, [1.25, -0.1, -0.12]], heal: [27, 6, -8, -2, -6, [-0.55, 0.1, 0.55]],
  };
  const FINGERS = [-9, -1, 7.5];
  function build() {
    base = new Uint8Array(SHEET * SHEET * 4); light = new Uint8Array(SHEET * SHEET * 4);
    box('thighL', 10, 14, 10, 0, -6, 0, 'khaki'); box('shinL', 9, 14, 9, 0, -6, 0, 'khaki', { torn: 1 }); box('footL', 8, 3, 13, 0, 0, 2, 'shoe');
    box('thighR', 12, 15, 12, 0, -6, 0, 'khaki', { torn: 1 }); box('shinR', 11, 15, 11, 0, -6.5, 0, 'flesh', { cracks: 1 }); box('footR', 13, 4, 17, -1, 0, 3, 'flesh');
    box('hips', 24, 10, 15, 0, -5, -1, 'khaki'); box('hips', 25, 2.5, 16, 0, -0.5, -1, 'leather');
    box('waist', 25, 18, 17, 0, 8, 0, 'teal', { holes: 0.12, s: 2 });
    box('chest', 37, 22, 23, -2, 10, 0, 'teal', { holes: 0.3, s: 3, cracks: 1 }); box('chest', 38, 3, 24, -2, 3, 0, 'leather'); box('chest', 4, 5, 2, 8, 3, 12.4, 'steel');
    for (const [w, h, d, x, y, z, r, cracks] of [[24, 16, 26, -13, 21, -1, [0.05, 0, 0.12], 2], [19, 11, 20, -15, 30, -3, [0.08, 0.12, 0.2], 2], [11, 6, 12, -18, 35, -5, [0.12, 0.3, 0.26], 1],
      [6, 5, 7, -11, 36, -6, [0.2, 0.5, 0.1]], [7, 6, 7, -24, 33, 2, [0.3, 0.2, 0.5]], [5, 5, 5, -14, 36, 3, [0.5, 0.3, 0.3]], [12, 10, 15, -1, 24, -4, [0, 0.15, -0.12]], [9, 7, 9, -6, 31, 4, [0.3, 0.3, 0.1]], [8, 8, 8, -24, 27, 7, [0.2, 0.5, 0.4]]])
      box('chest', w, h, d, x, y, z, 'flesh', { cracks, r });
    box('chest', 15, 6, 17, 11, 20.5, -1, 'teal', { torn: 1, r: [0, 0, -0.16] }); box('chest', 16, 9, 2, -8, 18, 12, 'teal', { torn: 1, holes: 0.3, r: [0, 0, 0.1] }); box('chest', 13, 8, 12, 6, 19, 8, 'flesh');
    for (const x of [-7, 0, 7]) box('chair', 4, 30, 2, x, 0, 0, 'wood');
    box('chair', 20, 3, 3, 0, 12, 0, 'wood'); box('chair', 20, 3, 3, 0, -6, 0, 'wood');
    box('head', 10.8, 10.8, 10.8, 0, 4, 3, 'head');
    box('armL', 6, 8, 6, 0, -3, 0, 'teal', { torn: 1 }); box('armL', 5, 9, 5, 0, -9, 0, 'skin');
    box('handL', 5, 12, 5, 0, -5, 0, 'skin'); box('handL', 5.6, 1.6, 5.6, 0, -6.2, 0, 0x15181c); box('handL', 3, 1.8, 0.6, 0, -6.2, 3, 0xe8e6da);
    box('handL', 6.4, 4.6, 6.4, 0, -10.6, 0, 'yellow'); box('handL', 6.8, 1.6, 6.8, 0, -8, 0, 'yellow', { r: [0.1, 0.2, 0.15] });
    box('scarf', 4, 15, 1, 0, -7, 1, 'yellow'); box('scarfEnd', 4, 9, 1, 0, -4, 0, 'yellow');
    // the arm, at the size it is in part two
    box('upper', 20, 20, 20, -3, 0, 0, 'flesh', { cracks: 2, r: [0.1, 0.2, 0.2] }); box('upper', 16, 26, 16, -2, -14, 0, 'flesh', { cracks: 2, s: 4 }); box('upper', 10, 10, 9, -10, -10, -4, 'flesh', { r: [0.4, 0.3, 0.5] });
    box('fore', 19, 17, 19, 0, 0, 0, 'flesh', { cracks: 2, r: [0.3, 0.4, 0] }); box('fore', 19, 30, 7, -0.5, -16, -7, 'flesh');
    box('fore', 7, 8, 7, 12, -6, 7, 'flesh', { r: [0.2, 0.3, 0.3] }); box('fore', 6, 9, 7, -12, -24, 8, 'flesh', { r: [-0.1, 0.3, -0.2] }); box('fore', 23, 9, 23, -1, -32, 1, 'flesh', { cracks: 2, s: 5, dark: 0.5, r: [0, 0.12, 0] });
    box('core', 11, 30, 13, -0.5, -16.5, 2, 0x8a4cff, { core: 1 });
    box('jawR', 8, 34, 20, 0, -17, 1, 'flesh', { cracks: 1, s: 9 }); box('jawL', 9, 33, 21, 0, -16.5, 1, 'flesh', { cracks: 1, s: 6 });
    for (const [h, w, x, y, z, r] of [[11, 4, -2, -27, 8, [1.45, 0, 0.2]], [20, 5, -6, -5, 4, [0.4, 0.1, 0.62]], [17, 4, -11, -30, -3, [-0.2, 0.4, 1.5]], [15, 4, 9, -20, 8, [0.8, 0, -0.8]]]) spike('fore', h, w, x, y, z, r);
    for (const [k, [h, w]] of Object.entries(BLADES)) { box(k, w, h, 1.6, 0, h / 2, 0, 'steel', { v: 1 }); box(k, w * 0.62, h * 0.24, 1.6, -w * 0.18, h * 1.1, 0, 'steel', { v: 1 }); box(k + 'Stump', w, 4, 1.6, 0, 2, 0, 'steel', { v: 1 }); }
    // healing that doesn't know when to stop: fingers where there should be none
    for (let i = 0; i < 9; i++) { const r = [(R() - 0.5) * 0.8, 0, 1.1 + R() * 0.7], at = [10.6, -9 - i * 2.6, -6 + (i * 5) % 13], M = euler(r); const p = add(at, mv(M, [0, -3, 0])); box('fore', 2.6, 6.5, 2.6, p[0], p[1], p[2], 'flesh', { r }); }
    box('hand', 25, 12, 22, 0, -3, 0, 'flesh', { cracks: 3, dark: 0.6 });
    for (let i = 0; i < 3; i++) { box('finger', 7, 13, 7, 0, -5, 0, 'flesh', { cracks: 1 }); if (i === 0) { box('tip', 6.4, 11, 6.4, 0, -4, 0, 'flesh', { dark: 0.7 }); box('tip', 3.6, 5, 3, 0, -10.5, 1, 'steel', { v: 1 }); } if (i === 0) break; }
    box('thumb', 7, 13, 7, 0, -5, 0, 'flesh'); box('thumb', 3.6, 5, 3, 0, -13, 0, 'steel', { v: 1 });
    // a lump of the yard, for him to throw
  }
  function spike(bone, h, w, x, y, z, r) {
    const M = euler(r), a = add([x, y, z], mv(M, [0, h / 2, 0])), b = add([x, y, z], mv(M, [-w * 0.18, h * 1.1, 0]));
    box(bone, w, h, 1.6, a[0], a[1], a[2], 'steel', { v: 1, r }); box(bone, w * 0.62, h * 0.24, 1.6, b[0], b[1], b[2], 'steel', { v: 1, r });
  }

  // ---------------------------------------------------------------- where every bone is, for a pose
  /** Two bones reaching from a to b, bent toward pole: [the first's turn, the elbow, the second's turn, where it really reaches]. Bones hang down -y. */
  function reach(a, b, l1, l2, pole, hint) {
    const to = sub(b, a), far = clamp(len(to), Math.abs(l1 - l2) + 0.5, l1 + l2 - 0.05), dir = norm(to);
    let side = sub(pole, mul(dir, dot(pole, dir))); side = len(side) < 1e-3 ? [0, 0, 1] : norm(side);
    const along = (l1 * l1 - l2 * l2 + far * far) / (2 * far), out = Math.sqrt(Math.max(0, l1 * l1 - along * along));
    const elbow = add(a, add(mul(dir, along), mul(side, out))), end = add(a, mul(dir, far));
    const frame = (from, till) => {
      const y = norm(sub(from, till)); let z = hint ? sub(hint, mul(y, dot(hint, y))) : mul(side, -1); z = sub(z, mul(y, dot(z, y)));
      if (len(z) < 1e-3) z = [0, 0, 1]; z = norm(z); const x = cross(y, z);
      return [x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]];
    };
    return [frame(a, elbow), elbow, frame(elbow, end), end];
  }
  /** A bone hung from one place to another, its front turned as near to hint as that lets it. */
  function hung(from, till, hint) {
    const y = norm(sub(from, till)); let z = sub(hint, mul(y, dot(hint, y))); if (len(z) < 1e-3) z = [0, 1, 0]; z = norm(z); const x = cross(y, z);
    return [x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]];
  }
  const REST = {
    size: 1,             // the arm: 0.8 in part one, 1 in two, 1.36 in three
    lift: 0, side: 0, fwd: 0, twist: 0, roll: 0,       // the whole of him, in pixels, and turned
    waist: [0.32, 0, 0], chest: [0.42, 0, 0], head: [-0.62, -0.12, 0.16], armL: [-1.05, -0.05, 0.1], handL: [-1, 0, -0.62],
    footL: [9, 0, -5], footR: [-10, 0, 7], heelL: 0, heelR: 0,        // where his feet stand
    hand: null,          // his wrist, in his own pixels (null: hanging where it rests on its knuckles)
    grip: [0, 0, 0], curl: 0, pole: [-0.75, 0.55, -0.5], face: [-0.15, 0.25, 1],
    split: 0, glow: 1, hurt: 0, still: 0, scarf: [0, 0], lit: {}, gone: {}, off: {},
  };
  const T = (M, o) => ({ M, o });
  const at = (b, p) => add(b.o, mv(b.M, p));
  const hang = (b, p, M) => T(mm(b.M, M), at(b, p));
  const scale = (M, k) => M.map(v => v * k);
  /** Every bone of him in pose, in his own pixels: { M, o } by name. */
  function bones(pose) {
    const p = { ...REST, ...pose }, f = p.size, B = {};
    const root = T(mm(rotY(p.twist), rotZ(p.roll)), [p.side, p.lift, p.fwd]);
    B.hips = hang(root, [0, 33, 0], I3);
    B.waist = hang(B.hips, [0, 0, 0], euler(p.waist));
    B.chest = hang(B.waist, [-1, 17, 1], euler(p.chest));
    B.chair = hang(B.chest, [3, 12, -14], euler([-0.1, 0, 0.12]));
    B.head = hang(B.chest, [7, 20, 14], euler(p.head));
    B.armL = hang(B.chest, [18, 15, 8], euler(p.armL));
    B.handL = hang(B.armL, [0, -13, 0], euler(p.handL));
    const wrist = at(B.handL, [1, -10.5, 3]);      // her scarf hangs straight down off it
    B.scarf = T(euler([0.1 + p.scarf[0], 0, 0.12 + p.scarf[1]]), wrist);
    B.scarfEnd = hang(B.scarf, [0, -14, 1], euler([-0.2 + p.scarf[0] * 0.8, 0, -0.1 + p.scarf[1] * 0.8]));
    for (const [s, x, l1, l2] of [['L', 9, 12, 13], ['R', -9, 12, 12.5]]) {
      const hip = at(root, [x, 25, s === 'L' ? -2 : 0]), foot = add(p['foot' + s], [0, s === 'L' ? 1.5 : 2, 0]);
      const [a, knee, b, end] = reach(hip, add(foot, [0, 1.5, -1]), l1, l2, [x > 0 ? 0.15 : -0.25, 0, 1], [0, 0, 1]);
      B['thigh' + s] = T(a, hip); B['shin' + s] = T(b, knee);
      B['foot' + s] = T(mm(rotY(x > 0 ? 0.1 : -0.22), rotX(p['heel' + s])), add(end, [0, -1.5, 1]));
    }
    // the arm
    const sh = at(B.chest, [-23, 20, 2]), goal = p.hand || [-34, 23 * f, 34], l1 = 26 * f, l2 = 36 * f;
    const [a, elbow, , end] = reach(sh, goal, l1, l2, p.pole), b = hung(elbow, end, p.face);
    B.upper = T(scale(a, f), sh); B.fore = T(scale(b, f), elbow);
    B.core = B.fore;
    B.jawR = T(mm(B.fore.M, euler([0, 0.05 + p.split * 0.1, -0.07 - p.split * 0.16])), at(B.fore, [-8.5 - p.split * 2, 0, 0])); B.jawL = T(mm(B.fore.M, euler([0, -0.05 - p.split * 0.1, 0.07 + p.split * 0.16])), at(B.fore, [8 + p.split * 2, 0, 0]));
    for (const [k, [, , x, y, z, r]] of Object.entries(BLADES)) {
      const grow = p.off[k] ? 0 : p.gone[k] ? 1 : 1;
      B[k] = T(scale(mm(B.fore.M, euler(r)), grow || 0.001), at(B.fore, [x, y, z]));
    }
    B.hand = T(scale(mm(rotY(p.twist), euler(p.grip)), f), end);
    for (let i = 0; i < 3; i++) {
      B['finger' + i] = hang(B.hand, [FINGERS[i], -6, 10], euler([-0.85 + i * 0.08 + p.curl * 1.5, 0, (i - 1) * 0.12]));
      B['tip' + i] = hang(B['finger' + i], [0, -11, 0], euler([0.95 + p.curl * 0.5, 0, 0]));
    }
    B.thumb = hang(B.hand, [12, -3, 2], euler([-0.2, 0, 0.85 - p.curl * 0.5]));
    B.p = p;
    return B;
  }
  // His pixels in the world: his left is -z there, his front +x.
  const TURN = [0, 0, 1, 0, 1, 0, -1, 0, 0];
  const PX = 1 / 16;
  const world = (pos, yaw) => T(scale(mm(rotY(-yaw), TURN), PX), pos);
  /** Everything a scene needs to know of him in pose: at(bone, pixels) in the world. */
  function put3(pos, yaw, pose = {}) {
    const B = bones(pose), W = world(pos, yaw);
    return {
      B, W, pose: B.p, pos, yaw,
      at: (bone, px = [0, 0, 0]) => at(W, at(B[bone], px)), dir: (bone, d) => norm(mv(W.M, mv(B[bone].M, d))),
      /** The world's blocks as his pixels, for a hand that has to be somewhere. */
      own: q => own(pos, yaw, q),
    };
  }
  function own(pos, yaw, q) { const d = mv(rotY(yaw), sub(q, pos)); return [-d[2] * 16, d[1] * 16, d[0] * 16]; }

  // ---------------------------------------------------------------- drawing him
  const VS = `attribute vec3 p; attribute vec3 n; attribute vec2 uv; uniform mat4 m; uniform mat3 turn; uniform vec3 off; varying vec2 vu; varying float vk; varying float vd; uniform float day;
    void main(){ vec3 q = turn * p + off; vd = length(q); vu = uv; vec3 N = normalize(turn * n); float sun = max(0.0, dot(N, vec3(0.36, 0.84, 0.41)));
      vk = 0.22 + 0.28 * day + 0.55 * day * sun + 0.08 * max(0.0, -N.y); gl_Position = m * vec4(q, 1.0); }`;
  const FS = `precision mediump float; varying vec2 vu; varying float vk; varying float vd; uniform sampler2D base; uniform sampler2D light; uniform vec3 fog; uniform float glow; uniform vec4 lit; uniform vec4 wash;
    void main(){ vec4 b = texture2D(base, vu); if (b.a < 0.5) discard; vec4 l = texture2D(light, vu); vec3 c = b.rgb * vk; c = mix(c, vec3(0.16, 0.13, 0.19) * vk, l.a * (1.0 - clamp(glow, 0.0, 1.0))); c = mix(c, l.rgb * (0.35 + 0.65 * glow), l.a * clamp(glow, 0.0, 1.0));
      c = mix(c, lit.rgb * (0.7 + 0.5 * dot(b.rgb, vec3(0.33))), lit.a); c = mix(c, wash.rgb * (0.35 + 0.9 * dot(c, vec3(0.33))), wash.a); gl_FragColor = vec4(mix(c, fog, clamp((vd - 34.0) / 50.0, 0.0, 1.0)), 1.0); }`;
  function shader(gl) {
    const pr = gl.createProgram();
    for (const [type, src] of [[gl.VERTEX_SHADER, VS], [gl.FRAGMENT_SHADER, FS]]) { const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); gl.attachShader(pr, s); }
    gl.linkProgram(pr); return pr;
  }
  function ready(r) {
    if (r.his) return r.his;
    if (!base) build();
    const gl = r.gl, his = r.his = { pr: shader(gl), mesh: {}, tex: [] };
    for (const img of [base, light]) {
      const t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, SHEET, SHEET, 0, gl.RGBA, gl.UNSIGNED_BYTE, img);
      for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.NEAREST);
      for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
      his.tex.push(t);
    }
    for (const [k, a] of Object.entries(MESH)) { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(a), gl.STATIC_DRAW); his.mesh[k] = [b, a.length / 8]; }
    his.at = n => his[n] || (his[n] = gl.getUniformLocation(his.pr, n));
    return his;
  }
  const persp = (fovy, aspect) => { const f = 1 / Math.tan(fovy / 2), n = 0.05, r = 400; return [f / aspect, 0, 0, 0, 0, f, 0, 0, 0, 0, (r + n) / (n - r), -1, 0, 0, 2 * r * n / (n - r), 0]; };
  function eye(dir, el, fov) {
    const f = norm(dir), s = norm(cross(f, K.UP)), u = cross(s, f), P = persp(fov, el.width / el.height), V = [s[0], u[0], -f[0], 0, s[1], u[1], -f[1], 0, s[2], u[2], -f[2], 0, 0, 0, 0, 1], r = new Array(16);
    for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) { let k = 0; for (let q = 0; q < 4; q++) k += P[q * 4 + j] * V[i * 4 + q]; r[i * 4 + j] = k; }
    return new Float32Array(r);
  }
  const frame = K.Renderer.prototype.frame, canvas = K.Renderer.prototype.drawCanvas;
  K.Renderer.prototype.frame = function (cam, target, scene, t, night, view) {
    this.seen = { cam, dir: sub(target, cam), fov: view && view.fov || 1, night }; this.canvas.his = [];
    frame.call(this, cam, target, scene, t, night, view);
  };
  K.Renderer.prototype.drawCanvas = function (c, pass) {
    canvas.call(this, c, pass);
    if (pass !== 'solid' || !c.his || !c.his.length) return;
    const gl = this.gl, h = ready(this), s = this.seen, was = gl.getParameter(gl.CURRENT_PROGRAM);
    gl.useProgram(h.pr);
    gl.uniformMatrix4fv(h.at('m'), false, eye(s.dir, this.el, s.fov));
    gl.uniform1f(h.at('day'), c.daylight); gl.uniform3fv(h.at('fog'), s.night ? [0.03, 0.05, 0.09] : [0.62, 0.75, 0.9]);
    h.tex.forEach((x, i) => { gl.activeTexture(gl.TEXTURE0 + i); gl.bindTexture(gl.TEXTURE_2D, x); }); gl.uniform1i(h.at('base'), 0); gl.uniform1i(h.at('light'), 1); gl.activeTexture(gl.TEXTURE0);
    const A = ['p', 'n', 'uv'].map(n => gl.getAttribLocation(h.pr, n));
    A.forEach(a => gl.enableVertexAttribArray(a));
    for (const d of c.his) {
      const [b, n] = h.mesh[d.mesh], M = d.M, o = sub(d.o, s.cam);
      gl.uniformMatrix3fv(h.at('turn'), false, new Float32Array([M[0], M[3], M[6], M[1], M[4], M[7], M[2], M[5], M[8]])); gl.uniform3fv(h.at('off'), o);
      gl.uniform1f(h.at('glow'), d.glow); gl.uniform4fv(h.at('lit'), d.lit); gl.uniform4fv(h.at('wash'), d.wash);
      gl.bindBuffer(gl.ARRAY_BUFFER, b);
      gl.vertexAttribPointer(A[0], 3, gl.FLOAT, false, 32, 0); gl.vertexAttribPointer(A[1], 3, gl.FLOAT, false, 32, 12); gl.vertexAttribPointer(A[2], 2, gl.FLOAT, false, 32, 24);
      gl.drawArrays(gl.TRIANGLES, 0, n);
    }
    A.forEach(a => gl.disableVertexAttribArray(a));
    c.his.length = 0;
    gl.useProgram(was);
  };
  const NONE = [0, 0, 0, 0];
  const PARTS = ['hips', 'waist', 'chest', 'chair', 'head', 'armL', 'handL', 'scarf', 'scarfEnd', 'thighL', 'shinL', 'footL', 'thighR', 'shinR', 'footR', 'upper', 'fore', 'core', 'jawR', 'jawL', 'hand', 'thumb'];
  /** Draws him, in the solid pass: h is what put3 gave. */
  function draw(c, h) {
    if (!c.solid()) return;
    const p = h.pose, wash = p.still > 0 ? [0.72, 0.5, 1, p.still] : p.hurt > 0 ? [1, 0.42, 0.36, 0.34 * p.hurt] : NONE;
    const one = (mesh, bone, lit = NONE, glow = p.glow) => c.his.push({ mesh, M: mm(h.W.M, h.B[bone].M), o: h.at(bone), lit, glow, wash });
    for (const b of PARTS) one(b, b);
    for (let i = 0; i < 3; i++) { one('finger', 'finger' + i); one('tip', 'tip' + i); }
    for (const k of Object.keys(BLADES)) if (!p.off[k]) one(p.gone[k] ? k + 'Stump' : k, k, [...LIT[k], clamp(p.gone[k] ? 0 : p.lit[k] || 0, 0, 0.92)]);
  }
  /** One of his blades by itself, wherever it has got to: foot at pos, up its length along dir, lit from 0 to 1. */
  function blade(c, kind, pos, dir, lit = 0, spin = 0, size = 1) {
    if (!c.solid()) return;
    const y = norm(dir), u = norm(cross(Math.abs(y[1]) > 0.95 ? [1, 0, 0] : [0, 1, 0], y)), v = cross(u, y), x = add(mul(u, Math.cos(spin)), mul(v, Math.sin(spin))), z = cross(x, y);
    c.his.push({ mesh: kind, M: scale([x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]], PX * size), o: pos, lit: [...LIT[kind], clamp(lit, 0, 0.92)], glow: 1, wash: NONE });
  }
  /** Where a blade's foot and tip are on him. */
  const edge = (h, k) => { const L = BLADES[k][0] * 1.2; return [h.at(k), h.at(k, [0, L, 0])]; };

  return { put: put3, draw, blade, edge, own, LIT, BLADES, C, bones, REST };
})();
