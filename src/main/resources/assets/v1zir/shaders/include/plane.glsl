// For the fragment shaders of the GUI pipelines, which also come in a variant for a GUI hung in the world
// (render/WorldPlane; V1ZIR_IN_WORLD, V1zirPipelines.inWorld). There a shape is seen in perspective: it is cut to its
// clip rectangle here, since a scissor can only cut along the screen's own axes, and an offset on the pane is turned
// into one on the screen. On the screen itself both leave everything as it is.
#ifdef V1ZIR_IN_WORLD
layout(std140) uniform V1zirPlane {
	// The clip rectangle on the pane, in GUI pixels: left, top, right, bottom.
	vec4 ClipRect;
};

// Where on the pane this fragment is, in GUI pixels.
in vec2 guiPos;

// How much of the fragment lies inside the clip rectangle, soft over one screen pixel.
float v1zirCut() {
	vec2 px = max(fwidth(guiPos), vec2(1e-5));
	vec2 a = clamp((guiPos - ClipRect.xy) / px + 0.5, 0.0, 1.0) * clamp((ClipRect.zw - guiPos) / px + 0.5, 0.0, 1.0);
	return a.x * a.y;
}

// An offset on the pane in framebuffer pixels as they are on the screen (y up, scale of them to a GUI pixel), seen in
// perspective: framebuffer pixels on the screen.
vec2 v1zirSeen(vec2 offset, float scale) {
	vec2 dx = dFdx(guiPos);
	vec2 dy = dFdy(guiPos);
	float det = dx.x * dy.y - dy.x * dx.y;
	if (abs(det) < 1e-9) return vec2(0.0);
	vec2 p = vec2(offset.x, -offset.y) / scale;
	return vec2(dy.y * p.x - dy.x * p.y, dx.x * p.y - dx.y * p.x) / det;
}

// How many framebuffer pixels of the pane, as they are on the screen, one pixel covers here.
float v1zirFootprint(float scale) {
	return max(length(dFdx(guiPos)), length(dFdy(guiPos))) * scale;
}
#else
float v1zirCut() {
	return 1.0;
}

vec2 v1zirSeen(vec2 offset, float scale) {
	return offset;
}

float v1zirFootprint(float scale) {
	return 1.0;
}
#endif
