package dev.anya.themenuworks.drippyverification.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.anya.themenuworks.drippyverification.DrippyAcceptance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Latches a genuine overlay call; Minecraft's outer renderer boundary reads its final composite. */
@Mixin(value = GameRenderer.class, priority = 500, remap = false)
public abstract class GameRendererObservationMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Overlay;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"),
            require = 1, allow = 1, remap = false)
    private void menuworksDrippyAcceptance$observe(Overlay overlay, GuiGraphics graphics,
                                                   int mouseX, int mouseY, float partialTick,
                                                   Operation<Void> original) {
        boolean observe = overlay instanceof LoadingOverlay loading && DrippyAcceptance.beforeOverlayRender(loading);
        // Preserve the genuine operation and every original argument exactly once.
        original.call(overlay, graphics, mouseX, mouseY, partialTick);
        if (observe) DrippyAcceptance.deferNativeObservation((LoadingOverlay) overlay, graphics);
    }
}
