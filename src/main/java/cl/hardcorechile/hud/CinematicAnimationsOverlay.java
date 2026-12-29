package cl.hardcorechile.hud;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hardcore Chile V13 — Studio-Grade Streamer Series Cinematics, Pixel-Art Emblem Banners,
 * Priority Queue (ZERO HUD Overlaps!), 100% Custom Bespoke .ogg Audio, & Directional Hit Arc.
 *
 * Placement discipline (ZERO overlap with Jade, BossBar, Xaero Minimap, 3-Lives Card, or Crosshair):
 * - All banners anchor cleanly centered at Y = 46 (below Jade & BossBar, well above Crosshair).
 * - Automatic priority queue yields to HardcoreHudRenderer major banners (Life Lost / Fatal Death /
 *   Angelic Revive / Downed Rescue / Totem) and plays queued cinematics cleanly afterward!
 */
public final class CinematicAnimationsOverlay {

    private enum Emblem {
        NETHER_CROWN,
        END_EYE,
        AETHER_WINGS,
        OTHERSIDE_SCULK,
        OVERWORLD_COMPASS,
        HORDE_SKULL,
        BOSS_CREST,
        BOSS_VICTORY_BLADE,
        DAWN_SUN,
        ROLE_CLERIC,
        ROLE_PYRO,
        ROLE_CRYO,
        ROLE_TANK,
        ROLE_ROGUE
    }

    private enum ParticleStyle {
        RISE_EMBERS,      // Nether / Pyro / Horde
        TWINKLE_STARS,    // End
        FLOAT_GOLDEN,     // Aether / Dawn / Cleric / Episode
        DRIFT_SCULK,      // Otherside / Cryo
        VICTORY_BURST,    // Boss Victory golden shower!
        CRIMSON_ASH       // Boss Presence / Blood Moon
    }

    private record QueuedCinematic(
            String kicker,
            String title,
            String subtitle,
            int accentArgb,
            int secondaryArgb,
            int glowRgb,
            Emblem emblem,
            ParticleStyle particleStyle,
            boolean letterbox,
            float durationSec,
            SoundEvent sound,
            float volume
    ) {}

    private static boolean enabled = true;
    private static final Deque<QueuedCinematic> QUEUE = new ArrayDeque<>();
    private static QueuedCinematic current = null;
    private static float bannerAge = 0f;
    private static float breathGap = 0f;
    private static long lastRenderNanos = 0L;
    private static float totalClock = 0f;

    // Tracking state
    private static ResourceKey<Level> lastDimension = null;
    private static int joinGraceTicks = 0;
    private static long lastSurvivedDay = -1L;
    private static int bossScanCooldown = 0;
    private static final Set<UUID> ANNOUNCED_BOSSES = new HashSet<>();

    // Last Breath adrenaline (<= 3 hearts) & Directional Combat Hit Arc
    private static float lowHpPulse = 0f;
    private static float shieldFlashAlpha = 0f;
    private static int prevHurtTime = 0;
    private static float hitArcAlpha = 0f;
    private static float hitArcRelAngleRad = 0f; // 0 = front, PI = behind, +PI/2 = right, -PI/2 = left

    private static final Pattern BOSS_DEFEATED_PATTERN = Pattern.compile("\\[JEFE\\s+CA[IÍ]DO\\]\\s*(.+?)(?:\\s+fue\\s+derrotado\\s+por\\s+[^A-Za-z0-9_]*([A-Za-z0-9_]{2,16})|\\s+ha\\s+sido\\s+derrotado)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ROLE_ASSIGNED_PATTERN = Pattern.compile("\\[CLASE\\s+DIABLO\\]\\s*[^A-Za-z0-9_]*([A-Za-z0-9_]{2,16}).*?\\[(CLERIGO|PIRO-MAGO|CRIOMANTE|GUARDIAN|PICARO)[^\\]]*\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern DAWN_CHAT_PATTERN = Pattern.compile("\\[D[IÍ]A\\s+(\\d+)\\]\\s*Amanece", Pattern.CASE_INSENSITIVE);

    private static final String[] COLOSSAL_BOSS_KEYWORDS = {
            "leviathan", "kraken", "bake_kujira", "karkinos",
            "blackstone_golem", "the_eye", "void_shadow",
            "returning_knight", "chaos_monarch", "accursed_lord", "draugr_boss",
            "moonknight", "day_stalker", "night_prowler", "frost_giant",
            "lich", "gauntlet", "obsidilith", "void_blossom",
            "captain_cornelia", "maze_mother", "ender_dragon", "wither", "warden",
            "valkyrie_queen", "slider", "sun_spirit", "corrupted_champion"
    };

    private CinematicAnimationsOverlay() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void toggle() {
        enabled = !enabled;
        if (!enabled) {
            current = null;
            QUEUE.clear();
        }
    }

    public static void init() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("animaciones")
                    .then(ClientCommandManager.literal("off").executes(ctx -> {
                        enabled = false;
                        current = null;
                        QUEUE.clear();
                        ctx.getSource().sendFeedback(Component.literal("[Animaciones] ")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal("Cinemáticas propias DESACTIVADAS.").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("on").executes(ctx -> {
                        enabled = true;
                        ctx.getSource().sendFeedback(Component.literal("[Animaciones] ")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal("Cinemáticas propias ACTIVADAS.").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_dimension")
                            .executes(ctx -> {
                                enabled = true;
                                enqueueDimension("aether:the_aether", true);
                                return 1;
                            })
                            .then(ClientCommandManager.argument("reino", StringArgumentType.word()).executes(ctx -> {
                                enabled = true;
                                String r = StringArgumentType.getString(ctx, "reino").toLowerCase(Locale.ROOT);
                                if (r.contains("nether")) enqueueDimension("minecraft:the_nether", true);
                                else if (r.contains("end")) enqueueDimension("minecraft:the_end", true);
                                else if (r.contains("other") || r.contains("sculk")) enqueueDimension("deeperdarker:otherside", true);
                                else if (r.contains("over")) enqueueDimension("minecraft:overworld", true);
                                else enqueueDimension("aether:the_aether", true);
                                return 1;
                            })))
                    .then(ClientCommandManager.literal("test_horda").executes(ctx -> {
                        enabled = true;
                        playNow(new QueuedCinematic("EVENTO NOCTURNO", "LA HORDA DESPIERTA",
                                "No podrás dormir  •  Sobrevive hasta el amanecer",
                                0xFFFF404A, 0xFFE3B353, 0xA81018, Emblem.HORDE_SKULL, ParticleStyle.RISE_EMBERS,
                                true, 5.6f, HardcoreChileCommon.SOUND_HORDE_HORN, 0.85f));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_jefe").executes(ctx -> {
                        enabled = true;
                        playNow(new QueuedCinematic("PRESENCIA COLOSAL", "LEVIATÁN ABISAL",
                                "Un depredador ancestral acecha cerca",
                                0xFFE3B353, 0xFFFF4D58, 0x8C151D, Emblem.BOSS_CREST, ParticleStyle.CRIMSON_ASH,
                                true, 5.6f, HardcoreChileCommon.SOUND_BOSS_PRESENCE, 0.85f));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_jefe_caido").executes(ctx -> {
                        enabled = true;
                        playNow(new QueuedCinematic("VICTORIA DEL EQUIPO", "JEFE CAÍDO",
                                "Leviatán Abisal  •  Derrotado por el equipo",
                                0xFFFFE599, 0xFFE3B353, 0xD99B38, Emblem.BOSS_VICTORY_BLADE, ParticleStyle.VICTORY_BURST,
                                true, 6.4f, HardcoreChileCommon.SOUND_BOSS_VICTORY, 0.90f));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_amanecer").executes(ctx -> {
                        enabled = true;
                        triggerDawnBanner(Math.max(2, HardcoreHudState.INSTANCE.currentDay), HardcoreHudState.INSTANCE.recordDays, true);
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_episodio").executes(ctx -> {
                        enabled = true;
                        triggerEpisodeRoleIntro(HardcoreHudState.INSTANCE.attempt, "PIRO-MAGO", true);
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_vida").executes(ctx -> {
                        enabled = true;
                        current = null;
                        String me = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getScoreboardName() : "Chevuno";
                        HardcoreHudState.INSTANCE.triggerPreviewMajorEvent(HardcoreHudState.EVENT_LIFE_LOST, me, "", 2, 6.2f);
                        playUiSound(HardcoreChileCommon.SOUND_LIFE_LOST, 0.95f);
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_muerte_final").executes(ctx -> {
                        enabled = true;
                        current = null;
                        String me = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getScoreboardName() : "Chevuno";
                        HardcoreHudState.INSTANCE.triggerPreviewMajorEvent(HardcoreHudState.EVENT_FATAL_DEATH, me, "", 0, 6.5f);
                        playUiSound(HardcoreChileCommon.SOUND_FINAL_DEATH, 0.95f);
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_angel").executes(ctx -> {
                        enabled = true;
                        current = null;
                        String me = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getScoreboardName() : "Chevuno";
                        HardcoreHudState.INSTANCE.triggerPreviewMajorEvent(HardcoreHudState.EVENT_ANGEL_REVIVE, me, "Doritodequeso", 2, 5.8f);
                        playUiSound(HardcoreChileCommon.SOUND_ANGEL_REVIVE, 0.95f);
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_golpe").executes(ctx -> {
                        enabled = true;
                        hitArcRelAngleRad = (float) (Math.PI * 0.65);
                        hitArcAlpha = 1.0f;
                        return 1;
                    }))
            );
        });
    }

    public static void triggerDawnBanner(int day, int recordDays, boolean immediate) {
        if (!enabled) return;
        String sub = (day >= recordDays && day > 1)
                ? ("Nuevo récord del equipo  •  Intento #" + HardcoreHudState.INSTANCE.attempt)
                : ("Sobreviviste otra noche  •  Intento #" + HardcoreHudState.INSTANCE.attempt);
        QueuedCinematic q = new QueuedCinematic("AMANECER SOBREVIVIDO", "DÍA " + day, sub,
                0xFFFFE082, 0xFFE3B353, 0xD99B38, Emblem.DAWN_SUN, ParticleStyle.FLOAT_GOLDEN,
                false, 5.4f, HardcoreChileCommon.SOUND_DAWN_CHIME, 0.80f);
        if (immediate) playNow(q); else enqueue(q);
    }

    private static void triggerEpisodeRoleIntro(int attempt, String roleKey, boolean immediate) {
        if (!enabled) return;
        String upper = roleKey.toUpperCase(Locale.ROOT);
        Emblem emb;
        String roleTitle;
        String roleSub;
        int acc;
        int glow;
        ParticleStyle ps;
        if (upper.contains("CLERIGO")) {
            emb = Emblem.ROLE_CLERIC; roleTitle = "CLÉRIGO  •  SANADOR";
            roleSub = "Varita de Acólito (curación sin runas)  •  Soporte del equipo";
            acc = 0xFF6EE7B7; glow = 0x2F855A; ps = ParticleStyle.FLOAT_GOLDEN;
        } else if (upper.contains("PIRO")) {
            emb = Emblem.ROLE_PYRO; roleTitle = "PIRO-MAGO  •  ATAQUE";
            roleSub = "Varita de Novato (fuego sin runas)  •  Daño elemental";
            acc = 0xFFFF6B4A; glow = 0xB8291E; ps = ParticleStyle.RISE_EMBERS;
        } else if (upper.contains("CRIO")) {
            emb = Emblem.ROLE_CRYO; roleTitle = "CRIOMANTE  •  CONTROL";
            roleSub = "Varita de Escarcha (ralentiza sin runas)  •  Control de masas";
            acc = 0xFF67E8F9; glow = 0x0E7490; ps = ParticleStyle.DRIFT_SCULK;
        } else if (upper.contains("GUARD")) {
            emb = Emblem.ROLE_TANK; roleTitle = "GUARDIÁN  •  TANQUE";
            roleSub = "Gran Martillo Sísmico + Escudo Cometa  •  Primera línea";
            acc = 0xFFE3B353; glow = 0xA67C2E; ps = ParticleStyle.FLOAT_GOLDEN;
        } else {
            emb = Emblem.ROLE_ROGUE; roleTitle = "PÍCARO  •  ASESINO";
            roleSub = "Doble Daga + Abanico de Cuchillos (sin runas)  •  Agilidad";
            acc = 0xFFD8B4FE; glow = 0x7E22CE; ps = ParticleStyle.TWINKLE_STARS;
        }
        QueuedCinematic q = new QueuedCinematic("INTENTO  #" + Math.max(1, attempt) + "  •  CLASE ASIGNADA",
                roleTitle, roleSub, acc, 0xFFFFE599, glow, emb, ps,
                true, 6.0f, HardcoreChileCommon.SOUND_EPISODE_INTRO, 0.85f);
        if (immediate) playNow(q); else enqueue(q);
    }

    public static void onServerChat(String raw) {
        if (!enabled || raw == null || raw.isEmpty()) return;
        String clean = raw.replaceAll("§.", "").trim();
        String low = clean.toLowerCase(Locale.ROOT);

        // 1. Boss Victory Broadcast ("[JEFE CAÍDO] ...")
        Matcher mBoss = BOSS_DEFEATED_PATTERN.matcher(clean);
        if (mBoss.find()) {
            String bossName = mBoss.group(1).trim();
            String slayer = mBoss.group(2) != null ? mBoss.group(2).trim() : "";
            String sub = slayer.isEmpty() ? (bossName + " ha caído ante el equipo") : (bossName + "  •  Derrotado por " + slayer);
            enqueue(new QueuedCinematic("VICTORIA DEL EQUIPO", "JEFE CAÍDO", sub,
                    0xFFFFE599, 0xFFE3B353, 0xD99B38, Emblem.BOSS_VICTORY_BLADE, ParticleStyle.VICTORY_BURST,
                    true, 6.4f, HardcoreChileCommon.SOUND_BOSS_VICTORY, 0.92f));
            return;
        }

        // 2. Episode / Diablo Class Intro for local player ("[CLASE DIABLO] <Me> -> [PIRO-MAGO...]")
        Matcher mRole = ROLE_ASSIGNED_PATTERN.matcher(clean);
        if (mRole.find()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mRole.group(1).equalsIgnoreCase(mc.player.getScoreboardName())) {
                triggerEpisodeRoleIntro(HardcoreHudState.INSTANCE.attempt, mRole.group(2), false);
            }
            return;
        }

        // 2b. Unified Dawn Chat Trigger ("[DIA X] Amanece...") so sleep-skipped nights & server days ALWAYS show!
        Matcher mDawn = DAWN_CHAT_PATTERN.matcher(clean);
        if (mDawn.find()) {
            try {
                int dayNum = Integer.parseInt(mDawn.group(1));
                long dayIdx = Math.max(1, dayNum - 1);
                if (dayIdx > lastSurvivedDay) {
                    lastSurvivedDay = dayIdx;
                    triggerDawnBanner(dayNum, HardcoreHudState.INSTANCE.recordDays, false);
                }
            } catch (NumberFormatException ignored) {}
            return;
        }

        // 3. Horde Night / Blood Moon
        if (low.contains("horde night") || low.contains("noche de horda") || low.contains("noche de los no muertos")
                || low.contains("the undead rise") || low.contains("una horda se acerca")) {
            enqueue(new QueuedCinematic("EVENTO NOCTURNO", "LA HORDA DESPIERTA",
                    "No podrás dormir  •  Resiste hasta el amanecer",
                    0xFFFF424D, 0xFFE3B353, 0xA81018, Emblem.HORDE_SKULL, ParticleStyle.RISE_EMBERS,
                    true, 5.8f, HardcoreChileCommon.SOUND_HORDE_HORN, 0.85f));
        } else if ((low.contains("blood moon") || low.contains("luna de sangre")) && (low.contains("rises") || low.contains("sale") || low.contains("asciende"))) {
            enqueue(new QueuedCinematic("EVENTO LUNAR", "LUNA DE SANGRE",
                    "Los monstruos se vuelven más fuertes esta noche",
                    0xFFFF3038, 0xFFE3B353, 0x9E0B14, Emblem.HORDE_SKULL, ParticleStyle.CRIMSON_ASH,
                    true, 5.8f, HardcoreChileCommon.SOUND_HORDE_HORN, 0.80f));
        }
    }

    public static void tick(Minecraft mc) {
        if (!enabled || mc.player == null || mc.level == null) {
            if (mc.player == null) {
                lastDimension = null;
                joinGraceTicks = 0;
                lastSurvivedDay = -1L;
                ANNOUNCED_BOSSES.clear();
                current = null;
                QUEUE.clear();
                hitArcAlpha = 0f;
            }
            return;
        }
        if (mc.isPaused()) return;

        LocalPlayer player = mc.player;
        Level level = mc.level;
        joinGraceTicks++;

        // 1. Dimension Transition Detection (NEVER fire "Regreso al Overworld" on Overworld<->WorldReset or Lobby!)
        ResourceKey<Level> curDim = level.dimension();
        if (lastDimension == null) {
            lastDimension = curDim;
            lastSurvivedDay = level.getDayTime() / 24000L;
        } else if (!curDim.equals(lastDimension)) {
            String prevStr = lastDimension.location().toString().toLowerCase(Locale.ROOT);
            String curStr = curDim.location().toString().toLowerCase(Locale.ROOT);
            lastDimension = curDim;
            boolean prevIsOverOrLobby = prevStr.contains("overworld") || prevStr.contains("lobby");
            boolean curIsOverOrLobby = curStr.contains("overworld") || curStr.contains("lobby");
            if (joinGraceTicks > 40 && !(prevIsOverOrLobby && curIsOverOrLobby)) {
                enqueueDimension(curStr, false);
            }
        }

        // 2. Unified Dawn Survived Detection (Overworld, Day >= 2, crossing sunrise)
        String dimStr = curDim.location().toString();
        boolean isOverworld = dimStr.equals("minecraft:overworld") || dimStr.contains("overworld");
        if (isOverworld && joinGraceTicks > 100 && !player.isSpectator()) {
            long dayIdx = level.getDayTime() / 24000L;
            long tod = level.getDayTime() % 24000L;
            if (dayIdx >= 1 && dayIdx > lastSurvivedDay && tod >= 10 && tod <= 260) {
                lastSurvivedDay = dayIdx;
                triggerDawnBanner((int) dayIdx + 1, HardcoreHudState.INSTANCE.recordDays, false);
            } else if (dayIdx > lastSurvivedDay && tod > 260) {
                lastSurvivedDay = dayIdx;
            }
        }

        // 3. Colossal Boss Proximity Discovery (every 1.25s, lightweight AABB scan)
        if (bossScanCooldown > 0) {
            bossScanCooldown--;
        } else if (joinGraceTicks > 80) {
            bossScanCooldown = 25;
            AABB box = player.getBoundingBox().inflate(44.0);
            List<Entity> nearby = level.getEntities(player, box, e -> e instanceof LivingEntity && e.isAlive());
            for (Entity e : nearby) {
                if (ANNOUNCED_BOSSES.contains(e.getUUID())) continue;
                ResourceLocation eid = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
                String path = eid.getPath().toLowerCase(Locale.ROOT);
                if (path.contains("skull") || path.contains("skeleton") || path.contains("projectile") || path.contains("minion") || path.contains("cat") || path.contains("witch")) continue;
                boolean isBoss = false;
                for (String kw : COLOSSAL_BOSS_KEYWORDS) {
                    if (path.contains(kw)) {
                        isBoss = true;
                        break;
                    }
                }
                if (isBoss) {
                    ANNOUNCED_BOSSES.add(e.getUUID());
                    if (ANNOUNCED_BOSSES.size() > 64) ANNOUNCED_BOSSES.clear();
                    String bossName = e.getDisplayName().getString().toUpperCase(Locale.ROOT);
                    enqueue(new QueuedCinematic("PRESENCIA COLOSAL", bossName,
                            "Un enemigo de nivel jefe se encuentra cerca",
                            0xFFE3B353, 0xFFFF4D58, 0x8A151D, Emblem.BOSS_CREST, ParticleStyle.CRIMSON_ASH,
                            true, 5.6f, HardcoreChileCommon.SOUND_BOSS_PRESENCE, 0.82f));
                    break;
                }
            }
        }

        // 4. Last Breath Adrenaline (<= 3 hearts) & Directional Combat Hit Arc
        boolean lowHp = !player.isCreative() && !player.isSpectator()
                && player.isAlive() && player.getHealth() > 0f && player.getHealth() <= 6.0f
                && !net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager.isKnockedOut(player);
        lowHpPulse = lowHp ? Math.min(1f, lowHpPulse + 0.06f) : Math.max(0f, lowHpPulse - 0.08f);

        // Detect new damage impact -> compute exact directional angle to attacker!
        if (player.hurtTime > prevHurtTime && player.hurtTime >= 8) {
            if (player.isBlocking()) {
                shieldFlashAlpha = 0.65f;
            } else {
                // Find nearest threatening mob or last hurt mob for directional indicator
                LivingEntity attacker = player.getLastHurtByMob();
                if (attacker != null && attacker != player) {
                    double dx = attacker.getX() - player.getX();
                    double dz = attacker.getZ() - player.getZ();
                    double worldAngle = Math.atan2(-dx, dz); // Minecraft yaw convention (0 = +Z South)
                    double playerYaw = Math.toRadians(player.getYRot());
                    hitArcRelAngleRad = (float) wrapRad(worldAngle - playerYaw);
                    hitArcAlpha = 1.0f;
                } else {
                    // Fallback to vanilla hurtDir degrees
                    hitArcRelAngleRad = (float) Math.toRadians(player.getHurtDir());
                    hitArcAlpha = 0.85f;
                }
            }
        }
        prevHurtTime = player.hurtTime;

        if (shieldFlashAlpha > 0f) shieldFlashAlpha = Math.max(0f, shieldFlashAlpha - 0.08f);
        if (hitArcAlpha > 0f) hitArcAlpha = Math.max(0f, hitArcAlpha - 0.032f); // ~1.55s smooth fade!
    }

    private static void enqueueDimension(String dimId, boolean immediate) {
        String low = dimId.toLowerCase(Locale.ROOT);
        QueuedCinematic q;
        if (low.contains("nether")) {
            q = new QueuedCinematic("DIMENSIÓN DESCUBIERTA", "EL NETHER", "Tierras del Fuego Eterno",
                    0xFFFF6B35, 0xFFFFD166, 0xA82010, Emblem.NETHER_CROWN, ParticleStyle.RISE_EMBERS,
                    true, 5.8f, HardcoreChileCommon.SOUND_DIM_NETHER, 0.85f);
        } else if (low.contains("the_end") || low.endsWith(":end")) {
            q = new QueuedCinematic("DIMENSIÓN DESCUBIERTA", "EL END", "El Vacío Entre las Estrellas",
                    0xFFD8B4FE, 0xFFA855F7, 0x5A189A, Emblem.END_EYE, ParticleStyle.TWINKLE_STARS,
                    true, 5.8f, HardcoreChileCommon.SOUND_DIM_END, 0.85f);
        } else if (low.contains("aether")) {
            q = new QueuedCinematic("DIMENSIÓN DESCUBIERTA", "EL AETHER", "Reino Celestial Sobre las Nubes",
                    0xFFFFE599, 0xFF93C5FD, 0xB89635, Emblem.AETHER_WINGS, ParticleStyle.FLOAT_GOLDEN,
                    true, 5.8f, HardcoreChileCommon.SOUND_DIM_AETHER, 0.85f);
        } else if (low.contains("otherside")) {
            q = new QueuedCinematic("DIMENSIÓN DESCUBIERTA", "THE OTHERSIDE", "Donde el Sculk Nunca Duerme",
                    0xFF2EC4B6, 0xFF99F6E4, 0x0B525B, Emblem.OTHERSIDE_SCULK, ParticleStyle.DRIFT_SCULK,
                    true, 5.8f, HardcoreChileCommon.SOUND_DIM_OTHERSIDE, 0.85f);
        } else if (low.contains("overworld")) {
            q = new QueuedCinematic("REGRESO AL MUNDO", "EL OVERWORLD", "De vuelta a la superficie",
                    0xFFE3B353, 0xFF6EE7B7, 0x2B593F, Emblem.OVERWORLD_COMPASS, ParticleStyle.FLOAT_GOLDEN,
                    false, 4.8f, HardcoreChileCommon.SOUND_DAWN_CHIME, 0.72f);
        } else {
            return;
        }
        if (immediate) playNow(q); else enqueue(q);
    }

    private static void enqueue(QueuedCinematic q) {
        if (QUEUE.size() < 4) {
            QUEUE.addLast(q);
        }
    }

    private static void playNow(QueuedCinematic q) {
        QUEUE.clear();
        current = q;
        bannerAge = 0f;
        breathGap = 0f;
        playUiSound(q.sound(), q.volume());
    }

    private static void playUiSound(SoundEvent sound, float vol) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null && sound != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0f, vol));
        }
    }

    public static void render(GuiGraphics g) {
        if (!enabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;
        if (HardcoreHudState.INSTANCE.loadingAlpha > 0.5f) return;

        long now = System.nanoTime();
        float dt = (lastRenderNanos == 0L) ? 0.016f : (now - lastRenderNanos) / 1_000_000_000f;
        lastRenderNanos = now;
        dt = Mth.clamp(dt, 0.001f, 0.06f);
        totalClock += dt;

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        // 1. Last Breath rhythmic crimson edge pulse (<= 3 hearts)
        if (lowHpPulse > 0.02f) {
            float beat = 0.52f + 0.48f * Mth.sin(totalClock * 5.2f);
            int a = Mth.clamp((int) (lowHpPulse * beat * 92), 0, 105);
            int col = (a << 24) | 0x8A0A12;
            int h = Math.max(14, sh / 8);
            g.fillGradient(0, 0, sw, h, col, 0x008A0A12);
            g.fillGradient(0, sh - h, sw, sh, 0x008A0A12, col);
        }

        // 2. Shield block crisp golden rim micro-flash
        if (shieldFlashAlpha > 0.02f) {
            int a = Mth.clamp((int) (shieldFlashAlpha * 95), 0, 95);
            int col = (a << 24) | 0xFFE599;
            g.fill(0, 0, sw, 3, col);
            g.fill(0, sh - 3, sw, sh, col);
        }

        // 3. AAA Directional Hit Arc around crosshair (points directly toward attacker!)
        if (hitArcAlpha > 0.02f && mc.screen == null) {
            renderDirectionalHitArc(g, sw / 2, sh / 2, hitArcRelAngleRad, hitArcAlpha);
        }

        // 4. Pause cinematic queue & timer while any full-screen loading/menu UI (e.g. ReceivingLevelScreen) is visible!
        // That way Nether/End/Aether transition banners reveal cleanly AFTER chunks finish loading!
        if (mc.screen != null) {
            return;
        }

        // 5. Priority Queue Gate: NEVER overlap HardcoreHudRenderer's major banners (Life Lost / Angel / Fatal / Rescue)!
        if (HardcoreHudState.INSTANCE.isMajorBannerActive()) {
            return;
        }

        if (current == null) {
            if (breathGap > 0f) {
                breathGap -= dt;
                return;
            }
            if (!QUEUE.isEmpty()) {
                current = QUEUE.pollFirst();
                bannerAge = 0f;
                playUiSound(current.sound(), current.volume());
            } else {
                return;
            }
        }

        bannerAge += dt;
        if (bannerAge >= current.durationSec()) {
            current = null;
            breathGap = 0.45f;
            return;
        }

        renderStudioBanner(g, mc.font, sw, sh, current, bannerAge);
    }

    private static void renderDirectionalHitArc(GuiGraphics g, int cx, int cy, float relAngle, float alpha) {
        // relAngle: 0 = front (top of screen, -Y), +PI/2 = right (+X), PI = behind (+Y)
        float radius = 29f;
        int mainA = Mth.clamp((int) (alpha * 225), 0, 225);
        int hiA   = Mth.clamp((int) (alpha * 245), 0, 245);
        // Draw crisp 15-point curved crimson arc + bright tip chevron
        for (int i = -7; i <= 7; i++) {
            float ang = relAngle + i * 0.068f;
            float fade = 1f - Math.abs(i) / 8.2f;
            int a = Mth.clamp((int) (mainA * fade), 8, 235);
            float px = cx + Mth.sin(ang) * radius;
            float py = cy - Mth.cos(ang) * radius;
            int sz = (Math.abs(i) <= 2) ? 3 : 2;
            g.fill((int) px - sz / 2, (int) py - sz / 2, (int) px + (sz + 1) / 2, (int) py + (sz + 1) / 2, (a << 24) | 0xE6222E);
        }
        // Sharp outer pointer pip at exact direction
        float tipX = cx + Mth.sin(relAngle) * (radius + 4f);
        float tipY = cy - Mth.cos(relAngle) * (radius + 4f);
        g.fill((int) tipX - 1, (int) tipY - 1, (int) tipX + 2, (int) tipY + 2, (hiA << 24) | 0xFFFFB2B8);
    }

    private static void renderStudioBanner(GuiGraphics g, Font font, int sw, int sh, QueuedCinematic q, float age) {
        float dur = q.durationSec();
        // Smooth cubic fade-in (0.65s), long appreciable hold, smooth fade-out (1.0s)
        float alpha;
        if (age < 0.65f) {
            float u = age / 0.65f;
            alpha = 1f - (1f - u) * (1f - u) * (1f - u);
        } else if (age > dur - 1.0f) {
            float u = Mth.clamp((dur - age) / 1.0f, 0f, 1f);
            alpha = u * u;
        } else {
            alpha = 1f;
        }
        if (alpha <= 0.01f) return;

        // 1. Sleek subtle cinema letterbox bars (only 14px so it NEVER clips Minimap or Hotbar!)
        if (q.letterbox()) {
            int barH = Math.round(13f * alpha);
            int barA = Mth.clamp((int) (alpha * 165), 0, 165);
            g.fill(0, 0, sw, barH, (barA << 24) | 0x050609);
            g.fill(0, sh - barH, sw, sh, (barA << 24) | 0x050609);
            int rimA = Mth.clamp((int) (alpha * 105), 0, 105);
            g.fill(0, barH, sw, barH + 1, (rimA << 24) | q.glowRgb());
            g.fill(0, sh - barH - 1, sw, sh - barH, (rimA << 24) | q.glowRgb());
        }

        // 2. Soft themed ambient top-edge atmospheric bloom
        int bloomA = Mth.clamp((int) (alpha * 48f * (0.78f + 0.22f * Mth.sin(age * 3.0f))), 0, 60);
        g.fillGradient(0, 0, sw, 54, (bloomA << 24) | q.glowRgb(), q.glowRgb());

        // 3. Anchor cleanly at Y = 48 (BELOW Jade/BossBar, CENTERED away from Minimap & 3-Lives Card!)
        int titleW = (int) (font.width(q.title()) * 1.25f);
        int subW = font.width(q.subtitle());
        int kickW = font.width(q.kicker());
        int panelW = Math.min(sw - 120, Math.max(248, Math.max(titleW, Math.max(subW, kickW)) + 78));
        int panelH = 54;
        int px = (sw - panelW) / 2;
        float slide = 1f - (1f - Mth.clamp(age / 0.65f, 0f, 1f)) * (1f - Mth.clamp(age / 0.65f, 0f, 1f));
        int py = (int) (48 - (1f - slide) * 14f);
        int cx = sw / 2;

        // 4. Live 26-particle animated HUD emitter behind & around the banner!
        renderHudParticles(g, px, py, panelW, panelH, q.particleStyle(), q.accentArgb(), q.secondaryArgb(), alpha, age);

        // 5. Outer glow aura + Obsidian Gilded Studio Frame
        float breathe = 0.65f + 0.35f * Mth.sin(age * 3.6f);
        int auraA = Mth.clamp((int) (alpha * 42f * breathe), 0, 56);
        g.fill(px - 3, py - 3, px + panelW + 3, py + panelH + 3, (auraA << 24) | q.glowRgb());
        drawObsidianBannerFrame(g, px, py, panelW, panelH, q.accentArgb(), q.secondaryArgb(), alpha);

        // 6. Hand-Crafted 2x Pixel-Art Emblem (26x26 crisp art in left gilded medallion!)
        int medX = px + 11;
        int medY = py + 11;
        int medS = 32;
        int medBgA = Mth.clamp((int) (alpha * 220), 0, 220);
        g.fill(medX, medY, medX + medS, medY + medS, (medBgA << 24) | 0x07090F);
        drawBorder(g, medX, medY, medS, medS, (Mth.clamp((int) (alpha * 195), 0, 195) << 24) | (q.accentArgb() & 0xFFFFFF));
        // Subtle glow inside medallion
        int innerGlowA = Mth.clamp((int) (alpha * 48f * breathe), 0, 64);
        g.fill(medX + 1, medY + 1, medX + medS - 1, medY + medS - 1, (innerGlowA << 24) | q.glowRgb());
        drawPixelArtEmblem(g, q.emblem(), medX + 3, medY + 3, q.accentArgb(), q.secondaryArgb(), alpha, age);

        // 7. Right typography block (Kicker + Ornamental Rule + Scaled Title + Subtitle)
        int textLeft = medX + medS + 10;
        int textCx = textLeft + (px + panelW - 10 - textLeft) / 2;
        int aByte = Mth.clamp((int) (alpha * 255), 4, 255);

        // Kicker (small crisp uppercase eyebrow)
        int kickCol = (Mth.clamp((int) (alpha * 215), 4, 215) << 24) | (q.secondaryArgb() & 0xFFFFFF);
        g.drawCenteredString(font, q.kicker(), textCx, py + 7, kickCol);

        // Expanding ornamental hairline rule under kicker
        float lineExp = Mth.clamp(age / 0.75f, 0f, 1f);
        lineExp = 1f - (1f - lineExp) * (1f - lineExp);
        int halfRule = (int) (((px + panelW - 16 - textLeft) * 0.46f) * lineExp);
        int ruleA = Mth.clamp((int) (alpha * 175), 0, 175);
        g.fill(textCx - halfRule, py + 17, textCx + halfRule, py + 18, (ruleA << 24) | (q.accentArgb() & 0xFFFFFF));
        g.fill(textCx - 1, py + 16, textCx + 2, py + 19, (aByte << 24) | (q.secondaryArgb() & 0xFFFFFF));

        // Main Title (1.25x crisp scale)
        int titleCol = (aByte << 24) | (q.accentArgb() & 0xFFFFFF);
        g.pose().pushPose();
        g.pose().translate(textCx, py + 22, 0);
        g.pose().scale(1.25f, 1.25f, 1.0f);
        g.drawString(font, q.title(), -font.width(q.title()) / 2, 0, titleCol, true);
        g.pose().popPose();

        // Subtitle in crisp warm ivory
        int subCol = (Mth.clamp((int) (alpha * 235), 4, 235) << 24) | 0xEAE6DC;
        g.drawCenteredString(font, q.subtitle(), textCx, py + 39, subCol);
    }

    private static void renderHudParticles(GuiGraphics g, int px, int py, int pw, int ph,
                                           ParticleStyle style, int c1, int c2, float alpha, float age) {
        int count = 26;
        for (int i = 0; i < count; i++) {
            float seed = i * 1.618034f;
            float x, y;
            float flick = 0.45f + 0.55f * Mth.sin(age * (3.5f + (i % 4)) + seed * 4f);
            int sz = (i % 4 == 0) ? 2 : 1;

            switch (style) {
                case RISE_EMBERS -> {
                    x = px - 12 + ((seed * 137.5f + Mth.sin(age * 1.8f + seed) * 14f) % (pw + 24) + (pw + 24)) % (pw + 24);
                    float sp = 18f + (i % 5) * 7f;
                    y = py + ph + 8 - ((age * sp + i * 11f) % (ph + 26));
                }
                case TWINKLE_STARS -> {
                    x = px - 16 + ((seed * 173.3f) % (pw + 32));
                    y = py - 8 + ((seed * 67.1f + Mth.sin(age * 1.2f + seed) * 5f) % (ph + 18) + (ph + 18)) % (ph + 18);
                    flick = 0.25f + 0.75f * Math.abs(Mth.sin(age * 4.2f + seed * 5f));
                }
                case VICTORY_BURST -> {
                    float ang = (float) (i * (Math.PI * 2.0 / count) + 0.12);
                    float sp = 28f + (i % 5) * 14f;
                    float t = Math.min(age, 3.2f);
                    x = (px + pw * 0.5f) + Mth.cos(ang) * sp * t * 1.35f;
                    y = (py + ph * 0.45f) + Mth.sin(ang) * sp * t * 0.55f + 6f * t * t;
                    flick *= Mth.clamp(1.1f - age / 4.2f, 0.15f, 1f);
                }
                case DRIFT_SCULK -> {
                    x = px - 10 + ((seed * 149.7f + age * (8f + (i % 3) * 4f)) % (pw + 20));
                    y = py - 4 + ((seed * 53.3f + Mth.sin(age * 2.1f + seed) * 9f) % (ph + 12) + (ph + 12)) % (ph + 12);
                }
                case CRIMSON_ASH -> {
                    x = px - 14 + ((seed * 161.1f - age * (10f + (i % 4) * 5f)) % (pw + 28) + (pw + 28)) % (pw + 28);
                    y = py - 8 + ((age * (12f + (i % 4) * 4f) + i * 9f) % (ph + 22));
                }
                default -> { // FLOAT_GOLDEN (Aether / Dawn / Cleric)
                    x = px - 12 + ((seed * 151.3f + Mth.sin(age * 1.3f + seed) * 12f) % (pw + 24) + (pw + 24)) % (pw + 24);
                    y = py + ph + 6 - ((age * (11f + (i % 4) * 5f) + i * 13f) % (ph + 22));
                }
            }
            int pa = Mth.clamp((int) (alpha * flick * 200f), 0, 220);
            int rgb = (i % 3 == 0) ? 0xFFF4CC : ((i % 2 == 0) ? (c1 & 0xFFFFFF) : (c2 & 0xFFFFFF));
            g.fill((int) x, (int) y, (int) x + sz, (int) y + sz, (pa << 24) | rgb);
        }
    }

    private static void drawObsidianBannerFrame(GuiGraphics g, int x, int y, int w, int h, int acc, int sec, float alpha) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, (Mth.clamp((int) (alpha * 115), 0, 115) << 24));
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, (Mth.clamp((int) (alpha * 235), 0, 235) << 24) | 0x050609);
        g.fillGradient(x, y, x + w, y + h,
                (Mth.clamp((int) (alpha * 226), 0, 226) << 24) | 0x0B0D14,
                (Mth.clamp((int) (alpha * 212), 0, 212) << 24) | 0x151A26);
        drawBorder(g, x, y, w, h, (Mth.clamp((int) (alpha * 255), 0, 255) << 24) | 0x262D3E);
        // Top accent bar & gilded corner brackets
        g.fill(x, y, x + w, y + 2, (Mth.clamp((int) (alpha * 255), 0, 255) << 24) | (acc & 0xFFFFFF));
        g.fill(x + 1, y + 2, x + w - 1, y + 3, (Mth.clamp((int) (alpha * 75), 0, 75) << 24) | 0xFFFFFF);
        int brk = (Mth.clamp((int) (alpha * 225), 0, 225) << 24) | (sec & 0xFFFFFF);
        int L = 5;
        g.fill(x, y, x + L, y + 1, brk); g.fill(x, y, x + 1, y + L, brk);
        g.fill(x + w - L, y, x + w, y + 1, brk); g.fill(x + w - 1, y, x + w, y + L, brk);
        g.fill(x, y + h - 1, x + L, y + h, brk); g.fill(x, y + h - L, x + 1, y + h, brk);
        g.fill(x + w - L, y + h - 1, x + w, y + h, brk); g.fill(x + w - 1, y + h - L, x + w, y + h, brk);
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    // =========================================================================
    // HAND-CRAFTED 13x13 PIXEL-ART EMBLEM SPRITE ENGINE (Rendered crisp 2x = 26x26!)
    // Palette codes: '.'=transparent, '1'=dark shade, '2'=primary accent, '3'=secondary, '4'=bright white/gold core
    // =========================================================================
    private static void drawPixelArtEmblem(GuiGraphics g, Emblem emb, int x0, int y0, int c1, int c2, float alpha, float age) {
        String[] art = switch (emb) {
            case NETHER_CROWN -> new String[]{
                    "......4......",
                    ".....343.....",
                    "..3..232..3..",
                    "..23.242.32..",
                    ".12223432221.",
                    ".12324442321.",
                    "..122343221..",
                    "..122232221..",
                    "...1222221...",
                    "..133333331..",
                    "..122242221..",
                    "..111111111..",
                    "............."
            };
            case END_EYE -> new String[]{
                    ".............",
                    "....12221....",
                    "..123333321..",
                    ".12322422321.",
                    "1232144412321",
                    "1232141412321",
                    "1232141412321",
                    "1232144412321",
                    ".12322422321.",
                    "..123333321..",
                    "....12221....",
                    "......3......",
                    "............."
            };
            case AETHER_WINGS -> new String[]{
                    "....22222....",
                    "..244444442..",
                    ".............",
                    "122..343..221",
                    "1342.242.2431",
                    ".13423432431.",
                    "..123444321..",
                    "...1234321...",
                    "....12321....",
                    ".....121.....",
                    "......1......",
                    ".............",
                    "............."
            };
            case OTHERSIDE_SCULK -> new String[]{
                    ".....121.....",
                    "...1234321...",
                    "..121121121..",
                    ".121.242.121.",
                    "121.24442.121",
                    "132.42124.231",
                    "121.24442.121",
                    ".121.242.121.",
                    "..121121121..",
                    "...1234321...",
                    ".....121.....",
                    ".............",
                    "............."
            };
            case OVERWORLD_COMPASS -> new String[]{
                    "......4......",
                    ".....343.....",
                    "....12421....",
                    "...12.2.21...",
                    "..12..2..21..",
                    ".32...4...23.",
                    "4422244422244",
                    ".32...4...23.",
                    "..12..2..21..",
                    "...12.2.21...",
                    "....12421....",
                    ".....343.....",
                    "......4......"
            };
            case HORDE_SKULL -> new String[]{
                    "2...........2",
                    "22..12221..22",
                    ".21233333212.",
                    "..134444431..",
                    "..134114131..",
                    "..134114131..",
                    "..134434431..",
                    "...1341431...",
                    "...1233321...",
                    "....12121....",
                    "....12121....",
                    ".............",
                    "............."
            };
            case BOSS_CREST -> new String[]{
                    ".3....4....3.",
                    ".23..242..32.",
                    ".22223432222.",
                    "..122444221..",
                    "..132222231..",
                    ".13214441231.",
                    ".12214141221.",
                    "..122444221..",
                    "...1222221...",
                    "....12321....",
                    ".....141.....",
                    "......1......",
                    "............."
            };
            case BOSS_VICTORY_BLADE -> new String[]{
                    "......4......",
                    ".....343.....",
                    ".....242.....",
                    "..3..242..3..",
                    "..23.242.32..",
                    "...2324232...",
                    "....23432....",
                    "..122343221..",
                    "..111242111..",
                    ".....242.....",
                    ".....131.....",
                    "....12421....",
                    ".....111....."
            };
            case DAWN_SUN -> new String[]{
                    "......4......",
                    "..3...3...3..",
                    "...3..2..3...",
                    ".....242.....",
                    "...2344432...",
                    ".32244444223.",
                    "...2444442...",
                    "..234444432..",
                    "1222334332221",
                    "1112223222111",
                    "..111111111..",
                    ".............",
                    "............."
            };
            case ROLE_CLERIC -> new String[]{
                    ".....131.....",
                    ".....242.....",
                    ".....242.....",
                    ".....242.....",
                    ".12223432221.",
                    ".34444444443.",
                    ".12223432221.",
                    ".....242.....",
                    ".....242.....",
                    ".....242.....",
                    ".....242.....",
                    ".....131.....",
                    "............."
            };
            case ROLE_PYRO -> new String[]{
                    "......4......",
                    ".....34......",
                    "....2342.....",
                    "...234432....",
                    "..23444432...",
                    "..23422432...",
                    ".1234244321..",
                    ".1234444321..",
                    "..12344321...",
                    "...123321....",
                    "....1221.....",
                    ".....11......",
                    "............."
            };
            case ROLE_CRYO -> new String[]{
                    "......4......",
                    ".....242.....",
                    "..2...4...2..",
                    "...2.343.2...",
                    "....24442....",
                    ".23.34443.32.",
                    "4444444444444",
                    ".23.34443.32.",
                    "....24442....",
                    "...2.343.2...",
                    "..2...4...2..",
                    ".....242.....",
                    "......4......"
            };
            case ROLE_TANK -> new String[]{
                    "..122222221..",
                    ".12333433321.",
                    ".12322422321.",
                    ".12322422321.",
                    ".12344444321.",
                    ".12322422321.",
                    "..123242321..",
                    "..123242321..",
                    "...1234321...",
                    "....12421....",
                    ".....131.....",
                    "......1......",
                    "............."
            };
            case ROLE_ROGUE -> new String[]{
                    ".4.........4.",
                    ".34.......43.",
                    "..24.....42..",
                    "...24...42...",
                    "....24.42....",
                    ".....343.....",
                    "....24.42....",
                    "...32...23...",
                    "..13.....31..",
                    ".12.......21.",
                    ".1.........1.",
                    ".............",
                    "............."
            };
        };

        int aByte = Mth.clamp((int) (alpha * 255), 4, 255);
        int darkRgb = darkenRgb(c1, 0.35f);
        float pulse = 0.85f + 0.15f * Mth.sin(age * 4.5f);
        int coreA = Mth.clamp((int) (alpha * 255 * pulse), 4, 255);

        for (int r = 0; r < art.length; r++) {
            String row = art[r];
            for (int c = 0; c < row.length(); c++) {
                char ch = row.charAt(c);
                if (ch == '.') continue;
                int col = switch (ch) {
                    case '1' -> (aByte << 24) | darkRgb;
                    case '2' -> (aByte << 24) | (c1 & 0xFFFFFF);
                    case '3' -> (aByte << 24) | (c2 & 0xFFFFFF);
                    default  -> (coreA << 24) | 0xFFFDF2;
                };
                g.fill(x0 + c * 2, y0 + r * 2, x0 + c * 2 + 2, y0 + r * 2 + 2, col);
            }
        }
    }

    private static int darkenRgb(int argb, float factor) {
        int r = (int) (((argb >> 16) & 0xFF) * factor);
        int g = (int) (((argb >> 8) & 0xFF) * factor);
        int b = (int) ((argb & 0xFF) * factor);
        return (r << 16) | (g << 8) | b;
    }

    private static double wrapRad(double a) {
        while (a > Math.PI) a -= Math.PI * 2.0;
        while (a < -Math.PI) a += Math.PI * 2.0;
        return a;
    }
}
