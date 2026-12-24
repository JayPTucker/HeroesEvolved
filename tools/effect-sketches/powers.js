// The new powers that are on the page so far, in the order they were designed. Every header fills its links from here
// (<span data-powers="sketch"> or "tree"), so a new power adds one line and touches no other page.
// [name, sketches, skill tree, written plan]. Add your line only when those files are ready to go up with it.
'use strict';
{
  const POWERS = [
    ['Aurora', 'index.html', 'tree.html'],
    ['Sunborn', 'sunborn.html', 'sunborn-tree.html'],
    ['Worldwalking', 'worldwalking.html', 'worldwalking-tree.html'],
    ['Redshift', 'redshift.html', 'redshift-tree.html', 'redshift-plan.html'],
    ['Overgrowth', 'overgrowth.html', 'overgrowth-tree.html', 'overgrowth-plan.html'],
    ['Duplication', 'duplication.html', 'duplication-tree.html', 'duplication-plan.html'],
    ['Mirage', 'mirage.html', 'mirage-tree.html', 'mirage-plan.html'],
    ['Shade', 'shade.html', 'shade-tree.html', 'shade-plan.html'],
    ['Heavyweight', 'heavyweight.html', 'heavyweight-tree.html', 'heavyweight-plan.html'],
    ['Entropy', 'entropy.html', 'entropy-tree.html', 'entropy-plan.html'],
    ['Electrokinesis', 'electrokinesis-rework.html', 'electrokinesis-rework-tree.html', 'electrokinesis-rework-plan.html'],
    ['Vibe', 'vibe-rework.html', 'vibe-rework-tree.html', 'vibe-rework-plan.html'],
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
