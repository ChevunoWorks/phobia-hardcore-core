package cl.hardcorechile.hud;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

import java.util.Random;

/**
 * Hardcore Chile V13 — Atmospheric Phobia Engine (Acrofobia/Cremnofobia + Seismofobia).
 * Uses 100% custom bespoke .ogg studio audio (cliff_wind.ogg & tremor_rumble.ogg) — ZERO vanilla sound recycling!
 * Toggle / test via client command: /fobias on | off | test_vertigo | test_temblor
 */
public final class PhobiaAtmosphereController {
    private static final Random RNG = new Random();

    private static boolean enabled = true;

    // Acrofobia / Cremnofobia state
    private static float vertigoIntensity = 0.0f;
    private static float vertigoPulsePhase = 0.0f;
    private static int vertigoAudioCooldown = 0;
    private static int vertigoTestTicks = 0;

    // Seismofobia state
    private static int tremorTicksLeft = 0;
    private static int tremorDuration = 76; // 3.8s matching tremor_rumble.ogg
    private static int nextTremorCooldown = 20 * 240;
    private static float lastShakeYaw = 0f;
    private static float lastShakePitch = 0f;

    private PhobiaAtmosphereController() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void toggle() {
        enabled = !enabled;
        if (!enabled) {
            vertigoIntensity = 0f;
            tremorTicksLeft = 0;
            vertigoTestTicks = 0;
        }
    }

    public static void init() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("fobias")
                    .then(ClientCommandManager.literal("off").executes(ctx -> {
                        enabled = false;
                        vertigoIntensity = 0f;
                        tremorTicksLeft = 0;
                        vertigoTestTicks = 0;
                        ctx.getSource().sendFeedback(Component.literal("[Fobias] ")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal("Vértigo de altura y temblores subterráneos DESACTIVADOS.").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("on").executes(ctx -> {
                        enabled = true;
                        ctx.getSource().sendFeedback(Component.literal("[Fobias] ")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                                .append(Component.literal("Vértigo de precipicios y temblores subterráneos ACTIVADOS.").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_vertigo").executes(ctx -> {
                        enabled = true;
                        vertigoTestTicks = 110; // 5.5 seconds
                        vertigoAudioCooldown = 0;
                        ctx.getSource().sendFeedback(Component.literal("[Acrofobia] ")
                                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                                .append(Component.literal("Simulando vértigo de precipicio (5.5s)...").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test_temblor").executes(ctx -> {
                        enabled = true;
                        triggerTremor(Minecraft.getInstance());
                        ctx.getSource().sendFeedback(Component.literal("[Seismofobia] ")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                                .append(Component.literal("Simulando temblor subterráneo chileno (3.8s)...").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
            );
        });
    }

    public static void tick(Minecraft mc) {
        if (!enabled || mc.player == null || mc.level == null || mc.isPaused()) {
            vertigoIntensity = Math.max(0f, vertigoIntensity - 0.08f);
            return;
        }

        LocalPlayer player = mc.player;
        Level level = mc.level;
        boolean survivalLike = !player.isCreative() && !player.isSpectator();

        // 1. ACROFOBIA / CREMNOFOBIA (cliff-edge vertigo with custom cliff_wind.ogg)
        boolean vertigoNow = false;
        if (vertigoTestTicks > 0) {
            vertigoTestTicks--;
            vertigoNow = true;
        } else if (survivalLike && player.getY() >= 96.0 && !player.isFallFlying() && !player.isInWater()
                && player.getXRot() > 30.0f && (player.onGround() || player.isShiftKeyDown())) {
            float yawRad = (float) Math.toRadians(player.getYRot());
            double fx = player.getX() - Math.sin(yawRad) * 2.0;
            double fz = player.getZ() + Math.cos(yawRad) * 2.0;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(fx), Mth.floor(player.getY()) - 1, Mth.floor(fz));
            int airDrop = 0;
            for (int i = 0; i < 20; i++) {
                if (level.getBlockState(pos).isAir()) {
                    airDrop++;
                    pos.move(0, -1, 0);
                } else {
                    break;
                }
            }
            if (airDrop >= 18) {
                vertigoNow = true;
            }
        }

        if (vertigoNow) {
            vertigoIntensity = Math.min(1.0f, vertigoIntensity + 0.045f);
            vertigoPulsePhase += 0.14f;
            if (vertigoAudioCooldown <= 0 && mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(HardcoreChileCommon.SOUND_CLIFF_WIND, 0.96f + RNG.nextFloat() * 0.08f, 0.58f));
                vertigoAudioCooldown = 66; // matches 3.4s cliff_wind.ogg cleanly!
            }
        } else {
            vertigoIntensity = Math.max(0.0f, vertigoIntensity - 0.06f);
        }
        if (vertigoAudioCooldown > 0) vertigoAudioCooldown--;

        // 2. SEISMOFOBIA (subterranean tremor with custom tremor_rumble.ogg)
        if (tremorTicksLeft > 0) {
            float progress = 1.0f - (tremorTicksLeft / (float) tremorDuration);
            float envelope = (float) Math.sin(progress * Math.PI);
            float amp = 0.38f * envelope;
            float newYawOff = (RNG.nextFloat() - 0.5f) * 2.0f * amp;
            float newPitchOff = (RNG.nextFloat() - 0.5f) * 1.6f * amp;
            player.setYRot(player.getYRot() + (newYawOff - lastShakeYaw));
            player.setXRot(Mth.clamp(player.getXRot() + (newPitchOff - lastShakePitch), -90f, 90f));
            lastShakeYaw = newYawOff;
            lastShakePitch = newPitchOff;

            tremorTicksLeft--;
            if (tremorTicksLeft == 0) {
                player.setYRot(player.getYRot() - lastShakeYaw);
                player.setXRot(Mth.clamp(player.getXRot() - lastShakePitch, -90f, 90f));
                lastShakeYaw = 0f;
                lastShakePitch = 0f;
            }
        } else if (survivalLike && player.getY() <= 12.0 && player.onGround()) {
            int sky = level.getBrightness(LightLayer.SKY, player.blockPosition());
            if (sky <= 1) {
                nextTremorCooldown--;
                if (nextTremorCooldown <= 0) {
                    triggerTremor(mc);
                    nextTremorCooldown = 20 * (300 + RNG.nextInt(360));
                }
            }
        }
    }

    private static void triggerTremor(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        tremorDuration = 76; // 3.8s exact match with tremor_rumble.ogg
        tremorTicksLeft = tremorDuration;
        lastShakeYaw = 0f;
        lastShakePitch = 0f;
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(HardcoreChileCommon.SOUND_TREMOR_RUMBLE, 0.96f + RNG.nextFloat() * 0.08f, 0.72f));
        }
    }

    public static double modifyFov(double currentFov) {
        if (!enabled || vertigoIntensity <= 0.01f) return currentFov;
        double wave = Math.sin(vertigoPulsePhase) * 2.8 * vertigoIntensity;
        return Mth.clamp(currentFov + wave, 15.0, 130.0);
    }

    public static void renderOverlay(GuiGraphics gg) {
        if (!enabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        float tremorEnv = (tremorTicksLeft > 0)
                ? (float) Math.sin((1.0f - tremorTicksLeft / (float) tremorDuration) * Math.PI) * 0.55f
                : 0f;
        float alpha = Math.max(vertigoIntensity * 0.42f, tremorEnv * 0.35f);
        if (alpha <= 0.02f) return;

        int edgeA = Mth.clamp((int) (alpha * 210), 0, 150);
        int edgeColor = (edgeA << 24) | 0x06070B;
        int bandH = Math.max(12, sh / 7);
        int bandW = Math.max(14, sw / 8);
        gg.fillGradient(0, 0, sw, bandH, edgeColor, 0x0006070B);
        gg.fillGradient(0, sh - bandH, sw, sh, 0x0006070B, edgeColor);
        gg.fill(0, 0, bandW / 2, sh, ((edgeA / 2) << 24) | 0x06070B);
        gg.fill(sw - bandW / 2, 0, sw, sh, ((edgeA / 2) << 24) | 0x06070B);
    }
}
