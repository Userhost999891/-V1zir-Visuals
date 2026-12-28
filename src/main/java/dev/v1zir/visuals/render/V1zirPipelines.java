package dev.v1zir.visuals.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.v1zir.visuals.V1zir;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Every custom pipeline of the mod.
 *
 * GUI pipelines go through vanilla's GuiRenderer (so they sort and layer like vanilla
 * elements); per-element parameters travel in vertex attributes:
 * <pre>
 *   SHAPE / GLASS / REGLASS (entity vertex format)
 *     UV0    float2  position relative to the shape centre (GUI px)
 *     UV1    short2  half size * 8
 *     UV2    short2  corner radius * 8, softness * 8
 *     Normal byte3   outline thickness / 16, mode (kind | MATTE | LIT flags), corner mask
 *   IMAGE (entity vertex format)
 *     UV0    float2  position relative to the image centre (GUI px), 2 px past the image at the corners
 *     UV1    short2  texture region u0, v0 * 16384
 *     UV2    short2  texture region u1, v1 * 16384
 *     Normal byte3   corner radius * 8 (high and low 7 bits), corner mask | PIXEL_ART flag
 *   TEXT (particle vertex format)
 *     UV0    float2  SDF atlas coordinates
 *     UV2    short2  weight shift * 256, extra softness * 256
 *   TEXT_LIQUID (entity vertex format)
 *     z      float   place across the text, in cap heights from its left
 *     UV0    float2  SDF atlas coordinates
 *     UV1    short2  second colour: red and green, blue and alpha
 *     UV2    short2  weight shift * 256, extra softness * 256
 *     Normal byte3   x: height over the text's baseline in cap heights, halved
 *   TEXT_GLASS (entity vertex format)
 *     UV0    float2  SDF atlas coordinates
 *     UV1    short2  height over the text's baseline in cap heights * 256
 *     UV2    short2  weight shift * 256, strength of the tint * 256
 * </pre>
 * WORLD_TEXT uses the TEXT layout with camera-relative positions; UV2.y gains 16384 on additive layers.
 */
public final class V1zirPipelines {
	public static final BlendFunction ADDITIVE = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE);
	/** Premultiplied alpha: a fragment with zero alpha adds light, so blended and additive layers share one draw. */
	public static final BlendFunction PREMULTIPLIED = new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA);

	public static final RenderPipeline SHAPE = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/gui_shape"))
		.withVertexShader(V1zir.id("core/gui_shape"))
		.withFragmentShader(V1zir.id("core/gui_shape"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
		.withUniform("V1zirGui", UniformType.UNIFORM_BUFFER)
		.withCull(false)
		.build();

	public static final RenderPipeline GLASS = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/gui_glass"))
		.withVertexShader(V1zir.id("core/gui_shape"))
		.withFragmentShader(V1zir.id("core/gui_glass"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
		.withSampler("Sampler0")
		.withUniform("V1zirGui", UniformType.UNIFORM_BUFFER)
		.withCull(false)
		.build();

	/**
	 * Liquid glass of one widget or pane in the Glass style, adapted from LiquidGlassMC (Render2D.reglass); the SHAPE
	 * layout with softness carrying hover * 100, the mode byte focus * 100 and the corner mask, above its four bits, how
	 * frosted the glass is (0 to 7). The world behind it softened and blurred (BackdropBlur.glassSetup).
	 */
	public static final RenderPipeline REGLASS = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/gui_reglass"))
		.withVertexShader(V1zir.id("core/gui_shape"))
		.withFragmentShader(V1zir.id("core/gui_reglass"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
		.withSampler("Sampler0")
		.withSampler("Sampler1")
		.withUniform("V1zirGui", UniformType.UNIFORM_BUFFER)
		.withCull(false)
		.build();

	/** A texture region (album art, skin and mob faces) in a rounded rectangle, tinted by the vertex colour. */
	public static final RenderPipeline IMAGE = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/gui_image"))
		.withVertexShader(V1zir.id("core/gui_image"))
		.withFragmentShader(V1zir.id("core/gui_image"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
		.withSampler("Sampler0")
		.withCull(false)
		.build();

	public static final RenderPipeline TEXT = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/gui_sdf_text"))
		.withVertexShader(V1zir.id("core/gui_sdf_text"))
		.withFragmentShader(V1zir.id("core/gui_sdf_text"))
		.withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
		.withSampler("Sampler0")
		.withCull(false)
		.build();

	/**
	 * Text in a liquid gradient (render/ui/LiquidTextElement): the TEXT layout in the entity vertex format, the vertex z
	 * and normal carrying the place on the text and UV1 the second colour, animated by V1zirGui's time.
	 */
	public static final RenderPipeline TEXT_LIQUID = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/gui_sdf_liquid"))
		.withVertexShader(V1zir.id("core/gui_sdf_liquid"))
		.withFragmentShader(V1zir.id("core/gui_sdf_liquid"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
		.withSampler("Sampler0")
		.withUniform("V1zirGui", UniformType.UNIFORM_BUFFER)
		.withCull(false)
		.build();

	/** Text cast in liquid glass (render/ui/GlassTextElement): Sampler0 the atlas, 1 and 2 BackdropBlur.glassSetup's. */
	public static final RenderPipeline TEXT_GLASS = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/gui_sdf_glass"))
		.withVertexShader(V1zir.id("core/gui_sdf_glass"))
		.withFragmentShader(V1zir.id("core/gui_sdf_glass"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
		.withSampler("Sampler0")
		.withSampler("Sampler1")
		.withSampler("Sampler2")
		.withUniform("V1zirGui", UniformType.UNIFORM_BUFFER)
		.withCull(false)
		.build();

	/** A wallpaper target upsampled into a rounded rectangle (render/ui/MenuBackgroundElement, SHAPE's layout). */
	public static final RenderPipeline MENU_BACKGROUND = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(V1zir.id("pipeline/menu_background"))
		.withVertexShader(V1zir.id("core/menu_background"))
		.withFragmentShader(V1zir.id("core/menu_background"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
		.withSampler("Sampler0")
		.withUniform("V1zirGui", UniformType.UNIFORM_BUFFER)
		.withCull(false)
		.build();

	/**
	 * The GUI's pipelines as a GUI hung in the world is drawn with (render/WorldPlane): tested against the world's depth and
	 * cut to their clip rectangle by the shader (plane.glsl).
	 */
	private static final Map<RenderPipeline, RenderPipeline> IN_WORLD = new IdentityHashMap<>();

	static {
		for (RenderPipeline flat : new RenderPipeline[]{SHAPE, GLASS, REGLASS, IMAGE, TEXT, TEXT_LIQUID, TEXT_GLASS}) {
			IN_WORLD.put(flat, inWorld(flat, flat.getVertexShader(), flat.getFragmentShader()));
		}
		// The game's pictures of players and items.
		RenderPipeline picture = RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA;
		IN_WORLD.put(picture, inWorld(picture, V1zir.id("core/plane_picture"), V1zir.id("core/plane_picture")));
	}

	/** Full screen sky, drawn from inside the vanilla sky pass. */
	public static final RenderPipeline SKY = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/shader_sky"))
		.withVertexShader(V1zir.id("core/shader_sky"))
		.withFragmentShader(V1zir.id("core/shader_sky"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("SkyParams", UniformType.UNIFORM_BUFFER)
		.withSampler("CloudNoise")
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Upsamples the reduced-resolution sky texture onto the screen (see SkyTarget). */
	public static final RenderPipeline SKY_UPSAMPLE = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/sky_upsample"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/sky_upsample"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Title screen wallpaper shaders into a wallpaper target (render/wallpaper/WallpaperRenderer). */
	public static final RenderPipeline WALLPAPER = wallpaperPipeline("wallpaper", false);
	/** A picture from the wallpapers folder, filled or fitted, into a wallpaper target. */
	public static final RenderPipeline WALLPAPER_IMAGE = wallpaperPipeline("wallpaper_image", true);
	/** One direction of the gaussian blur of a wallpaper target. */
	public static final RenderPipeline WALLPAPER_BLUR = wallpaperPipeline("wallpaper_blur", true);

	/** Builds rows of a sky cache panorama (render/sky/SkyCache). */
	public static final RenderPipeline SKY_PANORAMA = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/sky_panorama"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/sky_panorama"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("SkyParams", UniformType.UNIFORM_BUFFER)
		.withUniform("SkyCache", UniformType.UNIFORM_BUFFER)
		.withSampler("Sampler0")
		.withSampler("CloudNoise")
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Bakes the noise the volumetric clouds are carved from, once (render/sky/CloudNoise). */
	public static final RenderPipeline CLOUD_NOISE = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/cloud_noise"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/cloud_noise"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Draws the world sky from the cached panoramas. */
	public static final RenderPipeline SKY_CACHED = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/sky_cached"))
		.withVertexShader(V1zir.id("core/shader_sky"))
		.withFragmentShader(V1zir.id("core/sky_cached"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("SkyParams", UniformType.UNIFORM_BUFFER)
		.withUniform("SkyCache", UniformType.UNIFORM_BUFFER)
		.withSampler("Sampler0")
		.withSampler("Sampler1")
		.withSampler("Sampler2")
		.withSampler("Sampler3")
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Colour grading of the world, from a copy of the frame back onto it (render/ColorGrade). */
	public static final RenderPipeline COLOR_GRADE = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/color_grade"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/color_grade"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withUniform("GradeParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Motion blur of the world: the frame smeared along the camera's motion, blended with the previous result (render/MotionBlur). */
	public static final RenderPipeline MOTION_BLUR = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/motion_blur"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/motion_blur"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withSampler("Sampler1")
		.withUniform("MotionParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Bright pass of the bloom into half resolution (render/Bloom). */
	public static final RenderPipeline BLOOM_BRIGHT = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/bloom_bright"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/bloom_bright"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withUniform("BloomParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withoutBlend()
		.withCull(false)
		.build();

	/** The blurred bloom added onto the frame. */
	/** Kill Effects' Frag scan: a shell of light over the world on screen, from the depth buffer, added onto the frame (render/FragScan). */
	public static final RenderPipeline FRAG_SCAN = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/frag_scan"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/frag_scan"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withUniform("FragParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(ADDITIVE)
		.withCull(false)
		.build();

	public static final RenderPipeline BLOOM_COMPOSITE = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/bloom_composite"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/bloom_composite"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withUniform("BloomParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(ADDITIVE)
		.withCull(false)
		.build();

	/** Reflections and rain (render/Reflections): traces the reflected rays, usually at half resolution. */
	public static final RenderPipeline REFLECT_TRACE = reflectPipeline("reflect_trace", 6);
	/** Composites the traced reflections and the wet look back onto the frame. */
	public static final RenderPipeline REFLECT_COMPOSITE = reflectPipeline("reflect_composite", 6);
	/** Mist and light shafts over the world (render/PostFx): the frame and its depth. */
	public static final RenderPipeline ATMOSPHERE = postPipeline("atmosphere", 2);
	/** Colour fringes, grain, vignette and letterbox bars over the finished world picture. */
	public static final RenderPipeline LENS = postPipeline("lens", 1);

	/**
	 * Hand Chams' screen looks: the first-person hand, drawn into a texture of its own, laid over the frame as an
	 * outline or a window into a sky preset (render/HandFx). Premultiplied, like the texture.
	 */
	public static final RenderPipeline HAND_FX = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/hand_fx"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/hand_fx"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withSampler("CloudNoise")
		.withUniform("HandParams", UniformType.UNIFORM_BUFFER)
		.withUniform("SkyParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(PREMULTIPLIED)
		.withCull(false)
		.build();

	/** Click GUI open and close animations: the captured window composited over the frame (render/GuiCapture). */
	public static final RenderPipeline GUI_TRANSITION = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/gui_transition"))
		.withVertexShader(V1zir.id("core/fullscreen"))
		.withFragmentShader(V1zir.id("core/gui_transition"))
		.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withUniform("TransitionParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(PREMULTIPLIED)
		.withCull(false)
		.build();

	/** Shards of the shattering click GUI (Shatter close), textured with its captured window. */
	public static final RenderPipeline GUI_SHARDS = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/gui_shards"))
		.withVertexShader(V1zir.id("core/gui_shards"))
		.withFragmentShader(V1zir.id("core/gui_shards"))
		.withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.TRIANGLES)
		.withSampler("Sampler0")
		.withUniform("TransitionParams", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(PREMULTIPLIED)
		.withCull(false)
		.build();

	public static final RenderPipeline BLUR_DOWN = blurPipeline("blur_down");
	public static final RenderPipeline BLUR_UP = blurPipeline("blur_up");
	/** One direction of the separable Gaussian blur behind glass panels. */
	public static final RenderPipeline BLUR_GAUSS = blurPipeline("blur_gauss");
	/**
	 * The Winter module's snowfall (render/winter/SnowRenderer): a static buffer of flakes moved and turned to the eye
	 * in the vertex shader, which reads where snow can fall from a height map in Sampler0; blended, depth tested.
	 */
	public static final RenderPipeline SNOW = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/snow"))
		.withVertexShader(V1zir.id("core/snow"))
		.withFragmentShader(V1zir.id("core/snow"))
		.withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
		.withUniform("SnowParams", UniformType.UNIFORM_BUFFER)
		.withSampler("Sampler0")
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(BlendFunction.TRANSLUCENT)
		.withCull(false)
		.build();

	/** World effects (target ESP, jump circles, trails...) - additive glow, depth tested. */
	public static final RenderPipeline WORLD_GLOW = worldPipeline("world_glow", ADDITIVE, true);
	/** Regular alpha blended world geometry (china hat body...). */
	public static final RenderPipeline WORLD_TRANSLUCENT = worldPipeline("world_translucent", BlendFunction.TRANSLUCENT, true);
	/** Places where the light of the world is bent (WorldLens): the frame read again from elsewhere, depth tested. */
	public static final RenderPipeline WORLD_LENS = worldTexturedPipeline("world_lens", "world_lens", VertexFormats.POSITION_TEXTURE_COLOR, true);
	/** World effects that show through walls (ESP boxes, chams), additive. */
	public static final RenderPipeline WORLD_GLOW_SEE_THROUGH = worldPipeline("world_glow_see_through", ADDITIVE, false);
	/** Alpha blended world geometry that shows through walls. */
	public static final RenderPipeline WORLD_TRANSLUCENT_SEE_THROUGH = worldPipeline("world_translucent_see_through", BlendFunction.TRANSLUCENT, false);
	/** World-space SDF text (WorldText), depth tested against the world. */
	public static final RenderPipeline WORLD_TEXT = worldTexturedPipeline("world_text", "world_text", VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, true);
	/** World-space SDF text that shows through walls. */
	public static final RenderPipeline WORLD_TEXT_SEE_THROUGH = worldTexturedPipeline("world_text_see_through", "world_text",
		VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, false);
	/**
	 * Pixel-art sprites of the GUI atlas (hearts) on camera-facing quads (WorldSprites), depth tested. Entity vertex
	 * format: UV1 and UV2 carry the sprite's region (u0, v0 and u1, v1 * 16384) so sampling never leaves it.
	 */
	public static final RenderPipeline WORLD_SPRITE = worldTexturedPipeline("world_sprite", "world_sprite",
		VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, true);
	/** World-space sprites that show through walls. */
	public static final RenderPipeline WORLD_SPRITE_SEE_THROUGH = worldTexturedPipeline("world_sprite_see_through", "world_sprite",
		VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, false);
	/** A whole image on a quad in the world (Window Screen's app window), smooth, its corners rounded, depth tested. */
	public static final RenderPipeline WORLD_IMAGE = worldTexturedPipeline("world_image", "world_image", VertexFormats.POSITION_TEXTURE_COLOR, true);

	/**
	 * Knife models (render/knife) in the hand and in the world, drawn through an entity render layer: entity vertex
	 * format with UV1 carrying the material and finish, the light map in Sampler2, vanilla's light and fog blocks.
	 */
	public static final RenderPipeline KNIFE = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/knife"))
		.withVertexShader(V1zir.id("core/knife"))
		.withFragmentShader(V1zir.id("core/knife"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
		.withUniform("Projection", UniformType.UNIFORM_BUFFER)
		.withUniform("Fog", UniformType.UNIFORM_BUFFER)
		.withUniform("Lighting", UniformType.UNIFORM_BUFFER)
		.withSampler("Sampler2")
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(true)
		.withoutBlend()
		.withCull(true)
		.build();

	/** Knife previews of the Knives tab, into their own colour and depth target (render/knife/KnifePreview). */
	public static final RenderPipeline KNIFE_PREVIEW = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/knife_preview"))
		.withVertexShader(V1zir.id("core/knife_preview"))
		.withFragmentShader(V1zir.id("core/knife_preview"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("KnifePreview", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(true)
		.withoutBlend()
		.withCull(true)
		.build();

	/**
	 * Cosmetics on players (render/cosmetic), drawn through an entity render layer like the knife: UV1 carries the
	 * material and the animation time, the light map in Sampler2, vanilla's light and fog blocks. Both sides of every
	 * face are drawn (cosmetic.glsl lights the back of a face as its front): a hat's crown, a cap's panels and discs are
	 * single surfaces, and seen from inside or below they would otherwise leave holes.
	 */
	public static final RenderPipeline COSMETIC = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/cosmetic"))
		.withVertexShader(V1zir.id("core/cosmetic"))
		.withFragmentShader(V1zir.id("core/cosmetic"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
		.withUniform("Projection", UniformType.UNIFORM_BUFFER)
		.withUniform("Fog", UniformType.UNIFORM_BUFFER)
		.withUniform("Lighting", UniformType.UNIFORM_BUFFER)
		.withSampler("Sampler2")
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(true)
		.withoutBlend()
		.withCull(false)
		.build();

	/** Glowing and translucent cosmetic parts (a halo's shine, butterfly and energy wings): blended, both sides. */
	public static final RenderPipeline COSMETIC_GLOW = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/cosmetic_glow"))
		.withVertexShader(V1zir.id("core/cosmetic"))
		.withFragmentShader(V1zir.id("core/cosmetic"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
		.withUniform("Projection", UniformType.UNIFORM_BUFFER)
		.withUniform("Fog", UniformType.UNIFORM_BUFFER)
		.withUniform("Lighting", UniformType.UNIFORM_BUFFER)
		.withSampler("Sampler2")
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(BlendFunction.TRANSLUCENT)
		.withCull(false)
		.build();

	/** Cosmetic previews of the Cosmetics tab, into their own colour and depth target (render/cosmetic/CosmeticPreview). */
	public static final RenderPipeline COSMETIC_PREVIEW = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/cosmetic_preview"))
		.withVertexShader(V1zir.id("core/cosmetic_preview"))
		.withFragmentShader(V1zir.id("core/cosmetic_preview"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("CosmeticPreview", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(true)
		.withoutBlend()
		.withCull(false)
		.build();

	/** The previews' glowing and translucent parts, premultiplied over the target. */
	public static final RenderPipeline COSMETIC_PREVIEW_GLOW = RenderPipeline.builder()
		.withLocation(V1zir.id("pipeline/cosmetic_preview_glow"))
		.withVertexShader(V1zir.id("core/cosmetic_preview"))
		.withFragmentShader(V1zir.id("core/cosmetic_preview"))
		.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.TRIANGLES)
		.withUniform("CosmeticPreview", UniformType.UNIFORM_BUFFER)
		.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
		.withDepthWrite(false)
		.withBlend(PREMULTIPLIED)
		.withCull(false)
		.build();

	private static boolean registered;

	private V1zirPipelines() {
	}

	private static RenderPipeline wallpaperPipeline(String name, boolean sampler) {
		RenderPipeline.Builder builder = RenderPipeline.builder()
			.withLocation(V1zir.id("pipeline/" + name))
			.withVertexShader(V1zir.id("core/fullscreen"))
			.withFragmentShader(V1zir.id("core/" + name))
			.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
			.withUniform("WallpaperParams", UniformType.UNIFORM_BUFFER)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withoutBlend()
			.withCull(false);
		if (sampler) builder.withSampler("Sampler0");
		return builder.build();
	}

	private static RenderPipeline blurPipeline(String name) {
		return RenderPipeline.builder()
			.withLocation(V1zir.id("pipeline/" + name))
			.withVertexShader(V1zir.id("core/fullscreen"))
			.withFragmentShader(V1zir.id("core/" + name))
			.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
			.withSampler("Sampler0")
			.withUniform("BlurParams", UniformType.UNIFORM_BUFFER)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withoutBlend()
			.withCull(false)
			.build();
	}

	/** Full screen pass of the reflections: the frame, its depth, the block textures (and the traces). */
	private static RenderPipeline reflectPipeline(String name, int samplers) {
		RenderPipeline.Builder builder = RenderPipeline.builder()
			.withLocation(V1zir.id("pipeline/" + name))
			.withVertexShader(V1zir.id("core/fullscreen"))
			.withFragmentShader(V1zir.id("core/" + name))
			.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
			.withUniform("ReflectParams", UniformType.UNIFORM_BUFFER)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withoutBlend()
			.withCull(false);
		for (int i = 0; i < samplers; i++) builder.withSampler("Sampler" + i);
		return builder.build();
	}

	/** Full screen pass of render/PostFx over a copy of the frame (and its depth). */
	private static RenderPipeline postPipeline(String name, int samplers) {
		RenderPipeline.Builder builder = RenderPipeline.builder()
			.withLocation(V1zir.id("pipeline/" + name))
			.withVertexShader(V1zir.id("core/fullscreen"))
			.withFragmentShader(V1zir.id("core/" + name))
			.withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
			.withUniform("PostParams", UniformType.UNIFORM_BUFFER)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withoutBlend()
			.withCull(false);
		for (int i = 0; i < samplers; i++) builder.withSampler("Sampler" + i);
		return builder.build();
	}

	private static RenderPipeline worldPipeline(String name, BlendFunction blend, boolean depthTest) {
		return RenderPipeline.builder()
			.withLocation(V1zir.id("pipeline/" + name))
			.withVertexShader(V1zir.id("core/world_effect"))
			.withFragmentShader(V1zir.id("core/world_effect"))
			.withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
			.withUniform("WorldParams", UniformType.UNIFORM_BUFFER)
			.withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withBlend(blend)
			.withCull(false)
			.build();
	}

	private static RenderPipeline worldTexturedPipeline(String name, String shader, VertexFormat format, boolean depthTest) {
		return RenderPipeline.builder()
			.withLocation(V1zir.id("pipeline/" + name))
			.withVertexShader(V1zir.id("core/" + shader))
			.withFragmentShader(V1zir.id("core/" + shader))
			.withVertexFormat(format, VertexFormat.DrawMode.QUADS)
			.withSampler("Sampler0")
			.withUniform("WorldParams", UniformType.UNIFORM_BUFFER)
			.withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withBlend(PREMULTIPLIED)
			.withCull(false)
			.build();
	}

	public static void register() {
		if (registered) return;
		registered = true;
		RenderPipelines.register(SHAPE);
		RenderPipelines.register(GLASS);
		RenderPipelines.register(REGLASS);
		RenderPipelines.register(IMAGE);
		RenderPipelines.register(TEXT);
		RenderPipelines.register(TEXT_LIQUID);
		RenderPipelines.register(TEXT_GLASS);
		RenderPipelines.register(MENU_BACKGROUND);
		IN_WORLD.values().forEach(RenderPipelines::register);
		RenderPipelines.register(SKY);
		RenderPipelines.register(SKY_UPSAMPLE);
		RenderPipelines.register(WALLPAPER);
		RenderPipelines.register(WALLPAPER_IMAGE);
		RenderPipelines.register(WALLPAPER_BLUR);
		RenderPipelines.register(ATMOSPHERE);
		RenderPipelines.register(LENS);
		RenderPipelines.register(HAND_FX);
		RenderPipelines.register(SKY_PANORAMA);
		RenderPipelines.register(SKY_CACHED);
		RenderPipelines.register(CLOUD_NOISE);
		RenderPipelines.register(COLOR_GRADE);
		RenderPipelines.register(MOTION_BLUR);
		RenderPipelines.register(BLOOM_BRIGHT);
		RenderPipelines.register(BLOOM_COMPOSITE);
		RenderPipelines.register(FRAG_SCAN);
		RenderPipelines.register(REFLECT_TRACE);
		RenderPipelines.register(REFLECT_COMPOSITE);
		RenderPipelines.register(GUI_TRANSITION);
		RenderPipelines.register(GUI_SHARDS);
		RenderPipelines.register(BLUR_DOWN);
		RenderPipelines.register(BLUR_UP);
		RenderPipelines.register(BLUR_GAUSS);
		RenderPipelines.register(SNOW);
		RenderPipelines.register(WORLD_GLOW);
		RenderPipelines.register(WORLD_TRANSLUCENT);
		RenderPipelines.register(WORLD_LENS);
		RenderPipelines.register(WORLD_GLOW_SEE_THROUGH);
		RenderPipelines.register(WORLD_TRANSLUCENT_SEE_THROUGH);
		RenderPipelines.register(WORLD_TEXT);
		RenderPipelines.register(WORLD_TEXT_SEE_THROUGH);
		RenderPipelines.register(WORLD_SPRITE);
		RenderPipelines.register(WORLD_SPRITE_SEE_THROUGH);
		RenderPipelines.register(WORLD_IMAGE);
		RenderPipelines.register(KNIFE);
		RenderPipelines.register(KNIFE_PREVIEW);
		RenderPipelines.register(COSMETIC);
		RenderPipelines.register(COSMETIC_GLOW);
		RenderPipelines.register(COSMETIC_PREVIEW);
		RenderPipelines.register(COSMETIC_PREVIEW_GLOW);
	}

	/** What draws in a GUI hung in the world what this pipeline draws on the screen; itself if there is nothing for it. */
	public static RenderPipeline inWorld(RenderPipeline pipeline) {
		return IN_WORLD.getOrDefault(pipeline, pipeline);
	}

	private static RenderPipeline inWorld(RenderPipeline flat, Identifier vertexShader, Identifier fragmentShader) {
		RenderPipeline.Builder builder = RenderPipeline.builder()
			.withLocation(V1zir.id(flat.getLocation().getPath() + "_in_world"))
			.withVertexShader(vertexShader)
			.withFragmentShader(fragmentShader)
			.withShaderDefine("V1ZIR_IN_WORLD")
			.withVertexFormat(flat.getVertexFormat(), flat.getVertexFormatMode())
			.withUniform("V1zirPlane", UniformType.UNIFORM_BUFFER)
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
			.withDepthWrite(false)
			.withCull(false);
		for (RenderPipeline.UniformDescription uniform : flat.getUniforms()) builder.withUniform(uniform.name(), uniform.type());
		flat.getSamplers().forEach(builder::withSampler);
		flat.getBlendFunction().ifPresent(builder::withBlend);
		return builder.build();
	}

	public static boolean isOurs(RenderPipeline pipeline) {
		return pipeline.getLocation().getNamespace().equals(V1zir.MOD_ID);
	}
}
