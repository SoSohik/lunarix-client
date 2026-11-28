#version 150

uniform sampler2D Sampler0;

layout(std140) uniform EspKawaseData {
    float data[4];
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 texelSize = 1.0 / vec2(textureSize(Sampler0, 0));
    vec2 offset = texelSize * data[2];

    vec4 sum = texture(Sampler0, texCoord) * 4.0;
    sum += texture(Sampler0, texCoord + vec2(-offset.x, -offset.y));
    sum += texture(Sampler0, texCoord + vec2(offset.x, -offset.y));
    sum += texture(Sampler0, texCoord + vec2(-offset.x, offset.y));
    sum += texture(Sampler0, texCoord + vec2(offset.x, offset.y));

    fragColor = sum / 8.0;
}
