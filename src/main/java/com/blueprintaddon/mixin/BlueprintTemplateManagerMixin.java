package com.blueprintaddon.mixin;

import com.blueprintaddon.AddonConfig;
import com.blueprintaddon.naming.BlueprintNameEntry;
import com.blueprintaddon.naming.BlueprintNameHelper;
import com.blueprintaddon.naming.BlueprintNameRegistry;
import com.blueprintaddon.network.AddonNetwork;
import com.blueprintaddon.placement.BlueprintPlacementGuard;
import com.blueprintaddon.placement.NonDestructiveStructureProcessor;
import com.kuzhi.buildingblueprint.BlueprintStyle;
import com.kuzhi.buildingblueprint.BlueprintTemplateManager;
import com.kuzhi.buildingblueprint.BuildingBlueprintItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

@Mixin(value = BlueprintTemplateManager.class, remap = false)
public abstract class BlueprintTemplateManagerMixin {

    @Inject(method = "placeBlueprint", at = @At("HEAD"), cancellable = true)
    private static void addon$validatePlacement(
            ServerLevel level,
            ServerPlayer player,
            String blueprintId,
            BlockPos origin,
            Rotation rotation,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!BlueprintPlacementGuard.checkAndBeginPlacement(level, player, blueprintId, origin, rotation)) {
            BlueprintPlacementGuard.endPlacement();
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "placeBlueprint", at = @At("RETURN"))
    private static void addon$finishPlacement(
            ServerLevel level,
            ServerPlayer player,
            String blueprintId,
            BlockPos origin,
            Rotation rotation,
            CallbackInfoReturnable<Boolean> cir
    ) {
        BlueprintPlacementGuard.endPlacement();
    }

    @Inject(method = "clearArea", at = @At("HEAD"), cancellable = true)
    private static void addon$safeClearArea(ServerLevel level, BoundingBox box, CallbackInfo ci) {
        if (AddonConfig.PREVENT_BLOCK_OVERWRITE.get() && !BlueprintPlacementGuard.isBypassingCurrentPlacement()) {
            BlueprintPlacementGuard.safeClearArea(level, box);
            ci.cancel();
        }
    }

    @Redirect(
            method = "placeBlueprint",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z"
            )
    )
    private static boolean addon$protectBlocksDuringPlace(
            StructureTemplate template,
            ServerLevelAccessor level,
            BlockPos offset,
            BlockPos pos,
            StructurePlaceSettings settings,
            RandomSource random,
            int flags
    ) {
        if (AddonConfig.PREVENT_BLOCK_OVERWRITE.get() && !BlueprintPlacementGuard.isBypassingCurrentPlacement()) {
            settings.addProcessor(NonDestructiveStructureProcessor.INSTANCE);
        }
        return template.placeInWorld(level, offset, pos, settings, random, flags);
    }

    @Redirect(
            method = "saveSelection",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/kuzhi/buildingblueprint/BuildingBlueprintItem;createBlueprint(Ljava/lang/String;Lcom/kuzhi/buildingblueprint/BlueprintStyle;ILnet/minecraft/core/BlockPos;)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private static ItemStack addon$attachPendingNameEntry(
            String blueprintId,
            BlueprintStyle style,
            int levelNumber,
            BlockPos size
    ) {
        ItemStack stack = BuildingBlueprintItem.createBlueprint(blueprintId, style, levelNumber, size);
        BlueprintNameEntry pending = BlueprintNameRegistry.getPendingSaveEntry();
        if (!pending.isEmpty()) {
            BlueprintNameHelper.setNameEntry(stack, pending);
        }
        return stack;
    }

    @Inject(method = "stackFromBlueprintFile", at = @At("RETURN"))
    private static void addon$applyNameEntryToCreativeStack(Path file, CallbackInfoReturnable<ItemStack> cir) {
        BlueprintNameRegistry.applyFileNameToStack(file, cir.getReturnValue());
    }

    @Inject(method = "deleteBlueprint", at = @At("RETURN"))
    private static void addon$refreshLangAfterDelete(
            ServerPlayer player,
            String blueprintId,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) {
            BlueprintNameRegistry.exportGeneratedLangFileIfEnabled();
            if (player.getServer() != null) {
                AddonNetwork.broadcastBlueprintNames(player.getServer());
            } else {
                AddonNetwork.syncBlueprintNames(player);
            }
        }
    }
}
