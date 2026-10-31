// Ice lattice — looking down into old blue ice: a lattice of cut six-sided crystals over a second,
// deeper one seen bent through them, thin cracks of light crossing both. The crystals nearest the
// pointer wake and catch its light, a click sends a ring of light out through the lattice, a slow
// tide of brightness wanders over it all. From newm's "Glacier" look. Settings (values): speed,
// intensity, cellSize (how big the crystals are, 0.4..3), sparkle (the glints, 0: none). Colours:
// colors[0] glacier blue, colors[1] pale blue, colors[2] frost, colors[3] the deep. Each pixel
// looks up two cells and a few noises, every loop has a fixed length: it costs little.

float hash12(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1.0, 0.0)), u.x), mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), u.x), u.y);
}

vec3 tone(int i, vec3 fallback) { return colorCount > i ? colors[i].rgb : fallback; }

// The six-sided cell at p (each 1 wide): the place in it, its middle, its number (whole numbers:
// its middle worked out from the pixel differs a little from pixel to pixel, no good for a hash).
vec2 cellAt(vec2 p, out vec2 middle, out vec2 id) {
    const vec2 s = vec2(1.0, 1.7320508);
    vec2 a = mod(p, s) - s * 0.5;
    vec2 b = mod(p - s * 0.5, s) - s * 0.5;
    vec2 g = dot(a, a) < dot(b, b) ? a : b;
    middle = p - g;
    id = floor(middle / (s * 0.5) + 0.5);
    return g;
}

// In a cell: which side's slope g is on (out: towards that side), how far out (0.5: the cell's
// edge), and how far from the ridge to the next slope.
float sideOf(vec2 g, out vec2 side, out float ridge) {
    const vec2 e1 = vec2(0.5, 0.8660254);
    const vec2 e2 = vec2(-0.5, 0.8660254);
    vec3 d = vec3(g.x, dot(g, e1), dot(g, e2));
    vec3 m = abs(d);
    float top = max(m.x, max(m.y, m.z));
    float low = min(m.x, min(m.y, m.z));
    ridge = top - (m.x + m.y + m.z - top - low);
    if (m.x >= top) side = vec2(sign(d.x), 0.0);
    else if (m.y >= top) side = e1 * sign(d.y);
    else side = e2 * sign(d.z);
    return top;
}

// How awake a crystal is whose middle (in screen units) is at c: near the pointer, in a passing
// ring from a click, under the slow tide.
float waking(vec2 c, vec2 hand, float handOn, float aspect, float t) {
    vec2 toHand = c - hand;
    float w = handOn * exp(-dot(toHand, toHand) * 34.0) * (1.0 + 0.9 * clamp(length(pointerVelocity) * 2.0, 0.0, 1.0));
    for (int i = 0; i < 8; i++) {
        if (i >= clickCount) break;
        float age = time - clicks[i].z;
        if (age < 0.0 || age > 2.4) continue;
        vec2 k = (clicks[i].xy - 0.5) * vec2(aspect, 1.0);
        float ring = (length(c - k) - age * 0.55) * 11.0;
        w += exp(-ring * ring) * (1.0 - age / 2.4) * 1.3;
    }
    return w;
}

vec4 wallpaper(vec2 at) {
    vec3 blue = tone(0, vec3(0.322, 0.467, 0.765));
    vec3 pale = tone(1, vec3(0.494, 0.729, 0.894));
    vec3 frost = tone(2, vec3(0.871, 0.933, 0.984));
    vec3 deep = tone(3, vec3(0.024, 0.043, 0.094));
    float t = time * speed;
    float aspect = size.x / max(size.y, 1.0);
    vec2 p = (at - 0.5) * vec2(aspect, 1.0);
    float handOn = pointer.x >= 0.0 ? 1.0 : 0.0;
    vec2 hand = handOn > 0.0 ? (pointer - 0.5) * vec2(aspect, 1.0) : vec2(0.0);

    float scale = 10.5 / clamp(cellSize, 0.4, 3.0);
    // The whole sheet of ice drifts, and leans a hair away from the pointer: depth.
    vec2 q = p * scale + vec2(t * 0.012, -t * 0.007) - hand * 0.12;

    vec2 middle, id;
    vec2 g = cellAt(q, middle, id);
    vec2 side;
    float ridge;
    float out_ = sideOf(g, side, ridge);
    float h = hash12(id + 7.0);
    float h2 = fract(h * 37.7);
    float h3 = fract(h * 91.3);

    vec2 centre = (middle - vec2(t * 0.012, -t * 0.007) + hand * 0.12) / scale;
    float awake = waking(centre, hand, handOn, aspect, t);
    // A slow tide: whole regions of crystals brighter, then dimmer.
    float tide = noise(centre * 1.9 + vec2(t * 0.022, -t * 0.015));
    tide = 0.35 * tide + 0.65 * tide * noise(centre * 4.1 - vec2(t * 0.017, 0.0));
    // The light is strongest high to the left, the far corner sinks into the deep.
    float slant = smoothstep(1.25, -0.55, dot(p, vec2(0.62, 0.78)) * 1.3 + 0.2);

    // The cut: a flat table in the middle, six slopes round it.
    float table = 0.10 + 0.20 * h2;
    float onSlope = smoothstep(table - 0.006, table + 0.006, out_);
    vec2 tilt = (vec2(h, h3) - 0.5) * 0.34;
    float steep = 0.55 + 0.45 * h3 + 0.5 * clamp(awake, 0.0, 1.0);
    vec3 n = normalize(vec3(tilt + side * steep * onSlope, 1.0));

    // The deeper lattice, seen bent through this crystal's face.
    vec2 under = (p + n.xy * 0.045) * scale * 0.47 + vec2(13.0 - t * 0.006, 5.0 + t * 0.004) + hand * 0.05;
    vec2 midU, idU;
    vec2 gU = cellAt(under, midU, idU);
    vec2 sideU;
    float ridgeU;
    float outU = sideOf(gU, sideU, ridgeU);
    float hU = hash12(idU + 31.0);
    vec3 below = mix(deep * 1.5, blue * 0.36, hU * hU * (0.3 + 0.7 * slant));
    below += pale * 0.20 * smoothstep(0.462, 0.5, outU) * (0.25 + 0.75 * slant);
    below *= 0.8 + 0.4 * dot(sideU, vec2(-0.6, -0.8)) * smoothstep(0.05, 0.3, outU);

    // This crystal: clear ice showing what is below, some cloudier, whiter.
    // Fine frost in the ice, its grain running along each slope.
    vec2 along = vec2(-side.y, side.x);
    float frostGrain = noise(vec2(dot(g, along) * 15.0, dot(g, side) * 4.0) + id * 3.1);
    float cloud = smoothstep(0.55, 1.0, h2) * 0.55 + 0.45 * tide * tide;
    vec3 body = mix(below, mix(blue, pale, h * h * 0.8) * (0.30 + 0.46 * tide), 0.18 + 0.44 * cloud);
    body *= 0.88 + 0.30 * frostGrain;
    body *= 0.30 + 0.72 * slant;

    // Light: a cold key high to the left, the pointer's own, close over the ice.
    const vec3 key = vec3(-0.5252, -0.6565, 0.5416);
    const vec3 half_ = vec3(-0.2862, -0.3578, 0.8889);
    float nk = max(dot(n, key), 0.0);
    float nh = max(dot(n, half_), 0.0);
    nh *= nh;
    nh *= nh;
    float nh16 = nh * nh;
    float nh64 = nh16 * nh16;
    vec3 color = body * (0.62 + 0.80 * nk);
    color += pale * (nh16 * 0.16 + nh64 * 0.40) * (0.3 + 0.7 * slant) * (0.4 + 1.1 * tide) * intensity;

    if (handOn > 0.0) {
        vec3 toLamp = vec3(hand - p, 0.34);
        float far = dot(toLamp, toLamp);
        vec3 l = toLamp / sqrt(far);
        vec3 hl = normalize(l + vec3(0.0, 0.0, 1.0));
        float nl = max(dot(n, l), 0.0);
        float s = max(dot(n, hl), 0.0);
        s *= s;
        s *= s;
        s *= s;
        float fall = 1.0 / (1.0 + far * 13.0);
        color += (blue * 0.55 * nl + mix(pale, frost, 0.5) * (s * 0.75 + s * s * s * 1.0)) * fall * intensity;
    }

    // What is awake lights up from within, strongest in its table.
    color += mix(blue, pale, 0.45 + 0.45 * h) * awake * (0.20 + (1.0 - onSlope) * (0.08 + 0.22 * smoothstep(table, 0.0, out_)) + 0.22 * nk) * (0.8 + 0.4 * frostGrain) * intensity;

    // The ridges between slopes and tables, thin and bright; a dark groove between the crystals.
    float aa = max(fwidth(q.x) + fwidth(q.y), 1e-4);
    float ridgeLine = (1.0 - smoothstep(0.0, aa * 1.2, ridge)) * smoothstep(table, table + 0.03, out_);
    float tableLine = 1.0 - smoothstep(0.0, aa * 1.3, abs(out_ - table));
    float lit = (0.18 + 0.55 * slant * (0.4 + tide) + 0.9 * clamp(awake, 0.0, 1.0)) * intensity;
    color += mix(pale, frost, 0.3) * (ridgeLine * 0.20 + tableLine * 0.26) * lit;
    float groove = smoothstep(0.5 - aa * 1.5, 0.5, out_);
    // Here and there the ice has grown together: the groove all but gone.
    float grown = noise(centre * 3.3 + 11.0);
    color = mix(color, deep * 0.7, groove * mix(0.82, 0.18, smoothstep(0.42, 0.68, grown)));
    color += pale * smoothstep(0.5 - aa * 4.5, 0.5 - aa * 1.5, out_) * (1.0 - groove) * 0.11 * lit;

    // Cracks of light: some edges between crystals are lit, slowly, and paths of them wander on.
    // (An edge has the same number seen from both its crystals.)
    vec2 edge = id * 2.0 + floor(side / vec2(0.5, 0.8660254) + 0.5);
    float eh = hash12(edge + 3.0);
    float river = abs(noise(edge * vec2(0.0675, 0.117) + vec2(t * 0.006, 7.0)) - 0.5);
    float crack = (1.0 - smoothstep(0.022, 0.05, river)) * step(0.12, eh) * (0.55 + 0.45 * sin(t * 0.17 + eh * 40.0));
    float edgeGlow = smoothstep(0.5 - aa * 3.5, 0.5 - aa * 0.3, out_);
    color += mix(pale, frost, 0.35) * crack * (edgeGlow * 1.05 + smoothstep(0.30, 0.5, out_) * smoothstep(0.30, 0.5, out_) * 0.20) * (0.4 + 0.7 * slant) * intensity;

    // Cold mist over the ice, thicker high up to the left: the lattice sinks into it.
    float mist = noise(p * 1.25 + vec2(t * 0.008, 2.0)) * 0.65 + noise(p * 2.9 - vec2(t * 0.011, 5.0)) * 0.35;
    color += mix(blue, pale, 0.45) * 0.17 * smoothstep(0.35, 0.85, mist) * (0.25 + 0.75 * slant) * intensity;

    // Glints: a corner of some crystals catches the light now and then.
    if (sparkle > 0.0) {
        float beat = fract(h3 * 11.0 + t * (0.035 + 0.05 * h));
        float flash = smoothstep(0.0, 0.03, beat) * (1.0 - smoothstep(0.03, 0.13, beat));
        vec2 star = g - (vec2(h, h2) - 0.5) * 0.5;
        float d2 = dot(star, star);
        color += frost * flash * sparkle * (exp(-d2 * 1600.0) * 1.3 + exp(-abs(star.x * star.y) * 3800.0 - d2 * 95.0) * 0.5) * (0.25 + 0.75 * slant) * intensity;
    }

    // Colder, clearer blues.
    float grey = dot(color, vec3(0.3, 0.55, 0.15));
    color = max(mix(vec3(grey), color, 1.38) * vec3(0.92, 0.98, 1.1), 0.0);
    // A soft shoulder for the brightest light; the corners sink; a little grain against banding.
    color = color / (1.0 + 0.32 * color);
    color *= 1.0 - 0.9 * dot(at - 0.5, at - 0.5);
    color += (hash12(at * size + fract(t) * 91.0) - 0.5) / 255.0;
    return vec4(color, 1.0);
}
