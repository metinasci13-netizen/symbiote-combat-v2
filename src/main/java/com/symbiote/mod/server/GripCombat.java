package com.symbiote.mod.server;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.capability.SymbioteData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.symbiote.mod.CombatMotion.*;
import static com.symbiote.mod.server.CombatController.valid;

/** The occupied tendril keeps carrying its target while an independent hit is pending. */
final class GripCombat {
    private GripCombat() {}

    private static LivingEntity held(ServerPlayer player,SymbioteData data,int slot) {
        if(slot<0 || slot>=data.getYankEntityIds().size() || (data.contacts&(1<<slot))==0)return null;
        int id=data.getYankEntityIds().get(slot);
        if(!(player.level().getEntity(id) instanceof LivingEntity e) || e.distanceToSqr(player)>81
            || !valid(player,e) || e instanceof ServerPlayer && e.isShiftKeyDown())return null;
        return e;
    }

    private static int choose(ServerPlayer p,SymbioteData d) {
        if(held(p,d,d.grip.selected)!=null)return d.grip.selected;
        Vec3 eye=p.getEyePosition(),dir=p.getLookAngle();
        double best=-2;
        int chosen=-1;
        for(int i=0;i<d.getYankEntityIds().size();i++){
            LivingEntity e=held(p,d,i);
            if(e==null)continue;
            double dot=e.getBoundingBox().getCenter().subtract(eye).normalize().dot(dir);
            if(dot>best){chosen=i;best=dot;}
        }
        return chosen;
    }

    private static void cycle(ServerPlayer p,SymbioteData d){
        int from=choose(p,d),n=d.getYankEntityIds().size();
        for(int offset=1;offset<=n;offset++){
            int slot=(from+offset)%n;
            LivingEntity e=held(p,d,slot);
            if(e==null)continue;
            d.grip.selected=slot;
            p.displayClientMessage(Component.translatable("symbiotemod.message.focus",slot+1,e.getDisplayName()),true);
            highlight(p,e);
            return;
        }
    }

    private static void highlight(ServerPlayer p,LivingEntity e){
        p.serverLevel().sendParticles(p,ParticleTypes.CRIT,false,e.getX(),e.getY()+e.getBbHeight()+.16,e.getZ(),5,.14,.03,.14,.01);
    }

    private static boolean queueHit(ServerPlayer p,SymbioteData d){
        var g=d.grip;
        if(g.due>=0 || p.tickCount<g.ready){
            g.queued=true;
            return false;
        }
        g.target=choose(p,d);
        if(g.target<0)return false;
        int stage=p.tickCount+HIT_TICK>g.expires?1:g.combo%3+1;
        d.animate(stage,p.tickCount,d.getYankEntityIds().get(g.target));
        g.queued=false;
        g.due=p.tickCount+HIT_TICK;
        g.ready=p.tickCount+HIT_LENGTH;
        return true;
    }

    static boolean control(ServerPlayer p,SymbioteData d,SymbioteAction input){
        if(d.dropping)return false;
        boolean multi=d.getCurrentAction()==SymbioteAction.YANK;
        switch(input){
            case PULL_CLOSER, PUSH_AWAY -> {
                d.holdDistance=gripDistance(d.holdDistance,input==SymbioteAction.PULL_CLOSER);
                return false;
            }
            case COMBO_1 -> {return queueHit(p,d);}
            case STRIKE -> {if(multi)cycle(p,d);return false;}
            case YANK -> {if(!multi)return false;d.dropGroup();}
            case SLAM -> {
                if(multi)d.dropGroup();
                else{
                    LivingEntity e=held(p,d,0);
                    if(e!=null)launch(p,d,e,true,10);
                    d.releaseGrip();
                }
            }
            case GRAB, PUNCH_HEAVY -> {
                if(input==SymbioteAction.PUNCH_HEAVY){
                    for(int i=0;i<d.getYankEntityIds().size();i++){
                        LivingEntity e=held(p,d,i);
                        if(e!=null)launch(p,d,e,false,12);
                    }
                    p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THROW,SoundSource.PLAYERS,1,.66f);
                }
                if(multi)d.freeGroup();else d.releaseGrip();
            }
            default -> {return false;}
        }
        d.animate(input==SymbioteAction.PUNCH_HEAVY?THROW:input==SymbioteAction.GRAB?RELEASE:DROP,p.tickCount,-1);
        d.chargeStart=-1;
        return true;
    }

    static void tick(ServerPlayer p,SymbioteData d){
        var g=d.grip;
        if(d.contacts==0 || d.dropping){g.clear();return;}
        if(g.selected>=0 && p.tickCount%12==0){
            LivingEntity e=held(p,d,g.selected);
            if(e!=null)highlight(p,e);else g.selected=-1;
        }
        if(g.due>=0 && p.tickCount>=g.due){
            g.due=-1;
            LivingEntity e=held(p,d,g.target);
            if(e==null)return;
            int stage=d.motion;
            if(!e.hurt(p.damageSources().playerAttack(p),stage==3?7:stage==2?5:4))return;
            g.combo=stage;
            g.expires=p.tickCount+30;
            Vec3 look=p.getLookAngle();
            Vec3 recoil=look.scale(stage==3?.75:.44).add(0,stage==3?.56:.12,0)
                .add(look.cross(new Vec3(0,1,0)).scale(stage==2?.22:-.22));
            if(d.getCurrentAction()==SymbioteAction.GRAB)d.holdStep=recoil;
            else d.velocities[g.target]=recoil;
            impactFX(p,e,stage==3);
        }
        if(g.queued && p.tickCount>=g.ready)queueHit(p,d);
    }

    static void impactFX(ServerPlayer p,LivingEntity e,boolean heavy){
        p.serverLevel().sendParticles(ParticleTypes.CRIT,e.getX(),e.getY()+e.getBbHeight()*.55,e.getZ(),
            heavy?14:7,.19,.23,.19,.11);
        p.serverLevel().playSound(null,e.blockPosition(),heavy?SoundEvents.PLAYER_ATTACK_CRIT:SoundEvents.PLAYER_ATTACK_STRONG,
            SoundSource.PLAYERS,.9f,heavy?.66f:.91f);
    }

    static void launch(ServerPlayer p,SymbioteData d,LivingEntity e,boolean slam,float damage){
        int charge=d.chargeStart<0?0:Math.min(20,p.tickCount-d.chargeStart);
        Vec3 velocity=slam?new Vec3(0,-1.95,0):p.getLookAngle().scale(1.6+charge*.0375).add(0,.21,0);
        e.setDeltaMovement(velocity);
        e.hurtMarked=true;
        e.fallDistance=0;
        d.inFlight.removeIf(f->f.target().equals(e.getUUID()));
        if(d.inFlight.size()>=16)d.inFlight.remove(0);
        d.inFlight.add(new SymbioteData.Flight(e.getUUID(),p.tickCount+32,slam,damage,e.position()));
    }

    /** A flying target can collide with a bystander once. Ignore the other members of its own volley. */
    private static boolean collide(ServerPlayer p,SymbioteData d,LivingEntity moving,Vec3 movement){
        if(movement.lengthSqr()<.14)return false;
        Vec3 end=moving.getBoundingBox().getCenter(),start=end.subtract(movement);
        var bounds=moving.getBoundingBox().expandTowards(movement.scale(-1));
        double nearest=Double.POSITIVE_INFINITY;
        LivingEntity first=null;
        for(var other:p.serverLevel().getEntitiesOfClass(LivingEntity.class,bounds)){
            if(other==moving||other==p||!valid(p,other)||d.getYankEntityIds().contains(other.getId()))continue;
            if(d.inFlight.stream().anyMatch(f->f.target().equals(other.getUUID())))continue;
            var box=other.getBoundingBox().inflate(moving.getBbWidth()*.45,moving.getBbHeight()*.4,moving.getBbWidth()*.45);
            if(box.contains(start))continue;
            var point=box.clip(start,end);
            if(point.isEmpty() || !CombatController.clear(p,start,other.getBoundingBox().getCenter()))continue;
            double distance=point.get().distanceToSqr(start);
            if(distance<nearest){nearest=distance;first=other;}
        }
        if(first==null)return false;
        if(first.hurt(p.damageSources().playerAttack(p),7)){
            var direction=movement.normalize();
            first.push(direction.x*.82,.35,direction.z*.82);
            first.hurtMarked=true;
            impactFX(p,first,false);
        }
        moving.setDeltaMovement(moving.getDeltaMovement().scale(.24));
        moving.hurtMarked=true;
        return true;
    }

    // Flights survive recovery, but expire on a new grip, logout or dimension change.
    static void flights(ServerPlayer p,SymbioteData d){
        for(int i=d.inFlight.size()-1;i>=0;i--){
            var f=d.inFlight.get(i);
            if(p.tickCount>f.expiry() || !(p.serverLevel().getEntity(f.target()) instanceof LivingEntity e)
                || !e.isAlive() || e.distanceToSqr(p)>1024 || e.position().distanceToSqr(f.previous())>25){
                d.inFlight.remove(i);continue;
            }
            boolean landed=e.onGround() && e.getDeltaMovement().y<=0;
            boolean blocked=!f.slam() && e.horizontalCollision;
            boolean collided=!f.slam() && collide(p,d,e,e.position().subtract(f.previous()));
            if(landed||blocked||collided){
                if(valid(p,e) && e.hurt(p.damageSources().playerAttack(p),f.damage())){
                    impactFX(p,e,true);
                    if(f.slam() && landed){
                        // A low radial burst is only emitted at real ground contact.
                        for(int j=0;j<16;j++){
                            double a=j*Math.PI/8;
                            p.serverLevel().sendParticles(ParticleTypes.SQUID_INK,e.getX(),e.getY()+.08,e.getZ(),
                                0,Math.cos(a),.24,Math.sin(a),.31);
                        }
                    }
                    p.serverLevel().sendParticles(ParticleTypes.SQUID_INK,e.getX(),e.getY()+.12,e.getZ(),10,.33,.13,.33,.06);
                }
                d.inFlight.remove(i);
            }else d.inFlight.set(i,new SymbioteData.Flight(f.target(),f.expiry(),f.slam(),f.damage(),e.position()));
        }
    }
}
