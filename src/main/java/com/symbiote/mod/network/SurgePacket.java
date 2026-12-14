package com.symbiote.mod.network;

import com.symbiote.mod.server.SymbioteAbilityHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SurgePacket {
    public SurgePacket() {}

    public SurgePacket(FriendlyByteBuf buf) {}

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                SymbioteAbilityHandler.toggleSurge(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
