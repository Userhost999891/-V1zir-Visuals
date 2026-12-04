#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:v1zir_gui.glsl>
#moj_import <v1zir:sdf_text.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 colorFrom;
in vec4 colorTo;
in vec2 glyphStyle;
in float along;

out vec4 fragColor;

// Text that shines (render/ui/ShineTextElement). Its two colours flow along it, FLOW waves a second, and every PERIOD
// seconds a glint sweeps across it in SWEEP seconds, leaning like a reflection on glass: a narrow white core in a softer
// halo, the letters glowing a little around it as it passes. along: 0 at the text's lower left, 1 at its upper right.
const float TAU = 6.2831853;
const float FLOW = 0.2;
const float PERIOD = 3.6;
const float SWEEP = 1.2;
/** The glint's core and halo widths (in text widths). */
const float CORE = 0.055;
const float HALO = 0.18;
/** How far past the letters' edges the glow reaches (in the distance field: about four atlas pixels) and how bright. */
const float GLOW_REACH = 0.26;
const float GLOW = 0.7;

void main() {
	float a = sdfCoverage(Sampler0, texCoord0, glyphStyle);
	float time = GuiTime.x;
	float wave = 0.5 - 0.5 * cos((along * 0.8 - time * FLOW) * TAU);
	vec4 color = mix(colorFrom, colorTo, wave);
	float centre = mix(-0.4, 1.4, smoothstep(0.0, SWEEP, mod(time, PERIOD)));
	float d = along - centre;
	float core = exp(-d * d / (CORE * CORE));
	float halo = exp(-d * d / (HALO * HALO));
	color.rgb = mix(color.rgb, vec3(1.0), min(core * 0.85 + halo * 0.3, 1.0));
	float band = max(core, halo * 0.6);
	float edge = 0.5 - glyphStyle.x;
	float glow = smoothstep(edge - GLOW_REACH, edge, texture(Sampler0, texCoord0).r) * band * GLOW;
	float alpha = max(a, glow * glow);
	if (alpha <= 0.0) discard;
	fragColor = vec4(color.rgb, color.a * alpha) * ColorModulator;
}
