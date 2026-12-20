package com.blueprintaddon.placement;

import com.blueprintaddon.AddonConfig;
import com.kuzhi.buildingblueprint.BlueprintItemData;
import com.kuzhi.buildingblueprint.BuildingBlueprintItem;
import com.kuzhi.buildingblueprint.BuildingBlueprintMod;
import com.kuzhi.buildingblueprint.ClientBlueprintTemplateCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class ClientBlueprintPreviewCheck {
    private static final int MAX_HIGHLIGHTED_BLOCKS = 256;

    private ClientBlueprintPreviewCheck() {
    }

    @Nullable
    public static Result checkCurrentPlayerPreview(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        Level level = minecraft.level;
        if (player == null || level == null) {
            return null;
        }
        if (!AddonConfig.PREVENT_BLOCK_OVERWRITE.get()) {
            return null;
        }
        if (player.isCreative() && AddonConfig.CREATIVE_BYPASS.get()) {
            return null;
        }
        if (hasToolSelection(player.getMainHandItem()) || hasToolSelection(player.getOffhandItem())) {
            return null;
        }

        ItemStack stack = findPreviewStack(player);
        if (stack.isEmpty()) {
            return null;
        }

        BlockPos origin = BuildingBlueprintItem.getPreviewOrigin(stack);
        BlockPos size = BuildingBlueprintItem.getSize(stack);
        if (origin == null || size.equals(BlockPos.ZERO)) {
            return null;
        }

        Rotation rotation = BuildingBlueprintItem.getRotation(stack);
        BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
        BlockPos[] bounds = transformedBounds(size, rotation, pivot);
        BlockPos min = origin.offset(bounds[0]);
        BlockPos max = origin.offset(bounds[1]);
        BoundingBox box = new BoundingBox(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());

        boolean outOfBounds = AddonConfig.CHECK_WORLD_BOUNDS.get()
                && !BlueprintPlacementGuard.isWithinWorldBounds(level, level.getWorldBorder(), box);

        List<BlockPos> blockedPositions = new ArrayList<>();
        boolean blocked = outOfBounds;

        if (AddonConfig.PLACEMENT_CHECK_MODE.get() == AddonConfig.PlacementCheckMode.TEMPLATE_NON_AIR) {
            List<ClientBlueprintTemplateCache.PreviewBlock> blocks =
                    ClientBlueprintTemplateCache.getPreviewBlocks(BuildingBlueprintItem.getBlueprintId(stack));
            for (ClientBlueprintTemplateCache.PreviewBlock previewBlock : blocks) {
                BlockPos transformed = StructureTemplate.transform(previewBlock.pos(), Mirror.NONE, rotation, pivot);
                BlockPos worldPos = origin.offset(transformed);
                if (level.isOutsideBuildHeight(worldPos)) {
                    blocked = true;
                    continue;
                }
                BlockState existing = level.getBlockState(worldPos);
                if (!BlueprintPlacementGuard.canReplace(level, worldPos, existing)) {
                    blocked = true;
                    if (blockedPositions.size() < MAX_HIGHLIGHTED_BLOCKS) {
                        blockedPositions.add(worldPos.immutable());
                    }
                }
            }
        } else {
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (level.isOutsideBuildHeight(pos)) {
                    blocked = true;
                    continue;
                }
                BlockState existing = level.getBlockState(pos);
                if (!BlueprintPlacementGuard.canReplace(level, pos, existing)) {
                    blocked = true;
                    if (blockedPositions.size() < MAX_HIGHLIGHTED_BLOCKS) {
                        blockedPositions.add(pos.immutable());
                    }
                }
            }
        }

        return new Result(blocked, outOfBounds, List.copyOf(blockedPositions));
    }

    private static ItemStack findPreviewStack(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (isPreviewStack(main)) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        return isPreviewStack(off) ? off : ItemStack.EMPTY;
    }

    private static boolean isPreviewStack(ItemStack stack) {
        return stack.is(BuildingBlueprintMod.BUILDING_BLUEPRINT.get())
                && BuildingBlueprintItem.hasBlueprint(stack)
                && BuildingBlueprintItem.getPreviewOrigin(stack) != null;
    }

    private static boolean hasToolSelection(ItemStack stack) {
        if (!stack.is(BuildingBlueprintMod.BLUEPRINT_TOOL.get()) || !BlueprintItemData.has(stack)) {
            return false;
        }
        CompoundTag tag = BlueprintItemData.copy(stack);
        return tag.contains("Pos1") && tag.contains("Pos2");
    }

    private static BlockPos[] transformedBounds(BlockPos size, Rotation rotation, BlockPos pivot) {
        BlockPos min = null;
        BlockPos max = null;
        int maxX = Math.max(0, size.getX() - 1);
        int maxY = Math.max(0, size.getY() - 1);
        int maxZ = Math.max(0, size.getZ() - 1);

        for (int x : new int[]{0, maxX}) {
            for (int y : new int[]{0, maxY}) {
                for (int z : new int[]{0, maxZ}) {
                    BlockPos transformed = StructureTemplate.transform(new BlockPos(x, y, z), Mirror.NONE, rotation, pivot);
                    min = min == null ? transformed : new BlockPos(
                            Math.min(min.getX(), transformed.getX()),
                            Math.min(min.getY(), transformed.getY()),
                            Math.min(min.getZ(), transformed.getZ())
                    );
                    max = max == null ? transformed : new BlockPos(
                            Math.max(max.getX(), transformed.getX()),
                            Math.max(max.getY(), transformed.getY()),
                            Math.max(max.getZ(), transformed.getZ())
                    );
                }
            }
        }

        return new BlockPos[]{min == null ? BlockPos.ZERO : min, max == null ? BlockPos.ZERO : max};
    }

    public record Result(boolean blocked, boolean outOfBounds, List<BlockPos> blockedPositions) {
    }
}
