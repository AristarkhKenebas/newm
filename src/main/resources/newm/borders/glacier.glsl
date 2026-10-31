// Glacier border: glacier blue flowing into pale ice along the border, a glint of frost travelling
// round it; an urgent window's border pulses cold coral. colors[0]: the blue (focus.color), colors[1]: urgent.
vec4 paint(vec2 at) {
    vec3 deep = vec3(0.184, 0.290, 0.541);
    vec3 blue = vec3(0.322, 0.467, 0.765);
    vec3 pale = vec3(0.494, 0.729, 0.894);
    vec3 coral = vec3(0.949, 0.467, 0.478);
    float flow = fract(progress - time * 0.06);
    // Blue → pale → blue → deep, twice round the window.
    float w = 0.5 + 0.5 * sin(flow * 6.2831853 * 2.0);
    vec3 c = mix(deep, blue, smoothstep(0.0, 0.45, w));
    c = mix(c, pale, smoothstep(0.55, 1.0, w));
    // The glint: a short white run going round.
    float d = abs(fract(progress - time * 0.12 + 0.5) - 0.5);
    c += vec3(0.86, 0.94, 1.0) * exp(-d * d * 3200.0) * 0.8;
    float a = 0.95;
    if (urgent > 0.5 && focused < 0.5) {
        float pulse = 0.5 + 0.5 * sin(time * 5.0);
        c = mix(coral, pale, pulse * 0.35);
        a = 0.7 + 0.3 * pulse;
    }
    return vec4(c, a);
}
