package com.symbiote.mod.client.render;

import com.symbiote.mod.SymbioteMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public class SymbiotePlayerModel extends GeoModel<SymbioteAnimatable> {
    private static final ResourceLocation MODEL_RES =
        new ResourceLocation(SymbioteMod.MOD_ID, "geo/symbiote_player.geo.json");
    private static final ResourceLocation ANIM_RES =
        new ResourceLocation(SymbioteMod.MOD_ID, "animations/symbiote_player.animation.json");
    private static final ResourceLocation SYMBIOTE_TEX =
        new ResourceLocation(SymbioteMod.MOD_ID, "textures/entity/symbiote_player.png");
    private static final ResourceLocation HOST_TEX =
        new ResourceLocation(SymbioteMod.MOD_ID, "textures/entity/host_player.png");

    @Override
    public ResourceLocation getModelResource(SymbioteAnimatable animatable) {
        return MODEL_RES;
    }

    @Override
    public ResourceLocation getTextureResource(SymbioteAnimatable animatable) {
        return animatable.isSymbioteActive() ? SYMBIOTE_TEX : HOST_TEX;
    }

    @Override
    public ResourceLocation getAnimationResource(SymbioteAnimatable animatable) {
        return ANIM_RES;
    }

    @Override
    public void setCustomAnimations(
        SymbioteAnimatable animatable,
        long instanceId,
        AnimationState<SymbioteAnimatable> animationState
    ) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        CoreGeoBone head = getAnimationProcessor().getBone("head");
        if (head != null) {
            head.setRotY(-animatable.getHeadYawOffset() * Mth.DEG_TO_RAD);
            head.setRotX(-animatable.getHeadPitch() * Mth.DEG_TO_RAD);
        }
    }
}
