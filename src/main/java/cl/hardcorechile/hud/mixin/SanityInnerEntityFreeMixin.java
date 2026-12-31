package cl.hardcorechile.hud.mixin;

import guivnf.sanity_renewed.entity.InnerEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * V15.2.1 (Core 4.3.1): Frees Rotting Stalker and Sneaking Terror from the sanity visibility/attack
 * gate so any survival player can see and fight them normally without needing low sanity.
 * Casts to vanilla Entity so Loom properly remaps Entity.isInvisibleTo(Player)!
 */
@Mixin(value = InnerEntity.class, remap = false)
public class SanityInnerEntityFreeMixin {

    @Inject(method = "isVisibleTo", at = @At("HEAD"), cancellable = true)
    private void hc$alwaysVisibleToPlayers(Player player, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(player != null && !((Entity) (Object) this).isInvisibleTo(player));
    }

    @Inject(method = "canBeAttackedBy", at = @At("HEAD"), cancellable = true)
    private void hc$alwaysAttackableByPlayers(Player player, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(player != null);
    }
}
