package com.blueprintaddon;

import com.blueprintaddon.network.AddonNetwork;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(BuildingBlueprintAddon.MOD_ID)
public final class BuildingBlueprintAddon {
    public static final String MOD_ID = "building_blueprint_addon";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BuildingBlueprintAddon(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, AddonConfig.SPEC);
        modBus.addListener(AddonNetwork::registerPayloads);
        NeoForge.EVENT_BUS.addListener(AddonEvents::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(AddonEvents::onPlayerLoggedIn);
    }
}
