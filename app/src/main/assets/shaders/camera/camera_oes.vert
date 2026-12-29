#version 300 es
precision mediump float;

layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec2 aTexCoord;

uniform mat4 uTexMatrix;
out vec2 vTexCoord;

void main() {
    gl_Position = vec4(aPosition, 0.0, 1.0);
    vec4 tc = uTexMatrix * vec4(aTexCoord, 0.0, 1.0);
    vTexCoord = tc.xy;
}
