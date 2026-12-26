#include <minecraft:oit.glsl>

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 OutColor;
#endif

// Keep coverage identical across the three world stages, including antialiased edges.
void mreOutput(vec4 color) {
#ifdef OIT
    if (color.a < 0.01) discard;
#else
    if (color.a <= 0.0) discard;
#endif
#ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
#elif defined(OIT_ACCUMULATE)
    OutColor = sampleColorForAccumulation(color);
#else
    OutColor = color;
#endif
}
