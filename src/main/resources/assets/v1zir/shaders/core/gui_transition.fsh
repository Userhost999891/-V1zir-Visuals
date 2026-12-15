#version 150

#moj_import <v1zir:transition.glsl>

// The click GUI window captured into Sampler0 (premultiplied), composited over the frame.
// Mode 0 is the 3D window: a pane of glass with a little thickness, hanging in front of the eye as the world's
// camera sees it (Center, AxisX, AxisY). Every pixel casts its ray at the pane. Where the ray meets the face it
// shows the window, lit a little by a light up and to the left, with a soft sheen that glides over it as it turns
// and a bright bevel along its upper rims; where the ray meets the side of the pane, the lit glass of its edge;
// around it, the pane's soft shadow. Mode 1 fades the window out, 2 draws only the backdrop (under the shatter
// shards). Closing modes also fade the blurred, dimmed backdrop.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 texCoord;

out vec4 fragColor;

vec4 window(vec2 p) {
	vec2 uv = transitionUv(p);
	if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) return vec4(0.0);
	return textureLod(Sampler0, uv, 0.0);
}

// Catmull-Rom from nine bilinear taps: text stays sharp while the window stands near its own size and moves by
// parts of a pixel.
vec4 windowSharp(vec2 p) {
	vec2 uv = transitionUv(p);
	if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) return vec4(0.0);
	vec2 at = uv * Screen.xy;
	vec2 t1 = floor(at - 0.5) + 0.5;
	vec2 f = at - t1;
	vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f));
	vec2 w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
	vec2 w2 = f * (0.5 + f * (2.0 - 1.5 * f));
	vec2 w3 = f * f * (-0.5 + 0.5 * f);
	vec2 w12 = w1 + w2;
	vec2 t0 = (t1 - 1.0) * Screen.zw;
	vec2 t3 = (t1 + 2.0) * Screen.zw;
	vec2 t12 = (t1 + w2 / w12) * Screen.zw;
	vec4 c = textureLod(Sampler0, vec2(t0.x, t0.y), 0.0) * (w0.x * w0.y)
		+ textureLod(Sampler0, vec2(t12.x, t0.y), 0.0) * (w12.x * w0.y)
		+ textureLod(Sampler0, vec2(t3.x, t0.y), 0.0) * (w3.x * w0.y)
		+ textureLod(Sampler0, vec2(t0.x, t12.y), 0.0) * (w0.x * w12.y)
		+ textureLod(Sampler0, vec2(t12.x, t12.y), 0.0) * (w12.x * w12.y)
		+ textureLod(Sampler0, vec2(t3.x, t12.y), 0.0) * (w3.x * w12.y)
		+ textureLod(Sampler0, vec2(t0.x, t3.y), 0.0) * (w0.x * w3.y)
		+ textureLod(Sampler0, vec2(t12.x, t3.y), 0.0) * (w12.x * w3.y)
		+ textureLod(Sampler0, vec2(t3.x, t3.y), 0.0) * (w3.x * w3.y);
	c.a = clamp(c.a, 0.0, 1.0);
	c.rgb = clamp(c.rgb, vec3(0.0), vec3(c.a));
	return c;
}

// Signed distance to the window's outline (a rectangle with rounded corners) in its own pixels.
float outline(vec2 q, vec2 extent, float r) {
	vec2 d = abs(q) - extent + r;
	return min(max(d.x, d.y), 0.0) + length(max(d, 0.0)) - r;
}

vec2 outlineNormal(vec2 q, vec2 extent, float r) {
	vec2 g = vec2(outline(q + vec2(0.5, 0.0), extent, r) - outline(q - vec2(0.5, 0.0), extent, r),
		outline(q + vec2(0.0, 0.5), extent, r) - outline(q - vec2(0.0, 0.5), extent, r));
	return g / max(length(g), 1e-4);
}

vec4 pane(vec2 p) {
	// Towards the light: up, to the left and a little towards the eye.
	vec3 light = normalize(vec3(-0.45, -0.75, -0.5));
	vec3 ax = AxisX.xyz;
	vec3 ay = AxisY.xyz;
	vec3 an = cross(ax, ay);
	vec3 ray = vec3(p - Screen.xy * 0.5, Shape.y);
	vec3 view = normalize(ray);
	vec3 c = Center.xyz;
	float th = max(Center.w, 0.0) * 0.5;
	vec2 extent = Rect.zw * 0.5;
	float r = min(Shape.x, min(extent.x, extent.y));
	// The ray in the pane's own frame: across, down and through it.
	vec3 o = vec3(dot(-c, ax), dot(-c, ay), dot(-c, an));
	vec3 d = vec3(dot(ray, ax), dot(ray, ay), dot(ray, an));
	float dz = abs(d.z) < 1e-5 ? 1e-5 : d.z;
	bool front = dz > 0.0;
	// It enters the pane through the face towards the eye and leaves through the other.
	float near = front ? -th : th;
	float t0 = (near - o.z) / dz;
	float t1 = (-near - o.z) / dz;
	vec2 q0 = o.xy + d.xy * t0;
	vec2 at = Rect.xy + extent + q0;
	vec2 foot = fwidth(at);
	bool sharp = AxisY.w > 0.5 && max(foot.x, foot.y) < 1.35;
	float sd = outline(q0, extent, r);

	// The face: the window as the GUI drew it (its own soft rim included); the back of the pane, should it turn round.
	vec4 face = vec4(0.0);
	if (t0 > 0.0) {
		if (front) face = sharp ? windowSharp(at) : window(at);
		else face = vec4(0.05, 0.05, 0.06, 1.0) * 0.96 * (1.0 - smoothstep(-0.5, 0.5, sd));
		vec3 normal = front ? -an : an;
		float rest = -light.z;
		float lit = clamp(dot(normal, light) / rest, 0.72, 1.12);
		float sheen = pow(max(dot(reflect(view, normal), light), 0.0), 6.0) * AxisX.w;
		vec2 g = outlineNormal(q0, extent, r);
		float bevel = (1.0 - smoothstep(0.0, 2.4, -sd)) * (1.0 - smoothstep(0.0, 0.8, sd)) * max(dot(g, normalize(light.xy)), 0.0);
		face.rgb = face.rgb * lit + vec3(sheen + 0.2 * bevel) * face.a;
	}

	// The edge: where the ray misses the face, it may still go into the side of the pane within its thickness
	// (t0 is where it enters the slab of the pane, t1 where it leaves it).
	vec4 edge = vec4(0.0);
	float len = max(length(d.xy), 1e-4);
	float span = (t1 - t0) * len;
	if (th > 0.0 && Edge.a > 0.0 && t1 > 0.0 && sd > 0.0 && sd < span + 1.5) {
		float t = max(t0, 0.0);
		float s = outline(o.xy + d.xy * t, extent, r);
		float first = s;
		float closest = s;
		bool hit = false;
		for (int i = 0; i < 32; i++) {
			t += max(s, 0.05) / len;
			if (t > t1) break;
			s = outline(o.xy + d.xy * t, extent, r);
			closest = min(closest, s);
			if (s < 0.05) {
				hit = true;
				break;
			}
		}
		// A ray that only grazes the side covers a part of its pixel (a ray going away from the pane covers none).
		float cover = hit ? 1.0 : closest < first - 0.01 ? clamp(1.0 - closest, 0.0, 1.0) : 0.0;
		if (cover > 0.0) {
			vec2 q = o.xy + d.xy * min(t, t1);
			vec2 g = outlineNormal(q, extent, r);
			vec3 normal = normalize(ax * g.x + ay * g.y);
			float diffuse = max(dot(normal, light), 0.0);
			float spec = pow(max(dot(reflect(view, normal), light), 0.0), 20.0);
			float fresnel = pow(1.0 - abs(dot(view, normal)), 2.0);
			vec3 col = Edge.rgb * (0.3 + 0.7 * diffuse) + vec3(0.5 * spec + 0.12 * fresnel);
			edge = vec4(min(col, vec3(1.0)), 1.0) * Edge.a * cover;
		}
	}

	// Its shadow, a little below it and soft, on what lies behind.
	float shadow = 0.0;
	if (Drop.z > 0.0) {
		vec3 rs = vec3(p - vec2(0.0, Drop.x) - Screen.xy * 0.5, Shape.y);
		float ds = dot(rs, an);
		if (abs(ds) > 1e-5) {
			float ts = (th - o.z) / ds;
			if (ts > 0.0) {
				vec2 qs = o.xy + vec2(dot(rs, ax), dot(rs, ay)) * ts;
				shadow = (1.0 - smoothstep(-Drop.y, Drop.y, outline(qs, extent, r))) * Drop.z;
			}
		}
	}

	vec4 col = face + edge * (1.0 - face.a);
	return col + vec4(0.0, 0.0, 0.0, shadow) * (1.0 - col.a);
}

void main() {
	vec2 p = vec2(gl_FragCoord.x, Screen.y - gl_FragCoord.y);
	int mode = int(Anim.z + 0.5);
	vec4 gui = vec4(0.0);
	// Outside the window only the backdrop is left to draw (the 3D window may reach anywhere).
	bool inside = all(greaterThan(p, Rect.xy - 4.0)) && all(lessThan(p, Rect.xy + Rect.zw + 4.0));
	if (mode == 0) {
		gui = pane(p);
	} else if (mode == 1 && inside) {
		vec2 c = Rect.xy + Rect.zw * 0.5;
		gui = window(c + (p - c) / Anim.w);
	}
	gui *= Anim.y;

	vec4 back = vec4(0.0);
	if (Backdrop.x > 0.0) {
		if (Backdrop.y > 0.5) {
			// Same treatment as the glass backdrop the open GUI draws (gui_glass.fsh), dimmed.
			vec3 b = texture(Sampler1, texCoord).rgb;
			float luma = dot(b, vec3(0.2126, 0.7152, 0.0722));
			b = mix(vec3(luma), b, 0.85) * (1.0 - 0.3 * smoothstep(0.45, 1.0, luma));
			back = vec4(mix(b, vec3(0.0), Backdrop.z), 1.0) * Backdrop.x;
		} else {
			back = vec4(0.0, 0.0, 0.0, Backdrop.z * Backdrop.x);
		}
	}
	fragColor = gui + back * (1.0 - gui.a);
}
