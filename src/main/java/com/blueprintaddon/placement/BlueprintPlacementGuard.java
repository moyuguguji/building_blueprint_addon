package com.blueprintaddon.placement;

import com.blueprintaddon.AddonConfig;
import com.blueprintaddon.AddonTags;
import com.blueprintaddon.BuildingBlueprintAddon;
import com.blueprintaddon.naming.BlueprintNameRegistry;
import com.kuzhi.buildingblueprint.BuildingBlueprintConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;

public final class BlueprintPlacementGuard {
    private static final ThreadLocal<Boolean> BYPASSING_CURRENT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private BlueprintPlacementGuard() {
    }

    public static boolean isBypassingCurrentPlacement() {
        return Boolean.TRUE.equals(BYPASSING_CURRENT.get());
    }

    public static void endPlacement() {
        BYPASSING_CURRENT.remove();
    }

    public static boolean shouldEnforceProtection(@Nullable ServerPlayer player) {
        if (!AddonConfig.PREVENT_BLOCK_OVERWRITE.get()) {
            return false;
        }
        return !(player != null && player.isCreative() && AddonConfig.CREATIVE_BYPASS.get());
    }

    public static boolean canReplace(LevelReader level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return true;
        }
        if (state.is(AddonTags.UNREPLACEABLE)) {
            return false;
        }
        if (state.hasBlockEntity()) {
            return false;
        }
        if (state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (state.is(AddonTags.REPLACEABLE)) {
            return true;
        }
        if (state.getBlock() instanceof LiquidBlock) {
            if (state.getFluidState().is(FluidTags.WATER)) {
                return AddonConfig.ALLOW_REPLACE_WATER.get();
            }
            return AddonConfig.ALLOW_REPLACE_OTHER_FLUIDS.get();
        }
        if (state.is(Blocks.SNOW) && state.hasProperty(SnowLayerBlock.LAYERS) && state.getValue(SnowLayerBlock.LAYERS) > 1) {
            return false;
        }
        return AddonConfig.ALLOW_REPLACE_VANILLA_REPLACEABLE.get() && state.canBeReplaced();
    }

    public static boolean isWithinWorldBounds(LevelReader level, WorldBorder border, BoundingBox box) {
        if (level.isOutsideBuildHeight(box.minY()) || level.isOutsideBuildHeight(box.maxY())) {
            return false;
        }
        return border.isWithinBounds(box.minX(), box.minZ())
                && border.isWithinBounds(box.minX(), box.maxZ())
                && border.isWithinBounds(box.maxX(), box.minZ())
                && border.isWithinBounds(box.maxX(), box.maxZ());
    }

    public static boolean checkAndBeginPlacement(
            ServerLevel level,
            ServerPlayer player,
            String blueprintId,
            BlockPos origin,
            Rotation rotation
    ) {
        if (!shouldEnforceProtection(player)) {
            BYPASSING_CURRENT.set(Boolean.TRUE);
            return true;
        }

        BYPASSING_CURRENT.set(Boolean.FALSE);

        Path file = BlueprintNameRegistry.blueprintFile(blueprintId);
        if (!Files.exists(file)) {
            return true;
        }

        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            CompoundTag templateTag = root.getCompound("Template");
            StructureTemplate template = new StructureTemplate();
            template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), templateTag);

            Vec3i size = template.getSize();
            BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
            StructurePlaceSettings settings = new StructurePlaceSettings()
                    .setRotation(rotation)
                    .setRotationPivot(pivot)
                    .setIgnoreEntities(false)
                    .setFinalizeEntities(false);

            BoundingBox box = template.getBoundingBox(settings, origin);

            if (AddonConfig.CHECK_WORLD_BOUNDS.get() && !isWithinWorldBounds(level, level.getWorldBorder(), box)) {
                sendError(player, Component.translatable("message.building_blueprint_addon.out_of_bounds"));
                syncPlayerInventory(player);
                return false;
            }

            loadChunks(level, box);

            ObstructionSummary summary = AddonConfig.PLACEMENT_CHECK_MODE.get() == AddonConfig.PlacementCheckMode.TEMPLATE_NON_AIR
                    ? checkTemplateNonAirBlocks(level, templateTag, origin, rotation, pivot)
                    : checkFullBox(level, box);

            if (summary.blockedCount() > 0 && summary.firstPos() != null && summary.firstState() != null) {
                BlockPos pos = summary.firstPos();
                Component blockName = summary.firstState().getBlock().getName();
                String coords = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
                sendError(
                        player,
                        Component.translatable(
                                "message.building_blueprint_addon.placement_blocked",
                                summary.blockedCount(),
                                blockName,
                                coords
                        )
                );
                syncPlayerInventory(player);
                return false;
            }

            return true;
        } catch (Exception e) {
            BuildingBlueprintAddon.LOGGER.error("Failed to validate blueprint placement for {}", blueprintId, e);
            sendError(player, Component.translatable("message.building_blueprint_addon.validation_failed", e.getMessage()));
            syncPlayerInventory(player);
            return false;
        }
    }

    public static void safeClearArea(ServerLevel level, BoundingBox box) {
        int extraHeight = BuildingBlueprintConfig.EXTRA_CLEAR_HEIGHT.get();
        int minY = Math.max(level.getMinBuildHeight(), box.minY());
        int maxY = Math.min(level.getMaxBuildHeight() - 1, box.maxY() + extraHeight);
        if (minY > maxY) {
            return;
        }
        BlockPos min = new BlockPos(box.minX(), minY, box.minZ());
        BlockPos max = new BlockPos(box.maxX(), maxY, box.maxZ());
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState existing = level.getBlockState(pos);
            if (!existing.isAir() && canReplace(level, pos, existing)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static ObstructionSummary checkFullBox(ServerLevel level, BoundingBox box) {
        BlockPos firstPos = null;
        BlockState firstState = null;
        int blockedCount = 0;

        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState existing = level.getBlockState(pos);
            if (!canReplace(level, pos, existing)) {
                blockedCount++;
                if (firstPos == null) {
                    firstPos = pos.immutable();
                    firstState = existing;
                }
            }
        }

        return new ObstructionSummary(firstPos, firstState, blockedCount);
    }

    private static ObstructionSummary checkTemplateNonAirBlocks(
            ServerLevel level,
            CompoundTag templateTag,
            BlockPos origin,
            Rotation rotation,
            BlockPos pivot
    ) {
        ListTag palette = templateTag.getList("palette", 10);
        ListTag blocks = templateTag.getList("blocks", 10);
        BlockPos firstPos = null;
        BlockState firstState = null;
        int blockedCount = 0;

        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag blockTag = blocks.getCompound(i);
            int stateIndex = blockTag.getInt("state");
            if (isAirLike(palette, stateIndex)) {
                continue;
            }
            ListTag posList = blockTag.getList("pos", 3);
            if (posList.size() < 3) {
                continue;
            }
            BlockPos localPos = new BlockPos(posList.getInt(0), posList.getInt(1), posList.getInt(2));
            BlockPos transformed = StructureTemplate.transform(localPos, Mirror.NONE, rotation, pivot);
            BlockPos worldPos = origin.offset(transformed);
            if (level.isOutsideBuildHeight(worldPos)) {
                blockedCount++;
                if (firstPos == null) {
                    firstPos = worldPos.immutable();
                    firstState = Blocks.VOID_AIR.defaultBlockState();
                }
                continue;
            }
            BlockState existing = level.getBlockState(worldPos);
            if (!canReplace(level, worldPos, existing)) {
                blockedCount++;
                if (firstPos == null) {
                    firstPos = worldPos.immutable();
                    firstState = existing;
                }
            }
        }

        return new ObstructionSummary(firstPos, firstState, blockedCount);
    }

    private static boolean isAirLike(ListTag palette, int stateIndex) {
        if (stateIndex < 0 || stateIndex >= palette.size()) {
            return true;
        }
        String name = palette.getCompound(stateIndex).getString("Name");
        return "minecraft:air".equals(name)
                || "minecraft:cave_air".equals(name)
                || "minecraft:void_air".equals(name)
                || "minecraft:structure_void".equals(name);
    }

    private static void loadChunks(ServerLevel level, BoundingBox box) {
        ChunkPos minChunk = new ChunkPos(new BlockPos(box.minX(), box.minY(), box.minZ()));
        ChunkPos maxChunk = new ChunkPos(new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
        for (int chunkX = minChunk.x; chunkX <= maxChunk.x; chunkX++) {
            for (int chunkZ = minChunk.z; chunkZ <= maxChunk.z; chunkZ++) {
                level.getChunk(chunkX, chunkZ);
            }
        }
    }

    private static void sendError(ServerPlayer player, Component message) {
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), false);
    }

    private static void syncPlayerInventory(ServerPlayer player) {
        player.inventoryMenu.broadcastFullState();
    }

    private record ObstructionSummary(@Nullable BlockPos firstPos, @Nullable BlockState firstState, int blockedCount) {
    }
}
