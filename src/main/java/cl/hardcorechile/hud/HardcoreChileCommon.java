package cl.hardcorechile.hud;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import dev.emi.trinkets.api.TrinketComponent;
import dev.emi.trinkets.api.TrinketInventory;
import dev.emi.trinkets.api.TrinketsApi;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.hardcorerevival.HardcoreRevivalManager;
import net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager;
import net.blay09.mods.hardcorerevival.network.HardcoreRevivalDataMessage;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Common (Server + Client) initializer for Hardcore Chile Core & HUD v3.4.0.
 * - Registers all 16 bespoke copyright-free orchestral & foley sound events
 * - Server-side Colossal Boss Victory broadcaster + 3D Golden Nova burst
 * - Server-side Safe Interdimensional Landing Guard (Weeping Angels protection)
 * - All-Creeper Stalker + 18-tick (0.90s) Fast Fuse (via Mixins)
 * - /hc_clear_trinkets and /rendirse (/giveup)
 */
public class HardcoreChileCommon implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("hardcorechilehud");
    public static final String MOD_ID = "hardcorechilehud";

    // Core death & revival sounds
    public static final SoundEvent SOUND_LIFE_LOST      = registerSound("life_lost");
    public static final SoundEvent SOUND_FINAL_DEATH    = registerSound("final_death");
    public static final SoundEvent SOUND_ANGEL_REVIVE   = registerSound("angel_revive");
    public static final SoundEvent SOUND_SPIDER_SKITTER = registerSound("spider_skitter");

    // V13 Bespoke Cinematic & Phobia Audio (100% custom .ogg, zero vanilla recycling!)
    public static final SoundEvent SOUND_DIM_NETHER     = registerSound("dim_nether");
    public static final SoundEvent SOUND_DIM_END        = registerSound("dim_end");
    public static final SoundEvent SOUND_DIM_AETHER     = registerSound("dim_aether");
    public static final SoundEvent SOUND_DIM_OTHERSIDE  = registerSound("dim_otherside");
    public static final SoundEvent SOUND_HORDE_HORN     = registerSound("horde_horn");
    public static final SoundEvent SOUND_BOSS_PRESENCE  = registerSound("boss_presence");
    public static final SoundEvent SOUND_BOSS_VICTORY   = registerSound("boss_victory");
    public static final SoundEvent SOUND_DAWN_CHIME     = registerSound("dawn_chime");
    public static final SoundEvent SOUND_EPISODE_INTRO  = registerSound("episode_intro");
    public static final SoundEvent SOUND_TOTEM_SAVE     = registerSound("totem_save");
    public static final SoundEvent SOUND_TREMOR_RUMBLE  = registerSound("tremor_rumble");
    public static final SoundEvent SOUND_CLIFF_WIND     = registerSound("cliff_wind");
    public static final SoundEvent SOUND_MENU_THEME     = registerSound("menu_theme");

    private static final String[] COLOSSAL_BOSS_KEYWORDS = {
            "leviathan", "kraken", "bake_kujira", "karkinos",
            "blackstone_golem", "the_eye", "void_shadow",
            "returning_knight", "chaos_monarch", "accursed_lord", "draugr_boss",
            "moonknight", "day_stalker", "night_prowler", "frost_giant",
            "lich", "gauntlet", "obsidilith", "void_blossom",
            "captain_cornelia", "maze_mother", "ender_dragon", "wither", "warden",
            "valkyrie_queen", "slider", "sun_spirit", "corrupted_champion"
    };

    private static SoundEvent registerSound(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MOD_ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    private static final class PendingRevivalSync {
        final UUID playerId;
        int ticksLeft;
        PendingRevivalSync(UUID playerId, int ticksLeft) {
            this.playerId = playerId;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final List<PendingRevivalSync> PENDING_SYNC = new ArrayList<>();
    private static boolean day1GraceAnnouncedEnd = false;
    private static int day1SuppressedCount = 0;
    private static int sanityMobTickCounter = 0;
    private static final ResourceLocation ID_ROTTING_STALKER =
            ResourceLocation.fromNamespaceAndPath("sanity_renewed", "rotting_stalker");
    private static final ResourceLocation ID_SNEAKING_TERROR =
            ResourceLocation.fromNamespaceAndPath("sanity_renewed", "sneaking_terror");

    private static boolean isDay1BlockedThreat(ResourceLocation eid) {
        String ns = eid.getNamespace();
        String path = eid.getPath().toLowerCase(Locale.ROOT);
        return switch (ns) {
            case "arachnomod", "spiderhunt", "gigeresque", "corner-entity",
                 "weeping_angels", "bosses_of_mass_destruction", "undeadnights" -> true;
            case "myths_of_the_sea" -> path.contains("leviathan") || path.contains("kraken")
                    || path.contains("bake_kujira") || path.contains("abaia");
            case "korkumodu" -> path.contains("doppelganger") || path.contains("totem_reaper");
            case "mutantmonsters" -> path.startsWith("mutant_");
            case "mobs_of_mythology" -> path.contains("basilisk") || path.contains("automaton");
            case "adventurez" -> path.contains("nightmare") || path.contains("necromancer")
                    || path.contains("blackstone_golem") || path.contains("summoner")
                    || path.contains("blaze_guardian") || path.contains("the_eye");
            case "aquamirae" -> path.contains("captain_cornelia") || path.contains("maze_mother") || path.contains("shipbreaker");
            case "graveyard" -> path.contains("lich") || path.contains("reaper") || path.contains("nightmare");
            case "soulsweapons" -> path.contains("returning_knight") || path.contains("chaos_monarch")
                    || path.contains("accursed_lord") || path.contains("draugr_boss")
                    || path.contains("moonknight") || path.contains("day_stalker") || path.contains("night_prowler");
            case "sanity_renewed" -> path.contains("rotting_stalker") || path.contains("sneaking_terror");
            case "animalgarden_bullshark" -> true;
            default -> false;
        };
    }

    @Override
    public void onInitialize() {
        CosmicHorrorCameraGuard.initCommon();
        ContinentalSpawnFinder.init();
        ServerTpGuard.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));

        // 1. Safe interdimensional arrival guard (Weeping Angels / Portals)
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            ensureSafeDimensionLanding(player, destination);
        });

        // 2. Colossal Boss Victory Broadcaster + 3D Golden Nova Burst for the whole team!
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            handleBossVictoryIfApplicable(entity, damageSource);
        });

        // 3. V14.2 Respawn Sync & Protection Guard:
        //    - Force-clears HardcoreRevival knockout state + forced SWIMMING pose on respawn
        //    - Broadcasts knockedOut=false to ALL clients (plus +15t and +40t retries) so NO teammate
        //      ever sees a respawned player stuck lying on the ground!
        //    - Re-applies spawn protection potion buffer cleanly AFTER respawn when hc_prot_wait is set
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (newPlayer == null) return;
            syncPlayerStanding(newPlayer, newPlayer.server);
            PENDING_SYNC.add(new PendingRevivalSync(newPlayer.getUUID(), 15));
            PENDING_SYNC.add(new PendingRevivalSync(newPlayer.getUUID(), 40));
            if (!alive && !newPlayer.isCreative() && !newPlayer.isSpectator()
                    && newPlayer.getTags().contains("hc_prot_wait")) {
                newPlayer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, false, true));
                newPlayer.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, false, false, true));
                newPlayer.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, false, false, true));
                newPlayer.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, true));
                newPlayer.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 0, false, false, true));
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Announce end of Day-1 Grace Shield once when transitioning past 24000 ticks
            try {
                ServerLevel ov = server.overworld();
                if (ov != null) {
                    long dt = ov.getDayTime();
                    if (dt < 24000L) {
                        day1GraceAnnouncedEnd = false;
                    } else if (!day1GraceAnnouncedEnd && server.getPlayerList().getPlayerCount() > 0 && dt < 24600L) {
                        day1GraceAnnouncedEnd = true;
                        server.getPlayerList().broadcastSystemMessage(
                                Component.literal("[DÍA 2] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                        .append(Component.literal("La tregua inicial terminó... las sombras despiertan.")
                                                .withStyle(ChatFormatting.RED)), false);
                    }
                }
            } catch (Throwable ignored) {}

            // V15: Rare balanced nocturnal/dark-cave spawner for Rotting Stalker & Sneaking Terror
            // (replaces Sanity: Renewed's insanity-based spawner now that sanity drain is disabled)
            sanityMobTickCounter++;
            if (sanityMobTickCounter >= 2400) {
                sanityMobTickCounter = 0;
                tickRareSanityMobs(server);
            }

            if (PENDING_SYNC.isEmpty()) return;
            Iterator<PendingRevivalSync> it = PENDING_SYNC.iterator();
            while (it.hasNext()) {
                PendingRevivalSync entry = it.next();
                entry.ticksLeft--;
                if (entry.ticksLeft <= 0) {
                    it.remove();
                    ServerPlayer sp = server.getPlayerList().getPlayer(entry.playerId);
                    if (sp != null && sp.isAlive() && !PlayerHardcoreRevivalManager.isKnockedOut(sp)) {
                        syncPlayerStanding(sp, server);
                    }
                }
            }
        });

        // 5. V14.3+ Day-1 Safe-Start Shield & V15 Sanity Mob Fair-Attribute Balancing:
        //    Silently discards natural-spawned bosses & extreme apex horror threats while dayTime < 24000
        //    (zero drops, zero lag, zero false bossbars). Named (nametag) mobs are never touched.
        //    Apex stalkers (arachnomod/spiderhunt/korkumodu/corner-entity) set PersistenceRequired internally,
        //    so they are blocked during Day 1 unless explicitly given a CustomName!
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (world == null || !(entity instanceof Mob mob)) return;
            ResourceLocation eid = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            if ("sanity_renewed".equals(eid.getNamespace())) {
                balanceSanityMobAttributes(mob, eid);
            }
            if (world.getDayTime() >= 24000L) return;
            String dimPath = world.dimension().location().getPath();
            if (!dimPath.equals("overworld") && !dimPath.startsWith("overworld_")) return;
            if (mob.hasCustomName()) return;
            String ns = eid.getNamespace();
            boolean forceDay1Block = ns.equals("arachnomod") || ns.equals("spiderhunt")
                    || ns.equals("korkumodu") || ns.equals("corner-entity") || ns.equals("undeadnights");
            if (!forceDay1Block && mob.isPersistenceRequired()) return;
            if (isDay1BlockedThreat(eid)) {
                mob.discard();
                day1SuppressedCount++;
                if (day1SuppressedCount <= 10 || day1SuppressedCount % 100 == 0) {
                    LOGGER.info("[DAY1_SHIELD] Suppressed early threat {} (total={})", eid, day1SuppressedCount);
                }
            }
        });

        // 4. V14.2 Bulletproof Tracking Sync: whenever ANY non-knocked-out player enters another player's
        //    tracking range (e.g. returning from spawn 500 blocks away!), send knockedOut=false immediately!
        EntityTrackingEvents.START_TRACKING.register((trackedEntity, viewer) -> {
            if (trackedEntity instanceof ServerPlayer target && !PlayerHardcoreRevivalManager.isKnockedOut(target)) {
                try {
                    Balm.getNetworking().sendTo(viewer,
                            new HardcoreRevivalDataMessage(target.getId(), false, 0, false));
                } catch (Throwable t) {
                    LOGGER.debug("Start-tracking revival clear skipped: {}", t.getMessage());
                }
            }
        });

        LOGGER.info("Phobia Hardcore Core v4.3.0 initialized (Hardcore TP Guard + 5x Isolated Cosmic GeoSign + Continental Spawn Finder + 17 Custom Audios)");
    }

    private static void balanceSanityMobAttributes(Mob mob, ResourceLocation eid) {
        try {
            boolean isTerror = ID_SNEAKING_TERROR.equals(eid);
            boolean isStalker = ID_ROTTING_STALKER.equals(eid);
            if (!isTerror && !isStalker) return;

            AttributeInstance follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null && follow.getBaseValue() > 32.0) {
                follow.setBaseValue(30.0);
            }
            AttributeInstance dmg = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (dmg != null && dmg.getBaseValue() > (isTerror ? 7.0 : 6.0)) {
                dmg.setBaseValue(isTerror ? 6.5 : 5.5);
            }
            AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
            double targetHp = isTerror ? 24.0 : 20.0;
            if (hp != null && hp.getBaseValue() < targetHp) {
                hp.setBaseValue(targetHp);
                if (mob.getHealth() < targetHp) mob.setHealth((float) targetHp);
            }
            AttributeInstance spd = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if (spd != null && isStalker && spd.getBaseValue() > 0.35) {
                spd.setBaseValue(0.33);
            }
            AttributeInstance kb = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (kb != null && isTerror && kb.getBaseValue() > 0.5) {
                kb.setBaseValue(0.45);
            }
        } catch (Throwable ignored) {}
    }

    private static void tickRareSanityMobs(MinecraftServer server) {
        try {
            ServerLevel ov = server.overworld();
            if (ov == null || ov.getDayTime() < 24000L) return;

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!player.isAlive() || player.isCreative() || player.isSpectator()) continue;
                ServerLevel level = player.serverLevel();
                String dimPath = level.dimension().location().getPath();
                if (!dimPath.equals("overworld") && !dimPath.startsWith("overworld_")) continue;

                // Hard density cap: skip if ANY sanity_renewed mob is already within 64 blocks!
                AABB area = player.getBoundingBox().inflate(64.0);
                List<Entity> nearby = level.getEntities(player, area, e -> {
                    ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
                    return "sanity_renewed".equals(id.getNamespace());
                });
                if (!nearby.isEmpty()) continue;

                // 30% chance every 2 min -> ~1 rare encounter every 6-8 min in dark caves/night
                RandomSource rand = level.getRandom();
                if (rand.nextFloat() >= 0.30f) continue;

                long tod = level.getDayTime() % 24000L;
                boolean isNight = tod >= 13200L && tod <= 22800L;
                BlockPos pPos = player.blockPosition();

                BlockPos chosen = null;
                for (int attempt = 0; attempt < 14; attempt++) {
                    double angle = rand.nextDouble() * Math.PI * 2.0;
                    double dist = 22.0 + rand.nextDouble() * 14.0;
                    int x = pPos.getX() + (int) Math.round(Math.cos(angle) * dist);
                    int z = pPos.getZ() + (int) Math.round(Math.sin(angle) * dist);
                    int yBase = pPos.getY() + rand.nextInt(15) - 7;
                    for (int dy = 0; dy <= 4; dy++) {
                        BlockPos cand = new BlockPos(x, yBase + dy, z);
                        if (cand.getY() <= level.getMinBuildHeight() + 2 || cand.getY() >= level.getMaxBuildHeight() - 3) continue;
                        if (!level.isLoaded(cand)) continue;
                        if (!level.getBlockState(cand.below()).isFaceSturdy(level, cand.below(), Direction.UP)) continue;
                        if (!level.getBlockState(cand).isAir() || !level.getBlockState(cand.above()).isAir()) continue;
                        if (!level.getFluidState(cand).isEmpty()) continue;
                        int blockLight = level.getBrightness(LightLayer.BLOCK, cand);
                        int skyLight = level.getBrightness(LightLayer.SKY, cand);
                        if (blockLight <= 3 && (skyLight <= 3 || isNight)) {
                            chosen = cand;
                            break;
                        }
                    }
                    if (chosen != null) break;
                }
                if (chosen == null) continue;

                ResourceLocation pickId = rand.nextFloat() < 0.55f ? ID_ROTTING_STALKER : ID_SNEAKING_TERROR;
                Optional<EntityType<?>> typeOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(pickId);
                if (typeOpt.isEmpty()) continue;

                Entity created = typeOpt.get().create(level);
                if (!(created instanceof Mob mob)) continue;
                mob.moveTo(chosen.getX() + 0.5, chosen.getY(), chosen.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
                balanceSanityMobAttributes(mob, pickId);
                if (level.addFreshEntity(mob)) {
                    LOGGER.info("[SANITY_MOBS] Spawned {} near {} at ({}, {}, {})",
                            pickId, player.getScoreboardName(), chosen.getX(), chosen.getY(), chosen.getZ());
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("Rare sanity mob tick skipped: {}", t.getMessage());
        }
    }

    private static void syncPlayerStanding(ServerPlayer player, MinecraftServer server) {
        try {
            HardcoreRevivalManager.reset(player);
        } catch (Throwable ignored) {}
        try {
            if (Balm.getHooks() != null) {
                Balm.getHooks().setForcedPose(player, null);
            }
        } catch (Throwable ignored) {}
        if (player.getPose() == Pose.SWIMMING || player.getPose() == Pose.FALL_FLYING) {
            player.setPose(Pose.STANDING);
            player.refreshDimensions();
        }
        try {
            Balm.getNetworking().sendToAll(server,
                    new HardcoreRevivalDataMessage(player.getId(), false, 0, false));
        } catch (Throwable t) {
            LOGGER.debug("Broadcast revival clear skipped: {}", t.getMessage());
        }
    }

    private static void handleBossVictoryIfApplicable(LivingEntity entity, DamageSource src) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        ResourceLocation eid = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String path = eid.getPath().toLowerCase(Locale.ROOT);
        // Avoid triggering on tiny projectiles/wither skeletons/skulls
        if (path.contains("skull") || path.contains("skeleton") || path.contains("projectile") || path.contains("minion") || path.contains("cat") || path.contains("witch")) {
            return;
        }
        boolean isBoss = false;
        for (String kw : COLOSSAL_BOSS_KEYWORDS) {
            if (path.contains(kw)) {
                isBoss = true;
                break;
            }
        }
        if (!isBoss) return;

        // 3D Golden Nova + Ascending Light Pillar at boss death location!
        double x = entity.getX(), y = entity.getY() + 1.0, z = entity.getZ();
        level.sendParticles(ParticleTypes.FLASH, x, y + 0.5, z, 2, 0.2, 0.2, 0.2, 0.0);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y, z, 110, 1.4, 1.4, 1.4, 0.45);
        for (int h = 0; h <= 22; h += 2) {
            level.sendParticles(ParticleTypes.END_ROD, x, y + h, z, 6, 0.35, 0.5, 0.35, 0.03);
        }

        // Broadcast tagged Boss Victory event to ALL online players so everyone gets the Dark-Souls cinematic!
        MinecraftServer server = level.getServer();
        String bossName = entity.getDisplayName().getString();
        String slayer = (src != null && src.getEntity() instanceof ServerPlayer sp) ? sp.getScoreboardName() : "";
        Component msg = slayer.isEmpty()
                ? Component.literal("[JEFE CAÍDO] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal(bossName).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                    .append(Component.literal(" ha sido derrotado!").withStyle(ChatFormatting.WHITE))
                : Component.literal("[JEFE CAÍDO] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal(bossName).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                    .append(Component.literal(" fue derrotado por ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(slayer).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                    .append(Component.literal("!").withStyle(ChatFormatting.WHITE));
        server.getPlayerList().broadcastSystemMessage(msg, false);
    }

    private static void ensureSafeDimensionLanding(ServerPlayer player, ServerLevel dest) {
        if (player.isCreative() || player.isSpectator()) return;
        String dimId = dest.dimension().location().toString();
        if (dimId.contains("lobby")) return;
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 2, false, false, true));

        BlockPos feet = player.blockPosition();
        boolean hasGroundBelow = false;
        int minCheck = Math.max(dest.getMinBuildHeight(), feet.getY() - 18);
        for (int y = feet.getY() - 1; y >= minCheck; y--) {
            if (!dest.getBlockState(new BlockPos(feet.getX(), y, feet.getZ())).isAir()) {
                hasGroundBelow = true;
                break;
            }
        }
        if (!hasGroundBelow) {
            BlockPos base = feet.below();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = base.offset(dx, 0, dz);
                    if (dest.getBlockState(p).isAir()) {
                        dest.setBlockAndUpdate(p, Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
            dest.setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
            dest.setBlockAndUpdate(feet.above(), Blocks.AIR.defaultBlockState());
        }
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hc_clear_trinkets")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(ctx -> {
                            Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
                            int totalCleared = 0;
                            for (ServerPlayer player : targets) {
                                totalCleared += clearAllTrinketsAndBackpack(player);
                            }
                            final int cleared = totalCleared;
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "[HC] Limpiados " + cleared + " accesorios/mochilas de Trinkets en " + targets.size() + " jugador(es)."), false);
                            return cleared;
                        })));

        dispatcher.register(Commands.literal("hc_test_geosign")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    boolean sent = CosmicHorrorCameraGuard.requestClientGeoSign(sp);
                    if (!sent) {
                        ctx.getSource().sendFailure(Component.literal("[COSMIC_GUARD] Cliente no soporta PhobiaGeoSignRequestPayload."));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal("[COSMIC_GUARD] Solicitud de cartel regional enviada al cliente de " + sp.getScoreboardName() + "."), false);
                    return 1;
                }));

        dispatcher.register(Commands.literal("hc_relocate_continent")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> runRelocateContinent(ctx.getSource(), true))
                .then(Commands.argument("movePlayers", BoolArgumentType.bool())
                        .executes(ctx -> runRelocateContinent(ctx.getSource(), BoolArgumentType.getBool(ctx, "movePlayers")))));

        dispatcher.register(Commands.literal("hc_advance_dawn")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    ServerLevel ov = server.overworld();
                    ServerLevel srcLevel = ctx.getSource().getLevel();
                    long cur = Math.max(ov != null ? ov.getDayTime() : 0L, srcLevel != null ? srcLevel.getDayTime() : 0L);
                    long nextDawn = ((cur / 24000L) + 1L) * 24000L;
                    if (ov != null) ov.setDayTime(nextDawn);
                    if (srcLevel != null && srcLevel != ov) srcLevel.setDayTime(nextDawn);
                    long dayNum = (nextDawn / 24000L) + 1L;
                    LOGGER.info("[HC_SLEEP] Advanced dawn {} -> {} (Day {})", cur, nextDawn, dayNum);
                    return (int) dayNum;
                }));

        for (String alias : new String[]{"rendirse", "giveup"}) {
            dispatcher.register(Commands.literal(alias)
                    .executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        if (!PlayerHardcoreRevivalManager.isKnockedOut(player)) {
                            ctx.getSource().sendFailure(Component.literal("Solo puedes usar /" + alias + " cuando estás derribado."));
                            return 0;
                        }
                        player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                        HardcoreRevivalManager.notRescuedInTime(player);
                        return 1;
                    }));
        }
    }

    private static int runRelocateContinent(CommandSourceStack src, boolean movePlayers) {
        ServerLevel level = src.getLevel();
        BlockPos found = ContinentalSpawnFinder.relocateWorldToContinent(level, movePlayers);
        if (found == null) {
            src.sendFailure(Component.literal("[CONTINENT_SPAWN] No se encontró continente seguro en 6400 bloques."));
            return 0;
        }
        String biomeId = level.getBiome(found).unwrapKey().map(k -> k.location().toString()).orElse("unknown");
        src.sendSuccess(() -> Component.literal("[CONTINENT_SPAWN] ")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Continente grande verificado en (" + found.getX() + ", " + found.getY() + ", " + found.getZ() + ") [" + biomeId + "]!")
                        .withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    public static int clearAllTrinketsAndBackpack(ServerPlayer player) {
        int cleared = 0;
        try {
            Optional<TrinketComponent> opt = TrinketsApi.getTrinketComponent(player);
            if (opt.isPresent()) {
                TrinketComponent comp = opt.get();
                for (Map<String, TrinketInventory> group : comp.getInventory().values()) {
                    for (TrinketInventory inv : group.values()) {
                        Container container = (Container) inv;
                        for (int i = 0; i < container.getContainerSize(); i++) {
                            if (!container.getItem(i).isEmpty()) {
                                container.setItem(i, ItemStack.EMPTY);
                                cleared++;
                            }
                        }
                        inv.markUpdate();
                    }
                }
                comp.update();
            }
        } catch (Throwable t) {
            LOGGER.warn("Error clearing Trinkets for {}: {}", player.getScoreboardName(), t.getMessage());
        }

        try {
            Class<?> cu = Class.forName("com.tiviacz.travelersbackpack.component.ComponentUtils");
            Method isWearing = cu.getMethod("isWearingBackpack", net.minecraft.world.entity.player.Player.class);
            if (Boolean.TRUE.equals(isWearing.invoke(null, player))) {
                Method getComp = cu.getMethod("getComponent", net.minecraft.world.entity.player.Player.class);
                Object tbComp = getComp.invoke(null, player);
                if (tbComp != null) {
                    Method remove = tbComp.getClass().getMethod("remove");
                    remove.invoke(tbComp);
                    cleared++;
                }
            }
        } catch (ClassNotFoundException ignored) {
        } catch (Throwable t) {
            LOGGER.debug("Optional standalone Traveler's Backpack clear skipped for {}: {}", player.getScoreboardName(), t.getMessage());
        }

        return cleared;
    }
}
