package cl.hardcorechile.hud;

import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

/**
 * Side-safe bridge between common mixins and client-only HardcoreRevivalClient state.
 */
public final class DownedCrawlBridge {
    private static Predicate<Player> clientRescuedCheck = p -> false;

    private DownedCrawlBridge() {}

    public static void setClientRescuedCheck(Predicate<Player> check) {
        clientRescuedCheck = check != null ? check : (p -> false);
    }

    public static boolean isBeingRescued(Player player) {
        if (player == null) return false;
        if (player.level().isClientSide()) {
            return clientRescuedCheck.test(player);
        }
        // Server-side check: see if any other online player is actively rescuing this player
        if (player.getServer() != null) {
            for (Player other : player.getServer().getPlayerList().getPlayers()) {
                if (other != player
                        && net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager.getRescueTarget(other) == player) {
                    return true;
                }
            }
        }
        return false;
    }
}
