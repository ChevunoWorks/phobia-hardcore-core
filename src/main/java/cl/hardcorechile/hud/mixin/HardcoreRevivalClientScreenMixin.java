package cl.hardcorechile.hud.mixin;

import net.blay09.mods.balm.api.event.client.GuiDrawEvent;
import net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager;
import net.blay09.mods.hardcorerevival.client.HardcoreRevivalClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1) Disables Hardcore Revival's modal KnockoutScreen so WASD & mouse stay unlocked for crawling.
 * 2) Suppresses the knocked-out branch of HardcoreRevivalClient.onGuiDrawPost so ONLY our unified
 *    renderDownedCrawlHud bar ("Mantén [ESPACIO] 3s") is shown — eliminating the conflicting
 *    vanilla "Presiona E para morir" overlay while keeping teammate rescue progress bar 100% intact!
 */
@Mixin(value = HardcoreRevivalClient.class, remap = false)
public class HardcoreRevivalClientScreenMixin {

    @Inject(method = "shouldUseKnockoutScreen", at = @At("HEAD"), cancellable = true)
    private static void hc$disableModalKnockoutScreen(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Inject(method = "onGuiDrawPost", at = @At("HEAD"), cancellable = true)
    private static void hc$suppressConflictingKnockoutOverlay(GuiDrawEvent.Post event, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && PlayerHardcoreRevivalManager.isKnockedOut(mc.player)) {
            ci.cancel();
        }
    }
}
