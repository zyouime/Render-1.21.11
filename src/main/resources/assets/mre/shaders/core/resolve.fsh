#version 330

uniform sampler2D TranslucentSampler;
uniform sampler2D TranslucentDepthSampler;
uniform sampler2D ItemEntitySampler;
uniform sampler2D ItemEntityDepthSampler;
uniform sampler2D ParticlesSampler;
uniform sampler2D ParticlesDepthSampler;
uniform sampler2D WeatherSampler;
uniform sampler2D WeatherDepthSampler;
uniform sampler2D CloudsSampler;
uniform sampler2D CloudsDepthSampler;
uniform sampler2D MreSampler;
uniform sampler2D MreDepthSampler;

out vec4 OutColor;

// Sort nearest first. Processing equal depths in reverse submission order keeps
// vanilla's tie ordering. Each input stores premultiplied RGB.
vec4 layers[10];
float distances[10];
int used = 0;

void addLayer(vec4 rgba, float z) {
    if (rgba.a <= 0.0) return;
    int at = used;
    while (at > 0 && distances[at - 1] >= z) {
        layers[at] = layers[at - 1];
        distances[at] = distances[at - 1];
        --at;
    }
    layers[at] = rgba;
    distances[at] = z;
    ++used;
}

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    int height = textureSize(TranslucentSampler, 0).y;
    int mainRow = textureSize(MreSampler, 0).y - height;
    ivec2 base = p + ivec2(0, mainRow);
    addLayer(vec4(texelFetch(MreSampler, base, 0).rgb, 1.0), texelFetch(MreDepthSampler, base, 0).r);
    addLayer(texelFetch(TranslucentSampler, p, 0), texelFetch(TranslucentDepthSampler, p, 0).r);
    addLayer(texelFetch(ItemEntitySampler, p, 0), texelFetch(ItemEntityDepthSampler, p, 0).r);
    addLayer(texelFetch(ParticlesSampler, p, 0), texelFetch(ParticlesDepthSampler, p, 0).r);
    addLayer(texelFetch(WeatherSampler, p, 0), texelFetch(WeatherDepthSampler, p, 0).r);
    addLayer(texelFetch(CloudsSampler, p, 0), texelFetch(CloudsDepthSampler, p, 0).r);
    for (int row = 0; row < mainRow; row += height) {
        ivec2 q = p + ivec2(0, row);
        vec4 rgba = texelFetch(MreSampler, q, 0);
        if (rgba.a == 0.0) break;
        addLayer(rgba, texelFetch(MreDepthSampler, q, 0).r);
    }
    vec3 rgb = vec3(0.0);
    float remaining = 1.0;
    for (int i = 0; i < used; ++i) {
        rgb += remaining * layers[i].rgb;
        remaining *= 1.0 - layers[i].a;
    }
    OutColor = vec4(rgb, 1.0);
}
