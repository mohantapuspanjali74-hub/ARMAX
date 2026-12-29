#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;

uniform samplerExternalOES uCameraTex;
uniform float uDimFactor;         // 1.0 normal, <1.0 when scope/modal dims feed
uniform float uZoom;              // 1.0 hip-fire, >1.0 real optical crop magnification (up to 10x)
uniform float uScopeBlend;        // 0.0 hip-fire, 1.0 full ADS
uniform int uBlurQuality;         // 0 = OFF (LOW / OPPO F11), 1 = 4-tap (BALANCED), 2 = 8-tap (HIGH / iQOO Z10x)
uniform vec3 uScopeTint;          // Subtle futuristic/skin glass tint inside scope glass
uniform float uVignetteStrength;  // 0.0 open sight, up to 0.94 sniper tube darkening

in vec2 vTexCoord;
out vec4 fragColor;

void main() {
    vec2 centered = clamp((vTexCoord - 0.5) / max(uZoom, 1.0) + 0.5, 0.0, 1.0);
    vec3 color = texture(uCameraTex, centered).rgb;

    float dist = length((vTexCoord - 0.5) * vec2(1.45, 1.0));
    float blend = clamp(uScopeBlend, 0.0, 1.0);

    // Adaptive peripheral blur outside the clear optical eye-box (0-tap on LOW/OPPO F11)
    if (blend > 0.02 && uBlurQuality > 0) {
        float edgeMask = smoothstep(0.32, 0.68, dist) * blend;
        if (edgeMask > 0.01) {
            float radius = (0.008 / max(uZoom * 0.45, 1.0)) * edgeMask;
            if (uBlurQuality == 1) {
                vec3 b = (
                    texture(uCameraTex, clamp(centered + vec2(radius, 0.0), 0.0, 1.0)).rgb +
                    texture(uCameraTex, clamp(centered - vec2(radius, 0.0), 0.0, 1.0)).rgb +
                    texture(uCameraTex, clamp(centered + vec2(0.0, radius), 0.0, 1.0)).rgb +
                    texture(uCameraTex, clamp(centered - vec2(0.0, radius), 0.0, 1.0)).rgb
                ) * 0.25;
                color = mix(color, b, edgeMask * 0.72);
            } else {
                vec3 b = color * 0.20;
                float r2 = radius * 0.7071;
                b += texture(uCameraTex, clamp(centered + vec2(radius, 0.0), 0.0, 1.0)).rgb * 0.10;
                b += texture(uCameraTex, clamp(centered - vec2(radius, 0.0), 0.0, 1.0)).rgb * 0.10;
                b += texture(uCameraTex, clamp(centered + vec2(0.0, radius), 0.0, 1.0)).rgb * 0.10;
                b += texture(uCameraTex, clamp(centered - vec2(0.0, radius), 0.0, 1.0)).rgb * 0.10;
                b += texture(uCameraTex, clamp(centered + vec2(r2, r2), 0.0, 1.0)).rgb * 0.10;
                b += texture(uCameraTex, clamp(centered + vec2(-r2, r2), 0.0, 1.0)).rgb * 0.10;
                b += texture(uCameraTex, clamp(centered + vec2(r2, -r2), 0.0, 1.0)).rgb * 0.10;
                b += texture(uCameraTex, clamp(centered + vec2(-r2, -r2), 0.0, 1.0)).rgb * 0.10;
                color = mix(color, b, edgeMask * 0.85);
            }
        }
    }

    // Subtle glass tint inside the optical lens
    if (blend > 0.02) {
        float innerGlass = (1.0 - smoothstep(0.30, 0.62, dist)) * blend;
        color = color + uScopeTint * innerGlass * 0.55;
    }

    // Smooth optical tube vignette
    float vig = 1.0 - smoothstep(0.30, 0.78, dist) * clamp(uVignetteStrength, 0.0, 0.96) * blend;
    fragColor = vec4(color * uDimFactor * vig, 1.0);
}
