package cl.hardcorechile.hud.mixin;

import guivnf.sanity_renewed.SanityProcessor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * V15: SanityProcessor.isValidInsaneTarget is only called by TargetInsanePlayerGoal and
 * HurtByInsanePlayerGoal (Rotting Stalker & Sneaking Terror). Allow them to engage normal
 * survival/adventure players even with the sanity drain mechanic disabled.
 */
@Mixin(value = SanityProcessor.class, remap = false)
public class SanityProcessorTargetMixin {

    @Inject(method = "isValidInsaneTarget", at = @At("HEAD"), cancellable = true)
    private static void hc$allowNormalPlayerTargets(LivingEntity target, float sanityThreshold, CallbackInfoReturnable<Boolean> cir) {
        if (target instanceof Player player) {
            cir.setReturnValue(player.isAlive() && !player.isCreative() && !player.isSpectator());
        } else {
            cir.setReturnValue(false);
        }
    }
}
