package com.symbiote.mod;

import com.symbiote.mod.capability.SymbioteAction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class CombatMotion {
    private CombatMotion() {}
    public static final double RANGE = 4.5;
    public static final int HOLD_TICKS = 13;
    public static boolean holding(SymbioteAction action, int ticks, int contacts) {
        return action == SymbioteAction.GRAB && ticks == HOLD_TICKS && (contacts & 1) != 0;
    }
    public static double gripDistance(double current, boolean closer) {
        return Mth.clamp(current + (closer ? -.25 : .25), 1.05, 3.85);
    }
    public static Vec3 follow(Vec3 current, Vec3 target, Vec3 previousStep) {
        Vec3 step = previousStep.scale(.32).add(target.subtract(current).scale(.36));
        return current.add(step.lengthSqr() > .49 ? step.normalize().scale(.7) : step);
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
