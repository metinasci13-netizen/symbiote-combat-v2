package com.symbiote.mod.server;

import com.symbiote.mod.capability.SymbioteData;
import com.symbiote.mod.capability.SymbioteAction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;
import java.util.UUID;

@GameTestHolder("symbiotemod")
@PrefixGameTestTemplate(false)
public final class CombatTests {
    private static ServerPlayer player(GameTestHelper h) {
        // Forge may place the template below the superflat surface. Clear the volume
        // explicitly so the result is independent of the generator and earlier runs.
        for(int x=1;x<16;x++)for(int z=1;z<16;z++)for(int y=1;y<=8;y++)
            h.setBlock(x,y,z,Blocks.AIR);
        ServerPlayer p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"SymTester"));
        Vec3 start=h.absoluteVec(new Vec3(8.5,1,5.5));
        p.moveTo(start.x,start.y,start.z,0,0);
        h.assertTrue(p.isAlive() && !p.isSpectator(),"bad fake player health "+p.getHealth()+" or spectator "+p.isSpectator());
        return p;
    }
    private static void tick(ServerPlayer p,SymbioteData d,int count) {
        for(int i=0;i<count;i++){
            p.tickCount++;
            CombatController.tick(p,d);
            d.decrementActionTick();
        }
    }
    @GameTest(template="arena")
    public static void eightInFront(GameTestHelper h) {
        ServerPlayer p=player(h);
        SymbioteData d=new SymbioteData();
        d.setSymbioteActive(true);
        for(int i=0;i<9;i++)h.spawnWithNoFreeWill(EntityType.COW,4+i,1,8+i%2);
        var rear=h.spawnWithNoFreeWill(EntityType.COW,8,1,3);
        CombatController.launch(p,d,true);
        h.assertTrue(d.getYankEntityIds().size()==8,"expected 8 visible targets");
        h.assertTrue(!d.getYankEntityIds().contains(rear.getId()),"target behind player");
        tick(p,d,11);
        h.assertTrue(d.contacts==0,"premature contact");
        h.assertTrue(d.getYankEntityIds().get(0)>=0,"lost before extension "+d.getYankEntityIds());
        for(int slot=0;slot<8;slot++){
            var e=p.level().getEntity(d.getYankEntityIds().get(slot));
            var a=com.symbiote.mod.CombatMotion.aim(p,1);
            var b=com.symbiote.mod.CombatMotion.contact(e,a,1);
            var side=p.getLookAngle().cross(new Vec3(0,1,0)).normalize();
            Vec3 last=a;
            double distance=0;
            for(int k=0;k<=10;k++){
                var point=com.symbiote.mod.CombatMotion.yankPoint(a,b,side,slot,8,k/10.);
                h.assertTrue(CombatController.clear(p,last,point),"blocked "+slot+" at "+k+" "+last+" to "+point+" bbox "+e.getBoundingBox()+" block "+p.level().getBlockState(net.minecraft.core.BlockPos.containing(point)));
                distance+=last.distanceTo(point);
                last=point;
            }
            h.assertTrue(distance<8 && e.getBoundingBox().inflate(.035).contains(last),"miss "+slot+" "+distance+" "+last+" "+e.getBoundingBox());
        }
        tick(p,d,4);
        h.assertTrue(d.contacts==255,"contact failed "+d.contacts+" targets "+d.getYankEntityIds());
        tick(p,d,14);
        h.assertTrue(d.contacts==255,"expected eight grips, got mask "+d.contacts);
        h.assertTrue(d.getActionTicksRemaining()==17,"hold lost");
        h.assertTrue(GripCombat.control(p,d,SymbioteAction.COMBO_1),"swing start must sync");
        h.assertTrue(d.motion==1 && d.motionTarget==d.getYankEntityIds().get(d.grip.target)
            && d.grip.due-d.motionStart==3,"wrong swing timing or target");
        tick(p,d,4);
        h.assertTrue(d.grip.combo==1&&d.contacts==255,"multi hit released a hold");
        GripCombat.control(p,d,SymbioteAction.GRAB);
        h.assertTrue(d.contacts==0&&d.inFlight.isEmpty(),"release left active grips");
        h.succeed();
    }

    private static SymbioteData active(){
        SymbioteData d=new SymbioteData();
        d.setSymbioteActive(true);
        return d;
    }

    @GameTest(template="arena")
    public static void impactOnlyOnLanding(GameTestHelper h){
        var p=player(h);
        var d=active();
        var e=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,5,8);
        float hp=e.getHealth();
        GripCombat.launch(p,d,e,true,10);
        GripCombat.flights(p,d);
        h.assertTrue(e.getHealth()==hp,"slam hit in midair");
        h.runAfterDelay(8,()->{
            GripCombat.flights(p,d);
            h.assertTrue(e.onGround() && e.getHealth()<hp && d.inFlight.isEmpty(),"no floor impact");
            h.succeed();
        });
    }

    @GameTest(template="arena")
    public static void wideAndBlocked(GameTestHelper h){
        var p=player(h);
        var d=active();
        var side=h.spawnWithNoFreeWill(EntityType.COW,2,1,6);
        var far=h.spawnWithNoFreeWill(EntityType.COW,8,1,12);
        var hidden=h.spawnWithNoFreeWill(EntityType.COW,11,1,8);
        for(int j=1;j<=4;j++)h.setBlock(10,j,7,Blocks.STONE);
        CombatController.launch(p,d,true);
        h.assertTrue(d.getYankEntityIds().contains(side.getId()),"side not selected");
        h.assertTrue(!d.getYankEntityIds().contains(far.getId()),"target outside sphere");
        h.assertTrue(!d.getYankEntityIds().contains(hidden.getId()),"grab through wall");
        tick(p,d,26);
        h.assertTrue(d.contacts==1,"side not held");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void launchAndRegrab(GameTestHelper h){
        var p=player(h);
        var d=active();
        var e=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,10);
        d.setCurrentAction(SymbioteAction.PUNCH_HEAVY,25);
        d.powerTicks=20;
        d.buffered=SymbioteAction.GRAB;
        tick(p,d,12);
        h.assertTrue(d.catchTarget==e.getId(),"no launch candidate");
        CombatController.startCatch(d);
        for(int i=1;i<=20;i++){
            int age=i;
            h.runAfterDelay(age,()->{
                tick(p,d,1);
                if(age<8)h.assertTrue(d.contacts==0,"early air catch");
                if(age==20){
                    h.assertTrue(d.contacts==1 && d.getGrabbedEntityId()==e.getId(),"lost airborne target");
                    h.succeed();
                }
            });
        }
    }

    @GameTest(template="arena")
    public static void throwIntoAnotherTarget(GameTestHelper h){
        var p=player(h);
        var d=active();
        var e=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,7);
        var other=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,11);
        float hp=other.getHealth();
        GripCombat.launch(p,d,e,false,12);
        for(int i=1;i<=8;i++)h.runAfterDelay(i,()->tick(p,d,1));
        h.runAfterDelay(9,()->{
            h.assertTrue(other.getHealth()<hp && d.inFlight.isEmpty(),"no thrown collision "+other.getHealth());
            h.succeed();
        });
    }

    @GameTest(template="arena")
    public static void cancelBeforeContact(GameTestHelper h){
        var p=player(h);
        var d=active();
        var e=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,8);
        CombatController.launch(p,d,false);
        tick(p,d,25);
        float hp=e.getHealth();
        GripCombat.control(p,d,SymbioteAction.COMBO_1);
        GripCombat.control(p,d,SymbioteAction.GRAB);
        tick(p,d,5);
        h.assertTrue(d.contacts==0 && d.grip.due<0 && e.getHealth()==hp,"delayed hit after release");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void shortChargeMisses(GameTestHelper h){
        var p=player(h);
        var d=active();
        var e=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,10);
        float hp=e.getHealth();
        d.setCurrentAction(SymbioteAction.PUNCH_HEAVY,25);
        tick(p,d,25);
        h.assertTrue(e.getHealth()==hp,"short R connected outside reach");
        d.setCurrentAction(SymbioteAction.PUNCH_HEAVY,25);
        d.powerTicks=20;
        tick(p,d,11);
        h.assertTrue(e.getHealth()==hp,"early charged R");
        tick(p,d,1);
        h.assertTrue(e.getHealth()<hp,"charged R failed");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void repeatedHitsAndDrop(GameTestHelper h){
        var p=player(h);
        var d=active();
        var e=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,9);
        var other=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,1,9);
        CombatController.launch(p,d,true);
        tick(p,d,28);
        h.assertTrue(d.contacts==3,"lost one target");
        GripCombat.control(p,d,SymbioteAction.STRIKE);
        int id=d.getYankEntityIds().get(d.grip.selected);
        var target=id==e.getId()?e:other;
        var standby=id==e.getId()?other:e;
        float before=target.getHealth();
        for(int time=1;time<=47;time++){
            int age=time;
            h.runAfterDelay(age,()->{
                if(age==1||age==6||age==18)GripCombat.control(p,d,SymbioteAction.COMBO_1);
                tick(p,d,1);
                if(age==30){
                    h.assertTrue(d.grip.combo==3 && d.contacts==3,"buffer or hold lost "+d.grip.combo+" mask "+d.contacts);
                    h.assertTrue(target.getHealth()<before && standby.getHealth()==before,"wrong target");
                    h.assertTrue(d.motion==3 && d.motionTarget==id,"queued finisher missed selection");
                    GripCombat.control(p,d,SymbioteAction.YANK);
                    h.assertTrue(d.motion==com.symbiote.mod.CombatMotion.DROP,"missing drop motion");
                }
                if(age==47){
                    h.assertTrue(standby.getHealth()<before&&d.contacts==0,"slam failed");
                    h.succeed();
                }
            });
        }
    }

    @GameTest(template="arena")
    public static void throwIntoWall(GameTestHelper h){
        var p=player(h);
        var d=active();
        var target=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,8);
        for(int y=1;y<=6;y++)h.setBlock(8,y,11,Blocks.STONE);
        float health=target.getHealth();
        GripCombat.launch(p,d,target,false,12);
        h.assertTrue(target.getHealth()==health,"damage before release");
        for(int age=1;age<=10;age++)h.runAfterDelay(age,()->tick(p,d,1));
        h.runAfterDelay(11,()->{
            h.assertTrue(target.getHealth()<health && d.inFlight.isEmpty(),"wall impact missed");
            h.succeed();
        });
    }

    @GameTest(template="arena")
    public static void loseLineOfSight(GameTestHelper h){
        var p=player(h);
        var d=active();
        var target=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,9);
        CombatController.launch(p,d,false);
        tick(p,d,12);
        for(int y=1;y<=4;y++)h.setBlock(8,y,7,Blocks.STONE);
        tick(p,d,20);
        h.assertTrue(d.contacts==0&&d.getGrabbedEntityId()==-1,"grip crossed wall");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void singlePunch(GameTestHelper h){
        var p=player(h);
        var d=active();
        var target=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,9);
        CombatController.launch(p,d,false);
        tick(p,d,15);
        h.assertTrue(d.contacts==0,"early pickup");
        tick(p,d,16);
        h.assertTrue(d.contacts==1,"missing single grip "+d.getYankEntityIds());
        float before=target.getHealth();
        GripCombat.control(p,d,SymbioteAction.COMBO_1);
        tick(p,d,2);
        h.assertTrue(target.getHealth()==before,"early held punch");
        tick(p,d,1);
        h.assertTrue(target.getHealth()<before&&d.contacts==1,"punch missed or grip lost");
        GripCombat.control(p,d,SymbioteAction.PUNCH_HEAVY);
        h.assertTrue(d.contacts==0&&target.getDeltaMovement().z>1,"no forward throw");
        tick(p,d,2);
        h.assertTrue(d.motion==com.symbiote.mod.CombatMotion.THROW && d.getActionTicksRemaining()==8
            && d.contacts==0,"throw recovery cancelled or reattached");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void contactAndWall(GameTestHelper h){
        var p=player(h);
        var d=active();
        var front=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,8,1,8);
        var covered=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,10,1,7);
        for(int j=1;j<=4;j++)h.setBlock(9,j,6,Blocks.STONE);
        float hp=front.getHealth(),safe=covered.getHealth();
        d.setCurrentAction(SymbioteAction.STRIKE,22);
        tick(p,d,6);
        h.assertTrue(front.getHealth()==hp,"strike hit before extension");
        tick(p,d,8);
        h.assertTrue(front.getHealth()<hp,"strike missed");
        d.setCurrentAction(SymbioteAction.TEMPEST,29);
        tick(p,d,7);
        h.assertTrue(d.areaHits==0,"tempest hit at startup");
        tick(p,d,12);
        h.assertTrue(d.areaHits==1 && covered.getHealth()==safe,"wall or duplicate hit "+d.areaHits);
        h.succeed();
    }
}
