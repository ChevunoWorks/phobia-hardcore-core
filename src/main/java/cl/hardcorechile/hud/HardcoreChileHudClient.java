package cl.hardcorechile.hud;

import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager;
import net.blay09.mods.hardcorerevival.client.HardcoreRevivalClient;
import net.blay09.mods.hardcorerevival.network.AcceptFateMessage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HardcoreChileHudClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("hardcorechilehud");
    public static final int GIVE_UP_HOLD_TICKS = 60; // 3.0 seconds holding [SPACE]

    public static int giveUpHoldTicks = 0;
    private static boolean giveUpSentThisKnockout = false;

    @Override
    public void onInitializeClient() {
        HardcoreZoomController.registerKeybind();
        ArachnophobiaOverlay.init();
        PhobiaAtmosphereController.init();
        CinematicAnimationsOverlay.init();
        ClientLifecycleEvents.CLIENT_STARTED.register(WindowBrandHelper::applyWindowIcon);

        // Connect side-safe bridge so PlayerDownedCrawlMixin freezes local player cleanly while rescued
        DownedCrawlBridge.setClientRescuedCheck(player -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.player == player && HardcoreRevivalClient.isBeingRescued();
        });

        // Hold [SPACE] for 3 seconds while knocked out (and not being rescued) to accept fate cleanly
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            PhobiaAtmosphereController.tick(mc);
            CinematicAnimationsOverlay.tick(mc);
            MenuSkinCache.tickCapture(mc);
            if (mc.player != null && PlayerHardcoreRevivalManager.isKnockedOut(mc.player)) {
                boolean holdingGiveUp = mc.screen == null
                        && !HardcoreRevivalClient.isBeingRescued()
                        && mc.options.keyJump.isDown();
                if (holdingGiveUp && !giveUpSentThisKnockout) {
                    giveUpHoldTicks = Math.min(GIVE_UP_HOLD_TICKS, giveUpHoldTicks + 1);
                    if (giveUpHoldTicks >= GIVE_UP_HOLD_TICKS) {
                        giveUpSentThisKnockout = true;
                        Balm.getNetworking().sendToServer(new AcceptFateMessage());
                    }
                } else {
                    giveUpHoldTicks = Math.max(0, giveUpHoldTicks - 2);
                }
            } else {
                giveUpHoldTicks = 0;
                giveUpSentThisKnockout = false;
            }
        });

        HudRenderCallback.EVENT.register((guiGraphics, tickCounter) -> {
            PhobiaAtmosphereController.renderOverlay(guiGraphics);
            CinematicAnimationsOverlay.render(guiGraphics);
            HardcoreHudRenderer.render(guiGraphics);
            ArachnophobiaOverlay.renderHud(guiGraphics);
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (message != null) {
                String txt = message.getString();
                HardcoreHudState.INSTANCE.onServerMessage(txt);
                CinematicAnimationsOverlay.onServerChat(txt);
            }
        });

        LOGGER.info("Phobia Hardcore HUD v4.1.0 Client initialized (Sanity-Free HUD + Xaero V15 + Day-1 Shield + Title Redirect + Unified Downed HUD)");
    }
}
