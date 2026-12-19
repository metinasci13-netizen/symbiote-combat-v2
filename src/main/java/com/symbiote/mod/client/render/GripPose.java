package com.symbiote.mod.client.render;

import com.symbiote.mod.client.ClientSymbioteState.PlayerVisualState;
import static com.symbiote.mod.CombatMotion.*;

/** V6 additive layer. Runs while the underlying carry animation is paused. */
record GripPose(float wind,float drive,float recover,float turn,float snap,boolean upper,boolean slam,boolean throwing) {
    private static float bell(float x){return (float)Math.exp(-x*x);}

    static GripPose sample(PlayerVisualState state,float partial){
        float age=(state.age+partial)*.05f;
        int mode=state.motion;
        boolean hit=mode>=1 && mode<=3 && age<.55f;
        boolean air=mode==AIR_CATCH && age<.45f;
        float wind=hit?bell((age-.056f)/.041f):0;
        float drive=hit?bell((age-.15f)/.073f):air?1-ease(0,.36f,age):0;
        float recover=hit?bell((age-.27f)/.104f):0;
        float turn=(mode==2?-1:1)*(.63f*wind-.82f*drive+.21f*recover);
        float snap=mode>=THROW && mode<=RELEASE?bell((age-.2f)/.114f):0;
        return new GripPose(wind,drive,recover,turn,snap,mode==3||air,mode==DROP,mode==THROW);
    }
}
