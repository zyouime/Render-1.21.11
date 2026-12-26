#version 330

#moj_import <mre:common.glsl>

in vec2 FragCoord;
in vec4 FragColor;

uniform sampler2D Sampler0;
layout(std140) uniform MreUniforms {
   vec4 Radius;
   vec2 Size;
   float Smoothness;
   vec4 UvRegion;
};

#moj_import <mre:output.glsl>

void main() {
    float alpha = ralpha(Size, FragCoord, Radius, Smoothness);
    vec4 color = vec4(1.0, 1.0, 1.0, alpha) * texture(Sampler0, UvRegion.xy + FragCoord * UvRegion.zw) * FragColor;
    mreOutput(color);
}
