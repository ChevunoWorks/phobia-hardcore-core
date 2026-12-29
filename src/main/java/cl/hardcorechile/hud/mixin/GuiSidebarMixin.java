package cl.hardcorechile.hud.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses the vanilla scoreboard sidebar exclusively when the server's
 * Hardcore Chile ("hc_panel") objective is displayed, allowing our bespoke
 * obsidian-and-ember portrait leaderboard to replace it cleanly.
 */
@Mixin(Gui.class)
public class GuiSidebarMixin {
    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void hc$suppressVanillaHardcoreSidebar(GuiGraphics guiGraphics, Objective objective, CallbackInfo ci) {
        if (objective != null && "hc_panel".equals(objective.getName())) {
            ci.cancel();
        }
    }
}
