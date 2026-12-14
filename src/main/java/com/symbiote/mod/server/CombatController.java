package com.symbiote.mod.server;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.capability.SymbioteData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import static com.symbiote.mod.CombatMotion.*;

final class CombatController {
    private CombatController() {}

    static boolean valid(ServerPlayer p, LivingEntity e) {
        return e != p && e.isAlive() && e.isAttackable() && !e.isSpectator() && !e.isInvulnerable()
            && (!(e instanceof ServerPlayer other) || (!other.isCreative() && p.canHarmPlayer(other)))
            && p.hasLineOfSight(e);
    }

    private static boolean aimed(ServerPlayer p, LivingEntity e, boolean multi) {
        Vec3 eye=p.getEyePosition(), dir=p.getLookAngle();
        Vec3 center=e.getBoundingBox().getCenter();
        return aim(p,1).distanceTo(center)<=RANGE && (multi
            ? center.subtract(eye).multiply(1,0,1).normalize().dot(dir.multiply(1,0,1).normalize())>=.32
            : e.getBoundingBox().inflate(.19).clip(eye,eye.add(dir.scale(RANGE))).isPresent());
    }

    static void launch(ServerPlayer p, SymbioteData data, boolean multi) {
        var a=multi?SymbioteAction.YANK:SymbioteAction.GRAB;
        data.setCurrentAction(a,a.durationTicks);
        Vec3 side=p.getLookAngle().cross(new Vec3(0,1,0)).normalize();
        List<LivingEntity> targets=new ArrayList<>(p.serverLevel().getEntitiesOfClass(
            LivingEntity.class,p.getBoundingBox().inflate(RANGE),e->aimed(p,e,multi)&&valid(p,e)));
        Vec3 eye=p.getEyePosition(),ray=eye.add(p.getLookAngle().scale(RANGE));
        targets.sort(Comparator.comparingDouble(e-> multi ? e.distanceToSqr(p)
            : e.getBoundingBox().inflate(.19).clip(eye,ray).map(eye::distanceToSqr).orElse(Double.MAX_VALUE)));
        targets=targets.subList(0,Math.min(multi?MAX_TARGETS:1,targets.size()));
        targets.sort(Comparator.comparingDouble((LivingEntity e)->e.position().subtract(p.position()).dot(side)).reversed());

        for(var e:targets)data.getYankEntityIds().add(e.getId());
        p.serverLevel().playSound(null,p.blockPosition(),multi?SoundEvents.WARDEN_ROAR:SoundEvents.FISHING_BOBBER_THROW,SoundSource.PLAYERS,1,.75f);
    }

    private static boolean clear(ServerPlayer p, Vec3 a, Vec3 b) {
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
            .getType()==HitResult.Type.MISS;
    }

    private static boolean touches(ServerPlayer p, LivingEntity e, int slot, float q, int count) {
        Vec3 origin=aim(p,1), side=p.getLookAngle().cross(new Vec3(0,1,0)).normalize();
        Vec3 start=origin.add(side.scale(slot==0?.36:slot==1?-.36:0)).add(0,slot==2?.95:0,0);
        Vec3 end=contact(e,origin,1);
        if(count>0)start=yankPoint(origin,end,side,slot,count,0);
        Vec3 last=start;
        double length=0;
        if(!clear(p,origin,start))return false;
        for(int k=1;k<=10;k++){
            Vec3 point=count>0 ? yankPoint(origin,end,side,slot,count,yankReach(q)*k/10.0) : curve(start,end,side,slot,reach(q)*k/10.0);
            length+=last.distanceTo(point);
            if(length>RANGE+.26 || !clear(p,last,point))return false;
            last=point;
        }
        return e.getBoundingBox().inflate(.035).contains(last);
    }

    static boolean control(ServerPlayer p, SymbioteData d, SymbioteAction input) {
        if (input == SymbioteAction.PULL_CLOSER || input == SymbioteAction.PUSH_AWAY) {
            d.holdDistance = gripDistance(d.holdDistance, input == SymbioteAction.PULL_CLOSER);
            return false;
        }
        if (input != SymbioteAction.GRAB && input != SymbioteAction.COMBO_1
                && input != SymbioteAction.PUNCH_HEAVY && input != SymbioteAction.SLAM) return false;
        if (p.level().getEntity(d.getGrabbedEntityId()) instanceof LivingEntity e && valid(p,e)
                && p.distanceToSqr(e) < 30 && input != SymbioteAction.GRAB) {
            boolean down = input == SymbioteAction.SLAM;
            boolean heavy = input == SymbioteAction.PUNCH_HEAVY;
            e.hurt(p.damageSources().playerAttack(p), heavy ? 16 : 10);
            e.setDeltaMovement(down ? new Vec3(0,-1.65,0)
                : p.getLookAngle().scale(heavy ? 2.25 : 1.55).add(0,.14,0));
            e.hurtMarked = true;
        }
        d.releaseGrip();
        return true;
    }

    // Never replace a mob's gravity or AI flags. Vanilla movement clips each step
    // against the world, so disconnects and cancelled grabs leave no persistent state.
    private static void carry(ServerPlayer p, SymbioteData d, LivingEntity e, float q) {
        Vec3 eye=p.getEyePosition(),dir=p.getLookAngle();
        double margin=.24+e.getBbWidth()*.5;
        double distance=Math.max(.75+margin,d.holdDistance);
        Vec3 center=eye.add(dir.scale(distance));
        var obstacle=p.level().clip(new ClipContext(eye,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if (obstacle.getType()!=HitResult.Type.MISS)
            center=eye.add(dir.scale(Math.max(.55,eye.distanceTo(obstacle.getLocation())-margin)));
        Vec3 desired=center.add(0,-e.getBbHeight()*.5,0);
        Vec3 goal=d.liftOrigins[0].lerp(desired,ease(.53f,.66f,q));
        Vec3 step=follow(e.position(),goal,d.holdStep).subtract(e.position());
        d.holdStep=step;
        if (e instanceof ServerPlayer) {
            e.setDeltaMovement(step);
        } else {
            e.move(net.minecraft.world.entity.MoverType.SELF,step);
            e.setDeltaMovement(Vec3.ZERO);
        }
        e.fallDistance=0;
        e.hurtMarked=true;
    }

    static boolean tick(ServerPlayer p, SymbioteData d) {
        var a=d.getCurrentAction();
        int elapsed=a.durationTicks-d.getActionTicksRemaining()+1;
        if(punching(a) && elapsed==Math.round(.49f*a.durationTicks))impact(p,a);
        boolean multi=a==SymbioteAction.YANK;
        if(!multi && a!=SymbioteAction.GRAB)return false;
        boolean changed=false;
        var ids=d.getYankEntityIds();
        for(int i=0;i<ids.size();i++){
            int id=ids.get(i),bit=1<<i;
            if(id<0)continue;
            float q=phase((float)elapsed/a.durationTicks,i,multi);
            boolean held=(d.contacts&bit)!=0;
            if(!multi && !held && q>=.72f)continue;
            if(!(p.level().getEntity(id) instanceof LivingEntity e) || !valid(p,e)
                || !p.isAlive() || p.isSpectator() || (held && e instanceof ServerPlayer && e.isShiftKeyDown())
                || (!held && !aimed(p,e,multi) && (multi || !aimed(p,e,true))) || p.distanceToSqr(e)>30.25){
                ids.set(i,-1); d.contacts&=~bit; changed=true; continue;
            }
            if(q<(multi?.268f:.42f))continue;
            if(q>=(multi?.789f:.747f)){
                if(held){
                    if(multi) {
                        double dy=Math.min(0,d.liftOrigins[i].y-e.getY());
                        e.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,Math.max(-1.6,dy),0));
                        p.serverLevel().sendParticles(ParticleTypes.SQUID_INK,e.getX(),e.getY()+.12,e.getZ(),9,.31,.12,.31,.06);
                    }
                    e.hurt(p.damageSources().playerAttack(p),multi?16:10);
                    e.setDeltaMovement(0,multi?-.24:-1.1,0);
                    e.hurtMarked=true;
                    d.contacts&=~bit;changed=true;
                }
                continue;
            }
            if(!held && !touches(p,e,i,q,multi?ids.size():0)){
                ids.set(i,-1); d.contacts&=~bit;changed=true;continue;
            }
            if(!held){
                d.contacts|=bit;d.liftOrigins[i]=e.position();changed=true;
                if(!multi)d.setGrabbedEntityId(id);
            }
            if(!multi){
                carry(p,d,e,q);
                continue;
            }
            Vec3 origin=d.liftOrigins[i];
            float lift=yankLift(q);
            Vec3 inward=p.position().subtract(origin).multiply(1,0,1).scale(.137*lift);
            double height=2.36+.28*Math.cos(i*2)+.54*(i%2);
            Vec3 pos=origin.add(inward).add(0,height*lift,0);
            Vec3 delta=pos.subtract(e.position());
            if(delta.lengthSqr()>3.61 || !clear(p,aim(p,1),contact(e,aim(p,1),1))){
                ids.set(i,-1);d.contacts&=~bit;changed=true;continue;
            }
            e.move(net.minecraft.world.entity.MoverType.SELF,delta);
            e.setDeltaMovement(Vec3.ZERO);e.hurtMarked=true;e.fallDistance=0;
        }
        if(d.contacts==0)d.setGrabbedEntityId(-1);
        return changed;
    }

    private static void impact(ServerPlayer p, SymbioteAction action){
        boolean heavy=action==SymbioteAction.PUNCH_HEAVY,finish=action==SymbioteAction.COMBO_3;
        Vec3 start=aim(p,1),dir=p.getLookAngle(),end=start.add(dir.scale(punchDistance(action)));
        double radius=heavy?.53:.27;
        var box=new AABB(start,end).inflate(radius);
        for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,box,e->valid(p,e))){
            var hit=e.getBoundingBox().inflate(radius).clip(start,end);
            if(hit.isEmpty()&&!e.getBoundingBox().inflate(radius).contains(start))continue;
            if(!clear(p,start,hit.orElse(start)))continue;
            if(e.hurt(p.damageSources().playerAttack(p),heavy?16:finish?11:action==SymbioteAction.COMBO_2?7.5f:6)){
                double speed=heavy?2:finish?1.35:.45;
                e.push(dir.x*speed,finish?.72:heavy?.48:.18,dir.z*speed);e.hurtMarked=true;
                p.serverLevel().sendParticles(ParticleTypes.SQUID_INK,e.getX(),e.getY()+1,e.getZ(),12,.25,.3,.25,.08);
            }
        }
        p.serverLevel().playSound(null,p.blockPosition(),heavy?SoundEvents.GENERIC_EXPLODE:SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,.85f,heavy?.72f:1f);
    }
}
