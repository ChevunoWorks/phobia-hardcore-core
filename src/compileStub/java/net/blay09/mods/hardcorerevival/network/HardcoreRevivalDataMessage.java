package net.blay09.mods.hardcorerevival.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public class HardcoreRevivalDataMessage implements CustomPacketPayload {
    public static final Type<HardcoreRevivalDataMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("hardcorerevival", "hardcore_revival_data"));

    public HardcoreRevivalDataMessage(int entityId, boolean knockedOut, int knockoutTicksPassed, boolean beingRescued) {
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
