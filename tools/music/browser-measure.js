// Measures a reference that exists only as a web video (YouTube) the same way tools/music/measure.py measures a file,
// inside the Claude desktop app's built-in browser. Nothing is downloaded or saved: the page's own audio runs through
// a Web Audio graph into silence (gain 0), features are computed in the page, and only numbers come back.
// Paste PART 1 with the browser's javascript tool on the video's page, wait for the video to play through, then paste
// PART 2. See docs/agents/audio.md, "Measuring a reference you only have as a video".
//
// Lessons that cost a capture each:
// - YouTube autoplays the next video into the same <video> element: PART 1 stops on 'ended', 'emptied' and
//   'loadstart' and at the video's own duration (M.to), or the next video's audio lands in the numbers.
// - Ads play first in the same element: capture is skipped while the player has the .ad-showing class.
// - To measure from a time (a cue that starts at 5:17), set M.from = 317 (and M.to if it ends early) before playing.
// - Several tabs can capture at once; background tabs keep capturing (audio rendering isn't throttled).
// - Onsets are counted on frame pairs so the rate matches measure.py's 2048-sample hop.

// ===== PART 1: install the analyzer (run once per page load) =====
(() => {
  const v = document.querySelector('video'); if (!v) return 'no video';
  if (window.__m) return 'already installed: ' + window.__m.ctx.state;
  const ctx = new AudioContext(); const sr = ctx.sampleRate;
  const src = ctx.createMediaElementSource(v);
  const sp = ctx.createScriptProcessor(4096, 2, 2);
  const g = ctx.createGain(); g.gain.value = 0;               // silent: nothing reaches the speakers
  src.connect(sp); sp.connect(g); g.connect(ctx.destination);
  const N = 4096, H = 1024, bits = 12;
  const rev = new Uint32Array(N); for (let i = 0; i < N; i++) { let r = 0, x = i; for (let b = 0; b < bits; b++) { r = (r << 1) | (x & 1); x >>= 1 } rev[i] = r }
  const cosT = new Float64Array(N / 2), sinT = new Float64Array(N / 2); for (let i = 0; i < N / 2; i++) { cosT[i] = Math.cos(2 * Math.PI * i / N); sinT[i] = -Math.sin(2 * Math.PI * i / N) }
  const win = new Float64Array(N); for (let i = 0; i < N; i++) win[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / N);
  const re = new Float64Array(N), im = new Float64Array(N);
  function fft() {
    for (let i = 0; i < N; i++) { const j = rev[i]; if (j > i) { let t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t } }
    for (let size = 2; size <= N; size <<= 1) { const half = size >> 1, step = N / size; for (let i = 0; i < N; i += size) { for (let j = 0; j < half; j++) { const k = j * step, a = i + j, b = a + half; const tr = re[b] * cosT[k] - im[b] * sinT[k], ti = re[b] * sinT[k] + im[b] * cosT[k]; re[b] = re[a] - tr; im[b] = im[a] - ti; re[a] += tr; im[a] += ti } } }
  }
  const nb = N / 2 + 1, freq = new Float64Array(nb); for (let k = 0; k < nb; k++) freq[k] = k * sr / N;
  const band = new Int8Array(nb), pc = new Int8Array(nb);
  for (let k = 0; k < nb; k++) { const f = freq[k]; band[k] = f < 60 ? 0 : f < 250 ? 1 : f < 1000 ? 2 : f < 4000 ? 3 : 4; pc[k] = (f >= 55 && f <= 2000) ? (((Math.round(12 * Math.log2(f / 440) + 69)) % 12) + 12) % 12 : -1 }
  function bq(kind, fc, q, gdb) { const A = Math.pow(10, gdb / 40), w0 = 2 * Math.PI * fc / sr, al = Math.sin(w0) / (2 * q), c = Math.cos(w0); let b, a; if (kind === 's') { const sa = 2 * Math.sqrt(A) * al; b = [A * ((A + 1) + (A - 1) * c + sa), -2 * A * ((A - 1) + (A + 1) * c), A * ((A + 1) + (A - 1) * c - sa)]; a = [(A + 1) - (A - 1) * c + sa, 2 * ((A - 1) - (A + 1) * c), (A + 1) - (A - 1) * c - sa] } else { b = [(1 + c) / 2, -(1 + c), (1 + c) / 2]; a = [1 + al, -2 * c, 1 - al] } return [b[0] / a[0], b[1] / a[0], b[2] / a[0], a[1] / a[0], a[2] / a[0]] }
  const K1 = bq('s', 1681.97, 0.7072, 3.9998), K2 = bq('h', 38.135, 0.5003, 0);   // BS.1770 K-weighting
  const st = [[0, 0, 0, 0], [0, 0, 0, 0], [0, 0, 0, 0], [0, 0, 0, 0]];
  function run(c, x, s) { const y = c[0] * x + c[1] * s[0] + c[2] * s[1] - c[3] * s[2] - c[4] * s[3]; s[1] = s[0]; s[0] = x; s[3] = s[2]; s[2] = y; return y }
  const ring = new Float64Array(N); let pos = 0, filled = 0, since = 0;
  const blk = Math.round(sr * 0.1); let kAcc = 0, rAcc = 0, cnt = 0;
  const M = { ctx, sr, H, N, active: false, from: null, to: null, kms: [], ms: [], mid: 0, side: 0, peak: 0, bands: [0, 0, 0, 0, 0], cnum: 0, cden: 0, chroma: [], fl: [], fh: [], fa: [], startedAt: null };
  const prev = new Float64Array(nb);
  function frame() {
    for (let i = 0; i < N; i++) { re[i] = ring[(pos + i) % N] * win[i]; im[i] = 0 }
    fft();
    const ch = new Float32Array(12); let fl = 0, fh = 0, fa = 0;
    for (let k = 0; k < nb; k++) {
      const mag = Math.hypot(re[k], im[k]) / 2048; const p = mag * mag; M.bands[band[k]] += p; M.cnum += freq[k] * p; M.cden += p; if (pc[k] >= 0) ch[pc[k]] += p;
      const lg = Math.log1p(mag * 100); const d = lg - prev[k]; if (d > 0) { fa += d; if (freq[k] < 200) fl += d; else if (freq[k] >= 3000) fh += d } prev[k] = lg
    }
    M.chroma.push(ch); M.fl.push(fl); M.fh.push(fh); M.fa.push(fa);
  }
  sp.onaudioprocess = (e) => {
    const L = e.inputBuffer.getChannelData(0), R = e.inputBuffer.getChannelData(1);
    if (!M.active || v.paused || document.querySelector('.ad-showing')) return;
    if (M.from !== null && v.currentTime < M.from) return;
    if (M.to !== null && v.currentTime >= M.to) { M.done = true; M.active = false; return }
    if (M.startedAt === null) M.startedAt = v.currentTime;
    for (let i = 0; i < L.length; i++) {
      const l = L[i], r = R[i];
      const kl = run(K2, run(K1, l, st[0]), st[1]), kr = run(K2, run(K1, r, st[2]), st[3]);
      kAcc += kl * kl + kr * kr; rAcc += (l * l + r * r) / 2; cnt++;
      if (cnt === blk) { M.kms.push(kAcc / cnt); M.ms.push(rAcc / cnt); kAcc = 0; rAcc = 0; cnt = 0 }
      const m = (l + r) / 2, s = (l - r) / 2; M.mid += m * m; M.side += s * s;
      const a = Math.max(Math.abs(l), Math.abs(r)); if (a > M.peak) M.peak = a;
      ring[pos] = m; pos = (pos + 1) % N; if (filled < N) filled++; since++;
      if (since >= H && filled >= N) { since = 0; frame() }
    }
  };
  const stop = () => { M.active = false; M.done = true };
  ['ended', 'emptied', 'loadstart'].forEach(ev => v.addEventListener(ev, stop));
  window.__m = M;
  ctx.resume();
  const ad = !!document.querySelector('.ad-showing');
  // If an ad is showing, run the three lines below again once it has gone.
  if (!ad) { v.currentTime = M.from || 0; v.play(); M.to = v.duration - 0.3; M.active = true }
  return 'installed, ctx ' + ctx.state + ', ad ' + ad + ', duration ' + v.duration;
})();

// ===== PART 2: summarize (after window.__m.done is true) =====
(() => {
  const M = window.__m; const nf = M.fa.length, nbk = M.kms.length;
  const fps = M.sr / M.H, secs = nbk / 10, kms = M.kms, ms = M.ms;
  const L = b => -0.691 + 10 * Math.log10(b + 1e-12);
  const blocks = []; for (let i = 0; i + 4 <= kms.length; i++) blocks.push(L((kms[i] + kms[i + 1] + kms[i + 2] + kms[i + 3]) / 4));
  const ab = blocks.filter(b => b > -70), pw = a => a.reduce((s, b) => s + Math.pow(10, b / 10), 0) / a.length;
  const gate = 10 * Math.log10(pw(ab)) - 10, lufs = 10 * Math.log10(pw(ab.filter(b => b > gate)));
  const arc = []; for (let i = 0; i + 30 <= kms.length; i += 40) { let s = 0; for (let j = i; j < i + 30; j++) s += kms[j]; arc.push(+L(s / 30).toFixed(1)) }
  const rms = 10 * Math.log10(ms.reduce((a, b) => a + b, 0) / ms.length + 1e-12);
  const tot = M.bands.reduce((a, b) => a + b, 0), names = ['sub', 'low', 'lowmid', 'mid', 'top'], bands = {}; names.forEach((n, i) => bands[n] = +(M.bands[i] / tot).toFixed(3));
  const pair = a => { const o = []; for (let i = 0; i + 1 < a.length; i += 2) o.push(a[i] + a[i + 1]); return o };
  function count(arr) { const a = pair(arr); const mean = a.reduce((x, y) => x + y, 0) / a.length; const sd = Math.sqrt(a.reduce((x, y) => x + (y - mean) ** 2, 0) / a.length); let c = 0; for (let i = 1; i < a.length - 1; i++) { const w = a.slice(Math.max(0, i - 4), i + 5).sort((x, y) => x - y); const thr = w[w.length >> 1] + 0.8 * sd; if (a[i] > thr && a[i] >= a[i - 1] && a[i] >= a[i + 1]) c++ } return +(c / secs).toFixed(2) }
  const mean = M.fa.reduce((x, y) => x + y, 0) / nf, e = M.fa.map(x => x - mean);
  const ac = lag => { let s = 0; for (let i = 0; i + lag < e.length; i++) s += e[i] * e[i + lag]; return s };
  const cand = []; for (let bpm = 55; bpm <= 180; bpm += 0.5) { const lag = fps * 60 / bpm; cand.push([ac(Math.round(lag)) + 0.5 * ac(Math.round(lag * 2)), bpm]) }
  cand.sort((a, b) => b[0] - a[0]); const tempos = []; for (const [, b] of cand) { if (tempos.every(p => Math.abs(p - b) > 3)) tempos.push(b); if (tempos.length === 3) break }
  const NAMES = ['C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B'], MAJ = [6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88], MIN = [6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17];
  const ch = new Array(12).fill(0); for (let i = 0; i < nf; i++) for (let k = 0; k < 12; k++) ch[k] += M.chroma[i][k];
  const s = ch.reduce((a, b) => a + b, 0); const c = ch.map(x => x / s);
  const corr = (a, b) => { const ma = a.reduce((x, y) => x + y) / 12, mb = b.reduce((x, y) => x + y) / 12; let n = 0, da = 0, db = 0; for (let i = 0; i < 12; i++) { n += (a[i] - ma) * (b[i] - mb); da += (a[i] - ma) ** 2; db += (b[i] - mb) ** 2 } return n / Math.sqrt(da * db) };
  const keys = []; for (let k = 0; k < 12; k++) { const rot = p => p.map((_, i) => p[(i - k + 12) % 12]); keys.push([corr(c, rot(MAJ)), NAMES[k] + ' major']); keys.push([corr(c, rot(MIN)), NAMES[k] + ' minor']) }
  keys.sort((a, b) => b[0] - a[0]);
  return JSON.stringify({ title: document.title, seconds: +secs.toFixed(1), lufs: +lufs.toFixed(1), rms_dbfs: +rms.toFixed(1), peak: +M.peak.toFixed(3), width: +(M.side / M.mid).toFixed(3), centroid_hz: Math.round(M.cnum / M.cden), bands, onsets_low_per_s: count(M.fl), onsets_high_per_s: count(M.fh), tempo_candidates: tempos, keys: keys.slice(0, 3).map(k => [k[1], +k[0].toFixed(3)]), arc_lufs_every_4s: arc });
})();
