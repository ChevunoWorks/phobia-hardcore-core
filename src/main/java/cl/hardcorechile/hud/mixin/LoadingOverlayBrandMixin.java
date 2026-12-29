package cl.hardcorechile.hud.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntSupplier;

/**
 * Replaces the harsh vanilla Mojang Red startup loading screen with Deep Obsidian (#080A10)
 * + subtle gilded crimson-gold Phobia Hardcore studio trim!
 */
@Mixin(LoadingOverlay.class)
public class LoadingOverlayBrandMixin {

    @Shadow @Final @Mutable private static int LOGO_BACKGROUND_COLOR;
    @Shadow @Final @Mutable private static int LOGO_BACKGROUND_COLOR_DARK;
    @Shadow @Final @Mutable private static IntSupplier BRAND_BACKGROUND;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void phobia$darkObsidianSplash(CallbackInfo ci) {
        LOGO_BACKGROUND_COLOR = 0xFF080A10;
        LOGO_BACKGROUND_COLOR_DARK = 0xFF080A10;
        BRAND_BACKGROUND = () -> 0xFF080A10;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void phobia$renderSplashTrim(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int sw = g.guiWidth();
        int sh = g.guiHeight();
        g.fill(0, 0, sw, 2, 0xFFD1343C);
        g.fill(0, sh - 2, sw, sh, 0xFFE3B353);
        Minecraft mc = Minecraft.getInstance();
        if (mc.font != null) {
            g.drawCenteredString(mc.font, "PHOBIA HARDCORE  •  CARGANDO...", sw / 2, sh - 18, 0xCCE3B353);
        }
    }
}
