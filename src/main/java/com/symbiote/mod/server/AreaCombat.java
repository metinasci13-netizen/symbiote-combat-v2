package com.symbiote.mod.server;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.capability.SymbioteData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.symbiote.mod.CombatMotion.aim;

/** Resolve each victim once on the outward half of the existing visual envelope. */
final class AreaCombat {
    private AreaCombat(){}

    static double envelope(int elapsed,int duration){
        double fraction=(double)elapsed/duration;
        if(fraction<=.24 || elapsed>Math.ceil(.60*duration))return 0;
        return Math.sin(Math.PI*Math.min(.5,(fraction-.24)/.72));
    }

    private static boolean alreadyHit(SymbioteData d,int id){
        for(int i=0;i<d.areaHits;i++)if(d.areaVictims[i]==id)return true;
        return false;
    }

    static void tick(ServerPlayer p,SymbioteData d,int elapsed){
        boolean strike=d.getCurrentAction()==SymbioteAction.STRIKE;
        double k=envelope(elapsed,d.getCurrentAction().durationTicks);
        if(k<=0 || d.areaHits>=d.areaVictims.length)return;
        Vec3 origin=aim(p,1),forward=p.getLookAngle();
        Vec3 end=origin.add(forward.scale(3.35*k));
        double reach=3.55*k, thickness=.16+.58*k;
        AABB bounds=strike?new AABB(origin,end).inflate(thickness):p.getBoundingBox().inflate(reach,2.15,reach);
        if(elapsed==(strike?6:7)){
            p.serverLevel().playSound(null,p.blockPosition(),strike?SoundEvents.TRIDENT_THROW:SoundEvents.WARDEN_ROAR,
                SoundSource.PLAYERS,.87f,strike?.86f:1.34f);
        }
        for(LivingEntity e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,bounds)){
            if(e==p || alreadyHit(d,e.getId()))continue;
            Vec3 offset=e.getBoundingBox().getCenter().subtract(origin);
            Vec3 outward=offset.multiply(1,0,1);
            if(strike){
                AABB hit=e.getBoundingBox().inflate(thickness);
                if(offset.dot(forward)<0 || (!hit.contains(origin)&&hit.clip(origin,end).isEmpty()))continue;
            }else if(outward.length()>reach+e.getBbWidth()*.5 || Math.abs(offset.y)>2.1)continue;
            if(!CombatController.valid(p,e)||!CombatController.clear(p,origin,e.getBoundingBox().getCenter()))continue;
            d.areaVictims[d.areaHits++]=e.getId();
            if(e.hurt(p.damageSources().playerAttack(p),strike?12:15)){
                Vec3 impulse=strike?forward.scale(1.25):outward.normalize().scale(1.42);
                if(!strike||!CombatController.queueCatch(p,d,e))e.push(impulse.x,strike?.56:.72,impulse.z);
                e.hurtMarked=true;
                p.serverLevel().sendParticles(ParticleTypes.SQUID_INK,e.getX(),e.getY()+.9,e.getZ(),9,.22,.25,.22,.06);
            }
            if(d.areaHits==d.areaVictims.length)break;
        }
    }
}
