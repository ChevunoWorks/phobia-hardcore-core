package net.blay09.mods.hardcorerevival.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public class AcceptFateMessage implements CustomPacketPayload {
    public AcceptFateMessage() {}
    @Override
    public Type<? extends CustomPacketPayload> type() { return null; }
}
