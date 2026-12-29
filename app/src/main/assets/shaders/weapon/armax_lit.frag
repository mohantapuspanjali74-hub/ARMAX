#version 300 es
precision mediump float;

uniform vec4 uBaseColor;
uniform vec3 uLightDir;
uniform vec3 uRimColor;
uniform float uRimStrength; // 0.0 on LOW (OPPO F11), >0.0 on BALANCED/HIGH (iQOO Z10x)

// Procedural Weapon Skin uniforms (zero extra bitmap bloat)
uniform vec3 uSkinPrimary;
uniform vec3 uSkinSecondary;
uniform vec3 uSkinAccent;
uniform vec3 uSkinEmissive;
uniform float uSkinBlend;
uniform int uSkinPattern; // 0=solid,1=camo,2=hex,3=stripes,4=circuit,5=ember,6=iridescent
uniform float uTime;

in vec3 vWorldNormal;
in vec3 vLocalPos;
in vec2 vTexCoord;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec3 n = normalize(vWorldNormal);
    vec2 p = vLocalPos.xz * 7.5 + vLocalPos.yy * 4.0;
    vec3 skinColor = uSkinPrimary;
    float glow = 0.0;

    if (uSkinPattern == 1) {
        // Tactical camo blotches
        float wave = sin(p.x * 1.4 + sin(p.y * 1.9)) * cos(p.y * 1.2 - p.x * 0.7);
        skinColor = wave > 0.25 ? uSkinSecondary : (wave < -0.35 ? uSkinAccent : uSkinPrimary);
    } else if (uSkinPattern == 2) {
        // Hex / diamond metallic lattice
        vec2 g = abs(fract(p * 1.25) - 0.5);
        float edge = max(g.x, g.y);
        skinColor = edge > 0.42 ? uSkinAccent : mix(uSkinPrimary, uSkinSecondary, step(0.28, edge));
        glow = edge > 0.43 ? 0.35 : 0.0;
    } else if (uSkinPattern == 3) {
        // Diagonal racing / tactical stripes
        float s = fract((p.x + p.y) * 0.55);
        skinColor = s < 0.22 ? uSkinAccent : (s < 0.52 ? uSkinSecondary : uSkinPrimary);
    } else if (uSkinPattern == 4) {
        // Cyber circuit trace glow
        vec2 c = abs(fract(p * 1.6) - 0.5);
        float line = step(0.44, max(c.x, c.y));
        float pulse = 0.65 + 0.35 * sin(uTime * 3.5 + p.x * 2.0);
        skinColor = mix(uSkinPrimary, uSkinSecondary, line * 0.85);
        glow = line * 0.55 * pulse;
    } else if (uSkinPattern == 5) {
        // Molten ember veins
        float vein = abs(sin(p.x * 1.8 + sin(p.y * 2.3 + uTime * 1.1)));
        float hot = smoothstep(0.18, 0.02, vein);
        skinColor = mix(uSkinPrimary, uSkinSecondary, hot);
        glow = hot * 0.75;
    } else if (uSkinPattern == 6) {
        // Animated holographic iridescent sheen
        float hueShift = 0.5 + 0.5 * sin(p.x * 1.5 + p.y * 1.2 + uTime * 2.2);
        skinColor = mix(uSkinSecondary, uSkinAccent, hueShift);
        skinColor = mix(uSkinPrimary, skinColor, 0.70);
        glow = 0.28 * hueShift;
    }

    vec3 albedo = mix(uBaseColor.rgb, skinColor, clamp(uSkinBlend, 0.0, 1.0));
    float diff = max(dot(n, normalize(uLightDir)), 0.0);
    vec3 lit = albedo * (0.36 + 0.64 * diff);
    float rim = pow(1.0 - max(n.z, 0.0), 3.0) * uRimStrength;
    fragColor = vec4(lit + uRimColor * rim + uSkinEmissive * glow, uBaseColor.a);
}
