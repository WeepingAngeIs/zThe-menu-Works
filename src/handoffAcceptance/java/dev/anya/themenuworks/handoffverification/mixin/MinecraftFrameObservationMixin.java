package dev.anya.themenuworks.handoffverification.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.anya.themenuworks.handoffverification.HandoffAcceptance;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Final-frame observation only. The actual renderer runs exactly once. */
@Mixin(value = Minecraft.class, priority = 500, remap = false)
public abstract class MinecraftFrameObservationMixin {
    @WrapOperation(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"),
            require = 1, allow = 1, remap = false)
    private void menuworksHandoff$observe(GameRenderer renderer, DeltaTracker delta,
                                       boolean renderLevel, Operation<Void> original) {
        Object overlay = Minecraft.getInstance().getOverlay();
        original.call(renderer, delta, renderLevel);
        HandoffAcceptance.afterFrame(overlay);
    }
}
