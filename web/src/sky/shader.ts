export const VERTEX = `#version 300 es
void main() {
  // One triangle that covers the whole canvas.
  gl_Position = vec4(vec2(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0), 0.0, 1.0);
}`;

// The whole sky in one pass, back to front. Positions and sizes are in design units, see model.ts.
export const FRAGMENT = `#version 300 es
precision highp float;

// How the land of a theme or a place is put together. See renderer.ts.
struct Scene {
  vec4 coat0, coat1, coat2;  // colour and strength of the three masks, back to front
  vec4 box;                  // x, y, width and height of what stands in front
  vec4 how;                  // 1 painted or 2 a picture in front, near hill, when the third mask comes, picture behind
  vec2 soft;                 // whether a picture melts away at its top and at its sides
};

uniform vec2 canvas;       // its size in pixels
uniform float scale;       // pixels per unit
uniform vec2 origin;       // the unit at the top left
uniform vec2 landArea;     // top and height of the masks
uniform float seconds;
uniform vec3 top, low, land, hillColor, dotColor;
uniform float stars, night, isDay, showPath;
uniform vec4 sunDay;       // noon, rise and set as x, and the wave's cycles per unit
uniform vec2 wave;         // the sun's height is wave.x + wave.y * cos(...)
uniform vec2 sun;
uniform vec3 ghost;        // position, opacity
uniform vec4 moon;         // position, opacity, share lit
uniform vec4 moonTurn;     // cos and sin of its lit side, then of its face
uniform vec2 moonScale;
uniform float moonPhase;   // cos of its angle from the sun
uniform vec3 moonLit, moonSpot;
uniform float spark;       // 0 to 1 over the flight, or negative
uniform float fade;        // how far the new scene has come in
uniform Scene scene, old;
uniform sampler2D sceneBack, sceneFront, oldBack, oldFront, hills;
uniform highp sampler2D lengths;  // of the sun's path up to each x between rise and set

out vec4 color;

const vec3 GOLD = vec3(1.0, 0.824, 0.369);
const float TAU = 6.2831853;

float hash(vec2 p) {
  vec3 q = fract(vec3(p.xyx) * 0.1031);
  q += dot(q, q.yzx + 33.33);
  return fract((q.x + q.y) * q.z);
}

// How much of the pixel lies inside an edge. d is the distance to it, negative inside.
float inside(float d) { return clamp(0.5 - d * scale, 0.0, 1.0); }

// Turns by an angle given as its cos and sin.
vec2 turn(vec2 p, vec2 a) { return vec2(p.x * a.x + p.y * a.y, p.y * a.x - p.x * a.y); }

void paint(vec3 with, float amount) { color.rgb = mix(color.rgb, with, amount); }

// Distance to the lit part of the moon. p is from its middle.
float litEdge(vec2 p) {
  p = turn(p, moonTurn.xy);
  float s = sqrt(max(441.0 - p.y * p.y, 1.0));
  float slope = moonPhase * p.y / s;
  return max(length(p) - 21.0, (moonPhase * s - p.x) / sqrt(1.0 + slope * slope));
}

float crater(vec2 p, vec2 at, float r) { return inside(distance(p, at) - r); }

void drawMoon(vec2 p) {
  vec2 q = p / moonScale;
  if (dot(q, q) > 500.0) return;
  float lit = inside(litEdge(q));
  if (lit <= 0.0) return;
  vec2 f = turn(q, moonTurn.zw);
  float spots = crater(f, vec2(-6.0, -7.0), 4.6) + crater(f, vec2(4.5, -9.5), 2.6) + crater(f, vec2(6.5, 2.5), 5.2)
    + crater(f, vec2(-5.0, 7.5), 3.4) + crater(f, vec2(-12.5, 1.5), 2.0) + crater(f, vec2(4.0, 13.0), 2.0);
  paint(mix(moonLit, moonSpot, min(spots, 1.0)), lit * moon.z);
}

float easeOut(float k) { return 1.0 - pow(1.0 - k, 1.7); }

void drawSparks(vec2 p) {
  if (spark < 0.0 || dot(p, p) > 5000.0) return;
  bool rising = spark < 0.35;
  float k = easeOut(rising ? spark / 0.35 : (spark - 0.35) / 0.65);
  float y = rising ? 12.0 - 16.0 * k : -4.0 - 12.0 * k;
  float size = max(rising ? k : 1.0 - k, 0.001);
  float angles[7] = float[7](12.0, 58.0, 101.0, 150.0, 204.0, 252.0, 310.0);
  float sizes[3] = float[3](1.0, 0.65, 0.85);
  for (int i = 0; i < 7; i++) {
    float a = angles[i] / 360.0 * TAU;
    vec2 q = turn(p, vec2(cos(a), sin(a)));
    q.y += 34.0 + float(i % 3) * 5.0;
    float s = sizes[i % 3];
    q = abs(vec2(q.x, q.y - y * s)) / (s * size);
    if (q.x > q.y) q = q.yx;
    // One side of a four pointed star.
    float d = dot(q - vec2(0.0, 5.5), vec2(0.9553, 0.2957)) * s * size;
    paint(vec3(1.0, 0.914, 0.659), inside(d) * night * size * moon.z);
  }
}

// Lays what stands in front over a colour. It is dimmed at night, as the rest of the land is.
vec3 stand(vec3 under, Scene it, vec4 texel, vec2 at) {
  if (it.how.x < 0.5) return under;
  vec2 edge = min(at, 1.0 - at) * it.box.zw;
  float a = clamp(min(edge.x, edge.y) * scale + 0.5, 0.0, 1.0);
  if (it.how.x < 1.5) {
    float dim = 0.1 + 0.5 * night;
    texel.rgb = mix(texel.rgb, land * texel.a, dim);
  } else {
    a *= mix(1.0, clamp(at.y / 0.45, 0.0, 1.0), it.soft.x);
    a *= mix(1.0, clamp(min(at.x, 1.0 - at.x) / 0.12, 0.0, 1.0), it.soft.y);
    texel.rgb *= 1.0 - 0.5 * night;
    texel.rgb = mix(vec3(dot(texel.rgb, vec3(0.2126, 0.7152, 0.0722))), texel.rgb, 1.0 - 0.25 * night);
  }
  return under * (1.0 - texel.a * a) + texel.rgb * a;
}

vec3 build(vec3 c, Scene it, vec3 back, vec4 front, vec2 at, vec4 near, float y) {
  c = mix(c, it.coat0.rgb, back.r * it.coat0.a);
  c = mix(c, it.coat1.rgb, back.g * it.coat1.a);
  if (it.how.z < 0.5) c = mix(c, it.coat2.rgb, back.b * it.coat2.a);
  if (it.how.w > 0.5) c = stand(c, it, front, at);
  c = mix(c, hillColor, near.r * it.how.y);
  c = mix(c, land, y > 323.0 ? 1.0 : near.g);
  if (it.how.z > 0.5 && it.how.z < 1.5) c = mix(c, it.coat2.rgb, back.b * it.coat2.a);
  if (it.how.w < 0.5) {
    c = stand(c, it, front, at);
    // The ground comes back over the foot of a picture, so that the words on it can be read.
    if (it.how.x > 1.5) {
      float k = clamp((y - 316.0) / 140.0, 0.0, 1.0);
      c = mix(c, land, k < 0.24 ? k / 0.24 * 0.66 : 0.66 + (k - 0.24) / 0.76 * 0.14);
    }
  }
  if (it.how.z > 1.5) c = mix(c, it.coat2.rgb, back.b * it.coat2.a);
  return c;
}

float curve(float x) {
  float h = wave.x + wave.y * cos((x - sunDay.x) * sunDay.w);
  return h > 0.0 ? 322.0 - h : 322.0 + 40.0 * tanh(-h / 40.0);
}

void drawPath(vec2 p) {
  float slope = (curve(p.x + 0.5) - curve(p.x - 0.5));
  float along = 1.0 / sqrt(1.0 + slope * slope);
  float off = (p.y - curve(p.x)) * along;
  if (abs(off) > 4.0) return;
  float rise = sunDay.y, set = sunDay.z;
  if (p.x < rise || p.x > set) {
    paint(vec3(1.0), 0.3 * inside(abs(off) - 0.75));
    return;
  }
  // The path passes behind the lit part of the moon, with a little air round it.
  float hidden = clamp((moon.z - 0.35) / 0.3, 0.0, 1.0) * inside(litEdge(p - moon.xy) - 3.5);
  float at = (p.x - rise) / (set - rise) * 511.0;
  float from = texelFetch(lengths, ivec2(int(at), 0), 0).r;
  float to = texelFetch(lengths, ivec2(min(int(at) + 1, 511), 0), 0).r;
  float s = mix(from, to, fract(at)) + off * slope;
  float gap = s - 7.1 * floor(s / 7.1 + 0.5);
  paint(dotColor, (1.0 - 0.68 * night) * inside(length(vec2(gap, off)) - 1.5) * (1.0 - hidden));
  if (p.x < sun.x) paint(GOLD, (1.0 - 0.75 * night) * inside(abs(off) - 1.5) * (1.0 - hidden));
}

// The sun, its path and the horizon it rises from.
void drawSun(vec2 p) {
  drawPath(p);
  paint(vec3(1.0), inside(min(distance(p, vec2(sunDay.y, 322.0)), distance(p, vec2(sunDay.z, 322.0))) - 4.0));

  // Where the sun is right now, while another time is shown: a dashed ring.
  if (ghost.z > 0.0) {
    vec2 q = p - ghost.xy;
    float r = length(q);
    paint(vec3(1.0), 0.22 * ghost.z * inside(r - 9.0));
    float dash = abs(fract(atan(q.y, q.x) / TAU * 8.0) - 0.5) - 0.25;
    paint(vec3(1.0), ghost.z * inside(abs(r - 9.0) - 1.0) * inside(dash * 7.07));
  }

  float r = distance(p, sun);
  if (isDay > 0.5) {
    paint(GOLD, 0.28 * inside(r - 22.0 * (1.09 - 0.09 * cos(seconds * TAU / 5.0))));
    paint(vec3(1.0, 0.788, 0.235), inside(r - 13.0));
    paint(vec3(1.0, 0.953, 0.788), inside(abs(r - 13.0) - 1.0));
  } else {
    paint(land, inside(r - 9.0));
    paint(GOLD, inside(abs(r - 9.0) - 1.25));
  }
}

void main() {
  vec2 pixel = vec2(gl_FragCoord.x, canvas.y - gl_FragCoord.y);
  vec2 p = pixel / scale + origin;
  vec2 toMoon = p - moon.xy;

  color = vec4(mix(top, low, clamp((p.y / 324.0 - 0.3) / 0.7, 0.0, 1.0)), 1.0);

  // At most one star in each cell of 40 units.
  if (stars > 0.0 && p.y < 252.0) {
    vec2 cell = floor(p / 40.0);
    float a = hash(cell), b = hash(cell + 19.19);
    vec2 star = (cell + 0.06 + 0.88 * vec2(a, b)) * 40.0;
    if (star.y <= 250.0 && !(moon.z > 0.3 && distance(star, moon.xy) < 24.0)) {
      float twinkle = 0.72 + 0.28 * sin(seconds * (0.8 + 1.6 * a) + TAU * b);
      paint(vec3(1.0), inside(distance(p, star) - 0.5 - 0.9 * hash(cell + 47.47)) * stars * twinkle);
    }
  }

  if (moon.z > 0.02) {
    drawSparks(toMoon);
    drawMoon(toMoon);
  }

  vec2 uv = vec2(pixel.x / canvas.x, (p.y - landArea.x) / landArea.y);
  // Below the masks lies only ground, and above them only sky.
  float masked = uv.y > 0.0 && uv.y < 1.0 ? 1.0 : 0.0;
  vec4 near = texture(hills, uv) * masked;
  vec2 at = (p - scene.box.xy) / scene.box.zw;
  vec3 built = build(color.rgb, scene, texture(sceneBack, uv).rgb * masked, texture(sceneFront, at), at, near, p.y);
  if (fade < 1.0) {
    vec2 oldAt = (p - old.box.xy) / old.box.zw;
    vec3 before = build(color.rgb, old, texture(oldBack, uv).rgb * masked, texture(oldFront, oldAt), oldAt, near, p.y);
    built = mix(before, built, fade);
  }
  color.rgb = built;

  float glow = length(toMoon) / 84.0;
  if (glow < 1.0) {
    float light = glow < 0.5 ? mix(0.38, 0.16, max(glow - 0.2, 0.0) / 0.3) : mix(0.16, 0.0, (glow - 0.5) / 0.5);
    paint(vec3(1.0, 0.945, 0.769), light * moon.z * moon.w * night);
  }

  if (showPath > 0.5) drawSun(p);

  // A little noise, so that the gradient does not band.
  color.rgb += (fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
}`;
