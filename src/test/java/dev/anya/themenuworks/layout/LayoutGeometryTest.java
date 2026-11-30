package dev.anya.themenuworks.layout;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LayoutGeometryTest {
    private static final double EPS = 1e-6;

    @Test
    void cornerAnimationSurvivesAspectGuiScaleAndFullscreenRoundTripsWithoutMutation() {
        Element image = Layout.demo().element("demo_orbit");
        image.width = 96;
        image.height = 64;
        String before = LayoutIO.toJson(layoutWith(image));
        double[][] windows = {{854, 480}, {1920, 1080}, {1024, 768}, {2560, 1080}, {1280, 1024}, {720, 1280}};
        for (double[] window : windows) {
            for (int guiScale = 1; guiScale <= 4; guiScale++) {
                double width = window[0] / guiScale;
                double height = window[1] / guiScale;
                double scale = LayoutGeometry.scale(width, height);
                Resolved resolved = LayoutGeometry.resolve(image, width, height);
                assertTrue(resolved.visible());
                assertEquals(16, (width - resolved.bounds().right()) / scale, EPS);
                assertEquals(16, (height - resolved.bounds().bottom()) / scale, EPS);
                assertEquals(1.5, resolved.width() / resolved.height(), EPS);
                assertTrue(new Rect(0, 0, width, height).contains(resolved.bounds()));
                // Converting GUI units back to physical pixels gives the same picture at every GUI scale.
                Resolved physical = LayoutGeometry.resolve(image, window[0], window[1]);
                assertEquals(physical.width(), resolved.width() * guiScale, EPS);
                assertEquals(physical.bounds().right(), resolved.bounds().right() * guiScale, EPS);
            }
        }
        Resolved start = LayoutGeometry.resolve(image, 854, 480);
        for (int roundTrip = 0; roundTrip < 20; roundTrip++) {
            LayoutGeometry.resolve(image, 1920, 1080);
            LayoutGeometry.resolve(image, 640, 360);
        }
        assertEquals(start, LayoutGeometry.resolve(image, 854, 480));
        assertEquals(before, LayoutIO.toJson(layoutWith(image)), "Resize must never write adjusted coordinates back");
    }

    @Test
    void rotatedAndOversizeImageKeepsShapeInsetsAndFitsActualRotatedBounds() {
        Element image = Layout.demo().element("demo_orbit");
        image.width = 2000;
        image.height = 1000;
        for (double rotation : new double[]{0, 15, 45, 90, 133, -33, 360}) {
            image.rotation = rotation;
            Resolved resolved = LayoutGeometry.resolve(image, 640, 360);
            assertTrue(resolved.visible());
            assertEquals(2, resolved.width() / resolved.height(), EPS);
            assertEquals(16, 640 - resolved.bounds().right(), EPS);
            assertEquals(16, 360 - resolved.bounds().bottom(), EPS);
            assertTrue(new Rect(4, 4, 632, 352).contains(resolved.bounds()));
        }
    }

    @Test
    void decorationShrinksWithoutOverlappingAProtectedButtonOrChangingItsCornerMargin() {
        Layout layout = new Layout();
        Element image = image("overlay", 120, 80);
        Element button = new Element();
        button.id = "protected";
        button.kind = Kind.BUTTON;
        button.anchor = Anchor.BOTTOM_RIGHT;
        button.x = -90;
        button.y = -16;
        button.width = 60;
        button.height = 30;
        layout.elements.add(image);
        layout.elements.add(button);
        Map<String, Resolved> result = LayoutGeometry.resolve(layout, 640, 360);
        Resolved fitted = result.get("overlay");
        assertTrue(fitted.visible());
        assertTrue(fitted.width() < 120);
        assertEquals(1.5, fitted.width() / fitted.height(), EPS);
        assertFalse(fitted.bounds().intersects(result.get("protected").bounds().expanded(3)));
        assertEquals(16, 640 - fitted.bounds().right(), EPS);
        assertEquals(16, 360 - fitted.bounds().bottom(), EPS);
        assertEquals(120, image.width, EPS);
    }

    @Test
    void decorationHidesWhenEvenItsSmallestSafeFitWouldObstructAButton() {
        Layout layout = new Layout();
        Element image = image("overlay", 120, 80);
        Element button = new Element();
        button.id = "protected";
        button.kind = Kind.BUTTON;
        button.anchor = Anchor.BOTTOM_RIGHT;
        button.x = -16;
        button.y = -16;
        button.width = 32;
        button.height = 20;
        layout.elements.add(image);
        layout.elements.add(button);
        Map<String, Resolved> result = LayoutGeometry.resolve(layout, 640, 360);
        assertFalse(result.get("overlay").visible());
        assertTrue(result.get("protected").visible());
    }

    @Test
    void backgroundIsExemptFromOverlayFittingAndButtonOverlapCanTriggerVanillaFallback() {
        Layout layout = Layout.demo();
        Map<String, Resolved> result = LayoutGeometry.resolve(layout, 640, 360);
        assertEquals(640, result.get("demo_background").width(), EPS);
        assertFalse(LayoutGeometry.buttonsOverlap(layout, 640, 360));
        layout.element("button_multiplayer").y = layout.element("button_singleplayer").y;
        assertTrue(LayoutGeometry.buttonsOverlap(layout, 640, 360));
    }

    @Test
    void rotatedHitTestingRejectsTheEmptyCornersOfTheAxisAlignedBoundingBox() {
        Element image = image("overlay", 100, 50);
        image.rotation = 45;
        Resolved result = LayoutGeometry.resolve(image, 640, 360);
        assertTrue(result.contains(result.centerX(), result.centerY()));
        assertFalse(result.contains(result.bounds().x() + 1, result.bounds().y() + 1));
        assertFalse(result.hidden().contains(result.centerX(), result.centerY()));
    }

    @Test
    void dragAndReanchorRoundTripInReferenceCoordinates() {
        Element image = image("overlay", 80, 50);
        image.rotation = 27;
        Resolved before = LayoutGeometry.resolve(image, 1280, 720);
        LayoutGeometry.moveTo(image, before, before.centerX() - 70, before.centerY() - 40, 1280, 720);
        Resolved moved = LayoutGeometry.resolve(image, 1280, 720);
        assertEquals(before.centerX() - 70, moved.centerX(), EPS);
        assertEquals(before.centerY() - 40, moved.centerY(), EPS);
        LayoutGeometry.reanchor(image, Anchor.TOP_LEFT, 1280, 720);
        Resolved anchored = LayoutGeometry.resolve(image, 1280, 720);
        assertEquals(moved.centerX(), anchored.centerX(), EPS);
        assertEquals(moved.centerY(), anchored.centerY(), EPS);
        LayoutGeometry.reanchor(image, Anchor.BOTTOM_RIGHT, 1280, 720);
        assertEquals(-51, image.x, EPS);
        assertEquals(-36, image.y, EPS);
    }

    @Test
    void resizeKeepsAspectAndUsesDesignUnitsAndInvalidViewportDoesNotDivideByZero() {
        Element image = image("overlay", 80, 40);
        LayoutGeometry.resizeTo(image, 240, 180, 1280, 720);
        assertEquals(120, image.width, EPS);
        assertEquals(60, image.height, EPS);
        assertEquals(2, image.width / image.height, EPS);
        LayoutGeometry.resizeTo(image, 1, 1, 0, 0);
        assertEquals(120, image.width, EPS);
        assertFalse(LayoutGeometry.resolve(image, 0, 0).visible());
        assertFalse(LayoutGeometry.resolve(image, Double.NaN, 100).visible());
        assertEquals(16, LayoutGeometry.snap(17, 8), EPS);
    }

    private static Element image(String id, double width, double height) {
        Element image = new Element();
        image.id = id;
        image.kind = Kind.IMAGE;
        image.asset = "builtin:orbit.gif";
        image.anchor = Anchor.BOTTOM_RIGHT;
        image.x = -16;
        image.y = -16;
        image.width = width;
        image.height = height;
        return image;
    }

    private static Layout layoutWith(Element image) {
        Layout layout = Layout.demo();
        layout.elements.removeIf(element -> element.id.equals(image.id));
        layout.elements.add(image.copy());
        return layout;
    }
}
