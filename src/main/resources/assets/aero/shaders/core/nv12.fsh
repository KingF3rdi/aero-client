#version 330

// The screen as a video encoder wants it: brightness on top, color at half size below (BT.709, limited range).

uniform sampler2D InSampler;

layout(std140) uniform ClipSize {
    vec2 Size;
};

out vec4 fragColor;

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    int h = int(Size.y);
    float v;
    if (p.y < h) {
        vec3 c = texture(InSampler, vec2((p.x + 0.5) / Size.x, 1.0 - (p.y + 0.5) / Size.y)).rgb;
        v = 16.0 + 219.0 * dot(c, vec3(0.2126, 0.7152, 0.0722));
    } else {
        ivec2 q = ivec2(p.x / 2, p.y - h);
        vec3 c = texture(InSampler, vec2((q.x * 2 + 1.0) / Size.x, 1.0 - (q.y * 2 + 1.0) / Size.y)).rgb;
        v = 128.0 + 224.0 * ((p.x & 1) == 0 ? dot(c, vec3(-0.1146, -0.3854, 0.5)) : dot(c, vec3(0.5, -0.4542, -0.0458)));
    }
    fragColor = vec4(v / 255.0, 0.0, 0.0, 1.0);
}
