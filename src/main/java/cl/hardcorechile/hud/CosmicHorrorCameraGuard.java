package cl.hardcorechile.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * V15.2 Cosmic Horror Isolation & Safe Regional Scare Guard:
 * 1) Blocks Cosmic Horror's HauntingEngine.triggerCamera() from EVER firing on the server/host OS.
 *    Re-routes via S2C ONLY to the specific rolled player's client while in-world (never on menu),
 *    at 5x lower probability (0.001 vs 0.005), 10-minute login grace, and 25-minute per-player cooldown.
 * 2) Replaces Cosmic Horror's server-side triggerIpSign() (which leaked the HOST's real IP to friends!)
 *    with a targeted S2C -> C2S client-side approximate regional lookup (ipwho.is -> ipapi.co):
 *    - Resolves ONLY that player's approximate city/comuna (never the host's!)
 *    - Synthesizes a 100% FAKE random IP keeping only the first 2 regional ISP octets (A.B.rand.rand),
 *      guaranteed NEVER equal to the real IP — safe even on live Twitch/YouTube streams!
 *    - User-configurable via config/phobia_hardcore_core.json for full platform transparency.
 */
public final class CosmicHorrorCameraGuard {

    public static final ResourceLocation CAMERA_PAYLOAD_ID =
            ResourceLocation.fromNamespaceAndPath(HardcoreChileCommon.MOD_ID, "phobia_camera_trigger");
    public static final ResourceLocation GEOSIGN_REQ_ID =
            ResourceLocation.fromNamespaceAndPath(HardcoreChileCommon.MOD_ID, "phobia_geosign_req");
    public static final ResourceLocation GEOSIGN_REP_ID =
            ResourceLocation.fromNamespaceAndPath(HardcoreChileCommon.MOD_ID, "phobia_geosign_rep");

    public static final class PhobiaCameraTriggerPayload implements CustomPacketPayload {
        public static final Type<PhobiaCameraTriggerPayload> TYPE = new Type<>(CAMERA_PAYLOAD_ID);
        public static final PhobiaCameraTriggerPayload INSTANCE = new PhobiaCameraTriggerPayload();
        public static final StreamCodec<RegistryFriendlyByteBuf, PhobiaCameraTriggerPayload> CODEC =
                StreamCodec.unit(INSTANCE);
        private PhobiaCameraTriggerPayload() {}
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static final class PhobiaGeoSignRequestPayload implements CustomPacketPayload {
        public static final Type<PhobiaGeoSignRequestPayload> TYPE = new Type<>(GEOSIGN_REQ_ID);
        public static final PhobiaGeoSignRequestPayload INSTANCE = new PhobiaGeoSignRequestPayload();
        public static final StreamCodec<RegistryFriendlyByteBuf, PhobiaGeoSignRequestPayload> CODEC =
                StreamCodec.unit(INSTANCE);
        private PhobiaGeoSignRequestPayload() {}
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PhobiaGeoSignReportPayload(String city, String fakeIp) implements CustomPacketPayload {
        public static final Type<PhobiaGeoSignReportPayload> TYPE = new Type<>(GEOSIGN_REP_ID);
        public static final StreamCodec<RegistryFriendlyByteBuf, PhobiaGeoSignReportPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.STRING_UTF8, PhobiaGeoSignReportPayload::city,
                        ByteBufCodecs.STRING_UTF8, PhobiaGeoSignReportPayload::fakeIp,
                        PhobiaGeoSignReportPayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // 5x rarer than vanilla Cosmic Horror (0.005 -> 0.001 every 100 ticks = ~50-60 min expected)
    private static final double CAMERA_CHANCE_PER_100_TICKS = 0.001;
    private static final long LOGIN_GRACE_TICKS = 20L * 60L * 10L;     // 10 minutes after join
    private static final long CAMERA_COOLDOWN_TICKS = 20L * 60L * 25L; // 25 minutes per player
    private static final long SIGN_COOLDOWN_TICKS = 20L * 60L * 25L;   // 25 minutes per player

    private static final Map<UUID, Long> JOIN_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_CAMERA_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SIGN_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PENDING_SIGN_REQ = new ConcurrentHashMap<>();

    private static final ThreadLocal<Boolean> CLIENT_DIRECTED_ALLOW = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static boolean payloadRegistered = false;

    // Client-side config toggles (persisted in config/phobia_hardcore_core.json)
    private static volatile boolean cfgLoaded = false;
    private static volatile boolean cameraScareEnabled = true;
    private static volatile boolean geoCitySignEnabled = true;

    // Client-side session cache (at most 1 lightweight HTTPS lookup per session)
    private static volatile String cachedCity = null;
    private static volatile String cachedPrefix = null;
    private static volatile String cachedRealTail = null;
    private static final Random CLIENT_RNG = new Random();

    private CosmicHorrorCameraGuard() {}

    public static void ensureConfigLoaded() {
        if (cfgLoaded) return;
        cfgLoaded = true;
        try {
            Path cfgPath = FabricLoader.getInstance().getConfigDir().resolve("phobia_hardcore_core.json");
            if (Files.exists(cfgPath)) {
                JsonObject obj = JsonParser.parseString(Files.readString(cfgPath, StandardCharsets.UTF_8)).getAsJsonObject();
                if (obj.has("cosmicCameraScareEnabled")) cameraScareEnabled = obj.get("cosmicCameraScareEnabled").getAsBoolean();
                if (obj.has("cosmicGeoCitySignEnabled")) geoCitySignEnabled = obj.get("cosmicGeoCitySignEnabled").getAsBoolean();
            } else {
                JsonObject obj = new JsonObject();
                obj.addProperty("cosmicCameraScareEnabled", true);
                obj.addProperty("cosmicGeoCitySignEnabled", true);
                obj.addProperty("_note", "Cosmic Horror camera scare only affects the rolled player in-world; geo sign shows approximate regional city + randomized fake regional IP (never real IP).");
                Gson gson = new GsonBuilder().setPrettyPrinting().create();
                Files.createDirectories(cfgPath.getParent());
                Files.writeString(cfgPath, gson.toJson(obj) + "\n", StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {}
    }

    public static boolean isCameraScareEnabled() {
        ensureConfigLoaded();
        return cameraScareEnabled;
    }

    public static boolean isGeoCitySignEnabled() {
        ensureConfigLoaded();
        return geoCitySignEnabled;
    }

    public static void initCommon() {
        ensureConfigLoaded();
        if (!payloadRegistered) {
            payloadRegistered = true;
            PayloadTypeRegistry.playS2C().register(PhobiaCameraTriggerPayload.TYPE, PhobiaCameraTriggerPayload.CODEC);
            PayloadTypeRegistry.playS2C().register(PhobiaGeoSignRequestPayload.TYPE, PhobiaGeoSignRequestPayload.CODEC);
            PayloadTypeRegistry.playC2S().register(PhobiaGeoSignReportPayload.TYPE, PhobiaGeoSignReportPayload.CODEC);

            ServerPlayNetworking.registerGlobalReceiver(PhobiaGeoSignReportPayload.TYPE, (payload, context) -> {
                ServerPlayer player = context.player();
                if (player == null) return;
                Long reqTime = PENDING_SIGN_REQ.remove(player.getUUID());
                // Reject unsolicited or expired (>30s) reports
                if (reqTime == null || (System.currentTimeMillis() - reqTime) > 30_000L) return;

                String safeCity = sanitizeSignLine(payload.city(), 20, "desconocido");
                String safeFakeIp = sanitizeFakeIp(payload.fakeIp());
                context.server().execute(() -> placeCosmicGeoSign(player, safeFakeIp, safeCity));
            });
        }
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (handler.player != null) {
                JOIN_TICK.put(handler.player.getUUID(), (long) server.getTickCount());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.player != null) {
                UUID u = handler.player.getUUID();
                JOIN_TICK.remove(u);
                PENDING_SIGN_REQ.remove(u);
            }
        });
    }

    public static boolean isClientDirectedInvocation() {
        return Boolean.TRUE.equals(CLIENT_DIRECTED_ALLOW.get());
    }

    public static void invokeClientDirectedCamera() {
        if (!isCameraScareEnabled()) return;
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
     * 5x rarer (0.001), 10m login grace, 25m per-player cooldown, targeted S2C ONLY to rolled player!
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
                        "[COSMIC_GUARD] Sent isolated 5x-rarer camera scare strictly to {} (cooldown 25m).",
                        player.getScoreboardName());
            }
        }
    }

    /**
     * Replaces Cosmic Horror's server-side triggerIpSign() so host IP is NEVER leaked.
     * Vanilla already rolled 0.005 before calling triggerIpSign(); keeping 20% here -> exact 5x rarer (0.001)!
     */
    public static void onServerSafeSign(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.getServer() == null) return;
        long now = player.getServer().getTickCount();
        UUID uid = player.getUUID();
        long joined = JOIN_TICK.getOrDefault(uid, now);
        if (now - joined < LOGIN_GRACE_TICKS) return;

        long lastSign = LAST_SIGN_TICK.getOrDefault(uid, -SIGN_COOLDOWN_TICKS);
        if (now - lastSign < SIGN_COOLDOWN_TICKS) return;
        if (player.getRandom().nextFloat() >= 0.20f) return; // 0.005 * 0.20 = 0.001 (5x rarer!)

        LAST_SIGN_TICK.put(uid, now);
        requestClientGeoSign(player);
    }

    /** Triggered either by rare haunting roll or OP test command /hc_test_geosign. */
    public static boolean requestClientGeoSign(ServerPlayer player) {
        if (player == null) return false;
        if (ServerPlayNetworking.canSend(player, PhobiaGeoSignRequestPayload.TYPE)) {
            PENDING_SIGN_REQ.put(player.getUUID(), System.currentTimeMillis());
            ServerPlayNetworking.send(player, PhobiaGeoSignRequestPayload.INSTANCE);
            return true;
        }
        return false;
    }

    private static void placeCosmicGeoSign(ServerPlayer player, String fakeIp, String city) {
        try {
            String[] lines = new String[]{"hmm...", fakeIp, city};
            Class<?> utils = Class.forName("com.adalances.cosmichorror.Utils");
            Method placeSign = utils.getMethod("placeRandomSign", ServerPlayer.class, String[].class);
            placeSign.invoke(null, player, (Object) lines);
            try {
                Method lightning = utils.getMethod("summonLightningAtPlayer", ServerPlayer.class);
                lightning.invoke(null, player);
            } catch (Throwable ignored) {}
            HardcoreChileCommon.LOGGER.info(
                    "[COSMIC_GUARD] Placed safe client-regional sign near {} (fakeIp={}, city={}).",
                    player.getScoreboardName(), fakeIp, city);
        } catch (Throwable t) {
            HardcoreChileCommon.LOGGER.debug("[COSMIC_GUARD] Geo sign placement skipped: {}", t.getMessage());
        }
    }

    /**
     * Client-side async regional lookup:
     * Queries ipwho.is (primary) -> ipapi.co (fallback) once per session off-thread,
     * extracts approximate city/comuna + ONLY the first 2 octets of the regional ISP prefix,
     * and generates a guaranteed-FAKE IP (never equal to the real IP!) for stream-safe horror!
     */
    public static CompletableFuture<String[]> resolveClientRegionalGeoAsync() {
        return CompletableFuture.supplyAsync(() -> {
            if (!isGeoCitySignEnabled()) {
                return new String[]{"en las sombras", makeFallbackFakeIp()};
            }
            if (cachedCity == null || cachedPrefix == null) {
                fetchAndCacheGeo();
            }
            String city = (cachedCity != null && !cachedCity.isBlank()) ? cachedCity : "cerca de ti";
            String prefix = (cachedPrefix != null && !cachedPrefix.isBlank()) ? cachedPrefix : "190.162";
            String fakeIp = synthesizeFakeRegionalIp(prefix, cachedRealTail);
            return new String[]{city, fakeIp};
        });
    }

    private static void fetchAndCacheGeo() {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
        // Provider 1: ipwho.is (accurate city/comuna detection in Chile/LATAM)
        if (tryGeoEndpoint(http, "https://ipwho.is/", "city", "region", "ip")) return;
        // Provider 2: ipapi.co fallback
        if (tryGeoEndpoint(http, "https://ipapi.co/json/", "city", "region", "ip")) return;
        // Safe offline fallback
        cachedCity = "cerca de ti";
        cachedPrefix = "190.162";
        cachedRealTail = "0.0";
    }

    private static boolean tryGeoEndpoint(HttpClient http, String url, String cityKey, String regionKey, String ipKey) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(4))
                    .header("User-Agent", "PhobiaHardcoreCore/4.3")
                    .GET()
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) return false;
            JsonObject obj = JsonParser.parseString(resp.body()).getAsJsonObject();
            if (obj.has("success") && !obj.get("success").getAsBoolean()) return false;

            String city = obj.has(cityKey) && !obj.get(cityKey).isJsonNull() ? obj.get(cityKey).getAsString().trim() : "";
            if (city.isBlank() && obj.has(regionKey) && !obj.get(regionKey).isJsonNull()) {
                city = obj.get(regionKey).getAsString().trim();
            }
            String rawIp = obj.has(ipKey) && !obj.get(ipKey).isJsonNull() ? obj.get(ipKey).getAsString().trim() : "";
            if (city.isBlank()) return false;

            cachedCity = sanitizeSignLine(city, 20, "cerca de ti");
            String[] octs = rawIp.split("\\.");
            if (octs.length == 4) {
                cachedPrefix = octs[0] + "." + octs[1];
                cachedRealTail = octs[2] + "." + octs[3];
            } else {
                // IPv6 or non-standard: synthesize realistic regional IPv4 prefix without touching real address
                cachedPrefix = "190." + (100 + CLIENT_RNG.nextInt(140));
                cachedRealTail = "0.0";
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String synthesizeFakeRegionalIp(String prefixAB, String realTailCD) {
        for (int i = 0; i < 16; i++) {
            int c = 1 + CLIENT_RNG.nextInt(254);
            int d = 1 + CLIENT_RNG.nextInt(254);
            String tail = c + "." + d;
            if (!tail.equals(realTailCD)) {
                return prefixAB + "." + tail;
            }
        }
        return prefixAB + ".42.199";
    }

    private static String makeFallbackFakeIp() {
        return "190." + (100 + CLIENT_RNG.nextInt(140)) + "." + (1 + CLIENT_RNG.nextInt(254)) + "." + (1 + CLIENT_RNG.nextInt(254));
    }

    private static String sanitizeSignLine(String in, int maxLen, String fallback) {
        if (in == null) return fallback;
        String cleaned = in.replaceAll("[\\r\\n\\t§]", " ").trim();
        if (cleaned.isEmpty()) return fallback;
        return cleaned.length() > maxLen ? cleaned.substring(0, maxLen) : cleaned;
    }

    private static String sanitizeFakeIp(String in) {
        if (in != null && in.matches("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")) {
            return in;
        }
        return makeFallbackFakeIp();
    }
}
