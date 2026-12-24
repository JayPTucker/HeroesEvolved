/**
 * The words on a skill tree sketch: every node's name, every branch's name and count, "or" between two evolutions and the
 * Levels along each branch, placed together so that none lies on another, on a node or on the middle. The game does the
 * same (gui/CompassLabels). A page draws its art and then calls draw(); it writes no names itself.
 *
 *   const words = TreeWords(ctx, NODES, BRS);
 *   words.draw({ W, H, cx, cy, R, lv, font, edge, size, arm, heart, colour, title, dim, or, learned, only, ring, home, warp });
 *
 * size(n) is how far a node's picture reaches from its middle, arm half the width of a branch's art, heart the middle's
 * radius (or [across, up, down]); names keep clear of all three. ring(b, i) is how far out a branch's i-th Level is, and
 * reach how far the page's art runs to each side, if that isn't R. On a
 * floor that moves, home(n) is where a node rests and warp(x, y) where a resting spot is seen now.
 */
window.TreeWords = (ctx, NODES, BRS) => {
  const FACE = 'Outfit, system-ui, sans-serif', HARD = 1000, LINE = 1.12;
  const twinOf = n => n.fork && NODES.find(m => m !== n && m.fork === n.fork), side = b => Math.abs(Math.cos(b.ang)) > 0.5;
  const branch = n => BRS.find(b => b.id === n.b);
  let key = '', laid = null;

  const wide = (text, px, weight = 400) => { ctx.font = `${weight} ${px}px ${FACE}`; return ctx.measureText(text).width; };
  const over = (a, b, pad = 0) => { const x = Math.min(a.x + a.w, b.x + b.w) - Math.max(a.x, b.x) + pad, y = Math.min(a.y + a.h, b.y + b.h) - Math.max(a.y, b.y) + pad; return x <= 0 || y <= 0 ? 0 : x * y; };
  /** A name cut between two words into its two most even halves, or left whole. */
  function halves(name, px) {
    let best = [name], least = wide(name, px);
    for (let i = name.indexOf(' '); i > 0; i = name.indexOf(' ', i + 1)) { const two = [name.slice(0, i), name.slice(i + 1)], w = Math.max(...two.map(s => wide(s, px))); if (w < least) { least = w; best = two; } }
    return best;
  }

  /** Everywhere a node's name could go, each with what it costs to be there. */
  function around(n, o, px) {
    const out = [], b = branch(n), flat = side(b), off = n.i - (n.of - 1) / 2, twin = twinOf(n), joined = twin ? Math.sign(flat ? twin.hy - n.hy : twin.hx - n.hx) : 0;
    const outward = Math.sign(flat ? n.hy - o.cy : n.hx - o.cx), reach = Math.max(o.size(n), Math.abs(off) < 0.1 || n.of === 1 ? o.arm : 0) + 4, split = halves(n.name, px);
    const add = (at, lines, x, y, w, h, cost) => out.push({ at, lines, x, y, w, h, cost });
    for (const lines of split.length > 1 ? [[n.name], split] : [[n.name]]) {
      const w = Math.max(...lines.map(s => wide(s, px))), h = lines.length * px * LINE, two = lines.length > 1;
      if (flat) {
        const long = !two && split.length > 1 ? 0.8 + Math.max(0, w - o.pitch * 1.5) * 0.04 : 0;
        for (const way of [-1, 1]) {
          const cost = long + (off ? (outward === way ? 0 : 6) : n.of > 1 || joined ? (joined === way ? 6 : 0) : (n.k % 2 === 0) === (way < 0) ? 0 : 0.6), y = way < 0 ? n.hy - reach - h : n.hy + reach;
          for (const nudge of [0, 0.2, -0.2, 0.4, -0.4]) for (const more of [0, 7, 14]) add(0.5, lines, n.hx - w / 2 + nudge * w, y + way * more, w, h, cost + Math.abs(nudge) * 2.5 + more * 0.12);
          add(0.5, lines, Math.max(o.left + 3, Math.min(n.hx - w / 2, o.right - 3 - w)), y, w, h, cost + 0.3);
        }
        for (const way of [-1, 1]) add(way < 0 ? 1 : 0, lines, way < 0 ? n.hx - reach - w : n.hx + reach, n.hy - h / 2, w, h, off ? 2 + (two ? 0 : 0.5) : 9);
      } else {
        for (const way of [1, -1]) {
          const cost = (two ? 1.2 : 0) + (off ? (outward === way ? 0 : 6) : n.of > 1 || joined ? (joined === way ? 6 : 0) : way > 0 ? 0 : 0.6);
          for (const more of [0, 5, 11, 18]) for (const drop of [0, -4, 4]) add(way < 0 ? 1 : 0, lines, way < 0 ? n.hx - reach - more - w : n.hx + reach + more, n.hy - h / 2 + drop, w, h, cost + more * 0.08 + Math.abs(drop) * 0.2);
        }
        for (const way of [-1, 1]) for (const nudge of [0, 0.3, -0.3]) add(0.5, lines, n.hx - w / 2 + nudge * w, way < 0 ? n.hy - reach - h : n.hy + reach, w, h, 7 + Math.abs(nudge));
      }
    }
    return out;
  }
  /** Everywhere a branch's name could go: over its outer end, or beside a branch that runs up or down. */
  function ends(b, o, px) {
    const out = [], big = Math.min(17, px * 1.45), small = Math.max(px, 11), w = Math.max(wide(b.name, big, 600), wide(`opens at Level ${b.opens}`, small)), h = big * LINE + small * LINE;
    const mine = NODES.filter(n => n.b === b.id);
    if (side(b)) {
      const way = Math.sign(Math.cos(b.ang)), edge = way > 0 ? o.right - 4 - w : o.left + 4, far = Math.max(...mine.map(n => Math.abs(n.hy - o.cy) + o.size(n))) + 2 * px * LINE + 16;
      for (const up of [-1, 1]) for (let d = 8; d < o.H; d += 5) for (let i = 0; i < o.R * 0.5; i += 9) out.push({ at: way > 0 ? 1 : 0, x: edge - way * i, y: up < 0 ? o.cy - d - h : o.cy + d, w, h, cost: (up < 0 ? 0 : 4) + Math.abs(d - far) * 0.03 + i * 0.012 });
    } else {
      const way = Math.sign(Math.sin(b.ang));
      for (const s of [-1, 1]) for (let d = o.arm + 12; d + w < o.R; d += 8) for (let i = 0; i < o.R * 0.45; i += 6) out.push({ at: s < 0 ? 1 : 0, x: s < 0 ? o.cx - d - w : o.cx + d, y: way > 0 ? o.bottom - h - i : o.top + i, w, h, cost: (s < 0 ? 0 : 3) + d * 0.012 + i * 0.035 });
    }
    return out.map(s => ({ ...s, big, small }));
  }

  /** Puts every word in its favourite place, then moves them until none is on anything else. */
  function settle(o, px) {
    const names = o.only ? [] : NODES, solid = NODES.map(n => { const e = o.size(n); return { x: n.hx - e, y: n.hy - e, w: 2 * e, h: 2 * e }; }), ors = [];
    solid.push({ x: o.cx - o.mid[0], y: o.cy - o.mid[1], w: 2 * o.mid[0], h: o.mid[1] + o.mid[2] });
    if (!o.only) for (const n of NODES) {
      const twin = twinOf(n); if (!twin || NODES.indexOf(twin) < NODES.indexOf(n)) continue;
      const w = wide('or', px) + 2, box = { x: (n.hx + twin.hx) / 2 - w / 2, y: (n.hy + twin.hy) / 2 - px / 2, w, h: px };
      if (!solid.some(s => over(s, box))) ors.push(box);
    }
    const all = [...names.map(n => around(n, o, px)), ...BRS.map(b => ends(b, o, px))].map((spots, i) => {
      const priced = spots.filter(s => s.x >= o.left && s.y >= o.top && s.x + s.w <= o.right && s.y + s.h <= o.bottom).map(s => {
        let cost = s.cost;
        solid.forEach((b, j) => { const v = i < names.length && j === i ? 0 : over(s, b, 2); if (v) cost += HARD + v; });
        for (const b of ors) if (over(s, b, 2)) cost += HARD;
        return { ...s, cost };
      });
      return priced.length ? priced.sort((a, b) => a.cost - b.cost) : [{ ...spots[0], cost: HARD }];
    });
    const at = all.map(() => 0), beside = px * 0.55;
    const cost = (i, k) => {
      const s = all[i][k], near = { x: s.x - beside, y: s.y + 2, w: s.w + 2 * beside, h: s.h - 4 };
      let sum = s.cost;
      for (let j = 0; j < all.length; j++) if (j !== i) { const b = all[j][at[j]], v = over(s, b, 2); if (v) sum += HARD + v; else if (over(near, b)) sum += 2.5; }
      return sum;
    };
    const total = () => at.reduce((sum, k, i) => sum + cost(i, k), 0);
    const sweep = most => {
      for (let pass = 0; pass < most; pass++) {
        let moved = false;
        for (let i = 0; i < all.length; i++) {
          let best = at[i], least = cost(i, best) - 0.001;
          for (let k = 0; k < all[i].length && all[i][k].cost < least; k++) { const q = cost(i, k); if (q < least) { least = q; best = k; } }
          if (best !== at[i]) { at[i] = best; moved = true; }
        }
        if (!moved) return;
      }
    };
    sweep(30);
    let seed = 7, least = total();
    const roll = n => { seed = (seed * 16807) % 2147483647; return seed % n; };
    for (let kick = 0; kick < 160 && least >= HARD; kick++) {
      const kept = at.slice(), stuck = at.map((k, i) => i).filter(i => cost(i, at[i]) >= HARD);
      for (const i of [stuck[roll(stuck.length)], roll(at.length)]) at[i] = roll(all[i].length);
      sweep(4);
      const now = total(); if (now < least) least = now; else kept.forEach((k, i) => { at[i] = k; });
    }
    const spots = at.map((k, i) => all[i][k]);
    return { px, clean: least < HARD, names: names.map((n, i) => ({ n, ...spots[i] })), titles: BRS.map((b, i) => ({ b, ...spots[names.length + i] })), ors, solid };
  }
  /** Each branch's Levels along its own edge, those that touch nothing; the edge that shows the most. */
  function steps(o) {
    if (o.only) return [];
    const taken = [...laid.names, ...laid.titles, ...laid.ors, ...laid.solid], out = [], px = 10.5;
    for (const b of BRS) {
      const lines = [-0.74, -0.66, -0.84, -0.56].map(off => b.tiers.map((l, i) => {
        const a = b.ang + off, r = o.ring(b, i), w = wide(`${l}`, px), box = { x: o.cx + Math.cos(a) * r - w / 2, y: o.cy + Math.sin(a) * r - px / 2, w, h: px, text: `${l}` };
        return [...taken, ...out].some(t => over(t, box, 5)) || box.x < o.left || box.x + w > o.right || box.y < o.top || box.y + px > o.bottom ? null : box;
      }).filter(Boolean));
      out.push(...lines.reduce((best, line) => (line.length > best.length ? line : best), []));
    }
    return out;
  }

  function lay(o) {
    for (const n of NODES) { [n.hx, n.hy] = o.home ? o.home(n) : [n.x, n.y]; const at = NODES.filter(m => m.b === n.b && m.lv === n.lv); n.i = at.indexOf(n); n.of = at.length; }
    for (let px = o.font; ; px -= 0.5) { laid = settle(o, px); if (laid.clean || px <= 9) break; }
    laid.steps = steps(o);
    TreeWords.last = laid;
  }
  /** One line, its left, middle or right on the box's, with a dark edge so it reads over the art. */
  function line(o, text, box, at, top, px, colour, weight = 400) {
    ctx.font = `${weight} ${px}px ${FACE}`; ctx.fillStyle = colour;
    const x = box.x + (box.w - ctx.measureText(text).width) * at, y = box.y + top + px * 0.86;
    ctx.strokeText(text, x, y); ctx.fillText(text, x, y);
  }

  function draw(o) {
    const [across, up, down] = Array.isArray(o.heart) ? o.heart : [o.heart, o.heart, o.heart];
    o = { ...o, mid: [across, up, down], pitch: o.ring(BRS[0], 1) - o.ring(BRS[0], 0), left: Math.max(3, o.cx - (o.reach || o.R) - 62), right: Math.min(o.W - 3, o.cx + (o.reach || o.R) + 62), top: 4, bottom: o.H - 4 };
    ctx.save();
    ctx.shadowBlur = 0; ctx.textAlign = 'left'; ctx.textBaseline = 'alphabetic'; ctx.lineWidth = 3.5; ctx.lineJoin = 'round'; ctx.strokeStyle = o.edge;
    // Again when the window changes, and once the web font is in.
    const now = [o.W, o.H, o.R, o.font, !!o.only, wide('Hamburgefonstiv', 20)].join();
    if (now !== key) { key = now; lay(o); }
    const moved = (box, x, y) => { if (!o.warp) return box; const [nx, ny] = o.warp(x, y); return { ...box, x: box.x + nx - x, y: box.y + ny - y }; };
    for (const s of laid.steps) line(o, s.text, moved(s, s.x, s.y), 0, 0, 10.5, o.steps || o.dim);
    for (const s of laid.ors) line(o, 'or', moved(s, s.x, s.y), 0.5, 0, laid.px, o.or || o.dim);
    for (const s of laid.names) s.lines.forEach((text, i) => line(o, text, moved(s, s.n.hx, s.n.hy), s.at, i * laid.px * LINE, laid.px, o.colour(s.n)));
    for (const s of laid.titles) {
      const mine = NODES.filter(n => n.b === s.b.id);
      line(o, s.b.name, s, s.at, 0, s.big, o.title(s.b), 600);
      line(o, o.lv < s.b.opens ? `opens at Level ${s.b.opens}` : `${mine.filter(o.learned).length} of ${mine.length}`, s, s.at, s.big * LINE, s.small, o.dim);
    }
    // On a phone there's no room for every name: only the one you're on.
    for (const n of new Set((o.only || []).filter(Boolean))) {
      const w = wide(n.name, o.font), up = n.y > o.H / 2, e = o.size(n) + 5;
      line(o, n.name, { x: Math.max(4, Math.min(o.W - 4 - w, n.x - w / 2)), y: up ? n.y - e - o.font : n.y + e, w }, 0, 0, o.font, o.colour(n));
    }
    ctx.restore();
  }
  return { draw };
};
