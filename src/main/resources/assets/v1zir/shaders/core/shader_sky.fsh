#version 150

#moj_import <v1zir:sky_params.glsl>
#moj_import <v1zir:sky_lib.glsl>

in vec3 viewRay;

out vec4 fragColor;

void main() {
	vec3 d = normalize(viewRay);
	fragColor = vec4(vHaze(v1zirSky(d, gl_FragCoord.xy), d), 1.0);
}
