-- id: wallpaper-waves
-- version: 1.0
-- api: newm:0.1
-- description: A moving wallpaper. Choose it: background { shader = "waves" }

plugin.wallpaper("waves", [[
vec4 wallpaper(vec2 at) {
    float wave = 0.5 + 0.5 * sin(at.x * 8.0 + time * speed + 3.0 * sin(at.y * 5.0 + time * 0.3 * speed));
    return vec4(mix(vec3(0.03, 0.05, 0.12), vec3(0.10, 0.22, 0.38), wave * intensity), 1.0);
}
]])
