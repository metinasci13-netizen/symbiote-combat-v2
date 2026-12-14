package com.symbiote.mod.network;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.server.SymbioteAbilityHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class AbilityActionPacket {
    private final SymbioteAction action;

    public AbilityActionPacket(SymbioteAction action) {
        this.action = action;
    }

    public AbilityActionPacket(FriendlyByteBuf buf) {
        this.action = SymbioteAction.byId(buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action.ordinal());
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                SymbioteAbilityHandler.triggerAbility(player, action);
            }
        });
        ctx.setPacketHandled(true);
    }
}
