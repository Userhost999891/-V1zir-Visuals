package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.jetbrains.annotations.Nullable;

/**
 * How the game's own menus over a world (options, statistics, advancements and the like) come and go with Custom UI's
 * buttons: the world behind them grows blurred and dark instead of being so at once, the menu fades in and settles from
 * slightly smaller, and once it is closed the blur and the darkness draw back again. The pause menu shares the darkness
 * and leaves the world sharp. Inventories and the chat open at once, as ever.
 */
public final class WorldMenus {
	private static final float ENTER_SECONDS = 0.26f;
	/** As dark as the game makes the world behind its menus (of 255). */
	private static final int DIM = 64;
	/** Below this share of it neither the blur nor the darkness is to be seen. */
	private static final float GONE = 0.04f;
	private static final Anim HAZE = new Anim(0f, 15f);
	private static final Anim DARK = new Anim(0f, 15f);

	@Nullable
	private static Screen seen;
	/** The open screen is one of these menus. */
	private static boolean open;
	private static float progress = 1f;
	private static long lastFrame;

	private WorldMenus() {
	}

	public static void register() {
		HudElementRegistry.addLast(V1zir.id("menu_haze"), (ctx, tickCounter) -> {
			if (MinecraftClient.getInstance().currentScreen == null && DARK.value() > GONE) behind(ctx, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
		});
	}

	/** Once a frame, before anything is drawn. */
	public static void frame() {
		MinecraftClient client = MinecraftClient.getInstance();
		Screen screen = client.currentScreen;
		long now = System.nanoTime();
		if (screen != seen) {
			seen = screen;
			open = menu(client, screen);
			progress = open ? 0f : 1f;
			lastFrame = now;
		} else if (progress < 1f) {
			// A menu slow to open the first time still plays its entrance after the hitch (ScreenTransition).
			progress = Math.min(1f, progress + Math.min((now - lastFrame) / 1.0e9f, ScreenTransition.MAX_STEP) / ENTER_SECONDS);
			lastFrame = now;
		}
		if (client.world == null) {
			HAZE.snap(0f);
			DARK.snap(0f);
			return;
		}
		HAZE.target(open ? 1f : 0f).get();
		DARK.target(open || screen != null && PauseMenu.on(screen) ? 1f : 0f).get();
	}

	private static boolean menu(MinecraftClient client, @Nullable Screen screen) {
		return client.world != null && screen != null && !Theme.ps5() && CustomUi.buttons() && screen.getClass().getName().startsWith("net.minecraft.")
			&& !(screen instanceof HandledScreen<?>) && !(screen instanceof ChatScreen) && !(screen instanceof GameMenuScreen) && !(screen instanceof DeathScreen);
	}

	/** Whether this screen is one of these menus. */
	public static boolean on(Screen screen) {
		return open && screen == seen;
	}

	/** The radius of the game's blur, as far as it has come. */
	public static int blur(int radius) {
		return radius > 0 && (open || drawingBack()) ? Math.max(1, Math.round(radius * HAZE.value())) : radius;
	}

	/** A menu has been closed, to the game or to the pause menu, and its blur is still going. */
	private static boolean drawingBack() {
		return !open && HAZE.value() > GONE && (seen == null || PauseMenu.on(seen));
	}

	/** Between the world and the pause menu, or the game going on: the darkness, and what is left of a menu's blur. */
	static void behind(DrawContext ctx, int width, int height) {
		if (drawingBack() && MinecraftClient.getInstance().options.getMenuBackgroundBlurrinessValue() > 0) {
			ctx.createNewRootLayer();
			ctx.applyBlur();
		}
		dim(ctx, width, height);
	}

	/** The darkness behind a menu, as far as it has come (the game blurs only if anything is drawn after it: never nothing). */
	public static void dim(DrawContext ctx, int width, int height) {
		Render2D.rect(ctx, 0f, 0f, width, height, Math.max(1, Math.round(DIM * DARK.value())) << 24);
	}

	/** The menu itself, before it is drawn: slightly smaller and paler while it comes in. */
	public static void begin(DrawContext ctx, Screen screen) {
		PauseMenu.leave(ctx);
		float scale = 0.97f + 0.03f * Anim.easeOutCubic(progress);
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(screen.width / 2f, screen.height / 2f);
		ctx.getMatrices().scale(scale, scale);
		ctx.getMatrices().translate(-screen.width / 2f, -screen.height / 2f);
		Render2D.setAlpha(Anim.easeOutCubic(progress * 1.3f));
	}

	public static void end(DrawContext ctx) {
		Render2D.setAlpha(1f);
		ctx.getMatrices().popMatrix();
	}
}
