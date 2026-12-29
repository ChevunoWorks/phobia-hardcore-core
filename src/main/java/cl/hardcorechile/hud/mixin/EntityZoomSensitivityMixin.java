package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.HardcoreZoomController;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public class EntityZoomSensitivityMixin {
    @ModifyVariable(method = "turn", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private double hc$scaleYaw(double yRot) {
        if ((Object) this == Minecraft.getInstance().player) {
            return yRot * HardcoreZoomController.INSTANCE.getSensitivityScale();
        }
        return yRot;
    }

    @ModifyVariable(method = "turn", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private double hc$scalePitch(double xRot) {
        if ((Object) this == Minecraft.getInstance().player) {
            return xRot * HardcoreZoomController.INSTANCE.getSensitivityScale();
        }
        return xRot;
    }
}
