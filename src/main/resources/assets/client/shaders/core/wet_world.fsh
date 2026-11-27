#version 150

uniform sampler2D SceneTex;
uniform sampler2D DepthTex;

layout(std140) uniform WetWorldParams {
    mat4 InvProj;
    mat4 Proj;
    mat4 ViewRot;
    mat4 InvViewRot;
    vec4 Cam;      // xyz camera position (xz wrapped to 512), w time in seconds
    vec4 Sun;      // xyz world direction to the sun/moon, w light strength
    vec4 Sky;      // rgb fog/horizon colour, a rain amount for ripples
    vec4 Settings; // x wetness, y puddles, z reflection strength, w daytime
};

in vec2 uv;
out vec4 fragColor;

vec3 viewPos(vec2 p, float d) {
    vec4 c = InvProj * vec4(p * 2.0 - 1.0, d * 2.0 - 1.0, 1.0);
    return c.xyz / c.w;
}

vec3 viewAt(vec2 p) {
    return viewPos(p, texture(DepthTex, p).r);
}

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

/** Expanding raindrop rings: one drop per 0.5-block cell, returned as an xz normal tilt. */
vec2 ripple(vec2 p, float t) {
    vec2 cell = floor(p * 2.0);
    vec2 local = fract(p * 2.0) - 0.5;
    float seed = hash(cell);
    vec2 centre = (vec2(hash(cell + 7.1), hash(cell + 3.7)) - 0.5) * 0.5;
    float phase = fract(t * 0.9 + seed);
    vec2 d = local - centre;
    float r = length(d);
    float ring = r - phase * 0.45;
    float wave = sin(ring * 60.0) * exp(-ring * ring * 900.0) * (1.0 - phase);
    return r > 0.0001 ? d / r * wave : vec2(0.0);
}

void main() {
    vec4 sceneSample = texture(SceneTex, uv);
    vec3 scene = sceneSample.rgb;
    float depth = texture(DepthTex, uv).r;
    if (depth >= 0.99999) {
        fragColor = vec4(scene, sceneSample.a);
        return;
    }

    vec2 texel = 1.0 / vec2(textureSize(DepthTex, 0));
    vec3 P = viewPos(uv, depth);
    float dist = length(P);

    // Normal from the flatter neighbour on each axis: prevents halos at silhouettes.
    vec3 pr = viewAt(uv + vec2(texel.x, 0.0));
    vec3 pl = viewAt(uv - vec2(texel.x, 0.0));
    vec3 pu = viewAt(uv + vec2(0.0, texel.y));
    vec3 pd = viewAt(uv - vec2(0.0, texel.y));
    vec3 dx = abs(pr.z - P.z) < abs(P.z - pl.z) ? pr - P : P - pl;
    vec3 dy = abs(pu.z - P.z) < abs(P.z - pd.z) ? pu - P : P - pd;
    vec3 N = normalize(cross(dx, dy));
    if (dot(N, P) > 0.0) N = -N;

    vec3 Nw = normalize((InvViewRot * vec4(N, 0.0)).xyz);
    vec3 Vw = normalize((InvViewRot * vec4(P, 0.0)).xyz);
    vec3 W = Vw * dist + Cam.xyz;

    float up = smoothstep(0.45, 0.95, Nw.y);
    float far = 1.0 - smoothstep(48.0, 140.0, dist);
    float n = noise(W.xz * 0.28) * 0.7 + noise(W.xz * 1.1) * 0.3;
    float puddle = smoothstep(0.66 - Settings.y * 0.42, 0.72 - Settings.y * 0.42, n) * up * step(0.01, Settings.y);
    float wet = Settings.x * (0.65 + 0.35 * up);

    vec3 Nn = normalize(mix(Nw, vec3(0.0, 1.0, 0.0), puddle));
    if (Sky.a > 0.01 && puddle > 0.01 && dist < 40.0) {
        vec2 tilt = ripple(W.xz, Cam.w) + ripple(W.xz * 1.37 + 11.0, Cam.w * 1.13);
        Nn = normalize(Nn + vec3(tilt.x, 0.0, tilt.y) * 0.35 * Sky.a * puddle);
    }

    float lum = dot(scene, vec3(0.299, 0.587, 0.114));
    float lit = smoothstep(0.015, 0.18, lum);
    vec3 R = reflect(Vw, Nn);
    float cosV = max(dot(-Vw, Nn), 0.0);
    float fres = 0.16 + 0.84 * pow(1.0 - cosV, 3.2);

    vec3 skyRefl = mix(Sky.rgb * 0.75, Sky.rgb * 1.4 + 0.12, clamp(R.y * 1.5, 0.0, 1.0)) * mix(0.35, 1.0, Settings.w);
    float sunSpec = pow(max(dot(R, normalize(Sun.xyz)), 0.0), 32.0) * Sun.w * 0.65 * wet;
    vec3 refl = skyRefl + vec3(1.0, 0.96, 0.9) * sunSpec;
    float hitMix = 0.0;
    float reflStrength = max(0.0, Settings.z);

    if (reflStrength > 0.01 && (wet > 0.05 || puddle > 0.05) && dist < 72.0) {
        vec3 Rv = normalize((ViewRot * vec4(R, 0.0)).xyz);
        vec3 ray = P;
        float stride = 0.25 + dist * 0.02;
        for (int i = 0; i < 20; i++) {
            ray += Rv * stride;
            stride *= 1.18;
            vec4 clip = Proj * vec4(ray, 1.0);
            if (clip.w <= 0.0) break;
            vec2 s = clip.xy / clip.w * 0.5 + 0.5;
            if (s.x < 0.0 || s.x > 1.0 || s.y < 0.0 || s.y > 1.0) break;
            float sampleDepth = texture(DepthTex, s).r;
            if (sampleDepth >= 0.99999) continue;
            float sceneZ = viewPos(s, sampleDepth).z;
            float diff = sceneZ - ray.z;
            if (diff > 0.0 && diff < stride * 2.5 + 0.2) {
                vec2 edge = smoothstep(vec2(0.0), vec2(0.08), s) * smoothstep(vec2(0.0), vec2(0.08), 1.0 - s);
                hitMix = edge.x * edge.y * (1.0 - float(i) / 20.0);
                refl = mix(skyRefl, texture(SceneTex, s).rgb, hitMix);
                break;
            }
        }
    }

    // Wet surfaces get darker and more saturated, like soaked stone and soil.
    vec3 soaked = mix(vec3(lum), scene, 1.0 + 0.35 * wet);
    vec3 col = soaked * (1.0 - 0.3 * wet - 0.3 * puddle);
    float reflAmount = (fres * 0.55 * wet + mix(0.45, 1.0, fres) * puddle) * mix(lit, 1.0, hitMix) * far * reflStrength;
    col = mix(col, refl, clamp(reflAmount, 0.0, 0.92));

    fragColor = vec4(col, sceneSample.a);
}
