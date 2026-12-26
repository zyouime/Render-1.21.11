#version 330

#moj_import <mre:common.glsl>

in vec2 FragCoord;
in vec4 FragColor;

uniform sampler2D Sampler0;
layout(std140) uniform MreUniforms {
    vec4 Radius;
    vec2 Size;
    float Smoothness;
    float BlurRadius;
};

#moj_import <mre:output.glsl>

void main() {
    float alpha = ralpha(Size, FragCoord, Radius, Smoothness) * FragColor.a;

    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));
    vec2 uv = gl_FragCoord.xy * texel;
    vec3 average = texture(Sampler0, uv).rgb;
    for (int d = 0; d < 16; ++d) {
        float angle = 6.28318530718 * float(d) / 16.0;
        vec2 stepUV = vec2(cos(angle), sin(angle)) * texel * (BlurRadius / 5.0);
        for (int i = 1; i <= 5; ++i) {
            average += texture(Sampler0, uv + stepUV * float(i)).rgb;
        }
    }

    mreOutput(vec4(average / 81.0 * FragColor.rgb, alpha));

}
