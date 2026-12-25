/**
 * The measuring rules of :core:measure, ported to JavaScript for the browser demo.
 *
 * Each block names the Kotlin file it mirrors. The app does not use this code; site/test checks
 * that the port keeps the same rules.
 */

// ---- model/Vec3.kt ---------------------------------------------------------------------------

export const vec = (x, y, z) => ({ x, y, z });
export const add = (a, b) => vec(a.x + b.x, a.y + b.y, a.z + b.z);
export const sub = (a, b) => vec(a.x - b.x, a.y - b.y, a.z - b.z);
export const scale = (a, s) => vec(a.x * s, a.y * s, a.z * s);
export const dot = (a, b) => a.x * b.x + a.y * b.y + a.z * b.z;
export const cross = (a, b) =>
  vec(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x);
export const length = (a) => Math.sqrt(dot(a, a));
export const distance = (a, b) => length(sub(a, b));
export const normalized = (a) => {
  const len = length(a);
  return len === 0 ? a : scale(a, 1 / len);
};

// ---- geometry/Ray.kt -------------------------------------------------------------------------

const MIN_SLOPE = 0.02;
const PARALLEL_EPSILON = 1e-4;

export const makeRay = (origin, direction) => ({ origin, direction: normalized(direction) });
export const pointAt = (ray, t) => add(ray.origin, scale(ray.direction, t));

/** Where the ray meets the plane at height planeY, or null for near-parallel or backward rays. */
export function intersectHorizontalPlane(ray, planeY) {
  const dy = ray.direction.y;
  if (Math.abs(dy) < MIN_SLOPE) return null;
  const t = (planeY - ray.origin.y) / dy;
  return t > 0 && Number.isFinite(t) ? pointAt(ray, t) : null;
}

/** The point on the vertical line through base that the ray passes closest to. */
export function closestPointOnVerticalLine(ray, base) {
  const w0 = sub(ray.origin, base);
  const b = ray.direction.y;
  const d = dot(ray.direction, w0);
  const e = w0.y;
  const denominator = 1 - b * b;
  if (denominator < PARALLEL_EPSILON) return null;
  if ((b * e - d) / denominator <= 0) return null;
  return vec(base.x, base.y + (e - b * d) / denominator, base.z);
}

// ---- geometry/AimSolver.kt -------------------------------------------------------------------

export const AIM_MIN_METERS = 0.08;
export const AIM_MAX_METERS = 8;

export class AimSolver {
  lastPlaneY = null;

  /** hits: [{ point, kind: 'plane' | 'feature' }], nearest first. */
  solve(ray, hits) {
    const inReach = (p) => {
      const d = distance(ray.origin, p);
      return d >= AIM_MIN_METERS && d <= AIM_MAX_METERS;
    };
    const reachable = hits.filter((h) => inReach(h.point));
    const plane = reachable.find((h) => h.kind === 'plane');
    if (plane) {
      this.lastPlaneY = plane.point.y;
      return { point: plane.point, source: 'plane' };
    }
    const feature = reachable.find((h) => h.kind === 'feature');
    if (feature) return { point: feature.point, source: 'feature' };
    if (this.lastPlaneY === null) return null;
    const extended = intersectHorizontalPlane(ray, this.lastPlaneY);
    return extended && inReach(extended) ? { point: extended, source: 'extended' } : null;
  }
}

// ---- geometry/PolygonMath.kt -----------------------------------------------------------------

/** Area of a planar polygon in 3D, by Newell's method. */
export function polygonArea(points) {
  if (points.length < 3) return 0;
  let sum = vec(0, 0, 0);
  points.forEach((p, i) => {
    sum = add(sum, cross(p, points[(i + 1) % points.length]));
  });
  return length(sum) / 2;
}

// ---- draft/DraftRules.kt, draft/Draft.kt -----------------------------------------------------

export const RULES = { minPinSpacing: 0.01, closeSnap: 0.2, closeSnapEdgeFraction: 0.35 };

const runs = (points) => points.slice(1).map((p, i) => distance(points[i], p));

export const emptyDraft = (mode) => ({ mode, pins: [], closed: false });

export const isComplete = (d) =>
  d.mode === 'distance' ? d.pins.length >= 2 : d.mode === 'area' ? d.closed : d.pins.length === 2;

export const acceptsPins = (d) =>
  d.mode === 'distance' ? true : d.mode === 'area' ? !d.closed : d.pins.length < 2;

export function wouldClose(d, candidate) {
  if (d.mode !== 'area' || d.closed || d.pins.length < 3) return false;
  const shortest = Math.min(...runs(d.pins));
  const radius = Math.min(RULES.closeSnap, shortest * RULES.closeSnapEdgeFraction);
  return distance(candidate, d.pins[0]) < radius;
}

/** Returns { result: 'added' | 'closed' | 'too-close' | 'full', draft }. */
export function place(d, candidate) {
  if (!acceptsPins(d)) return { result: 'full', draft: d };
  if (wouldClose(d, candidate)) return { result: 'closed', draft: { ...d, closed: true } };
  const last = d.pins.at(-1);
  if (last && distance(last, candidate) < RULES.minPinSpacing) return { result: 'too-close', draft: d };
  return { result: 'added', draft: { ...d, pins: [...d.pins, candidate] } };
}

/** Re-opens a closed outline first; otherwise removes the newest pin. */
export const undo = (d) =>
  d.closed ? { ...d, closed: false } : { ...d, pins: d.pins.slice(0, -1) };

export const preview = (d, candidate) =>
  !acceptsPins(d) || d.pins.length === 0 ? d : { ...d, pins: [...d.pins, candidate] };

// ---- draft/Readout.kt ------------------------------------------------------------------------

export function readoutOf(d) {
  const p = d.pins;
  if (p.length < 2) return { segments: [], total: 0, area: null, height: null };
  if (d.mode === 'height') {
    const height = Math.abs(p[1].y - p[0].y);
    return { segments: [height], total: height, area: null, height };
  }
  const segments = runs(p);
  if (d.mode === 'area' && d.closed) segments.push(distance(p.at(-1), p[0]));
  return {
    segments,
    total: segments.reduce((a, b) => a + b, 0),
    area: d.mode === 'area' && p.length >= 3 ? polygonArea(p) : null,
    height: null,
  };
}

// ---- units/MeasureFormatter.kt ---------------------------------------------------------------

const IN_PER_M = 39.370079;
const FT_PER_M = 3.2808399;

export function formatLength(m, unit) {
  switch (unit) {
    case 'cm': return `${(m * 100).toFixed(1)} cm`;
    case 'mm': return `${Math.round(m * 1000)} mm`;
    case 'in': return `${(m * IN_PER_M).toFixed(1)} in`;
    case 'ft': {
      // Rounded once, on the smallest step shown, so a value never reads 0′ 12.0″.
      const tenths = Math.round(m * IN_PER_M * 10);
      return `${Math.floor(tenths / 120)}′ ${((tenths % 120) / 10).toFixed(1)}″`;
    }
    default: return `${m.toFixed(2)} m`;
  }
}

export function formatArea(sqm, unit) {
  if (unit === 'ft' || unit === 'in') {
    const sqft = sqm * FT_PER_M * FT_PER_M;
    return sqft < 1 ? `${(sqm * IN_PER_M * IN_PER_M).toFixed(0)} in²` : `${sqft.toFixed(1)} ft²`;
  }
  return sqm < 0.01 ? `${(sqm * 10000).toFixed(0)} cm²` : `${sqm.toFixed(2)} m²`;
}

// ---- geometry/Mat4.kt, geometry/Projector.kt -------------------------------------------------

/** a * b, column-major. */
export function multiply(a, b) {
  const out = new Float32Array(16);
  for (let c = 0; c < 4; c++) {
    for (let r = 0; r < 4; r++) {
      let s = 0;
      for (let k = 0; k < 4; k++) s += a[k * 4 + r] * b[c * 4 + k];
      out[c * 4 + r] = s;
    }
  }
  return out;
}

export function perspective(fovY, aspect, near, far) {
  const f = 1 / Math.tan(fovY / 2);
  const m = new Float32Array(16);
  m[0] = f / aspect;
  m[5] = f;
  m[10] = (far + near) / (near - far);
  m[11] = -1;
  m[14] = (2 * far * near) / (near - far);
  return m;
}

export function lookAt(eye, target, up = vec(0, 1, 0)) {
  const z = normalized(sub(eye, target));
  const x = normalized(cross(up, z));
  const y = cross(z, x);
  return new Float32Array([
    x.x, y.x, z.x, 0, x.y, y.y, z.y, 0, x.z, y.z, z.z, 0, -dot(x, eye), -dot(y, eye), -dot(z, eye), 1,
  ]);
}

/** World point to view pixels, or null when it is behind the camera. */
export function project(viewProjection, w, h, p) {
  const m = viewProjection;
  const cw = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15];
  if (cw <= 1e-5) return null;
  const cx = m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12];
  const cy = m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13];
  return { x: ((cx / cw + 1) / 2) * w, y: ((1 - cy / cw) / 2) * h };
}
