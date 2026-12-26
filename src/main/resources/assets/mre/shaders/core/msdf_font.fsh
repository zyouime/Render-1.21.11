#version 330

in vec2 FragCoord;
in vec4 FragColor;

uniform sampler2D Sampler0;
layout(std140) uniform MreUniforms {
   vec4 OutlineColor;
   float Range;
   float Thickness;
   float Smoothness;
   float OutlineThickness;
};

#moj_import <mre:output.glsl>

float median(vec3 color) {
    return max(min(color.r, color.g), min(max(color.r, color.g), color.b));
}

void main() {
    float dist = median(texture(Sampler0, FragCoord).rgb) - 0.5 + Thickness;
    vec2 h = fwidth(FragCoord) * textureSize(Sampler0, 0);
    float pixels = Range * inversesqrt(max(dot(h, h), 1e-10));
    float alpha = smoothstep(-Smoothness, Smoothness, dist * pixels);
    vec4 color = vec4(FragColor.rgb, FragColor.a * alpha);

    if (OutlineThickness > 0.0) {
        color = mix(OutlineColor, FragColor, alpha);
        color.a *= smoothstep(-Smoothness, Smoothness, (dist + OutlineThickness) * pixels);
    }
    mreOutput(color);
}
