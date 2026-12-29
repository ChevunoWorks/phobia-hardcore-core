package cl.hardcorechile.hud.mixin;

import cl.hardcorechile.hud.HardcoreChileCommon;
import cl.hardcorechile.hud.PhobiaTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.Music;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Phobia Hardcore V14 Branding Mixin:
 * 1. Redirects vanilla/Aquamirae TitleScreen cleanly to PhobiaTitleScreen!
 * 2. Sets Windows window title cleanly to "Phobia Hardcore 1.21.1"!
 * 3. Plays our bespoke 100% original dark menu_theme.ogg natively via Minecraft's MusicManager while in menus!
 */
@Mixin(value = Minecraft.class, priority = 1500)
public class TitleScreenRedirectMixin {

    @Shadow @Nullable public ClientLevel level;

    @Unique
    private static Music phobiaMenuMusic;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen phobia$redirectTitleScreen(@Nullable Screen screen) {
        if (screen instanceof TitleScreen || (screen == null && this.level == null)) {
            return new PhobiaTitleScreen();
        }
        return screen;
    }

    @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
    private void phobia$customWindowTitle(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue("Phobia Hardcore  •  1.21.1");
    }

    @Inject(method = "getSituationalMusic", at = @At("HEAD"), cancellable = true)
    private void phobia$customMenuMusic(CallbackInfoReturnable<Music> cir) {
        if (this.level == null) {
            if (phobiaMenuMusic == null) {
                phobiaMenuMusic = new Music(
                        BuiltInRegistries.SOUND_EVENT.wrapAsHolder(HardcoreChileCommon.SOUND_MENU_THEME),
                        40, 140, true);
            }
            cir.setReturnValue(phobiaMenuMusic);
        }
    }
}
