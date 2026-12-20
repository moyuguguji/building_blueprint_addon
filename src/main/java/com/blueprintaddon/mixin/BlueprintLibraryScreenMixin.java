package com.blueprintaddon.mixin;

import com.blueprintaddon.naming.BlueprintNameHelper;
import com.kuzhi.buildingblueprint.BlueprintLibraryScreen;
import com.kuzhi.buildingblueprint.BlueprintStyle;
import com.kuzhi.buildingblueprint.OpenBlueprintLibraryScreenPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = BlueprintLibraryScreen.class, remap = false)
public abstract class BlueprintLibraryScreenMixin extends Screen {
    @Shadow
    @Final
    private List<OpenBlueprintLibraryScreenPacket.Entry> entries;

    @Shadow
    private int scroll;

    protected BlueprintLibraryScreenMixin(Component title) {
        super(title);
    }

    @Shadow
    private static String sizeText(BlockPos size) {
        return "";
    }

    @Shadow
    private static ResourceLocation texture(BlueprintStyle style) {
        return null;
    }

    @Inject(method = "renderRows", at = @At("HEAD"), cancellable = true)
    private void addon$renderRowsWithTranslatedNames(GuiGraphics guiGraphics, int left, int top, CallbackInfo ci) {
        int maxTitleWidth = 176;
        for (int row = 0; row < 6; row++) {
            int index = this.scroll + row;
            if (index >= this.entries.size()) {
                break;
            }

            OpenBlueprintLibraryScreenPacket.Entry entry = this.entries.get(index);
            int y = top + 34 + row * 24;
            int rowColor = row % 2 == 0 ? 1714438736 : 1714964054;
            guiGraphics.fill(left + 18, y, left + 292 - 18, y + 22, rowColor);
            guiGraphics.blit(texture(entry.style()), left + 24, y + 3, 0.0F, 0.0F, 16, 16, 16, 16);

            Component displayName = BlueprintNameHelper.resolveLibraryEntryName(
                    entry.blueprintId(),
                    entry.style(),
                    entry.levelNumber()
            );
            String titleText = this.font.width(displayName) > maxTitleWidth
                    ? this.font.plainSubstrByWidth(displayName.getString(), maxTitleWidth - 6) + "..."
                    : displayName.getString();
            guiGraphics.drawString(this.font, titleText, left + 46, y + 3, 16777215);

            guiGraphics.drawString(
                    this.font,
                    Component.translatable("screen.building_blueprint.library.level", entry.levelNumber(), sizeText(entry.size())),
                    left + 46,
                    y + 13,
                    12109528
            );
        }
        ci.cancel();
    }
}
