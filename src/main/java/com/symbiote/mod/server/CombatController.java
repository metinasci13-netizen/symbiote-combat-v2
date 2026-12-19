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
        return e != p && !p.isAlliedTo(e) && e.isAlive() && e.isAttackable() && !e.isSpectator() && !e.isInvulnerable()
            && (!(e instanceof ServerPlayer other) || (!other.isCreative() && p.canHarmPlayer(other)))
            && p.hasLineOfSight(e);
    }

    private static boolean aimed(ServerPlayer p, LivingEntity e, boolean multi) {
        Vec3 eye=p.getEyePosition(), dir=p.getLookAngle();
        Vec3 center=e.getBoundingBox().getCenter();
        if(multi)return inFan(dir,center.subtract(aim(p,1)));
        return aim(p,1).distanceTo(center)<=RANGE &&
            e.getBoundingBox().inflate(.19).clip(eye,eye.add(dir.scale(RANGE))).isPresent();
    }

    static void launch(ServerPlayer p, SymbioteData data, boolean multi) {
        var a=multi?SymbioteAction.YANK:SymbioteAction.GRAB;
        data.setCurrentAction(a,a.durationTicks);
        if(multi)data.holdDistance=3.65;
        Vec3 side=p.getLookAngle().cross(new Vec3(0,1,0)).normalize();
        List<LivingEntity> targets=new ArrayList<>(p.serverLevel().getEntitiesOfClass(
            LivingEntity.class,p.getBoundingBox().inflate(multi?GROUP_RANGE:RANGE),e->aimed(p,e,multi)&&valid(p,e)));
        Vec3 eye=p.getEyePosition(),ray=eye.add(p.getLookAngle().scale(RANGE));
        targets.sort(Comparator.comparingDouble(e-> multi ? e.distanceToSqr(p)
            : e.getBoundingBox().inflate(.19).clip(eye,ray).map(eye::distanceToSqr).orElse(Double.MAX_VALUE)));
        targets=targets.subList(0,Math.min(multi?MAX_TARGETS:1,targets.size()));
        targets.sort(Comparator.comparingDouble((LivingEntity e)->e.position().subtract(p.position()).multiply(1,0,1).normalize().dot(side)).reversed());

        for(var e:targets)data.getYankEntityIds().add(e.getId());
        p.serverLevel().playSound(null,p.blockPosition(),multi?SoundEvents.WARDEN_ROAR:SoundEvents.FISHING_BOBBER_THROW,SoundSource.PLAYERS,1,.75f);
    }

    // V queued before a launcher connects trades forward knockback for an air catch.
    // Target selection stays server-side. The normal contact test still gates capture.
    static boolean queueCatch(ServerPlayer p,SymbioteData d,LivingEntity e){
        if(d.buffered!=SymbioteAction.GRAB || d.catchTarget!=-1 || !e.isAlive())return false;
        Vec3 delta=e.getBoundingBox().getCenter().subtract(aim(p,1));
        if(delta.lengthSqr()>36 || delta.normalize().dot(p.getLookAngle())<.82)return false;
        d.catchTarget=e.getId();
        e.setDeltaMovement(p.getLookAngle().multiply(1,0,1).scale(.09).add(0,.54,0));
        e.hurtMarked=true;
        return true;
    }

    static void startCatch(SymbioteData d){
        int target=d.catchTarget;
        d.setCurrentAction(SymbioteAction.GRAB,SymbioteAction.GRAB.durationTicks-8);
        d.followUp=true;
        d.getYankEntityIds().add(target);
    }

    static boolean clear(ServerPlayer p, Vec3 a, Vec3 b) {
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
            .getType()==HitResult.Type.MISS;
    }

    private static boolean touches(ServerPlayer p, LivingEntity e, int slot, float q, int count,boolean followUp) {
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
            if(length>(count>0||followUp?GROUP_RANGE+.54:RANGE+.26) || !clear(p,last,point))return false;
            last=point;
        }
        return e.getBoundingBox().inflate(.035).contains(last);
    }

    static int focus(ServerPlayer p,int ticks) {
        double reach=chargedReach(ticks);
        Vec3 start=aim(p,1),view=p.getLookAngle();
        double best=.98480775;
        int id=-1;
        for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(reach),e->valid(p,e))) {
            Vec3 offset=e.position().add(0,e.getBbHeight()*.57,0).subtract(start);
            double dot=view.dot(offset.normalize());
            if(dot>best && offset.length()<=reach+.3){best=dot;id=e.getId();}
        }
        return id;
    }

    private static void steerGroup(ServerPlayer p,SymbioteData d,LivingEntity e,int slot,float q){
        double rank=0,count=Integer.bitCount(d.contacts);
        for(int i=0;i<slot;i++)if((d.contacts&(1<<i))!=0)rank++;
        double lane=rank-(count-1)*.5;
        Vec3 view=p.getLookAngle();
        Vec3 side=new Vec3(-Math.cos(Math.toRadians(p.getYRot())),0,-Math.sin(Math.toRadians(p.getYRot())));
        Vec3 formation=p.getEyePosition().add(view.scale(d.holdDistance)).add(side.scale(-lane*1.03))
            .add(0,.62+.44*(slot%2)+.11*Math.sin(p.tickCount*.16+slot*2.4)-e.getBbHeight()*.35,0);
        Vec3 goal=d.liftOrigins[slot].lerp(formation,ease(.342f,.56f,q));
        Vec3 delta=follow(e.position(),goal,d.velocities[slot]).subtract(e.position());
        if(d.dropping)delta=new Vec3(delta.x*.23,-Math.min(1.85,.42+Math.max(0,q-.66)*12),delta.z*.23);
        d.velocities[slot]=moveHeld(e,delta);
    }

    private static Vec3 moveHeld(LivingEntity e,Vec3 delta){
        Vec3 before=e.position();
        if(e instanceof ServerPlayer){
            // Let normal player collision and movement packets handle walls and floors.
            e.setDeltaMovement(delta);
        }else{
            e.move(net.minecraft.world.entity.MoverType.SELF,delta);
            e.setDeltaMovement(Vec3.ZERO);
        }
        e.fallDistance=0;
        e.hurtMarked=true;
        return e instanceof ServerPlayer?delta:e.position().subtract(before);
    }

    // Never replace a mob's gravity or AI flags. Vanilla movement clips each step
    // against the world, so disconnects and cancelled grabs leave no persistent state.
    private static void carry(ServerPlayer p, SymbioteData d, LivingEntity e, float q) {
        Vec3 eye=p.getEyePosition(),dir=p.getLookAngle();
        double margin=.24+e.getBbWidth()*.5;
        double distance=Math.max(.38+margin,d.holdDistance);
        Vec3 center=eye.add(dir.scale(distance));
        var obstacle=p.level().clip(new ClipContext(eye,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if (obstacle.getType()!=HitResult.Type.MISS)
            center=eye.add(dir.scale(Math.max(.55,eye.distanceTo(obstacle.getLocation())-margin)));
        Vec3 desired=center.add(0,-e.getBbHeight()*.5,0);
        Vec3 goal=d.liftOrigins[0].lerp(desired,ease(.48f,.635f,q));
        Vec3 step=follow(e.position(),goal,d.holdStep).subtract(e.position());
        d.holdStep=moveHeld(e,step);
    }

    static boolean tick(ServerPlayer p, SymbioteData d) {
        if(!p.isAlive()||p.isSpectator()||!d.isSymbioteActive()){
            d.inFlight.clear();
            if(d.getCurrentAction()!=SymbioteAction.NONE && d.getCurrentAction()!=SymbioteAction.SURGE){
                d.setCurrentAction(SymbioteAction.NONE,0);
                return true;
            }
            return false;
        }
        if(!d.inFlight.isEmpty())GripCombat.flights(p,d);
        var a=d.getCurrentAction();
        int elapsed=a.durationTicks-d.getActionTicksRemaining()+1;
        if(punching(a) && elapsed==Math.round(.49f*a.durationTicks))impact(p,a,d);
        if(a==SymbioteAction.STRIKE || a==SymbioteAction.TEMPEST)AreaCombat.tick(p,d,elapsed);
        boolean multi=a==SymbioteAction.YANK;
        if(!multi && a!=SymbioteAction.GRAB)return false;
        boolean changed=false;
        var ids=d.getYankEntityIds();
        for(int i=0;i<ids.size();i++){
            int id=ids.get(i),bit=1<<i;
            if(id<0)continue;
            float q=phase((float)elapsed/a.durationTicks,i,multi);
            boolean held=(d.contacts&bit)!=0;
            if(!held && q>=(multi?.789f:.72f))continue;
            if(!(p.level().getEntity(id) instanceof LivingEntity e) || !valid(p,e)
                || !p.isAlive() || p.isSpectator() || (held && e instanceof ServerPlayer && e.isShiftKeyDown())
                || (!held && !aimed(p,e,multi) && (multi || !aimed(p,e,true))) || p.distanceToSqr(e)>(multi?81:49)){
                ids.set(i,-1); d.contacts&=~bit; changed=true; continue;
            }
            if(q<(multi?.268f:.42f))continue;
            if(multi && d.dropping && !held)continue;
            if(q>=(multi?.789f:.747f)){
                if(held){
                    if(multi && d.dropping)GripCombat.launch(p,d,e,true,16);
                    d.contacts&=~bit;
                    changed=true;
                }
                continue;
            }
            if(!held && !touches(p,e,i,q,multi?ids.size():0,d.followUp)){
                ids.set(i,-1); d.contacts&=~bit;changed=true;continue;
            }
            if(!held){
                d.inFlight.removeIf(f->f.target().equals(e.getUUID()));
                d.contacts|=bit;d.liftOrigins[i]=e.position();changed=true;
                if(!multi)d.setGrabbedEntityId(id);
            }
            if(!multi){
                carry(p,d,e,q);
                continue;
            }
            if(!clear(p,aim(p,1),contact(e,aim(p,1),1))){
                ids.set(i,-1);d.contacts&=~bit;changed=true;continue;
            }
            steerGroup(p,d,e,i,q);
        }
        int previous=d.motionStart;
        GripCombat.tick(p,d);
        changed |= previous!=d.motionStart;
        if(d.contacts==0){
            d.setGrabbedEntityId(-1);
            if(!d.dropping && d.motion!=THROW && d.motion!=RELEASE && d.motion!=DROP && elapsed>=(multi?15:17) && d.getActionTicksRemaining()>7){
                d.freeGroup();
                changed=true;
            }
        }
        return changed;
    }

    private static void impact(ServerPlayer p, SymbioteAction action, SymbioteData d){
        boolean heavy=action==SymbioteAction.PUNCH_HEAVY,finish=action==SymbioteAction.COMBO_3;
        Vec3 start=aim(p,1),dir=p.getLookAngle();
        if(heavy && p.level().getEntity(d.aimId) instanceof LivingEntity focus && valid(p,focus))
            dir=assisted(dir,focus.position().add(0,focus.getBbHeight()*.57,0).subtract(start));
        Vec3 end=start.add(dir.scale(heavy?chargedReach(d.powerTicks):punchDistance(action)));
        double radius=heavy?.53:.34;
        var box=new AABB(start,end).inflate(radius);
        for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,box,e->valid(p,e))){
            var hit=e.getBoundingBox().inflate(radius).clip(start,end);
            if(hit.isEmpty()&&!e.getBoundingBox().inflate(radius).contains(start))continue;
            if(!clear(p,start,hit.orElse(start)))continue;
            if(e.hurt(p.damageSources().playerAttack(p),heavy?16:finish?11:action==SymbioteAction.COMBO_2?7.5f:6)){
                if(!(heavy||finish)||!queueCatch(p,d,e)){
                    double speed=heavy?1.17+.036*d.powerTicks:finish?1.45:.37;
                    e.push(dir.x*speed,finish?.82:heavy?.68+.011*d.powerTicks:.18,dir.z*speed);
                    e.hurtMarked=true;
                }
                p.serverLevel().sendParticles(ParticleTypes.SQUID_INK,e.getX(),e.getY()+1,e.getZ(),12,.25,.3,.25,.08);
            }
        }
        p.serverLevel().playSound(null,p.blockPosition(),heavy?SoundEvents.GENERIC_EXPLODE:SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,.85f,heavy?.72f:1f);
    }
}
