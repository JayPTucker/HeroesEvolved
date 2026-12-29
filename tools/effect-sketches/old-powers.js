// The old world's powers that have been reworked: their own page, apart from 2.0's (powers.js, which this copies). Every
// header fills its links from here (<span data-powers="sketch"> or "tree"), so another adds one line and touches no other page.
// [name, sketches, skill tree, written plan]. Add your line only when those files are ready to go up with it.
'use strict';
{
  const POWERS = [
    ['Electrokinesis', 'electrokinesis-rework.html', 'electrokinesis-rework-tree.html', 'electrokinesis-rework-plan.html'],
    ['Vibe', 'vibe-rework.html', 'vibe-rework-tree.html', 'vibe-rework-plan.html'],
    ['Space-Time', 'space-time-rework.html', 'space-time-rework-tree.html', 'space-time-rework-plan.html'],
    ['Hydrokinesis', 'hydrokinesis-rework.html', 'hydrokinesis-rework-tree.html', 'hydrokinesis-rework-plan.html'],
    ['Pyrokinesis', 'pyrokinesis-rework.html', 'pyrokinesis-rework-tree.html', 'pyrokinesis-rework-plan.html'],
    ['Geokinesis', 'geokinesis-rework.html', 'geokinesis-rework-tree.html', 'geokinesis-rework-plan.html'],
    ['Cryokinesis', 'cryokinesis-rework.html', 'cryokinesis-rework-tree.html', 'cryokinesis-rework-plan.html'],
    ['Flight', 'flight-rework.html', 'flight-rework-tree.html', 'flight-rework-plan.html'],
    ['Induced Radioactivity', 'radioactivity-rework.html', 'radioactivity-rework-tree.html', 'radioactivity-rework-plan.html'],
    ['Invisibility', 'invisibility-rework.html', 'invisibility-rework-tree.html', 'invisibility-rework-plan.html'],
    ['Regeneration', 'regeneration-rework.html', 'regeneration-rework-tree.html', 'regeneration-rework-plan.html'],
    ['Shapeshifting', 'shapeshifting-rework.html', 'shapeshifting-rework-tree.html', 'shapeshifting-rework-plan.html'],
    ['Sonic Resonance', 'sonic-resonance-rework.html', 'sonic-resonance-rework-tree.html', 'sonic-resonance-rework-plan.html'],
    ['Superspeed', 'superspeed-rework.html', 'superspeed-rework-tree.html', 'superspeed-rework-plan.html'],
    ['Telepathy', 'telepathy-rework.html', 'telepathy-rework-tree.html', 'telepathy-rework-plan.html'],
    ['Matter Assembly', 'matter-assembly-rework.html', 'matter-assembly-rework-tree.html', 'matter-assembly-rework-plan.html'],
    ['Telekinesis', 'telekinesis-rework.html', 'telekinesis-rework-tree.html', 'telekinesis-rework-plan.html'],
    ['Empathic Mimicry', 'empathic-mimicry-rework.html', 'empathic-mimicry-rework-tree.html', 'empathic-mimicry-rework-plan.html'],
  ];
  const own = [...document.querySelectorAll('header a, .lead a')].map(a => a.getAttribute('href').split('#')[0]);
  for (const span of document.querySelectorAll('[data-powers]')) {
    const tree = span.dataset.powers === 'tree', here = document.querySelector('h1').textContent, first = span.parentElement.querySelector('a');
    const others = POWERS.filter(p => !here.startsWith(p[0]) && !own.includes(tree ? p[2] : p[1]));
    others.forEach((p, i) => {
      const a = document.createElement('a');
      a.href = tree ? p[2] : p[1]; a.textContent = p[0];
      if (first) a.style.color = getComputedStyle(first).color;
      span.append(i || span.dataset.lead == null ? ' · ' : '', a);
    });
  }
}
