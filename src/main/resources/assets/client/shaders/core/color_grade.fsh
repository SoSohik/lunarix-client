#version 150
uniform sampler2D Sampler0;
layout(std140) uniform ColorGradeData {
    vec4 grade;        // saturation, brightness, contrast, tint strength
    vec4 tintVignette; // rgb = tint color, a = vignette intensity
    vec4 viewport;     // aspect ratio, 0, 0, 0
};
in vec2 texCoord;
out vec4 fragColor;

// ACES Filmic Tone Mapping approximation
vec3 ACESFilm(vec3 x) {
    float a = 2.51;
    float b = 0.03;
    float c = 2.43;
    float d = 0.59;
    float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec4 scene = texture(Sampler0, texCoord);
    vec3 color = scene.rgb;

    // 1. Adaptive subtle sharpening for ultra clear blocks & items
    vec2 texel = 1.0 / textureSize(Sampler0, 0);
    vec3 cUp    = texture(Sampler0, texCoord + vec2(0.0, texel.y)).rgb;
    vec3 cDown  = texture(Sampler0, texCoord - vec2(0.0, texel.y)).rgb;
    vec3 cLeft  = texture(Sampler0, texCoord - vec2(texel.x, 0.0)).rgb;
    vec3 cRight = texture(Sampler0, texCoord + vec2(texel.x, 0.0)).rgb;
    vec3 blur = (cUp + cDown + cLeft + cRight) * 0.25;
    vec3 detail = color - blur;
    color = clamp(color + detail * 0.22, 0.0, 1.0);

    // 2. Vibrance: boost muted/dull colors naturally without blowing out skins or bright hues
    float maxCol = max(color.r, max(color.g, color.b));
    float minCol = min(color.r, min(color.g, color.b));
    float currentSat = maxCol - minCol;
    float lum = dot(color, vec3(0.2126, 0.7152, 0.0722));
    // Dynamic vibrance boost tuned with grade.x
    float vibranceFactor = max(0.0, (grade.x - 1.0) * 0.65);
    color = mix(color, mix(vec3(lum), color, 1.0 + vibranceFactor), (1.0 - currentSat));

    // 3. Saturation with Gamut Preservation
    float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
    vec3 chroma = (color - vec3(luminance)) * grade.x;
    vec3 available = mix(vec3(luminance), vec3(1.0 - luminance), greaterThanEqual(chroma, vec3(0.0)));
    vec3 limits = available / max(abs(chroma), vec3(0.00001));
    float gamut = min(1.0, min(limits.r, min(limits.g, limits.b)));
    color = clamp(vec3(luminance) + chroma * gamut, 0.0, 1.0);

    // 4. Contrast
    color = clamp((color - 0.5) * grade.z + 0.5, 0.0, 1.0);

    // 5. Gamma Brightness
    color = pow(color, vec3(exp2(-grade.y * 2.0)));

    // 6. Tint
    color *= mix(vec3(1.0), tintVignette.rgb * 2.0, grade.w);

    // 7. Vignette
    if (tintVignette.a > 0.001) {
        vec2 centered = (texCoord - 0.5) * vec2(viewport.x, 1.0);
        float radius = length(centered) / length(vec2(viewport.x, 1.0) * 0.5);
        color *= 1.0 - tintVignette.a * smoothstep(0.25, 1.0, radius);
    }

    // 8. ACES Filmic highlight rolloff (prevents harsh clipping in bright skies/lava)
    color = ACESFilm(color);

    fragColor = vec4(clamp(color, 0.0, 1.0), scene.a);
}
