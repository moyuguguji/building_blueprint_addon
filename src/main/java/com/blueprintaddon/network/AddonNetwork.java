package com.blueprintaddon.network;

import com.blueprintaddon.naming.BlueprintNameEntry;
import com.blueprintaddon.naming.BlueprintNameRegistry;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Map;

public final class AddonNetwork {
    private static final String PROTOCOL_VERSION = "2";

    private AddonNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(
                SaveBlueprintWithNamePacket.TYPE,
                SaveBlueprintWithNamePacket.STREAM_CODEC,
                SaveBlueprintWithNamePacket::handle
        );
        registrar.playToClient(
                SyncBlueprintNamesPacket.TYPE,
                SyncBlueprintNamesPacket.STREAM_CODEC,
                SyncBlueprintNamesPacket::handle
        );
    }

    public static void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    public static void syncBlueprintNames(ServerPlayer player) {
        Map<String, BlueprintNameEntry> entries = BlueprintNameRegistry.collectAllFileNameEntries();
        PacketDistributor.sendToPlayer(player, new SyncBlueprintNamesPacket(entries));
    }

    public static void broadcastBlueprintNames(MinecraftServer server) {
        Map<String, BlueprintNameEntry> entries = BlueprintNameRegistry.collectAllFileNameEntries();
        PacketDistributor.sendToAllPlayers(new SyncBlueprintNamesPacket(entries));
    }
}
