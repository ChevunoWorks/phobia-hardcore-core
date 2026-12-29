package cl.hardcorechile.hud;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Rock-solid, zero-dependency smooth scrollable zoom built directly into Hardcore Chile HUD.
 * - Hold C (or any rebound key/mouse button) to zoom smoothly (default 4.0x)
 * - Scroll mouse wheel while zooming to adjust magnification from 2.0x to 16.0x
 * - Scales mouse sensitivity proportionally while zoomed for steady long-range aiming
 * - Zero YACL/Kotlin/Spyglass config desync bugs; works cleanly with Iris, Sodium, DH, Exposure & CameraOverhaul.
 */
public final class HardcoreZoomController {
    public static final HardcoreZoomController INSTANCE = new HardcoreZoomController();

    private static final double MIN_ZOOM = 2.0;
    private static final double MAX_ZOOM = 16.0;
    private static final double DEFAULT_ZOOM = 4.0;

    public static KeyMapping ZOOM_KEY;

    private double targetMultiplier = DEFAULT_ZOOM;
    private double currentDivisor = 1.0;
    private boolean zooming = false;
    private long lastNano = System.nanoTime();
    private boolean loggedFirstZoom = false;

    private HardcoreZoomController() {}

    public static void registerKeybind() {
        ZOOM_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.hardcorechilehud.zoom",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                "category.hardcorechilehud"
        ));
    }

    public void tickUpdate() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, Math.max(0.0001, (now - lastNano) / 1_000_000_000.0));
        lastNano = now;

        Minecraft mc = Minecraft.getInstance();
        boolean wantZoom = ZOOM_KEY != null && mc.screen == null && mc.player != null && ZOOM_KEY.isDown();

        if (wantZoom && !zooming) {
            zooming = true;
            if (!loggedFirstZoom) {
                loggedFirstZoom = true;
                HardcoreChileHudClient.LOGGER.info("Hardcore Chile Zoom activated cleanly (target={}x)", targetMultiplier);
            }
        } else if (!wantZoom && zooming) {
            zooming = false;
            targetMultiplier = DEFAULT_ZOOM;
        }

        double goal = zooming ? targetMultiplier : 1.0;
        // Silky exponential smoothing (fast snap-in ~0.18s, crisp release)
        double rate = zooming ? 16.0 : 18.0;
        double alpha = 1.0 - Math.exp(-rate * dt);
        currentDivisor += (goal - currentDivisor) * alpha;
        if (!zooming && Math.abs(currentDivisor - 1.0) < 0.002) {
            currentDivisor = 1.0;
        }
    }

    public boolean onMouseScroll(double verticalDelta) {
        if (!zooming || verticalDelta == 0.0) return false;
        if (verticalDelta > 0) {
            targetMultiplier = Mth.clamp(targetMultiplier * 1.25, MIN_ZOOM, MAX_ZOOM);
        } else {
            targetMultiplier = Mth.clamp(targetMultiplier / 1.25, MIN_ZOOM, MAX_ZOOM);
        }
        return true; // Consume scroll so hotbar doesn't switch while zooming!
    }

    public double modifyFov(double originalFov) {
        tickUpdate();
        if (currentDivisor <= 1.001) {
            return originalFov;
        }
        return Math.max(4.0, originalFov / currentDivisor);
    }

    public double getSensitivityScale() {
        if (currentDivisor <= 1.05) return 1.0;
        return 1.0 / Math.sqrt(currentDivisor);
    }

    public boolean isActivelyZooming() {
        return zooming || currentDivisor > 1.08;
    }

    public double getCurrentDivisor() {
        return currentDivisor;
    }
}
