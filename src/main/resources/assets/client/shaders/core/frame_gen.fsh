#version 150

// Sampler0: final frame (world + HUD). Sampler1: world-only frame (before HUD), or the same as Sampler0.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

// a: x = tan(vertical fov / 2), y = aspect, z = yaw diff (old - new, rad), w = -newPitch (rad)
// b: x = oldPitch (rad), y = 1 if Sampler1 is a world-only snapshot, z = HUD diff threshold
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
    bool useWorld = b.y > 0.5;
    if (useWorld) {
        // Exact per-pixel compare (same size textures): anything drawn by the HUD differs from the world snapshot.
        ivec2 px = ivec2(gl_FragCoord.xy);
        vec3 fin = texelFetch(Sampler0, px, 0).rgb;
        vec3 world = texelFetch(Sampler1, px, 0).rgb;
        vec3 diff = abs(fin - world);
        if (max(diff.r, max(diff.g, diff.b)) > b.z) {
            fragColor = vec4(fin, 1.0);
            return;
        }
    }

    float t = a.x;
    float aspect = a.y;
    vec2 ndc = texCoord * 2.0 - 1.0;
    // Ray through this pixel in the new camera space (camera looks down -Z).
    vec3 d = vec3(ndc.x * aspect * t, ndc.y * t, -1.0);
    d = rotX(d, a.w);
    d = rotY(d, a.z);
    d = rotX(d, b.x);

    if (d.z > -0.0001) {
        fragColor = useWorld ? texture(Sampler1, texCoord) : texture(Sampler0, texCoord);
        return;
    }
    vec2 uv = vec2(d.x / (-d.z) / (aspect * t), d.y / (-d.z) / t) * 0.5 + 0.5;
    // Pixels whose source lies off-screen are clamped to the edge: no real data exists there.
    // With a world snapshot the warped world has no HUD baked in, so the HUD does not get dragged along.
    vec2 suv = clamp(uv, 0.0, 1.0);
    fragColor = useWorld ? texture(Sampler1, suv) : texture(Sampler0, suv);
}
