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
