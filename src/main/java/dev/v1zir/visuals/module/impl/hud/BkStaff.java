package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Heads;
import dev.v1zir.visuals.util.Theme;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.world.GameMode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Staff List in bkclient's look: a "Staff" tab melted into a panel of the server's staff on the player list, each row
 * the player's head, the rank in a badge of its colour (red for admins, the accent for the rest), the name as the list
 * shows it and whether they are online or spectating; rows slide open and shut as staff join and leave.
 * <p>
 * Ported from bkclient's StaffList (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md):
 * where the rank is looked for (the team's prefix, then its suffix, then the name on the list), the rows, their order,
 * limit, colours and animations. Changes: no vanish detection (it asks the server about hidden players), a preview
 * in the HUD editor only.
 */
final class BkStaff {
	private static final String TITLE = "Staff";
	private static final int ADMIN_RED = 0xFFF5505A;
	private static final int LIMIT = 12;
	private static final long REFRESH_MS = 500L;
	private final StaffListModule settings;
	private final BkMotion motion = new BkMotion();
	private final Map<String, Row> staff = new LinkedHashMap<>();
	private final Map<String, Looked> looked = new HashMap<>();
	private final Set<String> listedNames = new HashSet<>();
	private final List<Row> shown = new ArrayList<>();
	private List<Row> preview;
	private Object world;
	private long refreshed;
	private int overflow;
	private int present;

	BkStaff(StaffListModule settings) {
		this.settings = settings;
	}

	private static final class Row {
		final String name;
		String rank = "";
		String tabName;
		SkinTextures skin;
		boolean spectator;
		boolean present;
		final Tween reveal = new Tween(220L, 0f, Tween.EASE_IN_OUT);

		Row(String name) {
			this.name = name;
			this.tabName = name;
		}
	}

	private static int rankColor(Row row) {
		return row.rank.contains("ADMIN") || row.rank.contains("АДМИН") ? ADMIN_RED : Theme.accent();
	}

	private String status(Row row) {
		if (!settings.status.on()) return "";
		return row.spectator ? "Spectator" : "Online";
	}

	/** Whether there is something to draw: staff, or the panel still leaving. */
	boolean hasContent(boolean editing) {
		update(editing);
		return motion.visible();
	}

	/** The staff on the player list, looked for again twice a second. */
	private void refresh() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (world != mc.world) {
			world = mc.world;
			staff.clear();
			looked.clear();
			refreshed = 0L;
		}
		ClientPlayNetworkHandler network = mc.getNetworkHandler();
		if (mc.world == null || network == null) {
			staff.clear();
			return;
		}
		long now = System.currentTimeMillis();
		if (now - refreshed < REFRESH_MS) return;
		refreshed = now;
		for (Row row : staff.values()) row.present = false;
		listedNames.clear();
		for (PlayerListEntry entry : network.getPlayerList()) {
			String name = entry.getProfile().name();
			if (name == null || name.isEmpty()) continue;
			listedNames.add(name);
			Looked found = look(entry, name);
			if (found.rank() == null) continue;
			Row row = staff.computeIfAbsent(name, Row::new);
			row.rank = found.rank();
			row.tabName = found.tabName();
			row.skin = entry.getSkinTextures();
			row.spectator = entry.getGameMode() == GameMode.SPECTATOR;
			row.present = true;
		}
		looked.keySet().retainAll(listedNames);
	}

	/**
	 * A player's rank: in the team's prefix, else its suffix, else the name on the list (bkclient's order). Looked for
	 * again only when one of them changed, so a server with hundreds of players does not stutter twice a second.
	 */
	private Looked look(PlayerListEntry entry, String name) {
		Team team = entry.getScoreboardTeam();
		Text listed = entry.getDisplayName();
		String prefix = team == null ? "" : team.getPrefix().getString();
		String suffix = team == null ? "" : team.getSuffix().getString();
		String display = listed == null ? null : listed.getString();
		Looked last = looked.get(name);
		if (last != null && last.prefix().equals(prefix) && last.suffix().equals(suffix) && Objects.equals(last.display(), display)) return last;
		String rank = StaffRanks.match(prefix);
		if (rank == null) rank = StaffRanks.match(suffix);
		if (rank == null && display != null) rank = StaffRanks.matchDisplay(display, name);
		Looked found = new Looked(prefix, suffix, display, rank, rank == null ? name : StaffRanks.tabName(display, name));
		looked.put(name, found);
		return found;
	}

	/** What a player's rank was found in, and what was found. */
	private record Looked(String prefix, String suffix, String display, String rank, String tabName) {
	}

	private void update(boolean editing) {
		refresh();
		int here = 0;
		for (Row row : staff.values()) {
			row.reveal.update(row.present);
			if (row.present) here++;
		}
		staff.values().removeIf(row -> !row.present && row.reveal.value() <= 0.001f);
		present = here;
		List<Row> candidates = new ArrayList<>(staff.values());
		boolean previewing = candidates.isEmpty() && editing;
		if (previewing) {
			candidates = new ArrayList<>(preview());
			for (Row row : candidates) row.reveal.update(true);
		} else if (preview != null) {
			for (Row row : preview) row.reveal.snap(0f);
		}
		candidates.sort(Comparator.comparing((Row row) -> row.tabName, String.CASE_INSENSITIVE_ORDER));
		overflow = Math.max(0, candidates.size() - LIMIT);
		shown.clear();
		shown.addAll(candidates.subList(0, Math.min(LIMIT, candidates.size())));
		motion.update(previewing || !shown.isEmpty() || settings.always.on() || editing);
	}

	/** The rows shown, as "RANK name". */
	List<String> listed() {
		List<String> out = new ArrayList<>();
		for (Row row : shown) out.add(row.rank + " " + row.tabName);
		return out;
	}

	/** Made-up staff for the HUD editor while the server shows none. */
	private List<Row> preview() {
		if (preview == null) {
			Row admin = sample("Admin", "ADMIN", false);
			Row moderator = sample("Moderator", "MOD", false);
			Row helper = sample("Helper", "HELPER", true);
			preview = List.of(admin, moderator, helper);
		}
		return preview;
	}

	private static Row sample(String name, String rank, boolean spectator) {
		Row row = new Row(name);
		row.rank = rank;
		row.spectator = spectator;
		row.present = true;
		row.skin = DefaultSkinHelper.getSkinTextures(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)));
		return row;
	}

	/** Draws at (x, y) and returns {width, height}. */
	float[] render(DrawContext ctx, float x, float y, boolean editing) {
		update(editing);
		String title = settings.count.on() ? TITLE + " (" + present + ")" : TITLE;
		float w = Math.max(104f, Fonts.medium().width(title, BkHud.TITLE) + 28f);
		float h = BkHud.LIST_TOP;
		for (Row row : shown) {
			w = Math.max(w, BkHud.rowWidth(row.tabName, status(row), row.rank));
			h += BkHud.ROW * clamp(row.reveal.value());
		}
		w = Math.min(w, 260f);
		if (shown.isEmpty() || overflow > 0) h += BkHud.ROW;
		w = motion.width(w);
		h = motion.height(h);
		if (motion.push(ctx, x, y, w, h, 1f)) {
			BkHud.joined(ctx, x, y, w, h, BkHud.tabWidth(title, true));
			BkHud.tab(ctx, x, y, w, title, Icons.SHIELD, BkHud.white(1f));
			float rowY = y + BkHud.LIST_TOP;
			for (Row row : shown) {
				float reveal = clamp(row.reveal.value());
				float rh = BkHud.ROW * reveal;
				if (rh > 0.5f) {
					ctx.enableScissor((int) Math.floor(x + 4f), (int) Math.floor(rowY), (int) Math.ceil(x + w - 4f), (int) Math.ceil(rowY + rh));
					SkinTextures skin = row.skin;
					BkHud.Icon head = skin == null ? BkHud.glyph(Icons.USER, BkHud.white(reveal)) : (c, hx, hy, size) -> {
						float headSize = size * 0.75f;
						float inset = (size - headSize) / 2f;
						Heads.skin(c, skin, hx + inset, hy + inset, headSize, 1.5f, BkHud.white(reveal));
					};
					BkHud.row(ctx, x, rowY, w, row.tabName, status(row), 0xFFFFFFFF, reveal, head, row.rank, rankColor(row), true);
					ctx.disableScissor();
				}
				rowY += rh;
			}
			if (shown.isEmpty() || overflow > 0) {
				String text = shown.isEmpty() ? "No staff online" : "+" + overflow;
				BkHud.fadeText(ctx, Fonts.regular(), text, x + 9f, rowY + BkHud.ROW / 2f, BkHud.LABEL, BkHud.white(0.55f), w - 18f);
			}
			motion.pop(ctx);
		}
		return new float[]{w, h};
	}

	private static float clamp(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
