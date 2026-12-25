/** The demo room: plain boxes and cylinders with known sizes, in metres, +Y up. */

import { vec, sub, distance, pointAt } from './measure.js';

const DESK_TOP = 0.75;

// center + size; tilt rotates around X (radians). material picks the shader pattern.
const box = (name, center, size, color, extra = {}) => ({
  shape: 'box', name, center: vec(...center), size: vec(...size), color, material: 0, tilt: 0, ...extra,
});
const cylinder = (name, center, radius, height, color, extra = {}) => ({
  shape: 'cylinder', name, center: vec(...center), size: vec(radius * 2, height, radius * 2),
  color, material: 0, tilt: 0, ...extra,
});

const OAK = [0.74, 0.55, 0.36];
const STEEL = [0.16, 0.18, 0.2];
const ALU = [0.66, 0.68, 0.7];

export const FLOOR = box('floor', [0, -0.05, 0], [40, 0.1, 40], [0.72, 0.74, 0.73], { material: 1 });

export const OBJECTS = [
  FLOOR,
  box('rug', [-0.1, 0.006, 1.15], [2, 0.012, 1.4], [0.23, 0.35, 0.42], { material: 3, corners: 'top' }),
  // Desk, 1.40 × 0.70, top at 0.75.
  box('desk', [-0.15, DESK_TOP - 0.015, -0.1], [1.4, 0.03, 0.7], OAK, { material: 2, corners: 'top' }),
  ...[[-0.81, -0.41], [0.51, -0.41], [-0.81, 0.21], [0.51, 0.21]].map(([x, z]) =>
    box('leg', [x, 0.36, z], [0.04, 0.72, 0.04], STEEL)),
  // Laptop, 30 × 21 cm.
  box('laptop', [-0.2, DESK_TOP + 0.008, -0.02], [0.3, 0.016, 0.21], ALU, { corners: 'top' }),
  box('keys', [-0.2, DESK_TOP + 0.0165, -0.055], [0.26, 0.002, 0.1], [0.08, 0.09, 0.1], { material: 4 }),
  box('lid', [-0.2, DESK_TOP + 0.113, -0.158], [0.3, 0.205, 0.008], [0.07, 0.08, 0.09], { tilt: -0.3, material: 5 }),
  // Book and mug.
  box('book', [0.27, DESK_TOP + 0.0125, -0.02], [0.15, 0.025, 0.21], [0.78, 0.32, 0.24], { corners: 'top' }),
  cylinder('mug', [0.08, DESK_TOP + 0.045, 0.1], 0.04, 0.09, [0.93, 0.93, 0.9]),
  // Lamp.
  cylinder('lamp', [-0.65, DESK_TOP + 0.01, -0.25], 0.08, 0.02, STEEL),
  cylinder('lamp', [-0.65, DESK_TOP + 0.2, -0.25], 0.008, 0.38, STEEL),
  cylinder('lamp', [-0.65, DESK_TOP + 0.44, -0.25], 0.1, 0.13, [0.95, 0.9, 0.78], { material: 6 }),
  // Moving box, 50 × 40 × 35 cm.
  box('carton', [1.12, 0.175, 0.05], [0.5, 0.35, 0.4], [0.72, 0.56, 0.4], { material: 7, corners: 'all' }),
  // Plant.
  cylinder('pot', [-1.25, 0.15, -0.1], 0.15, 0.3, [0.85, 0.84, 0.8]),
  cylinder('soil', [-1.25, 0.301, -0.1], 0.135, 0.004, [0.2, 0.15, 0.12]),
  ...Array.from({ length: 9 }, (_, i) => {
    const a = i * 2.4;
    const r = 0.04 + (i % 3) * 0.035;
    const h = 0.42 + ((i * 7) % 5) * 0.07;
    return box('leaf', [-1.25 + Math.cos(a) * r, 0.3 + h / 2, -0.1 + Math.sin(a) * r],
      [0.045, h, 0.012], i % 2 ? [0.24, 0.42, 0.27] : [0.31, 0.5, 0.31],
      { tilt: Math.sin(a) * 0.32, material: 0 });
  }),
];

/** Corners the lens may snap to (a demo aid; the app has no such thing). */
export const CORNERS = OBJECTS.filter((o) => o.corners).flatMap((o) => {
  const ys = o.corners === 'all' ? [o.size.y / 2, -o.size.y / 2] : [o.size.y / 2];
  return ys.flatMap((dy) => [[-1, -1], [1, -1], [1, 1], [-1, 1]].map(([sx, sz]) =>
    vec(o.center.x + (sx * o.size.x) / 2, o.center.y + dy, o.center.z + (sz * o.size.z) / 2)));
});

const cornersOf = (name, y) => {
  const o = OBJECTS.find((it) => it.name === name);
  return [[-1, 1], [1, 1], [1, -1], [-1, -1]].map(([sx, sz]) =>
    vec(o.center.x + (sx * o.size.x) / 2, y, o.center.z + (sz * o.size.z) / 2));
};

/** One worked example per mode. */
export const EXAMPLES = {
  distance: cornersOf('desk', DESK_TOP).slice(0, 2),
  area: cornersOf('rug', 0.012),
  height: [cornersOf('carton', 0)[0], cornersOf('carton', 0.35)[0]],
};

export const TRUE_SIZES = [
  { name: 'Desk edge', kind: 'length', value: 1.4 },
  { name: 'Rug', kind: 'area', value: 2.8 },
  { name: 'Carton height', kind: 'length', value: 0.35 },
  { name: 'Laptop width', kind: 'length', value: 0.3 },
];

const rotateX = (p, a) => {
  const c = Math.cos(a);
  const s = Math.sin(a);
  return vec(p.x, p.y * c - p.z * s, p.y * s + p.z * c);
};

function hitBox(ray, o) {
  const origin = rotateX(sub(ray.origin, o.center), -o.tilt);
  const dir = rotateX(ray.direction, -o.tilt);
  let near = -Infinity;
  let far = Infinity;
  let axis = 'y';
  for (const k of ['x', 'y', 'z']) {
    const half = o.size[k] / 2;
    if (Math.abs(dir[k]) < 1e-9) {
      if (Math.abs(origin[k]) > half) return null;
      continue;
    }
    const a = (-half - origin[k]) / dir[k];
    const b = (half - origin[k]) / dir[k];
    if (Math.min(a, b) > near) {
      near = Math.min(a, b);
      axis = k;
    }
    far = Math.min(far, Math.max(a, b));
  }
  if (near > far || near <= 0) return null;
  return { t: near, up: axis === 'y' && dir.y < 0 && o.tilt === 0 };
}

function hitCylinder(ray, o) {
  const p = sub(ray.origin, o.center);
  const d = ray.direction;
  const r = o.size.x / 2;
  const h = o.size.y / 2;
  let best = null;
  const cap = (h - p.y) / d.y;
  if (d.y < 0 && cap > 0 && Math.hypot(p.x + d.x * cap, p.z + d.z * cap) <= r) best = { t: cap, up: true };
  const a = d.x * d.x + d.z * d.z;
  const b = p.x * d.x + p.z * d.z;
  const disc = b * b - a * (p.x * p.x + p.z * p.z - r * r);
  if (a > 1e-9 && disc >= 0) {
    const t = (-b - Math.sqrt(disc)) / a;
    if (t > 0 && Math.abs(p.y + d.y * t) <= h && (!best || t < best.t)) best = { t, up: false };
  }
  return best;
}

/**
 * Stand-in for ARCore's Frame.hitTest: the nearest surface under the ray. Upward faces count as
 * detected planes, everything else as feature points.
 */
export function hitTest(ray) {
  let best = null;
  for (const o of OBJECTS) {
    const hit = o.shape === 'box' ? hitBox(ray, o) : hitCylinder(ray, o);
    if (hit && (!best || hit.t < best.t)) best = hit;
  }
  return best ? [{ point: pointAt(ray, best.t), kind: best.up ? 'plane' : 'feature' }] : [];
}

/** True when nothing stands between the camera and the point. */
export function isVisible(eye, point) {
  const d = distance(eye, point);
  const dir = sub(point, eye);
  const ray = { origin: eye, direction: vec(dir.x / d, dir.y / d, dir.z / d) };
  const [hit] = hitTest(ray);
  return !hit || distance(eye, hit.point) > d - 0.015;
}
