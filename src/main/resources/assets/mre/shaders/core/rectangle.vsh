#version 330

in vec3 Position;
in vec2 UV0;
in vec4 Color;

layout(std140) uniform Projection { mat4 ProjMat; };

out vec2 FragCoord;
out vec4 FragColor;

void main() {
    FragCoord = UV0;
    FragColor = Color;

    gl_Position = ProjMat * vec4(Position, 1.0);
}
