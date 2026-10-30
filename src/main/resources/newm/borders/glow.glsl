// The glow round the focused window: light going outward from the border, alive — slow waves of
// strength and colour running along it, a slow breath. colors[0]: its colour, colors[1]: the
// colour its waves turn to. Caulis fades it out with the distance; this says only what colour
// and how strong it is here.
vec4 paint(vec2 at) {
    vec3 first = colorCount > 0 ? colors[0].rgb : vec3(0.239, 0.863, 0.592);
    vec3 second = colorCount > 1 ? colors[1].rgb : first;
    // (Whole numbers of waves round the window: no seam where progress starts again.)
    float wave = 0.5 + 0.5 * sin(6.2831853 * (progress * 3.0 - time * 0.05));
    float ripple = 0.5 + 0.5 * sin(6.2831853 * (progress * 7.0 + time * 0.035) + 1.7);
    float breath = 0.5 + 0.5 * sin(time * 1.05);
    vec3 c = mix(first, second, smoothstep(0.55, 1.0, wave) * 0.85);
    return vec4(c, 0.60 + 0.22 * ripple + 0.18 * breath);
}
