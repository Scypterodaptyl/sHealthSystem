#version 330

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BodyFx {
    vec4 Fx0;
    vec4 Fx1;
    vec4 Fx2;
    vec4 Fx3;
    vec4 Fx4;
};

out vec4 fragColor;

float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

vec3 sampleAb(vec2 uv, float ab) {
    if (ab < 0.0005) return texture(InSampler, uv).rgb;
    vec2 dir = (uv - 0.5) * ab;
    return vec3(texture(InSampler, uv + dir).r, texture(InSampler, uv).g, texture(InSampler, uv - dir).b);
}

void main() {
    float t = Fx0.w;
    float aspect = max(Fx3.w, 0.1);
    vec2 uv = texCoord;

    float od = Fx4.x;
    float wob = max(Fx2.w, od);
    if (wob > 0.001) {
        uv += vec2(sin(uv.y * 9.0 + t * 1.7), cos(uv.x * 7.0 + t * 1.3)) * 0.006 * wob;
    }

    float haze = max(Fx1.z, Fx4.y);
    if (haze > 0.001) {
        uv.x += sin(uv.y * 60.0 + t * 4.0) * 0.0012 * haze;
        uv.y += sin(uv.x * 45.0 + t * 3.1) * 0.0009 * Fx4.y;
    }

    vec2 d = (texCoord - 0.5) * vec2(aspect, 1.0);
    float r = length(d) / length(vec2(aspect, 1.0) * 0.5);

    float ab = max(Fx2.x, od * 0.7) * (0.004 + 0.012 * r * r);
    vec3 col = sampleAb(uv, ab);

    if (Fx4.w > 0.001) {
        vec2 off = vec2(sin(t * 0.7), cos(t * 0.53)) * 0.012 * Fx4.w;
        col = mix(col, texture(InSampler, uv + off).rgb, 0.45 * Fx4.w);
    }

    float blur = Fx0.z * (0.35 + 0.65 * r) + Fx0.x * smoothstep(0.35, 1.0, r) * 0.8;
    if (blur > 0.01) {
        vec2 px = 1.0 / InSize;
        float rad = blur * 7.0;
        vec3 acc = col;
        float n = 1.0;
        for (int i = 0; i < 12; i++) {
            float a = float(i) * 2.39996 + t * 0.0;
            float rr = rad * sqrt((float(i) + 0.5) / 12.0);
            acc += texture(InSampler, uv + vec2(cos(a), sin(a)) * rr * px).rgb;
            n += 1.0;
        }
        col = acc / n;
    }

    float desat = clamp(Fx0.y + Fx3.x * 0.6, 0.0, 1.0);
    col = mix(col, vec3(luma(col)), desat);

    col = mix(col, col * 0.75 + 0.08, Fx3.x * 0.5);

    col = mix(col, col * vec3(1.12, 0.95, 0.82), Fx1.z * 0.6);

    col = mix(col, col * vec3(0.78, 1.0, 0.7), Fx1.w * (0.45 + 0.15 * sin(t * 0.9)));

    col += vec3(0.85, 0.88, 0.95) * Fx3.z * 0.25;

    float pulse = Fx2.z;

    if (Fx1.x > 0.001) {
        float edge = smoothstep(0.55 - 0.25 * Fx1.x - 0.05 * pulse, 1.15, r);
        col = mix(col, vec3(0.32, 0.02, 0.02), edge * clamp(Fx1.x * (0.75 + 0.35 * pulse), 0.0, 0.92));
    }

    if (Fx1.y > 0.001) {
        float edge = smoothstep(0.6 - 0.2 * Fx1.y, 1.2, r);
        col = mix(col, vec3(0.38, 0.0, 0.0), edge * Fx1.y * (0.45 + 0.4 * pulse));
    }

    if (Fx0.x > 0.001) {
        float inner = 0.85 - 0.55 * Fx0.x - 0.06 * Fx3.y - 0.03 * pulse;
        float edge = smoothstep(inner, inner + 0.35 + 0.15 * (1.0 - Fx0.x), r);
        col *= 1.0 - edge * clamp(0.6 + 0.4 * Fx0.x, 0.0, 1.0);
    }

    float dark = max(Fx0.y * 0.7, Fx3.x * 0.8);
    if (dark > 0.001) col *= 1.0 - smoothstep(0.45, 1.25, r) * dark;

    if (od > 0.001) {
        col = mix(col, clamp((col - luma(col)) * 1.5 + luma(col), 0.0, 1.0), od * 0.6);
        float edge = smoothstep(0.5 - 0.1 * pulse, 1.2, r);
        col = mix(col, vec3(0.25, 0.05, 0.3), edge * od * (0.4 + 0.45 * pulse));
    }

    col = mix(col, col * vec3(1.08, 1.0, 0.9) + 0.03, Fx4.y * 0.5);

    if (Fx4.z > 0.001) {
        col = mix(col, vec3(luma(col)) * vec3(0.85, 0.95, 1.1), Fx4.z * 0.45);
        float frost = smoothstep(0.6 - 0.2 * Fx4.z, 1.25, r + 0.03 * sin(texCoord.x * 80.0) * sin(texCoord.y * 70.0));
        col = mix(col, vec3(0.82, 0.9, 1.0), frost * Fx4.z * 0.55);
    }

    col *= 1.0 - clamp(Fx2.y, 0.0, 1.0);

    fragColor = vec4(col, 1.0);
}
