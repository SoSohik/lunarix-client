#version 150

uniform sampler2D maskTexture;
uniform sampler2D glowTexture;

layout(std140) uniform EspData {
    float data[32];
};

in vec2 texCoord;
out vec4 fragColor;

const float TAU = 6.28318530718;
const int DIRS = 24;

float maskAt(vec2 uv) {
    vec4 c = texture(maskTexture, uv);
    return clamp(max(c.a, max(c.r, max(c.g, c.b))), 0.0, 1.0);
}

vec3 applySaturation(vec3 col, float sat) {
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    return mix(vec3(lum), col, clamp(sat, 0.0, 2.0));
}

// Smooth pseudo-random based on direction hash + per-hit seed
float randJitter(float dirHash, float hitSeed, float speed, float t) {
    float ph1 = dirHash * 1.6180339 + hitSeed * 7.3891561;
    float ph2 = dirHash * 2.7182818 + hitSeed * 3.1415927;
    // Two oscillators at different speeds -> never repeating pattern
    return 0.5 * sin(t * speed + ph1) + 0.5 * sin(t * speed * 1.618 + ph2);
}

// Jagged lightning curvature: hash kinks quantized in time so the outline
// snaps like an electric arc instead of flowing smoothly. Scaled by jitter.
float lightningKink(float dirHash, float hitSeed, float t) {
    float tt = floor(t * 9.0 + hitSeed * 31.0);
    float h1 = fract(sin(dirHash * 12.9898 + tt * 78.233 + hitSeed * 37.719) * 43758.5453);
    float h2 = fract(sin(dirHash * 39.3461 + tt * 11.135 + hitSeed * 91.317) * 24634.6345);
    // occasional branch spike - thin lightning forks
    float branch = step(0.86, h2) * (h2 - 0.86) * 6.0;
    return (h1 - 0.5) * 1.6 + (h2 - 0.5) * 1.0 + branch;
}

void main() {
    vec2 uv = texCoord;
    float center = maskAt(uv);

    // data layout (must match ShaderEspOutlinePipeline.writeEspUbo)
    vec3 color = vec3(data[0], data[1], data[2]);
    float opacity    = data[3];
    float invW       = data[8];
    float invH       = data[9];
    float outlineWidth   = data[10];
    float glowStrength   = data[12];
    float glowFalloff    = data[13];
    float fillOpacity    = data[14];
    float innerGlow      = data[15];
    float outlineStrength = data[16];
    float outlineWhite   = data[17];
    float glowEnabled    = data[18];
    float fillEnabled    = data[19];
    float shimmerPhase   = data[20];
    float shimmerEnabled = data[21];
    float shimmerWidth   = data[22];
    float shimmerBrightness = data[23];
    float pulseAmount    = data[24];
    float pulsePhase     = data[25];
    float saturation     = data[26];
    float outlineEnabled = data[27];
    float jitter         = data[28];   // curvature [-1..1]; sign = lean direction
    float timeS          = data[29];
    float hitSeed        = data[30];   // random per-hit, changes every attack
    float animSpeed      = data[31];   // animation speed multiplier

    vec2 texel = vec2(invW, invH);

    // ============================================================
    // Outline — improved wavy neon edge
    // ============================================================
    float outline = 0.0;
    if (outlineEnabled > 0.5 && outlineWidth > 0.0) {
        float absJitter = abs(jitter);
        float signJitter = sign(jitter);                  // lean direction
        float t = timeS * animSpeed;

        for (int d = 0; d < DIRS; d++) {
            float ang     = TAU * (float(d) / float(DIRS));
            float dirHash = float(d) * 2.39996323;

            // 1) lean: slowly rotating asymmetry — outline "leans" in one direction
            float leanAng  = t * 0.6;
            float leanSide = cos(ang - leanAng);

            // 2) per-direction random oscillation (changes every hit via hitSeed)
            float dirOsc = randJitter(dirHash, hitSeed, 2.3, t);

            // 3) screen-space ripple along the silhouette edge
            float ripple = sin(t * 3.1 + dirHash * 2.0 + uv.x * 18.0 + uv.y * 14.0);

            // combine — jitter controls total curvature amplitude
            float curvature = signJitter * leanSide * absJitter * 0.9  // lean
                            + dirOsc * absJitter * 0.6                   // per-hit shape
                            + ripple * absJitter * 0.25;                 // moving ripple

            // Lightning: the bigger |jitter|, the more the smooth wave
            // breaks into jagged, flickering bolt kinks
            float boltMix = clamp(absJitter * 1.6, 0.0, 1.0);
            if (boltMix > 0.001) {
                float bolt = lightningKink(dirHash, hitSeed, t);
                float flicker = 0.65 + 0.35 * sin(t * 29.0 + dirHash * 4.2 + hitSeed * 20.0);
                curvature = mix(curvature, bolt * absJitter * 1.5 * flicker, boltMix);
            }

            float w = max(outlineWidth * (1.0 + curvature), 0.25);

            // slight screenspace UV warp for extra organic feel
            vec2 warpUV = uv + vec2(
                sin(t * 1.7 + dirHash * 1.3 + hitSeed * 2.1) * absJitter * invW * 0.6,
                cos(t * 2.1 + dirHash * 0.9 + hitSeed * 1.5) * absJitter * invH * 0.6
            );

            vec2 dir = vec2(cos(ang), sin(ang));
            float s = maskAt(warpUV + dir * texel * w);
            outline = max(outline, s - center);
        }
        outline = clamp(outline, 0.0, 1.0) * outlineStrength * outlineEnabled;
    }

    // ============================================================
    // Neon corona — soft multi-ring glow just outside the outline
    // ============================================================
    float corona = 0.0;
    if (glowEnabled > 0.5 && outlineEnabled > 0.5) {
        vec3 glowRaw = texture(glowTexture, uv).rgb;
        float glowMask = clamp(dot(glowRaw, vec3(0.3333)), 0.0, 1.0);
        // pulsing neon shimmer on the glow itself
        float neonPulse = 0.85 + 0.15 * sin(timeS * animSpeed * 4.0 + hitSeed * 6.28);
        corona = glowMask * glowStrength * neonPulse;
    }

    // ============================================================
    // Gaussian glow blur contribution
    // ============================================================
    vec3 glow = texture(glowTexture, uv).rgb;
    glow = pow(max(glow, vec3(0.0)), vec3(max(glowFalloff, 0.05)));
    float glowA = glowEnabled * clamp(dot(glow, vec3(0.3333)), 0.0, 1.0) * glowStrength * 0.5;

    // ============================================================
    // Shimmer: travelling highlight band
    // ============================================================
    float shimmer = 0.0;
    if (shimmerEnabled > 0.5) {
        float band = sin((uv.x + uv.y * 0.6) * 24.0 - shimmerPhase * TAU + timeS * 0.7);
        shimmer = smoothstep(1.0 - shimmerWidth * 8.0, 1.0, band) * shimmerBrightness;
    }

    // ============================================================
    // Pulse
    // ============================================================
    float pulse = 1.0 + pulseAmount * sin(pulsePhase * TAU);

    // ============================================================
    // Compose
    // ============================================================
    vec3 fillCol = applySaturation(color, saturation);

    float fillA    = center * fillOpacity * fillEnabled * opacity * pulse;
    float innerA   = center * innerGlow   * fillEnabled * opacity * 0.6;
    float outlineA = outline * opacity * pulse;
    float glowAlpha = glowA * opacity;
    float coronaA  = corona  * opacity * (1.0 - center);  // only outside the fill

    vec3 outlineCol = mix(fillCol, vec3(1.0), outlineWhite);

    // brighten outline col slightly for neon look
    outlineCol = outlineCol * (1.0 + 0.4 * outline);

    vec3 rgb   = vec3(0.0);
    float totalA = 0.0;

    rgb += fillCol   * fillA;                            totalA += fillA;
    rgb += fillCol   * innerA * 0.7;                     totalA += innerA * 0.7;
    rgb += fillCol   * shimmer * center * opacity;       totalA += shimmer * center * opacity;
    rgb += outlineCol * outlineA;                        totalA += outlineA;
    rgb += fillCol   * glow;                             totalA += glowAlpha;
    rgb += fillCol   * coronaA;                          totalA += coronaA;

    float finalA   = clamp(totalA, 0.0, 1.0);
    vec3 finalCol  = totalA > 0.0001 ? rgb / totalA : vec3(0.0);

    fragColor = vec4(finalCol, finalA);
}
