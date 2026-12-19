package com.symbiote.mod;

import com.symbiote.mod.capability.SymbioteAction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class CombatMotion {
    private CombatMotion() {}
    public static final double GROUP_RANGE=7.0;
    public static final int GROUP_HOLD=17;
    public static int recovery(SymbioteAction a){
        return switch(a){
            case COMBO_1, COMBO_2, COMBO_3, PUNCH_HEAVY -> (int)(a.durationTicks*.36);
            case STRIKE, TEMPEST -> (int)(a.durationTicks*.33);
            case SLAM -> 7;
            default -> 5;
        };
    }
    public static boolean canQueue(SymbioteAction a,int remaining){
        if(a==SymbioteAction.GRAB || a==SymbioteAction.YANK)
            return remaining<=9;
        return remaining<=recovery(a)+8;
    }
    public static double chargedReach(int ticks) {
        return 2.85 + 3.15*Mth.clamp(ticks,0,20)/20.0;
    }
    public static Vec3 assisted(Vec3 view,Vec3 offset) {
        Vec3 toward=offset.normalize();
        // A ten degree cone, at most three degrees of correction. Never rotate the camera.
        return view.dot(toward)<.98480775 ? view : view.lerp(toward,.29).normalize();
    }
    public static boolean inFan(Vec3 look,Vec3 delta) {
        return delta.lengthSqr()<=GROUP_RANGE*GROUP_RANGE &&
            delta.multiply(1,0,1).normalize().dot(look.multiply(1,0,1).normalize())>=.08715;
    }
    public static final double RANGE = 4.5;
    public static final int HOLD_TICKS = 13;
    public static final int HIT_TICK=3, HIT_LENGTH=11;
    public static final int THROW=4, DROP=5, RELEASE=6, AIR_CATCH=7;

    public static boolean holding(SymbioteAction action, int ticks, int contacts) {
        return action == SymbioteAction.YANK ? ticks==GROUP_HOLD && contacts!=0
            : action == SymbioteAction.GRAB && ticks == HOLD_TICKS && (contacts & 1) != 0;
    }
    public static double gripDistance(double current, boolean closer) {
        return Mth.clamp(current + (closer ? -.35 : .35), .95, 5.5);
    }
    public static Vec3 follow(Vec3 current, Vec3 target, Vec3 previousStep) {
        Vec3 step = previousStep.scale(.41).add(target.subtract(current).scale(.39));
        return current.add(step.lengthSqr() > 1.21 ? step.normalize().scale(1.1) : step);
    }
    public static float ease(float start, float end, float t) {
        float u = Mth.clamp((t-start)/(end-start), 0f, 1f);
        return u*u*(3-2*u);
    }
    public static float pulse(float a,float b,float c,float d,float t) {
        return ease(a,b,t)*(1-ease(c,d,t));
    }
    public static final int MAX_TARGETS = 8;
    private static final float[] DELAYS = {.045f,.024f,.006f,.036f,.012f,.054f,.018f,.030f};
    public static float yankReach(float q) { return pulse(.112f,.268f,.815f,.948f,q); }
    public static float yankLift(float q) {
        float fall = Mth.clamp((q-.68f)/.109f,0,1);
        return ease(.342f,.51f,q)*(1-fall*fall);
    }
    public static float phase(float t, int slot, boolean multi) {
        return multi ? t - DELAYS[slot]*(1-.65f*ease(.52f,.68f,t)) : t;
    }
    public static float reach(float t) { return pulse(.265f,.42f,.747f,.85f,t); }
    public static boolean punching(SymbioteAction a) {
        return switch (a) {
            case COMBO_1, COMBO_2, COMBO_3, PUNCH_HEAVY -> true;
            default -> false;
        };
    }
    public static double punchDistance(SymbioteAction a) {
        return a == SymbioteAction.PUNCH_HEAVY ? 2.85 : a == SymbioteAction.COMBO_3 ? 2.12 : 1.85;
    }
    public static Vec3 aim(Player p, float partial) {
        return p.getEyePosition(partial).add(0,-.32,0);
    }
    public static Vec3 contact(Entity e, Vec3 from, float partial) {
        Vec3 center = e.getPosition(partial).add(0,e.getBbHeight()*.57,0);
        Vec3 v = from.subtract(center);
        double depth = Math.max(Math.abs(v.x),Math.abs(v.z));
        return center.add(v.scale(Math.min(.48, e.getBbWidth()*.46/Math.max(.001,depth))));
    }
    public static Vec3 yankPoint(Vec3 origin, Vec3 end, Vec3 side, int slot, int count, double f) {
        double sign = slot*2<count ? 1 : -1;
        Vec3 root=origin.add(side.scale(sign*.34)).add(0,.09*(slot%3),0);
        double bow=Math.sin(Math.PI*f);
        return root.lerp(end,f).add(side.scale(sign*bow*(.34+.08*Math.sin(slot))))
            .add(0,bow*(.16+.21*Math.cos(slot*2)),0);
    }
    public static Vec3 curve(Vec3 start, Vec3 end, Vec3 side, int slot, double f) {
        double arch = Math.sin(Math.PI*f);
        return start.lerp(end,f).add(side.scale(arch*(slot==2?0:slot==0?.27:-.27)))
            .add(0,arch*(slot==2?.56:-.15*Math.cos(f*Math.PI)),0);
    }
}
