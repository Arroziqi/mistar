/** A small WebGL2 renderer: boxes and cylinders, one sun with a soft shadow map. No libraries. */

import { vec, lookAt, multiply, normalized } from './measure.js';

const SHADOW = 2048;
const BACKGROUND = [0.79, 0.81, 0.8];
const SUN = normalized(vec(-0.55, 1.25, 0.7));

const VERTEX = `#version 300 es
in vec3 a_pos; in vec3 a_normal;
uniform mat4 u_model, u_vp, u_light; uniform vec3 u_size;
out vec3 v_world, v_normal, v_local, v_localNormal; out vec4 v_shadow;
void main() {
  v_local = a_pos * u_size;
  vec4 world = u_model * vec4(a_pos, 1.0);
  v_world = world.xyz;
  v_localNormal = a_normal;
  v_normal = normalize(transpose(inverse(mat3(u_model))) * a_normal);
  v_shadow = u_light * vec4(v_world + v_normal * 0.006, 1.0);
  gl_Position = u_vp * world;
}`;

const FRAGMENT = `#version 300 es
precision highp float; precision highp sampler2DShadow;
in vec3 v_world, v_normal, v_local, v_localNormal; in vec4 v_shadow;
uniform vec3 u_color, u_eye, u_sun, u_background, u_size; uniform int u_material;
uniform sampler2DShadow u_shadowMap;
out vec4 color;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
float line(float x, float width) { float w = fwidth(x) + 1e-5; return 1.0 - smoothstep(width, width + w, abs(x)); }

vec3 surface() {
  vec3 c = u_color;
  if (u_material == 1) {                       // concrete tiles, 60 cm
    vec2 t = v_world.xz / 0.6;
    float tone = hash(floor(t)) * 0.05 + noise(v_world.xz * 9.0) * 0.05 + noise(v_world.xz * 60.0) * 0.03;
    c += tone - 0.06;
    vec2 g = abs(fract(t) - 0.5) - 0.5;
    c *= 1.0 - 0.16 * max(line(g.x, 0.004), line(g.y, 0.004));
  } else if (u_material == 2) {                // oak
    float grain = noise(vec2(v_local.x * 2.5, v_local.z * 55.0)) * 0.6 + noise(vec2(v_local.x * 9.0, v_local.z * 190.0)) * 0.4;
    c *= 0.86 + grain * 0.24;
  } else if (u_material == 3) {                // woven rug with a border
    vec2 e = u_size.xz * 0.5 - abs(v_local.xz);
    float edge = min(e.x, e.y);
    float weave = 0.93 + 0.07 * sin(v_local.x * 420.0) * sin(v_local.z * 420.0) + noise(v_local.xz * 40.0) * 0.06;
    vec3 cream = vec3(0.86, 0.82, 0.72);
    c = mix(c, cream, line(edge - 0.1, 0.012));
    float dia = abs(fract(v_local.x / 0.4 + 0.5) - 0.5) + abs(fract(v_local.z / 0.4 + 0.25) - 0.5);
    if (edge > 0.14) c = mix(c, cream, line(dia - 0.27, 0.02) * 0.8);
    c *= weave;
  } else if (u_material == 4) {                // keyboard
    vec2 k = abs(fract(v_local.xz / vec2(0.0186, 0.02)) - 0.5);
    c += 0.12 * step(max(k.x, k.y), 0.4);
  } else if (u_material == 5) {                // laptop screen
    if (v_localNormal.z > 0.5 && max(abs(v_local.x) - 0.143, abs(v_local.y) - 0.094) < 0.0) {
      c = vec3(0.12, 0.14, 0.17);
      vec2 p = mat2(0.819, 0.574, -0.574, 0.819) * v_local.xy;
      if (abs(p.x) < 0.045 && abs(p.y) < 0.012) c = vec3(0.78, 0.96, 0.38);
    }
  } else if (u_material == 7) {                // cardboard with tape
    c *= 0.94 + 0.08 * noise(v_local.xy * vec2(8.0, 90.0));
    if (abs(v_local.z) < 0.03 && (v_localNormal.y > 0.5 || (abs(v_localNormal.x) > 0.5 && v_local.y > 0.09))) c = mix(c, vec3(0.88, 0.8, 0.62), 0.75);
  }
  return c;
}

float sunlight() {
  vec3 p = v_shadow.xyz * 0.5 + 0.5;
  if (max(abs(v_shadow.x), abs(v_shadow.y)) > 1.0) return 1.0;
  float angle = hash(gl_FragCoord.xy) * 6.283, sum = 0.0;
  for (int i = 0; i < 20; i++) {
    float r = sqrt((float(i) + 0.5) / 20.0) * 7.0 / ${SHADOW}.0, a = float(i) * 2.4 + angle;
    sum += texture(u_shadowMap, vec3(p.xy + vec2(cos(a), sin(a)) * r, p.z - 0.0012));
  }
  return sum / 20.0;
}

void main() {
  vec3 n = normalize(v_normal);
  float sun = max(dot(n, u_sun), 0.0) * sunlight();
  float sky = 0.5 + 0.5 * n.y;
  float ground = smoothstep(0.0, 0.25, v_world.y) * 0.12 + 0.88;
  vec3 light = vec3(1.0, 0.95, 0.86) * sun * 0.72 + mix(vec3(0.34, 0.33, 0.32), vec3(0.5, 0.54, 0.58), sky) * ground;
  vec3 c = surface() * light;
  if (u_material == 6) c = surface() * 1.02;
  float fog = smoothstep(3.0, 9.0, length(v_world.xz - vec2(0.0, 0.4)));
  color = vec4(mix(c, u_background, fog), 1.0);
}`;

const DEPTH_FRAGMENT = `#version 300 es
precision mediump float; void main() {}`;

function cubeMesh() {
  const out = [];
  for (const [axis, sign] of [[0, 1], [0, -1], [1, 1], [1, -1], [2, 1], [2, -1]]) {
    const n = [0, 0, 0];
    n[axis] = sign;
    const u = (axis + 1) % 3;
    const v = (axis + 2) % 3;
    const quad = [[-1, -1], [1, -1], [1, 1], [-1, -1], [1, 1], [-1, 1]];
    for (const [a, b] of sign > 0 ? quad : quad.reverse()) {
      const p = [0, 0, 0];
      p[axis] = sign * 0.5;
      p[u] = a * 0.5;
      p[v] = b * 0.5;
      out.push(...p, ...n);
    }
  }
  return new Float32Array(out);
}

function cylinderMesh(sides = 40) {
  const out = [];
  for (let i = 0; i < sides; i++) {
    const a = (i / sides) * Math.PI * 2;
    const b = ((i + 1) / sides) * Math.PI * 2;
    const A = [Math.cos(a) / 2, Math.sin(a) / 2];
    const B = [Math.cos(b) / 2, Math.sin(b) / 2];
    const side = (p, y) => [p[0], y, p[1], p[0] * 2, 0, p[1] * 2];
    out.push(...side(A, -0.5), ...side(A, 0.5), ...side(B, 0.5), ...side(A, -0.5), ...side(B, 0.5), ...side(B, -0.5));
    for (const y of [0.5, -0.5]) {
      const [P, Q] = y > 0 ? [B, A] : [A, B];
      out.push(0, y, 0, 0, y * 2, 0, P[0], y, P[1], 0, y * 2, 0, Q[0], y, Q[1], 0, y * 2, 0);
    }
  }
  return new Float32Array(out);
}

function modelMatrix({ center: c, size: s, tilt }) {
  const cos = Math.cos(tilt);
  const sin = Math.sin(tilt);
  return new Float32Array([
    s.x, 0, 0, 0, 0, cos * s.y, sin * s.y, 0, 0, -sin * s.z, cos * s.z, 0, c.x, c.y, c.z, 1,
  ]);
}

function orthographic(half, near, far) {
  const m = new Float32Array(16);
  m[0] = m[5] = 1 / half;
  m[10] = -2 / (far - near);
  m[14] = -(far + near) / (far - near);
  m[15] = 1;
  return m;
}

/** Returns { draw(viewProjection, eye) } or null when WebGL2 is missing. */
export function createRenderer(canvas, objects) {
  const gl = canvas.getContext('webgl2', { antialias: true, alpha: false });
  if (!gl) return null;

  const program = (fragment) => {
    const p = gl.createProgram();
    for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, fragment]]) {
      const shader = gl.createShader(type);
      gl.shaderSource(shader, source);
      gl.compileShader(shader);
      if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(shader));
      gl.attachShader(p, shader);
    }
    gl.bindAttribLocation(p, 0, 'a_pos');
    gl.bindAttribLocation(p, 1, 'a_normal');
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
    const cache = {};
    return { p, at: (name) => (cache[name] ??= gl.getUniformLocation(p, name)) };
  };

  const mesh = (data) => {
    const vao = gl.createVertexArray();
    gl.bindVertexArray(vao);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
    gl.enableVertexAttribArray(0);
    gl.enableVertexAttribArray(1);
    gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 24, 0);
    gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 24, 12);
    return { vao, count: data.length / 6 };
  };

  const main = program(FRAGMENT);
  const depth = program(DEPTH_FRAGMENT);
  const meshes = { box: mesh(cubeMesh()), cylinder: mesh(cylinderMesh()) };
  const items = objects.map((o) => ({ ...o, model: modelMatrix(o) }));
  const light = multiply(orthographic(2.6, 0.1, 9),
    lookAt(vec(SUN.x * 4, SUN.y * 4, SUN.z * 4 + 0.4), vec(0, 0, 0.4)));

  const drawAll = (prog, forShadow) => {
    for (const o of items) {
      if (forShadow && o.name === 'floor') continue;
      gl.uniformMatrix4fv(prog.at('u_model'), false, o.model);
      gl.uniform3f(prog.at('u_size'), o.size.x, o.size.y, o.size.z);
      if (!forShadow) {
        gl.uniform3fv(prog.at('u_color'), o.color);
        gl.uniform1i(prog.at('u_material'), o.material);
      }
      gl.bindVertexArray(meshes[o.shape].vao);
      gl.drawArrays(gl.TRIANGLES, 0, meshes[o.shape].count);
    }
  };

  // The room never moves, so its shadow map is drawn once.
  const map = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, map);
  gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT24, SHADOW, SHADOW);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE);
  const target = gl.createFramebuffer();
  gl.bindFramebuffer(gl.FRAMEBUFFER, target);
  gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, map, 0);
  gl.enable(gl.DEPTH_TEST);
  gl.viewport(0, 0, SHADOW, SHADOW);
  gl.clear(gl.DEPTH_BUFFER_BIT);
  gl.useProgram(depth.p);
  gl.uniformMatrix4fv(depth.at('u_vp'), false, light);
  gl.uniformMatrix4fv(depth.at('u_light'), false, light);
  drawAll(depth, true);
  gl.bindFramebuffer(gl.FRAMEBUFFER, null);

  return {
    draw(viewProjection, eye) {
      gl.viewport(0, 0, canvas.width, canvas.height);
      gl.clearColor(...BACKGROUND, 1);
      gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      gl.useProgram(main.p);
      gl.uniformMatrix4fv(main.at('u_vp'), false, viewProjection);
      gl.uniformMatrix4fv(main.at('u_light'), false, light);
      gl.uniform3f(main.at('u_eye'), eye.x, eye.y, eye.z);
      gl.uniform3f(main.at('u_sun'), SUN.x, SUN.y, SUN.z);
      gl.uniform3fv(main.at('u_background'), BACKGROUND);
      drawAll(main, false);
    },
  };
}
