package com.symbiote.mod.client.render;

import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.client.ClientSymbioteState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtils;

public class SymbioteAnimatable implements GeoAnimatable {
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.symbiote.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.symbiote.walk");
    private static final RawAnimation ANIM_SURGE = RawAnimation.begin().thenPlayAndHold("animation.symbiote.surge");
    private static final RawAnimation ANIM_COMBO_1 = RawAnimation.begin().thenPlayAndHold("animation.symbiote.combo_1");
    private static final RawAnimation ANIM_COMBO_2 = RawAnimation.begin().thenPlayAndHold("animation.symbiote.combo_2");
    private static final RawAnimation ANIM_COMBO_3 = RawAnimation.begin().thenPlayAndHold("animation.symbiote.combo_3");
    private static final RawAnimation ANIM_PUNCH_HEAVY = RawAnimation.begin().thenPlayAndHold("animation.symbiote.punch_heavy");
    private static final RawAnimation ANIM_STRIKE = RawAnimation.begin().thenPlayAndHold("animation.symbiote.strike");
    private static final RawAnimation ANIM_GRAB = RawAnimation.begin().thenPlayAndHold("animation.symbiote.grab");
    private static final RawAnimation ANIM_SLAM = RawAnimation.begin().thenPlayAndHold("animation.symbiote.slam");
    private static final RawAnimation ANIM_YANK = RawAnimation.begin().thenPlayAndHold("animation.symbiote.yank");
    private static final RawAnimation ANIM_TEMPEST = RawAnimation.begin().thenPlayAndHold("animation.symbiote.tempest");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private boolean symbioteActive = false;
    private boolean gripPaused;
    private boolean moving = false;
    private SymbioteAction action = SymbioteAction.NONE;
    private int actionTicksRemaining = 0;
    private float headYawOffset = 0.0F;
    private float headPitch = 0.0F;
    private float animAgeTicks = 0.0F;
    private float actionVersion = 0;

    public void syncFromState(Player player, ClientSymbioteState.PlayerVisualState state) {
        gripPaused = com.symbiote.mod.CombatMotion.holding(state.action,state.actionTicksRemaining,state.contacts);
        this.symbioteActive = state.symbioteActive;
        if (this.action != state.action || state.actionTicksRemaining == state.action.durationTicks) {
            this.actionVersion++;
        }
        this.action = state.action;
        this.actionTicksRemaining = state.actionTicksRemaining;
    }

    Player owner;
    GripPose gripPose;
    public void updateFrameData(Player player, ClientSymbioteState.PlayerVisualState state, float partialTick) {
        gripPaused = com.symbiote.mod.CombatMotion.holding(state.action,state.actionTicksRemaining,state.contacts);
        this.symbioteActive = state.symbioteActive;
        this.action = state.action;
        this.actionTicksRemaining = state.actionTicksRemaining;
        owner=player;
        gripPose=GripPose.sample(state,partialTick);
        this.moving = player.walkAnimation.speed(partialTick) > 0.05F;
        this.animAgeTicks = player.tickCount + partialTick;

        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
        this.headYawOffset = Mth.wrapDegrees(headYaw - bodyYaw);
        this.headPitch = Mth.lerp(partialTick, player.xRotO, player.getXRot());
    }

    public boolean isSymbioteActive() {
        return symbioteActive;
    }

    public SymbioteAction getAction() {
        return action;
    }

    public float getActionProgress(float partialTick) {
        if (action == SymbioteAction.NONE || action.durationTicks <= 0) {
            return 0.0F;
        }
        float elapsed = (action.durationTicks - actionTicksRemaining) + (gripPaused ? 0 : partialTick);
        return Mth.clamp(elapsed / (float) action.durationTicks, 0.0F, 1.0F);
    }

    public float getHeadYawOffset() {
        return headYawOffset;
    }

    public float getHeadPitch() {
        return headPitch;
    }

    public float getAnimAgeTicks() {
        return animAgeTicks;
    }

    private int lastPlayedVersion = 0;

    private PlayState predicate(AnimationState<SymbioteAnimatable> state) {
        AnimationController<SymbioteAnimatable> ctrl = state.getController();
        if (lastPlayedVersion != (int) actionVersion) {
            lastPlayedVersion = (int) actionVersion;
            ctrl.forceAnimationReset();
        }
        switch (action) {
            case SURGE -> { return state.setAndContinue(ANIM_SURGE); }
            case COMBO_1 -> { return state.setAndContinue(ANIM_COMBO_1); }
            case COMBO_2 -> { return state.setAndContinue(ANIM_COMBO_2); }
            case COMBO_3 -> { return state.setAndContinue(ANIM_COMBO_3); }
            case PUNCH_HEAVY -> { return state.setAndContinue(ANIM_PUNCH_HEAVY); }
            case STRIKE -> { return state.setAndContinue(ANIM_STRIKE); }
            case GRAB -> { return state.setAndContinue(ANIM_GRAB); }
            case SLAM -> { return state.setAndContinue(ANIM_SLAM); }
            case YANK -> { return state.setAndContinue(ANIM_YANK); }
            case TEMPEST -> { return state.setAndContinue(ANIM_TEMPEST); }
            default -> {
                return state.setAndContinue(moving ? ANIM_WALK : ANIM_IDLE);
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SymbioteAnimatable>(this, "main_controller", 2, this::predicate) {
            @Override
            protected double adjustTick(double tick) {
                double elapsed = super.adjustTick(tick);
                // Zero speed would rewind to the first frame in GeckoLib 4.4.9.
                int hold = action == SymbioteAction.YANK
                    ? SymbioteAction.YANK.durationTicks - com.symbiote.mod.CombatMotion.GROUP_HOLD
                    : SymbioteAction.GRAB.durationTicks - com.symbiote.mod.CombatMotion.HOLD_TICKS;
                if (gripPaused && elapsed >= hold) {
                    tickOffset = tick - hold;
                    return hold;
                }
                return elapsed;
            }
        });
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object object) {
        return RenderUtils.getCurrentTick();
    }
}
