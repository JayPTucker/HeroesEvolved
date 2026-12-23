#version 150

// Heroes Evolved: a body made of dark and light rather than flesh. It darkens what is behind it, its edges burn where
// they turn away from the eye, its hide's own pattern shows as light, and it comes apart into smoke toward the ground.
// how (the vertex colour): red how much of it is there, green how hard it burns (a blow landing), blue its smoke's drift.
// Output is premultiplied (ONE, ONE_MINUS_SRC_ALPHA).

uniform sampler2D Sampler0; // its hide
uniform sampler2D Sampler1; // the light in its seams, laid out alike
uniform vec4 ColorModulator;
uniform float Clock;
uniform vec2 Foot;

in vec2 uv;
in vec4 how;
in vec3 face;
in vec3 here;

out vec4 fragColor;

float hash(vec3 p) { p = fract(p * 0.3183099 + 0.1); p *= 17.0; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
float noise(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

void main() {
    vec4 skin = texture(Sampler0, uv);
    if (skin.a < 0.1) discard;
    // Foot.x is the height (from the eye) where it is gone, Foot.y how many blocks it takes to be whole.
    vec3 drift = vec3(0.0, -Clock * 0.03, 0.0);
    float smoke = noise(here * 0.55 + drift) * 0.65 + noise(here * 1.4 + drift * 2.0) * 0.35;
    float there = clamp((here.y - Foot.x) / Foot.y, 0.0, 1.0);
    float whole = smoothstep(0.0, 0.42, there * 1.35 - smoke * 0.55) * smoothstep(0.0, 0.25, how.r * 1.3 - smoke * 0.3);
    if (whole < 0.05) discard;
    float facing = abs(dot(normalize(face), normalize(-here)));
    // Its hide is read by its own paint: each scale's lit edge shows, pale bone (its spines, its wings' fingers) more, and the seams burn.
    float tone = dot(skin.rgb, vec3(0.34)), seams = dot(texture(Sampler1, uv).rgb, vec3(0.34));
    float scales = smoothstep(0.20, 0.44, tone), bone = smoothstep(0.46, 0.72, tone);
    float veins = seams * (0.7 + 0.5 * noise(here * 0.9 + vec3(0.0, Clock * 0.03, 0.0)));
    float high = 0.55 + 0.45 * normalize(face).y;
    float rim = pow(1.0 - facing, 3.2) * (0.45 + 0.9 * smoke);
    // Its edge where the smoke takes it glows too, like paper burning.
    float burning = smoothstep(0.55, 0.05, whole) * 0.8;
    float energy = 0.012 + rim * 0.42 + (scales * 0.13 + bone * 0.34) * (0.35 + high) + veins * (1.5 + 2.6 * how.g) + burning + how.g * (0.05 + 0.7 * rim + 0.22 * scales + 0.5 * bone);
    vec3 colour = mix(vec3(0.46, 0.18, 1.0), vec3(0.86, 0.62, 1.0), clamp(how.g * 0.35 + bone * 0.35 + veins * 0.5, 0.0, 1.0));
    vec3 lit = 1.0 - exp(-colour * energy);
    float body = 0.94 - 0.16 * smoke;
    fragColor = vec4(lit * whole, body * whole) * ColorModulator;
}
