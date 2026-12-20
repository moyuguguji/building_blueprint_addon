package com.blueprintaddon;

import com.blueprintaddon.command.BlueprintNameCommand;
import com.blueprintaddon.network.AddonNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class AddonEvents {
    private AddonEvents() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        BlueprintNameCommand.register(event.getDispatcher());
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AddonNetwork.syncBlueprintNames(player);
        }
    }
}
