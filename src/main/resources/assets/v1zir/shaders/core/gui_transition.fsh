#version 150

#moj_import <v1zir:transition.glsl>

// The click GUI as it closes: its last frame (Sampler0, premultiplied) shrinking a little about the screen's middle and
// fading, over the world that turns light again. Under the shards of the Shatter close only the latter is drawn.
uniform sampler2D Sampler0;

in vec2 texCoord;

out vec4 fragColor;

void main() {
	vec2 p = vec2(gl_FragCoord.x, Screen.y - gl_FragCoord.y);
	vec4 gui = vec4(0.0);
	if (Anim.w > 0.5) {
		vec2 c = Screen.xy * 0.5;
		vec2 uv = transitionUv(c + (p - c) / Anim.z);
		if (all(greaterThanEqual(uv, vec2(0.0))) && all(lessThanEqual(uv, vec2(1.0)))) gui = textureLod(Sampler0, uv, 0.0);
	}
	gui *= Anim.y;
	fragColor = gui + vec4(0.0, 0.0, 0.0, Shape.y) * (1.0 - gui.a);
}
