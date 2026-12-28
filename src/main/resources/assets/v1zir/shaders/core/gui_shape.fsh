#version 150

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <v1zir:v1zir_gui.glsl>
#moj_import <v1zir:sdf_shapes.glsl>
#moj_import <v1zir:plane.glsl>

in vec4 vertexColor;
in vec2 localPos;
flat in vec4 shape;
flat in vec3 style;

out vec4 fragColor;

void main() {
	float d;
	float coverage;
	int kind = int(style.y) & 7;
	if (kind == 3) {
		// A piece of a ring, style.x thick; its corners' radius travels in the mask, in halves.
		d = v1zirArcDistance(localPos, shape, style.x, style.z * 0.5);
		coverage = clamp(0.5 - d / max(fwidth(d), 1e-4), 0.0, 1.0);
	} else if (kind == 4) {
		// The emote wheel: filled, or with a thickness a line of it just inside its outline.
		d = v1zirWheelDistance(localPos, shape, style.z / 100.0);
		coverage = style.x > 0.0 ? v1zirShapeCoverage(d, shape, vec3(style.x, 1.0, 0.0)) : clamp(0.5 - d / max(fwidth(d), 1e-4), 0.0, 1.0);
	} else {
		d = v1zirShapeDistance(localPos, shape, style.z);
		coverage = v1zirShapeCoverage(d, shape, style);
	}
	if (coverage <= 0.0) discard;
	vec4 color = vertexColor;
	int flags = int(style.y);
	if ((flags & V1ZIR_LIT) != 0) {
		// The cursor carries a soft light: rims catch most of it, surfaces brighten a little.
		float light = v1zirCursorLight(gl_FragCoord.xy, 120.0);
		if ((flags & 7) == 1) {
			color = vec4(mix(color.rgb, vec3(1.0), light * 0.5), color.a + (1.0 - color.a) * light * 0.3);
		} else {
			color = vec4(color.rgb + light * 0.07, color.a + (1.0 - color.a) * light * 0.05);
		}
	}
	// Matte surfaces are clean now: only half a step of dither against banding, below visible grain.
	if ((flags & V1ZIR_MATTE) != 0) color.rgb += v1zirGrain(gl_FragCoord.xy) * (1.0 / 255.0);
	fragColor = vec4(color.rgb, color.a * coverage * v1zirCut()) * ColorModulator;
}
