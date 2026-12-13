#version 150

uniform sampler2D Sampler0;

// a: x = tan(vertical fov / 2), y = aspect, z = yaw diff (old - new, rad), w = -newPitch (rad)
// b: x = oldPitch (rad)
// Relative camera rotation old^-1 * new = Rx(oldPitch) * Ry(oldYaw - newYaw) * Rx(-newPitch),
// with yaw/pitch in Minecraft convention (yaw right = positive, pitch down = positive).
layout(std140) uniform FrameGenData {
    vec4 a;
    vec4 b;
};

in vec2 texCoord;
out vec4 fragColor;

vec3 rotX(vec3 v, float r) {
    float c = cos(r);
    float s = sin(r);
    return vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
}

vec3 rotY(vec3 v, float r) {
    float c = cos(r);
    float s = sin(r);
    return vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
}

void main() {
    float t = a.x;
    float aspect = a.y;
    vec2 ndc = texCoord * 2.0 - 1.0;
    // Ray through this pixel in the new camera space (camera looks down -Z).
    vec3 d = vec3(ndc.x * aspect * t, ndc.y * t, -1.0);
    d = rotX(d, a.w);
    d = rotY(d, a.z);
    d = rotX(d, b.x);

    if (d.z > -0.0001) {
        fragColor = texture(Sampler0, texCoord);
        return;
    }
    vec2 uv = vec2(d.x / (-d.z) / (aspect * t), d.y / (-d.z) / t) * 0.5 + 0.5;
    // Pixels whose source lies off-screen are clamped to the edge: no real data exists there.
    fragColor = texture(Sampler0, clamp(uv, 0.0, 1.0));
}
