package net.blay09.mods.balm.api.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;

public interface BalmNetworking {
    <T extends CustomPacketPayload> void sendTo(Player player, T payload);
    <T extends CustomPacketPayload> void sendToAll(MinecraftServer server, T payload);
    void sendToServer(CustomPacketPayload payload);
}
