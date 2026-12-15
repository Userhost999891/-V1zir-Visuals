// TransitionParams - written by dev.v1zir.visuals.gui.clickgui.WindowTransition (std140).
// Positions are framebuffer pixels with the origin at the top left, like the GUI.
layout(std140) uniform TransitionParams {
	// window x, y, width, height: where the GUI drew it
	vec4 Rect;
	// framebuffer size and 1 / size
	vec4 Screen;
	// x = progress (shatter: seconds), y = opacity, z = mode, w = window scale (fade)
	vec4 Anim;
	// x = window corner radius, y = focal length of the perspective (the game camera's)
	vec4 Shape;
	// x = backdrop opacity, y = 1 when Sampler1 holds the blurred world, z = dim of the backdrop
	vec4 Backdrop;
	// xy = impact point of the shatter, z = gravity (pixels / s^2), w = seconds the cracks take to spread
	vec4 Origin;
	// The 3D window in view space (the eye at the origin, x right, y down, z ahead, in pixels as they are at the
	// focal distance): xyz = its centre, w = its thickness
	vec4 Center;
	// xyz = its across axis, w = how strongly the light's sheen shows on its face
	vec4 AxisX;
	// xyz = its down axis, w = 1 to sample its face sharpened (Catmull-Rom)
	vec4 AxisY;
	// its shadow: x = how far below it falls, y = softness, z = strength
	vec4 Drop;
	// its edge: rgb = the glass's colour, a = opacity
	vec4 Edge;
};

// GUI position to texture coordinates of a render target (bottom-left origin).
vec2 transitionUv(vec2 p) {
	return vec2(p.x * Screen.z, 1.0 - p.y * Screen.w);
}
