#version 150

// Heroes Evolved: air that bends (client/effects/setpiece/Refraction).
//
// Each band carries u, from -1 on one rim to +1 on the other, and the colour packs what it does: red how hard it bends
// (0 to 1), green how far its colour channels split apart, blue how much light the squeezed air catches, alpha how much
// of it there is. The band's own screen-space gradient of u says which way is "across" it and how wide it looks, so the
// shift grows with how big the band appears and every shape (a ring, a cup, a streak) bends the same way: pixels on the
// leading half pushed out, on the trailing half pulled in, like the front of a pressure wave seen on film.

uniform sampler2D Sampler0;
uniform vec2 ScreenSize;
uniform float HeroesBend;
uniform vec4 ColorModulator;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float u = texCoord0.x;
    vec2 grad = vec2(dFdx(u), dFdy(u));
    float slope = length(grad);
    if (slope < 1e-5) discard;
    vec2 across = grad / slope;
    // How wide the band looks, in pixels, and how far it may move a pixel: a third of that, never more than a
    // twentieth of the screen's height however close it comes.
    float width = 2.0 / slope;
    float wave = sin(u * 3.14159265);
    float rim = 1.0 - smoothstep(0.5, 1.0, abs(u));
    float shift = vertexColor.r * HeroesBend * min(width * 0.34, ScreenSize.y * 0.05) * wave;
    float split = vertexColor.g;
    vec2 pixel = 1.0 / ScreenSize;
    vec2 here = gl_FragCoord.xy * pixel;
    vec2 push = across * shift * pixel;
    vec3 col;
    col.r = texture(Sampler0, clamp(here + push * (1.0 + 0.7 * split), 0.0, 1.0)).r;
    col.g = texture(Sampler0, clamp(here + push, 0.0, 1.0)).g;
    col.b = texture(Sampler0, clamp(here + push * (1.0 - 0.7 * split), 0.0, 1.0)).b;
    // The squeezed half of the front catches a little light.
    col += vec3(0.09, 0.085, 0.08) * vertexColor.b * max(wave, 0.0) * rim;
    fragColor = vec4(col, vertexColor.a * rim * ColorModulator.a);
}
