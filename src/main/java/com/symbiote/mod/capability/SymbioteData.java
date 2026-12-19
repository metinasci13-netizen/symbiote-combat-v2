package com.symbiote.mod.capability;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

public class SymbioteData {
    private boolean symbioteActive = false;
    private SymbioteAction currentAction = SymbioteAction.NONE;
    private int actionTicksRemaining = 0;
    private int comboStep = 0;
    private int comboWindowTicks = 0;
    public int contacts;
    public int chargeStart=-1, powerTicks, aimId=-1;
    public boolean dropping;
    // Secondary attacks never replace the contact mask or reset the grasp animation.
    public final GripStrike grip = new GripStrike();
    public int areaHits, bufferedPower;
    public int catchTarget=-1;
    public boolean followUp;
    public int motion, motionStart, motionTarget=-1;
    public void animate(int mode,int tick,int id){
        motion=mode;
        motionStart=tick;
        motionTarget=id;
    }
    public final int[] areaVictims = new int[32];
    public final java.util.List<Flight> inFlight = new ArrayList<>();
    public record Flight(java.util.UUID target, int expiry, boolean slam, float damage,
                         net.minecraft.world.phys.Vec3 previous) {}

    public static final class GripStrike {
        public int selected=-1, target=-1, due=-1, ready, combo, expires;
        public boolean queued;
        public void clear(){
            selected=target=due=-1;
            ready=combo=expires=0;
            queued=false;
        }
    }
    public final net.minecraft.world.phys.Vec3[] velocities=new net.minecraft.world.phys.Vec3[com.symbiote.mod.CombatMotion.MAX_TARGETS];
    public void dropGroup() {
        grip.clear();
        dropping=true;
        actionTicksRemaining=14;
    }
    public void freeGroup() {
        grip.clear();
        contacts=0;
        actionTicksRemaining=7;
        // Retain the endpoint IDs for the seven recovery ticks. Contacts are already clear.
    }
    public final net.minecraft.world.phys.Vec3[] liftOrigins = new net.minecraft.world.phys.Vec3[com.symbiote.mod.CombatMotion.MAX_TARGETS];
    public double holdDistance = 1.85;
    public net.minecraft.world.phys.Vec3 holdStep = net.minecraft.world.phys.Vec3.ZERO;
    public SymbioteAction buffered = SymbioteAction.NONE;
    private int grabbedEntityId = -1;
    private final List<Integer> yankEntityIds = new ArrayList<>(com.symbiote.mod.CombatMotion.MAX_TARGETS);
    public int ticksAirborne;
    private boolean slamPending = false;
    private boolean slamLeftGround = false;

    public boolean isSymbioteActive() {
        return symbioteActive;
    }

    public void setSymbioteActive(boolean symbioteActive) {
        this.symbioteActive = symbioteActive;
    }

    public SymbioteAction getCurrentAction() {
        return currentAction;
    }

    public void setCurrentAction(SymbioteAction action, int ticks) {
        clearYankEntityIds();
        areaHits=0;
        catchTarget=-1;
        followUp=false;
        bufferedPower=0;
        dropping=false;
        aimId=-1;
        powerTicks=0;
        chargeStart=-1;
        java.util.Arrays.fill(velocities,net.minecraft.world.phys.Vec3.ZERO);
        buffered = SymbioteAction.NONE;
        holdDistance = 1.85;
        holdStep = net.minecraft.world.phys.Vec3.ZERO;
        grabbedEntityId=-1;
        if (action != SymbioteAction.SLAM) setSlamPending(false);
        this.currentAction = action;
        this.actionTicksRemaining = ticks;
    }

    public int getActionTicksRemaining() {
        return actionTicksRemaining;
    }

    public void releaseGrip() {
        grip.clear();
        contacts = 0;
        grabbedEntityId = -1;
        actionTicksRemaining = 10;
    }

    public void decrementActionTick() {
        if (com.symbiote.mod.CombatMotion.holding(currentAction, actionTicksRemaining, contacts)) return;
        if (actionTicksRemaining > 0) {
            actionTicksRemaining--;
            if (actionTicksRemaining == 0) {
                currentAction = SymbioteAction.NONE;
            }
        }
    }

    public int getComboStep() {
        return comboStep;
    }

    public void setComboStep(int comboStep) {
        this.comboStep = comboStep;
    }

    public int getComboWindowTicks() {
        return comboWindowTicks;
    }

    public void setComboWindowTicks(int comboWindowTicks) {
        this.comboWindowTicks = comboWindowTicks;
    }

    public void decrementComboWindow() {
        if (comboWindowTicks > 0) {
            comboWindowTicks--;
            if (comboWindowTicks == 0) {
                comboStep = 0;
            }
        }
    }

    public int getGrabbedEntityId() {
        return grabbedEntityId;
    }

    public void setGrabbedEntityId(int grabbedEntityId) {
        this.grabbedEntityId = grabbedEntityId;
    }

    public List<Integer> getYankEntityIds() {
        return yankEntityIds;
    }

    public void clearYankEntityIds() {
        animate(0,0,-1);
        grip.clear();
        contacts=0;
        this.yankEntityIds.clear();
    }

    public boolean isSlamPending() {
        return slamPending;
    }

    public void setSlamPending(boolean slamPending) {
        this.slamPending = slamPending;
        ticksAirborne=0;
        if (!slamPending) {
            this.slamLeftGround = false;
        }
    }

    public boolean isSlamLeftGround() {
        return slamLeftGround;
    }

    public void setSlamLeftGround(boolean slamLeftGround) {
        this.slamLeftGround = slamLeftGround;
    }

    public void copyFrom(SymbioteData other) {
        this.symbioteActive = other.symbioteActive;
    }

    public void saveNBT(CompoundTag tag) {
        tag.putBoolean("SymbioteActive", symbioteActive);
    }

    public void loadNBT(CompoundTag tag) {
        this.symbioteActive = tag.getBoolean("SymbioteActive");
    }
}
