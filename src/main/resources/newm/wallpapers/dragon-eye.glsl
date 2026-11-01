// Dragon eye — close up on the side of a dragon's head: heavy scaled lids, a brow ridge, a horn
// going back, the snout falling away to the left, and one iris watching the pointer.
// From newm's "Jadefire" look. Settings (values): speed, intensity, eyeSize (the eye's height
// on the screen, 0.2..0.9), blink (0: never). Colours: colors[0] jade, colors[1] amber, colors[2]
// ember, colors[3] the dark around it. Every loop here has a fixed length and only the eyeball,
// the horns and the wet rims pay for their detail where they show.
//
// With a moving area declared (Caulis's MovingArea: newm does it by default) all of it is drawn
// once and kept. So the time and the breath touch only what shows in the eye's opening; a blink
// pulls the skin nearby and fades out to nothing at the area's edge; everything else stands at its
// resting moment, and between blinks the pixels beyond the opening are not even worked out.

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

float fbm3(vec2 p) {
    float v = 0.5 * noise(p);
    v += 0.25 * noise(p * 2.03 + 1.7);
    v += 0.125 * noise(p * 4.1 + 9.2);
    return v / 0.875;
}

vec3 tone(int i, vec3 fallback) { return colorCount > i ? colors[i].rgb : fallback; }

// The iris, the pupil and the wet dark round them (the look of the eye itself).
vec3 eyeball(vec2 p, float t, float aspect, float breath, vec3 jade, vec3 amber, vec3 ember, vec3 dark, out float white) {
    // Where the pupil looks: towards the pointer, a little; at rest it drifts.
    vec2 look = vec2(sin(t * 0.13) * 0.06, cos(t * 0.11) * 0.03);
    if (pointer.x >= 0.0) {
        vec2 toPointer = (pointer - 0.5) * vec2(aspect, 1.0);
        look = toPointer / (length(toPointer) + 0.6) * 0.16;
    }
    vec2 q = p - look;
    float r = length(q);
    vec2 dir = q / max(r, 1e-4);
    float irisR = 0.47;
    float d = r / irisR;
    white = smoothstep(irisR, irisR + 0.02, r);

    // The eye's dark wet surface with fine red veins, lit by the iris.
    float veins = pow(1.0 - abs(noise(p * 5.0 + 3.0) * 2.0 - 1.0), 8.0);
    vec3 eye = dark * 2.2 + ember * (0.05 + 0.18 * veins) * smoothstep(1.0, 0.45, abs(p.x));
    eye += mix(ember, amber, 0.5) * 0.22 * exp(-max(r - irisR, 0.0) * 14.0) * (0.6 + 0.4 * noise(dir * 5.0 + t * 0.5)) * intensity;

    if (d < 1.05) {
        // The slit: a lens pointed at both ends, wider and narrower as it breathes; a quick pointer narrows it.
        float startle = clamp(length(pointerVelocity) * 1.5, 0.0, 1.0);
        float slitWidth = mix(0.022, 0.07, breath) * (1.0 - 0.55 * startle);
        float halfWidth = slitWidth * max(1.0 - pow(q.y / 0.44, 2.0), 0.0);
        float slit = abs(q.x) - halfWidth;
        float fromSlit = max(slit, 0.0) + max(abs(q.y) - 0.44, 0.0);

        // Fibres along the radius (a circle of noise: no seam), crypts, slowly turning.
        vec2 swirl = dir * (7.0 + r * 3.0);
        float fibres = fbm3(swirl + vec2(t * 0.03, 0.0));
        float fine = noise(dir * 38.0 + r * 4.0);
        float crypts = smoothstep(0.62, 0.82, noise(dir * 13.0 + r * 16.0 + 4.0));

        // Deep emerald at the rim, jade, melting into gold-amber round the slit.
        vec3 emerald = jade * vec3(0.18, 0.42, 0.40);
        vec3 iris = mix(jade * 0.95, emerald, smoothstep(0.35, 0.95, d));
        iris = mix(iris, amber * 1.15, clamp(exp(-fromSlit * 9.0) * (0.75 + 0.5 * fibres), 0.0, 1.0));
        iris *= (0.45 + 0.85 * fibres + 0.3 * fine) * (1.0 - 0.32 * crypts);
        // Light from the slit's edge, breathing with it.
        iris += mix(amber, vec3(1.0, 0.92, 0.65), 0.5) * exp(-fromSlit * 40.0) * (0.35 + 0.35 * breath) * intensity;
        // The upper lid's shadow, light from below; the rim dark, then a ring of fire.
        iris *= mix(0.55, 1.15, smoothstep(-0.45, 0.35, q.y));
        iris = mix(iris, dark, smoothstep(0.8, 1.0, d) * 0.8);
        float fire = exp(-pow((d - 0.985) * 14.0, 2.0)) * (0.45 + 0.55 * fbm3(dir * 6.0 + vec2(0.0, t * 0.35)));
        iris += mix(ember, amber, 0.25) * fire * 1.1 * intensity;
        // The pupil, black; a glint.
        float pupil = (1.0 - smoothstep(-0.004, 0.006, slit)) * (1.0 - smoothstep(0.43, 0.44, abs(q.y)));
        iris = mix(iris, vec3(0.0), pupil);
        vec2 g = q - vec2(-0.14, -0.19);
        iris += vec3(1.0, 0.97, 0.88) * (exp(-dot(g, g) * 1400.0) * 0.9 + exp(-dot(g, g) * 60.0) * 0.06);
        eye = mix(eye, iris, 1.0 - smoothstep(irisR - 0.004, irisR + 0.006, r));
    }
    return eye;
}

// --- The shape of the head (in the eye's units: its middle at 0, y going down) ----------------

// How far outside the eye's opening (below 0: in it); side: 0 on the upper lid, 1 on the lower.
float opening(vec2 p, float lidUp, float lidDown, out float side) {
    float sx = p.x / 1.08;
    float q = max(1.0 - sx * sx, 0.0);
    float arch = q * (1.7 - 0.7 * q);
    float mid = 0.05 - 0.085 * p.x;
    float up = mid + arch * (lidUp - 0.02 * p.x);
    float low = mid + arch * lidDown;
    side = smoothstep(-0.06, 0.06, p.y - 0.5 * (up + low));
    return max(up - p.y, p.y - low) + max(abs(p.x) - 1.08, 0.0);
}

// The brow's line over the eye, the mouth's line, the outline of the head above.
float browLine(float x) { return -0.76 + 0.05 * x + 0.085 * (x - 0.1) * (x - 0.1); }
float mouthLine(float x) { return 0.86 + 0.22 * (x + 2.3) + 0.05 * sin(x * 2.1 + 0.6); }
float headTop(float x) {
    float u = max(-x - 0.9, 0.0);
    float front = -1.12 + 0.60 * u - 0.10 * u * u - 0.11 * exp(-pow((x + 1.97) * 3.6, 2.0)) - 0.42 * max(x + 0.9, 0.0);
    float v = max(x - 0.45, 0.0);
    float back = -1.40 + 0.86 * v - 0.13 * v * v;
    return max(front, back) - 0.016 * abs(sin(x * 13.0 + 1.3)) - 0.008 * abs(sin(x * 31.0));
}

// A soft bump, nearly exp(-u * u) without the exp (asked for many times a pixel).
float bump(float u) {
    float v = u * u;
    return 1.0 / (1.0 + v + 0.5 * v * v);
}

// A wave of period 4, nearly a sine without the sine: for bending the colour's slow bands.
float wave(float x) {
    float f = abs(fract(x * 0.25) * 4.0 - 2.0) - 1.0;
    return f * (1.5 - 0.5 * f * f);
}

// How high the head is at p: its big forms, without the scales.
float relief(vec2 p, float d, float rest, float side) {
    vec2 e = p / vec2(2.5, 1.6);
    float h = 0.8 / (1.0 + 2.4 * dot(e, e));
    // The lids: a heavy roll above, a thinner one below, each ending in a crease.
    h += mix(0.30 * bump((d - 0.15) / 0.13), 0.17 * bump((d - 0.09) / 0.075), side);
    h -= mix(0.17 * bump((rest - 0.35) / 0.055), 0.12 * bump((rest - 0.215) / 0.045), side);
    h -= 0.25 * smoothstep(0.04, 0.0, d);
    // The brow: steep towards the eye, slowly falling away above it.
    float b = p.y - browLine(p.x);
    h += 0.95 * bump(b / (b > 0.0 ? 0.13 : 0.34)) * smoothstep(-2.0, -0.85, p.x) * smoothstep(2.6, 1.2, p.x);
    // The cheek bone, the ridge along the snout.
    h += 0.30 * bump((p.y - 1.0 - 0.1 * p.x) / 0.24) * smoothstep(-1.2, 0.0, p.x);
    h += 0.26 * bump((p.y + 0.34 + 0.20 * (p.x + 1.8)) / 0.20) * smoothstep(-0.7, -1.5, p.x);
    // The nostril's boss on the snout.
    vec2 ns = (p - vec2(-1.97, -0.25)) / vec2(0.34, 0.20);
    h += 0.34 * bump(length(ns));
    // The lips.
    float m = p.y - mouthLine(p.x);
    h += 0.13 * bump((m + 0.09) / 0.075) - 0.5 * smoothstep(-0.015, 0.03, m);
    return h;
}

// --- Scales -----------------------------------------------------------------------------------

// Overlapping scales in their own coordinates (rows along x, tips towards +y): the one on top at
// uv. Out: its local place, its number, how far from its middle (1: the edge), and how close the
// edge of the scale lying over it is (0: right there), for the shadow it casts.
void scaleAt(vec2 uv, float round_, vec4 cells, out vec2 local, out float id, out float rd, out float over) {
    const float rows = 0.56;
    float r0 = floor(uv.y / rows);
    over = 1.0;
    local = vec2(0.0);
    id = 0.0;
    rd = 2.0;
    for (int i = -2; i <= 1; i++) {
        float row = r0 + float(i);
        float shift = 0.5 * mod(row, 2.0);
        float col = floor(uv.x - shift);
        float other = col + (fract(uv.x - shift) < 0.5 ? -1.0 : 1.0);
        float best = 9.0;
        for (int j = 0; j < 2; j++) {
            vec2 c = vec2(j == 0 ? col : other, row);
            if (c.x < cells.x || c.x > cells.y || c.y < cells.z || c.y > cells.w) continue;
            float h = hash12(c);
            float big = 0.84 + 0.34 * h + 0.3 * step(0.93, h);
            vec2 o = (vec2(c.x + shift + 0.5 + (fract(h * 17.0) - 0.5) * 0.22, row * rows + (fract(h * 31.0) - 0.5) * 0.14));
            vec2 l = (uv - o) / big;
            l.x += (fract(h * 53.0) - 0.5) * 0.35 * l.y;
            float along = clamp((l.y + 0.4) / 1.3, 0.0, 1.0);
            float w = 0.60 * (1.0 - (0.62 - 0.45 * max(round_, fract(h * 7.0))) * along * along);
            vec2 q = vec2(l.x / w, l.y / (l.y > 0.0 ? 0.92 : 0.44));
            float dist = dot(q, q);
            if (dist < best) {
                best = dist;
                if (dist < 1.0) {
                    local = q;
                    id = h;
                    rd = sqrt(dist);
                }
            }
        }
        if (best < 1.0) break;
        over = min(over, (sqrt(best) - 1.0) * 1.2);
    }
}

// --- The picture ------------------------------------------------------------------------------

// How far the lids have closed at this moment of the 13 seconds between blinks.
float blinkAt(float cycle) { return blink > 0.0 ? smoothstep(0.0, 0.2, 0.2 - abs(cycle - 0.34)) : 0.0; }

vec3 horn(vec2 p, vec2 foot, float len, float rad, float rise, float curl, vec3 key, vec3 back, vec3 half_, vec3 ember, vec3 behind) {
    float hx = p.x - foot.x;
    if (hx < -0.05 || hx > len) return behind;
    float y = foot.y + hx * (rise + curl * hx);
    float along = hx / len;
    float r = rad * (1.0 - along) * (1.0 - 0.3 * along) + 0.002;
    float v = (p.y - y) / r;
    if (abs(v) >= 1.0) return behind;
    float bulge = sqrt(1.0 - v * v);
    // Rings of growth, close at the foot, fading to the smooth tip; long fine grooves.
    float rings = 1.0 - 2.0 * abs(sin(hx * 17.0 * (1.0 - 0.3 * along) + v * v * 1.6 + 1.2 * noise(vec2(hx * 5.0, v * 1.5 + foot.x))));
    float depth = (1.0 - along) * (1.0 - along);
    float groove = noise(vec2(hx * 4.0, v * 7.0 + foot.y * 9.0)) - 0.5;
    vec3 n = normalize(vec3(-0.2 + 0.28 * rings * depth * bulge, v + groove * 0.45, bulge));
    vec3 albedo = mix(vec3(0.20, 0.18, 0.13), vec3(0.72, 0.65, 0.48), smoothstep(0.25, 0.95, along)) * (0.8 + 0.5 * groove) * (0.72 + 0.28 * rings * depth);
    float nh = max(dot(n, half_), 0.0);
    vec3 c = albedo * (0.05 + 1.05 * max(dot(n, key) * 0.85 + 0.15, 0.0));
    c += vec3(0.75, 0.85, 0.8) * (pow(nh, 24.0) * 0.16 + pow(nh, 6.0) * 0.03);
    float nb = max(dot(n, back), 0.0);
    c += ember * nb * nb * nb * 0.34 * intensity;
    // The soft edge of a round thing against the dark, darker where it leaves the head.
    c *= smoothstep(1.0, 0.8, abs(v)) * 0.3 + 0.7;
    c += vec3(0.5, 0.6, 0.6) * smoothstep(0.55, 0.95, -v) * 0.09 * (0.5 + 0.5 * rings * depth);
    return c;
}

vec4 wallpaper(vec2 at) {
    vec3 jade = tone(0, vec3(0.239, 0.863, 0.592));
    vec3 amber = tone(1, vec3(0.949, 0.702, 0.239));
    vec3 ember = tone(2, vec3(0.910, 0.333, 0.176));
    vec3 dark = tone(3, vec3(0.024, 0.035, 0.031));
    float t = time * speed;
    float aspect = size.x / max(size.y, 1.0);
    // In the eye's own units: its middle at 0, its height about 1.
    vec2 p = (at - 0.5) * vec2(aspect, 1.0) / clamp(eyeSize, 0.1, 1.5);
    float breath = 0.5 + 0.5 * sin(t * 0.45);

    // The lids: breathing a little, closing now and then (the upper one travels most).
    float cycle = mod(t, 13.0);
    float closing = blinkAt(cycle);
    // Where the lids are at rest (the creases around them stay when they move).
    float restSide;
    float restAt = opening(p, -0.45, 0.50, restSide);

    // What the skin sees: all of it moving, or, in a picture kept, only near the eye.
    float skinTime = t;
    float skinBreath = breath;
    float lidClosing = closing;
    bool lidsStill = false;
    if (movingDeclared) {
        // Nothing beyond the band changes between blinks: it stays as it is, for the cost of the checks above.
        lidsStill = !movingWhole && closing <= 0.0 && blinkAt(mod(movingSince * speed, 13.0)) <= 0.0;
        if (lidsStill && restAt > 0.06) discard;
        skinTime = 0.0;
        skinBreath = 0.5;
        lidClosing = closing * movingFade(at, 0.2 * eyeSize);
    }
    float lidUp = -0.45 + 0.012 * skinBreath + lidClosing * 0.72;
    float lidDown = 0.50 - 0.008 * skinBreath - lidClosing * 0.22;
    // The whole head rises and falls with the breath, barely.
    vec2 skin = p + vec2(0.0, 0.006 * (skinBreath - 0.5));

    float side;
    float d = opening(p, lidUp, lidDown, side);
    float rest = movingDeclared || closing > 0.0 ? max(restAt, 0.0) : max(d, 0.0);
    if (!movingDeclared && closing <= 0.0) restSide = side;

    // Light: cold from high in front; ember from behind; we look straight at it (all fixed: no
    // need to work them out for each pixel).
    const vec3 key = vec3(-0.4780, -0.7349, 0.5311);
    const vec3 back = vec3(0.9035, -0.2755, 0.3303);
    const vec3 half_ = vec3(-0.2802, -0.4308, 0.8578);

    // The big forms' slope: from the neighbouring pixels (cheap; here, outside any branch, where
    // a GPU can always tell what its neighbours got).
    // (Well inside the eye nothing reads it.)
    float h0 = d < -0.06 ? 0.0 : relief(skin, max(d, 0.0), rest, restSide);
    vec3 macro = vec3(-dFdx(h0) / dFdx(p.x), -dFdy(h0) / dFdy(p.y), 1.0);
    // The fine lines in the scales only when sharp enough to show them (no shimmer when drawn smaller).
    float fineLines = clamp((0.009 / abs(dFdx(p.x)) - 2.0) / 1.5, 0.0, 1.0);
    // (Only now the rest of what stays: its neighbours nearer the eye read it for their slope just above.)
    if (lidsStill && restAt > 0.03) discard;

    float top = headTop(skin.x);
    vec3 color = vec3(0.0);
    if (skin.y < top + 0.01) {
        // The sky behind the head: dark, a little warm smoke.
        float smoke = noise(p * 1.4 + vec2(skinTime * 0.02, 3.0));
        color = dark * (0.7 + 1.4 * smoke) + ember * 0.012 * smoke;
        // Horns going back from behind the brow, the spines of the neck; a fixed few.
        color = horn(skin, vec2(0.40, -0.92), 2.5, 0.34, -0.06, -0.022, key, back, half_, ember, color);
        color = horn(skin, vec2(1.05, -0.60), 1.45, 0.17, -0.24, -0.05, key, back, half_, ember, color);
        color = horn(skin, vec2(1.55, -0.24), 1.05, 0.13, -0.26, -0.07, key, back, half_, ember, color);
        // Mist behind the outline.
        color += ember * 0.05 * exp(-(top - skin.y) * 7.0) * intensity;
    }

    float headMask = 1.0 - smoothstep(-0.005, 0.005, top - skin.y);
    if (headMask > 0.0 && d >= -0.02) {
        // Fine scales on the lids (rows following the opening), bigger ones beyond the crease,
        // heavy plates along the brow.
        float sideLine = mix(0.355, 0.225, restSide) + 0.015 * sin(p.x * 9.0);
        float dd = max(d, 0.0);
        float b = skin.y - browLine(skin.x);
        vec2 uv, tu, tv;
        vec2 l;
        float id, rd, over;
        float roundness = 0.0;
        float keelBoost = 0.0;
        const vec4 anyCell = vec4(-1e6, 1e6, -1e6, 1e6);
        // Heavy plates along the brow, tips going back: only whole plates (their own edges end the row).
        rd = 2.0;
        if (rest >= sideLine && skin.x > -1.9 && skin.x < 2.25 && b > -0.5 && b < 0.3) {
            tv = vec2(1.0, 0.0);
            tu = vec2(0.0, 1.0);
            scaleAt(vec2((b + 0.02) * 5.6 + 0.03 * sin(skin.x * 3.0), skin.x * 4.6), 0.0, vec4(-2.0, 0.0, -9.0, 17.0), l, id, rd, over);
            keelBoost = 1.0;
        }
        if (rd >= 1.0) {
            keelBoost = 0.0;
            if (rest < sideLine) {
                vec2 c = (skin - vec2(0.0, 0.04)) / vec2(1.25, 0.62);
                // (Never through the middle, or the rows would meet in a point when the lid is down.)
                float across = 0.5 * max(1.0 - c.x * c.x, 0.0);
                uv = vec2(atan(mix(-1.0, 1.0, side) * max(abs(c.y), across), c.x) * 68.0 / 6.2831853, -log(1.0 + 3.0 * dd * (1.0 - 0.62 * lidClosing)) * 19.0 / 3.0);
                tv = -normalize(c / vec2(1.25, 0.62) + vec2(0.0, 1e-3));
                tu = vec2(-tv.y, tv.x);
                roundness = 1.0;
            } else {
                // A flow around the eye (a conformal map: scales keep their shape), back towards the neck.
                vec2 z = skin * vec2(0.72, 1.0) + vec2(0.05, 0.0);
                vec2 inv = vec2(z.x, -z.y) / dot(z, z);
                const float a2 = 0.40;
                vec2 w = z + a2 * inv;
                vec2 dw = vec2(1.0, 0.0) - a2 * vec2(inv.x * inv.x - inv.y * inv.y, 2.0 * inv.x * inv.y);
                uv = vec2(w.y, w.x) * 9.5;
                tv = normalize(vec2(dw.x, -dw.y));
                tu = vec2(-tv.y, tv.x);
            }
            scaleAt(uv, roundness, anyCell, l, id, rd, over);
        }
        rd = min(rd, 1.0);

        // The scale's own surface: a dome, tips lifted, a bevelled edge, a keel on the larger ones.
        float bevel = smoothstep(0.80 - 0.12 * keelBoost, 1.0, rd);
        vec2 slope = l * (0.50 + 2.0 * bevel);
        slope.y -= 0.42;
        float keel = (1.0 - roundness) * (0.3 + 0.7 * id + keelBoost) * smoothstep(-0.2, 0.7, l.y);
        slope.x += sign(l.x) * keel * 0.6 * exp(-abs(l.x) * 13.0);
        // Fine lines in the horn of the scale, running to its tip.
        float lines = 0.5 * fineLines * wave(l.x * 28.0 + id * 25.0 + 1.6 * wave(l.x * 8.3 + l.y * 1.3 + id * 5.7));
        slope.x += lines * 0.18;
        vec3 n = normalize(macro * vec3(1.5, 1.5, 1.0) + vec3(tu * slope.x + tv * slope.y, 0.0) * 0.85);

        // The shadow the brow throws on the lid (its shape is known: no need to march towards the light).
        float browShade = smoothstep(0.04, 0.11, b) * smoothstep(0.52, 0.16, b) * (1.0 - keelBoost) * smoothstep(-1.5, -0.8, skin.x) * smoothstep(2.0, 1.1, skin.x);
        float lit = 1.0 - 0.9 * browShade * smoothstep(0.02, 0.14, rest + 0.02);

        // The dark under the scale lying over this one, a thin dark at its own edge, the creases.
        float gap = (0.25 + 0.75 * smoothstep(1.0, 0.955, rd)) * (0.10 + 0.90 * smoothstep(0.0, 0.26, over));
        float crease = smoothstep(0.0, 0.10, abs(rest - sideLine));
        float browCut = smoothstep(0.0, 0.16, abs(b - 0.14));
        float ao = gap * mix(0.3, 1.0, crease) * mix(0.45, 1.0, browCut);

        // Colour: dark jade hide, mottled; the tips of the scales lighter, bronze; old scutes grey.
        float mottle = 0.5 + 0.22 * (wave(skin.x * 2.0 + 1.1 * wave(skin.y * 1.5 + 0.6)) + wave(skin.y * 2.7 + 0.8 * wave(skin.x * 1.2 + 2.5))) + 0.2 * (id - 0.5);
        vec3 hide = mix(jade * vec3(0.05, 0.13, 0.15), mix(jade, amber, 0.24) * vec3(0.26, 0.30, 0.25), smoothstep(0.30, 0.76, mottle));
        hide = mix(hide, mix(amber, jade, 0.45) * 0.30, smoothstep(0.35, 1.0, l.y) * (0.2 + 0.45 * id));
        hide = mix(hide, vec3(0.16, 0.16, 0.13), keelBoost * 0.55);
        hide *= (0.72 + 0.56 * id) * (1.0 + lines * 0.28);

        vec3 glowColor = mix(mix(ember, amber, 0.6), jade, 0.25);
        float nk = dot(n, key);
        float nh = max(dot(n, half_), 0.0);
        float nv = max(n.z, 0.0);
        // Iridescence: a thin film, its hue turning with the angle.
        float film = 0.5 + 0.5 * cos(6.2831853 * (nv * 1.9 + id * 0.3 + 0.08 * sin(skinTime * 0.1)));
        vec3 sheen = mix(jade * 1.1, mix(amber, vec3(0.40, 0.42, 1.0), 0.45), film);
        float fres = 0.05 + 0.95 * (1.0 - nv) * (1.0 - nv) * (1.0 - nv);
        vec3 skinColor = hide * (0.05 * ao + 1.05 * max(nk * 0.82 + 0.18, 0.0) * lit * ao);
        // The shadow is not black: the sky's cold light and the iris's own.
        skinColor += hide * ao * (vec3(0.05, 0.10, 0.10) * (0.5 + 0.5 * n.z) + glowColor * 0.22 * browShade);
        float nh2 = nh * nh;
        float nh8 = nh2 * nh2 * nh2 * nh2;
        float nh32 = nh8 * nh8 * nh8 * nh8;
        skinColor += sheen * (nh32 * nh32 * 1.5 + nh32 * 0.14 + nh8 * 0.05) * lit * (0.2 + 0.8 * ao) * (0.45 + fres * 2.2) * intensity;
        // A second, higher light: glints in the film's other colours.
        float nh3 = max(dot(n, vec3(0.5302, -0.5098, 0.7035)), 0.0);
        nh3 *= nh3;
        nh3 *= nh3;
        nh3 *= nh3;
        nh3 *= nh3;
        skinColor += mix(vec3(0.32, 0.38, 1.0), amber, film) * nh3 * nh3 * 0.50 * ao * intensity;
        skinColor += sheen * fres * 0.05 * ao;
        // Ember from behind, along the edges that face it.
        float nb = max(dot(n, back), 0.0);
        skinColor += ember * nb * nb * nb * 0.12 * ao * intensity;

        // What the iris lights: the inside of the lids, the near scales.
        float glowNear = exp(-dd * 7.0);
        skinColor += glowColor * hide * 1.25 * glowNear * max(0.45 - n.y * sign(p.y) * 1.0, 0.0) * ao * intensity;
        // A fire deep inside: the creases warm, breathing.
        skinColor += ember * (1.0 - ao) * 0.07 * exp(-dd * 2.6) * (0.5 + 0.5 * skinBreath) * intensity;

        // The lid's thick wet edge: smooth dark flesh that the scales overlap unevenly, then a line
        // of light on the water. Only near it (it costs nothing elsewhere).
        if (dd < 0.13) {
            float edge = mix(0.058, 0.032, side) * (0.65 + 0.7 * id);
            float rim = smoothstep(edge, edge * 0.62, dd);
            vec3 rimN = normalize(vec3(0.0, mix(1.0, -0.9, side) * (1.0 - dd / edge * 0.6), 0.6));
            vec3 flesh = mix(ember * 0.075, ember * 0.16, side) * (0.2 + 0.8 * smoothstep(0.0, 0.035, dd));
            flesh += glowColor * 0.10 * max(rimN.y * mix(1.0, -1.0, side), 0.0) * intensity;
            float rimSpec = max(dot(rimN, half_), 0.0);
            float beads = noise(vec2(p.x * 11.0, skinTime * 0.15));
            flesh += vec3(0.9, 0.95, 1.0) * rimSpec * rimSpec * rimSpec * rimSpec * 0.07 * (0.4 + 0.6 * beads);
            skinColor = mix(skinColor, flesh, rim);
            float wet = exp(-pow((dd - 0.009) * 95.0, 2.0)) * (0.1 + 0.9 * smoothstep(0.35, 0.75, beads));
            skinColor += mix(amber, vec3(1.0), 0.7) * wet * mix(0.10, 0.60, side);
        }

        // The nostril.
        vec2 ns = (skin - vec2(-1.98, -0.20)) / vec2(0.15, 0.065);
        float nostril = smoothstep(1.2, 0.7, length(vec2(ns.x, ns.y + 0.5 * ns.x * ns.x)));
        skinColor = mix(skinColor, dark * 0.2, nostril);

        // The mouth: dark, a little fire inside.
        float m = skin.y - mouthLine(skin.x);
        float below = smoothstep(-0.01, 0.02, m);
        skinColor *= 1.0 - 0.85 * smoothstep(-0.07, 0.0, m) * (1.0 - below);
        skinColor *= mix(1.0, 0.30, below);
        if (abs(m) < 0.08) skinColor += mix(ember, amber, 0.15) * 0.42 * exp(-abs(m) * 80.0) * (0.15 + 0.85 * noise(vec2(skin.x * 4.0, skinTime * 0.25))) * (0.5 + 0.5 * skinBreath) * intensity;

        // Far from the eye the head sinks into the dark.
        skinColor *= 1.0 - 0.42 * smoothstep(1.0, 3.0, length(p * vec2(0.72, 1.15)));
        // Soft shoulder of the highlights.
        skinColor = skinColor / (1.0 + 0.5 * skinColor);
        // Light along the head's outline.
        skinColor += ember * 0.09 * exp(-(skin.y - top) * 16.0) * intensity;
        color = mix(color, skinColor, headMask);
    }

    if (d < 0.02) {
        float white;
        vec3 eye = eyeball(p, t, aspect, breath, jade, amber, ember, dark, white);
        // The white of the eye is a ball going away into its socket.
        vec2 ballP = p / vec2(1.12, 0.72);
        float ball = max(1.0 - dot(ballP, ballP), 0.0);
        eye *= mix(1.0, 0.25 + 1.0 * ball, white);
        // The lids' shadow along the opening: deep under the heavy upper one.
        float deep = -d;
        eye *= mix(0.03 + 0.97 * smoothstep(0.0, 0.10, deep), 0.35 + 0.65 * smoothstep(0.0, 0.03, deep), side);
        // The third eyelid: a pale wet film sliding across from the front corner around a blink.
        float film3 = blink > 0.0 ? smoothstep(0.0, 0.34, 0.34 - abs(cycle - 0.34)) : 0.0;
        if (film3 > 0.0) {
            float reach = -1.2 + 2.5 * film3 - p.y * 0.2;
            float over3 = smoothstep(0.05, -0.03, p.x - reach);
            vec3 milk = mix(jade, vec3(0.75, 0.85, 0.75), 0.4) * (0.12 + 0.20 * noise(p * vec2(4.0, 14.0)));
            eye = mix(eye, eye * 0.35 + milk, over3 * 0.8);
        }
        float inside = 1.0 - smoothstep(-0.008, 0.008, d);
        color = mix(color, eye, inside);
    }
    // Vignette, and a little grain against banding.
    color *= 1.0 - 1.1 * dot(at - 0.5, at - 0.5);
    color += (hash12(at * size + fract(skinTime) * 91.0) - 0.5) / 255.0;
    return vec4(color, 1.0);
}
