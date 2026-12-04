#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;

out vec2 texCoord0;
out vec4 colorFrom;
out vec4 colorTo;
out vec2 glyphStyle;
out float along;

void main() {
	// z is not depth here: it carries the place along the text (render/ui/ShineTextElement).
	gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
	texCoord0 = UV0;
	colorFrom = Color;
	// The second colour, packed in UV1: red and green, blue and alpha.
	int rg = UV1.x & 0xFFFF;
	int ba = UV1.y & 0xFFFF;
	colorTo = vec4(float(rg >> 8), float(rg & 0xFF), float(ba >> 8), float(ba & 0xFF)) / 255.0;
	glyphStyle = vec2(UV2) / 256.0;
	along = Position.z;
}
