package com.symbiote.mod.capability;

public enum SymbioteAction {
    NONE(0),
    SURGE(22),
    COMBO_1(15),
    COMBO_2(16),
    COMBO_3(21),
    PUNCH_HEAVY(25),
    STRIKE(22),
    GRAB(38),
    SLAM(30),
    YANK(41),
    TEMPEST(29),
    PULL_CLOSER(0), PUSH_AWAY(0), CHARGE(0), CANCEL_CHARGE(0);

    public final int durationTicks;

    SymbioteAction(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    public static SymbioteAction byId(int id) {
        SymbioteAction[] vals = values();
        return (id >= 0 && id < vals.length) ? vals[id] : NONE;
    }
}
