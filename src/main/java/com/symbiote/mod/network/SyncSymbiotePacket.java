package com.symbiote.mod.network;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.client.ClientSymbioteState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncSymbiotePacket {
    public final int playerId;
    public final boolean symbioteActive;
    public final SymbioteAction action;
    public final int actionTicks;
    public final int comboStep;
    public final int grabbedEntityId, contacts;
    public final int[] targets;
    public int motion, age, motionTarget=-1;

    public SyncSymbiotePacket motion(int mode,int ticks,int entity){
        motion=mode;
        age=Math.max(0,Math.min(255,ticks));
        motionTarget=entity;
        return this;
    }

    public int powerTicks, aimId=-1;
    public SyncSymbiotePacket punch(int ticks,int id) {
        powerTicks=ticks;
        aimId=id;
        return this;
    }

    public SyncSymbiotePacket(
        int playerId,
        boolean symbioteActive,
        SymbioteAction action,
        int actionTicks,
        int comboStep,
        int grabbedEntityId, int[] targets, int contacts
    ) {
        this.playerId = playerId;
        this.symbioteActive = symbioteActive;
        this.action = action;
        this.actionTicks = actionTicks;
        this.comboStep = comboStep;
        this.grabbedEntityId = grabbedEntityId;
        this.targets=targets; this.contacts=contacts;
    }

    public SyncSymbiotePacket(FriendlyByteBuf buf) {
        this.playerId = buf.readVarInt();
        this.symbioteActive = buf.readBoolean();
        this.action = SymbioteAction.byId(buf.readVarInt());
        this.actionTicks = buf.readVarInt();
        this.comboStep = buf.readVarInt();
        this.grabbedEntityId = buf.readVarInt();
        targets=buf.readVarIntArray(com.symbiote.mod.CombatMotion.MAX_TARGETS); contacts=buf.readUnsignedByte();
        powerTicks=buf.readUnsignedByte(); aimId=buf.readVarInt();
        motion=buf.readUnsignedByte(); age=buf.readUnsignedByte(); motionTarget=buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(playerId);
        buf.writeBoolean(symbioteActive);
        buf.writeVarInt(action.ordinal());
        buf.writeVarInt(actionTicks);
        buf.writeVarInt(comboStep);
        buf.writeVarInt(grabbedEntityId);
        buf.writeVarIntArray(targets); buf.writeByte(contacts);
        buf.writeByte(powerTicks); buf.writeVarInt(aimId);
        buf.writeByte(motion); buf.writeByte(age); buf.writeVarInt(motionTarget);
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientSymbioteState.applySync(this)
            )
        );
        ctx.setPacketHandled(true);
    }
}
