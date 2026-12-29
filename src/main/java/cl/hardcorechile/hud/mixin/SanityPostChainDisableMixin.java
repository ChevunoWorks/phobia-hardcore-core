package cl.hardcorechile.hud.mixin;

import guivnf.sanity_renewed.client.SanityPostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * V15: Completely disables Sanity: Renewed's post-processing shader overlay.
 */
@Mixin(value = SanityPostChain.class, remap = false)
public class SanityPostChainDisableMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void hc$disableSanityShader(float partialTick, CallbackInfo ci) {
        ci.cancel();
    }
}
