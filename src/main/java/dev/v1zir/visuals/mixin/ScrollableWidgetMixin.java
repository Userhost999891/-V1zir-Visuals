package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.custom.Glider;
import dev.v1zir.visuals.gui.custom.ListLook;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.ScrollableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom UI: the game's scrolling parts glide to where the wheel sends them and have a slim scroll bar. */
@Mixin(ScrollableWidget.class)
public abstract class ScrollableWidgetMixin implements Glider {
	@Shadow
	private boolean scrollbarDragged;
	@Shadow
	private double scrollY;

	@Unique
	private final Anim v1zir$glide = new Anim(0f, 15f);
	@Unique
	private final Anim v1zir$held = new Anim(0f, 14f);
	@Unique
	private boolean v1zir$gliding;
	/** The glide itself moves the scroll: anything else that does ends it. */
	@Unique
	private boolean v1zir$moving;

	@Shadow
	public abstract void setScrollY(double scrollY);

	@Shadow
	public abstract int getMaxScrollY();

	@Shadow
	protected abstract double getDeltaYPerScroll();

	@Shadow
	protected abstract boolean overflows();

	@Shadow
	protected abstract int getScrollbarX();

	@Shadow
	protected abstract int getScrollbarThumbHeight();

	@Shadow
	protected abstract boolean isInScrollbar(double mouseX, double mouseY);

	@Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
	private void v1zir$wheel(double mouseX, double mouseY, double horizontal, double vertical, CallbackInfoReturnable<Boolean> cir) {
		if (!CustomUi.lists() || !((ClickableWidget) (Object) this).visible) return;
		if (!v1zir$gliding) v1zir$glide.snap((float) scrollY);
		double from = v1zir$gliding ? v1zir$glide.target() : scrollY;
		v1zir$glide.target(Math.round(Math.max(0.0, Math.min(getMaxScrollY(), from - vertical * getDeltaYPerScroll()))));
		v1zir$gliding = true;
		cir.setReturnValue(true);
	}

	@Override
	public void v1zir$glide() {
		if (!v1zir$gliding) return;
		v1zir$moving = true;
		setScrollY(v1zir$glide.get());
		v1zir$moving = false;
		if (v1zir$glide.settled()) v1zir$gliding = false;
	}

	@Inject(method = "setScrollY", at = @At("HEAD"))
	private void v1zir$moved(double to, CallbackInfo ci) {
		if (!v1zir$moving) v1zir$gliding = false;
	}

	@Inject(method = "drawScrollbar", at = @At("HEAD"), cancellable = true)
	private void v1zir$bar(DrawContext context, int mouseX, int mouseY, CallbackInfo ci) {
		if (!CustomUi.lists()) return;
		ci.cancel();
		if (!overflows()) return;
		ClickableWidget self = (ClickableWidget) (Object) this;
		boolean over = isInScrollbar(mouseX, mouseY);
		float held = v1zir$held.target(over || scrollbarDragged ? 1f : 0f).get();
		ListLook.bar(context, getScrollbarX(), self.getY(), self.getHeight(), getScrollbarThumbHeight(), (float) (scrollY / Math.max(1, getMaxScrollY())), held);
		if (over) context.setCursor(scrollbarDragged ? StandardCursors.RESIZE_NS : StandardCursors.POINTING_HAND);
	}
}
