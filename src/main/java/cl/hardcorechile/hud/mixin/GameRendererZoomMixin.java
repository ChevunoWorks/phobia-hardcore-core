package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.HardcoreZoomController;
import cl.hardcorechile.hud.PhobiaAtmosphereController;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void hc$applySmoothZoom(Camera camera, float partialTicks, boolean useFOVSetting, CallbackInfoReturnable<Double> cir) {
        if (!useFOVSetting) return; // Keep first-person hand FOV natural
        double orig = cir.getReturnValueD();
        double modified = HardcoreZoomController.INSTANCE.modifyFov(orig);
        modified = PhobiaAtmosphereController.modifyFov(modified);
        if (modified != orig) {
            cir.setReturnValue(modified);
        }
    }
}
