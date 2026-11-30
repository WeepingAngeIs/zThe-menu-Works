package dev.anya.themenuworks.layout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure layout math. No window dimensions are persisted: every pass starts with the original
 * design values. Rotation aligns the bounding box, so a corner element keeps its inset.
 */
public final class LayoutGeometry {
    public static final double REFERENCE_WIDTH = 640;
    public static final double REFERENCE_HEIGHT = 360;
    public static final double SAFE_INSET = 4;
    public static final double CONTROL_GAP = 3;
    private static final double MIN_OVERLAY_SIZE = 4;
    private static final double EPSILON = 1e-7;

    private LayoutGeometry() {}

    public static double scale(double viewportWidth, double viewportHeight) {
        if (!Double.isFinite(viewportWidth) || !Double.isFinite(viewportHeight)
                || viewportWidth <= 0 || viewportHeight <= 0) return 0;
        return Math.min(viewportWidth / REFERENCE_WIDTH, viewportHeight / REFERENCE_HEIGHT);
    }

    public static Resolved resolve(Element element, double viewportWidth, double viewportHeight) {
        return resolveFactor(element, viewportWidth, viewportHeight, 1);
    }

    /**
     * Protect native-action buttons and loading indicators from decorative overlays. Backgrounds intentionally
     * remain behind controls. The returned map retains document order and does not mutate it.
     */
    public static Map<String, Resolved> resolve(Layout layout, double viewportWidth, double viewportHeight) {
        Map<String, Resolved> result = new LinkedHashMap<>();
        List<Rect> controls = new ArrayList<>();
        double scale = scale(viewportWidth, viewportHeight);
        for (Element element : layout.elements) {
            Resolved resolved = resolve(element, viewportWidth, viewportHeight);
            result.put(element.id, resolved);
            if (element.kind.isProtected() && resolved.visible()) {
                controls.add(resolved.bounds().expanded(CONTROL_GAP * scale));
            }
        }
        for (Element element : layout.elements) {
            if (element.kind.isProtected() || element.background) continue;
            Resolved resolved = result.get(element.id);
            if (!resolved.visible() || !intersectsAny(resolved.bounds(), controls)) continue;
            // An anchored box is nested when uniformly shrunk. Search the largest safe fit.
            double minimumFactor = Math.min(1,
                    MIN_OVERLAY_SIZE / Math.max(EPSILON, Math.min(element.width, element.height)));
            Resolved minimum = resolveFactor(element, viewportWidth, viewportHeight, minimumFactor);
            if (minimum.width() < MIN_OVERLAY_SIZE * scale - EPSILON
                    || minimum.height() < MIN_OVERLAY_SIZE * scale - EPSILON
                    || intersectsAny(minimum.bounds(), controls)) {
                result.put(element.id, resolved.hidden());
                continue;
            }
            double lower = minimumFactor;
            double upper = 1;
            for (int iteration = 0; iteration < 36; iteration++) {
                double middle = (lower + upper) / 2;
                Resolved candidate = resolveFactor(element, viewportWidth, viewportHeight, middle);
                if (intersectsAny(candidate.bounds(), controls)) upper = middle;
                else lower = middle;
            }
            result.put(element.id, resolveFactor(element, viewportWidth, viewportHeight, lower));
        }
        return result;
    }

    /** Compatibility alias: now includes loading progress/status controls as well as buttons. */
    public static boolean buttonsOverlap(Layout layout, double viewportWidth, double viewportHeight) {
        return controlsOverlap(layout, viewportWidth, viewportHeight);
    }

    /** A caller retains the appropriate vanilla screen if required controls or indicators collide. */
    public static boolean controlsOverlap(Layout layout, double viewportWidth, double viewportHeight) {
        List<Rect> buttons = new ArrayList<>();
        for (Element element : layout.elements) {
            if (!element.kind.isProtected() || !element.visible) continue;
            Resolved resolved = resolve(element, viewportWidth, viewportHeight);
            if (!resolved.visible() || intersectsAny(resolved.bounds(), buttons)) return true;
            buttons.add(resolved.bounds());
        }
        return false;
    }

    private static boolean intersectsAny(Rect candidate, List<Rect> obstacles) {
        for (Rect obstacle : obstacles) if (candidate.intersects(obstacle)) return true;
        return false;
    }

    private static Resolved resolveFactor(Element element, double viewportWidth, double viewportHeight,
                                          double requestedFactor) {
        double scale = scale(viewportWidth, viewportHeight);
        if (element == null || element.anchor == null || scale <= 0 || requestedFactor <= 0
                || !Double.isFinite(element.width) || !Double.isFinite(element.height)
                || !Double.isFinite(element.rotation) || !Double.isFinite(element.x)
                || !Double.isFinite(element.y) || element.width <= 0 || element.height <= 0) {
            return new Resolved(0, 0, 0, 0, 0, new Rect(0, 0, 0, 0), false);
        }
        double angle = Math.IEEEremainder(element.rotation, 360);
        double sine = Math.abs(Math.sin(Math.toRadians(angle)));
        double cosine = Math.abs(Math.cos(Math.toRadians(angle)));
        double width = element.width * scale * requestedFactor;
        double height = element.height * scale * requestedFactor;
        double boundWidth = width * cosine + height * sine;
        double boundHeight = width * sine + height * cosine;
        double inset = element.background ? 0 : SAFE_INSET * scale;
        double anchorX = element.anchor.xFactor();
        double anchorY = element.anchor.yFactor();
        double offsetX = element.x * scale;
        double offsetY = element.y * scale;

        double availableWidth = availableSize(viewportWidth, anchorX, offsetX, inset);
        double availableHeight = availableSize(viewportHeight, anchorY, offsetY, inset);
        double fit = Math.min(1, Math.min(availableWidth / Math.max(boundWidth, EPSILON),
                availableHeight / Math.max(boundHeight, EPSILON)));
        fit = Math.max(0, fit);
        width *= fit;
        height *= fit;
        boundWidth *= fit;
        boundHeight *= fit;
        double centerX = anchorX * viewportWidth + offsetX + (.5 - anchorX) * boundWidth;
        double centerY = anchorY * viewportHeight + offsetY + (.5 - anchorY) * boundHeight;
        centerX = clamp(centerX, inset + boundWidth / 2, viewportWidth - inset - boundWidth / 2);
        centerY = clamp(centerY, inset + boundHeight / 2, viewportHeight - inset - boundHeight / 2);
        Rect bounds = new Rect(centerX - boundWidth / 2, centerY - boundHeight / 2,
                boundWidth, boundHeight);
        return new Resolved(centerX, centerY, width, height, angle, bounds,
                element.visible && width > EPSILON && height > EPSILON);
    }

    private static double availableSize(double viewport, double anchor, double offset, double inset) {
        double available = viewport - 2 * inset;
        if (anchor > 0) {
            double towardsStart = (anchor * viewport + offset - inset) / anchor;
            if (towardsStart > 0) available = Math.min(available, towardsStart);
        }
        if (anchor < 1) {
            double towardsEnd = ((1 - anchor) * viewport - offset - inset) / (1 - anchor);
            if (towardsEnd > 0) available = Math.min(available, towardsEnd);
        }
        return Math.max(0, available);
    }

    public static void moveTo(Element element, Resolved current, double newCenterX, double newCenterY,
                              double viewportWidth, double viewportHeight) {
        double scale = scale(viewportWidth, viewportHeight);
        if (scale <= 0 || !Double.isFinite(newCenterX) || !Double.isFinite(newCenterY)) return;
        element.x = (newCenterX - element.anchor.xFactor() * viewportWidth
                - (.5 - element.anchor.xFactor()) * current.bounds().width()) / scale;
        element.y = (newCenterY - element.anchor.yFactor() * viewportHeight
                - (.5 - element.anchor.yFactor()) * current.bounds().height()) / scale;
    }

    /** Keep the same visible centre when selecting a different anchor. */
    public static void reanchor(Element element, Anchor anchor, double viewportWidth, double viewportHeight) {
        reanchor(element, anchor, resolve(element, viewportWidth, viewportHeight), viewportWidth, viewportHeight);
    }

    public static void reanchor(Element element, Anchor anchor, Resolved current,
                                double viewportWidth, double viewportHeight) {
        if (anchor == null) return;
        element.anchor = anchor;
        moveTo(element, current, current.centerX(), current.centerY(), viewportWidth, viewportHeight);
    }

    /** Dimensions passed here are GUI units; the stored values remain reference-canvas units. */
    public static void resizeTo(Element element, double newWidth, double newHeight,
                                double viewportWidth, double viewportHeight) {
        double scale = scale(viewportWidth, viewportHeight);
        if (scale <= 0 || !Double.isFinite(newWidth) || !Double.isFinite(newHeight)
                || newWidth <= 0 || newHeight <= 0) return;
        double designWidth = newWidth / scale;
        double designHeight = newHeight / scale;
        if (element.keepAspect) {
            double factor = Math.min(designWidth / element.width, designHeight / element.height);
            designWidth = element.width * factor;
            designHeight = element.height * factor;
        }
        double minWidth = minimumWidth(element);
        double minHeight = minimumHeight(element);
        if (element.keepAspect) {
            double lowerFit = Math.max(1, Math.max(minWidth / designWidth, minHeight / designHeight));
            designWidth *= lowerFit;
            designHeight *= lowerFit;
            double upperFit = Math.min(1, Math.min(4096 / designWidth, 4096 / designHeight));
            designWidth *= upperFit;
            designHeight *= upperFit;
        } else {
            designWidth = clamp(designWidth, minWidth, 4096);
            designHeight = clamp(designHeight, minHeight, 4096);
        }
        element.width = designWidth;
        element.height = designHeight;
    }

    public static double snap(double value, double grid) {
        return grid > 0 && Double.isFinite(value) && Double.isFinite(grid)
                ? Math.rint(value / grid) * grid : value;
    }

    /** Shared by validation and both mouse/keyboard resize paths. */
    public static double minimumWidth(Element element) {
        if (element.kind.isIndicator()) return 48;
        boolean icon = element.kind == Kind.BUTTON && element.asset != null && !element.asset.isEmpty()
                && "".equals(element.text);
        return element.kind == Kind.BUTTON ? (icon ? 12 : 32) : 4;
    }

    public static double minimumHeight(Element element) {
        return switch (element.kind) {
            case BUTTON, STATUS -> 12;
            case PROGRESS -> 8;
            default -> 4;
        };
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
