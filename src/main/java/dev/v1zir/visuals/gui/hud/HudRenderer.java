package dev.v1zir.visuals.gui.hud;

import dev.v1zir.visuals.render.winter.WinterGui;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.clickgui.ClickGuiScreen;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.gui.hud.bk.BkChat;
import dev.v1zir.visuals.gui.hud.bk.BkIsland;
import dev.v1zir.visuals.gui.messages.MessageBanners;
import dev.v1zir.visuals.gui.custom.CustomHotbar;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.AntiCrashModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.module.impl.effects.CrosshairModule;
import dev.v1zir.visuals.module.impl.effects.EspModule;
import dev.v1zir.visuals.module.impl.effects.HitMarkerModule;
import dev.v1zir.visuals.module.impl.effects.KillEffectsModule;
import dev.v1zir.visuals.module.impl.hud.CustomIndicatorsModule;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.module.impl.visuals.DamageTintModule;
import dev.v1zir.visuals.module.impl.visuals.NametagsModule;
import dev.v1zir.visuals.module.impl.world.TntTimerModule;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;

/** Draws every enabled HUD module through Fabric's HUD element registry. */
public final class HudRenderer {
	/** The click GUI screen being shown, so a resize (which inits it again) does not count as opening it. */
	private static ClickGuiScreen openMenu;
	/** The game's boss bars: half their width, the top of the first one's name, and how far they are let down (eased). */
	private static final float BOSS_HALF_WIDTH = 91f;
	private static final float BOSS_TOP = 3f;
	private static final Anim BOSS_DROP = new Anim(0f, 14f);

	private HudRenderer() {
	}

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, V1zir.id("hud"), HudRenderer::render);
		// Screen tints belong with vanilla's vignette and overlays, under the hotbar and the rest of the HUD.
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, V1zir.id("damage_tint"), (ctx, tickCounter) -> {
			DamageTintModule tint = ModuleManager.get(DamageTintModule.class);
			if (tint != null && tint.isEnabled() && !V1zir.mc().options.hudHidden) tint.render(ctx);
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, V1zir.id("winter"), (ctx, tickCounter) -> {
			if (!V1zir.mc().options.hudHidden) WinterGui.hud(ctx, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, V1zir.id("world_overlays"), (ctx, tickCounter) -> {
			if (V1zir.mc().options.hudHidden) return;
			EspModule esp = ModuleManager.get(EspModule.class);
			if (esp != null && esp.isEnabled()) esp.render2D(ctx, tickCounter.getTickProgress(false));
			NametagsModule tags = ModuleManager.get(NametagsModule.class);
			if (tags != null && tags.isEnabled()) tags.render2D(ctx, tickCounter.getTickProgress(false));
			TntTimerModule tnt = ModuleManager.get(TntTimerModule.class);
			if (tnt != null && tnt.isEnabled()) tnt.render2D(ctx, tickCounter.getTickProgress(false));
			KillEffectsModule kills = ModuleManager.get(KillEffectsModule.class);
			if (kills != null && kills.isEnabled()) kills.renderFlash(ctx);
		});
		// The boss bars let down under the island and the HUD elements at the top centre, instead of under them.
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, vanilla -> (ctx, tickCounter) -> {
			float drop = BOSS_DROP.target(bossDrop(ctx.getScaledWindowWidth())).get();
			if (drop < 0.25f) {
				vanilla.render(ctx, tickCounter);
				return;
			}
			Matrix3x2fStack m = ctx.getMatrices();
			m.pushMatrix();
			m.translate(0f, Math.round(drop));
			try {
				vanilla.render(ctx, tickCounter);
			} finally {
				m.popMatrix();
			}
		});
		// The chat as bubbles (the Chat module) in place of the game's own.
		HudElementRegistry.replaceElement(VanillaHudElements.CHAT, vanilla -> (ctx, tickCounter) -> {
			if (BkChat.on()) BkChat.render(ctx, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
			else vanilla.render(ctx, tickCounter);
		});
		// With the chat open, HUD elements can be clicked (the Spotify buttons), and the bubbles' links and Send.
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof ChatScreen chat) {
				// What no element or bubble took starts moving the element under it (HudDrag).
				// An element up over the chat (Window HUD enlarged) takes every click alone.
				ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !modalClick(click.x(), click.y(), click.button())
					&& !(BkChat.on() && BkChat.click(chat, click.x(), click.y(), click.button())) && !click(click.x(), click.y(), click.button())
					&& !HudDrag.press(click.x(), click.y(), click.button(), s.width, s.height));
				ScreenMouseEvents.allowMouseScroll(screen).register((s, mouseX, mouseY, horizontal, vertical) ->
					!scroll(mouseX, mouseY, vertical) && !(BkChat.on() && BkChat.scroll(mouseX, mouseY, vertical)));
				if (BkChat.on()) BkChat.layoutField(chat);
				ScreenEvents.beforeRender(screen).register((s, ctx, mouseX, mouseY, delta) -> {
					if (BkChat.on()) BkChat.renderInput(ctx, chat);
				});
				ScreenEvents.afterRender(screen).register((s, ctx, mouseX, mouseY, delta) -> {
					if (!over(ctx, s.width, s.height)) HudDrag.render(ctx, mouseX, mouseY, s.width, s.height);
				});
				ScreenEvents.remove(screen).register(s -> HudDrag.release());
			}
			// The island shows the click GUI opening and closing, drawn over it while it is open. Screen events
			// are renewed on every init (a resize too), so only the first init of a screen counts as opening.
			if (screen instanceof ClickGuiScreen gui && client.player != null) {
				if (gui != openMenu) {
					openMenu = gui;
					Notifications.menu(true, gui.isHudEditor());
				}
				ScreenEvents.afterRender(screen).register((s, ctx, mouseX, mouseY, delta) -> Notifications.renderOverMenu(ctx, s.width, s.height));
				ScreenEvents.remove(screen).register(s -> {
					openMenu = null;
					Notifications.menu(false, gui.isHudEditor());
				});
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, vanilla -> (ctx, tickCounter) -> {
			if (CustomUi.hotbar() && V1zir.mc().getCameraEntity() instanceof PlayerEntity player && !player.isSpectator()) {
				CustomHotbar.render(ctx, tickCounter, player);
			} else {
				vanilla.render(ctx, tickCounter);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (ctx, tickCounter) -> {
			// On the click GUI in the world it is a pointer, which the GUI draws.
			if (WorldGui.aimed()) return;
			CrosshairModule crosshair = ModuleManager.get(CrosshairModule.class);
			if (crosshair != null && crosshair.isEnabled()) crosshair.render(ctx, tickCounter.getTickProgress(false));
			else vanilla.render(ctx, tickCounter);
			HitMarkerModule marker = ModuleManager.get(HitMarkerModule.class);
			if (marker != null && marker.isEnabled()) marker.render(ctx);
		});
		// Custom Indicators draws these rows itself while it is on.
		for (Identifier row : CustomIndicatorsModule.ROWS) {
			HudElementRegistry.replaceElement(row, vanilla -> (ctx, tickCounter) -> {
				CustomIndicatorsModule indicators = ModuleManager.get(CustomIndicatorsModule.class);
				if (indicators == null || !indicators.replaces(row)) vanilla.render(ctx, tickCounter);
			});
		}
		HudAside.register();
	}

	/**
	 * How far down the boss bars go to clear what sits at the very top over them: the island, and HUD elements placed
	 * at the top across the bars' middle (the compass). 0 with nothing there.
	 */
	private static float bossDrop(int screenWidth) {
		float clear = BkIsland.bottom();
		int screenHeight = V1zir.mc().getWindow().getScaledHeight();
		float left = screenWidth / 2f - BOSS_HALF_WIDTH;
		float right = screenWidth / 2f + BOSS_HALF_WIDTH;
		for (HudModule hud : ModuleManager.hud()) {
			if (!hud.isEnabled() || !hud.hasContent()) continue;
			float y = hud.y(screenHeight);
			if (y > BOSS_TOP + 12f) continue;
			float x = hud.x(screenWidth);
			if (x >= right || x + hud.width() <= left) continue;
			clear = Math.max(clear, y + hud.height());
		}
		return clear <= 0f ? 0f : clear + 3f - BOSS_TOP;
	}

	/** Offers a click to the visible HUD elements; true if one used it. */
	public static boolean click(double x, double y, int button) {
		for (HudModule hud : ModuleManager.hud()) {
			if (hud.isEnabled() && hud.hasContent() && hud.mouseClicked(x, y, button)) return true;
		}
		return false;
	}

	/** The element up over the open chat that takes every click and the wheel (Window HUD enlarged), or null. */
	@Nullable
	private static HudModule modal() {
		for (HudModule hud : ModuleManager.hud()) {
			if (hud.isEnabled() && hud.modal()) return hud;
		}
		return null;
	}

	/** A click while an element is up over the chat goes to it alone; true if one is. */
	private static boolean modalClick(double x, double y, int button) {
		HudModule up = modal();
		if (up == null) return false;
		up.mouseClicked(x, y, button);
		return true;
	}

	/** Draws what the HUD elements show over the open chat (Window HUD enlarged); true if one drew something. */
	private static boolean over(DrawContext ctx, int width, int height) {
		MinecraftClient mc = V1zir.mc();
		if (mc.player == null) return false;
		boolean drawn = false;
		for (HudModule hud : ModuleManager.hud()) {
			if (!hud.isEnabled()) continue;
			try {
				drawn |= hud.renderOver(ctx, width, height);
			} catch (RuntimeException | LinkageError | StackOverflowError e) {
				AntiCrashModule.moduleFailed(hud, "drawing", e);
				hud.setEnabled(false, false);
			}
		}
		Render2D.setAlpha(1f);
		return drawn;
	}

	/** Offers the mouse wheel to the visible HUD elements (Window HUD); true if one used it. */
	public static boolean scroll(double x, double y, double amount) {
		// An element up over the chat keeps the wheel from all under it.
		HudModule up = modal();
		if (up != null) {
			if (amount != 0) up.mouseScrolled(x, y, amount);
			return true;
		}
		if (amount == 0) return false;
		for (HudModule hud : ModuleManager.hud()) {
			if (hud.isEnabled() && hud.hasContent() && hud.mouseScrolled(x, y, amount)) return true;
		}
		return false;
	}

	public static void tick(MinecraftClient client) {
		Notifications.tick();
	}

	private static void render(DrawContext ctx, RenderTickCounter tickCounter) {
		long begun = HitchMonitor.begin();
		try {
			draw(ctx, tickCounter);
		} finally {
			HitchMonitor.end(HitchMonitor.HUD, begun);
		}
	}

	private static void draw(DrawContext ctx, RenderTickCounter tickCounter) {
		MinecraftClient mc = V1zir.mc();
		if (mc.options.hudHidden || mc.player == null) return;
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
		float tickDelta = tickCounter.getTickProgress(false);
		int w = ctx.getScaledWindowWidth();
		int h = ctx.getScaledWindowHeight();
		Render2D.setAlpha(1f);
		// In the HUD editor every element is drawn, so empty ones can still be placed.
		boolean editing = mc.currentScreen instanceof ClickGuiScreen screen && screen.isHudEditor();
		EffectIcons.update(mc, w);
		for (HudModule hud : ModuleManager.hud()) {
			if (!hud.isEnabled() || !(editing || hud.hasContent())) continue;
			try {
				hud.keepClearOfEffects(w, h);
				float shown = hud.shown(w, h);
				if (shown < 0.01f) continue;
				Render2D.setOuterAlpha(shown);
				hud.renderAt(ctx, tickDelta, w, h);
			} catch (RuntimeException | LinkageError | StackOverflowError e) {
				AntiCrashModule.moduleFailed(hud, "drawing", e);
				hud.setEnabled(false, false);
			}
		}
		Render2D.setOuterAlpha(1f);
		CameraIndicator.render(ctx, w, h);
		Notifications.render(ctx, w, h);
		// With a screen open they are drawn over it instead (MessagesUi), where they can be clicked.
		if (mc.currentScreen == null) MessageBanners.render(ctx, w, -1, -1, false);
		Render2D.setAlpha(1f);
	}
}
