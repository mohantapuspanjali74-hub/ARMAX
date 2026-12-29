#version 300 es
precision mediump float;

uniform vec4 uBaseColor;
uniform vec3 uLightDir;
uniform vec3 uRimColor;
uniform float uRimStrength; // 0.0 on Eco (OPPO F11), >0.0 on High/Ultra (iQOO Z10x)

in vec3 vWorldNormal;
in vec2 vTexCoord;
out vec4 fragColor;

void main() {
    vec3 n = normalize(vWorldNormal);
    float diff = max(dot(n, normalize(uLightDir)), 0.0);
    vec3 lit = uBaseColor.rgb * (0.35 + 0.65 * diff);
    float rim = pow(1.0 - max(n.z, 0.0), 3.0) * uRimStrength;
    fragColor = vec4(lit + uRimColor * rim, uBaseColor.a);
}
