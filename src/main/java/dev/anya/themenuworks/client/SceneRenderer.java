package dev.anya.themenuworks.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.anya.themenuworks.layout.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import java.util.Map;

final class SceneRenderer {
    static void backdrop(GuiGraphics g, int width, int height) {
        g.fillGradient(0, 0, width, height, 0xFF151C35, 0xFF302443);
    }

    static void decorations(GuiGraphics g, Layout layout, Map<String, Resolved> positions, SceneTextures textures) {
        backgrounds(g, layout, positions, textures);
        foregrounds(g, layout, positions, textures);
    }

    static void backgrounds(GuiGraphics g, Layout layout, Map<String, Resolved> positions, SceneTextures textures) {
        for (Element e : layout.elements) if (e.background && e.kind != Kind.BUTTON) draw(g, e, positions.get(e.id), textures, false, true);
    }

    static void foregrounds(GuiGraphics g, Layout layout, Map<String, Resolved> positions, SceneTextures textures) {
        for (Element e : layout.elements) if (!e.background && e.kind != Kind.BUTTON) draw(g, e, positions.get(e.id), textures, false, true);
    }

    static void draw(GuiGraphics g, Element e, Resolved r, SceneTextures textures, boolean focused, boolean active) {
        if (r == null || !r.visible()) return;
        g.pose().pushPose();
        try {
            g.pose().translate(r.centerX(), r.centerY(), 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees((float) r.rotation()));
            g.pose().scale((float) (r.width() / e.width), (float) (r.height() / e.height), 1);
            int left = (int) Math.round(-e.width / 2), top = (int) Math.round(-e.height / 2);
            int ew = (int) Math.round(e.width), eh = (int) Math.round(e.height);
            String ref = focused && !e.hoverAsset.isBlank() ? e.hoverAsset : e.asset;
            boolean textured = textures != null && textures.location(ref) != null;
            if (e.kind == Kind.RECT) g.fill(left, top, left + ew, top + eh, e.color);
            if (e.kind == Kind.BUTTON && !textured) {
                g.fill(left, top, left + ew, top + eh, active ? (focused ? 0xFF68618B : 0xEE343D60) : 0xDD242839);
                g.renderOutline(left, top, ew, eh, focused ? 0xFFEAD3FF : 0xFF73799C);
            }
            if (textured) {
                var asset = textures.asset(ref);
                double dw = e.width, dh = e.height;
                if (e.keepAspect) {
                    double fit = Math.min(dw / asset.width(), dh / asset.height());
                    dw = asset.width() * fit; dh = asset.height() * fit;
                }
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                g.pose().pushPose();
                try {
                    g.pose().translate(-dw / 2, -dh / 2, 0);
                    g.pose().scale((float) (dw / asset.width()), (float) (dh / asset.height()), 1);
                    g.blit(textures.location(ref), 0, 0, 0, 0, asset.width(), asset.height(), asset.width(), asset.height());
                } finally { g.pose().popPose(); }
                RenderSystem.disableBlend();
            } else if (e.kind == Kind.IMAGE) {
                g.fill(left, top, left + ew, top + eh, 0x663B3654);
                g.renderOutline(left, top, ew, eh, 0xFFCDAFD9);
            }
            if (e.kind == Kind.TEXT || e.kind == Kind.BUTTON) {
                var font = Minecraft.getInstance().font;
                double textScale = Math.min(1, Math.min((e.width - 8) / Math.max(1, font.width(e.text)), (e.height - 4) / 9));
                g.pose().pushPose();
                try {
                    g.pose().scale((float) textScale, (float) textScale, 1);
                    g.drawString(font, e.text, -font.width(e.text) / 2, -4, active ? e.color : 0xFF999999, false);
                } finally { g.pose().popPose(); }
            }
            if (e.kind == Kind.BUTTON && focused) g.renderOutline(left - 2, top - 2, ew + 4, eh + 4, 0xFFF6DEFF);
        } finally {
            g.pose().popPose();
            g.setColor(1, 1, 1, 1);
        }
    }
}
