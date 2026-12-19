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

        GripPose g=animatable.gripPose;
        if(g!=null && (g.drive()+g.wind()+g.recover()+g.snap())>.0001f){
            // GeckoLib's animation processor samples the base pose before this layer.
            float w=g.wind(),d=g.drive(),s=g.snap();
            rotate("pelvis",0,.35f*g.turn(),-.13f*d);
            rotate("torso",(g.upper()?-.36f:.28f)*d-.14f*w+(g.slam()?.74f:.28f)*s,
                .76f*g.turn()+(g.throwing()?.69f*s:0),0);
            rotate("left_shoulder",.65f*w-1.26f*d,0,.42f*w-.26f*d);
            rotate("left_elbow",-.92f*w+.37f*d,0,0);
            rotate("right_shoulder",0,0,.15f*g.recover());
            CoreGeoBone hips=getAnimationProcessor().getBone("pelvis");
            if(hips!=null){
                hips.setPosZ(hips.getPosZ()-16*(.29f*d-.09f*w));
                hips.setPosY(hips.getPosY()+16*((g.upper()?.14f*d-.18f*w:-.06f*d)-s*(g.slam()?.23f:.09f)));
            }
        }
        CoreGeoBone head = getAnimationProcessor().getBone("head");
        if (head != null) {
            head.setRotY(-animatable.getHeadYawOffset() * Mth.DEG_TO_RAD-(g==null?0:.57f*g.turn()));
            head.setRotX(-animatable.getHeadPitch() * Mth.DEG_TO_RAD);
        }
    }
    // The model is shared across players. Restore even channels without a GeckoLib keyframe.
    private final CoreGeoBone[] touched=new CoreGeoBone[5];
    private final float[] saved=new float[25];
    private int used;

    void restoreGripPose(){
        while(used>0){
            CoreGeoBone bone=touched[--used];
            int i=5*used;
            bone.setRotX(saved[i]); bone.setRotY(saved[i+1]); bone.setRotZ(saved[i+2]);
            bone.setPosY(saved[i+3]); bone.setPosZ(saved[i+4]);
            touched[used]=null;
        }
    }

    private void rotate(String name,float x,float y,float z){
        CoreGeoBone bone=getAnimationProcessor().getBone(name);
        if(bone==null)return;
        int i=5*used;
        touched[used++]=bone;
        saved[i]=bone.getRotX(); saved[i+1]=bone.getRotY(); saved[i+2]=bone.getRotZ();
        saved[i+3]=bone.getPosY(); saved[i+4]=bone.getPosZ();
        bone.setRotX(bone.getRotX()+x);
        bone.setRotY(bone.getRotY()+y);
        bone.setRotZ(bone.getRotZ()+z);
    }
}
