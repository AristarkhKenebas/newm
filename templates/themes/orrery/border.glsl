// Orrery's focus border: a thin line slowly going from violet to teal round the window, soft at
// its ends, with no glow and no spark. It is drawn only 8 times a second, only along the line.
// An urgent window's breathes in its warning colour. The colours come from palette.toml.
vec4 paint(vec2 at) {
    float t = progress - time * 0.012;
    float w = 0.5 + 0.5 * sin(t * 6.2831853);
    vec3 c = mix({{accent.vec3}}, {{accent2.vec3}}, smoothstep(0.1, 0.9, w));
    float a = 0.62 + 0.20 * w;
    if (urgent > 0.5 && focused < 0.5) {
        float b = 0.5 + 0.5 * sin(time * 2.2);
        c = mix({{warn.vec3}}, {{bad.vec3}}, b);
        a = 0.6 + 0.3 * b;
    }
    return vec4(c, a);
}
