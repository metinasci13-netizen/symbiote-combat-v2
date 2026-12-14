package com.symbiote.mod.server;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.capability.SymbioteData;
import com.symbiote.mod.capability.SymbioteProvider;
import com.symbiote.mod.network.ModNetworking;
import com.symbiote.mod.network.SyncSymbiotePacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class SymbioteAbilityHandler {
    private static final UUID SPEED_MOD_UUID = UUID.fromString("92f0b5a4-4f2d-4c5c-9b11-11aa22bb3301");
    private static final UUID DAMAGE_MOD_UUID = UUID.fromString("92f0b5a4-4f2d-4c5c-9b11-11aa22bb3302");
    private static final UUID ATK_SPEED_MOD_UUID = UUID.fromString("92f0b5a4-4f2d-4c5c-9b11-11aa22bb3303");

    public static void toggleSurge(ServerPlayer player) {
        player.getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(data -> {
            boolean next = !data.isSymbioteActive();
            data.setSymbioteActive(next);
            data.setCurrentAction(SymbioteAction.SURGE, SymbioteAction.SURGE.durationTicks);
            data.setGrabbedEntityId(-1);
            data.clearYankEntityIds();

            applyAttributes(player);
            syncToTracking(player);

            ServerLevel level = player.serverLevel();
            level.playSound(null, player.blockPosition(),
                next ? SoundEvents.WARDEN_ROAR : SoundEvents.SLIME_SQUISH,
                SoundSource.PLAYERS, 0.9F, next ? 0.75F : 1.1F);
            level.sendParticles(ParticleTypes.SQUID_INK,
                player.getX(), player.getY() + 1.0, player.getZ(),
                28, 0.45, 0.65, 0.45, 0.12);

            player.displayClientMessage(
                Component.translatable(next ? "symbiotemod.message.surge_on" : "symbiotemod.message.surge_off"),
                true
            );
        });
    }

    public static void applyAttributes(ServerPlayer player) {
        player.getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(data -> {
            boolean active = data.isSymbioteActive();
            setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_MOD_UUID, "Symbiote Speed", 0.35, AttributeModifier.Operation.MULTIPLY_TOTAL, active);
            setModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE_MOD_UUID, "Symbiote Strength", 5.0, AttributeModifier.Operation.ADDITION, active);
            setModifier(player.getAttribute(Attributes.ATTACK_SPEED), ATK_SPEED_MOD_UUID, "Symbiote Agility", 0.6, AttributeModifier.Operation.ADDITION, active);
        });
    }

    private static void setModifier(
        AttributeInstance attr,
        UUID uuid,
        String name,
        double amount,
        AttributeModifier.Operation op,
        boolean add
    ) {
        if (attr == null) return;
        attr.removeModifier(uuid);
        if (add) {
            attr.addTransientModifier(new AttributeModifier(uuid, name, amount, op));
        }
    }

    public static void triggerAbility(ServerPlayer player, SymbioteAction requested) {
        player.getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(data -> {
            if (!data.isSymbioteActive() && requested != SymbioteAction.SURGE) {
                player.displayClientMessage(Component.translatable("symbiotemod.message.need_surge"), true);
                return;
            }

            if (data.getCurrentAction() == SymbioteAction.GRAB && data.contacts != 0) {
                if (CombatController.control(player,data,requested)) syncToTracking(player);
                return;
            }
            if (requested == SymbioteAction.PULL_CLOSER || requested == SymbioteAction.PUSH_AWAY) return;
            if (data.getActionTicksRemaining() > 5) {
                // Store one input during recovery instead of restarting the current strike.
                if (com.symbiote.mod.CombatMotion.punching(data.getCurrentAction())
                    && data.getActionTicksRemaining() <= 10) data.buffered = requested;
                return;
            }
            switch (requested) {
                case COMBO_1, COMBO_2, COMBO_3 -> handleComboPunch(player, data);
                case PUNCH_HEAVY -> handleHeavyPunch(player, data);
                case STRIKE -> handleStrike(player, data);
                case GRAB -> CombatController.launch(player, data, false);
                case SLAM -> handleSlamStart(player, data);
                case YANK -> CombatController.launch(player, data, true);
                case TEMPEST -> handleTempest(player, data);
                default -> {}
            }

            syncToTracking(player);
        });
    }

    private static void handleComboPunch(ServerPlayer player, SymbioteData data) {
        int nextStep = data.getComboWindowTicks() > 0 ? (data.getComboStep() % 3) + 1 : 1;
        SymbioteAction comboAction = switch (nextStep) {
            case 2 -> SymbioteAction.COMBO_2;
            case 3 -> SymbioteAction.COMBO_3;
            default -> SymbioteAction.COMBO_1;
        };

        data.setComboStep(nextStep);
        data.setComboWindowTicks(32);
        data.setCurrentAction(comboAction, comboAction.durationTicks);

    }

    private static void handleHeavyPunch(ServerPlayer player, SymbioteData data) {
        data.setCurrentAction(SymbioteAction.PUNCH_HEAVY, SymbioteAction.PUNCH_HEAVY.durationTicks);
    }

    private static void handleStrike(ServerPlayer player, SymbioteData data) {
        if (data.getActionTicksRemaining() > 4) return;
        data.setCurrentAction(SymbioteAction.STRIKE, SymbioteAction.STRIKE.durationTicks);

        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 start = player.getEyePosition();

        for (double d = 1.5; d <= 6.5; d += 1.25) {
            Vec3 pt = start.add(look.scale(d));
            level.sendParticles(ParticleTypes.SQUID_INK, pt.x, pt.y, pt.z, 6, 0.3, 0.3, 0.3, 0.06);
        }

        AABB pierceBox = new AABB(start, start.add(look.scale(6.8))).inflate(1.35);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, pierceBox, e -> e != player && e.isAlive());
        for (LivingEntity target : targets) {
            target.hurt(player.damageSources().playerAttack(player), 12.0F);
            target.push(look.x * 1.2, 0.35, look.z * 1.2);
            target.hurtMarked = true;
        }

        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 0.65F);
    }

    private static void handleSlamStart(ServerPlayer player, SymbioteData data) {
        if (data.getActionTicksRemaining() > 5) return;
        data.setCurrentAction(SymbioteAction.SLAM, SymbioteAction.SLAM.durationTicks);
        data.setSlamPending(true);
        data.setSlamLeftGround(!player.onGround());

        Vec3 horiz = player.getLookAngle().multiply(1, 0, 1);
        if (horiz.lengthSqr() > 1e-4) horiz = horiz.normalize().scale(0.45);
        player.setDeltaMovement(horiz.x, 0.88, horiz.z);
        player.hurtMarked = true;

        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    private static void handleTempest(ServerPlayer player, SymbioteData data) {
        if (data.getActionTicksRemaining() > 5) return;
        data.setCurrentAction(SymbioteAction.TEMPEST, SymbioteAction.TEMPEST.durationTicks);

        ServerLevel level = player.serverLevel();
        AABB aoe = player.getBoundingBox().inflate(6.0, 2.8, 6.0);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, aoe, e -> e != player && e.isAlive());
        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(player.position());
            Vec3 dir = away.lengthSqr() > 1e-4 ? away.multiply(1, 0, 1).normalize() : new Vec3(0, 0, 1);
            target.hurt(player.damageSources().playerAttack(player), 15.0F);
            target.push(dir.x * 1.85, 0.78, dir.z * 1.85);
            target.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 1.0, player.getZ(), 52, 2.5, 0.9, 2.5, 0.2);
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.05F, 0.62F);
    }

    public static void tickPlayer(ServerPlayer player) {
        player.getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(data -> {
            boolean stateChanged = false;
            data.decrementComboWindow();

            stateChanged = CombatController.tick(player, data);

            if (data.isSlamPending()) {
                if (!player.onGround() && ++data.ticksAirborne>80) {
                    data.setCurrentAction(SymbioteAction.NONE,0);
                    stateChanged=true;
                } else if (!player.onGround()) {
                    data.setSlamLeftGround(true);
                    if(data.getActionTicksRemaining()==18) {
                        Vec3 speed=player.getDeltaMovement();
                        player.setDeltaMovement(speed.x*.55,-1.53,speed.z*.55);
                        player.hurtMarked=true;
                    }
                } else if (data.isSlamLeftGround() || data.getActionTicksRemaining() <= 15) {
                    executeSlamImpact(player, data);
                    stateChanged = true;
                }
            }

            if (data.getActionTicksRemaining() > 0) {
                if(!data.isSlamPending() || data.getActionTicksRemaining()>15) data.decrementActionTick();
                if (data.getActionTicksRemaining() == 0) {
                    data.setGrabbedEntityId(-1);
                    data.clearYankEntityIds();
                    stateChanged = true;
                }
            }

            if (data.getActionTicksRemaining() <= 5 && data.buffered != SymbioteAction.NONE) {
                SymbioteAction pending = data.buffered;
                data.buffered = SymbioteAction.NONE;
                triggerAbility(player,pending);
                return;
            }
            if (stateChanged) {
                syncToTracking(player);
            }
        });
    }

    private static void executeSlamImpact(ServerPlayer player, SymbioteData data) {
        data.setSlamPending(false);
        data.setCurrentAction(SymbioteAction.SLAM,14);
        ServerLevel level = player.serverLevel();
        AABB aoe = player.getBoundingBox().inflate(4, 2.5, 4);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, aoe, e -> e.distanceToSqr(player)<=16 && CombatController.valid(player,e));
        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(player.position());
            Vec3 dir = away.lengthSqr() > 1e-4 ? away.multiply(1, 0, 1).normalize() : new Vec3(0, 0, 1);
            if(!target.hurt(player.damageSources().playerAttack(player), 14.0F))continue;
            target.push(dir.x * .71, .81, dir.z * .71);
            target.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 0.3, player.getZ(), 45, 2.2, 0.4, 2.2, 0.18);
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.1F, 0.65F);
    }

    public static void syncToTracking(ServerPlayer player) {
        player.getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(data -> {
            SyncSymbiotePacket pkt = new SyncSymbiotePacket(
                player.getId(),
                data.isSymbioteActive(),
                data.getCurrentAction(),
                data.getActionTicksRemaining(),
                data.getComboStep(),
                data.getGrabbedEntityId(), data.getYankEntityIds().stream().mapToInt(Integer::intValue).toArray(), data.contacts
            );
            ModNetworking.sendToTrackingAndSelf(pkt, player);
        });
    }

    public static void syncToSingle(ServerPlayer target, ServerPlayer receiver) {
        target.getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(data -> {
            SyncSymbiotePacket pkt = new SyncSymbiotePacket(
                target.getId(),
                data.isSymbioteActive(),
                data.getCurrentAction(),
                data.getActionTicksRemaining(),
                data.getComboStep(),
                data.getGrabbedEntityId(), data.getYankEntityIds().stream().mapToInt(Integer::intValue).toArray(), data.contacts
            );
            ModNetworking.sendToPlayer(pkt, receiver);
        });
    }
}
