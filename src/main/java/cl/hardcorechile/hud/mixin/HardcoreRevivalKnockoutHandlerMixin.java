package cl.hardcorechile.hud.mixin;

import net.blay09.mods.hardcorerevival.handler.KnockoutHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Upgrades Hardcore Revival's server knockout tick:
 * 1) Skips zeroing player travel() so slow crawl packets flow smoothly without rubberbanding.
 * 2) Uses Pose.SWIMMING (1-block-tall animated crawl pose) instead of stiff FALL_FLYING.
 */
@Mixin(value = KnockoutHandler.class, remap = false)
public class HardcoreRevivalKnockoutHandlerMixin {

    @Redirect(
            method = "onPlayerTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;travel(Lnet/minecraft/world/phys/Vec3;)V", remap = true),
            remap = false
    )
    private static void hc$skipZeroTravel(ServerPlayer player, Vec3 zero) {
        // Intentional no-op: PlayerDownedCrawlMixin handles slow prone crawling smoothly.
    }

    @ModifyArg(
            method = "onPlayerTick",
            at = @At(value = "INVOKE", target = "Lnet/blay09/mods/balm/api/BalmHooks;setForcedPose(Lnet/minecraft/class_1657;Lnet/minecraft/class_4050;)V", remap = false),
            index = 1,
            remap = false
    )
    private static Pose hc$useCrawlPose(Pose originalPose) {
        return originalPose == Pose.FALL_FLYING ? Pose.SWIMMING : originalPose;
    }
}
