package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.custom.ListLook;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.SocialInteractionsPlayerListWidget;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom UI: the game's lists on a card of their own, their chosen row on a plate that glides to it ({@link ListLook}). */
@Mixin(EntryListWidget.class)
public abstract class EntryListWidgetMixin {
	@Unique
	private final ListLook v1zir$look = new ListLook();

	@Shadow
	public abstract int getRowLeft();

	@Shadow
	public abstract int getRowRight();

	@Shadow
	public abstract EntryListWidget.@Nullable Entry<?> getSelectedOrNull();

	@Shadow
	private EntryListWidget.@Nullable Entry<?> hoveredEntry;

	/** The rows begin further in from the card's rounded edge than from the game's band, and end so too. */
	@ModifyConstant(method = {"getYOfFirstEntry", "scrollTo"}, constant = @Constant(intValue = 2))
	private int v1zir$room(int room) {
		return CustomUi.lists() ? ListLook.ROOM : room;
	}

	@ModifyConstant(method = "getContentsHeightWithPadding", constant = @Constant(intValue = 4))
	private int v1zir$rooms(int rooms) {
		return CustomUi.lists() ? 2 * ListLook.ROOM : rooms;
	}

	/** The card goes under the rows of every list, also of those that draw no band of their own (the statistics). */
	@Inject(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/EntryListWidget;drawMenuListBackground(Lnet/minecraft/client/gui/DrawContext;)V"))
	private void v1zir$card(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (!v1zir$carded()) return;
		EntryListWidget<?> self = (EntryListWidget<?>) (Object) this;
		ListLook.card(context, self.getX(), self.getY(), self.getRight(), self.getBottom(), getRowLeft(), getRowRight());
	}

	@Inject(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/EntryListWidget;drawHeaderAndFooterSeparators(Lnet/minecraft/client/gui/DrawContext;)V"))
	private void v1zir$edges(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (!v1zir$carded()) return;
		EntryListWidget<?> self = (EntryListWidget<?>) (Object) this;
		double scroll = self.getScrollY();
		ListLook.edges(context, self.getX(), self.getY(), self.getRight(), self.getBottom(), getRowLeft(), getRowRight(), scroll,
			self.getMaxScrollY() - scroll);
	}

	/** The list of a server's players lies on its window's pane already (GameWindows). */
	@Unique
	private boolean v1zir$carded() {
		return CustomUi.lists() && !((Object) this instanceof SocialInteractionsPlayerListWidget);
	}

	@Inject(method = {"drawMenuListBackground", "drawHeaderAndFooterSeparators"}, at = @At("HEAD"), cancellable = true)
	private void v1zir$noBand(DrawContext context, CallbackInfo ci) {
		if (CustomUi.lists()) ci.cancel();
	}

	/** The rows lie on whole pixels; what is left of the scroll moves them the rest of the way, so they glide. */
	@WrapMethod(method = "renderList")
	private void v1zir$rows(DrawContext context, int mouseX, int mouseY, float deltaTicks, Operation<Void> original) {
		if (!CustomUi.lists()) {
			original.call(context, mouseX, mouseY, deltaTicks);
			return;
		}
		EntryListWidget<?> self = (EntryListWidget<?>) (Object) this;
		int whole = (int) self.getScrollY();
		float rest = (float) (self.getScrollY() - whole);
		context.getMatrices().pushMatrix();
		context.getMatrices().translate(0f, -rest);
		if (self instanceof AlwaysSelectedEntryListWidget<?>) {
			v1zir$look.plates(context, v1zir$row(getSelectedOrNull()), self.isFocused(), v1zir$row(hoveredEntry), whole);
		}
		original.call(context, mouseX, mouseY, deltaTicks);
		context.getMatrices().popMatrix();
	}

	@Inject(method = "drawSelectionHighlight", at = @At("HEAD"), cancellable = true)
	private void v1zir$chosen(CallbackInfo ci) {
		if (CustomUi.lists()) ci.cancel();
	}

	@Unique
	private static ListLook.@Nullable Row v1zir$row(EntryListWidget.@Nullable Entry<?> entry) {
		return entry == null ? null : new ListLook.Row(entry, entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight());
	}
}
