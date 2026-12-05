#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:v1zir_gui.glsl>
#moj_import <v1zir:sdf_shapes.glsl>

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 localPos;
in vec4 shape;
in vec3 style;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

void main() {
	float d = v1zirShapeDistance(localPos, shape, style.z);
	float coverage = v1zirShapeCoverage(d, shape, style);
	if (coverage <= 0.0) discard;
	int flags = int(style.y);
	bool clear = (flags & V1ZIR_CLEAR) != 0;
	bool frosted = (flags & V1ZIR_FROSTED) != 0;
	bool liquid = (flags & V1ZIR_LIQUID) != 0;
	// How much of the shape this draw covers: all of it but for a pane's edge, which fades out towards the face.
	float reach = 1.0;
	vec3 col;
	if (liquid && frosted) {
		// The face of a pane of glass (the click GUI's window; Sampler0: the world under the frost's blur). What is
		// behind shows through in its own colours, its bright parts held down and a smoky tint over it, so white text
		// reads on any world; a faint milky haze lies on the frost, and a dark world is lifted a little by the light
		// the frost catches, so the pane never turns into a black hole. The frost's fine grain is fixed to the pane.
		// Its polished edge is drawn over it next (below).
		vec3 c = texture(Sampler0, gl_FragCoord.xy * ScreenInfo.zw).rgb;
		float l = dot(c, LUMA);
		c *= 1.0 - 0.42 * smoothstep(0.35, 1.0, l);
		c = mix(c, vertexColor.rgb, vertexColor.a);
		c = mix(c, vec3(0.86, 0.89, 0.93), 0.035);
		c = mix(c, vec3(0.55, 0.58, 0.64), (1.0 - smoothstep(0.03, 0.3, l)) * 0.12);
		c += v1zirGrain((localPos + shape.xy + 4.0) * GuiTime.y) * 0.012;
		col = c;
	} else if (liquid && clear) {
		// The pane's polished edge (Sampler0: the frame behind, sharp), over its face: a rounded bevel about as wide as
		// the corner radius, clear where the face is frosted, the frost showing again further in. Like a lens it bends
		// the world in from further inside, the more the steeper it gets towards the rim, and splits its colours a
		// little there. The steeper it is, the more it reflects of what is around it (Fresnel): the bright sky above
		// along the top, the darker world below along the bottom, evenly round the corners (no light gathers at one).
		vec2 hs = shape.xy;
		float side = min(hs.x, hs.y);
		float band = clamp(shape.z * 0.9, 3.0, min(14.0, side * 0.5));
		float corner = min(max(min(shape.z, side), band), side);
		float inside = max(0.0, -v1zirRoundBox(localPos, hs, corner));
		if (inside >= band) discard;
		float t = 1.0 - inside / band;
		vec2 n = v1zirRoundBoxNormal(localPos, hs, corner);
		vec2 shift = vec2(-n.x, n.y) * t * t * band * 0.6 * GuiTime.y;
		vec2 px = ScreenInfo.zw;
		vec3 c;
		c.r = texture(Sampler0, (gl_FragCoord.xy + shift) * px).r;
		c.g = texture(Sampler0, (gl_FragCoord.xy + shift * 1.04) * px).g;
		c.b = texture(Sampler0, (gl_FragCoord.xy + shift * 1.08) * px).b;
		float l = dot(c, LUMA);
		c *= 1.0 - 0.42 * smoothstep(0.35, 1.0, l);
		c = mix(c, vertexColor.rgb, vertexColor.a);
		vec3 around = mix(vec3(0.1, 0.1, 0.11), vec3(0.93, 0.95, 0.98), 0.5 - 0.5 * n.y);
		c = mix(c, around, 0.03 + 0.42 * pow(t, 7.0));
		// The thin line of light along the very rim, the same all round.
		c += (1.0 - smoothstep(0.0, 1.2, -d)) * 0.07;
		col = c;
		reach = smoothstep(0.0, 0.9, t);
	} else if (liquid) {
		// Liquid glass (Sampler0: the frame behind, sharp): a thick clear lens. Over a band along its edge it bends the
		// world in from further inside, more the nearer the rim, splitting its colours there a little; its middle
		// magnifies it slightly. Dark worlds behind it are lifted and bright ones held down, so what is on it reads on
		// any background; the tint lies thin over it. The rim is one even bright line all round with a soft light along
		// the top: nothing gathers at the corners (a light from one side lit them up as bright arcs, like horns).
		vec2 hs = shape.xy;
		float side = min(hs.x, hs.y);
		float band = clamp(side * 0.5, 3.0, 20.0);
		float corner = min(max(min(shape.z, side), band), side);
		float inside = max(0.0, -v1zirRoundBox(localPos, hs, corner));
		float t = clamp(1.0 - inside / band, 0.0, 1.0);
		float bend = t * t * (3.0 - 2.0 * t) * t;
		vec2 n = v1zirRoundBoxNormal(localPos, hs, corner);
		float scale = GuiTime.y;
		vec2 shift = vec2(-n.x, n.y) * bend * band * 0.55 * scale + vec2(-localPos.x, localPos.y) * 0.03 * scale;
		vec2 px = ScreenInfo.zw;
		vec3 c;
		c.r = texture(Sampler0, (gl_FragCoord.xy + shift) * px).r;
		c.g = texture(Sampler0, (gl_FragCoord.xy + shift * 1.03) * px).g;
		c.b = texture(Sampler0, (gl_FragCoord.xy + shift * 1.06) * px).b;
		float l = dot(c, LUMA);
		c = c * (1.0 - 0.22 * smoothstep(0.5, 1.0, l)) + (1.0 - smoothstep(0.0, 0.4, l)) * 0.07;
		c = mix(c, vertexColor.rgb, vertexColor.a);
		// The rim: the same all round, corners included.
		c = mix(c, vec3(1.0), pow(t, 6.0) * 0.22);
		vec2 p = (localPos + hs) / max(2.0 * hs, vec2(1.0));
		// A soft light lying across the top half, fading towards the sides, never brighter at a corner.
		c += (1.0 - smoothstep(0.0, 0.55, p.y)) * (1.0 - smoothstep(0.3, 1.0, abs(p.x - 0.5) * 2.0)) * 0.06;
		c += (1.0 - smoothstep(0.0, 1.0, -d)) * 0.1;
		col = c;
	} else if (clear || frosted) {
		// With MATTE a pane of glass with a rounded edge (panels, buttons); without, a flat strip of the glass that joins
		// the strips next to it without a seam (the array list's rows). The edge's profile follows its own outline,
		// rounded at the corners at least as much as it is wide, so it bends evenly round them instead of creasing
		// along their diagonals.
		bool edge = (flags & V1ZIR_MATTE) != 0;
		// The melted shapes (a panel with its tab, the island with its bubble) take their edge from their own outline.
		bool joined = int(style.z) >= 16;
		vec2 hs = shape.xy;
		float side = min(hs.x, hs.y);
		float bevel = joined ? clamp(min(side, shape.z) * 0.8, 2.0, 6.0) : clamp(side * 0.8, 2.0, 9.0);
		float corner = min(max(min(shape.z, side), bevel), side);
		float t = edge ? clamp(1.0 + (joined ? d : v1zirRoundBox(localPos, hs, corner)) / bevel, 0.0, 1.0) : 0.0;
		float bend = t * t * t;
		vec2 n = joined ? v1zirShapeNormal(localPos, shape, style.z) : v1zirRoundBoxNormal(localPos, hs, corner);
		// The rounded edge bends the light like a lens: the world is drawn in from further inside, more towards the rim,
		// its colours split a little there as thick glass splits them.
		vec2 shift = vec2(-n.x, n.y) * bend * bevel * (clear ? 0.6 : 0.85) * GuiTime.y;
		vec2 px = ScreenInfo.zw;
		vec3 c;
		c.r = texture(Sampler0, (gl_FragCoord.xy + shift) * px).r;
		c.g = texture(Sampler0, (gl_FragCoord.xy + shift * 1.04) * px).g;
		c.b = texture(Sampler0, (gl_FragCoord.xy + shift * 1.08) * px).b;
		if (clear) {
			// Clear glass (Sampler0: the frame behind, sharp).
			c = mix(c, vertexColor.rgb, vertexColor.a);
		} else {
			// Frosted glass (Sampler0: the world under a light blur, so it is still made out): its bright parts held
			// down so what is on the pane stays readable, under a tint and a faint haze, with the frost's fine grain
			// fixed to the pane.
			float l = dot(c, LUMA);
			c = mix(vec3(l), c, 0.92) * (1.0 - 0.4 * smoothstep(0.4, 1.0, l));
			c = mix(c, vertexColor.rgb, vertexColor.a);
			c = mix(c, vec3(0.86, 0.89, 0.93), 0.03);
			// Over a dark backdrop the tinted pane would go black, a hole in the screen: the light caught in the frost
			// keeps it a pane of glass, the darker behind it the more (the Dynamic Island at night, in caves).
			float dim = 1.0 - smoothstep(0.03, 0.3, l);
			c = mix(c, vec3(0.58, 0.61, 0.67), dim * 0.13);
			// The grain follows the screen on strips (rows of different widths must not show where they meet).
			c += v1zirGrain(edge ? (localPos + hs + 4.0) * GuiTime.y : gl_FragCoord.xy) * 0.01;
		}
		if (edge) {
			// The edge: it reflects more than it lets through (a thin bright rim all round, Fresnel), catches the
			// light where it faces it (the top left) and is in its own shadow across from it, as a thick pane is;
			// and the light that falls on the pane from the top left glares softly off it there.
			vec2 p = (localPos + hs) / max(2.0 * hs, vec2(1.0));
			float facing = dot(n, vec2(-0.6, -0.8));
			float rim = smoothstep(0.3, 1.0, t);
			c = mix(c, vec3(1.0), pow(t, 5.0) * (clear ? 0.22 : 0.26));
			c += rim * pow(max(facing, 0.0), 3.0) * (clear ? 0.4 : 0.34);
			c *= 1.0 - rim * pow(max(-facing, 0.0), 3.0) * 0.14;
			float glare = 1.0 - smoothstep(0.0, 0.75, length((p - vec2(0.1, 0.0)) * vec2(1.0, 1.7)));
			c += glare * glare * (clear ? 0.04 : 0.06);
			// The thin bright line of the very edge.
			c += (1.0 - smoothstep(0.0, 1.0, -d)) * 0.1;
		}
		col = c;
	} else {
		// Black glass (Sampler0: the blurred world): the blur, a little desaturated and with bright skies pulled down,
		// under the tint. No grain and no veil: the surface is clean.
		vec3 backdrop = texture(Sampler0, gl_FragCoord.xy * ScreenInfo.zw).rgb;
		float l = dot(backdrop, LUMA);
		backdrop = mix(vec3(l), backdrop, 0.8) * (1.0 - 0.35 * smoothstep(0.45, 1.0, l));
		col = mix(backdrop, vertexColor.rgb, vertexColor.a);
		// Its inner edge catches a faint light, brighter at the top.
		if ((flags & V1ZIR_MATTE) != 0) {
			float v = clamp((localPos.y + shape.y) / max(2.0 * shape.y, 1.0), 0.0, 1.0);
			float inner = 1.0 - smoothstep(0.5, 2.5, -d);
			col += inner * mix(0.035, 0.0, v);
		}
	}
	if ((flags & V1ZIR_LIT) != 0) col += v1zirCursorLight(gl_FragCoord.xy, 150.0) * 0.04;
	// Half a step of dither against banding: below what the eye can see as grain.
	col += v1zirGrain(gl_FragCoord.xy) * (1.0 / 255.0);
	// Vertex alpha is the tint strength; the fade of the whole panel arrives in the thickness channel.
	float fade = clamp(style.x / 16.0, 0.0, 1.0);
	fragColor = vec4(col, coverage * fade * reach) * ColorModulator;
}
