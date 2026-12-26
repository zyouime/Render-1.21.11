#version 330

uniform sampler2D ColorSampler;
uniform sampler2D DepthSampler;
out vec4 OutColor;

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    p.y %= textureSize(ColorSampler, 0).y;
    OutColor = texelFetch(ColorSampler, p, 0);
    gl_FragDepth = texelFetch(DepthSampler, p, 0).r;
}
