/** Small interactions outside the demo: figures of the field notes, module map, video. */

const $ = (id) => document.getElementById(id);
const el = (id, attrs) => Object.entries(attrs).forEach(([k, v]) => $(id).setAttribute(k, v));

// Numbers on the hero's tape edge.
$('tape-numbers').innerHTML = Array.from({ length: 40 }, (_, i) => `<span>${i + 1}</span>`).join('');

// Figure 1: an overlay that arrives some frames after the camera image.
const FRAME_STEP = 26;
function drawLag() {
  const frames = Number($('lag').value);
  el('lag-overlay', { transform: `translate(${frames * FRAME_STEP} 0)` });
  $('lag-out').textContent = frames === 0 ? 'Same frame' : `${frames} ${frames === 1 ? 'frame' : 'frames'} late`;
}

// Figure 2: one shared height against the surface that is really under the lens.
const PHONE = { x: 360, y: 34 };
const LEVELS = { desk: 176, laptop: 158, floor: 262 };
function drawAim() {
  // The slider sets where the ray crosses desk height: exactly where the shared height put a pin.
  const shared = Number($('aim').value);
  const at = (y) => PHONE.x + ((shared - PHONE.x) * (y - PHONE.y)) / (LEVELS.desk - PHONE.y);
  const onLaptop = at(LEVELS.laptop) >= 210 && at(LEVELS.laptop) <= 330;
  const name = onLaptop ? 'laptop' : shared <= 400 ? 'desk' : 'floor';
  const y = LEVELS[name];
  const end = Math.max(y, LEVELS.desk);
  el('aim-ray', { x2: at(end), y2: end });
  el('aim-new', { transform: `translate(${at(y)} ${y})` });
  el('aim-old', { transform: `translate(${shared} ${LEVELS.desk})` });
  $('aim-out').textContent = name === 'desk' ? 'On the desk both agree' : `On the ${name} the shared height misses`;
}

// Figure 3: ARCore corrects its map; a fixed coordinate stays where it was.
function drawShift() {
  const cm = Number($('shift').value);
  el('shift-old', { transform: `translate(${286 + cm * 4.4} 150)` });
  el('shift-gap', { x2: 286 + cm * 4.4 });
  $('shift-out').textContent = cm === 0 ? 'No correction yet' : `Map corrected by ${cm} cm`;
}

for (const [id, draw] of [['lag', drawLag], ['aim', drawAim], ['shift', drawShift]]) {
  $(id).addEventListener('input', draw);
  draw();
}

// Module map: direct Gradle dependencies.
const MODULES = {
  app: { uses: ['measure-ui', 'history', 'settings', 'ar', 'data', 'design'], text: 'Activity, navigation and AppContainer, which wires the object graph by hand. The only module that sees every other layer.' },
  'measure-ui': { uses: ['ar', 'design'], text: 'The camera screen. MeasureReducer turns each AR frame and the current draft into an immutable UI state.' },
  history: { uses: ['design'], text: 'Saved measurements as a list and a detail page, each drawn as a top-down or side diagram.' },
  settings: { uses: ['design'], text: 'Units and haptic feedback.' },
  ar: { uses: ['core'], text: 'Owns the ARCore session and the OpenGL loop. The only module that imports ARCore.' },
  design: { uses: ['core'], text: 'The Compose theme and the glass components drawn over the camera.' },
  data: { uses: ['core'], text: 'History as a versioned JSON file, written through a temp file and a rename, plus preferences.' },
  core: { uses: [], text: 'Vectors, rays, projection, polygon area, aim selection, the measurement draft and unit formatting. Plain Kotlin with no Android types, so it is tested on the JVM.' },
};
const nodes = [...document.querySelectorAll('[data-module]')];
function selectModule(id) {
  const { uses, text } = MODULES[id];
  for (const node of nodes) {
    const key = node.dataset.module;
    node.setAttribute('aria-pressed', String(key === id));
    node.classList.toggle('used', uses.includes(key));
  }
  const names = uses.map((u) => nodes.find((n) => n.dataset.module === u).querySelector('code').textContent);
  $('module-name').textContent = nodes.find((n) => n.dataset.module === id).querySelector('code').textContent;
  $('module-text').textContent = text;
  $('module-uses').textContent = names.length ? `Depends on ${names.join(', ')}` : 'Depends on nothing else in the project';
}
nodes.forEach((n) => n.addEventListener('click', () => selectModule(n.dataset.module)));
selectModule('core');

// The clip plays by itself only while visible, and never when motion is reduced.
const clip = $('clip');
const reduced = matchMedia('(prefers-reduced-motion: reduce)');
let pausedByVisitor = false;
const label = () => { $('clip-toggle').textContent = clip.paused ? 'Play clip' : 'Pause clip'; };
clip.addEventListener('play', label);
clip.addEventListener('pause', label);
$('clip-toggle').addEventListener('click', () => {
  pausedByVisitor = !clip.paused;
  if (clip.paused) clip.play();
  else clip.pause();
});
new IntersectionObserver(([entry]) => {
  if (entry.isIntersecting && !reduced.matches && !pausedByVisitor) clip.play().catch(() => {});
  else if (!entry.isIntersecting) clip.pause();
}, { threshold: 0.4 }).observe(clip);
