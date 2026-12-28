#version 150

// The frame as the world left it.
uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

// Where the light of the world is bent (see WorldLens): the frame, read from somewhere else. texCoord0 is the place on
// the quad, -1 to 1 from its middle, and the colour says what bends the light there:
//   r = 1   a black hole of radius g: what is behind it is seen round its sides, and it takes light from all about it
//   r = 0   the front of a blast, a ring of radius g and width b that pushes the picture outwards
//   a       how much of it there is

vec3 world(vec2 pixels, vec2 size) {
	// Past the edge of the frame it is seen mirrored.
	vec2 uv = 1.0 - abs(1.0 - mod((gl_FragCoord.xy + pixels) / size, 2.0));
	return texture(Sampler0, uv).rgb;
}

void main() {
	float r = length(texCoord0);
	float edge = fwidth(r);
	vec2 dx = dFdx(texCoord0);
	vec2 dy = dFdy(texCoord0);
	if (r >= 1.0) discard;
	float amount = vertexColor.a;
	// How far away from the middle the light seen here comes from, and how the colours part on the way.
	float move;
	float part;
	float shade = 1.0;
	float black = 0.0;
	if (vertexColor.r > 0.5) {
		float hole = vertexColor.g;
		float window = 1.0 - smoothstep(0.3, 1.0, r);
		move = -hole * hole * 2.7 / max(r, hole * 0.6) * window * amount;
		part = 0.03;
		black = 1.0 - smoothstep(hole - edge, hole + edge, r);
		shade = 1.0 - 0.62 * exp(-max(r - hole, 0.0) / hole * 0.9) * window * amount;
	} else {
		float t = (r - vertexColor.g) / max(vertexColor.b, 0.01);
		float front = exp(-t * t * 3.0) * (1.0 - smoothstep(0.86, 1.0, r));
		move = -front * vertexColor.b * 0.8 * amount;
		part = 0.12;
		shade = 1.0 + 0.14 * front * amount;
	}
	// From the quad's own measure to pixels of the frame.
	vec2 d = texCoord0 / max(r, 1.0e-4) * move;
	float det = dx.x * dy.y - dx.y * dy.x;
	vec2 pixels = abs(det) < 1.0e-12 ? vec2(0.0) : vec2(d.x * dy.y - d.y * dy.x, dx.x * d.y - dx.y * d.x) / det;
	vec2 size = vec2(textureSize(Sampler0, 0));
	vec3 rgb = vec3(world(pixels * (1.0 - part), size).r, world(pixels, size).g, world(pixels * (1.0 + part), size).b);
	fragColor = vec4(min(rgb * shade * (1.0 - black), vec3(1.0)), 1.0);
}
