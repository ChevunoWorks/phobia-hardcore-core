package cl.hardcorechile.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Hardcore Chile V11 — Procedural 2D Inverse-Kinematics Screen & Menu Spider Engine.
 * Renders genuinely eerie, non-blocking 8-legged spiders with analytical 2-segment IK legs,
 * alternating tetrapod gait, organic species silhouettes (Black Widow, Goliath Tarantula,
 * Cellar Longlegs, Wolf Spider), soft translucent glass-monitor drop shadows, and mouse-reactive
 * panic/freeze behavior on menus, inventory screens, and dark-cave peripheral edges.
 */
public final class ArachnophobiaOverlay {
    private static final SoundEvent SKITTER_SOUND = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("hardcorechilehud", "spider_skitter"));

    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("hardcorechile_aracnofobia.txt");

    private static final Random RNG = new Random();
    private static final List<ScreenSpider> SPIDERS = new ArrayList<>();

    private static boolean enabled = true;
    private static boolean intenseMode = false;
    private static long lastFrameNanos = 0L;
    private static float menuSpawnCooldown = 28.0f;
    private static float hudSpawnCooldown = 140.0f;
    private static float lastMouseX = -9999f;
    private static float lastMouseY = -9999f;

    private ArachnophobiaOverlay() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void toggle() {
        enabled = !enabled;
        if (!enabled) {
            SPIDERS.clear();
        }
        saveConfig();
    }

    public static void init() {
        loadConfig();

        // Hook EVERY screen (Title, Pause, Inventory, Chests, Crafting, Waystones, etc.)
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            ScreenEvents.afterRender(screen).register((scr, guiGraphics, mouseX, mouseY, tickDelta) -> {
                lastMouseX = mouseX;
                lastMouseY = mouseY;
                renderOverlay(guiGraphics, true, scr);
            });
        });

        // Client command: /aracnofobia on | off | test | intenso | normal
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("aracnofobia")
                    .then(ClientCommandManager.literal("off").executes(ctx -> {
                        enabled = false;
                        SPIDERS.clear();
                        saveConfig();
                        ctx.getSource().sendFeedback(Component.literal("[Aracnofobia] ")
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                                .append(Component.literal("Arañas en pantalla/menú DESACTIVADAS para ti.").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("on").executes(ctx -> {
                        enabled = true;
                        saveConfig();
                        ctx.getSource().sendFeedback(Component.literal("[Aracnofobia] ")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                                .append(Component.literal("Arañas en pantalla/menú ACTIVADAS. ¡Buena suerte!").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("intenso").executes(ctx -> {
                        enabled = true;
                        intenseMode = true;
                        menuSpawnCooldown = Math.min(menuSpawnCooldown, 8.0f);
                        hudSpawnCooldown = Math.min(hudSpawnCooldown, 20.0f);
                        saveConfig();
                        ctx.getSource().sendFeedback(Component.literal("[Aracnofobia] ")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                                .append(Component.literal("Modo CAOS INTENSO activado (más frecuentes y más grandes).").withStyle(ChatFormatting.RED)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("normal").executes(ctx -> {
                        enabled = true;
                        intenseMode = false;
                        saveConfig();
                        ctx.getSource().sendFeedback(Component.literal("[Aracnofobia] ")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal("Modo normal (sustos sorpresa equilibrados).").withStyle(ChatFormatting.GRAY)));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("test").executes(ctx -> {
                        Minecraft mc = Minecraft.getInstance();
                        int w = mc.getWindow().getGuiScaledWidth();
                        int h = mc.getWindow().getGuiScaledHeight();
                        enabled = true;
                        spawnSpider(w, h, false, true);
                        ctx.getSource().sendFeedback(Component.literal("[Aracnofobia] ")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                                .append(Component.literal("¡Mira los bordes de tu pantalla...!").withStyle(ChatFormatting.YELLOW)));
                        return 1;
                    }))
            );
        });
    }

    public static void renderHud(GuiGraphics gg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return; // Screen hook renders when any GUI/menu is open
        lastMouseX = -9999f;
        lastMouseY = -9999f;
        renderOverlay(gg, false, null);
    }

    private static void renderOverlay(GuiGraphics gg, boolean inMenu, Screen screen) {
        if (!enabled) return;
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        if (sw <= 10 || sh <= 10) return;

        long now = System.nanoTime();
        float dt = (lastFrameNanos == 0L) ? 0.016f : (now - lastFrameNanos) / 1_000_000_000.0f;
        lastFrameNanos = now;
        dt = Mth.clamp(dt, 0.001f, 0.05f);

        // Update spawners
        if (inMenu) {
            menuSpawnCooldown -= dt;
            if (menuSpawnCooldown <= 0f && SPIDERS.size() < (intenseMode ? 2 : 1)) {
                spawnSpider(sw, sh, true, false);
                menuSpawnCooldown = intenseMode
                        ? (14f + RNG.nextFloat() * 18f)
                        : (42f + RNG.nextFloat() * 68f);
            }
        } else if (mc.player != null && mc.level != null && !mc.isPaused()) {
            // In-game peripheral edge scares: accelerated in dark caves or night!
            BlockPos bp = mc.player.blockPosition();
            int sky = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, bp);
            int blk = mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, bp);
            boolean darkCave = (sky <= 2 && blk <= 8);
            boolean nightOut = (mc.level.isNight() && blk <= 9);
            float rate = darkCave ? 2.4f : (nightOut ? 1.5f : 0.45f);
            if (intenseMode) rate *= 2.5f;
            hudSpawnCooldown -= dt * rate;
            if (hudSpawnCooldown <= 0f && SPIDERS.isEmpty()) {
                spawnSpider(sw, sh, false, false);
                hudSpawnCooldown = intenseMode
                        ? (35f + RNG.nextFloat() * 45f)
                        : (165f + RNG.nextFloat() * 180f);
            }
        }

        if (SPIDERS.isEmpty()) return;

        // Advance simulation & render on top of everything
        gg.pose().pushPose();
        gg.pose().translate(0, 0, 950.0f);
        Matrix4f mat = gg.pose().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Iterator<ScreenSpider> it = SPIDERS.iterator();
        while (it.hasNext()) {
            ScreenSpider sp = it.next();
            sp.update(dt, sw, sh, inMenu, lastMouseX, lastMouseY);
            if (sp.isFinished(sw, sh)) {
                it.remove();
                continue;
            }
            sp.render(mat);
        }

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        gg.pose().popPose();
    }

    private static void spawnSpider(int sw, int sh, boolean inMenu, boolean forceLarge) {
        int species = RNG.nextInt(4);
        // Scale: realistic scary proportions (large tarantula or slender widow/cellar)
        float baseScale = switch (species) {
            case 0 -> 1.05f + RNG.nextFloat() * 0.45f; // Black Widow
            case 1 -> 1.35f + RNG.nextFloat() * 0.55f; // Goliath Tarantula
            case 2 -> 1.00f + RNG.nextFloat() * 0.40f; // Cellar Longlegs
            default -> 1.15f + RNG.nextFloat() * 0.45f; // Wolf Spider
        };
        if (forceLarge || intenseMode) baseScale *= 1.18f;

        // Pick entry edge (0=left, 1=right, 2=top, 3=bottom)
        int edge = inMenu ? RNG.nextInt(4) : RNG.nextInt(3); // in HUD avoid bottom hotbar!
        float margin = 38f * baseScale;
        float sx, sy, tx, ty;
        if (inMenu) {
            switch (edge) {
                case 0 -> { sx = -margin; sy = sh * (0.14f + RNG.nextFloat() * 0.72f); tx = sw * (0.25f + RNG.nextFloat() * 0.55f); ty = sh * (0.15f + RNG.nextFloat() * 0.70f); }
                case 1 -> { sx = sw + margin; sy = sh * (0.14f + RNG.nextFloat() * 0.72f); tx = sw * (0.20f + RNG.nextFloat() * 0.55f); ty = sh * (0.15f + RNG.nextFloat() * 0.70f); }
                case 2 -> { sx = sw * (0.14f + RNG.nextFloat() * 0.72f); sy = -margin; tx = sw * (0.18f + RNG.nextFloat() * 0.64f); ty = sh * (0.22f + RNG.nextFloat() * 0.52f); }
                default -> { sx = sw * (0.14f + RNG.nextFloat() * 0.72f); sy = sh + margin; tx = sw * (0.18f + RNG.nextFloat() * 0.64f); ty = sh * (0.28f + RNG.nextFloat() * 0.50f); }
            }
        } else {
            // Peripheral edges ONLY during gameplay (NEVER covers center crosshair or HP!)
            switch (edge) {
                case 0 -> { sx = -margin; sy = sh * (0.12f + RNG.nextFloat() * 0.55f); tx = sw * (0.06f + RNG.nextFloat() * 0.11f); ty = sh * (0.15f + RNG.nextFloat() * 0.52f); }
                case 1 -> { sx = sw + margin; sy = sh * (0.12f + RNG.nextFloat() * 0.55f); tx = sw * (0.83f + RNG.nextFloat() * 0.11f); ty = sh * (0.15f + RNG.nextFloat() * 0.52f); }
                default -> { sx = sw * (0.20f + RNG.nextFloat() * 0.60f); sy = -margin; tx = sw * (0.18f + RNG.nextFloat() * 0.64f); ty = sh * (0.06f + RNG.nextFloat() * 0.10f); }
            }
        }
        ScreenSpider sp = new ScreenSpider(species, baseScale, sx, sy, tx, ty, inMenu);
        SPIDERS.add(sp);
        playSkitter(0.24f);
    }

    private static void playSkitter(float volume) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            float pitch = 0.88f + RNG.nextFloat() * 0.34f;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SKITTER_SOUND, pitch, volume));
        }
    }

    private static void loadConfig() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                String txt = Files.readString(CONFIG_PATH).trim().toLowerCase();
                enabled = !txt.contains("enabled=false");
                intenseMode = txt.contains("intense=true");
            }
        } catch (Exception ignored) {}
    }

    private static void saveConfig() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, "enabled=" + enabled + "\nintense=" + intenseMode + "\n");
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // PROCEDURAL 8-LEG ANALYTICAL 2D INVERSE KINEMATICS SPIDER ENTITY
    // =========================================================================
    private static final class ScreenSpider {
        final int species; // 0=Widow, 1=Tarantula, 2=Cellar Longlegs, 3=Wolf
        final float scale;
        final boolean inMenu;

        float x, y;
        float heading; // radians
        float targetX, targetY;
        float speed;
        float age = 0f;
        float stateTimer = 0f;
        int phase = 0; // 0=approach, 1=freeze, 2=dart_second, 3=flee_offscreen
        boolean panicked = false;
        float soundCooldown = 0.4f;

        // 8 legs: 0..3 = Left (front->back), 4..7 = Right (front->back)
        final float[] footX = new float[8];
        final float[] footY = new float[8];
        final float[] stepStartX = new float[8];
        final float[] stepStartY = new float[8];
        final float[] stepEndX = new float[8];
        final float[] stepEndY = new float[8];
        final float[] stepProg = new float[8]; // 1.0 = planted, <1.0 = airborne
        final float[] femurLen = new float[8];
        final float[] tibiaLen = new float[8];
        final float[] restAngle = new float[8];
        final float[] restDist = new float[8];

        ScreenSpider(int species, float scale, float sx, float sy, float tx, float ty, boolean inMenu) {
            this.species = species;
            this.scale = scale;
            this.inMenu = inMenu;
            this.x = sx;
            this.y = sy;
            this.targetX = tx;
            this.targetY = ty;
            this.heading = (float) Math.atan2(ty - sy, tx - sx);
            this.speed = switch (species) {
                case 0 -> 105f; // Widow: tense & snappy
                case 1 -> 78f;  // Tarantula: heavy & ominous
                case 2 -> 130f; // Cellar: jittery fast
                default -> 148f; // Wolf: terrifying burst sprint
            };

            float legMult = (species == 2) ? 1.52f : (species == 1 ? 1.05f : 1.18f);
            float[] baseAngles = {-0.52f, -1.08f, -1.68f, -2.28f};
            float[] baseReach  = {20.5f, 18.0f, 17.5f, 21.5f};

            for (int side = 0; side < 2; side++) {
                float sgn = (side == 0) ? -1f : 1f;
                for (int i = 0; i < 4; i++) {
                    int idx = side * 4 + i;
                    restAngle[idx] = baseAngles[i] * sgn;
                    restDist[idx] = baseReach[i] * scale * legMult;
                    femurLen[idx] = restDist[idx] * 0.62f;
                    tibiaLen[idx] = restDist[idx] * 0.72f;
                    float a = heading + restAngle[idx];
                    footX[idx] = x + (float) Math.cos(a) * restDist[idx];
                    footY[idx] = y + (float) Math.sin(a) * restDist[idx];
                    stepStartX[idx] = stepEndX[idx] = footX[idx];
                    stepStartY[idx] = stepEndY[idx] = footY[idx];
                    stepProg[idx] = 1.0f;
                }
            }
        }

        void update(float dt, int sw, int sh, boolean menuNow, float mx, float my) {
            age += dt;
            soundCooldown -= dt;

            // React sharply if player's mouse gets close in a menu!
            if (menuNow && !panicked && phase < 3) {
                float dMouse = (float) Math.hypot(mx - x, my - y);
                if (dMouse < 58f * scale) {
                    panicked = true;
                    phase = 3;
                    // Bolt away from cursor toward nearest screen exit at frantic speed!
                    float awayAngle = (float) Math.atan2(y - my, x - mx) + (RNG.nextFloat() - 0.5f) * 0.7f;
                    targetX = x + (float) Math.cos(awayAngle) * (Math.max(sw, sh) + 120f);
                    targetY = y + (float) Math.sin(awayAngle) * (Math.max(sw, sh) + 120f);
                    speed *= 1.85f;
                    if (soundCooldown <= 0f) {
                        playSkitter(0.32f);
                        soundCooldown = 0.65f;
                    }
                }
            }

            float curSpeed = 0f;
            if (phase == 1) {
                // Dead-still tense freeze (only tiny organic twitch)
                stateTimer -= dt;
                if (stateTimer <= 0f) {
                    if (RNG.nextFloat() < 0.55f && inMenu) {
                        phase = 2;
                        targetX = Mth.clamp(x + (RNG.nextFloat() - 0.5f) * sw * 0.45f, 36f, sw - 36f);
                        targetY = Mth.clamp(y + (RNG.nextFloat() - 0.5f) * sh * 0.45f, 36f, sh - 36f);
                        playSkitter(0.22f);
                    } else {
                        pickExitTarget(sw, sh);
                        phase = 3;
                        speed *= 1.35f;
                        playSkitter(0.28f);
                    }
                }
            } else {
                float dx = targetX - x;
                float dy = targetY - y;
                float dist = (float) Math.hypot(dx, dy);
                if (dist < 14f) {
                    if (phase == 0) {
                        phase = 1;
                        stateTimer = inMenu ? (0.85f + RNG.nextFloat() * 1.9f) : (0.55f + RNG.nextFloat() * 1.15f);
                    } else if (phase == 2) {
                        phase = 1;
                        stateTimer = 0.45f + RNG.nextFloat() * 0.9f;
                        // Next wake will always flee offscreen
                        pickExitTarget(sw, sh);
                        phase = 3;
                        speed *= 1.45f;
                    }
                } else {
                    float desired = (float) Math.atan2(dy, dx);
                    // Organic slight weaving wobble so motion never looks robotic/linear
                    desired += (float) Math.sin(age * 9.5f + species) * 0.14f;
                    float diff = wrapAngle(desired - heading);
                    heading = wrapAngle(heading + Mth.clamp(diff, -dt * 9.5f, dt * 9.5f));
                    curSpeed = speed * (0.86f + 0.28f * (float) Math.sin(age * 16.0f));
                    x += (float) Math.cos(heading) * curSpeed * dt;
                    y += (float) Math.sin(heading) * curSpeed * dt;
                }
            }

            // Update alternating tetrapod IK stepping
            float vx = (float) Math.cos(heading) * curSpeed;
            float vy = (float) Math.sin(heading) * curSpeed;
            float strideThreshold = 8.2f * scale;
            float stepDuration = Mth.clamp(0.085f - curSpeed * 0.00018f, 0.042f, 0.095f);

            int movingGroupA = 0, movingGroupB = 0;
            for (int i = 0; i < 8; i++) {
                if (stepProg[i] < 1.0f) {
                    if (isGroupA(i)) movingGroupA++; else movingGroupB++;
                }
            }

            for (int i = 0; i < 8; i++) {
                if (stepProg[i] < 1.0f) {
                    stepProg[i] = Math.min(1.0f, stepProg[i] + dt / stepDuration);
                    float u = stepProg[i];
                    float smooth = u * u * (3f - 2f * u);
                    footX[i] = Mth.lerp(smooth, stepStartX[i], stepEndX[i]);
                    footY[i] = Mth.lerp(smooth, stepStartY[i], stepEndY[i]);
                } else {
                    float a = heading + restAngle[i];
                    float idealX = x + (float) Math.cos(a) * restDist[i];
                    float idealY = y + (float) Math.sin(a) * restDist[i];
                    float err = (float) Math.hypot(idealX - footX[i], idealY - footY[i]);
                    boolean otherBusy = isGroupA(i) ? (movingGroupB > 0) : (movingGroupA > 0);
                    if (err > strideThreshold && (!otherBusy || err > strideThreshold * 1.9f)) {
                        stepStartX[i] = footX[i];
                        stepStartY[i] = footY[i];
                        // Overshoot slightly along velocity vector so foot leads cleanly
                        stepEndX[i] = idealX + vx * (stepDuration * 0.85f) + (RNG.nextFloat() - 0.5f) * 2.5f;
                        stepEndY[i] = idealY + vy * (stepDuration * 0.85f) + (RNG.nextFloat() - 0.5f) * 2.5f;
                        stepProg[i] = 0.0f;
                        if (isGroupA(i)) movingGroupA++; else movingGroupB++;
                    }
                }
            }
        }

        private void pickExitTarget(int sw, int sh) {
            float dLeft = x, dRight = sw - x, dTop = y, dBot = sh - y;
            float m = 75f * scale;
            if (dTop <= dLeft && dTop <= dRight && dTop <= dBot) { targetX = x + (RNG.nextFloat() - 0.5f) * 80f; targetY = -m; }
            else if (dLeft <= dRight && dLeft <= dBot) { targetX = -m; targetY = y + (RNG.nextFloat() - 0.5f) * 80f; }
            else if (dRight <= dBot) { targetX = sw + m; targetY = y + (RNG.nextFloat() - 0.5f) * 80f; }
            else { targetX = x + (RNG.nextFloat() - 0.5f) * 80f; targetY = sh + m; }
        }

        boolean isFinished(int sw, int sh) {
            if (age > 24.0f) return true;
            if (phase == 3) {
                float m = 55f * scale;
                return x < -m || x > sw + m || y < -m || y > sh + m;
            }
            return false;
        }

        private static boolean isGroupA(int idx) {
            // Alternating tetrapod: L0, L2, R1, R3 vs L1, L3, R0, R2
            int side = idx / 4;
            int leg = idx % 4;
            return ((side + leg) & 1) == 0;
        }

        void render(Matrix4f mat) {
            Tesselator tess = Tesselator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

            // Species palettes (deep organic arachnid colors — ZERO cartoonish neon!)
            int bodyR, bodyG, bodyB, legR, legG, legB, hiR, hiG, hiB;
            switch (species) {
                case 0 -> { // Black Widow (jet obsidian + crimson hourglass)
                    bodyR = 14; bodyG = 13; bodyB = 18;
                    legR = 18; legG = 16; legB = 22;
                    hiR = 54; hiG = 52; hiB = 64;
                }
                case 1 -> { // Goliath Tarantula (dark chocolate/charcoal)
                    bodyR = 46; bodyG = 31; bodyB = 22;
                    legR = 38; legG = 25; legB = 18;
                    hiR = 78; hiG = 54; hiB = 38;
                }
                case 2 -> { // Cellar Spider (translucent smoky pale-umber)
                    bodyR = 72; bodyG = 61; bodyB = 49;
                    legR = 48; legG = 40; legB = 32;
                    hiR = 104; hiG = 92; hiB = 76;
                }
                default -> { // Wolf Spider (mottled charcoal-slate)
                    bodyR = 42; bodyG = 39; bodyB = 36;
                    legR = 30; legG = 28; legB = 26;
                    hiR = 82; hiG = 74; hiB = 65;
                }
            }

            float cos = (float) Math.cos(heading);
            float sin = (float) Math.sin(heading);
            float perpX = -sin, perpY = cos;
            float shOffX = 3.6f * scale;
            float shOffY = 4.6f * scale;

            float legThick = switch (species) {
                case 1 -> 2.15f * scale; // thick hairy tarantula legs
                case 2 -> 0.80f * scale; // unsettling razor-thin cellar legs
                case 0 -> 1.12f * scale; // spindly widow legs
                default -> 1.45f * scale;
            };

            // PASS 1: Soft translucent drop shadow on monitor glass (makes spider pop in 3D!)
            drawSpiderGeometry(bb, mat, cos, sin, perpX, perpY, shOffX, shOffY, legThick * 1.15f,
                    0, 0, 0, 82, 0, 0, 0, 68, true);

            // PASS 2: Crisp spider body + 8 articulated 2-segment IK legs + pedipalps + eyes + markings!
            drawSpiderGeometry(bb, mat, cos, sin, perpX, perpY, 0f, 0f, legThick,
                    bodyR, bodyG, bodyB, 252, legR, legG, legB, 250, false);

            // Specular gloss / species markings on top of abdomen & eyes
            float abdX = x - cos * (6.2f * scale);
            float abdY = y - sin * (6.2f * scale);
            float abdRx = (species == 0 ? 5.8f : (species == 1 ? 6.6f : (species == 2 ? 3.5f : 5.6f))) * scale;
            float abdRy = (species == 0 ? 4.9f : (species == 1 ? 5.1f : (species == 2 ? 2.4f : 3.9f))) * scale;

            // Subtle dorsal specular highlight
            addEllipse(bb, mat, abdX - perpX * (abdRy * 0.25f) + cos * (abdRx * 0.15f),
                    abdY - perpY * (abdRy * 0.25f) + sin * (abdRx * 0.15f),
                    abdRx * 0.42f, abdRy * 0.30f, heading, hiR, hiG, hiB, 90, 10);

            if (species == 0) {
                // Iconic Black Widow crimson hourglass mark!
                float hx = abdX;
                float hy = abdY;
                float hs = 2.3f * scale;
                addTri(bb, mat, hx - cos * hs - perpX * hs * 0.65f, hy - sin * hs - perpY * hs * 0.65f,
                        hx - cos * hs + perpX * hs * 0.65f, hy - sin * hs + perpY * hs * 0.65f,
                        hx, hy, 205, 18, 24, 240);
                addTri(bb, mat, hx + cos * hs - perpX * hs * 0.65f, hy + sin * hs - perpY * hs * 0.65f,
                        hx + cos * hs + perpX * hs * 0.65f, hy + sin * hs + perpY * hs * 0.65f,
                        hx, hy, 205, 18, 24, 240);
            } else if (species == 3) {
                // Wolf spider dorsal dark chevrons
                addSegment(bb, mat, abdX - cos * abdRx * 0.6f, abdY - sin * abdRx * 0.6f,
                        abdX + cos * abdRx * 0.55f, abdY + sin * abdRx * 0.55f,
                        1.1f * scale, 0.7f * scale, 18, 16, 15, 210);
            }

            // Tiny glossy eyes clustered at front of cephalothorax
            float headX = x + cos * (4.4f * scale);
            float headY = y + sin * (4.4f * scale);
            int eyeR = (species == 0) ? 195 : 225;
            int eyeG = (species == 0) ? 30 : 120;
            int eyeB = 22;
            float[] eyeOff = {-1.35f, -0.5f, 0.5f, 1.35f};
            for (float eo : eyeOff) {
                float ex = headX + perpX * (eo * scale) + cos * ((1.5f - Math.abs(eo) * 0.4f) * scale);
                float ey = headY + perpY * (eo * scale) + sin * ((1.5f - Math.abs(eo) * 0.4f) * scale);
                addEllipse(bb, mat, ex, ey, 0.68f * scale, 0.68f * scale, heading, eyeR, eyeG, eyeB, 235, 6);
            }

            BufferUploader.drawWithShader(bb.buildOrThrow());
        }

        private void drawSpiderGeometry(BufferBuilder bb, Matrix4f mat,
                                        float cos, float sin, float perpX, float perpY,
                                        float ox, float oy, float legThick,
                                        int bR, int bG, int bB, int bA,
                                        int lR, int lG, int lB, int lA,
                                        boolean shadowPass) {
            float bx = x + ox;
            float by = y + oy;

            // 1. All 8 articulated 2-segment analytical IK legs
            for (int side = 0; side < 2; side++) {
                float sgn = (side == 0) ? -1f : 1f;
                for (int i = 0; i < 4; i++) {
                    int idx = side * 4 + i;
                    float shoulderFwd = (2.2f - i * 1.45f) * scale;
                    float shoulderLat = sgn * (2.3f * scale);
                    float sx = bx + cos * shoulderFwd + perpX * shoulderLat;
                    float sy = by + sin * shoulderFwd + perpY * shoulderLat;

                    // Lift visual offset during airborne step arc
                    float lift = (stepProg[idx] < 1.0f) ? (float) Math.sin(stepProg[idx] * Math.PI) * (3.2f * scale) : 0f;
                    // Subtle organic tremble on cellar spider
                    float jitter = (species == 2) ? (float) Math.sin(age * 42f + idx * 1.7f) * 0.55f : 0f;
                    float fx = footX[idx] + ox + jitter - (shadowPass ? 0f : lift * 0.35f);
                    float fy = footY[idx] + oy - (shadowPass ? 0f : lift * 0.55f);

                    // Compute 2-bone analytical IK knee joint bent naturally outward
                    float dx = fx - sx;
                    float dy = fy - sy;
                    float dist = Math.max(2.0f, (float) Math.hypot(dx, dy));
                    float L1 = femurLen[idx];
                    float L2 = tibiaLen[idx];
                    float clampedD = Math.min(dist, (L1 + L2) * 0.96f);
                    float cosA = Mth.clamp((L1 * L1 + clampedD * clampedD - L2 * L2) / (2f * L1 * clampedD), -1f, 1f);
                    float baseAng = (float) Math.atan2(dy, dx);
                    // Front legs bend knees forward, rear legs bend knees backward
                    float bendSign = ((i < 2) ? -sgn : sgn);
                    float kneeAng = baseAng + bendSign * (float) Math.acos(cosA) * 0.72f;
                    float kx = sx + (float) Math.cos(kneeAng) * L1 * 0.78f + (shadowPass ? 0f : -lift * 0.25f);
                    float ky = sy + (float) Math.sin(kneeAng) * L1 * 0.78f + (shadowPass ? 0f : -lift * 0.65f);

                    // Femur (coxa -> knee, thicker)
                    addSegment(bb, mat, sx, sy, kx, ky, legThick * 1.05f, legThick * 0.85f, lR, lG, lB, lA);
                    // Patella joint dot
                    addEllipse(bb, mat, kx, ky, legThick * 0.65f, legThick * 0.65f, kneeAng, lR, lG, lB, lA, 6);
                    // Tibia + Tarsus (knee -> sharp claw tip!)
                    float mx = Mth.lerp(0.62f, kx, fx);
                    float my = Mth.lerp(0.62f, ky, fy);
                    addSegment(bb, mat, kx, ky, mx, my, legThick * 0.80f, legThick * 0.48f, lR, lG, lB, lA);
                    addSegment(bb, mat, mx, my, fx, fy, legThick * 0.45f, legThick * 0.16f, lR, lG, lB, lA);
                }
            }

            // 2. Twitching front pedipalps
            float palpTwitch = (float) Math.sin(age * 18.0f) * 0.22f;
            for (int side = -1; side <= 1; side += 2) {
                float px0 = bx + cos * (4.1f * scale) + perpX * (side * 1.6f * scale);
                float py0 = by + sin * (4.1f * scale) + perpY * (side * 1.6f * scale);
                float pa = heading + side * (0.42f + palpTwitch * side);
                float px1 = px0 + (float) Math.cos(pa) * (4.2f * scale);
                float py1 = py0 + (float) Math.sin(pa) * (4.2f * scale);
                float px2 = px1 + (float) Math.cos(pa - side * 0.55f) * (3.0f * scale);
                float py2 = py1 + (float) Math.sin(pa - side * 0.55f) * (3.0f * scale);
                addSegment(bb, mat, px0, py0, px1, py1, legThick * 0.72f, legThick * 0.52f, lR, lG, lB, lA);
                addSegment(bb, mat, px1, py1, px2, py2, legThick * 0.50f, legThick * 0.24f, lR, lG, lB, lA);
            }

            // 3. Abdomen (rear bulbous body)
            float abdX = bx - cos * (6.2f * scale);
            float abdY = by - sin * (6.2f * scale);
            float abdRx = (species == 0 ? 5.8f : (species == 1 ? 6.6f : (species == 2 ? 3.5f : 5.6f))) * scale;
            float abdRy = (species == 0 ? 4.9f : (species == 1 ? 5.1f : (species == 2 ? 2.4f : 3.9f))) * scale;
            addEllipse(bb, mat, abdX, abdY, abdRx, abdRy, heading, bR, bG, bB, bA, 14);

            // 4. Cephalothorax (front armored torso)
            float cephX = bx + cos * (1.2f * scale);
            float cephY = by + sin * (1.2f * scale);
            float cephRx = (species == 1 ? 4.6f : (species == 2 ? 2.7f : 3.8f)) * scale;
            float cephRy = (species == 1 ? 3.8f : (species == 2 ? 2.2f : 3.1f)) * scale;
            addEllipse(bb, mat, cephX, cephY, cephRx, cephRy, heading, bR, bG, bB, bA, 12);
        }

        private static void addSegment(BufferBuilder bb, Matrix4f mat,
                                       float x0, float y0, float x1, float y1,
                                       float w0, float w1, int r, int g, int b, int a) {
            float dx = x1 - x0, dy = y1 - y0;
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.001f) return;
            float nx = -dy / len, ny = dx / len;
            float ax = x0 + nx * w0 * 0.5f, ay = y0 + ny * w0 * 0.5f;
            float bx = x0 - nx * w0 * 0.5f, by = y0 - ny * w0 * 0.5f;
            float cx = x1 - nx * w1 * 0.5f, cy = y1 - ny * w1 * 0.5f;
            float dxp = x1 + nx * w1 * 0.5f, dyp = y1 + ny * w1 * 0.5f;
            addTri(bb, mat, ax, ay, bx, by, cx, cy, r, g, b, a);
            addTri(bb, mat, ax, ay, cx, cy, dxp, dyp, r, g, b, a);
        }

        private static void addEllipse(BufferBuilder bb, Matrix4f mat,
                                       float cx, float cy, float rx, float ry, float rot,
                                       int r, int g, int b, int a, int segs) {
            float c = (float) Math.cos(rot), s = (float) Math.sin(rot);
            float prevX = cx + c * rx;
            float prevY = cy + s * rx;
            for (int i = 1; i <= segs; i++) {
                float th = (float) (2.0 * Math.PI * i / segs);
                float lx = (float) Math.cos(th) * rx;
                float ly = (float) Math.sin(th) * ry;
                float px = cx + c * lx - s * ly;
                float py = cy + s * lx + c * ly;
                addTri(bb, mat, cx, cy, prevX, prevY, px, py, r, g, b, a);
                prevX = px;
                prevY = py;
            }
        }

        private static void addTri(BufferBuilder bb, Matrix4f mat,
                                   float x0, float y0, float x1, float y1, float x2, float y2,
                                   int r, int g, int b, int a) {
            bb.addVertex(mat, x0, y0, 0f).setColor(r, g, b, a);
            bb.addVertex(mat, x1, y1, 0f).setColor(r, g, b, a);
            bb.addVertex(mat, x2, y2, 0f).setColor(r, g, b, a);
        }

        private static float wrapAngle(float a) {
            while (a > Math.PI) a -= (float) (2.0 * Math.PI);
            while (a < -Math.PI) a += (float) (2.0 * Math.PI);
            return a;
        }
    }
}
