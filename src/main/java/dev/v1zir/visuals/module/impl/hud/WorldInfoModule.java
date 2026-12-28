package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.render.font.Icons;
import net.minecraft.client.network.ServerInfo;

import java.util.Locale;

/**
 * Where you are, in one pill (bkclient's inline style, see BkInlineModule): your coordinates (copied with a click
 * while the chat is open), the server (its address copied) and its tick rate.
 */
public final class WorldInfoModule extends BkInlineModule {
	private final Value coords = value("Coordinates", 0, "");
	private final Value server = value("Server", Icons.GLOBE, "");
	private final Value tps = value("TPS", Icons.GAUGE, "TPS");
	/** The server's name instead of its whole address ("hypixel" for "mc.hypixel.net"). */
	public final BoolSetting compact = add(new BoolSetting("Short server name", true));
	private long updated;
	private long cx = Long.MIN_VALUE;
	private long cy;
	private long cz;

	public WorldInfoModule() {
		super("World Info", "Coordinates, server and TPS in one pill", 0.008f, 0.02f, Icons.MAP_PIN);
	}

	@Override
	protected void refresh() {
		if (mc.player == null) {
			coords.segments("", "0", "x", " 0", "y", " 0", "z");
			return;
		}
		long now = System.nanoTime();
		if (now - updated < 50_000_000L && cx != Long.MIN_VALUE) return;
		updated = now;
		long x = Math.round(mc.player.getX());
		long y = Math.round(mc.player.getY());
		long z = Math.round(mc.player.getZ());
		if (x != cx || y != cy || z != cz) {
			cx = x;
			cy = y;
			cz = z;
			coords.segments(x + " " + y + " " + z, String.valueOf(x), "x", " " + y, "y", " " + z, "z");
		}
		ServerInfo entry = mc.getCurrentServerEntry();
		if (mc.isInSingleplayer() || entry == null) {
			server.set("Singleplayer", "");
		} else {
			server.set(compact.on() ? shortName(entry.address) : entry.address, entry.address);
		}
		ServerInfoModule info = ModuleManager.get(ServerInfoModule.class);
		float rate = info != null ? info.tickRate() : -1f;
		if (rate < 0f) rate = mc.isInSingleplayer() || editing() ? 20f : -1f;
		tps.set(rate < 0f ? "-" : trim(String.format(Locale.ROOT, "%.1f", rate)));
	}

	private static String trim(String number) {
		return number.endsWith(".0") ? number.substring(0, number.length() - 2) : number;
	}

	/** "mc.hypixel.net:25565" becomes "hypixel": the address without its port, subdomain and top level domain. */
	static String shortName(String address) {
		String host = address;
		int colon = host.lastIndexOf(':');
		if (colon > 0 && host.indexOf(':') == colon) host = host.substring(0, colon);
		if (host.matches("[0-9.]+")) return host;
		String[] parts = host.split("\\.");
		if (parts.length >= 2) return parts[parts.length - 2];
		return host;
	}
}
