package dev.anya.themenuworks.client;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import java.lang.reflect.Method;

/** Insets our controls only; never moves a layout or changes another mod's UI. */
final class OwnControlSafeArea {
    private static boolean inspected;
    private static Method renderScale;
    private static int toolbarPixels;

    private OwnControlSafeArea() { }

    static int topInset() {
        if (!ModList.get().isLoaded("fancymenu")) return 0;
        // Keep the reservation stable when FancyMenu collapses/hides its toolbar.
        // Its public scale already compensates for Minecraft's current GUI scale.
        try {
            if (!inspected) {
                inspected = true;
                Class<?> bar = Class.forName("de.keksuccino.fancymenu.util.rendering.ui.menubar.v2.MenuBar");
                toolbarPixels = bar.getField("PIXEL_SIZE").getInt(null);
                renderScale = bar.getMethod("getRenderScale");
            }
            if (renderScale != null && toolbarPixels > 0) {
                double height = toolbarPixels * ((Number) renderScale.invoke(null)).doubleValue();
                if (Double.isFinite(height) && height > 0 && height <= 512) return (int) Math.ceil(height);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            // FancyMenu remains optional. A changed API must not break title entry.
        }
        // Conservative fallback covers the pinned 3.9.12 toolbar's largest UI scale.
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        return (int) Math.ceil(98 / Math.max(1, guiScale));
    }
}
