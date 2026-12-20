package com.blueprintaddon;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class AddonTags {
    public static final TagKey<Block> REPLACEABLE = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(BuildingBlueprintAddon.MOD_ID, "replaceable")
    );
    public static final TagKey<Block> UNREPLACEABLE = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(BuildingBlueprintAddon.MOD_ID, "unreplaceable")
    );

    private AddonTags() {
    }
}
