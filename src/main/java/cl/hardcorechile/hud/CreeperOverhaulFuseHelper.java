package cl.hardcorechile.hud;

import net.minecraft.world.entity.monster.Creeper;

import java.lang.reflect.Field;

/**
 * Applies the V12 fast-fuse (18 ticks = 0.90s) to BOTH vanilla Creepers and all
 * Creeper Overhaul (BaseCreeper) variants without any hard compile-time dependency.
 */
public final class CreeperOverhaulFuseHelper {
    public static final int FAST_FUSE_TICKS = 18; // 0.90 seconds upon eye contact!

    private static boolean resolved = false;
    private static Class<?> baseCreeperClass = null;
    private static Field baseMaxSwellField = null;

    private CreeperOverhaulFuseHelper() {}

    public static void applyFastFuse(Creeper creeper) {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> cls = Class.forName("tech.thatgravyboat.creeperoverhaul.common.entity.base.BaseCreeper");
                Field f = cls.getDeclaredField("maxSwell");
                f.setAccessible(true);
                baseCreeperClass = cls;
                baseMaxSwellField = f;
                HardcoreChileCommon.LOGGER.info("Hardcore Chile StalkerCreeper: hooked CreeperOverhaul BaseCreeper.maxSwell -> {} ticks (0.90s)", FAST_FUSE_TICKS);
            } catch (ClassNotFoundException ignored) {
                // Creeper Overhaul not present — vanilla Creeper fast fuse still active
            } catch (Throwable t) {
                HardcoreChileCommon.LOGGER.warn("Could not hook CreeperOverhaul BaseCreeper.maxSwell: {}", t.getMessage());
            }
        }
        if (baseCreeperClass != null && baseMaxSwellField != null && baseCreeperClass.isInstance(creeper)) {
            try {
                if (baseMaxSwellField.getInt(creeper) > FAST_FUSE_TICKS) {
                    baseMaxSwellField.setInt(creeper, FAST_FUSE_TICKS);
                }
            } catch (Throwable ignored) {}
        }
    }
}
