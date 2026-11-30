package dev.anya.themenuworks.mixin;

import dev.anya.themenuworks.client.LoadingScenes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passive tail: original rendering, reload callbacks and exceptions remain Minecraft's. */
@Mixin(value = LoadingOverlay.class, remap = false)
public abstract class LoadingOverlayMixin {
    @Shadow @Final private ReloadInstance reload;

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void menuworks$decorate(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingScenes.afterNative((LoadingOverlay)(Object)this, graphics, reload, mouseX, mouseY, delta);
    }
}
