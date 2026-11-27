#version 150

uniform sampler2D BlurTex;

layout(std140) uniform FocusData {
    vec4 params; // x = focusRadius, y = blend (0..1), z = aspect, w = strength
};

in vec2 uv;
out vec4 fragColor;

void main() {
    vec2 delta = (uv - vec2(0.5)) * vec2(params.z, 1.0);
    float dist = length(delta);
    float inner = max(0.02, params.x * 0.72);
    float outer = max(inner + 0.05, params.x * 2.35);
    float mask = smoothstep(inner, outer, dist) * clamp(params.y * params.w, 0.0, 1.0);
    if (mask <= 0.001) {
        discard;
    }
    vec3 blurred = texture(BlurTex, uv).rgb;
    fragColor = vec4(blurred, mask);
}
