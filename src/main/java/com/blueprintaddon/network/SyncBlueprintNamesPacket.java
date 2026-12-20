package com.blueprintaddon.network;

import com.blueprintaddon.BuildingBlueprintAddon;
import com.blueprintaddon.naming.BlueprintNameEntry;
import com.blueprintaddon.naming.BlueprintNameRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashMap;
import java.util.Map;

public record SyncBlueprintNamesPacket(Map<String, BlueprintNameEntry> entries) implements CustomPacketPayload {
    public static final Type<SyncBlueprintNamesPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(BuildingBlueprintAddon.MOD_ID, "sync_blueprint_names")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncBlueprintNamesPacket> STREAM_CODEC =
            StreamCodec.ofMember(SyncBlueprintNamesPacket::encode, SyncBlueprintNamesPacket::decode);

    public SyncBlueprintNamesPacket {
        entries = Map.copyOf(entries);
    }

    public void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entries.size());
        for (Map.Entry<String, BlueprintNameEntry> mapEntry : this.entries.entrySet()) {
            buffer.writeUtf(mapEntry.getKey(), 256);
            buffer.writeUtf(mapEntry.getValue().nameKey(), 256);
            buffer.writeUtf(mapEntry.getValue().displayName(), 256);
        }
    }

    public static SyncBlueprintNamesPacket decode(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        Map<String, BlueprintNameEntry> map = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            String id = buffer.readUtf(256);
            String key = buffer.readUtf(256);
            String displayName = buffer.readUtf(256);
            map.put(id, new BlueprintNameEntry(key, displayName));
        }
        return new SyncBlueprintNamesPacket(map);
    }

    public static void handle(SyncBlueprintNamesPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> BlueprintNameRegistry.replaceSyncedCache(packet.entries()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
