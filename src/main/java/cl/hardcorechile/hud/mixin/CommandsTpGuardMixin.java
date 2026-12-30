package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.ServerTpGuard;
import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * V15.2: Guards all player /tpa, /tpaccept, /tpahere, /back, and non-OP /tp commands
 * so knocked-out, dead, spectator, or recently-dead (4m post-death cooldown) players cannot cheat TP.
 */
@Mixin(Commands.class)
public class CommandsTpGuardMixin {
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    private void hc$guardHardcoreTeleports(ParseResults<CommandSourceStack> parseResults, String command, CallbackInfo ci) {
        if (parseResults != null && parseResults.getContext() != null) {
            if (ServerTpGuard.shouldBlockCommand(parseResults.getContext().getSource(), command)) {
                ci.cancel();
            }
        }
    }
}
