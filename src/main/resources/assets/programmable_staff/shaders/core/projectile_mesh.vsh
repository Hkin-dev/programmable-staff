#version 150

in vec3 Position;
in vec3 Color;
uniform mat4 Models[48];
uniform mat4 Clip;
out vec4 Tint;

void main() {
    gl_Position = Clip * Models[gl_InstanceID] * vec4(Position, 1.);
    Tint = vec4(Color, 1.);
}
