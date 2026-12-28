// Coverage of a glyph of the SDF font atlas (one channel, 0.5 on the glyph's edge) at uv: style.x moves the edge out
// (weight), style.y softens it. Five samples (supersampling) keep tiny text crisp instead of blurry.
float sdfCoverage(sampler2D atlas, vec2 uv, vec2 style) {
	vec2 dx = dFdx(uv) * 0.25;
	vec2 dy = dFdy(uv) * 0.25;
	float sd = texture(atlas, uv).r;
	float edge = 0.5 - style.x;
	float w = max(fwidth(sd) * 0.7, 1e-4) + style.y;
	float a = smoothstep(edge - w, edge + w, sd) * 0.5;
	a += smoothstep(edge - w, edge + w, texture(atlas, uv + dx + dy).r) * 0.125;
	a += smoothstep(edge - w, edge + w, texture(atlas, uv - dx - dy).r) * 0.125;
	a += smoothstep(edge - w, edge + w, texture(atlas, uv + dx - dy).r) * 0.125;
	a += smoothstep(edge - w, edge + w, texture(atlas, uv - dx + dy).r) * 0.125;
	return a;
}
