#version 150

// Liquid glass of one widget, adapted from LiquidGlassMC (ReGlass) by RedxAx and Okil6 (MIT; see
// THIRD_PARTY_NOTICES.md and LICENSE-LiquidGlassMC.txt): its liquid_glass_gui.fsh, the optics of one widget with its
// default settings. ReGlass shades every widget of a screen in one full-screen pass; here each widget is its own quad
// (Render2D.reglass), so the field is that widget's alone and the glass is blended over what is drawn under it.
// All of ReGlass's lengths are framebuffer pixels, at any GUI scale; its UV unit (one framebuffer height) is H here.

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:v1zir_gui.glsl>

// The world behind the GUI, softened (BackdropBlur.softSetup): what ReGlass's 12 pixel Gaussian blur gives it.
uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 localPos;
in vec4 shape;
in vec3 style;

out vec4 fragColor;

// ReGlass's defaults (ReGlassConfig): refraction thickness, factor and dispersion, Fresnel and glare range and
// hardness, and how far hover and focus grow a widget.
const float REF_THICKNESS = 20.0;
const float REF_FACTOR = 1.4;
const float REF_DISPERSION = 7.0;
const float FRESNEL_RANGE = 30.0;
const float FRESNEL_HARDNESS = 0.2;
const float FRESNEL_FACTOR = 0.2;
const float GLARE_RANGE = 30.0;
const float GLARE_HARDNESS = 0.2;
const float HOVER_GROW = 1.5;
const float FOCUS_GROW = 2.5;

// ReGlass's sdgBox: the distance to a box with a radius per corner and its gradient (the outward normal). p and b
// are in any one unit, ra holds the radii of the corners at +x+y, +x-y, -x+y and -x-y.
vec3 sdgBox(vec2 p, vec2 b, vec4 ra) {
	ra.xy = p.x > 0.0 ? ra.xy : ra.zw;
	float r = p.y > 0.0 ? ra.x : ra.y;
	vec2 w = abs(p) - (b - r);
	vec2 s = vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
	float g = max(w.x, w.y);
	vec2 q = max(w, 0.0);
	float l = length(q);
	float dist = g > 0.0 ? l - r : g - r;
	vec2 n = g > 0.0 ? q / max(l, 1e-6) : (w.x > w.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
	return vec3(dist, s * n);
}

// ReGlass's Fresnel and glare profile: 1 at the rim, gone some pixels in (d: signed distance in framebuffer pixels).
float rimProfile(float d, float range, float hardness) {
	return clamp(pow(max(1.0 + d / 1500.0 * pow(500.0 / range, 2.0) + hardness, 0.0), 5.0), 0.0, 1.0);
}

vec3 sampleAt(vec2 frag) {
	return texture(Sampler0, frag * ScreenInfo.zw).rgb;
}

void main() {
	float scale = GuiTime.y;
	float H = ScreenInfo.y;
	// Corner mask (1 top left, 2 top right, 4 bottom right, 8 bottom left; 0 all): the cut ends of a slider's track
	// are square.
	int mask = int(style.z + 0.5);
	float r = min(shape.z, min(shape.x, shape.y));
	vec4 corner = vec4(r);
	if (mask != 0) {
		corner = vec4((mask & 1) != 0 ? r : 0.0, (mask & 2) != 0 ? r : 0.0, (mask & 4) != 0 ? r : 0.0, (mask & 8) != 0 ? r : 0.0);
	}
	// In framebuffer pixels with y up (gl_FragCoord's), as ReGlass works: GUI space has y down, so its bottom corners
	// are the ones at -y.
	vec2 p = vec2(localPos.x, -localPos.y) * scale;
	vec2 b = shape.xy * scale;
	vec4 ra = vec4(corner.y, corner.z, corner.x, corner.w) * scale;
	vec3 g = sdgBox(p, b, ra);
	float hover = clamp(shape.w / 100.0, 0.0, 1.0);
	float focus = clamp(style.y / 100.0, 0.0, 1.0);
	float merged = g.x - (HOVER_GROW * hover + FOCUS_GROW * focus);
	// ReGlass's edge: a smoothstep over a thousandth of the framebuffer's height each way.
	float aa = max(0.001 * H, 0.5);
	float body = 1.0 - smoothstep(-aa, aa, merged);
	if (body <= 0.0) discard;

	vec2 normal = g.yz;
	float nlen = length(normal);
	if (nlen > 1e-6) normal /= nlen;
	vec2 frag = gl_FragCoord.xy;

	// Refraction: a ray through a rounded glass edge REF_THICKNESS deep is bent in towards the middle, the more the
	// nearer the rim; past that depth the glass is flat and nothing bends.
	float nmerged = -merged;
	float xR = 1.0 - nmerged / REF_THICKNESS;
	float thetaI = asin(clamp(xR * xR, 0.0, 1.0));
	float thetaT = asin(clamp(sin(thetaI) / REF_FACTOR, -1.0, 1.0));
	float edgeFactor = nmerged >= REF_THICKNESS ? 0.0 : -tan(thetaT - thetaI);
	vec2 refr = -normal * edgeFactor * 0.08 * H;
	vec3 blurred = sampleAt(frag + refr);
	// Dispersion: red, green and blue bent by slightly different amounts.
	vec3 col = vec3(
		sampleAt(frag + refr * (1.0 - (0.985 - 1.0) * REF_DISPERSION)).r,
		blurred.g,
		sampleAt(frag + refr * (1.0 - (1.015 - 1.0) * REF_DISPERSION)).b);

	vec4 tint = vertexColor;
	col = mix(col, tint.rgb, tint.a * 0.8);
	// Fresnel: the rim reflects the light (white, under a little of the tint).
	float fresnel = rimProfile(merged, FRESNEL_RANGE, FRESNEL_HARDNESS);
	col = mix(col, mix(vec3(1.0), tint.rgb, tint.a * 0.5), fresnel * FRESNEL_FACTOR * 0.7 * nlen);
	// Glare along the rim.
	float glare = rimProfile(merged, GLARE_RANGE, GLARE_HARDNESS);
	col = mix(col, mix(blurred, tint.rgb, tint.a * 0.5), 0.25 * glare * nlen);

	// Hover: the glass lights up, most along its rim, which bends a little more and splits its colours along itself.
	if (hover > 0.0001) {
		float edgeProx = exp(-abs(merged) / 9.0);
		vec2 tangent = vec2(-normal.y, normal.x);
		float refBoost = 1.0 + 0.35 * hover * edgeProx;
		vec2 refrHover = -normal * edgeFactor * 0.08 * refBoost * H;
		vec2 chroma = tangent * 0.0008 * hover * edgeProx * H;
		vec3 subtle = vec3(
			sampleAt(frag + refrHover + chroma).r,
			sampleAt(frag + refrHover).g,
			sampleAt(frag + refrHover - chroma).b);
		col = clamp(col + mix(subtle, vec3(1.0), 0.08) * (0.15 + 0.35 * edgeProx) * hover, 0.0, 1.0);
	}

	// The global fade of the screen arrives in the thickness channel (Render2D.reglass).
	float fade = clamp(style.x / 16.0, 0.0, 1.0);
	fragColor = vec4(col, body * fade) * ColorModulator;
}
