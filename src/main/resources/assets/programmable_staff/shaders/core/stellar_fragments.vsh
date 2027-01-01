#version 150
in vec3 Position;
in vec2 UV0;
in vec4 Color;
uniform mat4 Clip;
out vec3 point;
out vec2 local;
out vec4 face;

void main() {
    point = Position;
    local = UV0;
    face = Color;
    gl_Position = Clip * vec4(Position,1.);
}
