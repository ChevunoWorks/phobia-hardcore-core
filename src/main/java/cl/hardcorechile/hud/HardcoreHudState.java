package cl.hardcorechile.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Synchronized client-side state for Hardcore Chile HUD v2.0.
 * Supports both Classic 1-Life Hardcore (Amigos) and 3-Lives Hardcore (Hermano)
 * automatically based on server-synced scoreboard metadata (__lives_mode + hc_vidas).
 */
public final class HardcoreHudState {
    public static final HardcoreHudState INSTANCE = new HardcoreHudState();

    public record PlayerRow(String name, int deaths, int lives, boolean online, PlayerSkin skin) {}

    // Event IDs synced via __event_id in hc_panel
    public static final int EVENT_NONE         = 0;
    public static final int EVENT_BLOOD_MOON   = 1;
    public static final int EVENT_REVIVAL      = 2;
    public static final int EVENT_TOTEM        = 3;
    public static final int EVENT_NEW_DAY      = 4;
    public static final int EVENT_FATAL_DEATH  = 5;
    public static final int EVENT_LIFE_LOST    = 6;
    public static final int EVENT_ANGEL_REVIVE = 7;

    private final Map<String, PlayerSkin> skinCache = new ConcurrentHashMap<>();
    private final List<PlayerRow> playerRows = new ArrayList<>();

    public boolean active = false;
    public int attempt = 1;
    public int recordDays = 1;
    public int currentDay = 1;
    public int topDeaths = 0;
    public int livesMode = 0; // 0 = 1-life classic mode, 3 = 3-lives duo mode

    // Cinematic loading screen state (0 = inactive, 1..100 = loading percentage)
    public int targetLoadPct = 0;
    public float smoothLoadPct = 0f;
    public float loadingAlpha = 0f;
    private float postLoadHoldTimer = 0f;

    // Cinematic event banner state
    public int eventId = EVENT_NONE;
    public int eventSec = 0;
    public int lastActiveEventId = EVENT_NONE;
    public float bannerAlpha = 0f;
    public float bannerSlide = 0f;
    public float bannerAge = 0f;
    public float bloodMoonVignette = 0f;
    public float angelGlowAlpha = 0f;
    public float lifeLostFlashAlpha = 0f;

    // Contextual text captured cleanly from server system messages
    public volatile String lastSeedText = "";
    public volatile String lastEventActor = "";
    public volatile String lastSaviorName = "";
    public volatile int lastLivesLeft = 2;

    // Client-side local fallback banner timers
    private volatile int localBannerEvent = EVENT_NONE;
    private volatile float localBannerTimer = 0f;
    private volatile float localBannerMax = 5f;
    private volatile boolean bloodMoonActive = false;

    // Frame timing
    private long lastNanoTime = System.nanoTime();
    public float elapsedSeconds = 0f;

    // Patterns to enrich HUD banners from server messages
    private static final Pattern SEED_PATTERN = Pattern.compile("(?:Semilla|Seed):\\s*\\[?(-?\\d+)\\]?", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOTEM_PATTERN = Pattern.compile("([A-Za-z0-9_]{2,16})\\s+(?:QUEM[OÓ]\\s+UN\\s+T[OÓ]TEM|us[oó]\\s+un\\s+T[oó]tem)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEAD_PATTERN = Pattern.compile("([A-Za-z0-9_]{2,16})\\s+(?:conden[oó]\\s+al\\s+equipo|HA\\s+CA[IÍ]DO|perdi[oó]\\s+su\\s+[uú]ltima\\s+vida)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LIFE_LOST_PATTERN = Pattern.compile("\\[VIDA\\s+PERDIDA\\]\\s*[^A-Za-z0-9_]*([A-Za-z0-9_]{2,16}).*?(\\d+)/(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANGEL_REVIVE_PATTERN = Pattern.compile("\\[RESUCITADO\\]\\s*[^A-Za-z0-9_]*([A-Za-z0-9_]{2,16})\\s+fue\\s+resucitado(?:\\s+por\\s+[^A-Za-z0-9_]*([A-Za-z0-9_]{2,16}))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern REVIVAL_KNOCKED = Pattern.compile("([A-Za-z0-9_]{2,16})\\s+(?:was\\s+knocked\\s+out|ha\\s+ca[ií]do\\s+herido|necesita\\s+ayuda|is\\s+knocked\\s+out|fue\\s+derribado)", Pattern.CASE_INSENSITIVE);
    private static final Pattern REVIVAL_SAVED = Pattern.compile("([A-Za-z0-9_]{2,16})\\s+(?:was\\s+rescued|fue\\s+revivido|fue\\s+rescatado)", Pattern.CASE_INSENSITIVE);

    private HardcoreHudState() {}

    public List<PlayerRow> getPlayerRows() {
        return playerRows;
    }

    public boolean isMajorBannerActive() {
        return loadingAlpha > 0.25f || (bannerAlpha > 0.15f && (
                eventId == EVENT_LIFE_LOST || eventId == EVENT_FATAL_DEATH
                        || eventId == EVENT_ANGEL_REVIVE || eventId == EVENT_REVIVAL
                        || eventId == EVENT_TOTEM
                        || lastActiveEventId == EVENT_LIFE_LOST || lastActiveEventId == EVENT_FATAL_DEATH
                        || lastActiveEventId == EVENT_ANGEL_REVIVE));
    }

    public void triggerPreviewMajorEvent(int evId, String actor, String savior, int livesLeft, float seconds) {
        this.lastEventActor = actor != null ? actor : "";
        this.lastSaviorName = savior != null ? savior : "";
        this.lastLivesLeft = livesLeft;
        this.bannerAge = 0f;
        this.localBannerEvent = evId;
        this.localBannerTimer = seconds;
        this.localBannerMax = seconds;
    }

    public PlayerSkin getSkinForName(String name) {
        if (name == null || name.isEmpty()) return null;
        return skinCache.get(name.toLowerCase(Locale.ROOT));
    }

    public void onServerMessage(String raw) {
        if (raw == null || raw.isEmpty()) return;
        String clean = raw.replaceAll("§.", "").trim();
        String low = clean.toLowerCase(Locale.ROOT);

        // Enhanced Celestials Blood Moon detection
        if ((low.contains("blood moon") || low.contains("luna de sangre")) && (low.contains("rises") || low.contains("sale") || low.contains("asciende"))) {
            bloodMoonActive = true;
            triggerLocalBanner(EVENT_BLOOD_MOON, 9.0f);
        } else if ((low.contains("blood moon") || low.contains("luna de sangre")) && (low.contains("sets") || low.contains("oculta") || low.contains("termina"))) {
            bloodMoonActive = false;
        }

        Matcher mSeed = SEED_PATTERN.matcher(clean);
        if (mSeed.find()) {
            lastSeedText = mSeed.group(1);
            bloodMoonActive = false;
        }

        Matcher mLife = LIFE_LOST_PATTERN.matcher(clean);
        if (mLife.find()) {
            lastEventActor = mLife.group(1);
            try { lastLivesLeft = Integer.parseInt(mLife.group(2)); } catch (NumberFormatException ignored) {}
            this.bannerAge = 0f;
            triggerLocalBanner(EVENT_LIFE_LOST, 6.2f);
            return;
        }

        Matcher mAngel = ANGEL_REVIVE_PATTERN.matcher(clean);
        if (mAngel.find()) {
            lastEventActor = mAngel.group(1);
            String sav = mAngel.group(2) != null ? mAngel.group(2) : "";
            lastSaviorName = sav.equalsIgnoreCase("luz") ? "" : sav;
            this.bannerAge = 0f;
            triggerLocalBanner(EVENT_ANGEL_REVIVE, 5.8f);
            return;
        }

        Matcher mTotem = TOTEM_PATTERN.matcher(clean);
        if (mTotem.find()) {
            lastEventActor = mTotem.group(1);
            triggerLocalBanner(EVENT_TOTEM, 5.8f);
            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        HardcoreChileCommon.SOUND_TOTEM_SAVE, 1.0f, 0.85f));
            }
        }

        Matcher mDead = DEAD_PATTERN.matcher(clean);
        if (mDead.find()) {
            lastEventActor = mDead.group(1);
            lastLivesLeft = 0;
        }

        Matcher mRevive = REVIVAL_KNOCKED.matcher(clean);
        if (mRevive.find()) {
            lastEventActor = mRevive.group(1);
            triggerLocalBanner(EVENT_REVIVAL, livesMode > 0 ? 60.0f : 45.0f);
        }

        Matcher mSaved = REVIVAL_SAVED.matcher(clean);
        if (mSaved.find() && localBannerEvent == EVENT_REVIVAL) {
            localBannerTimer = 0f;
            localBannerEvent = EVENT_NONE;
        }
    }

    private void triggerLocalBanner(int id, float seconds) {
        if (this.localBannerEvent != id) {
            this.bannerAge = 0f;
        }
        this.localBannerEvent = id;
        this.localBannerTimer = seconds;
        this.localBannerMax = seconds;
    }

    public void update(Minecraft mc) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, Math.max(0.0001f, (now - lastNanoTime) / 1_000_000_000f));
        lastNanoTime = now;
        elapsedSeconds += dt;

        if (mc.level == null || mc.player == null) {
            active = false;
            targetLoadPct = 0;
            loadingAlpha = Math.max(0f, loadingAlpha - dt * 3f);
            return;
        }

        currentDay = (int) (mc.level.getDayTime() / 24000L) + 1;

        // Harvest live skins from connection
        Map<String, PlayerInfo> onlineByLower = new HashMap<>();
        ClientPacketListener conn = mc.getConnection();
        if (conn != null) {
            for (PlayerInfo info : conn.getOnlinePlayers()) {
                if (info.getProfile() != null && info.getProfile().getName() != null) {
                    String name = info.getProfile().getName();
                    String key = name.toLowerCase(Locale.ROOT);
                    onlineByLower.put(key, info);
                    skinCache.put(key, info.getSkin());
                }
            }
        }

        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj == null || !"hc_panel".equals(obj.getName())) {
            active = false;
            targetLoadPct = 0;
            loadingAlpha = Math.max(0f, loadingAlpha - dt * 3f);
            bannerAlpha = Math.max(0f, bannerAlpha - dt * 3f);
            return;
        }

        active = true;
        int parsedAttempt = attempt;
        int parsedRecord = recordDays;
        int parsedLoad = 0;
        int parsedEventId = EVENT_NONE;
        int parsedEventSec = 0;
        int parsedLivesMode = 0;

        Map<String, Integer> deathsMap = new LinkedHashMap<>();
        Collection<PlayerScoreEntry> scores = sb.listPlayerScores(obj);
        for (PlayerScoreEntry entry : scores) {
            String owner = entry.owner();
            int val = entry.value();
            if (owner == null || owner.isEmpty()) continue;

            switch (owner) {
                case "Intentos", "__intento" -> parsedAttempt = Math.max(1, val);
                case "__record" -> parsedRecord = Math.max(1, val);
                case "__load_pct" -> parsedLoad = Math.max(0, Math.min(100, val));
                case "__event_id" -> parsedEventId = val;
                case "__event_sec" -> parsedEventSec = Math.max(0, val);
                case "__lives_mode" -> parsedLivesMode = Math.max(0, val);
                default -> {
                    if (!owner.startsWith("__") && !owner.startsWith("#")) {
                        deathsMap.put(owner, Math.max(0, val));
                    }
                }
            }
        }

        livesMode = parsedLivesMode;

        // Read optional per-player lives from hc_vidas (when in 3-lives mode)
        Map<String, Integer> livesByLower = new HashMap<>();
        if (livesMode > 0) {
            Objective vidasObj = sb.getObjective("hc_vidas");
            if (vidasObj != null) {
                for (PlayerScoreEntry entry : sb.listPlayerScores(vidasObj)) {
                    if (entry.owner() != null && !entry.owner().startsWith("#") && !entry.owner().startsWith("__")) {
                        livesByLower.put(entry.owner().toLowerCase(Locale.ROOT), Math.max(0, Math.min(livesMode, entry.value())));
                    }
                }
            }
        }

        // Ensure all online players appear on the card
        for (PlayerInfo info : onlineByLower.values()) {
            String name = info.getProfile().getName();
            boolean present = false;
            for (String existing : deathsMap.keySet()) {
                if (existing.equalsIgnoreCase(name)) {
                    present = true;
                    break;
                }
            }
            if (!present) {
                deathsMap.put(name, 0);
            }
        }

        attempt = parsedAttempt;
        recordDays = Math.max(parsedRecord, currentDay);
        targetLoadPct = parsedLoad;

        // Build sorted player rows
        playerRows.clear();
        int maxD = 0;
        for (Map.Entry<String, Integer> e : deathsMap.entrySet()) {
            String name = e.getKey();
            int deaths = e.getValue();
            if (deaths > maxD) maxD = deaths;
            String key = name.toLowerCase(Locale.ROOT);
            boolean isOnline = onlineByLower.containsKey(key);
            PlayerSkin skin = isOnline ? onlineByLower.get(key).getSkin() : skinCache.get(key);
            int lives = livesMode > 0 ? livesByLower.getOrDefault(key, livesMode) : 0;
            playerRows.add(new PlayerRow(name, deaths, lives, isOnline, skin));
        }
        topDeaths = maxD;

        if (livesMode > 0) {
            // In 3-lives mode: online first, then fewest lives (most danger at top!), then alphabetical
            playerRows.sort((a, b) -> {
                int o = Boolean.compare(b.online(), a.online());
                if (o != 0) return o;
                int l = Integer.compare(a.lives(), b.lives());
                if (l != 0) return l;
                return a.name().compareToIgnoreCase(b.name());
            });
        } else {
            playerRows.sort((a, b) -> {
                int c = Integer.compare(b.deaths(), a.deaths());
                if (c != 0) return c;
                int o = Boolean.compare(b.online(), a.online());
                if (o != 0) return o;
                return a.name().compareToIgnoreCase(b.name());
            });
        }

        // Smooth loading overlay interpolation
        if (targetLoadPct > 0) {
            postLoadHoldTimer = 0.55f;
            loadingAlpha = Math.min(1f, loadingAlpha + dt * 6.5f);
            float targetF = targetLoadPct / 100f;
            if (targetF < smoothLoadPct - 0.5f) {
                smoothLoadPct = targetF;
            } else {
                smoothLoadPct += (targetF - smoothLoadPct) * Math.min(1f, dt * 8.0f);
            }
        } else {
            if (postLoadHoldTimer > 0f) {
                postLoadHoldTimer -= dt;
                smoothLoadPct += (1f - smoothLoadPct) * Math.min(1f, dt * 10.0f);
            } else {
                loadingAlpha = Math.max(0f, loadingAlpha - dt * 2.2f);
                if (loadingAlpha <= 0.01f) {
                    smoothLoadPct = 0f;
                }
            }
        }

        // Update local fallback banner timer
        if (localBannerTimer > 0f) {
            localBannerTimer -= dt;
            if (localBannerTimer <= 0f) {
                localBannerTimer = 0f;
                localBannerEvent = EVENT_NONE;
            }
        }

        // Resolve active event banner
        int resolvedEvent = parsedEventId != EVENT_NONE ? parsedEventId : localBannerEvent;
        int resolvedSec = parsedEventId != EVENT_NONE ? parsedEventSec : (int) Math.ceil(localBannerTimer);

        if (parsedEventId == EVENT_FATAL_DEATH || targetLoadPct > 0) {
            localBannerTimer = 0f;
            localBannerEvent = EVENT_NONE;
        }

        if (resolvedEvent != EVENT_NONE && resolvedEvent != eventId) {
            bannerAge = 0f;
        }
        eventId = resolvedEvent;
        eventSec = resolvedSec;

        if (eventId != EVENT_NONE && loadingAlpha < 0.5f) {
            lastActiveEventId = eventId;
            bannerAge += dt;
            bannerAlpha = Math.min(1f, bannerAlpha + dt * 5.0f);
            bannerSlide = Math.min(1f, bannerSlide + dt * 5.5f);
        } else {
            bannerAlpha = Math.max(0f, bannerAlpha - dt * 3.5f);
            bannerSlide = Math.max(0f, bannerSlide - dt * 4.0f);
        }

        // Clear Blood Moon vignette at dawn
        long timeOfDay = mc.level.getDayTime() % 24000L;
        if (timeOfDay < 12000L && bloodMoonActive) {
            bloodMoonActive = false;
        }

        // Edge vignettes / screen blooms
        if (eventId == EVENT_BLOOD_MOON || bloodMoonActive) {
            bloodMoonVignette = Math.min(1f, bloodMoonVignette + dt * 1.4f);
        } else {
            bloodMoonVignette = Math.max(0f, bloodMoonVignette - dt * 1.4f);
        }

        if (eventId == EVENT_ANGEL_REVIVE && loadingAlpha < 0.5f) {
            angelGlowAlpha = Math.min(1f, angelGlowAlpha + dt * 3.2f);
        } else {
            angelGlowAlpha = Math.max(0f, angelGlowAlpha - dt * 1.8f);
        }

        if ((eventId == EVENT_LIFE_LOST || eventId == EVENT_FATAL_DEATH) && loadingAlpha < 0.5f) {
            lifeLostFlashAlpha = Math.min(1f, lifeLostFlashAlpha + dt * 4.5f);
        } else {
            lifeLostFlashAlpha = Math.max(0f, lifeLostFlashAlpha - dt * 2.0f);
        }
    }
}
