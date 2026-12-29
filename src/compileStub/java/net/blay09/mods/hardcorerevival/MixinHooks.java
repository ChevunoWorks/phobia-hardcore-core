package net.blay09.mods.hardcorerevival;

import net.minecraft.world.entity.Entity;

public class MixinHooks {
    public static boolean shouldCancelMovement(Entity entity) { return false; }
    public static boolean shouldCancelClientMovement(Entity entity) { return false; }
}
