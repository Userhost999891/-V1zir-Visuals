package dev.v1zir.visuals.mixin;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The chat screen's input and its handling of a clicked text, for the Chat module (gui/hud/bk/BkChat). */
@Mixin(ChatScreen.class)
public interface ChatScreenAccessor {
	@Accessor("chatField")
	TextFieldWidget v1zir$chatField();

	@Invoker("handleClickEvent")
	boolean v1zir$handleClickEvent(Style style, boolean insert);
}
