package cl.hardcorechile.hud.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Universal Stalker Creeper AI for ALL creepers (vanilla Creeper, all 15 Creeper Overhaul
 * variants via CreeperSwellGoal extends SwellGoal, and EnderZoology Concussion Creeper).
 *
 * Behavior:
 * - While behind the player's back, the creeper stalks silently without hissing or exploding.
 * - The instant the player turns around and makes eye contact (or hits it), it immediately
 *   triggers its rapid 18-tick (0.90s) hiss & explosion — giving a tense split-second
 *   reaction window to raise a shield or dive away!
 */
@Mixin(SwellGoal.class)
public abstract class SwellGoalStalkerMixin {
    @Shadow @Final
    private Creeper creeper;

    @Shadow @Nullable
    private LivingEntity target;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void hc$stalkerCanUse(CallbackInfoReturnable<Boolean> cir) {
        if (this.creeper.isIgnited() || this.creeper.getSwellDir() > 0) {
            return; // Already lit by flint & steel or already triggered by eye contact!
        }
        LivingEntity tgt = this.creeper.getTarget();
        if (tgt instanceof Player player) {
            double distSq = this.creeper.distanceToSqr(player);
            if (distSq > 12.25) { // > 3.5 blocks: keep stalking closer
                cir.setReturnValue(false);
                return;
            }
            // Only begin swelling if player looks at the creeper OR just hit it in combat!
            if (this.creeper.hurtTime > 0 || hc$isPlayerLookingAt(player, this.creeper)) {
                cir.setReturnValue(true);
            } else {
                // Player has their back turned -> stay silent and stalk behind them!
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hc$stalkerTickGuard(CallbackInfo ci) {
        if (this.creeper.isIgnited() || this.creeper.getSwellDir() > 0) {
            return; // Once eye contact triggered the hiss, let vanilla 7-block distance check finish!
        }
        if (this.target instanceof Player player) {
            if (this.creeper.hurtTime <= 0 && !hc$isPlayerLookingAt(player, this.creeper)) {
                this.creeper.setSwellDir(-1);
                ci.cancel();
            }
        }
    }

    @Unique
    private static boolean hc$isPlayerLookingAt(Player player, Creeper creeper) {
        Vec3 look = player.getViewVector(1.0F).normalize();
        Vec3 toCreeper = creeper.getEyePosition().subtract(player.getEyePosition());
        double len = toCreeper.length();
        if (len < 0.001) return true;
        double dot = look.dot(toCreeper.scale(1.0 / len));
        // dot > 0.34 corresponds to ~70° half-cone (clearly inside player's field of view)
        return dot > 0.34 && player.hasLineOfSight(creeper);
    }
}
