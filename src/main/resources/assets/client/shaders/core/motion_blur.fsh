#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(std140) uniform MotionBlurData {
    vec4 params;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 current = texture(Sampler0, texCoord);
    vec4 history = texture(Sampler1, texCoord);
    fragColor = mix(current, history, clamp(params.x, 0.0, 0.9));
}
