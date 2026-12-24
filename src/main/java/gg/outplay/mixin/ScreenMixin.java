package gg.outplay.mixin;

import gg.outplay.Winter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swaps the spinning menu panorama for the snowy mountain picture. */
@Mixin(Screen.class)
public class ScreenMixin {
    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void outplay$background(GuiGraphics graphics, float delta, CallbackInfo info) {
        Winter.background(graphics);
        info.cancel();
    }
}
