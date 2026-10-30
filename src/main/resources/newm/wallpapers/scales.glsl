// Scales — a dragon's flank close up: overlapping keeled scales of many shapes, iridescent, a sheen
// gliding over the slow swell of the body, ripples running out from each click. From newm's
// "Jadefire" look. Settings (values): speed, intensity, scaleSize (how big, 0.5..3). Colours:
// colors[0] jade, colors[1] amber, colors[2] ember, colors[3] the dark between them.
// Every loop here has a fixed length.

float hash12(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec3 tone(int i, vec3 fallback) { return colorCount > i ? colors[i].rgb : fallback; }

// Overlapping scales in their own coordinates (rows along x, tips towards +y): the one on top at
// uv. Out: its local place, its number, how far from its middle (1: the edge), and how close the
// edge of the scale lying over it is (0: right there), for the shadow it casts.
void scaleAt(vec2 uv, out vec2 local, out float id, out float rd, out float over) {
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
            float h = hash12(c);
            float big = 0.84 + 0.34 * h + 0.3 * step(0.93, h);
            vec2 o = vec2(c.x + shift + 0.5 + (fract(h * 17.0) - 0.5) * 0.22, row * rows + (fract(h * 31.0) - 0.5) * 0.14);
            vec2 l = (uv - o) / big;
            l.x += (fract(h * 53.0) - 0.5) * 0.35 * l.y;
            float along = clamp((l.y + 0.4) / 1.3, 0.0, 1.0);
            float w = 0.60 * (1.0 - (0.62 - 0.45 * fract(h * 7.0)) * along * along);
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

vec4 wallpaper(vec2 at) {
    vec3 jade = tone(0, vec3(0.239, 0.863, 0.592));
    vec3 amber = tone(1, vec3(0.949, 0.702, 0.239));
    vec3 ember = tone(2, vec3(0.910, 0.333, 0.176));
    vec3 dark = tone(3, vec3(0.024, 0.035, 0.031));
    float t = time * speed;
    float aspect = size.x / max(size.y, 1.0);
    vec2 p = (at - 0.5) * vec2(aspect, 1.0);

    // Ripples from the clicks: rings running out, fading; they lift the scales they pass.
    float lift = 0.0;
    vec2 push = vec2(0.0);
    for (int i = 0; i < 4; i++) {
        if (i >= clickCount) break;
        vec2 c = (clicks[i].xy - 0.5) * vec2(aspect, 1.0);
        float age = time - clicks[i].z;
        if (age < 0.0 || age > 4.0) continue;
        vec2 away = p - c;
        float ring = length(away) - age * 0.45;
        float l = exp(-ring * ring * 160.0) * exp(-age * 0.9);
        lift += l;
        push += away / max(length(away), 1e-3) * l;
    }
    // And a soft swell round the pointer.
    if (pointer.x >= 0.0) {
        vec2 away = p - (pointer - 0.5) * vec2(aspect, 1.0);
        float l = 0.35 * exp(-dot(away, away) * 30.0);
        lift += l;
        push += away * l * 4.0;
    }

    // The body's slow swell, the scales' flow bending with it (they stay one size).
    float breathe = 0.5 + 0.5 * sin(t * 0.3);
    vec2 swell = vec2(cos(p.x * 2.1 + p.y * 1.2 + t * 0.05), cos(p.y * 2.7 - p.x * 0.9 - t * 0.04 + 1.0));
    vec2 uv = (p + 0.035 * vec2(sin(p.y * 2.7 - p.x * 0.9 - t * 0.04 + 1.0), sin(p.x * 2.1 + p.y * 1.2 + t * 0.05))) * 15.0 / clamp(scaleSize, 0.3, 4.0);
    uv.y -= t * 0.02;
    vec2 l;
    float id, rd, over;
    scaleAt(uv, l, id, rd, over);
    rd = min(rd, 1.0);

    // A dome, its tip lifted, a bevelled edge, a keel, fine lines to its tip.
    float fineLines = clamp((0.0057 * clamp(scaleSize, 0.3, 4.0) / abs(dFdx(p.x)) - 2.0) / 1.5, 0.0, 1.0);
    float bevel = smoothstep(0.86, 1.0, rd);
    vec2 slope = l * (0.42 + 2.4 * bevel) + vec2(fract(id * 23.0) - 0.5, fract(id * 41.0) - 0.5) * 0.55;
    slope.y -= 0.42 + 0.6 * lift;
    slope.x += sign(l.x) * (0.3 + 0.7 * id) * smoothstep(-0.2, 0.7, l.y) * 0.6 * exp(-abs(l.x) * 13.0);
    float lines = 0.5 * fineLines * sin(l.x * 44.0 + id * 40.0 + 2.5 * sin(l.x * 13.0 + l.y * 2.0 + id * 9.0));
    slope.x += lines * 0.10;
    vec3 n = normalize(vec3((slope + swell * 0.42 - push * 0.8) * 0.9, 1.0));

    // The dark under the scale lying over this one, a thin dark at its own edge.
    float ao = (0.2 + 0.8 * smoothstep(1.0, 0.975, rd)) * (0.08 + 0.92 * smoothstep(0.0, 0.16, over));

    // Colour: dark jade hide in slow bands, the tips lighter, bronze.
    float band = 0.5 + 0.25 * (sin(p.x * 4.1 + 1.7 * sin(p.y * 3.3 + 1.0)) + sin(p.y * 5.3 + 1.3 * sin(p.x * 2.9 + 4.0))) + 0.2 * (id - 0.5);
    vec3 hide = mix(jade * vec3(0.05, 0.13, 0.15), mix(jade, amber, 0.24) * vec3(0.26, 0.30, 0.25), smoothstep(0.30, 0.76, band));
    hide = mix(hide, mix(amber, jade, 0.45) * 0.30, smoothstep(0.35, 1.0, l.y) * (0.2 + 0.45 * id));
    hide *= (0.72 + 0.56 * id) * (1.0 + lines * 0.16);

    // Lights: one cold, high and gliding slowly over the swell (the sheen); one behind, ember.
    vec3 key = normalize(vec3(-0.45 + 0.22 * sin(t * 0.07), -0.72 + 0.12 * cos(t * 0.05), 0.52));
    vec3 half_ = normalize(key + vec3(0.0, 0.0, 1.0));
    float nh = max(dot(n, half_), 0.0);
    float nv = max(n.z, 0.0);
    // Iridescence: a thin film, its hue turning with the angle.
    float film = 0.5 + 0.5 * cos(6.2831853 * (nv * 1.9 + id * 0.3 + 0.08 * sin(t * 0.1)));
    vec3 sheen = mix(jade * 1.1, mix(amber, vec3(0.40, 0.42, 1.0), 0.45), film);
    sheen = mix(sheen, ember, clamp(lift * 0.9, 0.0, 0.8));
    float fres = 0.05 + 0.95 * (1.0 - nv) * (1.0 - nv) * (1.0 - nv);
    vec3 color = hide * ao * (vec3(0.05, 0.10, 0.10) * (0.5 + 0.5 * n.z) + 1.05 * max(dot(n, key) * 0.82 + 0.18, 0.0));
    float nh2 = nh * nh;
    float nh8 = nh2 * nh2 * nh2 * nh2;
    float nh32 = nh8 * nh8 * nh8 * nh8;
    color += sheen * (nh32 * nh32 * 2.6 + nh32 * 0.30 + nh8 * 0.04) * (0.2 + 0.8 * ao) * (0.5 + fres * 1.1) * intensity;
    color += sheen * fres * 0.06 * ao;
    // A second, higher light: glints in the film's other colours.
    float nh3 = max(dot(n, vec3(0.5302, -0.5098, 0.7035)), 0.0);
    nh3 *= nh3;
    nh3 *= nh3;
    nh3 *= nh3;
    nh3 *= nh3;
    color += mix(vec3(0.32, 0.38, 1.0), amber, film) * nh3 * nh3 * 0.95 * ao * intensity;
    float nb = max(dot(n, vec3(0.9035, -0.2755, 0.3303)), 0.0);
    color += ember * nb * nb * nb * 0.12 * ao * intensity;
    // What a ripple lifts glows from beneath, in the gaps most; the gaps barely breathe with fire.
    color += mix(sheen, amber, 0.5) * lift * (0.3 + 1.0 * (1.0 - ao)) * 1.2 * intensity;
    color += ember * (1.0 - ao) * 0.035 * breathe * intensity;
    color = dark * 0.6 * (1.0 - ao) + color / (1.0 + 0.5 * color);

    // Vignette, and a little grain against banding.
    color *= 1.0 - 1.4 * dot(at - 0.5, at - 0.5);
    color += (hash12(at * size + fract(t) * 91.0) - 0.5) / 255.0;
    return vec4(color, 1.0);
}
