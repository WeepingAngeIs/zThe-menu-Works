package dev.anya.themenuworks.drippyverification.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.anya.themenuworks.drippyverification.DrippyAcceptance;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observes whole rendered frames independently of the game event bus's cold-start shutdown. */
@Mixin(value = Minecraft.class, priority = 500, remap = false)
public abstract class MinecraftFrameObservationMixin {
    @WrapOperation(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"),
            require = 1, allow = 1, remap = false)
    private void menuworksDrippyAcceptance$observeFrame(GameRenderer renderer, DeltaTracker delta,
                                                        boolean renderLevel, Operation<Void> original) {
        boolean observe = DrippyAcceptance.beforeGameFrame();
        // Keep the real renderer and all arguments intact. Do not observe a
        // partial frame if the original operation throws a native exception.
        original.call(renderer, delta, renderLevel);
        if (observe) DrippyAcceptance.afterGameFrame();
    }
}
