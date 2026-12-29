package cl.hardcorechile.hud.mixin;

import guivnf.sanity_renewed.entity.goal.TargetInsanePlayerGoal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * V15: Redirects TargetInsanePlayerGoal (used exclusively by Rotting Stalker & Sneaking Terror)
 * to acquire the nearest alive survival/adventure player within 30 blocks instead of requiring
 * low sanity — letting both horror mobs hunt normally while the sanity mechanic stays off.
 */
@Mixin(TargetInsanePlayerGoal.class)
public abstract class SanityTargetGoalMixin extends TargetGoal {

    protected SanityTargetGoalMixin(Mob mob, boolean mustSee) {
        super(mob, mustSee);
    }

    @Inject(method = "getMostInsanePlayer", at = @At("HEAD"), cancellable = true, remap = false)
    private void hc$targetNearestSurvivalPlayer(CallbackInfoReturnable<Player> cir) {
        if (this.mob == null || this.mob.level() == null) {
            cir.setReturnValue(null);
            return;
        }
        Player nearest = this.mob.level().getNearestPlayer(
                this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                30.0,
                e -> e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator());
        cir.setReturnValue(nearest);
    }
}
