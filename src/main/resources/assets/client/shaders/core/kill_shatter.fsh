#version 150

// Shatter kill effect: every vertex carries the shard color in rgb
// and the shard alpha in a. Per-face shading is baked into vertex colors.

in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    fragColor = vertexColor;
}
