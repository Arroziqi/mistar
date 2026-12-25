/** The interactive demo: aim a lens at the scene, drop pins, read the number. */

import {
  AimSolver, vec, add, scale, normalized, makeRay, distance, intersectHorizontalPlane,
  closestPointOnVerticalLine, emptyDraft, acceptsPins, isComplete, wouldClose, place, undo, preview,
  readoutOf, formatLength, formatArea, perspective, lookAt, multiply, project,
} from './measure.js';
import { OBJECTS, CORNERS, EXAMPLES, TRUE_SIZES, hitTest, isVisible } from './scene.js';
import { createRenderer } from './renderer.js';

const $ = (id) => document.getElementById(id);
const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');

const VOLT = '#C8F560';
const AQUA = '#5ED6E8';
const PAPER = '#F4F6F8';
const HALO = 'rgba(13,15,18,0.62)';

const FOV = 0.72;
const TARGET = vec(0, 0.22, 0.58);
const HOME = { yaw: 0.42, pitch: 0.56, zoom: 1 };

const HINTS = {
  distance: ['Aim at the start and drop a pin', 'Aim at the end point and drop a pin', 'Keep adding points for a path, or clear to start over'],
  height: ['Aim at the base of an object, where it meets the surface', 'Move up along the guide to the top and drop a pin', 'Height measured. Clear to start over'],
};

const view = $('view');
const overlay = $('overlay');
const stage = $('stage');
const ctx = overlay.getContext('2d');

let renderer = null;
try {
  renderer = createRenderer(view, OBJECTS);
} catch (error) {
  console.error(error);
}

if (renderer) start();
else stage.classList.add('no-webgl');

function start() {
  const solver = new AimSolver();
  const camera = { ...HOME };
  let width = 0;
  let height = 0;
  let vp = null;
  let eye = null;
  let lens = null;
  let aim = null;
  let snapRadius = 13;
  let draft = { ...emptyDraft('distance'), pins: EXAMPLES.distance };
  let isExample = true;
  let playing = 0;
  let queued = false;

  const unit = () => $('unit').value;
  const len = (m) => formatLength(m, unit());

  // ---- Frame -------------------------------------------------------------------------------

  function redraw() {
    if (queued) return;
    queued = true;
    requestAnimationFrame(() => {
      queued = false;
      frame();
    });
  }

  function updateCamera() {
    const aspect = width / height;
    // Narrow screens step back so the room still fits.
    const reach = 3.95 * Math.max(1, 1.22 / aspect) * camera.zoom;
    const flat = Math.cos(camera.pitch) * reach;
    eye = add(TARGET, vec(Math.sin(camera.yaw) * flat, Math.sin(camera.pitch) * reach, Math.cos(camera.yaw) * flat));
    vp = multiply(perspective(FOV, aspect, 0.05, 60), lookAt(eye, TARGET));
  }

  const toScreen = (p) => project(vp, width, height, p);

  function rayAt(x, y) {
    const forward = normalized(vec(TARGET.x - eye.x, TARGET.y - eye.y, TARGET.z - eye.z));
    const right = normalized(vec(-forward.z, 0, forward.x));
    const up = vec(
      right.y * forward.z - right.z * forward.y,
      right.z * forward.x - right.x * forward.z,
      right.x * forward.y - right.y * forward.x,
    );
    const h = Math.tan(FOV / 2);
    const nx = ((2 * x) / width - 1) * h * (width / height);
    const ny = (1 - (2 * y) / height) * h;
    return makeRay(eye, add(forward, add(scale(right, nx), scale(up, ny))));
  }

  function solveAim() {
    if (!lens || !acceptsPins(draft) || isExample) return null;
    const ray = rayAt(lens.x, lens.y);
    const base = draft.pins[0];

    // The three reticle constraints of the app: free, one plane, one vertical line.
    if (draft.mode === 'height' && base) {
      const point = closestPointOnVerticalLine(ray, base);
      if (!point) return null;
      const at = toScreen(point);
      const top = CORNERS.find((c) => {
        if (Math.hypot(c.x - base.x, c.z - base.z) > 1e-3 || Math.abs(c.y - base.y) < 1e-3) return false;
        const s = toScreen(c);
        return s && at && Math.hypot(s.x - at.x, s.y - at.y) < snapRadius;
      });
      return { point: top ?? point, source: 'guide' };
    }

    const snapped = nearestCorner(draft.mode === 'area' && base ? base.y : null);
    if (draft.mode === 'area' && base) {
      const [hit] = hitTest(ray);
      const onPlane = hit?.kind === 'plane' && Math.abs(hit.point.y - base.y) < 1e-3;
      const point = snapped ?? intersectHorizontalPlane(ray, base.y);
      return point && distance(eye, point) <= 8 ? { point, source: onPlane || snapped ? 'plane' : 'extended' } : null;
    }
    const solved = solver.solve(ray, hitTest(ray));
    return snapped ? { point: snapped, source: 'plane' } : solved;
  }

  function nearestCorner(planeY) {
    let best = null;
    let bestDistance = snapRadius;
    for (const c of CORNERS) {
      if (planeY !== null && Math.abs(c.y - planeY) > 1e-3) continue;
      const s = toScreen(c);
      if (!s) continue;
      const d = Math.hypot(s.x - lens.x, s.y - lens.y);
      if (d < bestDistance && isVisible(eye, c)) {
        best = c;
        bestDistance = d;
      }
    }
    return best;
  }

  function frame() {
    if (!width) return;
    updateCamera();
    renderer.draw(vp, eye);
    aim = solveAim();
    drawOverlay();
    updatePanel();
  }

  // ---- Overlay: the same layers, in the same order, as the app's OverlayRenderer -----------

  function stroke(a, b, color, lineWidth, dash = []) {
    ctx.beginPath();
    ctx.moveTo(a.x, a.y);
    ctx.lineTo(b.x, b.y);
    ctx.strokeStyle = color;
    ctx.lineWidth = lineWidth;
    ctx.setLineDash(dash);
    ctx.lineCap = dash.length ? 'butt' : 'round';
    ctx.stroke();
    ctx.setLineDash([]);
  }

  function disc(p, r, color) {
    ctx.beginPath();
    ctx.arc(p.x, p.y, r, 0, 7);
    ctx.fillStyle = color;
    ctx.fill();
  }

  function pill(p, text, live) {
    ctx.font = '600 13px "Martian Mono", ui-monospace, monospace';
    const w = ctx.measureText(text).width + 20;
    const x = Math.min(Math.max(p.x, w / 2 + 6), width - w / 2 - 6);
    const y = Math.min(Math.max(p.y, 19), height - 19);
    ctx.beginPath();
    ctx.roundRect(x - w / 2, y - 13, w, 26, 13);
    ctx.fillStyle = live ? VOLT : 'rgba(13,15,18,0.88)';
    ctx.fill();
    ctx.fillStyle = live ? '#0D0F12' : PAPER;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText(text, x, y + 0.5);
  }

  function drawOverlay() {
    const ratio = overlay.width / width;
    ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    ctx.clearRect(0, 0, width, height);

    const snaps = !!aim && wouldClose(draft, aim.point);
    const liveAim = aim && !snaps ? aim.point : null;
    const shown = liveAim ? preview(draft, liveAim) : draft;
    const readout = readoutOf(shown);
    const pins = draft.pins.map(toScreen);
    const liveEnd = liveAim && draft.pins.length ? toScreen(liveAim) : null;

    if (draft.mode === 'area') {
      const corners = [...pins, liveEnd].filter(Boolean);
      if (corners.length >= 3) {
        ctx.beginPath();
        corners.forEach((p, i) => (i ? ctx.lineTo(p.x, p.y) : ctx.moveTo(p.x, p.y)));
        ctx.closePath();
        ctx.fillStyle = 'rgba(94,214,232,0.3)';
        ctx.fill();
      }
    }

    if (draft.mode === 'height' && draft.pins.length === 1 && pins[0]) {
      const top = toScreen(add(draft.pins[0], vec(0, 1.6, 0)));
      if (top) {
        stroke(pins[0], top, 'rgba(13,15,18,0.35)', 4);
        stroke(pins[0], top, AQUA, 2, [6, 6]);
      }
    }

    const segments = [];
    for (let i = 1; i < pins.length; i++) segments.push([pins[i - 1], pins[i], false, i - 1]);
    if (draft.closed) segments.push([pins.at(-1), pins[0], false, readout.segments.length - 1]);
    if (liveEnd) segments.push([pins.at(-1), liveEnd, true, pins.length - 1]);
    const drawn = segments.filter(([a, b]) => a && b);
    drawn.forEach(([a, b]) => stroke(a, b, HALO, 7));
    drawn.forEach(([a, b, live]) => (live ? stroke(a, b, PAPER, 3.5, [10, 7]) : stroke(a, b, VOLT, 3.5)));

    pins.forEach((p, i) => {
      if (!p) return;
      const r = i === 0 && snaps ? 13 : 9;
      disc(p, r + 2, HALO);
      ctx.beginPath();
      ctx.arc(p.x, p.y, r - 1.5, 0, 7);
      ctx.strokeStyle = VOLT;
      ctx.lineWidth = 3;
      ctx.stroke();
      disc(p, 3.5, PAPER);
    });

    drawLens(snaps);
    drawn.forEach(([a, b, live, i]) => {
      const text = len(readout.segments[i] ?? 0);
      const mid = { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 };
      // Beside a height, and clear of the lens on a very short line, so the label hides neither.
      if (draft.mode === 'height') mid.x -= 62;
      else if (live && Math.hypot(a.x - b.x, a.y - b.y) < 90) mid.y -= 44;
      pill(mid, text, live);
    });
  }

  function drawLens(snaps) {
    if (!lens || !acceptsPins(draft) || isExample) return;
    if (!aim) {
      stroke({ x: lens.x - 10, y: lens.y }, { x: lens.x + 10, y: lens.y }, HALO, 2);
      stroke({ x: lens.x, y: lens.y - 10 }, { x: lens.x, y: lens.y + 10 }, HALO, 2);
      return;
    }
    const at = toScreen(aim.point) ?? lens;
    const color = snaps ? VOLT : aim.source === 'guide' ? AQUA : PAPER;
    const dash = aim.source === 'feature' || aim.source === 'extended' ? [8, 6] : [];
    if (snaps) disc(at, 24, 'rgba(200,245,96,0.45)');
    for (const [c, w, d] of [[HALO, 5, []], [color, 2.5, dash]]) {
      ctx.beginPath();
      ctx.arc(at.x, at.y, 24, 0, 7);
      ctx.setLineDash(d);
      ctx.strokeStyle = c;
      ctx.lineWidth = w;
      ctx.stroke();
      ctx.setLineDash([]);
      for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        stroke({ x: at.x + dx * 20, y: at.y + dy * 20 }, { x: at.x + dx * 29, y: at.y + dy * 29 }, c, w);
      }
    }
    disc(at, 4.5, HALO);
    disc(at, 3, VOLT);
  }

  // ---- Panel -------------------------------------------------------------------------------

  function setText(id, text) {
    if ($(id).textContent !== text) $(id).textContent = text;
  }

  function hint(snaps) {
    if (isExample) return 'Example: the front edge of the desk. Drop a pin anywhere to measure for yourself.';
    if (!aim && acceptsPins(draft)) return 'Point the lens at a surface';
    if (draft.mode === 'area') {
      if (draft.closed) return 'Shape closed. Clear to start over';
      if (snaps) return 'Drop a pin here to close the shape';
      return draft.pins.length ? 'Add the next corner. Return to the first to close' : 'Drop a pin on the first corner';
    }
    return HINTS[draft.mode][Math.min(draft.pins.length, 2)];
  }

  function headline(d) {
    const r = readoutOf(d);
    if (d.mode === 'area') return r.area === null ? '—' : formatArea(r.area, unit());
    return d.pins.length >= 2 ? len(r.total) : '—';
  }

  function updatePanel() {
    const snaps = !!aim && wouldClose(draft, aim.point);
    const shown = aim && !snaps ? preview(draft, aim.point) : draft;
    const r = readoutOf(shown);
    setText('headline', headline(shown));
    setText('hint', hint(snaps));
    const details = [];
    if (shown.mode === 'distance' && r.segments.length > 1) {
      details.push(['Segments', String(r.segments.length)], ['Last', len(r.segments.at(-1))]);
    }
    if (shown.mode === 'area' && shown.closed) details.push(['Perimeter', len(r.total)]);
    if (shown.mode === 'area' && shown.pins.length >= 2) details.push(['Edges', String(r.segments.length)]);
    const html = details.map(([k, v]) => `<div><dt>${k}</dt><dd>${v}</dd></div>`).join('');
    if ($('details').dataset.html !== html) {
      $('details').innerHTML = html;
      $('details').dataset.html = html;
    }
    $('undo').disabled = $('clear').disabled = draft.pins.length === 0;
    $('drop').disabled = !isExample && !acceptsPins(draft);
  }

  const announce = (text) => { $('live').textContent = text; };

  // ---- Actions -----------------------------------------------------------------------------

  function leaveExample() {
    if (!isExample) return;
    isExample = false;
    draft = emptyDraft(draft.mode);
  }

  function apply(point) {
    const outcome = place(draft, point);
    draft = outcome.draft;
    if (outcome.result === 'too-close') announce('Too close to the last pin.');
    else if (outcome.result === 'closed') announce(`Shape closed. Area ${headline(draft)}.`);
    else if (outcome.result === 'added') {
      announce(`Pin ${draft.pins.length} placed.${isComplete(draft) ? ` ${headline(draft)}.` : ''}`);
    }
    redraw();
  }

  function drop() {
    playing++;
    leaveExample();
    lens ??= { x: width / 2, y: height / 2 };
    updateCamera();
    aim = solveAim();
    if (aim) apply(aim.point);
    else if (acceptsPins(draft)) announce('No surface under the lens.');
    redraw();
  }

  function clear() {
    playing++;
    isExample = false;
    draft = emptyDraft(draft.mode);
    announce('Cleared.');
    redraw();
  }

  function stepBack() {
    playing++;
    isExample = false;
    draft = undo(draft);
    announce(`Undone. ${draft.pins.length} ${draft.pins.length === 1 ? 'pin' : 'pins'} left.`);
    redraw();
  }

  function setMode(mode) {
    playing++;
    isExample = false;
    draft = emptyDraft(mode);
    for (const button of document.querySelectorAll('[data-mode]')) {
      button.setAttribute('aria-pressed', String(button.dataset.mode === mode));
    }
    redraw();
  }

  function orbit(dx, dy) {
    camera.yaw += dx;
    camera.pitch = Math.min(1.35, Math.max(0.16, camera.pitch + dy));
    redraw();
  }

  function zoom(factor) {
    camera.zoom = Math.min(1.25, Math.max(0.35, camera.zoom * factor));
    redraw();
  }

  /** Plays the worked example of the current mode by moving the lens like a visitor would. */
  async function playExample() {
    const { mode } = draft;
    setMode(mode);
    Object.assign(camera, HOME);
    const run = playing;
    const points = mode === 'area' ? [...EXAMPLES.area, EXAMPLES.area[0]] : EXAMPLES[mode];
    updateCamera();
    lens ??= { x: width / 2, y: height / 2 };
    for (const point of points) {
      if (!reducedMotion.matches && !(await glide(point, run))) return;
      apply(point);
    }
  }

  function glide(point, run) {
    const from = { ...lens };
    const began = performance.now();
    return new Promise((resolve) => {
      const step = (now) => {
        if (run !== playing) return resolve(false);
        const t = Math.min(1, Math.max(0, (now - began) / 750));
        const eased = t < 0.5 ? 4 * t ** 3 : 1 - (-2 * t + 2) ** 3 / 2;
        const to = toScreen(point);
        lens = { x: from.x + (to.x - from.x) * eased, y: from.y + (to.y - from.y) * eased };
        redraw();
        if (t < 1) requestAnimationFrame(step);
        else setTimeout(() => resolve(run === playing), 160);
      };
      requestAnimationFrame(step);
    });
  }

  // ---- Input -------------------------------------------------------------------------------

  let drag = null;
  const local = (e) => {
    const box = overlay.getBoundingClientRect();
    return { x: e.clientX - box.left, y: e.clientY - box.top };
  };

  overlay.addEventListener('pointerdown', (e) => {
    if (e.button !== 0) return;
    snapRadius = e.pointerType === 'mouse' ? 13 : 24;
    drag = { id: e.pointerId, x: e.clientX, y: e.clientY, moved: false };
    if (e.pointerType === 'mouse') overlay.setPointerCapture(e.pointerId);
  });
  overlay.addEventListener('pointermove', (e) => {
    if (drag && drag.id === e.pointerId) {
      const dx = e.clientX - drag.x;
      const dy = e.clientY - drag.y;
      if (!drag.moved && Math.hypot(dx, dy) < 6) return;
      playing++;
      drag = { id: e.pointerId, x: e.clientX, y: e.clientY, moved: true };
      orbit(-dx * 0.006, e.pointerType === 'mouse' ? dy * 0.005 : 0);
      return;
    }
    if (e.pointerType !== 'mouse') return;
    playing++;
    lens = local(e);
    redraw();
  });
  overlay.addEventListener('pointerup', (e) => {
    const wasDrag = drag?.moved;
    const started = drag?.id === e.pointerId;
    drag = null;
    if (wasDrag || !started) return;
    lens = local(e);
    drop();
  });
  overlay.addEventListener('pointercancel', () => { drag = null; });

  overlay.addEventListener('keydown', (e) => {
    if (e.metaKey || e.ctrlKey || e.altKey) return;
    const arrows = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] };
    const arrow = arrows[e.key];
    if (arrow) {
      playing++;
      if (e.shiftKey) orbit(arrow[0] * 0.08, -arrow[1] * 0.06);
      else {
        leaveExample();
        lens ??= { x: width / 2, y: height / 2 };
        lens = {
          x: Math.min(width, Math.max(0, lens.x + arrow[0] * 8)),
          y: Math.min(height, Math.max(0, lens.y + arrow[1] * 8)),
        };
        redraw();
      }
    } else if (e.key === 'Enter' || e.key === ' ') {
      if (!e.repeat) drop();
    } else if (e.key === 'Backspace') {
      if (draft.pins.length) stepBack();
    } else if (e.key === 'c' || e.key === 'C') clear();
    else if (e.key === '+' || e.key === '=') zoom(0.88);
    else if (e.key === '-') zoom(1.14);
    else return;
    e.preventDefault();
  });

  document.querySelectorAll('[data-mode]').forEach((b) => b.addEventListener('click', () => {
    setMode(b.dataset.mode);
    announce(`${b.textContent.trim()} mode. ${hint(false)}.`);
  }));
  $('drop').addEventListener('click', drop);
  $('undo').addEventListener('click', stepBack);
  $('clear').addEventListener('click', clear);
  $('example').addEventListener('click', playExample);
  $('turn-left').addEventListener('click', () => orbit(-0.3, 0));
  $('turn-right').addEventListener('click', () => orbit(0.3, 0));
  $('zoom-in').addEventListener('click', () => zoom(0.8));
  $('zoom-out').addEventListener('click', () => zoom(1.25));
  $('unit').addEventListener('change', () => {
    listSizes();
    redraw();
  });

  function listSizes() {
    $('sizes').innerHTML = TRUE_SIZES.map(({ name, kind, value }) =>
      `<li>${name} <b>${kind === 'area' ? formatArea(value, unit()) : len(value)}</b></li>`).join('');
  }

  new ResizeObserver(() => {
    const box = overlay.getBoundingClientRect();
    if (!box.width) return;
    const ratio = Math.min(devicePixelRatio || 1, 2);
    width = box.width;
    height = box.height;
    for (const c of [view, overlay]) {
      c.width = Math.round(width * ratio);
      c.height = Math.round(height * ratio);
    }
    lens = null;
    frame();
  }).observe(overlay);

  view.addEventListener('webglcontextlost', () => stage.classList.add('no-webgl'));
  document.fonts?.ready.then(redraw);
  listSizes();
}
