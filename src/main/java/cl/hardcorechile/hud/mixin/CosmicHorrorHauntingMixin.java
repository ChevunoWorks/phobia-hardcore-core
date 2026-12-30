package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.CosmicHorrorCameraGuard;
import com.adalances.cosmichorror.events.HauntingEngine;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * V15.1: Isolates Cosmic Horror's camera & IP-sign haunting events per player:
 * - Blocks HauntingEngine.triggerCamera() on the server/host OS (allows only client-directed targeted packets)
 * - Blocks HauntingEngine.triggerIpSign() so host IP/city is never queried from ip-api or leaked to friends
 * - Runs rare (10x lower probability + 45m cooldown + 15m login grace) isolated S2C delivery in tickPlayer
 */
@Mixin(value = HauntingEngine.class, remap = false)
public class CosmicHorrorHauntingMixin {

    @Inject(method = "triggerCamera", at = @At("HEAD"), cancellable = true, require = 0)
    private static void hc$blockServerHostCamera(CallbackInfo ci) {
        if (!CosmicHorrorCameraGuard.isClientDirectedInvocation()) {
            ci.cancel();
        }
    }

    @Inject(method = "triggerIpSign", at = @At("HEAD"), cancellable = true, require = 0)
    private static void hc$blockHostIpLeak(ServerPlayer player, CallbackInfo ci) {
        CosmicHorrorCameraGuard.onServerSafeSign(player);
        ci.cancel();
    }

    @Inject(method = "tickPlayer", at = @At("TAIL"), require = 0)
    private static void hc$tickIsolatedPlayerCamera(ServerPlayer player, CallbackInfo ci) {
        CosmicHorrorCameraGuard.onServerPlayerTick(player);
    }
}
