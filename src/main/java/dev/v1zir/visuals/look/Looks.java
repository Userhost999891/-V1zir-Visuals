package dev.v1zir.visuals.look;

import dev.v1zir.visuals.chat.ChatCrypto;
import dev.v1zir.visuals.chat.ChatTransport;
import dev.v1zir.visuals.chat.MqttTransport;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.LooksModule;
import dev.v1zir.visuals.module.impl.client.MessagesModule;
import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.model.Characters;
import dev.v1zir.visuals.render.model.ModelPets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Shared looks: the players of this mod near you see your cosmetics, the character you turned into, your model pet and
 * the emotes you play, and you see theirs (Look). Each player keeps their look on the relay of Messages, retained under
 * a topic named by a hash of their player id as the server knows it (no name, no server address); the players in your
 * world are looked up by theirs and drawn with what comes back. Your look is cleared from the relay when you leave the
 * world, turn sharing off or close the game, and by the relay itself (the connection's will) if the game stops without
 * a word. Alone in a world (singleplayer) there is no connection at all: it is made when another player comes.
 * <p>
 * Its own connection, which keeps no session on the relay. Game thread only: the relay's callbacks are moved onto it.
 */
public final class Looks {
	private static final String PREFIX = "v1zir/look1/";
	/** Players this close are looked up (blocks), the nearest MOST of them; one unseen for FORGET ticks is forgotten. */
	private static final double RANGE = 96.0;
	private static final int MOST = 64;
	private static final int FORGET = 400;
	/** Out of a world this many ticks, the relay is left. */
	private static final int LEAVE = 100;
	/** Your look goes out at most once in this long (ns) as it changes. */
	private static final long GAP = 300_000_000L;
	/** More looks than this in a second from one player are dropped. */
	private static final int FLOOD = 8;

	@Nullable
	private static ChatTransport transport;
	@Nullable
	private static Supplier<ChatTransport> testTransport;
	private static String server = "";
	@Nullable
	private static UUID me;
	private static String myTopic = "";
	/** The look last sent (its signature and the emote's start), and when. */
	@Nullable
	private static String sent;
	private static long sentAt;
	/** Connected again: the relay forgot the look when the connection dropped (its will), so it goes out again. */
	private static boolean resend;
	private static int away;
	private static long ticks;
	private static final Map<UUID, Followed> FOLLOWED = new HashMap<>();
	private static final Map<String, Followed> BY_TOPIC = new HashMap<>();
	/** Those in the world now, by entity id: what the renderers ask for. */
	private static final Map<Integer, Followed> BY_ENTITY = new HashMap<>();

	private Looks() {
	}

	/** The relay topic of the player with this id. */
	public static String topic(UUID player) {
		byte[] hash = ChatCrypto.sha256(("v1zir-look:" + player).getBytes(StandardCharsets.UTF_8));
		return PREFIX + ChatCrypto.hex(hash, 16);
	}

	/** For the game test: an in-game relay from now on instead of the network (null for the network again). */
	public static void useTransport(@Nullable Supplier<ChatTransport> transport) {
		testTransport = transport;
		stop();
	}

	/** Every client tick, in the menus too. */
	public static void tick(MinecraftClient client) {
		ticks++;
		LooksModule module = ModuleManager.get(LooksModule.class);
		// The game test keeps everything off the network until it gives Looks its in-game relay.
		boolean held = testTransport == null && "loopback".equals(System.getProperty("v1zir.messages.relay"));
		boolean on = module != null && module.isEnabled() && !held && (module.share.on() || module.see.on());
		boolean inWorld = client.world != null && client.player != null;
		away = inWorld ? 0 : away + 1;
		String preset = testTransport != null ? "test" : relayName();
		UUID uuid = inWorld ? client.player.getUuid() : me;
		if (transport != null && (!on || away > LEAVE || uuid == null || !uuid.equals(me) || !preset.equals(server))) stop();
		if (!on || !inWorld) {
			BY_ENTITY.clear();
			return;
		}
		// Alone in the world (singleplayer): nobody to see you or to be seen, so no connection until someone comes.
		if (transport == null) {
			if (client.world.getPlayers().size() < 2) return;
			start(client, uuid, preset);
		}
		if (ticks % 2 == 0) publish(module.share.on());
		if (ticks % 10 == 0) follow(client, module.see.on());
	}

	private static String relayName() {
		MessagesModule messages = ModuleManager.get(MessagesModule.class);
		return messages != null ? messages.server.get() : "";
	}

	private static void start(MinecraftClient client, UUID uuid, String preset) {
		me = uuid;
		myTopic = topic(uuid);
		server = preset;
		sent = null;
		resend = false;
		ChatTransport made = testTransport != null ? testTransport.get() : relay();
		transport = made;
		String clientId = "v1zir-look-" + ChatCrypto.hex(ChatCrypto.random(8), 8);
		made.start(clientId, myTopic, new byte[0], new ChatTransport.Listener() {
			@Override
			public void connected() {
				client.execute(() -> {
					if (transport == made) resend = true;
				});
			}

			@Override
			public void disconnected(String reason) {
			}

			@Override
			public void message(String topic, byte[] payload) {
				byte[] copy = payload.clone();
				client.execute(() -> {
					if (transport == made) received(topic, copy);
				});
			}
		});
		for (Followed followed : FOLLOWED.values()) made.subscribe(followed.topic);
	}

	/** The relay Messages uses (Settings → Messages → Server), without a session kept on it. */
	private static ChatTransport relay() {
		MessagesModule messages = ModuleManager.get(MessagesModule.class);
		return messages != null ? messages.transport(false) : new MqttTransport("broker.emqx.io", 8883, true, false);
	}

	/** Clears your look from the relay and leaves it; others are forgotten. */
	public static void stop() {
		ChatTransport leaving = transport;
		transport = null;
		sent = null;
		FOLLOWED.clear();
		BY_TOPIC.clear();
		BY_ENTITY.clear();
		if (leaving != null) leaving.stop(myTopic, new byte[0]);
	}

	/** Sends your look when it changed (and again after a reconnect); with sharing off, clears it once. */
	private static void publish(boolean share) {
		ChatTransport relay = transport;
		if (relay == null || !relay.connected()) return;
		Look look = share ? Look.mine() : null;
		String signature = look == null ? "" : look.signature() + (look.emote != null ? "@" + EmotePlayer.startedAt() : "");
		if (!resend && signature.equals(sent)) return;
		long now = System.nanoTime();
		if (!resend && sent != null && now - sentAt < GAP) return;
		byte[] payload = look == null ? new byte[0] : look.encode();
		if (relay.publish(myTopic, payload, 1, true, null)) {
			sent = signature;
			sentAt = now;
			resend = false;
		}
	}

	/** Looks up the players near you (nearest first), and lets go of those gone for a while. */
	private static void follow(MinecraftClient client, boolean see) {
		ChatTransport relay = transport;
		BY_ENTITY.clear();
		if (relay == null) return;
		if (see && client.world != null && client.player != null) {
			List<AbstractClientPlayerEntity> near = new ArrayList<>();
			for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
				if (player != client.player && player.squaredDistanceTo(client.player) <= RANGE * RANGE) near.add(player);
			}
			if (near.size() > MOST) near.sort(Comparator.comparingDouble(player -> player.squaredDistanceTo(client.player)));
			for (int i = 0; i < Math.min(near.size(), MOST); i++) {
				AbstractClientPlayerEntity player = near.get(i);
				Followed followed = FOLLOWED.get(player.getUuid());
				if (followed == null) {
					followed = new Followed(topic(player.getUuid()));
					FOLLOWED.put(player.getUuid(), followed);
					BY_TOPIC.put(followed.topic, followed);
					relay.subscribe(followed.topic);
				}
				followed.seen = ticks;
				BY_ENTITY.put(player.getId(), followed);
			}
		}
		Iterator<Followed> it = FOLLOWED.values().iterator();
		while (it.hasNext()) {
			Followed followed = it.next();
			if (see && ticks - followed.seen <= FORGET) continue;
			relay.unsubscribe(followed.topic);
			BY_TOPIC.remove(followed.topic);
			it.remove();
		}
	}

	private static void received(String topic, byte[] payload) {
		Followed followed = BY_TOPIC.get(topic);
		if (followed == null) return;
		long second = ticks / 20;
		if (second != followed.second) {
			followed.second = second;
			followed.count = 0;
		}
		if (++followed.count > FLOOD) return;
		Look look = Look.decode(payload);
		// Something that is not a look leaves the last one as it was; nothing at all clears it.
		if (look == null && payload.length > 0) return;
		followed.show(look);
	}

	/** The look of the player with this entity id in your world, or null (none, or not looked up). */
	@Nullable
	public static Look look(int entityId) {
		Followed followed = BY_ENTITY.get(entityId);
		return followed != null ? followed.look : null;
	}

	/** The character the player with this entity id turned into, or null. */
	@Nullable
	public static Characters.Entry character(int entityId) {
		Look look = look(entityId);
		return look != null ? look.character : null;
	}

	/** The model pet of the player with this entity id, or null. */
	@Nullable
	public static ModelPets.Entry pet(int entityId) {
		Look look = look(entityId);
		return look != null ? look.pet : null;
	}

	/** The pose of the emote the player with this entity id is playing this frame, or null. */
	@Nullable
	public static EmotePose emote(int entityId) {
		Followed followed = BY_ENTITY.get(entityId);
		return followed != null ? followed.pose() : null;
	}

	/** A player looked up: their topic, when last seen, their look and their emote as it plays here. */
	private static final class Followed {
		final String topic;
		long seen;
		@Nullable
		Look look;
		@Nullable
		Emote dancing;
		long danceStart;
		float danceSpeed = 1f;
		long danceStop;
		final EmotePose pose = new EmotePose();
		long second = -1L;
		int count;

		Followed(String topic) {
			this.topic = topic;
		}

		/** A new look: an emote that started (or started over) plays from where it is, one that ended fades out. */
		void show(@Nullable Look next) {
			long now = System.nanoTime();
			Emote emote = next != null ? next.emote : null;
			if (emote != null) {
				float here = (now - danceStart) / 1.0e9f;
				boolean same = emote == dancing && danceStop == 0L && Math.abs(here - next.emoteAt) < 1.5f;
				if (!same) {
					dancing = emote;
					danceStart = now - (long) (next.emoteAt * 1.0e9);
					danceStop = 0L;
				}
				danceSpeed = next.emoteSpeed;
			} else if (dancing != null && danceStop == 0L) {
				danceStop = now;
			}
			look = next;
		}

		@Nullable
		EmotePose pose() {
			Emote emote = dancing;
			if (emote == null) return null;
			long now = System.nanoTime();
			float seconds = (now - danceStart) / 1.0e9f;
			// A one-off emote ends here as it does for its player (whose word that it ended follows).
			if (danceStop == 0L && !emote.loop && seconds * danceSpeed >= emote.length) danceStop = now;
			float stoppedFor = danceStop == 0L ? -1f : (now - danceStop) / 1.0e9f;
			if (!EmotePlayer.sample(emote, seconds, danceSpeed, stoppedFor, pose)) {
				dancing = null;
				return null;
			}
			return pose;
		}
	}
}
