package net.blay09.mods.balm.api;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

public interface BalmHooks {
    void setForcedPose(Player player, Pose pose);
}
