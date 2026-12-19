package com.symbiote.mod.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.client.ClientSymbioteState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.symbiote.mod.CombatMotion.*;
import static net.minecraft.util.Mth.sin;
import static net.minecraft.util.Mth.cos;

/** Render-thread scratch space. Each limb is one continuous surface on a moving spine. */
final class OrganicLimbs {
    private static final int N=36, SIDES=16;
    private static final Vector3f[] path=vectors(N+1), fiber=vectors(N+1), ring=vectors(2*SIDES), normals=vectors(2*SIDES);
    private static final float[] radius=new float[N+1], thin=new float[N+1];
    private static Vector3f[] vectors(int count){
        Vector3f[] a=new Vector3f[count];
        for(int i=0;i<count;i++)a[i]=new Vector3f();
        return a;
    }
    private final VertexConsumer out;
    private final Matrix4f pose;
    private final Matrix3f normal;
    private final int light;
    private boolean strand;
    private final Player owner;
    private final boolean first;
    private final float partial;
    private final Vector3f tangent=new Vector3f(),u=new Vector3f(),v=new Vector3f();

    OrganicLimbs(VertexConsumer out, Matrix4f pose, Matrix3f normal, int light, Player owner, boolean first, float partial){
        this.out=out;this.pose=pose;this.normal=normal;this.light=light;
        this.owner=owner;this.first=first;this.partial=partial;
    }
    private void vertex(int i,float x,float y){
        Vector3f p=ring[i],n=normals[i];
        out.vertex(pose,p.x,p.y,p.z).color(strand?255:225,strand?255:230,strand?255:242,255).uv(x,y)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(strand ? light | 0xF0 : light).normal(normal,n.x,n.y,n.z).endVertex();
    }
    private void surface(Vector3f[] line,float[] widths,int steps,int sides,float clock){
        u.set(1,0,0);
        for(int i=0;i<=steps;i++){
            tangent.set(line[Math.min(steps,i+1)]).sub(line[Math.max(0,i-1)]);
            if(tangent.lengthSquared()<1e-10f)tangent.set(0,0,-1);
            tangent.normalize();
            if(Math.abs(u.dot(tangent))>.99f)u.set(0,Math.abs(tangent.y)<.9f?1:0,Math.abs(tangent.y)<.9f?0:1);
            tangent.cross(u,v).normalize();v.cross(tangent,u).normalize();
            int base=(i%2)*SIDES,prev=SIDES-base;
            float t=(float)i/steps;
            for(int j=0;j<sides;j++){
                float a=6.2831853f*j/sides;
                Vector3f n=normals[base+j].set(u).mul(cos(a)).fma(sin(a),v);
                float relief=sides<8?1:1+.042f*sin(3*a+6*t)+.024f*cos(6*a-3*t+sin(4*t+clock));
                ring[base+j].set(line[i]).fma(widths[i]*relief,n);
            }
            if(i==0)continue;
            for(int j=0;j<sides;j++){
                int k=(j+1)%sides;
                float x=(float)j/sides,z=(float)(j+1)/sides,y=(float)(i-1)/steps;
                vertex(prev+j,x,y);vertex(prev+k,z,y);vertex(base+k,z,t);vertex(base+j,x,t);
            }
        }
    }

    private Vector3f local(Vec3 p){
        Vec3 rel=p.subtract(first?owner.getEyePosition(partial):owner.getPosition(partial));
        float yaw=first?owner.getViewYRot(partial):Mth.rotLerp(partial,owner.yBodyRotO,owner.yBodyRot);
        Vector3f r=new Vector3f((float)rel.x,(float)rel.y,(float)rel.z).rotateY((yaw-180)*Mth.DEG_TO_RAD);
        return first?r.rotateX(owner.getViewXRot(partial)*Mth.DEG_TO_RAD):r;
    }

    void idle(float time,Vector3f... roots){
        for(int k=0;k<roots.length;k++){
            float side=(k%2==0?-1:1)*(first?-1:1),h=k<2?1:-1;
            float a=time*(.88f+.132f*k)+k*2.17f+.35f*sin(time*.71f+k);
            for(int i=0;i<=N;i++){
                float f=(float)i/N,w=a-3*f;
                if(first)path[i].set(roots[k]).add(side*f*(.4f+.08f*sin(w)),f*(.17f+.14f*sin(w)),-f*.52f);
                else path[i].set(roots[k]).add(side*f*(1.32f+.22f*sin(w)+.18f*sin(5*f+a*.55f)),
                    f*(h*.53f+.3f*sin(w)+.39f*sin(4*f)),f*(1.02f-.28f*cos(w)-.2f*sin(6*f+k)));
                radius[i]=(first?.059f:.111f)*(float)Math.pow(1-f,.72)*(1+.12f*sin(10*f-a));
            }
            surface(path,radius,N,9,a);
        }
    }

    void attack(SymbioteAction action,float t,Vector3f rs,Vector3f re,Vector3f rh,
                Vector3f ls,Vector3f le,Vector3f lh,Vector3f back){
        var state=ClientSymbioteState.getOrCreate(owner.getUUID());
        boolean multi=action==SymbioteAction.YANK,punch=punching(action),heavy=action==SymbioteAction.PUNCH_HEAVY;
        float time=(owner.tickCount+partial)*.05f;
        float age=state.age+partial;
        int count=multi?state.targets.length:1;
        Vec3 center=aim(owner,partial),dir=owner.getViewVector(partial),side=dir.cross(new Vec3(0,1,0)).normalize();
        for(int k=0;k<count;k++){
            float q=phase(t,k,multi);
            if(q<.017f||q>.997f)continue;
            boolean left=multi ? (k*2>=count) ^ (first && owner.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT) : action==SymbioteAction.COMBO_2;
            Vector3f shoulder=left?ls:rs,elbow=left?le:re,hand=left?lh:rh;
            if(multi && state.targets[k]<0)continue;
            Entity e=k<state.targets.length&&state.targets[k]>=0?owner.level().getEntity(state.targets[k]):null;
            if(multi && e==null)continue;
            boolean held=(state.contacts&(1<<k))!=0 && e!=null;
            float wrap=held?(multi?pulse(.268f,.333f,.77f,.818f,q):pulse(.42f,.527f,.681f,.747f,q)):0;
            double distance=heavy?chargedReach(state.powerTicks):punch?punchDistance(action):multi?2.65:RANGE;
            if(heavy && state.aimId>=0) {
                Entity focus=owner.level().getEntity(state.aimId);
                if(focus!=null)dir=assisted(dir,focus.getPosition(partial).add(0,focus.getBbHeight()*.57,0).subtract(center));
            }
            Vec3 target=center.add(dir.scale(distance)).add(side.scale(multi?(k==0?1:k==1?-1:0):0));
            if(e!=null)target=contact(e,center,partial);
            float extend=punch?pulse(.313f,.49f,.52f,.827f,q):multi?yankReach(q):reach(q);
            if(!punch && state.motion==DROP && !multi)extend=1-ease(2,8,age);
            if(!punch && (state.motion==THROW || state.motion==RELEASE)){
                extend=1-ease(0,6.2f,age);
                Vec3 offset=target.subtract(center);
                if(offset.lengthSqr()>36)target=center.add(offset.normalize().scale(6));
            }
            if(multi){
                float sign=left?1:-1;
                if(first)sign=-sign;
                Vector3f origin=first?new Vector3f(shoulder).add(sign*.11f,.05f*(k%4),0)
                    :new Vector3f(back).add(.16f+sign*(.17f+.053f*(k%4)),.09f-.105f*(k%4),0);
                Vector3f distal=new Vector3f(origin).lerp(local(target),extend);
                tendril(origin,distal,k,sign,time,extend);
                if(wrap>0)embrace(distal,e,wrap);
                continue;
            }
            float arc=sin(extend*Mth.PI);
            Vector3f tip=local(target).add((left?1:-1)*arc*(left&&punch?.63f:.19f),
                arc*(action==SymbioteAction.COMBO_3?-.52f:.16f),0);
            Vector3f root=new Vector3f(shoulder).lerp(elbow,-.78f);
            Vector3f cap=new Vector3f(hand).lerp(elbow,-.35f);
            Vector3f end=cap.lerp(tip,extend);
            float front=pulse(.063f,.255f,.851f,.985f,q);
            float power=pulse(.16f,.29f,.81f,.94f,q);
            float clock=punch?q*16:time*4;
            // Keep 18 samples on the covered arm even when the distal portion elongates.
            for(int i=0;i<=N;i++){
                float f=i/(float)N;
                if(i<=9)path[i].set(root).lerp(elbow,i/9f);
                else if(i<=18)path[i].set(elbow).lerp(hand,(i-9)/9f);
                else {
                    float d=(i-18)/18f,b=sin(d*Mth.PI)*extend;
                    path[i].set(hand).lerp(end,d).add((left?1:-1)*b*.23f,-.15f*b*cos(d*Mth.PI),0);
                }
                float muscle=.201f+.047f*sin(f*6.28f)*sin(f*6.28f)+power*(heavy?.09f:.018f);
                float r=Mth.lerp(ease(.46f,.75f,f),muscle,(heavy?.32f:.177f)-.063f*f+.06f*wrap);
                float edge=(front-f)*(extend*13+5);
                radius[i]=r*(1+.041f*sin(13*f-clock))*(float)Math.sqrt(ease(0,.08f,f)*ease(0,1,edge));
            }
            for(int pass=0;pass<3;pass++)for(int i=1;i<N;i++)
                path[i].mul(.6f).fma(.2f,path[i-1]).fma(.2f,path[i+1]);
            if(front>0)surface(path,radius,N,SIDES,clock);
            float split=1-.64f*pulse(.23f,.38f,.76f,.925f,q);
            filaments(q,split,clock,48);
            if(punch)fan(q,clock,extend,17,heavy?1:.59f,false);
            if(punch)fist(end,(heavy?1:action==SymbioteAction.COMBO_3?.51f:.414f)*pulse(.222f,.37f,.58f,.81f,q));
            if(wrap>0)embrace(path[N],e,wrap);
        }
        if(punch || age>=HIT_LENGTH || state.motionTarget<0)return;
        boolean air=state.motion==AIR_CATCH;
        for(int slot=0;slot<state.targets.length;slot++){
            if(state.targets[slot]!=state.motionTarget || (!air && (state.contacts&(1<<slot))==0))continue;
            Entity foe=owner.level().getEntity(state.motionTarget);
            if(foe==null || !foe.isAlive())return;
            Vec3 point=contact(foe,center,partial).add(0,foe.getBbHeight()*(state.motion==3?.19:.04),0);
            shot(ls,le,lh,local(point),state.motion,age,time);
            break;
        }
    }

    // Render-thread scratch space shared by all eight distal chains.
    private static final Vector3f[] knots=vectors(13);
    private static void constrain(Vector3f point,Vector3f pivot,float length){
        point.sub(pivot);
        if(point.lengthSquared()<1e-10f)point.set(0,0,-1);
        point.normalize(length).add(pivot);
    }

    private void tendril(Vector3f root,Vector3f tip,int slot,float sign,float time,float ext){
        if(ext<.002f)return;
        float distance=root.distance(tip);
        if(distance<.001f)return;
        float length=0;
        for(int i=0;i<=12;i++){
            float f=i/12f,b=sin(Mth.PI*f)*ext,phase=3.2f*time-slot*1.9f-5*f;
            knots[i].set(root).lerp(tip,f).add(
                sign*b*(.34f+.15f*sin(phase)+.15f*cos(slot*4)),
                b*(.25f*cos(slot*2.4f)+.29f*sin(phase+.58f)+.22f*cos(f*Mth.PI)),
                -.13f*b*sin(phase));
            if(i>0)length+=knots[i].distance(knots[i-1]);
        }
        float unit=Math.min(length,distance*1.18f)/12;
        for(int pass=0;pass<4;pass++){
            knots[12].set(tip);
            for(int j=11;j>=0;j--)constrain(knots[j],knots[j+1],unit);
            knots[0].set(root);
            for(int j=1;j<=12;j++)constrain(knots[j],knots[j-1],unit);
        }
        tangent.set(tip).sub(knots[12]);
        for(int j=1;j<=12;j++){
            float f=j/12f;
            knots[j].fma(f*f*f,tangent);
        }
        float scale=ext*(.94f+.11f*cos(4*slot));
        for(int j=0;j<=N;j++){
            int k=Math.min(11,j/3);
            float t=(j-3*k)/3f,t2=t*t,t3=t2*t,f=j/(float)N;
            path[j].set(knots[k]).mul(1-2.5f*t2+1.5f*t3)
                .fma(.5f*(t+4*t2-3*t3),knots[k+1])
                .fma(.5f*(-t+2*t2-t3),knots[Math.max(0,k-1)])
                .fma(.5f*(t3-t2),knots[Math.min(12,k+2)]);
            float wave=sin(Mth.TWO_PI*f+time*4+slot);
            radius[j]=scale*(.167f-.082f*f+.046f*wave*wave);
        }
        surface(path,radius,N,10,time);
        for(int j=0;j<5;j++){
            float a=j*2.399f+slot;
            strand=j==4;
            for(int i=0;i<=18;i++){
                float f=i/18f,b=sin(Mth.PI*f);
                float r=scale*b*(.1f+.08f*sin(7*f+time*4+j)+(strand?.084f:0));
                fiber[i].set(path[2*i]).add(r*cos(a),r*sin(a),-.4f*r*cos(a*3));
                thin[i]=scale*(strand?.033f:.072f)*(.72f+.28f*b)*(1-ease(.73f,1,f));
            }
            surface(fiber,thin,18,5,a+time);
        }
        strand=false;
    }

    private void shot(Vector3f shoulder,Vector3f elbow,Vector3f hand,Vector3f goal,int stage,float ticks,float time){
        boolean air=stage==AIR_CATCH,upper=stage==3;
        float q=air?(ticks+9)/18.2f:ticks/HIT_LENGTH;
        if(q>=1)return;
        float wind=pulse(0,.115f,.15f,.27f,q);
        float ext=air?pulse(.08f,.44f,.48f,.90f,q):pulse(.08f,HIT_TICK/(float)HIT_LENGTH,.31f,.887f,q);
        float arc=sin(Mth.PI*ext);
        float size=air?ext:(upper?.94f:.69f)*pulse(.015f,.205f,.35f,.84f,q);
        float mass=pulse(0,.17f,.58f,.96f,q);
        Vector3f end=new Vector3f(hand).lerp(goal,ext).add(
            (stage==2?-.85f:.54f)*arc,upper?-.48f*arc:.125f*wind,.34f*wind);
        Vector3f root=new Vector3f(shoulder).lerp(elbow,-.55f);
        for(int i=0;i<=N;i++){
            float f=i/(float)N;
            if(i<=9)path[i].set(root).lerp(elbow,i/9f);
            else if(i<=18)path[i].set(elbow).lerp(hand,(i-9)/9f);
            else{
                float d=(i-18)/18f,b=sin(d*Mth.PI)*ext;
                path[i].set(hand).lerp(end,d).add(.17f*b,(upper?-.48f:.12f)*b,0);
            }
            radius[i]=mass*(.21f+.035f*sin(9*f-time*4)+.08f*size*f)*ease(0,.13f,f);
        }
        surface(path,radius,N,12,time);
        filaments(q,.96f-.46f*mass,time*4,32);
        fan(q,time*8,ext,9,upper?1.08f:.85f,false);
        fist(end,size,.25f*ext+(upper?.86f*sin(q*Mth.PI):0),-.4f+.83f*ext);
    }



    // Thick roots and delayed hairline tips share the arm spine.
    private void fan(float q,float clock,float ext,int branches,float weight,boolean multi){
        Vector3f axis=new Vector3f(),along=new Vector3f(path[N]).sub(path[0]);
        if(along.lengthSquared()<1e-6f)return;
        along.normalize();
        Vector3f lateral=new Vector3f(along.z,0,-along.x);
        if(lateral.lengthSquared()<1e-6f)lateral.set(1,0,0);
        lateral.normalize();
        Vector3f vertical=new Vector3f(along).cross(lateral);
        for(int j=0;j<branches;j++){
            float seed=j*2.4f,delay=(j%5)*.013f;
            boolean fine=j>=(multi?3:8);
            float w=multi?pulse(.035f,.218f,.86f,.972f,q):pulse(.03f+delay,.379f+delay,.619f+delay,.916f+delay,q);
            if(w<.005f)continue;
            strand=fine;
            float spread=weight*(.195f+.075f*sin(j*4)+.22f*sin(ext*Mth.PI)+.155f*(1-ext)*w);
            for(int i=0;i<=18;i++){
                float f=i/18f,a=seed+.19f*sin(5*f+seed+clock*.32f);
                axis.set(lateral).mul(cos(a)).fma(sin(a),vertical);
                float bow=sin(Mth.PI*f);
                float r=spread*bow*(fine?1.55f:1)+.112f*weight*f;
                fiber[i].set(path[i*2]).fma(r,axis).fma(-bow*(1-ext)*.39f*weight,along);
                if(fine)fiber[i].fma(-f*f*weight*(.26f+.16f*sin(seed+clock)),along);
                fiber[i].lerp(path[0],1-w);
                thin[i]=weight*(fine?.036f:.115f)*w*(1+.17f*sin(5*j))*(.65f+.35f*bow)*(1-f*f*f*f);
            }
            surface(fiber,thin,18,fine?5:8,clock);
        }
        strand=false;
    }

    void slam(float p,float time){
        float pack=pulse(.02f,.2f,.454f,.646f,p);
        float expand=.39f*pulse(.265f,.417f,.46f,.552f,p);
        if(pack>.003f)for(int j=0;j<(first?16:38);j++){
            float seed=j*2.4f,roll=time*2.5f,loft=1.36f*sin(j*8.64f)-.22f;
            for(int i=0;i<=18;i++){
                float f=i/18f,a=seed+roll*.45f+1.64f*sin(3.4f*f+seed*.05f)+f*1.74f+.24f*cos(roll-f*4+seed);
                float r=.39f+.27f*sin(f*Mth.PI)+f*f*(.3f+.62f*pack*(.7f+.3f*sin(j*13)))+expand*f*1.37f;
                float y=1.16f+f*loft+.46f*sin(4*f+seed+roll*.56f)+expand*f*.39f;
                float w=pack*ease(0,.22f,f);
                if(first)fiber[i].set((j%2==0?-1:1)*(.42f+Math.abs(r*cos(a))*w),y-1.62f,-.24f-.6f*f);
                else fiber[i].set((j%2==0?-.18f:.18f)*(1-w)+w*r*cos(a),Math.max(.045f,1.32f+w*(y-1.32f)),.14f*(1-w)+w*r*sin(a));
                thin[i]=(j%3==0?.045f:.142f)*pack*(.82f+.22f*cos(seed))*(1-f*f*f)*(first?.62f:1);
            }
            surface(fiber,thin,18,7,seed);
        }
        if(p<.55f)return;
        for(int j=0;j<24;j++)for(int pass=0;pass<2;pass++){
            float a=j*Mth.TWO_PI/24,seed=j*2.4f;
            boolean rise=pass==1;
            float w=rise?pulse(.579f+j%5*.006f,.719f+j%4*.009f,.766f,.994f,p):pulse(.55f,.644f,.669f,.828f,p);
            if(w<.002f)continue;
            for(int i=0;i<=16;i++){
                float f=i/16f,b=sin(f*Mth.PI);
                float angle=a+(rise?.47f*sin(f*4+seed+time*2):.12f*(2*f-1));
                float r=rise?.51f+.29f*sin(j*1.7f)+f*.84f+.43f*b*sin(seed):f*w*(2.54f+.52f*cos(j*8));
                float y=.05f+w*(rise?f*(2.88f+.91f*cos(j*2.3f)):.25f*b+f*f*(.56f+.47f*cos(seed)));
                fiber[i].set(r*cos(angle),y,r*sin(angle));
                if(first)fiber[i].add(0,-owner.getEyeHeight(),0).rotateX(owner.getViewXRot(partial)*Mth.DEG_TO_RAD);
                thin[i]=w*(rise?(j%3==0?.057f:.146f):.178f)*(1-f*f*f);
            }
            surface(fiber,thin,16,7,seed);
        }
    }

    private void filaments(float q,float split,float clock,int count){
        strand=true;
        for(int j=0;j<count;j++){
            float density = (j&1)==0 ? 1 : ease(.36f,.65f,split);
            if(density<.001f)continue;
            float seed=.5f+.5f*sin(j*45.711f);
            float growth=pulse(.017f+.044f*seed,.179f+.05f*seed,.866f+.018f*seed,.972f+.025f*seed,q);
            if(growth<.005f)continue;
            float base=6.283185f*(j+.26f*sin(j*7))/count;
            u.set(1,0,0);
            for(int i=0;i<=13;i++){
                float f=i/13f,w=(17.6f+seed*1.3f)*growth*f;
                int k=(int)w;
                tangent.set(path[k+1]).sub(path[k]);
                if(tangent.lengthSquared()<1e-10f)tangent.set(0,0,-1);
                tangent.normalize();
                if(Math.abs(u.dot(tangent))>.995f)u.set(0,Math.abs(tangent.y)<.9f?1:0,Math.abs(tangent.y)<.9f?0:1);
                tangent.cross(u,v).normalize();v.cross(tangent,u).normalize();
                float a=base+.104f*sin(.4f*w+base*3)+.048f*sin(.75f*w+base*7-clock*.24f);
                float r=Math.max(.185f+.013f*sin(.7f*w+j),Mth.lerp(w-k,radius[k],radius[k+1])+.008f);
                r*=ease(0,2.6f,w)*(.984f+.016f*split);
                fiber[i].set(path[k]).lerp(path[k+1],w-k).fma(r*cos(a),u).fma(r*sin(a),v);
                thin[i]=(.016f+.009f*seed)*split*density*ease(0,.12f,f)*(1-ease(.73f,1,f));
            }
            surface(fiber,thin,13,5,clock);
        }
        strand=false;
    }

    private void embrace(Vector3f tip,Entity e,float wrap){
        Vec3 middle=e.getPosition(partial).add(0,e.getBbHeight()*.57,0);
        Vec3 toward=aim(owner,partial).subtract(middle).multiply(1,0,1).normalize();
        Vec3 right=toward.cross(new Vec3(0,1,0));
        float scale=Math.max(.17f,e.getBbWidth()*.62f);
        float height=Math.min(1,e.getBbHeight()*.68f);
        for(int s=-1;s<=1;s+=2){
            for(int i=0;i<=20;i++){
                float f=i/20f,a=f*wrap*3.83f;
                Vec3 point=middle.add(toward.scale(scale*cos(a))).add(right.scale(s*scale*1.29f*sin(a)))
                    .add(0,height*s*.24f*sin(.71f*a),0);
                fiber[i].set(tip).lerp(local(point),ease(0,.44f,a));
                thin[i]=.124f*(1-f*f*f)*(float)Math.sqrt(wrap);
            }
            surface(fiber,thin,20,7,wrap);
        }
    }

    private float pitch,roll;
    private void fist(Vector3f end,float scale){fist(end,scale,0,0);}
    private void fist(Vector3f end,float scale,float pitch,float roll){
        this.pitch=pitch;
        this.roll=roll;
        if(scale<.002f)return;
        // Rounded palm, four overlapping knuckles, thumb and longitudinal muscle ridges.
        lobe(end,scale,0,0,0,.405f,.43f);
        for(int j=0;j<4;j++)lobe(end,scale,-.07f,(j-1.5f)*.174f,-.24f,.16f,.245f);
        lobe(end,scale,.275f,.055f,-.11f,.174f,.253f);
        for(int j=0;j<11;j++){
            float a=6.283185f*j/11;
            lobe(end,scale,.337f*cos(a),.326f*sin(a),.085f,.088f,.39f);
        }
    }
    private void lobe(Vector3f end,float scale,float x,float y,float z,float r,float depth){
        for(int i=0;i<=10;i++){
            float a=i*Mth.PI/10;
            fiber[i].set(scale*x,scale*y,scale*(z+depth*cos(a))).rotateX(pitch).rotateZ(roll).add(end);
            thin[i]=scale*r*sin(a);
        }
        surface(fiber,thin,10,10,x);
    }
}
