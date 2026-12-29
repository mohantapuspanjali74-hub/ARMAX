#version 300 es
precision mediump float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTexCoord;

uniform mat4 uMvpMatrix;
uniform mat4 uModelMatrix;

out vec3 vWorldNormal;
out vec3 vLocalPos;
out vec2 vTexCoord;

void main() {
    vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
    vLocalPos = aPosition;
    vTexCoord = aTexCoord;
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}
