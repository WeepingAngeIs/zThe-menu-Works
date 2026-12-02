package dev.anya.themenuworks.mixin;

import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the real native reload; subclasses pass their same instance to this base. */
@Mixin(value = LoadingOverlay.class, remap = false)
public interface LoadingOverlayAccessor {
    @Accessor(value = "reload", remap = false)
    ReloadInstance menuworks$getReload();
}
