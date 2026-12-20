package com.blueprintaddon.mixin;

import com.blueprintaddon.placement.ClientBlueprintPreviewCheck;
import com.kuzhi.buildingblueprint.ClientBlueprintPreviewRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientBlueprintPreviewRenderer.class, remap = false)
public abstract class ClientBlueprintPreviewRendererMixin {
    @Unique
    private static ClientBlueprintPreviewCheck.Result addon$previewCheck;

    @Unique
    private static Vec3 addon$cameraPos;

    @Inject(method = "onRenderLevel", at = @At("HEAD"))
    private static void addon$beforeRenderPreview(RenderLevelStageEvent event, CallbackInfo ci) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen == null) {
                addon$cameraPos = event.getCamera().getPosition();
                addon$previewCheck = ClientBlueprintPreviewCheck.checkCurrentPlayerPreview(minecraft);
            }
        }
    }

    @Inject(method = "onRenderLevel", at = @At("RETURN"))
    private static void addon$afterRenderPreview(RenderLevelStageEvent event, CallbackInfo ci) {
        addon$previewCheck = null;
        addon$cameraPos = null;
    }

    @Redirect(
            method = "renderPreview",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLineBox(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/AABB;FFFF)V"
            )
    )
    private static void addon$highlightBlockedPreviewBox(
            PoseStack poseStack,
            VertexConsumer consumer,
            AABB box,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        ClientBlueprintPreviewCheck.Result check = addon$previewCheck;
        if (check != null && check.blocked()) {
            LevelRenderer.renderLineBox(poseStack, consumer, box, 1.0F, 0.15F, 0.15F, 0.92F);
            Vec3 camera = addon$cameraPos;
            if (camera != null) {
                for (BlockPos pos : check.blockedPositions()) {
                    double bx0 = pos.getX() - camera.x + 0.01;
                    double by0 = pos.getY() - camera.y + 0.01;
                    double bz0 = pos.getZ() - camera.z + 0.01;
                    LevelRenderer.renderLineBox(
                            poseStack,
                            consumer,
                            new AABB(bx0, by0, bz0, bx0 + 0.98, by0 + 0.98, bz0 + 0.98),
                            1.0F,
                            0.2F,
                            0.2F,
                            0.85F
                    );
                }
            }
        } else {
            LevelRenderer.renderLineBox(poseStack, consumer, box, red, green, blue, alpha);
        }
    }
}
