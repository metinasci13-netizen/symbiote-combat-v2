package com.symbiote.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.symbiote.mod.SymbioteMod;
import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.client.ClientSymbioteState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;

/**
 * Procedural Cubic Bezier + Parallel-Transport Tentacle & 1st-Person Symbiote Arm Renderer.
 * Supports multi-strand helical braiding, muscular ribbing, shoulder-to-hand arm wraps,
 * forward tip swells, and both 3rd-person and 1st-person camera visibility.
 */
public class SymbioteTentacleRenderer {
    private static final ResourceLocation TENTACLE_TEX =
        new ResourceLocation(SymbioteMod.MOD_ID, "textures/entity/symbiote_tentacle.png");
    private static final ResourceLocation SYMBIOTE_TEX =
        new ResourceLocation(SymbioteMod.MOD_ID, "textures/entity/symbiote_player.png");

    private static final int SEGMENTS = 24;
    private static final int RADIAL = 8;

    // Reusable scratch vectors for Bezier ring extrusion (Zero GC per frame)
    private static final Vector3f PT = new Vector3f();
    private static final Vector3f TAN = new Vector3f();
    private static final Vector3f PREV_TAN = new Vector3f();
    private static final Vector3f NORMAL = new Vector3f();
    private static final Vector3f BINORMAL = new Vector3f();
    private static final Vector3f ROT_AXIS = new Vector3f();
    private static final Quaternionf ROT_QUAT = new Quaternionf();
    private static final Vector3f FALLBACK_UP = new Vector3f(0, 1, 0);
    private static final Vector3f FALLBACK_RIGHT = new Vector3f(1, 0, 0);

    private static final float[] RING_X = new float[(SEGMENTS + 1) * RADIAL];
    private static final float[] RING_Y = new float[(SEGMENTS + 1) * RADIAL];
    private static final float[] RING_Z = new float[(SEGMENTS + 1) * RADIAL];
    private static final float[] RING_NX = new float[(SEGMENTS + 1) * RADIAL];
    private static final float[] RING_NY = new float[(SEGMENTS + 1) * RADIAL];
    private static final float[] RING_NZ = new float[(SEGMENTS + 1) * RADIAL];

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    // =========================================================================
    // 3RD-PERSON WORLD / ENTITY MODEL RENDERING (Model faces -Z, baked right arm lies at +X)
    // =========================================================================

    public static void render(
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        Map<String, Matrix4f> boneMatrices,
        SymbioteAnimatable animatable,
        float partialTick,
        int packedLight
    ) {
        SymbioteAction action = animatable.getAction();
        boolean symActive = animatable.isSymbioteActive();
        if (!symActive && action == SymbioteAction.NONE) {
            return;
        }

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TENTACLE_TEX));
        Matrix4f poseMat = poseStack.last().pose();
        Matrix3f normalMat = poseStack.last().normal();

        Vector3f rShoulder = getBoneAnchor(boneMatrices, "right_shoulder", -0.375F, 1.375F, 0.0F, -0.375F, 1.375F, 0.0F);
        Vector3f lShoulder = getBoneAnchor(boneMatrices, "left_shoulder", 0.375F, 1.375F, 0.0F, 0.375F, 1.375F, 0.0F);
        Vector3f rElbow = getBoneAnchor(boneMatrices, "right_elbow", -0.375F, 1.125F, 0.0F, -0.375F, 1.125F, 0.0F);
        Vector3f lElbow = getBoneAnchor(boneMatrices, "left_elbow", 0.375F, 1.125F, 0.0F, 0.375F, 1.125F, 0.0F);
        Vector3f rForearm = getBoneAnchor(boneMatrices, "right_elbow", -0.375F, 0.94F, -0.02F, -0.375F, 0.94F, -0.02F);
        Vector3f lForearm = getBoneAnchor(boneMatrices, "left_elbow", 0.375F, 0.94F, -0.02F, 0.375F, 0.94F, -0.02F);
        Vector3f rFist = getBoneAnchor(boneMatrices, "right_elbow", -0.375F, 0.76F, -0.02F, -0.375F, 0.76F, -0.02F);
        Vector3f lFist = getBoneAnchor(boneMatrices, "left_elbow", 0.375F, 0.76F, -0.02F, 0.375F, 0.76F, -0.02F);
        Vector3f chest = getBoneAnchor(boneMatrices, "torso", 0.0F, 1.22F, -0.14F, 0.0F, 1.22F, -0.14F);
        Vector3f backUpperR = getBoneAnchor(boneMatrices, "torso", -0.16F, 1.38F, 0.14F, -0.16F, 1.38F, 0.14F);
        Vector3f backUpperL = getBoneAnchor(boneMatrices, "torso", 0.16F, 1.38F, 0.14F, 0.16F, 1.38F, 0.14F);
        Vector3f backLowerR = getBoneAnchor(boneMatrices, "torso", -0.125F, 1.09F, 0.14F, -0.125F, 1.09F, 0.14F);
        Vector3f backLowerL = getBoneAnchor(boneMatrices, "torso", 0.125F, 1.09F, 0.14F, 0.125F, 1.09F, 0.14F);

        float time = animatable.getAnimAgeTicks() * 0.05F;
        float tNorm = animatable.getActionProgress(partialTick);

        Vector3f forward = new Vector3f(0.0F, 0.0F, -1.0F);
        Vector3f rightVec = new Vector3f(-1.0F, 0.0F, 0.0F);

        OrganicLimbs limbs=new OrganicLimbs(consumer,poseMat,normalMat,packedLight,animatable.owner,false,partialTick);
        if (symActive && action!=SymbioteAction.YANK) limbs.idle(time,backUpperR,backUpperL,backLowerR,backLowerL);
        if (com.symbiote.mod.CombatMotion.punching(action) || action==SymbioteAction.GRAB || action==SymbioteAction.YANK) {
            limbs.attack(action,tNorm,rShoulder,rElbow,rFist,lShoulder,lElbow,lFist,backUpperR);
        } else if (action == SymbioteAction.STRIKE && tNorm > 0.24F) {
            float k = Mth.sin(Math.min(1.0F, (tNorm - 0.24F) / 0.72F) * Mth.PI);
            Vector3f[] origins = {rForearm, lForearm, rFist, lFist, chest, backUpperR, backUpperL};
            for (int i = 0; i < origins.length; i++) {
                float ang = (i / (float) origins.length) * Mth.TWO_PI;
                Vector3f tip = new Vector3f(Mth.cos(ang) * 0.62F * k, 1.25F + Mth.sin(ang) * 0.62F * k, -3.35F * k);
                Vector3f c1 = new Vector3f(origins[i]).lerp(tip, 0.3F).add(Mth.cos(ang) * 0.78F, Mth.sin(ang) * 0.55F, 0.0F);
                Vector3f c2 = new Vector3f(origins[i]).lerp(tip, 0.72F).add(Mth.cos(ang) * 0.25F, 0.0F, 0.0F);
                emitBraidedTentacle(
                    consumer, poseMat, normalMat, packedLight,
                    origins[i], c1, c2, tip,
                    0.105F * Math.min(1.0F, k * 1.3F), 0.014F, Math.min(1.0F, k * 1.35F),
                    0.065F, 11.0F, time * 18.0F + i * 0.9F,
                    2.2F, 0.18F, 0.55F, 0.0F,
                    2, 0.65F
                );
            }
        } else if (action == SymbioteAction.SLAM && tNorm >= 0.56F) {
            float k = Mth.sin(Math.min(1.0F, (tNorm - 0.56F) / 0.44F) * Mth.PI);
            for (int i = 0; i < 8; i++) {
                float th = (i / 8.0F) * Mth.TWO_PI + 0.2F;
                float rEnd = 2.85F * (0.68F + 0.32F * (i % 2));
                Vector3f p0 = new Vector3f(Mth.cos(th) * 0.55F, 0.0F, -0.5F + Mth.sin(th) * 0.55F);
                Vector3f p3 = new Vector3f(Mth.cos(th) * rEnd, 1.95F * k + (i % 2) * 0.55F, -0.5F + Mth.sin(th) * rEnd);
                Vector3f c1 = new Vector3f(p0).lerp(p3, 0.3F).add(0.0F, 1.05F * k, 0.0F);
                Vector3f c2 = new Vector3f(p0).lerp(p3, 0.7F).add(0.0F, 0.50F * k, 0.0F);
                emitBraidedTentacle(
                    consumer, poseMat, normalMat, packedLight,
                    p0, c1, c2, p3,
                    0.155F * k, 0.018F, Math.min(1.0F, k * 1.4F),
                    0.06F, 7.5F, time * 9.0F + i,
                    2.0F, 0.18F, 0.55F, 0.0F,
                    2, 0.70F
                );
            }
        } else if (action == SymbioteAction.TEMPEST && tNorm > 0.24F) {
            float k = Mth.sin(Math.min(1.0F, (tNorm - 0.24F) / 0.72F) * Mth.PI);
            Vector3f[] anchors = {
                backUpperR, backUpperR, rShoulder, backLowerR,
                backUpperL, backUpperL, lShoulder, backLowerL
            };
            float[] rx = {-3.2F, -2.45F, -2.85F, -2.1F, 3.2F, 2.45F, 2.85F, 2.1F};
            float[] ry = {1.55F, 2.35F, 1.25F, 0.95F, 1.55F, 2.35F, 1.25F, 0.95F};
            float[] fz = {-0.25F, 1.45F, 1.85F, 2.35F, -0.25F, 1.45F, 1.85F, 2.35F};

            for (int i = 0; i < 8; i++) {
                Vector3f anc = anchors[i];
                Vector3f tip = new Vector3f(anc).add(rx[i] * k, ry[i] * k, -fz[i] * k);
                Vector3f c1 = new Vector3f(anc).lerp(tip, 0.34F).add(Math.signum(rx[i]) * 0.45F * k, 0.65F * k, 0.0F);
                Vector3f c2 = new Vector3f(anc).lerp(tip, 0.72F).add(0.0F, 0.35F * k, -0.35F * k);
                emitBraidedTentacle(
                    consumer, poseMat, normalMat, packedLight,
                    anc, c1, c2, tip,
                    0.16F * Math.min(1.0F, k * 1.25F), 0.02F, Math.min(1.0F, k * 1.3F),
                    0.11F, 7.5F, time * 10.0F + i * 1.1F,
                    2.5F, 0.22F, 0.48F, 0.32F,
                    2, 0.80F
                );
            }
        }
    }

    // =========================================================================
    // 1ST-PERSON CAMERA RENDERING (Camera looks down -Z, +X right, +Y up)
    // =========================================================================

    public static void renderFirstPerson(
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        Player player,
        ClientSymbioteState.PlayerVisualState state,
        float partialTick,
        int packedLight,
        float swingProgress,
        float equipProgress,
        boolean renderMainArm,
        boolean renderOffArm
    ) {
        SymbioteAction action = state.action;
        boolean symActive = state.symbioteActive;
        if (!symActive && action == SymbioteAction.NONE) {
            return;
        }

        float tNorm = (action != SymbioteAction.NONE && action.durationTicks > 0)
            ? Mth.clamp(((action.durationTicks - state.actionTicksRemaining) + partialTick) / (float) action.durationTicks, 0.0F, 1.0F)
            : 0.0F;
        if(com.symbiote.mod.CombatMotion.holding(action,state.actionTicksRemaining,state.contacts)) tNorm=25/38f;
        float time = (player.tickCount + partialTick) * 0.05F;
        float mainSign = (player.getMainArm() == HumanoidArm.RIGHT) ? 1.0F : -1.0F;

        // Compute dynamic 1st-person arm transforms & capture exact camera-space anchors
        Vector3f rShoulder = new Vector3f(0.46F * mainSign, -0.44F, -0.34F);
        Vector3f rElbow = new Vector3f(0.42F * mainSign, -0.38F, -0.56F);
        Vector3f rForearm = new Vector3f(0.36F * mainSign, -0.30F, -0.74F);
        Vector3f rFist = new Vector3f(0.28F * mainSign, -0.22F, -0.92F);

        Vector3f lShoulder = new Vector3f(-0.46F * mainSign, -0.44F, -0.34F);
        Vector3f lElbow = new Vector3f(-0.42F * mainSign, -0.38F, -0.56F);
        Vector3f lForearm = new Vector3f(-0.36F * mainSign, -0.30F, -0.74F);
        Vector3f lFist = new Vector3f(-0.28F * mainSign, -0.22F, -0.92F);

        // Pose offsets for right/main arm and left/off arm clearly inside 1st-person frustum
        float rTx = 0.38F * mainSign, rTy = -0.32F - equipProgress * 0.35F, rTz = -0.68F;
        float rPitch = 64.0F, rYaw = 22.0F * mainSign, rRoll = -14.0F * mainSign;

        float lTx = -0.38F * mainSign, lTy = -0.34F, lTz = -0.68F;
        float lPitch = 64.0F, lYaw = -22.0F * mainSign, lRoll = 14.0F * mainSign;

        boolean showDualOffArm = action == SymbioteAction.COMBO_2
            || action == SymbioteAction.COMBO_3
            || action == SymbioteAction.PUNCH_HEAVY
            || action == SymbioteAction.STRIKE
            || action == SymbioteAction.SLAM
            || action == SymbioteAction.YANK
            || action == SymbioteAction.TEMPEST
            || action == SymbioteAction.SURGE;

        if (action == SymbioteAction.COMBO_1) {
            if (tNorm < 0.34F) {
                float w = smoothstep(0.0F, 0.34F, tNorm);
                rTx += 0.08F * w * mainSign;
                rTy -= 0.08F * w;
                rTz += 0.12F * w;
                rPitch -= 16.0F * w;
            } else {
                float p = smoothstep(0.34F, 0.56F, tNorm) * (1.0F - smoothstep(0.76F, 1.0F, tNorm) * 0.65F);
                rTx -= 0.22F * p * mainSign;
                rTy += 0.14F * p;
                rTz -= 0.32F * p;
                rPitch += 18.0F * p;
                rYaw += 18.0F * p * mainSign;
            }
        } else if (action == SymbioteAction.COMBO_2) {
            if (tNorm < 0.34F) {
                float w = smoothstep(0.0F, 0.34F, tNorm);
                lTx -= 0.08F * w * mainSign;
                lTy -= 0.06F * w;
                lTz += 0.10F * w;
            } else {
                float p = smoothstep(0.34F, 0.58F, tNorm) * (1.0F - smoothstep(0.78F, 1.0F, tNorm) * 0.65F);
                lTx += 0.26F * p * mainSign;
                lTy += 0.14F * p;
                lTz -= 0.32F * p;
                lPitch += 18.0F * p;
                lYaw -= 24.0F * p * mainSign;
            }
        } else if (action == SymbioteAction.COMBO_3) {
            if (tNorm < 0.36F) {
                float w = smoothstep(0.0F, 0.36F, tNorm);
                rTz += 0.12F * w;
                lTz += 0.12F * w;
                rTy -= 0.08F * w;
                lTy -= 0.08F * w;
            } else {
                float p = smoothstep(0.36F, 0.58F, tNorm) * (1.0F - smoothstep(0.78F, 1.0F, tNorm) * 0.65F);
                rTx -= 0.16F * p * mainSign;
                lTx += 0.16F * p * mainSign;
                rTy += 0.14F * p;
                lTy += 0.14F * p;
                rTz -= 0.34F * p;
                lTz -= 0.34F * p;
                rPitch += 20.0F * p;
                lPitch += 20.0F * p;
            }
        } else if (action == SymbioteAction.PUNCH_HEAVY) {
            if (tNorm < 0.36F) {
                float w = smoothstep(0.0F, 0.36F, tNorm);
                rTx += 0.10F * w * mainSign;
                rTy -= 0.10F * w;
                rTz += 0.14F * w;
                rPitch -= 20.0F * w;
            } else {
                float p = smoothstep(0.36F, 0.56F, tNorm) * (1.0F - smoothstep(0.82F, 1.0F, tNorm) * 0.68F);
                rTx -= 0.24F * p * mainSign;
                rTy += 0.16F * p;
                rTz -= 0.38F * p;
                rPitch += 22.0F * p;
                rYaw += 20.0F * p * mainSign;
                lTx += 0.06F * p * mainSign;
                lTz += 0.06F * p;
            }
        } else if (action == SymbioteAction.STRIKE) {
            float k = tNorm < 0.32F ? -smoothstep(0.0F, 0.32F, tNorm) * 0.14F
                : smoothstep(0.32F, 0.55F, tNorm) * (1.0F - smoothstep(0.76F, 1.0F, tNorm));
            rTz -= 0.28F * k;
            lTz -= 0.28F * k;
            rTy += 0.10F * k;
            lTy += 0.10F * k;
        } else if (action == SymbioteAction.GRAB) {
            float lift = com.symbiote.mod.CombatMotion.pulse(.53f,.665f,.747f,.89f,tNorm);
            float drop = 0;
            rTy += 0.26F * lift - 0.26F * drop;
            rTz -= 0.22F * com.symbiote.mod.CombatMotion.reach(tNorm);
            rPitch += 14.0F * lift - 24.0F * drop;
        } else if (action == SymbioteAction.YANK) {
            float hoist = tNorm < 0.25F ? smoothstep(0.0F, 0.25F, tNorm) * 0.15F
                : (tNorm < 0.72F ? smoothstep(0.25F, 0.52F, tNorm) : 1.0F - smoothstep(0.72F, 0.88F, tNorm) * 1.4F);
            rTy += 0.28F * hoist;
            lTy += 0.28F * hoist;
            rPitch += 24.0F * hoist;
            lPitch += 24.0F * hoist;
        } else if (action == SymbioteAction.TEMPEST) {
            float burst = tNorm < 0.28F ? -smoothstep(0.0F, 0.28F, tNorm) * 0.14F
                : smoothstep(0.28F, 0.48F, tNorm) * (1.0F - smoothstep(0.80F, 1.0F, tNorm));
            rTx += 0.18F * burst * mainSign;
            lTx -= 0.18F * burst * mainSign;
            rTz -= 0.16F * burst;
            lTz -= 0.16F * burst;
        } else if (action == SymbioteAction.SURGE) {
            float burst = Mth.sin(tNorm * Mth.PI);
            rTx += 0.14F * burst * mainSign;
            lTx -= 0.14F * burst * mainSign;
            rTy -= 0.08F * burst;
        } else if (swingProgress > 0.0F) {
            float sq = Mth.sin(swingProgress * Mth.PI);
            rTz -= 0.20F * sq;
            rTx -= 0.12F * sq * mainSign;
            rPitch += 14.0F * sq;
        }

        // Render 1st-person Symbiote 3D arms when hand(s) are empty & update exact arm anchors
        if (renderMainArm) {
            renderFirstPersonArm(
                poseStack, bufferSource, packedLight,
                player.getMainArm() == HumanoidArm.RIGHT,
                rTx, rTy, rTz, rPitch, rYaw, rRoll,
                rShoulder, rElbow, rForearm, rFist
            );
        } else {
            computeFpArmAnchors(poseStack, rTx, rTy, rTz, rPitch, rYaw, rRoll, rShoulder, rElbow, rForearm, rFist);
        }

        if (renderOffArm && showDualOffArm) {
            renderFirstPersonArm(
                poseStack, bufferSource, packedLight,
                player.getMainArm() != HumanoidArm.RIGHT,
                lTx, lTy, lTz, lPitch, lYaw, lRoll,
                lShoulder, lElbow, lForearm, lFist
            );
        } else {
            computeFpArmAnchors(poseStack, lTx, lTy, lTz, lPitch, lYaw, lRoll, lShoulder, lElbow, lForearm, lFist);
        }

        // Now render 1st-person procedural tentacles in camera space (-Z forward)
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TENTACLE_TEX));
        Matrix4f poseMat = poseStack.last().pose();
        Matrix3f normalMat = poseStack.last().normal();
        Vector3f fpAimMain = new Vector3f(-0.20F * mainSign, 0.08F, -1.0F).normalize();
        Vector3f fpAimOff = new Vector3f(0.20F * mainSign, 0.08F, -1.0F).normalize();
        Vector3f fpRight = new Vector3f(mainSign, 0.0F, 0.0F);

        OrganicLimbs limbs=new OrganicLimbs(consumer,poseMat,normalMat,packedLight,player,true,partialTick);
        if (symActive && action!=SymbioteAction.YANK) limbs.idle(time,rShoulder,lShoulder);
        if (com.symbiote.mod.CombatMotion.punching(action) || action==SymbioteAction.GRAB || action==SymbioteAction.YANK) {
            limbs.attack(action,tNorm,rShoulder,rElbow,rFist,lShoulder,lElbow,lFist,new Vector3f(0,.49f,-.4f));
        } else if (action == SymbioteAction.STRIKE && tNorm > 0.24F) {
            float k = Mth.sin(Math.min(1.0F, (tNorm - 0.24F) / 0.72F) * Mth.PI);
            for (int i = 0; i < 6; i++) {
                float ang = (i / 6.0F) * Mth.TWO_PI;
                Vector3f root = (i % 2 == 0) ? rFist : lFist;
                Vector3f tip = new Vector3f(Mth.cos(ang) * 0.42F * k, -0.05F + Mth.sin(ang) * 0.42F * k, -3.2F * k);
                Vector3f c1 = new Vector3f(root).lerp(tip, 0.35F).add(Mth.cos(ang) * 0.42F, Mth.sin(ang) * 0.32F, 0.0F);
                Vector3f c2 = new Vector3f(root).lerp(tip, 0.72F);
                emitBraidedTentacle(
                    consumer, poseMat, normalMat, packedLight,
                    root, c1, c2, tip,
                    0.095F * k, 0.014F, Math.min(1.0F, k * 1.35F),
                    0.055F, 11.0F, time * 18.0F + i,
                    2.2F, 0.18F, 0.55F, 0.0F,
                    2, 0.65F
                );
            }
        } else if (action == SymbioteAction.SLAM && tNorm >= 0.56F) {
            float k = Mth.sin(Math.min(1.0F, (tNorm - 0.56F) / 0.44F) * Mth.PI);
            for (int i = 0; i < 6; i++) {
                float lat = (i - 2.5F) * 0.45F;
                Vector3f p0 = new Vector3f(lat * 0.4F, -1.15F, -0.85F);
                Vector3f p3 = new Vector3f(lat * 1.1F, 0.65F * k - 0.35F, -2.2F - (i % 2) * 0.45F);
                Vector3f c1 = new Vector3f(p0).lerp(p3, 0.35F).add(0.0F, 0.55F * k, 0.0F);
                Vector3f c2 = new Vector3f(p0).lerp(p3, 0.72F);
                emitBraidedTentacle(
                    consumer, poseMat, normalMat, packedLight,
                    p0, c1, c2, p3,
                    0.12F * k, 0.016F, Math.min(1.0F, k * 1.4F),
                    0.055F, 7.5F, time * 9.0F + i,
                    2.0F, 0.18F, 0.55F, 0.0F,
                    1, 0.68F
                );
            }
        } else if (action == SymbioteAction.TEMPEST && tNorm > 0.24F) {
            float k = Mth.sin(Math.min(1.0F, (tNorm - 0.24F) / 0.72F) * Mth.PI);
            float[] rx = {2.0F, 1.45F, -2.0F, -1.45F, 1.15F, -1.15F};
            float[] ry = {0.35F, 0.85F, 0.35F, 0.85F, -0.25F, -0.25F};
            float[] fz = {0.95F, 1.65F, 0.95F, 1.65F, 2.15F, 2.15F};
            for (int i = 0; i < 6; i++) {
                Vector3f root = (rx[i] >= 0) ? rShoulder : lShoulder;
                Vector3f tip = new Vector3f(rx[i] * k, ry[i] * k, -fz[i] * k - 0.5F);
                Vector3f c1 = new Vector3f(root).lerp(tip, 0.35F).add(Math.signum(rx[i]) * 0.35F * k, 0.45F * k, 0.0F);
                Vector3f c2 = new Vector3f(root).lerp(tip, 0.72F).add(0.0F, 0.22F * k, -0.25F * k);
                emitBraidedTentacle(
                    consumer, poseMat, normalMat, packedLight,
                    root, c1, c2, tip,
                    0.125F * Math.min(1.0F, k * 1.25F), 0.018F, Math.min(1.0F, k * 1.3F),
                    0.085F, 7.5F, time * 10.0F + i * 1.1F,
                    2.5F, 0.20F, 0.48F, 0.28F,
                    2, 0.76F
                );
            }
        }
    }

    private static void computeFpArmAnchors(
        PoseStack poseStack,
        float tx, float ty, float tz,
        float pitchDeg, float yawDeg, float rollDeg,
        Vector3f outShoulder, Vector3f outElbow, Vector3f outForearm, Vector3f outFist
    ) {
        Matrix4f parent = new Matrix4f(poseStack.last().pose()).invert();
        poseStack.pushPose();
        poseStack.translate(tx, ty, tz);
        poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rollDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));

        Matrix4f m = parent.mul(poseStack.last().pose());
        outShoulder.set(0.0F, 0.36F, 0.0F);
        outElbow.set(0.0F, 0.08F, 0.0F);
        outForearm.set(0.0F, -0.14F, 0.0F);
        outFist.set(0.0F, -0.38F, 0.0F);
        m.transformPosition(outShoulder);
        m.transformPosition(outElbow);
        m.transformPosition(outForearm);
        m.transformPosition(outFist);
        poseStack.popPose();
    }

    private static void renderFirstPersonArm(
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        boolean isRightArm,
        float tx, float ty, float tz,
        float pitchDeg, float yawDeg, float rollDeg,
        Vector3f outShoulder, Vector3f outElbow, Vector3f outForearm, Vector3f outFist
    ) {
        poseStack.pushPose();
        poseStack.translate(tx, ty, tz);
        poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rollDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));

        Matrix4f m = poseStack.last().pose();
        Matrix3f nm = poseStack.last().normal();

        outShoulder.set(0.0F, 0.36F, 0.0F);
        outElbow.set(0.0F, 0.08F, 0.0F);
        outForearm.set(0.0F, -0.14F, 0.0F);
        outFist.set(0.0F, -0.38F, 0.0F);
        m.transformPosition(outShoulder);
        m.transformPosition(outElbow);
        m.transformPosition(outForearm);
        m.transformPosition(outFist);

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entitySolid(SYMBIOTE_TEX));
        float uBase = isRightArm ? 40.0F : 32.0F;
        float vBase = isRightArm ? 16.0F : 48.0F;

        float hw = 0.135F;
        float hh = 0.39F;
        float hd = 0.135F;

        // Top (+Y)
        emitQuadFace(vc, m, nm, packedLight,
            -hw, hh, -hd, -hw, hh, hd, hw, hh, hd, hw, hh, -hd,
            0, 1, 0, uBase + 4, vBase, 4, 4);
        // Bottom / Fist (-Y)
        emitQuadFace(vc, m, nm, packedLight,
            -hw, -hh, hd, -hw, -hh, -hd, hw, -hh, -hd, hw, -hh, hd,
            0, -1, 0, uBase + 8, vBase, 4, 4);
        // Front (-Z)
        emitQuadFace(vc, m, nm, packedLight,
            hw, hh, -hd, hw, -hh, -hd, -hw, -hh, -hd, -hw, hh, -hd,
            0, 0, -1, uBase + 4, vBase + 4, 4, 12);
        // Back (+Z)
        emitQuadFace(vc, m, nm, packedLight,
            -hw, hh, hd, -hw, -hh, hd, hw, -hh, hd, hw, hh, hd,
            0, 0, 1, uBase + 12, vBase + 4, 4, 12);
        // Outer (+X)
        emitQuadFace(vc, m, nm, packedLight,
            hw, hh, hd, hw, -hh, hd, hw, -hh, -hd, hw, hh, -hd,
            1, 0, 0, uBase + 8, vBase + 4, 4, 12);
        // Inner (-X)
        emitQuadFace(vc, m, nm, packedLight,
            -hw, hh, -hd, -hw, -hh, -hd, -hw, -hh, hd, -hw, hh, hd,
            -1, 0, 0, uBase, vBase + 4, 4, 12);

        poseStack.popPose();
    }

    private static void emitQuadFace(
        VertexConsumer vc, Matrix4f m, Matrix3f nm, int light,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float nx, float ny, float nz,
        float uPx, float vPx, float wPx, float hPx
    ) {
        float u0 = uPx / 64.0F;
        float u1 = (uPx + wPx) / 64.0F;
        float v0 = vPx / 64.0F;
        float v1 = (vPx + hPx) / 64.0F;

        vc.vertex(m, x0, y0, z0).color(255, 255, 255, 255).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
        vc.vertex(m, x1, y1, z1).color(255, 255, 255, 255).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
        vc.vertex(m, x2, y2, z2).color(255, 255, 255, 255).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
        vc.vertex(m, x3, y3, z3).color(255, 255, 255, 255).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, nx, ny, nz).endVertex();
    }

    // =========================================================================
    // SECONDARY EFFECTS FOR STRIKE, SLAM AND TEMPEST
    // =========================================================================

    private static void emitBraidedTentacle(
        VertexConsumer consumer,
        Matrix4f poseMat,
        Matrix3f normalMat,
        int packedLight,
        Vector3f p0,
        Vector3f p1,
        Vector3f p2,
        Vector3f p3,
        float baseRadius,
        float tipRadius,
        float progress,
        float waveAmp,
        float waveFreq,
        float wavePhase,
        float twistTurns,
        float ridgeAmp,
        float taperPower,
        float swellTip,
        int strands,
        float braidSpread
    ) {
        emitBezierTentacle(
            consumer, poseMat, normalMat, packedLight,
            p0, p1, p2, p3,
            baseRadius, tipRadius, progress,
            waveAmp, waveFreq, wavePhase,
            0.0F, 0.0F, 0.0F,
            ridgeAmp, taperPower, swellTip
        );
        for (int i = 0; i < strands; i++) {
            float dir = (i % 2 == 0) ? 1.0F : -1.0F;
            emitBezierTentacle(
                consumer, poseMat, normalMat, packedLight,
                p0, p1, p2, p3,
                baseRadius * 0.56F, tipRadius * 0.75F, progress,
                waveAmp, waveFreq, wavePhase,
                twistTurns * dir,
                baseRadius * braidSpread,
                (i / (float) strands) * Mth.TWO_PI + wavePhase * 0.35F,
                0.18F, taperPower, swellTip
            );
        }
    }

    private static Vector3f getBoneAnchor(
        Map<String, Matrix4f> boneMatrices,
        String boneName,
        float fx,
        float fy,
        float fz,
        float mx,
        float my,
        float mz
    ) {
        // GeckoLib 4 negates the Bedrock X coordinate when baking cubes and pivots.
        Matrix4f mat = boneMatrices.get(boneName);
        if (mat != null) {
            Vector3f v = new Vector3f(-mx, my, mz);
            mat.transformPosition(v);
            return v;
        }
        return new Vector3f(-fx, fy, fz);
    }

    private static void emitBezierTentacle(
        VertexConsumer consumer,
        Matrix4f poseMat,
        Matrix3f normalMat,
        int packedLight,
        Vector3f p0,
        Vector3f p1,
        Vector3f p2,
        Vector3f p3,
        float baseRadius,
        float tipRadius,
        float progress,
        float waveAmp,
        float waveFreq,
        float wavePhase,
        float twistTurns,
        float twistAmp,
        float twistPhase,
        float ridgeAmp,
        float taperPower,
        float swellTip
    ) {
        float prog = Mth.clamp(progress, 0.01F, 1.0F);
        for (int s = 0; s <= SEGMENTS; s++) {
            float uRaw = s / (float) SEGMENTS;
            float u = uRaw * prog;
            float omt = 1.0F - u;

            float b0 = omt * omt * omt;
            float b1 = 3.0F * omt * omt * u;
            float b2 = 3.0F * omt * u * u;
            float b3 = u * u * u;

            PT.set(
                b0 * p0.x + b1 * p1.x + b2 * p2.x + b3 * p3.x,
                b0 * p0.y + b1 * p1.y + b2 * p2.y + b3 * p3.y,
                b0 * p0.z + b1 * p1.z + b2 * p2.z + b3 * p3.z
            );

            float d0 = 3.0F * omt * omt;
            float d1 = 6.0F * omt * u;
            float d2 = 3.0F * u * u;

            TAN.set(
                d0 * (p1.x - p0.x) + d1 * (p2.x - p1.x) + d2 * (p3.x - p2.x),
                d0 * (p1.y - p0.y) + d1 * (p2.y - p1.y) + d2 * (p3.y - p2.y),
                d0 * (p1.z - p0.z) + d1 * (p2.z - p1.z) + d2 * (p3.z - p2.z)
            );
            if (TAN.lengthSquared() < 1e-7F) {
                TAN.set(p3).sub(p0);
            }
            if (TAN.lengthSquared() < 1e-7F) {
                TAN.set(0.0F, 0.0F, -1.0F);
            } else {
                TAN.normalize();
            }

            if (s == 0) {
                Vector3f ref = Math.abs(TAN.y) > 0.92F ? FALLBACK_RIGHT : FALLBACK_UP;
                BINORMAL.set(TAN).cross(ref).normalize();
                NORMAL.set(BINORMAL).cross(TAN).normalize();
            } else {
                ROT_AXIS.set(PREV_TAN).cross(TAN);
                float sinA = ROT_AXIS.length();
                if (sinA > 1e-5F) {
                    ROT_AXIS.div(sinA);
                    float angle = (float) Math.acos(Mth.clamp(PREV_TAN.dot(TAN), -1.0F, 1.0F));
                    ROT_QUAT.fromAxisAngleRad(ROT_AXIS, angle);
                    NORMAL.rotate(ROT_QUAT).normalize();
                }
                BINORMAL.set(TAN).cross(NORMAL).normalize();
            }
            PREV_TAN.set(TAN);

            float env = Mth.sin(uRaw * Mth.PI) * (0.3F + 0.7F * uRaw);
            float waveN = Mth.sin(uRaw * waveFreq - wavePhase) * waveAmp * env;
            float waveB = Mth.cos(uRaw * waveFreq * 0.85F - wavePhase * 1.25F) * waveAmp * 0.58F * env;

            float helixN = 0.0F;
            float helixB = 0.0F;
            if (twistAmp > 0.0F && twistTurns != 0.0F) {
                float hAngle = uRaw * twistTurns * Mth.TWO_PI + twistPhase;
                float hEnv = Mth.sin((float) Math.pow(uRaw, 0.7) * Mth.PI);
                helixN = Mth.cos(hAngle) * twistAmp * hEnv;
                helixB = Mth.sin(hAngle) * twistAmp * hEnv;
            }

            PT.fma(waveN + helixN, NORMAL);
            PT.fma(waveB + helixB, BINORMAL);

            float taper = (float) Math.pow(Math.max(0.001F, 1.0F - uRaw), taperPower);
            float swell = 1.0F;
            if (swellTip > 0.0F) {
                float du = (uRaw - 0.74F) / 0.18F;
                swell = 1.0F + swellTip * (float) Math.exp(-(du * du));
            }
            float pulse = 1.0F + 0.16F * Mth.sin(uRaw * 18.0F - wavePhase * 1.2F);
            float rad = Math.max(tipRadius, baseRadius * taper * pulse * swell);

            int baseIdx = s * RADIAL;
            for (int r = 0; r < RADIAL; r++) {
                float theta = (r / (float) RADIAL) * Mth.TWO_PI;
                float cosT = Mth.cos(theta);
                float sinT = Mth.sin(theta);

                float ridge = 1.0F + ridgeAmp * Mth.sin(theta * 3.0F + uRaw * 12.0F - wavePhase * 0.5F);
                float rr = rad * ridge;

                float nx = NORMAL.x * cosT + BINORMAL.x * sinT;
                float ny = NORMAL.y * cosT + BINORMAL.y * sinT;
                float nz = NORMAL.z * cosT + BINORMAL.z * sinT;

                int idx = baseIdx + r;
                RING_X[idx] = PT.x + nx * rr;
                RING_Y[idx] = PT.y + ny * rr;
                RING_Z[idx] = PT.z + nz * rr;
                RING_NX[idx] = nx;
                RING_NY[idx] = ny;
                RING_NZ[idx] = nz;
            }
        }

        // Emit QUADS to VertexConsumer (RenderType.entitySolid requires 4-vertex quads)
        for (int s = 0; s < SEGMENTS; s++) {
            int r0 = s * RADIAL;
            int r1 = (s + 1) * RADIAL;
            float v0 = s / (float) SEGMENTS;
            float v1 = (s + 1) / (float) SEGMENTS;
            for (int r = 0; r < RADIAL; r++) {
                int rn = (r + 1) % RADIAL;
                int a = r0 + r;
                int b = r0 + rn;
                int c = r1 + r;
                int d = r1 + rn;
                float u0 = r / (float) RADIAL;
                float u1 = (r + 1) / (float) RADIAL;

                emitVertex(consumer, poseMat, normalMat, packedLight, a, u0, v0);
                emitVertex(consumer, poseMat, normalMat, packedLight, b, u1, v0);
                emitVertex(consumer, poseMat, normalMat, packedLight, d, u1, v1);
                emitVertex(consumer, poseMat, normalMat, packedLight, c, u0, v1);
            }
        }
    }

    private static void emitVertex(
        VertexConsumer consumer,
        Matrix4f poseMat,
        Matrix3f normalMat,
        int packedLight,
        int idx,
        float u,
        float v
    ) {
        consumer.vertex(poseMat, RING_X[idx], RING_Y[idx], RING_Z[idx])
            .color(225, 230, 242, 255)
            .uv(u, v)
            .overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(packedLight)
            .normal(normalMat, RING_NX[idx], RING_NY[idx], RING_NZ[idx])
            .endVertex();
    }
}
