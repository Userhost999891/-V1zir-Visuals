package dev.v1zir.visuals.mixin;

import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.scoreboard.ScoreboardEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Comparator;

/** The order the game lists the scoreboard's lines in, for the Scoreboard module's panel (gui/hud/ScoreboardHud). */
@Mixin(InGameHud.class)
public interface InGameHudAccessor {
	@Accessor("SCOREBOARD_ENTRY_COMPARATOR")
	static Comparator<ScoreboardEntry> v1zir$scoreOrder() {
		throw new AssertionError();
	}
}
