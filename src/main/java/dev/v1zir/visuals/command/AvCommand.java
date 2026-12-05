package dev.v1zir.visuals.command;

import com.mojang.brigadier.Command;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.hud.SpeedrunTimerModule;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * The mod's client command, /av (it never reaches the server). /av timer start, stop and restart run the Speedrun
 * Timer by hand, and /av timer alone says what it is doing; each of them turns the timer on if it is off.
 */
public final class AvCommand {
	private AvCommand() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(ClientCommandManager.literal("av")
			.then(ClientCommandManager.literal("timer")
				.executes(context -> status(context.getSource()))
				.then(ClientCommandManager.literal("start").executes(context -> start(context.getSource())))
				.then(ClientCommandManager.literal("stop").executes(context -> stop(context.getSource())))
				.then(ClientCommandManager.literal("restart").executes(context -> restart(context.getSource()))))));
	}

	private static int start(FabricClientCommandSource source) {
		SpeedrunTimerModule timer = timer();
		SpeedrunTimerModule.State before = timer.state();
		if (!timer.start()) {
			say(source, "Already running (" + time(timer) + ")");
		} else if (before == SpeedrunTimerModule.State.STOPPED) {
			say(source, "Going on from " + time(timer));
		} else {
			say(source, "Started");
		}
		return Command.SINGLE_SUCCESS;
	}

	private static int stop(FabricClientCommandSource source) {
		SpeedrunTimerModule timer = timer();
		if (timer.stop()) {
			say(source, "Stopped at " + time(timer));
		} else {
			say(source, switch (timer.state()) {
				case WAITING -> "Not started yet";
				case STOPPED -> "Already stopped at " + time(timer);
				default -> "The run is over: " + time(timer);
			});
		}
		return Command.SINGLE_SUCCESS;
	}

	private static int restart(FabricClientCommandSource source) {
		SpeedrunTimerModule timer = timer();
		timer.restart();
		say(source, timer.state() == SpeedrunTimerModule.State.WAITING ? "Restarted: it starts with your first step" : "Restarted");
		return Command.SINGLE_SUCCESS;
	}

	private static int status(FabricClientCommandSource source) {
		SpeedrunTimerModule timer = timer();
		String state = switch (timer.state()) {
			case WAITING -> "Waiting for your first step";
			case RUNNING -> "Running, " + time(timer);
			case STOPPED -> "Stopped at " + time(timer);
			case FINISHED -> "Finished in " + time(timer);
		};
		say(source, state + " · /av timer start, stop or restart");
		return Command.SINGLE_SUCCESS;
	}

	/** The timer, turned on if it is off (the command is a way to use it). */
	private static SpeedrunTimerModule timer() {
		SpeedrunTimerModule timer = ModuleManager.get(SpeedrunTimerModule.class);
		if (!timer.isEnabled()) timer.setEnabled(true);
		return timer;
	}

	private static String time(SpeedrunTimerModule timer) {
		return SpeedrunTimerModule.format(timer.time(), Math.max(0, Math.min(3, timer.decimals.i())));
	}

	private static void say(FabricClientCommandSource source, String message) {
		source.sendFeedback(Text.literal("Speedrun Timer").formatted(Formatting.LIGHT_PURPLE)
			.append(Text.literal(" » ").formatted(Formatting.DARK_GRAY))
			.append(Text.literal(message).formatted(Formatting.GRAY)));
	}
}
