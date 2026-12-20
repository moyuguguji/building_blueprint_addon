package com.blueprintaddon.mixin;

import com.blueprintaddon.AddonConfig;
import com.blueprintaddon.naming.BlueprintNameHelper;
import com.kuzhi.buildingblueprint.BuildingBlueprintItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = BuildingBlueprintItem.class, remap = false)
public abstract class BuildingBlueprintItemMixin {

    @Inject(method = "getName", at = @At("HEAD"), cancellable = true)
    private void addon$resolveCustomTranslatedName(ItemStack stack, CallbackInfoReturnable<Component> cir) {
        Component customName = BlueprintNameHelper.resolveItemName(stack);
        if (customName != null) {
            cir.setReturnValue(customName);
        }
    }

    @Inject(method = "appendHoverText", at = @At("TAIL"))
    private void addon$appendTranslationKeyTooltip(
            ItemStack stack,
            Item.TooltipContext context,
            List<Component> tooltip,
            TooltipFlag flag,
            CallbackInfo ci
    ) {
        if (!AddonConfig.SHOW_CUSTOM_TRANSLATION_KEY.get()) {
            return;
        }
        String translationKey = BlueprintNameHelper.resolveDisplayedTranslationKey(stack);
        if (!translationKey.isEmpty()) {
            tooltip.add(
                    Component.translatable("tooltip.building_blueprint_addon.translation_key", translationKey)
                            .withStyle(ChatFormatting.DARK_GRAY)
            );
        }
    }

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void addon$keepClientPreviewUntilServerConfirmsUseOn(
            UseOnContext context,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (!AddonConfig.PREVENT_BLOCK_OVERWRITE.get()) {
            return;
        }
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (level.isClientSide() && player != null && player.isShiftKeyDown() && BuildingBlueprintItem.hasBlueprint(stack)) {
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void addon$keepClientPreviewUntilServerConfirmsUse(
            Level level,
            Player player,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir
    ) {
        if (!AddonConfig.PREVENT_BLOCK_OVERWRITE.get()) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()
                && player.isShiftKeyDown()
                && BuildingBlueprintItem.hasBlueprint(stack)
                && BuildingBlueprintItem.getPreviewOrigin(stack) != null) {
            cir.setReturnValue(InteractionResultHolder.success(stack));
        }
    }
}
