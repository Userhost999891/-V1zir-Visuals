package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.custom.SmoothText;
import dev.v1zir.visuals.gui.loading.Backdrop;
import dev.v1zir.visuals.gui.menu.MenuPane;
import dev.v1zir.visuals.gui.menu.PauseMenu;
import dev.v1zir.visuals.gui.menu.ScreenTransition;
import dev.v1zir.visuals.gui.menu.WorldMenus;
import dev.v1zir.visuals.module.impl.client.MainMenuModule;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menus opened outside a world (options, world list, server list...) lie on the main menu's pane, the home screen's
 * wallpaper behind frosted glass ({@link MenuPane}), instead of the vanilla rotating panorama (on the PS5 style's backdrop
 * with that style theme), and a screen opened from the main menu comes up out of it ({@link ScreenTransition}). The
 * pause menu ({@link PauseMenu}), and in the Glass style the inventories, leave the world behind them clear; the game's
 * other menus over a world come and go as {@link WorldMenus} has them.
 */
@Mixin(Screen.class)
public abstract class ScreenMixin {
	@Shadow
	public int width;
	@Shadow
	public int height;

	/** Whether this frame of the screen is drawn zoomed (its entrance), and the veil left over it. */
	@Unique
	private boolean v1zir$entering;
	@Unique
	private float v1zir$veil;

	/** When this frame of the screen began to build its elements (HitchMonitor). */
	@Unique
	private long v1zir$begun;

	/** What a controller's D-pad can move to is collected while the screen draws (Targets). */
	@Inject(method = "renderWithTooltip", at = @At("HEAD"))
	private void v1zir$targetsBegin(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		v1zir$begun = HitchMonitor.begin();
		SmoothText.menu((Screen) (Object) this);
		Targets.begin((Screen) (Object) this, context);
	}

	@Inject(method = "renderWithTooltip", at = @At("TAIL"))
	private void v1zir$targetsEnd(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		Targets.end();
		SmoothText.menu(null);
		// The client's own screens are its own work; the game's and other mods' are timed apart.
		HitchMonitor.end(getClass().getName().startsWith("dev.v1zir.") ? HitchMonitor.MENU : HitchMonitor.SCREEN, v1zir$begun);
	}

	/** A screen opened from the main menu comes up out of the pane it lies on, settling from slightly smaller. */
	@Inject(method = "renderWithTooltip", at = @At("HEAD"))
	private void v1zir$enterBegin(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		float p = ScreenTransition.progress((Screen) (Object) this);
		v1zir$entering = p < 1f;
		if (!v1zir$entering) return;
		float e = Anim.easeOutCubic(p);
		float scale = 0.965f + 0.035f * e;
		context.getMatrices().pushMatrix();
		context.getMatrices().translate(width / 2f, height / 2f);
		context.getMatrices().scale(scale, scale);
		context.getMatrices().translate(-width / 2f, -height / 2f);
		v1zir$veil = 1f - e;
	}

	@Inject(method = "renderWithTooltip", at = @At("TAIL"))
	private void v1zir$enterEnd(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (!v1zir$entering) return;
		v1zir$entering = false;
		context.getMatrices().popMatrix();
		float alpha = Render2D.alpha();
		Render2D.setAlpha(v1zir$veil);
		MenuPane.cover(context, width, height);
		Render2D.setAlpha(alpha);
	}

	/**
	 * The pause menu, and over a world in the Glass style the restyled inventories, leave the world as it is, neither
	 * blurred nor darkened by the game, so their liquid glass shows it (CustomUi.clearsBackground).
	 */
	@Inject(method = "renderBackground(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true)
	private void v1zir$clearBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		if (!CustomUi.clearsBackground(self)) return;
		if (PauseMenu.on(self)) PauseMenu.background(context, self);
		ci.cancel();
	}

	/** The darkening an inventory may draw on its own over the world (where the game has it apart from renderBackground). */
	@Inject(method = "renderInGameBackground(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void v1zir$clearInGameBackground(DrawContext context, CallbackInfo ci) {
		if (CustomUi.clearsBackground((Screen) (Object) this)) ci.cancel();
	}

	@Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
	private void v1zir$shaderPanorama(DrawContext context, float deltaTicks, CallbackInfo ci) {
		if (!MainMenuModule.active()) return;
		if (Theme.ps5()) {
			// The PS5 style's backdrop, the one under its menu and loading screen.
			MinecraftClient mc = MinecraftClient.getInstance();
			float scale = (float) mc.getWindow().getScaleFactor();
			context.getMatrices().pushMatrix();
			context.getMatrices().scale(1f / scale, 1f / scale);
			Backdrop.ps5(context, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight(), scale, 0.75f, 1f, 1f);
			context.getMatrices().popMatrix();
			ci.cancel();
			return;
		}
		// Grown by the entrance's scale it would show its edge: the pane reaches far past the screen's.
		MenuPane.fill(context, width, height);
		ci.cancel();
	}

	/** The pane is frosted already: no blur of the whole picture on top, and none of the game's darkening over it. */
	@Inject(method = "applyBlur", at = @At("HEAD"), cancellable = true)
	private void v1zir$noBlur(DrawContext context, CallbackInfo ci) {
		if (v1zir$onPane()) ci.cancel();
	}

	/** Over a world it comes bit by bit, and under the tabs too: Custom UI's lie in a capsule without the game's band behind them. */
	@Inject(method = "renderDarkening(Lnet/minecraft/client/gui/DrawContext;IIII)V", at = @At("HEAD"), cancellable = true)
	private void v1zir$darkening(DrawContext context, int x, int y, int w, int h, CallbackInfo ci) {
		boolean over = WorldMenus.on((Screen) (Object) this);
		if (over) WorldMenus.dim(context, width, height);
		if (over || v1zir$onPane()) ci.cancel();
	}

	/** A menu over a world comes in: its content, not what lies behind it. */
	@WrapOperation(method = "renderWithTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V"))
	private void v1zir$overWorld(Screen screen, DrawContext context, int mouseX, int mouseY, float deltaTicks, Operation<Void> original) {
		boolean over = WorldMenus.on(screen);
		if (over) WorldMenus.begin(context, screen);
		try {
			original.call(screen, context, mouseX, mouseY, deltaTicks);
		} finally {
			if (over) WorldMenus.end(context);
		}
	}

	@Unique
	private static boolean v1zir$onPane() {
		return MinecraftClient.getInstance().world == null && MainMenuModule.active() && !Theme.ps5();
	}
}
