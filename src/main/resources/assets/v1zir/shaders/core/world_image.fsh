#version 150

// An image on a quad in the world (Window Screen): the texture as it is, smooth, faded by the vertex colour's alpha,
// with its corners rounded (the quad's UV runs 0..1; WorldTime.w is not used).
uniform sampler2D Sampler0;

layout(std140) uniform WorldParams {
	mat4 WorldProj;
	mat4 WorldView;
	vec4 WorldTime;
};

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
	vec4 color = texture(Sampler0, texCoord0);
	// Rounded corners, a small radius in UV of the shorter side, softened over a pixel.
	vec2 size = vec2(textureSize(Sampler0, 0));
	vec2 p = texCoord0 * size;
	float radius = min(size.x, size.y) * 0.03;
	vec2 corner = max(vec2(radius) - p, p - (size - vec2(radius)));
	float d = length(max(corner, 0.0)) - radius;
	float edge = clamp(0.5 - d / max(fwidth(d), 1e-4), 0.0, 1.0);
	float alpha = vertexColor.a * edge;
	// Premultiplied, as the pipeline blends.
	fragColor = vec4(color.rgb * vertexColor.rgb * alpha, alpha);
}
