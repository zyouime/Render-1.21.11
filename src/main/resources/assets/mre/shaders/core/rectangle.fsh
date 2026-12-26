#version 330

#moj_import <mre:common.glsl>

in vec2 FragCoord;
in vec4 FragColor;

layout(std140) uniform MreUniforms {
   vec4 Radius;
   vec2 Size;
   float Smoothness;
};

#moj_import <mre:output.glsl>

void main() {
    float alpha = ralpha(Size, FragCoord, Radius, Smoothness);
    vec4 color = vec4(FragColor.rgb, FragColor.a * alpha);
    mreOutput(color);
}
