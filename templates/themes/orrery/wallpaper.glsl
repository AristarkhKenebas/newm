// Orrery: a night sky different at each start. Its seed chooses the nebulae and the stars here,
// and newm's "orbits" parts choose planets, rings, moons, a satellite now and then.
//
// All of it is drawn once and kept (one picture of the screen); then only small things are worked
// out, each over its own few pixels (Caulis's MovingParts). So nothing below ever reads `time`.
//   movingPart -1: the still sky.    0: a star twinkling.    1: a planet (kept, then only moved).
//   2: a moon (kept).    3: a meteor.    4: a satellite.    5: a cloud of glowing dust (kept, small, soft).
// colors: 0 the deep, 1 violet's dark, 2 teal's dark, 3 violet, 4 teal, 5 the warm one, 6 rose, 7 star white.
// Settings (values): intensity (how bright, all of it), nebula (how much cloud), stars (how many).

float hash12(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec2 hash22(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.xx + q.yz) * q.zy);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1.0, 0.0)), u.x), mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p, int octaves) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < octaves; i++) {
        v += a * noise(p);
        p = mat2(1.62, 1.18, -1.18, 1.62) * p + 11.3;
        a *= 0.5;
    }
    return v;
}

vec3 starColor(float k) {
    vec3 c = mix(colors[7].rgb, colors[3].rgb, smoothstep(0.55, 0.85, k));
    return mix(c, colors[5].rgb, smoothstep(0.0, 0.35, 0.35 - k));
}

// One depth of stars: one in a cell, some cells empty, brighter ones rarer. Fixed cost per pixel.
vec3 starLayer(vec2 p, float cells, float fill, float strength, vec2 shift) {
    vec2 q = p * cells + shift;
    vec2 cell = floor(q);
    vec3 sum = vec3(0.0);
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 c = cell + vec2(float(x), float(y));
        float h = hash12(c + 7.1);
        if (h > fill) continue;
        vec2 at2 = c + 0.1 + 0.8 * hash22(c);
        float d = length(q - at2) * size.y / cells;
        float bright = pow(hash12(c + 31.7), 7.0);
        float radius = 0.65 + 1.5 * bright;
        sum += starColor(hash12(c + 3.3)) * exp(-d * d / (radius * radius)) * (0.22 + 1.1 * bright) * strength;
    }
    return sum;
}

vec3 stillSky(vec2 at) {
    float aspect = size.x / max(size.y, 1.0);
    vec2 p = vec2(at.x * aspect, at.y);
    vec2 shift = vec2(fract(seed * 7.13), fract(seed * 13.7)) * 90.0;
    // The deep, a little lighter along a slanted band: the galaxy seen from inside.
    float angle = seed * 6.2831853;
    vec2 dir = vec2(cos(angle), sin(angle));
    float band = exp(-pow(dot(p - vec2(aspect * 0.5, 0.5), vec2(-dir.y, dir.x)) * 2.2, 2.0));
    vec3 c = colors[0].rgb * (0.9 + 0.5 * band);
    // Nebulae: two colours of slow clouds, bent by a third.
    vec2 warp = vec2(fbm(p * 1.3 + shift, 4), fbm(p * 1.3 + shift + 5.2, 4));
    float a = fbm(p * 1.7 + 2.4 * warp + shift.yx, 6);
    float b = fbm(p * 2.3 - 1.9 * warp + shift * 0.7 + 3.1, 6);
    float dust = fbm(p * 5.0 + warp * 3.0 + shift, 5);
    float first = smoothstep(0.42, 0.78, a) * (0.45 + 0.55 * band);
    float second = smoothstep(0.46, 0.80, b) * (0.35 + 0.65 * band);
    c += colors[1].rgb * first * 0.64 * nebula;
    c += colors[2].rgb * second * 0.46 * nebula;
    c += colors[3].rgb * pow(first, 3.0) * 0.09 * nebula;
    c += colors[6].rgb * pow(first, 5.0) * 0.07 * nebula;
    c += colors[5].rgb * pow(first * second, 1.5) * 0.12 * nebula;
    // Dark lanes through them.
    c *= 1.0 - 0.45 * smoothstep(0.50, 0.72, dust) * (first + second);
    // Stars at three depths: many faint ones, fewer, a few near. Clouds hide the far ones a little.
    float veil = 1.0 - 0.5 * (first + second) * nebula;
    c += starLayer(p, 170.0, 0.42 * stars, 0.20 * veil, shift);
    c += starLayer(p, 72.0, 0.24 * stars, 0.40 * (0.6 + 0.4 * veil), shift * 1.7 + 4.0);
    c += starLayer(p, 24.0, 0.20 * stars, 0.80, shift * 0.6 + 9.0);
    // Darker to the corners.
    vec2 v = at - 0.5;
    c *= 1.0 - 0.55 * dot(v, v);
    return c;
}

// --- planets: `at` over a small picture of their own, drawn once ------------------------------------

// Noise on the sphere itself: no seam as it turns.
float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(hash13(i), hash13(i + vec3(1, 0, 0)), u.x), mix(hash13(i + vec3(0, 1, 0)), hash13(i + vec3(1, 1, 0)), u.x), u.y),
        mix(mix(hash13(i + vec3(0, 0, 1)), hash13(i + vec3(1, 0, 1)), u.x), mix(hash13(i + vec3(0, 1, 1)), hash13(i + vec3(1, 1, 1)), u.x), u.y),
        u.z);
}

float fbm3(vec3 p, int octaves) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < octaves; i++) {
        v += a * noise3(p);
        p = p.zxy * 2.03 + 7.1;
        a *= 0.5;
    }
    return v;
}

// A round soft mix of the look's colours by a number 0..1.
vec3 tone(float k) {
    k = fract(k) * 4.0;
    if (k < 1.0) return mix(colors[3].rgb, colors[4].rgb, k);
    if (k < 2.0) return mix(colors[4].rgb, colors[5].rgb, k - 1.0);
    if (k < 3.0) return mix(colors[5].rgb, colors[6].rgb, k - 2.0);
    return mix(colors[6].rgb, colors[3].rgb, k - 3.0);
}

// movingData: kind (0 stone, 1 bands, 2 ice; its fraction: half how bright), its colour, a second colour, its own number.
// movingMore: the disc's radius in the picture, the rings' tilt (0: none), where the light comes from (radians), how far it has turned (radians).
vec4 planet(vec2 at) {
    // (`at` over its own picture when kept, else over the whole sky: its box says where.)
    vec2 own = movingKept ? at : (at - movingBox.xy) / movingBox.zw;
    vec2 p = (own - 0.5) / movingMore.x;
    float r = length(p);
    float tilt = movingMore.y;
    float number = movingData.w;
    float kind = floor(movingData.x);
    float bright = fract(movingData.x) * 2.0;
    vec3 base = tone(movingData.y);
    vec3 other = tone(movingData.z);
    vec3 light = normalize(vec3(cos(movingMore.z), sin(movingMore.z), 0.55));
    vec4 out4 = vec4(0.0);
    float px = 1.0 / (movingMore.x * size.y);
    // The body.
    if (r < 1.0 + 2.0 * px) {
        float z = sqrt(max(1.0 - r * r, 0.0));
        vec3 n = vec3(p, z);
        // Its surface, on the sphere: tilted once, turning on its axis.
        float s = sin(number * 6.0), k = cos(number * 6.0);
        vec3 q = vec3(k * n.x - s * n.y, s * n.x + k * n.y, n.z);
        float sa = sin(movingMore.w), ca = cos(movingMore.w);
        q = vec3(ca * q.x + sa * q.z, q.y, -sa * q.x + ca * q.z);
        vec3 seed3 = vec3(number * 40.0, number * 17.0, number * 29.0);
        // (Sharper the larger it is on the screen: small features where there are pixels for them.)
        int fine = movingMore.x * size.y > 90.0 ? 4 : 3;
        vec3 surface;
        if (kind < 0.5) {
            float a = fbm3(q * 2.3 + seed3, 4);
            float b = fbm3(q * 9.0 + seed3, fine);
            float c = fbm3(q * 24.0 - seed3, 2);
            surface = mix(base * 0.5, other * 0.85, smoothstep(0.40, 0.56, a + 0.22 * (b - 0.47)));
            surface *= 0.62 + 0.62 * b + 0.3 * (c - 0.37);
        } else if (kind < 1.5) {
            float w = fbm3(q * vec3(2.2, 5.0, 2.2) + seed3, fine);
            float t = q.y * (11.0 + 8.0 * fract(number * 3.1)) + 4.2 * w;
            float bands = 0.5 + 0.5 * sin(t);
            float fineBands = 0.5 + 0.5 * sin(t * 3.7 + 2.0 * w);
            surface = mix(base * 0.55, other * 0.92, smoothstep(0.2, 0.8, bands)) * (0.84 + 0.26 * fineBands);
        } else {
            float a = fbm3(q * 3.0 + seed3, 4);
            float b = fbm3(q * 13.0 + seed3, fine);
            surface = mix(colors[7].rgb * 0.5, base * 0.62, smoothstep(0.40, 0.56, a + 0.2 * (b - 0.47)));
            surface *= 0.8 + 0.42 * b;
            surface = mix(surface, colors[7].rgb * 0.68, smoothstep(0.74, 0.9, abs(q.y) + 0.12 * (b - 0.47)));
        }
        float lit = max(dot(n, light), 0.0);
        float terminator = smoothstep(-0.02, 0.5, dot(n, light));
        vec3 shade = surface * (0.035 + 0.92 * pow(lit, 0.85) * terminator);
        // A thin air along the lit edge.
        shade += mix(base, colors[7].rgb, 0.25) * pow(1.0 - z, 3.0) * terminator * 0.4;
        float edge = 1.0 - smoothstep(1.0 - 1.5 * px, 1.0 + 0.5 * px, r);
        out4 = vec4(shade * edge, edge);
    }
    // Soft haze round the disc on its lit side.
    float halo = exp(-max(r - 1.0, 0.0) * 13.0) * smoothstep(1.0, 1.02, r) * max(dot(normalize(p + 1e-5), light.xy), 0.0);
    out4 += vec4(base * halo * 0.28, 0.0) * (1.0 - out4.a);
    // Rings: an ellipse round it, in front below the middle, behind above it.
    if (abs(tilt) > 0.001) {
        float a = number * 2.0 - 1.0;
        vec2 t = mat2(cos(a * 0.45), -sin(a * 0.45), sin(a * 0.45), cos(a * 0.45)) * p;
        float e = length(vec2(t.x, t.y / tilt));
        float ring = smoothstep(1.32, 1.40, e) * (1.0 - smoothstep(2.0, 2.12, e));
        ring *= 0.5 + 0.5 * sin(e * 46.0 + number * 9.0) * 0.7 + 0.25 * noise(vec2(e * 70.0, number * 9.0));
        ring *= 1.0 - 0.75 * smoothstep(1.66, 1.70, e) * (1.0 - smoothstep(1.72, 1.78, e));
        float sun = 0.35 + 0.65 * max(dot(normalize(t + 1e-5), light.xy), 0.0);
        vec4 rc = vec4(mix(other, colors[7].rgb, 0.25) * sun, 1.0) * ring * 0.62;
        bool behind = t.y < 0.0 && r < 1.0;
        if (!behind) out4 = rc + out4 * (1.0 - rc.a);
    }
    return out4 * bright;
}

vec4 moon(vec2 at) {
    vec2 p = (at - 0.5) * 2.2;
    float r = length(p);
    float px = 2.2 / max(size.y, 1.0);
    float edge = 1.0 - smoothstep(1.0 - 1.5 * px, 1.0 + 0.5 * px, r);
    if (edge <= 0.0) return vec4(0.0);
    float z = sqrt(max(1.0 - r * r, 0.0));
    vec3 light = normalize(vec3(cos(movingData.y), sin(movingData.y), 0.5));
    float lit = max(dot(vec3(p, z), light), 0.0);
    float surface = 0.7 + 0.5 * fbm(p * 2.6 + movingData.x * 50.0, 4);
    vec3 c = mix(colors[7].rgb, tone(movingData.x), 0.45) * surface * (0.05 + 0.85 * lit) * movingData.z;
    return vec4(c * edge, edge);
}

// A cloud of glowing dust: small and soft, stretched over the screen, its light added.
vec4 dustCloud(vec2 at) {
    vec2 p = at - 0.5;
    float fall = smoothstep(0.5, 0.05, length(p));
    float n = fbm(at * 3.0 + movingData.x * 40.0, 5);
    float glow = fall * smoothstep(0.28, 0.75, n);
    return vec4(tone(movingData.y) * glow * 0.14, 0.0);
}

// --- small things: only their own pixels, each time they change -------------------------------------

vec4 twinkle(vec2 at) {
    vec2 box = movingBox.zw * vec2(size.x, size.y);
    vec2 p = (at - movingBox.xy - movingBox.zw * 0.5) * vec2(size.x, size.y);
    float d = length(p);
    float core = exp(-d * d / max(movingData.y * movingData.y, 0.2));
    // A small cross on the brighter ones.
    float flare = (exp(-abs(p.x) * 1.3) * exp(-p.y * p.y * 1.2) + exp(-abs(p.y) * 1.3) * exp(-p.x * p.x * 1.2)) * movingData.z;
    float edge = smoothstep(0.5 * min(box.x, box.y), 0.3 * min(box.x, box.y), d);
    return vec4(starColor(movingData.w) * (core + 0.45 * flare) * edge * movingData.x, 0.0);
}

vec4 meteor(vec2 at) {
    // movingData: the head (x, y, `at`), its way (a unit, in pixels), movingMore.x its length (of the height), .y how bright.
    vec2 q = at * size;
    vec2 head = movingData.xy * size;
    vec2 way = movingData.zw;
    float along = dot(head - q, way);
    float across = length(head - q - way * along);
    float len = movingMore.x * size.y;
    if (along < -3.0 || along > len) return vec4(0.0);
    float tail = 1.0 - clamp(along / len, 0.0, 1.0);
    float width = 0.6 + 1.1 * tail;
    float glow = exp(-across * across / (width * width)) * tail * tail;
    float head2 = exp(-dot(head - q, head - q) / 5.0);
    return vec4(mix(colors[4].rgb, colors[7].rgb, tail) * (glow + head2) * movingMore.y, 0.0);
}

vec4 satellite(vec2 at) {
    vec2 p = (at - movingBox.xy - movingBox.zw * 0.5) * size;
    float d = dot(p, p);
    return vec4(colors[7].rgb * exp(-d / 1.6) * movingData.x, 0.0);
}

vec4 wallpaper(vec2 at) {
    if (movingPart == 0) return twinkle(at) * intensity;
    if (movingPart == 1) return planet(at) * intensity;
    if (movingPart == 2) return moon(at) * intensity;
    if (movingPart == 3) return meteor(at) * intensity;
    if (movingPart == 4) return satellite(at) * intensity;
    if (movingPart == 5) return dustCloud(at) * intensity;
    return vec4(stillSky(at) * intensity, 1.0);
}
