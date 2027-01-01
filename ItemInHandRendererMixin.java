package com.redline.visuals.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.redline.visuals.modules.ViewmodelModule;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Isolates transforms to the first-person hand render call. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void redline$applyViewmodel(AbstractClientPlayer player, float partialTick, float pitch,
                                        InteractionHand hand, float swingProgress, ItemStack stack,
                                        float equipProgress, PoseStack poseStack,
                                        SubmitNodeCollector collector, int packedLight,
                                        CallbackInfo ci) {
        poseStack.pushPose();
        ViewmodelModule.apply(poseStack, hand, stack, swingProgress);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void redline$restoreViewmodel(AbstractClientPlayer player, float partialTick, float pitch,
                                          InteractionHand hand, float swingProgress, ItemStack stack,
                                          float equipProgress, PoseStack poseStack,
                                          SubmitNodeCollector collector, int packedLight,
                                          CallbackInfo ci) {
        poseStack.popPose();
    }
}
