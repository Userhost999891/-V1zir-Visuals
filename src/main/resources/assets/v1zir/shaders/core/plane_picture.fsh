#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:plane.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

vec4 texel(ivec2 p, ivec2 size) {
	return texelFetch(Sampler0, clamp(p, ivec2(0), size - 1), 0);
}

// A picture the game drew for the GUI (a player, a pet, an item; premultiplied), on a GUI hung in the world. It was made
// for one place on the screen, pixel for pixel, and comes with a sampler to match: seen in perspective it has to be
// smoothed here.
void main() {
	ivec2 size = textureSize(Sampler0, 0);
	vec2 p = texCoord0 * vec2(size) - 0.5;
	ivec2 i = ivec2(floor(p));
	vec2 f = p - floor(p);
	vec4 color = mix(mix(texel(i, size), texel(i + ivec2(1, 0), size), f.x),
		mix(texel(i + ivec2(0, 1), size), texel(i + ivec2(1, 1), size), f.x), f.y);
	fragColor = color * vertexColor * v1zirCut() * ColorModulator;
}
