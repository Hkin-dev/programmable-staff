#version 150

// One draw per source. IDs are stable under changes to the detail budget.
uniform mat4 Clip;
uniform vec2 Viewport;
uniform vec4 Origin; // camera-relative source, age in ticks
uniform vec4 Motion; // drift over lifetime, current radius
uniform vec4 Params; // shape, seed, maximum pixel diameter, opacity
uniform vec4 Well;   // nearest attractor relative to source, weight
uniform vec3 Tint;
uniform vec2 Axis;   // gravity, lifetime
out vec4 Color;

float randomValue(uint x) {
    x ^= x >> 16u;
    x *= 0x7feb352du;
    x ^= x >> 15u;
    x *= 0x846ca68bu;
    x ^= x >> 16u;
    return float(x >> 8u) * (1.0 / 16777216.0);
}

void main() {
    uint id = uint(gl_InstanceID) ^ uint(Params.y * 8191.0);
    float a = randomValue(id + 28737u);
    float b = randomValue(id + 62897u);
    float c = randomValue(id + 151u);
    float age = Origin.w;
    float t = clamp(age / Axis.y, 0.0, 1.0);
    float phi = a * 6.2831853;
    float h = 2.0 * b - 1.0;
    float r = sqrt(max(0.0, 1.0 - h * h));
    vec3 dir = vec3(r * cos(phi), h, r * sin(phi));
    vec3 tint = mix(Tint, vec3(1.0), c * c * .77);
    vec3 delta;
    float alpha = 1.0 - t * t;
    if (Params.x < .5) {
        delta = Motion.xyz * t + dir * Motion.w * (.18 + .82*c) * (1.0 - (1.0-t)*(1.0-t));
        delta.y -= Axis.x * t * t;
        // Only secondary debris bends. Never move the actual projectile.
        delta = mix(delta, Well.xyz, Well.w * t * t);
        alpha *= smoothstep(0.0, .12, t);
    } else if (Params.x < 1.5) {
        float phase = (gl_InstanceID % 3) * 2.094395 + Params.y + a * 1.6 - t * t * 4.2;
        delta = vec3(cos(phase), h * .54, sin(phase)) * Motion.w * (.32 + .68*a) * alpha;
        tint = b < .48 ? vec3(.74,.50,1.0) : tint;
        alpha *= smoothstep(0.0, .12, t);
    } else if (Params.x < 2.5) {
        // Sparse radial infall around the core, with no preferred orbital plane.
        float u = fract(a + age * (.039 + .019*c));
        float azimuth = randomValue(id + 97u) * 6.2831853;
        delta = vec3(r * cos(azimuth), h, r * sin(azimuth)) * mix(Motion.w, .31, u);
        alpha = sin(3.1415926 * u) * (.37 + .63*c);
        tint = c < .48 ? vec3(.76,.49,1.0) : tint;
    } else {
        // Only the aft edge of the real shock front emits hot dust.
        delta = dir * Motion.w * (.94 + .06*c);
        alpha = smoothstep(.04, .24, t) * (1.0 - smoothstep(.76, 1.0, t));
    }
    vec4 pos = Clip * vec4(Origin.xyz + delta, 1.0);
    vec2 corner = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0 - 1.0;
    float diameter = max(1.0, floor(Params.z * (.52 + .48*b) + .5));
    vec2 screen = pos.xy / max(.001, pos.w);
    float clearSight = mix(.28, 1.0, smoothstep(.012, .080, length(screen)));
    pos.xy += corner * diameter / Viewport * pos.w;
    gl_Position = pos;
    Color = vec4(tint, Params.w * alpha * clearSight * smoothstep(.75, 1.65, pos.w));
}
