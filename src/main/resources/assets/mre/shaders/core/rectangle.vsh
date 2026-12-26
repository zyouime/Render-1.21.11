#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

#include <minecraft:projection.glsl>

layout(location = 0) out vec2 FragCoord;
layout(location = 1) out vec4 FragColor;

void main() {
    FragCoord = UV0;
    FragColor = Color;

    gl_Position = ProjMat * vec4(Position, 1.0);
}
