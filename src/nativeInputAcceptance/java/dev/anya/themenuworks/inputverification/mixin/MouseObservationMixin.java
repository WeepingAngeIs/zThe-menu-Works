package dev.anya.themenuworks.inputverification.mixin;

import dev.anya.themenuworks.inputverification.NativeInputAcceptance;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MouseHandler.class, remap = false)
public abstract class MouseObservationMixin {
    @Inject(method = "onPress", at = @At("HEAD"), require = 1, remap = false)
    private void menuworksInput$mouse(long window, int button, int action, int modifiers, CallbackInfo ci) {
        NativeInputAcceptance.nativeMouse(window, button, action, modifiers);
    }
}
