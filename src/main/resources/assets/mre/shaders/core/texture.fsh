#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mre:common.glsl>

layout(location = 0) in vec2 FragCoord;
layout(location = 1) in vec4 FragColor;

uniform sampler2D Sampler0;
layout(std140) uniform MreUniforms {
   vec4 Radius;
   vec2 Size;
   float Smoothness;
   vec4 UvRegion;
};

#include <mre:output.glsl>

void main() {
    float alpha = ralpha(Size, FragCoord, Radius, Smoothness);
    vec4 color = vec4(1.0, 1.0, 1.0, alpha) * texture(Sampler0, UvRegion.xy + FragCoord * UvRegion.zw) * FragColor;
    mreOutput(color);
}
