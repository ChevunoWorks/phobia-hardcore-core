package cl.hardcorechile.hud.mixin;

import net.blay09.mods.hardcorerevival.MixinHooks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Unlocks movement packets and client WASD input for knocked-out players
 * so PlayerDownedCrawlMixin can apply authentic slow prone crawling (28% speed, no jump, no sprint).
 */
@Mixin(value = MixinHooks.class, remap = false)
public class HardcoreRevivalMixinHooksMixin {

    @Inject(method = "shouldCancelMovement", at = @At("HEAD"), cancellable = true)
    private static void hc$allowCrawlServerMovement(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Inject(method = "shouldCancelClientMovement", at = @At("HEAD"), cancellable = true)
    private static void hc$allowCrawlClientMovement(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
