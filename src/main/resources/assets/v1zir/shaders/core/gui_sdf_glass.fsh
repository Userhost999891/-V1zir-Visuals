#version 150

// Text cast in liquid glass (render/ui/GlassTextElement), the big clocks of the menu in the Glass style: every stroke is
// a rounded bar of glass that bends the world behind it in from its edges, split into its colours there, lightly
// frosted and tinted inside, lit from above. The glyph's distance field gives how deep a point lies in the stroke and
// which way its edge faces. The optics are those of core/gui_reglass (adapted from LiquidGlassMC), on a smaller scale.

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:v1zir_gui.glsl>
#moj_import <v1zir:sdf_text.glsl>
#moj_import <v1zir:plane.glsl>

// The glyph atlas, and the world behind the GUI softened and blurred (BackdropBlur.glassSetup).
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

in vec2 texCoord0;
in vec4 tint;
in vec2 glyphStyle;
in float height;

out vec4 fragColor;

// How far in from the edge a stroke is rounded, in atlas texels (the field reaches 8 of them), and how much the glass
// bends light and splits its colours.
const float BEVEL = 6.5;
const float REF_FACTOR = 1.4;
const float REACH = 0.045;
const float DISPERSION = 0.10;
// The field's slope: 16 steps of 255 a texel (SdfFont).
const float SLOPE = 16.0 / 255.0;
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float frosted;

vec3 world(vec2 frag) {
	vec2 uv = frag * ScreenInfo.zw;
	return mix(texture(Sampler1, uv).rgb, texture(Sampler2, uv).rgb, frosted);
}

void main() {
	float a = sdfCoverage(Sampler0, texCoord0, vec2(glyphStyle.x, 0.0));
	if (a <= 0.0) discard;
	vec2 atlas = vec2(textureSize(Sampler0, 0));
	vec2 e = 1.5 / atlas;
	float sd = texture(Sampler0, texCoord0).r;
	// Out of the stroke, y up as gl_FragCoord's. Along the middle of a stroke, where both edges are as near, it fades out,
	// so the glass is flat there and has no crease.
	vec2 slope = vec2(
		texture(Sampler0, texCoord0 - vec2(e.x, 0.0)).r - texture(Sampler0, texCoord0 + vec2(e.x, 0.0)).r,
		texture(Sampler0, texCoord0 + vec2(0.0, e.y)).r - texture(Sampler0, texCoord0 - vec2(0.0, e.y)).r);
	float steep = length(slope);
	vec2 normal = steep > 1e-4 ? slope / steep : vec2(0.0);
	float edge = smoothstep(0.0, 1.0, steep / (3.0 * SLOPE));
	// Screen pixels to an atlas texel, and how deep in the stroke this point is, in texels.
	float px = 1.0 / max(length(dFdx(texCoord0 * atlas)), 1e-4);
	float depth = max((sd - 0.5 + glyphStyle.x) / SLOPE, 0.0);
	float round = clamp(1.0 - depth / BEVEL, 0.0, 1.0);

	float thetaI = asin(round * round);
	float thetaT = asin(sin(thetaI) / REF_FACTOR);
	vec2 bend = v1zirSeen(normal * tan(thetaT - thetaI) * edge * REACH * ScreenInfo.y, GuiTime.y);
	vec2 frag = gl_FragCoord.xy;
	frosted = 0.75 * (1.0 - round);
	vec3 col = vec3(world(frag + bend * (1.0 - DISPERSION)).r, world(frag + bend).g, world(frag + bend * (1.0 + DISPERSION)).b);

	// The world's colours a little richer, then the tint over them, lighter towards the top of the letters.
	float l = dot(col, LUMA);
	col = max(vec3(l) + (col - vec3(l)) * 1.3, 0.0);
	float strength = glyphStyle.y * (0.86 + 0.28 * clamp(height, 0.0, 1.0));
	col = mix(col, tint.rgb, clamp(strength, 0.0, 1.0));

	// Light from above, a little from the left: the rounded edge that faces it is bright, the one turned away darker, and
	// a fine line runs round the rim, brightest where the light comes in and where it leaves the glass again.
	float facing = dot(normal, vec2(-0.42, 0.907)) * edge;
	col += (1.0 - col) * round * round * 0.42 * max(facing, 0.0);
	col *= 1.0 - 0.20 * round * max(-facing, 0.0);
	float unit = max(ScreenInfo.y / 720.0, 0.75);
	float line = 1.0 - smoothstep(0.0, 1.5 * unit, abs(depth * px - 0.8 * unit));
	col += (1.0 - col) * line * (0.16 + 0.70 * pow(max(facing, 0.0), 1.5) + 0.44 * pow(max(-facing, 0.0), 2.0));

	col += (fract(sin(dot(frag, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
	fragColor = vec4(clamp(col, 0.0, 1.0), tint.a * a * v1zirCut()) * ColorModulator;
}
