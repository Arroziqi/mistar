// The browser port must keep the rules of :core:measure. Cases mirror its Kotlin tests.
import test from 'node:test';
import assert from 'node:assert/strict';
import * as m from '../js/measure.js';
import { CORNERS, EXAMPLES, TRUE_SIZES, hitTest } from '../js/scene.js';

const near = (actual, expected, eps = 1e-3) =>
  assert.ok(Math.abs(actual - expected) < eps, `${actual} is not ${expected}`);
const pinAll = (mode, points) =>
  points.reduce((d, p) => m.place(d, p).draft, m.emptyDraft(mode));
const down = (x, z) => m.makeRay(m.vec(x, 2, z), m.vec(0, -1, 0));

test('distance sums every run', () => {
  const d = pinAll('distance', [m.vec(0, 0, 0), m.vec(3, 0, 0), m.vec(3, 0, 4)]);
  assert.equal(m.readoutOf(d).total, 7);
});

test('a pin on top of the previous one is rejected', () => {
  const d = pinAll('distance', [m.vec(0, 0, 0)]);
  assert.equal(m.place(d, m.vec(0.005, 0, 0)).result, 'too-close');
});

test('area closes on the first corner and reports area and perimeter', () => {
  const open = pinAll('area', [m.vec(0, 0, 0), m.vec(2, 0, 0), m.vec(2, 0, 1), m.vec(0, 0, 1)]);
  const { result, draft } = m.place(open, m.vec(0.05, 0, 0.05));
  assert.equal(result, 'closed');
  near(m.readoutOf(draft).area, 2);
  near(m.readoutOf(draft).total, 6);
  assert.equal(m.place(draft, m.vec(5, 0, 5)).result, 'full');
  assert.equal(m.undo(draft).closed, false);
});

test('a small square does not close one corner early', () => {
  const d = pinAll('area', [m.vec(0, 0, 0), m.vec(0.15, 0, 0), m.vec(0.15, 0, 0.15)]);
  assert.equal(m.place(d, m.vec(0, 0, 0.15)).result, 'added');
});

test('area of a tilted square is not under-reported', () => {
  const s = Math.SQRT1_2;
  near(m.polygonArea([m.vec(0, 0, 0), m.vec(1, 0, 0), m.vec(1, s, s), m.vec(0, s, s)]), 1);
});

test('height is the vertical difference and takes two pins', () => {
  const d = pinAll('height', [m.vec(0, 0.1, 0), m.vec(0.3, 0.9, 0)]);
  near(m.readoutOf(d).height, 0.8);
  assert.equal(m.place(d, m.vec(0, 2, 0)).result, 'full');
});

test('aim trusts a plane, then a feature point, then extends the last plane', () => {
  const solver = new m.AimSolver();
  const ray = down(0, 0);
  const feature = { point: m.vec(0, 0.5, 0), kind: 'feature' };
  assert.equal(solver.solve(ray, []), null);
  assert.equal(solver.solve(ray, [feature]).source, 'feature');
  assert.equal(solver.solve(ray, [feature, { point: m.vec(0, 0.4, 0), kind: 'plane' }]).source, 'plane');
  const extended = solver.solve(ray, []);
  assert.equal(extended.source, 'extended');
  near(extended.point.y, 0.4);
  assert.equal(new m.AimSolver().solve(ray, [{ point: m.vec(0, -7, 0), kind: 'plane' }]), null);
});

test('the height guide returns the closest point on the pole', () => {
  const ray = m.makeRay(m.vec(0, 1, 2), m.vec(0, 0, -1));
  near(m.closestPointOnVerticalLine(ray, m.vec(0, 0, 0)).y, 1);
  assert.equal(m.closestPointOnVerticalLine(m.makeRay(m.vec(0, 2, 0), m.vec(0, -1, 0)), m.vec(0, 0, 0)), null);
});

test('grazing rays never hit a plane', () => {
  assert.equal(m.intersectHorizontalPlane(m.makeRay(m.vec(0, 1, 0), m.vec(1, -0.01, 0)), 0), null);
});

test('formats match MeasureFormatter', () => {
  assert.equal(m.formatLength(1.6002, 'ft'), '5′ 3.0″');
  assert.equal(m.formatLength(0.3043, 'ft'), '1′ 0.0″');
  assert.equal(m.formatLength(1, 'in'), '39.4 in');
  assert.equal(m.formatArea(10, 'm'), '10.00 m²');
  assert.equal(m.formatArea(0.005, 'cm'), '50 cm²');
  assert.equal(m.formatArea(10, 'ft'), '107.6 ft²');
});

test('projection puts the camera target in the centre and hides points behind', () => {
  const eye = m.vec(1, 2, 3);
  const vp = m.multiply(m.perspective(0.8, 1.5, 0.05, 50), m.lookAt(eye, m.vec(0, 0, 0)));
  const p = m.project(vp, 300, 200, m.vec(0, 0, 0));
  near(p.x, 150, 0.01);
  near(p.y, 100, 0.01);
  assert.equal(m.project(vp, 300, 200, m.vec(2, 4, 6)), null);
});

test('scene surfaces sit at their stated heights', () => {
  near(hitTest(down(0.4, 0.1))[0].point.y, 0.75);
  near(hitTest(down(1.12, 0.05))[0].point.y, 0.35);
  near(hitTest(down(-0.2, 0.05))[0].point.y, 0.766);
  near(hitTest(down(3, 3))[0].point.y, 0);
});

test('worked examples measure the sizes listed on the page', () => {
  const size = (name) => TRUE_SIZES.find((s) => s.name === name).value;
  near(m.readoutOf(pinAll('distance', EXAMPLES.distance)).total, size('Desk edge'));
  near(m.readoutOf(pinAll('area', EXAMPLES.area)).area, size('Rug'));
  near(m.readoutOf(pinAll('height', EXAMPLES.height)).height, size('Carton height'));
  assert.equal(CORNERS.length, 4 * 4 + 8);
});
