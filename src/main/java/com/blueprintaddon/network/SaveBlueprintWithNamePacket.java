package com.blueprintaddon.network;

import com.blueprintaddon.AddonConfig;
import com.blueprintaddon.BuildingBlueprintAddon;
import com.blueprintaddon.naming.BlueprintNameEntry;
import com.blueprintaddon.naming.BlueprintNameHelper;
import com.blueprintaddon.naming.BlueprintNameRegistry;
import com.kuzhi.buildingblueprint.BlueprintItemData;
import com.kuzhi.buildingblueprint.BlueprintNetwork;
import com.kuzhi.buildingblueprint.BlueprintStyle;
import com.kuzhi.buildingblueprint.BlueprintTemplateManager;
import com.kuzhi.buildingblueprint.BuildingBlueprintMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.nio.file.Path;

public record SaveBlueprintWithNamePacket(
        int styleIndex,
        int levelNumber,
        boolean saveEntities,
        String customName
) implements CustomPacketPayload {
    public static final Type<SaveBlueprintWithNamePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(BuildingBlueprintAddon.MOD_ID, "save_blueprint_with_name")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, SaveBlueprintWithNamePacket> STREAM_CODEC =
            StreamCodec.ofMember(SaveBlueprintWithNamePacket::encode, SaveBlueprintWithNamePacket::decode);

    public SaveBlueprintWithNamePacket {
        customName = BlueprintNameHelper.normalizeText(customName);
        if (customName.length() > 128) {
            customName = customName.substring(0, 128);
        }
    }

    public void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.styleIndex);
        buffer.writeVarInt(this.levelNumber);
        buffer.writeBoolean(this.saveEntities);
        buffer.writeUtf(this.customName, 128);
    }

    public static SaveBlueprintWithNamePacket decode(RegistryFriendlyByteBuf buffer) {
        return new SaveBlueprintWithNamePacket(
                buffer.readVarInt(),
                buffer.readVarInt(),
                buffer.readBoolean(),
                buffer.readUtf(128)
        );
    }

    public static void handle(SaveBlueprintWithNamePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            ItemStack tool = findSelectedTool(player);
            if (tool.isEmpty()) {
                player.displayClientMessage(
                        Component.translatable("message.building_blueprint.need_two_points").withStyle(ChatFormatting.YELLOW),
                        false
                );
                return;
            }

            CompoundTag tag = BlueprintItemData.copy(tool);
            BlockPos first = readPos(tag.getCompound("Pos1"));
            BlockPos second = readPos(tag.getCompound("Pos2"));
            BlueprintStyle style = BlueprintStyle.byIndex(packet.styleIndex());
            int levelNumber = Math.max(1, Math.min(99, packet.levelNumber()));
            String blueprintId = BlueprintNameRegistry.generatedBlueprintId(style, levelNumber);
            BlueprintNameEntry nameEntry = BlueprintNameHelper.createGeneratedEntry(
                    blueprintId,
                    style,
                    levelNumber,
                    packet.customName()
            );

            BlueprintNameRegistry.setPendingSaveEntry(nameEntry);
            boolean saved;
            try {
                saved = BlueprintTemplateManager.saveSelection(level, player, first, second, style, levelNumber, packet.saveEntities());
            } finally {
                BlueprintNameRegistry.clearPendingSaveEntry();
            }

            if (saved) {
                Path file = BlueprintNameRegistry.blueprintFile(blueprintId);
                BlueprintNameRegistry.writeNameEntryToFile(file, nameEntry);

                tag.remove("Pos1");
                tag.remove("Pos2");
                BlueprintItemData.set(tool, tag);

                if (!nameEntry.isEmpty()) {
                    if (AddonConfig.SHOW_CUSTOM_TRANSLATION_KEY.get()) {
                        player.displayClientMessage(
                                Component.translatable(
                                        "message.building_blueprint_addon.saved_name_with_key",
                                        nameEntry.displayName(),
                                        nameEntry.nameKey()
                                ).withStyle(ChatFormatting.AQUA),
                                false
                        );
                    } else {
                        player.displayClientMessage(
                                Component.translatable(
                                        "message.building_blueprint_addon.saved_name",
                                        nameEntry.displayName()
                                ).withStyle(ChatFormatting.AQUA),
                                false
                        );
                    }
                }

                if (player.getServer() != null) {
                    AddonNetwork.broadcastBlueprintNames(player.getServer());
                } else {
                    AddonNetwork.syncBlueprintNames(player);
                }
                BlueprintNetwork.refreshCreativeTabs(player);
            }
        });
    }

    private static ItemStack findSelectedTool(ServerPlayer player) {
        ItemStack mainHand = player.getMainHandItem();
        if (hasToolSelection(mainHand)) {
            return mainHand;
        }
        ItemStack offHand = player.getOffhandItem();
        if (hasToolSelection(offHand)) {
            return offHand;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (hasToolSelection(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean hasToolSelection(ItemStack stack) {
        if (!stack.is(BuildingBlueprintMod.BLUEPRINT_TOOL.get()) || !BlueprintItemData.has(stack)) {
            return false;
        }
        CompoundTag tag = BlueprintItemData.copy(stack);
        return tag.contains("Pos1") && tag.contains("Pos2");
    }

    private static BlockPos readPos(CompoundTag tag) {
        return new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
