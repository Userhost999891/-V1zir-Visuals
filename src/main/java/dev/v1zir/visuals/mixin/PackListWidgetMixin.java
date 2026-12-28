package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.v1zir.visuals.gui.custom.CustomUi;
import net.minecraft.client.gui.screen.pack.PackListWidget;
import net.minecraft.text.MutableText;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: the pack lists' titles without the line under them. */
@Mixin(PackListWidget.class)
public abstract class PackListWidgetMixin {
	@WrapOperation(method = "set", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/text/MutableText;formatted([Lnet/minecraft/util/Formatting;)Lnet/minecraft/text/MutableText;"))
	private MutableText v1zir$title(MutableText title, Formatting[] formats, Operation<MutableText> original) {
		return original.call(title, CustomUi.lists() ? new Formatting[] {Formatting.BOLD} : formats);
	}
}
