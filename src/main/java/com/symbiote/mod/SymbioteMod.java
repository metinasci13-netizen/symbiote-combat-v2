package com.symbiote.mod;

import com.symbiote.mod.capability.SymbioteData;
import com.symbiote.mod.capability.SymbioteProvider;
import com.symbiote.mod.network.ModNetworking;
import com.symbiote.mod.server.SymbioteAbilityHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import software.bernie.geckolib.GeckoLib;

@Mod(SymbioteMod.MOD_ID)
public class SymbioteMod {
    public static final String MOD_ID = "symbiotemod";

    public SymbioteMod() {
        GeckoLib.initialize();

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        modBus.addListener(this::onRegisterCapabilities);

        MinecraftForge.EVENT_BUS.addGenericListener(Entity.class, this::onAttachCapabilities);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerClone);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerRespawn);
        MinecraftForge.EVENT_BUS.addListener(this::onStartTracking);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(this::onLivingFall);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetworking::register);
    }

    private void onRegisterCapabilities(final RegisterCapabilitiesEvent event) {
        event.register(SymbioteData.class);
    }

    private void onAttachCapabilities(final AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            if (!event.getObject().getCapability(SymbioteProvider.SYMBIOTE_CAP).isPresent()) {
                event.addCapability(
                    new ResourceLocation(MOD_ID, "symbiote_data"),
                    new SymbioteProvider()
                );
            }
        }
    }

    private void onPlayerClone(final PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        event.getOriginal().getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(oldCap ->
            event.getEntity().getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(newCap ->
                newCap.copyFrom(oldCap)
            )
        );
        event.getOriginal().invalidateCaps();
    }

    private void onPlayerLoggedIn(final PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SymbioteAbilityHandler.applyAttributes(sp);
            SymbioteAbilityHandler.syncToTracking(sp);
            sp.displayClientMessage(Component.translatable("symbiotemod.message.loaded"), false);
        }
    }

    private void onPlayerRespawn(final PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SymbioteAbilityHandler.applyAttributes(sp);
            SymbioteAbilityHandler.syncToTracking(sp);
        }
    }

    private void onStartTracking(final PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer tracker) {
            SymbioteAbilityHandler.syncToSingle(target, tracker);
        }
    }

    private void onPlayerTick(final TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer sp) {
            SymbioteAbilityHandler.tickPlayer(sp);
        }
    }

    private void onLivingFall(final LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.getCapability(SymbioteProvider.SYMBIOTE_CAP).ifPresent(data -> {
                if (data.isSlamPending() || data.isSymbioteActive()) {
                    event.setCanceled(true);
                }
            });
        }
    }
}
