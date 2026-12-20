package com.blueprintaddon;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class AddonConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue PREVENT_BLOCK_OVERWRITE;
    public static final ModConfigSpec.EnumValue<PlacementCheckMode> PLACEMENT_CHECK_MODE;
    public static final ModConfigSpec.BooleanValue ALLOW_REPLACE_VANILLA_REPLACEABLE;
    public static final ModConfigSpec.BooleanValue ALLOW_REPLACE_WATER;
    public static final ModConfigSpec.BooleanValue ALLOW_REPLACE_OTHER_FLUIDS;
    public static final ModConfigSpec.BooleanValue CHECK_WORLD_BOUNDS;
    public static final ModConfigSpec.BooleanValue CREATIVE_BYPASS;

    public static final ModConfigSpec.BooleanValue SHOW_CUSTOM_TRANSLATION_KEY;
    public static final ModConfigSpec.BooleanValue EXPORT_GENERATED_LANG_FILE;

    private AddonConfig() {
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("placement_protection");
        PREVENT_BLOCK_OVERWRITE = builder
                .comment("Prevent placing blueprints from overwriting non-replaceable blocks in the target area.")
                .define("preventBlockOverwrite", true);
        PLACEMENT_CHECK_MODE = builder
                .comment(
                        "How blueprint collision checking works when preventBlockOverwrite is enabled.",
                        "FULL_BOX: Every block inside the blueprint bounding box must be air or replaceable.",
                        "TEMPLATE_NON_AIR: Only positions where the blueprint places non-air blocks must be air or replaceable; existing solid blocks at template air positions are preserved."
                )
                .defineEnum("placementCheckMode", PlacementCheckMode.FULL_BOX);
        ALLOW_REPLACE_VANILLA_REPLACEABLE = builder
                .comment("Allow blueprints to replace vanilla replaceable blocks such as short grass, tall grass, ferns, vines, and 1-layer snow.")
                .define("allowReplaceVanillaReplaceable", true);
        ALLOW_REPLACE_WATER = builder
                .comment("Allow blueprints to replace pure water blocks (useful for bridges). Waterlogged solid blocks are never replaced.")
                .define("allowReplaceWater", true);
        ALLOW_REPLACE_OTHER_FLUIDS = builder
                .comment("Allow blueprints to replace non-water fluids such as lava.")
                .define("allowReplaceOtherFluids", false);
        CHECK_WORLD_BOUNDS = builder
                .comment("Prevent placing blueprints outside the world build height or world border.")
                .define("checkWorldBounds", true);
        CREATIVE_BYPASS = builder
                .comment("Allow Creative mode players to bypass placement overwrite protection.")
                .define("creativeBypass", false);
        builder.pop();

        builder.push("naming");
        SHOW_CUSTOM_TRANSLATION_KEY = builder
                .comment("Whether to display the blueprint's custom/generated translation key in item tooltips and the save screen.")
                .define("showCustomTranslationKey", true);
        EXPORT_GENERATED_LANG_FILE = builder
                .comment("Automatically export generated blueprint translation keys and names to config/building_blueprint/generated_lang.json.")
                .define("exportGeneratedLangFile", true);
        builder.pop();

        SPEC = builder.build();
    }

    public enum PlacementCheckMode {
        FULL_BOX,
        TEMPLATE_NON_AIR
    }
}
