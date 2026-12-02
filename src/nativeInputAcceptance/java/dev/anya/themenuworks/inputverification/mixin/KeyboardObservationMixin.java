package dev.anya.themenuworks.inputverification.mixin;

import dev.anya.themenuworks.inputverification.NativeInputAcceptance;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe GLFW-delivered input without cancelling or replacing the native handler. */
@Mixin(value = KeyboardHandler.class, remap = false)
public abstract class KeyboardObservationMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), require = 1, remap = false)
    private void menuworksInput$key(long window, int key, int scan, int action, int modifiers, CallbackInfo ci) {
        NativeInputAcceptance.nativeKey(window, key, scan, action, modifiers);
    }
}
