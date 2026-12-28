#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:sdf_text.glsl>
#moj_import <v1zir:plane.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;
in vec2 glyphStyle;

out vec4 fragColor;

void main() {
	float a = sdfCoverage(Sampler0, texCoord0, glyphStyle);
	if (a <= 0.0) discard;
	fragColor = vec4(vertexColor.rgb, vertexColor.a * a * v1zirCut()) * ColorModulator;
}
