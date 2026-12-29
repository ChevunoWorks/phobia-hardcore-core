package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.DownedCrawlBridge;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Authentic Downed Crawling (Warzone / Apex style) while knocked out:
 * - 1-block-tall Pose.SWIMMING crawl hitbox & animation
 * - Smooth ~28% horizontal crawl speed with WASD
 * - Jumping & sprinting strictly blocked (zero exploit)
 * - Freezes cleanly while a teammate is actively reviving you so rescue never cancels
 * - V14.2: Cleanly clears forced pose and restores Pose.STANDING on true->false transition!
 */
@Mixin(Player.class)
public abstract class PlayerDownedCrawlMixin {
    private static final double CRAWL_SPEED_MULTIPLIER = 0.28;

    @Unique
    private boolean hc$wasKnockedOut = false;

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void hc$blockDownedJump(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (PlayerHardcoreRevivalManager.isKnockedOut(self)) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void hc$enforceDownedCrawlState(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        boolean knockedOut = PlayerHardcoreRevivalManager.isKnockedOut(self);
        if (knockedOut) {
            this.hc$wasKnockedOut = true;
            if (self.isSprinting()) {
                self.setSprinting(false);
            }
            if (self.getPose() != Pose.SWIMMING) {
                self.setPose(Pose.SWIMMING);
            }
            // Clamp stray excess horizontal velocity (e.g. knockback/ice) while being rescued
            if (DownedCrawlBridge.isBeingRescued(self)) {
                Vec3 dm = self.getDeltaMovement();
                self.setDeltaMovement(0.0, Math.min(0.0, dm.y), 0.0);
            }
        } else if (this.hc$wasKnockedOut) {
            this.hc$wasKnockedOut = false;
            try {
                if (Balm.getHooks() != null) {
                    Balm.getHooks().setForcedPose(self, null);
                }
            } catch (Throwable ignored) {}
            if (self.getPose() == Pose.SWIMMING || self.getPose() == Pose.FALL_FLYING) {
                self.setPose(Pose.STANDING);
                self.refreshDimensions();
            }
        }
    }

    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 hc$scaleDownedCrawlInput(Vec3 travelVector) {
        Player self = (Player) (Object) this;
        if (PlayerHardcoreRevivalManager.isKnockedOut(self)) {
            if (DownedCrawlBridge.isBeingRescued(self)) {
                return Vec3.ZERO;
            }
            return new Vec3(
                    travelVector.x * CRAWL_SPEED_MULTIPLIER,
                    travelVector.y,
                    travelVector.z * CRAWL_SPEED_MULTIPLIER
            );
        }
        return travelVector;
    }
}
