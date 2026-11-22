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

    // 1. Contrast (around midpoint 0.5)
    color = (color - 0.5) * grade.z + 0.5;

    // 2. Brightness (smooth offset)
    color += grade.y;

    // 3. Saturation (pure standard lerp against luminance)
    float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(vec3(luminance), color, grade.x);

    // 4. Tint
    if (grade.w > 0.001) {
        color = mix(color, color * tintVignette.rgb * 1.5, grade.w);
    }

    // 5. Vignette
    if (tintVignette.a > 0.001) {
        vec2 centered = (texCoord - 0.5) * vec2(viewport.x, 1.0);
        float radius = length(centered) / length(vec2(viewport.x, 1.0) * 0.5);
        color *= 1.0 - tintVignette.a * smoothstep(0.3, 1.0, radius);
    }

    fragColor = vec4(clamp(color, 0.0, 1.0), scene.a);
}
