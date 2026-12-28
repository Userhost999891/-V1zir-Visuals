#version 150

// Liquid glass of one widget, adapted from LiquidGlassMC (ReGlass) by RedxAx and Okil6 (MIT; see
// THIRD_PARTY_NOTICES.md and LICENSE-LiquidGlassMC.txt): its liquid_glass_gui.fsh, the optics of one widget with its
// default settings. ReGlass shades every widget of a screen in one full-screen pass; here each widget is its own quad
// (Render2D.reglass), so the field is that widget's alone and the glass is blended over what is drawn under it.
// All of ReGlass's lengths are framebuffer pixels, at any GUI scale; its UV unit (one framebuffer height) is H here.

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:v1zir_gui.glsl>
#moj_import <v1zir:sdf_shapes.glsl>
#moj_import <v1zir:plane.glsl>

// The world behind the GUI, softened (what ReGlass's 12 pixel Gaussian blur gives it), and blurred as the Theme's blur
// strength says, for the frosted glass of the panes (BackdropBlur.glassSetup).
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec4 vertexColor;
in vec2 localPos;
flat in vec4 shape;
flat in vec3 style;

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
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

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

// The shapes that are parts of a circle and may be turned (Render2D.arcGlass and wheelGlass).
float roundDistance(vec2 at, bool wheel) {
	return wheel ? v1zirWheelDistance(at, shape, style.z / 100.0) : v1zirArcDistance(at, shape, shape.z, style.z * 0.5);
}

// How frosted the glass is here: 0 is ReGlass's clear glass, 1 shows only the blurred world.
float frosted = 0.0;

vec3 sampleAt(vec2 frag) {
	vec2 uv = frag * ScreenInfo.zw;
	vec3 c = texture(Sampler0, uv).rgb;
	return frosted > 0.0 ? mix(c, texture(Sampler1, uv).rgb, frosted) : c;
}

void main() {
	float scale = GuiTime.y;
	float H = ScreenInfo.y;
	// In framebuffer pixels with y up (gl_FragCoord's), as ReGlass works.
	vec2 p = vec2(localPos.x, -localPos.y) * scale;
	vec2 b = shape.xy * scale;
	int bits = int(style.z + 0.5);
	float frost;
	// How frosted a pane still is at its very rim: enough that what bends there does not stand out as a hard smudge.
	float rimFrost = 0.62;
	float hover = 0.0;
	float focus = 0.0;
	// Half of the glass's narrower side.
	float side = min(b.x, b.y);
	vec3 g;
	if (style.y > 143.5) {
		// A piece of a ring (from 144) or the emote wheel (from 160), the mode past that how frosted it is. They may be
		// turned: how the shape's own space runs across the screen says where up is.
		bool wheel = style.y > 159.5;
		frost = (style.y - (wheel ? 160.0 : 144.0)) / 7.0;
		vec2 ax = dFdx(localPos);
		vec2 ay = dFdy(localPos);
		float unitSquared = max(dot(ax, ax), 1e-8);
		float pixels = inversesqrt(unitSquared);
		vec2 n = vec2(
			roundDistance(localPos + vec2(0.4, 0.0), wheel) - roundDistance(localPos - vec2(0.4, 0.0), wheel),
			roundDistance(localPos + vec2(0.0, 0.4), wheel) - roundDistance(localPos - vec2(0.0, 0.4), wheel)) / 0.8;
		// Shorter where two shapes melt together: the surface is flat there and has no rim to catch the light.
		g = vec3(roundDistance(localPos, wheel) * pixels, vec2(dot(ax, n), dot(ay, n)) * pixels);
		p = vec2(dot(ax, localPos), dot(ay, localPos)) / unitSquared;
		b = vec2(shape.x * pixels);
		side = 0.5 * shape.z * pixels;
	} else if (style.y > 127.5) {
		// Two shapes melted into one (a panel with its tab, the island with its bubble; Render2D.meltedGlass): the mask is
		// the shape's, softness its other width, the mode past 128 how frosted it is.
		frost = (style.y - 128.0) / 7.0;
		vec2 n = v1zirShapeNormal(localPos, shape, style.z);
		g = vec3(v1zirShapeDistance(localPos, shape, style.z) * scale, n.x, -n.y);
	} else {
		// Corner mask (1 top left, 2 top right, 4 bottom right, 8 bottom left; 0 all): the cut ends of a slider's track
		// are square. GUI space has y down, so its bottom corners are the ones at -y.
		int mask = bits & 15;
		frost = float(bits >> 4) / 7.0;
		float r = min(shape.z, min(shape.x, shape.y));
		vec4 corner = vec4(r);
		if (mask != 0) {
			corner = vec4((mask & 1) != 0 ? r : 0.0, (mask & 2) != 0 ? r : 0.0, (mask & 4) != 0 ? r : 0.0, (mask & 8) != 0 ? r : 0.0);
		}
		g = sdgBox(p, b, vec4(corner.y, corner.z, corner.x, corner.w) * scale);
		hover = clamp(shape.w / 100.0, 0.0, 1.0);
		// Past the hundredths of focus: glass frosted right up to its rim (Render2D.FULL_FROST), its focus in twentieths.
		if (style.y > 102.0) {
			rimFrost = 1.0;
			focus = clamp((style.y - 104.0) / 20.0, 0.0, 1.0);
		} else {
			focus = clamp(style.y / 100.0, 0.0, 1.0);
		}
	}
	float merged = g.x - (HOVER_GROW * hover + FOCUS_GROW * focus);
	// ReGlass's edge: a smoothstep over a thousandth of the framebuffer's height each way.
	float aa = max(0.001 * H, 0.5) * v1zirFootprint(scale);
	float body = 1.0 - smoothstep(-aa, aa, merged);
	if (body <= 0.0) discard;

	vec2 normal = g.yz;
	float nlen = min(length(normal), 1.0);
	if (nlen > 1e-6) normal = normalize(normal);
	vec2 frag = gl_FragCoord.xy;

	// Refraction: a ray through a rounded glass edge REF_THICKNESS deep is bent in towards the middle, the more the
	// nearer the rim; past that depth the glass is flat and nothing bends. A pane's edge keeps its proportions at any GUI
	// scale, and is no wider than leaves a small one (a slot, a chat bubble) a calm middle.
	float nmerged = -merged;
	float unit = max(scale * 0.5, 1.0);
	float thickness = frost > 0.0 ? min(REF_THICKNESS * unit, 0.55 * side) : REF_THICKNESS;
	float xR = 1.0 - nmerged / thickness;
	float thetaI = asin(clamp(xR * xR, 0.0, 1.0));
	float thetaT = asin(clamp(sin(thetaI) / REF_FACTOR, -1.0, 1.0));
	float edgeFactor = nmerged >= thickness ? 0.0 : -tan(thetaT - thetaI);
	vec2 refr = v1zirSeen(-normal * edgeFactor * 0.08 * H, scale);
	// A pane is frosted behind what lies on it and turns clear towards its rim, where it bends the world like a lens; on a
	// small one the clear rim is narrower, so that its text has calm glass behind it.
	float clearRim = side * mix(0.3, 0.6, smoothstep(8.0, 20.0, side / scale));
	frosted = frost * mix(rimFrost, 1.0, smoothstep(0.0, min(1.5 * thickness, clearRim), nmerged));
	vec3 blurred = sampleAt(frag + refr);
	// Dispersion: red, green and blue bent by slightly different amounts.
	vec3 col = vec3(
		sampleAt(frag + refr * (1.0 - (0.985 - 1.0) * REF_DISPERSION)).r,
		blurred.g,
		sampleAt(frag + refr * (1.0 - (1.015 - 1.0) * REF_DISPERSION)).b);

	if (frost > 0.0) {
		// A pane's glass keeps the world's colours rich, holds a bright world (snow at noon) down and lifts a black one a
		// little, so that light text reads on it anywhere.
		float l = dot(col, LUMA);
		float held = mix(l, 0.24 + 0.36 * l, smoothstep(0.3, 0.9, l)) + 0.035 * (1.0 - smoothstep(0.0, 0.3, l));
		vec3 rich = max(vec3(l) + (col - vec3(l)) * 1.35, 0.0);
		col = mix(col, rich * (held / max(l, 0.001)), min(frost * 1.4, 1.0));
		if (l < 0.02) col += vec3(0.03) * frost;
	}
	vec4 tint = vertexColor;
	col = mix(col, tint.rgb, tint.a * 0.8);
	// Fresnel: the rim reflects the light (white, under a little of the tint).
	float fresnel = rimProfile(merged, FRESNEL_RANGE, FRESNEL_HARDNESS);
	col = mix(col, mix(vec3(1.0), tint.rgb, tint.a * 0.5), fresnel * FRESNEL_FACTOR * 0.7 * nlen);
	// Glare along the rim.
	float glare = rimProfile(merged, GLARE_RANGE, GLARE_HARDNESS);
	col = mix(col, mix(blurred, tint.rgb, tint.a * 0.5), 0.25 * glare * nlen);

	if (frost > 0.0) {
		// Light falls on it from above, a little from the left: a soft sheen under the top edge, and a thin line along the
		// very rim, brightest where it faces the light and, as the light leaves the glass again, opposite to it.
		float lit = min(frost * 1.4, 1.0);
		col += (1.0 - col) * 0.075 * exp(-(b.y - p.y) / (22.0 * scale)) * lit;
		float line = 1.0 - smoothstep(0.0, 1.5 * unit, abs(merged + 0.9 * unit));
		float facing = dot(normal, vec2(-0.42, 0.907));
		float light = 0.12 + 0.62 * pow(max(facing, 0.0), 2.5) + 0.36 * pow(max(-facing, 0.0), 2.5);
		col += (1.0 - col) * line * light * lit * nlen * nlen;
	}

	// Hover: the glass lights up, most along its rim, which bends a little more and splits its colours along itself.
	if (hover > 0.0001) {
		float edgeProx = exp(-abs(merged) / 9.0);
		vec2 tangent = vec2(-normal.y, normal.x);
		float refBoost = 1.0 + 0.35 * hover * edgeProx;
		vec2 refrHover = v1zirSeen(-normal * edgeFactor * 0.08 * refBoost * H, scale);
		vec2 chroma = v1zirSeen(tangent * 0.0008 * hover * edgeProx * H, scale);
		vec3 subtle = vec3(
			sampleAt(frag + refrHover + chroma).r,
			sampleAt(frag + refrHover).g,
			sampleAt(frag + refrHover - chroma).b);
		col = clamp(col + mix(subtle, vec3(1.0), 0.08) * (0.15 + 0.35 * edgeProx) * hover, 0.0, 1.0);
	}

	// The global fade of the screen arrives in the thickness channel (Render2D.reglass).
	float fade = clamp(style.x / 16.0, 0.0, 1.0);
	// Half a step of dither: the blurred world is smooth enough to band.
	if (frost > 0.0) col += (fract(sin(dot(frag, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
	fragColor = vec4(col, body * fade * v1zirCut()) * ColorModulator;
}
