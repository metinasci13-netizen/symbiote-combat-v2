package com.symbiote.mod.network;

import com.symbiote.mod.SymbioteMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetworking {
    private static final String PROTOCOL_VERSION = "6";
    private static SimpleChannel channel;
    private static int packetId = 0;

    private static int nextId() {
        return packetId++;
    }

    public static void register() {
        channel = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(SymbioteMod.MOD_ID, "main"))
            .networkProtocolVersion(() -> PROTOCOL_VERSION)
            .clientAcceptedVersions(PROTOCOL_VERSION::equals)
            .serverAcceptedVersions(PROTOCOL_VERSION::equals)
            .simpleChannel();

        channel.messageBuilder(SurgePacket.class, nextId(), NetworkDirection.PLAY_TO_SERVER)
            .decoder(SurgePacket::new)
            .encoder(SurgePacket::encode)
            .consumerMainThread(SurgePacket::handle)
            .add();

        channel.messageBuilder(AbilityActionPacket.class, nextId(), NetworkDirection.PLAY_TO_SERVER)
            .decoder(AbilityActionPacket::new)
            .encoder(AbilityActionPacket::encode)
            .consumerMainThread(AbilityActionPacket::handle)
            .add();

        channel.messageBuilder(SyncSymbiotePacket.class, nextId(), NetworkDirection.PLAY_TO_CLIENT)
            .decoder(SyncSymbiotePacket::new)
            .encoder(SyncSymbiotePacket::encode)
            .consumerMainThread(SyncSymbiotePacket::handle)
            .add();
    }

    public static <MSG> void sendToServer(MSG message) {
        channel.sendToServer(message);
    }

    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        channel.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static <MSG> void sendToTrackingAndSelf(MSG message, ServerPlayer player) {
        channel.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), message);
    }
}
