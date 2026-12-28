#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec2 texCoord0;
out vec4 tint;
out vec2 glyphStyle;
out float height;

void main() {
	gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
	texCoord0 = UV0;
	// The tint, its alpha the text's opacity; how strong the tint is comes with the weight (render/ui/GlassTextElement).
	tint = Color;
	glyphStyle = vec2(UV2) / 256.0;
	// Up from the baseline, in cap heights.
	height = float(UV1.x) / 256.0;
}
