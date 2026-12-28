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
out vec2 place;
out vec3 labFrom;
out vec3 labTo;
out vec3 labLight;
out vec2 alphas;
out vec2 glyphStyle;

#ifdef V1ZIR_IN_WORLD
// Where on a pane in the world the corner is (plane.glsl).
out vec2 guiPos;
#endif

// The colours are mixed in OKLab, where a blend between two of them stays as bright and clear as they are instead of
// going grey in the middle: worked out here once per corner, not for every pixel.
vec3 toLinear(vec3 c) {
	return mix(c / 12.92, pow((c + 0.055) / 1.055, vec3(2.4)), step(0.04045, c));
}

vec3 toLab(vec3 srgb) {
	vec3 c = toLinear(srgb);
	float l = pow(0.4122214708 * c.r + 0.5363325363 * c.g + 0.0514459929 * c.b, 1.0 / 3.0);
	float m = pow(0.2119034982 * c.r + 0.6806995451 * c.g + 0.1073969566 * c.b, 1.0 / 3.0);
	float s = pow(0.0883024619 * c.r + 0.2817188376 * c.g + 0.6299787005 * c.b, 1.0 / 3.0);
	return vec3(
		0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
		1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
		0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s);
}

void main() {
	// z is not depth here: with the normal it carries the place on the text (render/ui/LiquidTextElement).
	gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
#ifdef V1ZIR_IN_WORLD
	guiPos = Position.xy;
#endif
	texCoord0 = UV0;
	// Across from the text's left and up from its baseline, in cap heights (the height halved to fit the normal).
	place = vec2(Position.z, Normal.x * 2.0);
	// The second colour, packed in UV1: red and green, blue and alpha.
	int rg = UV1.x & 0xFFFF;
	int ba = UV1.y & 0xFFFF;
	vec4 to = vec4(float(rg >> 8), float(rg & 0xFF), float(ba >> 8), float(ba & 0xFF)) / 255.0;
	labFrom = toLab(Color.rgb);
	labTo = toLab(to.rgb);
	// A soft, lighter tint of the two, the third colour that runs through the letters.
	labLight = toLab(mix((Color.rgb + to.rgb) * 0.5, vec3(1.0), 0.45));
	alphas = vec2(Color.a, to.a);
	glyphStyle = vec2(UV2) / 256.0;
}
