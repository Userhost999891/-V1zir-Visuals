#version 150

// The snow lying close by (snow_layer.vsh), lit as the flat snow cover further off is (snow_cover.fsh), so the two
// agree by day and at night: the sky's whole light (as bright as the game's own light is set) and warm torchlight near
// a light. On that its own shape: slopes towards the sun or the moon a little brighter, those away from it and its
// sides darker, its own shade at the foot of its sides, bluish where it is in shade. No texture: smooth snow, tiny grains glittering in the sun up close, and the render distance fog as the
// game's terrain has it.
#moj_import <v1zir:reflect.glsl>

in vec3 vWorld;
in vec3 vRel;
in vec3 vNormal;
in float vLight;
in float vShade;
in float vLeaves;

out vec4 fragColor;

float fHash(ivec2 c) {
	uint h = uint(c.x) * 374761393u + uint(c.y) * 668265263u;
	h = (h ^ (h >> 13u)) * 1274126177u;
	return float((h ^ (h >> 16u)) & 0xFFFFFFu) / 16777215.0;
}

float fNoise(vec2 x) {
	vec2 i = floor(x);
	vec2 f = x - i;
	f = f * f * (3.0 - 2.0 * f);
	ivec2 c = ivec2(i);
	return mix(mix(fHash(c), fHash(c + ivec2(1, 0)), f.x), mix(fHash(c + ivec2(0, 1)), fHash(c + ivec2(1, 1)), f.x), f.y);
}

void main() {
	vec3 n = normalize(vNormal);
	vec3 sky = vec3(SnowCover.z);
	vec3 torch = vec3(1.0, 0.8, 0.56) * (vLight * vLight);
	float shape = 0.9 + 0.1 * n.y + 0.22 * LightDir.w * (max(dot(n, LightDir.xyz), 0.0) - LightDir.y * 0.8);
	vec3 lightRgb = sky * shape * vShade + torch * mix(0.7, 1.0, vShade);
	float lit = dot(lightRgb, vec3(0.3333));
	vec3 color = vec3(0.93, 0.955, 1.0) * SnowTint.rgb * lightRgb * mix(vec3(0.88, 0.94, 1.06), vec3(1.0), smoothstep(0.3, 0.85, lit));
	float dist = length(vRel);
	// In the rain: slush, as the flat cover further off has it (snow_cover.fsh).
	float wet = clamp(Weather.z, 0.0, 1.0);
	if (wet > 0.0) {
		bool leaves = vLeaves > 0.5;
		// On leaves no mud: the wet snow melts off them in patches (as the flat cover has it), the rest grey-white.
		if (leaves && smoothstep(0.34, 0.6, fNoise(vWorld.xz * 1.3 + 9.0) * 0.7 + fNoise(vWorld.xz * 4.1) * 0.3) < wet * 0.6) discard;
		float mud = leaves ? 0.0 : 1.0 - smoothstep(0.32, 0.62, fNoise(vWorld.xz * 0.55 + 17.0) * 0.65 + fNoise(vWorld.xz * 2.3) * 0.35);
		vec3 slush = (leaves ? vec3(0.78, 0.79, 0.81) : vec3(0.6, 0.6, 0.62)) * lightRgb;
		vec3 dirt = vec3(0.3, 0.24, 0.18) * lightRgb;
		color = mix(color, mix(slush, dirt, mud * 0.75), wet * (leaves ? 0.6 : 0.8));
		float graze = pow(1.0 - clamp(dot(-vRel / max(dist, 0.001), n), 0.0, 1.0), 4.0);
		color += vec3(0.75, 0.8, 0.88) * SnowCover.z * graze * wet * 0.35;
	}
	// Glitter: tiny grains catch the sun here and there, from some angles only, close by (not in slush).
	if (n.y > 0.5 && LightDir.w > 0.0 && dist < 20.0 && wet < 0.5) {
		float h = fHash(ivec2(floor(vWorld.xz * 48.0)) + ivec2(911, 377));
		float facing = fract(h * 7.31 + dot(vRel / max(dist, 0.001), vec3(5.3, 2.1, 4.7)) * 3.0);
		float glint = step(0.985, h) * smoothstep(0.86, 0.98, facing) * (1.0 - smoothstep(6.0, 20.0, dist));
		color += vec3(1.0, 0.98, 0.95) * glint * LightDir.w * SnowCover.w * smoothstep(0.45, 0.8, lit) * 1.2;
	}
	float fogEnd = SnowCover.y;
	float fogStart = fogEnd - clamp(fogEnd / 10.0, 4.0, 64.0);
	float cylinder = max(length(vRel.xz), abs(vRel.y));
	color = mix(color, FogColor.rgb, clamp((cylinder - fogStart) / max(fogEnd - fogStart, 1.0), 0.0, 1.0));
	fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
