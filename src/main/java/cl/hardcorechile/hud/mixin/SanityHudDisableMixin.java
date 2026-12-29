package cl.hardcorechile.hud.mixin;

import guivnf.sanity_renewed.client.SanityHud;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * V15: Completely hides the Sanity: Renewed HUD (brain indicator, arrows, monologue hints, blood tendrils)
 * while keeping Rotting Stalker and Sneaking Terror in the pack as standalone rare dark-cave mobs.
 */
@Mixin(value = SanityHud.class, remap = false)
public class SanityHudDisableMixin {
    @Inject(method = "renderAll", at = @At("HEAD"), cancellable = true)
    private static void hc$hideSanityBrainHud(GuiGraphics guiGraphics, float partialTick, CallbackInfo ci) {
        ci.cancel();
    }
}
