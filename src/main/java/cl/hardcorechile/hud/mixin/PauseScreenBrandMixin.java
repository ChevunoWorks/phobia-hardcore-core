package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.ArachnophobiaOverlay;
import cl.hardcorechile.hud.CinematicAnimationsOverlay;
import cl.hardcorechile.hud.PhobiaAtmosphereController;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a sleek Phobia Hardcore studio header + 3 one-click live effect toggles
 * (Animaciones / Fobias / Aracnofobia) right inside the ESC Pause Menu!
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenBrandMixin extends Screen {

    @Unique private Button btnAnim;
    @Unique private Button btnFobias;
    @Unique private Button btnSpider;

    protected PauseScreenBrandMixin(Component title) {
        super(title);
    }

    @Inject(method = "createPauseMenu", at = @At("TAIL"))
    private void phobia$addQuickToggles(CallbackInfo ci) {
        int bw = 112;
        int gap = 6;
        int totalW = bw * 3 + gap * 2;
        int x0 = (this.width - totalW) / 2;
        int y = this.height - 30;

        this.btnAnim = Button.builder(phobia$label("Animaciones", CinematicAnimationsOverlay.isEnabled()), b -> {
            CinematicAnimationsOverlay.toggle();
            b.setMessage(phobia$label("Animaciones", CinematicAnimationsOverlay.isEnabled()));
        }).bounds(x0, y, bw, 20).build();

        this.btnFobias = Button.builder(phobia$label("Fobias", PhobiaAtmosphereController.isEnabled()), b -> {
            PhobiaAtmosphereController.toggle();
            b.setMessage(phobia$label("Fobias", PhobiaAtmosphereController.isEnabled()));
        }).bounds(x0 + bw + gap, y, bw, 20).build();

        this.btnSpider = Button.builder(phobia$label("Aracnofobia", ArachnophobiaOverlay.isEnabled()), b -> {
            ArachnophobiaOverlay.toggle();
            b.setMessage(phobia$label("Aracnofobia", ArachnophobiaOverlay.isEnabled()));
        }).bounds(x0 + (bw + gap) * 2, y, bw, 20).build();

        this.addRenderableWidget(this.btnAnim);
        this.addRenderableWidget(this.btnFobias);
        this.addRenderableWidget(this.btnSpider);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void phobia$renderPauseHeader(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int cx = this.width / 2;
        int w = 188;
        int x = cx - w / 2;
        int y = 10;
        g.fill(x, y, x + w, y + 18, 0xCC0A0C12);
        g.fill(x, y, x + w, y + 1, 0xFFE3B353);
        g.fill(x, y + 17, x + w, y + 18, 0xFFD1343C);
        g.fill(x, y, x + 1, y + 18, 0xFF2B3245);
        g.fill(x + w - 1, y, x + w, y + 18, 0xFF2B3245);
        g.drawCenteredString(this.font, "PHOBIA HARDCORE  •  PAUSA", cx, y + 5, 0xFFFFE599);
    }

    @Unique
    private static Component phobia$label(String name, boolean on) {
        return Component.literal(name + ": " + (on ? "§aON" : "§cOFF"));
    }
}
