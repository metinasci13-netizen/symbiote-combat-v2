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
