// The effect sketchbook's player: runs one power's scenes (window.SKETCHES, set by <power>.js) with a timeline in
// game ticks, an orbiting camera, day and night, and the beat list beside the picture.
'use strict';
{
  const book = window.SKETCHES;
  const $ = id => document.getElementById(id);
  const view = $('view');
  let renderer;
  try { renderer = new K.Renderer(view); } catch (e) { $('caption').textContent = 'This page needs WebGL to draw the sketches.'; throw e; }

  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const st = { scene: null, t: 0, playing: !reduce, speed: 1, night: true, cam: null, opt: {} };

  // ---- camera: orbit round a target; drag to turn, wheel or pinch to zoom
  const camPos = () => {
    // a scene may sway its camera a little, so depth can be seen
    const c = st.cam, cp = Math.cos(c.pitch), yaw = c.yaw + (st.scene.sway || 0) * Math.sin(st.t * 0.045);
    // a book whose scenes run sideways (fit: the window shape they were framed for) stands further back in a narrower window
    const d = c.dist * (book.fit ? K.clamp(book.fit * view.clientHeight / Math.max(1, view.clientWidth), 1, 2.1) : 1);
    return [c.target[0] - Math.cos(yaw) * cp * d, c.target[1] + Math.sin(c.pitch) * d, c.target[2] - Math.sin(yaw) * cp * d];
  };
  const resetCam = () => { const s = st.scene.camFor ? st.scene.camFor(st.opt) : st.scene.cam; st.cam = { target: s.target.slice(), yaw: s.yaw, pitch: s.pitch, dist: s.dist }; };
  let drag = null;
  const pointers = new Map();
  view.addEventListener('pointerdown', e => { view.setPointerCapture(e.pointerId); pointers.set(e.pointerId, [e.clientX, e.clientY]); drag = [e.clientX, e.clientY]; });
  view.addEventListener('pointermove', e => {
    if (!pointers.has(e.pointerId)) return;
    const prev = pointers.get(e.pointerId);
    pointers.set(e.pointerId, [e.clientX, e.clientY]);
    if (pointers.size === 2) {
      const [a, b] = [...pointers.values()], d = Math.hypot(a[0] - b[0], a[1] - b[1]);
      if (drag && drag.pinch) st.cam.dist = K.clamp(st.cam.dist * drag.pinch / d, 3, 80);
      drag = { pinch: d };
      return;
    }
    st.cam.yaw += (e.clientX - prev[0]) * 0.008;
    st.cam.pitch = K.clamp(st.cam.pitch + (e.clientY - prev[1]) * 0.006, -0.2, 1.45);
  });
  const up = e => { pointers.delete(e.pointerId); if (!pointers.size) drag = null; };
  view.addEventListener('pointerup', up); view.addEventListener('pointercancel', up);
  view.addEventListener('wheel', e => { e.preventDefault(); st.cam.dist = K.clamp(st.cam.dist * Math.exp(e.deltaY * 0.001), 3, 80); }, { passive: false });
  view.addEventListener('dblclick', resetCam);

  // ---- scenes
  const restage = () => {
    renderer.record(c => { if (st.scene.ground !== false) K.ground(c); if (st.night) K.stars(c); if (st.scene.stage) st.scene.stage(c, st.opt); }, st.night);
    renderer.recordLand(st.scene.land ? c => st.scene.land(c, st.opt) : null);
  };
  const fmt = n => String(Math.round(n));
  function select(id, keepTime) {
    const s = book.scenes.find(x => x.id === id) || book.scenes[0];
    st.scene = s;
    st.opt = {};
    for (const o of s.options || []) st.opt[o.key] = o.values[o.start || 0][0];
    if (!keepTime) st.t = 0;
    if (!keepTime) { st.night = s.night != null ? s.night : true; $('sky').textContent = st.night ? 'Night' : 'Day'; }
    resetCam(); restage();
    document.querySelectorAll('#scenes button').forEach(b => b.setAttribute('aria-current', b.dataset.id === s.id ? 'true' : 'false'));
    $('name').textContent = s.name;
    $('kind').textContent = s.kind;
    $('about').textContent = s.about;
    listBeats();
    $('build').innerHTML = (s.build || []).map(() => '<li></li>').join('');
    $('build').querySelectorAll('li').forEach((li, i) => { li.textContent = s.build[i]; });
    $('opts').innerHTML = (s.options || []).map(o => `<div class="seg" role="group" aria-label="${o.label}"><span>${o.label}</span>${o.values.map(([v, l]) => `<button type="button" data-k="${o.key}" data-v="${v}">${l}</button>`).join('')}</div>`).join('');
    $('opts').querySelectorAll('button').forEach(b => {
      b.onclick = () => { st.opt[b.dataset.k] = isNaN(+b.dataset.v) ? b.dataset.v : +b.dataset.v; st.t = 0; if (st.scene.camFor) resetCam(); restage(); markOpts(); listBeats(); };
    });
    markOpts();
    $('scrub').max = s.length;
    if (location.hash.slice(1) !== s.id) history.replaceState(null, '', '#' + s.id);
  }
  const beatsOf = s => (s.beatsFor ? s.beatsFor(st.opt) : s.beats);
  function listBeats() {
    const b = beatsOf(st.scene);
    $('beats').innerHTML = b.map(([t]) => `<li><b>${fmt(t)}</b><span></span></li>`).join('');
    $('beats').querySelectorAll('li').forEach((li, i) => { li.querySelector('span').textContent = b[i][1]; li.onclick = () => { st.t = b[i][0]; }; });
  }
  function markOpts() {
    $('opts').querySelectorAll('button').forEach(b => b.setAttribute('aria-pressed', String(st.opt[b.dataset.k]) === b.dataset.v ? 'true' : 'false'));
  }
  $('scenes').innerHTML = book.scenes.map(s => `<button type="button" data-id="${s.id}"><b></b><small></small></button>`).join('');
  $('scenes').querySelectorAll('button').forEach((b, i) => {
    b.querySelector('b').textContent = book.scenes[i].name;
    b.querySelector('small').textContent = book.scenes[i].kind;
    b.onclick = () => select(b.dataset.id);
  });

  // ---- controls
  const setPlay = p => { st.playing = p; $('play').textContent = p ? 'Pause' : 'Play'; };
  $('play').onclick = () => setPlay(!st.playing);
  $('restart').onclick = () => { st.t = 0; setPlay(true); };
  document.querySelectorAll('#speed button').forEach(b => b.onclick = () => {
    st.speed = +b.dataset.v;
    document.querySelectorAll('#speed button').forEach(x => x.setAttribute('aria-pressed', x === b ? 'true' : 'false'));
  });
  $('sky').onclick = () => { st.night = !st.night; $('sky').textContent = st.night ? 'Night' : 'Day'; restage(); };
  $('scrub').oninput = e => { st.t = +e.target.value; setPlay(false); };
  $('cam').onclick = resetCam;
  addEventListener('keydown', e => {
    if (e.target.closest('input,button') && e.key === ' ') return;
    if (e.key === ' ') { e.preventDefault(); setPlay(!st.playing); }
    if (e.key === 'ArrowRight') st.t = Math.min(st.scene.length, Math.floor(st.t) + 1);
    if (e.key === 'ArrowLeft') st.t = Math.max(0, Math.ceil(st.t) - 1);
  });
  addEventListener('hashchange', () => select(location.hash.slice(1)));

  // ---- loop
  let last = performance.now();
  function tick(now) {
    const dt = Math.min(0.1, (now - last) / 1000); last = now;
    const s = st.scene, pause = 24;
    if (st.playing) { st.t += dt * 20 * st.speed; if (st.t > s.length + pause) st.t = 0; }
    const t = Math.min(st.t, s.length);
    s.opt = st.opt;
    // a scene may move its camera with a runner (follow), or look out of the runner's own eyes (view: see kit.js frame)
    const go = s.follow ? s.follow(t, st.opt) : [0, 0, 0], v = s.view ? s.view(t, st.opt) : null;
    renderer.frame(v && v.eye || K.add(camPos(), go), v && v.target || K.add(st.cam.target, go), s, t, st.night, v);
    $('scrub').value = t;
    $('clock').textContent = `${(t / 20).toFixed(2)} s · tick ${Math.floor(t)} of ${s.length}`;
    let cur = 0;
    const beats = beatsOf(s);
    beats.forEach(([bt], i) => { if (t >= bt) cur = i; });
    if ($('caption').textContent !== beats[cur][1]) $('caption').textContent = beats[cur][1];
    $('beats').querySelectorAll('li').forEach((li, i) => li.classList.toggle('now', i === cur));
    requestAnimationFrame(tick);
  }
  select(location.hash.slice(1));
  setPlay(st.playing);
  requestAnimationFrame(tick);
}
