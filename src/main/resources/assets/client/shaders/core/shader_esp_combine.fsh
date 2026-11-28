#version 150

uniform sampler2D maskTexture;
uniform sampler2D glowTexture;

layout(std140) uniform EspData {
    float data[30];
};

in vec2 texCoord;
out vec4 fragColor;

const float TAU = 6.28318530718;
const int DIRS = 16;

float maskAt(vec2 uv) {
    vec4 c = texture(maskTexture, uv);
    return clamp(max(c.a, max(c.r, max(c.g, c.b))), 0.0, 1.0);
}

vec3 applySaturation(vec3 col, float sat) {
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    return mix(vec3(lum), col, clamp(sat, 0.0, 2.0));
}

void main() {
    vec2 uv = texCoord;
    float center = maskAt(uv);

    // data layout (must match ShaderEspOutlinePipeline.writeEspUbo)
    vec3 color = vec3(data[0], data[1], data[2]);
    float opacity = data[3];
    float invW = data[8];
    float invH = data[9];
    float outlineWidth = data[10];
    float glowStrength = data[12];
    float glowFalloff = data[13];
    float fillOpacity = data[14];
    float innerGlow = data[15];
    float outlineStrength = data[16];
    float outlineWhite = data[17];
    float glowEnabled = data[18];
    float fillEnabled = data[19];
    float shimmerPhase = data[20];
    float shimmerEnabled = data[21];
    float shimmerWidth = data[22];
    float shimmerBrightness = data[23];
    float pulseAmount = data[24];
    float pulsePhase = data[25];
    float saturation = data[26];
    float outlineEnabled = data[27];
    float jitter = data[28];
    float timeS = data[29];

    vec2 texel = vec2(invW, invH);

    // --- outline: directional dilation of the mask; jitter = signed sideways skew ("кривизна") ---
    float outline = 0.0;
    if (outlineEnabled > 0.5 && outlineWidth > 0.0) {
        float leanAng = timeS * 0.8;
        for (int d = 0; d < DIRS; d++) {
            float ang = TAU * (float(d) / float(DIRS));
            float dirHash = float(d) * 2.39996323;
            float leanSide = cos(ang - leanAng);
            float neonWobble = 0.35 * sin(timeS * 7.0 + dirHash + uv.x * 20.0 + uv.y * 16.0);
            float w = max(outlineWidth * (1.0 + leanSide * jitter * 0.85 + neonWobble * abs(jitter) * 0.15), 0.3);
            vec2 dir = vec2(cos(ang), sin(ang));
            float s = maskAt(uv + dir * texel * w);
            outline = max(outline, s - center);
        }
        outline = clamp(outline, 0.0, 1.0) * outlineStrength * outlineEnabled;
    }

    // --- glow: blurred mask contribution ---
    vec3 glow = texture(glowTexture, uv).rgb;
    glow = pow(max(glow, vec3(0.0)), vec3(max(glowFalloff, 0.05)));
    float glowA = glowEnabled * clamp(dot(glow, vec3(0.3333)), 0.0, 1.0) * glowStrength * 0.5;

    // --- shimmer: travelling highlight band across the silhouette ---
    float shimmer = 0.0;
    if (shimmerEnabled > 0.5) {
        float band = sin((uv.x + uv.y * 0.6) * 24.0 - shimmerPhase * TAU + timeS * 0.7);
        shimmer = smoothstep(1.0 - shimmerWidth * 8.0, 1.0, band) * shimmerBrightness;
    }

    // --- pulse ---
    float pulse = 1.0 + pulseAmount * sin(pulsePhase * TAU);

    // --- compose ---
    vec3 fillCol = applySaturation(color, saturation);

    float fillA = center * fillOpacity * fillEnabled * opacity * pulse;
    float innerA = center * innerGlow * fillEnabled * opacity * 0.6;
    float outlineA = outline * opacity * pulse;
    float glowAlpha = glowA * opacity;

    vec3 rgb = vec3(0.0);
    float totalA = 0.0;

    rgb += fillCol * fillA;            totalA += fillA;
    rgb += fillCol * innerA * 0.7;     totalA += innerA * 0.7;
    rgb += fillCol * shimmer * center * opacity; totalA += shimmer * center * opacity;
    vec3 outlineCol = mix(fillCol, vec3(1.0), outlineWhite);
    rgb += outlineCol * outlineA;      totalA += outlineA;
    rgb += fillCol * glow;             totalA += glowAlpha;

    float finalA = clamp(totalA, 0.0, 1.0);
    vec3 finalCol = totalA > 0.0001 ? rgb / totalA : vec3(0.0);

    fragColor = vec4(finalCol, finalA);
}
