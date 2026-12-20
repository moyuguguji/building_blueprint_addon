package com.blueprintaddon.mixin;

import com.blueprintaddon.AddonConfig;
import com.blueprintaddon.naming.BlueprintNameHelper;
import com.blueprintaddon.naming.BlueprintNameRegistry;
import com.blueprintaddon.network.AddonNetwork;
import com.blueprintaddon.network.SaveBlueprintWithNamePacket;
import com.kuzhi.buildingblueprint.BlueprintSaveScreen;
import com.kuzhi.buildingblueprint.BlueprintStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlueprintSaveScreen.class, remap = false)
public abstract class BlueprintSaveScreenMixin extends Screen {
    @Shadow
    private BlueprintStyle selectedStyle;

    @Shadow
    private boolean saveEntities;

    @Shadow
    private EditBox levelInput;

    @Shadow
    private Button entityButton;

    @Unique
    private EditBox addon$customNameInput;

    @Unique
    private String addon$savedNameText = "";

    protected BlueprintSaveScreenMixin(Component title) {
        super(title);
    }

    @Shadow
    private void renderStyleChoices(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    @Shadow
    private boolean willOverwrite() {
        return false;
    }

    @Shadow
    private int currentLevelNumber() {
        return 1;
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void addon$addCustomNameInput(CallbackInfo ci) {
        if (this.addon$customNameInput != null) {
            this.addon$savedNameText = this.addon$customNameInput.getValue();
        }

        int panelWidth = 244;
        int left = (this.width - panelWidth) / 2;
        int oldTop = this.height / 2 - 82;
        int newTop = this.height / 2 - 106;
        boolean showKey = AddonConfig.SHOW_CUSTOM_TRANSLATION_KEY.get();
        int entityY = showKey ? newTop + 150 : newTop + 142;
        int actionY = showKey ? newTop + 188 : newTop + 180;

        for (GuiEventListener child : this.children()) {
            if (child instanceof AbstractWidget widget) {
                if (widget == this.levelInput) {
                    widget.setY(newTop + 78);
                } else if (widget == this.entityButton) {
                    widget.setY(entityY);
                } else if (widget.getY() == oldTop + 31) {
                    widget.setY(newTop + 28);
                } else if (widget.getY() == oldTop + 152) {
                    widget.setY(actionY);
                }
            }
        }

        this.addon$customNameInput = new EditBox(
                this.font,
                left + 20,
                newTop + 114,
                204,
                20,
                Component.translatable("screen.building_blueprint_addon.save.custom_name")
        );
        this.addon$customNameInput.setMaxLength(128);
        this.addon$customNameInput.setValue(this.addon$savedNameText);
        this.addon$customNameInput.setHint(
                Component.translatable("screen.building_blueprint_addon.save.custom_name_hint")
                        .withStyle(ChatFormatting.DARK_GRAY)
        );
        this.addRenderableWidget(this.addon$customNameInput);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void addon$renderExtendedPanel(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        boolean showKey = AddonConfig.SHOW_CUSTOM_TRANSLATION_KEY.get();
        int panelWidth = 244;
        int panelHeight = showKey ? 220 : 212;
        int left = (this.width - panelWidth) / 2;
        int newTop = this.height / 2 - 106;

        guiGraphics.fill(0, 0, this.width, this.height, -1728053248);
        guiGraphics.fill(left, newTop, left + panelWidth, newTop + panelHeight, -586147808);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, newTop + 8, 16777215);
        guiGraphics.drawString(this.font, Component.translatable("screen.building_blueprint.save.style"), left + 20, newTop + 19, 11189200);
        guiGraphics.drawString(this.font, Component.translatable("screen.building_blueprint.save.level"), left + 20, newTop + 68, 11189200);
        guiGraphics.drawString(
                this.font,
                Component.translatable("screen.building_blueprint_addon.save.custom_name"),
                left + 20,
                newTop + 104,
                11189200
        );

        if (showKey) {
            int levelNumber = this.currentLevelNumber();
            String blueprintId = BlueprintNameRegistry.generatedBlueprintId(this.selectedStyle, levelNumber);
            String generatedKey = BlueprintNameHelper.primaryAutoTranslationKey(blueprintId, this.selectedStyle, levelNumber);
            String previewText = Component.translatable("screen.building_blueprint_addon.save.generated_key", generatedKey).getString();
            int maxWidth = 204;
            if (this.font.width(previewText) > maxWidth) {
                previewText = this.font.plainSubstrByWidth(previewText, maxWidth - 6) + "...";
            }
            guiGraphics.drawString(this.font, previewText, left + 20, newTop + 137, 9474192);
        }

        if (this.willOverwrite()) {
            int overwriteY = showKey ? newTop + 174 : newTop + 166;
            guiGraphics.drawString(
                    this.font,
                    Component.translatable("screen.building_blueprint.save.overwrite"),
                    left + 20,
                    overwriteY,
                    -14230
            );
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderStyleChoices(guiGraphics, mouseX, mouseY);
        ci.cancel();
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true)
    private void addon$saveWithCustomName(CallbackInfo ci) {
        int levelNumber = this.currentLevelNumber();
        String customName = this.addon$customNameInput == null ? "" : this.addon$customNameInput.getValue().trim();
        AddonNetwork.sendToServer(
                new SaveBlueprintWithNamePacket(
                        this.selectedStyle.ordinal(),
                        levelNumber,
                        this.saveEntities,
                        customName
                )
        );
        this.onClose();
        ci.cancel();
    }
}
