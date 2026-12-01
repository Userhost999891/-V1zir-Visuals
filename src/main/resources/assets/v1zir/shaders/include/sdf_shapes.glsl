// Signed distance helpers for the GUI shape pipelines (GUI space, y points down).

// rad: top-left, top-right, bottom-right, bottom-left
float v1zirCornerRadius(vec2 p, vec4 rad) {
	if (p.x < 0.0) return p.y < 0.0 ? rad.x : rad.w;
	return p.y < 0.0 ? rad.y : rad.z;
}

float v1zirRoundBox(vec2 p, vec2 halfSize, float r) {
	vec2 q = abs(p) - halfSize + r;
	return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

// The smaller of two distances, melted together where they come within k of each other (a round fillet between
// two shapes instead of a crease).
float v1zirSmoothMin(float a, float b, float k) {
	if (k <= 0.0) return min(a, b);
	float h = max(k - abs(a - b), 0.0) / k;
	return min(a, b) - h * h * k * 0.25;
}

// Two shapes melted into one (corner masks of 16 and up; ShapeElement.tabMask and bubbleMask). The quad's box is
// the whole of both.
// 16 to 79: a panel under a tab (bkclient's joined HUD headers): the tab is centred on the top, shape.w wide and
//   (mask - 16) / 2 tall; the panel starts 16/18 of the tab's height down and they melt over 3/18 of it.
// 80 to 126: the island's pill with a bubble at its right end (bkclient's Dynamic Dock): the pill is shape.w wide
//   from the box's left, the bubble a circle as tall as the box at its right end; they melt over (mask - 80) / 4.
float v1zirJoinedDistance(vec2 p, vec4 shape, int m) {
	vec2 hs = shape.xy;
	if (m < 80) {
		float tabH = float(m - 16) * 0.5;
		float bodyTop = tabH * (16.0 / 18.0);
		vec2 bodyHalf = vec2(hs.x, max(hs.y - bodyTop * 0.5, 0.0));
		float body = v1zirRoundBox(p - vec2(0.0, bodyTop * 0.5), bodyHalf, min(shape.z, min(bodyHalf.x, bodyHalf.y)));
		if (tabH < 0.5) return body;
		vec2 tabHalf = vec2(min(shape.w * 0.5, hs.x), tabH * 0.5);
		float tab = v1zirRoundBox(p - vec2(0.0, tabHalf.y - hs.y), tabHalf, min(shape.z, min(tabHalf.x, tabHalf.y)));
		// A small fillet where the tab stands on the panel: a wide one flared out like horns.
		return v1zirSmoothMin(body, tab, 3.0 * tabH / 18.0);
	}
	float r = hs.y;
	vec2 pillHalf = vec2(clamp(shape.w * 0.5, r, hs.x), hs.y);
	float pill = v1zirRoundBox(p - vec2(pillHalf.x - hs.x, 0.0), pillHalf, min(shape.z, pillHalf.y));
	float bubble = length(p - vec2(hs.x - r, 0.0)) - r;
	return v1zirSmoothMin(pill, bubble, float(m - 80) * 0.25);
}

// Distance to the shape described by the vertex data; corner mask bits: 1 TL, 2 TR, 4 BR, 8 BL (0 = all); 16 and up
// are the melted shapes above.
float v1zirShapeDistance(vec2 p, vec4 shape, float mask) {
	vec2 halfSize = shape.xy;
	float radius = min(shape.z, min(halfSize.x, halfSize.y));
	int m = int(mask);
	if (m >= 16) return v1zirJoinedDistance(p, shape, m);
	vec4 rad = vec4(radius);
	if (m != 0) {
		rad = vec4(
			(m & 1) != 0 ? radius : 0.0,
			(m & 2) != 0 ? radius : 0.0,
			(m & 4) != 0 ? radius : 0.0,
			(m & 8) != 0 ? radius : 0.0);
	}
	return v1zirRoundBox(p, halfSize, v1zirCornerRadius(p, rad));
}

// The outward normal of any shape at p, from its distance field (for the melted shapes, which have no closed form).
vec2 v1zirShapeNormal(vec2 p, vec4 shape, float mask) {
	vec2 g = vec2(
		v1zirShapeDistance(p + vec2(0.5, 0.0), shape, mask) - v1zirShapeDistance(p - vec2(0.5, 0.0), shape, mask),
		v1zirShapeDistance(p + vec2(0.0, 0.5), shape, mask) - v1zirShapeDistance(p - vec2(0.0, 0.5), shape, mask));
	float l = length(g);
	return l > 1e-5 ? g / l : vec2(0.0, -1.0);
}

// Mode flags on top of the shape kind in the low 3 bits (see ShapeElement).
const int V1ZIR_MATTE = 8;
const int V1ZIR_LIT = 16;
// Glass only: clear glass (the frame behind, sharp) and frosted glass (the blurred world), both with a rounded edge.
const int V1ZIR_CLEAR = 32;
const int V1ZIR_FROSTED = 64;
// Glass only: liquid glass, a thick clear lens (the frame behind, sharp, magnified a little and bent in over a wide edge).
const int V1ZIR_LIQUID = 128;

// Coverage for the given mode: 0 fill, 1 outline, 2 soft shadow / glow
float v1zirShapeCoverage(float d, vec4 shape, vec3 style) {
	float fw = max(fwidth(d), 1e-4);
	int mode = int(style.y) & 7;
	if (mode == 1) {
		float t = max(style.x, 0.0);
		float o = abs(d + t * 0.5) - t * 0.5;
		return clamp(0.5 - o / fw, 0.0, 1.0);
	}
	if (mode == 2) {
		float soft = max(shape.w, 0.5);
		float a = 1.0 - smoothstep(-soft * 0.35, soft, d);
		return a * a * (3.0 - 2.0 * a);
	}
	return clamp(0.5 - d / fw, 0.0, 1.0);
}

// Static grain of one framebuffer pixel in [-0.5, 0.5]: an integer hash, so it never crawls or bands
// and stays one device pixel fine at every GUI scale. It gives flat surfaces their matte feel.
float v1zirGrain(vec2 fragCoord) {
	uvec2 p = uvec2(fragCoord);
	uint h = p.x * 1597334677u ^ p.y * 3812015801u;
	h = (h ^ (h >> 16u)) * 2246822519u;
	h ^= h >> 13u;
	return float(h & 65535u) / 65535.0 - 0.5;
}
