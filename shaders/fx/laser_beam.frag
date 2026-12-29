#version 300 es
precision mediump float;

uniform vec3 uBeamColor;
uniform float uAlpha;

in vec2 vUv;
out vec4 fragColor;

void main() {
    float core = 1.0 - abs(vUv.x * 2.0 - 1.0);
    float intensity = pow(clamp(core, 0.0, 1.0), 2.5);
    float fade = smoothstep(0.0, 0.1, vUv.y) * smoothstep(1.0, 0.75, vUv.y);
    fragColor = vec4(uBeamColor * (0.6 + 0.8 * intensity), intensity * fade * uAlpha);
}
