#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 vertexColor;
out vec2 localPos;
out vec4 shape;
out vec3 style;

void main() {
	gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
	vertexColor = Color;
	localPos = UV0;
	// half size, radius and softness are stored as 1/8 GUI pixel fixed point
	shape = vec4(vec2(UV1) / 8.0, float(UV2.x) / 8.0, float(UV2.y) / 8.0);
	// thickness (Normal.x * 16, or -Normal.x * 64 past 16 pixels), mode and corner mask (small integers); a mode past
	// 127 (the LIQUID flag and up) comes on the negative side, 255 below its value
	float thickness = Normal.x >= 0.0 ? Normal.x * 16.0 : -Normal.x * 64.0;
	float mode = floor(Normal.y * 127.0 + 0.5);
	if (mode < 0.0) mode += 255.0;
	style = vec3(thickness, mode, floor(Normal.z * 127.0 + 0.5));
}
