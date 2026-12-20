package com.blueprintaddon.placement;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

public final class NonDestructiveStructureProcessor extends StructureProcessor {
    public static final NonDestructiveStructureProcessor INSTANCE = new NonDestructiveStructureProcessor();

    private NonDestructiveStructureProcessor() {
    }

    @Override
    @Nullable
    public StructureTemplate.StructureBlockInfo process(
            LevelReader level,
            BlockPos offset,
            BlockPos pos,
            StructureTemplate.StructureBlockInfo blockInfo,
            StructureTemplate.StructureBlockInfo relativeBlockInfo,
            StructurePlaceSettings settings,
            @Nullable StructureTemplate template
    ) {
        BlockPos worldPos = relativeBlockInfo.pos();
        if (level.isOutsideBuildHeight(worldPos)) {
            return null;
        }
        BlockState existing = level.getBlockState(worldPos);
        if (!BlueprintPlacementGuard.canReplace(level, worldPos, existing)) {
            return null;
        }
        return relativeBlockInfo;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return StructureProcessorType.NOP;
    }
}
