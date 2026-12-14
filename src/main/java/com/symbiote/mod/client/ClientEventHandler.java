package com.symbiote.mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.symbiote.mod.SymbioteMod;
import com.symbiote.mod.capability.SymbioteAction;
import com.symbiote.mod.client.render.SymbiotePlayerRenderer;
import com.symbiote.mod.client.render.SymbioteTentacleRenderer;
import com.symbiote.mod.network.AbilityActionPacket;
import com.symbiote.mod.network.ModNetworking;
import com.symbiote.mod.network.SurgePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SymbioteMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientEventHandler {
    private static SymbiotePlayerRenderer playerRenderer;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        ClientSymbioteState.tickAll();

        if (mc.screen == null) {
            while (KeyBindings.KEY_SURGE.consumeClick()) {
                ModNetworking.sendToServer(new SurgePacket());
            }
            while (KeyBindings.KEY_PUNCH_HEAVY.consumeClick()) {
                ModNetworking.sendToServer(new AbilityActionPacket(SymbioteAction.PUNCH_HEAVY));
            }
            while (KeyBindings.KEY_STRIKE.consumeClick()) {
                ModNetworking.sendToServer(new AbilityActionPacket(SymbioteAction.STRIKE));
            }
            while (KeyBindings.KEY_GRAB.consumeClick()) {
                ModNetworking.sendToServer(new AbilityActionPacket(SymbioteAction.GRAB));
            }
            while (KeyBindings.KEY_SLAM.consumeClick()) {
                ModNetworking.sendToServer(new AbilityActionPacket(SymbioteAction.SLAM));
            }
            while (KeyBindings.KEY_YANK.consumeClick()) {
                ModNetworking.sendToServer(new AbilityActionPacket(SymbioteAction.YANK));
            }
            while (KeyBindings.KEY_TEMPEST.consumeClick()) {
                ModNetworking.sendToServer(new AbilityActionPacket(SymbioteAction.TEMPEST));
            }
        }
    }

    @SubscribeEvent
    public static void onGripScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || event.getScrollDelta() == 0) return;
        var state = ClientSymbioteState.getOrCreate(mc.player.getUUID());
        if (state.action != SymbioteAction.GRAB || state.contacts == 0) return;
        event.setCanceled(true);
        ModNetworking.sendToServer(new AbilityActionPacket(event.getScrollDelta() > 0
            ? SymbioteAction.PULL_CLOSER : SymbioteAction.PUSH_AWAY));
    }

    @SubscribeEvent
    public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        ClientSymbioteState.PlayerVisualState state = ClientSymbioteState.getOrCreate(mc.player.getUUID());
        if (state.symbioteActive) {
            mc.player.swing(InteractionHand.MAIN_HAND);
            ModNetworking.sendToServer(new AbilityActionPacket(SymbioteAction.COMBO_1));
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ClientSymbioteState.PlayerVisualState state = ClientSymbioteState.getOrCreate(mc.player.getUUID());
        if (!state.symbioteActive && state.action == SymbioteAction.NONE) {
            return;
        }

        if (event.getHand() == InteractionHand.MAIN_HAND) {
            boolean emptyMain = event.getItemStack().isEmpty();
            boolean emptyOff = mc.player.getOffhandItem().isEmpty();
            if (emptyMain) {
                event.setCanceled(true);
            }
            PoseStack poseStack = event.getPoseStack();
            poseStack.pushPose();
            SymbioteTentacleRenderer.renderFirstPerson(
                poseStack,
                event.getMultiBufferSource(),
                mc.player,
                state,
                event.getPartialTick(),
                event.getPackedLight(),
                event.getSwingProgress(),
                event.getEquipProgress(),
                emptyMain,
                emptyOff
            );
            poseStack.popPose();
        } else if (event.getHand() == InteractionHand.OFF_HAND && event.getItemStack().isEmpty()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        ClientSymbioteState.PlayerVisualState state = ClientSymbioteState.getOrCreate(player.getUUID());

        // Replace vanilla player model when Symbiote is active OR playing a Symbiote animation
        if (!state.symbioteActive && state.action == SymbioteAction.NONE) {
            return;
        }

        event.setCanceled(true);

        if (playerRenderer == null) {
            playerRenderer = new SymbiotePlayerRenderer();
        }

        float partialTick = event.getPartialTick();
        state.animatable.updateFrameData(player, state, partialTick);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();

        float bodyRot = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyRot));

        playerRenderer.renderSymbiotePlayer(
            poseStack,
            state.animatable,
            event.getMultiBufferSource(),
            partialTick,
            event.getPackedLight()
        );

        poseStack.popPose();
    }
}
