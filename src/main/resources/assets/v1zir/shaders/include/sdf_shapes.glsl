// Signed distance helpers for the GUI shape pipelines (GUI space, y points down).

// rad: top-left, top-right, bottom-right, bottom-left
float v1zirCornerRadius(vec2 p, vec4 rad) {
	if (p.x < 0.0) return p.y < 0.0 ? rad.x : rad.w;
	return p.y < 0.0 ? rad.y : rad.z;
}

// Corners with continuous curvature ("smooth corners"): inside a corner the outline is a superellipse instead of a
// circular arc. Its curvature starts at zero where the straight side ends and grows towards the middle of the corner,
// so a side flows into its corner without the slight kink a circular arc leaves. Drawn 1.25 times the radius it reads
// as round as a circular corner of that radius. Corners that take up most of the side (pills, circles) turn back into
// circular arcs, so a pill keeps round ends and a circle stays a circle.
// Returns the corner's exponent (2 is a circle) and its size, for radius r on a box whose shorter half side is side.
vec2 v1zirCornerShape(float r, float side) {
	float smoothness = 1.0 - smoothstep(0.55, 0.95, r / max(side, 1e-4));
	return vec2(mix(2.0, 2.8, smoothness), min(r * mix(1.0, 1.25, smoothness), side));
}

float v1zirRoundBox(vec2 p, vec2 halfSize, float r) {
	vec2 corner = v1zirCornerShape(max(r, 0.0), min(halfSize.x, halfSize.y));
	float k = corner.y;
	if (k < 0.001) {
		// Square corners (also a box with no width or height, whose corners cannot be rounded).
		vec2 b = abs(p) - halfSize;
		return min(max(b.x, b.y), 0.0) + length(max(b, 0.0));
	}
	vec2 q = abs(p) - halfSize + k;
	if (q.x <= 0.0 || q.y <= 0.0) return max(q.x, q.y) - k;
	// The superellipse's level f is 1 on the outline; over the length of its gradient it is the distance near the
	// outline (exactly the distance for a circle), which is where edges, rims and their anti-aliasing need it.
	float n = corner.x;
	vec2 a = q / k;
	float f = pow(pow(a.x, n) + pow(a.y, n), 1.0 / n);
	vec2 g = pow(a / f, vec2(n - 1.0));
	return (f - 1.0) * k / length(g);
}

// Outward normal of v1zirRoundBox at p: straight out of the sides, following the corner's curve inside a corner.
vec2 v1zirRoundBoxNormal(vec2 p, vec2 halfSize, float r) {
	vec2 sgn = vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
	vec2 corner = v1zirCornerShape(max(r, 0.0), min(halfSize.x, halfSize.y));
	vec2 q = abs(p) - halfSize + corner.y;
	if (corner.y < 0.001 || q.x <= 0.0 || q.y <= 0.0) return (q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0)) * sgn;
	vec2 g = pow(q / max(q.x, q.y), vec2(corner.x - 1.0));
	return normalize(g) * sgn;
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

// A piece of a ring (Render2D.arc, arcGlass): shape.x the ring's outer radius, width its thickness, from twelve o'clock
// clockwise over shape.w degrees. Its ends are round (the degrees are between their centres) with corner 0, else cut
// straight (at those degrees) with corners of that radius, bent along the ring.
float v1zirArcDistance(vec2 p, vec4 shape, float width, float corner) {
	float aperture = radians(clamp(shape.w, 0.0, 360.0)) * 0.5;
	float ra = shape.x - width * 0.5;
	// Turned so that the middle of the piece is straight up.
	vec2 q = vec2(p.x, -p.y);
	q = vec2(q.x * cos(aperture) - q.y * sin(aperture), q.x * sin(aperture) + q.y * cos(aperture));
	q.x = abs(q.x);
	if (corner > 0.0) return v1zirRoundBox(vec2(atan(q.x, q.y) * ra, length(q) - ra), vec2(aperture * ra, width * 0.5), corner);
	vec2 sc = vec2(sin(aperture), cos(aperture));
	return (sc.y * q.x > sc.x * q.y ? length(q - sc * ra) : abs(length(q) - ra)) - width * 0.5;
}

// The emote wheel (Render2D.wheel, wheelGlass): a ring (shape.x its outer radius, shape.z its thickness) round a disc
// (shape.w its radius). Where they come near each other they melt into one, as the ring does on its way out of the disc
// when the wheel opens; and with drop above 0 the disc reaches out towards twelve o'clock, at 1 up to the ring.
float v1zirWheelDistance(vec2 p, vec4 shape, float drop) {
	float l = length(p);
	float inner = shape.x - shape.z;
	float ring = abs(l - inner - shape.z * 0.5) - shape.z * 0.5;
	float disc = l - shape.w;
	if (drop > 0.0) {
		float r = shape.w * 0.2;
		float at = mix(shape.w - 2.4 * r, inner - r - 3.0, drop);
		disc = v1zirSmoothMin(disc, length(p - vec2(0.0, -at)) - r, 1.4 * r);
	}
	return v1zirSmoothMin(disc, ring, 10.0);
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
// With FROSTED the face of a pane of glass (the blurred world), with CLEAR that pane's polished edge (the frame, sharp).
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
