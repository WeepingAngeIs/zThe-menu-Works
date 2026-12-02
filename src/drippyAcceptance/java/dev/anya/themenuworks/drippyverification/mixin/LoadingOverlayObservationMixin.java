package dev.anya.themenuworks.drippyverification.mixin;

import dev.anya.themenuworks.drippyverification.DrippyAcceptance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes existing final pixels; never supplies drawing, completion, or progress. */
@Mixin(value = LoadingOverlay.class, priority = 500, remap = false)
public abstract class LoadingOverlayObservationMixin {
    @Shadow @Final private ReloadInstance reload;

    @Inject(method = "render", at = @At("TAIL"), require = 1)
    private void menuworksDrippyAcceptance$observe(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo callback) {
        DrippyAcceptance.observeNative(this, graphics, reload);
    }
}
