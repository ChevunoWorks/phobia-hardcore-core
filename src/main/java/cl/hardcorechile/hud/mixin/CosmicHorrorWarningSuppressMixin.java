package cl.hardcorechile.hud.mixin;

import com.adalances.cosmichorror.client.WarningScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * V15.1: Suppresses Cosmic Horror's obsolete red "this mod reads your IP" modal popup,
 * since CosmicHorrorHauntingMixin already blocks triggerIpSign() / ip-api completely.
 */
@Mixin(value = WarningScreen.class, remap = false)
public class CosmicHorrorWarningSuppressMixin {
    @Inject(method = "registerClientTick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void hc$suppressObsoleteIpWarning(CallbackInfo ci) {
        ci.cancel();
    }
}
