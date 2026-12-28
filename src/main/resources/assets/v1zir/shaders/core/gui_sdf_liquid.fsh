#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:v1zir_gui.glsl>
#moj_import <v1zir:sdf_text.glsl>
#moj_import <v1zir:plane.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec2 place;
in vec3 labFrom;
in vec3 labTo;
in vec3 labLight;
in vec2 alphas;
in vec2 glyphStyle;

out vec4 fragColor;

// Text in a liquid gradient (render/ui/LiquidTextElement): its two colours, and a soft light tint of them, flow
// through the letters like a liquid, softly and without an edge anywhere. The place on the text is bent by waves along
// the other axis, each moving at its own pace, so the colours do not just slide along but swell, thin out, curve and
// melt into each other as they go. place: in cap heights, across from the text's left and up from its baseline.
const float TAU = 6.2831853;
// Every speed below is a whole number of turns in LOOP seconds, so the time can be wrapped without a jump and stays
// precise however long the game runs.
const float LOOP = 120.0;
// The size of the flow: lower makes larger pools of each colour.
const float SCALE = 0.62;
// How much of the light tint comes through where it pools.
const float LIGHT = 0.38;

vec3 fromLab(vec3 lab) {
	float l = lab.x + 0.3963377774 * lab.y + 0.2158037573 * lab.z;
	float m = lab.x - 0.1055613458 * lab.y - 0.0638541728 * lab.z;
	float s = lab.x - 0.0894841775 * lab.y - 1.2914855480 * lab.z;
	l = l * l * l;
	m = m * m * m;
	s = s * s * s;
	vec3 c = clamp(vec3(
		4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
		-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
		-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s), 0.0, 1.0);
	return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(0.0031308, c));
}

void main() {
	float a = sdfCoverage(Sampler0, texCoord0, glyphStyle);
	if (a <= 0.0) discard;
	float t = TAU * mod(GuiTime.x, LOOP) / LOOP;
	vec2 p = place * SCALE;
	p.x += 0.55 * sin(1.9 * p.y + t * 7.0);
	p.y += 0.45 * sin(1.4 * p.x - t * 5.0 + 1.3);
	p.x += 0.30 * sin(2.8 * p.y - t * 10.0 + 2.9);
	p.y += 0.25 * sin(2.2 * p.x + t * 8.0 + 4.2);
	// From one colour to the other and back, drifting along the text, eased so neither ends in an edge.
	float f = 0.5 + 0.5 * sin(1.05 * p.x + 0.55 * p.y - t * 18.0);
	f = f * f * (3.0 - 2.0 * f);
	// Where the light tint pools, crossing the colours at another angle and pace.
	float g = 0.5 + 0.5 * sin(0.7 * p.x - 1.2 * p.y + t * 13.0 + 1.0);
	vec3 lab = mix(mix(labFrom, labTo, f), labLight, LIGHT * g * g * g);
	fragColor = vec4(fromLab(lab), mix(alphas.x, alphas.y, f) * a * v1zirCut()) * ColorModulator;
}
