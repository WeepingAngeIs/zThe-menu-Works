package dev.anya.themenuworks.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.anya.themenuworks.client.LoadingScenes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Decorates after the complete native overlay call, including other mods' return hooks. */
@Mixin(value = GameRenderer.class, remap = false)
public abstract class GameRendererLoadingMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Overlay;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"),
            require = 0, allow = 1, remap = false)
    private void menuworks$decorateLoading(Overlay overlay, GuiGraphics graphics,
                                          int mouseX, int mouseY, float partialTick,
                                          Operation<Void> original) {
        // Never cancel, replace, or repeat the native operation. Native rendering,
        // reload errors, completion callbacks, and dismissal all happen first.
        original.call(overlay, graphics, mouseX, mouseY, partialTick);
        if (overlay instanceof LoadingOverlay loading && overlay instanceof LoadingOverlayAccessor access) {
            LoadingScenes.afterNative(loading, graphics, access.menuworks$getReload(), mouseX, mouseY, partialTick);
        }
    }
}
