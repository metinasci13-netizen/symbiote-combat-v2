package com.symbiote.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.RenderUtils;

import java.util.HashMap;
import java.util.Map;

public class SymbiotePlayerRenderer extends GeoObjectRenderer<SymbioteAnimatable> {
    private final Map<String, Matrix4f> exactBoneMatrices = new HashMap<>();

    public SymbiotePlayerRenderer() {
        this(new SymbiotePlayerModel());
    }

    private final SymbiotePlayerModel playerModel;
    private SymbiotePlayerRenderer(SymbiotePlayerModel model){
        super(model);
        playerModel=model;
    }

    public void renderSymbiotePlayer(
        PoseStack poseStack,
        SymbioteAnimatable animatable,
        MultiBufferSource bufferSource,
        float partialTick,
        int packedLight
    ) {
        this.animatable = animatable;
        this.exactBoneMatrices.clear();
        try {
            defaultRender(poseStack, animatable, bufferSource, null, null, 0, partialTick, packedLight);
        } finally {
            playerModel.restoreGripPose();
        }
    }

    @Override
    public RenderType getRenderType(
        SymbioteAnimatable animatable,
        ResourceLocation texture,
        MultiBufferSource bufferSource,
        float partialTick
    ) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public void preRender(
        PoseStack poseStack,
        SymbioteAnimatable animatable,
        BakedGeoModel model,
        MultiBufferSource bufferSource,
        VertexConsumer buffer,
        boolean isReRender,
        float partialTick,
        int packedLight,
        int packedOverlay,
        float red,
        float green,
        float blue,
        float alpha
    ) {
        this.objectRenderTranslations = new Matrix4f(poseStack.last().pose());
        scaleModelForRender(
            this.scaleWidth,
            this.scaleHeight,
            poseStack,
            animatable,
            model,
            isReRender,
            partialTick,
            packedLight,
            packedOverlay
        );
    }

    @Override
    public void renderRecursively(
        PoseStack poseStack,
        SymbioteAnimatable animatable,
        GeoBone bone,
        RenderType renderType,
        MultiBufferSource bufferSource,
        VertexConsumer buffer,
        boolean isReRender,
        float partialTick,
        int packedLight,
        int packedOverlay,
        float red,
        float green,
        float blue,
        float alpha
    ) {
        String name = bone.getName();
        if (!isReRender && (
            "torso".equals(name)
            || "right_shoulder".equals(name)
            || "left_shoulder".equals(name)
            || "right_elbow".equals(name)
            || "left_elbow".equals(name)
        )) {
            poseStack.pushPose();
            RenderUtils.prepMatrixForBone(poseStack, bone);
            Matrix4f poseState = new Matrix4f(poseStack.last().pose());
            exactBoneMatrices.put(
                name,
                RenderUtils.invertAndMultiplyMatrices(poseState, this.modelRenderTranslations)
            );
            poseStack.popPose();
        }

        super.renderRecursively(
            poseStack, animatable, bone, renderType, bufferSource, buffer,
            isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha
        );
    }

    @Override
    public void postRender(
        PoseStack poseStack,
        SymbioteAnimatable animatable,
        BakedGeoModel model,
        MultiBufferSource bufferSource,
        VertexConsumer buffer,
        boolean isReRender,
        float partialTick,
        int packedLight,
        int packedOverlay,
        float red,
        float green,
        float blue,
        float alpha
    ) {
        super.postRender(
            poseStack, animatable, model, bufferSource, buffer,
            isReRender, partialTick, packedLight, packedOverlay,
            red, green, blue, alpha
        );

        if (!isReRender) {
            SymbioteTentacleRenderer.render(
                poseStack, bufferSource, exactBoneMatrices, animatable, partialTick, packedLight
            );
        }
    }
}
