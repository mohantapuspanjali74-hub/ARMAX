#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;

uniform samplerExternalOES uCameraTex;
uniform float uDimFactor; // 1.0 normal, <1.0 when scope/modal dims feed
uniform float uZoom;      // 1.0 hip-fire, >1.0 digital scope zoom

in vec2 vTexCoord;
out vec4 fragColor;

void main() {
    vec2 centered = (vTexCoord - 0.5) / max(uZoom, 1.0) + 0.5;
    vec3 color = texture(uCameraTex, clamp(centered, 0.0, 1.0)).rgb;
    fragColor = vec4(color * uDimFactor, 1.0);
}
