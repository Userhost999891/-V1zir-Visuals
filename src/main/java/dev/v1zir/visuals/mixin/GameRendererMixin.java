package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.gui.custom.SmoothText;
import dev.v1zir.visuals.gui.menu.MenuShots;
import dev.v1zir.visuals.gui.menu.WorldMenus;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.optimize.GpuTimer;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.module.impl.visuals.AspectRatioModule;
import dev.v1zir.visuals.module.impl.visuals.BloomModule;
import dev.v1zir.visuals.module.impl.visuals.CameraTweaksModule;
import dev.v1zir.visuals.module.impl.visuals.ColorGradingModule;
import dev.v1zir.visuals.module.impl.visuals.MotionBlurModule;
import dev.v1zir.visuals.module.impl.visuals.NoRenderModule;
import dev.v1zir.visuals.module.impl.visuals.VibeModule;
import dev.v1zir.visuals.module.impl.visuals.ZoomModule;
import dev.v1zir.visuals.render.world.WorldText;
import dev.v1zir.visuals.render.HandFx;
import dev.v1zir.visuals.render.PostFx;
import dev.v1zir.visuals.render.finisher.Shake;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * World FOV and projection (Zoom, Aspect Ratio), the hurt shake and the first-person hand.
 * <p>
 * renderWorld builds three projections: the one the world is drawn with (getBasicProjectionMatrix),
 * a plain one for frustum culling (getProjectionMatrix) and the hand's (ProjectionMatrix3.set). They
 * are changed at those call sites only, so nothing else that asks for a projection is affected.
 * No Render takes the nausea and portal wobble out of the world projection; the Mist and God Rays and then
 * Motion Blur run once the world is drawn, before the hand; Bloom, Color Grading and the Cinematic lens once
 * the world and the hand are drawn, before any GUI, and overlay world text (3D lyrics) last of all.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	private static final String RENDER_WORLD = "renderWorld";
	private static final String BASIC_PROJECTION = "Lnet/minecraft/client/render/GameRenderer;getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;";
	private static final String CULLING_PROJECTION = "Lnet/minecraft/client/render/GameRenderer;getProjectionMatrix(F)Lorg/joml/Matrix4f;";
	private static final String HAND_PROJECTION = "Lnet/minecraft/client/render/ProjectionMatrix3;set(IIF)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;";
	private static final String WORLD_RENDER = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V";

	@Shadow
	@Final
	private FogRenderer fogRenderer;

	/** The game's text on the screen may be Smooth text's (the one in the world never is); its menus come and go smoothly. */
	@Inject(method = "render", at = @At("HEAD"))
	private void v1zir$interfaceFrame(CallbackInfo ci) {
		SmoothText.frame();
		WorldMenus.frame();
	}

	/** The world behind a menu grows blurred, and clear again ({@link WorldMenus}). */
	@ModifyArg(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gl/GlobalSettings;set(IIDJLnet/minecraft/client/render/RenderTickCounter;ILnet/minecraft/client/render/Camera;Z)V"), index = 5)
	private int v1zir$menuBlur(int radius) {
		return WorldMenus.blur(radius);
	}

	@Inject(method = RENDER_WORLD, at = @At("HEAD"))
	private void v1zir$worldText(CallbackInfo ci) {
		SmoothText.world(true);
	}

	@Inject(method = RENDER_WORLD, at = @At("RETURN"))
	private void v1zir$screenText(CallbackInfo ci) {
		SmoothText.world(false);
	}

	/** Only the world FOV zooms (changingFov); the hand keeps its own FOV. */
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float v1zir$zoom(float fov, @Local(argsOnly = true) boolean changingFov) {
		if (!changingFov) return fov;
		ZoomModule zoom = ModuleManager.get(ZoomModule.class);
		return zoom != null && zoom.isEnabled() ? zoom.fov(fov) : fov;
	}

	/**
	 * Culling keeps the unzoomed FOV: a frustum narrowed by the zoom would leave chunks out of the
	 * visible set when the zoom is released or the view turns while zoomed.
	 */
	@ModifyArg(method = RENDER_WORLD, at = @At(value = "INVOKE", target = CULLING_PROJECTION))
	private float v1zir$cullingFov(float fov) {
		ZoomModule zoom = ModuleManager.get(ZoomModule.class);
		return zoom != null && zoom.isEnabled() ? zoom.unzoomedFov(fov) : fov;
	}

	@ModifyExpressionValue(method = RENDER_WORLD, at = @At(value = "INVOKE", target = BASIC_PROJECTION))
	private Matrix4f v1zir$stretchWorld(Matrix4f projection) {
		AspectRatioModule module = ModuleManager.get(AspectRatioModule.class);
		return module != null && module.active() ? module.stretchWorld(projection) : projection;
	}

	@ModifyExpressionValue(method = RENDER_WORLD, at = @At(value = "INVOKE", target = CULLING_PROJECTION))
	private Matrix4f v1zir$stretchCulling(Matrix4f projection) {
		AspectRatioModule module = ModuleManager.get(AspectRatioModule.class);
		return module != null && module.active() ? module.stretchCulling(projection) : projection;
	}

	/** The hand projection is built from the framebuffer size: a narrower width stretches the hand the same way. */
	@ModifyArg(method = RENDER_WORLD, at = @At(value = "INVOKE", target = HAND_PROJECTION), index = 0)
	private int v1zir$stretchHand(int width) {
		AspectRatioModule module = ModuleManager.get(AspectRatioModule.class);
		return module != null && module.active() ? module.handWidth(width) : width;
	}

	/** The wobble strength is the larger of the portal and the nausea effect; the first Math.max of renderWorld picks it. */
	@ModifyExpressionValue(method = RENDER_WORLD, at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0))
	private float v1zir$noWobble(float strength) {
		NoRenderModule noRender = NoRenderModule.active();
		return noRender != null && noRender.nausea.on() ? 0f : strength;
	}

	/** The view trembles as a finisher lands a blow nearby (Kill Effects), whatever is set for the player's own hurts. */
	@Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
	private void v1zir$noHurtShake(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
		Shake.apply(matrices);
		CameraTweaksModule tweaks = ModuleManager.get(CameraTweaksModule.class);
		if (tweaks != null && tweaks.isEnabled() && tweaks.noHurtShake.on()) ci.cancel();
	}

	/**
	 * No hand while it is fully zoomed away or while the camera glides back into the head; otherwise, for Hand Chams'
	 * screen looks, the hand is drawn into a texture of its own and laid over the frame once it is done (HandFx).
	 */
	@WrapMethod(method = "renderHand")
	private void v1zir$hand(float tickProgress, boolean sleeping, Matrix4f positionMatrix, Operation<Void> original) {
		ZoomModule zoom = ModuleManager.get(ZoomModule.class);
		CameraTweaksModule tweaks = ModuleManager.get(CameraTweaksModule.class);
		if (zoom != null && zoom.isEnabled() && zoom.handHidden() || tweaks != null && tweaks.isEnabled() && tweaks.hidesHand()) return;
		boolean captured = HandFx.begin();
		try {
			original.call(tickProgress, sleeping, positionMatrix);
		} finally {
			if (captured) {
				GpuTimer.begin(GpuTimer.HAND);
				HandFx.end();
				GpuTimer.end(GpuTimer.HAND);
			}
		}
	}

	@Inject(method = RENDER_WORLD, at = @At(value = "INVOKE", target = WORLD_RENDER, shift = At.Shift.AFTER))
	private void v1zir$motionBlur(CallbackInfo ci) {
		// The mist and the light shafts read the world's depth, which is cleared for the hand right after this; they
		// go before the blur, so it smears them with the rest.
		long begun = HitchMonitor.begin();
		GpuTimer.begin(GpuTimer.POST);
		PostFx.atmosphere();
		// The PS5 style menu's picture of this world or server, when one is due: the world alone, not yet smeared.
		MenuShots.afterWorld();
		MotionBlurModule.renderIfEnabled();
		GpuTimer.end(GpuTimer.POST);
		// The click GUI hanging in the world: sharp whatever the blur does, and behind the hand.
		WorldGui.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
		HitchMonitor.end(HitchMonitor.WORLD, begun);
	}

	@Inject(method = RENDER_WORLD, at = @At("RETURN"))
	private void v1zir$colorGrade(CallbackInfo ci) {
		long begun = HitchMonitor.begin();
		GpuTimer.begin(GpuTimer.POST);
		BloomModule.renderIfEnabled();
		ColorGradingModule.renderIfEnabled();
		VibeModule.gradeIfEnabled();
		PostFx.lens();
		GpuTimer.end(GpuTimer.POST);
		HitchMonitor.end(HitchMonitor.POST, begun);
	}

	/** World text on the overlay layer (3D lyrics) goes on top of everything once the world and the hand are drawn. */
	@Inject(method = RENDER_WORLD, at = @At("RETURN"))
	private void v1zir$overlayText(CallbackInfo ci) {
		WorldText.flushOverlay();
	}
}
