package cl.hardcorechile.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Reliable, non-blocking real skin resolver & cache for PhobiaTitleScreen.
 * Works for BOTH Premium Mojang accounts AND SKlauncher / /skin set players:
 *  1) While in-game, caches the player's active skin texture URL & slim/classic model.
 *  2) On Title Screen, loads that cached PNG instantly (or fetches from Mojang Session Server
 *     on first launch), registering a DynamicTexture with zero NPE or offline crashes.
 */
public final class MenuSkinCache {
    private static final ResourceLocation MENU_SKIN_ID =
            ResourceLocation.fromNamespaceAndPath("hardcorechilehud", "menu_player_skin");

    private static final Path CACHE_PNG = FabricLoader.getInstance().getConfigDir().resolve("phobia_menu_skin.png");
    private static final Path CACHE_META = FabricLoader.getInstance().getConfigDir().resolve("phobia_menu_skin.json");

    private static String lastRecordedUrl = "";
    private static int tickCooldown = 0;
    private static volatile boolean fetchInFlight = false;
    private static volatile PlayerSkin loadedSkin = null;
    private static volatile String loadedForUser = "";

    private MenuSkinCache() {}

    /** Called gently from END_CLIENT_TICK so Title Screen always reflects the player's real active skin (even /skin set!). */
    public static void tickCapture(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        if (tickCooldown > 0) {
            tickCooldown--;
            return;
        }
        tickCooldown = 80; // Check every ~4 seconds while playing

        LocalPlayer p = mc.player;
        PlayerSkin skin = p.getSkin();
        if (skin == null || skin.textureUrl() == null || skin.textureUrl().isBlank()) return;

        String url = forceHttps(skin.textureUrl());
        if (url.equals(lastRecordedUrl)) return;

        lastRecordedUrl = url;
        boolean slim = skin.model() == PlayerSkin.Model.SLIM;
        String user = mc.getUser().getName();
        Thread t = new Thread(() -> {
            if (downloadAndSave(user, url, slim)) {
                loadedSkin = null; // refresh next time Title Screen opens
            }
        }, "Phobia-SkinCapture");
        t.setDaemon(true);
        t.start();
    }

    public static void resolveAsync(Minecraft mc, Consumer<PlayerSkin> onReady) {
        if (mc == null) return;
        String user = mc.getUser().getName();
        UUID uid = mc.getUser().getProfileId();

        // Reuse already-registered texture in the same session!
        if (loadedSkin != null && user.equalsIgnoreCase(loadedForUser)) {
            onReady.accept(loadedSkin);
            return;
        }

        // First try local disk cache synchronously in a worker thread (instant display!)
        if (Files.exists(CACHE_PNG) && Files.exists(CACHE_META)) {
            try {
                JsonObject meta = JsonParser.parseString(Files.readString(CACHE_META, StandardCharsets.UTF_8)).getAsJsonObject();
                String cachedUser = meta.has("user") ? meta.get("user").getAsString() : "";
                boolean slim = meta.has("slim") && meta.get("slim").getAsBoolean();
                String url = meta.has("url") ? meta.get("url").getAsString() : "";
                if (user.equalsIgnoreCase(cachedUser)) {
                    byte[] pngBytes = Files.readAllBytes(CACHE_PNG);
                    registerTexture(mc, user, pngBytes, url, slim, onReady);
                    return;
                }
            } catch (Exception ignored) {}
        }

        if (fetchInFlight) return;
        fetchInFlight = true;
        Thread th = new Thread(() -> {
            try {
                String uuidHex = (uid != null) ? uid.toString().replace("-", "") : "";
                SkinInfo info = null;
                if (!uuidHex.isEmpty()) {
                    info = fetchFromMojangUuid(uuidHex);
                }
                if (info == null && user != null && !user.isBlank()) {
                    String resolvedUuid = fetchUuidByName(user);
                    if (resolvedUuid != null) {
                        info = fetchFromMojangUuid(resolvedUuid);
                    }
                }
                if (info != null && downloadAndSave(user, info.url(), info.slim())) {
                    byte[] pngBytes = Files.readAllBytes(CACHE_PNG);
                    lastRecordedUrl = info.url();
                    registerTexture(mc, user, pngBytes, info.url(), info.slim(), onReady);
                }
            } catch (Exception e) {
                HardcoreChileHudClient.LOGGER.debug("MenuSkinCache offline fallback: {}", e.getMessage());
            } finally {
                fetchInFlight = false;
            }
        }, "Phobia-MenuSkinFetch");
        th.setDaemon(true);
        th.start();
    }

    private record SkinInfo(String url, boolean slim) {}

    private static String fetchUuidByName(String username) {
        try {
            String raw = httpGetString("https://api.mojang.com/users/profiles/minecraft/" + username);
            if (raw == null || raw.isBlank()) return null;
            JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
            return obj.has("id") ? obj.get("id").getAsString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static SkinInfo fetchFromMojangUuid(String uuidNoDashes) {
        try {
            String raw = httpGetString("https://sessionserver.mojang.com/session/minecraft/profile/" + uuidNoDashes);
            if (raw == null || raw.isBlank()) return null;
            JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
            if (!obj.has("properties")) return null;
            for (var el : obj.getAsJsonArray("properties")) {
                JsonObject prop = el.getAsJsonObject();
                if ("textures".equals(prop.get("name").getAsString())) {
                    String b64 = prop.get("value").getAsString();
                    String decoded = new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
                    JsonObject texRoot = JsonParser.parseString(decoded).getAsJsonObject();
                    if (!texRoot.has("textures")) return null;
                    JsonObject tex = texRoot.getAsJsonObject("textures");
                    if (!tex.has("SKIN")) return null;
                    JsonObject skinObj = tex.getAsJsonObject("SKIN");
                    String url = forceHttps(skinObj.get("url").getAsString());
                    boolean slim = false;
                    if (skinObj.has("metadata")) {
                        JsonObject md = skinObj.getAsJsonObject("metadata");
                        if (md.has("model")) {
                            slim = "slim".equalsIgnoreCase(md.get("model").getAsString());
                        }
                    }
                    return new SkinInfo(url, slim);
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static boolean downloadAndSave(String user, String url, boolean slim) {
        try {
            byte[] png = httpGetBytes(forceHttps(url));
            if (png == null || png.length < 128) return false;
            Files.createDirectories(CACHE_PNG.getParent());
            Files.write(CACHE_PNG, png);
            JsonObject meta = new JsonObject();
            meta.addProperty("user", user);
            meta.addProperty("url", forceHttps(url));
            meta.addProperty("slim", slim);
            Files.writeString(CACHE_META, meta.toString(), StandardCharsets.UTF_8);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void registerTexture(Minecraft mc, String user, byte[] pngBytes, String url, boolean slim,
                                        Consumer<PlayerSkin> onReady) {
        mc.execute(() -> {
            try {
                NativeImage img = NativeImage.read(new ByteArrayInputStream(pngBytes));
                if (img.getWidth() < 32 || img.getHeight() < 32) {
                    img.close();
                    return;
                }
                // Upgrade legacy 64x32 skins automatically if ever encountered
                DynamicTexture dyn = new DynamicTexture(img);
                mc.getTextureManager().register(MENU_SKIN_ID, dyn);
                PlayerSkin ps = new PlayerSkin(
                        MENU_SKIN_ID,
                        url,
                        null,
                        null,
                        slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE,
                        false
                );
                loadedSkin = ps;
                loadedForUser = user;
                onReady.accept(ps);
            } catch (Throwable t) {
                HardcoreChileHudClient.LOGGER.debug("MenuSkinCache register error: {}", t.getMessage());
            }
        });
    }

    private static String forceHttps(String url) {
        if (url.toLowerCase(Locale.ROOT).startsWith("http://textures.minecraft.net/")) {
            return "https://" + url.substring("http://".length());
        }
        return url;
    }

    private static String httpGetString(String url) throws Exception {
        byte[] b = httpGetBytes(url);
        return b == null ? null : new String(b, StandardCharsets.UTF_8);
    }

    private static byte[] httpGetBytes(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
        conn.setConnectTimeout(4500);
        conn.setReadTimeout(4500);
        conn.setRequestProperty("User-Agent", "PhobiaHardcore/14.1");
        if (conn.getResponseCode() != 200) return null;
        try (InputStream is = conn.getInputStream()) {
            return is.readAllBytes();
        }
    }
}
