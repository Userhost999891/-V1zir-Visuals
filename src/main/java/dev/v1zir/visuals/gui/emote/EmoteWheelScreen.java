package dev.v1zir.visuals.gui.emote;

import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The emote wheel's screen ({@link EmoteWheel} draws it). Hold its key, point and let go: that emote plays. Tapped
 * instead, the wheel stays for a click; the numbers 1 to 8 choose too. Choosing the emote that is playing stops it; a
 * right click, Escape or the key again closes the wheel, and the mouse wheel turns its pages.
 * <p>
 * Choosing by the pointer's angle, releasing to play and pages are adapted from bkclient's EmoteWheelScreen (Copyright
 * (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md); the design is this mod's own.
 */
public final class EmoteWheelScreen extends Screen {
	/** A key let go sooner than this was tapped, not held. */
	private static final float TAP_SECONDS = 0.35f;

	private final EmoteWheel wheel = new EmoteWheel();
	private final int openKey;
	/** The key that opened the wheel has not been let go yet. */
	private boolean held;

	public static void register() {
		EmoteWheel.register();
	}

	/** openKey: the key held to open it (0: none, it stays until a click). */
	public EmoteWheelScreen(int openKey) {
		super(Text.literal("Emotes"));
		this.openKey = openKey;
		this.held = openKey > 0;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		// The world stays in view, only dimmed (EmoteWheel).
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		if (held && !keyDown(openKey)) {
			held = false;
			if (wheel.pointed() != null || wheel.openFor() > TAP_SECONDS) {
				choose(wheel.pointed());
				return;
			}
		}
		Emote pointed = wheel.pointed();
		String verb = held ? "Release" : "Click";
		wheel.render(ctx, width, height, mouseX, mouseY, verb + (pointed != null && pointed == EmotePlayer.current() ? " to stop" : " to play"));
	}

	private boolean keyDown(int key) {
		return key >= 32 && key <= GLFW.GLFW_KEY_LAST && client != null
			&& GLFW.glfwGetKey(client.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
	}

	private void choose(@Nullable Emote emote) {
		close();
		if (emote != null) EmotePlayer.toggle(emote);
	}

	@Override
	public void close() {
		wheel.leave();
		super.close();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			choose(wheel.pointed());
			return true;
		}
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			close();
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (vertical != 0.0) wheel.turnPage(vertical < 0.0 ? 1 : -1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		int key = input.key();
		if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + EmoteWheel.SLOTS) {
			Emote emote = wheel.at(key - GLFW.GLFW_KEY_1);
			if (emote != null) choose(emote);
			return true;
		}
		if (key == GLFW.GLFW_KEY_ESCAPE || key == openKey && !held) {
			if (key == GLFW.GLFW_KEY_ESCAPE) close();
			else choose(wheel.pointed());
			return true;
		}
		return super.keyPressed(input);
	}
}
