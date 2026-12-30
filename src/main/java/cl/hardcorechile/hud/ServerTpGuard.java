package cl.hardcorechile.hud;

import net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * V15.2 Anti-Cheat Hardcore TP Guard:
 * 1) Blocks /tpa, /tpaccept, /tpahere, /tpaall, /tpask, /back (and non-OP /tp) whenever the sender is:
 *    - Knocked out (Hardcore Revival downed state)
 *    - Dead or in Spectator mode
 *    - Within the 4-minute Post-Death Cooldown (prevents free instant TP back to your grave/loot!)
 * 2) Also blocks other teammates from pulling or TPA-ing to a knocked-out, dead, spectator, or
 *    recently-dead (post-death cooldown) player!
 */
public final class ServerTpGuard {

    private static final long POST_DEATH_COOLDOWN_MS = 4L * 60L * 1000L; // 4 minutes after losing a life
    private static final Map<UUID, Long> LAST_DEATH_MS = new ConcurrentHashMap<>();

    private static final Set<String> TPA_COMMANDS = Set.of(
            "tpa", "tpaccept", "tpahere", "tpaall", "tpask", "tpacancel", "back"
    );
    private static final Set<String> VANILLA_TP_COMMANDS = Set.of("tp", "teleport");

    private ServerTpGuard() {}

    public static void init() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()) {
                LAST_DEATH_MS.put(sp.getUUID(), System.currentTimeMillis());
                HardcoreChileCommon.LOGGER.info(
                        "[TP_GUARD] Started 4m post-death /tpa cooldown for {}.", sp.getScoreboardName());
            }
        });
    }

    /** Clears cooldowns cleanly if a fresh attempt/day-0 reset happens. */
    public static void clearCooldown(UUID uuid) {
        LAST_DEATH_MS.remove(uuid);
    }

    /**
     * Returns true if the command MUST be cancelled.
     */
    public static boolean shouldBlockCommand(CommandSourceStack source, String rawCommand) {
        if (source == null || rawCommand == null) return false;
        if (!(source.getEntity() instanceof ServerPlayer sender)) return false;

        String trimmed = rawCommand.trim();
        if (trimmed.startsWith("/")) trimmed = trimmed.substring(1).trim();
        if (trimmed.isEmpty()) return false;

        String[] parts = trimmed.split("\\s+");
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        int colon = cmd.indexOf(':');
        if (colon >= 0) cmd = cmd.substring(colon + 1);

        boolean isTpa = TPA_COMMANDS.contains(cmd);
        boolean isVanillaTp = VANILLA_TP_COMMANDS.contains(cmd);
        if (!isTpa && !isVanillaTp) return false;

        // Allow /tpacancel cleanly so players can cancel requests
        if ("tpacancel".equals(cmd)) return false;

        // Creative OP admins running vanilla /tp for debugging remain unaffected,
        // while ALL survival/spectator/downed players are strictly guarded on /tpa & non-OP /tp!
        if (isVanillaTp && sender.hasPermissions(2) && sender.isCreative()) {
            return false;
        }

        // 1. Check sender downed (Hardcore Revival)
        if (isPlayerKnockedOut(sender)) {
            deny(sender, "No puedes usar teletransporte estando derribado. Espera a que te revivan.");
            return true;
        }

        // 2. Check sender dead or spectator
        if (!sender.isAlive() || sender.isSpectator()) {
            deny(sender, "No puedes usar teletransporte estando muerto o en modo espectador.");
            return true;
        }

        // 3. Check sender post-death 4-minute cooldown (skip if brand-new Day 1 reset < 1 min)
        long remMs = remainingPostDeathMs(sender);
        if (remMs > 0 && isTpa) {
            deny(sender, "Bloqueo post-muerte activo: espera " + formatDuration(remMs) + " para volver a usar /" + cmd + ".");
            return true;
        }

        // 4. Check target player argument (e.g. /tpa <target> or /tpahere <target>)
        if (parts.length >= 2 && sender.getServer() != null) {
            MinecraftServer srv = sender.getServer();
            ServerPlayer target = srv.getPlayerList().getPlayerByName(parts[1]);
            if (target != null && target != sender) {
                if (isPlayerKnockedOut(target) || !target.isAlive() || target.isSpectator()) {
                    deny(sender, "No puedes usar /" + cmd + " con " + target.getScoreboardName() + " porque está derribado o muerto.");
                    return true;
                }
                if ("tpahere".equals(cmd)) {
                    long targetRem = remainingPostDeathMs(target);
                    if (targetRem > 0) {
                        deny(sender, target.getScoreboardName() + " tiene bloqueo post-muerte activo (faltan " + formatDuration(targetRem) + ").");
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static long remainingPostDeathMs(ServerPlayer player) {
        Long last = LAST_DEATH_MS.get(player.getUUID());
        if (last == null) return 0L;
        long elapsed = System.currentTimeMillis() - last;
        if (elapsed >= POST_DEATH_COOLDOWN_MS) {
            LAST_DEATH_MS.remove(player.getUUID());
            return 0L;
        }
        return POST_DEATH_COOLDOWN_MS - elapsed;
    }

    private static boolean isPlayerKnockedOut(ServerPlayer player) {
        try {
            return PlayerHardcoreRevivalManager.isKnockedOut(player);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void deny(ServerPlayer player, String msg) {
        player.sendSystemMessage(
                Component.literal("[HARDCORE] ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                        .append(Component.literal(msg).withStyle(ChatFormatting.RED)));
    }

    private static String formatDuration(long ms) {
        long totalSec = Math.max(1L, (ms + 999L) / 1000L);
        long m = totalSec / 60L;
        long s = totalSec % 60L;
        return m > 0 ? (m + "m " + s + "s") : (s + "s");
    }
}
