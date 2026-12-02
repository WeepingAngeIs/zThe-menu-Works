package dev.anya.themenuworks.inputverification.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.anya.themenuworks.inputverification.NativeInputAcceptance;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Minecraft.class, priority = 500, remap = false)
public abstract class MinecraftFrameObservationMixin {
    @WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"), require = 1, allow = 1, remap = false)
    private void menuworksInput$observe(GameRenderer renderer, DeltaTracker delta, boolean renderLevel, Operation<Void> original) {
        original.call(renderer, delta, renderLevel);
        NativeInputAcceptance.afterFrame();
    }
}
