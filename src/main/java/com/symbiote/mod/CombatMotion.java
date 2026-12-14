package com.symbiote.mod;

import com.symbiote.mod.capability.SymbioteAction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class CombatMotion {
    private CombatMotion() {}
    public static final double RANGE = 3.6;
    public static float ease(float start, float end, float t) {
        float u = Mth.clamp((t-start)/(end-start), 0f, 1f);
        return u*u*(3-2*u);
    }
    public static float pulse(float a,float b,float c,float d,float t) {
        return ease(a,b,t)*(1-ease(c,d,t));
    }
    public static float phase(float t, int slot, boolean multi) {
        return multi ? t + (.05f-.05f*slot)*pulse(0,.18f,.73f,.99f,t) : t;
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
    public static Vec3 curve(Vec3 start, Vec3 end, Vec3 side, int slot, double f) {
        double arch = Math.sin(Math.PI*f);
        return start.lerp(end,f).add(side.scale(arch*(slot==2?0:slot==0?.27:-.27)))
            .add(0,arch*(slot==2?.56:-.15*Math.cos(f*Math.PI)),0);
    }
}
