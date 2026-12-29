package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.PhobiaTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Unifies EVERY Minecraft sub-screen (Singleplayer, Multiplayer, Options, Language, Packs, Mods, etc.)
 * under the Phobia Hardcore dark Blood-Moon 360° panorama & deep obsidian veil — completely overriding
 * both Aquamirae's icy MixinScreen and Whimscape's blue stone/panorama textures!
 */
@Mixin(value = Screen.class, priority = 2000)
public abstract class ScreenPanoramaBrandMixin {

    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void phobia$globalPanorama(GuiGraphics g, float partialTick, CallbackInfo ci) {
        PhobiaTitleScreen.renderGlobalPanorama(g, this.width, this.height, partialTick);
        ci.cancel();
    }

    @Inject(method = "renderMenuBackgroundTexture", at = @At("HEAD"), cancellable = true)
    private static void phobia$obsidianMenuBackground(GuiGraphics g, ResourceLocation tex, int x, int y,
                                                      float u, float v, int w, int h, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        boolean inWorld = mc != null && mc.level != null;
        // Sleek translucent obsidian tint letting the dark Blood-Moon panorama shine cleanly behind every screen!
        int top = inWorld ? 0xB807090F : 0x7A07090F;
        int bot = inWorld ? 0xC60B0D16 : 0x920B0D16;
        g.fillGradient(x, y, x + w, y + h, top, bot);
        ci.cancel();
    }
}
