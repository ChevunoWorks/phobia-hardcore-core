package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.CreeperOverhaulFuseHelper;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sets fast 18-tick (0.90s) detonation fuse on BOTH vanilla Creepers and all
 * Creeper Overhaul / EnderZoology Creeper subclasses. Paired with SwellGoalStalkerMixin
 * so creepers stalk silently behind your back and detonate rapidly once you turn around.
 */
@Mixin(Creeper.class)
public abstract class CreeperFastFuseMixin {
    @Shadow
    private int maxSwell;

    @Unique
    private boolean hc$fastFuseApplied = false;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void hc$initFastFuse(CallbackInfo ci) {
        if (this.maxSwell > CreeperOverhaulFuseHelper.FAST_FUSE_TICKS) {
            this.maxSwell = CreeperOverhaulFuseHelper.FAST_FUSE_TICKS;
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void hc$ensureFastFuseOnce(CallbackInfo ci) {
        if (!this.hc$fastFuseApplied) {
            this.hc$fastFuseApplied = true;
            if (this.maxSwell > CreeperOverhaulFuseHelper.FAST_FUSE_TICKS) {
                this.maxSwell = CreeperOverhaulFuseHelper.FAST_FUSE_TICKS;
            }
            CreeperOverhaulFuseHelper.applyFastFuse((Creeper) (Object) this);
        }
    }
}
