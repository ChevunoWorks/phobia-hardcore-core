package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.HardcoreZoomController;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerZoomMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void hc$onZoomScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (HardcoreZoomController.INSTANCE.onMouseScroll(yOffset)) {
            ci.cancel();
        }
    }
}
