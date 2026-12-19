package com.symbiote.mod.client;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.client.render.SymbioteAnimatable;
import com.symbiote.mod.network.SyncSymbiotePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClientSymbioteState {
    public static final class PlayerVisualState {
        public boolean symbioteActive = false;
        public SymbioteAction action = SymbioteAction.NONE;
        public int actionTicksRemaining = 0;
        public int comboStep = 0;
        public int grabbedEntityId = -1, contacts, powerTicks, aimId=-1;
        public int motion, age, motionTarget=-1;
        public int[] targets = new int[0];
        public final SymbioteAnimatable animatable = new SymbioteAnimatable();
    }

    private static final Map<UUID, PlayerVisualState> STATES = new ConcurrentHashMap<>();

    public static PlayerVisualState getOrCreate(UUID uuid) {
        return STATES.computeIfAbsent(uuid, k -> new PlayerVisualState());
    }

    public static void applySync(SyncSymbiotePacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(pkt.playerId);
        if (entity instanceof Player player) {
            PlayerVisualState state = getOrCreate(player.getUUID());
            state.symbioteActive = pkt.symbioteActive;
            state.action = pkt.action;
            state.actionTicksRemaining = pkt.actionTicks;
            state.comboStep = pkt.comboStep;
            state.grabbedEntityId = pkt.grabbedEntityId;
            state.powerTicks=pkt.powerTicks; state.aimId=pkt.aimId;
            state.motion=pkt.motion;
            state.age=pkt.age;
            state.motionTarget=pkt.motionTarget;
            state.targets=pkt.targets; state.contacts=pkt.contacts;
            state.animatable.syncFromState(player, state);
        }
    }

    public static void tickAll() {
        for (PlayerVisualState s : STATES.values()) {
            if(s.age<255)s.age++;
            if (com.symbiote.mod.CombatMotion.holding(s.action,s.actionTicksRemaining,s.contacts)) continue;
            if (s.action == SymbioteAction.SLAM && s.actionTicksRemaining == 15) continue;
            if (s.actionTicksRemaining > 0) {
                s.actionTicksRemaining--;
                if (s.actionTicksRemaining == 0) {
                    s.action = SymbioteAction.NONE;
                    s.grabbedEntityId = -1;
                    s.contacts = 0;
                    s.motion=0;
                }
            }
        }
    }
}
