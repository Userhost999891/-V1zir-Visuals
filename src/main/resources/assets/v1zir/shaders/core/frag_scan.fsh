#version 150

// Kill Effects' Frag scan (render/FragScan, after bkclient's FragScanRenderer): a shell of light growing from the kill
// over the world on screen, rebuilt from the depth buffer. Its front is a thin bright line, the light behind it falls
// off towards the middle (Wave.z is how sharply), with faint scan lines in it. Added onto the frame.
uniform sampler2D Sampler0;

layout(std140) uniform FragParams {
	mat4 InvViewProj; // clip space to camera-relative world space
	vec4 Center;      // xyz the kill, camera relative; w unused
	vec4 Wave;        // x radius, y width behind the front, z sharpness, w flick (1 for the faster second wave)
	vec4 Outer;
	vec4 Mid;
	vec4 Inner;
	vec4 Scan;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
	float depth = texture(Sampler0, texCoord).r;
	// The sky is not scanned.
	if (depth >= 1.0) discard;
	vec4 p = InvViewProj * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
	vec3 world = p.xyz / p.w;
	float d = distance(world, Center.xyz);
	float r = Wave.x;
	float w = max(Wave.y, 0.001);
	float edgeWidth = 0.35 + r * 0.004;
	if (d > r + edgeWidth || d < r - w) discard;
	// 0 at the back of the shell, 1 at its front.
	float t = clamp((d - (r - w)) / w, 0.0, 1.0);
	float body = pow(t, max(Wave.z * 0.2, 1.0));
	float edge = 1.0 - smoothstep(0.0, edgeWidth, abs(d - r));
	float lines = smoothstep(0.82, 1.0, fract((r - d) * (Wave.w > 0.5 ? 1.8 : 1.25))) * body;
	vec3 c = mix(Inner.rgb, Mid.rgb, t) * body * 0.55 + Outer.rgb * edge + Scan.rgb * lines * 0.35;
	fragColor = vec4(c, 1.0);
}
