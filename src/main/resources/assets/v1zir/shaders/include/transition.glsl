// TransitionParams - written by dev.v1zir.visuals.gui.clickgui.WindowTransition (std140).
// Positions are framebuffer pixels with the origin at the top left, like the GUI.
layout(std140) uniform TransitionParams {
	// window x, y, width, height: where the GUI drew it
	vec4 Rect;
	// framebuffer size and 1 / size
	vec4 Screen;
	// x = progress (shatter: seconds), y = opacity, z = window scale, w = 1 to draw the window itself (fade)
	vec4 Anim;
	// x = focal length of the perspective (the game camera's), y = how dark the world behind still is
	vec4 Shape;
	// xy = impact point of the shatter, z = gravity (pixels / s^2), w = seconds the cracks take to spread
	vec4 Origin;
};

// GUI position to texture coordinates of a render target (bottom-left origin).
vec2 transitionUv(vec2 p) {
	return vec2(p.x * Screen.z, 1.0 - p.y * Screen.w);
}
