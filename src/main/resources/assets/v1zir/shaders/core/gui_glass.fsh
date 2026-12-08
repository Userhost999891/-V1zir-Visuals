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
// Where the light falls from: above, a little from the left (GUI space, y down). The whole top edge catches it, so no
// corner lights up on its own as a bright arc.
const vec2 LIGHT = vec2(-0.3, -0.95);

// The frost (the Glass style's panes and panels): the world behind in its own colours, made richer than they are, as
// vibrant glass does, and its brightness held within a band, so white and dim text read over any world, a snowfield
// at noon or a cave at night (and the glass never turns into a black hole). The tint's alpha (Panel opacity) sets how
// far up the band reaches: the stronger, the darker the glass. A coloured tint (a chat bubble in the accent) colours
// it too; a smoky one only darkens it. lift raises the band (the brighter edge).
vec3 frost(vec3 c, float lift) {
	float l = dot(c, LUMA);
	c = max(vec3(l) + (c - vec3(l)) * 1.6, 0.0);
	float band = mix(0.06, max(0.1, 0.62 - 0.6 * vertexColor.a) + lift, l * 1.35 / (l + 0.35));
	vec3 f = vec3(band) + (c - vec3(l)) * clamp(band / max(l, 0.0001), 0.0, 1.25);
	float colourful = smoothstep(0.05, 0.4, max(vertexColor.r, max(vertexColor.g, vertexColor.b)));
	return mix(f, vertexColor.rgb, vertexColor.a * colourful);
}

// The light lying on the glass: a soft light from above over its top half, and a faint broad reflection across its
// top left, as a window's light lies on a pane.
vec3 surfaceLight(vec3 c, vec2 p, vec2 hs) {
	float top = (p.y + hs.y) / max(2.0 * hs.y, 1.0);
	c += (1.0 - smoothstep(0.0, 0.5, top)) * 0.025;
	float u = p.x / max(hs.x, 1.0) * 0.6 + p.y / max(hs.y, 1.0) * 0.4;
	float sheen = (u + 0.45) / 0.3;
	return c + exp(-sheen * sheen) * 0.02;
}

// The edge of the glass: n its outward normal, t how near the rim (0 where the edge begins, 1 at it), d the distance to
// the rim (GUI pixels, negative inside), k how much of it shows. The steeper it gets the more it reflects of the light
// around it (Fresnel), and its very rim is a thin line of light: bright where it faces the light (along the top), and
// again, fainter, across from it, where the light that came in leaves the glass (along the bottom). Under the click
// GUI's pointer the rim facing it lights up as well, as if the pointer were a small lamp held near the glass.
vec3 rim(vec3 c, vec2 n, float t, float d, float k) {
	c += (1.0 - c) * pow(t, 4.0) * 0.18 * k;
	float facing = dot(n, LIGHT);
	float spec = pow(max(facing, 0.0), 2.5) + 0.55 * pow(max(-facing, 0.0), 2.5);
	if (GuiTime.z >= 0.0) {
		vec2 v = vec2(GuiTime.z - gl_FragCoord.x, gl_FragCoord.y - GuiTime.w) / GuiTime.y;
		float dist = length(v);
		float near = 1.0 - smoothstep(0.0, 160.0, dist);
		spec += pow(max(dot(n, v / max(dist, 0.001)), 0.0), 2.0) * near * near * 1.2;
	}
	float line = 1.0 - smoothstep(0.0, 2.4, -d * GuiTime.y);
	c += (1.0 - c) * clamp(line * (0.12 + 0.6 * spec), 0.0, 1.0) * k;
	return c + smoothstep(0.55, 1.0, t) * spec * 0.12 * k;
}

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
		// The face of a pane of glass (the click GUI's window; Sampler0: the world under the frost's blur), frosted;
		// its fine grain is fixed to the pane. Its polished edge is drawn over it next (below).
		vec3 c = frost(texture(Sampler0, gl_FragCoord.xy * ScreenInfo.zw).rgb, 0.0);
		c = surfaceLight(c, localPos, shape.xy);
		c += v1zirGrain((localPos + shape.xy + 4.0) * GuiTime.y) * 0.012;
		col = c;
	} else if (liquid && clear) {
		// The pane's polished edge (Sampler0: the world behind, only softened), over its face: a rounded bevel about as
		// wide as the corner radius, the face showing again further in. Like a lens it bends the world in from further
		// inside, the more the steeper it gets towards the rim, and splits its colours a little there; it is frosted
		// as the face is, a little brighter (it catches more light), and its rim catches the light.
		vec2 hs = shape.xy;
		float side = min(hs.x, hs.y);
		float band = clamp(shape.z * 1.1, 3.0, min(16.0, side * 0.5));
		float corner = min(max(min(shape.z, side), band), side);
		float inside = max(0.0, -v1zirRoundBox(localPos, hs, corner));
		if (inside >= band) discard;
		float t = 1.0 - inside / band;
		vec2 n = v1zirRoundBoxNormal(localPos, hs, corner);
		vec2 shift = vec2(-n.x, n.y) * pow(t, 2.2) * band * 2.6 * GuiTime.y;
		vec2 px = ScreenInfo.zw;
		vec3 c;
		c.r = texture(Sampler0, (gl_FragCoord.xy + shift * 0.95) * px).r;
		c.g = texture(Sampler0, (gl_FragCoord.xy + shift) * px).g;
		c.b = texture(Sampler0, (gl_FragCoord.xy + shift * 1.05) * px).b;
		c = frost(c, 0.12);
		c = surfaceLight(c, localPos, hs);
		c = rim(c, n, t, d, 1.0);
		c += v1zirGrain((localPos + hs + 4.0) * GuiTime.y) * 0.012;
		col = c;
		reach = pow(smoothstep(0.0, 1.0, t), 0.7);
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
		float bevel = joined ? clamp(min(side, shape.z) * 0.8, 2.0, 6.0) : clamp(min(side * 0.75, max(shape.z, 3.0) * 1.2), 2.5, 16.0);
		float corner = min(max(min(shape.z, side), bevel), side);
		float t = edge ? clamp(1.0 + (joined ? d : v1zirRoundBox(localPos, hs, corner)) / bevel, 0.0, 1.0) : 0.0;
		vec2 n = joined ? v1zirShapeNormal(localPos, shape, style.z) : v1zirRoundBoxNormal(localPos, hs, corner);
		// The rounded edge bends the light like a lens: the world is drawn in from further inside, more towards the rim,
		// its colours split a little there as thick glass splits them.
		vec2 shift = vec2(-n.x, n.y) * pow(t, 2.2) * bevel * (clear ? 0.6 : 1.6) * GuiTime.y;
		vec2 px = ScreenInfo.zw;
		vec3 c;
		c.r = texture(Sampler0, (gl_FragCoord.xy + shift) * px).r;
		c.g = texture(Sampler0, (gl_FragCoord.xy + shift * 1.04) * px).g;
		c.b = texture(Sampler0, (gl_FragCoord.xy + shift * 1.08) * px).b;
		if (clear) {
			// Clear glass (Sampler0: the frame behind, sharp).
			c = mix(c, vertexColor.rgb, vertexColor.a);
		} else {
			// Frosted glass (Sampler0: the world under the frost's blur), its edge a little brighter (it catches more
			// light), with the frost's fine grain: fixed to the pane, or to the screen on strips (rows of different
			// widths must not show where they meet).
			c = frost(c, 0.12 * pow(smoothstep(0.0, 1.0, t), 0.7));
			c += v1zirGrain(edge ? (localPos + hs + 4.0) * GuiTime.y : gl_FragCoord.xy) * 0.012;
		}
		if (edge) {
			c = surfaceLight(c, localPos, hs);
			c = rim(c, n, t, d, clear ? 0.8 : 1.0);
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
