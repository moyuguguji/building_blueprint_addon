package com.blueprintaddon.mixin;

import com.blueprintaddon.network.AddonNetwork;
import com.kuzhi.buildingblueprint.BlueprintNetwork;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlueprintNetwork.class, remap = false)
public abstract class BlueprintNetworkMixin {

    @Inject(method = "openLibraryScreen", at = @At("HEAD"))
    private static void addon$syncBlueprintNamesBeforeLibrary(ServerPlayer player, CallbackInfo ci) {
        AddonNetwork.syncBlueprintNames(player);
    }
}
