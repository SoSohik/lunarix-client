#version 150
uniform sampler2D Sampler0;
layout(std140) uniform ColorGradeData {
    vec4 grade;        // saturation (x), brightness (y), contrast (z), tint strength (w)
    vec4 tintVignette; // rgb = tint color, a = vignette intensity
    vec4 viewport;     // aspect ratio, 0, 0, 0
};
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 scene = texture(Sampler0, texCoord);
    vec3 color = scene.rgb;

    // 1. Contrast (centered around 0.5 with smooth scaling)
    color = (color - 0.5) * grade.z + 0.5;

    // 2. Brightness (smooth linear offset)
    color += grade.y;

    // 3. Saturation (smooth standard luminance lerp)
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
