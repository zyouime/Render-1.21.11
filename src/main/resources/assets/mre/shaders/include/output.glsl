out vec4 OutColor;

#ifdef MRE_PEEL
uniform sampler2D PreviousDepth;
layout(std140) uniform Peel {
    int previousRow;
};
#endif

void mreOutput(vec4 color) {
    if (color.a <= 0.0) discard;
#ifdef MRE_PEEL
    if (previousRow >= 0) {
        ivec2 p = ivec2(gl_FragCoord.xy) + ivec2(0, previousRow);
        if (gl_FragCoord.z <= texelFetch(PreviousDepth, p, 0).r) discard;
    }
#endif
#ifdef MRE_PREMULTIPLY
    color.rgb *= color.a;
#endif
    OutColor = color;
}
