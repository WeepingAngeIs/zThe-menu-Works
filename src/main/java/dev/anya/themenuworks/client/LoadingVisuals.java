package dev.anya.themenuworks.client;

import com.mojang.math.Axis;
import dev.anya.themenuworks.layout.Element;
import dev.anya.themenuworks.layout.Kind;
import dev.anya.themenuworks.layout.Layout;
import dev.anya.themenuworks.layout.Resolved;
import net.minecraft.client.gui.GuiGraphics;

import java.util.HashMap;
import java.util.Map;

/**
 * Loading-scene drawing that does not use Minecraft.font, language resources or font textures.
 * The caller owns the live reload state, render prerequisites, projection and fallback decision.
 * This class does not create a reload, estimate its duration or simulate progress.
 *
 * Text uses original code-authored 5-by-7 geometric glyphs: ASCII letters (lowercase is displayed
 * as uppercase), digits and common punctuation. Unsupported characters appear as '?'. These
 * glyph patterns were drawn specifically for this project; no third-party font or font code is
 * embedded. This intentionally limited cold-loading renderer is not a Unicode font system.
 *
 * Each label is bounded to 128 characters, with a separate per-frame budget of 512 decorative
 * characters and 256 actual-status characters. Long labels end in an ellipsis. Horizontal pixel
 * runs are combined into rectangles to keep primitive rendering bounded.
 *
 * Copyright (c) 2026 anya6666. All rights reserved.
 */
final class LoadingVisuals {
    private static final int LABEL_LIMIT = 128;
    private static final int DECORATIVE_GLYPHS = 512;
    private static final int STATUS_GLYPHS = 256;
    private static final Map<Character, int[]> GLYPHS = createGlyphs();

    private LoadingVisuals() {}

    static void render(GuiGraphics graphics, Layout layout, Map<String, Resolved> positions,
                       SceneTextures textures, float progress, String status) {
        render(graphics, layout, positions, textures, progress, status, 1);
    }

    /** The caller supplies a completion fade only after the real resource reload completes. */
    static void render(GuiGraphics graphics, Layout layout, Map<String, Resolved> positions,
                       SceneTextures textures, float progress, String status, float opacity) {
        render(graphics, layout, positions, textures, progress, status, opacity, true);
    }

    static void foreground(GuiGraphics graphics, Layout layout, Map<String, Resolved> positions,
                           SceneTextures textures, float progress, String status) {
        render(graphics, layout, positions, textures, progress, status, 1, false);
    }

    private static void render(GuiGraphics graphics, Layout layout, Map<String, Resolved> positions,
                               SceneTextures textures, float progress, String status, float opacity, boolean includeBackground) {
        float alpha = Float.isFinite(opacity) ? Math.max(0, Math.min(1, opacity)) : 0;
        if (alpha <= 0) {
            graphics.setColor(1, 1, 1, 1);
            return;
        }
        int decorativeBudget = DECORATIVE_GLYPHS;
        int statusBudget = STATUS_GLYPHS;
        try {
            // Background decoration first; protected live indicators always draw last.
            for (boolean background : new boolean[]{true, false}) {
                if (background && !includeBackground) continue;
                for (Element element : layout.elements) {
                    if (element.background != background || element.kind.isProtected()) continue;
                    Resolved resolved = positions.get(element.id);
                    if (!drawable(element, resolved)) continue;
                    if (element.kind == Kind.TEXT) {
                        decorativeBudget -= drawText(graphics, element, resolved, element.text,
                                decorativeBudget, alpha);
                    } else if (element.kind == Kind.IMAGE || element.kind == Kind.RECT) {
                        drawDecoration(graphics, element, resolved, textures, alpha);
                    }
                }
            }
            for (Element element : layout.elements) {
                if (!element.kind.isIndicator()) continue;
                Resolved resolved = positions.get(element.id);
                if (!drawable(element, resolved)) continue;
                if (element.kind == Kind.PROGRESS) {
                    drawProgress(graphics, element, resolved, progress, alpha);
                } else {
                    statusBudget -= drawText(graphics, element, resolved, status,
                            statusBudget, alpha);
                }
            }
        } finally {
            graphics.setColor(1, 1, 1, 1);
        }
    }

    private static boolean drawable(Element element, Resolved resolved) {
        return resolved != null && resolved.visible() && element.width > 0 && element.height > 0
                && Double.isFinite(resolved.width()) && Double.isFinite(resolved.height())
                && resolved.width() > 0 && resolved.height() > 0;
    }

    private static void drawDecoration(GuiGraphics graphics, Element element, Resolved resolved,
                                       SceneTextures textures, float opacity) {
        if (element.kind == Kind.RECT) {
            // GuiGraphics.fill carries alpha in ARGB. Fading both shader and ARGB would double it.
            Element rectangle = element.copy();
            rectangle.color = faded(element.color, opacity);
            rectangle.asset = "";
            rectangle.hoverAsset = "";
            graphics.setColor(1, 1, 1, 1);
            SceneRenderer.draw(graphics, rectangle, resolved, textures, false, true);
            // A manually configured textured rectangle still retains its image layer.
            if (element.asset.isBlank()) return;
            Element image = element.copy();
            image.kind = Kind.IMAGE;
            graphics.setColor(1, 1, 1, opacity);
            SceneRenderer.draw(graphics, image, resolved, textures, false, true);
        } else {
            // SceneRenderer restores white after each element, so set the fade per image.
            graphics.setColor(1, 1, 1, opacity);
            SceneRenderer.draw(graphics, element, resolved, textures, false, true);
        }
    }

    private static void drawProgress(GuiGraphics graphics, Element element, Resolved resolved,
                                     float progress, float opacity) {
        float fraction = Float.isFinite(progress) ? Math.max(0, Math.min(1, progress)) : 0;
        graphics.setColor(1, 1, 1, 1);
        graphics.pose().pushPose();
        try {
            transform(graphics, element, resolved);
            int width = Math.max(4, (int) Math.round(element.width));
            int height = Math.max(4, (int) Math.round(element.height));
            int left = -width / 2;
            int top = -height / 2;
            graphics.fill(left, top, left + width, top + height, faded(0xFF252D47, opacity));
            graphics.renderOutline(left, top, width, height, faded(0xFFB8B4D6, opacity));
            int filled = (int) Math.floor((width - 4) * fraction);
            if (filled > 0) {
                graphics.fill(left + 2, top + 2, left + 2 + filled, top + height - 2,
                        faded(element.color, opacity));
            }
        } finally {
            graphics.pose().popPose();
        }
    }

    private static int drawText(GuiGraphics graphics, Element element, Resolved resolved,
                                String source, int budget, float opacity) {
        if (budget <= 0) return 0;
        String text = textForGlyphs(source, Math.min(LABEL_LIMIT, budget));
        if (text.isEmpty()) return 0;
        double bitmapWidth = text.length() * 6.0 - 1;
        double pixelScale = Math.min(Math.max(1, element.width - 4) / bitmapWidth,
                Math.max(1, element.height - 2) / 7.0);
        int color = faded(element.color, opacity);
        graphics.setColor(1, 1, 1, 1);
        graphics.pose().pushPose();
        try {
            transform(graphics, element, resolved);
            graphics.pose().translate(-bitmapWidth * pixelScale / 2, -7 * pixelScale / 2, 0);
            graphics.pose().scale((float) pixelScale, (float) pixelScale, 1);
            for (int index = 0; index < text.length(); index++) {
                int[] glyph = GLYPHS.get(text.charAt(index));
                int origin = index * 6;
                for (int row = 0; row < 7; row++) {
                    int column = 0;
                    while (column < 5) {
                        while (column < 5 && (glyph[row] & (1 << (4 - column))) == 0) column++;
                        int start = column;
                        while (column < 5 && (glyph[row] & (1 << (4 - column))) != 0) column++;
                        if (start < column) graphics.fill(origin + start, row, origin + column, row + 1, color);
                    }
                }
            }
        } finally {
            graphics.pose().popPose();
        }
        return text.length();
    }

    private static void transform(GuiGraphics graphics, Element element, Resolved resolved) {
        graphics.pose().translate(resolved.centerX(), resolved.centerY(), 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) resolved.rotation()));
        graphics.pose().scale((float) (resolved.width() / element.width),
                (float) (resolved.height() / element.height), 1);
    }

    private static int faded(int argb, float opacity) {
        int alpha = Math.round((argb >>> 24) * opacity);
        return (argb & 0x00FFFFFF) | (alpha << 24);
    }

    private static String textForGlyphs(String source, int limit) {
        if (source == null || source.isEmpty() || limit <= 0) return "";
        StringBuilder result = new StringBuilder(Math.min(source.length(), limit));
        int offset = 0;
        while (offset < source.length() && result.length() < limit) {
            int point = source.codePointAt(offset);
            offset += Character.charCount(point);
            if (point >= 'a' && point <= 'z') point -= 'a' - 'A';
            char value = point <= 127 ? (char) point : '?';
            if (value == '\n' || value == '\r' || value == '\t') value = ' ';
            result.append(GLYPHS.containsKey(value) ? value : '?');
        }
        if (offset < source.length() && result.length() >= 3) {
            result.replace(result.length() - 3, result.length(), "...");
        }
        return result.toString();
    }

    private static Map<Character, int[]> createGlyphs() {
        Map<Character, int[]> glyphs = new HashMap<>();
        // Original geometric lettering; each slash separates one five-pixel row.
        put(glyphs, ' ', "00000/00000/00000/00000/00000/00000/00000");
        put(glyphs, 'A', "01110/10001/10001/11111/10001/10001/10001");
        put(glyphs, 'B', "11110/10001/10001/11110/10001/10001/11110");
        put(glyphs, 'C', "01111/10000/10000/10000/10000/10000/01111");
        put(glyphs, 'D', "11110/10001/10001/10001/10001/10001/11110");
        put(glyphs, 'E', "11111/10000/10000/11110/10000/10000/11111");
        put(glyphs, 'F', "11111/10000/10000/11110/10000/10000/10000");
        put(glyphs, 'G', "01110/10001/10000/10111/10001/10001/01110");
        put(glyphs, 'H', "10001/10001/10001/11111/10001/10001/10001");
        put(glyphs, 'I', "01110/00100/00100/00100/00100/00100/01110");
        put(glyphs, 'J', "00111/00010/00010/00010/00010/10010/01100");
        put(glyphs, 'K', "10001/10010/10100/11000/10100/10010/10001");
        put(glyphs, 'L', "10000/10000/10000/10000/10000/10000/11111");
        put(glyphs, 'M', "10001/11011/10101/10101/10101/10001/10001");
        put(glyphs, 'N', "10001/11001/11001/10101/10011/10011/10001");
        put(glyphs, 'O', "01110/10001/10001/10001/10001/10001/01110");
        put(glyphs, 'P', "11110/10001/10001/11110/10000/10000/10000");
        put(glyphs, 'Q', "01110/10001/10001/10001/10101/10010/01101");
        put(glyphs, 'R', "11110/10001/10001/11110/10100/10010/10001");
        put(glyphs, 'S', "01111/10000/10000/01110/00001/00001/11110");
        put(glyphs, 'T', "11111/00100/00100/00100/00100/00100/00100");
        put(glyphs, 'U', "10001/10001/10001/10001/10001/10001/01110");
        put(glyphs, 'V', "10001/10001/10001/10001/01010/01010/00100");
        put(glyphs, 'W', "10001/10001/10001/10101/10101/11011/10001");
        put(glyphs, 'X', "10001/10001/01010/00100/01010/10001/10001");
        put(glyphs, 'Y', "10001/10001/01010/00100/00100/00100/00100");
        put(glyphs, 'Z', "11111/00001/00010/00100/01000/10000/11111");
        put(glyphs, '0', "01110/10011/10101/10101/11001/10001/01110");
        put(glyphs, '1', "00100/01100/00100/00100/00100/00100/01110");
        put(glyphs, '2', "01110/10001/00001/00010/00100/01000/11111");
        put(glyphs, '3', "11110/00001/00001/01110/00001/00001/11110");
        put(glyphs, '4', "00010/00110/01010/10010/11111/00010/00010");
        put(glyphs, '5', "11111/10000/10000/11110/00001/00001/11110");
        put(glyphs, '6', "01110/10000/10000/11110/10001/10001/01110");
        put(glyphs, '7', "11111/00001/00010/00100/01000/01000/01000");
        put(glyphs, '8', "01110/10001/10001/01110/10001/10001/01110");
        put(glyphs, '9', "01110/10001/10001/01111/00001/00001/01110");
        put(glyphs, '.', "00000/00000/00000/00000/00000/00110/00110");
        put(glyphs, ',', "00000/00000/00000/00000/00110/00100/01000");
        put(glyphs, ':', "00000/00100/00100/00000/00100/00100/00000");
        put(glyphs, ';', "00000/00100/00100/00000/00100/00100/01000");
        put(glyphs, '-', "00000/00000/00000/01110/00000/00000/00000");
        put(glyphs, '_', "00000/00000/00000/00000/00000/00000/11111");
        put(glyphs, '/', "00001/00010/00010/00100/01000/01000/10000");
        put(glyphs, '\\', "10000/01000/01000/00100/00010/00010/00001");
        put(glyphs, '!', "00100/00100/00100/00100/00100/00000/00100");
        put(glyphs, '?', "01110/10001/00001/00010/00100/00000/00100");
        put(glyphs, '(', "00010/00100/01000/01000/01000/00100/00010");
        put(glyphs, ')', "01000/00100/00010/00010/00010/00100/01000");
        put(glyphs, '[', "01110/01000/01000/01000/01000/01000/01110");
        put(glyphs, ']', "01110/00010/00010/00010/00010/00010/01110");
        put(glyphs, '+', "00000/00100/00100/11111/00100/00100/00000");
        put(glyphs, '=', "00000/00000/11111/00000/11111/00000/00000");
        put(glyphs, '%', "11001/11010/00100/00100/01000/10110/00110");
        put(glyphs, '#', "01010/01010/11111/01010/11111/01010/01010");
        put(glyphs, '\'', "00100/00100/01000/00000/00000/00000/00000");
        put(glyphs, '"', "01010/01010/00000/00000/00000/00000/00000");
        return Map.copyOf(glyphs);
    }

    private static void put(Map<Character, int[]> glyphs, char character, String rows) {
        String[] source = rows.split("/");
        int[] bits = new int[7];
        for (int row = 0; row < bits.length; row++) bits[row] = Integer.parseInt(source[row], 2);
        glyphs.put(character, bits);
    }
}
