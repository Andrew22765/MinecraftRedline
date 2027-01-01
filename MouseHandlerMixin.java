package com.redline.visuals.mixin;

import com.redline.visuals.modules.ViewmodelEditOverlay;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Consumes the wheel only over the Viewmodel scale row while HUD edit mode is active. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void redline$scaleViewmodel(long window, double horizontalAmount,
                                        double verticalAmount, CallbackInfo ci) {
        if (ViewmodelEditOverlay.handleScroll(window, verticalAmount)) ci.cancel();
    }
}
