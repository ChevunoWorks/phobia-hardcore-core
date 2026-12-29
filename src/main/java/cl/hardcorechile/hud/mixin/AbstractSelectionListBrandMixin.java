package cl.hardcorechile.hud.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives every scrolling list (Server List, World List, Options, Resource Packs, ModMenu)
 * a cohesive dark obsidian recessed panel with burnished gold top & crimson bottom hairlines!
 */
@Mixin(value = AbstractSelectionList.class, priority = 2000)
public abstract class AbstractSelectionListBrandMixin {

    @Shadow @Final protected Minecraft minecraft;

    @Inject(method = "renderListBackground", at = @At("HEAD"), cancellable = true)
    private void phobia$obsidianListBg(GuiGraphics g, CallbackInfo ci) {
        AbstractSelectionList<?> self = (AbstractSelectionList<?>) (Object) this;
        int x1 = self.getX();
        int y1 = self.getY();
        int x2 = self.getRight();
        int y2 = self.getBottom();
        boolean inWorld = this.minecraft != null && this.minecraft.level != null;
        g.fill(x1, y1, x2, y2, inWorld ? 0x8C06070C : 0x7206070C);
        ci.cancel();
    }

    @Inject(method = "renderListSeparators", at = @At("HEAD"), cancellable = true)
    private void phobia$gildedListSeparators(GuiGraphics g, CallbackInfo ci) {
        AbstractSelectionList<?> self = (AbstractSelectionList<?>) (Object) this;
        int x1 = self.getX();
        int y1 = self.getY();
        int x2 = self.getRight();
        int y2 = self.getBottom();
        // Top burnished gold hairline + subtle shadow, bottom crimson hairline + shadow
        g.fill(x1, y1 - 1, x2, y1, 0xFFE3B353);
        g.fill(x1, y1, x2, y1 + 1, 0x66000000);
        g.fill(x1, y2, x2, y2 + 1, 0xFFD1343C);
        g.fill(x1, y2 - 1, x2, y2, 0x66000000);
        ci.cancel();
    }
}
