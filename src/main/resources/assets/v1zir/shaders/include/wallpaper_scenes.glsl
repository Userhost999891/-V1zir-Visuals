// The drawn wallpapers of core/wallpaper.fsh: flowing sheets of colour (Liquid, Flow), a fan of petals (Bloom) and three
// landscapes that follow the hour of the day (Hills, Ridge, Lake). They need its noise functions and WallpaperParams.

// ---------------------------------------------------------------------------
//  Sheets of colour: Liquid and Flow
// ---------------------------------------------------------------------------

// A sheet of coloured glass or satin over the picture: everything below a long slow wave in a frame of its own, turned by an
// angle, so that sheets come in from every side. It is lit along its edge, deeper further in, with a soft shadow on what is
// behind it; the light on the edge comes and goes along it, as it does on glass.
// at: angle, offset, phase; wave: height, frequency, speed; look: how far in the colour deepens, how glossy the edge is.
vec3 sheet(vec3 col, vec2 p, float t, vec3 at, vec3 wave, vec3 rim, vec3 body, vec3 deep, vec2 look) {
	float c = cos(at.x), s = sin(at.x);
	vec2 q = vec2(c * p.x + s * p.y, -s * p.x + c * p.y);
	float a = q.x * wave.y + at.z + t * wave.z;
	float b = q.x * wave.y * 0.47 - at.z * 1.7 - t * wave.z * 0.6;
	float line = at.y + wave.x * (sin(a) + 0.55 * sin(b));
	float slope = wave.x * wave.y * (cos(a) + 0.2585 * cos(b));
	// How deep inside the sheet, negative outside.
	float d = (line - q.y) / sqrt(1.0 + slope * slope);
	if (d < 0.0) {
		vec3 under = mix(col * col, deep * 0.5, 0.35);
		col = mix(col, under, 0.52 * exp(d * 13.0) + 0.20 * exp(d * 3.2));
	}
	float cover = clamp(d * WallView.w / 1.4 + 0.5, 0.0, 1.0);
	if (cover <= 0.0) return col;
	float in_ = max(d, 0.0);
	float shine = 0.52 + 0.48 * sin(q.x * 2.6 + at.z * 2.0 + t * 0.07);
	vec3 face = mix(body, deep, 1.0 - exp(-in_ / look.x));
	face = mix(face, rim, (0.45 + 0.45 * shine) * exp(-in_ / (look.x * 0.17)));
	// The thin bright edge of a sheet lit from above, and a fainter second one inside it, as in thick glass.
	float inner = (in_ - 0.020) * 110.0;
	face += look.y * shine * (vec3(0.62) * exp(-in_ * 300.0) + rim * 0.16 * exp(-inner * inner));
	return mix(col, face, cover);
}

vec3 liquid(vec2 p, vec2 parallax, float t) {
	vec3 col = mix(vec3(0.035, 0.085, 0.235), vec3(0.235, 0.470, 0.880), smoothstep(-0.55, 0.62, p.y + 0.22 * p.x));
	col += vec3(0.55, 0.62, 0.78) * 0.55 * exp(-dot(p - vec2(0.45, 0.52), p - vec2(0.45, 0.52)) * 5.0);
	col = sheet(col, p + parallax * 0.004, t, vec3(0.42, 0.250, 0.4), vec3(0.085, 2.3, 0.050),
		vec3(0.62, 0.84, 1.00), vec3(0.24, 0.52, 0.96), vec3(0.060, 0.170, 0.560), vec2(0.28, 0.55));
	col = sheet(col, p + parallax * 0.008, t, vec3(-0.38, 0.120, 2.1), vec3(0.095, 2.0, -0.043),
		vec3(0.70, 0.80, 1.00), vec3(0.34, 0.42, 0.98), vec3(0.095, 0.110, 0.500), vec2(0.26, 0.60));
	col = sheet(col, p + parallax * 0.013, t, vec3(0.16, -0.050, 4.0), vec3(0.080, 2.6, 0.058),
		vec3(0.62, 0.95, 1.00), vec3(0.14, 0.62, 0.92), vec3(0.030, 0.150, 0.440), vec2(0.22, 0.70));
	col = sheet(col, p + parallax * 0.019, t, vec3(-0.22, -0.190, 5.4), vec3(0.075, 2.2, -0.050),
		vec3(0.86, 0.78, 1.00), vec3(0.48, 0.34, 0.95), vec3(0.120, 0.070, 0.400), vec2(0.22, 0.75));
	return sheet(col, p + parallax * 0.026, t, vec3(0.24, -0.340, 0.9), vec3(0.070, 2.5, 0.062),
		vec3(0.70, 0.90, 1.00), vec3(0.16, 0.38, 0.86), vec3(0.020, 0.045, 0.190), vec2(0.20, 0.80));
}

vec3 flow(vec2 p, vec2 parallax, float t) {
	vec3 col = mix(vec3(0.10, 0.05, 0.32), vec3(0.98, 0.42, 0.28), smoothstep(-0.7, 0.75, p.x * 0.55 + p.y));
	col = sheet(col, p + parallax * 0.004, t, vec3(0.62, 0.300, 1.3), vec3(0.110, 1.9, 0.046),
		vec3(1.00, 0.70, 0.36), vec3(0.98, 0.36, 0.22), vec3(0.78, 0.09, 0.26), vec2(0.30, 0.20));
	col = sheet(col, p + parallax * 0.008, t, vec3(0.95, 0.080, 3.0), vec3(0.120, 1.7, -0.040),
		vec3(1.00, 0.52, 0.50), vec3(0.93, 0.17, 0.36), vec3(0.52, 0.05, 0.40), vec2(0.30, 0.20));
	col = sheet(col, p + parallax * 0.013, t, vec3(0.34, -0.030, 5.1), vec3(0.100, 2.1, 0.052),
		vec3(0.98, 0.46, 0.76), vec3(0.72, 0.14, 0.62), vec3(0.27, 0.05, 0.50), vec2(0.28, 0.22));
	col = sheet(col, p + parallax * 0.019, t, vec3(0.72, -0.230, 0.2), vec3(0.090, 2.0, -0.046),
		vec3(0.64, 0.52, 1.00), vec3(0.34, 0.20, 0.92), vec3(0.08, 0.07, 0.46), vec2(0.28, 0.24));
	return sheet(col, p + parallax * 0.026, t, vec3(0.12, -0.330, 2.6), vec3(0.080, 2.4, 0.058),
		vec3(0.42, 0.80, 1.00), vec3(0.08, 0.42, 0.92), vec3(0.03, 0.08, 0.34), vec2(0.24, 0.26));
}

// ---------------------------------------------------------------------------
//  Bloom: a fan of petals
// ---------------------------------------------------------------------------

// How deep a point is inside a petal (negative outside) and how far along it lies, 0 at the foot to 1 at the tip.
vec2 petalAt(vec2 p, vec2 foot, float angle, float reach, float width) {
	float c = cos(angle), s = sin(angle);
	vec2 q = p - foot;
	q = vec2(c * q.x + s * q.y, -s * q.x + c * q.y);
	float along = q.x / reach;
	// The outline as an equation, over the length of its gradient: a distance good on the sides and round the tip.
	float k = clamp(along, 0.001, 1.6);
	float y = q.y / width;
	float round_ = pow(k, 1.24) * (1.0 - pow(k, 3.2));
	float f = round_ - y * y;
	float fx = (1.24 * pow(k, 0.24) - 4.44 * pow(k, 3.44)) / reach;
	float fy = -2.0 * y / width;
	return vec2(f / sqrt(fx * fx + fy * fy + 0.02), along);
}

vec3 bloom(vec2 p, vec2 parallax, float t) {
	float px = 1.4 / max(WallView.w, 1.0);
	vec2 foot = vec2(0.10, -0.66);
	float r = length(p - foot);
	vec3 col = mix(vec3(0.030, 0.150, 0.230), vec3(0.010, 0.030, 0.085), smoothstep(0.2, 1.5, r));
	col += vec3(0.05, 0.30, 0.34) * exp(-dot(p - vec2(-0.5, 0.35), p - vec2(-0.5, 0.35)) * 3.0) * 0.6;
	const int COUNT = 11;
	for (int i = 0; i < COUNT; i++) {
		float fi = float(i);
		float k = fi / float(COUNT - 1);
		// From the outermost at the back to the middle ones in front, left and right in turn.
		float side = mod(fi, 2.0) * 2.0 - 1.0;
		float fan = side * (1.0 - k) * 1.42 + 0.05 * side;
		float sway = 0.030 * sin(t * 0.11 + fi * 1.9) + 0.012 * sin(t * 0.23 + fi * 4.1);
		float angle = 1.5708 - fan - sway;
		vec2 at = petalAt(p + parallax * (0.004 + 0.022 * k), foot, angle, 1.16 - 0.30 * k + 0.02 * sin(t * 0.09 + fi), 0.245 - 0.035 * k);
		float d = at.x;
		float along = clamp(at.y, 0.0, 1.0);
		float outside = max(-d, 0.0);
		if (at.y > 0.0 && d < 0.0) col = mix(col, col * vec3(0.42, 0.32, 0.48), 0.72 * exp(-outside * 15.0));
		float cover = clamp(d / px + 0.5, 0.0, 1.0);
		if (cover <= 0.0 || at.y <= 0.0) continue;
		vec3 low = mix(vec3(0.36, 0.05, 0.42), vec3(0.80, 0.10, 0.34), k);
		vec3 high = mix(vec3(0.62, 0.40, 0.98), vec3(1.00, 0.66, 0.46), k);
		vec3 petal = mix(low, high, smoothstep(0.12, 1.0, along));
		// Curled towards the light: brighter to its edge, a soft crease down the middle.
		float in_ = max(d, 0.0);
		petal *= 0.84 + 0.28 * exp(-in_ * 9.0);
		petal += mix(high, vec3(1.0), 0.5) * (0.42 * exp(-in_ * 60.0) + 0.35 * exp(-in_ * 300.0)) * smoothstep(0.1, 0.8, along);
		// A little see-through, as petals are.
		col = mix(col, mix(petal, col, 0.16 * (1.0 - k)), cover);
	}
	return col;
}

// ---------------------------------------------------------------------------
//  Landscapes that follow the hour: Hills, Ridge and Lake
// ---------------------------------------------------------------------------

// The colours of an hour: the sky from the zenith down to the horizon, the glow round the sun or moon, light and shadow on the
// land, the mist in its valleys, where the sun (at night the moon) stands, and how much of a night it is.
struct Day {
	vec3 zenith;
	vec3 middle;
	vec3 horizon;
	vec3 glowing;
	vec3 light;
	vec3 shadow;
	vec3 mist;
	vec2 sun;
	float night;
};

// The light at an hour of the day: night, dawn, day and dusk run into each other.
Day dayAt(float hour) {
	float high = sin((hour - 6.0) / 12.0 * 3.14159);
	float day = smoothstep(0.08, 0.52, high);
	float night = 1.0 - smoothstep(-0.26, 0.04, high);
	float evening = step(12.0, hour);
	Day d;
	d.zenith = mix(mix(mix(vec3(0.190, 0.270, 0.610), vec3(0.150, 0.150, 0.440), evening), vec3(0.080, 0.300, 0.760), day), vec3(0.014, 0.028, 0.098), night);
	d.middle = mix(mix(mix(vec3(0.800, 0.560, 0.720), vec3(0.740, 0.300, 0.500), evening), vec3(0.360, 0.620, 0.940), day), vec3(0.044, 0.084, 0.220), night);
	d.horizon = mix(mix(mix(vec3(1.000, 0.780, 0.600), vec3(1.000, 0.560, 0.320), evening), vec3(0.740, 0.880, 0.980), day), vec3(0.120, 0.200, 0.390), night);
	d.glowing = mix(mix(vec3(1.00, 0.70, 0.36), vec3(1.00, 0.97, 0.88), day), vec3(0.50, 0.62, 0.90), night);
	d.light = mix(mix(vec3(1.00, 0.70, 0.50), vec3(1.00, 0.98, 0.90), day), vec3(0.36, 0.48, 0.78), night);
	d.shadow = mix(mix(vec3(0.200, 0.160, 0.400), vec3(0.130, 0.260, 0.430), day), vec3(0.022, 0.044, 0.120), night);
	d.mist = mix(mix(d.horizon, d.middle, 0.35), vec3(0.88, 0.94, 0.99), 0.35 * day);
	// The sun low by the horizon in the morning and in the evening, the moon up at night.
	float x = mix(-0.42, 0.46, evening);
	d.sun = mix(vec2(x, mix(0.060, 0.33, day)), vec2(0.42, 0.31), night);
	d.night = night;
	return d;
}

// The sky of an hour with its sun or moon, stars and high clouds; disc 0 leaves the disc out (in the water).
vec3 daySky(vec2 p, Day d, float base, float t, float disc) {
	float up = max(p.y - base, 0.0);
	vec3 col = mix(d.horizon, d.middle, smoothstep(0.0, 0.24, up));
	col = mix(col, d.zenith, smoothstep(0.10, 0.62, up));
	if (d.night > 0.01) {
		vec2 g = p * 30.0;
		vec4 h = wHash4(floor(g));
		float star = length(fract(g) - 0.2 - 0.6 * h.xy);
		col += mix(vec3(1.0, 0.90, 0.80), vec3(0.78, 0.86, 1.0), h.w) * d.night * smoothstep(0.70, 1.0, h.z) * exp(-star * star * 480.0)
			* (0.65 + 0.35 * sin(t * (0.6 + h.w) + h.w * 40.0)) * smoothstep(0.02, 0.24, up);
	}
	// High thin clouds, lit from below when the sun is low.
	vec2 c = vec2(p.x * 1.15 + t * 0.005, up * 3.6 + 0.35 * p.x);
	float veil = wFbm(c + 0.6 * wFbm(c * 1.7 + 4.0, 3), 5);
	vec3 lit = mix(mix(d.horizon, vec3(1.0), 0.45), d.middle, 0.5 * d.night);
	col = mix(col, lit, smoothstep(0.52, 0.98, veil) * 0.62 * smoothstep(0.02, 0.26, up) * (1.0 - 0.80 * d.night));
	float r = length(p - d.sun);
	col += d.glowing * (0.34 * exp(-r * 3.6) + 0.30 * exp(-r * 10.0)) * (1.0 - 0.55 * d.night);
	float size = mix(0.030, 0.021, d.night);
	float edge = mix(0.010, 1.5 / max(WallView.w, 1.0), d.night);
	vec3 face = mix(mix(vec3(1.0, 0.97, 0.90), d.glowing, 0.12), vec3(0.93, 0.95, 1.0), d.night);
	// The moon's faint seas.
	face *= 1.0 - 0.16 * d.night * smoothstep(0.45, 0.70, wFbm((p - d.sun) * 46.0 + 9.0, 3));
	col = mix(col, face, disc * (1.0 - smoothstep(size - edge, size + edge, r)));
	return min(col, vec3(1.0));
}

vec3 hills(vec2 p, vec2 parallax, float t, float hour) {
	Day d = dayAt(hour);
	const float BASE = 0.02;
	float px = WallView.w / 1.4;
	vec3 col = vec3(0.0);
	float open = 1.0;
	// From the nearest hill back: what one of them covers is not worked out again behind it.
	for (int i = 6; i >= 0 && open > 0.004; i--) {
		float fi = float(i);
		float k = fi / 6.0;
		float x = p.x + parallax.x * (0.003 + 0.030 * k) + fi * 2.37;
		float f = mix(3.4, 1.25, k);
		float amp = mix(0.020, 0.085, k);
		float a1 = x * f + fi * 1.7;
		float a2 = x * f * 2.17 + fi * 4.1;
		float inside = BASE + 0.012 - 0.030 * fi - 0.285 * k * k + amp * (0.72 * sin(a1) + 0.28 * sin(a2)) - p.y;
		float cover = clamp(inside * px + 0.5, 0.0, 1.0);
		if (cover <= 0.0) continue;
		float slope = amp * f * (0.72 * cos(a1) + 0.6076 * cos(a2));
		// Each hill bulges towards the viewer: its face turns from the crest down.
		float down = inside / mix(0.10, 0.34, k);
		vec3 n = normalize(vec3(-slope * 1.7, 0.55 + 0.45 * exp(-down * 2.0), 0.72 * (1.0 - exp(-down * 1.6)) + 0.12));
		vec3 to = normalize(vec3(d.sun.x - p.x, 0.42 + 0.5 * (1.0 - d.night), -0.35));
		float lit = clamp(dot(n, to) * 0.5 + 0.5, 0.0, 1.0);
		float grain = wFbm(vec2(x * mix(26.0, 9.0, k), inside * mix(90.0, 30.0, k) + fi * 7.0), 3);
		float bands = wFbm(vec2(x * 1.7 + inside * 2.0, inside * 5.0 + fi * 3.0), 3);
		vec3 grass = mix(vec3(0.20, 0.40, 0.13), vec3(0.62, 0.68, 0.22), smoothstep(0.30, 0.75, bands));
		grass *= 0.86 + 0.28 * grain;
		vec3 land = grass * (d.shadow * 0.75 + d.light * pow(lit, 1.7) * mix(1.15, 0.55, d.night));
		land += d.light * exp(-inside * mix(120.0, 46.0, k)) * 0.16;
		// The distance fades into the haze, which also lies in the valleys.
		float haze = pow(1.0 - k, 1.35) * 0.86;
		land = mix(land, d.mist, haze * (0.62 + 0.38 * smoothstep(0.0, mix(0.05, 0.20, k), inside)));
		col += land * cover * open;
		open *= 1.0 - cover;
	}
	if (open > 0.004) col += daySky(p, d, BASE, t, 1.0) * open;
	return col;
}

// A mountain range's crest: sharp ridges in five sizes.
float ridgeLine(float x, float seed) {
	float sum = 0.0;
	float amp = 0.5;
	float f = 1.0;
	for (int i = 0; i < 5; i++) {
		float n = wNoise(vec2(x * f + seed * 17.3, seed * 3.1 + float(i) * 9.7));
		sum += amp * (1.0 - abs(2.0 * n - 1.0));
		amp *= 0.46;
		f *= 2.13;
	}
	return sum;
}

// Ranges of mountains one behind the other in the mist, the sky over them (disc 0: without the sun's disc).
vec3 mountains(vec2 p, vec2 parallax, Day d, float base, float t, int count, float disc) {
	float px = WallView.w / 1.4;
	vec3 col = vec3(0.0);
	float open = 1.0;
	for (int i = count - 1; i >= 0 && open > 0.004; i--) {
		float fi = float(i);
		float k = fi / float(count - 1);
		float tall = mix(0.250, 0.310, k);
		// The highest the range can reach: above it there is nothing to work out.
		float foot = base - 0.020 - 0.095 * fi - 0.36 * tall - p.y;
		if (foot + tall * 0.93 < 0.0) continue;
		float x = p.x + parallax.x * (0.003 + 0.022 * k);
		float f = mix(1.75, 0.90, k);
		float inside = foot + tall * ridgeLine(x * f + fi * 3.3, fi + 1.0);
		float cover = clamp(inside * px + 0.5, 0.0, 1.0);
		if (cover <= 0.0) continue;
		// Spurs run down from the crest, one side of each in the light.
		vec2 g = vec2(x * f * 3.1 + 0.9 * inside + fi * 5.0, inside * f * 2.2);
		float spur = wFbm(g + vec2(0.05, 0.0), 3) - wFbm(g - vec2(0.05, 0.0), 3);
		float side = clamp((d.sun.x - p.x) * 2.5, -1.0, 1.0);
		float face = 0.5 + 0.5 * clamp(-spur * side * 9.0 + 0.25, -1.0, 1.0);
		vec3 land = mix(d.shadow * 0.62, mix(d.shadow, d.light, 0.45), face * mix(0.55, 0.26, k) * (0.45 + 0.55 * exp(-inside * 7.0)));
		// Light on the crest, mist in the valleys; the far ranges go over into the haze.
		land += d.light * exp(-inside * 70.0) * 0.09;
		float haze = 0.80 * pow(1.0 - k, 1.1);
		float drift = 0.09 * (wFbm(vec2(x * 2.0 - t * 0.012, fi * 4.0 + inside * 3.0), 3) - 0.5);
		float valley = smoothstep(0.0, mix(0.17, 0.34, k), inside + drift);
		col += mix(land, d.mist, clamp(haze + valley * mix(0.62, 0.34, k), 0.0, 0.96)) * cover * open;
		open *= 1.0 - cover;
	}
	if (open > 0.004) col += daySky(p, d, base, t, disc) * open;
	return col;
}

vec3 ridge(vec2 p, vec2 parallax, float t, float hour) {
	return mountains(p, parallax, dayAt(hour), 0.060, t, 6, 1.0);
}

vec3 lake(vec2 p, vec2 parallax, float t, float hour) {
	Day d = dayAt(hour);
	const float SHORE = -0.120;
	if (p.y > SHORE) return mountains(p, parallax, d, 0.075, t, 3, 1.0);
	float depth = SHORE - p.y;
	// Mirrored in the water, drawn out by ripples that grow towards the viewer.
	float row = log(depth + 0.012) * 26.0;
	float ripple = wNoise(vec2(p.x * 5.0 + t * 0.06, row + t * 0.55)) - 0.5;
	ripple += 0.6 * (wNoise(vec2(p.x * 13.0 - t * 0.05, row * 2.3 - t * 0.8)) - 0.5);
	vec2 q = vec2(p.x + ripple * 0.050 * (0.10 + depth * 2.4), SHORE + depth * 0.94 + ripple * 0.055 * (0.08 + depth * 2.6));
	q.y = max(q.y, SHORE + 0.001);
	vec3 col = mountains(q, parallax, d, 0.075, t, 3, 0.0);
	col = mix(col, d.zenith * 0.55 + d.shadow * 0.25, 0.12 + 0.46 * smoothstep(0.0, 0.42, depth));
	// The path of the sun on the water.
	float off = (p.x - d.sun.x) / (0.030 + 0.22 * depth);
	col += d.glowing * exp(-off * off) * smoothstep(0.05, 0.55, ripple + 0.22) * (0.75 - 0.30 * d.night) * exp(-depth * 1.5);
	return mix(col, d.mist, 0.55 * exp(-depth * 60.0));
}
