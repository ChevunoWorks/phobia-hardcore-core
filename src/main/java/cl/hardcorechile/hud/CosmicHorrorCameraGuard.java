package cl.hardcorechile.hud;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * V15.1 Cosmic Horror Isolation & Privacy Guard:
 * 1) Blocks Cosmic Horror's HauntingEngine.triggerCamera() from EVER firing on the server/host OS
 *    (which previously opened the host's Windows Camera whenever ANY connected friend rolled it, even in the menu!).
 * 2) Re-routes the scare via a targeted S2C packet ONLY to the specific rolled player's client, at 10x lower
 *    probability (0.0005 vs 0.005), with a 15-minute login grace period and a 45-minute per-player cooldown.
 * 3) Neutralizes triggerIpSign() so the server host's real IP address and city are NEVER fetched from ip-api
 *    or written onto signs for friends/viewers, replacing it with an eerie atmospheric sign.
 */
public final class CosmicHorrorCameraGuard {

    public static final ResourceLocation PAYLOAD_ID =
            ResourceLocation.fromNamespaceAndPath(HardcoreChileCommon.MOD_ID, "phobia_camera_trigger");

    public static final class PhobiaCameraTriggerPayload implements CustomPacketPayload {
        public static final Type<PhobiaCameraTriggerPayload> TYPE = new Type<>(PAYLOAD_ID);
        public static final PhobiaCameraTriggerPayload INSTANCE = new PhobiaCameraTriggerPayload();
        public static final StreamCodec<RegistryFriendlyByteBuf, PhobiaCameraTriggerPayload> CODEC =
                StreamCodec.unit(INSTANCE);

        private PhobiaCameraTriggerPayload() {}

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // 10x rarer than vanilla Cosmic Horror (0.005 -> 0.0005 every 100 ticks = ~1.7h expected)
    private static final double CAMERA_CHANCE_PER_100_TICKS = 0.0005;
    private static final long LOGIN_GRACE_TICKS = 20L * 60L * 15L;    // 15 minutes after join
    private static final long CAMERA_COOLDOWN_TICKS = 20L * 60L * 45L; // 45 minutes per player
    private static final long SIGN_COOLDOWN_TICKS = 20L * 60L * 45L;   // 45 minutes per player

    private static final String[][] SAFE_ATMOSPHERIC_SIGNS = {
            {"hmm...", "no mires atras", ""},
            {"te escucho", "en la oscuridad", ""},
            {"estas solo?", "...", ""},
            {"no te muevas", "ya te vi", ""}
    };

    private static final Map<UUID, Long> JOIN_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_CAMERA_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SIGN_TICK = new ConcurrentHashMap<>();

    private static final ThreadLocal<Boolean> CLIENT_DIRECTED_ALLOW = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static boolean payloadRegistered = false;

    private CosmicHorrorCameraGuard() {}

    public static void initCommon() {
        if (!payloadRegistered) {
            payloadRegistered = true;
            PayloadTypeRegistry.playS2C().register(PhobiaCameraTriggerPayload.TYPE, PhobiaCameraTriggerPayload.CODEC);
        }
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (handler.player != null) {
                JOIN_TICK.put(handler.player.getUUID(), (long) server.getTickCount());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.player != null) {
                JOIN_TICK.remove(handler.player.getUUID());
            }
        });
    }

    public static boolean isClientDirectedInvocation() {
        return Boolean.TRUE.equals(CLIENT_DIRECTED_ALLOW.get());
    }

    public static void invokeClientDirectedCamera() {
        CLIENT_DIRECTED_ALLOW.set(Boolean.TRUE);
        try {
            Class<?> engine = Class.forName("com.adalances.cosmichorror.events.HauntingEngine");
            Method trigger = engine.getMethod("triggerCamera");
            trigger.invoke(null);
        } catch (ClassNotFoundException ignored) {
        } catch (Throwable t) {
            HardcoreChileCommon.LOGGER.debug("[COSMIC_GUARD] Client camera invocation skipped: {}", t.getMessage());
        } finally {
            CLIENT_DIRECTED_ALLOW.set(Boolean.FALSE);
        }
    }

    /**
     * Runs server-side per player from CosmicHorrorHauntingMixin (TAIL of HauntingEngine.tickPlayer).
     * Sends the camera event STRICTLY to the rolled player's client; never affects the host or other players.
     */
    public static void onServerPlayerTick(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()) return;
        if (player.tickCount % 100 != 0) return;
        if (player.getServer() == null) return;

        long now = player.getServer().getTickCount();
        UUID uid = player.getUUID();
        long joined = JOIN_TICK.getOrDefault(uid, now);
        if (now - joined < LOGIN_GRACE_TICKS) return;

        long lastCam = LAST_CAMERA_TICK.getOrDefault(uid, -CAMERA_COOLDOWN_TICKS);
        if (now - lastCam < CAMERA_COOLDOWN_TICKS) return;

        if (player.getRandom().nextDouble() < CAMERA_CHANCE_PER_100_TICKS) {
            LAST_CAMERA_TICK.put(uid, now);
            if (ServerPlayNetworking.canSend(player, PhobiaCameraTriggerPayload.TYPE)) {
                ServerPlayNetworking.send(player, PhobiaCameraTriggerPayload.INSTANCE);
                HardcoreChileCommon.LOGGER.info(
                        "[COSMIC_GUARD] Sent isolated per-player camera scare strictly to {} (cooldown 45m).",
                        player.getScoreboardName());
            }
        }
    }

    /**
     * Safe replacement for Cosmic Horror's triggerIpSign(): zero ip-api HTTP calls and zero host IP leaks.
     */
    public static void onServerSafeSign(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.getServer() == null) return;
        long now = player.getServer().getTickCount();
        UUID uid = player.getUUID();
        long joined = JOIN_TICK.getOrDefault(uid, now);
        if (now - joined < LOGIN_GRACE_TICKS) return;

        long lastSign = LAST_SIGN_TICK.getOrDefault(uid, -SIGN_COOLDOWN_TICKS);
        if (now - lastSign < SIGN_COOLDOWN_TICKS) return;
        // 5x rarer than vanilla sign roll
        if (player.getRandom().nextFloat() >= 0.20f) return;

        LAST_SIGN_TICK.put(uid, now);
        try {
            String[] tpl = SAFE_ATMOSPHERIC_SIGNS[player.getRandom().nextInt(SAFE_ATMOSPHERIC_SIGNS.length)];
            String[] lines = new String[]{tpl[0], tpl[1], player.getScoreboardName()};
            Class<?> utils = Class.forName("com.adalances.cosmichorror.Utils");
            Method placeSign = utils.getMethod("placeRandomSign", ServerPlayer.class, String[].class);
            placeSign.invoke(null, player, (Object) lines);
            HardcoreChileCommon.LOGGER.info(
                    "[COSMIC_GUARD] Placed safe atmospheric sign near {} (zero IP leak).",
                    player.getScoreboardName());
        } catch (Throwable t) {
            HardcoreChileCommon.LOGGER.debug("[COSMIC_GUARD] Safe sign skipped: {}", t.getMessage());
        }
    }
}
